// The adventure, from the crash to Santa's thank-you. Each beat says who is there (cast), what to do
// (objective, target) and what happens when it starts (enter), as it runs (tick) and when the heroes
// touch someone or something (touch, block).
import { ItemStack, system, world } from "@minecraft/server";
import * as P from "./places.js";
import * as W from "./worldgen.js";
import {
	act, actor, anyoneNear, bark, carries, clearFoes, dist, enlist, fade, flat, foesLeft, gatherFoes, give, heroes, holds, hurt,
	kept, middle, moveHeroes, music, nearestHero, particles, pick, pose, quietly, rest, runCast, same, save, scene as playScene, shake,
	showObjective, sound, soundAll, spawnFoes, spend, store, strike, ticks, title, wait as pause,
} from "./stage.js";

const flags = () => save.flags;
/** Things only this visit to the beat needs to remember. */
let now = {};
let busy = false;
let visit = 0;

/** Waiting inside a beat. If the story has moved on by the time it's over, the old scene simply stops there. */
async function still(promise) {
	const mine = visit;
	await promise;
	if (mine !== visit) await new Promise(() => undefined);
}
const scene = (lines) => still(playScene(lines));
const wait = (time) => still(pause(time));

const PIP = { key: "pip", type: "pip", name: "§aPip", follow: true };
const CHICO = { key: "pug", type: "pug", name: "§6Chico", follow: true };
const FRIENDS = [PIP, CHICO];
const elf = (key, name, look, at, more = {}) => ({ key, type: "elf", name: `§e${name}`, at, events: look ? [`mythica:variant_${look}`] : [], ...more });
// Elf looks: baker 0/1, lamplighter 2/3, mechanic 4/5, toymaker 6/7, wrapper 8/9 (even: male, odd: female)
const LOOKS = { wick: 2, bolt: 5, sprig: 9, nutmeg: 1, button: 8, tinker: 6 };
const NAMES = { wick: "Wick", bolt: "Bolt", sprig: "Sprig", nutmeg: "Nutmeg", button: "Button", tinker: "Grandpa Tinker" };
const VILLAGERS = [
	elf("mayor", "Mayor Clementine", 7, { x: 83, y: P.F, z: 12 }),
	elf("holly", "Holly", 1, { x: 80, y: P.F, z: 4 }),
];
const wreck = (at, how) => ({ key: "sleigh", type: "sleigh", at, yaw: 20, pose: how });

function starScene(n, lines) {
	return async () => {
		save.stars = n;
		store();
		quietly(() => W.setCalendar(n));
		for (const p of heroes()) quietly(() => p.runCommand("clear @s mythica:star_fragment"));
		soundAll("mythica.pip.sparkle");
		soundAll("random.levelup", 0.7);
		particles("mythica:spark", middle(P.CALENDAR, 1));
		title(`§6★ ${n} of 5`, "§eThe Star shines a little brighter");
		await wait(50);
		await scene(lines);
	};
}
/** Carry a fragment home to the Advent Calendar. */
function bringHome(n, next, lines) {
	const finish = starScene(n, lines);
	return {
		objective: () => "Bring the Star Fragment home and tap the Advent Calendar",
		target: () => P.CALENDAR,
		cast: () => [...FRIENDS, wreck(P.SLEIGH, "crashed")],
		music: "frost",
		at: () => P.CAMP,
		async block(player, at) {
			if (!same(at, P.CALENDAR)) return;
			await finish();
			go(next);
		},
	};
}

