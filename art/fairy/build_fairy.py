"""
Snow Fairy - a tiny glowing winter spirit. Built from the reference sheet (art/fairy/reference.webp):
frosty pale skin, big ice-blue eyes with white lashes, rosy freckled cheeks, pointed ears,
silver-white hair with a side ponytail fading to blue, a crown of ice crystals, two pairs of
see-through dragonfly wings with frost veins, a layered snowflake-petal dress (white over
blue) with a silver belt and snowflake charm, crystal bracelets, bare pointed feet, and a
glowing lantern hanging from her right hand.

    python art/fairy/build_fairy.py
    python tools/bbmodel_to_geckolib.py art/fairy/snow_fairy.bbmodel snow_fairy
    "<blender.exe>" -b --python art/lib/preview.py -- art/fairy/snow_fairy.bbmodel D:/Blender/fairy

Writes snow_fairy.png (wings are semi-transparent, so the renderer uses a translucent render
type) and snow_fairy_glowmask.png (crystals, eyes, lantern light and wing veins glow).
"""
import math, os, sys
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(HERE), 'lib'))
from cubegen import Model, clamp, mix, mul  # noqa: E402

M = Model('snow_fairy', size=128, seed=2512)
bone, box = M.bone, M.box

# ============================================================================ RIG
LEG = 7             # feet dangle below the dress
H = 14.5            # bottom of the head
T = H + 8           # top of the head
bone('root', None, (0, 0, 0))
bone('body', 'root', (0, LEG, 0))
bone('head', 'body', (0, H, 0))
bone('eyelids', 'head', (0, H + 4, -3.5))
bone('ponytail', 'head', (-2, T, 1))
bone('crown', 'head', (0, T, -2.5))
bone('wing_right_upper', 'body', (0.75, 12.5, 1.3))   # +X is her right (model faces -Z)
bone('wing_right_lower', 'body', (0.75, 11, 1.3))
bone('wing_left_upper', 'body', (-0.75, 12.5, 1.3))
bone('wing_left_lower', 'body', (-0.75, 11, 1.3))
bone('arm_right', 'body', (2.5, 13.5, 0))
bone('lantern', 'arm_right', (2.6, 8, 0))
bone('arm_left', 'body', (-2.5, 13.5, 0))
bone('leg_right', 'root', (1, LEG, 0))
bone('leg_left', 'root', (-1, LEG, 0))

# ---- dress: blue petal layer under a white petal layer, bodice, silver belt, charm
box('body', (-4.5, 5, -3.5), (4.5, 8.5, 3.5), 'petals_blue')
box('body', (-3.75, 7.5, -2.75), (3.75, 10.5, 2.75), 'petals_white')
box('body', (-2, 10, -1.25), (2, 14, 1.25), 'bodice')
box('body', (-2, 10, -1.25), (2, 10.75, 1.25), 'belt', inflate=0.25)
box('body', (-0.75, 9.5, -1.8), (0.75, 11, -1.55), 'charm')
box('body', (-0.75, 14, -0.5), (0.75, 14.75, 0.5), 'skin')

# ---- head, hair, ears
box('head', (-4, H, -3.5), (4, T, 3.5), 'head')
box('head', (-4.25, T, -3.75), (4.25, T + 1.25, 3.75), 'hair')
box('head', (-4.25, H + 5.5, -3.9), (4.25, T, -3.5), 'fringe')
box('head', (3.5, H + 0.5, -3.9), (4.4, H + 6, -2), 'lock')
box('head', (-4.4, H + 0.5, -3.9), (-3.5, H + 6, -2), 'lock')
box('head', (-4.25, H + 1, 3.5), (4.25, T, 4.25), 'hair_back')
box('head', (4, H + 0.75, -1.5), (4.3, T, 3.5), 'hair')
box('head', (-4.3, H + 0.75, -1.5), (-4, T, 3.5), 'hair')
box('eyelids', (0.5, H + 2.5, -3.45), (3.5, H + 5.6, -3.2), 'lid')        # hidden in the face;
box('eyelids', (-3.5, H + 2.5, -3.45), (-0.5, H + 5.6, -3.2), 'lid')      # blinking slides them out
for sx in (1, -1):
    x1, x2 = sorted((4.2 * sx, 6 * sx))
    box('head', (x1, H + 3.5, -0.5), (x2, H + 5, 0.5), 'ear', rot=('z', -28 * sx), origin=[4.2 * sx, H + 4.25, 0])

