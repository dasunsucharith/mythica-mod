package com.mythica.item;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;

/**
 * A piece of the shattered Christmas Star. It shimmers, and hums softly while you hold it.
 * Right-click the Advent Calendar with it to put it home.
 */
public class StarFragmentItem extends Item {
	public StarFragmentItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return true;
	}

	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
		super.inventoryTick(stack, level, owner, slot);
		boolean held = slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND;
		if (!held || owner.tickCount % 50 != 0) return;
		level.playSound(null, owner.getX(), owner.getY() + 1, owner.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE,
				SoundSource.PLAYERS, 0.35F, 1.4F + level.getRandom().nextFloat() * 0.2F);
		level.sendParticles(ParticleTypes.END_ROD, owner.getX(), owner.getY() + 1.1, owner.getZ(), 2, 0.3, 0.3, 0.3, 0.01);
	}
}
