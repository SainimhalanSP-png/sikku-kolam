import { $, api } from '../page.js';
import { Kolam, Layout, points } from '../kolam.js';
import { corners, plane } from '../plane.js';
import { dotControls } from '../dots.js';
import { changeAt } from '../touch.js';
import { count, several } from '../words.js';

const canvas = $('canvas'), ctx = canvas.getContext('2d');
const YELLOW = '#f3b52f';
const EXAMPLE = { picture: '/img/stone-floor.jpg', rows: '2-4-6-4-2', rings: [[507, 227], [254, 500], [893, 484], [648, 776]] };
let picture, view, look, kolam, layout, handles, pinned, doubtful, held = null, fixed = [];

const dots = dotControls(lay);
lay(Layout.parse('1-3-5-7-5-3-1'));

function lay(next) {
  layout = next;
  dots.show(layout);
  $('middles-row').hidden = layout.staggered;
  forget();
  if (picture) place();
}

function forget() {
  kolam = null;
  doubtful = [];
  $('next').hidden = $('again').hidden = true;
  $('answer').textContent = '';
  $('read').disabled = !picture || !corners(layout);
}

// ---- The photo ----

$('file').onchange = () => $('file').files[0] && open($('file').files[0]);
$('photo').ondragover = e => e.preventDefault();
$('photo').ondrop = e => {
  e.preventDefault();
  if (e.dataTransfer.files[0]) open(e.dataTransfer.files[0]);
};
$('other').onclick = () => $('file').click();

$('example').onclick = async () => {
  const photo = await (await fetch(EXAMPLE.picture)).blob();
  lay(Layout.parse(EXAMPLE.rows));
  await open(photo);
  handles.forEach((handle, i) => { handle.at = EXAMPLE.rings[i]; });
  spread();
  $('credit').hidden = false;
  $('says').textContent = 'The marks are on the dots already, so the lines can be read.';
};

async function open(file) {
  try {
    const bitmap = await createImageBitmap(file, { imageOrientation: 'from-image' });
    // A phone photo has far more pixels than are needed to see a line.
    const scale = Math.min(1, 1600 / Math.max(bitmap.width, bitmap.height));
    picture = document.createElement('canvas');
    picture.width = Math.round(bitmap.width * scale);
    picture.height = Math.round(bitmap.height * scale);
    picture.getContext('2d').drawImage(bitmap, 0, 0, picture.width, picture.height);
  } catch {
    $('says').textContent = 'That file could not be opened as a picture. Use a JPEG or PNG.';
    return;
  }
  $('drop').hidden = $('credit').hidden = true;
  canvas.hidden = $('other').hidden = false;
  $('says').textContent = 'Drag the rings onto their dots.';
  size();
  forget();
  place();
}
new ResizeObserver(() => picture && (size(), draw())).observe($('photo'));

function size() {
  const { clientWidth: width, clientHeight: height } = $('photo'), ratio = Math.min(2, devicePixelRatio || 1);
  canvas.width = Math.round(width * ratio);
  canvas.height = Math.round(height * ratio);
  const zoom = Math.min(canvas.width / picture.width, canvas.height / picture.height);
  view = { zoom, ratio, left: (canvas.width - picture.width * zoom) / 2, top: (canvas.height - picture.height * zoom) / 2 };
}

const onScreen = ([x, y]) => [view.left + x * view.zoom, view.top + y * view.zoom];

// ---- The marks ----

// Start with the dots in the middle of the picture, filling most of it.
function place() {
  const four = corners(layout);
  $('read').disabled = !four;
  if (!four) {
    $('says').textContent = 'A photo can be read when the dots are more than a single row.';
    handles = null;
    draw();
    return;
  }
  const unit = .74 * Math.min(picture.width / (layout.width || 1), picture.height / (layout.height || 1));
  handles = four.map(dot => ({ dot, at: [picture.width / 2 + dot.x * unit, picture.height / 2 + (dot.y - layout.height / 2) * unit] }));
  pinned = new Map();
  spread();
}

