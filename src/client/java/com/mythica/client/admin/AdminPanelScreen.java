package com.mythica.client.admin;

import com.mythica.network.MythicaPayloads.AdminAction;
import com.mythica.network.MythicaPayloads.PanelRequest;
import com.mythica.network.MythicaPayloads.PanelState;
import com.mythica.client.story.StoryClient;
import com.mythica.story.StoryBeat;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * The Mythica admin panel (default key: K). Operators only: the server checks
 * every button press, so this screen is just a remote control.
 */
public class AdminPanelScreen extends Screen {
	private static final int PANEL_WIDTH = 300;
	private static final int PANEL_HEIGHT = 356;
	private static final int ROW = 24;

	/** Weather duration choices in ticks; 0 = let Minecraft pick a random length. */
	private static final int[] DURATIONS = {5 * 60 * 20, 20 * 60 * 20, 60 * 60 * 20, 0};
	private static final String[] DURATION_LABELS = {"5 min", "20 min", "1 hour", "Random"};
	private static int durationIndex = 1;

	/** The despawn button needs a second click within this many ticks. */
	private static final int CONFIRM_TICKS = 60;
	private int despawnConfirmTicks;
	private int resetConfirmTicks;

	/** 0 = World (Christmas, weather, creatures), 1 = Story. Remembered while the game runs. */
	private static int tab;
	/** The beat the "Jump" button goes to; -1 = pick the one after the current beat. */
	private static int jumpIndex = -1;

	private PanelState state;
	private int left;
	private int top;
	private int refreshTimer;

	public AdminPanelScreen(PanelState state) {
		super(Component.literal("Mythica Admin Panel"));
		this.state = state;
	}

	/** Called when the server sends fresh numbers. */
	public void update(PanelState newState) {
		this.state = newState;
		this.rebuildWidgets();
	}

