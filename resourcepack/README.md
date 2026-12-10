# Resource packs

`build_pack.py` draws two resource packs, 32x and 64x: every block and item of Minecraft and HeMiCraft, the interface, the letters and
the main menu. They are separate downloads and not part of the mod jar.

| File | What it draws |
|---|---|
| `scaler.py` | Blocks, items and small pictures: the game's own, larger and smooth |
| `metal.py`, `windows.py`, `gui.py` | Windows, buttons, bars and menus in steel, gunmetal and amber |
| `font.py` | The letters as smooth strokes of the same width |
| `title.py`, `panorama/`, `splashes.txt` | The HeMiCraft logo in place of the game's, icon of the pack, the view and the yellow texts in the main menu |
| `mod_icon.py` | The icon of the mod (`python mod_icon.py <64x pack zip>`): the pack icon without the size tag |

    pip install numpy Pillow scipy
    python build_pack.py --jar <minecraft client jar> --out <folder>
    python check_pack.py <minecraft client jar> <built zip>

The look is inspired by the Faithful pack (smooth outlines, the original colours and shapes), but the tool is our own and no file of
Faithful or any other pack is used. The packs are drawn from Minecraft's own textures, so Mojang's usage guidelines apply to them:
share them for free and do not present them as official.

`InterfaceClientGameTest` photographs menus and windows (`HC_INTERFACE=<interface size>`).

To run the client game tests with a pack, set the environment variable `HC_TEST_PACK` to the zip.
