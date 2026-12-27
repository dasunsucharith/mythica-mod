// Plays the whole story against a small stand-in for Bedrock's script API:
//     node bedrock/test/playthrough.mjs
// It proves the story can be finished and that every place can be walked to. It can't show how the
// game looks, sounds or feels: that still takes a real playthrough.
import { registerHooks } from "node:module";
import { readFileSync, existsSync } from "node:fs";

const HERE = new URL(".", import.meta.url);
const PACK = new URL("../../build/bedrock/", HERE);
registerHooks({
	resolve(spec, ctx, next) {
		if (spec === "@minecraft/server") return { url: "mock:server", shortCircuit: true };
		if (spec === "@minecraft/server-ui") return { url: "mock:ui", shortCircuit: true };
		return next(spec, ctx);
	},
	load(url, ctx, next) {
		if (url === "mock:server") return { format: "module", shortCircuit: true, source: `const M = globalThis.MOCK; export const { ${Object.keys(globalThis.MOCK).join(", ")} } = M;` };
		if (url === "mock:ui") return { format: "module", shortCircuit: true, source: "export const ActionFormData = globalThis.FORM;" };
		if (url.includes("/bedrock/scripts/")) return { format: "module", shortCircuit: true, source: readFileSync(new URL(url)) };
		return next(url, ctx);
	},
});

const problems = [];
const problem = (text) => { if (!problems.includes(text)) problems.push(text); };
console.warn = (text) => problem(String(text));

// ---------------------------------------------------------------- the stand-in world
const json = (path) => JSON.parse(readFileSync(new URL(path, PACK)));
const sounds = json("Mythica_RP/sounds/sound_definitions.json").sound_definitions;
const vox = new Map();
const vkey = (x, y, z) => (x + 2048) * 4194304 + (z + 2048) * 1024 + (y + 64);
const blockAt = (x, y, z) => vox.get(vkey(x, y, z));
const checkBlock = (id) => {
	if (id.startsWith("mythica:") && !existsSync(new URL(`Mythica_BP/blocks/${id.slice(8)}.json`, PACK))) problem(`unknown block ${id}`);
};
const signal = () => { const fns = []; return { subscribe: (f) => fns.push(f), fire: (e) => fns.forEach((f) => f(e)) }; };
const signals = () => new Proxy({}, { get: (t, k) => (t[k] ??= signal()) });

