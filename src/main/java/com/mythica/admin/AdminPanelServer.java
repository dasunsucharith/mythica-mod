package com.mythica.admin;

import com.mythica.christmas.Christmas;
import com.mythica.christmas.ChristmasWeather;
import com.mythica.christmas.MythicaWorldData;
import com.mythica.entity.KrampusEntity;
import com.mythica.entity.ModEntities;
import com.mythica.entity.PugEntity;
import com.mythica.network.MythicaPayloads.AdminAction;
import com.mythica.network.MythicaPayloads.ChristmasSync;
import com.mythica.network.MythicaPayloads.PanelRequest;
import com.mythica.network.MythicaPayloads.PanelState;
import com.mythica.story.StoryBeat;
import com.mythica.story.StoryData;
import com.mythica.story.StoryDirector;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import com.mojang.brigadier.arguments.BoolArgumentType;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.WeatherData;
import net.minecraft.world.phys.Vec3;

/**
 * Server side of the admin panel. Every request is checked: only operators
 * (permission level 2, the same as /weather) can open the panel or press its buttons.
 */
public final class AdminPanelServer {
	private AdminPanelServer() {
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(server ->
				Christmas.setActive(MythicaWorldData.get(server).christmasMode()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> Christmas.setActive(false));

		// /mythica christmas [true|false]: same as the panel button, and works from the server console.
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
				Commands.literal("mythica")
						.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
						.then(Commands.literal("christmas")
								.executes(ctx -> {
									boolean on = Christmas.isActive();
									ctx.getSource().sendSuccess(() -> Component.literal("Christmas Mode is " + (on ? "ON" : "off") + "."), false);
									return on ? 1 : 0;
								})
								.then(Commands.argument("enabled", BoolArgumentType.bool())
										.executes(ctx -> {
											setChristmas(ctx.getSource().getServer(), BoolArgumentType.getBool(ctx, "enabled"));
											return 1;
										})))));

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
				sender.sendPacket(new ChristmasSync(Christmas.isActive())));

		ServerPlayNetworking.registerGlobalReceiver(PanelRequest.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!isAdmin(player)) {
				if (!payload.refresh()) {
					player.sendSystemMessage(Component.literal("Only operators can use the Mythica admin panel.")
							.withStyle(ChatFormatting.RED));
				}
				return;
			}
			sendState(player, !payload.refresh());
		});

		ServerPlayNetworking.registerGlobalReceiver(AdminAction.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!isAdmin(player)) return;
			handle(context.server(), player, payload);
			sendState(player, false);
		});
	}

	private static boolean isAdmin(ServerPlayer player) {
		return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
	}

	private static void handle(MinecraftServer server, ServerPlayer player, AdminAction action) {
		ServerLevel overworld = server.overworld();
		int duration = action.value();
		switch (action.action()) {
			case AdminAction.SET_CHRISTMAS -> setChristmas(server, action.value() != 0);
			case AdminAction.WEATHER_CLEAR -> server.setWeatherParameters(
					duration > 0 ? duration : ServerLevel.RAIN_DELAY.sample(overworld.getRandom()), 0, false, false);
			case AdminAction.WEATHER_PRECIPITATION -> server.setWeatherParameters(
					0, duration > 0 ? duration : ServerLevel.RAIN_DURATION.sample(overworld.getRandom()), true, false);
			case AdminAction.WEATHER_STORM -> server.setWeatherParameters(
					0, duration > 0 ? duration : ServerLevel.THUNDER_DURATION.sample(overworld.getRandom()), true, true);
			case AdminAction.LOCK_WEATHER ->
					overworld.getGameRules().set(GameRules.ADVANCE_WEATHER, action.value() == 0, server);
			case AdminAction.SUMMON_KRAMPUS -> summonKrampus(player);
			case AdminAction.SPAWN_PUG -> {
				PugEntity pug = PugEntity.spawnCompanion(player);
				if (pug != null) {
					player.sendSystemMessage(Component.literal("🐾 ").append(pug.getName())
							.append(" the pug is your new best friend! Right-click: stay/follow. Sneak + right-click: pet.")
							.withStyle(ChatFormatting.GOLD));
				}
			}
			case AdminAction.SPAWN_PIP -> {
				if (com.mythica.entity.PipEntity.spawnNear(player) != null) {
					player.sendSystemMessage(Component.literal("🎄 Pip the elf has arrived! Right-click Pip to chat.")
							.withStyle(ChatFormatting.GREEN));
				}
			}
			case AdminAction.DESPAWN_PIP -> {
				int removed = com.mythica.entity.PipEntity.despawnAll(server);
				player.sendSystemMessage(Component.literal(removed == 0 ? "There is no Pip nearby to remove."
						: "🎄 Removed Pip.").withStyle(ChatFormatting.GREEN));
			}
			case AdminAction.SPAWN_GOBLIN -> {
				if (com.mythica.entity.FrostGoblinEntity.spawnNear(player) != null) {
					player.sendSystemMessage(Component.literal("❄ A Frost Goblin appeared! Watch your hotbar...")
							.withStyle(ChatFormatting.AQUA));
				}
			}
			case AdminAction.DESPAWN_GOBLINS -> {
				int removed = com.mythica.entity.FrostGoblinEntity.despawnAll(server);
				player.sendSystemMessage(Component.literal(removed == 0 ? "There are no Frost Goblins nearby."
						: "❄ Removed " + removed + (removed == 1 ? " Frost Goblin" : " Frost Goblins")
								+ " (anything they stole was dropped).").withStyle(ChatFormatting.AQUA));
			}
			case AdminAction.SPAWN_FAIRY -> {
				if (com.mythica.entity.SnowFairyEntity.spawnNear(player) != null) {
					player.sendSystemMessage(Component.literal("✦ A Snow Fairy appeared! Stay close, she may lead you to a gift.")
							.withStyle(ChatFormatting.AQUA));
				}
			}
			case AdminAction.DESPAWN_FAIRIES -> {
				int removed = com.mythica.entity.SnowFairyEntity.despawnAll(server);
				player.sendSystemMessage(Component.literal(removed == 0 ? "There are no Snow Fairies nearby."
						: "✦ " + removed + (removed == 1 ? " Snow Fairy" : " Snow Fairies") + " fluttered away.")
						.withStyle(ChatFormatting.AQUA));
			}
			case AdminAction.SPAWN_REINDEER -> {
				if (com.mythica.entity.ReindeerEntity.spawnNear(player) != null) {
					player.sendSystemMessage(Component.literal("✦ Juniper the reindeer is lying hurt in the snow. "
							+ "Feed her a carrot or a cookie to help her up!").withStyle(ChatFormatting.GOLD));
				}
			}
			case AdminAction.DESPAWN_REINDEER -> {
				int removed = com.mythica.entity.ReindeerEntity.despawnAll(server);
				player.sendSystemMessage(Component.literal(removed == 0 ? "There are no reindeer nearby."
						: "✦ Removed " + removed + (removed == 1 ? " reindeer." : " reindeer.")).withStyle(ChatFormatting.GOLD));
			}
			case AdminAction.SPAWN_IMP -> {
				if (com.mythica.entity.ShadowImpEntity.spawnNear(player) != null) {
					player.sendSystemMessage(Component.literal("☾ A Shadow Imp crept out of the dark... keep a torch handy!")
							.withStyle(ChatFormatting.DARK_PURPLE));
				}
			}
			case AdminAction.DESPAWN_IMPS -> {
				int removed = com.mythica.entity.ShadowImpEntity.despawnAll(server);
				player.sendSystemMessage(Component.literal(removed == 0 ? "There are no Shadow Imps nearby."
						: "☾ " + removed + (removed == 1 ? " Shadow Imp melted" : " Shadow Imps melted") + " back into the shadows.")
						.withStyle(ChatFormatting.DARK_PURPLE));
			}
			case AdminAction.STORY_START -> {
				StoryDirector.start(server);
				player.sendSystemMessage(Component.literal("✦ The Christmas story begins...").withStyle(ChatFormatting.GOLD));
			}
			case AdminAction.STORY_JUMP -> {
				StoryBeat beat = StoryBeat.byIndex(action.value());
				StoryDirector.jump(server, beat);
				player.sendSystemMessage(Component.literal("✦ Story jumped to: " + beat.chapter.label
						+ (beat.chapter.label.isEmpty() ? "" : ", ") + beat.label).withStyle(ChatFormatting.GOLD));
			}
			case AdminAction.STORY_RESTART_CHAPTER -> {
				StoryDirector.restartChapter(server);
				player.sendSystemMessage(Component.literal("✦ Chapter restarted.").withStyle(ChatFormatting.GOLD));
			}
			case AdminAction.STORY_RESET -> {
				StoryDirector.reset(server);
				player.sendSystemMessage(Component.literal("✦ Story reset. It will start again 15-20 minutes from now (if auto-start is on).")
						.withStyle(ChatFormatting.GOLD));
			}
			case AdminAction.STORY_TEST -> {
				if (action.value() == 0) StoryDirector.testDialogue(player);
				else StoryDirector.testTitle(player);
			}
			case AdminAction.STORY_AUTO_START -> StoryDirector.setAutoStart(server, action.value() != 0);
			case AdminAction.DESPAWN_PUGS -> {
				int removed = despawnPugs(server);
				player.sendSystemMessage(Component.literal(removed == 0
						? "There are no pugs nearby to despawn."
						: "🐾 Despawned " + removed + (removed == 1 ? " pug." : " pugs.")).withStyle(ChatFormatting.GOLD));
			}
			default -> {
			}
		}
	}

	/**
	 * Removes every pug in the loaded parts of every dimension, with a puff of smoke.
	 * Pugs in unloaded areas, or packed into an offline player's save, are left alone.
	 */
	private static int despawnPugs(MinecraftServer server) {
		int removed = 0;
		for (ServerLevel level : server.getAllLevels()) {
			for (PugEntity pug : level.getEntities(EntityTypeTest.forClass(PugEntity.class), PugEntity::isAlive)) {
				level.sendParticles(ParticleTypes.POOF, pug.getX(), pug.getY() + 0.4, pug.getZ(), 12, 0.3, 0.3, 0.3, 0.02);
				pug.discard();
				removed++;
			}
		}
		return removed;
	}

	public static void setChristmas(MinecraftServer server, boolean on) {
		MythicaWorldData.get(server).setChristmasMode(on);
		Christmas.setActive(on);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(p, new ChristmasSync(on));
		}
		Component message = on
				? Component.literal("❄ Christmas Mode is ON. Let it snow! ❄").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
				: Component.literal("Christmas Mode is off. The snow will melt away soon.").withStyle(ChatFormatting.GRAY);
		server.getPlayerList().broadcastSystemMessage(message, false);
		if (on) {
			// Start the first snowfall right away.
			server.setWeatherParameters(0, ChristmasWeather.randomSnowLength(server.overworld().getRandom()), true, false);
		} else {
			// Back to vanilla weather: end the Christmas snowfall and let the normal cycle pick
			// the next rain. Leftover snow melts away on its own (see ChristmasMelt).
			ServerLevel overworld = server.overworld();
			WeatherData weather = overworld.getWeatherData();
			weather.setClearWeatherTime(0);
			weather.setRaining(false);
			weather.setRainTime(ServerLevel.RAIN_DELAY.sample(overworld.getRandom()));
			weather.setThundering(false);
			weather.setThunderTime(ServerLevel.RAIN_DELAY.sample(overworld.getRandom()));
		}
	}

	private static void summonKrampus(ServerPlayer player) {
		ServerLevel level = player.level();
		Vec3 look = player.getLookAngle().multiply(1, 0, 1).normalize().scale(8);
		int x = (int) Math.floor(player.getX() + look.x);
		int z = (int) Math.floor(player.getZ() + look.z);
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		KrampusEntity krampus = ModEntities.KRAMPUS.create(level, EntitySpawnReason.COMMAND);
		if (krampus == null) return;
		krampus.snapTo(x + 0.5, y, z + 0.5, player.getYRot() + 180f, 0f);
		level.addFreshEntity(krampus);
	}

	private static void sendState(ServerPlayer player, boolean open) {
		MinecraftServer server = player.level().getServer();
		WeatherData weather = server.overworld().getWeatherData();
		boolean raining = weather.isRaining();
		int ticks = raining ? weather.getRainTime()
				: weather.getClearWeatherTime() > 0 ? weather.getClearWeatherTime() : weather.getRainTime();
		boolean locked = !server.overworld().getGameRules().get(GameRules.ADVANCE_WEATHER);
		StoryData story = StoryData.get(server);
		ServerPlayNetworking.send(player, new PanelState(open, Christmas.isActive(), raining,
				raining && weather.isThundering(), ticks, locked, story.beat().ordinal(),
				StoryDirector.ticksUntilStart(server), story.autoStart()));
	}
}
