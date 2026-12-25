// The walk seen from the page of the game: gives the frame its orders, and the TV what the frame says.
'use strict';
const street = (() => {
  const box = document.querySelector('#geo .street');
  const help = box.querySelector('.help');
  if (navigator.brave) help.hidden = false; // its Shields hide the street
  help.onclick = () => { help.hidden = true; };
  let frame = null, awake = false, order = null, asked = '', send = null, failed = 0;
  const post = m => { if (awake) frame.contentWindow.postMessage(m, '*'); };

  function begin() {
    frame = document.createElement('iframe');
    frame.title = 'La rue, dans Google Street View';
    frame.setAttribute('sandbox', 'allow-scripts allow-popups allow-popups-to-escape-sandbox'); // it sees nothing of this page
    frame.src = '/walk.html';
    box.prepend(frame);
  }
  addEventListener('message', e => {
    if (!frame || e.source !== frame.contentWindow) return;
    const m = e.data;
    if (m.t === 'hello') { awake = true; if (order) post(order); }
    else if (m.t === 'failed') { if (failed++ < 3) setTimeout(() => post(order), 2500); }
    else if (['found', 'none', 'opened', 'spent', 'walked', 'look'].includes(m.t)) send(m);
    if (m.t === 'black') help.hidden = false;
    if (m.t === 'walked' && m.m > 0) help.hidden = true;
  });

  const show = (v, how) => {
    send = how;
    const now = JSON.stringify(v);
    if (now === asked) return;
    asked = now; order = v; failed = 0;
    if (!frame) begin(); else post(v);
  };
  show.home = () => post({ ...order, home: true });
  return show;
})();
