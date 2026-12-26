/**
 * The open lines: the TV while its home screen shows, and the phones while their page shows. They may
 * all stay open while the box sleeps. A phone only listens; the TV says who lives here, and why it leaves.
 */
const PHONES = 16, MAX_WORD = 4096, HERE = 150_000;
const ID = /^[A-Za-z0-9_-]{22}$/, SEALED = /^[A-Za-z0-9_-]{30,3600}$/;
const OPEN = 1;

export class Lines {
  constructor(ctx) {
    this.ctx = ctx;
    ctx.setWebSocketAutoResponse(new WebSocketRequestResponsePair('ping', 'pong')); // without waking the box up
  }

  #open(side) { return this.ctx.getWebSockets(side).filter(l => l.readyState === OPEN); }

  /** One TV: the newest line replaces the former. Too many phones: the oldest leaves. */
  accept(side, protocol) {
    const [client, server] = Object.values(new WebSocketPair()), before = this.#open(side);
    this.ctx.acceptWebSocket(server, [side]);
    const extra = side === 'tv' ? before : before.sort((a, b) => since(a) - since(b)).slice(0, Math.max(0, before.length + 1 - PHONES));
    for (const old of extra) old.close(1000, 'replaced');
    server.serializeAttachment({ side, since: Date.now(), looked: Date.now() });
    const answer = new Response(null, { status: 101, webSocket: client, headers: protocol ? { 'Sec-WebSocket-Protocol': protocol } : {} });
    return { answer, line: server };
  }

  /** The TV asks for its notes every minute: a line on which it stopped asking is a dead one. */
  looked(now) {
    for (const tv of this.#open('tv')) {
      const known = tv.deserializeAttachment();
      if (!known?.left) tv.serializeAttachment({ ...known, looked: now }); // it said goodbye: a last request changes nothing
    }
  }
  lastLook() { return Math.max(0, ...this.#open('tv').map(tv => tv.deserializeAttachment()?.looked ?? 0)); }
  tvHere(now) { return now - this.lastLook() < HERE; }

  tellPhones(value) { for (const phone of this.#open('phone')) tell(phone, value); }
  tellTv(value) { for (const tv of this.#open('tv')) tell(tv, value); }
}

const since = line => line.deserializeAttachment()?.since ?? 0;

export function tell(line, value) {
  try { line.send(JSON.stringify(value)); } catch { /* it just left */ }
}

/** What the TV may say, or null: { t: 'house', id, body } or { t: 'bye', why }. */
export function word(text) {
  if (typeof text !== 'string' || text.length > MAX_WORD) return null;
  try {
    const m = JSON.parse(text);
    if (m?.t === 'house' && ID.test(m.id) && SEALED.test(m.body)) return { t: 'house', id: m.id, body: m.body };
    if (m?.t === 'bye' && (m.why === 'off' || m.why === 'busy')) return { t: 'bye', why: m.why };
  } catch { /* not for us */ }
  return null;
}
