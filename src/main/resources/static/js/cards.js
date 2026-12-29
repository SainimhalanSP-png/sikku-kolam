import { Kolam, Layout } from './kolam.js';
import { ink } from './ink.js';
import { el } from './page.js';

export const SOURCES = {
  told: 'Taught to someone here', seen: 'Watched being drawn', photo: 'Photographed on the ground',
  published: 'Published elsewhere', own: 'Known by heart',
  starter: 'Drawn for this site', random: 'Made at random',
};

const SQUARE = 14;

export function titleOf(card) {
  return card.name || card.nameTamil || Layout.parse(card.code.split('.')[0]).spoken;
}

// One kolam on a notebook page. Two squares from dot to dot, or one if the kolam is very wide.
export function page(card, { note, href = `/kolam/${card.id}`, unit = SQUARE } = {}) {
  const kolam = Kolam.read(card.code);
  const where = note ?? (card.place || card.district ? [card.place, card.district].filter(Boolean).join(', ') : SOURCES[card.source]);
  return el('li', {}, el('a', { href },
    ink(kolam, { unit: kolam.layout.width > 26 ? SQUARE / 2 : unit }),
    el('span', { class: 'title', lang: !card.name && card.nameTamil ? 'ta' : null }, titleOf(card)),
    el('span', { class: 'where' }, where)));
}

// Moves every drawing a few pixels so that its dots sit where the lines of the page meet.
export function settle(box) {
  const paper = box.closest('.paper')?.getBoundingClientRect();
  if (!paper) return;
  const moves = [...box.querySelectorAll('.ink')].map(picture => {
    picture.style.translate = '';
    const dot = picture.querySelector('circle').getBoundingClientRect();
    const off = at => (at % SQUARE + SQUARE * 1.5) % SQUARE - SQUARE / 2;
    return [picture, off(dot.x + dot.width / 2 - paper.x), off(dot.y + dot.height / 2 - paper.y)];
  });
  for (const [picture, x, y] of moves) picture.style.translate = `${-x}px ${-y}px`;
}