export const BEATS = {
	// -------------------------------------------------------- Prologue
	arrive: {
		chapter: ["§bThe Stolen Star", "Chapter 1"],
		objective: () => "Something fell out of the sky. Find out who's hurt",
		target: () => ({ x: 5, y: P.F, z: -2 }),
		cast: () => [{ ...PIP, follow: false, at: { x: 5, y: P.F, z: -2 }, pose: "hurt_idle" }, { ...CHICO, follow: false, at: { x: 3, y: P.F, z: 1 } }, wreck(P.SLEIGH, "crashed")],
		music: "frost",
		at: () => ({ x: -2, y: P.F, z: 9 }),
		tick() {
			if (now.t % 60 === 0) sound("mythica.sleigh.smolder", P.SLEIGH, 0.6);
			return anyoneNear({ x: 5, y: P.F, z: -2 }, 5.5) && meetPip();
		},
		touch: () => meetPip(),
	},

	// -------------------------------------------------------- Chapter 1: the ice cave
	cave_go: {
		objective: () => "Follow the goblin tracks to the ice cave",
		target: () => P.CAVE_MOUTH,
		cast: () => [...FRIENDS, wreck(P.SLEIGH, "crashed")],
		music: "frost",
		at: () => P.CAMP,
		async tick() {
			if (!anyoneNear(P.CAVE_MOUTH, 8)) return;
			await scene([
				["pip", "A cave made of ice... and a sign. 'KEEP OUT. Goblins only. NO big-folk.'"],
				["pip", "Frost Goblins! Sneaky little thieves. Keep that candy cane close, big-folk."],
			]);
			go("cave_fight");
		},
	},
	cave_fight: {
		objective: () => (now.wave ? `Fight off the Frost Goblins (${now.left ?? "?"} left)` : "Step into the goblins' hall"),
		target: () => (now.wave ? undefined : P.CAVE_HALL),
		cast: () => FRIENDS,
		music: "peril",
		at: () => P.CAVE_MOUTH,
		tick: waves(P.CAVE_HALL, 9, 22, [
			() => { bark("goblin", "Hee hee hee! Big-folk in OUR cave!"); spawnFoes("frost_goblin", 3, P.CAVE_HALL, 6); },
			() => { bark("pip", "They're back for round two! Get ready!"); spawnFoes("frost_goblin", 5, P.CAVE_HALL, 7); },
			() => { bark("pip", "MORE of them! And what's that... a Shadow Imp!"); spawnFoes("frost_goblin", 4, P.CAVE_HALL, 7); spawnFoes("shadow_imp", 2, P.CAVE_HALL, 5); },
		], async () => {
			await scene([
				["pip", "Ha! That showed them!"],
				["pip", "Three bells... and a great big door of solid ice. There's goblin scribble scratched into it."],
				["pip", "'First ring §cthe berry§r, then §6the sun§r, and last of all, §9the ice§r.' Goblins and their silly rhymes!"],
			]);
			go("cave_bells");
		}),
	},
	cave_bells: {
		objective: () => `Ring the three bells in order: §cberry§e, §6sun§e, §9ice§e (${now.rung ?? 0}/3)`,
		target: () => P.CAVE_BELLS[1],
		cast: () => FRIENDS,
		music: "frost",
		at: () => P.CAVE_HALL,
		async block(player, at) {
			const i = P.CAVE_BELLS.findIndex((b) => b.x === at.x && b.z === at.z);
			if (i < 0) return;
			sound("mythica.frost_goblin.bell", at);
			if (i !== [0, 2, 1][now.rung ?? 0]) {
				now.rung = 0;
				bark("pip", "Nope, wrong one! Somebody's giggling behind that door... Start again: berry, sun, ice.");
				return;
			}
			now.rung = (now.rung ?? 0) + 1;
			particles("mythica:spark", middle(at, 1));
			if (now.rung < 3) return;
			W.sealVault(false);
			sound("mythica.frost_goblin.shatter", { x: -94, y: P.F, z: -8 }, 1.5);
			bark("pip", "The door's melting! You did it! And I can feel it... the fragment's in there!");
			go("cave_thief");
		},
	},
	cave_thief: {
		objective: () => (now.thief ? "Catch the goblin who's got the Star Fragment!" : "Go through the melted door"),
		target: () => now.thief?.isValid ? now.thief.location : P.CAVE_VAULT,
		cast: () => FRIENDS,
		music: "peril",
		at: () => P.CAVE_HALL,
		enter: () => W.sealVault(false),
		async tick() {
			if (!now.thief) {
				if (!anyoneNear(P.CAVE_VAULT, 9)) return;
				await scene([
					["pip", "There! THERE! The Star Fragment! ...and a goblin is sitting on it. Of course he is."],
					["goblin", "Hee hee! Shiny star is MINE!"],
					["pip", "HEY! Catch him!"],
				]);
				[now.thief] = spawnFoes("frost_goblin", 1, P.CAVE_VAULT, 1);
				if (now.thief) {
					now.thief.nameTag = "§eStar Thief";
					quietly(() => now.thief.addEffect("speed", 20000, { amplifier: 1 }));
					quietly(() => now.thief.addEffect("resistance", 20000, { amplifier: 2 }));
				}
				spawnFoes("frost_goblin", 3, P.CAVE_HALL, 5);
				return;
			}
			gatherFoes(P.CAVE_HALL, 30);
			now.left = foesLeft(P.CAVE_HALL);
			if (now.left) return;
			fragment(P.CAVE_VAULT);
			await scene([
				["pip", "GOT HIM! It's warm... and it's humming! One fragment down, four to go!"],
				["krampus", "Hohoho... how sweet. The little ones found a sparkle."],
				["krampus", "Keep your little sparkle... I have FOUR more."],
				["pip", "W-what's that rumbling?! The whole cave is coming down! RUN, big-folk!"],
			]);
			go("cave_run");
		},
	},
	cave_run: {
		objective: () => `§cRUN! §eGet out of the cave! (${Math.max(0, 40 - Math.floor(now.t / 20))}s)`,
		target: () => P.CAVE_MOUTH,
		cast: () => FRIENDS,
		music: "peril",
		at: () => P.CAVE_HALL,
		async tick() {
			if (now.t % 40 === 0) shake(0.6, 2);
			for (const p of heroes()) {
				if (p.location.x > -62) continue;
				const at = { x: p.location.x + Math.random() * 8 - 4, y: p.location.y + 4, z: p.location.z + Math.random() * 6 - 3 };
				particles("mythica:frost", at);
				if (now.t % 20 === 0) sound("random.glass", at, 0.8, 0.6);
			}
			const out = heroes().every((p) => p.location.x > -60);
			if (!out && now.t < 800) return;
			if (!out) {
				fade(1);
				moveHeroes({ x: -52, y: P.F, z: -8 });
			}
			soundAll("random.explode", 0.8, 0.6);
			await scene([
				["pip", out ? "WHOA! ...That was TOO close." : "Big-folk! You're okay! Chico and I dragged you all the way out here."],
				["pip", "Krampus knows we're coming now. Let's get that fragment home to the calendar, quick!"],
			]);
			go("home_1");
		},
	},
	home_1: bringHome(1, "peak_go", [
		["pip", "Look at that! The first point of the Star is shining again!"],
		["pip", "And the calendar's magic is already stirring... it's sniffing out the next fragment."],
		["pip", "Somewhere high up and frozen solid... with something BIG and grumpy guarding it."],
	]),

	// -------------------------------------------------------- Chapter 2: the Yeti
	peak_go: {
		chapter: ["§bThe Yeti's Peak", "Chapter 2"],
		objective: () => (now.gust > 0 ? "§cThe wind is howling: SNEAK to hold on!" : "Climb the Frozen Peak"),
		target: () => P.SUMMIT,
		cast: () => [...FRIENDS, cubCast()],
		music: "frost",
		at: () => P.CAMP,
		async tick() {
			for (const [i, z] of [-50, -66].entries()) {
				const post = { x: 0, y: P.F + Math.round(P.PEAK.height * (P.PEAK.foot - (z - P.PEAK.z)) / (P.PEAK.foot - P.PEAK.top)) + 1, z };
				if (now[`post${i}`] || !anyoneNear(post, 11)) continue;
				now[`post${i}`] = true;
				bark("goblin", "Big-folk on the mountain! Get 'em! Push 'em off!");
				spawnFoes("frost_goblin", 3 + i, post, 3);
				if (i) bark("pip", "Halfway! Don't look down. ...I looked down. Why did I look down.");
			}
			// The wind: three seconds' warning, then it shoves anyone who isn't sneaking.
			const climbers = heroes().filter((p) => p.location.y > P.F + 6 && flat(p.location, P.PEAK) < P.PEAK.foot);
			if (climbers.length && now.t % 440 === 0) {
				bark("pip", "Here comes a gust! Sneak, sneak, SNEAK!");
				now.gust = 120;
			}
			if (now.gust > 0) {
				now.gust -= 10;
				if (now.gust <= 60) {
					for (const p of climbers) {
						particles("mythica:frost", p.location);
						if (p.isSneaking) continue;
						const dx = p.location.x - P.PEAK.x, dz = p.location.z - P.PEAK.z, d = Math.hypot(dx, dz) || 1;
						quietly(() => p.applyKnockback({ x: (dx / d) * 0.7, z: (dz / d) * 0.7 }, 0.15));
					}
				}
			}
			if (!anyoneNear(P.SUMMIT, 8)) return;
			clearFoes();
			await scene([
				["pip", "A YETI! A real, giant... wait. Look at her neck!"],
				["pip", "That's a Frost Collar: Krampus magic! It's making her rage. And it's glowing with STAR power..."],
				["pip", "We can't hurt her, and we shouldn't! Wait till she slams the ground and gets stuck, then smash a crystal!"],
			]);
			go("yeti");
		},
	},
	yeti: {
		objective: () => (now.stuck ? "§aShe's stuck! §eSmash a crystal on her collar!" : `Dodge until she slams the ground (${now.crystals ?? 3} crystals left)`),
		target: () => undefined,
		cast: () => [...FRIENDS, cubCast()],
		music: "peril",
		at: () => P.SUMMIT,
		enter() {
			now.crystals = 3;
			now.boss = spawnBoss("yeti", { x: 0, y: P.SUMMIT.y, z: -98 });
			quietly(() => now.boss.setProperty("mythica:stage", 3));
			now.shield = true;
			act(now.boss, "roar");
			sound("mob.ravager.roar", P.SUMMIT, 1.5, 0.8);
		},
		tick() {
			const yeti = keepBoss("yeti", P.SUMMIT, 13);
			if (!yeti || now.stuck || now.t % 140 !== 100) return;
			void slam(yeti);
		},
		async bossHit() {
			if (!now.stuck || now.crystals <= 0) return;
			now.stuck = false;
			now.crystals--;
			const yeti = now.boss;
			quietly(() => yeti.setProperty("mythica:stage", now.crystals));
			pose(yeti, "none");
			quietly(() => yeti.triggerEvent("mythica:go"));
			sound("mythica.frost_goblin.shatter", yeti.location, 1.5);
			particles("mythica:frost", { ...yeti.location, y: yeti.location.y + 2.6 });
			if (now.crystals > 0) {
				act(yeti, "roar");
				bark("pip", now.crystals === 2 ? "One crystal gone! Two to go!" : "Just one more, big-folk!");
				return;
			}
			go("cub");
		},
	},
	cub: {
		objective: () => (now.wave ? `Save the yeti cub (${now.left ?? "?"} goblins left)` : "Listen... something's crying in the den"),
		target: () => P.CUB_CAGE,
		cast: () => [...FRIENDS, yetiCast(), cubCast()],
		music: "peril",
		at: () => P.SUMMIT,
		tick: waves(P.SUMMIT, 30, 26, [
			async () => {
				await scene([
					["pip", "The collar SHATTERED! And look, the Star Fragment fell right out of it!"],
					["pip", "She's calm now... but she looks so sad. She keeps looking at that den..."],
					["pip", "Listen! A little cry... the goblins have her BABY!"],
				]);
				bark("goblin", "Oi! The big one's loose! Guard the cage!");
				spawnFoes("frost_goblin", 5, { x: 0, y: P.SUMMIT.y, z: -97 }, 4);
			},
		], async () => {
			flags().cub = true;
			store();
			W.cage(P.CUB_CAGE.x, P.CUB_CAGE.y, P.CUB_CAGE.z, false);
			fragment(P.SUMMIT);
			act(actor("yeti"), "hug");
			for (const p of heroes()) particles("minecraft:heart_particle", { ...p.location, y: p.location.y + 2 });
			await scene([
				["pip", "The guards dropped the cage key... it's open! Come on out, little one! Awwww! Look at them!"],
				["pip", "She's saying thank you. I'm sure of it. And the Star Fragment's ours. Two down!"],
			]);
			go("home_2");
		}),
	},
	home_2: bringHome(2, "hollow_go", [
		["pip", "Two points of the Star, shining! We're really doing this!"],
		["tinsel", "PIP! Pip, there you are! *pant pant* It's Tinsel Hollow! Goblins, hundreds of them, and the lights went out!"],
		["pip", "...That's MY village. Big-folk, let's GO. My family's there!"],
	]),

	// -------------------------------------------------------- Chapter 3: Tinsel Hollow
	hollow_go: {
		chapter: ["§bSiege of Tinsel Hollow", "Chapter 3"],
		objective: () => "Follow Pip home to Tinsel Hollow",
		target: () => P.HOLLOW_GATE,
		cast: () => [...FRIENDS, ...VILLAGERS, tinkerHome(), ...guards()],
		music: "hollow",
		at: () => P.CAMP,
		async tick() {
			if (!anyoneNear(P.HOLLOW_GATE, 8)) return;
			moveIn("holly");
			await scene([
				["pip", "Tinsel Hollow... it's gone all grey. The lights are out, the presents are gone... MUM!"],
				["holly", "PIP?! Pip, my little sugarplum! You're safe!"],
				["mayor", "Welcome, friend. I'm Mayor Clementine. I wish you'd come on a happier night."],
				["mayor", "The Goblin Chief raided us at dawn. He took OUR Star Fragment, and he swore he'd be back tonight with his whole horde."],
				["tinker", "Hmph! Let him come. My Nutcracker Guards just need winding up! Give their keys a turn, young'un."],
				["mayor", "And relight the lamps: imps hate the light. When you're ready, ring the bell. Then... we fight."],
			]);
			go("hollow_prep");
		},
	},
	hollow_prep: {
		objective: () => {
			const lit = Object.keys(flags().lamps ?? {}).length, wound = Object.keys(flags().wound ?? {}).length;
			return `Get the village ready\n${ticks([[lit >= 6, `Lamps ${lit}/6`], [wound >= 3, `Nutcrackers ${wound}/3`], [false, "Ring the bell"]])}`;
		},
		target() {
			const lamp = P.HOLLOW_LAMPS.find((l, i) => !flags().lamps?.[i]);
			if (lamp) return { ...lamp, y: P.F };
			return P.NUTCRACKERS.find((n, i) => !flags().wound?.[`nut${i}`]) ?? P.HOLLOW_BELL;
		},
		cast: () => [...FRIENDS, ...VILLAGERS, tinkerHome(), ...guards()],
		music: "hollow",
		at: () => P.HOLLOW_GATE,
		enter() {
			flags().lamps ??= {};
			flags().wound ??= {};
		},
		touch(player, entity, key) {
			if (!key.startsWith("nut") || flags().wound[key]) return;
			flags().wound[key] = true;
			store();
			quietly(() => entity.triggerEvent("mythica:wound"));
			pose(entity, "none");
			act(entity, "wake");
			sound("mythica.pip.tink", entity.location, 1.2);
			if (Object.keys(flags().wound).length === 3) bark("tinker", "Ha HA! Look at 'em, all wound and ready! Best work I ever did.");
		},
		async block(player, at) {
			const i = P.HOLLOW_LAMPS.findIndex((l) => l.x === at.x && l.z === at.z);
			if (i >= 0 && !flags().lamps[i]) {
				flags().lamps[i] = true;
				store();
				W.light(P.HOLLOW_LAMPS[i], true);
				sound("mythica.pip.sparkle", at);
				particles("mythica:spark", middle(P.HOLLOW_LAMPS[i], 1));
				if (Object.keys(flags().lamps).length === 6) bark("pip", "Every lamp's lit! Look at it glow! No imp's coming near THAT.");
			}
			if (at.x === P.HOLLOW_BELL.x && at.z === P.HOLLOW_BELL.z) {
				sound("block.bell.hit", at, 2);
				bark("mayor", "Everyone inside! Lock your doors!");
				go("siege");
			}
		},
	},
	siege: {
		objective: () => (now.wave ? `Defend Tinsel Hollow! Wave ${now.wave} of 3 (${now.left ?? "?"} left)` : "They're coming..."),
		target: () => undefined,
		cast: () => [...FRIENDS, ...guards()],
		music: "peril",
		night: true,
		at: () => ({ x: 76, y: P.F, z: 8 }),
		tick: waves(P.HOLLOW, 45, 42, [
			() => { bark("goblin", "Tinsel Hollooooow! Here we COME!"); horde(6, 0); },
			() => { bark("pip", "Here come some more! Keep them away from the tree!"); horde(8, 0); },
			() => {
				const lit = Object.keys(flags().lamps ?? {}).length;
				bark("pip", lit >= 6 ? "Shadow Imps! Good thing every lamp's lit, they HATE the light!" : "Shadow Imps! They hate the light, keep them near the lamps!");
				horde(5, 7 - Math.floor(lit / 2));
			},
		], async () => {
			bark("pip", "They're running! We did it!");
			await wait(50);
			await scene([
				["chief", "WHO is smashing up my goblins?! Was it YOU, big-folk?"],
				["chief", "I am Chief Snaggletooth, and every shiny thing in this village is MINE!"],
				["pip", "Dodge his snow bombs, and get out of the way when he raises that club!"],
			]);
			go("chief");
		}),
	},
	chief: {
		objective: () => "Beat Chief Snaggletooth!",
		target: () => undefined,
		cast: () => [...FRIENDS, ...guards()],
		music: "peril",
		night: true,
		at: () => ({ x: 76, y: P.F, z: 8 }),
		enter() {
			now.boss = spawnBoss("goblin_chief", { x: 68, y: P.F, z: 8 });
			act(now.boss, "taunt");
		},
		tick() {
			const chief = keepBoss("goblin_chief", { x: 80, y: P.F, z: 8 }, 40);
			if (!chief) return;
			const beat = now.t % 260;
			if (beat === 60 || beat === 180) void snowBombs(chief);
			if (beat === 120 && anyoneNear(chief.location, 6)) {
				act(chief, "smash");
				void strike({ ...chief.location }, 5, 20, 12, chief, "mythica:frost", 0.7);
			}
			if (beat === 220 && foesLeft(P.HOLLOW) < 5) {
				act(chief, "summon");
				bark("chief", "GOBLINS! Get over here!");
				spawnFoes("frost_goblin", 2, chief.location, 3);
			}
		},
		async bossDown() {
			clearFoes();
			sound("mob.ravager.stun", now.boss?.location ?? P.HOLLOW, 1.5);
			go("raid");
		},
	},
	raid: {
		objective: () => "The Chief is beaten!",
		target: () => undefined,
		cast: () => [...FRIENDS, ...VILLAGERS, tinkerHome(), ...guards(), chiefCast()],
		music: "hollow",
		night: true,
		at: () => ({ x: 76, y: P.F, z: 8 }),
		async tick() {
			if (now.t < 30) return;
			fragment({ x: 78, y: P.F, z: 8 });
			await scene([
				["chief", "Owwww... no fair... that was MY shiny..."],
				["pip", "The fragment! It fell out of his sack! We did it, big-folk!"],
				["krampus", "Hohoho... you beat my little Chief. How very... festive. But a village needs its toymaker, doesn't it?"],
				["krampus", "I think I'll borrow a FEW."],
			]);
			flags().taken = true;
			store();
			shake(1, 2);
			for (const p of heroes()) quietly(() => p.addEffect("blindness", 50, { showParticles: false }));
			soundAll("mob.wither.spawn", 0.6, 0.8);
			await wait(60);
			await scene([
				["holly", "He took Father... and Wick, and Bolt, and little Button..."],
				["mayor", "He's taken them to his Ice Fortress, far across the frozen sea. Nobody walks there. You'd have to FLY."],
				["pip", "...Then we'll fly. Big-folk, let's get the fragment to the calendar. I have an idea."],
			]);
			go("home_3");
		},
	},
	home_3: bringHome(3, "reindeer", [
		["pip", "Three points of the Star. Three! It's brighter than I've ever seen it."],
		["pip", "Santa's sleigh... I can fix her, you know. Junior Sleigh Mechanic, remember?"],
		["pip", "But a sleigh's no good without reindeer, and the team scattered when we crashed. FIVE of them!"],
		["pip", "Flurry, Bramble, Nova, Pepper and Sleet. They'll be hurt and hungry: a carrot or a cookie will put them right. Chico's got their scent!"],
	]),

	// -------------------------------------------------------- Chapter 4: the sleigh
	reindeer: {
		chapter: ["§bFlight of the Sleigh", "Chapter 4"],
		objective: () => `Find the lost reindeer and give each a cookie or carrot\n${ticks(P.REINDEER.map((r) => [flags().herd?.[r.key], r.key]))}`,
		target: () => P.REINDEER.find((r) => !flags().herd?.[r.key]),
		cast: () => [...FRIENDS, wreck(P.SLEIGH, "crashed"), ...herd(), ...deerHerd()],
		music: "frost",
		at: () => P.CAMP,
		enter() {
			flags().herd ??= {};
			now.told = {};
		},
		tick() {
			for (const r of P.REINDEER) {
				if (flags().herd[r.key] || now.told[r.key] || !anyoneNear(r, 14)) continue;
				now.told[r.key] = true;
				bark("pip", {
					Flurry: "There! On the ice in the middle of the pond! It's Flurry!",
					Bramble: "A herd of deer... and one of them is NOT a deer. That's Bramble!",
					Nova: "Oh no, it's Nova, and goblins have cornered her! Chase them off, big-folk!",
					Pepper: "An old elf barn! Pepper and Sleet always liked a bit of hay.",
					Sleet: "Two of them, snug in the hay!",
				}[r.key]);
				if (r.key === "Nova") spawnFoes("frost_goblin", 4, { ...r, x: r.x + 5 }, 3);
			}
			for (const p of heroes()) {
				if (carries(p, "minecraft:cookie") || carries(p, "minecraft:carrot") || carries(p, "minecraft:golden_carrot")) continue;
				give(p, new ItemStack("minecraft:cookie", 6));
				bark("pip", "Here, have some of Mum's cookies. Reindeer can't resist them!");
			}
		},
		async touch(player, entity, key) {
			if (!(key in Object.fromEntries(P.REINDEER.map((r) => [r.key, 1]))) || flags().herd[key]) return;
			if (!holds(player, "minecraft:cookie", "minecraft:carrot", "minecraft:golden_carrot")) {
				quietly(() => player.sendMessage(`§7${key} is hurt. Hold a cookie or a carrot and try again.`));
				return;
			}
			if (key === "Nova" && foesLeft(entity.location) > 0) {
				bark("pip", "She's too scared to eat! Get rid of those goblins first!");
				return;
			}
			spend(player);
			flags().herd[key] = true;
			store();
			sound("mythica.reindeer.heal", entity.location, 1.2);
			sound("mythica.reindeer.leap", entity.location, 1.2);
			particles("minecraft:heart_particle", { ...entity.location, y: entity.location.y + 2 });
			particles("mythica:aurora", entity.location);
			quietly(() => entity.remove());                  // she flies home to the sleigh
			const n = Object.keys(flags().herd).length;
			bark("pip", ["", "One home! Four to go!", "That's two! Chico, who's next?", "Three! We're more than halfway!", "Four! Just one more reindeer!", "All five! Everyone's home!"][n]);
			if (n === 5) go("sleigh_fix");
		},
	},
	sleigh_fix: {
		objective: () => "Meet the reindeer at the sleigh, then climb in",
		target: () => P.SLEIGH,
		cast: () => [...FRIENDS, wreck(P.SLEIGH, flags().fixed ? "none" : "crashed"), ...herd(),
			elf("cog", "Cog", 4, { x: 12, y: P.F, z: -4 }, { pose: "work_wrench" }), elf("rivet", "Rivet", 5, { x: 6, y: P.F, z: -4 }, { pose: "work_wrench" })],
		music: "frost",
		at: () => P.CAMP,
		async tick() {
			if (flags().fixed || !anyoneNear(P.SLEIGH, 8)) return;
			await scene([
				["cog", "Did somebody say SLEIGH REPAIR? Cog and Rivet, North Pole Mechanics, at your service!"],
				["pip", "Cog! Rivet! Grab the runners, I'll do the reins. Big-folk, stand back!"],
			]);
			for (let i = 0; i < 4; i++) {
				sound("mythica.pip.tink", P.SLEIGH, 1.4);
				particles("mythica:spark", middle(P.SLEIGH, 1));
				await wait(14);
			}
			flags().fixed = true;
			store();
			await scene([
				["cog", "She's good as new! Well... good as slightly-used."],
				["pip", "Climb in, big-folk! Tap the sleigh. Flurry! Bramble! Nova! Pepper! Sleet! UP, UP AND AWAY!"],
			]);
		},
		touch(player, entity, key) {
			if (key === "sleigh" && flags().fixed) go("flight");
		},
	},
	flight: {
		objective: () => (now.wisp ? "Throw a snowball at the Star Fragment!" : `Snowball the Shadow Crows! (${now.downed ?? 0}/10)`),
		target: () => undefined,
		cast: () => [{ ...PIP, follow: false, at: { x: P.SKY.x + 1, y: P.SKY.y, z: P.SKY.z + 2 } }, { ...CHICO, follow: false, at: { x: P.SKY.x - 1, y: P.SKY.y, z: P.SKY.z - 2 }, pose: "sit" },
			{ key: "sleigh", type: "sleigh", at: P.SKY, yaw: 0, pose: "ride", events: ["mythica:seats"] },
			...P.REINDEER.map((r, i) => ({ key: r.key, type: "reindeer", yaw: 0, pose: "airborne", at: { x: P.SKY.x + (i === 4 ? 0 : i % 2 ? 1.6 : -1.6), y: P.SKY.y, z: P.SKY.z + (i === 4 ? 13 : 6 + 3.5 * Math.floor(i / 2)) } }))],
		music: "flight",
		night: true,
		at: () => ({ x: P.SKY.x, y: P.SKY.y, z: P.SKY.z - 3 }),
		async enter() {
			now.crows = [];
			now.downed = 0;
			fade(2);
			await wait(14);
			moveHeroes({ x: P.SKY.x, y: P.SKY.y, z: P.SKY.z - 3 }, 1.5);
			for (const p of heroes()) for (let i = 0; i < 3; i++) give(p, new ItemStack("minecraft:snowball", 16));
			await wait(50);
			const seats = actor("sleigh")?.getComponent("minecraft:rideable");
			for (const p of heroes()) quietly(() => seats?.addRider(p));
			soundAll("mythica.sleigh.flyby");
			bark("pip", "Whoa-ho-HO! Look at that sky! ...Uh-oh. Crows. BIG crows, with glowing eyes. Those are Krampus's!");
			bark("pip", "Throw snowballs at them! One hit and they're done for!");
			now.ready = true;
		},
		tick() {
			if (now.t % 20 === 0) particles("mythica:rush", P.SKY);
			if (now.t % 60 === 0) sound("mythica.reindeer.jingle", P.SKY, 0.7);
			if (!now.ready) return;
			for (const p of heroes()) if (!carries(p, "minecraft:snowball")) give(p, new ItemStack("minecraft:snowball", 16));
			now.crows = now.crows.filter((c) => c.body.isValid);
			if (!now.wisp && now.t % 30 === 0 && now.crows.length < 4 && now.downed + now.crows.length < 10) launchCrow();
			if (!now.wisp && now.downed >= 10) {
				bark("pip", "The crows are turning back! Wait... what's that, up ahead? It's a STAR FRAGMENT, with aurora wisps all round it!");
				now.wisp = quietly(() => W.dim().spawnEntity("mythica:aurora_wisp", { x: P.SKY.x, y: P.SKY.y + 5, z: P.SKY.z + 16 }));
				if (now.wisp) {
					enlist(now.wisp, "star_wisp");
					now.wisp.nameTag = "§6★ Star Fragment ★";
				}
			}
			if (now.wisp?.isValid) {
				const a = now.t / 30;
				quietly(() => now.wisp.teleport({ x: P.SKY.x + 5 * Math.sin(a), y: P.SKY.y + 4 + Math.sin(a * 1.7), z: P.SKY.z + 11 + 2 * Math.cos(a) }));
				particles("mythica:spark", now.wisp.location);
			} else if (now.wisp) now.wisp = undefined;
		},
		/** A snowball, or a sword, found its mark. */
		async shot(entity) {
			if (entity.typeId === "mythica:shadow_crow") {
				particles("mythica:ember", entity.location);
				sound("mythica.shadow_imp.poof_out", entity.location);
				quietly(() => entity.remove());
				now.downed++;
				if (now.downed === 3) bark("pip", "Nice shot! Keep 'em coming!");
				return;
			}
			if (!entity.hasTag("star_wisp")) return;
			particles("mythica:aurora", entity.location);
			quietly(() => entity.remove());
			now.ready = false;
			save.stars = 4;
			store();
			soundAll("random.levelup");
			title("§6★ 4 of 5", "§eThe aurora is back, brighter than ever!");
			await wait(60);
			bark("pip", "GOT IT! Fragment number four! ...What IS that? Towers... walls of ice... out here on the frozen sea...");
			await wait(60);
			bark("krampus", "Hohoho... a sleigh, flying right up to MY door? How thoughtful. Allow me to help you... LAND.");
			await wait(60);
			bark("pip", "INCOMING!");
			shake(2, 2);
			soundAll("mythica.sleigh.crash_far");
			await wait(24);
			go("landing");
		},
	},

	// -------------------------------------------------------- Finale: the Ice Fortress
	landing: {
		chapter: ["§4Krampus's Ice Fortress", "Finale"],
		objective: () => "Look for a way under the fortress wall",
		target: () => P.TUNNEL,
		cast: () => [...FRIENDS, wreck(P.WRECK, "crashed")],
		music: "frost",
		night: true,
		at: () => P.LANDING,
		async enter() {
			fade(2);
			await wait(14);
			for (const p of heroes()) quietly(() => p.getComponent("minecraft:riding")?.entityRidingOn?.getComponent("minecraft:rideable")?.ejectRider(p));
			moveHeroes(P.LANDING);
			await wait(60);
			await scene([
				["pip", "Owww... everybody okay? Chico? Big-folk? We crashed. AGAIN. Right in front of his front door..."],
				["pip", "The gate's barred shut. Even I can't pick a lock that size. Chico, any bright ideas?"],
				["pug", "*sniff sniff* ...WOOF!"],
				["pip", "He's found something by the wall! Follow him!"],
			]);
			now.ready = true;
		},
		async tick() {
			if (!now.ready || !anyoneNear(P.TUNNEL, 5)) return;
			for (let i = 0; i < 5; i++) {
				sound("dig.snow", P.TUNNEL, 1.2);
				particles("mythica:frost", middle(P.TUNNEL, 0.5));
				await wait(8);
			}
			W.digTunnel();
			await scene([["pip", "A tunnel, right under the wall! Chico, you're a GENIUS! Quietly now, big-folk... in we go."]]);
			go("barracks");
		},
	},
	barracks: {
		objective: () => (now.wave ? `Clear the goblin barracks (${now.left ?? "?"} left)` : "Sneak into the courtyard"),
		target: () => (now.wave ? undefined : P.YARD),
		cast: () => [...FRIENDS, wreck(P.WRECK, "crashed")],
		music: "peril",
		night: true,
		at: () => ({ x: 14, y: P.F, z: -379 }),
		enter: () => W.digTunnel(),
		tick: waves(P.YARD, 16, 34, [
			() => { bark("pip", "See those huts? Goblin barracks. One of them must have the key to the keep!"); spawnFoes("frost_goblin", 6, P.YARD, 9); },
			() => { bark("goblin", "INTRUDERS! Wake up, wake UP!"); spawnFoes("frost_goblin", 6, P.YARD, 9); spawnFoes("shadow_imp", 2, P.YARD, 7); },
		], async () => {
			W.keepDoor(false);
			sound("mythica.frost_goblin.shatter", P.KEEP_DOOR, 1.5);
			await scene([["pip", "Something shiny fell out of that goblin's pocket... the FROST KEY! The keep door's melting!"]]);
			go("cages");
		}),
	},
	cages: {
		objective: () => `Tap each captured elf to free them\n${ticks(P.CAGES.map((c) => [flags().freed?.[c.key], c.key === "tinker" ? "Tinker" : NAMES[c.key]]))}`,
		target: () => (anyoneNear(P.KEEP_DOOR, 6) || heroes().some((p) => p.location.z < -417) ? P.CAGES.find((c) => !flags().freed?.[c.key] && (c.key !== "tinker" || flags().freed?.bolt)) : P.KEEP_DOOR),
		cast: () => [...FRIENDS, wreck(P.WRECK, "crashed"), santaCaptive(), ...P.CAGES.filter((c) => !flags().freed?.[c.key]).map(captive)],
		music: "frost",
		night: true,
		at: () => P.KEEP_DOOR,
		enter() {
			flags().freed ??= {};
			W.keepDoor(false);
		},
		async tick() {
			gatherFoes({ x: 0, y: P.F, z: -432 }, 24);
			if (now.met || !heroes().some((p) => p.location.z < -420 && p.location.y < 78)) return;
			now.met = true;
			if (Object.keys(flags().freed).length) return;
			await scene([
				["tinker", "Pip? PIP! Is that you, my boy?!"],
				["pip", "GRANDPA! Hold on, we're getting you all out!"],
				["santa", "Ho... ho... oof. Is that little Pip? Krampus keeps my key on him, the rascal. Free the others first, my friend."],
			]);
		},
		block(player, at) {
			const key = behindBars(at);
			return key ? this.touch(player, actor(key), key) : undefined;
		},
		async touch(player, entity, key) {
			if (key === "santa") bark("santa", "I'm not going anywhere till he's beaten. Stop him, and bring back that Star. Ho ho!");
			const c = P.CAGES.find((k) => k.key === key);
			if (!c || flags().freed[key]) return;
			if (key === "tinker" && !flags().freed.bolt) {
				bark("tinker", "It won't budge, lad. That's a Krampus lock: it'd take a proper mechanic to pick it.");
				return;
			}
			if ((key === "sprig" || key === "nutmeg") && !now[key]) {
				now[key] = true;
				bark("pip", "Watch out! Imps are guarding this one!");
				spawnFoes("shadow_imp", 4, { x: 0, y: P.F, z: c.z }, 4);
				return;
			}
			if (foesLeft(c) > 0) {
				bark("pip", "Deal with those imps first!");
				return;
			}
			flags().freed[key] = true;
			store();
			W.cage(c.x, c.y, c.z, false);
			sound("random.anvil_use", c, 0.8, 1.4);
			particles("mythica:spark", middle(c, 1));
			bark(key, {
				wick: "Free! Right then. Darkness is Krampus's friend, not mine. Let there be LAMPS!",
				bolt: "About time! My spanner hand's gone all stiff. Now then, let's see to Tinker's lock.",
				sprig: "Thank you, thank you! I'll wrap you the biggest present ever!",
				nutmeg: "Out at last! Oh, I could bake for a WEEK. I'm going home!",
				button: "I wasn't scared. Not even a bit. ...Maybe a little bit.",
				tinker: "Pip, my boy! And you, big-folk... you came all this way for us?",
			}[key]);
			if (key === "wick") for (const p of heroes()) quietly(() => p.addEffect("night_vision", 20 * 240, { showParticles: false }));
			if (Object.keys(flags().freed).length < 6) return;
			await scene([
				["tinker", "Then let's finish it. Krampus is up on the roof with the last piece of the Star."],
				["tinker", "His bells are what make him so strong, big-folk. Smash them! The stair's round the outside, on the east wall."],
			]);
			W.stairDoor(false);
			go("climb");
		},
	},
	climb: {
		objective: () => "Climb the outside stair to the roof",
		target: () => (heroes().some((p) => p.location.y > P.KEEP.roof) ? P.ROOF : P.STAIR),
		cast: () => [...FRIENDS, wreck(P.WRECK, "crashed"), santaCaptive()],
		music: "peril",
		night: true,
		at: () => P.KEEP_DOOR,
		enter() {
			W.stairDoor(false);
			W.keepDoor(false);
			W.roofBells(true);
		},
		async tick() {
			if (!heroes().some((p) => p.location.y > P.KEEP.roof && Math.abs(p.location.x) < 15 && p.location.z < -417)) return;
			moveHeroes(P.ROOF);
			await scene([
				["krampus", "So. The little elf, the pug, and the NAUGHTY one. All the way up my tower."],
				["krampus", "You want the last piece of your precious Star? Come and TAKE it."],
			]);
			go("krampus_bells");
		},
	},
	krampus_bells: krampusPhase({
		objective: () => `Smash Krampus's three bells! (${3 - Object.keys(now.bells ?? {}).filter((k) => now.bells[k] <= 0).length} left)`,
		target: () => P.ROOF_BELLS.find((b, i) => (now.bells?.[i] ?? 3) > 0),
		begin() {
			now.shield = true;
			now.bells = { 0: 3, 1: 3, 2: 3 };
			W.roofBells(true);
			for (const l of P.ROOF_LAMPS) W.light(l, false);
			bark("tinker", "Don't fight him head-on! Hit the BELLS, big-folk!");
		},
		async block(player, at) {
			const i = P.ROOF_BELLS.findIndex((b) => b.x === at.x && b.z === at.z);
			if (i < 0 || now.bells[i] <= 0) return;
			now.bells[i]--;
			sound("block.bell.hit", at, 2, 0.6);
			if (now.bells[i] > 0) return;
			W.put(at.x, P.ROOF_BELLS[i].y, at.z, "minecraft:air");
			sound("mythica.frost_goblin.shatter", at, 2);
			particles("mythica:ember", middle(at, 1));
			const left = Object.values(now.bells).filter((n) => n > 0).length;
			bark("krampus", left ? "MY BELL! You'll pay for that!" : "ENOUGH! You want a fight? Then have my WHOLE SACK!");
			if (left) bark("pip", left === 2 ? "It's working! He's all wobbly! Two more!" : "One bell left! Keep going, big-folk!");
			else {
				flags().krampusHealth = undefined;
				go("krampus_sack");
			}
		},
	}),
	krampus_sack: krampusPhase({
		objective() {
			const lit = Object.keys(now.lamps ?? {}).length;
			return `Fight Krampus! Light the lamps to keep the imps away\n${ticks([[lit >= 4, `Lamps ${lit}/4`]])}`;
		},
		target: () => P.ROOF_LAMPS.find((l, i) => !now.lamps?.[i]),
		begin() {
			now.lamps = {};
			W.roofBells(false);
			for (const l of P.ROOF_LAMPS) W.light(l, false);
			bark("wick", "Imps, coming up the walls! Tap the lamp posts, big-folk: imps can't stand the light!");
			spawnFoes("shadow_imp", 4, P.ROOF, 10);
		},
		each(krampus) {
			const lit = Object.keys(now.lamps).length;
			if (now.t % 360 === 0 && lit < 4 && foesLeft(P.ROOF) < 6) spawnFoes("shadow_imp", 5 - lit, P.ROOF, 10);
			const health = krampus.getComponent("minecraft:health");
			if (health && health.currentValue < health.effectiveMax * 0.45) {
				bark("krampus", "You think you've WON? I still have the last piece of your Star... and I'll burn every scrap of it!");
				go("krampus_star");
			}
		},
		async block(player, at) {
			const i = P.ROOF_LAMPS.findIndex((l) => l.x === at.x && l.z === at.z);
			if (i < 0 || now.lamps[i]) return;
			now.lamps[i] = true;
			W.light(P.ROOF_LAMPS[i], true);
			sound("mythica.pip.sparkle", at, 1.5);
			for (const e of W.dim().getEntities({ type: "mythica:shadow_imp", location: middle(at), maxDistance: 9 })) quietly(() => e.kill());
			if (Object.keys(now.lamps).length === 4) bark("krampus", "My sack... EMPTY?!");
		},
	}),
	krampus_star: krampusPhase({
		objective: () => "The Star is with you! Finish Krampus!",
		target: () => undefined,
		start: 0.45,
		fury: true,
		begin() {
			for (const p of heroes()) {
				quietly(() => p.addEffect("absorption", 20 * 120, { amplifier: 4 }));
				quietly(() => p.addEffect("strength", 20 * 120, { amplifier: 0 }));
				particles("mythica:spark", { ...p.location, y: p.location.y + 1 });
			}
			bark("tinker", "The Star points we brought home: they'll shield you, lad. Make it count!");
		},
		async bossDown() {
			clearFoes();
			shake(2, 2);
			soundAll("random.explode", 1, 0.5);
			for (let i = 0; i < 6; i++) particles("mythica:ember", { x: P.ROOF.x, y: P.ROOF.y + i * 0.7, z: P.ROOF.z });
			go("shrunk");
		},
	}),
	shrunk: {
		objective: () => (now.talked ? "Give the Krampling a cookie for Santa's key" : "Krampus is... tiny?"),
		target: () => P.ROOF,
		cast: () => [...FRIENDS, { key: "krampling", type: "krampling", name: "§4Krampling", at: P.ROOF, pose: now.talked ? "sulk" : "tantrum", poof: true }, santaCaptive(), wreck(P.WRECK, "none")],
		music: "frost",
		at: () => ({ x: 5, y: P.ROOF.y, z: -428 }),
		async tick() {
			if (now.talked || now.t < 40) return;
			save.stars = Math.max(save.stars, 4);
			fragment(P.ROOF);
			await scene([
				["pip", "He... SHRANK?!"],
				["krampling", "*stomp stomp stomp* GIVE IT BACK! Give me back my SIZE! This isn't FAIR!"],
				["tinker", "Well, well. That's what comes of stealing Christmas magic, my lad."],
				["pip", "All five pieces of the Star! We DID it! Now let Santa out! Hey, Krampling! Where's the key?"],
				["krampling", "In my fur. And you're NOT having it. Not EVER. Nyeh!"],
				["tinker", "Hmph. Nobody can say no to Mrs. Claus's cookies. Here, big-folk: try him with one of these."],
			]);
			now.talked = true;
			for (const p of heroes()) give(p, new ItemStack("minecraft:cookie", 2));
		},
		async touch(player, entity, key) {
			if (key !== "krampling" || !now.talked) return;
			if (!holds(player, "minecraft:cookie")) {
				bark("krampling", "Go AWAY. ...Is that cookies I smell?");
				return;
			}
			spend(player);
			sound("random.eat", entity.location, 1, 1.4);
			await scene([
				["krampling", "*munch munch munch*... ...these are Mrs. Claus's, aren't they."],
				["krampling", "...FINE. Take your stupid key. It was too cold in my fur anyway."],
				["pip", "Ha! It worked! Quick, big-folk, back down to Santa's cell!"],
			]);
			go("santa");
		},
	},
	santa: {
		objective: () => "Take the key down to Santa's cell and tap him to let him out",
		target: () => (heroes().some((p) => p.location.y < 78 && p.location.z < -417 && Math.abs(p.location.x) < 16) ? P.SANTA_CELL : heroes().some((p) => p.location.y > 78) ? P.STAIR : P.KEEP_DOOR),
		cast: () => [...FRIENDS, santaCaptive(), wreck(P.WRECK, "none")],
		music: "frost",
		at: () => P.KEEP_DOOR,
		enter: () => W.keepDoor(false),
		block(player, at) {
			return behindBars(at) === "santa" ? this.touch(player, actor("santa"), "santa") : undefined;
		},
		async touch(player, entity, key) {
			if (key !== "santa") return;
			W.santaCell(false);
			sound("random.door_open", P.SANTA_CELL, 1.2);
			if (entity) pose(entity, "none");
			act(entity, "laugh");
			await scene([
				["santa", "Ho... ho ho HO! Free at last! Thank you, my friend. Thank you ALL."],
				["santa", "Pip, my boy, look at you, all grown up and saving Christmas! And Chico... I'd know that snort anywhere."],
				["pip", "Santa, we've got the whole Star! Bolt's been fixing the sleigh, out on the ice!"],
				["santa", "Then let's not keep her waiting. Lead the way, my friend!"],
			]);
			W.openGate();
			go("fly_home");
		},
	},
	fly_home: {
		objective: () => "Go out through the gate and tap the sleigh to fly home",
		target: () => (heroes().some((p) => p.location.z > -384) ? P.WRECK : P.GATE),
		cast: () => [...FRIENDS, { key: "santa", type: "santa", name: "§cSanta", at: { x: 3, y: P.F, z: -368 } }, { key: "sleigh", type: "sleigh", at: P.WRECK, yaw: 200 },
			elf("bolt", "Bolt", LOOKS.bolt, { x: 10, y: P.F, z: -370 }, { pose: "work_wrench" })],
		music: "celebration",
		at: () => P.YARD,
		enter: () => { W.openGate(); },
		async touch(player, entity, key) {
			if (key !== "sleigh" && key !== "santa") return;
			await scene([
				["bolt", "SANTA! You're safe! She's all patched up, sir: glue, string, and a LOT of hope."],
				["santa", "Flurry! Bramble! Nova! Pepper! Sleet! We're going HOME!"],
			]);
			soundAll("mythica.sleigh.flyby");
			fade(3);
			await wait(20);
			moveHeroes({ x: 76, y: P.F, z: 8 });
			go("light_star");
		},
	},
	light_star: {
		objective: () => "Tap the great tree to light the Star",
		target: () => ({ x: P.HOLLOW.x - 2, y: P.F, z: P.HOLLOW.z }),
		cast: () => [...FRIENDS, ...party()],
		music: "hollow",
		night: true,
		at: () => ({ x: 76, y: P.F, z: 8 }),
		async block(player, at) {
			if (Math.hypot(at.x - P.HOLLOW.x, at.z - P.HOLLOW.z) > 9 || at.y > P.F + 12) return;
			await starScene(5, [
				["pip", "Look! The other pieces are coming from the calendar!"],
				["santa", "Look at that. Christmas is saved, my friend, and it's all thanks to YOU."],
			])();
			await new Promise((done) => system.runJob((function* () {
				yield* W.restoreHollow();
				done(undefined);
			})()));
			fireworks(10);
			await scene([["mayor", "Everyone! Everyone! Light the lamps, fetch the cocoa... tonight, Tinsel Hollow CELEBRATES!"]]);
			go("celebrate");
		},
	},
	celebrate: {
		objective: () => "Enjoy the party, then talk to Santa",
		target: () => ({ x: 84, y: P.F, z: -2 }),
		cast: () => [...FRIENDS, ...party()],
		music: "celebration",
		night: true,
		at: () => ({ x: 76, y: P.F, z: 8 }),
		tick() {
			if (now.t % 100 === 0) fireworks(2);
			if (now.t % 80 === 0) act(actor(pick(["holly", "mayor", "tinker", "wick", "bolt", "sprig", "nutmeg", "button"])), "cheer");
		},
		async touch(player, entity, key) {
			if (key !== "santa") return;
			act(entity, "laugh");
			await scene([
				["santa", "There you are! You saved Christmas, my friend, and that deserves a proper thank-you. Hold still..."],
				["santa", "Starlight armour, forged from the Star's own glow. It'll keep you safe, and mend you while you wear the lot."],
				["santa", "And Chico. Who's the bravest pug in the whole North Pole? You are! He chose you, you know. He's yours to keep."],
				["santa", "Your Sleigh Bell will always bring you here, and always take you home. Merry Christmas, my friend!"],
				["pip", "Big-folk... thank you. For everything. There'll always be a bed for you in Tinsel Hollow. And cookies! LOTS of cookies!"],
			]);
			fireworks(12);
			for (const [big, small] of [["§6★ Merry Christmas! ★", "§eMythica: Christmas Adventure"], ["§bThank you for playing", "§7Created by Dasun"], ["§aThe End", "§7Tinsel Hollow is always open"]]) {
				title(big, small);
				await wait(110);
			}
			go("complete");
		},
	},
	complete: {
		objective: () => undefined,
		target: () => undefined,
		cast: () => [...FRIENDS, ...party(), { key: "krampling", type: "krampling", name: "§4Krampling", at: { x: 104, y: P.F, z: -4 }, roam: 14, events: ["mythica:wander"] }, yetiCast(), cubCast()],
		music: "hollow",
		at: () => ({ x: 76, y: P.F, z: 8 }),
		touch(player, entity, key) {
			if (key === "krampling") bark("krampling", "WHAT. ...Got any cookies?");
			if (key === "santa") {
				act(entity, "wave");
				bark("santa", "Ho ho HO! There's the hero who saved Christmas!");
			}
			if (key === "pip") bark("pip", "Merry Christmas, big-folk.");
		},
	},
};

