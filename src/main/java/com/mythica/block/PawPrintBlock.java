package com.mythica.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Chico's glowing gold paw prints. Flat on the ground, no collision, and they fade on their
 * own after {@link #FADE_TICKS} (a print laid on a thin snow layer puts the snow back).
 * Placed by the story with {@link #place}; there's no item.
 */
public class PawPrintBlock extends HorizontalDirectionalBlock {
	public static final BooleanProperty ON_SNOW = BooleanProperty.create("on_snow");
	public static final int FADE_TICKS = 3 * 60 * 20;
	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 0.5, 16);

	public PawPrintBlock(BlockBehaviour.Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ON_SNOW, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, ON_SNOW);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		if (!oldState.is(this)) level.scheduleTick(pos, this, FADE_TICKS);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		level.setBlock(pos, state.getValue(ON_SNOW) ? Blocks.SNOW.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		BlockPos below = pos.below();
		return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction direction, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
		return direction == Direction.DOWN && !this.canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
	}

	/**
	 * Leaves a print at {@code feet} facing {@code facing}, if there's room: on bare ground, on a
	 * thin snow layer (which comes back when the print fades) or over grass. Returns whether it did.
	 */
	public static boolean place(ServerLevel level, BlockPos feet, Direction facing) {
		BlockState here = level.getBlockState(feet);
		boolean snow = false;
		if (here.is(Blocks.SNOW)) {
			if (here.getValue(SnowLayerBlock.LAYERS) > 2) return false;
			snow = true;
		} else if (!here.isAir() && !here.canBeReplaced()) {
			return false;
		}
		if (!here.isAir() && !here.is(Blocks.SNOW) && !here.getFluidState().isEmpty()) return false;
		BlockState print = ModBlocks.PAW_PRINT.defaultBlockState().setValue(FACING, facing).setValue(ON_SNOW, snow);
		if (!print.canSurvive(level, feet)) return false;
		return level.setBlock(feet, print, Block.UPDATE_ALL);
	}
}
