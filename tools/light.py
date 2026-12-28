"""Draws the app's light, in one language: grainy sweeps of spruce and ochre out of near black, big, cut off by the edges,
crisp on one side and melting on the other.

    python3 tools/light.py            (needs numpy and Pillow)

    assets/ground.webp   behind the top of every page: spruce from the top corner, ochre rising under it
    assets/light.png     the same two sweeps and the air as plain figures, one a channel, and
    assets/ramp.png      their two orders of colour: js/light.js draws the moving picture from these
    assets/veil.webp     on a section's total: one sweep out of its top right corner, spruce going ochre

The rules: most of it stays near black; the colours keep one order, as heat has; the grain is strongest midway and faint in the
dark. On the total the words' side is dark, so its heading and figure read."""
import os

import numpy as np
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), 'assets')
K = 3                        # pixels to each of a picture's units (a phone's px)
SPRUCE = [(0, '#050911'), (.18, '#0A1722'), (.38, '#16343D'), (.60, '#3A6A6F'), (.82, '#8BADA4'), (1, '#CFCDB4')]
OCHRE = [(0, '#050911'), (.18, '#14120F'), (.38, '#3A2917'), (.60, '#7F5A2B'), (.82, '#BD9250'), (1, '#DCC389')]
rng = np.random.default_rng(4)


def ease(x, a, b):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def ramp(t, stops):
    """The stops as one continuous blend, smoothed, so that none of them leaves a ring."""
    g = np.linspace(-.2, 1.2, 1024)
    k = np.exp(-.5 * (np.arange(-120, 121) / 26) ** 2)
    k /= k.sum()
    cols = np.array([[int(c[i:i + 2], 16) / 255 for i in (1, 3, 5)] for _, c in stops])
    return np.stack([np.interp(t, g, np.convolve(np.pad(np.interp(g, [p for p, _ in stops], cols[:, i]), 120, 'edge'), k, 'valid'))
                     for i in range(3)], -1)


def two(v, m):
    """Light of strength v, from spruce (m 0) to ochre (m 1)."""
    v, m = np.clip(v, 0, 1), np.clip(m, 0, 1)[..., None]
    return ramp(v, SPRUCE) * (1 - m) + ramp(v, OCHRE) * m


def curve(points, n=260):
    p = np.array(points, float)
    p = np.vstack([2 * p[0] - p[1], p, 2 * p[-1] - p[-2]])
    out = []
    for i in range(1, len(p) - 2):
        t = np.linspace(0, 1, n // (len(p) - 3), endpoint=False)[:, None]
        a, b, c, d = p[i - 1:i + 3]
        out.append(.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t ** 2 + (3 * b - a - 3 * c + d) * t ** 3))
    return np.vstack(out)


def ribbon(w, h, step, points, crisp, soft, p):
    """Light along a line of points (x, y, strength), a figure every `step` units: crisp under it, a long melt over it; where it
    weakens it blurs, never to a tip."""
    y, x = (np.mgrid[0:h // step, 0:w // step] + .5) * step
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
    blur = np.exp(-.5 * (np.arange(-9, 10) / (2.2 if step == 1 else 1.6)) ** 2)
    blur /= blur.sum()
    for axis in (0, 1):
        a = np.apply_along_axis(lambda r: np.convolve(r, blur, 'same'), axis, a)
    return a[20:-20, 20:-20]


def big(a, w, h):
    return np.array(Image.fromarray(a.astype(np.float32)).resize((w * K, h * K), Image.BICUBIC))


def save(name, rgb):
    lum = rgb.mean(-1)
    grain = (.010 + .052 * ease(lum, .05, .42) * (1 - .45 * ease(lum, .6, .95)))[..., None]
    rgb = rgb + rng.normal(size=lum.shape)[..., None] * grain + rng.normal(size=rgb.shape) * grain * .25
    Image.fromarray((np.clip(rgb, 0, 1) * 255 + .5).astype(np.uint8)).save(os.path.join(OUT, name), quality=80, method=6)


def ground():
    w, h, step = 390, 850, 2
    y, x = (np.mgrid[0:h // step, 0:w // step] + .5) * step
    high = ribbon(w, h, step, [(-60, 120, .2), (60, 110, .5), (200, 60, .9), (320, 10, 1), (420, -60, 1)], 26, 120, 1.3)
    low = ribbon(w, h, step, [(-40, 420, .2), (120, 380, .6), (260, 330, .95), (360, 250, 1), (440, 150, 1)], 60, 60, 1.6)
    air = np.exp(-((x - 390) / 260) ** 2 - ((y - 150) / 230) ** 2)
    Image.fromarray((np.clip(np.stack([high, low, air], -1), 0, 1) * 255 + .5).astype(np.uint8)).save(os.path.join(OUT, 'light.png'), optimize=True)
    line = np.linspace(0, 1, 256)
    Image.fromarray((np.clip(np.stack([ramp(line, SPRUCE), ramp(line, OCHRE)]), 0, 1) * 255 + .5).astype(np.uint8)).save(os.path.join(OUT, 'ramp.png'), optimize=True)
    high, low, air = big(high, w, h), big(low, w, h), big(air, w, h)
    y = np.mgrid[0:h * K, 0:w * K][0] / K
    v = np.maximum(np.maximum(.66 * high, .66 * low), .306 * air) * (1 - .25 * (1 - ease(y, 0, 40)))   # quieter behind the clock
    save('ground.webp', two(v, ease(low / (low + high + .05), .3, .7)))


def veil():
    w, h, card, wide, tall = 436, 220, 349, 1.35, 1.02     # a quarter wider than the card, which shows 0 to 349 and about 0 to 101 down
    y, x = np.mgrid[0:h * K, 0:w * K] / K
    points = [(190, 66, 0), (240, 70, .4), (290, 58, .9), (326, 34, 1), (352, 6, 1), (376, -20, 1)]
    light = .72 * big(ribbon(w, h, 1, [(card - (card - a) * wide, b * tall, s) for a, b, s in points], 10, 56, 1.3), w, h)
    haze = .36 * np.exp(-((x - card + 9 * wide) / (90 * wide)) ** 2 - ((y - 30 * tall) / (60 * tall)) ** 2)
    haze = haze * ease(x, card - 149 * wide, card - 64 * wide)
    v = np.maximum(light, haze) * (1 - .6 * ease(y, 64, 84))                                          # quieter behind the bar
    save('veil.webp', two(v, ease(y + .10 * (card - x), 20, 62)))


ground()
veil()
