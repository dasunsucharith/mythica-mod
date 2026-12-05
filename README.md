# Mythica

A Fabric mod for Minecraft **26.3** that adds custom creatures, items and bosses for the Mythica survival world.

## Content

- **Krampus** (boss): a 4-block-tall winter demon with 400 HP and a boss bar. Spawn him with the Krampus Spawn Egg or `/summon mythica:krampus`.
  - *Spawn rise*: he can't move for 2 seconds while he rises, then blacks everyone out.
  - *Claw*: every melee hit rings his bell and blacks out nearby players.
  - *Bell roar*: rings and roars, causing darkness within 48 blocks, blindness and slowness within 16, and damage plus launch within 8.
  - *Basket grab*: holds players within 4 blocks, then hurls them into the air.
  - *Dread pulse*: while hunting, a faint bell and short darkness every 5 seconds.
  - Drops Ember Shards and 250 XP.
- **Ember Shard**: crafting material.
- **Winter** (all of December, by the real calendar):
  - Every biome that normally gets rain gets snow instead, and snow layers pile up on the ground. Deserts, savannas, badlands, the Nether and the End stay dry.
  - Snow comes often: clear skies last at most 4 minutes (vanilla waits 10 to 150).
  - `/weather clear` and the `advance_weather` game rule still work. Water does not freeze over, so farms and water elevators keep working.
  - For testing, add the JVM argument `-Dmythica.winter=on` or `-Dmythica.winter=off`.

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
