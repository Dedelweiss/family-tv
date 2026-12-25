"""The menu blocks of the card games, and the chips on the poker table. Loaded by render.py, whose helpers it uses."""
import math

from mathutils import Matrix, Vector
from __main__ import CREAM, GOLD, INK, RED, SLATE, box, mat, ring, solid, tube, ball

PAPER, GREEN = 'FFF6E4', '1F8A6A'


def heart(s):
    return [(s * math.sin(t) ** 3, s / 16 * (13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t))) for t in (2 * math.pi * k / 48 for k in range(48))]


def spade(s):
    """A heart upside down on a foot."""
    leaf = [(x * .95, -z * .95 + s * .12) for x, z in heart(s)]
    return leaf, [(-s * .42, -s * .98), (s * .42, -s * .98), (s * .1, -s * .4), (s * .1, 0), (-s * .1, 0), (-s * .1, -s * .4)]


def leaning(objects, x, y, turn):
    """Tilts what was built around the foot of a card, then puts it in its place."""
    m = Matrix.Translation((x, y, 0)) @ Matrix.Rotation(-turn, 4, 'Y')
    for o in objects:
        o.matrix_world = m @ o.matrix_world


def card(kind, x, y, turn, w=.84, h=1.2):
    paper = box(0, 0, .02, w, .05, h, mat(PAPER, .5), .02)
    parts, z = [paper], .02 + h / 2
    if kind == 'heart':
        shapes, m = [heart(.26)], mat(RED, .3)
    elif kind == 'spade':
        shapes, m = spade(.27), mat(INK, .3)
    else:
        shapes, m = [], mat(RED, .3)
        for dz, r in ((.165, .125), (-.15, .165)):
            parts.append(ring(0, -.035, z + dz, r, .05, m, (math.radians(90), 0, 0)))
    parts += [solid([(px, z + pz) for px, pz in s], .04, m, -.03, .008) for s in shapes]
    import bpy
    bpy.context.view_layer.update()
    leaning(parts, x, y, turn)


def stack(x, y, count, color, edge=CREAM, r=.3):
    """Chips with their notched edge, never quite above one another."""
    h = .085
    for i in range(count):
        dx, dy = .018 * math.sin(i * 2.4 + x), .018 * math.cos(i * 1.9 + y)
        tube(x + dx, y + dy, i * h, r, r, h * .94, mat(color, .35), .012, 64)
        for k in range(8):
            a = k * math.pi / 4 + i * .5
            box(x + dx + (r - .022) * math.cos(a), y + dy + (r - .022) * math.sin(a), i * h + .006, .056, .1, h * .82, mat(edge, .4), .006, (0, 0, a))
    top = count * h
    ring(x + dx, y + dy, top, r * .62, .012, mat(edge, .4))


def poker(_):
    card('spade', -.3, .3, -.2)
    card('heart', .34, .22, .16)
    stack(-.5, -.42, 5, 'EF4A26')
    stack(.12, -.62, 3, 'FFC765', INK)
    stack(.62, -.36, 7, GREEN)


def eights(_):
    card('spade', -.42, .2, -.3)
    card('heart', .42, .1, .3)
    card('eight', 0, -.06, 0, .9, 1.28)


def war(_):
    card('spade', -.36, .1, .24, .9, 1.3)
    card('heart', .4, -.12, -.24, .9, 1.3)


def chips(_):
    stack(-.2, .1, 4, 'EF4A26')
    stack(.3, -.22, 2, 'FFC765', INK)


def belote(_):
    """The king and the queen of trumps, before a heart."""
    import bpy
    import chess
    card('heart', -.02, .5, 0, 1.0, 1.42)
    for figure, x in ((chess.king, -.4), (chess.queen, .4)):
        before = set(bpy.data.objects)
        figure(1)
        bpy.context.view_layer.update()
        m = Matrix.Translation((x, -.2, 0)) @ Matrix.Scale(.62, 4)
        for o in set(bpy.data.objects) - before:
            if o.parent is None:
                o.matrix_world = m @ o.matrix_world


def president(_):
    """A crown on a pile of cards."""
    for i in range(4):
        box(.02 * (i % 2), 0, .07 * i, 1.5, 1.05, .06, mat(PAPER, .5), .015, (0, 0, (-.12, .1, -.04, .06)[i]))
    gold = mat(GOLD, .22, 1)
    ring(0, 0, .37, .44, .06, gold)
    ring(0, 0, .56, .44, .035, gold)
    tube(0, 0, .34, .44, .46, .24, gold, .005, 64)
    for k in range(8):
        a = k * math.pi / 4 + .2
        x, y = .45 * math.cos(a), .45 * math.sin(a)
        tube(x, y, .54, .13, .012, .36, gold, .004, 24)
        ball(x, y, .93, .055, mat(RED if k % 2 else CREAM, .15))
