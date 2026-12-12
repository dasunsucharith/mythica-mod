package com.mythica.northpole;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.mythica.christmas.MythicaWorldData;
import com.mythica.mixin.MapItemSavedDataAccess;
import com.mythica.story.Chapter4;
import com.mythica.story.StoryBeat;
import com.mythica.story.StoryData;
import com.mythica.story.StoryDirector;

import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/**
 * Pip's Map: one map that does it all. It shows whichever world you're standing in (the
 * Overworld or the North Pole) with every place the adventure knows about marked and named:
 * Pip's Waystation and your portals in the Overworld; the Advent Calendar, Santa's sleigh, the
 * Frozen Cave, the Frozen Peak, Tinsel Hollow, Krampus's fortress and the portal home at the North
 * Pole. Where you're meant to go next gets a red X. It zooms out by itself as more places turn
 * up, and you never lose it: it stays with you when you die.
 */
public final class PipsMap {
	public static final String NAME = "Pip's Map";
	private static final String MARK = "mythica_pip_map";
	/** Put on a player once they've had Pip's Map (so it comes back after death). */
	public static final String HAS_TAG = "mythica_has_pip_map";
	private static final String PREFIX = "mythica_";

	/** What's on each map right now (map id -> signature), so markers are only redrawn when they change. */
	private static final Map<Integer, String> drawn = new HashMap<>();

	private record Marker(String id, BlockPos pos, Holder<MapDecorationType> type, String name) {
	}

	private PipsMap() {
	}

