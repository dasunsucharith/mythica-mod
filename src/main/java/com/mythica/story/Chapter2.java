package com.mythica.story;

import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.mythica.ModItems;
import com.mythica.block.ModBlocks;
import com.mythica.entity.ElfEntity;
import com.mythica.entity.FrostGoblinEntity;
import com.mythica.entity.ModEntities;
import com.mythica.entity.PipEntity;
import com.mythica.entity.PugEntity;
import com.mythica.entity.YetiEntity;
import com.mythica.sound.ModSounds;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

/**
 * Chapter 2, "The Yeti's Peak":
 *
 * <ol>
 * <li>PEAK_SCENT: tapping the Advent Calendar after Chapter 1 starts it. The calendar glows
 * toward the mountains; Chico picks up goblin boot-scent and leads the way (~300 blocks) to a
 * great snowy peak the story raises.</li>
 * <li>PEAK_CLIMB: up the ledge path that spirals round it. Blizzard gusts shove you toward the
 * edge unless you crouch; goblins wait at three lookouts.</li>
 * <li>PEAK_YETI: at the summit a huge Yeti bursts from her den, raging under Krampus's Frost
 * Collar. She can't be hurt: hit the collar's crystals while her fists are stuck in the ice
 * after a slam. Three crystals, and she's free. The collar drops the Star Fragment.</li>
 * <li>PEAK_CUB: she's not angry, she's heartbroken: the goblins have her cub caged in the den.
 * Beat the guards, the cage opens, mother and cub are reunited (and wave you goodbye).</li>
 * <li>PEAK_RETURN: home to the calendar with fragment two.</li>
 * <li>CHAPTER_2_DONE: an elf runner brings terrible news from Tinsel Hollow (Chapter 3's hook).</li>
 * </ol>
 */
public final class Chapter2 {
	static final String PEAK_TAG = "mythica_peak";
	static final String YETI_TAG = "mythica_story_yeti";
	private static final int PEAK_DISTANCE = 300;

	private static int beatTicks;
	private static @Nullable YetiPeak peak;
	private static boolean cured;
	private static int curedAt = -1;
	private static int gust;
	private static boolean gustExplained;
	private static boolean[] lookoutAwake = new boolean[3];
	private static boolean halfwaySaid, nearTopSaid;
	private static int cageOpenedAt = -1;
	private static boolean reunited;
	private static int reunitedAt = -1;

	private Chapter2() {
	}

