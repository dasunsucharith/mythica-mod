package com.mythica.entity;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** A chunk of packed ice hurled by a Yeti. Shatters on impact, hurting anything it hits. */
public class YetiBoulderEntity extends ThrowableItemProjectile {
	public YetiBoulderEntity(EntityType<? extends YetiBoulderEntity> type, Level level) {
		super(type, level);
	}

	public YetiBoulderEntity(Level level, LivingEntity owner) {
		super(ModEntities.YETI_BOULDER, owner, level, new ItemStack(Items.PACKED_ICE));
	}

	@Override
	protected Item getDefaultItem() {
		return Items.PACKED_ICE;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.04;
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		Entity target = hit.getEntity();
		if (target instanceof YetiEntity) return;
		if (this.level() instanceof ServerLevel level) {
			target.hurtServer(level, this.damageSources().thrown(this, this.getOwner()), 8.0F);
			target.push(this.getDeltaMovement().x * 0.6, 0.35, this.getDeltaMovement().z * 0.6);
		}
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()),
					this.getX(), this.getY(), this.getZ(), 40, 0.5, 0.5, 0.5, 0.2);
			this.playSound(SoundEvents.GLASS_BREAK, 1.6F, 0.6F);
			this.discard();
		}
	}
}
