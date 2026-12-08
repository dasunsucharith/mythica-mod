"""Pip's gift for Chapter 1: the Elf-Forged armor set and the Candy Cane Sword (v2).
    python art/gear/make_gear.py

Writes the worn armor textures (64x32 humanoid layout), the item icons, the item models and
the equipment asset, plus art/gear/gear_sheet.png to look at.
"""
import json, math, os, random
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, '..', '..', 'src', 'main', 'resources', 'assets', 'mythica')
rng = random.Random(7)
for d in ('textures/entity/equipment/humanoid', 'textures/entity/equipment/humanoid_leggings', 'textures/item', 'models/item',
          'items', 'equipment'):
    os.makedirs(os.path.join(ROOT, d), exist_ok=True)

GREEN = (52, 140, 70); GREEN_LT = (86, 176, 96); GREEN_DK = (30, 92, 46); GREEN_DD = (20, 64, 34)
RED = (200, 36, 46); RED_LT = (232, 78, 80); RED_DK = (140, 22, 32)
FUR = (246, 246, 242); FUR_DK = (212, 214, 216); FUR_DD = (180, 184, 190)
GOLD = (246, 204, 70); GOLD_LT = (255, 236, 140); GOLD_DK = (190, 138, 34)
BROWN = (120, 72, 40); BROWN_LT = (150, 96, 56); BROWN_DK = (80, 46, 24); SOLE = (54, 36, 24)
HOLLY = (34, 110, 50); BERRY = (214, 30, 40); OUT = (36, 26, 26)


def n(c, a=0.035, k=1.0):
    f = k * (1 + (rng.random() * 2 - 1) * a)
    return tuple(max(0, min(255, int(v * f))) for v in c[:3]) + (255,)


def lit(y, h, top=1.08, bottom=0.86):
    """Soft top-to-bottom shading for a face."""
    return top + (bottom - top) * (y / max(1, h - 1))


def box_faces(u, v, w, h, d):
    return {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h),
            'front': (u + d, v + d, w, h), 'left': (u + d + w, v + d, d, h), 'back': (u + d + w + d, v + d, w, h)}


def paint(px, rect, fn):
    x0, y0, w, h = rect
    for y in range(h):
        for x in range(w):
            c = fn(x, y, w, h)
            if c is not None:
                px[x0 + x, y0 + y] = c


SIDES = ('right', 'front', 'left', 'back')
main = Image.new('RGBA', (64, 32), (0, 0, 0, 0)); mp = main.load()

# ---------------------------------------------------------------- hat
head = box_faces(0, 0, 8, 8, 8)


def hat(face):
    def f(x, y, w, h):
        k = lit(y, h, 1.1, 0.92)
        if y == 7: return n(FUR_DK if x % 3 == 1 else FUR, k=1.0)              # fur brim, tufted
        if y == 6: return n(FUR if (x + 1) % 3 else FUR_DK)
        if y == 5: return n(GOLD if x % 2 == 0 else GOLD_DK)                      # braided gold trim
        # the cone's cloth wraps round in a spiral fold
        fold = (x + y + (0, 2, 4, 6)[SIDES.index(face)]) % 8
        if fold == 0: return n(GREEN_DD, k=k)
        if fold == 1: return n(GREEN_LT, k=k)
        return n(GREEN if fold < 5 else GREEN_DK, k=k)
    return f


for k in SIDES:
    paint(mp, head[k], hat(k))
# holly sprig and a bell on the front of the brim
fx, fy = head['front'][:2]
for (x, y, c) in ((2, 5, HOLLY), (3, 6, HOLLY), (5, 5, HOLLY), (4, 6, HOLLY), (3, 5, BERRY), (4, 5, BERRY)):
    mp[fx + x, fy + y] = n(c)


