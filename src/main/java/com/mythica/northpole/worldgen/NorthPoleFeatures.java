package com.mythica.northpole.worldgen;

import com.mojang.serialization.MapCodec;
import com.mythica.Mythica;
import com.mythica.block.ModBlocks;
import com.mythica.block.PresentBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * The North Pole's own trees and decorations (used by its biomes through
 * data/mythica/worldgen/feature and placed_feature):
 * <ul>
 * <li>{@code frosted_pine}: a tall tiered Christmas-tree pine, often strung with lights and hung with ornaments</li>
 * <li>{@code candy_cane_tree}: a striped trunk with a puffy pink peppermint crown</li>
 * <li>{@code crystal_tree}: a blue-ice tree with glowing ice-crystal clusters</li>
 * <li>{@code north_pole_decor}: one of frost flowers, candy canes, a present, a lamp post or a snowman</li>
 * </ul>
 */
public final class NorthPoleFeatures {
	private NorthPoleFeatures() {
	}

	public static void register() {
		reg("frosted_pine", FrostedPine.CODEC);
		reg("candy_cane_tree", CandyCaneTree.CODEC);
		reg("crystal_tree", CrystalTree.CODEC);
		reg("north_pole_decor", Decor.CODEC);
		reg("elf_workshop", Landmarks.ElfWorkshop.CODEC);
		reg("gingerbread_ruins", Landmarks.GingerbreadRuins.CODEC);
		reg("ice_spire", Landmarks.IceSpire.CODEC);
		reg("elf_village", ElfVillage.CODEC);
	}

	private static void reg(String name, MapCodec<? extends Feature> codec) {
		Registry.register(BuiltInRegistries.FEATURE_TYPE, Mythica.id(name), codec);
	}

