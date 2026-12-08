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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.sounds.AmbientLeavesBlockSoundPlayer;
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

	// ------------------------------------------------------------------ North Pole trees and decor

	public static final Block FROSTED_PINE_LOG = register("frosted_pine_log", RotatedPillarBlock::new,
			Blocks.logProperties(MapColor.PODZOL, MapColor.COLOR_BROWN, SoundType.WOOD), true);
	public static final Block FROSTED_PINE_LEAVES = register("frosted_pine_leaves", ModBlocks::leaves,
			Blocks.leavesProperties(SoundType.GRASS).mapColor(MapColor.COLOR_GREEN), true);
	/** Pine needles strung with little lights. */
	public static final Block FROSTED_PINE_LIGHTS = register("frosted_pine_lights", ModBlocks::leaves,
			Blocks.leavesProperties(SoundType.GRASS).mapColor(MapColor.COLOR_GREEN).lightLevel(state -> 9), true);
	public static final Block CANDY_CANE_LOG = register("candy_cane_log", RotatedPillarBlock::new,
			Blocks.logProperties(MapColor.QUARTZ, MapColor.COLOR_RED, SoundType.WOOD), true);
	public static final Block PEPPERMINT_LEAVES = register("peppermint_leaves", ModBlocks::leaves,
			Blocks.leavesProperties(SoundType.GRASS).mapColor(MapColor.COLOR_PINK), true);
	/** The glacier tree's crown: glowing crystal instead of leaves. */
	public static final Block ICE_CRYSTAL = register("ice_crystal", ModBlocks::leaves,
			Blocks.leavesProperties(SoundType.AMETHYST).mapColor(MapColor.ICE).lightLevel(state -> 10), true);

	public static final Block RED_ORNAMENT = ornament("red_ornament", MapColor.COLOR_RED);
	public static final Block GOLD_ORNAMENT = ornament("gold_ornament", MapColor.GOLD);
	public static final Block BLUE_ORNAMENT = ornament("blue_ornament", MapColor.COLOR_BLUE);
	public static final Block SILVER_ORNAMENT = ornament("silver_ornament", MapColor.METAL);

	public static final Block CANDY_CANE = register("candy_cane", CandyCaneBlock::new, BlockBehaviour.Properties.of()
			.mapColor(MapColor.COLOR_RED)
			.strength(0.5F)
			.sound(SoundType.BONE_BLOCK)
			.noOcclusion()
			.pushReaction(PushReaction.POPPED), true);

	public static final Block FROST_FLOWER = register("frost_flower", FrostFlowerBlock::new, BlockBehaviour.Properties.of()
			.mapColor(MapColor.ICE)
			.noCollision()
			.instabreak()
			.sound(SoundType.GLASS)
			.lightLevel(state -> 6)
			.offsetType(BlockBehaviour.OffsetType.XZ)
			.pushReaction(PushReaction.POPPED), true);

	public static final Block GINGERBREAD_BLOCK = register("gingerbread_block", Block::new, BlockBehaviour.Properties.of()
			.mapColor(MapColor.TERRACOTTA_ORANGE)
			.strength(1.2F)
			.sound(SoundType.WOOD), true);

	public static final Block GINGERBREAD_BRICKS = register("gingerbread_bricks", Block::new, BlockBehaviour.Properties.of()
			.mapColor(MapColor.TERRACOTTA_ORANGE)
			.strength(1.5F)
			.sound(SoundType.WOOD), true);

	public static final Block ICING_BLOCK = register("icing_block", Block::new, BlockBehaviour.Properties.of()
			.mapColor(MapColor.SNOW)
			.strength(0.6F)
			.sound(SoundType.SNOW), true);

	public static final net.minecraft.world.level.block.entity.BlockEntityType<GravestoneBlockEntity> GRAVESTONE_ENTITY = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, Mythica.id("gravestone"),
			new net.minecraft.world.level.block.entity.BlockEntityType<>(GravestoneBlockEntity::new, java.util.Set.of(GRAVESTONE)));

	private ModBlocks() {
	}

	private static Block leaves(BlockBehaviour.Properties properties) {
		return new LeavesBlock(AmbientLeavesBlockSoundPlayer.noAmbientSound(), properties);
	}

	private static Block ornament(String name, MapColor color) {
		return register(name, OrnamentBlock::new, BlockBehaviour.Properties.of()
				.mapColor(color)
				.noCollision()
				.strength(0.3F)
				.sound(SoundType.GLASS)
				.lightLevel(state -> 10)
				.noOcclusion()
				.pushReaction(PushReaction.POPPED), true);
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
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.BUILDING_BLOCKS).register(output -> {
			output.accept(GINGERBREAD_BLOCK);
			output.accept(GINGERBREAD_BRICKS);
			output.accept(ICING_BLOCK);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS).register(output -> {
			for (Block b : new Block[] {FROSTED_PINE_LOG, FROSTED_PINE_LEAVES, FROSTED_PINE_LIGHTS, CANDY_CANE_LOG, PEPPERMINT_LEAVES,
					ICE_CRYSTAL, FROST_FLOWER, CANDY_CANE, RED_ORNAMENT, GOLD_ORNAMENT, BLUE_ORNAMENT, SILVER_ORNAMENT}) {
				output.accept(b);
			}
		});
	}
}
