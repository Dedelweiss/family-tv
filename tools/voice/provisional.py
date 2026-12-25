#!/usr/bin/env python3
"""Makes the stand-in storyteller of Loups-garous with a Mac voice, and the wind of the night.

  tools/voice/provisional.py [voice]      default: Thomas

For the family only: Apple's voices are not licensed to be published with an app.
"""
import pathlib
import subprocess
import sys
import tempfile
from concurrent.futures import ThreadPoolExecutor

ROOT = pathlib.Path(__file__).resolve().parents[2]
ASSETS = ROOT / 'launcher/app/src/main/assets'
OUT = ASSETS / 'voice'
VOICE = sys.argv[1] if len(sys.argv) > 1 else 'Thomas'
AAC = ['-ac', '1', '-ar', '44100', '-c:a', 'aac', '-b:a', '64k']


def lines():
    for line in (ASSETS / 'conteur.txt').read_text().splitlines():
        if ' = ' in line and not line.startswith('#'):
            yield line.split(' = ', 1)


def speak(item):
    name, text = item
    with tempfile.TemporaryDirectory() as d:
        raw = f'{d}/raw.aiff'
        # Slower than usual, with a breath between sentences
        subprocess.run(['say', '-v', VOICE, '-r', '150', '-o', raw, text.replace('. ', '. [[slnc 350]] ')], check=True)
        # A little lower and with the echo of a large room
        effect = 'asetrate=22050*0.94,aresample=44100,aecho=0.9:0.35:55|90:0.18|0.1,loudnorm=I=-16:TP=-1.5'
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', raw, '-af', effect, *AAC, str(OUT / f'{name}.m4a')], check=True)


def wind():
    effect = 'lowpass=f=520,highpass=f=70,tremolo=f=0.1:d=0.55,volume=2.2,afade=t=in:d=1.5,afade=t=out:st=38.5:d=1.5'
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'lavfi', '-i', 'anoisesrc=color=brown:d=40:seed=7:r=44100', '-af', effect, *AAC, str(OUT / 'wind.m4a')], check=True)


OUT.mkdir(exist_ok=True)
with ThreadPoolExecutor(4) as pool:
    list(pool.map(speak, lines()))
wind()
print(len(list(OUT.glob('*.m4a'))), 'sounds in', OUT)
