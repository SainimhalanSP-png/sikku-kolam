import { $, api, el, me, reducedMotion, trying } from '../page.js';
import { Kolam, readStrokes } from '../kolam.js';
import { Floor } from '../floor.js';
import { Pen } from '../pen.js';
import { Trace } from '../trace.js';
import { titleOf, page, settle } from '../cards.js';
import { capital, day, evenness, lines, several, size, telling } from '../words.js';
import { printKolam, savePicture } from '../output.js';

const id = location.pathname.split('/')[2];
let entry, kolam, pen, trace, recorded, workedOut;

api(`entries/${encodeURIComponent(id)}`).then(show, problem => {
  $('record').className = 'plain wall';
  $('record').replaceChildren(el('h1', {}, 'That page is not here'), el('p', {}, problem.message),
    el('p', { class: 'actions' }, el('a', { class: 'button', href: '/notebook' }, 'Open the notebook')));
});

function show(opened) {
  const { mine, same, near } = opened;
  entry = opened.entry;
  kolam = Kolam.read(entry.code);
  const title = titleOf(entry);
  document.title = `${title} - Sikku`;
  $('name').textContent = title;
  if (entry.name && entry.nameTamil) {
    $('name-tamil').hidden = false;
    $('name-tamil').textContent = entry.nameTamil;
  }
  if (!entry.name && entry.nameTamil) $('name').lang = 'ta';

  tell();
  if (entry.photo) {
    $('photo').hidden = false;
    $('photo').append(el('img', { src: `/api/entries/${entry.id}/photo`, alt: `Photograph of ${title}` }));
    if (entry.photoCredit) $('photo').append(el('figcaption', {}, `Photograph: ${entry.photoCredit}`));
  }
  api(`facts?code=${entry.code}`).then(facts => {
    $('facts').textContent = `${size(facts)} ${evenness(facts)}`;
  });
  $('on-board').href = `/draw?k=${entry.code}`;
  relatives(same, near);
  if (mine) mineToo();
  draw();
  buttons();
}

function tell() {
  const words = telling(entry);
  $('told').append(...[
    words && el('p', { class: 'telling' }, words),
    ...entry.notes ? lines(entry.notes) : [],
    entry.citation && el('p', { class: 'citation' }, 'From ', linked(entry.citation)),
    entry.status === 'waiting' && el('p', { class: 'answer' }, trying ? 'Only you can see this page. Nobody checks new pages on this copy of the site.'
      : 'Only you and the notebook’s keeper can see this page until the keeper has checked it.'),
    entry.status === 'returned' && el('p', { class: 'answer' }, `The keeper sent this page back${entry.reply ? `: ${entry.reply}` : '.'} Change it and it will be checked again.`),
  ].filter(Boolean));
  $('written').textContent = !entry.addedByName ? 'One of the pages this notebook started with.'
    : `Written down by ${entry.addedByName} on ${day(entry.added)}.`;
}

// Brackets belong to an address when they come in pairs. A full stop at its end belongs to the sentence.
const ADDRESS = /https?:\/\/(?:\([^\s()]*\)|[^\s()])*(?:\([^\s()]*\)|[^\s().,;:])/;

function linked(text) {
  const found = text.match(ADDRESS);
  if (!found) return text;
  const [url] = found, end = found.index + url.length;
  return el('span', {}, text.slice(0, found.index), el('a', { href: url, rel: 'noopener' }, url), text.slice(end));
}

function relatives(same, near) {
  const box = $('relatives');
  if (same.length) {
    box.append(el('h2', {}, 'The same kolam on other pages'), el('ul', { class: 'drawn small' }, same.map(card => page(card, { unit: 7 }))));
  }
  if (near.length) {
    box.append(el('h2', {}, 'Nearly the same'), el('ul', { class: 'drawn small' }, near.map(({ card, different }) =>
      page(card, { unit: 7, note: `${capital(several(different, 'place'))} differ${different === 1 ? 's' : ''}`,
        href: `/compare?a=${entry.code}&b=${card.code}` }))));
  }
  settle(box);
}

// ---- Drawn in order ----

