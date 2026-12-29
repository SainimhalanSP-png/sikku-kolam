// The same model as the Java side: dots, the gaps between them, and lines that follow from which gaps are crossed.
// The page needs its own copy so that a kolam changes the moment you touch it. Distances are measured so that
// two dots next to each other are 2 apart, and lines cross 1 away from each.

const NER = [[0, -1], [2, -1], [2, 0], [2, 1], [0, 1], [-2, 1], [-2, 0], [-2, -1]];
const IDUKKU = [[1, -1], [2, 0], [1, 1], [-1, 1], [-2, 0], [-1, -1]];

export class Layout {
  constructor(rows) {
    this.rows = rows;
    this.staggered = rows.length > 1 && (rows[1] - rows[0]) % 2 !== 0;
    this.step = this.staggered ? IDUKKU : NER;
    this.sides = this.step.length;
    this.dots = [];
    this.gaps = [];
    this.first = [];

    const height = this.staggered ? Math.sqrt(3) : 2;
    rows.forEach((count, row) => {
      this.first.push(this.dots.length);
      for (let place = 0; place < count; place++) {
        this.dots.push({ index: this.dots.length, row, place, x: 2 * place - (count - 1), y: row * height });
      }
    });
    this.width = 2 * (Math.max(...rows) - 1);
    this.height = height * (rows.length - 1);

    this.neighbour = this.dots.map(() => new Array(this.sides).fill(-1));
    this.gapAt = this.dots.map(() => new Array(this.sides).fill(-1));
    if (this.staggered) {
      for (const dot of this.dots) for (const side of [1, 2, 3]) this.join(dot, side);
      this.straight = this.gaps.length;
    } else {
      for (const dot of this.dots) for (const side of [2, 4]) this.join(dot, side);
      this.straight = this.gaps.length;
      for (const dot of this.dots) for (const side of [3, 5]) this.join(dot, side);
      for (const gap of this.gaps.slice(this.straight)) {
        gap.slanted = true;
        const top = this.dots[gap.a];
        const beside = this.dotAt(top, gap.sideA === 3 ? 2 : 6), below = this.dotAt(top, 4);
        gap.rival = beside < 0 || below < 0 ? -1 : this.gapAt[beside][gap.sideA === 3 ? 5 : 3];
      }
    }
  }

  static parse(text) {
    const rows = text.trim().split(/[-,\s]+/).map(Number);
    if (!rows.length || rows.some(n => !Number.isInteger(n) || n < 1 || n > 25) || rows.length > 25) return null;
    const odd = rows.slice(1).map((n, i) => Math.abs(n - rows[i]) % 2);
    if (odd.some(o => o !== odd[0]) || rows.reduce((a, b) => a + b) > 400) return null;
    return new Layout(rows);
  }

  dotAt(from, side) {
    const [dx, dr] = this.step[side], row = from.row + dr;
    if (row < 0 || row >= this.rows.length) return -1;
    const place = (from.x + dx + this.rows[row] - 1) / 2;
    return place < 0 || place >= this.rows[row] ? -1 : this.first[row] + place;
  }

  join(dot, side) {
    const b = this.dotAt(dot, side);
    if (b < 0) return;
    const other = this.dots[b], sideB = this.opposite(side), index = this.gaps.length;
    this.neighbour[dot.index][side] = b;
    this.neighbour[b][sideB] = dot.index;
    this.gapAt[dot.index][side] = this.gapAt[b][sideB] = index;
    this.gaps.push({ index, a: dot.index, sideA: side, b, sideB, slanted: false, rival: -1,
      x: (dot.x + other.x) / 2, y: (dot.y + other.y) / 2 });
  }

  opposite(side) { return (side + this.sides / 2) % this.sides; }
  angle(side) { return this.staggered ? (side - 1) * Math.PI / 3 : (side - 2) * Math.PI / 4; }
  get name() { return this.rows.join('-'); }

  // The way kolam books write it: the longest row, then the shortest.
  get spoken() {
    const most = Math.max(...this.rows), least = Math.min(...this.rows);
    if (this.staggered) return `${most} to ${least}, staggered dots`;
    return most === least ? `${most} by ${this.rows.length} dots` : `${most} to ${least}, straight dots`;
  }
}

export class Kolam {
  constructor(layout, crossed = new Uint8Array(layout.gaps.length)) {
    this.layout = layout;
    this.crossed = crossed;
  }

