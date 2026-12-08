package com.mythica.christmas;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mythica.Mythica;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** World-wide Mythica settings, saved in the world folder as data/mythica/settings.dat. */
public class MythicaWorldData extends SavedData {
	private static final Codec<MythicaWorldData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.optionalFieldOf("christmas_mode", false).forGetter(d -> d.christmasMode),
			Codec.LONG.optionalFieldOf("snow_cleanup_until", 0L).forGetter(d -> d.snowCleanupUntil)
	).apply(i, MythicaWorldData::new));

	private static final SavedDataType<MythicaWorldData> TYPE =
			new SavedDataType<>(Mythica.id("settings"), MythicaWorldData::new, CODEC, null);

	private boolean christmasMode;
	/** Overworld game time until which leftover Christmas snow keeps melting (0 = not started yet). */
	private long snowCleanupUntil;

	public MythicaWorldData() {
		this(false, 0L);
	}

	private MythicaWorldData(boolean christmasMode, long snowCleanupUntil) {
		this.christmasMode = christmasMode;
		this.snowCleanupUntil = snowCleanupUntil;
	}

	public long snowCleanupUntil() {
		return this.snowCleanupUntil;
	}

	public void setSnowCleanupUntil(long value) {
		this.snowCleanupUntil = value;
		this.setDirty();
	}

	public static MythicaWorldData get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public boolean christmasMode() {
		return this.christmasMode;
	}

	public void setChristmasMode(boolean value) {
		this.christmasMode = value;
		this.setDirty();
	}
}
