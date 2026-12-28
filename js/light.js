/*
 * The picture behind the top of every page, alive: worlds of light, teal with a rim of gold and an ember inside, come in
 * from the right, one along the top and one along the foot in turn, and go out at the left, bending as they go, under a
 * grain that stays still. It starts from the still picture (assets/ground.webp, drawn by tools/light.py with the same
 * figures) and has no end to jump back from. assets/ramp.png holds its colours. The graphics chip draws it (WebGL), 30
 * times a second, and only while it can be seen: not in the background, not scrolled away, not under a dialog. Where there
 * is no WebGL, or animations are off on the phone, the still picture (css/app.css, .scene i) is there instead.
 */
(function (root) {
  'use strict';
  const SPEED = 30;    // px a second to the left, on a phone 390 px wide
  const FAR = 1.7;     // how far the light bends on its way: 1 is about 30 px
  const PACE = 1.35;   // and how fast
  const EVERY = 1000 / 30, RISE = 5000; // ms between two pictures; ms it takes to come up from still
  const VERTEX = 'attribute vec2 p; void main() { gl_Position = vec4(p, 0., 1.); }';
  // in the picture's own units, 390 across and 850 down, as tools/light.py; the mix of the two and the grain are its too
  const FRAGMENT = `precision highp float;
    uniform sampler2D ramp; uniform vec2 box; uniform float far, t, gone;
    vec2 bend(vec2 q, float a, float b) { // a slow liquid drift, never the same twice to the eye
      return vec2(sin(q.y * .0125 + a) + .6 * sin(q.x * .0090 - b), sin(q.x * .0115 + b) + .6 * sin(q.y * .0100 - a * .7)) * 18.;
    }
    float world(vec2 q, vec2 c, float r) { // crisp ahead of it, melting behind
      c.x += 800. * floor((q.x - c.x) / 800. + .5);          // the nearest of the row, one every 800
      float n = floor(c.x / 800.), d = distance(q, c);       // each a little higher or lower than the last
      d += n == 0. ? 0. : 16. * sin(n * 2.4);
      return d > r ? .60 * exp(-pow((d - r) / (34. * (1. + .6 * (q.x - c.x) / max(d, 1.))), 1.3)) : .60 + .40 * (1. - exp((d - r) / 40.));
    }
    float hash(vec2 p) { vec3 k = fract(vec3(p.xyx) * .1031); k += dot(k, k.yzx + 33.33); return fract((k.x + k.y) * k.z); }
    float bell(vec2 p) { return (hash(p) + hash(p + 71.7) + hash(p + 143.1) - 1.5) * 2.; }
    void main() {
      vec2 at = vec2(gl_FragCoord.x, box.y - gl_FragCoord.y), q = at * 390. / box.x;
      vec2 a = q + far * bend(q, t * .43, t * .31), b = q + far * bend(q + 160., t * -.35, t * .47);
      float top = world(a + vec2(gone, 0.), vec2(70., -190.), 236. + far * 9. * sin(t * .37)) * (.55 + .45 * smoothstep(0., 200., a.x));
      float foot = world(b + vec2(gone, 0.), vec2(470., 330.), 170. + far * 11. * sin(t * .29 + 3.14159));
      float v = max(max(top, foot), .32 * exp(-pow((q.y - 150.) / 170., 2.))) * (.75 + .25 * smoothstep(0., 40., q.y));
      vec3 c = texture2D(ramp, vec2(v, .5)).rgb;
      float l = (c.r + c.g + c.b) / 3.;
      gl_FragColor = vec4(c + bell(at) * (.010 + .052 * smoothstep(.05, .42, l)), 1.);
    }`;
  let gl = null, canvas = null, at = {}, scene = null, sizes = null, looking = null, layer = null;
  let asked = false, off = false, seen = true, going = 0, last = 0, clock = 0;
  const calm = root.matchMedia ? root.matchMedia('(prefers-reduced-motion: reduce)') : { matches: false };

  const load = (src) => new Promise((yes, no) => { const i = new Image(); i.onload = () => yes(i); i.onerror = no; i.src = src; });
  function start(ramp) {
    canvas = document.createElement('canvas');
    gl = canvas.getContext('webgl', { alpha: false, antialias: false, depth: false, stencil: false, powerPreference: 'low-power' });
    if (!gl) return give();
    const part = (type, text) => { const s = gl.createShader(type); gl.shaderSource(s, text); gl.compileShader(s); return s; };
    const prog = gl.createProgram();
    gl.attachShader(prog, part(gl.VERTEX_SHADER, VERTEX));
    gl.attachShader(prog, part(gl.FRAGMENT_SHADER, FRAGMENT));
    gl.linkProgram(prog);
    if (!gl.getProgramParameter(prog, gl.LINK_STATUS)) return give();
    gl.useProgram(prog);
    gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW); // one triangle over it all
    const p = gl.getAttribLocation(prog, 'p');
    gl.enableVertexAttribArray(p); gl.vertexAttribPointer(p, 2, gl.FLOAT, false, 0, 0);
    gl.pixelStorei(gl.UNPACK_COLORSPACE_CONVERSION_WEBGL, gl.NONE); // figures, not colours
    gl.bindTexture(gl.TEXTURE_2D, gl.createTexture());
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGB, gl.RGB, gl.UNSIGNED_BYTE, ramp);
    for (const k of [gl.TEXTURE_WRAP_S, gl.TEXTURE_WRAP_T]) gl.texParameteri(gl.TEXTURE_2D, k, gl.CLAMP_TO_EDGE);
    for (const k of [gl.TEXTURE_MIN_FILTER, gl.TEXTURE_MAG_FILTER]) gl.texParameteri(gl.TEXTURE_2D, k, gl.LINEAR);
    for (const n of ['box', 'far', 't', 'gone']) at[n] = gl.getUniformLocation(prog, n);
    canvas.addEventListener('webglcontextlost', give); // the phone took the graphics back: the still picture again
    sizes = new ResizeObserver(size);
    looking = new IntersectionObserver((es) => { seen = es[es.length - 1].isIntersecting; go(); });
    layer = document.getElementById('layer'); // the dialogs' layer, hidden while none is open
    if (layer) new MutationObserver(go).observe(layer, { attributes: true, attributeFilter: ['hidden'] });
    place();
  }
  function give() {
    off = true;
    cancelAnimationFrame(going); going = 0;
    if (canvas) canvas.remove();
    if (sizes) { sizes.disconnect(); looking.disconnect(); }
  }
  function size() {
    if (!scene || !scene.clientWidth) return;
    const px = Math.min(root.devicePixelRatio || 1, 3), w = Math.round(scene.clientWidth * px), h = Math.round(scene.clientHeight * px);
    if (canvas.width !== w || canvas.height !== h) { canvas.width = w; canvas.height = h; }
    gl.viewport(0, 0, w, h);
    gl.uniform2f(at.box, w, h);
    draw();
  }
  function draw() {
    const k = Math.min(1, clock / RISE);
    gl.uniform1f(at.far, FAR * k * k * (3 - 2 * k));
    gl.uniform1f(at.t, clock / 1000 * PACE);
    gl.uniform1f(at.gone, SPEED / 1000 * (clock < RISE ? clock * clock / 2 / RISE : clock - RISE / 2)); // it sets off gently
    gl.drawArrays(gl.TRIANGLES, 0, 3);
  }
  const moving = () => !off && canvas && scene && scene.isConnected && seen && !document.hidden && !calm.matches && !(layer && !layer.hidden);
  function go() { if (!going && moving()) { last = 0; going = requestAnimationFrame(frame); } }
  function frame(now) {
    going = 0;
    if (!moving()) return;
    if (!last) last = now - EVERY;
    if (now - last >= EVERY - 4) { clock += Math.min(100, now - last); last = now; draw(); }
    going = requestAnimationFrame(frame);
  }
  /** Puts the moving picture behind the page that shows (there is one, and it goes with you from tab to tab), and starts
   *  or rests it; to call whenever the pages are drawn. */
  function place() {
    if (off || calm.matches) return;
    if (!asked) { asked = true; load('assets/ramp.png').then(start).catch(give); }
    if (!looking) return;
    const to = document.querySelector('.page:not([hidden]) > .stage > .scene > i');
    if (to !== scene) {
      sizes.disconnect(); looking.disconnect();
      scene = to; seen = true;
      if (to) { to.appendChild(canvas); sizes.observe(to); looking.observe(to.parentNode); size(); }
    }
    go();
  }
  document.addEventListener('visibilitychange', go);
  if (calm.addEventListener) calm.addEventListener('change', () => { if (calm.matches) { if (canvas) canvas.remove(); scene = null; } else place(); });
  root.Light = { place };
})(window);
