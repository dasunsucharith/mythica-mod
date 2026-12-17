package com.mythica.story;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.mythica.entity.ElfEntity;
import com.mythica.entity.FrostGoblinEntity;
import com.mythica.entity.ModEntities;
import com.mythica.entity.NutcrackerEntity;
import com.mythica.entity.PipEntity;
import com.mythica.entity.PugEntity;
import com.mythica.entity.ShadowImpEntity;
import com.mythica.northpole.worldgen.IceFortress;
import com.mythica.sound.ModSounds;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

/**
 * The Finale, "Krampus's Ice Fortress" (first half: getting in and the rescue):
 *
 * <ol>
 * <li>FORTRESS_ENTER: from the calendar (the reindeer fly you back) or by walking up to the
 * gate. The gate is barred, so Chico sniffs out a soft drift by the wall and digs a tunnel under
 * it into the courtyard.</li>
 * <li>FORTRESS_BARRACKS: goblins in two ice barracks. The last one drops the Frost Key, and
 * the key melts the ice plugging the keep's door.</li>
 * <li>FORTRESS_CAGES: the dark Hall of Cages. Pull each cage's lever: Wick first (he lights the
 * hall), two levers are guarded by Shadow Imps, two are frozen in ice (break it), and Tinker's
 * Krampus-lock needs Bolt to pick it. The freed elves head home through the tunnel; Wick and
 * Tinker stay, and Tinker winds up a Nutcracker to come along.</li>
 * <li>FORTRESS_CLIMB: up the spiral stair. The hoard floor is an imp ambush in the dark until
 * Wick's lanterns are lit. At the roof, the bells ring and Krampus is waiting.</li>
 * </ol>
 * The fight and the ending are in {@link FinaleBoss}.
 */
public final class Finale {
	static final String TAG = "mythica_finale";
	static final String ELF_TAG = "mythica_fin_elf_";
	static final String GUARD_TAG = "mythica_fin_guard_";
	static final String GOBLIN_TAG = "mythica_fin_goblin";
	static final String AMBUSH_TAG = "mythica_fin_ambush";
	static final String KEY_NAME = "Krampus's Frost Key";

	/** The six snatched elves, by cage: id, name, female, job. */
	static final Object[][] CAPTIVES = {
			{"wick", "Wick", false, ElfEntity.LAMPLIGHTER},
			{"sprig", "Sprig", false, ElfEntity.WRAPPER},
			{"nutmeg", "Nutmeg", true, ElfEntity.BAKER},
			{"tinker", "Tinker", false, ElfEntity.TOYMAKER},
			{"button", "Button", false, ElfEntity.TOYMAKER},
			{"bolt", "Bolt", true, ElfEntity.MECHANIC}};
	static final int WICK = 0, TINKER = 3, BOLT = 5;
	private static final int[] GUARDED = {1, 5};
	private static final int[] FROZEN = {2, 4};

	private static int beatTicks;
	private static int digT = -1;
	private static @Nullable Vec3 lastGoblin;
	/** For the checklist. */
	private static int goblinsLeft = -1;
	private static int lightT = -1, hoardLightT = -1, pickT = -1;
	private static final java.util.Map<java.util.UUID, Integer> FREED_AT = new java.util.HashMap<>();

	private Finale() {
	}

