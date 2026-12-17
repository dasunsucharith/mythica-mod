package com.mythica.story;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.mythica.ModItems;
import com.mythica.block.AdventCalendarBlock;
import com.mythica.block.ModBlocks;
import com.mythica.entity.AuroraWispEntity;
import com.mythica.entity.DeerEntity;
import com.mythica.entity.ElfEntity;
import com.mythica.entity.KrampusEntity;
import com.mythica.entity.ModEntities;
import com.mythica.entity.PipEntity;
import com.mythica.entity.PugEntity;
import com.mythica.entity.ReindeerEntity;
import com.mythica.entity.ShadowCrowEntity;
import com.mythica.entity.SleighEntity;
import com.mythica.entity.YetiBoulderEntity;
import com.mythica.northpole.worldgen.IceFortress;
import com.mythica.sound.ModSounds;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.polarbear.PolarBear;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

/**
 * Chapter 4, "Flight of the Sleigh":
 *
 * <ol>
 * <li>SLEIGH_HERD: tapping the Advent Calendar after Chapter 3 starts it. Pip can fix Santa's
 * sleigh, but its five reindeer scattered in the crash. Chico sniffs them out one by one:
 * Flurry, stuck on an ice floe in a frozen pond; Bramble, hiding in a herd of deer; Nova,
 * cornered by a polar bear; and Pepper and Sleet, sheltering in an old elf barn. Each found
 * reindeer follows you back to the wreck. With all five home, two mechanic elves help Pip
 * fix the sleigh.</li>
 * <li>SLEIGH_BOARD: night falls. Climb in (right-click the sleigh).</li>
 * <li>SLEIGH_FLIGHT: the ride. The sleigh flies itself across the North Pole toward the
 * frozen sea; look left/right/up/down to steer it. Krampus's Shadow Crows chase you: throw
 * snowballs at them, and the sleigh rocks when they hit.</li>
 * <li>SLEIGH_AURORA: the crows won't follow into the aurora, which is dim, because Krampus
 * took its fragment. Aurora Wisps guard fragment #4, drifting ahead; steer into it to grab it.
 * The aurora flares back to full colour.</li>
 * <li>SLEIGH_CRASH: Krampus's fortress looms out of the dark. He hurls an ice boulder from his
 * keep; the sleigh crash-lands at the fortress gate (just as the story began). The fragment
 * flies home to the Advent Calendar on its own.</li>
 * <li>CHAPTER_4_DONE: "This is it. Tomorrow... we take back Christmas."</li>
 * </ol>
 */
public final class Chapter4 {
	static final String HERD_TAG = "mythica_herd";
	static final String TEAM_TAG = "mythica_sleigh_team_";
	/** The polar bear has been chased off. */
	private static final String FLED_TAG = "mythica_bear_fled";
	static final String FLIGHT_TAG = "mythica_flight";
	static final String[] NAMES = {"Flurry", "Bramble", "Nova", "Pepper", "Sleet"};
	/** Which hiding place each reindeer is in: 0 pond, 1 deer herd, 2 polar bear, 3 barn. */
	private static final int[] SPOT_OF = {0, 1, 2, 3, 3};
	private static final int LOST = 0, FOLLOWING = 1, HOME = 2;
	private static final int FORTRESS_DISTANCE = 700;
	private static final ResourceKey<Biome> FROZEN_SEA = ResourceKey.create(Registries.BIOME, com.mythica.Mythica.id("frozen_sea"));

	private static int beatTicks;
	private static int repairAt = -1;
	private static int lastHome = -1;

	// the flight
	private static @Nullable Vec3 flightFrom;
	private static double flightU;
	private static double lateral, vertical;
	private static int crowsDowned, crowsAlive;
	private static double fragU = -1, fragLat, fragVert;
	private static int misses;
	private static int crashT = -1;
	private static @Nullable Vec3 crashFrom;
	private static @Nullable YetiBoulderEntity boulder;
	private static @Nullable Vec3 boulderFrom;
	private static int boulderT;
	private static @Nullable KrampusEntity shadow;
	private static @Nullable ItemEntity fragment;

	private Chapter4() {
	}

	/** For Pip's Map: is a reindeer still lost at hiding place k? */
	public static boolean herdSpotOpen(MinecraftServer server, int k) {
		StoryData data = StoryData.get(server);
		for (int i = 0; i < NAMES.length; i++) if (SPOT_OF[i] == k && data.flag("ch4_r" + i) == LOST) return true;
		return false;
	}

