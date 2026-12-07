"""Draws the Prologue's block textures and writes their models, blockstates, item models and
loot tables:
    python art/blocks/make_blocks.py

  paw_print        Chico's glowing gold paw prints (flat on the ground, fade after a while)
  present          a wrapped present in four colours; right-click to open
  advent_calendar  the Advent Calendar: 24 little doors and a star outline at the top whose
                   five points light up as the Star Fragments come home (fragments 0-5)
"""
import json, math, os, random
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources')
A = os.path.join(ROOT, 'assets', 'mythica')
TEX = os.path.join(A, 'textures', 'block')
rng = random.Random(24)
for d in (TEX, os.path.join(A, 'models', 'block'), os.path.join(A, 'blockstates'), os.path.join(A, 'items'),
          os.path.join(ROOT, 'data', 'mythica', 'loot_table', 'blocks')):
    os.makedirs(d, exist_ok=True)


def save_json(path, obj):
    with open(path, 'w', encoding='utf8') as f:
        json.dump(obj, f, indent=2)


def noise(c, a=0.06):
    f = 1 + (rng.random() * 2 - 1) * a
    return tuple(max(0, min(255, int(v * f))) for v in c[:3]) + ((c[3],) if len(c) == 4 else (255,))


# ============================================================================ paw print
GOLD = (255, 205, 70, 255); GOLD_LT = (255, 240, 170, 255)
img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
px = img.load()


def paw(cx, cy):
    """A paw print with the toes pointing up (north)."""
    for x, y in ((cx - 1, cy), (cx, cy), (cx + 1, cy), (cx - 1, cy + 1), (cx, cy + 1), (cx + 1, cy + 1), (cx, cy + 2)):
        px[x, y] = GOLD
    px[cx, cy] = GOLD_LT
    for x, y in ((cx - 2, cy - 2), (cx - 1, cy - 3), (cx + 1, cy - 3), (cx + 2, cy - 2)):
        px[x, y] = GOLD_LT


paw(4, 10)
paw(11, 4)
img.save(os.path.join(TEX, 'paw_print.png'))
save_json(os.path.join(A, 'models', 'block', 'paw_print.json'), {
    'textures': {'print': 'mythica:block/paw_print', 'particle': 'mythica:block/paw_print'},
    'ambientocclusion': False,
    'elements': [{'from': [0, 0.1, 0], 'to': [16, 0.1, 16], 'shade': False, 'light_emission': 12,
                  'faces': {'up': {'uv': [0, 0, 16, 16], 'texture': '#print'},
                            'down': {'uv': [0, 16, 16, 0], 'texture': '#print'}}}]})
variants = {}
for facing, rot in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
    for snow in ('true', 'false'):
        v = {'model': 'mythica:block/paw_print'}
        if rot:
            v['y'] = rot
        variants[f'facing={facing},on_snow={snow}'] = v
save_json(os.path.join(A, 'blockstates', 'paw_print.json'), {'variants': variants})

# ============================================================================ presents
COLORS = [('red', (196, 36, 44), (250, 210, 80)), ('green', (36, 130, 64), (240, 240, 245)),
          ('blue', (52, 92, 196), (250, 210, 80)), ('gold', (236, 186, 60), (190, 30, 40))]
