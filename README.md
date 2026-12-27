# Mythica

A Fabric mod for Minecraft **26.3** that adds custom creatures, items and bosses for the Mythica survival world.

## Install

### Easiest: the modpack

The modpack installs everything for you: Mythica, Fabric, Sodium, Iris with the Complementary Unbound shader (already on), and Zoomify.

1. Install the [Modrinth App](https://modrinth.com/app).
2. Download `Mythica-Christmas-Adventure-<version>.mrpack` from the [Releases](https://github.com/dasunsucharith/mythica-mod/releases) page.
3. Double-click the file, or add a new instance in the Modrinth App and import it from the file. Then press Play.

Hold **C** to zoom. Press **F7** to turn the shader off if the game runs slowly. Needs Minecraft: Java Edition.

### Bedrock Edition: the add-on

1. On Windows, Android, iPhone or iPad, download `Mythica-Christmas-Adventure-Bedrock-<version>.mcaddon` from the [Releases](https://github.com/dasunsucharith/mythica-mod/releases) page and open it with Minecraft.
2. Create a new world and turn on the Mythica behavior pack. Check that the resource pack is on too.
3. Wait for "The North Pole is ready!", then hold the Sleigh Bell and use it.

Needs Minecraft 1.26.30 or newer. It is a separate, smaller retelling of the Java story, so some things differ. Consoles can't open the file directly: join a world or Realm that already has it.

### By hand (Java)

You need Minecraft **26.3** with:
- [Fabric Loader](https://fabricmc.net/use/) **0.20.1 or newer**. Run the Fabric installer again to update an older loader.
- [Fabric API](https://modrinth.com/mod/fabric-api/versions?g=26.3) **0.168.0+26.3 or newer**: pick a file whose name ends in `+26.3`.
- [GeckoLib](https://modrinth.com/mod/geckolib/versions?g=26.3) **5.5.7 or newer**, for 26.3.

> **"Incompatible mods found"?** Check the versions above. A common mix-up is downloading Fabric API `0.20.1+build...-1.16`: that's a Minecraft 1.16 file, not Fabric Loader 0.20.1. Delete it (and any `fabric-tag-extensions` jar that came with it) and get the `+26.3` Fabric API instead.

Download `mythica-<version>.jar` from the [Releases](https://github.com/dasunsucharith/mythica-mod/releases) page (not the `-sources` jar).

- **Singleplayer:** put the jar, Fabric API and GeckoLib in your `.minecraft/mods` folder and start the Fabric profile.
- **Multiplayer server:** put the same three jars in the server's `mods` folder. Every player also needs them in their own `mods` folder.

To build it yourself: install JDK 25 and run `./gradlew build`. The jar ends up in `build/libs/`.

## Content

- **Story mode**: a Christmas adventure at the North Pole with Pip the elf and Chico the pug. Start it from the admin panel or with `/mythica story start`.
  - *Prologue and Chapter 1: The Stolen Star*: find the North Pole, meet Pip, track the goblins to the ice cave and bring the first Star Fragment back to the Advent Calendar.
  - *Chapter 2: The Yeti's Peak*: tap the Advent Calendar with an empty hand to begin. Climb the Frozen Peak past goblin lookouts (crouch when the wind howls), free the Frost-Cursed Yeti by smashing her collar's crystals while she's stuck, rescue her cub, and bring the second fragment home.
  - *Chapter 3: Siege of Tinsel Hollow*: tap the calendar again and follow Pip home. Get the village ready before nightfall (relight the lamp posts, patch the wall, wind up Grandpa Tinker's Nutcracker Guards), ring the alarm bell, then hold off goblins, Shadow Imps and Goblin Chief Snaggletooth himself. Every job you finish makes the siege easier.
  - *Chapter 4: Flight of the Sleigh*: tap the calendar once more. Santa's five reindeer scattered in the crash, so follow Chico's nose to find them (one stuck on a frozen pond, one hiding in a deer herd, one cornered by a polar bear, two in an old elf barn). Pip and the mechanics fix the sleigh, then you fly it by night: look where you want to steer, throw snowballs at Krampus's Shadow Crows, and catch the Star Fragment the Aurora Wisps are guarding. The ride ends at the gates of Krampus's Ice Fortress.
  - *Finale: Krampus's Ice Fortress*: tap the calendar (or walk up to the fortress gate). Chico digs a tunnel under the wall; clear the goblin barracks for the Frost Key, then free the six captured elves from their cages (some levers are frozen solid, some cages are guarded by imps, and Bolt the mechanic picks the last lock). Climb the keep past Krampus's hoard to the roof and face him in three phases: ring his three bells till they shatter, light the lamps while his sack spills out waves of minions, then break through the Star's shields while he hurls ice spikes and blacks out the sky. Beat him and he shrinks into a very grumpy Krampling, who has the key to Santa's cell (he'll trade it for a cookie). Free Santa, lead everyone out to the sleigh Bolt has been fixing, and Santa flies you all home. Light the mended Star on the great tree and watch Tinsel Hollow's curse lift, then join the celebration: Santa waits at his workshop with the Starlight armour, a golden collar for Chico (who's yours to keep), and a permanent portal home. Then the credits. Ringing a bell on the fortress roof calls Krampus back for a rematch.
  - *Tinsel Hollow* has grown: Santa's workshop, a skating pond, a Christmas market and more cottages around the old village. It stays grey and dark under Krampus's curse until the Star is lit.
- **Pip's Map**: one map for the whole adventure. It shows whichever world you're in, with every known place marked and named: Pip's Waystation and your portals in the Overworld; the Advent Calendar, Santa's sleigh, the Frozen Cave, the Frozen Peak, Tinsel Hollow, Krampus's fortress and the portal home at the North Pole. A red X marks where to go next, and it zooms out by itself to keep every place (and you) on it. Hold right-click and scroll to zoom: scroll up to see the land close around you, scroll down to go back out to the whole picture. Hold it in your hand and it points the way: the next place to go, which direction to turn and how many blocks away. Pip's marks are small so a crowded map stays readable. It's a magic map: it works in every world (the Nether and the End too), draws the land around you as you travel even from your pack, and marks villages, temples, mansions, trial chambers and other structures you walk into. It can't be burned, blown up or despawn, it stays with you when you die, and if it's ever lost it flutters back to you (any copy left behind crumbles away, so there's only ever one). It comes in the welcome present (or Pip hands you one when you meet him). Chico still leads the way.
- **Conversations**: when Pip, Santa, Holly, the Mayor or the other elves talk to you, they come over, stand in front of you and face you until they've finished (except in the middle of a fight or a journey).
- **Music**: six original tracks. Calm themes while you explore the North Pole and Tinsel Hollow, and music of its own for the story's big moments: danger and the siege, the Krampus fight, riding the sleigh, and the celebration. Everywhere else you hear Minecraft's own music.
- **Story gear**: Pip's Elf-Forged armour and Candy Cane Sword, and Santa's Starlight armour, are tougher than netherite, come fully enchanted and never break (gear from older versions gets upgraded in your pack). Frost Goblins can't snatch them (or Pip's Map).
- **Story checklists**: tasks with several parts (the five reindeer, readying Tinsel Hollow, the barracks, the elves' cages, Santa's cell) list each part under the objective and tick it off as you go.
- **Healing the reindeer**: each lost reindeer is hurt. Find her, then right-click her with a carrot or cookie (Pip hands you some if you have none); once she's better she flies home to the sleigh by herself.
- **Santa's cell**: hold Santa's key and right-click the cell door to let him out.
- **Krampus**: his blows go straight through armour now (Protection still softens them), so even in full gear the fight is a fight.
- **North Pole wood**: Frosted Pine logs make spruce planks and Candy Cane logs make birch planks, so you can craft at the North Pole.
- **Pip's Waystation**: the welcome present holds Pip's Map as well as the letter. It marks a cabin 2,500 to 3,500 blocks away (a couple of in-game days' journey; the coordinates are scribbled on the map too). The chest inside has everything for a Sleigh Bell and a North Pole portal frame (a spare letter, gold, snowballs and snow blocks) plus food for the trip. Spot it by its tall candy-cane pole. Every player who reaches it gets their own supplies.
- **Yeti**: a gentle giant of the glacier peaks, in female, male and cub variants. Wild yetis wave at you and fight back only if hurt; cubs follow their mum. Spawn one with the Yeti Spawn Egg.
- **Santa Claus**: rescued in the finale, he lives at his workshop in Tinsel Hollow afterwards. Talk to him for a chuckle. Spawn one with the Santa Spawn Egg.
- **Starlight armour**: Santa's gift, white plate with gold trim, tougher than netherite and already enchanted. Wear all four pieces and the Star's light mends you and keeps the cold off.
- **Krampling**: what's left of Krampus after the finale: a knee-high horned grump. Crowd him and he throws a tantrum, then sulks; feed him and he calms down. He can't be hurt. Spawn one with the Krampling Spawn Egg.
- **Nutcracker Guard**: Grandpa Tinker's wind-up soldiers, in red-coated and blue-coated variants. Use one with an empty hand to wind its key and it will fight monsters near its post until it runs down.
- **Goblin Chief**: Snaggletooth, the crowned boss of the frost goblins. He lobs snow bombs, smashes the ground with his candy-cane club and calls in his goblins. Beat him and he sits down to sulk.
- **Aurora Wisp**: little glowing spirits of the aurora (green, teal, violet or rose) that drift over the North Pole on clear nights. They fly over to say hello and fade away at dawn, or if you hit them.
- **Shadow Crow**: Krampus's spies. Big black crows with ember-red eyes that circle overhead and dive at you. One snowball knocks them out of the sky.
- **Elves and Elf Villages**: elf villages appear in the North Pole's snowfields and frosted forests, and their elves trade.
- **Krampus** (boss): a 4-block-tall winter demon with 400 HP and a boss bar. Spawn him with the Krampus Spawn Egg or `/summon mythica:krampus`.
  - *Spawn rise*: he can't move for 2 seconds while he rises, then blacks everyone out.
  - *Claw*: every melee hit rings his bell and blacks out nearby players.
  - *Bell roar*: rings and roars, causing darkness within 48 blocks, blindness and slowness within 16, and damage plus launch within 8.
  - *Basket grab*: holds players within 4 blocks, then hurls them into the air.
  - *Dread pulse*: while hunting, a faint bell and short darkness every 5 seconds.
  - Drops Ember Shards and 250 XP.
- **Pug** (companion): a tame pug that follows you. Spawn one from the admin panel (already tamed to you) or with the Pug Spawn Egg (tame it with a bone).
  - Right-click with an empty hand: stay / follow. Left sitting, it falls asleep and snores.
  - Sneak + right-click: pet it (hearts, belly-up roll-overs, happy hops).
  - Dye: collar colour. Meat: heals it, or breeds two pugs into a puppy.
  - On its own it tilts its head, sneezes, licks its nose, play-bows, stretches, gets the zoomies, begs for food, shakes off water, barks at nearby monsters and celebrates when you come back. Wears a Santa hat in Christmas Mode.
  - Model, texture and animations are generated by `art/pug/build_pug.py`; `art/pug/preview_pug.py` renders Blender previews.
- **Ember Shard**: crafting material.
- **Christmas Mode** (off by default, saved with the world). Turn it on from the admin panel or with `/mythica christmas true`.
  - Every biome that normally gets rain gets snow instead, and snow layers pile up on the ground. Deserts, savannas, badlands, the Nether and the End stay dry.
  - Snow comes often: clear skies last at most 4 minutes (vanilla waits 10 to 150).
  - Water does not freeze over, so farms and water elevators keep working.
  - Planned: decorations, Christmas adventures and Krampus events.
- **Admin panel** (press **K**; rebind it under Options > Controls > Mythica). Operators only.
  - Turn Christmas Mode on or off.
  - Set the weather to clear, rain/snow or storm/blizzard for 5 minutes, 20 minutes, 1 hour or a random length.
  - Lock the weather (the `advance_weather` game rule).
  - Summon Krampus 8 blocks in front of you.
- **Commands**: `/mythica christmas` shows the current state, and `/mythica christmas true|false` turns Christmas Mode on or off (operators, or the server console).

## Requirements

- Fabric Loader 0.20.1+
- [Fabric API](https://modrinth.com/mod/fabric-api)
- [GeckoLib](https://modrinth.com/mod/geckolib) 5.5.7+

Install the mod on both the client and the server.

## Development

You need JDK 25. Then run:

```powershell
./gradlew build             # builds build/libs/mythica-<version>.jar
./gradlew deployToMythica   # builds and copies the jar into the Mythica Modrinth instance
./gradlew runServer         # local test server in ./run
```

### Adding a Blockbench creature

Models are made in Blockbench and converted to GeckoLib files:

```powershell
python tools/bbmodel_to_geckolib.py path/to/creature.bbmodel creature
```

This writes the model, animations and texture into `src/main/resources/assets/mythica/`. Then add an entity class in `com.mythica.entity` and a renderer in `com.mythica.client`, following Krampus.

## License

All rights reserved.
