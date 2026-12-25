// Reads the sentences one after the other: record, listen, go on.
'use strict';
const $ = s => document.querySelector(s);
let lines = [], at = 0, recorder = null, busy = false;
const player = new Audio();

function draw() {
  const l = lines[at], done = lines.filter(x => x.done).length;
  $('#where').textContent = `Phrase ${at + 1} sur ${lines.length}, ${done} enregistrée${done > 1 ? 's' : ''}`;
  $('#text').textContent = l.text;
  $('#record').textContent = recorder ? 'Terminer' : l.done ? 'Recommencer' : 'Enregistrer';
  $('#record').disabled = busy;
  $('#listen').disabled = !l.done || !!recorder;
  $('#send').disabled = !done || busy || !!recorder;
  document.body.classList.toggle('recording', !!recorder);
  [...$('#list').children].forEach((li, i) => {
    li.className = lines[i].done ? 'done' : '';
    li.firstChild.setAttribute('aria-current', i === at);
  });
}

function go(i) {
  if (recorder || busy) return;
  player.pause();
  at = Math.max(0, Math.min(lines.length - 1, i));
  $('#list').children[at].scrollIntoView({ block: 'nearest' });
  draw();
}

async function record() {
  if (busy) return;
  if (recorder) { recorder.stop(); return; }
  player.pause();
  $('#trouble').textContent = '';
  let mic;
  busy = true; // while the browser asks for the microphone
  draw();
  try {
    mic = await navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: false, autoGainControl: false } });
  } catch {
    $('#trouble').textContent = 'Le navigateur n’a pas accès au micro. Autorisez-le pour cette page, puis réessayez.';
    return;
  } finally {
    busy = false;
    draw();
  }
  const parts = [];
  recorder = new MediaRecorder(mic);
  recorder.ondataavailable = e => parts.push(e.data);
  recorder.onstop = () => { mic.getTracks().forEach(t => t.stop()); recorder = null; keep(new Blob(parts)); };
  recorder.start();
  draw();
}

async function keep(sound) {
  busy = true;
  draw();
  const ok = await post('/sound/' + lines[at].name, sound);
  busy = false;
  if (ok) lines[at].done = true;
  else $('#trouble').textContent = 'Rien d’audible dans cet enregistrement. Recommencez, plus près du micro.';
  if (ok && at < lines.length - 1) go(at + 1);
  else draw();
}

const post = (url, body) => fetch(url, { method: 'POST', body }).then(r => r.ok, () => false);
const listen = () => { if (lines[at].done && !recorder) { player.src = `/sound/${lines[at].name}?${Date.now()}`; player.play(); } };

$('#record').onclick = record;
$('#listen').onclick = listen;
$('#before').onclick = () => go(at - 1);
$('#after').onclick = () => go(at + 1);
$('#send').onclick = async () => {
  busy = true;
  $('#trouble').textContent = 'Envoi à la télé…';
  draw();
  $('#trouble').textContent = await post('/send') ? 'La télé a votre voix.' : 'La télé ne répond pas. Allumez-la, puis réessayez.';
  busy = false;
  draw();
};
addEventListener('keydown', e => {
  if (e.target.closest?.('button') && (e.key === ' ' || e.key === 'Enter') && e.target.id !== 'record') return;
  const act = { ' ': record, Enter: listen, ArrowLeft: () => go(at - 1), ArrowUp: () => go(at - 1), ArrowRight: () => go(at + 1), ArrowDown: () => go(at + 1) }[e.key];
  if (act && !e.repeat) { e.preventDefault(); act(); }
});

fetch('/lines').then(r => r.json()).then(all => {
  lines = all;
  $('#list').append(...all.map((l, i) => {
    const li = document.createElement('li'), b = document.createElement('button');
    b.textContent = l.text;
    b.onclick = () => go(i);
    li.append(b);
    return li;
  }));
  go(Math.max(0, all.findIndex(l => !l.done)));
});
