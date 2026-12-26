"""What stands between the clocks for Valentine's Day, Easter, the 14th of July and Halloween. Loaded by render.py, whose helpers it uses."""
import math
import random

import bmesh
import bpy

from __main__ import CREAM, GOLD, INK, ONLY, OUT, RED, ball, box, done, frame, light_and_camera, mat, pipe, ring, solid, tube

BLUE, WHITE = '2456B8', 'FFF8EC'


def LAMP(strength=1.8):
    return mat('FFA53A', .4, 0, strength)


def mesh(name, verts, faces, m, smooth=True):
    me = bpy.data.meshes.new(name)
    me.from_pydata(verts, [], faces)
    o = bpy.data.objects.new(name, me)
    bpy.context.collection.objects.link(o)
    me.materials.append(m)
    for p in me.polygons:
        p.use_smooth = smooth
    return o


def lathe(rows, turns, at, name, m):
    """A closed skin: at(row, turn) gives each point; the first and the last row meet in one point."""
    verts = [at(i, j) for i in range(rows + 1) for j in range(turns)]
    faces = [(i * turns + j, i * turns + (j + 1) % turns, (i + 1) * turns + (j + 1) % turns, (i + 1) * turns + j) for i in range(rows) for j in range(turns)]
    faces += [list(range(turns))[::-1], list(range(rows * turns, (rows + 1) * turns))]  # closed at both ends: it can be cut into
    return mesh(name, verts, faces, m)


# ---------------------------------------------------------------- Halloween
def skin(x, y, r, tall, ribs, inner=1.0):
    def at(i, j):
        up, a = math.pi * i / 40, 2 * math.pi * j / 160
        rib = 1 - .13 * (1 - abs(math.sin(a * ribs / 2)) ** .6)
        q = r * inner * math.sin(max(.001, min(math.pi - .001, up))) ** .8 * rib
        dip = .16 * r * math.exp(-(q / (r * .32)) ** 2) * (1 if up < math.pi / 2 else -.4)
        return x + q * math.cos(a), y + q * math.sin(a), r * tall * (1 + inner * math.cos(up)) - dip
    return at


def pumpkin(x, y, r, tall, color, face, turn):
    """Hollow, with a face cut out of it and a light inside."""
    o = lathe(40, 160, skin(x, y, r, tall, 11), 'pumpkin', mat(color, .3))
    inside = lathe(40, 160, skin(x, y, r, tall, 11, .8), 'inside', mat('FFB22E', .6, 0, 3.0))
    shell, bm = o.data, bmesh.new()  # its outside has to be known before anything is cut
    bm.from_mesh(shell)
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    bm.to_mesh(shell)
    bm.free()
    for shape in face:
        cut = solid([(px * r, pz * r) for px, pz in shape], r * 1.2, mat('F7C04A', .6), y=-r * .75, bevel=0)
        cut.location, cut.rotation_euler = (x, y, r * tall), (0, 0, turn)
        b = o.modifiers.new('cut', 'BOOLEAN')
        b.object, b.operation, b.solver = cut, 'DIFFERENCE', 'EXACT'
        cut.hide_render = True
    top = r * tall * 2 - .16 * r
    pipe([(x, y, top - .06), (x + r * .03, y, top + r * .16), (x + r * .2, y - r * .05, top + r * .36)], r * .1, mat('5E7A34', .6), [1.5, 1, .8])
    return o, inside


def grin(wide, teeth):
    """A mouth from ear to ear, with square teeth left in it."""
    up = [(-wide + 2 * wide * i / 16, -.16 - .2 * math.cos(math.pi * (i / 16 - .5)) ) for i in range(17)]
    low = [(x, z - .25 * math.cos(math.pi * (i / 16 - .5)) - .03) for i, (x, z) in enumerate(up)]
    for i in teeth:
        up[i] = (up[i][0], up[i][1] - .1)
        up[i + 1] = (up[i + 1][0], up[i + 1][1] - .1)
    return up + low[::-1]


