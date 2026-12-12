package com.mythica.northpole;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.mythica.block.ModBlocks;
import com.mythica.ModItems;
import com.mythica.block.PresentBlock;
import com.mythica.christmas.MythicaWorldData;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;

/**
 * Pip's Waystation: a little cabin far out in the Overworld (a couple of in-game days' walk),
 * marked on a map that comes in the welcome gift with Pip's letter. Its chest holds everything
 * for a Sleigh Bell and a North Pole portal frame. One per world; it's built the first time a
 * player comes near, and every player who arrives gets their own bundle of supplies.
 */
public final class Waystation {
	/** How far from where the gift was left: about 2-3 in-game days of walking, with nights and detours. */
	public static final int MIN_DIST = 2500, MAX_DIST = 3500;
	/** Put on a player once they've had their supplies from the waystation chest. */
	public static final String KIT_TAG = "mythica_waystation_kit";
	public static final String MAP_NAME = "Pip's Map";

	private Waystation() {
	}

	/** The waystation's spot, chosen (on land) the first time anyone needs it. */
	public static BlockPos site(ServerLevel level, BlockPos from) {
		MythicaWorldData data = MythicaWorldData.get(level.getServer());
		if (data.waystation() != null) return data.waystation();
		RandomSource r = level.getRandom();
		BlockPos best = null;
		for (int i = 0; i < 64; i++) {
			double a = r.nextDouble() * Math.PI * 2, d = MIN_DIST + r.nextDouble() * (MAX_DIST - MIN_DIST);
			int x = Mth.floor(from.getX() + Math.cos(a) * d), z = Mth.floor(from.getZ() + Math.sin(a) * d);
			best = new BlockPos(x, 64, z);
			if (dry(level, x, z) && dry(level, x + 24, z) && dry(level, x - 24, z) && dry(level, x, z + 24) && dry(level, x, z - 24)) break;
		}
		data.setWaystation(best, false);
		return best;
	}

	private static boolean dry(ServerLevel level, int x, int z) {
		Holder<Biome> b = level.getUncachedNoiseBiome(x >> 2, 64 >> 2, z >> 2);
		return !b.is(BiomeTags.IS_OCEAN) && !b.is(BiomeTags.IS_DEEP_OCEAN) && !b.is(BiomeTags.IS_RIVER) && !b.is(BiomeTags.IS_BEACH);
	}

