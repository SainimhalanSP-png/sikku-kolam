// Following a finger along the lines of a kolam. Powder only falls while the finger stays on a line, and what comes
// out is the order and direction the hand took. That is the part of a kolam a photograph can't show.
//
// A stroke is a run of steps, one for each dot the line bends round. At a crossing the line goes straight on, so once
// it is clear where the finger started and which way it went, the only question left is how far it has come.

import { points } from './kolam.js';

const NEAR = .65;     // how far off the line the finger may be, where a crossing is 1 away from its dot
const AHEAD = 1.5;    // how far along the line to look for the finger

export class Trace {
  constructor(floor, { onChange, guide = .22 } = {}) {
    this.floor = floor;
    this.onChange = onChange;
    this.guide = guide;
    this.strokes = [];
    const { over } = floor, on = (name, act) => over.addEventListener(name, act);
    over.style.touchAction = 'none';
    on('pointerdown', e => this.active && this.down(e));
    on('pointermove', e => this.active && this.finger && e.getCoalescedEvents().concat(e).forEach(one => this.move(one)));
    on('pointerup', () => this.active && this.up());
    on('pointercancel', () => this.active && this.up());
  }

  start(kolam) {
    this.active = true;
    this.kolam = kolam;
    this.strokes = [];
    this.now = this.finger = null;
    this.whole = kolam.lines.flat().map(step => step.stretch);
    this.floor.faint = this.guide;
    this.floor.marks = [ctx => this.bead(ctx)];
    this.floor.after = () => this.redraw();
    this.floor.show(kolam);
    this.onChange?.(this);
  }

  stop() {
    this.active = false;
    this.floor.faint = 1;
    this.floor.marks = [];
    this.floor.after = null;
    this.floor.runs = null;
  }

  get drawn() { return new Set(this.strokes.flat().concat(this.now?.steps ?? []).map(step => step.stretch)); }
  get finished() { return !this.now && this.drawn.size === this.whole.length; }

  undo() {
    this.strokes.pop();
    this.floor.draw();
    this.onChange?.(this);
  }

  // ---- The finger ----

  place(e) {
    const { over, ratio, left, top, unit } = this.floor, box = over.getBoundingClientRect();
    return [((e.clientX - box.left) * ratio - left) / unit, ((e.clientY - box.top) * ratio - top) / unit];
  }

  down(e) {
    this.floor.over.setPointerCapture(e.pointerId);
    this.finger = this.place(e);
    this.track = [this.finger];
  }

  move(e) {
    // Hands shake, so take the middle between where the finger was and where it is.
    const [x, y] = this.place(e);
    this.finger = [(this.finger[0] + x) / 2, (this.finger[1] + y) / 2];
    if (this.now) this.follow();
    else this.begin();
  }

  // Once the finger has gone far enough to tell the lines apart, pick the undrawn line that fits its track best.
  begin() {
    this.track.push(this.finger);
    if (distance(this.track[0], this.finger) < .8 && lengthOf(this.track, 0) < 1.3) return;
    const drawn = this.drawn;
    let best = null, least = NEAR * NEAR;
    for (const either of this.kolam.lines.flat()) {
      if (drawn.has(either.stretch)) continue;
      for (const step of [either, reversed(either)]) {
        const way = this.way(step), next = this.next(step), at = nearest(way, this.track[0]);
        // Starting at the very end of one dot is really starting at the next.
        if (!step.ring && lengthOf(way, at) < .3) continue;
        const ahead = step.ring ? [...way, ...way.slice(1)] : next ? [...way, ...this.way(next)] : way;
        let i = at, off = 0;
        for (const finger of this.track) {
          i = furthest(ahead, i, finger);
          off += distance(ahead[i], finger) ** 2 / this.track.length;
        }
        if (off < least) [best, least] = [{ step, at }, off];
      }
    }
    if (!best) {
      this.track = [this.finger];
      return;
    }
    // A ring has no crossing to start from, so it starts under the finger.
    const way = this.way(best.step);
    this.now = best.step.ring ? { steps: [], step: best.step, way: [...way.slice(best.at), ...way.slice(1, best.at + 1)], at: 0 }
      : { steps: [], step: best.step, way, at: best.at };
    this.now.poured = 0;
    for (const finger of this.track) if (this.now) this.follow(finger);
  }

