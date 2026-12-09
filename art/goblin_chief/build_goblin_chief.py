"""
Goblin Chief (Chapter 3 mini-boss): the Frost Goblins' boss, about 2.4 blocks tall and twice as
wide as a goblin. Same icy blue-grey skin, yellow eyes and huge icicle ears as his goblins, but
pot-bellied and pompous: a crooked crown of bent gold tinsel set with stolen Christmas baubles,
an eyepatch cut from a gingerbread cookie, a gold tooth in an underbite grin, a stolen Santa-red
velvet cloak with a white fur collar, a stretched purple tunic with a giant jingle-bell buckle,
a bandolier of glowing snow bombs, and a club made from a frozen candy cane with ice spikes.
His left hand can hold a snow bomb ('held_bomb', shown by the renderer while throwing).

    python art/goblin_chief/build_goblin_chief.py
    python tools/bbmodel_to_geckolib.py art/goblin_chief/goblin_chief.bbmodel goblin_chief
"""
import math, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(HERE), 'lib'))
from cubegen import Model, clamp, mix, mul  # noqa: E402

M = Model('goblin_chief', size=256, seed=3113)
bone, box = M.bone, M.box
ASSETS = os.path.join(HERE, '..', '..', 'src', 'main', 'resources', 'assets', 'mythica', 'textures', 'entity')

# ============================================================================ RIG
HIP = 9
NECK = 28
bone('root', None, (0, 0, 0))
bone('body', 'root', (0, HIP, 0))
bone('belly', 'body', (0, 17, -4))
bone('head', 'body', (0, NECK, -2))
bone('jaw', 'head', (0, NECK + 3, -4))
bone('eyelid', 'head', (-3.5, NECK + 8, -11))
bone('ear_right', 'head', (7, NECK + 8, -4))
bone('ear_left', 'head', (-7, NECK + 8, -4))
bone('crown', 'head', (0, NECK + 13, -4))
bone('cloak', 'body', (0, NECK, 5))
for side, sx in (('right', 1), ('left', -1)):
    bone(f'arm_{side}', 'body', (10 * sx, NECK - 1, 0))
    bone(f'forearm_{side}', f'arm_{side}', (11 * sx, 18, 0))
    bone(f'leg_{side}', 'root', (4.5 * sx, HIP, 0))
bone('club', 'forearm_right', (11, 8, -2))
bone('held_bomb', 'forearm_left', (-11, 7, -2))

# legs: short and stubby with big clawed feet
for side, sx in (('right', 1), ('left', -1)):
    m = sx < 0
    a, b = sorted((1.5 * sx, 7.5 * sx))
    box(f'leg_{side}', (a, 3, -3), (b, HIP + 1, 3), 'trousers', mirror=m)
    a, b = sorted((1.25 * sx, 7.75 * sx))
    box(f'leg_{side}', (a, 3, -3.25), (b, 5.5, 3.25), 'wrap', mirror=m)
    a, b = sorted((1 * sx, 8 * sx))
    box(f'leg_{side}', (a, 0, -7), (b, 3, 3), 'foot', mirror=m)
    for k in range(3):
        cx = 1.5 + k * 2.3
        a, b = sorted((cx * sx, (cx + 1.4) * sx))
        box(f'leg_{side}', (a, 0, -8.2), (b, 1.5, -7), 'claw')

# body: a big round belly under a stretched tunic
box('body', (-9, HIP, -6), (9, NECK, 6), 'tunic')
box('belly', (-8, 11, -9), (8, 25, -6), 'belly')
box('belly', (-6, 13, -10.5), (6, 23, -9), 'belly')
box('body', (-9.4, 13.5, -9.4), (9.4, 16, 6.4), 'belt')
box('belly', (-2.5, 12.5, -11.75), (2.5, 17, -10.25), 'bell')
box('belly', (-0.75, 11.75, -12), (0.75, 12.5, -11), 'bell_dark')
# snow bombs hanging off the belt, and the belt stretched round the belly
box('belly', (-6.4, 13.5, -10.9), (6.4, 16, -10.4), 'belt')
for cx in (-7.75, -4.5, 4.5, 7.75):
    box('belly', (cx - 1.4, 12.25, -12.4), (cx + 1.4, 15.05, -9.6), 'bomb')
    box('belly', (cx - 0.4, 15.05, -11.4), (cx + 0.4, 16, -10.6), 'fuse')
