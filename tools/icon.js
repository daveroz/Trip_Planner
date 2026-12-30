/* The trip planner's icon: a white carry-on on navy, an amber belt round it, a see-through handle and a second case behind.
 *
 *     node tools/icon.js [<file.png>]      writes the app's icons, or one 512 px picture of it (needs Playwright and its Chromium)
 *
 * Its units are 512 across what launchers show, about the middle 72 dp of the adaptive icon's 108. It stands where the eye puts its
 * middle, by what each part weighs, not where its box does. The drawing is Budgetwise's way: white that fades to a tint of the ground, one part in the accent,
 * see-through parts behind and a soft shade.
 */
'use strict';
const { chromium } = require('playwright');
const fs = require('fs'), path = require('path');
const ROOT = path.join(__dirname, '..'), RES = path.join(ROOT, 'android/app/src/main/res');
const PARTS = [ // back to front; turn: degrees and what it turns about
  { fill: 'clear', much: 0.46, d: 'M234 51H278A49 49 0 0 1 327 100V182A49 49 0 0 1 278 231H234A49 49 0 0 1 185 182V100A49 49 0 0 1 234 51ZM234 81H278A19 19 0 0 1 297 100V182A19 19 0 0 1 278 201H234A19 19 0 0 1 215 182V100A19 19 0 0 1 234 81Z' },
  { fill: 'clear', much: 0.26, turn: [10, 274, 288], d: 'M206 146H344A56 56 0 0 1 400 202V374A56 56 0 0 1 344 430H206A56 56 0 0 1 150 374V202A56 56 0 0 1 206 146Z' },
  { fill: 'white', d: 'M182 146H330Q386 146 386 202V268H126V202Q126 146 182 146Z' },
  { fill: 'white', d: 'M126 344H386V384Q386 440 330 440H182Q126 440 126 384Z' },
  { fill: 'accent', d: 'M130 285H382A16 16 0 0 1 398 301V311A16 16 0 0 1 382 327H130A16 16 0 0 1 114 311V301A16 16 0 0 1 130 285Z' },
];
const CENTRE = [257, 262], SIZE = 0.92; // the mark's middle, and how large it stands
const CLEAR = '#A9CBF5';

const blend = (id, [x1, y1, x2, y2], stops) => `<linearGradient id="${id}" gradientUnits="userSpaceOnUse" x1="${x1}" y1="${y1}" x2="${x2}" y2="${y2}">${stops.map(([at, c]) => `<stop offset="${at}" stop-color="${c}"/>`).join('')}</linearGradient>`;
const DEFS = `<defs>${blend('ground', [0, 0, 0, 512], [[0, '#1B3A66'], [1, '#060C18']])}
  ${blend('white', [0, 150, 0, 440], [[0, '#FFFFFF'], [.35, '#FCFDFE'], [.6, '#EEF4FA'], [.82, '#D7E4F4'], [1, '#C3D6EE']])}
  ${blend('accent', [120, 0, 390, 0], [[0, '#FFDE8E'], [1, '#D9932E']])}
  <filter id="shade" filterUnits="userSpaceOnUse" x="-60" y="-60" width="640" height="640" color-interpolation-filters="sRGB"><feDropShadow dx="0" dy="13" stdDeviation="13" flood-color="#000" flood-opacity=".4"/></filter></defs>`;
const GROUP = {}; // parts of one light share their shade, so none falls on its neighbour
for (const p of PARTS) (GROUP[p.fill] ||= []).push(p);
const about = ({ turn, size = 1 }) => (turn ? ` transform="rotate(${turn.join(' ')})"` : size !== 1 ? ` transform="translate(256 256) scale(${size}) translate(-256 -256)"` : '');
const MARK = `<g transform="translate(256 256) scale(${SIZE}) translate(${-CENTRE[0]} ${-CENTRE[1]})">${Object.entries(GROUP).map(([fill, parts]) => fill === 'clear'
  ? parts.map((p) => `<path d="${p.d}" fill="${CLEAR}" fill-opacity="${p.much}" fill-rule="evenodd"${about(p)}/>`).join('')
  : `<g${fill === 'lamps' ? '' : ' filter="url(#shade)"'}>${parts.map((p) => `<path d="${p.d}" fill="url(#${fill === 'white' ? 'white' : 'accent'})"${about(p)}/>`).join('')}</g>`).join('')}</g>`;
const GROUND = '<rect x="-128" y="-128" width="768" height="768" fill="url(#ground)"/>';
const SHOWN = [0, 512], WHOLE = [-128, 768];

/** The silhouette for themed icons, on the 108 grid: the see-through parts see-through, as in the icon. */
function silhouette() {
  const k = 72 / 512, two = (n) => +n.toFixed(5);
  const path = ({ fill, much, turn, size = 1, d }) => {
    const p = `<path android:fillColor="#FFFFFFFF"${fill === 'clear' ? ` android:fillAlpha="${Math.max(.3, much)}" android:fillType="evenOdd"` : ''} android:pathData="${d}" />`;
    if (turn) return `<group android:rotation="${turn[0]}" android:pivotX="${turn[1]}" android:pivotY="${turn[2]}">${p}</group>`;
    return size !== 1 ? `<group android:scaleX="${size}" android:scaleY="${size}" android:pivotX="256" android:pivotY="256">${p}</group>` : p;
  };
  const parts = PARTS;
  return `<?xml version="1.0" encoding="utf-8"?>
<!-- The themed icon's silhouette: the carry-on, drawn by tools/icon.js -->
<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
    <group android:translateX="${two(54 - CENTRE[0] * SIZE * k)}" android:translateY="${two(54 - CENTRE[1] * SIZE * k)}" android:scaleX="${two(SIZE * k)}" android:scaleY="${two(SIZE * k)}">
${parts.map((p) => '        ' + path(p)).join('\n')}
    </group>
</vector>
`;
}

(async () => {
  const browser = await chromium.launch(), page = await browser.newPage();
  const shoot = async (file, w, h, inner) => {
    await page.setViewportSize({ width: w, height: h });
    await page.setContent(`<style>html,body{margin:0;background:none}svg{display:block}</style>${inner}`);
    await page.screenshot({ path: file, omitBackground: true });
  };
  const draw = (file, px, { view = SHOWN, mark = true, back = true, round = 0 }) => shoot(file, px, px,
    `<svg width="${px}" height="${px}" viewBox="${view[0]} ${view[0]} ${view[1]} ${view[1]}" style="border-radius:${round * 100}%">${DEFS}${back ? GROUND : ''}${mark ? MARK : ''}</svg>`);
  if (process.argv[2]) await draw(process.argv[2], 512, { round: .22 });
  else {
    for (const [dpi, k] of [['mdpi', 1], ['hdpi', 1.5], ['xhdpi', 2], ['xxhdpi', 3], ['xxxhdpi', 4]]) {
      const to = (name) => path.join(RES, `mipmap-${dpi}`, name + '.png');
      await draw(to('ic_launcher_foreground'), 108 * k, { view: WHOLE, back: false });
      await draw(to('ic_launcher_background'), 108 * k, { view: WHOLE, mark: false });
      await draw(to('ic_launcher'), 48 * k, { round: .22 });
      await draw(to('ic_launcher_round'), 48 * k, { round: .5 });
    }
    for (const px of [192, 512]) await draw(path.join(ROOT, `assets/icon-${px}.png`), px, { round: .22 });
    await draw(path.join(ROOT, 'assets/icon-maskable-512.png'), 512, { view: WHOLE });
    fs.writeFileSync(path.join(RES, 'drawable/ic_launcher_monochrome.xml'), silhouette());
  }
  await browser.close();
})();
