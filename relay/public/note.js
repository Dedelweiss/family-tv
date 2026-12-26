/** The full sheet: felt pens, a photo under them, who signs. What was begun on the home screen goes on here. */
import { sendWord } from './home.js';
import { drawLine } from './sheet.js';
import { $, esc, screen, thing } from './stage.js';

const PENS = ['noir', 'rouge', 'bleu', 'vert'];

/** A note as it left, on a canvas of the size of the sheet. */
export async function paintNote(canvas, note) {
  if (!note) return;
  const c = canvas.getContext('2d');
  c.lineCap = c.lineJoin = 'round';
  if (note.img) {
    const jpeg = new Blob([Uint8Array.from(atob(note.img), x => x.charCodeAt(0))], { type: 'image/jpeg' });
    c.drawImage(await createImageBitmap(jpeg), 0, 0, canvas.width, canvas.height);
  }
  for (const l of note.lines) drawLine(c, l, note.img);
}

export const noteScreen = (known, back) => `<div class="top">${back}<h1 tabindex="-1">Le mot</h1></div>
  <div id="stand">${thing('sign', '50cqw', 'calc(100cqw * .612)', 'calc(100cqw / 3.4)')}</div>
  <div class="pens" role="group" aria-label="Feutres">${PENS.map((name, i) => `<button type="button" data-do="pen" data-with="${i}" aria-label="Feutre ${name}" aria-pressed="false"><img src="img/pen${i}.webp" alt=""></button>`).join('')}<span class="spot"></span></div>
  <div class="tools"><button type="button" class="block" data-do="undo" disabled>Annuler</button>
    <span><input id="file" class="unseen" type="file" accept="image/*"><label class="block" for="file" id="lay">Poser une photo</label></span></div>
  <div id="framing" hidden><p>Elle part avec le mot, pas dans le diaporama.</p>
    <label for="zoom">Taille</label><input id="zoom" type="range" min="0" max="100" value="30">
    <button type="button" class="block" id="move" data-do="move" aria-pressed="false">Déplacer la photo</button><button type="button" class="block" data-do="unplace">Retirer</button></div>
  <label class="sign-as">Signé <input id="signed" type="text" maxlength="14" autocomplete="given-name" enterkeyhint="done" value="${esc(known.signed)}"></label>
  <p id="trouble" role="alert"></p>
  <button type="button" class="go idle" data-do="send">${sendWord(known.now)}</button>`;

/** The buttons follow the sheet, on this screen or on the home screen. */
export function followSheet(sheet, hint, pen, moving) {
  hint.hidden = !sheet.empty;
  for (const b of document.querySelectorAll('[data-do=undo]')) {
    b.disabled = !sheet.written;
    b.hidden = !sheet.written && b.closest('.legs') !== null; // on the home screen it only shows when it is of use
  }
  $('#sendhome')?.toggleAttribute('hidden', sheet.empty);
  $('#app').toggleAttribute('data-writing', !sheet.empty && screen.hidden);
  if (!$('#stand')) return;
  $('.go', screen).classList.toggle('idle', sheet.empty);
  $('#framing').hidden = !sheet.pictured;
  $('#lay').textContent = sheet.pictured ? 'Changer de photo' : 'Poser une photo';
  $('#move').setAttribute('aria-pressed', moving);
  $('#move').textContent = moving ? 'C’est placé, j’écris' : 'Déplacer la photo';
  for (const b of screen.querySelectorAll('[data-do=pen]')) b.setAttribute('aria-pressed', !moving && +b.dataset.with === pen);
  if (!sheet.empty) $('#trouble').textContent = '';
}
