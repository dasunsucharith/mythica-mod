package com.mythica.northpole;

import com.mojang.serialization.Codec;
import com.mythica.Mythica;
import com.mythica.block.ModBlocks;
import com.mythica.network.MythicaPayloads;

import java.util.HashMap;
import java.util.Map;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.BlockUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.PortalShape;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

/**
 * Where each North Pole portal leads. The first trip through a portal builds a matching
 * snow-block portal on the other side, at the same x and z, and the two are linked from then
 * on (saved as data/mythica/north_pole_portals.dat). If the other end is broken, the next trip
 * finds another North Pole portal close by or builds a fresh one.
 */
public final class NorthPolePortals extends SavedData {
	private static final Codec<NorthPolePortals> CODEC = Codec.unboundedMap(Codec.STRING, GlobalPos.CODEC)
			.xmap(NorthPolePortals::new, d -> d.links);
	private static final SavedDataType<NorthPolePortals> TYPE =
			new SavedDataType<>(Mythica.id("north_pole_portals"), NorthPolePortals::new, CODEC, null);
	/** Put on players once they've been to the North Pole (for the first-arrival title). */
	public static final String VISITED_TAG = "mythica_visited_north_pole";

	private final Map<String, GlobalPos> links;

	public NorthPolePortals() {
		this(Map.of());
	}

	private NorthPolePortals(Map<String, GlobalPos> links) {
		this.links = new HashMap<>(links);
	}

