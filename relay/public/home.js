/** The hour at home, and the light its sun gives to the scene: the same idea as on the TV. */
const ZONE = 'Europe/Paris', LATITUDE = 47, LONGITUDE = 1; // the middle of France is enough for a colour
const hour = new Intl.DateTimeFormat('fr-FR', { timeZone: ZONE, hour: '2-digit', minute: '2-digit' });
const day = new Intl.DateTimeFormat('fr-FR', { timeZone: ZONE, weekday: 'long', day: 'numeric', month: 'long' });

/** Height of the sun in degrees. */
export function sun(date) {
  const rad = Math.PI / 180, days = date / 86400000 - 10957.5, g = (357.529 + .98560028 * days) * rad;
  const l = (280.459 + .98564736 * days + 1.915 * Math.sin(g) + .02 * Math.sin(2 * g)) * rad, tilt = 23.44 * rad;
  const decl = Math.asin(Math.sin(tilt) * Math.sin(l)), right = Math.atan2(Math.cos(tilt) * Math.sin(l), Math.cos(l));
  const turn = ((18.697375 + 24.065709825 * days) * 15 + LONGITUDE) * rad - right;
  return Math.asin(Math.sin(LATITUDE * rad) * Math.sin(decl) + Math.cos(LATITUDE * rad) * Math.cos(decl) * Math.cos(turn)) / rad;
}

// height of the sun: top of the sky, horizon, far ground, near ground
const LIGHTS = [
  [-12, '#04141a', '#0f3a3a', '#123a30', '#0a211b'],
  [-4, '#123f46', '#c9553a', '#28503a', '#0d2a22'],
  [3, '#2c8a86', '#f4a259', '#8f9a4e', '#1f5c41'],
  [18, '#2ba59a', '#f1ecc0', '#cdc866', '#2c7a52'],
];
const mix = (a, b, t) => '#' + [1, 3, 5].map(i => Math.round(parseInt(a.slice(i, i + 2), 16) * (1 - t) + parseInt(b.slice(i, i + 2), 16) * t).toString(16).padStart(2, '0')).join('');

export function light(height) {
  let i = 0;
  while (i < LIGHTS.length - 2 && height > LIGHTS[i + 1][0]) i++;
  const [a, b] = [LIGHTS[i], LIGHTS[i + 1]], t = Math.max(0, Math.min(1, (height - a[0]) / (b[0] - a[0])));
  return { sky: mix(a[1], b[1], t), horizon: mix(a[2], b[2], t), far: mix(a[3], b[3], t), near: mix(a[4], b[4], t), day: height > 6 };
}

export function show(scene, clock, date) {
  const now = new Date(), l = light(sun(now));
  for (const name of ['sky', 'horizon', 'far', 'near']) scene.style.setProperty('--' + name, l[name]);
  scene.classList.toggle('day', l.day);
  clock.textContent = hour.format(now);
  date.textContent = `À la maison, ${day.format(now)}`;
}

/** "à 18:04", "hier à 18:04", "le 3 mars à 18:04", in the time of this phone. */
export function moment(ms) {
  const d = new Date(ms), here = { hour: '2-digit', minute: '2-digit' }, at = 'à ' + d.toLocaleTimeString('fr-FR', here);
  const midnight = new Date().setHours(0, 0, 0, 0);
  if (ms >= midnight) return at;
  if (ms >= midnight - 86400000) return 'hier ' + at;
  return `le ${d.toLocaleDateString('fr-FR', { day: 'numeric', month: 'long' })} ${at}`;
}
