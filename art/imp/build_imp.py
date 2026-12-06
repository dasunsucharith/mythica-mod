"""
Shadow Imp - a small, creepy-cute night creature made of inky purple-black shadow. Built from
the reference sheet (art/imp/reference.webp): an oversized round head with shaggy hair, two
small curved horns and long drooping pointed ears; big pupil-less glowing violet eyes (her
right eye bigger); a wide toothy grin; a wiry hunched body with glowing violet cracks; long
thin arms nearly reaching the ground with three-clawed hands; short bent legs with clawed
feet; a thin tail with an arrowhead tip; a tattered red rag skirt; a too-big faded stolen
Santa hat with a sooty pom-pom; a frayed string of Christmas lights over one shoulder and
round the waist (one cyan and one warm bulb still lit); smoky see-through fringes and puffs.

    python art/imp/build_imp.py
    python tools/bbmodel_to_geckolib.py art/imp/shadow_imp.bbmodel shadow_imp
    "<blender.exe>" -b --python art/lib/preview.py -- D:/.../art/imp/shadow_imp.bbmodel D:/Blender/imp

Writes shadow_imp.png (smoky fringes are semi-transparent, so the renderer uses a translucent
render type) and shadow_imp_glowmask.png (eyes, grin, cracks and the two lit bulbs glow).
"""
import math, os, sys
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(HERE), 'lib'))
from cubegen import Model, clamp, mix, mul  # noqa: E402

M = Model('shadow_imp', size=128, seed=666)
bone, box = M.bone, M.box

# ============================================================================ RIG
LEG = 7             # hips
SH = 14             # shoulders
HY = 16             # bottom of the head
HT = HY + 9         # top of the head
bone('root', None, (0, 0, 0))
bone('body', 'root', (0, LEG, 0))
bone('head', 'body', (0, 15.5, 0))
bone('eyelids', 'head', (0, HY + 5, -4))
bone('hat', 'head', (0, HT, 0))
bone('pompom', 'hat', (-7.2, HT + 0.2, 0))
bone('ear_right', 'head', (4.5, HY + 4.5, 0))       # +X is her right (model faces -Z)
bone('ear_left', 'head', (-4.5, HY + 4.5, 0))
bone('arm_right', 'body', (3.4, SH, 0))
bone('forearm_right', 'arm_right', (3.65, 8, 0))
bone('arm_left', 'body', (-3.4, SH, 0))
bone('forearm_left', 'arm_left', (-3.65, 8, 0))
bone('leg_right', 'root', (1.5, LEG, 0))
bone('shin_right', 'leg_right', (1.5, 4, 0))
bone('leg_left', 'root', (-1.5, LEG, 0))
bone('shin_left', 'leg_left', (-1.5, 4, 0))
bone('tail', 'body', (0, 8, 1.5))
bone('tail_mid', 'tail', (0, 8, 6))
bone('tail_tip', 'tail_mid', (0, 10.5, 9.5))
bone('wisps_a', 'body', (0, 12, 0))
bone('wisps_b', 'body', (0, 6, 0))

# ---- torso, neck, rag skirt, light string
box('body', (-2.5, 7, -1.5), (2.5, 15, 1.5), 'torso')
box('body', (-1, 14.5, -1), (1, 16.5, 1), 'shadow')
box('body', (-3, 5, -2), (3, 9, 2), 'rag')
box('body', (-2.9, 8.6, -1.9), (2.9, 9.3, 1.9), 'rope')
box('body', (-0.25, 7.6, -1.95), (0.25, 15.4, -1.7), 'rope', rot=('z', -38), origin=[0, 11.5, -1.8])  # across the chest
box('body', (-0.25, 7.6, 1.7), (0.25, 15.4, 1.95), 'rope', rot=('z', 38), origin=[0, 11.5, 1.8])     # and the back
BULBS = [(-1.7, 7.5, -2.5, 'bulb_dark'), (1.7, 7.3, -2.5, 'bulb_warm'), (2.7, 7.6, 0.3, 'bulb_dark'),
         (-2.7, 7.6, -0.4, 'bulb_dark'), (1.2, 7.5, 2.1, 'bulb_dark'), (2.45, 13.4, -2.1, 'bulb_cyan'),
         (-1.2, 11.0, -2.2, 'bulb_dark')]
for x, y, z, mat in BULBS:
    box('body', (x - 0.4, y - 0.5, z - 0.4), (x + 0.4, y + 0.5, z + 0.4), mat)
    box('body', (x - 0.25, y + 0.5, z - 0.25), (x + 0.25, y + 0.8, z + 0.25), 'socket')

