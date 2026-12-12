package com.mythica.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A wrapped present (red, green, blue or gold). Right-click, or break it, to open it: it pops
 * with a jingle and a little treat comes out. They're scattered round the sleigh wreck.
 */
public class PresentBlock extends Block {
	public static final IntegerProperty COLOR = IntegerProperty.create("color", 0, 3);
	/** The welcome gift left near new players: it holds a Letter from the North Pole as well as a treat. */
	public static final BooleanProperty LETTER = BooleanProperty.create("letter");
	private static final VoxelShape SHAPE = Block.box(1.5, 0, 1.5, 14.5, 12, 14.5);

	public PresentBlock(BlockBehaviour.Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(COLOR, 0).setValue(LETTER, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(COLOR, LETTER);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return this.defaultBlockState().setValue(COLOR, context.getLevel().getRandom().nextInt(4));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server) {
			level.removeBlock(pos, false);
			open(server, pos, state, player);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (level instanceof ServerLevel server && !player.isCreative()) open(server, pos, state, player);
		return super.playerWillDestroy(level, pos, state, player);
	}

	/** Pop! Confetti, a jingle and a treat (and the letter, from the welcome gift). */
	public static void open(ServerLevel level, BlockPos pos, BlockState state, Player player) {
		open(level, pos);
		if (!state.getValue(LETTER)) return;
		drop(level, pos, new ItemStack(com.mythica.ModItems.NORTH_POLE_LETTER));
		// and Pip's map to the waystation, a couple of days' journey away, where the supplies are
		com.mythica.northpole.Waystation.site(level, pos);
		drop(level, pos, com.mythica.northpole.PipsMap.create(level.getServer(), level.dimension()));
		player.addTag(com.mythica.northpole.PipsMap.HAS_TAG);
		player.addTag(com.mythica.northpole.NorthPoleLoot.GOT_LETTER_TAG);
	}

	public static void open(ServerLevel level, BlockPos pos) {
		RandomSource r = level.getRandom();
		double x = pos.getX() + 0.5, y = pos.getY() + 0.4, z = pos.getZ() + 0.5;
		level.sendParticles(ParticleTypes.FIREWORK, x, y + 0.3, z, 16, 0.2, 0.2, 0.2, 0.08);
		level.sendParticles(ParticleTypes.HAPPY_VILLAGER, x, y + 0.3, z, 6, 0.3, 0.2, 0.3, 0.0);
		level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.8F, 0.6F);
		level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.7F, 1.6F);
		drop(level, pos, treat(r));
		com.mythica.entity.ElfEntity.cheerAround(level, pos);
	}

	private static void drop(ServerLevel level, BlockPos pos, ItemStack stack) {
		RandomSource r = level.getRandom();
		ItemEntity item = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, stack);
		item.setDeltaMovement((r.nextDouble() - 0.5) * 0.1, 0.25, (r.nextDouble() - 0.5) * 0.1);
		item.setDefaultPickUpDelay();
		level.addFreshEntity(item);
	}

	private static ItemStack treat(RandomSource r) {
		int roll = r.nextInt(100);
		if (roll < 25) return new ItemStack(Items.COOKIE, 3 + r.nextInt(4));
		if (roll < 40) return new ItemStack(Items.GOLD_NUGGET, 4 + r.nextInt(6));
		if (roll < 52) return new ItemStack(Items.SNOWBALL, 8);
		if (roll < 62) return new ItemStack(Items.FIREWORK_ROCKET, 3);
		if (roll < 72) return new ItemStack(Items.PUMPKIN_PIE, 2);
		if (roll < 80) return new ItemStack(Items.EMERALD, 2 + r.nextInt(3));
		if (roll < 87) return new ItemStack(Items.GOLDEN_CARROT, 3);
		if (roll < 93) return new ItemStack(Items.CAKE);
		if (roll < 98) return new ItemStack(Items.DIAMOND);
		return new ItemStack(Items.MUSIC_DISC_CAT);
	}
}
