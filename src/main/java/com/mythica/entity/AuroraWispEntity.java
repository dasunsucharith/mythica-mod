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

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Aurora Wisp: a little glowing spirit of the northern lights, in four colours (green, teal,
 * violet, rose). Wild ones come out at night at the North Pole, bob about, and come over to
 * say hello (a happy spin) when you're near; they fade at dawn and squeak away if hit.
 *
 * <p>The story can take one over with {@link #guide}: it then flies straight to that point,
 * fast and through anything (the sleigh flight in Chapter 4).
 */
public class AuroraWispEntity extends PathfinderMob implements GeoEntity {
	public static final String[] COLOURS = {"green", "teal", "violet", "rose"};
	private static final EntityDataAccessor<Integer> DATA_COLOUR = SynchedEntityData.defineId(AuroraWispEntity.class, EntityDataSerializers.INT);

	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation FLY = RawAnimation.begin().thenLoop("fly");
	private static final RawAnimation BLINK = RawAnimation.begin().thenLoop("blink");
	private static final String ACTIONS = "actions";

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private boolean nocturnal;
	private boolean story;
	private @Nullable Vec3 guide;
	private int busyTicks;
	private int greetCooldown = 100;

	public AuroraWispEntity(EntityType<? extends AuroraWispEntity> type, Level level) {
		super(type, level);
		this.moveControl = new FlyingMoveControl<>(this, 20, true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 4.0)
				.add(Attributes.FLYING_SPEED, 0.14F)
				.add(Attributes.MOVEMENT_SPEED, 0.14F)
				.add(Attributes.FOLLOW_RANGE, 24.0);
	}

	/** Natural spawns: night at the North Pole, under open sky, a few at a time. */
	public static boolean checkSpawnRules(EntityType<AuroraWispEntity> type, ServerLevelAccessor level,
			EntitySpawnReason reason, BlockPos pos, RandomSource random) {
		if (EntitySpawnReason.isSpawner(reason)) return true;
		return com.mythica.northpole.NorthPole.is(level.getLevel()) && level.getLevel().isDarkOutside() && level.canSeeSky(pos)
				&& level.getEntitiesOfClass(AuroraWispEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(48)).size() < 4;
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
		nav.setCanOpenDoors(false);
		nav.setCanFloat(true);
		return nav;
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new BusyGoal());
		this.goalSelector.addGoal(3, new GreetGoal());
		this.goalSelector.addGoal(6, new WaterAvoidingRandomFlyingGoal(this, 1.0));
		this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0F));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_COLOUR, 0);
	}

	public int getColour() {
		return this.entityData.get(DATA_COLOUR);
	}

	public void setColour(int colour) {
		this.entityData.set(DATA_COLOUR, Math.floorMod(colour, COLOURS.length));
	}

	/** A story wisp: never despawns, never fades. */
	public void setStory() {
		this.story = true;
		this.nocturnal = false;
		this.setPersistenceRequired();
	}

	/** Flies straight to {@code to} (null hands it back to its own wandering). */
	public void guide(@Nullable Vec3 to) {
		this.guide = to;
		this.noPhysics = to != null;
		this.setNoGravity(true);
	}

	public void happy() {
		this.triggerAnim(ACTIONS, "happy");
		this.busyTicks = 24;
		this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.6F + this.random.nextFloat() * 0.3F);
	}

	public void beckon() {
		this.triggerAnim(ACTIONS, "beckon");
		this.busyTicks = 32;
		this.playSound(SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM, 0.8F, 1.4F);
	}

	@Override
	public void travel(Vec3 input) {
		if (this.guide != null) {
			this.move(net.minecraft.world.entity.MoverType.SELF, this.getDeltaMovement());
			return;
		}
		this.travelFlying(input, this.getSpeed());
	}

	@Override
	protected void checkFallDamage(double ya, boolean onGround, BlockState onState, BlockPos pos) {
	}

	@Override
	public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
			@Nullable SpawnGroupData data) {
		this.setColour(level.getRandom().nextInt(COLOURS.length));
		this.nocturnal = reason == EntitySpawnReason.NATURAL || reason == EntitySpawnReason.CHUNK_GENERATION;
		this.setNoGravity(true);
		return super.finalizeSpawn(level, difficulty, reason, data);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("Colour", this.getColour());
		output.putBoolean("Nocturnal", this.nocturnal);
		output.putBoolean("Story", this.story);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.setColour(input.getIntOr("Colour", 0));
		this.nocturnal = input.getBooleanOr("Nocturnal", false);
		this.story = input.getBooleanOr("Story", false);
		this.setNoGravity(true);
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return this.nocturnal;
	}

	@Override
	public void tick() {
		super.tick();
		Level level = this.level();
		if (level.isClientSide()) {
			if (this.random.nextInt(3) == 0) {
				level.addParticle(ParticleTypes.END_ROD, this.getX() + (this.random.nextDouble() - 0.5) * 0.4,
						this.getY() + 0.2 + this.random.nextDouble() * 0.4, this.getZ() + (this.random.nextDouble() - 0.5) * 0.4,
						0, -0.01, 0);
			}
			return;
		}
		if (this.busyTicks > 0) this.busyTicks--;
		if (this.greetCooldown > 0) this.greetCooldown--;
		Vec3 g = this.guide;
		if (g != null) {
			Vec3 d = g.subtract(this.position());
			double len = d.length();
			Vec3 v = len < 0.05 ? Vec3.ZERO : d.scale(Math.min(1.0, 0.35 + 2.0 / Math.max(len, 0.1)) * Math.min(len, 2.5) / len);
			this.setDeltaMovement(v);
			if (len > 0.1) this.setYRot((float) (Math.atan2(-d.x, d.z) * 180 / Math.PI));
			this.yBodyRot = this.getYRot();
			this.yHeadRot = this.getYRot();
		}
		if (this.nocturnal && !this.story && !level.isDarkOutside() && this.random.nextInt(300) == 0) this.fade();
	}

	/** Fades away in a sparkle. */
	public void fade() {
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 0.3, this.getZ(), 15, 0.2, 0.2, 0.2, 0.05);
			this.playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8F, 1.8F);
		}
		this.discard();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (this.story) return false;
		if (source.getEntity() instanceof Player && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			this.fade();
			return false;
		}
		return super.hurtServer(level, source, damage);
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return SoundEvents.AMETHYST_BLOCK_CHIME;
	}

	@Override
	public float getVoicePitch() {
		return 1.6F + this.random.nextFloat() * 0.3F;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 300;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.AMETHYST_BLOCK_RESONATE;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.AMETHYST_BLOCK_RESONATE;
	}

	@Override
	protected float getSoundVolume() {
		return 0.5F;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 160 * 160;
	}

	private class BusyGoal extends Goal {
		BusyGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			return AuroraWispEntity.this.busyTicks > 0 || AuroraWispEntity.this.guide != null;
		}

		@Override
		public void start() {
			AuroraWispEntity.this.getNavigation().stop();
		}
	}

	/** Comes over to a nearby player and does a happy spin. */
	private class GreetGoal extends Goal {
		private @Nullable Player player;
		private int ticks;

		GreetGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			AuroraWispEntity w = AuroraWispEntity.this;
			if (w.greetCooldown > 0 || w.guide != null) return false;
			this.player = w.level().getNearestPlayer(w, 10);
			return this.player != null && !this.player.isSpectator();
		}

		@Override
		public void start() {
			this.ticks = 80;
		}

		@Override
		public boolean canContinueToUse() {
			return this.ticks > 0 && this.player != null && this.player.isAlive();
		}

		@Override
		public void tick() {
			AuroraWispEntity w = AuroraWispEntity.this;
			Player p = this.player;
			if (p == null) return;
			this.ticks--;
			w.getLookControl().setLookAt(p);
			if (w.distanceTo(p) > 2.5) {
				w.getNavigation().moveTo(p.getX(), p.getEyeY() + 0.5, p.getZ(), 1.3);
			} else {
				w.getNavigation().stop();
				w.happy();
				this.ticks = 0;
			}
		}

		@Override
		public void stop() {
			AuroraWispEntity.this.greetCooldown = 600 + AuroraWispEntity.this.random.nextInt(600);
		}
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<AuroraWispEntity>("movement", 5,
				test -> test.setAndContinue(this.getDeltaMovement().horizontalDistanceSqr() > 0.004 ? FLY : IDLE)));
		controllers.add(new AnimationController<AuroraWispEntity>("blink", 0, test -> test.setAndContinue(BLINK)));
		AnimationController<AuroraWispEntity> actions = new AnimationController<AuroraWispEntity>(ACTIONS, 3, test -> PlayState.STOP);
		actions.triggerableAnim("happy", RawAnimation.begin().thenPlay("happy"));
		actions.triggerableAnim("beckon", RawAnimation.begin().thenPlay("beckon"));
		controllers.add(actions);
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return this.cache;
	}
}
