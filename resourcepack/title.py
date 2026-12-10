"""The first things to see: the logo and the line below it, and the picture of the pack itself."""
import numpy as np
from scipy import ndimage

import metal as m

NAME = 'HeMiCraft'
WORDS = 'INDUSTRIAL EDITION'


def logo(picture):
    """The game's logo as steel with glowing sides; same size."""
    rgb, alpha = picture[..., :3].astype(float), picture[..., 3:].astype(float) / 255
    light = rgb.mean(2)
    h, w = light.shape
    y = np.mgrid[0:h, 0:w][0]
    face = np.clip((light - 105) / 25, 0, 1)
    side = np.clip((light - 14) / 22, 0, 1)
    rows = np.nonzero((light > 120).any(1) & (picture[..., 3] > 0).any(1))[0]
    top, bottom = rows.min(), rows.max()
    down = np.clip((y - top) / (bottom - top), 0, 1)
    steel = (np.array([226, 232, 240.0]) - down[..., None] * np.array([92, 86, 76.0])) + (light - ndimage.uniform_filter(light, 41))[..., None] * 0.5
    steel += m.brushed((h, w), 8, 1.6)[..., None]
    below = np.clip((y - bottom + 4) / 34, 0, 1)[..., None]
    amber = np.array([255, 176, 52.0]) * (1 - below) + np.array([176, 58, 10.0]) * below
    out = m.INK * 0.8 * np.ones((h, w, 3))
    out = out * (1 - side[..., None]) + amber * side[..., None]
    out = out * (1 - face[..., None]) + steel * face[..., None]
    return np.concatenate([np.clip(out, 0, 255), alpha * 255], 2)


