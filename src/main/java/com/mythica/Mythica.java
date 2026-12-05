package com.mythica;

import com.mythica.entity.ModEntities;
import com.mythica.winter.WinterWeather;

import net.fabricmc.api.ModInitializer;

import net.minecraft.resources.Identifier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Mythica implements ModInitializer {
	public static final String MOD_ID = "mythica";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ModEntities.register();
		ModItems.register();
		WinterWeather.register();
		LOGGER.info("Mythica loaded");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
