"""Models the games' pieces and renders them as small transparent PNGs.

  /Applications/Blender.app/Contents/MacOS/Blender -b --factory-startup -P render.py -- <out dir> [name ...]

Everything is built from primitives here: no downloaded model, nothing to license.
"""
import math
import os
import sys

import bpy
from mathutils import Vector

ARGS = sys.argv[sys.argv.index('--') + 1:]
OUT, ONLY = ARGS[0], ARGS[1:]
PLAYERS = ['EF4A26', 'FFC765', '3AA893', '7A5FE0', '2E86D1', 'FFF4E0']
CREAM, INK, SLATE, RED, GOLD, WOOD, GLASS = 'FFE9C4', '0A211B', '33474F', 'D8402A', 'E8A93A', '9A5B34', 'FFB640'


# ---------------------------------------------------------------- helpers
def linear(h):
    return tuple((v / 12.92 if v <= .04045 else ((v + .055) / 1.055) ** 2.4) for v in (int(h[i:i + 2], 16) / 255 for i in (0, 2, 4))) + (1,)


def mat(color, rough=.32, metal=0.0, glow=0.0):
    key = f'{color}-{rough}-{metal}-{glow}'
    m = bpy.data.materials.get(key)
    if m:
        return m
    m = bpy.data.materials.new(key)
    m.use_nodes = True
    b = m.node_tree.nodes['Principled BSDF']
    b.inputs['Base Color'].default_value = linear(color)
    b.inputs['Roughness'].default_value = rough
    b.inputs['Metallic'].default_value = metal
    b.inputs['Coat Weight'].default_value = .5 if not metal else 0
    b.inputs['Coat Roughness'].default_value = .15
    if glow:
        b.inputs['Emission Color'].default_value = linear(color)
        b.inputs['Emission Strength'].default_value = glow
    return m


def done(o, m, bevel=0.0, smooth=True, segments=3):
    o.data.materials.append(m)
    if bevel:
        b = o.modifiers.new('bevel', 'BEVEL')
        b.width, b.segments = bevel, segments
        b.limit_method = 'ANGLE'
    if smooth:
        for p in o.data.polygons:
            p.use_smooth = True
        o.modifiers.new('normals', 'WEIGHTED_NORMAL')
    return o


def box(x, y, z, w, d, h, m, bevel=.03, rot=(0, 0, 0)):
    """x, y: centre; z: bottom."""
    bpy.ops.mesh.primitive_cube_add(size=1, location=(x, y, z + h / 2), rotation=rot)
    o = bpy.context.object
    o.scale = (w, d, h)
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)
    return done(o, m, bevel)


def tube(x, y, z, r1, r2, h, m, bevel=.02, verts=48, rot=(0, 0, 0)):
    bpy.ops.mesh.primitive_cone_add(vertices=verts, radius1=r1, radius2=r2, depth=h, location=(x, y, z + h / 2), rotation=rot)
    return done(bpy.context.object, m, bevel)


def ball(x, y, z, r, m, scale=(1, 1, 1), rot=(0, 0, 0)):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=48, ring_count=24, radius=r, location=(x, y, z), rotation=rot)
    o = bpy.context.object
    o.scale = scale
    return done(o, m)


def ring(x, y, z, r, thick, m, rot=(0, 0, 0)):
    bpy.ops.mesh.primitive_torus_add(major_radius=r, minor_radius=thick, major_segments=48, minor_segments=14, location=(x, y, z), rotation=rot)
    return done(bpy.context.object, m)


def solid(points, depth, m, y=0.0, bevel=.02):
    """An outline in the x/z plane, given a thickness along y."""
    n = len(points)
    verts = [(x, y - depth / 2, z) for x, z in points] + [(x, y + depth / 2, z) for x, z in points]
    faces = [list(range(n)), list(range(2 * n - 1, n - 1, -1))] + [[i, i + n, (i + 1) % n + n, (i + 1) % n] for i in range(n)]
    me = bpy.data.meshes.new('solid')
    me.from_pydata(verts, [], faces)
    o = bpy.data.objects.new('solid', me)
    bpy.context.collection.objects.link(o)
    bpy.context.view_layer.objects.active = o
    bpy.ops.object.select_all(action='DESELECT')
    o.select_set(True)
    bpy.ops.object.mode_set(mode='EDIT')
    bpy.ops.mesh.select_all(action='SELECT')
    bpy.ops.mesh.normals_make_consistent(inside=False)
    bpy.ops.object.mode_set(mode='OBJECT')
    return done(o, m, bevel)


