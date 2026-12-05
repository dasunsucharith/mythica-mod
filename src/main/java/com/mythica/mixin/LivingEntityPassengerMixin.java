package com.mythica.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mythica.entity.PugEntity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Sits a player's pug just in front of them on a horse, donkey, mule, llama or pig. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityPassengerMixin {
	@Inject(method = "getPassengerRidingPosition", at = @At("RETURN"), cancellable = true)
	private void mythica$pugInFront(Entity passenger, CallbackInfoReturnable<Vec3> cir) {
		Vec3 offset = PugEntity.extraSeatOffset((Entity) (Object) this, passenger);
		if (offset != null) cir.setReturnValue(cir.getReturnValue().add(offset));
	}
}
