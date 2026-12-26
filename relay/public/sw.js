// The page opens without network: a note can be written on a boat and leaves later.
import { greeting, open } from './letter.js';

const NAME = 'page-3', KEY = 'key'; // the second one is written by app.js
const FILES = [
  './', 'css/base.css', 'css/world.css', 'css/screens.css', 'app.js', 'figures.js', 'home.js', 'letter.js', 'light.js', 'live.js', 'note.js', 'post.js',
  'sheet.js', 'stage.js', 'status.js', 'waves.js', 'who.js', 'fonts/Anybody.woff2', 'fonts/InstrumentSans.woff2', 'icon-180.png', 'manifest.webmanifest',
];
const PICTURES = `
  angelcat-pawn angelrabbit-pawn baby-stand base-daughter base-father base-guest base-mother base-son cat-asleep crepe-pawn daughter-stand daughter-wave0
  daughter-wave1 father-stand father-wave0 father-wave1 frame ginger-stand grandpa-stand granny-stand greycat-stand hens-pawn home labrador-stand
  lighthouse-pawn mother-stand mother-wave0 mother-wave1 pen0 pen1 pen2 pen3 sailboat-pawn shelf sign son-stand son-wave0 son-wave1 suitcase suitcase-pawn
  tabby-pawn train-pawn turtles-pawn tuxedo-stand umbrella-pawn yorkie-stand`.trim().split(/\s+/).map(name => `img/${name}.webp`);

self.addEventListener('install', e => e.waitUntil(caches.open(NAME).then(c => c.addAll([...FILES, ...PICTURES])).then(() => self.skipWaiting())));
self.addEventListener('activate', e => e.waitUntil(caches.keys().then(all => Promise.all(all.filter(n => n !== NAME && n !== KEY).map(n => caches.delete(n)))).then(() => self.clients.claim())));
self.addEventListener('fetch', e => {
  const url = new URL(e.request.url);
  if (e.request.method !== 'GET' || url.origin !== location.origin || url.pathname.startsWith('/api/')) return;
  e.respondWith(fresh(e.request));
});

const STILL = /\/(img|fonts)\//; // these only change with NAME
/** The network first, four seconds at most, then what was kept. */
async function fresh(request) {
  const cache = await caches.open(NAME);
  const kept = await cache.match(request, { ignoreSearch: true });
  if (kept && STILL.test(request.url)) return kept;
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
