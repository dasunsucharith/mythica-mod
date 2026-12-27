// Builds the North Pole, one loaded piece at a time. Everything is worked out from the seed-free
// functions below, so a build that was interrupted carries on where it stopped.
import { BlockPermutation, BlockVolume, system, world } from "@minecraft/server";
import * as P from "./places.js";

const { G, F } = P;
const SNOW = "minecraft:snow";
const ICE = "minecraft:packed_ice";
const BLUE = "minecraft:blue_ice";
const LEAF = "mythica:frosted_pine_leaves";
const LIGHTS = "mythica:frosted_pine_lights";
const AIR = "minecraft:air";

export const dim = () => world.getDimension(P.DIM);

function random(seed) {
	let s = seed >>> 0;
	return () => {
		s = (s + 0x6d2b79f5) >>> 0;
		let t = Math.imul(s ^ (s >>> 15), 1 | s);
		t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
		return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
	};
}

const between = (v, a, b) => Math.max(0, Math.min(1, (v - a) / (b - a)));
const dist = (x, z, p) => Math.hypot(x - p.x, z - p.z);

// Places that need level ground: [centre, radius]
/** @type {[{x: number, z: number}, number][]} */
const FLAT = [
	[P.CAMP, 16], [P.HOLLOW, 40], [P.HOLLOW_GATE, 8], [{ x: 38, z: 66 }, 13], [{ x: -34, z: 74 }, 12], [{ x: -78, z: 56 }, 10],
	[P.BARN, 12], [P.CAVE_MOUTH, 8], [P.PORTAL, 7],
];

function onIsland(x, z) {
	const edge = 1 + 0.035 * Math.sin(Math.atan2(z + 15, x) * 9) + 0.02 * Math.sin(Math.atan2(z + 15, x) * 23);
	return Math.hypot(x / 137, (z + 15) / 150) < edge;
}

/** Blocks of hill above the ground at this spot. */
function relief(x, z) {
	const peak = dist(x, z, P.PEAK);
	let hill = Math.round(P.PEAK.height * (1 - between(peak, P.PEAK.top, P.PEAK.foot)));
	const cave = dist(x, z, P.CAVE);
	if (cave < 27) hill = Math.max(hill, Math.round(20 * Math.sqrt(1 - (cave / 27) ** 2)));
	if (hill > 0) return hill;
	let roll = 1.6 + 1.6 * Math.sin(x / 15) * Math.cos(z / 12) + 0.8 * Math.sin((x + z) / 8);
	for (const [p, r] of FLAT) roll *= between(dist(x, z, p), r, r + 8);
	return Math.max(0, Math.round(roll));
}

const isCaveHill = (x, z) => dist(x, z, P.CAVE) < 27;

function box(x0, y0, z0, x1, y1, z1, type) {
	dim().fillBlocks(new BlockVolume({ x: x0, y: y0, z: z0 }, { x: x1, y: y1, z: z1 }), type);
}
export function put(x, y, z, type) {
	dim().setBlockType({ x, y, z }, type);
}

/** Load an area, build in it, and let it go again. */
async function within(name, x0, z0, x1, z1, build) {
	const areas = world.tickingAreaManager;
	const id = `mythica_${name}`;
	if (areas.hasTickingArea(id)) areas.removeTickingArea(id);
	await areas.createTickingArea(id, { dimension: dim(), from: { x: x0, y: 0, z: z0 }, to: { x: x1, y: 0, z: z1 } });
	try {
		await new Promise((done, fail) => {
			system.runJob((function* () {
				try {
					yield* build();
					done(undefined);
				} catch (e) {
					fail(e);
				}
			})());
		});
	} finally {
		areas.removeTickingArea(id);
	}
}

// ------------------------------------------------------------ land

