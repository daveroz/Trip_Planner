"""The app's typefaces as Android reads them: fonts.py <repository's fonts> <Futura 100's folder or ''> <out>.

Futura 100 where its folder is given, else Jost; each weight as text-<weight>.ttf (or .otf), and figures-500, the one the
amounts are set in. With a file `futura` beside them the app draws them as Futura needs (ui/Type.kt).
"""
import os, sys
from fontTools.ttLib import TTFont

jost, futura, out = sys.argv[1:]
to = os.path.join(out, 'fonts')
os.makedirs(to, exist_ok=True)
for f in os.listdir(to):
    os.remove(os.path.join(to, f))


def unpack(src, name):
    font = TTFont(src)
    font.flavor = None
    font.save(os.path.join(to, name + '.ttf'))


if futura:
    for w in (400, 500, 600, 700):
        unpack(os.path.join(futura, f'futura100-text-{w}.woff2'), f'text-{w}')
    unpack(os.path.join(futura, 'futura100-figures-500.woff2'), 'figures-500')
    open(os.path.join(to, 'futura'), 'w').close()
else:
    for w in (400, 500, 600, 700):
        unpack(os.path.join(jost, f'jost-latin-{w}-normal.woff2'), f'text-{w}')
    unpack(os.path.join(jost, 'jost-latin-500-normal.woff2'), 'figures-500')
