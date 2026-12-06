package com.mythica.client.story;

import com.mythica.network.MythicaPayloads.DialogueLine;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;

/**
 * A conversation being shown: which line we're on and how much of it has typed out.
 * Ticked by {@link StoryClient}; drawn by {@link StoryHud} (moving dialogue) or
 * {@link DialogueScreen} (a conversation the player clicks through).
 */
public final class ActiveDialogue {
	/** Characters typed per tick at normal speed (about 40 a second). */
	private static final float CHARS_PER_TICK = 2.0f;

	public final String id;
	public final boolean blocking;
	private final List<DialogueLine> lines;
	private int index;
	private float shown;
	/** Ticks since the current line finished typing. */
	private int heldTicks;
	private int lastBlipChar;
	private boolean finished;

	ActiveDialogue(String id, boolean blocking, List<DialogueLine> lines) {
		this.id = id;
		this.blocking = blocking;
		this.lines = lines;
	}

	public Speaker speaker() {
		return Speaker.byId(this.line().speaker());
	}

	public String text() {
		return this.line().text();
	}

	private DialogueLine line() {
		return this.lines.get(Math.min(this.index, this.lines.size() - 1));
	}

	/** How many characters of the current line are visible. */
	public int shownChars() {
		return Math.min((int) this.shown, this.text().length());
	}

	public boolean lineComplete() {
		return this.shown >= this.text().length();
	}

	public boolean isLastLine() {
		return this.index >= this.lines.size() - 1;
	}

	public boolean finished() {
		return this.finished || this.lines.isEmpty();
	}

	/** @param autoAdvance true when nobody is clicking (moving dialogue, or the dialogue box is hidden) */
	void tick(boolean autoAdvance) {
		if (this.finished()) return;
		Speaker speaker = this.speaker();
		if (!this.lineComplete()) {
			this.shown += CHARS_PER_TICK * speaker.speed;
			int now = this.shownChars();
			// A soft blip every few letters, like an RPG voice.
			if (speaker.voice != null && now - this.lastBlipChar >= 3) {
				this.lastBlipChar = now;
				char c = this.text().charAt(Math.max(0, now - 1));
				if (!Character.isWhitespace(c)) {
					float pitch = speaker.pitch * (0.94f + (c % 7) * 0.02f);
					Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(speaker.voice.value(), pitch, 0.25f));
				}
			}
			return;
		}
		this.heldTicks++;
		// Time to read: a second and a half plus a little per word.
		if (autoAdvance && this.heldTicks > 30 + this.text().length() / 2) this.nextLine();
	}

	/** Click / key: finish typing the line, or go to the next one. */
	public void advance() {
		if (this.finished()) return;
		if (!this.lineComplete()) {
			this.shown = this.text().length();
		} else {
			this.nextLine();
		}
	}

	private void nextLine() {
		if (this.isLastLine()) {
			this.finished = true;
			return;
		}
		this.index++;
		this.shown = 0;
		this.heldTicks = 0;
		this.lastBlipChar = 0;
	}

	/** Skip the rest of the conversation (Escape). */
	public void skip() {
		this.finished = true;
	}
}
