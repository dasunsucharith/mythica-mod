package com.mythica.story;

import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.mythica.ModItems;
import com.mythica.entity.ElfEntity;
import com.mythica.entity.KramplingEntity;
import com.mythica.entity.KrampusEntity;
import com.mythica.entity.ModEntities;
import com.mythica.entity.PipEntity;
import com.mythica.entity.PugEntity;
import com.mythica.entity.ReindeerEntity;
import com.mythica.entity.SantaEntity;
import com.mythica.entity.SleighEntity;
import com.mythica.network.MythicaPayloads;
import com.mythica.northpole.worldgen.IceFortress;
import com.mythica.northpole.worldgen.HollowOutskirts;
import com.mythica.northpole.worldgen.TinselHollow;

import it.unimi.dsi.fastutil.ints.IntList;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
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
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

/**
 * The end of the story:
 *
 * <ol>
 * <li>STAR_FLIGHT: Bolt's patched the sleigh; the team flies everyone home to Tinsel Hollow by
 * night under a blazing aurora (the sleigh flies itself; enjoy the view).</li>
 * <li>STAR_LIGHTING: in the square, the last fragment flies up to the great tree and the other
 * four stream in from the Advent Calendar. The Star lights up on the treetop, fireworks go up,
 * everyone cheers, and the calendar reaches five.</li>
 * <li>STORY_COMPLETE: Chico's golden collar, the {@code story_complete} flag (Chico can go
 * home to the Overworld now), and the credits. After that, the Krampling sulks about the
 * Hollow, and ringing a bell on the fortress roof calls Krampus back for a rematch.</li>
 * </ol>
 */
public final class FinaleEnding {
	private static int beatTicks;
	private static @Nullable Vec3 flightFrom, flightTo;
	private static double flightU;
	private static int landT = -1;
	private static int rematchCooldown;

	private FinaleEnding() {
	}

