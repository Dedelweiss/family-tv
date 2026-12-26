/** The line kept open with the relay while the page shows: it says at once what changed at home. */
const PING = 25_000, PATIENCE = 10_000, LONGEST = 30_000;

export class Live {
  /** {@code hear} receives { t: 'state', … } or { t: 'wave' }; {@code changed} runs when the line opens or drops. */
  constructor({ hear, changed }) {
    Object.assign(this, { hear, changed, door: null, socket: null, on: false, tries: 0 });
  }

  open(door) {
    this.close();
    this.door = door;
    this.#dial();
  }

  close() {
    this.door = null;
    this.#drop();
  }

  #dial() {
    if (!this.door || this.socket) return;
    const url = new URL('/api/live?side=phone', location.href);
    url.protocol = url.protocol.replace('http', 'ws');
    const socket = this.socket = new WebSocket(url, ['family', this.door]); // a browser cannot send a header here
    socket.onopen = () => { if (socket === this.socket) { this.tries = 0; this.#set(true); this.#beat(); } };
    socket.onmessage = e => { if (socket === this.socket) this.#word(e.data); };
    socket.onclose = () => { if (socket === this.socket) this.#lost(); };
  }

  #word(text) {
    clearTimeout(this.deadline);
    if (text === 'pong') return;
    try { this.hear(JSON.parse(text)); } catch { /* not for us */ }
  }

  /** A phone that changed network keeps a line that looks open: only a missing answer tells. */
  #beat() {
    clearInterval(this.beat);
    this.beat = setInterval(() => {
      this.socket.send('ping');
      clearTimeout(this.deadline);
      this.deadline = setTimeout(() => this.#lost(), PATIENCE);
    }, PING);
  }

  #lost() {
    this.#drop();
    if (this.door) this.again = setTimeout(() => this.#dial(), Math.min(LONGEST, 1000 * 2 ** this.tries++));
  }

  #drop() {
    clearInterval(this.beat);
    clearTimeout(this.deadline);
    clearTimeout(this.again);
    const old = this.socket;
    this.socket = null;
    old?.close();
    this.#set(false);
  }

  #set(on) {
    if (this.on === on) return;
    this.on = on;
    this.changed();
  }
}
