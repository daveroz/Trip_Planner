"""The trip planner's app icon, in Nova's app icon family (Nova_Visuals' tools/app_icon.py, copied beside this file as
tools/app_icon.py): an upright travel case drawn in one white line (its pull handle up, two square wheels), with the
line of the plan's total across it, on the family's light in amber.

Writes the adaptive icon's two layers, the legacy icons and the themed icon's silhouette
(drawable/ic_launcher_monochrome.xml) into the given res directory, and the web app's icons into the given assets
directory (needs numpy and Pillow):

    python3 tools/make_icon.py android/app/src/main/res assets
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import app_icon as A  # noqa: E402


def main():
    res, assets = sys.argv[1], sys.argv[2]
    A.write_res('trip', res)
    for px in (192, 512):
        A.png('trip', os.path.join(assets, f'icon-{px}.png'), px)
    A.png('trip', os.path.join(assets, 'icon-maskable-512.png'), 512, 'full')


if __name__ == '__main__':
    main()
