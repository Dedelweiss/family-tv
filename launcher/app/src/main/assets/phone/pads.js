// The two touch surfaces: a paddle that follows the finger, and a sheet to draw on.
'use strict';
const INKS = ['#0a211b', '#ef4a26', '#f08a2c', '#ffc765', '#3aa893', '#2e86d1', '#7a5fe0', '#fff4e0'];

function paddlePad(pad, send) {
  const bar = pad.firstElementChild;
  let axis = 'x', waiting = false, value = .5;
  const draw = () => { bar.style[axis === 'x' ? 'left' : 'top'] = axis === 'x' ? value * 100 + '%' : value * 74 + '%'; };
  const move = e => {
    const r = pad.getBoundingClientRect();
    const raw = axis === 'x' ? (e.clientX - r.left) / r.width : (e.clientY - r.top) / r.height;
    value = Math.min(1, Math.max(0, (raw - .13) / .74)); // the edges are reached before the finger leaves the glass
    draw();
    if (waiting) return;
    waiting = true;
    requestAnimationFrame(() => { waiting = false; send({ t: 'axis', v: +value.toFixed(3) }); });
  };
  pad.addEventListener('pointerdown', e => { pad.setPointerCapture(e.pointerId); move(e); });
  pad.addEventListener('pointermove', e => { if (e.buttons) move(e); });
  return a => { if (a !== axis || !pad.className) { axis = a; bar.removeAttribute('style'); } pad.className = a; draw(); };
}

function drawingPad(canvas, inks, wipe, send) {
  const c = canvas.getContext('2d'), W = canvas.width, H = canvas.height;
  let ink = 0, last = null, batch = [], fresh = false, timer = 0, round = null;
  const flush = () => {
    timer = 0;
    if (batch.length) send({ t: 'ink', c: ink, n: fresh, p: batch });
    batch = []; fresh = false;
  };
  const at = e => { const r = canvas.getBoundingClientRect(); return [(e.clientX - r.left) / r.width * W | 0, (e.clientY - r.top) / r.height * H | 0]; };
  const line = p => {
    c.strokeStyle = INKS[ink]; c.lineWidth = ink === 7 ? 44 : 12; c.lineCap = c.lineJoin = 'round';
    c.beginPath(); c.moveTo(...(last || p)); c.lineTo(...p); c.stroke();
    last = p; batch.push(...p);
    timer ||= setTimeout(flush, 40);
  };
  canvas.addEventListener('pointerdown', e => { canvas.setPointerCapture(e.pointerId); flush(); last = null; fresh = true; line(at(e)); });
  canvas.addEventListener('pointermove', e => { if (e.buttons && last) for (const q of e.getCoalescedEvents?.() || [e]) line(at(q)); });
  canvas.addEventListener('pointerup', () => { flush(); last = null; });
  INKS.forEach((color, i) => {
    const b = document.createElement('button');
    b.type = 'button'; b.style.background = color; b.setAttribute('aria-label', i === 7 ? 'Gomme' : 'Couleur ' + (i + 1));
    b.onclick = () => { ink = i; [...inks.children].forEach((x, k) => x.setAttribute('aria-pressed', k === i)); };
    inks.append(b);
  });
  inks.children[0].click();
  const clear = () => c.clearRect(0, 0, W, H);
  wipe.onclick = () => { flush(); clear(); send({ t: 'wipe' }); };
  return id => { if (id !== round) { round = id; clear(); inks.children[0].click(); } };
}
