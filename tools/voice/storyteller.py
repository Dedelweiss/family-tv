#!/usr/bin/env python3
"""Makes the storyteller of Loups-garous: a voice described in words, then the same voice for every sentence.

  uv run --python 3.12 --with mlx-audio --with soundfile tools/voice/storyteller.py [name ...]

On an Apple silicon Mac, everything stays on the machine. The first run downloads two models of about 3 GB each
(Qwen3-TTS, Apache 2.0). Names redo only those sentences; "voice" invents the voice again.
"""
import difflib
import pathlib
import re
import subprocess
import sys
import tempfile

import mlx.core as mx
import numpy as np
import soundfile as sf
from mlx_audio.stt.utils import load_model as load_ear
from mlx_audio.tts.utils import load_model

ROOT = pathlib.Path(__file__).resolve().parents[2]
ASSETS = ROOT / 'launcher/app/src/main/assets'
OUT = ASSETS / 'voice'
SAMPLE = pathlib.Path(__file__).with_name('storyteller.wav')
SAMPLE_TEXT = ('La nuit tombe sur le village. Gardez votre téléphone en main, et fermez les yeux. '
               'Les loups-garous ouvrent les yeux, se reconnaissent, et choisissent ensemble leur victime.')
LOOK = ("Un vieux conteur français d'environ soixante-dix ans, voix d'homme très grave, chaude et un peu rocailleuse, "
        "qui raconte une histoire inquiétante au coin du feu. Débit lent, longues pauses, ton mystérieux et complice, "
        "accent français de France naturel.")
MODEL = 'mlx-community/Qwen3-TTS-12Hz-1.7B-%s-8bit'
EAR = 'mlx-community/whisper-large-v3-turbo-asr-fp16'
AAC = ['-ac', '1', '-ar', '44100', '-c:a', 'aac', '-b:a', '64k']


def lines():
    for line in (ASSETS / 'conteur.txt').read_text().splitlines():
        if ' = ' in line and not line.startswith('#'):
            yield line.split(' = ', 1)


def sound(model, **how):
    return np.concatenate([np.zeros(1)] + [np.array(r.audio) for r in model.generate(lang_code='french', **how)])


def never_mute(model):
    """Left alone, the model ends some short sentences before the first sound: it may not stop during half a second."""
    sample, end = model._sample_token, model.config.talker_config.codec_eos_token_id

    def longer(logits, **how):
        if how.get('suppress_tokens') and len(how.get('generated_tokens') or []) < 6:
            how['suppress_tokens'] = [*how['suppress_tokens'], end]
        return sample(logits, **how)
    model._sample_token = longer
    return model


def plain(text):
    return re.sub(r'[^a-zàâçéèêëîïôûùüœ]+', ' ', text.lower().replace('’', "'")).split()


def heard(ear, path, text):
    """How much of the sentence a listener writes down, 0 to 1."""
    got = ear.generate(str(path), language='fr').text
    return difflib.SequenceMatcher(None, ''.join(plain(text)), ''.join(plain(got))).ratio(), got.strip()


def trim(a, rate):
    """No silence around: the game leaves its own."""
    loud = np.flatnonzero(np.abs(a) > .012)
    return a[max(0, loud[0] - int(.04 * rate)):loud[-1] + int(.25 * rate)] if len(loud) else a


def speak(model, ear, name, text, folder):
    """Several tries: the best understood one is kept, unless it drags."""
    best = None
    for seed in range(5):
        mx.random.seed(seed)
        a = trim(sound(model, text=text, ref_audio=str(SAMPLE), ref_text=SAMPLE_TEXT, temperature=.65), model.sample_rate)
        if len(a) < model.sample_rate * .3:
            continue  # it sometimes says nothing
        raw = f'{folder}/{name}.wav'
        sf.write(raw, a, model.sample_rate)
        score, got = heard(ear, raw, text)
        pace = len(a) / model.sample_rate / (len(text) / 14 + .6)
        mark = score - max(0, pace - 1.7) * .3 - max(0, .55 - pace)
        if best is None or mark > best[0]:
            best = (mark, a, got, pace)
        if mark > .97:
            break
    mark, a, got, pace = best
    sf.write(raw, a, model.sample_rate)
    effect = 'aecho=0.9:0.3:45|80:0.12|0.07,loudnorm=I=-16:TP=-1.5'
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', raw, '-af', effect, *AAC, str(OUT / f'{name}.m4a')], check=True)
    print(f'{name:16} {mark:.2f} pace {pace:.2f}' + ('' if mark > .93 else f'   << {got}'), flush=True)


only = set(sys.argv[1:])
if 'voice' in only or not SAMPLE.exists():
    designer = load_model(MODEL % 'VoiceDesign')
    sf.write(SAMPLE, sound(designer, text=SAMPLE_TEXT, instruct=LOOK, temperature=.7), designer.sample_rate)
    del designer
    only.discard('voice')
voice, listener = never_mute(load_model(MODEL % 'Base')), load_ear(EAR)
with tempfile.TemporaryDirectory() as d:
    for key, sentence in lines():
        if not only or key in only:
            speak(voice, listener, key, sentence, d)
