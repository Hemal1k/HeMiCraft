"""
The interface of the game in gunmetal, steel and amber light.

paint(path, picture, meta) gives a picture of metal.py and, where the stretchable border changes, the new description of the texture.
Sizes and positions are those of the game; what has no drawing of its own here is enlarged smoothly.
"""
import re
import zlib

import numpy as np
from scipy import ndimage

import metal as m
import scaler
import windows

GUI = 'assets/minecraft/textures/gui/'
DARK_FACE = m.GUN * 0.62
TRACK = np.array([20, 24, 30.0])


def up(mask):
    return np.repeat(np.repeat(mask, m.SS, 0), m.SS, 1)


def smooth(picture, seed=1, kind=0):
    """The game's own drawing with smooth outlines."""
    large = scaler.enlarge(picture.astype(float), seed, kind, 0)
    large = np.repeat(np.repeat(large, m.SS // 4, 0), m.SS // 4, 1)
    image = np.zeros(large.shape)
    image[..., :3], image[..., 3] = large[..., :3], large[..., 3] / 255
    return image


def over(image, top):
    """Lays one picture over another."""
    a = top[..., 3]
    below = image[..., 3]
    total = a + below * (1 - a)
    share = np.where(total > 0, a / np.maximum(total, 1e-9), 0)[..., None]
    image[..., :3] = image[..., :3] * (1 - share) + top[..., :3] * share
    image[..., 3] = total
    return image


def keep(picture, mask):
    """The picture without everything outside the mask."""
    out = picture.astype(float).copy()
    out[~mask] = 0
    return out


def nine(width, height, border):
    return {'gui': {'scaling': {'type': 'nine_slice', 'width': width, 'height': height, 'border': border}}}


# ---- controls ----

def button(width, height, state='', colour=m.GUN, lamps=True, seed=3):
    """state: '', 'highlighted', 'disabled' or 'selected'"""
    image = m.canvas(width, height)
    x, y = m.grid(image)
    d = m.box(image, 0, 0, width, height, cut=1.6)
    off, on = state == 'disabled', state in ('highlighted', 'selected')
    face = colour * (0.58 if off else 1.14 if on else 1.0)
    slope = (0.5 - y / height) * (6 if off else 22)
    m.paint(image, d < 0, m.INK)
    metal = face + slope[..., None] + m.brushed(d.shape, seed, 0.5 if off else 1.0)[..., None]
    m.paint(image, d < -1, metal)
    m.paint(image, (d < -1) & (d >= -1.6), metal + (m.lit(d) * (16 if off else 48))[..., None])
    if on:
        m.paint(image, (d < -0.25) & (d >= -1), m.AMBER)
        m.paint(image, np.where(d < -1, np.exp((d + 1) / 1.5), 0), m.AMBER, 0.35)
    if lamps and width >= 40:
        for cx in (2.5, width - 2.5):
            lamp = m.box(image, cx - 0.4, height / 2 - 3.5, cx + 0.4, height / 2 + 3.5, 0.4)
            m.paint(image, lamp < 0.4, m.INK)
            if on:
                m.glow(image, lamp, m.AMBER, 2.0, 0.6)
            m.paint(image, lamp < 0, m.AMBER + 40 if on else m.AMBER * 0.62 if not off else m.GUN_DARK)
    return image


def field(width, height, state='', cut=0.8):
    """A dark display: text fields, tracks of sliders."""
    image = m.canvas(width, height)
    d = m.box(image, 0, 0, width, height, cut=cut)
    m.paint(image, d < 0, m.AMBER if state == 'highlighted' else m.GUN * (0.8 if state == 'disabled' else 1.5))
    m.well(image, m.box(image, 1, 1, width - 1, height - 1), TRACK if state != 'disabled' else m.GUN_DARK, 0.7, 2)
    if state == 'highlighted':
        inner = m.box(image, 1, 1, width - 1, height - 1)
        m.paint(image, np.where(inner < 0, np.exp(inner / 1.0), 0), m.AMBER, 0.22)
    return image


def handle(width, height, state=''):
    image = m.canvas(width, height)
    d = m.box(image, 0, 0, width, height, cut=1.2)
    on = state == 'highlighted'
    m.plate(image, d, m.STEEL * (0.98 if on else 0.8), 1, m.INK, 5, 40)
    if on:
        m.paint(image, (d < -0.3) & (d >= -1), m.AMBER)
    groove = m.box(image, width / 2 - 0.5, height * 0.25, width / 2 + 0.5, height * 0.75, 0.5)
    m.paint(image, groove < 0.45, m.INK, 0.75)
    return m.paint(image, groove < 0, m.AMBER + 30 if on else m.AMBER * 0.75)


def scroller(width, height, state=''):
    image = m.canvas(width, height)
    d = m.box(image, 0, 0, width, height, cut=0.9)
    m.plate(image, d, m.GUN if state == 'disabled' else m.STEEL * 0.86, 0.75, m.INK, 7, 34)
    if height < 60:
        for n in range(-1, 2):
            line = m.box(image, width * 0.3, height / 2 + n * 2 - 0.4, width * 0.7, height / 2 + n * 2 + 0.4, 0.3)
            m.paint(image, line < 0, m.INK if state == 'disabled' or n else m.AMBER * 0.9, 0.8)
    return image


def tab(width, height, selected, highlighted):
    """The tabs above lists of options: open below."""
    image = m.canvas(width, height)
    top = 0 if selected else 2
    d = m.box(image, 0, top, width, height + 12, cut=2)
    m.paint(image, d < 0, m.INK)
    face = (m.GUN * 0.9 if selected else DARK_FACE * 0.9) + m.brushed(d.shape, 9, 0.6)[..., None]
    m.paint(image, d < -1, face, 0.95)
    m.paint(image, (d < -1) & (d >= -1.6), face + (m.lit(d) * 40)[..., None])
    lamp = m.box(image, 5, top + 1.6, width - 5, top + 2.6, 0.4)
    if selected or highlighted:
        m.glow(image, np.maximum(lamp, d + 1), m.AMBER, 2.2, 0.5 if selected else 0.3)
    m.paint(image, lamp < 0, m.AMBER + 20 if selected else m.AMBER * (0.8 if highlighted else 0.4))
    return image


def checkbox(selected, state):
    image = m.canvas(20, 20)
    d = m.box(image, 1, 1, 19, 19, cut=2)
    m.plate(image, d, m.GUN, 1, m.INK, 4)
    if state == 'highlighted':
        m.paint(image, (d < -0.25) & (d >= -1), m.AMBER)
    inner = m.box(image, 4, 4, 16, 16, 1)
    m.paint(image, inner < 0.5, m.INK)
    m.well(image, inner, TRACK)
    if selected:
        lamp = m.box(image, 6, 6, 14, 14, 1)
        m.paint(image, np.where(inner < 0, np.exp(-np.maximum(lamp, 0) / 1.2), 0), m.AMBER, 0.6)
        y = m.grid(image)[1]
        m.paint(image, lamp < 0, m.AMBER + ((10 - y) * 7)[..., None])
    return image


def padlock(image, locked, off):
    x, y = m.grid(image)
    tone = m.GUN * 1.5 if off else m.STEEL
    lift = 0 if locked else -1.6
    ring = np.abs(np.hypot(x - 10, np.minimum(y - 8.2 - lift, 0)) - 2.9) - 0.75
    ring = np.maximum(ring, np.where(x > 10, y - (9.5 if locked else 7.2), y - 9.5))
    body = m.box(image, 5.4, 9, 14.6, 15.8, 1)
    shape = np.minimum(ring, body)
    m.paint(image, shape < 0.7, m.INK)
    m.paint(image, ring < 0, tone + (m.lit(ring) * 24)[..., None])
    m.paint(image, body < 0, (m.GUN * 1.3 if off else m.AMBER * 0.9 if locked else tone * 0.9) + ((12.4 - y) * 7)[..., None])
    return m.paint(image, np.minimum(m.circle(image, 10, 11.7, 1), m.box(image, 9.6, 11.7, 10.4, 14, 0.2)) < 0, m.INK)


def cross(width, height, highlighted):
    image = button(width, height, 'highlighted' if highlighted else '', lamps=False)
    x, y = m.grid(image)
    a, b = np.abs(x - width / 2), np.abs(y - height / 2)
    d = np.maximum(np.abs(a - b) / np.sqrt(2) - 0.85, np.maximum(a, b) - width * 0.25)
    m.paint(image, d < 0.6, m.INK)
    return m.paint(image, d < 0, m.AMBER + 70 if highlighted else m.STEEL + 30)


# ---- plates behind text and pictures ----

def dark_plate(width, height, opacity=1.0, accent=True, rivets=False, rim=m.GUN * 1.15):
    image = m.canvas(width, height)
    x, y = m.grid(image)
    d = m.box(image, 0, 0, width, height, cut=2)
    face = m.GUN_DARK * 0.82 + m.brushed(d.shape, 11, 0.5)[..., None]
    m.paint(image, d < 0, m.INK)
    m.paint(image, d < -1, rim + m.brushed(d.shape, 12, 0.6)[..., None] + (m.lit(d) * 34)[..., None])
    m.paint(image, d < -2.2, m.INK)
    m.paint(image, d < -2.8, face)
    if accent:
        lamp = m.box(image, 3.2, height * 0.22, 4.2, height * 0.78, 0.5)
        m.glow(image, np.where(d < -2.8, lamp, 9), m.AMBER, 2.4, 0.5)
        m.paint(image, lamp < 0, m.AMBER + 25)
    image[..., 3] *= np.where(d < -2.8, opacity, 1)
    return image


def light_plate(width, height, colour=m.STEEL, accent=True):
    image = m.canvas(width, height)
    d = m.box(image, 0, 0, width, height, cut=2)
    m.paint(image, d < 0, m.INK)
    m.paint(image, d < -1, m.GUN + (m.lit(d) * 34)[..., None])
    m.paint(image, d < -2.2, m.INK, 0.8)
    m.paint(image, d < -2.6, colour + m.brushed(d.shape, 13)[..., None])
    if accent:
        lamp = m.box(image, 3.2, height * 0.22, 4.2, height * 0.78, 0.5)
        m.paint(image, lamp < 0.4, m.INK, 0.7)
        m.paint(image, lamp < 0, m.AMBER)
    return image


def cell(width, height, colour, edge=None, opacity=1.0):
    """A small field that can be chosen: recipes, patterns, enchantments."""
    image = m.canvas(width, height)
    y = m.grid(image)[1]
    d = m.box(image, 0, 0, width, height, cut=0.9)
    face = np.asarray(colour, float) + m.brushed(d.shape, 14, 0.7)[..., None] + ((0.5 - y / height) * 14)[..., None]
    m.paint(image, d < 0, m.INK if edge is None else edge)
    m.paint(image, d < -0.75, face)
    m.paint(image, (d < -0.75) & (d >= -1.4), face + (m.lit(d) * 38)[..., None])
    image[..., 3] *= opacity
    return image


def tooltip(frame):
    """Two layers: the dark glass and its frame."""
    size = 100
    image = m.canvas(size, size)
    d = m.box(image, 8, 8, size - 8, size - 8, cut=1.6)
    if not frame:
        m.paint(image, d < 0, np.array([15, 18, 24.0]), 0.95)
        return image
    m.paint(image, np.abs(d + 0.5) < 0.5, m.GUN * 1.75)
    x, y = m.grid(image)
    near = np.maximum(np.minimum(x - 8, size - 8 - x), 0) + np.maximum(np.minimum(y - 8, size - 8 - y), 0)
    m.paint(image, (np.abs(d + 0.5) < 0.5) & (near < 4.5), m.AMBER)
    return image


# ---- the display during the game ----

def hotbar(slots=9, width=182, height=22, start=1):
    image = m.canvas(width, height)
    d = m.box(image, 0, 0, width, height, cut=2)
    m.paint(image, d < 0, m.INK)
    metal = m.GUN + m.brushed(d.shape, 15)[..., None]
    m.paint(image, d < -0.75, metal + (np.where(d > -1.5, m.lit(d), 0) * 42)[..., None])
    for n in range(slots):
        x0 = start + 1.5 + n * 20
        hole = m.box(image, x0, 2.5, x0 + 17, 19.5, cut=1)
        m.paint(image, hole < 0.4, m.INK)
        m.well(image, hole, np.array([33, 38, 46.0]), 0.7, 3)
        image[..., 3] = np.where(hole < 0, 0.8, image[..., 3])
    return image


def offhand(right):
    image = m.canvas(29, 24)
    part = hotbar(1, 22, 22, 1)
    x = 7 if right else 0
    image[m.SS:m.SS * 23, x * m.SS:(x + 22) * m.SS] = part
    return image


def selection(width=24, height=23, colour=m.AMBER):
    image = m.canvas(width, height)
    outer = m.box(image, 0, 0, width, 24, cut=2.4)
    inner = m.box(image, 3.2, 3.2, width - 3.2, 20.8, cut=1)
    ring = np.maximum(outer, -inner)
    m.paint(image, ring < 0, m.INK)
    core = np.maximum(outer + 0.8, 0.7 - inner)
    m.paint(image, core < 0, colour + (m.lit(outer) * 42)[..., None])
    x, y = m.grid(image)
    m.paint(image, (core < 0) & (np.minimum(np.abs(x - width / 2), np.abs(y - 12)) < 2.2), m.STEEL + 20)
    m.paint(image, np.where(inner < 0, np.exp(inner / 1.1), 0), colour, 0.3)
    return image


def bar(width, height, colour, filled, parts=0):
    image = m.canvas(width, height)
    x, y = m.grid(image)
    d = m.box(image, 0, 0, width, height, 1)
    m.paint(image, d < 0, m.INK)
    inner = m.box(image, 0.9, 0.9, width - 0.9, height - 0.9, 0.5)
    if filled:
        tone = np.asarray(colour, float) * (1.18 - 0.5 * y / height)[..., None] + np.where((y > 1) & (y < 1.8), 46, 0)[..., None]
        m.paint(image, inner < 0, tone)
    else:
        m.paint(image, inner < 0, np.asarray(colour, float) * 0.2 + TRACK * 0.7 + (y * 2)[..., None])
    if parts:
        step = width / parts
        m.paint(image, (d < 0) & (np.abs((x + step / 2) % step - step / 2) < 0.4), m.INK, 0.85)
    return image


def notches(width, height, parts, filled):
    image = m.canvas(width, height)
    x, y = m.grid(image)
    step = width / parts
    near = np.abs((x + step / 2) % step - step / 2)
    inside = (x > step / 2) & (x < width - step / 2)
    return m.paint(image, inside & (near < 0.5), m.INK, 0.9)


# ---- what the game puts on a piece of its panel ----

def on_panel(picture, seed):
    """Arrows, flames and crosses: the panel around them becomes transparent."""
    grey = np.ptp(picture[..., :3].astype(int), axis=2) == 0
    drop = grey & np.isin(picture[..., 0], (198, 139))
    return keep(picture, ~drop & (picture[..., 3] > 0))


def lit_arrow(picture, colour=m.AMBER):
    """The part of an arrow that shows the progress."""
    cut = on_panel(picture, 1)[..., 3] > 0
    image = m.canvas(picture.shape[1], picture.shape[0])
    d = m.of_mask(up(cut), 0.42)
    y = m.grid(image)[1]
    m.paint(image, d < 0, colour * 0.62)
    m.paint(image, d < -0.5, colour + ((picture.shape[0] / 2 - y) * 5)[..., None])
    return image


def icon_on(base, picture, plain, seed, limit=70):
    """Moves the picture of one of the game's buttons to one of ours."""
    far = np.abs(picture[..., :3].astype(int) - plain[..., :3].astype(int)).max(2) > limit
    far[:2], far[-2:], far[:, :2], far[:, -2:] = False, False, False, False
    far |= ndimage.binary_dilation(far) & (picture[..., :3].max(2) < 45)
    return over(base, smooth(keep(picture, far), seed))


def pointer(picture, on):
    """Arrows to turn pages, join worlds and order lists."""
    shape = picture[..., 3] > 0
    image = m.canvas(picture.shape[1], picture.shape[0])
    d = m.of_mask(up(shape), 1.1 if picture.shape[0] > 20 and shape.sum() > 100 else 0.7)
    tone = m.AMBER * 0.96 if on else m.STEEL * 0.94
    m.paint(image, d < 0, m.INK)
    m.paint(image, d < -0.9, tone + m.brushed(d.shape, 17)[..., None])
    return m.paint(image, (d < -0.9) & (d >= -1.7), tone + (m.lit(d) * 60)[..., None])


# ---- tabs of the windows ----

def side_tab(picture, side, selected, seed):
    """A tab of a window; side says where it continues."""
    h, w, _ = picture.shape
    grow = 14
    shape = ndimage.binary_opening(picture[..., 3] > 0, np.ones((3, 3)))
    padded = np.pad(shape, grow)
    if side == 'down':
        padded[grow + h:, grow:grow + w] = shape[-4]
    elif side == 'up':
        padded[:grow, grow:grow + w] = shape[3]
    elif side == 'right':
        padded[grow:grow + h, grow + w:] = shape[:, -4:-3]
    else:
        padded[grow:grow + h, :grow] = shape[:, 3:4]
    d = m.of_mask(up(padded), 0.5)
    image = np.zeros(d.shape + (4,))
    face = (m.STEEL if selected else m.GUN * 1.62) + m.brushed(d.shape, seed)[..., None]
    m.paint(image, d < 0, m.INK)
    m.paint(image, d < -1, m.GUN + (m.lit(d) * 40)[..., None])
    m.paint(image, d < -2.75, m.INK, 0.75)
    m.paint(image, d < -3.25, face)
    g = grow * m.SS
    image = image[g:g + h * m.SS, g:g + w * m.SS].copy()
    return image


def window_hole(picture, seed):
    """The window of the advancements: a frame around a hole."""
    return windows.restyle(picture, seed)


# ---- menus ----

def menu_tile(kind):
    """Plates of dark metal behind the menus; the tile is 32 by 32 pixels of the interface."""
    size, opacity = 32, {'menu': 0.9, 'inworld': 0.66, 'list': 0.55, 'inworld_list': 0.5, 'header': 0.8}[kind]
    image = m.canvas(size, size)
    x, y = m.grid(image)
    base = {'menu': 24, 'inworld': 20, 'list': 8, 'inworld_list': 8, 'header': 10}[kind]
    tone = np.array([base, base * 1.14, base * 1.4])
    m.paint(image, np.ones(x.shape), tone + m.brushed(x.shape, 21, 0.5)[..., None])
    if kind in ('menu', 'inworld'):
        seam = np.minimum(np.minimum(x, size - x), np.minimum(y, size - y))
        m.paint(image, seam < 0.5, m.INK * 0.5, 0.9)
        m.paint(image, (seam >= 0.5) & (seam < 1) & ((x < 2) | (y < 2)), tone + 22, 0.7)
        for cx in (4, size - 4):
            for cy in (4, size - 4):
                m.rivet(image, cx, cy, 0.9, m.GUN * 0.6)
    image[..., 3] = opacity
    return image


def separator(top):
    image = m.canvas(32, 2)
    y = m.grid(image)[1]
    amber = (y >= 1) if top else (y < 1)
    m.paint(image, ~amber, m.INK)
    m.paint(image, amber, m.AMBER * 0.85)
    return image


# ---- which texture is drawn how ----

BARS = {'pink': (236, 84, 184), 'blue': (64, 178, 240), 'red': (240, 70, 46), 'green': (94, 214, 70), 'yellow': (246, 208, 60),
        'purple': (150, 84, 236), 'white': (226, 230, 236)}


def state_of(name):
    return next((s for s in ('highlighted', 'disabled', 'selected') if name.endswith(s)), '')


def paint(path, picture, meta):
    """Returns (picture, description or None to keep the game's)."""
    name = path.removeprefix(GUI).removesuffix('.png')
    seed = zlib.crc32(name.encode()) % 100000
    h, w, _ = picture.shape
    short = name.removeprefix('sprites/')
    last = short.rsplit('/', 1)[-1]
    state = state_of(last)

    if name.startswith('container/') or name in ('recipe_book', 'advancements/window'):
        return windows.restyle(picture, seed), None
    if re.fullmatch(r'(widget/(realms_)?|friends/)button(_disabled|_highlighted)?', short):
        colour = m.GUN * np.array([1.0, 0.9, 1.25]) if 'realms' in short else m.GUN
        return button(w, h, state, colour), nine(w, h, {'left': 7, 'right': 7, 'top': 4, 'bottom': 4})
    if re.match(r'widget/text_field|container/anvil/text_field|widget/slider(_highlighted)?$|widget/preedit', short):
        return field(w, h, state if 'slider' not in short else '', 0 if short.startswith('container') else 0.8), nine(w, h, 2) if meta else None
    if short.startswith('widget/slider_handle'):
        return handle(w, h, state), None
    if short == 'widget/scroller_background':
        return field(w, h), None
    if last.startswith('scroller'):
        return scroller(w, h, state), nine(w, h, {'left': 1, 'right': 1, 'top': 3, 'bottom': 3}) if meta else None
    if re.match(r'widget/tab', short):
        return tab(w, h, 'selected' in last, 'highlighted' in last), nine(w, h, {'left': 6, 'right': 6, 'top': 5, 'bottom': 0})
    if short.startswith('widget/checkbox'):
        return checkbox('selected' in last, state), None
    if re.match(r'widget/(un)?locked_button', short):
        return padlock(button(w, h, state, lamps=False), last.startswith('locked'), state == 'disabled'), None
    if short.startswith('widget/cross_button'):
        return cross(w, h, state), None
    if short == 'hud/locator_bar_background':
        return bar(w, h, (70, 84, 100), False), None
    if re.match(r'social_interactions/(un)?mute_button|social_interactions/report_button|dialog/warning_button', short):
        base = button(w, h, state, lamps=False)
        grey = np.ptp(picture[..., :3].astype(int), axis=2) < 14
        tone = np.median(picture[4:-4, 3:5, 0])
        mask = ~(grey & (np.abs(picture[..., 0].astype(int) - tone) < 34))
        mask[:3], mask[-3:], mask[:, :3], mask[:, -3:] = False, False, False, False
        return over(base, smooth(keep(picture, mask), seed)), None

    if short == 'tooltip/background' or short == 'tooltip/frame':
        return tooltip('frame' in short), None
    if short == 'hud/hotbar':
        return hotbar(), None
    if short.startswith('hud/hotbar_offhand'):
        return offhand(last.endswith('right')), None
    if short == 'hud/hotbar_selection':
        return selection(), None
    if re.search(r'effect_background', short):
        image = dark_plate(w, h, 0.85, False, rim=np.array([60, 168, 170.0]) if 'ambient' in short else m.GUN * 1.15)
        return image, None
    if short.startswith('boss_bar/notched'):
        return notches(w, h, int(last.split('_')[1]), 'progress' in last), None
    if short.startswith('boss_bar/'):
        return bar(w, h, BARS[last.split('_')[0]], 'progress' in last), None
    if short.startswith('hud/experience_bar'):
        return bar(w, h, (134, 226, 60), 'progress' in last, 18), None
    if short.startswith('hud/jump_bar'):
        return bar(w, h, (90, 150, 250) if 'cooldown' not in last else (200, 90, 80), 'background' not in last, 18), None
    if short.startswith('container/villager/experience_bar'):
        return bar(w, h, (134, 226, 60) if 'current' in last else (226, 230, 236), 'background' not in last), None

    if short.startswith('toast/') and w == 160 or short == 'friends/toast_background':
        light = picture[h // 2, w // 2, :3].mean() > 120
        image = light_plate(w, h) if light else dark_plate(w, h, rivets=True)
        if last == 'system':
            image = dark_plate(w, h, accent=False)
            mark = np.minimum(m.box(image, 8, 8.5, 10.4, 18, 0.5), m.box(image, 8, 19.5, 10.4, 22, 0.5))
            m.glow(image, mark, m.AMBER, 2.4, 0.5)
            m.paint(image, mark < 0, m.AMBER + 25)
        return image, nine(w, h, {'left': 17, 'top': 30, 'right': 5, 'bottom': 5}) if last == 'system' else nine(w, h, 5) if meta else None
    if re.fullmatch(r'(popup|social_interactions|friends)/background(_dark)?', short):
        return dark_plate(w, h, accent=False), None
    if short == 'recipe_book/overlay_recipe':
        return light_plate(w, h, accent=False), None

    if short.startswith('container/slot/'):  # what belongs into an empty slot
        image = smooth(picture, seed)
        image[..., :3] = m.STEEL * 0.86
        image[..., 3] *= 0.75
        return image, None
    if re.fullmatch(r'container/slot', short) or short in ('container/horse/chest_slots', 'statistics/header'):
        image = m.canvas(w, h)
        for cx in range(0, w, 18):
            for cy in range(0, h, 18):
                m.paint(image, m.box(image, cx, cy, cx + 18, cy + 18) < 0, m.STEEL + 24)
                m.paint(image, m.box(image, cx, cy, cx + 17, cy + 17) < 0, m.GUN_DARK)
                m.well(image, m.box(image, cx + 1, cy + 1, cx + 17, cy + 17))
        return image, None
    if re.match(r'(recipe_book/page|server_list/(join|move)|transferable_list|world_list/join|spectator/scroll|statistics/sort)', short):
        return pointer(picture, state), None
    if short == 'container/crafter/disabled_slot':
        return cell(w, h, m.STEEL * 0.92), None
    if '/slot_highlight_' in short:
        image = m.canvas(w, h)
        d = m.box(image, 4, 4, w - 4, h - 4)
        if 'back' in short:
            return m.paint(image, d < 0, m.AMBER * 0.7 + 60, 0.3), None
        m.paint(image, np.where(d < 0, np.exp(d / 1.4), 0), m.AMBER, 0.35)
        return m.paint(image, np.abs(d + 0.4) < 0.4, m.AMBER + 30), None

    if re.search(r'(furnace|smoker)/burn_progress', short):
        return lit_arrow(picture), None
    if short == 'container/brewing_stand/brew_progress':
        return lit_arrow(picture, m.CYAN), None
    if re.search(r'lit_progress|brewing_stand/bubbles|container/.*/error$|out_of_stock$', short):
        return smooth(on_panel(picture, seed), seed), None

    if re.match(r'container/enchanting_table/enchantment_slot', short):
        colour = {'': m.STEEL * np.array([0.93, 0.93, 0.9]), 'disabled': m.GUN * 0.75, 'highlighted': np.array([70, 104, 142.0])}[state]
        return cell(w, h, colour, m.AMBER if state == 'highlighted' else None), None
    if re.match(r'container/(stonecutter/recipe|loom/pattern)', short):
        colour = {'': m.STEEL * 0.8, 'selected': m.GUN * 0.85, 'highlighted': m.STEEL}[state]
        return cell(w, h, colour, m.AMBER if state else None), None
    if short.startswith('container/beacon/button'):
        return button(w, h, state, lamps=False), None
    if short.startswith('recipe_book/slot_'):
        colour = m.WELL if 'uncraftable' not in last else np.array([122, 74, 74.0])
        image = cell(w, h, colour)
        if 'many' in last:
            for k in (0, 1):
                m.paint(image, m.box(image, w - 4 - k, h - 6 + k * 2, w - 2.2, h - 5.2 + k * 2) < 0, m.AMBER)
        return image, None
    if re.match(r'recipe_book/(crafting|furnace)_overlay', short):
        colour = m.WELL if 'disabled' not in last else np.array([122, 74, 74.0])
        image = cell(w, h, colour * (1.25 if 'highlighted' in last else 1), m.AMBER if 'highlighted' in last else None)
        if 'crafting' in last:
            for a in (2, 9, 16):
                for b in (2, 9, 16):
                    m.well(image, m.box(image, a + 0.5, b + 0.5, a + 6, b + 6), colour * 0.72)
        return image, None
    if re.match(r'recipe_book/(furnace_)?filter', short):
        base = button(w, h, 'highlighted' if 'highlighted' in last else '', np.array([46, 104, 70.0]) if 'enabled' in last else m.GUN, lamps=False)
        back = [picture[2, w // 2, :3].astype(int), picture[h - 3, w // 2, :3].astype(int)]
        mask = np.min([np.abs(picture[..., :3].astype(int) - b).max(2) for b in back], axis=0) > 12
        mask[:2], mask[-2:], mask[:, :2], mask[:, -2:] = False, False, False, False
        return over(base, smooth(keep(picture, mask), seed)), None
    if short.startswith('recipe_book/button'):
        base = button(w, h, state, lamps=False)
        hue = np.ptp(picture[..., :3].astype(int), axis=2) > 30
        hue[:2], hue[-2:], hue[:, :2], hue[:, -2:] = False, False, False, False
        mask = ndimage.binary_fill_holes(ndimage.binary_dilation(hue & (picture[..., 1] >= picture[..., 2]), np.ones((3, 3))))
        mask &= (picture[..., :3] != picture[3, 3, :3]).any(2)
        mask[:2], mask[-2:], mask[:, :2], mask[:, -2:] = False, False, False, False
        return over(base, smooth(keep(picture, mask), seed)), None
    if short.startswith('recipe_book/tab'):
        return side_tab(picture, 'right', 'selected' in last, seed), None
    if short.startswith('container/creative_inventory/tab'):
        return side_tab(picture, 'down' if 'top' in last else 'up', '_selected' in last, seed), None
    if short.startswith('advancements/tab'):
        return side_tab(picture, {'above': 'down', 'below': 'up', 'left': 'right', 'right': 'left'}[last.split('_')[1]], 'selected' in last, seed), None
    if re.match(r'advancements/(box|title_box)', short):
        tone = {'box_obtained': m.AMBER * 0.72, 'box_unobtained': m.GUN * 1.05, 'title_box': m.GUN_DARK * 0.8}[last]
        image = cell(w, h, tone)
        return image, None
    if re.match(r'advancements/\w+_frame', short):
        shape = m.of_mask(up(picture[..., 3] > 0), 0.5)
        image = m.canvas(w, h)
        done = 'unobtained' not in last
        tone = (m.AMBER * 0.86 if done else m.GUN * 1.5) + m.brushed(shape.shape, seed)[..., None]
        m.paint(image, shape < 0, m.INK)
        m.paint(image, shape < -1, tone + (np.where(shape > -2, m.lit(shape), 0) * 46)[..., None])
        m.paint(image, shape < -3, m.INK, 0.8)
        return m.paint(image, shape < -3.5, (m.AMBER * 0.5 if done else m.GUN) + m.brushed(shape.shape, seed)[..., None]), None
    if short.startswith('gamemode_switcher/'):
        return selection(w, h) if last == 'selection' else cell(w, h, m.GUN_DARK, opacity=0.9), None

    if name in ('menu_background', 'inworld_menu_background', 'menu_list_background', 'inworld_menu_list_background', 'tab_header_background'):
        return menu_tile({'menu_background': 'menu', 'inworld_menu_background': 'inworld', 'menu_list_background': 'list',
                          'inworld_menu_list_background': 'inworld_list', 'tab_header_background': 'header'}[name]), None
    if name.endswith('_separator'):
        return separator('header' in name), None
    return smooth(picture, seed), None

