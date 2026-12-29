// Things every page needs.

export async function api(path, { method = 'GET', body, form } = {}) {
  let answer;
  try {
    answer = await fetch(`/api/${path}`, {
      method,
      headers: body ? { 'Content-Type': 'application/json' } : {},
      body: form ?? (body && JSON.stringify(body)),
    });
  } catch {
    throw new Error('The site did not answer. Check that it is still running, then try again.');
  }
  const text = await answer.text();
  const data = text ? JSON.parse(text) : null;
  if (!answer.ok) throw Object.assign(new Error(data?.message ?? 'Something went wrong. Try again.'), { status: answer.status });
  return data;
}

export const $ = id => document.getElementById(id);

export function el(name, attributes = {}, ...children) {
  const element = document.createElement(name);
  for (const [key, value] of Object.entries(attributes)) {
    if (value === null || value === undefined || value === false) continue;
    if (key.startsWith('on')) element.addEventListener(key.slice(2), value);
    else element.setAttribute(key, value === true ? '' : value);
  }
  element.append(...children.flat().filter(child => child !== null && child !== undefined && child !== false));
  return element;
}

export const count = (n, one, many = one + 's') => `${n === 1 ? 'One' : n} ${n === 1 ? one : many}`;

export const reducedMotion = () => matchMedia('(prefers-reduced-motion: reduce)').matches;

// A copy of the site for visitors. Nobody checks new pages there, and they don't last.
export const trying = document.body.classList.contains('trying');

// Who is signed in. Asked once per page.
export const me = api('account').then(answer => answer.person ?? null, () => null);

me.then(person => {
  if (person) $('account-link').textContent = person.name;
});