# ---- crown of ice crystals
box('crown', (-3.5, T + 0.25, -3.9), (3.5, T + 1, -3.4), 'silver')
box('crown', (-0.75, T + 0.5, -3.25), (0.75, T + 4.5, -1.75), 'crystal_big', rot=('y', 45), origin=[0, T, -2.5])
for x, hgt in ((1.75, 2.5), (-1.75, 2.5), (3.1, 1.75), (-3.1, 1.75)):
    box('crown', (x - 0.5, T + 0.5, -3.6), (x + 0.5, T + 0.5 + hgt, -2.6), 'crystal', rot=('y', 45), origin=[x, T, -3.1])

# ---- the side ponytail sweeping up and over to her left, silver fading to blue
box('ponytail', (-3.5, T, 0), (0, T + 3, 3.5), 'pony_a')
box('ponytail', (-6, T + 2.5, 0.25), (-1.5, T + 6, 3.75), 'pony_a')
box('ponytail', (-8.5, T + 1.5, 0.5), (-5, T + 5.5, 3.75), 'pony_b')
box('ponytail', (-9.25, T - 2, 1), (-6.5, T + 2, 3.5), 'pony_c')
box('ponytail', (-8.5, T - 4, 1.5), (-6.75, T - 1.5, 3.25), 'pony_c')

# ---- arms with crystal bracelets; the lantern hangs from her right hand
for side, sx in (('right', 1), ('left', -1)):
    bn = f'arm_{side}'
    x1, x2 = sorted((2 * sx, 3.25 * sx))
    box(bn, (x1, 8.5, -0.6), (x2, 13.75, 0.6), 'skin')
    box(bn, (x1, 9, -0.6), (x2, 10, 0.6), 'bracelet', inflate=0.25)
    box(bn, (x1 + 0.1, 7.75, -0.5), (x2 - 0.1, 8.5, 0.5), 'skin')

box('lantern', (2.45, 6.4, -0.15), (2.75, 8.1, 0.15), 'iron')
box('lantern', (1.1, 5.9, -1.5), (4.1, 6.5, 1.5), 'iron')
box('lantern', (2.2, 6.5, -0.4), (3.0, 6.9, 0.4), 'iron')
box('lantern', (1.35, 2.9, -1.25), (3.85, 5.9, 1.25), 'glass')
box('lantern', (1.1, 2.4, -1.5), (4.1, 2.9, 1.5), 'iron')

# ---- legs: slim, bare, pointed toes
for side, sx in (('right', 1), ('left', -1)):
    bn = f'leg_{side}'
    x1, x2 = sorted((0.25 * sx, 1.75 * sx))
    box(bn, (x1, 1, -0.75), (x2, LEG, 0.75), 'skin')
    x1, x2 = sorted((0.45 * sx, 1.55 * sx))
    box(bn, (x1, 0, -1.25), (x2, 1, 0.5), 'skin')

# ---- wings: flat, zero-thickness panels (both sides textured), upper pair bigger
for side, sx in (('right', 1), ('left', -1)):
    x1, x2 = sorted((0.75 * sx, 12.75 * sx))
    box(f'wing_{side}_upper', (x1, 11.5, 1.3), (x2, 21.5, 1.3), 'wing_upper')
    x1, x2 = sorted((0.75 * sx, 9.25 * sx))
    box(f'wing_{side}_lower', (x1, 4, 1.35), (x2, 12, 1.35), 'wing_lower')


# ============================================================================ TEXTURE
SKIN = (244, 236, 246); SKIN_SH = (222, 210, 230)
CHEEK = (246, 176, 196); FRECKLE = (150, 200, 240)
HAIR = (214, 216, 232); HAIR_SH = (184, 186, 210); HAIR_LT = (240, 242, 250)
BLUE = (150, 204, 240); BLUE_LT = (196, 228, 250); BLUE_DK = (104, 168, 222)
WHITE = (252, 252, 255); PETAL_SH = (222, 230, 244)
SILVER = (178, 184, 200); SILVER_DK = (132, 138, 156)
EYE = (52, 136, 226); EYE_DK = (30, 84, 170); EYE_LT = (140, 210, 255)
LASH = (255, 255, 255); MOUTH = (214, 118, 146)
ICE = (176, 236, 255); ICE_LT = (236, 252, 255); ICE_DK = (110, 196, 240)
GOLD = (255, 214, 110); GOLD_LT = (255, 244, 196); IRON = (98, 100, 112)
EAR = (248, 196, 206)
CLEAR = None
rng = M.rng
GLOW = set()          # texture pixels that also go in the glowmask


