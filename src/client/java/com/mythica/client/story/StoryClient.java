package com.mythica.client.story;

import com.mythica.Mythica;
import com.mythica.network.MythicaPayloads.Dialogue;
import com.mythica.network.MythicaPayloads.DialogueDone;
import com.mythica.network.MythicaPayloads.StorySync;
import com.mythica.network.MythicaPayloads.TitleCard;
import com.mythica.story.StoryBeat;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

import org.jspecify.annotations.Nullable;

/**
 * Client side of the Christmas story: remembers the current beat (for the tracker), plays
 * title cards and conversations the server sends, and reports finished conversations back.
 *
 * The Story tab's two "cinematic" switches live here, per client: hide the tracker, and hide
 * the dialogue box (conversations then play by themselves, unseen, so the story still moves on).
 */
public final class StoryClient {
	static StoryBeat beat = StoryBeat.NOT_STARTED;
	/** Client tick when the objective last changed (the tracker slides in). */
	static int objectiveChangedAt = -1000;
	static int ticks;

	static @Nullable String cardTitle;
	static String cardSubtitle = "";
	static int cardStartedAt = -1000;
	public static final int CARD_TICKS = 110;

	static @Nullable ActiveDialogue dialogue;

	public static boolean hideTracker;
	public static boolean hideDialogue;

	/** Items under the objective; a leading '+' means done. */
	public static String[] checklist = new String[0];

	private StoryClient() {
	}

	public static void register() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Mythica.id("story"), StoryHud::extract);

		ClientPlayNetworking.registerGlobalReceiver(StorySync.TYPE, (payload, context) -> {
			StoryBeat newBeat = StoryBeat.byIndex(payload.beat());
			if (newBeat != beat && !newBeat.objective.isEmpty()) {
				objectiveChangedAt = ticks;
				if (beat != StoryBeat.NOT_STARTED) {
					context.client().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), 1.2f, 0.5f));
				}
			}
			beat = newBeat;
			checklist = payload.checklist().isEmpty() ? new String[0] : payload.checklist().split(";");
		});
		ClientPlayNetworking.registerGlobalReceiver(TitleCard.TYPE, (payload, context) -> {
			cardTitle = payload.title();
			cardSubtitle = payload.subtitle();
			cardStartedAt = ticks;
			var sounds = context.client().getSoundManager();
			sounds.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), 0.8f, 0.7f));
			sounds.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.0f, 0.6f));
		});
		ClientPlayNetworking.registerGlobalReceiver(com.mythica.network.MythicaPayloads.Credits.TYPE,
				(payload, context) -> context.client().gui.setScreen(new CreditsScreen()));
		ClientPlayNetworking.registerGlobalReceiver(Dialogue.TYPE, (payload, context) -> {
			if (dialogue != null) finishDialogue();
			dialogue = new ActiveDialogue(payload.id(), payload.blocking(), payload.lines());
		});

		ClientTickEvents.END_CLIENT_TICK.register(StoryClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			beat = StoryBeat.NOT_STARTED;
			cardTitle = null;
			dialogue = null;
		});
	}

	private static void tick(Minecraft client) {
		ticks++;
		if (cardTitle != null && ticks - cardStartedAt > CARD_TICKS) cardTitle = null;

		ActiveDialogue d = dialogue;
		if (d == null) return;
		if (client.player == null) {
			dialogue = null;
			return;
		}
		boolean clickable = d.blocking && !hideDialogue;
		if (clickable && client.gui.screen() == null) {
			client.gui.setScreen(new DialogueScreen());
		}
		if (!(client.gui.screen() instanceof DialogueScreen) && clickable) {
			// Some other screen (inventory, pause...) is open: wait until it closes.
			return;
		}
		d.tick(!clickable);
		if (d.finished()) finishDialogue();
	}

	/** Tells the server the conversation is over and puts the dialogue box away. */
	static void finishDialogue() {
		ActiveDialogue d = dialogue;
		dialogue = null;
		if (d == null) return;
		ClientPlayNetworking.send(new DialogueDone(d.id));
		Minecraft client = Minecraft.getInstance();
		if (client.gui.screen() instanceof DialogueScreen) client.gui.setScreen(null);
	}

	public static StoryBeat beat() {
		return beat;
	}
}
