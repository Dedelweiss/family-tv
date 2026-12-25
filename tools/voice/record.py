#!/usr/bin/env python3
"""A page on this Mac to record the storyteller of Loups-garous with one's own voice.

Started by ./configure.sh voice record. The recordings stay in voice/, out of git; the page's
button sends them to the TV. A sentence that is not recorded keeps the stand-in voice.
"""
import json
import pathlib
import subprocess
import tempfile
import webbrowser
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parents[1]
OUT = ROOT / 'voice'
PORT = 8781
ORIGIN = f'http://127.0.0.1:{PORT}'
LINES = [l.split(' = ', 1) for l in (ROOT / 'launcher/app/src/main/assets/conteur.txt').read_text().splitlines() if ' = ' in l and not l.startswith('#')]
NAMES = {name for name, _ in LINES}
# Silence cut at both ends, then the same loudness for every sentence
SILENCE = 'silenceremove=start_periods=1:start_threshold=-45dB:start_silence=0.1'
CLEAN = f'highpass=f=70,{SILENCE},areverse,{SILENCE},areverse,loudnorm=I=-16:TP=-1.5'


def save(name, sound):
    OUT.mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory() as d:
        raw, clean = pathlib.Path(d, 'raw'), pathlib.Path(d, 'clean.m4a')
        raw.write_bytes(sound)
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', str(raw), '-af', CLEAN, '-ac', '1', '-ar', '44100', '-c:a', 'aac', '-b:a', '96k', str(clean)], check=True)
        if clean.stat().st_size < 2500:
            raise ValueError('silence')
        (OUT / f'{name}.m4a').write_bytes(clean.read_bytes())


class Page(BaseHTTPRequestHandler):
    def log_message(self, *_):
        pass

    def reply(self, code, body=b'', kind='application/json'):
        self.send_response(code)
        for k, v in {'Content-Type': kind, 'Content-Length': len(body), 'Cache-Control': 'no-store', 'X-Content-Type-Options': 'nosniff',
                     'Content-Security-Policy': "default-src 'none'; script-src 'self'; style-src 'self'; font-src 'self'; connect-src 'self'; media-src 'self'"}.items():
            self.send_header(k, str(v))
        self.end_headers()
        self.wfile.write(body)

    def sound(self):
        name = self.path.split('?')[0].removeprefix('/sound/')
        return name if name in NAMES else None

    def do_GET(self):
        path = self.path.split('?')[0]
        files = {'/': ('record.html', 'text/html; charset=utf-8'), '/record.js': ('record.js', 'text/javascript'), '/record.css': ('record.css', 'text/css')}
        if self.headers.get('Host') != f'127.0.0.1:{PORT}':
            self.reply(403)
        elif path in files:
            self.reply(200, (HERE / files[path][0]).read_bytes(), files[path][1])
        elif path == '/Anybody.ttf':
            self.reply(200, (ROOT / 'launcher/app/src/main/assets/fonts/Anybody.ttf').read_bytes(), 'font/ttf')
        elif path == '/lines':
            self.reply(200, json.dumps([{'name': n, 'text': t, 'done': (OUT / f'{n}.m4a').is_file()} for n, t in LINES]).encode())
        elif self.sound() and (OUT / f'{self.sound()}.m4a').is_file():
            self.reply(200, (OUT / f'{self.sound()}.m4a').read_bytes(), 'audio/mp4')
        else:
            self.reply(404)

    def do_POST(self):
        size = int(self.headers.get('Content-Length') or 0)
        if self.headers.get('Origin') != ORIGIN or size > 20_000_000:  # only this page may write here
            self.reply(403)
            return
        body = self.rfile.read(size)
        try:
            if self.path == '/send':
                r = subprocess.run([str(ROOT / 'configure.sh'), 'voice', 'send'], capture_output=True, text=True, timeout=120)
                self.reply(200 if r.returncode == 0 else 502)
            elif self.sound():
                save(self.sound(), body)
                self.reply(200)
            else:
                self.reply(404)
        except (subprocess.SubprocessError, ValueError):
            self.reply(422)


if __name__ == '__main__':
    print(f'{ORIGIN}  (Ctrl-C to stop)')
    server = ThreadingHTTPServer(('127.0.0.1', PORT), Page)
    webbrowser.open(ORIGIN)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
