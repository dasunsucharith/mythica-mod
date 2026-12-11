"""Santa's gift at the end of the story: the Starlight armour (gold and white, v1.1.0).
    python art/gear/make_starlight.py

Writes the worn textures (64x32 humanoid layout), item icons, item models, the equipment asset,
and art/gear/starlight_sheet.png to look at.
"""
import json, math, os, random
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, '..', '..', 'src', 'main', 'resources', 'assets', 'mythica')
rng = random.Random(1224)

WHITE = (248, 248, 252); PEARL = (226, 230, 240); SHADE = (196, 202, 218); SHADE_DK = (160, 168, 190)
GOLD = (246, 204, 70); GOLD_LT = (255, 240, 150); GOLD_DK = (196, 144, 36); GOLD_DD = (140, 96, 24)
GEM = (150, 220, 255); GEM_LT = (220, 248, 255); GEM_DK = (80, 150, 220)
OUT = (40, 36, 48)


def n(c, a=0.02, k=1.0):
    f = k * (1 + (rng.random() * 2 - 1) * a)
    return tuple(max(0, min(255, int(v * f))) for v in c[:3]) + (255,)


def lit(y, h, top=1.04, bottom=0.9):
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


def plate(x, y, w, h, k=1.0):
    """Polished white plate: a soft sheen running diagonally."""
    s = (x - y) % 7
    if s == 0: return n(WHITE, k=k * 1.02)
    if s in (3, 4): return n(PEARL, k=k)
    return n(WHITE, k=k * 0.985)


SIDES = ('right', 'front', 'left', 'back')
STAR5 = ["..#..",
         ".###.",
         "#####",
         ".###.",
         "#.#.#"]

main = Image.new('RGBA', (64, 32), (0, 0, 0, 0)); mp = main.load()

# ---------------------------------------------------------------- helm: white, a gold circlet, a star on the brow
head = box_faces(0, 0, 8, 8, 8)


def helm(face):
    def f(x, y, w, h):
        k = lit(y, h, 1.05, 0.9)
        if face == 'front':
            if y >= 4 and 1 <= x <= 6: return None                                # the face shows
            if y == 3: return n(GOLD if x % 2 else GOLD_DK)
            if y >= 4: return n(GOLD_DK if y == 7 else PEARL, k=k)               # cheek guards
            return plate(x, y, w, h, k)
        if y == 3: return n(GOLD if x % 2 else GOLD_DK)                           # the circlet
        if y == 2 and x % 4 == 1: return n(GOLD_LT)                              # rivets
        if face == 'back' and y >= 4 and x in (3, 4): return n(GOLD_DK)           # crest's tail
        return plate(x, y, w, h, k)
    return f


for k in SIDES:
    paint(mp, head[k], helm(k))
fx, fy = head['front'][:2]
for (x, y, c) in ((3, 0, GOLD_LT), (4, 0, GOLD_LT), (2, 1, GOLD), (3, 1, GEM_LT), (4, 1, GEM), (5, 1, GOLD), (3, 2, GOLD_DK), (4, 2, GOLD)):
    mp[fx + x, fy + y] = n(c)


def helm_top(x, y, w, h):
    if x in (3, 4): return n(GOLD if y % 2 else GOLD_LT)                          # a gold crest front to back
    return plate(x, y, w, h)


paint(mp, head['top'], helm_top)
paint(mp, head['bottom'], lambda x, y, w, h: None)

# ---------------------------------------------------------------- breastplate: a gold star over the heart of it
body = box_faces(16, 16, 8, 12, 4)


def chest(face):
    def f(x, y, w, h):
        k = lit(y, h)
        if y == 0: return n(GOLD if x % 2 else GOLD_DK)                           # gorget rim
        if y in (8, 9):                                                           # gold belt, a gem buckle
            if face == 'front' and x in (3, 4): return n(GEM_LT if y == 8 else GEM)
            return n(GOLD_LT if y == 8 else GOLD_DK)
        if y >= 10:                                                               # tassets
            return n(PEARL, k=k) if x % 3 else n(GOLD_DK)
        if face in ('right', 'left') and x in (0, w - 1): return n(GOLD_DK)
        if face == 'front' and (x in (0, 7)): return n(GOLD_DK)                    # gold edging
        return plate(x, y, w, h, k)
    return f