for name, paper, ribbon in COLORS:
    side = Image.new('RGBA', (16, 16)); sp = side.load()
    top = Image.new('RGBA', (16, 16)); tp = top.load()
    for y in range(16):
        for x in range(16):
            c = paper
            if (x + y * 3) % 7 == 0:
                c = tuple(min(255, v + 28) for v in paper)     # little pattern dots
            sp[x, y] = noise(c)
            tp[x, y] = noise(c)
            if x in (7, 8):
                sp[x, y] = noise(ribbon)
            if x in (7, 8) or y in (7, 8):
                tp[x, y] = noise(ribbon)
    side.save(os.path.join(TEX, f'present_{name}.png'))
    top.save(os.path.join(TEX, f'present_{name}_top.png'))
    rib = Image.new('RGBA', (16, 16), noise(ribbon)); rib.save(os.path.join(TEX, f'present_{name}_ribbon.png'))
    t = {'side': f'mythica:block/present_{name}', 'top': f'mythica:block/present_{name}_top',
         'ribbon': f'mythica:block/present_{name}_ribbon', 'particle': f'mythica:block/present_{name}'}

    def cube(frm, to, tex_side, tex_top, rot=None):
        e = {'from': frm, 'to': to, 'faces': {}}
        for f in ('north', 'south', 'east', 'west'):
            e['faces'][f] = {'texture': tex_side}
        e['faces']['up'] = {'texture': tex_top}
        e['faces']['down'] = {'texture': tex_top}
        if rot:
            e['rotation'] = rot
        return e

    save_json(os.path.join(A, 'models', 'block', f'present_{name}.json'), {
        'parent': 'minecraft:block/block', 'textures': t,
        'elements': [
            cube([2, 0, 2], [14, 10, 14], '#side', '#top'),
            cube([1.5, 9, 1.5], [14.5, 11.5, 14.5], '#side', '#top'),
            cube([4, 11.5, 7], [8, 14.5, 9], '#ribbon', '#ribbon', {'angle': 22.5, 'axis': 'z', 'origin': [8, 11.5, 8]}),
            cube([8, 11.5, 7], [12, 14.5, 9], '#ribbon', '#ribbon', {'angle': -22.5, 'axis': 'z', 'origin': [8, 11.5, 8]}),
        ]})
save_json(os.path.join(A, 'blockstates', 'present.json'),
          {'variants': {f'color={i}': {'model': f'mythica:block/present_{n}'} for i, (n, _, _) in enumerate(COLORS)}})
save_json(os.path.join(A, 'items', 'present.json'), {'model': {'type': 'minecraft:model', 'model': 'mythica:block/present_red'}})
save_json(os.path.join(ROOT, 'data', 'mythica', 'loot_table', 'blocks', 'present.json'), {'type': 'minecraft:block', 'pools': []})

# ============================================================================ advent calendar
WOOD = (120, 74, 40); WOOD_DK = (84, 50, 26); WOOD_LT = (156, 104, 60)
RED = (170, 30, 38); RED_DK = (128, 20, 28)
CREAM = (238, 224, 190); CREAM_DK = (196, 176, 136)
STAR_OFF = (70, 60, 50); STAR_ON = (255, 220, 90); STAR_HOT = (255, 250, 210)


def star_points(cx, cy, r_out, r_in):
    pts = []
    for k in range(10):
        a = -math.pi / 2 + k * math.pi / 5
        r = r_out if k % 2 == 0 else r_in
        pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    return pts


def calendar_front(fragments):
    S = 32
    im = Image.new('RGBA', (S, S)); p = im.load()
    for y in range(S):
        for x in range(S):
            edge = x < 2 or y < 2 or x >= S - 2 or y >= S - 2
            p[x, y] = noise(WOOD_LT if edge and (x == 0 or y == 0) else WOOD if edge else (RED if (x + y) % 9 else RED_DK))
    d = ImageDraw.Draw(im)
    # the star at the top: each of its five points lights up with a fragment
    cx, cy = 16, 8
    pts = star_points(cx, cy, 6.6, 2.8)
    d.polygon(pts, fill=STAR_OFF + (255,))
    for k in range(5):
        if k < fragments:
            tri = [pts[(2 * k - 1) % 10], pts[2 * k], pts[(2 * k + 1) % 10], (cx, cy)]
            d.polygon(tri, fill=STAR_ON + (255,))
    if fragments >= 5:
        d.polygon(star_points(cx, cy, 3.0, 1.3), fill=STAR_HOT + (255,))
    d.polygon(pts, outline=(200, 160, 60, 255))
    # 24 little doors, 6 x 4, numbered left to right (door 1 has a gold star)
    n = 0
    for row in range(4):
        for col in range(6):
            n += 1
            x0, y0 = 3 + col * 4 + (1 if col >= 3 else 0), 16 + row * 4
            for yy in range(y0, y0 + 3):
                for xx in range(x0, x0 + 3):
                    p[xx, yy] = noise(CREAM if (xx - x0 + yy - y0) % 4 else CREAM_DK, 0.03)
            p[x0 + 1, y0 + 1] = (230, 180, 60, 255) if n == 1 else (150, 40, 40, 255)
    return im


for f in range(6):
    calendar_front(f).save(os.path.join(TEX, f'advent_calendar_front_{f}.png'))
