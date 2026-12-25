// Alone in its frame, the only page that talks to Google: finds the nearest street, then lets one walk there.
'use strict';
const say = (t, more) => parent.postMessage({ t, ...more }, '*');
let loading = null, finder = null, view = null, here = null, start = null, last = null, far = 0, over = false, ahead = false;

// Google only tells the console that the limit of the day is reached, then shows its views in negative
const tell = console.error.bind(console);
console.error = (...a) => {
  if (/request quota|OverQuota|BillingNotEnabled/i.test(String(a[0])) && !over) { over = true; say('spent'); }
  tell(...a);
};
window.gm_authFailure = () => say('failed');

function load(key) {
  return loading ||= new Promise((done, no) => {
    window.ready = done;
    const s = document.createElement('script');
    s.src = `https://maps.googleapis.com/maps/api/js?key=${encodeURIComponent(key)}&v=quarterly&loading=async&language=fr&libraries=streetView&callback=ready`;
    s.onerror = no;
    document.head.append(s);
  }).catch(() => { loading = null; say('failed'); throw new Error('Google Maps did not load'); });
}

async function seek({ id, lat, lon, reach }) {
  finder ||= new google.maps.StreetViewService();
  try {
    const { data } = await finder.getPanorama({ location: { lat, lng: lon }, radius: reach, preference: google.maps.StreetViewPreference.NEAREST, sources: [google.maps.StreetViewSource.GOOGLE, google.maps.StreetViewSource.OUTDOOR] });
    if (!data.links?.length) return say('none', { id }); // nowhere to walk
    say('found', { id, pano: data.location.pano, lat: data.location.latLng.lat(), lon: data.location.latLng.lng() });
  } catch (e) {
    if (/ZERO_RESULTS/.test(String(e.code || e))) say('none', { id }); else say('failed');
  }
}

const metres = (a, b) => {
  const r = Math.PI / 180, h = Math.sin((b.lat() - a.lat()) * r / 2) ** 2 + Math.cos(a.lat() * r) * Math.cos(b.lat() * r) * Math.sin((b.lng() - a.lng()) * r / 2) ** 2;
  return 12742000 * Math.asin(Math.sqrt(h));
};

// A frame that has just been shown may have no size yet: a view made then stays black
const sized = async () => { while (!innerWidth || !innerHeight) await new Promise(r => setTimeout(r, 60)); };

// Some browsers block the pictures (Brave and its Shields): better said than a black screen
let pictures = 0;
new PerformanceObserver(l => { pictures += l.getEntries().filter(e => /streetviewpixels|\/tile\?|cbk/.test(e.name)).length; }).observe({ type: 'resource', buffered: true });

// One view for the whole game: Google counts each one that is made
async function open({ id, pano }) {
  if (here === id) return;
  here = id;
  await sized();
  start = pano; last = null; far = 0; ahead = true;
  if (view) { view.setPano(pano); view.setZoom(0); return; }
  view = new google.maps.StreetViewPanorama(document.querySelector('#street'), {
    pano, pov: { heading: 0, pitch: 0 }, zoom: 0, addressControl: false, showRoadLabels: false, fullscreenControl: false, motionTracking: false, motionTrackingControl: false,
    panControl: false, zoomControl: false, enableCloseButton: false, linksControl: true, clickToGo: true,
  });
  say('opened');
  setTimeout(() => { if (!pictures) say('black'); }, 8000);
  addEventListener('resize', () => google.maps.event.trigger(view, 'resize'));
  view.addListener('pov_changed', look);
  view.addListener('pov_changed', point);
  compass.hidden = false;
  point();
  view.addListener('pano_changed', look);
  view.addListener('links_changed', () => { // the walk begins looking down the street, not at a wall
    const way = view.getPano() === start && view.getLinks()?.[0];
    if (!ahead || !way) return;
    ahead = false;
    view.setPov({ heading: way.heading, pitch: 0 });
  });
  view.addListener('position_changed', () => {
    const p = view.getPosition();
    if (!p) return;
    if (last && !(view.getPano() === start)) far += Math.min(500, metres(last, p));
    last = p;
    say('walked', { id: here, m: Math.round(far) });
  });
}

// The rose turns with the eyes: what is above is straight ahead. A tap looks north
const compass = document.querySelector('#compass'), rose = document.querySelector('#rose');
const point = () => rose.setAttribute('transform', `rotate(${(-view.getPov().heading).toFixed(1)})`);
compass.onclick = () => view.setPov({ heading: 0, pitch: 0 });

// What one sees, for the TV: four times a second at most, and always the last one
let told = 0;
function look() {
  told ||= setTimeout(() => {
    told = 0;
    const p = view.getPov();
    if (view.getPano()) say('look', { pano: view.getPano(), h: p.heading, p: p.pitch, z: Math.max(0, Math.min(5, view.getZoom())) });
  }, 250);
}

addEventListener('message', async e => {
  if (e.source !== parent) return;
  const m = e.data;
  try { await load(m.key); } catch { return; }
  if (m.seek) seek(m.seek);
  if (m.pano) open(m);
  if (m.home && view) view.setPano(start);
});
say('hello');
