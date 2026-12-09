package com.mythica.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Goblin Chief's snow bomb: a lobbed, fizzing snowball that bursts in a freezing puff.
 * Hurts and slows everything nearby except goblins; never breaks blocks.
 */
public class SnowBombEntity extends ThrowableItemProjectile {
	public SnowBombEntity(EntityType<? extends SnowBombEntity> type, Level level) {
		super(type, level);
	}

	public SnowBombEntity(Level level, LivingEntity owner) {
		super(ModEntities.SNOW_BOMB, owner, level, new ItemStack(Items.SNOWBALL));
	}

	@Override
	protected Item getDefaultItem() {
		return Items.SNOWBALL;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.05;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide() && this.tickCount % 2 == 0) {
			this.level().addParticle(ParticleTypes.SMALL_FLAME, this.getX(), this.getY() + 0.3, this.getZ(), 0, 0.02, 0);
			this.level().addParticle(ParticleTypes.SNOWFLAKE, this.getX(), this.getY(), this.getZ(), 0, 0, 0);
		}
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (!(this.level() instanceof ServerLevel level)) return;
		Vec3 at = this.position();
		level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y + 0.5, at.z, 70, 1.2, 0.8, 1.2, 0.15);
		level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.5, at.z, 20, 0.8, 0.5, 0.8, 0.05);
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 1, 0, 0, 0, 0);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.8F, 1.5F);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.SNOW_BREAK, SoundSource.HOSTILE, 1.5F, 0.8F);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(3.0))) {
			if (e instanceof FrostGoblinEntity || e instanceof GoblinChiefEntity) continue;
			if (e instanceof Player p && (p.isCreative() || p.isSpectator())) continue;
			double d = e.position().distanceTo(at);
			if (d > 3.2) continue;
			e.hurtServer(level, this.damageSources().thrown(this, this.getOwner()), (float) (7 - d * 1.5));
			e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1));
			e.setTicksFrozen(Math.min(e.getTicksRequiredToFreeze() + 40, e.getTicksFrozen() + 120));
			Vec3 push = e.position().subtract(at).normalize().scale(0.6);
			e.push(push.x, 0.3, push.z);
			e.needsSync = true;
		}
		this.discard();
	}
}
