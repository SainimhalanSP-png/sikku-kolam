// Turning what is stored about a kolam into sentences.

import { count, el } from './page.js';

const TURNS = { 2: 'half a turn', 3: 'a third of a turn', 4: 'a quarter turn', 6: 'a sixth of a turn' };
const small = ['no', 'one', 'two', 'three', 'four', 'five', 'six', 'seven', 'eight', 'nine', 'ten', 'eleven', 'twelve'];

export const number = n => small[n] ?? String(n);
export const several = (n, one, many = one + 's') => `${number(n)} ${n === 1 ? one : many}`;
export const capital = text => text[0].toUpperCase() + text.slice(1);

export function evenness({ turns, mirrors }) {
  const ways = [];
  if (turns > 1) ways.push(`after ${TURNS[turns]}`);
  if (mirrors.length === 1) ways.push({ 0: 'with top and bottom swapped', 90: 'in a mirror' }[mirrors[0]] ?? 'in a slanting mirror');
  else if (mirrors.length) ways.push(`in ${number(mirrors.length)} different mirrors`);
  return ways.length ? `It looks the same ${ways.join(' and ')}.` : 'No turn or mirror leaves it looking the same.';
}

export function size(facts) {
  return `${capital(several(facts.dots, 'dot'))}, ${several(facts.crossings, 'crossing')}, ${several(facts.lines, 'line')}.`;
}

// Who, where and when, as far as it was told.
export function telling(entry) {
  const parts = [], relation = entry.relation?.replace(/^(my|an?|the) /i, ''), writer = entry.addedByName;
  const who = entry.taughtBy ? entry.taughtBy + (relation ? ` (${relation})` : '') : relation && (writer ? `${writer}’s ${relation}` : `a ${relation}`);
  if (entry.source === 'told') parts.push(who ? `Taught by ${who}.` : 'Taught by someone who preferred not to be named.');
  if (entry.source === 'seen') parts.push(who ? `Drawn by ${who}, and written down while watching.` : 'Written down while watching someone who preferred not to be named.');
  if (entry.source === 'photo') parts.push(`Photographed on the ground${writer ? ` by ${writer}` : ''}.`);
  if (entry.source === 'own') parts.push(`${writer ?? 'The writer'} knows this one by heart.`);
  const where = [entry.place, entry.district].filter(Boolean).join(', ');
  if (where) parts.push(`${entry.source === 'photo' ? 'Seen in' : 'From'} ${where}.`);
  if (entry.occasion) parts.push(`Drawn ${/^every /i.test(entry.occasion) ? '' : 'for '}${entry.occasion}.`);
  if (entry.learnt) parts.push(`Learnt ${/^\d{4}$/.test(entry.learnt) ? 'in ' : ''}${entry.learnt}.`);
  return parts.join(' ');
}

export const day = date => new Date(`${date}T12:00`).toLocaleDateString('en-IN', { day: 'numeric', month: 'long', year: 'numeric' });

export function lines(text) {
  return text.split(/\n+/).map(line => el('p', {}, line));
}

export { count };
