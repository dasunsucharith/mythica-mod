package com.mythica.entity;

import java.util.List;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.util.GeckoLibUtil;
import com.mythica.ModItems;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Krampus: a 4-block-tall winter boss.
 *
 * Abilities (ported from the EliteMobs version):
 * - Spawn rise: plays the spawn animation, can't move for 2 s, then blacks everyone out.
 * - Fight start: title card for nearby players plus a blackout (at most every 30 s).
 * - Claw: every melee hit rings his bell and blacks out nearby players.
 * - Bell roar: stops, rings the bell, roars; darkness for everyone in 48 blocks,
 *   blindness and slowness within 16, damage and launch within 8.
 * - Basket grab: grabs players within 4 blocks, holds them, then hurls them into the air.
 * - Dread pulse: while hunting, a faint bell and short darkness every 5 s.
 */
public class KrampusEntity extends Monster implements GeoEntity {
	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
	private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");
	private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("attack");
	private static final RawAnimation GRAB = RawAnimation.begin().thenPlay("grab");
	private static final RawAnimation BELL_ROAR = RawAnimation.begin().thenPlay("bell_roar");
	private static final RawAnimation SPAWN = RawAnimation.begin().thenPlay("spawn");

	private static final String ACTIONS = "actions";
	private static final double ARENA_RANGE = 48;
	private static final int DEATH_ANIMATION_TICKS = 32;

	private enum Action { NONE, SPAWN, ROAR, GRAB }

	private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
	private final ServerBossEvent bossBar = new ServerBossEvent(getUUID(),
			Component.literal("☠ Krampus ☠").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
			BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);

	private boolean hasRisen;
	private Action action = Action.NONE;
	private int actionTick;
	private int roarCooldown = 100;
	private int grabCooldown = 60;
	private int abilityCooldown;
	private int clawCooldown;
	private int dreadPulseTimer;
	private long lastCombatIntro = Long.MIN_VALUE;
	private boolean inCombat;
	/** A story cameo: no boss bar, no AI (the story moves him), can't be hurt, never saved. */
	private boolean cameo;
	/** The Finale's fight: the story filters his damage and he can't die (see {@link StoryFight}). */
	private boolean story;
	private boolean beaten;
	private int stunTicks;

	/** Set by the story while the Finale runs. */
	public interface StoryFight {
		/** How much of a hit he really takes (0 = shrugged off). */
		float damage(KrampusEntity krampus, DamageSource source, float amount);

		/** He's down to his last scrap of health. */
		void beaten(KrampusEntity krampus);
	}

	public static @org.jspecify.annotations.Nullable StoryFight STORY_FIGHT;

