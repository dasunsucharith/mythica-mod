package com.mythica.block;

import com.mythica.ModItems;
import com.mythica.story.Chapter1;
import com.mythica.story.Prologue;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;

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
 * Placing it during the Prologue is what starts Chapter 1; right-clicking it with a Star
 * Fragment puts the fragment home and opens that day's door.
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

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server && player instanceof ServerPlayer sp && (com.mythica.story.Chapter2.onCalendarTapped(server, sp) || com.mythica.story.Chapter3.onCalendarTapped(server, sp)
				|| com.mythica.story.Chapter4.onCalendarTapped(server, sp)
				|| com.mythica.story.Finale.onCalendarTapped(server, sp))) {
			return InteractionResult.SUCCESS;
		}
		return super.useWithoutItem(state, level, pos, player, hit);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (!stack.is(ModItems.STAR_FRAGMENT)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		int fragments = state.getValue(FRAGMENTS);
		if (level instanceof ServerLevel server) {
			// Only the fragment the story just won, and only while bringing it home.
			if (!Chapter1.calendarWantsFragment(server, fragments)) {
				level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 0.8F, 0.6F);
				server.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.01);
				if (player instanceof ServerPlayer sp) {
					sp.sendOverlayMessage(net.minecraft.network.chat.Component.literal(
							"The calendar hums softly... it isn't ready for this fragment.").withStyle(net.minecraft.ChatFormatting.GRAY));
				}
				return InteractionResult.SUCCESS;
			}
			level.setBlock(pos, state.setValue(FRAGMENTS, fragments + 1), Block.UPDATE_ALL);
			stack.shrink(1);   // used up even in creative: one fragment, one star point
			server.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 40, 0.3, 0.4, 0.3, 0.08);
			server.sendParticles(ParticleTypes.FIREWORK, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 25, 0.2, 0.3, 0.2, 0.12);
			level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.2F, 1.0F);
			level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1.0F, 1.2F);
			level.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.7F, 1.4F);
			if (player instanceof ServerPlayer sp) Chapter1.onFragmentInserted(server, pos, sp, fragments + 1);
		}
		return InteractionResult.SUCCESS;
	}
}