// ------------------------------------------------------------ who is where

function cubCast() {
	const free = flags().cub;
	return { key: "cub", type: "yeti", name: free ? "§bYeti Cub" : undefined, at: free ? { x: 3, y: P.SUMMIT.y, z: -97 } : P.CUB_CAGE, events: ["mythica:variant_2", "mythica:calm"], pose: free ? "none" : "sit" };
}
const yetiCast = () => ({ key: "yeti", type: "yeti", name: "§bYeti", at: { x: 0, y: P.SUMMIT.y, z: -98 }, events: ["mythica:calm"], pose: "sit", stage: 0 });
const chiefCast = () => ({ key: "chief", type: "goblin_chief", name: "§3Chief Snaggletooth", at: { x: 72, y: P.F, z: 8 }, events: ["mythica:calm"], pose: "sulk" });
const tinkerHome = () => elf("tinker", "Grandpa Tinker", LOOKS.tinker, { x: 78, y: P.F, z: 14 }, { pose: "work_hammer" });
const guards = () => P.NUTCRACKERS.map((at, i) => {
	const wound = flags().wound?.[`nut${i}`];
	return { key: `nut${i}`, type: "nutcracker", name: "Nutcracker Guard", at, roam: wound ? 26 : 1.5, pose: wound ? "none" : "dormant",
		events: [...(i % 2 ? ["mythica:variant_1"] : []), ...(wound ? ["mythica:wound"] : [])] };
});
const herd = () => P.REINDEER.map((r, i) => (flags().herd?.[r.key]
	? { key: r.key, type: "reindeer", name: `§b${r.key}`, at: { x: 9 + (i % 2 ? 2 : -2), y: P.F, z: -11 - 2 * i }, roam: 4 }
	: { key: r.key, type: "reindeer", name: `§b${r.key}`, at: r, pose: "injured" }));