  static read(code) {
    const [name, straight = '', slanted] = code.split('.'), layout = Layout.parse(name);
    if (!layout) throw new Error('These rows of dots do not fit together.');
    const kolam = new Kolam(layout);
    fill(kolam.crossed, straight, 0, layout.straight);
    if (slanted) fill(kolam.crossed, slanted, layout.straight, layout.gaps.length - layout.straight);
    // A code that was cut short or mistyped does not come out the same again.
    if (kolam.code !== code) throw new Error('This code does not belong to a kolam.');
    return kolam;
  }

  static mat(layout) {
    const kolam = new Kolam(layout);
    kolam.crossed.fill(1, 0, layout.straight);
    return kolam;
  }

  get code() {
    const { layout, crossed } = this;
    const straight = `${layout.name}.${hex(crossed, 0, layout.straight)}`;
    const middles = crossed.subarray(layout.straight).some(on => on);
    return middles ? `${straight}.${hex(crossed, layout.straight, layout.gaps.length - layout.straight)}` : straight;
  }

  with(changes) {
    const crossed = this.crossed.slice();
    for (const [gap, on] of changes) {
      crossed[gap] = on;
      const rival = this.layout.gaps[gap].rival;
      if (on && rival >= 0) crossed[rival] = 0;
    }
    return new Kolam(this.layout, crossed);
  }

  opens(dot, side) {
    const gap = this.layout.gapAt[dot][side];
    return gap >= 0 && this.crossed[gap] === 1;
  }

  alone(dot) {
    for (let side = 0; side < this.layout.sides; side++) if (this.opens(dot, side)) return false;
    return true;
  }

  // Come in through one side of a dot, go round it, leave at the next crossing.
  bend(dot, from, clockwise) {
    let out = from, turned = 0;
    do {
      out = (out + (clockwise ? 1 : this.layout.sides - 1)) % this.layout.sides;
      turned++;
    } while (!this.opens(dot, out));
    return { dot, from, out, clockwise, turned, stretch: `${dot}/${clockwise ? from : out}` };
  }

  after(step) {
    if (step.ring) return step;
    const { layout } = this;
    return this.bend(layout.neighbour[step.dot][step.out], layout.opposite(step.out), !step.clockwise);
  }

  ring(dot) { return { dot, ring: true, clockwise: true, stretch: `${dot}/o` }; }

  // Every line of the kolam, each as the list of dots it bends round.
  get lines() {
    if (this.found) return this.found;
    const lines = [], drawn = new Set();
    for (const { index } of this.layout.dots) {
      if (this.alone(index)) {
        lines.push([this.ring(index)]);
        continue;
      }
      for (let side = 0; side < this.layout.sides; side++) {
        if (!this.opens(index, side) || drawn.has(`${index}/${side}`)) continue;
        const line = [], first = this.bend(index, side, true);
        let step = first;
        do {
          line.push(step);
          drawn.add(step.stretch);
          step = this.after(step);
        } while (step.stretch !== first.stretch);
        lines.push(line);
      }
    }
    return this.found = lines;
  }
}

function fill(into, digits, from, count) {
  for (let i = 0; i < count; i++) into[from + i] = parseInt(digits[i >> 2], 16) >> (3 - i % 4) & 1;
}

function hex(bits, from, count) {
  let out = '';
  for (let i = 0; i < Math.max(1, Math.ceil(count / 4)); i++) {
    let value = 0;
    for (let bit = 0; bit < 4; bit++) if (4 * i + bit < count && bits[from + 4 * i + bit]) value |= 8 >> bit;
    out += value.toString(16);
  }
  return out;
}

// Drawing orders are written as strokes: 6:2c8 comes in to dot 6 through side 2, goes clockwise, and lasts 8 dots.
export function readStrokes(kolam, text) {
  return text.trim().split(/\s+/).map(part => {
    const [, dot, side, turn, count] = part.match(/^(\d+):(?:(\d)([ca])(\d+)|o)$/);
    if (side === undefined) return [kolam.ring(+dot)];
    const steps = [];
    let step = kolam.bend(+dot, +side, turn === 'c');
    for (let i = 0; i < +count; i++) {
      steps.push(step);
      step = kolam.after(step);
    }
    return steps;
  });
}

export function writeStrokes(strokes) {
  return strokes.map(([first, ...rest]) => first.ring ? `${first.dot}:o`
    : `${first.dot}:${first.from}${first.clockwise ? 'c' : 'a'}${rest.length + 1}`).join(' ');
}

// ---- Shape of the line ----

