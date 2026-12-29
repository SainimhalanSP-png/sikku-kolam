import { $, api, el } from '../page.js';
import { Kolam } from '../kolam.js';
import { ink, svg } from '../ink.js';
import { settle, titleOf } from '../cards.js';
import { evenness, several } from '../words.js';

const names = new Map(), asked = new URLSearchParams(location.search);

async function start() {
  let page = 1, pages = 1;
  for (; page <= pages && page <= 10; page++) {
    const answer = await api(`entries?page=${page}`);
    pages = answer.pages;
    for (const card of answer.cards) if (!names.has(card.code)) names.set(card.code, titleOf(card));
  }
  // Open with two that stand on the same dots, so there is something to see.
  const codes = [...names.keys()], dots = code => code.split('.')[0];
  const partner = code => codes.find(other => other !== code && dots(other) === dots(code));
  const first = asked.get('a') ?? codes.find(partner) ?? codes[0];
  choose('a', first);
  choose('b', asked.get('b') ?? partner(first) ?? codes.find(other => other !== first));
  compare();
}

function choose(side, code) {
  if (!names.has(code)) names.set(code, 'the one on the board');
  for (const select of [$('a'), $('b')]) {
    const now = select.value;
    select.replaceChildren(...[...names].map(([value, says]) => el('option', { value }, says)));
    if (now) select.value = now;
  }
  $(side).value = code;
}

$('pick').onchange = compare;

async function compare() {
  const a = $('a').value, b = $('b').value;
  history.replaceState(null, '', `/compare?a=${a}&b=${b}`);
  $('result').hidden = false;
  try {
    const answer = await api(`compare?a=${a}&b=${b}`);
    $('beside').hidden = $('details').hidden = false;
    show(answer, Kolam.read(a), Kolam.read(answer.second));
  } catch (problem) {
    $('beside').hidden = $('details').hidden = true;
    $('verdict').textContent = problem.message;
  }
}

function show({ sameDots, different, second, firstFacts, secondFacts }, one, other) {
  const turned = second !== $('b').value ? ' The second one is turned so that they match as closely as possible.' : '';
  $('verdict').textContent = !sameDots
    ? 'They stand on different dots, so there are no places to hold against each other. The table still shows how they differ.'
    : different.length === 0 ? `The same kolam.${turned}`
      : `The same dots, but the lines meet differently in ${several(different.length, 'place')}.${turned}`;
  const widest = Math.max(one.layout.width, other.layout.width, 8), room = Math.min($('left').clientWidth || 600, 620) - 40;
  const unit = Math.max(6, Math.min(35, 7 * Math.floor(room / (widest + 2) / 7) || 6));
  for (const [box, kolam] of [[$('left'), one], [$('right'), other]]) {
    const picture = ink(kolam, { unit });
    if (sameDots) picture.prepend(svg('g', { class: 'differ' }, different.map(gap => svg('circle', { cx: kolam.layout.gaps[gap].x, cy: kolam.layout.gaps[gap].y, r: .62 }))));
    box.replaceChildren(picture);
    settle(box);
  }
  const row = (says, x, y) => el('tr', { class: x === y ? null : 'differs' }, el('th', { scope: 'row' }, says), el('td', {}, String(x)), el('td', {}, String(y)));
  const names2 = [$('a'), $('b')].map(select => select.selectedOptions[0].textContent);
  const kinds = [...new Set([...Object.keys(firstFacts.shapes), ...Object.keys(secondFacts.shapes)])];
  $('table').replaceChildren(
    el('thead', {}, el('tr', {}, el('td', {}), ...names2.map(name => el('th', { scope: 'col' }, name)))),
    el('tbody', {},
      row('Dots', firstFacts.dots, secondFacts.dots),
      row('Lines', firstFacts.lines, secondFacts.lines),
      row('Crossings', firstFacts.crossings, secondFacts.crossings),
      row('How even', evenness(firstFacts), evenness(secondFacts)),
      ...kinds.filter(kind => firstFacts.shapes[kind] || secondFacts.shapes[kind])
        .map(kind => row(kind === 'other' ? 'Other shapes' : `Dots in ${kind === 'eye' ? 'an' : 'a'} ${kind}`, firstFacts.shapes[kind] ?? 0, secondFacts.shapes[kind] ?? 0))));
}

start();
