#!/usr/bin/env python3
"""Makes the small sounds of the games from nothing but arithmetic: no recording, nothing to license.

  uv run --python 3.12 --with numpy --with scipy tools/sounds/make.py [name ...]
"""
import pathlib
import subprocess
import sys

import numpy as np
from scipy.signal import butter, sosfilt

RATE = 44100
OUT = pathlib.Path(__file__).resolve().parents[2] / 'launcher/app/src/main/assets/sounds'
rng = np.random.default_rng(5)


def t(s): return np.arange(int(RATE * s)) / RATE
def noise(s): return rng.uniform(-1, 1, int(RATE * s))
def fall(s, tau): return np.exp(-t(s) / tau)
def band(a, low, high): return sosfilt(butter(2, [low, high], 'band', fs=RATE, output='sos'), a)
def low(a, f): return sosfilt(butter(2, f, 'low', fs=RATE, output='sos'), a)
def high(a, f): return sosfilt(butter(2, f, 'high', fs=RATE, output='sos'), a)


def glide(f0, f1, s, tau=None):
    """A tone that slides from one pitch to the other."""
    x = t(s)
    f = f1 + (f0 - f1) * np.exp(-x / tau) if tau else np.linspace(f0, f1, len(x))
    return np.sin(2 * np.pi * np.cumsum(f) / RATE)


def ring(partials, s):
    """Struck wood, stone or metal: each partial is (pitch, loudness, how long it lasts)."""
    return sum(a * np.sin(2 * np.pi * f * t(s)) * fall(s, d) for f, a, d in partials)


def mix(*parts):
    """(start in seconds, sound) laid over each other."""
    n = max(int(RATE * at) + len(a) for at, a in parts)
    out = np.zeros(n)
    for at, a in parts:
        i = int(RATE * at)
        out[i:i + len(a)] += a
    return out


def room(a, s=.35, wet=.2):
    """A little echo, so that nothing sounds glued to the speaker."""
    tail = low(noise(s) * fall(s, s / 5), 5200)
    wetted = np.convolve(np.concatenate([a, np.zeros(int(RATE * s))]), tail)[:len(a) + int(RATE * s)]
    return np.concatenate([a, np.zeros(int(RATE * s))]) + wet * wetted / (np.abs(wetted).max() + 1e-9) * np.abs(a).max()


def swell(s, rise): return np.minimum(1, t(s) / rise)


def note(f, s=.5, d=.16):
    """A mallet on a wooden bar."""
    return ring([(f, 1, d), (f * 3.93, .28, d * .35), (f * 9.2, .1, d * .12)], s)


def tune(pitches, gap, s=.6, d=.2): return mix(*[(i * gap, note(f, s, d)) for i, f in enumerate(pitches)])


def ball(): return ring([(2350, 1, .009), (3920, .7, .006), (6100, .35, .004), (980, .35, .012)], .09) + .5 * high(noise(.09), 3000) * fall(.09, .0015)
def cue(): return mix((0, ring([(620, 1, .016), (1480, .5, .01)], .12) + .5 * band(noise(.12), 900, 4000) * fall(.12, .006)))
def cushion(): return ring([(128, 1, .05), (236, .5, .03)], .25) + .3 * low(noise(.25), 900) * fall(.25, .02)
def pocket(): return room(mix((0, .8 * ring([(190, 1, .04), (410, .4, .02)], .2)), (.09, .55 * ball()), (.2, .3 * cushion()), (.22, .25 * low(noise(.35), 500) * fall(.35, .12))), .25, .12)


def wood(f=430): return ring([(f, 1, .028), (f * 2.4, .5, .014), (f * 5.1, .25, .006)], .16) + .35 * band(noise(.16), 700, 5000) * fall(.16, .004)
def capture(): return mix((0, wood(520)), (.07, 1.15 * wood(330)), (.13, .3 * wood(610)))
def tile(): return ring([(1750, 1, .012), (3100, .6, .008), (690, .5, .014)], .16) + .4 * high(noise(.16), 2500) * fall(.16, .002)
def card(): return mix((0, .9 * band(noise(.13), 1500, 9000) * np.sin(np.pi * np.minimum(1, t(.13) / .11)) ** 3), (.075, .5 * tile()))
def knock(): return room(tile() + .8 * wood(760), .12, .1)
def step(): return wood(560) * .8


