"""Où est-ce ?: a globe and the flag of the place. Birthdays: a cake with its candles and three balloons. Uses the helpers of render.py."""
import math
import os

import bpy

from __main__ import CREAM, GOLD, INK, ONLY, OUT, PLAYERS, RED, WOOD, ball, box, frame, light_and_camera, mat, pipe, ring, solid, tube

EARTH = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'earth.png')  # drawn from assets/geo/map.json


def globe(_):
    brass, wood = mat(GOLD, .25, .9), mat(WOOD, .35)
    tube(0, 0, 0, .5, .44, .1, wood, .03, 64)
    tube(0, 0, .1, .4, .16, .08, wood, .02, 64)
    tube(0, 0, .17, .07, .05, .2, brass, .01)
    o = ball(0, 0, 1.12, .7, mat('FFFFFE', .28), rot=(math.radians(0), math.radians(23), math.radians(-105)))
    m = o.data.materials[0] = bpy.data.materials['FFFFFE-0.28-0.0-0.0'].copy()
    image = m.node_tree.nodes.new('ShaderNodeTexImage')
    image.image = bpy.data.images.load(EARTH)
    m.node_tree.links.new(image.outputs[0], m.node_tree.nodes['Principled BSDF'].inputs['Base Color'])
    lean = math.radians(23)
    arc = [(.84 * math.sin(a + lean), 0, 1.12 + .84 * math.cos(a + lean)) for a in [math.radians(180 * i / 10) for i in range(11)]]
    pipe(arc, .035, brass)
    for way in (1, -1):
        ball(.76 * way * math.sin(lean), 0, 1.12 + .76 * way * math.cos(lean), .06, brass)


def flag(_):
    tube(0, 0, 0, .2, .15, .07, mat(INK, .4), .02)
    tube(0, 0, .05, .035, .03, 1.62, mat(CREAM, .3), .005)
    ball(0, 0, 1.7, .07, mat(GOLD, .2, .9))
    rows = 14
    verts = [(.03 + .92 * i / rows, .1 * math.sin(i / rows * 5.2) * (i / rows), z + .05 * math.sin(i / rows * 4)) for i in range(rows + 1) for z in (1.0, 1.6)]
    faces = [[2 * i, 2 * i + 2, 2 * i + 3, 2 * i + 1] for i in range(rows)]
    me = bpy.data.meshes.new('cloth')
    me.from_pydata(verts, [], faces)
    o = bpy.data.objects.new('cloth', me)
    bpy.context.collection.objects.link(o)
    o.data.materials.append(mat(PLAYERS[0], .5))
    for p in me.polygons:
        p.use_smooth = True
    o.modifiers.new('thick', 'SOLIDIFY').thickness = .035


def FLAME():
    return mat('FFC24A', .5, 0, 5.0)


def balloon(x, y, z, r, color, foot):
    m = mat(color, .12)
    ball(x, y, z, r, m, (1, 1, 1.18))
    tube(x, y, z - r * 1.18 - .07, .06, .015, .08, m, .005)
    pipe([(x, y, z - r * 1.2), (x * .75 + foot * .25, y, (z - r) * .55), (foot, .1, .3)], .009, mat(CREAM, .5))


def cake():
    icing, sponge, red = mat('FFF4E0', .35), mat('F2B8A0', .45), mat(RED, .25)
    tube(0, 0, 0, .98, 1.0, .06, mat('3AA893', .2), .02, 96)
    tube(0, 0, .06, .84, .84, .44, sponge, .05, 96)
    tube(0, 0, .44, .87, .86, .1, icing, .04, 96)
    tube(0, 0, .52, .56, .56, .36, mat('FFC765', .4), .05, 96)
    tube(0, 0, .82, .59, .58, .09, icing, .035, 96)
    for r, z, n, drop in ((.86, .47, 22, .15), (.58, .85, 16, .12)):  # the icing runs down, never twice the same
        for i in range(n):
            a = 2 * math.pi * i / n
            low = drop * (.55 + .45 * math.sin(i * 2.4))
            x, y = r * math.cos(a), r * math.sin(a)
            pipe([(x, y, z), (x * 1.01, y * 1.01, z - low * .6), (x * 1.01, y * 1.01, z - low)], .058, icing)
            ball(x * 1.01, y * 1.01, z - low, .062, icing)
    for i in range(12):
        a = 2 * math.pi * i / 12 + .1
        ball(.72 * math.cos(a), .72 * math.sin(a), .585, .062, red)
    for i in range(7):
        a = 2 * math.pi * i / 7 + .2
        x, y = .4 * math.cos(a), .4 * math.sin(a)
        tube(x, y, .9, .032, .032, .3, mat(PLAYERS[i % 5], .3), .004, 24)
        ball(x, y, 1.275, .045, FLAME(), (1, 1, 1.75))
        tube(x, y, 1.2, .006, .006, .04, mat(INK, .6), 0, 8)


def party():
    balloon(-1.02, .7, 2.0, .36, PLAYERS[0], -.5)
    balloon(-.42, .95, 2.42, .38, PLAYERS[1], -.4)
    balloon(1.0, .8, 2.2, .37, PLAYERS[2], .5)
    cake()
    for x, y, w, h, turn, paper, ribbon in ((1.08, -.55, .42, .36, -.35, '2E86D1', CREAM), (-1.05, -.6, .36, .28, .4, 'FFC765', RED)):
        c, s = math.cos(turn), math.sin(turn)
        box(x, y, 0, w, w, h, mat(paper, .45), .02, (0, 0, turn))
        for long, wide in ((1.02, .16), (.16, 1.02)):
            box(x, y, -.004, w * long, w * wide, h * 1.03, mat(ribbon, .3), .008, (0, 0, turn))
        for way in (-1, 1):
            ring(x + way * c * .07, y + way * s * .07, h + .055, .06, .02, mat(ribbon, .3), (math.radians(90), 0, turn))


def render_all(render):
    for piece in (globe, flag):
        render(piece.__name__, piece, None, 384 if piece is globe else 256)
    if ONLY and 'birthday' not in ONLY:
        return
    for o in list(bpy.data.objects):
        bpy.data.objects.remove(o, do_unlink=True)
    party()
    frame(light_and_camera(), (.05, -1, .3))
    s = bpy.context.scene
    s.render.resolution_x = s.render.resolution_y = 640
    for name in ('birthday', 'birthday_lights'):  # the flames alone, to shine by night over a darker cake
        s.render.filepath = f'{OUT}/{name}.png'
        bpy.ops.render.render(write_still=True)
        for o in s.objects:
            if o.type == 'MESH' and FLAME() not in list(o.data.materials) or o.type == 'CURVE':
                o.hide_render = True