// Every other dot follows from the four rings, unless it was moved by hand.
function spread() {
  const next = plane(handles.map(({ dot }) => [dot.x, dot.y]), handles.map(({ at }) => at));
  if (!next) return;
  look = next;
  fixed = layout.dots.map(dot => {
    const [x, y] = look([dot.x, dot.y]), [dx, dy] = pinned.get(dot.index) ?? [0, 0];
    return [x + dx, y + dy];
  });
  draw();
}

function pointer(e) {
  const box = canvas.getBoundingClientRect();
  return [((e.clientX - box.left) * view.ratio - view.left) / view.zoom, ((e.clientY - box.top) * view.ratio - view.top) / view.zoom];
}

canvas.onpointerdown = e => {
  if (!handles) return;
  const at = pointer(e), reach = 26 * view.ratio / view.zoom, far = ([x, y]) => Math.hypot(x - at[0], y - at[1]);
  if (kolam) {
    const spot = places().filter(one => far(one.at) < reach).sort((a, b) => far(a.at) - far(b.at))[0];
    if (spot) change(spot);
    return;
  }
  const ring = handles.filter(one => far(one.at) < 1.3 * reach).sort((a, b) => far(a.at) - far(b.at))[0];
  const mark = layout.dots.filter(dot => far(fixed[dot.index]) < .7 * reach).sort((a, b) => far(fixed[a.index]) - far(fixed[b.index]))[0];
  if (!ring && !mark) return;
  canvas.setPointerCapture(e.pointerId);
  held = ring ? { ring, from: at, was: ring.at } : { mark, from: at, was: pinned.get(mark.index) ?? [0, 0] };
};
canvas.onpointermove = e => {
  if (!held) return;
  const [x, y] = pointer(e), dx = x - held.from[0], dy = y - held.from[1];
  const to = [held.was[0] + dx, held.was[1] + dy];
  if (held.ring) held.ring.at = [Math.max(0, Math.min(picture.width, to[0])), Math.max(0, Math.min(picture.height, to[1]))];
  else pinned.set(held.mark.index, to);
  spread();
};
canvas.onpointerup = canvas.onpointercancel = () => { held = null; };

// The rings can be moved with the keyboard too: Tab picks the next one, arrows move it.
let chosen = 0;
canvas.onkeydown = e => {
  const way = { ArrowUp: [0, -1], ArrowDown: [0, 1], ArrowLeft: [-1, 0], ArrowRight: [1, 0] }[e.key];
  if (!handles || kolam) return;
  if (e.key === ' ') chosen = (chosen + 1) % 4;
  else if (way) {
    const by = (e.shiftKey ? 12 : 2) / view.zoom, { at } = handles[chosen];
    handles[chosen].at = [at[0] + by * way[0], at[1] + by * way[1]];
  } else return;
  e.preventDefault();
  spread();
};

// ---- Reading ----

$('read').onclick = async () => {
  $('read').disabled = true;
  $('answer').textContent = 'Reading …';
  try {
    const body = new FormData();
    body.append('picture', await new Promise(done => picture.toBlob(done, 'image/jpeg', .9)), 'kolam.jpg');
    body.append('rows', layout.name);
    body.append('dots', fixed.flatMap(([x, y]) => [(x / picture.width).toFixed(5), (y / picture.height).toFixed(5)]).join(','));
    body.append('middles', !layout.staggered && $('middles').checked);
    const answer = await api('photo', { method: 'POST', form: body });
    kolam = Kolam.read(answer.code);
    doubtful = answer.doubtful;
    report();
  } catch (problem) {
    $('answer').textContent = problem.message;
  }
  $('read').disabled = false;
};

function report() {
  const lines = count(kolam.lines.length, 'line').toLowerCase();
  $('answer').textContent = doubtful.length
    ? `Read as ${lines}. ${count(doubtful.length, 'place')} ${doubtful.length === 1 ? 'was' : 'were'} hard to see and ${doubtful.length === 1 ? 'has' : 'have'} a yellow ring. Look at the photo there, and tap to change what is wrong.`
    : `Read as ${lines}. Check it against the photo, and tap any place that is wrong.`;
  $('says').textContent = 'Tap between two dots to change it.';
  $('next').hidden = $('again').hidden = false;
  $('write').href = `/add?k=${kolam.code}`;
  $('board').href = `/draw?k=${kolam.code}`;
  draw();
}