def ghost(x, y, z, r):
    def at(i, j):
        t, a = i / 40, 2 * math.pi * j / 120
        if t < .4:
            u = t / .4 * math.pi / 2
            q, h = r * math.sin(max(u, .001)), r * math.cos(u)
        else:
            u = (t - .4) / .6
            q, h = r * (1 + .22 * u + .13 * u * u * math.sin(a * 7)), -r * 1.75 * u + r * .1 * u * math.sin(a * 7 + 1)
        return x + q * math.cos(a) + r * .3 * max(0, -h / r) ** 2 * .3, y + q * math.sin(a), z + h
    sheet = mat('F3F1FF', .55)
    lathe(40, 120, at, 'ghost', sheet)
    for way in (-1, 1):
        ball(x + way * r * .34, y - r * .93, z + r * .12, r * .13, mat(INK, .2), (1, .5, 1.5))
        ball(x + way * r * 1.05, y - r * .5, z - r * .45, r * .22, sheet, (1, .8, .8))
    ball(x, y - r * 1.0, z - r * .28, r * .12, mat(INK, .2), (1, .5, 1.3))


def halloween():
    bark = mat('4A3350', .8)
    pipe([(.25, .55, 0), (.18, .55, .9), (.32, .55, 1.6), (.12, .55, 2.3), (.2, .55, 2.95)], .15, bark, [1.6, 1, .75, .45, .12])
    for points, thick in (([(.28, .55, 1.4), (.75, .5, 1.75), (.95, .5, 2.2), (1.25, .5, 2.4)], .085), ([(.22, .55, 1.9), (-.35, .5, 2.2), (-.6, .5, 2.65), (-.95, .5, 2.75)], .075),
                          ([(.85, .5, 2.0), (1.15, .5, 1.95), (1.3, .5, 2.05)], .045), ([(-.42, .5, 2.3), (-.8, .5, 2.25), (-1.05, .5, 2.4)], .04), ([(.13, .55, 2.35), (.5, .5, 2.6), (.6, .5, 2.95)], .05)):
        pipe(points, thick, bark, [1.1] + [.75] * (len(points) - 2) + [.15])
    for x, z, drop in ((1.12, 2.0, .22), (-.88, 2.24, .2), (.55, 2.7, .2)):  # paper lanterns
        pipe([(x, .48, z), (x, .48, z - drop)], .009, mat(INK, .6))
        ball(x, .48, z - drop - .13, .13, LAMP(2.4), (1, 1, 1.1))
        for end in (-.135, .11):
            tube(x, .48, z - drop - .13 + end, .055, .055, .03, mat(INK, .5), .005, 24)
    ghost(-.72, .1, 1.42, .33)
    eye = lambda way: [(way * .16, .1), (way * .52, .16), (way * .36, .46)]
    pumpkin(-.1, -.35, .74, .74, 'F07A1E', [eye(-1), eye(1), [(-.08, -.04), (.08, -.04), (0, .12)], grin(.6, (5, 10))], .06)
    pumpkin(.86, -.62, .4, .82, 'F5A02A', [[(way * a, b) for a, b in ((.14, .08), (.44, .08), (.44, .36), (.14, .36))] for way in (-1, 1)] + [grin(.5, (6,))], -.2)
    ring(-.72, -.8, .05, .17, .05, mat('7A5FE0', .35))  # a small hat, fallen on the ground
    tube(-.72, -.8, .02, .25, .25, .03, mat('5B45B0', .5), .01)
    tube(-.72, -.8, .04, .16, .015, .42, mat('5B45B0', .5), .01)


# ---------------------------------------------------------------- Valentine's Day
def heart(x, y, z, size, color, lean=0.0, thick=.42):
    """Blown up like a balloon."""
    def edge(a):
        return .0625 * 16 * math.sin(a) ** 3, .0625 * (13 * math.cos(a) - 5 * math.cos(2 * a) - 2 * math.cos(3 * a) - math.cos(4 * a))

    def at(i, j):
        t = math.pi * i / 24
        px, pz = edge(2 * math.pi * j / 96)
        q = math.sin(max(.001, min(math.pi - .001, t))) ** .75
        px, pz = px * q, (pz + .1) * q - .1
        return px * size, -math.cos(t) * thick * size, pz * size
    o = lathe(24, 96, at, 'heart', mat(color, .14))
    o.location, o.rotation_euler = (x, y, z), (0, lean, 0)
    return o


