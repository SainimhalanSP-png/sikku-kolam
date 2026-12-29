// The notebook: the same kolams in blue ballpoint.

import { path } from './kolam.js';

const SVG = 'http://www.w3.org/2000/svg';

export function svg(name, attributes = {}, children = []) {
  const element = document.createElementNS(SVG, name);
  for (const [key, value] of Object.entries(attributes)) element.setAttribute(key, value);
  element.append(...children);
  return element;
}

// unit is half the distance between two dots, in pixels.
export function ink(kolam, { unit = 14, margin = 1, label = '', strokes = kolam.lines, closed = true } = {}) {
  const { layout } = kolam, width = layout.width + 2 * margin, height = layout.height + 2 * margin;
  const picture = svg('svg', {
    viewBox: `${-width / 2} ${-margin} ${width} ${height}`, width: width * unit, height: height * unit, class: 'ink',
  });
  if (label) {
    picture.setAttribute('role', 'img');
    picture.setAttribute('aria-label', label);
  } else picture.setAttribute('aria-hidden', 'true');
  picture.append(
    svg('g', { class: 'lines' }, strokes.map(steps => svg('path', { d: path(layout, steps, closed) }))),
    svg('g', { class: 'dots' }, layout.dots.map(dot => svg('circle', { cx: dot.x, cy: Math.round(dot.y * 1000) / 1000, r: .11 }))));
  return picture;
}
