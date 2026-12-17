package com.mythica.story;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.mythica.entity.ElfEntity;
import com.mythica.entity.KramplingEntity;
import com.mythica.entity.ModEntities;
import com.mythica.entity.SantaEntity;
import com.mythica.entity.SleighEntity;
import com.mythica.northpole.worldgen.IceFortress;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

/**
 * Santa, from his cell to the sleigh (v1.1.0):
 *
 * <ol>
 * <li>On the way up the keep (FORTRESS_CLIMB) the hero finds Santa locked in a cell in Krampus's
 * chamber. He can't be let out yet: Krampus has the key.</li>
 * <li>SANTA_RESCUE: Krampus is the Krampling now, and the key's in his fur. He won't hand it
 * over... until Tinker's cookies come out. Feed him one, take the key down to the cell.</li>
 * <li>SANTA_ESCAPE: everyone walks out together (Santa melts the gate on the way) to the
 * sleigh on the ice, where Bolt has been patching her up. Then on to STAR_FLIGHT.</li>
 * </ol>
 */
public final class SantaRescue {
	public static final String SANTA_TAG = "mythica_santa";
	static final String KEY_NAME = "Santa's Cell Key";
	private static final String BOLT_TAG = Finale.TAG + "_bolt";

	private static int beatTicks;
	private static int arriveT = -1;
	private static int gateT = -1;

	private SantaRescue() {
	}

