package com.mythica.northpole;

import com.mythica.Mythica;
import com.mythica.block.ModBlocks;

import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import org.jspecify.annotations.Nullable;

/**
 * A North Pole portal frame: like a Nether portal's (2-21 wide, 3-21 tall inside, corners
 * optional) but built from {@link #FRAME} blocks (snow blocks, packed or blue ice). Snow layers
 * that fell inside the frame don't count as blocking it.
 */
public final class NorthPolePortalShape {
	public static final TagKey<Block> FRAME = TagKey.create(Registries.BLOCK, Mythica.id("north_pole_portal_frame"));

	private final Direction.Axis axis;
	private final Direction rightDir;
	private final BlockPos bottomLeft;
	private final int width;
	private final int height;
	private final int portalBlocks;

	private NorthPolePortalShape(Direction.Axis axis, Direction rightDir, BlockPos bottomLeft, int width, int height, int portalBlocks) {
		this.axis = axis;
		this.rightDir = rightDir;
		this.bottomLeft = bottomLeft;
		this.width = width;
		this.height = height;
		this.portalBlocks = portalBlocks;
	}

	private static boolean frame(BlockState s) {
		return s.is(FRAME);
	}

	private static boolean empty(BlockState s) {
		return s.isAir() || s.is(Blocks.SNOW) || s.is(ModBlocks.NORTH_POLE_PORTAL);
	}

	/** An empty frame around {@code pos} (either way round, {@code preferred} first). */
	public static Optional<NorthPolePortalShape> findEmpty(LevelAccessor level, BlockPos pos, Direction.Axis preferred) {
		NorthPolePortalShape a = findAny(level, pos, preferred);
		if (a.isValid() && a.portalBlocks == 0) return Optional.of(a);
		NorthPolePortalShape b = findAny(level, pos, preferred == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
		return b.isValid() && b.portalBlocks == 0 ? Optional.of(b) : Optional.empty();
	}

	public static NorthPolePortalShape findAny(BlockGetter level, BlockPos pos, Direction.Axis axis) {
		Direction rightDir = axis == Direction.Axis.X ? Direction.WEST : Direction.SOUTH;
		BlockPos bottomLeft = bottomLeft(level, rightDir, pos);
		if (bottomLeft == null) return new NorthPolePortalShape(axis, rightDir, pos, 0, 0, 0);
		int width = distanceToEdge(level, bottomLeft, rightDir);
		if (width < 2 || width > 21) return new NorthPolePortalShape(axis, rightDir, bottomLeft, 0, 0, 0);
		int[] count = {0};
		int height = height(level, bottomLeft, rightDir, width, count);
		return new NorthPolePortalShape(axis, rightDir, bottomLeft, width, height, count[0]);
	}

	private static @Nullable BlockPos bottomLeft(BlockGetter level, Direction rightDir, BlockPos pos) {
		int minY = Math.max(level.getMinY(), pos.getY() - 21);
		while (pos.getY() > minY && empty(level.getBlockState(pos.below()))) pos = pos.below();
		Direction left = rightDir.getOpposite();
		int edge = distanceToEdge(level, pos, left) - 1;
		return edge < 0 ? null : pos.relative(left, edge);
	}

	private static int distanceToEdge(BlockGetter level, BlockPos pos, Direction dir) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int i = 0; i <= 21; i++) {
			p.set(pos).move(dir, i);
			BlockState s = level.getBlockState(p);
			if (!empty(s)) return frame(s) ? i : 0;
			if (!frame(level.getBlockState(p.move(Direction.DOWN)))) break;
		}
		return 0;
	}

	private static int height(BlockGetter level, BlockPos bottomLeft, Direction rightDir, int width, int[] count) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		int h = 0;
		outer:
		for (; h < 21; h++) {
			if (!frame(level.getBlockState(p.set(bottomLeft).move(Direction.UP, h).move(rightDir, -1)))) break;
			if (!frame(level.getBlockState(p.set(bottomLeft).move(Direction.UP, h).move(rightDir, width)))) break;
			for (int i = 0; i < width; i++) {
				BlockState s = level.getBlockState(p.set(bottomLeft).move(Direction.UP, h).move(rightDir, i));
				if (!empty(s)) break outer;
				if (s.is(ModBlocks.NORTH_POLE_PORTAL)) count[0]++;
			}
		}
		if (h < 3 || h > 21) return 0;
		for (int i = 0; i < width; i++) {
			if (!frame(level.getBlockState(p.set(bottomLeft).move(Direction.UP, h).move(rightDir, i)))) return 0;
		}
		return h;
	}

	public boolean isValid() {
		return this.width >= 2 && this.width <= 21 && this.height >= 3 && this.height <= 21;
	}

	public boolean isComplete() {
		return this.isValid() && this.portalBlocks == this.width * this.height;
	}

	public void createPortalBlocks(LevelAccessor level) {
		BlockState portal = ModBlocks.NORTH_POLE_PORTAL.defaultBlockState().setValue(NorthPolePortalBlock.AXIS, this.axis);
		for (BlockPos p : BlockPos.betweenClosed(this.bottomLeft, this.bottomLeft.above(this.height - 1).relative(this.rightDir, this.width - 1))) {
			level.setBlock(p, portal, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
	}

	public BlockPos bottomLeft() {
		return this.bottomLeft;
	}

	public BlockPos topRight() {
		return this.bottomLeft.above(this.height - 1).relative(this.rightDir, this.width - 1);
	}
}
