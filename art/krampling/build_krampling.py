"""
Krampling: what's left of Krampus once his stolen Star magic turns on him (the Finale's ending).
A knee-high, grumpy little goat-imp: the same dark shaggy fur, now on a round little body;
horns far too big for his head (all he kept); floppy goat ears; a pale muzzle with a scruffy
beard; half-lidded amber eyes with sideways goat pupils, scowling; one tiny gold bell on a red
ribbon; cloven hooves and a stubby tail. Funny, not scary: he stomps, sulks and grumbles.

    python art/krampling/build_krampling.py
    python tools/bbmodel_to_geckolib.py art/krampling/krampling.bbmodel krampling
    "<blender.exe>" -b --python art/lib/preview.py -- D:/.../art/krampling/krampling.bbmodel D:/Blender/krampling
"""
import os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(HERE), 'lib'))
from cubegen import Model, clamp, mix, mul  # noqa: E402

M = Model('krampling', size=64, seed=1225)
bone, box = M.bone, M.box
seq, wave, merge, hold, anim = M.seq, M.wave, M.merge, M.hold, M.anim

# ============================================================================ RIG
HIP = 5
NECK = 11
bone('root', None, (0, 0, 0))
bone('body', 'root', (0, HIP, 0))
bone('head', 'body', (0, NECK, 0))
bone('eyelids', 'head', (0, 15, -3.5))
bone('beard', 'head', (0, 12, -4.5))
bone('ear_right', 'head', (3.5, 15.5, 0))         # +X is his right (model faces -Z)
bone('ear_left', 'head', (-3.5, 15.5, 0))
bone('horn_right', 'head', (2.5, 18, 0))
bone('horn_left', 'head', (-2.5, 18, 0))
bone('bell', 'body', (0, 10.5, -2.6))
bone('arm_right', 'body', (3, 10, 0))
bone('arm_left', 'body', (-3, 10, 0))
bone('leg_right', 'root', (1.6, HIP, 0))
bone('leg_left', 'root', (-1.6, HIP, 0))
bone('tail', 'body', (0, 7, 2.5))

# ---- body: round and shaggy, a paler belly, a ragged fur fringe round the hips
box('body', (-3, 5, -2.5), (3, 11, 2.5), 'fur')
box('body', (-2, 6, -2.6), (2, 10, -2.5), 'belly')
box('body', (-3.4, 4.5, -2.9), (3.4, 6.5, 2.9), 'fringe')
box('body', (-2.6, 10.3, -2.8), (2.6, 11, 2.8), 'ribbon')
box('bell', (-1, 8.6, -3.6), (1, 10.4, -2.2), 'bell')
box('bell', (-0.3, 10.2, -3.2), (0.3, 10.8, -2.6), 'ribbon')
box('tail', (-0.8, 7, 2.3), (0.8, 10, 3.6), 'fur', rot=('x', 30), origin=[0, 7, 2.5])

# ---- head: big and square, a pale muzzle, a scruffy beard, heavy lids
box('head', (-3.5, 11, -3.5), (3.5, 18, 3.5), 'head')
box('head', (-1.5, 11.5, -5.5), (1.5, 14, -3.5), 'muzzle')
box('head', (-1.5, 13.4, -5.6), (1.5, 14, -4.6), 'nose')
box('head', (-3.7, 17, -3.7), (3.7, 18.6, 3.7), 'shag')           # the shaggy top
box('beard', (-1, 9, -5.2), (1, 12, -3.8), 'beard', rot=('x', 12), origin=[0, 12, -4.5])
box('eyelids', (-3, 14, -3.62), (3, 16, -3.52), 'lid')

# ---- floppy ears
for side, sx in (('right', 1), ('left', -1)):
    x1, x2 = sorted((3.3 * sx, 7.3 * sx))
    box(f'ear_{side}', (x1, 14.8, -1.2), (x2, 16.0, 1.0), 'ear', rot=('z', -28 * sx), origin=[3.5 * sx, 15.5, 0])