let tick = 0, areas = [], timers = [], intervals = [], jobs = [], nextId = 1;
const system = {
	get currentTick() { return tick; }, beforeEvents: signals(),
	run: (f) => timers.push([tick + 1, f]), runTimeout: (f, n) => timers.push([tick + Math.max(1, n), f]),
	runInterval: (f, n) => { const i = { f, n, id: nextId++ }; intervals.push(i); return i.id; },
	clearRun: (id) => { intervals = intervals.filter((i) => i.id !== id); }, runJob: (g) => jobs.push(g),
};
const props = () => { const m = new Map(); return { getDynamicProperty: (k) => m.get(k), setDynamicProperty: (k, v) => m.set(k, v) }; };
const entities = new Map();
const animations = {};
class Dim {
	constructor(id) { this.id = id; }
	loaded({ x, z }) { return areas.some((a) => a.dimension === this && x >= a.from.x - 15 && x <= a.to.x + 15 && z >= a.from.z - 15 && z <= a.to.z + 15) || players.some((p) => p.dimension === this && Math.hypot(p.location.x - x, p.location.z - z) < 64); }
	need(p) { if (![p.x, p.y, p.z].every(Number.isFinite)) problem(`bad position ${JSON.stringify(p)}`); if (!this.loaded(p)) throw new Error(`LocationInUnloadedChunkError ${p.x},${p.y},${p.z}`); }
	fillBlocks(v, type) {
		checkBlock(type);
		const [a, b] = [v.from, v.to], lo = {}, hi = {};
		for (const k of "xyz") { lo[k] = Math.min(a[k], b[k]); hi[k] = Math.max(a[k], b[k]); if (!Number.isInteger(a[k]) || !Number.isInteger(b[k])) problem("fill with fractions"); }
		if ((hi.x - lo.x + 1) * (hi.y - lo.y + 1) * (hi.z - lo.z + 1) > 32768) problem(`fill too large ${JSON.stringify([a, b])}`);
		this.need(lo); this.need(hi);
		for (let x = lo.x; x <= hi.x; x++) for (let z = lo.z; z <= hi.z; z++) for (let y = lo.y; y <= hi.y; y++) type.endsWith(":air") ? vox.delete(vkey(x, y, z)) : vox.set(vkey(x, y, z), type);
	}
	setBlockType(p, type) { this.fillBlocks({ from: p, to: p }, type); }
	setBlockPermutation(p, perm) { this.fillBlocks({ from: p, to: p }, perm.id); }
	isChunkLoaded(p) { return this.loaded(p); }
	getPlayers() { return players.filter((p) => p.dimension === this); }
	getEntities(q = {}) { return [...entities.values()].filter((e) => e.dimension === this && this.loaded(e.location) && (q.tags ?? []).every((t) => e.hasTag(t)) && (!q.type || e.typeId === q.type) && (!q.location || Math.hypot(e.location.x - q.location.x, e.location.y - q.location.y, e.location.z - q.location.z) < q.maxDistance)); }
	spawnEntity(type, at, o = {}) {
		this.need(at);
		const e = new Entity(type, at, this);
		if (type.startsWith("mythica:")) { e.def = json(`Mythica_BP/entities/${type.slice(8)}.json`)["minecraft:entity"]; if (o.spawnEvent) e.triggerEvent(o.spawnEvent); e.hp = e.max = e.def.components["minecraft:health"].value; }
		entities.set(e.id, e);
		return e;
	}
	spawnItem() {} spawnParticle(id) { if (id.startsWith("mythica:") && !existsSync(new URL(`Mythica_RP/particles/${id.slice(8)}.particle.json`, PACK))) problem(`unknown particle ${id}`); }
	playSound(id) { if (id.startsWith("mythica.") && !sounds[id]) problem(`unknown sound ${id}`); }
}
class Entity {
	constructor(typeId, at, dimension) { Object.assign(this, { typeId, id: String(nextId++), location: { ...at }, dimension, isValid: true, tags: new Set(), props: { "mythica:pose": "none" }, hp: 20, max: 20, nameTag: "" }, props2()); }
	addTag(t) { this.tags.add(t); } hasTag(t) { return this.tags.has(t); } getTags() { return [...this.tags]; }
	teleport(p, o = {}) { if (!this.isValid) throw new Error("InvalidEntity"); this.location = { x: p.x, y: p.y, z: p.z }; if (o.dimension) this.dimension = o.dimension; }
	tryTeleport(p) { this.teleport(p); return true; }
	remove() { this.isValid = false; entities.delete(this.id); }
	kill() { if (!this.isValid) return; world.afterEvents.entityDie.fire({ deadEntity: this }); this.remove(); }
	triggerEvent(n) { if (this.def && !(n in this.def.events)) problem(`${this.typeId} has no event ${n}`); }
	getProperty(k) { return this.props[k]; }
	setProperty(k, v) { const d = this.def?.description.properties[k]; if (d && (d.values ? !d.values.includes(v) : v < d.range[0] || v > d.range[1])) problem(`${this.typeId}: ${k} can't be ${v}`); this.props[k] = v; }
	playAnimation(id) { const c = id.split(".")[2]; animations[c] ??= json(`Mythica_RP/animations/${c}.animation.json`).animations; if (!animations[c][id]) problem(`unknown animation ${id}`); }
	getComponent(id) {
		if (id === "minecraft:health") return { currentValue: this.hp, effectiveMax: this.max, setCurrentValue: (v) => { this.hp = v; } };
		if (id === "minecraft:inventory") return { container: this.bag };
		if (id === "minecraft:rideable") return { addRider: () => true, ejectRider() {} };
		return undefined;
	}
	matches() { return false; } lookAt() {} setRotation() {} getRotation() { return { x: 0, y: 0 }; } getHeadLocation() { return this.location; } getViewDirection() { return { x: 0, y: 0, z: 1 }; }
	addEffect() {} applyKnockback() {} applyDamage() {} runCommand(c) { if (c.startsWith("clear")) this.bag.items = this.bag.items.map((i) => (i?.typeId === c.split(" ")[2] ? undefined : i)); }
}
const props2 = props;
class ItemStack {
	constructor(typeId, amount = 1) { this.typeId = typeId; this.amount = amount; if (typeId.startsWith("mythica:") && !existsSync(new URL(`Mythica_BP/items/${typeId.slice(8)}.json`, PACK))) problem(`unknown item ${typeId}`); }
	getComponent() { return { addEnchantment() {} }; }
}
class Player extends Entity {
	constructor(name) {
		super("minecraft:player", { x: 0, y: 70, z: 0 }, dims.overworld);
		Object.assign(this, { name, log: [], selectedSlotIndex: 0, isOnGround: true, isSneaking: true, camera: { fade() {} }, onScreenDisplay: { setTitle() {}, setActionBar: (t) => { this.bar = t; } } });
		const items = new Array(36).fill(undefined);
		this.bag = { size: 36, items, getItem: (i) => this.bag.items[i], setItem: (i, v) => { this.bag.items[i] = v; }, addItem: (v) => { const i = this.bag.items.indexOf(undefined); if (i < 0) return v; this.bag.items[i] = v; return undefined; } };
	}
	sendMessage(t) { this.log.push(t); } playSound(id) { dims.overworld.playSound(id); } playMusic(id) { dims.overworld.playSound(id); } stopMusic() {} spawnParticle(id) { dims.overworld.spawnParticle(id); } getGameMode() { return "Survival"; }
}
const dims = { overworld: new Dim("minecraft:overworld") };
const players = [];
const world = {
	afterEvents: signals(), beforeEvents: signals(), ...props(),
	tickingAreaManager: { hasTickingArea: (id) => areas.some((a) => a.id === id), removeTickingArea: (id) => { areas = areas.filter((a) => a.id !== id); }, createTickingArea: async (id, o) => { areas.push({ id, ...o }); } },
	getDimension: (id) => dims[id.replace("minecraft:", "")] ?? (() => { throw new Error(`no dimension ${id}`); })(),
	getAllPlayers: () => players, getEntity: (id) => entities.get(id), sendMessage() {}, setTimeOfDay() {}, getDifficulty: () => "Normal", setDifficulty() {}, getDefaultSpawnLocation: () => ({ x: 0, y: 70, z: 0 }),
};
globalThis.MOCK = {
	system, world, ItemStack, BlockVolume: class { constructor(from, to) { Object.assign(this, { from, to }); } }, BlockPermutation: { resolve: (id, states) => ({ id, states }) },
	EnchantmentType: class {}, EntityDamageCause: { magic: "magic" }, CommandPermissionLevel: {}, CustomCommandParamType: {}, CustomCommandStatus: {}, Difficulty: { Peaceful: "Peaceful", Easy: "Easy" },
};
globalThis.FORM = class { title() { return this; } body() { return this; } button(t, icon) { if (icon && !existsSync(new URL(`Mythica_RP/${icon}.png`, PACK))) problem(`no portrait ${icon}`); return this; } async show() { return { canceled: false, selection: 0 }; } };

