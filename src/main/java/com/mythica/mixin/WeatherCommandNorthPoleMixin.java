package com.mythica.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mythica.northpole.NorthPole;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.commands.WeatherCommand;

/** /weather run from inside the North Pole changes the North Pole's weather (thunder becomes snow). */
@Mixin(WeatherCommand.class)
public abstract class WeatherCommandNorthPoleMixin {
	@WrapOperation(method = {"setClear", "setRain", "setThunder"}, require = 3,
			at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;setWeatherParameters(IIZZ)V"))
	private static void mythica$northPole(MinecraftServer server, int clear, int rain, boolean raining, boolean thundering,
			Operation<Void> original, @Local(argsOnly = true) CommandSourceStack source) {
		if (NorthPole.is(source.getLevel())) {
			NorthPole.setWeather(server, clear, rain, raining);
			return;
		}
		original.call(server, clear, rain, raining, thundering);
	}
}
