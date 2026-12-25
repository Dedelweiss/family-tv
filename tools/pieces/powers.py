"""What the special cards, squares and crates of the games do, as objects. Uses the helpers of render.py."""
import math

from __main__ import CREAM, GOLD, INK, PLAYERS, RED, WOOD, ball, box, mat, pipe, ring, solid, tube


def bolt(_):
    zigzag = [(-.12, 1.75), (.62, 1.75), (.26, 1.08), (.68, 1.08), (-.42, 0), (-.08, .8), (-.52, .8)]
    solid(zigzag, .34, mat('FFC43A', .2, 0, .25), 0, .06)
    solid([(x * 1.17 + .0, (z - .87) * 1.1 + .87) for x, z in zigzag], .2, mat('EF4A26', .35), .1, .05)


def potion(_):
    glass, cork = mat('8E6BFF', .06, 0, .35), mat('C98B52', .7)
    ball(0, 0, .56, .56, glass, (1, 1, .96))
    tube(0, 0, 1.0, .2, .16, .34, glass, .03)
    ring(0, 0, 1.34, .19, .05, mat(GOLD, .25, .9))
    tube(0, 0, 1.33, .14, .17, .22, cork, .03)
    for x, z, r in ((-.18, .5, .09), (.12, .78, .06), (.2, .42, .05), (-.05, .28, .045)):
        ball(x, -.5 + abs(x) * .4, z, r, mat('E9DEFF', .1, 0, .6))
    star = [(math.sin(i * math.pi / 5) * (.2 if i % 2 == 0 else .085), .58 + math.cos(i * math.pi / 5) * (.2 if i % 2 == 0 else .085)) for i in range(10)]
    solid(star, .1, mat('FFC43A', .2, 0, .4), -.56, .01)


def sheep(_):
    wool, face = mat('FFF6E8', .8), mat('3A3540', .45)
    for x in (-.32, .3):
        for y in (-.2, .2):
            tube(x, y, 0, .07, .075, .42, face, .02, 24)
    ball(0, 0, .74, .46, wool, (1.25, .95, .95))
    for i in range(34):  # curls, spread like seeds on a sunflower
        z = 1 - 2 * (i + .5) / 34
        a, r = i * 2.39996, math.sqrt(1 - z * z)
        ball(.52 * r * math.cos(a), .4 * r * math.sin(a), .76 + .4 * z, .17, wool)
    ball(.58, -.24, .92, .24, face, (.9, .95, 1.15))
    for i in range(6):
        a = i * math.pi / 3
        ball(.56 + .13 * math.cos(a), -.2 + .1 * math.sin(a), 1.2, .11, wool)
    for way in (-1, 1):
        ball(.58 + way * .25, -.2, 1.0, .1, face, (1.5, .5, .7), (0, way * .5, 0))
        ball(.6 + way * .09, -.45, .97, .055, mat('FFFFFF', .2))
        ball(.6 + way * .085, -.495, .96, .028, mat(INK, .2))


def shield(_):
    outline = [(0, 0), (.32, .22), (.58, .56), (.68, 1.0), (.68, 1.5), (.35, 1.52), (0, 1.66), (-.35, 1.52), (-.68, 1.5), (-.68, 1.0), (-.58, .56), (-.32, .22)]

    def grown(k):
        return [(x * k, (z - .9) * k + .9) for x, z in outline]
    solid(outline, .2, mat(GOLD, .22, .9), 0, .05)
    solid(grown(.84), .12, mat('2E86D1', .22), -.1, .04)
    solid([(x, z) for x, z in grown(.84) if x >= 0], .05, mat('FFF4E0', .3), -.17, .015)
    ball(0, -.18, .95, .17, mat(GOLD, .2, .9), (1, .7, 1))


def magnet(_):
    red, steel, r = mat(RED, .2), mat('D9E2E4', .2, .8), .46
    arc = [(-r, 0, .85)] + [(r * math.cos(a), 0, .85 + r * math.sin(a) * -1) for a in [math.pi + math.pi * i / 8 for i in range(1, 8)]] + [(r, 0, .85)]
    arc = [(x, y, 1.7 - z) for x, y, z in arc]  # the open side up
    pipe(arc, .19, red)
    for x in (-r, r):
        tube(x, 0, .84, .19, .19, .3, red, .01)
        tube(x, 0, 1.13, .195, .195, .3, steel, .03)
        for k in range(3):
            pipe([(x + (k - 1) * .22, 0, 1.56), (x + (k - 1) * .27, 0, 1.76)], .025, mat('FFC43A', .3, 0, 1.5))


def bomb(_):
    ball(0, 0, .6, .6, mat('26303A', .15))
    tube(.2, 0, 1.08, .19, .19, .18, mat('46525E', .3), .03, 48, (0, math.radians(20), 0))
    pipe([(.24, 0, 1.24), (.32, 0, 1.45), (.52, -.05, 1.5), (.66, -.05, 1.62)], .035, mat('C9A56B', .8))
    for i in range(8):
        a = i * math.pi / 4
        pipe([(.68, -.05, 1.66), (.68 + .17 * math.cos(a), -.05, 1.66 + .17 * math.sin(a))], .022, mat('FFC43A', .3, 0, 3))
    ball(.68, -.05, 1.66, .08, mat('FF7A2E', .3, 0, 4))
    ball(-.2, -.5, .82, .075, mat('FFFFFF', .2), (1.5, .4, 1), (0, .6, 0))