def noise(c, a=0.06):
    return None if c is None else mul(c, 1 - a / 2 + a * rng.random())


def hair_px(j=0, h=1):
    r = rng.random()
    return HAIR_LT if r < 0.10 else HAIR_SH if r < 0.22 else HAIR


def paint(px, e, face, rect):
    u1, v1, u2, v2 = rect
    w, h = u2 - u1, v2 - v1
    m = e['mat']

    def put(i, j, c, glow=False):
        if c is None:
            px[u1 + i, v1 + j] = (0, 0, 0, 0)
            return
        a = c[3] if len(c) == 4 else 255
        px[u1 + i, v1 + j] = clamp(c[:3]) + (a,)
        if glow:
            GLOW.add((u1 + i, v1 + j))

    for j in range(h):
        for i in range(w):
            c, g = (255, 0, 255), False
            if m == 'head':
                c, g = head_px(face, i, j, w, h)
            elif m == 'skin':
                c = noise(SKIN, 0.03) if face != 'down' else SKIN_SH
            elif m in ('hair', 'hair_back', 'lock'):
                c = hair_px()
                if m == 'lock' and face in ('north', 'east', 'west') and j == h - 1 and i % 2:
                    c = CLEAR
                if m == 'hair_back' and face == 'south' and j >= h - 1 and i % 2:
                    c = CLEAR
            elif m == 'fringe':
                c = hair_px()
                if face == 'north' and j == h - 1 and i % 3 != 1:
                    c = CLEAR                                   # wispy bangs
            elif m == 'lid':
                c = SKIN_SH
            elif m == 'ear':
                c = EAR if face in ('north', 'south') and i == (0 if e['frm'][0] > 0 else w - 1) else noise(SKIN, 0.03)
            elif m in ('pony_a', 'pony_b', 'pony_c'):
                t = {'pony_a': 0.0, 'pony_b': 0.35, 'pony_c': 0.75}[m] + 0.2 * j / max(1, h - 1)
                base = mix(HAIR, BLUE, min(1, t))
                c = mul(base, 1.06) if rng.random() < 0.2 else mul(base, 0.92) if rng.random() < 0.25 else base
            elif m == 'silver':
                c = SILVER if (i + j) % 3 else SILVER_DK
            elif m in ('crystal', 'crystal_big'):
                c = ICE_LT if j == 0 or rng.random() < 0.25 else ICE if rng.random() < 0.7 else ICE_DK
                g = True
            elif m == 'bodice':
                c = noise(WHITE, 0.03)
                if face == 'north' and (i, j) in ((1, 1), (2, 2), (1, 3), (0, 2), (2, 0)):
                    c, g = ICE, True                            # frost snowflake on the chest
                if face in ('north', 'south') and j == 0 and i % 2 == 0:
                    c = BLUE_LT                                 # petal neckline
            elif m == 'belt':
                c = SILVER if i % 2 else SILVER_DK
            elif m == 'charm':
                c, g = (ICE_LT if (i + j) % 2 else ICE), True
            elif m in ('petals_white', 'petals_blue'):
                c = petal_px(m, face, i, j, w, h)
            elif m == 'bracelet':
                c = ICE_LT if (i + j) % 2 else ICE
                g = True
            elif m == 'iron':
                c = IRON if (i + j) % 3 else mul(IRON, 1.3)
            elif m == 'glass':
                edge = i == 0 or i == w - 1 or (face in ('up', 'down'))
                c = IRON if edge else (GOLD_LT if 0 < j < h - 1 and 0 < i < w - 1 and (i + j) % 3 == 0 else GOLD)
                g = not edge
            elif m in ('wing_upper', 'wing_lower'):
                c, g = wing_px(e, m, face, i, j, w, h)
            put(i, j, c, g)


