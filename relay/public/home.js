/** The end of the world one holds in the hand: the figure on its foot, the sign, the films, the photos, the hour at home. */
import { foot, same, standing, waving } from './figures.js';
import { away, day, HOME, hour, light, moment } from './light.js';
import { $, app, esc, hero, heroTo, land, place, say, sprite, thing, things } from './stage.js';
import { paintNote } from './note.js';

const LAYOUT = {
  // sign, films, photos: x, floor, size of a unit
  wide: { sign: ['50cqw', '53.5cqh', 'min(27cqw,12.6cqh)'], films: ['19.5cqw', '78.5cqh', 'min(11cqw,5.3cqh)'], photos: ['80.5cqw', '78.5cqh', 'min(11cqw,5.3cqh)'], me: ['50cqw', '80.5cqh', 'min(24cqw,10.8cqh)'] },
  back: { sign: ['18.5cqw', '45cqh', 'min(8.6cqw,4.2cqh)'], films: ['50cqw', '45cqh', 'min(8.6cqw,4.2cqh)'], photos: ['81.5cqw', '45cqh', 'min(8.9cqw,4.3cqh)'], me: ['27cqw', '78.5cqh', 'min(33cqw,15.2cqh)'] },
  far: { sign: ['50cqw', '67cqh', 'min(25cqw,11cqh)'], films: ['19.5cqw', '82cqh', 'min(10.2cqw,4.8cqh)'], photos: ['80.5cqw', '82cqh', 'min(10.2cqw,4.8cqh)'], me: ['50cqw', '84.5cqh', 'min(20cqw,8.4cqh)'] },
};
const layoutOf = kind => kind === 'far' ? 'far' : kind === 'hello' ? 'back' : 'wide';

/** The hour in volume, standing, with the light it throws on the ground towards you. */
const upright = (cls = '') => `<div class="hour ${cls}" aria-hidden="true"><b data-clock></b><i><s data-clock></s></i></div>`;

/** The real sheet, on the home screen: the finger writes at once, without opening anything. */
const writing = put => `<div class="spotting sign writing" id="easel" data-put="${put.join('|')}">${thing('sign', '0px', '0px', put[2])}
  <div class="legs"><button type="button" class="block" data-do="undo" hidden>Annuler</button><button type="button" class="block" data-do="note">Feutres et photo</button></div></div>`;

function sign(put, { waiting }, small) {
  if (!small && !waiting) return writing(put);
  const word = waiting ? `${waiting} mot${waiting > 1 ? 's attendent' : ' attend'}` : 'Le mot';
  return `<button type="button" class="spotting sign ${small ? 'small' : ''}" data-do="note" data-put="${put.join('|')}">${thing('sign', '0px', '0px', put[2])}
    ${small ? '' : '<canvas class="written" id="queued" width="1000" height="400"></canvas>'}<span class="plaque">${word}</span></button>`;
}
/** Not built yet: they stand there and say so, nothing to press. */
const soon = (kind, art, name, put, small) => `<p class="spotting soon ${kind} ${small ? 'small' : ''}" data-put="${put.join('|')}">${thing(art, '0px', '0px', put[2])}
  <span class="plaque">${small ? `<span class="unseen">${name}, </span>Bientôt` : `${name} <small>bientôt</small>`}</span></p>`;

// ---------------------------------------------------------------- the people at home

const others = ({ people, me }) => people.filter(p => !same(p.name, me?.name));

/** Who greets: the one who said so, everybody, or the house when the TV never said who lives there. */
function greeters(known) {
  const by = known.wave.by, one = known.people.find(p => same(p.name, by));
  return by ? one ? [one] : [] : others(known).slice(0, 3);
}
function visitors(known) {
  const all = greeters(known), n = all.length || 1, u = `min(${n > 1 ? 21 : 33}cqw,${n > 1 ? 9.8 : 15.2}cqh)`;
  const x = i => `${n > 1 ? 58 + (i - (n - 1) / 2) * 19 + 11 : 70}cqw`;
  return `<span id="visitors">${(all.length ? all.map(p => waving(p.figure, 0)) : ['home']).map((art, i) => thing(art, x(i), '78.5cqh', u, 'visitor')).join('')}</span>`;
}

/** Far away, home is a piece of ground that floats above yours, at its own hour. */
const house = (known, now) => `<div id="house">${upright('home')}${thing('home', '18cqw', '27cqh', 'min(19cqw,8.8cqh)')}
  ${others(known).slice(0, 4).map((p, i) => thing(standing(p.figure), `${41 + i * 11}cqw`, '30.8cqh', 'min(9.6cqw,4.5cqh)')).join('')}
  <h1 tabindex="-1">${esc(known.now.line || `À la maison, ${light(now, HOME).day ? 'il fait jour' : 'il fait nuit'}`)}</h1></div>
  <p id="here"><b data-clock="here"></b> ${known.place.name}</p>`;

