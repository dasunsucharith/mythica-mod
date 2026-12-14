package com.mythica.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.util.GeckoLibUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Santa Claus. Captured by Krampus (sits tied up in his frozen cell until rescued), then
 * rides home with the hero and opens the portal at the celebration. After the story he lives
 * in Tinsel Hollow, ambling about his workshop; talk to him for a chat and a "ho ho ho".
 * Nothing can hurt him.
 */
public class SantaEntity extends PathfinderMob implements GeoEntity {
	public static final int FREE = 0, CAPTIVE = 1, CASTING = 2;
	private static final EntityDataAccessor<Integer> DATA_STATE = SynchedEntityData.defineId(SantaEntity.class, EntityDataSerializers.INT);
	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
	private static final RawAnimation CAPTIVE_ANIM = RawAnimation.begin().thenLoop("captive");
	private static final RawAnimation CAST = RawAnimation.begin().thenLoop("cast");
	private static final RawAnimation BLINK = RawAnimation.begin().thenLoop("blink");
	private static final String ACTIONS = "actions";
	private static final String[] GESTURES = {"wave", "laugh", "cheer"};
	private static final String[] LINES = {
			"Ho ho ho! Merry Christmas, my friend!",
			"The reindeer haven't stopped talking about you. Well... jingling about you.",
			"Pip tells me you're the bravest big-folk he's ever met. I believe him.",
			"Have you been good this year? Ho ho! I already know the answer.",
			"Chico's on the Nice List, of course. Every single year.",
			"The Krampling's getting better, you know. He only stamped on my foot twice today.",
			"Mrs. Claus says hello. And to take a cookie. Take two!"};

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private int chatCooldown;

	public SantaEntity(EntityType<? extends SantaEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 100.0)
				.add(Attributes.MOVEMENT_SPEED, 0.22)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(0, new com.mythica.story.DialogueStage.HoldGoal(this));
		this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6) {
			@Override
			public boolean canUse() {
				return getState() == FREE && super.canUse();
			}
		});
		this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0F));
		this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, FREE);
	}

	public int getState() {
		return this.entityData.get(DATA_STATE);
	}

	public void setState(int state) {
		this.entityData.set(DATA_STATE, state);
		if (state != FREE) this.getNavigation().stop();
	}

	public void wave() {
		this.triggerAnim(ACTIONS, "wave");
	}

	/** Ho, ho, HO! */
	public void laugh() {
		this.triggerAnim(ACTIONS, "laugh");
		this.playSound(SoundEvents.VILLAGER_CELEBRATE, 1.4F, 0.55F);
	}

	public void cheer() {
		this.triggerAnim(ACTIONS, "cheer");
		this.playSound(SoundEvents.VILLAGER_YES, 1.2F, 0.6F);
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) {
			if (this.getState() == CASTING) {
				for (int i = 0; i < 2; i++) {
					this.level().addParticle(ParticleTypes.END_ROD, this.getRandomX(1.2), this.getY() + 1.2 + this.random.nextDouble(), this.getRandomZ(1.2), 0, 0.03, 0);
				}
			}
			return;
		}
		if (this.chatCooldown > 0) this.chatCooldown--;
		if (this.getState() != FREE) this.getNavigation().stop();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		// Santa can't be hurt (falling, monsters, players...); only /kill and the void
		if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, damage);
		return false;
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (this.getState() != FREE) return InteractionResult.PASS;
		if (!this.level().isClientSide() && this.chatCooldown <= 0) {
			this.chatCooldown = 40;
			this.getNavigation().stop();
			this.getLookControl().setLookAt(player);
			player.sendSystemMessage(Component.literal("Santa: ").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
					.append(Component.literal(LINES[this.random.nextInt(LINES.length)]).withStyle(ChatFormatting.WHITE)));
			if (this.random.nextBoolean()) this.laugh();
			else this.wave();
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return this.getState() == CAPTIVE ? SoundEvents.VILLAGER_NO : SoundEvents.VILLAGER_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.VILLAGER_HURT;
	}

	@Override
	public float getVoicePitch() {
		return 0.55F + this.random.nextFloat() * 0.08F;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 400;
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("SantaState", this.getState());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.entityData.set(DATA_STATE, input.getIntOr("SantaState", FREE));
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<SantaEntity>("movement", 4, test -> {
			int state = this.getState();
			if (state == CAPTIVE) return test.setAndContinue(CAPTIVE_ANIM);
			if (state == CASTING) return test.setAndContinue(CAST);
			return test.setAndContinue(test.isMoving() ? WALK : IDLE);
		}));
		controllers.add(new AnimationController<SantaEntity>("blink", 0, test -> test.setAndContinue(BLINK)));
		AnimationController<SantaEntity> actions = new AnimationController<SantaEntity>(ACTIONS, 3, test -> PlayState.STOP);
		for (String g : GESTURES) actions.triggerableAnim(g, RawAnimation.begin().thenPlay(g));
		controllers.add(actions);
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return this.cache;
	}
}
