package com.mythica.client.music;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.mythica.Mythica;
import com.mythica.client.story.StoryClient;
import com.mythica.entity.SleighEntity;
import com.mythica.northpole.NorthPole;
import com.mythica.sound.ModSounds;
import com.mythica.story.StoryBeat;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundEvent;

/**
 * Picks Mythica's music: calm North Pole themes while exploring, and a track of its own for the
 * story's big moments (danger, Krampus, the sleigh, the celebration), which cuts in right away.
 * A track whose .ogg isn't there (yet) is simply skipped, so vanilla music plays instead.
 */
public final class MythicaMusic {
	private static final int MIN = 20 * 30, MAX = 20 * 120;
	private static final Map<String, Boolean> present = new HashMap<>();
	private static final Map<SoundEvent, Music> calm = new HashMap<>(), urgent = new HashMap<>();
	private static @Nullable Music lastUrgent;
	private static @Nullable Music calmPick;

	public static void register() {
		// check for the music files again each time you join (after resource packs changed, say)
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((h, s, mc) -> present.clear());
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			// a big moment ended (Krampus beaten, you got off the sleigh...): its music fades out
			Music now = mc.player == null ? null : pick(mc);
			if (lastUrgent != null && now != lastUrgent) mc.getMusicManager().stopPlaying(lastUrgent);
			lastUrgent = now != null && now.replaceCurrentMusic() ? now : null;
		});
	}

	public static @Nullable Music pick(Minecraft mc) {
		if (mc.player == null || mc.level == null) return null;
		StoryBeat b = StoryClient.beat();
		boolean pole = mc.level.dimension() == NorthPole.LEVEL;
		if (mc.player.getVehicle() instanceof SleighEntity) return urgent(ModSounds.MUSIC_FLIGHT);
		if (!pole) return null;
		switch (b) {
			case KRAMPUS_BELL, KRAMPUS_SACK, KRAMPUS_CROWN -> {
				return urgent(ModSounds.MUSIC_KRAMPUS);
			}
			case CAVE_THIEF, CAVE_ESCAPE, PEAK_YETI, PEAK_CUB, HOLLOW_SIEGE, HOLLOW_CHIEF, SLEIGH_CRASH,
					FORTRESS_ENTER, FORTRESS_BARRACKS, FORTRESS_CAGES, FORTRESS_CLIMB, SANTA_RESCUE, SANTA_ESCAPE -> {
				return urgent(ModSounds.MUSIC_PERIL);
			}
			case STAR_LIGHTING, CELEBRATION -> {
				return urgent(ModSounds.MUSIC_CELEBRATION);
			}
			case HOLLOW_JOURNEY, HOLLOW_PREP -> {
				Music m = urgent(ModSounds.MUSIC_HOLLOW);
				if (m != null) return m;
			}
			default -> {
			}
		}
		// exploring: the calm themes take turns (the celebration joins them once the story's done)
		if (calmPick == null || !mc.getMusicManager().isPlayingMusic(calmPick)) {
			List<Music> pool = new ArrayList<>();
			for (SoundEvent e : b == StoryBeat.STORY_COMPLETE
					? new SoundEvent[] {ModSounds.MUSIC_FROST, ModSounds.MUSIC_HOLLOW, ModSounds.MUSIC_CELEBRATION}
					: new SoundEvent[] {ModSounds.MUSIC_FROST, ModSounds.MUSIC_HOLLOW}) {
				if (has(e)) pool.add(calm.computeIfAbsent(e, k -> new Music(Holder.direct(k), MIN, MAX, false)));
			}
			if (pool.isEmpty()) return null;
			if (calmPick == null || !pool.contains(calmPick) || mc.player.tickCount % 200 == 0) calmPick = pool.get(mc.player.getRandom().nextInt(pool.size()));
		}
		return calmPick;
	}

	private static @Nullable Music urgent(SoundEvent e) {
		if (!has(e)) return null;
		return urgent.computeIfAbsent(e, k -> new Music(Holder.direct(k), 0, 40, true));
	}

	private static boolean has(SoundEvent e) {
		String name = e.location().getPath().substring("music.".length());
		return present.computeIfAbsent(name, n -> Minecraft.getInstance().getResourceManager()
				.getResource(Mythica.id("sounds/music/" + n + ".ogg")).isPresent());
	}
}