for k in SIDES:
    paint(mp, body[k], chest(k))
bx, by = body['front'][:2]
for r, row in enumerate(STAR5):
    for c, ch in enumerate(row):
        if ch == '#':
            x, y = 1 + c + 1, 2 + r
            mp[bx + x - 1, by + y] = n(GOLD_LT if r < 2 else GOLD)
mp[bx + 3, by + 4] = n(GEM_LT); mp[bx + 4, by + 4] = n(GEM)
paint(mp, body['top'], lambda x, y, w, h: n(GOLD if (x + y) % 2 else GOLD_DK))
paint(mp, body['bottom'], lambda x, y, w, h: n(SHADE))
arm = box_faces(40, 16, 4, 12, 4)


def pauldron(face):
    def f(x, y, w, h):
        k = lit(y, h)
        if y <= 3:                                                                # round gold-rimmed pauldron
            if y == 3: return n(GOLD if x % 2 else GOLD_DK)
            return plate(x, y, w, h, 1.05)
        if y >= 9:                                                                # gold bracer
            if y == 10 and face == 'front' and x in (1, 2): return n(GEM)
            return n(GOLD_LT if y == 9 else GOLD if (x + y) % 2 else GOLD_DK)
        return plate(x, y, w, h, k)
    return f


for k in SIDES:
    paint(mp, arm[k], pauldron(k))
paint(mp, arm['top'], lambda x, y, w, h: plate(x, y, w, h, 1.06))
paint(mp, arm['bottom'], lambda x, y, w, h: n(GOLD_DK))

# ---------------------------------------------------------------- boots: white sabatons, gold toes and cuffs, a little star
leg = box_faces(0, 16, 4, 12, 4)


def boot(face):
    def f(x, y, w, h):
        if y < 6: return None
        if y == 6: return n(GOLD if x % 2 else GOLD_DK)
        if y == 11: return n(GOLD_DD)
        if face == 'front':
            if y == 10: return n(GOLD_LT if x in (1, 2) else GOLD)
            if y == 8 and x in (1, 2): return n(GOLD_LT if x == 1 else GOLD)
            if y in (7, 9) and x in (1, 2): return n(GOLD_DK)
        return plate(x, y, w, h, lit(y - 7, 4))
    return f


for k in SIDES:
    paint(mp, leg[k], boot(k))
paint(mp, leg['bottom'], lambda x, y, w, h: n(GOLD_DD))
main.save(os.path.join(ROOT, 'textures/entity/equipment/humanoid/starlight.png'))

# ---------------------------------------------------------------- leggings: white cuisses, gold stripes, knee stars
legs = Image.new('RGBA', (64, 32), (0, 0, 0, 0)); lp = legs.load()


def cuisse(face):
    def f(x, y, w, h):
        k = lit(y, h, 1.04, 0.9)
        if face in ('right', 'left') and x in (1, 2): return n(GOLD if y % 2 else GOLD_DK)   # gold side stripe
        if face == 'front' and y in (4, 5):                                       # knee plate
            if x in (1, 2): return n(GOLD_LT if y == 4 else GOLD)
            return n(GOLD_DK)
        if y == 0: return n(GOLD_DK)
        return plate(x, y, w, h, k)
    return f


for k in SIDES:
    paint(lp, leg[k], cuisse(k))
paint(lp, leg['top'], lambda x, y, w, h: n(PEARL))


def waist(face):
    def f(x, y, w, h):
        if y < 8: return None
        if y == 8: return n(GOLD_LT) if not (face == 'front' and x in (3, 4)) else n(GEM)
        return plate(x, y - 8, w, 4, lit(y - 8, 4))
    return f


for k in SIDES:
    paint(lp, body[k], waist(k))
paint(lp, body['bottom'], lambda x, y, w, h: n(SHADE))
legs.save(os.path.join(ROOT, 'textures/entity/equipment/humanoid_leggings/starlight.png'))

# ---------------------------------------------------------------- item icons


