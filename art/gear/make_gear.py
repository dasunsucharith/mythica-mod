"""Pip's gift for Chapter 1: the Elf-Forged armor set and the Candy Cane Sword.
    python art/gear/make_gear.py

Writes the worn armor textures (64x32 humanoid layout), the item icons, the item models and
the equipment asset.
"""
import json, os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'assets', 'mythica')
rng = random.Random(7)
for d in ('textures/entity/equipment/humanoid', 'textures/entity/equipment/humanoid_leggings', 'textures/item', 'models/item',
          'items', 'equipment'):
    os.makedirs(os.path.join(ROOT, d), exist_ok=True)

GREEN = (46, 128, 64); GREEN_DK = (30, 92, 46); RED = (190, 34, 44); RED_DK = (140, 22, 32)
FUR = (244, 244, 240); FUR_DK = (214, 214, 210); GOLD = (240, 196, 64); GOLD_DK = (186, 138, 34)
BROWN = (110, 66, 36); BROWN_DK = (78, 44, 22); BLACK = (34, 30, 30)


def n(c, a=0.05):
    f = 1 + (rng.random() * 2 - 1) * a
    return tuple(max(0, min(255, int(v * f))) for v in c[:3]) + (255,)


def box_faces(u, v, w, h, d):
    """UV rectangles of a Minecraft model box: name -> (x, y, width, height)."""
    return {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h),
            'front': (u + d, v + d, w, h), 'left': (u + d + w, v + d, d, h), 'back': (u + d + w + d, v + d, w, h)}


def paint(px, rect, fn):
    x0, y0, w, h = rect
    for y in range(h):
        for x in range(w):
            c = fn(x, y, w, h)
            if c is not None:
                px[x0 + x, y0 + y] = c


# ---------------------------------------------------------------- worn: hat, tunic, boots
main = Image.new('RGBA', (64, 32), (0, 0, 0, 0)); mp = main.load()
head = box_faces(0, 0, 8, 8, 8)


def hat_side(x, y, w, h):
    if y >= 6: return n(FUR if (x + y) % 3 else FUR_DK)            # fur band round the brim
    if y == 5: return n(RED)
    return n(GREEN if (x * 3 + y) % 5 else GREEN_DK)


for k in ('right', 'front', 'left', 'back'):
    paint(mp, head[k], hat_side)
paint(mp, head['top'], lambda x, y, w, h: n(GOLD) if (x, y) in ((3, 3), (4, 3), (3, 4), (4, 4)) else n(GREEN if (x + y) % 4 else GREEN_DK))
mp[11, 13] = n(GOLD); mp[12, 13] = n(GOLD); mp[11, 14] = n(GOLD_DK); mp[12, 14] = n(GOLD_DK)   # a little bell on the front band

body = box_faces(16, 16, 8, 12, 4)


