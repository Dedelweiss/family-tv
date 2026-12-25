// Échecs on the phone: the TV sends the board and the moves that are allowed, nothing is decided here.
'use strict';
const chess = (() => {
  const box = document.querySelector('#chess'), board = box.querySelector('.board'), more = box.querySelector('.more');
  const ART = { p: 'pawn', n: 'knight', b: 'bishop', r: 'rook', q: 'queen', k: 'king' }, NAMES = { p: 'pion', n: 'cavalier', b: 'fou', r: 'tour', q: 'dame', k: 'roi' };
  const PROMOTED = { 2: 'Cavalier', 3: 'Fou', 4: 'Tour', 5: 'Dame' };
  let now = null, send = null, held = -1, asked = null;
  const cells = Array.from({ length: 64 }, () => {
    const b = document.createElement('button');
    b.type = 'button';
    b.onclick = () => tap(+b.dataset.sq);
    return b;
  });
  board.append(...cells);

  function play(i) { held = -1; asked = null; const id = now.id; now = { ...now, moves: [] }; draw(); send({ t: 'pick', id, i }); }
  function tap(sq) {
    asked = null;
    const goals = now.moves.map((m, i) => [...m, i]).filter(m => m[0] === held && m[1] === sq);
    if (goals.length === 1) return play(goals[0][3]);
    if (goals.length) asked = goals;
    else held = held !== sq && now.moves.some(m => m[0] === sq) ? sq : -1;
    draw();
  }
  function draw() {
    const goals = new Set(now.moves.filter(m => m[0] === held).map(m => m[1]));
    cells.forEach((b, i) => {
      const sq = now.flip ? 63 - i : i, p = now.cells[sq], kind = p.toLowerCase(), src = p === '.' ? '' : `/pieces/${ART[kind]}${p === kind ? 1 : 0}.webp`;
      b.dataset.sq = sq;
      b.className = [((sq >> 3) + sq) % 2 && 'dark', now.last.includes(sq) && 'last', sq === now.check && 'check', sq === held && 'held', goals.has(sq) && 'goal'].filter(Boolean).join(' ');
      b.setAttribute('aria-label', 'abcdefgh'[sq & 7] + (8 - (sq >> 3)) + (src ? `, ${NAMES[kind]} ${p === kind ? 'rouge' : 'blanc'}` : ''));
      const img = b.firstChild;
      if (!src) b.replaceChildren();
      else if (!img || !img.src.endsWith(src)) { const n = document.createElement('img'); n.alt = ''; n.src = src; b.replaceChildren(n); }
    });
    more.replaceChildren(...(asked || []).map(m => { const b = document.createElement('button'); b.type = 'button'; b.textContent = PROMOTED[m[2]]; b.onclick = () => play(m[3]); return b; }));
  }
  return (v, how) => {
    send = how;
    if (!now || v.id !== now.id) { held = -1; asked = null; }
    now = v;
    draw();
  };
})();