def hat_top(x, y, w, h):
    d = math.hypot(x - 3.5, y - 3.5)
    if d < 1.3: return n(GOLD_LT if (x + y) % 2 else GOLD)                      # the bell on the tip
    if d < 2.0: return n(GOLD_DK)
    ang = math.atan2(y - 3.5, x - 3.5)
    return n(GREEN_LT if int((ang + math.pi) / (math.pi / 3) + d) % 3 == 0 else GREEN)


paint(mp, head['top'], hat_top)
paint(mp, head['bottom'], lambda x, y, w, h: n(GREEN_DK))

# ---------------------------------------------------------------- tunic
body = box_faces(16, 16, 8, 12, 4)


def tunic(face):
    def f(x, y, w, h):
        k = lit(y, h)
        if y == 0: return n(FUR if x % 2 else FUR_DK)                            # fur collar
        if y == 1:
            if face == 'front' and x in (3, 4): return n(GOLD)                    # collar clasp
            return n(FUR_DK if x % 2 else FUR_DD)
        if y in (6, 7):                                                           # belt
            if face == 'front' and x in (3, 4): return n(GOLD_LT if y == 6 else GOLD)
            if face == 'front' and x in (2, 5): return n(GOLD_DK)
            return n(BROWN_DK if y == 7 else BROWN)
        if y >= 10:                                                               # pointed elf hem
            point = (x % 4) in (1, 2)
            if y == 11 and not point: return n(GOLD_DK)
            return n(RED_LT if y == 10 and point else RED) if point or y == 10 else n(RED_DK)
        if y == 9: return n(GOLD if x % 2 else GOLD_DK)                           # gold trim above the hem
        if face == 'front' and x in (3, 4):                                       # embroidered placket and buttons
            if y in (3, 5, 8): return n(GOLD_LT) if x == 3 else n(GOLD_DK)
            return n(GREEN_LT, k=k) if x == 3 else n(GREEN_DK, k=k)
        if face in ('right', 'left') and x in (0, 3): return n(GREEN_DK, k=k)     # side seams
        return n(GREEN, k=k) if (x * 3 + y) % 7 else n(GREEN_DK, k=k)
    return f


for k in SIDES:
    paint(mp, body[k], tunic(k))
paint(mp, body['top'], lambda x, y, w, h: n(FUR if (x + y) % 2 else FUR_DK))
paint(mp, body['bottom'], lambda x, y, w, h: n(RED_DK))
arm = box_faces(40, 16, 4, 12, 4)


def sleeve(face):
    def f(x, y, w, h):
        k = lit(y, h)
        if y <= 1: return n(RED if (x + y) % 2 else RED_DK) if y == 1 else n(GOLD if x % 2 else GOLD_DK)   # epaulette
        if y >= 10: return n(FUR if (x + y) % 2 else FUR_DK)                     # fur cuff
        if y == 9: return n(GOLD if x % 2 else GOLD_DK)
        if face == 'front' and y == 5 and x in (1, 2): return n(GOLD_DK)          # stitching
        return n(GREEN, k=k) if (x + y) % 5 else n(GREEN_DK, k=k)
    return f


for k in SIDES:
    paint(mp, arm[k], sleeve(k))
paint(mp, arm['top'], lambda x, y, w, h: n(GOLD if (x + y) % 2 else GOLD_DK))
paint(mp, arm['bottom'], lambda x, y, w, h: n(FUR_DK))

# ---------------------------------------------------------------- boots (curl-toed, with bells)
leg = box_faces(0, 16, 4, 12, 4)


def boot(face):
    def f(x, y, w, h):
        if y < 6: return None
        if y == 6: return n(FUR if x % 2 else FUR_DK)                             # fur cuff
        if y == 7:
            if face == 'front' and x in (1, 2): return n(GOLD_LT if x == 1 else GOLD)   # bell
            return n(FUR_DK)
        if y == 11: return n(SOLE)
        if face == 'front':
            if y == 10: return n(RED if x in (1, 2) else BROWN_DK)                # red curled toe cap
            if y in (8, 9) and x in (1, 2): return n(GOLD_DK if (x + y) % 2 else BROWN_LT)   # laces
        k = lit(y - 8, 3, 1.05, 0.9)
        return n(GREEN_DK if y == 8 else BROWN, k=k) if (x + y) % 4 else n(BROWN_DK, k=k)
    return f


