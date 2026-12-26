/** Wires the pieces together: what this phone knows, the screens, and what each button does. */
import { peopleIn, same, standing } from './figures.js';
import { forget, render, stand, tick, welcome, whereabouts } from './home.js';
import { keyIn } from './letter.js';
import { Live } from './live.js';
import { followSheet, noteScreen } from './note.js';
import { kept, Post } from './post.js';
import { createSheet } from './sheet.js';
import { $, app, drawGround, hero, heroBody, heroTo, hop, leave, pause, place, play, say, screen, things, trip } from './stage.js';
import { situation } from './status.js';
import { Waves } from './waves.js';
import { lockScreen, whoScreen } from './who.js';

const standalone = matchMedia('(display-mode: standalone)').matches || navigator.standalone === true;
const post = new Post(refresh), waves = new Waves(post, refresh);
const live = new Live({ hear, changed: () => { if (!live.on) post.look(); } });
const ui = { open: null, busy: false, moving: false, pen: 0, signed: null, picked: {}, bellFailed: false, greeted: null };
let me = kept.get('me'), people = kept.get('people') ?? [], houseId = null;

/** Everything the screens show. */
function known() {
  const place = whereabouts(new Date()), wave = waves.fresh, installed = standalone || kept.get('installed') === true;
  const bell = !waves.able ? 'none' : waves.denied ? 'denied' : ui.bellFailed ? 'failed' : waves.rings ? 'rings' : 'ask';
  return { me, people, place, wave, installed, bell, last: waves.last, signed: ui.signed ?? me?.name ?? '',
    queued: (post.outbox.at(-1) ?? post.mine)?.note, setup: bell === 'ask' ? 'Être prévenu des coucous' : installed ? '' : 'Garder sur l’écran d’accueil',
    now: situation({ state: post.state, trouble: post.trouble, outbox: post.outbox, mine: post.mine, refused: post.refused, wave, place }, Date.now()) };
}

// ---------------------------------------------------------------- the sheet: one only, it goes from screen to screen
const canvas = $('#sheet'), hint = $('#hint');
const sheet = createSheet(canvas, { changed: () => { follow(); kept.set('draft', sheet.written ? sheet.lines : null); } });
const follow = () => followSheet(sheet, hint, ui.pen, ui.moving);
function sheetOn(easel) {
  if (canvas.parentNode !== easel) easel.append(canvas, hint);
  follow();
}
function move(on) { sheet.move(ui.moving = on); follow(); }

// ---------------------------------------------------------------- home and the screens above it
function refresh() {
  if (post.trouble === 'key' && ui.open !== 'lock') return lock('Cette clé n’ouvre plus\u00a0: elle a été changée. Sur la télé, <b>Ambiance</b> puis <b>Écrire de loin</b> en donne une nouvelle.');
  if (ui.open || ui.busy || sheet.current) return; // never under a finger; it comes back at the end of the line
  const k = known(), fresh = render(k, new Date(), sheetOn);
  if (fresh) stand(k, false);
  if (k.now.kind === 'hello' && ui.greeted !== k.wave.id) { ui.greeted = k.wave.id; welcome(k); }
}
const BACK = '<button type="button" class="block" data-do="back">Retour</button>';

function openScreen(name, html) {
  tick(known(), new Date()); // the sky, when this is the first thing shown
  ui.open = app.dataset.screen = screen.className = name;
  things.inert = hero.disabled = true;
  screen.hidden = false;
  screen.innerHTML = html;
  screen.scrollTop = 0;
  place(screen);
  play(screen, [{ transform: 'scale(.93)', opacity: 0 }, { transform: 'none', opacity: 1 }], 200, 'cubic-bezier(.2,.7,.3,1)');
  $('h1', screen).focus({ preventScroll: true });
  heroTo($('.spot', screen), me && standing(me.figure));
}
function goHome() {
  const from = ui.open;
  ui.open = null;
  waves.fresh = null; // seen
  delete app.dataset.screen;
  things.inert = hero.disabled = false;
  $('#stand')?.contains(canvas) && $('#nursery').append(canvas, hint);
  screen.hidden = true;
  screen.innerHTML = '';
  move(false);
  forget();
  refresh();
  stand(known());
  ($(`[data-do="${from}"]`, things) ?? $('h1', things))?.focus({ preventScroll: true });
}

function openNote() {
  openScreen('note', noteScreen(known(), BACK));
  $('#signed').oninput = e => { ui.signed = e.target.value; };
  $('#zoom').oninput = e => sheet.zoom(+e.target.value);
  $('#file').onchange = layPhoto;
  sheetOn($('#stand'));
}
async function layPhoto(e) {
  const file = e.target.files[0];
  e.target.value = '';
  if (!file) return;
  try {
    await sheet.place(file);
    if ($('#zoom')) $('#zoom').value = 30;
    move(true);
    say('Glissez la photo pour la placer, puis écrivez dessus.');
  } catch {
    if ($('#trouble')) $('#trouble').textContent = 'Cette photo n’a pas pu être lue.';
  }
}
function openWho() { openScreen('who', whoScreen(known(), ui.picked, BACK)); }
function lock(why) {
  live.close();
  openScreen('lock', lockScreen(why));
  heroTo(null);
}

async function send() {
  const wrong = sheet.empty ? 'La feuille est vide. Écrivez avec le doigt, ou posez une photo.' : post.full ? 'Cinq mots attendent déjà. Celui-ci partira après eux, au retour du réseau.' : '';
  if (wrong) {
    if ($('#trouble')) $('#trouble').textContent = wrong;
    return say(wrong);
  }
  const note = { by: known().signed.trim(), at: Date.now(), ...sheet.note(), lines: [...sheet.lines] }, away = post.trouble === null;
  ui.busy = true;
  const sent = post.send(note); // on its way before the show
  if (away) {
    hop(heroBody, 26, 340);
    await trip(async () => { await pause(90); await leave($('#stand') ?? $('#easel'), 360); });
  }
  ui.busy = false;
  sheet.clear();
  goHome();
  if (!away) hop($('.sign .thing', things), 16, 300);
  await sent;
  say(known().now.news || known().now.line);
}

