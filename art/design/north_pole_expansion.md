# North Pole expansion: design proposal

Goal: walking through the North Pole should feel magical. It should be full of life at every size,
friendly residents who greet you, and blocks good enough that players carry them home to build with.
Everything also has to work on multiplayer servers.

## 1. Creatures (14), from tiny to huge

| # | Creature | Size | Where | Temper | The moment players remember |
|---|----------|------|-------|--------|-----------------------------|
| 1 | **Aurora Wisp** | tiny (0.3) | everywhere, at night | passive | Glowing motes drift up toward the aurora. Follow one and it leads you to the nearest landmark. |
| 2 | **Frost Moth** | tiny (0.4) | frosted forest | ambient | Pale blue moths flutter around lanterns and string lights, and glow faintly. |
| 3 | **Penguin** | small (0.6) | frozen sea, snowfields coast | passive | Waddles, belly-slides down slopes and across ice, dives for fish, and huddles in groups at night. Chicks follow parents. |
| 4 | **Snow Owl** | small (0.6) | frosted forest | passive | Perches on pine tops, turns its head right round to watch you, hoots at night, and swoops for rabbits. |
| 5 | **Gingerbread Folk** | small (0.7) | Candy Cane Grove | skittish | Cookie people with icing faces. They scatter, squeaking, when you run at them, and come back when you sneak. Feed them sugar and they dance. |
| 6 | **Snow Hare** | small (0.5) | snowfields | passive | Big-footed white hares that drum their feet, then zig-zag away in huge leaps. |
| 7 | **Wandering Snowman** | medium (1.0) | snowfields | passive | A living snowman with a top hat and carrot nose. Tips his hat at you, waddles slowly, and leaves a snow trail. Give him a carrot and he gives you a snowball gift. Melts and reforms if he's hurt. |
| 8 | **Arctic Seal** | medium (1.2 long) | frozen sea ice | passive | Lies on the ice floes, barks, and flops into the water when you come near. |
| 9 | **Nutcracker Guard** | medium (2.0 tall) | elf villages | neutral, protective | A wooden soldier on patrol who salutes the player and fights monsters that come near the village. |
| 10 | **Crystal Stag** | large (1.6) | glacier peaks, rare | passive, shy | A white stag with glowing ice-crystal antlers, very rare. It leaves a sparkling trail and vanishes in a snow flurry if you chase it. Feed it a golden carrot for its blessing (Speed and Jump for 5 minutes). |
| 11 | **Walrus** | large (2.0 long) | frozen sea shore | neutral | Lazy and huge. It bellows and tusk-shoves you if you crowd it. |
| 12 | **Yeti** | large (2.6 tall) | glacier peaks | neutral, gentle | A shaggy, kind giant who waves, sits by campfires and plays with snowballs. Hit it and it roars and throws snowball volleys, then forgives you. |
| 13 | **Tundra Mammoth** | huge (3.5 tall) | snowfields, rare herds | neutral | Slow herds, trumpeting calls, and calves. You can shear their winter wool. Later it could become a mount carrying several riders in multiplayer. |
| 14 | **Snow Golem (natural)** | medium | snowfields, near villages | friendly | Vanilla snow golems appear naturally, help the elves, and pelt monsters. |

There are already **Snow Fairies**, **Deer**, foxes, rabbits, wolves, goats and polar bears, so this
takes the North Pole to around 20 kinds of creature.

## 2. North Pole residents: the Elves

- **Elf Villages**: a new landmark of 4–8 cottages, a toy workshop, a bakery, a reindeer stable, a
  Christmas tree square with lights, lamp posts, and a well that's frozen over. Each village is
  guarded by Nutcracker Guards and snow golems.
- **Elves**, five kinds, each with its own outfit colour and job:
  - Toymaker: hammers at the workbench.
  - Baker: carries a tray of cookies.
  - Gift Wrapper: holds ribbon.
  - Lamplighter: lights the lamps at dusk.
  - Sleigh Mechanic: works with a wrench.
- **They feel alive**:
  - They turn and **wave** when you walk up and wave back when you wave (sneak twice).
  - They have little chat bubbles ("Happy Christmas!", "Mind the ice!").
  - They follow a day routine (work, gather in the square at dusk, go home at night) and cheer when
    you open a present near them.
- **Trading**: elves trade for **Cookies** and **Candy Canes** instead of emeralds. Their goods:
  - decoration blocks
  - Sleigh Bells
  - letters
  - elf gear pieces
  - hot cocoa
  - snow globes
- **Multiplayer**: everything is server-driven, so every player sees the same elves doing the same
  things.

## 3. Decoration blocks to bring home (all craftable, all work in the Overworld)

- **Frosted Pine wood set**: planks, stairs, slab, fence, gate, door, trapdoor, sign, from the
  existing frosted pine logs.
- **Gingerbread set**: block, bricks, stairs, slab, wall, plus gingerbread windows with icing frames.
- **Icing set**: block, stairs, slab, and icing drips (a hanging block).
- **Candy set**: candy cane pillar, peppermint block, peppermint swirl tile, candy fence, gumdrop
  blocks in 6 colours.
- **Lights and decor**:
  - lighting: string lights (wall and ceiling, coloured or warm white, slowly twinkling), ice
    crystal lamp, aurora lantern
  - wall and tree decorations: garland, wreath, Christmas stocking (holds one item), star tree
    topper (glowing), tinsel
  - festive pieces: fireplace with mantle, snow globe (animated inside), nutcracker statue
  - snow and ice: snow brick and packed snow tiles, frosted glass
- Every block has a recipe in the recipe book. Elves sell some of them, and the landmark chests
  have them as loot.

## 4. Making it a mod anyone can download

- **Builds on every push**: GitHub Actions builds and checks the jar on every push.
- **Releases from a tag**: pushing a version tag (e.g. `v0.2.0`) publishes a GitHub Release with the
  jar attached. Modrinth and CurseForge can be added later with the same workflow (the
  `mc-publish` action).
- **Dedicated-server tested**: each release is started on a real dedicated server first, so nothing
  client-only crashes servers.
- **Install guide in the README**:
  - Fabric Loader 0.20.1+ for Minecraft 26.3, Fabric API, and GeckoLib 5.5.7+.
  - Singleplayer: drop the jar in `mods`.
  - Servers: the same jar goes on the server and every player's client.
- **Server-friendly settings**: a config for server owners, covering spawn rates, whether the
  welcome gift is given, and Christmas Mode default.
- **Licence**: currently "All-Rights-Reserved", which means nobody may legally redistribute it.
  That's fine for "download and play", but the owner should choose deliberately (common choices:
  ARR, MIT, or CC BY-NC).

## 5. Suggested order (deadline 24 December)

1. **Release pipeline and server test** (so every later step can ship).
2. **Elves and an Elf Village**, with waving and trading. This is the biggest "magical" win.
3. **Penguin, Wandering Snowman, Aurora Wisp, natural snow golems** (fast, high delight).
4. **Decoration block sets** (wood, gingerbread, icing, candy, lights).
5. **Yeti, Crystal Stag, Gingerbread Folk, Snow Owl, Nutcracker Guard.**
6. **Seal, Walrus, Hare, Frost Moth, Mammoth.**

Every creature follows the usual pipeline: a model with Blender previews sent for approval first,
then the in-game version.
