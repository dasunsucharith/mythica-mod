package com.mythica.northpole;

import com.mythica.Mythica;
import com.mythica.story.StoryDirector;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;

/**
 * A crumpled Letter from the North Pole, found in chests around the Overworld. Reading it
 * (right-click) plays Pip's plea for help and teaches the Sleigh Bell recipe, which needs the
 * letter itself.
 */
public class NorthPoleLetterItem extends Item {
	public static final ResourceKey<Recipe<?>> BELL_RECIPE = ResourceKey.create(Registries.RECIPE, Mythica.id("sleigh_bell"));

	public NorthPoleLetterItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer sp) {
			level.playSound(null, sp.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 1.0F);
			StoryDirector.say(sp, "north_pole_letter", false,
					"narrator", "The letter is crumpled and smells faintly of peppermint. Tiny snowflakes are drawn around the edges.",
					"pip", "To whoever finds this: HELP! My name is Pip, and I'm an elf from the North Pole.",
					"pip", "Something is very wrong up here. Shadows in the snow, goblins giggling in the dark... and it's nearly Christmas!",
					"pip", "If you're brave, build a frame of snow blocks, four wide and five tall, and ring a Sleigh Bell inside it.",
					"pip", "To make the bell: four gold ingots, four snowballs, and this very letter in the middle.",
					"pip", "If my map found you too: follow it to my waystation. It's a long walk, but I left everything you need in the chest there. Please hurry!");
			sp.awardRecipesByKey(List.of(BELL_RECIPE));
			sp.sendSystemMessage(Component.literal("✦ You learned how to make a Sleigh Bell. Check your recipe book!").withStyle(ChatFormatting.AQUA));
		}
		return InteractionResult.SUCCESS;
	}
}
