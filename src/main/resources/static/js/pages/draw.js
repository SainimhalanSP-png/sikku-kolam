import { $, api, count, el, reducedMotion } from '../page.js';
import { Kolam, Layout } from '../kolam.js';
import { Floor, COLOURS } from '../floor.js';
import { dotControls } from '../dots.js';
import { changeAt } from '../touch.js';
import { waysFor } from '../repeat.js';
import { printKolam, savePicture } from '../output.js';
import { titleOf } from '../cards.js';
import { evenness, several, size } from '../words.js';

const floor = new Floor($('floor'), { editable: true, label: 'The kolam. Use the arrow keys to move between dots and Enter to change a crossing.' });
const search = new URLSearchParams(location.search), asked = search.get('k');
// Somebody who came here to change a page of the notebook goes back to that page.
const edit = search.get('edit') ? `&edit=${encodeURIComponent(search.get('edit'))}` : '';
let past = [], future = [], ways = [], latest = 0;

// ---- Showing a kolam ----

function put(kolam, { remember = true, marks = [] } = {}) {
  if (remember && floor.kolam && floor.kolam.code !== kolam.code) {
    past.push(floor.kolam);
    future = [];
  }
  const sameDots = floor.kolam?.layout === kolam.layout;
  floor.marks = marks;
  floor.show(kolam);
  history.replaceState(null, '', `/draw?k=${kolam.code}${edit}`);
  if (!sameDots) showDots(kolam.layout);
  showLines(kolam);
  $('undo').disabled = !past.length;
  $('redo').disabled = !future.length;
  $('write').href = `/add?k=${kolam.code}${edit}`;
  askFacts(kolam);
}

function showLines(kolam) {
  const lines = kolam.lines.length;
  $('lines').textContent = count(lines, 'line');
  $('swatches').replaceChildren(...lines > 1 ? Array.from({ length: Math.min(lines, 12) }, (_, i) =>
    el('i', { class: i === 0 ? 'white' : COLOURS[1 + (i - 1) % (COLOURS.length - 1)] })) : []);
  $('join').disabled = lines === 1;
  $('watch').textContent = 'Watch it drawn';
}

// The slower facts come from the server, once the taps have stopped.
function askFacts(kolam) {
  const turn = ++latest;
  setTimeout(async () => {
    if (turn !== latest) return;
    try {
      const facts = await api(`facts?code=${kolam.code}`);
      if (turn === latest) showFacts(facts);
    } catch (problem) {
      if (turn === latest) $('facts').textContent = problem.message;
    }
  }, 350);
}

function showFacts(facts) {
  const known = facts.inNotebook[0];
  $('facts').replaceChildren(`${size(facts)} ${evenness(facts)}`, ...known
    ? [' It is already in the notebook as ', el('a', { href: `/kolam/${known.id}` }, titleOf(known)), '.']
    : facts.crossings ? [' Nobody has written it in the notebook yet.'] : []);
}

// ---- Dots ----

const dots = dotControls(layout => put(Kolam.mat(layout)));

function showDots(layout) {
  dots.show(layout);
  const before = $('repeat').value;
  ways = waysFor(layout);
  $('repeat').replaceChildren(...ways.map(way => el('option', { value: way.id }, way.says)));
  if (ways.some(way => way.id === before)) $('repeat').value = before;
}

// ---- Lines ----

floor.onTap = spot => {
  const { kolam } = floor, [gap, on] = changeAt(kolam, spot);
  const all = ways.find(way => way.id === $('repeat').value).together(gap);
  if (on && all.some(one => all.includes(kolam.layout.gaps[one].rival))) {
    say('Lines can’t cross here in a way that repeats like that.');
    return;
  }
  put(kolam.with(all.map(one => [one, on])));
  say('');
  tell(spot);
};
floor.onMove = tell;

function tell(spot) {
  const { kolam } = floor, { dots, gaps } = kolam.layout, name = dot => `row ${dots[dot].row + 1} dot ${dots[dot].place + 1}`;
  const crossed = spot.gaps.find(gap => kolam.crossed[gap]), gap = gaps[crossed ?? spot.gaps[0]];
  $('spoken').textContent = `Between ${name(gap.a)} and ${name(gap.b)}: ${crossed === undefined ? 'the lines turn back' : 'the lines cross'}. ${$('lines').textContent}.`;
}

function say(text) { $('answer').textContent = text; }

