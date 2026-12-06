package com.mythica.entity;

import java.util.EnumSet;

import org.jspecify.annotations.Nullable;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.util.GeckoLibUtil;
import com.mythica.ModItems;
import com.mythica.christmas.Christmas;
import com.mythica.sound.ModSounds;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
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
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

/**
 * Shadow Imp: a small giggling night creature made of shadow, wearing a stolen Santa hat.
 * It "blinks": collapses into a puff of shadow and bursts back out somewhere else, often
 * right behind you (with a scare sting). It claws at you, and a hit can flash darkness over
 * your screen. It hates light: standing in bright torchlight hurts it, so it cowers, hisses
 * and blinks away into the dark. It slinks off when the sun comes up. Bursts into smoke when
 * beaten and may leave a glowing ember.
 */
public class ShadowImpEntity extends Monster implements GeoEntity {
	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
	private static final RawAnimation RUN = RawAnimation.begin().thenLoop("run");
	private static final RawAnimation BLINK = RawAnimation.begin().thenLoop("blink");
	private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");
	private static final String ACTIONS = "actions";

	private enum Act {
		GIGGLE("giggle", 26), BLINK_OUT("blink_out", 8), BLINK_IN("blink_in", 10), ATTACK("attack", 10),
		POUNCE("pounce", 18), COWER("cower", 24), TAUNT("taunt", 30), HURT("hurt", 6);

		final String anim;
		final int ticks;

		Act(String anim, int ticks) {
			this.anim = anim;
			this.ticks = ticks;
		}
	}

	/** Block light at or above this burns it. */
	private static final int LIGHT_LIMIT = 11;

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private int busyTicks;
	private int blinkCooldown = 60;
	private int pounceCooldown = 40;
	private int tauntCooldown = 100;
	private int lightCheck;
	/** Counts down while it is "inside the shadows" between blinking out and back in. */
	private int blinkPhase;
	private @Nullable Vec3 blinkTarget;
	private boolean blinkScare;
	private int pounceIn;