def outline(im):
    p = im.load(); w, h = im.size
    edge = [(x, y) for y in range(h) for x in range(w) if p[x, y][3] == 0 and any(
        0 <= x + dx < w and 0 <= y + dy < h and p[x + dx, y + dy][3] and p[x + dx, y + dy][:3] != OUT
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))]
    for x, y in edge:
        p[x, y] = OUT + (255,)
    return im


def icon(rows, palette, name):
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); p = im.load()
    for y, row in enumerate(rows):
        assert len(row) == 16, (name, y, len(row))
        for x, ch in enumerate(row):
            if ch != '.':
                p[x, y] = palette[ch]
    return outline(im)


C = lambda c: c + (255,)
PAL = {'w': C(WHITE), 'p': C(PEARL), 's': C(SHADE), 'S': C(SHADE_DK), 'y': C(GOLD), 'Y': C(GOLD_DK), 'L': C(GOLD_LT),
       'D': C(GOLD_DD), 'g': C(GEM), 'G': C(GEM_DK), 'l': C(GEM_LT)}
icons = {
    'starlight_helmet': [
        "................",
        "................",
        ".......LL.......",
        "......yLly......",
        "....wwwYYwww....",
        "...wwwppwwwws...",
        "..wwppwwwwppws..",
        "..yYyYyYyYyYyY..",
        "..ww........ws..",
        "..wp........ps..",
        "..YS........SY..",
        "................",
        "................",
        "................",
        "................",
        "................"],
    'starlight_chestplate': [
        "................",
        "..yYy......yYy..",
        ".wwwwyYyYyYwwws.",
        ".wwpwwwwLwwwwps.",
        ".wpwwwwLLLwwwps.",
        ".sws.wLLgLLwswS.",
        ".YyY.wwLLLwwYyY.",
        ".....wLwwwLwS...",
        ".....wwwwwwws...",
        ".....LLLglLLL...",
        ".....pYpYpYpS...",
        ".....w.Y.Y.ws...",
        "................",
        "................",
        "................",
        "................"],
    'starlight_leggings': [
        "................",
        "...LLLLglLLLL...",
        "...wwwwwwwwwS...",
        "...wyww..wywS...",
        "...wyww..wywS...",
        "...LLws..LLws...",
        "...yYws..yYws...",
        "...wyws..wyws...",
        "...wyws..wyws...",
        "...wyws..wyws...",
        "...wyws..wyws...",
        "...YYYY..YYYY...",
        "................",
        "................",
        "................",
        "................"],
    'starlight_boots': [
        "................",
        "................",
        "................",
        "..yYyY...yYyY...",
        "..wLyw...wLyw...",
        "..wyYw...wyYw...",
        "..wwps...wwps...",
        "..wwps...wwps...",
        "..wwwws..wwwws..",
        "..wwwwwLywwwwwL.",
        "..pwwwwLy.pwwwLy",
        "..DDDDDD..DDDDDD",
        "................",
        "................",
        "................",
        "................"],
}
ims = {k: icon(v, PAL, k) for k, v in icons.items()}
for k, im in ims.items():
    im.save(os.path.join(ROOT, 'textures/item', k + '.png'))
    with open(os.path.join(ROOT, 'models/item', k + '.json'), 'w') as f:
        json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': 'mythica:item/' + k}}, f, indent=2)
    with open(os.path.join(ROOT, 'items', k + '.json'), 'w') as f:
        json.dump({'model': {'type': 'minecraft:model', 'model': 'mythica:item/' + k}}, f, indent=2)
with open(os.path.join(ROOT, 'equipment', 'starlight.json'), 'w') as f:
    json.dump({'layers': {'humanoid': [{'texture': 'mythica:starlight'}], 'humanoid_leggings': [{'texture': 'mythica:starlight'}]}}, f, indent=2)

sheet = Image.new('RGBA', (512 + 4 * 80, 256), (40, 44, 60, 255))
sheet.alpha_composite(main.resize((512, 256), Image.NEAREST), (0, 0))
for i, k in enumerate(ims):
    sheet.alpha_composite(ims[k].resize((64, 64), Image.NEAREST), (520 + i * 80, 20))
sheet.alpha_composite(legs.resize((256, 128), Image.NEAREST).crop((0, 64, 256, 128)), (520, 120))
sheet.save(os.path.join(HERE, 'starlight_sheet.png'))
print('starlight written')
