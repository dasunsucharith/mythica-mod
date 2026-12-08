"""
The elves of the North Pole: the village folk (not Pip, who has his own model). One rig for
every elf, with parts switched on per elf:

  sex    male   short swept hair, straight tunic with a short hem, belt and buckle
         female long hair with two braids, fitted bodice, a two-tier flared skirt, a sash with a bow
  job    toymaker     green and red, a little hammer
         baker        cream and red stripes, a white apron, a tray of cookies
         wrapper      plum and gold, a spool of ribbon
         lamplighter  navy and amber, a pole with a lit lantern
         mechanic     leather brown and orange, a wrench, goggles on the hat
  look   skin tone, hair colour and eye colour (3 looks per sex and job)

    python art/elf/build_elf.py              (elf.bbmodel + every texture + previews/*.bbmodel)
    python tools/bbmodel_to_geckolib.py art/elf/elf.bbmodel elf

Drawn at 0.6 scale in game like Pip (about 1.1 blocks tall with the hat).
"""
import json, math, os, sys
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(HERE), 'lib'))
from cubegen import Model, clamp, mix, mul  # noqa: E402

ASSETS = os.path.join(HERE, '..', '..', 'src', 'main', 'resources', 'assets', 'mythica', 'textures', 'entity', 'elf')
M = Model('elf', size=128, seed=2412)
bone, box = M.bone, M.box

# ============================================================================ RIG
L = 8
H = L + 8          # bottom of the head
T = H + 8          # bottom of the hat
bone('root', None, (0, 0, 0))
bone('body', 'root', (0, L, 0))
bone('outfit_m', 'body', (0, L, 0))
bone('outfit_f', 'body', (0, L, 0))
bone('apron', 'body', (0, L, 0))
bone('tray', 'body', (0, L + 5, -5))
bone('head', 'body', (0, H, -0.5))
bone('eyelids', 'head', (0, H + 4.5, -4.5))
bone('hair_m', 'head', (0, H, 0))
bone('hair_f', 'head', (0, H, 0))
bone('braid_right', 'hair_f', (3.75, H + 2, 3))
bone('braid_left', 'hair_f', (-3.75, H + 2, 3))
bone('ear_right', 'head', (4.5, H + 4.5, -0.5))
bone('ear_left', 'head', (-4.5, H + 4.5, -0.5))
bone('hat', 'head', (0, T, -0.5))
bone('goggles', 'hat', (0, T + 2, -0.5))
bone('hat_tip', 'hat', (-1, T + 7, -0.5))
bone('hat_bell', 'hat_tip', (-8, T + 3, -0.5))
bone('arm_right', 'body', (4.5, L + 7, 0))
bone('arm_left', 'body', (-4.5, L + 7, 0))
bone('tool_hammer', 'arm_right', (4.5, L + 1.5, 0))
bone('tool_wrench', 'arm_right', (4.5, L + 1.5, 0))
bone('tool_lantern', 'arm_right', (4.5, L + 1.5, 0))
bone('tool_ribbon', 'arm_left', (-4.5, L + 1.5, 0))
bone('leg_right', 'root', (2, L, 0))
bone('leg_left', 'root', (-2, L, 0))

# ---- male outfit: straight tunic, short pointed hem, belt and buckle, fur collar
box('outfit_m', (-3.5, L + 1, -2), (3.5, L + 8, 2), 'tunic')
box('outfit_m', (-4, L - 2, -2.5), (4, L + 1, 2.5), 'hem')
box('outfit_m', (-3.5, L + 1, -2), (3.5, L + 2.5, 2), 'belt', inflate=0.3)
box('outfit_m', (-1.25, L + 0.75, -2.7), (1.25, L + 2.75, -2.3), 'buckle')
box('outfit_m', (-3.5, L + 7, -2), (3.5, L + 8, 2), 'collar', inflate=0.45)

# ---- female outfit: fitted bodice, two-tier skirt flaring to the knee, sash tied in a bow
box('outfit_f', (-3.25, L + 1, -1.75), (3.25, L + 8, 1.75), 'bodice')
box('outfit_f', (-4, L - 1, -2.5), (4, L + 1.5, 2.5), 'skirt')
box('outfit_f', (-4.75, L - 4, -3.25), (4.75, L - 1, 3.25), 'skirt_hem')
box('outfit_f', (-3.25, L + 1, -1.75), (3.25, L + 2.5, 1.75), 'sash', inflate=0.3)
box('outfit_f', (-2, L + 0.5, 2.05), (2, L + 3, 2.85), 'bow')
box('outfit_f', (-3.25, L + 7, -1.75), (3.25, L + 8, 1.75), 'collar', inflate=0.45)