	public static void register() {
		// the tracker lists the five reindeer and ticks each one off as you find it
		StoryDirector.checklist(StoryBeat.SLEIGH_HERD, server -> {
			StoryData data = StoryData.get(server);
			StringBuilder b = new StringBuilder();
			for (int i = 0; i < NAMES.length; i++) {
				if (i > 0) b.append(';');
				boolean lost = data.flag("ch4_r" + i) == LOST;
				b.append(lost ? '-' : '+').append(NAMES[i]);
				if (lost && data.flag("ch4_heal" + SPOT_OF[i]) != 0) b.append(" (hurt: feed her a carrot or cookie)");
			}
			return b.toString();
		});
		StoryDirector.handle(StoryBeat.SLEIGH_HERD, new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterHerd(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickHerd(server, hero);
			}

			@Override
			public void respawned(MinecraftServer server, ServerPlayer hero) {
				backToWreck(server, hero);
			}
		});
		StoryDirector.handle(StoryBeat.SLEIGH_BOARD, new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterBoard(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				beatTicks++;
				if (beatTicks % 1200 == 600) {
					StoryDirector.say(hero, "board_hint", false, "pip", "She's ready and so are they! Climb in, big-folk (right-click the sleigh)!");
				}
				SleighEntity s = sleigh(server);
				if (s != null && beatTicks % 20 == 0) harness(s, false);
			}

			@Override
			public void respawned(MinecraftServer server, ServerPlayer hero) {
				backToWreck(server, hero);
			}
		});
		StoryDirector.BeatHandler flying = new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				StoryBeat beat = StoryDirector.beat(server);
				if (beat == StoryBeat.SLEIGH_FLIGHT) enterFlight(server, hero, jumped);
				else if (beat == StoryBeat.SLEIGH_AURORA) enterAurora(server, hero, jumped);
				else enterCrash(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickFlight(server, hero);
			}
		};
		StoryDirector.handle(StoryBeat.SLEIGH_FLIGHT, flying);
		StoryDirector.handle(StoryBeat.SLEIGH_AURORA, flying);
		StoryDirector.handle(StoryBeat.SLEIGH_CRASH, flying);
		StoryDirector.handle(StoryBeat.CHAPTER_4_DONE, new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				beatTicks = 0;
				if (jumped) StoryData.get(server).setFlag("calendar_pending", 4);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickOutro(server, hero);
			}
		});
		StoryDirector.onReset(Chapter4::reset);

		SleighEntity.ON_BOARD = (s, player) -> {
			MinecraftServer server = player.level().getServer();
			if (server != null && StoryDirector.beat(server) == StoryBeat.SLEIGH_BOARD && s.entityTags().contains(Prologue.TAG)) {
				StoryDirector.advance(server);
			}
		};
	}

	/** Tapping the calendar with an empty hand once Chapter 3 is done starts Chapter 4. */
	public static boolean onCalendarTapped(ServerLevel level, ServerPlayer player) {
		MinecraftServer server = level.getServer();
		if (StoryDirector.beat(server) != StoryBeat.CHAPTER_3_DONE || StoryData.get(server).flag("ch3_outro") < 2) return false;
		StoryDirector.setBeat(server, StoryBeat.SLEIGH_HERD, false);
		return true;
	}

	// ================================================================== the wreck

	/** The crash site, rebuilt nearby if it's missing or very far away. */
	private static BlockPos ensureWreck(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		StoryData data = StoryData.get(server);
		BlockPos site = data.location("crash");
		if (site != null && hero.level() == StoryDirector.world(server) && Prologue.horizontalDistance(hero.position(), site) > 600) {
			data.setLocation("crash", null);
			data.setFlag("crash_dx", 0);
			data.setFlag("crash_dz", 0);
		}
		BlockPos s = Prologue.ensureSite(server, hero, jumped || sleigh(server) == null);
		return s;
	}

	static @Nullable SleighEntity sleigh(MinecraftServer server) {
		ServerLevel level = StoryDirector.world(server);
		List<? extends SleighEntity> list = level.getEntities(EntityTypeTest.forClass(SleighEntity.class),
				s -> s.isAlive() && s.entityTags().contains(Prologue.TAG));
		return list.isEmpty() ? null : list.getFirst();
	}

	private static Vec3 forward(float yaw) {
		return Vec3.directionFromRotation(0, yaw);
	}

	/**
	 * Puts the team in harness in front of the sleigh: the lead reindeer out front, then two
	 * pairs. On the ground (parked) or in the air with it (flying).
	 */
	static void harness(SleighEntity s, boolean flying) {
		ServerLevel level = (ServerLevel) s.level();
		float yaw = s.getYRot();
		Vec3 f = forward(yaw), side = new Vec3(-f.z, 0, f.x);
		double[][] slots = {{9.0, 0}, {6.2, -0.95}, {6.2, 0.95}, {3.6, -0.95}, {3.6, 0.95}};
		for (int i = 0; i < NAMES.length; i++) {
			ReindeerEntity r = reindeer(level, i);
			if (r == null) continue;
			if (!flying && StoryData.get(level.getServer()).flag("ch4_r" + i) != HOME
					&& StoryDirector.beat(level.getServer()) == StoryBeat.SLEIGH_HERD) continue;
			Vec3 p = s.position().add(f.scale(slots[i][0])).add(side.scale(slots[i][1]));
			if (!flying) p = new Vec3(p.x, Prologue.surface(level, Mth.floor(p.x), Mth.floor(p.z)).getY(), p.z);
			else p = p.add(0, 0.3 + 0.15 * Math.sin((s.tickCount + i * 7) * 0.3), 0);
			r.setNoAi(true);
			r.setInjured(false);
			r.setNoGravity(flying);
			r.snapTo(p.x, p.y, p.z, yaw, 0f);
			r.setYHeadRot(yaw);
			r.setYBodyRot(yaw);
		}
	}

	static @Nullable ReindeerEntity reindeer(ServerLevel level, int i) {
		List<? extends ReindeerEntity> list = level.getEntities(EntityTypeTest.forClass(ReindeerEntity.class),
				r -> r.isAlive() && r.entityTags().contains(TEAM_TAG + i));
		return list.isEmpty() ? null : list.getFirst();
	}

	static ReindeerEntity spawnReindeer(ServerLevel level, int i, Vec3 at, float yaw) {
		ReindeerEntity old = reindeer(level, i);
		if (old != null) old.discard();
		StoryWorld.purge(level.getServer(), TEAM_TAG + i);
		ReindeerEntity r = ModEntities.REINDEER.create(level, EntitySpawnReason.EVENT);
		if (r == null) throw new IllegalStateException("no reindeer");
		r.snapTo(at.x, at.y, at.z, yaw, 0f);
		r.setCustomName(Component.literal(NAMES[i]));
		r.addTag(HERD_TAG);
		r.addTag(TEAM_TAG + i);
		r.setPersistenceRequired();
		r.setNoAi(true);
		r.setInjured(false);   // only the lost ones are hurt (see enterHerd)
		level.addFreshEntity(r);
		return r;
	}

	private static void backToWreck(MinecraftServer server, ServerPlayer hero) {
		SleighEntity s = sleigh(server);
		if (s == null) return;
		Vec3 at = s.position().add(forward(s.getYRot()).scale(-4));
		hero.teleportTo(StoryDirector.world(server), at.x, at.y + 0.5, at.z, Set.of(), s.getYRot(), 0f, true);
		hero.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
		StoryDirector.say(hero, "herd_checkpoint", false,
				"pip", "Phew, there you are! Your things are in your gravestone, back where you fell.");
	}

	// ================================================================== SLEIGH_HERD

	/**
	 * The world was reloaded in the middle of the round-up: carry on where it was (same hiding
	 * places, the reindeer already home stay home) instead of starting the hunt over.
	 * False if there's nothing to carry on from.
	 */
	private static boolean resumeHerd(MinecraftServer server, ServerPlayer hero, StoryData data) {
		for (int k = 0; k < 4; k++) if (data.location("herd" + k) == null) return false;
		// (the sleigh may not be loaded yet: the round-up waits for it, see tickHerd)
		SleighEntity s = sleigh(server);
		if (s != null) s.setMode(SleighEntity.MODE_CRASHED);
		Prologue.companionPip(hero);
		Prologue.chico(hero, true);
		// one that was flying home when the game closed got there
		for (int i = 0; i < NAMES.length; i++) {
			if (data.flag("ch4_r" + i) == FOLLOWING) data.setFlag("ch4_r" + i, HOME);
			flyingFor[i] = 0;
		}
		StoryDirector.syncAll(server);
		return true;
	}

	private static void enterHerd(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		repairAt = -1;
		lastHome = -1;
		StoryData data = StoryData.get(server);
		if (StoryDirector.resuming() && resumeHerd(server, hero, data)) return;
		data.setFlag("ch4_outro", 0);
		data.setFlag("calendar_pending", 0);
		removeStoryMobs(server, hero);
		Chapter1.setCalendarFragments(server, 3);
		ServerLevel level = StoryDirector.world(server);
		BlockPos site = ensureWreck(server, hero, jumped);
		SleighEntity s = sleigh(server);
		if (s != null) s.setMode(SleighEntity.MODE_CRASHED);
		Prologue.companionPip(hero);
		Prologue.giveGear(hero);
		Prologue.chico(hero, true);

		// the four hiding places, round the wreck
		double base = level.getRandom().nextDouble() * 360;
		for (int k = 0; k < 4; k++) {
			double a = Math.toRadians(base + k * 90 + level.getRandom().nextDouble() * 40 - 20);
			double r = 55 + level.getRandom().nextDouble() * 25;
			BlockPos spot = Prologue.surface(level, Mth.floor(site.getX() + Math.cos(a) * r), Mth.floor(site.getZ() + Math.sin(a) * r));
			data.setLocation("herd" + k, spot);
			data.setFlag("ch4_seen" + k, 0);
			data.setFlag("ch4_heal" + k, 0);
			buildSpot(level, k, spot, site);
		}
		for (int i = 0; i < NAMES.length; i++) {
			data.setFlag("ch4_r" + i, LOST);
			StoryDirector.syncAll(server);
			BlockPos spot = data.location("herd" + SPOT_OF[i]);
			Vec3 at = lostSpot(level, i, spot);
			spawnReindeer(level, i, at, level.getRandom().nextFloat() * 360f).setInjured(true);
		}
		if (jumped && hero.level() == level) {
			Vec3 at = Vec3.atBottomCenterOf(site).add(3, 0, 3);
			hero.teleportTo(level, at.x, Prologue.surface(level, Mth.floor(at.x), Mth.floor(at.z)).getY(), at.z, Set.of(), 0f, 0f, true);
		}
		StoryDirector.say(hero, "herd_start", false,
				"pip", "Santa's sleigh... I can fix her, you know. Junior Sleigh Mechanic, remember?",
				"pip", "But a sleigh's no good without reindeer, and the team scattered when we crashed. FIVE of them!",
				"pip", "Flurry, Bramble, Nova, Pepper and Sleet. They'll be scared and cold out there...",
				"chico", "*sniff sniff sniff* ...WOOF!",
				"pip", "Chico's got their scent! Follow him, big-folk. When you find one, it'll fly back here by itself.");
	}

	/** Where each lost reindeer stands in its hiding place. */
	private static Vec3 lostSpot(ServerLevel level, int i, BlockPos spot) {
		Vec3 c = Vec3.atBottomCenterOf(spot);
		return switch (i) {
			case 0 -> c;                                   // on the ice floe in the middle of the pond
			case 1 -> c.add(1.5, 0, -1);
			case 2 -> c.add(0, 0, 1.5);                    // backed up against the rock
			case 3 -> c.add(-2, 0, 0);                     // in the barn
			default -> c.add(2, 0, 1);
		};
	}

	private static void buildSpot(ServerLevel level, int k, BlockPos spot, BlockPos wreck) {
		StoryWorld.remember(level, "herd_spot_" + k, spot.offset(-9, -5, -9), spot.offset(9, 8, 9));
		switch (k) {
			case 0 -> buildPond(level, spot);
			case 1 -> {
				for (int n = 0; n < 5; n++) {
					DeerEntity d = ModEntities.DEER.create(level, EntitySpawnReason.EVENT);
					if (d == null) continue;
					double a = n * Math.PI * 2 / 5;
					d.snapTo(spot.getX() + 0.5 + Math.cos(a) * 3, spot.getY(), spot.getZ() + 0.5 + Math.sin(a) * 3,
							level.getRandom().nextFloat() * 360f, 0f);
					d.finalizeSpawn(level, level.getCurrentDifficultyAt(spot), EntitySpawnReason.EVENT, null);
					d.addTag(HERD_TAG);
					d.setPersistenceRequired();
					level.addFreshEntity(d);
				}
			}
			case 2 -> {
				// a snowy boulder the reindeer is backed against, and the bear
				BlockState stone = Blocks.STONE.defaultBlockState(), snow = Blocks.SNOW_BLOCK.defaultBlockState();
				for (int x = -1; x <= 1; x++) {
					for (int y = 0; y <= 2; y++) {
						level.setBlock(spot.offset(x, y, 3), y == 2 ? snow : stone, 2);
						if (y < 2) level.setBlock(spot.offset(x, y, 4), stone, 2);
					}
				}
				PolarBear bear = EntityTypes.POLAR_BEAR.create(level, EntitySpawnReason.EVENT);
				if (bear != null) {
					bear.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() - 3.5, 0f, 0f);
					bear.addTag(HERD_TAG);
					bear.setPersistenceRequired();
					level.addFreshEntity(bear);
				}
			}
			default -> buildBarn(level, spot, wreck);
		}
	}

	/** A frozen pond with an open-water moat round an ice floe (Flurry is stuck on the floe). */
	private static void buildPond(ServerLevel level, BlockPos spot) {
		BlockPos g = spot.below();
		for (int x = -8; x <= 8; x++) {
			for (int z = -8; z <= 8; z++) {
				double d = Math.sqrt(x * x + z * z);
				if (d > 7.5) continue;
				for (int y = 1; y <= 5; y++) level.setBlock(g.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
				if (d <= 1.8) {
					for (int y = -3; y <= 0; y++) level.setBlock(g.offset(x, y, z), Blocks.PACKED_ICE.defaultBlockState(), 2);
				} else if (d <= 4.2) {
					level.setBlock(g.offset(x, -3, z), Blocks.GRAVEL.defaultBlockState(), 2);
					for (int y = -2; y <= 0; y++) level.setBlock(g.offset(x, y, z), Blocks.WATER.defaultBlockState(), 2);
				} else {
					level.setBlock(g.offset(x, -1, z), Blocks.SNOW_BLOCK.defaultBlockState(), 2);
					level.setBlock(g.offset(x, 0, z), Blocks.ICE.defaultBlockState(), 2);
				}
			}
		}
	}

	/** An old elf barn: plank walls, a snowy roof, a wide door facing the wreck, hay inside. */
	private static void buildBarn(ServerLevel level, BlockPos spot, BlockPos wreck) {
		Direction door = Direction.getApproximateNearest(wreck.getX() - spot.getX(), 0, wreck.getZ() - spot.getZ());
		if (door.getAxis().isVertical()) door = Direction.NORTH;
		BlockState plank = Blocks.SPRUCE_PLANKS.defaultBlockState(), log = Blocks.SPRUCE_LOG.defaultBlockState();
		BlockState slab = Blocks.SPRUCE_SLAB.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
		BlockPos g = spot.below();
		for (int x = -5; x <= 5; x++) {
			for (int z = -4; z <= 4; z++) {
				boolean wall = Math.abs(x) == 5 || Math.abs(z) == 4;
				boolean corner = Math.abs(x) == 5 && Math.abs(z) == 4;
				level.setBlock(g.offset(x, 0, z), Blocks.SPRUCE_PLANKS.defaultBlockState(), 2);
				for (int y = 1; y <= 4; y++) level.setBlock(g.offset(x, y, z), wall ? (corner ? log : plank) : air, 2);
				level.setBlock(g.offset(x, 5, z), slab, 2);
				level.setBlock(g.offset(x, 6, z), Blocks.SNOW.defaultBlockState(), 2);
			}
		}
		// the door: three wide, three high, in the wall facing the wreck
		for (int w = -1; w <= 1; w++) {
			for (int y = 1; y <= 3; y++) {
				BlockPos p = door.getAxis() == Direction.Axis.X ? g.offset(door.getStepX() * 5, y, w) : g.offset(w, y, door.getStepZ() * 4);
				level.setBlock(p, air, 2);
			}
		}
		Direction back = door.getOpposite();
		BlockPos hay = g.offset(back.getStepX() * 3, 1, back.getStepZ() * 3);
		level.setBlock(hay, Blocks.HAY_BLOCK.defaultBlockState(), 2);
		level.setBlock(hay.relative(back.getClockWise()), Blocks.HAY_BLOCK.defaultBlockState(), 2);
		level.setBlock(hay.above(), Blocks.HAY_BLOCK.defaultBlockState(), 2);
		level.setBlock(g.offset(3, 1, 2), Blocks.LANTERN.defaultBlockState(), 2);
		level.setBlock(g.offset(-3, 1, -2), Blocks.BARREL.defaultBlockState(), 2);
	}

	private static void tickHerd(MinecraftServer server, ServerPlayer hero) {
		ServerLevel level = StoryDirector.world(server);
		if (hero.level() != level) return;
		beatTicks++;
		StoryData data = StoryData.get(server);
		SleighEntity s = sleigh(server);
		if (s == null) return;
		if (repairAt >= 0) {
			tickRepair(server, hero, s, beatTicks - repairAt);
			return;
		}
		int home = 0;
		for (int i = 0; i < NAMES.length; i++) {
			int state = data.flag("ch4_r" + i);
			ReindeerEntity r = reindeer(level, i);
			if (r == null) {
				BlockPos where = data.location("herd" + SPOT_OF[i]);
				if (!StoryWorld.loadedAt(level, state == HOME || where == null ? s.position() : Vec3.atCenterOf(where))) continue;
				// lost somehow: back where it was hiding (or by the sleigh, if it was home)
				BlockPos spot = data.location("herd" + SPOT_OF[i]);
				if (state == HOME || spot == null) {
					spawnReindeer(level, i, s.position(), s.getYRot());
					harness(s, false);
				} else {
					spawnReindeer(level, i, lostSpot(level, i, spot), 0f).setInjured(true);
				}
				continue;
			}
			if (state == LOST) {
				// a lost reindeer always waits in its hiding place: if it's ended up anywhere else
				// (by the sleigh, say, after a hiccup), it goes back so it can be found
				BlockPos spot = data.location("herd" + SPOT_OF[i]);
				if (spot != null && StoryWorld.loadedAt(level, Vec3.atCenterOf(spot))) {
					Vec3 home0 = lostSpot(level, i, spot);
					if (r.position().distanceToSqr(home0) > 12 * 12) {
						r.setNoAi(true);
						r.setNoGravity(false);
						r.snapTo(home0.x, home0.y, home0.z, r.getYRot(), 0f);
					}
				}
				tickLost(server, hero, level, i, r);
			}
			else if (r.isInjured()) r.setInjured(false);
			else if (state == FOLLOWING) tickFollowing(server, hero, level, i, r, s);
			else home++;
		}
		// the polar bear growls at anyone who comes close
		BlockPos bearSpot = data.location("herd2");
		for (PolarBear bear : level.getEntities(EntityTypeTest.forClass(PolarBear.class), b -> b.isAlive() && b.entityTags().contains(HERD_TAG))) {
			// hurt it enough and it gives up: it lumbers off into the snow and doesn't come back
			if (bear.entityTags().contains(FLED_TAG) || bear.getHealth() <= bear.getMaxHealth() * 0.5F) {
				if (bear.addTag(FLED_TAG)) {
					StoryDirector.say(hero, "herd_bear_fled", false, "pip", "Look at it go! That's right, and STAY away!");
					bear.playSound(net.minecraft.sounds.SoundEvents.POLAR_BEAR_WARNING, 1.5F, 0.8F);
				}
				bear.setTarget(null);
				bear.setLastHurtByMob(null);
				Vec3 away = bear.position().subtract(hero.position()).multiply(1, 0, 1);
				away = away.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : away.normalize();
				Vec3 to = bear.position().add(away.scale(12));
				bear.getNavigation().moveTo(to.x, bear.getY(), to.z, 1.6);
				if (bearSpot != null && bear.position().distanceToSqr(Vec3.atCenterOf(bearSpot)) > 32 * 32) {
					level.sendParticles(ParticleTypes.SNOWFLAKE, bear.getX(), bear.getY() + 1, bear.getZ(), 30, 0.8, 0.8, 0.8, 0.05);
					bear.discard();
				}
				continue;
			}
			if (bear.distanceToSqr(hero) < 16 * 16) bear.setTarget(hero);
			else if (bearSpot != null && bear.getTarget() == null && bear.position().distanceToSqr(Vec3.atCenterOf(bearSpot)) > 10 * 10) {
				bear.getNavigation().moveTo(bearSpot.getX() + 0.5, bearSpot.getY(), bearSpot.getZ() - 3, 1.0);
			}
		}
		if (beatTicks % 20 == 0) {
			hero.sendOverlayMessage(Component.literal("Reindeer back at the sleigh: " + home + "/5").withStyle(ChatFormatting.GOLD));
		}
		// Chico leads to the nearest hiding place that still has someone in it
		if (beatTicks % 40 == 0) {
			PugEntity chico = Prologue.chico(hero, true);
			BlockPos next = nextSpot(server, hero);
			if (chico != null) {
				if (next != null && Prologue.horizontalDistance(hero.position(), next) > 14) chico.leadTo(next, hero);
				else if (chico.isLeading()) chico.stopLeading();
			}
		}
		if (home != lastHome) {
			if (lastHome >= 0 && home > lastHome && home < 5) {
				PipEntity pip = pip(hero);
				if (pip != null) pip.cheer();
				StoryDirector.say(hero, "herd_home_" + home, false, "pip",
						home == 1 ? "One home! Four to go!" : home == 2 ? "That's two! Chico, who's next?"
								: home == 3 ? "Three! We're more than halfway!" : "Four! Just one more reindeer!");
			}
			lastHome = home;
		}
		if (home >= 5) {
			repairAt = beatTicks;
		}
		if (beatTicks % 2400 == 1200 && home < 5) {
			StoryDirector.say(hero, "herd_hint", false, "pip", "Follow Chico! He knows where the reindeer are hiding.");
		}
	}

	private static @Nullable BlockPos nextSpot(MinecraftServer server, ServerPlayer hero) {
		StoryData data = StoryData.get(server);
		BlockPos best = null;
		double bestD = Double.MAX_VALUE;
		for (int i = 0; i < NAMES.length; i++) {
			if (data.flag("ch4_r" + i) != LOST) continue;
			BlockPos spot = data.location("herd" + SPOT_OF[i]);
			if (spot == null) continue;
			double d = Prologue.horizontalDistance(hero.position(), spot);
			if (d < bestD) {
				bestD = d;
				best = spot;
			}
		}
		if (best == null) {
			SleighEntity s = sleigh(server);
			return s == null ? null : s.blockPosition();
		}
		return best;
	}

	private static void tickLost(MinecraftServer server, ServerPlayer hero, ServerLevel level, int i, ReindeerEntity r) {
		StoryData data = StoryData.get(server);
		int k = SPOT_OF[i];
		BlockPos spot = data.location("herd" + k);
		if (spot == null) return;
		double d = hero.distanceTo(r);
		// first sight of each hiding place
		if (data.flag("ch4_seen" + k) == 0 && Prologue.horizontalDistance(hero.position(), spot) < 22) {
			data.setFlag("ch4_seen" + k, 1);
			switch (k) {
				case 0 -> StoryDirector.say(hero, "herd_pond", false,
						"pip", "There! On the ice in the middle of the pond! It's Flurry!",
						"pip", "She's too scared to jump the water. Get over to her and calm her down!");
				case 1 -> StoryDirector.say(hero, "herd_deer", false,
						"pip", "A herd of deer... and one of them is NOT a deer. Look for the one with the glowing antlers!");
				case 2 -> StoryDirector.say(hero, "herd_bear", false,
						"pip", "Oh no, it's Nova, and there's a polar bear! She's trapped against the rocks!",
						"chico", "*GRRR* WOOF WOOF!",
						"pip", "Chase that bear off, big-folk!");
				default -> StoryDirector.say(hero, "herd_barn", false,
						"pip", "An old elf barn! Pepper and Sleet always liked a bit of hay. Let's look inside!");
			}
		}
		if (level.getGameTime() % 30 == i) {
			r.getLookControl().setLookAt(hero);
			if (level.getRandom().nextInt(3) == 0) r.playSound(ModSounds.REINDEER_HURT, 0.4F, 1.3F);
		}
		boolean found = switch (k) {
			case 0 -> d < 3.5;
			case 1 -> d < 4.5;
			case 2 -> d < 16 && level.getEntities(EntityTypeTest.forClass(PolarBear.class),
					b -> b.isAlive() && b.entityTags().contains(HERD_TAG) && !b.entityTags().contains(FLED_TAG)
							&& b.distanceToSqr(Vec3.atCenterOf(spot)) < 30 * 30).isEmpty();
			default -> d < 6;
		};
		if (!found) return;
		// hurt and frightened: they need a treat (and a kind word) before they can fly
		List<String> hurt = new ArrayList<>();
		for (int j = 0; j < NAMES.length; j++) {
			if (SPOT_OF[j] != k || data.flag("ch4_r" + j) != LOST) continue;
			ReindeerEntity rj = j == i ? r : reindeer(level, j);
			if (rj != null && rj.isInjured()) hurt.add(NAMES[j]);
		}
		if (!hurt.isEmpty()) {
			if (data.flag("ch4_heal" + k) == 0) {
				data.setFlag("ch4_heal" + k, 1);
				String who = String.join(" and ", hurt);
				StoryDirector.say(hero, "herd_hurt_" + k, false,
						"pip", who + (hurt.size() > 1 ? " are" : " is") + " hurt, poor thing" + (hurt.size() > 1 ? "s" : "") + "! "
								+ "Give " + (hurt.size() > 1 ? "them" : "her") + " a carrot or a cookie: right-click with it.");
				if (!hero.getInventory().contains(s -> s.is(Items.CARROT) || s.is(Items.COOKIE) || s.is(Items.GOLDEN_CARROT)
						|| s.is(Items.APPLE) || s.is(Items.WHEAT) || s.is(Items.SWEET_BERRIES))) {
					ItemStack cookies = new ItemStack(Items.COOKIE, 6);
					if (!hero.getInventory().add(cookies)) level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level, hero.getX(), hero.getY() + 0.5, hero.getZ(), cookies));
					hero.sendSystemMessage(Component.literal("\u2726 Pip gives you his emergency cookies.").withStyle(ChatFormatting.GOLD));
				}
			}
			return;
		}
		for (int j = 0; j < NAMES.length; j++) {
			if (SPOT_OF[j] == k && data.flag("ch4_r" + j) == LOST) {
				data.setFlag("ch4_r" + j, FOLLOWING);
				StoryDirector.syncAll(server);
				ReindeerEntity rj = j == i ? r : reindeer(level, j);
				if (rj != null) {
					rj.setNoAi(false);
					rj.playSound(ModSounds.REINDEER_JINGLE, 1.0F, 1.1F);
					level.sendParticles(ParticleTypes.HAPPY_VILLAGER, rj.getX(), rj.getY() + 1.5, rj.getZ(), 10, 0.5, 0.5, 0.5, 0);
					if (k == 0) {
						// Flurry leaps the moat to you
						Vec3 to = hero.position().add(rj.position().subtract(hero.position()).normalize().scale(1.5));
						rj.snapTo(to.x, hero.getY(), to.z, rj.getYRot(), 0f);
					}
				}
			}
		}
		PugEntity chico = Prologue.chico(hero, false);
		if (chico != null) chico.bark();
		StoryDirector.say(hero, "herd_found_" + k, false, "pip", switch (k) {
			case 0 -> "That's better! Good girl, Flurry! Fly on home to the sleigh, we'll meet you there!";
			case 1 -> "Bramble! I'd know those antlers anywhere. Off you go, back to the sleigh!";
			case 2 -> "All better! It's okay, Nova, you're safe now. Fly home!";
			default -> "Pepper! Sleet! Both of you, snuggled in the hay! Home to the sleigh, you two!";
		});
	}

	/** Ticks each freed reindeer has been flying home. */
	private static final int[] flyingFor = new int[5];

	/**
	 * A freed reindeer doesn't trail after you: it springs into the air and flies back to the
	 * sleigh by itself, leaving a sparkle trail, and waits there in harness.
	 */
	private static void tickFollowing(MinecraftServer server, ServerPlayer hero, ServerLevel level, int i, ReindeerEntity r, SleighEntity s) {
		int t = ++flyingFor[i];
		if (r.distanceToSqr(s) > 12 * 12 && t < 60) {
			r.setNoGravity(true);
			r.getNavigation().stop();
			Vec3 to = s.position().subtract(r.position());
			Vec3 dir = to.multiply(1, 0, 1).normalize();
			double climb = t < 25 ? 0.35 : 0.12;
			Vec3 next = r.position().add(dir.scale(Math.min(0.2 + t * 0.03, 1.4))).add(0, climb, 0);
			float yaw = (float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG);
			r.snapTo(next.x, next.y, next.z, yaw, 0f);
			r.setYHeadRot(yaw);
			level.sendParticles(ParticleTypes.END_ROD, r.getX(), r.getY() + 0.6, r.getZ(), 2, 0.3, 0.2, 0.3, 0.01);
			level.sendParticles(ParticleTypes.FIREWORK, r.getX(), r.getY() + 0.3, r.getZ(), 1, 0.2, 0.1, 0.2, 0.01);
			if (t == 1) r.playSound(ModSounds.REINDEER_JINGLE, 1.5F, 1.2F);
			return;
		}
		if (r.distanceToSqr(s) > 12 * 12) {
			// out of sight over the snow: it's waiting at the sleigh when you get back
			flyingFor[i] = 0;
			StoryData.get(server).setFlag("ch4_r" + i, HOME);
			r.discard();
			return;
		}
		r.setNoGravity(false);
		flyingFor[i] = 0;
		if (r.distanceToSqr(s) < 12 * 12) {
			StoryData.get(server).setFlag("ch4_r" + i, HOME);
			r.getNavigation().stop();
			harness(s, false);
			r.playSound(ModSounds.REINDEER_JINGLE, 1.0F, 1.0F);
			level.sendParticles(ParticleTypes.END_ROD, r.getX(), r.getY() + 1.5, r.getZ(), 15, 0.5, 0.6, 0.5, 0.03);
		}
	}

	/** All five home: Pip and two mechanic elves fix the sleigh. */
	private static void tickRepair(MinecraftServer server, ServerPlayer hero, SleighEntity s, int t) {
		ServerLevel level = StoryDirector.world(server);
		if (t == 1) {
			harness(s, false);
			Vec3 f = forward(s.getYRot()), side = new Vec3(-f.z, 0, f.x);
			String[] names = {"Cog", "Rivet"};
			for (int n = 0; n < 2; n++) {
				ElfEntity elf = ModEntities.ELF.create(level, EntitySpawnReason.EVENT);
				if (elf == null) continue;
				elf.setup(n == 1, ElfEntity.MECHANIC, level.getRandom());
				elf.setElfName(names[n]);
				Vec3 at = s.position().add(side.scale(n == 0 ? 2.2 : -2.2));
				elf.snapTo(at.x, Prologue.surface(level, Mth.floor(at.x), Mth.floor(at.z)).getY(), at.z, 0f, 0f);
				elf.addTag(HERD_TAG);
				elf.setPersistenceRequired();
				elf.setNoAi(true);
				level.addFreshEntity(elf);
				elf.getLookControl().setLookAt(s);
				level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.5, at.z, 10, 0.3, 0.4, 0.3, 0.02);
			}
			StoryDirector.say(hero, "repair_start", false,
					"pip", "All five! Everyone's home!",
					"mechanic", "Did somebody say SLEIGH REPAIR? Cog and Rivet, North Pole Mechanics, at your service!",
					"pip", "Cog! Rivet! Grab the runners, I'll do the reins. Big-folk, stand back!");
		}
		if (t == 60) {
			for (ElfEntity e : level.getEntities(EntityTypeTest.forClass(ElfEntity.class), e -> e.entityTags().contains(HERD_TAG))) e.startWork(220);
		}
		if (t == 170) {
			// the runners are mended: everyone heaves, and the sleigh rocks back up onto them
			s.setMode(SleighEntity.MODE_READY);
			s.shake(16);
			level.playSound(null, s.blockPosition(), SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 2.0F, 0.6F);
			level.playSound(null, s.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.6F, 1.4F);
			level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.SNOW_BLOCK.defaultBlockState()),
					s.getX(), s.getY() + 0.2, s.getZ(), 60, 1.6, 0.2, 1.6, 0.15);
			StoryDirector.say(hero, "repair_heave", false,
					"mechanic", "Runners are straight! On three... one, two, HEAVE!",
					"pip", "She's back on her feet! Now the reins and the lantern...");
		}
		if (t >= 60 && t <= 260 && t % 8 == 0) {
			level.playSound(null, s.blockPosition(), t % 16 == 0 ? SoundEvents.ANVIL_USE : SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.7F,
					0.9F + level.getRandom().nextFloat() * 0.3F);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, s.getX(), s.getY() + 0.8, s.getZ(), 12, 1.0, 0.5, 1.0, 0.1);
			level.sendParticles(ParticleTypes.END_ROD, s.getX(), s.getY() + 0.8, s.getZ(), 3, 1.0, 0.5, 1.0, 0.03);
			for (ElfEntity e : level.getEntities(EntityTypeTest.forClass(ElfEntity.class), e -> e.entityTags().contains(HERD_TAG))) {
				e.getLookControl().setLookAt(s);
			}
		}
		if (t == 280) {
			s.setMode(SleighEntity.MODE_READY);
			for (ElfEntity e : level.getEntities(EntityTypeTest.forClass(ElfEntity.class), e -> e.entityTags().contains(HERD_TAG))) e.stopWork();
			Vec3 c = s.position();
			level.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 1, c.z, 80, 1.5, 1.0, 1.5, 0.15);
			level.sendParticles(ParticleTypes.FIREWORK, c.x, c.y + 1, c.z, 40, 1.0, 1.0, 1.0, 0.1);
			level.playSound(null, s.blockPosition(), SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.BLOCKS, 1.5F, 1.0F);
			level.playSound(null, s.blockPosition(), ModSounds.REINDEER_JINGLE, SoundSource.BLOCKS, 1.5F, 1.0F);
			for (ElfEntity e : level.getEntities(EntityTypeTest.forClass(ElfEntity.class), e -> e.entityTags().contains(HERD_TAG))) e.cheer();
			PipEntity pip = pip(hero);
			if (pip != null) pip.cheer();
		}
		if (t == 300) StoryDirector.advance(server);
	}

	// ================================================================== SLEIGH_BOARD

	private static void enterBoard(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		ServerLevel level = StoryDirector.world(server);
		if (jumped) {
			removeStoryMobs(server, hero);
			ensureWreck(server, hero, true);
			Prologue.companionPip(hero);
			Prologue.chico(hero, true);
		}
		SleighEntity s = sleigh(server);
		if (s == null) return;
		s.setMode(SleighEntity.MODE_READY);
		for (int i = 0; i < NAMES.length; i++) {
			StoryData.get(server).setFlag("ch4_r" + i, HOME);
			if (reindeer(level, i) == null) spawnReindeer(level, i, s.position(), s.getYRot());
		}
		harness(s, false);
		if (jumped) backToWreck(server, hero);
		// night falls: reindeer fly best by starlight (and the aurora's out, what's left of it)
		long time = level.getOverworldClockTime() % 24000L;
		if (time < 13500 || time > 22000) {
			server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 14000");
		}
		fortress(server, s.position());       // build it now, while everyone's standing about
		StoryDirector.say(hero, "board_go", false,
				"mechanic", "She's good as new! Well... good as slightly-used.",
				"pip", "Look at the sky... the aurora's barely there. It never used to be this dim.",
				"pip", "Krampus must have something to do with it. Whatever he's done, we'll find out from up THERE.",
				"pip", "Climb in, big-folk! I'll take the reins. Chico, on the sack!");
	}

	// ================================================================== the fortress

	/** Krampus's Ice Fortress: found (and built) ~700 blocks away, on the frozen sea if there is one. */
	static IceFortress fortress(MinecraftServer server, Vec3 from) {
		StoryData data = StoryData.get(server);
		ServerLevel level = StoryDirector.world(server);
		BlockPos c = data.location("fortress");
		if (c != null) return new IceFortress(c, data.flag("fortress_angle") / 10.0);
		double best = -1;
		for (int k = 0; k < 24; k++) {
			double a = k * 15;
			for (int dist : new int[] {FORTRESS_DISTANCE, FORTRESS_DISTANCE + 150, FORTRESS_DISTANCE - 100}) {
				BlockPos p = BlockPos.containing(from.x + Math.cos(Math.toRadians(a)) * dist, 63, from.z + Math.sin(Math.toRadians(a)) * dist);
				if (level.getBiome(p).is(FROZEN_SEA)) {
					best = a;
					c = p;
					break;
				}
			}
			if (c != null) break;
		}
		if (c == null) {
			best = level.getRandom().nextDouble() * 360;
			c = BlockPos.containing(from.x + Math.cos(Math.toRadians(best)) * FORTRESS_DISTANCE, 63,
					from.z + Math.sin(Math.toRadians(best)) * FORTRESS_DISTANCE);
		}
		BlockPos ground = Prologue.surface(level, c.getX(), c.getZ()).below();
		double gateAngle = Mth.wrapDegrees(best + 180);     // the gate faces back toward the sleigh
		data.setLocation("fortress", ground);
		data.setFlag("fortress_angle", (int) Math.round(gateAngle * 10));
		IceFortress f = new IceFortress(ground, gateAngle);
		int r = IceFortress.RADIUS + 1;
		StoryWorld.remember(level, "ice_fortress", ground.offset(-r, -11, -r), ground.offset(r, IceFortress.HEIGHT, r));
		f.build(level, level.getRandom());
		return f;
	}

	// ================================================================== the flight

	/** Where the path is at {@code u} (0-1): a gentle S-curve, high over the land, down at the end. */
	private static Vec3 path(IceFortress f, Vec3 from, double u) {
		Vec3 to = f.crashSpot();
		Vec3 d = to.subtract(from).multiply(1, 0, 1);
		Vec3 side = new Vec3(-d.z, 0, d.x).normalize();
		double cruise = Math.max(from.y, to.y) + 42;
		double y;
		if (u < 0.08) y = Mth.lerp(smooth(u / 0.08), from.y + 1, cruise);
		else y = cruise + 4 * Math.sin(u * Math.PI * 3);
		Vec3 flat = from.add(d.scale(u)).add(side.scale(Math.sin(u * Math.PI * 2) * 45 * Math.min(1, u / 0.1)));
		return new Vec3(flat.x, y, flat.z);
	}

	private static double smooth(double t) {
		t = Mth.clamp(t, 0, 1);
		return t * t * (3 - 2 * t);
	}

	private static double pathLength(IceFortress f, Vec3 from) {
		return f.crashSpot().subtract(from).horizontalDistance() * 1.12;
	}

	private static void enterFlight(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		crowsDowned = 0;
		crowsAlive = 0;
		fragU = -1;
		misses = 0;
		crashT = -1;
		ServerLevel level = StoryDirector.world(server);
		if (jumped) {
			removeStoryMobs(server, hero);
			ensureWreck(server, hero, true);
			Prologue.companionPip(hero);
			Prologue.chico(hero, true);
		}
		SleighEntity s = sleigh(server);
		if (s == null) return;
		for (int i = 0; i < NAMES.length; i++) if (reindeer(level, i) == null) spawnReindeer(level, i, s.position(), s.getYRot());
		s.setMode(SleighEntity.MODE_RIDING);
		flightFrom = s.position();
		flightU = 0;
		lateral = vertical = 0;
		fortress(server, flightFrom);
		board(hero, s);
		give(hero, new ItemStack(Items.SNOWBALL, 16), "Pip hands you a bag of snowballs.");
		hero.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 20 * 120, 0));
		StoryDirector.say(hero, "flight_go", false,
				"pip", "Flurry! Bramble! Nova! Pepper! Sleet! UP, UP AND AWAY!",
				"pip", "Whoa-ho-HO! Look where you want to go, big-folk, and she'll follow!");
	}

	static void board(ServerPlayer hero, SleighEntity s) {
		ServerLevel level = (ServerLevel) s.level();
		if (hero.getVehicle() != s) {
			hero.stopRiding();
			hero.teleportTo(level, s.getX(), s.getY() + 0.6, s.getZ(), Set.of(), s.getYRot(), 0f, true);
			hero.startRiding(s, true, true);
		}
		PipEntity pip = pip(hero);
		if (pip != null && pip.getVehicle() != s) {
			pip.stopRiding();
			pip.snapTo(s.getX(), s.getY() + 0.5, s.getZ(), s.getYRot(), 0f);
			pip.startRiding(s, true, true);
		}
		PugEntity chico = Prologue.chico(hero, false);
		if (chico != null && chico.getVehicle() != s) {
			chico.stopRiding();
			chico.stopLeading();
			chico.snapTo(s.getX(), s.getY() + 0.5, s.getZ(), s.getYRot(), 0f);
			chico.startRiding(s, true, true);
		}
	}

	private static void enterAurora(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		ServerLevel level = StoryDirector.world(server);
		if (jumped) {
			enterFlight(server, hero, true);
			flightU = 0.5;
		}
		removeCrows(level, true);
		SleighEntity s = sleigh(server);
		for (int n = 0; n < 5; n++) {
			AuroraWispEntity w = ModEntities.AURORA_WISP.create(level, EntitySpawnReason.EVENT);
			if (w == null || s == null) continue;
			w.setColour(n);
			w.setStory();
			w.addTag(FLIGHT_TAG);
			Vec3 at = s.position().add(forward(s.getYRot()).scale(12)).add(n * 2 - 4, 3, 0);
			w.snapTo(at.x, at.y, at.z, s.getYRot(), 0f);
			w.guide(at);
			level.addFreshEntity(w);
		}
		fragU = flightU + 0.05;
		fragLat = (level.getRandom().nextBoolean() ? 1 : -1) * (7 + level.getRandom().nextDouble() * 4);
		fragVert = 3 + level.getRandom().nextDouble() * 3;
		misses = 0;
		StoryDirector.say(hero, "aurora_in", false,
				"pip", "The crows are turning back! They won't follow us into the aurora!",
				"pip", "Wait... what's that, up ahead? Something glowing, with wisps all round it...",
				"pip", "It's a Star Fragment! THAT's why the aurora's so dim! Steer into it, big-folk, let's grab it!");
	}

	private static void enterCrash(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		if (jumped) {
			enterFlight(server, hero, true);
			flightU = 0.75;
			if (!Chapter1.hasFragment(hero)) giveFragment(hero);
		}
		crashT = -1;
	}

	private static void tickFlight(MinecraftServer server, ServerPlayer hero) {
		ServerLevel level = StoryDirector.world(server);
		SleighEntity s = sleigh(server);
		if (hero.level() != level) return;
		if (s == null) {
			// the sleigh outran its chunks (a story jump): go to it, so they load, and climb back in
			if (hero.getVehicle() instanceof SleighEntity v && hero.distanceToSqr(v) > 32 * 32) {
				hero.stopRiding();
				hero.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0));
				hero.teleportTo(level, v.getX(), v.getY() + 1, v.getZ(), Set.of(), v.getYRot(), 0f, true);
			}
			return;
		}
		beatTicks++;
		StoryBeat beat = StoryDirector.beat(server);
		if (flightFrom == null) flightFrom = s.position();
		IceFortress f = fortress(server, flightFrom);

		if (crashT >= 0) {
			tickCrash(server, hero, s, f);
			return;
		}
		// everyone stays aboard (falling off, dying: back in your seat when you're able)
		if (hero.isAlive() && hero.getVehicle() != s) board(hero, s);
		boolean aboard = hero.getVehicle() == s;
		s.setMode(SleighEntity.MODE_RIDING);

		double speed = beat == StoryBeat.SLEIGH_AURORA ? 0.42 : 0.6;
		if (aboard) flightU = Math.min(1.0, flightU + speed / pathLength(f, flightFrom));
		Vec3 here = path(f, flightFrom, flightU), ahead = path(f, flightFrom, Math.min(1, flightU + 0.002));
		Vec3 dir = ahead.subtract(here).multiply(1, 0, 1).normalize();
		Vec3 side = new Vec3(-dir.z, 0, dir.x);
		// steer by looking: left/right moves you across, up/down climbs and dives
		float pathYaw = (float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG);
		double rel = Mth.wrapDegrees(hero.getYRot() - pathYaw);
		// (yaw grows clockwise: looking right is a positive rel, and +side is the sleigh's right)
		double wantLat = Mth.clamp(rel / 40.0, -1, 1) * 16, wantVert = Mth.clamp(-hero.getXRot() / 35.0, -1, 1) * 9;
		if (crashT < 0 && flightU > 0.08) {
			lateral += (wantLat - lateral) * 0.045;
			vertical += (wantVert - vertical) * 0.045;
		}
		Vec3 pos = here.add(side.scale(lateral)).add(0, vertical, 0);
		s.steer(pos);
		harness(s, true);
		if (hero.hurtTime == 9) s.shake(10);

		if (beat == StoryBeat.SLEIGH_FLIGHT) tickCrows(server, hero, level, s, dir);
		else if (beat == StoryBeat.SLEIGH_AURORA) tickAurora(server, hero, level, s, f, side);
		else tickApproach(server, hero, level, s, f);

		if (beatTicks % 200 == 0 && hero.getInventory().countItem(Items.SNOWBALL) < 6 && beat == StoryBeat.SLEIGH_FLIGHT) {
			give(hero, new ItemStack(Items.SNOWBALL, 16 - hero.getInventory().countItem(Items.SNOWBALL)), "Pip passes you more snowballs.");
		}
	}

	private static void tickCrows(MinecraftServer server, ServerPlayer hero, ServerLevel level, SleighEntity s, Vec3 dir) {
		List<? extends ShadowCrowEntity> crows = level.getEntities(EntityTypeTest.forClass(ShadowCrowEntity.class),
				c -> c.isAlive() && c.entityTags().contains(FLIGHT_TAG));
		if (crows.size() < crowsAlive) crowsDowned += crowsAlive - crows.size();
		int downedBefore = crowsDowned - (crowsAlive - crows.size());
		crowsAlive = crows.size();
		if (downedBefore < 3 && crowsDowned >= 3) {
			StoryDirector.say(hero, "crows_three", false, "pip", "Nice shot! Keep 'em coming!");
		}
		if (flightU > 0.1 && flightU < 0.48) {
			int max = flightU < 0.25 ? 3 : 5;
			if (crows.size() < max && beatTicks % 35 == 0) {
				ShadowCrowEntity c = ModEntities.SHADOW_CROW.create(level, EntitySpawnReason.EVENT);
				if (c != null) {
					Vec3 side = new Vec3(-dir.z, 0, dir.x);
					double sx = (level.getRandom().nextDouble() * 2 - 1) * 14;
					Vec3 at = s.position().subtract(dir.scale(18 + level.getRandom().nextDouble() * 8)).add(side.scale(sx))
							.add(0, 2 + level.getRandom().nextDouble() * 6, 0);
					c.snapTo(at.x, at.y, at.z, s.getYRot(), 0f);
					c.addTag(FLIGHT_TAG);
					c.addTag(ShadowCrowEntity.STORY_TAG);
					c.setPersistenceRequired();
					c.setPace(1.25);
					level.addFreshEntity(c);
					c.setTarget(hero);
					crowsAlive++;
					if (beatTicks % 140 == 0) c.caw();
				}
			}
		}
		if (beatTicks == 160) {
			level.playSound(null, hero.blockPosition(), SoundEvents.PARROT_AMBIENT, SoundSource.HOSTILE, 2.0F, 0.4F);
			StoryDirector.say(hero, "crows_come", false,
					"pip", "Uh-oh. Crows. BIG crows, with glowing eyes... those are Krampus's!",
					"pip", "Throw snowballs at them! One hit and they're done for!");
		}
		for (ShadowCrowEntity c : crows) {
			if (c.getTarget() != hero) c.setTarget(hero);
			if (c.distanceToSqr(s) > 70 * 70) c.discard();
		}
		if (flightU >= 0.5) StoryDirector.advance(server);
	}

	private static void tickAurora(MinecraftServer server, ServerPlayer hero, ServerLevel level, SleighEntity s, IceFortress f, Vec3 side) {
		if (fragU < 0) {
			fragU = flightU + 0.05;
			fragLat = 8;
			fragVert = 4;
		}
		// the fragment drifts ahead in the aurora, the wisps circling it
		Vec3 fc = path(f, flightFrom, fragU);
		Vec3 fd = path(f, flightFrom, Math.min(1, fragU + 0.002)).subtract(fc).multiply(1, 0, 1).normalize();
		Vec3 fside = new Vec3(-fd.z, 0, fd.x);
		Vec3 fp = fc.add(fside.scale(fragLat)).add(0, fragVert + 0.4 * Math.sin(beatTicks * 0.15), 0);
		ItemEntity frag = fragment;
		if (frag == null || !frag.isAlive()) {
			frag = new ItemEntity(level, fp.x, fp.y, fp.z, new ItemStack(ModItems.STAR_FRAGMENT));
			frag.setNoGravity(true);
			frag.setNeverPickUp();
			frag.setUnlimitedLifetime();
			frag.setGlowingTag(true);
			frag.addTag(FLIGHT_TAG);
			level.addFreshEntity(frag);
			fragment = frag;
		}
		frag.setDeltaMovement(Vec3.ZERO);
		frag.setPos(fp);
		if (beatTicks % 2 == 0) level.sendParticles(ParticleTypes.END_ROD, fp.x, fp.y + 0.3, fp.z, 3, 0.3, 0.3, 0.3, 0.02);
		int n = 0;
		for (AuroraWispEntity w : level.getEntities(EntityTypeTest.forClass(AuroraWispEntity.class), w -> w.entityTags().contains(FLIGHT_TAG))) {
			double a = beatTicks * 0.12 + n * Math.PI * 2 / 5;
			w.guide(fp.add(Math.cos(a) * 2.2, Math.sin(a * 0.7) * 1.2, Math.sin(a) * 2.2));
			if (beatTicks % 100 == n * 20) w.beckon();
			n++;
		}
		// the hero sits at the back of the sleigh: catch it within reach of the seat
		Vec3 seat = s.position().add(0, 1.2, 0);
		if (seat.distanceTo(fp) < 3.2) {
			frag.discard();
			fragment = null;
			giveFragment(hero);
			level.sendParticles(ParticleTypes.END_ROD, fp.x, fp.y, fp.z, 80, 1.0, 1.0, 1.0, 0.25);
			level.sendParticles(ParticleTypes.FIREWORK, fp.x, fp.y, fp.z, 40, 1.0, 1.0, 1.0, 0.15);
			level.playSound(null, hero.blockPosition(), SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.PLAYERS, 2.0F, 1.0F);
			level.playSound(null, hero.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 2.0F, 0.8F);
			for (AuroraWispEntity w : level.getEntities(EntityTypeTest.forClass(AuroraWispEntity.class), w -> w.entityTags().contains(FLIGHT_TAG))) {
				w.happy();
			}
			PipEntity pip = pip(hero);
			if (pip != null) pip.cheer();
			StoryDirector.say(hero, "aurora_caught", false,
					"pip", "GOT IT! Fragment number four!",
					"pip", "Look! LOOK at the sky! The aurora's back, brighter than ever!");
			StoryDirector.advance(server);
			return;
		}
		// sailed past it: the wisps bring it round again
		if (flightU > fragU + 0.004) {
			misses++;
			fragU = flightU + 0.045;
			fragLat = misses >= 2 ? 0 : (level.getRandom().nextBoolean() ? 1 : -1) * (5 + level.getRandom().nextDouble() * 4);
			fragVert = misses >= 2 ? 1 : 2 + level.getRandom().nextDouble() * 3;
			StoryDirector.say(hero, "aurora_miss_" + Math.min(misses, 3), false, "pip", misses >= 2
					? "Missed again! Okay, the wisps are putting it right in front of us. Steady... steady..."
					: "Missed! Don't worry, the wisps are bringing it round. Look right at it as we come in!");
		}
		if (beatTicks % 400 == 200) {
			StoryDirector.say(hero, "aurora_hint", false, "pip", "Look toward the glowing fragment, and the sleigh will steer that way!");
		}
	}

	/** Fragment in hand, the fortress ahead: Krampus throws. */
	private static void tickApproach(MinecraftServer server, ServerPlayer hero, ServerLevel level, SleighEntity s, IceFortress f) {
		// the wisps dance off into the sky
		for (AuroraWispEntity w : level.getEntities(EntityTypeTest.forClass(AuroraWispEntity.class), w -> w.entityTags().contains(FLIGHT_TAG))) {
			w.guide(w.position().add(0, 0.6, 0).add(forward(w.getYRot()).scale(0.3)));
			if (w.getY() > s.getY() + 25) w.fade();
		}
		double toGate = s.position().subtract(f.crashSpot()).horizontalDistance();
		if (shadow == null && toGate < 170) {
			KrampusEntity k = ModEntities.KRAMPUS.create(level, EntitySpawnReason.EVENT);
			if (k != null) {
				k.setCameo();
				k.addTag(FLIGHT_TAG);
				Vec3 at = f.spire().add(0, IceFortress.SPIRE_H, 0);
				k.snapTo(at.x, at.y, at.z, 0f, 0f);
				level.addFreshEntity(k);
				shadow = k;
			}
			StoryDirector.say(hero, "fortress_see", false,
					"pip", "What IS that? Towers... walls of ice... out here on the frozen sea...",
					"pip", "It's his fortress. Krampus's Ice Fortress. Grandpa's in there somewhere!",
					"krampus", "Hohoho... a sleigh, flying right up to MY door? How thoughtful.",
					"krampus", "Allow me to help you... LAND.");
		}
		KrampusEntity k = shadow;
		if (k != null) k.getLookControl().setLookAt(hero, 30, 30);
		if (boulder == null && shadow != null && toGate < 120) {
			YetiBoulderEntity b = ModEntities.YETI_BOULDER.create(level, EntitySpawnReason.EVENT);
			if (b != null) {
				boulderFrom = f.spire().add(0, IceFortress.SPIRE_H + 2, 0);
				b.snapTo(boulderFrom.x, boulderFrom.y, boulderFrom.z, 0f, 0f);
				b.setNoGravity(true);
				b.addTag(FLIGHT_TAG);
				level.addFreshEntity(b);
				boulder = b;
				boulderT = 0;
				level.playSound(null, hero.blockPosition(), SoundEvents.WITCH_CELEBRATE, SoundSource.HOSTILE, 2.5F, 0.4F);
				level.playSound(null, BlockPos.containing(boulderFrom), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 4.0F, 0.6F);
			}
		}
		YetiBoulderEntity b = boulder;
		if (b != null && boulderFrom != null) {
			boulderT++;
			Vec3 target = s.position().add(0, 0.8, 0);
			Vec3 p = boulderFrom.lerp(target, Math.min(1, boulderT / 45.0)).add(0, Math.sin(Math.min(1, boulderT / 45.0) * Math.PI) * 10, 0);
			b.setDeltaMovement(Vec3.ZERO);
			b.setPos(p);
			level.sendParticles(ParticleTypes.SNOWFLAKE, p.x, p.y, p.z, 6, 0.4, 0.4, 0.4, 0.02);
			if (boulderT == 25) {
				StoryDirector.say(hero, "boulder", false, "pip", "INCOMING!");
			}
			if (boulderT >= 45) {
				b.discard();
				boulder = null;
				level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y, p.z, 1, 0, 0, 0, 0);
				level.sendParticles(ParticleTypes.ITEM_SNOWBALL, p.x, p.y, p.z, 60, 1.5, 1.5, 1.5, 0.3);
				level.playSound(null, BlockPos.containing(p), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3.0F, 0.8F);
				level.playSound(null, BlockPos.containing(p), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 3.0F, 0.6F);
				hero.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 50, 0));
				s.shake(200);
				s.setMode(SleighEntity.MODE_FALLING);
				crashT = 0;
				crashFrom = s.position();
				// the team breaks free and scatters
				for (int i = 0; i < NAMES.length; i++) {
					ReindeerEntity r = reindeer(level, i);
					if (r != null) {
						r.setNoAi(true);
						r.setNoGravity(true);
					}
				}
			}
		}
		// never reach the end without the throw
		if (flightU >= 0.99 && crashT < 0 && boulder == null) {
			crashT = 0;
			crashFrom = s.position();
			s.setMode(SleighEntity.MODE_FALLING);
		}
	}

	/** Down she goes, spinning, onto the ice before the gate. */
	private static void tickCrash(MinecraftServer server, ServerPlayer hero, SleighEntity s, IceFortress f) {
		ServerLevel level = StoryDirector.world(server);
		crashT++;
		int t = crashT;
		Vec3 land = f.crashSpot();
		land = new Vec3(land.x, Prologue.surface(level, Mth.floor(land.x), Mth.floor(land.z)).getY(), land.z);
		if (t <= 80 && crashFrom != null) {
			double k = t / 80.0;
			Vec3 p = crashFrom.lerp(land, k).add(0, Math.sin(k * Math.PI) * 6 * (1 - k), 0);
			s.steer(p);
			s.setYRot(s.getYRot() + 9f);
			if (t % 3 == 0) level.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y + 0.5, p.z, 4, 0.5, 0.3, 0.5, 0.02);
			if (hero.isAlive() && hero.getVehicle() != s) board(hero, s);
			// the reindeer scatter upward and away
			for (int i = 0; i < NAMES.length; i++) {
				ReindeerEntity r = reindeer(level, i);
				if (r == null) continue;
				double a = i * Math.PI * 2 / 5;
				r.snapTo(r.getX() + Math.cos(a) * 0.5, r.getY() + 0.25, r.getZ() + Math.sin(a) * 0.5, r.getYRot() + 6, 0f);
			}
		}
		if (t == 81) {
			s.steer(land);
			s.setMode(SleighEntity.MODE_CRASHED);
			level.playSound(null, BlockPos.containing(land), ModSounds.SLEIGH_CRASH_FAR, SoundSource.BLOCKS, 3.0F, 1.0F);
			level.playSound(null, BlockPos.containing(land), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 2.0F, 1.2F);
			level.sendParticles(ParticleTypes.SNOWFLAKE, land.x, land.y + 0.5, land.z, 120, 3.0, 1.0, 3.0, 0.2);
			level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, land.x, land.y + 0.5, land.z, 20, 1.5, 0.5, 1.5, 0.02);
			Vec3 side = new Vec3(-forward(s.getYRot()).z, 0, forward(s.getYRot()).x);
			for (Entity e : List.copyOf(s.getPassengers())) {
				e.stopRiding();
				e.fallDistance = 0;
				Vec3 at = land.add(side.scale(e == hero ? 2.5 : e instanceof PipEntity ? 3.5 : -2.5));
				e.snapTo(at.x, Prologue.surface(level, Mth.floor(at.x), Mth.floor(at.z)).getY(), at.z, s.getYRot() + 180, 0f);
				if (e instanceof ServerPlayer sp) sp.teleportTo(level, at.x, e.getY(), at.z, Set.of(), s.getYRot() + 180, 0f, true);
			}
			hero.fallDistance = 0;
			hero.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2));
			// the reindeer land in a heap round the sleigh, dazed but fine
			for (int i = 0; i < NAMES.length; i++) {
				ReindeerEntity r = reindeer(level, i);
				if (r == null) continue;
				double a = i * Math.PI * 2 / 5 + 0.4;
				Vec3 at = land.add(Math.cos(a) * 6, 0, Math.sin(a) * 6);
				r.snapTo(at.x, Prologue.surface(level, Mth.floor(at.x), Mth.floor(at.z)).getY(), at.z, level.getRandom().nextFloat() * 360f, 0f);
				r.setNoGravity(false);
				r.setNoAi(true);     // they rest by the sleigh: no trailing (and jingling) after the hero
			}
			removeShadow();
			for (AuroraWispEntity w : level.getEntities(EntityTypeTest.forClass(AuroraWispEntity.class), w -> w.entityTags().contains(FLIGHT_TAG))) {
				w.fade();
			}
		}
		if (t == 140) {
			PugEntity chico = Prologue.chico(hero, false);
			if (chico != null) chico.bark();
			StoryDirector.say(hero, "crash_down", false,
					"pip", "Owww... everybody okay? Chico? Big-folk?",
					"chico", "*shakes off the snow* ...WOOF.",
					"pip", "We crashed. AGAIN. Right in front of his front door...",
					"pip", "Just like the night all this started. Funny, huh?");
		}
		if (t == 420) {
			// the fragment flies home on its own
			takeFragments(hero);
			StoryData.get(server).setFlag("calendar_pending", 4);
			Vec3 p = hero.position().add(0, 1.5, 0);
			level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 60, 0.3, 3.0, 0.3, 0.3);
			level.playSound(null, hero.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 2.0F, 1.2F);
			hero.sendSystemMessage(Component.literal("✦ The Star Fragment rises out of your hands and streaks away home to the Advent Calendar!")
					.withStyle(ChatFormatting.GOLD));
			StoryDirector.say(hero, "fragment_home", false,
					"pip", "Whoa! The fragment! It's flying off on its own... back toward home!",
					"pip", "It's going to the calendar. The Star wants to be whole again. Four pieces now... just ONE left.",
					"pip", "And I bet I know who has it.");
		}
		if (t == 700) StoryDirector.advance(server);
	}

	// ================================================================== CHAPTER_4_DONE

	private static void tickOutro(MinecraftServer server, ServerPlayer hero) {
		beatTicks++;
		StoryData data = StoryData.get(server);
		if (beatTicks == 60 && data.flag("ch4_outro") == 0) {
			data.setFlag("ch4_outro", 1);
			StoryDirector.say(hero, "ch4_outro", false,
					"pip", "Big-folk... look at it. Krampus's Ice Fortress.",
					"pip", "Grandpa's in there. Wick, Bolt, little Button... and the last piece of the Star.",
					"chico", "*low growl*",
					"pip", "We'll need everything we've got. Rest up. Sharpen that candy cane.",
					"pip", "This is it. Tomorrow... we take back Christmas.");
		}
		if (beatTicks == 520 && data.flag("ch4_outro") == 1) {
			data.setFlag("ch4_outro", 2);
			StoryDirector.titleCard(server, "TO BE CONTINUED", "Finale: Krampus's Ice Fortress");
		}
		if (beatTicks % 6000 == 3000 && data.flag("ch4_outro") == 2) {
			StoryDirector.say(hero, "fin_ready", false, "pip",
					"Whenever you're ready, big-folk: tap the Advent Calendar, or just walk up to the fortress gate.");
		}
		deliverPendingFragment(server, hero);
		if (data.flag("ch4_outro") == 2 && beatTicks > 200) Finale.checkStartAtGate(server, hero);
	}

	/** The fourth fragment arrives at the calendar the next time it's loaded. */
	static void deliverPendingFragment(MinecraftServer server, ServerPlayer hero) {
		StoryData data = StoryData.get(server);
		int pending = data.flag("calendar_pending");
		if (pending <= 0 || server.getTickCount() % 20 != 0) return;
		BlockPos cal = data.location("calendar");
		ServerLevel level = StoryDirector.world(server);
		if (cal == null || !level.isLoaded(cal) || !level.getBlockState(cal).is(ModBlocks.ADVENT_CALENDAR)) return;
		BlockState st = level.getBlockState(cal);
		if (st.getValue(AdventCalendarBlock.FRAGMENTS) < pending) {
			level.setBlock(cal, st.setValue(AdventCalendarBlock.FRAGMENTS, pending), net.minecraft.world.level.block.Block.UPDATE_ALL);
			level.sendParticles(ParticleTypes.END_ROD, cal.getX() + 0.5, cal.getY() + 1, cal.getZ() + 0.5, 40, 0.4, 1.0, 0.4, 0.1);
			Chapter1.onFragmentInserted(level, cal, hero, pending);
		}
		data.setFlag("calendar_pending", 0);
	}

	// ================================================================== helpers

	private static void give(ServerPlayer hero, ItemStack stack, String msg) {
		if (!hero.getInventory().add(stack)) {
			hero.level().addFreshEntity(new ItemEntity(hero.level(), hero.getX(), hero.getY() + 0.5, hero.getZ(), stack));
		}
		hero.sendSystemMessage(Component.literal("✦ " + msg).withStyle(ChatFormatting.GOLD));
	}

	private static void giveFragment(ServerPlayer hero) {
		give(hero, new ItemStack(ModItems.STAR_FRAGMENT), "You have the Star Fragment!");
	}

	private static void takeFragments(ServerPlayer hero) {
		var inv = hero.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			if (inv.getItem(i).is(ModItems.STAR_FRAGMENT)) inv.setItem(i, ItemStack.EMPTY);
		}
	}

	private static @Nullable PipEntity pip(ServerPlayer hero) {
		List<? extends PipEntity> pips = hero.level().getEntities(EntityTypeTest.forClass(PipEntity.class),
				p -> p.isAlive() && p.entityTags().contains(Prologue.TAG));
		return pips.isEmpty() ? null : pips.getFirst();
	}

	private static void removeCrows(ServerLevel level, boolean poof) {
		for (ShadowCrowEntity c : level.getEntities(EntityTypeTest.forClass(ShadowCrowEntity.class), c -> c.entityTags().contains(FLIGHT_TAG))) {
			if (poof) level.sendParticles(ParticleTypes.LARGE_SMOKE, c.getX(), c.getY(), c.getZ(), 10, 0.3, 0.3, 0.3, 0.02);
			c.discard();
		}
	}

	private static void removeShadow() {
		if (shadow != null) shadow.discard();
		shadow = null;
	}

	private static void removeStoryMobs(MinecraftServer server, @Nullable ServerPlayer hero) {
		removeShadow();
		if (boulder != null) boulder.discard();
		boulder = null;
		if (fragment != null) fragment.discard();
		fragment = null;
		StoryWorld.purge(server, HERD_TAG, FLIGHT_TAG);
		for (ServerLevel level : server.getAllLevels()) {
			List<Entity> gone = new ArrayList<>();
			for (Entity e : level.getAllEntities()) {
				if (e.entityTags().contains(HERD_TAG) || e.entityTags().contains(FLIGHT_TAG)) gone.add(e);
			}
			for (Entity e : gone) {
				e.ejectPassengers();
				e.stopRiding();
				e.discard();
			}
		}
		SleighEntity s = sleigh(server);
		if (s != null) s.ejectPassengers();
	}

	private static void reset(MinecraftServer server) {
		removeStoryMobs(server, StoryDirector.hero(server));
		flightFrom = null;
		crashT = -1;
		repairAt = -1;
		StoryData data = StoryData.get(server);
		data.setFlag("ch4_outro", 0);
		data.setFlag("calendar_pending", 0);
		data.setLocation("fortress", null);
	}
}
