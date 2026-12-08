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
import com.mythica.christmas.Christmas;
import com.mythica.sound.ModSounds;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Snow Fairy: a tiny glowing winter spirit that flutters around at night leaving a sparkle
 * trail. Greets players with a wave (or hides her face, she's shy), flees monsters, and every
 * so often beckons a player to follow her to a hidden gift. Hitting her makes her vanish in a
 * puff of snow rather than die. Natural ones fade away at sunrise.
 */
public class SnowFairyEntity extends PathfinderMob implements GeoEntity {
	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation FLY = RawAnimation.begin().thenLoop("fly");
	private static final RawAnimation FLUTTER = RawAnimation.begin().thenLoop("flutter");
	private static final RawAnimation GLIDE = RawAnimation.begin().thenLoop("glide");
	private static final RawAnimation BLINK = RawAnimation.begin().thenLoop("blink");
	private static final String ACTIONS = "actions";

	private enum Act {
		TWIRL("twirl", 20), WAVE("wave", 30), BECKON("beckon", 32), LANTERN_UP("lantern_up", 32), SHY("shy", 36),
		HAPPY_SPIN("happy_spin", 28);

		final String anim;
		final int ticks;

		Act(String anim, int ticks) {
			this.anim = anim;
			this.ticks = ticks;
		}
	}

	private static final String[] FOUND_LINES = {
			"✦ The fairy found a hidden gift for you! ✦",
			"✦ Tee-hee! A present, just for you! ✦",
			"✦ The fairy's lantern reveals a buried gift! ✦",
	};

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private int busyTicks;
	private int greetCooldown = 60;
	private int giftCooldown = 1200;
	private int flutterSoundIn = 20;
	/** Natural spawns only come out at night and fade away at dawn. */
	private boolean nocturnal;
	private @Nullable BlockPos giftPos;
	private @Nullable Player follower;
	private int leadTicks;

	public SnowFairyEntity(EntityType<? extends SnowFairyEntity> type, Level level) {
		super(type, level);
		this.moveControl = new FlyingMoveControl<>(this, 20, true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 10.0)
				.add(Attributes.FLYING_SPEED, 0.12F)
				.add(Attributes.MOVEMENT_SPEED, 0.12F)
				.add(Attributes.FOLLOW_RANGE, 32.0);
	}

	/** Natural spawns: at the North Pole (anywhere else only from spawners and eggs). */
	public static boolean checkSpawnRules(EntityType<SnowFairyEntity> type, ServerLevelAccessor level,
			EntitySpawnReason reason, BlockPos pos, RandomSource random) {
		if (EntitySpawnReason.isSpawner(reason)) return true;
		if (com.mythica.northpole.NorthPole.is(level.getLevel())) return com.mythica.northpole.NorthPole.fairyCanSpawn(level, pos);
		return Christmas.isActive() && level.canSeeSky(pos) && level.getLevel().isDarkOutside()
				&& level.getBlockState(pos.below()).isSolid();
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
		this.goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Monster.class, 8.0F, 1.4, 1.8));
		this.goalSelector.addGoal(3, new LeadToGiftGoal());
		this.goalSelector.addGoal(4, new GreetGoal());
		this.goalSelector.addGoal(6, new WaterAvoidingRandomFlyingGoal(this, 1.0));
		this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0F));
	}

	@Override
	public void travel(Vec3 input) {
		this.travelFlying(input, this.getSpeed());
	}

	@Override
	protected void checkFallDamage(double ya, boolean onGround, BlockState onState, BlockPos pos) {
	}

	@Override
	public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(ServerLevelAccessor level, net.minecraft.world.DifficultyInstance difficulty,
			EntitySpawnReason reason, net.minecraft.world.entity.@Nullable SpawnGroupData data) {
		this.nocturnal = reason == EntitySpawnReason.NATURAL || reason == EntitySpawnReason.CHUNK_GENERATION;
		return super.finalizeSpawn(level, difficulty, reason, data);
	}

	// ------------------------------------------------------------------ saving

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Nocturnal", this.nocturnal);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.nocturnal = input.getBooleanOr("Nocturnal", false);
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return this.nocturnal && this.giftPos == null;
	}

	// ------------------------------------------------------------------ ticking

	@Override
	public void tick() {
		super.tick();
		Level level = this.level();
		if (level.isClientSide()) {
			// Sparkle trail drifting down from her feet.
			if (this.tickCount % 3 == 0) {
				level.addParticle(ParticleTypes.SNOWFLAKE, this.getX() + (this.random.nextDouble() - 0.5) * 0.3, this.getY(),
						this.getZ() + (this.random.nextDouble() - 0.5) * 0.3, 0, -0.02, 0);
			}
			if (this.random.nextInt(6) == 0) {
				level.addParticle(ParticleTypes.END_ROD, this.getX() + (this.random.nextDouble() - 0.5) * 0.5,
						this.getY() + this.random.nextDouble() * 0.6, this.getZ() + (this.random.nextDouble() - 0.5) * 0.5,
						0, -0.01, 0);
			}
			return;
		}
		if (this.busyTicks > 0) this.busyTicks--;
		if (this.greetCooldown > 0) this.greetCooldown--;
		if (this.giftCooldown > 0) this.giftCooldown--;
		if (--this.flutterSoundIn <= 0) {
			this.playSound(ModSounds.FAIRY_FLUTTER, 0.15F, 0.9F + this.random.nextFloat() * 0.3F);
			this.flutterSoundIn = 80 + this.random.nextInt(80);
		}
		// Natural fairies fade away when the sun comes up (not at the North Pole, where they live).
		if (this.nocturnal && this.giftPos == null && !level.isDarkOutside() && !com.mythica.northpole.NorthPole.is(level)
				&& this.random.nextInt(200) == 0) {
			this.vanish();
		}
	}

	private void act(Act a) {
		this.triggerAnim(ACTIONS, a.anim);
		this.busyTicks = a.ticks;
		this.getNavigation().stop();
	}

	/** Disappears in a puff of snow. */
	public void vanish() {
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY() + 0.4, this.getZ(), 30, 0.3, 0.3, 0.3, 0.06);
			level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 0.4, this.getZ(), 10, 0.2, 0.2, 0.2, 0.04);
			this.playSound(ModSounds.FAIRY_POOF, 1.0F, 1.0F);
		}
		this.discard();
	}

	// ------------------------------------------------------------------ damage

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		// Hit by a player: she squeaks and vanishes instead of dying.
		if (source.getEntity() instanceof Player && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			this.playSound(ModSounds.FAIRY_HURT, 1.0F, 1.0F);
			this.vanish();
			return false;
		}
		return super.hurtServer(level, source, damage);
	}

	// ------------------------------------------------------------------ sounds

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return this.random.nextInt(3) == 0 ? ModSounds.FAIRY_VOICE : ModSounds.FAIRY_CHIME;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 400;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return ModSounds.FAIRY_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return ModSounds.FAIRY_POOF;
	}

	@Override
	protected float getSoundVolume() {
		return 0.6F;
	}

	// ------------------------------------------------------------------ goals

	private class BusyGoal extends Goal {
		BusyGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			return SnowFairyEntity.this.busyTicks > 0;
		}

		@Override
		public void start() {
			SnowFairyEntity.this.getNavigation().stop();
		}
	}

	/** Flies up to a player who comes near and waves, or (shy) hides her face. */
	private class GreetGoal extends Goal {
		private @Nullable Player player;
		private int ticks;

		GreetGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			SnowFairyEntity f = SnowFairyEntity.this;
			if (f.greetCooldown > 0) return false;
			this.player = f.level().getNearestPlayer(f, 10.0);
			return this.player != null && !this.player.isSpectator() && f.hasLineOfSight(this.player);
		}

		@Override
		public void start() {
			this.ticks = 60;
		}

		@Override
		public boolean canContinueToUse() {
			return this.ticks > 0 && this.player != null && this.player.isAlive();
		}

		@Override
		public void tick() {
			SnowFairyEntity f = SnowFairyEntity.this;
			this.ticks--;
			if (this.player == null) return;
			f.getLookControl().setLookAt(this.player, 30, 30);
			if (f.distanceTo(this.player) > 3.5) {
				f.getNavigation().moveTo(this.player.getX(), this.player.getEyeY(), this.player.getZ(), 1.2);
			} else {
				Act a = f.random.nextInt(3) == 0 ? Act.SHY : f.random.nextBoolean() ? Act.WAVE : Act.TWIRL;
				f.act(a);
				f.playSound(a == Act.SHY ? ModSounds.FAIRY_VOICE : ModSounds.FAIRY_CHIME, 0.8F, 1.1F);
				this.ticks = 0;
			}
		}

		@Override
		public void stop() {
			SnowFairyEntity.this.greetCooldown = 600 + SnowFairyEntity.this.random.nextInt(600);
		}
	}

	/**
	 * Every so often: beckons the nearest player, then flies off to a spot 18-32 blocks away,
	 * waiting whenever they fall behind. When the player catches up, she spins and a gift
	 * pops out of the snow.
	 */
	private class LeadToGiftGoal extends Goal {
		LeadToGiftGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			SnowFairyEntity f = SnowFairyEntity.this;
			if (f.giftPos != null) return true;
			if (f.giftCooldown > 0 || f.random.nextInt(40) != 0) return false;
			Player p = f.level().getNearestPlayer(f, 8.0);
			if (p == null || p.isSpectator() || !f.hasLineOfSight(p)) return false;
			double a = f.random.nextDouble() * Math.PI * 2;
			double r = 18 + f.random.nextInt(15);
			int x = Mth.floor(f.getX() + Math.cos(a) * r);
			int z = Mth.floor(f.getZ() + Math.sin(a) * r);
			int y = f.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			if (!f.level().getBlockState(new BlockPos(x, y - 1, z)).isSolid()) return false;
			f.giftPos = new BlockPos(x, y, z);
			f.follower = p;
			f.leadTicks = 20 * 90;
			f.act(Act.BECKON);
			f.playSound(ModSounds.FAIRY_VOICE, 1.0F, 1.2F);
			if (p instanceof ServerPlayer sp) {
				sp.sendOverlayMessage(Component.literal("✦ The Snow Fairy wants you to follow her! ✦").withStyle(ChatFormatting.AQUA));
			}
			return true;
		}

		@Override
		public boolean canContinueToUse() {
			SnowFairyEntity f = SnowFairyEntity.this;
			return f.giftPos != null && f.follower != null && f.follower.isAlive() && f.leadTicks > 0
					&& f.distanceToSqr(f.follower) < 48 * 48;
		}

		@Override
		public void tick() {
			SnowFairyEntity f = SnowFairyEntity.this;
			if (f.giftPos == null || f.follower == null) return;
			f.leadTicks--;
			Vec3 target = Vec3.atBottomCenterOf(f.giftPos).add(0, 1.2, 0);
			double toPlayer = f.distanceTo(f.follower);
			if (toPlayer > 12) {
				// Too far ahead: hover, turn round and hold the lantern up so they can find her.
				f.getNavigation().stop();
				f.getLookControl().setLookAt(f.follower, 30, 30);
				if (f.busyTicks == 0 && f.random.nextInt(50) == 0) {
					f.act(f.random.nextBoolean() ? Act.LANTERN_UP : Act.BECKON);
					f.playSound(ModSounds.FAIRY_CHIME, 1.0F, 1.0F);
				}
			} else if (f.position().distanceTo(target) > 1.5) {
				f.getNavigation().moveTo(target.x, target.y, target.z, 1.0);
			} else {
				f.getLookControl().setLookAt(f.follower, 30, 30);
				if (f.follower.position().distanceTo(target) < 4.0) {
					this.reveal((ServerLevel) f.level());
				}
			}
		}

		private void reveal(ServerLevel level) {
			SnowFairyEntity f = SnowFairyEntity.this;
			BlockPos pos = f.giftPos;
			f.act(Act.HAPPY_SPIN);
			f.playSound(ModSounds.FAIRY_FOUND, 1.0F, 1.0F);
			level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 30, 0.4, 0.6, 0.4, 0.08);
			level.sendParticles(ParticleTypes.SNOWFLAKE, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 40, 0.5, 0.2, 0.5, 0.1);
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 12, 0.5, 0.4, 0.5, 0.0);
			for (ItemStack stack : rollGift(f.random)) {
				net.minecraft.world.entity.item.ItemEntity item = new net.minecraft.world.entity.item.ItemEntity(level,
						pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, stack, 0, 0.25, 0);
				item.setDefaultPickUpDelay();
				level.addFreshEntity(item);
			}
			if (f.follower instanceof ServerPlayer sp) {
				sp.sendOverlayMessage(Component.literal(FOUND_LINES[f.random.nextInt(FOUND_LINES.length)])
						.withStyle(ChatFormatting.AQUA));
			}
			f.giftPos = null;
		}

		@Override
		public void stop() {
			SnowFairyEntity f = SnowFairyEntity.this;
			f.giftPos = null;
			f.follower = null;
			f.giftCooldown = 20 * 60 * 4 + f.random.nextInt(20 * 60 * 4);
		}
	}

	/** A small festive reward until wrapped presents exist as blocks. */
	private static java.util.List<ItemStack> rollGift(RandomSource r) {
		java.util.List<ItemStack> out = new java.util.ArrayList<>();
		out.add(new ItemStack(Items.COOKIE, 3 + r.nextInt(6)));
		int roll = r.nextInt(100);
		if (roll < 5) out.add(new ItemStack(Items.DIAMOND));
		else if (roll < 25) out.add(new ItemStack(Items.EMERALD, 1 + r.nextInt(3)));
		else if (roll < 45) out.add(new ItemStack(Items.GOLDEN_CARROT, 2 + r.nextInt(3)));
		else if (roll < 65) out.add(new ItemStack(Items.GLOW_BERRIES, 4 + r.nextInt(5)));
		else if (roll < 80) out.add(new ItemStack(Items.FIREWORK_ROCKET, 3 + r.nextInt(4)));
		else out.add(new ItemStack(Items.CAKE));
		return out;
	}

	// ------------------------------------------------------------------ animation

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<SnowFairyEntity>("movement", 5,
				test -> test.setAndContinue(test.isMoving() ? FLY : IDLE)));
		controllers.add(new AnimationController<SnowFairyEntity>("wings", 3,
				test -> test.setAndContinue(this.onGround() && !test.isMoving() ? GLIDE : FLUTTER)));
		controllers.add(new AnimationController<SnowFairyEntity>("blink", 0, test -> test.setAndContinue(BLINK)));
		AnimationController<SnowFairyEntity> actions = new AnimationController<SnowFairyEntity>(ACTIONS, 3, test -> PlayState.STOP);
		for (Act a : Act.values()) {
			actions.triggerableAnim(a.anim, RawAnimation.begin().thenPlay(a.anim));
		}
		controllers.add(actions);
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return this.cache;
	}

	/** Spawns a fairy hovering 3 blocks in front of the player (admin panel). */
	public static @Nullable SnowFairyEntity spawnNear(ServerPlayer player) {
		ServerLevel level = player.level();
		Vec3 look = player.getLookAngle().multiply(1, 0, 1).normalize().scale(3);
		SnowFairyEntity f = ModEntities.SNOW_FAIRY.create(level, EntitySpawnReason.COMMAND);
		if (f == null) return null;
		f.snapTo(player.getX() + look.x, player.getEyeY(), player.getZ() + look.z, player.getYRot() + 180f, 0f);
		level.addFreshEntity(f);
		level.sendParticles(ParticleTypes.END_ROD, f.getX(), f.getY() + 0.4, f.getZ(), 20, 0.3, 0.3, 0.3, 0.05);
		f.playSound(ModSounds.FAIRY_FOUND, 0.8F, 1.2F);
		f.giftCooldown = 200;
		return f;
	}

	/** Removes every fairy in the loaded world. */
	public static int despawnAll(net.minecraft.server.MinecraftServer server) {
		int removed = 0;
		for (ServerLevel level : server.getAllLevels()) {
			for (SnowFairyEntity f : level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(SnowFairyEntity.class), Entity::isAlive)) {
				f.vanish();
				removed++;
			}
		}
		return removed;
	}
}
