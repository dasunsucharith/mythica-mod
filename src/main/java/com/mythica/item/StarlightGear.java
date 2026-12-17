package com.mythica.item;

import java.util.List;

import com.mythica.ModItems;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * Santa's Starlight armour. He hands it over already enchanted (see {@link #gift}); wearing all
 * four pieces, the light of the Star slowly mends you (Regeneration I), keeps the cold off, and
 * now and then a few sparkles drift off you.
 */
public final class StarlightGear {
	private StarlightGear() {
	}

	public static boolean fullSet(ServerPlayer player) {
		return player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.STARLIGHT_HELMET)
				&& player.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.STARLIGHT_CHESTPLATE)
				&& player.getItemBySlot(EquipmentSlot.LEGS).is(ModItems.STARLIGHT_LEGGINGS)
				&& player.getItemBySlot(EquipmentSlot.FEET).is(ModItems.STARLIGHT_BOOTS);
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 != 0) return;
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (!fullSet(player)) continue;
				player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0, true, false, true));
				player.setTicksFrozen(0);
				if (player.level() instanceof ServerLevel level && level.getRandom().nextInt(3) == 0) {
					level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.0, player.getZ(), 2, 0.3, 0.5, 0.3, 0.01);
				}
			}
		});
	}

	/** The four pieces as Santa gives them: name, lore and enchantments already on. */
	public static List<ItemStack> gift(HolderLookup.Provider registries) {
		HolderLookup.RegistryLookup<Enchantment> e = registries.lookupOrThrow(Registries.ENCHANTMENT);
		return java.util.stream.Stream.of(
				piece(e, ModItems.STARLIGHT_HELMET, Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1, Enchantments.RESPIRATION, 3, Enchantments.AQUA_AFFINITY, 1),
				piece(e, ModItems.STARLIGHT_CHESTPLATE, Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1, Enchantments.THORNS, 2),
				piece(e, ModItems.STARLIGHT_LEGGINGS, Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1, Enchantments.SWIFT_SNEAK, 3),
				piece(e, ModItems.STARLIGHT_BOOTS, Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1, Enchantments.FEATHER_FALLING, 4, Enchantments.DEPTH_STRIDER, 3))
				.map(s -> ForgedGear.forge(s, registries)).toList();
	}

	private static ItemStack piece(HolderLookup.RegistryLookup<Enchantment> lookup, Item item, Object... ench) {
		ItemStack stack = new ItemStack(item);
		for (int i = 0; i < ench.length; i += 2) {
			@SuppressWarnings("unchecked")
			ResourceKey<Enchantment> key = (ResourceKey<Enchantment>) ench[i];
			Holder<Enchantment> h = lookup.getOrThrow(key);
			stack.enchant(h, (int) ench[i + 1]);
		}
		stack.set(DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(
				Component.literal("A gift from Santa Claus").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC),
				Component.literal("Full set: the Star's light mends you").withStyle(ChatFormatting.AQUA))));
		return stack;
	}
}
