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
import com.mythica.entity.SleighEntity;
import com.mythica.network.MythicaPayloads;
import com.mythica.northpole.worldgen.IceFortress;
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
		return h != null ? h : Chapter3.ensureHollow(server, hero, true);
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
		Finale.removeFinaleMobs(server);
		FinaleBoss.cleanUp(server);
		// night, so the aurora (and later the fireworks) show
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 14500");

		// the patched-up sleigh, on the ice before the gate, the team in harness
		Vec3 start = f.crashSpot();
		start = new Vec3(start.x, Prologue.surface(level, Mth.floor(start.x), Mth.floor(start.z)).getY(), start.z);
		SleighEntity s = Chapter4.sleigh(server);
		if (s == null) {
			s = ModEntities.SLEIGH.create(level, EntitySpawnReason.EVENT);
			if (s == null) return;
			s.addTag(Prologue.TAG);
			level.addFreshEntity(s);
		}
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
		hero.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0));
		Prologue.companionPip(hero);
		Prologue.chico(hero, true);
		Chapter4.board(hero, s);
		Chapter4.harness(s, true);
		hero.sendSystemMessage(Component.literal("✦ Bolt has patched up the sleigh. Wick, Tinker and the Nutcracker squeeze in the back... and so does a very grumpy Krampling.")
				.withStyle(ChatFormatting.GOLD));
		StoryDirector.say(hero, "fin_flight", false,
				"pip", "Flurry! Bramble! Nova! Pepper! Sleet! Take us HOME!",
				"pip", "Sit back, big-folk. They know the way. Just... look at that sky!");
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
					"tinker", "Fifty years I've flown with these reindeer, and I've never seen the lights so bright.",
					"pip", "It's the Star, Grandpa. It knows it's going home.");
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
			for (var p : s.getPassengers()) p.stopRiding();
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
				"mayor", "You're back! And you've... is that... ALL of it?",
				"pip", "All five pieces, Mayor! Big-folk, hold it up to the tree!");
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
					"mayor", "Tinsel Hollow will never forget this. Christmas is saved, and it's thanks to YOU.",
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

	// ================================================================== STORY_COMPLETE

	private static void enterComplete(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		StoryData data = StoryData.get(server);
		if (jumped) {
			ServerLevel level = StoryDirector.world(server);
			TinselHollow h = hollow(server, hero);
			buildStar(level, h);
			Vec3 sq = h.square();
			hero.teleportTo(level, sq.x, sq.y, sq.z - 2, Set.of(), 0f, -20f, true);
			bringHome(server, hero, h);
			data.setFlag("calendar_pending", 5);
		}
		data.setFlag("story_complete", 1);
		PugEntity chico = Prologue.chico(hero, true);
		if (chico != null) {
			chico.setCollarColor(DyeColor.YELLOW);
			chico.addTag("mythica_golden_collar");
			hero.level().sendParticles(ParticleTypes.TOTEM_OF_UNDYING, chico.getX(), chico.getY() + 0.6, chico.getZ(), 40, 0.4, 0.4, 0.4, 0.3);
		}
		StoryDirector.say(hero, "fin_collar", false,
				"mayor", "One more thing. Chico, come here, little one. For the bravest pug in the North Pole...",
				"narrator", "The Mayor fastens a shining golden collar round Chico's neck.",
				"chico", "*proud snort*",
				"pip", "Big-folk... you can go home now, you know. Chico too: the portal will take you both.",
				"pip", "But come back and visit? Tinsel Hollow will always have a bed for you. And cookies.",
				"pip", "Merry Christmas, big-folk.");
	}

	private static void tickComplete(MinecraftServer server, ServerPlayer hero) {
		beatTicks++;
		Chapter4.deliverPendingFragment(server, hero);
		StoryData data = StoryData.get(server);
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
