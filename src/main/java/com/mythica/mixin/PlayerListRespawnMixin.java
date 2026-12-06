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
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;

/**
 * Brings the player's pugs along when they respawn (after dying, or leaving the End).
 * Until the respawn button is pressed the dead player is still in the world, so the pugs
 * waiting by the body are still loaded; they're gathered then and moved to the new player.
 */
@Mixin(PlayerList.class)
public abstract class PlayerListRespawnMixin {
	@Unique
	private List<PugEntity> mythica$waitingPugs = List.of();

	@Inject(method = "respawn", at = @At("HEAD"))
	private void mythica$gatherPugs(ServerPlayer oldPlayer, boolean keepAllPlayerData, Entity.RemovalReason reason,
			CallbackInfoReturnable<ServerPlayer> cir) {
		this.mythica$waitingPugs = PugEntity.followersOf(oldPlayer);
	}

	@Inject(method = "respawn", at = @At("RETURN"))
	private void mythica$bringPugs(ServerPlayer oldPlayer, boolean keepAllPlayerData, Entity.RemovalReason reason,
			CallbackInfoReturnable<ServerPlayer> cir) {
		List<PugEntity> pugs = this.mythica$waitingPugs;
		this.mythica$waitingPugs = List.of();
		ServerPlayer player = cir.getReturnValue();
		if (player == null) return;
		if (PugEntity.isHome(player.level())) {
			for (PugEntity pug : pugs) pug.followOwnerThroughTeleport(player);
			((PugCarrier) player).mythica$bringBackAway();   // back from another dimension
		} else {
			((PugCarrier) player).mythica$sendAway(pugs);   // pugs stay home in the Overworld
		}
	}
}