function* land(x0, z0, x1, z1) {
	let n = 0;
	for (let z = z0; z <= z1; z++) {
		let start = null, height = 0, icy = false;
		for (let x = x0; x <= x1 + 1; x++) {
			const inside = x <= x1 && onIsland(x, z);
			const h = inside ? relief(x, z) : -1;
			const ice = inside && isCaveHill(x, z);
			if (start !== null && (h !== height || ice !== icy)) {
				box(start, G - 6, z, x - 1, G - 1, z, "minecraft:stone");
				box(start, G, z, x - 1, G + height, z, icy ? ICE : SNOW);
				if (icy) box(start, G + height, z, x - 1, G + height, z, SNOW);
				start = null;
				if (++n % 24 === 0) yield;
			}
			if (inside && start === null) {
				start = x;
				height = h;
				icy = ice;
			}
		}
	}
	// Trees, presents and crystals, kept off the paths and the story's places.
	const roll = random(x0 * 7919 + z0 * 104729 + 26);
	for (let i = 0; i < 16; i++) {
		const x = Math.floor(x0 + 5 + roll() * (x1 - x0 - 9)), z = Math.floor(z0 + 5 + roll() * (z1 - z0 - 9));
		const kind = roll();
		const clear = [-4, 4].every((dx) => [-4, 4].every((dz) => onIsland(x + dx, z + dz)));
		if (!clear || dist(x, z, P.PEAK) < P.PEAK.foot - 14 || dist(x, z, P.CAVE) < 32 || onPath(x, z)
			|| FLAT.some(([p, r]) => dist(x, z, p) < r + 5)) continue;
		const y = F + relief(x, z);
		if (kind < 0.62) pine(x, y, z, 7 + Math.floor(roll() * 5), roll);
		else if (kind < 0.88) candyCane(x, y, z, 5 + Math.floor(roll() * 4), roll() < 0.5 ? 1 : -1);
		else put(x, y, z, `mythica:present_${["red", "green", "blue", "gold"][Math.floor(roll() * 4)]}`);
		yield;
	}
}

/** Keep trees off the straight lines between the camp and each landmark. */
function onPath(x, z) {
	return [P.CAVE_MOUTH, P.HOLLOW_GATE, { x: 0, z: -40 }].some((p) => {
		const len = Math.hypot(p.x, p.z);
		const along = (x * p.x + z * p.z) / len;
		return along > 0 && along < len && Math.abs(x * p.z - z * p.x) / len < 5;
	});
}

function pine(x, y, z, h, roll, lights = 0.12) {
	for (let i = 2; i <= h + 1; i++) {
		const r = i > h - 1 ? (i > h ? 0 : 1) : i % 2 === 0 ? Math.min(3, 1 + Math.floor((h - i) / 2)) : Math.min(2, 1 + Math.floor((h - i) / 3));
		for (let dx = -r; dx <= r; dx++) {
			for (let dz = -r; dz <= r; dz++) {
				if (r > 1 && Math.abs(dx) === r && Math.abs(dz) === r) continue;
				put(x + dx, y + i, z + dz, roll() < lights ? LIGHTS : LEAF);
			}
		}
	}
	box(x, y, z, x, y + h - 1, z, "mythica:frosted_pine_log");
}

function candyCane(x, y, z, h, side) {
	box(x, y, z, x, y + h, z, "mythica:candy_cane_log");
	put(x + side, y + h + 1, z, "mythica:candy_cane_log");
	put(x, y + h + 1, z, "mythica:candy_cane_log");
	put(x + 2 * side, y + h + 1, z, "mythica:candy_cane_log");
	put(x + 2 * side, y + h, z, "mythica:candy_cane_log");
}

// ------------------------------------------------------------ landmarks

function* camp() {
	setCalendar(0);
	for (const [x, z] of [[-8, 5], [5, 8], [-3, -9]]) {
		put(x, F, z, "minecraft:spruce_fence");
		put(x, F + 1, z, "minecraft:lantern");
	}
	for (const [x, z, c] of [[12, -2, "red"], [13, -9, "green"], [6, -10, "gold"], [14, -5, "blue"]]) put(x, F, z, `mythica:present_${c}`);
	put(-1, F, 4, "minecraft:campfire");
	box(-4, F, 4, -3, F, 4, "minecraft:spruce_log");
	yield;
}