def coin(): return mix((0, ring([(3150, 1, .09), (4720, .7, .07), (7900, .35, .04)], .35)), (.07, ring([(3540, .9, .11), (5300, .6, .08)], .28)))
def build(): return mix((0, wood(300)), (.13, wood(330)), (.26, 1.2 * wood(260)))


def pong(): return ring([(660, 1, .045), (1320, .3, .02)], .18)
def lose_life(): return glide(420, 130, .45) * fall(.45, .16) + .3 * glide(210, 65, .45) * fall(.45, .2)
def bonus(): return tune([784, 1047, 1319], .06, .4, .1)


def land(): return ring([(150, 1, .035), (310, .4, .018)], .16) + .25 * low(noise(.16), 1800) * fall(.16, .01)
def slam(): return ring([(92, 1, .09), (180, .5, .05)], .32) + .5 * low(noise(.32), 1500) * fall(.32, .025)
def turn(): return .5 * ring([(880, 1, .012), (1760, .3, .006)], .07)
def line(): return mix((0, .5 * band(noise(.3), 1800, 9000) * fall(.3, .07)), (0, tune([659, 988], .05, .45, .13)))
def four(): return room(mix((0, .6 * slam()), (.02, tune([523, 659, 784, 1047, 1319], .055, .7, .22))), .4, .16)


def flag(): return mix((0, .6 * band(noise(.12), 900, 5000) * fall(.12, .02)), (.05, wood(700)))
def dig(): return band(noise(.14), 350, 2600) * fall(.14, .025) * swell(.14, .004)
def boom():
    body = low(noise(1.5), 420) * fall(1.5, .34) * 2.6 + glide(95, 34, 1.5, .12) * fall(1.5, .3)
    return room(np.tanh(2.2 * (body + .5 * noise(1.5) * fall(1.5, .02))), .6, .2)


def match(): return tune([784, 1175], .075, .5, .16)
def miss(): return tune([392, 330], .11, .4, .1) * .8
def win(): return room(tune([523, 659, 784, 1047, 784, 1047, 1319], .095, .9, .28), .5, .18)
def lose(): return room(tune([440, 415, 392, 330], .16, .8, .24), .5, .18)
def tick(): return .45 * ring([(1250, 1, .008), (2500, .3, .004)], .05)
def tock(): return ring([(980, 1, .016), (490, .5, .03), (2300, .25, .006)], .1)
def rush(): return room(mix((0, .8 * bell(392, .5)), (.16, .8 * bell(523, .5)), (.32, bell(659, .7)), (0, .35 * band(noise(.6), 500, 4000) * np.linspace(0, 1, int(RATE * .6)) ** 2)), .3, .15)
def timeup(): return room(mix((0, bell(262, .9)), (.2, .9 * bell(196, 1.2))), .5, .2)
def ok(): return .7 * mix((0, note(660, .2, .05)), (.05, note(990, .25, .07)))


def neigh():
    """A horse sent back to its stable."""
    s = 1.05
    f = np.interp(t(s), [0, .12, .5, s], [620, 1150, 900, 420]) * (1 + .07 * np.sin(2 * np.pi * np.interp(t(s), [0, s], [13, 9]) * t(s)))
    return room(mix((0, level(voiced(f, s, [(1100, 1), (1900, .8), (3100, .5)], .35)) * swell(s, .05) * fall(s, .5)), (1.0, .35 * low(noise(.3), 1400) * fall(.3, .07))), .3, .15)


