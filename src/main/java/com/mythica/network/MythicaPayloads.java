package com.mythica.network;

import com.mythica.Mythica;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/** Messages between the client (admin panel, story HUD) and the server. */
public final class MythicaPayloads {
	private MythicaPayloads() {
	}

	/** Client asks for the panel. {@code refresh} = the panel is already open and wants fresh numbers. */
	/** Pip's Map: hold right-click and scroll to zoom ({@code in} = scrolled up). */
	public record MapZoom(boolean in) implements CustomPacketPayload {
		public static final Type<MapZoom> TYPE = new Type<>(Mythica.id("map_zoom"));
		public static final StreamCodec<RegistryFriendlyByteBuf, MapZoom> CODEC =
				StreamCodec.composite(ByteBufCodecs.BOOL, MapZoom::in, MapZoom::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record PanelRequest(boolean refresh) implements CustomPacketPayload {
		public static final Type<PanelRequest> TYPE = new Type<>(Mythica.id("panel_request"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PanelRequest> CODEC =
				StreamCodec.composite(ByteBufCodecs.BOOL, PanelRequest::refresh, PanelRequest::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Current world state for the panel. {@code open} = open the screen (false = just update it). */
	public record PanelState(boolean open, boolean christmasMode, boolean raining, boolean thundering,
			int ticksUntilChange, boolean weatherLocked, int storyBeat, int storyTicksUntilStart,
			boolean storyAutoStart) implements CustomPacketPayload {
		public static final Type<PanelState> TYPE = new Type<>(Mythica.id("panel_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PanelState> CODEC = StreamCodec.composite(
				ByteBufCodecs.BOOL, PanelState::open,
				ByteBufCodecs.BOOL, PanelState::christmasMode,
				ByteBufCodecs.BOOL, PanelState::raining,
				ByteBufCodecs.BOOL, PanelState::thundering,
				ByteBufCodecs.VAR_INT, PanelState::ticksUntilChange,
				ByteBufCodecs.BOOL, PanelState::weatherLocked,
				ByteBufCodecs.VAR_INT, PanelState::storyBeat,
				ByteBufCodecs.INT, PanelState::storyTicksUntilStart,
				ByteBufCodecs.BOOL, PanelState::storyAutoStart,
				PanelState::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** A button press in the panel. {@code value} depends on the action (on/off, or a duration in ticks). */
	public record AdminAction(int action, int value) implements CustomPacketPayload {
		public static final int SET_CHRISTMAS = 0;
		public static final int WEATHER_CLEAR = 1;
		public static final int WEATHER_PRECIPITATION = 2;
		public static final int WEATHER_STORM = 3;
		public static final int LOCK_WEATHER = 4;
		public static final int SUMMON_KRAMPUS = 5;
		public static final int SPAWN_PUG = 6;
		public static final int DESPAWN_PUGS = 7;
		public static final int SPAWN_PIP = 8;
		public static final int DESPAWN_PIP = 9;
		public static final int SPAWN_GOBLIN = 10;
		public static final int DESPAWN_GOBLINS = 11;
		public static final int SPAWN_FAIRY = 12;
		public static final int DESPAWN_FAIRIES = 13;
		public static final int SPAWN_REINDEER = 14;
		public static final int DESPAWN_REINDEER = 15;
		public static final int SPAWN_IMP = 16;
		public static final int DESPAWN_IMPS = 17;
		/** Story tab. STORY_JUMP's value is the beat index; STORY_TEST's is 0 = dialogue, 1 = title card. */
		public static final int STORY_START = 18;
		public static final int STORY_JUMP = 19;
		public static final int STORY_RESTART_CHAPTER = 20;
		public static final int STORY_RESET = 21;
		public static final int STORY_TEST = 22;
		public static final int STORY_AUTO_START = 23;

		public static final Type<AdminAction> TYPE = new Type<>(Mythica.id("admin_action"));
		public static final StreamCodec<RegistryFriendlyByteBuf, AdminAction> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, AdminAction::action,
				ByteBufCodecs.VAR_INT, AdminAction::value,
				AdminAction::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Tells every client whether Christmas Mode is on (sent on join and on every change). */
	public record ChristmasSync(boolean active) implements CustomPacketPayload {
		public static final Type<ChristmasSync> TYPE = new Type<>(Mythica.id("christmas_sync"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ChristmasSync> CODEC =
				StreamCodec.composite(ByteBufCodecs.BOOL, ChristmasSync::active, ChristmasSync::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/**
	 * Where the story is, for the tracker. {@code beat} is a StoryBeat index; the client
	 * looks up the objective text itself. {@code checklist} is an optional list under the
	 * objective ("+Flurry;-Bramble;..."; + is done), empty for none.
	 */
	public record StorySync(int beat, String checklist) implements CustomPacketPayload {
		public static final Type<StorySync> TYPE = new Type<>(Mythica.id("story_sync"));
		public static final StreamCodec<RegistryFriendlyByteBuf, StorySync> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, StorySync::beat,
				ByteBufCodecs.STRING_UTF8, StorySync::checklist,
				StorySync::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** A big chapter title card ("CHAPTER 1" / "The Frozen Cave"). */
	public record TitleCard(String title, String subtitle) implements CustomPacketPayload {
		public static final Type<TitleCard> TYPE = new Type<>(Mythica.id("title_card"));
		public static final StreamCodec<RegistryFriendlyByteBuf, TitleCard> CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8, TitleCard::title,
				ByteBufCodecs.STRING_UTF8, TitleCard::subtitle,
				TitleCard::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** One line of dialogue. {@code speaker} is an id the client has a name and face for (pip, chico, krampus...). */
	public record DialogueLine(String speaker, String text) {
		public static final StreamCodec<RegistryFriendlyByteBuf, DialogueLine> CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8, DialogueLine::speaker,
				ByteBufCodecs.STRING_UTF8, DialogueLine::text,
				DialogueLine::new);
	}

	/**
	 * A conversation to play. {@code blocking} = a proper conversation in a dialogue box the
	 * player clicks through; otherwise the lines play at the bottom of the screen on their own
	 * while the player keeps moving (taunts, barks). The client answers with {@link DialogueDone}.
	 */
	public record Dialogue(String id, boolean blocking, List<DialogueLine> lines) implements CustomPacketPayload {
		public static final Type<Dialogue> TYPE = new Type<>(Mythica.id("dialogue"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Dialogue> CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8, Dialogue::id,
				ByteBufCodecs.BOOL, Dialogue::blocking,
				DialogueLine.CODEC.apply(ByteBufCodecs.list(64)), Dialogue::lines,
				Dialogue::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Roll the credits (the story's over). */
	public record Credits() implements CustomPacketPayload {
		public static final Type<Credits> TYPE = new Type<>(Mythica.id("credits"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Credits> CODEC = StreamCodec.unit(new Credits());

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** The player finished (or skipped) a dialogue, so the story can carry on. */
	public record DialogueDone(String id) implements CustomPacketPayload {
		public static final Type<DialogueDone> TYPE = new Type<>(Mythica.id("dialogue_done"));
		public static final StreamCodec<RegistryFriendlyByteBuf, DialogueDone> CODEC =
				StreamCodec.composite(ByteBufCodecs.STRING_UTF8, DialogueDone::id, DialogueDone::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public static void register() {
		PayloadTypeRegistry.serverboundPlay().register(PanelRequest.TYPE, PanelRequest.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(MapZoom.TYPE, MapZoom.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(AdminAction.TYPE, AdminAction.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PanelState.TYPE, PanelState.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ChristmasSync.TYPE, ChristmasSync.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(StorySync.TYPE, StorySync.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(TitleCard.TYPE, TitleCard.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Dialogue.TYPE, Dialogue.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Credits.TYPE, Credits.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(DialogueDone.TYPE, DialogueDone.CODEC);
	}
}
