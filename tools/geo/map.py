#!/usr/bin/env python3
"""The map of « Où est-ce ? »: coasts, borders and names as lines (map.json), and the colours of the ground (ground.webp).

  uv run --python 3.12 --with numpy --with scipy --with pillow --with shapely tools/geo/map.py

Everything is in Web Mercator, from 0 to 1 across the world. Outlines and names: Natural Earth, public domain.
Heights: AWS Terrain Tiles (Terrarium; SRTM, GMTED2010, ETOPO1).
"""
import concurrent.futures
import json
import math
import pathlib
import sys
import urllib.request

import numpy as np
from PIL import Image
from scipy import ndimage
from shapely.geometry import shape
from shapely.ops import linemerge, transform, unary_union

DATA = pathlib.Path(__file__).with_name('data')
OUT = pathlib.Path(__file__).parents[2] / 'launcher/app/src/main/assets/geo'
NE = 'https://raw.githubusercontent.com/nvkelso/natural-earth-vector/master/geojson/'
TILES = 'https://s3.amazonaws.com/elevation-tiles-prod/terrarium/4/%d/%d.png'
UNIT = 1 << 18  # steps across the world
TOP = 84.5


def fetch(url, name):
    path = DATA / name
    if not path.exists():
        path.write_bytes(urllib.request.urlopen(url, timeout=120).read())
    return path


def features(name):
    return json.loads(fetch(NE + name + '.geojson', name + '.json').read_text())['features']


def mercator(lon, lat, z=None):
    lat = np.radians(np.clip(lat, -TOP, TOP))
    return (np.asarray(lon) + 180) / 360, (1 - np.arcsinh(np.tan(lat)) / math.pi) / 2


def flat(points):
    """First point, then steps: short numbers."""
    p = np.round(np.asarray(points) * UNIT).astype(int)
    keep = np.r_[True, np.any(np.diff(p, axis=0) != 0, axis=1)]
    p = p[keep]
    return np.vstack([p[:1], np.diff(p, axis=0)]).ravel().tolist()


def polygons(g):
    return [g] if g.geom_type == 'Polygon' else [p for p in getattr(g, 'geoms', []) if p.geom_type == 'Polygon']


def lines(g):
    """Whole lines, not the pieces between two crossings."""
    if g.geom_type == 'LineString':
        return [g]
    whole = linemerge([p for p in g.geoms if p.geom_type == 'LineString'])
    return [whole] if whole.geom_type == 'LineString' else list(whole.geoms)


def level(shapes, land, tolerance, least):
    """The land, then the borders between countries."""
    whole = land.simplify(tolerance)
    rings = [r.coords for p in polygons(whole) if p.area > least for r in [p.exterior, *(i for i in p.interiors if abs(shape({'type': 'Polygon', 'coordinates': [i.coords]}).area) > least)]]
    inner = unary_union([s.boundary for s in shapes]).difference(land.boundary.buffer(tolerance * .02 + 1e-7))
    joined = [l.simplify(tolerance).coords for l in lines(inner) if l.length > tolerance * 2]
    return {'land': [flat(r) for r in rings if len(r) > 3], 'borders': [flat(l) for l in joined]}