def shell():
    """A shell on its way: a shot far off, then a whistle that comes down."""
    s = .85
    whistle = glide(1900, 760, s) * np.sin(np.pi * t(s) / s) ** 1.5 * .28 + band(noise(s), 900, 2600) * np.sin(np.pi * t(s) / s) * .16
    return mix((0, .9 * low(noise(.4), 300) * fall(.4, .07) * 2), (0, whistle))


def splash():
    s = 1.1
    drops = mix(*[(rng.uniform(.18, .85), rng.uniform(.05, .16) * glide(f, f * 1.7, .06) * fall(.06, .018)) for f in rng.uniform(500, 1500, 16)], (s - .01, np.zeros(441)))
    return room(mix((0, band(noise(s), 300, 5200) * fall(s, .2) * swell(s, .03)), (0, .8 * glide(170, 70, .3) * fall(.3, .08)), (0, drops)), .3, .12)


def sunk(): return mix((0, boom()), (.75, .55 * splash()), (1.0, .35 * mix(*[(i * .09, glide(260 + 40 * (i % 3), 520, .08) * fall(.08, .03)) for i in range(9)])))


# ---------------------------------------------------------------- the werewolves

def voiced(f, s, formants, rough=.0):
    """A throat: a buzzing tone through the shapes of a mouth. f is the pitch at each instant."""
    phase = 2 * np.pi * np.cumsum(f * (1 + rough * low(noise(s), 60)[:len(f)] * 8)) / RATE
    buzz = sum(np.sin(k * phase) / k ** 1.1 for k in range(1, 26))
    return sum(g * band(buzz, c * .86, c * 1.16) for c, g in formants)


def howl(pitch=1.0, s=2.3):
    x = t(s) / s
    f = pitch * np.interp(x, [0, .14, .3, .62, 1], [300, 520, 640, 610, 390]) * (1 + .012 * np.sin(2 * np.pi * 5.2 * t(s)) * x)
    env = np.interp(x, [0, .1, .3, .7, 1], [0, .6, 1, .8, 0])
    return (np.sin(2 * np.pi * np.cumsum(f) / RATE) + .4 * voiced(f, s, [(640, 1), (1150, .5)])) * env


def growl(s=.75):
    x = t(s) / s
    f = np.interp(x, [0, .5, 1], [72, 96, 70])
    flutter = .55 + .45 * np.sin(2 * np.pi * np.cumsum(27 + 6 * x) / RATE)
    return (voiced(f, s, [(320, 1), (760, .8), (1500, .4)], .5) + .35 * band(noise(s), 200, 1800)) * flutter * np.sin(np.pi * x) ** .6


def level(a, peak=1): return a / (np.abs(a).max() + 1e-9) * peak


def wolves():
    snap = level(mix((0, tile()), (0, .8 * slam()), (.02, .8 * band(noise(.22), 700, 6000) * fall(.22, .05))))
    rip = band(noise(.4), 1200, 7500) * np.sin(np.pi * t(.4) / .4) ** 2 * (.6 + .4 * np.sign(np.sin(2 * np.pi * 34 * t(.4))))
    return room(mix((0, .75 * level(growl(.95))), (.9, snap), (1.0, .5 * level(rip)), (1.32, .55 * level(howl(1, 2.1)))), .7, .28)


def poison():
    bubbles = mix(*[(at, rng.uniform(.3, .9) * glide(f, f * 2.1, .11) * fall(.11, .035)) for at, f in zip(np.sort(rng.uniform(.45, 2.0, 26)), rng.uniform(190, 620, 26))])
    cork = mix((0, glide(300, 900, .05) * fall(.05, .02)), (.01, .5 * wood(900)))
    fizz = high(noise(1.7), 4500) * np.sin(np.pi * t(1.7) / 1.7) * .16
    return room(mix((0, cork), (0, bubbles), (.5, fizz), (1.75, .5 * glide(500, 90, .8) * fall(.8, .3))), .5, .22)


def bell(f=196, s=2.6): return ring([(f * .5, .5, 1.3), (f, 1, .9), (f * 1.19, .7, .7), (f * 1.5, .45, .5), (f * 2, .6, .45), (f * 2.74, .3, .25), (f * 4.1, .18, .1)], s)
def vote(): return room(mix((0, bell()), (1.1, .85 * bell())), .8, .25)


