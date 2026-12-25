"""The village of the Loups-garous: one picture by day, one by night, without the sky (the game draws it).

  Blender -b --factory-startup -P render.py -- <out dir> scene
Loaded by render.py, whose helpers it uses. Everything is built here, nothing is downloaded.
"""
import math
import random
import __main__ as r

import bpy
from mathutils import Matrix, Vector

mat, linear = r.mat, r.linear
WOOD, PLASTER = '5B3A28', ('F4E3C1', 'EBCFA0', 'F0D9C4', 'DDE0CC', 'E9C9A8')
ROOFS = ('9C4630', '7D3B36', '4D5A66', '8A5134', '5C4A5E')


class Part:
    """Collects simple shapes in one mesh a colour, so that a whole village stays light."""

    def __init__(self):
        self.meshes = {}

    def add(self, verts, faces, m, at):
        vs, fs = self.meshes.setdefault(m, ([], []))
        n = len(vs)
        vs += [at @ Vector(v) for v in verts]
        fs += [[n + i for i in f] for f in faces]

    def box(self, x, y, z, w, d, h, m, at, turn=0):
        t = at @ Matrix.Translation((x, y, z)) @ Matrix.Rotation(turn, 4, 'Y')
        v = [(a * w / 2, b * d / 2, c * h) for c in (0, 1) for a, b in ((-1, -1), (1, -1), (1, 1), (-1, 1))]
        self.add(v, [(0, 3, 2, 1), (4, 5, 6, 7), (0, 1, 5, 4), (1, 2, 6, 5), (2, 3, 7, 6), (3, 0, 4, 7)], m, t)

    def prism(self, w, d, z, h, m, at, over=0.0):
        """A gable roof along y, its ridge h above z."""
        a, b = w / 2 + over, d / 2 + over
        t = .09
        for s in (-1, 1):
            self.add([(s * a, -b, z - over * h / (w / 2)), (0, -b, z + h), (0, b, z + h), (s * a, b, z - over * h / (w / 2)),
                      (s * a, -b, z - over * h / (w / 2) + t), (0, -b, z + h + t * 1.5), (0, b, z + h + t * 1.5), (s * a, b, z - over * h / (w / 2) + t)],
                     [(0, 1, 2, 3), (4, 5, 6, 7), (0, 1, 5, 4), (2, 3, 7, 6), (0, 3, 7, 4)], m, at)

    def cone(self, x, y, z, r1, r2, h, m, at, n=20):
        v = [(x + q * math.cos(i * 2 * math.pi / n), y + q * math.sin(i * 2 * math.pi / n), k) for q, k in ((r1, z), (r2, z + h)) for i in range(n)]
        self.add(v, [(i, (i + 1) % n, n + (i + 1) % n, n + i) for i in range(n)] + [tuple(range(n - 1, -1, -1)), tuple(range(n, 2 * n))], m, at)

    def build(self):
        for m, (vs, fs) in self.meshes.items():
            me = bpy.data.meshes.new('part')
            me.from_pydata(vs, [], fs)
            me.update()
            o = bpy.data.objects.new('part', me)
            bpy.context.collection.objects.link(o)
            o.data.materials.append(m)
            b = o.modifiers.new('bevel', 'BEVEL')
            b.width, b.segments, b.limit_method = .025, 2, 'ANGLE'


def glass(night, lit):
    return mat('FFC45A', .4, 0, 5.5) if night and lit else mat('2C3B52' if night else '6F93A6', .15)


