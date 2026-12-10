"""The icon of the mod (assets/hemicraft/icon.png): the icon of the packs without the size tag.

    python mod_icon.py <built 64x pack zip>
"""
import sys
import zipfile
from pathlib import Path

import metal
import title
from build_pack import encode, read

OUT = Path(__file__).resolve().parent.parent / 'src/main/resources/assets/hemicraft/icon.png'


def main():
    blocks = 'assets/hemicraft/textures/block/'
    with zipfile.ZipFile(sys.argv[1]) as pack:
        front, side, top = (read(pack.read(blocks + name + '.png'))[:64]
                            for name in ('induction_furnace_front_active', 'machine_side', 'machine_casing'))
    OUT.write_bytes(encode(metal.scale(title.icon(front, side, top, None), 4)))
    print(OUT)


if __name__ == '__main__':
    main()