side = Image.new('RGBA', (16, 16)); sp = side.load()
top = Image.new('RGBA', (16, 16)); tp = top.load()
for y in range(16):
    for x in range(16):
        sp[x, y] = noise(WOOD if y % 4 else WOOD_DK)
        tp[x, y] = noise(WOOD_LT if (x + y) % 5 else WOOD)
        if x in (0, 15) or y in (0, 15):
            sp[x, y] = noise(WOOD_DK)
            tp[x, y] = noise(WOOD_DK)
for x in (3, 12):                      # holly on the top
    for dx, dy in ((0, 0), (1, 0), (0, 1)):
        tp[x + dx, 7 + dy] = (40, 120, 50, 255)
    tp[x + 1, 8] = (200, 30, 40, 255)
side.save(os.path.join(TEX, 'advent_calendar_side.png'))
top.save(os.path.join(TEX, 'advent_calendar_top.png'))
for f in range(6):
    save_json(os.path.join(A, 'models', 'block', f'advent_calendar_{f}.json'), {
        'parent': 'minecraft:block/orientable',
        'textures': {'front': f'mythica:block/advent_calendar_front_{f}', 'side': 'mythica:block/advent_calendar_side',
                     'top': 'mythica:block/advent_calendar_top'}})
variants = {}
for facing, rot in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
    for f in range(6):
        v = {'model': f'mythica:block/advent_calendar_{f}'}
        if rot:
            v['y'] = rot
        variants[f'facing={facing},fragments={f}'] = v
save_json(os.path.join(A, 'blockstates', 'advent_calendar.json'), {'variants': variants})
save_json(os.path.join(A, 'items', 'advent_calendar.json'),
          {'model': {'type': 'minecraft:model', 'model': 'mythica:block/advent_calendar_0'}})
save_json(os.path.join(ROOT, 'data', 'mythica', 'loot_table', 'blocks', 'advent_calendar.json'), {
    'type': 'minecraft:block',
    'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': 'mythica:advent_calendar',
                                         'functions': [{'function': 'minecraft:copy_state', 'block': 'mythica:advent_calendar',
                                                        'properties': ['fragments']}]}],
               'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
save_json(os.path.join(ROOT, 'data', 'mythica', 'loot_table', 'blocks', 'paw_print.json'), {'type': 'minecraft:block', 'pools': []})

# ============================================================================ pup present
# Chico's present: green paper with air holes, a red ribbon and a gold bow.
def pres_cube(frm, to, tex_side, tex_top, rot=None):
    e = {'from': frm, 'to': to, 'faces': {}}
    for f in ('north', 'south', 'east', 'west'):
        e['faces'][f] = {'texture': tex_side}
    e['faces']['up'] = {'texture': tex_top}
    e['faces']['down'] = {'texture': tex_top}
    if rot:
        e['rotation'] = rot
    return e