# ---- the horns: far too big, curling up, out and round, built as a chain of shrinking
# segments along an arc (each turned to follow the curve)
import math
for side, sx in (('right', 1), ('left', -1)):
    bn = f'horn_{side}'
    x, y, z = 2.4 * sx, 17.6, 0.2
    n = 7
    for k in range(n):
        t = k / (n - 1)
        ang = 90 - 150 * t                       # straight up at the root, curling over and down
        size = 2.2 - 1.2 * t
        step = 1.5
        cx = x + math.cos(math.radians(ang)) * step / 2 * sx
        cy = y + math.sin(math.radians(ang)) * step / 2
        half = size / 2
        box(bn, (cx - half, cy - step / 2 - 0.15, z - half), (cx + half, cy + step / 2 + 0.15, z + half),
            'horn_tip' if k == n - 1 else 'horn', rot=('z', -(90 - ang) * sx), origin=[cx, cy, z])
        x += math.cos(math.radians(ang)) * step * sx
        y += math.sin(math.radians(ang)) * step
        z += 0.55

# ---- stubby arms with little clawed hands
for side, sx in (('right', 1), ('left', -1)):
    x1, x2 = sorted((2.9 * sx, 4.7 * sx))
    box(f'arm_{side}', (x1, 6.2, -1.0), (x2, 10.6, 1.0), 'fur')
    x1, x2 = sorted((3.0 * sx, 4.6 * sx))
    box(f'arm_{side}', (x1, 5.2, -1.1), (x2, 6.4, 0.9), 'hand')

# ---- goat legs and cloven hooves
for side, sx in (('right', 1), ('left', -1)):
    x1, x2 = sorted((0.4 * sx, 2.8 * sx))
    box(f'leg_{side}', (x1, 1.4, -1.2), (x2, 5.2, 1.2), 'fur')
    x1, x2 = sorted((0.5 * sx, 2.7 * sx))
    box(f'leg_{side}', (x1, 0, -1.6), (x2, 1.5, 1.0), 'hoof')


# ============================================================================ TEXTURE
FUR = (52, 36, 27); FUR_DK = (34, 24, 18); FUR_LT = (74, 52, 38)
PURPLE = (58, 40, 54)
BELLY = (104, 80, 62); BELLY_LT = (126, 100, 78)
MUZZLE = (150, 126, 104); MUZZLE_DK = (122, 100, 82); NOSE = (40, 26, 26)
BEARD = (190, 176, 156); BEARD_DK = (150, 136, 118)
HORN = (226, 214, 186); HORN_DK = (182, 166, 136); HORN_TIP = (116, 100, 82)
HOOF = (30, 24, 24); HOOF_LT = (60, 50, 48)
EAR_IN = (150, 92, 90)
RIBBON = (164, 30, 42); RIBBON_DK = (118, 20, 30)
GOLD = (232, 182, 64); GOLD_DK = (170, 120, 38); GOLD_LT = (255, 230, 140)
EYE = (255, 168, 40); EYE_LT = (255, 214, 110); PUPIL = (24, 10, 8)
HAND = (40, 30, 30)
rng = M.rng
GLOW = set()


def fur_px(base=FUR):
    r = rng.random()
    if r < 0.14:
        return FUR_LT if base == FUR else mul(base, 1.18)
    if r < 0.34:
        return FUR_DK if base == FUR else mul(base, 0.8)
    if r < 0.38:
        return PURPLE
    return mul(base, 0.95 + 0.1 * rng.random())