	/** Firm, natural North Pole ground to grow on. */
	static boolean ground(BlockState state) {
		return state.is(Blocks.SNOW_BLOCK) || state.is(BlockTags.DIRT) || state.is(BlockTags.SUPPORTS_VEGETATION) || state.is(Blocks.PACKED_ICE)
				|| state.is(Blocks.STONE) || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.GRAVEL);
	}

	static Block randomOrnament(RandomSource random) {
		return switch (random.nextInt(4)) {
			case 0 -> ModBlocks.RED_ORNAMENT;
			case 1 -> ModBlocks.GOLD_ORNAMENT;
			case 2 -> ModBlocks.BLUE_ORNAMENT;
			default -> ModBlocks.SILVER_ORNAMENT;
		};
	}

	// ================================================================== frosted pine

	public record FrostedPine() implements Feature {
		public static final MapCodec<FrostedPine> CODEC = MapCodec.unit(FrostedPine::new);

		@Override
		public MapCodec<FrostedPine> codec() {
			return CODEC;
		}

		@Override
		public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
			if (!ground(level.getBlockState(origin.below()))) return false;
			TreeBuilder tree = new TreeBuilder();
			int height = 10 + random.nextInt(7);
			boolean decorated = random.nextFloat() < 0.6F;
			BlockState log = ModBlocks.FROSTED_PINE_LOG.defaultBlockState();
			BlockState leaves = ModBlocks.FROSTED_PINE_LEAVES.defaultBlockState();
			BlockState lights = ModBlocks.FROSTED_PINE_LIGHTS.defaultBlockState();
			for (int y = 0; y < height; y++) tree.log(origin.above(y), log, Direction.Axis.Y);

			// Tiers of three layers, each narrowing upward, like a drawn Christmas tree.
			int base = 3 + random.nextInt(2);
			int top = height + 1;
			int layers = top - base;
			int tiers = Math.max(1, (layers + 2) / 3);
			float widest = 3.4F + height * 0.1F;
			for (int y = base; y <= top; y++) {
				int i = y - base;
				int tier = i / 3, within = i % 3;
				// Each tier flares out at its bottom and pulls in sharply, so the layers read as skirts.
				float tierRadius = widest * (1F - (float) tier / (tiers + 0.4F));
				float radius = tierRadius - within * 1.4F;
				if (y >= top - 1) radius = Math.min(radius, y == top ? 0.4F : 1.0F);
				radius = Math.max(radius, 0.4F);
				int r = (int) Math.ceil(radius);
				for (int dx = -r; dx <= r; dx++) {
					for (int dz = -r; dz <= r; dz++) {
						float d2 = dx * dx + dz * dz;
						if (d2 > radius * radius + 0.3F + random.nextFloat() * 0.5F) continue;
						tree.leaf(origin.offset(dx, y, dz), leaves);
					}
				}
			}
			tree.leaf(origin.above(top + 1), decorated ? lights : leaves);

			if (decorated) {
				for (BlockPos pos : java.util.List.copyOf(tree.leafPositions())) {
					if (random.nextFloat() < 0.2F) tree.replaceLeaf(pos, lights);
					// Ornaments hang under the outer edge of a tier.
					BlockPos below = pos.below();
					int dx = pos.getX() - origin.getX(), dz = pos.getZ() - origin.getZ();
					if (dx * dx + dz * dz >= 4 && !tree.isTaken(below) && random.nextFloat() < 0.35F) {
						tree.extra(below, randomOrnament(random).defaultBlockState());
					}
				}
			}
			if (!tree.trunkFits(level)) return false;
			tree.place(level);
			level.setBlock(origin.below(), Blocks.SNOW_BLOCK.defaultBlockState(), 2);
			return true;
		}
	}

	// ================================================================== candy cane tree

	public record CandyCaneTree() implements Feature {
		public static final MapCodec<CandyCaneTree> CODEC = MapCodec.unit(CandyCaneTree::new);

		@Override
		public MapCodec<CandyCaneTree> codec() {
			return CODEC;
		}

		@Override
		public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
			if (!ground(level.getBlockState(origin.below()))) return false;
			TreeBuilder tree = new TreeBuilder();
			BlockState log = ModBlocks.CANDY_CANE_LOG.defaultBlockState();
			BlockState leaves = ModBlocks.PEPPERMINT_LEAVES.defaultBlockState();
			int height = 5 + random.nextInt(4);
			float crown = 2.6F + random.nextFloat() * 1.0F;
			for (int y = 0; y <= height; y++) tree.log(origin.above(y), log, Direction.Axis.Y);
			puff(tree, origin.above(height + (int) crown - 1), crown, leaves, random);

			// Sometimes a side branch with its own little crown.
			if (random.nextFloat() < 0.45F) {
				Direction dir = Direction.Plane.HORIZONTAL.getRandomDirection(random);
				BlockPos at = origin.above(height - 2);
				for (int i = 1; i <= 2; i++) tree.log(at.relative(dir, i), log, dir.getAxis());
				BlockPos end = at.relative(dir, 2).above();
				tree.log(end, log, Direction.Axis.Y);
				puff(tree, end.above(), 1.5F + random.nextFloat() * 0.5F, leaves, random);
			}
			if (!tree.trunkFits(level)) return false;
			tree.place(level);
			return true;
		}

		private static void puff(TreeBuilder tree, BlockPos center, float radius, BlockState leaves, RandomSource random) {
			int r = (int) Math.ceil(radius);
			for (int dx = -r; dx <= r; dx++) {
				for (int dy = -r; dy <= r; dy++) {
					for (int dz = -r; dz <= r; dz++) {
						// A round puff: soft edges, a flatter bottom.
						float d2 = dx * dx + (dy < 0 ? dy * dy * 1.6F : dy * dy) + dz * dz;
						if (d2 <= radius * radius - 0.3F + random.nextFloat() * 0.9F) tree.leaf(center.offset(dx, dy, dz), leaves);
					}
				}
			}
		}
	}

	// ================================================================== crystal tree

	public record CrystalTree() implements Feature {
		public static final MapCodec<CrystalTree> CODEC = MapCodec.unit(CrystalTree::new);

		@Override
		public MapCodec<CrystalTree> codec() {
			return CODEC;
		}

		@Override
		public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
			if (!ground(level.getBlockState(origin.below()))) return false;
			TreeBuilder tree = new TreeBuilder();
			BlockState trunk = Blocks.BLUE_ICE.defaultBlockState();
			BlockState crystal = ModBlocks.ICE_CRYSTAL.defaultBlockState();
			int height = 3 + random.nextInt(4);
			for (int y = 0; y <= height; y++) tree.log(origin.above(y), trunk);
			BlockPos top = origin.above(height);
			cluster(tree, top.above(), 1.6F + random.nextFloat() * 0.5F, crystal, random);
			tree.leaf(top.above(3), crystal);

			// Branches reach out and up from the top of the trunk, each ending in crystals.
			int branches = 2 + random.nextInt(3);
			float angle = random.nextFloat() * (float) Math.PI * 2;
			for (int b = 0; b < branches; b++) {
				float a = angle + b * (float) Math.PI * 2 / branches + (random.nextFloat() - 0.5F) * 0.6F;
				int length = 2 + random.nextInt(2);
				BlockPos start = origin.above(height - 1 - random.nextInt(2));
				BlockPos end = start;
				for (int i = 1; i <= length; i++) {
					end = start.offset(Math.round((float) Math.cos(a) * i), i, Math.round((float) Math.sin(a) * i));
					tree.log(end, trunk);
				}
				cluster(tree, end.above(), 1.0F + random.nextFloat() * 0.6F, crystal, random);
			}
			// A few icicle crystals hanging below the clusters.
			for (BlockPos pos : java.util.List.copyOf(tree.leafPositions())) {
				if (!tree.isTaken(pos.below()) && random.nextFloat() < 0.12F) tree.leaf(pos.below(), crystal);
			}
			if (!tree.trunkFits(level)) return false;
			tree.place(level);
			return true;
		}

		/** A bunch of crystal spikes: one tall in the middle, more leaning out around it. */
		private static void cluster(TreeBuilder tree, BlockPos center, float size, BlockState crystal, RandomSource random) {
			int tall = 2 + Math.round(size * 1.5F) + random.nextInt(2);
			tree.leaf(center.below(), crystal);
			for (int y = 0; y < tall; y++) tree.leaf(center.above(y), crystal);
			int spikes = 3 + random.nextInt(3);
			float a0 = random.nextFloat() * (float) Math.PI * 2;
			for (int i = 0; i < spikes; i++) {
				float a = a0 + i * (float) Math.PI * 2 / spikes;
				int len = 1 + Math.round(size) + random.nextInt(2);
				for (int t = 1; t <= len; t++) {
					tree.leaf(center.offset(Math.round((float) Math.cos(a) * t), t - 1, Math.round((float) Math.sin(a) * t)), crystal);
				}
			}
		}
	}

	// ================================================================== decor

	public record Decor() implements Feature {
		public static final MapCodec<Decor> CODEC = MapCodec.unit(Decor::new);

		@Override
		public MapCodec<Decor> codec() {
			return CODEC;
		}

		@Override
		public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
			if (!level.getBlockState(origin).isAir() || !ground(level.getBlockState(origin.below()))) return false;
			float pick = random.nextFloat();
			if (pick < 0.40F) return flowers(level, random, origin);
			if (pick < 0.58F) return canes(level, random, origin);
			if (pick < 0.68F) return giantCane(level, random, origin);
			if (pick < 0.80F) return present(level, random, origin);
			if (pick < 0.88F) return lampPost(level, random, origin);
			return snowman(level, random, origin);
		}

		/** The surface spot near {@code around} (first air above ground), or null. */
		private static BlockPos surface(WorldGenLevel level, BlockPos around) {
			BlockPos pos = around.above(2);
			for (int i = 0; i < 5; i++, pos = pos.below()) {
				if (level.getBlockState(pos).isAir() && ground(level.getBlockState(pos.below()))) return pos;
			}
			return null;
		}

		private static boolean flowers(WorldGenLevel level, RandomSource random, BlockPos origin) {
			int placed = 0;
			for (int i = 0; i < 10; i++) {
				BlockPos pos = surface(level, origin.offset(random.nextInt(7) - 3, 0, random.nextInt(7) - 3));
				if (pos == null) continue;
				BlockState flower = ModBlocks.FROST_FLOWER.defaultBlockState();
				if (flower.canSurvive(level, pos)) {
					level.setBlock(pos, flower, 2);
					placed++;
				}
			}
			return placed > 0;
		}

		private static boolean canes(WorldGenLevel level, RandomSource random, BlockPos origin) {
			int count = 1 + random.nextInt(3);
			for (int i = 0; i < count; i++) {
				BlockPos pos = i == 0 ? origin : surface(level, origin.offset(random.nextInt(5) - 2, 0, random.nextInt(5) - 2));
				if (pos == null) continue;
				BlockState cane = ModBlocks.CANDY_CANE.defaultBlockState()
						.setValue(HorizontalDirectionalBlock.FACING, Direction.Plane.HORIZONTAL.getRandomDirection(random));
				if (cane.canSurvive(level, pos)) level.setBlock(pos, cane, 2);
			}
			return true;
		}

		/** A candy cane as tall as a house, built from striped logs, hook and all. */
		private static boolean giantCane(WorldGenLevel level, RandomSource random, BlockPos origin) {
			int height = 4 + random.nextInt(3);
			Direction dir = Direction.Plane.HORIZONTAL.getRandomDirection(random);
			BlockState up = ModBlocks.CANDY_CANE_LOG.defaultBlockState();
			BlockState side = up.setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, dir.getAxis());
			java.util.List<BlockPos> shape = new java.util.ArrayList<>();
			for (int y = 0; y < height; y++) shape.add(origin.above(y));
			BlockPos hook = origin.above(height);
			shape.add(hook);
			shape.add(hook.relative(dir));
			shape.add(hook.relative(dir, 2));
			shape.add(hook.relative(dir, 2).below());
			for (BlockPos pos : shape) {
				if (!level.getBlockState(pos).isAir()) return false;
			}
			for (int i = 0; i < shape.size(); i++) {
				boolean across = i == height + 1;
				level.setBlock(shape.get(i), across ? side : up, 2);
			}
			return true;
		}

		private static boolean present(WorldGenLevel level, RandomSource random, BlockPos origin) {
			level.setBlock(origin, ModBlocks.PRESENT.defaultBlockState().setValue(PresentBlock.COLOR, random.nextInt(4)), 2);
			// Half buried in a drift.
			for (Direction dir : Direction.Plane.HORIZONTAL) {
				BlockPos side = origin.relative(dir);
				if (level.getBlockState(side).isAir() && ground(level.getBlockState(side.below()))) {
					level.setBlock(side, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 2 + random.nextInt(3)), 2);
				}
			}
			return true;
		}

		private static boolean lampPost(WorldGenLevel level, RandomSource random, BlockPos origin) {
			for (int y = 0; y < 4; y++) {
				if (!level.getBlockState(origin.above(y)).isAir()) return false;
			}
			BlockState fence = Blocks.SPRUCE_FENCE.defaultBlockState();
			for (int y = 0; y < 3; y++) level.setBlock(origin.above(y), fence, 2);
			level.setBlock(origin.above(3), Blocks.LANTERN.defaultBlockState(), 2);
			return true;
		}

		private static boolean snowman(WorldGenLevel level, RandomSource random, BlockPos origin) {
			for (int y = 0; y < 3; y++) {
				if (!level.getBlockState(origin.above(y)).isAir()) return false;
			}
			level.setBlock(origin, Blocks.SNOW_BLOCK.defaultBlockState(), 2);
			level.setBlock(origin.above(), Blocks.SNOW_BLOCK.defaultBlockState(), 2);
			level.setBlock(origin.above(2), Blocks.CARVED_PUMPKIN.defaultBlockState()
					.setValue(CarvedPumpkinBlock.FACING, Direction.Plane.HORIZONTAL.getRandomDirection(random)), 2);
			return true;
		}
	}
}
