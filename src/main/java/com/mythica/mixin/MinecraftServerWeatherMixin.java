package com.mythica.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mythica.christmas.ChristmasWeather;

import net.minecraft.server.MinecraftServer;

/** Tells the Christmas weather cycle that weather was set by hand (/weather or the K menu). */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerWeatherMixin {
	@Inject(method = "setWeatherParameters", at = @At("HEAD"))
	private void mythica$weatherSetByHand(int clearTime, int rainTime, boolean raining, boolean thundering, CallbackInfo ci) {
		ChristmasWeather.markManual();
	}
}