	@Override
	protected void init() {
		this.left = (this.width - PANEL_WIDTH) / 2;
		this.top = (this.height - PANEL_HEIGHT) / 2;
		int x = this.left + 10;
		int full = PANEL_WIDTH - 20;
		int third = (full - 8) / 3;
		int half = (full - 4) / 2;

		// ---- Tabs (in the title bar)
		String[] tabs = {"World", "Story"};
		for (int i = 0; i < tabs.length; i++) {
			int index = i;
			boolean selected = tab == i;
			this.addRenderableWidget(Button.builder(selected
									? Component.literal(tabs[i]).withStyle(ChatFormatting.YELLOW, ChatFormatting.UNDERLINE)
									: Component.literal(tabs[i]),
							b -> {
								tab = index;
								this.rebuildWidgets();
							})
					.bounds(this.left + PANEL_WIDTH - 2 - (tabs.length - i) * 52, this.top + 1, 50, 20)
					.build());
		}
		this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.onClose())
				.bounds(x + half + 4, this.top + PANEL_HEIGHT - 28, half, 20).build());
		if (tab == 1) {
			this.initStoryTab(x, full, half);
			return;
		}

		// ---- Christmas Mode
		int y = this.top + 40;
		boolean xmas = this.state.christmasMode();
		this.addRenderableWidget(Button.builder(
						Component.literal("Christmas Mode: ").append(xmas
								? Component.literal("ON").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)
								: Component.literal("OFF").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)),
						b -> send(AdminAction.SET_CHRISTMAS, xmas ? 0 : 1))
				.bounds(x, y, full, 20)
				.tooltip(Tooltip.create(Component.literal(
						"Turns on everything Christmas: snow instead of rain and frequent snowfall. "
								+ "Decorations, Christmas adventures and Krampus events will hook in here later.")))
				.build());

		// ---- Weather
		y = this.top + 108;
		String precipitation = xmas ? "Snow" : "Rain";
		this.addRenderableWidget(Button.builder(Component.literal("☀ Clear"), b -> send(AdminAction.WEATHER_CLEAR, duration()))
				.bounds(x, y, third, 20).build());
		this.addRenderableWidget(Button.builder(Component.literal((xmas ? "❄ " : "☂ ") + precipitation),
						b -> send(AdminAction.WEATHER_PRECIPITATION, duration()))
				.bounds(x + third + 4, y, third, 20).build());
		this.addRenderableWidget(Button.builder(Component.literal("⚡ " + (xmas ? "Blizzard" : "Storm")),
						b -> send(AdminAction.WEATHER_STORM, duration()))
				.bounds(x + 2 * (third + 4), y, third, 20)
				.tooltip(Tooltip.create(Component.literal(precipitation + " with thunder and lightning.")))
				.build());

		y += ROW;
		this.addRenderableWidget(Button.builder(Component.literal("Duration: " + DURATION_LABELS[durationIndex]), b -> {
					durationIndex = (durationIndex + 1) % DURATIONS.length;
					b.setMessage(Component.literal("Duration: " + DURATION_LABELS[durationIndex]));
				})
				.bounds(x, y, half, 20)
				.tooltip(Tooltip.create(Component.literal("How long the weather you pick lasts before Minecraft takes over again.")))
				.build());
		boolean locked = this.state.weatherLocked();
		this.addRenderableWidget(Button.builder(Component.literal("Weather: ").append(locked
								? Component.literal("Locked").withStyle(ChatFormatting.GOLD)
								: Component.literal("Changing").withStyle(ChatFormatting.GREEN)),
						b -> send(AdminAction.LOCK_WEATHER, locked ? 0 : 1))
				.bounds(x + half + 4, y, half, 20)
				.tooltip(Tooltip.create(Component.literal(
						"Locked keeps the current weather forever (the advance_weather game rule).")))
				.build());

		// ---- Creatures
		y = this.top + 180;
		this.addRenderableWidget(Button.builder(Component.literal("☠ Summon Krampus").withStyle(ChatFormatting.DARK_RED),
						b -> send(AdminAction.SUMMON_KRAMPUS, 0))
				.bounds(x, y, half, 20)
				.tooltip(Tooltip.create(Component.literal("Spawns Krampus 8 blocks in front of you. He fights for real.")))
				.build());
		this.addRenderableWidget(Button.builder(Component.literal("🐶 Spawn Pug Companion").withStyle(ChatFormatting.GOLD),
						b -> send(AdminAction.SPAWN_PUG, 0))
				.bounds(x + half + 4, y, half, 20)
				.tooltip(Tooltip.create(Component.literal(
						"A tame pug that follows you. Right-click: stay/follow. Sneak + right-click: pet. "
								+ "Dye: collar colour. Meat: heal. Wears a Santa hat in Christmas Mode.")))
				.build());
		y += 24;
		this.addRenderableWidget(Button.builder(Component.literal("🎄 Spawn Pip (test)").withStyle(ChatFormatting.GREEN),
						b -> send(AdminAction.SPAWN_PIP, 0))
				.bounds(x, y, half, 20)
				.tooltip(Tooltip.create(Component.literal(
						"Spawns Pip the elf in front of you. Pip waves, chats when right-clicked and tinkers. Players can't hurt Pip.")))
				.build());
		this.addRenderableWidget(Button.builder(Component.literal("Remove Pip"), b -> send(AdminAction.DESPAWN_PIP, 0))
				.bounds(x + half + 4, y, half, 20)
				.tooltip(Tooltip.create(Component.literal("Removes every Pip in the loaded world.")))
				.build());
		y += 24;
		this.addRenderableWidget(Button.builder(Component.literal("❄ Spawn Frost Goblin").withStyle(ChatFormatting.AQUA),
						b -> send(AdminAction.SPAWN_GOBLIN, 0))
				.bounds(x, y, half, 20)
				.tooltip(Tooltip.create(Component.literal(
						"Spawns a Frost Goblin 6 blocks in front of you. It steals an item from your hotbar and runs; "
								+ "kill it to get your item back.")))
				.build());
		this.addRenderableWidget(Button.builder(Component.literal("Remove Goblins"), b -> send(AdminAction.DESPAWN_GOBLINS, 0))
				.bounds(x + half + 4, y, half, 20)
				.tooltip(Tooltip.create(Component.literal("Removes every Frost Goblin in the loaded world. Stolen items drop on the ground.")))
				.build());
		y += 24;
		this.addRenderableWidget(Button.builder(Component.literal("✦ Spawn Snow Fairy").withStyle(ChatFormatting.AQUA),
						b -> send(AdminAction.SPAWN_FAIRY, 0))
				.bounds(x, y, half, 20)
				.tooltip(Tooltip.create(Component.literal(
						"Spawns a Snow Fairy in front of you. Stay near her: in about 10 seconds she may beckon "
								+ "and lead you to a hidden gift. Hitting her makes her vanish.")))
				.build());
		this.addRenderableWidget(Button.builder(Component.literal("Remove Fairies"), b -> send(AdminAction.DESPAWN_FAIRIES, 0))
				.bounds(x + half + 4, y, half, 20)
				.tooltip(Tooltip.create(Component.literal("Every Snow Fairy in the loaded world flutters away.")))
				.build());
		y += 24;
		this.addRenderableWidget(Button.builder(Component.literal("✦ Spawn Reindeer (hurt)").withStyle(ChatFormatting.GOLD),
						b -> send(AdminAction.SPAWN_REINDEER, 0))
				.bounds(x, y, half, 20)
				.tooltip(Tooltip.create(Component.literal(
						"Spawns Juniper lying hurt in front of you. Feed her a carrot, apple, cookie or wheat to heal her; "
								+ "then right-click to ride (hold Space to leap), sneak + right-click for stay/follow.")))
				.build());
		this.addRenderableWidget(Button.builder(Component.literal("Remove Reindeer"), b -> send(AdminAction.DESPAWN_REINDEER, 0))
				.bounds(x + half + 4, y, half, 20)
				.tooltip(Tooltip.create(Component.literal("Removes every reindeer in the loaded world.")))
				.build());
		y += 24;
		this.addRenderableWidget(Button.builder(Component.literal("☾ Spawn Shadow Imp").withStyle(ChatFormatting.LIGHT_PURPLE),
						b -> send(AdminAction.SPAWN_IMP, 0))
				.bounds(x, y, half, 20)
				.tooltip(Tooltip.create(Component.literal(
						"Spawns a Shadow Imp 7 blocks in front of you. It blinks around (often right behind you) "
								+ "and claws at you. Bright torchlight hurts it and makes it flee.")))
				.build());
		this.addRenderableWidget(Button.builder(Component.literal("Remove Imps"), b -> send(AdminAction.DESPAWN_IMPS, 0))
				.bounds(x + half + 4, y, half, 20)
				.tooltip(Tooltip.create(Component.literal("Every Shadow Imp in the loaded world melts back into the shadows.")))
				.build());
		boolean confirming = this.despawnConfirmTicks > 0;
		this.addRenderableWidget(Button.builder(confirming
								? Component.literal("Click again to confirm").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
								: Component.literal("💨 Despawn Pugs"),
						b -> {
							if (this.despawnConfirmTicks > 0) {
								this.despawnConfirmTicks = 0;
								send(AdminAction.DESPAWN_PUGS, 0);
							} else {
								this.despawnConfirmTicks = CONFIRM_TICKS;
								this.rebuildWidgets();
							}
						})
				.bounds(x, this.top + PANEL_HEIGHT - 28, half, 20)
				.tooltip(Tooltip.create(Component.literal(
						"Removes every pug in the loaded world, Chico included (yours and other players'). "
								+ "Click twice to confirm. Spawn a fresh Chico with the button above.")))
				.build());
	}

	private void initStoryTab(int x, int full, int half) {
		StoryBeat current = StoryBeat.byIndex(this.state.storyBeat());
		StoryBeat[] beats = StoryBeat.values();
		if (jumpIndex < 1 || jumpIndex >= beats.length) {
			jumpIndex = Math.max(1, Math.min(current.ordinal() + 1, beats.length - 1));
		}

		int y = this.top + 76;
		boolean started = current != StoryBeat.NOT_STARTED;
		this.addRenderableWidget(Button.builder(Component.literal(started ? "▶ Start over" : "▶ Start story now")
								.withStyle(ChatFormatting.GREEN),
						b -> send(AdminAction.STORY_START, 0))
				.bounds(x, y, half, 20)
				.tooltip(Tooltip.create(Component.literal(
						"Starts the Prologue right now: the sleigh crash. Turns Christmas Mode on if it's off.")))
				.build());
		Button restart = Button.builder(Component.literal("⟲ Restart chapter"), b -> send(AdminAction.STORY_RESTART_CHAPTER, 0))
				.bounds(x + half + 4, y, half, 20)
				.tooltip(Tooltip.create(Component.literal(
						"Back to the start of the current chapter. Its places (crash site, cave...) get rebuilt.")))
				.build();
		restart.active = started;
		this.addRenderableWidget(restart);

		y += 24;
		boolean auto = this.state.storyAutoStart();
		this.addRenderableWidget(Button.builder(Component.literal("Auto-start: ").append(auto
								? Component.literal("ON").withStyle(ChatFormatting.GREEN)
								: Component.literal("OFF").withStyle(ChatFormatting.RED)),
						b -> send(AdminAction.STORY_AUTO_START, auto ? 0 : 1))
				.bounds(x, y, half, 20)
				.tooltip(Tooltip.create(Component.literal(
						"ON: the story starts by itself 15-20 minutes after you log in (in Christmas Mode), "
								+ "once it's evening. OFF: only the Start button starts it.")))
				.build());
		boolean confirming = this.resetConfirmTicks > 0;
		this.addRenderableWidget(Button.builder(confirming
								? Component.literal("Click again to reset").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
								: Component.literal("✖ Reset story"),
						b -> {
							if (this.resetConfirmTicks > 0) {
								this.resetConfirmTicks = 0;
								jumpIndex = -1;
								send(AdminAction.STORY_RESET, 0);
							} else {
								this.resetConfirmTicks = CONFIRM_TICKS;
								this.rebuildWidgets();
							}
						})
				.bounds(x + half + 4, y, half, 20)
				.tooltip(Tooltip.create(Component.literal(
						"Forgets all story progress, as if it never started. Click twice to confirm.")))
				.build());

		// ---- Jump to a beat
		y = this.top + 148;
		StoryBeat target = beats[jumpIndex];
		this.addRenderableWidget(Button.builder(Component.literal("◀"), b -> {
					jumpIndex = jumpIndex <= 1 ? beats.length - 1 : jumpIndex - 1;
					this.rebuildWidgets();
				})
				.bounds(x, y, 20, 20).build());
		Button label = Button.builder(Component.literal(target.chapter.label + ": " + target.label), b -> {
				})
				.bounds(x + 22, y, full - 22 - 22 - 64, 20)
				.tooltip(Tooltip.create(Component.literal(target.objective.isEmpty()
						? "(free play)" : "Objective: " + target.objective)))
				.build();
		this.addRenderableWidget(label);
		this.addRenderableWidget(Button.builder(Component.literal("▶"), b -> {
					jumpIndex = jumpIndex >= beats.length - 1 ? 1 : jumpIndex + 1;
					this.rebuildWidgets();
				})
				.bounds(x + full - 64 - 20, y, 20, 20).build());
		this.addRenderableWidget(Button.builder(Component.literal("Jump").withStyle(ChatFormatting.GOLD),
						b -> send(AdminAction.STORY_JUMP, jumpIndex))
				.bounds(x + full - 62, y, 62, 20)
				.tooltip(Tooltip.create(Component.literal(
						"Skips straight to this part of the story (for testing, or to re-record a scene).")))
				.build());

		// ---- Cinematic switches (this computer only)
		y = this.top + 204;
		this.addRenderableWidget(Button.builder(Component.literal("Tracker: ").append(StoryClient.hideTracker
								? Component.literal("Hidden").withStyle(ChatFormatting.GOLD)
								: Component.literal("Shown").withStyle(ChatFormatting.GREEN)),
						b -> {
							StoryClient.hideTracker = !StoryClient.hideTracker;
							this.rebuildWidgets();
						})
				.bounds(x, y, half, 20)
				.tooltip(Tooltip.create(Component.literal("Hides the objective box in the top left, for clean shots.")))
				.build());
		this.addRenderableWidget(Button.builder(Component.literal("Dialogue: ").append(StoryClient.hideDialogue
								? Component.literal("Hidden").withStyle(ChatFormatting.GOLD)
								: Component.literal("Shown").withStyle(ChatFormatting.GREEN)),
						b -> {
							StoryClient.hideDialogue = !StoryClient.hideDialogue;
							this.rebuildWidgets();
						})
				.bounds(x + half + 4, y, half, 20)
				.tooltip(Tooltip.create(Component.literal(
						"Hides dialogue boxes. Conversations then play by themselves unseen, so the story still moves on.")))
				.build());

		// ---- Tests
		y = this.top + 260;
		this.addRenderableWidget(Button.builder(Component.literal("💬 Test dialogue"), b -> {
					this.onClose();
					send(AdminAction.STORY_TEST, 0);
				})
				.bounds(x, y, half, 20)
				.tooltip(Tooltip.create(Component.literal("Closes this panel and plays a short test conversation.")))
				.build());
		this.addRenderableWidget(Button.builder(Component.literal("🎬 Test title card"), b -> {
					this.onClose();
					send(AdminAction.STORY_TEST, 1);
				})
				.bounds(x + half + 4, y, half, 20)
				.tooltip(Tooltip.create(Component.literal("Closes this panel and shows a chapter title card.")))
				.build());
	}

	@Override
	public void tick() {
		super.tick();
		if (this.despawnConfirmTicks > 0 && --this.despawnConfirmTicks == 0) this.rebuildWidgets();
		if (this.resetConfirmTicks > 0 && --this.resetConfirmTicks == 0) this.rebuildWidgets();
		if (++this.refreshTimer >= 40) {
			this.refreshTimer = 0;
			ClientPlayNetworking.send(new PanelRequest(true));
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		g.fill(this.left, this.top, this.left + PANEL_WIDTH, this.top + PANEL_HEIGHT, 0xE0101820);
		g.fill(this.left, this.top, this.left + PANEL_WIDTH, this.top + 22, 0xFF7A1010);
		g.text(this.font, Component.literal("❄ Mythica Admin Panel").withStyle(ChatFormatting.BOLD),
				this.left + 8, this.top + 7, 0xFFFFFFFF);

		int x = this.left + 10;
		if (tab == 1) {
			this.extractStoryTab(g, x);
			super.extractRenderState(g, mouseX, mouseY, partialTick);
			return;
		}
		g.text(this.font, Component.literal("Christmas").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), x, this.top + 28, 0xFFFFFFFF);
		g.text(this.font, Component.literal(this.state.christmasMode()
				? "Active: snow weather. Coming later: decorations, adventures."
				: "Off: normal Minecraft weather.").withStyle(ChatFormatting.GRAY), x, this.top + 64, 0xFFFFFFFF);

		g.text(this.font, Component.literal("Weather").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), x, this.top + 82, 0xFFFFFFFF);
		g.text(this.font, weatherStatus(), x, this.top + 95, 0xFFFFFFFF);

		g.text(this.font, Component.literal("Creatures").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), x, this.top + 166, 0xFFFFFFFF);

		super.extractRenderState(g, mouseX, mouseY, partialTick);
	}

	private void extractStoryTab(GuiGraphicsExtractor g, int x) {
		StoryBeat beat = StoryBeat.byIndex(this.state.storyBeat());
		g.text(this.font, Component.literal("Christmas Story").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), x, this.top + 28, 0xFFFFFFFF);
		Component status;
		if (beat == StoryBeat.NOT_STARTED) {
			int ticks = this.state.storyTicksUntilStart();
			status = Component.literal("Not started").withStyle(ChatFormatting.WHITE).append(Component.literal(
					ticks < 0 ? "  (auto-start off)" : "  (starts in " + formatTicks(ticks) + ", once it's evening)")
					.withStyle(ChatFormatting.GRAY));
		} else {
			status = Component.literal(beat.chapter.label + ": ").withStyle(ChatFormatting.YELLOW)
					.append(Component.literal(beat.label).withStyle(ChatFormatting.WHITE));
		}
		g.text(this.font, status, x, this.top + 42, 0xFFFFFFFF);
		Component detail = !this.state.christmasMode()
				? Component.literal("Paused: Christmas Mode is off (World tab).").withStyle(ChatFormatting.RED)
				: beat.objective.isEmpty()
						? Component.literal(beat == StoryBeat.NOT_STARTED ? "Use Start to begin right away." : "Free play.")
								.withStyle(ChatFormatting.DARK_GRAY)
						: Component.literal("Objective: " + beat.objective).withStyle(ChatFormatting.GRAY);
		g.text(this.font, detail, x, this.top + 56, 0xFFFFFFFF);

		g.text(this.font, Component.literal("Jump to").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD), x, this.top + 134, 0xFFFFFFFF);
		g.text(this.font, Component.literal("Cinematic (only on this computer)").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD),
				x, this.top + 190, 0xFFFFFFFF);
		g.text(this.font, Component.literal("Tests").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), x, this.top + 246, 0xFFFFFFFF);
	}

	private Component weatherStatus() {
		String now;
		if (!this.state.raining()) now = "☀ Clear";
		else if (this.state.thundering()) now = this.state.christmasMode() ? "⚡ Blizzard" : "⚡ Thunderstorm";
		else now = this.state.christmasMode() ? "❄ Snowing" : "☂ Raining";
		String when = this.state.weatherLocked() ? "locked" : "changes in " + formatTicks(this.state.ticksUntilChange());
		return Component.literal("Now: ").withStyle(ChatFormatting.GRAY)
				.append(Component.literal(now).withStyle(ChatFormatting.WHITE))
				.append(Component.literal("  (" + when + ")").withStyle(ChatFormatting.DARK_GRAY));
	}

	private static String formatTicks(int ticks) {
		int seconds = ticks / 20;
		int hours = seconds / 3600;
		int minutes = (seconds % 3600) / 60;
		int secs = seconds % 60;
		return hours > 0 ? String.format("%d:%02d:%02d", hours, minutes, secs) : String.format("%d:%02d", minutes, secs);
	}

	private static int duration() {
		return DURATIONS[durationIndex];
	}

	private static void send(int action, int value) {
		ClientPlayNetworking.send(new AdminAction(action, value));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
