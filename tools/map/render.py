"""The map of the trip, seen from the south like a model on a table.

  blender -b --factory-startup -P tools/map/render.py -- <out.png> [width]

After ground.py. TripMap.java places the steps with the same numbers: SQUEEZE, TILT, CENTRE, WIDE.
"""
import math
import pathlib
import sys

import bpy
import numpy as np

args = sys.argv[sys.argv.index('--') + 1:]
DATA = pathlib.Path(__file__).with_name('data')
WEST, NORTH, STEP = 58, 48, 1 / 24
SQUEEZE, TILT, CENTRE, WIDE = .9135, 34, (100.5, 21.5), 71.1

z, colour = np.load(DATA / 'z.npy'), np.load(DATA / 'colour.npy')
rows, cols = z.shape
lon, lat = np.meshgrid(WEST + np.arange(cols) * STEP, NORTH - np.arange(rows) * STEP)
points = np.stack([(lon - CENTRE[0]) * SQUEEZE, lat - CENTRE[1], z], -1).reshape(-1, 3).astype('f4')
i = np.arange(rows * cols).reshape(rows, cols)
faces = np.stack([i[1:, :-1], i[1:, 1:], i[:-1, 1:], i[:-1, :-1]], -1).reshape(-1, 4)

mesh = bpy.data.meshes.new('ground')
mesh.vertices.add(len(points))
mesh.vertices.foreach_set('co', points.ravel())
mesh.loops.add(faces.size)
mesh.loops.foreach_set('vertex_index', faces.ravel().astype('i4'))
mesh.polygons.add(len(faces))
mesh.polygons.foreach_set('loop_start', (np.arange(len(faces)) * 4).astype('i4'))
mesh.update()
layer = mesh.color_attributes.new('Col', 'FLOAT_COLOR', 'POINT')
layer.data.foreach_set('color', np.concatenate([colour.reshape(-1, 3), np.ones((rows * cols, 1), 'f4')], 1).ravel())

for o in list(bpy.data.objects):
    bpy.data.objects.remove(o)
scene = bpy.context.scene
ground = bpy.data.objects.new('ground', mesh)
scene.collection.objects.link(ground)
stuff = bpy.data.materials.new('ground')
stuff.use_nodes = True
nodes = stuff.node_tree.nodes
paint = nodes.new('ShaderNodeVertexColor')
paint.layer_name = 'Col'
stuff.node_tree.links.new(paint.outputs[0], nodes['Principled BSDF'].inputs['Base Color'])
nodes['Principled BSDF'].inputs['Roughness'].default_value = .85
mesh.materials.append(stuff)

sun = bpy.data.objects.new('sun', bpy.data.lights.new('sun', 'SUN'))
sun.data.energy, sun.data.angle, sun.data.color = 4.6, math.radians(3), (1, .87, .68)
sun.rotation_euler = (math.radians(20), math.radians(-56), 0)
scene.collection.objects.link(sun)
scene.world = bpy.data.worlds.new('sky')
scene.world.use_nodes = True
scene.world.node_tree.nodes['Background'].inputs[0].default_value = (.30, .55, .60, 1)
scene.world.node_tree.nodes['Background'].inputs[1].default_value = .55

eye = bpy.data.objects.new('eye', bpy.data.cameras.new('eye'))
eye.data.type, eye.data.ortho_scale, eye.data.clip_end = 'ORTHO', WIDE, 500
tilt = math.radians(TILT)
eye.location = (0, -100 * math.sin(tilt), 100 * math.cos(tilt))
eye.rotation_euler = (tilt, 0, 0)
scene.collection.objects.link(eye)
scene.camera = eye

width = int(args[1]) if len(args) > 1 else 2560
scene.render.engine = 'CYCLES'
scene.cycles.samples = 48
scene.cycles.use_denoising = True
scene.render.resolution_x, scene.render.resolution_y = width, width * 9 // 16
scene.view_settings.view_transform = 'Standard'
scene.render.filepath = args[0]
bpy.ops.render.render(write_still=True)