const settle = () => new Promise((r) => setImmediate(r));
async function step(n = 1) {
	for (let i = 0; i < n; i++) {
		tick++;
		const due = timers.filter(([t]) => t <= tick);
		timers = timers.filter(([t]) => t > tick);
		for (const [, f] of due) f();
		for (const it of [...intervals]) if (tick % it.n === 0) it.f();
		jobs = jobs.filter((g) => { for (let k = 0; k < 400; k++) if (g.next().done) return false; return true; });
		await settle();
	}
}

// ---------------------------------------------------------------- play it
const commands = {};
await import("../scripts/main.js");
const { save } = await import("../scripts/stage.js");
const P = await import("../scripts/places.js");
const { BEATS } = await import("../scripts/story.js");
system.beforeEvents.startup.fire({ dimensionRegistry: { registerCustomDimension: (id) => { dims[id] = new Dim(id); } }, customCommandRegistry: { registerCommand: (c, f) => { commands[c.name] = f; } } });
world.afterEvents.worldLoad.fire({});
const hero = new Player("Hero");
players.push(hero);
world.afterEvents.playerSpawn.fire({ player: hero, initialSpawn: true });
for (let i = 0; i < 4000 && save.built < 57; i++) { await step(); if (hero.bar?.includes("99%")) await step(20); if (!jobs.length && !areas.length && save.built > 50) break; }
await step(10);
console.log(`Built in ${tick} mock ticks: ${save.built} pieces, ${vox.size.toLocaleString()} blocks`);

