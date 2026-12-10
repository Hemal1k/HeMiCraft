"""
The material of the packs' windows: gunmetal frames, brushed steel, dark wells and amber light.

Everything is drawn as distances to a shape, eight samples for each pixel of the interface, and then scaled down to the size of the pack.
A picture is a float array (height, width, 4), colours 0 to 255 and opacity 0 to 1.
"""
import numpy as np
from scipy import ndimage

SS = 8

INK = np.array([14, 17, 22.0])
GUN = np.array([62, 69, 80.0])
GUN_DARK = np.array([38, 43, 51.0])
STEEL = np.array([187, 193, 200.0])
WELL = np.array([92, 99, 110.0])
AMBER = np.array([255, 166, 44.0])
GREEN = np.array([120, 226, 96.0])
CYAN = np.array([96, 206, 255.0])
RED = np.array([255, 84, 60.0])


def canvas(width, height):
    return np.zeros((height * SS, width * SS, 4))


def grid(image):
    """Coordinates of the samples in pixels of the interface."""
    y, x = np.mgrid[0:image.shape[0], 0:image.shape[1]]
    return (x + 0.5) / SS, (y + 0.5) / SS


def box(image, x0, y0, x1, y1, radius=0.0, cut=0.0):
    """Distance to a rectangle, negative inside; with round or cut corners."""
    x, y = grid(image)
    cx, cy, hx, hy = (x0 + x1) / 2, (y0 + y1) / 2, (x1 - x0) / 2, (y1 - y0) / 2
    dx, dy = np.abs(x - cx) - hx + radius, np.abs(y - cy) - hy + radius
    d = np.hypot(np.maximum(dx, 0), np.maximum(dy, 0)) + np.minimum(np.maximum(dx, dy), 0) - radius
    return np.maximum(d, (dx + dy + cut) / np.sqrt(2)) if cut else d


def circle(image, cx, cy, radius):
    x, y = grid(image)
    return np.hypot(x - cx, y - cy) - radius


def polygon(image, points):
    """Distance to a convex or concave polygon."""
    x, y = grid(image)
    d, sign = np.full(x.shape, 1e9), np.ones(x.shape)
    for (ax, ay), (bx, by) in zip(points, points[-1:] + points[:-1]):
        ex, ey, wx, wy = bx - ax, by - ay, x - ax, y - ay
        t = np.clip((wx * ex + wy * ey) / (ex * ex + ey * ey), 0, 1)
        d = np.minimum(d, np.hypot(wx - ex * t, wy - ey * t))
        up, down, left = y >= ay, y < by, ex * wy > ey * wx
        sign[(up & down & left) | (~up & ~down & ~left)] *= -1
    return d * sign


def of_mask(mask, soft=0.0):
    """Distance to a shape given as samples; soft rounds its steps (in pixels)."""
    if soft:
        mask = ndimage.gaussian_filter(np.pad(mask, SS * 2).astype(float), soft * SS)[SS * 2:-SS * 2, SS * 2:-SS * 2] > 0.5
    padded = np.pad(mask, 1)
    d = ndimage.distance_transform_edt(~padded) - ndimage.distance_transform_edt(padded)
    d = d[1:-1, 1:-1]
    return (d - np.sign(d) * 0.5) / SS


def paint(image, where, colour, opacity=1.0):
    """Lays a colour over the picture; where is a mask or a share from 0 to 1."""
    a = np.clip(np.asarray(where, float) * opacity, 0, 1)
    colour = np.asarray(colour, float)
    below = image[..., 3]
    total = a + below * (1 - a)
    share = np.where(total > 0, a / np.maximum(total, 1e-9), 0)[..., None]
    image[..., :3] = image[..., :3] * (1 - share) + colour * share
    image[..., 3] = total
    return image


def lit(d, depth=1.0):
    """How much the rim of a shape faces the light (upper left), from -1 to 1."""
    gy, gx = np.gradient(d)
    n = np.maximum(np.hypot(gx, gy), 1e-9)
    return np.clip((-gx * 0.45 - gy * 0.9) / n, -1, 1) * depth


def brushed(shape, seed=1, strength=1.0):
    """Fine streaks from left to right that repeat at the edges."""
    noise = np.random.default_rng(seed).normal(size=(shape[0] // 2 + 1, max(shape[1] // 4, 1)))
    streaks = ndimage.uniform_filter1d(noise, max(min(noise.shape[1] // 2, 48), 1), axis=1, mode='wrap')
    streaks /= max(streaks.std(), 1e-9)
    big = np.repeat(np.repeat(streaks, 2, 0)[:shape[0]], 4, 1)
    if big.shape[1] < shape[1]:
        big = np.pad(big, ((0, 0), (0, shape[1] - big.shape[1])), mode='wrap')
    return big[:, :shape[1]] * 2.1 * strength


def rivet(image, cx, cy, radius=1.15, colour=None):
    d = circle(image, cx, cy, radius)
    x, y = grid(image)
    shine = np.clip(((cx - x) * 0.5 + (cy - y)) / radius, -1, 1)[..., None]
    colour = STEEL * 0.78 if colour is None else colour
    paint(image, np.clip(0.5 - circle(image, cx + 0.15, cy + 0.3, radius + 0.35) * 2, 0, 1), INK, 0.45)
    return paint(image, d < 0, colour + shine * 46)


def plate(image, d, colour=GUN, rim=1.0, outline=INK, seed=1, bevel=34, light=1.0):
    """A piece of metal: dark outline, lit edge, brushed face."""
    face = colour + brushed(d.shape, seed)[..., None] * light
    paint(image, d < 0, outline)
    edge = (d < -rim) & (d >= -rim - 0.75)
    paint(image, d < -rim, face)
    return paint(image, edge, face + (lit(d) * bevel)[..., None])


def well(image, d, colour=WELL, shadow=0.55, depth=2.2):
    """A sunken field with a shadow below its upper edge."""
    x, y = grid(image)
    paint(image, d < 0, colour)
    shade = np.clip(1 + d / depth, 0, 1) ** 1.6 * np.clip(0.5 + lit(d) * 0.9, 0.12, 1)
    paint(image, np.where(d < 0, shade, 0), INK, shadow)
    return image


def glow(image, d, colour=AMBER, reach=1.6, strength=0.75):
    return paint(image, np.exp(-np.maximum(d, 0) / reach * 1.8) * (d > -0.2), colour, strength)


def scale(image, factor):
    """The finished texture, factor pixels for each pixel of the interface."""
    n = SS // factor
    h, w = image.shape[0] // n, image.shape[1] // n
    alpha = image[..., 3]
    parts = np.concatenate([image[..., :3] * alpha[..., None], alpha[..., None]], 2)[:h * n, :w * n].reshape(h, n, w, n, 4).mean((1, 3))
    out = np.zeros((h, w, 4))
    out[..., :3] = parts[..., :3] / np.maximum(parts[..., 3:], 1e-9)
    out[..., 3] = parts[..., 3] * 255
    out[parts[..., 3] < 1 / 255] = 0
    return out
