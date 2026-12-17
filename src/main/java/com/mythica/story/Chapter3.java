package com.mythica.story;

import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.mythica.ModItems;
import com.mythica.entity.ElfEntity;
import com.mythica.entity.FrostGoblinEntity;
import com.mythica.entity.GoblinChiefEntity;
import com.mythica.entity.KrampusEntity;
import com.mythica.entity.ModEntities;
import com.mythica.entity.NutcrackerEntity;
import com.mythica.entity.PipEntity;
import com.mythica.entity.PugEntity;
import com.mythica.entity.ShadowImpEntity;
import com.mythica.northpole.worldgen.TinselHollow;
import com.mythica.sound.ModSounds;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Chapter 3, "Siege of Tinsel Hollow":
 *
 * <ol>
 * <li>HOLLOW_JOURNEY: tapping the Advent Calendar after Chapter 2 starts it. Pip leads the way
 * home (~300 blocks) to Tinsel Hollow, a walled elf village the story builds.</li>
 * <li>HOLLOW_PREP: the lights are out and the elves are frightened. Mayor Clementine explains the
 * Goblin Chief stole the village's own Star Fragment and is coming back tonight. Three optional
 * jobs make the defence easier: relight the eight lamp posts (Wick's flint and steel; light
 * burns Shadow Imps), patch the three gaps in the wall (Bolt's planks), and wind up Grandpa
 * Tinker's four Nutcracker Guards. Ring the bell by the Mayor's hall to sound the alarm.</li>
 * <li>HOLLOW_SIEGE: night falls. Goblins pour in through the gates, then Shadow Imps. Every job
 * done makes its wave smaller; elves cheer each wave you beat.</li>
 * <li>HOLLOW_CHIEF: the Goblin Chief himself, with his snow bombs and his club. Beaten, he
 * plops down to sulk and the fragment rolls out of his sack... then Krampus's shadow falls
 * over the village and six elves, Grandpa Tinker among them, are swept up into his sack.
 * Mayor Clementine: they've been taken to the Ice Fortress, across the frozen sea. You'd have
 * to fly.</li>
 * <li>HOLLOW_RETURN: home to the calendar with fragment three.</li>
 * <li>CHAPTER_3_DONE: Pip vows to get Grandpa back. To be continued...</li>
 * </ol>
 */
public final class Chapter3 {
	static final String HOLLOW_TAG = "mythica_hollow";
	static final String GUARD_TAG = "mythica_hollow_guard";
	static final String RAIDER_TAG = "mythica_hollow_raider";
	private static final String ELF_TAG = "mythica_hollow_elf_";
	private static final int HOLLOW_DISTANCE = 300;
	/** Who lives in Tinsel Hollow: id, name, female, job, house (-1 = the square), snatched by Krampus. */
	private static final Object[][] VILLAGERS = {
			{"mayor", "Clementine", true, ElfEntity.WRAPPER, TinselHollow.MAYOR, false},
			{"holly", "Holly", true, ElfEntity.BAKER, TinselHollow.BAKERY, false},
			{"tinker", "Tinker", false, ElfEntity.TOYMAKER, TinselHollow.WORKSHOP, true},
			{"wick", "Wick", false, ElfEntity.LAMPLIGHTER, -1, true},
			{"bolt", "Bolt", true, ElfEntity.MECHANIC, TinselHollow.FAMILY, true},
			{"sprig", "Sprig", false, ElfEntity.WRAPPER, -1, true},
			{"nutmeg", "Nutmeg", true, ElfEntity.BAKER, TinselHollow.BAKERY, true},
			{"button", "Button", false, ElfEntity.TOYMAKER, TinselHollow.FAMILY, true}};

	private static int beatTicks;
	private static @Nullable TinselHollow hollow;
	private static int lastLamps = -1, lastGaps = -1, lastGuards = -1;
	private static boolean lampsDone, gapsDone, guardsDone;
	private static int wave;
	private static int waveDelay;
	private static int chiefBeatenAt = -1;
	private static @Nullable KrampusEntity shadow;

	private Chapter3() {
	}

	public static void register() {
		StoryDirector.handle(StoryBeat.HOLLOW_JOURNEY, new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterJourney(server, hero);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickJourney(server, hero);
			}
		});
		StoryDirector.checklist(StoryBeat.HOLLOW_PREP, server -> {
			int l = Math.max(0, lastLamps), g = Math.max(0, lastGaps), n = Math.max(0, lastGuards);
			return StoryDirector.items(
					l >= 8, "Light the lamp posts (" + l + "/8)",
					g >= 3, "Patch the wall (" + g + "/3)",
					n >= 4, "Wind up the Nutcrackers (" + n + "/4)",
					false, "Ring the bell by the Mayor's hall");
		});
		StoryDirector.handle(StoryBeat.HOLLOW_PREP, new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterPrep(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickPrep(server, hero);
			}

			@Override
			public void respawned(MinecraftServer server, ServerPlayer hero) {
				checkpoint(server, hero);
			}
		});
		StoryDirector.handle(StoryBeat.HOLLOW_SIEGE, new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterSiege(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickSiege(server, hero);
			}

			@Override
			public void died(MinecraftServer server, ServerPlayer hero) {
				clearRaiders(server);          // this wave comes again once you're back
				waveDelay = 100;
			}

			@Override
			public void respawned(MinecraftServer server, ServerPlayer hero) {
				checkpoint(server, hero);
			}
		});
		StoryDirector.handle(StoryBeat.HOLLOW_CHIEF, new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterChief(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickChief(server, hero);
			}

			@Override
			public void died(MinecraftServer server, ServerPlayer hero) {
				if (chiefBeatenAt < 0) clearRaiders(server);
			}

			@Override
			public void respawned(MinecraftServer server, ServerPlayer hero) {
				checkpoint(server, hero);
				if (chiefBeatenAt < 0) enterChief(server, hero, false);
			}
		});
		StoryDirector.handle(StoryBeat.HOLLOW_RETURN, new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				beatTicks = 0;
				removeShadow();
				if (jumped && !Chapter1.hasFragment(hero)) giveFragment(hero);
				Chapter1.ensureCalendar(server, hero);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				beatTicks++;
				Chapter1.tickBringHome(server, hero, beatTicks);
			}
		});
		StoryDirector.handle(StoryBeat.CHAPTER_3_DONE, new StoryDirector.BeatHandler() {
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
		StoryDirector.onReset(Chapter3::reset);

		NutcrackerEntity.ON_WOUND = n -> {
			if (n.entityTags().contains(GUARD_TAG)) n.windUp(-1);      // the village's guards stay wound
		};
		GoblinChiefEntity.ON_DEFEATED = chief -> {
			if (chief.isStoryChief() && chiefBeatenAt < 0) chiefBeatenAt = beatTicks;
		};
		// ringing the alarm bell starts the siege
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (world instanceof ServerLevel level && player instanceof ServerPlayer sp) {
				MinecraftServer server = level.getServer();
				TinselHollow h = hollow(server);
				if (h != null && StoryDirector.beat(server) == StoryBeat.HOLLOW_PREP && hit.getBlockPos().equals(h.bell())
						&& level == StoryDirector.world(server) && beatTicks > 60) {
					StoryDirector.advance(server);
				}
			}
			return InteractionResult.PASS;
		});
	}

	// ================================================================== starting

	/** Tapping the calendar with an empty hand once Chapter 2 is done starts Chapter 3. */
	public static boolean onCalendarTapped(ServerLevel level, ServerPlayer player) {
		MinecraftServer server = level.getServer();
		if (StoryDirector.beat(server) != StoryBeat.CHAPTER_2_DONE || StoryData.get(server).flag("ch2_outro") < 2) return false;
		StoryDirector.setBeat(server, StoryBeat.HOLLOW_JOURNEY, false);
		return true;
	}

	// ================================================================== the village

	static @Nullable TinselHollow hollow(MinecraftServer server) {
		BlockPos c = StoryData.get(server).location("hollow");
		if (c == null) return null;
		TinselHollow h = hollow;
		if (h == null || !h.center.equals(c)) {
			h = new TinselHollow(c);
			hollow = h;
		}
		return h;
	}

	/** The village, built: a new one ~300 blocks ahead if there's none (or it's far away). */
	static TinselHollow ensureHollow(MinecraftServer server, ServerPlayer hero, boolean rebuild) {
		ServerLevel level = StoryDirector.world(server);
		StoryData data = StoryData.get(server);
		TinselHollow h = hollow(server);
		boolean far = h != null && hero.level() == level && Prologue.horizontalDistance(hero.position(), h.center) > 800;
		if (h == null || far) {
			// somewhere lovely, well away from the Yeti's peak and the goblins' cave
			List<BlockPos> avoid = new java.util.ArrayList<>();
			for (String k : new String[] {"peak", "cave"}) {
				BlockPos b = data.location(k);
				if (b != null) avoid.add(b);
			}
			BlockPos cal = data.location("calendar");
			Vec3 from = cal != null && Prologue.horizontalDistance(hero.position(), cal) < 600 ? Vec3.atCenterOf(cal) : hero.position();
			BlockPos site = Prologue.chooseSiteAway(level, from, HOLLOW_DISTANCE, avoid, 380,
					java.util.Set.of("frosted_forest", "snowfields"), com.mythica.northpole.worldgen.HollowOutskirts.OUTER_R);
			data.setLocation("hollow", site.below());
			h = hollow(server);
			rebuild = true;
		}
		if (rebuild && h != null) {
			int r = com.mythica.northpole.worldgen.HollowOutskirts.OUTER_R + 1;
			StoryWorld.remember(level, "tinsel_hollow", h.center.offset(-r, -16, -r), h.center.offset(r, TinselHollow.HEIGHT, r));
			RandomSource dice = RandomSource.create(h.center.asLong());
			h.build(level, dice);
			data.setFlag("hollow_v2", 1);
			if (data.flag("hollow_restored") == 1) com.mythica.northpole.worldgen.HollowOutskirts.restore(level, h);
			else com.mythica.northpole.worldgen.HollowOutskirts.curse(level, h, level.getRandom());
		} else if (h != null) {
			upgradeHollow(server, h);
		}
		return h;
	}

	/**
	 * A Hollow built before v1.1.0: add the outskirts round it, and put the whole village under
	 * Krampus's curse (unless the Star's already lit).
	 */
	static void upgradeHollow(MinecraftServer server, TinselHollow h) {
		StoryData data = StoryData.get(server);
		if (data.flag("hollow_v2") == 1) return;
		ServerLevel level = StoryDirector.world(server);
		data.setFlag("hollow_v2", 1);
		int r = com.mythica.northpole.worldgen.HollowOutskirts.OUTER_R + 1;
		StoryWorld.remember(level, "tinsel_hollow_outskirts", h.center.offset(-r, -16, -r), h.center.offset(r, TinselHollow.HEIGHT, r));
		com.mythica.northpole.worldgen.HollowOutskirts.build(level, h, RandomSource.create(h.center.asLong()));
		if (StoryDirector.isComplete(server)) com.mythica.northpole.worldgen.HollowOutskirts.restore(level, h);
		else com.mythica.northpole.worldgen.HollowOutskirts.curse(level, h, level.getRandom());
	}

	private static void place(ServerPlayer hero, Vec3 at, Vec3 lookAt) {
		ServerLevel level = StoryDirector.world(hero.level().getServer());
		float yaw = yawTo(at, lookAt);
		hero.teleportTo(level, at.x, at.y, at.z, Set.of(), yaw, 5f, true);
		Companions.gather(hero, at, yaw);
	}

	private static float yawTo(Vec3 from, Vec3 to) {
		return (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90f;
	}

	private static Vec3 ground(ServerLevel level, Vec3 p) {
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(p.x), Mth.floor(p.z));
		return new Vec3(p.x, y, p.z);
	}

	// ================================================================== HOLLOW_JOURNEY

	private static void enterJourney(MinecraftServer server, ServerPlayer hero) {
		beatTicks = 0;
		StoryData data = StoryData.get(server);
		data.setFlag("ch3_outro", 0);
		removeStoryMobs(server, hero);
		Chapter1.setCalendarFragments(server, 2);
		takeFragments(hero);
		ensureHollow(server, hero, true);
		Prologue.companionPip(hero);
		Prologue.giveGear(hero);
		Prologue.chico(hero, true);
		StoryDirector.say(hero, "hollow_go", false,
				"pip", "Tinsel Hollow's this way, I'd know it anywhere! Follow me, big-folk!",
				"chico", "*determined snort* Woof!",
				"pip", "Mum... Grandpa... hold on. We're coming.");
	}

	private static void tickJourney(MinecraftServer server, ServerPlayer hero) {
		TinselHollow h = hollow(server);
		ServerLevel level = StoryDirector.world(server);
		if (h == null || hero.level() != level) return;
		beatTicks++;
		if (beatTicks % 10 == 0) {
			Vec3 star = Vec3.atBottomCenterOf(h.center).add(0, 15, 0);
			level.sendParticles(hero, ParticleTypes.END_ROD, true, true, star.x, star.y, star.z, 2, 0.6, 1.0, 0.6, 0.01);
		}
		if (beatTicks >= 60 && beatTicks % 40 == 0) {
			PugEntity chico = Prologue.chico(hero, true);
			if (chico != null && !chico.hasArrived()) chico.leadTo(BlockPos.containing(h.arrival()), hero);
		}
		if (beatTicks % 1200 == 600) {
			StoryDirector.say(hero, "hollow_hint", false, "pip", "Follow Chico, and look for the great big tree! That's home.");
		}
		if (Prologue.horizontalDistance(hero.position(), h.center) < TinselHollow.WALL_R + 8) {
			PugEntity chico = Prologue.chico(hero, false);
			if (chico != null) chico.stopLeading();
			StoryDirector.advance(server);
		}
	}

	// ================================================================== HOLLOW_PREP

	private static void enterPrep(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		lastLamps = lastGaps = lastGuards = -1;
		lampsDone = gapsDone = guardsDone = false;
		removeStoryMobs(server, hero);
		TinselHollow h = ensureHollow(server, hero, jumped);
		ServerLevel level = StoryDirector.world(server);
		if (jumped) place(hero, h.arrival(), h.square());
		spawnVillagers(level, h);
		spawnGuards(level, h);
		// Wick's flint and steel, Bolt's planks
		give(hero, new ItemStack(Items.FLINT_AND_STEEL), "Wick hands you a flint and steel.");
		give(hero, new ItemStack(Items.SPRUCE_PLANKS, 24), "Bolt gives you a stack of spruce planks.");
		StoryDirector.say(hero, "hollow_arrive", false,
				"pip", "Tinsel Hollow... it's gone all grey. The lights are out, the presents are gone... where is everybo-",
				"holly", "PIP?! Pip, my little sugarplum! You're safe!",
				"pip", "MUM! *hug* Mum, this is my big-folk friend. And Chico!",
				"mayor", "Welcome, friend. I'm Mayor Clementine. I wish you'd come on a happier night.",
				"mayor", "Ever since Krampus stole the Star, a curse has crept over the Hollow. Every light, every colour... fading.",
				"mayor", "The Goblin Chief raided us at dawn. He took OUR Star Fragment, the one we kept safe for the Lighting.",
				"mayor", "And he swore he'd be back tonight with his whole horde for the rest of our treasures.",
				"tinker", "Hmph! Let him come. We'll be ready... if we hurry.",
				"mayor", "Wick needs the lamps relit: imps hate the light. Bolt has planks for the holes in the wall.",
				"tinker", "And my Nutcracker Guards just need winding up! Give their keys a turn, young'un.",
				"mayor", "When you're ready, ring the bell by my door. Then... we fight.");
	}

	private static void tickPrep(MinecraftServer server, ServerPlayer hero) {
		TinselHollow h = hollow(server);
		ServerLevel level = StoryDirector.world(server);
		if (h == null || hero.level() != level) return;
		beatTicks++;
		if (beatTicks % 20 != 0) return;
		int lamps = h.litLamps(level), gaps = h.repairedGaps(level), guards = woundGuards(level);
		if (lamps != lastLamps || gaps != lastGaps || guards != lastGuards || beatTicks % 200 == 0) {
			lastLamps = lamps;
			lastGaps = gaps;
			lastGuards = guards;
			hero.sendOverlayMessage(Component.literal("Lamps " + lamps + "/8   Wall " + gaps + "/3   Guards " + guards + "/4   (ring the bell when ready)")
					.withStyle(ChatFormatting.GOLD));
		}
		if (!lampsDone && lamps >= 8) {
			lampsDone = true;
			cheerElves(level, h);
			StoryDirector.say(hero, "lamps_done", false, "pip", "Every lamp's lit! Look at it glow! No imp's coming near THAT.");
		}
		if (!gapsDone && gaps >= 3) {
			gapsDone = true;
			cheerElves(level, h);
			StoryDirector.say(hero, "gaps_done", false, "mayor", "The wall's whole again! They'll have to come through the gates.");
		}
		if (!guardsDone && guards >= 4) {
			guardsDone = true;
			for (NutcrackerEntity n : guards(level)) n.salute(hero);
			StoryDirector.say(hero, "guards_done", false, "tinker", "Ha HA! Look at 'em, all wound and ready! Best work I ever did.");
		}
		if (beatTicks % 2400 == 1200) {
			StoryDirector.say(hero, "prep_hint", false, "pip", lampsDone && gapsDone && guardsDone
					? "Everything's ready! Ring the bell by the Mayor's hall!"
					: "Light the lamp posts, patch the wall, wind the Nutcrackers... then ring the bell by the Mayor's hall!");
		}
	}

	// ================================================================== HOLLOW_SIEGE

	private static void enterSiege(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		wave = 0;
		waveDelay = 120;
		clearRaiders(server);
		TinselHollow h = ensureHollow(server, hero, jumped);
		ServerLevel level = StoryDirector.world(server);
		if (jumped) place(hero, h.square(), h.gateInside(0));
		if (villager(level, "mayor") == null) spawnVillagers(level, h);
		if (guards(level).isEmpty()) spawnGuards(level, h);
		lampsDone = h.litLamps(level) >= 6;
		gapsDone = h.repairedGaps(level) >= 3;
		guardsDone = woundGuards(level) >= 3;
		// night falls on the village
		long t = level.getOverworldClockTime() % 24000L;
		if (t < 13000 || t > 22000) {
			server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set 14000");
		}
		level.playSound(null, h.bell(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 3.0F, 0.9F);
		hideElves(level, h);
		StoryDirector.say(hero, "siege_alarm", false,
				"mayor", "Everyone inside! Lock your doors!",
				"pip", "Night's falling... I can hear them. Bells and cackling, out past the wall.",
				"goblin", "Tinsel Hollooooow! Here we COME!");
	}

	private static void tickSiege(MinecraftServer server, ServerPlayer hero) {
		TinselHollow h = hollow(server);
		ServerLevel level = StoryDirector.world(server);
		if (h == null || hero.level() != level) return;
		beatTicks++;
		if (beatTicks % 100 == 0) hideElves(level, h);
		if (waveDelay > 0) {
			if (--waveDelay == 0) startWave(level, h, hero, wave == 0 ? 1 : wave);
			return;
		}
		if (wave == 0) return;
		List<? extends Mob> raiders = raiders(level);
		// stragglers stuck outside: nudge them toward the hero (and out of any hole they fell in)
		if (beatTicks % 40 == 0) StoryWorld.rescueStragglers(level, raiders, h.gateOutside(), 3);
		if (beatTicks % 60 == 0) {
			for (Mob m : raiders) {
				if (m.getTarget() == null) m.setTarget(hero);
				if (!h.inVillage(m.position()) && m.getNavigation().isDone()) m.getNavigation().moveTo(h.square().x, h.square().y, h.square().z, 1.1);
			}
		}
		if (beatTicks % 20 == 0 && !raiders.isEmpty()) {
			hero.sendOverlayMessage(Component.literal((wave == 1 ? "Goblins" : "Shadow Imps") + " left: " + raiders.size()).withStyle(ChatFormatting.RED));
		}
		if (raiders.isEmpty() && beatTicks > 40) {
			cheerElves(level, h);
			for (NutcrackerEntity n : guards(level)) n.cheer();
			PipEntity pip = pip(hero);
			if (pip != null) pip.cheer();
			if (wave == 1) {
				wave = 2;
				waveDelay = 160;
				StoryDirector.say(hero, "wave1_done", false,
						"pip", "They're running! We did it!",
						"tinker", "Don't cheer yet, Pip. Feel that chill? Something worse is creeping in...",
						"pip", lampsDone ? "Shadow Imps! Good thing every lamp's lit, they HATE the light!"
								: "Shadow Imps! They hate the light, keep them near the lamps!");
			} else {
				StoryDirector.advance(server);
			}
		}
	}

	private static void startWave(ServerLevel level, TinselHollow h, ServerPlayer hero, int which) {
		wave = which;
		List<Vec3> gates = h.gateOutside();
		if (which == 1) {
			int n = 10 - (gapsDone ? 3 : 0) - (guardsDone ? 2 : 0);
			for (int i = 0; i < n; i++) {
				Vec3 g = ground(level, gates.get(i % gates.size()).add(level.getRandom().nextDouble() * 3 - 1.5, 0, level.getRandom().nextDouble() * 3 - 1.5));
				spawnRaider(level, ModEntities.FROST_GOBLIN.create(level, EntitySpawnReason.EVENT), g, hero);
			}
			level.playSound(null, hero.blockPosition(), ModSounds.GOBLIN_CACKLE, SoundSource.HOSTILE, 2.0F, 1.0F);
			level.playSound(null, hero.blockPosition(), ModSounds.GOBLIN_BELL, SoundSource.HOSTILE, 2.0F, 1.0F);
			hero.sendOverlayMessage(Component.literal("The goblins are attacking!").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
		} else {
			int n = 8 - (lampsDone ? 3 : 0) - (guardsDone ? 1 : 0);
			for (int i = 0; i < n; i++) {
				Vec3 g = ground(level, gates.get((i + 1) % gates.size()));
				spawnRaider(level, ModEntities.SHADOW_IMP.create(level, EntitySpawnReason.EVENT), g, hero);
			}
			level.playSound(null, hero.blockPosition(), ModSounds.IMP_GIGGLE, SoundSource.HOSTILE, 2.0F, 0.8F);
			hero.sendOverlayMessage(Component.literal("Shadow Imps are creeping in!").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
		}
	}

	private static void spawnRaider(ServerLevel level, @Nullable Mob m, Vec3 at, ServerPlayer hero) {
		if (m == null) return;
		m.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360f, 0f);
		m.addTag(RAIDER_TAG);
		m.addTag(HOLLOW_TAG);
		if (m instanceof FrostGoblinEntity) m.addTag(Chapter1.CAVE_TAG);
		m.setPersistenceRequired();
		level.addFreshEntity(m);
		m.setTarget(hero);
		level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.6, at.z, 10, 0.3, 0.4, 0.3, 0.02);
	}

	// ================================================================== HOLLOW_CHIEF

	private static void enterChief(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		chiefBeatenAt = -1;
		removeShadow();
		clearRaiders(server);
		TinselHollow h = ensureHollow(server, hero, jumped);
		ServerLevel level = StoryDirector.world(server);
		if (jumped) {
			place(hero, h.square(), h.gateInside(0));
			spawnVillagers(level, h);
			spawnGuards(level, h);
		}
		GoblinChiefEntity chief = ModEntities.GOBLIN_CHIEF.create(level, EntitySpawnReason.EVENT);
		if (chief != null) {
			Vec3 at = ground(level, h.gateOutside().get(0));
			chief.snapTo(at.x, at.y, at.z, yawTo(at, h.square()), 0);
			chief.addTag(GoblinChiefEntity.STORY_TAG);
			chief.addTag(HOLLOW_TAG);
			chief.addTag(RAIDER_TAG);
			chief.setPersistenceRequired();
			level.addFreshEntity(chief);
			chief.setTarget(hero);
			chief.getNavigation().moveTo(h.square().x, h.square().y, h.square().z, 1.0);
		}
		int escort = guardsDone ? 2 : 3;
		for (int i = 0; i < escort; i++) {
			Vec3 g = ground(level, h.gateOutside().get(0).add(i * 1.5 - 1.5, 0, 1.5));
			spawnRaider(level, ModEntities.FROST_GOBLIN.create(level, EntitySpawnReason.EVENT), g, hero);
		}
		level.playSound(null, hero.blockPosition(), SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(2).value(), SoundSource.HOSTILE, 3.0F, 0.7F);
		StoryDirector.say(hero, "chief_arrives", false,
				"chief", "WHO is smashing up my goblins?! Was it YOU, big-folk?",
				"chief", "I am Chief Snaggletooth, and every shiny thing in this village is MINE!",
				"pip", "Give back our Star Fragment, you big bully!",
				"chief", "Hehehe... come and TAKE it!");
	}

	private static void tickChief(MinecraftServer server, ServerPlayer hero) {
		TinselHollow h = hollow(server);
		ServerLevel level = StoryDirector.world(server);
		if (h == null || hero.level() != level) return;
		beatTicks++;
		GoblinChiefEntity chief = storyChief(level);
		if (chiefBeatenAt < 0) {
			if (chief == null && beatTicks > 40 && StoryWorld.loadedAt(level, h.square())) {
				enterChief(server, hero, false);          // lost him somehow: he comes again
				return;
			}
			if (chief != null && beatTicks % 20 == 0) {
				// he's after YOU: the guards and snow golems only hold him up for a moment, and he
				// marches into the village (to the square, if he can't get at you)
				boolean canHunt = !hero.isCreative() && !hero.isSpectator() && !hero.getAbilities().invulnerable;
				if (canHunt && chief.getTarget() != hero) chief.setTarget(hero);
				if ((!canHunt || chief.getTarget() == null) && chief.position().distanceTo(h.square()) > 6) {
					chief.getNavigation().moveTo(h.square().x, h.square().y, h.square().z, 1.0);
				}
			}
			if (beatTicks % 600 == 300) {
				StoryDirector.say(hero, "chief_hint", false, "pip", "Dodge his snow bombs, and get out of the way when he raises that club!");
			}
			return;
		}
		int t = beatTicks - chiefBeatenAt;
		if (t == 1) {
			if (chief != null) dropFragment(level, chief.position().add(0, 2.2, 0));
			for (NutcrackerEntity n : guards(level)) n.cheer();
			PipEntity pip = pip(hero);
			if (pip != null) pip.cheer();
			StoryDirector.say(hero, "chief_beaten", false,
					"chief", "Owwww... no fair... that was MY shiny...",
					"pip", "The fragment! It fell out of his sack! We did it, big-folk!");
		}
		if (t == 120) {
			// the lights die... Krampus
			hero.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 70, 0));
			level.playSound(null, hero.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 3.0F, 0.4F);
			level.playSound(null, hero.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 2.0F, 0.6F);
			spawnShadow(level, h);
		}
		KrampusEntity k = shadow;
		if (k != null && t > 120 && t < 300) {
			if (t % 3 == 0) {
				level.sendParticles(ParticleTypes.LARGE_SMOKE, k.getX(), k.getY() + 2, k.getZ(), 6, 1.5, 1.5, 1.5, 0.02);
				Vec3 c = Vec3.atBottomCenterOf(h.center).add(0, 8, 0);
				for (int i = 0; i < 8; i++) {
					double a = (t * 0.07) + i * Math.PI / 4;
					level.sendParticles(ParticleTypes.SQUID_INK, c.x + Math.cos(a) * 18, c.y + 4, c.z + Math.sin(a) * 18, 2, 1.0, 1.0, 1.0, 0.01);
				}
			}
			k.getLookControl().setLookAt(hero, 30, 30);
		}
		if (t == 140) {
			level.playSound(null, hero.blockPosition(), SoundEvents.WITCH_CELEBRATE, SoundSource.HOSTILE, 3.0F, 0.4F);
			StoryDirector.say(hero, "krampus_raid", false,
					"krampus", "Hohoho... you beat my little Chief. How very... festive.",
					"krampus", "But a village needs its toymaker, doesn't it? And its lamplighter...",
					"krampus", "I think I'll borrow a FEW.",
					"holly", "No! NO! Father!",
					"tinker", "Pip! Pip, don't let him-");
		}
		if (t >= 180 && t <= 260 && (t - 180) % 14 == 0) {
			snatchOne(level, h, k);
		}
		if (t == 280) {
			if (chief != null) {
				level.sendParticles(ParticleTypes.POOF, chief.getX(), chief.getY() + 1, chief.getZ(), 30, 0.8, 1.0, 0.8, 0.05);
				chief.discard();
			}
			StoryDirector.say(hero, "chief_flees", false, "chief", "B-boss? Boss, wait for MEEEE!");
		}
		if (t == 300) {
			if (k != null) {
				level.sendParticles(ParticleTypes.LARGE_SMOKE, k.getX(), k.getY() + 2, k.getZ(), 80, 1.0, 2.0, 1.0, 0.05);
				level.sendParticles(ParticleTypes.SOUL, k.getX(), k.getY() + 2, k.getZ(), 30, 1.0, 2.0, 1.0, 0.04);
				level.playSound(null, k.blockPosition(), ModSounds.IMP_POOF_OUT, SoundSource.HOSTILE, 2.0F, 0.4F);
			}
			removeShadow();
			bringElvesOut(level, h);
		}
		if (t == 340) {
			StoryDirector.say(hero, "hollow_hook", false,
					"holly", "He took Father... and Wick, and Bolt, and little Button...",
					"pip", "Mum... I'm so sorry. We were right here...",
					"mayor", "This isn't your fault, Pip. Listen. I've seen that shadow before, in the old stories.",
					"mayor", "He's taken them to his Ice Fortress, far across the frozen sea. Nobody walks there.",
					"mayor", "You'd have to FLY.",
					"pip", "...Then we'll fly. Big-folk, the fragment! Let's get it to the calendar. I have an idea.");
		}
		if (t == 600) {
			if (!Chapter1.hasFragment(hero)) {
				// not picked up yet: Pip fetches it
				for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, AABB.ofSize(Vec3.atCenterOf(h.center), 70, 40, 70),
						e -> e.getItem().is(ModItems.STAR_FRAGMENT))) e.discard();
				giveFragment(hero);
			}
			StoryDirector.advance(server);
		}
	}

	private static void spawnShadow(ServerLevel level, TinselHollow h) {
		KrampusEntity k = ModEntities.KRAMPUS.create(level, EntitySpawnReason.EVENT);
		if (k == null) return;
		k.setCameo();
		k.addTag(HOLLOW_TAG);
		// looming over the square, in front of the Mayor's hall
		Vec3 at = Vec3.atBottomCenterOf(h.center).add(0, 3, -10);
		k.snapTo(at.x, at.y, at.z, 0f, 0f);
		k.setYHeadRot(0f);
		level.addFreshEntity(k);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 2, at.z, 80, 1.5, 2.0, 1.5, 0.04);
		shadow = k;
	}

	/** One of the elves (who aren't the Mayor or Holly) is whisked up into Krampus's sack. */
	private static void snatchOne(ServerLevel level, TinselHollow h, @Nullable KrampusEntity k) {
		for (Object[] v : VILLAGERS) {
			if (!(Boolean) v[5]) continue;
			ElfEntity elf = villager(level, (String) v[0]);
			if (elf == null) continue;
			level.sendParticles(ParticleTypes.LARGE_SMOKE, elf.getX(), elf.getY() + 0.8, elf.getZ(), 30, 0.4, 0.6, 0.4, 0.04);
			level.sendParticles(ParticleTypes.SOUL, elf.getX(), elf.getY() + 0.8, elf.getZ(), 12, 0.3, 0.5, 0.3, 0.06);
			level.playSound(null, elf.blockPosition(), ModSounds.PIP_HURT, SoundSource.NEUTRAL, 1.5F, 1.3F);
			level.playSound(null, elf.blockPosition(), ModSounds.IMP_POOF_OUT, SoundSource.HOSTILE, 1.5F, 0.6F);
			if (k != null) {
				// a trail of shadow from the elf up to the sack
				Vec3 from = elf.position().add(0, 1, 0), to = k.position().add(0, 2, 0);
				for (int i = 0; i <= 12; i++) {
					Vec3 p = from.lerp(to, i / 12.0);
					level.sendParticles(ParticleTypes.SMOKE, p.x, p.y, p.z, 3, 0.1, 0.1, 0.1, 0.01);
				}
			}
			elf.discard();
			return;
		}
	}

	// ================================================================== CHAPTER_3_DONE

	private static void tickOutro(MinecraftServer server, ServerPlayer hero) {
		beatTicks++;
		StoryData data = StoryData.get(server);
		if (beatTicks == 120 && data.flag("ch3_outro") == 0) {
			data.setFlag("ch3_outro", 1);
			PipEntity pip = pip(hero);
			if (pip != null) pip.cheer();
			StoryDirector.say(hero, "ch3_outro", false,
					"pip", "Three points of the Star. Three! It's brighter than I've ever seen it.",
					"pip", "But Grandpa's out there in the cold, in that horrible fortress...",
					"chico", "*soft whine* ...*nudge*",
					"pip", "You're right, Chico. No moping. Across the frozen sea... we need wings.",
					"pip", "And I know EXACTLY where to find some. Grandpa always said the old sleigh just needs a bit of magic...");
		}
		if (beatTicks % 6000 == 3000 && data.flag("ch3_outro") == 2) {
			StoryDirector.say(hero, "ch4_ready", false, "pip", "Grandpa's waiting. Tap the Advent Calendar when you're ready to fix up the sleigh!");
		}
		if (beatTicks == 560 && data.flag("ch3_outro") == 1) {
			data.setFlag("ch3_outro", 2);
			StoryDirector.titleCard(server, "TO BE CONTINUED", "Chapter 4: Flight of the Sleigh");
		}
	}

	// ================================================================== dying in the village

	private static void checkpoint(MinecraftServer server, ServerPlayer hero) {
		TinselHollow h = hollow(server);
		if (h == null) return;
		place(hero, h.square(), h.gateInside(0));
		hero.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
		StoryDirector.say(hero, "hollow_checkpoint", false,
				"holly", "Easy, dear, easy. Have a gingerbread, you'll feel better.",
				"pip", "Your things are in your gravestone, where you fell. Quick, before they come back!");
	}

	// ================================================================== villagers and guards

	private static void spawnVillagers(ServerLevel level, TinselHollow h) {
		for (ElfEntity e : level.getEntities(EntityTypeTest.forClass(ElfEntity.class), e -> e.entityTags().contains(HOLLOW_TAG))) {
			e.discard();
		}
		int extra = 0;
		for (Object[] v : VILLAGERS) {
			ElfEntity elf = ModEntities.ELF.create(level, EntitySpawnReason.EVENT);
			if (elf == null) continue;
			int house = (Integer) v[4];
			elf.setup((Boolean) v[2], (Integer) v[3], level.getRandom());
			elf.setElfName((String) v[1]);
			Vec3 at = house < 0 ? h.square().add(extra++ * 2 - 3, 0, -2) : h.doorstep(house).add(extra++ % 2, 0, 0);
			elf.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360f, 0);
			BlockPos home = BlockPos.containing(house < 0 ? h.inside(TinselHollow.FAMILY) : h.inside(house));
			elf.setHomes(home, BlockPos.containing(h.square()));
			elf.addTag(HOLLOW_TAG);
			elf.addTag(ELF_TAG + v[0]);
			elf.setPersistenceRequired();
			level.addFreshEntity(elf);
		}
	}

	private static @Nullable ElfEntity villager(ServerLevel level, String id) {
		List<? extends ElfEntity> list = level.getEntities(EntityTypeTest.forClass(ElfEntity.class),
				e -> e.isAlive() && e.entityTags().contains(ELF_TAG + id));
		return list.isEmpty() ? null : list.getFirst();
	}

	/** The siege: everyone indoors. */
	private static void hideElves(ServerLevel level, TinselHollow h) {
		for (Object[] v : VILLAGERS) {
			ElfEntity elf = villager(level, (String) v[0]);
			if (elf == null) continue;
			int house = (Integer) v[4];
			Vec3 in = h.inside(house < 0 ? TinselHollow.FAMILY : house);
			if (elf.position().distanceTo(in) > 4) {
				elf.snapTo(in.x + level.getRandom().nextDouble() - 0.5, in.y, in.z + level.getRandom().nextDouble() - 0.5, elf.getYRot(), 0);
				elf.getNavigation().stop();
			}
		}
	}

	/** After the raid: whoever's left comes out to the square. */
	private static void bringElvesOut(ServerLevel level, TinselHollow h) {
		int i = 0;
		for (Object[] v : VILLAGERS) {
			ElfEntity elf = villager(level, (String) v[0]);
			if (elf == null) continue;
			Vec3 at = h.square().add(i++ * 1.5 - 2, 0, -2);
			elf.snapTo(at.x, at.y, at.z, 180f, 0);
		}
	}

	private static void cheerElves(ServerLevel level, TinselHollow h) {
		for (ElfEntity e : level.getEntities(EntityTypeTest.forClass(ElfEntity.class), e -> e.entityTags().contains(HOLLOW_TAG))) {
			e.cheer();
		}
	}

	private static void spawnGuards(ServerLevel level, TinselHollow h) {
		for (NutcrackerEntity n : level.getEntities(EntityTypeTest.forClass(NutcrackerEntity.class), n -> n.entityTags().contains(GUARD_TAG))) {
			n.discard();
		}
		int k = 0;
		for (Vec3 at : h.guardSpots()) {
			NutcrackerEntity n = ModEntities.NUTCRACKER.create(level, EntitySpawnReason.EVENT);
			if (n == null) continue;
			n.setKind(k++ % 2 == 0 ? NutcrackerEntity.MALE : NutcrackerEntity.FEMALE);
			n.standAt(at, 180f);
			n.addTag(GUARD_TAG);
			n.addTag(HOLLOW_TAG);
			n.setPersistenceRequired();
			level.addFreshEntity(n);
		}
	}

	private static List<? extends NutcrackerEntity> guards(ServerLevel level) {
		return level.getEntities(EntityTypeTest.forClass(NutcrackerEntity.class), n -> n.isAlive() && n.entityTags().contains(GUARD_TAG));
	}

	private static int woundGuards(ServerLevel level) {
		int n = 0;
		for (NutcrackerEntity g : guards(level)) if (g.isWound()) n++;
		return n;
	}

	private static List<? extends Mob> raiders(ServerLevel level) {
		return level.getEntities(EntityTypeTest.forClass(Mob.class), m -> m.isAlive() && m.entityTags().contains(RAIDER_TAG)
				&& !(m instanceof GoblinChiefEntity c && c.isDefeated()));
	}

	private static @Nullable GoblinChiefEntity storyChief(ServerLevel level) {
		List<? extends GoblinChiefEntity> list = level.getEntities(EntityTypeTest.forClass(GoblinChiefEntity.class),
				c -> c.isAlive() && c.isStoryChief());
		return list.isEmpty() ? null : list.getFirst();
	}

	private static void clearRaiders(MinecraftServer server) {
		ServerLevel level = StoryDirector.world(server);
		for (Mob m : level.getEntities(EntityTypeTest.forClass(Mob.class), m -> m.entityTags().contains(RAIDER_TAG))) {
			m.discard();
		}
		Chapter1.removeStoryGoblins(server, StoryDirector.hero(server));
	}

	// ================================================================== helpers

	private static void give(ServerPlayer hero, ItemStack stack, String msg) {
		if (!hero.getInventory().add(stack)) {
			hero.level().addFreshEntity(new ItemEntity(hero.level(), hero.getX(), hero.getY() + 0.5, hero.getZ(), stack));
		}
		hero.sendSystemMessage(Component.literal("✦ " + msg).withStyle(ChatFormatting.GOLD));
	}

	private static void dropFragment(ServerLevel level, Vec3 at) {
		ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(ModItems.STAR_FRAGMENT));
		item.setUnlimitedLifetime();
		item.setGlowingTag(true);
		item.setDeltaMovement(0, 0.3, 0);
		level.addFreshEntity(item);
		level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 40, 0.5, 0.5, 0.5, 0.1);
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

	private static void removeShadow() {
		if (shadow != null) shadow.discard();
		shadow = null;
	}

	/** Raiders, guards, villagers and the shadow go (anything the goblins stole goes back to the hero). */
	private static void removeStoryMobs(MinecraftServer server, @Nullable ServerPlayer hero) {
		removeShadow();
		Chapter1.removeStoryGoblins(server, hero);
		StoryWorld.purge(server, HOLLOW_TAG);
		for (ServerLevel level : server.getAllLevels()) {
			for (Entity e : level.getEntities(EntityTypeTest.forClass(Mob.class), m -> m.entityTags().contains(HOLLOW_TAG))) {
				e.discard();
			}
		}
	}

	private static void reset(MinecraftServer server) {
		removeStoryMobs(server, StoryDirector.hero(server));
		chiefBeatenAt = -1;
		wave = 0;
		StoryData.get(server).setFlag("ch3_outro", 0);
	}

	/** For the dev test: the village, if built. */
	public static @Nullable TinselHollow devHollow(MinecraftServer server) {
		return hollow(server);
	}
}
