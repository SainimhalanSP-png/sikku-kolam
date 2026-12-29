import { $, api, me, trying } from '../page.js';
import { page } from '../cards.js';

// Where they came from. Only ever a page of this site, whatever the link says.
const asked = new URL(new URLSearchParams(location.search).get('then') ?? '/account', location.origin);
const then = asked.origin === location.origin && asked.pathname !== '/account' ? asked.href : null;
let making = false;

const STATUS = { waiting: trying ? 'Only you can see it' : 'Waiting to be checked', returned: 'Sent back to you', shown: 'In the notebook' };

me.then(async person => {
  if (!person) {
    $('outside').hidden = false;
    if (then) $('why').textContent = 'Sign in to write in the notebook. What you have drawn will still be there.';
    $('name').focus();
    return;
  }
  $('inside').hidden = false;
  $('hello').textContent = person.name;
  const mine = await api('mine');
  $('none').hidden = mine.length > 0;
  $('mine').append(...mine.map(card => page(card, { note: STATUS[card.status] })));
  if (person.keeper) {
    const waiting = await api('waiting');
    $('waiting').hidden = !waiting.length;
    $('waiting-list').append(...waiting.map(card => page(card)));
  }
});

$('other').onclick = () => {
  making = !making;
  $('title').textContent = $('go').textContent = making ? 'Make an account' : 'Sign in';
  $('other').textContent = making ? 'I already have one' : 'Make a new account';
  $('password').autocomplete = making ? 'new-password' : 'current-password';
  $('password-help').hidden = !making;
  $('problem').textContent = '';
};

$('form').onsubmit = async e => {
  e.preventDefault();
  $('go').disabled = true;
  try {
    await api(making ? 'account/new' : 'account/sign-in', { method: 'POST', body: { name: $('name').value, password: $('password').value } });
    location.href = then ?? '/account';
  } catch (problem) {
    $('problem').textContent = problem.message;
    $('go').disabled = false;
  }
};

$('out').onclick = async () => {
  await api('account/sign-out', { method: 'POST' });
  location.href = '/';
};
