"""
The Yeti of the Glacier Peaks (Chapter 2): a big, shaggy, gentle snow giant about 3.5 blocks
tall, with snow-white fur tipped in frost blue, a slate-blue leathery face, big ice-blue eyes
and a ridge of ice crystals growing along the back.

Variants share one model (bones hidden by the renderer):
  female  white fur, a fur tuft and a side braid with an ice flower
  male    greyer fur, heavier brow, curled ivory horns
  cub     cream-white and fluffy, no horns or braid (rendered small with a bigger head)
  collar  Krampus's Frost Collar (boss state): an iron ring with three cursed crystals,
          each its own bone so the renderer can hide it once broken.

    python art/yeti/build_yeti.py
    python tools/bbmodel_to_geckolib.py art/yeti/yeti.bbmodel yeti
"""
import math, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(HERE), 'lib'))
from cubegen import Model, clamp, mix, mul  # noqa: E402

M = Model('yeti', size=256, seed=2412)
bone, box = M.bone, M.box
ASSETS = os.path.join(HERE, '..', '..', 'src', 'main', 'resources', 'assets', 'mythica', 'textures', 'entity', 'yeti')

# ============================================================================ RIG
bone('root', None, (0, 0, 0))
bone('body', 'root', (0, 14, 0))           # hips; everything above hangs off it
bone('torso', 'body', (0, 24, 0))
bone('neck', 'torso', (0, 40, -3))
bone('head', 'neck', (0, 44, -4))
bone('jaw', 'head', (0, 43.5, -4))
bone('eyelids', 'head', (0, 49, -12))
bone('brow', 'head', (0, 51, -11))
bone('horns', 'head', (0, 53, -5))
bone('tuft', 'head', (0, 55, -6))
bone('braid', 'head', (7, 52, -2))
bone('collar', 'torso', (0, 40, -1))
bone('crystal_front', 'collar', (0, 40, -10))
bone('crystal_right', 'collar', (9.5, 40, -1))
bone('crystal_left', 'collar', (-9.5, 40, -1))
for side, sx in (('right', 1), ('left', -1)):
    bone(f'arm_{side}', 'torso', (15.5 * sx, 38, 0))
    bone(f'forearm_{side}', f'arm_{side}', (15.5 * sx, 24, 0))
    bone(f'leg_{side}', 'body', (5.5 * sx, 14, 0))

# body
box('body', (-10, 12, -6), (10, 24.5, 6.5), 'hips')
box('torso', (-12.5, 24, -8), (12.5, 40.5, 7.5), 'torso')
box('torso', (-8, 26, -8.6), (8, 37, -8), 'belly')
box('torso', (-13.5, 33, -6), (-11.5, 41.5, 6), 'shoulder_fur')       # shaggy shoulder pads
box('torso', (11.5, 33, -6), (13.5, 41.5, 6), 'shoulder_fur', mirror=True)
box('neck', (-5.5, 38, -8.5), (5.5, 45, -0.5), 'neck')
box('torso', (-13.25, 20.5, -8.75), (13.25, 26, 8.25), 'fringe')
box('body', (-10.6, 9.5, -6.6), (10.6, 14.5, 7.1), 'fringe')
box('neck', (-7.5, 36.5, -9.25), (7.5, 41.5, 1), 'fringe')

# ice crystals growing along the back
for (x1, y1, z1, x2, y2, z2, r) in ((-7.5, 35, 6.5, -3.5, 47, 10.5, -20), (3, 34, 6, 7, 49, 10, -16), (-1.75, 37, 7.5, 1.75, 45, 12, -24),
                                    (-11, 28, 6, -8, 36, 9.5, -26), (8, 27, 6, 11, 35, 9.5, -26), (-3.5, 26, 7, -0.5, 32, 10.5, -32),
                                    (1.5, 25, 7, 4, 30, 10, -34)):
    box('torso', (x1, y1, z1), (x2, y2, z2), 'crystal', rot=('x', r), origin=[(x1 + x2) / 2, y1, (z1 + z2) / 2])

