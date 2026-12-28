/*
 * The picture behind the top of every page, moving as calm water does: the same picture (assets/ground.webp), each of its
 * points let up and down a few px by slow, long waves that cross it, so its lines drift and its colours stay where they
 * are. The graphics chip draws it (WebGL), 30 times a second, and only while it can be seen: not in the background, not
 * scrolled away, not under a dialog. Where there is no WebGL, or animations are off on the phone, the still picture
 * (css/app.css, .scene i) is there as before.
 */
(function (root) {
  'use strict';
  const HIGH = 6;      // px a point moves at most, up and down
  const EVERY = 1000 / 30, RISE = 4000; // ms between two pictures; ms the waves take to come up from still
  const VERTEX = 'attribute vec2 p; void main() { gl_Position = vec4(p, 0., 1.); }';
  // three waves of their own lengths, directions and pace, so they never repeat to the eye; the shade is .scene i's
  const FRAGMENT = `precision highp float;
    uniform sampler2D pic; uniform vec2 box; uniform float px, high, t, tall;
    void main() {
      vec2 q = vec2(gl_FragCoord.x, box.y - gl_FragCoord.y) / px;
      float w = .5 * sin(q.x * .0135 + q.y * .0045 - t * .50) + .32 * sin(q.x * .0085 - q.y * .0100 + t * .37)
        + .18 * sin(q.x * .0230 + q.y * .0075 - t * .71);
      float y = q.y + high * w * smoothstep(0., 48., q.y);
      float wide = box.x / px;
      vec3 c = texture2D(pic, vec2(q.x / wide, y / (wide * tall))).rgb;
      gl_FragColor = vec4(c * (.58 + .42 * min(1., q.x / wide / .75)), 1.);
    }`;
  let gl = null, canvas = null, at = {}, scene = null, sizes = null, looking = null, seen = true, going = 0, last = 0, clock = 0, off = false;
  let layer = null; // the dialogs' layer, hidden while none is open
  const calm = root.matchMedia ? root.matchMedia('(prefers-reduced-motion: reduce)') : { matches: false };

  function start(done) {
    const img = new Image();
    img.onload = () => {
      canvas = document.createElement('canvas');
      gl = canvas.getContext('webgl', { alpha: false, antialias: false, depth: false, stencil: false, powerPreference: 'low-power' });
      if (!gl) return give();
      const part = (type, text) => { const s = gl.createShader(type); gl.shaderSource(s, text); gl.compileShader(s); return s; };
      const prog = gl.createProgram();
      gl.attachShader(prog, part(gl.VERTEX_SHADER, VERTEX));
      gl.attachShader(prog, part(gl.FRAGMENT_SHADER, FRAGMENT));
      gl.linkProgram(prog);
      if (!gl.getProgramParameter(prog, gl.LINK_STATUS) || img.naturalHeight > gl.getParameter(gl.MAX_TEXTURE_SIZE)) return give();
      gl.useProgram(prog);
      gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
      gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW); // one triangle over it all
      const p = gl.getAttribLocation(prog, 'p');
      gl.enableVertexAttribArray(p); gl.vertexAttribPointer(p, 2, gl.FLOAT, false, 0, 0);
      gl.bindTexture(gl.TEXTURE_2D, gl.createTexture());
      gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGB, gl.RGB, gl.UNSIGNED_BYTE, img);
      for (const k of [gl.TEXTURE_WRAP_S, gl.TEXTURE_WRAP_T]) gl.texParameteri(gl.TEXTURE_2D, k, gl.CLAMP_TO_EDGE);
      for (const k of [gl.TEXTURE_MIN_FILTER, gl.TEXTURE_MAG_FILTER]) gl.texParameteri(gl.TEXTURE_2D, k, gl.LINEAR);
      for (const n of ['box', 'px', 'high', 't', 'tall']) at[n] = gl.getUniformLocation(prog, n);
      gl.uniform1f(at.tall, img.naturalHeight / img.naturalWidth);
      canvas.addEventListener('webglcontextlost', give); // the phone took the graphics back: the still picture again
      sizes = new ResizeObserver(size);
      looking = new IntersectionObserver((es) => { seen = es[es.length - 1].isIntersecting; go(); });
      layer = document.getElementById('layer');
      if (layer) new MutationObserver(go).observe(layer, { attributes: true, attributeFilter: ['hidden'] });
      done();
    };
    img.onerror = give;
    img.src = 'assets/ground.webp';
  }
  function give() {
    off = true;
    cancelAnimationFrame(going); going = 0;
    if (canvas) canvas.remove();
    if (sizes) { sizes.disconnect(); looking.disconnect(); }
  }
  function size() {
    if (!scene || !scene.clientWidth) return;
    const px = Math.min(root.devicePixelRatio || 1, 2), w = Math.round(scene.clientWidth * px), h = Math.round(scene.clientHeight * px);
    if (canvas.width !== w || canvas.height !== h) { canvas.width = w; canvas.height = h; }
    gl.viewport(0, 0, w, h);
    gl.uniform2f(at.box, w, h);
    gl.uniform1f(at.px, w / scene.clientWidth);
    draw();
  }
  function draw() {
    gl.uniform1f(at.high, HIGH * Math.min(1, clock / RISE));
    gl.uniform1f(at.t, clock / 1000);
    gl.drawArrays(gl.TRIANGLES, 0, 3);
  }
  const moving = () => !off && scene && scene.isConnected && seen && !document.hidden && !calm.matches && !(layer && !layer.hidden);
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
  let asked = false;
  function place() {
    if (off || calm.matches || !root.document) return;
    if (!canvas) { if (!asked) { asked = true; start(place); } return; }
    const to = document.querySelector('.page:not([hidden]) > .stage > .scene > i');
    if (to !== scene) {
      sizes.disconnect(); looking.disconnect();
      scene = to; seen = true;
      if (to) { to.appendChild(canvas); sizes.observe(to); looking.observe(to.parentNode); size(); }
    }
    go();
  }
  if (root.document) {
    document.addEventListener('visibilitychange', go);
    if (calm.addEventListener) calm.addEventListener('change', () => { if (calm.matches) { if (canvas) canvas.remove(); scene = null; } else place(); });
  }
  root.Waves = { place };
})(window);
