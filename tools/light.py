"""Draws the app's light, in one language: grainy, big and soft shapes out of near black, cut off by the edges, crisp on one
side and melting on the other.

    python3 tools/light.py            (needs numpy and Pillow)

    assets/ground.webp   behind the top of every page: a sweep over it and an arc at its foot
    assets/ramp.png      the orders of colour, a row each (the page's, then the sections'), for js/light.js, which draws the same moving
    assets/veil-*.webp   on a section's total: one sweep out of its top right corner, in the section's colour in the trip's bar
    assets/veil.png      the same sweep as plain figures, for js/light.js, which gives it its living grain

The rules: most of it stays near black; the colours keep one order, as heat has; the grain is strongest midway and faint in the
dark. On the total the words' side is dark, so its heading and figure read."""
import os

import numpy as np
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), 'assets')
K = 3                        # pixels to each of a picture's units (a phone's px)
HEAT = [(0, '#050911'), (.18, '#0C1A28'), (.34, '#1E4048'), (.50, '#4A7F86'), (.62, '#CDBF94'), (.75, '#C08F3C'), (.90, '#7A431C'), (1, '#1C0F0C')]
# the sections, each in its colour in the trip's bar (css/app.css, --cat-0 to 5) at .75, where the ground has its gold; around it
# its family's steps, from the same near black through a rim one step lighter and back into the dark. css/app.css numbers them as here (--light)
TONES = dict(
    flights=['#151C28', '#1D293B', '#45566D', '#AAB9CD', '#8E9DB2', '#263247', '#151C28'],       # navy
    stays=['#1F180F', '#322A1E', '#4E4130', '#8D7A61', '#6F5D44', '#322A1E', '#1F180F'],         # sand
    food=['#1A1A10', '#303126', '#625A49', '#BCB8A0', '#AAA58C', '#454638', '#1A1A10'],          # olive
    transit=['#101C1C', '#1D2F2F', '#2F4949', '#618584', '#476767', '#1D2F2F', '#101C1C'],       # spruce
    experiences=['#20161B', '#36262E', '#755665', '#E2CED6', '#CAAFBA', '#533B47', '#20161B'],   # plum
    insurance=['#1B1916', '#2D2B26', '#57534B', '#A09B90', '#827D73', '#45423B', '#1B1916'])     # stone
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


def tone(name):
    return [HEAT[0]] + [(p, c) for (p, _), c in zip(HEAT[1:], TONES[name])]


def curve(points, n=260):
    p = np.array(points, float)
    p = np.vstack([2 * p[0] - p[1], p, 2 * p[-1] - p[-2]])
    out = []
    for i in range(1, len(p) - 2):
        t = np.linspace(0, 1, n // (len(p) - 3), endpoint=False)[:, None]
        a, b, c, d = p[i - 1:i + 3]
        out.append(.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t ** 2 + (3 * b - a - 3 * c + d) * t ** 3))
    return np.vstack(out)


def ribbon(w, h, points, crisp, soft, p):
    """Light along a line of points (x, y, strength), a figure a unit: crisp under it, a long melt over it; where it
    weakens it blurs, never to a tip."""
    y, x = np.mgrid[0:h, 0:w] + .5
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
    blur = np.exp(-.5 * (np.arange(-9, 10) / 2.2) ** 2)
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


def world(x, y, cx, cy, r):
    """An arc of light: a pale rim and gold at its crisp edge, an ember dark inside; only behind it (to the right, as it
    goes left) does it melt. js/light.js has the same figures."""
    d = np.hypot(x - cx, y - cy)
    out = np.maximum(d - r, 0) / (9 + 50 * ease((x - cx) / np.maximum(d, 1), .25, 1))
    return np.where(d > r, .62 * np.exp(-out ** 1.5), .62 + .38 * (1 - np.exp(np.minimum(d - r, 0) / 34)))


def sweep(x, y, mid, long, low, high, peak):
    """A long sweep, from y `low` at its left to `high` at its right: crisp under it, a long melt over it, its ends faded."""
    u = (x - mid) / long + .5
    k = np.clip(u, 0, 1)
    lean = (high - low) / long * 6 * k * (1 - k)
    d = (y - (low + (high - low) * k * k * (3 - 2 * k))) / np.sqrt(1 + lean ** 2)
    on = ease(u, 0, .38) * (1 - ease(u, .72, 1))
    w = 1 + 1.2 * (1 - on)
    return peak * on * np.where(d > 0, np.exp(-(d / (11 * w)) ** 2), np.exp(-(np.maximum(-d, 0) / (62 * w)) ** 1.35))


def ground():
    w, h = 390, 850
    line = np.linspace(0, 1, 256)
    rows = np.stack([ramp(line, HEAT)] + [ramp(line, tone(t)) for t in TONES])
    Image.fromarray((np.clip(rows, 0, 1) * 255 + .5).astype(np.uint8)).save(os.path.join(OUT, 'ramp.png'), optimize=True)
    y, x = (np.mgrid[0:h * K, 0:w * K] + .5) / K
    v = np.maximum(sweep(x, y, 230, 640, 130, -20, .74), world(x, y, 470, 330, 170))
    v = np.maximum(v, .30 * np.exp(-((y - 150) / 170) ** 2))
    save('ground.webp', ramp(v, HEAT) * (.66 + .34 * ease(y, 14, 50))[..., None])           # quieter behind the clock


def veil():
    w, h, card, wide, tall = 436, 220, 349, 1.35, 1.02     # a quarter wider than the card, which shows 0 to 349 and about 0 to 101 down
    y, x = np.mgrid[0:h * K, 0:w * K] / K
    points = [(190, 66, 0), (240, 70, .4), (290, 58, .9), (326, 34, 1), (352, 6, 1), (376, -20, 1)]
    light = .68 * big(ribbon(w, h, [(card - (card - a) * wide, b * tall, s) for a, b, s in points], 10, 48, 1.3), w, h)
    haze = .36 * np.exp(-((x - card + 9 * wide) / (90 * wide)) ** 2 - ((y - 30 * tall) / (60 * tall)) ** 2)
    haze = haze * ease(x, card - 149 * wide, card - 64 * wide)
    v = np.maximum(light, haze) * (1 - .6 * ease(y, 64, 84))                                          # quieter behind the bar
    Image.fromarray((np.clip(v, 0, 1) * 255 + .5).astype(np.uint8)).resize((w * 2, h * 2), Image.LANCZOS).save(os.path.join(OUT, 'veil.png'), optimize=True)
    for t in TONES:
        save(f'veil-{t}.webp', ramp(v, tone(t)))


ground()
veil()
