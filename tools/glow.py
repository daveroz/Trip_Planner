"""Draws assets/veil.webp, the light on a section's total: one wide, soft sweep out of the top right corner, sharp under
it and melting over it, with a film's grain, in the app's navy and ecru. The same for every section. Colours are read from
css/app.css, so run this again after changing a scale there.

    python3 tools/glow.py            (needs numpy and Pillow)

The picture is a quarter wider than the card and pinned to its top (css/app.css), so a taller card only shows more of the
same one. The rules of the light: most of it stays near black, where the words are (the longest heading keeps 7 to 1); its
colours keep one order, as heat has; one edge is crisp and the other melts; the grain is strongest midway, faint in the dark."""
import os
import re

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CSS = open(os.path.join(ROOT, 'css/app.css')).read()
W, H, K = 436, 220, 3        # in the card's px (it shows 0 to 349 across and about 0 to 101 down), and pixels to each
CARD = 349
LIGHT = [(0, '#060A13'), (.2, '#101A2A'), (.42, 'navy-700'), (.62, '#5D6C80'), (.82, '#BDB6A9'), (1, 'ecru')]
SWEEP = [(190, 66, 0), (240, 70, .4), (290, 58, .9), (326, 34, 1), (352, 6, 1), (376, -20, 1)]  # x, y, strength
WIDE, TALL = 1.35, 1.02      # how far it is let out from the corner


def colour(name):
    h = name[1:] if name[0] == '#' else re.search(rf'--{name}:\s*#([0-9A-Fa-f]{{6}})', CSS).group(1)
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], float) / 255


def ease(x, a, b):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def ramp(t, stops):
    """The stops as one continuous blend, smoothed, so that none of them leaves a ring."""
    g = np.linspace(-.2, 1.2, 1024)
    k = np.exp(-.5 * (np.arange(-120, 121) / 26) ** 2)
    k /= k.sum()
    cols = np.array([colour(c) for _, c in stops])
    return np.stack([np.interp(t, g, np.convolve(np.pad(np.interp(g, [p for p, _ in stops], cols[:, i]), 120, 'edge'), k, 'valid'))
                     for i in range(3)], -1)


def curve(points, n=260):
    p = np.array(points, float)
    p = np.vstack([2 * p[0] - p[1], p, 2 * p[-1] - p[-2]])
    out = []
    for i in range(1, len(p) - 2):
        t = np.linspace(0, 1, n // (len(p) - 3), endpoint=False)[:, None]
        a, b, c, d = p[i - 1:i + 3]
        out.append(.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t ** 2 + (3 * b - a - 3 * c + d) * t ** 3))
    return np.vstack(out)


def ribbon(points, crisp, soft, p):
    """Light along a line: crisp under it, a long melt over it; where it weakens it blurs, never to a tip."""
    y, x = np.mgrid[0:H, 0:W] + .5
    q = curve(points)
    d2 = (x[..., None] - q[:, 0]) ** 2 + (y[..., None] - q[:, 1]) ** 2
    i = d2.argmin(-1)
    d = np.sqrt(d2.min(-1))
    tx, ty = np.gradient(q[:, 0]), np.gradient(q[:, 1])
    side = ((x - q[i, 0]) * ty[i] - (y - q[i, 1]) * tx[i]) / np.hypot(tx, ty)[i]
    g = np.clip(q[i, 2], 0, 1)
    k = 1 / (1 + np.exp(np.clip(-side / 2.5, -30, 30)))
    a = g * ((1 - k) * np.exp(-(d / (crisp * (1 + 1.3 * (1 - g)))) ** 2) + k * np.exp(-(d / (soft * (.55 + .45 * g))) ** p))
    a = np.pad(a, 20, 'edge')
    w = np.exp(-.5 * (np.arange(-9, 10) / 2.2) ** 2)
    w /= w.sum()
    for axis in (0, 1):
        a = np.apply_along_axis(lambda r: np.convolve(r, w, 'same'), axis, a)
    return np.array(Image.fromarray(a[20:-20, 20:-20].astype(np.float32)).resize((W * K, H * K), Image.BICUBIC))


def main():
    y, x = np.mgrid[0:H * K, 0:W * K] / K
    light = .72 * ribbon([(CARD - (CARD - a) * WIDE, b * TALL, s) for a, b, s in SWEEP], 10, 56, 1.3)
    haze = .36 * np.exp(-((x - CARD + 9 * WIDE) / (90 * WIDE)) ** 2 - ((y - 30 * TALL) / (60 * TALL)) ** 2)
    haze = haze * ease(x, CARD - 149 * WIDE, CARD - 64 * WIDE)
    rgb = ramp(np.clip(np.maximum(light, haze), 0, 1) * (1 - .6 * ease(y, 64, 84)), LIGHT)  # quieter behind the bar
    rng = np.random.default_rng(4)
    lum = rgb.mean(-1)
    grain = (.010 + .052 * ease(lum, .05, .42) * (1 - .45 * ease(lum, .6, .95)))[..., None]
    rgb = rgb + rng.normal(size=lum.shape)[..., None] * grain + rng.normal(size=rgb.shape) * grain * .25
    Image.fromarray((np.clip(rgb, 0, 1) * 255 + .5).astype(np.uint8)).save(os.path.join(ROOT, 'assets/veil.webp'), quality=86, method=6)


main()
