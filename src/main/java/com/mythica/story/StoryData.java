package com.mythica.story;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mythica.Mythica;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import org.jspecify.annotations.Nullable;

/**
 * The story progress of this world, saved as data/mythica/story.dat.
 *
 * <ul>
 * <li>{@code beat}: where the story is (a {@link StoryBeat} name).</li>
 * <li>{@code hero}: the player the story follows (solo play: whoever was online when it started).</li>
 * <li>{@code auto_start}: start on its own 15-20 minutes after login (the Story tab can turn this off).</li>
 * <li>{@code locations}: places the story generated (crash site, cave, calendar...), by name.</li>
 * <li>{@code flags}: small per-chapter counters and switches, by name.</li>
 * </ul>
 */
public class StoryData extends SavedData {
	private static final Codec<StoryData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.optionalFieldOf("beat", StoryBeat.NOT_STARTED.name()).forGetter(d -> d.beat.name()),
			Codec.STRING.optionalFieldOf("hero", "").forGetter(d -> d.hero),
			Codec.BOOL.optionalFieldOf("auto_start", true).forGetter(d -> d.autoStart),
			Codec.unboundedMap(Codec.STRING, BlockPos.CODEC).optionalFieldOf("locations", Map.of()).forGetter(d -> d.locations),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("flags", Map.of()).forGetter(d -> d.flags)
	).apply(i, StoryData::new));

	private static final SavedDataType<StoryData> TYPE =
			new SavedDataType<>(Mythica.id("story"), StoryData::new, CODEC, null);

	private StoryBeat beat;
	private String hero;
	private boolean autoStart;
	private final Map<String, BlockPos> locations;
	private final Map<String, Integer> flags;

	public StoryData() {
		this(StoryBeat.NOT_STARTED.name(), "", true, Map.of(), Map.of());
	}

	private StoryData(String beat, String hero, boolean autoStart, Map<String, BlockPos> locations, Map<String, Integer> flags) {
		this.beat = StoryBeat.byName(beat);
		this.hero = hero;
		this.autoStart = autoStart;
		this.locations = new HashMap<>(locations);
		this.flags = new HashMap<>(flags);
	}

	public static StoryData get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public StoryBeat beat() {
		return this.beat;
	}

	void setBeat(StoryBeat beat) {
		this.beat = beat;
		this.setDirty();
	}

	public @Nullable UUID hero() {
		try {
			return this.hero.isEmpty() ? null : UUID.fromString(this.hero);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	void setHero(@Nullable UUID uuid) {
		this.hero = uuid == null ? "" : uuid.toString();
		this.setDirty();
	}

	public boolean autoStart() {
		return this.autoStart;
	}

	void setAutoStart(boolean value) {
		this.autoStart = value;
		this.setDirty();
	}

	public @Nullable BlockPos location(String name) {
		return this.locations.get(name);
	}

	public void setLocation(String name, @Nullable BlockPos pos) {
		if (pos == null) this.locations.remove(name);
		else this.locations.put(name, pos.immutable());
		this.setDirty();
	}

	public int flag(String name) {
		return this.flags.getOrDefault(name, 0);
	}

	public void setFlag(String name, int value) {
		if (value == 0) this.flags.remove(name);
		else this.flags.put(name, value);
		this.setDirty();
	}

	/** Back to the very beginning (the "Reset story" button). Auto-start is a setting, so it stays. */
	void reset() {
		this.beat = StoryBeat.NOT_STARTED;
		this.hero = "";
		this.locations.clear();
		this.flags.clear();
		this.setDirty();
	}
}
