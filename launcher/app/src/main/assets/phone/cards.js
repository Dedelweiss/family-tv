// A hand of cards only its owner sees: tap a card to play it, or answer with the buttons below.
'use strict';
const hand = (() => {
  const box = document.querySelector('#hand'), fan = box.querySelector('.fan'), more = box.querySelector('.more'), SVG = 'http://www.w3.org/2000/svg';
  const RANKS = ['A', '2', '3', '4', '5', '6', '7', '8', '9', '10', 'V', 'D', 'R'], COURT = ['knight', 'queen', 'king'];
  const SAID = ['as', '2', '3', '4', '5', '6', '7', '8', '9', '10', 'valet', 'dame', 'roi'], SUITS = ['pique', 'cœur', 'trèfle', 'carreau'];
  const SHAPES = [
    'M0-.5C-.2-.24-.48-.08-.48.16C-.48.42-.14.42-.05.2L-.18.5L.18.5L.05.2C.14.42.48.42.48.16C.48-.08.2-.24 0-.5Z',
    'M0 .48C-.2.22-.5.06-.5-.2C-.5-.52-.1-.54 0-.24C.1-.54.5-.52.5-.2C.5.06.2.22 0 .48Z',
    'M-.235-.25a.235.235 0 1 1 .47 0a.235.235 0 1 1-.47 0ZM-.485.1a.235.235 0 1 1 .47 0a.235.235 0 1 1-.47 0ZM.015.1a.235.235 0 1 1 .47 0a.235.235 0 1 1-.47 0ZM-.16 0a.16.16 0 1 1 .32 0a.16.16 0 1 1-.32 0ZM-.04 0L.04 0L.18.5L-.18.5Z',
    'M0-.5L.38 0L0 .5L-.38 0Z'];
  let turned = false, deal = '';

  function suit(s, name) {
    const g = document.createElementNS(SVG, 'svg'), p = document.createElementNS(SVG, 'path');
    g.setAttribute('viewBox', '-.52 -.56 1.04 1.12');
    g.setAttribute('class', name);
    p.setAttribute('d', SHAPES[s]);
    g.append(p);
    return g;
  }
  function card(c, tap, off) {
    const b = document.createElement('button'), s = c / 13 | 0, r = c % 13, rank = document.createElement('b');
    b.type = 'button';
    b.className = 'playing' + (s % 2 ? ' red' : '') + (off ? ' off' : '');
    b.disabled = !tap;
    b.onclick = tap;
    b.setAttribute('aria-label', SAID[r] + ' de ' + SUITS[s]);
    rank.textContent = RANKS[r];
    b.append(rank, suit(s, 'corner'));
    if (r > 9) {
      const i = document.createElement('img');
      i.alt = ''; i.src = `/pieces/${COURT[r - 10]}${s % 2}.webp`;
      b.append(i);
    } else b.append(suit(s, 'middle'));
    return b;
  }
  function draw(v, send) {
    const secret = v.flip && turned, can = v.can?.length ? new Set(v.can) : null; // nothing to choose: nothing is dimmed
    fan.className = 'fan' + (v.cards.length < 3 ? ' pair' : '') + (secret ? ' secret' : '');
    fan.replaceChildren(...v.cards.map(c => {
      const tap = v.flip ? () => { turned = !turned; draw(v, send); } : can?.has(c) ? () => { fan.querySelectorAll('button').forEach(b => { b.disabled = true; }); send({ t: 'card', c }); } : null;
      const b = card(c, tap, can && !can.has(c));
      if (secret) b.setAttribute('aria-label', 'Carte cachée');
      return b;
    }));
    more.replaceChildren(...(v.labels || []).map((text, i) => {
      const b = document.createElement('button');
      b.type = 'button'; b.textContent = text; b.className = i ? '' : 'main';
      b.onclick = () => { more.querySelectorAll('button').forEach(o => { o.disabled = true; }); send({ t: 'pick', id: v.id, i }); };
      return b;
    }));
    if (v.flip && v.cards.length) {
      const note = document.createElement('p');
      note.textContent = turned ? 'Touchez vos cartes pour les revoir.' : 'Touchez vos cartes pour les cacher.';
      fan.append(note);
    }
  }
  const show = (v, send) => {
    if (deal !== String(v.cards)) { if (v.flip) turned = false; deal = String(v.cards); }
    draw(v, send);
  };
  show.card = card; // the rules draw some too
  return show;
})();