	public static void register() {
		StoryDirector.handle(StoryBeat.PEAK_SCENT, new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterScent(server, hero);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickScent(server, hero);
			}
		});
		StoryDirector.handle(StoryBeat.PEAK_CLIMB, new StoryDirector.BeatHandler() {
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
				checkpoint(server, hero, false);
			}
		});
		StoryDirector.handle(StoryBeat.PEAK_YETI, new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterYeti(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickYeti(server, hero);
			}

			@Override
			public void died(MinecraftServer server, ServerPlayer hero) {
				YetiEntity y = storyYeti(server);
				if (y != null) y.setTarget(null);
			}

			@Override
			public void respawned(MinecraftServer server, ServerPlayer hero) {
				checkpoint(server, hero, true);
			}
		});
		StoryDirector.handle(StoryBeat.PEAK_CUB, new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterCub(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickCub(server, hero);
			}

			@Override
			public void respawned(MinecraftServer server, ServerPlayer hero) {
				checkpoint(server, hero, true);
			}
		});
		StoryDirector.handle(StoryBeat.PEAK_RETURN, new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				beatTicks = 0;
				if (jumped && !Chapter1.hasFragment(hero)) giveFragment(hero);
				Chapter1.ensureCalendar(server, hero);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				beatTicks++;
				Chapter1.tickBringHome(server, hero, beatTicks);
			}
		});
		StoryDirector.handle(StoryBeat.CHAPTER_2_DONE, new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				beatTicks = 0;
				PugEntity chico = Prologue.chico(hero, false);
				if (chico != null) chico.stopLeading();
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickOutro(server, hero);
			}
		});
		StoryDirector.onReset(Chapter2::reset);
		YetiEntity.ON_CURED = yeti -> {
			if (yeti.entityTags().contains(YETI_TAG)) cured = true;
		};
	}

	// ================================================================== starting

	/** Tapping the calendar with an empty hand once Chapter 1 is done starts Chapter 2. */
	public static boolean onCalendarTapped(ServerLevel level, ServerPlayer player) {
		MinecraftServer server = level.getServer();
		if (StoryDirector.beat(server) != StoryBeat.CHAPTER_1_DONE || StoryData.get(server).flag("ch1_outro") == 0) return false;
		StoryDirector.setBeat(server, StoryBeat.PEAK_SCENT, false);
		return true;
	}

	// ================================================================== the peak


	private static @Nullable YetiPeak peak(MinecraftServer server) {
		StoryData data = StoryData.get(server);
		BlockPos base = data.location("peak");
		if (base == null) return null;
		double angle = data.flag("peak_angle") / 1000.0;
		YetiPeak p = peak;
		if (p == null || !p.base.equals(base) || p.startAngle != angle) {
			p = new YetiPeak(base, angle);
			peak = p;
		}
		return p;
	}

	/** The peak, built: a new one ~300 blocks ahead if there's none (or it's far away). */
	private static YetiPeak ensurePeak(MinecraftServer server, ServerPlayer hero, boolean rebuild) {
		ServerLevel level = StoryDirector.world(server);
		StoryData data = StoryData.get(server);
		YetiPeak p = peak(server);
		boolean far = p != null && hero.level() == level && Prologue.horizontalDistance(hero.position(), p.base) > 800;
		if (p == null || far) {
			BlockPos site = Prologue.chooseSite(level, hero, PEAK_DISTANCE);
			// the path starts on the side facing the hero
			double angle = Math.atan2(hero.getZ() - site.getZ(), hero.getX() - site.getX());
			data.setLocation("peak", site);
			data.setFlag("peak_angle", (int) Math.round(angle * 1000));
			p = peak(server);
			rebuild = true;
		}
		if (rebuild && p != null) p.build(level);
		return p;
	}

	private static void place(ServerPlayer hero, Vec3 at, float yaw) {
		ServerLevel level = StoryDirector.world(hero.level().getServer());
		hero.teleportTo(level, at.x, at.y, at.z, Set.of(), yaw, 10f, true);
		Companions.gather(hero, at, yaw);
	}

	private static float yawTo(Vec3 from, Vec3 to) {
		return (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90f;
	}

	// ================================================================== PEAK_SCENT

	private static void enterScent(MinecraftServer server, ServerPlayer hero) {
		beatTicks = 0;
		StoryData.get(server).setFlag("ch2_outro", 0);
		StoryData.get(server).setFlag("door_2", 0);
		removeStoryMobs(server, hero);
		Chapter1.setCalendarFragments(server, 1);
		takeFragments(hero);
		ensurePeak(server, hero, true);
		Prologue.companionPip(hero);
		Prologue.giveGear(hero);
		PugEntity chico = Prologue.chico(hero, true);
		if (chico != null) chico.sniff();
		BlockPos cal = StoryData.get(server).location("calendar");
		if (cal != null) {
			ServerLevel level = StoryDirector.world(server);
			level.sendParticles(ParticleTypes.END_ROD, cal.getX() + 0.5, cal.getY() + 1.2, cal.getZ() + 0.5, 30, 0.3, 0.6, 0.3, 0.05);
			level.playSound(null, cal, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.2F, 0.8F);
		}
		StoryDirector.say(hero, "peak_scent", false,
				"pip", "The calendar's glowing! The second star point is pulling toward the mountains...",
				"chico", "*sniff sniff* ...*sneeze!* ...GRRR. Woof!",
				"pip", "Goblin feet! Smelly, sneaky goblin feet, heading uphill. Lead on, Chico!");
	}

	private static void tickScent(MinecraftServer server, ServerPlayer hero) {
		YetiPeak p = peak(server);
		ServerLevel level = StoryDirector.world(server);
		if (p == null || hero.level() != level) return;
		beatTicks++;
		if (beatTicks % 10 == 0) {
			Vec3 top = p.summit().add(0, 6, 0);
			level.sendParticles(hero, ParticleTypes.END_ROD, true, true, top.x, top.y, top.z, 2, 1.0, 4.0, 1.0, 0.01);
		}
		if (beatTicks >= 60 && beatTicks % 40 == 0) {
			PugEntity chico = Prologue.chico(hero, true);
			if (chico != null && !chico.hasArrived()) chico.leadTo(BlockPos.containing(p.start()), hero);
		}
		if (Prologue.horizontalDistance(hero.position(), BlockPos.containing(p.start())) < 12) {
			PugEntity chico = Prologue.chico(hero, false);
			if (chico != null) chico.stopLeading();
			StoryDirector.advance(server);
		}
	}

	// ================================================================== PEAK_CLIMB

	private static void enterClimb(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		gust = 0;
		gustExplained = false;
		halfwaySaid = false;
		nearTopSaid = false;
		lookoutAwake = new boolean[3];
		removeStoryMobs(server, hero);
		YetiPeak p = ensurePeak(server, hero, jumped);
		if (jumped) place(hero, p.start(), p.startYaw());
		PugEntity chico = Prologue.chico(hero, false);
		if (chico != null) chico.stopLeading();
		ServerLevel level = StoryDirector.world(server);
		for (int i = 0; i < 3; i++) {
			Vec3 at = p.lookout(i);
			for (int k = 0; k < (i == 2 ? 3 : 2); k++) {
				spawnGoblin(level, at.add(k * 0.8 - 0.4, 0, 0), null);
			}
		}
		StoryDirector.say(hero, "peak_foot", false,
				"pip", "Whoa. That's... a LOT of mountain.",
				"pip", "There's a ledge winding up round the side. Goblin snow-forts on it too, see the red flags?",
				"pip", "And this wind... if it starts howling, CROUCH and hold on, or it'll blow you right off!");
	}

	private static void tickClimb(MinecraftServer server, ServerPlayer hero) {
		YetiPeak p = peak(server);
		ServerLevel level = StoryDirector.world(server);
		if (p == null || hero.level() != level) return;
		beatTicks++;
		Vec3 pos = hero.position();
		double height = pos.y - p.base.getY();

		// goblins at a lookout wake up when you get near it
		for (int i = 0; i < 3; i++) {
			if (!lookoutAwake[i] && pos.distanceTo(p.lookout(i)) < 14) {
				lookoutAwake[i] = true;
				for (FrostGoblinEntity g : peakGoblins(level)) {
					if (g.position().distanceTo(p.lookout(i)) < 6) g.setTarget(hero);
				}
				level.playSound(null, hero.blockPosition(), ModSounds.GOBLIN_CACKLE, SoundSource.HOSTILE, 1.4F, 1.0F);
				if (i == 0) StoryDirector.say(hero, "lookout", false,
						"goblin", "Big-folk on the mountain! Get 'em! Push 'em off!",
						"pip", "Lookout goblins! Careful near the edge!");
			}
		}

		// blizzard gusts: a warning, then a shove toward the edge unless you're crouching
		if (p.nearPeak(pos, 2) && height > 4 && !p.onSummit(pos)) {
			gust++;
			if (gust == 140) {
				level.playSound(null, hero.blockPosition(), SoundEvents.ELYTRA_FLYING, SoundSource.WEATHER, 0.6F, 0.6F);
				hero.sendOverlayMessage(Component.literal("The wind is howling... CROUCH!").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
				if (!gustExplained) {
					gustExplained = true;
					StoryDirector.say(hero, "gust", false, "pip", "Here comes a gust! Crouch, crouch, CROUCH!");
				}
			}
			if (gust >= 140 && gust <= 175 && gust % 3 == 0) {
				Vec3 out = p.outward(pos);
				level.sendParticles(ParticleTypes.SNOWFLAKE, pos.x - out.x * 4, pos.y + 1.5, pos.z - out.z * 4, 30, 1.0, 1.0, 1.0, 0.4);
			}
			if (gust == 170) {
				if (!hero.isShiftKeyDown() && !hero.isCreative() && !hero.isSpectator()) {
					Vec3 out = p.outward(pos);
					Vec3 side = new Vec3(-out.z, 0, out.x);
					hero.setDeltaMovement(hero.getDeltaMovement().add(out.x * 1.4 + side.x * 0.3, 0.45, out.z * 1.4 + side.z * 0.3));
					hero.needsSync = true;
					level.playSound(null, hero.blockPosition(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.WEATHER, 0.8F, 0.7F);
				} else {
					hero.sendOverlayMessage(Component.literal("You brace against the wind!").withStyle(ChatFormatting.WHITE));
				}
			}
			if (gust >= 200 + level.getRandom().nextInt(80)) gust = 0;
		} else {
			gust = Math.min(gust, 100);
		}

		if (!halfwaySaid && height > YetiPeak.TOP * 0.5) {
			halfwaySaid = true;
			StoryDirector.say(hero, "halfway", false,
					"pip", "Halfway! Don't look down. ...I looked down. Why did I look down.",
					"chico", "*whimper*");
		}
		if (!nearTopSaid && height > YetiPeak.TOP * 0.85) {
			nearTopSaid = true;
			level.playSound(null, BlockPos.containing(p.summit()), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 3.0F, 0.6F);
			StoryDirector.say(hero, "near_top", false,
					"chico", "*ears flat* ...grrrr...",
					"pip", "W-what was THAT? Something big's up there...");
		}
		if (p.onSummit(pos)) StoryDirector.advance(server);
	}

	// ================================================================== PEAK_YETI

	private static void enterYeti(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		cured = false;
		curedAt = -1;
		YetiPeak p = ensurePeak(server, hero, jumped);
		removeStoryMobs(server, hero);
		if (jumped) place(hero, p.arrival(), yawTo(p.arrival(), p.summit()));
		ServerLevel level = StoryDirector.world(server);
		YetiEntity yeti = ModEntities.YETI.create(level, EntitySpawnReason.EVENT);
		if (yeti != null) {
			yeti.curse();
			Vec3 at = p.denFront();
			yeti.snapTo(at.x, at.y, at.z, yawTo(at, hero.position()), 0);
			yeti.addTag(YETI_TAG);
			yeti.addTag(PEAK_TAG);
			level.addFreshEntity(yeti);
			level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y + 2, at.z, 80, 1.5, 1.5, 1.5, 0.2);
		}
		StoryDirector.say(hero, "yeti_appears", false,
				"yeti", "ROOOOAAAARRR!",
				"pip", "A YETI! A real, giant... wait. Look at her neck!",
				"pip", "That's a Frost Collar: Krampus magic! It's making her rage. And it's glowing with STAR power...",
				"pip", "We can't hurt her, and we shouldn't! Wait till she slams the ground and gets stuck, then smash a crystal!");
	}

	private static void tickYeti(MinecraftServer server, ServerPlayer hero) {
		YetiPeak p = peak(server);
		ServerLevel level = StoryDirector.world(server);
		if (p == null || hero.level() != level) return;
		beatTicks++;
		YetiEntity y = storyYeti(server);
		if (y == null && !cured && beatTicks > 40 && StoryWorld.loadedAt(level, p.denFront())) {
			enterYeti(server, hero, false);   // lost her somehow: she comes out again
			return;
		}
		// keep the fight on the summit
		if (y != null && !p.onSummit(y.position()) && y.isCursed()) {
			Vec3 back = p.denFront();
			y.snapTo(back.x, back.y, back.z, y.getYRot(), 0);
			y.getNavigation().stop();
		}
		if (y != null && y.isCursed() && y.getTarget() == null && p.onSummit(hero.position())) y.setTarget(hero);
		if (cured && curedAt < 0) {
			curedAt = beatTicks;
			if (y != null) dropFragment(level, y.position().add(0, 2.5, 0));
			level.playSound(null, hero.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 0.8F);
			StoryDirector.say(hero, "yeti_freed", false,
					"pip", "The collar SHATTERED! And look, the Star Fragment fell right out of it!",
					"yeti", "*huff... huff...* ...hrrmm?",
					"pip", "She's calm now... but she looks so sad. She keeps looking at that den...");
		}
		if (curedAt >= 0 && beatTicks - curedAt == 200) StoryDirector.advance(server);
		if (beatTicks % 900 == 0 && !cured) {
			StoryDirector.say(hero, "yeti_hint", false, "pip", "Wait for her to slam the ground and get stuck, then hit her while the crystals are open!");
		}
	}

	// ================================================================== PEAK_CUB

	private static void enterCub(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		cageOpenedAt = -1;
		reunited = false;
		reunitedAt = -1;
		YetiPeak p = ensurePeak(server, hero, jumped);
		ServerLevel level = StoryDirector.world(server);
		if (jumped) {
			removeStoryMobs(server, hero);
			place(hero, p.arrival(), yawTo(p.arrival(), p.summit()));
		}
		if (!Chapter1.hasFragment(hero) && !fragmentLying(level, p)) giveFragment(hero);
		YetiEntity mum = storyYeti(server);
		if (mum == null) {
			mum = ModEntities.YETI.create(level, EntitySpawnReason.EVENT);
			if (mum != null) {
				mum.setKind(YetiEntity.FEMALE);
				Vec3 at = p.summit();
				mum.snapTo(at.x, at.y, at.z, 0, 0);
				mum.addTag(YETI_TAG);
				mum.addTag(PEAK_TAG);
				mum.setPersistenceRequired();
				level.addFreshEntity(mum);
			}
		}
		// the cub, in its cage, and its goblin guards
		BlockPos c = p.cubSpot();
		YetiEntity cub = ModEntities.YETI.create(level, EntitySpawnReason.EVENT);
		if (cub != null) {
			cub.setKind(YetiEntity.CUB);
			cub.snapTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 0, 0);
			cub.addTag(PEAK_TAG);
			cub.addTag(YETI_TAG + "_cub");
			cub.setPersistenceRequired();
			level.addFreshEntity(cub);
		}
		BlockPos d = p.denCenter();
		spawnGoblin(level, Vec3.atBottomCenterOf(d).add(1, 0, 0), hero);
		spawnGoblin(level, Vec3.atBottomCenterOf(d).add(-1, 0, 0), hero);
		level.playSound(null, d, ModSounds.GOBLIN_CACKLE, SoundSource.HOSTILE, 1.5F, 0.9F);
		StoryDirector.say(hero, "cub_heard", false,
				"yeti", "*mrrrooo...* ...*MRRROOO!*",
				"pip", "Listen! A little cry, from inside the den... the goblins have her BABY!",
				"goblin", "Oi! The big one's loose! Guard the cage!",
				"pip", "That's why the collar worked so well: she was frantic. Let's get that little one out!");
	}

	private static void tickCub(MinecraftServer server, ServerPlayer hero) {
		YetiPeak p = peak(server);
		ServerLevel level = StoryDirector.world(server);
		if (p == null || hero.level() != level) return;
		beatTicks++;
		YetiEntity mum = storyYeti(server);
		YetiEntity cub = storyCub(server);
		if (cub != null && cageOpenedAt < 0) {
			BlockPos c = p.cubSpot();
			if (cub.blockPosition().distSqr(c) > 2) cub.snapTo(c.getX() + 0.5, c.getY(), c.getZ() + 0.5, cub.getYRot(), 0);
			if (beatTicks % 60 == 0) cub.playSound(SoundEvents.POLAR_BEAR_AMBIENT_BABY, 1.0F, 1.6F);
		}
		if (mum != null && cageOpenedAt < 0 && beatTicks % 20 == 0) {
			mum.getNavigation().moveTo(p.denFront().x, p.denFront().y, p.denFront().z, 0.8);
		}
		if (cageOpenedAt < 0 && beatTicks > 40 && peakGoblins(level).isEmpty()) {
			cageOpenedAt = beatTicks;
			p.openCage(level);
			BlockPos c = p.cubSpot();
			level.playSound(null, c, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.5F, 0.8F);
			level.sendParticles(ParticleTypes.CLOUD, c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5, 30, 1.0, 1.0, 1.0, 0.05);
			StoryDirector.say(hero, "cage_open", false,
					"pip", "The guards ran off and dropped the cage key... it's open! Come on out, little one!");
		}
		if (cageOpenedAt >= 0 && !reunited && cub != null && mum != null) {
			if (beatTicks % 10 == 0) cub.getNavigation().moveTo(mum, 1.3);
			if (beatTicks % 10 == 0) mum.getNavigation().moveTo(cub, 0.8);
			if (cub.distanceTo(mum) < 3.5 || beatTicks - cageOpenedAt > 300) {
				reunited = true;
				reunitedAt = beatTicks;
				if (cub.distanceTo(mum) >= 3.5) cub.snapTo(mum.getX() + 1.5, mum.getY(), mum.getZ(), 0, 0);
				mum.getNavigation().stop();
				cub.getNavigation().stop();
				mum.hug();
				level.sendParticles(ParticleTypes.HEART, mum.getX(), mum.getY() + 3.5, mum.getZ(), 10, 1.0, 0.5, 1.0, 0);
				level.playSound(null, mum.blockPosition(), SoundEvents.POLAR_BEAR_AMBIENT, SoundSource.NEUTRAL, 1.5F, 1.1F);
				PipEntity pip = pip(hero);
				if (pip != null) pip.cheer();
				StoryDirector.say(hero, "reunited", false,
						"pip", "Awwww! Look at them!",
						"chico", "*happy wiggle* WOOF! Woof!",
						"yeti", "*soft rumble* ...hrrrm.",
						"pip", "She's saying thank you. I'm sure of it. And the Star Fragment's ours. Two down!");
			}
		}
		if (reunited && beatTicks - reunitedAt == 90 && mum != null) {
			mum.getLookControl().setLookAt(hero, 30, 30);
			mum.triggerAnim("actions", "wave");
		}
		if (reunited && beatTicks - reunitedAt == 200) {
			if (!Chapter1.hasFragment(hero)) giveFragment(hero);
			StoryDirector.advance(server);
		}
	}

	// ================================================================== CHAPTER_2_DONE

	private static void tickOutro(MinecraftServer server, ServerPlayer hero) {
		beatTicks++;
		StoryData data = StoryData.get(server);
		if (beatTicks == 120 && data.flag("ch2_outro") == 0) {
			data.setFlag("ch2_outro", 1);
			PipEntity pip = pip(hero);
			if (pip != null) pip.cheer();
			ServerLevel level = StoryDirector.world(server);
			if (hero.level() == level) {
				// an elf runner comes skidding up in the snow
				ElfEntity runner = ModEntities.ELF.create(level, EntitySpawnReason.EVENT);
				if (runner != null) {
					Vec3 from = hero.position().add(hero.getLookAngle().multiply(1, 0, 1).normalize().scale(14));
					BlockPos ground = Prologue.surface(level, Mth.floor(from.x), Mth.floor(from.z));
					runner.setup(true, ElfEntity.LAMPLIGHTER, level.getRandom());
					runner.snapTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5, 0, 0);
					runner.addTag(PEAK_TAG);
					runner.addTag("mythica_runner");
					level.addFreshEntity(runner);
					runner.getNavigation().moveTo(hero, 1.6);
				}
			}
			StoryDirector.say(hero, "ch2_outro", false,
					"pip", "Two points of the Star, shining! We're really doing this!",
					"elf", "PIP! Pip, there you are! *pant pant*",
					"pip", "Tinsel?! What are you doing all the way out here?",
					"elf", "It's Tinsel Hollow! Goblins, hundreds of them, and the lights went out, and... they're attacking the village!",
					"pip", "...That's MY village.",
					"chico", "*growl* WOOF!",
					"pip", "Big-folk... tap the Advent Calendar and let's GO. My family's there!");
		}
		if (beatTicks % 6000 == 3000 && data.flag("ch2_outro") == 2) {
			StoryDirector.say(hero, "ch3_ready", false, "pip", "Tinsel Hollow needs us! Tap the Advent Calendar when you're ready to go.");
		}
		if (beatTicks == 520 && data.flag("ch2_outro") == 1) {
			data.setFlag("ch2_outro", 2);
			StoryDirector.titleCard(server, "TO BE CONTINUED", "Chapter 3: Siege of Tinsel Hollow");
		}
	}

	// ================================================================== dying on the mountain

	/** Back from the dead: at the foot of the path (climbing) or the top of it (summit). */
	private static void checkpoint(MinecraftServer server, ServerPlayer hero, boolean summit) {
		YetiPeak p = peak(server);
		if (p == null) return;
		Vec3 at = summit ? p.arrival() : p.start();
		place(hero, at, summit ? yawTo(at, p.summit()) : p.startYaw());
		hero.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
		StoryDirector.say(hero, "peak_checkpoint", false,
				"pip", "Big-folk! You're okay! That was a nasty tumble.",
				"chico", "*worried whine* ...*lick*",
				"pip", "Your things are in your gravestone, back where you fell. Let's go get them!");
	}

	// ================================================================== helpers

	private static @Nullable YetiEntity storyYeti(MinecraftServer server) {
		ServerLevel level = StoryDirector.world(server);
		List<? extends YetiEntity> list = level.getEntities(EntityTypeTest.forClass(YetiEntity.class),
				y -> y.isAlive() && y.entityTags().contains(YETI_TAG));
		return list.isEmpty() ? null : list.getFirst();
	}

	private static @Nullable YetiEntity storyCub(MinecraftServer server) {
		ServerLevel level = StoryDirector.world(server);
		List<? extends YetiEntity> list = level.getEntities(EntityTypeTest.forClass(YetiEntity.class),
				y -> y.isAlive() && y.entityTags().contains(YETI_TAG + "_cub"));
		return list.isEmpty() ? null : list.getFirst();
	}

	private static List<? extends FrostGoblinEntity> peakGoblins(ServerLevel level) {
		return level.getEntities(EntityTypeTest.forClass(FrostGoblinEntity.class), g -> g.isAlive() && g.entityTags().contains(PEAK_TAG));
	}

	private static void spawnGoblin(ServerLevel level, Vec3 at, @Nullable ServerPlayer target) {
		FrostGoblinEntity g = ModEntities.FROST_GOBLIN.create(level, EntitySpawnReason.EVENT);
		if (g == null) return;
		g.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360f, 0f);
		g.addTag(PEAK_TAG);
		g.addTag(Chapter1.CAVE_TAG);     // so Chapter 1's goblin tidy-up handles their loot the same way
		g.setPersistenceRequired();
		level.addFreshEntity(g);
		if (target != null) g.setTarget(target);
		level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y + 0.5, at.z, 20, 0.3, 0.4, 0.3, 0.05);
	}

	private static void dropFragment(ServerLevel level, Vec3 at) {
		ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(ModItems.STAR_FRAGMENT));
		item.setUnlimitedLifetime();
		item.setGlowingTag(true);
		item.setDeltaMovement(0, 0.3, 0);
		level.addFreshEntity(item);
		level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 40, 0.5, 0.5, 0.5, 0.1);
	}

	private static boolean fragmentLying(ServerLevel level, YetiPeak p) {
		return !level.getEntitiesOfClass(ItemEntity.class, net.minecraft.world.phys.AABB.ofSize(p.summit(), 40, 20, 40),
				e -> e.getItem().is(ModItems.STAR_FRAGMENT)).isEmpty();
	}

	private static void giveFragment(ServerPlayer hero) {
		ItemStack fragment = new ItemStack(ModItems.STAR_FRAGMENT);
		if (!hero.getInventory().add(fragment)) {
			hero.level().addFreshEntity(new ItemEntity(hero.level(), hero.getX(), hero.getY() + 0.5, hero.getZ(), fragment));
		}
		hero.sendSystemMessage(Component.literal("✦ You have the Star Fragment!").withStyle(ChatFormatting.GOLD));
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

	/** Goblins, the story Yetis and the runner go (anything the goblins stole goes back to the hero). */
	private static void removeStoryMobs(MinecraftServer server, @Nullable ServerPlayer hero) {
		Chapter1.removeStoryGoblins(server, hero);
		StoryWorld.purge(server, PEAK_TAG);
		for (ServerLevel level : server.getAllLevels()) {
			for (var e : level.getEntities(EntityTypeTest.forClass(net.minecraft.world.entity.Mob.class), m -> m.entityTags().contains(PEAK_TAG))) {
				e.discard();
			}
		}
	}

	private static void reset(MinecraftServer server) {
		removeStoryMobs(server, StoryDirector.hero(server));
		cured = false;
		curedAt = -1;
		cageOpenedAt = -1;
		reunited = false;
		StoryData.get(server).setFlag("ch2_outro", 0);
	}
}