PUP_PAPER = (40, 140, 70); PUP_RIBBON = (200, 36, 44); HOLE = (22, 30, 24)
side = Image.new('RGBA', (16, 16)); sp = side.load()
top = Image.new('RGBA', (16, 16)); tp = top.load()
for y in range(16):
    for x in range(16):
        c = PUP_PAPER if (x // 4 + y // 4) % 2 else tuple(min(255, v + 18) for v in PUP_PAPER)
        sp[x, y] = noise(c); tp[x, y] = noise(c)
        if x in (7, 8):
            sp[x, y] = noise(PUP_RIBBON)
        if x in (7, 8) or y in (7, 8):
            tp[x, y] = noise(PUP_RIBBON)
for hx, hy in ((3, 4), (12, 4), (3, 10), (12, 10), (5, 7), (10, 7)):            # air holes
    sp[hx, hy] = HOLE; sp[hx + 1, hy] = HOLE; sp[hx, hy + 1] = HOLE; sp[hx + 1, hy + 1] = (40, 52, 42, 255)
for hx, hy in ((3, 3), (12, 12), (3, 12), (12, 3)):
    tp[hx, hy] = HOLE; tp[hx + 1, hy] = HOLE
side.save(os.path.join(TEX, 'pup_present.png'))
top.save(os.path.join(TEX, 'pup_present_top.png'))
Image.new('RGBA', (16, 16), (236, 190, 60, 255)).save(os.path.join(TEX, 'pup_present_bow.png'))
save_json(os.path.join(A, 'models', 'block', 'pup_present.json'), {
    'parent': 'minecraft:block/block',
    'textures': {'side': 'mythica:block/pup_present', 'top': 'mythica:block/pup_present_top',
                 'ribbon': 'mythica:block/pup_present_bow', 'particle': 'mythica:block/pup_present'},
    'elements': [
        pres_cube([2, 0, 2], [14, 10, 14], '#side', '#top'),
        pres_cube([1.5, 9, 1.5], [14.5, 11.5, 14.5], '#side', '#top'),
        pres_cube([3.5, 11.5, 7], [8, 15, 9], '#ribbon', '#ribbon', {'angle': 22.5, 'axis': 'z', 'origin': [8, 11.5, 8]}),
        pres_cube([8, 11.5, 7], [12.5, 15, 9], '#ribbon', '#ribbon', {'angle': -22.5, 'axis': 'z', 'origin': [8, 11.5, 8]}),
    ]})
save_json(os.path.join(A, 'blockstates', 'pup_present.json'), {'variants': {'': {'model': 'mythica:block/pup_present'}}})
save_json(os.path.join(A, 'items', 'pup_present.json'), {'model': {'type': 'minecraft:model', 'model': 'mythica:block/pup_present'}})
save_json(os.path.join(ROOT, 'data', 'mythica', 'loot_table', 'blocks', 'pup_present.json'), {'type': 'minecraft:block', 'pools': []})

# ============================================================================ gravestone
# A mossy rounded headstone with an engraved cross, on a plinth, with a snowy grave mound.
STONE = (128, 128, 134); STONE_DK = (92, 92, 98); STONE_LT = (158, 158, 164); MOSS = (72, 110, 52)
face = Image.new('RGBA', (16, 16)); fp_ = face.load()
gside = Image.new('RGBA', (16, 16)); gp = gside.load()
for y in range(16):
    for x in range(16):
        c = STONE if (x * 7 + y * 3) % 11 else STONE_DK
        fp_[x, y] = noise(c, 0.08); gp[x, y] = noise(c, 0.08)
for y in range(3, 11):                         # the engraved cross
    fp_[7, y] = noise(STONE_DK, 0.03); fp_[8, y] = noise(STONE_DK, 0.03)
for x in range(5, 11):
    fp_[x, 5] = noise(STONE_DK, 0.03); fp_[x, 6] = noise(STONE_DK, 0.03)
for y in range(3, 11):
    fp_[9, y] = noise(STONE_LT, 0.03)          # a highlight edge on the cut
for x in range(5, 11):
    fp_[x, 7] = noise(STONE_LT, 0.03)
for x, y in ((3, 12), (4, 12), (3, 11), (12, 12), (11, 12), (12, 13), (4, 13), (3, 13), (5, 13), (11, 13)):
    fp_[x, y] = noise(MOSS); gp[x % 16, y] = noise(MOSS)
for x, y in ((2, 14), (13, 14), (6, 13), (9, 14)):
    gp[x, y] = noise(MOSS)
face.save(os.path.join(TEX, 'gravestone_front.png'))
gside.save(os.path.join(TEX, 'gravestone.png'))
mound = Image.new('RGBA', (16, 16)); mp = mound.load()
for y in range(16):
    for x in range(16):
        mp[x, y] = noise((240, 244, 250) if (x * 5 + y * 3) % 7 else (210, 218, 230), 0.03)   # snow-covered earth
for x, y in ((4, 6), (11, 9), (7, 12)):
    mp[x, y] = noise((110, 80, 50))
mound.save(os.path.join(TEX, 'gravestone_mound.png'))
dirt = Image.new('RGBA', (16, 16)); dp = dirt.load()
for y in range(16):
    for x in range(16):
        dp[x, y] = noise((112, 80, 52) if (x + y) % 3 else (90, 62, 40), 0.08)
dirt.save(os.path.join(TEX, 'gravestone_dirt.png'))


def gbox(frm, to, tex_all, front=None):
    e = {'from': frm, 'to': to, 'faces': {}}
    for f in ('north', 'south', 'east', 'west', 'up', 'down'):
        e['faces'][f] = {'texture': tex_all}
    if front:
        e['faces']['north'] = {'texture': front, 'uv': [frm[0], 16 - to[1], to[0], 16 - frm[1]]}
    return e


grave_elems = [
    gbox([2, 0, 9], [14, 2, 14], '#stone'),
    gbox([3, 2, 10], [13, 13, 13], '#stone', '#front'),
    gbox([4, 13, 10], [12, 14, 13], '#stone'),
    gbox([5.5, 14, 10], [10.5, 15, 13], '#stone'),
    {'from': [3, 0, 1], 'to': [13, 1.5, 9], 'faces': {'north': {'texture': '#dirt'}, 'south': {'texture': '#dirt'},
     'east': {'texture': '#dirt'}, 'west': {'texture': '#dirt'}, 'up': {'texture': '#mound'}, 'down': {'texture': '#dirt'}}},
]
save_json(os.path.join(A, 'models', 'block', 'gravestone.json'), {
    'parent': 'minecraft:block/block',
    'textures': {'stone': 'mythica:block/gravestone', 'front': 'mythica:block/gravestone_front',
                 'mound': 'mythica:block/gravestone_mound', 'dirt': 'mythica:block/gravestone_dirt',
                 'particle': 'mythica:block/gravestone'},
    'elements': grave_elems})
save_json(os.path.join(A, 'blockstates', 'gravestone.json'), {'variants': {
    f'facing={f}': ({'model': 'mythica:block/gravestone', 'y': r} if r else {'model': 'mythica:block/gravestone'})
    for f, r in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}})

# ============================================================================ star fragment (item)
# One point of the Christmas Star, snapped off: a golden spike with a jagged broken base.
ITEM_TEX = os.path.join(A, 'textures', 'item')
os.makedirs(ITEM_TEX, exist_ok=True)
os.makedirs(os.path.join(A, 'models', 'item'), exist_ok=True)
frag = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
fd = ImageDraw.Draw(frag)
OUT = (150, 96, 20, 255)
shard = [(12.5, 1.5), (14.2, 3.2), (9.6, 9.8), (8.0, 12.6), (6.4, 11.4), (4.6, 13.8), (2.4, 12.6), (3.4, 10.0), (1.6, 8.6), (4.8, 7.4)]
fd.polygon(shard, fill=(255, 196, 52, 255), outline=OUT)
fd.polygon([(12.5, 2.4), (13.4, 3.3), (8.6, 9.2), (6.0, 8.6)], fill=(255, 236, 150, 255))   # the bright ridge
fp = frag.load()
for x, y in ((12, 2), (13, 3), (11, 4), (5, 10), (4, 11)):
    fp[x, y] = (255, 252, 230, 255)
for x, y in ((2, 3), (14, 9), (9, 14)):                                                       # sparkles
    fp[x, y] = (255, 250, 210, 255)
for x, y in ((2, 2), (2, 4), (1, 3), (3, 3)):
    fp[x, y] = (255, 226, 120, 200)
frag.save(os.path.join(ITEM_TEX, 'star_fragment.png'))
save_json(os.path.join(A, 'models', 'item', 'star_fragment.json'),
          {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'mythica:item/star_fragment'}})