# ---- head: shaggy hair, ears, horns, eyelids
box('head', (-4.5, HY, -4), (4.5, HT, 4), 'head')
box('head', (-4.8, HT - 2.5, -4.35), (4.8, HT, -4), 'fringe')
box('head', (-4.8, HY + 1, 4), (4.8, HT, 4.7), 'hair_back')
for sx in (1, -1):
    x1, x2 = sorted((4.5 * sx, 4.9 * sx))
    box('head', (x1, HY + 2, -3), (x2, HT, 4), 'hair_side')
box('eyelids', (0.5, HY + 3, -3.95), (4, HY + 7.1, -3.7), 'lid')
box('eyelids', (-4, HY + 3, -3.95), (-0.5, HY + 7.1, -3.7), 'lid')
for side, sx in (('right', 1), ('left', -1)):
    bn = f'ear_{side}'
    x1, x2 = sorted((4.4 * sx, 8.6 * sx))
    box(bn, (x1, HY + 3.5, -0.6), (x2, HY + 5.5, 0.6), 'ear', rot=('z', -24 * sx), origin=[4.5 * sx, HY + 4.5, 0])
    x1, x2 = sorted((8.2 * sx, 10.6 * sx))
    box(bn, (x1, HY + 3.9, -0.4), (x2, HY + 5.0, 0.4), 'ear', rot=('z', -24 * sx), origin=[4.5 * sx, HY + 4.5, 0])
    # horns: up out of the hair at the sides, curling back in at the tip
    x1, x2 = sorted((4.2 * sx, 5.6 * sx))
    box('head', (x1, HT - 3, -1.2), (x2, HT + 1.5, 0.2), 'horn')
    x1, x2 = sorted((4.7 * sx, 5.9 * sx))
    box('head', (x1, HT + 1.3, -1.1), (x2, HT + 3.3, 0.1), 'horn', rot=('z', -14 * sx), origin=[5.3 * sx, HT + 1.3, -0.5])
    x1, x2 = sorted((4.3 * sx, 5.2 * sx))
    box('head', (x1, HT + 3.1, -1.0), (x2, HT + 4.6, 0.0), 'horn', rot=('z', 22 * sx), origin=[4.8 * sx, HT + 3.1, -0.5])

# ---- the stolen Santa hat, too big and slumped over to her left
HAT = ('z', 6)
box('hat', (-4.9, HT - 1.0, -4.6), (4.9, HT + 1.2, 4.6), 'fur', rot=HAT, origin=[0, HT, 0])
box('hat', (-4.0, HT + 1.1, -3.8), (3.8, HT + 3.4, 3.8), 'hat', rot=HAT, origin=[0, HT, 0])
box('hat', (-3.9, HT + 3.3, -3.0), (1.3, HT + 5.3, 3.0), 'hat', rot=HAT, origin=[0, HT, 0])
box('hat', (-7.0, HT + 3.0, -2.3), (-3.6, HT + 5.0, 2.3), 'hat')
box('hat', (-8.2, HT + 0.2, -1.8), (-6.2, HT + 3.2, 1.8), 'hat')
box('pompom', (-8.8, HT - 2.8, -1.5), (-5.8, HT + 0.2, 1.5), 'pompom')

# ---- arms: long and thin, three long claws on each hand
for side, sx in (('right', 1), ('left', -1)):
    x1, x2 = sorted((2.9 * sx, 4.4 * sx))
    box(f'arm_{side}', (x1, 7.6, -0.75), (x2, 14.6, 0.75), 'limb')
    x1, x2 = sorted((3.0 * sx, 4.3 * sx))
    box(f'forearm_{side}', (x1, 2.6, -0.65), (x2, 8.2, 0.65), 'limb')
    x1, x2 = sorted((2.6 * sx, 4.7 * sx))
    box(f'forearm_{side}', (x1, 1.6, -1.0), (x2, 2.8, 1.0), 'hand')
    for cx, cz in ((2.85, -0.5), (3.65, -0.6), (4.45, -0.5)):
        x1, x2 = sorted(((cx - 0.25) * sx, (cx + 0.25) * sx))
        box(f'forearm_{side}', (x1, -0.9, cz - 0.25), (x2, 1.7, cz + 0.25), 'claw', rot=('x', -16), origin=[cx * sx, 1.7, cz])

# ---- legs: bent, with clawed feet
for side, sx in (('right', 1), ('left', -1)):
    x1, x2 = sorted((0.5 * sx, 2.6 * sx))
    box(f'leg_{side}', (x1, 3.8, -1.0), (x2, 7.4, 1.0), 'limb')
    x1, x2 = sorted((0.65 * sx, 2.45 * sx))
    box(f'shin_{side}', (x1, 1.0, -0.8), (x2, 4.1, 0.9), 'limb')
    x1, x2 = sorted((0.3 * sx, 2.8 * sx))
    box(f'shin_{side}', (x1, 0, -1.9), (x2, 1.0, 1.0), 'hand')
    for cx in (0.65, 1.55, 2.45):
        x1, x2 = sorted(((cx - 0.25) * sx, (cx + 0.25) * sx))
        box(f'shin_{side}', (x1, 0, -2.9), (x2, 0.7, -1.9), 'claw')

