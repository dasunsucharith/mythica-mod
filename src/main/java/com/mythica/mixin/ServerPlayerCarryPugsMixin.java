package com.mythica.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mythica.Mythica;
import com.mythica.entity.PugCarrier;
import com.mythica.entity.PugEntity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Lets Chico log out and back in with the player. See {@link PugCarrier}.
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerCarryPugsMixin implements PugCarrier {
	@Unique
	private static final String MYTHICA_PUGS = "mythica_pugs";

	@Unique
	private List<PugEntity> mythica$carriedPugs = List.of();

	@Override
	public void mythica$pickUpPugs() {
		ServerPlayer self = (ServerPlayer) (Object) this;
		// A dead player's pugs wait by the body; the respawn hook brings them along.
		this.mythica$carriedPugs = self.isDeadOrDying() || self.isSpectator() ? List.of() : PugEntity.followersOf(self, false);
	}

	@Override
	public void mythica$stowPugs() {
		for (PugEntity pug : this.mythica$carriedPugs) {
			if (!pug.isRemoved()) pug.setRemoved(Entity.RemovalReason.UNLOADED_WITH_PLAYER);
		}
		this.mythica$carriedPugs = List.of();
	}

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mythica$savePugs(ValueOutput output, CallbackInfo ci) {
		if (this.mythica$carriedPugs.isEmpty()) return;
		ValueOutput.ValueOutputList list = output.childrenList(MYTHICA_PUGS);
		for (PugEntity pug : this.mythica$carriedPugs) {
			if (!pug.isRemoved()) pug.save(list.addChild());
		}
	}

	/** Runs once on login, right after vanilla puts back the vehicle the player logged out in. */
	@Inject(method = "loadAndSpawnParentVehicle", at = @At("TAIL"))
	private void mythica$spawnPugs(ValueInput input, CallbackInfo ci) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		ServerLevel level = self.level();
		for (ValueInput pugInput : input.childrenListOrEmpty(MYTHICA_PUGS)) {
			Entity loaded = EntityType.loadEntityRecursive(pugInput, level, EntitySpawnReason.LOAD, entity -> {
				entity.snapTo(self.getX(), self.getY(), self.getZ(), self.getYRot(), 0f);
				return level.addWithUUID(entity) ? entity : null;
			});
			if (loaded instanceof PugEntity pug) {
				pug.tryToTeleportToOwner();   // step off the owner's toes if there's room
				pug.fallDistance = 0;
			} else {
				Mythica.LOGGER.warn("Couldn't bring a pug back for {} (it may already be in the world)", self.getPlainTextName());
			}
		}
	}
}