save_json(os.path.join(A, 'items', 'star_fragment.json'),
          {'model': {'type': 'minecraft:model', 'model': 'mythica:item/star_fragment'}})

# a preview sheet to eyeball
sheet = Image.new('RGBA', (32 * 8, 32 * 2), (40, 44, 60, 255))
sheet.alpha_composite(Image.open(os.path.join(TEX, 'paw_print.png')).resize((32, 32), Image.NEAREST), (0, 0))
for i, (n, _, _) in enumerate(COLORS):
    sheet.alpha_composite(Image.open(os.path.join(TEX, f'present_{n}.png')).resize((32, 32), Image.NEAREST), (32 + 32 * i, 0))
for f in range(6):
    sheet.alpha_composite(Image.open(os.path.join(TEX, f'advent_calendar_front_{f}.png')), (32 * f, 32))
sheet.alpha_composite(frag.resize((32, 32), Image.NEAREST), (32 * 6, 32))
sheet.alpha_composite(Image.open(os.path.join(TEX, 'pup_present.png')).resize((32, 32), Image.NEAREST), (32 * 5, 0))
sheet.alpha_composite(face.resize((32, 32), Image.NEAREST), (32 * 6, 0))
sheet.alpha_composite(mound.resize((32, 32), Image.NEAREST), (32 * 7, 0))
sheet.resize((sheet.width * 3, sheet.height * 3), Image.NEAREST).save('D:/Blender/blocks_sheet.png')
print('blocks written')