def house(p, rng, x, y, turn, w, d, h, night, k):
    """Half-timbered, its upper floor a little over the street."""
    at = Matrix.Translation((x, y, 0)) @ Matrix.Rotation(turn, 4, 'Z')
    wall, wood, roof = mat(PLASTER[k % 5], .85), mat(WOOD, .8), mat(ROOFS[k % 5], .75)
    low, out = h * .46, .16
    p.box(0, 0, 0, w, d, low, wall, at)
    p.box(0, 0, 0, w + .08, d + .08, .28, mat('8C8478', .9), at)
    p.box(0, 0, low, w + 2 * out, d + 2 * out, h - low, wall, at)
    top, f = w * rng.uniform(.72, .92), -d / 2 - out
    p.prism(w + 2 * out, d + 2 * out, h, top, roof, at, .22)
    p.add([(-w / 2 - out, f, h), (w / 2 + out, f, h), (0, f, h + top)], [(0, 1, 2)], wall, at)
    for z in (low, h - .06):
        p.box(0, f - .03, z, w + 2 * out + .06, .1, .13, wood, at)
    for s in (-1, 1):
        p.box(s * (w / 2 + out - .05), f - .03, low, .12, .1, h - low, wood, at)
        p.box(s * (w / 2 - .04), -d / 2 - .02, 0, .12, .08, low, wood, at)
        slope = math.atan2(w / 2 + out, top)
        p.box(s * (w / 2 + out) * .98, f - .03, h, .11, .1, math.hypot(w / 2 + out, top) * .98, wood, at, -s * slope)
        p.box(s * w * .3, f - .025, low + .1, .09, .08, (h - low) * .95, wood, at, -s * .35)
    p.box(0, f - .025, h, .1, .08, top * .92, wood, at)
    side = rng.choice((-1, 1))
    p.box(side * w * .24, -d / 2 - .03, 0, w * .27, .1, low * .82, mat('6B3F26' if k % 2 else '35594F', .6), at)
    windows = [(-side * w * .2, -d / 2 - .02, low * .36, w * .3, low * .4), (-w * .02 - w * .2, f - .01, low + (h - low) * .32, w * .22, (h - low) * .44), (w * .22, f - .01, low + (h - low) * .32, w * .22, (h - low) * .44), (.0, f - .02, h + top * .2, w * .17, top * .26)]
    for i, (wx, wy, wz, ww, wh) in enumerate(windows):
        p.box(wx, wy, wz - .04, ww + .13, .06, wh + .1, wood, at)
        p.box(wx, wy - .03, wz, ww, .06, wh, glass(night, rng.random() < .72), at)
        p.box(wx, wy - .06, wz, .04, .05, wh, wood, at)
        p.box(wx, wy - .06, wz + wh * .5, ww, .05, .04, wood, at)
        if i in (1, 2):
            p.box(wx, wy - .12, wz - .17, ww + .1, .16, .1, wood, at)
            for q in range(4):
                p.cone(wx + (q - 1.5) * ww * .28, wy - .13, wz - .08, .07, .03, .12, mat(('E0483A', 'F3B33E', 'F5E9D8', '5F9A54')[q], .7), at, 8)
    p.box(w * .3 * side, d * .15, h + top * .1, .38, .38, top * 1.0, mat('8E6A5A', .9), at)


def church(p, x, y, night):
    at = Matrix.Translation((x, y, 0)) @ Matrix.Rotation(.12, 4, 'Z')
    stone, roof = mat('CFC8B6', .9), mat('4D5A66', .7)
    p.box(2.5, .5, 0, 3.4, 3, 2.4, stone, at)
    p.prism(3, 3.4, 2.4, 1.5, roof, at @ Matrix.Translation((2.5, .5, 0)) @ Matrix.Rotation(math.pi / 2, 4, 'Z'), .15)
    p.box(0, 0, 0, 1.7, 1.7, 4.3, stone, at)
    for z in (2.8, 4.2):
        p.box(0, 0, z, 1.86, 1.86, .14, mat('B3AB98', .9), at)
    p.cone(0, 0, 4.34, 1.24, .02, 2.7, roof, at @ Matrix.Rotation(math.pi / 4, 4, 'Z'), 4)
    p.box(0, 0, 7.0, .06, .06, .75, mat(r.GOLD, .3, .9), at)
    p.box(0, 0, 7.4, .4, .06, .06, mat(r.GOLD, .3, .9), at)
    p.box(0, -.86, 0, .8, .08, 1.35, mat('5B3A28', .7), at)
    p.box(0, -.87, 3.15, .55, .06, .8, mat('2A2A30', .9), at)
    p.cone(0, 0, 0, .42, .42, .06, mat('F7EBCB', .4, 0, 1.2 if night else 0), at @ Matrix.Translation((0, -.88, 2.35)) @ Matrix.Rotation(math.pi / 2, 4, 'X'), 28)
    p.box(0, -.96, 2.35, .04, .03, .33, mat('22222A'), at)
    p.box(0, -.96, 2.35, .04, .03, .24, mat('22222A'), at, 1.9)
    for i in range(3):
        p.box(1.65 + i * .85, -1.04, .85, .34, .08, 1.15, glass(night, True), at)


