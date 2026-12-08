"""Draws the North Pole's tree and decor blocks and writes their models, blockstates, item
models, loot tables and tags:
    python art/world/make_flora.py

  frosted_pine_log / _leaves / _lights   the forest's tree: dark bark with frost, snowy needles,
                                         and needles strung with little glowing lights
  candy_cane_log / peppermint_leaves     the Candy Cane Grove's tree: striped trunk, pink puffs
  ice_crystal                            the glacier tree's glowing crystal "leaves" (trunk: blue ice)
  <color>_ornament                       glowing baubles that hang under leaves (red, gold, blue, silver)
  candy_cane                             a candy cane stuck in the snow
  frost_flower                           a little icy flower that glows at night
"""
import json, math, os, random
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources')
A = os.path.join(ROOT, 'assets', 'mythica')
TEX = os.path.join(A, 'textures', 'block')
DATA = os.path.join(ROOT, 'data')
for d in (TEX, os.path.join(A, 'models', 'block'), os.path.join(A, 'models', 'item'), os.path.join(A, 'blockstates'),
          os.path.join(A, 'items'), os.path.join(DATA, 'mythica', 'loot_table', 'blocks')):
    os.makedirs(d, exist_ok=True)
rng = random.Random(1225)


def save_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf8') as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)


def jitter(c, a=0.08):
    f = 1 + (rng.random() * 2 - 1) * a
    return tuple(max(0, min(255, int(v * f))) for v in c[:3]) + ((c[3],) if len(c) == 4 else (255,))


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(len(a)))


def new():
    return Image.new('RGBA', (16, 16), (0, 0, 0, 0))


def save(img, name):
    img.save(os.path.join(TEX, name + '.png'))
    return img


# ============================================================================ frosted pine
BARK = (62, 42, 30, 255); BARK_DK = (40, 27, 20, 255); BARK_LT = (86, 60, 42, 255)
FROST = (226, 238, 250, 255); FROST_B = (186, 210, 236, 255)

img = new(); p = img.load()
for x in range(16):
    groove = x in (2, 6, 7, 11, 14)
    for y in range(16):
        c = BARK_DK if groove else (BARK_LT if (x + y * 3) % 11 == 0 else BARK)
        p[x, y] = jitter(c, 0.1)
# frost caught in the bark on one side, thicker near the top of the tile
for _ in range(34):
    x = rng.choice([0, 1, 3, 4, 5, 8, 9, 12, 13, 15]); y = rng.randrange(16)
    if rng.random() < (0.9 if x < 6 else 0.35):
        p[x, y] = jitter(FROST if rng.random() < 0.7 else FROST_B, 0.03)
log_side = save(img, 'frosted_pine_log')

img = new(); p = img.load()
for x in range(16):
    for y in range(16):
        d = math.hypot(x - 7.5, y - 7.5)
        if d > 7.2:
            p[x, y] = jitter(BARK_DK if (x + y) % 3 else FROST_B, 0.06)
        else:
            ring = int(d * 1.3) % 2
            p[x, y] = jitter((176, 140, 98, 255) if ring else (152, 116, 80, 255), 0.05)
for x, y in ((7, 7), (8, 8), (7, 8), (8, 7)):
    p[x, y] = (122, 90, 60, 255)
save(img, 'frosted_pine_log_top')

NEEDLE = (34, 78, 56, 255); NEEDLE_DK = (22, 54, 40, 255); NEEDLE_LT = (52, 104, 72, 255)
SNOW = (240, 246, 255, 255); SNOW_SH = (200, 216, 236, 255)
img = new(); p = img.load()
for x in range(16):
    for y in range(16):
        r = rng.random()
        if r < 0.12:
            continue                                   # holes, like vanilla leaves
        c = NEEDLE_DK if r < 0.35 else (NEEDLE_LT if r > 0.85 else NEEDLE)
        p[x, y] = jitter(c, 0.06)
