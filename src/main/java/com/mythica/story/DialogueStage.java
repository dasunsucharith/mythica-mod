package com.mythica.story;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.mythica.entity.ElfEntity;
import com.mythica.entity.PipEntity;
import com.mythica.entity.PugEntity;
import com.mythica.entity.SantaEntity;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;

/**
 * While a click-through conversation plays, the friendly characters in it walk up, stand in front
 * of the player (side by side when there are several) and face them, instead of wandering about.
 */
public final class DialogueStage {
	private static final double REACH = 24, AHEAD = 3.2, SPACING = 1.6;
	private static final int TIMEOUT = 20 * 180;

	private static final class Scene {
		final String id;
		final List<String> speakers;
		final int startedAt;
		Vec3 spot, facing;

		Scene(String id, List<String> speakers, Vec3 spot, Vec3 facing, int startedAt) {
			this.id = id;
			this.speakers = speakers;
			this.spot = spot;
			this.facing = facing;
			this.startedAt = startedAt;
		}
	}

	private static final Map<UUID, Scene> scenes = new HashMap<>();
	/** Characters in a conversation right now, and the tick it lasts until. */
	private static final Map<PathfinderMob, Integer> held = new java.util.WeakHashMap<>();

	/**
	 * While a character is in a conversation, this keeps their usual routine (wandering, greeting,
	 * tinkering, following) from pulling them away. Added at top priority to each speaker's goals.
	 */
	public static final class HoldGoal extends net.minecraft.world.entity.ai.goal.Goal {
		private final PathfinderMob mob;

		public HoldGoal(PathfinderMob mob) {
			this.mob = mob;
			this.setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			Integer until = held.get(this.mob);
			return until != null && this.mob.tickCount <= until;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}
	}

	private DialogueStage() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (scenes.isEmpty()) return;
			scenes.entrySet().removeIf(e -> {
				ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
				Scene scene = e.getValue();
				if (player == null || !player.isAlive() || server.getTickCount() - scene.startedAt > TIMEOUT) return true;
				stage(player, scene);
				return false;
			});
		});
	}

	/**
	 * A conversation starts. Click-through scenes always gather the cast; ones that play by themselves
	 * do too, except in the middle of a fight or a journey (where everyone has a job to do).
	 */
	static void start(ServerPlayer player, String id, boolean blocking, List<String> speakers) {
		if (!blocking && busy(StoryDirector.beat(player.level().getServer()))) {
			scenes.remove(player.getUUID());
			return;
		}
		Set<String> cast = new LinkedHashSet<>();
		for (String s : speakers) if (stageable(s) && (blocking || !s.equals("chico"))) cast.add(s);
		if (cast.isEmpty()) {
			scenes.remove(player.getUUID());
			return;
		}
		Vec3 look = player.getLookAngle();
		Vec3 facing = new Vec3(look.x, 0, look.z);
		facing = facing.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : facing.normalize();
		MinecraftServer server = player.level().getServer();
		scenes.put(player.getUUID(), new Scene(id, new ArrayList<>(cast), player.position(), facing, server.getTickCount()));
	}

	/** The player clicked through to the end. */
	static void done(ServerPlayer player, String id) {
		Scene scene = scenes.get(player.getUUID());
		if (scene != null && scene.id.equals(id)) scenes.remove(player.getUUID());
	}

	private static boolean busy(StoryBeat beat) {
		return switch (beat) {
			case FOLLOW_CHICO, CAVE_SCENT, CAVE_THIEF, CAVE_ESCAPE, PEAK_SCENT, PEAK_CLIMB, PEAK_YETI, PEAK_CUB,
					HOLLOW_JOURNEY, HOLLOW_SIEGE, HOLLOW_CHIEF, SLEIGH_HERD, SLEIGH_BOARD, SLEIGH_FLIGHT, SLEIGH_AURORA,
					SLEIGH_CRASH, FORTRESS_ENTER, FORTRESS_BARRACKS, FORTRESS_CLIMB, KRAMPUS_BELL, KRAMPUS_SACK,
					KRAMPUS_CROWN, SANTA_ESCAPE, STAR_FLIGHT -> true;
			default -> false;
		};
	}

	private static boolean stageable(String speaker) {
		return switch (speaker) {
			case "pip", "santa", "chico", "mayor", "holly", "tinker", "wick", "bolt", "sprig", "nutmeg", "button" -> true;
			default -> false;
		};
	}

	private static void stage(ServerPlayer player, Scene scene) {
		if (player.isPassenger()) return;
		// the player walked off (or was moved): gather in front of where they are now
		if (player.position().distanceToSqr(scene.spot) > 9) {
			Vec3 look = player.getLookAngle();
			Vec3 f = new Vec3(look.x, 0, look.z);
			if (f.lengthSqr() > 1.0E-4) scene.facing = f.normalize();
			scene.spot = player.position();
		}
		Vec3 facing = scene.facing, base = scene.spot;
		Vec3 side = new Vec3(-facing.z, 0, facing.x);
		List<PathfinderMob> cast = new ArrayList<>();
		for (String s : scene.speakers) {
			PathfinderMob mob = find(player, s);
			if (mob != null && !cast.contains(mob)) cast.add(mob);
		}
		for (int i = 0; i < cast.size(); i++) {
			PathfinderMob mob = cast.get(i);
			double offset = (i - (cast.size() - 1) / 2.0) * SPACING;
			Vec3 target = base.add(facing.scale(mob instanceof PugEntity ? AHEAD - 1.0 : AHEAD)).add(side.scale(offset));
			double dist = mob.position().distanceTo(new Vec3(target.x, mob.getY(), target.z));
			if (dist > 0.7) {
				if (mob.getNavigation().isDone() || mob.tickCount % 10 == 0) mob.getNavigation().moveTo(target.x, target.y, target.z, dist > 6 ? 1.15 : 0.9);
			} else {
				mob.getNavigation().stop();
				// turn to face the player
				double dx = player.getX() - mob.getX(), dz = player.getZ() - mob.getZ();
				float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
				mob.setYRot(yaw);
				mob.yBodyRot = yaw;
				mob.yHeadRot = yaw;
			}
			mob.getLookControl().setLookAt(player.getX(), player.getEyeY(), player.getZ());
			held.put(mob, mob.tickCount + 5);
			if (mob instanceof PipEntity pip && pip.getActivity() == PipEntity.ACT_TINKER) pip.setActivity(PipEntity.ACT_NONE);
		}
	}

	private static @Nullable PathfinderMob find(ServerPlayer player, String speaker) {
		var box = player.getBoundingBox().inflate(REACH);
		List<? extends PathfinderMob> found = switch (speaker) {
			case "pip" -> player.level().getEntitiesOfClass(PipEntity.class, box, p -> !p.isDazed());
			case "santa" -> player.level().getEntitiesOfClass(SantaEntity.class, box, s -> s.getState() == SantaEntity.FREE);
			case "chico" -> player.level().getEntitiesOfClass(PugEntity.class, box,
					p -> p.entityTags().contains(StoryWorld.CHICO_TAG) && !p.isOrderedToSit());
			default -> player.level().getEntitiesOfClass(ElfEntity.class, box, e -> e.entityTags().contains("mythica_hollow_elf_" + speaker));
		};
		PathfinderMob best = null;
		for (PathfinderMob m : found) {
			if (m.isNoAi() || m.isPassenger() || m.isVehicle() || m.isLeashed()) continue;
			if (best == null || m.distanceToSqr(player) < best.distanceToSqr(player)) best = m;
		}
		return best;
	}
}