def well(p, x, y):
    at = Matrix.Translation((x, y, 0))
    p.cone(0, 0, 0, .56, .52, .55, mat('A39C8E', .95), at, 16)
    p.cone(0, 0, .5, .62, .62, .1, mat('8C8478', .9), at, 16)
    p.cone(0, 0, .6, .44, .44, .01, mat('23404A', .1), at, 16)
    for s in (-1, 1):
        p.box(s * .5, 0, .5, .1, .1, 1.05, mat(WOOD, .8), at)
    p.prism(1.1, .8, 1.5, .45, mat('9C4630', .75), at @ Matrix.Rotation(math.pi / 2, 4, 'Z'), .12)
    p.box(0, 0, 1.2, 1.0, .07, .07, mat(WOOD, .8), at)


def pine(p, x, y, h, m):
    at = Matrix.Translation((x, y, 0))
    p.cone(0, 0, 0, .1 * h / 2, .08 * h / 2, h * .25, mat('4A3226', .9), at, 7)
    for i in range(4):
        p.cone(0, 0, h * (.16 + i * .2), h * (.25 - i * .052), h * .02, h * .32, m, at, 9)


def lamp(p, x, y, night):
    at = Matrix.Translation((x, y, 0))
    p.cone(0, 0, 0, .08, .045, 1.55, mat('26302F', .5), at, 10)
    p.cone(0, 0, 1.55, .1, .16, .3, mat('FFC45A', .4, 0, 9) if night else mat('F2E6C2', .2), at, 6)
    p.cone(0, 0, 1.85, .21, .02, .16, mat('26302F', .5), at, 6)
    if night:
        light('POINT', (x, y - .2, 1.7), 95, .12, (1, .62, .25))


def light(kind, at, power, size, color):
    d = bpy.data.lights.new('light', kind)
    d.energy, d.color = power, color
    if kind == 'SUN':
        d.angle = size
    else:
        d.shadow_soft_size = size
    o = bpy.data.objects.new('light', d)
    bpy.context.collection.objects.link(o)
    o.location = at
    return o


def ground(night):
    """Meadow, and a square of worn cobbles."""
    bpy.ops.mesh.primitive_plane_add(size=1, location=(0, 0, 0))
    o = bpy.context.object
    o.scale = (90, 60, 1)
    o.location = (0, 13, -.01)
    m = bpy.data.materials.new('ground')
    m.use_nodes = True
    n, k = m.node_tree.nodes, m.node_tree.links
    b = n['Principled BSDF']
    b.inputs['Roughness'].default_value = .95
    geo, stones, mix, noise = n.new('ShaderNodeNewGeometry'), n.new('ShaderNodeTexVoronoi'), n.new('ShaderNodeMix'), n.new('ShaderNodeTexNoise')
    stones.feature, stones.inputs['Scale'].default_value = 'DISTANCE_TO_EDGE', 3.4
    k.new(geo.outputs['Position'], stones.inputs['Vector'])
    ramp = n.new('ShaderNodeValToRGB')
    ramp.color_ramp.elements[0].color, ramp.color_ramp.elements[1].color = linear('85765F'), linear('C9B792')
    ramp.color_ramp.elements[0].position, ramp.color_ramp.elements[1].position = .02, .09
    k.new(stones.outputs['Distance'], ramp.inputs['Fac'])
    # An oval around the origin, its edge eaten by the grass
    sub, length, edge = n.new('ShaderNodeVectorMath'), n.new('ShaderNodeVectorMath'), n.new('ShaderNodeMapRange')
    sub.operation, length.operation = 'MULTIPLY', 'LENGTH'
    sub.inputs[1].default_value = (.115, .2, 0)
    k.new(geo.outputs['Position'], sub.inputs[0])
    k.new(sub.outputs[0], length.inputs[0])
    noise.inputs['Scale'].default_value = 1.6
    k.new(geo.outputs['Position'], noise.inputs['Vector'])
    add = n.new('ShaderNodeMath')
    k.new(length.outputs['Value'], add.inputs[0])
    k.new(noise.outputs[0], add.inputs[1])
    edge.inputs['From Min'].default_value, edge.inputs['From Max'].default_value = 1.42, 1.56
    k.new(add.outputs[0], edge.inputs['Value'])
    mix.data_type = 'RGBA'
    k.new(edge.outputs[0], mix.inputs['Factor'])
    k.new(ramp.outputs[0], mix.inputs['A'])
    mix.inputs['B'].default_value = linear('6FA557')
    k.new(mix.outputs['Result'], b.inputs['Base Color'])
    o.data.materials.append(m)


