"""
Frost Goblin - Krampus's sneaky minion. Built from the reference sheet (art/goblin/reference.webp):
icy blue-grey skin, glowing yellow slit eyes, long frosty nose, toothy grin with fangs, huge
drooping ears with icicles, spiky navy hair, long arms with frost crystals and three-clawed
hands, a ragged patched purple hooded tunic, rope belt with a rusty bell, a strap to a lumpy
loot sack on the back (candy canes and a present poking out), rag wraps, an iron shackle with
a broken chain on the left wrist and an icicle dagger in the right hand.

    python art/goblin/build_goblin.py
    python tools/bbmodel_to_geckolib.py art/goblin/frost_goblin.bbmodel frost_goblin
    "<blender.exe>" -b --python art/lib/preview.py -- art/goblin/frost_goblin.bbmodel D:/Blender/goblin

The rest pose stands upright; every animation hunches the body forward.
"""
import math, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(HERE), 'lib'))
from cubegen import Model, clamp, mix, mul  # noqa: E402

M = Model('frost_goblin', size=128, seed=666)
bone, box = M.bone, M.box

# ============================================================================ RIG
HIP = 10            # top of the legs
NECK = 19           # top of the torso
bone('root', None, (0, 0, 0))
bone('body', 'root', (0, HIP, 0))
bone('head', 'body', (0, NECK, -1))
bone('eyelids', 'head', (0, NECK + 5, -6))
bone('tongue', 'head', (0, NECK + 1.5, -5.5))
bone('ear_right', 'head', (5, NECK + 6, -1.5))       # +X is the goblin's right (model faces -Z)
bone('ear_left', 'head', (-5, NECK + 6, -1.5))
bone('sack', 'body', (3, NECK - 1, 3))
bone('bell', 'body', (0, HIP, -3))
bone('arm_right', 'body', (5.5, NECK - 0.5, 0))
bone('forearm_right', 'arm_right', (5.75, 13, 0))
bone('dagger', 'forearm_right', (5.75, 5, 0))
bone('arm_left', 'body', (-5.5, NECK - 0.5, 0))
bone('forearm_left', 'arm_left', (-5.75, 13, 0))
bone('chain', 'forearm_left', (-6.5, 7.5, 0))
bone('leg_right', 'root', (2.5, HIP, 0))
bone('leg_left', 'root', (-2.5, HIP, 0))

# ---- torso: ragged hooded tunic, rope belt, shoulder strap
box('body', (-4, HIP, -2.5), (4, NECK, 2.5), 'tunic')
box('body', (-4.5, HIP - 4, -3), (4.5, HIP + 1, 3), 'skirt')              # torn hem, see-through teeth
box('body', (-3.5, NECK - 2, 2.5), (3.5, NECK + 1.5, 4.5), 'hood')        # hood hanging down the back
box('body', (-4, HIP + 0.5, -2.5), (4, HIP + 1.5, 2.5), 'rope', inflate=0.35)
box('body', (-5, NECK - 4.5, -2.95), (5, NECK - 3.5, -2.65), 'strap', rot=('z', -38), origin=[0, NECK - 4, -2.8])
box('body', (-5, NECK - 4.5, 2.65), (5, NECK - 3.5, 2.95), 'strap', rot=('z', 38), origin=[0, NECK - 4, 2.8])
box('bell', (-1, HIP - 2.5, -3.75), (1, HIP - 0.5, -2.75), 'rust')
box('bell', (-0.25, HIP - 0.5, -3.4), (0.25, HIP + 0.5, -3.1), 'rope')

# ---- loot sack on the back, a present and two candy canes poking out
box('sack', (-0.5, NECK - 8, 2.5), (6.5, NECK, 7.5), 'sack')
box('sack', (0.5, NECK, 3.5), (5.5, NECK + 1, 6.5), 'sack_neck')
box('sack', (2, NECK + 0.5, 4), (5, NECK + 3, 6.5), 'present')
box('sack', (0.75, NECK + 0.5, 4.5), (1.5, NECK + 5, 5.25), 'cane')
box('sack', (1.5, NECK + 4.25, 4.5), (3, NECK + 5, 5.25), 'cane')
box('sack', (2.25, NECK + 3.5, 4.5), (3, NECK + 4.25, 5.25), 'cane')
box('sack', (4.25, NECK + 1, 3.5), (5, NECK + 6, 4.25), 'cane')
box('sack', (5, NECK + 5.25, 3.5), (6.5, NECK + 6, 4.25), 'cane')

