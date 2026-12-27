// The stage crew: saved progress, heroes, characters, enemies, dialogue and the objective line.
import { EnchantmentType, EntityDamageCause, ItemStack, system, world } from "@minecraft/server";
import { ActionFormData } from "@minecraft/server-ui";
import { dim } from "./worldgen.js";

// ------------------------------------------------------------ saved progress

const KEY = "mythica:save";
/** @type {{built: number, beat: string, stars: number, flags: Record<string, any>}} */
export const save = { built: 0, beat: "arrive", stars: 0, flags: {} };
export function load() {
	const raw = world.getDynamicProperty(KEY);
	if (typeof raw === "string") Object.assign(save, JSON.parse(raw));
}
export const store = () => world.setDynamicProperty(KEY, JSON.stringify(save));

// ------------------------------------------------------------ little helpers

export const dist = (a, b) => Math.hypot(a.x - b.x, a.y - b.y, a.z - b.z);
export const flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
export const same = (a, b) => a.x === b.x && a.y === b.y && a.z === b.z;
export const middle = (p, dy = 0) => ({ x: p.x + 0.5, y: p.y + dy, z: p.z + 0.5 });
export const pick = (list) => list[Math.floor(Math.random() * list.length)];
export const wait = (ticks) => new Promise((done) => system.runTimeout(() => done(undefined), ticks));
/** For things that may fail harmlessly: an unloaded chunk, a player who just left. */
export function quietly(fn) {
	try {
		return fn();
	} catch {
		return undefined;
	}
}

export const heroes = () => dim().getPlayers();
export function nearestHero(at) {
	let best;
	for (const p of heroes()) if (!best || dist(p.location, at) < dist(best.location, at)) best = p;
	return best;
}
export const anyoneNear = (at, r) => heroes().some((p) => dist(p.location, at) < r);

export function particles(id, at) {
	quietly(() => dim().spawnParticle(id, at));
}
export function sound(id, at, volume = 1, pitch = 1) {
	quietly(() => dim().playSound(id, at, { volume, pitch }));
}
export function soundAll(id, volume = 1, pitch = 1) {
	for (const p of heroes()) quietly(() => p.playSound(id, { volume, pitch }));
}
export function shake(intensity, seconds) {
	for (const p of heroes()) quietly(() => p.runCommand(`camerashake add @s ${intensity} ${seconds} positional`));
}
export function fade(seconds) {
	for (const p of heroes()) {
		quietly(() => p.camera.fade({ fadeColor: { red: 0, green: 0, blue: 0 }, fadeTime: { fadeInTime: 0.6, holdTime: seconds, fadeOutTime: 1 } }));
	}
}
export function title(text, subtitle = "") {
	for (const p of heroes()) quietly(() => p.onScreenDisplay.setTitle(text, { subtitle, fadeInDuration: 10, stayDuration: 70, fadeOutDuration: 20 }));
}

let track = "";
export function music(id) {
	if (id === track) return;
	track = id;
	for (const p of heroes()) playTrack(p);
}
export function playTrack(p) {
	quietly(() => (track ? p.playMusic(`mythica.music.${track}`, { loop: true, fade: 1.5, volume: 0.7 }) : p.stopMusic()));
}

export function moveHeroes(to, spread = 2) {
	heroes().forEach((p, i) => {
		const a = i * 2.4;
		const r = i === 0 ? 0 : spread;
		quietly(() => p.teleport({ x: to.x + 0.5 + r * Math.cos(a), y: to.y, z: to.z + 0.5 + r * Math.sin(a) }, { dimension: dim() }));
	});
}
export function rest() {
	for (const p of heroes()) {
		quietly(() => p.addEffect("regeneration", 100, { amplifier: 4, showParticles: false }));
		quietly(() => p.addEffect("saturation", 5, { amplifier: 1, showParticles: false }));
	}
}

// ------------------------------------------------------------ gifts