# ---- baker's apron (worn over either outfit) and the tray of cookies held in front
box('apron', (-2.5, L + 1.5, -2.45), (2.5, L + 6.5, -2.15), 'apron')
box('apron', (-3.5, L - 3.5, -3.65), (3.5, L + 1.5, -3.35), 'apron')
box('apron', (-3.5, L + 1.25, -3.65), (3.5, L + 1.75, -2.15), 'apron_tie')
box('tray', (-3.5, L + 4.5, -9), (3.5, L + 5, -3.5), 'tray')
for k, (x, z) in enumerate(((-2, -7.5), (0.5, -8), (2, -6), (-1, -5), (1.5, -4.5))):
    box('tray', (x - 0.75, L + 5, z - 0.75), (x + 0.75, L + 5.5, z + 0.75), 'cookie')

# ---- arms: sleeve, cuff, glove/hand
for side, sx in (('right', 1), ('left', -1)):
    bn = f'arm_{side}'
    x1, x2 = (3.5, 5.5) if sx > 0 else (-5.5, -3.5)
    rot = ('z', 8 * sx)
    org = [4.5 * sx, L + 7, 0]
    box(bn, (x1, L + 1, -1), (x2, L + 7, 1), 'arm', rot=rot, origin=org)
    box(bn, (x1, L + 2.5, -1), (x2, L + 3.5, 1), 'cuff', rot=rot, origin=org, inflate=0.35)

# ---- tools
R8 = dict(rot=('z', 8), origin=[4.5, L + 7, 0])
box('tool_hammer', (4.2, L + 1.2, -6), (4.8, L + 1.8, -0.5), 'handle', **R8)
box('tool_hammer', (3.85, L - 0.4, -7), (5.15, L + 2.4, -5.6), 'steel', **R8)
box('tool_wrench', (4.2, L + 1.2, -6.5), (4.8, L + 1.8, -0.5), 'steel', **R8)
box('tool_wrench', (3.7, L + 0.2, -7.75), (5.3, L + 2.8, -6.5), 'steel', **R8)
box('tool_wrench', (4.2, L + 1.2, -8.25), (4.8, L + 1.8, -7.75), 'steel', **R8)    # the open jaw's tongue
box('tool_lantern', (4.2, L - 2, -1.1), (4.8, L + 27, -0.5), 'pole', **R8)        # taller than the hat
box('tool_lantern', (4.2, L + 26.4, -6), (4.8, L + 27, -1.1), 'pole', **R8)       # the crook
box('tool_lantern', (4.35, L + 24.5, -5.6), (4.65, L + 26.4, -5.3), 'chain', **R8)
box('tool_lantern', (3.25, L + 21, -6.75), (5.75, L + 24, -4.25), 'lantern', **R8)
box('tool_lantern', (3.5, L + 24, -6.5), (5.5, L + 24.5, -4.5), 'lantern_cap', **R8)
box('tool_ribbon', (-5.75, L - 0.5, -2.75), (-3.25, L + 2, 0.25), 'spool', rot=('z', -8), origin=[-4.5, L + 7, 0])
box('tool_ribbon', (-5.25, L - 4, -2.25), (-4.75, L - 0.5, -1.75), 'ribbon', rot=('z', -8), origin=[-4.5, L + 7, 0])

# ---- legs and curl-toed boots
for side, sx in (('right', 1), ('left', -1)):
    bn = f'leg_{side}'
    x1, x2 = (0.5, 3.5) if sx > 0 else (-3.5, -0.5)
    box(bn, (x1, 2, -1.5), (x2, L, 1.5), 'leg')
    box(bn, (x1, 0, -1.5), (x2, 3, 1.5), 'boot', inflate=0.3)
    tx1, tx2 = (1, 3) if sx > 0 else (-3, -1)
    box(bn, (tx1, 0, -3.5), (tx2, 1.5, -1.5), 'toe')
    box(bn, (tx1, 1, -4.5), (tx2, 3, -3.5), 'toe_curl')