def lettering(letters, text=NAME, width=1024, height=256, used=176):
    """The name in the game's letters, raised like the game's logo: a grey picture that logo() turns into steel."""
    word = written(letters, text)
    k = min((width - 80) // word.shape[1], (used - 30) // word.shape[0])
    face = np.repeat(np.repeat(word, k, 0), k, 1)
    h, w = face.shape
    mask = np.zeros((height, width), bool)
    y0, x0 = 8, (width - w) // 2
    mask[y0:y0 + h, x0:x0 + w] = face
    side = np.zeros_like(mask)
    for n in range(1, int(k * 0.4) + 1):
        side |= np.roll(mask, n, 0)
    side &= ~mask
    rim = ndimage.binary_dilation(mask | side, iterations=5) & ~mask & ~side
    # each letter pixel is a block of its own, a little lighter or darker, like the blocks of the game's logo
    rng = np.random.default_rng(7)
    blocks = rng.integers(-14, 15, (height // k + 2, width // k + 2))
    yy, xx = np.mgrid[0:height, 0:width]
    tone = blocks[(yy - y0) // k + 1, (xx - x0) // k + 1]
    light = np.zeros((height, width))
    light[mask] = (200 + tone)[mask]
    light[side] = (58 + tone // 3)[side]
    light[rim] = 4
    alpha = (mask | side | rim) * 255.0
    return np.dstack([light, light, light, alpha])


def written(letters, text):
    """letters: the game's small letters, 8 by 8 pixels each."""
    set_ = letters[..., 3] > 0
    rows = []
    for c in text:
        n = ord(c)
        cell = set_[n // 16 * 8:n // 16 * 8 + 7, n % 16 * 8:n % 16 * 8 + 8]
        used = cell.any(0).nonzero()[0]
        rows.append(np.pad(cell[:, :used.max() + 1], ((0, 0), (0, 1))) if len(used) else np.zeros((7, 3), bool))
    return np.concatenate(rows, 1)[:, :-1]


def edition(letters, width=512, height=64):
    word = written(letters, WORDS)
    k = 5
    big = np.repeat(np.repeat(word, k, 0), k, 1)
    mask = np.zeros((height, width), bool)
    y0, x0 = 6, (width - big.shape[1]) // 2
    mask[y0:y0 + big.shape[0], x0:x0 + big.shape[1]] = big
    depth = np.zeros_like(mask)
    for n in range(1, 4):
        depth |= np.roll(mask, n, 0)
    rim = ndimage.binary_dilation(mask | depth, iterations=4)
    out = np.zeros((height, width, 4))
    y = np.mgrid[0:height, 0:width][0]
    out[rim] = (*m.INK * 0.8, 255)
    out[depth] = (*m.AMBER * 0.88, 255)
    face = np.array([232, 236, 242.0]) - ((y - y0) * 1.6)[..., None]
    out[mask, :3], out[mask, 3] = face[mask], 255
    return out


def gear(image, cx, cy, radius, teeth, depth):
    x, y = m.grid(image)
    r, a = np.hypot(x - cx, y - cy), np.arctan2(y - cy, x - cx)
    wave = np.clip(np.cos(a * teeth) * 3.2, -1, 1) * depth / 2
    return np.maximum(r - radius - wave, radius * 0.5 - r)


def icon(front, side, top, tag, size=32):
    """A machine before a glowing gear. The textures are pictures of 64 by 64; without a tag it is the icon of the mod."""
    image = m.canvas(size, size)
    x, y = m.grid(image)
    d = m.box(image, 0, 0, size, size, cut=3)
    m.paint(image, d < 0, m.INK)
    m.paint(image, d < -0.5, m.GUN * 1.25 + m.brushed(d.shape, 2)[..., None] + (m.lit(d) * 44)[..., None])
    m.paint(image, d < -1.9, m.INK)
    far = np.hypot(x - size / 2, y - size / 2) / size
    back = np.array([92, 50, 18.0]) * np.clip(1.15 - far * 1.9, 0, 1)[..., None] + np.array([17, 21, 28.0])
    m.paint(image, d < -2.3, back)
    wheel = gear(image, size / 2, size / 2, 11.6, 12, 2.2)
    inside = d < -2.3
    m.paint(image, np.where(inside, np.exp(-np.maximum(wheel, 0) / 1.1), 0), m.AMBER, 0.5)
    m.paint(image, (wheel < 0) & inside, m.AMBER * 0.95 + ((size / 2 - y) * 4.5)[..., None])
    m.paint(image, (wheel < 0) & (wheel > -0.5) & inside, np.array([255, 224, 150.0]), 0.8)
    # the machine: three sides of a cube
    cx, cy, r = size / 2, size / 2 + 0.2, 9.2
    dx, dy = r * np.sqrt(3) / 2, r / 2
    corner = {'top': ((cx - dx, cy - dy), (dx, -dy), (dx, dy)), 'left': ((cx - dx, cy - dy), (dx, dy), (0, r)), 'right': ((cx, cy), (dx, -dy), (0, r))}
    hexagon = np.maximum(np.abs(x - cx) - dx, (np.abs(x - cx) * 0.5 + np.abs(y - cy) * np.sqrt(3) / 2) - r * np.sqrt(3) / 2)
    m.paint(image, np.clip(1 - (hexagon - 0.5) / 2.2, 0, 1), m.INK, 0.75)
    m.paint(image, hexagon < 0.6, m.INK)
    for name, texture, shade in (('top', top, 1.22), ('left', front, 1.06), ('right', side, 0.66)):
        (ox, oy), (ux, uy), (vx, vy) = corner[name]
        det = ux * vy - uy * vx
        u, v = ((x - ox) * vy - (y - oy) * vx) / det, ((y - oy) * ux - (x - ox) * uy) / det
        on = (u >= 0) & (u < 1) & (v >= 0) & (v < 1)
        n = texture.shape[0]
        colour = texture[np.clip((v * n).astype(int), 0, n - 1), np.clip((u * n).astype(int), 0, n - 1), :3].astype(float)
        m.paint(image, on, np.clip(colour * shade, 0, 255))
    for px in (3.7, size - 3.7):
        for py in (3.7, size - 3.7):
            m.rivet(image, px, py, 0.75)
    if tag is None:
        return image
    # how fine the pack is
    h, w = tag.shape
    plate = m.box(image, size - w - 5.5, size - 11.5, size - 1.2, size - 1.2, cut=1.2)
    m.paint(image, plate < 0, m.INK)
    m.paint(image, plate < -0.6, m.AMBER + ((size - 6 - y) * 7)[..., None])
    y0, x0 = int((size - 9.8) * m.SS), int((size - w - 3.4) * m.SS)
    mark = np.zeros(x.shape, bool)
    mark[y0:y0 + h * m.SS, x0:x0 + w * m.SS] = np.repeat(np.repeat(tag, m.SS, 0), m.SS, 1)
    return m.paint(image, mark, m.INK)
