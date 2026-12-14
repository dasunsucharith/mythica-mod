package com.mythica.entity;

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
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * A pug companion. Tame like a wolf (or get one from the admin panel), then it follows you.
 *
 * <ul>
 *   <li>Right-click (empty hand): stay / follow. Left sitting long enough, it falls asleep and snores.</li>
 *   <li>Sneak + right-click (empty hand): pet it. Hearts, belly-up roll-overs, happy hops.</li>
 *   <li>Dye on it: recolour the collar. Meat: heals it, or breeds two pugs into a puppy.</li>
 *   <li>On its own it tilts its head, sneezes, licks its nose, play-bows, stretches and gets the zoomies,
 *       begs when you hold food, shakes off water, barks at monsters and celebrates when you come back.</li>
 *   <li>Wears a Santa hat while Christmas Mode is on.</li>
 * </ul>
 */
public class PugEntity extends TamableAnimal implements GeoEntity {
	private static final EntityDataAccessor<Integer> DATA_COLLAR = SynchedEntityData.defineId(PugEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_SLEEPING = SynchedEntityData.defineId(PugEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_BEGGING = SynchedEntityData.defineId(PugEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_HAPPY = SynchedEntityData.defineId(PugEntity.class, EntityDataSerializers.BOOLEAN);

	public static final String ACTIONS = "actions";
	private int leftBehindTicks;
	/** Left sitting in the Overworld while the owner is off in another dimension. */
	private boolean waitingForOwner;
	/** Every companion pug is called Chico. */
	public static final String NAME = "Chico";

	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
	private static final RawAnimation RUN = RawAnimation.begin().thenLoop("run");
	private static final RawAnimation SIT = RawAnimation.begin().thenLoop("sit");
	private static final RawAnimation SLEEP = RawAnimation.begin().thenLoop("sleep");
	private static final RawAnimation BEG = RawAnimation.begin().thenLoop("beg");
	private static final RawAnimation TAIL_WAG = RawAnimation.begin().thenLoop("tail_wag");
	private static final RawAnimation TAIL_WAG_FAST = RawAnimation.begin().thenLoop("tail_wag_fast");
	private static final RawAnimation TAIL_SLOW = RawAnimation.begin().thenLoop("tail_slow");
	private static final RawAnimation TAIL_STILL = RawAnimation.begin().thenLoop("tail_still");
	private static final RawAnimation PANT = RawAnimation.begin().thenLoop("pant");
	private static final RawAnimation BLEP = RawAnimation.begin().thenLoop("blep");
	private static final RawAnimation TONGUE_IN = RawAnimation.begin().thenLoop("tongue_in");
	private static final RawAnimation BLINK = RawAnimation.begin().thenLoop("blink");
	private static final RawAnimation EYES_CLOSED = RawAnimation.begin().thenLoop("eyes_closed");

	/** One-shot tricks: animation name and how many ticks it lasts. */
	private enum Trick {
		HEAD_TILT("head_tilt", 32), SNEEZE("sneeze", 22), ZOOMIES("zoomies", 36), PLAY_BOW("play_bow", 36),
		ROLL_OVER("roll_over", 56), SHAKE("shake", 24), HAPPY_HOP("happy_hop", 20), BARK("bark", 10),
		LICK("lick", 18), STRETCH("stretch", 44);

		final String anim;
		final int ticks;

		Trick(String anim, int ticks) {
			this.anim = anim;
			this.ticks = ticks;
		}
	}

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private int trickTicks;          // > 0 while a trick is playing
	private int trickCooldown = 200;
	private @Nullable Trick queuedTrick;
	private int queuedTrickDelay;
	private int sneezeSoundIn = -1;
	private int sitTicks;
	private int happyTicks;
	private int barkCooldown;
	private int jingleCooldown;
	private boolean wet;
	private boolean ownerWasFar;

	public PugEntity(EntityType<? extends PugEntity> type, Level level) {
		super(type, level);
		this.setTame(false, false);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Animal.createAnimalAttributes()
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.MAX_HEALTH, 16.0)
				.add(Attributes.FOLLOW_RANGE, 24.0);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new com.mythica.story.DialogueStage.HoldGoal(this));
		this.goalSelector.addGoal(1, new FloatGoal(this));
		this.goalSelector.addGoal(1, new TamableAnimal.TamableAnimalPanicGoal(1.5, DamageTypeTags.PANIC_ENVIRONMENTAL_CAUSES));
		this.goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
		this.goalSelector.addGoal(2, new LeadTheWayGoal());
		this.goalSelector.addGoal(3, new BegGoal());
		this.goalSelector.addGoal(4, new TemptGoal(this, 1.1, stack -> stack.is(Items.BONE), false));
		this.goalSelector.addGoal(6, new FollowOwnerGoal(this, 1.3, 6.0F, 2.0F));
		this.goalSelector.addGoal(7, new BreedGoal(this, 1.0));
		this.goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.8));
		this.goalSelector.addGoal(10, new LookAtPlayerGoal(this, Player.class, 8.0F));
		this.goalSelector.addGoal(10, new RandomLookAroundGoal(this));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_COLLAR, DyeColor.RED.getId());
		builder.define(DATA_SLEEPING, false);
		builder.define(DATA_BEGGING, false);
		builder.define(DATA_HAPPY, false);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.store("CollarColor", DyeColor.LEGACY_ID_CODEC, this.getCollarColor());
		output.putBoolean("WaitingForOwner", this.waitingForOwner);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.setCollarColor(input.read("CollarColor", DyeColor.LEGACY_ID_CODEC).orElse(DyeColor.RED));
		this.waitingForOwner = input.getBooleanOr("WaitingForOwner", false);
	}

	// ------------------------------------------------------------------ state

	public DyeColor getCollarColor() {
		return DyeColor.byId(this.entityData.get(DATA_COLLAR));
	}

	public void setCollarColor(DyeColor color) {
		this.entityData.set(DATA_COLLAR, color.getId());
	}

	public boolean isSleeping() {
		return this.entityData.get(DATA_SLEEPING);
	}

	public boolean isBegging() {
		return this.entityData.get(DATA_BEGGING);
	}

	public boolean isHappy() {
		return this.entityData.get(DATA_HAPPY);
	}

	private void makeHappy(int ticks) {
		this.happyTicks = Math.max(this.happyTicks, ticks);
		this.entityData.set(DATA_HAPPY, true);
	}

	private void wakeUp() {
		this.sitTicks = 0;
		this.entityData.set(DATA_SLEEPING, false);
	}

	@Override
	protected void applyTamingSideEffects() {
		if (this.isTame()) {
			this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(30.0);
			this.setHealth(30.0F);
		} else {
			this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(16.0);
		}
	}

	@Override
	public boolean isFood(ItemStack stack) {
		return stack.is(ItemTags.WOLF_FOOD);
	}

	private boolean isTreat(ItemStack stack) {
		return this.isFood(stack) || stack.is(Items.BONE);
	}

	// ------------------------------------------------------------------ interaction

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		boolean server = !this.level().isClientSide();

		if (!this.isTame()) {
			if (stack.is(Items.BONE)) {
				if (server) {
					stack.consume(1, player);
					this.tame(player);
					if (!this.hasCustomName()) this.setCustomName(Component.literal(NAME));
					this.navigation.stop();
					this.level().broadcastEntityEvent(this, (byte) 7);   // hearts
					this.playSound(ModSounds.PUG_YIP, 1.0F, this.getVoicePitch());
					this.queueTrick(Trick.HAPPY_HOP, 2);
					this.makeHappy(100);
				}
				return InteractionResult.SUCCESS;
			}
			return super.mobInteract(player, hand);
		}

		if (this.isFood(stack) && this.getHealth() < this.getMaxHealth()) {
			if (server) {
				this.feed(player, hand, stack, 2.0F, 2.0F);
				this.wakeUp();
				this.makeHappy(80);
				this.playSound(ModSounds.PUG_YIP, 1.0F, this.getVoicePitch());
			}
			return InteractionResult.SUCCESS;
		}

		if (this.isOwnedBy(player)) {
			DyeColor dye = stack.get(DataComponents.DYE);
			if (dye != null && stack.is(ItemTags.WOLF_COLLAR_DYES)) {
				if (dye != this.getCollarColor()) {
					if (server) {
						this.setCollarColor(dye);
						stack.consume(1, player);
						this.playSound(ModSounds.PUG_JINGLE, 0.6F, 1.0F);
						this.queueTrick(Trick.HEAD_TILT, 1);
					}
					return InteractionResult.SUCCESS;
				}
				return InteractionResult.PASS;
			}

			if (stack.isEmpty()) {
				if (server) {
					if (player.isShiftKeyDown()) {
						this.pet(player);
					} else {
						this.toggleStay(player);
					}
				}
				return InteractionResult.SUCCESS;
			}
		}
		return super.mobInteract(player, hand);
	}

	private void toggleStay(Player player) {
		boolean stay = !this.isOrderedToSit();
		this.setOrderedToSit(stay);
		this.waitingForOwner = false;
		this.jumping = false;
		this.navigation.stop();
		this.setTarget(null);
		this.wakeUp();
		player.sendOverlayMessage(Component.literal("🐾 ").append(this.getName())
				.append(stay ? " will stay here." : " is following you!")
				.withStyle(stay ? ChatFormatting.GOLD : ChatFormatting.GREEN));
		if (stay) {
			this.playSound(ModSounds.PUG_WHINE, 0.5F, this.getVoicePitch());
		} else {
			this.playSound(ModSounds.PUG_BARK, 0.8F, this.getVoicePitch());
			this.makeHappy(60);
			this.queueTrick(Trick.HAPPY_HOP, 1);
		}
	}

	private void pet(Player player) {
		boolean wasAsleep = this.isSleeping();
		this.wakeUp();
		this.makeHappy(140);
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 0.9, this.getZ(), 4, 0.3, 0.2, 0.3, 0.0);
		}
		this.playSound(wasAsleep ? ModSounds.PUG_SNORT : ModSounds.PUG_YIP, 1.0F, this.getVoicePitch());
		if (wasAsleep) {
			this.queueTrick(Trick.STRETCH, 1);
		} else if (this.isOrderedToSit()) {
			this.queueTrick(this.random.nextBoolean() ? Trick.HEAD_TILT : Trick.LICK, 1);
		} else {
			int r = this.random.nextInt(10);
			this.queueTrick(r < 5 ? Trick.ROLL_OVER : r < 8 ? Trick.HAPPY_HOP : Trick.LICK, 1);
		}
	}

	// ------------------------------------------------------------------ tricks

	private void queueTrick(Trick trick, int delay) {
		this.queuedTrick = trick;
		this.queuedTrickDelay = delay;
	}

	private void playTrick(Trick trick) {
		this.triggerAnim(ACTIONS, trick.anim);
		this.trickTicks = trick.ticks;
		switch (trick) {
			case SNEEZE -> this.sneezeSoundIn = 10;
			case ZOOMIES -> {
				this.playSound(ModSounds.PUG_BARK, 1.0F, this.getVoicePitch() * 1.1F);
				this.playSound(ModSounds.PUG_JINGLE, 0.5F, 1.2F);
				this.makeHappy(80);
			}
			case BARK -> this.playSound(ModSounds.PUG_BARK, 1.0F, this.getVoicePitch());
			case SHAKE -> {
				this.playSound(ModSounds.PUG_SHAKE, 0.6F, 1.0F);
				if (this.level() instanceof ServerLevel level) {
					level.sendParticles(ParticleTypes.SPLASH, this.getX(), this.getY() + 0.5, this.getZ(), 24, 0.35, 0.2, 0.35, 0.1);
				}
			}
			case HAPPY_HOP -> this.playSound(ModSounds.PUG_JINGLE, 0.4F, 1.1F);
			case STRETCH, LICK -> this.playSound(ModSounds.PUG_SNORT, 0.6F, this.getVoicePitch());
			case ROLL_OVER -> this.playSound(ModSounds.PUG_PANT, 0.8F, this.getVoicePitch());
			default -> {
			}
		}
	}

	private @Nullable Trick pickIdleTrick() {
		int r = this.random.nextInt(this.isInSittingPose() ? 10 : 18);
		if (r < 3) return Trick.HEAD_TILT;
		if (r < 6) return Trick.LICK;
		if (r < 9) return Trick.SNEEZE;
		if (this.isInSittingPose()) return null;
		if (r < 12) return Trick.PLAY_BOW;
		if (r < 15) return Trick.STRETCH;
		LivingEntity owner = this.getOwner();
		if (owner != null && this.distanceToSqr(owner) < 100) return Trick.ZOOMIES;
		return Trick.HEAD_TILT;
	}

	// ------------------------------------------------------------------ ticking

	@Override
	public void tick() {
		super.tick();
		if (this.level() instanceof ServerLevel level && this.isAlive()) {
			this.serverTick(level);
		}
	}

	private void serverTick(ServerLevel level) {
		if (this.trickTicks > 0) this.trickTicks--;
		if (this.jingleCooldown > 0) this.jingleCooldown--;
		if (this.barkCooldown > 0) this.barkCooldown--;
		if (this.happyTicks > 0 && --this.happyTicks == 0) this.entityData.set(DATA_HAPPY, false);

		if (this.queuedTrick != null && --this.queuedTrickDelay <= 0) {
			this.playTrick(this.queuedTrick);
			this.queuedTrick = null;
		}
		if (this.sneezeSoundIn >= 0 && this.sneezeSoundIn-- == 0) {
			this.playSound(ModSounds.PUG_SNEEZE, 1.0F, this.getVoicePitch());
		}

		// Left sitting a while, the pug curls up and naps (sooner at night).
		if (this.isInSittingPose()) {
			this.sitTicks++;
			boolean sleepy = this.sitTicks > (level.isDarkOutside() ? 120 : 600);
			if (sleepy != this.isSleeping()) this.entityData.set(DATA_SLEEPING, sleepy);
		} else if (this.isSleeping() || this.sitTicks > 0) {
			this.wakeUp();
		}

		// Shake off water once back on dry ground.
		if (this.isInWaterOrRain()) {
			this.wet = true;
		} else if (this.wet && this.onGround() && !this.isPathFinding() && this.trickTicks <= 0) {
			this.wet = false;
			this.playTrick(Trick.SHAKE);
		}

		LivingEntity owner = this.getOwner();
		if (this.isTame() && owner != null && owner.level() == level) {
			double distSq = this.distanceToSqr(owner);
			// Celebrate when the owner comes back after being away.
			if (distSq > 20 * 20) {
				this.ownerWasFar = true;
			} else if (this.ownerWasFar && distSq < 4 * 4 && !this.isOrderedToSit()) {
				this.ownerWasFar = false;
				this.makeHappy(120);
				this.playSound(ModSounds.PUG_BARK, 1.0F, this.getVoicePitch());
				this.queueTrick(Trick.HAPPY_HOP, 1);
			}

			// Little guard dog: bark at monsters sneaking up near you.
			if (this.barkCooldown <= 0 && !this.isSleeping() && distSq < 16 * 16) {
				List<Monster> monsters = level.getEntitiesOfClass(Monster.class, this.getBoundingBox().inflate(8.0),
						m -> m.isAlive() && !m.isInvisible());
				if (!monsters.isEmpty()) {
					this.getLookControl().setLookAt(monsters.get(0), 30.0F, 30.0F);
					if (this.trickTicks <= 0) this.playTrick(Trick.BARK);
					else this.playSound(ModSounds.PUG_BARK, 1.0F, this.getVoicePitch());
					this.barkCooldown = 50 + this.random.nextInt(40);
				} else {
					this.barkCooldown = 20;
				}
			}
		}

		this.stayInOverworld(level, owner);
		this.rideAlong(owner);

		// Random cute tricks while standing about.
		if (this.trickTicks <= 0 && this.queuedTrick == null && !this.isSleeping() && !this.isBegging()
				&& this.onGround() && !this.isInWater() && this.getDeltaMovement().horizontalDistanceSqr() < 1.0E-4
				&& --this.trickCooldown <= 0) {
			this.trickCooldown = 220 + this.random.nextInt(360);
			Trick trick = this.pickIdleTrick();
			if (trick != null) this.playTrick(trick);
		}

		// Slowly heal.
		if (this.tickCount % 100 == 0 && this.getHealth() < this.getMaxHealth()) {
			this.heal(1.0F);
		}
	}

	// ------------------------------------------------------------------ riding along

	/** Boats, minecarts and the mounts Chico can share with the owner. */
	private static boolean isSharedRide(@Nullable Entity vehicle) {
		return vehicle instanceof AbstractBoat || vehicle instanceof AbstractMinecart || vehicle instanceof AbstractHorse
				|| vehicle instanceof Pig || vehicle instanceof HappyGhast;
	}

	/**
	 * Vehicles that normally seat one, where Chico squeezes in with the owner as a second rider
	 * (see EntityPassengerMixin). Camels, boats and happy ghasts already have room.
	 */
	public static boolean isExtraSeatRide(Entity vehicle) {
		return vehicle instanceof AbstractMinecart || vehicle instanceof Pig
				|| vehicle instanceof AbstractHorse && !(vehicle instanceof Camel);
	}

	/** Where Chico sits on a one-seat ride: just in front of the owner. Null for anything else. */
	public static @Nullable Vec3 extraSeatOffset(Entity vehicle, Entity passenger) {
		if (!(passenger instanceof PugEntity) || !isExtraSeatRide(vehicle)
				|| !(vehicle.getFirstPassenger() instanceof Player player)) return null;
		// Minecarts don't face the way they travel, so use the rider's facing there.
		float yaw = (vehicle instanceof AbstractMinecart ? player.getYRot() : vehicle.getYRot()) * Mth.DEG_TO_RAD;
		double forward = vehicle instanceof AbstractMinecart ? 0.45 : vehicle instanceof Pig ? 0.35 : 0.55;
		return new Vec3(-Mth.sin(yaw) * forward, 0.05, Mth.cos(yaw) * forward);
	}

	/** The boat, minecart or mount the owner is riding, if Chico can come along. */
	private static @Nullable Entity rideOf(@Nullable LivingEntity owner) {
		if (owner == null) return null;
		Entity vehicle = owner.getVehicle();
		return isSharedRide(vehicle) ? vehicle : null;
	}

	/** Hops into the owner's boat, minecart or mount, and back out when the owner gets off. */
	private void rideAlong(@Nullable LivingEntity owner) {
		Entity vehicle = this.getVehicle();
		if (isSharedRide(vehicle)) {
			boolean ownerAboard = owner != null && owner.getVehicle() == vehicle;
			if (ownerAboard || !this.isTame()) {
				this.leftBehindTicks = 0;
			} else if (++this.leftBehindTicks > 6) {
				this.leftBehindTicks = 0;
				this.stopRiding();
				this.playSound(ModSounds.PUG_YIP, 0.8F, this.getVoicePitch());
			}
			return;
		}
		Entity ride = rideOf(owner);
		if (ride == null || !this.isTame() || this.isOrderedToSit() || this.isPassenger() || this.mayBeLeashed()
				|| ride instanceof Camel && ride.getPassengers().size() >= 2) return;
		double distSq = this.distanceToSqr(ride);
		if (distSq < 3.0 * 3.0) {
			if (this.startRiding(ride)) {
				this.getNavigation().stop();
				this.playSound(ModSounds.PUG_YIP, 1.0F, this.getVoicePitch());
				this.makeHappy(60);
			}
		} else if (distSq < 10.0 * 10.0 && this.tickCount % 10 == 0 && ride.getDeltaMovement().lengthSqr() < 0.04) {
			this.getNavigation().moveTo(ride, 1.3);   // trot over to the parked boat, cart or mount
		}
	}

	// ------------------------------------------------------------------ damage

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		// Owners can't hurt their own pug by accident.
		if (source.getEntity() instanceof Player player && this.isOwnedBy(player)) return false;
		if (this.isInvulnerableTo(level, source)) return false;
		this.setOrderedToSit(false);
		this.wakeUp();
		return super.hurtServer(level, source, damage);
	}

	@Override
	public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource damageSource) {
		return false;
	}

	// ------------------------------------------------------------------ sounds

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		if (this.isSleeping()) return ModSounds.PUG_SNORE;
		if (this.isBegging()) return ModSounds.PUG_WHINE;
		int r = this.random.nextInt(20);
		if (r < 7) return ModSounds.PUG_SNORT;
		if (r < 14) return ModSounds.PUG_PANT;
		if (r < 18) return ModSounds.PUG_YIP;
		return ModSounds.PUG_BARK;
	}

	@Override
	public int getAmbientSoundInterval() {
		return this.isSleeping() ? 60 : 140;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return ModSounds.PUG_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return ModSounds.PUG_DEATH;
	}

	@Override
	protected float getSoundVolume() {
		return 0.6F;
	}

	@Override
	protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
		this.playSound(ModSounds.PUG_STEP, 0.15F, 1.0F);
		if (this.jingleCooldown <= 0 && this.random.nextInt(3) == 0) {
			this.playSound(ModSounds.PUG_JINGLE, 0.12F, 0.9F + this.random.nextFloat() * 0.3F);
			this.jingleCooldown = 6;
		}
	}

	// ------------------------------------------------------------------ breeding

	@Override
	public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
		PugEntity puppy = ModEntities.PUG.create(level, EntitySpawnReason.BREEDING);
		if (puppy != null && partner instanceof PugEntity other) {
			if (this.isTame()) {
				puppy.setOwnerReference(this.getOwnerReference());
				puppy.setTame(true, true);
			}
			puppy.setCollarColor(DyeColor.getMixedColor(level, this.getCollarColor(), other.getCollarColor()));
		}
		return puppy;
	}

	@Override
	public boolean canMate(Animal partner) {
		return partner != this && this.isTame() && partner instanceof PugEntity pug && pug.isTame()
				&& !pug.isInSittingPose() && this.isInLove() && pug.isInLove();
	}

	// ------------------------------------------------------------------ overworld only

	/** A tame pug lives in the Overworld: it never follows its owner into the Nether, the End or other dimensions. */
	public static boolean isHome(Level level) {
		return level.dimension() == Level.OVERWORLD;
	}

	/**
	 * Where this pug lives: the Overworld, except the story's Chico, who belongs to the North
	 * Pole until the story is over (then he comes home with the hero).
	 */
	public net.minecraft.resources.ResourceKey<Level> home() {
		if (this.entityTags().contains(com.mythica.story.StoryWorld.CHICO_TAG) && this.level() instanceof ServerLevel level
				&& !com.mythica.story.StoryDirector.isComplete(level.getServer())) {
			return com.mythica.northpole.NorthPole.LEVEL;
		}
		return Level.OVERWORLD;
	}

	public boolean livesIn(Level level) {
		if (level.dimension() == this.home()) return true;
		// once the Star is whole, Chico's at home in both worlds: he goes where the hero goes
		return level.dimension() == com.mythica.northpole.NorthPole.LEVEL
				&& this.entityTags().contains(com.mythica.story.StoryWorld.CHICO_TAG)
				&& this.level() instanceof ServerLevel sl && com.mythica.story.StoryDirector.isComplete(sl.getServer());
	}

	/** Whether this is the story's Chico, kept at the North Pole for now. */
	public boolean boundToNorthPole() {
		return this.home() != Level.OVERWORLD;
	}

	/** Sits down where it is to wait for the owner to come back to the Overworld. */
	public void waitForOwner() {
		if (this.isPassenger()) this.stopRiding();
		this.setOrderedToSit(true);
		this.waitingForOwner = true;
		this.navigation.stop();
		this.playSound(ModSounds.PUG_WHINE, 0.6F, this.getVoicePitch());
	}

	private void stayInOverworld(ServerLevel level, @Nullable LivingEntity owner) {
		if (!this.isTame()) return;
		if (!this.livesIn(level)) {
			// Got into another dimension somehow (from before this rule, or a command): go home.
			ServerLevel home = level.getServer().getLevel(this.home());
			if (this.tickCount % 20 == 0 && home != null) this.sendHome(home);
			return;
		}
		// The owner is back: jump up and say hello.
		if (this.waitingForOwner && owner != null && owner.level() == level && this.distanceToSqr(owner) < 16 * 16) {
			this.greetOwner();
		}
	}

	/** Back with the owner after time apart: jump up, bark and hop about. */
	public void greetOwner() {
		this.waitingForOwner = false;
		this.setOrderedToSit(false);
		this.wakeUp();
		this.ownerWasFar = false;
		this.makeHappy(120);
		this.level().broadcastEntityEvent(this, (byte) 7);   // hearts
		this.playSound(ModSounds.PUG_BARK, 1.0F, this.getVoicePitch());
		this.queueTrick(Trick.HAPPY_HOP, 2);
	}

	/** Moves to the owner if they're in the Overworld, otherwise to the world spawn to wait. */
	private void sendHome(ServerLevel home) {
		LivingEntity owner = this.getOwner();
		boolean toOwner = owner != null && owner.level() == home;
		BlockPos spot = home.dimension() == Level.OVERWORLD ? home.getRespawnData().pos() : null;
		if (spot == null) spot = com.mythica.story.StoryData.get(home.getServer()).location("crash");
		if (spot == null) spot = BlockPos.ZERO;
		Vec3 target = toOwner ? owner.position()
				: Vec3.atBottomCenterOf(home.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spot));
		Entity moved = this.teleport(new TeleportTransition(home, target, Vec3.ZERO, this.getYRot(), 0f,
				TeleportTransition.DO_NOTHING));
		if (moved instanceof PugEntity pug) {
			pug.fallDistance = 0;
			if (toOwner) pug.tryToTeleportToOwner();
			else pug.waitForOwner();
		}
	}

	@Override
	public @Nullable Entity teleport(TeleportTransition transition) {
		// Portals, riding through a portal with the owner, commands: a tame pug stays in the Overworld.
		if (this.isTame() && this.livesIn(this.level()) && !this.livesIn(transition.newLevel())) {
			return null;
		}
		return super.teleport(transition);
	}

	@Override
	public boolean canTeleport(Level from, Level to) {
		return (!this.isTame() || this.livesIn(to)) && super.canTeleport(from, to);
	}

	// ------------------------------------------------------------------ following through teleports

	/** Pugs close enough to the owner to count as "with" them, that aren't told to stay. */
	public static List<PugEntity> followersOf(ServerPlayer owner) {
		return followersOf(owner, true);
	}

	/**
	 * @param includeRiders whether pugs sitting in the owner's boat or minecart count. They don't
	 *                      on logout, because vanilla already saves the vehicle with everyone in it.
	 */
	public static List<PugEntity> followersOf(ServerPlayer owner, boolean includeRiders) {
		return owner.level().getEntitiesOfClass(PugEntity.class, owner.getBoundingBox().inflate(32.0),
				pug -> pug.isAlive() && pug.isTame() && pug.getOwnerReference() != null
						&& pug.getOwnerReference().getUUID().equals(owner.getUUID())
						&& pug.canTravelWith(owner, includeRiders));
	}

	private boolean canTravelWith(ServerPlayer owner, boolean includeRiders) {
		if (this.isOrderedToSit() || this.mayBeLeashed() || owner.isSpectator()) return false;
		if (!this.isPassenger()) return true;
		return includeRiders && this.getVehicle() != null && this.getVehicle() == owner.getVehicle();
	}

	/**
	 * Called right after the owner teleports (commands, ender pearls, portals, other dimensions)
	 * or respawns after dying.
	 * Short hops are left to the normal follow goal; anything further and Chico pops over too.
	 */
	public void followOwnerThroughTeleport(ServerPlayer owner) {
		if (!this.isAlive() || this.isOrderedToSit() || this.mayBeLeashed() || owner.isSpectator()) return;
		ServerLevel target = owner.level();
		if (!this.livesIn(target)) {
			// Owner left home: Chico waits there and runs to them when they're back.
			((PugCarrier) owner).mythica$sendAway(List.of(this));
			return;
		}
		if (this.level() == target && this.distanceToSqr(owner) < 144.0) return;
		if (this.isPassenger()) this.stopRiding();   // was riding along in the owner's boat or cart
		Entity moved = this.teleport(new TeleportTransition(target, owner.position(), Vec3.ZERO,
				owner.getYRot(), 0f, TeleportTransition.DO_NOTHING));
		if (moved instanceof PugEntity pug) {
			pug.tryToTeleportToOwner();   // step off the owner's toes if there's room
			pug.getNavigation().stop();
			pug.fallDistance = 0;
			target.sendParticles(ParticleTypes.HEART, pug.getX(), pug.getY() + 0.8, pug.getZ(), 3, 0.3, 0.2, 0.3, 0.0);
			pug.playSound(ModSounds.PUG_YIP, 1.0F, pug.getVoicePitch());
		}
	}

	// ------------------------------------------------------------------ spawning for the admin panel

	/** Spawns a pug next to the player, already tamed, named and wagging. */
	public static @Nullable PugEntity spawnCompanion(ServerPlayer player) {
		ServerLevel level = player.level();
		Vec3 look = player.getLookAngle().multiply(1, 0, 1).normalize().scale(2.0);
		int x = (int) Math.floor(player.getX() + look.x);
		int z = (int) Math.floor(player.getZ() + look.z);
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		if (Math.abs(y - player.getY()) > 3) {
			x = player.getBlockX();
			y = player.getBlockY();
			z = player.getBlockZ();
		}
		PugEntity pug = ModEntities.PUG.create(level, EntitySpawnReason.COMMAND);
		if (pug == null) return null;
		pug.snapTo(x + 0.5, y, z + 0.5, player.getYRot() + 180f, 0f);
		pug.finalizeSpawn(level, level.getCurrentDifficultyAt(pug.blockPosition()), EntitySpawnReason.COMMAND, null);
		pug.tame(player);
		boolean xmas = Christmas.isActive();
		pug.setCustomName(Component.literal(NAME));
		if (xmas) pug.setCollarColor(level.getRandom().nextBoolean() ? DyeColor.RED : DyeColor.GREEN);
		level.addFreshEntity(pug);
		level.sendParticles(ParticleTypes.HEART, pug.getX(), pug.getY() + 0.8, pug.getZ(), 6, 0.4, 0.3, 0.4, 0.0);
		pug.playSound(ModSounds.PUG_YIP, 1.0F, 1.0F);
		pug.makeHappy(160);
		pug.queueTrick(Trick.HAPPY_HOP, 10);
		return pug;
	}

	// ------------------------------------------------------------------ animation

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<PugEntity>("movement", 4, test -> {
			if (this.isSleeping()) return test.setAndContinue(SLEEP);
			if (this.isPassenger()) return test.setAndContinue(SIT);
			if (test.isMoving()) return test.setAndContinue(this.walkAnimation.speed() > 0.7F ? RUN : WALK);
			if (this.isBegging()) return test.setAndContinue(BEG);
			if (this.isInSittingPose()) return test.setAndContinue(SIT);
			return test.setAndContinue(IDLE);
		}));
		controllers.add(new AnimationController<PugEntity>("tail", 3, test -> {
			if (this.isSleeping()) return test.setAndContinue(TAIL_STILL);
			if (this.isHappy() || this.isBegging()) return test.setAndContinue(TAIL_WAG_FAST);
			if (this.getHealth() < this.getMaxHealth() * 0.35F) return test.setAndContinue(TAIL_STILL);
			LivingEntity owner = this.getOwner();
			if (test.isMoving() || (owner != null && this.distanceToSqr(owner) < 36)) return test.setAndContinue(TAIL_WAG);
			return test.setAndContinue(TAIL_SLOW);
		}));
		controllers.add(new AnimationController<PugEntity>("tongue", 4, test -> {
			if (this.isSleeping()) return test.setAndContinue(TONGUE_IN);
			if (test.isMoving() || this.isBegging() || this.isHappy()) return test.setAndContinue(PANT);
			return test.setAndContinue(BLEP);
		}));
		controllers.add(new AnimationController<PugEntity>("blink", 0,
				test -> test.setAndContinue(this.isSleeping() ? EYES_CLOSED : BLINK)));
		AnimationController<PugEntity> actions = new AnimationController<PugEntity>(ACTIONS, 3, test -> PlayState.STOP);
		for (Trick trick : Trick.values()) {
			actions.triggerableAnim(trick.anim, RawAnimation.begin().thenPlay(trick.anim));
		}
		controllers.add(actions);
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return this.cache;
	}

	// ------------------------------------------------------------------ leading the way (story)

	private @Nullable BlockPos leadTarget;
	private @Nullable Player leadFollower;
	private boolean leadArrived;

	/**
	 * Story: Chico has caught a scent. He trots towards {@code target} a little ahead of
	 * {@code follower}, waits (and barks) when they fall behind, sniffs now and then and leaves
	 * glowing paw prints. {@link #hasArrived} turns true when he gets there.
	 */
	public void leadTo(BlockPos target, Player follower) {
		if (target.equals(this.leadTarget) && follower == this.leadFollower) return;
		this.leadTarget = target.immutable();
		this.leadFollower = follower;
		this.leadArrived = false;
		if (this.isPassenger()) this.stopRiding();
		this.setOrderedToSit(false);
		this.waitingForOwner = false;
		this.wakeUp();
	}

	public void stopLeading() {
		this.leadTarget = null;
		this.leadFollower = null;
		this.leadArrived = false;
	}

	public boolean isLeading() {
		return this.leadTarget != null;
	}

	public boolean hasArrived() {
		return this.leadArrived;
	}

	/** A big theatrical sniff of the air (head tilt and a snort). */
	public void sniff() {
		this.playTrick(Trick.HEAD_TILT);
		this.playSound(ModSounds.PUG_SNORT, 1.0F, this.getVoicePitch() * 1.2F);
	}

	public void bark() {
		this.playTrick(Trick.BARK);
	}

	private class LeadTheWayGoal extends Goal {
		private int repath;
		private int stuckTicks;
		private int waitBark;
		private int sniffIn = 120;
		private @Nullable Vec3 lastPos;
		private @Nullable Vec3 lastPrint;
		private boolean leftFoot;

		LeadTheWayGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			return PugEntity.this.leadTarget != null && PugEntity.this.leadFollower != null && !PugEntity.this.leadArrived;
		}

		@Override
		public boolean canContinueToUse() {
			return this.canUse() && PugEntity.this.leadFollower.isAlive();
		}

		@Override
		public void start() {
			this.repath = 0;
			this.lastPos = PugEntity.this.position();
		}

		@Override
		public void stop() {
			PugEntity.this.getNavigation().stop();
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			PugEntity pug = PugEntity.this;
			BlockPos target = pug.leadTarget;
			Player follower = pug.leadFollower;
			if (target == null || follower == null || !(pug.level() instanceof ServerLevel level)) return;

			Vec3 here = pug.position();
			double toTarget = Math.sqrt(Vec3.atBottomCenterOf(target).distanceToSqr(here.x, target.getY(), here.z));
			if (toTarget < 5.0) {
				pug.leadArrived = true;
				pug.getNavigation().stop();
				pug.playSound(ModSounds.PUG_BARK, 1.0F, pug.getVoicePitch());
				pug.queueTrick(Trick.HAPPY_HOP, 2);
				return;
			}

			// Too far ahead: wait, look back and bark for them to catch up.
			double gap = pug.distanceTo(follower);
			if (gap > 40.0) {
				// They went off somewhere else: pop back to them and carry on from there.
				pug.snapTo(follower.getX(), follower.getY(), follower.getZ(), pug.getYRot(), 0f);
				pug.getNavigation().stop();
				this.lastPrint = null;
				return;
			}
			if (gap > 14.0 || (gap > 9.0 && pug.getNavigation().isDone())) {
				pug.getNavigation().stop();
				pug.getLookControl().setLookAt(follower, 30.0F, 30.0F);
				if (--this.waitBark <= 0) {
					this.waitBark = 50 + pug.random.nextInt(30);
					pug.playTrick(Trick.BARK);
				}
				return;
			}

			// Sniff the air every so often.
			if (--this.sniffIn <= 0 && pug.onGround()) {
				this.sniffIn = 160 + pug.random.nextInt(120);
				pug.getNavigation().stop();
				pug.sniff();
				this.repath = 25;
				return;
			}

			// Walk to a point ~10 blocks closer to the target, steering round obstacles.
			if (--this.repath <= 0 || pug.getNavigation().isDone()) {
				this.repath = 30;
				double speed = gap < 5.0 ? 1.45 : 1.25;
				Vec3 dir = new Vec3(target.getX() + 0.5 - here.x, 0, target.getZ() + 0.5 - here.z).normalize();
				double step = Math.min(10.0, toTarget);
				boolean moving = false;
				for (int turn : new int[] {0, 35, -35, 70, -70}) {
					Vec3 d = dir.yRot(turn * Mth.DEG_TO_RAD);
					int x = Mth.floor(here.x + d.x * step);
					int z = Mth.floor(here.z + d.z * step);
					int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
					if (pug.getNavigation().moveTo(x + 0.5, y, z + 0.5, speed)) {
						moving = true;
						break;
					}
				}
				// Every 2 s, check we actually got somewhere; hop forward if stuck (water, cliffs).
				if (!moving || (this.lastPos != null && here.distanceTo(this.lastPos) < 1.0 && ++this.stuckTicks > 2)) {
					this.stuckTicks = 0;
					int x = Mth.floor(here.x + dir.x * 5);
					int z = Mth.floor(here.z + dir.z * 5);
					int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
					level.sendParticles(ParticleTypes.POOF, here.x, here.y + 0.3, here.z, 6, 0.2, 0.2, 0.2, 0.02);
					pug.snapTo(x + 0.5, y, z + 0.5, pug.getYRot(), 0f);
				}
				this.lastPos = pug.position();
			}

			// Glowing paw prints every couple of blocks.
			if (pug.onGround() && (this.lastPrint == null || here.distanceToSqr(this.lastPrint) > 2.2 * 2.2)) {
				Vec3 move = this.lastPrint == null ? Vec3.directionFromRotation(0, pug.getYRot()) : here.subtract(this.lastPrint);
				net.minecraft.core.Direction facing = net.minecraft.core.Direction.getApproximateNearest(move.x, 0, move.z);
				if (facing.getAxis().isVertical()) facing = pug.getDirection();
				com.mythica.block.PawPrintBlock.place(level, pug.blockPosition(), facing);
				this.lastPrint = here;
				this.leftFoot = !this.leftFoot;
			}
		}
	}

	// ------------------------------------------------------------------ begging

	/** Sits up and paddles its paws at anyone nearby holding meat or a bone. */
	private class BegGoal extends Goal {
		private @Nullable Player player;

		BegGoal() {
			this.setFlags(EnumSet.of(Goal.Flag.LOOK));
		}

		private boolean holdsTreat(Player p) {
			return PugEntity.this.isTreat(p.getMainHandItem()) || PugEntity.this.isTreat(p.getOffhandItem());
		}

		@Override
		public boolean canUse() {
			if (PugEntity.this.isSleeping()) return false;
			this.player = PugEntity.this.level().getNearestPlayer(PugEntity.this, 6.0);
			return this.player != null && this.holdsTreat(this.player);
		}

		@Override
		public boolean canContinueToUse() {
			return this.player != null && this.player.isAlive() && !PugEntity.this.isSleeping()
					&& PugEntity.this.distanceToSqr(this.player) < 64 && this.holdsTreat(this.player);
		}

		@Override
		public void start() {
			PugEntity.this.entityData.set(DATA_BEGGING, true);
		}

		@Override
		public void stop() {
			PugEntity.this.entityData.set(DATA_BEGGING, false);
			this.player = null;
		}

		@Override
		public void tick() {
			if (this.player != null) {
				PugEntity.this.getLookControl().setLookAt(this.player, 10.0F, PugEntity.this.getMaxHeadXRot());
			}
		}
	}
}
