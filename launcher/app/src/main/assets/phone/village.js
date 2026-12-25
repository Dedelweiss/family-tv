// Loups-garous on the phone: a card seen only under the finger, and a table of faces to choose from.
'use strict';
const village = (() => {
  const box = document.querySelector('#village'), card = box.querySelector('.card'), cast = box.querySelector('.cast'), more = box.querySelector('.more'), shown = box.querySelector('.shown');
  const open = on => { card.classList.toggle('open', on); card.setAttribute('aria-pressed', on); };
  card.addEventListener('pointerdown', e => { e.preventDefault(); card.setPointerCapture(e.pointerId); open(true); });
  for (const end of ['pointerup', 'pointercancel', 'lostpointercapture']) card.addEventListener(end, () => open(false));
  card.addEventListener('keydown', e => { if (e.key === ' ' || e.key === 'Enter') open(true); });
  card.addEventListener('keyup', () => open(false));
  card.addEventListener('blur', () => open(false));
  card.addEventListener('contextmenu', e => e.preventDefault());
  document.addEventListener('visibilitychange', () => open(false));
  const picture = name => { const i = document.createElement('img'); i.alt = ''; i.draggable = false; i.src = `/pieces/${name}.webp`; return i; };
  const line = (tag, text) => { const e = document.createElement(tag); e.textContent = text; return e; };

  function face(c) {
    card.hidden = !c;
    if (!c) return;
    const text = JSON.stringify(c);
    if (card.dataset.is === text) return; // under the finger, it must not flicker
    card.dataset.is = text;
    card.querySelector('.front').replaceChildren(picture(c.art), line('b', c.title), line('p', c.power), ...c.facts.map(f => line('em', f)));
  }

  return (v, send) => {
    const pick = i => () => send({ t: 'pick', id: v.id, i });
    for (const name of v.load || []) picture(name);
    face(v.card);
    shown.hidden = !v.show;
    if (v.show) shown.replaceChildren(picture(v.show));
    cast.replaceChildren(...(v.cast || []).map(p => {
      const b = document.createElement('button');
      b.type = 'button';
      b.setAttribute('aria-pressed', !!p.on);
      b.append(picture(p.art), line('b', p.name));
      if (p.note) b.append(line('small', p.note));
      b.onclick = pick(p.i);
      return b;
    }));
    more.replaceChildren(...(v.buttons || []).map(o => {
      const b = line('button', o.label);
      b.type = 'button';
      b.onclick = pick(o.i);
      return b;
    }));
  };
})();
