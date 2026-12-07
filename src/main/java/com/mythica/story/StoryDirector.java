package com.mythica.story;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mythica.Mythica;
import com.mythica.admin.AdminPanelServer;
import com.mythica.christmas.Christmas;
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
import net.minecraft.server.level.ServerPlayer;

import org.jspecify.annotations.Nullable;

/**
 * Runs the Christmas story: starts it 15-20 minutes after login (once it's evening), moves
 * it from beat to beat, keeps every client's tracker up to date and sends title cards and
 * dialogue. The story only runs while Christmas Mode is on; turning it off pauses it.
 *
 * What actually happens in each beat (the sleigh crash, Pip's scene, the cave...) lives in a
 * {@link BeatHandler} registered with {@link #handle}. Handlers get {@code enter} when their
 * beat starts (also after a jump or chapter restart, so they can rebuild what they need),
 * {@code tick} every server tick while it's active, and {@code dialogueDone} when the hero
 * finishes a conversation.
 */
public final class StoryDirector {
	/** The story starts this long after login (random in between), counting only Christmas Mode time. */
	public static final int TRIGGER_MIN_TICKS = 15 * 60 * 20;
	public static final int TRIGGER_MAX_TICKS = 20 * 60 * 20;
	/** After the timer, wait at most this long for evening before starting anyway. */
	public static final int EVENING_GRACE_TICKS = 5 * 60 * 20;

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

