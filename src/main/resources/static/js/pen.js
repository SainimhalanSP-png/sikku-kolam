// Draws a kolam in ink a little at a time: by itself, or one dot forward or back.

import { points } from './kolam.js';
import { svg, ink } from './ink.js';

export class Pen {
  constructor(box, kolam, { unit, label, onMove }) {
    Object.assign(this, { kolam, onMove });
    this.picture = ink(kolam, { unit, label, margin: 1 });
    this.guide = this.picture.querySelector('.lines');
    this.wet = svg('g', { class: 'lines wet' });
    this.nib = svg('circle', { r: .2, class: 'nib', visibility: 'hidden' });
    this.picture.append(this.wet, this.nib);
    box.replaceChildren(this.picture);
  }

  load(strokes) {
    this.playing = false;
    this.strokes = strokes;
    this.stops = strokes.flatMap((steps, stroke) => steps.map((step, place) =>
      ({ stroke, place, way: points(this.kolam.layout, step, .08) })));
    this.at = this.stops.length;
    this.render();
    this.onMove?.(this);
  }

  // at counts dots: 3.5 is halfway round the fourth.
  render() {
    const whole = this.at >= this.stops.length || this.at <= 0 && !this.started;
    this.guide.classList.toggle('faint', !whole);
    this.wet.replaceChildren();
    this.nib.setAttribute('visibility', whole ? 'hidden' : 'visible');
    if (whole) return;
    let d = '', stroke = -1, tip = null;
    const last = Math.ceil(this.at);
    for (let i = 0; i < last; i++) {
      const stop = this.stops[i], part = Math.min(1, this.at - i), end = Math.max(1, Math.round(part * (stop.way.length - 1)));
      if (stop.stroke !== stroke) {
        if (d) this.wet.append(svg('path', { d }));
        d = `M${fix(stop.way[0])}`;
        stroke = stop.stroke;
      }
      for (let j = 1; j <= end; j++) d += `L${fix(stop.way[j])}`;
      tip = stop.way[end];
    }
    if (d) this.wet.append(svg('path', { d }));
    tip ??= this.stops[0].way[0];
    this.nib.setAttribute('cx', tip[0]);
    this.nib.setAttribute('cy', tip[1]);
  }

  move(at) {
    this.started = true;
    this.at = Math.max(0, Math.min(this.stops.length, at));
    this.render();
    this.onMove?.(this);
  }

  play(speed) {
    this.started = true;
    if (this.at >= this.stops.length) this.at = 0;
    this.speed = speed;
    this.playing = true;
    let before = null;
    const tick = now => {
      if (!this.playing) return;
      if (before !== null) this.move(this.at + Math.min(now - before, 80) / 1000 * 4.2 * this.speed);
      before = now;
      if (this.at >= this.stops.length) this.pause();
      else requestAnimationFrame(tick);
    };
    requestAnimationFrame(tick);
  }

  pause() {
    this.playing = false;
    this.onMove?.(this);
  }
}

const fix = ([x, y]) => `${x.toFixed(2)} ${y.toFixed(2)}`;
