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
			Codec.LONG.optionalFieldOf("snow_cleanup_until", 0L).forGetter(d -> d.snowCleanupUntil),
			net.minecraft.core.BlockPos.CODEC.optionalFieldOf("waystation").forGetter(d -> java.util.Optional.ofNullable(d.waystation)),
			Codec.BOOL.optionalFieldOf("waystation_built", false).forGetter(d -> d.waystationBuilt),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("pip_maps", java.util.Map.of()).forGetter(d -> d.pipMaps),
			Codec.unboundedMap(Codec.STRING, Codec.STRING.listOf()).optionalFieldOf("discovered", java.util.Map.of()).forGetter(d -> d.discovered),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("map_copies", java.util.Map.of()).forGetter(d -> d.mapCopies)
	).apply(i, MythicaWorldData::new));

	private static final SavedDataType<MythicaWorldData> TYPE =
			new SavedDataType<>(Mythica.id("settings"), MythicaWorldData::new, CODEC, null);

	private boolean christmasMode;
	/** Overworld game time until which leftover Christmas snow keeps melting (0 = not started yet). */
	private long snowCleanupUntil;

	/** Where Pip's Waystation is (the hut the welcome gift's map points to); null until chosen. */
	private net.minecraft.core.BlockPos waystation;
	private boolean waystationBuilt;

	/** Pip's Map: the shared map id for each dimension (by dimension id). */
	private final java.util.Map<String, Integer> pipMaps;

	public MythicaWorldData() {
		this(false, 0L, java.util.Optional.empty(), false, java.util.Map.of(), java.util.Map.of(), java.util.Map.of());
	}

	/** Pip's Map: which copy is the live one for each player (older copies crumble away). */
	private final java.util.Map<String, Integer> mapCopies;

	public int mapCopy(java.util.UUID player) {
		return this.mapCopies.getOrDefault(player.toString(), 0);
	}

	public int nextMapCopy(java.util.UUID player) {
		int n = this.mapCopy(player) + 1;
		this.mapCopies.put(player.toString(), n);
		this.setDirty();
		return n;
	}

	/** Structures found with Pip's Map, per dimension ("x,z,structure id"). */
	private final java.util.Map<String, java.util.List<String>> discovered;

	public java.util.List<String> discovered(String dimension) {
		return this.discovered.getOrDefault(dimension, java.util.List.of());
	}

	public void addDiscovered(String dimension, String entry) {
		java.util.List<String> list = this.discovered.computeIfAbsent(dimension, k -> new java.util.ArrayList<>());
		list.add(entry);
		if (list.size() > 64) list.removeFirst();
		this.setDirty();
	}

	private MythicaWorldData(boolean christmasMode, long snowCleanupUntil, java.util.Optional<net.minecraft.core.BlockPos> waystation, boolean built,
			java.util.Map<String, Integer> pipMaps, java.util.Map<String, java.util.List<String>> discovered, java.util.Map<String, Integer> mapCopies) {
		this.mapCopies = new java.util.HashMap<>(mapCopies);
		this.discovered = new java.util.HashMap<>();
		discovered.forEach((k, v) -> this.discovered.put(k, new java.util.ArrayList<>(v)));
		this.pipMaps = new java.util.HashMap<>(pipMaps);
		this.christmasMode = christmasMode;
		this.snowCleanupUntil = snowCleanupUntil;
		this.waystation = waystation.orElse(null);
		this.waystationBuilt = built;
	}

	public Integer pipMap(String dimension) {
		return this.pipMaps.get(dimension);
	}

	public void setPipMap(String dimension, int id) {
		this.pipMaps.put(dimension, id);
		this.setDirty();
	}

	public net.minecraft.core.BlockPos waystation() {
		return this.waystation;
	}

	public boolean waystationBuilt() {
		return this.waystationBuilt;
	}

	public void setWaystation(net.minecraft.core.BlockPos pos, boolean built) {
		this.waystation = pos;
		this.waystationBuilt = built;
		this.setDirty();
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
