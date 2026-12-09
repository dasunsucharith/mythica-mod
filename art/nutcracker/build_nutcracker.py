"""
Nutcracker Guard (Chapter 3): a wind-up wooden toy soldier, about 2.3 blocks tall, built by
Grandpa Tinker to guard Tinsel Hollow. Painted wood with a glossy finish: a tall black fur
busby with a gold band and a red-and-gold plume, a big square head with rosy cheeks, a lever
jaw that chomps (the nutcracker's bite), a red coat with gold buttons, epaulettes and white
cross belts, white gloves, a sabre shouldered upright, black boots and a brass wind-up key in
the back that turns while it's wound.

Variants share one model (bones hidden by the renderer):
  male    white beard and handlebar moustache
  female  white yarn hair with two braids, lashes, a red bow on the busby

    python art/nutcracker/build_nutcracker.py
    python tools/bbmodel_to_geckolib.py art/nutcracker/nutcracker.bbmodel nutcracker
"""
import math, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(HERE), 'lib'))
from cubegen import Model, clamp, mix, mul  # noqa: E402

M = Model('nutcracker', size=128, seed=1225)
bone, box = M.bone, M.box
ASSETS = os.path.join(HERE, '..', '..', 'src', 'main', 'resources', 'assets', 'mythica', 'textures', 'entity', 'nutcracker')

# ============================================================================ RIG
HIP = 13
NECK = 26
bone('root', None, (0, 0, 0))
bone('body', 'root', (0, HIP, 0))
bone('head', 'body', (0, NECK, 0))
bone('jaw', 'head', (0, NECK + 3, -3))
bone('beard', 'jaw', (0, NECK + 1, -5))
bone('moustache', 'head', (0, NECK + 4, -5.5))
bone('hair', 'head', (0, NECK + 8, 3))
bone('eyelids', 'head', (0, NECK + 6, -5.2))
bone('hat', 'head', (0, NECK + 10, 0))
bone('plume', 'hat', (5, NECK + 15, 0))
bone('bow', 'hat', (0, NECK + 11, -5.6))
bone('key', 'body', (0, 20.5, 3.2))
for side, sx in (('right', 1), ('left', -1)):
    bone(f'arm_{side}', 'body', (6.25 * sx, 25, 0))
    bone(f'leg_{side}', 'root', (2.5 * sx, HIP, 0))
bone('sabre', 'arm_right', (6.25, 14.5, -1))

# body
box('body', (-4.5, HIP, -3), (4.5, 17, 3), 'trousers')                   # hips
box('body', (-4.5, 17, -3), (4.5, NECK, 3), 'coat')                      # chest
box('body', (-4.9, 11, -3.4), (4.9, 17.5, 3.4), 'skirt')                 # coat skirt
box('body', (-4.75, 16.5, -3.25), (4.75, 18, 3.25), 'belt')
box('body', (-1, 16.25, -3.6), (1, 18.25, -3.2), 'buckle')
box('body', (-3.5, NECK - 1, -3.2), (3.5, NECK + 0.5, 3.2), 'collar')    # high gold collar

# head: a big square wooden block
box('head', (-5, NECK, -5), (5, NECK + 10, 5), 'head')
box('head', (-1, NECK + 4.5, -6.2), (1, NECK + 6.5, -4.9), 'nose')
box('eyelids', (-3.6, NECK + 5.8, -4.95), (-1.4, NECK + 7.6, -4.85), 'lid')
box('eyelids', (1.4, NECK + 5.8, -4.95), (3.6, NECK + 7.6, -4.85), 'lid')
box('jaw', (-3.5, NECK - 0.5, -5.6), (3.5, NECK + 3, -1), 'jaw')        # the lever jaw
box('head', (-3, NECK + 2.6, -5.05), (3, NECK + 3.2, -1.5), 'mouth_in')
for x in (-2.5, -1.25, 0, 1.25):
    box('jaw', (x, NECK + 3, -5.65), (x + 1, NECK + 3.6, -5.15), 'tooth')
