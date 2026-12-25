"""The fleet of the Bataille navale, seen almost from above: one unit is one square of the sea.

Every ship is rendered lying (ship0-4) and pointing away (shipdown0-4), stretched so that it still covers its squares.
Loaded by render.py, whose helpers it uses.
"""
import math
import __main__ as r

import bpy
from mathutils import Vector

box, tube, ball, ring, solid, pipe, mat = r.box, r.tube, r.ball, r.ring, r.solid, r.pipe, r.mat
HULL, DECK, STEEL, RED, DARK = '4C6470', 'F3DFB6', 'DDE3DF', 'EF4A26', '22343B'
TILT = math.radians(60)  # of the camera above the sea


def plan(points, z, h, m, bevel=.03):
    """An outline seen from above, h thick, its bottom at z."""
    o = solid(points, h, m, 0, bevel)
    o.rotation_euler = (-math.pi / 2, 0, 0)
    o.location.z = z + h / 2
    return o


def outline(l, b, bow=.55):
    a = l / 2
    return [(-a, -b * .7), (-a + .1, -b), (a - bow, -b), (a - bow * .45, -b * .62), (a, 0), (a - bow * .45, b * .62), (a - bow, b), (-a + .1, b), (-a, b * .7)]


def hull(l, b=.3):
    plan(outline(l, b), 0, .2, mat(HULL))
    plan(outline(l - .02, b + .012), .15, .04, mat(RED))
    plan(outline(l - .12, b - .045), .19, .035, mat(DECK, .6), .01)


def turret(x, way=1):
    tube(x, 0, .22, .13, .11, .1, mat(STEEL), .02, 24)
    for y in (-.04, .04):
        pipe([(x, y, .29), (x + way * .27, y, .31)], .021, mat(DARK))


def funnel(x, h=.24):
    tube(x, 0, .36, .085, .08, h, mat(RED), .015, 24)
    tube(x, 0, .36 + h - .05, .086, .086, .06, mat(DARK), .01, 24)


def bridge(x, w=.34):
    box(x, 0, .22, w, .34, .15, mat(STEEL), .03)
    box(x + .03, 0, .36, w * .6, .26, .12, mat('FFFAF0'), .03)
    box(x + .03 + w * .28, 0, .4, .03, .2, .05, mat(DARK), .005)
    pipe([(x - .04, 0, .46), (x - .04, 0, .74)], .014, mat(DARK))


def carrier():
    l = 4.86
    plan(outline(l, .27, .7), 0, .2, mat(HULL))
    a = l / 2
    plan([(-a, -.36), (a - .5, -.36), (a - .12, -.16), (a - .12, .16), (a - .5, .36), (-a, .36)], .19, .07, mat('3B4F58', .6), .02)
    for i in range(7):
        box(-a + .55 + i * .56, -.05, .258, .3, .035, .012, mat(DECK), 0)
    for y in (-.31, .19):
        box(-.2, y, .258, l - 1.1, .02, .012, mat('FFC765'), 0)
    box(.35, .27, .25, .62, .15, .2, mat(STEEL), .03)
    box(.42, .27, .44, .34, .12, .13, mat('FFFAF0'), .02)
    pipe([(.4, .27, .5), (.4, .27, .84)], .015, mat(DARK))
    tube(.16, .27, .44, .06, .055, .13, mat(RED), .01, 20)
    for x, y in ((-1.9, -.17), (-1.4, .1), (-.85, -.17), (1.45, -.12)):
        ball(x, y, .31, .06, mat('FFFAF0'), (2.6, .75, .8))
        box(x + .02, y, .3, .09, .32, .018, mat(RED), .008)
        box(x - .13, y, .31, .05, .13, .016, mat(RED), .006)


def cruiser():
    hull(3.86, .31)
    turret(1.18)
    turret(.78)
    bridge(.32, .42)
    funnel(-.14)
    funnel(-.46)
    box(-.86, 0, .22, .34, .3, .12, mat(STEEL), .03)
    turret(-1.32, -1)


def destroyer():
    hull(2.86, .28)
    turret(.72)
    bridge(.26, .32)
    funnel(-.18, .2)
    turret(-.86, -1)