function* cave() {
	const { x, z } = P.CAVE_HALL;
	// Main hall: a rounded chamber.
	for (let dy = 0; dy <= 9; dy++) {
		for (let dz = -10; dz <= 10; dz++) {
			const r = 1 - (dy / 10) ** 2 - (dz / 11) ** 2;
			if (r <= 0) continue;
			const w = Math.floor(12 * Math.sqrt(r));
			box(x - w, F + dy, z + dz, Math.min(x + w, x + 11), F + dy, z + dz, AIR);
		}
		yield;
	}
	box(-73, F, -10, -58, F + 4, -6, AIR);                                    // way in
	box(-105, F, -12, -96, F + 5, -4, AIR);                                   // vault
	box(-95, F, -10, -92, F + 3, -6, AIR);
	sealVault(true);
	for (const b of P.CAVE_BELLS) {
		box(b.x - 1, F, b.z - 1, b.x + 1, F + 3, b.z + 1, AIR);
		put(b.x, F, b.z, b.wool);
		put(b.x, b.y, b.z, "minecraft:bell");
	}
	for (const [lx, ly, lz] of [[-81, F + 9, -8], [-88, F + 4, -16], [-88, F + 4, 0], [-74, F + 5, -8], [-100, F + 6, -8], [-65, F + 5, -8]]) {
		put(lx, ly, lz, "minecraft:sea_lantern");
	}
	for (const cz of [-11, -5]) box(-58, F, cz, -58, F + 4, cz, BLUE);         // icy gateposts
	yield;
}

function* peak() {
	const top = P.SUMMIT.y;
	for (const z of [-50, -66]) {                                              // goblin lookouts
		const y = F + relief(5, z);
		box(5, y, z, 5, y + 4, z, "minecraft:spruce_fence");
		box(6, y + 3, z, 7, y + 4, z, "minecraft:red_wool");
	}
	yield;
	const c = P.CUB_CAGE;
	box(c.x - 5, top, c.z - 3, c.x + 5, top + 5, c.z + 3, ICE);
	box(c.x - 4, top, c.z - 2, c.x + 4, top + 4, c.z + 3, AIR);
	cage(c.x, top, c.z, true);
	put(c.x - 4, top + 4, c.z - 2, "minecraft:sea_lantern");
	put(c.x + 4, top + 4, c.z - 2, "minecraft:sea_lantern");
	yield;
}

/** A cage of iron bars, three blocks square, with its middle at x, z. */
export function cage(x, y, z, shut) {
	const bars = shut ? "minecraft:iron_bars" : AIR;
	for (let dx = -1; dx <= 1; dx++) {
		for (let dz = -1; dz <= 1; dz++) {
			if (dx || dz) box(x + dx, y, z + dz, x + dx, y + 2, z + dz, bars);
		}
	}
	box(x - 1, y + 3, z - 1, x + 1, y + 3, z + 1, shut ? "minecraft:spruce_planks" : AIR);
}

function* hollow() {
	const { x, z } = P.HOLLOW;
	// The great tree.
	for (let i = 0; i < 22; i++) {
		const r = Math.max(0, Math.round(7.5 * (1 - i / 22)) - (i % 3 === 2 ? 1 : 0));
		for (let dz = -r; dz <= r; dz++) {
			const w = Math.floor(Math.sqrt(r * r + r - dz * dz));
			box(x - w, F + 3 + i, z + dz, x + w, F + 3 + i, z + dz, LEAF);
		}
		if (i % 4 === 0) yield;
	}
	box(x - 1, F, z - 1, x + 1, F + 8, z + 1, "mythica:frosted_pine_log");
	yield;
	for (const [i, c] of P.COTTAGES.entries()) {
		yield* cottage(c.x, c.z, i);
	}
	for (const l of P.HOLLOW_LAMPS) {
		box(l.x, F, l.z, l.x, l.y - 1, l.z, "minecraft:spruce_fence");
		put(l.x, l.y, l.z, "minecraft:gray_concrete");
	}
	const b = P.HOLLOW_BELL;
	put(b.x, F, b.z, "mythica:gingerbread_bricks");
	put(b.x, b.y, b.z, "minecraft:bell");
	for (const dz of [-5, 5]) candyCane(P.HOLLOW_GATE.x, F, P.HOLLOW_GATE.z + dz, 7, 1);
	yield;
}

