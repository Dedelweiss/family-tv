/** Pictures planted on a ground, and how they move. Every trip is short and can be cut short by a tap. */
import { units } from './figures.js';

export const $ = (s, root = document) => root.querySelector(s);
export const esc = t => String(t).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]);
export const app = $('#app'), things = $('#things'), screen = $('#screen'), hero = $('#hero'), heroBody = $('#hero .body');
const heroImg = $('#hero img'), calmly = matchMedia('(prefers-reduced-motion: reduce)');

/** A picture standing at (x, y), one unit being u long. */
export const thing = (name, x, y, u, cls = '') => `<span class="thing ${cls}" data-put="${x}|${y}|${u}"><img src="img/${name}.webp" alt="" data-units="${units(name).join('|')}"></span>`;

/** Positions are set after insertion, so that the strict style-src accepts them. */
export function place(root) {
  for (const el of root.querySelectorAll('[data-put]')) ['--x', '--y', '--u'].forEach((k, i) => el.style.setProperty(k, el.dataset.put.split('|')[i]));
  for (const el of root.querySelectorAll('[data-units]')) ['--w', '--h', '--f'].forEach((k, i) => el.style.setProperty(k, el.dataset.units.split('|')[i]));
}
export function sprite(img, name) {
  img.src = `img/${name}.webp`;
  units(name).forEach((v, i) => img.style.setProperty(['--w', '--h', '--f'][i], v));
}

// ---------------------------------------------------------------- movement
let hurry = false;
const flying = new Set();
/** Plays and resolves at the end; under reduced motion, or once hurried, goes straight there. */
export async function play(el, frames, ms, easing = 'ease', extra = {}) {
  if (!el?.animate || calmly.matches || hurry || !ms) return;
  const a = el.animate(frames, { duration: ms, easing, fill: 'backwards', ...extra });
  flying.add(a);
  try { await a.finished; } catch { /* cancelled: something else took over */ }
  flying.delete(a);
}
export const pause = ms => play(app, [{ opacity: 1 }, { opacity: 1 }], ms);

/** Runs a trip; a tap anywhere ends it at once. */
export async function trip(run) {
  hurry = false;
  const cut = () => { hurry = true; for (const a of flying) a.finish(); };
  addEventListener('pointerdown', cut, true);
  try { await run(); } finally { removeEventListener('pointerdown', cut, true); hurry = false; }
}
const LAND = [{ transform: 'scale(1.08,.9)', offset: 0 }, { transform: 'scale(.97,1.04)', offset: .55 }, { transform: 'none', offset: 1 }];

/** A piece hops on the spot, like a pawn on a board. */
export const hop = (el, height = 34, ms = 300) => play(el, [
  { transform: 'scale(1.06,.93)', offset: 0, easing: 'cubic-bezier(.2,.7,.4,1)' }, { transform: `translateY(${-height}px) scale(.97,1.04)`, offset: .45, easing: 'cubic-bezier(.6,0,.8,.4)' },
  { transform: 'scale(1.07,.92)', offset: .82, easing: 'ease-out' }, { transform: 'none', offset: 1 }], ms);

/** Falls from the top edge of the phone and lands. */
export async function land(el, ms = 380) {
  await play(el, [{ transform: 'translateY(-110cqh)' }, { transform: 'none' }], ms, 'cubic-bezier(.45,.05,.75,.6)');
  play(el, LAND, 200, 'ease-out');
}
/** Crouches, then leaves by the top edge, towards the TV. */
export async function leave(el, ms = 340) {
  await play(el, [{ transform: 'none' }, { transform: 'scale(1.07,.88)' }], 90, 'ease-out');
  await play(el, [{ transform: 'scale(1.07,.88)' }, { transform: 'translateY(-120cqh) scale(.94,1.06) rotate(-4deg)' }], ms, 'cubic-bezier(.5,0,.85,.5)', { fill: 'both' });
}

// ---------------------------------------------------------------- the figure: one only, it hops from place to place
let at = null;
function measure(spot) {
  let x = 0, y = 0; // offsets, not rectangles: the scene may be moving
  for (let e = spot; e && e !== app; e = e.offsetParent) { x += e.offsetLeft; y += e.offsetTop - (e === spot ? 0 : e.scrollTop); }
  return { x, y, u: spot.offsetWidth };
}
/** A .spot marks where it stands in each place; its width is the size of one unit. */
export async function heroTo(spot, name, { jump = true, height = 60, ms = 340 } = {}) {
  if (!spot || !name) { hero.hidden = true; at = null; return; }
  const from = hero.hidden ? null : at, to = measure(spot);
  hero.hidden = false;
  if (heroImg.dataset.name !== name) sprite(heroImg, heroImg.dataset.name = name);
  hero.style.setProperty('--x', to.x + 'px'); hero.style.setProperty('--y', to.y + 'px'); hero.style.setProperty('--u', to.u + 'px');
  at = to;
  if (!from || !jump || Math.hypot(from.x - to.x, from.y - to.y) < 2) return;
  play(heroBody, [{ translate: '0 0', easing: 'cubic-bezier(.2,.7,.5,1)' }, { translate: `0 ${-height}px`, easing: 'cubic-bezier(.5,0,.8,.5)' }, { translate: '0 0' }], ms);
  await play(hero, [{ transform: `translate(${from.x - to.x}px,${from.y - to.y}px) scale(${from.u / to.u})` }, { transform: 'none' }], ms, 'linear');
  play(heroBody, LAND, 180, 'ease-out');
}

// ---------------------------------------------------------------- the ground and the voice
/** The joints of the ground, drawn once in perspective: a tilted layer would bleed over the figures. */
export function drawGround(canvas) {
  const w = canvas.width = 900, h = canvas.height = 1300, c = canvas.getContext('2d');
  c.strokeStyle = '#0a211b'; c.lineWidth = 3; c.beginPath();
  for (let i = -14; i <= 14; i++) { c.moveTo(w / 2 + i * 34, 0); c.lineTo(w / 2 + i * 330, h); }
  for (let r = 1; r < 14; r++) { const y = h * .9 / r - h * .9 / 14; c.moveTo(0, y); c.lineTo(w, y); }
  c.stroke();
}
/** For a screen reader. */
export const say = text => { if ($('#say').textContent !== text) $('#say').textContent = text; };
