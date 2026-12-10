# Credits

HeMiCraft is an unofficial re-imagining of mechanics from three classic tech mods.
It is **not** an official continuation of any of them and is not endorsed by their authors.

## Inspirations and sources

- **IndustrialCraft 2** (Alblaka, Player and the IC2 team): mechanics and numbers only, re-implemented from
  public documentation (wikis, gameplay). No IC2 code, textures or other assets are included.
- **BuildCraft** (SpaceToad, CovertJaguar and the BuildCraft team): code under MPL-2.0, assets under MMPL.
  Any derived file is listed below with its original header kept.
- **Project Red** (MrTJP and contributors): MIT. Any derived file is listed below with its copyright notice kept.

## Derived files

_None yet._

## Assets

- Block and item textures are produced by the datagen texture generator (`HCTextureProvider`). Most are recolored
  from vanilla Minecraft textures (Mojang). Plates, gears, the resin spot and tools are drawn procedurally. No IC2,
  BuildCraft or Project Red textures are used (see ADR-0008 in the design docs). The marble and volcanic basalt blocks follow the look of
  Project Red's marble and basalt, but are drawn from scratch by the generator.
- The sounds of machines are computed by `soundgen/sounds.py`; nothing was recorded or taken from elsewhere.
- `assets/hemicraft/icon.png`: drawn by `resourcepack/mod_icon.py` (the icon of the packs without the size tag).

## Tooling

- Fabric Loader, Fabric API and Fabric Loom (Apache-2.0).

## Libraries and integrations

- Team Reborn Energy (MIT), bundled jar-in-jar: shared energy API.
- Mod Menu by Prospector and TerraformersMC (MIT), optional and **not bundled**: compiled against its public API only; our
  settings button loads when the player installs Mod Menu.
- Jade by Snownee (CC BY-NC-SA 4.0), optional and **not bundled**: compiled against its public API only; our plugin
  loads when the player installs Jade.
- Just Enough Items by mezz (MIT) and Roughly Enough Items by shedaniel (MIT), optional and **not bundled**: compiled
  against their public APIs only; our plugins load when the player installs either viewer. REI's API exposes types from
  Architectury (LGPL-3.0) and Cloth Basic Math, which are compile-time dependencies only and never bundled.
