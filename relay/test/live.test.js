import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { request } from 'node:http';
import { after, before, beforeEach, afterEach, test } from 'node:test';
import { createTestHarness } from 'wrangler';
import { newId, open } from '../public/letter.js';

const KEY = 'AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8';
let relay, base, home, lines = [];
const call = (method, path, body) => fetch(new URL(path, base), { method, body, headers: { Authorization: `Bearer ${home.door}` } });

/** A line that remembers what it heard; next() waits for the first word that fits. */
function line(side, door = home.door) {
  const url = new URL(`/api/live?side=${side}`, base);
  url.protocol = 'ws:';
  const socket = new WebSocket(url, ['family', door]), heard = [], waiting = [];
  lines.push(socket);
  socket.onmessage = e => { heard.push(e.data === 'pong' ? { t: 'pong' } : JSON.parse(e.data)); waiting.splice(0).forEach(go => go()); };
  const next = async fits => {
    for (const end = Date.now() + 4000; Date.now() < end;) {
      const at = heard.findIndex(fits);
      if (at >= 0) return heard.splice(0, at + 1).at(-1);
      await new Promise(go => { waiting.push(go); setTimeout(go, 200); });
    }
    throw new Error(`never heard: ${fits}`);
  };
  const ready = new Promise((yes, no) => { socket.onopen = yes; socket.onerror = () => no(new Error('refused')); });
  const closed = new Promise(yes => { socket.onclose = yes; });
  return { socket, next, ready, closed, say: m => socket.send(JSON.stringify(m)) };
}
const status = async () => (await call('GET', '/api/state')).json();
const tvIs = here => m => m.t === 'state' && m.tv.here === here;

before(async () => {
  home = await open(KEY);
  relay = createTestHarness({ workers: [{ configPath: new URL('../wrangler.jsonc', import.meta.url), secrets: { DOOR: createHash('sha256').update(home.door).digest('hex') } }] });
  base = (await relay.listen()).url;
});
after(() => relay.close());
beforeEach(() => { lines = []; });
afterEach(async () => {
  for (const l of lines) l.close();
  while ((await status()).tv.here) await new Promise(go => setTimeout(go, 50));
});

test('no line without the key, nor without an upgrade', async () => {
  await assert.rejects(line('phone', (await open(KEY.replace('AAEC', 'BBEC'))).door).ready);
  await assert.rejects(line('phone', 'short').ready);
  assert.equal((await call('GET', '/api/live')).status, 426);
});

test('the TV enters with a header, as Java does', async () => {
  const url = new URL('/api/live?side=tv', base);
  const [answer, socket] = await new Promise((yes, no) => request(url, { headers: { Connection: 'Upgrade', Upgrade: 'websocket', 'Sec-WebSocket-Version': '13', 'Sec-WebSocket-Key': 'AAAAAAAAAAAAAAAAAAAAAA==', Authorization: `Bearer ${home.door}` } })
    .on('upgrade', (res, s) => yes([res, s])).on('response', res => no(new Error(res.statusCode))).on('error', no).end());
  assert.equal(answer.headers['sec-websocket-protocol'], undefined);
  assert.equal((await status()).tv.here, true);
  socket.destroy();
});

test('a note calls the TV at once, and the phone hears it was shown', async () => {
  const tv = line('tv'), phone = line('phone'), id = newId();
  await Promise.all([tv.ready, phone.ready]);
  await call('PUT', `/api/note?id=${id}`, 'sealed');
  await tv.next(m => m.t === 'look');
  await phone.next(m => m.t === 'state' && m.letter?.id === id && !m.letter.taken);
  await call('POST', `/api/taken?id=${id}&fine=1`);
  assert.equal((await phone.next(m => m.t === 'state' && m.letter?.taken)).letter.fine, true);
});

test('the phones know whether the TV is there, and why it left', async () => {
  const phone = line('phone');
  await phone.ready;
  const tv = line('tv');
  await tv.ready;
  await phone.next(tvIs(true));
  tv.say({ t: 'bye', why: 'off' });
  assert.equal((await phone.next(tvIs(false))).tv.left.why, 'off');
  tv.socket.close();
  await tv.closed;
  assert.equal((await status()).tv.left.why, 'off'); // the goodbye is not forgotten when the line closes
  const again = line('tv');
  await again.ready;
  await phone.next(tvIs(true));
  again.socket.close();
  assert.equal((await phone.next(tvIs(false))).tv.left.why, null);
});

test('a second TV line replaces the first without a goodbye', async () => {
  const one = line('tv');
  await one.ready;
  const two = line('tv');
  await two.ready;
  for (const end = Date.now() + 4000; one.socket.readyState === WebSocket.OPEN && Date.now() < end;) await new Promise(go => setTimeout(go, 20)); // the closing itself is slow here
  assert.notEqual(one.socket.readyState, WebSocket.OPEN);
  assert.equal((await status()).tv.here, true);
});

test('the people of the house stay for a phone that opens later', async () => {
  const tv = line('tv'), id = newId();
  await tv.ready;
  tv.say({ t: 'house', id, body: 'H'.repeat(60) });
  tv.say({ t: 'bye', why: 'busy' });
  const phone = line('phone');
  await phone.ready;
  assert.deepEqual((await phone.next(m => m.t === 'state' && m.house?.id === id)).house, { id, body: 'H'.repeat(60) });
});

test('a greeting reaches the page that is open', async () => {
  const phone = line('phone');
  await phone.ready;
  await call('POST', `/api/wave?id=${newId()}`, 'A'.repeat(60));
  await phone.next(m => m.t === 'wave');
});

test('answers a ping, and closes on anything else', async () => {
  const phone = line('phone'), tv = line('tv');
  await Promise.all([phone.ready, tv.ready]);
  phone.socket.send('ping');
  await phone.next(m => m.t === 'pong');
  phone.say({ t: 'house', id: newId(), body: 'H'.repeat(60) });
  assert.equal((await phone.closed).code, 1008);
  tv.say({ t: 'house', id: newId(), body: '<script>'.repeat(20) });
  assert.equal((await tv.closed).code, 1008);
});