def scene(night):
    rng, p = random.Random(11), Part()
    ground(night)
    leaves = [mat(c, .9) for c in ('2F6B4C', '3A7A50', '27594A')]
    for _ in range(190):
        x, y = rng.uniform(-30, 30), rng.uniform(11.5, 25)
        pine(p, x, y, rng.uniform(2.4, 4.6) + abs(x) * .04, rng.choice(leaves))
    k = 0
    # Two arms of houses that open on the square, closed by the church
    for x, y, turn, w, h in ((-10.6, .6, .85, 2.7, 2.9), (-8.6, 3.2, .62, 2.5, 3.3), (-7.0, 5.7, .42, 2.3, 2.7), (2.1, 8.6, -.03, 2.3, 2.7), (4.6, 8.2, -.14, 2.2, 3.1),
                             (6.9, 7.0, -.24, 2.3, 2.8), (8.4, 4.7, -.5, 2.5, 3.2), (10.1, 2.4, -.68, 2.5, 2.7), (11.9, -.2, -.9, 2.8, 3.1)):
        house(p, rng, x, y, turn, w, 2.4, h, night, k)
        k += 1
    church(p, -3.6, 9.6, night)
    for x, y, h in ((-12.6, 2.6, 3.8), (13.2, 3, 4), (-5.6, 9.2, 4), (-9.9, 5.8, 4.4)):
        pine(p, x, y, h, leaves[0])
    well(p, -5.1, 2.7)
    for x, y in ((-7.4, .9), (-2.7, 6.2), (4.0, 5.6), (8.2, 1.2)):
        lamp(p, x, y, night)
    for x, y in ((6.5, 2.9), (6.95, 3.15), (6.7, 2.55)):  # barrels
        p.cone(x, y, 0, .2, .24, .3, mat('8A5A34', .8), Matrix(), 14)
        p.cone(x, y, .3, .24, .2, .3, mat('8A5A34', .8), Matrix(), 14)
        p.cone(x, y, .27, .25, .25, .06, mat('33474F', .5), Matrix(), 14)
    p.build()
    s = bpy.context.scene
    back = s.world.node_tree.nodes['Background']
    if night:
        back.inputs[0].default_value, back.inputs[1].default_value = (.10, .17, .32, 1), .32
        sun = light('SUN', (0, 0, 10), .75, .03, (.55, .7, 1))
        sun.rotation_euler = (-math.radians(38), 0, math.radians(8))  # the moon, behind the church
    else:
        back.inputs[0].default_value, back.inputs[1].default_value = (.78, .88, .95, 1), .75
        sun = light('SUN', (0, 0, 10), 3.1, .02, (1, .9, .72))
        sun.rotation_euler = (math.radians(48), 0, math.radians(-42))
    cam = bpy.data.objects.new('cam', bpy.data.cameras.new('cam'))
    bpy.context.collection.objects.link(cam)
    cam.data.lens, cam.data.sensor_width = 30, 36
    cam.location = (0, -15.2, 5.4)
    cam.rotation_euler = (math.radians(83), 0, 0)
    s.camera = cam


def render_all():
    for name, night in (('sceneday', False), ('scenenight', True)):
        if not any(name.startswith(o) for o in r.ONLY or [name]):
            continue
        for o in list(bpy.data.objects):
            bpy.data.objects.remove(o, do_unlink=True)
        scene(night)
        s = bpy.context.scene
        s.render.resolution_x, s.render.resolution_y, s.cycles.samples = 1920, 1080, 96
        s.render.filepath = f'{r.OUT}/{name}.png'
        bpy.ops.render.render(write_still=True)
