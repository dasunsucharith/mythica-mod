package com.mythica;

import java.util.function.Function;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;

import com.mythica.entity.ModEntities;

/** All Mythica items. Add new ones here, plus a texture, model and name in resources. */
public final class ModItems {
	public static final Item EMBER_SHARD = register("ember_shard", Item::new, new Item.Properties());
	public static final Item STAR_FRAGMENT = register("star_fragment", com.mythica.item.StarFragmentItem::new,
			new Item.Properties().stacksTo(5).rarity(net.minecraft.world.item.Rarity.EPIC).fireResistant());
	public static final Item KRAMPUS_SPAWN_EGG = register("krampus_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(ModEntities.KRAMPUS));
	public static final Item PUG_SPAWN_EGG = register("pug_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(ModEntities.PUG));
	public static final Item PIP_SPAWN_EGG = register("pip_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(ModEntities.PIP));
	public static final Item FROST_GOBLIN_SPAWN_EGG = register("frost_goblin_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(ModEntities.FROST_GOBLIN));
	public static final Item SNOW_FAIRY_SPAWN_EGG = register("snow_fairy_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(ModEntities.SNOW_FAIRY));

	public static final Item REINDEER_SPAWN_EGG = register("reindeer_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(ModEntities.REINDEER));

	public static final Item SHADOW_IMP_SPAWN_EGG = register("shadow_imp_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(ModEntities.SHADOW_IMP));

	private ModItems() {
	}

	private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Mythica.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	/** Called from Mythica.onInitialize so the class loads and items get registered. */
	static void register() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(output -> {
			output.accept(EMBER_SHARD);
			output.accept(STAR_FRAGMENT);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(output -> {
			output.accept(KRAMPUS_SPAWN_EGG);
			output.accept(PUG_SPAWN_EGG);
			output.accept(PIP_SPAWN_EGG);
			output.accept(FROST_GOBLIN_SPAWN_EGG);
			output.accept(SNOW_FAIRY_SPAWN_EGG);
			output.accept(REINDEER_SPAWN_EGG);
			output.accept(SHADOW_IMP_SPAWN_EGG);
		});
	}
}
