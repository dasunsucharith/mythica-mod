package com.mythica.story;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.mythica.ModItems;
import com.mythica.entity.ElfEntity;
import com.mythica.entity.KramplingEntity;
import com.mythica.entity.KrampusEntity;
import com.mythica.entity.ModEntities;
import com.mythica.entity.NutcrackerEntity;
import com.mythica.northpole.worldgen.IceFortress;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

/**
 * The Finale's second half: the fight with Krampus on the bell-tower roof, and what's left of
 * him afterwards.
 *
 * <ol>
 * <li>KRAMPUS_BELL: three great bells feed him. While any stands he takes a quarter damage.
 * Hit a bell three times and it shatters: he reels (stunned) and loses a sixth of his health.</li>
 * <li>KRAMPUS_SACK: bells gone, he leaps onto his pillar, blacks out the sky and empties his
 * sack: three waves of goblins and Shadow Imps, and he can't be touched. The lamp posts can be
 * lit (Wick hands over his flint and steel) and imps near a lit lamp burn. Waves done, he drops
 * back down; once he's under a third of his health, on to...</li>
 * <li>KRAMPUS_CROWN: he burns the stolen Star magic: telegraphed ice spikes and blackouts. The
 * four Star points already brought home each shield the hero from one hit.</li>
 * <li>KRAMPUS_DEFEATED: at his last scrap of health the stolen magic turns on him and he
 * shrinks into the Krampling. The last Star Fragment drops from his crown.</li>
 * </ol>
 * Falling off the roof isn't fatal: Juniper swoops in and drops you back on top.
 */
public final class FinaleBoss {
	static final String KRAMPUS_TAG = "mythica_fin_krampus";
	static final String WAVE_TAG = "mythica_fin_wave";
	public static final String KRAMPLING_TAG = "mythica_krampling";
	private static final int BELL_HITS = 3;
	private static final int WAVES = 3;
	private static final int SHIELDS = 4;

	private static int beatTicks;
	private static final int[] bellCooldown = new int[3];
	private static int waveGap = -1;
	private static int spikeT;
	private static final List<BlockPos> spikeMarks = new ArrayList<>();
	private static final List<long[]> spikeBlocks = new ArrayList<>();
	private static boolean bypass;
	private static int defeatT = -1;

	private FinaleBoss() {
	}

