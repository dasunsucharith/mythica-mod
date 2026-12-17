package com.mythica.client.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mythica.network.MythicaPayloads.MapZoom;
import com.mythica.northpole.PipsMap;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;

/** Holding right-click with Pip's Map, the mouse wheel zooms the map instead of changing hotbar slot. */
@Mixin(MouseHandler.class)
public class MouseScrollMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void mythica$zoomMap(long handle, double xoffset, double yoffset, CallbackInfo ci) {
		Minecraft mc = this.minecraft;
		if (handle != mc.getWindow().handle() || mc.gui.screen() != null || mc.player == null || yoffset == 0) return;
		if (!mc.options.keyUse.isDown()) return;
		if (!PipsMap.is(mc.player.getMainHandItem()) && !PipsMap.is(mc.player.getOffhandItem())) return;
		ClientPlayNetworking.send(new MapZoom(yoffset > 0));
		ci.cancel();
	}
}
