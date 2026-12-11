package com.mythica.client.story;

import com.mythica.Mythica;

import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import org.jspecify.annotations.Nullable;

/**
 * Who can talk in a dialogue, as the server names them: display name, name colour, the
 * 64x64 portrait in textures/gui/portrait/ (null = no face), and the little "voice" blip
 * played while their text types out (null = silent).
 */
public enum Speaker {
	PIP("pip", "Pip", 0xFF7CE07C, "pip", SoundEvents.NOTE_BLOCK_BELL, 1.7f, 1.0f),
	CHICO("chico", "Chico", 0xFFFFC857, "chico", SoundEvents.NOTE_BLOCK_XYLOPHONE, 1.3f, 1.0f),
	JUNIPER("juniper", "Juniper", 0xFFE8B27A, "juniper", SoundEvents.NOTE_BLOCK_CHIME, 1.2f, 1.0f),
	KRAMPUS("krampus", "Krampus", 0xFFE0453A, "krampus", SoundEvents.NOTE_BLOCK_BASS, 0.5f, 0.6f),
	GOBLIN("goblin", "Frost Goblin", 0xFF8FD8F0, "goblin", SoundEvents.NOTE_BLOCK_XYLOPHONE, 1.9f, 1.0f),
	IMP("imp", "Shadow Imp", 0xFFC08CF0, "imp", SoundEvents.NOTE_BLOCK_PLING, 1.8f, 1.0f),
	YETI("yeti", "Yeti", 0xFFA8D8FF, "yeti", SoundEvents.NOTE_BLOCK_BASS, 0.8f, 0.7f),
	ELF("elf", "Elf Runner", 0xFFFF9EC8, null, SoundEvents.NOTE_BLOCK_BELL, 1.9f, 1.3f),
	MAYOR("mayor", "Mayor Clementine", 0xFFFFB347, null, SoundEvents.NOTE_BLOCK_BELL, 1.5f, 1.0f),
	HOLLY("holly", "Holly", 0xFFFF8A8A, null, SoundEvents.NOTE_BLOCK_BELL, 1.6f, 1.0f),
	TINKER("tinker", "Grandpa Tinker", 0xFFC9A26B, null, SoundEvents.NOTE_BLOCK_GUITAR, 1.2f, 0.85f),
	WICK("wick", "Wick", 0xFFFFD27F, null, SoundEvents.NOTE_BLOCK_BELL, 1.4f, 1.0f),
	BOLT("bolt", "Bolt", 0xFF9FD3FF, null, SoundEvents.NOTE_BLOCK_BELL, 1.6f, 1.05f),
	SPRIG("sprig", "Sprig", 0xFF9FE6A0, null, SoundEvents.NOTE_BLOCK_BELL, 1.5f, 1.0f),
	NUTMEG("nutmeg", "Nutmeg", 0xFFE6B47F, null, SoundEvents.NOTE_BLOCK_BELL, 1.6f, 1.0f),
	BUTTON("button", "Button", 0xFFFFA8D8, null, SoundEvents.NOTE_BLOCK_BELL, 1.9f, 1.1f),
	MECHANIC("mechanic", "Cog the Mechanic", 0xFF9FD3FF, null, SoundEvents.NOTE_BLOCK_BELL, 1.7f, 1.1f),
	CHIEF("chief", "Goblin Chief", 0xFFFFD24A, "chief", SoundEvents.NOTE_BLOCK_DIDGERIDOO, 1.4f, 1.0f),
	FAIRY("fairy", "Snow Fairy", 0xFFBFEFFF, "fairy", SoundEvents.NOTE_BLOCK_CHIME, 1.9f, 1.0f),
	SANTA("santa", "Santa Claus", 0xFFFF5A5A, "santa", SoundEvents.NOTE_BLOCK_GUITAR, 0.85f, 0.9f),
	KRAMPLING("krampling", "The Krampling", 0xFFE07A6A, null, SoundEvents.NOTE_BLOCK_XYLOPHONE, 1.6f, 1.1f),
	PLAYER("player", "", 0xFFFFFFFF, null, null, 1f, 1.0f),
	NARRATOR("narrator", "", 0xFFB0B0B0, null, null, 1f, 1.0f);

	public final String id;
	public final String name;
	public final int color;
	public final @Nullable Identifier portrait;
	public final @Nullable Holder<SoundEvent> voice;
	public final float pitch;
	/** Typing speed multiplier: Krampus speaks slowly. */
	public final float speed;

	Speaker(String id, String name, int color, @Nullable String portrait, @Nullable Holder<SoundEvent> voice,
			float pitch, float speed) {
		this.id = id;
		this.name = name;
		this.color = color;
		this.portrait = portrait == null ? null : Mythica.id("textures/gui/portrait/" + portrait + ".png");
		this.voice = voice;
		this.pitch = pitch;
		this.speed = speed;
	}

	public static Speaker byId(String id) {
		for (Speaker speaker : values()) {
			if (speaker.id.equals(id)) return speaker;
		}
		return NARRATOR;
	}
}
