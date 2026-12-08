package com.mythica.mixin;

import java.util.ArrayList;
import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mythica.Mythica;
import com.mythica.entity.PugCarrier;
import com.mythica.entity.PugEntity;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Lets Chico log out and back in with the player, and wait at home while the player is in
 * another dimension. See {@link PugCarrier}.
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerCarryPugsMixin implements PugCarrier {
	@Unique
	private static final String MYTHICA_PUGS = "mythica_pugs";
	@Unique
	private static final String MYTHICA_AWAY_PUGS = "mythica_away_pugs";

	/** Pugs being packed into the logout save. */
	@Unique
	private List<PugEntity> mythica$carriedPugs = List.of();

	/** Saved pugs waiting for the player to come back to the Overworld. */
	@Unique
	private final List<CompoundTag> mythica$awayPugs = new ArrayList<>();

	// ------------------------------------------------------------------ logout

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

	// ------------------------------------------------------------------ other dimensions

	@Override
	public void mythica$sendAway(List<PugEntity> pugs) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		MutableComponent names = null;
		for (PugEntity pug : pugs) {
			if (pug.isAlive() && pug.boundToNorthPole() && pug.livesIn(pug.level())) {
				// The story's Chico stays at the North Pole until the Star is mended.
				pug.waitForOwner();
				self.sendOverlayMessage(Component.literal("🐾 ").append(pug.getName())
						.append(" won't leave the North Pole until the Star is whole again.")
						.withStyle(ChatFormatting.GOLD));
				continue;
			}
			if (!pug.isAlive() || !PugEntity.isHome(pug.level())) continue;
			if (pug.isPassenger()) pug.stopRiding();
			TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, pug.registryAccess());
			if (!pug.save(out)) continue;
			this.mythica$awayPugs.add(out.buildResult());
			((ServerLevel) pug.level()).sendParticles(ParticleTypes.POOF, pug.getX(), pug.getY() + 0.4, pug.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
			names = names == null ? pug.getName().copy() : names.append(" & ").append(pug.getName());
			pug.discard();
		}
		if (names != null) {
			self.sendOverlayMessage(Component.literal("🐾 ").append(names)
					.append(" stays home in the Overworld and will run to you when you're back.")
					.withStyle(ChatFormatting.GOLD));
		}
	}

	@Override
	public void mythica$bringBackAway() {
		ServerPlayer self = (ServerPlayer) (Object) this;
		if (this.mythica$awayPugs.isEmpty() || !PugEntity.isHome(self.level()) || self.isRemoved()) return;
		List<CompoundTag> pugs = List.copyOf(this.mythica$awayPugs);
		this.mythica$awayPugs.clear();
		for (CompoundTag tag : pugs) {
			this.mythica$spawnBeside(TagValueInput.create(ProblemReporter.DISCARDING, self.registryAccess(), tag), true);
		}
	}

	/** Respawning makes a new ServerPlayer; carry the waiting pugs over to it. */
	@Inject(method = "restoreFrom", at = @At("TAIL"))
	private void mythica$keepAwayPugs(ServerPlayer oldPlayer, boolean restoreAll, CallbackInfo ci) {
		this.mythica$awayPugs.clear();
		this.mythica$awayPugs.addAll(((ServerPlayerCarryPugsMixin) (Object) oldPlayer).mythica$awayPugs);
	}

	// ------------------------------------------------------------------ saving and loading

	@Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
	private void mythica$savePugs(ValueOutput output, CallbackInfo ci) {
		if (!this.mythica$carriedPugs.isEmpty()) {
			ValueOutput.ValueOutputList list = output.childrenList(MYTHICA_PUGS);
			for (PugEntity pug : this.mythica$carriedPugs) {
				if (!pug.isRemoved()) pug.save(list.addChild());
			}
		}
		if (!this.mythica$awayPugs.isEmpty()) {
			output.store(MYTHICA_AWAY_PUGS, CompoundTag.CODEC.listOf(), List.copyOf(this.mythica$awayPugs));
		}
	}

	/** Runs once on login, right after vanilla puts back the vehicle the player logged out in. */
	@Inject(method = "loadAndSpawnParentVehicle", at = @At("TAIL"))
	private void mythica$spawnPugs(ValueInput input, CallbackInfo ci) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		this.mythica$awayPugs.clear();
		input.read(MYTHICA_AWAY_PUGS, CompoundTag.CODEC.listOf()).ifPresent(this.mythica$awayPugs::addAll);
		// Pugs that logged out with the player were at home where the player stood: back beside them.
		for (CompoundTag tag : input.read(MYTHICA_PUGS, CompoundTag.CODEC.listOf()).orElse(List.of())) {
			if (PugEntity.isHome(self.level())) this.mythica$awayPugs.add(tag);
			else this.mythica$spawnBeside(TagValueInput.create(ProblemReporter.DISCARDING, self.registryAccess(), tag), false);
		}
		// In the Overworld they all pop out now; anywhere else they keep waiting for the player.
		this.mythica$bringBackAway();
		if (!this.mythica$awayPugs.isEmpty() && !PugEntity.isHome(self.level())) {
			Mythica.LOGGER.debug("{} pugs wait in the Overworld for {}", this.mythica$awayPugs.size(), self.getPlainTextName());
		}
	}

	@Unique
	private void mythica$spawnBeside(ValueInput pugInput, boolean celebrate) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		ServerLevel level = self.level();
		Entity loaded = EntityType.loadEntityRecursive(pugInput, level, EntitySpawnReason.LOAD, entity -> {
			entity.snapTo(self.getX(), self.getY(), self.getZ(), self.getYRot(), 0f);
			return level.addWithUUID(entity) ? entity : null;
		});
		if (loaded instanceof PugEntity pug) {
			pug.fallDistance = 0;
			pug.tryToTeleportToOwner();   // step off the owner's toes if there's room
			if (celebrate) pug.greetOwner();
		} else {
			Mythica.LOGGER.warn("Couldn't bring a pug back for {} (it may already be in the world)", self.getPlainTextName());
		}
	}
}