const deerHerd = () => [[-4, 2], [3, 4], [-2, -4], [5, -1]].map(([dx, dz], i) => ({ key: `deer${i}`, type: "deer", at: { x: -34 + dx, y: P.F, z: 74 + dz }, roam: 9 }));
const captive = (c) => elf(c.key, NAMES[c.key], LOOKS[c.key], c);
const santaCaptive = () => ({ key: "santa", type: "santa", name: "§cSanta", at: P.SANTA_CELL, pose: "captive", yaw: 0 });
const party = () => [
	...VILLAGERS, { key: "santa", type: "santa", name: "§cSanta", at: { x: 84, y: P.F, z: -2 } },
	...Object.keys(NAMES).map((k, i) => elf(k, NAMES[k], LOOKS[k], { x: 92 + Math.round(11 * Math.cos(2.2 + i * 0.75)), y: P.F, z: 8 + Math.round(11 * Math.sin(2.2 + i * 0.75)) }, { roam: 14, events: [`mythica:variant_${LOOKS[k]}`, "mythica:wander"] })),
	...P.NUTCRACKERS.map((at, i) => ({ key: `nut${i}`, type: "nutcracker", at, events: i % 2 ? ["mythica:variant_1"] : [] })),
	...[0, 1].map((i) => ({ key: `fairy${i}`, type: "snow_fairy", at: { x: 86 + 10 * i, y: P.F + 3, z: 16 }, roam: 16 })),
];
function moveIn(key) {
	const hero = heroes()[0], e = actor(key);
	if (hero && e) act(e, "wave");
}

