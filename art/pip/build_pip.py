"""
Pip the elf - the guide of Mythica's Christmas adventure. Built from the reference sheet
(art/pip/reference: ginger hair, green hat with a candy-stripe band and jingle bell, green
tunic with a red zig-zag hem, striped scarf, belt with a gold buckle, tool pouch and hammer,
fingerless gloves, candy-stripe leggings, curly-toed boots with bells, a bandage and soot
from the sleigh crash).

    python art/pip/build_pip.py
    python tools/bbmodel_to_geckolib.py art/pip/pip.bbmodel pip
    "<blender.exe>" -b --python art/lib/preview.py -- art/pip/pip.bbmodel D:/Blender/pip

The model is drawn at 0.6 scale in game (about 1.1 blocks tall with the hat).
"""
import math, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(HERE), 'lib'))
from cubegen import Model, clamp, mix, mul  # noqa: E402

M = Model('pip', size=128, seed=1225)
bone, box = M.bone, M.box

# ============================================================================ RIG
# Legs are 8 px long (candy-stripe leggings show below the tunic); everything above them
# sits on L = 8.
L = 8
bone('root', None, (0, 0, 0))
bone('body', 'root', (0, L, 0))
bone('head', 'body', (0, L + 8, -0.5))
bone('eyelids', 'head', (0, L + 12.5, -4.5))
bone('ear_right', 'head', (4.5, L + 12.5, -0.5))      # +X is Pip's right (model faces -Z)
bone('ear_left', 'head', (-4.5, L + 12.5, -0.5))
bone('hat', 'head', (0, L + 16, -0.5))
bone('hat_tip', 'hat', (-1, L + 23, -0.5))
bone('hat_bell', 'hat_tip', (-8, L + 19, -0.5))
bone('scarf_tail', 'body', (-2, L + 6.5, -2.3))
bone('arm_right', 'body', (4.5, L + 7, 0))
bone('arm_left', 'body', (-4.5, L + 7, 0))
bone('hand_hammer', 'arm_right', (4.5, L + 1.5, 0))   # only drawn while tinkering
bone('belt_hammer', 'body', (3, L + 3, -3))            # hidden while it's in Pip's hand
bone('leg_right', 'root', (2, L, 0))
bone('leg_left', 'root', (-2, L, 0))

# ---- body: tunic down to mid-thigh with a zig-zag hem, belt, buckle, pouch and hammer
box('body', (-3.5, L + 1, -2), (3.5, L + 8, 2), 'tunic')
box('body', (-4, L - 3, -2.5), (4, L + 1, 2.5), 'skirt')
box('body', (-3.5, L + 1, -2), (3.5, L + 3, 2), 'belt', inflate=0.3)
box('body', (-1.5, L + 0.5, -2.75), (1.5, L + 3.5, -2.35), 'buckle')
box('body', (1.5, L - 2, -3.5), (4.5, L + 1, -2.5), 'pouch')
box('belt_hammer', (2.75, L + 1, -3.25), (3.25, L + 4, -2.75), 'handle')
box('belt_hammer', (2, L + 3.5, -3.5), (4, L + 4.5, -2.5), 'hammer')

# ---- scarf: a wrap round the neck and a tail hanging down the front
box('body', (-3.5, L + 6.5, -2), (3.5, L + 8, 2), 'scarf', inflate=0.4)
box('scarf_tail', (-3, L + 1.5, -2.75), (-1, L + 6.5, -2.25), 'scarf_tail')

# ---- arms: green sleeve, red cuff, fingerless glove, hand
for side, sx in (('right', 1), ('left', -1)):
    bn = f'arm_{side}'
    x1, x2 = (3.5, 5.5) if sx > 0 else (-5.5, -3.5)
    rot = ('z', 8 * sx)
    org = [4.5 * sx, L + 7, 0]
    box(bn, (x1, L + 1, -1), (x2, L + 7, 1), f'arm_{side}', rot=rot, origin=org)
    box(bn, (x1, L + 4, -1), (x2, L + 5, 1), 'cuff', rot=rot, origin=org, inflate=0.35)
    box(bn, (x1, L + 2, -1), (x2, L + 4, 1), f'glove_{side}', rot=rot, origin=org, inflate=0.2)