# ---- head: big, jutting forward, with brow ridge, long nose, fangs and icicles
H = NECK
box('head', (-5, H, -7), (5, H + 9, 2), 'head')
box('head', (-5.25, H + 6, -7.5), (5.25, H + 7, -6.8), 'brow')
box('head', (-1, H + 2.5, -9.5), (1, H + 5.5, -6.8), 'nose')
box('head', (-0.75, H + 1.75, -11), (0.75, H + 3.5, -9.5), 'nose_tip')
box('head', (1.75, H - 0.5, -7.15), (2.5, H + 1.25, -6.7), 'fang')
box('head', (-2.5, H - 0.5, -7.15), (-1.75, H + 1.25, -6.7), 'fang')
box('head', (-1, H - 1.25, -6.5), (-0.4, H, -5.9), 'icicle')
box('head', (0.6, H - 1.75, -6.5), (1.2, H, -5.9), 'icicle')
box('head', (3, H + 5.25, -7.6), (3.6, H + 6, -7.0), 'icicle')            # under the brow
box('head', (-3.6, H + 5.25, -7.6), (-3, H + 6, -7.0), 'icicle')
# spiky navy hair
for x, z, hgt, r, ax in ((-3.5, -5.5, 2.5, -22, 'z'), (-0.75, -6, 3, 8, 'z'), (2.25, -5.25, 2.5, 24, 'z'),
                         (-2, -3, 3.5, -12, 'z'), (1, -3, 4, 14, 'z'), (3.5, -1, 2.5, 28, 'z'),
                         (-3.75, 0, 2.5, -28, 'z'), (-0.5, 0, 3.5, -25, 'x'), (2.25, 0.5, 3, 18, 'z')):
    box('head', (x - 1, H + 8.75, z - 1), (x + 1, H + 8.75 + hgt, z + 1), 'hair', rot=(ax, r),
        origin=[x, H + 9, z])
box('eyelids', (1, H + 3, -6.95), (4, H + 6.1, -6.65), 'lid')         # hidden in the face;
box('eyelids', (-4, H + 3, -6.95), (-1, H + 6.1, -6.65), 'lid')       # blinking slides them out
box('tongue', (-1, H + 1, -6.9), (1, H + 1.6, -4.5), 'tongue')

# ears: wide, flat, drooping outwards, frost-white tips and icicles along the bottom edge
for side, sx in (('right', 1), ('left', -1)):
    bn = f'ear_{side}'
    o = [5 * sx, H + 6, -1.5]
    r = ('z', -8 * sx)
    def X(a, b):
        return (min(a * sx, b * sx), max(a * sx, b * sx))
    x1, x2 = X(5, 10)
    box(bn, (x1, H + 3, -2.5), (x2, H + 9, -1), 'ear', rot=r, origin=o)
    x1, x2 = X(10, 14)
    box(bn, (x1, H + 4.5, -2.25), (x2, H + 9.5, -1.25), 'ear', rot=r, origin=o)
    x1, x2 = X(14, 16)
    box(bn, (x1, H + 6.5, -2), (x2, H + 9.5, -1.5), 'ear_tip', rot=r, origin=o)
    for xi, ln in ((7, 1.5), (9.5, 2.5), (12, 1.5), (14.5, 2)):
        x1, x2 = X(xi, xi + 0.6)
        top = H + 3 if xi < 10 else (H + 4.5 if xi < 14 else H + 6.5)
        box(bn, (x1, top - ln, -1.9), (x2, top, -1.4), 'icicle', rot=r, origin=o)