box('moustache', (-4.5, NECK + 3.2, -5.8), (4.5, NECK + 4.6, -4.9), 'moustache')
box('moustache', (-5.5, NECK + 3.8, -5.7), (-4.5, NECK + 5.2, -4.9), 'moustache')
box('moustache', (4.5, NECK + 3.8, -5.7), (5.5, NECK + 5.2, -4.9), 'moustache', mirror=True)
box('beard', (-4, NECK - 4, -6), (4, NECK, -2.5), 'beard')
box('beard', (-5.2, NECK - 1, -5.6), (5.2, NECK + 3.2, -1), 'beard')
# female: yarn hair down the back and two braids
box('hair', (-5.3, NECK + 1, 1), (5.3, NECK + 10.2, 5.4), 'yarn')
box('hair', (-5.6, NECK + 3, -4), (-4.9, NECK + 10.2, 5.4), 'yarn')
box('hair', (4.9, NECK + 3, -4), (5.6, NECK + 10.2, 5.4), 'yarn', mirror=True)
box('hair', (-6.5, NECK - 4, -1.5), (-5, NECK + 3, 0), 'braid')
box('hair', (5, NECK - 4, -1.5), (6.5, NECK + 3, 0), 'braid')
box('hair', (-6.75, NECK - 5, -1.75), (-4.75, NECK - 3.5, 0.25), 'ribbon')
box('hair', (4.75, NECK - 5, -1.75), (6.75, NECK - 3.5, 0.25), 'ribbon')

# busby hat
box('hat', (-5.5, NECK + 10, -5.5), (5.5, NECK + 19, 5.5), 'busby')
box('hat', (-5.25, NECK + 19, -5.25), (5.25, NECK + 20, 5.25), 'busby_top')
box('hat', (-5.75, NECK + 9.5, -5.75), (5.75, NECK + 11.5, 5.75), 'hatband')
box('hat', (-2, NECK + 13, -6), (2, NECK + 17, -5.5), 'badge')
box('hat', (-5.4, NECK + 6, -4.6), (-5.0, NECK + 10, -3.6), 'strap')
box('hat', (5.0, NECK + 6, -4.6), (5.4, NECK + 10, -3.6), 'strap')
box('plume', (5.2, NECK + 14, -1), (7.2, NECK + 22, 1), 'plume')
box('plume', (5.4, NECK + 21.5, -1.5), (7.0, NECK + 24, 1.5), 'plume_tip')
box('bow', (-2.5, NECK + 11, -6.4), (2.5, NECK + 13, -5.6), 'bow')
box('bow', (-0.75, NECK + 10.5, -6.6), (0.75, NECK + 13.5, -5.6), 'bow_knot')

# wind-up key
box('key', (-0.5, 20, 3), (0.5, 21, 6), 'brass')
box('key', (-3.5, 18.5, 6), (-0.5, 22.5, 7), 'key_bow')
box('key', (0.5, 18.5, 6), (3.5, 22.5, 7), 'key_bow', mirror=True)

# arms: one stiff piece each, toy-soldier style
for side, sx in (('right', 1), ('left', -1)):
    m = sx < 0
    a, b = sorted((4.5 * sx, 8 * sx))
    box(f'arm_{side}', (a, 16.5, -1.75), (b, 25.5, 1.75), 'sleeve', mirror=m)
    a, b = sorted((4.25 * sx, 8.5 * sx))
    box(f'arm_{side}', (a, 24.5, -2.25), (b, 26.25, 2.25), 'epaulette', mirror=m)
    a, b = sorted((4.5 * sx, 8 * sx))
    box(f'arm_{side}', (a, 16.0, -2.0), (b, 17.5, 2.0), 'cuff', mirror=m)
    a, b = sorted((4.75 * sx, 7.75 * sx))
    box(f'arm_{side}', (a, 12.5, -1.5), (b, 16.0, 1.5), 'glove', mirror=m)
    a, b = sorted((0.25 * sx, 4.5 * sx))
    box(f'leg_{side}', (a, 6, -2), (b, HIP, 2), 'trousers', mirror=m)
    a, b = sorted((0.0 * sx, 4.75 * sx))
    box(f'leg_{side}', (a, 0, -2.25), (b, 6.5, 2.25), 'boot', mirror=m)
    box(f'leg_{side}', (a, 0, -3.75), (b, 2.25, -2.25), 'boot_toe', mirror=m)

# sabre, shouldered upright in the right glove
box('sabre', (5.25, 13.5, -3.25), (7.25, 14.5, 0.75), 'hilt_guard')
box('sabre', (5.75, 11.0, -1.5), (6.75, 13.5, -0.5), 'grip')
box('sabre', (5.9, 14.5, -1.4), (6.6, 31, -0.6), 'blade')
box('sabre', (5.9, 31, -1.2), (6.6, 32, -0.8), 'blade_tip')

