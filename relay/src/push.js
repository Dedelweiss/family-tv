/**
 * Wakes the phones up. The push is empty: the page then fetches the sealed greeting itself, so
 * neither Apple nor the relay learns who sent it. Signed as RFC 8292 (VAPID) asks.
 */
const HOSTS = /^(web\.push\.apple\.com|fcm\.googleapis\.com|updates\.push\.services\.mozilla\.com|[a-z0-9-]+\.notify\.windows\.com)$/;
const HALF_DAY = 43200;

const b64 = b => btoa(String.fromCharCode(...new Uint8Array(b))).replaceAll('+', '-').replaceAll('/', '_').replaceAll('=', '');
const text = value => b64(new TextEncoder().encode(JSON.stringify(value)));

/** Only the push services of the browsers: the relay never calls anything else. */
export function pushable(endpoint, also) {
  try {
    const url = new URL(endpoint);
    return endpoint.length < 1000 && (url.protocol === 'https:' && !url.port && HOSTS.test(url.hostname) || Boolean(also) && url.origin === also);
  } catch {
    return false;
  }
}

export async function newKey() {
  const pair = await crypto.subtle.generateKey({ name: 'ECDSA', namedCurve: 'P-256' }, true, ['sign', 'verify']);
  return { secret: await crypto.subtle.exportKey('jwk', pair.privateKey), open: b64(await crypto.subtle.exportKey('raw', pair.publicKey)) };
}

export class Pusher {
  constructor(key, site) {
    this.key = key;
    this.site = site;
    this.passes = new Map(); // by push service: Apple asks not to sign more than once an hour
  }

  async #pass(origin) {
    const now = Math.floor(Date.now() / 1000), known = this.passes.get(origin);
    if (known?.until > now + 60) return known.pass;
    const until = now + HALF_DAY, body = `${text({ typ: 'JWT', alg: 'ES256' })}.${text({ aud: origin, exp: until, sub: this.site })}`;
    const key = await crypto.subtle.importKey('jwk', this.key.secret, { name: 'ECDSA', namedCurve: 'P-256' }, false, ['sign']);
    const sign = await crypto.subtle.sign({ name: 'ECDSA', hash: 'SHA-256' }, key, new TextEncoder().encode(body));
    const pass = `vapid t=${body}.${b64(sign)}, k=${this.key.open}`;
    this.passes.set(origin, { pass, until });
    return pass;
  }

  /** 'sent', 'gone' when the phone no longer wants any, or 'failed'. */
  async wake(endpoint) {
    try {
      const answer = await fetch(endpoint, {
        method: 'POST', redirect: 'manual', signal: AbortSignal.timeout(10_000),
        headers: { Authorization: await this.#pass(new URL(endpoint).origin), TTL: '172800', Urgency: 'high' },
      });
      await answer.body?.cancel();
      if (!answer.ok) console.error('push', answer.status);
      return answer.ok ? 'sent' : answer.status === 404 || answer.status === 410 ? 'gone' : 'failed';
    } catch (e) {
      console.error('push', e.name);
      return 'failed';
    }
  }
}