# fur collar and cloak
box('body', (-10, NECK - 2.5, -7), (10, NECK + 1.5, 7), 'fur')
box('cloak', (-9.5, 6, 5.5), (9.5, NECK - 1, 8.5), 'cloak')
box('cloak', (-9.75, 5, 5.25), (9.75, 7.5, 8.75), 'fur')

# head: wide and lumpy, long drooping nose, underbite
box('head', (-7, NECK, -11), (7, NECK + 13, 2), 'head')
box('head', (-1.75, NECK + 4, -14.5), (1.75, NECK + 8, -11), 'nose')
box('head', (-1.25, NECK + 2.5, -16), (1.25, NECK + 5, -13.5), 'nose_tip')
box('head', (-6, NECK + 8.5, -11.6), (-1, NECK + 10, -10.8), 'brow')
box('head', (1, NECK + 8.5, -11.6), (6, NECK + 10, -10.8), 'brow')
box('head', (1.25, NECK + 5, -11.5), (5.75, NECK + 9.5, -10.8), 'patch')                   # gingerbread eyepatch
box('head', (-7.1, NECK + 9.2, -11.2), (7.1, NECK + 10, -10.9), 'patch_cord')
box('eyelid', (-5.25, NECK + 5.5, -10.98), (-1.75, NECK + 8.5, -10.9), 'lid')
box('jaw', (-6.5, NECK - 1.5, -12.5), (6.5, NECK + 3, -3), 'jaw')
for x, tall, mat in ((-5, 3, 'fang'), (-2.25, 1.8, 'tooth'), (0.75, 1.8, 'gold_tooth'), (3.75, 3, 'fang')):
    box('jaw', (x, NECK + 3, -12.6), (x + 1.25, NECK + 3 + tall, -11.6), mat)
box('head', (-6, NECK + 2.5, -11.05), (6, NECK + 4, -9), 'mouth_in')

# ears: huge and drooping, with icicles hanging off the tips
for side, sx in (('right', 1), ('left', -1)):
    m = sx < 0
    a, b = sorted((7 * sx, 17 * sx))
    box(f'ear_{side}', (a, NECK + 6, -5.5), (b, NECK + 11, -3.5), 'ear', rot=('z', -14 * sx), origin=[7 * sx, NECK + 8, -4.5], mirror=m)
    a, b = sorted((15 * sx, 16.5 * sx))
    box(f'ear_{side}', (a, NECK + 2.5, -5), (b, NECK + 6, -4), 'icicle', rot=('z', -14 * sx), origin=[7 * sx, NECK + 8, -4.5])
    a, b = sorted((11.5 * sx, 12.75 * sx))
    box(f'ear_{side}', (a, NECK + 3.5, -5), (b, NECK + 6.5, -4), 'icicle', rot=('z', -14 * sx), origin=[7 * sx, NECK + 8, -4.5])

# crown of bent tinsel with stolen baubles, set crooked
box('crown', (-5.5, NECK + 13, -9), (5.5, NECK + 15.5, 0), 'crown', rot=('z', 8), origin=[0, NECK + 13, -4.5])
for (x, z) in ((-5.5, -9), (-0.75, -9), (4, -9), (-5.5, -1), (4, -1)):
    box('crown', (x, NECK + 15.5, z), (x + 1.5, NECK + 18, z + 1), 'crown_point', rot=('z', 8), origin=[0, NECK + 13, -4.5])
for (x, mat) in ((-3.5, 'bauble_red'), (1.5, 'bauble_green')):
    box('crown', (x, NECK + 13.5, -9.6), (x + 2, NECK + 15.5, -8.6), mat, rot=('z', 8), origin=[0, NECK + 13, -4.5])