# ---- head, ears, eyelids
box('head', (-4.5, H, -4.5), (4.5, H + 9, 3.5), 'head')
box('head', (-0.5, H + 2, -5.2), (0.5, H + 3, -4.5), 'nose')
box('eyelids', (1.5, H + 3, -4.45), (3.5, H + 6.1, -4.15), 'lid')
box('eyelids', (-3.5, H + 3, -4.45), (-1.5, H + 6.1, -4.15), 'lid')
for side, sx in (('right', 1), ('left', -1)):
    bn = f'ear_{side}'
    o = [4.5 * sx, H + 4.5, -0.5]
    r = ('z', 24 * sx)
    xs = lambda a, b: (a * sx, b * sx)
    box(bn, (xs(4.5, 7.5)[0], H + 3, -1), (xs(4.5, 7.5)[1], H + 6, 0), 'ear', rot=r, origin=o)
    box(bn, (xs(7.5, 9.5)[0], H + 3.5, -1), (xs(7.5, 9.5)[1], H + 5.5, 0), 'ear', rot=r, origin=o)
    box(bn, (xs(9.5, 11.5)[0], H + 4, -0.75), (xs(9.5, 11.5)[1], H + 5, -0.25), 'ear', rot=r, origin=o)

# ---- hair: short and swept (male), long with braids (female)
box('hair_m', (-4.5, H + 7, -5), (4.5, H + 9, -4.5), 'fringe_m')
box('hair_m', (-4.5, H + 2, 3.5), (4.5, H + 9, 4.5), 'hair')
box('hair_m', (4.5, H + 3, -3.5), (5.25, H + 8, 4), 'hair')
box('hair_m', (-5.25, H + 3, -3.5), (-4.5, H + 8, 4), 'hair')
box('hair_f', (-4.5, H + 6, -5), (4.5, H + 9, -4.5), 'fringe_f')
box('hair_f', (3.5, H + 1, -5), (4.5, H + 6, -4.5), 'hair')
box('hair_f', (-4.5, H + 1, -5), (-3.5, H + 6, -4.5), 'hair')
box('hair_f', (-4.75, H - 3, 3.5), (4.75, H + 9, 4.75), 'hair_long')
box('hair_f', (4.5, H, -3.5), (5.25, H + 8, 4), 'hair')
box('hair_f', (-5.25, H, -3.5), (-4.5, H + 8, 4), 'hair')
for side, sx in (('right', 1), ('left', -1)):
    x1, x2 = (3, 4.75) if sx > 0 else (-4.75, -3)
    box(f'braid_{side}', (x1, H - 7, 2.25), (x2, H + 2, 3.75), 'braid')
    box(f'braid_{side}', (x1 - 0.25, H - 7.5, 2), (x2 + 0.25, H - 6.5, 4), 'braid_tie')
    box(f'braid_{side}', (x1 + 0.25, H - 9, 2.5), (x2 - 0.25, H - 7.5, 3.5), 'braid')

# ---- hat: striped band, cone flopping over, bell; goggles for the mechanic
box('hat', (-5, T, -5.5), (5, T + 2, 4.5), 'band')
box('hat', (-4.5, T + 2, -5), (4.5, T + 5, 4), 'hat')
box('hat', (-3.5, T + 5, -4), (3.5, T + 7, 3), 'hat')
box('hat_tip', (-4, T + 6, -3), (1, T + 9, 2), 'hat', rot=('z', 30), origin=[-1, T + 7, -0.5])
box('hat_tip', (-8.5, T + 5, -2.5), (-4, T + 8, 1.5), 'hat', rot=('z', -20), origin=[-4, T + 7, -0.5])
box('hat_tip', (-9.5, T + 3, -2), (-7, T + 6, 1), 'hat', rot=('z', -45), origin=[-8, T + 5.5, -0.5])
box('hat_bell', (-9, T + 1, -1.5), (-7, T + 3, 0.5), 'bell')
box('goggles', (-4.75, T + 2, -5.25), (4.75, T + 3, 4.25), 'strap', inflate=0.25)
box('goggles', (-3.75, T + 1.75, -6), (-0.75, T + 4.25, -5.25), 'lens')
box('goggles', (0.75, T + 1.75, -6), (3.75, T + 4.25, -5.25), 'lens')

# ============================================================================ COLOURS
SKINS = {'fair': (242, 202, 168), 'rosy': (236, 186, 152), 'tan': (212, 158, 116), 'brown': (164, 108, 72),
         'deep': (110, 70, 46)}
HAIRS = {'ginger': (212, 98, 36), 'blonde': (232, 194, 104), 'brown': (112, 70, 40), 'black': (42, 34, 32),
         'silver': (222, 224, 232), 'auburn': (150, 52, 36), 'strawberry': (226, 140, 96)}
