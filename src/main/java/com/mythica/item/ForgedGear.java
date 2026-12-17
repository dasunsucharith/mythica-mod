package com.mythica.item;

import java.util.Map;

import com.mythica.ModItems;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * The story's gear (Pip's Elf-Forged armour and Candy Cane Sword, Santa's Starlight armour) always
 * comes fully enchanted and never breaks, however you got it: from the story, crafted, from the
 * creative tab, or from an older version of the mod (those get upgraded in your pack).
 */
public final class ForgedGear {
	/** Bumped when the enchantments change, so gear from before gets topped up. */
	private static final int VERSION = 1;
	private static final String MARK = "mythica_forged";

	private static final Map<String, Object[]> SETS = Map.of(
			"helmet", new Object[] {Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1,
					Enchantments.RESPIRATION, 3, Enchantments.AQUA_AFFINITY, 1, Enchantments.THORNS, 3},
			"chest", new Object[] {Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1, Enchantments.THORNS, 3},
			"legs", new Object[] {Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1,
					Enchantments.SWIFT_SNEAK, 3, Enchantments.THORNS, 3},
			"boots", new Object[] {Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1,
					Enchantments.FEATHER_FALLING, 4, Enchantments.DEPTH_STRIDER, 3, Enchantments.SOUL_SPEED, 3, Enchantments.THORNS, 3},
			"sword", new Object[] {Enchantments.SHARPNESS, 5, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1,
					Enchantments.LOOTING, 3, Enchantments.FIRE_ASPECT, 2, Enchantments.KNOCKBACK, 2, Enchantments.SWEEPING_EDGE, 3});

	private ForgedGear() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 40 != 13) return;
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				Inventory inv = player.getInventory();
				for (int i = 0; i < inv.getContainerSize(); i++) forge(inv.getItem(i), server.registryAccess());
			}
		});
	}

	private static String kind(Item item) {
		if (item == ModItems.ELF_HAT || item == ModItems.STARLIGHT_HELMET) return "helmet";
		if (item == ModItems.ELF_TUNIC || item == ModItems.STARLIGHT_CHESTPLATE) return "chest";
		if (item == ModItems.ELF_LEGGINGS || item == ModItems.STARLIGHT_LEGGINGS) return "legs";
		if (item == ModItems.ELF_BOOTS || item == ModItems.STARLIGHT_BOOTS) return "boots";
		if (item == ModItems.CANDY_CANE_SWORD) return "sword";
		return null;
	}

	/** Story gear: goblins can't snatch it. */
	public static boolean is(ItemStack stack) {
		return !stack.isEmpty() && kind(stack.getItem()) != null;
	}

	/** Enchants (and makes unbreakable) a piece of story gear, if it isn't already. Returns the same stack. */
	public static ItemStack forge(ItemStack stack, HolderLookup.Provider registries) {
		if (!is(stack)) return stack;
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		CompoundTag tag = data == null ? new CompoundTag() : data.copyTag();
		if (tag.getIntOr(MARK, 0) >= VERSION) return stack;
		var lookup = registries.lookupOrThrow(Registries.ENCHANTMENT);
		Object[] set = SETS.get(kind(stack.getItem()));
		EnchantmentHelper.updateEnchantments(stack, e -> {
			for (int i = 0; i < set.length; i += 2) {
				@SuppressWarnings("unchecked")
				Holder<Enchantment> h = lookup.getOrThrow((ResourceKey<Enchantment>) set[i]);
				int level = (int) set[i + 1];
				if (e.getLevel(h) < level) e.set(h, level);
			}
		});
		stack.set(DataComponents.UNBREAKABLE, net.minecraft.util.Unit.INSTANCE);
		stack.setDamageValue(0);
		tag.putInt(MARK, VERSION);
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		return stack;
	}
}
