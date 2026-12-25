import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { createServer } from 'node:http';
import { after, before, test } from 'node:test';
import { createTestHarness } from 'wrangler';
import { pushable } from '../src/push.js';
import { keyIn, newId, open } from '../public/letter.js';

const KEY = 'AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8';
let relay, base, home, pushes = [], pushStatus = 201;
/** Stands for Apple's push service. */
const service = createServer((req, res) => { pushes.push({ path: req.url, ...req.headers }); res.writeHead(pushStatus).end(); });
const call = (method, path, body, door = home.door) => fetch(new URL(path, base), { method, body, headers: door ? { Authorization: `Bearer ${door}` } : {} });
const pushAt = () => `http://127.0.0.1:${service.address().port}`;
const state = async () => (await call('GET', '/api/state')).json();

before(async () => {
  home = await open(KEY);
  await new Promise(ready => service.listen(0, '127.0.0.1', ready));
  relay = createTestHarness({ workers: [{ configPath: new URL('../wrangler.jsonc', import.meta.url), secrets: { DOOR: createHash('sha256').update(home.door).digest('hex'), TEST_PUSH: pushAt() } }] });
  base = (await relay.listen()).url;
});
after(async () => { await relay.close(); service.close(); });

test('nobody enters without the key', async () => {
  const other = await open(KEY.replace('AAEC', 'BBEC'));
  for (const door of [null, 'short', other.door]) {
    for (const [method, path] of [['GET', '/api/state'], ['GET', '/api/note'], ['PUT', `/api/note?id=${newId()}`], ['POST', `/api/taken?id=${newId()}`],
      ['GET', '/api/waves'], ['POST', `/api/wave?id=${newId()}`], ['GET', '/api/phones'], ['GET', '/api/push'], ['PUT', '/api/phone'], ['DELETE', '/api/phone']]) {
      assert.equal((await call(method, path, method === 'GET' ? undefined : 'x', door)).status, 401);
    }
  }
});

test('a note waits, is taken once, and leaves nothing behind', async () => {
  assert.equal((await call('GET', '/api/note')).status, 204);
  const id = newId(), sealed = await home.seal(id, { by: 'Ana', lines: [] });
  assert.equal((await (await call('PUT', `/api/note?id=${id}`, sealed)).json()).letter.id, id);
  assert.equal((await state()).letter.taken, null);
  const got = await call('GET', '/api/note');
  assert.equal(got.headers.get('X-Note'), id);
  assert.deepEqual(new Uint8Array(await got.arrayBuffer()), sealed);
  await call('POST', `/api/taken?id=${id}&fine=1`);
  assert.equal((await call('GET', '/api/note')).status, 204);
  const s = await state();
  assert.equal(s.letter.fine, true);
  assert.ok(s.letter.taken >= s.letter.sent && s.looked >= s.letter.sent);
  await call('PUT', `/api/note?id=${id}`, sealed); // sent again after a lost answer
  assert.equal((await call('GET', '/api/note')).status, 204);
});

const ANA = 'Ana0000000000000000000', BOB = 'Bob0000000000000000000';
const phones = async () => (await call('GET', '/api/phones')).json();

test('notes wait in line, the oldest first, ten at most', async () => {
  const ids = Array.from({ length: 12 }, newId);
  for (const id of ids) await call('PUT', `/api/note?id=${id}`, id);
  assert.equal((await state()).waiting, 10);
  for (const id of ids.slice(2)) {
    const got = await call('GET', '/api/note');
    assert.equal(got.headers.get('X-Note'), id);
    assert.equal(await got.text(), id);
    await call('POST', `/api/taken?id=${id}&fine=0`);
  }
  const s = await state();
  assert.deepEqual([s.waiting, s.letter.id, s.letter.fine], [0, ids[11], false]);
});

test('a greeting wakes the phones up, and the TV learns it was seen', async () => {
  const endpoint = pushAt() + '/phone', id = newId(), key = (await (await call('GET', '/api/push')).json()).key;
  assert.equal((await call('PUT', `/api/phone?id=${ANA}`, JSON.stringify({ endpoint }))).status, 200);
  assert.deepEqual(await (await call('POST', `/api/wave?id=${id}`, 'A'.repeat(60))).json(), { phones: 1, reached: 1 });
  const [, head, claims, sign, k] = /^vapid t=([^.]+)\.([^.]+)\.([^,]+), k=(.+)$/.exec(pushes[0].authorization), said = JSON.parse(Buffer.from(claims, 'base64url'));
  assert.equal(k, key);
  assert.equal(said.aud, pushAt());
  assert.ok(said.exp - Date.now() / 1000 < 86400 && said.sub.startsWith('http'));
  const open = await crypto.subtle.importKey('raw', Buffer.from(key, 'base64url'), { name: 'ECDSA', namedCurve: 'P-256' }, false, ['verify']);
  assert.ok(await crypto.subtle.verify({ name: 'ECDSA', hash: 'SHA-256' }, open, Buffer.from(sign, 'base64url'), Buffer.from(`${head}.${claims}`)));
  await call('POST', `/api/wave?id=${id}`, 'A'.repeat(60)); // sent again after a lost answer
  assert.equal(pushes.length, 1);
  const moved = (await call('GET', '/api/note')).headers.get('X-Phones');
  assert.equal((await phones())[0].seen, null);
  assert.equal((await (await call('GET', '/api/waves')).json())[0].id, id);
  await call('POST', `/api/seen?id=${id}&phone=${ANA}`);
  assert.ok((await phones())[0].seen);
  assert.notEqual((await call('GET', '/api/note')).headers.get('X-Phones'), moved);
});

