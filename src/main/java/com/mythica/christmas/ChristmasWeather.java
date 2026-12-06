package com.mythica.christmas;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.saveddata.WeatherData;

/**
 * The weather cycle while Christmas Mode is on: snowfalls come and go with clear spells in
 * between, more often than vanilla rain but not non-stop.
 *
 * <ul>
 * <li>Snowfall lasts {@link #SNOW_MIN_TICKS} to {@link #SNOW_MAX_TICKS} (4 to 10 minutes).</li>
 * <li>Clear spells last {@link #CLEAR_MIN_TICKS} to {@link #CLEAR_MAX_TICKS} (6 to 15 minutes),
 * instead of vanilla's 10 to 150. The snow on the ground stays put while it's clear.</li>
 * </ul>
 *
 * Only the lengths vanilla picks by itself are changed. Weather set by hand, with /weather or
 * the K menu, keeps the length it was given, and the advance_weather game rule still turns
 * the whole cycle off.
 */
public final class ChristmasWeather {
	public static final int SNOW_MIN_TICKS = 4 * 60 * 20;
	public static final int SNOW_MAX_TICKS = 10 * 60 * 20;
	public static final int CLEAR_MIN_TICKS = 6 * 60 * 20;
	public static final int CLEAR_MAX_TICKS = 15 * 60 * 20;

	/** Whether it was snowing at the last check, to spot vanilla switching the weather. */
	private static Boolean lastRaining;
	/** Set when weather was set by hand: its length is left alone. */
	private static boolean manual;

	private ChristmasWeather() {
	}

	public static void register() {
		ServerTickEvents.END_LEVEL_TICK.register(ChristmasWeather::tick);
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			lastRaining = null;
			manual = false;
		});
	}

	/** Called whenever weather is set by hand (/weather, the K menu, turning Christmas Mode on). */
	public static void markManual() {
		manual = true;
	}

	public static int randomSnowLength(RandomSource random) {
		return SNOW_MIN_TICKS + random.nextInt(SNOW_MAX_TICKS - SNOW_MIN_TICKS + 1);
	}

	public static int randomClearLength(RandomSource random) {
		return CLEAR_MIN_TICKS + random.nextInt(CLEAR_MAX_TICKS - CLEAR_MIN_TICKS + 1);
	}

	private static void tick(ServerLevel level) {
		if (level.dimension() != Level.OVERWORLD || level.getGameTime() % 20 != 0) return;
		WeatherData weather = level.getWeatherData();
		boolean raining = weather.isRaining();
		boolean changed = lastRaining != null && lastRaining != raining;
		boolean first = lastRaining == null;
		lastRaining = raining;
		boolean byHand = manual;
		manual = false;

		if (!Christmas.isActive() || !level.getGameRules().get(GameRules.ADVANCE_WEATHER)) return;
		if (weather.getClearWeatherTime() > 0) return;   // /weather clear or the K menu's Clear: respect it
		RandomSource random = level.getRandom();

		if (changed && !byHand) {
			// Vanilla just switched the weather and picked its own (long) length: use ours.
			weather.setRainTime(raining ? randomSnowLength(random) : randomClearLength(random));
		} else if ((first || !byHand) && !raining && weather.getRainTime() > CLEAR_MAX_TICKS) {
			// A long vanilla clear spell from before Christmas Mode was on (or from loading the world).
			weather.setRainTime(randomClearLength(random));
		}
	}
}
