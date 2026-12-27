// Where everything is at the North Pole. Ground is y 64, so feet are at y 65.
export const DIM = "mythica:north_pole";
export const G = 64;
export const F = G + 1;

export const CAMP = { x: 0, y: F, z: 0 };
export const CALENDAR = { x: -4, y: F, z: -3 };
export const SLEIGH = { x: 9, y: F, z: -6 };

export const CAVE = { x: -88, z: -8 };
export const CAVE_MOUTH = { x: -59, y: F, z: -8 };
export const CAVE_HALL = { x: -81, y: F, z: -8 };
export const CAVE_VAULT = { x: -100, y: F, z: -8 };
export const CAVE_BELLS = [
	{ x: -91, y: F + 1, z: -14, colour: "§cRED", wool: "minecraft:red_wool" },
	{ x: -91, y: F + 1, z: -8, colour: "§9BLUE", wool: "minecraft:blue_wool" },
	{ x: -91, y: F + 1, z: -2, colour: "§6GOLD", wool: "minecraft:yellow_wool" },
];

export const PEAK = { x: 0, z: -95, height: 34, top: 12, foot: 58 };
export const SUMMIT = { x: 0, y: F + PEAK.height, z: -92 };
export const CUB_CAGE = { x: 0, y: SUMMIT.y, z: -103 };

export const HOLLOW = { x: 92, y: F, z: 8 };
export const HOLLOW_GATE = { x: 60, y: F, z: 8 };
export const HOLLOW_BELL = { x: 82, y: F + 1, z: 18 };
export const HOLLOW_LAMPS = [0, 1, 2, 3, 4, 5].map((i) => {
	const a = ((i + 0.5) * Math.PI) / 3;
	return { x: Math.round(HOLLOW.x + 15 * Math.cos(a)), y: F + 3, z: Math.round(HOLLOW.z + 15 * Math.sin(a)) };
});
export const NUTCRACKERS = [{ x: 72, y: F, z: 2 }, { x: 72, y: F, z: 14 }, { x: 80, y: F, z: 8 }];
export const COTTAGES = [40, 90, 140, 220, 270, 320].map((deg) => {
	const a = (deg * Math.PI) / 180;
	return { x: Math.round(HOLLOW.x + 27 * Math.cos(a)), z: Math.round(HOLLOW.z + 27 * Math.sin(a)) };
});

export const REINDEER = [
	{ key: "Flurry", x: 38, y: F, z: 66, hint: "out on a frozen pond" },
	{ key: "Bramble", x: -34, y: F, z: 74, hint: "hiding in a herd of deer" },
	{ key: "Nova", x: -78, y: F, z: 56, hint: "cornered against the rocks" },
	{ key: "Pepper", x: 60, y: F, z: 88, hint: "in the old elf barn" },
	{ key: "Sleet", x: 65, y: F, z: 88, hint: "in the old elf barn" },
];
export const BARN = { x: 62, z: 88 };

// The sleigh ride: an invisible deck high in the night sky. The air rushes past; the deck stays put.
export const SKY = { x: 400, y: 200, z: 0 };

// Krampus's fortress stands on its own ice floe, far to the north.
export const LANDING = { x: 0, y: F, z: -370 };
export const WRECK = { x: 7, y: F, z: -367 };
export const GATE = { x: 0, y: F, z: -381 };
export const TUNNEL = { x: 14, y: F, z: -381 };
export const YARD = { x: 0, y: F, z: -400 };
export const KEEP = { x0: -17, x1: 17, z0: -450, z1: -416, roof: 80 };
export const KEEP_DOOR = { x: 0, y: F, z: -414 };
export const CAGES = [
	{ key: "wick", x: -13, y: F, z: -424 },
	{ key: "bolt", x: 13, y: F, z: -424 },
	{ key: "sprig", x: -13, y: F, z: -432 },
	{ key: "nutmeg", x: 13, y: F, z: -432 },
	{ key: "button", x: -13, y: F, z: -440 },
	{ key: "tinker", x: 13, y: F, z: -440 },
];
export const SANTA_CELL = { x: 0, y: F, z: -446 };
export const STAIR = { x: 19, y: F, z: -414 };
export const ROOF = { x: 0, y: KEEP.roof + 1, z: -433 };
export const ROOF_BELLS = [
	{ x: -11, y: KEEP.roof + 2, z: -446 },
	{ x: 11, y: KEEP.roof + 2, z: -446 },
	{ x: 0, y: KEEP.roof + 2, z: -421 },
];
export const ROOF_LAMPS = [
	{ x: -14, y: KEEP.roof + 3, z: -447 },
	{ x: 14, y: KEEP.roof + 3, z: -447 },
	{ x: -14, y: KEEP.roof + 3, z: -419 },
	{ x: 14, y: KEEP.roof + 3, z: -419 },
];
export const PORTAL = { x: 92, y: F, z: 44 };