EYES = {'brown': (70, 40, 26), 'green': (46, 112, 64), 'blue': (52, 92, 170), 'hazel': (112, 84, 40)}
JOBS = {
    #             main             dark            accent          accent2 (stripe)  hat
    'toymaker':   ((56, 120, 56), (40, 88, 40), (196, 38, 44), (246, 226, 220), (56, 120, 56)),
    'baker':      ((236, 222, 196), (204, 186, 156), (200, 44, 52), (250, 246, 238), (250, 248, 244)),
    'wrapper':    ((122, 62, 150), (90, 42, 112), (238, 188, 56), (250, 236, 200), (122, 62, 150)),
    'lamplighter': ((46, 62, 124), (32, 44, 92), (240, 166, 54), (250, 230, 190), (46, 62, 124)),
    'mechanic':   ((132, 88, 52), (98, 62, 36), (230, 126, 40), (242, 214, 170), (98, 62, 36)),
}
# three looks for every sex and job: (skin, hair, eyes)
LOOKS = {
    ('male', 'toymaker'): [('fair', 'brown', 'brown'), ('deep', 'black', 'brown'), ('rosy', 'ginger', 'green')],
    ('female', 'toymaker'): [('tan', 'auburn', 'hazel'), ('fair', 'blonde', 'blue'), ('brown', 'black', 'brown')],
    ('male', 'baker'): [('rosy', 'silver', 'blue'), ('brown', 'black', 'hazel'), ('fair', 'strawberry', 'green')],
    ('female', 'baker'): [('fair', 'ginger', 'green'), ('deep', 'black', 'brown'), ('tan', 'brown', 'hazel')],
    ('male', 'wrapper'): [('tan', 'blonde', 'blue'), ('fair', 'auburn', 'brown'), ('deep', 'silver', 'hazel')],
    ('female', 'wrapper'): [('brown', 'brown', 'brown'), ('rosy', 'silver', 'blue'), ('fair', 'strawberry', 'green')],
    ('male', 'lamplighter'): [('brown', 'black', 'brown'), ('fair', 'ginger', 'blue'), ('tan', 'brown', 'green')],
    ('female', 'lamplighter'): [('fair', 'blonde', 'blue'), ('deep', 'auburn', 'hazel'), ('rosy', 'black', 'brown')],
    ('male', 'mechanic'): [('fair', 'black', 'green'), ('tan', 'ginger', 'hazel'), ('brown', 'brown', 'brown')],
    ('female', 'mechanic'): [('tan', 'black', 'brown'), ('fair', 'auburn', 'green'), ('deep', 'blonde', 'hazel')],
}
GOLD = (238, 188, 56); GOLD_DK = (176, 126, 30); WHITE = (255, 255, 255)
FUR = (246, 246, 242); FUR_DK = (214, 214, 210)
BOOT = (110, 70, 40); BOOT_DK = (76, 46, 26); BOOT_LT = (140, 94, 56)
STEEL = (156, 160, 168); WOOD = (150, 100, 60); LAMP = (255, 214, 120); LAMP_DK = (226, 150, 50)
COOKIE = (196, 132, 70); COOKIE_DK = (150, 92, 44); ICING = (252, 250, 244)
MOUTH = (96, 30, 32); LIPS = (206, 96, 104); TOOTH = (250, 248, 240); CHEEK = (238, 150, 138)
CLEAR = None
rng = M.rng
V = {}     # the variant being painted: sex, job, skin, hair, eyes


def noise(c, a=0.08):
    return None if c is None else mul(c, 1 - a / 2 + a * rng.random())


def hair_px():
    h = V['hair']
    r = rng.random()
    return mul(h, 1.18) if r < 0.10 else mul(h, 0.78) if r < 0.24 else h


