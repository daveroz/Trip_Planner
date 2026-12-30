/*
 * The app's light, alive. Behind the top of every page it is silk: long folds falling side by side, blue, then a
 * line of soft yellow, then gold in their heart (opposite colours never touch), swaying where they are, each at its
 * own pace, so it never repeats. On the open section's total two soft swirls in its section's colour sway where they are,
 * quieter behind the words. Over both lies the grain of Paper's Grain Gradient (vendor/paper): it gives
 * the light a little more or less, as spray does, with a few specks of the next colour, and holds still while the light moves under it.
 * So it is drawn once for each size, and only the light 30 times a second.
 * The thick bars have a light and a grain of their own, painted once and still (bars, below).
 * The living ones come in over their still pictures (assets/ground.webp and veil-*.webp, made of these same shaders by
 * tools/light.js). All is drawn with WebGL, and only while it can be seen: not in the background, not scrolled away,
 * not under a dialog. Where the phone can't, or its animations are off, the still pictures (css/app.css) are there instead.
 */
(function (root) {
  'use strict';
  const EVERY = 1000 / 30; // ms between two pictures
  // what each light is, from none to the most: the page's silk, near black, navy to blue, a line of soft yellow, gold in the heart of a
  // fold and dark again; then each section's, by --light (css/app.css), through its colour in the trip's bar and back
  const HEAT = [[0, '#050911'], [.20, '#08142A'], [.31, '#11356A'], [.395, '#3A78BE'], [.43, '#A3C0BC'], [.47, '#FFE08E'], [.55, '#F8C660'], [.635, '#BE8322'], [.74, '#5C3A0C'], [.85, '#140D05']];
  const COLOURS = [HEAT, ...[
    ['#121921', '#1C2734', '#3A516B', '#93AECD', '#648BB8', '#263546', '#121921'], // flights, navy
    ['#1C120C', '#2B1C12', '#593925', '#B89279', '#996340', '#3A2618', '#1C120C'], // stays, sand
    ['#1F1D11', '#302E1B', '#635F38', '#C4BF90', '#AAA360', '#413E24', '#1F1D11'], // food, olive
    ['#0A1716', '#102422', '#214B47', '#74A8A2', '#39827A', '#16312E', '#0A1716'], // transit, spruce
    ['#24181E', '#38252E', '#734D5F', '#D8A9BF', '#C784A4', '#4C323E', '#24181E'], // experiences, plum
    ['#191816', '#272622', '#514E46', '#AFAAA1', '#8C8679', '#35332E', '#191816'], // insurance, stone
  ].map((row) => [HEAT[0], ...row.map((c, i) => [[.18, .34, .50, .62, .75, .90, 1][i], c])])];
  /** A row of COLOURS as one continuous blend, 256 steps, smoothed so that no colour leaves a ring. */
  function blend(row) {
    const stops = COLOURS[row].map(([at, c]) => [at, ...[1, 3, 5].map((i) => parseInt(c.slice(i, i + 2), 16))]), soft = row ? .0356 : .0309;
    const at = (x, k) => {
      const n = stops.findIndex((s) => s[0] >= x);
      if (n < 1) return n ? stops[stops.length - 1][k] : stops[0][k];
      const [a, b] = [stops[n - 1], stops[n]];
      return a[k] + (b[k] - a[k]) * (x - a[0]) / (b[0] - a[0]);
    };
    const out = new Uint8Array(256 * 4).fill(255);
    for (let i = 0; i < 256; i++) for (let k = 0; k < 3; k++) {
      let sum = 0, all = 0;
      for (let d = -3; d <= 3; d += .1) { const w = Math.exp(-d * d / 2); all += w; sum += w * at(i / 255 + d * soft, k + 1); }
      out[i * 4 + k] = Math.round(sum / all);
    }
    return out;
  }
  const HEAD = `#version 300 es
    precision highp float; precision highp int;
    uniform vec2 box;
  `;
  const VERTEX = `#version 300 es
    in vec2 p; void main() { gl_Position = vec4(p, 0., 1.); }`;

  // The grain, and that it moves the light along its colours (film, below), are from Paper Shaders 0.0.84's grain-gradient, Copyright 2026 Paper,
  // Apache License 2.0 (vendor/paper/LICENSE). Changed here: the grain is worked out once, into a picture; the shapes are our own.
  const GRAIN = HEAD + `
    uniform sampler2D noise; uniform float wide; out vec4 o; // wide: the picture's width in its own units
    vec2 rotate(vec2 uv, float th) { return mat2(cos(th), sin(th), -sin(th), cos(th)) * uv; }
    vec3 permute(vec3 x) { return mod(((x * 34.) + 1.) * x, 289.); }
    float snoise(vec2 v) {
      const vec4 C = vec4(.211324865405187, .366025403784439, -.577350269189626, .024390243902439);
      vec2 i = floor(v + dot(v, C.yy)), x0 = v - i + dot(i, C.xx), i1 = (x0.x > x0.y) ? vec2(1., 0.) : vec2(0., 1.);
      vec4 x12 = x0.xyxy + C.xxzz; x12.xy -= i1; i = mod(i, 289.);
      vec3 p = permute(permute(i.y + vec3(0., i1.y, 1.)) + i.x + vec3(0., i1.x, 1.));
      vec3 m = max(.5 - vec3(dot(x0, x0), dot(x12.xy, x12.xy), dot(x12.zw, x12.zw)), 0.); m = m * m; m = m * m;
      vec3 x = 2. * fract(p * C.www) - 1., h = abs(x) - .5, a0 = x - floor(x + .5);
      m *= 1.79284291400159 - .85373472095314 * (a0 * a0 + h * h);
      return 130. * dot(m, vec3(a0.x * x0.x + h.x * x0.y, a0.yz * x12.xz + h.yz * x12.yw));
    }
    float randomR(vec2 p) { return texture(noise, fract(floor(p) / 100. + .5)).r; }
    float valueNoiseR(vec2 st) {
      vec2 i = floor(st), f = fract(st), u = f * f * (3. - 2. * f);
      return mix(mix(randomR(i), randomR(i + vec2(1., 0.)), u.x), mix(randomR(i + vec2(0., 1.)), randomR(i + vec2(1.)), u.x), u.y);
    }
    float fbm(vec2 n) { float a = .2, all = 0.; for (int i = 0; i < 3; i++) { n = rotate(n, .3); all += valueNoiseR(n) * a; n *= 1.99; a *= .6; } return all; }
    void main() {
      vec2 g = vec2(gl_FragCoord.x, box.y - gl_FragCoord.y) * wide / box.x * 1.25; // the specks' size: more is finer
      float base = snoise(g * .5);
      float edge = base * snoise(g * .2) - fbm(.002 * g + 10.) - fbm(.003 * g);
      float specks = .75 * base - fbm(.001 * g) - fbm(rotate(.4 * g, 2.));
      o = vec4(clamp(edge * .25 + .5, 0., 1.), clamp(specks, 0., 1.), 0., 1.);
    }`;
  const FILM = HEAD + `
    uniform float t; uniform sampler2D grain, ramp; out vec4 o;
    vec3 film(float v) { // the light's colour, where the grain gives it a little more or less light, or a speck of the next colour
      vec2 g = texelFetch(grain, ivec2(gl_FragCoord.xy), 0).rg;
      v += .06 * ((g.x - .5) * 4. + .32) + .2 * (g.y - .026); // about its mean, so the light stays as it is
      return texture(ramp, vec2(v * (255. / 256.) + .5 / 256., .5)).rgb;
    }
`;
  // two soft swirls over the whole card, swaying where they are; its units are 346 across and 101 down
  const VEIL = FILM + `
    float swirl(vec2 q, vec4 a, vec4 s) { // from a.xy to a.zw, rising as an S; s: its peak, its soft edge, its longer melt, how far it curls
      float u = (q.x - a.x) / (a.z - a.x), k = clamp(u, 0., 1.), lean = ((a.w - a.y) * 6. * k * (1. - k) + 6.2832 * s.w * cos(6.2832 * k)) / (a.z - a.x);
      float d = (q.y - mix(a.y, a.w, k * k * (3. - 2. * k)) - s.w * sin(6.2832 * k)) / sqrt(1. + lean * lean);
      float on = smoothstep(-.05, .35, u) * (1. - smoothstep(.7, 1.08, u)), w = 1. + .8 * (1. - on);
      return s.x * on * exp(-pow(abs(d) / ((d > 0. ? s.y : s.z) * w), d > 0. ? 1.7 : 1.4));
    }
    void main() {
      vec2 at = vec2(gl_FragCoord.x, box.y - gl_FragCoord.y), q = at * 346. / box.x; q.y *= 101. / (box.y * 346. / box.x);
      vec2 a = q + vec2(12. * sin(t * .31 + q.y * .02), 7. * sin(t * .43 + q.x * .013) + 3. * sin(t * .29 - q.x * .021));
      vec2 b = q + vec2(12. * sin(t * .27 + 2. - q.y * .02), 7. * sin(t * .37 + 1.7 + q.x * .012) + 3. * sin(t * .33 + q.x * .023));
      float v = 0.;
      v = max(swirl(a, vec4(20., -10., 450., 66.), vec4(.61, 24., 42., -20.)), swirl(b, vec4(-110., 34., 330., 112.), vec4(.58, 23., 42., 18.)));
      v *= mix(.68, 1., smoothstep(215., 320., q.x)) * (1. - .4 * smoothstep(58., 78., q.y)); // quieter behind the words and the bar
      o = vec4(film(v), 1.);
    }`;

  // the silk behind the page's top, in units of 390 across: long folds falling side by side, each with its own sway (at the
  // pace of the totals' swirls: once in 15 to 26 seconds), width
  // and light, lit as the totals' swirls are: softly ended under it, melting longer over it
  const SILK = FILM + `
    float hash(vec3 p) { p = fract(p * .1031); p += dot(p, p.zyx + 31.32); return fract((p.x + p.y) * p.z); }
    float silk(vec2 q) {
      vec2 r = vec2(q.x * .921 + q.y * .389, q.y * .921 - q.x * .389); // x along the folds, y across them
      float v = 0., first = floor(r.y / 118.);
      for (int n = -1; n < 4; n++) { // the ones near enough to be seen here
        float i = first + float(n), h = hash(vec3(i + 20., 3., 7.)), g = hash(vec3(i + 20., 9., 2.));
        float a = r.x * (.0085 + .003 * h) + 6.28 * g + t * (.29 + .14 * h), b = r.x * .0047 + 2.6 * i - t * .24;
        float lean = 20. * (.0085 * cos(a) + .0037 * cos(b));
        float d = (r.y - (i + .35 * (h - .5)) * 118. - 20. * (sin(a) + .8 * sin(b))) / sqrt(1. + lean * lean);
        float on = .42 + .58 * (.5 + .5 * sin(r.x * .0105 + 4. * g + 1.9 * i + t * .31));
        v = max(v, (.5 + .16 * g) * on * exp(-pow(abs(d) / (d > 0. ? 30. * (.8 + .5 * h) : 62. * (.8 + .5 * g)), d > 0. ? 1.7 : 1.4)));
      }
      return .10 + .92 * v;
    }
    void main() {
      vec2 at = vec2(gl_FragCoord.x, box.y - gl_FragCoord.y), q = at * 390. / box.x;
      o = vec4(film(silk(q)) * (.66 + .34 * smoothstep(14., 50., q.y)), 1.); // quieter behind the clock
    }`;

  const calm = root.matchMedia ? root.matchMedia('(prefers-reduced-motion: reduce)') : { matches: false };
  const load = (src) => new Promise((yes, no) => { const i = new Image(); i.onload = () => yes(i); i.onerror = no; i.src = src; });
  let layer = null; // the dialogs' layer, hidden while none is open

  /** What draws in one WebGL context: programs by their text, their figures by name, and pictures. */
  function tools(gl) {
    const part = (type, text) => { const s = gl.createShader(type); gl.shaderSource(s, text); gl.compileShader(s); return s; };
    gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW); // one triangle over it all
    gl.enableVertexAttribArray(0); gl.vertexAttribPointer(0, 2, gl.FLOAT, false, 0, 0);
    gl.pixelStorei(gl.UNPACK_COLORSPACE_CONVERSION_WEBGL, gl.NONE); // figures, not colours
    function program(text) {
      const prog = gl.createProgram(), at = {};
      gl.attachShader(prog, part(gl.VERTEX_SHADER, VERTEX));
      gl.attachShader(prog, part(gl.FRAGMENT_SHADER, text));
      gl.bindAttribLocation(prog, 0, 'p');
      gl.linkProgram(prog);
      if (!gl.getProgramParameter(prog, gl.LINK_STATUS)) throw new Error('no program');
      /** Draws with these figures: a number, a pair, or a picture. */
      return (values) => {
        gl.useProgram(prog);
        for (const [name, v] of Object.entries(values)) {
          if (!(name in at)) at[name] = gl.getUniformLocation(prog, name);
          if (v instanceof WebGLTexture) { const u = name === 'grain' ? 1 : 0; gl.activeTexture(gl.TEXTURE0 + u); gl.bindTexture(gl.TEXTURE_2D, v); gl.uniform1i(at[name], u); }
          else if (typeof v === 'number') gl.uniform1f(at[name], v);
          else gl.uniform2fv(at[name], v);
        }
        gl.drawArrays(gl.TRIANGLES, 0, 3);
      };
    }
    /** A picture, a blend's 256 steps, or an empty one of this size to draw into. */
    function image(img, w, h) {
      const t = gl.createTexture();
      gl.activeTexture(gl.TEXTURE0); gl.bindTexture(gl.TEXTURE_2D, t);
      if (img instanceof Uint8Array) gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, 256, 1, 0, gl.RGBA, gl.UNSIGNED_BYTE, img);
      else if (img) gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, img);
      else gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, w, h, 0, gl.RGBA, gl.UNSIGNED_BYTE, null);
      for (const k of [gl.TEXTURE_WRAP_S, gl.TEXTURE_WRAP_T]) gl.texParameteri(gl.TEXTURE_2D, k, gl.CLAMP_TO_EDGE);
      for (const k of [gl.TEXTURE_MIN_FILTER, gl.TEXTURE_MAG_FILTER]) gl.texParameteri(gl.TEXTURE_2D, k, img ? gl.LINEAR : gl.NEAREST);
      return t;
    }
    /** The grain for a picture so many units wide: drawn when its size is new, kept while it isn't. */
    function grain(noise, wide) {
      const show = program(GRAIN), from = image(noise), onto = gl.createFramebuffer();
      let made = null, size = '';
      return (box) => {
        if (size === box.join()) return made;
        size = box.join();
        if (made) gl.deleteTexture(made);
        made = image(null, box[0], box[1]);
        gl.bindFramebuffer(gl.FRAMEBUFFER, onto);
        gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.COLOR_ATTACHMENT0, gl.TEXTURE_2D, made, 0);
        show({ noise: from, wide, box });
        gl.bindFramebuffer(gl.FRAMEBUFFER, null);
        return made;
      };
    }
    return { program, image, grain };
  }

  /** The total's light, in its section's colours. */
  function veil(gl, [noise]) {
    const { program, image, grain } = tools(gl), show = program(VEIL), film = grain(noise, 346), ramps = {};
    let row = 1;
    return {
      /** Takes the colours of the section it lies on (--light, css/app.css); whether they are new. */
      wear(home) { const was = row; row = +getComputedStyle(home).getPropertyValue('--light') || 1; return row !== was; },
      draw: (clock, box) => show({ grain: film(box), ramp: ramps[row] = ramps[row] || image(blend(row)), box, t: clock / 1000 }),
    };
  }

  /** The silk: it begins at some other moment each time. */
  function silk(gl, [noise]) {
    const { program, image, grain } = tools(gl), show = program(SILK), film = grain(noise, 390), ramp = image(blend(0)), from = Math.random() * 900;
    return { draw: (clock, box) => show({ grain: film(box), ramp, box, t: from + clock / 1000 }) };
  }

  /** A living picture: `where` finds the element it lies in, on the page that shows; `make` draws it from its pictures. */
  function picture(where, make, names) {
    let gl = null, canvas = null, art = null, home = null, sizes = null, looking = null;
    let asked = false, off = false, seen = true, going = 0, last = 0, clock = 0;
    function start(pictures) {
      canvas = document.createElement('canvas');
      gl = canvas.getContext('webgl2', { alpha: false, antialias: false, depth: false, stencil: false, powerPreference: 'low-power' });
      if (!gl) return give();
      art = make(gl, pictures); // throws where the phone can't: the still picture stays
      canvas.addEventListener('webglcontextlost', give); // the phone took the graphics back: the still picture again
      sizes = new ResizeObserver(size);
      looking = new IntersectionObserver((es) => { seen = es[es.length - 1].isIntersecting; go(); });
      place();
      if (canvas.animate) canvas.animate([{ opacity: 0 }, { opacity: 1 }], { duration: 700, easing: 'ease' }); // over the still picture
    }
    function give() {
      off = true;
      cancelAnimationFrame(going); going = 0;
      if (canvas) canvas.remove();
      if (sizes) { sizes.disconnect(); looking.disconnect(); }
    }
    const draw = () => art.draw(clock, [canvas.width, canvas.height]);
    function size() {
      if (off || !home || !home.clientWidth) return;
      const px = Math.min(root.devicePixelRatio || 1, 3);
      const w = Math.round(home.clientWidth * px), h = Math.round(home.clientHeight * px);
      if (canvas.width !== w || canvas.height !== h) { canvas.width = w; canvas.height = h; }
      gl.viewport(0, 0, w, h);
      draw();
    }
    const moving = () => !off && art && home && home.isConnected && seen && !document.hidden && !calm.matches && !(layer && !layer.hidden);
    function go() { if (!going && moving()) { last = 0; going = requestAnimationFrame(frame); } }
    function frame(now) {
      going = 0;
      if (!moving()) return;
      if (!last) last = now - EVERY;
      if (now - last >= EVERY - 4) { clock += Math.min(66, now - last); last = now; draw(); }
      going = requestAnimationFrame(frame);
    }
    function place() {
      if (off || calm.matches) return;
      if (!asked) { asked = true; Promise.all(names.map(load)).then(start).catch(give); }
      if (!looking) return;
      const to = document.querySelector(where), other = to && art.wear && art.wear(to);
      if (to !== home) {
        sizes.disconnect(); looking.disconnect();
        home = to; seen = true;
        if (to) { to.appendChild(canvas); sizes.observe(to); looking.observe(to.parentNode); size(); }
      } else if (other) draw();
      go();
    }
    const rest = () => { if (canvas) canvas.remove(); home = null; };
    return { place, go, rest };
  }

  const pictures = [
    picture('.page:not([hidden]) > .stage > .scene > i', silk, ['vendor/paper/noise.png']),
    picture('.page:not([hidden]) .pn-lead > .veil', veil, ['vendor/paper/noise.png']),
  ];
  const go = () => pictures.forEach((x) => x.go());

  /*
   * The thick bars (lit() in js/app.js): each part is lit from its left in its own colour and dark toward its right, where a
   * line in that colour ends it, with a sprayed grain of the light's own steps, its brightest specks soft yellow. Each is painted
   * once, at its very size, and again only when its size or colour changes, so nothing moves and nothing runs.
   */
  const rgb = (c) => [1, 3, 5].map((i) => parseInt(c.slice(i, i + 2), 16));
  const sizes = new WeakMap(); // each part's, in the screen's pixels
  function paint(el) {
    const [w, h] = sizes.get(el) || [], key = `${el.dataset.c} ${w} ${h}`;
    if (!w || !h || !el.dataset.c) return;
    const canvas = el.firstElementChild || el.appendChild(document.createElement('canvas'));
    if (canvas.painted === key) return;
    canvas.painted = key;
    canvas.width = w; canvas.height = h;
    const pen = canvas.getContext('2d'), own = rgb(el.dataset.c), full = Math.max(...own) > 195 ? .9 : 1; // the palest let down a little
    const yellow = [255, 224, 142], steps = [...[.1, .17, .36, .74 * full, full].map((k) => own.map((x) => x * k)), own.map((x, i) => x * .6 + yellow[i] * .4), yellow, yellow];
    const out = pen.createImageData(w, h), line = w - Math.max(1, Math.round(h / 12)); // 1.3 of the bar's 16 px
    for (let y = 0; y < h; y++) {
      let seed = (y + 1) * 7919, speck = 0; // by row, so a part that grows keeps its grain
      const chance = () => { seed = (seed + 0x6D2B79F5) | 0; let k = Math.imul(seed ^ seed >>> 15, 1 | seed); k = k + Math.imul(k ^ k >>> 7, 61 | k) ^ k; return ((k ^ k >>> 14) >>> 0) / 4294967296; };
      for (let x = 0; x < w; x++) {
        const light = 14 * (.05 + .265 * Math.pow(1 - x / w, 1.25)), grain = chance() + chance() + chance() - 1.5;
        speck = chance() < .05 ? chance() : speck * .45;
        const v = Math.min(6.9, Math.max(0, light + grain * .55 + speck * 1.5 * light / 4.4)), i = v | 0, at = (y * w + x) * 4;
        for (let k = 0; k < 3; k++) out.data[at + k] = x >= line ? own[k] * full : steps[i][k] + (steps[i + 1][k] - steps[i][k]) * (v - i);
        out.data[at + 3] = 255;
      }
    }
    pen.putImageData(out, 0, 0);
  }
  const sized = root.ResizeObserver && new ResizeObserver((all) => {
    for (const { target, contentRect: r, devicePixelContentBoxSize: d } of all) {
      const px = root.devicePixelRatio || 1;
      const own = d ? [d[0].inlineSize, d[0].blockSize] : [0, 0]; // to the pixel, a wide page's zoom in it (css/app.css)
      sizes.set(target, [Math.max(own[0], Math.round(r.width * px)), Math.max(own[1], Math.round(r.height * px))]);
      paint(target);
    }
  });
  function bars() {
    if (!sized) return; // the plain light (css/app.css)
    for (const el of document.querySelectorAll('.lit[data-c]')) {
      if (sizes.has(el)) paint(el); // perhaps another colour; another size is told of
      else { sizes.set(el, []); try { sized.observe(el, { box: 'device-pixel-content-box' }); } catch (e) { sized.observe(el); } }
    }
  }

  /** Paints the bars, puts the living pictures on the page that shows (they go with you from tab to tab), and starts or rests them; to
   *  call whenever the pages are drawn. */
  function place() {
    if (!layer && (layer = document.getElementById('layer'))) new MutationObserver(go).observe(layer, { attributes: true, attributeFilter: ['hidden'] });
    pictures.forEach((x) => x.place());
    bars();
  }
  document.addEventListener('visibilitychange', go);
  if (calm.addEventListener) calm.addEventListener('change', () => { if (calm.matches) pictures.forEach((x) => x.rest()); else place(); });
  /** One still picture, as a data URL (tools/light.js): the page's for row 0, else the total's in that row's colours. */
  async function still(row, w, h) {
    const canvas = Object.assign(document.createElement('canvas'), { width: w, height: h }), gl = canvas.getContext('webgl2', { alpha: false });
    const art = (row ? veil : silk)(gl, [await load('vendor/paper/noise.png')]);
    if (row) { const home = document.body.appendChild(document.createElement('i')); home.style.setProperty('--light', row); art.wear(home); home.remove(); }
    gl.viewport(0, 0, w, h);
    art.draw(0, [w, h]);
    return canvas.toDataURL('image/webp', .86);
  }
  root.Light = { place, still };
})(window);
