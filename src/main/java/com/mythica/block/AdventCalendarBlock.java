package com.mythica.block;

import com.mythica.story.Prologue;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

import org.jspecify.annotations.Nullable;

/**
 * The Advent Calendar Pip gives the player. It lives at the player's base: 24 little doors
 * and a star at the top whose five points light up as the Star Fragments come home
 * ({@link #FRAGMENTS} 0-5; kept when the calendar is picked up and placed again).
 * Placing it during the Prologue is what starts Chapter 1.
 */
public class AdventCalendarBlock extends HorizontalDirectionalBlock {
	public static final IntegerProperty FRAGMENTS = IntegerProperty.create("fragments", 0, 5);

	public AdventCalendarBlock(BlockBehaviour.Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FRAGMENTS, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, FRAGMENTS);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
		super.setPlacedBy(level, pos, state, by, stack);
		if (level instanceof ServerLevel server && by instanceof ServerPlayer player) {
			Prologue.onCalendarPlaced(server, pos, player);
		}
	}
}