// ------------------------------------------------------------ pieces of scenes

/** Who is in the cage these bars belong to? */
function behindBars(at) {
	if (at.y < P.F || at.y > P.F + 5) return undefined;
	if (Math.abs(at.x) <= 3 && at.z <= -443 && at.z >= -448) return "santa";
	return P.CAGES.find((c) => Math.abs(at.x - c.x) <= 1 && Math.abs(at.z - c.z) <= 1)?.key;
}

function meetPip() {
	if (now.met) return undefined;
	now.met = true;
	return (async () => {
		await scene([
			["pip", "Ooohh... my head... is the snow supposed to be spinning? Whoa... a big-folk! A real one! And a... fluffy potato with legs?"],
			["pip", "I'm Pip! Junior Sleigh Mechanic at the North Pole. Well, I WAS. I think I just crashed Santa's sleigh."],
			["pip", "We were flying the Christmas Star south... and then HE came. Horns. Chains. Eyes like burning coals. KRAMPUS!"],
			["pip", "He smashed the Star into five glowing pieces and snatched them all. Without it there's no Christmas magic. No presents, no Christmas Eve at all!"],
			["pip", "But I saved THIS! Santa's Advent Calendar! Every fragment you bring home goes in here, and it'll sniff out the next one."],
			["pip", "Oh! And you can't go goblin-hunting in your pyjamas. Here: elf-forged armour and my Candy Cane Sword!"],
			["pug", "WOOF!"],
			["pip", "Ha! The potato agrees. Goblin tracks, heading west... lead the way, big-folk!"],
		]);
		go("cave_go");
	})();
}

