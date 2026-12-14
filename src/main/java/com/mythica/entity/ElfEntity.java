package com.mythica.entity;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.util.GeckoLibUtil;
import com.mythica.ModItems;
import com.mythica.block.ModBlocks;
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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The elves who live at the North Pole. Each is male or female, has one of five jobs (each with
 * its own outfit, tool and trades) and one of three looks, plus a name.
 *
 * <p>Their day: they work near home in daylight (hammering, wrenching, wrapping, lighting lamps,
 * carrying cookies), gather in the village square at dusk and go home at night. They wave and
 * say hello when a player walks up, wave back when a player crouches at them, cheer when a
 * present is opened nearby, flee from monsters, and trade for Cookies and Candy Canes.
 */
public class ElfEntity extends PathfinderMob implements GeoEntity, Merchant, Npc {
	public static final int TOYMAKER = 0, BAKER = 1, WRAPPER = 2, LAMPLIGHTER = 3, MECHANIC = 4;
	public static final String[] JOBS = {"toymaker", "baker", "wrapper", "lamplighter", "mechanic"};
	private static final String[] JOB_TITLES = {"Toymaker", "Baker", "Gift Wrapper", "Lamplighter", "Sleigh Mechanic"};
	private static final String[] MALE_NAMES = {"Jingle", "Tinsel", "Sprocket", "Buttons", "Pepper", "Nutmeg", "Bramble",
			"Figgy", "Toby", "Rudy", "Clove", "Barnaby", "Whittle", "Ollie", "Gus", "Pine"};
	private static final String[] FEMALE_NAMES = {"Holly", "Ivy", "Noelle", "Twinkle", "Ginger", "Poppy", "Clementine",
			"Merry", "Sugarplum", "Starla", "Juniper", "Willow", "Hazel", "Bonnie", "Snowdrop", "Candy"};
	private static final String[][] JOB_LINES = {
			{"I'm making a rocking horse. Well, a rocking reindeer.", "Every toy gets a little bit of magic. That's the rule!",
					"Mind the sawdust!"},
			{"Fresh gingerbread, still warm!", "Don't tell anyone, but I eat the broken cookies.",
					"The secret is extra cinnamon. And love. Mostly cinnamon."},
			{"Ribbon goes over, under, and... oops. Again!", "Can you guess what's in this one? Neither can I!",
					"I wrapped a whole sleigh once. Santa wasn't pleased."},
			{"When the lamps are lit, the reindeer can find their way home.", "The aurora's bright tonight. Look up!",
					"Not too close to the flame, now."},
			{"The sleigh's runners need waxing again.", "Who keeps leaving carrots in the engine? I know it's the reindeer.",
					"Hand me that wrench? ...No, the OTHER wrench."},
	};
	private static final String[] HELLOS = {"Hello there!", "Happy Christmas!", "Oh! A visitor!", "Mind the ice!",
			"Welcome to the North Pole!", "Hello, big-folk!", "Lovely evening for it!"};