def valentine():
    string = mat(CREAM, .5)
    for x, y, z, size, color, lean in ((-.62, .3, 2.05, .44, 'EF4A26', -.2), (.66, .3, 2.2, .42, 'F48AA0', .2), (.02, .1, 2.62, .5, RED, 0), (.0, -.15, 1.72, .33, 'FFD0D3', .05)):
        heart(x, y, z, size, color, lean)
        pipe([(x + size * math.sin(-lean), y, z - size * 1.05), (x * .55, y * .5, 1.2), (0, 0, .7)], .01, string)
    box(0, 0, 0, 1.02, .9, .62, mat('F6E3D0', .45), .03)
    box(0, 0, .6, 1.1, .98, .16, mat(RED, .35), .03)
    box(0, 0, -.004, .18, .91, .64, mat(RED, .35), .008)
    heart(0, -.47, .33, .2, 'EF4A26', 0, .3)
    for way in (-1, 1):  # the bow
        o = ring(way * .17, -.1, .86, .15, .045, mat('FFC765', .3), (math.radians(90), 0, 0))
        o.scale = (1.2, .8, 1)
    for x, y, tall in ((-.86, -.45, .5), (.84, -.55, .36), (1.08, -.3, .56)):  # candles
        tube(x, y, 0, .13, .13, .04, mat(GOLD, .25, .9), .01)
        tube(x, y, .04, .085, .085, tall, mat(WHITE, .45), .02)
        tube(x, y, tall + .03, .008, .008, .06, mat(INK, .6), 0, 8)
        ball(x, y, tall + .15, .05, LAMP(4), (1, 1, 1.75))
    rnd = random.Random(14)
    for i in range(16):  # petals on the ground
        a = rnd.uniform(3.3, 6.1)
        q = rnd.uniform(.85, 1.2)
        ball(q * math.cos(a), q * math.sin(a), .02, .06, mat(['EF4A26', 'F48AA0', RED][i % 3], .5), (1.2, .8, .25), (0, 0, a))


# ---------------------------------------------------------------- Easter
def egg(x, y, z, r, color, band, lean=(0, 0, 0)):
    o = ball(x, y, z, r, mat(color, .25), (1, 1, 1.3), lean)
    for k, up in enumerate((-.3, .3)):
        b = ring(x, y, z, r * math.cos(math.asin(up)) * .985, r * .075, mat(band, .3))
        b.rotation_euler = lean
        b.location = o.matrix_basis.to_3x3() @ __import__('mathutils').Vector((0, 0, up * r)) + o.location
    return o


def rabbit(x, y):
    choc, light = mat('7A4425', .2), mat('F6D9B0', .35)
    ball(x, y, .85, .56, choc, (1, .85, 1.25))
    ball(x, y - .32, .82, .36, light, (.95, .6, 1.25))
    ball(x, y - .06, 1.75, .42, choc, (1, .92, .95))
    for way in (-1, 1):
        ear = ball(x + way * .22, y, 2.42, .15, choc, (1, .6, 3.0), (0, way * .16, 0))
        ball(x + way * .225, y - .075, 2.42, .09, light, (1, .45, 3.6), (0, way * .16, 0))
        ball(x + way * .16, y - .43, 1.83, .05, mat(INK, .1), (1, .6, 1.25))
        ball(x + way * .145, y - .462, 1.85, .015, mat('FFFFFF', .2, 0, .4))
        ball(x + way * .09, y - .42, 1.64, .1, light, (1, .7, .8))
        ball(x + way * .29, y - .37, 1.67, .06, mat('F48AA0', .5), (1, .4, .8))
        ball(x + way * .46, y - .3, 1.12, .15, choc, (.8, .9, 1.5), (.5, way * -.4, 0))
    ball(x, y - .5, 1.72, .045, mat('E0607A', .3), (1.2, .7, .8))
    ring(x, y - .04, 1.36, .3, .055, mat(RED, .3))
    ball(x, y - .38, 1.3, .09, mat(GOLD, .15, .9))