// Their own photo goes along to the page they write. The example belongs to somebody else and stays here.
$('write').onclick = () => {
  sessionStorage.removeItem('photo-read');
  if (!$('credit').hidden) return;
  try {
    sessionStorage.setItem('photo-read', JSON.stringify({ code: kolam.code, jpeg: picture.toDataURL('image/jpeg', .85).split(',')[1] }));
  } catch {
    // No room for it in this browser. They can choose the file again on the next page.
  }
};

$('again').onclick = () => {
  forget();
  $('says').textContent = 'Drag the rings and the small marks onto their dots.';
  draw();
};

function places() {
  return layout.gaps.filter(gap => gap.rival < gap.index && (!gap.slanted || $('middles').checked)).map(gap => {
    const [a, b] = [fixed[gap.a], fixed[gap.b]];
    return { gaps: gap.rival >= 0 ? [gap.rival, gap.index] : [gap.index], at: [(a[0] + b[0]) / 2, (a[1] + b[1]) / 2] };
  });
}

function change(spot) {
  kolam = kolam.with([changeAt(kolam, spot)]);
  doubtful = doubtful.filter(gap => !spot.gaps.includes(gap));
  report();
}

$('middles').onchange = () => {
  if (kolam) $('read').click();
};

// ---- Drawing over the photo ----

function draw() {
  ctx.clearRect(0, 0, canvas.width, canvas.height);
  ctx.drawImage(picture, view.left, view.top, picture.width * view.zoom, picture.height * view.zoom);
  if (!handles) return;
  const { ratio } = view;
  if (kolam) {
    ctx.lineJoin = 'round';
    for (const [width, colour] of [[6, 'rgba(20,30,50,.55)'], [2.6, '#8fd3ff']]) {
      ctx.lineWidth = width * ratio;
      ctx.strokeStyle = colour;
      for (const line of kolam.lines) {
        ctx.beginPath();
        for (const step of line) for (const p of points(layout, step, .12)) ctx.lineTo(...onScreen(bent(p)));
        ctx.closePath();
        ctx.stroke();
      }
    }
    ctx.lineWidth = 3 * ratio;
    ctx.strokeStyle = YELLOW;
    for (const gap of doubtful) {
      const { a, b } = layout.gaps[gap];
      ring([(fixed[a][0] + fixed[b][0]) / 2, (fixed[a][1] + fixed[b][1]) / 2], 11);
    }
    return;
  }
  for (const at of fixed) {
    const [x, y] = onScreen(at);
    for (const [size, colour] of [[4.6, 'rgba(20,30,50,.75)'], [2.8, '#fff']]) {
      ctx.fillStyle = colour;
      ctx.beginPath();
      ctx.arc(x, y, size * ratio, 0, 7);
      ctx.fill();
    }
  }
  for (const [i, { at }] of handles.entries()) {
    for (const [width, colour] of [[6, 'rgba(20,30,50,.6)'], [3, YELLOW]]) {
      ctx.lineWidth = width * ratio;
      ctx.strokeStyle = colour;
      ring(at, document.activeElement === canvas && i === chosen ? 18 : 14);
    }
  }
}

function ring(at, size) {
  ctx.beginPath();
  ctx.arc(...onScreen(at), size * view.ratio, 0, 7);
  ctx.stroke();
}

// Where a point of the kolam falls in the photo. Dots moved by hand pull the line near them along.
function bent([x, y]) {
  const [u, v] = look([x, y]);
  let dx = 0, dy = 0, all = 0;
  for (const dot of layout.dots) {
    const far = Math.hypot(dot.x - x, dot.y - y);
    if (far > 1.7) continue;
    const pull = (1 - far / 1.7) ** 2, [px, py] = pinned.get(dot.index) ?? [0, 0];
    dx += pull * px;
    dy += pull * py;
    all += pull;
  }
  return all ? [u + dx / all, v + dy / all] : [u, v];
}