def ground(size=2048):
    big = np.zeros((4096, 4096))

    def tile(at):
        a = np.asarray(Image.open(fetch(TILES % at, 't_%d_%d.png' % at)).convert('RGB')).astype(float)
        return at, a[..., 0] * 256 + a[..., 1] + a[..., 2] / 256 - 32768
    with concurrent.futures.ThreadPoolExecutor(12) as pool:
        for (x, y), a in pool.map(tile, [(x, y) for x in range(16) for y in range(16)]):
            big[y * 256:y * 256 + 256, x * 256:x * 256 + 256] = a
    k = 4096 // size
    h = big.reshape(size, k, size, k).mean((1, 3))
    dry = h > 0
    near = ndimage.distance_transform_edt(~dry, return_distances=False, return_indices=True)
    h = np.where(dry, h, h[tuple(near)])  # the coast is drawn over it: the colour of the shore goes on under the sea
    lat = np.degrees(np.arctan(np.sinh(math.pi * (1 - 2 * (np.arange(size) + .5) / size))))[:, None]
    stops = [(0, '5b9a56'), (250, '6ea457'), (900, '98a957'), (2200, 'c39c55'), (3800, 'd6b27c'), (5200, 'ecd9b4')]
    rgb = np.stack([np.interp(h, [s[0] for s in stops], [int(s[1][i:i + 2], 16) for s in stops]) for i in (0, 2, 4)], -1)
    ice = np.clip((np.abs(lat) - 62) / 14, 0, 1)[..., None] * .75
    rgb = rgb * (1 - ice) + np.array([232, 232, 214]) * ice
    desert = np.exp(-((np.abs(lat) - 24) / 9) ** 2)
    lon = (np.arange(size) + .5) / size * 360 - 180
    dry_side = np.exp(-(np.clip(np.abs(lon - 22) - 32, 0, None) / 12) ** 2) * (lat > 0) + np.exp(-(np.clip(np.abs(lon - 131) - 12, 0, None) / 6) ** 2) * (lat < 0)
    d = np.clip(desert * dry_side, 0, 1)[..., None] * .7
    rgb = rgb * (1 - d) + np.array([214, 178, 116]) * d
    soft = ndimage.gaussian_filter(h, .6)
    gy, gx = np.gradient(soft)
    shade = np.clip(1 + (gx * -.7 + gy * -.7) * -.0011 * (size / 2048), .62, 1.3)[..., None]
    Image.fromarray(np.clip(rgb * shade, 0, 255).astype('u1')).save(OUT / 'ground.webp', quality=82, method=6)


def names():
    countries = []
    for f in features('ne_50m_admin_0_countries'):
        p = f['properties']
        if p['ISO_A2_EH'] == 'AQ' or p['TYPE'] == 'Indeterminate':
            continue
        x, y = mercator(p['LABEL_X'], p['LABEL_Y'])
        tiny = p['LABELRANK'] > 5 and p['POP_EST'] < 1e6  # its name waits, it would hide its neighbours
        countries.append([p['NAME_FR'].replace('République populaire de Chine', 'Chine'), round(float(x) * UNIT), round(float(y) * UNIT), p['LABELRANK'] + (3 if tiny else 0)])
    cities = []
    for f in features('ne_10m_populated_places'):
        p = f['properties']
        france = p['ISO_A2'] == 'FR' and p['LATITUDE'] > 40
        if p['SCALERANK'] > (8 if france else 6) and p['POP_MAX'] < 60000:
            continue
        x, y = mercator(p['LONGITUDE'], p['LATITUDE'])
        cities.append([p['NAME_FR'] or p['NAME'], round(float(x) * UNIT), round(float(y) * UNIT), p['SCALERANK'] - (2 if france and p['SCALERANK'] > 3 else 0)])
    return sorted(countries, key=lambda c: c[3]), sorted(cities, key=lambda c: c[3])


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    fix = lambda g: transform(mercator, g).buffer(0)
    world = [fix(shape(f['geometry'])) for f in features('ne_50m_admin_0_countries') if f['properties']['ISO_A2_EH'] != 'AQ']
    land = unary_union([w.buffer(1e-7) for w in world])
    departments = [fix(shape(f['geometry'])) for f in features('ne_10m_admin_1_states_provinces') if f['properties']['iso_a2'] == 'FR']
    departments = [g for g in departments if g.centroid.y < .4 and .48 < g.centroid.x < .53]
    france = unary_union([g.buffer(1e-7) for g in departments])
    inner = unary_union([g.boundary for g in departments]).difference(france.boundary.buffer(3e-7))
    countries, cities = names()
    data = {'unit': UNIT, 'far': level(world, land, 4e-4, 8e-7), 'near': level(world, land, 3.5e-5, 1e-9),
            'departments': [flat(l.simplify(8e-6).coords) for l in lines(inner)], 'countries': countries, 'cities': cities}
    (OUT / 'map.json').write_text(json.dumps(data, ensure_ascii=False, separators=(',', ':')))
    for k in ('far', 'near'):
        print(k, {n: (len(v), sum(map(len, v)) // 2) for n, v in data[k].items()})
    print(len(countries), 'countries', len(cities), 'cities', (OUT / 'map.json').stat().st_size // 1024, 'KB')
    if '--lines' not in sys.argv:
        ground()


main()