for k in SIDES:
    paint(mp, leg[k], boot(k))
paint(mp, leg['bottom'], lambda x, y, w, h: n(SOLE))
main.save(os.path.join(ROOT, 'textures/entity/equipment/humanoid/elf.png'))

# ---------------------------------------------------------------- leggings: candy stripes and green breeches
legs = Image.new('RGBA', (64, 32), (0, 0, 0, 0)); lp = legs.load()
face_shift = {'right': 0, 'front': 4, 'left': 8, 'back': 12}


def stockings(face):
    def f(x, y, w, h):
        k = lit(y, h, 1.06, 0.88)
        if y <= 4: return n(GREEN_DK if (x + y) % 3 == 0 else GREEN, k=k)          # breeches
        if y == 5: return n(GOLD if x % 2 else GOLD_DK)                            # gold garter
        s = (x + face_shift[face] + y) % 4
        if s < 2: return n(RED_LT if s == 0 else RED, k=k)
        return n(FUR if s == 2 else FUR_DK, k=k)
    return f


for k in SIDES:
    paint(lp, leg[k], stockings(k))
paint(lp, leg['top'], lambda x, y, w, h: n(GREEN))


def waist(face):
    def f(x, y, w, h):
        if y < 8: return None
        if y == 8: return n(BROWN_DK) if not (face == 'front' and x in (3, 4)) else n(GOLD)   # waistband + buckle
        return n(GREEN_DK if (x + y) % 3 == 0 else GREEN, k=lit(y - 8, 4))
    return f


for k in SIDES:
    paint(lp, body[k], waist(k))
paint(lp, body['bottom'], lambda x, y, w, h: n(GREEN_DK))
legs.save(os.path.join(ROOT, 'textures/entity/equipment/humanoid_leggings/elf.png'))

# ---------------------------------------------------------------- item icons


def outline(im):
    """A dark outline round every painted pixel, like vanilla items."""
    p = im.load(); w, h = im.size
    edge = [(x, y) for y in range(h) for x in range(w) if p[x, y][3] == 0 and any(
        0 <= x + dx < w and 0 <= y + dy < h and p[x + dx, y + dy][3] and p[x + dx, y + dy][:3] != OUT
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))]
    for x, y in edge:
        p[x, y] = OUT + (255,)
    return im


def icon(rows, palette, name, line=True):
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); p = im.load()
    for y, row in enumerate(rows):
        assert len(row) == 16, (name, y, len(row))
        for x, ch in enumerate(row):
            if ch != '.':
                p[x, y] = palette[ch]
    if line: outline(im)
    return im


C = lambda c: c + (255,)
PAL = {'g': C(GREEN), 'G': C(GREEN_DK), 'l': C(GREEN_LT), 'd': C(GREEN_DD), 'r': C(RED), 'R': C(RED_DK), 'p': C(RED_LT),
       'w': C(FUR), 'W': C(FUR_DK), 'v': C(FUR_DD), 'y': C(GOLD), 'Y': C(GOLD_DK), 'L': C(GOLD_LT), 'b': C(BROWN),
       'B': C(BROWN_DK), 'n': C(BROWN_LT), 's': C(SOLE), 'h': C(HOLLY), 'e': C(BERRY), 'o': C(OUT)}