def pipe(points, radius, m, taper=None):
    cu = bpy.data.curves.new('pipe', 'CURVE')
    cu.dimensions, cu.bevel_depth, cu.bevel_resolution, cu.use_fill_caps = '3D', radius, 8, True
    s = cu.splines.new('BEZIER')
    s.bezier_points.add(len(points) - 1)
    for i, (p, co) in enumerate(zip(s.bezier_points, points)):
        p.co = co
        p.handle_left_type = p.handle_right_type = 'AUTO'
        p.radius = taper[i] if taper else 1
    o = bpy.data.objects.new('pipe', cu)
    bpy.context.collection.objects.link(o)
    cu.materials.append(m)
    return o


def plinth(m):
    """The round foot every pawn stands on, with a brass rim."""
    tube(0, 0, 0, .62, .58, .14, m, .03, 64)
    ring(0, 0, .14, .56, .022, mat(GOLD, .25, .9))


# ---------------------------------------------------------------- the pawns
def lighthouse(c):
    m, w = mat(c), mat(CREAM)
    plinth(m)
    ball(0, 0, .12, .46, mat(SLATE, .7), (1, 1, .32))
    radii = [.31, .285, .26, .235, .21, .185]
    for i in range(5):
        tube(0, 0, .2 + i * .24, radii[i], radii[i + 1], .24, w if i % 2 else m, 0)
    tube(0, 0, 1.4, .29, .29, .05, mat(INK), .01)
    ring(0, 0, 1.52, .27, .014, mat(INK))
    for a in range(8):
        tube(.27 * math.cos(a * math.pi / 4), .27 * math.sin(a * math.pi / 4), 1.44, .012, .012, .09, mat(INK), 0, 8)
    tube(0, 0, 1.45, .15, .15, .2, mat(GLASS, .1, 0, 2.2), 0)
    tube(0, 0, 1.65, .21, .02, .2, m, .01)
    ball(0, 0, 1.88, .04, mat(GOLD, .2, .9))
    box(0, -.27, .22, .13, .08, .22, mat(INK), .02)
    box(0, -.235, .78, .08, .04, .12, mat(INK), .01)


def sailboat(c):
    m = mat(c)
    plinth(m)
    ball(0, 0, .13, .5, mat('2F7F86', .15), (1, 1, .16))
    hull = [(-.62, .52), (.66, .56), (.46, .24), (-.44, .24)]
    solid(hull, .34, m, bevel=.09)
    box(0, 0, .5, 1.12, .3, .05, mat(WOOD, .5), .02)
    tube(.02, 0, .52, .025, .018, 1.36, mat(WOOD, .5), 0, 16)
    solid([(-.04, .66), (-.04, 1.8), (-.58, .66)], .035, mat(CREAM, .6), bevel=.01)
    solid([(.08, .66), (.08, 1.62), (.58, .66)], .035, mat(c, .6), bevel=.01)
    solid([(.02, 1.84), (.22, 1.9), (.02, 1.97)], .02, mat(RED if c != PLAYERS[0] else CREAM), bevel=.005)


def train(c):
    """A front view, nose towards the viewer, like a TGV entering the station."""
    m = mat(c)
    plinth(m)
    for x in (-.2, .2):
        box(x, 0, .14, .05, 1.06, .04, mat(SLATE, .3, .8), .005)
    prof = [(-.62, .24), (-.62, .5), (-.4, .72), (-.05, .98), (.5, 1.02), (.5, .24)]
    o = solid(prof, .62, m, bevel=.1)
    o.rotation_euler = (0, 0, math.radians(62))
    d = Vector((math.cos(math.radians(62)), math.sin(math.radians(62)), 0))
    s = Vector((-d.y, d.x, 0))
    at = lambda a, b, z: tuple(d * a + s * b + Vector((0, 0, z)))
    g = box(*at(-.26, 0, .8), .3, .46, .05, mat(INK, .08), .02, (0, math.radians(-37), math.radians(62)))
    for b in (-.2, .2):
        ball(*at(-.6, b, .42), .055, mat(GLASS, .1, 0, 3))
    for b in (-.315, .315):
        for a in (.02, .2, .38):
            box(*at(a, b, .66), .12, .02, .14, mat(INK, .1), .01, (0, 0, math.radians(62)))
        box(*at(.0, b, .44), .9, .02, .07, mat(CREAM), .005, (0, 0, math.radians(62)))


