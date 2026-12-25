// The rules of the game on the TV, read on one's own phone while the others play.
'use strict';
const rules = (() => {
  const box = document.querySelector('#rules'), ask = document.querySelector('#ask-rules'), now = box.querySelector('.bar b'), text = box.querySelector('.text');
  const RANKS = ['A', '2', '3', '4', '5', '6', '7', '8', '9', '10', 'V', 'D', 'R'], SUITS = '♠♥♣♦';
  let game = '', drawn = '', all = null;

  const make = (tag, words, name) => { const e = document.createElement(tag); if (words) e.textContent = words; if (name) e.className = name; return e; };
  function card(code) {
    if (code === '?') return make('span', '', 'playing hidden-card');
    const c = hand.card(SUITS.indexOf(code.at(-1)) * 13 + RANKS.indexOf(code.slice(0, -1)), null, false), s = make('span', '', c.className);
    s.setAttribute('role', 'img'); s.setAttribute('aria-label', c.getAttribute('aria-label'));
    s.append(...c.childNodes);
    return s;
  }
  function figure(f) {
    const e = make('div', '', 'figure'), cards = f.cards?.split(' ') || [], under = f.under?.split(' ') || [];
    if (cards.length > 1) {
      const row = make('div', '', 'row');
      row.append(...cards.map((c, i) => { const d = make('div'); d.append(card(c)); if (under[i]) d.append(make('b', under[i])); return d; }));
      e.classList.add('many');
      e.append(make('p', [f.name, f.text].filter(Boolean).join(' : ')), row);
      return e;
    }
    if (f.key) e.append(make('kbd', f.key.replace('⏯', '⏯\uFE0E')));
    else if (f.piece) { const i = make('img'); i.alt = ''; i.loading = 'lazy'; i.src = `/pieces/${f.piece}.webp`; e.append(i); }
    else e.append(card(cards[0]));
    const words = make('p', f.text);
    if (f.name) words.prepend(make('b', f.name));
    e.append(words);
    return e;
  }
  function draw() {
    const pages = all[game] || [];
    drawn = game;
    box.querySelector('h1').textContent = game;
    const parts = pages.map(p => {
      const s = make('section');
      s.append(make('h2', p.title), ...p.lines.map(l => make('p', l)));
      if (p.note) s.append(make('p', p.note));
      s.append(...(p.show || []).map(figure));
      return s;
    });
    box.querySelector('.pages').replaceChildren(...parts);
    box.querySelector('nav').replaceChildren(...pages.map((p, i) => { const b = make('button', p.title); b.type = 'button'; b.onclick = () => parts[i].scrollIntoView({ block: 'start' }); return b; }));
    text.scrollTop = 0;
  }
  ask.onclick = async () => {
    ask.disabled = true;
    try {
      all ??= await (await fetch('/rules.json')).json();
      if (drawn !== game) draw();
      box.showModal();
      text.focus();
    } catch { /* the TV is out of reach: the page says so already */ }
    ask.disabled = false;
  };
  box.querySelector('.bar button').onclick = () => box.close();
  return v => {
    game = v.seat !== undefined && v.game || '';
    ask.hidden = !game;
    now.textContent = v.v === 'join' ? '' : v.title || ''; // "À vous" shows over the rules
    box.classList.toggle('turn', v.v !== 'wait' && /^À vous/.test(v.title || ''));
    if (box.open && !game) box.close();
  };
})();