# ---- the tiny hammer Pip holds while tinkering: handle sticks forward out of the fist,
#      steel head across the end (the striking face points down when the arm swings)
box('hand_hammer', (4.2, L + 1.2, -6), (4.8, L + 1.8, -0.5), 'handle', rot=('z', 8), origin=[4.5, L + 7, 0])
box('hand_hammer', (3.85, L - 0.4, -7), (5.15, L + 2.4, -5.6), 'hammer', rot=('z', 8), origin=[4.5, L + 7, 0])
box('hand_hammer', (3.75, L - 0.6, -7.1), (5.25, L - 0.1, -5.5), 'hammer_face', rot=('z', 8), origin=[4.5, L + 7, 0])

# ---- legs: candy-stripe leggings and curly-toed boots with bells
for side, sx in (('right', 1), ('left', -1)):
    bn = f'leg_{side}'
    x1, x2 = (0.5, 3.5) if sx > 0 else (-3.5, -0.5)
    box(bn, (x1, 2, -1.5), (x2, L, 1.5), 'leg')
    box(bn, (x1, 0, -1.5), (x2, 3, 1.5), 'boot', inflate=0.3)
    tx1, tx2 = (1, 3) if sx > 0 else (-3, -1)
    box(bn, (tx1, 0, -3.5), (tx2, 1.5, -1.5), 'toe')
    box(bn, (tx1, 1, -4.5), (tx2, 3, -3.5), 'toe_curl')
    box(bn, (tx1 + 0.5, 2.5, -5), (tx2 - 0.5, 3.5, -4), 'bell')

# ---- head: face, hair, ears, eyelids
H = L + 8
box('head', (-4.5, H, -4.5), (4.5, H + 9, 3.5), 'head')
box('head', (-0.5, H + 2, -5.2), (0.5, H + 3, -4.5), 'nose')
box('head', (-4.5, H + 6, -5), (4.5, H + 9, -4.5), 'fringe')              # ragged bangs
box('head', (3.5, H + 2, -5), (4.5, H + 6, -4.5), 'tuft')                 # curls framing the face
box('head', (-4.5, H + 2, -5), (-3.5, H + 6, -4.5), 'tuft')
box('head', (-4.5, H, 3.5), (4.5, H + 9, 4.5), 'hair_back')               # ragged at the bottom
box('head', (4.5, H + 1, -3.5), (5.25, H + 8, 4), 'hair_side')
box('head', (-5.25, H + 1, -3.5), (-4.5, H + 8, 4), 'hair_side')
box('eyelids', (1.5, H + 3, -4.45), (3.5, H + 6.1, -4.15), 'lid')         # hidden inside the face;
box('eyelids', (-3.5, H + 3, -4.45), (-1.5, H + 6.1, -4.15), 'lid')       # blinking slides them out

for side, sx in (('right', 1), ('left', -1)):
    bn = f'ear_{side}'
    o = [4.5 * sx, H + 4.5, -0.5]
    r = ('z', 24 * sx)
    xs = lambda a, b: (a * sx, b * sx)
    box(bn, (xs(4.5, 7.5)[0], H + 3, -1), (xs(4.5, 7.5)[1], H + 6, 0), 'ear', rot=r, origin=o)
    box(bn, (xs(7.5, 9.5)[0], H + 3.5, -1), (xs(7.5, 9.5)[1], H + 5.5, 0), 'ear', rot=r, origin=o)
    box(bn, (xs(9.5, 11.5)[0], H + 4, -0.75), (xs(9.5, 11.5)[1], H + 5, -0.25), 'ear_tip', rot=r, origin=o)

# ---- hat: candy-stripe band, green cone flopping to Pip's left, gold jingle bell
T = H + 8
box('hat', (-5, T, -5.5), (5, T + 2, 4.5), 'band')
box('hat', (-4.5, T + 2, -5), (4.5, T + 5, 4), 'hat')
box('hat', (-3.5, T + 5, -4), (3.5, T + 7, 3), 'hat')
box('hat_tip', (-4, T + 6, -3), (1, T + 9, 2), 'hat', rot=('z', 30), origin=[-1, T + 7, -0.5])
box('hat_tip', (-8.5, T + 5, -2.5), (-4, T + 8, 1.5), 'hat', rot=('z', -20), origin=[-4, T + 7, -0.5])
box('hat_tip', (-9.5, T + 3, -2), (-7, T + 6, 1), 'hat', rot=('z', -45), origin=[-8, T + 5.5, -0.5])
box('hat_bell', (-9, T + 1, -1.5), (-7, T + 3, 0.5), 'bell')

