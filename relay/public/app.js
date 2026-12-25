import { moment, show } from './home.js';
import { keyIn } from './letter.js';
import { kept, Post } from './post.js';
import { createSheet } from './sheet.js';
import { Waves } from './waves.js';

const $ = id => document.getElementById(id);
const standalone = matchMedia('(display-mode: standalone)').matches || navigator.standalone === true;
const still = matchMedia('(prefers-reduced-motion: reduce)');
const post = new Post(tell);
const waves = new Waves(post);
let moving = false;

// ---------------------------------------------------------------- the sheet
const sheet = createSheet($('sheet'), { changed: refresh, touched: tell });

function refresh() {
  $('sign').classList.toggle('written', !sheet.empty);
  $('undo').disabled = !sheet.written;
  $('send').disabled = sheet.empty;
  $('unplace').hidden = $('framing').hidden = !sheet.pictured;
  $('place').textContent = sheet.pictured ? 'Changer de photo' : 'Poser une photo';
  kept.set('draft', sheet.written ? sheet.lines : null);
}
function move(on) {
  sheet.move(moving = on);
  $('move').setAttribute('aria-pressed', on);
  $('move').textContent = on ? 'C’est bien placé, j’écris' : 'Déplacer la photo';
}
const pens = [...document.querySelectorAll('.pen')];
pens.forEach((b, i) => b.onclick = () => { sheet.pen(i); move(false); pens.forEach((x, j) => x.setAttribute('aria-pressed', i === j)); });
$('undo').onclick = () => sheet.undo();
$('unplace').onclick = () => { sheet.unplace(); move(false); };
$('zoom').oninput = () => sheet.zoom(+$('zoom').value);
$('move').onclick = () => move(!moving);
$('file').onchange = async e => {
  const file = e.target.files[0];
  e.target.value = '';
  if (!file) return;
  try {
    await sheet.place(file);
    $('zoom').value = 30;
    move(true);
    say('Glissez la photo pour la placer, puis écrivez dessus.');
  } catch {
    say('Cette photo n’a pas pu être lue.', 'bad');
  }
};

// ---------------------------------------------------------------- sending
$('who').value = kept.get('who') ?? '';
$('who').oninput = () => kept.set('who', $('who').value.trim());
$('send').onclick = async () => {
  const note = { by: $('who').value.trim(), at: Date.now(), ...sheet.note() };
  $('send').disabled = true;
  await leave();
  sheet.clear();
  move(false);
  come();
  await post.send(note);
};

/** The sheet comes off its posts and goes home, over the horizon. */
function leave() {
  if (still.matches || !$('sheet').animate) return null;
  return $('sheet').animate([
    { transform: 'none' },
    { transform: 'translateY(-26px) rotate(3deg) scale(1.03)', offset: .28, easing: 'cubic-bezier(.5, 0, .8, .4)' },
    { transform: 'translate(24vw, -36vw) rotate(-16deg) scale(.03)', opacity: 1, offset: .97 },
    { transform: 'translate(24vw, -36vw) rotate(-16deg) scale(.03)', opacity: 0 },
  ], { duration: 950, easing: 'cubic-bezier(.3, 1.4, .5, 1)' }).finished;
}
function come() {
  if (!still.matches && $('sheet').animate) $('sheet').animate([{ transform: 'translateY(60%) scaleY(.2)', opacity: 0 }, { transform: 'none', opacity: 1 }], { duration: 420, delay: 250, fill: 'backwards', easing: 'cubic-bezier(.2, 1.3, .4, 1)' });
}

// ---------------------------------------------------------------- where it is
function say(text, tone = '') {
  if ($('news').textContent !== text) $('news').textContent = text;
  $('news').className = tone;
}
function tell() {
  const letter = post.state?.letter, looked = post.state?.looked, waiting = post.waiting;
  $('again').hidden = !waiting || post.busy || post.trouble === 'key';
  $('tv').textContent = looked ? `La télé est passée voir ${moment(looked)}.` : post.state ? 'La télé n’est encore jamais passée voir.' : '';
  if (post.trouble === 'key') return lock('Cette clé n’ouvre plus : elle a été changée. Sur la télé, Ambiance puis Écrire de loin en donne une nouvelle.');
  if (waiting && post.busy) return say('Envoi…');
  if (waiting) return say(post.trouble === 'relay' ? 'Le relais a un souci. Le mot est gardé ici et repartira tout seul.' : 'Pas de réseau. Le mot est gardé ici et partira tout seul, page ouverte.', 'bad');
  if (!letter) return say(post.trouble ? 'Pas de réseau pour l’instant. Vous pouvez écrire, le mot partira ensuite.' : '');
  const more = post.state.waiting > 1 ? ` ${post.state.waiting} mots l’attendent.` : '';
  if (!letter.taken) return say(`Parti ${moment(letter.sent)}. La télé l’écrira dès que quelqu’un sera sur l’accueil.${more}`);
  if (letter.fine) return say(`Écrit sur la télé ${moment(letter.taken)}.`, 'good');
  say('La télé n’a pas pu lire ce mot. Essayez avec moins de traits.', 'bad');
}

// ---------------------------------------------------------------- the key
function lock(why) {
  $('desk').hidden = $('sign').inert = true;
  $('hint').textContent = 'La clé d’abord';
  $('locked').hidden = false;
  if (why) $('why').textContent = why;
}
async function unlock(key) {
  await post.unlock(key);
  kept.set('key', key);
  $('locked').hidden = true;
  $('desk').hidden = $('sign').inert = false;
  $('hint').textContent = 'Écrivez ici avec le doigt';
  $('install').hidden = standalone || kept.get('installed') === true;
  await rememberKey(key, waves.device);
  await Promise.all([post.look(), waves.look(), waves.ready()]);
}
/** For the notifications: the service worker cannot read localStorage. */
const rememberKey = async (key, device) => {
  if ('caches' in window) await caches.open('key').then(c => Promise.all([c.put('/key', new Response(key)), c.put('/device', new Response(device))])).catch(() => {});
};
$('locked').onsubmit = async e => {
  e.preventDefault();
  const key = keyIn($('key').value);
  $('wrong').textContent = key ? '' : 'Ce n’est pas une clé : elle fait 43 caractères.';
  if (!key) return;
  history.replaceState(null, '', '#k=' + key); // not the old one, which would come back at the next opening
  await unlock(key);
};
$('copy').onclick = async () => {
  const ok = await navigator.clipboard.writeText(kept.get('key')).then(() => true, () => false);
  $('copy').textContent = ok ? 'Clé copiée' : 'Copie refusée par le téléphone';
};
$('done').onclick = () => { kept.set('installed', true); $('install').hidden = true; };

// ---------------------------------------------------------------- life of the page
const clock = () => show($('scene'), $('clock'), $('date'));
clock();
setInterval(clock, 10_000);
setInterval(() => { if (document.hidden) return; if (post.pending) post.look(); waves.look(); }, 20_000);
addEventListener('online', () => post.look());
document.addEventListener('visibilitychange', () => { if (!document.hidden) { clock(); post.look(); waves.look(); } });
sheet.restore(kept.get('draft') ?? []);
// The key stays after the # while in Safari, so that the icon of the home screen may open with it.
const scanned = keyIn(location.hash), key = scanned ?? kept.get('key');
if (key) unlock(key); else lock();
if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js', { type: 'module' }).catch(() => {});
