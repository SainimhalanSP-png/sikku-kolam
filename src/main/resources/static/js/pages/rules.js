import { $, el } from '../page.js';
import { Kolam, Layout, path } from '../kolam.js';
import { COLOURS } from '../floor.js';
import { ink, svg } from '../ink.js';
import { several } from '../words.js';

for (const box of document.querySelectorAll('[data-kolam]')) {
  for (const code of box.dataset.kolam.split(' ')) {
    const kolam = Kolam.read(code), picture = ink(kolam, { unit: kolam.layout.width > 4 ? 19 : 23 });
    if (box.dataset.colour) colour(picture);
    if (box.dataset.order) arrows(picture, kolam);
    box.append(picture);
  }
}
for (const name of document.querySelector('[data-dots]').dataset.dots.split(' ')) {
  const layout = Layout.parse(name);
  document.querySelector('[data-dots]').append(ink(new Kolam(layout), { unit: 16, strokes: [] }));
}

// Ink stays ink for the first line. The others get pencil colours.
function colour(picture) {
  [...picture.querySelectorAll('.lines path')].sort((a, b) => b.getAttribute('d').length - a.getAttribute('d').length)
    .forEach((line, i) => i && line.classList.add(`pencil-${COLOURS[1 + (i - 1) % (COLOURS.length - 1)]}`));
}

// Little arrows on top of each dot show how the turning direction swaps.
function arrows(picture, kolam) {
  for (const step of kolam.lines.flat()) {
    const dot = kolam.layout.dots[step.dot], up = step.from !== 4 && step.out !== 4;
    if (!up || (step.from === 2 && step.clockwise) || (step.from === 6 && !step.clockwise)) continue;
    const way = step.clockwise ? 1 : -1;
    picture.append(svg('path', { class: 'arrow', d: `M${dot.x - .13 * way} ${dot.y - .72}L${dot.x + .13 * way} ${dot.y - .54}L${dot.x - .13 * way} ${dot.y - .36}` }));
  }
}

// ---- Rectangles ----

function mat() {
  const across = Math.max(1, Math.min(9, +$('across').value || 1)), down = Math.max(1, Math.min(9, +$('down').value || 1));
  $('across').value = across;
  $('down').value = down;
  const kolam = Kolam.mat(new Layout(new Array(down).fill(across))), picture = ink(kolam, { unit: Math.min(17, 170 / (Math.max(across, down) + 1)) });
  colour(picture);
  $('mat').replaceChildren(picture);
  $('mat-says').textContent = `${across} and ${down}: ${several(kolam.lines.length, 'line')}.`;
}

for (const input of [$('across'), $('down')]) {
  const [less, more] = input.parentElement.querySelectorAll('button');
  less.onclick = () => { input.value--; mat(); };
  more.onclick = () => { input.value++; mat(); };
  input.onchange = mat;
}
mat();

// ---- The six shapes ----

const cross = Layout.parse('1-3-1'), centre = 2;
for (const [name, sides] of [['Circle', []], ['Drop', [4]], ['Eye', [2, 6]], ['Door', [2, 4]], ['Fan', [2, 4, 6]], ['Diamond', [0, 2, 4, 6]]]) {
  const kolam = new Kolam(cross).with(sides.map(side => [cross.gapAt[centre][side], 1]));
  const steps = kolam.lines.flat().filter(step => step.dot === centre), { x, y } = cross.dots[centre];
  $('shape-list').append(el('figure', {}, svg('svg', { viewBox: `${x - 1.15} ${y - 1.15} 2.3 2.3`, width: 72, height: 72, class: 'ink', 'aria-hidden': 'true' }, [
    svg('g', { class: 'lines' }, steps.map(step => svg('path', { d: path(cross, [step], !!step.ring) }))), svg('circle', { cx: x, cy: y, r: .1 })]),
    el('figcaption', {}, name)));
}
