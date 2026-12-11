package com.mythica.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Krampling: all that's left of Krampus once the stolen Star magic turned on him. A
 * knee-high, grumpy goat-imp who wanders about grumbling. Crowd him and he throws a stomping
 * tantrum; now and then he sits down to sulk. Hitting him only makes him crosser (he can't be
 * hurt by players). Offer him a cookie and he snatches it... then sulks a bit less.
 */
public class KramplingEntity extends PathfinderMob implements GeoEntity {
	public static final int CALM = 0, TANTRUM = 1, SULK = 2;
	private static final EntityDataAccessor<Integer> DATA_MOOD = SynchedEntityData.defineId(KramplingEntity.class, EntityDataSerializers.INT);
	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
	private static final RawAnimation TANTRUM_ANIM = RawAnimation.begin().thenLoop("tantrum");
	private static final RawAnimation SULK_ANIM = RawAnimation.begin().thenLoop("sulk");
	private static final RawAnimation BLINK = RawAnimation.begin().thenLoop("blink");

	/** The story's hook for a feeding (returns true if it handled the reply itself). */
	public static java.util.function.BiPredicate<KramplingEntity, Player> ON_FED = (k, p) -> false;

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private int moodTicks;
	private int crowded;

	public KramplingEntity(EntityType<? extends KramplingEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 20.0)
				.add(Attributes.MOVEMENT_SPEED, 0.22);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8) {
			@Override
			public boolean canUse() {
				return getMood() == CALM && super.canUse();
			}
		});
		this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
		this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_MOOD, CALM);
	}

	public int getMood() {
		return this.entityData.get(DATA_MOOD);
	}

	/** Stomp-stomp-stomp for a bit (the story uses this right after he shrinks). */
	public void tantrum(int ticks) {
		this.entityData.set(DATA_MOOD, TANTRUM);
		this.moodTicks = ticks;
		this.getNavigation().stop();
		this.playSound(SoundEvents.GOAT_SCREAMING_AMBIENT, 1.0F, 1.6F);
	}

	public void sulk(int ticks) {
		this.entityData.set(DATA_MOOD, SULK);
		this.moodTicks = ticks;
		this.getNavigation().stop();
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			if (this.getMood() == TANTRUM && this.random.nextInt(3) == 0) {
				this.level().addParticle(ParticleTypes.SMOKE, this.getRandomX(0.4), this.getY() + 1.4, this.getRandomZ(0.4), 0, 0.05, 0);
			}
			return;
		}
		int mood = this.getMood();
		if (mood != CALM) {
			this.getNavigation().stop();
			if (mood == TANTRUM && this.tickCount % 8 == 0) {
				this.playSound(SoundEvents.GOAT_STEP, 1.0F, 1.5F);
				((ServerLevel) this.level()).sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY() + 0.1, this.getZ(), 4, 0.3, 0.05, 0.3, 0.02);
			}
			if (--this.moodTicks <= 0) {
				// a tantrum wears off into a sulk; a sulk into grumbling about
				if (mood == TANTRUM) this.sulk(100 + this.random.nextInt(100));
				else this.entityData.set(DATA_MOOD, CALM);
			}
			return;
		}
		// crowd him and he blows his top; leave him be and he sulks now and then
		Player near = this.level().getNearestPlayer(this, 2.5);
		this.crowded = near != null && !near.isSpectator() ? this.crowded + 1 : 0;
		if (this.crowded > 60) {
			this.crowded = 0;
			this.tantrum(50);
		} else if (this.random.nextInt(1200) == 0) {
			this.sulk(200 + this.random.nextInt(200));
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		if (source.getEntity() instanceof Player) {
			if (this.getMood() != TANTRUM) this.tantrum(40);
			return false;
		}
		return super.hurtServer(level, source, damage);
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (stack.has(net.minecraft.core.component.DataComponents.FOOD)) {
			if (!this.level().isClientSide()) {
				stack.consume(1, player);
				this.playSound(SoundEvents.GOAT_EAT, 1.0F, 1.5F);
				((ServerLevel) this.level()).sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 1.3, this.getZ(), 1, 0.1, 0.1, 0.1, 0);
				if (!ON_FED.test(this, player)) {
					player.sendOverlayMessage(net.minecraft.network.chat.Component.literal("The Krampling snatches it. \"...Hmph. Thanks.\""));
				}
				this.entityData.set(DATA_MOOD, CALM);
				this.crowded = -200;
			}
			return InteractionResult.SUCCESS;
		}
		return super.mobInteract(player, hand);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return this.getMood() == SULK ? null : SoundEvents.GOAT_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.GOAT_HURT;
	}

	@Override
	public float getVoicePitch() {
		return 1.6F + this.random.nextFloat() * 0.2F;
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("Mood", this.getMood());
		output.putInt("MoodTicks", this.moodTicks);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.entityData.set(DATA_MOOD, input.getIntOr("Mood", CALM));
		this.moodTicks = input.getIntOr("MoodTicks", 0);
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<KramplingEntity>("movement", 4, test -> {
			int mood = this.getMood();
			if (mood == TANTRUM) return test.setAndContinue(TANTRUM_ANIM);
			if (mood == SULK) return test.setAndContinue(SULK_ANIM);
			return test.setAndContinue(this.getDeltaMovement().horizontalDistanceSqr() > 1.0E-4 ? WALK : IDLE);
		}));
		controllers.add(new AnimationController<KramplingEntity>("blink", 0, test -> test.setAndContinue(BLINK)));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return this.cache;
	}
}