	private static int sessionTicks;
	private static int triggerAt = -1;
	/** The current beat's {@code enter} still has to run (nobody was online when it started). */
	private static boolean pendingEnter;
	private static boolean pendingJumped;
	/** The hero respawned and the beat hasn't been told yet. */
	private static boolean pendingRespawn;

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
			sessionTicks = 0;
			triggerAt = -1;
			// A story in progress picks up where it was: the current beat sets itself up again
			// (as after a jump) once the hero is online.
			pendingEnter = StoryData.get(server).beat() != StoryBeat.NOT_STARTED;
			pendingJumped = true;
		});
		ServerTickEvents.END_SERVER_TICK.register(StoryDirector::tick);
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (!(entity instanceof ServerPlayer player) || !Christmas.isActive()) return;
			MinecraftServer server = player.level().getServer();
			if (!player.getUUID().equals(StoryData.get(server).hero())) return;
			BeatHandler handler = HANDLERS.get(beat(server));
			if (handler != null) handler.died(server, player);
		});
		net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			if (!alive && newPlayer.getUUID().equals(StoryData.get(newPlayer.level().getServer()).hero())) pendingRespawn = true;
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
				sender.sendPacket(new StorySync(StoryData.get(server).beat().ordinal())));
		ServerPlayNetworking.registerGlobalReceiver(DialogueDone.TYPE, (payload, context) -> {
			MinecraftServer server = context.server();
			BeatHandler handler = HANDLERS.get(StoryData.get(server).beat());
			if (handler != null && Christmas.isActive()) handler.dialogueDone(server, context.player(), payload.id());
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
			text = "Story: not started" + (left >= 0 ? " (starts in about " + (left / 20 / 60) + " min "
					+ (left / 20 % 60) + " s, once it's evening)" : data.autoStart() ? "" : " (auto-start off)");
		} else {
			text = "Story: " + beat.chapter.label + ", " + beat.label + " [" + beat.name().toLowerCase() + "]";
		}
		if (!Christmas.isActive()) text += ". Paused: Christmas Mode is off.";
		String message = text;
		ctx.getSource().sendSuccess(() -> Component.literal(message), false);
		return beat.ordinal();
	}

	// ------------------------------------------------------------------ ticking

	private static void tick(MinecraftServer server) {
		if (!Christmas.isActive() || server.getPlayerList().getPlayerCount() == 0) return;
		StoryData data = StoryData.get(server);
		StoryBeat beat = data.beat();
		if (beat == StoryBeat.NOT_STARTED) {
			if (!data.autoStart()) return;
			if (triggerAt < 0) {
				triggerAt = TRIGGER_MIN_TICKS + server.overworld().getRandom().nextInt(TRIGGER_MAX_TICKS - TRIGGER_MIN_TICKS + 1);
			}
			sessionTicks++;
			if (sessionTicks >= triggerAt && (isEvening(server) || sessionTicks >= triggerAt + EVENING_GRACE_TICKS)) {
				Mythica.LOGGER.info("Christmas story starting after {} minutes", sessionTicks / 1200);
				start(server);
			}
			return;
		}
		ServerPlayer hero = hero(server);
		if (hero == null || hero.isDeadOrDying()) return;
		BeatHandler handler = HANDLERS.get(beat);
		if (pendingRespawn) {
			pendingRespawn = false;
			if (handler != null && !pendingEnter) handler.respawned(server, hero);
		}
		if (pendingEnter) {
			pendingEnter = false;
			if (handler != null) handler.enter(server, hero, pendingJumped);
		}
		if (handler != null) handler.tick(server, hero);
	}

	/** Dusk through the night (the sleigh needs a dark sky to show up). */
	public static boolean isEvening(MinecraftServer server) {
		long time = server.overworld().getOverworldClockTime() % 24000L;
		return time >= 11500 && time <= 23000;
	}

	/** Ticks until the automatic start (not counting the wait for evening), or -1 if it isn't counting. */
	public static int ticksUntilStart(MinecraftServer server) {
		StoryData data = StoryData.get(server);
		if (data.beat() != StoryBeat.NOT_STARTED || !data.autoStart()) return -1;
		if (triggerAt < 0) return TRIGGER_MIN_TICKS - sessionTicks;
		return Math.max(0, triggerAt - sessionTicks);
	}

	// ------------------------------------------------------------------ the hero

	/** The player the story follows; picks (and saves) the first online player if there is none yet. */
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
		ServerPlayer player = players.getFirst();
		data.setHero(player.getUUID());
		return player;
	}

	// ------------------------------------------------------------------ moving through the story

	public static StoryBeat beat(MinecraftServer server) {
		return StoryData.get(server).beat();
	}

	/** Starts the story from the top (Christmas Mode is switched on if it's off). */
	public static void start(MinecraftServer server) {
		if (!Christmas.isActive()) AdminPanelServer.setChristmas(server, true);
		StoryData.get(server).setHero(null);
		setBeat(server, StoryBeat.CRASH, false);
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
		if (hero != null && Christmas.isActive()) {
			handler.enter(server, hero, jumped);
		} else {
			pendingEnter = true;
			pendingJumped = jumped;
		}
	}

	/** Admin jump (K menu / command): Christmas Mode is switched on so the story actually runs. */
	public static void jump(MinecraftServer server, StoryBeat beat) {
		if (beat == StoryBeat.NOT_STARTED) {
			reset(server);
			return;
		}
		if (!Christmas.isActive()) AdminPanelServer.setChristmas(server, true);
		setBeat(server, beat, true);
	}

	/** Back to the start of the current chapter; its locations get rebuilt by the first beat's handler. */
	public static void restartChapter(MinecraftServer server) {
		StoryBeat beat = beat(server);
		if (beat == StoryBeat.NOT_STARTED) return;
		jump(server, beat.chapter.firstBeat());
	}

	/** Forgets all story progress. The auto-start timer starts over too. */
	public static void reset(MinecraftServer server) {
		for (Consumer<MinecraftServer> listener : RESET_LISTENERS) listener.accept(server);
		StoryWorld.resetWorld(server);
		StoryData.get(server).reset();
		sessionTicks = 0;
		triggerAt = -1;
		pendingEnter = false;
		syncAll(server);
	}

	public static void setAutoStart(MinecraftServer server, boolean on) {
		StoryData.get(server).setAutoStart(on);
	}

	// ------------------------------------------------------------------ talking to clients

	public static void syncAll(MinecraftServer server) {
		broadcast(server, new StorySync(beat(server).ordinal()));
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
