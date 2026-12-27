# Tensura: Another World

This mod is developed and maintained using AI generated code and assets.

An unofficial add-on for [Tensura: Reincarnated](https://www.curseforge.com/minecraft/mc-mods/tensura-reincarnated) on
Minecraft 1.21.1 (NeoForge). It is not made or endorsed by ManasMods, who make Tensura: Reincarnated and ManasCore.

## What it adds
- **Races:** 37 new ones in Tensura's own race system. Elementals and the fairies and dryads they become, insectars, kobolds
  and dragonoids, and new stages in Tensura's own lines. Six of them can be chosen at the start.
- **Ultimate skills:** 55, each reached in its own way, learned, slotted and mastered like Tensura's skills.
- **The Spirit World:** a dimension of seven elemental lands with villages, ruins, trials and floating isles.
- **A rebuilt Hell:** a wide wilderness of ash and slate with the Abyss below. Six rare island domains lie in it under skies
  of their own, each with a lord's seat and daemons in its lord's colours, of higher rank the closer you come.
- **True Dragons:** four of them, with lairs to find and fights of their own.
- **Nations:** Tensura's peoples found, join and run settlements, with rival nations, an adventurers' guild, contests and a labyrinth.
- **Rebirth and forms:** climb six soul grades by being reborn; your body follows your race and its transformations.
- **Subordinates** who learn skills by what they do, and **magicules** that gather in the land, change metals and give birth
  to monsters.
- **Summoning:** people call spirits and demons to fight for them, and now and then they call you.
- **A story** in 19 steps.

In game, `/summons call|answer|night|gift|cast` tries out the summons; operators and tests only, players need none. In a world
with no village or labyrinth, no calls come.

## Needed mods
| | |
|---|---|
| NeoForge | 21.1.256 or newer, for Minecraft 1.21.1 |
| Tensura: Reincarnated | 2.0.1 or newer, with everything it needs itself (GeckoLib, SmartBrainLib, TerraBlender) |
| ManasCore | 3.0.2.9 or newer |
| Architectury API | 13.0.8 or newer |
| Draconic Arts Core | 0.16.0 or newer |
| Nations | 0.22.0 or newer |

Optional: Just Enough Items and Jade show more about magicules and forms, and Tool Forge's honed modules count as refined.

## Building
Java 21 is needed. Draconic Arts Core and Nations are not open source and not in a public Maven repository. Take their released jars,
in the versions `gradle.properties` names, and put them into your local Maven repository (`mvn install:install-file`) under the names
`build.gradle` asks for; Gradle finds them there. The other mods are downloaded from CurseForge and Modrinth, are only compiled against
and are never part of the jar.

| | |
|---|---|
| `gradlew build` | compile, unit tests, jar in `build/libs/` |
| `gradlew test` | unit tests only (no game) |
| `gradlew runClient` / `runServer` | a development game with only this mod |
| `gradlew runData` | data generation into `src/generated/resources` |

Much of the data and art is written by scripts in `scripts/` and `tools/` (Python with Pillow, some PowerShell); change those
rather than their output. `tools/hell/gen_world.py` writes Hell, for example. Previews go to `build/previews`, or to the folder
in the environment variable `PREVIEWS`.

## Bugs
Please report bugs in the [issue tracker](https://github.com/Draconic-Arts-Automata/Another-World/issues).

## License
Copyright (C) 2026 Draconic Arts Automata.

GNU General Public License, version 3 or (at your option) any later version: see [LICENSE](LICENSE).
[LICENSE-EXCEPTION](LICENSE-EXCEPTION) adds a permission to combine it with Minecraft, NeoForge, Tensura: Reincarnated, Draconic Arts Core,
Nations and the optional mods. That permission covers this mod's own code only, not ManasCore's.

Files from others in this repository:
- The Gradle wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/`): Apache License 2.0, by the Gradle authors.
- The build template that `build.gradle`, `settings.gradle`, `gradle.properties` and `neoforge.mods.toml` started from: the NeoForge
  MDK, MIT License, see [TEMPLATE_LICENSE.txt](TEMPLATE_LICENSE.txt).

The unit tests use JUnit 5 (Eclipse Public License 2.0), which Gradle downloads.
