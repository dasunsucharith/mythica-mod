package com.mythica.block;

import com.mythica.story.Prologue;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A big green present with air holes, dropped by the sleigh in the Prologue. Something inside
 * is wriggling... Opening it (right-click, or breaking it) lets Chico out.
 */
public class PupPresentBlock extends Block {
	private static final VoxelShape SHAPE = Block.box(1.5, 0, 1.5, 14.5, 12, 14.5);

	public PupPresentBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) {
			level.removeBlock(pos, false);
			Prologue.onPupPresentOpened(server, pos, sp);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (level instanceof ServerLevel server && player instanceof ServerPlayer sp && !player.isCreative()) {
			Prologue.onPupPresentOpened(server, pos, sp);
		}
		return super.playerWillDestroy(level, pos, state, player);
	}
}
