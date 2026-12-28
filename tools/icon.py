"""The trip planner's icon: a carry-on, crossed by the curve of the earth, in ochre on the navy of the page, the lines of the app's
picture behind.

    python3 tools/icon.py [<file.png>]      writes the app's icons, or one 512 px picture of it (needs numpy, Pillow, shapely)

Placed on the adaptive icon's 108 dp grid, of which launchers show about the middle 72. The mark stands where the eye puts
its middle, not where its box does: what sticks out (the handle) is wide or tall but weighs little."""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageChops, ImageDraw
from shapely.affinity import scale, translate
from shapely.geometry import LineString, Point, Polygon, box

DARK, LINE = '#0B1424', '#182739'
LIGHT = [(0, '#F6E6BC'), (0.45, '#C89A45'), (1, '#4F8794')]  # across the mark, from the upper right to the lower left
SIZE = 1.0


def rounded(l, t, r, b, c):
    return box(l + c, t + c, r - c, b - c).buffer(c, quad_segs=24)


def arc(x, y, r, a, b, n=60):
    return [(x + r * math.cos(math.radians(a + (b - a) * i / n)), y + r * math.sin(math.radians(a + (b - a) * i / n))) for i in range(n + 1)]


def mark():
    """The carry-on: its handle and body, cut twice by the curve of the earth."""
    handle = rounded(43, 25, 65, 46, 5).difference(rounded(49, 31, 59, 50, 1.5))
    case = handle.union(rounded(33, 38, 75, 79, 7.5))
    for y in (55, 65):
        case = case.difference(LineString(arc(46, y + 62, 62, -140, -40)).buffer(1.4, cap_style='flat'))
    return case


def balanced(shape):
    """The mark at its size, its middle for the eye on the icon's: more than half way from its box's middle to its weight's,
    and half a dp lower, as its light top draws the eye up."""
    shape = scale(shape, SIZE, SIZE, origin=(54, 54))
    l, t, r, b = shape.bounds
    w = shape.centroid
    return translate(shape, 54 - (0.6 * w.x + 0.4 * (l + r) / 2), 54.5 - (0.6 * w.y + 0.4 * (t + b) / 2))


MARK = balanced(mark())
PARTS = list(MARK.geoms) if hasattr(MARK, 'geoms') else [MARK]


def ground(n, view):
    """The dark of the page, and the lines of the app's picture on it, thicker toward the bottom."""
    a, b = view
    y, x = np.mgrid[0:n, 0:n]
    x, y = a + (x + 0.5) / n * (b - a), a + (y + 0.5) / n * (b - a)
    u, v = (x - 18) / 72, (y - 18) / 72
    at = np.hypot(x - 20, y - 196)
    step, wide = 6.6, np.clip(v * 1.05 - 0.05, 0, 1) * 2.7 + 0.12
    gy, gx = np.gradient(at)
    g = np.hypot(gx, gy)
    on = np.clip(wide / 2 / g - np.abs(at / step - np.round(at / step)) * step / g + 0.5, 0, 1)[..., None]
    rgb = lambda c: (np.array([int(c[i:i + 2], 16) for i in (1, 3, 5)]) / 255) ** 2.2
    img = (rgb(DARK) + (rgb(LINE) - rgb(DARK)) * on) ** (1 / 2.2)
    return Image.fromarray((img * 255 + 0.5).astype(np.uint8)).convert('RGBA')


def draw(px, mark=True, back=True, view=(0, 108), shape=None):
    n, (a, b) = px * 4, view
    k = n / (b - a)
    img = ground(n, view) if back else Image.new('RGBA', (n, n), (0, 0, 0, 0))
    if mark:
        on = Image.new('L', (n, n), 0)
        d = ImageDraw.Draw(on)
        for p in PARTS:
            d.polygon([((x - a) * k, (y - a) * k) for x, y in p.exterior.coords], fill=255)
            for h in p.interiors:
                d.polygon([((x - a) * k, (y - a) * k) for x, y in h.coords], fill=0)
        l, t, r, e = MARK.bounds
        y, x = np.mgrid[0:n, 0:n]
        x, y = a + (x + 0.5) / k, a + (y + 0.5) / k
        s = np.clip((r - x) / (r - l) * 0.38 + (y - t) / (e - t) * 0.62, 0, 1)
        lit = np.dstack([np.interp(s, [q for q, _ in LIGHT], [int(c[i:i + 2], 16) for _, c in LIGHT]) for i in (1, 3, 5)])
        img.paste(Image.fromarray((lit + 0.5).astype(np.uint8)), (0, 0), on)
        if not back:                                    # its colour runs on under the clear, so its edge stays clean
            img = Image.merge('RGBA', (*Image.fromarray((lit + 0.5).astype(np.uint8)).split(), on))
    if shape is not None:
        cut = Image.new('L', (n, n), 0)
        ImageDraw.Draw(cut).rounded_rectangle([0, 0, n - 1, n - 1], radius=shape * n, fill=255)
        img.putalpha(ImageChops.multiply(img.getchannel('A'), cut))
    return img.resize((px, px), Image.LANCZOS)


SHOWN = (18, 90)


def main():
    if len(sys.argv) > 1:
        return draw(512, view=SHOWN, shape=0.22).save(sys.argv[1])
    root = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
    res = os.path.join(root, 'android/app/src/main/res')
    for dpi, k in (('mdpi', 1), ('hdpi', 1.5), ('xhdpi', 2), ('xxhdpi', 3), ('xxxhdpi', 4)):
        to = lambda name: os.path.join(res, f'mipmap-{dpi}', name + '.png')
        draw(round(108 * k), back=False).save(to('ic_launcher_foreground'))
        draw(round(108 * k), mark=False).convert('RGB').save(to('ic_launcher_background'))
        draw(round(48 * k), view=SHOWN, shape=0.22).save(to('ic_launcher'))
        draw(round(48 * k), view=SHOWN, shape=0.5).save(to('ic_launcher_round'))
    for px in (192, 512):
        draw(px, view=SHOWN, shape=0.22).save(os.path.join(root, f'assets/icon-{px}.png'))
    draw(512).convert('RGB').save(os.path.join(root, 'assets/icon-maskable-512.png'))
    rings = [q.simplify(0.01) for p in PARTS for q in [p.exterior, *p.interiors]]
    path = ''.join('M' + 'L'.join(f'{x:.2f},{y:.2f}' for x, y in list(q.coords)[:-1]) + 'Z' for q in rings)
    with open(os.path.join(res, 'drawable/ic_launcher_monochrome.xml'), 'w') as f:
        f.write(f'''<?xml version="1.0" encoding="utf-8"?>
<!-- The themed icon's silhouette: the carry-on, drawn by tools/icon.py -->
<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
    <path android:fillColor="#FFFFFFFF" android:fillType="evenOdd" android:pathData="{path}" />
</vector>
''')


if __name__ == '__main__':
    main()
