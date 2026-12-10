"""
Santa's sleigh, for the Prologue crash. No reference sheet: a classic red-lacquer sleigh
with gold swirl trim and curled gold runners, a green velvet seat, a burlap sack of presents,
a wooden crate holding the glowing Christmas Star, a lantern on a post at the front and a
pair of snapped reins trailing where the reindeer broke free.

    python art/sleigh/build_sleigh.py
    python tools/bbmodel_to_geckolib.py art/sleigh/sleigh.bbmodel sleigh
    "<blender.exe>" -b --python art/lib/preview.py -- D:/.../art/sleigh/sleigh.bbmodel D:/Blender/sleigh

Animations: fly (runaway wobble), tumble (falling out of the sky), crashed (buried nose-first,
a runner snapped, the crate burst open and the Star gone). sleigh_glowmask.png lights the
lantern, the Star and the crate's cracks.
"""
import math, os, random, sys
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(HERE), 'lib'))
from cubegen import Model, clamp, mix, mul  # noqa: E402

M = Model('sleigh', size=128, seed=2512)
bone, box = M.bone, M.box
rng = random.Random(7)

# ============================================================================ RIG
bone('root', None, (0, 0, 0))
bone('body', 'root', (0, 5, 0))
bone('runner_right', 'root', (8, 1, 0))
bone('runner_left', 'root', (-8, 1, 0))
bone('seat', 'body', (0, 11, 12))
bone('sack', 'body', (-4, 11, -6))
bone('crate', 'body', (4.5, 11, -1.5))
bone('crate_lid', 'crate', (4.5, 18, -5))
bone('star', 'crate', (4.5, 16, -1.5))
bone('lantern_post', 'body', (-7.5, 11, -13))
bone('lantern', 'lantern_post', (-7.5, 21, -15.5))
bone('reins', 'body', (0, 10, -18))

# ---- runners: a long gold bar with a curl at the front, three struts up to the tub
for side, sx in (('right', 1), ('left', -1)):
    bn = f'runner_{side}'
    x1, x2 = sorted((7 * sx, 9 * sx))
    box(bn, (x1, 0, -19), (x2, 1.5, 22), 'gold', name='runner')
    box(bn, (x1, 0, 22), (x2, 3, 23.5), 'gold', name='runner_tail')
    box(bn, (x1, 0, -22), (x2, 9, -19.5), 'gold', name='runner_front', rot=('x', -12), origin=[8 * sx, 0.5, -20])
    box(bn, (x1, 8, -24), (x2, 10, -19), 'gold', name='runner_curl', rot=('x', -12), origin=[8 * sx, 0.5, -20])
    box(bn, (x1, 6.5, -24.5), (x2, 8.5, -22.5), 'gold', name='runner_curl_tip', rot=('x', -12), origin=[8 * sx, 0.5, -20])
    for z in (-12, 3, 17):
        box(bn, (x1 + 0.4, 1.5, z - 0.75), (x2 - 0.4, 5.2, z + 0.75), 'gold_dk', name='strut')

# ---- the tub: floor at y 11, low walls with a gold rim, a tall back
FY = 11
box('body', (-9, 5, -12), (9, FY, 20), 'red', name='tub')
box('body', (-9, 5, -18), (9, 11, -11), 'red', name='dash', rot=('x', 22), origin=[0, 5, -12])
for sx in (1, -1):
    x1, x2 = sorted((8 * sx, 9 * sx))
    box('body', (x1, FY, -12), (x2, 15, 18), 'red', name='wall')
    box('body', (x1 - 0.2, 14.6, -12.2), (x2 + 0.2, 15.6, 18), 'gold', name='rim')