function* cottage(cx, cz, i) {
	const wall = i % 2 ? "mythica:gingerbread_bricks" : "mythica:gingerbread_block";
	box(cx - 3, F, cz - 3, cx + 3, F + 3, cz + 3, wall);
	box(cx - 2, F, cz - 2, cx + 2, F + 3, cz + 2, AIR);
	for (let r = 0; r <= 4; r++) box(cx - 4 + r, F + 4 + r, cz - 4 + r, cx + 4 - r, F + 4 + r, cz + 4 - r, "mythica:icing_block");
	// The door faces the great tree.
	const dx = P.HOLLOW.x - cx, dz = P.HOLLOW.z - cz;
	if (Math.abs(dx) > Math.abs(dz)) box(cx + 3 * Math.sign(dx), F, cz, cx + 3 * Math.sign(dx), F + 1, cz, AIR);
	else box(cx, F, cz + 3 * Math.sign(dz), cx, F + 1, cz + 3 * Math.sign(dz), AIR);
	if (Math.abs(dx) > Math.abs(dz)) for (const s of [-3, 3]) box(cx - 1, F + 1, cz + s, cx + 1, F + 2, cz + s, "minecraft:glass");
	else for (const s of [-3, 3]) box(cx + s, F + 1, cz - 1, cx + s, F + 2, cz + 1, "minecraft:glass");
	put(cx - 2, F, cz - 2, "minecraft:crafting_table");
	put(cx + 2, F, cz + 2, "minecraft:lantern");
	put(cx + 2, F, cz - 2, `mythica:present_${["red", "green", "blue", "gold"][i % 4]}`);
	yield;
}

function* wilds() {
	// Flurry's pond.
	const pond = P.REINDEER[0];
	for (let dz = -9; dz <= 9; dz++) {
		const w = Math.floor(Math.sqrt(81 - dz * dz));
		box(pond.x - w, G, pond.z + dz, pond.x + w, G, pond.z + dz, "minecraft:packed_ice");
	}
	box(pond.x - 1, G, pond.z - 1, pond.x + 1, G, pond.z + 1, SNOW);
	yield;
	// Nova's rocks.
	const nova = P.REINDEER[2];
	for (const [dx, dz, h] of [[-3, 0, 4], [-3, 2, 3], [-3, -2, 5], [0, -4, 4], [2, -4, 3], [-2, -4, 5], [0, 4, 3], [-2, 4, 4]]) {
		box(nova.x + dx - 1, F, nova.z + dz - 1, nova.x + dx, F + h, nova.z + dz, "minecraft:stone");
		put(nova.x + dx, F + h + 1, nova.z + dz, SNOW);
	}
	yield;
	// The old barn.
	const { x, z } = P.BARN;
	box(x - 6, F, z - 5, x + 6, F + 4, z + 5, "minecraft:red_concrete");
	box(x - 5, F, z - 4, x + 5, F + 4, z + 4, AIR);
	for (let r = 0; r <= 5; r++) box(x - 7, F + 5 + r, z - 6 + r, x + 7, F + 5 + r, z + 6 - r, SNOW);
	for (let r = 1; r <= 4; r++) box(x - 5, F + 4 + r, z - 5 + r, x + 5, F + 4 + r, z + 5 - r, AIR);
	box(x - 1, F, z - 5, x + 1, F + 2, z - 5, AIR);
	for (const dx of [-5, -4, 4, 5]) put(x + dx, F, z + 4, "minecraft:hay_block");
	put(x - 5, F, z - 4, "minecraft:lantern");
	put(x + 5, F, z - 4, "minecraft:lantern");
	yield;
}

