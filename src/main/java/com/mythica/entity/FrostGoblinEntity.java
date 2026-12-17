package com.mythica.entity;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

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
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Frost Goblin: Krampus's sneaky minion. Creeps up on a player, snatches a random item from
 * their hotbar, crams it into its loot sack and runs off, stopping now and then to taunt.
 * Kill it to get everything in the sack back. With nothing to steal it stabs with its icicle
 * dagger instead. Roams the Overworld at night while Christmas Mode is on.
 */
public class FrostGoblinEntity extends Monster implements GeoEntity {
	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
	private static final RawAnimation RUN = RawAnimation.begin().thenLoop("run");
	private static final RawAnimation BLINK = RawAnimation.begin().thenLoop("blink");
	private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");
	private static final String ACTIONS = "actions";

	private enum Act {
		SNATCH("snatch", 14), STUFF_SACK("stuff_sack", 18), TAUNT("taunt", 28), GIGGLE("giggle", 20),
		ATTACK("attack", 0), HURT("hurt", 0);

		final String anim;
		final int ticks;   // how long the goblin stands still for it

		Act(String anim, int ticks) {
			this.anim = anim;
			this.ticks = ticks;
		}
	}

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private final List<ItemStack> loot = new ArrayList<>();
	private int busyTicks;
	private int stuffIn;          // > 0: counting down to the stuff-the-sack gesture after a snatch
	private int tauntCooldown = 100;
	private int snatchCooldown;
	private int bellCooldown;

