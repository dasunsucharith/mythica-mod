package com.mythica.story;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mythica.Mythica;
import com.mythica.northpole.NorthPole;
import com.mythica.network.MythicaPayloads.Dialogue;
import com.mythica.network.MythicaPayloads.DialogueDone;
import com.mythica.network.MythicaPayloads.DialogueLine;
import com.mythica.network.MythicaPayloads.StorySync;
import com.mythica.network.MythicaPayloads.TitleCard;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import org.jspecify.annotations.Nullable;

/**
 * Runs the Christmas story: starts it soon after a player first reaches the North Pole, moves
 * it from beat to beat, keeps every client's tracker up to date and sends title cards and
 * dialogue. The story lives in the North Pole: it pauses while the hero is back in the
 * Overworld (or anywhere else) and carries on when they return.
 *
 * What actually happens in each beat (the sleigh crash, Pip's scene, the cave...) lives in a
 * {@link BeatHandler} registered with {@link #handle}. Handlers get {@code enter} when their
 * beat starts (also after a jump or chapter restart, so they can rebuild what they need),
 * {@code tick} every server tick while it's active, and {@code dialogueDone} when the hero
 * finishes a conversation.
 */
public final class StoryDirector {
	/** The story starts this long after a player arrives at the North Pole (time to take in the view). */
	public static final int ARRIVAL_DELAY_TICKS = 45 * 20;

	public interface BeatHandler {
		default void enter(MinecraftServer server, ServerPlayer hero, boolean jumped) {
		}

		default void tick(MinecraftServer server, ServerPlayer hero) {
		}

		default void dialogueDone(MinecraftServer server, ServerPlayer player, String dialogueId) {
		}

		/** The hero just died (their things are in a gravestone where they fell). */
		default void died(MinecraftServer server, ServerPlayer hero) {
		}

		/** The hero is back after dying (a tick after respawning): a chance to move them to a checkpoint. */
		default void respawned(MinecraftServer server, ServerPlayer hero) {
		}
	}

	private static final Map<StoryBeat, BeatHandler> HANDLERS = new EnumMap<>(StoryBeat.class);
	private static final List<Consumer<MinecraftServer>> RESET_LISTENERS = new ArrayList<>();

	/** Ticks a player has spent at the North Pole before the story started. */
	private static int arrivalTicks;
	/** The current beat's {@code enter} still has to run (nobody was online when it started). */
	private static boolean pendingEnter;
	/** The beat being set up again is one the world was saved in (not a fresh start or a jump). */
	private static boolean resuming;

	/** True while a beat's {@code enter} runs because the world was reloaded mid-beat. */
	public static boolean resuming() {
		return resuming;
	}
	private static boolean pendingJumped;
	/** The hero respawned and the beat hasn't been told yet. */
	private static boolean pendingRespawn;
	/** The hero's last death was at the North Pole (so they respawn back into the story). */
	private static boolean diedInStory;

	private StoryDirector() {
	}

	/** Registers what happens during a beat. */
	public static void handle(StoryBeat beat, BeatHandler handler) {
		HANDLERS.put(beat, handler);
	}

