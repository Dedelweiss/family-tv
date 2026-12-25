"""The cards of Loups-garous, one figure each. Loaded by render.py, whose helpers it uses."""
import math
from __main__ import CREAM, GOLD, INK, RED, SLATE, WOOD, ball, box, mat, pipe, ring, solid, tube

BRASS = dict(rough=.25, metal=.9)


def foot(color='12392F'):
    tube(0, 0, 0, .66, .62, .12, mat(color), .03, 64)
    ring(0, 0, .12, .6, .02, mat(GOLD, **BRASS))


def head(fur, light, eye, glow=3.0, ear=.34, snout=.34, teeth=0, nose=INK, frown=.4):
    """A wolf, a cub or a fox, looking at you: muzzle, cheeks, ears and eyes that shine."""
    f, l = mat(fur, .6), mat(light, .6)
    tube(0, .08, .1, .46, .3, .42, f, .08)
    ball(0, 0, .82, .46, f, (1, .88, .95))
    for s in (-1, 1):
        ball(s * .27, -.1, .68, .24, l, (1, .8, .95))
        for k in range(3):
            tube(s * (.44 + .02 * k), .02, .52 + .13 * k, .09, 0, .24, f, 0, 12, (0, s * 2.1, 0))
        solid([(s * .1, 1.12), (s * .43, 1.0), (s * .36, 1.12 + ear * 1.25)], .16, f, .02, .04)
        solid([(s * .18, 1.13), (s * .36, 1.07), (s * .33, 1.1 + ear * .85)], .04, l, -.08, .01)
        ball(s * .17, -.36, .9, .075, mat(eye, .1, 0, glow), (1, .6, .8))
        ball(s * .17, -.41, .9, .03, mat(INK, .1), (.6, .5, 1.2))
        box(s * .18, -.38, .955, .22, .08, .055, f, .02, (0, -s * frown, 0))
    ball(0, -.38, .68, .2, l, (.85, snout * 4, .72))
    ball(0, -.38 - snout * .62, .76, .075, mat(nose, .15), (1.2, .8, .8))
    for k in range(teeth):
        x = (k - (teeth - 1) / 2) * .075
        tube(x, -.4 - snout * .42 + abs(x) * .5, .44, 0, .032, .13, mat('FFF8E8', .2), 0, 10)


def wolf(_):
    foot()
    head('5B6B73', 'B9C2C0', 'FFC765', teeth=2)


def bigwolf(_):
    foot('5A1710')
    head('2B2A33', '6E5A5E', 'FF4A26', 5, .42, .42, 6)


def father(_):
    foot('24401F')
    head('4B4A3A', '8C9A62', '9BE85A', 5, .36, .38, 4)
    for k in (-.09, .1):
        tube(k, -.6, .3, .012, .03, .2, mat('9BE85A', .1, 0, 1.2), 0, 12)
        ball(k, -.6, .3, .032, mat('9BE85A', .1, 0, 1.2))
    tube(0, .02, 1.2, .2, .24, .14, mat(GOLD, **BRASS), .01, 6)
    for a in range(6):
        ball(.22 * math.cos(a * math.pi / 3), .02 + .22 * math.sin(a * math.pi / 3), 1.37, .04, mat(RED, .1))


def whitewolf(_):
    foot('33474F')
    head('F4F1E8', 'FFFFFF', '57C4FF', 5, .38, .36, 3)


def child(_):
    foot('3C6B3A')
    head('9A6A44', 'E3C39A', '3A2418', 0, .28, .22, frown=-.3)
    for s in (-1, 1):
        ball(s * .15, -.44, .925, .02, mat('FFFFFF', .1, 0, 2))
    for a in range(7):
        t = math.pi * (.12 + .76 * a / 6)
        ball(.4 * math.cos(t), -.12, .86 + .4 * math.sin(t), .1, mat('6FA84B' if a % 2 else '4E8A3A', .5), (.55, .3, 1), (0, math.pi / 2 - t, 0))