function* fortressFloe() {
	for (let z = -474; z <= -352; z++) {
		const w = Math.floor(48 * Math.sqrt(Math.max(0, 1 - ((z + 413) / 63) ** 2)) + 3 * Math.sin(z / 4));
		if (w < 3) continue;
		box(-w, G - 4, z, w, G - 1, z, ICE);
		box(-w, G, z, w, G, z, SNOW);
		if (z % 8 === 0) yield;
	}
	// Outer wall, with battlements.
	const wall = (x0, z0, x1, z1) => {
		box(x0, F, z0, x1, F + 8, z1, ICE);
		for (let x = x0; x <= x1; x += 2) for (let z = z0; z <= z1; z += 2) put(x, F + 9, z, BLUE);
	};
	wall(-32, -385, 32, -384);
	yield;
	wall(-32, -458, 32, -457);
	yield;
	wall(-32, -456, -31, -386);
	yield;
	wall(31, -456, 32, -386);
	yield;
	for (const x of [-32, 32]) {
		for (const z of [-385, -457]) {
			box(x - 2, F, z - 2, x + 2, F + 13, z + 2, BLUE);
			put(x, F + 14, z, "minecraft:soul_lantern");
			yield;
		}
	}
	box(-2, F, -385, 2, F + 5, -384, "minecraft:iron_bars");
	// Goblin barracks.
	for (const x of [-20, 0, 20]) {
		box(x - 3, F, -398, x + 3, F + 3, -393, "minecraft:spruce_planks");
		box(x - 2, F, -397, x + 2, F + 2, -394, AIR);
		box(x - 1, F, -398, x + 1, F + 1, -398, AIR);
		box(x - 4, F + 4, -399, x + 4, F + 4, -392, SNOW);
		put(x + 2, F, -394, "minecraft:lantern");
		yield;
	}
}

function* keep() {
	const { x0, x1, z0, z1, roof } = P.KEEP;
	for (let y = F; y < roof; y += 5) box(x0, y, z0, x1, Math.min(y + 4, roof), z1, ICE);
	yield;
	for (let y = F; y < roof - 1; y += 5) box(x0 + 2, y, z0 + 2, x1 - 2, Math.min(y + 4, roof - 2), z1 - 2, AIR);
	yield;
	box(x0 + 2, G, z0 + 2, x1 - 2, G, z1 - 2, "minecraft:polished_deepslate");
	box(x0, roof, z0, x1, roof, z1, "minecraft:polished_deepslate");
	for (const [ax, az, bx, bz] of [[x0, z0, x1, z0], [x0, z1, x1, z1], [x0, z0, x0, z1], [x1, z0, x1, z1]]) {
		box(ax, roof + 1, az, bx, roof + 2, bz, BLUE);
	}
	keepDoor(true);
	yield;
	for (const c of P.CAGES) cage(c.x, F, c.z, true);
	santaCell(true);
	for (const z of [-422, -434, -444]) for (const x of [-7, 7]) put(x, G, z, "minecraft:sea_lantern");
	yield;
	// The stair up the outside of the keep, walled in so nobody skips ahead.
	for (let i = 0; i <= 15; i++) {
		const z = -418 - i;
		box(18, F, z, 20, F + i, z, "minecraft:quartz_block");
		box(21, F, z, 21, F + i + 3, z, BLUE);
	}
	box(18, F, -438, 21, roof, -434, "minecraft:quartz_block");
	box(21, roof + 1, -438, 21, roof + 3, -434, BLUE);
	box(18, roof + 1, -438, 20, roof + 3, -438, BLUE);
	box(x1, roof + 1, -437, x1, roof + 2, -434, AIR);
	stairDoor(true);
	yield;
	for (const l of P.ROOF_LAMPS) {
		box(l.x, roof + 1, l.z, l.x, l.y - 1, l.z, "minecraft:nether_brick_fence");
		put(l.x, l.y, l.z, "minecraft:gray_concrete");
	}
	roofBells(true);
	yield;
}

function* sky() {
	box(P.SKY.x - 9, P.SKY.y - 1, P.SKY.z - 8, P.SKY.x + 9, P.SKY.y - 1, P.SKY.z + 22, "minecraft:barrier");
	yield;
}

// ------------------------------------------------------------ parts the story changes

