package com.mythica.northpole;

import com.mojang.serialization.MapCodec;
import com.mythica.ModItems;
import com.mythica.Mythica;
import com.mythica.block.ModBlocks;
import com.mythica.block.PresentBlock;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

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
 * temples. New players also find one in a present left beside them. The first of these chests a player opens always has one (unless they already know
 * the Sleigh Bell recipe), so nobody hunts for an hour on stream.
 */
public final class NorthPoleLoot {
	/** Put on a player once the welcome gift (a present holding a letter) has been left near them. */
	public static final String GIFT_TAG = "mythica_letter_gift";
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

	/**
	 * Leaves a wrapped present beside each player soon after they first arrive in the Overworld. It
	 * holds their Letter from the North Pole (and a treat). Players who already know the Sleigh Bell
	 * recipe don't get one.
	 */
	private static void leaveGifts(MinecraftServer server) {
		// Not in the middle of the story adventure: that has its own presents and pacing.
		if (com.mythica.story.StoryDirector.beat(server) != com.mythica.story.StoryBeat.NOT_STARTED
				&& !com.mythica.story.StoryDirector.isComplete(server)) return;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.entityTags().contains(GIFT_TAG) || player.isSpectator() || player.tickCount < 100) continue;
			if (player.level().dimension() != Level.OVERWORLD) continue;
			if (player.getRecipeBook().contains(NorthPoleLetterItem.BELL_RECIPE) || player.entityTags().contains(GOT_LETTER_TAG)) {
				player.addTag(GIFT_TAG);
				continue;
			}
			BlockPos spot = giftSpot((ServerLevel) player.level(), player);
			if (spot == null) continue;     // try again in a moment
			ServerLevel level = (ServerLevel) player.level();
			level.setBlock(spot, ModBlocks.PRESENT.defaultBlockState()
					.setValue(PresentBlock.COLOR, level.getRandom().nextInt(4)).setValue(PresentBlock.LETTER, true), 3);
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, spot.getX() + 0.5, spot.getY() + 0.6, spot.getZ() + 0.5, 12, 0.4, 0.4, 0.4, 0);
			level.playSound(null, spot, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.8F, 1.4F);
			player.addTag(GIFT_TAG);
			player.sendSystemMessage(Component.literal("A present with your name on it has turned up nearby...")
					.withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
		}
	}

	/** Open ground 3 to 6 blocks from the player, near their height, with sky above. */
	private static BlockPos giftSpot(ServerLevel level, ServerPlayer player) {
		RandomSource r = level.getRandom();
		for (int i = 0; i < 24; i++) {
			double a = r.nextDouble() * Math.PI * 2, d = 3 + r.nextDouble() * 3;
			int x = Mth.floor(player.getX() + Math.cos(a) * d), z = Mth.floor(player.getZ() + Math.sin(a) * d);
			BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
			if (Math.abs(pos.getY() - player.getBlockY()) > 3) continue;
			BlockState here = level.getBlockState(pos);
			if (!(here.isAir() || here.canBeReplaced()) || !here.getFluidState().isEmpty()) continue;
			if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) continue;
			return pos;
		}
		return null;
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 40 == 0) leaveGifts(server);
		});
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
