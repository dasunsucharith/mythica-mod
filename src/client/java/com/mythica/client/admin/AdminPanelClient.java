package com.mythica.client.admin;

import com.mojang.blaze3d.platform.InputConstants;
import com.mythica.Mythica;
import com.mythica.christmas.Christmas;
import com.mythica.network.MythicaPayloads.ChristmasSync;
import com.mythica.network.MythicaPayloads.PanelRequest;
import com.mythica.network.MythicaPayloads.PanelState;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.KeyMapping;

/** K opens the admin panel; the server answers with the current state, then the screen opens. */
public final class AdminPanelClient {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Mythica.id("mythica"));

	private AdminPanelClient() {
	}

	public static void register() {
		KeyMapping openPanel = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.mythica.admin_panel", InputConstants.KEY_K, CATEGORY));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (openPanel.consumeClick()) {
				if (client.player != null && client.gui.screen() == null) {
					ClientPlayNetworking.send(new PanelRequest(false));
				}
			}
		});

		ClientPlayNetworking.registerGlobalReceiver(PanelState.TYPE, (payload, context) -> {
			var client = context.client();
			if (client.gui.screen() instanceof AdminPanelScreen screen) {
				screen.update(payload);
			} else if (payload.open() && client.gui.screen() == null) {
				client.gui.setScreen(new AdminPanelScreen(payload));
			}
		});

		ClientPlayNetworking.registerGlobalReceiver(ChristmasSync.TYPE,
				(payload, context) -> Christmas.setActive(payload.active()));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> Christmas.setActive(false));
	}
}