def taken():
    """The night, without a word about who."""
    wind = band(noise(2.6), 180, 900) * np.sin(np.pi * t(2.6) / 2.6) ** 2 * .9
    return room(mix((0, wind), (.1, .7 * bell(147, 2.4)), (1.3, .4 * glide(420, 110, .9) * fall(.9, .35))), .8, .35)


def shot():
    crack = np.tanh(4 * noise(.5) * fall(.5, .012)) + low(noise(.5), 260) * fall(.5, .09) * 2.4
    echo = low(crack, 1400)
    return room(mix((0, .4 * wood(1200)), (.55, crack), (.88, .3 * echo), (1.25, .14 * echo)), .8, .3)


def love():
    falling = tune([784, 740, 659, 587, 494, 440], .15, .9, .3)
    crack = mix((0, .8 * tile()), (.03, .5 * tile()), (.05, .4 * high(noise(.12), 2500) * fall(.12, .02)))
    return room(mix((0, level(crack, .7)), (.25, level(falling, .8))), .7, .26)


def rust():
    s = .5
    scrape = band(noise(s), 2200, 8000) * np.sin(np.pi * t(s) / s) ** 2
    clang = ring([(1130, 1, .3), (1840, .8, .25), (2970, .6, .16), (4410, .4, .1)], 1.2)
    return room(mix((0, .5 * scrape), (.45, .8 * clang), (.5, .3 * scrape)), .5, .2)


def crackle(s, density):
    sparks = mix(*[(at, rng.uniform(.15, 1) ** 2 * band(noise(.03), 900, 7000) * fall(.03, .004)) for at in rng.uniform(0, s - .05, int(s * density))], (s - .01, np.zeros(441)))
    return sparks


def pyre():
    s = 2.9
    roar = low(noise(s), 380) * swell(s, 1.4) * np.minimum(1, (s - t(s)) / .5) * 1.7
    whoosh = band(noise(.6), 300, 2600) * np.sin(np.pi * t(.6) / .6) ** 2 * .7
    return room(mix((0, whoosh), (0, roar), (.1, 1.3 * crackle(s - .1, 34))), .3, .1)


def guillotine():
    """A drum, the rope let go, the steel."""
    drum = mix(*[(i * .062, (.25 + .5 * i / 19) * (glide(190, 120, .1) * fall(.1, .03) + .5 * noise(.1) * fall(.1, .012))) for i in range(20)])
    slide = band(noise(.22), 1800, 7500) * t(.22) / .22 * .8
    steel = ring([(1480, .5, .3), (2690, .5, .22), (4350, .4, .14)], .9)
    return room(mix((0, drum), (1.18, slide), (1.38, 1.3 * slam()), (1.38, .5 * steel)), .5, .2)


def catapult():
    creak = voiced(np.interp(t(.95), [0, .95], [70, 140]), .95, [(600, 1), (1400, .8)], .4) * (.5 + .5 * np.sign(np.sin(2 * np.pi * 21 * t(.95)))) * swell(.95, .3)
    twang = ring([(82, 1, .16), (164, .7, .12), (331, .4, .07)], .6)
    away = glide(520, 1750, 1.05) * np.sin(np.pi * t(1.05) / 1.05) ** 1.4 * .4
    return room(mix((0, .5 * level(creak)), (1.12, 1.1 * twang + .6 * np.pad(slam(), (0, len(twang) - len(slam())))), (1.2, away), (2.35, .3 * note(2093, .6, .2))), .4, .18)


def turned():
    """It was a werewolf."""
    return room(mix((0, .9 * low(noise(.5), 700) * fall(.5, .1)), (.05, .8 * level(growl(.8))), (.55, .7 * level(howl(1.06, 1.5)))), .6, .3)


def innocent():
    """It was not."""
    return room(mix((0, .6 * low(noise(.5), 900) * fall(.5, .1)), (.3, .7 * tune([880, 698, 587, 440], .2, 1, .32)), (.3, .25 * bell(220, 1.6))), .7, .3)


