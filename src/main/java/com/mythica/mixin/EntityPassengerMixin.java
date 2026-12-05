package com.mythica.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mythica.entity.PugEntity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Minecarts, horses, donkeys, mules, llamas and pigs normally take one rider. This lets a
 * player's own pug squeeze in with them, sitting just in front.
 */
@Mixin(Entity.class)
public abstract class EntityPassengerMixin {
	@Inject(method = "canAddPassenger", at = @At("HEAD"), cancellable = true)
	private void mythica$roomForPug(Entity passenger, CallbackInfoReturnable<Boolean> cir) {
		Entity self = (Entity) (Object) this;
		if (passenger instanceof PugEntity pug && PugEntity.isExtraSeatRide(self)) {
			cir.setReturnValue(self.getPassengers().size() == 1
					&& self.getFirstPassenger() instanceof Player player && pug.isOwnedBy(player));
		}
	}

	/** Seat position for non-living rides (minecarts); LivingEntityPassengerMixin covers mounts. */
	@Inject(method = "getPassengerRidingPosition", at = @At("RETURN"), cancellable = true)
	private void mythica$pugInFront(Entity passenger, CallbackInfoReturnable<Vec3> cir) {
		Vec3 offset = PugEntity.extraSeatOffset((Entity) (Object) this, passenger);
		if (offset != null) cir.setReturnValue(cir.getReturnValue().add(offset));
	}
}