// ---------------------------------------------------------------- drawing

function last({ last: wave, setup }) {
  const said = wave ? `<span>Dernier coucou\u00a0: ${esc(wave.by || 'toute la famille')}, ${moment(wave.sent)}</span>` : '';
  return `<div class="last">${said}${setup ? `<button type="button" data-do="who">${setup}</button>` : ''}</div>`;
}
function page(known, now) {
  const { kind, title, line, here } = known.now, mode = layoutOf(kind), at = LAYOUT[mode], small = mode === 'back', [x, y, u] = at.me, art = known.me && foot(known.me.figure);
  const head = kind === 'far' ? house(known, now) : `<header class="${title ? '' : 'quiet'}"><h1 tabindex="-1">${esc(title) || day(now, HOME)}</h1><p>${esc(line)}</p></header>${upright(here ? '' : 'asleep')}`;
  return `${head}${known.now.asleep ? thing('cat-asleep', '78cqw', '30.5cqh', 'min(24cqw,11cqh)') : ''}
    ${sign(at.sign, known.now, small)}${soon('films', 'shelf', 'Films', at.films, small)}${soon('photos', 'frame', 'Photos', at.photos, small)}
    ${art ? thing(art, x, y, `calc(${u} * .74)`, 'foot') : ''}<span class="spot" data-put="${x}|${y}|${u}"></span>
    ${kind === 'far' ? thing('suitcase', '63cqw', '85.5cqh', 'min(9cqw,4.2cqh)', 'bag') : ''}${kind === 'hello' ? visitors(known) : ''}
    ${mode === 'wide' && known.me ? `<span class="plaque tag" data-put="${x}|${y}|0px">${esc(known.me.name)}</span>` : ''}
    ${kind === 'hello' ? '<button type="button" class="go" data-do="note">Répondre par un mot</button>' : `<button type="button" class="go" id="sendhome" data-do="send" hidden>${sendWord(known.now)}</button>${last(known)}`}`;
}
export const sendWord = ({ kind, here }) => kind === 'offline' ? 'Garder pour plus tard' : here ? 'Envoyer sur la télé' : 'Laisser un mot';

let drawn = '';
/** Draws only what changed, and gives the focus back; {@code easel} receives the sheet. True when it was redrawn. */
export function render(known, now, sheetOn) {
  const html = page(known, now), { kind } = known.now;
  app.dataset.state = kind;
  app.dataset.mode = layoutOf(kind);
  const fresh = html !== drawn;
  if (fresh) {
    const focused = things.contains(document.activeElement) ? document.activeElement.dataset.do ?? 'h1' : null;
    things.innerHTML = drawn = html;
    place(things);
    if ($('#queued')) paintNote($('#queued'), known.queued);
    if (focused) (focused !== 'h1' && $(`[data-do="${focused}"]:not([hidden])`, things) || $('h1', things)).focus({ preventScroll: true });
  }
  if ($('#easel')) sheetOn($('#easel'));
  tick(known, now);
  hero.setAttribute('aria-label', known.me ? `${known.me.name}. Changer la personne de ce téléphone` : 'Choisir la personne de ce téléphone');
  return fresh;
}
/** The hours and the lights, without drawing anything again. */
export function tick(known, now) {
  const paint = (el, l, mark) => { for (const k of ['sky', 'horizon', 'far', 'near']) el.style.setProperty(mark + k, l[k]); };
  const there = light(now, HOME), here = known.now.kind === 'far' ? light(now, known.place) : there;
  paint(app, here, '--');
  app.classList.toggle('day', here.day);
  for (const el of things.querySelectorAll('[data-clock]')) {
    const text = hour(now, el.dataset.clock ? known.place : HOME);
    if (el.textContent !== text) el.textContent = text;
  }
  const band = $('#house');
  if (!band) return;
  paint(band, there, '--h-');
  band.classList.toggle('sunny', there.day);
  band.classList.toggle('dark', !there.day);
}
export const forget = () => { drawn = ''; };
export const whereabouts = now => away(now);
export const stand = (known, jump = true) => heroTo($('.spot', things), known.me && standing(known.me.figure), { jump });

/** Whoever greets drops in from the TV, and waves. */
export async function welcome(known) {
  const all = greeters(known), imgs = () => [...things.querySelectorAll('.visitor img')];
  say(known.now.title);
  await land($('#visitors'), 420);
  if (matchMedia('(prefers-reduced-motion: reduce)').matches) return;
  for (let i = 0; i < 6 && all.length && $('#visitors'); i++) {
    await new Promise(r => setTimeout(r, 190));
    imgs().forEach((img, k) => all[k] && sprite(img, waving(all[k].figure, i % 2 ? 0 : 1)));
  }
}