# ============================================================================ TEXTURE
V = dict(kind='male')
rng = M.rng
PAL = {
    'male': dict(coat=(196, 30, 42), coat_dk=(140, 18, 30), trousers=(40, 66, 140), trousers_dk=(28, 46, 100),
                 skin=(246, 214, 182), cheek=(236, 120, 120), iris=(40, 74, 150)),
    'female': dict(coat=(36, 88, 176), coat_dk=(24, 60, 128), trousers=(236, 236, 240), trousers_dk=(196, 198, 210),
                   skin=(250, 222, 196), cheek=(240, 128, 140), iris=(40, 120, 70)),
}
GOLD = (246, 196, 48); GOLD_DK = (188, 132, 24); GOLD_LT = (255, 236, 140)
WHITE = (246, 246, 242); WHITE_DK = (208, 210, 214)
BLACK = (28, 28, 34); BLACK_LT = (58, 58, 68)
BRASS = (214, 168, 70); BRASS_DK = (150, 108, 38)
STEEL = (210, 220, 230); STEEL_DK = (140, 150, 166)
RED = (200, 30, 40); RED_DK = (140, 18, 28)
YARN = (250, 248, 240); YARN_DK = (220, 216, 204)
WOOD = (150, 96, 54)


def P():
    return PAL[V['kind']]


def noise(c, a=0.04):
    return mul(c, 1 - a / 2 + a * rng.random())


def gloss(c, i, j, w, h, face):
    """Painted-wood shine: a lighter top edge and a darker bottom edge on each side."""
    if face == 'up':
        return mul(c, 1.12)
    if face == 'down':
        return mul(c, 0.7)
    if j == 0:
        return mix(c, (255, 255, 255), 0.18)
    if j == h - 1:
        return mul(c, 0.82)
    return c


