import { DurableObject } from 'cloudflare:workers';
import { Lines, tell, word } from './live.js';
import { newKey, pushable, Pusher } from './push.js';

const WAITING = 10, WAVES = 10, PHONES = 8, LOOK_KEPT = 600_000;

/**
 * What waits between the phones and the TV: sealed notes one way, sealed greetings ("coucou") the
 * other, and where to wake the phones up. A note is erased as soon as the TV has it.
 */
export class Mailbox extends DurableObject {
  constructor(ctx, env) {
    super(ctx, env);
    const sql = this.sql = ctx.storage.sql;
    sql.exec('DROP TABLE IF EXISTS letter; DROP TABLE IF EXISTS tv;'); // the first version, one note at a time
    sql.exec('CREATE TABLE IF NOT EXISTS letters (n INTEGER PRIMARY KEY AUTOINCREMENT, id TEXT NOT NULL UNIQUE, sent INTEGER NOT NULL, taken INTEGER, fine INTEGER, body BLOB)');
    sql.exec('CREATE TABLE IF NOT EXISTS waves (n INTEGER PRIMARY KEY AUTOINCREMENT, id TEXT NOT NULL UNIQUE, sent INTEGER NOT NULL, seen INTEGER, body TEXT NOT NULL)');
    sql.exec('CREATE TABLE IF NOT EXISTS routes (wave TEXT NOT NULL, phone TEXT NOT NULL, PRIMARY KEY (wave, phone))'); // none: for everybody
    sql.exec('CREATE TABLE IF NOT EXISTS devices (id TEXT PRIMARY KEY, endpoint TEXT NOT NULL UNIQUE, name TEXT, added INTEGER NOT NULL, sent INTEGER, seen INTEGER)');
    this.#moveIn();
    sql.exec('CREATE TABLE IF NOT EXISTS facts (name TEXT PRIMARY KEY, value TEXT NOT NULL)');
    this.lines = new Lines(ctx);
    this.keptLook = Number(this.#fact('looked')) || null;
    this.looked = Math.max(this.keptLook ?? 0, this.lines.lastLook()) || null;
  }

  /** The phones of the version before had no name: they still ring for everybody until their page opens. */
  #moveIn() {
    if (!this.#all("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = 'phones'").length) return;
    this.sql.exec('INSERT OR IGNORE INTO devices (id, endpoint, added) SELECT lower(hex(randomblob(11))), endpoint, added FROM phones');
    this.sql.exec('DROP TABLE phones');
  }

  #all(query, ...values) { return this.sql.exec(query, ...values).toArray(); }
  #fact(name) { return this.#all('SELECT value FROM facts WHERE name = ?', name)[0]?.value; }
  #learn(name, value) { this.sql.exec('INSERT OR REPLACE INTO facts (name, value) VALUES (?, ?)', name, String(value)); }

  // ---------------------------------------------------------------- notes, from a phone to the TV

  /** The same note sent twice (the network dropped the answer) counts once. */
  put(id, body) {
    this.sql.exec('INSERT OR IGNORE INTO letters (id, sent, body) VALUES (?, ?, ?)', id, Date.now(), body);
    this.sql.exec('DELETE FROM letters WHERE body IS NOT NULL AND n NOT IN (SELECT n FROM letters WHERE body IS NOT NULL ORDER BY n DESC LIMIT ?)', WAITING);
    this.lines.tellTv({ t: 'look' });
    this.#tellState();
    return this.state();
  }

  /** For the TV: the oldest waiting note, if any, and the number that moves with the phones. */
  next() {
    const now = this.looked = Date.now();
    this.lines.looked(now);
    if (now - this.keptLook > LOOK_KEPT) this.#learn('looked', this.keptLook = now); // asked every minute, written down every ten
    const [letter] = this.#all('SELECT id, body FROM letters WHERE body IS NOT NULL ORDER BY n LIMIT 1');
    return { letter, phones: this.#fact('phones') ?? '0' };
  }

  /** The TV has it, or could not read it: either way it leaves the box. */
  taken(id, fine) {
    this.sql.exec('UPDATE letters SET taken = ?, fine = ?, body = NULL WHERE id = ? AND body IS NOT NULL', Date.now(), fine ? 1 : 0, id);
    this.sql.exec('DELETE FROM letters WHERE body IS NULL AND n < (SELECT MAX(n) FROM letters WHERE body IS NULL)');
    this.#tellState();
  }

  state() {
    const [l] = this.#all('SELECT id, sent, taken, fine FROM letters ORDER BY n DESC LIMIT 1');
    const [{ waiting }] = this.#all('SELECT COUNT(*) AS waiting FROM letters WHERE body IS NOT NULL');
    return { letter: l ? { id: l.id, sent: l.sent, taken: l.taken, fine: l.taken ? l.fine === 1 : null } : null, waiting, looked: this.looked, tv: this.#tv(), house: this.#known('house') };
  }

  // ---------------------------------------------------------------- the open lines (live.js)

  #known(name) { return JSON.parse(this.#fact(name) ?? 'null'); }

  /** Whether the TV shows its home screen, else when it left and why ('off', 'busy' or null). */
  #tv() { return { here: this.lines.tvHere(Date.now()), left: this.#known('left') }; }

  #tellState() { this.lines.tellPhones({ t: 'state', ...this.state() }); }

  async fetch(request) {
    const side = new URL(request.url).searchParams.get('side') === 'tv' ? 'tv' : 'phone';
    const { answer, line } = this.lines.accept(side, request.headers.has('Sec-WebSocket-Protocol') ? 'family' : null);
    if (side === 'tv') this.#tellState(); else tell(line, { t: 'state', ...this.state() });
    return answer;
  }

  webSocketMessage(line, text) {
    const [side] = this.ctx.getTags(line), said = side === 'tv' ? word(text) : null;
    if (!said) return line.close(1008, 'unknown'); // a phone has nothing to say here yet
    if (said.t === 'house') this.#learn('house', JSON.stringify({ id: said.id, body: said.body }));
    if (said.t === 'bye') this.#left(line, said.why);
    this.#tellState();
  }

  webSocketClose(line, code) {
    try { line.close(code === 1005 || code === 1006 ? 1000 : code); } catch { /* gone already */ }
    this.#gone(line);
  }
  webSocketError(line) { this.#gone(line); }

  /** Lost without a word, unless it said goodbye or another line has taken its place. */
  #gone(line) {
    if (this.ctx.getTags(line)[0] !== 'tv' || line.deserializeAttachment()?.left || this.lines.tvHere(Date.now())) return;
    this.#left(line, null);
    this.#tellState();
  }
  #left(line, why) {
    this.#learn('left', JSON.stringify({ at: Date.now(), why }));
    line.serializeAttachment({ ...line.deserializeAttachment(), looked: 0, left: true });
  }

  // ---------------------------------------------------------------- greetings, from the TV to the phones

  /** To these phones, or to all of them when {@code to} is empty. */
  async wave(id, body, to, site) {
    const known = this.#all('SELECT 1 FROM waves WHERE id = ?', id).length > 0;
    const phones = this.#all('SELECT id, endpoint FROM devices').filter(p => !to.length || to.includes(p.id));
    if (known) return { phones: phones.length, reached: phones.length };
    const now = Date.now();
    this.sql.exec('INSERT INTO waves (id, sent, body) VALUES (?, ?, ?)', id, now, body);
    for (const phone of to) this.sql.exec('INSERT INTO routes (wave, phone) VALUES (?, ?)', id, phone);
    this.sql.exec('DELETE FROM waves WHERE n NOT IN (SELECT n FROM waves ORDER BY n DESC LIMIT ?)', WAVES);
    this.sql.exec('DELETE FROM routes WHERE wave NOT IN (SELECT id FROM waves)');
    for (const p of phones) this.sql.exec('UPDATE devices SET sent = ?, seen = NULL WHERE id = ?', now, p.id);
    this.#changed();
    this.lines.tellPhones({ t: 'wave' });
    this.pusher ??= new Pusher(await this.#key(), site);
    const results = await Promise.all(phones.map(async p => {
      const result = await this.pusher.wake(p.endpoint);
      if (result === 'gone') this.forget(p.endpoint);
      return result;
    }));
    return { phones: results.filter(r => r !== 'gone').length, reached: results.filter(r => r === 'sent').length };
  }

  /** Those for everybody, and those for this phone. */
  waves(phone) {
    return this.#all('SELECT id, sent, body FROM waves WHERE id NOT IN (SELECT wave FROM routes) OR id IN (SELECT wave FROM routes WHERE phone = ?) ORDER BY n DESC', phone);
  }

  /** That phone has shown this greeting: the TV will say so, unless a newer one is on its way. */
  seen(id, phone) {
    const { rowsWritten } = this.sql.exec('UPDATE devices SET seen = ? WHERE id = ? AND seen IS NULL AND sent <= (SELECT sent FROM waves WHERE id = ?)', Date.now(), phone, id);
    if (rowsWritten) this.#changed();
  }

  // ---------------------------------------------------------------- the phones to wake up

  async #key() {
    const kept = this.#fact('push');
    if (kept) return JSON.parse(kept);
    const key = await newKey();
    if (!this.#fact('push')) this.#learn('push', JSON.stringify(key));
    return JSON.parse(this.#fact('push'));
  }

  async pushKey() { return (await this.#key()).open; }

  /** {@code name} is sealed; without one the phone only rings for everybody. */
  remember(id, endpoint, name) {
    if (!pushable(endpoint, this.env.TEST_PUSH)) return false;
    const [known] = this.#all('SELECT endpoint, name FROM devices WHERE id = ?', id);
    this.sql.exec('DELETE FROM devices WHERE endpoint = ? AND id <> ?', endpoint, id);
    this.sql.exec('INSERT INTO devices (id, endpoint, name, added) VALUES (?1, ?2, ?3, ?4) ON CONFLICT (id) DO UPDATE SET endpoint = ?2, name = ?3, added = ?4', id, endpoint, name, Date.now());
    this.sql.exec('DELETE FROM devices WHERE id NOT IN (SELECT id FROM devices ORDER BY added DESC LIMIT ?)', PHONES);
    if (known?.endpoint !== endpoint || known.name !== name) this.#changed();
    return true;
  }

  forget(endpoint) {
    if (this.sql.exec('DELETE FROM devices WHERE endpoint = ?', endpoint).rowsWritten) this.#changed();
  }

  /** For the TV: who can be greeted, and who saw the last greeting sent to them. */
  phones() { return this.#all('SELECT id, name, sent, seen FROM devices ORDER BY rowid'); }

  /** The TV asks for the phones again when this number moves. */
  #changed() { 
    this.#learn('phones', Number(this.#fact('phones') ?? 0) + 1);
    this.lines.tellTv({ t: 'look' });
  }
}