// Walkability, before the story opens anything: step up one, drop up to three.
const solid = (x, y, z) => { const b = blockAt(x, y, z); return b && !/present|campfire|lantern$/.test(b); };
const stand = (x, y, z) => solid(x, y - 1, z) && !solid(x, y, z) && !solid(x, y + 1, z);
function walk(from) {
	const seen = new Set([vkey(from.x, from.y, from.z)]), queue = [from];
	for (let i = 0; i < queue.length; i++) {
		const { x, y, z } = queue[i];
		for (const [dx, dz] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) for (const dy of [1, 0, -1, -2, -3]) {
			const n = { x: x + dx, y: y + dy, z: z + dz };
			if (!stand(n.x, n.y, n.z) || (dy === 1 && solid(x, y + 2, z))) continue;
			const k = vkey(n.x, n.y, n.z);
			if (!seen.has(k)) { seen.add(k); queue.push(n); }
			break;
		}
	}
	return seen;
}
const near = (seen, p, r = 2) => { for (let dx = -r; dx <= r; dx++) for (let dz = -r; dz <= r; dz++) for (const dy of [-1, 0, 1]) if (seen.has(vkey(p.x + dx, p.y + dy, p.z + dz))) return true; return false; };
const start = { x: -2, y: P.F, z: 9 };
let reach = walk(start);
const expect = (seen, name, p, yes = true, r) => { if (near(seen, p, r) !== yes) problem(`${name} should ${yes ? "" : "not "}be reachable on foot`); };
for (const [name, p] of Object.entries({ calendar: P.CALENDAR, "cave mouth": P.CAVE_MOUTH, "cave hall": P.CAVE_HALL, summit: P.SUMMIT, "hollow gate": P.HOLLOW_GATE, "hollow bell": { ...P.HOLLOW_BELL, y: P.F }, ...Object.fromEntries([...P.REINDEER.map((r) => [r.key, r]), ...P.CAVE_BELLS.map((b, i) => [`cave bell ${i}`, { ...b, y: P.F }]), ...P.HOLLOW_LAMPS.map((l, i) => [`lamp ${i}`, { ...l, y: P.F }]), ...P.COTTAGES.map((c, i) => [`cottage ${i}`, { ...c, y: P.F }])]) })) expect(reach, name, p, true, name.startsWith("cottage") ? 0 : 2);
expect(reach, "cave vault (sealed)", P.CAVE_VAULT, false);
let ice = walk(P.LANDING);
expect(ice, "tunnel", P.TUNNEL); expect(ice, "yard (sealed)", P.YARD, false); expect(ice, "keep (sealed)", P.SANTA_CELL, false, 0); expect(ice, "roof (sealed)", P.ROOF, false);