	public static boolean is(ItemStack stack) {
		if (!stack.is(Items.FILLED_MAP)) return false;
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data != null && data.copyTag().getBooleanOr(MARK, false)) return true;
		// the v1.2.0 waystation map
		Component name = stack.get(DataComponents.CUSTOM_NAME);
		return name != null && name.getString().equals(NAME);
	}

	/** A new Pip's Map, showing the given world. */
	public static ItemStack create(MinecraftServer server, ResourceKey<Level> dimension) {
		ItemStack map = new ItemStack(Items.FILLED_MAP);
		CompoundTag tag = new CompoundTag();
		tag.putBoolean(MARK, true);
		map.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		map.set(DataComponents.CUSTOM_NAME, Component.literal(NAME).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GOLD)));
		List<Component> lore = new ArrayList<>();
		lore.add(Component.literal("\"I'll mark everything on it for you!\" - Pip").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		lore.add(Component.literal("Shows the world you're in. Red X: where to go next.").withStyle(ChatFormatting.AQUA));
		BlockPos way = MythicaWorldData.get(server).waystation();
		if (way != null) lore.add(Component.literal("Pip's Waystation: X " + way.getX() + ", Z " + way.getZ()).withStyle(ChatFormatting.DARK_AQUA));
		map.set(DataComponents.LORE, new ItemLore(lore));
		MapId id = mapFor(server, dimension);
		if (id != null) map.set(DataComponents.MAP_ID, id);
		return map;
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 != 7) return;
			for (ServerLevel level : new ServerLevel[] {server.overworld(), server.getLevel(NorthPole.LEVEL)}) {
				if (level != null) refresh(server, level);
			}
			for (ServerPlayer player : server.getPlayerList().getPlayers()) tickPlayer(server, player);
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			boolean had = oldPlayer.entityTags().contains(HAS_TAG) || newPlayer.entityTags().contains(HAS_TAG);
			if (!had) return;
			newPlayer.addTag(HAS_TAG);
			if (!holds(newPlayer)) newPlayer.getInventory().add(create(newPlayer.level().getServer(), newPlayer.level().dimension()));
		});
	}

	/** As a player dies: Pip's Map doesn't go in the gravestone (it comes back when they respawn). */
	public static void takeOnDeath(ServerPlayer player) {
		Inventory inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			if (is(inv.getItem(i))) {
				inv.setItem(i, ItemStack.EMPTY);
				player.addTag(HAS_TAG);
			}
		}
	}

	private static boolean holds(ServerPlayer player) {
		Inventory inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) if (is(inv.getItem(i))) return true;
		return false;
	}

	private static void tickPlayer(MinecraftServer server, ServerPlayer player) {
		MapId id = mapFor(server, player.level().dimension());
		boolean found = false;
		Inventory inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			if (!is(stack)) continue;
			found = true;
			// it always shows the world you're in
			if (id != null && !id.equals(stack.get(DataComponents.MAP_ID))) stack.set(DataComponents.MAP_ID, id);
			if (stack.has(DataComponents.MAP_DECORATIONS)) stack.remove(DataComponents.MAP_DECORATIONS);
			CustomData data = stack.get(DataComponents.CUSTOM_DATA);
			if (data == null || !data.copyTag().getBooleanOr(MARK, false)) {
				CompoundTag tag = new CompoundTag();
				tag.putBoolean(MARK, true);
				stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
			}
		}
		if (found) {
			player.addTag(HAS_TAG);
			return;
		}
		// the story's hero gets one from Pip when they meet (if the welcome gift didn't bring one)
		if (player.entityTags().contains(HAS_TAG)) return;
		StoryBeat beat = StoryDirector.beat(server);
		if (beat.ordinal() <= StoryBeat.MEET_PIP.ordinal() || StoryDirector.isComplete(server)) return;
		if (!player.getUUID().equals(StoryData.get(server).hero())) return;
		player.addTag(HAS_TAG);
		player.getInventory().add(create(server, player.level().dimension()));
		player.sendSystemMessage(Component.literal("✦ Pip gives you a map: \"I'll mark every place we need to go on it, big-folk!\"")
				.withStyle(ChatFormatting.GOLD));
	}

	// ------------------------------------------------------------------ the markers

	private static List<Marker> markers(MinecraftServer server, ServerLevel level) {
		List<Marker> list = new ArrayList<>();
		StoryData data = StoryData.get(server);
		StoryBeat beat = StoryDirector.beat(server);
		boolean story = beat != StoryBeat.NOT_STARTED && !StoryDirector.isComplete(server);
		List<BlockPos> portals = NorthPolePortals.portals(server, level.dimension());
		for (int i = 0; i < portals.size(); i++) {
			list.add(new Marker("portal" + i, portals.get(i), MapDecorationTypes.PURPLE_BANNER,
					NorthPole.is(level) ? "Portal Home" : "North Pole Portal"));
		}
		if (!NorthPole.is(level)) {
			BlockPos way = MythicaWorldData.get(server).waystation();
			if (way != null) {
				// the place to head for until you've built a portal
				boolean next = portals.isEmpty();
				list.add(new Marker("waystation", way, next ? MapDecorationTypes.RED_X : MapDecorationTypes.ABANDONED_CAMP, "Pip's Waystation"));
			}
			return list;
		}
		if (StoryDirector.world(server) != level) return list;
		String goal = story ? goal(beat) : null;
		place(list, data, "calendar", MapDecorationTypes.GREEN_BANNER, "Advent Calendar", goal);
		place(list, data, "crash", MapDecorationTypes.RED_BANNER, "Santa's Sleigh", goal);
		place(list, data, "cave", MapDecorationTypes.MINESHAFT, "Frozen Cave", goal);
		place(list, data, "peak", MapDecorationTypes.WHITE_BANNER, "Frozen Peak", goal);
		place(list, data, "hollow", MapDecorationTypes.SNOWY_VILLAGE, "Tinsel Hollow", goal);
		place(list, data, "fortress", MapDecorationTypes.WOODLAND_MANSION, "Krampus's Fortress", goal);
		if (beat == StoryBeat.SLEIGH_HERD) {
			for (int k = 0; k < 4; k++) {
				BlockPos spot = data.location("herd" + k);
				if (spot != null && Chapter4.herdSpotOpen(server, k)) list.add(new Marker("herd" + k, spot, MapDecorationTypes.RED_X, "Lost reindeer"));
			}
		}
		return list;
	}

	private static void place(List<Marker> list, StoryData data, String key, Holder<MapDecorationType> type, String name, @Nullable String goal) {
		BlockPos pos = data.location(key);
		if (pos == null) return;
		list.add(new Marker(key, pos, key.equals(goal) ? MapDecorationTypes.RED_X : type, name));
	}

	/** Which of the story's places the current objective is at. */
	private static @Nullable String goal(StoryBeat beat) {
		return switch (beat) {
			case CRASH, FOLLOW_CHICO, MEET_PIP, SLEIGH_BOARD -> "crash";
			case CAVE_SCENT, CAVE_EXPLORE, CAVE_BELLS, CAVE_THIEF, CAVE_ESCAPE -> "cave";
			case RETURN_FRAGMENT, PEAK_RETURN, HOLLOW_RETURN -> "calendar";
			case PEAK_SCENT, PEAK_CLIMB, PEAK_YETI, PEAK_CUB -> "peak";
			case HOLLOW_JOURNEY, HOLLOW_PREP, HOLLOW_SIEGE, HOLLOW_CHIEF, STAR_FLIGHT, STAR_LIGHTING, CELEBRATION -> "hollow";
			case SLEIGH_FLIGHT, SLEIGH_AURORA, SLEIGH_CRASH, FORTRESS_ENTER, FORTRESS_BARRACKS, FORTRESS_CAGES, FORTRESS_CLIMB,
					KRAMPUS_BELL, KRAMPUS_SACK, KRAMPUS_CROWN, KRAMPUS_DEFEATED, SANTA_RESCUE, SANTA_ESCAPE -> "fortress";
			default -> null;
		};
	}

	// ------------------------------------------------------------------ the map itself

	private static @Nullable MapId mapFor(MinecraftServer server, ResourceKey<Level> dimension) {
		Integer id = MythicaWorldData.get(server).pipMap(dimension.identifier().toString());
		return id == null ? null : new MapId(id);
	}

	/** Makes sure this world's map exists and fits every marker (zooming out if not), then draws them. */
	private static void refresh(MinecraftServer server, ServerLevel level) {
		List<Marker> markers = markers(server, level);
		MythicaWorldData world = MythicaWorldData.get(server);
		String dim = level.dimension().identifier().toString();
		MapId id = mapFor(server, level.dimension());
		MapItemSavedData data = id == null ? null : server.overworld().getMapData(id);
		if (data == null && markers.isEmpty() && !anyoneHolds(server, level)) return;
		int[] want = data != null && fits(data.centerX, data.centerZ, data.scale, markers) ? null : choose(level, markers);
		if (want != null && (data == null || data.scale != want[0] || data.centerX != want[1] || data.centerZ != want[2])) {
			id = fresh(server, level, want);
			world.setPipMap(dim, id.id());
			data = server.overworld().getMapData(id);
			drawn.remove(id.id());
			if (data == null) return;
		}
		StringBuilder sig = new StringBuilder();
		for (Marker m : markers) sig.append(m.id).append(m.pos.getX()).append(',').append(m.pos.getZ()).append(m.type.getRegisteredName()).append(';');
		String s = sig.toString();
		if (s.equals(drawn.get(id.id()))) return;
		drawn.put(id.id(), s);
		MapItemSavedDataAccess access = (MapItemSavedDataAccess) data;
		for (String key : new ArrayList<>(access.mythica$decorations().keySet())) {
			if (key.startsWith(PREFIX)) access.mythica$removeDecoration(key);
		}
		for (Marker m : markers) {
			access.mythica$addDecoration(m.type, level, PREFIX + m.id, m.pos.getX() + 0.5, m.pos.getZ() + 0.5, 180.0, Component.literal(m.name));
		}
	}

	private static boolean anyoneHolds(MinecraftServer server, ServerLevel level) {
		for (ServerPlayer p : level.players()) if (holds(p)) return true;
		return false;
	}

	private static boolean fits(int cx, int cz, int scale, List<Marker> markers) {
		int half = 64 << scale, margin = 6 << scale;
		for (Marker m : markers) {
			if (Math.abs(m.pos.getX() - cx) > half - margin || Math.abs(m.pos.getZ() - cz) > half - margin) return false;
		}
		return true;
	}

	/**
	 * Where the map should be: as zoomed-in as it can be while fitting every marker ({scale,
	 * centreX, centreZ}). If they can't all fit, it centres on where you're meant to go.
	 */
	private static int[] choose(ServerLevel level, List<Marker> markers) {
		int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
		for (Marker m : markers) {
			minX = Math.min(minX, m.pos.getX());
			maxX = Math.max(maxX, m.pos.getX());
			minZ = Math.min(minZ, m.pos.getZ());
			maxZ = Math.max(maxZ, m.pos.getZ());
		}
		if (markers.isEmpty()) {
			BlockPos at = level.players().isEmpty() ? BlockPos.ZERO : level.players().getFirst().blockPosition();
			minX = maxX = at.getX();
			minZ = maxZ = at.getZ();
		}
		double x = (minX + maxX) / 2.0, z = (minZ + maxZ) / 2.0;
		for (int sc = 1; sc <= 4; sc++) {
			int[] c = grid(x, z, sc);
			if (fits(c[1], c[2], sc, markers)) return c;
		}
		// too spread out: centre on what matters most (where to go next, then a portal, then the waystation)
		for (String first : new String[] {"!x", "portal", "waystation"}) {
			for (Marker m : markers) {
				if (first.equals("!x") ? m.type == MapDecorationTypes.RED_X : m.id.startsWith(first)) return grid(m.pos.getX(), m.pos.getZ(), 4);
			}
		}
		return grid(x, z, 4);
	}

	/** Maps line up on a grid, like vanilla's. */
	private static int[] grid(double x, double z, int scale) {
		int size = 128 << scale;
		return new int[] {scale, Mth.floor((x + 64.0) / size) * size + size / 2 - 64, Mth.floor((z + 64.0) / size) * size + size / 2 - 64};
	}

	/** A new map with the biomes already drawn in. */
	private static MapId fresh(MinecraftServer server, ServerLevel level, int[] want) {
		MapId id = server.overworld().getFreeMapId();
		server.overworld().setMapData(id, MapItemSavedData.createFresh(want[1], want[2], (byte) want[0], true, true, level.dimension()));
		ItemStack temp = new ItemStack(Items.FILLED_MAP);
		temp.set(DataComponents.MAP_ID, id);
		MapItem.renderBiomePreviewMap(level, temp);
		return id;
	}
}
