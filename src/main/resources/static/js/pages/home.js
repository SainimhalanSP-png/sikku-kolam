import { $, api, reducedMotion } from '../page.js';
import { Kolam } from '../kolam.js';
import { Floor } from '../floor.js';
import { ink } from '../ink.js';
import { page, settle } from '../cards.js';
import { touch } from '../touch.js';

const FIRST = '1-3-5-7-9-7-5-3-1.fefda27fddf15bff';

const floor = new Floor($('floor'), { editable: true, label: 'A kolam you can change. Use the arrow keys to move between dots and Enter to change a crossing.' });
const open = Kolam.read(FIRST);

function report(kolam) {
  const lines = kolam.lines.length;
  $('status').textContent = lines === 1
    ? `One line round ${kolam.layout.dots.length} dots. Tap between two dots to change it.`
    : `${lines} lines now, each in its own colour.`;
  $('join').hidden = lines === 1;
  $('open-board').href = `/draw?k=${kolam.code}`;
}

function drawSlowly(kolam) {
  if (reducedMotion()) floor.show(kolam);
  else {
    floor.show(kolam);
    floor.play(kolam.lines, { speed: 1.3 });
  }
  report(kolam);
}

floor.onTap = spot => {
  const kolam = touch(floor.kolam, spot);
  floor.show(kolam);
  report(kolam);
};

$('again').onclick = () => drawSlowly(floor.kolam);
$('join').onclick = async () => {
  try {
    const answer = await api('one-line', { method: 'POST', body: { code: floor.kolam.code, keepSymmetry: false } });
    drawSlowly(Kolam.read(answer.code));
  } catch (problem) {
    $('status').textContent = problem.message;
  }
};

drawSlowly(open);

// ---- Further down ----

const list = $('lately-list');
api('entries').then(({ cards }) => {
  list.replaceChildren(...cards.slice(0, 6).map(card => page(card)));
  settle(list);
  addEventListener('resize', () => settle(list));
});

const rules = { round: '3-3.d4', cross: '2.8', closed: '3-3-3.eaf' };
for (const box of document.querySelectorAll('[data-rule]')) box.append(ink(Kolam.read(rules[box.dataset.rule]), { unit: 25, margin: .9 }));

const today = new Date(), day = today.getDate(), month = today.getMonth();
if ((month === 11 && day >= 16) || (month === 0 && day <= 13)) {
  $('season').textContent = 'It is Margazhi, when doorsteps get their best kolams. ';
}
