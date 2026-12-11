"""
Santa Claus (v1.1.0 ending): captured by Krampus, rescued in the fortress, flies home with the
hero and opens the portal back to the Overworld at the celebration.

Jolly and round, about two blocks tall: a red coat with fluffy white trim down the front and
round the hem, a black belt with a big gold buckle over a proper belly, black boots and gloves,
a big white beard with a curly mustache, rosy cheeks and nose, twinkly eyes behind little gold
spectacles, and a floppy red hat whose pompom hangs down behind.

    python art/santa/build_santa.py
    python tools/bbmodel_to_geckolib.py art/santa/santa.bbmodel santa
    "<blender.exe>" -b --python art/lib/preview.py -- D:/.../art/santa/santa.bbmodel D:/Blender/santa
"""
import os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(HERE), 'lib'))
from cubegen import Model, clamp, mix, mul  # noqa: E402

M = Model('santa', size=128, seed=1224)
bone, box = M.bone, M.box
seq, wave, merge, hold, anim = M.seq, M.wave, M.merge, M.hold, M.anim

# ============================================================================ RIG
# model faces -Z; +X is his right
HIP = 10
NECK = 22
SHOULDER = 21
bone('root', None, (0, 0, 0))
bone('body', 'root', (0, HIP, 0))
bone('belly', 'body', (0, 15, -4.5))
bone('head', 'body', (0, NECK, 0))
bone('eyelids', 'head', (0, 26.5, -4))
bone('beard', 'head', (0, 24, -4.2))
bone('mustache', 'head', (0, 25.2, -4.6))
bone('hat', 'head', (0, 31, 0))
bone('hat_tip', 'hat', (1.5, 35.5, 0))
bone('arm_right', 'body', (5.8, SHOULDER, 0))
bone('arm_left', 'body', (-5.8, SHOULDER, 0))
bone('leg_right', 'root', (2.6, HIP, 0))
bone('leg_left', 'root', (-2.6, HIP, 0))

# ---- body: broad and round, the belly well out in front, white trim down the middle and round the hem
box('body', (-5.5, 10, -4.5), (5.5, 22, 4.5), 'coat')
box('belly', (-5, 10.6, -7.2), (5, 20, -4.5), 'coat')
box('belly', (-1.2, 10.4, -7.5), (1.2, 20.2, -7.1), 'fur')                 # front trim over the belly
box('body', (-1.2, 19.6, -4.8), (1.2, 22, -4.4), 'fur')                    # ...up to the collar
box('body', (-6.1, 9, -7.6), (6.1, 11.2, 5.1), 'fur')                      # the hem
box('belly', (-5.9, 13.8, -7.6), (5.9, 15.9, 4.9), 'belt')                 # the belt, round belly and back
box('belly', (-1.9, 13.3, -8.1), (1.9, 16.4, -7.5), 'buckle')
box('body', (-5.9, 21, -4.9), (5.9, 22.6, 4.9), 'fur')                     # fur collar

# ---- head: rosy face, white hair at the sides and back
box('head', (-4, 22, -4), (4, 30, 4), 'face')
box('head', (-4.3, 22.5, -2.5), (4.3, 29, 4.3), 'hair')
box('head', (-0.9, 24.6, -5.2), (0.9, 26.2, -4), 'nose')
box('mustache', (-3.6, 23.8, -5.1), (3.6, 25.2, -4.3), 'mustache')
box('beard', (-4.4, 17.4, -5.0), (4.4, 24.8, -3.6), 'beard')               # big and full, over the collar
box('beard', (-3.2, 15.8, -4.8), (3.2, 17.6, -3.8), 'beard')               # ...tapering at the bottom

# ---- the hat: a white fur brim, a red cone that flops over to his right, the pompom by his ear
box('hat', (-4.7, 29.4, -4.7), (4.7, 31.2, 4.7), 'fur')
box('hat', (-4, 31, -4), (4, 33.5, 4), 'hat')
box('hat', (-3, 33.3, -3), (3, 35.8, 3), 'hat')
box('hat_tip', (0, 34.6, -1.8), (5.0, 37.0, 1.8), 'hat', rot=('z', -30), origin=[1.5, 35.5, 0])
box('hat_tip', (4.6, 29.6, -1.2), (6.6, 34.8, 1.2), 'hat', rot=('z', -10), origin=[5.6, 34.5, 0])
box('hat_tip', (4.6, 26.4, -1.8), (8.2, 29.9, 1.8), 'pompom')

# ---- arms: red sleeves, white cuffs, black gloves
for side, sx in (('right', 1), ('left', -1)):
    x1, x2 = sorted((5.4 * sx, 9.0 * sx))
    box(f'arm_{side}', (x1, 13.6, -1.9), (x2, 22, 1.9), 'coat')
    x1, x2 = sorted((5.2 * sx, 9.2 * sx))
    box(f'arm_{side}', (x1, 12.2, -2.2), (x2, 14, 2.2), 'fur')
    x1, x2 = sorted((5.6 * sx, 8.8 * sx))
    box(f'arm_{side}', (x1, 9.4, -1.7), (x2, 12.4, 1.7), 'glove')

