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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Pip, the elf who guides the player through the Christmas adventure. For now a friendly
 * wanderer: strolls about, waves at players who come close, chats when right-clicked,
 * tinkers with a tiny hammer now and then, and can be put into a dazed state (after the
 * sleigh crash) for the story. Players can't hurt Pip; only /kill removes Pip.
 */
public class PipEntity extends PathfinderMob implements GeoEntity {
	public static final String NAME = "Pip";

	/** What Pip is busy with; drives the looping body animation. */
	public static final int ACT_NONE = 0, ACT_TINKER = 1, ACT_DAZED = 2;

	private static final EntityDataAccessor<Integer> DATA_ACTIVITY = SynchedEntityData.defineId(PipEntity.class, EntityDataSerializers.INT);

	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
	private static final RawAnimation RUN = RawAnimation.begin().thenLoop("run");
	private static final RawAnimation TINKER = RawAnimation.begin().thenLoop("tinker");
	private static final RawAnimation DAZED = RawAnimation.begin().thenLoop("hurt_idle");
	private static final RawAnimation BLINK = RawAnimation.begin().thenLoop("blink");
	private static final RawAnimation EYES_CLOSED = RawAnimation.begin().thenLoop("eyes_closed");
	private static final String ACTIONS = "actions";

	/** One-shot gestures, triggered from the server. ticks = how long Pip stands still for it. */
	private enum Gesture {
		WAVE("wave", 32), TALK("talk", 40), CHEER("cheer", 24), POINT("point", 32), LOOK_AROUND("look_around", 64);

		final String anim;
		final int ticks;

		Gesture(String anim, int ticks) {
			this.anim = anim;
			this.ticks = ticks;
		}
	}

	private static final String[] LINES = {
			"Oh! A big-folk! Hello, hello!",
			"Have you seen a shooting star? A really, REALLY big one?",
			"Careful, the snow's slippier than it looks. Trust me.",
			"I'm Pip! Toy-fixer, sleigh-polisher, third-best snowball thrower in the workshop!",
			"Something feels... wrong tonight. The bells sound sad.",
			"Hmm, where did I put my good screwdriver?",
			"Is that a pug? Hello, little pug!",
			"Ho ho... no, that's Santa's line. Hee hee!",
	};

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private int gestureTicks;
	private int greetCooldown;
	private int talkCooldown;
	private int jingleCooldown;
	private int tinkerTicks;
	private int tinkerCooldown = 400;
	private int lineIndex;
	/** Story: the player Pip tags along with (after the crash). */
	private @Nullable UUID following;

