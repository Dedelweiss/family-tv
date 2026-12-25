// On the TV only: what each one is looking at, in as many views of Google Street View. The TV calls begin, look and out.
'use strict';
const box = document.querySelector('#views'), views = [];
let maps = null, moving = false;

// The TV reads these lines: the key is never in them
const tell = console.error.bind(console);
console.error = (...a) => { if (/request quota|OverQuota|BillingNotEnabled/i.test(String(a[0]))) console.log('walk:spent'); tell(...a); };
window.gm_authFailure = () => console.log('walk:failed');

function begin(key, n) {
  for (let i = 0; i < n; i++) { views.push({ box: box.appendChild(document.createElement('div')), pano: null, last: null, to: null }); }
  maps = new Promise(done => {
    window.ready = done;
    const s = document.createElement('script');
    s.src = `https://maps.googleapis.com/maps/api/js?key=${encodeURIComponent(key)}&v=quarterly&loading=async&language=fr&libraries=streetView&callback=ready`;
    s.onerror = () => console.log('walk:failed');
    document.head.append(s);
  });
}

async function look(i, pano, heading, pitch, zoom) {
  const v = views[i];
  v.to = { pano, heading, pitch, zoom };
  await maps;
  while (!innerWidth || !innerHeight) await new Promise(r => setTimeout(r, 60)); // a view made without a size stays black
  if (!v.pano) {
    v.pano = new google.maps.StreetViewPanorama(v.box, { pano: v.to.pano, pov: { heading: v.to.heading, pitch: v.to.pitch }, zoom: v.to.zoom, disableDefaultUI: true, linksControl: false, clickToGo: false, scrollwheel: false, showRoadLabels: false, motionTracking: false });
    v.last = v.to.pano;
    console.log('walk:opened');
  } else if (v.last !== v.to.pano) v.pano.setPano(v.last = v.to.pano);
  if (!moving) { moving = true; requestAnimationFrame(turn); }
}

// Glides to where the person looks: the phone says it four times a second
function turn() {
  moving = false;
  for (const v of views) {
    if (!v.pano) continue;
    const p = v.pano.getPov(), dh = ((v.to.heading - p.heading) % 360 + 540) % 360 - 180, dp = v.to.pitch - p.pitch;
    if (Math.abs(dh) + Math.abs(dp) > .4) { v.pano.setPov({ heading: p.heading + dh * .2, pitch: p.pitch + dp * .2 }); moving = true; }
    if (v.pano.getZoom() !== v.to.zoom) v.pano.setZoom(v.to.zoom);
  }
  if (moving) requestAnimationFrame(turn);
}
const out = (i, yes) => views[i].box.classList.toggle('out', yes);
