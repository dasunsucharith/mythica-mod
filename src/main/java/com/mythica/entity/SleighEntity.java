package com.mythica.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import com.mythica.sound.ModSounds;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Santa's sleigh in the Prologue. Two lives:
 *
 * <ul>
 * <li>Flying: launched with {@link #launch}, it streaks across the night sky on its own
 * (no reindeer, the magic sputtering), then tumbles down and disappears beyond the trees.
 * It's never saved; the story builds the wreck where it "landed".</li>
 * <li>Crashed: the wreck at the crash site, half buried, smoking and sparking. Saved with
 * the world; can't be hurt or pushed.</li>
 * </ul>
 */
public class SleighEntity extends Entity implements GeoEntity {
	public static final int MODE_FLYING = 0, MODE_FALLING = 1, MODE_CRASHED = 2;

	private static final EntityDataAccessor<Integer> DATA_MODE = SynchedEntityData.defineId(SleighEntity.class, EntityDataSerializers.INT);

	private static final RawAnimation FLY = RawAnimation.begin().thenLoop("fly");
	private static final RawAnimation TUMBLE = RawAnimation.begin().thenLoop("tumble");
	private static final RawAnimation CRASHED = RawAnimation.begin().thenPlayAndHold("crashed");

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	/** Flight path: from, to, and how many ticks the whole trip takes. Not saved. */
	private Vec3 from = Vec3.ZERO;
	private Vec3 to = Vec3.ZERO;
	private int duration = 1;
	private int flightTicks;

	public SleighEntity(EntityType<? extends SleighEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	/**
	 * Starts a flight from {@code from} to {@code to} taking {@code ticks}: level at first,
	 * then losing height faster and faster (the magic giving out) until it comes down at
	 * {@code to}. The story usually removes it before it lands, out of sight.
	 */
	public void launch(Vec3 from, Vec3 to, int ticks) {
		this.from = from;
		this.to = to;
		this.duration = Math.max(1, ticks);
		this.flightTicks = 0;
		this.setPos(from);
		this.setMode(MODE_FLYING);
		this.faceAlong(to.subtract(from));
	}

	/** Where the sleigh is {@code f} (0-1) of the way along its path. */
	private Vec3 pathAt(float f) {
		double x = Mth.lerp(f, this.from.x, this.to.x);
		double z = Mth.lerp(f, this.from.z, this.to.z);
		double drop = f < 0.4f ? 0.08 * f / 0.4f : 0.08 + 0.92 * Math.pow((f - 0.4f) / 0.6f, 2);
		return new Vec3(x, Mth.lerp(drop, this.from.y, this.to.y), z);
	}

	public float progress() {
		return Math.min(1f, this.flightTicks / (float) this.duration);
	}

	private void faceAlong(Vec3 v) {
		float yaw = (float) (Mth.atan2(-v.x, v.z) * Mth.RAD_TO_DEG);
		this.setYRot(yaw);
		this.yRotO = yaw;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_MODE, MODE_CRASHED);
	}

	public int getMode() {
		return this.entityData.get(DATA_MODE);
	}

	public void setMode(int mode) {
		this.entityData.set(DATA_MODE, mode);
	}

	public boolean isFlightOver() {
		return this.isRemoved() || this.flightTicks >= this.duration;
	}

	@Override
	public void tick() {
		super.tick();
		int mode = this.getMode();
		if (this.level().isClientSide()) {
			this.clientEffects(mode);
			return;
		}
		ServerLevel level = (ServerLevel) this.level();
		if (mode == MODE_CRASHED) {
			if (this.tickCount % 60 == 0) {
				level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.SLEIGH_SMOLDER, SoundSource.AMBIENT, 0.6F, 1.0F);
			}
			return;
		}

		// Flying or falling: follow the scripted path. Landed: gone (the story builds the wreck).
		if (this.flightTicks >= this.duration) {
			this.discard();
			return;
		}
		this.flightTicks++;
		float f = this.progress();
		if (this.getMode() == MODE_FLYING && f > 0.45f) {
			this.setMode(MODE_FALLING);
			level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.SLEIGH_SPUTTER, SoundSource.AMBIENT, 4.0F, 0.8F);
		} else if (this.getMode() == MODE_FLYING && this.flightTicks % 25 == 0) {
			level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.SLEIGH_SPUTTER, SoundSource.AMBIENT, 3.0F, 1.0F);
		}
		Vec3 next = this.pathAt(f);
		this.faceAlong(next.subtract(this.position()));
		this.setPos(next);
	}

	/** Sparkles behind a flying sleigh; smoke and sparks off the wreck. Client side only. */
	private void clientEffects(int mode) {
		Level level = this.level();
		var r = this.random;
		if (mode == MODE_CRASHED) {
			if (this.tickCount % 3 == 0) {
				level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true,
						this.getX() + (r.nextDouble() - 0.5) * 1.5, this.getY() + 0.6, this.getZ() + (r.nextDouble() - 0.5) * 1.5,
						0.0, 0.05, 0.0);
			}
			if (r.nextInt(6) == 0) {
				level.addParticle(ParticleTypes.ELECTRIC_SPARK, this.getX() + (r.nextDouble() - 0.5) * 2,
						this.getY() + 0.5 + r.nextDouble(), this.getZ() + (r.nextDouble() - 0.5) * 2, 0, 0.05, 0);
			}
			if (r.nextInt(10) == 0) {
				level.addParticle(ParticleTypes.END_ROD, this.getX() + (r.nextDouble() - 0.5) * 2,
						this.getY() + 0.6, this.getZ() + (r.nextDouble() - 0.5) * 2, 0, 0.03, 0);
			}
			return;
		}
		// A golden trail, and once it's falling, smoke pouring off it.
		for (int i = 0; i < 3; i++) {
			level.addAlwaysVisibleParticle(ParticleTypes.END_ROD, true,
					this.getX() + (r.nextDouble() - 0.5) * 1.5, this.getY() + 0.4 + r.nextDouble() * 0.6,
					this.getZ() + (r.nextDouble() - 0.5) * 1.5, 0, 0, 0);
		}
		if (r.nextInt(2) == 0) {
			level.addAlwaysVisibleParticle(ParticleTypes.FIREWORK, true, this.getX(), this.getY() + 0.5, this.getZ(),
					(r.nextDouble() - 0.5) * 0.2, (r.nextDouble() - 0.5) * 0.2, (r.nextDouble() - 0.5) * 0.2);
		}
		if (mode == MODE_FALLING || r.nextInt(5) == 0) {
			level.addAlwaysVisibleParticle(ParticleTypes.LARGE_SMOKE, true, this.getX(), this.getY() + 0.5, this.getZ(), 0, 0.02, 0);
		}
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 320 * 320;   // visible across the sky
	}

	@Override
	public boolean shouldBeSaved() {
		return this.getMode() == MODE_CRASHED && super.shouldBeSaved();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		this.setMode(input.getIntOr("Mode", MODE_CRASHED));
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		output.putInt("Mode", this.getMode());
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<SleighEntity>("main", 6, test -> switch (this.getMode()) {
			case MODE_FLYING -> test.setAndContinue(FLY);
			case MODE_FALLING -> test.setAndContinue(TUMBLE);
			default -> test.setAndContinue(CRASHED);
		}));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return this.cache;
	}
}
