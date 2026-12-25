// Où est-ce ? on the phone: a map to move, bring nearer and touch. Everything is in Web Mercator, from 0 to 1 across the world.
'use strict';
const geo = (() => {
  const box = document.querySelector('#geo'), chart = box.querySelector('.chart'), canvas = box.querySelector('canvas'), more = box.querySelector('.more'), clock = box.querySelector('.clock');
  const c = canvas.getContext('2d', { alpha: false });
  const HOME = { WORLD: [-130, 72, 160, -50], FRANCE: [-5.6, 51.4, 9.8, 41.2], ASIA: [48, 58, 146, -11], TRIP: [92, 44, 134, -1] }; // west, north, east, south
  const DETAIL = 1600, NEAREST = 90000; // pixels across the world: from there the fine coasts; the closest one can go
  const east = lon => (lon + 180) / 360, south = lat => (1 - Math.asinh(Math.tan(Math.max(-85, Math.min(85, lat)) * Math.PI / 180)) / Math.PI) / 2;
  const lonOf = x => (x - Math.floor(x)) * 360 - 180, latOf = y => Math.atan(Math.sinh(Math.PI * (1 - 2 * y))) * 180 / Math.PI;
  let map = null, ground = null, failed = false, now = null, send = null, mine = null, asked = -1, target = false;
  let W = 0, H = 0, x = .5, y = .4, k = 400; // the centre, and pixels across the world
  let due = false, glide = 0;
  let outside = false; // in the street rather than on the map

  // ---------------------------------------------------------------- the map, fetched once
  function load() {
    failed = false;
    ground ||= Object.assign(new Image(), { src: '/geo/ground.webp', onload: draw });
    fetch('/geo/map.json').then(r => { if (!r.ok) throw r; return r.json(); }).then(m => {
      const lines = all => all.map(a => {
        const p = new Float64Array(a.length), b = [2, 2, -1, -1];
        for (let i = 0, px = 0, py = 0; i < a.length; i += 2) {
          p[i] = (px += a[i]) / m.unit; p[i + 1] = (py += a[i + 1]) / m.unit;
          b[0] = Math.min(b[0], p[i]); b[1] = Math.min(b[1], p[i + 1]); b[2] = Math.max(b[2], p[i]); b[3] = Math.max(b[3], p[i + 1]);
        }
        return { p, b };
      });
      const names = all => all.map(([text, nx, ny, rank]) => ({ text, x: nx / m.unit, y: ny / m.unit, rank, wide: 0 }));
      map = { far: { land: lines(m.far.land), borders: lines(m.far.borders) }, near: { land: lines(m.near.land), borders: lines(m.near.borders) }, departments: lines(m.departments), countries: names(m.countries), cities: names(m.cities) };
      draw();
    }).catch(() => { failed = true; draw(); });
  }

  // ---------------------------------------------------------------- drawing
  const draw = () => { if (!due) { due = true; requestAnimationFrame(paint); } };

  // Only what is on the screen, and no point closer than a pixel to the last one
  function trace(list, close) {
    c.beginPath();
    for (let turn = Math.floor(x - W / 2 / k); turn <= Math.floor(x + W / 2 / k); turn++) {
      const dx = W / 2 + (turn - x) * k, dy = H / 2 - y * k;
      for (const { p, b } of list) {
        if (b[0] * k + dx > W + 9 || b[2] * k + dx < -9 || b[1] * k + dy > H + 9 || b[3] * k + dy < -9) continue;
        let lx = 0, ly = 0;
        for (let i = 0; i < p.length; i += 2) {
          const px = p[i] * k + dx, py = p[i + 1] * k + dy;
          if (!i) c.moveTo(px, py);
          else if (Math.abs(px - lx) + Math.abs(py - ly) < 1 && i + 2 < p.length) continue;
          else c.lineTo(px, py);
          lx = px; ly = py;
        }
        if (close) c.closePath();
      }
    }
  }
  const across = px => { const d = px - x; return W / 2 + (d - Math.round(d)) * k; };

  function paint() {
    due = false;
    if (box.hidden || !W) return;
    const dpr = Math.min(2, devicePixelRatio || 1);
    c.setTransform(dpr, 0, 0, dpr, 0, 0);
    c.fillStyle = '#1b5f66';
    c.fillRect(0, 0, W, H);
    if (!map) {
      c.fillStyle = '#ffe9c4'; c.font = '600 18px Instrument'; c.textAlign = 'center';
      c.fillText(failed ? 'La carte n’est pas arrivée. Touchez pour réessayer.' : 'La carte arrive…', W / 2, H / 2, W - 24);
      return;
    }
    const near = k > DETAIL, level = near ? map.near : map.far;
    trace(level.land, true);
    c.save();
    c.translate(1.5, 3.5); c.fillStyle = '#0c343b'; c.fill('evenodd');
    c.restore();
    c.fillStyle = '#7fae5c';
    if (ground.complete && ground.naturalWidth) {
      const colours = c.createPattern(ground, 'repeat'), s = k / ground.naturalWidth;
      colours.setTransform(new DOMMatrix([s, 0, 0, s, W / 2 - x * k, H / 2 - y * k]));
      c.fillStyle = colours;
    }
    c.fill('evenodd');
    if (k > 7000) { trace(map.departments); c.strokeStyle = 'rgb(20 58 44 / .34)'; c.lineWidth = 1; c.stroke(); }
    trace(level.borders);
    c.strokeStyle = 'rgb(20 58 44 / .75)'; c.lineWidth = near ? 1.8 : 1.1; c.stroke();
    names();
    if (now.target) flag();
    for (const m of now.mates || []) mate(m);
    if (mine) pawn();
  }

  // The most important first; a name that would touch another waits until one comes nearer
  function names() {
    const used = [], zoom = Math.log2(k / 390);
    const put = (n, size, dot) => {
      const px = across(n.x), py = H / 2 + (n.y - y) * k;
      if (px < -30 || px > W + 30 || py < 0 || py > H) return;
      n.wide ||= c.measureText(n.text).width;
      const b = dot ? [px - 5, py - size * .7, px + 10 + n.wide, py + size * .6] : [px - n.wide / 2 - 3, py - size, px + n.wide / 2 + 3, py + 5];
      if (used.some(u => b[0] < u[2] && b[2] > u[0] && b[1] < u[3] && b[3] > u[1])) return;
      used.push(b);
      if (!dot) { c.strokeText(n.text, px, py); c.fillText(n.text, px, py); return; }
      c.beginPath(); c.arc(px, py, 3, 0, 7); c.fill();
      c.strokeText(n.text, px + 7, py + size * .35); c.fillText(n.text, px + 7, py + size * .35);
    };
    c.lineJoin = 'round';
    c.font = '850 15px Anybody'; c.textAlign = 'center'; c.fillStyle = '#fff4e0'; c.strokeStyle = 'rgb(10 33 27 / .7)'; c.lineWidth = 3;
    for (const n of map.countries) if (n.rank <= 2.4 + zoom * 1.5) put(n, 15, false);
    c.font = '600 13px Instrument'; c.textAlign = 'left'; c.fillStyle = '#0a211b'; c.strokeStyle = 'rgb(255 244 224 / .8)'; c.lineWidth = 2.5;
    for (const n of map.cities) if (n.rank <= zoom * 1.45 - 2.4) put(n, 13, true);
  }

  const figure = new Image();
  figure.onload = draw;
  function pawn() {
    const src = document.querySelector('#pawn').src, px = across(east(mine[1])), py = H / 2 + (south(mine[0]) - y) * k;
    if (figure.src !== src) figure.src = src;
    if (now.target) {
      c.strokeStyle = '#ef4a26'; c.lineWidth = 3; c.setLineDash([9, 7]);
      c.beginPath(); c.moveTo(px, py); c.lineTo(across(east(now.target[1])), H / 2 + (south(now.target[0]) - y) * k); c.stroke();
      c.setLineDash([]);
    }
    c.fillStyle = 'rgb(10 33 27 / .45)';
    c.beginPath(); c.ellipse(px + 2, py, 19, 7, 0, 0, 7); c.fill();
    c.fillStyle = '#ef4a26';
    c.beginPath(); c.arc(px, py, 4, 0, 7); c.fill(); // the very spot
    if (figure.complete && figure.naturalWidth) c.drawImage(figure, px - 32, py - 63, 64, 64);
  }
  // Where the others of the team have put theirs: smaller, and without the exact point
  const figures = {};
  function mate([lat, lon, name]) {
    const i = figures[name] ||= Object.assign(new Image(), { onload: draw, src: `/pieces/${name}.webp` });
    if (i.complete && i.naturalWidth) c.drawImage(i, across(east(lon)) - 22, H / 2 + (south(lat) - y) * k - 43, 44, 44);
  }
  const banner = Object.assign(new Image(), { onload: draw });
  function flag() {
    if (!banner.src) banner.src = '/pieces/flag.webp';
    const px = across(east(now.target[1])), py = H / 2 + (south(now.target[0]) - y) * k;
    c.fillStyle = 'rgb(10 33 27 / .45)';
    c.beginPath(); c.ellipse(px + 2, py, 17, 6, 0, 0, 7); c.fill();
    if (banner.complete && banner.naturalWidth) c.drawImage(banner, px - 27, py - 77, 80, 80);
  }

  // ---------------------------------------------------------------- where one looks
  function keep() {
    k = Math.max(Math.max(W * .92, H), Math.min(NEAREST, k)); // never less than the whole world, never nothing above it
    y = Math.max(H / 2 / k, Math.min(1 - H / 2 / k, y));
    x -= Math.floor(x);
    draw();
  }
  function see(w, n, e, s, margin) {
    const left = east(w), top = south(n), wide = Math.max(.0008, east(e) - left), tall = Math.max(.0008, south(s) - top);
    k = Math.min(W * margin / wide, H * margin / tall); x = left + wide / 2; y = top + tall / 2;
    keep();
  }
  function zoom(by, px = W / 2, py = H / 2) { // the place under the finger stays there
    const wx = x + (px - W / 2) / k, wy = y + (py - H / 2) / k;
    k = Math.max(Math.max(W * .92, H), Math.min(NEAREST, k * by));
    x = wx - (px - W / 2) / k; y = wy - (py - H / 2) / k;
    keep();
  }
  function smooth(by, px, py) {
    cancelAnimationFrame(glide);
    if (matchMedia('(prefers-reduced-motion: reduce)').matches) return zoom(by, px, py);
    let left = 1, last = performance.now();
    const step = t => {
      const part = Math.min(left, (t - last) / 220); last = t; left -= part;
      zoom(by ** part, px, py);
      if (left > .001) glide = requestAnimationFrame(step);
    };
    glide = requestAnimationFrame(step);
  }
  function measure() {
    const r = chart.getBoundingClientRect(), dpr = Math.min(2, devicePixelRatio || 1);
    if (!r.width || r.width === W && r.height === H) return false;
    const first = !W;
    W = r.width; H = r.height;
    canvas.width = W * dpr; canvas.height = H * dpr;
    if (!first) keep();
    return first;
  }
  new ResizeObserver(() => { if (now && !box.hidden && measure()) look(); }).observe(chart);

  // ---------------------------------------------------------------- fingers and keys
  const fingers = new Map();
  let moved = 0, since = 0, spread = 0;
  const at = e => { const r = canvas.getBoundingClientRect(); return [e.clientX - r.left, e.clientY - r.top]; };
  const middle = () => { const f = [...fingers.values()]; return [f.reduce((s, p) => s + p[0], 0) / f.length, f.reduce((s, p) => s + p[1], 0) / f.length]; };
  const gap = () => { const [a, b] = fingers.values(); return b ? Math.hypot(a[0] - b[0], a[1] - b[1]) : 0; };
  canvas.addEventListener('pointerdown', e => {
    cancelAnimationFrame(glide);
    canvas.setPointerCapture(e.pointerId);
    if (!fingers.size) { moved = 0; since = e.timeStamp; }
    fingers.set(e.pointerId, at(e));
    if (fingers.size > 1) moved = 99; // a pinch never places the pawn
    spread = gap();
  });
  canvas.addEventListener('pointermove', e => {
    if (!fingers.has(e.pointerId)) return;
    const before = middle();
    fingers.set(e.pointerId, at(e));
    const after = middle(), wide = gap();
    moved += Math.hypot(after[0] - before[0], after[1] - before[1]);
    if (moved < 7) return; // a finger is never quite still
    x -= (after[0] - before[0]) / k; y -= (after[1] - before[1]) / k;
    if (spread > 20 && wide > 20) zoom(wide / spread, ...after); else keep();
    spread = wide;
  });
  const lift = e => {
    if (!fingers.has(e.pointerId)) return;
    const p = fingers.get(e.pointerId);
    fingers.delete(e.pointerId);
    spread = gap();
    if (e.type === 'pointerup' && moved < 7 && e.timeStamp - since < 600) put(...p);
  };
  canvas.addEventListener('pointerup', lift);
  canvas.addEventListener('pointercancel', lift);
  canvas.addEventListener('wheel', e => { e.preventDefault(); zoom(Math.exp(-e.deltaY / 400), ...at(e)); }, { passive: false });
  canvas.addEventListener('keydown', e => {
    const way = { ArrowLeft: [-1, 0], ArrowRight: [1, 0], ArrowUp: [0, -1], ArrowDown: [0, 1] }[e.key];
    if (way) { x += way[0] * 40 / k; y += way[1] * 40 / k; keep(); }
    else if (e.key === '+' || e.key === '=') zoom(1.4);
    else if (e.key === '-') zoom(1 / 1.4);
    else if (e.key === 'Enter') put(W / 2, H / 2);
    else return;
    e.preventDefault();
  });
  const [closer, away] = box.querySelectorAll('.zoom button');
  closer.onclick = () => smooth(2.2, W / 2, H / 2);
  away.onclick = () => smooth(1 / 2.2, W / 2, H / 2);

  // ---------------------------------------------------------------- the answer
  function put(px, py) {
    if (failed) return load();
    if (!map || now.target) return;
    mine = [+latOf(y + (py - H / 2) / k).toFixed(4), +lonOf(x + (px - W / 2) / k).toFixed(4)];
    tell(false); // counts if the time runs out before the button
    draw(); buttons();
  }
  const tell = sure => send({ t: 'spot', id: now.id, lat: mine[0], lon: mine[1], sure });
  const button = (text, act, kind, off) => { const b = document.createElement('button'); b.type = 'button'; b.textContent = text; b.onclick = act; b.className = kind || ''; b.disabled = !!off; return b; };
  let drawn = '';
  function side(street) {
    outside = street;
    box.classList.toggle('outside', outside);
    buttons();
    if (!outside) canvas.focus({ preventScroll: true });
  }
  box.querySelector('.home').onclick = () => street.home();
  function buttons() {
    const state = JSON.stringify([outside, now.id, now.sure, now.pass, now.passes, now.next, !!now.target, !!mine]);
    if (state === drawn) return; // a button must not be replaced under the finger
    drawn = state;
    if (now.target) { more.replaceChildren(...(now.next ? [button(now.nextText, e => { e.target.disabled = true; send({ t: 'pick', id: now.next, i: 0 }); }, 'main')] : [])); return; }
    const skip = button(now.pass ? 'Passer : demandé' : now.passes ? `Passer (${now.passes})` : 'Passer', () => send({ t: 'pass', id: now.id }), 'pass');
    skip.setAttribute('aria-label', now.street ? 'Demander un autre lieu' : 'Demander une autre photo'); skip.setAttribute('aria-pressed', !!now.pass);
    if (outside) return more.replaceChildren(button(mine ? 'Revoir la carte' : 'Ouvrir la carte', () => side(false), 'main'), skip);
    more.replaceChildren(button(now.sure ? 'C’est validé' : mine ? 'C’est ici' : 'Touchez la carte', () => tell(true), 'main', !mine || now.sure), now.street ? button('La rue', () => side(true), 'pass') : skip);
  }

  function look() {
    if (!W) return;
    if (!now.target) return see(...HOME[now.ground], 1);
    const [lat, lon] = now.target, a = mine || now.target;
    let other = a[1]; // the short way round the world
    if (other - lon > 180) other -= 360; else if (lon - other > 180) other += 360;
    see(Math.min(lon, other), Math.max(lat, a[0]), Math.max(lon, other), Math.min(lat, a[0]), .62);
    if (k > 12000) { k = 12000; keep(); }
  }

  return (v, how) => {
    send = how;
    const fresh = v.id !== asked, told = !!v.target !== target;
    clock.hidden = !v.clock || !!v.target; clock.textContent = v.clock || ''; clock.classList.toggle('hurry', !!v.hurry);
    if (v.rush && !now?.rush) navigator.vibrate?.([120, 80, 120]);
    now = v; asked = v.id; target = !!v.target;
    if (fresh) mine = v.mine || null;
    if (v.mine && (fresh || v.target)) mine = v.mine;
    if (!map && !failed && !ground) load();
    box.classList.toggle('walk', !!v.street);
    if (fresh || told || !v.street) side(!!v.street && !target);
    buttons();
    const first = measure();
    if (fresh || told || first) look();
    draw();
  };
})();
