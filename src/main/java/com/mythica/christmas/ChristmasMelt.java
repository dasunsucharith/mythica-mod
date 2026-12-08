package com.mythica.christmas;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Melts the snow the old Christmas Mode left in the Overworld (it used to turn rain into snow
 * everywhere). Runs for the first few in-game days after updating; the North Pole is left alone.
 *
 * Vanilla checks one random column per chunk roughly every 16 ticks. Each time, this melts
 * one layer from a few random columns of that chunk, so a snowy area goes back to normal
 * over a few minutes instead of all at once. Only surface snow in places whose biome would
 * not normally get snow is touched: snowy plains, taigas, frozen peaks and high mountains
 * keep theirs.
 */
public final class ChristmasMelt {
	/** Columns tried per vanilla precipitation tick. More means faster melting. */
	private static final int COLUMNS_PER_TICK = 4;

	private ChristmasMelt() {
	}

	/** How long the cleanup runs: three in-game days. */
	private static final long CLEANUP_TICKS = 3 * 24000L;

	public static void meltAround(ServerLevel level, BlockPos chunkPos) {
		if (com.mythica.northpole.NorthPole.is(level)) return;
		MythicaWorldData data = MythicaWorldData.get(level.getServer());
		long now = level.getServer().overworld().getGameTime();
		if (data.snowCleanupUntil() == 0L) data.setSnowCleanupUntil(now + CLEANUP_TICKS);
		if (now > data.snowCleanupUntil()) return;
		RandomSource random = level.getRandom();
		int minX = chunkPos.getX() & ~15;
		int minZ = chunkPos.getZ() & ~15;
		for (int i = 0; i < COLUMNS_PER_TICK; i++) {
			BlockPos column = new BlockPos(minX + random.nextInt(16), 0, minZ + random.nextInt(16));
			meltColumn(level, level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column));
		}
	}

	private static void meltColumn(ServerLevel level, BlockPos top) {
		// A thin layer doesn't block motion, so the heightmap can point at it or just above it.
		BlockPos pos = top;
		BlockState state = level.getBlockState(pos);
		if (!state.is(Blocks.SNOW)) {
			pos = top.below();
			state = level.getBlockState(pos);
			if (!state.is(Blocks.SNOW)) return;
		}
		Biome biome = level.getBiome(pos).value();
		if (biome.getPrecipitationAt(pos, level.getSeaLevel()) == Biome.Precipitation.SNOW) return;   // naturally snowy

		int layers = state.getValue(SnowLayerBlock.LAYERS);
		if (layers > 1) {
			level.setBlockAndUpdate(pos, state.setValue(SnowLayerBlock.LAYERS, layers - 1));
		} else {
			level.removeBlock(pos, false);
		}
	}
}
