#!/usr/bin/env python3
"""Gets the ground of the trip's map: heights and colours in data/, for render.py.

  uv run --python 3.12 --with numpy --with scipy --with pillow tools/map/ground.py

Heights: AWS Terrain Tiles (Terrarium; SRTM, GMTED2010, ETOPO1). Borders: Natural Earth, public domain.
"""
import concurrent.futures
import json
import math
import pathlib
import urllib.request

import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage

DATA = pathlib.Path(__file__).with_name('data')
TILES = 'https://s3.amazonaws.com/elevation-tiles-prod/terrarium/6/%d/%d.png'
BORDERS = 'https://raw.githubusercontent.com/nvkelso/natural-earth-vector/master/geojson/ne_50m_admin_0_boundary_lines_land.geojson'
WEST, EAST, SOUTH, NORTH, STEP = 58, 145, -6, 48, 1 / 24
COLS, ROWS = 42, 22  # first tile


def fetch(url, name):
    path = DATA / name
    if not path.exists():
        path.write_bytes(urllib.request.urlopen(url, timeout=60).read())
    return path


def tile(at):
    a = np.asarray(Image.open(fetch(TILES % at, '%d_%d.png' % at)).convert('RGB')).astype(float)
    return at, a[..., 0] * 256 + a[..., 1] + a[..., 2] / 256 - 32768


def heights():
    """Mercator tiles read again on a plain grid of latitudes and longitudes."""
    big = np.zeros((12 * 256, 16 * 256))
    with concurrent.futures.ThreadPoolExecutor(12) as pool:
        for (x, y), a in pool.map(tile, [(x, y) for x in range(COLS, COLS + 16) for y in range(ROWS, ROWS + 12)]):
            big[(y - ROWS) * 256:(y - ROWS + 1) * 256, (x - COLS) * 256:(x - COLS + 1) * 256] = a
    big = ndimage.gaussian_filter(big, .6)
    lon, lat = np.arange(WEST, EAST, STEP), np.radians(np.arange(NORTH, SOUTH, -STEP))
    px = (lon + 180) / 360 * 64 * 256 - COLS * 256
    py = (1 - np.log(np.tan(lat) + 1 / np.cos(lat)) / math.pi) / 2 * 64 * 256 - ROWS * 256
    return ndimage.map_coordinates(big, np.meshgrid(py, px, indexing='ij'), order=1, mode='nearest')


def sea(h):
    """Only what touches the ocean: a valley below zero stays dry."""
    label, _ = ndimage.label(h <= 0)
    size = np.bincount(label.ravel())
    size[0] = 0
    return (size > 400)[label]


def borders(shape):
    image = Image.new('L', (shape[1] * 2, shape[0] * 2))
    pen = ImageDraw.Draw(image)
    for f in json.loads(fetch(BORDERS, 'borders.json').read_text())['features']:
        g = f['geometry']
        for line in [g['coordinates']] if g['type'] == 'LineString' else g['coordinates']:
            pen.line([((p[0] - WEST) / STEP * 2, (NORTH - p[1]) / STEP * 2) for p in line], fill=255, width=3)
    return np.asarray(image.resize((shape[1], shape[0]), Image.LANCZOS)) / 255


def blend(value, stops):
    at = [s[0] for s in stops]
    rgb = np.array([[int(s[1][i:i + 2], 16) / 255 for i in (0, 2, 4)] for s in stops]) ** 2.2
    return np.stack([np.interp(value, at, rgb[:, k]) for k in range(3)], -1)


DATA.mkdir(exist_ok=True)
h = heights()
wet = sea(h)
land = blend(h, [(0, '5b9a56'), (250, '6ea457'), (900, '98a957'), (2200, 'c39c55'), (3800, 'd6b27c'), (5200, 'ecd9b4')])
land *= (1 - .7 * borders(h.shape))[..., None]
near = ndimage.distance_transform_edt(wet) * STEP
water = blend(near, [(0, '2b7f78'), (.4, '1f6a68'), (2, '155457'), (6, '0f434a'), (14, '0b363e')])
colour = np.where(wet[..., None], water, land)
raised = ndimage.gaussian_filter(np.where(wet, 0, 1.0), .7)
z = .34 * raised + np.where(wet, 0, 1.35 * (np.clip(h, 0, 7000) / 6000) ** .85)
np.save(DATA / 'z.npy', z.astype('f4'))
np.save(DATA / 'colour.npy', colour.astype('f4'))
print(h.shape, z.max())