# ---- arms: long, skinny, frost crystals on shoulder and elbow, three-clawed hands
for side, sx in (('right', 1), ('left', -1)):
    def X(a, b):
        return (min(a * sx, b * sx), max(a * sx, b * sx))
    up, fo = f'arm_{side}', f'forearm_{side}'
    x1, x2 = X(4.5, 7)
    box(up, (x1, 13, -1.25), (x2, NECK, 1.25), 'skin')
    x1, x2 = X(5, 8)
    box(up, (x1, NECK - 1.5, -1.5), (x2, NECK + 1, 1.5), 'crystal', rot=('y', 45), origin=[6.5 * sx, NECK, 0])
    x1, x2 = X(6.5, 8.5)
    box(up, (x1, NECK - 0.5, -0.5), (x2, NECK + 2.5, 1.5), 'crystal', rot=('z', -20 * sx), origin=[7 * sx, NECK, 0])
    x1, x2 = X(6.5, 8.5)
    box(fo, (x1, 12, -1), (x2, 14.5, 1), 'crystal', rot=('y', 45), origin=[7.5 * sx, 13, 0])
    x1, x2 = X(4.75, 6.75)
    box(fo, (x1, 7, -1), (x2, 13, 1), 'skin')
    x1, x2 = X(4.25, 7.25)
    box(fo, (x1, 4, -1.75), (x2, 7, 1.75), 'hand')
    for zc in (-1.25, 0, 1.25):                                               # three claws
        x1, x2 = X(4.75, 6.75)
        box(fo, (x1, 2.25, zc - 0.5), (x2, 4, zc + 0.5), 'finger')
        x1, x2 = X(5.25, 6.25)
        box(fo, (x1, 1.5, zc - 0.4), (x2, 2.25, zc + 0.4), 'claw')

x1, x2 = 4.5, 7
box('forearm_right', (x1, 7, -1.25), (x2, 9, 1.25), 'rag', inflate=0.3)           # wrist wrap
# icicle dagger gripped in the fist, blade angled down and forward
DR = ('x', 35); DO = [5.75, 5, 0]
box('dagger', (5.25, 0, -0.5), (6.25, 4.5, 0.5), 'ice_blade', rot=DR, origin=DO)
box('dagger', (5.5, -1.5, -0.25), (6, 0, 0.25), 'ice_blade', rot=DR, origin=DO)
box('dagger', (4.75, 4.5, -1), (6.75, 5.25, 1), 'rag', rot=DR, origin=DO)                                    # guard
box('forearm_left', (-7, 7, -1.25), (-4.5, 9, 1.25), 'iron', inflate=0.4)             # shackle
for k in range(4):                                                                    # broken chain
    y = 7 - k * 1.6
    if k % 2 == 0:
        box('chain', (-7.2, y - 1.8, -0.6), (-6.6, y, 0.6), 'iron')
    else:
        box('chain', (-7.5, y - 1.8, -0.15), (-6.3, y, 0.15), 'iron')

# ---- legs: skinny shins, rag ankle wraps, big clawed feet
for side, sx in (('right', 1), ('left', -1)):
    bn = f'leg_{side}'
    def X(a, b):
        return (min(a * sx, b * sx), max(a * sx, b * sx))
    x1, x2 = X(1, 4)
    box(bn, (x1, 2, -1.25), (x2, HIP, 1.25), 'skin')
    box(bn, (x1, 2.5, -1.25), (x2, 5, 1.25), 'rag', inflate=0.35)
    x1, x2 = X(0.5, 4.5)
    box(bn, (x1, 0, -3.5), (x2, 2, 1.5), 'foot')
    for xc in (1.2, 2.5, 3.8):
        x1, x2 = X(xc - 0.45, xc + 0.45)
        box(bn, (x1, 0, -5), (x2, 1, -3.5), 'claw')


# ============================================================================ TEXTURE
SKIN = (132, 150, 178); SKIN_DK = (98, 112, 142); SKIN_LT = (160, 176, 200)
FROST = (226, 242, 250); CYAN = (150, 214, 236); CYAN_DK = (104, 176, 206)
PURPLE = (94, 64, 116); PURPLE_DK = (64, 42, 82); PURPLE_LT = (118, 86, 140)
PATCH = (158, 138, 116); PATCH_DK = (126, 108, 90)
ROPE = (156, 118, 74); ROPE_DK = (112, 82, 50)
RAG = (112, 88, 64); RAG_DK = (84, 64, 46)
SACK = (124, 96, 66); SACK_DK = (94, 70, 46)
IRON = (62, 62, 72); IRON_LT = (96, 96, 108)
RUST = (164, 92, 42); RUST_DK = (116, 60, 28)
HAIR = (44, 54, 98); HAIR_DK = (30, 36, 70); HAIR_LT = (66, 78, 128)
YELLOW = (252, 224, 44); YELLOW_DK = (212, 168, 20); PUPIL = (20, 16, 20)
MOUTH = (44, 24, 44); TOOTH = (238, 232, 212); TONGUE = (120, 70, 140)
EAR_IN = (128, 98, 140)
RED = (204, 40, 44); GREEN = (40, 120, 56); WHITE = (244, 244, 244)
CLEAR = None
rng = M.rng


