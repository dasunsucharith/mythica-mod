package com.mythica.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mythica.christmas.ChristmasMelt;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Once Christmas Mode is off, the snow it left in biomes that don't normally get snow
 * slowly melts away. Hooks the same random per-chunk tick vanilla uses to lay snow down.
 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMeltMixin {
	@Inject(method = "tickPrecipitation", at = @At("HEAD"))
	private void mythica$meltChristmasSnow(BlockPos pos, CallbackInfo ci) {
		ChristmasMelt.meltAround((ServerLevel) (Object) this, pos);
	}
}