function enchanted(id, enchantments) {
	const item = new ItemStack(id, 1);
	const slot = item.getComponent("minecraft:enchantable");
	for (const [name, level] of enchantments) {
		quietly(() => slot?.addEnchantment({ type: new EnchantmentType(name), level }));
	}
	item.keepOnDeath = true;
	return item;
}
export function give(player, item) {
	const left = player.getComponent("minecraft:inventory")?.container?.addItem(item);
	if (left) player.dimension.spawnItem(left, player.location);
}
export const kept = (id, n = 1) => {
	const item = new ItemStack(id, n);
	item.keepOnDeath = true;
	return item;
};
export function elfGear(player) {
	give(player, enchanted("mythica:candy_cane_sword", [["sharpness", 5], ["fire_aspect", 2], ["looting", 3], ["knockback", 1]]));
	for (const piece of ["hat", "tunic", "leggings", "boots"]) give(player, enchanted(`mythica:elf_${piece}`, [["protection", 3]]));
	give(player, new ItemStack("minecraft:cookie", 32));
	give(player, new ItemStack("minecraft:golden_apple", 4));
}
export function starlightGear(player) {
	for (const piece of ["helmet", "chestplate", "leggings", "boots"]) give(player, enchanted(`mythica:starlight_${piece}`, [["protection", 4], ["thorns", 3]]));
}
const STARLIGHT = { Head: "helmet", Chest: "chestplate", Legs: "leggings", Feet: "boots" };
export function starlightGlow() {
	for (const p of world.getAllPlayers()) {
		const worn = p.getComponent("minecraft:equippable");
		// @ts-ignore: slot names are plain strings
		if (worn && Object.entries(STARLIGHT).every(([slot, piece]) => worn.getEquipment(slot)?.typeId === `mythica:starlight_${piece}`)) {
			quietly(() => p.addEffect("regeneration", 80, { amplifier: 1, showParticles: false }));
			quietly(() => p.addEffect("resistance", 80, { amplifier: 0, showParticles: false }));
		}
	}
}
export function holds(player, ...ids) {
	const bag = player.getComponent("minecraft:inventory")?.container;
	const item = bag?.getItem(player.selectedSlotIndex);
	return item && ids.includes(item.typeId) ? item.typeId : undefined;
}
export function spend(player) {
	const bag = player.getComponent("minecraft:inventory")?.container;
	const item = bag?.getItem(player.selectedSlotIndex);
	if (!bag || !item) return;
	if (item.amount > 1) {
		item.amount--;
		bag.setItem(player.selectedSlotIndex, item);
	} else bag.setItem(player.selectedSlotIndex, undefined);
}
export function carries(player, id) {
	const bag = player.getComponent("minecraft:inventory")?.container;
	for (let i = 0; bag && i < bag.size; i++) if (bag.getItem(i)?.typeId === id) return true;
	return false;
}

// ------------------------------------------------------------ characters
//
// Each story beat lists its cast. The crew spawns whoever is missing, sends home whoever isn't in
// the scene and removes doubles, so a reload or a restart can never leave two Pips.

const CAST = "mythica_cast";
const keyTag = (key) => `np:${key}`;
export const actor = (key) => dim().getEntities({ tags: [keyTag(key)] })[0];
export const keyOf = (entity) => entity.getTags().find((t) => t.startsWith("np:"))?.slice(3);

export function pose(entity, name) {
	quietly(() => entity.getProperty("mythica:pose") !== name && entity.setProperty("mythica:pose", name));
}
export function act(entity, animation) {
	if (entity) quietly(() => entity.playAnimation(`animation.mythica.${entity.typeId.split(":")[1]}.${animation}`, { blendOutTime: 0.2 }));
}

export function runCast(cast) {
	const here = heroes();
	if (!here.length) return;
	const wanted = new Map(cast.map((c) => [c.key, c]));
	const found = new Map();
	for (const e of dim().getEntities({ tags: [CAST] })) {
		const key = keyOf(e);
		if (!key || !wanted.has(key) || found.has(key)) quietly(() => e.remove());
		else found.set(key, e);
	}
	for (const c of cast) {
		let e = found.get(c.key);
		const home = c.follow ? here[0].location : c.at;
		if (!e) {
			if (!anyoneNear(home, 60) || !quietly(() => dim().isChunkLoaded(home))) continue;
			const at = c.follow ? { x: home.x + 1.5, y: home.y, z: home.z + (c.key === "pip" ? 1.5 : -1.5) } : middle(home);
			e = quietly(() => dim().spawnEntity(`mythica:${c.type}`, at, { spawnEvent: c.type === "yeti" || c.type === "goblin_chief" ? "mythica:story" : undefined }));
			if (!e) continue;
			e.addTag(CAST);
			e.addTag(keyTag(c.key));
			if (c.name) e.nameTag = c.name;
			for (const event of c.events ?? []) quietly(() => e.triggerEvent(event));
			if (c.yaw !== undefined) quietly(() => e.setRotation({ x: 0, y: c.yaw }));
			if (c.poof) particles("mythica:spark", { ...at, y: at.y + 1 });
		}
		if (!talking.has(c.key)) pose(e, c.pose ?? "none");
		if (c.stage !== undefined) quietly(() => e.setProperty("mythica:stage", c.stage));
		if (c.follow) follow(e);
		else if (!c.free && flat(e.location, middle(c.at)) > (c.roam ?? 1.5)) quietly(() => e.teleport(middle(c.at)));
	}
}