test('a greeting for one phone only rings and shows there', async () => {
  const name = await home.name(BOB, 'Bob'), id = newId(), list = async p => (await (await call('GET', `/api/waves?phone=${p}`)).json()).map(w => w.id);
  assert.equal((await call('PUT', `/api/phone?id=${BOB}`, JSON.stringify({ endpoint: pushAt() + '/bob', name }))).status, 200);
  pushes = [];
  assert.deepEqual(await (await call('POST', `/api/wave?id=${id}&to=${BOB}`, 'D'.repeat(60))).json(), { phones: 1, reached: 1 });
  assert.deepEqual(pushes.map(p => p.path), ['/bob']);
  assert.ok((await list(BOB)).includes(id));
  assert.ok(!(await list(ANA)).includes(id) && !(await list('')).includes(id));
  await call('POST', `/api/seen?id=${id}&phone=${ANA}`);
  assert.equal((await phones()).find(p => p.id === BOB).seen, null);
  await call('POST', `/api/seen?id=${id}&phone=${BOB}`);
  assert.ok((await phones()).find(p => p.id === BOB).seen);
  assert.equal((await phones()).find(p => p.id === BOB).name, name);
  assert.equal((await call('POST', `/api/wave?id=${newId()}&to=x`, 'D'.repeat(60))).status, 400);
  await call('PUT', `/api/phone?id=${newId()}`, JSON.stringify({ endpoint: pushAt() + '/bob' })); // the same phone, its page cleared
  assert.equal((await phones()).length, 2);
});

test('a phone that no longer wants greetings is forgotten', async () => {
  pushStatus = 410;
  assert.deepEqual(await (await call('POST', `/api/wave?id=${newId()}`, 'B'.repeat(60))).json(), { phones: 0, reached: 0 });
  pushes = [];
  await call('POST', `/api/wave?id=${newId()}`, 'C'.repeat(60));
  assert.equal(pushes.length, 0);
  assert.equal((await call('POST', `/api/wave?id=${newId()}`, '<script>'.repeat(9))).status, 400);
});

test('only calls the push services of the browsers', async () => {
  assert.ok(pushable('https://web.push.apple.com/QGk'));
  for (const bad of ['http://web.push.apple.com/x', 'https://web.push.apple.com.example.org/x', 'https://web.push.apple.com:8443/x', 'https://127.0.0.1/x', 'x']) assert.equal(pushable(bad), false);
  assert.equal((await call('PUT', `/api/phone?id=${ANA}`, JSON.stringify({ endpoint: 'https://example.org/' }))).status, 400);
  assert.equal((await call('PUT', `/api/phone?id=${ANA}`, 'x')).status, 400);
});

test('refuses what is too large, empty or unknown', async () => {
  assert.equal((await call('PUT', `/api/note?id=${newId()}`, new Uint8Array(1_000_001))).status, 413);
  assert.equal((await call('PUT', `/api/note?id=${newId()}`, new Uint8Array(1_000_000))).status, 200);
  assert.equal((await call('PUT', '/api/note?id=../x', 'x')).status, 400);
  assert.equal((await call('POST', `/api/wave?id=${newId()}`, 'A'.repeat(2001))).status, 413);
  assert.equal((await call('PUT', `/api/note?id=${newId()}`, '')).status, 411);
  assert.equal((await call('DELETE', '/api/note')).status, 404);
});

test('finds the key in a link', () => {
  assert.equal(keyIn(`https://example.org/#k=${KEY}`), KEY);
  assert.equal(keyIn(` ${KEY} `), KEY);
  assert.equal(keyIn('https://example.org/'), null);
  assert.equal(keyIn(null), null);
});

test('seals like the TV expects (the same letter is in RelayLetterTest.java)', async () => {
  const sealed = await home.seal('AAAAAAAAAAAAAAAAAAAAAA', { by: 'Zoé' }, new Uint8Array(12));
  assert.equal(home.door, '-F3zz7xrMlP7PxBLvJxu8uuXBBoO9PmECDsFU3KbHQw');
  assert.equal(Buffer.from(sealed).toString('base64'), 'AAAAAAAAAAAAAAAA9PfMEjBkT5RODPGHOS5CTkyPlI127CatNBWrXCc=');
});

test('opens the greetings of the TV (the same one is in RelayLetterTest.java)', async () => {
  const sealed = 'AAAAAAAAAAAAAAAA9PfMEjBkT5RODPGHOW7NF9bMYq-A7J1TkxvSf1w';
  assert.deepEqual(await home.wave('AAAAAAAAAAAAAAAAAAAAAA', sealed), { by: 'Zoé' });
  assert.equal(await home.wave('BAAAAAAAAAAAAAAAAAAAAA', sealed), null);
});

test('seals the name of a phone (the same one is in WavePhonesTest.java)', async () => {
  const id = 'AAAAAAAAAAAAAAAAAAAAAA', sealed = await home.seal('phone:' + id, { name: 'Zoé' }, new Uint8Array(12));
  assert.equal(Buffer.from(sealed).toString('base64url'), 'AAAAAAAAAAAAAAAA9PfACn87T_QDlTdm7ZDrdB9dgU13IwBYmoTCf8ODKA');
});
