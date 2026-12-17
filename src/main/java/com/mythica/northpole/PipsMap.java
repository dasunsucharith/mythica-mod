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

	/** A marker. {@code type} null: not drawn (a player, only there so the map zooms out to include them). {@code fit}: the map makes room for it. */
	private record Marker(String id, BlockPos pos, @Nullable Holder<MapDecorationType> type, String name, boolean fit) {
		Marker(String id, BlockPos pos, Holder<MapDecorationType> type, String name) {
			this(id, pos, type, name, true);
		}
	}

	/** Seconds each player has been without their map (it flies back after a while). */
	private static final Map<java.util.UUID, Integer> missing = new HashMap<>();
	private static final int RETURN_AFTER = 15;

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
		return create(server, dimension, null);
	}

	/** {@code owner}: the copy is theirs (and the live one); null for an unclaimed map (claimed by whoever first carries it). */
	public static ItemStack create(MinecraftServer server, ResourceKey<Level> dimension, @Nullable ServerPlayer owner) {
		ItemStack map = new ItemStack(Items.FILLED_MAP);
		CompoundTag tag = new CompoundTag();
		tag.putBoolean(MARK, true);
		if (owner != null) {
			tag.putString("owner", owner.getUUID().toString());
			tag.putInt("copy", MythicaWorldData.get(server).mapCopy(owner.getUUID()));
		}
		map.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		map.set(DataComponents.CUSTOM_NAME, Component.literal(NAME).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GOLD)));
		List<Component> lore = new ArrayList<>();
		lore.add(Component.literal("\"I'll mark everything on it for you!\" - Pip").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		lore.add(Component.literal("Shows the world you're in. Red X: where to go next. Hold it to see the way.").withStyle(ChatFormatting.AQUA));
		lore.add(Component.literal("Hold right-click and scroll to zoom in and out.").withStyle(ChatFormatting.YELLOW));
		BlockPos way = MythicaWorldData.get(server).waystation();
		if (way != null) lore.add(Component.literal("Pip's Waystation: X " + way.getX() + ", Z " + way.getZ()).withStyle(ChatFormatting.DARK_AQUA));
		map.set(DataComponents.LORE, new ItemLore(lore));
		MapId id = mapFor(server, dimension);
		if (id != null) map.set(DataComponents.MAP_ID, id);
		return map;
	}

	/** Zoom: hold right-click and scroll (the client sends which way). After the payload types are registered. */
	public static void registerNetworking() {
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(com.mythica.network.MythicaPayloads.MapZoom.TYPE,
				(payload, context) -> {
					ServerPlayer p = context.player();
					if (is(p.getMainHandItem()) || is(p.getOffhandItem())) zoom(p, payload.in());
				});
	}

	/** Pip's own map marks (small, so a crowded map stays readable). */
	static final class Icons {
		static final Holder<MapDecorationType> GOAL = net.minecraft.core.Registry.registerForHolder(
				net.minecraft.core.registries.BuiltInRegistries.MAP_DECORATION_TYPE,
				ResourceKey.create(net.minecraft.core.registries.Registries.MAP_DECORATION_TYPE, com.mythica.Mythica.id("goal")),
				new MapDecorationType(com.mythica.Mythica.id("goal"), true, false));

		static void init() {
		}
	}

	public static void register() {
		Icons.init();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			// it draws the land around you as you go, even tucked away in your pack
			for (ServerPlayer player : server.getPlayerList().getPlayers()) fillIn(server, player);
			// in your hand, it points the way
			if (server.getTickCount() % 10 == 3) for (ServerPlayer player : server.getPlayerList().getPlayers()) guide(server, player);
			if (server.getTickCount() % 20 != 7) return;
			for (ServerLevel level : server.getAllLevels()) refresh(server, level);
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				tickPlayer(server, player);
				discover(server, player);
			}
		});
		// it can't be burned, blown up or left to despawn
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof net.minecraft.world.entity.item.ItemEntity item && is(item.getItem())) {
				if (stale(level.getServer(), item.getItem())) {
					item.discard();
					return;
				}
				item.setPermanentlyInvulnerable(true);
				item.setUnlimitedLifetime();
			}
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			boolean had = oldPlayer.entityTags().contains(HAS_TAG) || newPlayer.entityTags().contains(HAS_TAG);
			if (!had) return;
			newPlayer.addTag(HAS_TAG);
			if (!holds(newPlayer)) newPlayer.getInventory().add(create(newPlayer.level().getServer(), newPlayer.level().dimension(), newPlayer));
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

	/** An old copy: its owner has had a newer one since (it flew back to them), so this one crumbles away. */
	private static boolean stale(MinecraftServer server, ItemStack stack) {
		if (!is(stack)) return false;
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null) return false;
		CompoundTag tag = data.copyTag();
		String owner = tag.getStringOr("owner", "");
		if (owner.isEmpty()) return false;
		try {
			return tag.getIntOr("copy", 0) < MythicaWorldData.get(server).mapCopy(java.util.UUID.fromString(owner));
		} catch (IllegalArgumentException e) {
			return false;
		}
	}

	private static void crumble(ServerPlayer player) {
		((ServerLevel) player.level()).sendParticles(net.minecraft.core.particles.ParticleTypes.SNOWFLAKE,
				player.getX(), player.getY() + 1, player.getZ(), 15, 0.4, 0.5, 0.4, 0.02);
		player.sendSystemMessage(Component.literal("✦ An old copy of Pip's Map crumbles into snowflakes: the real one is with its owner.")
				.withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
	}

	private static void tickPlayer(MinecraftServer server, ServerPlayer player) {
		MapId id = mapFor(server, player);
		boolean found = false;
		Inventory inv = player.getInventory();
		// old copies in a chest (or anything else) you open crumble away
		if (player.containerMenu != player.inventoryMenu) {
			for (var slot : player.containerMenu.slots) {
				if (stale(server, slot.getItem())) {
					slot.set(ItemStack.EMPTY);
					crumble(player);
				}
			}
		}
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			if (!is(stack)) continue;
			if (stale(server, stack)) {
				inv.setItem(i, ItemStack.EMPTY);
				crumble(player);
				continue;
			}
			found = true;
			// it always shows the world you're in
			if (id != null && !id.equals(stack.get(DataComponents.MAP_ID))) stack.set(DataComponents.MAP_ID, id);
			if (stack.has(DataComponents.MAP_DECORATIONS)) stack.remove(DataComponents.MAP_DECORATIONS);
			CustomData data = stack.get(DataComponents.CUSTOM_DATA);
			CompoundTag tag = data == null ? new CompoundTag() : data.copyTag();
			if (!tag.getBooleanOr(MARK, false) || tag.getStringOr("owner", "").isEmpty()) {
				// an unclaimed map is yours once you carry it
				tag.putBoolean(MARK, true);
				tag.putString("owner", player.getUUID().toString());
				tag.putInt("copy", MythicaWorldData.get(server).mapCopy(player.getUUID()));
				stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
			}
		}
		if (found) {
			player.addTag(HAS_TAG);
			missing.remove(player.getUUID());
			return;
		}
		if (player.entityTags().contains(HAS_TAG)) {
			// lost (fell into the void, left behind...): it finds its way back. Not while it's lying close by.
			if (player.isSpectator() || !player.isAlive()) return;
			boolean nearby = !player.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
					player.getBoundingBox().inflate(32), e -> is(e.getItem())).isEmpty();
			int n = nearby ? 0 : missing.getOrDefault(player.getUUID(), 0) + 1;
			missing.put(player.getUUID(), n);
			if (n >= RETURN_AFTER) {
				missing.remove(player.getUUID());
				// a new live copy: wherever the old one is (a chest, someone else's pack), it crumbles away
				MythicaWorldData.get(server).nextMapCopy(player.getUUID());
				player.getInventory().add(create(server, player.level().dimension(), player));
				((ServerLevel) player.level()).sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
						player.getX(), player.getY() + 1, player.getZ(), 20, 0.4, 0.6, 0.4, 0.05);
				player.level().playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN,
						net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.2F);
				player.sendSystemMessage(Component.literal("✦ Pip's Map flutters back into your pack. It always finds its way home!")
						.withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
			}
			return;
		}
		// the story's hero gets one from Pip when they meet (if the welcome gift didn't bring one)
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
		// everyone carrying the map: it zooms out to keep them on it
		for (ServerPlayer p : level.players()) {
			if (holds(p)) list.add(new Marker("you_" + p.getUUID(), p.blockPosition(), null, "", true));
		}
		if (level.dimension() == Level.OVERWORLD) {
			BlockPos way = MythicaWorldData.get(server).waystation();
			if (way != null) {
				// the place to head for until you've built a portal
				boolean next = portals.isEmpty();
				list.add(new Marker("waystation", way, next ? Icons.GOAL : MapDecorationTypes.ABANDONED_CAMP, "Pip's Waystation"));
			}
			return list;
		}
		if (!NorthPole.is(level) || StoryDirector.world(server) != level) return list;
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
				if (spot != null && Chapter4.herdSpotOpen(server, k)) list.add(new Marker("herd" + k, spot, Icons.GOAL, "Lost reindeer"));
			}
		}
		return list;
	}

	private static void place(List<Marker> list, StoryData data, String key, Holder<MapDecorationType> type, String name, @Nullable String goal) {
		BlockPos pos = data.location(key);
		if (pos == null) return;
		list.add(new Marker(key, pos, key.equals(goal) ? Icons.GOAL : type, name));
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

	// ------------------------------------------------------------------ the way there

	private static final String[] ARROWS = {"\u2191", "\u2197", "\u2192", "\u2198", "\u2193", "\u2199", "\u2190", "\u2196"};

	/** Holding the map: which way (and how far) to where you're meant to go next, the nearest red X. */
	private static void guide(MinecraftServer server, ServerPlayer player) {
		if (player.isSpectator() || !(is(player.getMainHandItem()) || is(player.getOffhandItem()))) return;
		ServerLevel level = (ServerLevel) player.level();
		Marker best = null;
		double bestD = Double.MAX_VALUE;
		List<Marker> all = markers(server, level);
		for (Marker m : all) {
			if (m.type != Icons.GOAL) continue;
			double d = m.pos.distSqr(player.blockPosition());
			if (d < bestD) {
				bestD = d;
				best = m;
			}
		}
		if (best == null && !NorthPole.is(level) && StoryDirector.beat(server) != StoryBeat.NOT_STARTED && !StoryDirector.isComplete(server)) {
			// the story's at the North Pole: point at the nearest portal
			for (Marker m : all) {
				if (!m.id.startsWith("portal")) continue;
				double d = m.pos.distSqr(player.blockPosition());
				if (d < bestD) {
					bestD = d;
					best = m;
				}
			}
		}
		if (best == null) return;
		double dx = best.pos.getX() + 0.5 - player.getX(), dz = best.pos.getZ() + 0.5 - player.getZ();
		int dist = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
		Component line;
		if (dist < 6) {
			line = Component.literal("\u2726 " + best.name + ": you're here!").withStyle(ChatFormatting.GOLD);
		} else {
			float bearing = (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
			float rel = Mth.wrapDegrees(bearing - player.getYRot());
			String arrow = ARROWS[Math.floorMod(Math.round(rel / 45f), 8)];
			line = Component.literal(best.name + "  ").withStyle(ChatFormatting.GOLD)
					.append(Component.literal(arrow + " " + dist + " blocks").withStyle(ChatFormatting.YELLOW));
		}
		player.sendOverlayMessage(line);
	}

	// ------------------------------------------------------------------ magic

	/** Draws the land around a player carrying the map (vanilla only does that while it's in your hand). */
	private static void fillIn(MinecraftServer server, ServerPlayer player) {
		if (player.isSpectator() || is(player.getMainHandItem()) || is(player.getOffhandItem()) || !holds(player)) return;
		MapId id = mapFor(server, player);
		MapItemSavedData data = id == null ? null : server.overworld().getMapData(id);
		if (data != null) ((MapItem) Items.FILLED_MAP).update(player.level(), player, data);
	}

	/** Walk into a village, temple, mansion...: it goes on the map. */
	private static void discover(MinecraftServer server, ServerPlayer player) {
		if (player.isSpectator() || !holds(player)) return;
		ServerLevel level = (ServerLevel) player.level();
		var start = level.structureManager().getStructureWithPieceAt(player.blockPosition(), h -> true);
		if (start == null || !start.isValid()) return;
		var key = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getKey(start.getStructure());
		if (key == null) return;
		BlockPos c = start.getBoundingBox().getCenter();
		String dim = level.dimension().identifier().toString();
		MythicaWorldData world = MythicaWorldData.get(server);
		for (String e : world.discovered(dim)) {
			String[] p = e.split(",", 3);
			if (p[2].equals(key.toString()) && Math.abs(Integer.parseInt(p[0]) - c.getX()) < 48 && Math.abs(Integer.parseInt(p[1]) - c.getZ()) < 48) return;
		}
		world.addDiscovered(dim, c.getX() + "," + c.getZ() + "," + key);
		player.sendSystemMessage(Component.literal("✦ Pip's Map: " + label(key.getPath()) + " marked.").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
		level.playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 1.4F);
	}

	private static List<Marker> discovered(MinecraftServer server, ServerLevel level) {
		List<Marker> list = new ArrayList<>();
		int i = 0;
		for (String e : MythicaWorldData.get(server).discovered(level.dimension().identifier().toString())) {
			String[] p = e.split(",", 3);
			String path = net.minecraft.resources.Identifier.parse(p[2]).getPath();
			list.add(new Marker("found" + i++, new BlockPos(Integer.parseInt(p[0]), 64, Integer.parseInt(p[1])), icon(path), label(path), false));
		}
		return list;
	}

	private static Holder<MapDecorationType> icon(String path) {
		if (path.startsWith("village_desert")) return MapDecorationTypes.DESERT_VILLAGE;
		if (path.startsWith("village_plains")) return MapDecorationTypes.PLAINS_VILLAGE;
		if (path.startsWith("village_savanna")) return MapDecorationTypes.SAVANNA_VILLAGE;
		if (path.startsWith("village_snowy")) return MapDecorationTypes.SNOWY_VILLAGE;
		if (path.startsWith("village_taiga")) return MapDecorationTypes.TAIGA_VILLAGE;
		return switch (path) {
			case "desert_pyramid" -> MapDecorationTypes.DESERT_PYRAMID;
			case "jungle_pyramid" -> MapDecorationTypes.JUNGLE_TEMPLE;
			case "swamp_hut" -> MapDecorationTypes.SWAMP_HUT;
			case "mansion" -> MapDecorationTypes.WOODLAND_MANSION;
			case "monument" -> MapDecorationTypes.OCEAN_MONUMENT;
			case "trial_chambers" -> MapDecorationTypes.TRIAL_CHAMBERS;
			case "ancient_city" -> MapDecorationTypes.ANCIENT_CITY;
			case "mineshaft", "mineshaft_mesa" -> MapDecorationTypes.MINESHAFT;
			default -> MapDecorationTypes.TARGET_POINT;
		};
	}

	/** "village_plains" -> "Village", "desert_pyramid" -> "Desert Pyramid", "jungle_pyramid" -> "Jungle Temple"... */
	private static String label(String path) {
		if (path.startsWith("village_")) return "Village";
		if (path.startsWith("ruined_portal")) return "Ruined Portal";
		if (path.startsWith("shipwreck")) return "Shipwreck";
		if (path.startsWith("ocean_ruin")) return "Ocean Ruin";
		if (path.startsWith("mineshaft")) return "Mineshaft";
		if (path.equals("jungle_pyramid")) return "Jungle Temple";
		if (path.equals("mansion")) return "Woodland Mansion";
		if (path.equals("monument")) return "Ocean Monument";
		if (path.equals("fortress")) return "Nether Fortress";
		if (path.equals("end_city")) return "End City";
		StringBuilder b = new StringBuilder();
		for (String w : path.split("_")) {
			if (w.isEmpty()) continue;
			if (!b.isEmpty()) b.append(' ');
			b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
		}
		return b.toString();
	}

	// ------------------------------------------------------------------ the map itself

	// ------------------------------------------------------------------ zoom

	private static final String ZOOM_TAG = "mythica_map_zoom_";
	private static final String[] ZOOM_NAMES = {"closest", "close", "medium", "far", "farthest"};

	/** The zoom the player picked (0 closest .. 4 farthest), or -1: automatic (fits every marker). */
	private static int zoomOf(ServerPlayer player) {
		for (int z = 0; z <= 4; z++) if (player.entityTags().contains(ZOOM_TAG + z)) return z;
		return -1;
	}

	public static void zoom(ServerPlayer player, boolean in) {
		MinecraftServer server = player.level().getServer();
		int now = zoomOf(player), next;
		if (now < 0) {
			// from "show everything": one step closer than it is now
			MapId auto = mapFor(server, player.level().dimension());
			MapItemSavedData d = auto == null ? null : server.overworld().getMapData(auto);
			int autoScale = d == null ? 3 : d.scale;
			next = in ? Math.max(0, autoScale - 1) : -1;
		} else {
			next = in ? Math.max(0, now - 1) : now + 1;
			if (next > 4) next = -1;
		}
		for (int z = 0; z <= 4; z++) player.removeTag(ZOOM_TAG + z);
		if (next >= 0) player.addTag(ZOOM_TAG + next);
		String what = next < 0 ? "showing everything" : "zoom: " + ZOOM_NAMES[next];
		String hint = next == 0 ? " (scroll down to zoom out)" : next < 0 ? " (hold right-click and scroll up to zoom in)" : "";
		player.sendOverlayMessage(Component.literal("Pip's Map: " + what + hint).withStyle(ChatFormatting.GOLD));
		player.level().playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN,
				net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, in ? 1.3F : 0.9F);
		tickPlayer(server, player);
	}

	/**
	 * The map this player sees: the automatic one, or (zoomed in) the one covering where they're
	 * standing at their zoom, with the markers drawn on.
	 */
	private static @Nullable MapId mapFor(MinecraftServer server, ServerPlayer player) {
		ServerLevel level = (ServerLevel) player.level();
		int z = zoomOf(player);
		if (z < 0) return mapFor(server, level.dimension());
		int[] cell = grid(player.getX(), player.getZ(), z);
		String key = level.dimension().identifier() + "#z" + z + "@" + cell[1] + "," + cell[2];
		MythicaWorldData world = MythicaWorldData.get(server);
		Integer have = world.pipMap(key);
		MapId id = have == null ? null : new MapId(have);
		MapItemSavedData data = id == null ? null : server.overworld().getMapData(id);
		if (data == null) {
			id = fresh(server, level, cell);
			world.setPipMap(key, id.id());
			drawn.remove(id.id());
			data = server.overworld().getMapData(id);
			if (data == null) return id;
		}
		List<Marker> markers = new ArrayList<>(markers(server, level));
		markers.removeIf(m -> m.type == null);
		draw(server, level, id, data, markers);
		return id;
	}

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
		draw(server, level, id, data, markers);
	}

	/** Puts the markers (and the places found) on a map, unless they're already there. */
	private static void draw(MinecraftServer server, ServerLevel level, MapId id, MapItemSavedData data, List<Marker> markers) {
		markers = new ArrayList<>(markers);
		markers.addAll(discovered(server, level));
		StringBuilder sig = new StringBuilder();
		for (Marker m : markers) if (m.type != null) sig.append(m.id).append(m.pos.getX()).append(',').append(m.pos.getZ()).append(m.type.getRegisteredName()).append(';');
		String s = sig.toString();
		if (s.equals(drawn.get(id.id()))) return;
		drawn.put(id.id(), s);
		MapItemSavedDataAccess access = (MapItemSavedDataAccess) data;
		for (String key : new ArrayList<>(access.mythica$decorations().keySet())) {
			if (key.startsWith(PREFIX)) access.mythica$removeDecoration(key);
		}
		for (Marker m : markers) {
			if (m.type == null) continue;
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
			if (!m.fit) continue;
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
			if (!m.fit) continue;
			minX = Math.min(minX, m.pos.getX());
			maxX = Math.max(maxX, m.pos.getX());
			minZ = Math.min(minZ, m.pos.getZ());
			maxZ = Math.max(maxZ, m.pos.getZ());
		}
		if (minX == Integer.MAX_VALUE) {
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
				if (m.type == null) continue;
				if (first.equals("!x") ? m.type == Icons.GOAL : m.id.startsWith(first)) return grid(m.pos.getX(), m.pos.getZ(), 4);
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
