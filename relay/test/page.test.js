import assert from 'node:assert/strict';
import { readdirSync, readFileSync } from 'node:fs';
import { test } from 'node:test';
import { CAST, foot, known, peopleIn, standing, waving } from '../public/figures.js';
import { away, light } from '../public/light.js';
import { open } from '../public/letter.js';
import { noteAt, situation, tvHere, unseen } from '../public/status.js';

const NOW = Date.UTC(2027, 2, 10, 20, 0), MIN = 60_000, root = new URL('../public/', import.meta.url);
const state = (tv, more = {}) => ({ letter: null, waiting: 0, looked: NOW - 60 * MIN, tv, house: null, ...more });
const ON = { here: true, left: null }, OFF = { here: false, left: { at: NOW - 30 * MIN, why: 'off' } }, BUSY = { here: false, left: { at: NOW - 30 * MIN, why: 'busy' } };
const look = more => situation({ state: state(ON), trouble: null, outbox: [], mine: null, refused: false, wave: null, place: null, ...more }, NOW);

test('the page works without network: every file is kept', () => {
  const sw = readFileSync(new URL('sw.js', root), 'utf8'), listed = sw.slice(sw.indexOf('const FILES'), sw.indexOf("addEventListener('install'"));
  const pictures = /PICTURES = `([^`]+)`/.exec(listed)[1].trim().split(/\s+/), files = [...listed.slice(0, listed.indexOf('PICTURES')).matchAll(/'([^']+)'/g)].map(m => m[1]);
  assert.deepEqual(pictures.map(p => p + '.webp').sort(), readdirSync(new URL('img', root)).sort());
  const there = ['', 'css/'].flatMap(d => readdirSync(new URL('./' + d, root)).filter(f => /\.(js|css)$/.test(f) && f !== 'sw.js').map(f => d + f));
  assert.deepEqual(files.filter(f => /\.(js|css)$/.test(f)).sort(), there.sort());
});

test('every figure of the TV has its pictures', () => {
  const java = readFileSync(new URL('../../launcher/app/src/main/java/com/ivantrj/glasslauncher/Party.java', import.meta.url), 'utf8');
  const shapes = [.../SHAPES = \{([^}]+)\}/.exec(java)[1].matchAll(/"([a-z]+)"/g)].map(m => m[1]), kept = new Set(readdirSync(new URL('img', root)));
  assert.ok(shapes.length >= 23);
  for (const s of [...shapes, ...CAST.map(([id]) => id)]) {
    assert.ok(known(s), s);
    for (const picture of [standing(s), waving(s, 0), waving(s, 1), foot(s)]) if (picture) assert.ok(kept.has(picture + '.webp'), picture);
  }
});

test('the people come from the TV, never trusted', async () => {
  const home = await open('AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8'), id = 'AAAAAAAAAAAAAAAAAAAAAA';
  assert.deepEqual(await home.house(id, 'AAAAAAAAAAAAAAAA9PfeDn0uAasD9QP4OQ_RoIw_T7hTqvzPJ48z0nI'), { people: [] }); // the same one is in LiveLinkTest.java
  assert.equal(await home.wave(id, 'AAAAAAAAAAAAAAAA9PfeDn0uAasD9QP4OQ_RoIw_T7hTqvzPJ48z0nI'), null);
  assert.deepEqual(peopleIn({ people: [{ name: ' Zoé ', figure: 'tabby' }, { name: 'Max', figure: '../x' }, { figure: 'son' }, null] }), [{ name: 'Zoé', figure: 'tabby' }, { name: 'Max', figure: 'father' }]);
  assert.equal(peopleIn({ people: 'x' }), null);
});

test('the TV is there while its line is open, or while an older one asks', () => {
  assert.ok(tvHere(state(ON), NOW));
  assert.ok(!tvHere(state(OFF), NOW));
  assert.ok(tvHere({ looked: NOW - MIN }, NOW));
  assert.ok(tvHere(state({ here: false, left: null }, { looked: NOW - MIN }), NOW));
  assert.ok(!tvHere(state({ here: false, left: { at: NOW - 10_000, why: 'busy' } }, { looked: NOW - 20_000 }), NOW)); // it asked, then left
  assert.ok(!tvHere(null, NOW));
});

test('the home screen says what is true', () => {
  assert.equal(look().line, 'Rien en cours sur la télé.');
  assert.equal(look({ state: state(OFF) }).title, 'La télé est éteinte');
  assert.equal(look({ state: state(BUSY) }).title, 'La télé est ailleurs');
  assert.equal(look({ trouble: 'network' }).title, 'Pas de réseau');
  assert.equal(look({ trouble: 'relay' }).title, 'La maison ne répond pas');
  assert.equal(look({ state: null }).kind, 'calm');
  assert.equal(look({ place: { name: 'au Japon' } }).kind, 'far');
  assert.equal(look({ wave: { id: 'a', by: 'Zoé', sent: NOW - 5000 }, place: {} }).title, 'Zoé vous fait coucou');
});

test('a note is followed from the hand to the TV', () => {
  const mine = { id: 'n' }, letter = more => ({ letter: { id: 'n', sent: NOW - MIN, taken: null, fine: null, ...more } });
  assert.equal(noteAt({ state: null, outbox: [mine], mine: null }, NOW), 'kept');
  assert.equal(look({ trouble: 'network', outbox: [mine] }).waiting, 1);
  assert.equal(look({ state: state(ON, { ...letter(), waiting: 1 }), mine }).line, 'Votre mot arrive sur la télé.');
  assert.equal(look({ state: state(OFF, { ...letter(), waiting: 1 }), mine }).line, 'Votre mot attend. Il s’affichera quand elle se rallumera.');
  assert.equal(look({ state: state(ON, letter({ taken: NOW - MIN, fine: true })), mine }).line, 'Votre mot est sur la télé.');
  assert.equal(look({ state: state(ON, letter({ taken: NOW - 60 * MIN, fine: true })), mine }).line, 'Rien en cours sur la télé.');
  assert.match(look({ state: state(ON, letter({ taken: NOW - MIN, fine: false })), mine }).line, /pas pu/);
  assert.match(look({ refused: true }).line, /pas pu/);
});

test('an old or a seen greeting is not a surprise', () => {
  const wave = { id: 'w', sent: NOW - MIN };
  assert.equal(unseen(wave, null, NOW), wave);
  assert.equal(unseen(wave, 'w', NOW), null);
  assert.equal(unseen({ id: 'w', sent: NOW - 5 * 1440 * MIN }, null, NOW), null);
  assert.equal(unseen(undefined, null, NOW), null);
});

test('far away is another hour, not another name', () => {
  assert.equal(away(NOW, 'Europe/Paris'), null);
  assert.equal(away(NOW, 'Europe/Madrid'), null);
  assert.equal(away(NOW, 'Asia/Seoul').name, 'en Corée');
  assert.equal(away(NOW, 'America/Lima').name, 'ici');
  assert.equal(light(NOW, away(NOW, 'Asia/Seoul')).day, false); // five in the morning
  assert.equal(light(NOW + 180 * MIN, away(NOW, 'Asia/Seoul')).day, true);
});
