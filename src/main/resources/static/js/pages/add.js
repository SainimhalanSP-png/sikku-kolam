import { $, api, el, me } from '../page.js';
import { Kolam, readStrokes, writeStrokes } from '../kolam.js';
import { Floor } from '../floor.js';
import { Trace } from '../trace.js';
import { several } from '../words.js';

const RELATIONS = ['mother', 'grandmother', 'mother-in-law', 'aunt', 'sister', 'neighbour', 'teacher', 'friend'];
const OCCASIONS = ['every day', 'Fridays', 'Margazhi', 'Pongal', 'Karthigai Deepam', 'Deepavali', 'Navaratri', 'Tamil New Year',
  'weddings', 'temple festivals', 'practice in a notebook'];
const DISTRICTS = ['Ariyalur', 'Chengalpattu', 'Chennai', 'Coimbatore', 'Cuddalore', 'Dharmapuri', 'Dindigul', 'Erode', 'Kallakurichi',
  'Kancheepuram', 'Kanniyakumari', 'Karur', 'Krishnagiri', 'Madurai', 'Mayiladuthurai', 'Nagapattinam', 'Namakkal', 'Nilgiris', 'Perambalur',
  'Pudukkottai', 'Ramanathapuram', 'Ranipet', 'Salem', 'Sivaganga', 'Tenkasi', 'Thanjavur', 'Theni', 'Thoothukudi', 'Tiruchirappalli',
  'Tirunelveli', 'Tirupathur', 'Tiruppur', 'Tiruvallur', 'Tiruvannamalai', 'Tiruvarur', 'Vellore', 'Viluppuram', 'Virudhunagar',
  'Puducherry', 'Karaikal', 'Palakkad, Kerala', 'Thiruvananthapuram, Kerala', 'Bengaluru, Karnataka', 'Chittoor, Andhra Pradesh'];
const FIELDS = ['name', 'nameTamil', 'source', 'citation', 'taughtBy', 'relation', 'credit', 'place', 'district', 'learnt', 'occasion', 'notes'];

const asked = new URLSearchParams(location.search), editing = asked.get('edit'), form = $('form');
const DRAFT = editing ? `writing-${editing}` : 'writing';
const photographed = () => form.elements.source.value === 'photo';
let kolam, floor, trace, strokes = null, brought = null, hasPhoto = false;

for (const [list, words] of [['relations', RELATIONS], ['districts', DISTRICTS], ['occasions', OCCASIONS]]) {
  $(list).append(...words.map(value => el('option', { value })));
}

if (editing) api(`entries/${encodeURIComponent(editing)}`).then(({ entry, mine }) => {
  if (!mine) throw new Error('Only the person who wrote this page can change it.');
  const back = asked.get('k');
  open(back ?? entry.code);
  fill(back && kept() || entry);
  // An order belongs to one kolam. If the kolam was changed on the board, it has to be shown again.
  if (kolam.code === entry.code) strokes = entry.strokes;
  hasPhoto = entry.photo;
  $('agreed').checked = true;
  $('title').textContent = 'Change this page';
  $('save').textContent = 'Save the changes';
  showOrder();
}).catch(problem => {
  $('first').hidden = false;
  $('first').replaceChildren(el('h1', {}, 'That page can’t be changed'), el('p', {}, problem.message));
});
else if (asked.get('k')) {
  try {
    open(asked.get('k'));
    const before = kept();
    if (before) {
      fill(before);
      if (before.code === kolam.code) strokes = before.strokes;
    }
    showOrder();
  } catch {
    $('form').hidden = true;
    $('first').hidden = false;
  }
} else $('first').hidden = false;

function open(code) {
  kolam = Kolam.read(code);
  form.hidden = false;
  floor = new Floor($('floor'), { label: 'The kolam you are adding' });
  floor.show(kolam);
  $('board').href = `/draw?k=${kolam.code}${editing ? `&edit=${encodeURIComponent(editing)}` : ''}`;
  // If they come from the photo page, they don't have to look for the file again.
  const read = JSON.parse(sessionStorage.getItem('photo-read') ?? 'null');
  if (read?.code === kolam.code) {
    brought = new File([Uint8Array.from(atob(read.jpeg), letter => letter.charCodeAt(0))], 'kolam.jpg', { type: 'image/jpeg' });
  }
  suit();
}

me.then(person => {
  $('sign-in').hidden = !!person;
  $('sign-in-link').href = `/account?then=${encodeURIComponent(location.pathname + location.search)}`;
});