icons = {
    'elf_hat': [
        "................",
        "............LY..",
        "...........yYY..",
        "..........gG....",
        ".........lgG....",
        "........lggG....",
        ".......lgggG....",
        "......lggggGG...",
        ".....lgggdggG...",
        "....lggggdgggG..",
        "...yLyYyLyYyLy..",
        "..wwWwwhewWwwWw.",
        "..wWwwWwhwwWwWv.",
        "...vvvvvvvvvvv..",
        "................",
        "................"],
    'elf_tunic': [
        "................",
        "..WwW.....WwWw..",
        ".yWwwwWywwwwWWy.",
        ".ylgggwLwggggGy.",
        ".lggggglYgggggG.",
        ".lgg.ggLYggg.gG.",
        ".WwW.ggLYggg.Ww.",
        ".wWw.BByyBBB.wW.",
        ".....ggLYggG....",
        ".....yYyYyYy....",
        ".....rprrprR....",
        ".....r.Rr.rR....",
        "................",
        "................",
        "................",
        "................"],
    'elf_leggings': [
        "................",
        "...BBBByyBBBB...",
        "...lgggLYgggG...",
        "...lggg..gggG...",
        "...yYyY..yYyY...",
        "...prwW..prwW...",
        "...rwWp..rwWp...",
        "...wWpr..wWpr...",
        "...Wprw..Wprw...",
        "...prwW..prwW...",
        "...rwWp..rwWp...",
        "...wWpr..wWpr...",
        "................",
        "................",
        "................",
        "................"],
    'elf_boots': [
        "................",
        "................",
        "................",
        "..wWwW...wWwW...",
        "..WLyW...WLyW...",
        "..GbbG...GbbG...",
        "..bnYb...bnYb...",
        "..bYnb...bYnb...",
        "..bbbbb..bbbbb..",
        "..bbbbbbrbbbbbb.",
        "..BbbbbBr.BbbbBr",
        "..ssssss..ssssss",
        "................",
        "................",
        "................",
        "................"],
}
ims = {k: icon(v, PAL, k) for k, v in icons.items()}

# The sword: a peppermint-striped blade that curls into a cane hook at the tip, a gold
# crossguard with holly, a green-wrapped grip and a berry-red pommel.
sw = icon([
    "...........wrw..",
    "..........r...r.",
    "..........w...w.",
    ".........rw...R.",
    "........wr......",
    ".......rw.......",
    "......wr........",
    "hh...rw.........",
    "eY..wr..........",
    "..yrw...........",
    "...L............",
    "..g.y...........",
    ".G...Yh.........",
    "e....eh.........",
    "................",
    "................"], PAL, 'candy_cane_sword')
ims['candy_cane_sword'] = sw
for k, im in ims.items():
    im.save(os.path.join(ROOT, 'textures/item', k + '.png'))
    with open(os.path.join(ROOT, 'models/item', k + '.json'), 'w') as f:
        json.dump({'parent': 'minecraft:item/handheld' if k == 'candy_cane_sword' else 'minecraft:item/generated',
                   'textures': {'layer0': 'mythica:item/' + k}}, f, indent=2)
    with open(os.path.join(ROOT, 'items', k + '.json'), 'w') as f:
        json.dump({'model': {'type': 'minecraft:model', 'model': 'mythica:item/' + k}}, f, indent=2)
with open(os.path.join(ROOT, 'equipment', 'elf.json'), 'w') as f:
    json.dump({'layers': {'humanoid': [{'texture': 'mythica:elf'}], 'humanoid_leggings': [{'texture': 'mythica:elf'}]}}, f, indent=2)

sheet = Image.new('RGBA', (512 + 5 * 80, 256), (40, 44, 60, 255))
sheet.alpha_composite(main.resize((512, 256), Image.NEAREST), (0, 0))
for i, k in enumerate(ims):
    sheet.alpha_composite(ims[k].resize((64, 64), Image.NEAREST), (520 + i * 80, 20))
sheet.alpha_composite(legs.resize((256, 128), Image.NEAREST).crop((0, 64, 256, 128)), (520, 120))
sheet.save(os.path.join(HERE, 'gear_sheet.png'))
print('gear written')
