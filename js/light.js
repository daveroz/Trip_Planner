/*
 * The app's light, alive. Behind the top of every page it is ink in a real fluid (a small simulation of one, on the
 * graphics chip): arcs, gold at a crisp edge and an ember inside, and long sweeps come in from the right, each of a size, a
 * height and at a distance picked by chance, and a current takes them to the left while the fluid's own eddies, stirred
 * by chance too, bend and fold them. So it never repeats. On the open section's total two soft
 * swirls in its colour sway where they are, quieter behind the words. Over
 * both the grain lives, as a film's does: new grains all the time, each fading into the next, so it shimmers and never
 * flickers.
 * Each starts from its still picture (assets/ground.webp and veil-*.webp, drawn by tools/light.py with the same figures);
 * assets/ramp.png holds their colours. All is drawn with WebGL, 30 times a second, and
 * only while it can be seen: not in the background, not scrolled away, not under a dialog. Where the phone can't, or its
 * animations are off, the still pictures (css/app.css) are there instead.
 */
(function (root) {
  'use strict';
  const SPEED = 38;    // the current, px a second to the left, on a phone 390 px wide
  const STIR = .78;     // how hard the fluid is stirred
  const GRAIN = 11;    // new grains a second
  const EVERY = 1000 / 30, RISE = 4000; // ms between two pictures; ms it takes to come up from still
  const VERTEX = 'attribute vec2 p; void main() { gl_Position = vec4(p, 0., 1.); }';
  const FILM = `precision highp float;
    uniform sampler2D ramp; uniform float grain, row; // row: whose colours, of the ramp's 7
    float hash(vec3 p) { p = fract(p * .1031); p += dot(p, p.zyx + 31.32); return fract((p.x + p.y) * p.z); }
    float bell(vec2 p, float n) { return (hash(vec3(p, n)) + hash(vec3(p, n + 311.)) + hash(vec3(p, n + 623.)) - 1.5) * 2.; }
    vec4 film(float v, vec2 at, float dim) { // the light's colour, with its grain: strongest midway, faint in the dark
      vec3 c = texture2D(ramp, vec2(v, (row + .5) / 7.)).rgb * dim;
      float n = floor(grain), k = smoothstep(0., 1., grain - n);
      float g = mix(bell(at, mod(n, 300.)), bell(at, mod(n + 1., 300.)), k) / sqrt(k * k + (1. - k) * (1. - k));
      return vec4(c + g * (.009 + .046 * smoothstep(.05, .42, (c.r + c.g + c.b) / 3.)), 1.);
    }
`;
  // two soft swirls over the whole card, swaying where they are; its units are 346 across and 101 down (tools/light.py's)
  const VEIL = FILM + `
    uniform vec2 box; uniform float t;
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
      gl_FragColor = film(v, at, 1.);
    }`;

  /*
   * The fluid, in the picture's own units, 390 across (tools/light.py's): it reaches 60 past the left and the top, and to
   * 590 at the right, where the light comes in from GATE on, out of sight. Its velocity is kept on a coarse grid, the ink
   * on a fine one. Stam's stable fluids: carry the velocity, push it, take out what would squeeze it, carry the ink.
   */
  const REACH = [650, 540], FROM = [-60, -60], GATE = 430, COARSE = [130, 108], FINE = [650, 540], SHAPES = 8, STIRS = 5;
  const SPACE = `precision highp float;
    const vec2 reach = vec2(${REACH.join('., ')}.), from = vec2(${FROM.join('., ')}.); const float gate = ${GATE}.;
    uniform vec2 cells; uniform float dt, wind;
    vec2 here() { return gl_FragCoord.xy / cells * reach + from; }
    vec2 on(vec2 q) { return (q - from) / reach; }
`;
  const FLOW = SPACE + `
    uniform sampler2D flow, ink; uniform vec4 stir[${STIRS}]; uniform float wide[${STIRS}];
    void main() {
      vec2 q = here(), u = texture2D(flow, on(q)).xy;
      u = texture2D(flow, on(q - dt * (u - vec2(wind, 0.)))).xy * exp(-dt * .22);
      for (int i = 0; i < ${STIRS}; i++) { vec2 d = (q - stir[i].xy) / wide[i]; u += dt * stir[i].zw * exp(-dot(d, d)); }
      u.y -= dt * 16. * (texture2D(ink, on(q)).r - .25);     // what is hot rises a little
      gl_FragColor = vec4(u * (1. - smoothstep(gate - 30., gate + 40., q.x)), 0., 1.); // still water at the gate
    }`;
  const SIDES = `
    vec2 one = 1. / cells, c = gl_FragCoord.xy * one, x = vec2(one.x, 0.), y = vec2(0., one.y);`;
  const SQUEEZE = SPACE + `uniform sampler2D flow; void main() {` + SIDES + `
      gl_FragColor = vec4(.5 * (texture2D(flow, c + x).x - texture2D(flow, c - x).x + texture2D(flow, c + y).y - texture2D(flow, c - y).y), 0., 0., 1.); }`;
  const PRESS = SPACE + `uniform sampler2D press, squeeze; void main() {` + SIDES + `
      gl_FragColor = vec4(.25 * (texture2D(press, c + x).x + texture2D(press, c - x).x + texture2D(press, c + y).x + texture2D(press, c - y).x - texture2D(squeeze, c).x), 0., 0., 1.); }`;
  const EASE = SPACE + `uniform sampler2D flow, press; void main() {` + SIDES + `
      gl_FragColor = vec4(texture2D(flow, c).xy - .5 * vec2(texture2D(press, c + x).x - texture2D(press, c - x).x, texture2D(press, c + y).x - texture2D(press, c - y).x), 0., 1.); }`;
  const INK = SPACE + `
    uniform sampler2D flow, ink; uniform vec4 shape[${SHAPES}]; uniform vec2 kind[${SHAPES}]; uniform float fresh;
    float arc(vec2 q, vec4 s) { // x, y, radius: crisp all round, melting only behind it
      float d = distance(q, s.xy), r = s.z, back = smoothstep(.25, 1., (q.x - s.x) / max(d, 1.));
      return d > r ? .62 * exp(-pow((d - r) / (9. + 50. * back), 1.5)) : .62 + .38 * (1. - exp((d - r) / 34.));
    }
    float sweep(vec2 q, vec4 s, float peak) { // middle, length, y at its left and at its right: crisp under it, a long melt over it
      float u = (q.x - s.x) / s.y + .5, k = clamp(u, 0., 1.), lean = (s.w - s.z) / s.y * 6. * k * (1. - k);
      float d = (q.y - mix(s.z, s.w, k * k * (3. - 2. * k))) / sqrt(1. + lean * lean);
      float o = smoothstep(0., .38, u) * (1. - smoothstep(.72, 1., u)), w = 1. + 1.2 * (1. - o);
      return peak * o * (d > 0. ? exp(-pow(d / (11. * w), 2.)) : exp(-pow(-d / (62. * w), 1.35)));
    }
    float coming(vec2 q) {
      float v = 0.;
      for (int i = 0; i < ${SHAPES}; i++) {
        if (kind[i].x > 1.5) v = max(v, sweep(q, shape[i], kind[i].y)); else if (kind[i].x > .5) v = max(v, arc(q, shape[i]));
      }
      return v;
    }
    float carried(vec2 q) { // Catmull-Rom, kept within its neighbours: the edges stay crisp all the way across
      vec2 p = on(q) * cells - .5, i = floor(p), f = p - i, w0 = f * (-.5 + f * (1. - .5 * f)), w1 = 1. + f * f * (-2.5 + 1.5 * f);
      vec2 w2 = f * (.5 + f * (2. - 1.5 * f)), w3 = f * f * (-.5 + .5 * f), w = w1 + w2;
      vec2 a = (i - .5) / cells, b = (i + .5 + w2 / w) / cells, c = (i + 2.5) / cells;
      float m = texture2D(ink, b).r;
      float v = (texture2D(ink, vec2(b.x, a.y)).r * w.x * w0.y + texture2D(ink, vec2(a.x, b.y)).r * w0.x * w.y + m * w.x * w.y
        + texture2D(ink, vec2(c.x, b.y)).r * w3.x * w.y + texture2D(ink, vec2(b.x, c.y)).r * w.x * w3.y)
        / (w.x * w0.y + w0.x * w.y + w.x * w.y + w3.x * w.y + w.x * w3.y);
      vec2 l = (i + .5) / cells, h = (i + 1.5) / cells;
      float p0 = texture2D(ink, l).r, p1 = texture2D(ink, vec2(h.x, l.y)).r, p2 = texture2D(ink, vec2(l.x, h.y)).r, p3 = texture2D(ink, h).r;
      v = clamp(v, min(min(p0, p1), min(p2, p3)), max(max(p0, p1), max(p2, p3)));
      vec2 o = on(q), x = vec2(1.5 / cells.x, 0.), y = vec2(0., 1.5 / cells.y); // it spreads a little, so nothing is drawn out to a wire
      return v + dt * 1.6 * (texture2D(ink, o + x).r + texture2D(ink, o - x).r + texture2D(ink, o + y).r + texture2D(ink, o - y).r - 4. * texture2D(ink, o).r);
    }
    void main() {
      vec2 q = here(), was = q - dt * (texture2D(flow, on(q)).xy - vec2(wind, 0.));
      gl_FragColor = vec4(fresh > .5 || q.x > gate ? coming(q) : was.x > gate ? coming(was - vec2(dt * wind, 0.)) : carried(was), 0., 0., 1.);
    }`;
  const SHOW = FILM + SPACE.replace('precision highp float;', '') + `
    uniform sampler2D ink; uniform vec2 box;
    void main() {
      vec2 at = vec2(gl_FragCoord.x, box.y - gl_FragCoord.y), q = at * 390. / box.x;
      float v = max(texture2D(ink, on(q)).r, .30 * exp(-pow((q.y - 150.) / 170., 2.)));
      gl_FragColor = film(v, at, .66 + .34 * smoothstep(14., 50., q.y)); // quieter behind the clock
    }`;
  const chance = (a, b) => a + (b - a) * Math.random();

  const calm = root.matchMedia ? root.matchMedia('(prefers-reduced-motion: reduce)') : { matches: false };
  const load = (src) => new Promise((yes, no) => { const i = new Image(); i.onload = () => yes(i); i.onerror = no; i.src = src; });
  let layer = null; // the dialogs' layer, hidden while none is open

  /** What draws in one WebGL context: programs by their text, their figures by name, and textures. */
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
      /** Draws with these figures: a number, a list (its name says of how many: "stir4"), or a texture. */
      return (values) => {
        gl.useProgram(prog);
        let unit = 0;
        for (const [key, v] of Object.entries(values)) {
          const [, name, n] = /^(.*?)([1-4]?)$/.exec(key);
          if (!(name in at)) at[name] = gl.getUniformLocation(prog, name);
          if (v instanceof WebGLTexture) { gl.activeTexture(gl.TEXTURE0 + unit); gl.bindTexture(gl.TEXTURE_2D, v); gl.uniform1i(at[name], unit++); }
          else if (typeof v === 'number') gl.uniform1f(at[name], v);
          else gl[`uniform${n || v.length}fv`](at[name], v);
        }
        gl.drawArrays(gl.TRIANGLES, 0, 3);
      };
    }
    function texture(fill) {
      const t = gl.createTexture();
      gl.activeTexture(gl.TEXTURE0); gl.bindTexture(gl.TEXTURE_2D, t);
      fill();
      for (const k of [gl.TEXTURE_WRAP_S, gl.TEXTURE_WRAP_T]) gl.texParameteri(gl.TEXTURE_2D, k, gl.CLAMP_TO_EDGE);
      for (const k of [gl.TEXTURE_MIN_FILTER, gl.TEXTURE_MAG_FILTER]) gl.texParameteri(gl.TEXTURE_2D, k, gl.LINEAR);
      return t;
    }
    const image = (img) => texture(() => gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGB, gl.RGB, gl.UNSIGNED_BYTE, img));
    return { program, texture, image };
  }

  /** The total's light, in its section's colours. */
  function veil(gl, [ramp]) {
    const { program, image } = tools(gl), show = program(VEIL), r = image(ramp);
    let row = 1;
    return {
      /** Takes the colours of the section it lies on (--light, css/app.css); whether they are new. */
      wear(home) { const was = row; row = +getComputedStyle(home).getPropertyValue('--light') || 1; return row !== was; },
      step() {},
      draw: (clock, box) => show({ ramp: r, row, box, t: clock / 1000, grain: clock / 1000 * GRAIN }),
    };
  }

  /** The fluid and the light in it. */
  function fluid(gl, [ramp]) {
    if (!gl.getExtension('EXT_color_buffer_float') && !gl.getExtension('EXT_color_buffer_half_float')) throw new Error('no fine figures');
    const { program, texture, image } = tools(gl), r = image(ramp);
    const board = ([w, h]) => { // a grid of figures that can be drawn on
      const t = texture(() => gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA16F, w, h, 0, gl.RGBA, gl.HALF_FLOAT, null)), f = gl.createFramebuffer();
      gl.bindFramebuffer(gl.FRAMEBUFFER, f);
      gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.COLOR_ATTACHMENT0, gl.TEXTURE_2D, t, 0);
      if (gl.checkFramebufferStatus(gl.FRAMEBUFFER) !== gl.FRAMEBUFFER_COMPLETE) throw new Error('no board');
      gl.clearColor(0, 0, 0, 1); gl.clear(gl.COLOR_BUFFER_BIT);
      return { t, f, w, h };
    };
    const two = (size) => { let a = board(size), b = board(size); return { get t() { return a.t; }, get next() { return b; }, turn() { [a, b] = [b, a]; } }; };
    const run = { flow: program(FLOW), squeeze: program(SQUEEZE), press: program(PRESS), ease: program(EASE), ink: program(INK), show: program(SHOW) };
    const flow = two(COARSE), press = two(COARSE), ink = two(FINE), squeeze = board(COARSE);
    const onto = (to, go, values) => { gl.bindFramebuffer(gl.FRAMEBUFFER, to.f); gl.viewport(0, 0, to.w, to.h); go(Object.assign({ cells: [to.w, to.h] }, values)); };

    // what comes, in two rows, over the page's card and at its foot; the first two are the still picture's
    let gone = 0;
    const coming = [{ kind: 2, x: 230, s: [640, 130, -20], peak: .74, end: 550 }, { kind: 1, x: 470, s: [330, 170, 0], peak: 1, end: 640 }];
    const rows = [{ next: 550, sweeps: .7 }, { next: 640, sweeps: .35 }];
    function arrive() {
      for (let i = coming.length; i--;) if (coming[i].end - gone < GATE - 60) coming.splice(i, 1);
      rows.forEach((row, foot) => {
        while (row.next - gone < REACH[0] + 200 && coming.length < SHAPES) {
          const at = row.next + chance(40, 330);
          let c;
          if (Math.random() < row.sweeps) {
            const long = chance(420, 760), low = foot ? chance(300, 400) : chance(60, 190), up = foot ? chance(90, 260) : chance(70, 200);
            c = { kind: 2, x: at + long / 2, s: Math.random() < .72 ? [long, low, low - up] : [long, low - up, low], peak: chance(.62, .82), end: at + long };
          } else {
            const wide = chance(95, 185);
            c = { kind: 1, x: at + wide, s: [foot ? chance(300, 370) : chance(8, 44) - wide, wide, 0], peak: 1, end: at + wide * 2 };
          }
          coming.push(c); row.next = c.end;
        }
      });
    }
    // and what stirs it: slow pushes, each somewhere, some way, for a while
    const stirs = Array.from({ length: STIRS }, () => ({ left: 0 }));
    function stir(dt) {
      for (const s of stirs) {
        if ((s.left -= dt) <= 0) {
          const way = chance(0, Math.PI * 2), hard = chance(26, 62) * STIR;
          Object.assign(s, { x: chance(20, 430), y: chance(-40, 380), fx: Math.cos(way) * hard, fy: Math.sin(way) * hard, turn: chance(-.7, .7), wide: chance(45, 105), all: chance(2, 5.5) });
          s.left = s.all;
        }
        const c = Math.cos(s.turn * dt), n = Math.sin(s.turn * dt);
        [s.fx, s.fy] = [s.fx * c - s.fy * n, s.fx * n + s.fy * c]; s.x -= SPEED * .6 * dt;
      }
    }
    function pour(dt, wind, fresh) {
      const shape = new Float32Array(SHAPES * 4), kind = new Float32Array(SHAPES * 2);
      coming.forEach((c, i) => { shape.set([c.x - gone, ...c.s], i * 4); kind.set([c.kind, c.peak], i * 2); });
      onto(ink.next, run.ink, { flow: flow.t, ink: ink.t, dt, wind, fresh, shape4: shape, kind2: kind }); ink.turn();
    }
    pour(0, 0, 1);
    return {
      step(clock, ms) {
        const dt = ms / 1000, k = Math.min(1, clock / RISE), up = k * k * (3 - 2 * k), wind = SPEED * up;
        gone += wind * dt;
        arrive(); stir(dt);
        onto(flow.next, run.flow, { flow: flow.t, ink: ink.t, dt, wind, wide1: new Float32Array(stirs.map((s) => s.wide)),
          stir4: new Float32Array(stirs.flatMap((s) => { const e = up * Math.sin(Math.PI * s.left / s.all); return [s.x, s.y, s.fx * e, s.fy * e]; })) }); flow.turn();
        onto(squeeze, run.squeeze, { flow: flow.t });
        for (let i = 0; i < 18; i++) { onto(press.next, run.press, { press: press.t, squeeze: squeeze.t }); press.turn(); }
        onto(flow.next, run.ease, { flow: flow.t, press: press.t }); flow.turn();
        pour(dt, wind, 0);
      },
      draw(clock, box) {
        gl.bindFramebuffer(gl.FRAMEBUFFER, null); gl.viewport(0, 0, box[0], box[1]);
        run.show({ ramp: r, row: 0, ink: ink.t, box, grain: clock / 1000 * GRAIN });
      },
    };
  }

  /** A living picture: `where` finds the element it lies in, on the page that shows; `make` draws it from its pictures. */
  function picture(where, make, names) {
    let gl = null, canvas = null, art = null, home = null, sizes = null, looking = null, px = 1;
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
      px = Math.min(root.devicePixelRatio || 1, 3);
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
      if (now - last >= EVERY - 4) { const ms = Math.min(66, now - last); clock += ms; last = now; art.step(clock, ms); draw(); }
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
    picture('.page:not([hidden]) > .stage > .scene > i', fluid, ['assets/ramp.png']),
    picture('.page:not([hidden]) .pn-lead > .veil', veil, ['assets/ramp.png']),
  ];
  const go = () => pictures.forEach((x) => x.go());
  /** Puts the living pictures on the page that shows (they go with you from tab to tab), and starts or rests them; to
   *  call whenever the pages are drawn. */
  function place() {
    if (!layer && (layer = document.getElementById('layer'))) new MutationObserver(go).observe(layer, { attributes: true, attributeFilter: ['hidden'] });
    pictures.forEach((x) => x.place());
  }
  document.addEventListener('visibilitychange', go);
  if (calm.addEventListener) calm.addEventListener('change', () => { if (calm.matches) pictures.forEach((x) => x.rest()); else place(); });
  root.Light = { place };
})(window);
