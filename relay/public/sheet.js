/**
 * The sheet where a finger writes the family's note: felt pens, perhaps a picture under them.
 * Used by the page the TV serves on the Wi-Fi (upload.html) and by the far one (relay/).
 */
const PENS = ['#14322a', '#d93a1b', '#1d62b5', '#1f8a5b'], WIDTH = 1000, HEIGHT = 400;
const MAX_LINES = 400, MAX_POINTS = 12000; // what the TV accepts (FamilyNote.java)

/** Redrawn no larger than w by h, upright. */
export async function fit(file, w, h) {
  const img = await createImageBitmap(file, { imageOrientation: 'from-image' });
  const k = Math.min(1, w / img.width, h / img.height), canvas = document.createElement('canvas');
  canvas.width = Math.round(img.width * k);
  canvas.height = Math.round(img.height * k);
  canvas.getContext('2d').drawImage(img, 0, 0, canvas.width, canvas.height);
  img.close && img.close();
  return canvas;
}

function blurred(img) { // twice through a very small picture: every phone can do it, unlike canvas filters
  const small = (from, w, h) => {
    const c = document.createElement('canvas'), k = Math.max(w / from.width, h / from.height);
    c.width = w; c.height = h;
    const g = c.getContext('2d');
    g.imageSmoothingQuality = 'high';
    g.drawImage(from, (w - from.width * k) / 2, (h - from.height * k) / 2, from.width * k, from.height * k);
    return c;
  };
  return small(small(small(img, 250, 100), 20, 8), 120, 48);
}

/** A photo, how large and where on the sheet. */
class Picture {
  constructor(img) {
    Object.assign(this, { img, soft: blurred(img), zoom: 30, x: 0, y: 0 });
    if (img.height > img.width) this.y = img.height * this.scale() * .12; // faces are rarely in the middle of an upright photo
    this.hold();
  }

  scale() { // from the whole photo to three times what covers the sheet; 30 covers it exactly
    const { img, zoom } = this, whole = Math.min(WIDTH / img.width, HEIGHT / img.height), cover = Math.max(WIDTH / img.width, HEIGHT / img.height);
    return zoom <= 30 ? whole + (cover - whole) * zoom / 30 : cover * (1 + (zoom - 30) / 35);
  }

  hold() { // never an empty side next to a photo that could fill it
    const k = this.scale(), fx = Math.abs(this.img.width * k - WIDTH) / 2, fy = Math.abs(this.img.height * k - HEIGHT) / 2;
    this.x = Math.max(-fx, Math.min(fx, this.x));
    this.y = Math.max(-fy, Math.min(fy, this.y));
  }

  /** The whole sheet is covered: when the photo is smaller, its own blurred colours fill the sides. */
  lay(to) {
    const { img, soft, x, y } = this, k = this.scale(), w = img.width * k, h = img.height * k;
    if (w < WIDTH - 1 || h < HEIGHT - 1) {
      to.imageSmoothingQuality = 'high';
      to.drawImage(soft, -30, -12, 1060, 424);
      to.fillStyle = 'rgba(10,33,27,.18)';
      to.fillRect(0, 0, WIDTH, HEIGHT);
    }
    to.drawImage(img, 500 + x - w / 2, 200 + y - h / 2, w, h);
  }

  jpeg() {
    const c = document.createElement('canvas');
    c.width = WIDTH; c.height = HEIGHT;
    this.lay(c.getContext('2d'));
    return c.toDataURL('image/jpeg', .88).split(',')[1];
  }
}

export function drawLine(pen, { p, c }, rim) {
  pen.beginPath();
  pen.moveTo(p[0], p[1]);
  if (p.length === 2) pen.lineTo(p[0] + .1, p[1]);
  for (let i = 2; i < p.length - 2; i += 2) pen.quadraticCurveTo(p[i], p[i + 1], (p[i] + p[i + 2]) / 2, (p[i + 1] + p[i + 3]) / 2);
  if (p.length > 2) pen.lineTo(p.at(-2), p.at(-1));
  if (rim) { pen.strokeStyle = '#fff3d9'; pen.lineWidth = 31; pen.stroke(); } // a pale rim, to be read over any photo
  pen.lineWidth = 17;
  pen.strokeStyle = PENS[c];
  pen.stroke();
}

