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
 * <li>Ready (Chapter 4): repaired and parked, glowing, waiting for you to climb in
 * (right-click it).</li>
 * <li>Riding (Chapter 4): the story steers it with {@link #steer} every tick, with the hero in
 * the seat, Pip at the reins and Chico on the sack. {@link #shake} rocks it when it's hit.</li>
 * </ul>
 */
public class SleighEntity extends Entity implements GeoEntity {
	public static final int MODE_FLYING = 0, MODE_FALLING = 1, MODE_CRASHED = 2, MODE_READY = 3, MODE_RIDING = 4;
	/** Someone climbed into a ready sleigh (the story takes it from there). */
	public static java.util.function.BiConsumer<SleighEntity, net.minecraft.world.entity.player.Player> ON_BOARD = (s, p) -> {
	};
	private static final EntityDataAccessor<Integer> DATA_SHAKE = SynchedEntityData.defineId(SleighEntity.class, EntityDataSerializers.INT);

	private static final EntityDataAccessor<Integer> DATA_MODE = SynchedEntityData.defineId(SleighEntity.class, EntityDataSerializers.INT);

	private static final RawAnimation FLY = RawAnimation.begin().thenLoop("fly");
	private static final RawAnimation TUMBLE = RawAnimation.begin().thenLoop("tumble");
	private static final RawAnimation CRASHED = RawAnimation.begin().thenPlayAndHold("crashed");
	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation RIDE = RawAnimation.begin().thenLoop("ride");
	private static final RawAnimation SHAKE = RawAnimation.begin().thenLoop("shake");

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	/** Flight path: from, to, and how many ticks the whole trip takes. Not saved. */
	private Vec3 from = Vec3.ZERO;
	private Vec3 to = Vec3.ZERO;
	private int duration = 0;          // 0: never launched (a story-placed sleigh)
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
		return this.duration <= 0 ? 1f : Math.min(1f, this.flightTicks / (float) this.duration);
	}

	private void faceAlong(Vec3 v) {
		float yaw = (float) (Mth.atan2(-v.x, v.z) * Mth.RAD_TO_DEG);
		this.setYRot(yaw);
		this.yRotO = yaw;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_MODE, MODE_CRASHED);
		builder.define(DATA_SHAKE, 0);
	}

	public int getMode() {
		return this.entityData.get(DATA_MODE);
	}

	public void setMode(int mode) {
		this.entityData.set(DATA_MODE, mode);
	}

	/** Rocks the sleigh for a moment (hit by a crow, a near miss). */
	public void shake(int ticks) {
		this.entityData.set(DATA_SHAKE, Math.max(this.entityData.get(DATA_SHAKE), ticks));
	}

	public int getShake() {
		return this.entityData.get(DATA_SHAKE);
	}

	/** Smooth movement on screen: glide between the server's updates (like a boat) instead of snapping. */
	@Override
	protected net.minecraft.world.entity.InterpolationHandler createInterpolationHandler() {
		return net.minecraft.world.entity.LinearInterpolationHandler.create(this, 3);
	}

	/** Riding: moves to {@code to} this tick, facing the way it's going, banking into turns. */
	public void steer(Vec3 to) {
		Vec3 step = to.subtract(this.position());
		if (step.horizontalDistanceSqr() > 1.0E-4) {
			float yaw = (float) (Mth.atan2(-step.x, step.z) * Mth.RAD_TO_DEG);
			this.setYRot(yaw);
		}
		this.setXRot((float) Mth.clamp(-Math.atan2(step.y, Math.max(0.05, step.horizontalDistance())) * Mth.RAD_TO_DEG, -25, 25));
		this.setPos(to);
	}

	// ------------------------------------------------------------------ riding

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		int mode = this.getMode();
		return (mode == MODE_READY || mode == MODE_RIDING) && this.getPassengers().size() < 4;
	}

	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, net.minecraft.world.entity.EntityDimensions dimensions, float scale) {
		// in the world +Z is forward at yaw 0: the hero's seat at the back, Pip up front at the
		// reins (or, with Santa driving, squeezed in by the hero), Chico on the sack
		boolean santa = this.getPassengers().stream().anyMatch(p -> p instanceof SantaEntity);
		Vec3 seat;
		if (passenger instanceof SantaEntity) seat = new Vec3(0, 0.45, 0.85);
		else if (passenger instanceof net.minecraft.world.entity.player.Player) seat = santa ? new Vec3(-0.35, 0.5, -0.7) : new Vec3(0, 0.5, -0.7);
		else if (passenger instanceof PipEntity) seat = santa ? new Vec3(0.4, 0.5, -0.7) : new Vec3(0, 0.55, 0.9);
		else seat = new Vec3(0.3, 0.8, 0.15);
		return seat.yRot(-this.getYRot() * Mth.DEG_TO_RAD);
	}

	@Override
	protected void positionRider(Entity passenger, Entity.MoveFunction move) {
		super.positionRider(passenger, move);
		if (passenger instanceof net.minecraft.world.entity.player.Player) return;
		passenger.setYRot(this.getYRot());
		passenger.setYHeadRot(this.getYRot());
		passenger.setYBodyRot(this.getYRot());
	}

	@Override
	public net.minecraft.world.InteractionResult interact(net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand, Vec3 location) {
		if (this.getMode() != MODE_READY || player.isSecondaryUseActive()) return net.minecraft.world.InteractionResult.PASS;
		if (!this.level().isClientSide()) ON_BOARD.accept(this, player);
		return net.minecraft.world.InteractionResult.SUCCESS;
	}

	@Override
	public boolean isPickable() {
		return this.getMode() == MODE_READY;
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
		int shake = this.entityData.get(DATA_SHAKE);
		if (shake > 0) this.entityData.set(DATA_SHAKE, shake - 1);
		if (mode == MODE_READY) {
			if (this.tickCount % 80 == 0) level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.REINDEER_JINGLE, SoundSource.AMBIENT, 0.5F, 1.2F);
			return;
		}
		if (mode == MODE_RIDING) {
			if (this.tickCount % 18 == 0) level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.REINDEER_JINGLE, SoundSource.NEUTRAL, 1.0F, 1.0F);
			return;
		}
		if (mode == MODE_CRASHED) {
			if (this.tickCount % 60 == 0) {
				level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.SLEIGH_SMOLDER, SoundSource.AMBIENT, 0.6F, 1.0F);
			}
			return;
		}

		// Flying or falling: follow the scripted path. Landed: gone (the story builds the wreck).
		// (No path at all: the story is steering this one itself, as in Chapter 4's crash.)
		if (this.duration <= 0) return;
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
		if (mode == MODE_READY) {
			if (r.nextInt(3) == 0) {
				level.addParticle(ParticleTypes.END_ROD, this.getX() + (r.nextDouble() - 0.5) * 2.4, this.getY() + 0.3 + r.nextDouble() * 1.2,
						this.getZ() + (r.nextDouble() - 0.5) * 2.4, 0, 0.02, 0);
			}
			return;
		}
		if (mode == MODE_RIDING) {
			Vec3 back = Vec3.directionFromRotation(0, this.getYRot()).scale(-1.6);
			for (int i = 0; i < 2; i++) {
				level.addAlwaysVisibleParticle(ParticleTypes.END_ROD, true, this.getX() + back.x + (r.nextDouble() - 0.5),
						this.getY() + 0.3 + r.nextDouble() * 0.5, this.getZ() + back.z + (r.nextDouble() - 0.5), 0, -0.02, 0);
			}
			if (r.nextInt(3) == 0) {
				level.addAlwaysVisibleParticle(ParticleTypes.FIREWORK, true, this.getX() + back.x, this.getY() + 0.4, this.getZ() + back.z,
						(r.nextDouble() - 0.5) * 0.1, -0.05, (r.nextDouble() - 0.5) * 0.1);
			}
			if (this.getShake() > 0) {
				level.addParticle(ParticleTypes.SMOKE, this.getX() + (r.nextDouble() - 0.5) * 2, this.getY() + 0.8, this.getZ() + (r.nextDouble() - 0.5) * 2, 0, 0.05, 0);
			}
			return;
		}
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
		int mode = this.getMode();
		return (mode == MODE_CRASHED || mode == MODE_READY || mode == MODE_RIDING) && super.shouldBeSaved();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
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
			case MODE_RIDING -> test.setAndContinue(this.getShake() > 0 ? SHAKE : RIDE);
			case MODE_READY -> test.setAndContinue(IDLE);
			case MODE_FALLING -> test.setAndContinue(TUMBLE);
			default -> test.setAndContinue(CRASHED);
		}));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return this.cache;
	}
}