def noise(c, a=0.08):
    return None if c is None else mul(c, 1 - a / 2 + a * rng.random())


def skin_px():
    r = rng.random()
    return SKIN_DK if r < 0.16 else SKIN_LT if r < 0.24 else noise(SKIN, 0.05)


def hair_px():
    r = rng.random()
    return HAIR_LT if r < 0.12 else HAIR_DK if r < 0.3 else HAIR


def cloth_px(i, j, w, h, face, seed):
    """Purple sack-cloth with a few beige patches."""
    c = PURPLE_DK if rng.random() < 0.18 else PURPLE_LT if rng.random() < 0.1 else noise(PURPLE, 0.06)
    # a patch on the front and one on the back
    if face in ('north', 'south') and w >= 7:
        pi, pj = (2, h - 6) if face == 'north' else (w - 5, h - 7)
        if pi <= i < pi + 3 and pj <= j < pj + 3:
            c = PATCH_DK if (i + j + seed) % 4 == 0 else PATCH
    return c


def paint(px, e, face, rect):
    u1, v1, u2, v2 = rect
    w, h = u2 - u1, v2 - v1
    m = e['mat']

    def put(i, j, c):
        px[u1 + i, v1 + j] = (0, 0, 0, 0) if c is None else clamp(c) + (255,)

    for j in range(h):
        for i in range(w):
            c = (255, 0, 255)
            if m == 'head':
                c = head_px(face, i, j, w, h)
            elif m in ('skin', 'hand', 'finger', 'foot'):
                c = skin_px()
                if m == 'foot' and face == 'up':
                    c = mix(c, SKIN_DK, 0.3)
            elif m == 'brow':
                c = mul(SKIN_DK, 0.9) if face != 'up' else SKIN_DK
            elif m == 'nose':
                c = skin_px() if face != 'down' else SKIN_DK
            elif m == 'nose_tip':
                c = noise(FROST, 0.04)
            elif m in ('fang', 'claw'):
                c = noise(TOOTH, 0.04)
            elif m in ('icicle', 'ice_blade'):
                c = FROST if (i + j) % 3 == 0 else CYAN if j < h - 1 or m == 'ice_blade' else CYAN_DK
            elif m == 'crystal':
                c = FROST if rng.random() < 0.35 else CYAN if rng.random() < 0.7 else CYAN_DK
            elif m == 'hair':
                c = hair_px()
            elif m == 'lid':
                c = SKIN_DK
            elif m == 'tongue':
                c = TONGUE
            elif m == 'ear':
                c = skin_px()
                if face == 'north' and 0 < j < h - 1 and 0 < i < w - 1:
                    c = noise(EAR_IN, 0.08)                  # purple inner ear
                if face in ('north', 'south') and j == 0:
                    c = FROST if rng.random() < 0.5 else SKIN_LT   # frosted top edge
                if face in ('north', 'south') and j == h - 1 and i % 3 == 1:
                    c = CLEAR                                # notched bottom edge
            elif m == 'ear_tip':
                c = FROST if rng.random() < 0.6 else SKIN_LT
            elif m == 'tunic':
                c = cloth_px(i, j, w, h, face, 1)
                if face == 'up':
                    c = PURPLE_DK
            elif m == 'skirt':
                c = cloth_px(i, j, w, h, face, 2)
                if face in ('north', 'south', 'east', 'west'):
                    k = (i * 7 + (3 if face in ('east', 'west') else 0)) % 5
                    if j >= h - 1 and k in (0, 2):
                        c = CLEAR                            # torn, ragged hem
                    elif j >= h - 2 and k == 0:
                        c = CLEAR
                    elif j == h - 3 and k == 3 and i % 2:
                        c = CLEAR
                elif face == 'up':
                    c = CLEAR
            elif m == 'hood':
                c = noise(PURPLE_DK if face == 'up' else PURPLE, 0.06)
                if face == 'south' and j >= h - 1 and i % 3 == 2:
                    c = CLEAR
            elif m == 'rope':
                c = ROPE if (i + j) % 2 == 0 else ROPE_DK
            elif m == 'strap':
                c = RAG if (i // 2) % 2 == 0 else RAG_DK
            elif m == 'rust':
                c = RUST_DK if rng.random() < 0.3 else RUST
                if face == 'north' and j == h - 1 and i in (0, w - 1):
                    c = RUST_DK
            elif m == 'sack':
                c = SACK_DK if rng.random() < 0.22 else noise(SACK, 0.08)
                if face in ('east', 'south') and (i + 2 * j) % 9 == 0:
                    c = PATCH_DK                             # stitched patches
            elif m == 'sack_neck':
                c = ROPE if (i + j) % 2 == 0 else ROPE_DK
            elif m == 'present':
                c = GREEN
                if face in ('north', 'south', 'up') and i == w // 2:
                    c = RED
                if face in ('east', 'west', 'up') and (i == w // 2 or (face != 'up' and j == h // 2)):
                    c = RED
            elif m == 'cane':
                c = RED if ((i + j) // 1) % 2 == 0 else WHITE
            elif m == 'rag':
                c = RAG if (j + (i // 2)) % 3 else RAG_DK
            elif m == 'iron':
                c = IRON_LT if (i + j) % 4 == 0 else IRON
            put(i, j, c)


def head_px(face, i, j, w, h):
    """Head is 10 wide x 9 tall x 9 deep. North face: column 0 is the goblin's right (+X),
    rows run top to bottom."""
    if face == 'up':
        return hair_px()
    if face == 'down':
        return SKIN_DK
    if face == 'south':
        return hair_px() if j < 5 else skin_px()
    if face in ('east', 'west'):
        front = (w - 1 - i) if face == 'east' else i            # 0 = the front edge
        if j <= 1 or (front >= 5 and j <= 4):
            return hair_px()
        if front <= 1 and j >= 6:
            return MOUTH if j == 7 and front == 0 else skin_px()  # end of the grin
        return skin_px()
    # ---- the face (north)
    if j == 0:
        return hair_px()
    if j <= 2:
        return mix(skin_px(), SKIN_DK, 0.25)
    eyes = {1: 'o', 2: 'p', 3: 'o', 6: 'o', 7: 'p', 8: 'o'}
    if 3 <= j <= 5 and i in eyes:
        if j == 3:
            return YELLOW_DK                                   # heavy lid shadow
        return PUPIL if eyes[i] == 'p' else YELLOW
    if j == 6:
        if i in (0, 9):
            return mix(SKIN, MOUTH, 0.4)                       # corners of the grin
        return SKIN_DK if i in (1, 8) else skin_px()
    if j == 7:
        if i in (0, 9):
            return skin_px()
        return TOOTH if i % 2 == 0 else MOUTH                 # jagged teeth
    if j == 8:
        if 2 <= i <= 7:
            return MOUTH if i % 2 else mix(SKIN_DK, MOUTH, 0.3)
        return skin_px()
    return skin_px()


# ============================================================================ ANIMATIONS
kf, seq, wave, merge, hold, anim = M.kf, M.seq, M.wave, M.merge, M.hold, M.anim
HUNCH = 14                     # degrees the torso leans forward in every pose
LIDS_SHUT = (0, 0, -0.6)

def hunch(L, extra=(0, 0, 0)):
    return hold('rotation', L, (HUNCH + extra[0], extra[1], extra[2]))

def head_up(L, extra=0):
    # the head counters the hunch so the goblin still looks ahead
    return hold('rotation', L, (-HUNCH + extra, 0, 0))

anim('idle', 3.0, 'loop', {
    'body': merge(hunch(3.0), wave('rotation', 3.0, 'x', 2, phase=math.pi / 2)),
    'head': merge(head_up(3.0), wave('rotation', 3.0, 'z', 3, phase=0.4), wave('rotation', 3.0, 'y', 6, phase=1.3)),
    'arm_right': merge(hold('rotation', 3.0, (-HUNCH + 5, 0, 4)), wave('rotation', 3.0, 'x', 3)),
    'arm_left': merge(hold('rotation', 3.0, (-HUNCH + 5, 0, -4)), wave('rotation', 3.0, 'x', -3)),
    'forearm_right': hold('rotation', 3.0, (-12, 0, 0)),
    'forearm_left': hold('rotation', 3.0, (-12, 0, 0)),
    'chain': wave('rotation', 3.0, 'x', 6, phase=0.5),
    'bell': wave('rotation', 3.0, 'z', 5, phase=0.3),
    'ear_right': merge(wave('rotation', 3.0, 'z', 2, freq=1), seq('rotation', [(0, (0, 0, 0)), (2.2, (0, 0, 0)),
                                                                             (2.3, (0, 0, -9)), (2.45, (0, 0, 0)), (3.0, (0, 0, 0))])),
    'ear_left': wave('rotation', 3.0, 'z', -2, phase=1.0),
    'leg_right': hold('rotation', 3.0, (-6, 0, 0)),
    'leg_left': hold('rotation', 3.0, (-6, 0, 0)),
})

WL = 0.8
anim('walk', WL, 'loop', {    # sneaky tip-toe skulk
    'body': merge(hunch(WL, (6, 0, 0)), wave('rotation', WL, 'z', 4), wave('position', WL, 'y', 0.4, phase=math.pi / 2, freq=2)),
    'head': merge(head_up(WL, -6), wave('rotation', WL, 'z', -4), wave('rotation', WL, 'y', 10, freq=0.5)),
    'leg_right': wave('rotation', WL, 'x', 30, offset=(-8, 0, 0)),
    'leg_left': wave('rotation', WL, 'x', -30, offset=(-8, 0, 0)),
    'arm_right': wave('rotation', WL, 'x', -20, offset=(-HUNCH - 10, 0, 6)),
    'arm_left': wave('rotation', WL, 'x', 20, offset=(-HUNCH - 10, 0, -6)),
    'forearm_right': hold('rotation', WL, (-30, 0, 0)),
    'forearm_left': hold('rotation', WL, (-30, 0, 0)),
    'chain': wave('rotation', WL, 'x', 18, phase=1.0),
    'bell': wave('rotation', WL, 'z', 20, phase=1.4),
    'sack': wave('rotation', WL, 'z', 3, phase=1.2),
    'ear_right': wave('rotation', WL, 'z', 5, freq=2, phase=0.6),
    'ear_left': wave('rotation', WL, 'z', -5, freq=2, phase=0.6),
})

RL = 0.4
anim('run', RL, 'loop', {     # bent-over sprint, arms flung back
    'body': merge(hunch(RL, (16, 0, 0)), wave('position', RL, 'y', 0.9, phase=math.pi / 2, freq=2)),
    'head': head_up(RL, -14),
    'leg_right': wave('rotation', RL, 'x', 55, offset=(-10, 0, 0)),
    'leg_left': wave('rotation', RL, 'x', -55, offset=(-10, 0, 0)),
    'arm_right': wave('rotation', RL, 'x', 25, offset=(35, 0, 10)),
    'arm_left': wave('rotation', RL, 'x', -25, offset=(35, 0, -10)),
    'forearm_right': hold('rotation', RL, (-20, 0, 0)),
    'forearm_left': hold('rotation', RL, (-20, 0, 0)),
    'chain': wave('rotation', RL, 'x', 25, offset=(40, 0, 0)),
    'bell': wave('rotation', RL, 'z', 30),
    'sack': wave('rotation', RL, 'x', 6, freq=2),
    'ear_right': hold('rotation', RL, (0, -20, -18)),
    'ear_left': hold('rotation', RL, (0, 20, 18)),
})

anim('blink', 4.5, 'loop', {
    'eyelids': seq('position', [(0, (0, 0, 0)), (3.9, (0, 0, 0)), (3.95, LIDS_SHUT), (4.1, LIDS_SHUT),
                                (4.2, (0, 0, 0)), (4.5, (0, 0, 0))], interp='linear'),
})
anim('eyes_closed', 1.0, 'loop', {'eyelids': hold('position', 1.0, LIDS_SHUT)})

anim('snatch', 0.7, 'once', {  # lunge, grab with the left claw, yank back
    'body': seq('rotation', [(0, (HUNCH, 0, 0)), (0.2, (HUNCH + 22, 0, 0)), (0.45, (HUNCH + 8, 0, 0)), (0.7, (HUNCH, 0, 0))]),
    'root': seq('position', [(0, (0, 0, 0)), (0.2, (0, 0, -3)), (0.45, (0, 0, 1)), (0.7, (0, 0, 0))]),
    'head': seq('rotation', [(0, (-HUNCH, 0, 0)), (0.2, (-HUNCH - 18, 0, 0)), (0.7, (-HUNCH, 0, 0))]),
    'arm_left': seq('rotation', [(0, (-HUNCH, 0, 0)), (0.18, (-100, 0, 0)), (0.3, (-95, 0, 0)), (0.5, (10, 0, -10)),
                                 (0.7, (-HUNCH, 0, 0))]),
    'forearm_left': seq('rotation', [(0, (-10, 0, 0)), (0.18, (0, 0, 0)), (0.3, (-60, 0, 0)), (0.5, (-80, 0, 0)), (0.7, (-10, 0, 0))]),
    'arm_right': seq('rotation', [(0, (-HUNCH, 0, 0)), (0.2, (25, 0, 15)), (0.7, (-HUNCH, 0, 0))]),
    'leg_right': seq('rotation', [(0, (0, 0, 0)), (0.2, (-35, 0, 0)), (0.7, (0, 0, 0))]),
    'leg_left': seq('rotation', [(0, (0, 0, 0)), (0.2, (25, 0, 0)), (0.7, (0, 0, 0))]),
    'chain': seq('rotation', [(0, (0, 0, 0)), (0.2, (60, 0, 0)), (0.45, (-30, 0, 0)), (0.7, (0, 0, 0))]),
})

anim('stuff_sack', 0.9, 'once', {  # reaches over the shoulder and crams the loot in the sack
    'body': seq('rotation', [(0, (HUNCH, 0, 0)), (0.3, (HUNCH - 6, -15, 0)), (0.6, (HUNCH - 6, -15, 0)), (0.9, (HUNCH, 0, 0))]),
    'head': seq('rotation', [(0, (-HUNCH, 0, 0)), (0.3, (-HUNCH, 40, 0)), (0.6, (-HUNCH, 40, 0)), (0.9, (-HUNCH, 0, 0))]),
    'arm_left': seq('rotation', [(0, (-HUNCH, 0, 0)), (0.3, (-170, 0, -40)), (0.45, (-175, 0, -50)), (0.6, (-170, 0, -40)),
                                 (0.9, (-HUNCH, 0, 0))]),
    'forearm_left': seq('rotation', [(0, (-10, 0, 0)), (0.3, (-70, 0, 0)), (0.6, (-70, 0, 0)), (0.9, (-10, 0, 0))]),
    'sack': seq('scale', [(0, (1, 1, 1)), (0.45, (1, 1, 1)), (0.55, (1.12, 1.08, 1.12)), (0.75, (1, 1, 1)), (0.9, (1, 1, 1))]),
})

anim('taunt', 1.4, 'once', {   # waggles its head and tongue at you
    'body': merge(hunch(1.4, (-8, 0, 0)), wave('rotation', 1.4, 'z', 6, freq=3)),
    'head': merge(head_up(1.4, -4), wave('rotation', 1.4, 'z', 14, freq=3)),
    'tongue': seq('position', [(0, (0, 0, 0)), (0.15, (0, 0, -2.6)), (1.2, (0, 0, -2.6)), (1.4, (0, 0, 0))], interp='linear'),
    'arm_right': merge(hold('rotation', 1.4, (-150, 0, 30)), wave('rotation', 1.4, 'z', 12, freq=4)),
    'arm_left': merge(hold('rotation', 1.4, (-150, 0, -30)), wave('rotation', 1.4, 'z', -12, freq=4)),
    'forearm_right': hold('rotation', 1.4, (-40, 0, 0)),
    'forearm_left': hold('rotation', 1.4, (-40, 0, 0)),
    'ear_right': wave('rotation', 1.4, 'z', 14, freq=4),
    'ear_left': wave('rotation', 1.4, 'z', -14, freq=4),
    'bell': wave('rotation', 1.4, 'z', 25, freq=3),
})

anim('giggle', 1.0, 'once', {  # hunched shoulders shaking, hand over mouth
    'body': merge(hunch(1.0, (4, 0, 0)), wave('position', 1.0, 'y', 0.35, freq=6)),
    'head': merge(head_up(1.0, 8), wave('rotation', 1.0, 'z', 4, freq=6)),
    'arm_right': hold('rotation', 1.0, (-95, 0, -20)),
    'forearm_right': hold('rotation', 1.0, (-95, 0, 0)),
    'ear_right': wave('rotation', 1.0, 'z', 6, freq=6),
    'ear_left': wave('rotation', 1.0, 'z', -6, freq=6),
    'eyelids': hold('position', 1.0, LIDS_SHUT),     # squeezed shut laughing
})

anim('attack', 0.55, 'once', {  # overhead stab with the icicle dagger
    'body': seq('rotation', [(0, (HUNCH, 0, 0)), (0.18, (HUNCH - 10, 15, 0)), (0.3, (HUNCH + 22, -10, 0)), (0.55, (HUNCH, 0, 0))]),
    'head': hold('rotation', 0.55, (-HUNCH, 0, 0)),
    'arm_right': seq('rotation', [(0, (-HUNCH, 0, 0)), (0.18, (-170, 0, 10)), (0.3, (-40, 0, 0)), (0.55, (-HUNCH, 0, 0))]),
    'forearm_right': seq('rotation', [(0, (-10, 0, 0)), (0.18, (-40, 0, 0)), (0.3, (-5, 0, 0)), (0.55, (-10, 0, 0))]),
    'leg_right': seq('rotation', [(0, (0, 0, 0)), (0.3, (-25, 0, 0)), (0.55, (0, 0, 0))]),
})

anim('hurt', 0.35, 'once', {
    'body': seq('rotation', [(0, (HUNCH, 0, 0)), (0.1, (HUNCH - 18, 0, 6)), (0.35, (HUNCH, 0, 0))]),
    'head': seq('rotation', [(0, (-HUNCH, 0, 0)), (0.1, (-HUNCH - 15, 0, -8)), (0.35, (-HUNCH, 0, 0))]),
    'ear_right': seq('rotation', [(0, (0, 0, 0)), (0.1, (0, 0, 25)), (0.35, (0, 0, 0))]),
    'ear_left': seq('rotation', [(0, (0, 0, 0)), (0.1, (0, 0, -25)), (0.35, (0, 0, 0))]),
    'eyelids': seq('position', [(0, (0, 0, 0)), (0.05, LIDS_SHUT), (0.25, LIDS_SHUT), (0.35, (0, 0, 0))], interp='linear'),
})

anim('death', 1.0, 'hold', {  # topples backwards, stiff as an icicle
    'root': [*seq('rotation', [(0, (0, 0, 0)), (0.6, (-85, 0, 0)), (0.75, (-80, 0, 0)), (1.0, (-85, 0, 0))]),
             *seq('position', [(0, (0, 0, 0)), (0.6, (0, 2.5, 0)), (1.0, (0, 2.5, 0))])],
    'body': hold('rotation', 1.0, (HUNCH, 0, 0)),
    'arm_right': seq('rotation', [(0, (0, 0, 0)), (0.6, (-160, 0, 30)), (1.0, (-160, 0, 30))]),
    'arm_left': seq('rotation', [(0, (0, 0, 0)), (0.6, (-160, 0, -30)), (1.0, (-160, 0, -30))]),
    'eyelids': hold('position', 1.0, LIDS_SHUT),
    'tongue': hold('position', 1.0, (0, -0.4, -1.6)),
})

if __name__ == '__main__':
    img = M.build_texture(paint)
    M.write(HERE, img)