def fox(_):
    foot()
    head('E0702A', 'FFF0DC', '3A2418', 0, .4, .36, frown=.2)


def goat(_):
    foot()
    w, c = mat('F3EADB', .6), mat('C9A98A', .5)
    tube(0, .08, .1, .4, .26, .42, w, .08)
    ball(0, 0, .86, .38, w, (.82, .8, 1.1))
    ball(0, -.3, .66, .22, w, (.8, .9, 1))
    ball(0, -.47, .66, .1, c, (1.1, .5, .7))
    for s in (-1, 1):
        ball(s * .43, .02, .86, .2, w, (1, .4, .45), (0, s * .45, 0))
        pipe([(s * .14, 0, 1.16), (s * .24, .1, 1.5), (s * .5, .26, 1.46), (s * .56, .24, 1.16)], .085, mat('6B4A35', .4), [1, .9, .65, .2])
        ball(s * .17, -.29, .95, .06, mat(GOLD, .1), (1, .6, .8))
        box(s * .17, -.335, .935, .07, .02, .025, mat(INK), .005)
    tube(0, -.34, .22, 0, .12, .3, mat('FFFFFF', .7), .02, 20)


def bear(_):
    foot('5A3A22')
    f, l = mat('7A4B2C', .7), mat('C99B6B', .6)
    tube(0, .08, .1, .5, .36, .42, f, .1)
    ball(0, 0, .82, .5, f, (1, .85, .92))
    for s in (-1, 1):
        ball(s * .36, .04, 1.2, .17, f, (1, .6, 1))
        ball(s * .36, -.05, 1.2, .1, l, (1, .5, 1))
        ball(s * .18, -.39, .94, .05, mat(INK, .1))
    ball(0, -.38, .7, .24, l, (1, .8, .78))
    ball(0, -.58, .78, .08, mat(INK, .15), (1.25, .7, .85))
    ring(0, .02, .42, .4, .035, mat(GOLD, **BRASS))
    for k in range(4):
        ring(.42 + .08 * k, -.1 - .04 * k, .36 - .09 * k, .055, .018, mat('B9C2C0', .25, .9), (1.57 if k % 2 else .3, 0, .6))


def villager(_):
    foot()
    s, b = mat('E9C46A', .75), mat(RED, .5)
    tube(0, 0, .3, .72, .66, .06, s, .03, 64)
    for r in (.7, .56):
        ring(0, 0, .36, r, .018, mat('C99A3F', .8))
    tube(0, 0, .34, .4, .33, .38, s, .1, 64)
    tube(0, 0, .37, .41, .395, .12, b, .02, 64)
    tube(0, 0, .1, .2, .2, .22, mat(WOOD, .6), .02)
    for k in (-1, 0, 1):
        pipe([(.2 + .02 * k, -.38, .42), (.36 + .07 * k, -.42, .72 + .04 * k)], .014, mat('C9A23A', .8))
        ball(.37 + .075 * k, -.42, .76 + .04 * k, .045, mat('F0D27A', .7), (.6, .6, 1.7), (0, .4, 0))


def seer(_):
    foot('4A3A8C')
    tube(0, 0, .12, .42, .24, .22, mat(GOLD, **BRASS), .03, 8)
    ring(0, 0, .37, .28, .04, mat(GOLD, **BRASS))
    ball(0, 0, .86, .5, mat('8C7BF0', .04, 0, .55))
    ball(-.2, -.4, 1.06, .1, mat('FFFFFF', .05, 0, 3), (1, .4, .7))
    solid([(.0 + (.17 if k % 2 == 0 else .07) * math.sin(k * math.pi / 4), .82 + (.17 if k % 2 == 0 else .07) * math.cos(k * math.pi / 4)) for k in range(8)], .03, mat('FFE27A', .1, 0, 4), -.5, 0)


