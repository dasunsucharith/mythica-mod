package com.mythica.item;

import com.mythica.ModItems;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Elf-Forged set bonus: wearing all four pieces, you move like one of Santa's elves on snow
 * and ice (Speed I, with a little trail of snowflakes).
 */
public final class ElfGear {
	private ElfGear() {
	}

	public static boolean fullSet(ServerPlayer player) {
		return player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.ELF_HAT)
				&& player.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.ELF_TUNIC)
				&& player.getItemBySlot(EquipmentSlot.LEGS).is(ModItems.ELF_LEGGINGS)
				&& player.getItemBySlot(EquipmentSlot.FEET).is(ModItems.ELF_BOOTS);
	}

	private static boolean wintry(BlockState s) {
		return s.is(BlockTags.ICE) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.SNOW) || s.is(Blocks.POWDER_SNOW);
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 10 != 0) return;
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (!player.onGround() || !fullSet(player)) continue;
				BlockState feet = player.level().getBlockState(player.blockPosition());
				if (!wintry(feet) && !wintry(player.getBlockStateOn())) continue;
				player.addEffect(new MobEffectInstance(MobEffects.SPEED, 30, 0, true, false, true));
				if (player.isSprinting() && player.level() instanceof ServerLevel level) {
					level.sendParticles(ParticleTypes.SNOWFLAKE, player.getX(), player.getY() + 0.1, player.getZ(), 3, 0.2, 0.05, 0.2, 0.01);
				}
			}
		});
	}
}
