"""Turns the windows of the game (chests, furnaces, the inventory, ...) into steel. Their layout stays as it is."""
import numpy as np
from scipy import ndimage

import metal as m
import scaler

PANEL, SLOT, DARK, WHITE, SHADE, BLACK, GLASS = (198, 139, 55, 255, 85, 0, 33)

SAME = {56: DARK, 173: SLOT, 115: SLOT}  # the crafter's slots
# lists and text fields have colours of their own: they become dark displays
DISPLAY = [(81, 73, 58), (107, 97, 76), (33, 29, 23), (160, 145, 114), (84, 76, 59), (224, 202, 159), (255, 0, 0)]


def restyle(picture, seed=1):
    """picture: RGBA 0 to 255 in the game's size. Returns a picture of metal.py."""
    picture = picture.astype(float)
    height, width, _ = picture.shape
    alpha = picture[..., 3] > 0
    grey = np.where((np.ptp(picture[..., :3], axis=2) == 0) & alpha, picture[..., 0], -1)
    for old, new in SAME.items():
        grey[grey == old] = new
    for colour in DISPLAY:
        grey[(picture[..., :3] == colour).all(2) & alpha] = GLASS
    up = lambda mask: np.repeat(np.repeat(mask, m.SS, 0), m.SS, 1)
    image = m.canvas(width, height)
    # everything that has no material of its own: pictures, coloured fields
    smooth = scaler.enlarge(picture, seed, 1, 0)
    smooth = np.repeat(np.repeat(smooth, m.SS // 4, 0), m.SS // 4, 1)
    image[..., :3], image[..., 3] = smooth[..., :3], smooth[..., 3] / 255
    labels, count = ndimage.label(picture[..., 3] == 255)
    for n, where in enumerate(ndimage.find_objects(labels), 1):
        h, w = where[0].stop - where[0].start, where[1].stop - where[1].start
        shape = labels == n
        if (grey[shape] == PANEL).sum() < 120 or h < 20 or w < 20:
            continue
        window(image, grey, shape, up, where, seed)
    return image


def window(image, grey, shape, up, where, seed):
    whole = ndimage.binary_fill_holes(shape)
    d = m.of_mask(up(whole), 0.5)
    inner = ndimage.distance_transform_cdt(np.pad(whole, 1), 'chessboard')[1:-1, 1:-1]
    rim = shape & (inner <= 3)
    leftover = shape & (inner <= 5) & np.isin(grey, (WHITE, SHADE)) & ~ndimage.binary_dilation(grey == SLOT, np.ones((3, 3)))
    panel = shape & ((grey == PANEL) | rim | leftover)
    face = m.STEEL + m.brushed(d.shape, seed)[..., None]
    m.paint(image, up(panel), face)
    # wells, with the bevel the game draws around them
    floor = shape & (grey == SLOT) & ~rim
    near = ndimage.binary_dilation(floor | shape & (grey == GLASS), np.ones((3, 3)))
    edge_dark, edge_light = shape & (grey == DARK) & ~rim, shape & (grey == WHITE) & ~rim & ~leftover & near
    m.paint(image, up(edge_light), m.STEEL + 24)
    m.paint(image, up(edge_dark), m.GUN_DARK)
    bevelled = ndimage.binary_dilation(edge_dark, np.ones((3, 3)))
    labels, count = ndimage.label(floor)
    framed = np.isin(labels, np.unique(labels[floor & bevelled])) & floor
    if framed.any():
        m.paint(image, up(framed | edge_dark & near), m.GUN_DARK)
        m.well(image, m.of_mask(up(framed)))
    engraved = floor & ~framed  # arrows and symbols cut into the panel
    if engraved.any():
        cut = m.of_mask(up(engraved), 0.42)
        m.paint(image, up(ndimage.binary_dilation(engraved)) & (cut >= 0), face)
        m.paint(image, (cut >= 0) & (np.roll(cut, (-4, -2), (0, 1)) < 0), m.STEEL + 34)
        m.well(image, cut, m.WELL + 18, 0.5, 1.4)
    for tone, colour in ((BLACK, (13, 17, 23)), (GLASS, (30, 35, 43))):
        glass = shape & (grey == tone) & ~rim
        glass = ndimage.binary_opening(glass, np.ones((6, 6)))
        if glass.any():
            x, y = m.grid(image)
            lines = ((x % 8 < 0.25) | (y % 8 < 0.25)) * 7.0
            m.well(image, m.of_mask(up(glass)), np.array(colour) + lines[..., None] * np.array([0.6, 0.9, 1.3]), 0.6, 4)
    hole = whole & ~shape
    if hole.any():
        edge = m.of_mask(up(hole))
        m.paint(image, (edge >= 0) & (edge < 1), m.INK)
        m.paint(image, (edge >= 1) & (edge < 1.5) & up(shape), m.STEEL + 34)
    frame(image, d, where, seed)


def frame(image, d, where, seed):
    metal = m.GUN + m.brushed(d.shape, seed + 1, 0.8)[..., None]
    m.paint(image, (d < 0) & (d >= -3), metal + (m.lit(d) * 12)[..., None])
    m.paint(image, (d < -1) & (d >= -1.5), metal + (m.lit(d) * 46)[..., None] + 8)
    m.paint(image, (d < 0) & (d >= -1), m.INK)
    m.paint(image, (d < -2.75) & (d >= -3.25), m.INK, 0.75)
    m.paint(image, (d < -3.25) & (d >= -3.75), m.STEEL + 40, 0.55)
    y0, y1, x0, x1 = where[0].start, where[0].stop, where[1].start, where[1].stop
    if x1 - x0 > 60 and y1 - y0 > 60:
        for cx in (x0 + 5.4, x1 - 5.4):
            for cy in (y0 + 5.4, y1 - 5.4):
                m.rivet(image, cx, cy)
        # a strip of light in the upper edge
        x, y = m.grid(image)
        middle, half = (x0 + x1) / 2, min(26, (x1 - x0) / 6)
        bar = m.box(image, middle - half, y0 + 1.5, middle + half, y0 + 2.5, 0.5)
        m.paint(image, (m.box(image, middle - half - 0.5, y0 + 1.1, middle + half + 0.5, y0 + 2.9, 0.9) < 0), m.INK)
        m.paint(image, bar < 0, m.AMBER)
        m.paint(image, (bar < 0) & (y < y0 + 1.9), m.AMBER + 60, 0.5)