	public static void register() {
		StoryDirector.handle(StoryBeat.STAR_FLIGHT, new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterFlight(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickFlight(server, hero);
			}
		});
		StoryDirector.handle(StoryBeat.STAR_LIGHTING, new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterLighting(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickLighting(server, hero);
			}
		});
		StoryDirector.handle(StoryBeat.CELEBRATION, new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterCelebration(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickCelebration(server, hero);
			}

			@Override
			public void dialogueDone(MinecraftServer server, ServerPlayer player, String id) {
				celebrationDialogueDone(server, player, id);
			}
		});
		StoryDirector.handle(StoryBeat.STORY_COMPLETE, new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterComplete(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickComplete(server, hero);
			}
		});

		// after the story: ring a bell on the fortress roof to call Krampus back
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (world instanceof ServerLevel level && player instanceof ServerPlayer sp && level.getBlockState(hit.getBlockPos()).is(Blocks.BELL)) {
				MinecraftServer server = level.getServer();
				if (StoryDirector.isComplete(server) && level == StoryDirector.world(server)) {
					IceFortress f = Finale.fortressIfBuilt(server);
					if (f != null && f.bells().contains(hit.getBlockPos())) rematch(server, sp, f);
				}
			}
			return InteractionResult.PASS;
		});
	}

	// ================================================================== STAR_FLIGHT

	private static TinselHollow hollow(MinecraftServer server, ServerPlayer hero) {
		TinselHollow h = Chapter3.hollow(server);
		if (h == null) return Chapter3.ensureHollow(server, hero, true);
		Chapter3.upgradeHollow(server, h);
		return h;
	}

	/** The Star's lit: the curse lifts off the whole Hollow. */
	private static void liftCurse(MinecraftServer server, TinselHollow h) {
		StoryData data = StoryData.get(server);
		if (data.flag("hollow_restored") == 1) return;
		data.setFlag("hollow_restored", 1);
		com.mythica.northpole.worldgen.HollowOutskirts.restore(StoryDirector.world(server), h);
	}

	private static void enterFlight(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		landT = -1;
		flightU = 0;
		ServerLevel level = StoryDirector.world(server);
		IceFortress f = Finale.fortress(server, hero);
		TinselHollow h = hollow(server, hero);
		if (jumped) {
			Finale.jumpSetup(server, hero, f, f.crashSpot());
			Chapter1.takeFragments(hero);
		}
		// everyone else squeezes into the back (they're home in the square when we land)
		Finale.removeFinaleMobs(server);
		FinaleBoss.cleanUp(server);
		for (KramplingEntity kl : level.getEntities(EntityTypeTest.forClass(KramplingEntity.class), e -> e.entityTags().contains(FinaleBoss.KRAMPLING_TAG))) {
			level.sendParticles(ParticleTypes.POOF, kl.getX(), kl.getY() + 0.5, kl.getZ(), 8, 0.3, 0.4, 0.3, 0.02);
			kl.discard();
		}
		// night, so the aurora (and later the fireworks) show
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 14500");

		// the patched-up sleigh, parked on the ice where she crashed, the team in harness
		SleighEntity s = SantaRescue.parkedSleigh(server, f);
		if (s == null) return;
		Vec3 start = s.position();
		Vec3 dest = h.square().add(0, 0, -9);
		dest = new Vec3(dest.x, Prologue.surface(level, Mth.floor(dest.x), Mth.floor(dest.z)).getY(), dest.z);
		Vec3 dir = dest.subtract(start).multiply(1, 0, 1).normalize();
		s.snapTo(start.x, start.y, start.z, (float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG), 0f);
		for (int i = 0; i < Chapter4.NAMES.length; i++) {
			if (Chapter4.reindeer(level, i) == null) Chapter4.spawnReindeer(level, i, start, s.getYRot());
		}
		s.setMode(SleighEntity.MODE_RIDING);
		flightFrom = start;
		flightTo = dest;
		if (jumped) hero.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0));
		Prologue.companionPip(hero);
		Prologue.chico(hero, true);
		Chapter4.board(hero, s);
		boardSanta(level, s);
		Chapter4.harness(s, true);
		level.playSound(null, s.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 1.0F, 0.6F);
		hero.sendSystemMessage(Component.literal("✦ Bolt, Wick, Tinker and the Nutcracker squeeze in the back... and so does a very grumpy Krampling.")
				.withStyle(ChatFormatting.GOLD));
		StoryDirector.say(hero, "fin_flight", false,
				"santa", "Up we go! Ho ho HO!",
				"pip", "Sit back, big-folk. Santa's driving! Just... look at that sky!");
	}

	/** Santa takes the reins (fetched aboard wherever he is). */
	private static void boardSanta(ServerLevel level, SleighEntity s) {
		SantaEntity santa = SantaRescue.santa(level.getServer());
		if (santa == null) santa = SantaRescue.spawnSanta(level, s.position(), s.getYRot(), SantaEntity.FREE);
		if (santa.getVehicle() == s) return;
		santa.stopRiding();
		santa.setState(SantaEntity.FREE);
		santa.snapTo(s.getX(), s.getY() + 0.5, s.getZ(), s.getYRot(), 0f);
		santa.startRiding(s, true, true);
	}

	private static Vec3 flightPath(double u) {
		Vec3 a = flightFrom, b = flightTo;
		double t = u * u * (3 - 2 * u);
		double x = Mth.lerp(t, a.x, b.x), z = Mth.lerp(t, a.z, b.z);
		double climb = Math.min(1, u / 0.15), fall = Math.min(1, (1 - u) / 0.2);
		double y = Mth.lerp(u, a.y, b.y) + 38 * Math.min(climb * (2 - climb), fall * (2 - fall));
		return new Vec3(x, y, z);
	}

	private static void tickFlight(MinecraftServer server, ServerPlayer hero) {
		ServerLevel level = StoryDirector.world(server);
		if (hero.level() != level) return;
		SleighEntity s = Chapter4.sleigh(server);
		if (s == null || flightFrom == null || flightTo == null) {
			// the sleigh outran its chunks, or the game was reloaded mid-flight: go to it / start over
			if (hero.getVehicle() instanceof SleighEntity v && hero.distanceToSqr(v) > 32 * 32) {
				hero.stopRiding();
				hero.teleportTo(level, v.getX(), v.getY() + 1, v.getZ(), Set.of(), v.getYRot(), 0f, true);
			} else if (flightFrom == null && ++beatTicks > 40) {
				enterFlight(server, hero, false);
			}
			hero.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0));
			return;
		}
		beatTicks++;
		if (landT >= 0) {
			tickLanding(server, hero, s);
			return;
		}
		if (hero.isAlive() && hero.getVehicle() != s) Chapter4.board(hero, s);
		if (beatTicks % 20 == 0) boardSanta(level, s);
		s.setMode(SleighEntity.MODE_RIDING);
		double length = flightFrom.distanceTo(flightTo) + 80;
		double speed = Math.max(0.9, length / 900);
		flightU = Math.min(1, flightU + speed / length);
		s.steer(flightPath(flightU));
		Chapter4.harness(s, true);
		if (beatTicks % 4 == 0) {
			level.sendParticles(ParticleTypes.END_ROD, s.getX(), s.getY() + 0.4, s.getZ(), 2, 0.6, 0.2, 0.6, 0.01);
		}
		if (beatTicks == 200) {
			StoryDirector.say(hero, "fin_flight2", false,
					"santa", "Hundreds of years I've flown these skies, and I've never seen the lights so bright.",
					"pip", "It's the Star, Santa. It knows it's going home.",
					"santa", "Ho ho! I think you're right, my boy.");
		}
		if (beatTicks == 520) {
			StoryDirector.say(hero, "fin_flight3", false,
					"krampus", "*sulky grumbling from the back*",
					"chico", "*happy snort*");
		}
		if (flightU >= 1) {
			landT = 0;
			s.setMode(SleighEntity.MODE_READY);
			Chapter4.harness(s, false);
			level.playSound(null, s.blockPosition(), SoundEvents.SNOW_BREAK, SoundSource.NEUTRAL, 2.0F, 0.7F);
		}
	}

	private static void tickLanding(MinecraftServer server, ServerPlayer hero, SleighEntity s) {
		ServerLevel level = StoryDirector.world(server);
		landT++;
		if (landT == 10) {
			hero.stopRiding();
			for (var p : List.copyOf(s.getPassengers())) p.stopRiding();
			TinselHollow h = hollow(server, hero);
			Vec3 sq = h.square();
			hero.teleportTo(level, sq.x, sq.y, sq.z - 2, Set.of(), 0f, -20f, true);
			bringHome(server, hero, h);
		}
		if (landT == 20) StoryDirector.advance(server);
	}

	/** Puts the rescued crew and the Krampling in the square (they rode in the back). */
	private static void bringHome(MinecraftServer server, ServerPlayer hero, TinselHollow h) {
		ServerLevel level = StoryDirector.world(server);
		Vec3 sq = h.square();
		Object[][] crew = Finale.CAPTIVES;
		boolean home = !level.getEntities(EntityTypeTest.forClass(ElfEntity.class),
				e -> e.isAlive() && e.entityTags().contains(Finale.ELF_TAG + "home")).isEmpty();
		for (int i = 0; i < crew.length && !home; i++) {
			// the rescued are home: each gets a spot round the square
			ElfEntity e = ModEntities.ELF.create(level, EntitySpawnReason.EVENT);
			if (e == null) continue;
			e.setup((boolean) crew[i][2], (int) crew[i][3], level.getRandom());
			e.setElfName((String) crew[i][1]);
			double a = Math.toRadians(200 + i * 28);
			e.snapTo(sq.x + Math.cos(a) * 5, sq.y, sq.z + Math.sin(a) * 5, 0f, 0f);
			e.addTag(Finale.ELF_TAG + "home");
			e.setPersistenceRequired();
			level.addFreshEntity(e);
		}
		for (KramplingEntity old : level.getEntities(EntityTypeTest.forClass(KramplingEntity.class), e -> e.entityTags().contains(FinaleBoss.KRAMPLING_TAG))) old.discard();
		KramplingEntity kl = ModEntities.KRAMPLING.create(level, EntitySpawnReason.EVENT);
		if (kl != null) {
			kl.snapTo(sq.x + 4, sq.y, sq.z + 3, 0f, 0f);
			kl.addTag(FinaleBoss.KRAMPLING_TAG);
			kl.setPersistenceRequired();
			level.addFreshEntity(kl);
			kl.sulk(400);
		}
		SantaEntity santa = SantaRescue.santa(server);
		if (santa == null || santa.level() != level) santa = SantaRescue.spawnSanta(level, sq, 180f, SantaEntity.FREE);
		santa.stopRiding();
		santa.setState(SantaEntity.FREE);
		santa.snapTo(sq.x + 2, sq.y, sq.z - 1, 180f, 0f);
		Prologue.companionPip(hero);
		Prologue.chico(hero, true);
	}

	// ================================================================== STAR_LIGHTING

	private static void enterLighting(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		ServerLevel level = StoryDirector.world(server);
		TinselHollow h = hollow(server, hero);
		if (jumped || hero.position().distanceTo(h.square()) > 30) {
			Finale.removeFinaleMobs(server);
			FinaleBoss.cleanUp(server);
			Vec3 sq = h.square();
			hero.teleportTo(level, sq.x, sq.y, sq.z - 2, Set.of(), 0f, -20f, true);
			bringHome(server, hero, h);
			server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 14500");
		}
		Chapter1.takeFragments(hero);
		dimStar(level, h);
		for (ElfEntity e : elvesAround(level, h)) e.getNavigation().moveTo(h.square().x, h.square().y, h.square().z, 1.0);
		StoryDirector.say(hero, "fin_lighting", false,
				"mayor", "You're back! And... SANTA?! Oh my stars and stockings, it's really you!",
				"santa", "Hello, Clementine. Sorry I'm late: I've been rather... tied up. Ho ho!",
				"pip", "And we've got all five pieces, Mayor! Big-folk, hold the Star up to the tree!");
	}

	static List<? extends ElfEntity> elvesAround(ServerLevel level, TinselHollow h) {
		return level.getEntities(EntityTypeTest.forClass(ElfEntity.class),
				e -> e.isAlive() && e.position().distanceTo(Vec3.atBottomCenterOf(h.center)) < TinselHollow.RADIUS + 8);
	}

	/** The treetop: where the Star goes. */
	private static BlockPos treeTop(TinselHollow h) {
		return h.center.offset(0, 12, 0);
	}

	/** Before the end, the old glow on the treetop has gone out. */
	private static void dimStar(ServerLevel level, TinselHollow h) {
		BlockPos top = treeTop(h);
		for (int dx = -3; dx <= 3; dx++) {
			for (int dy = 0; dy <= 7; dy++) {
				BlockPos b = top.offset(dx, dy, 0);
				BlockState st = level.getBlockState(b);
				if (st.is(Blocks.GLOWSTONE) || st.is(Blocks.GOLD_BLOCK) || st.is(Blocks.END_ROD) || st.is(Blocks.SHROOMLIGHT)) {
					level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
				}
			}
		}
		for (BlockPos b : new BlockPos[] {top.north(), top.south(), top.east(), top.west()}) {
			if (level.getBlockState(b).is(Blocks.GOLD_BLOCK)) level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
		}
		level.setBlock(top, Blocks.DEEPSLATE_TILES.defaultBlockState(), 3);
	}

	private static final String[] STAR = {
			"...#...",
			"...#...",
			"..###..",
			"#######",
			".#####.",
			"..###..",
			".##.##.",
			"##...##"};

	/** A big five-pointed Star of gold round a glowing heart, facing the square. */
	private static void buildStar(ServerLevel level, TinselHollow h) {
		BlockPos top = treeTop(h);
		BlockPos base = top.above(1);
		for (int row = 0; row < STAR.length; row++) {
			int y = STAR.length - 1 - row;
			for (int col = 0; col < 7; col++) {
				if (STAR[row].charAt(col) != '#') continue;
				int x = col - 3;
				boolean heart = Math.abs(x) <= 1 && (y == 3 || y == 4);
				level.setBlock(base.offset(x, y, 0), heart ? Blocks.SHROOMLIGHT.defaultBlockState() : Blocks.GOLD_BLOCK.defaultBlockState(), 3);
			}
		}
		level.setBlock(top, Blocks.GLOWSTONE.defaultBlockState(), 3);
		for (BlockPos b : new BlockPos[] {top.north(), top.south()}) level.setBlock(b, Blocks.GLOWSTONE.defaultBlockState(), 3);
		level.setBlock(base.offset(0, 8, 0), Blocks.END_ROD.defaultBlockState(), 3);
	}

	private static void tickLighting(MinecraftServer server, ServerPlayer hero) {
		ServerLevel level = StoryDirector.world(server);
		if (hero.level() != level) return;
		beatTicks++;
		TinselHollow h = hollow(server, hero);
		Vec3 star = Vec3.atCenterOf(treeTop(h).above(4));
		// the last fragment rises from the hero to the treetop...
		if (beatTicks >= 60 && beatTicks < 120) {
			double u = (beatTicks - 60) / 60.0;
			Vec3 from = hero.position().add(0, 1.6, 0);
			Vec3 p = from.lerp(star, u).add(0, Math.sin(u * Math.PI) * 3, 0);
			level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 3, 0.05, 0.05, 0.05, 0.01);
			level.sendParticles(ParticleTypes.FIREWORK, p.x, p.y, p.z, 1, 0.1, 0.1, 0.1, 0.01);
			if (beatTicks % 10 == 0) level.playSound(null, BlockPos.containing(p), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.5F, 0.8F + (float) u);
		}
		// ...and the other four stream in from far away (the calendar)
		if (beatTicks >= 80 && beatTicks < 140) {
			double u = (beatTicks - 80) / 60.0;
			for (int k = 0; k < 4; k++) {
				double a = Math.toRadians(k * 90 + 45);
				Vec3 from = star.add(Math.cos(a) * 40, 25, Math.sin(a) * 40);
				Vec3 p = from.lerp(star, u);
				level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 4, 0.1, 0.1, 0.1, 0.01);
			}
		}
		if (beatTicks == 70) {
			StoryDirector.say(hero, "fin_star_rise", false, "pip", "Look! The other pieces are coming from the calendar!");
		}
		if (beatTicks == 140) {
			liftCurse(server, h);
			buildStar(level, h);
			level.sendParticles(ParticleTypes.END_ROD, star.x, star.y, star.z, 200, 2.5, 2.5, 0.5, 0.3);
			level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, star.x, star.y, star.z, 120, 2, 2, 2, 0.5);
			level.playSound(null, BlockPos.containing(star), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 3.0F, 1.0F);
			level.playSound(null, BlockPos.containing(star), SoundEvents.BELL_RESONATE, SoundSource.MASTER, 3.0F, 1.2F);
			level.playSound(null, h.bell(), SoundEvents.BELL_BLOCK, SoundSource.MASTER, 3.0F, 1.0F);
			StoryData.get(server).setFlag("calendar_pending", 5);
			StoryDirector.titleCard(server, "THE STAR SHINES", "Christmas is saved!");
			for (ElfEntity e : elvesAround(level, h)) e.cheer();
			PipEntity pip = Finale.pip(hero);
			if (pip != null) pip.cheer();
			SantaEntity santa = SantaRescue.santa(server);
			if (santa != null) santa.cheer();
			PugEntity chico = Prologue.chico(hero, false);
			if (chico != null) chico.bark();
		}
		// fireworks
		if (beatTicks > 140 && beatTicks < 560 && beatTicks % 12 == 0) {
			var r = level.getRandom();
			double a = r.nextDouble() * Math.PI * 2, d = 8 + r.nextDouble() * 14;
			Vec3 at = Vec3.atBottomCenterOf(h.center).add(Math.cos(a) * d, 2, Math.sin(a) * d);
			firework(level, at, r.nextInt(3));
		}
		if (beatTicks > 140 && beatTicks % 40 == 0 && beatTicks < 600) {
			for (ElfEntity e : elvesAround(level, h)) if (level.getRandom().nextInt(3) == 0) e.cheer();
		}
		if (beatTicks == 240) {
			StoryDirector.say(hero, "fin_thanks", false,
					"santa", "Look at that. Christmas is saved, my friend, and it's all thanks to YOU.",
					"mayor", "Tinsel Hollow will never forget this.",
					"tinker", "And to a very brave young elf.",
					"pip", "Grandpa! ...and to Chico! He found the tunnel!",
					"chico", "WOOF!");
		}
		if (beatTicks == 700) StoryDirector.advance(server);
	}

	private static void firework(ServerLevel level, Vec3 at, int style) {
		int[][] palettes = {{0xFF3B3B, 0xFFFFFF}, {0x3BFF6E, 0xFFD700}, {0x6EC8FF, 0xFFFFFF}};
		FireworkExplosion.Shape shape = style == 0 ? FireworkExplosion.Shape.STAR : style == 1 ? FireworkExplosion.Shape.LARGE_BALL : FireworkExplosion.Shape.BURST;
		ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
		rocket.set(DataComponents.FIREWORKS, new Fireworks(2, List.of(new FireworkExplosion(shape,
				IntList.of(palettes[style]), IntList.of(0xFFD700), true, true))));
		level.addFreshEntity(new FireworkRocketEntity(level, at.x, at.y, at.z, rocket));
	}

	// ================================================================== CELEBRATION

	private static int giftStage, giftT;

	/** Santa's spot in front of his workshop, facing the village. */
	private static Vec3 santaSpot(TinselHollow h) {
		return HollowOutskirts.workshopYard(h);
	}

	/** The portal home: beside the workshop yard, opening to the south. */
	private static BlockPos portalBottomLeft(TinselHollow h) {
		return h.center.offset(5, 1, -37);
	}

	private static void enterCelebration(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		giftStage = 0;
		giftT = 0;
		ServerLevel level = StoryDirector.world(server);
		TinselHollow h = hollow(server, hero);
		if (jumped) {
			liftCurse(server, h);
			buildStar(level, h);
			Vec3 sq = h.square();
			hero.teleportTo(level, sq.x, sq.y, sq.z - 2, Set.of(), 0f, -20f, true);
			bringHome(server, hero, h);
			StoryData.get(server).setFlag("calendar_pending", 5);
			server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 14500");
		}
		StoryDirector.say(hero, "cel_party", false,
				"mayor", "Everyone! Everyone! Light the lamps, fetch the cocoa... tonight, Tinsel Hollow CELEBRATES!",
				"santa", "Ho ho HO! Enjoy yourself, my friend. You've earned it.",
				"santa", "And when you've had your fill of Holly's cookies, come and find me at my workshop, just north of the village. I've something for you.");
	}

	private static void tickCelebration(MinecraftServer server, ServerPlayer hero) {
		ServerLevel level = StoryDirector.world(server);
		if (hero.level() != level) return;
		beatTicks++;
		TinselHollow h = hollow(server, hero);
		var r = level.getRandom();
		// fireworks over the square, elves cheering
		if (beatTicks % (beatTicks < 1200 ? 25 : 70) == 0) {
			double a = r.nextDouble() * Math.PI * 2, d = 6 + r.nextDouble() * 20;
			firework(level, Vec3.atBottomCenterOf(h.center).add(Math.cos(a) * d, 2, Math.sin(a) * d), r.nextInt(3));
		}
		if (beatTicks % 50 == 0) {
			for (ElfEntity e : elvesAround(level, h)) if (r.nextInt(4) == 0) e.cheer();
		}
		Vec3 spot = santaSpot(h);
		if (beatTicks % 20 == 0) santaAtWorkshop(server, h, giftStage == 0 && beatTicks < 240);
		if (giftStage == 0) {
			// a column of starlight marks where he's waiting
			if (beatTicks > 200 && beatTicks % 6 == 0) {
				level.sendParticles(ParticleTypes.END_ROD, spot.x, spot.y + 3 + r.nextDouble() * 12, spot.z, 2, 0.15, 0.6, 0.15, 0.01);
			}
			if (beatTicks % 300 == 250) {
				hero.sendOverlayMessage(Component.literal("Meet Santa at his workshop (north of the village)").withStyle(ChatFormatting.GOLD));
			}
			if (beatTicks > 60 && hero.position().distanceTo(spot) < 6) {
				giftStage = 1;
				giftT = 0;
				SantaEntity santa = SantaRescue.santa(server);
				if (santa != null) {
					santa.getLookControl().setLookAt(hero);
					santa.wave();
				}
				StoryDirector.say(hero, "cel_arrive", false,
						"santa", "There you are! Now then. You saved Christmas, my friend, and that deserves a proper thank-you.",
						"santa", "A hero ought to look like one. Hold still...");
			}
			return;
		}
		giftT++;
		// if a dialogue never reports back, carry on anyway
		if (giftT > 1400) celebrationDialogueDone(server, hero, giftStage == 1 ? "cel_arrive" : giftStage == 2 ? "cel_armour" : giftStage == 3 ? "cel_chico" : "cel_portal");
		SantaEntity santa = SantaRescue.santa(server);
		if (santa != null && santa.getState() == SantaEntity.CASTING && giftT % 3 == 0) {
			level.sendParticles(ParticleTypes.END_ROD, hero.getX(), hero.getY() + 1, hero.getZ(), 3, 0.5, 0.8, 0.5, 0.05);
		}
	}

	private static void giveArmour(MinecraftServer server, ServerPlayer hero) {
		ServerLevel level = StoryDirector.world(server);
		for (ItemStack piece : com.mythica.item.StarlightGear.gift(level.registryAccess())) {
			if (!hero.getInventory().add(piece)) level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level, hero.getX(), hero.getY() + 0.5, hero.getZ(), piece));
		}
		SantaEntity santa = SantaRescue.santa(server);
		if (santa != null) santa.cheer();
		level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, hero.getX(), hero.getY() + 1, hero.getZ(), 120, 0.6, 1.0, 0.6, 0.4);
		level.sendParticles(ParticleTypes.END_ROD, hero.getX(), hero.getY() + 1, hero.getZ(), 60, 0.6, 1.0, 0.6, 0.15);
		level.playSound(null, hero.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 1.5F, 1.2F);
		StoryDirector.titleCard(server, "STARLIGHT ARMOUR", "A gift from Santa");
	}

	/** Santa waits in front of his workshop (whisked there in a puff of stars after the party starts). */
	private static void santaAtWorkshop(MinecraftServer server, TinselHollow h, boolean stayForNow) {
		ServerLevel level = StoryDirector.world(server);
		Vec3 spot = santaSpot(h);
		SantaEntity santa = SantaRescue.santa(server);
		if (santa == null) {
			if (!StoryWorld.loadedAt(level, spot)) return;
			santa = SantaRescue.spawnSanta(level, spot, 0f, SantaEntity.FREE);
		}
		if (stayForNow) return;
		santa.setHomeTo(BlockPos.containing(spot), 6);
		if (santa.position().distanceTo(spot) > 10) {
			level.sendParticles(ParticleTypes.END_ROD, santa.getX(), santa.getY() + 1, santa.getZ(), 30, 0.4, 0.8, 0.4, 0.1);
			level.playSound(null, santa.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.5F, 1.0F);
			santa.stopRiding();
			santa.snapTo(spot.x, spot.y, spot.z, 0f, 0f);
			level.sendParticles(ParticleTypes.END_ROD, spot.x, spot.y + 1, spot.z, 30, 0.4, 0.8, 0.4, 0.1);
		}
	}

	private static void celebrationDialogueDone(MinecraftServer server, ServerPlayer hero, String id) {
		ServerLevel level = StoryDirector.world(server);
		TinselHollow h = hollow(server, hero);
		SantaEntity santa = SantaRescue.santa(server);
		switch (id) {
			case "cel_arrive" -> {
				if (giftStage != 1) return;
				giftStage = 2;
				giftT = 0;
				StoryData.get(server).setFlag("starlight_given", 1);
				giveArmour(server, hero);
				StoryDirector.say(hero, "cel_armour", false,
						"narrator", "Santa sets four pieces of shining armour in your arms: white as fresh snow, trimmed with gold.",
						"santa", "Starlight armour, forged from the Star's own glow. It'll keep you safe, and mend you while you wear the lot.",
						"santa", "Merry Christmas! Ho ho ho!");
			}
			case "cel_armour" -> {
				if (giftStage != 2) return;
				giftStage = 3;
				giftT = 0;
				PugEntity chico = Prologue.chico(hero, true);
				if (chico != null) {
					chico.setCollarColor(DyeColor.YELLOW);
					chico.addTag("mythica_golden_collar");
					chico.bark();
					level.sendParticles(ParticleTypes.HEART, chico.getX(), chico.getY() + 0.8, chico.getZ(), 8, 0.4, 0.3, 0.4, 0.02);
					level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, chico.getX(), chico.getY() + 0.6, chico.getZ(), 40, 0.4, 0.4, 0.4, 0.3);
				}
				StoryData.get(server).setFlag("story_complete", 1);
				StoryDirector.say(hero, "cel_chico", false,
						"santa", "And Chico. Come here, boy. Who's the bravest pug in the whole North Pole? You are!",
						"narrator", "Santa fastens a shining golden collar round Chico's neck.",
						"chico", "*proud snort*",
						"santa", "He chose you, you know, the night my sleigh fell out of the sky. He's yours to keep: here, and back home too.");
			}
			case "cel_chico" -> {
				if (giftStage != 3) return;
				giftStage = 4;
				giftT = 0;
				StoryData.get(server).setFlag("cel_portal", 1);
				openPortal(level, h, santa);
				StoryDirector.say(hero, "cel_portal", false,
						"santa", "And last of all... a door home. It'll stay open for always, so you can come and visit whenever you like.",
						"pip", "And there'll always be a bed for you in Tinsel Hollow. And cookies! LOTS of cookies!",
						"santa", "Ho ho HO! Merry Christmas, my friend. Merry Christmas, everyone!");
			}
			case "cel_portal" -> {
				if (giftStage != 4) return;
				giftStage = 5;
				if (santa != null) {
					santa.setState(SantaEntity.FREE);
					santa.laugh();
				}
				StoryDirector.advance(server);
			}
			default -> {
			}
		}
	}

	/** Santa's portal home: a blue-ice frame trimmed with gold, opened with a wave of his hands. */
	private static void openPortal(ServerLevel level, TinselHollow h, @Nullable SantaEntity santa) {
		if (santa != null) santa.setState(SantaEntity.CASTING);
		buildPortal(level, h);
		BlockPos bl = portalBottomLeft(h);
		Vec3 mid = Vec3.atCenterOf(bl.offset(1, 1, 0));
		level.sendParticles(ParticleTypes.END_ROD, mid.x, mid.y, mid.z, 150, 1.5, 2.0, 0.5, 0.2);
		level.sendParticles(ParticleTypes.SNOWFLAKE, mid.x, mid.y, mid.z, 100, 1.5, 2.0, 0.5, 0.1);
		level.playSound(null, bl, SoundEvents.END_PORTAL_SPAWN, SoundSource.MASTER, 1.0F, 1.4F);
	}

	static void buildPortal(ServerLevel level, TinselHollow h) {
		BlockPos bl = portalBottomLeft(h);
		BlockState frame = Blocks.BLUE_ICE.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
		for (int x = -1; x <= 3; x++) {
			for (int y = -1; y <= 4; y++) {
				boolean edge = x == -1 || x == 3 || y == -1 || y == 4;
				level.setBlock(bl.offset(x, y, 0), edge ? frame : air, 3);
			}
		}
		for (int x : new int[] {-1, 3}) level.setBlock(bl.offset(x, 5, 0), Blocks.GOLD_BLOCK.defaultBlockState(), 3);
		level.setBlock(bl.offset(1, 5, 0), Blocks.GLOWSTONE.defaultBlockState(), 3);
		for (int x : new int[] {-2, 4}) {
			level.setBlock(bl.offset(x, 0, 0), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
			level.setBlock(bl.offset(x, 1, 0), Blocks.LANTERN.defaultBlockState(), 3);
		}
		com.mythica.northpole.NorthPolePortalShape.findEmpty(level, bl, net.minecraft.core.Direction.Axis.X)
				.ifPresent(s -> s.createPortalBlocks(level));
	}

	// ================================================================== STORY_COMPLETE

	private static void enterComplete(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		StoryData data = StoryData.get(server);
		if (jumped) {
			ServerLevel level = StoryDirector.world(server);
			TinselHollow h = hollow(server, hero);
			liftCurse(server, h);
			buildStar(level, h);
			Vec3 sq = h.square();
			hero.teleportTo(level, sq.x, sq.y, sq.z - 2, Set.of(), 0f, -20f, true);
			bringHome(server, hero, h);
			data.setFlag("calendar_pending", 5);
		}
		data.setFlag("story_complete", 1);
		PugEntity chico = Prologue.chico(hero, true);
		if (chico != null && !chico.entityTags().contains("mythica_golden_collar")) {
			chico.setCollarColor(DyeColor.YELLOW);
			chico.addTag("mythica_golden_collar");
			hero.level().sendParticles(ParticleTypes.TOTEM_OF_UNDYING, chico.getX(), chico.getY() + 0.6, chico.getZ(), 40, 0.4, 0.4, 0.4, 0.3);
		}
		if (jumped) {
			ServerLevel level = StoryDirector.world(server);
			buildPortal(level, hollow(server, hero));
		}
		StoryDirector.say(hero, "fin_collar", false,
				"pip", "Big-folk... thank you. For everything. Go home when you're ready: Chico too, Santa's portal will take you both.",
				"pip", "Merry Christmas, big-folk.");
	}

	private static void tickComplete(MinecraftServer server, ServerPlayer hero) {
		beatTicks++;
		Chapter4.deliverPendingFragment(server, hero);
		StoryData data = StoryData.get(server);
		// Santa lives by his workshop now (and a story finished before v1.1.0 catches up: the
		// bigger Hollow, Santa, his portal, and his gift when you go and say hello)
		if (beatTicks % 100 == 0 && hero.level() == StoryDirector.world(server) && Chapter3.hollow(server) != null) {
			TinselHollow h = hollow(server, hero);
			if (data.flag("cel_portal") == 0 && StoryWorld.loadedAt(StoryDirector.world(server), Vec3.atCenterOf(portalBottomLeft(h)))) {
				data.setFlag("cel_portal", 1);
				buildPortal(StoryDirector.world(server), h);
			}
			santaAtWorkshop(server, h, false);
			SantaEntity santa = SantaRescue.santa(server);
			if (data.flag("starlight_given") == 0 && santa != null && santa.distanceTo(hero) < 5) {
				data.setFlag("starlight_given", 1);
				giveArmour(server, hero);
				StoryDirector.say(hero, "cel_late_gift", false,
						"santa", "Ho ho HO! There's the hero who saved Christmas! I've been waiting to give you this.",
						"santa", "Starlight armour, forged from the Star's own glow. Merry Christmas, my friend!");
			}
		}
		if (beatTicks == 500 && data.flag("fin_credits") == 0) {
			data.setFlag("fin_credits", 1);
			ServerPlayNetworking.send(hero, new MythicaPayloads.Credits());
		}
		if (rematchCooldown > 0) rematchCooldown--;
		// the fortress bells grow back, for anyone who fancies a rematch
		if (beatTicks % 100 == 0 && hero.level() == StoryDirector.world(server)) {
			IceFortress f = Finale.fortressIfBuilt(server);
			if (f != null && hero.position().distanceTo(f.roofMiddle()) < 40) {
				ServerLevel level = StoryDirector.world(server);
				for (BlockPos b : f.bells()) {
					if (!level.getBlockState(b).is(Blocks.BELL)) {
						level.setBlock(b.below(), Blocks.BLUE_ICE.defaultBlockState(), 3);
						level.setBlock(b, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR), 3);
					}
				}
			}
		}
	}

	private static void rematch(MinecraftServer server, ServerPlayer player, IceFortress f) {
		ServerLevel level = StoryDirector.world(server);
		if (rematchCooldown > 0) return;
		boolean already = !level.getEntities(EntityTypeTest.forClass(KrampusEntity.class),
				k -> k.isAlive() && k.position().distanceTo(f.roofMiddle()) < 60).isEmpty();
		if (already) return;
		rematchCooldown = 200;
		KrampusEntity k = ModEntities.KRAMPUS.create(level, EntitySpawnReason.EVENT);
		if (k == null) return;
		Vec3 at = f.krampusSpot();
		k.snapTo(at.x, at.y, at.z, 0f, 0f);
		level.addFreshEntity(k);
		player.sendSystemMessage(Component.literal("✦ The bell's toll echoes across the frozen sea... something answers.").withStyle(ChatFormatting.DARK_RED));
	}
}