def tulip(x, y, tall, color):
    green = mat('4C9A4A', .5)
    pipe([(x, y, 0), (x * 1.02, y, tall * .6), (x * 1.06, y, tall)], .024, green)
    ball(x + .07, y, tall * .38, .05, green, (.7, .5, 5), (0, .35, 0))
    ball(x - .07, y, tall * .32, .05, green, (.7, .5, 4.4), (0, -.35, 0))
    for k in range(6):
        a = k * math.pi / 3
        ball(x * 1.06 + .055 * math.cos(a), y + .055 * math.sin(a), tall + .1, .085, mat(color, .35), (.75, .75, 1.75), (-.12 * math.sin(a), .12 * math.cos(a), 0))


def easter():
    rabbit(.12, .35)
    straw = mat('D79B52', .6)
    for i in range(7):  # the basket, coil on coil
        ring(-.05, -.4, .07 + i * .075, .56 + .022 * i, .048, straw if i % 2 else mat('B97B38', .6))
    tube(-.05, -.4, 0, .54, .6, .4, mat('9C6530', .7), 0)
    rnd = random.Random(4)
    for i in range(170):
        a, q = rnd.uniform(0, 6.28), .62 * rnd.random() ** .5
        x, y = -.05 + q * math.cos(a), -.4 + q * math.sin(a)
        pipe([(x, y, .5), (x + rnd.uniform(-.08, .08), y + rnd.uniform(-.1, .04), rnd.uniform(.6, .7))], .012, mat(['5FAE4E', '86C95F'][i % 2], .6), [1, .3])
    for args in ((-.36, -.55, .76, .17, '2E86D1', WHITE, (0, -.3, 0)), (-.03, -.72, .72, .175, 'EF4A26', 'FFC765', (.1, .1, 0)), (.3, -.52, .76, .165, 'FFC765', '7A5FE0', (0, .35, 0)), (-.16, -.3, .86, .16, 'F48AA0', WHITE, (0, .1, 0))):
        egg(*args)
    egg(.86, -.72, .19, .17, '3AA893', 'FFF4E0', (0, 1.0, 0))
    egg(-.95, -.62, .2, .16, '7A5FE0', 'FFC765', (0, -.5, 0))
    for x, y, tall, color in ((-.95, .15, 1.15, 'EF4A26'), (-.74, .3, 1.5, 'FFC765'), (.92, .1, 1.3, 'F48AA0'), (1.12, -.05, .95, 'FFC765')):
        tulip(x, y, tall, color)
    for i in range(15):  # small lamps around the basket
        a = math.pi + math.pi * (i + .5) / 15
        ball(-.05 + .72 * math.cos(a), -.4 + .72 * math.sin(a), .5 - .06 * abs(math.sin(i * 1.57)), .028, LAMP(2.2))


# ---------------------------------------------------------------- the 14th of July
def half(z):
    """Half the width of the tower at a height."""
    return .035 + .87 * math.exp(-z * 1.28) * (1 - z / 3.1) + .02


