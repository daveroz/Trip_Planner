"""Draws the app's light, in one language: grainy, big and soft shapes out of near black, cut off by the edges, and
soft at theirs.

    python3 tools/light.py            (needs numpy and Pillow)

    assets/ground.webp   behind the top of every page: silk, hung as a loose curtain
    assets/ramp.png      the orders of colour, a row each (the page's, then the sections'), for js/light.js, which draws the same moving
    assets/veil-*.webp   on a section's total: two soft swirls over the whole card, in the section's colour in the trip's bar

The rules: most of it stays near black; the colours keep one order, as heat has; the grain is strongest midway and faint in the
dark. On the total the light is quieter behind the words, so they read."""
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
MOMENT = 5                   # of the silk's time, in seconds: one that looks well still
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


def save(name, rgb):
    lum = rgb.mean(-1)
    grain = (.010 + .052 * ease(lum, .05, .42) * (1 - .45 * ease(lum, .6, .95)))[..., None]
    rgb = rgb + rng.normal(size=lum.shape)[..., None] * grain + rng.normal(size=rgb.shape) * grain * .25
    Image.fromarray((np.clip(rgb, 0, 1) * 255 + .5).astype(np.uint8)).save(os.path.join(OUT, name), quality=80, method=6)


def ground():
    """A moment of js/light.js's silk, by the same figures (only its chance is another)."""
    w, h, t = 390, 850, MOMENT
    line = np.linspace(0, 1, 256)
    rows = np.stack([ramp(line, HEAT)] + [ramp(line, tone(t)) for t in TONES])
    Image.fromarray((np.clip(rows, 0, 1) * 255 + .5).astype(np.uint8)).save(os.path.join(OUT, 'ramp.png'), optimize=True)
    y, x = (np.mgrid[0:h * K, 0:w * K] + .5) / K
    chance = np.random.default_rng(1).random((64, 64, 64))

    def some(a, b, c):
        p = np.stack(np.broadcast_arrays(a, b, c))
        i = np.floor(p).astype(int)
        f = p - i
        f = f ** 3 * (f * (f * 6 - 15) + 10)
        out = 0
        for n in range(8):
            o = [n & 1, n >> 1 & 1, n >> 2]
            part = 1
            for k in range(3):
                part = part * (f[k] if o[k] else 1 - f[k])
            out = out + part * chance[(i[0] + o[0]) % 64, (i[1] + o[1]) % 64, (i[2] + o[2]) % 64]
        return 2 * out - 1

    def ridge(u, fine):
        return (.5 + .5 * np.sin(2 * np.pi * u)) ** fine

    lean = .98 + .20 * some((x + t * 22) / 420, 3., t * .10) * ease(y, -80, 340)
    bx = x + t * 20                                                                                    # the breeze
    billow, slack = some(bx / 250, y / 150 + bx / 600, t * .11), some(bx / 140 + 7, y / 110, t * .15 + 4)
    u = (y * np.cos(lean) - x * np.sin(lean) - t * 5) / 150 + .68 * billow + .16 * slack
    gleam = .5 + .5 * some(bx / 210 + 30, y / 150, t * .13 + 11)
    big = ridge(u, 2.5)
    v = .15 + .56 * big * (.4 + .6 * gleam) + .09 * ridge(u * 2.3 + .3 + .5 * slack, 3) * (1 - big)
    save('ground.webp', ramp(v, HEAT) * (.66 + .34 * ease(y, 14, 50))[..., None])                      # quieter behind the clock


def swirl(x, y, x0, y0, x1, y1, peak, soft, melt, curl):
    """A soft swirl from (x0, y0) to (x1, y1), an S that curls by `curl`: softly ended under it, melting longer over it."""
    u = (x - x0) / (x1 - x0)
    k = np.clip(u, 0, 1)
    lean = ((y1 - y0) * 6 * k * (1 - k) + 2 * np.pi * curl * np.cos(2 * np.pi * k)) / (x1 - x0)
    d = (y - (y0 + (y1 - y0) * k * k * (3 - 2 * k)) - curl * np.sin(2 * np.pi * k)) / np.sqrt(1 + lean ** 2)
    on = ease(u, -.05, .35) * (1 - ease(u, .7, 1.08))
    w = 1 + .8 * (1 - on)
    return peak * on * np.where(d > 0, np.exp(-(np.abs(d) / (soft * w)) ** 1.7), np.exp(-(np.abs(d) / (melt * w)) ** 1.4))


def veil():
    """Where js/light.js starts from, at its t = 0."""
    w, h = 346, 101
    y, x = (np.mgrid[0:h * K, 0:w * K] + .5) / K
    one = swirl(x + 12 * np.sin(y * .02), y + 7 * np.sin(x * .013) + 3 * np.sin(-x * .021), 20, -10, 450, 66, .61, 24, 42, -20)
    two = swirl(x + 12 * np.sin(2 - y * .02), y + 7 * np.sin(1.7 + x * .012) + 3 * np.sin(x * .023), -110, 34, 330, 112, .58, 23, 42, 18)
    v = np.maximum(one, two) * (.68 + .32 * ease(x, 215, 320)) * (1 - .4 * ease(y, 58, 78))   # quieter behind the words and the bar
    for t in TONES:
        save(f'veil-{t}.webp', ramp(v, tone(t)))


ground()
veil()