# ---- legs: short and sturdy, red trousers into black boots with a fur top
for side, sx in (('right', 1), ('left', -1)):
    x1, x2 = sorted((0.3 * sx, 4.9 * sx))
    box(f'leg_{side}', (x1, 4, -2.3), (x2, 10, 2.3), 'coat')
    x1, x2 = sorted((0.1 * sx, 5.1 * sx))
    box(f'leg_{side}', (x1, 0, -3.4), (x2, 4.5, 2.5), 'boot')
    box(f'leg_{side}', (x1, 4.3, -2.6), (x2, 5.4, 2.6), 'fur')


# ============================================================================ TEXTURE
RED = (186, 26, 34); RED_DK = (140, 16, 26); RED_LT = (214, 52, 56)
WHITE = (246, 246, 242); WHITE_DK = (214, 216, 220); WHITE_SH = (190, 194, 204)
SKIN = (240, 196, 170); SKIN_DK = (222, 170, 146); ROSY = (232, 128, 120); NOSE = (226, 112, 108)
BLACK = (32, 28, 30); BLACK_LT = (66, 60, 62)
GOLD = (236, 190, 70); GOLD_DK = (176, 128, 40); GOLD_LT = (255, 234, 150)
EYE = (40, 70, 130); EYE_LT = (255, 255, 255)
rng = M.rng
GLOW = set()


def red_px():
    r = rng.random()
    return RED_LT if r < 0.08 else RED_DK if r < 0.22 else mul(RED, 0.96 + 0.08 * rng.random())


def white_px():
    r = rng.random()
    return WHITE_DK if r < 0.25 else WHITE_SH if r < 0.32 else WHITE


def face_px(face, i, j, w, h):
    """Face on the north side (8x8): brows, twinkly blue eyes, rosy cheeks."""
    if face != 'north':
        return SKIN if rng.random() < 0.85 else SKIN_DK
    if j == 3 and i in (2, 5):
        return EYE                                 # twinkly blue eyes
    if j == 3 and i in (1, 6):
        return SKIN
    if j == 2 and i in (1, 2, 5, 6):
        return WHITE                               # bushy white brows
    if j == 4 and i in (1, 6):
        return ROSY                                # rosy cheeks
    if j == 4 and i in (2, 5):
        return mix(SKIN, ROSY, 0.5)
    return SKIN if rng.random() < 0.9 else SKIN_DK