export function setCalendar(stars) {
	dim().setBlockPermutation(P.CALENDAR, BlockPermutation.resolve("mythica:advent_calendar", { "mythica:stars": stars }));
}
export const sealVault = (shut) => box(-95, F, -10, -94, F + 3, -6, shut ? BLUE : AIR);
export const digTunnel = () => box(P.TUNNEL.x - 1, F, -385, P.TUNNEL.x + 1, F + 2, -384, AIR);
export const openGate = () => box(-2, F, -385, 2, F + 5, -384, AIR);
export function closeFortress() {
	box(-2, F, -385, 2, F + 5, -384, "minecraft:iron_bars");
	box(P.TUNNEL.x - 1, F, -385, P.TUNNEL.x + 1, F + 2, -384, ICE);
}
export const keepDoor = (shut) => box(-2, F, -417, 2, F + 4, -416, shut ? BLUE : AIR);
export const stairDoor = (shut) => box(18, F, -417, 20, F + 3, -417, shut ? BLUE : AIR);
export function santaCell(shut) {
	box(-3, F, -443, 3, F + 4, -443, shut ? "minecraft:iron_bars" : AIR);
	for (const x of [-3, 3]) box(x, F, -447, x, F + 4, -443, "minecraft:iron_bars");
}
export function roofBells(there) {
	for (const b of P.ROOF_BELLS) {
		put(b.x, b.y - 1, b.z, "minecraft:chiseled_quartz_block");
		put(b.x, b.y, b.z, there ? "minecraft:bell" : AIR);
	}
}
export const light = (lamp, on) => put(lamp.x, lamp.y, lamp.z, on ? "minecraft:glowstone" : "minecraft:gray_concrete");

/** The curse lifts: lights on the great tree, a star on top, presents and candy canes. */
export function* restoreHollow() {
	const { x, z } = P.HOLLOW;
	const roll = random(2412);
	for (let i = 0; i < 22; i++) {
		const r = Math.max(0, Math.round(7.5 * (1 - i / 22)) - (i % 3 === 2 ? 1 : 0));
		for (let dz = -r; dz <= r; dz++) {
			const w = Math.floor(Math.sqrt(r * r + r - dz * dz));
			for (const sx of [x - w, x + w]) if (roll() < 0.45) put(sx, F + 3 + i, z + dz, LIGHTS);
		}
		yield;
	}
	box(x, F + 25, z, x, F + 27, z, "minecraft:gold_block");
	box(x - 1, F + 26, z, x + 1, F + 26, z, "minecraft:glowstone");
	put(x, F + 26, z - 1, "minecraft:glowstone");
	put(x, F + 26, z + 1, "minecraft:glowstone");
	for (const l of P.HOLLOW_LAMPS) light(l, true);
	for (let i = 0; i < 14; i++) {
		const a = roll() * Math.PI * 2, r = 9 + roll() * 3;
		put(Math.round(x + r * Math.cos(a)), F, Math.round(z + r * Math.sin(a)), `mythica:present_${["red", "green", "blue", "gold"][i % 4]}`);
		yield;
	}
}

// ------------------------------------------------------------ the whole job

const TILE = 48;
const STEPS = [];
for (let x = -148; x < 148; x += TILE) {
	for (let z = -176; z < 144; z += TILE) {
		STEPS.push([`land_${STEPS.length}`, x, z, x + TILE - 1, z + TILE - 1, () => land(x, z, x + TILE - 1, z + TILE - 1)]);
	}
}
STEPS.push(
	["camp", -20, -20, 20, 20, camp],
	["cave", -118, -40, -50, 24, cave],
	["peak", -16, -112, 16, -44, peak],
	["hollow", 54, -30, 130, 46, hollow],
	["pond", -90, 40, 76, 100, wilds],
	["floe", -56, -476, 56, -350, fortressFloe],
	["keep", -40, -456, 40, -410, keep],
	["sky", 380, -20, 420, 30, sky],
);
export const TOTAL_STEPS = STEPS.length;

/** Build from `from` on, calling `progress(done)` after each piece so it can be saved. */
export async function buildNorthPole(from, progress) {
	for (let i = from; i < STEPS.length; i++) {
		const [name, x0, z0, x1, z1, build] = STEPS[i];
		await within(name, x0, z0, x1, z1, build);
		progress(i + 1);
	}
}