# ---- tail: back and low, then up to an arrowhead
box('tail', (-0.45, 7.55, 1.5), (0.45, 8.45, 6.2), 'limb')
box('tail_mid', (-0.4, 7.6, 5.8), (0.4, 8.4, 9.9), 'limb', rot=('x', -40), origin=[0, 8, 6])
box('tail_tip', (-0.35, 10.15, 9.3), (0.35, 10.85, 11.0), 'limb', rot=('x', -40), origin=[0, 10.5, 9.5])
box('tail_tip', (-0.4, 10.4, 10.2), (0.4, 13.4, 13.2), 'arrow', rot=('x', -35), origin=[0, 11.9, 11.7])

# ---- drifting shadow puffs around the shoulders, elbows and hips
for x, y, z, s in ((4.6, 13.2, 0.6, 1.0), (5.4, 11.5, -0.3, 0.7), (-4.8, 12.6, 0.2, 0.9), (-5.6, 14.2, 1.0, 0.6),
                   (2.2, 15.8, 2.2, 0.7)):
    box('wisps_a', (x - s / 2, y - s / 2, z - s / 2), (x + s / 2, y + s / 2, z + s / 2), 'puff')
for x, y, z, s in ((3.6, 4.4, 1.2, 0.9), (-3.8, 5.0, 0.8, 0.8), (4.4, 2.6, -0.4, 0.6), (-4.6, 3.0, 1.6, 0.7),
                   (0.6, 6.2, 3.2, 0.8)):
    box('wisps_b', (x - s / 2, y - s / 2, z - s / 2), (x + s / 2, y + s / 2, z + s / 2), 'puff')


# ============================================================================ TEXTURE
SHADOW = (44, 24, 56); SHADOW_DK = (28, 14, 38); SHADOW_LT = (66, 38, 82)
CRACK = (186, 72, 255); CRACK_LT = (232, 170, 255)
EYE_RIM = (166, 84, 238); EYE = (214, 164, 255); EYE_LT = (250, 238, 255)
TEETH = (238, 232, 240); TEETH_SH = (200, 190, 212); MOUTH = (12, 4, 16)
RED = (128, 30, 46); RED_DK = (92, 18, 32); RED_LT = (150, 46, 60); SOOT = (44, 24, 30)
FUR = (150, 144, 150); FUR_DK = (112, 106, 114); FUR_LT = (178, 172, 176)
RAG = (118, 26, 40); RAG_DK = (82, 16, 28)
ROPE = (92, 70, 52); ROPE_DK = (64, 48, 36)
BULB_DARK = (74, 76, 82); BULB_CYAN = (120, 244, 232); BULB_WARM = (255, 222, 146); SOCKET = (40, 40, 44)
CLAW = (58, 34, 72)
CLEAR = None
rng = M.rng
GLOW = set()


def noise(c, a=0.06):
    return None if c is None else mul(c, 1 - a / 2 + a * rng.random())


def shadow_px(edge=False):
    """Inky shadow; on the edges of limbs some pixels thin out into see-through smoke."""
    r = rng.random()
    c = SHADOW_LT if r < 0.10 else SHADOW_DK if r < 0.35 else SHADOW
    if edge and rng.random() < 0.12:
        return mul(c, 1.15) + (int(150 + 70 * rng.random()),)
    return noise(c, 0.05)