async function joinLines() {
  const before = floor.kolam;
  $('join').disabled = true;
  try {
    const answer = await api('one-line', { method: 'POST', body: { code: before.code, keepSymmetry: $('keep').checked } });
    if (floor.kolam !== before) return;
    const kolam = before.with(answer.changed.map(gap => [gap, before.crossed[gap] ? 0 : 1])), { gaps } = kolam.layout;
    put(kolam, { marks: [(ctx, board) => ring(ctx, board, answer.changed.map(gap => gaps[gap]))] });
    const why = answer.note && `It could not stay fully even: ${answer.note[0].toLowerCase()}${answer.note.slice(1)}`;
    say([`Changed ${several(answer.changed.length, 'place')}${answer.fewest ? ', and no smaller change would do' : ''}.`, why].filter(Boolean).join(' '));
  } catch (problem) {
    say(problem.message);
    $('join').disabled = false;
  }
}

function ring(ctx, board, spots) {
  ctx.strokeStyle = '#f3b52f';
  ctx.lineWidth = 2 * board.ratio;
  for (const spot of spots) {
    const [x, y] = board.at(spot.x, spot.y);
    ctx.beginPath();
    ctx.arc(x, y, board.unit * .36, 0, 7);
    ctx.stroke();
  }
}

$('join').onclick = joinLines;
$('every').onclick = () => { put(Kolam.mat(floor.kolam.layout)); say(''); };
$('none').onclick = () => { put(new Kolam(floor.kolam.layout)); say(''); };

// Throw the dice for each set of places that belong together, then let the server turn the result into one line.
$('surprise').onclick = async () => {
  const { layout } = floor.kolam, fullest = ways.findLast(way => way.id !== 'half' && way.id !== 'third');
  const way = $('repeat').value === 'one' ? fullest : ways.find(one => one.id === $('repeat').value);
  const share = .55 + Math.random() * .3, changes = [], done = new Set();
  for (let gap = 0; gap < layout.straight; gap++) {
    if (done.has(gap)) continue;
    const all = way.together(gap), on = Math.random() < share ? 1 : 0;
    for (const one of all) {
      done.add(one);
      changes.push([one, on]);
    }
  }
  try {
    const thrown = new Kolam(layout).with(changes);
    const answer = await api('one-line', { method: 'POST', body: { code: thrown.code, keepSymmetry: true } });
    put(Kolam.read(answer.code));
    say('');
    watch();
  } catch (problem) {
    say(problem.message);
  }
};

function watch() {
  if (reducedMotion()) return;
  floor.marks = [];
  floor.play(floor.kolam.lines, { onEnd: () => { $('watch').textContent = 'Watch it drawn'; } });
  $('watch').textContent = 'Stop';
}

$('watch').onclick = () => {
  if (floor.playing) put(floor.kolam, { remember: false });
  else watch();
};
$('watch').hidden = reducedMotion();

$('undo').onclick = () => {
  future.push(floor.kolam);
  put(past.pop(), { remember: false });
  say('');
};
$('redo').onclick = () => {
  past.push(floor.kolam);
  put(future.pop(), { remember: false });
  say('');
};
document.addEventListener('keydown', e => {
  if (!(e.ctrlKey || e.metaKey) || e.target.matches('input[type=text], input[type=number]')) return;
  const again = e.key.toLowerCase() === 'y' || (e.key.toLowerCase() === 'z' && e.shiftKey);
  if (e.key.toLowerCase() !== 'z' && !again) return;
  e.preventDefault();
  $(again ? 'redo' : 'undo').click();
});

// ---- Keeping it ----

$('print').onclick = () => printKolam(floor.kolam);
$('picture').onclick = () => savePicture(floor.kolam);
$('link').onclick = async () => {
  try {
    await navigator.clipboard.writeText(`${location.origin}/draw?k=${floor.kolam.code}`);
    $('link').textContent = 'Link copied';
  } catch {
    $('link').textContent = 'Copy it from the address bar';
  }
  setTimeout(() => { $('link').textContent = 'Copy its link'; }, 2500);
};

if (edit) $('write').textContent = 'Back to the page';

let start;
try {
  start = asked && Kolam.read(asked);
} catch {
  say('That link has no kolam in it, so here is a fresh one.');
}
put(start || Kolam.mat(Layout.parse('1-3-5-7-5-3-1')));