// ---------------------------------------------------------------- whose phone it is
function be(person) {
  me = { name: person.name, figure: person.figure };
  kept.set('me', me);
  ui.signed = null;
  ui.picked = {};
  waves.ready(me.name);
  goHome();
}
function chooseOther() {
  const name = $('#name').value.trim(), wrong = !name ? 'Écrivez d’abord votre prénom.' : !ui.picked.figure ? 'Touchez aussi une figurine.' : '';
  if (!wrong) return be({ name, figure: ui.picked.figure });
  $('#trouble').textContent = wrong;
  if (!name) $('#name').focus();
}
/** What the TV says of the people wins: a name or a figure changed there changes here. */
async function meet(house) {
  if (!house || house.id === houseId) return;
  const found = peopleIn(await post.home.house(house.id, house.body));
  if (!found) return;
  houseId = house.id;
  kept.set('people', people = found);
  const first = !me, mine = people.find(p => same(p.name, me?.name ?? waves.name));
  if (mine) kept.set('me', me = mine);
  if (ui.open === 'who' && !ui.picked.open) first && me ? goHome() : openWho();
  refresh();
}
function hear(m) {
  if (m.t === 'wave') waves.look();
  if (m.t === 'state') { post.hear(m); meet(m.house); if (post.outbox.length) post.look(); }
}

// ---------------------------------------------------------------- the buttons
const DO = {
  note: openNote, back: goHome, send, who: openWho,
  undo: () => sheet.undo(), unplace: () => { sheet.unplace(); move(false); }, move: () => move(!ui.moving),
  pen: i => { sheet.pen(ui.pen = +i); move(false); },
  be: name => be(people.find(p => p.name === name)),
  other: () => { ui.picked = { open: true, name: '' }; openWho(); $('#name').focus(); },
  cast: figure => {
    ui.picked.figure = figure;
    for (const b of screen.querySelectorAll('[data-do=cast]')) b.setAttribute('aria-pressed', b.dataset.with === figure);
  },
  ring: async () => { ui.bellFailed = !await waves.ask(me.name).catch(() => false); if (ui.open === 'who') openWho(); },
  copy: async (_, b) => {
    const ok = await navigator.clipboard.writeText(kept.get('key')).then(() => true, () => false);
    b.textContent = ok ? 'Clé copiée' : 'Copie refusée par le téléphone';
    if (ok) kept.set('installed', true);
  },
};
app.addEventListener('click', e => {
  const b = e.target.closest('button');
  if (!b || ui.busy) return;
  if (b === hero) openWho(); else if (b.dataset.do) DO[b.dataset.do](b.dataset.with, b);
});
app.addEventListener('submit', e => {
  e.preventDefault();
  if (e.target.id === 'other') return chooseOther();
  const key = keyIn($('#key').value);
  if (!key) { $('#trouble').textContent = 'Ce n’est pas une clé\u00a0: elle fait 43 caractères.'; return; }
  history.replaceState(null, '', '#k=' + key); // not the old one, which would come back at the next opening
  unlock(key);
});
addEventListener('keydown', e => { if (e.key === 'Escape' && $('[data-do=back]')) goHome(); });
for (const end of ['pointerup', 'pointercancel']) canvas.addEventListener(end, () => setTimeout(refresh));

// ---------------------------------------------------------------- life of the page
async function unlock(key) {
  try { await post.unlock(key); } catch { return lock(); }
  post.trouble = null;
  kept.set('key', key);
  const name = me?.name ?? waves.name ?? '', mine = people.find(p => same(p.name, name));
  if (!me && mine) kept.set('me', me = mine);
  if (!me) ui.picked = { name: name || kept.get('who') || '' };
  if (me) goHome(); else openWho();
  live.open(post.home.door);
  await rememberKey(key, waves.device);
  await Promise.all([post.look().then(() => meet(post.state?.house)), waves.look(), waves.ready(me?.name)]);
}
/** For the notifications: the service worker cannot read localStorage. */
const rememberKey = async (key, device) => {
  if ('caches' in window) await caches.open('key').then(c => Promise.all([c.put('/key', new Response(key)), c.put('/device', new Response(device))])).catch(() => {});
};
function wake() {
  if (document.hidden) { waves.fresh = null; return live.close(); }
  if (!post.home || ui.open === 'lock') return;
  live.open(post.home.door);
  post.look();
  waves.look();
  refresh();
}
drawGround($('.grid'));
document.addEventListener('visibilitychange', wake);
addEventListener('online', wake);
addEventListener('offline', () => post.look());
addEventListener('resize', () => { if (ui.open) heroTo($('.spot', screen), me && standing(me.figure), { jump: false }); else stand(known(), false); });
setInterval(() => { if (!document.hidden && !ui.open) { refresh(); tick(known(), new Date()); } }, 10_000);
setInterval(() => { if (!document.hidden && !live.on) { post.look(); waves.look(); } }, 20_000); // the line is down: ask, as before
sheet.restore(kept.get('draft') ?? []);
// The key stays after the # while in Safari, so that the icon of the home screen may open with it.
const key = keyIn(location.hash) ?? kept.get('key');
document.fonts.ready.then(() => key ? unlock(key) : lock());
if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js', { type: 'module' }).catch(() => {});
