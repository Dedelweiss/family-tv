/** Sends the notes to the relay. A note is kept on this phone first, and leaves when the network allows. */
import { newId, open } from './letter.js';

const kept = {
  get(name) { try { return JSON.parse(localStorage.getItem(name)); } catch { return null; } },
  set(name, value) { try { value === null ? localStorage.removeItem(name) : localStorage.setItem(name, JSON.stringify(value)); return true; } catch { return false; /* full or refused: the memory of the page does */ } },
};
export { kept };

const MOST = 5; // notes kept without network
/** The version before kept one note only, by itself. */
const line = saved => Array.isArray(saved) ? saved : saved?.id ? [saved] : [];

/** {@code changed} runs whenever there is something new to say. */
export class Post {
  constructor(changed) {
    this.changed = changed;
    this.outbox = line(kept.get('outbox')); // { id, note }, not yet given to the relay, the oldest first
    this.mine = kept.get('mine');           // the last one given, until the TV has it
    this.refused = false;                   // the relay will never take the last one
    this.state = null;                      // what the relay says
    this.trouble = null;                    // 'network', 'key' or 'relay'
    this.busy = false;
  }

  async unlock(key) { this.home = await open(key); }

  get full() { return this.outbox.length >= MOST; }

  send(note) {
    this.refused = false;
    this.outbox.push({ id: newId(), note });
    kept.set('outbox', this.outbox);
    return this.look();
  }

  /** Gives the notes that wait, else asks how things are. */
  async look() {
    if (!this.home || this.busy) return;
    this.busy = true;
    do await this.#step(this.outbox[0]); while (this.outbox.length && !this.trouble);
    this.busy = false;
    this.changed();
  }

  async #step(letter) {
    try {
      const answer = letter
        ? await this.call('PUT', `/api/note?id=${letter.id}`, await this.home.seal(letter.id, letter.note))
        : await this.call('GET', '/api/state');
      const never = Boolean(letter) && [400, 411, 413].includes(answer.status);
      this.trouble = answer.status === 401 ? 'key' : answer.ok || never ? null : 'relay';
      if (letter && (answer.ok || never)) this.#given(letter, never);
      if (answer.ok) this.hear(await answer.json());
    } catch {
      this.trouble = 'network';
    }
  }

  #given(letter, never) {
    this.outbox = this.outbox.filter(l => l !== letter);
    kept.set('outbox', this.outbox.length ? this.outbox : null);
    this.refused = never;
    kept.set('mine', this.mine = never ? null : letter);
  }

  /** What the relay says, asked for or not. */
  hear(state) {
    this.state = state;
    this.trouble = null;
    if (this.mine?.note && state.letter?.id === this.mine.id && state.letter.taken) kept.set('mine', this.mine = { id: this.mine.id }); // the drawing is no longer needed
    this.changed();
  }

  call(method, path, body) {
    return fetch(path, { method, body, headers: { Authorization: `Bearer ${this.home.door}` }, signal: AbortSignal.timeout(30000), redirect: 'error' });
  }
}
