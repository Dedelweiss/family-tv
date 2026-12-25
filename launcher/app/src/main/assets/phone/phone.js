// The phone as a controller: the TV sends what to show, the phone answers with one gesture.
'use strict';
const COLORS = ['#ef4a26', '#ffc765', '#3aa893', '#7a5fe0', '#2e86d1', '#fff4e0'];
const SHAPES = ['lighthouse', 'sailboat', 'train', 'crepe', 'suitcase', 'umbrella', 'father', 'mother', 'daughter', 'son', 'tuxedo', 'tabby', 'yorkie', 'angelcat', 'angelrabbit', 'grandpa', 'granny', 'baby', 'ginger', 'greycat', 'labrador', 'hens', 'turtles'];
const SHAPE_NAMES = ['Phare', 'Voilier', 'Train', 'Crêpière', 'Valise', 'Parapluie', 'Papa', 'Maman', 'Fille', 'Garçon', 'Chat noir et blanc', 'Chat brun', 'Yorkshire', 'Chat ailé', 'Lapin ailé', 'Papi', 'Mamie', 'Bébé', 'Chat roux', 'Chat gris', 'Labrador', 'Poules', 'Tortues'];
const REFUSED = { code: 'Ce code n’est pas celui de la télé.', full: 'La table est complète.', busy: 'Une partie est en cours. Attendez la prochaine.' };
const $ = s => document.querySelector(s);
const memory = { get: k => { try { return localStorage.getItem(k); } catch { return null; } }, set: (k, v) => { try { localStorage.setItem(k, v); } catch { /* private browsing */ } } };

let key = memory.get('key');
if (!key) memory.set('key', key = [...crypto.getRandomValues(new Uint8Array(16))].map(b => b.toString(16).padStart(2, '0')).join(''));
let link = null, wanted = false, view = null, retry = 0;

const send = m => { if (link?.readyState === 1) link.send(JSON.stringify(m)); };
const setAxis = paddlePad($('#pad'), send);
const newSheet = drawingPad($('#paper'), $('#inks'), $('#wipe'), send);

// ---------------------------------------------------------------- joining
$('#who').value = memory.get('name') || '';
$('#code').value = new URLSearchParams(location.search).get('c') || '';
SHAPES.forEach((s, i) => {
  const l = document.createElement('label'), r = document.createElement('input'), img = document.createElement('img');
  r.type = 'radio'; r.name = 'shape'; r.value = i; r.checked = i === +(memory.get('shape') || 0); r.setAttribute('aria-label', SHAPE_NAMES[i]);
  img.src = `/pieces/${s}${i % 6}.webp`; img.loading = 'lazy'; img.alt = '';
  l.append(r, img);
  $('#shapes').append(l);
});
$('#join').addEventListener('submit', e => {
  e.preventDefault();
  memory.set('name', $('#who').value.trim());
  memory.set('shape', $('#join').elements.shape.value);
  document.activeElement?.blur();
  wanted = true;
  connect();
});

// With the code, the TV gives the family's names: one tap instead of typing
function askFamily() {
  const code = $('#code').value.trim();
  if (wanted || !/^[0-9]{4}$/.test(code)) return;
  const l = new WebSocket(`ws://${location.hostname}:8771/`);
  l.onopen = () => l.send(JSON.stringify({ t: 'family', code }));
  l.onmessage = e => {
    const m = JSON.parse(e.data);
    l.close();
    $('#trouble').textContent = m.v === 'refused' ? REFUSED[m.why] : '';
    if (!m.people?.length) return;
    $('#family').hidden = false;
    $('#who-label').textContent = 'Ou un autre prénom';
    $('#family div').replaceChildren(...m.people.map(p => {
      const b = document.createElement('button'), img = document.createElement('img');
      b.type = 'button'; img.alt = ''; img.src = `/pieces/${SHAPES[p.shape]}5.webp`;
      b.append(img, p.name);
      b.onclick = () => { $('#who').value = p.name; $('#join').elements.shape.value = p.shape; $('#join').requestSubmit(); };
      return b;
    }));
  };
}
$('#code').addEventListener('input', askFamily);

