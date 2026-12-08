package com.mythica.northpole.worldgen;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Collects a tree's blocks, then places them in one go. Leaves get their real distance to the
 * nearest log (like vanilla trees), so they stay while the tree stands and fall when it's
 * chopped; leaves too far from any log (or on a trunk that isn't a log) are made persistent.
 */
final class TreeBuilder {
	private final Map<BlockPos, BlockState> logs = new HashMap<>();
	private final Map<BlockPos, BlockState> leaves = new HashMap<>();
	private final Map<BlockPos, BlockState> extras = new HashMap<>();

	void log(BlockPos pos, BlockState state) {
		this.leaves.remove(pos);
		this.logs.put(pos.immutable(), state);
	}

	void log(BlockPos pos, BlockState state, Direction.Axis axis) {
		this.log(pos, state.hasProperty(RotatedPillarBlock.AXIS) ? state.setValue(RotatedPillarBlock.AXIS, axis) : state);
	}

	void leaf(BlockPos pos, BlockState state) {
		if (!this.logs.containsKey(pos)) this.leaves.putIfAbsent(pos.immutable(), state);
	}

	void replaceLeaf(BlockPos pos, BlockState state) {
		if (this.leaves.containsKey(pos)) this.leaves.put(pos.immutable(), state);
	}

	boolean isLeaf(BlockPos pos) {
		return this.leaves.containsKey(pos);
	}

	boolean isTaken(BlockPos pos) {
		return this.leaves.containsKey(pos) || this.logs.containsKey(pos) || this.extras.containsKey(pos);
	}

	Set<BlockPos> leafPositions() {
		return this.leaves.keySet();
	}

	/** Something hung on or set beside the tree (ornaments). Placed after everything else. */
	void extra(BlockPos pos, BlockState state) {
		if (!this.isTaken(pos)) this.extras.put(pos.immutable(), state);
	}

	static boolean replaceable(BlockState state) {
		return state.isAir() || state.canBeReplaced() || state.is(BlockTags.LEAVES) || state.is(Blocks.SNOW);
	}

	/** Whether the trunk fits (nothing solid in the way). */
	boolean trunkFits(WorldGenLevel level) {
		for (BlockPos pos : this.logs.keySet()) {
			if (!replaceable(level.getBlockState(pos))) return false;
		}
		return true;
	}

	void place(WorldGenLevel level) {
		for (Map.Entry<BlockPos, BlockState> e : this.logs.entrySet()) level.setBlock(e.getKey(), e.getValue(), 2);
		Map<BlockPos, Integer> distance = this.distances();
		for (Map.Entry<BlockPos, BlockState> e : this.leaves.entrySet()) {
			if (!replaceable(level.getBlockState(e.getKey()))) continue;
			BlockState state = e.getValue();
			if (state.hasProperty(LeavesBlock.DISTANCE)) {
				int d = distance.getOrDefault(e.getKey(), LeavesBlock.DECAY_DISTANCE);
				state = state.setValue(LeavesBlock.DISTANCE, Math.min(d, LeavesBlock.DECAY_DISTANCE))
						.setValue(LeavesBlock.PERSISTENT, d >= LeavesBlock.DECAY_DISTANCE);
			}
			level.setBlock(e.getKey(), state, 2);
		}
		for (Map.Entry<BlockPos, BlockState> e : this.extras.entrySet()) {
			if (level.getBlockState(e.getKey()).isAir() && e.getValue().canSurvive(level, e.getKey())) {
				level.setBlock(e.getKey(), e.getValue(), 2);
			}
		}
	}

	/** Steps from each leaf to the nearest log through other leaves (only logs in the logs tag count). */
	private Map<BlockPos, Integer> distances() {
		Map<BlockPos, Integer> out = new HashMap<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		Set<BlockPos> seen = new HashSet<>();
		for (Map.Entry<BlockPos, BlockState> e : this.logs.entrySet()) {
			if (!e.getValue().is(BlockTags.LOGS)) continue;
			seen.add(e.getKey());
			queue.add(e.getKey());
			out.put(e.getKey(), 0);
		}
		while (!queue.isEmpty()) {
			BlockPos pos = queue.poll();
			int d = out.get(pos);
			if (d >= LeavesBlock.DECAY_DISTANCE - 1) continue;
			for (Direction dir : Direction.values()) {
				BlockPos next = pos.relative(dir);
				if (this.leaves.containsKey(next) && seen.add(next)) {
					out.put(next, d + 1);
					queue.add(next);
				}
			}
		}
		return out;
	}
}
