/**
 * The letter box between somebody far away and the family's TV. The phone and the TV encrypt and
 * decrypt; nothing here can read what passes. One family, one box: both sides show the same key
 * (DOOR is the hash of the pass made from it).
 */
export { Mailbox } from './mailbox.js';

const MAX_NOTE = 1_000_000, MAX_WAVE = 2000, MAX_PHONE = 2000;
const ID = /^[A-Za-z0-9_-]{22}$/, WAVE = /^[A-Za-z0-9_-]{30,1600}$/, NAME = /^[A-Za-z0-9_-]{30,300}$/;

const HEADERS = { 'Cache-Control': 'no-store', 'X-Content-Type-Options': 'nosniff' };
const json = (value, status = 200) => Response.json(value, { status, headers: HEADERS });
class Refusal extends Error {
  constructor(name, status) { super(name); this.status = status; }
}

async function allowed(request, env) {
  // a browser cannot send a header with a WebSocket: the pass comes second in its list of protocols
  const key = /^Bearer ([A-Za-z0-9_-]{43})$/.exec(request.headers.get('Authorization') ?? '')?.[1]
    ?? /^family, ?([A-Za-z0-9_-]{43})$/.exec(request.headers.get('Sec-WebSocket-Protocol') ?? '')?.[1];
  if (!key || !/^[0-9a-f]{64}$/.test(env.DOOR ?? '')) return false;
  const hash = new Uint8Array(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(key)));
  return crypto.subtle.timingSafeEqual(hash, Uint8Array.from(env.DOOR.match(/../g), x => parseInt(x, 16)));
}

async function body(request, most) {
  const size = Number(request.headers.get('Content-Length'));
  if (!size) throw new Refusal('empty', 411);
  if (size > most) throw new Refusal('size', 413);
  const bytes = await request.arrayBuffer();
  if (bytes.byteLength > most) throw new Refusal('size', 413);
  return bytes;
}

async function phone(request) {
  const { endpoint, name = null } = await body(request, MAX_PHONE).then(b => JSON.parse(new TextDecoder().decode(b)) ?? {}).catch(() => ({}));
  if (typeof endpoint !== 'string' || name !== null && !(typeof name === 'string' && NAME.test(name))) throw new Refusal('phone', 400);
  return { endpoint, name };
}

function ids(list) {
  const all = list ? list.split(',') : [];
  if (all.length > 8 || !all.every(id => ID.test(id))) throw new Refusal('id', 400);
  return [...new Set(all)];
}

/** Each request the box answers; {@code id} is checked before those that need one. */
const ROUTES = {
  'GET /api/state': async (request, box) => json(await box.state()),
  'GET /api/live': async (request, box) => {
    if (request.headers.get('Upgrade')?.toLowerCase() !== 'websocket') throw new Refusal('upgrade', 426);
    return box.fetch(request);
  },
  'PUT /api/note': async (request, box, id) => json(await box.put(id(), await body(request, MAX_NOTE))),
  'GET /api/note': async (request, box) => {
    const { letter, phones } = await box.next(), headers = { ...HEADERS, 'X-Phones': phones };
    if (!letter) return new Response(null, { status: 204, headers });
    return new Response(letter.body, { headers: { ...headers, 'Content-Type': 'application/octet-stream', 'X-Note': letter.id } });
  },
  'POST /api/taken': async (request, box, id, url) => json(await box.taken(id(), url.searchParams.get('fine') === '1') ?? { ok: true }),
  'POST /api/wave': async (request, box, id, url) => {
    const sealed = new TextDecoder().decode(await body(request, MAX_WAVE));
    if (!WAVE.test(sealed)) throw new Refusal('wave', 400);
    return json(await box.wave(id(), sealed, ids(url.searchParams.get('to')), url.origin));
  },
  'GET /api/waves': async (request, box, id, url) => json(await box.waves(ids(url.searchParams.get('phone'))[0] ?? '')),
  'POST /api/seen': async (request, box, id, url) => json(await box.seen(id(), ids(url.searchParams.get('phone'))[0] ?? '') ?? { ok: true }),
  'GET /api/phones': async (request, box) => json(await box.phones()),
  'GET /api/push': async (request, box) => json({ key: await box.pushKey() }),
  'PUT /api/phone': async (request, box, id) => {
    const { endpoint, name } = await phone(request);
    if (!await box.remember(id(), endpoint, name)) throw new Refusal('phone', 400);
    return json({ ok: true });
  },
  'DELETE /api/phone': async (request, box) => json(await box.forget((await phone(request)).endpoint) ?? { ok: true }),
};

async function api(request, env, url) {
  if (!await allowed(request, env)) throw new Refusal('key', 401);
  const route = ROUTES[`${request.method} ${url.pathname}`];
  if (!route) throw new Refusal('unknown', 404);
  const id = () => {
    const given = url.searchParams.get('id') ?? '';
    if (!ID.test(given)) throw new Refusal('id', 400);
    return given;
  };
  return route(request, env.MAILBOX.get(env.MAILBOX.idFromName('family')), id, url);
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (!url.pathname.startsWith('/api/')) return env.ASSETS.fetch(request);
    try {
      return await api(request, env, url);
    } catch (e) {
      if (e instanceof Refusal) return json({ error: e.message }, e.status);
      console.error(e.name); // never the request: it carries the key
      return json({ error: 'trouble' }, 500);
    }
  },
};
