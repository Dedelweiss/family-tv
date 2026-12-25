"""The fir tree that stands between the clocks in December, with its presents. Loaded by render.py, whose helpers it uses."""
import math
import random

import bpy
from mathutils import Vector
from __main__ import CREAM, GOLD, ONLY, OUT, RED, ball, box, frame, light_and_camera, mat, ring, solid, tube

GREENS = ['1F6B47', '2A7F52', '17563A', '3A9160']
TIERS, HEIGHT, FOOT = 16, 3.0, .42


LAMP = lambda: mat('FF9A33', .3, 0, 1.5)


def radius(z):
    """Half the width of the tree at a height."""
    return .06 + 1.02 * (1 - (z - FOOT) / (HEIGHT - FOOT)) ** .86


def branch(rnd, z, angle, length, needles, snow):
    """A drooping branch: needles all around, snow lying on it."""
    out, side = Vector((math.cos(angle), math.sin(angle), 0)), Vector((-math.sin(angle), math.cos(angle), 0))
    at = lambda t: Vector((0, 0, z)) + out * length * t + Vector((0, 0, length * (.10 * t - .42 * t * t)))
    steps = max(8, int(length * 46))
    for i in range(steps):
        t = .12 + .88 * i / steps
        p, ahead = at(t), (at(t + .02) - at(t)).normalized()
        wide = .19 * length ** .5 * (1.06 - t) ** .45 + .03
        for k in range(13):
            turn = rnd.uniform(-1, 1) * 1.9
            d = (ahead * .75 + side * math.sin(turn) + Vector((0, 0, 1)) * math.cos(turn) * .55).normalized()
            tip, flat = p + d * wide * rnd.uniform(.7, 1.1), d.cross(ahead).normalized() * .0105
            needles[rnd.randrange(len(GREENS))].append((p - flat, p + flat, tip))
    for i in range(rnd.randrange(3) and 1 + int(length * 1.6)):
        t = rnd.uniform(.5, .95)
        p = at(t)
        s = rnd.uniform(.03, .062) * (.7 + length * .4)
        snow.append((p.x, p.y, p.z + .045 + s * .2, s, (rnd.uniform(1, 1.6), rnd.uniform(1, 1.6), .55)))
    return at(.97)


def fir():
    rnd = random.Random(24)
    needles, snow = [[] for _ in GREENS], []
    tube(0, 0, 0, .1, .07, .8, mat('6B4128', .8), 0, 20)
    for i in range(TIERS):
        z = FOOT + (HEIGHT - FOOT) * (i / TIERS) ** .94
        n = max(6, round(17 * radius(z)) + 3)
        for k in range(n):
            branch(rnd, z + rnd.uniform(-.05, .05), 2 * math.pi * (k + .5 * (i % 2)) / n + rnd.uniform(-.12, .12), radius(z) * rnd.uniform(.88, 1.08), needles, snow)
    for color, list_ in zip(GREENS, needles):
        me = bpy.data.meshes.new('needles')
        me.from_pydata([v for n in list_ for v in n], [], [(3 * i, 3 * i + 1, 3 * i + 2) for i in range(len(list_))])
        o = bpy.data.objects.new('needles', me)
        bpy.context.collection.objects.link(o)
        me.materials.append(mat(color, .55))
    for x, y, z, s, scale in snow:
        if y < .35:
            ball(x, y, z, s, mat('F4FAFF', .75), scale)
    dress(rnd)


def dress(rnd):
    """A garland of small warm lamps winding down, and the balls between its turns."""
    for i in range(96):
        z = HEIGHT - .22 - (HEIGHT - FOOT - .42) * (i / 96) ** .8
        a, q = i * .47, radius(z) * 1.0
        if math.sin(a) < .25:
            ball(q * math.cos(a), q * math.sin(a), z - radius(z) * .2, .027, LAMP())
    colors = [mat('EF4A26', .16, .25), mat(GOLD, .2, .85), mat(CREAM, .2, .1), mat(RED, .16, .25)]
    for i in range(30):
        z = HEIGHT - .5 - (HEIGHT - FOOT - .62) * ((i + .5) / 30) ** .72
        a, q = i * 2.399 + .6, radius(z) * .95
        if math.sin(a) < .3:
            ball(q * math.cos(a), q * math.sin(a), z - radius(z) * .33, .058 + .022 * (i % 3) / 2, colors[i % 4])
    star = [((.2 if k % 2 == 0 else .085) * math.sin(k * math.pi / 5), HEIGHT + .06 + (.2 if k % 2 == 0 else .085) * math.cos(k * math.pi / 5)) for k in range(10)]
    solid(star, .07, mat('F2A93B', .22, .5, .55), y=-.03, bevel=.02)


def present(x, y, w, d, h, turn, paper, ribbon):
    c, s = math.cos(turn), math.sin(turn)
    paper, ribbon = mat(paper, .45), mat(ribbon, .25, .2)
    box(x, y, 0, w, d, h, paper, .02, (0, 0, turn))
    box(x, y, -.004, w * 1.02, d * .16, h * 1.03, ribbon, .008, (0, 0, turn))
    box(x, y, -.004, w * .16, d * 1.02, h * 1.03, ribbon, .008, (0, 0, turn))
    for way in (-1, 1):
        o = ring(x + way * c * .07, y + way * s * .07, h + .055, .06, .02, ribbon, (math.radians(90), 0, turn))
        o.scale = (1.15, .8, 1)


def tree():
    fir()
    ball(0, .05, 0, 1.0, mat('F4FAFF', .8), (1.12, .95, .085))
    present(-.66, -.72, .44, .4, .34, .35, 'EF4A26', CREAM)
    present(-.16, -.95, .34, .3, .22, -.3, CREAM, RED)
    present(.6, -.78, .4, .4, .46, -.42, '3AA893', 'FFC765')


def render_all():
    if ONLY and 'christmas_tree' not in ONLY:
        return
    for o in list(bpy.data.objects):
        bpy.data.objects.remove(o, do_unlink=True)
    tree()
    frame(light_and_camera(), (.05, -1, .2))
    s = bpy.context.scene
    s.render.resolution_x = s.render.resolution_y = 640
    for name in ('christmas_tree', 'christmas_lamps'):  # the lamps alone, to shine by night over a darker tree
        s.render.filepath = f'{OUT}/{name}.png'
        bpy.ops.render.render(write_still=True)
        for o in s.objects:
            if o.type == 'MESH' and LAMP() not in list(o.data.materials):
                o.hide_render = True
