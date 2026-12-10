"""
Builds the HeMiCraft resource packs (32x and 64x) from the textures of the installed game and of the mod.

    python build_pack.py --jar minecraft-client.jar --out folder [--only text]

Nothing is taken from other packs, and no texture of the game is stored in this repository. Needs numpy, Pillow and scipy.
"""
import argparse
import io
import json
import multiprocessing
import re
import zipfile
import zlib
from pathlib import Path

import numpy as np
from PIL import Image

import font
import gui
import metal
import scaler
import title

HERE = Path(__file__).resolve().parent
REPO = HERE.parent
GAME = re.compile(r'assets/minecraft/textures/(block|item|entity/(chest|bell|banner|conduit|decorated_pot|shulker|enchantment|shield|cushion))/.*\.png$')
MOD = re.compile(r'assets/hemicraft/textures/(block|item|gui)/.*\.png$')
INTERFACE = re.compile(r'assets/(minecraft|hemicraft)/textures/(gui/(?!realms|presets|title)|mob_effect/|map/decorations/).*\.png$')
LETTERS = re.compile(r'assets/minecraft/textures/font/(\w+)\.png$')
LOGO = re.compile(r'assets/minecraft/textures/gui/title/(minecraft|minceraft)\.png$')

FLUID = re.compile(r'water|lava|fire_|portal|_still|_flow|fluid|debug|soul_fire|redstone_dust')
STRAIGHT = re.compile(r'^gate_|_gate_|_gate$(?<!fence_gate)|brick|planks|tiles|shelf$|bookshelf|smooth_stone_slab|_wool|concrete$|terracotta$')
SLIGHT = re.compile(r'glass|ice|_wool|concrete$|terracotta$|snow|quartz|calcite|bone')
NATURAL = re.compile(
    r'(^|_)(stone|cobblestone|deepslate|dirt|mud|clay|sand|gravel|grass|podzol|mycelium|moss|netherrack|nylium|granite|diorite|andesite|tuff|'
    r'basalt|blackstone|obsidian|end_stone|bedrock|ore|leaves|log|stem|hyphae|wood|coral|sculk|magma|glowstone|shroomlight|sponge|hay|cactus|'
    r'pumpkin|melon|mushroom|wart|roots|vine|bush|flower|sapling|crop|stage\d|farmland|path|snow|ice|calcite|dripstone|amethyst|cluster|bud|marble|'
    r'raw|powder|soul|froglight|honey|slime|web|lichen|azalea|fern|tulip|kelp|seagrass|lily|bamboo|wheat|carrots|potatoes|beetroots|berry|egg|'
    r'resin|creaking|eyeblossom|leaf|litter|dust|wildflowers|petals|rail_corner|poppy|dandelion|orchid|allium|bluet|daisy|rose|peony|lilac|'
    r'sunflower|torchflower|pitcher|spore|dripleaf|chorus|cocoa|cake|campfire|torch|quicksand|oil|scorched|cracked)(_|$)')
MANMADE = re.compile(r'fence|mosaic|rail$|hopper|anvil|cauldron|polished|cut_|chiseled|smooth|bricks|pillar|log_top|stem_top|stripped|door|trap|glass|lamp|lantern|machine|frame|panel|_block$')


def kind(path):
    """0 natural shapes, 1 built things, 2 straight joints."""
    if '/item/' in path and '/gate_' not in path:
        return 0
    name = path.rsplit('/', 1)[-1][:-4]
    if '/entity/' in path:
        return 2
    if STRAIGHT.search(name):
        return 2
    if MANMADE.search(name):
        return 1
    return 0 if NATURAL.search(name) else 1


def read(data):
    return np.asarray(Image.open(io.BytesIO(data)).convert('RGBA'))


def sized(meta, factor):
    """Frames of an animation are given in pixels of the texture."""
    animation = (meta or {}).get('animation', {})
    if not {'width', 'height'} & set(animation):
        return meta
    return meta | {'animation': animation | {k: animation[k] * factor for k in ('width', 'height') if k in animation}}


def paint(job):
    """The path, the texture for each pack and the description for each pack."""
    path, data, meta = job
    meta = json.loads(meta) if meta else None
    if LOGO.match(path):
        done = encode(title.logo(read(data)))
        return path, (done, done), (None, None)
    if LETTERS.match(path) or INTERFACE.match(path):
        if LETTERS.match(path):
            image = font.paint(LETTERS.match(path)[1], read(data))
        else:
            image, changed = gui.paint(path, read(data), meta)
            meta = changed or meta
        return path, tuple(encode(metal.scale(image, n)) for n in (2, 4)), tuple(sized(meta, n) for n in (2, 4))
    small, large = texture(path, data, meta)
    return path, (small, large), tuple(sized(meta, n) for n in (2, 4))