/** What is on the sheet, and the finger on it. */
class Sheet {
  constructor(canvas, { changed = () => {}, touched = () => {} }) {
    Object.assign(this, { canvas, changed, touched, pencil: canvas.getContext('2d'), lines: [], points: 0, current: null, color: 0, picture: null, moving: false });
    canvas.addEventListener('pointerdown', e => this.down(e));
    canvas.addEventListener('pointermove', e => { if (this.current?.id === e.pointerId) this.current.from ? this.slide(e) : this.draw(e); });
    for (const end of ['pointerup', 'pointercancel']) canvas.addEventListener(end, e => {
      if (this.current?.id !== e.pointerId) return;
      this.current = null;
      this.changed();
    });
  }

  paint() {
    const pen = this.pencil;
    pen.clearRect(0, 0, WIDTH, HEIGHT);
    if (this.picture) this.picture.lay(pen);
    pen.lineCap = pen.lineJoin = 'round';
    for (const l of this.lines) drawLine(pen, l, this.picture);
  }

  update() {
    this.points = this.lines.reduce((n, l) => n + l.p.length / 2, 0);
    this.paint();
    this.changed();
  }

  // ---------------------------------------------------------------- the finger

  spot(e, loose) {
    const r = this.canvas.getBoundingClientRect(), keep = (v, top) => loose ? v : Math.round(Math.min(top, Math.max(0, v)));
    return [keep((e.clientX - r.left) / r.width * WIDTH, WIDTH), keep((e.clientY - r.top) / r.height * HEIGHT, HEIGHT)];
  }

  down(e) {
    if (this.current) return;
    if (this.moving && this.picture) {
      this.canvas.setPointerCapture(e.pointerId);
      this.current = { id: e.pointerId, from: this.spot(e, true), x: this.picture.x, y: this.picture.y };
      return;
    }
    if (this.lines.length >= MAX_LINES || this.points >= MAX_POINTS) return;
    this.canvas.setPointerCapture(e.pointerId);
    this.current = { id: e.pointerId, line: { c: this.color, p: this.spot(e) } };
    this.lines.push(this.current.line);
    this.update();
    this.touched();
  }

  slide(e) {
    const { from, x, y } = this.current, [mx, my] = this.spot(e, true);
    Object.assign(this.picture, { x: x + mx - from[0], y: y + my - from[1] });
    this.picture.hold();
    this.paint();
  }

  draw(e) {
    const p = this.current.line.p, [x, y] = this.spot(e);
    if (Math.hypot(x - p.at(-2), y - p.at(-1)) < 5 || this.points >= MAX_POINTS) return;
    p.push(x, y);
    this.points++;
    this.paint();
  }

  // ---------------------------------------------------------------- the buttons of the page

  get written() { return this.lines.length > 0; }
  get pictured() { return this.picture !== null; }
  get empty() { return !this.written && !this.pictured; }

  pen(i) { this.color = i; }
  move(on) { this.moving = on; }
  undo() { this.lines.pop(); this.update(); }
  clear() { this.lines = []; this.unplace(); }
  restore(lines) { this.lines = lines; this.update(); }
  unplace() { this.picture = null; this.moving = false; this.update(); }
  zoom(v) { this.picture.zoom = v; this.picture.hold(); this.paint(); }
  async place(file) { this.picture = new Picture(await fit(file, 2000, 2000)); this.update(); }

  /** What the TV reads: the lines, and the picture as one JPEG of the size of the sheet. */
  note() { return { lines: this.lines, img: this.picture ? this.picture.jpeg() : undefined }; }
}

/** {@code changed} runs after every change, {@code touched} when a line begins. */
export const createSheet = (canvas, on = {}) => new Sheet(canvas, on);