// The hero: goes where the objective points, touches what it asks for and wins every fight.
const seenBeats = [];
const hold = (id) => { hero.bag.items[0] = new ItemStack(id, 8); };
const tap = (e) => { world.beforeEvents.playerInteractWithEntity.fire({ player: hero, target: e }); };
const tapBlock = (p) => { if (!blockAt(p.x, p.y, p.z)) problem(`${save.beat}: nothing to tap at ${p.x},${p.y},${p.z}`); world.beforeEvents.playerInteractWithBlock.fire({ player: hero, block: { location: p }, isFirstEvent: true }); };
const npc = (k) => dims[P.DIM].getEntities({ tags: [`np:${k}`] })[0];
const at = (p) => hero.teleport({ x: p.x + 0.5, y: p.y, z: p.z + 0.5 });
const strikeAll = () => {
	for (const e of dims[P.DIM].getEntities({ tags: ["mythica_foe"] })) {
		if (e.typeId === "mythica:shadow_crow" || e.hasTag("star_wisp")) { world.afterEvents.projectileHitEntity.fire({ getEntityHit: () => ({ entity: e }) }); continue; }
		const blow = { hurtEntity: e, damage: 19, cancel: false };
		world.beforeEvents.entityHurt.fire(blow);
		if (!blow.cancel) { e.hp -= 19; if (e.hp <= 0) e.kill(); }
	}
};
const lit = new Set();
const moves = {
	arrive: () => at({ x: 5, y: P.F, z: 0 }), cave_run: () => at(P.CAVE_MOUTH), yeti: strikeAll,
	cave_bells: () => { const n = (hero.bar?.match(/\((\d)\/3\)/) ?? [])[1]; tapBlock(P.CAVE_BELLS[[0, 2, 1][Number(n ?? 0)]]); },
	hollow_prep: () => {
		const l = P.HOLLOW_LAMPS.find((x) => blockAt(x.x, x.y, x.z) !== "minecraft:glowstone"), n = P.NUTCRACKERS.findIndex((_, i) => !save.flags.wound[`nut${i}`]);
		if (l) { at({ ...l, y: P.F }); tapBlock(l); } else if (n >= 0) { at(P.NUTCRACKERS[n]); const e = npc(`nut${n}`); if (e) tap(e); } else tapBlock(P.HOLLOW_BELL);
	},
	reindeer: () => { const r = P.REINDEER.find((x) => !save.flags.herd[x.key]); if (!r) return; at(r); hold("minecraft:cookie"); strikeAll(); const e = npc(r.key); if (e) tap(e); },
	sleigh_fix: () => { at({ x: 9, y: P.F, z: -2 }); const e = npc("sleigh"); if (save.flags.fixed && e) tap(e); },
	flight: strikeAll,
	cages: () => { const c = P.CAGES.find((x) => !save.flags.freed[x.key]); if (!c) return; at({ x: Math.sign(c.x) * 10, y: P.F, z: c.z }); strikeAll(); tapBlock({ x: c.x - Math.sign(c.x), y: P.F + 1, z: c.z }); },
	climb: () => at(P.ROOF),
	krampus_bells: () => { const b = P.ROOF_BELLS.find((x) => blockAt(x.x, x.y, x.z)); if (b) tapBlock(b); },
	krampus_sack: () => { const l = P.ROOF_LAMPS.find((x) => blockAt(x.x, x.y, x.z) !== "minecraft:glowstone"); if (l) tapBlock(l); strikeAll(); },
	shrunk: () => { hold("minecraft:cookie"); const e = npc("krampling"); if (e) tap(e); },
	santa: () => { at({ x: 0, y: P.F, z: -440 }); tapBlock({ x: 0, y: P.F + 1, z: -443 }); },
	fly_home: () => { at({ x: 4, y: P.F, z: -366 }); const e = npc("sleigh"); if (e) tap(e); },
	light_star: () => tapBlock({ x: P.HOLLOW.x - 1, y: P.F + 1, z: P.HOLLOW.z }),
	celebrate: () => { const e = npc("santa"); if (e) tap(e); },
};
world.afterEvents.itemUse.fire({ itemStack: new ItemStack("mythica:sleigh_bell"), source: hero });
await step(40);
let stuck = 0, last = "";
const doubles = () => { const keys = [...entities.values()].flatMap((e) => (e.dimension.loaded(e.location) ? e.getTags().filter((t) => t.startsWith("np:")) : [])); return keys.filter((k, i) => keys.indexOf(k) !== i); };
while (save.beat !== "complete" && stuck < 1500) {
	if (save.beat !== last) { last = save.beat; stuck = 0; seenBeats.push(last); }
	stuck++;
	const goal = BEATS[last].target();
	if (goal && !["cave_run", "krampus_bells", "krampus_sack"].includes(last)) at(goal);
	if (last.startsWith("home_")) tapBlock(P.CALENDAR);
	else (moves[last] ?? strikeAll)();
	await step(10);
	if (stuck % 5 === 0 && doubles().length) problem(`${last}: doubled ${doubles()}`);
	// A reload in the middle of every beat must not break it.
	if (stuck === 2 && process.argv.includes("--reload")) { const S = await import("../scripts/story.js"); S.start(); }
}
await step(60);
console.log(`Story: ${seenBeats.join(" > ")} > ${save.beat}  (${Math.round(tick / 20)}s of mock time)`);
if (save.beat !== "complete") problem(`the story got stuck at ${save.beat}: ${hero.bar}`);
const missed = Object.keys(BEATS).filter((b) => !seenBeats.includes(b) && b !== "complete");
if (missed.length) problem(`beats never played: ${missed}`);
ice = walk(P.LANDING);
for (const [n, p] of Object.entries({ yard: P.YARD, keep: P.KEEP_DOOR, "Santa's cell": P.SANTA_CELL, roof: P.ROOF, gate: P.GATE })) expect(ice, `${n} (after)`, p);
hero.teleport({ x: -90, y: P.F, z: -8 });
expect(walk(start), "cave vault (open)", P.CAVE_VAULT);
for (const id of ["elf_hat", "candy_cane_sword", "starlight_helmet"]) if (!hero.bag.items.some((i) => i?.typeId === `mythica:${id}`)) problem(`the hero never got ${id}`);

console.log(problems.length ? `PROBLEMS (${problems.length}):\n- ${problems.join("\n- ")}` : "No problems found.");
process.exit(problems.length ? 1 : 0);