	private static final EntityDataAccessor<Boolean> DATA_FEMALE = SynchedEntityData.defineId(ElfEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> DATA_JOB = SynchedEntityData.defineId(ElfEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_LOOK = SynchedEntityData.defineId(ElfEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_WORKING = SynchedEntityData.defineId(ElfEntity.class, EntityDataSerializers.BOOLEAN);

	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
	private static final RawAnimation RUN = RawAnimation.begin().thenLoop("run");
	private static final RawAnimation BLINK = RawAnimation.begin().thenLoop("blink");
	private static final RawAnimation CARRY = RawAnimation.begin().thenLoop("carry");
	private static final RawAnimation[] WORK = {RawAnimation.begin().thenLoop("work_hammer"), CARRY,
			RawAnimation.begin().thenLoop("work_wrap"), RawAnimation.begin().thenLoop("work_light"),
			RawAnimation.begin().thenLoop("work_wrench")};
	private static final String ACTIONS = "actions";

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private String name = "";
	private @Nullable BlockPos home;
	private @Nullable BlockPos square;
	private int gestureTicks, greetCooldown, chatCooldown, waveBackCooldown, workTicks, workCooldown = 200, jingleCooldown;
	private boolean playerWasCrouching;
	private @Nullable Player tradingPlayer;
	private @Nullable MerchantOffers offers;
	private long lastRestockDay = -1;

	public ElfEntity(EntityType<? extends ElfEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 20.0)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.FOLLOW_RANGE, 24.0);
	}

	// ------------------------------------------------------------------ who this elf is

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_FEMALE, false);
		builder.define(DATA_JOB, TOYMAKER);
		builder.define(DATA_LOOK, 0);
		builder.define(DATA_WORKING, false);
	}

	public boolean isFemale() {
		return this.entityData.get(DATA_FEMALE);
	}

	public int getJob() {
		return this.entityData.get(DATA_JOB);
	}

	public int getLook() {
		return this.entityData.get(DATA_LOOK);
	}

	/** Works at their job (hammer, wrench...) for {@code ticks}, even with no AI (story scenes). */
	public void startWork(int ticks) {
		this.workTicks = ticks;
		this.entityData.set(DATA_WORKING, true);
	}

	/** Stops working (story scenes). */
	public void stopWork() {
		this.workTicks = 0;
		this.entityData.set(DATA_WORKING, false);
	}

	public boolean isWorking() {
		return this.entityData.get(DATA_WORKING);
	}

	public String getElfName() {
		return this.name;
	}

	/** Sets who this elf is (used by villages, which pair elves into households). */
	public void setup(boolean female, int job, RandomSource random) {
		this.entityData.set(DATA_FEMALE, female);
		this.entityData.set(DATA_JOB, Math.floorMod(job, JOBS.length));
		this.entityData.set(DATA_LOOK, random.nextInt(3));
		String[] names = female ? FEMALE_NAMES : MALE_NAMES;
		this.name = names[random.nextInt(names.length)];
		this.offers = null;
	}

	/** Gives a story elf its own name. */
	public void setElfName(String name) {
		this.name = name;
	}

	/** Where this elf lives and where the village gathers in the evening. */
	public void setHomes(BlockPos home, @Nullable BlockPos square) {
		this.home = home.immutable();
		this.square = square == null ? null : square.immutable();
		this.setHomeTo(this.home, 12);
	}

	@Override
	public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
			@Nullable SpawnGroupData data) {
		RandomSource r = level.getRandom();
		this.setup(r.nextBoolean(), r.nextInt(JOBS.length), r);
		this.setPersistenceRequired();
		return super.finalizeSpawn(level, difficulty, reason, data);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Female", this.isFemale());
		output.putInt("Job", this.getJob());
		output.putInt("Look", this.getLook());
		output.putString("ElfName", this.name);
		if (this.home != null) output.putLong("Home", this.home.asLong());
		if (this.square != null) output.putLong("Square", this.square.asLong());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.entityData.set(DATA_FEMALE, input.getBooleanOr("Female", false));
		this.entityData.set(DATA_JOB, Math.floorMod(input.getIntOr("Job", 0), JOBS.length));
		this.entityData.set(DATA_LOOK, Math.floorMod(input.getIntOr("Look", 0), 3));
		this.name = input.getStringOr("ElfName", "Jingle");
		Optional<Long> h = input.getLong("Home");
		Optional<Long> s = input.getLong("Square");
		if (h.isPresent()) this.setHomes(BlockPos.of(h.get()), s.map(BlockPos::of).orElse(null));
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public Component getName() {
		if (this.hasCustomName()) return super.getName();
		return Component.literal(this.name.isEmpty() ? "Elf" : this.name);
	}

	// ------------------------------------------------------------------ goals

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
		this.goalSelector.addGoal(0, new com.mythica.story.DialogueStage.HoldGoal(this));
		this.goalSelector.addGoal(1, new PanicGoal(this, 1.4));
		this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Monster.class, 10.0F, 1.0, 1.35));
		this.goalSelector.addGoal(2, new TradeGoal());
		this.goalSelector.addGoal(3, new BusyGoal());
		this.goalSelector.addGoal(4, new GreetGoal());
		this.goalSelector.addGoal(5, new RoutineGoal());
		this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.55));
		this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
		this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
	}

	/** 0 = day (work), 1 = dusk (gather in the square), 2 = night (home). */
	private int timeOfDay() {
		long t = this.level().getOverworldClockTime() % 24000L;
		if (t < 11500) return 0;
		if (t < 13500) return 1;
		return t < 23200 ? 2 : 0;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide()) return;
		if (this.gestureTicks > 0) this.gestureTicks--;
		if (this.greetCooldown > 0) this.greetCooldown--;
		if (this.chatCooldown > 0) this.chatCooldown--;
		if (this.waveBackCooldown > 0) this.waveBackCooldown--;
		if (this.jingleCooldown > 0) this.jingleCooldown--;
		if (this.workCooldown > 0) this.workCooldown--;
		if (this.workTicks > 0 && --this.workTicks == 0) {
			this.entityData.set(DATA_WORKING, false);
			this.workCooldown = 300 + this.random.nextInt(600);
		}
		if (this.isWorking() && this.tickCount % 12 == 0) this.workEffects();
		// A player crouching at the elf gets a wave back.
		Player near = this.level().getNearestPlayer(this, 5.0);
		if (near != null && !near.isSpectator()) {
			boolean crouching = near.isShiftKeyDown();
			if (crouching && !this.playerWasCrouching && this.waveBackCooldown <= 0 && this.isLookingAtMe(near)) {
				this.waveBackCooldown = 50;
				this.getLookControl().setLookAt(near, 30, 30);
				this.wave(null);
			}
			this.playerWasCrouching = crouching;
		}
		long day = this.level().getOverworldClockTime() / 24000L;
		if (this.offers != null && day != this.lastRestockDay) {
			this.lastRestockDay = day;
			for (MerchantOffer o : this.offers) o.resetUses();
		}
	}

	private boolean isLookingAtMe(Player player) {
		Vec3 look = player.getViewVector(1.0F).normalize();
		Vec3 to = this.getEyePosition().subtract(player.getEyePosition()).normalize();
		return look.dot(to) > 0.9;
	}

	private void workEffects() {
		ServerLevel level = (ServerLevel) this.level();
		Vec3 front = this.getLookAngle().multiply(1, 0, 1).normalize().scale(0.45);
		double x = this.getX() + front.x, y = this.getY() + 0.5, z = this.getZ() + front.z;
		switch (this.getJob()) {
			case TOYMAKER -> {
				if (this.tickCount % 24 == 0) this.playSound(ModSounds.PIP_TINK, 0.4F, this.voicePitch());
				level.sendParticles(ParticleTypes.CRIT, x, y, z, 1, 0.05, 0.05, 0.05, 0.03);
			}
			case MECHANIC -> {
				if (this.tickCount % 24 == 0) this.playSound(SoundEvents.CHAIN_PLACE, 0.3F, 1.4F);
				level.sendParticles(ParticleTypes.SMOKE, x, y, z, 1, 0.05, 0.05, 0.05, 0.01);
			}
			case WRAPPER -> level.sendParticles(ParticleTypes.HAPPY_VILLAGER, x, y, z, 1, 0.15, 0.1, 0.15, 0);
			case LAMPLIGHTER -> level.sendParticles(ParticleTypes.SMALL_FLAME, x, this.getY() + 1.55, z, 1, 0.05, 0.05, 0.05, 0.005);
			default -> {
				if (this.random.nextInt(3) == 0) level.sendParticles(ParticleTypes.WHITE_ASH, x, y + 0.1, z, 2, 0.15, 0.05, 0.15, 0);
			}
		}
	}

	private void gesture(String anim, int ticks) {
		this.triggerAnim(ACTIONS, anim);
		this.gestureTicks = ticks;
		this.getNavigation().stop();
		if (this.workTicks > 0) {
			this.workTicks = 0;
			this.entityData.set(DATA_WORKING, false);
		}
	}

	private float voicePitch() {
		return (this.isFemale() ? 1.18F : 0.95F) + (this.random.nextFloat() - 0.5F) * 0.1F;
	}

	/** Waves (and says hello to the player, if given). */
	public void wave(@Nullable Player greet) {
		this.gesture("wave", 32);
		this.playSound(ModSounds.PIP_GREET, 0.9F, this.voicePitch());
		if (greet != null) this.say(greet, HELLOS[this.random.nextInt(HELLOS.length)]);
	}

	/** Hooray! (A present was opened nearby.) */
	public void cheer() {
		this.gesture("cheer", 24);
		this.playSound(ModSounds.PIP_CHEER, 0.9F, this.voicePitch());
		((ServerLevel) this.level()).sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.0, this.getZ(),
				6, 0.3, 0.3, 0.3, 0);
	}

	private void say(Player player, String line) {
		if (player instanceof ServerPlayer sp && this.chatCooldown <= 0) {
			this.chatCooldown = 60;
			sp.sendSystemMessage(Component.literal("<" + this.name + " the " + JOB_TITLES[this.getJob()] + "> ")
					.withStyle(this.isFemale() ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.AQUA)
					.append(Component.literal(line).withStyle(ChatFormatting.WHITE)));
		}
	}

	/** Every elf near a present that's just been opened cheers. */
	public static void cheerAround(ServerLevel level, BlockPos pos) {
		for (ElfEntity elf : level.getEntitiesOfClass(ElfEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(12))) {
			if (elf.gestureTicks <= 0) elf.cheer();
		}
	}

	/** Stands still while a gesture plays or while working. Starts work now and then in the day. */
	private class BusyGoal extends Goal {
		BusyGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			ElfEntity e = ElfEntity.this;
			if (e.gestureTicks > 0 || e.workTicks > 0) return true;
			boolean nearHome = e.home == null || e.home.closerToCenterThan(e.position(), 10);
			if (e.timeOfDay() == 0 && nearHome && e.workCooldown <= 0 && e.onGround() && e.random.nextInt(120) == 0) {
				e.workTicks = 120 + e.random.nextInt(240);
				e.entityData.set(DATA_WORKING, true);
				return true;
			}
			return false;
		}

		@Override
		public void start() {
			ElfEntity.this.getNavigation().stop();
		}
	}

	/** Waves and says hello when a player walks up. */
	private class GreetGoal extends Goal {
		private @Nullable Player player;

		GreetGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			ElfEntity e = ElfEntity.this;
			if (e.greetCooldown > 0 || e.gestureTicks > 0 || e.tradingPlayer != null) return false;
			this.player = e.level().getNearestPlayer(e, 6.0);
			return this.player != null && !this.player.isSpectator() && e.hasLineOfSight(this.player);
		}

		@Override
		public void start() {
			ElfEntity.this.greetCooldown = 1200 + ElfEntity.this.random.nextInt(600);
			ElfEntity.this.wave(this.player);
		}

		@Override
		public boolean canContinueToUse() {
			return ElfEntity.this.gestureTicks > 0;
		}

		@Override
		public void tick() {
			if (this.player != null) ElfEntity.this.getLookControl().setLookAt(this.player, 30, 30);
		}
	}

	/** Day near home, dusk in the village square, night at home. */
	private class RoutineGoal extends Goal {
		private @Nullable BlockPos target;

		RoutineGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE));
		}

		private @Nullable BlockPos where() {
			ElfEntity e = ElfEntity.this;
			if (e.home == null) return null;
			int t = e.timeOfDay();
			if (t == 1 && e.square != null) return e.square;
			return e.home;
		}

		private double reach() {
			int t = ElfEntity.this.timeOfDay();
			return t == 2 ? 1.5 : t == 1 ? 5 : 9;
		}

		@Override
		public boolean canUse() {
			this.target = this.where();
			if (this.target == null || ElfEntity.this.random.nextInt(10) != 0) return false;
			return !this.target.closerToCenterThan(ElfEntity.this.position(), this.reach());
		}

		@Override
		public boolean canContinueToUse() {
			return this.target != null && !ElfEntity.this.getNavigation().isDone()
					&& !this.target.closerToCenterThan(ElfEntity.this.position(), this.reach() * 0.6);
		}

		@Override
		public void start() {
			if (this.target != null) {
				ElfEntity.this.setHomeTo(this.target, ElfEntity.this.timeOfDay() == 2 ? 2 : 10);
				ElfEntity.this.getNavigation().moveTo(this.target.getX() + 0.5, this.target.getY(), this.target.getZ() + 0.5, 0.7);
			}
		}
	}

	/** Stands still facing the player while the trading screen is open. */
	private class TradeGoal extends Goal {
		TradeGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP, Goal.Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			Player p = ElfEntity.this.tradingPlayer;
			return p != null && p.isAlive() && p.containerMenu != p.inventoryMenu && ElfEntity.this.distanceToSqr(p) < 64;
		}

		@Override
		public void start() {
			ElfEntity.this.getNavigation().stop();
		}

		@Override
		public void tick() {
			if (ElfEntity.this.tradingPlayer != null) ElfEntity.this.getLookControl().setLookAt(ElfEntity.this.tradingPlayer, 30, 30);
		}

		@Override
		public void stop() {
			ElfEntity.this.setTradingPlayer(null);
		}
	}

	// ------------------------------------------------------------------ talking and trading

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || !this.isAlive()) return InteractionResult.PASS;
		if (this.level().isClientSide()) return InteractionResult.SUCCESS;
		if (this.tradingPlayer != null) return InteractionResult.CONSUME;
		String[] lines = JOB_LINES[this.getJob()];
		this.say(player, lines[this.random.nextInt(lines.length)]);
		this.playSound(ModSounds.PIP_TALK, 0.9F, this.voicePitch());
		this.gestureTicks = 0;
		if (this.workTicks > 0) {
			this.workTicks = 0;
			this.entityData.set(DATA_WORKING, false);
		}
		this.getNavigation().stop();
		this.setTradingPlayer(player);
		this.openTradingScreen(player, Component.literal(this.name + " the " + JOB_TITLES[this.getJob()]), 1);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void setTradingPlayer(@Nullable Player player) {
		this.tradingPlayer = player;
	}

	@Override
	public @Nullable Player getTradingPlayer() {
		return this.tradingPlayer;
	}

	@Override
	public MerchantOffers getOffers() {
		if (this.offers == null) this.offers = trades(this.getJob());
		return this.offers;
	}

	@Override
	public void overrideOffers(MerchantOffers offers) {
		// client side only (vanilla's ClientSideMerchant handles that)
	}

	@Override
	public void notifyTrade(MerchantOffer offer) {
		offer.increaseUses();
		this.playSound(SoundEvents.NOTE_BLOCK_BELL.value(), 0.6F, 1.6F);
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.1, this.getZ(), 4, 0.25, 0.2, 0.25, 0);
		}
	}

	@Override
	public void notifyTradeUpdated(ItemStack stack) {
		if (!stack.isEmpty()) this.playSound(ModSounds.PIP_TALK, 0.4F, this.voicePitch());
	}

	@Override
	public int getVillagerXp() {
		return 0;
	}

	@Override
	public void overrideXp(int xp) {
	}

	@Override
	public boolean showProgressBar() {
		return false;
	}

	@Override
	public SoundEvent getNotifyTradeSound() {
		return ModSounds.PIP_CHEER;
	}

	@Override
	public boolean isClientSide() {
		return this.level().isClientSide();
	}

	@Override
	public boolean stillValid(Player player) {
		return this.tradingPlayer == player && this.isAlive() && player.distanceToSqr(this) < 64;
	}

	private static MerchantOffer sell(ItemLike cost, int n, ItemLike result, int count, int uses) {
		return new MerchantOffer(new ItemCost(cost, n), new ItemStack(result, count), uses, 2, 0.05F);
	}

	private static MerchantOffer sell2(ItemLike cost, int n, ItemLike cost2, int n2, ItemLike result, int count, int uses) {
		return new MerchantOffer(new ItemCost(cost, n), Optional.of(new ItemCost(cost2, n2)), new ItemStack(result, count), uses, 2, 0.05F);
	}

	/**
	 * Elves pay and charge in Candy Canes and Cookies. Each job buys something players can
	 * gather (so they can earn canes and cookies) and sells North Pole things.
	 */
	static MerchantOffers trades(int job) {
		Item cane = ModBlocks.CANDY_CANE.asItem();
		Item cookie = Items.COOKIE;
		MerchantOffers o = new MerchantOffers();
		switch (job) {
			case TOYMAKER -> {
				o.add(sell(Items.STICK, 24, cane, 2, 16));
				o.add(sell(Items.OAK_PLANKS, 16, cane, 2, 16));
				o.add(sell(cane, 3, ModBlocks.PRESENT, 1, 12));
				o.add(sell(cane, 2, ModBlocks.RED_ORNAMENT, 3, 12));
				o.add(sell(cane, 2, ModBlocks.GOLD_ORNAMENT, 3, 12));
				o.add(sell(cane, 2, ModBlocks.BLUE_ORNAMENT, 3, 12));
				o.add(sell(cane, 2, ModBlocks.SILVER_ORNAMENT, 3, 12));
				o.add(sell(cane, 12, Items.JUKEBOX, 1, 3));
			}
			case BAKER -> {
				o.add(sell(Items.WHEAT, 12, cookie, 6, 16));
				o.add(sell(Items.SUGAR_CANE, 10, cane, 2, 16));
				o.add(sell(Items.COCOA_BEANS, 6, cookie, 8, 16));
				o.add(sell(cookie, 6, ModBlocks.GINGERBREAD_BLOCK, 4, 16));
				o.add(sell(cookie, 6, ModBlocks.GINGERBREAD_BRICKS, 4, 16));
				o.add(sell(cookie, 4, ModBlocks.ICING_BLOCK, 4, 16));
				o.add(sell(cookie, 10, Items.PUMPKIN_PIE, 3, 8));
				o.add(sell(cookie, 16, Items.CAKE, 1, 4));
			}
			case WRAPPER -> {
				o.add(sell(Items.PAPER, 12, cane, 2, 16));
				o.add(sell(Items.STRING, 10, cane, 2, 16));
				o.add(sell(cane, 3, ModBlocks.PRESENT, 1, 12));
				o.add(sell(cane, 1, Blocks.WOOL.red(), 2, 16));
				o.add(sell(cane, 1, Blocks.WOOL.lime(), 2, 16));
				o.add(sell(cane, 8, ModItems.NORTH_POLE_LETTER, 1, 2));
				o.add(sell2(cane, 20, Items.GOLD_INGOT, 2, ModItems.SLEIGH_BELL, 1, 1));
			}
			case LAMPLIGHTER -> {
				o.add(sell(Items.COAL, 12, cane, 2, 16));
				o.add(sell(Items.HONEYCOMB, 4, cane, 2, 12));
				o.add(sell(cane, 2, Items.LANTERN, 2, 12));
				o.add(sell(cane, 4, ModBlocks.FROSTED_PINE_LIGHTS, 4, 12));
				o.add(sell(cane, 4, ModBlocks.ICE_CRYSTAL, 4, 12));
				o.add(sell(cane, 3, Items.GLOWSTONE, 2, 12));
				o.add(sell(cane, 6, Items.SEA_LANTERN, 2, 8));
			}
			default -> {
				o.add(sell(Items.IRON_INGOT, 4, cane, 3, 16));
				o.add(sell(Items.LEATHER, 6, cane, 2, 16));
				o.add(sell(cane, 4, ModBlocks.FROSTED_PINE_LOG, 8, 16));
				o.add(sell(cane, 4, ModBlocks.CANDY_CANE_LOG, 8, 16));
				o.add(sell2(cane, 14, Items.IRON_INGOT, 2, ModItems.ELF_BOOTS, 1, 2));
				o.add(sell2(cane, 16, Items.IRON_INGOT, 3, ModItems.ELF_HAT, 1, 2));
				o.add(sell2(cane, 24, Items.IRON_INGOT, 5, ModItems.ELF_LEGGINGS, 1, 2));
				o.add(sell2(cane, 28, Items.IRON_INGOT, 6, ModItems.ELF_TUNIC, 1, 2));
			}
		}
		return o;
	}

	// ------------------------------------------------------------------ damage and sounds

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		boolean hurt = super.hurtServer(level, source, damage);
		if (hurt && source.getEntity() instanceof Player p) {
			this.chatCooldown = 0;
			this.say(p, this.random.nextBoolean() ? "Ow! Hey!" : "That's not very Christmassy!");
			// the whole village gets wary of the bully
			for (ElfEntity elf : level.getEntitiesOfClass(ElfEntity.class, this.getBoundingBox().inflate(16))) elf.greetCooldown = 2400;
		}
		return hurt;
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return this.random.nextInt(3) == 0 ? ModSounds.PIP_AMBIENT : null;
	}

	@Override
	public float getVoicePitch() {
		return this.isFemale() ? 1.2F : 0.95F;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 320;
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
		if (this.jingleCooldown <= 0) {
			this.playSound(ModSounds.PIP_JINGLE, 0.18F, 0.95F + this.random.nextFloat() * 0.25F);
			this.jingleCooldown = 6;
		}
	}

	// ------------------------------------------------------------------ animation

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<ElfEntity>("movement", 4, test -> {
			if (test.isMoving()) return test.setAndContinue(this.walkAnimation.speed() > 0.6F ? RUN : WALK);
			if (this.isWorking()) return test.setAndContinue(WORK[this.getJob()]);
			if (this.getJob() == BAKER) return test.setAndContinue(CARRY);   // the tray's always held out
			return test.setAndContinue(IDLE);
		}));
		controllers.add(new AnimationController<ElfEntity>("blink", 0, test -> test.setAndContinue(BLINK)));
		AnimationController<ElfEntity> actions = new AnimationController<ElfEntity>(ACTIONS, 3, test -> PlayState.STOP);
		for (String a : List.of("wave", "talk", "cheer")) actions.triggerableAnim(a, RawAnimation.begin().thenPlay(a));
		controllers.add(actions);
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return this.cache;
	}
}
