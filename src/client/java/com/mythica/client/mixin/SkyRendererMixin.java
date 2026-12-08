package com.mythica.client.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mythica.client.sky.AuroraRenderer;

import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;

/** Draws the North Pole aurora once the vanilla sky (sky colour, sun, moon, stars) is done. */
@Mixin(SkyRenderer.class)
public abstract class SkyRendererMixin {
	@Shadow @Final private RenderTarget renderTarget;

	@Inject(method = "render", at = @At("RETURN"))
	private void mythica$aurora(GpuBufferSlice skyFog, SkyRenderState state, CallbackInfo ci) {
		AuroraRenderer.render(this.renderTarget, state);
	}
}
