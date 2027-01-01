"""The page's grain, as one picture the phone repeats: how much more or less light each place has, half for none, 0.15 either way.

    python3 native/tools/grain.py             (needs numpy and Pillow)

It is the grain of js/light.js (GRAIN, and how FILM weighs it), which is from Paper Shaders 0.0.84's grain-gradient, Copyright 2026
Paper, Apache License 2.0 (vendor/paper/LICENSE), with the noise picture that comes with it. Changed here: worked out once, into a
tile of 3 pixels to each of the page's units; its widest changes, too wide to be seen, are left at their mean."""
import os

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
NOISE = np.asarray(Image.open(os.path.join(HERE, '../../vendor/paper/noise.png')).convert('RGB'))[..., 0] / 255
REACH = .15
n = 1024
y, x = (np.mgrid[0:n, 0:n] + .5) / 3 * 1.25


def chance(x, y):  # a place in the noise picture, between its dots as the graphics chip reads it
    u, v = ((p / 100 + .5) % 1 * 128 - .5 for p in (x, y))
    i, j = np.floor(u).astype(int), np.floor(v).astype(int)
    a, b = u - i, v - j
    at = lambda i, j: NOISE[np.clip(j, 0, 127), np.clip(i, 0, 127)]
    return (at(i, j) * (1 - a) + at(i + 1, j) * a) * (1 - b) + (at(i, j + 1) * (1 - a) + at(i + 1, j + 1) * a) * b


def soft(x, y):
    i, j = np.floor(x), np.floor(y)
    u, v = ((f * f * (3 - 2 * f)) for f in (x - i, y - j))
    return (chance(i, j) * (1 - u) + chance(i + 1, j) * u) * (1 - v) + (chance(i, j + 1) * (1 - u) + chance(i + 1, j + 1) * u) * v


def turn(x, y, a):  # mat2(cos, sin, -sin, cos) * v
    return np.cos(a) * x - np.sin(a) * y, np.sin(a) * x + np.cos(a) * y


def cloudy(x, y):
    out, much = 0, .2
    for _ in range(3):
        x, y = turn(x, y, .3)
        out, x, y, much = out + much * soft(x, y), x * 1.99, y * 1.99, much * .6
    return out


def simplex(x, y):
    s = (x + y) * .366025403784439
    i, j = np.floor(x + s), np.floor(y + s)
    back = (i + j) * .211324865405187
    x0, y0 = x - i + back, y - j + back
    a = (x0 > y0).astype(float)
    i, j, out = i % 289, j % 289, 0
    permute = lambda v: (v * 34 + 1) * v % 289
    for di, dj, dx, dy in ((0, 0, 0, 0), (a, 1 - a, .211324865405187, .211324865405187), (1, 1, -.577350269189626 + 1, -.577350269189626 + 1)):
        cx, cy = x0 - di + dx, y0 - dj + dy
        p = permute(permute(j + dj) + i + di)
        g = 2 * (p * .024390243902439 % 1) - 1
        h = np.abs(g) - .5
        g = g - np.floor(g + .5)
        out = out + np.clip(.5 - cx * cx - cy * cy, 0, None) ** 4 * (1.79284291400159 - .85373472095314 * (g * g + h * h)) * (g * cx + h * cy)
    return 130 * out


base = simplex(x * .5, y * .5)
wide = np.mean(cloudy(x * .7, y * .7))  # what the widest clouds come to on the whole
edge = np.clip((base * simplex(x * .2, y * .2) - 2 * wide) * .25 + .5, 0, 1)
specks = np.clip(.75 * base - wide - cloudy(*turn(.4 * x, .4 * y, 2)), 0, 1)
by = .06 * ((edge - .5) * 4 + .32) + .2 * (specks - .026)
print('mean %.4f, from %.3f to %.3f' % (by.mean(), by.min(), by.max()))
tile = np.round(np.clip(.5 + by / (2 * REACH), 0, 1) * 48) / 48  # 49 steps are plenty, and a smaller file
Image.fromarray((tile * 255 + .5).astype(np.uint8)).save(os.path.join(HERE, '../app/src/main/res/drawable-nodpi/grain.png'), optimize=True)
