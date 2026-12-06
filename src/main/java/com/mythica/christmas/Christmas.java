package com.mythica.christmas;

/**
 * Whether Christmas Mode is on in the world the game is currently running.
 *
 * The server owns the real value (saved in the world, see {@link MythicaWorldData})
 * and sends it to every client on join and whenever an admin changes it, so
 * client-side visuals like falling snow match the server.
 *
 * What Christmas Mode does today: snow instead of rain, frequent snowfall and Chico's Santa
 * hat. Turning it off restores vanilla weather and melts the extra snow (ChristmasMelt).
 * Later: decorations, Christmas adventures and Krampus events hook in here.
 */
public final class Christmas {
	private static volatile boolean active;

	private Christmas() {
	}

	public static boolean isActive() {
		return active;
	}

	public static void setActive(boolean value) {
		active = value;
	}
}