	public FrostGoblinEntity(EntityType<? extends FrostGoblinEntity> type, Level level) {
		super(type, level);
		this.xpReward = 8;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 16.0)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.ATTACK_DAMAGE, 3.0)
				.add(Attributes.FOLLOW_RANGE, 28.0);
	}

	/** Natural spawns: only in Christmas Mode, in the dark, on the surface. */
	public static boolean checkSpawnRules(EntityType<FrostGoblinEntity> type, ServerLevelAccessor level,
			EntitySpawnReason reason, BlockPos pos, RandomSource random) {
		if (EntitySpawnReason.isSpawner(reason)) return Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
		return Christmas.isActive() && level.canSeeSky(pos) && Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(1, new BusyGoal());
		this.goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Player.class, 14.0F, 1.3, 1.7,
				e -> this.hasLoot() && e instanceof Player p && !p.isCreative() && !p.isSpectator()));
		this.goalSelector.addGoal(3, new SnatchGoal());
		this.goalSelector.addGoal(4, new StabGoal());
		this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
		this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0F));
		this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	public boolean hasLoot() {
		return !this.loot.isEmpty();
	}

	/** Story thief: swipes something from the player's hotbar from where it stands. */
	public boolean steal(Player player) {
		return this.snatchFrom(player);
	}

	/** A giggle and a little gloat. */
	public void giggle() {
		this.act(Act.GIGGLE);
		this.playSound(ModSounds.GOBLIN_CACKLE, 1.0F, 1.3F);
	}

	/** Puts something in the sack (the story's thief starts out holding the Star Fragment). */
	public void addLootForStory(ItemStack stack) {
		this.loot.add(stack);
		this.setPersistenceRequired();
	}

	/** Empties the sack (the story hands stolen things back when it tidies goblins away). */
	public List<ItemStack> takeLoot() {
		List<ItemStack> all = List.copyOf(this.loot);
		this.loot.clear();
		return all;
	}

	// ------------------------------------------------------------------ saving

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.store("Loot", ItemStack.CODEC.listOf(), List.copyOf(this.loot));
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.loot.clear();
		input.read("Loot", ItemStack.CODEC.listOf()).ifPresent(this.loot::addAll);
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return !this.hasLoot() && super.removeWhenFarAway(distance);
	}

	// ------------------------------------------------------------------ ticking

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) return;
		if (this.busyTicks > 0) this.busyTicks--;
		if (this.tauntCooldown > 0) this.tauntCooldown--;
		if (this.snatchCooldown > 0) this.snatchCooldown--;
		if (this.bellCooldown > 0) this.bellCooldown--;

		if (this.stuffIn > 0 && --this.stuffIn == 0) {
			this.act(Act.STUFF_SACK);
			this.playSound(SoundEventsHolder.BUNDLE_INSERT, 0.8F, 0.8F);
		}

		// Safe at a distance with the loot: stop and jeer at the player.
		if (this.hasLoot() && this.busyTicks == 0 && this.tauntCooldown == 0 && this.onGround()) {
			Player p = this.level().getNearestPlayer(this, 18.0);
			if (p != null && !p.isCreative() && this.distanceTo(p) > 8.0 && this.hasLineOfSight(p)) {
				this.getLookControl().setLookAt(p, 30, 30);
				this.act(Act.TAUNT);
				this.playSound(ModSounds.GOBLIN_CACKLE, 1.0F, 1.0F);
				this.tauntCooldown = 160 + this.random.nextInt(160);
			}
		}
	}

	private void act(Act a) {
		this.triggerAnim(ACTIONS, a.anim);
		if (a.ticks > 0) {
			this.busyTicks = a.ticks;
			this.getNavigation().stop();
		}
	}

	/** Takes a random item stack from the player's hotbar into the sack. */
	private boolean snatchFrom(Player player) {
		Inventory inv = player.getInventory();
		List<Integer> slots = new ArrayList<>();
		for (int i = 0; i < Inventory.SELECTION_SIZE; i++) {
			ItemStack s = inv.getItem(i);
			// not Pip's gear or Pip's Map: those are too precious (and too well-tied-on) to snatch
			if (!s.isEmpty() && !com.mythica.item.ForgedGear.is(s) && !com.mythica.northpole.PipsMap.is(s)) slots.add(i);
		}
		if (slots.isEmpty()) return false;
		int slot = slots.get(this.random.nextInt(slots.size()));
		ItemStack stolen = inv.getItem(slot).copy();
		inv.setItem(slot, ItemStack.EMPTY);
		this.loot.add(stolen);
		this.setPersistenceRequired();

		this.act(Act.SNATCH);
		this.stuffIn = Act.SNATCH.ticks;
		this.playSound(ModSounds.GOBLIN_WHOOSH, 1.0F, 1.0F);
		this.playSound(ModSounds.GOBLIN_CACKLE, 1.0F, 1.15F);
		((ServerLevel) this.level()).sendParticles(ParticleTypes.SNOWFLAKE, player.getX(), player.getY() + 1.0, player.getZ(),
				12, 0.3, 0.4, 0.3, 0.02);
		if (player instanceof ServerPlayer sp) {
			sp.sendOverlayMessage(Component.literal("A Frost Goblin snatched your ").withStyle(ChatFormatting.AQUA)
					.append(stolen.getHoverName().copy().withStyle(ChatFormatting.YELLOW))
					.append(Component.literal("! Get it back!").withStyle(ChatFormatting.AQUA)));
		}
		this.tauntCooldown = 50;
		return true;
	}

	// ------------------------------------------------------------------ combat

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		this.act(Act.ATTACK);
		boolean hit = super.doHurtTarget(level, target);
		if (hit && target instanceof LivingEntity living) {
			living.setTicksFrozen(Math.min(living.getTicksRequiredToFreeze() + 40, living.getTicksFrozen() + 60));  // icy dagger
			this.playSound(ModSounds.GOBLIN_CRACKLE, 0.8F, 1.2F);
		}
		return hit;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt && !this.isDeadOrDying()) {
			this.triggerAnim(ACTIONS, Act.HURT.anim);
			this.busyTicks = 0;
		}
		return hurt;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
		super.dropCustomDeathLoot(level, source, killedByPlayer);
		for (ItemStack stack : this.loot) {
			this.spawnAtLocation(level, stack);
		}
		this.loot.clear();
	}

	@Override
	protected void tickDeath() {
		super.tickDeath();
		if (this.deathTime == 18 && this.level() instanceof ServerLevel level) {
			// Shatters into ice.
			this.playSound(ModSounds.GOBLIN_SHATTER, 1.0F, 1.0F);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()),
					this.getX(), this.getY() + 0.4, this.getZ(), 40, 0.4, 0.3, 0.4, 0.15);
			level.sendParticles(ParticleTypes.SNOWFLAKE, this.getX(), this.getY() + 0.5, this.getZ(), 20, 0.4, 0.4, 0.4, 0.05);
		}
	}

	// ------------------------------------------------------------------ sounds

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return this.random.nextInt(3) == 0 ? ModSounds.GOBLIN_CRACKLE : ModSounds.GOBLIN_AMBIENT;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 160;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return ModSounds.GOBLIN_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return ModSounds.GOBLIN_DEATH;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		this.playSound(ModSounds.GOBLIN_STEP, 0.25F, 1.0F);
		if (this.bellCooldown <= 0 && this.random.nextInt(3) == 0) {
			this.playSound(ModSounds.GOBLIN_BELL, 0.3F, 0.9F + this.random.nextFloat() * 0.2F);
			this.bellCooldown = 10;
		}
	}

	// ------------------------------------------------------------------ goals

	/** Holds still while a gesture plays (snatch, stuffing the sack, taunt). */
	private class BusyGoal extends Goal {
		BusyGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			return FrostGoblinEntity.this.busyTicks > 0;
		}

		@Override
		public void start() {
			FrostGoblinEntity.this.getNavigation().stop();
		}
	}

	/** Creeps up on the target and swipes something from the hotbar. */
	private class SnatchGoal extends Goal {
		private int recalc;

		SnatchGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
		}

		private @Nullable Player victim() {
			LivingEntity t = FrostGoblinEntity.this.getTarget();
			if (!(t instanceof Player p) || !p.isAlive() || p.isCreative() || p.isSpectator()) return null;
			for (int i = 0; i < Inventory.SELECTION_SIZE; i++) {
				if (!p.getInventory().getItem(i).isEmpty()) return p;
			}
			return null;
		}

		@Override
		public boolean canUse() {
			return !FrostGoblinEntity.this.hasLoot() && FrostGoblinEntity.this.snatchCooldown == 0 && this.victim() != null;
		}

		@Override
		public boolean canContinueToUse() {
			return this.canUse();
		}

		@Override
		public void start() {
			this.recalc = 0;
		}

		@Override
		public void tick() {
			Player p = this.victim();
			if (p == null) return;
			FrostGoblinEntity g = FrostGoblinEntity.this;
			g.getLookControl().setLookAt(p, 30, 30);
			if (--this.recalc <= 0) {
				this.recalc = 8;
				// Tip-toes when far, dashes in for the grab.
				g.getNavigation().moveTo(p, g.distanceTo(p) > 6 ? 1.0 : 1.5);
			}
			if (g.distanceToSqr(p) < 2.6 && g.hasLineOfSight(p)) {
				if (!g.snatchFrom(p)) g.snatchCooldown = 100;
			}
		}
	}

	/** No hotbar to rob (or it already has loot and got cornered): stab with the icicle dagger. */
	private class StabGoal extends MeleeAttackGoal {
		StabGoal() {
			super(FrostGoblinEntity.this, 1.3, false);
		}

		@Override
		public boolean canUse() {
			FrostGoblinEntity g = FrostGoblinEntity.this;
			if (g.hasLoot()) {
				LivingEntity t = g.getTarget();
				return t != null && g.distanceTo(t) < 2.5 && super.canUse();   // cornered
			}
			return super.canUse();
		}
	}

	// ------------------------------------------------------------------ animation

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<FrostGoblinEntity>("movement", 4, test -> {
			if (this.isDeadOrDying()) return test.setAndContinue(DEATH);
			if (test.isMoving()) return test.setAndContinue(this.walkAnimation.speed() > 0.55F ? RUN : WALK);
			return test.setAndContinue(IDLE);
		}));
		controllers.add(new AnimationController<FrostGoblinEntity>("blink", 0, test -> test.setAndContinue(BLINK)));
		AnimationController<FrostGoblinEntity> actions = new AnimationController<FrostGoblinEntity>(ACTIONS, 2, test -> PlayState.STOP);
		for (Act a : Act.values()) {
			actions.triggerableAnim(a.anim, RawAnimation.begin().thenPlay(a.anim));
		}
		controllers.add(actions);
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return this.cache;
	}

	/** Spawns a goblin 6 blocks in front of the player (admin panel). */
	public static @Nullable FrostGoblinEntity spawnNear(ServerPlayer player) {
		ServerLevel level = player.level();
		net.minecraft.world.phys.Vec3 look = player.getLookAngle().multiply(1, 0, 1).normalize().scale(6);
		int x = (int) Math.floor(player.getX() + look.x);
		int z = (int) Math.floor(player.getZ() + look.z);
		int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		FrostGoblinEntity g = ModEntities.FROST_GOBLIN.create(level, EntitySpawnReason.COMMAND);
		if (g == null) return null;
		g.snapTo(x + 0.5, y, z + 0.5, player.getYRot() + 180f, 0f);
		g.yHeadRot = g.getYRot();
		level.addFreshEntity(g);
		level.sendParticles(ParticleTypes.SNOWFLAKE, g.getX(), g.getY() + 0.6, g.getZ(), 25, 0.4, 0.5, 0.4, 0.05);
		g.playSound(ModSounds.GOBLIN_CACKLE, 1.0F, 1.0F);
		return g;
	}

	/** Removes every goblin in the loaded world, dropping what they stole. */
	public static int despawnAll(net.minecraft.server.MinecraftServer server) {
		int removed = 0;
		for (ServerLevel level : server.getAllLevels()) {
			for (FrostGoblinEntity g : level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(FrostGoblinEntity.class), Entity::isAlive)) {
				for (ItemStack stack : g.loot) g.spawnAtLocation(level, stack);
				g.loot.clear();
				level.sendParticles(ParticleTypes.POOF, g.getX(), g.getY() + 0.5, g.getZ(), 12, 0.3, 0.3, 0.3, 0.02);
				g.discard();
				removed++;
			}
		}
		return removed;
	}

	/** Vanilla sounds used directly. */
	private static final class SoundEventsHolder {
		static final SoundEvent BUNDLE_INSERT = net.minecraft.sounds.SoundEvents.BUNDLE_INSERT;
	}
}