# ============================================================================ TEXTURE
SKIN = (240, 196, 160); SKIN_SH = (222, 168, 134)
HAIR = (212, 98, 36); HAIR_DK = (166, 66, 24); HAIR_LT = (236, 132, 58)
GREEN = (56, 112, 50); GREEN_DK = (40, 84, 36); GREEN_LT = (74, 134, 62)
RED = (196, 38, 44); RED_DK = (150, 26, 32)
STRIPE_W = (246, 222, 218)
BROWN = (112, 72, 42); BROWN_DK = (78, 48, 28); BROWN_LT = (140, 94, 56)
GOLD = (238, 188, 56); GOLD_DK = (176, 126, 30)
EYE = (62, 34, 24); EYE_LT = (98, 58, 38); WHITE = (255, 255, 255)
CHEEK = (238, 150, 138); FRECKLE = (196, 112, 78)
MOUTH = (96, 30, 32); TONGUE = (222, 104, 112); TOOTH = (250, 248, 240)
SOOT = (92, 84, 80); BANDAGE = (234, 204, 156); BANDAGE_DK = (204, 170, 120)
STEEL = (150, 152, 158); WOOD = (150, 100, 60)
CLEAR = None
rng = M.rng


def noise(c, a=0.08):
    return None if c is None else mul(c, 1 - a / 2 + a * rng.random())


