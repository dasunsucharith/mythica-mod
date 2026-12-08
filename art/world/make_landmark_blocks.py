"""Draws the building blocks the North Pole landmarks need, and writes their models,
blockstates, item models, loot tables, tags and names:
    python art/world/make_landmark_blocks.py

  gingerbread_block    baked gingerbread: warm brown, a few spice flecks
  gingerbread_bricks   gingerbread laid as bricks, with icing in the joints
  icing_block          thick white royal icing with soft blue shadows and sugar sparkles
"""
import os, random
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, '..', '..', 'src', 'main', 'resources')
A = os.path.join(ROOT, 'assets', 'mythica')
TEX = os.path.join(A, 'textures', 'block')
DATA = os.path.join(ROOT, 'data')
import json
rng = random.Random(2412)


def save_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf8') as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)


def jitter(c, a=0.08):
    f = 1 + (rng.random() * 2 - 1) * a
    return tuple(max(0, min(255, int(v * f))) for v in c[:3]) + (255,)


def new():
    return Image.new('RGBA', (16, 16), (0, 0, 0, 255))


GB = (178, 104, 52); GB_DK = (146, 80, 38); GB_LT = (204, 132, 72); SPICE = (110, 58, 26)
ICING = (250, 250, 252); ICING_SH = (214, 226, 242); ICING_HI = (255, 255, 255)

# gingerbread block
img = new(); p = img.load()
for x in range(16):
    for y in range(16):
        c = GB
        if (x * 7 + y * 13) % 17 == 0: c = GB_LT
        if (x * 5 + y * 11) % 23 == 0: c = GB_DK
        p[x, y] = jitter(c, 0.06)
for _ in range(10):
    p[rng.randrange(16), rng.randrange(16)] = jitter(SPICE, 0.1)
for i in range(16):                           # slightly darker baked edges
    for e in (0, 15):
        p[i, e] = jitter(GB_DK, 0.05); p[e, i] = jitter(GB_DK, 0.05)
img.save(os.path.join(TEX, 'gingerbread_block.png'))

# gingerbread bricks: 4 rows of bricks, icing joints
img = new(); p = img.load()
for y in range(16):
    row = y // 4
    for x in range(16):
        joint = y % 4 == 3 or (x + (4 if row % 2 else 0)) % 8 == 7
        if joint:
            p[x, y] = jitter(ICING if (x + y) % 3 else ICING_SH, 0.02)
        else:
            c = GB_LT if y % 4 == 0 else GB
            if (x * 3 + y * 7) % 13 == 0: c = GB_DK
            p[x, y] = jitter(c, 0.07)
for _ in range(6):
    x, y = rng.randrange(16), rng.randrange(16)
    if p[x, y][0] < 220: p[x, y] = jitter(SPICE, 0.1)
img.save(os.path.join(TEX, 'gingerbread_bricks.png'))

# icing block
img = new(); p = img.load()
for x in range(16):
    for y in range(16):
        wave = ((x + y // 2) % 6 == 0) or ((x * 2 + y) % 11 == 0)
        p[x, y] = jitter(ICING_SH if wave else ICING, 0.015)
for _ in range(8):
    p[rng.randrange(16), rng.randrange(16)] = ICING_HI
for _ in range(4):
    p[rng.randrange(16), rng.randrange(16)] = (200, 232, 255, 255)   # sugar sparkle
img.save(os.path.join(TEX, 'icing_block.png'))

for name in ('gingerbread_block', 'gingerbread_bricks', 'icing_block'):
    save_json(os.path.join(A, 'models', 'block', name + '.json'),
              {'parent': 'minecraft:block/cube_all', 'textures': {'all': 'mythica:block/' + name}})
    save_json(os.path.join(A, 'blockstates', name + '.json'), {'variants': {'': {'model': 'mythica:block/' + name}}})
    save_json(os.path.join(A, 'items', name + '.json'), {'model': {'type': 'minecraft:model', 'model': 'mythica:block/' + name}})
    save_json(os.path.join(DATA, 'mythica', 'loot_table', 'blocks', name + '.json'), {
        'type': 'minecraft:block', 'random_sequence': 'mythica:blocks/' + name,
        'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': 'mythica:' + name}],
                   'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})


def add_tag(path, values):
    p = os.path.join(DATA, *path.split('/')) + '.json'
    cur = {'replace': False, 'values': []}
    if os.path.exists(p):
        with open(p, encoding='utf8') as f:
            cur = json.load(f)
    for v in values:
        if v not in cur['values']: cur['values'].append(v)
    save_json(p, cur)


add_tag('minecraft/tags/block/mineable/axe', ['mythica:gingerbread_block', 'mythica:gingerbread_bricks'])
add_tag('minecraft/tags/block/mineable/shovel', ['mythica:icing_block'])

lang_path = os.path.join(A, 'lang', 'en_us.json')
with open(lang_path, encoding='utf8') as f:
    lang = json.load(f)
lang.update({'block.mythica.gingerbread_block': 'Gingerbread Block', 'block.mythica.gingerbread_bricks': 'Gingerbread Bricks',
             'block.mythica.icing_block': 'Icing Block'})
save_json(lang_path, lang)
print('landmark blocks written')