# snow sitting on the boughs: short horizontal drifts with a blue shadow underneath
for _ in range(7):
    x0, y0 = rng.randrange(-2, 14), rng.randrange(0, 15)
    w = rng.randrange(3, 6)
    for x in range(x0, x0 + w):
        if 0 <= x < 16:
            p[x, y0] = jitter(SNOW, 0.02)
            if y0 + 1 < 16 and rng.random() < 0.6:
                p[x, y0 + 1] = jitter(SNOW_SH, 0.03)
pine_leaves = save(img, 'frosted_pine_leaves')

LIGHTS = [(255, 70, 70, 255), (255, 210, 80, 255), (90, 170, 255, 255), (120, 255, 140, 255), (255, 130, 220, 255)]
img = new(); p = img.load()
spots = [(2, 3), (7, 1), (12, 4), (4, 8), (10, 9), (14, 12), (1, 13), (7, 14)]
for i, (x, y) in enumerate(spots):
    p[x, y] = LIGHTS[i % len(LIGHTS)]
save(img, 'frosted_pine_lights')

# ============================================================================ candy cane tree
RED = (206, 32, 44, 255); RED_DK = (160, 20, 32, 255); WHITE = (248, 246, 244, 255); WHITE_SH = (222, 218, 220, 255)
img = new(); p = img.load()
for x in range(16):
    for y in range(16):
        s = (x + y) % 8
        if s < 3:
            c = RED if s else RED_DK
        elif s == 7:
            c = WHITE_SH
        else:
            c = WHITE
        p[x, y] = c
cane_side = save(img, 'candy_cane_log')

img = new(); p = img.load()
for x in range(16):
    for y in range(16):
        dx, dy = x - 7.5, y - 7.5
        d = math.hypot(dx, dy)
        if d > 7.6:
            p[x, y] = RED_DK
            continue
        a = math.atan2(dy, dx) + d * 0.22                      # a little swirl, like a peppermint
        sector = int((a + math.pi * 4) / (math.pi / 4)) % 2
        c = RED if sector else WHITE
        if d > 6.6:
            c = mix(c, (0, 0, 0, 255), 0.12)
        p[x, y] = c
save(img, 'candy_cane_log_top')

PINK = (244, 168, 192, 255); PINK_LT = (255, 214, 226, 255); PINK_DK = (214, 124, 158, 255)
MINT = (128, 214, 176, 255)
img = new(); p = img.load()
for x in range(16):
    for y in range(16):
        r = rng.random()
        if r < 0.1:
            continue
        c = PINK_DK if r < 0.3 else (PINK_LT if r > 0.8 else PINK)
        p[x, y] = jitter(c, 0.04)
for _ in range(9):                                       # sprinkles
    x, y = rng.randrange(16), rng.randrange(16)
    p[x, y] = rng.choice([RED, WHITE, MINT])
save(img, 'peppermint_leaves')