def hair_px():
    r = rng.random()
    return HAIR_LT if r < 0.10 else HAIR_DK if r < 0.22 else HAIR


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
            elif m in ('hair_back', 'hair_side', 'tuft'):
                c = hair_px()
                if m == 'hair_back' and face == 'south' and j == h - 1 and i % 2 == 1:
                    c = CLEAR                                   # ragged ends
                if m == 'hair_back' and face == 'south' and j == h - 2 and i % 4 == 3:
                    c = CLEAR
            elif m == 'fringe':
                c = hair_px()
                if face == 'north':
                    if j == h - 1 and i % 2 == 0:
                        c = CLEAR                               # ragged bangs
                    if 1 <= i <= 3 and j in (1, 2) and not (j == 2 and i % 2 == 0):
                        c = BANDAGE if (i + j) % 3 else BANDAGE_DK   # the crash bandage
                elif face in ('east', 'west', 'down') and j == h - 1:
                    c = CLEAR
            elif m == 'nose':
                c = mix(SKIN, CHEEK, 0.45) if face != 'up' else SKIN
            elif m == 'lid':
                c = SKIN_SH if j < h - 1 else EYE
            elif m in ('ear', 'ear_tip'):
                c = noise(SKIN, 0.05)
                if face == 'north' and 0 < j < h - 1 and m == 'ear':
                    c = mix(SKIN, CHEEK, 0.5)                   # pink inner ear
            elif m == 'tunic':
                c = noise(GREEN)
                if face == 'north' and i == w // 2 and j in (2, 4):
                    c = GOLD                                    # buttons
                if face in ('north', 'south') and (i == 0 or i == w - 1):
                    c = GREEN_DK
                if face == 'north' and (i, j) in ((1, 5), (5, 3)):
                    c = mix(GREEN, SOOT, 0.5)                   # scuffs
            elif m == 'skirt':
                c = noise(GREEN)
                if face in ('north', 'south', 'east', 'west'):
                    # red zig-zag hem: triangles pointing down, see-through between the points
                    k = i % 4
                    if j == h - 1:
                        c = RED if k in (1, 2) else CLEAR
                    elif j == h - 2:
                        c = RED if k in (0, 1, 2, 3) else c
                    elif j == h - 3 and k in (0, 3):
                        c = RED
                elif face == 'down':
                    c = GREEN_DK
            elif m == 'belt':
                c = noise(BROWN, 0.06)
                if j == 0 or j == h - 1:
                    c = BROWN_DK
            elif m == 'buckle':
                c = GOLD
                if face == 'north' and i == 1 and j == 1:
                    c = BROWN
                if face == 'north' and (i, j) in ((0, 0), (2, 2)):
                    c = GOLD_DK
            elif m == 'pouch':
                c = noise(BROWN_LT, 0.06)
                if face == 'north' and j == 0:
                    c = BROWN
                if face == 'north' and (i, j) == (1, 1):
                    c = GOLD                                    # snap button
                if face == 'north' and j == 1 and i != 1:
                    c = BROWN
            elif m == 'handle':
                c = WOOD
            elif m == 'hammer':
                c = noise(STEEL, 0.1)
                if face == 'up' or (j == 0 and face != 'down'):
                    c = mix(STEEL, (235, 238, 245), 0.5)     # shiny top edge
            elif m == 'hammer_face':
                c = mul(STEEL, 0.75)
            elif m in ('scarf', 'scarf_tail'):
                stripe = (j if m == 'scarf_tail' else i) % 2
                c = RED if stripe == 0 else STRIPE_W
                if m == 'scarf':
                    c = RED if (i // 1) % 3 else STRIPE_W
                if m == 'scarf_tail':
                    c = RED if j % 3 else STRIPE_W
                    if face == 'north' and j == h - 1 and i % 2 == 1:
                        c = CLEAR                               # fringe
                c = noise(c, 0.06)
            elif m.startswith('arm_'):
                # rows top->bottom: sleeve, (cuff box covers row 2), glove box covers 3-4, hand row 5
                c = noise(GREEN) if j < 3 else SKIN if j >= 5 else BROWN
                if face == 'down':
                    c = SKIN
                if face == 'up':
                    c = GREEN_DK
            elif m == 'cuff':
                c = noise(RED, 0.06)
                if face in ('north', 'south', 'east', 'west') and j == h - 1:
                    c = RED_DK
            elif m.startswith('glove_'):
                c = noise(BROWN, 0.08)
                if face in ('north', 'south', 'east', 'west') and j == h - 1 and i % 2 == 0:
                    c = SKIN                                    # finger tips poking out
                if face == 'down':
                    c = SKIN
            elif m == 'leg':
                c = RED if j % 2 == 0 else STRIPE_W
                c = noise(c, 0.05)
            elif m == 'boot':
                c = noise(BROWN, 0.08)
                if face in ('north', 'south', 'east', 'west') and j == 0:
                    c = BROWN_LT                                # turned-down cuff
                if face == 'down':
                    c = BROWN_DK
            elif m in ('toe', 'toe_curl'):
                c = noise(BROWN, 0.08)
                if face == 'down':
                    c = BROWN_DK
            elif m == 'bell':
                c = noise(GOLD, 0.12)
                if face in ('north', 'south', 'east', 'west') and j == h - 1:
                    c = GOLD_DK
                if face == 'up':
                    c = mul(GOLD, 1.1)
            elif m == 'band':
                c = RED if (i // 2) % 2 == 0 else STRIPE_W
                if face in ('up', 'down'):
                    c = RED if ((i + j) // 2) % 2 == 0 else STRIPE_W
                c = noise(c, 0.05)
            elif m == 'hat':
                c = noise(GREEN, 0.06)
                if rng.random() < 0.04:
                    c = GREEN_LT
                if face == 'down':
                    c = GREEN_DK
            put(i, j, c)


def head_px(face, i, j, w, h):
    """The head is 9 wide x 9 tall x 8 deep. North face columns run from Pip's right (+X)
    on the viewer's left to his left on the viewer's right; rows run top to bottom."""
    if face == 'up':
        return hair_px()
    if face == 'south':
        return hair_px()
    if face == 'down':
        return SKIN_SH
    if face in ('east', 'west'):
        front = (w - 1 - i) if face == 'east' else i          # 0 = the front edge
        if j <= 2 or front >= 3:
            return hair_px()
        if j <= 4 and front >= 2:
            return hair_px()
        return noise(SKIN, 0.04) if not (j == 6 and front == 0) else CHEEK
    # ---- the face (north)
    c = noise(SKIN, 0.03)
    if j <= 1:
        return hair_px()
    if j == 2 and i in (1, 2, 6, 7):
        return HAIR_DK                                         # eyebrows
    eye_cols = (1, 2, 6, 7)
    if 3 <= j <= 5 and i in eye_cols:
        left = i in (1, 6)
        if j == 3:
            return WHITE if left else EYE                      # sparkle
        if j == 4:
            return EYE if left else (WHITE if i in (2, 7) and False else EYE)
        return EYE_LT if left else EYE
    if j == 6:
        if i in (0, 1, 7, 8):
            return FRECKLE if (i + j) % 2 == 0 else CHEEK      # rosy, freckled cheeks
        if i == 4:
            return mix(SKIN, CHEEK, 0.3)
    if j == 7:
        if i in (2, 6):
            return MOUTH                                       # wide grin
        if i in (3, 5):
            return TOOTH
        if i == 4:
            return MOUTH                                       # little gap
        if i == 8:
            return mix(SKIN, SOOT, 0.55)
    if j == 8:
        if i in (3, 4, 5):
            return TONGUE if i == 4 else MOUTH
    if (i, j) in ((7, 7), (8, 6), (7, 8), (8, 8), (8, 5)):
        return mix(SKIN, SOOT, 0.45 + 0.2 * rng.random())      # soot smudge on the left cheek
    return c


# ============================================================================ ANIMATIONS
kf, seq, wave, merge, hold, anim = M.kf, M.seq, M.wave, M.merge, M.hold, M.anim
EYES_SHUT = (0, 0, -0.6)

anim('idle', 3.0, 'loop', {
    'body': wave('position', 3.0, 'y', 0.2, phase=math.pi / 2),
    'head': merge(wave('rotation', 3.0, 'x', 2, phase=1.0), wave('rotation', 3.0, 'z', 1.5, phase=0.4)),
    'arm_right': wave('rotation', 3.0, 'z', 2.5, phase=0.2),
    'arm_left': wave('rotation', 3.0, 'z', -2.5, phase=0.2),
    'hat_tip': wave('rotation', 3.0, 'z', 4, phase=1.4),
    'hat_bell': wave('rotation', 3.0, 'z', 8, phase=2.0),
    'scarf_tail': wave('rotation', 3.0, 'x', -3, phase=0.8),
    'ear_right': wave('rotation', 3.0, 'z', 3, phase=0.5, freq=2),
    'ear_left': wave('rotation', 3.0, 'z', -3, phase=0.5, freq=2),
})

WL = 0.7
anim('walk', WL, 'loop', {
    'leg_right': wave('rotation', WL, 'x', 32),
    'leg_left': wave('rotation', WL, 'x', -32),
    'arm_right': wave('rotation', WL, 'x', -28),
    'arm_left': wave('rotation', WL, 'x', 28),
    'body': merge(wave('position', WL, 'y', 0.5, phase=math.pi / 2, freq=2), wave('rotation', WL, 'y', 4)),
    'head': merge(wave('rotation', WL, 'x', 2.5, phase=1.2, freq=2), wave('rotation', WL, 'y', -4)),
    'hat_tip': wave('rotation', WL, 'z', 9, phase=1.6, freq=2),
    'hat_bell': wave('rotation', WL, 'z', 22, phase=2.4),
    'scarf_tail': wave('rotation', WL, 'x', -10, phase=1.0, freq=2, offset=(-6, 0, 0)),
    'ear_right': wave('rotation', WL, 'z', 5, freq=2),
    'ear_left': wave('rotation', WL, 'z', -5, freq=2),
})

RL = 0.42
anim('run', RL, 'loop', {
    'leg_right': wave('rotation', RL, 'x', 55),
    'leg_left': wave('rotation', RL, 'x', -55),
    'arm_right': wave('rotation', RL, 'x', -50, offset=(-10, 0, 0)),
    'arm_left': wave('rotation', RL, 'x', 50, offset=(-10, 0, 0)),
    'body': merge(wave('position', RL, 'y', 0.9, phase=math.pi / 2, freq=2), hold('rotation', RL, (8, 0, 0))),
    'head': hold('rotation', RL, (-8, 0, 0)),
    'hat_tip': wave('rotation', RL, 'z', 14, phase=1.6, freq=2, offset=(0, 0, -10)),
    'hat_bell': wave('rotation', RL, 'z', 30, phase=2.4),
    'scarf_tail': wave('rotation', RL, 'x', -12, freq=2, offset=(-25, 0, 0)),
})

anim('blink', 4.0, 'loop', {
    'eyelids': seq('position', [(0, (0, 0, 0)), (3.55, (0, 0, 0)), (3.6, EYES_SHUT), (3.75, EYES_SHUT), (3.8, (0, 0, 0)),
                                (4.0, (0, 0, 0))], interp='linear'),
})

anim('eyes_closed', 1.0, 'loop', {'eyelids': hold('position', 1.0, EYES_SHUT)})

# arm_right is on +X. Raising it overhead = big negative X; a side-to-side wave = Z.
WAVE_UP = (-150, 0, -10)
anim('wave', 1.6, 'once', {
    'arm_right': merge(seq('rotation', [(0, (0, 0, 0)), (0.25, WAVE_UP), (1.35, WAVE_UP), (1.6, (0, 0, 0))]),
                       seq('rotation', [(0, (0, 0, 0)), (0.3, (0, 0, 0)), (0.45, (0, 0, 22)), (0.65, (0, 0, -22)),
                                        (0.85, (0, 0, 22)), (1.05, (0, 0, -22)), (1.25, (0, 0, 0)), (1.6, (0, 0, 0))])),
    'head': seq('rotation', [(0, (0, 0, 0)), (0.3, (0, 0, -8)), (1.3, (0, 0, -8)), (1.6, (0, 0, 0))]),
    'body': seq('rotation', [(0, (0, 0, 0)), (0.3, (0, 0, -3)), (1.3, (0, 0, -3)), (1.6, (0, 0, 0))]),
    'hat_bell': seq('rotation', [(0, (0, 0, 0)), (0.45, (0, 0, 25)), (0.65, (0, 0, -25)), (0.85, (0, 0, 20)),
                                 (1.05, (0, 0, -20)), (1.6, (0, 0, 0))]),
})

anim('talk', 2.0, 'loop', {
    'head': merge(wave('rotation', 2.0, 'x', 4, freq=3), wave('rotation', 2.0, 'z', 3, phase=0.7)),
    'arm_right': merge(wave('rotation', 2.0, 'x', 14, phase=0.3, offset=(-35, 0, 0)), wave('rotation', 2.0, 'z', 6)),
    'arm_left': wave('rotation', 2.0, 'x', 10, phase=2.0, offset=(-20, 0, 0)),
    'hat_tip': wave('rotation', 2.0, 'z', 6, freq=3, phase=1),
    'hat_bell': wave('rotation', 2.0, 'z', 14, freq=3, phase=1.6),
})

ARMS_UP = (-165, 0, 0)
anim('cheer', 1.2, 'once', {
    'root': seq('position', [(0, (0, 0, 0)), (0.12, (0, -0.8, 0)), (0.35, (0, 4, 0)), (0.6, (0, 0, 0)), (0.7, (0, -0.5, 0)),
                             (0.9, (0, 0, 0)), (1.2, (0, 0, 0))]),
    'arm_right': seq('rotation', [(0, (0, 0, 0)), (0.3, (-160, 0, -25)), (0.9, (-160, 0, -25)), (1.2, (0, 0, 0))]),
    'arm_left': seq('rotation', [(0, (0, 0, 0)), (0.3, (-160, 0, 25)), (0.9, (-160, 0, 25)), (1.2, (0, 0, 0))]),
    'leg_right': seq('rotation', [(0, (0, 0, 0)), (0.35, (-25, 0, 0)), (0.6, (0, 0, 0))]),
    'leg_left': seq('rotation', [(0, (0, 0, 0)), (0.35, (15, 0, 0)), (0.6, (0, 0, 0))]),
    'head': seq('rotation', [(0, (0, 0, 0)), (0.35, (-14, 0, 0)), (0.9, (-6, 0, 0)), (1.2, (0, 0, 0))]),
    'hat_tip': seq('rotation', [(0, (0, 0, 0)), (0.35, (0, 0, -25)), (0.6, (0, 0, 18)), (0.85, (0, 0, -8)), (1.2, (0, 0, 0))]),
    'hat_bell': seq('rotation', [(0, (0, 0, 0)), (0.35, (0, 0, 40)), (0.6, (0, 0, -35)), (0.85, (0, 0, 20)), (1.2, (0, 0, 0))]),
    'eyelids': seq('position', [(0, (0, 0, 0)), (0.3, EYES_SHUT), (0.75, EYES_SHUT), (0.8, (0, 0, 0))], interp='linear'),
})

anim('point', 1.6, 'once', {
    'arm_right': seq('rotation', [(0, (0, 0, 0)), (0.25, (-88, 0, 0)), (1.3, (-88, 0, 0)), (1.6, (0, 0, 0))]),
    'head': seq('rotation', [(0, (0, 0, 0)), (0.25, (-4, -10, 0)), (1.3, (-4, -10, 0)), (1.6, (0, 0, 0))]),
    'body': seq('rotation', [(0, (0, 0, 0)), (0.25, (0, -6, 0)), (1.3, (0, -6, 0)), (1.6, (0, 0, 0))]),
})

anim('look_around', 3.2, 'once', {
    'head': seq('rotation', [(0, (0, 0, 0)), (0.5, (0, 40, 0)), (1.2, (0, 40, 0)), (1.8, (0, -40, 0)), (2.6, (0, -40, 0)),
                             (3.2, (0, 0, 0))]),
    'body': seq('rotation', [(0, (0, 0, 0)), (0.5, (0, 8, 0)), (1.2, (0, 8, 0)), (1.8, (0, -8, 0)), (2.6, (0, -8, 0)),
                             (3.2, (0, 0, 0))]),
    'arm_right': seq('rotation', [(0, (0, 0, 0)), (0.6, (-40, 0, -50)), (2.6, (-40, 0, -50)), (3.2, (0, 0, 0))]),
})

anim('tinker', 2.4, 'loop', {     # hammering at something on a workbench
    'arm_right': seq('rotation', [(0, (-60, 0, 0)), (0.3, (-105, 0, 0)), (0.45, (-50, 0, 0)), (0.6, (-60, 0, 0)),
                                  (0.9, (-105, 0, 0)), (1.05, (-50, 0, 0)), (1.2, (-60, 0, 0)), (2.4, (-60, 0, 0))]),
    'arm_left': hold('rotation', 2.4, (-45, 0, 10)),
    # the wrist flicks the hammer head down on each strike
    'hand_hammer': seq('rotation', [(0, (25, 0, 0)), (0.3, (5, 0, 0)), (0.45, (45, 0, 0)), (0.6, (25, 0, 0)),
                                    (0.9, (5, 0, 0)), (1.05, (45, 0, 0)), (1.2, (25, 0, 0)), (2.4, (25, 0, 0))]),
    'head': merge(hold('rotation', 2.4, (16, 0, 0)), wave('rotation', 2.4, 'z', 3)),
    'body': hold('rotation', 2.4, (6, 0, 0)),
    'hat_bell': seq('rotation', [(0, (0, 0, 0)), (0.45, (0, 0, 18)), (0.6, (0, 0, -12)), (1.05, (0, 0, 18)),
                                 (1.2, (0, 0, -12)), (2.4, (0, 0, 0))]),
})

anim('hurt_idle', 3.0, 'loop', {   # dazed after the sleigh crash: hand to the forehead
    'arm_right': hold('rotation', 3.0, (-130, 0, 32)),
    'head': merge(hold('rotation', 3.0, (10, 0, 0)), wave('rotation', 3.0, 'z', 5)),
    'body': merge(hold('rotation', 3.0, (5, 0, 0)), wave('rotation', 3.0, 'z', 2.5, phase=0.6)),
    'hat_tip': wave('rotation', 3.0, 'z', 6, phase=1.3),
    'eyelids': seq('position', [(0, (0, 0, -0.3)), (3.0, (0, 0, -0.3))], interp='linear'),
})

if __name__ == '__main__':
    img = M.build_texture(paint)
    M.write(HERE, img)
