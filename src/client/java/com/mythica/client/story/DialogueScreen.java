package com.mythica.client.story;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * A conversation the player clicks through: the dialogue box at the bottom of the screen,
 * the world still running behind it. Click, Space, Enter or E shows the rest of the line or
 * the next one; Escape skips the whole conversation.
 */
public class DialogueScreen extends Screen {
	public DialogueScreen() {
		super(Component.literal("Dialogue"));
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		advance();
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isEscape()) {
			ActiveDialogue d = StoryClient.dialogue;
			if (d != null) d.skip();
			StoryClient.finishDialogue();
			return true;
		}
		if (event.isConfirmation() || event.isSelection() || event.key() == InputConstants.KEY_SPACE
				|| event.key() == InputConstants.KEY_E) {
			advance();
			return true;
		}
		return false;
	}

	private static void advance() {
		ActiveDialogue d = StoryClient.dialogue;
		if (d == null) return;
		d.advance();
		if (d.finished()) StoryClient.finishDialogue();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		// No darkening or blur: the world stays visible behind the conversation.
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		ActiveDialogue d = StoryClient.dialogue;
		if (d == null) return;
		StoryHud.drawDialogueBox(g, this.font, d, this.width, this.height, true);
	}

	@Override
	public void tick() {
		if (StoryClient.dialogue == null) this.onClose();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean isInGameUi() {
		return true;
	}
}
