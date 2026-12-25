#!/usr/bin/env python3
"""A new key for the notes written from far away: ./configure.sh relay https://glass-relay.<name>.workers.dev

The key goes to the TV only (its private folder), which shows it as a QR code. The relay receives
the hash of the pass made from it, so it can recognise the family but never read a note.
Phones that had the former key stop working: this is also what to do when one is lost.
"""
import base64
import hashlib
import hmac
import json
import os
import pathlib
import re
import secrets
import subprocess
import sys

RELAY = pathlib.Path(__file__).resolve().parent.parent / 'relay'


def b64(b):
    return base64.urlsafe_b64encode(b).rstrip(b'=').decode()


def door(root):
    """What the relay keeps: the hash of the pass (RelayLetter.java, relay/public/letter.js)."""
    return hashlib.sha256(b64(hmac.new(root, b'door', 'sha256').digest()).encode()).hexdigest()


def private(path, text):
    fd = os.open(path, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600)
    with os.fdopen(fd, 'w') as f:
        f.write(text)


def tell_relay(url, value):
    if url.startswith('http://127.0.0.1'):
        private(RELAY / '.dev.vars', f'DOOR={value}\n')
        return
    subprocess.run(['npx', 'wrangler', 'secret', 'put', 'DOOR'], cwd=RELAY, input=value, text=True, check=True)


def main(out, url):
    url = url.rstrip('/')
    if not re.fullmatch(r'https://[a-z0-9.-]+|http://127\.0\.0\.1:\d+', url):
        sys.exit('Il faut l\'adresse du relais, donnée par « npm run deploy » : https://…')
    root = secrets.token_bytes(32)
    tell_relay(url, door(root))
    private(out, json.dumps({'url': url, 'key': b64(root)}))
    print('Nouvelle clé prête. Envoi à la télé…')


if __name__ == '__main__':
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    main(*sys.argv[1:])