	public ShadowImpEntity(EntityType<? extends ShadowImpEntity> type, Level level) {
		super(type, level);
		this.xpReward = 6;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 14.0)
				.add(Attributes.MOVEMENT_SPEED, 0.32)
				.add(Attributes.ATTACK_DAMAGE, 3.0)
				.add(Attributes.FOLLOW_RANGE, 32.0);
	}

	/** Natural spawns: Christmas Mode, at night, somewhere dark. */
	public static boolean checkSpawnRules(EntityType<ShadowImpEntity> type, ServerLevelAccessor level,
			EntitySpawnReason reason, BlockPos pos, RandomSource random) {
		if (EntitySpawnReason.isSpawner(reason)) return Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
		return Christmas.isActive() && level.getLevel().isDarkOutside() && Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new BusyGoal());
		this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.35, false));
		this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
		this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12.0F));
		this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	// ------------------------------------------------------------------ ticking

	@Override
	public void tick() {
		super.tick();
		Level level = this.level();
		if (level.isClientSide()) {
			// Smoke curling off it, and the odd violet spark.
			if (!this.isDeadOrDying() && this.random.nextInt(4) == 0) {
				level.addParticle(ParticleTypes.SMOKE, this.getRandomX(0.6), this.getY() + this.random.nextDouble() * 1.0,
						this.getRandomZ(0.6), 0, 0.01, 0);
			}
			if (this.random.nextInt(25) == 0) {
				level.addParticle(ParticleTypes.WITCH, this.getRandomX(0.5), this.getY() + 0.8, this.getRandomZ(0.5), 0, 0.02, 0);
			}
			return;
		}
		if (this.isDeadOrDying()) return;
		if (this.busyTicks > 0) this.busyTicks--;
		if (this.blinkCooldown > 0) this.blinkCooldown--;
		if (this.pounceCooldown > 0) this.pounceCooldown--;
		if (this.tauntCooldown > 0) this.tauntCooldown--;

		if (this.blinkPhase > 0 && --this.blinkPhase == 0) {
			this.finishBlink((ServerLevel) level);
		}
		if (this.pounceIn > 0 && --this.pounceIn == 0) {
			this.leap();
		}

		// Slinks away into the shadows at sunrise.
		if (level.isBrightOutside() && level.canSeeSky(this.blockPosition()) && this.random.nextInt(60) == 0) {
			this.vanish((ServerLevel) level);
			return;
		}

		// Light hurts it: cower, hiss and blink off somewhere darker.
		if (++this.lightCheck >= 10) {
			this.lightCheck = 0;
			if (level.getBrightness(LightLayer.BLOCK, this.blockPosition()) >= LIGHT_LIMIT && this.blinkPhase == 0) {
				this.hurtServer((ServerLevel) level, this.damageSources().magic(), 2.0F);
				this.playSound(ModSounds.IMP_HISS, 1.0F, 1.0F);
				if (!this.isDeadOrDying()) {
					this.act(Act.COWER);
					this.busyTicks = 8;
					this.blinkCooldown = 0;
					this.startBlink(this.findDarkSpot(), false);
				}
				return;
			}
		}

		LivingEntity target = this.getTarget();
		if (target != null && target.isAlive() && this.blinkPhase == 0 && this.busyTicks == 0) {
			double d = this.distanceTo(target);
			if (this.blinkCooldown == 0 && d > 3.5 && d < 24 && this.random.nextInt(20) == 0) {
				// Pops up right behind you.
				Vec3 back = target.getLookAngle().multiply(1, 0, 1).normalize().scale(-2.2);
				this.startBlink(target.position().add(back), true);
			} else if (this.pounceCooldown == 0 && d > 2.5 && d < 6 && this.onGround() && this.random.nextInt(10) == 0) {
				this.act(Act.POUNCE);
				this.pounceIn = 6;
				this.pounceCooldown = 80 + this.random.nextInt(60);
				this.playSound(ModSounds.IMP_ATTACK, 1.0F, 1.1F);
			} else if (this.tauntCooldown == 0 && d > 7 && this.random.nextInt(60) == 0) {
				this.act(this.random.nextBoolean() ? Act.TAUNT : Act.GIGGLE);
				this.playSound(ModSounds.IMP_GIGGLE, 1.0F, 1.0F);
				this.tauntCooldown = 160 + this.random.nextInt(160);
			}
		} else if (target == null && this.busyTicks == 0 && this.tauntCooldown == 0 && this.random.nextInt(300) == 0) {
			this.act(Act.GIGGLE);
			this.playSound(ModSounds.IMP_GIGGLE, 0.8F, 1.0F);
			this.tauntCooldown = 200;
		}
	}

	private void act(Act a) {
		this.triggerAnim(ACTIONS, a.anim);
		this.busyTicks = a.ticks;
		this.getNavigation().stop();
	}

	private void leap() {
		LivingEntity target = this.getTarget();
		if (target == null) return;
		Vec3 dir = target.position().subtract(this.position()).multiply(1, 0, 1).normalize();
		this.setDeltaMovement(dir.x * 0.75, 0.42, dir.z * 0.75);
		this.needsSync = true;
	}

	// ------------------------------------------------------------------ blinking

	private void startBlink(@Nullable Vec3 where, boolean scare) {
		if (where == null || this.blinkPhase > 0) return;
		this.act(Act.BLINK_OUT);
		this.busyTicks = 14;
		this.blinkPhase = 7;
		this.blinkTarget = where;
		this.blinkScare = scare && this.random.nextInt(3) == 0;
		this.blinkCooldown = 100 + this.random.nextInt(80);
		this.playSound(ModSounds.IMP_POOF_OUT, 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
	}

	private void finishBlink(ServerLevel level) {
		Vec3 from = this.position();
		Vec3 to = this.blinkTarget;
		this.blinkTarget = null;
		boolean moved = to != null && (this.randomTeleport(to.x, to.y + 2, to.z, false, s -> false)
				|| this.randomTeleport(to.x + this.random.nextInt(5) - 2, to.y + 2, to.z + this.random.nextInt(5) - 2, false, s -> false));
		puff(level, from);
		if (moved) puff(level, this.position());
		this.act(Act.BLINK_IN);
		this.playSound(ModSounds.IMP_POOF_IN, 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
		if (moved && this.blinkScare) {
			this.playSound(ModSounds.IMP_STING, 1.0F, 1.0F);
			this.playSound(ModSounds.IMP_GIGGLE, 1.0F, 1.0F);
		}
	}

	private static void puff(ServerLevel level, Vec3 at) {
		level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.5, at.z, 14, 0.25, 0.35, 0.25, 0.02);
		level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 0.5, at.z, 10, 0.2, 0.3, 0.2, 0.05);
		level.sendParticles(ParticleTypes.WITCH, at.x, at.y + 0.6, at.z, 8, 0.3, 0.3, 0.3, 0.05);
	}

	/** A nearby spot with little block light, to flee the torches to. */
	private @Nullable Vec3 findDarkSpot() {
		for (int i = 0; i < 16; i++) {
			double a = this.random.nextDouble() * Math.PI * 2;
			double r = 6 + this.random.nextInt(8);
			BlockPos p = BlockPos.containing(this.getX() + Math.cos(a) * r, this.getY(), this.getZ() + Math.sin(a) * r);
			if (this.level().getBrightness(LightLayer.BLOCK, p) < 7) return Vec3.atBottomCenterOf(p);
		}
		return null;
	}

	/** Melts into the shadows for good (sunrise / admin remove). */
	public void vanish(ServerLevel level) {
		puff(level, this.position());
		this.playSound(ModSounds.IMP_POOF_OUT, 1.0F, 1.0F);
		this.discard();
	}

	// ------------------------------------------------------------------ combat

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		if (this.blinkPhase > 0) return false;
		this.act(Act.ATTACK);
		this.busyTicks = 0;
		boolean hit = super.doHurtTarget(level, target);
		if (hit) {
			this.playSound(ModSounds.IMP_ATTACK, 1.0F, 1.0F);
			if (target instanceof Player p && this.random.nextInt(3) == 0) {
				p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0), this);   // shadows wash over your vision
			}
		}
		return hit;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (this.blinkPhase > 0 && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;    // you can't hit a shadow
		}
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt && !this.isDeadOrDying()) {
			this.triggerAnim(ACTIONS, Act.HURT.anim);
			// Often blinks away when struck, then comes back from a different side.
			if (source.getEntity() instanceof LivingEntity && this.random.nextInt(3) == 0) {
				this.blinkCooldown = 0;
				double a = this.random.nextDouble() * Math.PI * 2;
				this.startBlink(this.position().add(Math.cos(a) * 7, 0, Math.sin(a) * 7), false);
			}
		}
		return hurt;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
		super.dropCustomDeathLoot(level, source, killedByPlayer);
		if (killedByPlayer && this.random.nextInt(2) == 0) {
			this.spawnAtLocation(level, new ItemStack(ModItems.EMBER_SHARD));   // the glowing ember left behind
		}
	}

	@Override
	protected void tickDeath() {
		super.tickDeath();
		if (this.deathTime == 14 && this.level() instanceof ServerLevel level) {
			// Bursts apart into smoke.
			this.playSound(ModSounds.IMP_POOF_IN, 1.0F, 0.8F);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.5, this.getZ(), 30, 0.35, 0.4, 0.35, 0.05);
			level.sendParticles(ParticleTypes.SQUID_INK, this.getX(), this.getY() + 0.5, this.getZ(), 20, 0.3, 0.3, 0.3, 0.1);
			level.sendParticles(ParticleTypes.WITCH, this.getX(), this.getY() + 0.6, this.getZ(), 20, 0.4, 0.4, 0.4, 0.1);
		}
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return true;
	}

	// ------------------------------------------------------------------ sounds

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return this.random.nextInt(4) == 0 ? ModSounds.IMP_CRACKLE : ModSounds.IMP_GIGGLE;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 140;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return ModSounds.IMP_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return ModSounds.IMP_DEATH;
	}

	// ------------------------------------------------------------------ goals

	private class BusyGoal extends Goal {
		BusyGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			return ShadowImpEntity.this.busyTicks > 0 || ShadowImpEntity.this.blinkPhase > 0;
		}

		@Override
		public void start() {
			ShadowImpEntity.this.getNavigation().stop();
		}
	}

	// ------------------------------------------------------------------ animation

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<ShadowImpEntity>("movement", 4, test -> {
			if (this.isDeadOrDying()) return test.setAndContinue(DEATH);
			if (test.isMoving()) return test.setAndContinue(this.walkAnimation.speed() > 0.6F ? RUN : WALK);
			return test.setAndContinue(IDLE);
		}));
		controllers.add(new AnimationController<ShadowImpEntity>("blink", 0, test -> test.setAndContinue(BLINK)));
		AnimationController<ShadowImpEntity> actions = new AnimationController<ShadowImpEntity>(ACTIONS, 1, test -> PlayState.STOP);
		for (Act a : Act.values()) {
			actions.triggerableAnim(a.anim, a == Act.BLINK_OUT ? RawAnimation.begin().thenPlayAndHold(a.anim)
					: RawAnimation.begin().thenPlay(a.anim));
		}
		controllers.add(actions);
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return this.cache;
	}

	/** Spawns an imp 7 blocks in front of the player (admin panel); it giggles first. */
	public static @Nullable ShadowImpEntity spawnNear(ServerPlayer player) {
		ServerLevel level = player.level();
		Vec3 look = player.getLookAngle().multiply(1, 0, 1).normalize().scale(7);
		ShadowImpEntity imp = ModEntities.SHADOW_IMP.create(level, EntitySpawnReason.COMMAND);
		if (imp == null) return null;
		double x = player.getX() + look.x, z = player.getZ() + look.z;
		int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
		imp.snapTo(x, Math.min(y, player.getY() + 3), z, player.getYRot() + 180f, 0f);
		level.addFreshEntity(imp);
		puff(level, imp.position());
		imp.act(Act.BLINK_IN);
		imp.playSound(ModSounds.IMP_POOF_IN, 1.0F, 1.0F);
		imp.playSound(ModSounds.IMP_GIGGLE, 1.0F, 1.0F);
		return imp;
	}

	/** Removes every Shadow Imp in the loaded world. */
	public static int despawnAll(net.minecraft.server.MinecraftServer server) {
		int removed = 0;
		for (ServerLevel level : server.getAllLevels()) {
			for (ShadowImpEntity imp : level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(ShadowImpEntity.class), Entity::isAlive)) {
				imp.vanish(level);
				removed++;
			}
		}
		return removed;
	}
}
