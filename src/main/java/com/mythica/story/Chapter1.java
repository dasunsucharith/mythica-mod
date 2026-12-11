package com.mythica.story;

import com.mythica.ModItems;
import com.mythica.block.ModBlocks;
import com.mythica.entity.FrostGoblinEntity;
import com.mythica.entity.KrampusEntity;
import com.mythica.entity.ModEntities;
import com.mythica.entity.PipEntity;
import com.mythica.entity.PugEntity;
import com.mythica.sound.ModSounds;
import com.mythica.story.StoryDirector.BeatHandler;

import java.util.List;
import java.util.Set;
import java.util.UUID;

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
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * Chapter 1, "The Frozen Cave":
 *
 * <ol>
 * <li>CAVE_SCENT: Pip lets Chico sniff a splinter of the Star crate; Chico leads the way,
 * about 300 blocks, to a cave in a snowy hill with a goblin warning sign.</li>
 * <li>CAVE_EXPLORE: down the icy tunnel into the hall, where Frost Goblins ambush in two
 * waves. Beat them and their ice barricade cracks open.</li>
 * <li>CAVE_BELLS: three bells, red, green and gold, and goblin scribbles on an ice door that
 * say the order. Ring them right and the door melts.</li>
 * <li>CAVE_THIEF: a goblin sits on the glowing Star Fragment in the vault. It swipes
 * something from your hotbar too, and runs (a hidden side tunnel loops round). Catch it.</li>
 * <li>CAVE_ESCAPE: the lights flicker, Krampus's shadow crosses the room, he laughs: "Keep your
 * little sparkle... I have FOUR more." The cave starts to come down; once you're out, the
 * mouth collapses behind you.</li>
 * <li>RETURN_FRAGMENT: Chico leads you home; the fragment goes in the Advent Calendar and
 * door 1 opens with a gift. Then the CHAPTER 1 COMPLETE card and a teaser.</li>
 * </ol>
 *
 * Jumping to a cave beat from the Story tab rebuilds the cave and puts you in the right spot.
 */
public final class Chapter1 {
	static final String CAVE_TAG = "mythica_cave";
	private static final String THIEF_TAG = "mythica_thief";
	private static final int CAVE_DISTANCE = 300;

	private static int beatTicks;
	private static @Nullable IceCave cave;

	// CAVE_EXPLORE
	private static int wave;
	private static int waveDelay;

	// CAVE_BELLS
	private static int bellProgress;
	private static int wrongCooldown;

	// CAVE_THIEF
	private static @Nullable UUID thiefId;
	private static boolean thiefRunning;
	private static boolean thiefCaught;
	private static boolean thiefTired;
	private static Vec3 thiefLast = Vec3.ZERO;
	private static int missingFragment;

	// CAVE_ESCAPE
	private static int escapeTick;
	private static @Nullable KrampusEntity shadow;
	private static Vec3 shadowFrom = Vec3.ZERO, shadowTo = Vec3.ZERO;
	private static boolean cameo;
	private static int collapsedAt = -1;
	private static int outsideTicks;
	/** The hero has been in the cave since the quake started (so stepping out counts as escaping). */
	private static boolean wasInside;
	private static int noFragmentNagAt;

	private Chapter1() {
	}

