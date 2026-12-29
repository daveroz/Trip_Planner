/* Draws the still pictures of js/light.js, by its own shaders: assets/ground.webp (the silk behind every page's top)
 * and assets/veil-*.webp (the light on each section's total), for the first moment and for phones where it can't move.
 *
 *     node tools/light.js            (needs Playwright and its Chromium)
 */
'use strict';
const { chromium } = require('playwright');
const http = require('http'), fs = require('fs'), path = require('path');
const ROOT = path.join(__dirname, '..'), MOMENT = 20; // of the silk's time, in seconds: one that looks well still
const VEILS = ['flights', 'stays', 'food', 'transit', 'experiences', 'insurance']; // by --light, css/app.css

(async () => {
  const server = http.createServer((q, a) => {
    if (q.url === '/') return a.setHeader('content-type', 'text/html'), a.end('<!doctype html><script src="js/light.js"></script>');
    fs.readFile(path.join(ROOT, path.normalize(q.url)), (e, data) => { a.statusCode = e ? 404 : 200; a.end(data); });
  }).listen(0, '127.0.0.1');
  await new Promise((done) => server.once('listening', done));
  const browser = await chromium.launch({ args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader'] });
  const page = await browser.newPage();
  await page.addInitScript((v) => { Math.random = () => v / 900; }, MOMENT);
  await page.goto(`http://127.0.0.1:${server.address().port}/`);
  const save = async (name, row, w, h) => {
    const url = await page.evaluate(([row, w, h]) => window.Light.still(row, w, h), [row, w * 3, h * 3]); // a phone's 3 pixels to each
    fs.writeFileSync(path.join(ROOT, 'assets', name), Buffer.from(url.split(',')[1], 'base64'));
  };
  await save('ground.webp', 0, 390, 850);
  for (const [i, v] of VEILS.entries()) await save(`veil-${v}.webp`, i + 1, 346, 101);
  await browser.close();
  server.close();
})();
