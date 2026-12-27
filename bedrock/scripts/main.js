// Mythica: Christmas Adventure, Bedrock Edition. Wires the game's events to the story.
import { CommandPermissionLevel, CustomCommandParamType, CustomCommandStatus, Difficulty, system, world } from "@minecraft/server";
import * as P from "./places.js";
import { buildNorthPole, setCalendar, TOTAL_STEPS } from "./worldgen.js";
import {
	anyoneNear, dropStale, elfGear, foeGone, give, heroes, kept, keyOf, load, playTrack, quietly, save, starlightGear, starlightGlow, store,
} from "./stage.js";
import * as Story from "./story.js";

const HERE = "mythica:at_north_pole";
let ready = false;
let started = false;

system.beforeEvents.startup.subscribe((event) => {
	event.dimensionRegistry.registerCustomDimension(P.DIM);
	const command = (name, description, run, parameters = []) => event.customCommandRegistry.registerCommand(
		{ name: `mythica:${name}`, description, permissionLevel: CommandPermissionLevel.GameDirectors, cheatsRequired: false, mandatoryParameters: parameters },
		(origin, ...values) => {
			system.run(() => run(origin.sourceEntity, ...values));
			return { status: CustomCommandStatus.Success };
		});
	command("chapter", "Start the story from a chapter (1 to 5)", (player, n) => {
		if (!(n in Story.CHAPTERS)) player?.sendMessage("§cPick a chapter from 1 to 5.");
		else if (!ready) player?.sendMessage(notReady());
		else {
			if (player && !player.getDynamicProperty(HERE)) enter(player);
			system.runTimeout(() => Story.jump(n), 20);
		}
	}, [{ name: "chapter", type: CustomCommandParamType.Integer }]);
	command("checkpoint", "Go back to the story's last safe place", (player) => player?.getDynamicProperty(HERE) && toCheckpoint(player));
	command("bell", "Get another Sleigh Bell", (player) => player && give(player, kept("mythica:sleigh_bell")));
});

world.afterEvents.worldLoad.subscribe(() => {
	load();
	void prepare();
});

// ------------------------------------------------------------ getting the North Pole ready

const notReady = () => `§bThe North Pole is still waking up... §f${Math.floor((100 * save.built) / TOTAL_STEPS)}%`;

async function prepare() {
	for (let tries = 0; save.built < TOTAL_STEPS && tries < 5; tries++) {
		try {
			await buildNorthPole(save.built, (done) => {
				save.built = done;
				store();
				for (const p of world.getAllPlayers()) quietly(() => p.onScreenDisplay.setActionBar(notReady()));
			});
		} catch (e) {
			console.warn(`[Mythica] building the North Pole stopped at step ${save.built}: ${e}`);
			await new Promise((done) => system.runTimeout(() => done(undefined), 60));
		}
	}
	if (save.built < TOTAL_STEPS) {
		world.sendMessage("§c[Mythica] The North Pole couldn't be finished. Leave the world and open it again to carry on.");
		return;
	}
	ready = true;
	if (!heroes().length) world.sendMessage("§a[Mythica] The North Pole is ready! §fHold the Sleigh Bell and use it to begin.");
}

// ------------------------------------------------------------ coming and going

