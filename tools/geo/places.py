#!/usr/bin/env python3
"""From what harvest.py found to the photos of « Où est-ce ? » (assets/geo/photos.txt).

  uv run --python 3.12 --with shapely tools/geo/places.py [photos.jsonl]

One line a photo: file on Commons, latitude, longitude, place, country, level, France or Asia, author, licence.
Photos of one place stay together, so that the TV can go round the places before it comes back to one.
"""
import collections
import hashlib
import json
import math
import pathlib
import random
import re
import sys

from shapely import STRtree
from shapely.geometry import Point, shape

HERE = pathlib.Path(__file__)
DATA, OUT = HERE.with_name('data'), HERE.parents[2] / 'launcher/app/src/main/assets/geo/photos.txt'
REFUSED = set(HERE.with_name('refused.txt').read_text().splitlines())  # seen in a game: nobody could place them
EACH, MOST_OF_A_COUNTRY = 5, 420
KEEPING = re.compile(r'\bSDC\b|^(files|images|pages|media|photos|photographs|pictures) (with|from|by|using|supported|needing|uploaded|taken)|^(uploaded|taken|self-published|license|cc-|gfdl|fal$)|quality images|featured|wikimedia|wiki loves|valued|\bby user\b|^user:', re.I)
# What says nothing of a place, or is not a photo of one
NOT_A_PLACE = re.compile(r'''\b(maps?|flags?|logos?|icons?|diagrams?|charts?|coats? of arms|signatures?|stamps?|scans?|posters?|plans?|manuscripts?|documents?|engravings?|paintings?|drawings?|panels?|signs?
|birds?|aves|mammals?|insects?|lepidoptera|butterfl\w+|moths?|beetles?|spiders?|reptiles?|lizards?|snakes?|frogs?|wings?|wildlife|gorillas?|gelada|ibex|capra|dolphins?|whales?|deer|camels?|parrots?|cockatoo\w*|owls?|storks?|tulip\w*|roses?|vulture\w*|penguins?|fish|fishes|animals?|zoos?|aquariums?|dogs?|cats?|horses?|cows?|sheep|goats?|monkeys?|giraff\w+|elephants?|bears?|seals?|ducks?|gulls?|herons?|eagles?
|flowers?|flora|plants?|fung[iu]s?|mushrooms?|orchid\w*|fruits?|blossoms?|leaves|botanical|cact\w+ flowers?|bark|seeds?
|int[ée]rieurs?|innenraum|innenansicht\w*|salles?|r[ée]fectoires?|biblioth[èe]ques?|plafonds?|autels?|retables?|vitraux|vitrail|nefs?|escaliers?|staircases?|librar(?:y|ies)|sacristi\w+|hallway|chapter houses?|chapitre|tympanums?|reredos|altarpieces?
|interiors?|inside|indoors|ceilings?|altars?|organs?|pulpits?|stained glass|naves?|crypts?|chandeliers?|furniture|museum objects|exhibits?|collections?|museums?
|portraits?|people of|politicians?|players?|musicians?|concerts?|festivals?|conferences?|sport\w*|football|racing|olympi\w+|men|women|children|soldiers?
|aircrafts?|airplanes?|airliners?|helicopters?|boeing|airbus|embraer|locomotives?|engines?|automobiles?|cars|trucks?|buses|trolleybus\w*|motorcycles?|bicycles?|ships? (by|built)|audi|bmw|toyota|volkswagen|ford|renault
|reliefs?|statues?|sculptures?|busts?|steles?|balbals?|coins?|medals?|details?|close-?ups?|macro\w*|plaques?|inscriptions?|graves?|gravestones?|tombstones?|graffiti|murals?|mosaics?|frescos?|doors?|windows?|keyholes?
|excavators?|caterpillar|vending|getr\w+automat\w*|metro-?\d*|trains?|railcars?|emus?|percussions?|drums?|fireworks?|feux? d'artifice|garages?|skeletons?|squelettes?|excavations?|archaeological finds|cannons?|chicks?|moorhens?|birdwatching|monochrome|black and white|jeep|caravans?|campers?|imo ?\d{5,}|cargo ships?|tugs?|ferr(?:y|ies)|lifeboats?|anchors?|silex|lithic\w*|stone tools?|handaxes?|en plein vol|in flight|cemeter(?:y|ies)|cimeti[èe]res?|mallows?|malva
|food|dishes|cuisine|dessert|drinks?|minerals?|crystals?|fossils?|microscop\w+|astronom\w+|night sky|star trails|milky way|moon|satellite|iss|view of earth|nasa|x-rays?|underwater|aerial maps?)\b'''.replace('\n', ''), re.I)
NOT_FOR_CHILDREN = re.compile(r'\b(nud\w+|naked|topless|sex\w*|erotic\w*|corpses?|dead|cadavers?|slaughter\w*|execution\w*|massacres?|concentration camps?|extermination|holocaust|genocides?|nazi\w*|swastikas?|war crimes?|graves?|killed)\b', re.I)
LATIN = re.compile(r'\((?:[A-Z][a-z]{3,} [a-z]{4,}|[A-Z][a-z]+ sp\.?)|\([A-Z]\w+, ?1[789]\d\d\)|\b(?:position|pair|male|female|juvenile) of [A-Z]|^[A-Z][a-z]+ [a-z]+(?:us|is|um|ae|ensis|ii|oides|ata|osa|ica|ina)\b')
SAYS_IT = re.compile(r'\b(welcome to|bienvenue|road signs?|street signs?|name signs?)\b', re.I)
WONDER = re.compile(r'\b(world heritage|eiffel tower|colosseum|pyramids? of|machu picchu|taj mahal|great wall|uluru|petra|angkor|acropolis|mont[- ]saint[- ]michel|statue of liberty|golden gate|big ben|sagrada|stonehenge|moai|cappadocia|santorini|venice|versailles|mount fuji|matterhorn|grand canyon|niagara)\b', re.I)
KNOWN = set('FR GB IE ES PT IT DE CH AT BE NL GR TR NO SE IS DK PL CZ HU RU US CA MX BR AR PE CL CU EG MA TN KE ZA MG IN CN JP KR TH VN ID AU NZ IL AE NP'.split())
ASIA = {'Asia'}


