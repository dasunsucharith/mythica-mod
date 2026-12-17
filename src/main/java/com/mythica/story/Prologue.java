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

	// Chico's present, dropped off the sleigh as it passes over
	private static net.minecraft.world.entity.item.@Nullable FallingBlockEntity fallingPresent;
	private static @Nullable BlockPos presentPos;
	private static boolean presentOpened;
	private static int presentHintAt;
	private static int chicoFrom = -1;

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
				PipEntity pip = storyPip(StoryDirector.world(server), site, true);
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
					giveGear(hero);
					companionPip(hero);
				}
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				if (++beatTicks % 1200 == 0) {
					StoryDirector.say(hero, "calendar_hint", false, "pip", beatTicks % 2400 == 0
							? "Anywhere here at the North Pole will do! Just set the calendar down."
							: "Pick a cosy spot for our camp... somewhere safe for the calendar!");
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
											ServerLevel level = StoryDirector.world(ctx.getSource().getServer());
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
		if (fallingPresent != null) fallingPresent.discard();
		fallingPresent = null;
		if (presentPos != null && StoryDirector.world(server).getBlockState(presentPos).is(ModBlocks.PUP_PRESENT)) {
			StoryDirector.world(server).removeBlock(presentPos, false);
		}
		presentPos = null;
		presentOpened = false;
		presentHintAt = 0;
		chicoFrom = -1;
		if (flyingSleigh != null) flyingSleigh.discard();
		flyingSleigh = null;
		removeStoryEntities(server);
		ServerLevel level = StoryDirector.world(server);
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
		ServerLevel level = StoryDirector.world(server);
		if (hero.level() != level) return;   // the sky show needs the hero in the Overworld
		BlockPos site = StoryData.get(server).location("crash");
		if (site == null) return;
		crashTick++;

		if (crashTick == 30) {
			// Chico (if he's already here) hears it first.
			PugEntity chico = chico(hero, false);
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
					"pip", "Somebody catch meeeee!",
					"pip", "...NOOO, not the special delivery!");
		}
		tickPresent(level, hero);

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
		PugEntity chico = chico(hero, false);
		if (chico == null) {
			// No Chico yet: he's in the present that fell off the sleigh.
			if (since >= 60 && since >= presentHintAt) {
				presentHintAt = since + 400;
				StoryDirector.say(hero, "present_hint", false, "narrator",
						"Something fell off the sleigh right next to you... a present with air holes. It's wriggling! (Right-click it.)");
			}
			if (since == 300 && presentPos == null && fallingPresent == null) placePresentNear(level, hero);
			return;
		}
		// He barks at the smoke 2.5 s after the crash, or a few seconds after he's out of his box.
		if (chicoFrom < 0) chicoFrom = crashTick + (presentOpened ? 120 : 0);
		int barkAt = Math.max(crashedAt + 50, chicoFrom);
		if (crashTick == barkAt) {
			chico.bark();
			StoryDirector.say(hero, "crashed", false,
					"chico", "WOOF! WOOF WOOF!",
					"narrator", "Something just crashed out there... and Chico wants to go and look!");
		}
		if (crashTick == barkAt + 80) StoryDirector.advance(server);
	}

	/** The sleigh drops a present as it passes overhead; it lands a few blocks from the hero. */
	private static void tickPresent(ServerLevel level, ServerPlayer hero) {
		if (crashTick == 92 && presentPos == null && fallingPresent == null && !presentOpened) {
			Vec3 side = travel.yRot(Mth.HALF_PI);
			Vec3 at = hero.position().add(side.scale(4)).add(travel.scale(3));
			BlockPos ground = surface(level, Mth.floor(at.x), Mth.floor(at.z));
			BlockPos drop = new BlockPos(ground.getX(), Math.min(ground.getY() + 26, level.getMaxY() - 2), ground.getZ());
			if (level.getBlockState(drop).isAir()) {
				fallingPresent = net.minecraft.world.entity.item.FallingBlockEntity.fall(level, drop, ModBlocks.PUP_PRESENT.defaultBlockState());
				level.playSound(null, drop, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.AMBIENT, 2.0F, 0.6F);
			} else {
				placePresentNear(level, hero);
			}
		}
		var falling = fallingPresent;
		if (falling == null) return;
		if (falling.isAlive()) {
			if (crashTick % 2 == 0) {
				level.sendParticles(hero, ParticleTypes.END_ROD, true, true, falling.getX(), falling.getY() + 0.5, falling.getZ(), 2, 0.2, 0.2, 0.2, 0.01);
				level.sendParticles(hero, ParticleTypes.FIREWORK, true, true, falling.getX(), falling.getY() + 0.8, falling.getZ(), 1, 0.1, 0.1, 0.1, 0.02);
			}
			return;
		}
		// Landed: find where it ended up (or put it down by the hero if it broke).
		fallingPresent = null;
		BlockPos found = null;
		for (BlockPos p : BlockPos.betweenClosed(falling.blockPosition().offset(-2, -3, -2), falling.blockPosition().offset(2, 2, 2))) {
			if (level.getBlockState(p).is(ModBlocks.PUP_PRESENT)) {
				found = p.immutable();
				break;
			}
		}
		for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, falling.getBoundingBox().inflate(4),
				e -> e.getItem().is(ModBlocks.PUP_PRESENT.asItem()))) {
			item.discard();
		}
		if (found == null) {
			placePresentNear(level, hero);
		} else {
			presentPos = found;
			landedPuff(level, found);
		}
	}

	private static void placePresentNear(ServerLevel level, ServerPlayer hero) {
		for (int r = 2; r <= 5; r++) {
			for (Direction d : Direction.Plane.HORIZONTAL) {
				BlockPos p = surface(level, hero.getBlockX() + d.getStepX() * r, hero.getBlockZ() + d.getStepZ() * r);
				if (level.getBlockState(p).canBeReplaced() && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) {
					StoryWorld.remember(level, p);
					level.setBlock(p, ModBlocks.PUP_PRESENT.defaultBlockState(), Block.UPDATE_ALL);
					presentPos = p;
					landedPuff(level, p);
					return;
				}
			}
		}
	}

	private static void landedPuff(ServerLevel level, BlockPos p) {
		level.sendParticles(ParticleTypes.SNOWFLAKE, p.getX() + 0.5, p.getY() + 0.3, p.getZ() + 0.5, 30, 0.5, 0.2, 0.5, 0.08);
		level.sendParticles(ParticleTypes.FIREWORK, p.getX() + 0.5, p.getY() + 0.6, p.getZ() + 0.5, 12, 0.2, 0.2, 0.2, 0.05);
		level.playSound(null, p, SoundEvents.SNOW_FALL, SoundSource.BLOCKS, 1.5F, 0.7F);
		level.playSound(null, p, ModSounds.PUG_WHINE, SoundSource.BLOCKS, 0.8F, 1.3F);
	}

	/** The present with air holes was opened: Chico! (Or, if the player already has him, a treat for him.) */
	public static void onPupPresentOpened(ServerLevel level, BlockPos pos, ServerPlayer player) {
		presentOpened = true;
		double x = pos.getX() + 0.5, y = pos.getY() + 0.4, z = pos.getZ() + 0.5;
		level.sendParticles(ParticleTypes.FIREWORK, x, y + 0.4, z, 30, 0.3, 0.3, 0.3, 0.1);
		level.sendParticles(ParticleTypes.HEART, x, y + 0.8, z, 5, 0.4, 0.3, 0.4, 0.0);
		level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.8F, 1.6F);
		level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.8F, 0.6F);
		boolean hasChico = chico(player, false) != null;
		if (!hasChico) {
			PugEntity pug = PugEntity.spawnCompanion(player);
			if (pug != null) {
				pug.snapTo(x, pos.getY(), z, player.getYRot() + 180f, 0f);
				pug.setCollarColor(net.minecraft.world.item.DyeColor.RED);
				pug.addTag(StoryWorld.CHICO_TAG);
			}
			StoryDirector.say(player, "chico_found", false,
					"chico", "Yip! YIP YIP!",
					"narrator", "A pug puppy! The tag on his red collar says: 'CHICO. Santa's tracker pup. Best nose at the North Pole.'",
					"narrator", "He looks at you... and decides you're his human now.");
			return;
		}
		// Already has Chico: a care package for him instead.
		for (ItemStack stack : new ItemStack[] {new ItemStack(net.minecraft.world.item.Items.COOKIE, 12),
				new ItemStack(net.minecraft.world.item.Items.BONE, 4), new ItemStack(net.minecraft.world.item.Items.NAME_TAG)}) {
			var item = new net.minecraft.world.entity.item.ItemEntity(level, x, y, z, stack);
			item.setDeltaMovement(level.getRandom().nextGaussian() * 0.05, 0.25, level.getRandom().nextGaussian() * 0.05);
			level.addFreshEntity(item);
		}
		StoryDirector.say(player, "chico_parcel", false,
				"narrator", "Inside: treats, bones and a little note. 'For Chico, Santa's best tracker. Keep that nose sharp! - S.'",
				"chico", "*happy snort*");
	}

	// ================================================================== FOLLOW_CHICO

	private static void tickFollow(MinecraftServer server, ServerPlayer hero) {
		ServerLevel level = StoryDirector.world(server);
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
		ServerLevel level = StoryDirector.world(server);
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
		if (server == null) return false;
		StoryBeat beat = StoryDirector.beat(server);
		if (beat == StoryBeat.MEET_PIP && pip.entityTags().contains(TAG)) {
			if (!talking) startPipIntro(player, pip);
			return true;
		}
		if (beat == StoryBeat.PLACE_CALENDAR && pip.isFollowing(player)) {
			pip.talk();
			StoryDirector.say(player, "calendar_hint", false,
					"pip", "Set the Advent Calendar down somewhere here at the North Pole and its magic will wake up!");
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
				"pip", "Set it up somewhere safe here at the North Pole: that'll be our camp. Then the hunt begins!",
				"pip", "Oh! And you can't go goblin-hunting in your pyjamas. Here: elf-forged armor and my Candy Cane Sword, fresh from the workshop forge!",
				"pip", "Goblins and imps HATE peppermint. Bonk them good!",
				"chico", "WOOF! WOOF!",
				"pip", "Ha! The potato agrees. Lead the way, big-folk!");
	}

	private static void finishPipIntro(MinecraftServer server, ServerPlayer player) {
		talking = false;
		giveCalendar(player);
		giveGear(player);
		BlockPos site = StoryData.get(server).location("crash");
		PipEntity pip = site == null ? null : storyPip(StoryDirector.world(server), site, false);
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
		if (!com.mythica.northpole.NorthPole.is(level)) {
			// The calendar's magic only works where the Star fell.
			if (StoryDirector.beat(server) != StoryBeat.NOT_STARTED) {
				player.sendOverlayMessage(Component.literal("✦ The Advent Calendar only wakes up at the North Pole.")
						.withStyle(ChatFormatting.GOLD));
			}
			return;
		}
		StoryData.get(server).setLocation("calendar", pos);
		level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 30, 0.4, 0.5, 0.4, 0.05);
		level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1.0F, 1.0F);
		level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 0.8F);
		if (StoryDirector.beat(server) != StoryBeat.PLACE_CALENDAR) return;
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

	/**
	 * Pip's gift: the Elf-Forged armor (put straight on where the slot is free) and the Candy
	 * Cane Sword. Once per story (a full reset gives it again).
	 */
	static void giveGear(ServerPlayer player) {
		StoryData data = StoryData.get(player.level().getServer());
		if (data.flag("gear_given") != 0) return;
		data.setFlag("gear_given", 1);
		var slots = new net.minecraft.world.entity.EquipmentSlot[] {net.minecraft.world.entity.EquipmentSlot.HEAD,
				net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};
		var items = new net.minecraft.world.item.Item[] {com.mythica.ModItems.ELF_HAT, com.mythica.ModItems.ELF_TUNIC,
				com.mythica.ModItems.ELF_LEGGINGS, com.mythica.ModItems.ELF_BOOTS};
		for (int i = 0; i < 4; i++) {
			ItemStack stack = com.mythica.item.ForgedGear.forge(new ItemStack(items[i]), player.registryAccess());
			if (player.getItemBySlot(slots[i]).isEmpty()) {
				player.setItemSlot(slots[i], stack);
			} else if (!player.getInventory().add(stack)) {
				player.level().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(player.level(), player.getX(), player.getY() + 0.5, player.getZ(), stack));
			}
		}
		ItemStack sword = com.mythica.item.ForgedGear.forge(new ItemStack(com.mythica.ModItems.CANDY_CANE_SWORD), player.registryAccess());
		if (!player.getInventory().add(sword)) {
			player.level().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(player.level(), player.getX(), player.getY() + 0.5, player.getZ(), sword));
		}
		player.level().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
		player.sendSystemMessage(Component.literal("✦ Pip gives you the Elf-Forged armor and the Candy Cane Sword!").withStyle(ChatFormatting.GOLD));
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

	/**
	 * A site for a big story place: about {@code distance} blocks from {@code from}, at least
	 * {@code minApart} from every place in {@code avoid} (and leaning away from them), in one of
	 * the {@code liked} biomes if possible, and flat across {@code radius} blocks.
	 */
	static BlockPos chooseSiteAway(ServerLevel level, Vec3 from, int distance, List<BlockPos> avoid, int minApart,
			java.util.Set<String> liked, int radius) {
		record Candidate(int x, int z, double score) {
		}
		List<Candidate> list = new java.util.ArrayList<>();
		Vec3 away = Vec3.ZERO;
		for (BlockPos a : avoid) away = away.add(new Vec3(from.x - a.getX(), 0, from.z - a.getZ()).normalize());
		for (int ring = 0; ring < 3; ring++) {
			int dist = distance + ring * 90;
			for (int k = 0; k < 24; k++) {
				double ang = k * Math.PI * 2 / 24 + ring * 0.13;
				int x = Mth.floor(from.x + Math.cos(ang) * dist), z = Mth.floor(from.z + Math.sin(ang) * dist);
				boolean tooClose = false;
				for (BlockPos a : avoid) {
					if (Math.hypot(a.getX() - x, a.getZ() - z) < minApart) tooClose = true;
				}
				if (tooClose) continue;
				// biomes are cheap to look up without generating anything
				String biome = level.getBiome(new BlockPos(x, 64, z)).unwrapKey().map(b -> b.identifier().getPath()).orElse("");
				if (biome.contains("sea") || biome.contains("ocean") || biome.contains("river")) continue;
				double score = liked.contains(biome) ? 0 : biome.contains("peak") ? 40 : 15;
				score += ring * 4;
				if (away.lengthSqr() > 1.0E-4) {
					Vec3 dir = new Vec3(Math.cos(ang), 0, Math.sin(ang));
					score -= dir.dot(away.normalize()) * 12;
				}
				list.add(new Candidate(x, z, score));
			}
		}
		list.sort(java.util.Comparator.comparingDouble(Candidate::score));
		BlockPos best = null;
		double bestScore = Double.MAX_VALUE;
		int tried = 0;
		for (Candidate c : list) {
			if (tried++ >= 8) break;
			BlockPos pos = surface(level, c.x, c.z);
			BlockState ground = level.getBlockState(pos.below());
			if (!ground.getFluidState().isEmpty() || ground.is(BlockTags.ICE)) continue;
			int min = pos.getY(), max = pos.getY();
			boolean wet = false;
			for (int k = 0; k < 12; k++) {
				double a = k * Math.PI / 6;
				for (int r : new int[] {radius / 2, radius}) {
					BlockPos p = surface(level, c.x + (int) (Math.cos(a) * r), c.z + (int) (Math.sin(a) * r));
					if (!level.getBlockState(p.below()).getFluidState().isEmpty()) wet = true;
					min = Math.min(min, p.getY());
					max = Math.max(max, p.getY());
				}
			}
			double score = c.score + (max - min) * 3 + (wet ? 30 : 0);
			if (score < bestScore) {
				bestScore = score;
				best = pos;
			}
			if (max - min <= 5 && !wet && c.score <= 0) break;   // flat, dry and lovely: done
		}
		return best != null ? best : surface(level, Mth.floor(from.x + distance), Mth.floor(from.z));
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
		ServerLevel level = StoryDirector.world(server);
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
		StoryWorld.remember(level, "crash_site", site.offset(-20, -6, -20), site.offset(20, 14, 20));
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
			pug.addTag(StoryWorld.CHICO_TAG);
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
		if (presentPos != null && StoryDirector.world(server).getBlockState(presentPos).is(ModBlocks.PUP_PRESENT)) {
			StoryDirector.world(server).removeBlock(presentPos, false);
		}
		presentPos = null;
		if (fallingPresent != null) fallingPresent.discard();
		fallingPresent = null;
		presentOpened = false;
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
