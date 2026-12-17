package com.mythica.entity;

import java.util.EnumSet;
import java.util.function.Consumer;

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
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The Goblin Chief (Chapter 3 mini-boss): big, round and pompous. He waddles after you and
 * <ul>
 * <li><b>smashes</b> his frozen candy-cane club down when you're close (a shockwave ring),</li>
 * <li><b>lobs snow bombs</b> from his belt when you keep away,</li>
 * <li><b>bellows for more goblins</b> now and then (more often once he's hurt),</li>
 * <li>pats his belly and laughs when you run.</li>
 * </ul>
 * He doesn't die: beaten, he plops down on his bottom and sulks ({@link #ON_DEFEATED} fires).
 * A story chief is cleared away by the story; any other one sulks a while, drops his loot and
 * stomps off in a puff of snow.
 */
public class GoblinChiefEntity extends Monster implements GeoEntity {
	private static final EntityDataAccessor<Integer> DATA_ACTION = SynchedEntityData.defineId(GoblinChiefEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_DEFEATED = SynchedEntityData.defineId(GoblinChiefEntity.class, EntityDataSerializers.BOOLEAN);
	public static final int NONE = 0, SMASH = 1, THROW = 2, SUMMON = 3, TAUNT = 4;
	public static final String STORY_TAG = "mythica_story_chief";
	public static final String MINION_TAG = "mythica_chief_minion";

	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
	private static final RawAnimation BLINK = RawAnimation.begin().thenLoop("blink");
	private static final RawAnimation SULK = RawAnimation.begin().thenPlay("defeated").thenLoop("sulk");
	private static final String ACTIONS = "actions";

	/** Fired on the server when the Chief is beaten. */
	public static Consumer<GoblinChiefEntity> ON_DEFEATED = c -> {};

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private final ServerBossEvent bossBar = new ServerBossEvent(this.getUUID(),
			Component.literal("Goblin Chief Snaggletooth").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
			BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10);

	private int actionTick;
	private int cooldown = 40;
	private int summonCooldown = 200;
	private int summons;
	private int sulkTicks;

	public GoblinChiefEntity(EntityType<? extends GoblinChiefEntity> type, Level level) {
		super(type, level);
		this.xpReward = 60;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 160.0)
				.add(Attributes.ARMOR, 6.0)
				.add(Attributes.MOVEMENT_SPEED, 0.24)
				.add(Attributes.ATTACK_DAMAGE, 8.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.85)
				.add(Attributes.FOLLOW_RANGE, 96.0)
				.add(Attributes.STEP_HEIGHT, 1.0);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new BusyGoal());
		this.goalSelector.addGoal(2, new ChaseGoal());
		this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6));
		this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16.0F));
		this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this, FrostGoblinEntity.class));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
		this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, NutcrackerEntity.class, true,
				(e, level) -> ((NutcrackerEntity) e).isWound()));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_ACTION, NONE);
		builder.define(DATA_DEFEATED, false);
	}

	public int getAction() {
		return this.entityData.get(DATA_ACTION);
	}

	public boolean isDefeated() {
		return this.entityData.get(DATA_DEFEATED);
	}

	public boolean isStoryChief() {
		return this.entityTags().contains(STORY_TAG);
	}

	// ------------------------------------------------------------------ damage

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (this.isDefeated()) return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurtServer(level, source, amount);
		if (source.getEntity() instanceof FrostGoblinEntity) return false;
		if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && this.getHealth() - amount <= 1.0F) {
			this.setHealth(1.0F);
			this.defeat(level);
			return true;
		}
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && this.getAction() == NONE && this.random.nextInt(3) == 0) this.triggerAnim(ACTIONS, "hurt");
		return hurt;
	}

	private void defeat(ServerLevel level) {
		this.entityData.set(DATA_DEFEATED, true);
		this.entityData.set(DATA_ACTION, NONE);
		this.setTarget(null);
		this.getNavigation().stop();
		this.bossBar.setProgress(0);
		this.bossBar.removeAllPlayers();
		this.sulkTicks = 0;
		this.playSound(ModSounds.GOBLIN_HURT, 2.0F, 0.6F);
		this.playSound(SoundEvents.ANVIL_LAND, 0.6F, 0.6F);
		level.sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY() + 0.5, this.getZ(), 60, 1.2, 0.3, 1.2, 0.1);
		// his goblins lose heart and run off
		for (FrostGoblinEntity g : level.getEntitiesOfClass(FrostGoblinEntity.class, this.getBoundingBox().inflate(40),
				g -> g.entityTags().contains(MINION_TAG))) {
			level.sendParticles(ParticleTypes.POOF, g.getX(), g.getY() + 0.6, g.getZ(), 10, 0.3, 0.4, 0.3, 0.02);
			g.discard();
		}
		ON_DEFEATED.accept(this);
	}

	// ------------------------------------------------------------------ AI

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (this.isDefeated()) {
			this.getNavigation().stop();
			if (++this.sulkTicks % 60 == 0) this.playSound(ModSounds.GOBLIN_HURT, 1.0F, 0.5F);
			if (!this.isStoryChief() && this.sulkTicks > 200) {
				level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 1, this.getZ(), 30, 0.8, 1.0, 0.8, 0.05);
				this.spawnAtLocation(level, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLD_INGOT, 2 + this.random.nextInt(3)));
				this.spawnAtLocation(level, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SNOWBALL, 8));
				this.discard();
			}
			return;
		}
		this.bossBar.setProgress(this.getHealth() / this.getMaxHealth());
		if (this.summonCooldown > 0) this.summonCooldown--;
		LivingEntity target = this.getTarget();
		int action = this.getAction();
		if (action != NONE) {
			this.actionTick--;
			this.getNavigation().stop();
			if (target != null) this.getLookControl().setLookAt(target, 30, 30);
			if (action == SMASH && this.actionTick == 14) this.smashImpact(level);
			if (action == THROW && this.actionTick == 11 && target != null) this.throwBomb(level, target);
			if (action == SUMMON && this.actionTick == 20) this.callGoblins(level);
			if (this.actionTick <= 0) {
				this.entityData.set(DATA_ACTION, NONE);
				this.cooldown = (this.getHealth() < this.getMaxHealth() / 2 ? 16 : 28) + this.random.nextInt(20);
			}
			return;
		}
		if (target == null || !target.isAlive()) return;
		if (this.cooldown > 0) {
			this.cooldown--;
			return;
		}
		double d = this.distanceTo(target);
		boolean angry = this.getHealth() < this.getMaxHealth() / 2;
		if (this.summonCooldown == 0 && this.summons < (angry ? 4 : 2) && minions(level) < 3) {
			this.start(SUMMON, "summon", 40);
			this.summonCooldown = angry ? 300 : 500;
			this.summons++;
		} else if (d < 4.0) {
			this.start(SMASH, "smash", 32);
		} else if (d < 22 && this.random.nextInt(angry ? 2 : 3) == 0) {
			this.start(THROW, "throw", 28);
		} else if (d > 12 && this.random.nextInt(8) == 0) {
			this.start(TAUNT, "taunt", 32);
			this.playSound(ModSounds.GOBLIN_CACKLE, 2.0F, 0.6F);
		} else {
			this.cooldown = 10;
		}
	}

	private int minions(ServerLevel level) {
		return level.getEntitiesOfClass(FrostGoblinEntity.class, this.getBoundingBox().inflate(40), g -> g.entityTags().contains(MINION_TAG)).size();
	}

	private void start(int action, String anim, int ticks) {
		this.entityData.set(DATA_ACTION, action);
		this.actionTick = ticks;
		this.triggerAnim(ACTIONS, anim);
		this.getNavigation().stop();
		if (action == SMASH) this.playSound(ModSounds.GOBLIN_WHOOSH, 2.0F, 0.6F);
	}

	private void smashImpact(ServerLevel level) {
		this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 0.8F);
		this.playSound(SoundEvents.GLASS_BREAK, 1.5F, 0.7F);
		Vec3 front = this.position().add(Vec3.directionFromRotation(0, this.getYRot()).scale(2.0));
		for (int ring = 1; ring <= 3; ring++) {
			for (int k = 0; k < 10 * ring; k++) {
				double a = k * Math.PI * 2 / (10 * ring);
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState()),
						front.x + Math.cos(a) * ring, this.getY() + 0.2, front.z + Math.sin(a) * ring, 2, 0.1, 0.2, 0.1, 0.15);
			}
		}
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(4, 1.5, 4),
				e -> e != this && !(e instanceof FrostGoblinEntity))) {
			if (e instanceof Player p && (p.isCreative() || p.isSpectator())) continue;
			double dist = e.position().distanceTo(front);
			if (dist > 4.0) continue;
			e.hurtServer(level, this.damageSources().mobAttack(this), (float) (10 - dist * 1.5));
			Vec3 push = e.position().subtract(front).normalize().scale(0.8);
			e.push(push.x, 0.45, push.z);
			e.needsSync = true;
		}
	}

	private void throwBomb(ServerLevel level, LivingEntity target) {
		SnowBombEntity bomb = new SnowBombEntity(level, this);
		bomb.setPos(this.getX(), this.getY() + 3.0, this.getZ());
		double dx = target.getX() - this.getX(), dz = target.getZ() - this.getZ();
		double dy = target.getY(0.3) - bomb.getY();
		double flat = Math.sqrt(dx * dx + dz * dz);
		bomb.shoot(dx, dy + flat * 0.35, dz, (float) Math.min(1.3, 0.6 + flat * 0.04), 4.0F);
		level.addFreshEntity(bomb);
		this.playSound(SoundEvents.SNOWBALL_THROW, 2.0F, 0.5F);
	}

	private void callGoblins(ServerLevel level) {
		this.playSound(ModSounds.GOBLIN_CACKLE, 3.0F, 0.5F);
		this.playSound(SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(2).value(), 3.0F, 0.8F);
		for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, this.getBoundingBox().inflate(40))) {
			p.sendOverlayMessage(Component.literal("\"GOBLINS! TO YOUR CHIEF!\"").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		}
		int n = 2 + this.random.nextInt(2);
		for (int k = 0; k < n; k++) {
			FrostGoblinEntity g = ModEntities.FROST_GOBLIN.create(level, EntitySpawnReason.MOB_SUMMONED);
			if (g == null) continue;
			double a = this.random.nextDouble() * Math.PI * 2;
			Vec3 at = this.position().add(Math.cos(a) * 5, 0, Math.sin(a) * 5);
			int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(at.x), (int) Math.floor(at.z));
			g.snapTo(at.x, y, at.z, this.random.nextFloat() * 360, 0);
			g.addTag(MINION_TAG);
			g.setPersistenceRequired();
			if (this.getTarget() != null) g.setTarget(this.getTarget());
			level.addFreshEntity(g);
			level.sendParticles(ParticleTypes.POOF, g.getX(), g.getY() + 0.6, g.getZ(), 15, 0.4, 0.5, 0.4, 0.02);
		}
	}

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		if (!this.isDefeated()) this.bossBar.addPlayer(player);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		this.bossBar.removePlayer(player);
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Defeated", this.isDefeated());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.entityData.set(DATA_DEFEATED, input.getBooleanOr("Defeated", false));
	}

	// ------------------------------------------------------------------ goals

	private class BusyGoal extends Goal {
		BusyGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			return isDefeated() || getAction() != NONE;
		}

		@Override
		public void tick() {
			GoblinChiefEntity.this.getNavigation().stop();
		}
	}

	/** Waddles toward his target, but stops at club range. */
	private class ChaseGoal extends Goal {
		private @Nullable Vec3 lastPos;

		ChaseGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			LivingEntity t = GoblinChiefEntity.this.getTarget();
			return t != null && t.isAlive() && !isDefeated();
		}

		@Override
		public void tick() {
			GoblinChiefEntity c = GoblinChiefEntity.this;
			LivingEntity t = c.getTarget();
			if (t == null) return;
			c.getLookControl().setLookAt(t, 30, 30);
			if (c.distanceTo(t) > 3.0) {
				if (c.tickCount % 10 == 0) {
					// no way through (too far, or something in the way)? head that way anyway, a stretch at a time
					if (!c.getNavigation().moveTo(t, 1.0)) {
						Vec3 dir = t.position().subtract(c.position()).multiply(1, 0, 1);
						Vec3 step = c.position().add(dir.normalize().scale(Math.min(12, dir.length())));
						if (!c.getNavigation().moveTo(step.x, step.y, step.z, 1.0)) c.getMoveControl().setWantedPosition(step.x, t.getY(), step.z, 1.0);
					}
				}
				// stuck on something: hop over it or shoulder through
				if (c.tickCount % 40 == 0) {
					if (this.lastPos != null && c.position().distanceToSqr(this.lastPos) < 0.25) {
						c.getMoveControl().setWantedPosition(t.getX(), t.getY(), t.getZ(), 1.0);
						if (c.onGround()) c.getJumpControl().jump();
					}
					this.lastPos = c.position();
				}
			} else {
				c.getNavigation().stop();
			}
		}
	}

	// ------------------------------------------------------------------ sounds

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return ModSounds.GOBLIN_CACKLE;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return ModSounds.GOBLIN_HURT;
	}

	@Override
	public float getVoicePitch() {
		return 0.6F;
	}

	// ------------------------------------------------------------------ animation

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<GoblinChiefEntity>("movement", 5, test -> {
			if (this.isDefeated()) return test.setAndContinue(SULK);
			return test.setAndContinue(test.isMoving() ? WALK : IDLE);
		}));
		controllers.add(new AnimationController<GoblinChiefEntity>("blink", 0, test -> test.setAndContinue(BLINK)));
		AnimationController<GoblinChiefEntity> actions = new AnimationController<GoblinChiefEntity>(ACTIONS, 2, test -> PlayState.STOP);
		for (String a : new String[] {"smash", "throw", "summon", "taunt", "hurt"}) {
			actions.triggerableAnim(a, RawAnimation.begin().thenPlay(a));
		}
		controllers.add(actions);
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return this.cache;
	}
}