def km(a, b, c, d):
    a, b, c, d = map(math.radians, (a, b, c, d))
    return 12742 * math.asin(math.sqrt(math.sin((c - a) / 2) ** 2 + math.cos(a) * math.cos(c) * math.sin((d - b) / 2) ** 2))


class Near:
    """The nearest of many points."""

    def __init__(self, rows, size=.5):
        self.size, self.cells = size, collections.defaultdict(list)
        for r in rows:
            self.cells[self.cell(r[0], r[1])].append(r)

    def cell(self, lat, lon):
        return int(lat // self.size), int(lon // self.size)

    def around(self, lat, lon, reach=1):
        y, x = self.cell(lat, lon)
        rows = [r for i in range(-reach, reach + 1) for j in range(-reach * 2, reach * 2 + 1) for r in self.cells.get((y + i, x + j), ())]
        return sorted((km(lat, lon, r[0], r[1]), r) for r in rows)


def about(p):
    return p['t'].rsplit('.', 1)[0].replace('_', ' ') + ' | ' + ' | '.join(c for c in p['c'].split('|') if not KEEPING.search(c))


def playable(p):
    text = about(p)
    return p['t'].replace('_', ' ') not in REFUSED and p['w'] > 1920 and not (NOT_A_PLACE.search(text) or NOT_FOR_CHILDREN.search(text) or LATIN.search(p['t']) or SAYS_IT.search(text)) and '\t' not in p['t']


def author(p):
    a = re.sub(r'&\w+;|\s+', ' ', p['a'])
    a = re.sub(r'(?i)\b(\w\w:)?(user|benutzer|utilisateur):', '', a)
    a = re.split(r' ?[(,;]| at | from ', a.strip())[0].strip()
    return (a[:27].strip() + '…' if len(a) > 28 else a) or 'auteur inconnu'


def sites():
    rows = [l.split('|') for l in HERE.with_name('sites.txt').read_text().splitlines() if l and l[0] != '#']
    return sorted((float(r), float(la), float(lo), n) for n, la, lo, r in rows)


def main():
    source = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else DATA / 'photos.jsonl'
    photos = {p['id']: p for p in map(json.loads, source.read_text().splitlines())}
    good = [p for p in photos.values() if playable(p)]
    fields = [(shape(f['geometry']), f['properties']) for f in json.loads((DATA / 'ne_50m_admin_0_countries.json').read_text())['features']]
    tree = STRtree([s for s, _ in fields])
    towns = Near([(p['LATITUDE'], p['LONGITUDE'], p['NAME_FR'] or p['NAME'], p['POP_MAX'], p['SCALERANK']) for p in (f['properties'] for f in json.loads((DATA / 'ne_10m_populated_places.json').read_text())['features'])], 1)
    communes = Near([(c['centre']['coordinates'][1], c['centre']['coordinates'][0], c['nom'], c.get('population') or 0, c['departement']['nom']) for c in json.loads((DATA / 'communes.json').read_text()) if c.get('centre') and c.get('departement')], .2)
    known = sites()  # the smallest first: the tower before the town
    groups = collections.defaultdict(list)
    for p in good:
        spot = Point(p['lon'], p['lat'])
        i = tree.query_nearest(spot)[0]
        if fields[i][0].distance(spot) > .3:
            continue  # at sea
        c = fields[i][1]
        p['iso'], big = c['ISO_A2_EH'], None
        near = towns.around(p['lat'], p['lon'], 1)
        if p['iso'] == 'FR' and p['lat'] > 40:
            close = communes.around(p['lat'], p['lon'])
            if not close:
                continue
            town = close[0][1]
            p['place'], p['country'] = town[2], town[4]
            level = 1 if WONDER.search(about(p)) or town[3] > 90000 else 2 if town[3] > 9000 or any(r[3] > 40000 for d, r in close if d < 15) else 3
        else:
            p['country'] = c['NAME_FR'].replace('République populaire de Chine', 'Chine')
            p['place'] = near[0][1][2] if near and near[0][0] < 70 else ''
            p['near'] = near[0][0] if near else 999
            level = 1 if WONDER.search(about(p)) or p['iso'] in KNOWN and any(d < 25 and r[4] <= 2 for d, r in near) else 2 if p['iso'] in KNOWN or any(d < 25 and r[4] <= 1 for d, r in near) else 3
        site = next((n for r, la, lo, n in known if km(p['lat'], p['lon'], la, lo) < r), None)
        if site:
            p['place'], p['near'], level = site, 0, 1
        p['level'], p['zone'] = level, 'F' if p['iso'] == 'FR' and p['lat'] > 40 else 'A' if c['CONTINENT'] in ASIA else '-'
        groups[p['iso'], p['place'] or '%d,%d' % (p['lat'], p['lon'])].append(p)
    lines, per, rnd = [], collections.Counter(), random.Random(12)
    keys = sorted(groups)
    rnd.shuffle(keys)
    for k in keys:
        if per[k[0]] >= MOST_OF_A_COUNTRY and k[0] != 'FR':
            continue
        rnd.shuffle(groups[k])
        for p in groups[k][:EACH]:
            per[k[0]] += 1
            far = '~' if p.get('near', 0) > 12 else ''
            lines.append('\t'.join([p['t'], '%.4f' % p['lat'], '%.4f' % p['lon'], far + p['place'], p['country'], str(p['level']), p['zone'], author(p), p['l']]))
    OUT.write_text('\n'.join(lines) + '\n')
    zones, levels = collections.Counter(l.split('\t')[6] for l in lines), collections.Counter(l.split('\t')[5] for l in lines)
    print(len(photos), 'found,', len(good), 'playable,', len(lines), 'kept,', len(groups), 'places,', len(per), 'countries', dict(zones), dict(levels), OUT.stat().st_size // 1024, 'KB')
    (DATA / 'kept.jsonl').write_text('\n'.join(json.dumps(p, ensure_ascii=False) for k in keys for p in groups[k][:EACH]))


main()
