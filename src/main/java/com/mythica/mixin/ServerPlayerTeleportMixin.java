package com.mythica.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mythica.entity.PugCarrier;
import com.mythica.entity.PugEntity;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.portal.TeleportTransition;

/**
 * Brings the player's following pugs along whenever the player teleports: /tp, ender pearls,
 * Nether and End portals. The pugs are picked up before the jump (while their chunks are
 * still loaded) and dropped next to the player after it.
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerTeleportMixin {
	@Unique
	private List<PugEntity> mythica$travellingPugs = List.of();

	@Inject(method = "teleport", at = @At("HEAD"))
	private void mythica$gatherPugs(TeleportTransition transition, CallbackInfoReturnable<ServerPlayer> cir) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		this.mythica$travellingPugs = self.isRemoved() ? List.of() : PugEntity.followersOf(self);
	}

	@Inject(method = "teleport", at = @At("RETURN"))
	private void mythica$bringPugs(TeleportTransition transition, CallbackInfoReturnable<ServerPlayer> cir) {
		List<PugEntity> pugs = this.mythica$travellingPugs;
		this.mythica$travellingPugs = List.of();
		ServerPlayer player = cir.getReturnValue();
		if (player == null) return;
		// Each pug follows if the destination is its home; otherwise it waits at home
		// (the Overworld, or the North Pole for the story's Chico).
		for (PugEntity pug : pugs) pug.followOwnerThroughTeleport(player);
		if (PugEntity.isHome(player.level())) ((PugCarrier) player).mythica$bringBackAway();   // back from another dimension
	}
}
