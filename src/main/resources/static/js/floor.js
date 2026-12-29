// The floor: a red-oxide surface where kolams are drawn in powder. A line is not a stroke here but thousands of
// specks dropped along the path, which is why it has a soft edge and looks a little different everywhere.

import { points } from './kolam.js';

const POWDER = {
  white: [253, 250, 242], turmeric: [250, 190, 40], pink: [247, 120, 160], blue: [130, 196, 246],
  green: [168, 218, 96], orange: [252, 150, 70], violet: [200, 172, 246],
};
export const COLOURS = Object.keys(POWDER);

export class Floor {
  constructor(box, { label = 'Kolam', editable = false, largest = 62 } = {}) {
    this.box = box;
    this.base = box.appendChild(document.createElement('canvas'));
    this.over = box.appendChild(document.createElement('canvas'));
    this.over.setAttribute('role', 'img');
    this.over.setAttribute('aria-label', label);
    this.many = true;       // give each line its own colour when there is more than one
    this.faint = 1;         // less than 1 leaves only a pale guide of the lines
    this.marks = [];
    this.largest = largest; // half the way between two dots is never more than this many pixels
    this.editable = editable;
    if (editable) this.listen();
    this.resize();
    new ResizeObserver(() => this.resize()).observe(box);
  }

  show(kolam) {
    this.stop();
    const fits = this.kolam?.layout === kolam.layout;
    this.kolam = kolam;
    this.runs = null;
    if (!fits) {
      this.spots = null;
      this.cursor = null;
      this.fit();
    }
    this.draw();
  }

  resize() {
    const ratio = Math.min(2, window.devicePixelRatio || 1);
    const width = this.box.clientWidth, height = this.box.clientHeight;
    if (!width || !height || (width === this.width && height === this.height && ratio === this.ratio)) return;
    Object.assign(this, { width, height, ratio });
    for (const canvas of [this.base, this.over]) {
      canvas.width = Math.round(width * ratio);
      canvas.height = Math.round(height * ratio);
    }
    this.runs = null;
    this.fit();
    if (this.playing) this.replayTo(this.playing.done);
    else this.draw();
  }

  // Work out how large a dot spacing fits, and where the first dot goes.
  fit() {
    if (!this.kolam || !this.base.width) return;
    const { layout } = this.kolam, margin = 1.5, { width, height } = this.base;
    this.unit = Math.min(width / (layout.width + 2 * margin), height / (layout.height + 2 * margin), this.largest * this.ratio);
    this.left = width / 2;
    this.top = (height - layout.height * this.unit) / 2;
    this.thick = Math.max(2.4 * this.ratio, Math.min(this.unit * .19, this.largest * .137 * this.ratio));
    this.stamps = {};
  }

  at(x, y) { return [this.left + x * this.unit, this.top + y * this.unit]; }

  // ---- Powder ----

  // A handful of specks. Dropping these one after another along a path makes a line.
  stampsFor(colour) {
    if (this.stamps[colour]) return this.stamps[colour];
    const size = Math.ceil(this.thick * 3), [r, g, b] = POWDER[colour];
    return this.stamps[colour] = Array.from({ length: 16 }, (_, n) => {
      const stamp = document.createElement('canvas'), random = dice(n + 1);
      stamp.width = stamp.height = size;
      const ctx = stamp.getContext('2d');
      ctx.fillStyle = `rgba(${r},${g},${b},.3)`;
      ctx.beginPath();
      ctx.arc(size / 2, size / 2, this.thick * .4, 0, 7);
      ctx.fill();
      const specks = 14 + this.thick * 2.6;
      for (let i = 0; i < specks; i++) {
        const far = this.thick * (i < specks * .92 ? .55 * Math.sqrt(random()) : .5 + .8 * random());
        const turn = random() * 2 * Math.PI, grain = this.ratio * (.6 + random());
        ctx.fillStyle = `rgba(${r},${g},${b},${.5 + random() * .5})`;
        ctx.fillRect(size / 2 + far * Math.cos(turn) - grain / 2, size / 2 + far * Math.sin(turn) - grain / 2, grain, grain);
      }
      return stamp;
    });
  }

  pour(ctx, run, from, to) {
    const stamps = this.stampsFor(run.colour), half = stamps[0].width / 2;
    for (let i = from; i < to; i++) {
      const [x, y] = run.drops[i];
      ctx.drawImage(stamps[(run.seed + i * 7) % 16], x - half, y - half);
    }
  }

  dots(ctx) {
    const stamps = this.stampsFor('white'), half = stamps[0].width / 2, random = dice(5), spread = this.unit * .1;
    for (const dot of this.kolam.layout.dots) {
      const [x, y] = this.at(dot.x, dot.y);
      for (let i = 0; i < 12; i++) {
        ctx.drawImage(stamps[i], x - half + (random() - .5) * spread, y - half + (random() - .5) * spread);
      }
    }
  }