function follow(e) {
	const hero = nearestHero(e.location);
	if (!hero) return;
	const tame = e.getComponent("minecraft:tameable");
	if (tame && !tame.isTamed) quietly(() => tame.tame(hero));
	if (dist(hero.location, e.location) > 22 && hero.isOnGround) {
		const back = hero.getViewDirection();
		quietly(() => e.tryTeleport({ x: hero.location.x - back.x * 2, y: hero.location.y, z: hero.location.z - back.z * 2 }, { checkForBlocks: true }));
	}
}

// ------------------------------------------------------------ enemies

const FOE = "mythica_foe";
const SESSION = `run:${Math.floor(Math.random() * 1e9)}`;
let foes = new Set();
let missing = new Map();

export function clearFoes() {
	foes = new Set();
	missing = new Map();
	for (const e of dim().getEntities({ tags: [FOE] })) quietly(() => e.remove());
}
/** An enemy saved in a chunk from an earlier visit: its fight has restarted without it. */
export function dropStale(entity) {
	if (entity.hasTag(FOE) && !entity.hasTag(SESSION)) quietly(() => entity.remove());
}
export function enlist(entity, ...tags) {
	for (const t of [FOE, SESSION, ...tags]) entity.addTag(t);
	foes.add(entity.id);
	return entity;
}
export function spawnFoes(type, count, around, radius = 4) {
	const list = [];
	for (let i = 0; i < count; i++) {
		const a = Math.random() * Math.PI * 2, r = radius * (0.4 + Math.random() * 0.6);
		const at = { x: around.x + 0.5 + r * Math.cos(a), y: around.y + 0.1, z: around.z + 0.5 + r * Math.sin(a) };
		const e = quietly(() => dim().spawnEntity(`mythica:${type}`, at)) ?? quietly(() => dim().spawnEntity(`mythica:${type}`, middle(around)));
		if (!e) continue;
		list.push(enlist(e));
		particles(type === "shadow_imp" ? "mythica:ember" : "mythica:frost", { ...at, y: at.y + 0.8 });
	}
	sound(type === "shadow_imp" ? "mythica.shadow_imp.poof_in" : "mob.witch.celebrate", around, 1, 1.6);
	return list;
}
export const foeGone = (id) => foes.delete(id);
/** How many are still up. Anyone who has truly vanished stops counting after ten seconds. */
export function foesLeft(center) {
	for (const id of [...foes]) {
		if (quietly(() => world.getEntity(id)?.isValid)) missing.delete(id);
		else if (anyoneNear(center, 40)) {
			missing.set(id, (missing.get(id) ?? 0) + 1);
			if (missing.get(id) > 20) foes.delete(id);
		}
	}
	return foes.size;
}
/** Bring anyone who has wandered off back into the fight. */
export function gatherFoes(center, radius) {
	for (const id of foes) {
		const e = quietly(() => world.getEntity(id));
		if (e?.isValid && (dist(e.location, center) > radius || e.location.y < center.y - 12)) quietly(() => e.teleport(middle(center)));
	}
}

export function hurt(player, amount, by) {
	quietly(() => player.applyDamage(amount, by ? { cause: EntityDamageCause.magic, damagingEntity: by } : { cause: EntityDamageCause.magic }));
}
/** Mark a circle on the ground, wait, then strike everyone still standing in it. */
export async function strike(at, radius, delay, damage, by, spark = "mythica:ember", lift = 0.5) {
	for (let t = 0; t < delay; t += 5) {
		for (let i = 0; i < 10; i++) {
			const a = (i / 10) * Math.PI * 2 + t;
			particles("minecraft:basic_flame_particle", { x: at.x + radius * Math.cos(a), y: at.y + 0.2, z: at.z + radius * Math.sin(a) });
		}
		await wait(5);
	}
	particles(spark, { ...at, y: at.y + 0.6 });
	particles("minecraft:large_explosion", { ...at, y: at.y + 0.6 });
	sound("random.explode", at, 0.7, 1.3);
	for (const p of heroes()) {
		if (flat(p.location, at) < radius && Math.abs(p.location.y - at.y) < 3.5) {
			hurt(p, damage, by?.isValid ? by : undefined);
			const dx = p.location.x - at.x, dz = p.location.z - at.z, d = Math.hypot(dx, dz) || 1;
			quietly(() => p.applyKnockback({ x: (dx / d) * 1.2, z: (dz / d) * 1.2 }, lift));
		}
	}
}

// ------------------------------------------------------------ dialogue