# head
box('head', (-7, 43, -12), (7, 55, 0), 'head')
box('brow', (-6.5, 51, -12.8), (6.5, 53, -11.2), 'brow')
box('eyelids', (-5.2, 46.6, -11.95), (-1.8, 49.6, -11.7), 'lid')
box('eyelids', (1.8, 46.6, -11.95), (5.2, 49.6, -11.7), 'lid')
box('head', (-1.5, 44.75, -12.9), (1.5, 46.75, -11.8), 'nose')
box('jaw', (-5, 40, -12), (5, 44, -4), 'jaw')
box('head', (-4.5, 42.9, -11.9), (4.5, 43.4, -5), 'mouth_in')
box('head', (-3.5, 41.6, -11.6), (-2.5, 43, -10.9), 'tooth')
box('head', (2.5, 41.6, -11.6), (3.5, 43, -10.9), 'tooth')
box('jaw', (-3.5, 42.9, -12.3), (-2.5, 44.6, -11.6), 'tooth')
box('jaw', (2.5, 42.9, -12.3), (3.5, 44.6, -11.6), 'tooth')
for sx in (1, -1):                         # cheek fluff
    a, b = sorted((6.5 * sx, 8.5 * sx))
    box('head', (a, 42, -10), (b, 50, -3), 'cheek', mirror=sx < 0)

# male: curled horns
for sx in (1, -1):
    def h(x1, y1, z1, x2, y2, z2, rz):
        a, b = sorted((x1 * sx, x2 * sx))
        box('horns', (a, y1, z1), (b, y2, z2), 'horn', rot=('z', rz * sx), origin=[(a + b) / 2, y1, (z1 + z2) / 2])
    h(6, 52, -7, 9, 55, -3, -10)
    h(8, 54.5, -6.5, 10.5, 58.5, -3.5, -25)
    h(8.5, 58, -6.5, 10, 60.5, -4.5, 15)
    h(7.5, 60, -7.5, 9, 61.5, -6, 40)
# female: a tuft falling forward and a braid with an ice flower
box('tuft', (-4.5, 54.5, -11), (4.5, 57, -3), 'tuft')
box('tuft', (-2, 56.5, -9), (2, 58.5, -5), 'tuft')
box('braid', (7, 46, -3), (9, 52.5, -1), 'braid')
box('braid', (7.2, 42.5, -2.8), (8.8, 46.2, -1.2), 'braid')
box('braid', (6.8, 51, -4.2), (9.6, 53.8, -1.4), 'flower')

# Frost Collar
box('collar', (-8.5, 38.5, -10), (8.5, 41.5, -8), 'collar')
box('collar', (-8.5, 38.5, 6.5), (8.5, 41.5, 8.5), 'collar')
box('collar', (-10, 38.5, -10), (-8, 41.5, 8.5), 'collar')
box('collar', (8, 38.5, -10), (10, 41.5, 8.5), 'collar')
box('crystal_front', (-2, 37, -11.5), (2, 43, -9.5), 'curse')
box('crystal_front', (-1, 43, -11), (1, 44.5, -10), 'curse')
box('crystal_right', (9.5, 39, -3), (11.5, 45, 1), 'curse')
box('crystal_left', (-11.5, 39, -3), (-9.5, 45, 1), 'curse')

# arms: long, so the fists hang low like a great ape's
for side, sx in (('right', 1), ('left', -1)):
    m = sx < 0
    a, b = sorted((12.5 * sx, 19 * sx))
    box(f'arm_{side}', (a, 23, -4), (b, 41, 4), 'arm', mirror=m)
    a, b = sorted((12.0 * sx, 19.5 * sx))
    box(f'arm_{side}', (a, 29, -4.6), (b, 41.6, 4.6), 'fringe')
    a, b = sorted((12.4 * sx, 19.1 * sx))
    box(f'forearm_{side}', (a, 8.5, -4.0), (b, 14, 4.0), 'fringe')
    a, b = sorted((12.75 * sx, 18.75 * sx))
    box(f'forearm_{side}', (a, 9.5, -3.5), (b, 24.5, 3.5), 'forearm', mirror=m)
    a, b = sorted((12.25 * sx, 19.25 * sx))
    box(f'forearm_{side}', (a, 3, -4.25), (b, 10, 4.25), 'hand', mirror=m)
    for k in range(3):
        cx = 13.5 + k * 2.1
        a, b = sorted((cx * sx, (cx + 1.2) * sx))
        box(f'forearm_{side}', (a, 2.4, -4.9), (b, 4.6, -4.1), 'claw')
    a, b = sorted((1.75 * sx, 9.25 * sx))
    box(f'leg_{side}', (a, 2.5, -4), (b, 14.5, 4.5), 'leg', mirror=m)
    a, b = sorted((1.35 * sx, 9.65 * sx))
    box(f'leg_{side}', (a, 4.5, -4.4), (b, 10, 4.9), 'fringe')
    a, b = sorted((1.5 * sx, 9.5 * sx))
    box(f'leg_{side}', (a, 0, -6.5), (b, 3, 4.5), 'foot', mirror=m)
    for k in range(3):
        cx = 2.4 + k * 2.4
        a, b = sorted((cx * sx, (cx + 1.4) * sx))
        box(f'leg_{side}', (a, 0, -7.2), (b, 1.4, -6.4), 'claw')