def front_dist(face, i, w):
    return (w - 1 - i) if face == 'east' else i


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

    crack = crack_set(e, face, w, h) if m in ('torso', 'limb') else set()
    for j in range(h):
        for i in range(w):
            c, g = (255, 0, 255), False
            edge = (i == 0 or j == 0) and face in ('east', 'west') and w > 2
            if m == 'torso' or m == 'limb' or m == 'shadow':
                if (i, j) in crack:
                    c, g = (CRACK_LT if rng.random() < 0.3 else CRACK), True
                else:
                    c = shadow_px(edge and m == 'limb')
            elif m == 'head':
                c, g = head_px(face, i, j, w, h)
            elif m in ('fringe', 'hair_back', 'hair_side'):
                c = shadow_px()
                if m != 'hair_side' and face in ('north', 'south', 'east', 'west') and j >= h - 2 and (i + j) % 2 == (1 if j == h - 1 else 0):
                    c = CLEAR if j == h - 1 or rng.random() < 0.5 else c          # shaggy ends
            elif m == 'lid':
                # giggle squint: shadow lid with a glowing ^ arc
                if j == h - 3 and 0 < i < w - 1:
                    c, g = CRACK_LT, True
                elif j == h - 4 and i == w // 2:
                    c, g = CRACK_LT, True
                else:
                    c = noise(SHADOW_DK, 0.04)
            elif m == 'ear':
                c = shadow_px(True)
                if face in ('north', 'south') and j == h // 2 and 0 < i < w - 1 and rng.random() < 0.5:
                    c = (110, 50, 140)                                           # inner ear
            elif m == 'horn':
                c = noise(SHADOW_LT if face in ('up', 'east') else SHADOW, 0.05)
            elif m == 'fur':
                c = noise(FUR_LT if rng.random() < 0.2 else FUR_DK if rng.random() < 0.3 else FUR, 0.05)
                if rng.random() < 0.07:
                    c = SOOT
            elif m == 'hat':
                c = noise(RED_LT if rng.random() < 0.12 else RED_DK if rng.random() < 0.3 else RED, 0.05)
                if rng.random() < 0.05:
                    c = SOOT                                                     # holes and soot
            elif m == 'pompom':
                c = noise(FUR if rng.random() < 0.6 else FUR_DK, 0.08)
                if rng.random() < 0.12:
                    c = SOOT
            elif m == 'rag':
                c = noise(RAG if rng.random() < 0.7 else RAG_DK, 0.06)
                if face in ('north', 'south', 'east', 'west') and j >= h - 2:
                    if j == h - 1 and (i % 3 != 1):
                        c = CLEAR                                                # tattered hem
                    elif j == h - 2 and i % 5 == 0:
                        c = CLEAR
                if face == 'up':
                    c = CLEAR
            elif m == 'rope':
                c = ROPE if (i + j) % 2 else ROPE_DK
            elif m == 'bulb_dark':
                c = BULB_DARK if (i + j) % 3 else mul(BULB_DARK, 1.3)
            elif m == 'bulb_cyan':
                c, g = (BULB_CYAN if (i + j) % 3 else (220, 255, 250)), True
            elif m == 'bulb_warm':
                c, g = (BULB_WARM if (i + j) % 3 else (255, 248, 220)), True
            elif m == 'socket':
                c = SOCKET
            elif m == 'hand':
                c = shadow_px()
            elif m == 'claw':
                c = noise(CLAW if j < h - 1 else SHADOW_LT, 0.05)
            elif m == 'arrow':
                c = arrow_px(face, i, j, w, h)
            elif m == 'puff':
                c = mul(SHADOW_LT, 1.1 + 0.3 * rng.random()) + (int(70 + 90 * rng.random()),)
            put(i, j, c, g)


CRACK_PATHS = {
    'torso': [(1, 1), (2, 2), (2, 3), (3, 3), (3, 4), (2, 5), (1, 5), (4, 2), (1, 6)],
}