function fragment(at) {
	particles("mythica:spark", middle(at, 1));
	soundAll("mythica.snow_fairy.found");
	for (const p of heroes()) if (!carries(p, "mythica:star_fragment")) give(p, kept("mythica:star_fragment"));
}

function fireworks(n) {
	for (let i = 0; i < n; i++) {
		system.runTimeout(() => {
			const at = { x: P.HOLLOW.x + Math.random() * 40 - 20, y: P.F + 12, z: P.HOLLOW.z + Math.random() * 40 - 20 };
			quietly(() => W.dim().spawnEntity("minecraft:fireworks_rocket", at));
			particles(pick(["mythica:spark", "mythica:aurora", "mythica:ember"]), { ...at, y: at.y + 10 });
		}, i * 12);
	}
}

function horde(goblins, imps) {
	for (const at of [{ x: 58, y: P.F, z: 8 }, { x: 74, y: P.F, z: -16 }]) spawnFoes("frost_goblin", Math.ceil(goblins / 2), at, 4);
	if (imps > 0) spawnFoes("shadow_imp", imps, { x: 60, y: P.F, z: 12 }, 5);
}

/** Waves of enemies: the first starts when a hero is `near`, the last one falling calls `done`. */
function waves(center, near, leash, list, done) {
	return async () => {
		now.wave ??= 0;
		if (now.wave === 0 && !anyoneNear(center, near)) return;
		if (now.wave > 0) {
			gatherFoes(center, leash);
			now.left = foesLeft(center);
			if (now.left > 0) return;
			await wait(30);
		}
		if (now.wave < list.length) {
			const start = list[now.wave];
			now.wave++;
			await start();
			now.left = foesLeft(center);
		} else await done();
	};
}

