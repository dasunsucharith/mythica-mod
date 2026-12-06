"""
Juniper - the sleigh reindeer. Built from the reference sheet (art/reindeer/reference.webp):
chestnut-brown back fading to tan, a thick cream ruff on the neck and chest, big brown eyes
with dark lashes, a cream muzzle with a beige nose, branching antlers tipped with glowing gold
frost crystals, holly with red berries at the base of her left antler, white socks and dark
split hooves, a fluffy white tail, a red-and-gold harness with a row of gold sleigh bells, a
gold star on each shoulder, snapped reins hanging from the collar, and a green saddle blanket
with a white snowflake and gold tassels.

    python art/reindeer/build_reindeer.py
    python tools/bbmodel_to_geckolib.py art/reindeer/reindeer.bbmodel reindeer
    "<blender.exe>" -b --python art/lib/preview.py -- art/reindeer/reindeer.bbmodel D:/Blender/reindeer

Writes reindeer.png and reindeer_glowmask.png (antler crystals glow). A bandage on her front
right leg is its own bone so the renderer can show it only while she is hurt.
"""
import math, os, sys
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(HERE), 'lib'))
from cubegen import Model, clamp, mix, mul  # noqa: E402

M = Model('reindeer', size=128, seed=1224)
bone, box = M.bone, M.box

# ============================================================================ RIG
LEG = 12            # top of the legs (body bottom is at 11)
BODY_Y1, BODY_Y2 = 11, 21
HY = 26             # bottom of the head
HT = HY + 8         # top of the head
HZ1, HZ2 = -12, -5  # head front/back
FZ, BZ = -6.5, 8.5  # front/back leg centres
bone('root', None, (0, 0, 9.5))                 # pivots at the back hooves so she can rear up
bone('body', 'root', (0, 16, 0))
bone('neck', 'body', (0, 21, -8))
bone('head', 'neck', (0, HY + 1, -8.5))
bone('eyelids', 'head', (0, HY + 5, HZ1))
bone('mouth', 'head', (0, HY + 1, HZ1 - 3))
bone('ear_right', 'head', (4, HY + 6.25, -8))    # +X is her right (model faces -Z)
bone('ear_left', 'head', (-4, HY + 6.25, -8))
bone('tail', 'body', (0, 20, 11))
bone('bells', 'body', (0, 15, -11.5))
bone('reins', 'body', (0, 15.5, -9))
for side, sx in (('right', 1), ('left', -1)):
    bone(f'leg_front_{side}', 'body', (3 * sx, LEG, FZ))
    bone(f'leg_back_{side}', 'body', (3 * sx, LEG, BZ))
bone('bandage', 'leg_front_right', (3, 6, FZ))

# ---- body, belly, ruff
box('body', (-5, BODY_Y1, -9), (5, BODY_Y2, 11), 'body')
box('body', (-5.4, 13, -10.6), (5.4, 20.5, -6.5), 'ruff')
box('neck', (-3, 19, -10.5), (3, 28, -5.5), 'neck')
box('neck', (-3.75, 18, -11), (3.75, 23.5, -5.25), 'ruff_neck')

# ---- harness: collar swoop, bells, girth band, side straps, blanket, tassels
box('body', (-5.75, 13.75, -11.1), (5.75, 16.25, -6.25), 'collar')
for k, x in enumerate((-4, -2, 0, 2, 4)):
    dy = -0.35 * (2 - abs(k - 2))
    box('bells', (x - 0.8, 12.2 + dy, -11.9), (x + 0.8, 13.8 + dy, -10.3), 'bell')
box('body', (-5.3, 10.7, -3.25), (5.3, 21.3, -1.75), 'girth')
for sx in (1, -1):
    x1, x2 = sorted((5 * sx, 5.35 * sx))
    box('body', (x1, 16.5, -7), (x2, 17.75, -3.25), 'strap')
box('body', (-5.6, 14.5, -0.75), (5.6, 21.4, 6.75), 'blanket')
for sx in (1, -1):
    for z in (0.0, 3.0, 6.0):
        x1, x2 = sorted((5.25 * sx, 6.0 * sx))
        box('body', (x1, 13, z - 0.4), (x2, 14.5, z + 0.4), 'tassel')

# ---- snapped reins hanging from both sides of the collar
for sx in (1, -1):
    x1, x2 = sorted((5.75 * sx, 6.2 * sx))
    box('reins', (x1, 7.5, -10), (x2, 15.5, -9.1), 'rein', rot=('x', 8), origin=[6 * sx, 15.5, -9.5])
    box('reins', (x1, 9, -8.9), (x2, 15.5, -8), 'rein', rot=('x', 14), origin=[6 * sx, 15.5, -8.5])

