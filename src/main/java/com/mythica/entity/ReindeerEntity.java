package com.mythica.entity;

import java.util.EnumSet;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.util.GeckoLibUtil;
import com.mythica.sound.ModSounds;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/**
 * Juniper, the sleigh reindeer who broke free when the sleigh crashed. She starts out lying
 * hurt in the snow with a bandaged leg; feed her a carrot, golden carrot, apple, cookie or
 * wheat and she gets back up and bonds with you. After that she follows you (sneak + use to
 * tell her to stay or follow), and you can ride her: WASD to steer, hold Space to charge a
 * magic leap, and she glides back down trailing sparkles. She can't be hurt (only /kill works).
 */
public class ReindeerEntity extends PathfinderMob implements GeoEntity, PlayerRideableJumping {
	public static final String NAME = "Juniper";

	private static final EntityDataAccessor<Boolean> DATA_INJURED = SynchedEntityData.defineId(ReindeerEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_STAYING = SynchedEntityData.defineId(ReindeerEntity.class, EntityDataSerializers.BOOLEAN);

	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
	private static final RawAnimation GALLOP = RawAnimation.begin().thenLoop("gallop");
	private static final RawAnimation INJURED = RawAnimation.begin().thenLoop("injured");
	private static final RawAnimation AIRBORNE = RawAnimation.begin().thenLoop("airborne");
	private static final RawAnimation BLINK = RawAnimation.begin().thenLoop("blink");
	private static final String ACTIONS = "actions";

	private enum Act {
		GET_UP("get_up", 32), HAPPY("happy", 26), REAR("rear", 30), EAT("eat", 48), NUZZLE("nuzzle", 28), SHAKE("shake", 20);

		final String anim;
		final int ticks;

		Act(String anim, int ticks) {
			this.anim = anim;
			this.ticks = ticks;
		}
	}

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private @Nullable UUID owner;
	private int busyTicks;
	private int fidgetIn = 200;
	private int jingleIn;
	private int hurtSnortIn = 60;
	/** Set by a rider's jump; applied on the next tick she's on the ground. */
	private float pendingLeap;
	/** True from a magic leap until she lands: she glides down slowly. */
	private boolean leaping;
	private int airTicks;
	/** Ticks until the happy head-toss after getting up. */
	private int happyLater;

	public ReindeerEntity(EntityType<? extends ReindeerEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 30.0)
				.add(Attributes.MOVEMENT_SPEED, 0.28)
				.add(Attributes.JUMP_STRENGTH, 0.9)
				.add(Attributes.STEP_HEIGHT, 1.1)
				.add(Attributes.FOLLOW_RANGE, 32.0)
				.add(Attributes.SAFE_FALL_DISTANCE, 64.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_INJURED, true);
		builder.define(DATA_STAYING, false);
	}

	public boolean isInjured() {
		return this.entityData.get(DATA_INJURED);
	}

	public void setInjured(boolean injured) {
		this.entityData.set(DATA_INJURED, injured);
	}

