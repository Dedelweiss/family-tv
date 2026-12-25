"""What the village uses after a vote: a pyre, a guillotine and a catapult, with their moving parts apart.

Loaded by render.py, whose helpers it uses.
"""
import math
from __main__ import GOLD, RED, WOOD, ball, box, mat, pipe, ring, solid, tube

BARK, ROPE, IRON = '6B4128', 'D9B982', '8FA0A6'


def pyre(_):
    wood = [mat(c, .75) for c in ('7A4B2C', '8E5B36', '633A22')]
    for level, n, r in ((0, 13, .78), (1, 10, .56), (2, 7, .36)):
        for i in range(n):
            a = i * 2 * math.pi / n + level * .3
            x, y = r * math.cos(a), r * math.sin(a) * .8
            tube(x, y, level * .2 - .12, .085, .075, .72, wood[(i + level) % 3], .015, 12, (math.sin(a) * .95, -math.cos(a) * .95, a))
            ball(x * 1.28, y * 1.28, level * .2 + .06, .05, mat('E3C28E', .8), (1, 1, .6))
    for i in range(9):
        a = i * .7
        tube(.95 * math.cos(a), .72 * math.sin(a) - .05, -.02, .09, .05, .12, mat('8C8478', .9), .02, 9)


def stake(_):
    tube(0, 0, 0, .1, .075, 2.1, mat(BARK, .8), .02, 14)
    for z in (.8, .88, .96, 1.2, 1.28):
        ring(0, 0, z, .105, .022, mat(ROPE, .9))


def guillotine(_):
    wood, dark = mat('8A5232', .6), mat('5B3420', .7)
    box(0, .1, 0, 1.7, .9, .16, dark, .03)
    for s in (-1, 1):
        box(s * .58, .1, .14, .17, .2, 2.75, wood, .03)
        box(s * .82, .1, .1, .1, .12, .85, dark, .02, (0, -s * .5, 0))
        box(s * .47, .1, .5, .05, .1, 2.25, mat('3D2416', .8), .01)
    box(0, .1, 2.86, 1.56, .26, .2, wood, .03)
    ball(0, .1, 3.12, .09, mat(GOLD, .25, .9))
    pipe([(.12, -.05, 2.9), (.5, -.12, 2.6), (.74, -.08, 1.6), (.74, -.05, .9)], .022, mat(ROPE, .9))
    ring(0, -.04, 2.84, .08, .025, mat(IRON, .3, .9), (math.pi / 2, 0, 0))


def blade(_):
    box(0, 0, .62, .98, .1, .2, mat('5B3420', .6), .02)
    solid([(-.44, .64), (.44, .64), (.44, .02), (-.44, .3)], .05, mat('E6EEF0', .12, .85), 0, .008)
    solid([(-.44, .3), (.44, .02), (.44, .07), (-.44, .35)], .056, mat('FFFFFF', .05, .4), 0, .004)
    for x in (-.3, 0, .3):
        ball(x, -.05, .72, .035, mat(GOLD, .25, .9))


def catapult(_):
    wood, dark = mat('8A5232', .6), mat('5B3420', .7)
    for y in (-.4, .4):
        box(0, y, .22, 2.0, .14, .16, wood, .03)
        box(-.2, y, .3, .13, .12, 1.0, dark, .02, (0, .42, 0))
        box(.32, y, .3, .13, .12, 1.0, dark, .02, (0, -.42, 0))
        for x in (-.72, .72):
            tube(x, y + math.copysign(.14, y), .06, .24, .24, .1, dark, .02, 28, (math.pi / 2, 0, 0))
            ring(x, y + math.copysign(.2, y), .11, .23, .025, mat(IRON, .3, .9), (math.pi / 2, 0, 0))
    pipe([(.06, -.5, 1.14), (.06, .5, 1.14)], .06, mat(IRON, .3, .9))
    pipe([(.06, -.42, .9), (.06, .42, .9)], .09, mat(ROPE, .9))


def spoon(_):
    """Lying: its axle is a fifth of the way from the right."""
    box(0, 0, 0, 2.0, .13, .13, mat('9C6239', .6), .03)
    tube(-1.05, 0, .04, .22, .3, .16, mat(RED, .5), .03, 32)
    for x in (.45, .52, .59):
        ring(x, 0, .065, .1, .02, mat(ROPE, .9), (0, math.pi / 2, 0))
    box(.93, 0, -.12, .26, .3, .34, mat('8C8478', .9), .04)


def render_all(render):
    for part in (pyre, stake, guillotine, blade, catapult, spoon):
        render(part.__name__, part, None, 384)