# ---- tail
box('tail', (-1.75, 17, 11), (1.75, 21, 13.5), 'tail')

# ---- head: skull, muzzle, ears, hidden eyelids and open mouth
box('head', (-4, HY, HZ1), (4, HT, HZ2), 'head')
box('head', (-2.5, HY, HZ1 - 3), (2.5, HY + 3, HZ1), 'muzzle')
box('eyelids', (0.75, HY + 3, HZ1 + 0.05), (3.25, HY + 7.1, HZ1 + 0.3), 'lid')
box('eyelids', (-3.25, HY + 3, HZ1 + 0.05), (-0.75, HY + 7.1, HZ1 + 0.3), 'lid')
box('mouth', (-1.5, HY + 0.25, HZ1 - 2.95), (1.5, HY + 1.5, HZ1 - 2.7), 'mouth')
for side, sx in (('right', 1), ('left', -1)):
    x1, x2 = sorted((4 * sx, 7.5 * sx))
    box(f'ear_{side}', (x1, HY + 5.5, -8.75), (x2, HY + 7.25, -7.25), 'ear',
        rot=('z', 18 * sx), origin=[4 * sx, HY + 6.25, -8])

# ---- antlers: stepped branches, each tine capped with a glowing gold crystal
AZ = (-8.75, -7.25)
ANT_TILT = 15
TIPS = []
for sx in (1, -1):
    def seg(x1, y1, x2, y2, z=AZ):
        a, b = sorted((x1 * sx, x2 * sx))
        box('head', (a, y1, z[0]), (b, y2, z[1]), 'antler', rot=('x', ANT_TILT), origin=[0, HT, -8])
    seg(1.25, HT, 2.75, HT + 4)            # base
    seg(2.75, HT + 2.5, 6, HT + 4)         # out
    seg(4.5, HT + 4, 6, HT + 7.5)          # up
    seg(6, HT + 6, 11, HT + 7.5)           # out
    seg(9.5, HT + 7.5, 11, HT + 10.5)      # outer tine
    seg(2.75, HT + 4, 4, HT + 8.5)         # inner tine
    seg(6.5, HT + 7.5, 8, HT + 11.5)       # middle tine
    seg(1.25, HT + 2, 2.75, HT + 3.25, z=(-11, -8.75))   # brow tine, forwards...
    seg(1.25, HT + 3.25, 2.75, HT + 5.5, z=(-11, -9.75))  # ...then up
    TIPS += [(3.375 * sx, HT + 8.5, -8), (7.25 * sx, HT + 11.5, -8), (10.25 * sx, HT + 10.5, -8),
             (2.0 * sx, HT + 5.5, -10.375)]
for x, y, z in TIPS:
    box('head', (x - 0.9, y - 0.25, z - 0.9), (x + 0.9, y + 2.4, z + 0.9), 'crystal', rot=('x', ANT_TILT), origin=[0, HT, -8])

# ---- holly sprig at the base of her left antler
box('head', (-4.6, HT - 0.25, -10.2), (-1.4, HT + 0.4, -8.4), 'leaf', rot=('y', 25), origin=[-3, HT, -9.3])
box('head', (-4.2, HT - 0.1, -9.3), (-1.2, HT + 0.55, -7.2), 'leaf', rot=('y', -30), origin=[-2.7, HT, -8.2])
for x, y, z in ((-3.4, HT + 0.4, -10.1), (-2.4, HT + 0.5, -10.4), (-2.9, HT + 1.2, -9.7)):
    box('head', (x - 0.5, y, z - 0.5), (x + 0.5, y + 1, z + 0.5), 'berry')

# ---- legs: tan with white socks and dark split hooves; thicker haunches at the back
for side, sx in (('right', 1), ('left', -1)):
    for end, cz in (('front', FZ), ('back', BZ)):
        bn = f'leg_{end}_{side}'
        x1, x2 = sorted((1.5 * sx, 4.5 * sx))
        box(bn, (x1, 1.5, cz - 1.5), (x2, LEG + 0.5, cz + 1.5), 'leg')
        x1, x2 = sorted((1.35 * sx, 4.65 * sx))
        box(bn, (x1, 0, cz - 1.65), (x2, 1.5, cz + 1.65), 'hoof')
        if end == 'back':
            x1, x2 = sorted((1.0 * sx, 5.0 * sx))
            box(bn, (x1, 8, cz - 2), (x2, LEG + 1.5, cz + 2), 'haunch')
x1, x2 = 1.2, 4.8
box('bandage', (x1, 4.5, FZ - 1.8), (x2, 7.5, FZ + 1.8), 'bandage')