def crepe(c):
    """The billig, a folded crêpe and its butter."""
    m = mat(c)
    plinth(m)
    tube(0, 0, .14, .5, .54, .26, m, .04, 64)
    tube(0, 0, .4, .6, .6, .07, mat('24302F', .45, .5), .02, 64)
    for a in (-.5, .5):
        pipe([(a, -.1, .28), (a * 1.42, -.1, .3), (a * 1.42, .12, .3), (a, .12, .28)], .03, mat(GOLD, .25, .9))
    tube(0, 0, .47, .5, .5, .025, mat('F0B75A', .55), .01, 64)
    fold = [(0, 0)] + [(.46 * math.cos(math.radians(a)), .46 * math.sin(math.radians(a))) for a in range(200, 291, 9)]
    for i in range(3):
        o = solid(fold, .03, mat(['F3C36B', 'DE9A40', 'F6CF80'][i], .55), bevel=.01)
        o.rotation_euler = (math.radians(-90), 0, math.radians(8 * i))
        o.location = (.02, 0, .515 + i * .036)
    box(.0, -.2, .63, .15, .13, .07, mat('FFE27A', .3), .02, (0, 0, .4))
    pipe([(-.36, .1, .54), (-.4, .22, .74), (-.42, .3, .96)], .032, mat(WOOD, .5))
    box(-.35, .06, .5, .3, .1, .035, mat(WOOD, .5), .01, (0, 0, .5))


def suitcase(c):
    m = mat(c, .4)
    plinth(m)
    box(0, 0, .2, .98, .42, .8, m, .09)
    for x in (-.3, .3):
        box(x, 0, .19, .1, .45, .83, mat(WOOD, .55), .02)
        box(x, -.235, .62, .14, .03, .1, mat(GOLD, .22, .9), .01)
    for x in (-.47, .47):
        for z in (.2, .9):
            box(x, -.19, z, .1, .1, .1, mat(GOLD, .22, .9), .03)
    pipe([(-.17, 0, 1.0), (-.15, 0, 1.14), (.15, 0, 1.14), (.17, 0, 1.0)], .038, mat(WOOD, .5))
    tube(.02, -.212, .37, .13, .13, .02, mat(CREAM), .004, 40, (math.radians(90), 0, 0))
    solid([(-.12, .26), (.14, .3), (.12, .42), (-.14, .38)], .02, mat(RED if c != PLAYERS[0] else '2E86D1'), y=-.22, bevel=.004)


def umbrella(c):
    m, w = mat(c, .45), mat(CREAM, .45)
    plinth(m)
    ball(0, 0, .13, .42, mat('2F7F86', .08), (1, .8, .12))
    n, rows = 8, 6
    for k in range(n):
        a0, a1 = k * 2 * math.pi / n + .39, (k + 1) * 2 * math.pi / n + .39
        verts, faces = [], []
        for i in range(rows + 1):
            t = i / rows
            r, z = .74 * math.sin(t * math.pi / 2), 1.62 - .5 * (1 - math.cos(t * math.pi / 2)) - .02 * t
            for j in range(5):
                s = j / 4
                a, dip = a0 + (a1 - a0) * s, 1 - .1 * math.sin(math.pi * s) * t
                verts.append((r * dip * math.cos(a), r * dip * math.sin(a), z + .05 * math.sin(math.pi * s) * t ** 3))
        for i in range(rows):
            for j in range(4):
                p = i * 5 + j
                faces.append((p, p + 1, p + 6, p + 5))
        me = bpy.data.meshes.new('gore')
        me.from_pydata(verts, [], faces)
        o = bpy.data.objects.new('gore', me)
        bpy.context.collection.objects.link(o)
        done(o, w if k % 2 else m)
        o.modifiers.clear()
        o.modifiers.new('thick', 'SOLIDIFY').thickness = .02
    tube(0, 0, .3, .022, .022, 1.4, mat(WOOD, .4), 0, 16)
    ball(0, 0, 1.68, .035, mat(GOLD, .2, .9))
    pipe([(0, 0, .5), (0, 0, .34), (.07, 0, .25), (.15, 0, .3), (.16, 0, .38)], .036, mat(WOOD, .4))