def tunic(x, y, w, h):
    if y == 0: return n(FUR if x % 2 else FUR_DK)                    # fur collar
    if y in (6, 7): return n(BLACK)                                   # belt
    if y >= 10: return n(RED if (x // 2) % 2 else RED_DK)             # zig-zag hem
    return n(GREEN if (x + y * 2) % 7 else GREEN_DK)


for k in ('right', 'front', 'left', 'back'):
    paint(mp, body[k], tunic)
paint(mp, body['top'], lambda x, y, w, h: n(FUR))
paint(mp, body['bottom'], lambda x, y, w, h: n(RED))
fx, fy = body['front'][0], body['front'][1]
for x, y in ((3, 6), (4, 6), (3, 7), (4, 7)):
    mp[fx + x, fy + y] = n(GOLD)                                      # buckle
for y in (2, 4, 8):
    mp[fx + 4, fy + y] = n(GOLD_DK)                                   # buttons

arm = box_faces(40, 16, 4, 12, 4)


def sleeve(x, y, w, h):
    if y >= 10: return n(FUR if (x + y) % 2 else FUR_DK)              # fur cuff
    if y == 9: return n(RED)
    return n(GREEN if (x + y) % 5 else GREEN_DK)


for k in ('right', 'front', 'left', 'back'):
    paint(mp, arm[k], sleeve)
paint(mp, arm['top'], lambda x, y, w, h: n(GREEN))
paint(mp, arm['bottom'], lambda x, y, w, h: n(FUR))

leg = box_faces(0, 16, 4, 12, 4)


def boot(x, y, w, h):
    if y < 7: return None                                             # boots only cover the shins
    if y == 7: return n(FUR)
    if y == 9 and x in (1, 2): return n(GOLD)
    return n(BROWN if (x + y) % 3 else BROWN_DK)


for k in ('right', 'front', 'left', 'back'):
    paint(mp, leg[k], boot)
paint(mp, leg['bottom'], lambda x, y, w, h: n(BROWN_DK))
main.save(os.path.join(ROOT, 'textures/entity/equipment/humanoid/elf.png'))

# ---------------------------------------------------------------- worn: candy-stripe leggings
legs = Image.new('RGBA', (64, 32), (0, 0, 0, 0)); lp = legs.load()


def stripes(x, y, w, h):
    return n(RED) if (x + y) % 4 < 2 else n(FUR)


for k in ('right', 'front', 'left', 'back'):
    paint(lp, leg[k], stripes)
paint(lp, leg['top'], lambda x, y, w, h: n(GREEN))
for k in ('right', 'front', 'left', 'back'):
    paint(lp, body[k], lambda x, y, w, h: n(GREEN_DK) if y >= 8 else None)
paint(lp, body['bottom'], lambda x, y, w, h: n(GREEN_DK))
legs.save(os.path.join(ROOT, 'textures/entity/equipment/humanoid_leggings/elf.png'))

# ---------------------------------------------------------------- item icons


def icon(rows, palette, name):
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); p = im.load()
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != '.':
                p[x, y] = palette[ch]
    im.save(os.path.join(ROOT, 'textures/item', name + '.png'))
    return im


PAL = {'g': GREEN + (255,), 'G': GREEN_DK + (255,), 'r': RED + (255,), 'R': RED_DK + (255,), 'w': FUR + (255,),
       'W': FUR_DK + (255,), 'y': GOLD + (255,), 'Y': GOLD_DK + (255,), 'b': BROWN + (255,), 'B': BROWN_DK + (255,),
       'k': BLACK + (255,), 'o': (60, 40, 30, 255)}
icons = {
    'elf_hat': [
        "................",
        "..........yy....",
        ".........yYy....",
        "........gGy.....",
        ".......gggG.....",
        "......ggggG.....",
        ".....gggggG.....",
        "....ggggggGG....",
        "...gggggggggG...",
        "...ggggggggGG...",
        "..rrrrrrrrrrrr..",
        "..wWwwWwwWwwWw..",
        "..wwwWwwwWwwww..",
        "................",
        "................",
        "................"],
    'elf_tunic': [
        "................",
        "...wWw....wWw...",
        "..gwwwwwwwwwwg..",
        ".gggggg..ggggGg.",
        ".ggggggyYggggGg.",
        ".gg.gggggggg.Gg.",
        ".ww.gggyYggg.ww.",
        ".Ww.kkkyykkk.Ww.",
        "....gggggggg....",
        "....ggggggGg....",
        "....rRrRrRrR....",
        "....RrRrRrRr....",
        "................",
        "................",
        "................",
        "................"],
    'elf_leggings': [
        "................",
        "...GGGGGGGGGG...",
        "...rwrwrwrwrwr..",
        "...wrwrwwrwrww..",
        "...rwrw..rwrw...",
        "...wrwr..wrwr...",
        "...rwrw..rwrw...",
        "...wrwr..wrwr...",
        "...rwrw..rwrw...",
        "...wrwr..wrwr...",
        "...rwrw..rwrw...",
        "...wrwr..wrwr...",
        "................",
        "................",
        "................",
        "................"],
    'elf_boots': [
        "................",
        "................",
        "................",
        "................",
        "...wWw....wWw...",
        "...bbb....bbb...",
        "...byb....byb...",
        "...bbb....bbb...",
        "...bbb....bbb...",
        "..bbbb...bbbb...",
        ".bbbBB..bbbBB...",
        "bbbBBB.bbbBBB...",
        "Bb.....Bb.......",
        "................",
        "................",
        "................"],
    'candy_cane_sword': [
        "...........wrw..",
        "..........wrwrw.",
        ".........rwr..rw",
        "........wrw...wr",
        ".......rwr......",
        "......wrw.......",
        ".....rwr........",
        "....wrw.........",
        "...rwr..........",
        ".yYwrw..........",
        ".YykY...........",
        "..kgk...........",
        ".gGk.Y..........",
        "gGk..yY.........",
        "Gk..............",
        "................"],
}
ims = {k: icon(v, PAL, k) for k, v in icons.items()}
for k in icons:
    with open(os.path.join(ROOT, 'models/item', k + '.json'), 'w') as f:
        json.dump({'parent': 'minecraft:item/handheld' if k == 'candy_cane_sword' else 'minecraft:item/generated',
                   'textures': {'layer0': 'mythica:item/' + k}}, f, indent=2)
    with open(os.path.join(ROOT, 'items', k + '.json'), 'w') as f:
        json.dump({'model': {'type': 'minecraft:model', 'model': 'mythica:item/' + k}}, f, indent=2)
with open(os.path.join(ROOT, 'equipment', 'elf.json'), 'w') as f:
    json.dump({'layers': {'humanoid': [{'texture': 'mythica:elf'}], 'humanoid_leggings': [{'texture': 'mythica:elf'}]}}, f, indent=2)

sheet = Image.new('RGBA', (64 * 4 + 16 * 4 * 5, 128), (40, 44, 60, 255))
sheet.alpha_composite(main.resize((256, 128), Image.NEAREST), (0, 0))
sheet.alpha_composite(legs.resize((256, 128), Image.NEAREST), (256, 0))
for i, k in enumerate(icons):
    sheet.alpha_composite(ims[k].resize((64, 64), Image.NEAREST), (512 + (i % 3) * 64 + 0, (i // 3) * 64))
sheet.save('D:/Blender/gear_sheet.png')
print('gear written')
