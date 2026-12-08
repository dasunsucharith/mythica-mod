"""North Pole portal textures and models, plus the Sleigh Bell and Letter icons.
Run from the repo root: python art/world/make_portal.py"""
import json, math, os, random
from PIL import Image

ROOT = 'src/main/resources/assets/mythica'
for d in ('textures/block', 'textures/item', 'models/block', 'models/item', 'items', 'blockstates'):
    os.makedirs(os.path.join(ROOT, d), exist_ok=True)

def save_json(path, data):
    with open(os.path.join(ROOT, path), 'w') as f:
        json.dump(data, f, indent=2)
        f.write('\n')

# ---------------------------------------------------------------- the portal: an icy aurora, animated
FRAMES = 32
rnd = random.Random(7)
stars = [(rnd.randrange(16), rnd.randrange(16), rnd.randrange(FRAMES)) for _ in range(10)]
img = Image.new('RGBA', (16, 16 * FRAMES))
for f in range(FRAMES):
    t = f / FRAMES * 2 * math.pi
    for y in range(16):
        for x in range(16):
            # Two soft bands of aurora drifting through pale ice-blue.
            a = math.sin(x * 0.45 + y * 0.25 + t) + math.sin(y * 0.6 - x * 0.2 - t * 2) * 0.6
            b = math.sin(x * 0.3 - y * 0.5 + t * 3) * 0.5 + 0.5
            g = max(0.0, a) / 1.6
            r = int(150 + 60 * b * (1 - g))
            gr = int(200 + 55 * g)
            bl = int(245 + 10 * b)
            r, gr = int(r * (1 - g * 0.5)), gr
            alpha = int(150 + 70 * g)
            img.putpixel((x, y + 16 * f), (min(255, r), min(255, gr), min(255, bl), alpha))
    for sx, sy, phase in stars:
        k = (f - phase) % FRAMES
        if k < 4:
            bright = [255, 230, 200, 170][k]
            img.putpixel((sx, sy + 16 * f), (bright, 255, 255, 240))
img.save(os.path.join(ROOT, 'textures/block/north_pole_portal.png'))
with open(os.path.join(ROOT, 'textures/block/north_pole_portal.png.mcmeta'), 'w') as fh:
    json.dump({'animation': {'frametime': 2, 'interpolate': True}}, fh, indent=2)

for axis, model in (('x', 'ns'), ('z', 'ew')):
    save_json(f'models/block/north_pole_portal_{model}.json', {
        'parent': f'minecraft:block/nether_portal_{model}',
        'textures': {'particle': 'mythica:block/north_pole_portal', 'portal': 'mythica:block/north_pole_portal'}})
save_json('blockstates/north_pole_portal.json', {'variants': {
    'axis=x': {'model': 'mythica:block/north_pole_portal_ns'},
    'axis=z': {'model': 'mythica:block/north_pole_portal_ew'}}})

# ---------------------------------------------------------------- icons
def icon(rows, palette):
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != '.': im.putpixel((x, y), palette[ch])
    return im

bell = icon([
    '................',
    '.......rr.......',
    '......r..r......',
    '.....RrRRrR.....',
    '......RRRR......',
    '.....YYYYYY.....',
    '....YyYYYYYY....',
    '....YyYYYYYY....',
    '...YyYYYYYYYY...',
    '...YyYYYYYYYY...',
    '..YyYYYYYYYYYY..',
    '..ODDDDDDDDDDO..',
    '...OOOOOOOOOO...',
    '.......kk.......',
    '.......kk.......',
    '................'], {
    'r': (200, 30, 40, 255), 'R': (150, 20, 30, 255), 'Y': (240, 190, 50, 255), 'y': (255, 240, 160, 255),
    'D': (200, 140, 30, 255), 'O': (150, 95, 20, 255), 'k': (90, 60, 20, 255)})
bell.save(os.path.join(ROOT, 'textures/item/sleigh_bell.png'))

letter = icon([
    '................',
    '..PPPPPPPPPPPP..',
    '..PpppppppppPP..',
    '..PpLLLLLLppPP..',
    '..PppppppppppP..',
    '..PpLLLLLLLLpP..',
    '..PppppppppppP..',
    '..PpLLLLLpppPP..',
    '..PppppppppppP..',
    '..PpLLLLLLLppP..',
    '..PppppppRRppP..',
    '..PpppppRrrRpP..',
    '..PppppppRRppP..',
    '..PPPPPPPPPPPP..',
    '................',
    '................'], {
    'P': (190, 160, 110, 255), 'p': (240, 225, 190, 255), 'L': (90, 120, 180, 255),
    'R': (170, 20, 30, 255), 'r': (220, 60, 60, 255)})
letter.save(os.path.join(ROOT, 'textures/item/north_pole_letter.png'))

for k in ('sleigh_bell', 'north_pole_letter'):
    save_json(f'models/item/{k}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'mythica:item/{k}'}})
    save_json(f'items/{k}.json', {'model': {'type': 'minecraft:model', 'model': f'mythica:item/{k}'}})
print('ok')