box('body', (-8, FY, -12), (8, 15, -11), 'red', name='wall_front')
box('body', (-9.2, 14.6, -12.4), (9.2, 15.6, -11), 'gold', name='rim')
box('body', (-9.3, 4.6, -12.3), (9.3, 5.6, 20.3), 'gold_dk', name='trim_bottom')
box('body', (-9.4, 10.2, -18.8), (9.4, 11.2, -11), 'gold', name='trim_dash', rot=('x', 22), origin=[0, 5, -12])
box('body', (-9, FY, 18), (9, 21, 21), 'red', name='backrest')
box('body', (-9.4, 20.6, 17.7), (9.4, 21.6, 21.3), 'gold', name='trim_back')
for sx in (1, -1):                       # little scroll finials on the back corners
    box('body', (8.2 * sx - 1, 21.4, 18.5), (8.2 * sx + 1, 23.4, 20.5), 'gold', name='finial')

# ---- seat
box('seat', (-8, FY, 9), (8, FY + 2.5, 17), 'velvet', name='cushion')
box('seat', (-8, FY + 2.5, 16.4), (8, FY + 8, 18), 'velvet', name='seat_back')

# ---- sack of presents (front left of the floor, where the driver can reach it)
SY = FY
box('sack', (-8, SY, -10), (-0.5, SY + 7, -2.5), 'sack')
box('sack', (-7, SY + 7, -9), (-1.5, SY + 8.5, -3.5), 'sack', name='sack_top')
box('sack', (-5, SY + 8.5, -7.1), (-3.5, SY + 10, -5.4), 'rope', name='sack_tie')
PRESENTS = [((-7.6, SY + 7, -9.6), 3.0, 'present_r'), ((-3.0, SY + 7.4, -9.4), 2.5, 'present_g'),
            ((-7.0, SY + 7.8, -6), 2.4, 'present_b'), ((-3.2, SY + 8, -5.6), 2.2, 'present_y')]
for (x, y, z), sz, mat in PRESENTS:
    box('sack', (x, y, z), (x + sz, y + sz, z + sz), mat, name='present', rot=('y', rng.choice((-14, 9, 18))),
        origin=[x + sz / 2, y, z + sz / 2])
box('sack', (1, SY, -10), (4, SY + 3, -7), 'present_g', name='present')
box('sack', (4.5, SY, -9.5), (7.5, SY + 2.5, -6.5), 'present_b', name='present')

# ---- the Star's crate (front right) and the Star poking out
CY = FY
box('crate', (1, CY, -5), (8, CY + 6, 2), 'crate')
box('crate_lid', (0.6, CY + 6, -5.4), (8.4, CY + 7, 2.4), 'crate_lid')
box('star', (3.5, CY + 5, -2.5), (5.5, CY + 9, -0.5), 'star', name='star_v')
box('star', (2.5, CY + 6, -2.5), (6.5, CY + 8, -0.5), 'star', name='star_h')
box('star', (3.9, CY + 9, -2.1), (5.1, CY + 10.2, -0.9), 'star', name='star_tip')

# ---- lantern on a post at the front left
box('lantern_post', (-8.1, 11, -13.6), (-6.9, 22, -12.4), 'iron', name='post')
box('lantern_post', (-8.1, 21, -16), (-6.9, 22, -12.4), 'iron', name='arm')
box('lantern', (-8.1, 20.2, -16.1), (-6.9, 21, -14.9), 'iron', name='hook')
box('lantern', (-9, 16, -17), (-6, 20.2, -14), 'lamp', name='lamp')
box('lantern', (-9.3, 19.8, -17.3), (-5.7, 20.6, -13.7), 'iron', name='lamp_cap')
box('lantern', (-9.3, 15.6, -17.3), (-5.7, 16.2, -13.7), 'iron', name='lamp_base')

# ---- snapped reins trailing forwards, with jingle bells
for sx in (1, -1):
    box('reins', (4 * sx - 0.5, 9.4, -30), (4 * sx + 0.5, 10.2, -18), 'leather', name='rein')
    for z in (-21, -26):
        box('reins', (4 * sx - 0.9, 8.4, z - 0.9), (4 * sx + 0.9, 10.2, z + 0.9), 'bell', name='bell')

