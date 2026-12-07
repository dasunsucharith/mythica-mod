package com.mythica.block;

import com.mythica.Mythica;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.jspecify.annotations.Nullable;

/**
 * Where a player's things wait after they die: a mossy headstone with their name floating
 * over it. Right-click it to get everything back, each item in the slot it came from. It can't
 * be broken (so nothing gets lost), only emptied.
 */
public class GravestoneBlock extends HorizontalDirectionalBlock implements EntityBlock {
	private static final String NAME_TAG = "mythica_grave_name";
	/** The model's boxes facing north (mound toward -z), in pixels: plinth, headstone, mound. */
	private static final double[][] BOXES = {{2, 0, 9, 14, 2, 14}, {3, 2, 10, 13, 15, 13}, {3, 0, 1, 13, 1.5, 9}};
	private static final java.util.Map<Direction, VoxelShape> SHAPES = new java.util.EnumMap<>(Direction.class);

	static {
		for (Direction d : Direction.Plane.HORIZONTAL) {
			VoxelShape shape = Shapes.empty();
			for (double[] b : BOXES) {
				double x1 = b[0], z1 = b[2], x2 = b[3], z2 = b[5];
				// Turn clockwise (seen from above) once per step from north: (x, z) -> (16 - z, x).
				for (int i = 0; i < ((d.get2DDataValue() + 2) & 3); i++) {
					double nx1 = 16 - z2, nx2 = 16 - z1, nz1 = x1, nz2 = x2;
					x1 = nx1; x2 = nx2; z1 = nz1; z2 = nz2;
				}
				shape = Shapes.or(shape, Block.box(x1, b[1], z1, x2, b[4], z2));
			}
			SHAPES.put(d, shape);
		}
	}

