/** Sends the notes to the relay. A note is kept on this phone first, and leaves when the network allows. */
import { newId, open } from './letter.js';

const kept = {
  get(name) { try { return JSON.parse(localStorage.getItem(name)); } catch { return null; } },
  set(name, value) { try { value === null ? localStorage.removeItem(name) : localStorage.setItem(name, JSON.stringify(value)); } catch { /* full or refused: the memory of the page does */ } },
};
export { kept };

/** {@code changed} runs whenever there is something new to say. */
export class Post {
  constructor(changed) {
    this.changed = changed;
    this.waiting = kept.get('outbox'); // { id, note } not yet given to the relay
    this.state = null;                 // what the relay says
    this.trouble = null;               // 'network', 'key' or 'relay'
    this.busy = false;
  }

  async unlock(key) { this.home = await open(key); }

  send(note) {
    this.waiting = { id: newId(), note };
    kept.set('outbox', this.waiting);
    return this.look();
  }

  /** Gives the waiting note if there is one, else asks where the last one is. */
  async look() {
    if (!this.home || this.busy) return;
    this.busy = true;
    this.changed();
    const letter = this.waiting;
    try {
      const answer = letter
        ? await this.call('PUT', `/api/note?id=${letter.id}`, await this.home.seal(letter.id, letter.note))
        : await this.call('GET', '/api/state');
      this.trouble = answer.status === 401 ? 'key' : answer.ok ? null : 'relay';
      if (answer.ok) {
        this.state = await answer.json();
        if (letter && this.waiting === letter) kept.set('outbox', this.waiting = null);
      }
    } catch {
      this.trouble = 'network';
    }
    this.busy = false;
    this.changed();
  }

  call(method, path, body) {
    return fetch(path, { method, body, headers: { Authorization: `Bearer ${this.home.door}` }, signal: AbortSignal.timeout(30000), redirect: 'error' });
  }

  /** True while it is worth asking again soon. */
  get pending() { return Boolean(this.waiting || this.state?.waiting); }
}