function draw() {
  const room = $('drawing').clientWidth, { layout } = kolam;
  const unit = [42, 35, 28, 21, 17.5, 14, 10.5, 7].find(u => (layout.width + 2) * u <= room && (layout.height + 2) * u <= 640) ?? 5;
  pen = new Pen($('drawing'), kolam, { unit, label: `${titleOf(entry)}, drawn`, onMove: report });
  settle($('drawing'));

  workedOut = kolam.lines.toSorted((a, b) => b.length - a.length);
  recorded = entry.strokes && readStrokes(kolam, entry.strokes);
  if (recorded) {
    const choice = (value, says, checked) => el('label', { class: 'tick' },
      el('input', { type: 'radio', name: 'order', value, checked, onchange: () => pen.load(value === 'hand' ? recorded : workedOut) }), says);
    $('order-from').append(choice('hand', 'As the hand drew it', true), choice('site', 'Worked out from the lines', false));
  } else {
    const nobody = 'Nobody has recorded how a hand draws this one, so this order is worked out from the lines.';
    $('order-from').textContent = { starter: nobody, random: nobody,
      photo: 'A photograph doesn’t show which way the hand went, so this order is worked out from the lines.',
    }[entry.source] ?? 'The drawing order was not recorded, so this one is worked out from the lines.';
  }
  pen.load(recorded || workedOut);
  $('play').hidden = reducedMotion();
}

function report({ at, stops, strokes, playing }) {
  $('play').textContent = playing ? 'Pause' : at > 0 && at < stops.length ? 'Go on' : 'Watch it drawn';
  const done = Math.ceil(at), stop = stops[Math.max(0, done - 1)];
  $('progress').textContent = at <= 0 || at >= stops.length ? ''
    : `${strokes.length > 1 ? `Line ${stop.stroke + 1} of ${strokes.length}, turn ${stop.place + 1} of ${strokes[stop.stroke].length}` : `Turn ${done} of ${stops.length}`}`;
}

function buttons() {
  $('play').onclick = () => pen.playing ? pen.pause() : pen.play(+$('speed').value);
  $('speed').onchange = () => { pen.speed = +$('speed').value; };
  $('back').onclick = () => { pen.playing = false; pen.move(Math.ceil(pen.at) - 1); };
  $('forward').onclick = () => { pen.playing = false; pen.move(pen.at >= pen.stops.length ? 1 : Math.floor(pen.at) + 1); };
  $('print').onclick = () => printKolam(kolam, titleOf(entry));
  $('picture').onclick = () => savePicture(kolam, titleOf(entry));
  $('practise').onclick = practise;
  $('faint').onchange = () => {
    trace.guide = trace.floor.faint = $('faint').checked ? .22 : 0;
    trace.floor.draw();
  };
  $('practice-undo').onclick = () => trace.undo();
  $('practice-again').onclick = () => trace.start(kolam);
  $('practice-close').onclick = () => $('practice').close();
}

// ---- Practising ----

function practise() {
  $('practice').showModal();
  trace ??= new Trace(new Floor($('practice-floor'), { label: 'Dots to practise on', largest: 100 }), { onChange: practised });
  $('faint').checked = true;
  trace.guide = .22;
  trace.start(kolam);
}

function practised({ strokes, drawn, whole, finished }) {
  $('practice-undo').disabled = !strokes.length;
  const usual = (recorded || workedOut).length;
  $('practice-says').textContent = finished
    ? `Finished in ${several(strokes.length, 'stroke')}. ${recorded ? 'The recorded hand took' : 'It can be done in'} ${several(usual, 'stroke')}.`
    : strokes.length ? `${drawn.size} of ${whole.length} turns done, in ${several(strokes.length, 'stroke')}.`
      : 'Put your finger or the mouse on a line and follow it round the dots.';
}

// ---- For whoever wrote the page, and for the keeper ----

async function mineToo() {
  const box = $('keeper'), person = await me;
  box.hidden = false;
  const problem = el('p', { class: 'answer', role: 'status' });
  const act = (path, options, then) => async () => {
    try {
      await api(path, options);
      then();
    } catch (error) {
      problem.textContent = error.message;
    }
  };
  if (person?.keeper && entry.status !== 'shown') {
    const reply = el('input', { type: 'text', id: 'reply', maxlength: 300 });
    box.append(el('h2', {}, 'Waiting for you to check'), el('p', { class: 'actions' },
      el('button', { type: 'button', class: 'button', onclick: act(`entries/${id}/decision`, { method: 'POST', body: { show: true } }, () => location.reload()) }, 'Show it in the notebook')),
      el('label', { class: 'field', for: 'reply' }, 'Or send it back and say what is missing'), reply, ' ',
      el('button', { type: 'button', class: 'quiet', onclick: () => act(`entries/${id}/decision`, { method: 'POST', body: { show: false, reply: reply.value } }, () => location.reload())() }, 'Send it back'));
  }
  const sure = el('span', { hidden: true }, 'This can’t be undone. ',
    el('button', { type: 'button', class: 'quiet', onclick: act(`entries/${id}`, { method: 'DELETE' }, () => { location.href = '/account'; }) }, 'Take it out for good'));
  box.append(el('p', { class: 'actions tight' }, el('a', { href: `/add?edit=${id}` }, 'Change what is written'),
    el('button', { type: 'button', class: 'quiet', onclick: () => { sure.hidden = !sure.hidden; } }, 'Take this page out'), sure), problem);
}
