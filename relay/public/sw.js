// The page opens without network: a note can be written on a boat and leaves later.
import { greeting, open } from './letter.js';

const NAME = 'page-2', KEY = 'key'; // the second one is written by app.js
const FILES = ['./', 'style.css', 'app.js', 'home.js', 'letter.js', 'post.js', 'sheet.js', 'waves.js', 'fonts/Anybody.woff2', 'fonts/InstrumentSans.woff2', 'icon-180.png', 'manifest.webmanifest'];

self.addEventListener('install', e => e.waitUntil(caches.open(NAME).then(c => c.addAll(FILES)).then(() => self.skipWaiting())));
self.addEventListener('activate', e => e.waitUntil(caches.keys().then(all => Promise.all(all.filter(n => n !== NAME && n !== KEY).map(n => caches.delete(n)))).then(() => self.clients.claim())));
self.addEventListener('fetch', e => {
  const url = new URL(e.request.url);
  if (e.request.method !== 'GET' || url.origin !== location.origin || url.pathname.startsWith('/api/')) return;
  e.respondWith(fresh(e.request));
});

/** The network first, four seconds at most, then what was kept. */
async function fresh(request) {
  const cache = await caches.open(NAME);
  const kept = await cache.match(request, { ignoreSearch: true });
  try {
    const answer = await fetch(request, kept ? { signal: AbortSignal.timeout(4000) } : {});
    if (answer.ok) await cache.put(request, answer.clone());
    return answer;
  } catch (e) {
    if (kept) return kept;
    throw e;
  }
}

// ---------------------------------------------------------------- a greeting from the TV

/** The push itself is empty: the sealed greeting is fetched, and opened here. */
async function told() {
  const nothing = { title: 'Coucou de la maison !' };
  try {
    const key = await (await caches.open(KEY)).match('/key').then(r => r.text()), home = await open(key);
    const device = await (await caches.open(KEY)).match('/device').then(r => r?.text() ?? '');
    const [last] = await (await fetch(`/api/waves?phone=${device}`, { headers: { Authorization: `Bearer ${home.door}` }, signal: AbortSignal.timeout(10_000) })).json();
    const said = await home.wave(last.id, last.body);
    const hour = new Date(last.sent).toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
    return { title: greeting(said.by), body: `Depuis la télé, à ${hour}.`, tag: last.id };
  } catch {
    return nothing;
  }
}

self.addEventListener('push', e => e.waitUntil(told().then(async ({ title, ...more }) => {
  await self.registration.showNotification(title, { lang: 'fr', icon: 'icon-180.png', ...more });
  for (const page of await self.clients.matchAll()) page.postMessage('wave');
})));

self.addEventListener('notificationclick', e => {
  e.notification.close();
  e.waitUntil(self.clients.matchAll({ type: 'window' }).then(([page]) => page ? page.focus() : self.clients.openWindow('./')));
});