function enter(player) {
	const from = player.location;
	if (player.dimension.id !== P.DIM) {
		player.setDynamicProperty("mythica:home", from);
		player.setDynamicProperty("mythica:home_dim", player.dimension.id);
	}
	if (world.getDifficulty() === Difficulty.Peaceful) {
		world.setDifficulty(Difficulty.Easy);
		player.sendMessage("§7Peaceful would make the goblins vanish, so the difficulty is now Easy.");
	}
	player.setDynamicProperty(HERE, true);
	toCheckpoint(player);
	quietly(() => player.playSound("mythica.reindeer.jingle"));
	quietly(() => player.runCommand("fog @s push mythica:north_pole mythica"));
	system.runTimeout(() => {
		if (!started) {
			started = true;
			Story.start(save.beat === "arrive");
		}
		playTrack(player);
	}, 30);
}
function leave(player) {
	player.setDynamicProperty(HERE, false);
	quietly(() => player.runCommand("fog @s remove mythica"));
	quietly(() => player.stopMusic());
	const home = player.getDynamicProperty("mythica:home");
	const dimension = world.getDimension(String(player.getDynamicProperty("mythica:home_dim") ?? "overworld"));
	player.teleport(typeof home === "object" ? home : world.getDefaultSpawnLocation(), { dimension });
}
function toCheckpoint(player) {
	const at = Story.checkpoint();
	const spread = heroes().length ? Math.random() * 2 - 1 : 0;
	player.teleport({ x: at.x + 0.5 + spread, y: at.y, z: at.z + 0.5 + spread }, { dimension: world.getDimension(P.DIM) });
}

world.afterEvents.playerSpawn.subscribe(({ player, initialSpawn }) => {
	if (!player.getDynamicProperty("mythica:welcomed")) {
		player.setDynamicProperty("mythica:welcomed", true);
		give(player, kept("mythica:sleigh_bell"));
		player.sendMessage("§aA letter from Pip: §f\"To whoever finds this: HELP! I'm an elf from the North Pole, and something is very wrong up here. Ring this Sleigh Bell and come quickly!\"");
		player.sendMessage(ready ? "§7Hold the Sleigh Bell and use it to begin." : notReady());
	}
	if (!player.getDynamicProperty(HERE)) return;
	system.runTimeout(() => {
		if (!player.isValid) return;
		if (!initialSpawn || player.dimension.id !== P.DIM) enter(player);
		else {
			quietly(() => player.runCommand("fog @s push mythica:north_pole mythica"));
			if (!started && ready) {
				started = true;
				Story.start();
			} else playTrack(player);
		}
		if (!initialSpawn) player.sendMessage("§aPip: §fBig-folk! You're okay! That was a nasty tumble. Your story gear is still with you.");
	}, 10);
});

world.afterEvents.itemUse.subscribe(({ itemStack, source }) => {
	if (itemStack.typeId !== "mythica:sleigh_bell") return;
	if (source.dimension.id === P.DIM) leave(source);
	else if (ready) enter(source);
	else source.sendMessage(notReady());
});

// ------------------------------------------------------------ touching things
//
// Using an entity or block counts, and so does hitting it: that way it works the same with a
// mouse, a controller or a thumb.

const lastTouch = new Map();
function once(player) {
	const last = lastTouch.get(player.id) ?? -99;
	if (system.currentTick - last < 6) return false;
	lastTouch.set(player.id, system.currentTick);
	return true;
}
function touch(player, entity) {
	if (!entity.isValid || player.dimension.id !== P.DIM) return;
	const key = keyOf(entity);
	if (key && once(player)) Story.onTouch(player, entity, key);
}
world.beforeEvents.playerInteractWithEntity.subscribe(({ player, target }) => {
	system.run(() => quietly(() => touch(player, target)));
});
world.beforeEvents.playerInteractWithBlock.subscribe(({ player, block, isFirstEvent }) => {
	if (!isFirstEvent || player.dimension.id !== P.DIM) return;
	const at = { ...block.location };
	system.run(() => once(player) && Story.onBlock(player, at));
});
world.afterEvents.entityHitBlock.subscribe(({ damagingEntity, hitBlock }) => {
	if (damagingEntity.typeId !== "minecraft:player" || damagingEntity.dimension.id !== P.DIM) return;
	// @ts-ignore: checked just above that this is a player
	if (once(damagingEntity)) Story.onBlock(damagingEntity, { ...hitBlock.location });
});
world.afterEvents.entityHitEntity.subscribe(({ damagingEntity, hitEntity }) => {
	if (damagingEntity.typeId === "minecraft:player") {
		if (hitEntity.typeId === "mythica:shadow_crow" || hitEntity.hasTag("star_wisp")) Story.onShot(hitEntity);
		// @ts-ignore: checked just above that this is a player
		else quietly(() => touch(damagingEntity, hitEntity));
	} else if (damagingEntity.typeId.startsWith("mythica:")) {
		const short = damagingEntity.typeId.slice(8);
		const swing = { frost_goblin: "attack", shadow_imp: "attack", nutcracker: "attack", krampus: "attack", goblin_chief: "smash", yeti: "slam" }[short];
		if (swing) quietly(() => damagingEntity.playAnimation(`animation.mythica.${short}.${swing}`, { blendOutTime: 0.2 }));
	}
});
world.afterEvents.projectileHitEntity.subscribe((event) => {
	const hit = event.getEntityHit()?.entity;
	if (hit?.isValid && (hit.typeId === "mythica:shadow_crow" || hit.hasTag("star_wisp"))) Story.onShot(hit);
});