def twister(_):
    for i in range(9):
        k = i / 8
        ring(.13 * math.sin(i * 1.5), .05 * math.cos(i * 1.3), .1 + 1.5 * k, .1 + .6 * k ** 1.2, .085 + .05 * k, mat(('E8F4F1', '9CCFC8', '3AA893')[i % 3], .35), (.12 * math.sin(i * 2), .12 * math.cos(i * 2.3), 0))
    for x, z, c in ((-.75, .55, WOOD), (.68, .4, GOLD), (.82, .95, RED), (-.6, 1.05, CREAM)):
        box(x, -.3, z, .15, .1, .15, mat(c, .5), .02, (.5 + x, .7, x))


def crate(_):
    dark, light, brass = mat('7A4526', .55), mat('B87542', .5), mat(GOLD, .25, .9)
    box(0, 0, .04, 1.14, 1.14, 1.04, dark, .02)
    for i in range(4):
        z = .06 + i * .26
        box(0, 0, z, 1.2, 1.2, .23, light, .03)
    for x in (-.55, .55):
        for y in (-.55, .55):
            box(x, y, 0, .16, .16, 1.14, brass, .025)
    box(0, 0, 1.08, 1.24, 1.24, .08, light, .03)
    ring(0, -.64, .55, .2, .05, mat(CREAM, .3), (math.radians(90), 0, 0))
    ball(0, -.63, .55, .11, mat('FFC43A', .3, 0, .6), (1, .4, 1))


def radar(_):
    steel, cream = mat('5E7C86', .3, .3), mat(CREAM, .3)
    tube(0, 0, 0, .46, .36, .16, steel, .04)
    tube(0, 0, .14, .1, .08, .55, steel, .02)
    tube(0, -.06, .5, .14, .7, .3, cream, .03, 64, (math.radians(62), 0, 0))
    tube(0, -.18, .58, .05, .62, .22, mat('2A86AC', .3), .01, 64, (math.radians(62), 0, 0))
    for r in (.2, .4):
        ring(0, -.31, .82, r, .018, cream, (math.radians(62), 0, 0))
    pipe([(0, -.1, .7), (0, -.62, .98)], .03, steel)
    ball(0, -.64, 1.0, .09, mat(RED, .3, 0, 2.5))


def carrot(_):
    lean = math.radians(28)
    orange = mat('FF8A2A', .35)

    def at(k):  # along the carrot, from the tip
        return k * math.sin(lean), 0, .02 + k * math.cos(lean)
    pipe([at(0), at(.4), at(.85), at(1.2), at(1.36)], .3, orange, [.06, .5, .88, 1.0, .62])
    for k, w in ((.5, .16), (.75, .2), (1.0, .2)):
        x, y, z = at(k)
        pipe([(x - w, -.3 * (k * .75 + .12), z + .05), (x + w * .1, -.34 * (k * .75 + .16), z)], .018, mat('D9641A', .5))
    x, y, z = at(1.36)
    for dx, dz in ((-.42, .38), (-.12, .56), (.18, .55), (.45, .33)):
        pipe([(x, 0, z - .06), (x + dx * .5, 0, z + dz * .7), (x + dx, 0, z + dz)], .07, mat('4FA24A', .45), [.6, 1, .35])


def spring(_):
    steel = mat('C9D6DA', .2, .85)
    tube(0, 0, 0, .55, .5, .12, mat(INK, .4), .03)
    pipe([(.34 * math.cos(i * math.pi / 3), .34 * math.sin(i * math.pi / 3), .16 + i * .037) for i in range(25)], .055, steel)
    tube(0, 0, 1.08, .58, .6, .17, mat(RED, .22), .06, 64)
    tube(0, 0, 1.24, .4, .4, .025, mat(CREAM, .35), .01, 64)


def clover(_):
    for i in range(4):
        a = math.pi / 4 + i * math.pi / 2
        for way in (-.36, .36):
            ball(.42 * math.cos(a + way), 0, 1.05 + .42 * math.sin(a + way), .27, mat('3FA05A', .3), (1, .42, 1))
        ball(.24 * math.cos(a), 0, 1.05 + .24 * math.sin(a), .2, mat('3FA05A', .3), (1, .42, 1))
        pipe([(0, -.13, 1.05), (.52 * math.cos(a), -.12, 1.05 + .52 * math.sin(a))], .02, mat('B9E39A', .5))
    pipe([(0, 0, 1.0), (.1, 0, .5), (.02, 0, 0)], .055, mat('2F7F47', .4), [.8, .8, 1.2])


def mud(_):
    brown, wet = mat('6B4226', .12), mat('85552F', .1)
    for x, y, r in ((0, 0, .72), (.5, .16, .42), (-.52, -.1, .44), (.2, -.4, .4), (-.2, .4, .4)):
        ball(x, y, .02, r, brown, (1, 1, .17))
    for x, y, r in ((.05, -.05, .3), (-.42, -.06, .16), (.46, .1, .15)):
        ball(x, y, .1, r, wet, (1, 1, .28))
    for x, z, r in ((-.62, .5, .09), (-.3, .78, .11), (.12, .95, .08), (.42, .7, .12), (.72, .44, .07)):
        ball(x, 0, z, r, brown, (1, 1, 1.25))
        pipe([(x * .55, 0, .1), (x * .85, 0, z * .55), (x, 0, z)], r * .5, brown, [1.1, .5, .7])


def render_all(render):
    for piece in (bolt, potion, sheep, shield, magnet, bomb, twister, crate, radar, carrot, spring, clover, mud):
        render('power_' + piece.__name__, piece, None, 256)