# arms: long, thick, knuckles near the knees
for side, sx in (('right', 1), ('left', -1)):
    m = sx < 0
    a, b = sorted((8.5 * sx, 13.5 * sx))
    box(f'arm_{side}', (a, 17, -2.5), (b, NECK, 2.5), 'sleeve', mirror=m)
    a, b = sorted((8.25 * sx, 13.75 * sx))
    box(f'arm_{side}', (a, NECK - 3, -3), (b, NECK + 0.5, 3), 'fur')
    a, b = sorted((9 * sx, 13 * sx))
    box(f'forearm_{side}', (a, 9, -2), (b, 18, 2), 'skin_box', mirror=m)
    a, b = sorted((8.75 * sx, 13.25 * sx))
    box(f'forearm_{side}', (a, 13, -2.25), (b, 15, 2.25), 'wrap', mirror=m)
    a, b = sorted((8.5 * sx, 13.5 * sx))
    box(f'forearm_{side}', (a, 4.5, -3), (b, 9.5, 3), 'hand', mirror=m)
    for k in range(3):
        cx = 8.9 + k * 1.6
        a, b = sorted((cx * sx, (cx + 1.1) * sx))
        box(f'forearm_{side}', (a, 3.5, -3.6), (b, 5, -2.8), 'claw')

# candy-cane club, held upright in front of the right fist
box('club', (10, 4, -5), (12, 10, -3), 'grip')
box('club', (9.5, 10, -5.5), (12.5, 25, -2.5), 'cane')
box('club', (8.5, 24, -6.5), (13.5, 29, -1.5), 'cane_top')
box('club', (9.75, 29, -5.25), (12.25, 31, -2.75), 'ice')
for (x1, y1, z1, x2, y2, z2) in ((7.5, 25.5, -4.5, 8.5, 27, -3.5), (13.5, 25.5, -4.5, 14.5, 27, -3.5),
                                (10.5, 25.5, -7.5, 11.5, 27, -6.5), (10.5, 31, -4.5, 11.5, 33, -3.5)):
    box('club', (x1, y1, z1), (x2, y2, z2), 'ice')
# a snow bomb in the left fist (throwing only)
box('held_bomb', (-13.25, 6, -6.5), (-8.75, 10.5, -2), 'bomb')
box('held_bomb', (-11.5, 10.5, -4.75), (-10.5, 12, -3.75), 'fuse')

# ============================================================================ TEXTURE
rng = M.rng
SKIN = (132, 150, 178); SKIN_DK = (98, 112, 142); SKIN_LT = (160, 176, 200)
FROST = (226, 242, 250); CYAN = (150, 214, 236); CYAN_DK = (104, 176, 206)
PURPLE = (94, 64, 116); PURPLE_DK = (64, 42, 82); PURPLE_LT = (118, 86, 140)
VELVET = (176, 26, 40); VELVET_DK = (118, 14, 28); VELVET_LT = (214, 54, 64)
FUR = (244, 244, 240); FUR_DK = (206, 210, 214)
GOLD = (246, 196, 48); GOLD_DK = (188, 132, 24); GOLD_LT = (255, 238, 150)
LEATHER = (98, 62, 36); LEATHER_DK = (68, 42, 24)
RAG = (112, 88, 64); RAG_DK = (84, 64, 46)
YELLOW = (252, 224, 44); PUPIL = (20, 16, 20)
MOUTH = (44, 24, 44); TOOTH = (238, 232, 212)
GINGER = (186, 112, 52); GINGER_DK = (140, 78, 32); ICING = (250, 250, 250)
EAR_IN = (128, 98, 140)
BOMB = (210, 236, 250); BOMB_DK = (150, 196, 226); BOMB_GLOW = (120, 220, 255)
CANE_R = (208, 30, 40); CANE_W = (250, 246, 240)


def noise(c, a=0.05):
    return mul(c, 1 - a / 2 + a * rng.random())


def skin(i, j, face):
    c = SKIN
    if (i * 5 + j * 3) % 9 == 0:
        c = SKIN_DK
    elif (i * 3 + j * 7) % 11 == 0:
        c = SKIN_LT
    if face == 'down':
        c = SKIN_DK
    return noise(c, 0.04)


def shade(c, j, h, face):
    if face == 'up':
        return mul(c, 1.1)
    if face == 'down':
        return mul(c, 0.72)
    return mul(c, 1.0 - 0.18 * j / max(1, h - 1))