# ============================================================================ ice crystal
img = new(); p = img.load()
for x in range(16):
    for y in range(16):
        facet = ((x * 3 + y * 5) // 7 + (x * 5 - y * 2) // 9) % 3
        base = [(150, 214, 255, 150), (178, 230, 255, 170), (122, 190, 245, 140)][facet]
        p[x, y] = jitter(base, 0.04)
for i in range(16):                                      # bright crystal edges
    for x, y in ((i, (i * 2) % 16), ((i * 3) % 16, 15 - i)):
        if rng.random() < 0.55:
            p[x, y] = (226, 248, 255, 215)
for x, y in ((3, 4), (11, 2), (13, 11), (6, 12), (9, 7)):
    p[x, y] = (255, 255, 255, 240)
save(img, 'ice_crystal')

# ============================================================================ ornaments
ORNAMENTS = {'red': ((214, 36, 48), (255, 120, 120)), 'gold': ((232, 176, 40), (255, 236, 150)),
             'blue': ((44, 104, 222), (140, 196, 255)), 'silver': ((176, 186, 204), (246, 250, 255))}
for name, (base, hi) in ORNAMENTS.items():
    img = new(); p = img.load()
    # 0..5 x 0..5: the ball faces (shaded); 6..7: cap; 8: string
    for x in range(6):
        for y in range(6):
            d = math.hypot(x - 1.6, y - 1.6)
            c = mix(hi + (255,), base + (255,), min(1, d / 3.4))
            if x + y >= 9:
                c = mix(c, (0, 0, 0, 255), 0.25)
            p[x, y] = c
    p[1, 1] = (255, 255, 255, 255)
    for x in range(6, 8):
        for y in range(0, 2):
            p[x, y] = (210, 180, 90, 255) if name != 'silver' else (200, 204, 214, 255)
    for y in range(16):
        p[8, y] = (230, 220, 200, 255)
    save(img, f'{name}_ornament')

# ============================================================================ frost flower
img = new(); p = img.load(); d = ImageDraw.Draw(img)
STEM = (150, 196, 220, 255)
for y in range(8, 16):
    p[7 + (1 if y in (12, 13) else 0), y] = STEM
for x, y in ((9, 12), (10, 11), (11, 11), (5, 14), (6, 13), (4, 14)):     # little leaves
    p[x, y] = (186, 224, 242, 255)
cx, cy = 7.5, 5.5
for k in range(6):                                                         # six icy petals
    a = k * math.pi / 3 + math.pi / 6
    tip = (cx + math.cos(a) * 5.2, cy + math.sin(a) * 5.2)
    side1 = (cx + math.cos(a + 0.5) * 2.4, cy + math.sin(a + 0.5) * 2.4)
    side2 = (cx + math.cos(a - 0.5) * 2.4, cy + math.sin(a - 0.5) * 2.4)
    d.polygon([(cx, cy), side1, tip, side2], fill=(132, 200, 252, 255))
    mid = (cx + math.cos(a) * 3.6, cy + math.sin(a) * 3.6)
    d.line([(cx, cy), mid], fill=(214, 242, 255, 255))
d.ellipse([cx - 1.4, cy - 1.4, cx + 1.4, cy + 1.4], fill=(255, 255, 255, 255))
save(img, 'frost_flower')

# ============================================================================ models, blockstates, items, loot


def block_item(name, model=None, generated=None):
    if generated:
        save_json(os.path.join(A, 'models', 'item', name + '.json'),
                  {'parent': 'minecraft:item/generated', 'textures': {'layer0': generated}})
        model = 'mythica:item/' + name
    save_json(os.path.join(A, 'items', name + '.json'),
              {'model': {'type': 'minecraft:model', 'model': model or 'mythica:block/' + name}})


def drops_self(name, silk_only=False):
    entry = {'type': 'minecraft:item', 'name': 'mythica:' + name}
    pool = {'rolls': 1, 'entries': [entry], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}
    if silk_only:
        pool['conditions'] = [{'condition': 'minecraft:any_of', 'terms': [
            {'condition': 'minecraft:match_tool', 'predicate': {'items': 'minecraft:shears'}},
            {'condition': 'minecraft:match_tool', 'predicate': {'predicates': {'minecraft:enchantments': [
                {'enchantments': 'minecraft:silk_touch', 'levels': {'min': 1}}]}}}]}]
    save_json(os.path.join(DATA, 'mythica', 'loot_table', 'blocks', name + '.json'),
              {'type': 'minecraft:block', 'pools': [pool], 'random_sequence': 'mythica:blocks/' + name})


def pillar(name):
    save_json(os.path.join(A, 'models', 'block', name + '.json'), {
        'parent': 'minecraft:block/cube_column',
        'textures': {'end': f'mythica:block/{name}_top', 'side': f'mythica:block/{name}'}})
    save_json(os.path.join(A, 'models', 'block', name + '_horizontal.json'), {
        'parent': 'minecraft:block/cube_column_horizontal',
        'textures': {'end': f'mythica:block/{name}_top', 'side': f'mythica:block/{name}'}})
    save_json(os.path.join(A, 'blockstates', name + '.json'), {'variants': {
        'axis=y': {'model': f'mythica:block/{name}'},
        'axis=z': {'model': f'mythica:block/{name}_horizontal', 'x': 90},
        'axis=x': {'model': f'mythica:block/{name}_horizontal', 'x': 90, 'y': 90}}})
    block_item(name)
    drops_self(name)


def simple(name, model):
    save_json(os.path.join(A, 'models', 'block', name + '.json'), model)
    save_json(os.path.join(A, 'blockstates', name + '.json'), {'variants': {'': {'model': 'mythica:block/' + name}}})


def cube_faces(tex, emission=0, inflate=0.0):
    e = {'from': [-inflate] * 3, 'to': [16 + inflate] * 3,
         'faces': {f: {'uv': [0, 0, 16, 16], 'texture': tex, 'cullface': f} for f in
                   ('north', 'south', 'east', 'west', 'up', 'down')}}
    if emission:
        e['light_emission'] = emission
        e['shade'] = False
        for f in e['faces'].values():
            f.pop('cullface')
    return e


pillar('frosted_pine_log')
pillar('candy_cane_log')

simple('frosted_pine_leaves', {'parent': 'minecraft:block/leaves', 'textures': {'all': 'mythica:block/frosted_pine_leaves'}})
simple('frosted_pine_lights', {
    'parent': 'minecraft:block/block',
    'textures': {'all': 'mythica:block/frosted_pine_leaves', 'lights': 'mythica:block/frosted_pine_lights',
                 'particle': 'mythica:block/frosted_pine_leaves'},
    'elements': [cube_faces('#all'), cube_faces('#lights', emission=15, inflate=0.02)]})
simple('peppermint_leaves', {'parent': 'minecraft:block/leaves', 'textures': {'all': 'mythica:block/peppermint_leaves'}})
simple('ice_crystal', {
    'parent': 'minecraft:block/block',
    'textures': {'all': 'mythica:block/ice_crystal', 'particle': 'mythica:block/ice_crystal'},
    'elements': [cube_faces('#all', emission=10)]})
for n in ('frosted_pine_leaves', 'frosted_pine_lights', 'peppermint_leaves', 'ice_crystal'):
    block_item(n)
    drops_self(n, silk_only=True)

# Ornaments hang from the block above: string, cap, then a 6px ball (with a soft glow).
for name in ORNAMENTS:
    n = f'{name}_ornament'
    t = '#o'
    ball = {'from': [5, 3, 5], 'to': [11, 9, 11], 'light_emission': 10,
            'faces': {f: {'uv': [0, 0, 6, 6], 'texture': t} for f in ('north', 'south', 'east', 'west', 'up', 'down')}}
    cap = {'from': [7, 9, 7], 'to': [9, 10, 9],
           'faces': {f: {'uv': [6, 0, 8, 1], 'texture': t} for f in ('north', 'south', 'east', 'west', 'up', 'down')}}
    strings = [{'from': [8, 10, 7.5], 'to': [8, 16, 8.5], 'rotation': {'angle': 45, 'axis': 'y', 'origin': [8, 8, 8]},
                'shade': False, 'faces': {'east': {'uv': [8, 0, 9, 6], 'texture': t}, 'west': {'uv': [8, 0, 9, 6], 'texture': t}}},
               {'from': [8, 10, 7.5], 'to': [8, 16, 8.5], 'rotation': {'angle': -45, 'axis': 'y', 'origin': [8, 8, 8]},
                'shade': False, 'faces': {'east': {'uv': [8, 0, 9, 6], 'texture': t}, 'west': {'uv': [8, 0, 9, 6], 'texture': t}}}]
    simple(n, {'textures': {'o': f'mythica:block/{n}', 'particle': f'mythica:block/{n}'},
               'ambientocclusion': False, 'elements': [ball, cap] + strings})
    block_item(n)
    drops_self(n)

# The candy cane: a 2px pole with the hook curling over towards the north (rotated by facing).
t = '#c'
def box(a, b):
    return {'from': a, 'to': b, 'faces': {f: {'texture': t} for f in ('north', 'south', 'east', 'west', 'up', 'down')}}
save_json(os.path.join(A, 'models', 'block', 'candy_cane.json'), {
    'textures': {'c': 'mythica:block/candy_cane_log', 'particle': 'mythica:block/candy_cane_log'},
    'elements': [box([7, 0, 7], [9, 13, 9]), box([7, 13, 4], [9, 15, 9]), box([7, 10, 3], [9, 13, 5])]})
save_json(os.path.join(A, 'blockstates', 'candy_cane.json'), {'variants': {
    f'facing={f}': ({'model': 'mythica:block/candy_cane', 'y': r} if r else {'model': 'mythica:block/candy_cane'})
    for f, r in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}})
block_item('candy_cane')
drops_self('candy_cane')

# The frost flower: a cross like vanilla flowers, but glowing.
def plane(angle):
    return {'from': [0.8, 0, 8], 'to': [15.2, 16, 8], 'shade': False, 'light_emission': 9,
            'rotation': {'angle': angle, 'axis': 'y', 'origin': [8, 8, 8], 'rescale': True},
            'faces': {'north': {'uv': [0, 0, 16, 16], 'texture': '#f'}, 'south': {'uv': [0, 0, 16, 16], 'texture': '#f'}}}
simple('frost_flower', {'textures': {'f': 'mythica:block/frost_flower', 'particle': 'mythica:block/frost_flower'},
                        'ambientocclusion': False, 'elements': [plane(45), plane(-45)]})
block_item('frost_flower', generated='mythica:block/frost_flower')
drops_self('frost_flower')

# ============================================================================ tags and names
def tag(path, values):
    save_json(os.path.join(DATA, *path.split('/')) + '.json', {'replace': False, 'values': values})

LOGS = ['mythica:frosted_pine_log', 'mythica:candy_cane_log']
LEAVES = ['mythica:frosted_pine_leaves', 'mythica:frosted_pine_lights', 'mythica:peppermint_leaves', 'mythica:ice_crystal']
tag('minecraft/tags/block/logs', LOGS)
tag('minecraft/tags/block/logs_that_burn', LOGS)
tag('minecraft/tags/block/mineable/axe', LOGS + ['mythica:candy_cane'])
tag('minecraft/tags/block/leaves', LEAVES)
tag('minecraft/tags/block/mineable/hoe', LEAVES)
tag('minecraft/tags/item/logs', LOGS)
tag('minecraft/tags/item/logs_that_burn', LOGS)
tag('minecraft/tags/item/leaves', LEAVES)

names = {
    'frosted_pine_log': 'Frosted Pine Log', 'candy_cane_log': 'Candy Cane Log',
    'frosted_pine_leaves': 'Frosted Pine Needles', 'frosted_pine_lights': 'Twinkling Pine Needles',
    'peppermint_leaves': 'Peppermint Leaves', 'ice_crystal': 'Ice Crystal',
    'red_ornament': 'Red Ornament', 'gold_ornament': 'Gold Ornament', 'blue_ornament': 'Blue Ornament',
    'silver_ornament': 'Silver Ornament', 'candy_cane': 'Candy Cane', 'frost_flower': 'Frost Flower'}
lang_path = os.path.join(A, 'lang', 'en_us.json')
with open(lang_path, encoding='utf8') as f:
    lang = json.load(f)
for k, v in names.items():
    lang['block.mythica.' + k] = v
save_json(lang_path, lang)

# a preview sheet to eyeball
order = ['frosted_pine_log', 'frosted_pine_log_top', 'frosted_pine_leaves', 'frosted_pine_lights', 'candy_cane_log',
         'candy_cane_log_top', 'peppermint_leaves', 'ice_crystal', 'red_ornament', 'gold_ornament', 'blue_ornament',
         'silver_ornament', 'frost_flower']
sheet = Image.new('RGBA', (48 * len(order), 48), (60, 70, 90, 255))
for i, n in enumerate(order):
    sheet.alpha_composite(Image.open(os.path.join(TEX, n + '.png')).resize((48, 48), Image.NEAREST), (48 * i, 0))
sheet.save(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'flora_sheet.png'))
print('flora written')
