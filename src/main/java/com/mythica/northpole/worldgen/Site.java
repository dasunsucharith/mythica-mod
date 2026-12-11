package com.mythica.northpole.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootTable;

import com.mythica.Mythica;

/**
 * A landmark's building plot: local coordinates (x right, y up, z towards the front) turned
 * one of four ways around the origin, so the same plan can face any direction. Block states
 * are turned with it (stairs, doors, chests).
 */
final class Site {
	final WorldGenLevel level;
	final BlockPos origin;
	final Rotation rotation;
	final RandomSource random;

	Site(WorldGenLevel level, BlockPos origin, RandomSource random) {
		this.level = level;
		this.origin = origin;
		this.random = random;
		this.rotation = Rotation.getRandom(random);
	}

	/** A site facing a set way (for buildings arranged round a centre). */
	Site(WorldGenLevel level, BlockPos origin, RandomSource random, Rotation rotation) {
		this.level = level;
		this.origin = origin;
		this.random = random;
		this.rotation = rotation;
	}

	BlockPos at(int x, int y, int z) {
		return switch (this.rotation) {
			case NONE -> this.origin.offset(x, y, z);
			case CLOCKWISE_90 -> this.origin.offset(-z, y, x);
			case CLOCKWISE_180 -> this.origin.offset(-x, y, -z);
			case COUNTERCLOCKWISE_90 -> this.origin.offset(z, y, -x);
		};
	}

	void set(int x, int y, int z, BlockState state) {
		this.level.setBlock(this.at(x, y, z), state.rotate(this.rotation), 2);
	}

	BlockState get(int x, int y, int z) {
		return this.level.getBlockState(this.at(x, y, z));
	}

	void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++)
			for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++)
				for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) this.set(x, y, z, state);
	}

	/** Spread of the ground height over a local rectangle (how far from flat it is). */
	int unevenness(int x0, int z0, int x1, int z1) {
		int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
		for (int x = x0; x <= x1; x += Math.max(1, (x1 - x0) / 4)) {
			for (int z = z0; z <= z1; z += Math.max(1, (z1 - z0) / 4)) {
				BlockPos p = this.at(x, 0, z);
				int h = this.level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, p.getX(), p.getZ());
				lo = Math.min(lo, h);
				hi = Math.max(hi, h);
			}
		}
		return hi - lo;
	}

	/** Whether any of the plot is under water (or lava): landmarks don't get built on lakes or the sea. */
	boolean wet(int x0, int z0, int x1, int z1) {
		for (int x = x0; x <= x1; x += Math.max(1, (x1 - x0) / 4)) {
			for (int z = z0; z <= z1; z += Math.max(1, (z1 - z0) / 4)) {
				BlockPos p = this.at(x, 0, z);
				int floor = this.level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, p.getX(), p.getZ());
				BlockState ground = this.level.getBlockState(new BlockPos(p.getX(), floor - 1, p.getZ()));
				BlockState above = this.level.getBlockState(new BlockPos(p.getX(), floor, p.getZ()));
				if (!above.getFluidState().isEmpty() || !ground.getFluidState().isEmpty()) return true;   // under water
				if (ground.is(Blocks.ICE)) return true;                                                     // a frozen lake or sea
			}
		}
		return false;
	}

	/** Clears the space above the plot and props it up from below, so it sits level. */
	void prepare(int x0, int z0, int x1, int z1, int clearTo, BlockState top, BlockState under) {
		this.fill(x0, 1, z0, x1, clearTo, z1, Blocks.AIR.defaultBlockState());
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				// ragged edges, so the plot doesn't sit on an obvious square slab
				boolean edgeX = x == x0 || x == x1, edgeZ = z == z0 || z == z1;
				if ((edgeX && edgeZ) || ((edgeX || edgeZ) && this.chance(0.5F))) {
					if (!this.get(x, 0, z).isAir()) this.set(x, 0, z, top);
					continue;
				}
				this.set(x, 0, z, top);
				for (int y = -1; y >= -10; y--) {
					BlockState s = this.get(x, y, z);
					if (!s.isAir() && !s.canBeReplaced() && !s.liquid()) break;
					this.set(x, y, z, under);
				}
				// seal any caves underneath, so nothing (and nobody) falls through or hides down there
				for (int y = -2; y >= -16; y--) {
					BlockState s = this.get(x, y, z);
					if (s.isAir() || (s.canBeReplaced() && !s.liquid())) this.set(x, y, z, y > -4 ? under : Blocks.STONE.defaultBlockState());
				}
			}
		}
	}

	/** Like {@link #prepare}, for a round plot with a ragged rim. */
	void prepareDisc(int radius, int clearTo, BlockState top, BlockState under) {
		for (int x = -radius; x <= radius; x++) {
			for (int z = -radius; z <= radius; z++) {
				double d = Math.sqrt(x * x + z * z);
				if (d > radius + 0.5) continue;
				for (int y = 1; y <= clearTo; y++) this.set(x, y, z, Blocks.AIR.defaultBlockState());
				if (d > radius - 1.5 && this.chance(0.5F)) {
					if (!this.get(x, 0, z).isAir()) this.set(x, 0, z, top);
					continue;
				}
				this.set(x, 0, z, top);
				for (int y = -1; y >= -10; y--) {
					BlockState s = this.get(x, y, z);
					if (!s.isAir() && !s.canBeReplaced() && !s.liquid()) break;
					this.set(x, y, z, under);
				}
			}
		}
	}

	/** A chest facing the plan's front (+z), filled from data/mythica/loot_table/chests/{@code table}. */
	void chest(int x, int y, int z, net.minecraft.core.Direction facing, String table) {
		this.set(x, y, z, Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, facing));
		RandomizableContainer.setBlockEntityLootTable(this.level, this.random, this.at(x, y, z),
				ResourceKey.create(Registries.LOOT_TABLE, Mythica.id("chests/" + table)));
	}

	boolean chance(float p) {
		return this.random.nextFloat() < p;
	}
}