	public static void register() {
		StoryDirector.checklist(StoryBeat.SANTA_RESCUE, server -> {
			ServerPlayer hero = StoryDirector.hero(server);
			boolean fed = StoryData.get(server).flag("san_key") != 0;
			return StoryDirector.items(
					fed, "Feed the Krampling a cookie",
					hero != null && hasKey(hero), "Pick up Santa's key",
					false, "Unlock Santa's cell (right-click it with the key)");
		});
		// the cell opens when you use the key on it (right-click the door, or anywhere close by)
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, world, hand, hit) ->
				useKey(player, hand) ? net.minecraft.world.InteractionResult.SUCCESS : net.minecraft.world.InteractionResult.PASS);
		net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, world, hand) ->
				useKey(player, hand) ? net.minecraft.world.InteractionResult.SUCCESS : net.minecraft.world.InteractionResult.PASS);
		StoryDirector.handle(StoryBeat.SANTA_RESCUE, new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterRescue(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickRescue(server, hero);
			}

			@Override
			public void respawned(MinecraftServer server, ServerPlayer hero) {
				backTo(server, hero, true);
			}
		});
		StoryDirector.handle(StoryBeat.SANTA_ESCAPE, new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterEscape(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickEscape(server, hero);
			}

			@Override
			public void respawned(MinecraftServer server, ServerPlayer hero) {
				backTo(server, hero, false);
			}
		});
		StoryDirector.onReset(server -> {
			StoryWorld.purge(server, SANTA_TAG);
			for (ServerLevel level : server.getAllLevels()) {
				for (SantaEntity s : level.getEntities(EntityTypeTest.forClass(SantaEntity.class), s -> s.entityTags().contains(SANTA_TAG))) s.discard();
			}
			StoryData data = StoryData.get(server);
			for (String k : new String[] {"san_key", "san_gate", "san_seen"}) data.setFlag(k, 0);
		});

		// feeding the Krampling while he has Santa's key
		KramplingEntity.ON_FED = (kl, player) -> {
			if (!(player instanceof ServerPlayer hero) || !(kl.level() instanceof ServerLevel level)) return false;
			MinecraftServer server = level.getServer();
			if (StoryDirector.beat(server) != StoryBeat.SANTA_RESCUE || StoryData.get(server).flag("san_key") != 0) return false;
			StoryData.get(server).setFlag("san_key", 1);
			dropKey(level, kl.position(), hero.position());
			kl.playSound(SoundEvents.GENERIC_EAT.value(), 1.0F, 1.6F);
			StoryDirector.say(hero, "san_fed", false,
					"krampling", "*munch munch munch*... ...these are Mrs. Claus's, aren't they.",
					"krampling", "...FINE. Take your stupid key. It was too cold in my fur anyway.",
					"narrator", "The Krampling hiccups, and a little frosty key pops out.",
					"pip", "Ha! It worked! Quick, big-folk, back down to Santa's cell!");
			return true;
		};
	}

	// ================================================================== Santa

	static @Nullable SantaEntity santa(MinecraftServer server) {
		for (ServerLevel level : server.getAllLevels()) {
			List<? extends SantaEntity> list = level.getEntities(EntityTypeTest.forClass(SantaEntity.class),
					s -> s.isAlive() && s.entityTags().contains(SANTA_TAG));
			if (!list.isEmpty()) return list.getFirst();
		}
		return null;
	}

	static SantaEntity spawnSanta(ServerLevel level, Vec3 at, float yaw, int state) {
		SantaEntity old = santa(level.getServer());
		if (old != null) old.discard();
		StoryWorld.purge(level.getServer(), SANTA_TAG);
		SantaEntity s = ModEntities.SANTA.create(level, EntitySpawnReason.EVENT);
		if (s == null) throw new IllegalStateException("no santa");
		s.snapTo(at.x, at.y, at.z, yaw, 0f);
		s.setYHeadRot(yaw);
		s.setYBodyRot(yaw);
		s.addTag(SANTA_TAG);
		s.setPersistenceRequired();
		s.setState(state);
		level.addFreshEntity(s);
		return s;
	}

	/** Santa sits in his cell (spawned there if he's missing and the chamber is loaded). */
	static void ensureCaptive(MinecraftServer server, IceFortress f) {
		ServerLevel level = StoryDirector.world(server);
		Vec3 cell = f.santaCell();
		if (!StoryWorld.loadedAt(level, cell)) return;
		// a fortress built before v1.1.0 has no cell yet
		if (!level.getBlockState(BlockPos.containing(cell).above(3)).is(Blocks.SEA_LANTERN)) f.buildSantaCell(level);
		SantaEntity s = santa(server);
		Vec3 toMid = Vec3.atBottomCenterOf(f.center).subtract(cell);
		float yaw = (float) (Mth.atan2(-toMid.x, toMid.z) * Mth.RAD_TO_DEG);
		if (s == null) {
			spawnSanta(level, cell, yaw, SantaEntity.CAPTIVE);
		} else if (s.getState() == SantaEntity.CAPTIVE && s.position().distanceTo(cell) > 0.6) {
			s.snapTo(cell.x, cell.y, cell.z, yaw, 0f);
		}
	}

	/** In FORTRESS_CLIMB: the first look at Santa in his cell. */
	static void climbPast(MinecraftServer server, ServerPlayer hero, IceFortress f) {
		ensureCaptive(server, f);
		StoryData data = StoryData.get(server);
		if (data.flag("san_seen") == 0 && hero.position().distanceTo(f.santaCell()) < 9) {
			data.setFlag("san_seen", 1);
			SantaEntity s = santa(server);
			if (s != null) s.getLookControl().setLookAt(hero);
			StoryDirector.say(hero, "san_seen", false,
					"pip", "Big-folk, look! In that cage... it's SANTA!",
					"santa", "Pip? Little Pip, is that you? Oh, thank goodness. Ho... ho... oof. Forgive me, I'm a bit stiff.",
					"santa", "He keeps the key on him, the rascal. I'm not going anywhere till he's beaten.",
					"santa", "Go on up, my friend. Stop him and bring back that Star. I'll be right here. Ho ho!",
					"pip", "Hang on, Santa! We'll be back, I promise!",
					"tinker", "Steady now, big-folk. Hear those bells up there? He's right above us.");
		}
	}

	// ================================================================== the key

	static ItemStack cellKey() {
		ItemStack key = new ItemStack(Items.OMINOUS_TRIAL_KEY);
		key.set(DataComponents.CUSTOM_NAME, Component.literal(KEY_NAME).withStyle(ChatFormatting.GOLD));
		return key;
	}

	private static boolean isKey(ItemStack s) {
		return s.is(Items.OMINOUS_TRIAL_KEY) && s.has(DataComponents.CUSTOM_NAME) && s.getHoverName().getString().equals(KEY_NAME);
	}

	private static boolean hasKey(ServerPlayer hero) {
		return hero.getInventory().contains(SantaRescue::isKey);
	}

	private static void takeKey(ServerPlayer hero) {
		var inv = hero.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) if (isKey(inv.getItem(i))) inv.setItem(i, ItemStack.EMPTY);
	}

	private static void dropKey(ServerLevel level, Vec3 at, Vec3 toward) {
		ItemEntity key = new ItemEntity(level, at.x, at.y + 0.8, at.z, cellKey());
		key.setGlowingTag(true);
		key.setUnlimitedLifetime();
		Vec3 v = toward.subtract(at).multiply(1, 0, 1).normalize().scale(0.18);
		key.setDeltaMovement(v.x, 0.3, v.z);
		level.addFreshEntity(key);
		level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y + 0.8, at.z, 20, 0.3, 0.3, 0.3, 0.05);
		level.playSound(null, BlockPos.containing(at), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.5F, 1.4F);
	}

	private static boolean keyLying(ServerLevel level) {
		return !level.getEntities(EntityTypeTest.forClass(ItemEntity.class), i -> i.isAlive() && isKey(i.getItem())).isEmpty();
	}

	private static void give(ServerPlayer hero, ItemStack stack) {
		if (!hero.getInventory().add(stack)) hero.level().addFreshEntity(new ItemEntity(hero.level(), hero.getX(), hero.getY() + 0.5, hero.getZ(), stack));
	}

	private static @Nullable KramplingEntity krampling(ServerLevel level) {
		List<? extends KramplingEntity> list = level.getEntities(EntityTypeTest.forClass(KramplingEntity.class),
				e -> e.isAlive() && e.entityTags().contains(FinaleBoss.KRAMPLING_TAG));
		return list.isEmpty() ? null : list.getFirst();
	}

	private static KramplingEntity ensureKrampling(ServerLevel level, Vec3 at) {
		KramplingEntity kl = krampling(level);
		if (kl != null) return kl;
		kl = ModEntities.KRAMPLING.create(level, EntitySpawnReason.EVENT);
		if (kl == null) throw new IllegalStateException("no krampling");
		kl.snapTo(at.x, at.y, at.z, 0f, 0f);
		kl.addTag(FinaleBoss.KRAMPLING_TAG);
		kl.setPersistenceRequired();
		level.addFreshEntity(kl);
		return kl;
	}

	// ================================================================== SANTA_RESCUE

	private static void enterRescue(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		ServerLevel level = StoryDirector.world(server);
		IceFortress f = Finale.fortress(server, hero);
		StoryData data = StoryData.get(server);
		if (jumped) {
			FinaleBoss.setUp(server, hero, true);
			FinaleBoss.shatterAll(server, f);
			FinaleBoss.cleanUp(server);
			ensureKrampling(level, f.krampusSpot()).sulk(200);
		}
		data.setFlag("san_key", 0);
		for (int i : new int[] {Finale.WICK, Finale.TINKER}) {
			ElfEntity e = Finale.elf(level, i);
			if (e != null) e.setNoAi(false);
		}
		give(hero, new ItemStack(Items.COOKIE, 3));
		hero.sendSystemMessage(Component.literal("✦ Grandpa Tinker presses three of Mrs. Claus's cookies into your hand.").withStyle(ChatFormatting.GOLD));
		StoryDirector.say(hero, "san_rescue", false,
				"pip", "All five pieces of the Star! We DID it!",
				"pip", "...and now we can let Santa out! Hey, Krampling! Where's the key?",
				"krampling", "In my fur. And you're NOT having it. Not EVER. Nyeh!",
				"tinker", "Hmph. Nobody can say no to Mrs. Claus's cookies, lad. Here, big-folk: try him with one of these.");
	}

	private static void tickRescue(MinecraftServer server, ServerPlayer hero) {
		ServerLevel level = StoryDirector.world(server);
		if (hero.level() != level) return;
		beatTicks++;
		IceFortress f = Finale.fortressIfBuilt(server);
		if (f == null) return;
		StoryData data = StoryData.get(server);
		if (beatTicks % 20 == 0) {
			ensureCaptive(server, f);
			if (StoryWorld.loadedAt(level, f.krampusSpot()) && krampling(level) == null) ensureKrampling(level, f.krampusSpot());
		}
		Finale.follow(server, hero, f);
		boolean key = hasKey(hero);
		// lost the key somehow (or never picked it up and it's gone): the Krampling coughs up another
		if (data.flag("san_key") == 1 && !key && beatTicks % 100 == 0 && !keyLying(level)) {
			KramplingEntity kl = krampling(level);
			dropKey(level, kl != null ? kl.position() : hero.position(), hero.position());
		}
		// out of cookies before he's had one
		if (data.flag("san_key") == 0 && beatTicks % 600 == 300 && !hero.getInventory().contains(s -> s.has(DataComponents.FOOD))) {
			give(hero, new ItemStack(Items.COOKIE));
			hero.sendSystemMessage(Component.literal("✦ Tinker slips you another cookie. \"Go on, lad. He's only little.\"").withStyle(ChatFormatting.GOLD));
		}
		if (beatTicks % 300 == 150) {
			String hint = data.flag("san_key") == 0 ? "Feed the Krampling a cookie (use it on him)" : key ? "Take the key down to Santa's cell" : "Pick up Santa's key!";
			hero.sendOverlayMessage(Component.literal(hint).withStyle(ChatFormatting.GOLD));
		}
		if (key && hero.position().distanceTo(f.santaCell()) < 6 && beatTicks % 20 == 10) {
			hero.sendOverlayMessage(Component.literal("Hold Santa's key and right-click the cell door").withStyle(ChatFormatting.GOLD));
		}
	}

	/** Right-click with Santa's key in hand by the cell: it opens. */
	private static boolean useKey(net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
		if (!isKey(player.getItemInHand(hand))) return false;
		if (!(player instanceof ServerPlayer hero)) return false;   // the client: the server decides
		MinecraftServer server = hero.level().getServer();
		if (StoryDirector.beat(server) != StoryBeat.SANTA_RESCUE || hero.level() != StoryDirector.world(server)) return false;
		IceFortress f = Finale.fortress(server, hero);
		if (hero.position().distanceTo(f.santaCell()) > 5.5) {
			hero.sendOverlayMessage(Component.literal("Take the key to Santa's cell").withStyle(ChatFormatting.GOLD));
			return true;
		}
		openCell(server, hero, f);
		return true;
	}

	private static void openCell(MinecraftServer server, ServerPlayer hero, IceFortress f) {
		ServerLevel level = StoryDirector.world(server);
		takeKey(hero);
		for (BlockPos b : f.santaDoor()) {
			level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
			level.sendParticles(ParticleTypes.SNOWFLAKE, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.02);
		}
		level.playSound(null, BlockPos.containing(f.santaCell()), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.5F, 0.8F);
		level.playSound(null, BlockPos.containing(f.santaCell()), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 1.0F, 1.2F);
		SantaEntity s = santa(server);
		if (s == null) s = spawnSanta(level, f.santaCell(), 0f, SantaEntity.FREE);
		s.setState(SantaEntity.FREE);
		s.laugh();
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, s.getX(), s.getY() + 1.2, s.getZ(), 20, 0.5, 0.8, 0.5, 0.05);
		StoryDirector.say(hero, "san_free", false,
				"santa", "Ho... ho ho HO! Free at last! Thank you, my friend. Thank you ALL.",
				"santa", "Pip, my boy, look at you, all grown up and saving Christmas! And Chico... I'd know that snort anywhere.",
				"chico", "*happy snort*",
				"pip", "Santa, we've got the whole Star! But the sleigh crashed out on the ice. Bolt went to fix her.",
				"santa", "Then let's not keep her waiting. Lead the way, my friend: down we go!");
		StoryDirector.advance(server);
	}

	// ================================================================== SANTA_ESCAPE

	private static void enterEscape(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		arriveT = -1;
		gateT = -1;
		ServerLevel level = StoryDirector.world(server);
		IceFortress f = Finale.fortress(server, hero);
		StoryData data = StoryData.get(server);
		if (jumped) {
			Vec3 cell = f.santaCell();
			Vec3 at = cell.add(Vec3.atBottomCenterOf(f.center).subtract(cell).multiply(1, 0, 1).normalize().scale(2.5));
			FinaleBoss.setUp(server, hero, true);
			FinaleBoss.shatterAll(server, f);
			FinaleBoss.cleanUp(server);
			hero.teleportTo(level, at.x, at.y, at.z, Set.of(), hero.getYRot(), 0f, true);
			for (BlockPos b : f.santaDoor()) level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
			spawnSanta(level, at.add(0.8, 0, 0.8), 0f, SantaEntity.FREE);
			ensureKrampling(level, at.add(-1, 0, 1));
			for (int i : new int[] {Finale.WICK, Finale.TINKER}) {
				ElfEntity e = Finale.elf(level, i);
				if (e != null) {
					e.setNoAi(false);
					e.snapTo(at.x, at.y, at.z, 0f, 0f);
				}
			}
			data.setFlag("san_gate", 0);
		}
		// the sleigh, patched up on the ice where she crashed, with the team back in harness and
		// Bolt still tinkering with her
		SleighEntity s = parkedSleigh(server, f);
		if (s != null) {
			s.setMode(SleighEntity.MODE_READY);
			Chapter4.harness(s, false);
			ensureBolt(level, s);
		}
	}

	/** The sleigh where it crashed (respawned there if missing), ready to go. */
	static @Nullable SleighEntity parkedSleigh(MinecraftServer server, IceFortress f) {
		ServerLevel level = StoryDirector.world(server);
		Vec3 spot = f.crashSpot();
		if (!StoryWorld.loadedAt(level, spot)) return Chapter4.sleigh(server);
		spot = new Vec3(spot.x, Prologue.surface(level, Mth.floor(spot.x), Mth.floor(spot.z)).getY(), spot.z);
		SleighEntity s = Chapter4.sleigh(server);
		Vec3 home = Vec3.atBottomCenterOf(f.center);
		Vec3 away = spot.subtract(home).multiply(1, 0, 1).normalize();
		float yaw = (float) (Mth.atan2(-away.x, away.z) * Mth.RAD_TO_DEG);
		if (s == null) {
			s = ModEntities.SLEIGH.create(level, EntitySpawnReason.EVENT);
			if (s == null) return null;
			s.addTag(Prologue.TAG);
			s.snapTo(spot.x, spot.y, spot.z, yaw, 0f);
			level.addFreshEntity(s);
		} else if (s.position().distanceTo(spot) > 20) {
			s.snapTo(spot.x, spot.y, spot.z, yaw, 0f);
		}
		for (int i = 0; i < Chapter4.NAMES.length; i++) {
			if (Chapter4.reindeer(level, i) == null) Chapter4.spawnReindeer(level, i, s.position(), s.getYRot());
		}
		return s;
	}

	private static @Nullable ElfEntity bolt(ServerLevel level) {
		List<? extends ElfEntity> list = level.getEntities(EntityTypeTest.forClass(ElfEntity.class),
				e -> e.isAlive() && e.entityTags().contains(BOLT_TAG));
		return list.isEmpty() ? null : list.getFirst();
	}

	private static void ensureBolt(ServerLevel level, SleighEntity s) {
		ElfEntity b = bolt(level);
		Vec3 side = new Vec3(Mth.cos(s.getYRot() * Mth.DEG_TO_RAD), 0, Mth.sin(s.getYRot() * Mth.DEG_TO_RAD));
		Vec3 at = s.position().add(side.scale(2.2));
		if (b == null) {
			b = ModEntities.ELF.create(level, EntitySpawnReason.EVENT);
			if (b == null) return;
			Object[] c = Finale.CAPTIVES[Finale.BOLT];
			b.setup((boolean) c[2], (int) c[3], level.getRandom());
			b.setElfName((String) c[1]);
			b.addTag(Finale.TAG);
			b.addTag(BOLT_TAG);
			b.setPersistenceRequired();
			b.snapTo(at.x, s.getY(), at.z, s.getYRot() + 90, 0f);
			level.addFreshEntity(b);
		}
		b.setNoAi(true);
		b.startWork(20 * 60 * 10);
	}

	/** Who walks out with the hero: Santa, Wick, Tinker, the Nutcracker and the Krampling. */
	private static List<Mob> party(MinecraftServer server) {
		ServerLevel level = StoryDirector.world(server);
		List<Mob> list = new ArrayList<>();
		SantaEntity s = santa(server);
		if (s != null) list.add(s);
		for (int i : new int[] {Finale.TINKER, Finale.WICK}) {
			ElfEntity e = Finale.elf(level, i);
			if (e != null) list.add(e);
		}
		list.addAll(Finale.finaleMobs(level, Finale.TAG + "_nutcracker"));
		KramplingEntity kl = krampling(level);
		if (kl != null) list.add(kl);
		return list;
	}

	/** A step behind the hero; anyone left behind (stairs!) catches up. */
	private static void escort(ServerLevel level, ServerPlayer hero, List<Mob> party) {
		if (level.getGameTime() % 10 != 0) return;
		int k = 0;
		for (Mob m : party) {
			k++;
			m.setNoAi(false);
			double d = m.distanceTo(hero);
			if (d > 16 || Math.abs(m.getY() - hero.getY()) > 4) {
				Vec3 back = hero.position().subtract(hero.getLookAngle().multiply(1, 0, 1).normalize().scale(1.5 + k * 0.8));
				BlockPos p = BlockPos.containing(back);
				boolean clear = level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir() && level.getBlockState(p.above(2)).isAir()
						&& !level.getBlockState(p.below()).isAir();
				Vec3 to = clear ? back : hero.position();
				m.snapTo(to.x, clear ? hero.getY() : to.y, to.z, hero.getYRot(), 0f);
				m.getNavigation().stop();
				level.sendParticles(ParticleTypes.SNOWFLAKE, to.x, hero.getY() + 0.5, to.z, 6, 0.3, 0.5, 0.3, 0.02);
			} else if (d > 3.5 + k * 0.7) {
				m.getNavigation().moveTo(hero, m instanceof SantaEntity ? 1.25 : 1.1);
			} else {
				m.getNavigation().stop();
			}
			if (m instanceof com.mythica.entity.NutcrackerEntity n) n.setPost(hero.blockPosition());
		}
	}

	private static void tickEscape(MinecraftServer server, ServerPlayer hero) {
		ServerLevel level = StoryDirector.world(server);
		if (hero.level() != level) return;
		beatTicks++;
		IceFortress f = Finale.fortressIfBuilt(server);
		if (f == null) return;
		StoryData data = StoryData.get(server);
		SantaEntity santa = santa(server);
		if (santa == null && beatTicks % 20 == 0) {
			santa = spawnSanta(level, hero.position(), hero.getYRot(), SantaEntity.FREE);
		}
		List<Mob> party = party(server);
		if (arriveT < 0) escort(level, hero, party);

		// Santa melts the gate (once anyone's in the courtyard near it, or already outside)
		double fromMiddle = hero.position().subtract(Vec3.atBottomCenterOf(f.center)).horizontalDistance();
		if (data.flag("san_gate") == 0 && gateT < 0
				&& (hero.position().distanceTo(f.gateInside()) < 9 || fromMiddle > IceFortress.WALL_R + 2)) {
			gateT = 0;
			if (santa != null) {
				santa.setState(SantaEntity.CASTING);
				santa.getLookControl().setLookAt(Vec3.atCenterOf(f.gateBars().get(f.gateBars().size() / 2)));
			}
			if (fromMiddle <= IceFortress.WALL_R + 2) {
				StoryDirector.say(hero, "san_gate", false, "santa", "Barred, is it? Allow me. Ho... ho... HO!");
			}
		}
		if (gateT >= 0) {
			gateT++;
			List<BlockPos> bars = f.gateBars();
			if (gateT % 2 == 0) {
				BlockPos b = bars.get(level.getRandom().nextInt(bars.size()));
				level.sendParticles(ParticleTypes.END_ROD, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.05);
			}
			if (gateT == 40) {
				for (BlockPos b : bars) {
					if (level.getBlockState(b).is(Blocks.IRON_BARS)) level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
				}
				Vec3 mid = Vec3.atCenterOf(bars.get(bars.size() / 2));
				level.sendParticles(ParticleTypes.FIREWORK, mid.x, mid.y, mid.z, 80, 2.0, 3.0, 2.0, 0.1);
				level.sendParticles(ParticleTypes.SNOWFLAKE, mid.x, mid.y, mid.z, 80, 2.0, 3.0, 2.0, 0.1);
				level.playSound(null, BlockPos.containing(mid), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 3.0F, 1.2F);
				level.playSound(null, BlockPos.containing(mid), SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 2.0F, 0.6F);
				data.setFlag("san_gate", 1);
				if (santa != null) {
					santa.setState(SantaEntity.FREE);
					santa.cheer();
				}
				gateT = -1;
			}
		}

		SleighEntity s = beatTicks % 20 == 0 ? parkedSleigh(server, f) : Chapter4.sleigh(server);
		if (s == null) return;
		if (beatTicks % 20 == 0) {
			s.setMode(SleighEntity.MODE_READY);
			ensureBolt(level, s);
		}
		if (beatTicks % 400 == 200 && arriveT < 0) {
			hero.sendOverlayMessage(Component.literal("Lead Santa out of the fortress to the sleigh").withStyle(ChatFormatting.GOLD));
		}
		// at the sleigh: Bolt reports, Santa takes the reins, off we go
		if (arriveT < 0 && hero.position().subtract(s.position()).horizontalDistance() < 10) {
			arriveT = 0;
			if (santa != null && santa.distanceTo(s) > 8) {
				Vec3 at = s.position().add(hero.position().subtract(s.position()).normalize().scale(3));
				santa.snapTo(at.x, s.getY(), at.z, 0f, 0f);
			}
			ElfEntity b = bolt(level);
			if (b != null) {
				b.stopWork();
				b.cheer();
			}
			if (santa != null) santa.wave();
			StoryDirector.say(hero, "san_sleigh", false,
					"bolt", "SANTA! You're safe! She's all patched up, sir: glue, string, and a LOT of hope.",
					"santa", "Splendid work, Bolt! Everybody in the back, now. Yes, you too, little grump.",
					"krampling", "*grumble grumble*",
					"santa", "Flurry! Bramble! Nova! Pepper! Sleet! We're going HOME!");
		}
		if (arriveT >= 0) {
			arriveT++;
			if (santa != null) santa.getNavigation().moveTo(s, 1.2);
			if (arriveT == 120) StoryDirector.advance(server);
		}
	}

	/** Died here: back at the cell (rescue) or at the keep door (escape). */
	private static void backTo(MinecraftServer server, ServerPlayer hero, boolean rescue) {
		IceFortress f = Finale.fortressIfBuilt(server);
		if (f == null) return;
		ServerLevel level = StoryDirector.world(server);
		Vec3 at = rescue ? FinaleBoss.safeSpot(f) : f.doorFront();
		hero.teleportTo(level, at.x, at.y, at.z, Set.of(), hero.getYRot(), 0f, true);
		hero.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
	}
}