def witch(_):
    foot('3E2A55')
    for x, c, h in ((-.28, '5FCB5A', 0), (.3, '9A4AE0', .12)):
        ball(x, -.05, .42, .29, mat(c, .05, 0, .7))
        tube(x, -.05, .62, .1, .085, .32 + h, mat(c, .05, 0, .35), .02)
        ring(x, -.05, .95 + h, .09, .025, mat(CREAM))
        tube(x, -.05, .95 + h, .075, .085, .13, mat('B0794A', .8), .02)
        ball(x - .11, -.28, .52, .045, mat('FFFFFF', .05, 0, 3))
    solid([(-.28 + .09 * math.sin(t / 3), .37 + .09 * math.cos(t / 3)) for t in range(19)], .02, mat(CREAM), -.345, 0)


def hunter(_):
    foot('3C5A2A')
    pipe([(-.5, -.1, 1.15), (-.42, -.1, .62), (0, -.1, .36), (.42, -.1, .62), (.5, -.1, 1.02)], .2, mat('E8DCC0', .3), [.22, .42, .6, .8, 1.05])
    tube(.5, -.1, 1.0, .21, .27, .1, mat(GOLD, **BRASS), .02)
    tube(.5, -.1, 1.085, .2, .22, .03, mat(INK), 0)
    tube(-.5, -.1, 1.12, .05, .07, .12, mat(GOLD, **BRASS), .01)
    pipe([(-.46, -.1, .95), (-.2, -.3, .98), (.2, -.3, .98), (.47, -.1, .9)], .025, mat(RED, .5))
    ring(-.17, -.1, .44, .15, .03, mat(GOLD, **BRASS), (0, 1.1, 0))
    ring(.2, -.1, .46, .185, .03, mat(GOLD, **BRASS), (0, -1.1, 0))


def cupid(_):
    foot('7A2036')
    pts = []
    for k in range(40):
        t = 2 * math.pi * k / 40
        pts.append((.036 * 16 * math.sin(t) ** 3, .78 + .036 * (13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t))))
    solid(pts, .34, mat('E8334A', .15), 0, .13)
    a, g = (-.78, -.32, .42), (.78, .32, 1.16)
    pipe([a, (0, 0, .79), g], .032, mat(GOLD, **BRASS))
    tube(.8, .33, 1.06, .11, 0, .24, mat(GOLD, **BRASS), .01, 4, (0, 1.05, .38))
    for k in range(3):
        for s in (-1, 1):
            box(a[0] + .07 * k, a[1] + .03 * k, a[2] + .035 * k + s * .05 - .02, .1, .02, .1, mat(CREAM), .005, (0, s * .7 - .4, 0))


def girl(_):
    foot()
    tube(0, 0, .12, .46, .52, .07, mat(GOLD, **BRASS), .02, 64)
    ring(.6, 0, .24, .13, .03, mat(GOLD, **BRASS), (1.57, 0, 0))
    tube(0, 0, .19, .2, .18, .72, mat('FFF4E0', .4), .04)
    for a, d in ((-.8, .3), (.5, .2), (-1.9, .4)):
        pipe([(.17 * math.cos(a), .17 * math.sin(a), .9), (.205 * math.cos(a), .205 * math.sin(a), .9 - d)], .035, mat('FFF4E0', .4))
    tube(0, 0, .9, .012, .012, .1, mat(INK), 0, 8)
    ball(0, 0, 1.13, .13, mat('FFB640', .2, 0, 7), (.75, .75, 1.5))
    tube(0, 0, 1.2, .085, 0, .25, mat('FF8A26', .2, 0, 6), 0)


