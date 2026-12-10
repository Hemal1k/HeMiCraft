"""Enlarges pixel art: a 16 x 16 texture becomes 32 x 32 or 64 x 64 with smooth outlines and finer grain."""
import numpy as np

WEIGHTS = np.array([0.45, 0.75, 0.35, 1.4])  # red, green, blue, alpha: how much a difference is seen
PAD = 3


def shifted(p, dy, dx):
    return p[PAD + dy:p.shape[0] - PAD + dy, PAD + dx:p.shape[1] - PAD + dx]


def distance(a, b):
    return np.sqrt((((a - b) * WEIGHTS) ** 2).sum(-1))


def padded(image, wrap):
    return np.pad(image, ((PAD, PAD), (PAD, PAD), (0, 0)), mode='wrap' if wrap else 'edge')


def corners(image, wrap, built):
    """Where an outline cuts the lower right corner of a pixel: its slope class (0 none, 1 diagonal, 2 flat, 3 steep, 4 both) and colour."""
    p = padded(image, wrap)
    at = lambda dy, dx: shifted(p, dy, dx)
    e, b, c, d, f, g, h, i = (at(*o) for o in ((0, 0), (-1, 0), (-1, 1), (0, -1), (0, 1), (1, -1), (1, 0), (1, 1)))
    f4, i4, h5, i5 = at(0, 2), at(1, 2), at(2, 0), at(2, 1)
    across = distance(e, c) + distance(e, g) + distance(i, f4) + distance(i, h5) + 4 * distance(h, f)
    along = distance(h, d) + distance(h, i5) + distance(f, i4) + distance(f, b) + 4 * distance(e, i)
    near = lambda x, y: distance(x, y) < 11
    edge = (across < along) & ~near(e, f) & ~near(e, h)
    edge &= (~near(f, b) & ~near(f, c)) | (~near(h, d) & ~near(h, g)) | (near(e, i) & ((~near(f, f4) & ~near(f, i4)) | (~near(h, h5) & ~near(h, i5)))) | near(e, g) | near(e, c)
    flat = edge & (2 * distance(f, g) <= distance(h, c)) & ~near(e, g) & ~near(d, g)
    steep = edge & (distance(f, g) >= 2 * distance(h, c)) & ~near(e, c) & ~near(b, c)
    kind = np.where(edge, 1, 0) + np.where(flat, 1, 0) + np.where(steep, 2, 0)
    if built == 2:  # bricks and planks: straight joints only
        kind = np.where(edge, 5, 0)
    elif built:  # machines, frames: right angles stay, only stairs of pixels become slanted lines
        up = distance(e, c) < distance(e, f) * 0.45
        down = distance(e, g) < distance(e, h) * 0.45
        kind = np.where(edge, np.where(up & down, kind, np.where(up | down, 1, 5)), 0)
    color = np.where((distance(e, f) <= distance(e, h))[..., None], f, h)
    return kind, color


# which of the 4 x 4 parts of a pixel lie beyond the outline, per slope class
MASKS = np.zeros((6, 4, 4), bool)
MASKS[1][[3, 3, 2], [3, 2, 3]] = True
MASKS[2][[3, 3, 3, 3, 2, 2], [0, 1, 2, 3, 2, 3]] = True
MASKS[3] = MASKS[2].T
MASKS[4] = MASKS[2] | MASKS[3]
MASKS[5][3, 3] = True


def outlines(image, wrap, built=False):
    """4 x larger; every part keeps one of the original colours."""
    h, w, _ = image.shape
    out = np.repeat(np.repeat(image, 4, 0), 4, 1)
    for turn in range(4):
        kind, color = corners(np.rot90(image, turn), wrap, built)
        mask = MASKS[kind].transpose(0, 2, 1, 3).reshape(kind.shape[0] * 4, kind.shape[1] * 4)
        paint = np.repeat(np.repeat(color, 4, 0), 4, 1)
        view = np.rot90(out, turn)
        view[mask] = paint[mask]
    return out


def noise(height, width, cells_y, cells_x, rng):
    """Smooth noise from -1 to 1 that repeats at the edges."""
    cells_y, cells_x = max(1, min(height, cells_y)), max(1, min(width, cells_x))
    grid = rng.uniform(-1, 1, (cells_y, cells_x))
    ys, xs = np.arange(height) * cells_y / height, np.arange(width) * cells_x / width
    y0, x0 = ys.astype(int), xs.astype(int)
    fy, fx = (ys - y0)[:, None], (xs - x0)[None, :]
    y1, x1 = (y0 + 1) % cells_y, (x0 + 1) % cells_x
    top = grid[y0][:, x0] * (1 - fx) + grid[y0][:, x1] * fx
    return top * (1 - fy) + (grid[y1][:, x0] * (1 - fx) + grid[y1][:, x1] * fx) * fy


