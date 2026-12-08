package com.mythica.block;

import com.mythica.Mythica;

import java.util.function.Function;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Mythica's blocks (and their items). Textures and models come from art/blocks/make_blocks.py. */
public final class ModBlocks {
	public static final Block PAW_PRINT = register("paw_print", PawPrintBlock::new, BlockBehaviour.Properties.of()
			.mapColor(MapColor.GOLD)
			.noCollision()
			.instabreak()
			.replaceable()
			.noOcclusion()
			.lightLevel(state -> 5)
			.sound(SoundType.SNOW)
			.pushReaction(PushReaction.POPPED), false);

	public static final Block PRESENT = register("present", PresentBlock::new, BlockBehaviour.Properties.of()
			.mapColor(MapColor.COLOR_RED)
			.strength(0.3F)
			.sound(SoundType.WOOL)
			.noOcclusion()
			.pushReaction(PushReaction.POPPED), true);

	public static final Block ADVENT_CALENDAR = register("advent_calendar", AdventCalendarBlock::new, BlockBehaviour.Properties.of()
			.mapColor(MapColor.COLOR_RED)
			.strength(1.5F)
			.sound(SoundType.WOOD)
			.lightLevel(state -> 3 + state.getValue(AdventCalendarBlock.FRAGMENTS) * 2), true);

	/** The wrapped present (with air holes) that falls off the sleigh: Chico is inside. */
	public static final Block PUP_PRESENT = register("pup_present", PupPresentBlock::new, BlockBehaviour.Properties.of()
			.mapColor(MapColor.COLOR_GREEN)
			.strength(0.3F)
			.sound(SoundType.WOOL)
			.noOcclusion()
			.pushReaction(PushReaction.POPPED), true);

	/** Where a dead player's things wait for them. Can't be broken, only emptied. */
	public static final Block GRAVESTONE = register("gravestone", GravestoneBlock::new, BlockBehaviour.Properties.of()
			.mapColor(MapColor.STONE)
			.strength(-1.0F, 3600000.0F)
			.sound(SoundType.STONE)
			.noOcclusion()
			.noLootTable()
			.pushReaction(PushReaction.IMMOVEABLE), false);

	/** The shimmering doorway to the North Pole (made by ringing a Sleigh Bell inside a snow-block frame). */
	public static final Block NORTH_POLE_PORTAL = register("north_pole_portal", com.mythica.northpole.NorthPolePortalBlock::new,
			BlockBehaviour.Properties.of()
					.mapColor(MapColor.ICE)
					.noCollision()
					.strength(-1.0F)
					.sound(SoundType.GLASS)
					.lightLevel(state -> 11)
					.noLootTable()
					.pushReaction(PushReaction.IMMOVEABLE), false);

	public static final net.minecraft.world.level.block.entity.BlockEntityType<GravestoneBlockEntity> GRAVESTONE_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, Mythica.id("gravestone"),
			new net.minecraft.world.level.block.entity.BlockEntityType<>(GravestoneBlockEntity::new, java.util.Set.of(GRAVESTONE)));

	private ModBlocks() {
	}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory,
			BlockBehaviour.Properties properties, boolean withItem) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Mythica.id(name));
		Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
		if (withItem) {
			ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, Mythica.id(name));
			Item.Properties itemProps = new Item.Properties().setId(itemKey).useBlockDescriptionPrefix();
			if (name.equals("advent_calendar")) itemProps = itemProps.stacksTo(1).rarity(Rarity.EPIC);
			Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, itemProps));
		}
		return block;
	}

	public static void register() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(output -> {
			output.accept(ADVENT_CALENDAR);
			output.accept(PRESENT);
		});
	}
}
