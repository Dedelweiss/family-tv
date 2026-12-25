#!/usr/bin/env python3
"""Links a Spotify account to the TV: ./configure.sh spotify

You sign in on Spotify's own page, in your browser. This script never sees the password: it gets
two keys, writes them in the file given, and configure.sh puts that file in Glass's private folder.
To cut the link: https://www.spotify.com/account/apps
"""
import base64
import hashlib
import http.server
import json
import os
import pathlib
import re
import secrets
import sys
import urllib.parse
import urllib.request
import webbrowser

PORT = 8898
BACK = f'http://127.0.0.1:{PORT}/callback'
SCOPE = 'user-read-currently-playing user-modify-playback-state'  # see the song; pause it with OK
HELP = f"""
1. Ouvrir https://developer.spotify.com/dashboard (il faut un compte Premium), puis Create app.
2. App name et App description : ce que vous voulez, par exemple Glass TV.
3. Redirect URIs : {BACK}   puis Add
4. Cocher Web API, accepter les conditions, Save.
5. Copier le Client ID affiché en haut de l'app.
"""


class Answer(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        q = urllib.parse.parse_qs(urllib.parse.urlparse(self.path).query)
        ours = self.path.startswith('/callback') and q.get('state') == [self.server.state]
        if ours:
            self.server.code = q.get('code', [''])[0]
            self.server.done = True
        text = 'La télé est reliée. Vous pouvez fermer cette page.' if ours and self.server.code else 'Rien à voir ici.'
        self.send_response(200 if ours else 404)
        self.send_header('Content-Type', 'text/plain; charset=utf-8')
        self.end_headers()
        self.wfile.write(text.encode())

    def log_message(self, *_):
        pass


def main(out):
    print(HELP)
    client = input('Client ID : ').strip()
    if not re.fullmatch(r'[0-9a-f]{32}', client):
        sys.exit("Un Client ID fait 32 caractères, chiffres et lettres de a à f.")
    proof = secrets.token_urlsafe(64)
    server = http.server.HTTPServer(('127.0.0.1', PORT), Answer)
    server.state, server.code, server.done = secrets.token_urlsafe(24), '', False
    challenge = base64.urlsafe_b64encode(hashlib.sha256(proof.encode()).digest()).rstrip(b'=').decode()
    url = 'https://accounts.spotify.com/authorize?' + urllib.parse.urlencode({
        'client_id': client, 'response_type': 'code', 'redirect_uri': BACK, 'scope': SCOPE,
        'state': server.state, 'code_challenge_method': 'S256', 'code_challenge': challenge})
    print('\nSpotify s\'ouvre dans le navigateur. Sinon, ouvrir :\n' + url)
    webbrowser.open(url)
    while not server.done:
        server.handle_request()
    if not server.code:
        sys.exit('Spotify a répondu non.')
    form = urllib.parse.urlencode({'grant_type': 'authorization_code', 'code': server.code, 'redirect_uri': BACK, 'client_id': client, 'code_verifier': proof})
    with urllib.request.urlopen('https://accounts.spotify.com/api/token', form.encode(), timeout=20) as r:
        keys = json.load(r)
    fd = os.open(out, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600)
    with os.fdopen(fd, 'w') as f:
        json.dump({'client': client, 'refresh': keys['refresh_token']}, f)
    print('Compte relié. Envoi à la télé…')


if __name__ == '__main__':
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    try:
        main(pathlib.Path(sys.argv[1]))
    except (KeyboardInterrupt, EOFError):
        sys.exit('\nArrêté.')
