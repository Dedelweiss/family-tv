// The tutorials of the options, served by the TV while its panel is open. A key is sent once and never shown again.
const $ = id => document.getElementById(id);
const PAGES = ['album', 'relay', 'spotify', 'street'];
const WRONG = {
  album: 'Ce n’est pas le lien d’un album partagé iCloud.', relay: 'Il faut l’adresse seule, qui commence par https://.',
  spotify: 'Un Client ID fait 32 caractères : des chiffres et des lettres de a à f.', street: 'Une clé Google commence par AIza et fait 39 caractères.',
  answer: 'Ce n’est pas la bonne adresse. Refaites la connexion, puis copiez-la en entier.',
};
const FAILED = {
  relay: 'Le relais ne reconnaît pas la télé. Vérifiez que DOOR contient bien le code du début, attendez une minute, puis réessayez.',
  spotify: 'Spotify a refusé. Refaites la connexion : son adresse ne sert qu’une fois.',
};
const GONE = 'La télé ne répond plus. Rouvrez l’option sur la télé, puis entrez son nouveau code.';
let code = new URLSearchParams(location.search).get('code') || '';
let known = false;

const say = (form, text, kind = '') => { const p = form.querySelector('.said'); p.textContent = text; p.className = 'said ' + kind; };

async function ask(path, body) {
  const [name, more = ''] = path.split('?');
  const res = await fetch(`${name}?code=${encodeURIComponent(code)}&${more}`, body === undefined ? {} : { method: 'POST', body }).catch(() => null);
  return res ? res.json().catch(() => ({ error: 'gone' })) : { error: 'gone' };
}

function show() {
  const page = PAGES.includes(location.hash.slice(1)) ? location.hash.slice(1) : 'home';
  $('gate').hidden = known;
  for (const p of ['home', ...PAGES]) $(p).hidden = !known || p !== page;
  for (const p of PAGES) p === page ? $('to-' + p).setAttribute('aria-current', 'page') : $('to-' + p).removeAttribute('aria-current');
  scrollTo(0, 0);
}

async function enter() {
  const info = await ask('/info');
  known = !info.error;
  if (known) {
    for (const p of PAGES) $('to-' + p).classList.toggle('on', info.on[p]);
    for (const id of ['door', 'referrer', 'back']) $(id).textContent = info[id];
    history.replaceState(null, '', location.pathname + location.hash); // the code does not stay in the address
  }
  show();
  return info.error;
}

/** Another code is needed: the page keeps what was typed. */
function shut(text) {
  known = false;
  show();
  say($('gate'), text, 'bad');
  $('code').focus();
}

$('gate').onsubmit = async e => {
  e.preventDefault();
  code = $('code').value.trim();
  if (!/^\d{4}$/.test(code)) return say($('gate'), 'Il faut quatre chiffres.', 'bad');
  say($('gate'), 'Un instant…');
  const error = await enter();
  if (error) say($('gate'), error === 'code' ? 'Ce n’est pas le code affiché sur la télé.' : 'La télé ne répond pas. Son écran avec le QR code est-il ouvert ?', 'bad');
  else say($('gate'), '');
};

async function send(form) {
  const option = form.dataset.option, field = form.querySelector('input:not([type=checkbox])'), second = form.id === 'answer';
  if (!field.value.trim()) { say(form, 'Ce champ est vide.', 'bad'); return field.focus(); }
  if (option === 'street' && !$('limit').checked) { say(form, 'Mettez d’abord la limite à 150 : sans elle, Google peut vous facturer.', 'bad'); return $('limit').focus(); }
  say(form, 'La télé vérifie…');
  const answer = await ask('/save?option=' + option, field.value.trim());
  if (answer.page) {
    $('signin').href = answer.page;
    $('answer').hidden = false;
    say(form, '');
    return $('signin').focus();
  }
  if (answer.ok) {
    field.value = '';
    $('to-' + option).classList.add('on');
    say(form, 'C’est relié. La télé a gardé le réglage.', 'ok');
    const after = $(option).querySelector('.after');
    if (after) after.hidden = false;
    return scrollTo({ top: 0, behavior: matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth' });
  }
  if (answer.error === 'code' || answer.error === 'gone') return shut(answer.error === 'code' ? 'La télé a un nouveau code.' : GONE);
  say(form, answer.error === 'value' ? WRONG[second ? 'answer' : option] : FAILED[option] || GONE, 'bad');
}

for (const form of document.querySelectorAll('form[data-option]')) {
  form.onsubmit = async e => {
    e.preventDefault();
    const button = form.querySelector('button');
    button.disabled = true;
    await send(form);
    button.disabled = false;
  };
}

for (const button of document.querySelectorAll('[data-copy]')) {
  button.onclick = async () => {
    const from = $(button.dataset.copy);
    getSelection().selectAllChildren(from);
    // The TV speaks plain HTTP: the modern clipboard is closed there
    const done = document.execCommand('copy');
    button.textContent = done ? 'Copié' : 'À copier';
    setTimeout(() => { button.textContent = 'Copier'; }, 2000);
  };
}

onhashchange = show;
if (code) enter().then(error => { if (error) shut(error === 'code' ? 'Ce code n’est plus le bon.' : GONE); });
else show();
