package com.mythica.client.story;

import java.util.ArrayList;
import java.util.List;

import com.mythica.Mythica;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.Person;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * The end credits: the cast rolls up a dark screen over the snowy world. Escape (or the end of
 * the roll) closes it.
 */
public class CreditsScreen extends Screen {
	private static final int GOLD = 0xFFE8B84A;
	private static final float SPEED = 0.55f;
	private final List<Component> lines = new ArrayList<>();
	private final List<Float> scales = new ArrayList<>();
	private float scroll;

	public CreditsScreen() {
		super(Component.literal("Credits"));
		big("MYTHICA");
		line(Component.literal("A North Pole Christmas Adventure").withStyle(ChatFormatting.ITALIC));
		gap(3);
		heading("Made by");
		String authors = FabricLoader.getInstance().getModContainer(Mythica.MOD_ID)
				.map(m -> String.join(", ", m.getMetadata().getAuthors().stream().map(Person::getName).toList()))
				.orElse("");
		if (!authors.isEmpty()) line(Component.literal(authors));
		gap(3);
		heading("Starring");
		cast("Pip", "the bravest little elf");
		cast("Chico", "the goodest pug, and tunnel expert");
		cast("Grandpa Tinker", "toymaker");
		cast("Juniper", "and the reindeer: Flurry, Bramble, Nova, Pepper and Sleet");
		cast("Mayor Clementine", "of Tinsel Hollow");
		cast("Holly", "baker");
		cast("Wick", "lamplighter");
		cast("Bolt", "mechanic");
		cast("Sprig, Nutmeg and Button", "who were never scared. Not even a bit.");
		cast("The Nutcracker", "on loan from Grandpa's workshop");
		gap(2);
		heading("And");
		cast("Krampus", "as himself");
		cast("The Krampling", "as himself, smaller");
		gap(2);
		heading("With");
		line(Component.literal("Frost Goblins, Shadow Imps, Shadow Crows, Aurora Wisps,"));
		line(Component.literal("Yetis, Snow Fairies, the Goblin Chief, and a lot of snow"));
		gap(4);
		line(Component.literal("Thank you for playing!").withStyle(ChatFormatting.BOLD));
		gap(1);
		big("Merry Christmas!");
		gap(6);
	}

	private void big(String text) {
		this.lines.add(Component.literal(text).withStyle(ChatFormatting.BOLD));
		this.scales.add(2.5f);
	}

	private void heading(String text) {
		this.lines.add(Component.literal("❄ " + text + " ❄").withStyle(ChatFormatting.GOLD));
		this.scales.add(1.4f);
	}

	private void line(Component c) {
		this.lines.add(c);
		this.scales.add(1.0f);
	}

	private void cast(String who, String what) {
		this.lines.add(Component.literal(who).withStyle(ChatFormatting.WHITE)
				.append(Component.literal("  " + what).withStyle(ChatFormatting.GRAY)));
		this.scales.add(1.0f);
	}

	private void gap(int n) {
		for (int i = 0; i < n; i++) {
			this.lines.add(Component.empty());
			this.scales.add(1.0f);
		}
	}

	@Override
	public void tick() {
		this.scroll += SPEED * 2;
		if (this.scroll > this.height + this.totalHeight() + 20) this.onClose();
	}

	private int totalHeight() {
		int h = 0;
		for (float s : this.scales) h += Math.round(12 * s);
		return h;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isEscape()) {
			this.onClose();
			return true;
		}
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		g.fillGradient(0, 0, this.width, this.height, 0xD0050812, 0xE0000000);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		this.extractBackground(g, mouseX, mouseY, partialTick);
		float y = this.height + 10 - (this.scroll + partialTick * SPEED * 2);
		var pose = g.pose();
		for (int i = 0; i < this.lines.size(); i++) {
			float s = this.scales.get(i);
			int lh = Math.round(12 * s);
			if (y > -lh && y < this.height + lh) {
				// fade in at the bottom and out at the top
				float edge = Math.min(y, this.height - y) / 40f;
				int a = Math.round(Mth.clamp(edge, 0f, 1f) * 255);
				if (a > 4) {
					pose.pushMatrix();
					pose.translate(this.width / 2f, y);
					pose.scale(s, s);
					int color = s > 2 ? GOLD : 0xFFFFFF;
					g.centeredText(this.font, this.lines.get(i), 0, 0, (a << 24) | (color & 0xFFFFFF));
					pose.popMatrix();
				}
			}
			y += lh;
		}
		g.text(this.font, Component.literal("Esc to close").withStyle(ChatFormatting.DARK_GRAY), 6, this.height - 12, 0xFF666666);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