	public static void register() {
		StoryDirector.handle(StoryBeat.CAVE_SCENT, new BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterScent(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickScent(server, hero);
			}
		});
		StoryDirector.handle(StoryBeat.CAVE_EXPLORE, new BeatHandler() {
			@Override
			public void died(MinecraftServer server, ServerPlayer hero) {
				diedInHall(server);
			}

			@Override
			public void respawned(MinecraftServer server, ServerPlayer hero) {
				checkpoint(server, hero, StoryBeat.CAVE_EXPLORE);
			}

			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterExplore(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickExplore(server, hero);
			}
		});
		StoryDirector.handle(StoryBeat.CAVE_BELLS, new BeatHandler() {
			@Override
			public void died(MinecraftServer server, ServerPlayer hero) {
				bellProgress = 0;
			}

			@Override
			public void respawned(MinecraftServer server, ServerPlayer hero) {
				checkpoint(server, hero, StoryBeat.CAVE_BELLS);
			}

			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterBells(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickBells(server, hero);
			}
		});
		StoryDirector.handle(StoryBeat.CAVE_THIEF, new BeatHandler() {
			@Override
			public void died(MinecraftServer server, ServerPlayer hero) {
				// the thief is reset when the hero is back (see checkpoint)
			}

			@Override
			public void respawned(MinecraftServer server, ServerPlayer hero) {
				checkpoint(server, hero, StoryBeat.CAVE_THIEF);
			}

			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterThief(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickThief(server, hero);
			}
		});
		StoryDirector.handle(StoryBeat.CAVE_ESCAPE, new BeatHandler() {
			@Override
			public void died(MinecraftServer server, ServerPlayer hero) {
				diedInEscape(server);
			}

			@Override
			public void respawned(MinecraftServer server, ServerPlayer hero) {
				checkpoint(server, hero, StoryBeat.CAVE_ESCAPE);
			}

			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterEscape(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickEscape(server, hero);
			}
		});
		StoryDirector.handle(StoryBeat.RETURN_FRAGMENT, new BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enterReturn(server, hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				tickReturn(server, hero);
			}
		});
		StoryDirector.handle(StoryBeat.CHAPTER_1_DONE, new BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				beatTicks = 0;
				PugEntity chico = Prologue.chico(hero, false);
				if (chico != null) chico.stopLeading();
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				beatTicks++;
				if (beatTicks % 6000 == 3000 && StoryData.get(server).flag("ch1_outro") != 0) {
					StoryDirector.say(hero, "ch2_ready", false, "pip", "Whenever you're ready for the next fragment, give the Advent Calendar a tap!");
				}
				if (beatTicks != 120 || StoryData.get(server).flag("ch1_outro") != 0) return;
				StoryData.get(server).setFlag("ch1_outro", 1);
				PipEntity pip = pip(hero, false);
				if (pip != null) pip.cheer();
				StoryDirector.say(hero, "ch1_outro", false,
						"pip", "Look at that! The first point of the Star is shining again!",
						"pip", "And the calendar's magic is already stirring... it's sniffing out the next fragment.",
						"pip", "Somewhere high up and frozen solid... with something BIG and grumpy guarding it.",
						"chico", "*gulp* ...woof?",
						"pip", "Ha! Get some rest, big-folk. When you're ready to climb, tap the Advent Calendar!");
			}
		});
		StoryDirector.onReset(Chapter1::reset);

		// /mythica story testcave <x y z>: builds the story's cave there, facing east (for testing).
		net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, env) -> dispatcher.register(
				net.minecraft.commands.Commands.literal("mythica")
						.requires(net.minecraft.commands.Commands.hasPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS))
						.then(net.minecraft.commands.Commands.literal("story").then(net.minecraft.commands.Commands.literal("testcave")
								.then(net.minecraft.commands.Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
										.executes(ctx -> {
											MinecraftServer server = ctx.getSource().getServer();
											ServerLevel level = StoryDirector.world(server);
											BlockPos at = net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(ctx, "pos");
											BlockPos mouth = Prologue.surface(level, at.getX(), at.getZ());
											int floor = IceCave.pickFloor(level, mouth, Direction.EAST);
											StoryData data = StoryData.get(server);
											data.setLocation("cave", mouth);
											data.setFlag("cave_dir", Direction.EAST.get2DDataValue());
											data.setFlag("cave_floor", floor);
											data.setFlag("bell_order", 0);
											IceCave c = cave(server);
											long start = System.nanoTime();
											c.build(level);
											long ms = (System.nanoTime() - start) / 1_000_000;
											int bells = 0;
											for (BlockPos b : c.bellPos) if (level.getBlockState(b).is(Blocks.BELL)) bells++;
											int[] o = bellOrder(server);
											StringBuilder sb = new StringBuilder("cave mouth " + mouth.toShortString() + " floor " + floor + " tunnel " + c.tunnel
													+ " built in " + ms + "ms; bells=" + bells + " order=" + o[0] + o[1] + o[2]);
											for (int i = 0; i < 3; i++) sb.append(" bell").append(i).append("=").append(c.bellPos[i].toShortString());
											sb.append(" door=").append(c.at(c.tunnel + 33, 0, floor).toShortString());
											sb.append(" barricade=").append(c.at(c.tunnel + 19, 0, floor).toShortString());
											sb.append(" hallCenter=").append(BlockPos.containing(c.center(c.hall)).toShortString());
											sb.append(" mouthAir=").append(level.getBlockState(c.at(0, 0, mouth.getY())).isAir());
											sb.append(" vaultAir=").append(level.getBlockState(c.at(c.tunnel + 40, 0, floor + 1)).isAir());
											// Top-down map one block above the floor, and a side cut down the middle.
											sb.append("\nTOP (y=floor+1)\n");
											for (int b = -11; b <= 11; b++) {
												for (int a = -6; a <= c.tunnel + 47; a++) sb.append(mapChar(level, c.at(a, b, floor + 1)));
												sb.append('\n');
											}
											sb.append("SIDE (b=0)\n");
											for (int y = mouth.getY() + 8; y >= floor - 1; y--) {
												for (int a = -6; a <= c.tunnel + 47; a++) sb.append(mapChar(level, c.at(a, 0, y)));
												sb.append('\n');
											}
											String msg = sb.toString();
											ctx.getSource().sendSuccess(() -> Component.literal(msg), false);
											return 1;
										}))))));
	}

	// ================================================================== the cave

	/** The story's cave, if one has been placed. */
	private static @Nullable IceCave cave(MinecraftServer server) {
		StoryData data = StoryData.get(server);
		BlockPos mouth = data.location("cave");
		if (mouth == null) return null;
		Direction dir = Direction.from2DDataValue(data.flag("cave_dir"));
		int floor = data.flag("cave_floor");
		IceCave c = cave;
		if (c == null || !c.mouth.equals(mouth) || c.dir != dir || c.floorY != floor) {
			c = new IceCave(mouth, dir, floor);
			cave = c;
		}
		return c;
	}

	/**
	 * The cave, built. A new one is placed about 300 blocks ahead of the hero if there's none
	 * (or the old one is far away); {@code rebuild} rebuilds an existing one from scratch.
	 */
	private static IceCave ensureCave(MinecraftServer server, ServerPlayer hero, boolean rebuild) {
		ServerLevel level = StoryDirector.world(server);
		StoryData data = StoryData.get(server);
		IceCave c = cave(server);
		boolean far = c != null && hero.level() == level && Prologue.horizontalDistance(hero.position(), c.mouth) > 700;
		if (c == null || far) {
			BlockPos mouth = Prologue.chooseSite(level, hero, CAVE_DISTANCE);
			double dx = mouth.getX() - hero.getX(), dz = mouth.getZ() - hero.getZ();
			Direction dir = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
			int floor = IceCave.pickFloor(level, mouth, dir);
			data.setLocation("cave", mouth);
			data.setFlag("cave_dir", dir.get2DDataValue());
			data.setFlag("cave_floor", floor);
			data.setFlag("bell_order", 0);
			c = cave(server);
			rebuild = true;
		}
		if (rebuild && c != null) c.build(level);
		return c;
	}

	/** The bell order, as colour indexes: made up once per cave. */
	private static int[] bellOrder(MinecraftServer server) {
		StoryData data = StoryData.get(server);
		int code = data.flag("bell_order");
		if (code <= 0) {
			int[][] orders = {{0, 1, 2}, {0, 2, 1}, {1, 0, 2}, {1, 2, 0}, {2, 0, 1}, {2, 1, 0}};
			int[] pick = orders[StoryDirector.world(server).getRandom().nextInt(orders.length)];
			code = 1 + pick[0] * 9 + pick[1] * 3 + pick[2];
			data.setFlag("bell_order", code);
		}
		code -= 1;
		return new int[] {code / 9, code / 3 % 3, code % 3};
	}

	private static String rhyme(MinecraftServer server) {
		int[] o = bellOrder(server);
		return "First the " + IceCave.BELL_COLORS[o[0]] + ", then the " + IceCave.BELL_COLORS[o[1]] + ", "
				+ IceCave.BELL_COLORS[o[2]] + " rings last, or no door for thee!";
	}

	/** Puts the hero (and Pip and Chico) at a spot in the cave, facing in. */
	private static void place(ServerPlayer hero, Vec3 at, float yaw) {
		ServerLevel level = StoryDirector.world(hero.level().getServer());
		hero.teleportTo(level, at.x, at.y, at.z, Set.of(), yaw, 10f, true);
		Companions.gather(hero, at, yaw);
	}

	private static char mapChar(ServerLevel level, BlockPos p) {
		var s = level.getBlockState(p);
		if (s.isAir()) return '.';
		if (s.is(Blocks.BELL)) return 'B';
		if (s.is(Blocks.CHEST)) return 'C';
		if (s.is(ModBlocks.PRESENT)) return 'P';
		if (s.is(Blocks.SNOW)) return '_';
		if (s.is(Blocks.SOUL_LANTERN)) return 'L';
		if (s.is(Blocks.SEA_LANTERN)) return '*';
		if (s.is(Blocks.SPRUCE_SIGN)) return 'S';
		if (s.is(Blocks.BLUE_ICE)) return 'D';
		if (s.is(Blocks.PACKED_ICE)) return 'i';
		if (s.is(Blocks.SNOW_BLOCK)) return 's';
		if (s.is(Blocks.STONE)) return '#';
		return '%';
	}

	// ================================================================== CAVE_SCENT

	private static void enterScent(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		StoryData.get(server).setFlag("ch1_outro", 0);
		StoryData.get(server).setFlag("door_1", 0);
		removeGoblins(server, hero);
		takeFragments(hero);
		// A chapter retake: the calendar's first star point goes dark again.
		BlockPos calendar = StoryData.get(server).location("calendar");
		ServerLevel world = StoryDirector.world(server);
		if (calendar != null && world.isLoaded(calendar) && world.getBlockState(calendar).is(ModBlocks.ADVENT_CALENDAR)) {
			world.setBlock(calendar, world.getBlockState(calendar).setValue(com.mythica.block.AdventCalendarBlock.FRAGMENTS, 0),
					net.minecraft.world.level.block.Block.UPDATE_ALL);
		}
		ensureCave(server, hero, true);
		Prologue.companionPip(hero);
		Prologue.giveGear(hero);
		PugEntity chico = Prologue.chico(hero, true);
		if (chico != null) chico.sniff();
		StoryDirector.say(hero, "scent", false,
				"pip", "Okay, Chico. I picked this up at the crash: a splinter from the Star's crate. Smell that? That's Star magic!",
				"chico", "*sniff* ...*sniff sniff*... *SNIFF*... WOOF!",
				"pip", "He's got it! There's a fragment out there somewhere... after that nose!");
	}

	private static void tickScent(MinecraftServer server, ServerPlayer hero) {
		IceCave c = cave(server);
		ServerLevel level = StoryDirector.world(server);
		if (c == null || hero.level() != level) return;
		beatTicks++;
		if (beatTicks % 8 == 0) {
			// A faint frosty glimmer over the hill, so there's something to aim for.
			Vec3 top = Vec3.atCenterOf(c.at(6, 0, c.mouth.getY() + 8));
			level.sendParticles(hero, ParticleTypes.SNOWFLAKE, true, true, top.x, top.y, top.z, 6, 1.5, 2.5, 1.5, 0.02);
			level.sendParticles(hero, ParticleTypes.END_ROD, true, true, top.x, top.y + 2, top.z, 1, 1.0, 3.0, 1.0, 0.01);
		}
		if (beatTicks >= 60 && beatTicks % 40 == 0) {
			PugEntity chico = Prologue.chico(hero, true);
			if (chico != null && !chico.hasArrived()) chico.leadTo(c.at(-4, 0, c.mouth.getY()), hero);
		}
		if (Prologue.horizontalDistance(hero.position(), c.mouth) < 14) {
			PugEntity chico = Prologue.chico(hero, false);
			if (chico != null) chico.stopLeading();
			StoryDirector.advance(server);
		}
	}

	// ================================================================== CAVE_EXPLORE

	private static void enterExplore(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		wave = 0;
		waveDelay = 0;
		removeGoblins(server, hero);
		IceCave c = ensureCave(server, hero, jumped);
		if (jumped) place(hero, c.approach(), c.inwardYaw());
		PugEntity chico = Prologue.chico(hero, false);
		if (chico != null) chico.stopLeading();
		StoryDirector.say(hero, "cave_mouth", false,
				"pip", "A cave made of ice... and a sign. 'KEEP OUT. Goblins only. NO big-folk.'",
				"pip", "Frost Goblins! Sneaky little thieves. Keep your hotbar close, big-folk.",
				"chico", "*low growl*");
	}

	private static void tickExplore(MinecraftServer server, ServerPlayer hero) {
		IceCave c = cave(server);
		ServerLevel level = StoryDirector.world(server);
		if (c == null || hero.level() != level) return;
		beatTicks++;
		keepGoblinsIn(level, c);
		int alive = caveGoblins(level).size() + caveImps(level).size();

		if (wave == 0 && c.in(c.hall, hero.blockPosition())) {
			wave = 1;
			int t = c.tunnel;
			for (int[] o : new int[][] {{t + 15, -3}, {t + 15, 3}, {t + 14, 0}, {t + 12, -5}}) spawnGoblin(level, c.spot(o[0], o[1]), hero);
			level.playSound(null, hero.blockPosition(), ModSounds.GOBLIN_CACKLE, SoundSource.HOSTILE, 1.5F, 0.9F);
			StoryDirector.say(hero, "ambush", false,
					"goblin", "Hee hee hee! Big-folk in OUR cave!",
					"pip", "Here they come! Watch your pockets!");
		} else if (wave == 2 && waveDelay < 0 && c.in(c.hall, hero.blockPosition())) {
			// Back after dying in wave two: wave one stays beaten, wave two comes again.
			waveDelay = 30;
			level.playSound(null, hero.blockPosition(), ModSounds.GOBLIN_CACKLE, SoundSource.HOSTILE, 1.5F, 1.1F);
			StoryDirector.say(hero, "wave2_again", false,
					"pip", "They're back for round two! Get ready!");
		} else if (wave == 1 && alive == 0) {
			wave = 2;
			waveDelay = 50;
			StoryDirector.say(hero, "wave2", false,
					"pip", "Ha! Is that all of th...",
					"pip", "Nope! MORE of them! Look up!");
		} else if (wave == 2 && waveDelay > 0 && --waveDelay == 0) {
			int t = c.tunnel;
			// Two drop from the roof, two come running from the back.
			spawnGoblin(level, Vec3.atBottomCenterOf(c.at(t + 8, -2, c.floorY + 4)), hero);
			spawnGoblin(level, Vec3.atBottomCenterOf(c.at(t + 10, 2, c.floorY + 4)), hero);
			spawnGoblin(level, c.spot(t + 16, -1), hero);
			spawnGoblin(level, c.spot(t + 16, 1), hero);
			// ...and one of Krampus's Shadow Imps, popping out of the dark.
			com.mythica.entity.ShadowImpEntity imp = ModEntities.SHADOW_IMP.create(level, EntitySpawnReason.EVENT);
			if (imp != null) {
				Vec3 at = c.spot(t + 15, 0);
				imp.snapTo(at.x, at.y, at.z, 0f, 0f);
				imp.addTag(CAVE_TAG);
				imp.setPersistenceRequired();
				level.addFreshEntity(imp);
				imp.setTarget(hero);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.5, at.z, 25, 0.3, 0.5, 0.3, 0.03);
				level.playSound(null, at.x, at.y, at.z, ModSounds.IMP_POOF_IN, SoundSource.HOSTILE, 1.2F, 1.0F);
			}
			level.playSound(null, hero.blockPosition(), ModSounds.GOBLIN_CACKLE, SoundSource.HOSTILE, 1.5F, 1.1F);
		} else if (wave == 2 && waveDelay == 0 && alive == 0) {
			wave = 3;
			c.breakBarricade(level);
			Vec3 b = c.spot(c.tunnel + 19, 0);
			level.playSound(null, b.x, b.y, b.z, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 2.0F, 0.6F);
			level.sendParticles(ParticleTypes.SNOWFLAKE, b.x, b.y + 1.5, b.z, 40, 1.0, 1.0, 1.0, 0.1);
			StoryDirector.say(hero, "barricade", false,
					"pip", "Ha! That showed them!",
					"pip", "And look: their ice wall at the back cracked right open. Onward!");
		}
		if (c.in(c.bells, hero.blockPosition())) {
			c.breakBarricade(level);
			StoryDirector.advance(server);
		}
	}

	// ================================================================== CAVE_BELLS

	private static void enterBells(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		bellProgress = 0;
		wrongCooldown = 0;
		IceCave c = ensureCave(server, hero, jumped);
		ServerLevel level = StoryDirector.world(server);
		c.breakBarricade(level);
		if (jumped) {
			removeGoblins(server, hero);
			place(hero, c.spot(c.tunnel + 21, 0), c.inwardYaw());
		}
		StoryDirector.say(hero, "bells_intro", false,
				"pip", "Three bells... and a great big door of solid ice. There's goblin scribble scratched into it.",
				"pip", "It says: '" + rhyme(server) + "'",
				"pip", "Goblins and their silly rhymes. Ring them in that order, big-folk!");
	}

	private static void tickBells(MinecraftServer server, ServerPlayer hero) {
		beatTicks++;
		if (wrongCooldown > 0) wrongCooldown--;
		if (beatTicks % 1200 == 0) {
			StoryDirector.say(hero, "bells_hint", false, "pip", "The scribble said: '" + rhyme(server) + "' Right-click the bells!");
		}
	}

	/** A bell rang somewhere (from the mixin). */
	public static void onBellRung(ServerLevel level, BlockPos pos) {
		MinecraftServer server = level.getServer();
		if (level != StoryDirector.world(server) || StoryDirector.beat(server) != StoryBeat.CAVE_BELLS) return;
		IceCave c = cave(server);
		if (c == null) return;
		int idx = c.bellIndex(pos);
		if (idx < 0) return;
		ServerPlayer hero = StoryDirector.hero(server);
		int[] order = bellOrder(server);
		double x = pos.getX() + 0.5, y = pos.getY() + 1.2, z = pos.getZ() + 0.5;
		if (idx == order[bellProgress]) {
			bellProgress++;
			level.sendParticles(ParticleTypes.NOTE, x, y + 0.6, z, 1, 0, 0, 0, 0.6 + bellProgress * 0.2);
			level.sendParticles(ParticleTypes.END_ROD, x, y, z, 15, 0.3, 0.4, 0.3, 0.04);
			level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1.0F, 0.8F + bellProgress * 0.25F);
			if (bellProgress < 3) return;
			c.openDoor(level);
			Vec3 d = c.spot(c.tunnel + 33, 0);
			level.playSound(null, d.x, d.y + 1, d.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.5F, 0.7F);
			level.playSound(null, d.x, d.y + 1, d.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 2.0F, 1.0F);
			if (hero != null) {
				StoryDirector.say(hero, "door_open", false,
						"pip", "The door's melting! You did it!",
						"pip", "And I can feel it... the fragment's in there. I'm sure of it!");
			}
			StoryDirector.advance(server);
		} else {
			bellProgress = idx == order[0] ? 1 : 0;
			Vec3 d = c.spot(c.tunnel + 33, 0);
			level.playSound(null, d.x, d.y + 1, d.z, ModSounds.GOBLIN_CACKLE, SoundSource.HOSTILE, 1.2F, 0.7F);
			level.sendParticles(ParticleTypes.SMOKE, x, y, z, 10, 0.3, 0.3, 0.3, 0.02);
			if (hero != null && wrongCooldown == 0) {
				wrongCooldown = 100;
				StoryDirector.say(hero, "bells_wrong", false,
						"pip", "Nope, wrong one! Somebody's giggling behind that door...",
						"pip", "From the start: '" + rhyme(server) + "'");
			}
		}
	}

	// ================================================================== CAVE_THIEF

	private static void enterThief(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		thiefRunning = false;
		thiefCaught = false;
		thiefTired = false;
		missingFragment = 0;
		IceCave c = ensureCave(server, hero, jumped);
		ServerLevel level = StoryDirector.world(server);
		c.breakBarricade(level);
		c.openDoor(level);
		if (jumped) {
			removeGoblins(server, hero);
			place(hero, c.spot(c.tunnel + 34, 0), c.inwardYaw());
		}
		// Start clean: the fragment goes back to the thief (a jump or a reload mid-chase).
		removeThieves(server, hero);
		takeFragments(hero);
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(c.mouth).inflate(120),
				e -> e.getItem().is(ModItems.STAR_FRAGMENT))) {
			item.discard();
		}
		spawnThief(level, c);
		StoryDirector.say(hero, "thief_spotted", false,
				"pip", "There! THERE! The Star Fragment!",
				"pip", "...and a goblin is sitting on it. Of course he is. Easy now, big-folk...");
	}

	private static void spawnThief(ServerLevel level, IceCave c) {
		thiefRunning = false;
		FrostGoblinEntity thief = ModEntities.FROST_GOBLIN.create(level, EntitySpawnReason.EVENT);
		if (thief == null) return;
		Vec3 at = c.spot(c.tunnel + 44, 0);
		thief.snapTo(at.x, at.y, at.z, c.dir.getOpposite().toYRot(), 0f);
		thief.addTag(CAVE_TAG);
		thief.addTag(THIEF_TAG);
		thief.setPersistenceRequired();
		thief.setNoAi(true);
		thief.setGlowingTag(true);
		thief.setCustomName(Component.literal("Goblin Thief").withStyle(ChatFormatting.AQUA));
		thief.takeLoot();
		level.addFreshEntity(thief);
		thief.addLootForStory(new ItemStack(ModItems.STAR_FRAGMENT));
		thiefId = thief.getUUID();
		thiefLast = thief.position();
	}

	private static @Nullable FrostGoblinEntity thief(ServerLevel level) {
		if (thiefId == null) return null;
		Entity e = level.getEntity(thiefId);
		return e instanceof FrostGoblinEntity g ? g : null;
	}

	private static void tickThief(MinecraftServer server, ServerPlayer hero) {
		IceCave c = cave(server);
		ServerLevel level = StoryDirector.world(server);
		if (c == null || hero.level() != level) return;
		beatTicks++;

		if (!thiefCaught) {
			FrostGoblinEntity thief = thief(level);
			if (thief == null || !thief.isAlive()) {
				// Got him (his sack spills out where he fell).
				thiefCaught = true;
				level.playSound(null, thiefLast.x, thiefLast.y, thiefLast.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5F, 1.2F);
				StoryDirector.say(hero, "thief_caught", false,
						"pip", "GOT HIM! Ha!",
						"pip", "Quick, grab the fragment! And your things too!");
				return;
			}
			thiefLast = thief.position();
			if (beatTicks % 4 == 0) {
				level.sendParticles(ParticleTypes.END_ROD, thief.getX(), thief.getY() + 0.8, thief.getZ(), 2, 0.25, 0.3, 0.25, 0.01);
			}
			if (!thiefRunning) {
				thief.getLookControl().setLookAt(hero, 30, 30);
				if (thief.distanceTo(hero) < 8 || (c.in(c.vault, hero.blockPosition()) && beatTicks > 100)) {
					thiefRunning = true;
					thief.setNoAi(false);
					thief.giggle();
					boolean took = thief.steal(hero);
					StoryDirector.say(hero, "thief_run", false,
							"goblin", "Hee hee! Shiny star is MINE! And this too!",
							"pip", took ? "HEY! He swiped your stuff as well! Catch him!" : "HEY! Get back here! Catch him!");
				}
				return;
			}
			// Keep the chase underground: no slipping up the tunnel and out into the snow.
			if (thief.getY() > c.floorY + 4.5 || !c.inside(thief.blockPosition())) {
				Vec3 back = hero.distanceToSqr(c.center(c.vault)) > hero.distanceToSqr(c.center(c.hall)) ? c.center(c.vault) : c.center(c.hall);
				thief.snapTo(back.x, back.y, back.z, thief.getYRot(), 0f);
				thief.getNavigation().stop();
				level.sendParticles(ParticleTypes.SNOWFLAKE, back.x, back.y + 0.5, back.z, 20, 0.4, 0.4, 0.4, 0.05);
			}
			if (!thiefTired && beatTicks > 1500) {
				thiefTired = true;
				thief.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20 * 120, 2));
				StoryDirector.say(hero, "thief_tired", false, "pip", "He's getting tired! Now's your chance!");
			}
			return;
		}

		// Caught: the fragment glows on the floor until it's picked up.
		if (hasFragment(hero)) {
			StoryDirector.advance(server);
			return;
		}
		List<ItemEntity> onFloor = level.getEntitiesOfClass(ItemEntity.class, new AABB(BlockPos.containing(thiefLast)).inflate(48),
				e -> e.getItem().is(ModItems.STAR_FRAGMENT));
		for (ItemEntity item : onFloor) {
			if (!item.hasGlowingTag()) {
				item.setGlowingTag(true);
				item.setUnlimitedLifetime();
			}
			if (beatTicks % 5 == 0) level.sendParticles(ParticleTypes.END_ROD, item.getX(), item.getY() + 0.4, item.getZ(), 1, 0.15, 0.2, 0.15, 0.01);
		}
		missingFragment = onFloor.isEmpty() ? missingFragment + 1 : 0;
		if (missingFragment > 100) giveFragment(hero);   // lost somehow: Pip "finds" it
	}

	// ================================================================== CAVE_ESCAPE

	private static void enterEscape(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		escapeTick = 0;
		collapsedAt = -1;
		outsideTicks = 0;
		wasInside = false;
		noFragmentNagAt = 0;
		removeShadow();
		IceCave c = ensureCave(server, hero, jumped);
		ServerLevel level = StoryDirector.world(server);
		c.breakBarricade(level);
		c.openDoor(level);
		if (jumped) place(hero, c.spot(c.tunnel + 40, 0), c.inwardYaw());
		if (!hasFragment(hero)) giveFragment(hero);
		removeGoblins(server, hero);
		cameo = hero.level() == level && c.inside(hero.blockPosition());
	}

	private static void tickEscape(MinecraftServer server, ServerPlayer hero) {
		IceCave c = cave(server);
		ServerLevel level = StoryDirector.world(server);
		if (c == null || hero.level() != level) return;
		escapeTick++;
		int t = escapeTick;

		if (t == 20) {
			PipEntity pip = pip(hero, false);
			if (pip != null) pip.cheer();
			StoryDirector.say(hero, "fragment_got", false,
					"pip", "It's warm... and it's humming! One fragment down, four to go!");
		}
		if (cameo) {
			if (t == 70) {
				// The lights die...
				hero.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 160, 0));
				level.playSound(null, hero.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 2.0F, 0.4F);
				level.playSound(null, hero.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 1.5F, 0.6F);
			}
			if (t == 80) spawnShadow(level, c, hero);
			KrampusEntity k = shadow;
			if (k != null && t > 80 && t <= 150) {
				float f = Math.min(1f, (t - 80) / 60f);
				Vec3 p = shadowFrom.lerp(shadowTo, f);
				Vec3 step = shadowTo.subtract(shadowFrom);
				float yaw = (float) (Mth.atan2(-step.x, step.z) * Mth.RAD_TO_DEG);
				k.snapTo(p.x, p.y, p.z, yaw, 0f);
				k.setYHeadRot(yaw);
				if (t % 4 == 0) level.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y + 0.3, p.z, 2, 0.4, 0.1, 0.4, 0.01);
			}
			if (t == 88) {
				level.playSound(null, hero.blockPosition(), SoundEvents.WITCH_CELEBRATE, SoundSource.HOSTILE, 2.0F, 0.45F);
				level.playSound(null, hero.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 1.5F, 0.5F);
			}
			if (t == 100) {
				StoryDirector.say(hero, "krampus_laugh", false,
						"krampus", "Hohoho... how sweet. The little ones found a sparkle.",
						"krampus", "Keep your little sparkle...",
						"krampus", "I have FOUR more.");
			}
			if (t == 112) level.playSound(null, hero.blockPosition(), SoundEvents.WITCH_CELEBRATE, SoundSource.HOSTILE, 2.0F, 0.4F);
			if (t == 152) {
				if (k != null) {
					level.sendParticles(ParticleTypes.LARGE_SMOKE, k.getX(), k.getY() + 1.5, k.getZ(), 60, 0.6, 1.2, 0.6, 0.04);
					level.sendParticles(ParticleTypes.SOUL, k.getX(), k.getY() + 1.5, k.getZ(), 20, 0.6, 1.2, 0.6, 0.04);
					level.playSound(null, k.blockPosition(), ModSounds.IMP_POOF_OUT, SoundSource.HOSTILE, 1.5F, 0.5F);
				}
				removeShadow();
			}
		}
		int quakeStart = cameo ? 170 : 40;
		if (t == quakeStart) {
			StoryDirector.say(hero, "run", false,
					"pip", "W-what's that rumbling?!",
					"pip", "The whole cave is coming down! RUN, big-folk! Back the way we came!");
		}
		if (t < quakeStart || collapsedAt >= 0) {
			if (collapsedAt >= 0 && t - collapsedAt == 60) StoryDirector.advance(server);
			return;
		}

		// The cave shakes: rumbles, and snow showering down around the hero.
		boolean in = c.inside(hero.blockPosition());
		if (in && t % 20 == 0) {
			level.playSound(null, hero.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.AMBIENT, 0.5F, 0.4F);
			level.playSound(null, hero.blockPosition(), SoundEvents.SNOW_BREAK, SoundSource.AMBIENT, 1.5F, 0.6F);
			level.sendParticles(ParticleTypes.SNOWFLAKE, hero.getX(), hero.getY() + 3, hero.getZ(), 40, 3, 0.5, 3, 0.02);
			var r = level.getRandom();
			BlockPos drop = hero.blockPosition().offset(r.nextInt(7) - 3, 0, r.nextInt(7) - 3);
			while (c.inside(drop.above()) && drop.getY() < hero.getBlockY() + 6) drop = drop.above();
			if (level.getBlockState(drop).isAir() && c.inside(drop)) {
				// A thin layer: it lands as a dusting, never a wall in the way out.
				FallingBlockEntity snow = FallingBlockEntity.fall(level, drop, Blocks.SNOW.defaultBlockState());
				snow.disableDrop();
			}
		}
		if (in) wasInside = true;
		outsideTicks = in ? 0 : outsideTicks + 1;
		if (outsideTicks >= 10 && wasInside) {
			if (hasFragment(hero)) {
				collapse(level, c, hero);
			} else if (t >= noFragmentNagAt) {
				noFragmentNagAt = t + 300;
				StoryDirector.say(hero, "no_fragment", false,
						"pip", "Wait, the Star Fragment! It's still in there! Go back for it, quick!");
			}
		}
	}

	private static void spawnShadow(ServerLevel level, IceCave c, ServerPlayer hero) {
		// Across the far end of whichever room the hero is in (or the vault).
		IceCave.Room room = c.in(c.hall, hero.blockPosition()) ? c.hall : c.in(c.bells, hero.blockPosition()) ? c.bells : c.vault;
		int ha = c.localA(hero.blockPosition());
		// Rooms are rough ovals now, so stay a little in from the ends and sides.
		int a = ha - room.a0() > room.a1() - ha ? room.a0() + 2 : room.a1() - 2;
		shadowFrom = c.spot(a, -3);
		shadowTo = c.spot(a, 3);
		KrampusEntity k = ModEntities.KRAMPUS.create(level, EntitySpawnReason.EVENT);
		if (k == null) return;
		k.setCameo();
		k.addTag(CAVE_TAG);
		k.snapTo(shadowFrom.x, shadowFrom.y, shadowFrom.z, 0f, 0f);
		level.addFreshEntity(k);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, shadowFrom.x, shadowFrom.y + 1.5, shadowFrom.z, 40, 0.5, 1.2, 0.5, 0.03);
		shadow = k;
	}

	private static void collapse(ServerLevel level, IceCave c, ServerPlayer hero) {
		collapsedAt = escapeTick;
		// Pip and Chico out first!
		PipEntity pip = pip(hero, false);
		if (pip != null && c.inside(pip.blockPosition())) pip.snapTo(hero.getX() + 1, hero.getY(), hero.getZ(), hero.getYRot(), 0f);
		PugEntity chico = Prologue.chico(hero, false);
		if (chico != null && c.inside(chico.blockPosition())) chico.snapTo(hero.getX() - 1, hero.getY(), hero.getZ(), hero.getYRot(), 0f);
		removeGoblins(level.getServer(), hero);

		c.collapseMouth(level);
		Vec3 m = Vec3.atCenterOf(c.at(2, 0, c.mouth.getY() + 1));
		level.playSound(null, m.x, m.y, m.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 2.0F, 0.5F);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.SNOW_BREAK, SoundSource.BLOCKS, 3.0F, 0.5F);
		level.playSound(null, m.x, m.y, m.z, SoundEvents.POWDER_SNOW_BREAK, SoundSource.BLOCKS, 3.0F, 0.6F);
		level.sendParticles(ParticleTypes.CLOUD, m.x, m.y, m.z, 80, 2.0, 1.5, 2.0, 0.08);
		level.sendParticles(ParticleTypes.SNOWFLAKE, m.x, m.y + 1, m.z, 120, 2.5, 2.0, 2.5, 0.1);
		StoryDirector.say(hero, "collapsed", false,
				"pip", "WHOA! ...That was TOO close.",
				"chico", "*whimper*",
				"pip", "Krampus knows we're coming now. Let's get that fragment home to the calendar, quick!");
	}

	// ================================================================== RETURN_FRAGMENT

	private static void enterReturn(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		removeShadow();
		if (jumped && !hasFragment(hero)) giveFragment(hero);
		ensureCalendar(server, hero);
	}

	/** Makes sure the hero can put the fragment somewhere: a standing calendar, or one in hand. */
	static void ensureCalendar(MinecraftServer server, ServerPlayer hero) {
		BlockPos calendar = StoryData.get(server).location("calendar");
		boolean calendarStanding = calendar != null && StoryDirector.world(server).getBlockState(calendar).is(ModBlocks.ADVENT_CALENDAR);
		if (!calendarStanding && !hero.getInventory().contains(s -> s.is(ModBlocks.ADVENT_CALENDAR.asItem()))) {
			hero.getInventory().add(new ItemStack(ModBlocks.ADVENT_CALENDAR));
			hero.sendSystemMessage(Component.literal("✦ Pip hands you the Advent Calendar.").withStyle(ChatFormatting.GOLD));
		}
	}

	private static void tickReturn(MinecraftServer server, ServerPlayer hero) {
		beatTicks++;
		tickBringHome(server, hero, beatTicks);
	}

	/** Bringing a fragment home: Chico leads the way back to the calendar, Pip reminds now and then. */
	static void tickBringHome(MinecraftServer server, ServerPlayer hero, int ticks) {
		ServerLevel level = StoryDirector.world(server);
		BlockPos calendar = StoryData.get(server).location("calendar");
		boolean standing = calendar != null && level.getBlockState(calendar).is(ModBlocks.ADVENT_CALENDAR);
		if (standing && hero.level() == level && ticks % 40 == 0) {
			PugEntity chico = Prologue.chico(hero, false);
			double dist = Prologue.horizontalDistance(hero.position(), calendar);
			if (chico != null) {
				if (dist > 40 && !chico.isLeading()) chico.leadTo(calendar, hero);
				if (dist < 10 && chico.isLeading()) chico.stopLeading();
			}
		}
		if (ticks % 1200 == 600) {
			StoryDirector.say(hero, "return_hint", false, "pip", standing
					? "Back at camp! Right-click the Advent Calendar with the Star Fragment."
					: "Put the Advent Calendar down here at the North Pole, then right-click it with the fragment!");
		}
	}

	/** Sets how many star points the story's calendar shows (a chapter retake turns its point dark again). */
	static void setCalendarFragments(MinecraftServer server, int fragments) {
		BlockPos calendar = StoryData.get(server).location("calendar");
		ServerLevel world = StoryDirector.world(server);
		if (calendar != null && world.isLoaded(calendar) && world.getBlockState(calendar).is(ModBlocks.ADVENT_CALENDAR)
				&& world.getBlockState(calendar).getValue(com.mythica.block.AdventCalendarBlock.FRAGMENTS) > fragments) {
			world.setBlock(calendar, world.getBlockState(calendar).setValue(com.mythica.block.AdventCalendarBlock.FRAGMENTS, fragments),
					net.minecraft.world.level.block.Block.UPDATE_ALL);
		}
	}

	/**
	 * Whether the calendar takes a fragment now: only while bringing a chapter's fragment home,
	 * and only into the next empty star point (Chapter 1 fills the first).
	 */
	public static boolean calendarWantsFragment(ServerLevel level, int fragments) {
		MinecraftServer server = level.getServer();
		if (!com.mythica.northpole.NorthPole.is(level)) return false;
		StoryBeat beat = StoryDirector.beat(server);
		return (beat == StoryBeat.RETURN_FRAGMENT && fragments == 0) || (beat == StoryBeat.PEAK_RETURN && fragments == 1)
				|| (beat == StoryBeat.HOLLOW_RETURN && fragments == 2);
	}

	/** A Star Fragment went into a calendar: that day's door opens with a gift (once per door). */
	public static void onFragmentInserted(ServerLevel level, BlockPos pos, ServerPlayer player, int fragments) {
		MinecraftServer server = level.getServer();
		StoryData.get(server).setLocation("calendar", pos);
		boolean opened = StoryData.get(server).flag("door_" + fragments) != 0;
		StoryData.get(server).setFlag("door_" + fragments, 1);
		if (!opened) giveDoorGift(level, pos, player, fragments);
		StoryBeat beat = StoryDirector.beat(server);
		if (beat == StoryBeat.RETURN_FRAGMENT || beat == StoryBeat.PEAK_RETURN || beat == StoryBeat.HOLLOW_RETURN) {
			PipEntity pip = pip(player, false);
			if (pip != null) pip.cheer();
			StoryDirector.setBeat(server, beat == StoryBeat.RETURN_FRAGMENT ? StoryBeat.CHAPTER_1_DONE
					: beat == StoryBeat.PEAK_RETURN ? StoryBeat.CHAPTER_2_DONE : StoryBeat.CHAPTER_3_DONE, false);
		}
	}

	private static void giveDoorGift(ServerLevel level, BlockPos pos, ServerPlayer player, int fragments) {
		ItemStack[] gift = switch (fragments) {
			case 1 -> new ItemStack[] {new ItemStack(ModBlocks.PRESENT, 3), new ItemStack(Items.GOLDEN_APPLE, 2), new ItemStack(Items.COOKIE, 16)};
			case 2 -> new ItemStack[] {new ItemStack(ModBlocks.PRESENT, 3), new ItemStack(Items.DIAMOND, 3), new ItemStack(Items.PUMPKIN_PIE, 8)};
			case 3 -> new ItemStack[] {new ItemStack(ModBlocks.PRESENT, 4), new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 1)};
			case 4 -> new ItemStack[] {new ItemStack(ModBlocks.PRESENT, 4), new ItemStack(Items.TOTEM_OF_UNDYING, 1)};
			default -> new ItemStack[] {new ItemStack(ModBlocks.PRESENT, 8), new ItemStack(Items.NETHER_STAR, 1)};
		};
		for (ItemStack stack : gift) {
			ItemEntity item = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, stack);
			item.setDeltaMovement(level.getRandom().nextGaussian() * 0.05, 0.25, level.getRandom().nextGaussian() * 0.05);
			level.addFreshEntity(item);
		}
		level.sendParticles(ParticleTypes.FIREWORK, pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, 40, 0.4, 0.4, 0.4, 0.15);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 15, 0.5, 0.4, 0.5, 0.0);
		level.playSound(null, pos, SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.BLOCKS, 1.0F, 1.0F);
		player.sendSystemMessage(Component.literal("✦ Door " + fragments + " of the Advent Calendar swings open!").withStyle(ChatFormatting.GOLD));
	}

	// ================================================================== dying in the cave

	/**
	 * Died mid-ambush: the goblins scatter (dropping what they stole). Only the wave they died in
	 * starts over: a beaten first wave stays beaten.
	 */
	private static void diedInHall(MinecraftServer server) {
		if (wave >= 3) return;
		StoryWorld.purge(server, CAVE_TAG);
		discardImps(server);
		for (ServerLevel level : server.getAllLevels()) {
			for (FrostGoblinEntity g : level.getEntities(EntityTypeTest.forClass(FrostGoblinEntity.class), g -> g.entityTags().contains(CAVE_TAG))) {
				for (ItemStack stack : g.takeLoot()) {
					ItemEntity item = new ItemEntity(level, g.getX(), g.getY() + 0.3, g.getZ(), stack);
					item.setUnlimitedLifetime();
					level.addFreshEntity(item);
				}
				g.discard();
			}
		}
		if (wave == 2) {
			waveDelay = -1;   // wave two comes back when the hero walks into the hall again
		} else {
			wave = 0;
			waveDelay = 0;
		}
	}

	/** Died during the escape: no Krampus encore, and the cave holds until they've fetched their things. */
	private static void diedInEscape(MinecraftServer server) {
		removeShadow();
		cameo = false;
		wasInside = false;
		escapeTick = Math.max(escapeTick, 40);
	}

	/**
	 * Back from the dead during a cave beat: the hero wakes at the cave mouth with Pip and Chico,
	 * and has to go back in for their gravestone. An unfinished chase starts over.
	 */
	private static void checkpoint(MinecraftServer server, ServerPlayer hero, StoryBeat beat) {
		IceCave c = cave(server);
		if (c == null) return;
		ServerLevel level = StoryDirector.world(server);
		place(hero, c.approach(), c.inwardYaw());
		hero.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
		if (beat == StoryBeat.CAVE_THIEF && !thiefCaught) {
			removeThieves(server, hero);
			spawnThief(level, c);
		}
		String where = beat == StoryBeat.CAVE_ESCAPE
				? "Your things are in your gravestone in there, and the fragment too! Grab them before the whole cave comes down!"
				: "Your things are waiting by your gravestone, down where you fell. Let's go get them!";
		StoryDirector.say(hero, "checkpoint", false,
				"pip", "Big-folk! You're okay! Chico and I dragged you all the way out here.",
				"chico", "*worried whine* ...*lick*",
				"pip", where);
	}

	// ================================================================== helpers

	static boolean hasFragment(ServerPlayer hero) {
		return hero.getInventory().contains(s -> s.is(ModItems.STAR_FRAGMENT));
	}

	/** Takes any Star Fragments off the hero (the chapter's fragment is about to be won again). */
	static void takeFragments(ServerPlayer hero) {
		var inv = hero.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			if (inv.getItem(i).is(ModItems.STAR_FRAGMENT)) inv.setItem(i, ItemStack.EMPTY);
		}
	}

	private static void giveFragment(ServerPlayer hero) {
		ItemStack fragment = new ItemStack(ModItems.STAR_FRAGMENT);
		if (!hero.getInventory().add(fragment)) {
			hero.level().addFreshEntity(new ItemEntity(hero.level(), hero.getX(), hero.getY() + 0.5, hero.getZ(), fragment));
		}
		hero.sendSystemMessage(Component.literal("✦ You have the Star Fragment!").withStyle(ChatFormatting.GOLD));
	}

	/** The story's Pip, as the hero's companion (spawned if {@code summon} and there's none). */
	private static @Nullable PipEntity pip(ServerPlayer hero, boolean summon) {
		List<? extends PipEntity> pips = hero.level().getEntities(EntityTypeTest.forClass(PipEntity.class),
				p -> p.isAlive() && p.entityTags().contains(Prologue.TAG));
		if (!pips.isEmpty()) return pips.getFirst();
		return summon ? Prologue.companionPip(hero) : null;
	}

	private static void spawnGoblin(ServerLevel level, Vec3 at, ServerPlayer hero) {
		FrostGoblinEntity g = ModEntities.FROST_GOBLIN.create(level, EntitySpawnReason.EVENT);
		if (g == null) return;
		g.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360f, 0f);
		g.addTag(CAVE_TAG);
		g.setPersistenceRequired();
		level.addFreshEntity(g);
		g.setTarget(hero);
		level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y + 0.5, at.z, 20, 0.3, 0.4, 0.3, 0.05);
		level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.3, at.z, 6, 0.3, 0.2, 0.3, 0.02);
	}

	private static List<? extends com.mythica.entity.ShadowImpEntity> caveImps(ServerLevel level) {
		return level.getEntities(EntityTypeTest.forClass(com.mythica.entity.ShadowImpEntity.class), e -> e.isAlive() && e.entityTags().contains(CAVE_TAG));
	}

	private static void discardImps(MinecraftServer server) {
		for (ServerLevel level : server.getAllLevels()) {
			for (var imp : level.getEntities(EntityTypeTest.forClass(com.mythica.entity.ShadowImpEntity.class), e -> e.entityTags().contains(CAVE_TAG))) imp.discard();
		}
	}

	private static List<? extends FrostGoblinEntity> caveGoblins(ServerLevel level) {
		return level.getEntities(EntityTypeTest.forClass(FrostGoblinEntity.class), g -> g.isAlive() && g.entityTags().contains(CAVE_TAG));
	}

	/** Goblins fleeing with loot don't get to leave the cave: back to the hall with them. */
	private static void keepGoblinsIn(ServerLevel level, IceCave c) {
		for (FrostGoblinEntity g : caveGoblins(level)) {
			if (g.getY() > c.floorY + 4.5 || !c.inside(g.blockPosition())) {
				Vec3 back = c.center(c.hall);
				g.snapTo(back.x, back.y, back.z, g.getYRot(), 0f);
				g.getNavigation().stop();
			}
		}
	}

	/** Tidies the story's goblins away, handing anything they stole back to the hero. */
	static void removeStoryGoblins(MinecraftServer server, @Nullable ServerPlayer hero) {
		removeGoblins(server, hero);
	}

	private static void removeGoblins(MinecraftServer server, @Nullable ServerPlayer hero) {
		StoryWorld.purge(server, CAVE_TAG);
		discardImps(server);
		for (ServerLevel level : server.getAllLevels()) {
			for (FrostGoblinEntity g : level.getEntities(EntityTypeTest.forClass(FrostGoblinEntity.class), g -> g.entityTags().contains(CAVE_TAG))) {
				for (ItemStack stack : g.takeLoot()) {
					if (stack.is(ModItems.STAR_FRAGMENT)) continue;
					if (hero != null && !hero.getInventory().add(stack)) {
						hero.level().addFreshEntity(new ItemEntity(hero.level(), hero.getX(), hero.getY() + 0.5, hero.getZ(), stack));
					}
				}
				g.discard();
			}
		}
	}

	private static void removeThieves(MinecraftServer server, ServerPlayer hero) {
		removeGoblins(server, hero);
		thiefId = null;
	}

	private static void removeShadow() {
		if (shadow != null) shadow.discard();
		shadow = null;
	}

	private static void reset(MinecraftServer server) {
		removeShadow();
		removeGoblins(server, StoryDirector.hero(server));
		for (ServerLevel level : server.getAllLevels()) {
			for (KrampusEntity k : level.getEntities(EntityTypeTest.forClass(KrampusEntity.class), KrampusEntity::isCameo)) k.discard();
		}
		thiefId = null;
		wave = 0;
		bellProgress = 0;
		collapsedAt = -1;
		StoryData.get(server).setFlag("ch1_outro", 0);
	}
}
