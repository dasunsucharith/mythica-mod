package com.mythica.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mythica.entity.PugCarrier;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;

/** Packs the player's following pugs into the logout save, then takes them out of the world. */
@Mixin(PlayerList.class)
public abstract class PlayerListLogoutMixin {
	@Inject(method = "remove", at = @At("HEAD"))
	private void mythica$pickUpPugs(ServerPlayer player, CallbackInfo ci) {
		((PugCarrier) player).mythica$pickUpPugs();
	}

	@Inject(method = "remove", at = @At("RETURN"))
	private void mythica$stowPugs(ServerPlayer player, CallbackInfo ci) {
		((PugCarrier) player).mythica$stowPugs();
	}
}
