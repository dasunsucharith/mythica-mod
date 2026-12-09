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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Nutcracker Guard: a wind-up wooden toy soldier (male or female) that fights on your side.
 *
 * <p>It starts <b>unwound</b>: slumped, eyes shut, ignoring everything. Right-click it to wind
 * the key in its back; it jerks awake, salutes, and guards its post (wherever it was wound),
 * marching out to fight goblins, imps and other monsters that come near and back again after.
 * A wind lasts a good while ({@link #WIND_TICKS}); story guards are wound for good.
 *
 * <p>A toy can't die: knocked down to nothing it just winds down (fully mended) and waits to be
 * wound again.
 */
public class NutcrackerEntity extends PathfinderMob implements GeoEntity {
	public static final int MALE = 0, FEMALE = 1;
	public static final int WIND_TICKS = 20 * 60 * 10;
	private static final EntityDataAccessor<Integer> DATA_KIND = SynchedEntityData.defineId(NutcrackerEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_WOUND = SynchedEntityData.defineId(NutcrackerEntity.class, EntityDataSerializers.BOOLEAN);

	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
	private static final RawAnimation DORMANT = RawAnimation.begin().thenLoop("dormant");
	private static final RawAnimation KEY = RawAnimation.begin().thenLoop("key_spin");
	private static final RawAnimation BLINK = RawAnimation.begin().thenLoop("blink");
	private static final String ACTIONS = "actions";

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private @Nullable BlockPos post;
	private int windLeft;          // -1 = wound for good
	private int busyTicks;
	private int saluteCooldown;
	private boolean chompNext;

	public NutcrackerEntity(EntityType<? extends NutcrackerEntity> type, Level level) {
		super(type, level);
		this.xpReward = 0;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 40.0)
				.add(Attributes.ARMOR, 6.0)
				.add(Attributes.MOVEMENT_SPEED, 0.28)
				.add(Attributes.ATTACK_DAMAGE, 6.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
				.add(Attributes.FOLLOW_RANGE, 24.0)
				.add(Attributes.STEP_HEIGHT, 1.0);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new StillGoal());
		this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, true));
		this.goalSelector.addGoal(4, new ReturnToPostGoal());
		this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0F));
		this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this) {
			@Override
			public boolean canUse() {
				return isWound() && !(NutcrackerEntity.this.getLastHurtByMob() instanceof Player) && super.canUse();
			}
		});
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Mob.class, 10, true, false,
				(e, level) -> this.isWound() && e instanceof Enemy && !(e instanceof net.minecraft.world.entity.monster.Creeper)));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_KIND, MALE);
		builder.define(DATA_WOUND, false);
	}

	// ------------------------------------------------------------------ state

	public int getKind() {
		return this.entityData.get(DATA_KIND);
	}

	public void setKind(int kind) {
		this.entityData.set(DATA_KIND, kind == FEMALE ? FEMALE : MALE);
	}

	public boolean isWound() {
		return this.entityData.get(DATA_WOUND);
	}

	public @Nullable BlockPos getPost() {
		return this.post;
	}

	public void setPost(@Nullable BlockPos post) {
		this.post = post;
	}

	/** Winds the key: awake for {@code ticks} (-1 = for good). */
	public void windUp(int ticks) {
		boolean was = this.isWound();
		this.windLeft = ticks;
		this.entityData.set(DATA_WOUND, true);
		if (this.post == null) this.post = this.blockPosition();
		if (!was) {
			this.triggerAnim(ACTIONS, "wake");
			this.busyTicks = 40;
			this.playSound(SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), 1.0F, 0.8F);
			this.playSound(SoundEvents.CROSSBOW_LOADING_END.value(), 1.0F, 1.2F);
			if (this.level() instanceof ServerLevel level) {
				level.sendParticles(ParticleTypes.WAX_ON, this.getX(), this.getY() + 1.4, this.getZ(), 12, 0.4, 0.6, 0.4, 0.1);
			}
		}
	}

	/** The spring runs out: slumps where it stands until wound again. */
	public void windDown() {
		if (!this.isWound()) return;
		this.entityData.set(DATA_WOUND, false);
		this.windLeft = 0;
		this.setTarget(null);
		this.getNavigation().stop();
		this.triggerAnim(ACTIONS, "wind_down");
		this.busyTicks = 32;
		this.playSound(SoundEvents.CROSSBOW_LOADING_START.value(), 1.0F, 0.5F);
	}

	public void salute(@Nullable Player at) {
		if (at != null) this.getLookControl().setLookAt(at, 30, 30);
		this.act("salute", 32);
		this.playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 0.8F, 1.4F);
	}

	public void cheer() {
		if (this.isWound()) this.act("cheer", 28);
	}

	private void act(String anim, int ticks) {
		this.triggerAnim(ACTIONS, anim);
		this.busyTicks = ticks;
		this.getNavigation().stop();
	}

	// ------------------------------------------------------------------ interaction

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || !player.getItemInHand(hand).isEmpty()) return super.mobInteract(player, hand);
		if (this.level().isClientSide()) return InteractionResult.SUCCESS;
		if (!this.isWound()) {
			this.windUp(this.windLeft < 0 ? -1 : WIND_TICKS);
			if (player instanceof ServerPlayer sp) {
				sp.sendOverlayMessage(Component.literal("*crrk crrk crrk* The Nutcracker springs to attention!").withStyle(ChatFormatting.GOLD));
			}
			ON_WOUND.accept(this);
		} else if (this.busyTicks == 0) {
			this.salute(player);
		}
		return InteractionResult.SUCCESS;
	}

	/** Fired on the server when a player winds a Nutcracker up (the story listens). */
	public static java.util.function.Consumer<NutcrackerEntity> ON_WOUND = n -> {};

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (!this.isWound() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			this.playSound(SoundEvents.WOOD_HIT, 1.0F, 1.0F);
			return false;                                   // a slumped toy isn't worth hitting
		}
		if (source.getEntity() instanceof Player p && !p.isCreative() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			amount = Math.min(amount, 2.0F);                // friendly knocks only dent it
		}
		if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && this.getHealth() - amount <= 1.0F) {
			// a toy never dies: it winds down, mended, waiting for its key
			this.setHealth(this.getMaxHealth());
			level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 1.4, this.getZ(), 20, 0.4, 0.6, 0.4, 0.2);
			this.windDown();
			return true;
		}
		return super.hurtServer(level, source, amount);
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		this.chompNext = !this.chompNext;
		this.triggerAnim(ACTIONS, this.chompNext ? "chomp" : "attack");
		this.playSound(this.chompNext ? SoundEvents.WOOD_BREAK : SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, this.chompNext ? 1.6F : 1.2F);
		return super.doHurtTarget(level, target);
	}

	// ------------------------------------------------------------------ ticking

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (this.busyTicks > 0) this.busyTicks--;
		if (this.saluteCooldown > 0) this.saluteCooldown--;
		if (!this.isWound()) return;
		if (this.windLeft > 0 && --this.windLeft == 0) {
			this.windDown();
			return;
		}
		if (this.tickCount % 40 == 0) this.playSound(SoundEvents.NOTE_BLOCK_HAT.value(), 0.25F, 1.8F);   // tick-tock
		if (this.getTarget() == null && this.busyTicks == 0 && this.saluteCooldown == 0 && this.tickCount % 10 == 0) {
			Player near = level.getNearestPlayer(this, 4.0);
			if (near != null && !near.isSpectator()) {
				this.salute(near);
				this.saluteCooldown = 1200 + this.random.nextInt(1200);
			}
		}
	}

	@Override
	public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
			@Nullable SpawnGroupData groupData) {
		SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, groupData);
		RandomSource r = level.getRandom();
		this.setKind(r.nextBoolean() ? MALE : FEMALE);
		if (reason == EntitySpawnReason.SPAWN_ITEM_USE || reason == EntitySpawnReason.COMMAND) {
			this.post = this.blockPosition();
			this.windLeft = WIND_TICKS;
			this.entityData.set(DATA_WOUND, true);
		}
		return data;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("Kind", this.getKind());
		output.putBoolean("Wound", this.isWound());
		output.putInt("WindLeft", this.windLeft);
		if (this.post != null) output.putLong("Post", this.post.asLong());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.entityData.set(DATA_KIND, input.getIntOr("Kind", MALE));
		this.entityData.set(DATA_WOUND, input.getBooleanOr("Wound", false));
		this.windLeft = input.getIntOr("WindLeft", 0);
		long p = input.getLongOr("Post", Long.MIN_VALUE);
		this.post = p == Long.MIN_VALUE ? null : BlockPos.of(p);
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return this.isWound() && super.isPushable();
	}

	// ------------------------------------------------------------------ goals

	/** Unwound, or busy with a salute or a wind-up: stands still. */
	private class StillGoal extends Goal {
		StillGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP, Goal.Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			return !isWound() || NutcrackerEntity.this.busyTicks > 0;
		}

		@Override
		public void tick() {
			NutcrackerEntity.this.getNavigation().stop();
		}
	}

	/** Marches back to its post when there's nothing to fight. */
	private class ReturnToPostGoal extends Goal {
		ReturnToPostGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			NutcrackerEntity n = NutcrackerEntity.this;
			return n.isWound() && n.post != null && n.getTarget() == null && n.post.distToCenterSqr(n.position()) > 4;
		}

		@Override
		public void start() {
			BlockPos p = NutcrackerEntity.this.post;
			if (p != null) NutcrackerEntity.this.getNavigation().moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0.9);
		}

		@Override
		public boolean canContinueToUse() {
			NutcrackerEntity n = NutcrackerEntity.this;
			return n.getTarget() == null && !n.getNavigation().isDone();
		}
	}

	// ------------------------------------------------------------------ sounds

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return null;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.WOOD_HIT;
	}

	@Override
	protected @Nullable SoundEvent getDeathSound() {
		return SoundEvents.WOOD_BREAK;
	}

	@Override
	protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
		this.playSound(SoundEvents.WOOD_STEP, 0.4F, 1.3F);
	}

	// ------------------------------------------------------------------ animation

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<NutcrackerEntity>("movement", 4, test -> {
			if (!this.isWound()) return test.setAndContinue(DORMANT);
			return test.setAndContinue(test.isMoving() ? WALK : IDLE);
		}));
		controllers.add(new AnimationController<NutcrackerEntity>("key", 0, test ->
				this.isWound() ? test.setAndContinue(KEY) : PlayState.STOP));
		controllers.add(new AnimationController<NutcrackerEntity>("blink", 0, test ->
				this.isWound() ? test.setAndContinue(BLINK) : PlayState.STOP));
		AnimationController<NutcrackerEntity> actions = new AnimationController<NutcrackerEntity>(ACTIONS, 2, test -> PlayState.STOP);
		for (String a : new String[] {"chomp", "attack", "salute", "wind_down", "wake", "cheer"}) {
			actions.triggerableAnim(a, RawAnimation.begin().thenPlay(a));
		}
		controllers.add(actions);
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return this.cache;
	}

	/** Where a story scene wants it to stand guard (and look). */
	public void standAt(Vec3 at, float yaw) {
		this.snapTo(at.x, at.y, at.z, yaw, 0);
		this.setYHeadRot(yaw);
		this.setYBodyRot(yaw);
		this.post = BlockPos.containing(at);
	}
}