	/** An explorer-style map with a red X on the waystation (and its coordinates scribbled on). */
	public static ItemStack map(ServerLevel level, BlockPos from) {
		BlockPos at = site(level, from);
		ItemStack map = MapItem.create(level, at.getX(), at.getZ(), (byte) 1, true, true);
		MapItem.renderBiomePreviewMap(level, map);
		net.minecraft.world.level.saveddata.maps.MapItemSavedData.addTargetDecoration(map, at, "mythica_waystation", MapDecorationTypes.RED_X);
		map.set(DataComponents.CUSTOM_NAME, Component.literal(MAP_NAME).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GOLD)));
		map.set(DataComponents.LORE, new ItemLore(List.of(
				Component.literal("\"My waystation! Everything you need is in the chest.\"").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC),
				Component.literal("Scribbled in the corner: X " + at.getX() + ", Z " + at.getZ()).withStyle(ChatFormatting.AQUA))));
		return map;
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 40 == 0) tick(server);
		});
	}

	private static void tick(MinecraftServer server) {
		MythicaWorldData data = MythicaWorldData.get(server);
		BlockPos site = data.waystation();
		if (site == null) return;
		ServerLevel level = server.overworld();
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator()) continue;
			double dx = player.getX() - site.getX() - 0.5, dz = player.getZ() - site.getZ() - 0.5;
			double d2 = dx * dx + dz * dz;
			if (!data.waystationBuilt()) {
				if (d2 > 80 * 80 || !level.isPositionEntityTicking(site)) continue;
				BlockPos built = build(level, site);
				data.setWaystation(built, true);
				site = built;
				continue;
			}
			if (d2 < 9 * 9 && Math.abs(player.getY() - site.getY()) < 8 && !player.entityTags().contains(KIT_TAG)) {
				player.addTag(KIT_TAG);
				stock(level, site);
				player.sendSystemMessage(Component.literal("✦ Pip's Waystation! Pip left supplies in the chest: everything for a Sleigh Bell and a North Pole portal.")
						.withStyle(ChatFormatting.AQUA));
				level.playSound(null, site, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1.0F, 1.4F);
				level.sendParticles(ParticleTypes.HAPPY_VILLAGER, site.getX() + 0.5, site.getY() + 2, site.getZ() + 0.5, 20, 2, 1, 2, 0);
			}
		}
	}

	/** The supply bundle: a spare letter, the bell's gold and snowballs, and snow blocks for the frame. */
	private static List<ItemStack> kit() {
		return List.of(
				new ItemStack(ModItems.NORTH_POLE_LETTER),
				new ItemStack(Items.GOLD_INGOT, 4),
				new ItemStack(Items.SNOWBALL, 8),
				new ItemStack(Blocks.SNOW_BLOCK, 16),
				new ItemStack(Items.COOKIE, 8),
				new ItemStack(Items.BREAD, 4),
				new ItemStack(Items.TORCH, 16));
	}

	private static void stock(ServerLevel level, BlockPos site) {
		BlockEntity be = level.getBlockEntity(chestPos(site));
		if (!(be instanceof Container chest)) return;
		for (ItemStack stack : kit()) {
			ItemStack left = stack.copy();
			for (int i = 0; i < chest.getContainerSize() && !left.isEmpty(); i++) {
				ItemStack in = chest.getItem(i);
				if (in.isEmpty()) {
					chest.setItem(i, left);
					left = ItemStack.EMPTY;
				} else if (ItemStack.isSameItemSameComponents(in, left) && in.getCount() < in.getMaxStackSize()) {
					int move = Math.min(left.getCount(), in.getMaxStackSize() - in.getCount());
					in.grow(move);
					left.shrink(move);
				}
			}
		}
		chest.setChanged();
	}

	private static BlockPos chestPos(BlockPos site) {
		return site.offset(2, 1, -2);
	}

	// ------------------------------------------------------------------ the cabin

	/**
	 * Builds the cabin on the ground at the site (the returned spot is its floor centre): spruce
	 * walls, a steep roof, a stone chimney, a bed, a lit campfire, the supply chest, and a tall
	 * red-and-white candy-cane pole with a light on top so you can spot it from far off.
	 */
	static BlockPos build(ServerLevel level, BlockPos site) {
		int y = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, site).getY() - 1;
		BlockPos c = new BlockPos(site.getX(), y, site.getZ());
		BlockState air = Blocks.AIR.defaultBlockState(), planks = Blocks.SPRUCE_PLANKS.defaultBlockState();
		BlockState log = Blocks.SPRUCE_LOG.defaultBlockState(), cobble = Blocks.COBBLESTONE.defaultBlockState();
		BlockState stoneBricks = Blocks.STONE_BRICKS.defaultBlockState(), path = Blocks.DIRT_PATH.defaultBlockState();
		// clear the plot and give it a solid footing
		for (int x = -6; x <= 6; x++) {
			for (int z = -6; z <= 7; z++) {
				for (int dy = 1; dy <= 14; dy++) set(level, c.offset(x, dy, z), air);
				BlockState top = Math.abs(x) <= 1 && z >= 4 ? path : Blocks.GRASS_BLOCK.defaultBlockState();
				if (level.getBlockState(c.offset(x, 0, z)).is(Blocks.SNOW_BLOCK) || level.getBlockState(c.offset(x, 1, z)).is(Blocks.SNOW)) {
					top = Math.abs(x) <= 1 && z >= 4 ? path : Blocks.SNOW_BLOCK.defaultBlockState();
				}
				set(level, c.offset(x, 0, z), top);
				for (int dy = -1; dy >= -10; dy--) {
					BlockState below = level.getBlockState(c.offset(x, dy, z));
					if (!below.isAir() && below.getFluidState().isEmpty() && !below.canBeReplaced()) break;
					set(level, c.offset(x, dy, z), Blocks.DIRT.defaultBlockState());
				}
			}
		}
		// floor and walls (7x7, door to the south)
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				boolean edge = Math.abs(x) == 3 || Math.abs(z) == 3, corner = Math.abs(x) == 3 && Math.abs(z) == 3;
				set(level, c.offset(x, 0, z), edge ? stoneBricks : planks);
				for (int dy = 1; dy <= 3; dy++) {
					if (corner) set(level, c.offset(x, dy, z), log);
					else if (edge) set(level, c.offset(x, dy, z), dy == 3 ? log.setValue(RotatedPillarBlock.AXIS, Math.abs(x) == 3 ? Direction.Axis.Z : Direction.Axis.X) : planks);
				}
			}
		}
		for (BlockPos w : new BlockPos[] {c.offset(-3, 2, 0), c.offset(3, 2, 0), c.offset(0, 2, -3), c.offset(-2, 2, 3), c.offset(2, 2, 3)}) {
			set(level, w, Blocks.GLASS_PANE.defaultBlockState());
		}
		// roof: a gable of spruce stairs, overhanging a block
		BlockState stair = Blocks.SPRUCE_STAIRS.defaultBlockState();
		for (int k = 0; k <= 4; k++) {
			int dy = 4 + k, zEdge = 4 - k;
			for (int x = -4; x <= 4; x++) {
				if (zEdge == 0) {
					set(level, c.offset(x, dy, 0), Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
				} else {
					set(level, c.offset(x, dy, -zEdge), stair.setValue(StairBlock.FACING, Direction.SOUTH));
					set(level, c.offset(x, dy, zEdge), stair.setValue(StairBlock.FACING, Direction.NORTH));
				}
			}
			// gable ends
			for (int z = -zEdge + 1; z <= zEdge - 1; z++) {
				for (int x : new int[] {-3, 3}) set(level, c.offset(x, dy, z), planks);
			}
		}
		set(level, c.offset(0, 6, 3), Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
		// chimney with a fire at the bottom and smoke out of the top
		for (int dy = 0; dy <= 9; dy++) set(level, c.offset(-4, dy, -2), cobble);
		set(level, c.offset(-4, 10, -2), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, false));
		set(level, c.offset(-2, 1, -2), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
		// door
		BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
		set(level, c.offset(0, 1, 3), door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
		set(level, c.offset(0, 2, 3), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
		// inside: bed, chest, table, barrel, rug and a hanging lantern
		BlockState bed = Blocks.BED.red().defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
		set(level, c.offset(-2, 1, 1), bed.setValue(BedBlock.PART, BedPart.HEAD));
		set(level, c.offset(-2, 1, 2), bed.setValue(BedBlock.PART, BedPart.FOOT));
		set(level, chestPos(c), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
		set(level, c.offset(2, 1, 1), Blocks.CRAFTING_TABLE.defaultBlockState());
		set(level, c.offset(2, 1, 0), Blocks.BARREL.defaultBlockState());
		set(level, c.offset(2, 2, 1), Blocks.LANTERN.defaultBlockState());
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) set(level, c.offset(x, 1, z), Blocks.CARPET.red().defaultBlockState());
		}
		set(level, c.offset(0, 3, 0), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		// out front: lamp posts, a little present, and the candy-cane pole you can see from afar
		for (int x : new int[] {-2, 2}) {
			set(level, c.offset(x, 1, 5), Blocks.SPRUCE_FENCE.defaultBlockState());
			set(level, c.offset(x, 2, 5), Blocks.LANTERN.defaultBlockState());
		}
		set(level, c.offset(-4, 1, 5), ModBlocks.PRESENT.defaultBlockState().setValue(PresentBlock.COLOR, 1));
		for (int dy = 1; dy <= 13; dy++) {
			set(level, c.offset(5, dy, 5), ((dy & 1) == 0 ? Blocks.CONCRETE.white() : Blocks.CONCRETE.red()).defaultBlockState());
		}
		set(level, c.offset(5, 14, 5), Blocks.SEA_LANTERN.defaultBlockState());
		level.sendParticles(ParticleTypes.SNOWFLAKE, c.getX() + 0.5, c.getY() + 4, c.getZ() + 0.5, 60, 4, 3, 4, 0.02);
		return c;
	}

	private static void set(Level level, BlockPos pos, @Nullable BlockState state) {
		if (state != null) level.setBlock(pos, state, Block.UPDATE_CLIENTS);
	}
}
