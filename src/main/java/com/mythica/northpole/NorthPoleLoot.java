package com.mythica.northpole;

import com.mojang.serialization.MapCodec;
import com.mythica.ModItems;
import com.mythica.Mythica;

import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;

/**
 * Hides Letters from the North Pole in Overworld chests: often in igloos, sometimes in village
 * houses and abandoned camps, now and then in dungeons, mineshafts, shipwrecks, outposts and
 * temples. The first of these chests a player opens always has one (unless they already know
 * the Sleigh Bell recipe), so nobody hunts for an hour on stream.
 */
public final class NorthPoleLoot {
	/** Put on a player once they've been handed their guaranteed letter. */
	public static final String GOT_LETTER_TAG = "mythica_got_letter";

	private NorthPoleLoot() {
	}

	private static float chance(String path) {
		if (path.equals("chests/igloo_chest")) return 0.75F;
		if (path.startsWith("chests/village/")) return 0.12F;
		return switch (path) {
			case "chests/abandoned_camp_common_chest", "chests/abandoned_camp_secret_chest", "barrels/abandoned_camp_barrel" -> 0.15F;
			case "chests/simple_dungeon", "chests/abandoned_mineshaft", "chests/shipwreck_supply", "chests/shipwreck_map",
					"chests/pillager_outpost", "chests/desert_pyramid", "chests/jungle_temple", "chests/woodland_mansion",
					"chests/ruined_portal", "chests/buried_treasure" -> 0.2F;
			default -> 0F;
		};
	}

	/** True (once per player) for a player opening a chest who has never had a letter. */
	public record FirstLetter() implements LootItemCondition {
		public static final MapCodec<FirstLetter> MAP_CODEC = MapCodec.unit(new FirstLetter());

		@Override
		public MapCodec<FirstLetter> codec() {
			return MAP_CODEC;
		}

		@Override
		public boolean test(LootContext context) {
			if (!(context.getOptional(LootContextParams.THIS_ENTITY) instanceof ServerPlayer player)) return false;
			if (player.entityTags().contains(GOT_LETTER_TAG)) return false;
			player.addTag(GOT_LETTER_TAG);
			return !player.getRecipeBook().contains(NorthPoleLetterItem.BELL_RECIPE);
		}
	}

	public static void register() {
		Registry.register(BuiltInRegistries.LOOT_CONDITION_TYPE, Mythica.id("first_letter"), FirstLetter.MAP_CODEC);
		LootTableEvents.MODIFY.register((key, table, source, registries) -> {
			if (!source.isBuiltin() || !key.identifier().getNamespace().equals("minecraft")) return;
			float chance = chance(key.identifier().getPath());
			if (chance <= 0) return;
			// The guarantee is checked first so it's used up by the first chest either way.
			LootItemCondition.Builder first = FirstLetter::new;
			table.withPool(LootPool.lootPool()
					.when(first.or(LootItemRandomChanceCondition.randomChance(chance)))
					.add(LootItem.lootTableItem(ModItems.NORTH_POLE_LETTER)));
		});
	}
}
