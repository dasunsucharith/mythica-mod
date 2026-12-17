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
	/** Pip's armor: stronger than netherite, always fully enchanted and unbreakable (see {@link com.mythica.item.ForgedGear}). Never freezes in powder snow,
	 * and the full set quickens your step on snow and ice (see {@link com.mythica.item.ElfGear}). */
	public static final net.minecraft.world.item.equipment.ArmorMaterial ELF_ARMOR = new net.minecraft.world.item.equipment.ArmorMaterial(
			40, elfDefense(), 18, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER, 4.0F, 0.15F,
			net.minecraft.tags.ItemTags.REPAIRS_IRON_ARMOR,
			ResourceKey.create(net.minecraft.world.item.equipment.EquipmentAssets.ROOT_ID, Mythica.id("elf")));
	public static final Item ELF_HAT = register("elf_hat", Item::new,
			new Item.Properties().humanoidArmor(ELF_ARMOR, net.minecraft.world.item.equipment.ArmorType.HELMET));
	public static final Item ELF_TUNIC = register("elf_tunic", Item::new,
			new Item.Properties().humanoidArmor(ELF_ARMOR, net.minecraft.world.item.equipment.ArmorType.CHESTPLATE));
	public static final Item ELF_LEGGINGS = register("elf_leggings", Item::new,
			new Item.Properties().humanoidArmor(ELF_ARMOR, net.minecraft.world.item.equipment.ArmorType.LEGGINGS));
	public static final Item ELF_BOOTS = register("elf_boots", Item::new,
			new Item.Properties().humanoidArmor(ELF_ARMOR, net.minecraft.world.item.equipment.ArmorType.BOOTS));
	/** Santa's gift at the end of the story: gold-and-white plate, tougher than netherite, always enchanted
	 * when he hands it over. The full set lets starlight mend you (see {@link com.mythica.item.StarlightGear}). */
	public static final net.minecraft.world.item.equipment.ArmorMaterial STARLIGHT_ARMOR = new net.minecraft.world.item.equipment.ArmorMaterial(
			50, starlightDefense(), 25, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_GOLD, 5.0F, 0.2F,
			net.minecraft.tags.ItemTags.REPAIRS_GOLD_ARMOR,
			ResourceKey.create(net.minecraft.world.item.equipment.EquipmentAssets.ROOT_ID, Mythica.id("starlight")));
	public static final Item STARLIGHT_HELMET = register("starlight_helmet", Item::new,
			new Item.Properties().humanoidArmor(STARLIGHT_ARMOR, net.minecraft.world.item.equipment.ArmorType.HELMET).rarity(net.minecraft.world.item.Rarity.EPIC).fireResistant());
	public static final Item STARLIGHT_CHESTPLATE = register("starlight_chestplate", Item::new,
			new Item.Properties().humanoidArmor(STARLIGHT_ARMOR, net.minecraft.world.item.equipment.ArmorType.CHESTPLATE).rarity(net.minecraft.world.item.Rarity.EPIC).fireResistant());
	public static final Item STARLIGHT_LEGGINGS = register("starlight_leggings", Item::new,
			new Item.Properties().humanoidArmor(STARLIGHT_ARMOR, net.minecraft.world.item.equipment.ArmorType.LEGGINGS).rarity(net.minecraft.world.item.Rarity.EPIC).fireResistant());
	public static final Item STARLIGHT_BOOTS = register("starlight_boots", Item::new,
			new Item.Properties().humanoidArmor(STARLIGHT_ARMOR, net.minecraft.world.item.equipment.ArmorType.BOOTS).rarity(net.minecraft.world.item.Rarity.EPIC).fireResistant());

	private static java.util.Map<net.minecraft.world.item.equipment.ArmorType, Integer> starlightDefense() {
		var map = new java.util.EnumMap<net.minecraft.world.item.equipment.ArmorType, Integer>(net.minecraft.world.item.equipment.ArmorType.class);
		map.put(net.minecraft.world.item.equipment.ArmorType.BOOTS, 5);
		map.put(net.minecraft.world.item.equipment.ArmorType.LEGGINGS, 8);
		map.put(net.minecraft.world.item.equipment.ArmorType.CHESTPLATE, 10);
		map.put(net.minecraft.world.item.equipment.ArmorType.HELMET, 5);
		map.put(net.minecraft.world.item.equipment.ArmorType.BODY, 12);
		return map;
	}

	/** Pip's sword: more damage than a netherite sword, fully enchanted, unbreakable, extra hurt for Krampus's minions. */
	public static final Item CANDY_CANE_SWORD = register("candy_cane_sword", com.mythica.item.CandyCaneSwordItem::new,
			new Item.Properties().sword(new net.minecraft.world.item.ToolMaterial(net.minecraft.tags.BlockTags.INCORRECT_FOR_NETHERITE_TOOL,
					2500, 9.0F, 5.0F, 18, net.minecraft.tags.ItemTags.IRON_TOOL_MATERIALS), 3.0F, -2.4F)
					.rarity(net.minecraft.world.item.Rarity.RARE));

	private static java.util.Map<net.minecraft.world.item.equipment.ArmorType, Integer> elfDefense() {
		var map = new java.util.EnumMap<net.minecraft.world.item.equipment.ArmorType, Integer>(net.minecraft.world.item.equipment.ArmorType.class);
		map.put(net.minecraft.world.item.equipment.ArmorType.BOOTS, 4);
		map.put(net.minecraft.world.item.equipment.ArmorType.LEGGINGS, 7);
		map.put(net.minecraft.world.item.equipment.ArmorType.CHESTPLATE, 9);
		map.put(net.minecraft.world.item.equipment.ArmorType.HELMET, 4);
		map.put(net.minecraft.world.item.equipment.ArmorType.BODY, 11);
		return map;
	}

	public static final Item SLEIGH_BELL = register("sleigh_bell", com.mythica.northpole.SleighBellItem::new,
			new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.UNCOMMON));
	public static final Item NORTH_POLE_LETTER = register("north_pole_letter", com.mythica.northpole.NorthPoleLetterItem::new,
			new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.RARE));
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

	public static final Item ELF_SPAWN_EGG = register("elf_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(ModEntities.ELF));
	public static final Item DEER_SPAWN_EGG = register("deer_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(ModEntities.DEER));

	public static final Item YETI_SPAWN_EGG = register("yeti_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(ModEntities.YETI));
	public static final Item NUTCRACKER_SPAWN_EGG = register("nutcracker_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(ModEntities.NUTCRACKER));
	public static final Item GOBLIN_CHIEF_SPAWN_EGG = register("goblin_chief_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(ModEntities.GOBLIN_CHIEF));
	public static final Item AURORA_WISP_SPAWN_EGG = register("aurora_wisp_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(ModEntities.AURORA_WISP));
	public static final Item SHADOW_CROW_SPAWN_EGG = register("shadow_crow_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(ModEntities.SHADOW_CROW));
	public static final Item KRAMPLING_SPAWN_EGG = register("krampling_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(ModEntities.KRAMPLING));
	public static final Item SANTA_SPAWN_EGG = register("santa_spawn_egg", SpawnEggItem::new,
			new Item.Properties().spawnEgg(ModEntities.SANTA));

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
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> {
			output.accept(SLEIGH_BELL);
			output.accept(NORTH_POLE_LETTER);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(output -> {
			output.accept(CANDY_CANE_SWORD);
			output.accept(ELF_HAT);
			output.accept(ELF_TUNIC);
			output.accept(ELF_LEGGINGS);
			output.accept(STARLIGHT_HELMET);
			output.accept(STARLIGHT_CHESTPLATE);
			output.accept(STARLIGHT_LEGGINGS);
			output.accept(STARLIGHT_BOOTS);
			output.accept(ELF_BOOTS);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(output -> {
			output.accept(KRAMPUS_SPAWN_EGG);
			output.accept(PUG_SPAWN_EGG);
			output.accept(PIP_SPAWN_EGG);
			output.accept(FROST_GOBLIN_SPAWN_EGG);
			output.accept(SNOW_FAIRY_SPAWN_EGG);
			output.accept(REINDEER_SPAWN_EGG);
			output.accept(DEER_SPAWN_EGG);
			output.accept(ELF_SPAWN_EGG);
			output.accept(YETI_SPAWN_EGG);
			output.accept(NUTCRACKER_SPAWN_EGG);
			output.accept(GOBLIN_CHIEF_SPAWN_EGG);
			output.accept(AURORA_WISP_SPAWN_EGG);
			output.accept(SHADOW_CROW_SPAWN_EGG);
			output.accept(KRAMPLING_SPAWN_EGG);
			output.accept(SANTA_SPAWN_EGG);
			output.accept(SHADOW_IMP_SPAWN_EGG);
		});
	}
}