# ============================================================================ TEXTURE
V = dict(kind='female')
rng = M.rng

PAL = {
    'female': dict(fur=(238, 243, 250), shade=(204, 216, 234), deep=(168, 186, 214), tip=(150, 198, 240),
                   skin=(96, 112, 146), skin_dk=(70, 82, 112), iris=(86, 172, 232)),
    'male': dict(fur=(222, 228, 236), shade=(190, 200, 216), deep=(152, 166, 190), tip=(132, 178, 222),
                 skin=(86, 98, 128), skin_dk=(60, 70, 96), iris=(70, 150, 214)),
    'cub': dict(fur=(250, 247, 238), shade=(228, 224, 214), deep=(204, 202, 196), tip=(176, 214, 244),
                skin=(124, 138, 170), skin_dk=(96, 108, 140), iris=(96, 188, 244)),
}
ICE = (112, 190, 250); ICE_LT = (214, 244, 255); ICE_DK = (62, 128, 210); ICE_DEEP = (40, 92, 176)
IRON = (54, 58, 74); IRON_LT = (88, 94, 116); RUNE = (186, 56, 110)
CURSE = (190, 40, 110); CURSE_LT = (255, 120, 190); CURSE_DK = (110, 18, 66)
HORN = (226, 214, 188); HORN_DK = (182, 166, 136)
FLOWER = (255, 170, 214); FLOWER_C = (255, 236, 140)
CLAW = (54, 60, 82)


def P():
    return PAL[V['kind']]


def noise(c, a=0.05):
    return mul(c, 1 - a / 2 + a * rng.random())


