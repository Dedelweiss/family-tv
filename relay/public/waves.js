/** The greetings ("coucou") somebody sends from the TV, and the permission to be told about them. */
import { moment } from './home.js';
import { greeting, newId } from './letter.js';
import { kept } from './post.js';

const $ = id => document.getElementById(id);
const unb64 = s => Uint8Array.from(atob(s.replaceAll('-', '+').replaceAll('_', '/')), c => c.charCodeAt(0));

export class Waves {
  constructor(post) {
    this.post = post;
    this.last = null;
    this.device = kept.get('device') ?? newId(); // this phone, for the TV to choose it
    kept.set('device', this.device);
    this.name = kept.get('owner') ?? '';
    this.rings = false;
    $('owner').value = this.name || (kept.get('who') ?? '');
    $('owner').oninput = () => this.#card();
    $('ring').onclick = () => this.#ask();
    navigator.serviceWorker?.addEventListener('message', () => this.look()); // one came while the page was open
  }

  async look() {
    const { home } = this.post;
    if (!home) return;
    try {
      const answer = await this.post.call('GET', `/api/waves?phone=${this.device}`);
      if (!answer.ok) return;
      const found = [];
      for (const w of await answer.json()) {
        const said = await home.wave(w.id, w.body);
        if (said) found.push({ ...w, by: String(said.by ?? '').slice(0, 20) });
      }
      this.#show(found);
      const id = found[0]?.id;
      if (id && id !== kept.get('seen') && !document.hidden && (await this.post.call('POST', `/api/seen?id=${id}&phone=${this.device}`)).ok) kept.set('seen', id);
    } catch { /* without network the page already says so */ }
  }

  #show(found) {
    const [first, ...others] = found;
    $('waves').hidden = !first;
    if (!first) return;
    $('wave').textContent = greeting(first.by);
    $('earlier').textContent = `Envoyé ${moment(first.sent)}.` + (others.length ? ` Avant : ${others.slice(0, 3).map(w => `${w.by || 'toute la famille'} ${moment(w.sent)}`).join(', ')}.` : '');
    if (first.id !== this.last) $('waves').classList.toggle('new', first.id !== kept.get('seen'));
    this.last = first.id;
  }

  // ---------------------------------------------------------------- notifications

  get #able() { return 'serviceWorker' in navigator && 'PushManager' in window && 'Notification' in window; }

  /** Already allowed: the address of this phone is given again, it may have changed. */
  async ready() {
    if (!this.#able) return;
    this.rings = Notification.permission === 'granted' && await this.#subscribe().catch(() => false);
    this.#card();
  }

  #card(said) {
    const typed = $('owner').value.trim(), denied = Notification.permission === 'denied';
    $('bell').hidden = false;
    $('naming').hidden = denied;
    $('ring').hidden = denied || this.rings && this.name !== '' && typed === this.name;
    $('ring').textContent = this.rings ? 'Enregistrer ce nom' : 'Me prévenir';
    $('bellText').textContent = denied ? 'Les notifications sont refusées. Pour les remettre : Settings, Notifications, puis Mot maison.'
      : said ?? (!this.rings ? 'Quand la famille fait coucou depuis la télé, ce téléphone peut vous prévenir.'
        : this.name ? `Ce téléphone sonne. Sur la télé, il s’appelle ${this.name}.`
          : 'Ce téléphone sonne quand la famille fait coucou à tout le monde. Avec un nom, on pourra aussi le choisir sur la télé.');
  }

  async #ask() {
    const name = $('owner').value.trim(), before = this.name;
    if (!name) {
      this.#card('Écrivez d’abord un prénom : c’est lui qu’on choisira sur la télé.');
      return $('owner').focus();
    }
    $('ring').disabled = true;
    try {
      const answer = await Notification.requestPermission(); // must come first: iOS wants it right after the finger
      if (answer !== 'granted') return this.#card();
      this.name = name;
      if (!await this.#subscribe()) throw new Error();
      kept.set('owner', name);
      this.rings = true;
      this.#card();
    } catch {
      this.name = before;
      this.#card('L’inscription n’a pas marché. Vérifiez le réseau et réessayez.');
    } finally {
      $('ring').disabled = false;
    }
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