  // Turn strokes into evenly spaced drops of powder, in the order they are drawn.
  prepare(strokes, colourOf) {
    return strokes.map((steps, n) => {
      const way = steps.flatMap(step => points(this.kolam.layout, step));
      return this.lay(way, steps[0].stretch, colourOf(n, steps));
    });
  }

  lay(way, name, colour = 'white') {
    const spacing = this.thick * .3, drops = [];
    let last = null, spare = 0;
    for (const p of way) {
      const q = this.at(...p);
      if (!last) drops.push(q);
      else {
        const length = Math.hypot(q[0] - last[0], q[1] - last[1]);
        for (spare += length; spare >= spacing; spare -= spacing) {
          const t = 1 - (spare - spacing) / length;
          drops.push([last[0] + (q[0] - last[0]) * t, last[1] + (q[1] - last[1]) * t]);
        }
      }
      last = q;
    }
    return { drops, colour, seed: hash(name) };
  }

  // The longest line is white; the others get coloured powder so they can be told apart.
  colours() {
    const lines = this.kolam.lines, map = new Map();
    const order = lines.map((line, i) => i).sort((a, b) => lines[b].length - lines[a].length);
    order.forEach((line, rank) => {
      const colour = !this.many || rank === 0 ? 'white' : COLOURS[1 + (rank - 1) % (COLOURS.length - 1)];
      for (const step of lines[line]) map.set(step.stretch, colour);
    });
    return map;
  }

  draw() {
    if (!this.kolam || !this.unit) return;
    const ctx = this.base.getContext('2d');
    ctx.clearRect(0, 0, this.base.width, this.base.height);
    if (!this.runs) {
      const colours = this.colours();
      // One run per stretch, so that changing one gap leaves the powder everywhere else exactly as it was.
      const pieces = this.kolam.lines.flat().map(step => [step.clockwise ? step : { ...step, from: step.out, out: step.from, clockwise: true }]);
      this.runs = this.prepare(pieces, (n, [step]) => colours.get(step.stretch));
    }
    ctx.globalAlpha = this.faint;
    for (const run of this.runs) this.pour(ctx, run, 0, run.drops.length);
    ctx.globalAlpha = 1;
    this.after?.();
    this.dots(ctx);
    this.sketch();
  }

  // ---- Drawing it slowly ----

  play(strokes, { speed = 1, onStroke, onEnd } = {}) {
    this.stop();
    const colours = this.colours();
    const runs = this.prepare(strokes, (n, steps) => colours.get(steps[0].stretch));
    const total = runs.reduce((n, r) => n + r.drops.length, 0);
    // A hand covers about eleven gaps a second here, but nobody wants to watch a big kolam for a minute.
    const seconds = Math.max(2.5, Math.min(15, total * this.thick * .3 / this.unit / 11)) / speed;
    this.playing = { strokes, runs, done: 0, total, perSecond: total / seconds, onStroke, onEnd };
    this.clear();
    let before = null;
    const tick = now => {
      const p = this.playing;
      if (!p) return;
      if (before !== null && !p.paused) {
        this.advance(Math.min(p.total, p.done + Math.max(1, Math.min(now - before, 60) / 1000 * p.perSecond)));
      }
      before = now;
      if (p.done >= p.total) {
        this.playing = null;
        this.sketch();
        p.onEnd?.();
      } else p.frame = requestAnimationFrame(tick);
    };
    this.playing.frame = requestAnimationFrame(tick);
  }

  clear() {
    const ctx = this.base.getContext('2d');
    ctx.clearRect(0, 0, this.base.width, this.base.height);
    this.dots(ctx);
  }

  advance(to) {
    const p = this.playing, ctx = this.base.getContext('2d');
    let start = 0;
    p.runs.forEach((run, n) => {
      const from = Math.max(0, Math.floor(p.done) - start), until = Math.min(run.drops.length, Math.floor(to) - start);
      if (until > from) {
        if (from === 0) p.onStroke?.(n);
        this.pour(ctx, run, from, until);
        this.tip = run.drops[until - 1];
      }
      start += run.drops.length;
    });
    p.done = to;
    this.sketch();
  }

  replayTo(done) {
    const p = this.playing, share = done / p.total;
    const colours = this.colours();
    p.runs = this.prepare(p.strokes, (n, steps) => colours.get(steps[0].stretch));
    p.total = p.runs.reduce((n, r) => n + r.drops.length, 0);
    p.done = 0;
    this.clear();
    const { onStroke } = p;
    p.onStroke = null;
    this.advance(share * p.total);
    p.onStroke = onStroke;
  }