	/** Called on "Reset story" so story content can remove what it built or spawned. */
	public static void onReset(Consumer<MinecraftServer> listener) {
		RESET_LISTENERS.add(listener);
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			arrivalTicks = 0;
			// A story in progress picks up where it was: the current beat sets itself up again
			// (as after a jump) once the hero is online.
			pendingEnter = StoryData.get(server).beat() != StoryBeat.NOT_STARTED;
			pendingJumped = true;
			resuming = pendingEnter;
		});
		ServerTickEvents.END_SERVER_TICK.register(StoryDirector::tick);
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (!(entity instanceof ServerPlayer player)) return;
			MinecraftServer server = player.level().getServer();
			if (!player.getUUID().equals(StoryData.get(server).hero()) || !NorthPole.is(player.level())) return;
			diedInStory = beat(server) != StoryBeat.NOT_STARTED;
			BeatHandler handler = HANDLERS.get(beat(server));
			if (handler != null) handler.died(server, player);
		});
		net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			if (!alive && newPlayer.getUUID().equals(StoryData.get(newPlayer.level().getServer()).hero())) pendingRespawn = true;
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
				sender.sendPacket(syncPacket(server)));
		ServerPlayNetworking.registerGlobalReceiver(DialogueDone.TYPE, (payload, context) -> {
			MinecraftServer server = context.server();
			BeatHandler handler = HANDLERS.get(StoryData.get(server).beat());
			DialogueStage.done(context.player(), payload.id());
			if (handler != null) handler.dialogueDone(server, context.player(), payload.id());
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
				Commands.literal("mythica")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("story")
								.executes(StoryDirector::status)
								.then(Commands.literal("start").executes(ctx -> run(ctx, () -> start(ctx.getSource().getServer()))))
								.then(Commands.literal("next").executes(ctx -> run(ctx, () -> {
									MinecraftServer server = ctx.getSource().getServer();
									jump(server, StoryData.get(server).beat().next());
								})))
								.then(Commands.literal("jump").then(Commands.argument("beat", StringArgumentType.word())
										.suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
												java.util.Arrays.stream(StoryBeat.values()).map(b -> b.name().toLowerCase()), builder))
										.executes(ctx -> run(ctx, () -> jump(ctx.getSource().getServer(),
												StoryBeat.byName(StringArgumentType.getString(ctx, "beat")))))))
								.then(Commands.literal("restart").executes(ctx -> run(ctx, () -> restartChapter(ctx.getSource().getServer()))))
								.then(Commands.literal("reset").executes(ctx -> run(ctx, () -> reset(ctx.getSource().getServer()))))
								.then(Commands.literal("auto").then(Commands.argument("enabled", BoolArgumentType.bool())
										.executes(ctx -> run(ctx, () -> setAutoStart(ctx.getSource().getServer(),
												BoolArgumentType.getBool(ctx, "enabled"))))))
								.then(Commands.literal("test")
										.then(Commands.literal("dialogue").executes(ctx -> run(ctx, () -> testDialogue(testTarget(ctx)))))
										.then(Commands.literal("title").executes(ctx -> run(ctx, () -> testTitle(testTarget(ctx)))))))));
	}

	private static int run(CommandContext<CommandSourceStack> ctx, Runnable action) {
		action.run();
		return status(ctx);
	}

	private static int status(CommandContext<CommandSourceStack> ctx) {
		MinecraftServer server = ctx.getSource().getServer();
		StoryData data = StoryData.get(server);
		StoryBeat beat = data.beat();
		String text;
		if (beat == StoryBeat.NOT_STARTED) {
			int left = ticksUntilStart(server);
			text = "Story: not started" + (left >= 0 ? " (starts in " + (left / 20) + " s)"
					: left == -2 ? " (starts when someone reaches the North Pole)" : " (auto-start off)");
		} else {
			text = "Story: " + beat.chapter.label + ", " + beat.label + " [" + beat.name().toLowerCase() + "]";
		}
		ServerPlayer hero = beat == StoryBeat.NOT_STARTED ? null : hero(server);
		if (hero != null && !NorthPole.is(hero.level())) text += ". Paused until " + hero.getPlainTextName() + " is back at the North Pole.";
		String message = text;
		ctx.getSource().sendSuccess(() -> Component.literal(message), false);
		return beat.ordinal();
	}

	// ------------------------------------------------------------------ ticking

	private static void tick(MinecraftServer server) {
		if (server.getPlayerList().getPlayerCount() == 0) return;
		StoryData data = StoryData.get(server);
		StoryBeat beat = data.beat();
		if (beat == StoryBeat.NOT_STARTED) {
			if (!data.autoStart()) return;
			ServerPlayer arrived = playerInNorthPole(server);
			if (arrived == null) return;
			if (++arrivalTicks >= ARRIVAL_DELAY_TICKS) {
				Mythica.LOGGER.info("Christmas story starting: {} reached the North Pole", arrived.getPlainTextName());
				data.setHero(arrived.getUUID());
				setBeat(server, StoryBeat.CRASH, false);
			}
			return;
		}
		ServerPlayer hero = hero(server);
		if (hero == null || hero.isDeadOrDying()) return;
		BeatHandler handler = HANDLERS.get(beat);
		if (pendingRespawn) {
			pendingRespawn = false;
			if (handler != null && !pendingEnter) handler.respawned(server, hero);
			// Died out in the snow with no checkpoint: wake up back at camp, not in the Overworld.
			if (diedInStory && !NorthPole.is(hero.level())) returnToStory(server, hero);
			diedInStory = false;
		}
		if (!NorthPole.is(hero.level())) return;   // the story waits for the hero to come back
		if (pendingEnter) {
			pendingEnter = false;
			try {
				if (handler != null) handler.enter(server, hero, pendingJumped);
			} finally {
				resuming = false;
			}
		}
		if (handler != null) handler.tick(server, hero);
		Companions.tick(hero);
		// a checklist ticks itself off as you go
		if (server.getTickCount() % 10 == 5) {
			var list = CHECKLISTS.get(beat);
			String now = list == null ? "" : list.apply(server);
			if (!now.equals(lastChecklist)) {
				lastChecklist = now;
				syncAll(server);
			}
		}
	}

	/**
	 * Ticks until the automatic start; -2 while nobody has reached the North Pole yet, -1 if it
	 * won't start by itself (auto-start off, or already started).
	 */
	public static int ticksUntilStart(MinecraftServer server) {
		StoryData data = StoryData.get(server);
		if (data.beat() != StoryBeat.NOT_STARTED || !data.autoStart()) return -1;
		if (arrivalTicks == 0 && playerInNorthPole(server) == null) return -2;
		return Math.max(0, ARRIVAL_DELAY_TICKS - arrivalTicks);
	}

	/** The world the story happens in: the North Pole (the Overworld if the dimension is missing). */
	public static ServerLevel world(MinecraftServer server) {
		ServerLevel level = server.getLevel(NorthPole.LEVEL);
		return level != null ? level : server.overworld();
	}

	/** Whether the whole story is done (the finale sets this). Until then the story's Chico stays at the North Pole. */
	public static boolean isComplete(MinecraftServer server) {
		return StoryData.get(server).flag("story_complete") != 0;
	}

	private static @Nullable ServerPlayer playerInNorthPole(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (NorthPole.is(player.level()) && !player.isSpectator()) return player;
		}
		return null;
	}

	// ------------------------------------------------------------------ the hero

	/**
	 * The player the story follows; if the saved hero is offline, picks (and saves) someone else,
	 * preferring a player who is at the North Pole.
	 */
	public static @Nullable ServerPlayer hero(MinecraftServer server) {
		StoryData data = StoryData.get(server);
		UUID uuid = data.hero();
		if (uuid != null) {
			ServerPlayer player = server.getPlayerList().getPlayer(uuid);
			if (player != null) return player;
			// Solo play: if the saved hero isn't here, whoever is online carries on.
		}
		List<ServerPlayer> players = server.getPlayerList().getPlayers();
		if (players.isEmpty()) return null;
		ServerPlayer player = playerInNorthPole(server);
		if (player == null) player = players.getFirst();
		data.setHero(player.getUUID());
		return player;
	}

	// ------------------------------------------------------------------ moving through the story

	public static StoryBeat beat(MinecraftServer server) {
		return StoryData.get(server).beat();
	}

	/** Admin start: the story from the top, right away (the hero is taken to the North Pole if they aren't there). */
	public static void start(MinecraftServer server) {
		StoryData.get(server).setHero(null);
		bringHeroToNorthPole(server);
		setBeat(server, StoryBeat.CRASH, false);
	}

	/** Puts the hero back at the North Pole: by the calendar, else by the crash site, else beside a portal. */
	private static void returnToStory(MinecraftServer server, ServerPlayer hero) {
		StoryData data = StoryData.get(server);
		net.minecraft.core.BlockPos spot = data.location("calendar");
		if (spot == null) spot = data.location("crash");
		if (spot == null) {
			com.mythica.northpole.NorthPolePortals.sendToNorthPole(hero);
			return;
		}
		ServerLevel level = world(server);
		level.getChunk(spot.getX() >> 4, spot.getZ() >> 4);
		net.minecraft.core.BlockPos at = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spot.east(2));
		hero.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, java.util.Set.of(), hero.getYRot(), 0f, true);
	}

	private static void bringHeroToNorthPole(MinecraftServer server) {
		ServerPlayer hero = hero(server);
		if (hero != null && !NorthPole.is(hero.level())) com.mythica.northpole.NorthPolePortals.sendToNorthPole(hero);
	}

	/** The story's own way forward: the current beat is done, go to the next one. */
	public static void advance(MinecraftServer server) {
		setBeat(server, beat(server).next(), false);
	}

	/** Moves straight to a beat (story content uses this to advance; the panel and command to jump). */
	public static void setBeat(MinecraftServer server, StoryBeat beat, boolean jumped) {
		StoryData data = StoryData.get(server);
		data.setBeat(beat);
		syncAll(server);
		if (beat.cardTitle != null) {
			broadcast(server, new TitleCard(beat.cardTitle, beat.cardSubtitle == null ? "" : beat.cardSubtitle));
		}
		pendingEnter = false;
		BeatHandler handler = HANDLERS.get(beat);
		ServerPlayer hero = hero(server);
		if (handler == null) return;
		if (hero != null && NorthPole.is(hero.level())) {
			handler.enter(server, hero, jumped);
		} else {
			pendingEnter = true;
			pendingJumped = jumped;
		}
	}

	/** Admin jump (K menu / command): the hero is taken to the North Pole so the story actually runs. */
	public static void jump(MinecraftServer server, StoryBeat beat) {
		if (beat == StoryBeat.NOT_STARTED) {
			reset(server);
			return;
		}
		bringHeroToNorthPole(server);
		setBeat(server, beat, true);
	}

	/** Back to the start of the current chapter; its locations get rebuilt by the first beat's handler. */
	public static void restartChapter(MinecraftServer server) {
		StoryBeat beat = beat(server);
		if (beat == StoryBeat.NOT_STARTED) return;
		jump(server, beat.chapter.firstBeat());
	}

	/** Forgets all story progress. The story starts again on the next arrival at the North Pole. */
	public static void reset(MinecraftServer server) {
		for (Consumer<MinecraftServer> listener : RESET_LISTENERS) listener.accept(server);
		StoryWorld.resetWorld(server);
		StoryData.get(server).reset();
		arrivalTicks = 0;
		pendingEnter = false;
		syncAll(server);
	}

	public static void setAutoStart(MinecraftServer server, boolean on) {
		StoryData.get(server).setAutoStart(on);
	}

	// ------------------------------------------------------------------ talking to clients

	public static void syncAll(MinecraftServer server) {
		broadcast(server, syncPacket(server));
	}

	/** Beats with a checklist under the objective (e.g. the five reindeer); call {@link #syncAll} when it changes. */
	private static final Map<StoryBeat, java.util.function.Function<MinecraftServer, String>> CHECKLISTS = new EnumMap<>(StoryBeat.class);

	public static void checklist(StoryBeat beat, java.util.function.Function<MinecraftServer, String> list) {
		CHECKLISTS.put(beat, list);
	}

	private static String lastChecklist = "";

	/** "+done;-to do;..." for a checklist. */
	public static String items(Object... doneAndLabel) {
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < doneAndLabel.length; i += 2) {
			if (i > 0) b.append(';');
			b.append((boolean) doneAndLabel[i] ? '+' : '-').append(((String) doneAndLabel[i + 1]).replace(";", ","));
		}
		return b.toString();
	}

	private static StorySync syncPacket(MinecraftServer server) {
		StoryBeat beat = beat(server);
		var list = CHECKLISTS.get(beat);
		return new StorySync(beat.ordinal(), list == null ? "" : list.apply(server));
	}

	public static void broadcast(MinecraftServer server, net.minecraft.network.protocol.common.custom.CustomPacketPayload payload) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(player, payload);
		}
	}

	public static void titleCard(MinecraftServer server, String title, String subtitle) {
		broadcast(server, new TitleCard(title, subtitle));
	}

	/**
	 * Plays a conversation for one player. Lines are {@code speaker, text, speaker, text...};
	 * speakers: pip, chico, krampus, juniper, narrator, player. A blocking conversation waits
	 * for the player to click through; when it's over the current beat's handler gets
	 * {@code dialogueDone(id)}.
	 */
	public static void say(ServerPlayer player, String id, boolean blocking, String... speakerAndText) {
		List<DialogueLine> lines = new ArrayList<>();
		for (int i = 0; i + 1 < speakerAndText.length; i += 2) {
			lines.add(new DialogueLine(speakerAndText[i], speakerAndText[i + 1]));
		}
		ServerPlayNetworking.send(player, new Dialogue(id, blocking, lines));
		DialogueStage.start(player, id, blocking, lines.stream().map(DialogueLine::speaker).toList());
	}

	// ------------------------------------------------------------------ test buttons

	private static @Nullable ServerPlayer testTarget(CommandContext<CommandSourceStack> ctx) {
		ServerPlayer player = ctx.getSource().getPlayer();
		return player != null ? player : hero(ctx.getSource().getServer());
	}

	public static void testDialogue(@Nullable ServerPlayer player) {
		if (player == null) return;
		say(player, "test", true,
				"pip", "Oh! Oh no no no. Is this... is this snow? Real snow? Then I've landed. Badly. VERY badly.",
				"chico", "*sniff sniff* ...Woof!",
				"pip", "Hello, little fluffy guard-dog! I'm Pip, Head Elf of Sleigh Maintenance. Well. Was.",
				"krampus", "Run along, little elf. Christmas is MINE this year.",
				"narrator", "(This is a dialogue test. Click, Space or Enter to continue.)");
	}

	public static void testTitle(@Nullable ServerPlayer player) {
		if (player == null) return;
		ServerPlayNetworking.send(player, new TitleCard("CHAPTER 1", "The Frozen Cave"));
		player.sendSystemMessage(Component.literal("(Title card test)").withStyle(ChatFormatting.GRAY));
	}
}
