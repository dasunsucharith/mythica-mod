package com.mythica.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mythica.client.music.MythicaMusic;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.Music;

/** Mythica's own music in the North Pole and during the story's big moments. */
@Mixin(Minecraft.class)
public class MinecraftMusicMixin {
	@Inject(method = "getSituationalMusic", at = @At("RETURN"), cancellable = true)
	private void mythica$music(CallbackInfoReturnable<Music> cir) {
		Minecraft mc = (Minecraft) (Object) this;
		if (mc.gui.screen() != null && mc.gui.screen().getBackgroundMusic() != null) return;
		Music music = MythicaMusic.pick(mc);
		if (music != null) cir.setReturnValue(music);
	}
}