def paint(px, e, face, rect):
    u1, v1, u2, v2 = rect
    w, h = u2 - u1, v2 - v1
    m = e['mat']

    def put(i, j, c):
        if c is None:
            px[u1 + i, v1 + j] = (0, 0, 0, 0)
            return
        px[u1 + i, v1 + j] = clamp(c[:3]) + ((c[3] if len(c) == 4 else 255),)

    for j in range(h):
        for i in range(w):
            c = (255, 0, 255)
            if m == 'coat':
                c = red_px()
                if face == 'down':
                    c = RED_DK
            elif m == 'fur':
                c = white_px()
                if face in ('north', 'south', 'east', 'west') and j == h - 1 and i % 2 == 1:
                    c = WHITE_SH
            elif m == 'pompom':
                c = white_px()
            elif m == 'belt':
                c = BLACK if rng.random() < 0.85 else BLACK_LT
                if j == 0:
                    c = BLACK_LT
            elif m == 'buckle':
                edge = i in (0, w - 1) or j in (0, h - 1)
                c = (GOLD_LT if j == 0 else GOLD) if edge else BLACK
                if face == 'north' and i == w // 2 and 0 < j < h - 1:
                    c = GOLD_DK                    # the prong
            elif m == 'face':
                c = face_px(face, i, j, w, h)
            elif m == 'hair':
                c = None if face == 'north' else white_px()
                if face == 'up':
                    c = None
            elif m == 'nose':
                c = NOSE if face != 'up' else ROSY
            elif m == 'specs':
                # two little gold rims: everything else see-through
                if face != 'north':
                    c = None
                else:
                    rim = (j in (0, h - 1) and i not in (0, w // 2 - 1, w // 2, w - 1)) or i in (1, 2, w - 3, w - 2) and j in (0, h - 1)
                    c = GOLD if (j in (0, h - 1) and i not in (w // 2,)) or i in (0, w - 1) else None
                    if i in (w // 2 - 1, w // 2) and j == 0:
                        c = GOLD_DK                # the bridge
            elif m == 'mustache':
                c = white_px()
                if face in ('north', 'south') and j == h - 1 and i in (0, w - 1):
                    c = None                       # curled-up ends
            elif m == 'beard':
                c = white_px()
                if face in ('north', 'east', 'west', 'south') and j == h - 1 and (i + 1) % 3 == 0:
                    c = None                       # a wavy bottom edge
                if face == 'north' and j < 2 and w // 2 - 2 <= i <= w // 2 + 1:
                    c = (170, 60, 60)              # a smiling mouth peeking out under the mustache
                    if j == 0:
                        c = WHITE
            elif m == 'hat':
                c = red_px()
            elif m == 'glove':
                c = BLACK if rng.random() < 0.8 else BLACK_LT
            elif m == 'boot':
                c = BLACK if rng.random() < 0.85 else BLACK_LT
                if face == 'north' and j == 1 and 0 < i < w - 1:
                    c = (110, 104, 108)            # shine on the toe
                if face == 'down':
                    c = (20, 16, 18)
            put(i, j, c)


img = M.build_texture(paint)

# ============================================================================ ANIMATIONS
I = 3.0
anim('idle', I, 'loop', {
    'body': wave('rotation', I, 'z', 1.2),
    'belly': wave('position', I, 'z', -0.25, freq=2),                       # breathing
    'head': wave('rotation', I, 'y', 5, phase=0.4),
    'beard': wave('rotation', I, 'x', 2, freq=2),
    'hat_tip': wave('rotation', I, 'x', 6, freq=2),
    'arm_right': hold('rotation', I, (0, 0, 6)),
    'arm_left': hold('rotation', I, (0, 0, -6)),
})
W = 1.0
anim('walk', W, 'loop', {
    'root': wave('position', W, 'y', 0.5, freq=2),
    'body': wave('rotation', W, 'z', 4),
    'leg_right': wave('rotation', W, 'x', 26),
    'leg_left': wave('rotation', W, 'x', -26),
    'arm_right': wave('rotation', W, 'x', -22),
    'arm_left': wave('rotation', W, 'x', 22),
    'belly': wave('position', W, 'y', 0.3, freq=2),
    'hat_tip': wave('rotation', W, 'x', 12, freq=2),
    'beard': wave('rotation', W, 'x', 4, freq=2),
})
V = 1.6
anim('wave', V, 'once', {
    'arm_right': merge(hold('rotation', V, (0, 0, 150)), wave('rotation', V, 'z', 22, freq=3)),
    'head': hold('rotation', V, (0, 0, -6)),
    'hat_tip': wave('rotation', V, 'z', 10, freq=3),
})
L = 1.6
anim('laugh', L, 'once', {          # hands on the belly: ho, ho, HO!
    'body': merge(hold('rotation', L, (-8, 0, 0)), wave('rotation', L, 'x', 4, freq=6)),
    'belly': wave('position', L, 'y', 0.6, freq=6),
    'head': merge(hold('rotation', L, (-18, 0, 0)), wave('rotation', L, 'x', 6, freq=6)),
    'arm_right': hold('rotation', L, (-35, 0, -28)),
    'arm_left': hold('rotation', L, (-35, 0, 28)),
    'beard': wave('rotation', L, 'x', 8, freq=6),
    'hat_tip': wave('rotation', L, 'x', 14, freq=6),
})
C = 1.4
anim('cheer', C, 'once', {
    'root': seq('position', [(0, (0, 0, 0)), (0.35, (0, 3, 0)), (0.7, (0, 0, 0)), (1.05, (0, 2, 0)), (C, (0, 0, 0))]),
    'arm_right': hold('rotation', C, (0, 0, 160)),
    'arm_left': hold('rotation', C, (0, 0, -160)),
    'head': hold('rotation', C, (-12, 0, 0)),
    'hat_tip': wave('rotation', C, 'x', 18, freq=2),
})
P = 2.0
anim('cast', P, 'loop', {                # both arms out, opening the portal
    'arm_right': merge(hold('rotation', P, (-80, -20, 0)), wave('rotation', P, 'z', 6, freq=2)),
    'arm_left': merge(hold('rotation', P, (-80, 20, 0)), wave('rotation', P, 'z', -6, freq=2)),
    'body': hold('rotation', P, (-4, 0, 0)),
    'head': hold('rotation', P, (-6, 0, 0)),
    'hat_tip': wave('rotation', P, 'x', 8, freq=2),
})
T = 2.4
anim('captive', T, 'loop', {             # sat on the floor, arms tied behind, head down: until you come
    'root': hold('position', T, (0, -7.8, 0)),
    'leg_right': hold('rotation', T, (-86, -12, 0)),
    'leg_left': hold('rotation', T, (-86, 12, 0)),
    'arm_right': hold('rotation', T, (28, 0, 14)),
    'arm_left': hold('rotation', T, (28, 0, -14)),
    'head': merge(hold('rotation', T, (16, 0, 0)), wave('rotation', T, 'y', 8)),
    'body': wave('rotation', T, 'x', 2),
    'hat_tip': hold('rotation', T, (0, 0, -8)),
})
B = 4.0
anim('blink', B, 'loop', {
    'eyelids': seq('position', [(0, (0, 0, 0)), (3.7, (0, 0, 0)), (3.8, (0, -1, 0)), (3.9, (0, 0, 0)), (B, (0, 0, 0))]),
})

M.write(HERE, img)
