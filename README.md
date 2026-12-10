# <img src="src/main/resources/assets/hemicraft/icon.png" width="40" height="40" alt=""> HeMiCraft

[![Latest release](https://img.shields.io/github/v/release/Hemal1k/HeMiCraft?label=release)](https://github.com/Hemal1k/HeMiCraft/releases/latest) [![Downloads](https://img.shields.io/github/downloads/Hemal1k/HeMiCraft/total)](https://github.com/Hemal1k/HeMiCraft/releases) [![License: MIT](https://img.shields.io/github/license/Hemal1k/HeMiCraft)](LICENSE) ![Minecraft 26.3](https://img.shields.io/badge/Minecraft-26.3-62B47A) ![Fabric](https://img.shields.io/badge/loader-Fabric-DBD0B4)

An industrial mod for Minecraft Java Edition (Fabric): electric machines, pipes, engines and quarries, redstone wires
and logic gates, all on **one energy system, one set of metals and one style**. Written from scratch for current
Minecraft, with a world to match: volcanoes as big as mountains, oil country, ruins of an older industry, and a minimap.

**[Download](https://github.com/Hemal1k/HeMiCraft/releases/latest)** · [Report a problem](https://github.com/Hemal1k/HeMiCraft/issues)

![HeMiCraft](.github/screenshot.jpg)

> An unofficial fan project, not affiliated with Mojang or Microsoft.

## Download

| File | For |
|---|---|
| `hemicraft-<version>.jar` | The mod, for the **client and the dedicated server** alike (one jar for both, as usual for Fabric). Team Reborn Energy is inside. |
| `hemicraft-<version>-sources.jar` | The source code of that version (also as the zip and tar.gz GitHub adds to each release). |
| `HeMiCraft-Textures-32x-26.3.zip`, `HeMiCraft-Textures-64x-26.3.zip` | Optional resource packs: every block and item of Minecraft and HeMiCraft, the interface, the letters and a HeMiCraft main menu, smooth in 32x or 64x. |
| `SHA256SUMS.txt` | Checksums of the files above. |

Needs **Minecraft 26.3**, **Fabric Loader 0.20.1+**, **Fabric API 0.168.0+26.3** and Java 25 (bundled with the launcher).

## Features

- **Energy**: the basic generator, solar panels, wind and water mills, geothermal and semifluid
  generators; cables with voltage tiers, transformers, batteries and energy storage; an energy monitor.
- **Machines**: macerator, electric and induction furnace, compressor, extractor, canning machine, recycler, ore washing
  plant, centrifuge and more, with upgrades; a multiblock industrial plant.
- **Logistics**: item and fluid pipes with filters and sorting, engines, the quarry, mining well and filler, crafting by
  machine, block breakers and deployers, farming by machine and a storage terminal with crafting on request.
- **Redstone**: insulated and bundled wires, logic gates, lamps and displays.
- **Tools and armour**: electric tools, NanoSuit and QuantumSuit, jetpack, backpacks.
- **Late game**: the nuclear reactor, UU-Matter and teleporters.
- **World**: ores of tin, silver, lead, uranium and three gems, rubber trees, marble caves, volcanoes with gem pockets,
  oil wells with tar pits, ruins, lost towns and old mine heads, engineer villagers.
- **Map**: minimap with cave view, world map, waypoints with a list and a destination, radar filters, slime chunks.
- **Guide**: the Engineer's Manual in the game; JEI, REI, Jade and Mod Menu are supported (optional, none is bundled).

![Gallery](.github/gallery.jpg)

## Installing (players)

1. Install Minecraft Java Edition **26.3** and the **Fabric Loader 0.20.1** or newer
   ([fabricmc.net/use](https://fabricmc.net/use/installer/)), and start the "fabric-loader-26.3" profile once.
2. Put these jars into `.minecraft/mods`:
   - `hemicraft-<version>.jar` (this mod; Team Reborn Energy is bundled inside),
   - **Fabric API** `0.168.0+26.3` or newer (Modrinth / CurseForge).
3. Optional, recommended: **JEI** or **REI** (recipes of all machines), **Jade** (machine energy and progress when
   looking at a block), **Mod Menu** (settings button). None of them is required and none is bundled.
4. Start the game with the Fabric profile. The creative tabs "HeMiCraft: …" list everything.
5. Craft the **Engineer's Manual** (book + copper ingot) and right-click it: an in-game guide
   that walks through the whole progression. Pages are Markdown under `assets/hemicraft/guide/<language>/`,
   so resource packs can change or translate them.

Resource packs: our textures follow the active pack. With Faithful 32x (or any pack that retextures vanilla stone
and metals) the mod repaints its blocks and items in the pack's style and resolution at every resource reload.

## Dedicated server

1. Download the Fabric server launcher for 26.3 / Loader 0.20.1 from [fabricmc.net](https://fabricmc.net/use/server/)
   and run it once; accept the EULA in `eula.txt`.
2. Put `hemicraft-<version>.jar` and **Fabric API** into the server's `mods` folder. Jade/JEI/REI are not needed
   on the server (Jade shows extra machine data when it is installed on both sides).
3. Every player needs the same mod version on the client.
4. Recommended `server.properties`: `allow-flight=true` if players use the jetpack or QuantumSuit for long flights
   (otherwise the server kicks them for flying).

## Configuration

In the game: Engineer's Manual, **Settings**, or the settings button in Mod Menu. The files:

`config/hemicraft/common.json` (server, or singleplayer world host), created on first start:

| Key | Default | Meaning |
|---|---|---|
| `worldgen.*` | true | Turn individual ores, marble, marble caves, volcanoes, ruins, mine heads, village workshops, rubber trees and oil wells on or off |
| `energy.overvoltage` | `EXPLODE` | Machine hit by a packet above its tier: `EXPLODE`, `BURN_OUT` or `IGNORE` |
| `energy.cableBurn` | true | Cables carrying more than their capacity burn |
| `energy.explosionPower` | 2.0 | Overvoltage explosion power (0–4; 0 only destroys the machine) |
| `logistics.engineOverheatExplode` | false | Overheated engines explode instead of only stopping |
| `logistics.quarryChunkLoading` | true | Quarries keep the chunks of their area loaded while working |
| `nuclear.reactorExplosions` | true | A melting-down reactor explodes (false: it only destroys itself) |
| `nuclear.reactorHeatEffects` | true | A hot reactor sets fires, boils water and melts blocks around it |

`config/hemicraft/client.json` (each player):

| Key | Default | Meaning |
|---|---|---|
| `regenerateTextures` | true | Repaint our textures from the active resource packs (false: always the built-in 16x ones) |

## Development

The code is not obfuscated (Minecraft 26.x), so Loom works directly with Mojang names; no mappings are configured.

> **Note:** keep the working copy on a local disk. Loom fails on network shares (SMB) because it rewrites jars
> through a zip file system.

```
gradlew build              # compile, unit tests, jar
gradlew runClient          # dev client (run/client)
gradlew runServer          # dedicated dev server (run/server, set eula=true in run/server/eula.txt first)
gradlew runGameTest        # headless GameTest server
gradlew runClientGameTest  # client GameTests
gradlew runDatagen         # regenerate data (recipes, tags, models, lang)
gradlew vscode             # regenerate .vscode/launch.json
gradlew genSourcesWithVineflower   # decompiled Minecraft sources for reading
```

## Project layout

- `src/main`: common code (runs on client and dedicated server)
- `src/client`: client-only code (rendering, screens) and data generation
- `src/gametest`: Fabric GameTests (separate mod `hemicraft-gametest`)
- `src/test`: JUnit tests of pure logic

Design documents, analysis and progress notes are kept outside this repository.

## Other projects

More of my projects (small apps for Windows) are on [my GitHub profile](https://github.com/Hemal1k).

## License

The code is [MIT](LICENSE). Third-party notices: [LICENSES/](LICENSES/) and [CREDITS.md](CREDITS.md).

HeMiCraft is inspired by the mods IndustrialCraft 2, BuildCraft and Project Red. It is not affiliated with or endorsed by
their authors, and no code or textures of those mods are used: the mechanics are written anew from public descriptions.

The textures of the mod are made by its generator from Minecraft's own textures, and the resource packs are drawn from them
too. Those parts remain Mojang's and are not covered by the MIT license: they are shared for free under Mojang's usage
guidelines and may not be sold or presented as official.
