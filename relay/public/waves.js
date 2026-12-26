/** The greetings ("coucou") somebody sends from the TV, and the permission to be told about them. */
import { newId } from './letter.js';
import { kept } from './post.js';
import { unseen } from './status.js';

const unb64 = s => Uint8Array.from(atob(s.replaceAll('-', '+').replaceAll('_', '/')), c => c.charCodeAt(0));

export class Waves {
  /** {@code changed} runs when a greeting came, or when the phone begins to ring. */
  constructor(post, changed) {
    this.post = post;
    this.changed = changed;
    this.list = [];
    this.fresh = null; // the one to show, until the page moves on
    this.device = kept.get('device') ?? newId(); // this phone, for the TV to choose it
    kept.set('device', this.device);
    this.name = kept.get('owner') ?? '';
    this.rings = false;
    navigator.serviceWorker?.addEventListener('message', () => this.look()); // one came while the page was open
  }

  get last() { return this.list[0] ?? null; }

  async look() {
    const { home } = this.post;
    if (!home || document.hidden) return;
    try {
      const answer = await this.post.call('GET', `/api/waves?phone=${this.device}`);
      if (!answer.ok) return;
      const found = [];
      for (const w of await answer.json()) {
        const said = await home.wave(w.id, w.body);
        if (said) found.push({ id: w.id, sent: w.sent, by: String(said.by ?? '').slice(0, 20) });
      }
      const id = found[0]?.id, seen = kept.get('seen');
      if (id !== this.last?.id) this.fresh = unseen(found[0], seen, Date.now());
      this.list = found;
      this.changed();
      if (id && id !== seen && (await this.post.call('POST', `/api/seen?id=${id}&phone=${this.device}`)).ok) kept.set('seen', id);
    } catch { /* without network the page already says so */ }
  }

  // ---------------------------------------------------------------- notifications

  get able() { return 'serviceWorker' in navigator && 'PushManager' in window && 'Notification' in window; }
  get denied() { return this.able && Notification.permission === 'denied'; }

  /** Already allowed: the address and the name of this phone are given again, they may have changed. */
  async ready(name) {
    if (name) this.name = name;
    if (!this.able || Notification.permission !== 'granted') return;
    this.rings = await this.#subscribe().catch(() => false);
    if (this.rings && this.name) kept.set('owner', this.name);
    this.changed();
  }

  /** From a tap; false when it did not work. */
  async ask(name) {
    if (await Notification.requestPermission() !== 'granted') return this.denied; // must come first: iOS wants it right after the finger
    await this.ready(name);
    return this.rings;
  }

  async #subscribe() {
    const page = await navigator.serviceWorker.ready;
    const { key } = await (await this.post.call('GET', '/api/push')).json(), wanted = unb64(key);
    let mine = await page.pushManager.getSubscription();
    const its = mine && new Uint8Array(mine.options.applicationServerKey ?? []);
    if (mine && !(its.length === wanted.length && its.every((b, i) => b === wanted[i]))) { // made for another relay
      await mine.unsubscribe();
      mine = null;
    }
    mine ??= await page.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: wanted });
    const name = this.name ? await this.post.home.name(this.device, this.name) : undefined;
    return (await this.post.call('PUT', `/api/phone?id=${this.device}`, JSON.stringify({ endpoint: mine.endpoint, name }))).ok;
  }
}
