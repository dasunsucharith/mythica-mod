package com.mythica.network;

import com.mythica.Mythica;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Messages between the admin panel (client) and the server. */
public final class MythicaPayloads {
	private MythicaPayloads() {
	}

	/** Client asks for the panel. {@code refresh} = the panel is already open and wants fresh numbers. */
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
			int ticksUntilChange, boolean weatherLocked) implements CustomPacketPayload {
		public static final Type<PanelState> TYPE = new Type<>(Mythica.id("panel_state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PanelState> CODEC = StreamCodec.composite(
				ByteBufCodecs.BOOL, PanelState::open,
				ByteBufCodecs.BOOL, PanelState::christmasMode,
				ByteBufCodecs.BOOL, PanelState::raining,
				ByteBufCodecs.BOOL, PanelState::thundering,
				ByteBufCodecs.VAR_INT, PanelState::ticksUntilChange,
				ByteBufCodecs.BOOL, PanelState::weatherLocked,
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

	public static void register() {
		PayloadTypeRegistry.serverboundPlay().register(PanelRequest.TYPE, PanelRequest.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(AdminAction.TYPE, AdminAction.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PanelState.TYPE, PanelState.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ChristmasSync.TYPE, ChristmasSync.CODEC);
	}
}