# ============================================================================ PAINT
RED = (176, 28, 36); RED_DK = (120, 16, 24); RED_LT = (214, 52, 56)
GOLD = (232, 178, 52); GOLD_LT = (255, 226, 120); GOLD_DK = (160, 108, 30)
VELVET = (32, 110, 52); VELVET_DK = (20, 74, 36)
SACK = (150, 112, 70); SACK_DK = (110, 80, 48)
WOOD = (150, 104, 60); WOOD_DK = (104, 68, 36)
IRON = (52, 50, 56); IRON_LT = (90, 88, 96)
LEATHER = (96, 56, 30)
STAR = (255, 232, 110); STAR_LT = (255, 252, 210)
LAMP = (255, 196, 80); LAMP_LT = (255, 238, 170)
FLOOR = (90, 46, 28)
PRESENT = {'present_r': ((200, 40, 48), GOLD), 'present_g': ((40, 140, 70), (230, 230, 240)),
           'present_b': ((60, 100, 200), (240, 220, 120)), 'present_y': ((240, 200, 60), (200, 40, 48))}
GLOW = set()


def noise(c, a=0.05):
    f = 1 + (rng.random() * 2 - 1) * a
    return clamp([v * f for v in c])


def swirl(i, j, w, h):
    """Gold scrollwork on the tub's sides: a wave with curls."""
    if h < 6 or w < 8:
        return False
    mid = h / 2
    y = mid + math.sin(i / w * math.pi * 3) * (h * 0.22)
    if abs(j - y) < 0.6:
        return True
    for k in range(1, 3):
        cx = w * k / 3
        if abs(math.hypot(i - cx, j - mid) - 1.6) < 0.5 and j < mid:
            return True
    return False