	public boolean isStaying() {
		return this.entityData.get(DATA_STAYING);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new BusyGoal());
		this.goalSelector.addGoal(3, new FollowOwnerGoal());
		this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7) {
			@Override
			public boolean canUse() {
				return !ReindeerEntity.this.isVehicle() && !ReindeerEntity.this.isStaying() && super.canUse();
			}
		});
		this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0F));
		this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
	}

	// ------------------------------------------------------------------ saving

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Injured", this.isInjured());
		output.putBoolean("Staying", this.isStaying());
		if (this.owner != null) output.putString("Owner", this.owner.toString());
		if (this.placedOnPurpose) output.putBoolean("PlacedOnPurpose", true);
	}

	/** Spawned by an egg, a command or a spawner (not a wild copy from early versions). */
	private boolean placedOnPurpose;

	@Override
	public net.minecraft.world.entity.@Nullable SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor level,
			net.minecraft.world.DifficultyInstance difficulty, EntitySpawnReason reason, net.minecraft.world.entity.@Nullable SpawnGroupData data) {
		this.placedOnPurpose = reason != EntitySpawnReason.NATURAL && reason != EntitySpawnReason.CHUNK_GENERATION;
		return super.finalizeSpawn(level, difficulty, reason, data);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.setInjured(input.getBooleanOr("Injured", true));
		this.placedOnPurpose = input.getBooleanOr("PlacedOnPurpose", false);
		this.entityData.set(DATA_STAYING, input.getBooleanOr("Staying", false));
		String o = input.getStringOr("Owner", "");
		try {
			this.owner = o.isEmpty() ? null : UUID.fromString(o);
		} catch (IllegalArgumentException e) {
			this.owner = null;
		}
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	private @Nullable Player getOwner() {
		return this.owner == null ? null : this.level().getPlayerByUUID(this.owner);
	}

	// ------------------------------------------------------------------ ticking

	@Override
	public void tick() {
		super.tick();
		Level level = this.level();
		// Early versions let reindeer spawn wild at the North Pole, making a herd of Junipers.
		// Unnamed, unbonded ones are just wild deer: turn them into one.
		if (this.tickCount == 5 && level instanceof ServerLevel server && !this.hasCustomName() && this.owner == null
				&& !this.placedOnPurpose) {
			this.becomeDeer(server);
			return;
		}
		int wasAir = this.airTicks;
		this.airTicks = this.onGround() || this.isInWater() ? 0 : this.airTicks + 1;
		if (this.onGround()) this.leaping = false;
		if (this.airTicks == 0 && wasAir > 10 && !level.isClientSide()) {
			// Soft snowy landing with a jangle of bells.
			this.playSound(ModSounds.REINDEER_LAND, 0.8F, 1.0F);
			((ServerLevel) level).sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY() + 0.1, this.getZ(), 25, 0.6, 0.1, 0.6, 0.08);
		}
		if (level.isClientSide()) {
			// Glowing sparkles drift off the antler tips; a trail while she leaps.
			if (!this.isInjured() && this.random.nextInt(10) == 0) {
				double yaw = this.yBodyRot * Mth.DEG_TO_RAD;
				double fx = -Mth.sin((float) yaw) * 0.5, fz = Mth.cos((float) yaw) * 0.5;
				level.addParticle(ParticleTypes.END_ROD, this.getX() + fx + (this.random.nextDouble() - 0.5) * 0.8,
						this.getY() + 2.2 + this.random.nextDouble() * 0.3, this.getZ() + fz + (this.random.nextDouble() - 0.5) * 0.8,
						0, 0.01, 0);
			}
			if (this.airTicks > 3) {
				for (int i = 0; i < 2; i++) {
					level.addParticle(ParticleTypes.END_ROD, this.getRandomX(0.6), this.getY() + 0.4 + this.random.nextDouble() * 0.8,
							this.getRandomZ(0.6), 0, -0.02, 0);
				}
				level.addParticle(ParticleTypes.SNOWFLAKE, this.getRandomX(0.8), this.getY() + 0.3, this.getRandomZ(0.8), 0, -0.05, 0);
			}
			if (this.isInjured() && this.random.nextInt(40) == 0) {
				level.addParticle(ParticleTypes.SNOWFLAKE, this.getRandomX(1.0), this.getY() + 0.6, this.getRandomZ(1.0), 0, 0.02, 0);
			}
			return;
		}
		if (this.busyTicks > 0) this.busyTicks--;
		if (this.isInjured()) {
			if (--this.hurtSnortIn <= 0) {
				this.playSound(ModSounds.REINDEER_HURT, 0.5F, 0.8F + this.random.nextFloat() * 0.2F);
				this.hurtSnortIn = 140 + this.random.nextInt(200);
			}
			return;
		}
		// Harness bells jingle as she trots.
		double speed = this.getDeltaMovement().horizontalDistance();
		if (speed > 0.03 && this.onGround()) {
			if (--this.jingleIn <= 0) {
				this.playSound(ModSounds.REINDEER_JINGLE, (float) Math.min(1.0, 0.35 + speed * 2.5), 0.95F + this.random.nextFloat() * 0.1F);
				this.jingleIn = speed > 0.18 ? 6 : 10 + this.random.nextInt(4);
			}
		} else if (!this.isVehicle() && this.busyTicks == 0 && --this.fidgetIn <= 0) {
			// Little idle moments: graze, shake the snow off, toss her head.
			int r = this.random.nextInt(3);
			Act a = r == 0 ? Act.EAT : r == 1 ? Act.SHAKE : Act.HAPPY;
			this.act(a);
			this.playSound(a == Act.EAT ? ModSounds.REINDEER_EAT : ModSounds.REINDEER_JINGLE, 0.7F, 1.0F);
			this.fidgetIn = 300 + this.random.nextInt(500);
		}
	}

	private void act(Act a) {
		this.triggerAnim(ACTIONS, a.anim);
		this.busyTicks = a.ticks;
		this.getNavigation().stop();
	}

	// ------------------------------------------------------------------ interaction

	private static boolean isTreat(ItemStack stack) {
		return stack.is(Items.CARROT) || stack.is(Items.GOLDEN_CARROT) || stack.is(Items.APPLE) || stack.is(Items.COOKIE)
				|| stack.is(Items.WHEAT) || stack.is(Items.SWEET_BERRIES);
	}

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (this.isInjured()) {
			if (!isTreat(stack)) {
				if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp) {
					sp.sendOverlayMessage(Component.literal(this.getName().getString() + " is hurt... maybe a carrot or a cookie would help her.")
							.withStyle(ChatFormatting.GOLD));
				}
				return hand == InteractionHand.MAIN_HAND ? InteractionResult.SUCCESS : InteractionResult.PASS;
			}
			if (!this.level().isClientSide()) {
				stack.consume(1, player);
				this.heal(player);
			}
			return InteractionResult.SUCCESS;
		}
		if (isTreat(stack) && (this.getHealth() < this.getMaxHealth() || player.isShiftKeyDown())) {
			if (!this.level().isClientSide()) {
				stack.consume(1, player);
				this.setHealth(this.getMaxHealth());
				this.act(Act.EAT);
				this.playSound(ModSounds.REINDEER_EAT, 1.0F, 1.0F);
				this.level().broadcastEntityEvent(this, (byte) 7);
			}
			return InteractionResult.SUCCESS;
		}
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		if (player.isShiftKeyDown()) {
			if (!this.level().isClientSide() && player instanceof ServerPlayer sp) {
				if (this.owner == null) this.owner = player.getUUID();
				boolean stay = !this.isStaying();
				this.entityData.set(DATA_STAYING, stay);
				this.act(Act.NUZZLE);
				this.playSound(ModSounds.REINDEER_AMBIENT, 1.0F, 1.1F);
				sp.sendOverlayMessage(Component.literal(stay ? this.getName().getString() + " will wait here." : this.getName().getString() + " will follow you.")
						.withStyle(ChatFormatting.GOLD));
			}
			return InteractionResult.SUCCESS;
		}
		if (!this.isVehicle() && !player.isPassenger()) {
			if (!this.level().isClientSide()) {
				if (this.owner == null) this.owner = player.getUUID();
				this.entityData.set(DATA_STAYING, false);
				this.busyTicks = 0;
				player.setYRot(this.getYRot());
				player.setXRot(this.getXRot());
				player.startRiding(this);
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}

	/** The rescue: she struggles up, tosses her head happily and bonds with the player. */
	private void heal(Player player) {
		this.setInjured(false);
		this.owner = player.getUUID();
		this.setHealth(this.getMaxHealth());
		this.act(Act.GET_UP);
		this.busyTicks = Act.GET_UP.ticks + Act.HAPPY.ticks;
		this.playSound(ModSounds.REINDEER_HEAL, 1.0F, 1.0F);
		this.playSound(ModSounds.REINDEER_EAT, 1.0F, 1.0F);
		this.level().broadcastEntityEvent(this, (byte) 7);
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 1.0, this.getZ(), 30, 0.6, 0.6, 0.6, 0.05);
		}
		this.happyLater = Act.GET_UP.ticks;
		if (player instanceof ServerPlayer sp) {
			sp.sendSystemMessage(Component.literal("✦ " + this.getName().getString() + " is back on her hooves! She'll follow you now. ")
					.withStyle(ChatFormatting.GOLD)
					.append(Component.literal("(Use: ride  ·  Sneak + use: stay/follow  ·  hold Space while riding: magic leap)")
							.withStyle(ChatFormatting.GRAY)));
		}
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!this.level().isClientSide() && this.happyLater > 0 && --this.happyLater == 0) {
			this.triggerAnim(ACTIONS, Act.HAPPY.anim);
			this.playSound(ModSounds.REINDEER_HAPPY, 1.0F, 1.0F);
			this.playSound(ModSounds.REINDEER_JINGLE, 1.0F, 1.0F);
		}
	}

	@Override
	public void handleEntityEvent(byte id) {
		if (id == 7) {
			for (int i = 0; i < 7; i++) {
				this.level().addParticle(ParticleTypes.HEART, this.getRandomX(1.0), this.getRandomY() + 0.5, this.getRandomZ(1.0),
						this.random.nextGaussian() * 0.02, this.random.nextGaussian() * 0.02, this.random.nextGaussian() * 0.02);
			}
		} else {
			super.handleEntityEvent(id);
		}
	}

	// ------------------------------------------------------------------ riding

	@Override
	public @Nullable LivingEntity getControllingPassenger() {
		return !this.isInjured() && this.getFirstPassenger() instanceof Player p ? p : super.getControllingPassenger();
	}

	@Override
	protected void tickRidden(Player controller, Vec3 riddenInput) {
		super.tickRidden(controller, riddenInput);
		Vec2 rot = new Vec2(controller.getXRot() * 0.5F, controller.getYRot());
		this.setRot(rot.y, rot.x);
		this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
		if (this.isLocalInstanceAuthoritative() && this.onGround()) {
			if (this.pendingLeap > 0.0F) {
				this.executeLeap(this.pendingLeap, riddenInput);
			}
			this.pendingLeap = 0.0F;
		}
	}

	@Override
	protected Vec3 getRiddenInput(Player controller, Vec3 selfInput) {
		float sideways = controller.xxa * 0.5F;
		float forward = controller.zza;
		if (forward <= 0.0F) forward *= 0.25F;
		return new Vec3(sideways, 0.0, forward);
	}

	@Override
	protected float getRiddenSpeed(Player controller) {
		return (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED) * (this.leaping ? 1.25F : 1.0F);
	}

	private void executeLeap(float amount, Vec3 input) {
		double impulse = this.getJumpPower(amount);
		Vec3 m = this.getDeltaMovement();
		this.setDeltaMovement(m.x, impulse, m.z);
		this.needsSync = true;
		this.leaping = true;
		if (input.z > 0.0) {
			float sin = Mth.sin(this.getYRot() * Mth.DEG_TO_RAD);
			float cos = Mth.cos(this.getYRot() * Mth.DEG_TO_RAD);
			this.setDeltaMovement(this.getDeltaMovement().add(-0.6F * sin * amount, 0.0, 0.6F * cos * amount));
		}
	}

	@Override
	public void travel(Vec3 input) {
		super.travel(input);
		// Magic glide: after a leap she drifts down gently instead of dropping.
		if (this.leaping && !this.onGround() && !this.isInWater()) {
			Vec3 m = this.getDeltaMovement();
			if (m.y < -0.12) this.setDeltaMovement(m.x, -0.12, m.z);
		}
	}

	@Override
	public void onPlayerJump(int jumpAmount) {
		if (this.isInjured()) return;
		this.pendingLeap = jumpAmount < 0 ? 0.0F : this.getPlayerJumpPendingScale(jumpAmount);
	}

	@Override
	public boolean canJump() {
		return !this.isInjured();
	}

	@Override
	public void handleStartJump(int jumpScale) {
		this.playSound(ModSounds.REINDEER_LEAP, 1.0F, 1.0F);
		if (jumpScale >= 90) this.triggerAnim(ACTIONS, Act.REAR.anim);
	}

	@Override
	public void handleStopJump() {
	}

	@Override
	protected void positionRider(Entity passenger, Entity.MoveFunction moveFunction) {
		super.positionRider(passenger, moveFunction);
		if (passenger instanceof LivingEntity living) living.yBodyRot = this.yBodyRot;
	}

	@Override
	public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource source) {
		return false;
	}

	// ------------------------------------------------------------------ damage

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		// She can't be hurt; only /kill (or the void) removes her.
		if (!source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;
		}
		return super.hurtServer(level, source, damage);
	}

	// ------------------------------------------------------------------ sounds

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return this.isInjured() ? null : ModSounds.REINDEER_AMBIENT;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 240;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return ModSounds.REINDEER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return ModSounds.REINDEER_HURT;
	}

	// ------------------------------------------------------------------ goals

	private class BusyGoal extends Goal {
		BusyGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP, Goal.Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return ReindeerEntity.this.isInjured() || (ReindeerEntity.this.busyTicks > 0 && !ReindeerEntity.this.isVehicle());
		}

		@Override
		public void start() {
			ReindeerEntity.this.getNavigation().stop();
		}
	}

	/** Trots after her owner; catches up by magic if she's left far behind. */
	private class FollowOwnerGoal extends Goal {
		private @Nullable Player target;
		private int repath;

		FollowOwnerGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			ReindeerEntity r = ReindeerEntity.this;
			if (r.isInjured() || r.isStaying() || r.isVehicle()) return false;
			Player o = r.getOwner();
			if (o == null || o.isSpectator() || r.distanceToSqr(o) < 6 * 6) return false;
			this.target = o;
			return true;
		}

		@Override
		public boolean canContinueToUse() {
			ReindeerEntity r = ReindeerEntity.this;
			return this.target != null && this.target.isAlive() && !r.isStaying() && !r.isVehicle() && r.distanceToSqr(this.target) > 3 * 3;
		}

		@Override
		public void start() {
			this.repath = 0;
		}

		@Override
		public void stop() {
			this.target = null;
			ReindeerEntity.this.getNavigation().stop();
		}

		@Override
		public void tick() {
			ReindeerEntity r = ReindeerEntity.this;
			if (this.target == null) return;
			r.getLookControl().setLookAt(this.target, 10.0F, r.getMaxHeadXRot());
			if (--this.repath > 0) return;
			this.repath = 10;
			double d2 = r.distanceToSqr(this.target);
			if (d2 > 28 * 28 && !this.target.isPassenger()) {
				this.teleportNear(this.target);
			} else {
				r.getNavigation().moveTo(this.target, d2 > 12 * 12 ? 1.6 : 1.1);
			}
		}

		private void teleportNear(Player p) {
			ReindeerEntity r = ReindeerEntity.this;
			for (int i = 0; i < 12; i++) {
				int x = Mth.floor(p.getX()) + r.random.nextInt(7) - 3;
				int z = Mth.floor(p.getZ()) + r.random.nextInt(7) - 3;
				if (Math.abs(x - p.getX()) < 2 && Math.abs(z - p.getZ()) < 2) continue;
				for (int dy = 2; dy >= -2; dy--) {
					BlockPos pos = new BlockPos(x, Mth.floor(p.getY()) + dy, z);
					if (r.level().getBlockState(pos.below()).isSolid() && r.level().noCollision(r, r.getBoundingBox().move(
							Vec3.atBottomCenterOf(pos).subtract(r.position())))) {
						r.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, r.getYRot(), r.getXRot());
						r.getNavigation().stop();
						if (r.level() instanceof ServerLevel level) {
							level.sendParticles(ParticleTypes.END_ROD, r.getX(), r.getY() + 1, r.getZ(), 20, 0.5, 0.6, 0.5, 0.05);
						}
						r.playSound(ModSounds.REINDEER_LAND, 0.8F, 1.0F);
						return;
					}
				}
			}
		}
	}

	// ------------------------------------------------------------------ animation

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<ReindeerEntity>("movement", 5, test -> {
			if (this.isInjured()) return test.setAndContinue(INJURED);
			if (this.airTicks > 4) return test.setAndContinue(AIRBORNE);
			if (test.isMoving()) return test.setAndContinue(this.walkAnimation.speed() > 0.75F ? GALLOP : WALK);
			return test.setAndContinue(IDLE);
		}));
		controllers.add(new AnimationController<ReindeerEntity>("blink", 0, test -> test.setAndContinue(BLINK)));
		AnimationController<ReindeerEntity> actions = new AnimationController<ReindeerEntity>(ACTIONS, 3, test -> PlayState.STOP);
		for (Act a : Act.values()) {
			actions.triggerableAnim(a.anim, RawAnimation.begin().thenPlay(a.anim));
		}
		controllers.add(actions);
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return this.cache;
	}

	private void becomeDeer(ServerLevel level) {
		DeerEntity deer = ModEntities.DEER.create(level, EntitySpawnReason.CONVERSION);
		if (deer != null) {
			deer.snapTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0f);
			deer.finalizeSpawn(level, level.getCurrentDifficultyAt(this.blockPosition()), EntitySpawnReason.CONVERSION, null);
			deer.setPersistenceRequired();
			level.addFreshEntity(deer);
		}
		this.discard();
	}

	/** Spawns Juniper lying hurt in the snow 4 blocks in front of the player (admin panel). */
	public static @Nullable ReindeerEntity spawnNear(ServerPlayer player) {
		ServerLevel level = player.level();
		Vec3 look = player.getLookAngle().multiply(1, 0, 1).normalize().scale(4);
		ReindeerEntity r = ModEntities.REINDEER.create(level, EntitySpawnReason.COMMAND);
		if (r == null) return null;
		r.snapTo(player.getX() + look.x, player.getY(), player.getZ() + look.z, player.getYRot() + 160f, 0f);
		r.setCustomName(Component.literal(NAME));
		level.addFreshEntity(r);
		level.sendParticles(ParticleTypes.SNOWFLAKE, r.getX(), r.getY() + 0.5, r.getZ(), 30, 0.8, 0.3, 0.8, 0.05);
		return r;
	}

	/** Removes every reindeer in the loaded world. */
	public static int despawnAll(net.minecraft.server.MinecraftServer server) {
		int removed = 0;
		for (ServerLevel level : server.getAllLevels()) {
			for (ReindeerEntity r : level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(ReindeerEntity.class), Entity::isAlive)) {
				r.ejectPassengers();
				level.sendParticles(ParticleTypes.END_ROD, r.getX(), r.getY() + 1, r.getZ(), 20, 0.5, 0.6, 0.5, 0.05);
				r.discard();
				removed++;
			}
		}
		return removed;
	}
}