def paint(px, e, face, rect):
    u1, v1, u2, v2 = rect
    w, h = u2 - u1, v2 - v1
    m = e['mat']
    for j in range(h):
        for i in range(w):
            c = None
            if m in ('skin_box', 'nose', 'nose_tip'):
                c = skin(i, j, face)
                if m == 'nose_tip' and face == 'north' and j == 0 and i == 0:
                    c = FROST
                if m == 'skin_box' and face in ('north', 'east', 'west') and (i * 7 + j * 3) % 13 == 0:
                    c = CYAN                                       # frost crystals on the forearms
            elif m == 'head':
                c = head_px(face, i, j, w, h)
            elif m == 'brow':
                c = SKIN_DK
            elif m == 'patch':
                edge = i in (0, w - 1) or j in (0, h - 1)
                c = GINGER_DK if edge else GINGER
                if face == 'north' and not edge and (i + j) % 3 == 0:
                    c = ICING                                      # icing squiggle
            elif m == 'patch_cord':
                c = LEATHER_DK
            elif m == 'lid':
                c = SKIN_DK
            elif m == 'jaw':
                if face == 'up':
                    c = MOUTH if 1 <= i <= w - 2 and j <= h - 3 else skin(i, j, face)
                else:
                    c = skin(i, j, face)
                    if face == 'north' and j == h - 1:
                        c = SKIN_DK
                    if face == 'north' and j == 0 and 1 <= i <= w - 2:
                        c = (88, 60, 90)                            # lip
            elif m == 'mouth_in':
                c = MOUTH
            elif m in ('tooth', 'fang'):
                c = TOOTH if j < h - 1 else mul(TOOTH, 0.85)
            elif m == 'gold_tooth':
                c = GOLD_LT if (i + j) % 2 == 0 else GOLD
            elif m == 'ear':
                c = skin(i, j, face)
                if face in ('north', 'south') and 1 <= j <= h - 2 and 1 <= i <= w - 3:
                    c = EAR_IN if face == 'north' else SKIN_DK
                if face == 'up' and (i % 3 == 0):
                    c = FROST
            elif m == 'icicle':
                c = FROST if j < h // 2 else CYAN
                if j == h - 1:
                    c = CYAN_DK
            elif m == 'crown':
                c = GOLD if (i + j) % 3 else GOLD_LT
                if face in ('north', 'south', 'east', 'west') and j == h - 1:
                    c = GOLD_DK
                if face in ('north', 'south', 'east', 'west') and (i * 3 + j) % 5 == 0:
                    c = GOLD_DK                                    # dents in the tinsel
            elif m == 'crown_point':
                c = GOLD_LT if j == 0 else GOLD
            elif m == 'bauble_red':
                c = VELVET_LT if (i, j) == (0, 0) else (220, 30, 40)
            elif m == 'bauble_green':
                c = (150, 240, 160) if (i, j) == (0, 0) else (40, 160, 70)
            elif m == 'tunic':
                c = shade(PURPLE, j, h, face)
                if (i * 7 + j * 5) % 17 == 0:
                    c = PURPLE_DK
                if face == 'north' and 3 <= i <= 6 and 4 <= j <= 7:
                    c = (158, 138, 116) if (i + j) % 2 else (126, 108, 90)   # a patch
            elif m == 'belly':
                c = shade(PURPLE_LT, j, h, face)
                if face == 'north' and (i * 5 + j * 3) % 13 == 0:
                    c = PURPLE                                     # stretched seams
                if face == 'north' and e['frm'][2] < -10 and 4 <= i <= 6 and 6 <= j <= 7:
                    c = SKIN                                       # a hole: belly button showing
            elif m == 'belt':
                c = LEATHER if j not in (0, h - 1) else LEATHER_DK
            elif m == 'bell':
                c = GOLD if (i + j) % 4 else GOLD_LT
                if face == 'north' and j == h // 2:
                    c = GOLD_DK
            elif m == 'bell_dark':
                c = (40, 30, 10)
            elif m == 'strap':
                c = LEATHER if j % 3 else LEATHER_DK
            elif m == 'bomb':
                c = BOMB if (i + j) % 3 else BOMB_DK
                if (i, j) == (1, 1):
                    c = BOMB_GLOW
                if face == 'up' and (i, j) == (w // 2, h // 2):
                    c = (60, 60, 70)
            elif m == 'fuse':
                c = (60, 60, 70) if j else (255, 170, 60)
            elif m == 'fur':
                c = FUR if (i * 3 + j * 5) % 7 else FUR_DK
                if face == 'down':
                    c = FUR_DK
            elif m == 'cloak':
                c = shade(VELVET, j, h, face)
                if face == 'south' and i % 4 == 0:
                    c = VELVET_DK                                  # folds
                if face == 'south' and (i * 5 + j * 7) % 23 == 0:
                    c = VELVET_LT
                if face == 'north':
                    c = VELVET_DK
            elif m == 'sleeve':
                c = shade(PURPLE, j, h, face)
                if j == h - 1:
                    c = None if i % 2 else PURPLE_DK               # ragged hem
            elif m == 'wrap':
                c = RAG if (i + j) % 3 else RAG_DK
            elif m == 'trousers':
                c = shade(RAG, j, h, face)
                if (i * 3 + j) % 7 == 0:
                    c = RAG_DK
            elif m == 'hand':
                c = skin(i, j, face)
                if face == 'north' and i in (1, 3) and j >= 2:
                    c = SKIN_DK
            elif m == 'foot':
                c = skin(i, j, face)
            elif m == 'claw':
                c = TOOTH if face != 'down' else mul(TOOTH, 0.8)
            elif m == 'grip':
                c = LEATHER if j % 2 else LEATHER_DK
            elif m in ('cane', 'cane_top'):
                band = ((j + (i if face in ('north', 'south') else w - i)) // 2) % 3
                c = CANE_R if band == 0 else CANE_W
                if face == 'up':
                    c = CANE_W
                if (i * 5 + j * 3) % 11 == 0:
                    c = mix(c, CYAN, 0.5)                          # frost
            elif m == 'ice':
                c = FROST if (i + j) % 2 else CYAN
            else:
                c = (255, 0, 255)
            px[u1 + i, v1 + j] = (0, 0, 0, 0) if c is None else clamp(c[:3]) + (255,)


def head_px(face, i, j, w, h):
    """14 x 13 face: navy hair tufts on top, one big yellow eye (the other is patched)."""
    if face == 'up':
        return (44, 54, 98) if (i + j) % 3 else (66, 78, 128)
    if face != 'north':
        if j <= 2:
            return (44, 54, 98) if (i + j) % 3 else (30, 36, 70)   # hair
        return skin(i, j, face)
    if j <= 1 or (j == 2 and i % 3 != 1):
        return (44, 54, 98) if (i + j) % 3 else (30, 36, 70)
    # the good eye (his left, -X): 4 wide x 3 tall, i 8..11 / rows 5..7
    if 8 <= i <= 11 and 5 <= j <= 7:
        li, lj = i - 8, j - 5
        if li == 1:
            return PUPIL                                           # a slit pupil
        if (li, lj) == (2, 0):
            return (255, 255, 200)
        return YELLOW if lj < 2 else (212, 168, 20)
    return skin(i, j, face)


# ============================================================================ ANIMATIONS
kf, seq, wave, merge, hold, anim = M.kf, M.seq, M.wave, M.merge, M.hold, M.anim
Z = (0, 0, 0)
LID_SHUT = (0, 0, -0.3)

anim('idle', 3.0, 'loop', {
    'belly': wave('position', 3.0, 'z', -0.4),
    'body': wave('position', 3.0, 'y', 0.3),
    'head': merge(hold('rotation', 3.0, (-6, 0, 0)), wave('rotation', 3.0, 'y', 8, phase=1.0)),
    'arm_right': hold('rotation', 3.0, (-10, 0, 6)),
    'arm_left': merge(hold('rotation', 3.0, (-4, 0, -8)), wave('rotation', 3.0, 'x', 3)),
    'cloak': wave('rotation', 3.0, 'x', -3, offset=(-4, 0, 0)),
    'ear_right': wave('rotation', 3.0, 'z', 4),
    'ear_left': wave('rotation', 3.0, 'z', -4, phase=0.5),
})

WL = 1.2      # a swaggering waddle
anim('walk', WL, 'loop', {
    'leg_right': wave('rotation', WL, 'x', 24),
    'leg_left': wave('rotation', WL, 'x', -24),
    'body': merge(wave('rotation', WL, 'z', 6), wave('position', WL, 'y', 0.8, freq=2)),
    'arm_right': merge(hold('rotation', WL, (-10, 0, 6)), wave('rotation', WL, 'x', -12)),
    'arm_left': merge(hold('rotation', WL, (-4, 0, -8)), wave('rotation', WL, 'x', 16)),
    'head': wave('rotation', WL, 'z', -5),
    'belly': wave('position', WL, 'y', -0.5, freq=2),
    'cloak': wave('rotation', WL, 'x', -5, offset=(-8, 0, 0), freq=2),
})

anim('blink', 4.0, 'loop', {
    'eyelid': seq('position', [(0, Z), (3.5, Z), (3.55, LID_SHUT), (3.7, LID_SHUT), (3.75, Z), (4.0, Z)], interp='linear'),
})

anim('throw', 1.4, 'once', {      # a snow bomb from the bandolier, lobbed overhand (release 0.85 s)
    'arm_left': seq('rotation', [(0, (-4, 0, -8)), (0.35, (-20, 0, -30)), (0.7, (-170, 0, -20)), (0.85, (-60, 0, -10)),
                                 (1.4, (-4, 0, -8))]),
    'forearm_left': seq('rotation', [(0, Z), (0.35, (-60, 0, 0)), (0.7, (-40, 0, 0)), (0.85, Z), (1.4, Z)]),
    'body': seq('rotation', [(0, Z), (0.7, (-10, 20, 0)), (0.85, (12, -15, 0)), (1.4, Z)]),
    'jaw': seq('position', [(0, Z), (0.7, Z), (0.85, (0, -1.5, 0)), (1.2, (0, -1.5, 0)), (1.4, Z)], interp='linear'),
})

anim('smash', 1.6, 'once', {      # club up over his head and down (hit at 0.9 s)
    'arm_right': seq('rotation', [(0, (-10, 0, 6)), (0.6, (-175, 0, 0)), (0.9, (-50, 0, -10)), (1.3, (-50, 0, -10)), (1.6, (-10, 0, 6))]),
    'forearm_right': seq('rotation', [(0, Z), (0.6, (-30, 0, 0)), (0.9, Z), (1.6, Z)]),
    'arm_left': seq('rotation', [(0, (-4, 0, -8)), (0.6, (-40, 0, -30)), (0.9, (-10, 0, -10)), (1.6, (-4, 0, -8))]),
    'body': seq('rotation', [(0, Z), (0.6, (-15, 0, 0)), (0.9, (25, 0, 0)), (1.3, (25, 0, 0)), (1.6, Z)]),
    'head': seq('rotation', [(0, (-6, 0, 0)), (0.6, (-20, 0, 0)), (0.9, (-25, 0, 0)), (1.6, (-6, 0, 0))]),
    'jaw': seq('position', [(0, Z), (0.6, (0, -2, 0)), (1.1, (0, -2, 0)), (1.3, Z)], interp='linear'),
})

anim('summon', 2.0, 'once', {     # club in the air, a bellowing call for more goblins
    'arm_right': seq('rotation', [(0, (-10, 0, 6)), (0.4, (-170, 0, -15)), (1.6, (-170, 0, -15)), (2.0, (-10, 0, 6))]),
    'arm_left': seq('rotation', [(0, (-4, 0, -8)), (0.4, (-30, 0, -60)), (1.6, (-30, 0, -60)), (2.0, (-4, 0, -8))]),
    'head': seq('rotation', [(0, (-6, 0, 0)), (0.4, (-30, 0, 0)), (1.0, (-30, 10, 0)), (1.6, (-30, -10, 0)), (2.0, (-6, 0, 0))]),
    'jaw': seq('position', [(0, Z), (0.4, (0, -2.5, 0)), (1.6, (0, -2.5, 0)), (2.0, Z)], interp='linear'),
    'body': seq('rotation', [(0, Z), (0.4, (-10, 0, 0)), (1.6, (-10, 0, 0)), (2.0, Z)]),
    'ear_right': seq('rotation', [(0, Z), (0.4, (0, 0, 20)), (1.6, (0, 0, 20)), (2.0, Z)]),
    'ear_left': seq('rotation', [(0, Z), (0.4, (0, 0, -20)), (1.6, (0, 0, -20)), (2.0, Z)]),
})

anim('taunt', 1.6, 'once', {      # pats his belly and laughs
    'arm_left': seq('rotation', [(0, (-4, 0, -8)), (0.2, (-50, 30, -10)), (1.4, (-50, 30, -10)), (1.6, (-4, 0, -8))]),
    'forearm_left': seq('rotation', [(0, Z), (0.2, (-40, 0, 0)), (0.4, (-20, 0, 0)), (0.6, (-40, 0, 0)), (0.8, (-20, 0, 0)),
                                     (1.0, (-40, 0, 0)), (1.4, (-40, 0, 0)), (1.6, Z)]),
    'belly': seq('position', [(0, Z), (0.4, (0, 0, -0.8)), (0.6, Z), (0.8, (0, 0, -0.8)), (1.0, Z), (1.6, Z)]),
    'head': seq('rotation', [(0, (-6, 0, 0)), (0.3, (-25, 0, 0)), (1.3, (-25, 0, 0)), (1.6, (-6, 0, 0))]),
    'jaw': seq('position', [(0, Z), (0.3, (0, -1.5, 0)), (0.5, (0, -0.5, 0)), (0.7, (0, -1.5, 0)), (0.9, (0, -0.5, 0)),
                            (1.1, (0, -1.5, 0)), (1.4, Z)], interp='linear'),
    'body': wave('position', 1.6, 'y', 0.6, freq=4),
})

anim('hurt', 0.6, 'once', {
    'body': seq('rotation', [(0, Z), (0.1, (-12, 0, 6)), (0.6, Z)]),
    'head': seq('rotation', [(0, (-6, 0, 0)), (0.1, (-25, 10, 0)), (0.6, (-6, 0, 0))]),
    'eyelid': seq('position', [(0, Z), (0.05, LID_SHUT), (0.4, LID_SHUT), (0.5, Z)], interp='linear'),
})

anim('defeated', 1.5, 'once', {   # plops down on his bottom, crown knocked crooked (then holds 'sulk')
    'body': seq('position', [(0, Z), (0.5, (0, 2, 0)), (0.9, (0, -6, 0)), (1.5, (0, -6, 0))]),
    'leg_right': seq('rotation', [(0, Z), (0.9, (-80, 15, 0)), (1.5, (-80, 15, 0))]),
    'leg_left': seq('rotation', [(0, Z), (0.9, (-80, -15, 0)), (1.5, (-80, -15, 0))]),
    'crown': seq('rotation', [(0, Z), (0.9, Z), (1.1, (0, 0, 30)), (1.5, (0, 0, 24))]),
    'arm_right': seq('rotation', [(0, (-10, 0, 6)), (0.9, (-10, 0, 30)), (1.5, (-10, 0, 30))]),
    'arm_left': seq('rotation', [(0, (-4, 0, -8)), (0.9, (-10, 0, -30)), (1.5, (-10, 0, -30))]),
    'head': seq('rotation', [(0, (-6, 0, 0)), (0.9, (-20, 0, 0)), (1.5, (15, 0, 8))]),
})

anim('sulk', 2.0, 'loop', {
    'body': hold('position', 2.0, (0, -6, 0)),
    'leg_right': hold('rotation', 2.0, (-80, 15, 0)),
    'leg_left': hold('rotation', 2.0, (-80, -15, 0)),
    'crown': hold('rotation', 2.0, (0, 0, 24)),
    'arm_right': hold('rotation', 2.0, (-10, 0, 30)),
    'arm_left': hold('rotation', 2.0, (-40, 20, -10)),
    'head': merge(hold('rotation', 2.0, (15, 0, 8)), wave('rotation', 2.0, 'y', 6)),
    'ear_right': hold('rotation', 2.0, (0, 0, -20)),
    'ear_left': hold('rotation', 2.0, (0, 0, 20)),
})


if __name__ == '__main__':
    img = M.build_texture(paint)
    M.write(HERE, img)
    os.makedirs(ASSETS, exist_ok=True)
    img.save(os.path.join(ASSETS, 'goblin_chief.png'))
    print('goblin chief written')
