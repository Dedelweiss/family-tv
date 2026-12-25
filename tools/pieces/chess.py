"""The chess set, and what the menu shows for the quiet games. Loaded by render.py."""
import math
from __main__ import CREAM, GOLD, INK, RED, SLATE, ball, box, mat, pipe, ring, solid, tube

BRASS = dict(rough=.25, metal=.9)
SIDES = ['FFF0D2', '8A2F22']


def turned(c, profile):
    """A stack of cones, as on a lathe: (height, radius) from the floor up."""
    m = mat(SIDES[c], .28)
    for (z0, r0), (z1, r1) in zip(profile, profile[1:]):
        tube(0, 0, z0, r0, r1, z1 - z0, m, .012, 64)
    ring(0, 0, .17, profile[0][1] * .93, .022, mat(GOLD, **BRASS))
    return m


FOOT = [(0, .46), (.13, .46), (.2, .38), (.27, .27)]


def pawn(c):
    m = turned(c, FOOT + [(.6, .15), (.66, .25), (.71, .13)])
    ball(0, 0, .87, .215, m)


def rook(c):
    m = turned(c, FOOT + [(.82, .22), (.9, .33), (1.06, .33)])
    for a in range(6):
        t = a * math.pi / 3 + .25
        box(.255 * math.cos(t), .255 * math.sin(t), 1.05, .13, .19, .15, m, .02, (0, 0, t))
    tube(0, 0, 1.05, .2, .2, .02, mat(INK), 0)


def bishop(c):
    m = turned(c, FOOT + [(.85, .14), (.91, .27), (.97, .13)])
    ball(0, 0, 1.17, .21, m, (1, 1, 1.35))
    ball(0, 0, 1.5, .06, mat(GOLD, **BRASS))
    box(.07, -.17, 1.19, .3, .12, .045, mat(INK), .005, (0, .85, 0))


def knight(c):
    m = turned(c, FOOT + [(.36, .3), (.42, .28)])
    neck = [(-.3, .36), (.24, .36), (.2, .58), (.08, .78), (.27, .7), (.43, .76), (.5, .92), (.42, 1.06), (.2, 1.26), (.12, 1.42), (.04, 1.29), (-.12, 1.24), (-.27, 1.06), (-.35, .76)]
    solid([(-x, z) for x, z in neck], .27, m, 0, .055)
    for s in (-1, 1):
        ball(-.17, s * .14, 1.06, .04, mat(INK, .1))
    pipe([(.02, 0, 1.36), (.24, 0, 1.17), (.36, 0, .86), (.33, 0, .52)], .055, mat(GOLD, **BRASS))


def queen(c):
    m = turned(c, FOOT + [(1.05, .14), (1.12, .28), (1.18, .17), (1.42, .3)])
    for a in range(8):
        t = a * math.pi / 4 + .2
        ball(.27 * math.cos(t), .27 * math.sin(t), 1.46, .062, mat(GOLD, **BRASS))
    ball(0, 0, 1.46, .17, m)
    ball(0, 0, 1.66, .06, mat(GOLD, **BRASS))


def king(c):
    m = turned(c, FOOT + [(1.12, .16), (1.19, .3), (1.25, .19), (1.52, .29), (1.6, .2)])
    ball(0, 0, 1.6, .17, m, (1, 1, .5))
    box(0, 0, 1.66, .075, .075, .34, mat(GOLD, **BRASS), .015)
    box(0, 0, 1.78, .24, .075, .08, mat(GOLD, **BRASS), .015)


# ---------------------------------------------------------------- the menu
def hearts(_):
    m = mat('FFF6E4', .5)
    for k, (x, rot) in enumerate(((-.34, .28), (0, 0), (.34, -.28))):
        y = .12 - .12 * k
        box(x, y, .06, .78, .05, 1.12, m, .02, (0, -rot, 0))
    pts = []
    for k in range(40):
        t = 2 * math.pi * k / 40
        x, z = .016 * 16 * math.sin(t) ** 3, .016 * (13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t))
        pts.append((.34 + x * math.cos(.28) + z * math.sin(.28), .64 + z * math.cos(.28) - x * math.sin(.28)))
    solid(pts, .04, mat(RED, .3), -.17, .008)


def mahjong(_):
    for x, y, z, rot in ((-.36, .1, 0, .12), (.4, .16, 0, -.1), (.02, -.02, .52, .05)):
        box(x, y, z, .68, .46, .5, mat('FFF6E4', .22), .07, (0, 0, rot))
        box(x, y + .2, z, .69, .2, .5, mat('1F8A6A', .25), .07, (0, 0, rot))
    for x, z, c in ((-.14, .9, '2E86D1'), (.16, .9, 'EF4A26'), (.01, .77, '1F8A6A'), (-.14, .64, 'EF4A26'), (.16, .64, '2E86D1')):
        tube(x, -.27, z - .015, .062, .062, .03, mat(c, .3), .004, 32, (1.57, 0, .05))


def mine(_):
    m = mat('1B2A33', .22)
    ball(0, 0, .62, .46, m)
    for a, b in [(i * math.pi / 4, 0) for i in range(8)] + [(i * math.pi / 2 + .4, .8) for i in range(4)] + [(0, 1.57)]:
        x, y, z = math.cos(a) * math.cos(b), math.sin(a) * math.cos(b), math.sin(b)
        tube(x * .5, y * .5, .62 + z * .5 - .09, .075, .05, .18, mat(GOLD, **BRASS), .01, 20, (0, math.pi / 2 - b, a))
    ball(-.17, -.39, .8, .07, mat('FFFFFF', .05, 0, 3), (1, .5, .8))
    tube(.72, -.3, 0, .16, .14, .06, mat(SLATE), .01)
    tube(.72, -.3, .04, .025, .025, .95, mat(CREAM), .005, 16)
    solid([(.74, .98), (.74, .62), (1.16, .8)], .04, mat(RED, .4), -.3, .01)


def billiard(_):
    """The black, a red ball and the white in front of a cue."""
    white, ink = mat(CREAM, .12), mat(INK, .1)
    ball(-.2, .12, .4, .4, ink)
    tube(-.2 + .06, .12 - .385, .5, .2, .2, .03, white, .004, 48, (math.pi / 2 - .22, 0, .16))
    for z, r in ((.565, .055), (.455, .068)):
        ring(-.125, -.292 + (.51 - z) * -.12, z, r, .02, ink, (math.pi / 2 - .22, 0, .16))
    ball(.48, -.22, .34, .34, white)
    ball(.42, .62, .4, .4, mat('EF4A26', .12))
    pipe([(-1.0, -.42, .1), (.1, -.62, .1), (1.15, -.82, .1)], .05, mat('8A4B22', .3), None)
    pipe([(1.15, -.82, .1), (1.22, -.833, .1)], .05, mat(CREAM, .3), None)
