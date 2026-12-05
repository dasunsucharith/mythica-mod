package com.mythica.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mythica.entity.PugEntity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;

/** Minecarts normally take one rider; this lets a player's own pug squeeze in with them. */
@Mixin(Entity.class)
public abstract class EntityPassengerMixin {
	@Inject(method = "canAddPassenger", at = @At("HEAD"), cancellable = true)
	private void mythica$roomForPug(Entity passenger, CallbackInfoReturnable<Boolean> cir) {
		Entity self = (Entity) (Object) this;
		if (self instanceof AbstractMinecart && passenger instanceof PugEntity pug) {
			cir.setReturnValue(self.getPassengers().size() == 1
					&& self.getFirstPassenger() instanceof Player player && pug.isOwnedBy(player));
		}
	}
}
