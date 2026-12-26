/** The hour of a place and the light its sun gives: the same idea as on the TV. */
export const HOME = { zone: 'Europe/Paris', lat: 47, lon: 1 }; // the middle of France is enough for a colour

/** Where the clock of a phone may say it is: a country, since a time zone knows no town. */
const COUNTRIES = {
  'Asia/Tokyo': ['au Japon', 35.7, 139.7], 'Asia/Seoul': ['en Corée', 37.5, 127], 'Asia/Shanghai': ['en Chine', 31.2, 121.5],
  'Asia/Bangkok': ['en Thaïlande', 13.8, 100.5], 'Asia/Vientiane': ['au Laos', 18, 102.6], 'Asia/Phnom_Penh': ['au Cambodge', 11.6, 104.9],
  'Asia/Ho_Chi_Minh': ['au Vietnam', 10.8, 106.7], 'Asia/Saigon': ['au Vietnam', 10.8, 106.7], 'Asia/Kuala_Lumpur': ['en Malaisie', 3.1, 101.7],
  'Asia/Singapore': ['à Singapour', 1.4, 103.8], 'Asia/Jakarta': ['en Indonésie', -6.2, 106.8], 'Asia/Manila': ['aux Philippines', 14.6, 121],
  'Asia/Taipei': ['à Taïwan', 25, 121.5], 'Asia/Hong_Kong': ['à Hong Kong', 22.3, 114.2], 'Asia/Kolkata': ['en Inde', 22, 79], 'Asia/Calcutta': ['en Inde', 22, 79],
};

/** Minutes ahead of Greenwich. */
function ahead(zone, date) {
  const p = Object.fromEntries(new Intl.DateTimeFormat('en-US', { timeZone: zone, hourCycle: 'h23', year: 'numeric', month: 'numeric', day: 'numeric', hour: 'numeric', minute: 'numeric' }).formatToParts(date).map(x => [x.type, +x.value]));
  return Math.round((Date.UTC(p.year, p.month - 1, p.day, p.hour, p.minute) - date) / 60000);
}

/** Where this phone is when its hour is not the one at home, else null. */
export function away(date, zone = Intl.DateTimeFormat().resolvedOptions().timeZone) {
  const here = ahead(zone, date);
  if (here === ahead(HOME.zone, date)) return null;
  const [name, lat, lon] = COUNTRIES[zone] ?? ['ici', 30, here / 4]; // the sun turns by one degree in four minutes
  return { zone, name, lat, lon };
}

/** Height of the sun in degrees. */
export function sun(date, { lat, lon }) {
  const rad = Math.PI / 180, days = date / 86400000 - 10957.5, g = (357.529 + .98560028 * days) * rad;
  const l = (280.459 + .98564736 * days + 1.915 * Math.sin(g) + .02 * Math.sin(2 * g)) * rad, tilt = 23.44 * rad;
  const decl = Math.asin(Math.sin(tilt) * Math.sin(l)), right = Math.atan2(Math.cos(tilt) * Math.sin(l), Math.cos(l));
  const turn = ((18.697375 + 24.065709825 * days) * 15 + lon) * rad - right;
  return Math.asin(Math.sin(lat * rad) * Math.sin(decl) + Math.cos(lat * rad) * Math.cos(decl) * Math.cos(turn)) / rad;
}

// height of the sun: top of the sky, horizon, far ground, near ground
const LIGHTS = [
  [-12, '#04141a', '#0f3a3a', '#123a30', '#0a211b'],
  [-4, '#123f46', '#c9553a', '#28503a', '#0d2a22'],
  [3, '#2c8a86', '#f4a259', '#8f9a4e', '#1f5c41'],
  [18, '#2ba59a', '#f1ecc0', '#cdc866', '#2c7a52'],
];
const mix = (a, b, t) => '#' + [1, 3, 5].map(i => Math.round(parseInt(a.slice(i, i + 2), 16) * (1 - t) + parseInt(b.slice(i, i + 2), 16) * t).toString(16).padStart(2, '0')).join('');

export function light(date, place) {
  const height = sun(date, place);
  let i = 0;
  while (i < LIGHTS.length - 2 && height > LIGHTS[i + 1][0]) i++;
  const [a, b] = [LIGHTS[i], LIGHTS[i + 1]], t = Math.max(0, Math.min(1, (height - a[0]) / (b[0] - a[0])));
  return { sky: mix(a[1], b[1], t), horizon: mix(a[2], b[2], t), far: mix(a[3], b[3], t), near: mix(a[4], b[4], t), day: height > 0 };
}

export const hour = (date, { zone }) => new Intl.DateTimeFormat('fr-FR', { timeZone: zone, hour: '2-digit', minute: '2-digit' }).format(date);
export const day = (date, { zone }) => new Intl.DateTimeFormat('fr-FR', { timeZone: zone, weekday: 'long', day: 'numeric', month: 'long' }).format(date);

/** "à 18:04", "hier à 18:04", "le 3 mars à 18:04", in the time of this phone. */
export function moment(ms, now = Date.now()) {
  const d = new Date(ms), at = 'à ' + d.toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
  const midnight = new Date(now).setHours(0, 0, 0, 0);
  if (ms >= midnight) return at;
  if (ms >= midnight - 86400000) return 'hier ' + at;
  return `le ${d.toLocaleDateString('fr-FR', { day: 'numeric', month: 'long' })} ${at}`;
}