def fur(i, j, w, h, face):
    """Shaggy fur: clumps of light and shadow, strands, darker toward the bottom of a side."""
    p = P()
    t = j / max(1, h - 1)
    if face == 'up':
        base = mix(p['fur'], (255, 255, 255), 0.3)
    elif face == 'down':
        base = p['deep']
    else:
        base = mix(p['fur'], p['shade'], 0.15 + t * 0.6)
    clump = (i // 3 * 5 + j // 3 * 3 + (i // 3) * (j // 3)) % 4
    if clump == 0:
        base = mix(base, p['shade'], 0.3)
    elif clump == 2:
        base = mix(base, (255, 255, 255), 0.25)
    strand = (i * 7 + (j // 2) * 3) % 11
    if strand == 0:
        base = mix(base, p['deep'], 0.35)
    elif strand == 5 and face != 'up':
        base = mix(base, p['tip'], 0.15)
    return noise(base, 0.03)


SHAG = [0, 2, 1, 3, 1, 0, 2, 3, 1, 2, 0, 1, 3, 2]


def fringe_px(i, j, w, h, face, seed):
    """A cut-out fringe: each column hangs down a different length, frost blue at the tips."""
    if face in ('up', 'down'):
        return None
    k = SHAG[(i + seed) % len(SHAG)]
    last = h - 1 - k
    if j > last:
        return None
    p = P()
    if j == last:
        return noise(p['tip'], 0.06)
    if j == last - 1:
        return noise(mix(p['shade'], p['tip'], 0.4), 0.05)
    return fur(i, j + 2, w, h + 2, face)


def skin(a=0.04, dark=False):
    p = P()
    return noise(p['skin_dk'] if dark else p['skin'], a)


def paint(px, e, face, rect):
    u1, v1, u2, v2 = rect
    w, h = u2 - u1, v2 - v1
    m = e['mat']
    p = P()
    for j in range(h):
        for i in range(w):
            if m == 'fringe':
                c = fringe_px(i, j, w, h, face, int(e['frm'][1] * 3 + e['frm'][0]))
            elif m in ('hips', 'torso', 'shoulder_fur', 'neck', 'arm', 'leg', 'cheek', 'tuft'):
                c = fur(i, j, w, h, face)
                if m in ('cheek', 'tuft') and face not in ('up', 'down') and j >= h - 1 - SHAG[i % len(SHAG)] // 2:
                    c = None if j == h - 1 and i % 2 else noise(P()['tip'], 0.05)
                if m == 'torso' and face == 'north' and 7 <= i <= w - 8 and 2 <= j <= h - 4:
                    c = mix(c, p['tip'], 0.12)              # a faint blue chest blaze
            elif m == 'belly':
                c = noise(mix(p['fur'], p['tip'], 0.18), 0.04)
            elif m == 'forearm':
                c = fur(i, j, w, h, face)
            elif m == 'hand':
                if face == 'down' or (face == 'north' and j >= 2):
                    c = skin(dark=face == 'down')
                    if face == 'north' and i in (2, 4) and j >= 3:
                        c = skin(dark=True)                  # knuckle creases
                else:
                    c = fur(i, j, w, h, face)
            elif m == 'foot':
                if face == 'down':
                    c = skin(dark=True)
                elif face == 'north':
                    c = skin()
                else:
                    c = fur(i, j, w, h, face)
            elif m == 'claw':
                c = noise(CLAW, 0.05)
            elif m == 'head':
                c = head_px(face, i, j, w, h)
            elif m == 'brow':
                c = skin(dark=True) if face in ('north', 'down') else fur(i, j, w, h, face)
                if face == 'up':
                    c = noise(p['fur'], 0.04)
            elif m == 'lid':
                c = skin(dark=j == h - 1)
            elif m == 'nose':
                c = (34, 40, 58) if face == 'north' and j >= 1 else (52, 60, 82)
                if face == 'north' and j == 0 and i == 1:
                    c = (110, 124, 156)                      # a shine on the nose
            elif m == 'jaw':
                if face == 'north':
                    c = (54, 36, 52) if j == 0 else (skin() if 1 <= i <= w - 2 else fur(i, j, w, h, face))
                    if j == h - 1:
                        c = fur(i, j, w, h, face)
                elif face == 'up':
                    c = (120, 50, 70) if 1 <= i <= w - 2 and j <= h - 2 else skin()   # inside of the mouth
                else:
                    c = fur(i, j, w, h, face)
            elif m == 'mouth_in':
                c = (96, 36, 58) if face == 'down' else (70, 26, 44)
            elif m == 'tooth':
                c = (246, 244, 236) if j > 0 else (220, 214, 200)
            elif m == 'crystal':
                if face == 'up' or i == 0:
                    c = ICE_LT
                elif i == w - 1 or j == h - 1:
                    c = ICE_DK
                else:
                    c = ICE if (i + j) % 4 else ICE_LT
                if face in ('north', 'south', 'east', 'west') and j >= h - 2:
                    c = ICE_DEEP
            elif m == 'horn':
                c = HORN_DK if j % 2 == 1 else HORN
                if face == 'up':
                    c = mul(HORN, 1.05)
            elif m == 'braid':
                c = fur(i, j, w, h, face) if j % 2 == 0 else noise(p['shade'], 0.04)
            elif m == 'flower':
                centre = face in ('east', 'north', 'up') and 1 <= i <= w - 2 and 1 <= j <= h - 2
                c = FLOWER_C if centre else FLOWER
            elif m == 'collar':
                c = IRON_LT if j == 0 else IRON
                if face in ('north', 'south', 'east', 'west') and j == 1 and i % 4 == 1:
                    c = RUNE                                 # glowing runes
            elif m == 'curse':
                edge = i == 0 or i == w - 1 or j == 0 or j == h - 1
                c = CURSE_DK if edge else (CURSE_LT if (i + j) % 3 == 0 else CURSE)
            else:
                c = (255, 0, 255)
            px[u1 + i, v1 + j] = (0, 0, 0, 0) if c is None else clamp(c[:3]) + (255,)


def head_px(face, i, j, w, h):
    p = P()
    if face != 'north':
        return fur(i, j, w, h, face)
    # 14 x 12 face: fur fringe on top, slate face below with big round eyes
    if j <= 1 or i == 0 or i == w - 1:
        return fur(i, j, w, h, 'north')
    if j == 2 and i in (1, 2, w - 3, w - 2):
        return fur(i, j, w, h, 'north')
    c = skin()
    # eyes: 3 wide x 4 tall at i 2..4 / 9..11, rows j 4..7
    for ex in (2, 9):
        if ex <= i <= ex + 2 and 4 <= j <= 7:
            li, lj = i - ex, j - 4
            if lj == 0:
                return (238, 244, 252)
            if (li, lj) == (1, 1) or (li, lj) == (1, 2):
                return (16, 20, 34)                         # pupil
            if (li, lj) == (0, 1):
                return (255, 255, 255)                      # shine
            if lj == 3:
                return mul(p['iris'], 0.75)
            return p['iris']
    if j >= 9 and 3 <= i <= w - 4:
        c = skin(dark=True) if j == h - 1 else c            # muzzle shadow
    if V['kind'] == 'female' and j == 3 and i in (2, 4, 9, 11):
        return (40, 44, 64)                                 # lashes
    if V['kind'] == 'cub' and j == 8 and i in (2, 3, 10, 11):
        return (196, 150, 186)                              # rosy cheeks
    return c


# ============================================================================ ANIMATIONS
kf, seq, wave, merge, hold, anim = M.kf, M.seq, M.wave, M.merge, M.hold, M.anim
LIDS_SHUT = (0, 0, -0.4)
Z = (0, 0, 0)

anim('idle', 4.0, 'loop', {
    'torso': merge(hold('rotation', 4.0, (8, 0, 0)), wave('rotation', 4.0, 'x', 1.5)),
    'body': wave('position', 4.0, 'y', 0.2),
    'head': merge(hold('rotation', 4.0, (-8, 0, 0)), wave('rotation', 4.0, 'y', 10, phase=1.0)),
    'arm_right': merge(hold('rotation', 4.0, (-6, 0, 4)), wave('rotation', 4.0, 'x', 2, phase=0.4)),
    'arm_left': merge(hold('rotation', 4.0, (-6, 0, -4)), wave('rotation', 4.0, 'x', 2, phase=0.9)),
    'jaw': seq('rotation', [(0, Z), (2.8, Z), (3.0, (8, 0, 0)), (3.4, (8, 0, 0)), (3.6, Z), (4.0, Z)]),
})

WL = 1.4
anim('walk', WL, 'loop', {
    'leg_right': wave('rotation', WL, 'x', 22),
    'leg_left': wave('rotation', WL, 'x', -22),
    'arm_right': merge(hold('rotation', WL, (-6, 0, 4)), wave('rotation', WL, 'x', -18)),
    'arm_left': merge(hold('rotation', WL, (-6, 0, -4)), wave('rotation', WL, 'x', 18)),
    'torso': merge(hold('rotation', WL, (10, 0, 0)), wave('rotation', WL, 'z', 3)),
    'body': wave('position', WL, 'y', 0.6, freq=2),
    'head': merge(hold('rotation', WL, (-10, 0, 0)), wave('rotation', WL, 'z', -3)),
})

RL = 0.8    # a heavy knuckle-gallop
anim('run', RL, 'loop', {
    'leg_right': wave('rotation', RL, 'x', 34),
    'leg_left': wave('rotation', RL, 'x', -34),
    'torso': merge(hold('rotation', RL, (28, 0, 0)), wave('rotation', RL, 'x', 4, freq=2)),
    'head': hold('rotation', RL, (-28, 0, 0)),
    'arm_right': merge(hold('rotation', RL, (-34, 0, 4)), wave('rotation', RL, 'x', -40, phase=math.pi / 2)),
    'arm_left': merge(hold('rotation', RL, (-34, 0, -4)), wave('rotation', RL, 'x', -40, phase=math.pi / 2 + 0.5)),
    'body': wave('position', RL, 'y', 1.2, freq=2),
})

anim('blink', 4.6, 'loop', {
    'eyelids': seq('position', [(0, Z), (4.0, Z), (4.05, LIDS_SHUT), (4.2, LIDS_SHUT), (4.3, Z), (4.6, Z)], interp='linear'),
})

anim('roar', 2.0, 'once', {
    'torso': seq('rotation', [(0, (8, 0, 0)), (0.4, (-12, 0, 0)), (1.6, (-12, 0, 0)), (2.0, (8, 0, 0))]),
    'head': seq('rotation', [(0, (-8, 0, 0)), (0.4, (-18, 0, 0)), (0.8, (-14, 4, 0)), (1.2, (-14, -4, 0)), (1.6, (-14, 0, 0)), (2.0, (-8, 0, 0))]),
    'jaw': seq('rotation', [(0, Z), (0.4, (28, 0, 0)), (1.6, (28, 0, 0)), (2.0, Z)]),
    'brow': seq('position', [(0, Z), (0.4, (0, -0.6, 0)), (1.6, (0, -0.6, 0)), (2.0, Z)]),
    'arm_right': seq('rotation', [(0, (-6, 0, 4)), (0.4, (-20, 0, 50)), (1.6, (-20, 0, 50)), (2.0, (-6, 0, 4))]),
    'arm_left': seq('rotation', [(0, (-6, 0, -4)), (0.4, (-20, 0, -50)), (1.6, (-20, 0, -50)), (2.0, (-6, 0, -4))]),
    'forearm_right': seq('rotation', [(0, Z), (0.4, (-40, 0, 0)), (1.6, (-40, 0, 0)), (2.0, Z)]),
    'forearm_left': seq('rotation', [(0, Z), (0.4, (-40, 0, 0)), (1.6, (-40, 0, 0)), (2.0, Z)]),
})

anim('slam', 1.6, 'once', {     # both fists overhead, then down into the ground (hit at 0.85 s)
    'torso': seq('rotation', [(0, (8, 0, 0)), (0.6, (-18, 0, 0)), (0.85, (38, 0, 0)), (1.3, (38, 0, 0)), (1.6, (8, 0, 0))]),
    'arm_right': seq('rotation', [(0, (-6, 0, 4)), (0.6, (-175, 0, 10)), (0.85, (-60, 0, 6)), (1.3, (-60, 0, 6)), (1.6, (-6, 0, 4))]),
    'arm_left': seq('rotation', [(0, (-6, 0, -4)), (0.6, (-175, 0, -10)), (0.85, (-60, 0, -6)), (1.3, (-60, 0, -6)), (1.6, (-6, 0, -4))]),
    'forearm_right': seq('rotation', [(0, Z), (0.6, (-20, 0, 0)), (0.85, Z), (1.6, Z)]),
    'forearm_left': seq('rotation', [(0, Z), (0.6, (-20, 0, 0)), (0.85, Z), (1.6, Z)]),
    'body': seq('position', [(0, Z), (0.6, (0, 1, 0)), (0.85, (0, -2.5, 0)), (1.3, (0, -2.5, 0)), (1.6, Z)]),
    'jaw': seq('rotation', [(0, Z), (0.7, (25, 0, 0)), (1.0, (25, 0, 0)), (1.3, Z)]),
})

anim('stuck', 2.0, 'loop', {     # fists stuck in the ice after a slam: the collar's crystals are open
    'torso': merge(hold('rotation', 2.0, (38, 0, 0)), wave('rotation', 2.0, 'z', 4, freq=2)),
    'arm_right': merge(hold('rotation', 2.0, (-60, 0, 6)), wave('rotation', 2.0, 'x', 4, freq=2)),
    'arm_left': merge(hold('rotation', 2.0, (-60, 0, -6)), wave('rotation', 2.0, 'x', -4, freq=2)),
    'body': hold('position', 2.0, (0, -2.5, 0)),
    'head': merge(hold('rotation', 2.0, (-20, 0, 0)), wave('rotation', 2.0, 'y', 12)),
    'jaw': wave('rotation', 2.0, 'x', -6, offset=(10, 0, 0), freq=2),
})

anim('throw', 1.8, 'once', {     # heave a boulder overhead and hurl it (release at 1.1 s)
    'torso': seq('rotation', [(0, (8, 0, 0)), (0.5, (30, 0, 0)), (0.9, (-20, 0, 0)), (1.1, (24, 0, 0)), (1.8, (8, 0, 0))]),
    'arm_right': seq('rotation', [(0, (-6, 0, 4)), (0.5, (-50, 0, 20)), (0.9, (-170, 0, 12)), (1.1, (-50, 0, 6)), (1.8, (-6, 0, 4))]),
    'arm_left': seq('rotation', [(0, (-6, 0, -4)), (0.5, (-50, 0, -20)), (0.9, (-170, 0, -12)), (1.1, (-50, 0, -6)), (1.8, (-6, 0, -4))]),
    'forearm_right': seq('rotation', [(0, Z), (0.5, (-30, 0, 0)), (0.9, (-40, 0, 0)), (1.1, Z), (1.8, Z)]),
    'forearm_left': seq('rotation', [(0, Z), (0.5, (-30, 0, 0)), (0.9, (-40, 0, 0)), (1.1, Z), (1.8, Z)]),
})

anim('wave', 1.6, 'once', {
    'arm_left': seq('rotation', [(0, (-6, 0, -4)), (0.3, (-10, 0, -150)), (1.3, (-10, 0, -150)), (1.6, (-6, 0, -4))]),
    'forearm_left': seq('rotation', [(0, Z), (0.3, Z), (0.5, (0, 0, -25)), (0.7, (0, 0, 20)), (0.9, (0, 0, -25)),
                                     (1.1, (0, 0, 20)), (1.3, Z), (1.6, Z)]),
    'head': seq('rotation', [(0, (-8, 0, 0)), (0.3, (-8, 0, 10)), (1.3, (-8, 0, 10)), (1.6, (-8, 0, 0))]),
    'jaw': seq('rotation', [(0, Z), (0.3, (12, 0, 0)), (1.3, (12, 0, 0)), (1.6, Z)]),
})

anim('hug', 3.0, 'once', {       # mum scoops up her cub
    'torso': seq('rotation', [(0, (8, 0, 0)), (0.5, (30, 0, 0)), (2.5, (30, 0, 0)), (3.0, (8, 0, 0))]),
    'arm_right': seq('rotation', [(0, (-6, 0, 4)), (0.5, (-70, -30, -10)), (2.5, (-70, -30, -10)), (3.0, (-6, 0, 4))]),
    'arm_left': seq('rotation', [(0, (-6, 0, -4)), (0.5, (-70, 30, 10)), (2.5, (-70, 30, 10)), (3.0, (-6, 0, -4))]),
    'forearm_right': seq('rotation', [(0, Z), (0.5, (-20, 0, -30)), (2.5, (-20, 0, -30)), (3.0, Z)]),
    'forearm_left': seq('rotation', [(0, Z), (0.5, (-20, 0, 30)), (2.5, (-20, 0, 30)), (3.0, Z)]),
    'head': seq('rotation', [(0, (-8, 0, 0)), (0.5, (10, 0, 8)), (2.5, (10, 0, -8)), (3.0, (-8, 0, 0))]),
    'eyelids': seq('position', [(0, Z), (0.6, LIDS_SHUT), (2.4, LIDS_SHUT), (2.6, Z), (3.0, Z)], interp='linear'),
})

anim('sit', 2.0, 'loop', {        # resting after the curse breaks; cubs do this too
    'body': hold('position', 2.0, (0, -9, 2)),
    'leg_right': hold('rotation', 2.0, (-80, 10, 0)),
    'leg_left': hold('rotation', 2.0, (-80, -10, 0)),
    'torso': merge(hold('rotation', 2.0, (-6, 0, 0)), wave('rotation', 2.0, 'x', 1.5)),
    'arm_right': hold('rotation', 2.0, (-20, 0, 10)),
    'arm_left': hold('rotation', 2.0, (-20, 0, -10)),
    'head': wave('rotation', 2.0, 'z', 4),
})

anim('tumble', 1.2, 'once', {     # cubs: a happy forward roll
    'root': seq('rotation', [(0, Z), (0.6, (180, 0, 0)), (1.2, (360, 0, 0))], interp='linear'),
    'body': seq('position', [(0, Z), (0.6, (0, 10, -6)), (1.2, Z)]),
})


# ============================================================================ OUTPUT
OPTIONAL = {'horns', 'tuft', 'braid', 'collar', 'crystal_front', 'crystal_right', 'crystal_left'}
SHOW = {'female': {'tuft', 'braid'}, 'male': {'horns'}, 'cub': set(), 'boss': {'tuft', 'braid', 'collar', 'crystal_front',
                                                                             'crystal_right', 'crystal_left'}}


def texture(kind):
    V['kind'] = kind
    return M.build_texture(paint)


if __name__ == '__main__':
    os.makedirs(ASSETS, exist_ok=True)
    M.write(HERE, texture('female'))
    for kind in ('female', 'male', 'cub'):
        texture(kind).save(os.path.join(ASSETS, f'{kind}.png'))
    prev = os.path.join(HERE, 'previews')
    os.makedirs(prev, exist_ok=True)
    every = list(M.elems)
    for name, shown in SHOW.items():
        M.elems = [e for e in every if e['bone'] not in OPTIONAL or e['bone'] in shown]
        img = texture('female' if name == 'boss' else name)
        base = M.name
        M.name = f'yeti_{name}'
        M.write(prev, img)
        M.name = base
    M.elems = every
    print('yeti written')