  stop() {
    if (!this.playing) return;
    cancelAnimationFrame(this.playing.frame);
    this.playing = null;
    this.tip = null;
  }

  // ---- Everything that floats above the powder ----

  sketch() {
    const ctx = this.over.getContext('2d');
    ctx.clearRect(0, 0, this.over.width, this.over.height);
    if (!this.kolam) return;
    if (this.playing && this.tip) {
      const [x, y] = this.tip;
      ctx.fillStyle = '#f3b52f';
      ctx.beginPath();
      ctx.arc(x, y, this.thick * .95, 0, 7);
      ctx.fill();
    }
    for (const mark of this.marks) mark(ctx, this);
    const spot = this.cursor ?? this.hover;
    if (spot && !this.playing) {
      const [x, y] = this.at(spot.x, spot.y);
      ctx.lineWidth = 2 * this.ratio;
      ctx.strokeStyle = '#f3b52f';
      ctx.beginPath();
      ctx.arc(x, y, this.unit * .34, 0, 7);
      ctx.stroke();
    }
  }

  // ---- Changing the kolam ----

  // Places you can touch: between two next-door dots, and in the middle of four.
  places() {
    if (this.spots) return this.spots;
    const { gaps } = this.kolam.layout;
    return this.spots = gaps.filter(gap => gap.rival < gap.index)
      .map(gap => ({ gaps: gap.rival >= 0 ? [gap.rival, gap.index] : [gap.index], x: gap.x, y: gap.y, middle: gap.slanted }));
  }

  nearest(event) {
    const { left, top } = this.over.getBoundingClientRect();
    const x = ((event.clientX - left) * this.ratio - this.left) / this.unit;
    const y = ((event.clientY - top) * this.ratio - this.top) / this.unit;
    let best = null, least = .62;
    for (const spot of this.places()) {
      const far = Math.hypot(spot.x - x, spot.y - y) + (spot.middle ? .12 : 0);
      if (far < least) [best, least] = [spot, far];
    }
    return best;
  }

  listen() {
    const { over } = this;
    over.tabIndex = 0;
    over.setAttribute('role', 'application');
    let pressed = null;
    over.addEventListener('pointerdown', e => {
      pressed = [e.clientX, e.clientY];
      this.cursor = null;
    });
    over.addEventListener('pointerup', e => {
      if (!pressed || Math.hypot(e.clientX - pressed[0], e.clientY - pressed[1]) > 12) return;
      const spot = this.nearest(e);
      if (spot) this.onTap?.(spot);
    });
    over.addEventListener('pointermove', e => {
      if (e.pointerType !== 'mouse') return;
      const spot = this.nearest(e);
      if (spot === this.hover) return;
      this.hover = spot;
      over.style.cursor = spot ? 'pointer' : 'default';
      this.sketch();
    });
    over.addEventListener('pointerleave', () => {
      this.hover = null;
      this.sketch();
    });
    over.addEventListener('keydown', e => {
      const way = { ArrowUp: [0, -1], ArrowDown: [0, 1], ArrowLeft: [-1, 0], ArrowRight: [1, 0] }[e.key];
      if (way) this.step(way);
      else if ((e.key === 'Enter' || e.key === ' ') && this.cursor) this.onTap?.(this.cursor);
      else return;
      e.preventDefault();
    });
    over.addEventListener('blur', () => {
      this.cursor = null;
      this.sketch();
    });
  }

  // Move the keyboard cursor to the closest place in that direction.
  step([dx, dy]) {
    const from = this.cursor ?? { x: 0, y: this.kolam.layout.height / 2 };
    let best = null, least = Infinity;
    for (const spot of this.places()) {
      const along = (spot.x - from.x) * dx + (spot.y - from.y) * dy, across = Math.abs((spot.x - from.x) * dy - (spot.y - from.y) * dx);
      if (along > .1 && along + 2 * across < least) [best, least] = [spot, along + 2 * across];
    }
    if (!best) return;
    this.cursor = best;
    this.sketch();
    this.onMove?.(best);
  }
}

// Repeatable random numbers, so the powder does not shimmer every time it is redrawn.
function dice(seed) {
  let state = seed * 2654435769 >>> 0;
  return () => {
    state = Math.imul(state ^ state >>> 15, 1 | state) >>> 0;
    state = state + 1831565813 >>> 0;
    return (state ^ state >>> 14) / 4294967296 % 1;
  };
}

function hash(text) {
  let h = 7;
  for (const c of text) h = h * 31 + c.charCodeAt(0) >>> 0;
  return h % 1000;
}