def paint(px, e, face, rect):
    u1, v1, u2, v2 = rect
    w, h = u2 - u1, v2 - v1
    m = e['mat']
    p = P()
    for j in range(h):
        for i in range(w):
            c = None
            if m == 'coat':
                c = gloss(p['coat'], i, j, w, h, face)
                if face == 'north':
                    # white cross belts (an X across the chest), gold buttons down the middle
                    d1 = abs((i - 0.5) - (j * (w - 1) / max(1, h - 1)))
                    d2 = abs((w - 1.5 - i) - (j * (w - 1) / max(1, h - 1)))
                    if d1 < 1.0 or d2 < 1.0:
                        c = WHITE if j % 4 else WHITE_DK
                    elif i == w // 2 and j % 2 == 1:
                        c = GOLD
                if face == 'south' and (abs(i - j * 0.9) < 1 or abs(w - 1 - i - j * 0.9) < 1):
                    c = WHITE
            elif m == 'skirt':
                c = gloss(p['coat_dk'] if face != 'north' else p['coat'], i, j, w, h, face)
                if face in ('north', 'south', 'east', 'west') and j == h - 1:
                    c = GOLD
                if face == 'north' and i == w // 2:
                    c = GOLD_DK                                   # the split at the front
                if face == 'up' or face == 'down':
                    c = None if 1 <= i <= w - 2 and 1 <= j <= h - 2 else p['coat_dk']
            elif m == 'trousers':
                c = gloss(p['trousers'], i, j, w, h, face)
                if face in ('east', 'west') and i == w // 2:
                    c = GOLD                                      # a gold stripe down the side
            elif m == 'belt':
                c = BLACK if j else BLACK_LT
            elif m == 'buckle':
                c = GOLD_LT if (i + j) % 3 == 0 else GOLD
            elif m == 'collar':
                c = GOLD if j else GOLD_LT
            elif m == 'head':
                c = head_px(face, i, j, w, h)
            elif m == 'nose':
                c = mix(p['skin'], p['cheek'], 0.35) if face == 'north' else p['skin']
                if face == 'north' and i == 0 and j == 0:
                    c = (255, 240, 230)
            elif m == 'lid':
                c = mul(p['skin'], 0.92)
            elif m == 'jaw':
                if face == 'north':
                    c = gloss(p['skin'], i, j, w, h, face)
                    if j >= h - 2 and 1 <= i <= w - 2:
                        c = mix(p['skin'], p['cheek'], 0.25)
                elif face == 'up':
                    c = (120, 36, 44)
                else:
                    c = mul(p['skin'], 0.9)
            elif m == 'mouth_in':
                c = (70, 20, 28)
            elif m == 'tooth':
                c = WHITE
            elif m == 'moustache' or m == 'beard':
                c = WHITE if (i * 3 + j * 5) % 7 else WHITE_DK
                if m == 'beard' and face == 'north' and j == h - 1 and i % 2:
                    c = None                                      # a wavy bottom edge
            elif m == 'yarn':
                c = YARN if (i + j * 2) % 5 else YARN_DK
                if face == 'north' and e['frm'][2] > 0:
                    c = YARN_DK
            elif m == 'braid':
                c = YARN if j % 2 == 0 else YARN_DK
            elif m in ('ribbon', 'bow', 'bow_knot'):
                c = RED if (i + j) % 4 else RED_DK
                if m == 'bow_knot':
                    c = RED_DK
            elif m == 'busby':
                c = BLACK if (i * 7 + j * 3) % 5 else BLACK_LT    # bearskin fur
            elif m == 'busby_top':
                c = BLACK_LT if (i + j) % 3 else BLACK
            elif m == 'hatband':
                c = GOLD if j else GOLD_LT
                if face in ('north', 'south', 'east', 'west') and i % 3 == 1 and j == 1:
                    c = GOLD_DK
            elif m == 'badge':
                edge = i in (0, w - 1) or j in (0, h - 1)
                c = GOLD_DK if edge else (RED if (i, j) in ((1, 1), (2, 2), (1, 2), (2, 1)) else GOLD)
            elif m == 'strap':
                c = GOLD_DK
            elif m == 'plume':
                c = RED if (j // 2) % 2 == 0 else RED_DK
            elif m == 'plume_tip':
                c = GOLD_LT if j % 2 else GOLD
            elif m == 'brass':
                c = BRASS
            elif m == 'key_bow':
                hole = face in ('north', 'south') and 1 <= i <= w - 2 and 1 <= j <= h - 2
                c = None if hole else (BRASS if (i + j) % 3 else BRASS_DK)
            elif m == 'sleeve':
                c = gloss(p['coat'], i, j, w, h, face)
            elif m == 'epaulette':
                c = GOLD if j < h - 1 else (GOLD_DK if i % 2 else None)
                if face == 'up':
                    c = GOLD_LT
            elif m == 'cuff':
                c = WHITE if j else WHITE_DK
            elif m == 'glove':
                c = WHITE if j else WHITE_DK
                if face == 'down':
                    c = WHITE_DK
            elif m == 'boot':
                c = gloss(BLACK, i, j, w, h, face)
                if j == 0 and face != 'down':
                    c = BLACK_LT
            elif m == 'boot_toe':
                c = gloss(BLACK, i, j, w, h, face)
                if face == 'up':
                    c = BLACK_LT
            elif m == 'hilt_guard':
                c = GOLD if (i + j) % 2 else GOLD_DK
            elif m == 'grip':
                c = (90, 40, 30) if j % 2 else (60, 24, 18)
            elif m == 'blade':
                c = STEEL if i == 0 or face in ('north', 'west') else STEEL_DK
            elif m == 'blade_tip':
                c = STEEL
            else:
                c = (255, 0, 255)
            px[u1 + i, v1 + j] = (0, 0, 0, 0) if c is None else clamp(noise(c, 0.03)[:3]) + (255,)


def head_px(face, i, j, w, h):
    """10 x 10 painted face: round eyes, black brows, rosy cheeks; the mouth is the jaw box."""
    p = P()
    c = gloss(p['skin'], i, j, w, h, face) if face != 'north' else p['skin']
    if face == 'south' or (face in ('east', 'west') and (i <= 3 if face == 'east' else i >= w - 4)):
        return YARN if (i + j * 2) % 5 else YARN_DK                  # white hair round the back
    if face != 'north':
        return c
    # eyes 2 wide x 2 tall at i 1..2 / 7..8, rows 3..4 (j counts down from the top)
    for ex in (1, 7):
        if ex <= i <= ex + 1 and 3 <= j <= 4:
            if j == 3:
                return (255, 255, 255) if i == ex else p['iris']
            return (20, 20, 30) if i == ex + 1 else p['iris']
        if ex <= i <= ex + 1 and j == 2:
            return BLACK if V['kind'] == 'male' else mul(p['skin'], 0.85)       # brows
    if V['kind'] == 'female' and j == 2 and i in (0, 3, 6, 9):
        return BLACK                                                   # lashes
    if j in (5, 6) and i in (0, 1, 8, 9):
        return p['cheek']
    if j == 0:
        return mix(p['skin'], (255, 255, 255), 0.2)
    return c


# ============================================================================ ANIMATIONS
kf, seq, wave, merge, hold, anim = M.kf, M.seq, M.wave, M.merge, M.hold, M.anim
Z = (0, 0, 0)
LIDS_SHUT = (0, 0, -0.2)
ARM_R = (0, 0, 2)
ARM_L = (0, 0, -2)

anim('idle', 3.0, 'loop', {
    'body': wave('position', 3.0, 'y', 0.15),
    'head': seq('rotation', [(0, Z), (1.2, Z), (1.3, (0, 12, 0)), (2.0, (0, 12, 0)), (2.1, Z), (3.0, Z)], interp='linear'),
    'arm_right': hold('rotation', 3.0, ARM_R),
    'arm_left': hold('rotation', 3.0, ARM_L),
})

WL = 1.0     # a stiff-legged toy march
anim('walk', WL, 'loop', {
    'leg_right': wave('rotation', WL, 'x', 28),
    'leg_left': wave('rotation', WL, 'x', -28),
    'arm_left': merge(hold('rotation', WL, ARM_L), wave('rotation', WL, 'x', 26)),
    'arm_right': hold('rotation', WL, ARM_R),
    'body': wave('position', WL, 'y', 0.5, freq=2),
    'head': wave('rotation', WL, 'z', 2),
})

anim('key_spin', 1.0, 'loop', {
    'key': seq('rotation', [(0, Z), (0.5, (0, 0, 180)), (1.0, (0, 0, 360))], interp='linear'),
})

anim('blink', 5.0, 'loop', {
    'eyelids': seq('position', [(0, Z), (4.4, Z), (4.45, LIDS_SHUT), (4.6, LIDS_SHUT), (4.65, Z), (5.0, Z)], interp='linear'),
})

anim('chomp', 0.6, 'once', {      # the nutcracker's bite: the lever jaw snaps up and down twice
    'jaw': seq('position', [(0, Z), (0.1, (0, -2.5, 0)), (0.2, Z), (0.3, (0, -2.5, 0)), (0.4, Z), (0.6, Z)], interp='linear'),
    'head': seq('rotation', [(0, Z), (0.1, (-8, 0, 0)), (0.2, (6, 0, 0)), (0.3, (-8, 0, 0)), (0.4, (6, 0, 0)), (0.6, Z)]),
})

anim('attack', 0.9, 'once', {     # sabre slash (hit at 0.45 s)
    'arm_right': seq('rotation', [(0, ARM_R), (0.3, (-160, 0, 10)), (0.45, (-40, 0, -10)), (0.7, (-40, 0, -10)), (0.9, ARM_R)]),
    'body': seq('rotation', [(0, Z), (0.3, (0, -15, 0)), (0.45, (8, 20, 0)), (0.9, Z)]),
    'jaw': seq('position', [(0, Z), (0.3, (0, -2, 0)), (0.6, (0, -2, 0)), (0.7, Z)], interp='linear'),
})

anim('salute', 1.6, 'once', {
    'arm_left': seq('rotation', [(0, ARM_L), (0.25, (-150, -20, 30)), (1.3, (-150, -20, 30)), (1.6, ARM_L)], interp='linear'),
    'leg_right': seq('rotation', [(0, Z), (0.15, (-20, 0, 0)), (0.25, Z)], interp='linear'),     # heel click
    'body': seq('position', [(0, Z), (0.15, (0, 0.6, 0)), (0.25, Z)], interp='linear'),
})

anim('wind_down', 1.6, 'once', {  # the key stops and the soldier slumps (then holds 'dormant')
    'key': seq('rotation', [(0, Z), (0.8, (0, 0, 120)), (1.2, (0, 0, 150))]),
    'body': seq('rotation', [(0, Z), (0.4, (4, 0, 0)), (0.8, (2, 0, 0)), (1.2, (14, 0, 3)), (1.6, (14, 0, 3))]),
    'head': seq('rotation', [(0, Z), (0.8, (6, 0, 0)), (1.2, (22, 0, -6)), (1.6, (22, 0, -6))]),
    'arm_right': seq('rotation', [(0, ARM_R), (1.2, (8, 0, 6)), (1.6, (8, 0, 6))]),
    'arm_left': seq('rotation', [(0, ARM_L), (1.2, (10, 0, -6)), (1.6, (10, 0, -6))]),
    'eyelids': seq('position', [(0, Z), (1.0, Z), (1.3, LIDS_SHUT), (1.6, LIDS_SHUT)], interp='linear'),
})

anim('dormant', 2.0, 'loop', {
    'body': hold('rotation', 2.0, (14, 0, 3)),
    'head': hold('rotation', 2.0, (22, 0, -6)),
    'arm_right': hold('rotation', 2.0, (8, 0, 6)),
    'arm_left': hold('rotation', 2.0, (10, 0, -6)),
    'eyelids': hold('position', 2.0, LIDS_SHUT),
})

anim('wake', 2.0, 'once', {       # the key spins up, it jerks upright, hat wobbles, salute-ready
    'key': seq('rotation', [(0, Z), (1.0, (0, 0, 720)), (1.2, (0, 0, 760))]),
    'body': seq('rotation', [(0, (14, 0, 3)), (0.9, (14, 0, 3)), (1.05, (-8, 0, 0)), (1.25, (3, 0, 0)), (1.45, Z), (2.0, Z)]),
    'head': seq('rotation', [(0, (22, 0, -6)), (0.9, (22, 0, -6)), (1.05, (-10, 0, 0)), (1.3, (0, -15, 0)), (1.5, (0, 15, 0)),
                             (1.7, Z), (2.0, Z)]),
    'hat': seq('rotation', [(0, Z), (1.05, Z), (1.2, (0, 0, 10)), (1.35, (0, 0, -7)), (1.5, (0, 0, 3)), (1.65, Z), (2.0, Z)]),
    'arm_right': seq('rotation', [(0, (8, 0, 6)), (1.0, (8, 0, 6)), (1.1, ARM_R), (2.0, ARM_R)]),
    'arm_left': seq('rotation', [(0, (10, 0, -6)), (1.0, (10, 0, -6)), (1.1, ARM_L), (2.0, ARM_L)]),
    'eyelids': seq('position', [(0, LIDS_SHUT), (1.0, LIDS_SHUT), (1.05, Z), (2.0, Z)], interp='linear'),
    'jaw': seq('position', [(0, Z), (1.1, Z), (1.2, (0, -2.5, 0)), (1.3, Z), (2.0, Z)], interp='linear'),
})

anim('cheer', 1.4, 'once', {      # sabre raised high after a wave is beaten
    'arm_right': seq('rotation', [(0, ARM_R), (0.25, (-170, 0, -10)), (1.1, (-170, 0, -10)), (1.4, ARM_R)]),
    'body': seq('position', [(0, Z), (0.25, (0, 1.5, 0)), (0.45, Z), (0.65, (0, 1.5, 0)), (0.85, Z), (1.4, Z)]),
    'jaw': seq('position', [(0, Z), (0.25, (0, -2.5, 0)), (1.1, (0, -2.5, 0)), (1.4, Z)], interp='linear'),
})


# ============================================================================ OUTPUT
OPTIONAL = {'beard', 'moustache', 'hair', 'bow'}
SHOW = {'male': {'beard', 'moustache'}, 'female': {'hair', 'bow'}}


def texture(kind):
    V['kind'] = kind
    return M.build_texture(paint)


if __name__ == '__main__':
    os.makedirs(ASSETS, exist_ok=True)
    M.write(HERE, texture('male'))
    for kind in ('male', 'female'):
        texture(kind).save(os.path.join(ASSETS, f'{kind}.png'))
    prev = os.path.join(HERE, 'previews')
    os.makedirs(prev, exist_ok=True)
    every = list(M.elems)
    for name, shown in SHOW.items():
        M.elems = [e for e in every if e['bone'] not in OPTIONAL or e['bone'] in shown]
        img = texture(name)
        base = M.name
        M.name = f'nutcracker_{name}'
        M.write(prev, img)
        M.name = base
    M.elems = every
    print('nutcracker written')