def texture(path, data, meta):
    picture = read(data).astype(float)
    animation = (meta or {}).get('animation')
    height, width, _ = picture.shape
    frame = height if animation is None else animation.get('height', min(height, width))
    name = path.rsplit('/', 1)[-1]
    grain = 0 if FLUID.search(name) else 0.45 if SLIGHT.search(name[:-4]) or '/item/' in path else 1
    seed = zlib.crc32(path.encode())
    if 'destroy_' in name:  # cracks are laid over every block: the same shapes, only larger
        large = np.repeat(np.repeat(picture, 4, 0), 4, 1)
        return encode(large[::2, ::2]), encode(large)
    large = np.concatenate([scaler.enlarge(picture[y:y + frame], seed, kind(path), grain) for y in range(0, height, frame)])
    cutout = set(np.unique(picture[..., 3])) <= {0, 255}
    return encode(scaler.halve(large, cutout)), encode(large)


def encode(image):
    out = io.BytesIO()
    Image.fromarray(np.clip(image, 0, 255).round().astype(np.uint8), 'RGBA').save(out, 'PNG', optimize=True)
    return out.getvalue()


def sources(jar):
    """Every texture by its path in a resource pack, with the file that describes its animation."""
    files = {}
    with zipfile.ZipFile(jar) as game:
        for name in game.namelist():
            if any(p.match(name.removesuffix('.mcmeta')) for p in (GAME, INTERFACE)) or LETTERS.match(name) and LETTERS.match(name)[1] in font.FONTS:
                files[name] = game.read(name)
        version = json.loads(game.read('version.json'))
    for root in (REPO / 'src/main/generated', REPO / 'src/main/resources'):
        for file in root.glob('assets/hemicraft/textures/**/*.png*'):
            name = file.relative_to(root).as_posix()
            if MOD.match(name.removesuffix('.mcmeta')):
                files[name] = file.read_bytes()
    return files, version


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--jar', required=True)
    parser.add_argument('--out', required=True)
    parser.add_argument('--only', default='')
    parser.add_argument('--threads', type=int, default=8)
    arguments = parser.parse_args()
    files, version = sources(arguments.jar)
    jobs = [(name, data, files.get(name + '.mcmeta')) for name, data in files.items() if name.endswith('.png') and arguments.only in name]
    out = Path(arguments.out)
    out.mkdir(parents=True, exist_ok=True)
    jobs.sort(key=lambda job: '/gui/container/' not in job[0])  # the slow ones first
    with multiprocessing.Pool(arguments.threads) as pool:
        painted = pool.map(paint, jobs, chunksize=4)
    textures = {path: pictures for path, pictures, _ in painted}
    major = version['pack_version']['resource_major']
    for index, size in enumerate((32, 64)):
        target = out / f'HeMiCraft-Textures-{size}x-{version["id"]}.zip'
        with zipfile.ZipFile(target, 'w', zipfile.ZIP_DEFLATED) as pack:
            pack.writestr('pack.mcmeta', json.dumps({'pack': {
                'description': f'\u00a76Steel, copper and amber light\n\u00a77Blocks, items, windows and letters in {size}x',
                'min_format': major, 'max_format': major}}, indent=2))
            for path, pictures, descriptions in painted:
                pack.writestr(path, pictures[index])
                if descriptions[index]:
                    pack.writestr(path + '.mcmeta', json.dumps(descriptions[index]))
            if not arguments.only:
                menu(pack, files, textures, size)
        print(target, len(painted), 'textures', target.stat().st_size // 1024, 'KB')


def menu(pack, files, textures, size):
    """The icon of the pack and the main menu."""
    letters = read(files['assets/minecraft/textures/font/ascii.png'])
    blocks = 'assets/hemicraft/textures/block/'
    front, side, top = (read(textures[blocks + name + '.png'][1])[:64] for name in ('induction_furnace_front_active', 'machine_side', 'machine_casing'))
    pack.writestr('pack.png', encode(metal.scale(title.icon(front, side, top, title.written(letters, str(size))), 8)))
    pack.writestr('assets/minecraft/textures/gui/title/edition.png', encode(title.edition(letters)))
    logo = encode(title.logo(title.lettering(letters)))  # HeMiCraft where the game writes its name
    for name in ('minecraft', 'minceraft'):
        pack.writestr(f'assets/minecraft/textures/gui/title/{name}.png', logo)
    for file in sorted((HERE / 'panorama').glob('*.jpg')):
        picture = Image.open(file)
        png = io.BytesIO()
        picture.resize((size * 16, size * 16), Image.LANCZOS).save(png, 'PNG', optimize=True)
        pack.writestr(f'assets/minecraft/textures/gui/title/background/{file.stem}.png', png.getvalue())
    pack.write(HERE / 'splashes.txt', 'assets/minecraft/texts/splashes.txt')


if __name__ == '__main__':
    main()