function connect() {
  clearTimeout(retry);
  if (!wanted || link && link.readyState < 2) return;
  const l = link = new WebSocket(`ws://${location.hostname}:8771/`);
  l.onopen = () => l.send(JSON.stringify({ t: 'hello', code: $('#code').value.trim(), key, name: $('#who').value, shape: +$('#join').elements.shape.value }));
  l.onmessage = e => { $('#offline').hidden = true; show(JSON.parse(e.data)); };
  l.onclose = () => { if (link === l && wanted) { $('#offline').hidden = false; retry = setTimeout(connect, 1200); } };
}
document.addEventListener('visibilitychange', () => { if (!document.hidden) connect(); });

// ---------------------------------------------------------------- showing what the TV asks
function show(v) {
  if (v.v === 'refused') {
    wanted = false;
    $('#trouble').textContent = REFUSED[v.why] || 'La télé a refusé.';
    v = { v: 'join' };
  }
  const changed = view?.v !== v.v || view?.id !== v.id;
  view = v;
  for (const e of document.querySelectorAll('.view')) e.hidden = e.id !== v.v;
  identity(v);
  rules(v);
  const box = $('#' + v.v);
  if (v.v !== 'join') { box.querySelector('h1').textContent = v.title || ''; box.querySelector('p').textContent = v.line || ''; }
  if (v.v === 'choice') answers(v);
  if (v.v === 'paddle') setAxis(v.axis);
  if (v.v === 'draw') newSheet(v.id);
  if (v.v === 'village') village(v, send);
  if (v.v === 'chess') chess(v, send);
  if (v.v === 'sea') sea(v, send);
  if (v.v === 'pool') pool(v, send);
  if (v.v === 'hand') hand(v, send);
  if (v.street) street(v.street, send);
  if (v.v === 'geo') geo(v, send);
  document.body.classList.toggle('night', !!v.night);
  if (v.v === 'guess' && changed) $('#word').value = '';
  if (changed) $('main').scrollTop = 0;
}

function identity(v) {
  const seated = v.seat !== undefined;
  $('#me').hidden = !seated;
  $('#owned').hidden = !v.owned?.length;
  if (!seated) return;
  const hue = v.seat % 6, color = COLORS[hue], src = `/pieces/${SHAPES[v.shape]}${hue}.webp`, root = document.documentElement.style;
  root.setProperty('--mine', color);
  root.setProperty('--on-mine', hue === 0 || hue === 3 || hue === 4 ? '#fff4e0' : '#0a211b');
  for (const i of [$('#pawn'), $('#big')]) if (!i.src.endsWith(src)) i.src = src;
  $('#name').textContent = v.name;
  $('#money').textContent = v.score ?? '';
  $('#owned summary').textContent = v.ownedTitle || 'Mes biens';
  $('#owned ul').replaceChildren(...(v.owned || []).map(o => {
    const li = document.createElement('li'), dot = document.createElement('i'), note = document.createElement('span');
    dot.style.background = o.color;
    note.textContent = o.note;
    li.append(dot, o.name, note);
    return li;
  }));
}

const lock = on => $('#answers').querySelectorAll('button').forEach(b => { b.disabled = on; }); // one tap, one answer
function answers(v) {
  $('#sides').hidden = !v.sides;
  $('#answers').replaceChildren(...v.labels.map((text, i) => {
    const b = document.createElement('button');
    b.type = 'button'; b.textContent = text;
    b.onclick = () => { send({ t: 'pick', id: v.id, i }); lock(true); setTimeout(lock, 1500, false); };
    return b;
  }));
}
for (const b of $('#sides').children) b.onclick = () => send({ t: 'side', id: view.id, d: +b.dataset.d });
$('#guess').addEventListener('submit', e => {
  e.preventDefault();
  const w = $('#word').value.trim();
  if (w) send({ t: 'word', s: w });
  $('#word').value = '';
});
askFamily();
