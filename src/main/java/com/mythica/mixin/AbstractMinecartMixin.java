package com.mythica.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mythica.entity.PugEntity;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.phys.Vec3;

/**
 * Sits a player's pug just in front of them when it shares their minecart (the extra seat
 * itself comes from EntityPassengerMixin).
 */
@Mixin(AbstractMinecart.class)
public abstract class AbstractMinecartMixin {
	private AbstractMinecartMixin() {
	}

	@Inject(method = "getPassengerAttachmentPoint", at = @At("RETURN"), cancellable = true)
	private void mythica$pugInFront(Entity passenger, EntityDimensions dimensions, float scale, CallbackInfoReturnable<Vec3> cir) {
		Entity self = (Entity) (Object) this;
		if (passenger instanceof PugEntity && self.getFirstPassenger() instanceof Player player) {
			float yaw = player.getYRot() * Mth.DEG_TO_RAD;
			cir.setReturnValue(cir.getReturnValue().add(-Mth.sin(yaw) * 0.45, 0.05, Mth.cos(yaw) * 0.45));
		}
	}
}