// ---- The questions ----

function fill(entry) {
  for (const name of FIELDS) {
    const field = form.elements[name];
    if (entry[name]) field.value = entry[name];
    else if (field.matches?.('input, textarea')) field.value = '';
  }
  suit();
}

function answers() {
  const data = Object.fromEntries(FIELDS.map(name => [name, form.elements[name].value.trim() || null]));
  return { ...data, code: kolam.code, strokes: photographed() ? null : strokes, agreed: $('agreed').checked };
}

// Only ask what goes with how they know the kolam.
function suit() {
  const source = form.elements.source.value || 'unknown', relation = $('relation').value.trim();
  for (const part of form.querySelectorAll('[data-for]')) part.hidden = !part.dataset.for.split(' ').includes(source);
  $('credit-relation').textContent = relation ? `Only as “${relation}”` : 'Only as who they are to me';
  $('brought').hidden = !(photographed() && brought && !$('picture').files[0]);
  if (photographed() && trace?.active) stopTracing();
  else showOrder();
}

// What was written so far, in case they go to the board or sign in halfway.
function keep() {
  sessionStorage.setItem(DRAFT, JSON.stringify(answers()));
}

function kept() {
  return JSON.parse(sessionStorage.getItem(DRAFT) ?? 'null');
}

form.addEventListener('input', () => {
  suit();
  keep();
});

// ---- The way the hand goes ----

function showOrder() {
  const recording = trace?.active;
  for (const id of ['undo', 'again', 'skip']) $(id).hidden = !recording;
  $('record').hidden = recording || photographed();
  $('board').hidden = recording;
  if (recording) return;
  $('record').textContent = strokes ? 'Show it again' : 'Show the way the hand goes';
  $('order-says').textContent = photographed() ? 'A photograph doesn’t show which way the hand went. The page will say that the site worked out an order.'
    : strokes ? `The way the hand goes is written down: ${several(strokes.split(' ').length, 'stroke')}.`
    : form.elements.source.value === 'published' ? 'If you can see the hand at work there, follow the line the same way. If not, leave this out.'
    : 'Which way does the hand go? A photograph can’t show it, but you can.';
}

$('record').onclick = () => {
  trace ??= new Trace(floor, { onChange: traced });
  trace.start(kolam);
  showOrder();
};

function traced({ strokes: done, drawn, whole, finished }) {
  $('undo').disabled = !done.length;
  if (!finished) {
    $('order-says').textContent = done.length ? `${drawn.size} of ${whole.length} turns, ${several(done.length, 'stroke')} so far. Go on with the next line.`
      : 'Start where the hand starts and follow the line. Lift your finger where the hand is lifted.';
    return;
  }
  strokes = writeStrokes(done);
  setTimeout(() => {
    stopTracing();
    floor.play(readStrokes(kolam, strokes));
  }, 500);
}

function stopTracing() {
  trace.stop();
  floor.show(kolam);
  showOrder();
  keep();
}

$('undo').onclick = () => trace.undo();
$('again').onclick = () => trace.start(kolam);
$('skip').onclick = stopTracing;

// ---- Saving ----

form.onsubmit = async e => {
  e.preventDefault();
  const picture = $('picture').files[0] ?? (photographed() ? brought : null);
  $('problem').textContent = photographed() && !picture && !hasPhoto ? 'Add the photograph too, so that others can hold it next to the drawing.' : '';
  if ($('problem').textContent) return;
  $('save').disabled = true;
  try {
    const { id } = await api(editing ? `entries/${editing}` : 'entries', { method: editing ? 'PUT' : 'POST', body: answers() });
    sessionStorage.removeItem(DRAFT);
    sessionStorage.removeItem('photo-read');
    if (picture) {
      const body = new FormData();
      body.append('picture', picture);
      body.append('credit', $('photoCredit').value);
      try {
        await api(`entries/${id}/photo`, { method: 'PUT', form: body });
      } catch (problem) {
        // The page itself is safe. Send them where they can try the photograph again.
        history.replaceState(null, '', `/add?edit=${id}`);
        throw new Error(`The page is saved, but not the photograph. ${problem.message}`);
      }
    }
    location.href = `/kolam/${id}`;
  } catch (problem) {
    $('problem').textContent = problem.status === 401 ? 'Sign in first. What you wrote is kept.' : problem.message;
    $('save').disabled = false;
  }
};