def head_px(face, i, j, w, h):
    """The scowl lives on the head's north face (7x7): heavy brows over half-lidded amber goat eyes."""
    if face != 'north':
        return fur_px()
    # eyes: columns 1-2 (his left, image left) and 4-5, row 3; brows slant down to the middle
    if j == 3 and i in (1, 2, 4, 5):
        inner = i in (2, 4)
        return PUPIL if inner else EYE          # sideways pupils, crowded together: a cross scowl
    if j == 4 and i in (1, 2, 4, 5):
        return EYE_LT if i in (1, 5) else EYE
    if j == 2 and i in (2, 4):
        return FUR_DK                            # brows, low in the middle
    if j == 1 and i in (1, 5):
        return FUR_DK                            # ...and high at the ends
    if j == 2 and i in (1, 5):
        return mul(FUR, 0.85)
    return fur_px()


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
            c = (255, 0, 255)
            if m == 'fur':
                c = fur_px()
            elif m == 'belly':
                c = BELLY_LT if rng.random() < 0.25 else BELLY
            elif m == 'fringe':
                # ragged bottom edge on the sides
                if face in ('north', 'south', 'east', 'west') and j == h - 1 and (i * 7 + 3) % 3 == 0:
                    c = None
                elif face == 'down':
                    c = FUR_DK
                else:
                    c = fur_px()
            elif m == 'shag':
                if face in ('north', 'south', 'east', 'west') and j == h - 1 and (i % 2 == 1):
                    c = None
                else:
                    c = fur_px()
            elif m == 'head':
                c = head_px(face, i, j, w, h)
            elif m == 'lid':
                c = FUR_DK if face == 'north' else None
            elif m == 'muzzle':
                c = MUZZLE if rng.random() < 0.8 else MUZZLE_DK
                if face == 'north' and j == h - 1 and 0 < i < w - 1:
                    c = mul(MUZZLE_DK, 0.7)          # a grumpy flat mouth
            elif m == 'nose':
                c = NOSE if face in ('north', 'up') else mul(NOSE, 1.3)
            elif m == 'beard':
                c = BEARD if rng.random() < 0.7 else BEARD_DK
                if face != 'up' and j == h - 1 and i % 2 == 1:
                    c = None
            elif m in ('horn', 'horn_tip'):
                ridge = (j % 2 == 0) if face in ('north', 'south', 'east', 'west') else False
                base = HORN_TIP if m == 'horn_tip' else HORN
                c = mul(base, 0.86) if ridge else base
                if m == 'horn' and rng.random() < 0.08:
                    c = HORN_DK
            elif m == 'ear':
                c = EAR_IN if face == 'north' and 0 < i < w - 1 else fur_px()
            elif m == 'ribbon':
                c = RIBBON if j % 2 == 0 else RIBBON_DK
            elif m == 'bell':
                c = GOLD
                if j == 0:
                    c = GOLD_LT
                elif j == h - 1:
                    c = GOLD_DK
                elif face == 'north' and i == 0:
                    c = GOLD_LT
                if face == 'down' and 0 < i < w - 1 and 0 < j < h - 1:
                    c = (30, 20, 10)                 # the slot
            elif m == 'hand':
                c = HAND if rng.random() < 0.8 else mul(HAND, 1.4)
            elif m == 'hoof':
                c = HOOF if rng.random() < 0.85 else HOOF_LT
                if face == 'north' and i == w // 2:
                    c = (12, 8, 8)                   # the cloven split
            put(i, j, c)


img = M.build_texture(paint)

# ============================================================================ ANIMATIONS
LIDS_HALF = (0, 1.0, 0)         # at rest the lid band is a heavy scowling brow over the eyes


def legs_still(L):
    return {'leg_right': hold('rotation', L, (0, 0, 0)), 'leg_left': hold('rotation', L, (0, 0, 0))}


