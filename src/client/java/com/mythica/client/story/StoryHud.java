package com.mythica.client.story;

import com.mythica.story.StoryBeat;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * Draws the story on the HUD: the objective tracker (top left), chapter title cards (middle
 * of the screen) and moving dialogue (bottom, above the hotbar). The click-through dialogue
 * box uses the same drawing code from {@link DialogueScreen}.
 */
public final class StoryHud {
	private static final int GOLD = 0xFFFFD54F;
	private static final int BOX_BG = 0xE80E1424;
	private static final int BOX_EDGE = 0xFFC9A227;

	private StoryHud() {
	}

	static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		float partial = delta.getGameTimeDeltaPartialTick(true);
		Font font = mc.font;
		int width = g.guiWidth();
		int height = g.guiHeight();

		if (!mc.gui.hud.isHidden() && !StoryClient.hideTracker) drawTracker(g, font, partial);
		drawTitleCard(g, font, width, height, partial);

		ActiveDialogue d = StoryClient.dialogue;
		if (d != null && !StoryClient.hideDialogue && !d.blocking) {
			drawDialogueBox(g, font, d, width, height, false);
		}
	}

	// ------------------------------------------------------------------ tracker

	private static void drawTracker(GuiGraphicsExtractor g, Font font, float partial) {
		StoryBeat beat = StoryClient.beat;
		if (beat == StoryBeat.NOT_STARTED || beat.objective.isEmpty()) return;

		float age = StoryClient.ticks - StoryClient.objectiveChangedAt + partial;
		Component header = Component.literal("✦ " + beat.chapter.label.toUpperCase()).withStyle(ChatFormatting.BOLD);
		Component objective = Component.literal("▸ " + beat.objective);
		String[] list = StoryClient.checklist;
		int w = Math.max(font.width(header), font.width(objective)) + 14;
		for (String item : list) w = Math.max(w, font.width("   ✔ " + item.substring(1)) + 14);
		int h = 28 + (list.length == 0 ? 0 : list.length * 10 + 2);
		// Slides in from the left when the objective changes.
		float slide = Mth.clamp(age / 10f, 0f, 1f);
		slide = 1f - (1f - slide) * (1f - slide);
		int x = 6 + Math.round((1f - slide) * -(w + 12));
		int y = 6;

		g.fill(x, y, x + w, y + h, 0x90000000);
		g.fill(x, y, x + 2, y + h, GOLD);
		// A new objective glows for a couple of seconds.
		int headerColor = GOLD;
		if (age < 50) {
			float pulse = 0.5f + 0.5f * Mth.sin(age * 0.45f);
			headerColor = lerpColor(GOLD, 0xFFFFFFFF, pulse * (1f - age / 50f));
		}
		g.text(font, header, x + 7, y + 5, headerColor);
		g.text(font, objective, x + 7, y + 16, 0xFFF2F2F2);
		for (int i = 0; i < list.length; i++) {
			boolean done = list[i].startsWith("+");
			Component line = Component.literal((done ? "   ✔ " : "   ☐ ") + list[i].substring(1));
			g.text(font, line, x + 7, y + 28 + i * 10, done ? 0xFF7CD67C : 0xFFBBBBBB);
		}
	}

	// ------------------------------------------------------------------ title card

	private static void drawTitleCard(GuiGraphicsExtractor g, Font font, int width, int height, float partial) {
		String title = StoryClient.cardTitle;
		if (title == null) return;
		float t = StoryClient.ticks - StoryClient.cardStartedAt + partial;
		float total = StoryClient.CARD_TICKS;
		float alpha = t < 15 ? t / 15f : t > total - 25 ? (total - t) / 25f : 1f;
		alpha = Mth.clamp(alpha, 0f, 1f);
		if (alpha < 0.03f) return;

		int cy = height / 2 - 30;
		int band = Math.round(alpha * 0xA0) << 24;
		g.fillGradient(0, cy - 34, width, cy, 0x00000000, band);
		g.fillGradient(0, cy, width, cy + 40, band, 0x00000000);

		float rise = (1f - Mth.clamp(t / 20f, 0f, 1f)) * 8f;
		int a = Math.round(alpha * 255) << 24;
		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(width / 2f, cy - 22 + rise);
		pose.scale(3.0f, 3.0f);
		g.centeredText(font, Component.literal(title).withStyle(ChatFormatting.BOLD), 0, 0, a | (GOLD & 0xFFFFFF));
		pose.popMatrix();

		String subtitle = StoryClient.cardSubtitle;
		if (!subtitle.isEmpty()) {
			pose.pushMatrix();
			pose.translate(width / 2f, cy + 12 + rise * 0.5f);
			pose.scale(1.6f, 1.6f);
			g.centeredText(font, Component.literal("❄  " + subtitle + "  ❄"), 0, 0, a | 0xF4F4F4);
			pose.popMatrix();
		}
		int lineW = Math.round(110 * Mth.clamp(t / 25f, 0f, 1f));
		g.fill(width / 2 - lineW, cy + 6, width / 2 + lineW, cy + 7, a | (GOLD & 0xFFFFFF));
	}

	// ------------------------------------------------------------------ dialogue box

	/**
	 * The dialogue box: portrait on the left, name, then the line typing out. {@code clickable}
	 * boxes sit at the very bottom with a blinking "continue" arrow; moving dialogue sits above
	 * the hotbar.
	 */
	static void drawDialogueBox(GuiGraphicsExtractor g, Font font, ActiveDialogue d, int width, int height, boolean clickable) {
		if (d.finished()) return;
		Speaker speaker = d.speaker();
		int boxW = Math.min(380, width - 20);
		int boxH = 62;
		int x = (width - boxW) / 2;
		int y = height - boxH - (clickable ? 10 : 56);

		g.fill(x, y, x + boxW, y + boxH, BOX_BG);
		g.outline(x, y, boxW, boxH, BOX_EDGE);
		g.fill(x + 2, y + 2, x + boxW - 2, y + 3, 0x40FFFFFF);

		int textX = x + 9;
		if (speaker.portrait != null) {
			int px = x + 7;
			int py = y + 7;
			g.fill(px - 1, py - 1, px + 49, py + 49, 0xFF2A3550);
			g.blit(RenderPipelines.GUI_TEXTURED, speaker.portrait, px, py, 0f, 0f, 48, 48, 64, 64, 64, 64);
			g.outline(px - 2, py - 2, 52, 52, BOX_EDGE);
			textX = x + 64;
		}

		String name = speaker == Speaker.PLAYER ? Minecraft.getInstance().player.getName().getString() : speaker.name;
		int textY = y + 8;
		if (!name.isEmpty()) {
			g.text(font, Component.literal(name).withStyle(ChatFormatting.BOLD), textX, textY, speaker.color);
			textY += 12;
		} else {
			textY += 4;
		}

		String text = d.text();
		int wrapW = x + boxW - 10 - textX;
		int shown = d.shownChars();
		boolean narrator = speaker == Speaker.NARRATOR;
		for (int[] range : wrap(font, text, wrapW)) {
			if (range[0] >= shown) break;
			String part = text.substring(range[0], Math.min(range[1], shown));
			Component line = narrator ? Component.literal(part).withStyle(ChatFormatting.ITALIC) : Component.literal(part);
			g.text(font, line, textX, textY, narrator ? 0xFFB8B8C8 : 0xFFF4F4F4);
			textY += 10;
		}

		if (clickable && d.lineComplete() && (StoryClient.ticks / 8) % 2 == 0) {
			g.text(font, Component.literal(d.isLastLine() ? "✔" : "▼"), x + boxW - 12, y + boxH - 11, GOLD);
		}
	}

	/** Word-wraps {@code text} to {@code maxWidth}; returns [start, end) ranges into the text. */
	private static List<int[]> wrap(Font font, String text, int maxWidth) {
		List<int[]> lines = new ArrayList<>();
		int start = 0;
		while (start < text.length()) {
			int end = start;
			int lastSpace = -1;
			while (end < text.length() && font.width(text.substring(start, end + 1)) <= maxWidth) {
				if (text.charAt(end) == ' ') lastSpace = end;
				end++;
			}
			if (end < text.length() && lastSpace > start) end = lastSpace;
			if (end == start) end = start + 1;
			lines.add(new int[] {start, end});
			start = end;
			while (start < text.length() && text.charAt(start) == ' ') start++;
		}
		return lines;
	}

	private static int lerpColor(int a, int b, float f) {
		int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
		int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
		return 0xFF000000 | (Math.round(ar + (br - ar) * f) << 16) | (Math.round(ag + (bg - ag) * f) << 8) | Math.round(ab + (bb - ab) * f);
	}
}