def crack_set(e, face, w, h):
    """A few jagged glowing violet cracks on the chest and the outsides of the limbs."""
    if face != 'north' and not (e['mat'] == 'limb' and face in ('east', 'west')):
        return set()
    if e['mat'] == 'torso':
        return set(CRACK_PATHS['torso'])
    if w < 2 or h < 5 or rng.random() < 0.7:
        return set()
    out, x = set(), rng.randrange(w)
    for j in range(rng.randrange(h // 3), min(h, h // 3 + 3)):
        out.add((x, j))
        x = max(0, min(w - 1, x + rng.choice((-1, 0, 1))))
    return out


def arrow_px(face, i, j, w, h):
    """Arrowhead pointing up and back: a triangle on the side faces, see-through around it."""
    if face in ('east', 'west'):
        cx = (w - 1) / 2
        half = (j + 1) * (w / 2) / h
        if abs(i - cx) > half or j == h - 1 and abs(i - cx) > 0.6:
            return CLEAR
    return noise(SHADOW_LT if (i + j) % 3 == 0 else SHADOW, 0.05)


def head_px(face, i, j, w, h):
    """Head 9 wide x 9 tall x 8 deep. North face: column 0 is her right (+X). Rows 0-1 are
    under the fringe; her right eye is the big one."""
    if face != 'north':
        return shadow_px(), False
    if j <= 1:
        return shadow_px(), False
    # big right eye: 3x3 at columns 1-3, rows 2-4
    if 1 <= i <= 3 and 2 <= j <= 4:
        if (i, j) == (2, 3):
            return EYE_LT, True
        if i == 2 or j == 3:
            return EYE, True
        return EYE_RIM, True
    # smaller left eye: 2x2 at columns 5-6, rows 3-4
    if 5 <= i <= 6 and 3 <= j <= 4:
        return (EYE_LT if (i, j) == (5, 3) else EYE), True
    # wide grin
    if j == 5 and i in (0, 8):
        return MOUTH, False
    if j == 6:
        if i in (0, 8):
            return MOUTH, False
        return (TEETH if i % 2 else TEETH_SH), True
    if j == 7:
        if i in (1, 7):
            return MOUTH, False
        if 2 <= i <= 6:
            return (TEETH_SH if i % 2 else TEETH), True
    return shadow_px(), False


# ============================================================================ ANIMATIONS
kf, seq, wave, merge, hold, anim = M.kf, M.seq, M.wave, M.merge, M.hold, M.anim
HUNCH = 22
LIDS_SHUT = (0, 0, -0.5)
CROUCH = -1.2          # root drop for the bent-leg stance


def hunch(L, extra=(0, 0, 0)):
    return hold('rotation', L, (HUNCH + extra[0], extra[1], extra[2]))


def head_up(L, extra=0):
    return hold('rotation', L, (-HUNCH + extra, 0, 0))


def crouch_legs(L):
    return {
        'leg_right': hold('rotation', L, (-28, 0, 4)), 'leg_left': hold('rotation', L, (-28, 0, -4)),
        'shin_right': hold('rotation', L, (40, 0, 0)), 'shin_left': hold('rotation', L, (40, 0, 0)),
    }


def wisps(L):
    """Puffs drift up and outward, shrink, and start again."""
    return {
        'wisps_a': [*seq('position', [(0, (0, 0, 0)), (L, (0, 2.0, 0.8))], interp='linear'),
                    *seq('scale', [(0, (1, 1, 1)), (L * 0.6, (1.1, 1.1, 1.1)), (L, (0.2, 0.2, 0.2))], interp='linear')],
        'wisps_b': [*seq('position', [(0, (0, 0.6, 0)), (L * 0.5, (0, 1.6, 0.6)), (L * 0.5 + 0.01, (0, 0, 0)), (L, (0, 0.6, 0))],
                         interp='linear'),
                    *seq('scale', [(0, (0.8, 0.8, 0.8)), (L * 0.5, (0.2, 0.2, 0.2)), (L * 0.5 + 0.01, (1, 1, 1)),
                                   (L, (0.8, 0.8, 0.8))], interp='linear')],
    }


def tail_sway(L, amp=12, freq=1):
    return {
        'tail': wave('rotation', L, 'y', amp, freq=freq),
        'tail_mid': wave('rotation', L, 'y', amp, freq=freq, phase=0.8),
        'tail_tip': wave('rotation', L, 'x', amp * 0.8, freq=freq, phase=1.6),
    }


IL = 2.4
anim('idle', IL, 'loop', {
    'root': hold('position', IL, (0, CROUCH, 0)),
    'body': merge(hunch(IL), wave('rotation', IL, 'x', 2.5, phase=math.pi / 2)),
    'head': merge(head_up(IL, 4), wave('rotation', IL, 'z', 6, phase=0.4), wave('rotation', IL, 'y', 8, phase=1.3)),
    'hat': wave('rotation', IL, 'z', 3, phase=1.0),
    'pompom': wave('rotation', IL, 'z', 10, phase=1.6),
    'arm_right': merge(hold('rotation', IL, (-HUNCH + 2, 0, 6)), wave('rotation', IL, 'x', 4)),
    'arm_left': merge(hold('rotation', IL, (-HUNCH + 2, 0, -6)), wave('rotation', IL, 'x', -4)),
    'forearm_right': merge(hold('rotation', IL, (-8, 0, 0)), seq('rotation', [(0, (0, 0, 0)), (1.6, (0, 0, 0)), (1.7, (-14, 0, 0)),
                                                                             (1.8, (0, 0, 0)), (1.9, (-10, 0, 0)), (2.0, (0, 0, 0)), (IL, (0, 0, 0))])),
    'forearm_left': hold('rotation', IL, (-8, 0, 0)),
    'ear_right': wave('rotation', IL, 'z', 4, phase=0.3),
    'ear_left': wave('rotation', IL, 'z', -4, phase=0.9),
    **crouch_legs(IL), **wisps(IL), **tail_sway(IL),
})

WL = 0.8
anim('walk', WL, 'loop', {     # sneaky creep, knuckles low
    'root': merge(hold('position', WL, (0, CROUCH, 0)), wave('position', WL, 'y', 0.4, freq=2, phase=math.pi / 2)),
    'body': merge(hunch(WL, (8, 0, 0)), wave('rotation', WL, 'z', 5), wave('rotation', WL, 'y', 6)),
    'head': merge(head_up(WL, -6), wave('rotation', WL, 'z', -5), wave('rotation', WL, 'y', 10, freq=0.5)),
    'hat': wave('rotation', WL, 'z', 6, freq=2),
    'pompom': wave('rotation', WL, 'z', 20, freq=2, phase=0.8),
    'leg_right': wave('rotation', WL, 'x', 30, offset=(-24, 0, 4)),
    'leg_left': wave('rotation', WL, 'x', -30, offset=(-24, 0, -4)),
    'shin_right': wave('rotation', WL, 'x', 18, phase=1.2, offset=(38, 0, 0)),
    'shin_left': wave('rotation', WL, 'x', -18, phase=1.2, offset=(38, 0, 0)),
    'arm_right': wave('rotation', WL, 'x', -24, offset=(-HUNCH - 14, 0, 8)),
    'arm_left': wave('rotation', WL, 'x', 24, offset=(-HUNCH - 14, 0, -8)),
    'forearm_right': hold('rotation', WL, (-20, 0, 0)),
    'forearm_left': hold('rotation', WL, (-20, 0, 0)),
    'ear_right': wave('rotation', WL, 'z', 8, freq=2, phase=0.6),
    'ear_left': wave('rotation', WL, 'z', -8, freq=2, phase=0.6),
    **wisps(WL), **tail_sway(WL, 18, 1),
})

RL = 0.45
anim('run', RL, 'loop', {      # scuttles on all fours
    'root': merge(hold('position', RL, (0, CROUCH - 1.5, 0)), wave('position', RL, 'y', 0.9, freq=2, phase=math.pi / 2)),
    'body': merge(hunch(RL, (42, 0, 0)), wave('rotation', RL, 'x', 6, freq=2)),
    'head': head_up(RL, -42),
    'hat': hold('rotation', RL, (-20, 0, 6)),
    'pompom': wave('rotation', RL, 'x', 25, freq=2),
    'arm_right': wave('rotation', RL, 'x', 45, offset=(-HUNCH - 42, 0, 6)),
    'arm_left': wave('rotation', RL, 'x', -45, offset=(-HUNCH - 42, 0, -6)),
    'forearm_right': wave('rotation', RL, 'x', 20, phase=1.0, offset=(-10, 0, 0)),
    'forearm_left': wave('rotation', RL, 'x', -20, phase=1.0, offset=(-10, 0, 0)),
    'leg_right': wave('rotation', RL, 'x', -45, offset=(-30, 0, 4)),
    'leg_left': wave('rotation', RL, 'x', 45, offset=(-30, 0, -4)),
    'shin_right': wave('rotation', RL, 'x', 25, phase=1.2, offset=(40, 0, 0)),
    'shin_left': wave('rotation', RL, 'x', -25, phase=1.2, offset=(40, 0, 0)),
    'ear_right': hold('rotation', RL, (0, -25, -10)),
    'ear_left': hold('rotation', RL, (0, 25, 10)),
    **wisps(RL), **tail_sway(RL, 25, 2),
})

anim('blink', 3.5, 'loop', {
    'eyelids': seq('position', [(0, (0, 0, 0)), (3.0, (0, 0, 0)), (3.05, LIDS_SHUT), (3.15, LIDS_SHUT),
                                (3.25, (0, 0, 0)), (3.5, (0, 0, 0))], interp='linear'),
})
anim('eyes_closed', 1.0, 'loop', {'eyelids': hold('position', 1.0, LIDS_SHUT)})

anim('giggle', 1.3, 'once', {  # shoulders shaking, claws over the grin, eyes squeezed into glowing arcs
    'body': merge(hunch(1.3, (6, 0, 0)), wave('position', 1.3, 'y', 0.4, freq=8)),
    'head': merge(head_up(1.3, 10), wave('rotation', 1.3, 'z', 6, freq=4)),
    'arm_right': hold('rotation', 1.3, (-110, 0, -25)),
    'forearm_right': hold('rotation', 1.3, (-70, 0, 0)),
    'arm_left': merge(hold('rotation', 1.3, (-HUNCH, 0, -8)), wave('rotation', 1.3, 'x', 8, freq=4)),
    'ear_right': wave('rotation', 1.3, 'z', 10, freq=8),
    'ear_left': wave('rotation', 1.3, 'z', -10, freq=8),
    'eyelids': seq('position', [(0, (0, 0, 0)), (0.1, LIDS_SHUT), (1.15, LIDS_SHUT), (1.3, (0, 0, 0))], interp='linear'),
    'tail_tip': wave('rotation', 1.3, 'z', 30, freq=4),
    'pompom': wave('rotation', 1.3, 'z', 25, freq=4),
})

anim('blink_out', 0.35, 'hold', {   # collapses into a puff of shadow
    'root': [*seq('scale', [(0, (1, 1, 1)), (0.1, (1.25, 0.8, 1.25)), (0.35, (0.0, 1.6, 0.0))], interp='linear'),
             *seq('rotation', [(0, (0, 0, 0)), (0.35, (0, 200, 0))], interp='linear')],
})

anim('blink_in', 0.45, 'once', {    # bursts back out of the shadows
    'root': [*seq('scale', [(0, (0.0, 1.6, 0.0)), (0.2, (1.25, 0.8, 1.25)), (0.32, (0.92, 1.08, 0.92)), (0.45, (1, 1, 1))]),
             *seq('rotation', [(0, (0, -200, 0)), (0.2, (0, 0, 0))])],
    'arm_right': seq('rotation', [(0, (-HUNCH, 0, 60)), (0.3, (-HUNCH, 0, 30)), (0.45, (-HUNCH, 0, 6))]),
    'arm_left': seq('rotation', [(0, (-HUNCH, 0, -60)), (0.3, (-HUNCH, 0, -30)), (0.45, (-HUNCH, 0, -6))]),
})

anim('attack', 0.5, 'once', {  # a vicious two-handed claw swipe
    'body': seq('rotation', [(0, (HUNCH, 0, 0)), (0.15, (HUNCH - 15, 20, 0)), (0.28, (HUNCH + 25, -20, 0)), (0.5, (HUNCH, 0, 0))]),
    'head': seq('rotation', [(0, (-HUNCH, 0, 0)), (0.15, (-HUNCH - 15, 0, 0)), (0.5, (-HUNCH, 0, 0))]),
    'arm_right': seq('rotation', [(0, (-HUNCH, 0, 6)), (0.15, (-160, 0, 30)), (0.28, (-30, 0, -10)), (0.5, (-HUNCH, 0, 6))]),
    'arm_left': seq('rotation', [(0, (-HUNCH, 0, -6)), (0.2, (-150, 0, -30)), (0.34, (-20, 0, 10)), (0.5, (-HUNCH, 0, -6))]),
    'forearm_right': seq('rotation', [(0, (-8, 0, 0)), (0.15, (-40, 0, 0)), (0.28, (0, 0, 0)), (0.5, (-8, 0, 0))]),
    'forearm_left': seq('rotation', [(0, (-8, 0, 0)), (0.2, (-40, 0, 0)), (0.34, (0, 0, 0)), (0.5, (-8, 0, 0))]),
    'root': seq('position', [(0, (0, CROUCH, 0)), (0.28, (0, CROUCH, -2)), (0.5, (0, CROUCH, 0))]),
    **crouch_legs(0.5),
})

anim('pounce', 0.9, 'once', {   # coils down, springs with claws out
    'root': seq('position', [(0, (0, CROUCH, 0)), (0.3, (0, CROUCH - 2, 1)), (0.5, (0, CROUCH + 3, -3)), (0.9, (0, CROUCH, 0))]),
    'body': seq('rotation', [(0, (HUNCH, 0, 0)), (0.3, (HUNCH + 20, 0, 0)), (0.5, (HUNCH - 10, 0, 0)), (0.9, (HUNCH, 0, 0))]),
    'head': seq('rotation', [(0, (-HUNCH, 0, 0)), (0.3, (-HUNCH - 15, 0, 0)), (0.9, (-HUNCH, 0, 0))]),
    'arm_right': seq('rotation', [(0, (-HUNCH, 0, 6)), (0.3, (20, 0, 20)), (0.5, (-120, 0, 35)), (0.75, (-110, 0, 30)), (0.9, (-HUNCH, 0, 6))]),
    'arm_left': seq('rotation', [(0, (-HUNCH, 0, -6)), (0.3, (20, 0, -20)), (0.5, (-120, 0, -35)), (0.75, (-110, 0, -30)), (0.9, (-HUNCH, 0, -6))]),
    'leg_right': seq('rotation', [(0, (-28, 0, 4)), (0.3, (-50, 0, 4)), (0.5, (30, 0, 4)), (0.9, (-28, 0, 4))]),
    'leg_left': seq('rotation', [(0, (-28, 0, -4)), (0.3, (-50, 0, -4)), (0.5, (30, 0, -4)), (0.9, (-28, 0, -4))]),
    'shin_right': seq('rotation', [(0, (40, 0, 0)), (0.3, (75, 0, 0)), (0.5, (10, 0, 0)), (0.9, (40, 0, 0))]),
    'shin_left': seq('rotation', [(0, (40, 0, 0)), (0.3, (75, 0, 0)), (0.5, (10, 0, 0)), (0.9, (40, 0, 0))]),
    'tail': seq('rotation', [(0, (0, 0, 0)), (0.5, (30, 0, 0)), (0.9, (0, 0, 0))]),
})

anim('cower', 1.2, 'once', {    # scared of the light: shields its eyes and shrinks back
    'root': seq('position', [(0, (0, CROUCH, 0)), (0.2, (0, CROUCH - 1.5, 2)), (1.0, (0, CROUCH - 1.5, 2)), (1.2, (0, CROUCH, 0))]),
    'body': merge(seq('rotation', [(0, (HUNCH, 0, 0)), (0.2, (HUNCH + 15, 0, 0)), (1.0, (HUNCH + 15, 0, 0)), (1.2, (HUNCH, 0, 0))]),
                  wave('rotation', 1.2, 'z', 3, freq=8)),
    'head': seq('rotation', [(0, (-HUNCH, 0, 0)), (0.2, (-HUNCH + 20, 25, 0)), (1.0, (-HUNCH + 20, 25, 0)), (1.2, (-HUNCH, 0, 0))]),
    'arm_right': seq('rotation', [(0, (-HUNCH, 0, 6)), (0.2, (-125, 0, -35)), (1.0, (-125, 0, -35)), (1.2, (-HUNCH, 0, 6))]),
    'forearm_right': seq('rotation', [(0, (-8, 0, 0)), (0.2, (-60, 0, 0)), (1.0, (-60, 0, 0)), (1.2, (-8, 0, 0))]),
    'arm_left': seq('rotation', [(0, (-HUNCH, 0, -6)), (0.2, (-115, 0, 30)), (1.0, (-115, 0, 30)), (1.2, (-HUNCH, 0, -6))]),
    'forearm_left': seq('rotation', [(0, (-8, 0, 0)), (0.2, (-70, 0, 0)), (1.0, (-70, 0, 0)), (1.2, (-8, 0, 0))]),
    'ear_right': hold('rotation', 1.2, (0, 0, -25)),
    'ear_left': hold('rotation', 1.2, (0, 0, 25)),
    'eyelids': seq('position', [(0, (0, 0, 0)), (0.2, LIDS_SHUT), (1.0, LIDS_SHUT), (1.2, (0, 0, 0))], interp='linear'),
    'tail': hold('rotation', 1.2, (40, 0, 0)),
})

anim('taunt', 1.5, 'once', {    # wags a claw and waves the tail tip at you
    'body': merge(hunch(1.5, (-6, 0, 0)), wave('rotation', 1.5, 'z', 7, freq=2)),
    'head': merge(head_up(1.5, -4), wave('rotation', 1.5, 'z', -12, freq=2)),
    'arm_right': hold('rotation', 1.5, (-115, 0, 10)),
    'forearm_right': merge(hold('rotation', 1.5, (-40, 0, 0)), wave('rotation', 1.5, 'z', 25, freq=4)),
    'tail': hold('rotation', 1.5, (0, 0, 35)),
    'tail_tip': wave('rotation', 1.5, 'z', 35, freq=4),
    'hat': wave('rotation', 1.5, 'z', 8, freq=2),
    'pompom': wave('rotation', 1.5, 'z', 30, freq=2),
})

anim('hurt', 0.35, 'once', {
    'body': seq('rotation', [(0, (HUNCH, 0, 0)), (0.1, (HUNCH - 20, 0, 8)), (0.35, (HUNCH, 0, 0))]),
    'head': seq('rotation', [(0, (-HUNCH, 0, 0)), (0.1, (-HUNCH - 15, 0, -10)), (0.35, (-HUNCH, 0, 0))]),
    'eyelids': seq('position', [(0, (0, 0, 0)), (0.05, LIDS_SHUT), (0.25, LIDS_SHUT), (0.35, (0, 0, 0))], interp='linear'),
    'ear_right': seq('rotation', [(0, (0, 0, 0)), (0.1, (0, 0, 30)), (0.35, (0, 0, 0))]),
    'ear_left': seq('rotation', [(0, (0, 0, 0)), (0.1, (0, 0, -30)), (0.35, (0, 0, 0))]),
})

anim('death', 1.0, 'hold', {    # writhes, then bursts apart into smoke
    'root': [*seq('scale', [(0, (1, 1, 1)), (0.5, (1.1, 0.9, 1.1)), (0.7, (1.4, 0.6, 1.4)), (1.0, (0.0, 0.0, 0.0))]),
             *seq('position', [(0, (0, CROUCH, 0)), (0.7, (0, CROUCH - 1, 0))])],
    'body': merge(seq('rotation', [(0, (HUNCH, 0, 0)), (0.5, (HUNCH - 30, 0, 0))]), wave('rotation', 1.0, 'z', 10, freq=6)),
    'head': seq('rotation', [(0, (-HUNCH, 0, 0)), (0.5, (-HUNCH - 30, 0, 0))]),
    'arm_right': seq('rotation', [(0, (-HUNCH, 0, 6)), (0.5, (-150, 0, 40))]),
    'arm_left': seq('rotation', [(0, (-HUNCH, 0, -6)), (0.5, (-150, 0, -40))]),
    'eyelids': hold('position', 1.0, LIDS_SHUT),
})


if __name__ == '__main__':
    img = M.build_texture(paint)
    M.write(HERE, img)
    glow = Image.new('RGBA', img.size, (0, 0, 0, 0))
    src, dst = img.load(), glow.load()
    for p in GLOW:
        dst[p] = src[p]
    glow.save(os.path.join(HERE, 'shadow_imp_glowmask.png'))
    print('glowmask pixels:', len(GLOW))
