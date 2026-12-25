// Bataille navale on the phone: place the ships, then aim and fire. The TV checks everything.
'use strict';
const sea = (() => {
  const box = document.querySelector('#sea'), big = box.querySelector('.big'), small = box.querySelector('.small'), more = box.querySelector('.more'), mineTitle = box.querySelector('h2');
  const LENGTHS = [5, 4, 3, 3, 2], SAID = { '.': '', o: ', dans l’eau', x: ', touché', '#': ', coulé', '!': ', repéré par le radar' };
  const name = i => 'ABCDEFGHIJ'[i % 10] + ((i / 10 | 0) + 1);
  let now = null, send = null, aim = -1, held = -1;
  const make = (tag, into) => Array.from({ length: 100 }, (_, i) => {
    const e = document.createElement(tag);
    if (tag === 'button') { e.type = 'button'; e.onclick = () => tap(i); }
    into.append(e);
    return e;
  });
  const cells = make('button', big), own = make('i', small);

  const covers = ([k, at, down]) => Array.from({ length: LENGTHS[k] }, (_, i) => at + i * (down ? 10 : 1));
  function ships(into, list) {
    into.querySelectorAll('img').forEach(i => i.remove());
    for (const [k, at, down] of list) {
      const i = document.createElement('img'), n = LENGTHS[k], x = at % 10, y = at / 10 | 0;
      i.alt = '';
      i.src = `/pieces/${down ? 'shipdown' : 'ship'}${k}.webp`;
      i.style.width = n * 10 + '%';
      i.style.left = (down ? x + .5 - n / 2 : x) * 10 + '%';
      i.style.top = (down ? y : y + .5 - n / 2) * 10 + '%';
      into.append(i);
    }
  }
  const button = (text, act, main, off) => { const b = document.createElement('button'); b.type = 'button'; b.textContent = text; b.onclick = act; b.className = main ? 'main' : ''; b.disabled = !!off; return b; };

  // Keeps the ship inside: the square touched is where it starts, or as near as it can.
  function put(k, at, down) {
    const most = 10 - LENGTHS[k], x = Math.min(at % 10, down ? 9 : most), y = Math.min(at / 10 | 0, down ? most : 9);
    send({ t: 'ship', k, at: y * 10 + x, down: down ? 1 : 0 });
  }
  function tap(i) {
    if (now.stage === 'fire') { if ('.!'.includes(now.theirs[i])) aim = i; return draw(); }
    const here = now.fleet.find(s => covers(s).includes(i)), mine = now.fleet.find(s => s[0] === held);
    if (here) held = here[0] === held ? -1 : here[0];
    else if (mine) put(held, i, mine[2]);
    draw();
  }
  function draw() {
    const firing = now.stage === 'fire', shown = firing ? now.theirs : now.mine, mine = now.fleet.find(s => s[0] === held), lit = !firing && mine ? covers(mine) : [];
    if (aim >= 0 && !'.!'.includes(now.theirs[aim])) aim = -1;
    big.setAttribute('aria-label', firing ? 'La mer d’en face' : 'Votre mer');
    cells.forEach((b, i) => {
      b.className = [(i + (i / 10 | 0)) % 2 && 'odd', shown[i] === 'o' && 'o', 'x#'.includes(shown[i]) && 'x', shown[i] === '!' && 'spot', firing && i === aim && 'aim', lit.includes(i) && 'held'].filter(Boolean).join(' ');
      b.setAttribute('aria-label', name(i) + SAID[shown[i]]);
    });
    ships(big, firing ? now.wrecks : now.fleet);
    small.hidden = mineTitle.hidden = !firing;
    own.forEach((e, i) => { e.className = [(i + (i / 10 | 0)) % 2 && 'odd', now.mine[i] === 'o' && 'o', 'x#'.includes(now.mine[i]) && 'x'].filter(Boolean).join(' '); });
    if (firing) ships(small, now.fleet);
    more.replaceChildren(...(firing
      ? [button(aim < 0 ? 'Touchez une case' : `Tirer en ${name(aim)}`, () => { send({ t: 'fire', at: aim }); now = { ...now, can: false }; draw(); }, true, aim < 0 || !now.can)]
      : [button('Tourner le bateau', () => put(held, mine[1], !mine[2]), false, !mine), button('Mélanger', () => { held = -1; send({ t: 'mix' }); }), button('C’est prêt', () => { held = -1; send({ t: 'ready' }); }, true)]));
  }
  return (v, how) => {
    send = how;
    if (now && v.id !== now.id) { aim = -1; held = -1; }
    now = v;
    draw();
  };
})();