	public static void register() {
		StoryDirector.handle(StoryBeat.FORTRESS_ENTER, new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterFortress(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickEnter(server, hero);
			}

			@Override
			public void respawned(MinecraftServer server, ServerPlayer hero) {
				checkpoint(server, hero);
			}
		});
		StoryDirector.checklist(StoryBeat.FORTRESS_BARRACKS, server -> {
			ServerPlayer hero = StoryDirector.hero(server);
			boolean key = hero != null && hasKey(hero);
			return StoryDirector.items(
					goblinsLeft == 0, goblinsLeft == 0 ? "Beat the barracks goblins" : "Beat the barracks goblins (" + goblinsLeft + " left)",
					key, "Pick up the Frost Key",
					false, "Open the keep door with it");
		});
		StoryDirector.checklist(StoryBeat.FORTRESS_CAGES, server -> {
			StoryData data = StoryData.get(server);
			Object[] items = new Object[CAPTIVES.length * 2];
			for (int i = 0; i < CAPTIVES.length; i++) {
				items[i * 2] = data.flag("fin_cage" + i) != 0;
				items[i * 2 + 1] = "Free " + CAPTIVES[i][1];
			}
			return StoryDirector.items(items);
		});
		StoryDirector.handle(StoryBeat.FORTRESS_BARRACKS, new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterBarracks(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickBarracks(server, hero);
			}

			@Override
			public void respawned(MinecraftServer server, ServerPlayer hero) {
				checkpoint(server, hero);
			}
		});
		StoryDirector.handle(StoryBeat.FORTRESS_CAGES, new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterCages(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickCages(server, hero);
			}

			@Override
			public void respawned(MinecraftServer server, ServerPlayer hero) {
				checkpoint(server, hero);
			}
		});
		StoryDirector.handle(StoryBeat.FORTRESS_CLIMB, new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterClimb(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickClimb(server, hero);
			}

			@Override
			public void respawned(MinecraftServer server, ServerPlayer hero) {
				checkpoint(server, hero);
			}
		});
		StoryDirector.onReset(Finale::reset);

		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (world instanceof ServerLevel level && player instanceof ServerPlayer sp) {
				MinecraftServer server = level.getServer();
				if (StoryDirector.beat(server) == StoryBeat.FORTRESS_CAGES && level == StoryDirector.world(server)) {
					IceFortress f = fortressIfBuilt(server);
					if (f != null) {
						for (int i = 0; i < f.cageCount(); i++) {
							if (hit.getBlockPos().equals(f.cageLever(i))) {
								leverPulled(server, sp, f, i);
								return InteractionResult.SUCCESS;
							}
						}
					}
				}
			}
			return InteractionResult.PASS;
		});
	}

	// ================================================================== starting

	/** Tapping the calendar once Chapter 4 is over starts the Finale (the reindeer fly you there). */
	public static boolean onCalendarTapped(ServerLevel level, ServerPlayer player) {
		MinecraftServer server = level.getServer();
		if (StoryDirector.beat(server) != StoryBeat.CHAPTER_4_DONE || StoryData.get(server).flag("ch4_outro") < 2) return false;
		StoryDirector.setBeat(server, StoryBeat.FORTRESS_ENTER, false);
		return true;
	}

	/** Walking up to the gate after Chapter 4 also starts it. */
	static void checkStartAtGate(MinecraftServer server, ServerPlayer hero) {
		IceFortress f = fortressIfBuilt(server);
		if (f == null || hero.level() != StoryDirector.world(server)) return;
		if (hero.position().distanceTo(f.gate()) < 14) StoryDirector.setBeat(server, StoryBeat.FORTRESS_ENTER, false);
	}

	static @Nullable IceFortress fortressIfBuilt(MinecraftServer server) {
		StoryData data = StoryData.get(server);
		BlockPos c = data.location("fortress");
		return c == null ? null : new IceFortress(c, data.flag("fortress_angle") / 10.0);
	}

	static IceFortress fortress(MinecraftServer server, ServerPlayer hero) {
		IceFortress f = fortressIfBuilt(server);
		return f != null ? f : Chapter4.fortress(server, hero.position());
	}

	// ================================================================== FORTRESS_ENTER

	private static void enterFortress(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		digT = -1;
		ServerLevel level = StoryDirector.world(server);
		StoryData data = StoryData.get(server);
		removeFinaleMobs(server);
		FinaleBoss.cleanUp(server);
		Chapter4.deliverPendingFragment(server, hero);
		IceFortress f = fortress(server, hero);
		f.buildInterior(level, level.getRandom());
		data.setFlag("fin_tunnel", 0);
		data.setFlag("fin_ambush", 0);
		for (int i = 0; i < CAPTIVES.length; i++) data.setFlag("fin_cage" + i, 0);
		spawnCaptives(server, f);
		night(server);
		boolean far = hero.level() != level || hero.position().distanceTo(f.gate()) > 90;
		if (far || jumped) {
			Vec3 out = f.gate().subtract(Vec3.atBottomCenterOf(f.center)).normalize();
			Vec3 at = f.gate().add(out.scale(10));
			at = new Vec3(at.x, Prologue.surface(level, Mth.floor(at.x), Mth.floor(at.z)).getY(), at.z);
			float yaw = (float) (Mth.atan2(out.x, -out.z) * Mth.RAD_TO_DEG);
			hero.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0));
			hero.teleportTo(level, at.x, at.y, at.z, Set.of(), yaw, 0f, true);
			if (!jumped) {
				hero.sendSystemMessage(Component.literal("✦ Juniper and the reindeer fly you back across the frozen sea, to Krampus's gate...")
						.withStyle(ChatFormatting.GOLD));
			}
		}
		Prologue.companionPip(hero);
		Prologue.giveGear(hero);
		Prologue.chico(hero, true);
		StoryDirector.say(hero, "fin_start", false,
				"pip", "There it is. Krampus's Ice Fortress...",
				"pip", "The gate's barred shut. Even I can't pick a lock that size. Chico, any bright ideas?",
				"chico", "*sniff sniff* ...*sniff sniff sniff* WOOF!",
				"pip", "He's found something by the wall! Follow him!");
	}

	private static void spawnCaptives(MinecraftServer server, IceFortress f) {
		ServerLevel level = StoryDirector.world(server);
		for (int i = 0; i < CAPTIVES.length; i++) {
			if (StoryData.get(server).flag("fin_cage" + i) != 0 || elf(level, i) != null) continue;
			ElfEntity e = ModEntities.ELF.create(level, EntitySpawnReason.EVENT);
			if (e == null) continue;
			e.setup((boolean) CAPTIVES[i][2], (int) CAPTIVES[i][3], level.getRandom());
			e.setElfName((String) CAPTIVES[i][1]);
			Vec3 at = f.cell(i);
			Vec3 toMid = Vec3.atBottomCenterOf(f.center).subtract(at);
			e.snapTo(at.x, at.y, at.z, (float) (Mth.atan2(-toMid.x, toMid.z) * Mth.RAD_TO_DEG), 0f);
			e.addTag(TAG);
			e.addTag(ELF_TAG + i);
			e.setPersistenceRequired();
			e.setNoAi(true);
			level.addFreshEntity(e);
		}
		for (int i : FROZEN) {
			if (StoryData.get(server).flag("fin_cage" + i) == 0) level.setBlock(f.cageLever(i), Blocks.BLUE_ICE.defaultBlockState(), 3);
		}
	}

	static @Nullable ElfEntity elf(ServerLevel level, int i) {
		List<? extends ElfEntity> list = level.getEntities(EntityTypeTest.forClass(ElfEntity.class),
				e -> e.isAlive() && e.entityTags().contains(ELF_TAG + i));
		return list.isEmpty() ? null : list.getFirst();
	}

	private static void tickEnter(MinecraftServer server, ServerPlayer hero) {
		ServerLevel level = StoryDirector.world(server);
		if (hero.level() != level) return;
		beatTicks++;
		IceFortress f = fortress(server, hero);
		StoryData data = StoryData.get(server);
		PugEntity chico = Prologue.chico(hero, beatTicks % 200 == 0);
		Vec3 spot = f.tunnelOutside();
		if (data.flag("fin_tunnel") == 0) {
			if (digT < 0) {
				if (chico != null && beatTicks % 40 == 0) {
					if (chico.position().distanceTo(spot) > 3) chico.leadTo(BlockPos.containing(spot), hero);
				}
				if (hero.position().distanceTo(spot) < 7 && chico != null && chico.position().distanceTo(spot) < 4) {
					digT = 0;
					chico.stopLeading();
					StoryDirector.say(hero, "fin_dig", false,
							"pip", "Soft snow right up against the wall... Chico, you're a GENIUS!",
							"chico", "*dig dig dig dig dig*");
				}
				if (beatTicks % 1200 == 600) {
					StoryDirector.say(hero, "fin_dig_hint", false, "pip", "Follow Chico! He's sniffing along the wall.");
				}
			} else {
				digT++;
				if (chico != null) {
					chico.getNavigation().stop();
					chico.snapTo(spot.x, spot.y, spot.z, chico.getYRot(), 0f);
					if (digT % 4 == 0) {
						level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState()),
								spot.x, spot.y + 0.3, spot.z, 12, 0.4, 0.2, 0.4, 0.15);
						level.playSound(null, BlockPos.containing(spot), SoundEvents.SHOVEL_FLATTEN.value(), SoundSource.NEUTRAL, 1.0F, 1.2F);
					}
				}
				if (digT == 80) {
					f.digTunnel(level);
					data.setFlag("fin_tunnel", 1);
					if (chico != null) chico.bark();
					StoryDirector.say(hero, "fin_tunnel", false,
							"pip", "A tunnel, right under the wall! Quietly now, big-folk... in we go.");
				}
			}
		} else if (f.inCourtyard(hero.position())) {
			StoryDirector.advance(server);
		}
	}

	// ================================================================== FORTRESS_BARRACKS

	private static void enterBarracks(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		lastGoblin = null;
		ServerLevel level = StoryDirector.world(server);
		IceFortress f = fortress(server, hero);
		if (jumped) jumpSetup(server, hero, f, f.tunnelInside());
		StoryWorld.purge(server, GOBLIN_TAG);
		for (Mob m : finaleMobs(level, GOBLIN_TAG)) m.discard();
		for (BlockPos b : f.barracks()) {
			for (int k = 0; k < 4; k++) {
				FrostGoblinEntity g = ModEntities.FROST_GOBLIN.create(level, EntitySpawnReason.EVENT);
				if (g == null) continue;
				g.snapTo(b.getX() + 0.5 + (k % 2) * 1.5 - 0.75, b.getY(), b.getZ() + 0.5 + (k / 2) * 1.5 - 0.75, level.getRandom().nextFloat() * 360, 0f);
				g.addTag(TAG);
				g.addTag(GOBLIN_TAG);
				g.addTag(Chapter1.CAVE_TAG);
				g.setPersistenceRequired();
				level.addFreshEntity(g);
			}
		}
		StoryDirector.say(hero, "fin_courtyard", false,
				"pip", "We're in! Shh... see those huts? Goblin barracks.",
				"pip", "And the keep door's frozen solid. One of those goblins must have the key. Let's go and ask them. Politely.",
				"chico", "*grrr*");
	}

	private static void tickBarracks(MinecraftServer server, ServerPlayer hero) {
		ServerLevel level = StoryDirector.world(server);
		if (hero.level() != level) return;
		beatTicks++;
		IceFortress f = fortress(server, hero);
		List<Mob> goblins = finaleMobs(level, GOBLIN_TAG);
		goblinsLeft = goblins.size();
		if (beatTicks % 40 == 0) {
			StoryWorld.rescueStragglers(level, goblins, List.of(f.doorFront(), f.tunnelInside()), 2);
			// any stranded up on the walls or the keep roof come back down to the courtyard
			for (Mob g : goblins) {
				if (g.getY() < f.tunnelInside().y + 8) continue;
				BlockPos b = f.barracks().get(g.getId() & 1);
				g.snapTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5, g.getYRot(), 0f);
				g.getNavigation().stop();
				g.fallDistance = 0;
				level.sendParticles(ParticleTypes.POOF, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 10, 0.3, 0.4, 0.3, 0.02);
			}
		}
		for (Mob g : goblins) {
			if (g.distanceTo(hero) < 20 && g.getTarget() == null) g.setTarget(hero);
			lastGoblin = g.position();
		}
		boolean hasKey = hasKey(hero);
		boolean keyAround = !level.getEntities(EntityTypeTest.forClass(ItemEntity.class), i -> i.isAlive() && isKey(i.getItem())).isEmpty();
		if (goblins.isEmpty() && !hasKey && !keyAround) {
			Vec3 at = lastGoblin != null ? lastGoblin : Vec3.atCenterOf(f.barracks().getFirst());
			ItemEntity key = new ItemEntity(level, at.x, at.y + 0.5, at.z, frostKey());
			key.setGlowingTag(true);
			key.setUnlimitedLifetime();
			level.addFreshEntity(key);
			level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 0.8, at.z, 20, 0.3, 0.4, 0.3, 0.05);
			StoryDirector.say(hero, "fin_key_drop", false,
					"pip", "Something shiny fell out of that goblin's pocket... a KEY! Grab it!");
		}
		if (goblins.isEmpty() && beatTicks % 20 == 0) {
			hero.sendOverlayMessage(Component.literal(hasKey ? "Take the Frost Key to the keep door" : "Pick up the Frost Key")
					.withStyle(ChatFormatting.AQUA));
		} else if (beatTicks % 20 == 0) {
			hero.sendOverlayMessage(Component.literal("Goblins left in the barracks: " + goblins.size()).withStyle(ChatFormatting.GOLD));
		}
		if (hasKey && hero.position().distanceTo(f.doorFront()) < 5) {
			takeKey(hero);
			for (BlockPos b : f.keepDoor()) {
				if (level.getBlockState(b).is(Blocks.BLUE_ICE)) {
					level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
					level.sendParticles(ParticleTypes.CLOUD, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.02);
				}
			}
			level.playSound(null, BlockPos.containing(f.doorFront()), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.5F, 0.8F);
			level.playSound(null, BlockPos.containing(f.doorFront()), SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 1.5F, 0.7F);
			hero.sendSystemMessage(Component.literal("✦ The Frost Key melts into the lock, and the ice in the doorway melts away.").withStyle(ChatFormatting.AQUA));
			StoryDirector.advance(server);
		}
	}

	static ItemStack frostKey() {
		ItemStack key = new ItemStack(Items.TRIAL_KEY);
		key.set(DataComponents.CUSTOM_NAME, Component.literal(KEY_NAME).withStyle(ChatFormatting.AQUA));
		return key;
	}

	private static boolean isKey(ItemStack s) {
		return s.is(Items.TRIAL_KEY) && s.has(DataComponents.CUSTOM_NAME) && s.getHoverName().getString().equals(KEY_NAME);
	}

	private static boolean hasKey(ServerPlayer hero) {
		return hero.getInventory().contains(Finale::isKey);
	}

	private static void takeKey(ServerPlayer hero) {
		var inv = hero.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) if (isKey(inv.getItem(i))) inv.setItem(i, ItemStack.EMPTY);
	}

	// ================================================================== FORTRESS_CAGES

	private static void enterCages(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		lightT = -1;
		pickT = -1;
		ServerLevel level = StoryDirector.world(server);
		IceFortress f = fortress(server, hero);
		if (jumped) {
			jumpSetup(server, hero, f, f.doorFront());
			for (BlockPos b : f.keepDoor()) level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
		}
		StoryWorld.purge(server, GOBLIN_TAG);
		for (Mob m : finaleMobs(level, GOBLIN_TAG)) m.discard();
		spawnCaptives(server, f);
		StoryData.get(server).setFlag("fin_guards", 0);
	}

	private static void tickCages(MinecraftServer server, ServerPlayer hero) {
		ServerLevel level = StoryDirector.world(server);
		if (hero.level() != level) return;
		beatTicks++;
		StoryData data = StoryData.get(server);
		IceFortress f = fortress(server, hero);
		boolean inside = f.inKeep(hero.position());
		if (inside && data.flag("fin_guards") == 0) {
			data.setFlag("fin_guards", 1);
			for (int i : GUARDED) {
				if (data.flag("fin_cage" + i) != 0) continue;
				ShadowImpEntity imp = ModEntities.SHADOW_IMP.create(level, EntitySpawnReason.EVENT);
				if (imp == null) continue;
				Vec3 at = Vec3.atBottomCenterOf(f.cageLever(i).below()).add(f.cell(i).subtract(Vec3.atBottomCenterOf(f.center)).normalize().scale(-1.2));
				imp.snapTo(at.x, f.center.getY() + 1, at.z, 0f, 0f);
				imp.addTag(TAG);
				imp.addTag(GUARD_TAG + i);
				imp.setPersistenceRequired();
				level.addFreshEntity(imp);
			}
			StoryDirector.say(hero, "fin_hall", false,
					"pip", "It's so dark in here... Hello? Is anybody...",
					"tinker", "Pip? PIP! Is that you, my boy?!",
					"pip", "GRANDPA! Hold on, we're getting you all out! Big-folk, pull the levers in front of the cages!",
					"wick", "Me first, if you please! Get me out and I'll have some light in here in a jiffy.");
		}
		// guards go for the hero once they spot them
		for (int i : GUARDED) {
			for (Mob g : finaleMobs(level, GUARD_TAG + i)) if (g.getTarget() == null && g.distanceTo(hero) < 10) g.setTarget(hero);
		}
		// frozen levers: break the ice and the lever's there
		for (int i : FROZEN) {
			BlockPos lp = f.cageLever(i);
			if (data.flag("fin_cage" + i) == 0 && level.getBlockState(lp).isAir()) {
				level.setBlock(lp, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR), 3);
				level.sendParticles(ParticleTypes.SNOWFLAKE, lp.getX() + 0.5, lp.getY() + 0.3, lp.getZ() + 0.5, 15, 0.3, 0.2, 0.3, 0.05);
				hero.sendOverlayMessage(Component.literal("The lever's free of the ice!").withStyle(ChatFormatting.AQUA));
			}
		}
		// Wick lights the hall, one lantern at a time
		if (lightT >= 0) {
			lightT++;
			List<BlockPos> lamps = f.hallLamps();
			ElfEntity wick = elf(level, WICK);
			if (lightT % 15 == 0 && lightT / 15 <= lamps.size()) {
				BlockPos lp = lamps.get(lightT / 15 - 1);
				level.setBlock(lp, Blocks.LANTERN.defaultBlockState(), 2);
				level.sendParticles(ParticleTypes.FLAME, lp.getX() + 0.5, lp.getY() + 0.5, lp.getZ() + 0.5, 8, 0.2, 0.2, 0.2, 0.02);
				level.playSound(null, lp, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
				if (wick != null) wick.getNavigation().moveTo(lp.getX() + 0.5, f.center.getY() + 1, lp.getZ() + 0.5, 1.0);
			}
			if (lightT / 15 > lamps.size()) lightT = -1;
		}
		int freed = 0;
		for (int i = 0; i < CAPTIVES.length; i++) if (data.flag("fin_cage" + i) != 0) freed++;
		// with the other five out, Bolt picks Krampus's lock on Tinker's cage
		if (data.flag("fin_cage" + TINKER) == 0 && freed == 5 && pickT < 0) {
			pickT = 0;
			StoryDirector.say(hero, "fin_pick", false,
					"bolt", "A Krampus lock, is it? Stand aside, everyone. Mechanic coming through!");
		}
		if (pickT >= 0 && data.flag("fin_cage" + TINKER) == 0) {
			pickT++;
			ElfEntity bolt = elf(level, BOLT);
			BlockPos lp = f.cageLever(TINKER);
			if (bolt != null && pickT % 10 == 0) bolt.getNavigation().moveTo(lp.getX() + 0.5, f.center.getY() + 1, lp.getZ() + 0.5, 1.1);
			if (pickT > 40 && pickT % 6 == 0) {
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, lp.getX() + 0.5, lp.getY() + 0.3, lp.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.05);
				level.playSound(null, lp, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.6F, 1.4F);
			}
			if (pickT == 120) free(server, hero, f, TINKER);
		}
		escapees(server, f);
		follow(server, hero, f);
		if (beatTicks % 20 == 0 && inside) {
			hero.sendOverlayMessage(Component.literal("Elves freed: " + freed + "/6").withStyle(ChatFormatting.GOLD));
		}
		if (beatTicks % 1800 == 900 && freed < 6) {
			StoryDirector.say(hero, "fin_cage_hint", false, "pip", freed == 0
					? "Pull the levers in front of the cages, big-folk! Start with Wick, he'll get some light in here."
					: "Some levers are jammed or frozen: beat the imp guarding it, or break the ice off it.");
		}
	}

	/** Someone pulled cage {@code i}'s lever. */
	static void leverPulled(MinecraftServer server, ServerPlayer hero, IceFortress f, int i) {
		ServerLevel level = StoryDirector.world(server);
		StoryData data = StoryData.get(server);
		if (data.flag("fin_cage" + i) != 0) return;
		BlockPos lp = f.cageLever(i);
		level.playSound(null, lp, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1.0F, 0.6F);
		if (i == TINKER) {
			StoryDirector.say(hero, "fin_lock", false,
					"tinker", "It won't budge, lad. That's a Krampus lock: it'd take a proper mechanic to pick it.",
					"pip", "Bolt! Bolt's a mechanic! Let's get her out first!");
			return;
		}
		for (int g : GUARDED) {
			if (g == i && !finaleMobs(level, GUARD_TAG + i).isEmpty()) {
				hero.sendOverlayMessage(Component.literal("Jammed! The imp guarding this cage has jammed the lever...").withStyle(ChatFormatting.RED));
				return;
			}
		}
		free(server, hero, f, i);
	}

	private static void free(MinecraftServer server, ServerPlayer hero, IceFortress f, int i) {
		ServerLevel level = StoryDirector.world(server);
		StoryData data = StoryData.get(server);
		data.setFlag("fin_cage" + i, 1);
		BlockPos lp = f.cageLever(i);
		BlockState lever = level.getBlockState(lp);
		if (lever.is(Blocks.LEVER)) level.setBlock(lp, lever.setValue(LeverBlock.POWERED, true), 3);
		for (BlockPos b : f.cageDoor(i)) {
			level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
			if (b.getY() == f.center.getY() + 1) {
				level.sendParticles(ParticleTypes.CRIT, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 3, 0.2, 0.3, 0.2, 0.1);
			}
		}
		level.playSound(null, lp, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.0F, 0.8F);
		level.playSound(null, lp, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.0F, 1.0F);
		ElfEntity e = elf(level, i);
		if (e != null) {
			e.setNoAi(false);
			e.cheer();
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, e.getX(), e.getY() + 1.2, e.getZ(), 10, 0.4, 0.4, 0.4, 0);
		}
		PipEntity pip = pip(hero);
		if (pip != null) pip.cheer();
		String id = (String) CAPTIVES[i][0];
		switch (i) {
			case WICK -> {
				lightT = 0;
				StoryDirector.say(hero, "fin_free_wick", false,
						"wick", "Free! Right then. Darkness is Krampus's friend, not mine. Let there be LAMPS!");
			}
			case 1 -> StoryDirector.say(hero, "fin_free_sprig", false, "sprig", "Thank you, thank you! I'll wrap you the biggest present ever!");
			case 2 -> StoryDirector.say(hero, "fin_free_nutmeg", false, "nutmeg", "Out at last! Oh, I could bake for a WEEK. I'm going home!");
			case 4 -> StoryDirector.say(hero, "fin_free_button", false,
					"button", "Pip!! I wasn't scared. Not even a bit. ...Maybe a little bit.");
			case BOLT -> StoryDirector.say(hero, "fin_free_bolt", false, "bolt", "About time! My spanner hand's gone all stiff.");
			case TINKER -> {
				StoryDirector.say(hero, "fin_free_tinker", false,
						"tinker", "Pip, my boy! And you, big-folk... you came all this way for us?",
						"pip", "Of course we did, Grandpa!",
						"tinker", "Then let's finish it. Krampus is up on the bell tower with the last piece of the Star.",
						"tinker", "And I didn't come empty-handed: I've been building a little friend in my cell. Wind him up, and up we go!",
						"wick", "I'll come too. It'll be dark up there.");
				windUpNutcracker(server, hero, f);
				StoryDirector.advance(server);
			}
			default -> {
			}
		}
		hero.sendSystemMessage(Component.literal("✦ " + CAPTIVES[i][1] + " is free!").withStyle(ChatFormatting.GOLD));
		if (i != WICK && i != TINKER && i != BOLT) data.setFlag("fin_home_" + id, 1);
	}

	private static void windUpNutcracker(MinecraftServer server, ServerPlayer hero, IceFortress f) {
		ServerLevel level = StoryDirector.world(server);
		StoryWorld.purge(server, TAG + "_nutcracker");
		for (Mob m : finaleMobs(level, TAG + "_nutcracker")) m.discard();
		NutcrackerEntity n = ModEntities.NUTCRACKER.create(level, EntitySpawnReason.EVENT);
		if (n == null) return;
		Vec3 at = f.cell(TINKER).add(Vec3.atBottomCenterOf(f.center).subtract(f.cell(TINKER)).normalize().scale(2));
		n.snapTo(at.x, at.y, at.z, 0f, 0f);
		n.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), EntitySpawnReason.EVENT, null);
		n.addTag(TAG);
		n.addTag(TAG + "_nutcracker");
		n.setPersistenceRequired();
		level.addFreshEntity(n);
		n.windUp(NutcrackerEntity.WIND_TICKS * 3);
		n.salute(hero);
		level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.8, at.z, 12, 0.3, 0.5, 0.3, 0.02);
	}

	/** The rescued (all but Wick and Tinker, and Bolt until Tinker's out) walk out and home through the tunnel. */
	static void escapees(MinecraftServer server, IceFortress f) {
		ServerLevel level = StoryDirector.world(server);
		StoryData data = StoryData.get(server);
		for (int i = 0; i < CAPTIVES.length; i++) {
			if (i == WICK || i == TINKER || data.flag("fin_cage" + i) == 0) continue;
			if (i == BOLT && data.flag("fin_cage" + TINKER) == 0) continue;
			ElfEntity e = elf(level, i);
			if (e != null) escape(level, f, e);
		}
	}

	private static void escape(ServerLevel level, IceFortress f, ElfEntity e) {
		Vec3 door = f.doorFront(), out = f.tunnelInside();
		int since = e.tickCount - FREED_AT.computeIfAbsent(e.getUUID(), u -> e.tickCount);
		if (e.position().distanceTo(out) < 3 || since > 20 * 90) {
			FREED_AT.remove(e.getUUID());
			level.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + 0.5, e.getZ(), 8, 0.3, 0.4, 0.3, 0.02);
			e.discard();
			return;
		}
		if (level.getGameTime() % 20 != 0) return;
		Vec3 to = f.inKeep(e.position()) ? door : out;
		e.getNavigation().moveTo(to.x, to.y, to.z, 1.2);
	}

	// ================================================================== companions

	/** Wick, Tinker and the Nutcracker stay with the hero (a step behind; caught up if left behind). */
	static void follow(MinecraftServer server, ServerPlayer hero, IceFortress f) {
		ServerLevel level = StoryDirector.world(server);
		StoryData data = StoryData.get(server);
		if (level.getGameTime() % 10 != 0) return;
		List<Mob> friends = new ArrayList<>();
		// only who's needed tags along: Wick (for his lamps) and the Nutcracker (for the fighting);
		// Grandpa Tinker waits by his cell until the roof
		for (int i : new int[] {WICK}) {
			if (data.flag("fin_cage" + i) == 0) continue;
			if (i == WICK && lightT >= 0) continue;
			ElfEntity e = elf(level, i);
			if (e != null) friends.add(e);
		}
		friends.addAll(finaleMobs(level, TAG + "_nutcracker"));
		int k = 0;
		for (Mob m : friends) {
			k++;
			double d = m.distanceTo(hero);
			if (d > 18 || Math.abs(m.getY() - hero.getY()) > 5) {
				Vec3 back = hero.position().subtract(hero.getLookAngle().multiply(1, 0, 1).normalize().scale(1.5 + k));
				BlockPos p = BlockPos.containing(back);
				if (level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir()) {
					m.snapTo(back.x, hero.getY(), back.z, hero.getYRot(), 0f);
				} else {
					m.snapTo(hero.getX(), hero.getY(), hero.getZ(), hero.getYRot(), 0f);
				}
				m.getNavigation().stop();
			} else if (d > 4) {
				m.getNavigation().moveTo(hero, 1.15);
			}
			if (m instanceof NutcrackerEntity n) n.setPost(hero.blockPosition());
		}
	}

	// ================================================================== FORTRESS_CLIMB

	private static void enterClimb(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		hoardLightT = -1;
		ServerLevel level = StoryDirector.world(server);
		IceFortress f = fortress(server, hero);
		StoryData data = StoryData.get(server);
		if (jumped) {
			jumpSetup(server, hero, f, f.hallMiddle());
			for (BlockPos b : f.keepDoor()) level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
			for (int i = 0; i < CAPTIVES.length; i++) {
				data.setFlag("fin_cage" + i, 1);
				for (BlockPos b : f.cageDoor(i)) level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
			}
			for (BlockPos lp : f.hallLamps()) level.setBlock(lp, Blocks.LANTERN.defaultBlockState(), 2);
			spawnCompanionsForJump(server, hero, f);
		}
		data.setFlag("fin_ambush", 0);
	}

	static void spawnCompanionsForJump(MinecraftServer server, ServerPlayer hero, IceFortress f) {
		ServerLevel level = StoryDirector.world(server);
		for (int i : new int[] {WICK, TINKER}) {
			if (elf(level, i) != null) continue;
			ElfEntity e = ModEntities.ELF.create(level, EntitySpawnReason.EVENT);
			if (e == null) continue;
			e.setup((boolean) CAPTIVES[i][2], (int) CAPTIVES[i][3], level.getRandom());
			e.setElfName((String) CAPTIVES[i][1]);
			e.snapTo(hero.getX() + 1, hero.getY(), hero.getZ() + 1, 0f, 0f);
			e.addTag(TAG);
			e.addTag(ELF_TAG + i);
			e.setPersistenceRequired();
			level.addFreshEntity(e);
		}
		if (finaleMobs(level, TAG + "_nutcracker").isEmpty()) windUpNutcracker(server, hero, f);
	}

	private static void tickClimb(MinecraftServer server, ServerPlayer hero) {
		ServerLevel level = StoryDirector.world(server);
		if (hero.level() != level) return;
		beatTicks++;
		StoryData data = StoryData.get(server);
		IceFortress f = fortress(server, hero);
		follow(server, hero, f);
		escapees(server, f);
		double y = hero.getY();
		boolean onHoard = f.inKeep(hero.position()) && y >= f.hoardY() - 0.6 && y < f.hoardY() + 6;
		if (onHoard && data.flag("fin_ambush") == 0) {
			data.setFlag("fin_ambush", 1);
			hoardLightT = 0;
			for (int k = 0; k < 5; k++) {
				ShadowImpEntity imp = ModEntities.SHADOW_IMP.create(level, EntitySpawnReason.EVENT);
				if (imp == null) continue;
				double a = Math.toRadians(k * 72 + 20);
				imp.snapTo(f.center.getX() + 0.5 + Math.cos(a) * 5, f.hoardY(), f.center.getZ() + 0.5 + Math.sin(a) * 5, 0f, 0f);
				imp.addTag(TAG);
				imp.addTag(AMBUSH_TAG);
				imp.setPersistenceRequired();
				level.addFreshEntity(imp);
				imp.setTarget(hero);
			}
			hero.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0));
			level.playSound(null, hero.blockPosition(), ModSounds.IMP_GIGGLE, SoundSource.HOSTILE, 2.0F, 0.8F);
			StoryDirector.say(hero, "fin_ambush", false,
					"pip", "Presents! Piles of them, all stolen... wait. Something's moving in the dark!",
					"wick", "Imps! Hold them off, I'll get the lamps lit!");
		}
		if (hoardLightT >= 0) {
			hoardLightT++;
			List<BlockPos> lamps = f.hoardLamps();
			if (hoardLightT > 60 && hoardLightT % 25 == 0) {
				int n = (hoardLightT - 60) / 25;
				if (n >= 1 && n <= lamps.size()) {
					BlockPos lp = lamps.get(n - 1);
					level.setBlock(lp, Blocks.LANTERN.defaultBlockState(), 2);
					level.sendParticles(ParticleTypes.FLAME, lp.getX() + 0.5, lp.getY() + 0.5, lp.getZ() + 0.5, 8, 0.2, 0.2, 0.2, 0.02);
					level.playSound(null, lp, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
				} else if (n > lamps.size()) {
					hoardLightT = -1;
				}
			}
		}
		if (data.flag("fin_ambush") == 1 && finaleMobs(level, AMBUSH_TAG).isEmpty()) {
			data.setFlag("fin_ambush", 2);
			StoryDirector.say(hero, "fin_hoard", false,
					"pip", "Phew! Look at all this... every present he ever stole. We'll take them home after.",
					"tinker", "Have a look in those chests, big-folk. You'll want every bit of help you can get up there.");
		}
		if (beatTicks % 20 == 0) SantaRescue.ensureCaptive(server, f);
		if (f.inKeep(hero.position()) && y >= f.center.getY() + 21 && y < f.center.getY() + 29) {
			SantaRescue.climbPast(server, hero, f);
		}
		if (y >= f.roofY() - 0.5 && hero.position().subtract(f.roofMiddle()).horizontalDistance() < IceFortress.ARENA_R) {
			StoryDirector.advance(server);
		}
	}

	// ================================================================== helpers

	/** A story jump into the middle of the Finale: build it all and put everyone in place. */
	static void jumpSetup(MinecraftServer server, ServerPlayer hero, IceFortress f, Vec3 at) {
		ServerLevel level = StoryDirector.world(server);
		removeFinaleMobs(server);
		f.buildInterior(level, level.getRandom());
		f.digTunnel(level);
		StoryData.get(server).setFlag("fin_tunnel", 1);
		night(server);
		hero.teleportTo(level, at.x, at.y, at.z, Set.of(), hero.getYRot(), 0f, true);
		Prologue.companionPip(hero);
		Prologue.giveGear(hero);
		Prologue.chico(hero, true);
	}

	/** Died: back at the last safe spot for this part, everyone else just where they were. */
	private static void checkpoint(MinecraftServer server, ServerPlayer hero) {
		IceFortress f = fortressIfBuilt(server);
		if (f == null) return;
		ServerLevel level = StoryDirector.world(server);
		StoryBeat beat = StoryDirector.beat(server);
		Vec3 at = switch (beat) {
			case FORTRESS_ENTER -> f.tunnelOutside().add(f.tunnelOutside().subtract(Vec3.atBottomCenterOf(f.center)).normalize().scale(4));
			case FORTRESS_BARRACKS -> f.tunnelInside();
			case FORTRESS_CAGES -> f.doorFront();
			default -> f.hallMiddle();
		};
		hero.teleportTo(level, at.x, at.y, at.z, Set.of(), hero.getYRot(), 0f, true);
		hero.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
		StoryDirector.say(hero, "fin_checkpoint", false,
				"pip", "Phew, there you are! Your things are in your gravestone, where you fell. Let's try that again.");
	}

	static void night(MinecraftServer server) {
		ServerLevel level = StoryDirector.world(server);
		long time = level.getOverworldClockTime() % 24000L;
		if (time < 13500 || time > 22000) {
			server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 14000");
		}
	}

	static List<Mob> finaleMobs(ServerLevel level, String tag) {
		List<Mob> list = new ArrayList<>();
		for (Mob m : level.getEntities(EntityTypeTest.forClass(Mob.class), m -> m.isAlive() && m.entityTags().contains(tag))) list.add(m);
		return list;
	}

	static @Nullable PipEntity pip(ServerPlayer hero) {
		List<? extends PipEntity> pips = hero.level().getEntities(EntityTypeTest.forClass(PipEntity.class),
				p -> p.isAlive() && p.entityTags().contains(Prologue.TAG));
		return pips.isEmpty() ? null : pips.getFirst();
	}

	static void removeFinaleMobs(MinecraftServer server) {
		StoryWorld.purge(server, TAG);
		for (ServerLevel level : server.getAllLevels()) {
			List<Entity> gone = new ArrayList<>();
			for (Entity e : level.getAllEntities()) {
				if (e.entityTags().contains(TAG)) gone.add(e);
				else if (e instanceof ItemEntity i && isKey(i.getItem())) gone.add(e);
			}
			for (Entity e : gone) e.discard();
		}
	}

	private static void reset(MinecraftServer server) {
		removeFinaleMobs(server);
		StoryData data = StoryData.get(server);
		for (String k : new String[] {"fin_tunnel", "fin_ambush", "fin_guards", "fin_chamber"}) data.setFlag(k, 0);
		for (int i = 0; i < CAPTIVES.length; i++) data.setFlag("fin_cage" + i, 0);
	}
}