def submarine():
    m = mat('F2B53A', .35)
    ball(0, 0, .13, .24, m, (5.8, 1, .82))
    box(-.3, 0, .26, 1.5, .2, .06, mat('D9962A', .6), .025)
    box(.12, 0, .28, .46, .17, .26, m, .06)
    box(.12, 0, .52, .4, .13, .025, mat(RED), .01)
    pipe([(.16, 0, .5), (.16, 0, .82), (.27, 0, .83)], .02, mat(STEEL, .25, .6))
    for y in (-1, 1):
        box(-1.18, y * .2, .14, .2, .24, .03, mat(RED), .012)
        box(.75, y * .22, .16, .18, .16, .03, mat(RED), .012)


def torpedo():
    hull(1.84, .25)
    box(.08, 0, .22, .44, .3, .16, mat('FFFAF0'), .04)
    box(.31, 0, .28, .03, .24, .07, mat(DARK), .005)
    pipe([(0, 0, .36), (0, 0, .62)], .014, mat(DARK))
    for y in (-.17, .17):
        pipe([(-.62, y, .27), (-.12, y, .27)], .045, mat(RED))


def fire():
    for x, y, s, c in ((0, 0, 1, 'EF4A26'), (-.13, .02, .66, 'EF4A26'), (.14, .03, .72, 'EF4A26'), (0, -.12, .7, 'FF9A2E'), (.01, -.2, .42, 'FFE07A')):
        m = mat(c, .5, 0, .75)
        ball(x, y, .17 * s, .17 * s, m)
        pipe([(x, y, .2 * s), (x + .03, y, .42 * s), (x - .02, y, .7 * s)], .15 * s, m, [1, .62, .04])


def navy():
    torpedo()
    pipe([(0, 0, .6), (0, 0, 1.05)], .02, mat(DARK))
    box(-.17, 0, .82, .32, .02, .2, mat(RED), .008)
    tube(0, 0, -.14, 1.1, 1.14, .16, mat('2E86D1', .2), .05, 64)
    for a in range(9):
        t = a * 2 * math.pi / 9 + .2
        ball(.93 * math.cos(t), .93 * math.sin(t), .02, .08, mat('FFF4E0', .4), (1.5, .8, .5), (0, 0, t + 1.57))


def above(side, down):
    """The camera over the squares, instead of fitted to the model."""
    if down:
        e = bpy.data.objects.new('turn', None)
        bpy.context.collection.objects.link(e)
        e.rotation_euler = (0, 0, math.pi / 2)
        stretch = bpy.data.objects.new('stretch', None)
        bpy.context.collection.objects.link(stretch)
        stretch.scale = (1, 1 / math.sin(TILT), 1)
        e.parent = stretch
        for o in [o for o in bpy.data.objects if o.type in ('MESH', 'CURVE')]:
            o.parent = e
    cam = r.light_and_camera()
    d = Vector((0, -math.cos(TILT), math.sin(TILT)))
    cam.data.ortho_scale = side
    cam.location = Vector((0, 0, .1)) + d * 12
    cam.rotation_euler = (-d).to_track_quat('-Z', 'Y').to_euler()


def render_all():
    fleet = [(carrier, 5), (cruiser, 4), (destroyer, 3), (submarine, 3), (torpedo, 2)]
    for down in (False, True):
        for i, (ship, side) in enumerate(fleet):
            shoot(('shipdown' if down else 'ship') + str(i), ship, side * 80, lambda: above(side, down))
    shoot('fire', fire, 160, lambda: r.frame(r.light_and_camera(), (.1, -1, .4)))
    shoot('navy', navy, 256, lambda: r.frame(r.light_and_camera()))


def shoot(name, build, size, look):
    if r.ONLY and not any(name.startswith(o) for o in r.ONLY):
        return
    for o in list(bpy.data.objects):
        bpy.data.objects.remove(o, do_unlink=True)
    build()
    look()
    s = bpy.context.scene
    s.render.resolution_x = s.render.resolution_y = size
    s.render.filepath = f'{r.OUT}/{name}.png'
    bpy.ops.render.render(write_still=True)
