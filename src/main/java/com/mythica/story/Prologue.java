package com.mythica.story;

import com.mythica.block.ModBlocks;
import com.mythica.block.PresentBlock;
import com.mythica.entity.ModEntities;
import com.mythica.entity.PipEntity;
import com.mythica.entity.PugEntity;
import com.mythica.entity.SleighEntity;
import com.mythica.sound.ModSounds;
import com.mythica.story.StoryDirector.BeatHandler;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * The Prologue, "The Crash":
 *
 * <ol>
 * <li>CRASH: Santa's sleigh streaks over the player's head, sputtering, and comes down
 * about 170 blocks away. A boom, a flash on the horizon, a column of smoke.</li>
 * <li>FOLLOW_CHICO: Chico sniffs the air and leads the way, leaving glowing paw prints.</li>
 * <li>MEET_PIP: at the wreck (trench, broken sleigh, presents, the smashed Star crate) Pip
 * lies dazed. Talking to Pip: Krampus shattered the Christmas Star into five fragments...</li>
 * <li>PLACE_CALENDAR: Pip hands over the Advent Calendar and tags along. Placing it at the
 * player's base starts Chapter 1.</li>
 * </ol>
 *
 * The crash site is generated near the player (saved as the "crash" location) and rebuilt
 * when the chapter is restarted.
 */
public final class Prologue {
	static final String TAG = "mythica_story";
	private static final int CRASH_DISTANCE = 170;

	// CRASH sequence (not saved: a reload during the 15-second flyover just replays it)
	private static int crashTick;
	private static int crashedAt = -1;
	private static @Nullable SleighEntity flyingSleigh;
	private static Vec3 travel = new Vec3(0, 0, 1);

	private static int beatTicks;
	private static boolean pipMoaned;
	private static int nearPipTicks;
	private static boolean talking;

	private Prologue() {
	}