def thief(_):
    foot()
    ball(0, .02, .5, .5, mat('B98A55', .8), (1, .9, .85))
    tube(0, .02, .84, .24, .13, .14, mat('B98A55', .8), .04)
    ring(0, .02, .99, .13, .035, mat(RED, .6))
    tube(0, .02, .98, .12, .27, .2, mat('B98A55', .8), .04, 14)
    solid([(-.36, .56), (-.3, .67), (0, .62), (.3, .67), (.36, .56), (.26, .43), (.08, .47), (0, .53), (-.08, .47), (-.26, .43)], .1, mat(INK, .3), -.44, .03)
    for s in (-1, 1):
        ball(s * .18, -.5, .555, .06, mat('FFFFFF', .1, 0, 1.4), (1, .4, .6))
        ball(s * .18, -.525, .555, .024, mat(INK, .1))


def saviour(_):
    foot('1E4F7A')
    out = [(-.5, 1.32), (0, 1.42), (.5, 1.32), (.48, .8), (.3, .4), (0, .16), (-.3, .4), (-.48, .8)]
    solid(out, .16, mat(GOLD, **BRASS), 0, .04)
    solid([(x * .84, .8 + (z - .8) * .84) for x, z in out], .1, mat('2E86D1', .2), -.07, .03)
    box(0, -.14, .42, .13, .05, .78, mat(CREAM), .015)
    box(0, -.145, .86, .52, .05, .13, mat(CREAM), .015)


def elder(_):
    foot()
    box(0, .05, .14, 1.0, .72, .2, mat('7A2E24', .5), .03, (0, 0, .12))
    box(.02, .03, .17, .97, .7, .14, mat('F3E6C8', .8), .01, (0, 0, .12))
    box(-.02, .05, .34, .9, .64, .17, mat('1F5A52', .5), .03, (0, 0, -.14))
    box(0, .03, .365, .88, .62, .12, mat('F3E6C8', .8), .01, (0, 0, -.14))
    for s in (-1, 1):
        ring(s * .23, -.2, .74, .19, .032, mat(GOLD, **BRASS), (1.4, 0, 0))
        tube(s * .23, -.2, .73, .175, .175, .02, mat('CFEFF0', .03, 0, .25), 0, 48, (1.4, 0, 0))
        pipe([(s * .42, -.2, .76), (s * .46, .1, .74), (s * .45, .36, .56)], .022, mat(GOLD, **BRASS))
    pipe([(-.06, -.21, .78), (0, -.22, .82), (.06, -.21, .78)], .024, mat(GOLD, **BRASS))


def fool(_):
    foot('5A2A6A')
    for s, c in ((-1, 'EF4A26'), (1, '3AA893')):
        pipe([(s * .1, 0, .42), (s * .34, 0, .98), (s * .62, -.02, .98), (s * .7, -.04, .66)], .25, mat(c, .45), [1.1, 1, .6, .15])
        ball(s * .7, -.05, .56, .1, mat(GOLD, **BRASS))
    pipe([(0, .06, .5), (0, .02, 1.05), (.02, -.14, 1.3), (.04, -.36, 1.24)], .25, mat('FFC765', .45), [1.1, .95, .5, .15])
    ball(.04, -.42, 1.17, .1, mat(GOLD, **BRASS))
    tube(0, 0, .14, .43, .41, .26, mat('7A5FE0', .4), .05, 64)
    for a in range(5):
        ball(.42 * math.cos(-.4 - a * .58), .42 * math.sin(-.4 - a * .58), .27, .055, mat(GOLD, **BRASS))


def raven(_):
    foot()
    b, h = mat('1B2230', .28), mat('3A4660', .25)
    ball(0, .05, .55, .38, b, (.82, 1.05, 1), (.4, 0, 0))
    ball(0, -.16, 1.02, .27, b)
    tube(0, -.46, .92, .1, 0, .36, mat('E8A93A', .3), .01, 20, (1.72, 0, 0))
    for s in (-1, 1):
        ball(s * .13, -.36, 1.09, .055, mat('FF5A2A', .1, 0, 3))
        ball(s * .33, .12, .58, .3, h, (.3, 1.25, 1), (.55, 0, s * .12))
        pipe([(s * .13, 0, .3), (s * .13, -.04, .13)], .03, mat('E8A93A', .4))
    solid([(-.16, .2), (.16, .2), (.24, .62), (-.24, .62)], .07, b, .46, .02)