I = 3.0
anim('idle', I, 'loop', {
    'body': merge(wave('position', I, 'y', 0.15, freq=2), wave('rotation', I, 'z', 1.5)),
    'head': wave('rotation', I, 'y', 6, phase=0.5),
    'ear_right': wave('rotation', I, 'z', 5, freq=2),
    'ear_left': wave('rotation', I, 'z', -5, freq=2, phase=0.8),
    'tail': wave('rotation', I, 'y', 20, freq=3),
    'beard': wave('rotation', I, 'x', 4, freq=2),
    # fists clenched at his sides, shaking a little with rage
    'arm_right': merge(hold('rotation', I, (8, 0, 14)), wave('rotation', I, 'z', 3, freq=6)),
    'arm_left': merge(hold('rotation', I, (8, 0, -14)), wave('rotation', I, 'z', -3, freq=6)),
    # tap, tap, tap goes the right hoof
    'leg_right': seq('rotation', [(0, (0, 0, 0)), (0.2, (-18, 0, 0)), (0.4, (0, 0, 0)), (0.6, (-18, 0, 0)), (0.8, (0, 0, 0)),
                                  (1.0, (-18, 0, 0)), (1.2, (0, 0, 0)), (I, (0, 0, 0))]),
    'eyelids': hold('position', I, LIDS_HALF),
})
W = 0.6
anim('walk', W, 'loop', {
    'root': wave('position', W, 'y', 0.6, freq=2),
    'body': wave('rotation', W, 'z', 6),
    'leg_right': wave('rotation', W, 'x', 32),
    'leg_left': wave('rotation', W, 'x', -32),
    'arm_right': wave('rotation', W, 'x', -28),
    'arm_left': wave('rotation', W, 'x', 28),
    'head': wave('rotation', W, 'z', -5),
    'ear_right': wave('rotation', W, 'z', 12, freq=2),
    'ear_left': wave('rotation', W, 'z', -12, freq=2),
    'tail': wave('rotation', W, 'y', 25, freq=2),
    'eyelids': hold('position', W, LIDS_HALF),
})
T = 0.8
anim('tantrum', T, 'loop', {             # stomp stomp stomp, arms flailing
    'root': seq('position', [(0, (0, 0, 0)), (0.2, (0, 2.5, 0)), (0.4, (0, 0, 0)), (0.6, (0, 2.5, 0)), (T, (0, 0, 0))]),
    'leg_right': seq('rotation', [(0, (0, 0, 0)), (0.2, (-30, 0, 0)), (0.4, (0, 0, 0)), (0.6, (10, 0, 0)), (T, (0, 0, 0))]),
    'leg_left': seq('rotation', [(0, (0, 0, 0)), (0.2, (10, 0, 0)), (0.4, (0, 0, 0)), (0.6, (-30, 0, 0)), (T, (0, 0, 0))]),
    'arm_right': merge(wave('rotation', T, 'x', 60, freq=2, offset=(-120, 0, 0)), wave('rotation', T, 'z', 20, freq=2)),
    'arm_left': merge(wave('rotation', T, 'x', -60, freq=2, offset=(-120, 0, 0)), wave('rotation', T, 'z', -20, freq=2)),
    'head': wave('rotation', T, 'x', 12, freq=2, offset=(-10, 0, 0)),
    'ear_right': wave('rotation', T, 'z', 25, freq=4),
    'ear_left': wave('rotation', T, 'z', -25, freq=4),
    'beard': wave('rotation', T, 'x', 15, freq=4),
    'eyelids': hold('position', T, (0, 1.4, 0)),       # eyes wide with fury
})
S = 2.0
anim('sulk', S, 'loop', {                # sat down with his back half-turned, arms folded, head down
    'root': hold('position', S, (0, -3.2, 0)),
    'leg_right': hold('rotation', S, (-80, -10, 0)),
    'leg_left': hold('rotation', S, (-80, 10, 0)),
    'body': wave('position', S, 'y', 0.2),
    'head': merge(hold('rotation', S, (18, 0, 0)), wave('rotation', S, 'y', 4)),
    'arm_right': hold('rotation', S, (-70, -40, 0)),
    'arm_left': hold('rotation', S, (-70, 40, 0)),
    'ear_right': hold('rotation', S, (0, 0, -20)),
    'ear_left': hold('rotation', S, (0, 0, 20)),
    'tail': wave('rotation', S, 'y', 8),
    'eyelids': hold('position', S, (0, 0, 0)),         # half shut, sulking
})
B = 4.0
anim('blink', B, 'loop', {
    'eyelids': seq('position', [(0, LIDS_HALF), (3.7, LIDS_HALF), (3.8, (0, -1, 0)), (3.9, LIDS_HALF), (B, LIDS_HALF)]),
})

M.write(HERE, img)
