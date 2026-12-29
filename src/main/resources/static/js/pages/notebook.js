import { $, api, el } from '../page.js';
import { page, settle } from '../cards.js';
import { capital, several } from '../words.js';

const form = $('filter'), list = $('pages');
let asked = 0, at = 1;

async function start() {
  const { district, occasion, source } = await api('entries/choices');
  fill('district', district.map(({ value }) => [value, value]));
  fill('occasion', occasion.map(({ value }) => [value, value]));
  fill('source', source.map(({ value }) => [value, { told: 'taught to someone', seen: 'written down while watching',
    photo: 'photographed on the ground', published: 'found in a video, a book or a paper', own: 'known by heart',
    starter: 'drawn for this site', random: 'made at random by this site' }[value]]));
  $('place').hidden = !district.length;
  $('day').hidden = !occasion.length;
  for (const [name, value] of new URLSearchParams(location.search)) if (form.elements[name]) form.elements[name].value = value;
  look();
}

function fill(name, options) {
  form.elements[name].append(...options.map(([value, says]) => el('option', { value }, says)));
}

async function look(next = 1) {
  const turn = ++asked, wanted = new URLSearchParams([...new FormData(form)].filter(([, value]) => value));
  history.replaceState(null, '', `/notebook${wanted.size ? `?${wanted}` : ''}`);
  wanted.set('page', next);
  try {
    const { cards, total, pages } = await api(`entries?${wanted}`);
    if (turn !== asked) return;
    at = next;
    if (next === 1) list.replaceChildren();
    list.append(...cards.map(card => page(card)));
    settle(list);
    $('found').textContent = total ? capital(several(total, 'kolam')) : 'Nothing like that has been written down yet.';
    $('more').hidden = at >= pages;
  } catch (problem) {
    $('found').textContent = problem.message;
  }
}

let typing;
form.addEventListener('input', e => {
  clearTimeout(typing);
  typing = setTimeout(look, e.target.name === 'q' ? 300 : 0);
});
form.addEventListener('submit', e => {
  e.preventDefault();
  look();
});
$('more').onclick = () => look(at + 1);
addEventListener('resize', () => settle(list));
start();