def smooth(image, scale, wrap):
    """Plain linear enlargement."""
    h, w, _ = image.shape
    p = padded(image, wrap)
    ys, xs = (np.arange(h * scale) + 0.5) / scale - 0.5 + PAD, (np.arange(w * scale) + 0.5) / scale - 0.5 + PAD
    y0, x0 = np.floor(ys).astype(int), np.floor(xs).astype(int)
    fy, fx = (ys - y0)[:, None, None], (xs - x0)[None, :, None]
    top = p[y0][:, x0] * (1 - fx) + p[y0][:, x0 + 1] * fx
    return top * (1 - fy) + (p[y0 + 1][:, x0] * (1 - fx) + p[y0 + 1][:, x0 + 1] * fx) * fy


def light(image):
    return image[..., :3] @ np.array([0.3, 0.59, 0.11])


def filled(image):
    """Invisible pixels take the colour of their neighbours, so outlines are not cut where a texture ends."""
    image = image.copy()
    known = image[..., 3] > 0
    for _ in range(max(image.shape)):
        if known.all() or not known.any():
            break
        total, count = np.zeros_like(image), np.zeros(known.shape)
        for shift, axis in ((1, 0), (-1, 0), (1, 1), (-1, 1)):
            total += np.roll(image * known[..., None], shift, axis)
            count += np.roll(known, shift, axis)
        new = ~known & (count > 0)
        image[new] = total[new] / count[new][:, None]
        known |= new
    return image


def enlarge(image, seed, built=0, grain=1.0):
    """4 x larger, with grain that follows the direction of the texture and a thin light from above on every raised part."""
    opaque = bool((image[..., 3] == 255).all())
    h, w, _ = image.shape
    out = outlines(image if opaque or not built else filled(image), opaque, built)
    if built:
        out[..., 3] = np.repeat(np.repeat(image[..., 3], 4, 0), 4, 1)  # edges of models stay where they are
    alpha = out[..., 3].copy()
    solid = image[..., 3] > 0
    if not solid.any():
        return out
    if grain == 0:
        return out
    if opaque and not built:
        out = out * 0.72 + smooth(image, 4, True) * 0.28
    tone = light(image)
    dx = np.abs(tone - np.roll(tone, -1, 1))[solid].mean() + 1
    dy = np.abs(tone - np.roll(tone, -1, 0))[solid].mean() + 1
    stretch = np.clip(dy / dx, 0.3, 3.4)  # above 1: fibres run sideways
    rng = np.random.default_rng(seed)
    H, W = h * 4, w * 4
    fine = noise(H, W, int(H * min(1, stretch ** 0.8)), int(W * min(1, stretch ** -0.8)), rng)
    broad = noise(H, W, int(H / 3.2 * stretch ** 0.5), int(W / 3.2 * stretch ** -0.5), rng)
    contrast = np.clip(tone[solid].std(), 3, 16)
    relief = np.round((fine * 0.75 + broad * 0.6) * 2) / 2  # few steps, as drawn by hand
    tones = light(out)
    above, below = np.roll(tones, 1, 0), np.roll(tones, -1, 0)
    rim = np.clip((tones - above) / 30, 0, 1) - np.clip((tones - below) / 30, 0, 1) * 0.8
    change = relief * contrast * 0.42 * grain + rim * 7
    out[..., :3] = np.clip(out[..., :3] + change[..., None] * (0.35 + out[..., :3] / 200), 0, 255)
    out[..., 3] = alpha
    return out


def halve(image, cutout):
    """Half the size; colours of invisible parts do not bleed in."""
    h, w, _ = image.shape
    parts = image.reshape(h // 2, 2, w // 2, 2, 4).transpose(0, 2, 1, 3, 4).reshape(h // 2, w // 2, 4, 4)
    weight = parts[..., 3:] + 1e-6
    rgb = (parts[..., :3] * weight).sum(2) / weight.sum(2)
    alpha = parts[..., 3].mean(-1)
    if cutout:
        alpha = np.where(alpha >= 127, 255, 0)
    return np.concatenate([rgb, alpha[..., None]], -1)
