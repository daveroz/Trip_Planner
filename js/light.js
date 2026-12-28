/*
 * The app's light, alive. Behind the top of every page it is silk, hung as a loose curtain and gently moved by the wind: its
 * tall folds, gold where they catch the light, bend, swell and sway as a breeze runs through them to the left, led by
 * chance that changes slowly, so it never repeats. On the open section's total two soft swirls in its colour sway where
 * they are, quieter behind the words. Over both the grain lives, as a film's does: new grains all the time, each fading
 * into the next, so it shimmers and never flickers.
 * Each comes in over its still picture (assets/ground.webp and veil-*.webp, drawn by tools/light.py with the same
 * figures); assets/ramp.png holds their colours. All is drawn with WebGL, 30 times a second, and only while it can be
 * seen: not in the background, not scrolled away, not under a dialog. Where the phone can't, or its animations are off,
 * the still pictures (css/app.css) are there instead.
 */
(function (root) {
  'use strict';
  const GRAIN = 11;    // new grains a second
  const EVERY = 1000 / 30; // ms between two pictures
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

  // the silk behind the page's top, in units of 390 across: the wind blows to the left
  const SILK = FILM + `
    uniform vec2 box; uniform float t;
    float some(vec3 p) { // soft chance, -1 to 1, that changes slowly from place to place and with time
      vec3 i = floor(p), f = p - i; f = f * f * f * (f * (f * 6. - 15.) + 10.);
      vec2 o = vec2(0., 1.);
      return 2. * mix(mix(mix(hash(i), hash(i + o.yxx), f.x), mix(hash(i + o.xyx), hash(i + o.yyx), f.x), f.y),
        mix(mix(hash(i + o.xxy), hash(i + o.yxy), f.x), mix(hash(i + o.xyy), hash(i + 1.), f.x), f.y), f.z) - 1.;
    }
    vec2 turn(vec2 q, float a) { return vec2(q.x * cos(a) + q.y * sin(a), q.y * cos(a) - q.x * sin(a)); } // x along the folds, y across them
    float ridge(float u, float fine) { return pow(.5 + .5 * sin(6.2832 * u), fine); }
    float silk(vec2 q) { // a loose curtain: tall folds that bend, swell and sway as the breeze runs through from the right
      float sway = some(vec3((q.x + t * 22.) / 420., 3., t * .10));
      vec2 r = turn(q, .98 + .20 * sway * smoothstep(-80., 340., q.y));
      vec2 b = vec2(q.x + t * 20., q.y);                      // the breeze
      float billow = some(vec3(b.x / 250., b.y / 150. + b.x / 600., t * .11)), slack = some(vec3(b.x / 140. + 7., b.y / 110., t * .15 + 4.));
      float u = (r.y - t * 5.) / 150. + .68 * billow + .16 * slack;
      float gleam = .5 + .5 * some(vec3(b.x / 210. + 30., b.y / 150., t * .13 + 11.));
      float big = ridge(u, 2.5), fine = ridge(u * 2.3 + .3 + .5 * slack, 3.);
      return .15 + .56 * big * (.4 + .6 * gleam) + .09 * fine * (1. - big);
    }
    void main() {
      vec2 at = vec2(gl_FragCoord.x, box.y - gl_FragCoord.y), q = at * 390. / box.x;
      gl_FragColor = film(clamp(silk(q), 0., 1.), at, .66 + .34 * smoothstep(14., 50., q.y)); // quieter behind the clock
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
          if (v instanceof WebGLTexture) { gl.activeTexture(gl.TEXTURE0); gl.bindTexture(gl.TEXTURE_2D, v); gl.uniform1i(at[name], 0); }
          else if (typeof v === 'number') gl.uniform1f(at[name], v);
          else gl.uniform2fv(at[name], v);
        }
        gl.drawArrays(gl.TRIANGLES, 0, 3);
      };
    }
    function image(img) {
      const t = gl.createTexture();
      gl.activeTexture(gl.TEXTURE0); gl.bindTexture(gl.TEXTURE_2D, t);
      gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGB, gl.RGB, gl.UNSIGNED_BYTE, img);
      for (const k of [gl.TEXTURE_WRAP_S, gl.TEXTURE_WRAP_T]) gl.texParameteri(gl.TEXTURE_2D, k, gl.CLAMP_TO_EDGE);
      for (const k of [gl.TEXTURE_MIN_FILTER, gl.TEXTURE_MAG_FILTER]) gl.texParameteri(gl.TEXTURE_2D, k, gl.LINEAR);
      return t;
    }
    return { program, image };
  }

  /** The total's light, in its section's colours. */
  function veil(gl, [ramp]) {
    const { program, image } = tools(gl), show = program(VEIL), r = image(ramp);
    let row = 1;
    return {
      /** Takes the colours of the section it lies on (--light, css/app.css); whether they are new. */
      wear(home) { const was = row; row = +getComputedStyle(home).getPropertyValue('--light') || 1; return row !== was; },
      draw: (clock, box) => show({ ramp: r, row, box, t: clock / 1000, grain: clock / 1000 * GRAIN }),
    };
  }

  /** The silk: it begins at some other moment each time. */
  function silk(gl, [ramp]) {
    const { program, image } = tools(gl), show = program(SILK), r = image(ramp), from = Math.random() * 900;
    return { draw: (clock, box) => show({ ramp: r, row: 0, box, t: from + clock / 1000, grain: clock / 1000 * GRAIN }) };
  }

  /** A living picture: `where` finds the element it lies in, on the page that shows; `make` draws it from its pictures. */
  function picture(where, make, names) {
    let gl = null, canvas = null, art = null, home = null, sizes = null, looking = null;
    let asked = false, off = false, seen = true, going = 0, last = 0, clock = 0;
    function start(pictures) {
      canvas = document.createElement('canvas');
      gl = canvas.getContext('webgl', { alpha: false, antialias: false, depth: false, stencil: false, powerPreference: 'low-power' });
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
    picture('.page:not([hidden]) > .stage > .scene > i', silk, ['assets/ramp.png']),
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