def goose(c):
    """White geese that all look alike, told apart by scarf and foot."""
    white, m, orange = mat('FBF3E4', .5), mat(c, .6), mat('F0852A', .4)
    plinth(m)
    ball(.08, 0, .58, .4, white, (1.18, .84, .84), (0, math.radians(-10), 0))
    solid([(.4, .62), (.66, .92), (.62, .56)], .2, white, bevel=.06)
    for y in (-.3, .3):
        ball(.14, y, .62, .28, mat('EADFCB', .55), (1.2, .28, .72), (0, math.radians(-16), 0))
    pipe([(-.16, 0, .68), (-.33, 0, .95), (-.27, 0, 1.24), (-.32, 0, 1.44)], .125, white, [1.5, 1.0, .82, .95])
    ball(-.34, 0, 1.46, .16, white, (1.12, .92, .95))
    ball(-.55, 0, 1.42, .1, orange, (1.35, .75, .5))
    for y in (-.13, .13):
        ball(-.4, y, 1.51, .028, mat(INK, .1))
    ring(-.31, 0, 1.12, .125, .058, m, (0, math.radians(8), 0))
    box(-.3, -.19, .8, .11, .05, .32, m, .02, (math.radians(-10), math.radians(6), 0))
    for y in (-.13, .13):
        tube(.08, y, .16, .03, .03, .16, orange, 0, 12)
        box(.01, y, .15, .22, .14, .03, orange, .01)


# ---------------------------------------------------------------- buildings
def house(_):
    """A Breton cottage: white walls, slate roof, a chimney at each end, blue shutters."""
    wall, slate, blue, stone = mat('FFF6E6', .7), mat('3E5560', .5), mat('2E86D1', .4), mat('B79F7E', .8)
    box(0, 0, 0, 1.3, .84, .08, stone, .02)
    solid([(-.4, .06), (.4, .06), (.4, .66), (0, 1.12), (-.4, .66)], 1.16, wall, bevel=.015).rotation_euler = (0, 0, math.radians(90))
    for side in (-1, 1):
        box(0, side * .235, .82, 1.28, .68, .06, slate, .015, (side * math.radians(-49), 0, 0))
    for x in (-.53, .53):
        box(x, 0, .86, .17, .24, .44, stone, .02)
        tube(x, 0, 1.3, .05, .045, .09, mat('C8643A', .6), .005, 20)
    box(0, -.415, .08, .2, .04, .4, blue, .015)
    for x in (-.36, .36):
        box(x, -.41, .28, .17, .03, .24, mat(GLASS, .2, 0, .45), .01)
        for s in (-.13, .13):
            box(x + s, -.42, .27, .075, .03, .26, blue, .008)


def hotel(_):
    """A seaside hotel: three floors of lit windows, balconies, a mansard roof and its sign."""
    wall, slate, trim, brass = mat('E2A56B', .6), mat('33474F', .45), mat(CREAM, .5), mat(GOLD, .22, .9)
    box(0, 0, 0, 1.46, .98, .1, mat('B79F7E', .8), .02)
    box(0, 0, .08, 1.3, .84, 1.36, wall, .02)
    for f in range(3):
        z = .22 + f * .43
        box(0, 0, z + .32, 1.36, .9, .045, trim, .01)
        for x in (-.44, 0, .44):
            if f == 0 and x == 0:
                box(0, -.43, .1, .28, .04, .4, mat(INK, .3), .02)
                box(0, -.56, .5, .46, .3, .045, mat(RED), .01, (math.radians(14), 0, 0))
                continue
            box(x, -.425, z, .22, .03, .27, mat(GLASS, .2, 0, .55), .01)
            if f:
                box(x, -.47, z - .03, .32, .1, .03, trim, .008)
                ring_rail = box(x, -.515, z + .06, .32, .012, .014, mat(INK), 0)
        box(.655, -.2, z, .03, .18, .27, mat(GLASS, .2, 0, .55), .01)
        box(.655, .2, z, .03, .18, .27, mat(GLASS, .2, 0, .55), .01)
    solid([(-.68, 1.44), (.68, 1.44), (.5, 1.84), (-.5, 1.84)], .92, slate, bevel=.03)
    for x in (-.3, .3):
        box(x, -.44, 1.5, .2, .12, .24, trim, .02)
        box(x, -.505, 1.54, .12, .02, .16, mat(GLASS, .2, 0, .55), .005)
    tube(0, 0, 1.84, .015, .012, .42, brass, 0, 12)
    solid([(.01, 2.05), (.34, 2.1), (.01, 2.25)], .02, mat(RED), bevel=.004)


