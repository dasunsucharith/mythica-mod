package com.mythica.client;

import com.mythica.client.admin.AdminPanelClient;
import com.mythica.client.story.StoryClient;
import com.mythica.entity.ModEntities;

import net.fabricmc.api.ClientModInitializer;

import net.minecraft.client.renderer.entity.EntityRenderers;

public class MythicaClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		EntityRenderers.register(ModEntities.KRAMPUS, KrampusRenderer::new);
		EntityRenderers.register(ModEntities.PUG, PugRenderer::new);
		EntityRenderers.register(ModEntities.PIP, PipRenderer::new);
		EntityRenderers.register(ModEntities.FROST_GOBLIN, FrostGoblinRenderer::new);
		EntityRenderers.register(ModEntities.SNOW_FAIRY, SnowFairyRenderer::new);
		EntityRenderers.register(ModEntities.REINDEER, ReindeerRenderer::new);
		EntityRenderers.register(ModEntities.SHADOW_IMP, ShadowImpRenderer::new);
		EntityRenderers.register(ModEntities.SLEIGH, SleighRenderer::new);
		EntityRenderers.register(ModEntities.DEER, DeerRenderer::new);
		EntityRenderers.register(ModEntities.ELF, ElfRenderer::new);
		EntityRenderers.register(ModEntities.YETI, YetiRenderer::new);
		EntityRenderers.register(ModEntities.NUTCRACKER, NutcrackerRenderer::new);
		EntityRenderers.register(ModEntities.GOBLIN_CHIEF, GoblinChiefRenderer::new);
		EntityRenderers.register(ModEntities.AURORA_WISP, AuroraWispRenderer::new);
		EntityRenderers.register(ModEntities.SHADOW_CROW, ShadowCrowRenderer::new);
		EntityRenderers.register(ModEntities.KRAMPLING, KramplingRenderer::new);
		EntityRenderers.register(ModEntities.SANTA, SantaRenderer::new);
		com.mythica.client.music.MythicaMusic.register();
		EntityRenderers.register(ModEntities.SNOW_BOMB, ctx -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(ctx, 1.6F, false));
		EntityRenderers.register(ModEntities.YETI_BOULDER, ctx -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(ctx, 3.0F, false));
		AdminPanelClient.register();
		StoryClient.register();
	}
}