	public PipEntity(EntityType<? extends PipEntity> type, Level level) {
		super(type, level);
		this.setPersistenceRequired();
		this.setCustomName(Component.literal(NAME));
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 20.0)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.FOLLOW_RANGE, 24.0);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(0, new com.mythica.story.DialogueStage.HoldGoal(this));
		this.goalSelector.addGoal(1, new BusyGoal());
		this.goalSelector.addGoal(2, new GreetGoal());
		this.goalSelector.addGoal(3, new FollowPlayerGoal());
		this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6));
		this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
		this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_ACTIVITY, ACT_NONE);
	}

	public int getActivity() {
		return this.entityData.get(DATA_ACTIVITY);
	}

	public void setActivity(int activity) {
		this.entityData.set(DATA_ACTIVITY, activity);
	}

	public boolean isDazed() {
		return this.getActivity() == ACT_DAZED;
	}

	public void setDazed(boolean dazed) {
		this.setActivity(dazed ? ACT_DAZED : ACT_NONE);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Dazed", this.isDazed());
		if (this.following != null) output.putString("Following", this.following.toString());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.setDazed(input.getBooleanOr("Dazed", false));
		String f = input.getStringOr("Following", "");
		try {
			this.following = f.isEmpty() ? null : UUID.fromString(f);
		} catch (IllegalArgumentException e) {
			this.following = null;
		}
	}

	/** Pip tags along with this player from now on (null = wander again). */
	public void follow(@Nullable Player player) {
		this.following = player == null ? null : player.getUUID();
	}

	public boolean isFollowing(Player player) {
		return player.getUUID().equals(this.following);
	}

	/** Story gestures. */
	public void cheer() {
		this.gesture(Gesture.CHEER);
		this.playSound(ModSounds.PIP_CHEER, 1.0F, 1.0F);
		this.playSound(ModSounds.PIP_SPARKLE, 0.6F, 1.0F);
	}

	public void talk() {
		this.gesture(Gesture.TALK);
		this.playSound(ModSounds.PIP_TALK, 1.0F, 1.0F);
	}

	public void point() {
		this.gesture(Gesture.POINT);
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	// ------------------------------------------------------------------ ticking

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) return;
		if (this.gestureTicks > 0) this.gestureTicks--;
		if (this.greetCooldown > 0) this.greetCooldown--;
		if (this.talkCooldown > 0) this.talkCooldown--;
		if (this.jingleCooldown > 0) this.jingleCooldown--;
		if (this.tinkerCooldown > 0) this.tinkerCooldown--;

		if (this.getActivity() == ACT_TINKER) {
			this.tinkerTicks--;
			// The tinker animation (24-tick loop) strikes at ticks 9 and 21; tinkerTicks counts
			// down from a multiple of 24, so those are remainders 15 and 3.
			int phase = this.tinkerTicks % 24;
			if (phase == 15 || phase == 3) {
				this.playSound(ModSounds.PIP_TINK, 0.5F, 0.9F + this.random.nextFloat() * 0.25F);
				((ServerLevel) this.level()).sendParticles(ParticleTypes.CRIT, this.getX() + this.getLookAngle().x * 0.4,
						this.getY() + 0.35, this.getZ() + this.getLookAngle().z * 0.4, 2, 0.05, 0.05, 0.05, 0.05);
			}
			if (this.tinkerTicks <= 0) {
				this.setActivity(ACT_NONE);
				this.tinkerCooldown = 600 + this.random.nextInt(1200);
			}
		}
	}

	private void gesture(Gesture g) {
		this.triggerAnim(ACTIONS, g.anim);
		this.gestureTicks = g.ticks;
		this.getNavigation().stop();
	}

	private boolean isBusy() {
		return this.gestureTicks > 0;
	}

	// ------------------------------------------------------------------ talking

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
		if (this.level().isClientSide()) return InteractionResult.SUCCESS;
		if (player instanceof ServerPlayer sp && com.mythica.story.Prologue.onPipInteract(sp, this)) {
			return InteractionResult.SUCCESS;
		}
		if (this.talkCooldown > 0) return InteractionResult.CONSUME;
		this.talkCooldown = 30;
		this.getLookControl().setLookAt(player, 30, 30);
		this.getNavigation().stop();
		if (this.getActivity() == ACT_TINKER) this.setActivity(ACT_NONE);

		if (this.isDazed()) {
			// Shake it off: the player helped Pip up.
			this.setDazed(false);
			this.gesture(Gesture.CHEER);
			this.playSound(ModSounds.PIP_CHEER, 1.0F, 1.0F);
			this.playSound(ModSounds.PIP_SPARKLE, 0.6F, 1.0F);
			say(player, "Whoa... my head's spinning. Thank you, big-folk!");
			return InteractionResult.SUCCESS;
		}

		String line = LINES[this.lineIndex++ % LINES.length];
		if (this.random.nextInt(4) == 0) {
			this.gesture(Gesture.CHEER);
			this.playSound(ModSounds.PIP_CHEER, 1.0F, 1.0F);
			this.playSound(ModSounds.PIP_SPARKLE, 0.5F, 1.0F);
			((ServerLevel) this.level()).sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.2, this.getZ(),
					8, 0.4, 0.3, 0.4, 0.0);
		} else {
			this.gesture(this.random.nextInt(3) == 0 ? Gesture.POINT : Gesture.TALK);
			this.playSound(ModSounds.PIP_TALK, 1.0F, 1.0F);
		}
		say(player, line);
		return InteractionResult.SUCCESS;
	}

	private void say(Player player, String line) {
		if (player instanceof ServerPlayer sp) {
			sp.sendSystemMessage(Component.literal("<" + NAME + "> ").withStyle(ChatFormatting.GREEN)
					.append(Component.literal(line).withStyle(ChatFormatting.WHITE)));
		}
	}

	// ------------------------------------------------------------------ damage

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		// Pip is needed for the story: nothing but /kill (or the void) hurts Pip.
		if (!source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			if (source.getEntity() instanceof Player && this.talkCooldown <= 0) {
				this.talkCooldown = 20;
				this.playSound(ModSounds.PIP_HURT, 1.0F, 1.0F);
				this.gesture(Gesture.LOOK_AROUND);
				if (source.getEntity() instanceof Player p) say(p, "Hey! Ow! What was that for?!");
			}
			return false;
		}
		return super.hurtServer(level, source, damage);
	}

	// ------------------------------------------------------------------ sounds

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return this.isDazed() ? ModSounds.PIP_DAZED : ModSounds.PIP_AMBIENT;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 240;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return ModSounds.PIP_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return ModSounds.PIP_DEATH;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		super.playStepSound(pos, state);
		// Boot bells and hat bell jingle as Pip walks.
		if (this.jingleCooldown <= 0) {
			this.playSound(ModSounds.PIP_JINGLE, 0.25F, 0.95F + this.random.nextFloat() * 0.2F);
			this.jingleCooldown = 5;
		}
	}

	// ------------------------------------------------------------------ goals

	/** Stands still while a gesture plays, or while tinkering or dazed. Sometimes starts tinkering. */
	private class BusyGoal extends Goal {
		BusyGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			if (PipEntity.this.isBusy() || PipEntity.this.getActivity() != ACT_NONE) return true;
			if (PipEntity.this.tinkerCooldown <= 0 && PipEntity.this.onGround() && PipEntity.this.random.nextInt(200) == 0) {
				PipEntity.this.setActivity(ACT_TINKER);
				PipEntity.this.tinkerTicks = 24 * (4 + PipEntity.this.random.nextInt(5));
				return true;
			}
			return false;
		}

		@Override
		public void start() {
			PipEntity.this.getNavigation().stop();
		}
	}

	/** Story: keeps up with the player Pip is travelling with (pops over if left far behind). */
	private class FollowPlayerGoal extends Goal {
		private @Nullable Player player;
		private int repath;

		FollowPlayerGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
		}

		private @Nullable Player target() {
			if (PipEntity.this.following == null || PipEntity.this.isDazed()) return null;
			Player p = PipEntity.this.level().getPlayerByUUID(PipEntity.this.following);
			return p != null && p.isAlive() && !p.isSpectator() ? p : null;
		}

		@Override
		public boolean canUse() {
			this.player = this.target();
			return this.player != null && !PipEntity.this.isBusy() && PipEntity.this.distanceToSqr(this.player) > 5 * 5;
		}

		@Override
		public boolean canContinueToUse() {
			return this.player != null && this.player == this.target() && !PipEntity.this.isBusy()
					&& PipEntity.this.distanceToSqr(this.player) > 2.5 * 2.5;
		}

		@Override
		public void start() {
			this.repath = 0;
			if (PipEntity.this.getActivity() == ACT_TINKER) PipEntity.this.setActivity(ACT_NONE);
		}

		@Override
		public void stop() {
			PipEntity.this.getNavigation().stop();
		}

		@Override
		public void tick() {
			Player p = this.player;
			if (p == null) return;
			PipEntity.this.getLookControl().setLookAt(p, 10.0F, PipEntity.this.getMaxHeadXRot());
			if (--this.repath > 0) return;
			this.repath = 10;
			if (PipEntity.this.distanceToSqr(p) > 24 * 24) {
				// Left far behind: pop over in a puff of sparkles.
				ServerLevel level = (ServerLevel) PipEntity.this.level();
				level.sendParticles(ParticleTypes.END_ROD, PipEntity.this.getX(), PipEntity.this.getY() + 0.6, PipEntity.this.getZ(),
						10, 0.3, 0.4, 0.3, 0.02);
				net.minecraft.world.phys.Vec3 behind = p.position().subtract(p.getLookAngle().multiply(2, 0, 2));
				int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
						net.minecraft.util.Mth.floor(behind.x), net.minecraft.util.Mth.floor(behind.z));
				PipEntity.this.snapTo(behind.x, Math.abs(y - p.getY()) < 4 ? y : p.getY(), behind.z, p.getYRot(), 0f);
				PipEntity.this.getNavigation().stop();
				PipEntity.this.playSound(ModSounds.PIP_POP, 0.8F, 1.0F);
				return;
			}
			PipEntity.this.getNavigation().moveTo(p, 1.2);
		}
	}

	/** Waves (and says hi) when a player walks up. */
	private class GreetGoal extends Goal {
		private @Nullable Player player;

		GreetGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (PipEntity.this.greetCooldown > 0 || PipEntity.this.isBusy() || PipEntity.this.getActivity() != ACT_NONE) return false;
			this.player = PipEntity.this.level().getNearestPlayer(PipEntity.this, 6.0);
			return this.player != null && !this.player.isSpectator() && PipEntity.this.hasLineOfSight(this.player);
		}

		@Override
		public void start() {
			PipEntity.this.greetCooldown = 1200;
			PipEntity.this.gesture(Gesture.WAVE);
			PipEntity.this.playSound(ModSounds.PIP_GREET, 1.0F, 1.0F);
		}

		@Override
		public boolean canContinueToUse() {
			return PipEntity.this.isBusy();
		}

		@Override
		public void tick() {
			if (this.player != null) PipEntity.this.getLookControl().setLookAt(this.player, 30, 30);
		}
	}

	// ------------------------------------------------------------------ animation

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<PipEntity>("movement", 4, test -> {
			int act = this.getActivity();
			if (act == ACT_DAZED) return test.setAndContinue(DAZED);
			if (test.isMoving()) return test.setAndContinue(this.walkAnimation.speed() > 0.6F ? RUN : WALK);
			if (act == ACT_TINKER) return test.setAndContinue(TINKER);
			return test.setAndContinue(IDLE);
		}));
		controllers.add(new AnimationController<PipEntity>("blink", 0,
				test -> test.setAndContinue(this.isDazed() ? EYES_CLOSED : BLINK)));
		AnimationController<PipEntity> actions = new AnimationController<PipEntity>(ACTIONS, 3, test -> PlayState.STOP);
		for (Gesture g : Gesture.values()) {
			actions.triggerableAnim(g.anim, RawAnimation.begin().thenPlay(g.anim));
		}
		controllers.add(actions);
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return this.cache;
	}

	/** Spawns Pip a few blocks in front of the player, with a sparkle. */
	public static @Nullable PipEntity spawnNear(ServerPlayer player) {
		ServerLevel level = player.level();
		net.minecraft.world.phys.Vec3 look = player.getLookAngle().multiply(1, 0, 1).normalize().scale(3);
		int x = (int) Math.floor(player.getX() + look.x);
		int z = (int) Math.floor(player.getZ() + look.z);
		int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		PipEntity pip = ModEntities.PIP.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
		if (pip == null) return null;
		pip.snapTo(x + 0.5, y, z + 0.5, player.getYRot() + 180f, 0f);
		pip.yHeadRot = pip.getYRot();
		level.addFreshEntity(pip);
		level.sendParticles(ParticleTypes.END_ROD, pip.getX(), pip.getY() + 0.6, pip.getZ(), 20, 0.3, 0.5, 0.3, 0.03);
		pip.playSound(ModSounds.PIP_POP, 1.0F, 1.0F);
		pip.playSound(ModSounds.PIP_SPARKLE, 0.7F, 1.0F);
		return pip;
	}

	/** Removes every Pip in the loaded world. */
	public static int despawnAll(net.minecraft.server.MinecraftServer server) {
		int removed = 0;
		for (ServerLevel level : server.getAllLevels()) {
			for (PipEntity pip : level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(PipEntity.class), Entity::isAlive)) {
				level.sendParticles(ParticleTypes.POOF, pip.getX(), pip.getY() + 0.5, pip.getZ(), 12, 0.3, 0.3, 0.3, 0.02);
				level.playSound(null, pip.getX(), pip.getY(), pip.getZ(), ModSounds.PIP_POP, pip.getSoundSource(), 1.0F, 1.0F);
				pip.discard();
				removed++;
			}
		}
		return removed;
	}
}
