package com.mythica.entity;

import org.jspecify.annotations.Nullable;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.util.GeckoLibUtil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Shadow Crow: one of Krampus's crows. Red-eyed, bell-collared, its wing tips smouldering. It
 * circles high over its target, then dives with talons out, strikes and pulls back up. It
 * steers itself (no pathfinding), fast enough to keep up with a flying sleigh, and leads a
 * moving target. Fragile: a single snowball knocks it out of the sky.
 */
public class ShadowCrowEntity extends Monster implements GeoEntity {
	public static final String STORY_TAG = "mythica_story_crow";
	private static final EntityDataAccessor<Boolean> DATA_DIVING = SynchedEntityData.defineId(ShadowCrowEntity.class, EntityDataSerializers.BOOLEAN);
	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation FLY = RawAnimation.begin().thenLoop("fly");
	private static final RawAnimation GLIDE = RawAnimation.begin().thenLoop("glide");
	private static final RawAnimation DIVE = RawAnimation.begin().thenLoop("dive");
	private static final String ACTIONS = "actions";

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private int diveIn = 40;
	private int retreat;
	private int diveTicks;
	private float orbit;
	private @Nullable Vec3 lastTargetPos;
	private Vec3 targetVel = Vec3.ZERO;
	/** How fast it flies (the sleigh chase turns this up). */
	private double pace = 1.0;