function launchCrow() {
	const a = Math.random() * Math.PI * 2;
	const from = { x: P.SKY.x + 22 * Math.cos(a), y: P.SKY.y + 6 + Math.random() * 6, z: P.SKY.z + 22 * Math.sin(a) };
	const body = quietly(() => W.dim().spawnEntity("mythica:shadow_crow", from));
	if (!body) return;
	enlist(body);
	pose(body, "none");
	now.crows.push({ body, from, k: 0 });
	sound("mob.phantom.idle", from, 1, 0.7);
}
/** Every tick: crows circle in, dive at the sleigh and wheel away again. */
export function flyCrows() {
	if (save.beat !== "flight") return;
	for (const c of now.crows ?? []) {
		if (!c.body.isValid) continue;
		c.k += 0.011;
		const hero = nearestHero(P.SKY);
		const goal = hero ? { ...hero.location, y: hero.location.y + 1.4 } : P.SKY;
		const s = 0.5 - 0.5 * Math.cos(Math.min(1, c.k) * Math.PI), side = Math.sin(c.k * 7) * 4 * (1 - s);
		const at = { x: c.from.x + (goal.x - c.from.x) * s + side, y: c.from.y + (goal.y - c.from.y) * s, z: c.from.z + (goal.z - c.from.z) * s + side };
		quietly(() => c.body.teleport(at, { facingLocation: goal }));
		pose(c.body, s > 0.6 ? "dive" : "none");
		if (c.k < 1) continue;
		if (hero) hurt(hero, 4, c.body);
		const a = Math.random() * Math.PI * 2;
		c.from = { x: P.SKY.x + 20 * Math.cos(a), y: P.SKY.y + 9, z: P.SKY.z + 20 * Math.sin(a) };
		c.k = -0.25;
	}
}

