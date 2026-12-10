"""
The letters of the game as smooth strokes: pixels that touch are joined by lines as wide as a pixel. Every letter keeps its width.
"""
import numpy as np

import metal as m

# size of a letter and the rows that stay as they are (frames and shades, which have to meet)
FONTS = {'ascii': (8, 8, range(11, 14)), 'accented': (9, 12, ()), 'nonlatin_european': (8, 8, ()), 'ascii_sga': (8, 8, ()), 'asciillager': (8, 8, ())}


def letter(shape):
    """shape: which pixels are set. Returns the samples inside the strokes."""
    h, w = shape.shape
    y, x = np.mgrid[0:h * m.SS, 0:w * m.SS]
    x, y = (x + 0.5) / m.SS, (y + 0.5) / m.SS
    inside = np.zeros(x.shape, bool)
    lit = lambda a, b: 0 <= a < h and 0 <= b < w and shape[a, b]
    for a, b in zip(*np.nonzero(shape)):
        cy, cx = a + 0.5, b + 0.5
        slanted = False
        for da, db in ((1, 1), (1, -1), (-1, 1), (-1, -1)):
            if lit(a + da, b + db) and not lit(a + da, b) and not lit(a, b + db):
                slanted = True
                if da == 1:
                    t = np.clip(((x - cx) * db + (y - cy)) / 2, 0, 1)
                    inside |= np.hypot(x - cx - t * db, y - cy - t) < 0.47
        if slanted:
            inside |= np.hypot(x - cx, y - cy) < 0.5
            for da, db in ((0, 1), (0, -1), (1, 0), (-1, 0)):
                if lit(a + da, b + db):
                    along, across = ((x - cx) * db, y - cy) if db else ((y - cy) * da, x - cx)
                    inside |= (along >= 0) & (along <= 0.5) & (np.abs(across) < 0.5)
        else:
            inside |= np.maximum(np.abs(x - cx), np.abs(y - cy)) < 0.5
    return inside


def paint(name, picture):
    cw, ch, plain = FONTS[name]
    set_ = picture[..., 3] > 0
    out = m.canvas(picture.shape[1], picture.shape[0])
    out[..., :3] = 255
    for row in range(picture.shape[0] // ch):
        for column in range(picture.shape[1] // cw):
            y, x = row * ch, column * cw
            part = set_[y:y + ch, x:x + cw]
            if part.any():
                drawn = letter(part) if row not in plain else np.repeat(np.repeat(part, m.SS, 0), m.SS, 1)
                out[y * m.SS:(y + ch) * m.SS, x * m.SS:(x + cw) * m.SS, 3] = drawn
    return out


def widths(alpha, cw, ch, factor):
    """How far each letter moves the next one, as the game counts it."""
    rows, columns = alpha.shape[0] // (ch * factor), alpha.shape[1] // (cw * factor)
    found = []
    for r in range(rows):
        for c in range(columns):
            used = alpha[r * ch * factor:(r + 1) * ch * factor, c * cw * factor:(c + 1) * cw * factor].any(0).nonzero()[0]
            found.append(int(0.5 + (used.max() + 1 if len(used) else 0) / factor) + 1)
    return found