def petal_px(m, face, i, j, w, h):
    """Overlapping pointed petals: rows of downward points along the hem, see-through between."""
    white = m == 'petals_white'
    base = WHITE if white else BLUE
    sh = PETAL_SH if white else BLUE_DK
    lt = WHITE if white else BLUE_LT
    if face == 'up':
        return CLEAR if not white else noise(base, 0.03)
    if face == 'down':
        return sh
    k = i % 3
    if j == h - 1 and k != 1:
        return CLEAR                                            # petal tips
    if j == h - 2 and k == 2 and (i // 3) % 2:
        return CLEAR
    if k == 1:
        return lt if j < h - 1 else sh                          # petal midrib
    if rng.random() < 0.08:
        return (232, 246, 255) if not white else (214, 234, 252)   # glitter
    return base if j < h - 2 else mix(base, sh, 0.4)


def wing_px(e, m, face, i, j, w, h):
    """Dragonfly wing: a leaf shape running from the root (by the body) out to the tip, glassy
    cyan with white frost veins and a sparkling white rim. u = 0 at the root, 1 at the tip;
    v = 0 at the bottom edge, 1 at the top."""
    if face not in ('north', 'south'):
        return CLEAR, False
    right = e['frm'][0] >= 0
    col = (i + 0.5) / w
    # north faces run from +X on the left; south faces from -X on the left
    outer_on_left = (face == 'north') == right
    u = 1 - col if outer_on_left else col
    v = 1 - (j + 0.5) / h
    if m == 'wing_upper':
        cx, cy, rx, ry = 0.5, 0.18 + 0.62 * u, 0.5, 0.26 + 0.08 * math.sin(math.pi * u)
    else:
        cx, cy, rx, ry = 0.5, 0.78 - 0.55 * u, 0.5, 0.25 + 0.06 * math.sin(math.pi * u)
    d = ((u - cx) / rx) ** 2 + ((v - cy) / ry) ** 2
    if d > 1.0:
        return CLEAR, False
    if d > 0.72:
        return (250, 254, 255, 235), True                       # frosty rim
    along = abs(v - cy) < 0.06                                  # main vein
    branch = any(abs((v - cy) - s * (u - b) * 1.1) < 0.05 and u > b for b, s in ((0.25, 1), (0.25, -1), (0.55, 1), (0.55, -1)))
    if along or branch:
        return (240, 250, 255, 200), True
    if rng.random() < 0.05:
        return (255, 255, 255, 220), True                       # glitter
    return (178, 232, 250, 130), False


def head_px(face, i, j, w, h):
    """Head 8 wide x 8 tall x 7 deep. North face: column 0 is her right (+X)."""
    if face in ('up', 'south'):
        return hair_px(), False
    if face == 'down':
        return SKIN_SH, False
    if face in ('east', 'west'):
        front = (w - 1 - i) if face == 'east' else i
        if j <= 2 or front >= 3:
            return hair_px(), False
        return (CHEEK if (j == 5 and front == 0) else noise(SKIN, 0.03)), False
    if j <= 1:
        return hair_px(), False
    # big sparkly eyes: columns 1-2 and 5-6, rows 3-5, white lashes above
    if j == 2 and i in (0, 1, 2, 5, 6, 7):
        return (EYE_DK, False) if i in (1, 2, 5, 6) else (LASH, False)      # upper lid line, white lashes
    if 3 <= j <= 5 and i in (1, 2, 5, 6):
        inner = i in (2, 5)
        if j == 3:
            return (WHITE, True) if not inner else (EYE_DK, True)
        if j == 4:
            return (EYE, True) if not inner else (EYE_LT, True)
        return (EYE_LT, True) if not inner else (EYE, True)
    if j == 5 and i in (0, 7):
        return CHEEK, False
    if j == 6:
        if i in (0, 7):
            return (FRECKLE, True) if i == 0 else (CHEEK, False)
        if i in (1, 6):
            return CHEEK, False
        if i in (3, 4):
            return MOUTH, False                                 # little smile
    if j == 5 and i in (3, 4):
        return SKIN_SH if i == 3 else noise(SKIN, 0.03), False  # tiny nose shadow
    return noise(SKIN, 0.03), False


# ============================================================================ ANIMATIONS
kf, seq, wave, merge, hold, anim = M.kf, M.seq, M.wave, M.merge, M.hold, M.anim
LIDS_SHUT = (0, 0, -0.5)
ARM_OUT = 22                    # arms rest slightly out from the body
WINGS = ('wing_right_upper', 'wing_right_lower', 'wing_left_upper', 'wing_left_lower')


def wings(L, amp, freq, rest=8):
    """Fast flutter: each wing swings around its root (Y axis), the pairs slightly out of phase."""
    out = {}
    for name in WINGS:
        s = 1 if 'right' in name else -1
        ph = 0 if 'upper' in name else 0.9
        out[name] = wave('rotation', L, 'y', amp * s, phase=ph, freq=freq, offset=(0, rest * s, 0))
    return out


def lantern_hang(L, arm_z):
    """Keeps the lantern hanging straight down whatever the arm is doing (z only)."""
    return hold('rotation', L, (0, 0, -arm_z))


anim('flutter', 0.24, 'loop', wings(0.24, 22, 1))
anim('glide', 1.0, 'loop', wings(1.0, 12, 1, rest=5))

anim('idle', 3.0, 'loop', {
    'root': wave('position', 3.0, 'y', 0.8),
    'body': wave('rotation', 3.0, 'z', 2, phase=0.6),
    'head': merge(wave('rotation', 3.0, 'z', 3, phase=1.2), wave('rotation', 3.0, 'x', 2, phase=0.3)),
    'ponytail': wave('rotation', 3.0, 'z', 5, phase=1.8),
    'arm_right': merge(hold('rotation', 3.0, (-10, 0, ARM_OUT)), wave('rotation', 3.0, 'z', 3)),
    'arm_left': merge(hold('rotation', 3.0, (0, 0, -ARM_OUT)), wave('rotation', 3.0, 'z', -3)),
    'lantern': merge(hold('rotation', 3.0, (10, 0, -ARM_OUT)), wave('rotation', 3.0, 'z', 6, phase=0.8)),
    'leg_right': merge(hold('rotation', 3.0, (10, 0, 0)), wave('rotation', 3.0, 'x', 6)),
    'leg_left': merge(hold('rotation', 3.0, (4, 0, 0)), wave('rotation', 3.0, 'x', -6)),
})

anim('fly', 1.2, 'loop', {
    'root': wave('position', 1.2, 'y', 0.5, freq=2),
    'body': hold('rotation', 1.2, (22, 0, 0)),
    'head': hold('rotation', 1.2, (-16, 0, 0)),
    'ponytail': merge(hold('rotation', 1.2, (-25, 0, 0)), wave('rotation', 1.2, 'z', 8, freq=2)),
    'arm_right': hold('rotation', 1.2, (30, 0, ARM_OUT + 10)),
    'arm_left': hold('rotation', 1.2, (30, 0, -ARM_OUT - 10)),
    'lantern': merge(hold('rotation', 1.2, (-40, 0, -ARM_OUT - 10)), wave('rotation', 1.2, 'x', 10, freq=2)),
    'leg_right': merge(hold('rotation', 1.2, (40, 0, 0)), wave('rotation', 1.2, 'x', 10, freq=2)),
    'leg_left': merge(hold('rotation', 1.2, (30, 0, 0)), wave('rotation', 1.2, 'x', -10, freq=2)),
})

anim('blink', 4.0, 'loop', {
    'eyelids': seq('position', [(0, (0, 0, 0)), (3.4, (0, 0, 0)), (3.45, LIDS_SHUT), (3.6, LIDS_SHUT),
                                (3.7, (0, 0, 0)), (4.0, (0, 0, 0))], interp='linear'),
})
anim('eyes_closed', 1.0, 'loop', {'eyelids': hold('position', 1.0, LIDS_SHUT)})

anim('twirl', 1.0, 'once', {
    'root': merge(seq('rotation', [(0, (0, 0, 0)), (1.0, (0, 360, 0))], interp='linear'),
                  seq('position', [(0, (0, 0, 0)), (0.5, (0, 2, 0)), (1.0, (0, 0, 0))])),
    'arm_right': hold('rotation', 1.0, (0, 0, 70)),
    'arm_left': hold('rotation', 1.0, (0, 0, -70)),
    'lantern': hold('rotation', 1.0, (0, 0, -70)),
    'ponytail': hold('rotation', 1.0, (0, 0, 25)),
})

anim('wave', 1.5, 'once', {
    'arm_left': seq('rotation', [(0, (0, 0, -ARM_OUT)), (0.25, (0, 0, -150)), (0.5, (0, 0, -125)), (0.75, (0, 0, -150)),
                                 (1.0, (0, 0, -125)), (1.25, (0, 0, -150)), (1.5, (0, 0, -ARM_OUT))]),
    'head': seq('rotation', [(0, (0, 0, 0)), (0.3, (0, 0, -10)), (1.2, (0, 0, -10)), (1.5, (0, 0, 0))]),
})

anim('beckon', 1.6, 'once', {  # "follow me!": leans in, curls her hand towards herself, flies off
    'body': seq('rotation', [(0, (0, 0, 0)), (0.3, (-12, 0, 0)), (1.3, (-12, 0, 0)), (1.6, (0, 0, 0))]),
    'arm_left': seq('rotation', [(0, (0, 0, -ARM_OUT)), (0.3, (-80, 0, -10)), (0.55, (-110, 0, -10)), (0.8, (-80, 0, -10)),
                                 (1.05, (-110, 0, -10)), (1.3, (-80, 0, -10)), (1.6, (0, 0, -ARM_OUT))]),
    'head': seq('rotation', [(0, (0, 0, 0)), (0.3, (0, 0, 12)), (1.3, (0, 0, 12)), (1.6, (0, 0, 0))]),
})

anim('lantern_up', 1.6, 'once', {
    'arm_right': seq('rotation', [(0, (0, 0, ARM_OUT)), (0.3, (-165, 0, 10)), (1.3, (-165, 0, 10)), (1.6, (0, 0, ARM_OUT))]),
    'lantern': seq('rotation', [(0, (0, 0, -ARM_OUT)), (0.3, (165, 0, -10)), (1.3, (165, 0, -10)), (1.6, (0, 0, -ARM_OUT))]),
    'head': seq('rotation', [(0, (0, 0, 0)), (0.3, (-20, 0, 0)), (1.3, (-20, 0, 0)), (1.6, (0, 0, 0))]),
    'root': seq('position', [(0, (0, 0, 0)), (0.4, (0, 1.5, 0)), (1.2, (0, 1.5, 0)), (1.6, (0, 0, 0))]),
})

anim('shy', 1.8, 'once', {     # hides her face behind her free hand, peeks out
    'arm_left': seq('rotation', [(0, (0, 0, -ARM_OUT)), (0.3, (-105, 0, 30)), (1.5, (-105, 0, 30)), (1.8, (0, 0, -ARM_OUT))]),
    'head': seq('rotation', [(0, (0, 0, 0)), (0.3, (14, 0, 0)), (1.0, (14, 0, 0)), (1.2, (8, -15, 0)), (1.5, (8, -15, 0)),
                             (1.8, (0, 0, 0))]),
    'body': seq('rotation', [(0, (0, 0, 0)), (0.3, (8, 15, 0)), (1.5, (8, 15, 0)), (1.8, (0, 0, 0))]),
    'eyelids': seq('position', [(0, (0, 0, 0)), (0.3, LIDS_SHUT), (1.0, LIDS_SHUT), (1.05, (0, 0, 0)), (1.8, (0, 0, 0))],
                   interp='linear'),
})

anim('happy_spin', 1.4, 'once', {
    'root': merge(seq('rotation', [(0, (0, 0, 0)), (1.0, (0, 720, 0)), (1.4, (0, 720, 0))]),
                  seq('position', [(0, (0, 0, 0)), (0.5, (0, 3, 0)), (1.0, (0, 3, 0)), (1.4, (0, 0, 0))])),
    'arm_right': hold('rotation', 1.4, (-160, 0, 20)),
    'arm_left': hold('rotation', 1.4, (-160, 0, -20)),
    'lantern': hold('rotation', 1.4, (160, 0, -20)),
    'leg_right': hold('rotation', 1.4, (30, 0, 0)),
    'leg_left': hold('rotation', 1.4, (-10, 0, 0)),
    'eyelids': hold('position', 1.4, LIDS_SHUT),
})


if __name__ == '__main__':
    img = M.build_texture(paint)
    M.write(HERE, img)
    glow = Image.new('RGBA', img.size, (0, 0, 0, 0))
    src, dst = img.load(), glow.load()
    for p in GLOW:
        dst[p] = src[p]
    glow.save(os.path.join(HERE, 'snow_fairy_glowmask.png'))
    print('glowmask pixels:', len(GLOW))
