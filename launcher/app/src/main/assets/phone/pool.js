// Billard on the phone: aim with the finger, correct with the wheel, choose the force, shoot. The TV plays the shot.
'use strict';
const pool = (() => {
  const box = document.querySelector('#pool'), cloth = box.querySelector('.cloth'), pen = cloth.getContext('2d'), wheel = box.querySelector('.fine'), marks = wheel.querySelector('i');
  const force = box.querySelector('#force'), said = box.querySelector('label b'), spins = box.querySelector('.spins'), more = box.querySelector('.more');
  const COLORS = ['#fffaf0', '#f5b921', '#1f5fb8', '#d9331f', '#5a3a9a', '#ee7a22', '#1d7f50', '#8e2230', '#17171b'], R = 34, K = 5, EDGE = 50;
  const HOLES = [[-22, -22], [1000, -30], [2022, -22], [-22, 1022], [1000, 1030], [2022, 1022]];
  let now = null, send = null, aim = 0, touched = 0, sentAt = 0, white = null, dirty = 0;
  const tell = (t, more) => send({ t, id: now.id, ...more });
  const often = act => { clearTimeout(dirty); const left = 60 - (Date.now() - sentAt); if (left <= 0) { sentAt = Date.now(); act(); } else dirty = setTimeout(() => { sentAt = Date.now(); act(); }, left); };
  const button = (text, act, main) => { const b = document.createElement('button'); b.type = 'button'; b.textContent = text; b.onclick = act; b.className = main ? 'main' : ''; return b; };
  ['Au centre', 'Coulé', 'Rétro'].forEach((text, n) => spins.append(button(text, () => { now.spin = n; tell('spin', { n }); draw(); })));

  // How far the white ball goes that way, and the ball it meets.
  function cast() {
    const dx = Math.cos(aim), dy = Math.sin(aim), [x, y] = white;
    let far = Infinity, hit = null;
    if (dx) far = Math.min(far, ((dx > 0 ? 2000 - R : R) - x) / dx);
    if (dy) far = Math.min(far, ((dy > 0 ? 1000 - R : R) - y) / dy);
    for (const [n, bx, by] of now.balls) {
      if (!n) continue;
      const px = bx - x, py = by - y, along = px * dx + py * dy, aside = px * dy - py * dx, room = 4 * R * R - aside * aside;
      if (along <= 0 || room <= 0 || along - Math.sqrt(room) >= far) continue;
      far = along - Math.sqrt(room); hit = [bx, by];
    }
    return [x + dx * Math.max(0, far), y + dy * Math.max(0, far), hit];
  }
  const dot = (x, y, r, color) => { pen.fillStyle = color; pen.beginPath(); pen.arc(x, y, r, 0, 7); pen.fill(); };
  function ball(n, x, y) {
    dot(x + 6, y + 9, R, 'rgb(0 0 0 / .3)');
    dot(x, y, R, n > 8 ? COLORS[0] : COLORS[n]);
    if (n > 8) { pen.save(); pen.beginPath(); pen.arc(x, y, R, 0, 7); pen.clip(); pen.fillStyle = COLORS[n - 8]; pen.fillRect(x - R, y - R * .56, 2 * R, R * 1.12); pen.restore(); }
    if (n) {
      dot(x, y, R * .5, COLORS[0]);
      pen.fillStyle = '#17171b'; pen.font = '800 28px Instrument'; pen.textAlign = 'center'; pen.fillText(n, x, y + 10);
    }
  }
  // While the balls roll, the TV tells where they are ten times a second: the phone slides them from one to the next.
  let old = new Map(), since = 0, gap = 110, frame = 0;
  function glide() {
    const t = Math.min(1, (performance.now() - since) / gap);
    return now.balls.map(([n, x, y]) => { const o = old.get(n) || [x, y]; return [n, o[0] + (x - o[0]) * t, o[1] + (y - o[1]) * t]; });
  }
  function roll() {
    frame = 0;
    if (!now || now.stage !== 'watch' || box.hidden) return;
    draw();
    if (performance.now() - since < gap) frame = requestAnimationFrame(roll);
  }
  function heard(v) {
    const time = performance.now();
    if (now && v.stage === 'watch') {
      old = new Map((now.stage === 'watch' ? glide() : now.balls).map(([n, x, y]) => [n, [x, y]]));
      gap = Math.max(70, Math.min(260, now.stage === 'watch' ? (time - since) * 1.1 : 110));
    }
    since = time;
  }
  function draw() {
    pen.setTransform(1, 0, 0, 1, 0, 0);
    pen.fillStyle = '#6e3a24'; pen.fillRect(0, 0, 1100, 600);
    pen.setTransform(1 / 2, 0, 0, 1 / 2, EDGE, EDGE);
    pen.fillStyle = '#1c6f9e'; pen.fillRect(-20, -20, 2040, 1040);
    HOLES.forEach(([x, y]) => dot(x, y, 58, '#0b1512'));
    if (now.stage === 'aim' && now.help) {
      const [x, y, hit] = cast();
      pen.strokeStyle = '#ffe9c4'; pen.lineWidth = 7; pen.setLineDash([22, 16]);
      pen.beginPath(); pen.moveTo(...white); pen.lineTo(x, y); pen.stroke(); pen.setLineDash([]);
      pen.beginPath(); pen.arc(x, y, R, 0, 7); pen.stroke();
      if (hit && now.help > 1) { pen.strokeStyle = '#ffc765'; const l = Math.hypot(hit[0] - x, hit[1] - y); pen.beginPath(); pen.moveTo(...hit); pen.lineTo(hit[0] + (hit[0] - x) / l * 260, hit[1] + (hit[1] - y) / l * 260); pen.stroke(); }
    } else if (now.stage === 'aim') { pen.strokeStyle = '#ffe9c4'; pen.lineWidth = 7; pen.beginPath(); pen.moveTo(...white); pen.lineTo(white[0] + Math.cos(aim) * 260, white[1] + Math.sin(aim) * 260); pen.stroke(); }
    const still = now.stage !== 'watch';
    for (const [n, x, y] of still ? now.balls : glide()) if (n || !still) ball(n, x, y);
    if (now.stage === 'place') { pen.strokeStyle = '#ffc765'; pen.lineWidth = 9; pen.beginPath(); pen.arc(...white, R + 18, 0, 7); pen.stroke(); }
    if (white && still) ball(0, ...white);
    marks.style.transform = `translateX(${(aim * 900 % 20 + 20) % 20}px)`;
    wheel.setAttribute('aria-valuenow', Math.round(aim * 180 / Math.PI));
    said.textContent = force.value;
    [...spins.children].forEach((b, i) => b.setAttribute('aria-pressed', i === now.spin));
  }

  function turn(to) { aim = to; touched = Date.now(); often(() => tell('aim', { a: aim })); draw(); }
  const at = e => { const r = cloth.getBoundingClientRect(); return [((e.clientX - r.left) / r.width * 1100 - EDGE) * 2, ((e.clientY - r.top) / r.height * 600 - EDGE) * 2]; };
  const free = (x, y) => x >= R && y >= R && x <= 2000 - R && y <= 1000 - R && now.balls.every(([n, bx, by]) => !n || Math.hypot(bx - x, by - y) > 2 * R + 1);
  function finger(e) {
    if (!now || now.stage === 'watch' || !white) return;
    const [x, y] = at(e);
    if (now.stage === 'aim') { if (Math.hypot(x - white[0], y - white[1]) > R) turn(Math.atan2(y - white[1], x - white[0])); return; }
    const p = [Math.max(R, Math.min(2000 - R, x)), Math.max(R, Math.min(1000 - R, y))];
    if (!free(...p)) return;
    white = p; touched = Date.now();
    often(() => tell('place', { x: white[0] / 10, y: white[1] / 10 }));
    draw();
  }
  cloth.onpointerdown = e => { cloth.setPointerCapture(e.pointerId); finger(e); };
  cloth.onpointermove = e => { if (cloth.hasPointerCapture(e.pointerId)) finger(e); };
  let last = 0;
  wheel.onpointerdown = e => { wheel.setPointerCapture(e.pointerId); last = e.clientX; };
  wheel.onpointermove = e => { if (!wheel.hasPointerCapture(e.pointerId)) return; turn(aim + (e.clientX - last) / 900); last = e.clientX; };
  wheel.onkeydown = e => { if (e.key === 'ArrowLeft') turn(aim - .004); if (e.key === 'ArrowRight') turn(aim + .004); };
  force.oninput = () => { touched = Date.now(); often(() => tell('force', { n: +force.value })); draw(); };

  let shown = '';
  function buttons() {
    const key = now.id + now.stage + now.hand;
    if (key === shown) return; // the finger may be on them
    shown = key;
    const ask = t => () => { touched = 0; clearTimeout(dirty); tell(t); };
    more.replaceChildren(...now.stage === 'aim' ? [
      button('Tirer', () => { clearTimeout(dirty); tell('force', { n: +force.value }); tell('shoot', { a: aim }); }, true), button('Viser la bille suivante', ask('next')),
      ...now.hand ? [button('Replacer la blanche', ask('lift'))] : []]
      : now.stage === 'place' ? [button('La poser ici', () => { clearTimeout(dirty); tell('place', { x: white[0] / 10, y: white[1] / 10 }); touched = 0; tell('put'); }, true)] : []);
  }
  return (v, how) => {
    send = how;
    heard(v);
    const fresh = !now || v.id !== now.id || v.stage !== now.stage;
    now = v;
    if (fresh || Date.now() - touched > 900) { // the finger knows better than an answer already on its way
      aim = v.aim; force.value = v.force;
      white = v.balls[0]?.[0] === 0 ? v.balls[0].slice(1) : null;
    }
    box.classList.toggle('watch', v.stage === 'watch');
    box.classList.toggle('place', v.stage === 'place');
    buttons();
    if (v.stage !== 'watch') draw();
    else if (!frame) frame = requestAnimationFrame(roll);
  };
})();
