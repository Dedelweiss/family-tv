"""Petits chevaux: a toy horse for each player, and the cup. Loaded by render.py, whose helpers it uses."""
import math
from __main__ import GOLD, INK, PLAYERS, WOOD, ball, box, mat, pipe, solid, tube

COATS = [('8A4A2C', '2B1A14'), ('E9D3A6', 'FFF8E8'), ('54606A', '1E252B'), ('F4EBDD', '8C6A4E'), ('2F2723', '120E0D'), ('B9703A', 'F1DDB4')]


def horse(i):
    """Turned to the left, a front leg raised, with a blanket in the colour of its player."""
    coat, mane = mat(COATS[i][0], .45), mat(COATS[i][1], .6)
    mine, hoof = mat(PLAYERS[i], .35), mat(INK, .3)
    tube(0, 0, 0, .56, .52, .11, mine, .03)
    tube(0, 0, .11, .5, .5, .025, mat(GOLD, .25, .9), .01)
    ball(.02, 0, .68, .25, coat, (1.42, .84, .92))
    ball(.25, 0, .7, .235, coat, (1, .92, 1))
    ball(-.24, 0, .72, .215, coat, (1, .92, 1.08))
    for y in (-.11, .11):
        pipe([(.31, y, .62), (.38, y, .4), (.33, y, .17)], .066, coat, [1.35, .85, .7])
        ball(.32, y, .165, .068, hoof, (1.15, 1, .7))
    pipe([(-.28, .11, .62), (-.3, .11, .4), (-.29, .11, .17)], .062, coat, [1.3, .9, .75])
    ball(-.3, .11, .165, .066, hoof, (1.15, 1, .7))
    pipe([(-.3, -.11, .62), (-.47, -.12, .53), (-.41, -.12, .36)], .06, coat, [1.3, .95, .75])
    ball(-.4, -.12, .33, .062, hoof, (1, 1, .85))
    pipe([(-.27, 0, .76), (-.39, 0, .98), (-.46, 0, 1.17)], .16, coat, [1.2, .88, .72])
    pipe([(-.42, 0, 1.24), (-.58, 0, 1.13), (-.7, 0, 1.02)], .115, coat, [1.12, .85, .72])
    ball(-.7, 0, 1.015, .088, coat, (1.05, .95, .9))
    for y in (-1, 1):
        solid([(-.44, 1.32), (-.35, 1.32), (-.38, 1.5)], .05, coat, y * .07, .012)
        ball(-.535, y * .093, 1.185, .03, mat(INK, .05), (1, .6, 1.15))
        ball(-.545, y * .108, 1.197, .009, mat('FFFFFF', .1, 0, 1))
        ball(-.765, y * .045, 1.02, .014, mat(INK, .4))
    for k in range(7):
        t = k / 6
        x, z = -.4 + .2 * t, 1.38 - .52 * t
        pipe([(x, 0, z), (x + .1, -.06, z - .02), (x + .1, -.11, z - .15)], .055, mane, [1, 1, .4])
    pipe([(-.42, 0, 1.39), (-.52, -.02, 1.34), (-.55, -.03, 1.25)], .045, mane, [1, .9, .4])
    pipe([(.46, 0, .8), (.6, 0, .78), (.65, 0, .55), (.58, 0, .34)], .08, mane, [.7, 1.2, 1.1, .3])
    ball(.03, 0, .72, .26, mine, (.8, .92, .95))
    ball(.02, 0, .955, .1, mat(WOOD, .4), (1.5, 1.1, .5))
    band = mat(GOLD, .3, .8)
    pipe([(-.61, -.09, 1.2), (-.625, -.1, 1.1), (-.63, -.075, 1.02)], .014, band)
    pipe([(-.61, -.1, 1.09), (-.42, -.13, 1.08), (-.2, -.17, .98)], .013, mat(PLAYERS[i], .4))


def trophy(_):
    gold = mat(GOLD, .2, .95)
    tube(0, 0, 0, .34, .3, .16, mat(WOOD, .35), .03)
    tube(0, 0, .16, .2, .08, .1, gold, .02)
    tube(0, 0, .25, .06, .07, .22, gold, .01)
    ball(0, 0, .4, .1, gold, (1, 1, .6))
    tube(0, 0, .47, .1, .36, .24, gold, .03)
    tube(0, 0, .7, .36, .41, .34, gold, .02)
    tube(0, 0, 1.02, .44, .44, .05, gold, .02)
    tube(0, 0, 1.055, .38, .38, .02, mat('8A5A14', .5), 0)
    for d in (-1, 1):
        pipe([(d * .38, 0, .97), (d * .62, 0, .98), (d * .62, 0, .72), (d * .3, 0, .62)], .038, gold)


def sudoku(_):
    """Nine tiles, some with their digit."""
    import bpy
    box(0, 0, 0, 1.5, .2, 1.5, mat(INK, .5), .05)
    for n in range(9):
        x, z = (n % 3 - 1) * .48, 1.0 - n // 3 * .48
        digit = {0: 5, 2: 3, 4: 7, 6: 1, 7: 9}.get(n)
        box(x, -.12, z + .03, .44, .1, .44, mat('FFF1D2' if n != 4 else 'FFC765', .4), .035)
        if digit is None:
            continue
        bpy.ops.object.text_add(location=(x, -.172, z + .25), rotation=(math.radians(90), 0, 0))
        o = bpy.context.object
        o.data.body, o.data.align_x, o.data.align_y, o.data.size, o.data.extrude, o.data.offset = str(digit), 'CENTER', 'CENTER', .42, .012, .012
        o.data.materials.append(mat('EF4A26' if n == 4 else '1D62B5' if n % 2 else INK, .3))


def render_all(render):
    for i in range(6):
        render(f'horse{i}', horse, i, 256)
    for piece in (trophy, sudoku):
        render(piece.__name__, piece, None, 256)
