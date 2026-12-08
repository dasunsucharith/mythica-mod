package com.mythica.story;

import java.util.Comparator;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mythica.entity.PipEntity;
import com.mythica.entity.PugEntity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

/**
 * Keeps the hero down to one Pip and one Chico.
 *
 * Right after a teleport (a checkpoint after dying, say) the area around the hero is still
 * loading, so Pip and Chico may not be in the world yet. Instead of spawning new ones at once,
 * {@link #gather} waits a moment for the real ones to turn up and only then sends stand-ins.
 * If an original still turns up later, it takes over from its stand-in.
 */
final class Companions {
	/** On a Pip or Chico made because the real one wasn't loaded yet. */
	static final String STAND_IN = "mythica_stand_in";
	private static final int WAIT_TICKS = 50;

	private static int waiting;
	private static Vec3 spot = Vec3.ZERO;
	private static float spotYaw;

	private Companions() {}

	/** Brings Pip and Chico to the hero at {@code at} (waiting a moment for them to load). */
	static void gather(ServerPlayer hero, Vec3 at, float yaw) {
		spot = at;
		spotYaw = yaw;
		waiting = tryGather(hero, false) ? 0 : WAIT_TICKS;
	}

	/** Every story tick while the hero is at the North Pole. */
	static void tick(ServerPlayer hero) {
		if (waiting > 0) {
			waiting--;
			if (tryGather(hero, waiting == 0)) waiting = 0;
		}
		if (hero.tickCount % 10 == 0) dedupe(hero);
	}

	/** Puts Pip and Chico at the spot; with {@code summon}, makes stand-ins for any still missing. */
	private static boolean tryGather(ServerPlayer hero, boolean summon) {
		PipEntity pip = first(pips(hero));
		if (pip == null && summon) {
			pip = Prologue.companionPip(hero);
			if (pip != null) pip.addTag(STAND_IN);
		}
		if (pip != null) {
			pip.setDazed(false);
			pip.follow(hero);
			pip.snapTo(spot.x + 1, spot.y, spot.z, spotYaw, 0f);
			pip.getNavigation().stop();
		}
		PugEntity chico = first(chicos(hero));
		if (chico == null && summon) {
			chico = Prologue.chico(hero, true);
			if (chico != null) chico.addTag(STAND_IN);
		}
		if (chico != null) {
			chico.stopLeading();
			chico.setOrderedToSit(false);
			chico.snapTo(spot.x - 1, spot.y, spot.z, spotYaw, 0f);
			chico.getNavigation().stop();
		}
		return pip != null && chico != null;
	}

	/** More than one Pip or Chico about: keep the original (else the nearest) and send the rest off. */
	private static void dedupe(ServerPlayer hero) {
		List<PipEntity> pips = pips(hero);
		if (pips.size() > 1) {
			PipEntity keep = keeper(pips, hero);
			keep.follow(hero);
			removeOthers(pips, keep, hero);
		}
		List<PugEntity> chicos = chicos(hero);
		if (chicos.size() > 1) {
			PugEntity keep = keeper(chicos, hero);
			keep.setOrderedToSit(false);
			removeOthers(chicos, keep, hero);
		}
	}

	private static <T extends Entity> T keeper(List<T> list, ServerPlayer hero) {
		return list.stream().min(Comparator
				.comparing((T e) -> e.entityTags().contains(STAND_IN))
				.thenComparingDouble(e -> e.distanceToSqr(hero))).orElseThrow();
	}

	private static <T extends Entity> void removeOthers(List<T> list, T keep, ServerPlayer hero) {
		ServerLevel level = hero.level();
		T nearest = list.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(hero))).orElseThrow();
		if (nearest != keep) {
			// The original takes the stand-in's place beside the hero.
			keep.snapTo(nearest.getX(), nearest.getY(), nearest.getZ(), nearest.getYRot(), 0f);
		}
		keep.removeTag(STAND_IN);
		for (T other : list) {
			if (other == keep) continue;
			level.sendParticles(ParticleTypes.POOF, other.getX(), other.getY() + 0.4, other.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
			other.discard();
		}
	}

	private static List<PipEntity> pips(ServerPlayer hero) {
		return List.copyOf(hero.level().getEntities(EntityTypeTest.forClass(PipEntity.class),
				p -> p.isAlive() && p.entityTags().contains(Prologue.TAG)));
	}

	private static List<PugEntity> chicos(ServerPlayer hero) {
		return List.copyOf(hero.level().getEntities(EntityTypeTest.forClass(PugEntity.class),
				p -> p.isAlive() && p.entityTags().contains(StoryWorld.CHICO_TAG)
						&& p.getOwnerReference() != null && p.getOwnerReference().getUUID().equals(hero.getUUID())));
	}

	private static <T> @Nullable T first(List<T> list) {
		return list.isEmpty() ? null : list.getFirst();
	}
}