	public GravestoneBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		// The model's "front" (the mound) points the way FACING says; north = mound toward -z.
		return SHAPES.get(state.getValue(FACING));
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new GravestoneBlockEntity(pos, state);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
		if (!(level.getBlockEntity(pos) instanceof GravestoneBlockEntity grave)) return InteractionResult.PASS;
		boolean mine = grave.owner() == null || grave.owner().equals(sp.getUUID());
		if (!mine && !sp.isCreative()) {
			sp.sendOverlayMessage(Component.literal("Here lies " + grave.ownerName() + ". Only they can take their things back.")
					.withStyle(ChatFormatting.GRAY));
			return InteractionResult.SUCCESS;
		}
		restore(server, pos, grave, sp);
		return InteractionResult.SUCCESS;
	}

	/** Everything goes back where it was; anything that doesn't fit drops at the player's feet. */
	private static void restore(ServerLevel level, BlockPos pos, GravestoneBlockEntity grave, ServerPlayer player) {
		Inventory inv = player.getInventory();
		List<ItemStack> leftover = new ArrayList<>();
		List<ItemStack> items = grave.items();
		List<Integer> slots = grave.slots();
		for (int i = 0; i < items.size(); i++) {
			ItemStack stack = items.get(i).copy();
			int slot = i < slots.size() ? slots.get(i) : -1;
			if (slot >= 0 && slot < inv.getContainerSize() && inv.getItem(slot).isEmpty()) {
				inv.setItem(slot, stack);
			} else {
				leftover.add(stack);
			}
		}
		for (ItemStack stack : leftover) {
			if (!inv.add(stack) && !stack.isEmpty()) {
				level.addFreshEntity(new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), stack));
			}
		}
		grave.clear();
		double x = pos.getX() + 0.5, y = pos.getY() + 0.6, z = pos.getZ() + 0.5;
		level.sendParticles(ParticleTypes.SOUL, x, y, z, 20, 0.3, 0.5, 0.3, 0.03);
		level.sendParticles(ParticleTypes.POOF, x, y, z, 12, 0.3, 0.3, 0.3, 0.02);
		level.playSound(null, pos, SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 1.0F, 1.0F);
		level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.8F, 0.8F);
		removeName(level, pos);
		level.removeBlock(pos, false);
		player.sendOverlayMessage(Component.literal("You got your things back.").withStyle(ChatFormatting.GREEN));
	}

	// ================================================================== burying

	/**
	 * Called as a player dies (before vanilla drops the inventory): moves everything into a new
	 * gravestone near where they fell. Returns false if there was nowhere to put one (then the
	 * items drop as usual).
	 */
	public static boolean bury(ServerPlayer player, ServerLevel level) {
		Inventory inv = player.getInventory();
		List<ItemStack> items = new ArrayList<>();
		List<Integer> slots = new ArrayList<>();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			if (stack.isEmpty()) continue;
			items.add(stack.copy());
			slots.add(i);
		}
		if (items.isEmpty()) return false;
		BlockPos pos = findSpot(level, player);
		if (pos == null) return false;

		Direction facing = player.getDirection().getOpposite();
		level.setBlock(pos, ModBlocks.GRAVESTONE.defaultBlockState().setValue(FACING, facing), Block.UPDATE_ALL);
		if (!(level.getBlockEntity(pos) instanceof GravestoneBlockEntity grave)) return false;
		grave.fill(player.getUUID(), player.getGameProfile().name(), slots, items);
		for (int i = 0; i < inv.getContainerSize(); i++) inv.setItem(i, ItemStack.EMPTY);

		Display.TextDisplay name = net.minecraft.world.entity.EntityTypes.TEXT_DISPLAY.create(level, EntitySpawnReason.EVENT);
		if (name != null) {
			name.snapTo(pos.getX() + 0.5, pos.getY() + 1.15, pos.getZ() + 0.5, 0f, 0f);
			name.setText(Component.literal("R.I.P.\n").withStyle(ChatFormatting.GRAY)
					.append(Component.literal(player.getGameProfile().name()).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD)));
			name.setBillboardConstraints(Display.BillboardConstraints.CENTER);
			name.addTag(NAME_TAG);
			level.addFreshEntity(name);
		}
		level.sendParticles(ParticleTypes.SOUL, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 15, 0.3, 0.4, 0.3, 0.02);
		player.sendSystemMessage(Component.literal("☠ Your things are in your gravestone at " + pos.getX() + ", " + pos.getY() + ", "
				+ pos.getZ() + ". Right-click it to get them back.").withStyle(ChatFormatting.GRAY));
		Mythica.LOGGER.info("Gravestone for {} at {}", player.getGameProfile().name(), pos.toShortString());
		return true;
	}

	/** A free spot near where the player fell, preferably on solid ground; out of the void if needed. */
	private static @Nullable BlockPos findSpot(ServerLevel level, ServerPlayer player) {
		BlockPos start = player.blockPosition();
		int minY = level.getMinY() + 1, maxY = level.getMaxY() - 2;
		if (start.getY() < minY) {
			// Fell out of the world: the grave goes on the surface above.
			int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, start.getX(), start.getZ());
			if (top <= minY) return null;
			start = new BlockPos(start.getX(), top, start.getZ());
		}
		start = new BlockPos(start.getX(), Math.min(Math.max(start.getY(), minY), maxY), start.getZ());
		BlockPos fallback = null;
		for (int r = 0; r <= 4; r++) {
			for (int dy = 0; dy <= 4; dy = dy <= 0 ? -dy + 1 : -dy) {
				for (int dx = -r; dx <= r; dx++) {
					for (int dz = -r; dz <= r; dz++) {
						if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
						BlockPos p = start.offset(dx, dy, dz);
						if (p.getY() < minY || p.getY() > maxY) continue;
						BlockState s = level.getBlockState(p);
						if (!s.canBeReplaced() || s.getBlock() instanceof GravestoneBlock) continue;
						if (level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) return p;
						if (fallback == null) fallback = p;
					}
				}
				if (dy == -2) break;
			}
		}
		return fallback;
	}

	private static void removeName(ServerLevel level, BlockPos pos) {
		for (Display.TextDisplay d : level.getEntitiesOfClass(Display.TextDisplay.class, new AABB(pos).inflate(1.0, 2.0, 1.0),
				d -> d.entityTags().contains(NAME_TAG))) {
			d.discard();
		}
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
		super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
		removeName(level, pos);
	}
}
