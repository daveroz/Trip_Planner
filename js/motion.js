/*
 * The planner's motion, after the car's lights and its start-up: lines drawn out from the middle, bars lighting up
 * from the left, the figure counting up, pages rising from the bottom, a light opening along the top and gliding along
 * the tab bar, a light running once round a round button; and beside the lights, a screen putting itself together one
 * piece at a time (see "a screen assembling itself"). All of it with the Web Animations API, so the page's redraws
 * (js/morph.js rewrites attributes) never cut an animation short, and every animation ends where the page already is:
 * nothing is left applied afterwards. With "reduce motion" on, nothing moves and numbers show straight away.
 */
(function (root) {
  const EASE = 'cubic-bezier(.2,.8,.2,1)';
  // an ease-out (quadratic) whose end isn't drawn out: what moves with it looks still only in its last few frames, so
  // a chart and a figure that end together are seen to end together, when they should
  const LAND = 'cubic-bezier(.5,1,.89,1)';
  const land = (t) => 1 - (1 - t) * (1 - t);
  const still = () => root.matchMedia && root.matchMedia('(prefers-reduced-motion: reduce)').matches;

  /*
   * The clock. Motion that answers a tap counts its delays from the tap itself (`at`; the app gives the moment the
   * finger touched), so the time the page takes to redraw, longer on a slow phone, comes out of the motion instead of
   * being added to it: a start-up still ends when it should. Without a tap, motion starts with the first frame it is
   * drawn in, the count-ups too.
   */
  let zero = null, held = null;
  /** Runs `fn`, timing all the motion it starts from the moment `t` (performance.now()'s clock, as an event's timeStamp). */
  function at(t, fn) {
    const before = zero;
    zero = isFinite(t) && t > 0 && t <= performance.now() ? t : null;
    try { fn(); } finally { zero = before; }
  }
  /*
   * Held motion, for what is still below the fold: what `fn` starts waits at its first frame (a figure at nothing)
   * until the returned function is called, and then plays from that moment, its delays and all.
   */
  function hold(fn) {
    const before = held, mine = [];
    held = mine;
    try { fn(); } finally { held = before; }
    return () => mine.forEach((go) => go());
  }
  function run(el, frames, o) {
    const a = el.animate(frames, o);
    if (held) { a.pause(); held.push(() => a.playState === 'paused' && a.play()); } // one cancelled meanwhile stays so
    else if (zero != null && root.document && document.timeline) a.startTime = zero; // the same clock as performance.now()
    return a;
  }

  /** Plays keyframes on an element after cancelling what it was playing; holds the first frame through any delay. */
  function play(el, frames, o) {
    if (!el || !el.animate || still()) return null;
    for (const a of el.getAnimations ? el.getAnimations() : []) if (!o || !o.pseudoElement || a.effect && a.effect.pseudoElement === o.pseudoElement) a.cancel();
    return run(el, frames, Object.assign({ easing: EASE, fill: 'backwards' }, o));
  }
  const fadeIn = [{ opacity: 0 }, { opacity: 1 }];
  const lightUp = [{ opacity: 0, filter: 'blur(4px)' }, { opacity: 1, filter: 'blur(0)' }];

  // ---------------------------------------------------------------- numbers that count up
  const counts = new Set();
  const FRAME = 17; // ms, one frame at 60 Hz
  /*
   * A row's amount holds the room its last figure takes from the start: growing from "0", it would take room from the
   * words beside it, and they would wrap onto another line midway and make the page jump. Exactly that room: its digits aren't
   * all as wide, so a figure on the way can be a pixel wider than the last.
   */
  const roomOf = (el) => el.closest && el.closest('.value, .sp-val');
  function keepRoom(el, format) {
    const box = roomOf(el), last = +el.dataset.n;
    if (!box || !isFinite(last)) return;
    el.textContent = format(last);
    box.style.minWidth = box.style.maxWidth = '';
    box.style.minWidth = box.style.maxWidth = `${box.getBoundingClientRect().width}px`;
  }
  function drop(c) {
    counts.delete(c);
    const box = roomOf(c.el);
    if (box) box.style.minWidth = box.style.maxWidth = '';
  }
  /** Counts an element's figure up from nothing (or from `was`, the figure it showed before); it reads its target from
   *  data-n each frame, so a redraw midway is fine. */
  function countUp(el, format, delay, duration, was) {
    if (!el) return;
    for (const c of counts) if (c.el === el) drop(c);
    if (still()) return;
    keepRoom(el, format);
    const base = isFinite(was) ? +was : 0;
    // from the tap, or else from the first frame, as the animations beside it start
    const c = { el, format, base, from: held ? null : zero, delay: delay || 0, t0: null, dur: duration || 1000 };
    el.textContent = format(base);
    // held, it counts once let go, unless a redraw has put the figure back meanwhile
    if (held) held.push(() => { if (el.isConnected && el.textContent === format(base)) { counts.add(c); tick(); } });
    else { counts.add(c); tick(); }
  }
  let ticking = false;
  function tick() {
    if (ticking) return;
    ticking = true;
    let prev = 0;
    requestAnimationFrame(function frame(now) {
      const gap = prev ? Math.max(FRAME, now - prev) : FRAME; // how far off the next frame is likely to be
      prev = now;
      for (const c of counts) {
        const live = c.el.isConnected ? +c.el.dataset.n : NaN;
        if (!isFinite(live)) { drop(c); continue; }
        if (c.t0 == null) c.t0 = (c.from != null ? c.from : now) + c.delay;
        // the last figure is shown on the frame before the end, never on one after it
        const t = now + gap >= c.t0 + c.dur ? 1 : Math.max(0, (now - c.t0) / c.dur), k = land(t);
        c.el.textContent = c.format(c.base + (live - c.base) * k);
        if (t >= 1) drop(c);
      }
      if (counts.size) requestAnimationFrame(frame); else ticking = false;
    });
  }

  // ---------------------------------------------------------------- the summary's start-up
  /*
   * What one more day and one more person would add light up and count up; the bar of before you go and while you're
   * there lights up from the left, part after part; its key and the money there come in. Each starts when its own
   * `SUM` time comes, and the counts and every part of the bar land together at SETTLED after the tap, so the page is
   * seen to settle at once. The plan's total settles at the same moment, so the two pages' start-ups last as long as
   * each other.
   */
  const SETTLED = 1200;
  // figures land this much before what moves beside them, so their last digit is never seen to change after it has stopped
  const EARLY = 40;
  const SUM = { words: 120, count: 300, keys: 420 };
  function summary(root, format) {
    if (!root) return;
    for (const w of root.querySelectorAll('.om-cell .lbl, .om-note')) play(w, fadeIn, { duration: 300, easing: 'ease', delay: SUM.words });
    for (const f of root.querySelectorAll('.om-fig')) play(f, lightUp, { duration: 390, easing: 'ease', delay: SUM.count });
    for (const f of root.querySelectorAll('.om-n')) countUp(f, format, SUM.count, SETTLED - EARLY - SUM.count);
    lightBar(root.querySelectorAll('.sp-bar span'), 'page');
    Array.from(root.querySelectorAll('.sp-key')).forEach((k, i) => play(k, fadeIn, { duration: 300, easing: 'ease', delay: SUM.keys + i * 40 }));
  }

  // ---------------------------------------------------------------- the start-up of the plan's total
  /*
   * The figure lights up and counts up; the bar of where the money goes lights up from the left, part after part, as
   * the summary's does; the key and the strip under it come in. The count and every part of the bar land together at
   * SETTLED, as the summary's do, so the plan's start-up ends 1.2 s after the tap.
   */
  const TOTAL = { words: 120, fig: 300, keys: 420, strip: 480 };
  function total(root, format) {
    if (!root) return;
    for (const w of root.querySelectorAll('.tt-lbl, .tt-head .unit')) play(w, fadeIn, { duration: 300, easing: 'ease', delay: TOTAL.words });
    const fig = root.querySelector('.tt-fig');
    play(fig, lightUp, { duration: 390, easing: 'ease', delay: TOTAL.fig });
    countUp(fig, format, TOTAL.fig, SETTLED - EARLY - TOTAL.fig);
    play(root.querySelector('.tt-swap'), fadeIn, { duration: 300, easing: 'ease', delay: TOTAL.fig + 60 });
    lightBar(root.querySelectorAll('.tt-bar span'), 'page');
    Array.from(root.querySelectorAll('.tt-keys > span')).forEach((k, i) => play(k, fadeIn, { duration: 300, easing: 'ease', delay: TOTAL.keys + i * 40 }));
    for (const w of root.querySelectorAll('.tt-cell .lbl')) play(w, fadeIn, { duration: 300, easing: 'ease', delay: TOTAL.strip });
    for (const v of root.querySelectorAll('.tt-val')) {
      play(v, lightUp, { duration: 360, easing: 'ease', delay: TOTAL.strip + 40 });
      countUp(v, format, TOTAL.strip + 40, SETTLED - EARLY - TOTAL.strip - 40);
    }
  }

  // ---------------------------------------------------------------- pages
  /** Blocks rise into place one after another. */
  function rise(els, delay) {
    Array.from(els || []).forEach((el, i) => play(el, [{ opacity: 0, transform: 'translateY(14px)' }, { opacity: 1, transform: 'none' }], { duration: 560, delay: (delay || 0) + i * 45 }));
  }
  /** A page rises from the bottom as it fades in, its blocks following one after another. */
  function pageIn(page) {
    if (!page) return;
    // on a page with a picture behind its top (.stage), the picture stays where it is and what stands on it rises
    const stage = page.querySelector(':scope > .stage'), up = { opacity: 0, transform: 'translateY(28px)' };
    play(page, stage ? [{ opacity: 0 }, { opacity: 1 }] : [up, { opacity: 1, transform: 'none' }], { duration: 520 });
    rise(Array.from(page.children).flatMap((el) => (el === stage ? Array.from(el.children).filter((c) => !c.classList.contains('scene')) : [el])).slice(0, 12), 0);
  }
  /** The light opening along the top from the chosen tab (`origin`, a fraction of the width), and gliding along the
   *  tab bar from the last one. */
  function navigate(sweep, glide, from, to, count, origin) {
    if (sweep) {
      sweep.style.transformOrigin = `${(origin == null ? (to + 0.5) / count : origin) * 100}% 50%`;
      play(sweep, [{ transform: 'scaleX(0)', opacity: 1 }, { transform: 'scaleX(1)', opacity: 1, offset: 0.6 }, { transform: 'scaleX(1)', opacity: 0 }], { duration: 720 });
    }
    if (glide) {
      play(glide, [{ transform: `translateX(${from * 100}%)`, opacity: 0 }, { opacity: 1, offset: 0.15 }, { transform: `translateX(${to * 100}%)`, opacity: 1, offset: 0.7 },
        { transform: `translateX(${to * 100}%)`, opacity: 0 }], { duration: 900, easing: 'ease' });
    }
  }

  // ---------------------------------------------------------------- controls
  /** A round button dips, and a light runs once round its ring. */
  function ring(btn) {
    if (!btn) return;
    play(btn, [{ transform: 'scale(.88)' }, { transform: 'scale(1)' }], { duration: 300 });
    play(btn, [{ opacity: 1, transform: 'rotate(-90deg)' }, { opacity: 1, offset: 0.75 }, { opacity: 0, transform: 'rotate(270deg)' }],
      { duration: 760, easing: 'ease-out', pseudoElement: '::after' });
  }
  /** A number rolls up into place. */
  function roll(el) { play(el, [{ opacity: 0, transform: 'translateY(12px)' }, { opacity: 1, transform: 'none' }], { duration: 420 }); }

  // ---------------------------------------------------------------- charts
  // a duration in ms, or for each bar its own: (i) => ms
  const lasting = (duration, i, ms) => typeof duration === 'function' ? duration(i) : duration || ms;
  /** How every chart starts, in its own colours all along: it is whole a little past halfway, and rests. */
  const open = (from, whole) => [from, { ...whole, offset: 0.55 }, whole];
  /** Bars open one after another, left to right. One with a grain (.lit) is uncovered instead of stretched, so its grain holds still
   *  and is there from the start; the line it ends in goes along its edge. */
  function ignite(spans, delay, step, duration) {
    Array.from(spans).forEach((s, i) => {
      const o = { duration: lasting(duration, i, 760), easing: LAND, delay: (delay || 0) + i * (step == null ? 110 : step) };
      if (!s.classList.contains('lit')) { play(s, open({ transform: 'scaleX(0)' }, { transform: 'scaleX(1)' }), o); return; }
      play(s, open({ clipPath: 'inset(0 100% 0 0)' }, { clipPath: 'inset(0 0 0 0)' }), o);
      play(s, open({ opacity: 1, transform: 'translateX(-100%)' }, { opacity: 1, transform: 'none' }), { ...o, pseudoElement: '::after' });
    });
  }
  /*
   * Every chart starts at the same speed (Nova visual rules, chapter 11): with its page from 380 ms, landing at SETTLED;
   * with a section just picked from 160, landing at 900; scrolled into view, at once, in 700. A bar's parts light at most
   * 80 ms apart, all within the first half; thin bars down a page at most 40 apart, all within 360.
   */
  const SPEED = { page: [380, SETTLED], panel: [160, 900], seen: [0, 700] };
  /** The parts of one bar light up from the left, part after part, all landing together. `when` is one of SPEED's. */
  function lightBar(parts, when) {
    const n = parts.length, [from, end] = SPEED[when], step = Math.min(80, (end - from) / 2 / Math.max(1, n));
    ignite(parts, from, step, (i) => end - from - i * step);
  }
  /** How long the thin bar `i` of `n` down a page waits after the first. */
  const thinWait = (i, n) => i * Math.min(40, 360 / Math.max(1, n));
  /** One thin bar lights up the same way, `wait` ms after the first. */
  function lightThin(bar, when, wait) {
    const [from, end] = SPEED[when];
    ignite([bar], from + (wait || 0), 0, end - from - (wait || 0));
  }

  // ---------------------------------------------------------------- a screen assembling itself
  /*
   * The second language, beside the lights: a screen puts itself together top to bottom, one piece at a time. A title
   * wipes in behind a soft edge, brightening as it goes; small type lights up before its figure; a big figure comes into
   * focus as it counts; the rows, tiles and cells of a list arrive one after another; a filled button grows out from its
   * centre. These move other elements than the lights do, so neither cuts the other short, and like them they end where the page already is.
   */
  const many = (x) => (!x ? [] : x.nodeType ? [x] : Array.from(x));
  const SOFT = 'linear-gradient(90deg, #000 40%, rgb(0 0 0 / 0) 60%)';
  const MASK = root.CSS && CSS.supports && CSS.supports('mask-image', SOFT) ? 'mask' : 'webkitMask';
  /** A title wipes in from the left behind a soft edge, from dim to its own colour. */
  function wipe(el, delay, duration) {
    const at = (pos, o) => ({ [MASK + 'Image']: SOFT, [MASK + 'Size']: '250% 100%', [MASK + 'Position']: pos, [MASK + 'Repeat']: 'no-repeat', opacity: o });
    many(el).forEach((t) => play(t, [at('100% 0', 0.3), at('0% 0', 1)], { duration: duration || 620, easing: LAND, delay: delay || 0 }));
  }
  /** Small type lights up one after another: from nothing, through dim, to its own colour. */
  function light(els, delay, step) {
    many(els).forEach((el, i) => play(el, [{ opacity: 0 }, { opacity: 0.4, offset: 0.4 }, { opacity: 1 }],
      { duration: 380, easing: 'linear', delay: (delay || 0) + i * (step == null ? 60 : step) }));
  }
  /** A figure comes into focus: blurred and dim, then sharp. */
  function focus(els, delay, duration) {
    many(els).forEach((el) => play(el, [{ filter: 'blur(6px)', opacity: 0.25 }, { filter: 'blur(0px)', opacity: 1 }], { duration: duration || 520, easing: LAND, delay: delay || 0 }));
  }
  /** The pieces of a list arrive one after another, each rising a little as it fades in (`duration` as fill's). */
  function cascade(els, delay, step, duration) {
    many(els).forEach((el, i) => play(el, [{ opacity: 0, transform: 'translateY(10px)' }, { opacity: 1, transform: 'none' }],
      { duration: lasting(duration, i, 420), easing: LAND, delay: (delay || 0) + i * (step == null ? 50 : step) }));
  }
  /** A button grows out from its centre: a dot first (a round button) or a hairline (`radius` given, a square one). */
  function spread(el, delay, duration, radius) {
    if (!el) return;
    const round = radius == null, h = el.offsetHeight, r = round ? h / 2 : radius, side = round ? `calc(50% - ${h / 2}px)` : '50%';
    play(el, [{ clipPath: `inset(0 ${side} 0 ${side} round ${r}px)`, opacity: 0 }, { opacity: 1, offset: 0.2 }, { clipPath: `inset(0 0 0 0 round ${r}px)`, opacity: 1 }],
      { duration: duration || 480, easing: LAND, delay: delay || 0 });
  }

  root.Motion = { at, hold, total, summary, countUp, pageIn, rise, navigate, ring, roll, ignite, lightBar, lightThin, thinWait, still, SETTLED, EARLY,
    wipe, light, focus, cascade, spread };
})(typeof window !== 'undefined' ? window : globalThis);
