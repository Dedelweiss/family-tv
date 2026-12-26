/**
 * The key in the link opens everything: from it come the pass shown to the relay and the key that
 * seals the notes. The relay only ever sees the first one. RelayLetter.java does the same on the TV.
 */
const bytes = s => new TextEncoder().encode(s);
const b64 = b => btoa(String.fromCharCode(...new Uint8Array(b))).replaceAll('+', '-').replaceAll('/', '_').replaceAll('=', '');
const unb64 = s => Uint8Array.from(atob(s.replaceAll('-', '+').replaceAll('_', '/')), c => c.charCodeAt(0));

/** The 43 characters of a key, from a link, a pasted text or nothing. */
export const keyIn = text => /(?:^|#k=)([A-Za-z0-9_-]{43})$/.exec((text ?? '').trim())?.[1] ?? null;
export const newId = () => b64(crypto.getRandomValues(new Uint8Array(16)));

/** "Coucou d’Ana !", or of the whole family. */
export const greeting = by => !by ? 'Coucou de toute la famille !' : /^[aeiouyhàâéèêëîïôûœ]/i.test(by) ? `Coucou d’${by} !` : `Coucou de ${by} !`;

async function opened(key, mark, sealed) {
  try {
    const all = unb64(sealed), plain = await crypto.subtle.decrypt({ name: 'AES-GCM', iv: all.subarray(0, 12), additionalData: bytes(mark) }, key, all.subarray(12));
    return JSON.parse(new TextDecoder().decode(plain));
  } catch {
    return null;
  }
}

export async function open(key) {
  const root = await crypto.subtle.importKey('raw', unb64(key), { name: 'HMAC', hash: 'SHA-256' }, false, ['sign']);
  const from = name => crypto.subtle.sign('HMAC', root, bytes(name));
  const seal = await crypto.subtle.importKey('raw', await from('seal'), 'AES-GCM', false, ['encrypt', 'decrypt']);
  return {
    door: b64(await from('door')),
    /** Twelve random bytes, then the sealed note; it only opens under the same id. */
    async seal(id, note, iv = crypto.getRandomValues(new Uint8Array(12))) {
      const shut = await crypto.subtle.encrypt({ name: 'AES-GCM', iv, additionalData: bytes(id) }, seal, bytes(JSON.stringify(note)));
      const all = new Uint8Array(12 + shut.byteLength);
      all.set(iv);
      all.set(new Uint8Array(shut), 12);
      return all;
    },
    /** The name of a phone, in base64: only the TV reads it. */
    async name(id, name) { return b64(await this.seal('phone:' + id, { name })); },
    /** A greeting of the TV, in base64; null when it was not sealed with this key, under this id. */
    wave: (id, sealed) => opened(seal, 'wave:' + id, sealed),
    /** The people of the house, as the TV says them; null as well. */
    house: (id, sealed) => opened(seal, 'house:' + id, sealed),
  };
}