# ============================================================================ TEXTURE
BROWN = (150, 92, 62); BROWN_DK = (122, 72, 48); BROWN_LT = (170, 110, 76)
TAN = (206, 160, 114); TAN_LT = (224, 184, 138); TAN_DK = (184, 138, 96)
CREAM = (242, 232, 214); CREAM_SH = (220, 204, 182); CREAM_LT = (252, 248, 238)
NOSE = (214, 164, 128); MUZZLE_SH = (226, 212, 190)
HOOF = (70, 48, 40); HOOF_LT = (96, 68, 56)
SOCK = (246, 244, 238)
ANTLER = (176, 134, 84); ANTLER_DK = (142, 104, 62); ANTLER_LT = (198, 158, 104)
CRYSTAL = (255, 226, 132); CRYSTAL_LT = (255, 250, 214); CRYSTAL_DK = (240, 186, 76)
RED = (164, 34, 42); RED_DK = (118, 22, 30); RED_LT = (196, 56, 60)
GOLD = (232, 182, 52); GOLD_LT = (255, 224, 116); GOLD_DK = (176, 128, 30)
GREEN = (44, 112, 58); GREEN_DK = (30, 84, 44); GREEN_LT = (70, 140, 80)
WHITE = (248, 248, 244)
EYE = (96, 54, 26); EYE_DK = (46, 26, 14); LASH = (26, 18, 14)
MOUTH_IN = (110, 30, 36); TONGUE = (230, 120, 130)
EAR_IN = (246, 214, 196)
LEAF = (36, 112, 48); LEAF_DK = (24, 80, 34); BERRY = (186, 18, 30); BERRY_LT = (236, 70, 70)
CLEAR = None
rng = M.rng
GLOW = set()


def noise(c, a=0.06):
    return None if c is None else mul(c, 1 - a / 2 + a * rng.random())


def fur(base, dk, lt, a=0.05):
    r = rng.random()
    return noise(lt if r < 0.08 else dk if r < 0.2 else base, a)


def front_dist(e, face, i, w):
    """Distance in pixels from the front (-Z) edge of a side face."""
    return (w - 1 - i) if face == 'east' else i


STAR = {(2, 0), (2, 1), (0, 2), (1, 2), (2, 2), (3, 2), (4, 2), (2, 3), (2, 4), (1, 1), (3, 1), (1, 3), (3, 3)}
STAR_CORE = {(2, 1), (1, 2), (2, 2), (3, 2), (2, 3)}
FLAKE = {(i, j) for j, row in enumerate(("#.#.#", ".###.", "##.##", ".###.", "#.#.#")) for i, ch in enumerate(row) if ch == '#'}