	private static StoryDirector.BeatHandler fight(java.util.function.BiConsumer<ServerPlayer, Boolean> enter) {
		return new StoryDirector.BeatHandler() {
			@Override
			public void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
				enter.accept(hero, jumped);
			}

			@Override
			public void tick(MinecraftServer server, ServerPlayer hero) {
				if (StoryDirector.beat(server) == StoryBeat.KRAMPUS_DEFEATED) tickDefeated(server, hero);
				else tickFight(server, hero);
			}

			@Override
			public void respawned(MinecraftServer server, ServerPlayer hero) {
				backOnRoof(server, hero, true);
			}
		};
	}

	public static void register() {
		StoryDirector.handle(StoryBeat.KRAMPUS_BELL, fight((hero, jumped) -> enterBells(hero.level().getServer(), hero, jumped)));
		StoryDirector.handle(StoryBeat.KRAMPUS_SACK, fight((hero, jumped) -> enterSack(hero.level().getServer(), hero, jumped)));
		StoryDirector.handle(StoryBeat.KRAMPUS_CROWN, fight((hero, jumped) -> enterCrown(hero.level().getServer(), hero, jumped)));
		StoryDirector.handle(StoryBeat.KRAMPUS_DEFEATED, fight((hero, jumped) -> enterDefeated(hero.level().getServer(), hero, jumped)));
		StoryDirector.onReset(FinaleBoss::cleanUp);

		KrampusEntity.STORY_FIGHT = new KrampusEntity.StoryFight() {
			@Override
			public float damage(KrampusEntity krampus, DamageSource source, float amount) {
				return filterDamage(krampus, source, amount);
			}

			@Override
			public void beaten(KrampusEntity krampus) {
				MinecraftServer server = ((ServerLevel) krampus.level()).getServer();
				StoryBeat beat = StoryDirector.beat(server);
				if (beat == StoryBeat.KRAMPUS_BELL || beat == StoryBeat.KRAMPUS_SACK || beat == StoryBeat.KRAMPUS_CROWN) {
					StoryDirector.setBeat(server, StoryBeat.KRAMPUS_DEFEATED, false);
				}
			}
		};

		// hitting (or ringing) a great bell
		AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
			if (world instanceof ServerLevel level && player instanceof ServerPlayer sp) {
				int i = bellAt(level, pos);
				if (i >= 0) {
					bellHit(level.getServer(), sp, i);
					return InteractionResult.SUCCESS;
				}
			}
			return InteractionResult.PASS;
		});
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (world instanceof ServerLevel level && player instanceof ServerPlayer sp) {
				int i = bellAt(level, hit.getBlockPos());
				if (i >= 0) {
					bellHit(level.getServer(), sp, i);
					return InteractionResult.SUCCESS;
				}
			}
			return InteractionResult.PASS;
		});

		// the Star points shield the hero in the last phase
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (!(entity instanceof ServerPlayer sp)) return true;
			MinecraftServer server = sp.level().getServer();
			if (StoryDirector.beat(server) != StoryBeat.KRAMPUS_CROWN || sp != StoryDirector.hero(server)) return true;
			StoryData data = StoryData.get(server);
			int left = data.flag("fin_shields");
			if (left <= 0 || amount < 2 || source.getEntity() == sp) return true;
			data.setFlag("fin_shields", left - 1);
			ServerLevel level = sp.level();
			level.sendParticles(ParticleTypes.END_ROD, sp.getX(), sp.getY() + 1, sp.getZ(), 30, 0.5, 0.7, 0.5, 0.15);
			level.playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 2.0F, 1.4F);
			level.playSound(null, sp.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 1.0F, 1.2F);
			sp.sendOverlayMessage(Component.literal("✦ A Star point shields you! (" + (left - 1) + " left)").withStyle(ChatFormatting.GOLD));
			return false;
		});
	}

	// ================================================================== bits and pieces

	static @Nullable KrampusEntity krampus(MinecraftServer server) {
		ServerLevel level = StoryDirector.world(server);
		List<? extends KrampusEntity> list = level.getEntities(EntityTypeTest.forClass(KrampusEntity.class),
				k -> k.isAlive() && k.entityTags().contains(KRAMPUS_TAG));
		return list.isEmpty() ? null : list.getFirst();
	}

	private static int bellAt(ServerLevel level, BlockPos pos) {
		MinecraftServer server = level.getServer();
		if (level != StoryDirector.world(server) || StoryDirector.beat(server) != StoryBeat.KRAMPUS_BELL) return -1;
		IceFortress f = Finale.fortressIfBuilt(server);
		if (f == null) return -1;
		List<BlockPos> bells = f.bells();
		for (int i = 0; i < bells.size(); i++) {
			if (bells.get(i).equals(pos) || bells.get(i).below().equals(pos)) {
				return StoryData.get(server).flag("fin_bell" + i) < BELL_HITS ? i : -1;
			}
		}
		return -1;
	}

	static int bellsLeft(MinecraftServer server) {
		int n = 0;
		for (int i = 0; i < 3; i++) if (StoryData.get(server).flag("fin_bell" + i) < BELL_HITS) n++;
		return n;
	}

	private static float filterDamage(KrampusEntity k, DamageSource source, float amount) {
		if (bypass) return amount;
		MinecraftServer server = ((ServerLevel) k.level()).getServer();
		ServerPlayer hero = StoryDirector.hero(server);
		return switch (StoryDirector.beat(server)) {
			case KRAMPUS_BELL -> {
				if (hero != null) hero.sendOverlayMessage(Component.literal("The bells shield him! Smash the bells!").withStyle(ChatFormatting.RED));
				yield amount * 0.25f;
			}
			case KRAMPUS_SACK -> {
				if (StoryData.get(server).flag("fin_wave") <= WAVES) {
					if (hero != null) hero.sendOverlayMessage(Component.literal("He's out of reach! Beat his goblins and imps first.").withStyle(ChatFormatting.RED));
					yield 0;
				}
				yield amount;
			}
			case KRAMPUS_CROWN -> amount;
			default -> 0;
		};
	}

	/** Puts everyone where they belong for a fight phase (and builds it all, after a jump). */
	private static IceFortress setUp(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		ServerLevel level = StoryDirector.world(server);
		IceFortress f = Finale.fortress(server, hero);
		if (jumped) {
			Finale.jumpSetup(server, hero, f, f.roofMiddle());
			StoryData data = StoryData.get(server);
			for (int i = 0; i < 6; i++) data.setFlag("fin_cage" + i, 1);
			Finale.spawnCompanionsForJump(server, hero, f);
		}
		Finale.night(server);
		// Wick, Tinker and Pip keep out of it by the top of the stair
		Vec3 safe = safeSpot(f);
		int n = 0;
		for (int i : new int[] {Finale.WICK, Finale.TINKER}) {
			ElfEntity e = Finale.elf(level, i);
			if (e == null) continue;
			e.getNavigation().stop();
			e.snapTo(safe.x + (n++ * 1.4 - 0.7), safe.y, safe.z, 0f, 0f);
			e.setNoAi(true);
		}
		var pip = Finale.pip(hero);
		if (pip != null) pip.snapTo(safe.x, safe.y, safe.z + 1.2, 0f, 0f);
		if (krampus(server) == null) {
			KrampusEntity kr = ModEntities.KRAMPUS.create(level, EntitySpawnReason.EVENT);
			if (kr != null) {
				Vec3 at = f.krampusSpot();
				Vec3 toMid = f.roofMiddle().subtract(at);
				kr.snapTo(at.x, at.y, at.z, (float) (Mth.atan2(-toMid.x, toMid.z) * Mth.RAD_TO_DEG), 0f);
				kr.setStory();
				kr.addTag(Finale.TAG);
				kr.addTag(KRAMPUS_TAG);
				level.addFreshEntity(kr);
			}
		}
		for (Mob m : Finale.finaleMobs(level, Finale.TAG + "_nutcracker")) {
			if (m instanceof NutcrackerEntity nc) nc.setPost(BlockPos.containing(f.roofMiddle()));
		}
		return f;
	}

	static Vec3 safeSpot(IceFortress f) {
		return f.roofMiddle().add(f.roofMiddle().subtract(f.krampusSpot()).multiply(1, 0, 1).normalize().scale(4.5));
	}

	private static void shatterAll(MinecraftServer server, IceFortress f) {
		ServerLevel level = StoryDirector.world(server);
		for (int i = 0; i < 3; i++) {
			StoryData.get(server).setFlag("fin_bell" + i, BELL_HITS);
			level.setBlock(f.bells().get(i), Blocks.AIR.defaultBlockState(), 3);
			level.setBlock(f.bells().get(i).below(), Blocks.AIR.defaultBlockState(), 3);
		}
	}

	// ================================================================== KRAMPUS_BELL

	private static void enterBells(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		ServerLevel level = StoryDirector.world(server);
		StoryData data = StoryData.get(server);
		StoryWorld.purge(server, KRAMPUS_TAG);
		for (Mob m : Finale.finaleMobs(level, KRAMPUS_TAG)) m.discard();
		IceFortress f = setUp(server, hero, jumped);
		for (int i = 0; i < 3; i++) {
			data.setFlag("fin_bell" + i, 0);
			bellCooldown[i] = 0;
			BlockPos b = f.bells().get(i);
			level.setBlock(b.below(), Blocks.BLUE_ICE.defaultBlockState(), 3);
			if (!level.getBlockState(b).is(Blocks.BELL)) {
				level.setBlock(b, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR), 3);
			}
		}
		data.setFlag("fin_wave", 0);
		data.setFlag("fin_shields", SHIELDS);
		KrampusEntity k = krampus(server);
		if (k != null) {
			k.setHealth(k.getMaxHealth());
			k.setTarget(hero);
		}
		for (BlockPos b : f.bells()) level.playSound(null, b, SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 3.0F, 0.5F);
		StoryDirector.say(hero, "fin_krampus", false,
				"krampus", "So. The little elf, the pug, and the NAUGHTY one. All the way up my tower.",
				"krampus", "You want the last piece of your precious Star? Come and TAKE it.",
				"tinker", "The bells, big-folk! His bells are what make him so strong. Smash them!");
	}

	static void bellHit(MinecraftServer server, ServerPlayer hero, int i) {
		if (bellCooldown[i] > 0) return;
		bellCooldown[i] = 8;
		ServerLevel level = StoryDirector.world(server);
		StoryData data = StoryData.get(server);
		IceFortress f = Finale.fortressIfBuilt(server);
		if (f == null) return;
		BlockPos b = f.bells().get(i);
		int hits = data.flag("fin_bell" + i) + 1;
		data.setFlag("fin_bell" + i, hits);
		level.playSound(null, b, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2.0F, 0.6F - hits * 0.1F);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GOLD_BLOCK.defaultBlockState()),
				b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 12 * hits, 0.3, 0.3, 0.3, 0.1);
		if (hits < BELL_HITS) {
			hero.sendOverlayMessage(Component.literal(hits == 1 ? "The bell cracks!" : "One more hit!").withStyle(ChatFormatting.GOLD));
			return;
		}
		// shattered
		level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
		level.setBlock(b.below(), Blocks.AIR.defaultBlockState(), 3);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLUE_ICE.defaultBlockState()),
				b.getX() + 0.5, b.getY(), b.getZ() + 0.5, 60, 0.5, 1.0, 0.5, 0.2);
		level.sendParticles(ParticleTypes.END_ROD, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 25, 0.3, 0.6, 0.3, 0.15);
		level.playSound(null, b, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 2.0F, 0.6F);
		level.playSound(null, b, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 2.5F, 0.5F);
		KrampusEntity k = krampus(server);
		if (k != null) {
			bypass = true;
			k.hurtServer(level, k.damageSources().magic(), k.getMaxHealth() / 6f);
			bypass = false;
			k.stun(70);
			level.playSound(null, k.blockPosition(), SoundEvents.RAVAGER_STUNNED, SoundSource.HOSTILE, 2.0F, 0.6F);
		}
		switch (bellsLeft(server)) {
			case 2 -> StoryDirector.say(hero, "fin_bell1", false,
					"krampus", "MY BELL! You'll pay for that!",
					"pip", "It's working! He's all wobbly! Two more!");
			case 1 -> StoryDirector.say(hero, "fin_bell2", false,
					"pip", "One bell left! Keep going, big-folk!");
			default -> StoryDirector.advance(server);
		}
	}

	// ================================================================== KRAMPUS_SACK

	private static void enterSack(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		waveGap = 60;
		ServerLevel level = StoryDirector.world(server);
		StoryData data = StoryData.get(server);
		IceFortress f = setUp(server, hero, jumped);
		KrampusEntity k = krampus(server);
		if (jumped) {
			shatterAll(server, f);
			if (k != null) k.setHealth(k.getMaxHealth() / 2f);
		}
		data.setFlag("fin_wave", 0);
		StoryWorld.purge(server, WAVE_TAG);
		for (Mob m : Finale.finaleMobs(level, WAVE_TAG)) m.discard();
		if (k != null) {
			leap(level, k, f.perch());
			k.setNoAi(true);
			k.playAnim("bell_roar");
			k.blackoutNow();
		}
		for (BlockPos lp : f.roofLamps()) {
			BlockState st = level.getBlockState(lp);
			if (st.is(Blocks.CANDLE)) level.setBlock(lp, st.setValue(CandleBlock.LIT, false), 3);
		}
		if (!hero.getInventory().contains(s -> s.is(Items.FLINT_AND_STEEL))) hero.getInventory().add(new ItemStack(Items.FLINT_AND_STEEL));
		StoryDirector.say(hero, "fin_sack", false,
				"krampus", "ENOUGH! You want a fight? Then have my WHOLE SACK!",
				"wick", "Imps, coming up the walls! Big-folk, catch! My flint and steel. Light the lamp posts: imps can't stand the light!");
	}

	private static void spawnWave(MinecraftServer server, IceFortress f, int wave, ServerPlayer hero) {
		ServerLevel level = StoryDirector.world(server);
		List<Vec3> edges = f.roofEdges();
		int goblins = wave == 1 ? 4 : wave == 2 ? 2 : 1;
		int imps = wave == 1 ? 0 : wave == 2 ? 3 : 5;
		for (int g = 0; g < goblins + imps; g++) {
			Mob m = g < goblins ? ModEntities.FROST_GOBLIN.create(level, EntitySpawnReason.EVENT)
					: ModEntities.SHADOW_IMP.create(level, EntitySpawnReason.EVENT);
			if (m == null) continue;
			Vec3 at = edges.get((g + wave) % edges.size());
			m.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360, 0f);
			m.addTag(Finale.TAG);
			m.addTag(WAVE_TAG);
			m.addTag(Chapter1.CAVE_TAG);
			m.setPersistenceRequired();
			level.addFreshEntity(m);
			m.setTarget(hero);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.6, at.z, 12, 0.3, 0.4, 0.3, 0.02);
		}
		KrampusEntity k = krampus(server);
		if (k != null) k.playAnim("bell_roar");
		level.playSound(null, BlockPos.containing(f.perch()), SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.HOSTILE, 3.0F, 0.5F);
	}

	private static void tickSack(MinecraftServer server, ServerPlayer hero, IceFortress f, KrampusEntity k) {
		ServerLevel level = StoryDirector.world(server);
		StoryData data = StoryData.get(server);
		int wave = data.flag("fin_wave");
		List<Mob> mobs = Finale.finaleMobs(level, WAVE_TAG);
		for (Mob m : mobs) {
			if (m.getTarget() == null) m.setTarget(hero);
			// anyone knocked off the roof is out of the fight
			if (m.getY() < f.roofY() - 4) m.discard();
		}
		if (wave > WAVES) {
			if (k.getHealth() < k.getMaxHealth() / 3f) StoryDirector.advance(server);
			return;
		}
		Vec3 p = f.perch();
		if (k.position().distanceTo(p) > 1.5) k.snapTo(p.x, p.y, p.z, k.getYRot(), 0f);
		k.getLookControl().setLookAt(hero);
		if (mobs.isEmpty()) {
			if (waveGap < 0) waveGap = 60;
			if (--waveGap == 0) {
				waveGap = -1;
				data.setFlag("fin_wave", ++wave);
				if (wave <= WAVES) {
					spawnWave(server, f, wave, hero);
					hero.sendOverlayMessage(Component.literal("Wave " + wave + " of " + WAVES).withStyle(ChatFormatting.RED));
					if (wave == 2) StoryDirector.say(hero, "fin_wave2", false, "pip", "Imps! Lure them over by the lit lamps!");
				} else {
					// the sack's empty: he jumps back down, dizzy
					k.setNoAi(false);
					leap(level, k, f.krampusSpot());
					k.stun(50);
					k.setTarget(hero);
					StoryDirector.say(hero, "fin_sack_done", false,
							"krampus", "My sack... EMPTY?!",
							"pip", "He's off his pillar! Get him while he's dizzy!");
				}
			}
		}
		if (beatTicks > 200 && beatTicks % 600 == 0 && litLamps(level, f) == 0) {
			StoryDirector.say(hero, "fin_lamp_hint", false, "wick", "The lamp posts! Use the flint and steel on the candles on top!");
		}
	}

	static int litLamps(ServerLevel level, IceFortress f) {
		int lit = 0;
		for (BlockPos lp : f.roofLamps()) {
			BlockState st = level.getBlockState(lp);
			if (st.is(Blocks.CANDLE) && st.getValue(CandleBlock.LIT)) lit++;
		}
		return lit;
	}

	/** A great leap, with smoke where he lands. */
	private static void leap(ServerLevel level, KrampusEntity k, Vec3 to) {
		level.sendParticles(ParticleTypes.LARGE_SMOKE, k.getX(), k.getY() + 1, k.getZ(), 40, 0.8, 1.0, 0.8, 0.05);
		k.snapTo(to.x, to.y, to.z, k.getYRot(), 0f);
		k.getNavigation().stop();
		level.sendParticles(ParticleTypes.EXPLOSION, to.x, to.y + 0.5, to.z, 3, 0.6, 0.2, 0.6, 0);
		level.playSound(null, BlockPos.containing(to), SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 3.0F, 0.5F);
	}

	// ================================================================== KRAMPUS_CROWN

	private static void enterCrown(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		spikeT = 0;
		spikeMarks.clear();
		ServerLevel level = StoryDirector.world(server);
		StoryData data = StoryData.get(server);
		IceFortress f = setUp(server, hero, jumped);
		KrampusEntity k = krampus(server);
		if (jumped) {
			shatterAll(server, f);
			data.setFlag("fin_wave", WAVES + 1);
			if (k != null) k.setHealth(k.getMaxHealth() / 3f - 1);
		}
		StoryWorld.purge(server, WAVE_TAG);
		for (Mob m : Finale.finaleMobs(level, WAVE_TAG)) m.discard();
		data.setFlag("fin_shields", SHIELDS);
		if (k != null) {
			k.setNoAi(false);
			k.setTarget(hero);
			k.roar();
		}
		level.sendParticles(ParticleTypes.END_ROD, hero.getX(), hero.getY() + 1, hero.getZ(), 40, 0.6, 0.8, 0.6, 0.1);
		StoryDirector.say(hero, "fin_crown", false,
				"krampus", "You think you've WON? I still have the last piece of your Star... and I'll burn every scrap of it!",
				"pip", "Big-folk, look! The Star points we brought home: they're glowing around you!",
				"tinker", "They'll shield you, lad. Four hits' worth. Make them count!");
	}

	private static void tickCrown(MinecraftServer server, ServerPlayer hero, IceFortress f, KrampusEntity k) {
		ServerLevel level = StoryDirector.world(server);
		int shields = StoryData.get(server).flag("fin_shields");
		if (shields > 0 && beatTicks % 3 == 0) {
			for (int s = 0; s < shields; s++) {
				double a = beatTicks * 0.08 + s * Math.PI * 2 / shields;
				level.sendParticles(ParticleTypes.END_ROD, hero.getX() + Math.cos(a) * 1.1, hero.getY() + 1.1, hero.getZ() + Math.sin(a) * 1.1, 1, 0, 0, 0, 0);
			}
		}
		// ice spikes: a ring of frost marks the spot, then they erupt
		spikeT++;
		if (spikeT == 140) {
			spikeMarks.clear();
			for (int s = 0; s < 3; s++) {
				Vec3 at = s == 0 ? hero.position() : hero.position().add(level.getRandom().nextGaussian() * 2.5, 0, level.getRandom().nextGaussian() * 2.5);
				BlockPos m = BlockPos.containing(at.x, f.roofY(), at.z);
				if (Vec3.atCenterOf(m).subtract(f.roofMiddle()).horizontalDistance() > 3.5) spikeMarks.add(m);
			}
			level.playSound(null, hero.blockPosition(), SoundEvents.GLASS_HIT, SoundSource.HOSTILE, 1.5F, 0.5F);
			k.playAnim("attack");
		}
		if (spikeT > 140 && spikeT < 170 && spikeT % 3 == 0) {
			for (BlockPos m : spikeMarks) {
				for (int a = 0; a < 8; a++) {
					double r = Math.toRadians(a * 45 + spikeT * 6);
					level.sendParticles(ParticleTypes.SNOWFLAKE, m.getX() + 0.5 + Math.cos(r) * 0.9, m.getY() + 0.1, m.getZ() + 0.5 + Math.sin(r) * 0.9, 1, 0, 0, 0, 0);
				}
			}
		}
		if (spikeT == 170) {
			for (BlockPos m : spikeMarks) {
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()),
						m.getX() + 0.5, m.getY() + 1, m.getZ() + 0.5, 30, 0.3, 0.8, 0.3, 0.2);
				level.playSound(null, m, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.5F, 0.6F);
				for (ServerPlayer p : level.getPlayers(p -> p.isAlive() && !p.isSpectator()
						&& Math.abs(p.getX() - m.getX() - 0.5) < 1.2 && Math.abs(p.getZ() - m.getZ() - 0.5) < 1.2 && Math.abs(p.getY() - m.getY()) < 2)) {
					p.hurtServer(level, level.damageSources().mobAttack(k), 7.0F);
					p.setDeltaMovement(p.getDeltaMovement().add(0, 0.6, 0));
					p.needsSync = true;
				}
				for (int y = 0; y < 2; y++) {
					BlockPos b = m.above(y);
					if (level.getBlockState(b).isAir() || level.getBlockState(b).is(Blocks.SNOW)) {
						level.setBlock(b, Blocks.PACKED_ICE.defaultBlockState(), 3);
						spikeBlocks.add(new long[] {b.asLong(), beatTicks + 50});
					}
				}
			}
			spikeMarks.clear();
			spikeT = level.getRandom().nextInt(40);
		}
		if (beatTicks % 400 == 200) k.blackoutNow();
	}

	// ================================================================== shared fight tick

	private static void tickFight(MinecraftServer server, ServerPlayer hero) {
		ServerLevel level = StoryDirector.world(server);
		if (hero.level() != level) return;
		beatTicks++;
		IceFortress f = Finale.fortressIfBuilt(server);
		if (f == null) return;
		for (int i = 0; i < 3; i++) if (bellCooldown[i] > 0) bellCooldown[i]--;
		meltSpikes(level);
		backOnRoof(server, hero, false);
		KrampusEntity k = krampus(server);
		if (k == null) {
			// gone missing somehow (a command): put him back. Unloaded isn't missing.
			if (!StoryWorld.loadedAt(level, f.roofMiddle())) return;
			StoryWorld.purge(server, KRAMPUS_TAG);
			setUp(server, hero, false);
			return;
		}
		// keep him on his roof
		Vec3 rel = k.position().subtract(f.roofMiddle());
		if (!k.isNoAi() && (rel.horizontalDistance() > IceFortress.ARENA_R - 1.5 || k.getY() < f.roofY() - 1.5)) {
			leap(level, k, f.krampusSpot());
		}
		if (!k.isNoAi() && k.getTarget() == null) k.setTarget(hero);
		switch (StoryDirector.beat(server)) {
			case KRAMPUS_BELL -> {
				if (beatTicks % 20 == 0) {
					hero.sendOverlayMessage(Component.literal("Bells left: " + bellsLeft(server) + " (hit them!)").withStyle(ChatFormatting.GOLD));
				}
				if (beatTicks % 1200 == 600) {
					StoryDirector.say(hero, "fin_bell_hint", false, "tinker", "Don't fight him head-on! Hit the BELLS, big-folk!");
				}
			}
			case KRAMPUS_SACK -> tickSack(server, hero, f, k);
			case KRAMPUS_CROWN -> tickCrown(server, hero, f, k);
			default -> {
			}
		}
	}

	private static void meltSpikes(ServerLevel level) {
		for (int i = spikeBlocks.size() - 1; i >= 0; i--) {
			long[] sb = spikeBlocks.get(i);
			if (beatTicks >= sb[1] || beatTicks < sb[1] - 100) {
				BlockPos b = BlockPos.of(sb[0]);
				if (level.getBlockState(b).is(Blocks.PACKED_ICE)) level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
				spikeBlocks.remove(i);
			}
		}
	}

	/** Off the roof (fell, or died): Juniper swoops in and drops the hero back on top. */
	private static void backOnRoof(MinecraftServer server, ServerPlayer hero, boolean respawned) {
		IceFortress f = Finale.fortressIfBuilt(server);
		if (f == null) return;
		ServerLevel level = StoryDirector.world(server);
		if (!respawned && hero.level() == level && hero.getY() > f.roofY() - 5) return;
		Vec3 at = safeSpot(f);
		hero.teleportTo(level, at.x, at.y, at.z, Set.of(), hero.getYRot(), 0f, true);
		hero.fallDistance = 0;
		hero.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0));
		if (respawned) {
			hero.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
			StoryDirector.say(hero, "fin_boss_respawn", false,
					"pip", "Big-folk! Juniper caught you just in time. Your things are where you fell. Come on, we can still do this!");
		} else {
			hero.sendOverlayMessage(Component.literal("✦ Juniper swoops down and drops you back on the roof!").withStyle(ChatFormatting.AQUA));
		}
	}

	// ================================================================== KRAMPUS_DEFEATED

	private static void enterDefeated(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		beatTicks = 0;
		defeatT = 0;
		ServerLevel level = StoryDirector.world(server);
		if (jumped) {
			IceFortress f = setUp(server, hero, true);
			shatterAll(server, f);
		}
		StoryWorld.purge(server, WAVE_TAG);
		for (Mob m : Finale.finaleMobs(level, WAVE_TAG)) m.discard();
		KrampusEntity k = krampus(server);
		if (k != null) {
			k.setNoAi(true);
			k.setPermanentlyInvulnerable(true);
			k.playAnim("grab");
		}
		hero.removeEffect(MobEffects.DARKNESS);
		hero.removeEffect(MobEffects.BLINDNESS);
		StoryDirector.say(hero, "fin_defeat", false,
				"krampus", "No... NO! The Star's magic... it's turning on me! What's HAPPENING to me?!");
	}

	private static void tickDefeated(MinecraftServer server, ServerPlayer hero) {
		ServerLevel level = StoryDirector.world(server);
		if (hero.level() != level) return;
		beatTicks++;
		IceFortress f = Finale.fortressIfBuilt(server);
		if (f == null) return;
		meltSpikes(level);
		backOnRoof(server, hero, false);
		KrampusEntity k = krampus(server);
		if (defeatT >= 0) {
			defeatT++;
			if (k != null && defeatT < 80) {
				if (defeatT % 3 == 0) {
					level.sendParticles(ParticleTypes.END_ROD, k.getX(), k.getY() + 2 + level.getRandom().nextDouble() * 2, k.getZ(), 4, 0.6, 0.6, 0.6, 0.08);
					level.sendParticles(ParticleTypes.LARGE_SMOKE, k.getX(), k.getY() + 1, k.getZ(), 3, 0.6, 1.0, 0.6, 0.02);
				}
				if (defeatT % 20 == 0) {
					level.playSound(null, k.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 2.0F, 0.5F + defeatT / 160F);
				}
			}
			if (defeatT == 80) shrink(server, f, k);
			if (defeatT == 120) {
				StoryDirector.say(hero, "fin_krampling", false,
						"pip", "He... SHRANK?!",
						"krampus", "*stomp stomp stomp* GIVE IT BACK! Give me back my SIZE! This isn't FAIR!",
						"tinker", "Well, well. That's what comes of stealing Christmas magic, my lad.",
						"pip", "Big-folk! The last Star Fragment! It fell out of his crown. Grab it!");
				defeatT = -1;
			}
			return;
		}
		if (Chapter1.hasFragment(hero)) {
			StoryDirector.say(hero, "fin_got_star", false,
					"pip", "All five pieces of the Star! We DID it!",
					"tinker", "Then let's go home. Bolt, how's that sleigh of ours?");
			StoryDirector.advance(server);
			return;
		}
		boolean starAround = !level.getEntities(EntityTypeTest.forClass(ItemEntity.class),
				i -> i.isAlive() && i.getItem().is(ModItems.STAR_FRAGMENT)).isEmpty();
		if (!starAround) dropStar(level, f.krampusSpot());
		if (beatTicks % 300 == 150) hero.sendOverlayMessage(Component.literal("Pick up the last Star Fragment!").withStyle(ChatFormatting.GOLD));
	}

	private static void shrink(MinecraftServer server, IceFortress f, @Nullable KrampusEntity k) {
		ServerLevel level = StoryDirector.world(server);
		Vec3 at = k != null ? k.position() : f.krampusSpot();
		if (k != null) k.discard();
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 1, at.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.POOF, at.x, at.y + 1, at.z, 60, 1.0, 1.2, 1.0, 0.1);
		level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 1, at.z, 60, 0.8, 1.0, 0.8, 0.25);
		level.playSound(null, BlockPos.containing(at), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.5F, 1.4F);
		level.playSound(null, BlockPos.containing(at), SoundEvents.GOAT_SCREAMING_AMBIENT, SoundSource.HOSTILE, 2.0F, 1.5F);
		for (KramplingEntity old : level.getEntities(EntityTypeTest.forClass(KramplingEntity.class), e -> e.entityTags().contains(KRAMPLING_TAG))) old.discard();
		KramplingEntity kl = ModEntities.KRAMPLING.create(level, EntitySpawnReason.EVENT);
		if (kl != null) {
			kl.snapTo(at.x, at.y, at.z, 0f, 0f);
			kl.addTag(KRAMPLING_TAG);
			kl.setPersistenceRequired();
			level.addFreshEntity(kl);
			kl.tantrum(100);
		}
		dropStar(level, at);
		for (Mob m : Finale.finaleMobs(level, Finale.TAG + "_nutcracker")) if (m instanceof NutcrackerEntity n) n.cheer();
		for (int i : new int[] {Finale.WICK, Finale.TINKER}) {
			ElfEntity e = Finale.elf(level, i);
			if (e != null) {
				e.setNoAi(false);
				e.cheer();
			}
		}
	}

	private static void dropStar(ServerLevel level, Vec3 at) {
		ItemEntity star = new ItemEntity(level, at.x, at.y + 1.5, at.z, new ItemStack(ModItems.STAR_FRAGMENT));
		star.setGlowingTag(true);
		star.setUnlimitedLifetime();
		star.setDeltaMovement(0, 0.25, 0);
		level.addFreshEntity(star);
	}

	// ================================================================== clean-up

	static void cleanUp(MinecraftServer server) {
		StoryWorld.purge(server, KRAMPUS_TAG, WAVE_TAG);
		for (ServerLevel level : server.getAllLevels()) {
			for (KrampusEntity k : level.getEntities(EntityTypeTest.forClass(KrampusEntity.class), k -> k.entityTags().contains(KRAMPUS_TAG))) k.discard();
		}
		ServerLevel level = StoryDirector.world(server);
		for (long[] sb : spikeBlocks) {
			BlockPos b = BlockPos.of(sb[0]);
			if (level.getBlockState(b).is(Blocks.PACKED_ICE)) level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
		}
		spikeBlocks.clear();
		spikeMarks.clear();
		defeatT = -1;
		StoryData data = StoryData.get(server);
		for (String k : new String[] {"fin_bell0", "fin_bell1", "fin_bell2", "fin_wave", "fin_shields"}) data.setFlag(k, 0);
	}
}