	public static void register() {
		StoryDirector.handle(StoryBeat.CRASH, new BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				startCrash(server, hero);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickCrash(server, hero);
			}
		});
		StoryDirector.handle(StoryBeat.FOLLOW_CHICO, new BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				ensureSite(server, hero, jumped);
				beatTicks = 0;
				PugEntity chico = chico(hero, true);
				if (chico != null) chico.sniff();
				StoryDirector.say(hero, "scent", false,
						"chico", "*sniff sniff* ...*SNIFF*... WOOF!",
						"narrator", "Chico has caught a scent! Follow his glowing paw prints.");
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickFollow(server, hero);
			}
		});
		StoryDirector.handle(StoryBeat.MEET_PIP, new BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				BlockPos site = ensureSite(server, hero, jumped);
				beatTicks = 0;
				pipMoaned = false;
				nearPipTicks = 0;
				talking = false;
				PipEntity pip = storyPip(server.overworld(), site, true);
				if (pip != null) pip.setDazed(true);
				PugEntity chico = chico(hero, false);
				if (chico != null) chico.stopLeading();
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickMeetPip(server, hero);
			}

			@Override
			public void dialogueDone(MinecraftServer server, ServerPlayer player, String id) {
				if (id.equals("pip_intro")) finishPipIntro(server, player);
			}
		});
		StoryDirector.handle(StoryBeat.PLACE_CALENDAR, new BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				beatTicks = 0;
				if (jumped) {
					giveCalendar(hero);
					companionPip(hero);
				}
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				if (++beatTicks % 1200 == 0) {
					StoryDirector.say(hero, "calendar_hint", false, "pip", beatTicks % 2400 == 0
							? "Anywhere you call home will do! Just set the calendar down."
							: "Your base, your house, by your bed... somewhere safe for the calendar!");
				}
			}

			@Override
			public void dialogueDone(MinecraftServer server, ServerPlayer player, String id) {
				if (id.equals("calendar_placed")) StoryDirector.setBeat(server, StoryBeat.CAVE_SCENT, false);
			}
		});
		StoryDirector.onReset(Prologue::reset);

		// /mythica story testsite <x y z>: builds a crash site there (for testing the generator).
		net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, env) -> dispatcher.register(
				net.minecraft.commands.Commands.literal("mythica")
						.requires(net.minecraft.commands.Commands.hasPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS))
						.then(net.minecraft.commands.Commands.literal("story").then(net.minecraft.commands.Commands.literal("testsite")
								.then(net.minecraft.commands.Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
										.executes(ctx -> {
											ServerLevel level = ctx.getSource().getServer().overworld();
											BlockPos at = net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(ctx, "pos");
											BlockPos site = surface(level, at.getX(), at.getZ());
											buildSite(level, site, new Vec3(1, 0, 0.3));
											SleighEntity sleigh = ModEntities.SLEIGH.create(level, EntitySpawnReason.EVENT);
											if (sleigh != null) {
												sleigh.launch(Vec3.atCenterOf(site).add(-60, 30, 0), Vec3.atCenterOf(site), 80);
												level.addFreshEntity(sleigh);
											}
											int sleighs = level.getEntities(EntityTypeTest.forClass(SleighEntity.class), Entity::isAlive).size();
											int pips = level.getEntities(EntityTypeTest.forClass(PipEntity.class), Entity::isAlive).size();
											int presents = 0, prints = 0;
											for (BlockPos p : BlockPos.betweenClosed(site.offset(-9, -4, -9), site.offset(9, 4, 9))) {
												if (level.getBlockState(p).is(ModBlocks.PRESENT)) presents++;
											}
											boolean printed = com.mythica.block.PawPrintBlock.place(level, site.offset(-12, 0, 6), Direction.EAST);
											String msg = "site at " + site.toShortString() + ": sleighs=" + sleighs + " pips=" + pips
													+ " presents=" + presents + " pawprint=" + printed;
											ctx.getSource().sendSuccess(() -> Component.literal(msg), false);
											return 1;
										}))))));
	}

	// ================================================================== CRASH

	private static void startCrash(MinecraftServer server, ServerPlayer hero) {
		crashTick = 0;
		crashedAt = -1;
		if (flyingSleigh != null) flyingSleigh.discard();
		flyingSleigh = null;
		removeStoryEntities(server);
		ServerLevel level = server.overworld();
		StoryData data = StoryData.get(server);
		BlockPos site = data.location("crash");
		if (site == null || hero.level() == level && horizontalDistance(hero.position(), site) > 400) {
			site = chooseSite(level, hero);
			data.setLocation("crash", site);
		}
		Vec3 from = hero.level() == level ? hero.position() : Vec3.atCenterOf(site).subtract(0, 0, CRASH_DISTANCE);
		travel = new Vec3(site.getX() + 0.5 - from.x, 0, site.getZ() + 0.5 - from.z).normalize();
		data.setFlag("crash_dx", Math.round((float) travel.x * 1000));
		data.setFlag("crash_dz", Math.round((float) travel.z * 1000));
	}

	private static void tickCrash(MinecraftServer server, ServerPlayer hero) {
		ServerLevel level = server.overworld();
		if (hero.level() != level) return;   // the sky show needs the hero in the Overworld
		BlockPos site = StoryData.get(server).location("crash");
		if (site == null) return;
		crashTick++;

		if (crashTick == 30) {
			// Chico hears it first.
			PugEntity chico = chico(hero, true);
			if (chico != null) chico.sniff();
		}
		if (crashTick == 50) {
			// Launch: comes from behind the player, a little to the side, high up.
			Vec3 side = travel.yRot(Mth.HALF_PI);
			double groundY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, hero.getBlockX(), hero.getBlockZ());
			Vec3 from = hero.position().subtract(travel.scale(45)).add(side.scale(10));
			from = new Vec3(from.x, Math.max(hero.getY(), groundY) + 34, from.z);
			Vec3 to = Vec3.atBottomCenterOf(site).add(0, 1, 0);
			SleighEntity sleigh = ModEntities.SLEIGH.create(level, EntitySpawnReason.EVENT);
			if (sleigh != null) {
				sleigh.launch(from, to, (int) (from.distanceTo(to) / 1.1));
				level.addFreshEntity(sleigh);
				flyingSleigh = sleigh;
			}
		}
		if (crashTick == 85) {
			level.playSound(null, hero.getX(), hero.getY() + 16, hero.getZ(), ModSounds.SLEIGH_FLYBY, SoundSource.AMBIENT, 2.5F, 1.0F);
			StoryDirector.say(hero, "flyby", false,
					"pip", "WHOAAA! Hold on, hold on, HOLD ONNN!",
					"pip", "Somebody catch meeeee!");
		}

		SleighEntity sleigh = flyingSleigh;
		if (crashedAt < 0 && sleigh != null && crashTick > 50) {
			boolean outOfSight = horizontalDistance(hero.position(), sleigh.blockPosition()) > 115;
			if (sleigh.isFlightOver() || outOfSight || sleigh.progress() > 0.97f) {
				sleigh.discard();
				flyingSleigh = null;
				crashedAt = crashTick;
				buildSite(level, site, travel);
			}
		}
		if (crashedAt < 0) return;

		int since = crashTick - crashedAt;
		smoke(level, hero, site, crashTick);
		if (since == 1) {
			// A flash and a fireball on the horizon...
			level.sendParticles(hero, ParticleTypes.EXPLOSION_EMITTER, true, true, site.getX() + 0.5, site.getY() + 2, site.getZ() + 0.5,
					2, 1, 1, 1, 0);
			level.sendParticles(hero, ParticleTypes.FIREWORK, true, true, site.getX() + 0.5, site.getY() + 3, site.getZ() + 0.5,
					60, 1.5, 1.5, 1.5, 0.3);
		}
		if (since == 14) {
			// ...and the boom arrives a moment later, from that direction.
			level.playSound(null, hero.getX() + travel.x * 16, hero.getY() + 2, hero.getZ() + travel.z * 16,
					ModSounds.SLEIGH_CRASH_FAR, SoundSource.AMBIENT, 2.5F, 1.0F);
		}
		if (since == 50) {
			PugEntity chico = chico(hero, true);
			if (chico != null) chico.bark();
			StoryDirector.say(hero, "crashed", false,
					"chico", "WOOF! WOOF WOOF!",
					"narrator", "Something just crashed out there... and Chico wants to go and look!");
		}
		if (since == 130) StoryDirector.advance(server);
	}

	// ================================================================== FOLLOW_CHICO

	private static void tickFollow(MinecraftServer server, ServerPlayer hero) {
		ServerLevel level = server.overworld();
		BlockPos site = StoryData.get(server).location("crash");
		if (site == null || hero.level() != level) return;
		beatTicks++;
		smoke(level, hero, site, beatTicks);
		if (beatTicks >= 40 && beatTicks % 40 == 0) {
			PugEntity chico = chico(hero, true);
			if (chico != null && !chico.hasArrived()) chico.leadTo(site, hero);
		}
		if (horizontalDistance(hero.position(), site) < 16) {
			PugEntity chico = chico(hero, false);
			if (chico != null) chico.stopLeading();
			StoryDirector.advance(server);
		}
	}

	// ================================================================== MEET_PIP

	private static void tickMeetPip(MinecraftServer server, ServerPlayer hero) {
		ServerLevel level = server.overworld();
		BlockPos site = StoryData.get(server).location("crash");
		if (site == null || hero.level() != level || talking) return;
		beatTicks++;
		smoke(level, hero, site, beatTicks);
		PipEntity pip = storyPip(level, site, beatTicks % 100 == 0);
		if (pip == null) return;
		double dist = hero.distanceTo(pip);
		if (!pipMoaned && dist < 10) {
			pipMoaned = true;
			pip.playSound(ModSounds.PIP_DAZED, 1.0F, 1.0F);
			StoryDirector.say(hero, "pip_moan", false,
					"pip", "Ooohh... my head... is the snow supposed to be spinning?",
					"narrator", "(Right-click the elf to help him up.)");
		}
		// Walking right up to Pip counts as helping too.
		nearPipTicks = dist < 2.5 ? nearPipTicks + 1 : 0;
		if (nearPipTicks > 50) startPipIntro(hero, pip);
	}

	/** Pip right-clicked. Returns true if the story handled it. */
	public static boolean onPipInteract(ServerPlayer player, PipEntity pip) {
		MinecraftServer server = player.level().getServer();
		if (server == null || !com.mythica.christmas.Christmas.isActive()) return false;
		StoryBeat beat = StoryDirector.beat(server);
		if (beat == StoryBeat.MEET_PIP && pip.entityTags().contains(TAG)) {
			if (!talking) startPipIntro(player, pip);
			return true;
		}
		if (beat == StoryBeat.PLACE_CALENDAR && pip.isFollowing(player)) {
			pip.talk();
			StoryDirector.say(player, "calendar_hint", false,
					"pip", "Set the Advent Calendar down at your base and its magic will wake up!");
			return true;
		}
		return false;
	}

	private static void startPipIntro(ServerPlayer player, PipEntity pip) {
		talking = true;
		pip.setDazed(false);
		pip.getNavigation().stop();
		pip.getLookControl().setLookAt(player, 30, 30);
		pip.cheer();
		StoryDirector.say(player, "pip_intro", true,
				"pip", "Whoa... a big-folk! A real one! And a... fluffy potato with legs?",
				"chico", "*snort* WOOF!",
				"pip", "I'm Pip! Junior Sleigh Mechanic at the North Pole. Well, I WAS. I think I just crashed Santa's sleigh.",
				"pip", "We were flying the Christmas Star south for the big lighting... and then HE came. Right out of the blizzard.",
				"pip", "Horns. Chains. Eyes like burning coals. Krampus!",
				"pip", "He tore the Star's crate open and smashed the Star into five glowing pieces. Then he snatched them all and laughed.",
				"pip", "The reindeer bolted, the magic sputtered out, and... well. You saw the rest. Down I went.",
				"pip", "Without the Star there's no Christmas magic. No flying sleigh, no presents, no Christmas Eve at all!",
				"pip", "It has to be whole again by Christmas Eve. Five fragments, and Krampus will have hidden every one of them.",
				"pip", "But I saved THIS! Santa's Advent Calendar!",
				"pip", "Every fragment you bring home goes in here, and its magic will sniff out where the next one is hidden.",
				"pip", "Set it up somewhere safe: your home, your base, wherever you sleep. Then the hunt begins!",
				"chico", "WOOF! WOOF!",
				"pip", "Ha! The potato agrees. Lead the way, big-folk!");
	}

	private static void finishPipIntro(MinecraftServer server, ServerPlayer player) {
		talking = false;
		giveCalendar(player);
		BlockPos site = StoryData.get(server).location("crash");
		PipEntity pip = site == null ? null : storyPip(server.overworld(), site, false);
		if (pip != null) {
			pip.setDazed(false);
			pip.cheer();
			pip.follow(player);
		}
		StoryDirector.advance(server);
	}

	// ================================================================== PLACE_CALENDAR

	/** Called whenever an Advent Calendar is placed. */
	public static void onCalendarPlaced(ServerLevel level, BlockPos pos, ServerPlayer player) {
		MinecraftServer server = level.getServer();
		StoryData.get(server).setLocation("calendar", pos);
		level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 30, 0.4, 0.5, 0.4, 0.05);
		level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1.0F, 1.0F);
		level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 0.8F);
		if (StoryDirector.beat(server) != StoryBeat.PLACE_CALENDAR || !com.mythica.christmas.Christmas.isActive()) return;
		for (PipEntity pip : level.getEntitiesOfClass(PipEntity.class, player.getBoundingBox().inflate(32), p -> p.isFollowing(player))) {
			pip.cheer();
		}
		StoryDirector.say(player, "calendar_placed", false,
				"pip", "Perfect spot! Look, it's glowing already... it can feel the fragments out there!",
				"pip", "Now the magic needs a nose to follow... and I know just the nose.");
	}

	private static void giveCalendar(ServerPlayer player) {
		if (player.getInventory().contains(stack -> stack.is(ModBlocks.ADVENT_CALENDAR.asItem()))) return;
		ItemStack calendar = new ItemStack(ModBlocks.ADVENT_CALENDAR);
		if (!player.getInventory().add(calendar)) {
			player.level().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(player.level(),
					player.getX(), player.getY() + 0.5, player.getZ(), calendar));
		}
		player.sendSystemMessage(Component.literal("✦ You received the Advent Calendar!").withStyle(ChatFormatting.GOLD));
		player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.8F, 1.2F);
	}

	/** Makes sure Pip is with the hero as a companion (after a jump past the crash scene). */
	static @Nullable PipEntity companionPip(ServerPlayer hero) {
		ServerLevel level = hero.level();
		List<PipEntity> pips = level.getEntitiesOfClass(PipEntity.class, hero.getBoundingBox().inflate(48),
				p -> p.entityTags().contains(TAG));
		PipEntity pip = pips.isEmpty() ? PipEntity.spawnNear(hero) : pips.getFirst();
		if (pip == null) return null;
		pip.addTag(TAG);
		pip.setDazed(false);
		pip.follow(hero);
		return pip;
	}

	// ================================================================== the crash site

	/** Picks a spot about 170 blocks ahead of the player: dry, not too steep. Loads (generates) chunks. */
	static BlockPos chooseSite(ServerLevel level, ServerPlayer hero) {
		return chooseSite(level, hero, CRASH_DISTANCE);
	}

	/** Picks a dry, fairly flat spot about {@code distance} blocks ahead of the player. */
	static BlockPos chooseSite(ServerLevel level, ServerPlayer hero, int distance) {
		Vec3 look = hero.getLookAngle().multiply(1, 0, 1);
		if (look.lengthSqr() < 1.0E-4) look = new Vec3(0, 0, 1);
		look = look.normalize();
		BlockPos fallback = null;
		for (int turn : new int[] {0, 25, -25, 50, -50, 80, -80, 120, -120, 180}) {
			Vec3 d = look.yRot(turn * Mth.DEG_TO_RAD);
			int x = Mth.floor(hero.getX() + d.x * distance);
			int z = Mth.floor(hero.getZ() + d.z * distance);
			BlockPos pos = surface(level, x, z);
			if (fallback == null) fallback = pos;
			if (goodSite(level, pos)) return pos;
		}
		return fallback;
	}

	private static boolean goodSite(ServerLevel level, BlockPos pos) {
		BlockState ground = level.getBlockState(pos.below());
		if (!ground.getFluidState().isEmpty() || ground.is(BlockTags.ICE) || ground.is(BlockTags.LEAVES)) return false;
		int min = pos.getY(), max = pos.getY();
		for (int[] o : new int[][] {{6, 0}, {-6, 0}, {0, 6}, {0, -6}, {4, 4}, {-4, -4}}) {
			BlockPos p = surface(level, pos.getX() + o[0], pos.getZ() + o[1]);
			if (!level.getBlockState(p.below()).getFluidState().isEmpty()) return false;
			min = Math.min(min, p.getY());
			max = Math.max(max, p.getY());
		}
		return max - min <= 4;
	}

	/** The first open block above the ground (ignoring leaves), generating the chunk if needed. */
	static BlockPos surface(ServerLevel level, int x, int z) {
		level.getChunk(x >> 4, z >> 4);
		return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
	}

	/** Makes sure the crash site exists (story jumps skip the flyover). Returns its position. */
	static BlockPos ensureSite(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		ServerLevel level = server.overworld();
		StoryData data = StoryData.get(server);
		BlockPos site = data.location("crash");
		boolean fresh = site == null;
		if (fresh) {
			site = chooseSite(level, hero);
			data.setLocation("crash", site);
		}
		Vec3 dir = new Vec3(data.flag("crash_dx") / 1000.0, 0, data.flag("crash_dz") / 1000.0);
		if (dir.lengthSqr() < 0.1) {
			dir = new Vec3(site.getX() - hero.getX(), 0, site.getZ() - hero.getZ()).normalize();
			data.setFlag("crash_dx", Math.round((float) dir.x * 1000));
			data.setFlag("crash_dz", Math.round((float) dir.z * 1000));
		}
		level.getChunk(site.getX() >> 4, site.getZ() >> 4);
		boolean wreckThere = !level.getEntitiesOfClass(SleighEntity.class, new net.minecraft.world.phys.AABB(site).inflate(16),
				s -> s.entityTags().contains(TAG)).isEmpty();
		if (fresh || (jumped && !wreckThere)) buildSite(level, site, dir);
		return site;
	}

	/**
	 * The wreck: trees and plants cleared, a trench gouged along the way it came in, the sleigh
	 * half-buried at the end of it, presents flung about, a fallen lantern, the smashed Star
	 * crate with glowing splinters, a smouldering fire, and Pip lying dazed in the snow.
	 */
	static void buildSite(ServerLevel level, BlockPos site, Vec3 dir) {
		RandomSource r = level.getRandom();
		dir = dir.normalize();
		Vec3 side = new Vec3(-dir.z, 0, dir.x);
		for (int cx = -2; cx <= 2; cx++) {
			for (int cz = -2; cz <= 2; cz++) level.getChunk((site.getX() >> 4) + cx, (site.getZ() >> 4) + cz);
		}

		// Clear trees, plants and snow layers around the wreck.
		for (int dx = -7; dx <= 7; dx++) {
			for (int dz = -7; dz <= 7; dz++) {
				if (dx * dx + dz * dz > 49) continue;
				for (int dy = -1; dy <= 12; dy++) {
					BlockPos p = site.offset(dx, dy, dz);
					BlockState s = level.getBlockState(p);
					if (s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || (s.canBeReplaced() && s.getFluidState().isEmpty() && !s.isAir())) {
						level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
					}
				}
			}
		}

		// The trench: deepest at the wreck, fading out 15 blocks back.
		for (int i = 0; i <= 15; i++) {
			int depth = i < 3 ? 2 : i < 11 ? 1 : 0;
			int width = i < 5 ? 2 : 1;
			for (int j = -width - 1; j <= width + 1; j++) {
				Vec3 c = Vec3.atBottomCenterOf(site).subtract(dir.scale(i)).add(side.scale(j));
				BlockPos top = surface(level, Mth.floor(c.x), Mth.floor(c.z));
				BlockPos ground = top.below();
				if (!natural(level.getBlockState(ground))) continue;
				if (Math.abs(j) == width + 1) {
					// Snow and dirt shoved up along the edges.
					if (r.nextInt(3) > 0) level.setBlock(top, (r.nextBoolean() ? Blocks.SNOW_BLOCK : Blocks.COARSE_DIRT).defaultBlockState(), Block.UPDATE_ALL);
					continue;
				}
				for (int k = 0; k < depth; k++) {
					if (natural(level.getBlockState(ground.below(k)))) level.setBlock(ground.below(k), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				}
				BlockPos floor = ground.below(depth);
				if (natural(level.getBlockState(floor))) {
					BlockState f = switch (r.nextInt(6)) {
						case 0 -> Blocks.PACKED_ICE.defaultBlockState();
						case 1 -> Blocks.ROOTED_DIRT.defaultBlockState();
						case 2 -> Blocks.GRAVEL.defaultBlockState();
						default -> Blocks.COARSE_DIRT.defaultBlockState();
					};
					level.setBlock(floor, f, Block.UPDATE_ALL);
				}
			}
		}

		// The sleigh, half buried nose-first at the end of the trench.
		BlockPos wreckPos = surface(level, site.getX(), site.getZ());
		removeTagged(level, wreckPos, SleighEntity.class);
		SleighEntity wreck = ModEntities.SLEIGH.create(level, EntitySpawnReason.EVENT);
		if (wreck != null) {
			wreck.setMode(SleighEntity.MODE_CRASHED);
			float yaw = (float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG);
			wreck.snapTo(wreckPos.getX() + 0.5, wreckPos.getY(), wreckPos.getZ() + 0.5, yaw, 0f);
			wreck.addTag(TAG);
			level.addFreshEntity(wreck);
		}

		// Presents flung all around.
		for (int n = 0; n < 7; n++) {
			double a = r.nextDouble() * Math.PI * 2;
			double dist = 3.5 + r.nextDouble() * 4.5;
			BlockPos p = surface(level, Mth.floor(site.getX() + 0.5 + Math.cos(a) * dist), Mth.floor(site.getZ() + 0.5 + Math.sin(a) * dist));
			if (level.getBlockState(p).canBeReplaced() && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) {
				level.setBlock(p, ModBlocks.PRESENT.defaultBlockState().setValue(PresentBlock.COLOR, r.nextInt(4)), Block.UPDATE_ALL);
			}
		}

		// The lantern, fallen off its post but still lit, and a smouldering fire.
		placeOnGround(level, site, dir.scale(3).add(side.scale(2.5)), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
		placeOnGround(level, site, dir.scale(-4).add(side.scale(-2.5)), Blocks.CAMPFIRE.defaultBlockState()
				.setValue(CampfireBlock.LIT, true).setValue(CampfireBlock.SIGNAL_FIRE, true));

		// The Star's crate: smashed planks and glowing splinters where the Star was.
		Vec3 crate = dir.scale(-1.5).add(side.scale(-3.5));
		placeOnGround(level, site, crate, Blocks.SPRUCE_SLAB.defaultBlockState());
		placeOnGround(level, site, crate.add(side.scale(-1)), Blocks.SPRUCE_TRAPDOOR.defaultBlockState());
		placeOnGround(level, site, crate.add(dir), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState()
				.setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Math.abs(dir.x) > Math.abs(dir.z) ? Direction.Axis.Z : Direction.Axis.X));
		for (Vec3 o : new Vec3[] {crate.add(side.scale(1)), crate.add(dir.scale(-1)), crate.add(side.scale(-1)).add(dir.scale(-1))}) {
			placeOnGround(level, site, o, Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING,
					Direction.Plane.HORIZONTAL.getRandomDirection(r)));
		}

		// Pip, dazed in the snow beside the wreck.
		storyPip(level, site, true);
	}

	private static void placeOnGround(ServerLevel level, BlockPos site, Vec3 offset, BlockState state) {
		BlockPos p = surface(level, Mth.floor(site.getX() + 0.5 + offset.x), Mth.floor(site.getZ() + 0.5 + offset.z));
		if (level.getBlockState(p).canBeReplaced() && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) {
			level.setBlock(p, state, Block.UPDATE_ALL);
		}
	}

	/** Ground we're happy to dig up (never anything the player built). */
	private static boolean natural(BlockState s) {
		return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Blocks.SNOW_BLOCK)
				|| s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY) || s.is(Blocks.POWDER_SNOW) || s.is(Blocks.COARSE_DIRT)
				|| s.is(BlockTags.ICE) || s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.PODZOL) || s.is(Blocks.MYCELIUM);
	}

	/** Smoke pouring up from the wreck, sent to the hero from any distance so it can be followed. */
	private static void smoke(ServerLevel level, ServerPlayer hero, BlockPos site, int tick) {
		if (tick % 3 != 0) return;
		double x = site.getX() + 0.5, y = site.getY() + 1.0, z = site.getZ() + 0.5;
		level.sendParticles(hero, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, true, x, y + 1, z, 2, 0.7, 0.4, 0.7, 0.01);
		if (tick % 6 == 0) {
			level.sendParticles(hero, ParticleTypes.FLAME, true, true, x, y, z, 3, 0.8, 0.3, 0.8, 0.01);
			level.sendParticles(hero, ParticleTypes.END_ROD, true, true, x, y + 2, z, 1, 1.0, 2.0, 1.0, 0.02);
		}
	}

	// ================================================================== characters

	/** The story's Pip at the crash site; spawns one (dazed) if {@code spawn} and there's none. */
	static @Nullable PipEntity storyPip(ServerLevel level, BlockPos site, boolean spawn) {
		List<? extends PipEntity> pips = level.getEntities(EntityTypeTest.forClass(PipEntity.class),
				p -> p.isAlive() && p.entityTags().contains(TAG));
		if (!pips.isEmpty()) return pips.getFirst();
		if (!spawn) return null;
		Vec3 dir = new Vec3(StoryData.get(level.getServer()).flag("crash_dx") / 1000.0, 0,
				StoryData.get(level.getServer()).flag("crash_dz") / 1000.0);
		if (dir.lengthSqr() < 0.1) dir = new Vec3(0, 0, 1);
		Vec3 side = new Vec3(-dir.z, 0, dir.x);
		Vec3 at = Vec3.atBottomCenterOf(site).add(side.scale(2.5)).subtract(dir.scale(1.5));
		BlockPos p = surface(level, Mth.floor(at.x), Mth.floor(at.z));
		PipEntity pip = ModEntities.PIP.create(level, EntitySpawnReason.EVENT);
		if (pip == null) return null;
		float yaw = (float) (Mth.atan2(dir.x, -dir.z) * Mth.RAD_TO_DEG);   // facing back down the trench
		pip.snapTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, 0f);
		pip.addTag(TAG);
		pip.setDazed(true);
		level.addFreshEntity(pip);
		return pip;
	}

	/**
	 * The hero's pug (Chico). If he's far away or told to stay, he comes running; if the hero
	 * has no pug at all and {@code summon}, a new Chico bounds in.
	 */
	static @Nullable PugEntity chico(ServerPlayer hero, boolean summon) {
		ServerLevel level = hero.level();
		PugEntity best = null;
		double bestScore = Double.MAX_VALUE;
		for (PugEntity pug : level.getEntities(EntityTypeTest.forClass(PugEntity.class), p -> p.isAlive() && p.isTame()
				&& p.getOwnerReference() != null && p.getOwnerReference().getUUID().equals(hero.getUUID()))) {
			double score = pug.distanceToSqr(hero) - (PugEntity.NAME.equals(pug.getName().getString()) ? 1.0E7 : 0);
			if (score < bestScore) {
				bestScore = score;
				best = pug;
			}
		}
		if (best != null) {
			if (best.distanceToSqr(hero) > 30 * 30 || best.isOrderedToSit()) {
				if (best.isPassenger()) best.stopRiding();
				best.setOrderedToSit(false);
				best.snapTo(hero.getX(), hero.getY(), hero.getZ(), hero.getYRot(), 0f);
				best.getNavigation().stop();
				level.sendParticles(ParticleTypes.HEART, best.getX(), best.getY() + 0.8, best.getZ(), 3, 0.3, 0.2, 0.3, 0.0);
			}
			return best;
		}
		if (!summon) return null;
		PugEntity pug = PugEntity.spawnCompanion(hero);
		if (pug != null) {
			hero.sendSystemMessage(Component.literal("🐾 Chico comes bounding through the snow!").withStyle(ChatFormatting.GOLD));
		}
		return pug;
	}

	// ================================================================== cleanup

	private static void removeTagged(ServerLevel level, BlockPos near, Class<? extends Entity> type) {
		for (Entity e : level.getEntitiesOfClass(type, new net.minecraft.world.phys.AABB(near).inflate(24), e -> e.entityTags().contains(TAG))) {
			e.discard();
		}
	}

	/** Removes the story's wreck, flying sleigh and Pip everywhere they're loaded. */
	private static void removeStoryEntities(MinecraftServer server) {
		for (ServerLevel level : server.getAllLevels()) {
			for (Entity e : level.getEntities(EntityTypeTest.forClass(SleighEntity.class), Entity::isAlive)) e.discard();
			for (Entity e : level.getEntities(EntityTypeTest.forClass(PipEntity.class), p -> p.entityTags().contains(TAG))) e.discard();
		}
	}

	private static void reset(MinecraftServer server) {
		if (flyingSleigh != null) flyingSleigh.discard();
		flyingSleigh = null;
		crashedAt = -1;
		talking = false;
		removeStoryEntities(server);
		for (ServerLevel level : server.getAllLevels()) {
			for (PugEntity pug : level.getEntities(EntityTypeTest.forClass(PugEntity.class), PugEntity::isLeading)) pug.stopLeading();
		}
	}

	static double horizontalDistance(Vec3 a, BlockPos b) {
		double dx = a.x - (b.getX() + 0.5), dz = a.z - (b.getZ() + 0.5);
		return Math.sqrt(dx * dx + dz * dz);
	}
}