def knight(_):
    foot()
    ball(0, 0, .16, .52, mat(SLATE, .85), (1, .9, .62))
    ball(.3, -.2, .16, .26, mat('44596A', .85), (1, 1, .7))
    r = mat('B4643A', .7, .35)
    solid([(-.09, .36), (.09, .36), (.1, 1.12), (-.1, 1.12)], .06, mat('A9B4B8', .35, .85), 0, .02)
    for x, z, s in ((.03, .98, .07), (-.04, .72, .06), (.05, .55, .05), (-.05, 1.05, .04)):
        ball(x, -.03, z, s, r, (1, .25, 1.4))
    box(0, 0, 1.1, .5, .12, .09, mat(GOLD, **BRASS), .03)
    tube(0, 0, 1.18, .05, .05, .26, mat('5A2A1A', .7), .01)
    ball(0, 0, 1.49, .08, mat(GOLD, **BRASS))


def piper(_):
    foot('1F5A52')
    a, b = (-.62, -.05, .34), (.6, -.05, 1.2)
    at = lambda t: tuple(p + (q - p) * t for p, q in zip(a, b))
    pipe([a, at(.5), b], .1, mat('B0794A', .35))
    for t in (0, .22, .86, 1):
        x, y, z = at(t)
        ball(x, y, z, .118, mat(GOLD, **BRASS), (.5, 1, 1), (0, -.61, 0))
    for t in (.34, .45, .56, .67):
        x, y, z = at(t)
        ball(x - .035, y - .07, z + .05, .035, mat(INK))
    for x, z, k in ((-.36, 1.0, 1), (.28, .36, .85)):
        ball(x, -.3, z, .1 * k, mat('FFC765', .15, 0, 1.2), (1.2, .6, .85), (0, -.4, 0))
        box(x + .1 * k, -.3, z, .03, .03, .36 * k, mat('FFC765', .15, 0, 1.2), .005)
        box(x + .17 * k, -.3, z + .3 * k, .16 * k, .03, .06, mat('FFC765', .15, 0, 1.2), .005, (0, .5, 0))


def angel(_):
    foot('8FB7C9')
    w = mat('FFFFFF', .5)
    for s in (-1, 1):
        for k in range(5):
            t = .25 + .32 * k
            ball(s * (.12 + .3 * math.sin(t)), .06, .62 + .32 * math.cos(t), .3 - .025 * k, w, (.34, .22, 1), (0, s * t, 0))
    tube(0, -.02, .12, .27, .1, .72, mat('FFF0C8', .3), .05)
    ball(0, -.04, .95, .17, mat('F2C9A0', .5))
    ring(0, -.04, 1.26, .2, .035, mat('FFD84A', .1, 0, 5), (.25, 0, 0))


def captain(_):
    foot('7A2036')
    for s in (-1, 1):
        solid([(s * .02, 1.0), (s * .24, 1.0), (s * .36, 1.5), (s * .1, 1.5)], .05, mat(RED, .6), .04, .01)
    tube(0, 0, .55, .4, .4, .12, mat(GOLD, **BRASS), .03, 64, (1.57, 0, 0))
    solid([((.3 if k % 2 == 0 else .13) * math.sin(k * math.pi / 5), .61 + (.3 if k % 2 == 0 else .13) * math.cos(k * math.pi / 5)) for k in range(10)], .07, mat(CREAM, .2), -.08, .015)


CARDS = (villager, wolf, seer, witch, hunter, cupid, girl, thief, saviour, elder, fool, goat, fox, raven, bear, knight,
         child, bigwolf, father, whitewolf, piper, angel, captain)
