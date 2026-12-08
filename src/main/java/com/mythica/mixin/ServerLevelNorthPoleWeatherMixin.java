package com.mythica.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mythica.northpole.NorthPole;

import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.saveddata.WeatherData;

/**
 * Gives the North Pole its own weather. Vanilla shares one weather between every dimension
 * with a sky, and tells every player on the server when it changes; here each dimension's
 * weather news goes only to the players in it.
 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelNorthPoleWeatherMixin {
	@Inject(method = "getWeatherData", at = @At("HEAD"), cancellable = true)
	private void mythica$northPoleWeather(CallbackInfoReturnable<WeatherData> cir) {
		ServerLevel self = (ServerLevel) (Object) this;
		if (NorthPole.is(self)) cir.setReturnValue(NorthPole.weather(self.getServer()));
	}

	@Redirect(method = "advanceWeatherCycle", require = 0,
			at = @At(value = "INVOKE", target = "Lnet/minecraft/server/players/PlayerList;broadcastAll(Lnet/minecraft/network/protocol/Packet;)V"))
	private void mythica$weatherNewsToThisDimension(PlayerList players, Packet<?> packet) {
		ServerLevel self = (ServerLevel) (Object) this;
		players.broadcastAll(packet, self.dimension());
	}
}
