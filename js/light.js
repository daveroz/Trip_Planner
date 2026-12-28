/*
 * The app's light, alive. Behind the top of every page, worlds of light, gold at a crisp edge and an ember inside, come in
 * from the right, one along the top and one along the foot in turn, and go out at the left, bending as they go; it has no
 * end to jump back from. The light on the open section's total stays where it is. Over both the grain lives, as a film's
 * does: new grains all the time, each fading into the next, so it shimmers and never flickers.
 * Each starts from its still picture (assets/ground.webp and veil.webp, drawn by tools/light.py with the same figures);
 * assets/ramp.png holds their colours, assets/veil.png the total's sweep. The graphics chip draws them (WebGL), 30 times a
 * second, and only while they can be seen: not in the background, not scrolled away, not under a dialog. Where there is no
 * WebGL, or animations are off on the phone, the still pictures (css/app.css) are there instead.
 */
(function (root) {
  'use strict';
  const SPEED = 30;    // px a second to the left, on a phone 390 px wide
  const FAR = 1.7;     // how far the light bends on its way: 1 is about 30 px
  const PACE = 1.35;   // and how fast
  const GRAIN = 11;    // new grains a second
  const EVERY = 1000 / 30, RISE = 5000; // ms between two pictures; ms it takes to come up from still
  const VERTEX = 'attribute vec2 p; void main() { gl_Position = vec4(p, 0., 1.); }';
  const GRAINS = `precision highp float;
    uniform sampler2D ramp, sweep; uniform vec2 box; uniform float px, far, t, gone, grain;
    float hash(vec3 p) { p = fract(p * .1031); p += dot(p, p.zyx + 31.32); return fract((p.x + p.y) * p.z); }
    float bell(vec2 p, float n) { return (hash(vec3(p, n)) + hash(vec3(p, n + 311.)) + hash(vec3(p, n + 623.)) - 1.5) * 2.; }
    vec4 film(float v, vec2 at) { // the light's colour, with its grain: strongest midway, faint in the dark
      vec3 c = texture2D(ramp, vec2(v, .5)).rgb;
      float n = floor(grain), k = smoothstep(0., 1., grain - n);
      float g = mix(bell(at, mod(n, 300.)), bell(at, mod(n + 1., 300.)), k) / sqrt(k * k + (1. - k) * (1. - k));
      return vec4(c + g * (.009 + .046 * smoothstep(.05, .42, (c.r + c.g + c.b) / 3.)), 1.);
    }
`;
  // in the picture's own units, 390 across and 850 down, as tools/light.py
  const WORLDS = GRAINS + `
    vec2 bend(vec2 q, float a, float b) { // a slow liquid drift, never the same twice to the eye
      return vec2(sin(q.y * .0125 + a) + .6 * sin(q.x * .0090 - b), sin(q.x * .0115 + b) + .6 * sin(q.y * .0100 - a * .7)) * 18.;
    }
    float world(vec2 q, vec2 c, float r) { // crisp all round, melting only behind
      c.x += 800. * floor((q.x - c.x) / 800. + .5);          // the nearest of the row, one every 800
      float n = floor(c.x / 800.), d = distance(q, c);       // each a little larger or smaller than the last
      float back = smoothstep(.25, 1., (q.x - c.x) / max(d, 1.));
      d += n == 0. ? 0. : 16. * sin(n * 2.4);
      return d > r ? .62 * exp(-pow((d - r) / (9. + 50. * back), 1.5)) : .62 + .38 * (1. - exp((d - r) / 34.));
    }
    void main() {
      vec2 at = vec2(gl_FragCoord.x, box.y - gl_FragCoord.y), q = at * 390. / box.x;
      vec2 a = q + far * bend(q, t * .43, t * .31), b = q + far * bend(q + 160., t * -.35, t * .47);
      float top = world(a + vec2(gone, 0.), vec2(70., -190.), 236. + far * 9. * sin(t * .37)) * (.55 + .45 * smoothstep(0., 200., a.x));
      float foot = world(b + vec2(gone, 0.), vec2(470., 330.), 170. + far * 11. * sin(t * .29 + 3.14159));
      gl_FragColor = film(max(max(top, foot), .32 * exp(-pow((q.y - 150.) / 170., 2.))) * (.75 + .25 * smoothstep(0., 40., q.y)), at);
    }`;
  // laid as css/app.css lays the still one (.pn-lead): a quarter wider than the card, from its top left
  const VEIL = GRAINS + `
    void main() {
      vec2 at = vec2(gl_FragCoord.x, box.y - gl_FragCoord.y);
      gl_FragColor = film(texture2D(sweep, at / px / vec2(max(box.x / px * 1.25, 436.), max(box.y / px, 220.))).r, at);
    }`;
  const calm = root.matchMedia ? root.matchMedia('(prefers-reduced-motion: reduce)') : { matches: false };
  const load = (src) => new Promise((yes, no) => { const i = new Image(); i.onload = () => yes(i); i.onerror = no; i.src = src; });
  let layer = null; // the dialogs' layer, hidden while none is open

  /** A living picture: `where` finds the element it lies in, on the page that shows; `names` are its pictures. */
  function picture(where, fragment, names) {
    let gl = null, canvas = null, at = {}, home = null, sizes = null, looking = null;
    let asked = false, off = false, seen = true, going = 0, last = 0, clock = 0;
    function start(pictures) {
      canvas = document.createElement('canvas');
      gl = canvas.getContext('webgl', { alpha: false, antialias: false, depth: false, stencil: false, powerPreference: 'low-power' });
      if (!gl) return give();
      const part = (type, text) => { const s = gl.createShader(type); gl.shaderSource(s, text); gl.compileShader(s); return s; };
      const prog = gl.createProgram();
      gl.attachShader(prog, part(gl.VERTEX_SHADER, VERTEX));
      gl.attachShader(prog, part(gl.FRAGMENT_SHADER, fragment));
      gl.linkProgram(prog);
      if (!gl.getProgramParameter(prog, gl.LINK_STATUS)) return give();
      gl.useProgram(prog);
      gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
      gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW); // one triangle over it all
      const p = gl.getAttribLocation(prog, 'p');
      gl.enableVertexAttribArray(p); gl.vertexAttribPointer(p, 2, gl.FLOAT, false, 0, 0);
      gl.pixelStorei(gl.UNPACK_COLORSPACE_CONVERSION_WEBGL, gl.NONE); // figures, not colours
      pictures.forEach((img, i) => {
        gl.activeTexture(gl.TEXTURE0 + i);
        gl.bindTexture(gl.TEXTURE_2D, gl.createTexture());
        gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGB, gl.RGB, gl.UNSIGNED_BYTE, img);
        for (const k of [gl.TEXTURE_WRAP_S, gl.TEXTURE_WRAP_T]) gl.texParameteri(gl.TEXTURE_2D, k, gl.CLAMP_TO_EDGE);
        for (const k of [gl.TEXTURE_MIN_FILTER, gl.TEXTURE_MAG_FILTER]) gl.texParameteri(gl.TEXTURE_2D, k, gl.LINEAR);
        gl.uniform1i(gl.getUniformLocation(prog, names[i][0]), i);
      });
      for (const n of ['box', 'px', 'far', 't', 'gone', 'grain']) at[n] = gl.getUniformLocation(prog, n);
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
    function size() {
      if (!home || !home.clientWidth) return;
      const px = Math.min(root.devicePixelRatio || 1, 3), w = Math.round(home.clientWidth * px), h = Math.round(home.clientHeight * px);
      if (canvas.width !== w || canvas.height !== h) { canvas.width = w; canvas.height = h; }
      gl.viewport(0, 0, w, h);
      gl.uniform2f(at.box, w, h);
      gl.uniform1f(at.px, px);
      draw();
    }
    function draw() {
      const k = Math.min(1, clock / RISE);
      gl.uniform1f(at.far, FAR * k * k * (3 - 2 * k));
      gl.uniform1f(at.t, clock / 1000 * PACE);
      gl.uniform1f(at.gone, SPEED / 1000 * (clock < RISE ? clock * clock / 2 / RISE : clock - RISE / 2)); // it sets off gently
      gl.uniform1f(at.grain, clock / 1000 * GRAIN);
      gl.drawArrays(gl.TRIANGLES, 0, 3);
    }
    const moving = () => !off && canvas && home && home.isConnected && seen && !document.hidden && !calm.matches && !(layer && !layer.hidden);
    function go() { if (!going && moving()) { last = 0; going = requestAnimationFrame(frame); } }
    function frame(now) {
      going = 0;
      if (!moving()) return;
      if (!last) last = now - EVERY;
      if (now - last >= EVERY - 4) { clock += Math.min(100, now - last); last = now; draw(); }
      going = requestAnimationFrame(frame);
    }
    function place() {
      if (off || calm.matches) return;
      if (!asked) { asked = true; Promise.all(names.map(([, src]) => load(src))).then(start).catch(give); }
      if (!looking) return;
      const to = document.querySelector(where);
      if (to !== home) {
        sizes.disconnect(); looking.disconnect();
        home = to; seen = true;
        if (to) { to.appendChild(canvas); sizes.observe(to); looking.observe(to.parentNode); size(); }
      }
      go();
    }
    const rest = () => { if (canvas) canvas.remove(); home = null; };
    return { place, go, rest };
  }

  const pictures = [
    picture('.page:not([hidden]) > .stage > .scene > i', WORLDS, [['ramp', 'assets/ramp.png']]),
    picture('.page:not([hidden]) .pn-lead > .veil', VEIL, [['ramp', 'assets/ramp.png'], ['sweep', 'assets/veil.png']]),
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
