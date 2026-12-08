package com.mythica.entity;

import org.jspecify.annotations.Nullable;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.util.GeckoLibUtil;
import com.mythica.sound.ModSounds;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A wild North Pole deer. Shy: it bolts from anyone who walks or runs up to it, but you can
 * creep up by sneaking, and it comes to you if you hold wheat, a carrot or an apple (which
 * also breeds them). Bucks have antlers and are neutral: hit one and it charges back. Does
 * and fawns just run.
 */
public class DeerEntity extends Animal implements GeoEntity {
	private static final EntityDataAccessor<Boolean> DATA_BUCK = SynchedEntityData.defineId(DeerEntity.class, EntityDataSerializers.BOOLEAN);

	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
	private static final RawAnimation RUN = RawAnimation.begin().thenLoop("run");
	private static final RawAnimation BLINK = RawAnimation.begin().thenLoop("blink");
	private static final String ACTIONS = "actions";

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private int busyTicks;
	private int alertCooldown;

	public DeerEntity(EntityType<? extends DeerEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Animal.createAnimalAttributes()
				.add(Attributes.MAX_HEALTH, 14.0)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				.add(Attributes.ATTACK_DAMAGE, 4.0)
				.add(Attributes.FOLLOW_RANGE, 16.0);
	}

	/** Natural spawns: on open ground under the sky (snow counts, unlike vanilla animals). */
	public static boolean checkSpawnRules(EntityType<DeerEntity> type, ServerLevelAccessor level, EntitySpawnReason reason,
			BlockPos pos, RandomSource random) {
		if (EntitySpawnReason.isSpawner(reason)) return true;
		return level.canSeeSky(pos) && level.getBlockState(pos.below()).isSolid() && level.getRawBrightness(pos, 0) > 8;
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new PanicGoal(this, 2.0) {
			@Override
			protected boolean shouldPanic() {
				return !DeerEntity.this.fightsBack() && super.shouldPanic();
			}
		});
		this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.6, true));
		this.goalSelector.addGoal(3, new BreedGoal(this, 1.0));
		this.goalSelector.addGoal(4, new TemptGoal(this, 1.1, this::isFood, false));
		this.goalSelector.addGoal(5, new AvoidEntityGoal<>(this, Player.class, 9.0F, 1.4, 2.0,
				p -> p instanceof Player player && !player.isShiftKeyDown() && !player.isCreative() && !player.isSpectator()
						&& !this.isFood(player.getMainHandItem()) && !this.isFood(player.getOffhandItem())));
		this.goalSelector.addGoal(6, new FollowParentGoal(this, 1.2));
		this.goalSelector.addGoal(7, new GrazeGoal());
		this.goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.8));
		this.goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 8.0F));
		this.goalSelector.addGoal(10, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this) {
			@Override
			public boolean canUse() {
				return DeerEntity.this.fightsBack() && super.canUse();
			}
		});
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_BUCK, false);
	}

	public boolean isBuck() {
		return this.entityData.get(DATA_BUCK);
	}

	public void setBuck(boolean buck) {
		this.entityData.set(DATA_BUCK, buck);
	}

	/** Grown bucks stand their ground. */
	private boolean fightsBack() {
		return this.isBuck() && !this.isBaby();
	}

	@Override
	public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
			@Nullable SpawnGroupData groupData) {
		this.setBuck(this.random.nextFloat() < 0.4F);
		return super.finalizeSpawn(level, difficulty, reason, groupData);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Buck", this.isBuck());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.setBuck(input.getBooleanOr("Buck", false));
	}

	@Override
	public boolean isFood(ItemStack stack) {
		return stack.is(Items.WHEAT) || stack.is(Items.CARROT) || stack.is(Items.APPLE);
	}

	@Override
	public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
		DeerEntity fawn = ModEntities.DEER.create(level, EntitySpawnReason.BREEDING);
		if (fawn != null) fawn.setBuck(this.random.nextBoolean());
		return fawn;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) return;
		if (this.busyTicks > 0) this.busyTicks--;
		if (this.alertCooldown > 0) this.alertCooldown--;
		// Someone walking up: head snaps up and it freezes for a moment before deciding to bolt.
		if (this.alertCooldown == 0 && this.busyTicks == 0 && this.getTarget() == null && this.tickCount % 10 == 0) {
			Player near = this.level().getNearestPlayer(this, 14.0);
			if (near != null && !near.isShiftKeyDown() && !near.isSpectator() && this.distanceToSqr(near) > 81) {
				this.act("alert", 40);
				this.alertCooldown = 400 + this.random.nextInt(400);
			}
		}
	}

	private void act(String anim, int ticks) {
		this.triggerAnim(ACTIONS, anim);
		this.busyTicks = ticks;
		this.getNavigation().stop();
	}

	/** Every so often a calm deer lowers its head and nibbles at the snow. */
	private class GrazeGoal extends Goal {
		private int ticks;

		GrazeGoal() {
			this.setFlags(java.util.EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			DeerEntity d = DeerEntity.this;
			return d.busyTicks == 0 && d.onGround() && d.getTarget() == null && d.random.nextInt(d.isBaby() ? 400 : 200) == 0;
		}

		@Override
		public void start() {
			this.ticks = 60;
			DeerEntity.this.act("graze", 60);
			DeerEntity.this.playSound(ModSounds.REINDEER_EAT, 0.5F, 1.2F);
		}

		@Override
		public boolean canContinueToUse() {
			return this.ticks > 0 && DeerEntity.this.getTarget() == null && DeerEntity.this.getLastHurtByMob() == null;
		}

		@Override
		public void tick() {
			this.ticks--;
			DeerEntity.this.getNavigation().stop();
		}
	}

	// ------------------------------------------------------------------ sounds

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return ModSounds.REINDEER_AMBIENT;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 400;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return ModSounds.REINDEER_HURT;
	}

	@Override
	protected @Nullable SoundEvent getDeathSound() {
		return ModSounds.REINDEER_HURT;
	}

	@Override
	public float getVoicePitch() {
		return super.getVoicePitch() * (this.isBaby() ? 1.4F : 1.1F);
	}

	// ------------------------------------------------------------------ animation

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<DeerEntity>("movement", 4, test -> {
			if (!test.isMoving()) return test.setAndContinue(IDLE);
			return test.setAndContinue(this.walkAnimation.speed() > 0.6F ? RUN : WALK);
		}));
		controllers.add(new AnimationController<DeerEntity>("blink", 0, test -> test.setAndContinue(BLINK)));
		AnimationController<DeerEntity> actions = new AnimationController<DeerEntity>(ACTIONS, 4, test -> PlayState.STOP);
		actions.triggerableAnim("graze", RawAnimation.begin().thenPlay("graze"));
		actions.triggerableAnim("alert", RawAnimation.begin().thenPlay("alert"));
		controllers.add(actions);
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return this.cache;
	}
}
