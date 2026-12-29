// Getting a kolam off the screen: on paper, or as a picture.

import { el } from './page.js';
import { Kolam } from './kolam.js';
import { Floor } from './floor.js';
import { ink } from './ink.js';

// Prints the kolam, and under it the same dots without lines to practise on. Together they just fill a page.
export function printKolam(kolam, title = '') {
  document.getElementById('sheet')?.remove();
  const { layout } = kolam, unit = Math.min(330 / (layout.width / 2 + 1), 205 / (layout.height / 2 + 1), 56);
  const dotsOnly = ink(new Kolam(layout), { unit, strokes: [] });
  document.body.append(el('div', { id: 'sheet' }, title && el('h1', {}, title), ink(kolam, { unit }), dotsOnly));
  document.body.classList.add('printing');
  addEventListener('afterprint', () => document.body.classList.remove('printing'), { once: true });
  print();
}

export async function savePicture(kolam, name = 'kolam') {
  const box = document.body.appendChild(el('div', { class: 'floor off-screen' }));
  const floor = new Floor(box, { largest: 150 }), size = 1400;
  floor.show(kolam);
  const texture = new Image();
  texture.src = '/img/floor.jpg';
  await texture.decode();
  const canvas = el('canvas', { width: size, height: size }), ctx = canvas.getContext('2d');
  ctx.fillStyle = ctx.createPattern(texture, 'repeat');
  ctx.fillRect(0, 0, size, size);
  ctx.drawImage(floor.base, 0, 0, size, size);
  box.remove();
  const blob = await new Promise(done => canvas.toBlob(done, 'image/jpeg', .92));
  const link = el('a', { href: URL.createObjectURL(blob), download: `${name}.jpg` });
  link.click();
  setTimeout(() => URL.revokeObjectURL(link.href), 5000);
}
