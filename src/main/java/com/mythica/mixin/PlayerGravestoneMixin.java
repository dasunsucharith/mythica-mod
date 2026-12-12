package com.mythica.mixin;

import com.mythica.block.GravestoneBlock;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gamerules.GameRules;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * When a player dies (and keepInventory is off), their inventory goes into a gravestone
 * instead of spilling on the ground. Vanilla then has nothing left to drop.
 */
@Mixin(Player.class)
public abstract class PlayerGravestoneMixin {
	@Shadow
	protected abstract void destroyVanishingCursedItems();

	@Inject(method = "dropEquipment", at = @At("HEAD"))
	private void mythica$bury(ServerLevel level, CallbackInfo ci) {
		if (!((Object) this instanceof ServerPlayer player) || player.isSpectator()) return;
		if (level.getGameRules().get(GameRules.KEEP_INVENTORY)) return;
		this.destroyVanishingCursedItems();
		com.mythica.northpole.PipsMap.takeOnDeath(player);
		GravestoneBlock.bury(player, level);
	}
}