const VOICES = {
	pip: ["§a", "Pip", "pip", 1.8], pug: ["§6", "Chico", "chico", 1.3], goblin: ["§b", "Frost Goblin", "goblin", 1.6],
	krampus: ["§4", "Krampus", "krampus", 0.6], chief: ["§3", "Chief Snaggletooth", "chief", 0.8], santa: ["§c", "Santa", "santa", 0.8],
	mayor: ["§d", "Mayor Clementine", "juniper", 1.3], holly: ["§d", "Holly", "juniper", 1.5], tinker: ["§e", "Grandpa Tinker", "juniper", 1.0],
	wick: ["§e", "Wick", "juniper", 1.4], bolt: ["§e", "Bolt", "juniper", 1.5], sprig: ["§e", "Sprig", "juniper", 1.7],
	nutmeg: ["§e", "Nutmeg", "juniper", 1.4], button: ["§e", "Button", "juniper", 2.0], cog: ["§e", "Cog and Rivet", "juniper", 1.3],
	tinsel: ["§e", "Tinsel", "juniper", 1.6], krampling: ["§4", "Krampling", "krampus", 1.5],
};
const talking = new Set();

function voice(player, speaker) {
	const pitch = VOICES[speaker][3];
	const id = speaker === "pug" ? "mob.wolf.bark" : ["goblin", "chief", "krampus", "krampling"].includes(speaker) ? "mob.witch.ambient" : "mob.villager.haggle";
	quietly(() => player.playSound(id, { volume: 0.7, pitch }));
}
const line = ([speaker, text]) => `${VOICES[speaker][0]}${VOICES[speaker][1]}§r: ${text}`;

/** A quick line in the chat, for the middle of the action. */
export function bark(speaker, text) {
	for (const p of heroes()) {
		quietly(() => p.sendMessage(line([speaker, text])));
		voice(p, speaker);
	}
}

async function showLines(player, lines) {
	for (let i = 0; i < lines.length; i++) {
		const [speaker, text] = lines[i];
		const [colour, name, face] = VOICES[speaker];
		quietly(() => player.sendMessage(line(lines[i])));
		voice(player, speaker);
		for (let tries = 0; ; tries++) {
			if (!player.isValid) return;
			const form = new ActionFormData().title(`${colour}§l${name}`).body(`\n${text}\n\n§8${i + 1} / ${lines.length}`)
				.button(i + 1 < lines.length ? "Next" : "Done", `textures/mythica/portrait/${face}`);
			const answer = await form.show(player);
			if (!answer.canceled) break;
			if (answer.cancelationReason !== "UserBusy") {              // closed it: the rest goes to the chat
				for (const rest of lines.slice(i + 1)) quietly(() => player.sendMessage(line(rest)));
				return;
			}
			if (tries > 20) return;
			await wait(10);
		}
	}
}

/** A conversation. The speakers turn to the heroes, and the story waits until it's been read. */
export async function scene(lines) {
	const speakers = [...new Set(lines.map(([s]) => s))];
	const turn = system.runInterval(() => {
		for (const s of speakers) {
			const e = actor(s);
			const hero = e && nearestHero(e.location);
			if (!e || !hero || e.typeId === "mythica:sleigh") continue;
			talking.add(s);
			quietly(() => e.lookAt(hero.getHeadLocation()));
			if (s === "pip" || e.typeId === "mythica:elf") pose(e, "talk");
			if (s === "pip" || s === "pug") quietly(() => e.triggerEvent("mythica:stay"));
		}
	}, 10);
	try {
		const readers = heroes().map((p) => showLines(p, lines).catch(() => undefined));
		// In multiplayer, nobody can hold up the story for ever.
		if (readers.length) await Promise.race([Promise.all(readers), Promise.race(readers).then(() => wait(20 * 30))]);
	} finally {
		system.clearRun(turn);
		for (const s of speakers) {
			talking.delete(s);
			const e = actor(s);
			if (e && (s === "pip" || s === "pug")) quietly(() => e.triggerEvent("mythica:go"));
		}
	}
}

// ------------------------------------------------------------ the objective line

const ARROWS = ["↑", "↗", "→", "↘", "↓", "↙", "←", "↖"];
export function showObjective(text, target) {
	for (const p of heroes()) {
		let way = "";
		if (target) {
			const dx = target.x + 0.5 - p.location.x, dz = target.z + 0.5 - p.location.z;
			const d = Math.round(dist(p.location, target));
			if (d > 5) {
				const turn = ((Math.atan2(-dx, dz) * 180) / Math.PI - p.getRotation().y + 720 + 22.5) % 360;
				way = `  §b${ARROWS[Math.floor(turn / 45)]} ${d}m`;
			}
		}
		quietly(() => p.onScreenDisplay.setActionBar(`§6★ §e${text}${way}`));
	}
	if (target) for (let i = 0; i < 6; i++) particles("minecraft:endrod", { x: target.x + 0.5, y: target.y + 1.5 + i * 1.5, z: target.z + 0.5 });
}
export const ticks = (list) => list.map(([done, label]) => (done ? `§a✔ ${label}` : `§7☐ ${label}`)).join("  ");
