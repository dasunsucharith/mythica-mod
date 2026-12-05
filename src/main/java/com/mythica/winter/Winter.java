package com.mythica.winter;

import java.time.LocalDate;
import java.time.Month;

/**
 * Decides whether Mythica's winter season is on.
 *
 * By default winter follows the real calendar: all of December. The server and
 * every client check their own clock, so they agree except for a few minutes
 * around midnight on 1 December and 1 January.
 *
 * Override for testing with a JVM argument: -Dmythica.winter=on or -Dmythica.winter=off
 */
public final class Winter {
	private static final String OVERRIDE = System.getProperty("mythica.winter", "auto");
	private static volatile boolean active;
	private static volatile long nextCheckMillis;

	private Winter() {
	}

	public static boolean isActive() {
		if ("on".equalsIgnoreCase(OVERRIDE)) return true;
		if ("off".equalsIgnoreCase(OVERRIDE)) return false;
		long now = System.currentTimeMillis();
		if (now >= nextCheckMillis) {
			active = LocalDate.now().getMonth() == Month.DECEMBER;
			nextCheckMillis = now + 60_000;
		}
		return active;
	}
}