  // Look a little way ahead along the line for the point closest to the finger, and draw up to there.
  follow(finger = this.finger) {
    for (let again = true; again && this.now;) {
      again = false;
      const { step, way, at } = this.now, next = this.next(step), ahead = next ? [...way, ...this.way(next).slice(1)] : way;
      const best = furthest(ahead, at, finger);
      if (best === at || distance(ahead[best], finger) > NEAR) break;
      if (best < way.length - 1) this.now.at = best;
      else {
        this.now.at = way.length - 1;
        this.pour();
        this.pass(next, best - way.length + 1);
        again = !!next;
      }
    }
    if (this.now) this.pour();
    this.floor.sketch();
  }

  way(step) { return points(this.kolam.layout, step); }

  next(step) {
    if (step.ring) return null;
    const next = this.kolam.after(step);
    return next.stretch === step.stretch || this.drawn.has(next.stretch) ? null : next;
  }

  // One dot done. Go on round the next, or finish if the line has come back to its start.
  pass(next, at) {
    this.now.steps.push(this.now.step);
    if (next) Object.assign(this.now, { step: next, way: this.way(next), at, poured: 0 });
    else {
      this.finger = null;
      this.close();
    }
  }

  up() {
    if (this.now) {
      // People lift a little early. Finish the dot if most of it is there, and the line if it has all but closed.
      const { step, way, at } = this.now, left = lengthOf(way, at), next = this.next(step), closing = next && this.closes(next, step);
      if (left < .45 * lengthOf(way, 0) || (!next && left < 1.3)) {
        this.now.steps.push(step);
        if (closing && left + lengthOf(this.way(next), 0) < 1.6) this.now.steps.push(next);
      }
      this.close();
    }
    this.finger = null;
  }

  closes(next, step) {
    const after = this.kolam.after(next).stretch;
    return after === step.stretch || this.drawn.has(after);
  }

  close() {
    if (this.now.steps.length) this.strokes.push(this.now.steps);
    this.now = null;
    this.floor.draw();
    this.onChange?.(this);
  }

  // ---- The powder ----

  pour() {
    const { now, floor } = this;
    now.run ??= {};
    if (now.run.step !== now.step) now.run = { step: now.step, ...floor.lay(now.way, now.step.stretch) };
    const until = Math.round(now.run.drops.length * now.at / (now.way.length - 1));
    if (until > now.poured) floor.pour(floor.base.getContext('2d'), now.run, now.poured, until);
    now.poured = Math.max(now.poured, until);
  }

  redraw() {
    const { floor } = this, ctx = floor.base.getContext('2d');
    for (const step of this.strokes.flat().concat(this.now?.steps ?? [])) {
      const run = floor.lay(this.way(step), step.stretch);
      floor.pour(ctx, run, 0, run.drops.length);
    }
  }

  // A bead shows where the line has got to, so a finger that strays knows where to come back.
  bead(ctx) {
    if (!this.now) return;
    const { way, at } = this.now, [x, y] = this.floor.at(...way[at]);
    ctx.fillStyle = '#f3b52f';
    ctx.beginPath();
    ctx.arc(x, y, this.floor.thick * 1.05, 0, 7);
    ctx.fill();
  }
}

const distance = (a, b) => Math.hypot(a[0] - b[0], a[1] - b[1]);

function lengthOf(way, from) {
  let length = 0;
  for (let i = from + 1; i < way.length; i++) length += distance(way[i - 1], way[i]);
  return length;
}

function nearest(way, finger) {
  let best = 0;
  way.forEach((p, i) => { if (distance(p, finger) < distance(way[best], finger)) best = i; });
  return best;
}

// The point closest to the finger from here on, but not too far along: the line may pass close by again later.
function furthest(way, at, finger) {
  let best = at, gone = 0;
  for (let i = at + 1; i < way.length && gone < AHEAD; i++) {
    gone += distance(way[i - 1], way[i]);
    if (distance(way[i], finger) < distance(way[best], finger)) best = i;
  }
  return best;
}

export function reversed(step) {
  return step.ring ? step : { ...step, from: step.out, out: step.from, clockwise: !step.clockwise };
}