def paint(px, e, face, rect):
    u1, v1, u2, v2 = rect
    w, h = u2 - u1, v2 - v1
    m = e['mat']
    main, dark, acc, acc2, hatc = JOBS[V['job']]
    skin = V['skin']

    def put(i, j, c):
        px[u1 + i, v1 + j] = (0, 0, 0, 0) if c is None else clamp(c) + (255,)

    side = face in ('north', 'south', 'east', 'west')
    for j in range(h):
        for i in range(w):
            c = (255, 0, 255)
            if m == 'head':
                c = head_px(face, i, j, w, h)
            elif m in ('hair', 'hair_long', 'fringe_m', 'fringe_f'):
                c = hair_px()
                if m == 'fringe_m' and face == 'north' and j == h - 1 and i % 3 == 2:
                    c = CLEAR                                  # swept, ragged edge
                if m == 'fringe_f' and face == 'north' and j == h - 1 and i in (0, 3, 4, 5, 8):
                    c = CLEAR                                  # parted in the middle
                if m == 'hair_long' and side and j == h - 1 and i % 2:
                    c = CLEAR
            elif m == 'braid':
                c = hair_px() if (j + (i % 2)) % 3 else mul(V['hair'], 0.7)    # plaited
            elif m == 'braid_tie':
                c = noise(acc, 0.05)
            elif m == 'nose':
                c = mix(skin, CHEEK, 0.4) if face != 'up' else skin
            elif m == 'lid':
                c = mul(skin, 0.9) if j < h - 1 else mul(V['hair'], 0.5)
            elif m == 'ear':
                c = noise(skin, 0.05)
                if face == 'north' and 0 < j < h - 1:
                    c = mix(skin, CHEEK, 0.5)
            elif m == 'tunic':
                c = noise(main)
                if face == 'north' and i == w // 2 and j in (1, 3):
                    c = GOLD                                   # buttons
                if side and (i == 0 or i == w - 1):
                    c = dark
            elif m == 'hem':
                c = noise(main)
                if side:
                    k = i % 4
                    if j == h - 1:
                        c = acc if k in (1, 2) else CLEAR      # pointed hem
                    elif j == h - 2:
                        c = acc
                    elif j == h - 3 and k in (0, 3):
                        c = acc
                elif face == 'down':
                    c = dark
            elif m == 'bodice':
                c = noise(main)
                if face == 'north' and i in (w // 2 - 1, w // 2) and 2 <= j <= 5:
                    c = acc2 if (j % 2) else acc               # laced front
                if side and (i == 0 or i == w - 1):
                    c = dark
            elif m == 'skirt':
                c = noise(main)
                if side and j == h - 1:
                    c = acc2
            elif m == 'skirt_hem':
                c = noise(main if (i // 2) % 2 else mul(main, 0.92))   # pleats
                if side and j >= h - 1:
                    c = acc
                if side and j == h - 2 and i % 2 == 0:
                    c = acc2                                   # little embroidered dots
                if face == 'down':
                    c = dark
            elif m in ('belt', 'sash'):
                c = noise(BOOT if m == 'belt' else acc, 0.06)
                if side and (j == 0 or j == h - 1):
                    c = mul(c, 0.8)
            elif m == 'bow':
                c = noise(acc, 0.06)
                if face == 'south' and i == w // 2:
                    c = mul(acc, 0.75)                         # the knot
            elif m == 'buckle':
                c = GOLD if not (face == 'north' and (i, j) == (1, 1)) else BOOT
            elif m == 'collar':
                c = FUR if (i + j) % 3 else FUR_DK
            elif m == 'apron':
                c = noise((250, 250, 246), 0.04)
                if face == 'north' and e['frm'][1] < L and j == 1 and 1 <= i <= w - 2:
                    c = acc                                    # pocket stripe
            elif m == 'apron_tie':
                c = noise((240, 240, 236), 0.04)
            elif m == 'tray':
                c = noise(STEEL, 0.06) if face == 'up' else mul(STEEL, 0.8)
            elif m == 'cookie':
                c = noise(COOKIE, 0.1)
                if face == 'up' and (i + j) % 2 == 0:
                    c = ICING if rng.random() < 0.6 else COOKIE_DK
            elif m == 'arm':
                c = noise(main) if j < 4 else skin
                if face == 'up':
                    c = dark
                if face == 'down':
                    c = skin
            elif m == 'cuff':
                c = noise(acc, 0.06) if V['job'] != 'baker' else (FUR if (i + j) % 2 else FUR_DK)
            elif m == 'handle':
                c = WOOD
            elif m == 'steel':
                c = noise(STEEL, 0.1)
                if face == 'up':
                    c = mul(STEEL, 1.2)
            elif m == 'pole':
                c = noise(mul(BOOT, 0.8), 0.06)
            elif m == 'lantern':
                c = LAMP if side and 0 < i < w - 1 and 0 < j < h - 1 else noise((60, 60, 66), 0.1)
                if face in ('up', 'down'):
                    c = (60, 60, 66)
            elif m == 'chain':
                c = (54, 54, 60)
            elif m == 'lantern_cap':
                c = (54, 54, 60)
            elif m == 'spool':
                c = noise(acc, 0.06) if side else WOOD
                if side and j in (0, h - 1):
                    c = WOOD
            elif m == 'ribbon':
                c = noise(acc, 0.06)
            elif m == 'leg':
                if V['sex'] == 'female':
                    c = acc if j % 2 == 0 else acc2            # striped stockings
                else:
                    c = dark if j < 2 else (acc if j % 2 == 0 else acc2)
                c = noise(c, 0.05)
            elif m == 'boot':
                c = noise(BOOT, 0.08)
                if side and j == 0:
                    c = BOOT_LT
                if face == 'down':
                    c = BOOT_DK
            elif m in ('toe', 'toe_curl'):
                c = noise(BOOT, 0.08)
                if face == 'down':
                    c = BOOT_DK
            elif m == 'bell':
                c = noise(GOLD, 0.12)
                if side and j == h - 1:
                    c = GOLD_DK
            elif m == 'band':
                c = acc if (i // 2) % 2 == 0 else acc2
                if face in ('up', 'down'):
                    c = acc if ((i + j) // 2) % 2 == 0 else acc2
                c = noise(c, 0.05)
            elif m == 'hat':
                c = noise(hatc, 0.06)
                if rng.random() < 0.04:
                    c = mul(hatc, 1.12)
                if face == 'down':
                    c = mul(hatc, 0.8)
            elif m == 'strap':
                c = noise((70, 52, 36), 0.08)
            elif m == 'lens':
                c = (120, 190, 220) if face == 'north' and 0 < i < w - 1 and 0 < j < h - 1 else (186, 140, 60)
                if face == 'north' and (i, j) == (1, 1):
                    c = WHITE
            put(i, j, c)


def head_px(face, i, j, w, h):
    """9 wide x 9 tall x 8 deep. North face columns run from the elf's right (+X) on the
    viewer's left; rows top to bottom."""
    skin = V['skin']
    female = V['sex'] == 'female'
    if face in ('up', 'south'):
        if face == 'south' and not female and j >= 7:
            return noise(skin, 0.04)                           # the nape under short hair
        return hair_px()
    if face == 'down':
        return mul(skin, 0.9)
    if face in ('east', 'west'):
        front = (w - 1 - i) if face == 'east' else i
        if j <= 2 or front >= 3 or (j <= 4 and front >= 2):
            return hair_px()
        if female and front >= 2:
            return hair_px()
        return noise(skin, 0.04) if not (j == 6 and front == 0) else CHEEK
    c = noise(skin, 0.03)
    if j <= 1:
        return hair_px()
    eye = V['eyes']
    if j == 2:
        if female:
            return mul(V['hair'], 0.75) if i in (2, 6) else c          # fine, arched brows
        return mul(V['hair'], 0.7) if i in (1, 2, 3, 5, 6, 7) else c  # bold brows
    if 3 <= j <= 5 and i in (1, 2, 6, 7):
        inner = i in (2, 6)
        if j == 3:
            return WHITE if i in (1, 6) else eye
        if j == 4:
            return eye
        return mul(eye, 1.3) if i in (1, 6) else mul(eye, 0.8)
    if female and j == 3 and i in (0, 8):
        return (40, 28, 26)                                    # lashes flicking out
    if j == 6 and i in (0, 1, 7, 8):
        return CHEEK if female or (i + j) % 2 else mix(skin, (150, 90, 60), 0.5)   # blush / freckles
    if j == 7:
        if female:
            if i in (3, 5):
                return LIPS
            if i == 4:
                return MOUTH
        else:
            if i in (2, 6):
                return MOUTH
            if i in (3, 4, 5):
                return TOOTH if i != 4 else MOUTH
    if j == 8 and not female and i in (3, 4, 5):
        return MOUTH
    return c


# ============================================================================ ANIMATIONS
kf, seq, wave, merge, hold, anim = M.kf, M.seq, M.wave, M.merge, M.hold, M.anim
EYES_SHUT = (0, 0, -0.6)
BRAIDS = lambda length, amp, ph=0.0: {
    'braid_right': wave('rotation', length, 'x', amp, phase=ph),
    'braid_left': wave('rotation', length, 'x', amp, phase=ph + 0.4)}

anim('idle', 3.0, 'loop', {
    'body': wave('position', 3.0, 'y', 0.2, phase=math.pi / 2),
    'head': merge(wave('rotation', 3.0, 'x', 2, phase=1.0), wave('rotation', 3.0, 'z', 1.5, phase=0.4)),
    'arm_right': wave('rotation', 3.0, 'z', 2.5, phase=0.2),
    'arm_left': wave('rotation', 3.0, 'z', -2.5, phase=0.2),
    'hat_tip': wave('rotation', 3.0, 'z', 4, phase=1.4),
    'hat_bell': wave('rotation', 3.0, 'z', 8, phase=2.0),
    'ear_right': wave('rotation', 3.0, 'z', 3, phase=0.5, freq=2),
    'ear_left': wave('rotation', 3.0, 'z', -3, phase=0.5, freq=2),
    **BRAIDS(3.0, 3),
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
    **BRAIDS(WL, 8),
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
    **BRAIDS(RL, 14),
})
anim('blink', 4.0, 'loop', {
    'eyelids': seq('position', [(0, (0, 0, 0)), (3.55, (0, 0, 0)), (3.6, EYES_SHUT), (3.75, EYES_SHUT), (3.8, (0, 0, 0)),
                                (4.0, (0, 0, 0))], interp='linear'),
})
# waving uses the left arm so a tool in the right hand stays put
WAVE_UP = (-150, 0, 10)
anim('wave', 1.6, 'once', {
    'arm_left': merge(seq('rotation', [(0, (0, 0, 0)), (0.25, WAVE_UP), (1.35, WAVE_UP), (1.6, (0, 0, 0))]),
                      seq('rotation', [(0, (0, 0, 0)), (0.3, (0, 0, 0)), (0.45, (0, 0, -22)), (0.65, (0, 0, 22)),
                                       (0.85, (0, 0, -22)), (1.05, (0, 0, 22)), (1.25, (0, 0, 0)), (1.6, (0, 0, 0))])),
    'head': seq('rotation', [(0, (0, 0, 0)), (0.3, (0, 0, 8)), (1.3, (0, 0, 8)), (1.6, (0, 0, 0))]),
    'body': seq('rotation', [(0, (0, 0, 0)), (0.3, (0, 0, 3)), (1.3, (0, 0, 3)), (1.6, (0, 0, 0))]),
    'hat_bell': seq('rotation', [(0, (0, 0, 0)), (0.45, (0, 0, 25)), (0.65, (0, 0, -25)), (0.85, (0, 0, 20)),
                                 (1.05, (0, 0, -20)), (1.6, (0, 0, 0))]),
})
anim('talk', 2.0, 'loop', {
    'head': merge(wave('rotation', 2.0, 'x', 4, freq=3), wave('rotation', 2.0, 'z', 3, phase=0.7)),
    'arm_left': merge(wave('rotation', 2.0, 'x', 14, phase=0.3, offset=(-35, 0, 0)), wave('rotation', 2.0, 'z', -6)),
    'hat_tip': wave('rotation', 2.0, 'z', 6, freq=3, phase=1),
    'hat_bell': wave('rotation', 2.0, 'z', 14, freq=3, phase=1.6),
})
anim('cheer', 1.2, 'once', {
    'root': seq('position', [(0, (0, 0, 0)), (0.12, (0, -0.8, 0)), (0.35, (0, 4, 0)), (0.6, (0, 0, 0)), (0.7, (0, -0.5, 0)),
                             (0.9, (0, 0, 0)), (1.2, (0, 0, 0))]),
    'arm_right': seq('rotation', [(0, (0, 0, 0)), (0.3, (-160, 0, -25)), (0.9, (-160, 0, -25)), (1.2, (0, 0, 0))]),
    'arm_left': seq('rotation', [(0, (0, 0, 0)), (0.3, (-160, 0, 25)), (0.9, (-160, 0, 25)), (1.2, (0, 0, 0))]),
    'head': seq('rotation', [(0, (0, 0, 0)), (0.35, (-14, 0, 0)), (0.9, (-6, 0, 0)), (1.2, (0, 0, 0))]),
    'hat_tip': seq('rotation', [(0, (0, 0, 0)), (0.35, (0, 0, -25)), (0.6, (0, 0, 18)), (0.85, (0, 0, -8)), (1.2, (0, 0, 0))]),
    'eyelids': seq('position', [(0, (0, 0, 0)), (0.3, EYES_SHUT), (0.75, EYES_SHUT), (0.8, (0, 0, 0))], interp='linear'),
    **{k: seq('rotation', [(0, (0, 0, 0)), (0.35, (-30, 0, 0)), (0.7, (20, 0, 0)), (1.2, (0, 0, 0))])
       for k in ('braid_right', 'braid_left')},
})
# ---- work loops, one per job
anim('work_hammer', 2.4, 'loop', {
    'arm_right': seq('rotation', [(0, (-60, 0, 0)), (0.3, (-105, 0, 0)), (0.45, (-50, 0, 0)), (0.6, (-60, 0, 0)),
                                  (0.9, (-105, 0, 0)), (1.05, (-50, 0, 0)), (1.2, (-60, 0, 0)), (2.4, (-60, 0, 0))]),
    'arm_left': hold('rotation', 2.4, (-45, 0, -10)),
    'tool_hammer': seq('rotation', [(0, (25, 0, 0)), (0.3, (5, 0, 0)), (0.45, (45, 0, 0)), (0.6, (25, 0, 0)),
                                    (0.9, (5, 0, 0)), (1.05, (45, 0, 0)), (1.2, (25, 0, 0)), (2.4, (25, 0, 0))]),
    'head': hold('rotation', 2.4, (16, 0, 0)),
    'body': hold('rotation', 2.4, (6, 0, 0)),
})
anim('work_wrench', 2.0, 'loop', {
    'arm_right': merge(hold('rotation', 2.0, (-70, 0, 0)), wave('rotation', 2.0, 'z', 20, freq=2)),
    'tool_wrench': wave('rotation', 2.0, 'z', 35, freq=2),
    'arm_left': hold('rotation', 2.0, (-50, 0, -15)),
    'head': hold('rotation', 2.0, (14, 0, 0)),
    'body': hold('rotation', 2.0, (5, 0, 0)),
})
anim('work_wrap', 1.6, 'loop', {     # winding ribbon round a present
    'arm_left': merge(hold('rotation', 1.6, (-60, 0, 0)), wave('rotation', 1.6, 'y', 30, freq=2)),
    'arm_right': merge(hold('rotation', 1.6, (-55, 0, 0)), wave('rotation', 1.6, 'x', 12, freq=2, phase=1)),
    'head': hold('rotation', 1.6, (14, 0, 0)),
})
anim('work_light', 3.0, 'loop', {    # holding the lamp pole up to a lamp
    'arm_right': seq('rotation', [(0, (0, 0, 0)), (0.6, (-40, 0, 0)), (2.2, (-40, 0, 0)), (3.0, (0, 0, 0))]),
    'head': seq('rotation', [(0, (0, 0, 0)), (0.6, (-25, 0, 0)), (2.2, (-25, 0, 0)), (3.0, (0, 0, 0))]),
    'arm_left': wave('rotation', 3.0, 'z', -3),
})
anim('carry', 2.0, 'loop', {         # holding the cookie tray out in front
    'arm_right': hold('rotation', 2.0, (-62, 0, -8)),
    'arm_left': hold('rotation', 2.0, (-62, 0, 8)),
    'tray': wave('position', 2.0, 'y', 0.15),
})


# ============================================================================ OUTPUT
PARTS = {'sex': {'male': {'outfit_m', 'hair_m'}, 'female': {'outfit_f', 'hair_f', 'braid_right', 'braid_left'}},
         'job': {'toymaker': {'tool_hammer'}, 'baker': {'apron', 'tray'}, 'wrapper': {'tool_ribbon'},
                 'lamplighter': {'tool_lantern'}, 'mechanic': {'tool_wrench', 'goggles'}}}
OPTIONAL = set().union(*PARTS['sex'].values(), *PARTS['job'].values())


def variant_texture(sex, job, look):
    skin, hair, eyes = LOOKS[(sex, job)][look]
    V.update(sex=sex, job=job, skin=SKINS[skin], hair=HAIRS[hair], eyes=EYES[eyes])
    return M.build_texture(paint)


if __name__ == '__main__':
    os.makedirs(ASSETS, exist_ok=True)
    base = variant_texture('male', 'toymaker', 0)
    M.write(HERE, base)
    for (sex, job), looks in LOOKS.items():
        for k in range(len(looks)):
            variant_texture(sex, job, k).save(os.path.join(ASSETS, f'{job}_{sex}_{k}.png'))
    # one preview model per sex and job (look 0), showing only that elf's parts
    prev = os.path.join(HERE, 'previews')
    os.makedirs(prev, exist_ok=True)
    every = list(M.elems)
    for (sex, job) in LOOKS:
        keep = PARTS['sex'][sex] | PARTS['job'][job]
        M.elems = [e for e in every if e['bone'] not in OPTIONAL or e['bone'] in keep]
        img = variant_texture(sex, job, 0)
        name = M.name
        M.name = f'{job}_{sex}'
        M.write(prev, img)
        M.name = name
    M.elems = every
    variant_texture('male', 'toymaker', 0)
    print('elf written:', len(LOOKS) * 3, 'textures')