# ---------------------------------------------------------------- squares of the board
def plane(_):
    w, r = mat(CREAM, .3), mat(RED, .35)
    ball(0, 0, .6, .24, w, (3.4, 1, 1))
    solid([(-.78, .62), (-.98, 1.14), (-.72, 1.14), (-.42, .7)], .06, r, bevel=.02)
    for s in (-1, 1):
        o = solid([(.22, 0), (-.16, .98 * s), (-.42, .98 * s), (-.2, 0)], .05, w, bevel=.015)
        o.rotation_euler = (math.radians(-90 if s > 0 else 90), 0, 0) if False else (math.radians(-90), 0, 0)
        o.location = (0, 0, .56)
        t = solid([(-.62, 0), (-.8, .36 * s), (-.94, .36 * s), (-.84, 0)], .035, r, bevel=.01)
        t.rotation_euler = (math.radians(-90), 0, 0)
        t.location = (0, 0, .68)
        ball(.08, .42 * s, .44, .1, mat(SLATE, .3, .5), (1.7, 1, 1))
    box(.66, 0, .66, .16, .26, .07, mat(INK, .1), .03, (0, math.radians(28), 0))
    for i in range(7):
        ball(.42 - i * .14, -.235, .66, .03, mat(INK, .1))


def prison(_):
    stone, iron = mat('A9A08C', .8), mat('2A3336', .35, .8)
    box(0, .1, 0, 1.3, .5, 1.36, stone, .03)
    for x in (-.54, -.18, .18, .54):
        box(x, .1, 1.36, .22, .5, .18, stone, .02)
    box(0, -.13, .3, .84, .1, .78, mat('101A18', .9), .02)
    for x in (-.3, -.1, .1, .3):
        tube(x, -.2, .28, .034, .034, .82, iron, 0, 16)
    box(0, -.2, .66, .84, .05, .06, iron, .01)
    box(0, -.21, .24, .94, .08, .07, stone, .01)


def beach(_):
    tube(0, 0, 0, .78, .74, .1, mat('EBCB8B', .9), .03, 64)
    n = 10
    for k in range(n):
        a0, a1 = k * 2 * math.pi / n, (k + 1) * 2 * math.pi / n
        me = bpy.data.meshes.new('p')
        me.from_pydata([(0, 0, 1.4), (.66 * math.cos(a0), .66 * math.sin(a0), 1.08), (.66 * math.cos(a1), .66 * math.sin(a1), 1.08)], [], [(0, 1, 2)])
        o = bpy.data.objects.new('p', me)
        bpy.context.collection.objects.link(o)
        o.data.materials.append(mat(RED if k % 2 else CREAM, .6))
        o.rotation_euler = (math.radians(14), 0, 0)
    tube(0, .0, .05, .028, .028, 1.36, mat(WOOD, .5), 0, 16, (math.radians(14), 0, 0)).location.y = -.16
    box(.2, -.36, .1, .7, .3, .035, mat('2E86D1', .7), .01, (0, 0, .25))
    ball(-.42, -.4, .22, .14, mat('FFC765', .4))


def card(_):
    for i, lean in enumerate((9, -7)):
        a = math.radians(lean)
        box(.12 - .12 * i, .2 - .2 * i, .03, .96, .07, 1.32, mat(['FFC765', CREAM][i], .5), .05, (0, a, 0))
    pipe([(-.22, -.06, .92), (-.18, -.06, 1.12), (.06, -.06, 1.16), (.16, -.06, .96), (.02, -.06, .76), (-.01, -.06, .56)], .065, mat(RED))
    ball(-.01, -.06, .34, .085, mat(RED))


def tax(_):
    for x, y, n in ((-.34, .16, 7), (.32, .2, 4), (.0, -.3, 3)):
        for i in range(n):
            tube(x + .02 * (i % 2), y, i * .1, .29, .29, .09, mat(GOLD, .25, .85), .015, 48)
            ring(x + .02 * (i % 2), y, i * .1 + .09, .2, .012, mat('B87A1C', .3, .9))


