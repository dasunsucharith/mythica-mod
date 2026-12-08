package com.mythica.northpole;

import com.mythica.ModItems;

import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;

/**
 * Hides Letters from the North Pole in Overworld chests: often in igloos, sometimes in village
 * houses, now and then in dungeons, mineshafts, shipwrecks, outposts and temples.
 */
public final class NorthPoleLoot {
	private NorthPoleLoot() {
	}

	private static float chance(String path) {
		if (path.equals("chests/igloo_chest")) return 0.75F;
		if (path.startsWith("chests/village/")) return 0.12F;
		return switch (path) {
			case "chests/simple_dungeon", "chests/abandoned_mineshaft", "chests/shipwreck_supply", "chests/shipwreck_map",
					"chests/pillager_outpost", "chests/desert_pyramid", "chests/jungle_temple", "chests/woodland_mansion",
					"chests/ruined_portal", "chests/buried_treasure" -> 0.2F;
			default -> 0F;
		};
	}

	public static void register() {
		LootTableEvents.MODIFY.register((key, table, source, registries) -> {
			if (!source.isBuiltin() || !key.identifier().getNamespace().equals("minecraft")) return;
			float chance = chance(key.identifier().getPath());
			if (chance <= 0) return;
			table.withPool(LootPool.lootPool()
					.when(LootItemRandomChanceCondition.randomChance(chance))
					.add(LootItem.lootTableItem(ModItems.NORTH_POLE_LETTER)));
		});
	}
}
