package com.mythica;

import com.mythica.block.ModBlocks;
import com.mythica.entity.ModEntities;
import com.mythica.admin.AdminPanelServer;
import com.mythica.network.MythicaPayloads;
import com.mythica.sound.ModSounds;
import com.mythica.story.Prologue;
import com.mythica.story.StoryDirector;

import net.fabricmc.api.ModInitializer;

import net.minecraft.resources.Identifier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Mythica implements ModInitializer {
	public static final String MOD_ID = "mythica";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ModSounds.register();
		ModEntities.register();
		com.mythica.northpole.NorthPole.register();
		com.mythica.northpole.NorthPoleLoot.register();
		com.mythica.item.ElfGear.register();
		com.mythica.item.StarlightGear.register();
		com.mythica.northpole.Waystation.register();
		com.mythica.northpole.PipsMap.register();
		com.mythica.item.ForgedGear.register();
		com.mythica.northpole.worldgen.NorthPoleFeatures.register();
		ModBlocks.register();
		ModItems.register();
		MythicaPayloads.register();
		com.mythica.northpole.PipsMap.registerNetworking();
		AdminPanelServer.register();
		StoryDirector.register();
		com.mythica.story.DialogueStage.register();
		Prologue.register();
		com.mythica.story.Chapter1.register();
		com.mythica.story.Chapter2.register();
		com.mythica.story.Chapter3.register();
		com.mythica.story.Chapter4.register();
		com.mythica.story.Finale.register();
		com.mythica.story.FinaleBoss.register();
		com.mythica.story.FinaleEnding.register();
		com.mythica.story.SantaRescue.register();
		com.mythica.story.StoryWorld.init();
		LOGGER.info("Mythica loaded");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
