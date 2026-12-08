package com.mythica.northpole;

import com.mythica.Mythica;
import com.mythica.christmas.ChristmasWeather;
import com.mythica.entity.ModEntities;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.saveddata.WeatherData;

/**
 * The North Pole: a snowy dimension of its own (data/mythica/dimension/north_pole.json), so the
 * Overworld stays vanilla. Only friendly creatures live out here; Krampus's lot appear only
 * where the story puts them.
 *
 * <p>It has its own weather, separate from the Overworld's: snowfalls of 4 to 10 minutes with
 * clear spells of 6 to 15 minutes between them, never thunder. /weather run from inside the
 * North Pole changes the North Pole's weather.
 */
public final class NorthPole {
	public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, Mythica.id("north_pole"));

	private static final SavedDataType<WeatherData> WEATHER =
			new SavedDataType<>(Mythica.id("north_pole_weather"), WeatherData::new, WeatherData.CODEC, null);

	private NorthPole() {
	}

	public static boolean is(Level level) {
		return level.dimension() == LEVEL;
	}

	public static WeatherData weather(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(WEATHER);
	}

	/** Sets the North Pole's weather (the /weather command run from inside it). */
	public static void setWeather(MinecraftServer server, int clearTime, int snowTime, boolean snowing) {
		WeatherData w = weather(server);
		w.setClearWeatherTime(clearTime);
		w.setRainTime(snowTime);
		w.setRaining(snowing);
		w.setThunderTime(Math.max(snowTime, clearTime) + 1);
		w.setThundering(false);
		lastSnowing = snowing;   // not a change of the cycle's own making
		manual = true;
	}

	private static boolean lastSnowing;
	private static boolean manual;

	public static void register() {
		// Reindeer graze on open snow and grass in daylight.
		SpawnPlacements.register(ModEntities.REINDEER, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
				NorthPole::reindeerCanSpawn);

		ServerTickEvents.END_SERVER_TICK.register(server -> {
			ServerLevel level = server.getLevel(LEVEL);
			if (level == null) return;
			WeatherData w = weather(server);
			RandomSource r = level.getRandom();
			// Never thunder: the cycle would otherwise roll thunder lengths.
			if (w.isThundering()) w.setThundering(false);
			if (w.getThunderTime() < 20) w.setThunderTime(24000 * 10);
			// When vanilla rolls a new length (on each change), swap in the North Pole's shorter ones.
			boolean snowing = w.isRaining();
			if (snowing != lastSnowing) {
				lastSnowing = snowing;
				manual = false;
				if (w.getClearWeatherTime() == 0) {
					w.setRainTime(snowing ? ChristmasWeather.randomSnowLength(r) : ChristmasWeather.randomClearLength(r));
				}
			} else if (!manual && w.getClearWeatherTime() == 0
					&& w.getRainTime() > (snowing ? ChristmasWeather.SNOW_MAX_TICKS : ChristmasWeather.CLEAR_MAX_TICKS)) {
				// A brand-new North Pole, or a long length vanilla rolled: use ours.
				w.setRainTime(snowing ? ChristmasWeather.randomSnowLength(r) : ChristmasWeather.randomClearLength(r));
			}
		});
	}

	public static boolean reindeerCanSpawn(EntityType<?> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos,
			RandomSource random) {
		if (EntitySpawnReason.isSpawner(reason)) return true;
		BlockState below = level.getBlockState(pos.below());
		return (below.is(Blocks.SNOW_BLOCK) || below.is(Blocks.GRASS_BLOCK) || below.is(BlockTags.DIRT) || below.is(Blocks.SNOW))
				&& level.getRawBrightness(pos, 0) > 8;
	}

	/** Snow Fairies: in the North Pole any time on open ground. */
	public static boolean fairyCanSpawn(LevelAccessor level, BlockPos pos) {
		// A few at a time: a crowd of them is just noise.
		return level.canSeeSky(pos) && level.getBlockState(pos.below()).isSolid()
				&& level.getEntitiesOfClass(com.mythica.entity.SnowFairyEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(48)).size() < 2;
	}
}