def luggage(_):
    suitcase('2E86D1')
    for o in list(bpy.context.scene.objects)[:2]:  # no foot: it fell off the trolley
        bpy.data.objects.remove(o, do_unlink=True)


def start(_):
    tube(0, 0, 0, .6, .56, .12, mat(CREAM, .5), .03, 64)
    tube(-.3, 0, .1, .035, .03, 1.6, mat(WOOD, .4), 0, 16)
    for i in range(4):
        for j in range(3):
            box(-.16 + i * .22, .04 * math.sin(i * 1.3), 1.0 + j * .22, .222, .03, .222, mat(INK if (i + j) % 2 else CREAM, .6), 0)
    ball(-.3, 0, 1.74, .06, mat(GOLD, .2, .9))


def police(_):
    iron = mat('C9D2D4', .18, .95)
    for x in (-.36, .36):
        ring(x, 0, .5, .3, .075, iron, (math.radians(72), 0, math.radians(20 if x < 0 else -20)))
    for i in range(4):
        ring(-.09 + i * .06, -.02, .86 + .05 * math.sin(i * 1.05), .07, .02, iron, (math.radians(90 * (i % 2)), .5, 0))
    box(-.36, -.02, .82, .2, .14, .12, iron, .02)
    box(.36, -.02, .82, .2, .14, .12, iron, .02)


# ---------------------------------------------------------------- the menu's own pictures
def blocks(_):
    shapes = {RED: [(0, 0), (1, 0), (2, 0), (1, 1)], 'FFC765': [(3, 0), (3, 1), (3, 2), (2, 2)], '2E86D1': [(0, 1), (0, 2), (0, 3), (1, 3)]}
    for color, cells in shapes.items():
        for x, z in cells:
            box((x - 1.5) * .5, 0, z * .5, .48, .48, .48, mat(color), .06)


def cards(_):
    for i, (x, lean, color) in enumerate(((-.42, -10, RED), (.38, 8, 'FFC765'))):
        a = math.radians(lean)
        box(x, .18 * i, .06, .84, .08, 1.18, mat(CREAM, .5), .05, (0, a, 0))
        n = Vector((math.sin(a), 0, math.cos(a)))
        c = Vector((x, .18 * i - .05, .65))
        ball(c.x, c.y, c.z, .25, mat(color), (1, .16, 1))
        ball(c.x + n.x * .12, c.y - .04, c.z + .1, .07, mat(GOLD, .2, .9))


def pong(_):
    box(-.62, 0, 0, .2, .3, 1.1, mat(RED), .07)
    box(.72, 0, .5, .2, .3, 1.1, mat('2E86D1'), .07)
    for i, r in enumerate((.16, .1, .07, .045)):
        ball(.2 - i * .19, 0, 1.12 - i * .2, r, mat(CREAM, .3))


def pencil(_):
    box(0, 0, 0, 1.5, 1.2, .05, mat('FFF4E0', .6), .02)
    pipe([(-.55, -.3, .07), (-.3, -.05, .07), (-.12, -.36, .07), (.08, -.12, .07), (.2, -.2, .07)], .035, mat('2E86D1', .4))
    tip, d = Vector((.2, -.2, .09)), Vector((.35, .3, .82)).normalized()
    rot = d.to_track_quat('Z', 'Y').to_euler()
    at = 0
    for length, r1, r2, m in ((.09, .005, .04, mat('2E86D1')), (.17, .04, .12, mat('F0C48A', .6)), (.95, .12, .12, mat(RED)), (.1, .125, .125, mat(GOLD, .2, .9)), (.13, .11, .1, mat('F7A8A0', .6))):
        c = tip + d * (at + length / 2)
        tube(c.x, c.y, c.z - length / 2, r1, r2, length, m, 0, 32, rot)
        at += length


# ---------------------------------------------------------------- the studio
def studio(size):
    s = bpy.context.scene
    s.render.engine = 'CYCLES'
    prefs = bpy.context.preferences.addons['cycles'].preferences
    try:
        prefs.compute_device_type = 'METAL'
        prefs.get_devices()
        for d in prefs.devices:
            d.use = True
        s.cycles.device = 'GPU'
    except TypeError:
        pass
    s.cycles.samples, s.cycles.use_denoising = 48, True
    s.render.film_transparent = True
    s.render.resolution_x = s.render.resolution_y = size
    s.render.image_settings.file_format, s.render.image_settings.color_mode = 'PNG', 'RGBA'
    s.view_settings.view_transform = 'Standard'
    s.world = s.world or bpy.data.worlds.new('w')
    s.world.use_nodes = True
    s.world.node_tree.nodes['Background'].inputs[0].default_value = (.95, .93, .85, 1)
    s.world.node_tree.nodes['Background'].inputs[1].default_value = .55


