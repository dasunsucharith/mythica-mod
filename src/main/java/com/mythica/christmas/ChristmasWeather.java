package com.mythica.christmas;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.saveddata.WeatherData;

/**
 * Makes snowfall frequent while Christmas Mode is on.
 *
 * Vanilla waits 10 to 150 minutes between storms. In Christmas Mode the wait is capped at
 * {@link #MAX_CLEAR_TICKS}, so clear skies last a few minutes at most. Snowfall
 * length stays vanilla (10 to 20 minutes).
 *
 * /weather clear still works for its full duration, and the advance_weather
 * game rule still turns the whole cycle off.
 */
public final class ChristmasWeather {
	/** Longest gap between snowfalls: 4 minutes. */
	private static final int MAX_CLEAR_TICKS = 4 * 60 * 20;

	private ChristmasWeather() {
	}

	public static void register() {
		ServerTickEvents.END_LEVEL_TICK.register(ChristmasWeather::tick);
	}

	private static void tick(ServerLevel level) {
		if (level.dimension() != Level.OVERWORLD || level.getGameTime() % 20 != 0 || !Christmas.isActive()) return;
		if (!level.getGameRules().get(GameRules.ADVANCE_WEATHER)) return;

		WeatherData weather = level.getWeatherData();
		// clearWeatherTime > 0 means someone ran /weather clear: respect it.
		if (weather.isRaining() || weather.getClearWeatherTime() > 0) return;
		if (weather.getRainTime() > MAX_CLEAR_TICKS) {
			weather.setRainTime(MAX_CLEAR_TICKS / 2 + level.getRandom().nextInt(MAX_CLEAR_TICKS / 2));
		}
	}
}