	public KrampusEntity(EntityType<? extends KrampusEntity> type, Level level) {
		super(type, level);
		this.xpReward = 250;
		this.bossBar.setDarkenScreen(true);
		this.setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 400.0)
				.add(Attributes.ATTACK_DAMAGE, 14.0)
				.add(Attributes.ATTACK_KNOCKBACK, 1.5)
				.add(Attributes.MOVEMENT_SPEED, 0.28)
				.add(Attributes.FOLLOW_RANGE, ARENA_RANGE)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.ARMOR, 10.0)
				.add(Attributes.STEP_HEIGHT, 1.5);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
		this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8));
		this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 16.0f));
		this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	// ------------------------------------------------------------------ AI

	/** Turns this Krampus into a story cameo (see {@link #cameo}). Call before adding him to the level. */
	public void setCameo() {
		this.cameo = true;
		this.setNoAi(true);
		this.setPermanentlyInvulnerable(true);
		this.setSilent(true);
		this.setNoGravity(true);
		this.hasRisen = true;
	}

	/** Makes this Krampus the Finale's: the story decides how much each hit hurts, and he never dies. */
	public void setStory() {
		this.story = true;
	}

	public boolean isStory() {
		return this.story;
	}

	/** Reels, dazed, for a while (no moving, no attacking). */
	public void stun(int ticks) {
		this.stunTicks = Math.max(this.stunTicks, ticks);
		this.action = Action.NONE;
		this.getNavigation().stop();
	}

	public boolean isStunned() {
		return this.stunTicks > 0;
	}

	/** The bell roar, on the story's cue. */
	public void roar() {
		if (this.level() instanceof ServerLevel level) {
			startAction(Action.ROAR, BELL_ROAR);
			sound(level, SoundEvents.BELL_BLOCK, 2.0f, 0.5f);
		}
	}

	public void playAnim(String name) {
		triggerAnim(ACTIONS, name);
	}

	public void blackoutNow() {
		if (this.level() instanceof ServerLevel level) blackout(level);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (this.story && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			if (this.beaten) return false;
			if (STORY_FIGHT != null) amount = STORY_FIGHT.damage(this, source, amount);
			if (amount <= 0) {
				sound(level, SoundEvents.ANVIL_LAND, 0.5f, 1.6f);
				return false;
			}
			// a hit that would finish him (before his armor softens it) beats him
			boolean finishing = amount >= this.getHealth() - 1;
			amount = Math.min(amount, Math.max(0, this.getHealth() - 1));
			boolean hit = super.hurtServer(level, source, amount);
			if (hit && (finishing || this.getHealth() <= 2.0f) && !this.beaten) {
				this.beaten = true;
				this.setHealth(1.0f);
				if (STORY_FIGHT != null) STORY_FIGHT.beaten(this);
			}
			return hit;
		}
		return super.hurtServer(level, source, amount);
	}

	public boolean isCameo() {
		return this.cameo;
	}

	@Override
	public boolean shouldBeSaved() {
		return !this.cameo && super.shouldBeSaved();
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (this.cameo) return;
		this.bossBar.setProgress(this.getHealth() / this.getMaxHealth());
		if (this.stunTicks > 0) {
			this.stunTicks--;
			this.getNavigation().stop();
			this.setDeltaMovement(this.getDeltaMovement().multiply(0, 1, 0));
			if (this.tickCount % 5 == 0) {
				level.sendParticles(ParticleTypes.CRIT, getX(), getY() + 3.6, getZ(), 4, 0.5, 0.1, 0.5, 0.05);
			}
			return;
		}
		if (this.beaten || this.isNoAi()) return;

		if (!this.hasRisen) {
			this.hasRisen = true;
			startAction(Action.SPAWN, SPAWN);
			sound(level, SoundEvents.WARDEN_EMERGE, 2.0f, 0.7f);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 2, getZ(), 80, 1.5, 2.0, 1.5, 0.05);
			broadcast(level, Component.literal("The bells toll... ").withStyle(ChatFormatting.DARK_RED)
					.append(Component.literal("Krampus").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD))
					.append(Component.literal(" has come for the naughty!").withStyle(ChatFormatting.DARK_RED)));
		}

		if (this.clawCooldown > 0) this.clawCooldown--;
		if (this.abilityCooldown > 0) this.abilityCooldown--;
		if (this.roarCooldown > 0) this.roarCooldown--;
		if (this.grabCooldown > 0) this.grabCooldown--;

		LivingEntity target = this.getTarget();
		boolean hunting = target != null && target.isAlive();
		if (hunting && !this.inCombat) {
			enterCombat(level);
		}
		this.inCombat = hunting;

		if (this.action != Action.NONE) {
			tickAction(level, target);
			return;
		}

		if (hunting) {
			if (++this.dreadPulseTimer >= 100) {
				this.dreadPulseTimer = 0;
				sound(level, SoundEvents.BELL_BLOCK, 0.6f, 0.4f);
				effectPlayers(level, 32, new MobEffectInstance(MobEffects.DARKNESS, 60, 0));
			}
			tryAbilities(level, target);
		}
	}

	private void enterCombat(ServerLevel level) {
		long now = level.getGameTime();
		if (now - this.lastCombatIntro < 600) return;
		this.lastCombatIntro = now;
		for (ServerPlayer player : playersWithin(level, ARENA_RANGE)) {
			player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
			player.connection.send(new ClientboundSetSubtitleTextPacket(
					Component.literal("You have been very naughty...").withStyle(ChatFormatting.GRAY)));
			player.connection.send(new ClientboundSetTitleTextPacket(
					Component.literal("KRAMPUS").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
		}
		blackout(level);
	}

	private void tryAbilities(ServerLevel level, LivingEntity target) {
		if (this.abilityCooldown > 0 || this.tickCount % 20 != 0) return;
		double distance = this.distanceTo(target);
		if (this.grabCooldown == 0 && distance < 4.5 && this.random.nextFloat() < 0.3f) {
			this.grabCooldown = 200;
			startAction(Action.GRAB, GRAB);
		} else if (this.roarCooldown == 0 && distance < 14 && this.random.nextFloat() < 0.35f) {
			this.roarCooldown = 240;
			startAction(Action.ROAR, BELL_ROAR);
			sound(level, SoundEvents.BELL_BLOCK, 2.0f, 0.5f);
		}
	}

	private void startAction(Action next, RawAnimation animation) {
		this.action = next;
		this.actionTick = 0;
		this.abilityCooldown = 60;
		this.getNavigation().stop();
		triggerAnim(ACTIONS, animationName(animation));
	}

	private void tickAction(ServerLevel level, LivingEntity target) {
		this.getNavigation().stop();
		this.setDeltaMovement(this.getDeltaMovement().multiply(0, 1, 0));
		if (target != null) {
			this.getLookControl().setLookAt(target, 30f, 30f);
		}
		int t = ++this.actionTick;
		switch (this.action) {
			case SPAWN -> {
				if (t == 20) blackout(level);
				if (t >= 40) this.action = Action.NONE;
			}
			case ROAR -> {
				if (t == 18) {
					sound(level, SoundEvents.WARDEN_ROAR, 3.0f, 0.7f);
					sound(level, SoundEvents.BELL_RESONATE, 3.0f, 0.5f);
					effectPlayers(level, ARENA_RANGE, new MobEffectInstance(MobEffects.DARKNESS, 240, 0));
					effectPlayers(level, 16, new MobEffectInstance(MobEffects.BLINDNESS, 40, 0));
					effectPlayers(level, 16, new MobEffectInstance(MobEffects.SLOWNESS, 80, 1));
					float damage = (float) (this.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.8);
					for (ServerPlayer player : playersWithin(level, 8)) {
						player.hurtServer(level, this.blow(level), damage);
						launch(player, 0.9);
					}
					level.sendParticles(ParticleTypes.SONIC_BOOM, getX(), getY() + 2, getZ(), 1, 0, 0, 0, 0);
					level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.5, getZ(), 60, 4.0, 0.5, 4.0, 0.08);
				}
				if (t == 28 || t == 38 || t == 48) sound(level, SoundEvents.BELL_BLOCK, 2.0f, 0.55f);
				if (t >= 60) this.action = Action.NONE;
			}
			case GRAB -> {
				if (t == 12) {
					for (ServerPlayer player : playersWithin(level, 4)) {
						player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 9), this);
						player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0), this);
						level.playSound(null, player.getX(), player.getY(), player.getZ(),
								SoundEvents.PLAYER_HURT, SoundSource.HOSTILE, 1.0f, 0.7f);
					}
				}
				if (t == 26) {
					float damage = (float) (this.getAttributeValue(Attributes.ATTACK_DAMAGE) * 1.2);
					for (ServerPlayer player : playersWithin(level, 4)) {
						launch(player, 1.4);
						player.hurtServer(level, this.blow(level), damage);
						player.sendSystemMessage(Component.literal("Krampus hurls you into his basket!")
								.withStyle(ChatFormatting.RED));
					}
				}
				if (t == 30) sound(level, SoundEvents.WITCH_CELEBRATE, 1.5f, 0.5f);
				if (t >= 48) this.action = Action.NONE;
			}
			case NONE -> {
			}
		}
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		if (this.stunTicks > 0 || this.beaten) return false;
		triggerAnim(ACTIONS, "attack");
		boolean hit;
		if (target instanceof Player player) {
			// his blows go straight through armour (enchantments still soften them)
			hit = player.hurtServer(level, this.blow(level), (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE));
			if (hit) {
				// the same shove as before
				var away = player.position().subtract(this.position()).multiply(1, 0, 1);
				if (away.lengthSqr() > 1.0E-4) {
					away = away.normalize().scale(this.getAttributeValue(Attributes.ATTACK_KNOCKBACK) * 0.5);
					player.setDeltaMovement(player.getDeltaMovement().add(away.x, 0.1, away.z));
					player.needsSync = true;
				}
				this.setLastHurtMob(player);
				this.playAttackSound();
			}
		} else {
			hit = super.doHurtTarget(level, target);
		}
		if (hit && this.clawCooldown == 0) {
			this.clawCooldown = 20;
			sound(level, SoundEvents.BELL_BLOCK, 1.2f, 0.6f);
			blackout(level);
		}
		return hit;
	}

	private static final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> BLOW =
			net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE, com.mythica.Mythica.id("krampus_blow"));

	/** Krampus's hits ignore armour. */
	private net.minecraft.world.damagesource.DamageSource blow(ServerLevel level) {
		return new net.minecraft.world.damagesource.DamageSource(
				level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getOrThrow(BLOW), this);
	}

	private void blackout(ServerLevel level) {
		effectPlayers(level, ARENA_RANGE, new MobEffectInstance(MobEffects.DARKNESS, 120, 0));
		for (ServerPlayer player : playersWithin(level, ARENA_RANGE)) {
			player.playSound(SoundEvents.WARDEN_HEARTBEAT, 1.5f, 0.6f);
		}
		sound(level, SoundEvents.WARDEN_HEARTBEAT, 1.5f, 0.6f);
	}

	// ------------------------------------------------------------------ helpers

	private List<ServerPlayer> playersWithin(ServerLevel level, double range) {
		return level.getPlayers(p -> p.isAlive() && !p.isSpectator() && !p.isCreative()
				&& p.distanceToSqr(this) <= range * range);
	}

	private void effectPlayers(ServerLevel level, double range, MobEffectInstance effect) {
		for (ServerPlayer player : playersWithin(level, range)) {
			player.addEffect(new MobEffectInstance(effect), this);
		}
	}

	private void launch(ServerPlayer player, double upward) {
		// on the bell-tower roof a full toss would throw you clean off it
		if (this.story) upward *= 0.5;
		player.setDeltaMovement(player.getDeltaMovement().add(0, upward, 0));
		player.needsSync = true;
	}

	private void sound(ServerLevel level, SoundEvent sound, float volume, float pitch) {
		level.playSound(null, getX(), getY(), getZ(), sound, SoundSource.HOSTILE, volume, pitch);
	}

	private void sound(ServerLevel level, net.minecraft.core.Holder<SoundEvent> sound, float volume, float pitch) {
		sound(level, sound.value(), volume, pitch);
	}

	private void broadcast(ServerLevel level, Component message) {
		for (ServerPlayer player : level.getPlayers(p -> p.distanceToSqr(this) <= 128 * 128)) {
			player.sendSystemMessage(message);
		}
	}

	private static String animationName(RawAnimation animation) {
		return animation.getAnimationStages().getFirst().animationName();
	}

	// ------------------------------------------------------------------ boss bar, death, saving

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		if (!this.cameo) this.bossBar.addPlayer(player);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		this.bossBar.removePlayer(player);
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (this.level() instanceof ServerLevel level) {
			sound(level, SoundEvents.WARDEN_DEATH, 2.0f, 0.6f);
			sound(level, SoundEvents.BELL_BLOCK, 2.0f, 0.4f);
			Entity killer = source.getEntity();
			Component who = killer != null ? killer.getDisplayName() : Component.literal("the brave");
			broadcast(level, Component.literal("Krampus has been banished by ").withStyle(ChatFormatting.GOLD)
					.append(who).append(Component.literal("!").withStyle(ChatFormatting.GOLD)));
		}
	}

	@Override
	protected void tickDeath() {
		++this.deathTime;
		if (this.deathTime >= DEATH_ANIMATION_TICKS && this.level() instanceof ServerLevel level && !this.isRemoved()) {
			level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.5, getZ(), 60, 1.0, 1.5, 1.0, 0.05);
			level.broadcastEntityEvent(this, (byte) 60);
			this.remove(RemovalReason.KILLED);
		}
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
		super.dropCustomDeathLoot(level, source, killedByPlayer);
		this.spawnAtLocation(level, new ItemStack(ModItems.EMBER_SHARD, 4 + this.random.nextInt(5)));
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean canBeAffected(MobEffectInstance effect) {
		return effect.getEffect() != MobEffects.DARKNESS && effect.getEffect() != MobEffects.BLINDNESS
				&& super.canBeAffected(effect);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("HasRisen", this.hasRisen);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.hasRisen = input.getBooleanOr("HasRisen", false);
	}

	@Override
	public void setCustomName(Component name) {
		super.setCustomName(name);
		if (name != null) this.bossBar.setName(name);
	}

	// ------------------------------------------------------------------ animation

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<KrampusEntity>("movement", 5, test -> {
			if (this.isDeadOrDying()) return test.setAndContinue(DEATH);
			return test.setAndContinue(test.isMoving() ? WALK : IDLE);
		}));
		controllers.add(new AnimationController<KrampusEntity>(ACTIONS, 3, test -> PlayState.STOP)
				.triggerableAnim("attack", ATTACK)
				.triggerableAnim("grab", GRAB)
				.triggerableAnim("bell_roar", BELL_ROAR)
				.triggerableAnim("spawn", SPAWN));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return this.geoCache;
	}
}