def light_and_camera():
    """Sun from the upper left, as on the blocks of Look; the camera sees front, top and right side."""
    for loc, power, size, color in (((-4, -5, 6.5), 520, 2.2, (1, .93, .8)), ((5, -3, 2.5), 90, 4, (.7, .95, .9)), ((0, 5, 4), 160, 3, (1, .8, .55))):
        bpy.ops.object.light_add(type='AREA', location=loc)
        l = bpy.context.object
        l.data.energy, l.data.size, l.data.color = power, size, color
        l.rotation_euler = (Vector((0, 0, .7)) - Vector(loc)).to_track_quat('-Z', 'Y').to_euler()
    bpy.ops.object.camera_add()
    cam = bpy.context.object
    cam.data.type = 'ORTHO'
    bpy.context.scene.camera = cam
    return cam


def frame(cam, view=(.42, -1, .5)):
    """Fits the camera to the model: it stands on the bottom edge, centred, with a small margin."""
    bpy.context.view_layer.update()
    dg = bpy.context.evaluated_depsgraph_get()
    pts = []
    for o in bpy.context.scene.objects:
        if o.type in ('MESH', 'CURVE'):
            e = o.evaluated_get(dg)
            me = e.to_mesh()
            pts += [e.matrix_world @ v.co for v in me.vertices]
            e.to_mesh_clear()
    d = Vector(view).normalized()
    q = (-d).to_track_quat('-Z', 'Y')
    right, up = q @ Vector((1, 0, 0)), q @ Vector((0, 1, 0))
    xs, ys = [p.dot(right) for p in pts], [p.dot(up) for p in pts]
    span = max(max(xs) - min(xs), max(ys) - min(ys)) * 1.04
    centre = right * (max(xs) + min(xs)) / 2 + up * (min(ys) + span * .48)
    cam.data.ortho_scale = span
    cam.location = centre + d * 12
    cam.rotation_euler = q.to_euler()


def render(name, build, arg, size):
    if ONLY and not any(name.startswith(o) for o in ONLY):
        return
    for o in list(bpy.data.objects):
        bpy.data.objects.remove(o, do_unlink=True)
    build(arg)
    frame(light_and_camera())
    bpy.context.scene.render.resolution_x = bpy.context.scene.render.resolution_y = size
    bpy.context.scene.render.filepath = os.path.join(OUT, name + '.png')
    bpy.ops.render.render(write_still=True)


studio(192)
for shape in (lighthouse, sailboat, train, crepe, suitcase, umbrella, goose):
    for i, color in enumerate(PLAYERS):
        render(f'{shape.__name__}{i}', shape, color, 192)
for shape in (house, hotel, plane, prison, beach, card, tax, luggage, start, police):
    render(shape.__name__, shape, None, 192)
for shape in (blocks, cards, pong, pencil):
    render(shape.__name__, shape, None, 256)
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import wolves  # noqa: E402  (needs the helpers above)
for card in wolves.CARDS:
    render(card.__name__, card, None, 256)

import chess  # noqa: E402
for figure in (chess.pawn, chess.rook, chess.bishop, chess.knight, chess.queen, chess.king):
    for side in range(2):
        render(f'{figure.__name__}{side}', figure, side, 192)
for figure in (chess.hearts, chess.mahjong, chess.mine, chess.billiard):
    render(figure.__name__, figure, None, 256)

import family  # noqa: E402
family.render_all()

import navy  # noqa: E402
navy.render_all()

import trials  # noqa: E402
trials.render_all(render)

import horses  # noqa: E402
horses.render_all(render)

import cards as table  # noqa: E402  (cards is already the picture of Memory)
for figure in (table.poker, table.eights, table.war, table.belote, table.president, table.chips):
    render(figure.__name__, figure, None, 256)

import christmas  # noqa: E402
christmas.render_all()

import feast  # noqa: E402
feast.render_all(render)

import seasons  # noqa: E402
seasons.render_all()

import powers  # noqa: E402
powers.render_all(render)

import village  # noqa: E402  (last: it changes the light of the world)
village.render_all()
