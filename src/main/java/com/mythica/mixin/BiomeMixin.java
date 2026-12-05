package com.mythica.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mythica.christmas.Christmas;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;

/**
 * In Christmas Mode, any biome that normally gets rain gets snow instead.
 *
 * This one method drives the falling particles and sounds on the client, and snow
 * layers piling up on the server. Dry biomes (desert, savanna, badlands, the Nether,
 * the End) still get nothing. Water freezing is left alone on purpose so farms and
 * water elevators keep working.
 */
@Mixin(Biome.class)
public abstract class BiomeMixin {
	@Inject(method = "getPrecipitationAt", at = @At("HEAD"), cancellable = true)
	private void mythica$snowInChristmasMode(BlockPos pos, int seaLevel, CallbackInfoReturnable<Biome.Precipitation> cir) {
		if (Christmas.isActive() && ((Biome) (Object) this).hasPrecipitation()) {
			cir.setReturnValue(Biome.Precipitation.SNOW);
		}
	}
}