	public ShadowCrowEntity(EntityType<? extends ShadowCrowEntity> type, Level level) {
		super(type, level);
		this.setNoGravity(true);
		this.xpReward = 3;
		this.orbit = this.random.nextFloat() * Mth.TWO_PI;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 6.0)
				.add(Attributes.ATTACK_DAMAGE, 3.0)
				.add(Attributes.FOLLOW_RANGE, 48.0)
				.add(Attributes.FLYING_SPEED, 0.4F);
	}

	@Override
	protected void registerGoals() {
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_DIVING, false);
	}

	public boolean isDiving() {
		return this.entityData.get(DATA_DIVING);
	}

	public void setPace(double pace) {
		this.pace = pace;
	}

	@Override
	public void travel(Vec3 input) {
		this.move(MoverType.SELF, this.getDeltaMovement());
	}

	@Override
	protected void checkFallDamage(double ya, boolean onGround, BlockState onState, BlockPos pos) {
	}

	@Override
	public void tick() {
		super.tick();
		Level level = this.level();
		if (level.isClientSide()) {
			if (this.random.nextInt(4) == 0) {
				level.addParticle(this.random.nextBoolean() ? ParticleTypes.SMOKE : ParticleTypes.SMALL_FLAME,
						this.getRandomX(0.6), this.getY() + 0.3, this.getRandomZ(0.6), 0, 0.01, 0);
			}
			return;
		}
		this.steer();
	}

	/** Circle, dive, strike, pull up. */
	private void steer() {
		LivingEntity target = this.getTarget();
		Vec3 pos = this.position();
		Vec3 goal;
		double speed;
		if (target == null || !target.isAlive()) {
			// Nobody to bother: slow circles where it is, drifting down to perch.
			this.entityData.set(DATA_DIVING, false);
			this.orbit += 0.03F;
			goal = pos.add(Mth.cos(this.orbit) * 3, this.onGround() ? 0 : -0.3, Mth.sin(this.orbit) * 3);
			speed = this.onGround() ? 0 : 0.15;
		} else {
			Vec3 tp = target.position().add(0, target.getBbHeight() * 0.6, 0);
			if (this.lastTargetPos != null) this.targetVel = this.targetVel.scale(0.6).add(tp.subtract(this.lastTargetPos).scale(0.4));
			this.lastTargetPos = tp;
			if (this.retreat > 0) {
				this.retreat--;
				this.entityData.set(DATA_DIVING, false);
				goal = tp.add(this.targetVel.scale(20)).add(Mth.cos(this.orbit) * 8, 7, Mth.sin(this.orbit) * 8);
				speed = 0.55;
			} else if (this.isDiving()) {
				this.diveTicks++;
				goal = tp.add(this.targetVel.scale(4));
				speed = 0.8;
				if (this.distanceToSqr(tp) < 2.2 * 2.2) {
					if (this.level() instanceof ServerLevel sl) this.doHurtTarget(sl, target);
					this.caw();
					this.pullUp();
				} else if (this.diveTicks > 70) {
					this.pullUp();
				}
			} else {
				this.orbit += 0.06F;
				goal = tp.add(this.targetVel.scale(10)).add(Mth.cos(this.orbit) * 6, 5, Mth.sin(this.orbit) * 6);
				speed = 0.45;
				if (--this.diveIn <= 0) {
					this.entityData.set(DATA_DIVING, true);
					this.diveTicks = 0;
					this.playSound(SoundEvents.PHANTOM_SWOOP, 1.0F, 1.4F);
				}
			}
			speed += this.targetVel.length();
		}
		speed *= this.pace;
		Vec3 d = goal.subtract(pos);
		double len = d.length();
		Vec3 want = len < 0.01 ? Vec3.ZERO : d.scale(Math.min(speed, len) / len);
		Vec3 v = this.getDeltaMovement().scale(0.8).add(want.scale(0.2 + (this.isDiving() ? 0.15 : 0)));
		this.setDeltaMovement(v);
		if (v.horizontalDistanceSqr() > 1.0E-4) {
			float yaw = (float) (Mth.atan2(-v.x, v.z) * Mth.RAD_TO_DEG);
			this.setYRot(yaw);
			this.yBodyRot = yaw;
			this.yHeadRot = yaw;
		}
		if (this.tickCount % 12 == 0 && !this.onGround()) this.playSound(SoundEvents.PHANTOM_FLAP, 0.4F, 1.6F);
	}

	private void pullUp() {
		this.entityData.set(DATA_DIVING, false);
		this.retreat = 25 + this.random.nextInt(15);
		this.diveIn = 40 + this.random.nextInt(50);
		this.orbit = this.random.nextFloat() * Mth.TWO_PI;
	}

	public void caw() {
		this.triggerAnim(ACTIONS, "caw");
		this.playSound(SoundEvents.PARROT_AMBIENT, 1.2F, 0.45F + this.random.nextFloat() * 0.1F);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.getDirectEntity() instanceof Snowball) damage = Math.max(damage, 10.0F);   // one snowball: down it goes
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt && this.isAlive()) {
			this.triggerAnim(ACTIONS, "hurt");
			this.pullUp();
		}
		return hurt;
	}

	@Override
	public void die(DamageSource source) {
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.3, this.getZ(), 15, 0.3, 0.3, 0.3, 0.03);
			level.sendParticles(ParticleTypes.SMALL_FLAME, this.getX(), this.getY() + 0.3, this.getZ(), 8, 0.3, 0.3, 0.3, 0.03);
		}
		super.die(source);
		if (this.entityTags().contains(STORY_TAG)) this.discard();
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		boolean hit = super.doHurtTarget(level, target);
		if (hit) this.playSound(SoundEvents.PHANTOM_BITE, 1.0F, 1.3F);
		return hit;
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return SoundEvents.PARROT_AMBIENT;
	}

	@Override
	public float getVoicePitch() {
		return 0.45F + this.random.nextFloat() * 0.1F;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.PARROT_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.PARROT_DEATH;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 128 * 128;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<ShadowCrowEntity>("movement", 4, test -> {
			if (this.isDiving()) return test.setAndContinue(DIVE);
			if (this.onGround() && this.getDeltaMovement().lengthSqr() < 0.002) return test.setAndContinue(IDLE);
			return test.setAndContinue(this.getDeltaMovement().y < -0.05 ? GLIDE : FLY);
		}));
		AnimationController<ShadowCrowEntity> actions = new AnimationController<ShadowCrowEntity>(ACTIONS, 2, test -> PlayState.STOP);
		actions.triggerableAnim("caw", RawAnimation.begin().thenPlay("caw"));
		actions.triggerableAnim("hurt", RawAnimation.begin().thenPlay("hurt"));
		controllers.add(actions);
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return this.cache;
	}
}