def paint(px, e, face, rect):
    u1, v1, u2, v2 = rect
    w, h = u2 - u1, v2 - v1
    m = e['mat']

    def put(i, j, c, glow=False):
        if c is None:
            px[u1 + i, v1 + j] = (0, 0, 0, 0)
            return
        px[u1 + i, v1 + j] = clamp(c[:3]) + ((c[3] if len(c) == 4 else 255),)
        if glow:
            GLOW.add((u1 + i, v1 + j))

    for j in range(h):
        for i in range(w):
            c, g = (255, 0, 255), False
            if m == 'body':
                c = body_px(e, face, i, j, w, h)
            elif m == 'neck':
                c = fur(BROWN, BROWN_DK, BROWN_LT) if face != 'north' else noise(CREAM, 0.04)
            elif m in ('ruff', 'ruff_neck'):
                c = ruff_px(face, i, j, w, h)
            elif m == 'head':
                c = head_px(face, i, j, w, h)
            elif m == 'muzzle':
                c = muzzle_px(face, i, j, w, h)
            elif m == 'lid':
                c = LASH if j == h - 1 else TAN_LT if j >= h - 2 else BROWN_LT
            elif m == 'mouth':
                c = TONGUE if j == h - 1 and 0 < i < w - 1 else MOUTH_IN
            elif m == 'ear':
                inner = face == 'north' and 0 < j < h - 1 and 0 < i < w - 1
                c = EAR_IN if inner else fur(BROWN, BROWN_DK, BROWN_LT)
            elif m == 'antler':
                c = ANTLER_LT if (face == 'up' or rng.random() < 0.15) else ANTLER_DK if rng.random() < 0.25 else ANTLER
            elif m == 'crystal':
                c = CRYSTAL_LT if j == 0 or rng.random() < 0.25 else CRYSTAL if rng.random() < 0.7 else CRYSTAL_DK
                g = True
            elif m == 'leaf':
                c = LEAF if (i + j) % 3 else LEAF_DK
                if face in ('north', 'south', 'east', 'west'):
                    c = LEAF_DK
            elif m == 'berry':
                c = BERRY_LT if (face == 'north' and i == 0 and j == 0) else BERRY
            elif m == 'tail':
                c = noise(WHITE if rng.random() > 0.2 else CREAM, 0.04)
            elif m == 'leg':
                c = SOCK if j >= h - 2 else (TAN_DK if face == 'south' and rng.random() < 0.3 else fur(TAN, TAN_DK, TAN_LT, 0.04))
                if face in ('up', 'down'):
                    c = TAN
            elif m == 'haunch':
                c = fur(BROWN, BROWN_DK, BROWN_LT) if j < h - 2 or face == 'up' else mix(BROWN, TAN, 0.5)
            elif m == 'hoof':
                split = face in ('north', 'south') and i == w // 2
                c = (20, 14, 12) if split else (HOOF_LT if j == 0 else HOOF)
            elif m == 'bandage':
                c = WHITE if (j + (i // 2)) % 3 else (222, 222, 214)
                if face == 'north' and j == 1 and i in (1, 2, 3):
                    c = RED_LT
                if face == 'north' and i == 2 and j in (0, 2):
                    c = RED_LT
            elif m == 'collar':
                c = GOLD if j in (0, h - 1) else (RED if i % 4 else RED_DK)
            elif m == 'strap':
                c = RED if j else GOLD
            elif m == 'girth':
                c = girth_px(face, i, j, w, h)
            elif m == 'bell':
                c = bell_px(face, i, j, w, h)
            elif m == 'blanket':
                c = blanket_px(face, i, j, w, h)
            elif m == 'tassel':
                c = GOLD_LT if j == 0 else GOLD if (i + j) % 2 else GOLD_DK
            elif m == 'rein':
                c = rein_px(face, i, j, w, h)
            put(i, j, c, g)


def body_px(e, face, i, j, w, h):
    if face == 'down':
        return noise(TAN, 0.04)
    if face == 'up':
        return fur(BROWN, BROWN_DK, BROWN_LT)
    if face in ('east', 'west'):
        fd = front_dist(e, face, i, w)
        if 3 <= fd <= 7 and 3 <= j <= 7:          # gold star on the shoulder
            p = (fd - 3, j - 3)
            if p in STAR_CORE:
                return GOLD_LT
            if p in STAR and p not in ((1, 1), (3, 1), (1, 3), (3, 3)):
                return GOLD
    if j >= h - 3:
        return noise(TAN if j >= h - 2 else mix(BROWN, TAN, 0.5), 0.04)
    return fur(BROWN, BROWN_DK, BROWN_LT)


def ruff_px(face, i, j, w, h):
    if face == 'down':
        return CREAM_SH
    # scalloped fluffy fur: soft V rows, ragged bottom edge
    if face != 'up' and j == h - 1 and i % 2:
        return CLEAR
    if face != 'up' and (j + abs((i % 4) - 2)) % 3 == 0:
        return noise(CREAM_SH, 0.04)
    return noise(CREAM_LT if rng.random() < 0.2 else CREAM, 0.03)


def head_px(face, i, j, w, h):
    """Head 8 wide x 8 tall x 7 deep. North face: column 0 is her right (+X)."""
    if face == 'up':
        return fur(BROWN, BROWN_DK, BROWN_LT)
    if face == 'down':
        return noise(TAN, 0.04)
    if face == 'south':
        return fur(BROWN, BROWN_DK, BROWN_LT)
    if face in ('east', 'west'):
        fd = front_dist(None, face, i, w)
        if j >= 4 and fd <= 3:
            return noise(TAN_LT, 0.04)                      # light cheeks
        if j >= 5:
            return noise(TAN, 0.04)
        return fur(BROWN, BROWN_DK, BROWN_LT)
    # north (the face)
    if (i, j) in ((0, 0), (7, 0)):
        return LASH                                         # lashes flick up and out
    if 1 <= j <= 4 and i in (1, 2, 5, 6):
        outer = i in (1, 6)
        if j == 1:
            return LASH                                     # lid line
        if j == 2:
            return EYE_DK if outer else WHITE               # sparkle
        if j == 3:
            return EYE_DK
        return EYE
    if j == 0:
        return fur(BROWN, BROWN_DK, BROWN_LT)
    if j <= 4:
        return noise(BROWN_LT if i in (3, 4) and j <= 2 else TAN_LT, 0.04)
    return noise(TAN_LT, 0.04)


def muzzle_px(face, i, j, w, h):
    """Muzzle 5 wide x 3 tall x 3 deep, cream with a beige nose on the top-front."""
    if face == 'north':
        if j == 0 and 1 <= i <= 3:
            return NOSE
        if j == 2 and i in (1, 3):
            return (190, 150, 128)                          # little smile corners
        if j == 2 and i == 2:
            return (204, 168, 146)
        return noise(CREAM, 0.03)
    if face == 'up':
        return NOSE if j == 0 and 1 <= i <= 3 else noise(CREAM, 0.03) if j < h - 1 else noise(TAN_LT, 0.03)
    if face == 'down':
        return MUZZLE_SH
    return noise(CREAM if j < h - 1 else MUZZLE_SH, 0.03)


def girth_px(face, i, j, w, h):
    if face in ('east', 'west') and h - 5 <= j <= h - 3:
        return GOLD_DK if j == h - 4 and i == w // 2 else GOLD      # buckle
    if face in ('north', 'south'):
        return GOLD if i in (0, w - 1) else RED if (j % 4) else RED_DK
    if face in ('east', 'west'):
        return GOLD if i in (0, w - 1) else RED if (j % 4) else RED_DK
    return RED


def bell_px(face, i, j, w, h):
    if face == 'up':
        return GOLD_DK
    if face == 'north' and j == 1 and i == 0:
        return (90, 62, 20)                                         # slot
    return GOLD_LT if j == 0 and i == 0 else GOLD if (i + j) % 3 else GOLD_DK


def blanket_px(face, i, j, w, h):
    if face == 'down':
        return GREEN_DK
    if face == 'up':
        # gold border, snowflake in the middle
        if i in (0, w - 1) or j in (0, h - 1):
            return GOLD
        fx, fy = i - (w // 2 - 2), j - (h // 2 - 2)
        if (fx, fy) in FLAKE:
            return WHITE
        return GREEN_LT if rng.random() < 0.08 else GREEN
    if j == h - 1:
        return GOLD
    if j == h - 2:
        return GOLD_DK if i % 2 else GOLD
    if face in ('east', 'west'):
        fx, fy = i - (w // 2 - 2), j
        if (fx, fy) in FLAKE:
            return WHITE
    return GREEN_LT if rng.random() < 0.08 else GREEN


def rein_px(face, i, j, w, h):
    if j >= h - 2:                                                  # frayed, snapped end
        if face in ('north', 'south', 'east', 'west'):
            return CLEAR if (i + j) % 2 else TAN_LT
        return TAN_LT
    return RED_LT if i == 0 and face in ('east', 'west') else RED if j % 3 else RED_DK


# ============================================================================ ANIMATIONS
kf, seq, wave, merge, hold, anim = M.kf, M.seq, M.wave, M.merge, M.hold, M.anim
LIDS_SHUT = (0, 0, -0.5)
LEGS = ('leg_front_right', 'leg_front_left', 'leg_back_right', 'leg_back_left')
LIE_Y = -9


def bells(L, amp, freq=2):
    return wave('rotation', L, 'x', amp, freq=freq)


anim('idle', 4.0, 'loop', {
    'body': wave('position', 4.0, 'y', 0.15),
    'neck': wave('rotation', 4.0, 'x', 2, phase=0.5),
    'head': merge(wave('rotation', 4.0, 'y', 6, phase=1.0), wave('rotation', 4.0, 'x', -2, phase=0.3)),
    'tail': seq('rotation', [(0, (0, 0, 0)), (2.6, (0, 0, 0)), (2.75, (-25, 0, 12)), (2.9, (-25, 0, -12)),
                             (3.05, (-20, 0, 10)), (3.25, (0, 0, 0)), (4.0, (0, 0, 0))]),
    'ear_right': seq('rotation', [(0, (0, 0, 0)), (1.2, (0, 0, 0)), (1.3, (0, 0, 18)), (1.45, (0, 0, 0)), (4.0, (0, 0, 0))]),
    'ear_left': seq('rotation', [(0, (0, 0, 0)), (3.3, (0, 0, 0)), (3.4, (0, 0, -18)), (3.55, (0, 0, 0)), (4.0, (0, 0, 0))]),
    'reins': wave('rotation', 4.0, 'x', 3),
})

WL = 1.0
anim('walk', WL, 'loop', {
    'leg_front_right': wave('rotation', WL, 'x', 22),
    'leg_back_left': wave('rotation', WL, 'x', 22),
    'leg_front_left': wave('rotation', WL, 'x', -22),
    'leg_back_right': wave('rotation', WL, 'x', -22),
    'body': wave('position', WL, 'y', 0.4, freq=2),
    'neck': wave('rotation', WL, 'x', 3, freq=2, phase=0.6),
    'head': wave('rotation', WL, 'x', -2, freq=2, phase=0.6),
    'bells': bells(WL, 10),
    'reins': wave('rotation', WL, 'x', 8, freq=2),
    'tail': wave('rotation', WL, 'x', -6, freq=2),
})

GL = 0.55
anim('gallop', GL, 'loop', {
    'leg_front_right': wave('rotation', GL, 'x', 45, phase=0),
    'leg_front_left': wave('rotation', GL, 'x', 45, phase=0.5),
    'leg_back_right': wave('rotation', GL, 'x', 42, phase=math.pi),
    'leg_back_left': wave('rotation', GL, 'x', 42, phase=math.pi + 0.5),
    'body': merge(wave('rotation', GL, 'x', 5, phase=math.pi / 2), wave('position', GL, 'y', 1.2, phase=math.pi / 2)),
    'neck': merge(hold('rotation', GL, (12, 0, 0)), wave('rotation', GL, 'x', -6, phase=math.pi / 2)),
    'head': hold('rotation', GL, (-8, 0, 0)),
    'ear_right': hold('rotation', GL, (25, 0, -10)),
    'ear_left': hold('rotation', GL, (25, 0, 10)),
    'bells': bells(GL, 18, freq=2),
    'reins': merge(hold('rotation', GL, (25, 0, 0)), wave('rotation', GL, 'x', 10, freq=2)),
    'tail': hold('rotation', GL, (-35, 0, 0)),
})

anim('blink', 4.5, 'loop', {
    'eyelids': seq('position', [(0, (0, 0, 0)), (3.9, (0, 0, 0)), (3.95, LIDS_SHUT), (4.1, LIDS_SHUT),
                                (4.2, (0, 0, 0)), (4.5, (0, 0, 0))], interp='linear'),
})
anim('eyes_closed', 1.0, 'loop', {'eyelids': hold('position', 1.0, LIDS_SHUT)})


def lying(L, breathe=True):
    return {
        'root': hold('position', L, (0, LIE_Y, 0)),
        'body': merge(hold('rotation', L, (0, 0, 4)), wave('position', L, 'y', 0.25 if breathe else 0)),
        'leg_front_right': hold('rotation', L, (-82, 0, 0)),      # hurt leg stretched out in front
        'leg_front_left': hold('rotation', L, (90, 0, 0)),        # tucked back under the chest
        'leg_back_right': hold('rotation', L, (-88, 0, -6)),
        'leg_back_left': hold('rotation', L, (-88, 0, 6)),
        'neck': hold('rotation', L, (22, 0, 0)),
        'head': merge(hold('rotation', L, (-14, 0, -8)), wave('rotation', L, 'z', 3, phase=0.4)),
        'ear_right': hold('rotation', L, (0, 0, -30)),
        'ear_left': hold('rotation', L, (0, 0, 30)),
        'tail': hold('rotation', L, (10, 0, 0)),
        'reins': hold('rotation', L, (-60, 0, 0)),
    }


anim('injured', 3.0, 'loop', lying(3.0))

anim('get_up', 1.6, 'once', {
    'root': seq('position', [(0, (0, LIE_Y, 0)), (0.5, (0, LIE_Y + 3, 0)), (1.1, (0, -1, 0)), (1.6, (0, 0, 0))]),
    'body': seq('rotation', [(0, (0, 0, 4)), (0.5, (-14, 0, 0)), (1.1, (4, 0, 0)), (1.6, (0, 0, 0))]),
    'leg_front_right': seq('rotation', [(0, (-82, 0, 0)), (0.5, (-40, 0, 0)), (1.1, (0, 0, 0))]),
    'leg_front_left': seq('rotation', [(0, (90, 0, 0)), (0.5, (-20, 0, 0)), (1.1, (0, 0, 0))]),
    'leg_back_right': seq('rotation', [(0, (-88, 0, -6)), (0.5, (-80, 0, 0)), (1.1, (0, 0, 0))]),
    'leg_back_left': seq('rotation', [(0, (-88, 0, 6)), (0.5, (-80, 0, 0)), (1.1, (0, 0, 0))]),
    'neck': seq('rotation', [(0, (22, 0, 0)), (0.5, (-10, 0, 0)), (1.6, (0, 0, 0))]),
    'head': seq('rotation', [(0, (-14, 0, -8)), (0.5, (5, 0, 0)), (1.6, (0, 0, 0))]),
    'ear_right': seq('rotation', [(0, (0, 0, -30)), (1.0, (0, 0, 0))]),
    'ear_left': seq('rotation', [(0, (0, 0, 30)), (1.0, (0, 0, 0))]),
    'reins': seq('rotation', [(0, (-60, 0, 0)), (1.1, (0, 0, 0))]),
})

anim('happy', 1.3, 'once', {     # mouth open, head toss, a little bounce
    'mouth': seq('position', [(0, (0, 0, 0)), (0.1, (0, 0, -0.5)), (1.1, (0, 0, -0.5)), (1.3, (0, 0, 0))], interp='linear'),
    'eyelids': seq('position', [(0, (0, 0, 0)), (0.15, LIDS_SHUT), (0.9, LIDS_SHUT), (1.0, (0, 0, 0))], interp='linear'),
    'neck': seq('rotation', [(0, (0, 0, 0)), (0.25, (-14, 0, 0)), (0.5, (-4, 0, 0)), (0.75, (-14, 0, 0)), (1.3, (0, 0, 0))]),
    'head': seq('rotation', [(0, (0, 0, 0)), (0.3, (0, 0, 12)), (0.6, (0, 0, -12)), (0.9, (0, 0, 8)), (1.3, (0, 0, 0))]),
    'root': seq('position', [(0, (0, 0, 0)), (0.2, (0, 2, 0)), (0.4, (0, 0, 0)), (0.6, (0, 2, 0)), (0.8, (0, 0, 0))]),
    'bells': seq('rotation', [(0, (0, 0, 0)), (0.2, (20, 0, 0)), (0.4, (-20, 0, 0)), (0.6, (20, 0, 0)), (0.8, (-15, 0, 0)), (1.3, (0, 0, 0))]),
    'tail': seq('rotation', [(0, (0, 0, 0)), (0.2, (-30, 0, 15)), (0.4, (-30, 0, -15)), (0.6, (-30, 0, 15)), (0.9, (0, 0, 0))]),
})

anim('rear', 1.5, 'once', {
    'root': seq('rotation', [(0, (0, 0, 0)), (0.4, (-42, 0, 0)), (1.0, (-42, 0, 0)), (1.4, (0, 0, 0))]),
    'leg_back_right': seq('rotation', [(0, (0, 0, 0)), (0.4, (38, 0, 0)), (1.0, (38, 0, 0)), (1.4, (0, 0, 0))]),
    'leg_back_left': seq('rotation', [(0, (0, 0, 0)), (0.4, (38, 0, 0)), (1.0, (38, 0, 0)), (1.4, (0, 0, 0))]),
    'leg_front_right': seq('rotation', [(0, (0, 0, 0)), (0.4, (-30, 0, 0)), (0.55, (40, 0, 0)), (0.7, (-30, 0, 0)),
                                        (0.85, (40, 0, 0)), (1.0, (-20, 0, 0)), (1.4, (0, 0, 0))]),
    'leg_front_left': seq('rotation', [(0, (0, 0, 0)), (0.4, (40, 0, 0)), (0.55, (-30, 0, 0)), (0.7, (40, 0, 0)),
                                       (0.85, (-30, 0, 0)), (1.0, (-20, 0, 0)), (1.4, (0, 0, 0))]),
    'neck': seq('rotation', [(0, (0, 0, 0)), (0.4, (30, 0, 0)), (1.0, (30, 0, 0)), (1.4, (0, 0, 0))]),
    'head': seq('rotation', [(0, (0, 0, 0)), (0.4, (-10, 0, 0)), (1.0, (-10, 0, 0)), (1.4, (0, 0, 0))]),
    'mouth': seq('position', [(0, (0, 0, 0)), (0.3, (0, 0, -0.5)), (1.1, (0, 0, -0.5)), (1.3, (0, 0, 0))], interp='linear'),
    'bells': seq('rotation', [(0, (0, 0, 0)), (0.4, (40, 0, 0)), (1.0, (40, 0, 0)), (1.4, (0, 0, 0))]),
    'tail': hold('rotation', 1.5, (-30, 0, 0)),
})

anim('airborne', 0.8, 'loop', {   # mid-leap / magic glide: legs tucked, stretched out, tail up
    'body': merge(hold('rotation', 0.8, (-6, 0, 0)), wave('position', 0.8, 'y', 0.4)),
    'leg_front_right': merge(hold('rotation', 0.8, (-55, 0, 0)), wave('rotation', 0.8, 'x', 8)),
    'leg_front_left': merge(hold('rotation', 0.8, (-50, 0, 0)), wave('rotation', 0.8, 'x', 8, phase=0.6)),
    'leg_back_right': merge(hold('rotation', 0.8, (60, 0, 0)), wave('rotation', 0.8, 'x', 6, phase=1.2)),
    'leg_back_left': merge(hold('rotation', 0.8, (55, 0, 0)), wave('rotation', 0.8, 'x', 6, phase=1.8)),
    'neck': hold('rotation', 0.8, (-8, 0, 0)),
    'head': hold('rotation', 0.8, (6, 0, 0)),
    'ear_right': hold('rotation', 0.8, (30, 0, -15)),
    'ear_left': hold('rotation', 0.8, (30, 0, 15)),
    'tail': hold('rotation', 0.8, (-45, 0, 0)),
    'reins': merge(hold('rotation', 0.8, (45, 0, 0)), wave('rotation', 0.8, 'x', 8, freq=2)),
    'bells': hold('rotation', 0.8, (35, 0, 0)),
})

anim('eat', 2.4, 'once', {
    'neck': seq('rotation', [(0, (0, 0, 0)), (0.4, (58, 0, 0)), (2.0, (58, 0, 0)), (2.4, (0, 0, 0))]),
    'head': seq('rotation', [(0, (0, 0, 0)), (0.4, (20, 0, 0)), (2.0, (20, 0, 0)), (2.4, (0, 0, 0))]),
    'mouth': seq('position', [(0, (0, 0, 0)), (0.5, (0, 0, 0)), (0.6, (0, 0, -0.5)), (0.8, (0, 0, 0)), (1.0, (0, 0, -0.5)),
                              (1.2, (0, 0, 0)), (1.4, (0, 0, -0.5)), (1.6, (0, 0, 0)), (2.4, (0, 0, 0))], interp='linear'),
    'tail': seq('rotation', [(0, (0, 0, 0)), (1.0, (0, 0, 0)), (1.15, (-20, 0, 12)), (1.3, (-20, 0, -12)), (1.5, (0, 0, 0))]),
})

anim('nuzzle', 1.4, 'once', {
    'neck': seq('rotation', [(0, (0, 0, 0)), (0.35, (35, 0, 0)), (1.05, (35, 0, 0)), (1.4, (0, 0, 0))]),
    'head': seq('rotation', [(0, (0, 0, 0)), (0.35, (-25, 0, 0)), (0.55, (-25, 0, 14)), (0.75, (-25, 0, -14)),
                             (0.95, (-25, 0, 10)), (1.4, (0, 0, 0))]),
    'eyelids': seq('position', [(0, (0, 0, 0)), (0.3, LIDS_SHUT), (1.1, LIDS_SHUT), (1.2, (0, 0, 0))], interp='linear'),
    'ear_right': hold('rotation', 1.4, (0, 0, -15)),
    'ear_left': hold('rotation', 1.4, (0, 0, 15)),
})

anim('shake', 1.0, 'once', {     # shakes the snow off, bells jangling
    'body': seq('rotation', [(0, (0, 0, 0)), (0.12, (0, 0, 9)), (0.24, (0, 0, -9)), (0.36, (0, 0, 9)), (0.48, (0, 0, -9)),
                             (0.6, (0, 0, 7)), (0.72, (0, 0, -5)), (0.85, (0, 0, 0))]),
    'neck': seq('rotation', [(0, (0, 0, 0)), (0.12, (0, 0, -12)), (0.24, (0, 0, 12)), (0.36, (0, 0, -12)), (0.48, (0, 0, 12)),
                             (0.6, (0, 0, -8)), (0.72, (0, 0, 6)), (0.85, (0, 0, 0))]),
    'ear_right': seq('rotation', [(0, (0, 0, 0)), (0.12, (0, 0, 30)), (0.24, (0, 0, -20)), (0.36, (0, 0, 30)), (0.48, (0, 0, -20)),
                                  (0.7, (0, 0, 0))]),
    'ear_left': seq('rotation', [(0, (0, 0, 0)), (0.12, (0, 0, 20)), (0.24, (0, 0, -30)), (0.36, (0, 0, 20)), (0.48, (0, 0, -30)),
                                 (0.7, (0, 0, 0))]),
    'bells': seq('rotation', [(0, (0, 0, 0)), (0.12, (0, 0, -25)), (0.24, (0, 0, 25)), (0.36, (0, 0, -25)), (0.48, (0, 0, 25)),
                              (0.6, (0, 0, -15)), (0.85, (0, 0, 0))]),
    'tail': seq('rotation', [(0, (0, 0, 0)), (0.12, (0, 0, -25)), (0.24, (0, 0, 25)), (0.36, (0, 0, -25)), (0.48, (0, 0, 25)),
                             (0.7, (0, 0, 0))]),
    'eyelids': seq('position', [(0, LIDS_SHUT), (0.75, LIDS_SHUT), (0.8, (0, 0, 0)), (1.0, (0, 0, 0))], interp='linear'),
})


if __name__ == '__main__':
    img = M.build_texture(paint)
    M.write(HERE, img)
    glow = Image.new('RGBA', img.size, (0, 0, 0, 0))
    src, dst = img.load(), glow.load()
    for p in GLOW:
        dst[p] = src[p]
    glow.save(os.path.join(HERE, 'reindeer_glowmask.png'))
    print('glowmask pixels:', len(GLOW))