// ------------------------------------------------------------ fights

world.beforeEvents.entityHurt.subscribe((event) => {
	const { hurtEntity } = event;
	if (hurtEntity.hasTag("star_wisp") || (hurtEntity.hasTag("mythica_boss") && !Story.bossBlow(hurtEntity, event.damage))) event.cancel = true;
});
world.afterEvents.entityDie.subscribe(({ deadEntity }) => {
	foeGone(deadEntity.id);
});
world.afterEvents.entityLoad.subscribe(({ entity }) => {
	if (entity.typeId.startsWith("mythica:")) dropStale(entity);
});
world.afterEvents.entitySpawn.subscribe(({ entity, cause }) => {
	// The North Pole has its own creatures: no zombies wandering through the story.
	if (cause !== "Spawned") return;
	quietly(() => {
		if (entity.isValid && entity.dimension.id === P.DIM && entity.matches({ families: ["monster"] }) && !entity.typeId.startsWith("mythica:")) entity.remove();
	});
});
// The story's places stay standing.
world.beforeEvents.playerBreakBlock.subscribe((event) => {
	const { player, block } = event;
	if (player.dimension.id !== P.DIM || String(player.getGameMode()) === "Creative") return;
	const b = block.location;
	const inside = (x0, z0, x1, z1) => b.x >= x0 && b.x <= x1 && b.z >= z0 && b.z <= z1;
	if (inside(-118, -38, -56, 22) || inside(-12, -110, 12, -80) || inside(56, -28, 128, 46) || inside(-60, -480, 60, -350) || inside(-8, -8, 14, 10) || b.x > 300) event.cancel = true;
});

// ------------------------------------------------------------ the heartbeat

system.runInterval(() => {
	starlightGlow();
	if (!ready) return;
	for (const p of heroes()) {
		if (!p.getDynamicProperty(HERE)) p.setDynamicProperty(HERE, true);
		quietly(() => p.spawnParticle("mythica:snowfall", p.location));
		if (p.location.y < 40) {
			toCheckpoint(p);
			p.sendMessage("§aPip: §fWhoa! Got you! Mind the edge, big-folk.");
		}
		// Late joiners get what everyone else has.
		if (started && save.beat !== "arrive" && !p.getDynamicProperty("mythica:elf_gear")) {
			p.setDynamicProperty("mythica:elf_gear", true);
			elfGear(p);
		}
		if (save.beat === "complete" && !p.getDynamicProperty("mythica:starlight_gear")) {
			p.setDynamicProperty("mythica:starlight_gear", true);
			starlightGear(p);
		}
	}
	if (anyoneNear(P.CAMP, 40)) quietly(() => setCalendar(save.stars));
}, 40);

system.runInterval(() => {
	if (ready && started && heroes().length) Story.tick();
}, 10);
system.runInterval(() => {
	if (ready && started) Story.flyCrows();
}, 1);
