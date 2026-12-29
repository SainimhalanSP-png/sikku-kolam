// The controls for laying dots, in pages/dots.html. Kolam books say "15 dots, stop at 8": the longest row and the last one.

import { $ } from './page.js';
import { Layout } from './kolam.js';
import { svg } from './ink.js';

export function dotControls(onChange) {
  const staggered = () => document.querySelector('[name=style]:checked').value === 'idukku';

  function lay(changed) {
    const limit = input => Math.max(+input.min, Math.min(+input.max, Math.round(+input.value) || 1));
    let longest = limit($('longest')), ends = limit($('ends')), rows;
    if (staggered()) {
      longest = Math.max(2, longest);
      if (ends >= longest) changed === 'ends' && ends < 21 ? longest = ends + 1 : ends = longest - 1;
      rows = climb(ends, longest, 1);
    } else {
      if (ends > longest) changed === 'ends' ? longest = ends : ends = longest;
      if ((longest - ends) % 2) ends = changed === 'ends' && ends > 1 ? ends - 1 : ends + 1;
      const wasRectangle = !$('how-many').hidden;
      rows = longest === ends ? new Array(wasRectangle ? limit($('count')) : longest).fill(longest) : climb(ends, longest, 2);
    }
    const layout = Layout.parse(rows.join('-'));
    if (layout) onChange(layout);
  }

  for (const input of [$('longest'), $('ends'), $('count')]) {
    const [less, more] = input.parentElement.querySelectorAll('button');
    const nudge = by => {
      input.value = +input.value + by * (input.step || 1);
      lay(input.id);
    };
    less.onclick = () => nudge(-1);
    more.onclick = () => nudge(1);
    input.onchange = () => lay(input.id);
  }
  for (const input of document.querySelectorAll('[name=style]')) input.onchange = () => lay('style');

  $('rows').onchange = () => {
    const layout = Layout.parse($('rows').value);
    if (layout) onChange(layout);
    else $('rows-help').textContent = 'Those rows can’t sit together. Going down, each row must differ from the one above by an even number '
      + '(straight rows) or by an odd number (staggered rows), like 1-3-5-3-1 or 3-4-5-4-3.';
  };

  const small = (group, places) => $(group).append(...places.map(([x, y]) => svg('circle', { cx: x, cy: y, r: 2.6 })));
  small('straight-dots', [6, 16, 26].flatMap(y => [[10, y], [22, y], [34, y]]));
  small('staggered-dots', [[16, 6], [28, 6], [10, 16], [22, 16], [34, 16], [16, 26], [28, 26]]);

  return {
    show(layout) {
      const { rows } = layout, longest = Math.max(...rows), ends = Math.min(...rows);
      document.querySelector(`[name=style][value=${layout.staggered ? 'idukku' : 'ner'}]`).checked = true;
      $('longest').value = longest;
      $('ends').value = ends;
      $('ends').step = layout.staggered ? 1 : 2;
      $('count').value = rows.length;
      $('how-many').hidden = longest !== ends;
      $('rows').value = layout.name;
      $('rows-help').textContent = '';
    },
  };
}

function climb(from, to, by) {
  const up = [];
  for (let n = from; n < to; n += by) up.push(n);
  return [...up, to, ...up.toReversed()];
}
