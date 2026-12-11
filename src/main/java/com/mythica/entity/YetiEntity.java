package com.mythica.entity;

import java.util.EnumSet;
import java.util.List;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.util.GeckoLibUtil;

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
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The Yeti of the Glacier Peaks: a big gentle snow giant (females, males and cubs).
 *
 * <p>Wild Yetis are neutral: they amble about, wave to players, cubs tumble and play. Hurt one
 * and it fights back for a while.
 *
 * <p><b>Cursed</b> (Chapter 2): Krampus's Frost Collar keeps her raging. The collar shields her
 * from all harm; she can only be freed by hitting her while her fists are stuck in the ice
 * after a ground slam: each such hit shatters one of the collar's three crystals. With the last
 * one gone the curse breaks, she calms down and {@link #ON_CURED} fires (the story listens).
 */
public class YetiEntity extends PathfinderMob implements GeoEntity {
	public static final int FEMALE = 0, MALE = 1, CUB = 2;
	private static final EntityDataAccessor<Integer> DATA_KIND = SynchedEntityData.defineId(YetiEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_CURSED = SynchedEntityData.defineId(YetiEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> DATA_CRYSTALS = SynchedEntityData.defineId(YetiEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_STUCK = SynchedEntityData.defineId(YetiEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_SITTING = SynchedEntityData.defineId(YetiEntity.class, EntityDataSerializers.BOOLEAN);

	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
	private static final RawAnimation RUN = RawAnimation.begin().thenLoop("run");
	private static final RawAnimation BLINK = RawAnimation.begin().thenLoop("blink");
	private static final RawAnimation STUCK = RawAnimation.begin().thenLoop("stuck");
	private static final RawAnimation SIT = RawAnimation.begin().thenLoop("sit");
	private static final String ACTIONS = "actions";

	/** Fired on the server when a cursed Yeti's last crystal shatters. */
	public static Consumer<YetiEntity> ON_CURED = yeti -> {};

	private enum Action { NONE, SLAM, STUCK, THROW, ROAR }

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private final ServerBossEvent bossBar = new ServerBossEvent(this.getUUID(),
			Component.literal("Frost-Cursed Yeti").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD),
			BossEvent.BossBarColor.PINK, BossEvent.BossBarOverlay.NOTCHED_6);

	private Action action = Action.NONE;
	private int actionTick;
	private int abilityCooldown = 60;
	private int moves;
	private boolean crystalHitThisStuck;
	private boolean hintedStuck;
	private int shieldHintCooldown;
	private int busyTicks;
	private int greetCooldown;
	private int sitTicks;
	private int angerTicks;

	public YetiEntity(EntityType<? extends YetiEntity> type, Level level) {
		super(type, level);
		this.xpReward = 20;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 120.0)
				.add(Attributes.MOVEMENT_SPEED, 0.27)
				.add(Attributes.ATTACK_DAMAGE, 9.0)
				.add(Attributes.ATTACK_KNOCKBACK, 1.2)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
				.add(Attributes.FOLLOW_RANGE, 32.0)
				.add(Attributes.STEP_HEIGHT, 1.5);
	}

	public static boolean checkSpawnRules(EntityType<YetiEntity> type, ServerLevelAccessor level, EntitySpawnReason reason,
			net.minecraft.core.BlockPos pos, RandomSource random) {
		if (EntitySpawnReason.isSpawner(reason)) return true;
		return level.canSeeSky(pos) && level.getBlockState(pos.below()).isSolid() && random.nextInt(3) == 0;
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new BusyGoal());
		this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.25, true) {
			@Override
			public boolean canUse() {
				return !YetiEntity.this.isCub() && super.canUse();
			}
		});
		this.goalSelector.addGoal(4, new FollowMumGoal());
		this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
		this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12.0F));
		this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this) {
			@Override
			public boolean canUse() {
				return !YetiEntity.this.isCub() && super.canUse();
			}
		});
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false,
				(p, level) -> this.isCursed() && !p.isSpectator() && !(p instanceof Player pl && pl.isCreative())));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_KIND, FEMALE);
		builder.define(DATA_CURSED, false);
		builder.define(DATA_CRYSTALS, 3);
		builder.define(DATA_STUCK, false);
		builder.define(DATA_SITTING, false);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (DATA_KIND.equals(key)) this.refreshDimensions();
	}

	@Override
	public EntityDimensions getDefaultDimensions(Pose pose) {
		EntityDimensions d = super.getDefaultDimensions(pose);
		return this.isCub() ? d.scale(0.45F) : d;
	}

	// ------------------------------------------------------------------ state

	public int getKind() {
		return this.entityData.get(DATA_KIND);
	}

	public boolean isCub() {
		return this.getKind() == CUB;
	}

	public void setKind(int kind) {
		this.entityData.set(DATA_KIND, Mth.clamp(kind, 0, 2));
		double hp = kind == CUB ? 30 : 120;
		this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
		this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(kind == CUB ? 0.3 : 0.27);
		this.setHealth((float) hp);
	}

	public boolean isCursed() {
		return this.entityData.get(DATA_CURSED);
	}

	public int getCrystals() {
		return this.entityData.get(DATA_CRYSTALS);
	}

	public boolean isStuck() {
		return this.entityData.get(DATA_STUCK);
	}

	public boolean isSitting() {
		return this.entityData.get(DATA_SITTING);
	}

	/** Puts Krampus's Frost Collar on her (Chapter 2 boss). */
	public void curse() {
		this.setKind(FEMALE);
		this.entityData.set(DATA_CURSED, true);
		this.entityData.set(DATA_CRYSTALS, 3);
		this.setPersistenceRequired();
		this.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(40);
	}

	private void cure(ServerLevel level) {
		this.entityData.set(DATA_CURSED, false);
		this.entityData.set(DATA_STUCK, false);
		this.action = Action.NONE;
		this.setTarget(null);
		this.setLastHurtByMob(null);
		this.bossBar.removeAllPlayers();
		this.sit(240);
		level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 3, this.getZ(), 60, 1.2, 1.2, 1.2, 0.08);
		level.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 3.6, this.getZ(), 6, 0.8, 0.4, 0.8, 0);
		this.playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 2.0F, 0.8F);
		ON_CURED.accept(this);
	}

	public void sit(int ticks) {
		this.sitTicks = ticks;
		this.entityData.set(DATA_SITTING, true);
		this.getNavigation().stop();
	}

	@Override
	public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
			@Nullable SpawnGroupData groupData) {
		SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, groupData);
		RandomSource r = level.getRandom();
		this.setKind(r.nextFloat() < 0.25F ? CUB : r.nextBoolean() ? FEMALE : MALE);
		// a family: a wild adult often comes with a cub
		if (!this.isCub() && reason == EntitySpawnReason.NATURAL && r.nextFloat() < 0.4F && level instanceof ServerLevelAccessor) {
			YetiEntity cub = ModEntities.YETI.create(level.getLevel(), EntitySpawnReason.NATURAL);
			if (cub != null) {
				cub.setKind(CUB);
				cub.snapTo(this.getX() + 1, this.getY(), this.getZ() + 1, r.nextFloat() * 360, 0);
				level.addFreshEntity(cub);
			}
		}
		return data;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("Kind", this.getKind());
		output.putBoolean("Cursed", this.isCursed());
		output.putInt("Crystals", this.getCrystals());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.entityData.set(DATA_KIND, input.getIntOr("Kind", FEMALE));
		this.entityData.set(DATA_CURSED, input.getBooleanOr("Cursed", false));
		this.entityData.set(DATA_CRYSTALS, input.getIntOr("Crystals", 3));
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	// ------------------------------------------------------------------ damage

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (!this.isCursed()) {
			boolean hurt = super.hurtServer(level, source, amount);
			if (hurt && source.getEntity() instanceof Player) this.angerTicks = 600;
			return hurt;
		}
		if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, amount);
		Entity attacker = source.getEntity();
		if (!(attacker instanceof Player player)) return false;
		if (this.isStuck() && !this.crystalHitThisStuck) {
			this.crystalHitThisStuck = true;
			this.shatterCrystal(level, player);
			return false;
		}
		if (this.shieldHintCooldown <= 0 && player instanceof ServerPlayer sp) {
			sp.sendOverlayMessage(Component.literal(this.isStuck() ? "That crystal's gone! Wait for the next slam..."
					: "The Frost Collar shields her! Hit the crystals while she's stuck in the ice!").withStyle(ChatFormatting.LIGHT_PURPLE));
			this.shieldHintCooldown = 60;
		}
		this.playSound(SoundEvents.AMETHYST_BLOCK_HIT, 1.0F, 0.6F);
		return false;
	}

	private void shatterCrystal(ServerLevel level, Player by) {
		int left = this.getCrystals() - 1;
		this.entityData.set(DATA_CRYSTALS, left);
		this.playSound(SoundEvents.GLASS_BREAK, 2.0F, 0.7F);
		this.playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 2.0F, 0.9F);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CRIMSON_HYPHAE.defaultBlockState()),
				this.getX(), this.getY() + 2.6, this.getZ(), 40, 0.6, 0.4, 0.6, 0.2);
		level.sendParticles(ParticleTypes.WITCH, this.getX(), this.getY() + 2.6, this.getZ(), 30, 0.8, 0.6, 0.8, 0.1);
		this.bossBar.setProgress(left / 3.0F);
		if (left <= 0) {
			this.cure(level);
			return;
		}
		for (Player p : level.getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(32))) {
			if (p instanceof ServerPlayer sp) {
				sp.sendOverlayMessage(Component.literal("A crystal shatters! " + left + " to go!").withStyle(ChatFormatting.AQUA));
			}
		}
		// shaken loose: she breaks free in a rage (a moment to step back)
		this.actionTick = Math.min(this.actionTick, 20);
	}

	// ------------------------------------------------------------------ AI

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (this.shieldHintCooldown > 0) this.shieldHintCooldown--;
		if (this.greetCooldown > 0) this.greetCooldown--;
		if (this.busyTicks > 0) this.busyTicks--;
		if (this.sitTicks > 0 && --this.sitTicks == 0) this.entityData.set(DATA_SITTING, false);
		if (this.angerTicks > 0 && --this.angerTicks == 0 && !this.isCursed()) {
			this.setTarget(null);
			this.setLastHurtByMob(null);
		}
		if (this.isCursed()) {
			this.bossBar.setProgress(this.getCrystals() / 3.0F);
			this.cursedStep(level);
			return;
		}
		// friendly: wave at players who come close, cubs tumble about
		if (this.getTarget() == null && this.busyTicks == 0 && !this.isSitting() && this.tickCount % 10 == 0) {
			Player near = level.getNearestPlayer(this, 7.0);
			if (near != null && this.greetCooldown == 0 && !near.isSpectator()) {
				this.getLookControl().setLookAt(near, 30, 30);
				this.act("wave", 32);
				this.playSound(this.isCub() ? SoundEvents.POLAR_BEAR_AMBIENT_BABY : SoundEvents.POLAR_BEAR_AMBIENT, 1.0F, this.getVoicePitch());
				this.greetCooldown = 1200 + this.random.nextInt(1200);
			} else if (this.isCub() && this.random.nextInt(30) == 0) {
				this.act("tumble", 24);
			} else if (!this.isCub() && this.random.nextInt(400) == 0) {
				this.sit(200 + this.random.nextInt(200));
			}
		}
	}

	private void act(String anim, int ticks) {
		this.triggerAnim(ACTIONS, anim);
		this.busyTicks = ticks;
		this.getNavigation().stop();
	}

	private void cursedStep(ServerLevel level) {
		LivingEntity target = this.getTarget();
		if (this.action != Action.NONE) {
			this.actionTick--;
			this.getNavigation().stop();
			if (target != null) this.getLookControl().setLookAt(target, 30, 30);
			switch (this.action) {
				case SLAM -> {
					if (this.actionTick > 15 && this.actionTick % 3 == 0) this.slamWarning(level);
					if (this.actionTick == 15) this.slamImpact(level);
					if (this.actionTick <= 0) {
						this.action = Action.STUCK;
						this.actionTick = 90;
						this.crystalHitThisStuck = false;
						this.entityData.set(DATA_STUCK, true);
						if (!this.hintedStuck) {
							this.hintedStuck = true;
							for (Player p : level.getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(32))) {
								if (p instanceof ServerPlayer sp) {
									sp.sendOverlayMessage(Component.literal("Her fists are stuck in the ice! Hit the collar's crystal NOW!")
											.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
								}
							}
						}
					}
				}
				case STUCK -> {
					if (this.tickCount % 8 == 0) {
						level.sendParticles(ParticleTypes.WITCH, this.getX(), this.getY() + 2.7, this.getZ(), 4, 0.5, 0.3, 0.5, 0.02);
						level.sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY() + 0.3, this.getZ(), 6, 1.2, 0.1, 1.2, 0.02);
					}
					if (this.actionTick <= 0) {
						this.entityData.set(DATA_STUCK, false);
						this.playSound(SoundEvents.GLASS_BREAK, 1.5F, 0.5F);
						this.startAction(level, Action.ROAR, "roar", 40);
					}
				}
				case THROW -> {
					if (this.actionTick == 14 && target != null) this.throwBoulder(level, target);
					if (this.actionTick <= 0) this.endAction();
				}
				case ROAR -> {
					if (this.actionTick == 32) this.roarBlast(level);
					if (this.actionTick <= 0) this.endAction();
				}
				default -> this.endAction();
			}
			return;
		}
		if (target == null || !target.isAlive()) return;
		if (this.abilityCooldown > 0) {
			this.abilityCooldown--;
			return;
		}
		double d = this.distanceToSqr(target);
		boolean slamTurn = this.moves % 2 == 0;
		if (slamTurn) {
			if (d < 6 * 6) {
				this.startAction(level, Action.SLAM, "slam", 32);
			} else {
				this.getNavigation().moveTo(target, 1.5);         // charge in to slam
				if (d > 22 * 22 || this.random.nextInt(200) == 0) this.moves++;
			}
		} else if (d > 7 * 7 && d < 26 * 26) {
			this.startAction(level, Action.THROW, "throw", 36);
		} else {
			this.startAction(level, Action.ROAR, "roar", 40);
		}
	}

	private void startAction(ServerLevel level, Action a, String anim, int ticks) {
		this.action = a;
		this.actionTick = ticks;
		this.triggerAnim(ACTIONS, anim);
		this.getNavigation().stop();
		if (a == Action.ROAR) this.playSound(SoundEvents.RAVAGER_ROAR, 2.5F, 0.8F);
		if (a == Action.SLAM) this.playSound(SoundEvents.POLAR_BEAR_WARNING, 2.5F, 0.6F);
	}

	private void endAction() {
		this.action = Action.NONE;
		this.moves++;
		this.abilityCooldown = 30 + this.random.nextInt(30);
	}

	private void slamImpact(ServerLevel level) {
		this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.6F, 0.6F);
		this.playSound(SoundEvents.GLASS_BREAK, 2.0F, 0.6F);
		Vec3 front = this.position().add(Vec3.directionFromRotation(0, this.getYRot()).scale(1.8));
		for (int ring = 1; ring <= 4; ring++) {
			for (int k = 0; k < 10 * ring; k++) {
				double a = k * Math.PI * 2 / (10 * ring);
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()),
						front.x + Math.cos(a) * ring, this.getY() + 0.2, front.z + Math.sin(a) * ring, 2, 0.1, 0.2, 0.1, 0.15);
			}
		}
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(5, 1.5, 5), e -> e != this)) {
			if (e instanceof Player p && (p.isCreative() || p.isSpectator())) continue;
			double dist = e.position().distanceTo(front);
			if (dist > 5.5) continue;
			e.hurtServer(level, this.damageSources().mobAttack(this), (float) Math.max(2.0, 8.0 - dist));
			Vec3 push = e.position().subtract(front).normalize().scale(0.9);
			e.push(push.x, 0.55, push.z);
			e.needsSync = true;
		}
	}

	/** The ground where her fists will land glitters first, so you can see where to stand clear. */
	private void slamWarning(ServerLevel level) {
		Vec3 front = this.position().add(Vec3.directionFromRotation(0, this.getYRot()).scale(1.8));
		for (int k = 0; k < 24; k++) {
			double a = k * Math.PI * 2 / 24;
			level.sendParticles(ParticleTypes.SNOWFLAKE, front.x + Math.cos(a) * 5, this.getY() + 0.15, front.z + Math.sin(a) * 5, 1, 0, 0.05, 0, 0);
		}
		level.sendParticles(ParticleTypes.CRIT, front.x, this.getY() + 0.2, front.z, 6, 1.5, 0, 1.5, 0.05);
	}

	private void throwBoulder(ServerLevel level, LivingEntity target) {
		YetiBoulderEntity boulder = new YetiBoulderEntity(level, this);
		boulder.setPos(this.getX(), this.getY() + 3.6, this.getZ());
		double dx = target.getX() - this.getX(), dz = target.getZ() - this.getZ();
		double dy = target.getY(0.5) - boulder.getY();
		double flat = Math.sqrt(dx * dx + dz * dz);
		boulder.shoot(dx, dy + flat * 0.22, dz, 1.15F, 3.0F);
		level.addFreshEntity(boulder);
		this.playSound(SoundEvents.SNOW_GOLEM_SHOOT, 2.0F, 0.5F);
	}

	private void roarBlast(ServerLevel level) {
		level.sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY() + 3, this.getZ(), 80, 2.5, 1.0, 2.5, 0.25);
		List<Player> players = level.getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(8));
		for (Player p : players) {
			if (p.isCreative() || p.isSpectator()) continue;
			Vec3 push = p.position().subtract(this.position()).normalize().scale(1.2);
			p.push(push.x, 0.4, push.z);
			p.needsSync = true;
			p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1));
		}
	}

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		if (this.isCursed()) this.bossBar.addPlayer(player);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		this.bossBar.removePlayer(player);
	}

	/** Stands still while busy (stuck, slamming, waving, sitting). */
	private class BusyGoal extends Goal {
		BusyGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			YetiEntity y = YetiEntity.this;
			return y.action != Action.NONE || y.busyTicks > 0 || y.isSitting();
		}

		@Override
		public void tick() {
			YetiEntity.this.getNavigation().stop();
		}
	}

	/** Cubs stay close to the nearest grown Yeti. */
	private class FollowMumGoal extends Goal {
		private @Nullable YetiEntity mum;

		@Override
		public boolean canUse() {
			YetiEntity y = YetiEntity.this;
			if (!y.isCub()) return false;
			List<YetiEntity> near = y.level().getEntitiesOfClass(YetiEntity.class, y.getBoundingBox().inflate(16), o -> !o.isCub());
			this.mum = near.isEmpty() ? null : near.get(0);
			return this.mum != null && y.distanceToSqr(this.mum) > 36;
		}

		@Override
		public void tick() {
			if (this.mum != null) YetiEntity.this.getNavigation().moveTo(this.mum, 1.2);
		}

		@Override
		public boolean canContinueToUse() {
			return this.mum != null && this.mum.isAlive() && YetiEntity.this.distanceToSqr(this.mum) > 9;
		}
	}

	// ------------------------------------------------------------------ sounds

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		if (this.isCursed()) return SoundEvents.POLAR_BEAR_WARNING;
		return this.isCub() ? SoundEvents.POLAR_BEAR_AMBIENT_BABY : SoundEvents.POLAR_BEAR_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.POLAR_BEAR_HURT;
	}

	@Override
	protected @Nullable SoundEvent getDeathSound() {
		return SoundEvents.POLAR_BEAR_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return super.getVoicePitch() * (this.isCub() ? 1.5F : this.getKind() == FEMALE ? 0.85F : 0.7F);
	}

	// ------------------------------------------------------------------ animation

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<YetiEntity>("movement", 5, test -> {
			if (this.isStuck()) return test.setAndContinue(STUCK);
			if (this.isSitting()) return test.setAndContinue(SIT);
			if (!test.isMoving()) return test.setAndContinue(IDLE);
			return test.setAndContinue(this.walkAnimation.speed() > 0.55F ? RUN : WALK);
		}));
		controllers.add(new AnimationController<YetiEntity>("blink", 0, test -> test.setAndContinue(BLINK)));
		AnimationController<YetiEntity> actions = new AnimationController<YetiEntity>(ACTIONS, 3, test -> PlayState.STOP);
		for (String a : new String[] {"roar", "slam", "throw", "wave", "hug", "tumble"}) {
			actions.triggerableAnim(a, RawAnimation.begin().thenPlay(a));
		}
		controllers.add(actions);
	}

	public void hug() {
		this.act("hug", 60);
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return this.cache;
	}
}