def paint(px, e, face, rect):
    u1, v1, u2, v2 = rect
    w, h = u2 - u1, v2 - v1
    m = e['mat']

    def put(i, j, c, glow=False):
        px[u1 + i, v1 + j] = clamp(c[:3]) + (255,)
        if glow:
            GLOW.add((u1 + i, v1 + j))

    for j in range(h):
        for i in range(w):
            g = False
            if m == 'red':
                c = noise(mix(RED, RED_DK, j / max(1, h - 1) * 0.5))
                if face == 'up' and e['name'] == 'tub':
                    c = noise(FLOOR if (i // 3) % 2 else mul(FLOOR, 0.85))
                elif face in ('east', 'west', 'north', 'south') and swirl(i, j, w, h):
                    c = noise(GOLD)
                elif j == 0:
                    c = RED_LT
            elif m == 'gold':
                c = noise(GOLD_LT if j == 0 or (i + j) % 7 == 0 else GOLD)
            elif m == 'gold_dk':
                c = noise(GOLD_DK)
            elif m == 'velvet':
                c = noise(VELVET if (i + j) % 4 else VELVET_DK)
                if face == 'north' and e['name'] == 'seat_back' and (i % 4 == 2 and j % 3 == 1):
                    c = GOLD                                         # buttons
            elif m == 'sack':
                c = noise(SACK if (i + 2 * j) % 3 else SACK_DK, 0.08)
            elif m == 'rope':
                c = noise((200, 170, 110) if (i + j) % 2 else (160, 130, 80))
            elif m in PRESENT:
                base, ribbon = PRESENT[m]
                c = noise(base)
                if i == w // 2 or (face in ('up', 'down') and j == h // 2) or (face not in ('up', 'down') and False):
                    c = ribbon
            elif m == 'crate':
                c = noise(WOOD if (j % 3) else WOOD_DK)
                if face in ('north', 'south', 'east', 'west', 'up') and (i * 3 + j * 5) % 11 == 0:
                    c, g = STAR, True                                # starlight leaking through the cracks
            elif m == 'crate_lid':
                c = noise(WOOD_DK if i % 3 == 0 else WOOD)
            elif m == 'star':
                c, g = (STAR_LT if (i + j) % 3 == 0 else STAR), True
            elif m == 'iron':
                c = noise(IRON_LT if j == 0 else IRON)
            elif m == 'lamp':
                edge = i == 0 or i == w - 1 or j == 0 or j == h - 1
                c, g = (IRON, False) if edge else ((LAMP_LT if j == h // 2 else LAMP), True)
            elif m == 'leather':
                c = noise(LEATHER)
            elif m == 'bell':
                c = noise(GOLD_LT if j == 0 else GOLD)
            else:
                c = (255, 0, 255)
            put(i, j, c, g)


img = M.build_texture(paint)
glow = Image.new('RGBA', img.size, (0, 0, 0, 0))
gp, ip = glow.load(), img.load()
for p in GLOW:
    gp[p] = ip[p]

# ============================================================================ ANIMATIONS
S = 2.0
M.anim('fly', S, 'loop', {
    'root': [M.wave('position', S, 'y', 1.2), M.merge(M.wave('rotation', S, 'z', 5), M.wave('rotation', S, 'x', 3, phase=1.2))],
    'lantern': M.wave('rotation', S, 'x', 14, phase=0.6),
    'reins': M.wave('rotation', S, 'x', 10, freq=2),
    'star': M.wave('position', S, 'y', 0.4, freq=2),
})
T = 1.0
M.anim('tumble', T, 'loop', {
    'root': [M.wave('rotation', T, 'z', 16, offset=(14, 0, 0)), M.wave('position', T, 'y', 0.8, freq=2)],
    'lantern': M.wave('rotation', T, 'x', 30, freq=2),
    'reins': M.wave('rotation', T, 'x', 25, freq=2, offset=(-20, 0, 0)),
    'crate_lid': M.wave('rotation', T, 'z', 8, freq=3),
})
C = 1.0
M.anim('crashed', C, 'hold', {
    'root': [M.hold('rotation', C, (9, 0, -13)), M.hold('position', C, (0, -4.5, 0))],
    'runner_right': [M.hold('rotation', C, (-10, 0, 28)), M.hold('position', C, (2.5, -1, 3))],
    'crate': M.hold('rotation', C, (0, 0, 16)),
    'crate_lid': [M.hold('rotation', C, (-35, 20, 60)), M.hold('position', C, (6, -5, -2))],
    'star': M.hold('scale', C, (0, 0, 0)),
    'lantern_post': M.hold('rotation', C, (24, 0, 18)),
    'lantern': M.hold('rotation', C, (-30, 0, 0)),
    'reins': M.hold('rotation', C, (-28, 0, 0)),
    'sack': M.hold('rotation', C, (12, 0, 8)),
})

I = 3.0
M.anim('idle', I, 'loop', {       # repaired and parked (Chapter 4); the Star is still in pieces
    'root': M.wave('position', I, 'y', 0.3),
    'lantern': M.wave('rotation', I, 'x', 6, phase=0.6),
    'reins': M.wave('rotation', I, 'x', 4),
    'star': M.hold('scale', I, (0, 0, 0)),
})
M.anim('ride', S, 'loop', {       # the Chapter 4 flight: like 'fly', without the Star
    'root': [M.wave('position', S, 'y', 0.8), M.merge(M.wave('rotation', S, 'z', 3), M.wave('rotation', S, 'x', 2, phase=1.2))],
    'lantern': M.wave('rotation', S, 'x', 14, phase=0.6),
    'reins': M.wave('rotation', S, 'x', 10, freq=2),
    'star': M.hold('scale', S, (0, 0, 0)),
})
K = 0.4
M.anim('shake', K, 'loop', {      # hit! rocks side to side
    'root': [M.wave('rotation', K, 'z', 12, freq=2), M.wave('position', K, 'y', 1.0, freq=2, phase=0.5)],
    'lantern': M.wave('rotation', K, 'x', 35, freq=2),
    'reins': M.wave('rotation', K, 'x', 20, freq=2),
    'star': M.hold('scale', K, (0, 0, 0)),
})

M.write(HERE, img)
glow.save(os.path.join(HERE, 'sleigh_glowmask.png'))