// ------------------------------------------------------------ bosses

function spawnBoss(type, at) {
	const e = W.dim().spawnEntity(`mythica:${type}`, middle(at), { spawnEvent: "mythica:story" });
	enlist(e, "mythica_boss");
	e.triggerEvent("mythica:fight");
	now.health = undefined;
	return e;
}
/** The boss, kept in its arena; if it has been lost altogether, a fresh one steps in with the same health. */
function keepBoss(type, center, leash) {
	if (now.boss?.isValid) {
		const health = now.boss.getComponent("minecraft:health");
		if (health) now.health = health.currentValue;
		if (flat(now.boss.location, center) > leash || now.boss.location.y < center.y - 8) quietly(() => now.boss.teleport(middle(center)));
		return now.boss;
	}
	if (!anyoneNear(center, 40)) return undefined;
	const health = now.health;
	now.boss = quietly(() => spawnBoss(type, center));
	if (now.boss && health) quietly(() => now.boss.getComponent("minecraft:health")?.setCurrentValue(health));
	if (now.boss && now.crystals) quietly(() => now.boss.setProperty("mythica:stage", now.crystals));
	return now.boss;
}

async function slam(yeti) {
	const mine = visit;
	act(yeti, "slam");
	sound("mob.ravager.roar", yeti.location, 1, 0.9);
	quietly(() => yeti.triggerEvent("mythica:hold"));
	await strike({ ...yeti.location }, 5.5, 25, 12, yeti, "mythica:frost", 0.6);
	if (mine !== visit || !yeti.isValid) return;
	now.stuck = true;
	pose(yeti, "stuck");
	bark("pip", "She's stuck! NOW! Hit the crystals!");
	await wait(110);
	if (mine !== visit || !now.stuck) return;
	now.stuck = false;
	pose(yeti, "none");
	quietly(() => yeti.triggerEvent("mythica:go"));
}

async function snowBombs(chief) {
	act(chief, "throw");
	await wait(14);
	for (const p of heroes()) {
		void strike({ ...p.location }, 2.6, 25, 9, chief, "mythica:frost", 0.4);
		sound("mythica.frost_goblin.whoosh", chief.location, 1.2);
	}
}

function krampusPhase(phase) {
	return {
		music: "krampus",
		night: true,
		at: () => ({ x: 5, y: P.ROOF.y, z: -428 }),
		cast: () => [],
		objective: phase.objective,
		target: phase.target,
		block: phase.block,
		enter() {
			now.boss = spawnBoss("krampus", { x: 0, y: P.ROOF.y, z: -441 });
			act(now.boss, "spawn");
			if (phase.start) quietly(() => now.boss.getComponent("minecraft:health")?.setCurrentValue(now.boss.getComponent("minecraft:health").effectiveMax * phase.start));
			phase.begin();
		},
		tick() {
			const k = keepBoss("krampus", P.ROOF, 17);
			if (!k) return;
			gatherFoes(P.ROOF, 24);
			const pace = phase.fury ? 60 : 100;
			if (now.t % pace === 0) {
				const move = Math.floor(now.t / pace) % 3;
				if (move === 0) void bellRoar(k);
				else if (move === 1) void iceSpikes(k, phase.fury ? 4 : 2);
				else void grab(k);
			}
			phase.each?.(k);
		},
		// Only the last phase can finish him.
		bossDown: phase.bossDown ?? (async () => undefined),
	};
}
async function bellRoar(k) {
	act(k, "bell_roar");
	sound("block.bell.hit", k.location, 2, 0.5);
	await strike({ ...k.location }, 7, 30, 12, k, "mythica:ember", 0.6);
	for (const p of heroes()) quietly(() => p.addEffect("darkness", 60, { showParticles: false }));
}
async function iceSpikes(k, rounds) {
	const mine = visit;
	for (let i = 0; i < rounds && mine === visit; i++) {
		for (const p of heroes()) void strike({ ...p.location }, 2.4, 20, 12, k, "mythica:frost", 0.7);
		await wait(18);
	}
}
async function grab(k) {
	const mine = visit;
	act(k, "grab");
	await wait(20);
	if (mine !== visit || !k.isValid) return;
	for (const p of heroes()) {
		if (dist(p.location, k.location) > 5) continue;
		hurt(p, 10, k);
		const dx = p.location.x - k.location.x, dz = p.location.z - k.location.z, d = Math.hypot(dx, dz) || 1;
		quietly(() => p.applyKnockback({ x: (dx / d) * 1.5, z: (dz / d) * 1.5 }, 0.8));
	}
}

// ------------------------------------------------------------ running it

export const beat = () => BEATS[save.beat] ?? BEATS.arrive;
export const checkpoint = () => beat().at();

function guard(promise) {
	if (!promise?.then) return;
	busy = true;
	const mine = visit;
	promise.catch((e) => console.warn(`[Mythica] ${save.beat}: ${e}\n${e?.stack ?? ""}`)).then(() => {
		if (mine === visit) busy = false;
	});
}

export function go(name) {
	save.beat = name;
	store();
	clearFoes();
	rest();
	start(true);
}
/** Begin the saved beat: a new one, or the one the world was closed in. */
export function start(fresh = false) {
	visit++;
	now = { t: 0 };
	busy = false;
	const b = beat();
	if (b.night) quietly(() => world.setTimeOfDay(18000));
	else if (fresh) quietly(() => world.setTimeOfDay(5000));
	music(b.music);
	if (fresh && b.chapter) title(b.chapter[0], `§e${b.chapter[1]}`);
	quietly(() => runCast(b.cast()));
	guard(b.enter?.());
}

/** Twice a second, while somebody is at the North Pole. */
export function tick() {
	const b = beat();
	if (now.t === undefined) return;
	now.t += 10;
	if (now.t % 20 === 0) quietly(() => runCast(b.cast()));
	const text = b.objective();
	if (text) showObjective(text, b.target());
	if (!busy) guard(b.tick?.());
}
export function onTouch(player, entity, key) {
	if (!busy) guard(beat().touch?.(player, entity, key));
}
export function onBlock(player, at) {
	if (!busy) guard(beat().block?.(player, at));
}
export function onShot(entity) {
	if (save.beat === "flight") guard(beat().shot(entity));
}
/** Is this blow allowed to land on the boss? */
export function bossBlow(entity, damage) {
	if (now.shield) {
		system.run(() => {
			if (!entity.isValid) return;
			if (beat().bossHit) guard(beat().bossHit());
			if (save.beat === "krampus_bells") sound("random.anvil_land", entity.location, 0.5, 1.6);
		});
		return false;
	}
	const health = entity.getComponent("minecraft:health");
	if (!health || health.currentValue - damage > 1) return true;
	if (!now.down && beat().bossDown) {
		now.down = save.beat !== "krampus_sack";
		system.run(() => guard(beat().bossDown()));
	}
	return false;
}

export const CHAPTERS = { 1: "arrive", 2: "peak_go", 3: "hollow_go", 4: "reindeer", 5: "landing" };
/** Jump to the start of a chapter, putting the world back as that chapter expects it. */
export function jump(chapter) {
	const n = Number(chapter);
	save.stars = n - 1;
	const before = { cub: n > 2, taken: n > 3 };
	save.flags = before;
	if (n > 3) Object.assign(save.flags, { lamps: { 0: true, 1: true, 2: true, 3: true, 4: true, 5: true }, wound: { nut0: true, nut1: true, nut2: true } });
	if (n > 4) Object.assign(save.flags, { herd: Object.fromEntries(P.REINDEER.map((r) => [r.key, true])), fixed: true });
	store();
	moveHeroes(BEATS[CHAPTERS[n]].at());
	system.runTimeout(() => {
		quietly(() => W.setCalendar(Math.min(save.stars, 3)));
		quietly(() => W.sealVault(n < 2));
		quietly(() => W.cage(P.CUB_CAGE.x, P.CUB_CAGE.y, P.CUB_CAGE.z, n < 3));
		for (const l of P.HOLLOW_LAMPS) quietly(() => W.light(l, n > 3));
		if (n > 4) quietly(() => W.keepDoor(true));
		for (const c of P.CAGES) quietly(() => W.cage(c.x, c.y, c.z, true));
		quietly(() => W.santaCell(true));
		quietly(() => W.stairDoor(true));
		quietly(() => W.closeFortress());
		go(CHAPTERS[n]);
	}, 60);
}