// How far from its dot the line passes on the sides it does not leave by, in order. A line that goes nearly all
// the way round is a drop: wide near the crossing and closer to the dot at the far end.
const PASS_NER = { 1: [.54], 2: [.58, .58], 3: [.63, .5, .63] };
const PASS_IDUKKU = { 1: [.74], 2: [.69, .69], 3: [.68, .6, .68], 4: [.68, .57, .57, .68], 5: [.7, .58, .5, .58, .7] };

// Curves for one step, as [x0, y0, x1, y1, x2, y2, x3, y3].
export function curves(layout, step) {
  const { x, y } = layout.dots[step.dot];
  if (step.ring) return circle(x, y, layout.staggered ? .5 : .45);

  // Work it out clockwise, then turn it round if the hand went the other way.
  const [from, out] = step.clockwise ? [step.from, step.out] : [step.out, step.from];
  const lean = layout.staggered ? Math.PI / 3 : Math.PI / 4;
  const at = side => layout.gaps[layout.gapAt[step.dot][side]].slanted ? Math.SQRT2 : 1;
  const nodes = [{ angle: layout.angle(from), far: at(from), heading: layout.angle(from) + Math.PI - lean }];
  for (let i = 1; i < step.turned; i++) {
    const side = (from + i) % layout.sides;
    // The sides next to a crossing in the middle of four dots are left out: there the line swings past in one curve.
    if (!layout.staggered && (side % 2 || (i === 1 && at(from) > 1) || (i === step.turned - 1 && at(out) > 1))) continue;
    nodes.push({ angle: layout.angle(side), heading: layout.angle(side) + Math.PI / 2, far: .62 });
  }
  if (at(from) === 1 && at(out) === 1) {
    const pass = (layout.staggered ? PASS_IDUKKU : PASS_NER)[nodes.length - 1];
    for (let i = 1; i < nodes.length; i++) nodes[i].far = pass[i - 1];
  }
  nodes.push({ angle: layout.angle(out), far: at(out), heading: layout.angle(out) + lean });

  const result = [];
  for (let i = 1; i < nodes.length; i++) {
    const a = nodes[i - 1], b = nodes[i];
    const x0 = x + a.far * Math.cos(a.angle), y0 = y + a.far * Math.sin(a.angle);
    const x3 = x + b.far * Math.cos(b.angle), y3 = y + b.far * Math.sin(b.angle);
    const turn = Math.atan2(Math.sin(b.heading - a.heading), Math.cos(b.heading - a.heading));
    const reach = Math.hypot(x3 - x0, y3 - y0) / (3 * Math.cos(turn / 4) ** 2);
    result.push([x0, y0, x0 + reach * Math.cos(a.heading), y0 + reach * Math.sin(a.heading),
      x3 - reach * Math.cos(b.heading), y3 - reach * Math.sin(b.heading), x3, y3]);
  }
  return step.clockwise ? result : result.reverse().map(([a, b, c, d, e, f, g, h]) => [g, h, e, f, c, d, a, b]);
}

function circle(x, y, r) {
  const k = .5523 * r;
  return [
    [x, y - r, x + k, y - r, x + r, y - k, x + r, y], [x + r, y, x + r, y + k, x + k, y + r, x, y + r],
    [x, y + r, x - k, y + r, x - r, y + k, x - r, y], [x - r, y, x - r, y - k, x - k, y - r, x, y - r],
  ];
}

const round = n => Math.round(n * 1000) / 1000;

// SVG path for a run of steps. Closed lines get a Z so the join is clean.
export function path(layout, steps, closed = true) {
  let d = '';
  for (const step of steps) {
    for (const c of curves(layout, step)) {
      if (!d) d = `M${round(c[0])} ${round(c[1])}`;
      d += `C${c.slice(2).map(round).join(' ')}`;
    }
  }
  return closed ? d + 'Z' : d;
}

// Points along one step, close enough together to draw with. Each is [x, y].
export function points(layout, step, spacing = .05) {
  const result = [];
  for (const [x0, y0, x1, y1, x2, y2, x3, y3] of curves(layout, step)) {
    const length = (Math.hypot(x3 - x0, y3 - y0) + Math.hypot(x1 - x0, y1 - y0) + Math.hypot(x2 - x1, y2 - y1)
      + Math.hypot(x3 - x2, y3 - y2)) / 2;
    const n = Math.max(2, Math.ceil(length / spacing));
    for (let i = result.length ? 1 : 0; i <= n; i++) {
      const t = i / n, u = 1 - t, a = u * u * u, b = 3 * u * u * t, c = 3 * u * t * t, d = t * t * t;
      result.push([a * x0 + b * x1 + c * x2 + d * x3, a * y0 + b * y1 + c * y2 + d * y3]);
    }
  }
  return result;
}