	private static NorthPolePortals get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	/** Every linked portal on this side (bottom-left corners), for Pip's Map. */
	public static java.util.List<BlockPos> portals(MinecraftServer server, ResourceKey<Level> dim) {
		java.util.List<BlockPos> list = new java.util.ArrayList<>();
		String prefix = dim.identifier() + " ";
		for (String k : get(server).links.keySet()) {
			if (!k.startsWith(prefix)) continue;
			String[] p = k.substring(prefix.length()).split(" ");
			list.add(new BlockPos(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2])));
		}
		return list;
	}

	private static String key(ResourceKey<Level> dim, BlockPos pos) {
		return dim.identifier() + " " + pos.getX() + " " + pos.getY() + " " + pos.getZ();
	}

	/** Bosses stay where they are. */
	static boolean mayTravel(Entity entity) {
		return !(entity instanceof EnderDragon) && !(entity instanceof WitherBoss) && !(entity instanceof com.mythica.entity.KrampusEntity);
	}

	static @Nullable TeleportTransition destination(ServerLevel from, Entity entity, BlockPos entry) {
		ResourceKey<Level> toKey = NorthPole.is(from) ? Level.OVERWORLD : NorthPole.LEVEL;
		ServerLevel to = from.getServer().getLevel(toKey);
		if (to == null) return null;
		BlockState entryState = from.getBlockState(entry);
		if (!entryState.is(ModBlocks.NORTH_POLE_PORTAL)) return null;
		Direction.Axis axis = entryState.getValue(NorthPolePortalBlock.AXIS);
		BlockUtil.FoundRectangle here = BlockUtil.getLargestRectangleAround(entry, axis, 21, Direction.Axis.Y, 21,
				p -> from.getBlockState(p) == entryState);

		NorthPolePortals data = get(from.getServer());
		String hereKey = key(from.dimension(), here.minCorner);
		BlockUtil.FoundRectangle exit = null;
		GlobalPos linked = data.links.get(hereKey);
		if (linked != null && linked.dimension() == toKey) exit = portalAt(to, linked.pos());
		if (exit == null) {
			if (entity.isSpectator()) return null;
			BlockPos approx = to.getWorldBorder().clampToBounds(entity.getX(), entity.getY(), entity.getZ());
			exit = findNear(to, approx);
			if (exit == null) exit = build(to, approx, axis);
			data.links.put(hereKey, GlobalPos.of(toKey, exit.minCorner));
			data.links.put(key(toKey, exit.minCorner), GlobalPos.of(from.dimension(), here.minCorner));
			data.setDirty();
		}

		// Come out at the same spot across the portal as you went in (like a Nether portal).
		Vec3 offset = entity.getRelativePortalPosition(axis, here);
		BlockPos bottomLeft = exit.minCorner;
		Direction.Axis exitAxis = to.getBlockState(bottomLeft).getOptionalValue(NorthPolePortalBlock.AXIS).orElse(Direction.Axis.X);
		EntityDimensions size = entity.getDimensions(entity.getPose());
		double right = size.width() / 2.0 + (exit.axis1Size - size.width()) * offset.x();
		double up = (exit.axis2Size - size.height()) * offset.y();
		double forward = 0.5 + offset.z();
		boolean alongX = exitAxis == Direction.Axis.X;
		Vec3 target = new Vec3(bottomLeft.getX() + (alongX ? right : forward), bottomLeft.getY() + up, bottomLeft.getZ() + (alongX ? forward : right));
		Vec3 safe = PortalShape.findCollisionFreePosition(target, to, entity, size);
		boolean toNorthPole = toKey == NorthPole.LEVEL;
		return new TeleportTransition(to, safe, Vec3.ZERO, axis == exitAxis ? 0 : 90, 0.0F, Relative.union(Relative.DELTA, Relative.ROTATION),
				TeleportTransition.PLACE_PORTAL_TICKET.then(e -> arrived(e, toNorthPole)));
	}

	/** Admin shortcut (story start/jump): puts the player at the North Pole beside a portal there, built if none is near. */
	public static void sendToNorthPole(ServerPlayer player) {
		ServerLevel to = player.level().getServer().getLevel(NorthPole.LEVEL);
		if (to == null || NorthPole.is(player.level())) return;
		BlockPos approx = to.getWorldBorder().clampToBounds(player.getX(), player.getY(), player.getZ());
		BlockUtil.FoundRectangle portal = findNear(to, approx);
		if (portal == null) portal = build(to, approx, Direction.Axis.X);
		boolean alongX = to.getBlockState(portal.minCorner).getOptionalValue(NorthPolePortalBlock.AXIS).orElse(Direction.Axis.X) == Direction.Axis.X;
		BlockPos front = portal.minCorner.relative(alongX ? Direction.SOUTH : Direction.EAST, 2);
		player.teleport(new TeleportTransition(to, Vec3.atBottomCenterOf(front), Vec3.ZERO, alongX ? 0f : -90f, 0f,
				TeleportTransition.PLACE_PORTAL_TICKET.then(e -> arrived(e, true))));
	}

	private static void arrived(Entity e, boolean inNorthPole) {
		if (!(e.level() instanceof ServerLevel level)) return;
		level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.2F);
		level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.6F, 1.8F);
		level.sendParticles(ParticleTypes.SNOWFLAKE, e.getX(), e.getY() + 1, e.getZ(), 40, 0.6, 0.8, 0.6, 0.05);
		if (inNorthPole && e instanceof ServerPlayer player && !player.entityTags().contains(VISITED_TAG)) {
			player.addTag(VISITED_TAG);
			ServerPlayNetworking.send(player, new MythicaPayloads.TitleCard("The North Pole", "Snow, starlight... and someone in trouble"));
		}
	}

	private static BlockUtil.@Nullable FoundRectangle portalAt(ServerLevel level, BlockPos pos) {
		level.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
		BlockState s = level.getBlockState(pos);
		if (!s.is(ModBlocks.NORTH_POLE_PORTAL)) return null;
		BlockUtil.FoundRectangle r = BlockUtil.getLargestRectangleAround(pos, s.getValue(NorthPolePortalBlock.AXIS), 21, Direction.Axis.Y, 21,
				p -> level.getBlockState(p) == s);
		return new BlockUtil.FoundRectangle(lowest(level, r.minCorner, s), r.axis1Size, r.axis2Size);
	}

	/** The bottom-left (lowest x/z, lowest y) block of the portal containing {@code pos}. */
	private static BlockPos lowest(ServerLevel level, BlockPos pos, BlockState s) {
		BlockPos p = pos;
		Direction.Axis axis = s.getValue(NorthPolePortalBlock.AXIS);
		Direction neg = axis == Direction.Axis.X ? Direction.WEST : Direction.NORTH;
		while (level.getBlockState(p.below()) == s) p = p.below();
		while (level.getBlockState(p.relative(neg)) == s) p = p.relative(neg);
		return p;
	}

	/** Another North Pole portal within 16 blocks (a broken link gets mended to it). */
	private static BlockUtil.@Nullable FoundRectangle findNear(ServerLevel level, BlockPos around) {
		for (int cx = (around.getX() - 16) >> 4; cx <= (around.getX() + 16) >> 4; cx++) {
			for (int cz = (around.getZ() - 16) >> 4; cz <= (around.getZ() + 16) >> 4; cz++) level.getChunk(cx, cz);
		}
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		int top = level.getMaxY(), bottom = level.getMinY();
		for (int dx = -16; dx <= 16; dx++) {
			for (int dz = -16; dz <= 16; dz++) {
				int x = around.getX() + dx, z = around.getZ() + dz;
				int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
				for (int y = Math.min(top, surface + 4); y >= Math.max(bottom, surface - 24); y--) {
					if (level.getBlockState(p.set(x, y, z)).is(ModBlocks.NORTH_POLE_PORTAL)) return portalAt(level, p.immutable());
				}
			}
		}
		return null;
	}

	/** Builds a 4x5 snow-block portal on the surface at x/z (with a little platform if it's over water or air). */
	private static BlockUtil.FoundRectangle build(ServerLevel level, BlockPos around, Direction.Axis axis) {
		level.getChunk(around.getX() >> 4, around.getZ() >> 4);
		int x = around.getX(), z = around.getZ();
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		if (y <= level.getMinY() + 4) y = Math.max(around.getY(), level.getSeaLevel() + 1);
		y = Math.min(y, level.getMaxY() - 8);
		Direction right = axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
		Direction forward = axis == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
		BlockPos bottomLeft = new BlockPos(x, y, z);
		BlockState frame = Blocks.SNOW_BLOCK.defaultBlockState();
		BlockState corner = Blocks.PACKED_ICE.defaultBlockState();
		BlockState portal = ModBlocks.NORTH_POLE_PORTAL.defaultBlockState().setValue(NorthPolePortalBlock.AXIS, axis);
		int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
		// Room to step out on both sides, with firm ground underfoot.
		for (int f = -2; f <= 2; f++) {
			for (int i = -1; i <= 2; i++) {
				BlockPos base = bottomLeft.relative(forward, f).relative(right, i);
				BlockState under = level.getBlockState(base.below());
				if (under.canBeReplaced() || !under.getFluidState().isEmpty()) level.setBlock(base.below(), frame, flags);
				if (f == 0) continue;
				for (int j = 0; j <= 3; j++) level.setBlock(base.above(j), Blocks.AIR.defaultBlockState(), flags);
			}
		}
		for (int i = -1; i <= 2; i++) {
			for (int j = -1; j <= 3; j++) {
				BlockPos p = bottomLeft.relative(right, i).above(j);
				boolean edgeI = i == -1 || i == 2, edgeJ = j == -1 || j == 3;
				if (edgeI && edgeJ) level.setBlock(p, corner, flags);
				else if (edgeI || edgeJ) level.setBlock(p, frame, flags);
				else level.setBlock(p, portal, flags);
			}
		}
		return new BlockUtil.FoundRectangle(bottomLeft, 2, 3);
	}
}