# ---------------------------------------------------------------- special cards, squares and crates

def thunder():
    s = 1.5
    crack = high(noise(.25), 1200) * fall(.25, .03)
    roll = low(noise(s), 260) * fall(s, .42) * (1 + .5 * np.sin(2 * np.pi * 7 * t(s)))
    return room(mix((0, .8 * level(crack)), (.03, level(roll)), (.12, .5 * level(crack))), .5, .2)


def baa():
    s = .85
    f = np.interp(t(s), [0, .1, .6, s], [430, 520, 480, 390]) * (1 + .045 * np.sin(2 * np.pi * 8.5 * t(s)))
    return room(level(voiced(f, s, [(850, 1), (1500, .7), (2600, .4)], .2)) * swell(s, .04) * np.minimum(1, (s - t(s)) / .2) * (.75 + .25 * np.sin(2 * np.pi * 8.5 * t(s))), .25, .12)


def wind():
    s = 1.6
    a, x = noise(s), np.sin(np.pi * t(s) / s)
    return level(band(a, 250, 900) * (1 - x) + band(a, 700, 2600) * x) * x * (.8 + .2 * np.sin(2 * np.pi * 5 * t(s)))


def boing(): return ring([(150, .4, .1)], .7) + glide(190, 520, .7, .12) * fall(.7, .16) * (1 + .5 * np.sin(2 * np.pi * 22 * t(.7)))
def squelch(): return mix((0, level(band(noise(.3), 200, 1100) * np.sin(np.pi * t(.3) / .3) ** 2)), (.14, .7 * glide(120, 330, .16) * fall(.16, .06)), (.3, .4 * glide(260, 520, .07) * fall(.07, .02)))
def sonar(): return room(mix((0, ring([(1180, 1, .28), (2360, .12, .1)], .9)), (.55, .45 * ring([(1180, 1, .28)], .9))), .6, .35)
def drink(): return mix(*[(i * .07, glide(300 + 55 * i, 520 + 80 * i, .09) * fall(.09, .035)) for i in range(7)], (.5, .7 * tune([784, 1047, 1568], .06, .5, .14)))


SOUNDS = {f.__name__: f for f in (ball, cue, cushion, pocket, wood, capture, tile, card, knock, neigh, step, coin, build, pong, lose_life, bonus, land, slam, turn, line, four,
                                  flag, dig, boom, match, miss, win, lose, tick, ok, shell, splash, sunk, wolves, taken, poison, pyre, guillotine, catapult, turned, innocent, shot, love, rust, thunder, baa, wind, boing, squelch, sonar, drink, tock, rush, timeup)}
SOUNDS['lifelost'] = SOUNDS.pop('lose_life')
SOUNDS['night'] = lambda: room(mix((0, .7 * level(howl(.92, 2.6))), (.9, .35 * level(howl(1.18, 2.2)))), .9, .35)
PEAK = {'tick': .3, 'tock': .5, 'rush': .7, 'timeup': .7, 'ok': .4, 'step': .45, 'turn': .3, 'land': .55, 'card': .5, 'tile': .55, 'knock': .6, 'neigh': .55, 'dig': .5, 'pong': .5, 'match': .6, 'miss': .5, 'night': .5}

OUT.mkdir(exist_ok=True)
for name, make in SOUNDS.items():
    if len(sys.argv) > 1 and name not in sys.argv[1:]:
        continue
    a = level(make(), PEAK.get(name, .8))
    edge = min(len(a) // 4, 400)
    a[-edge:] *= np.linspace(1, 0, edge)
    raw = (a * 32767).astype('<i2').tobytes()
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 's16le', '-ar', str(RATE), '-ac', '1', '-i', '-', '-c:a', 'aac', '-b:a', '80k', str(OUT / f'{name}.m4a')], input=raw, check=True)
    print(f'{name:9} {len(a) / RATE:.2f} s')