def tower():
    iron, tall = mat('8A5A3A', .4, .35), 2.75
    levels = [0, .2, .4, .58, .74, .9, 1.06, 1.22, 1.38, 1.54, 1.7, 1.86, 2.02, 2.18, 2.34, 2.5, tall]
    leg = lambda z: min(half(z), .3 * half(z) + .02) if z < .74 else half(z)  # four feet first, one shaft above
    beam = lambda p, q, r: pipe([p, q], r, iron)
    for sx in (-1, 1):
        for sy in (-1, 1):
            corners = lambda z: [(sx * half(z), sy * half(z), z), (sx * (half(z) - leg(z) * 1.4), sy * half(z), z), (sx * half(z), sy * (half(z) - leg(z) * 1.4), z)]
            pipe([(sx * half(z), sy * half(z), z) for z in levels], .036, iron, [1.3 - .8 * z / tall for z in levels])
            for a, b in zip(levels[:4], levels[1:5]):
                A, B = corners(a), corners(b)
                for k in (1, 2):
                    beam(A[k], B[k], .024)
                    beam(A[0], B[k], .014)
                    beam(A[k], B[0], .014)
                    beam(B[0], B[k], .014)
    for a, b in zip(levels[4:], levels[5:]):
        for turn in range(4):
            c, s = [(1, 0), (0, 1), (-1, 0), (0, -1)][turn]
            at = lambda u, z: (c * half(z) * u - s * half(z), s * half(z) * u + c * half(z), z)
            beam(at(-1, a), at(1, b), .012)
            beam(at(1, a), at(-1, b), .012)
            beam(at(-1, b), at(1, b), .012)
    for z, more, h in ((.72, .07, .1), (1.36, .05, .07), (2.55, .05, .06)):
        box(0, 0, z, 2 * (half(z) + more), 2 * (half(z) + more), h, iron, .015)
    for turn in (0, 1):  # the great arches
        q = half(.35) * .95
        for way in (-1, 1):
            arc = [(q * .78 * math.cos(math.pi * i / 10), way * q, .24 + .42 * math.sin(math.pi * i / 10)) for i in range(11)]
            pipe([(y, x, z) if turn else (x, y, z) for x, y, z in arc], .026, iron)
    tube(0, 0, 2.6, .075, .05, .16, iron, .01)
    tube(0, 0, 2.75, .014, .01, .36, iron, 0, 12)
    for i in range(3):  # the flag at the top
        box(.075 + i * .13, 0, 2.89, .13, .02, .24, mat([BLUE, WHITE, RED][i], .5), .003)
    for z in [.08 + i * .098 for i in range(27)]:
        for way in (-1, 1):
            ball(way * half(z) * 1.02, -half(z) - .035, z, .023, LAMP(2.6))
    ball(0, -.06, 2.72, .06, LAMP(5))


def cockade(x, y, z, r, turn):
    for k, (q, color) in enumerate(((1, RED), (.7, WHITE), (.4, BLUE))):
        o = tube(x, y - .03 * k, z - .02, r * q, r * q, .04, mat(color, .45), .012, 40, (math.radians(90), 0, turn))
    for way in (-1, 1):
        solid([(x + way * .02, z - r * .6), (x + way * r * .75, z - r * .7), (x + way * r * .95, z - r * 1.9), (x + way * r * .6, z - r * 1.65), (x + way * r * .3, z - r * 1.95)], .02, mat([BLUE, RED][way > 0], .5), y + .03, .004)


def rocket(x, y, tall, color, lean):
    pipe([(x, y, 0), (x + lean * .5, y, tall * .6)], .016, mat('C79A5B', .6))
    o = tube(x + lean * .75, y, tall * .5, .085, .085, tall * .42, mat(color, .35), .01, 32, (0, lean * .6, 0))
    tube(x + lean * .75 + lean * .25, y, tall * .92, .12, .005, .2, mat(WHITE if color != WHITE else RED, .35), .01, 32, (0, lean * .6, 0))
    ring(x + lean * .75, y, tall * .7, .087, .014, mat('FFC765', .3), (0, lean * .6, 0))


def july():
    tower()
    cockade(-.02, -1.05, .5, .22, 0)
    for args in ((-1.12, -.5, 1.0, BLUE, -.08), (-.92, -.62, .78, RED, -.02), (1.0, -.6, .92, RED, .04), (1.2, -.5, 1.1, WHITE, .1)):
        rocket(*args)


# ---------------------------------------------------------------- renders
def render_all():
    for name, build in (('halloween', halloween), ('valentine', valentine), ('easter', easter), ('july', july)):
        if ONLY and name not in ONLY:
            continue
        for o in list(bpy.data.objects):
            bpy.data.objects.remove(o, do_unlink=True)
        build()
        frame(light_and_camera(), (.05, -1, .2))
        s = bpy.context.scene
        s.render.resolution_x = s.render.resolution_y = 640
        s.render.filepath = f'{OUT}/{name}.png'
        bpy.ops.render.render(write_still=True)
        for o in s.objects:  # then only what shines, still hidden by whatever stands before it
            if o.type in ('MESH', 'CURVE'):
                o.is_holdout = not any(m and m.name.rsplit('-', 1)[1] not in ('0.0', '0', '0.4') for m in o.data.materials)
        s.render.filepath = f'{OUT}/{name}_lights.png'
        bpy.ops.render.render(write_still=True)
