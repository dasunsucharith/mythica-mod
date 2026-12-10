"""
Shadow Crow - one of Krampus's crows (Chapter 4: they chase the sleigh). A ragged black crow
with a violet sheen, glowing red eyes under a cross brow, an iron collar with a little bell
(Krampus's bells), and wing feathers that smoulder ember-red at the tips.

    python art/crow/build_crow.py
    python tools/bbmodel_to_geckolib.py art/crow/shadow_crow.bbmodel shadow_crow

Writes shadow_crow.png and shadow_crow_glowmask.png (eyes and ember tips glow).
"""
import os, sys
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(HERE), 'lib'))
from cubegen import Model, clamp, mix, mul  # noqa: E402

M = Model('shadow_crow', size=128, seed=1225)
bone, box = M.bone, M.box

# ============================================================================ RIG (faces -Z)
bone('root', None, (0, 0, 0))
bone('body', 'root', (0, 5, 0))
bone('head', 'body', (0, 7.5, -4))
bone('beak_lower', 'head', (0, 7.75, -8.5))
bone('tail', 'body', (0, 6.5, 5))
bone('wing_right', 'body', (3, 7.75, -2))
bone('wing_right_tip', 'wing_right', (10, 7.75, -2))
bone('wing_left', 'body', (-3, 7.75, -2))
bone('wing_left_tip', 'wing_left', (-10, 7.75, -2))
bone('leg_right', 'body', (1.5, 3.5, 0.5))
bone('leg_left', 'body', (-1.5, 3.5, 0.5))

# body: a plump teardrop, chest puffed forward
box('body', (-3, 3.5, -3.5), (3, 8.5, 5), 'feathers')
box('body', (-2.5, 3, -4.5), (2.5, 7.5, -3), 'chest')
box('body', (-2, 4, 5), (2, 7.5, 6.5), 'feathers')
# collar and bell
box('body', (-2.75, 6.25, -5.25), (2.75, 7.25, -3), 'collar')
box('body', (-0.75, 4.75, -5.75), (0.75, 6.25, -4.5), 'bell')
# head, brow, beak
box('head', (-2.5, 6.5, -8.5), (2.5, 11, -3.5), 'head')
box('head', (-2.6, 9.75, -8.75), (2.6, 10.5, -6), 'brow', rot=('x', -12), origin=[0, 10, -8])
box('head', (-0.5, 10.5, -6), (0.5, 12, -3.5), 'crest', rot=('x', -25), origin=[0, 11, -4])
box('head', (-1, 8, -11.5), (1, 9.5, -8.5), 'beak')
box('head', (-0.6, 7.4, -12), (0.6, 8.6, -11.5), 'beak')            # hooked tip
box('beak_lower', (-0.85, 7, -11), (0.85, 7.75, -8.5), 'beak_low')
# tail: a fan of ragged feathers
box('tail', (-2.5, 6, 5), (2.5, 6.75, 12), 'tail')
box('tail', (-3.5, 6.1, 9), (3.5, 6.65, 12.5), 'tail')
# wings: inner panel + feathered tip (thin slabs)
for side, sx in (('right', 1), ('left', -1)):
    x1, x2 = sorted((3 * sx, 10 * sx))
    box(f'wing_{side}', (x1, 7.25, -3), (x2, 8, 5), 'wing', mirror=sx < 0)
    x1, x2 = sorted((10 * sx, 17 * sx))
    box(f'wing_{side}_tip', (x1, 7.4, -2.5), (x2, 7.9, 4), 'wing_tip', mirror=sx < 0)
# legs: thin shanks and three-toed feet
for side, sx in (('right', 1), ('left', -1)):
    x1, x2 = sorted((1 * sx, 2 * sx))
    box(f'leg_{side}', (x1, 0.5, 0), (x2, 3.5, 1), 'leg')
    x1, x2 = sorted((0.5 * sx, 2.5 * sx))
    box(f'leg_{side}', (x1, 0, -1.75), (x2, 0.5, 1.25), 'foot')

# ============================================================================ TEXTURE
BLACK = (24, 20, 32); BLACK_LT = (44, 36, 60); SHEEN = (80, 56, 120); SHEEN_LT = (118, 84, 170)
CHEST = (34, 28, 46)
EYE = (255, 54, 40); EYE_LT = (255, 210, 120)
BEAK = (40, 38, 46); BEAK_LT = (74, 72, 84)
IRON = (86, 88, 98); IRON_LT = (130, 132, 144); GOLD = (214, 170, 70); GOLD_LT = (250, 220, 130)
EMBER = (255, 96, 40); EMBER_DK = (190, 40, 30); LEG = (52, 48, 58)
CLEAR = None
rng = M.rng
GLOW = set()


def feather():
    r = rng.random()
    return SHEEN if r < 0.05 else BLACK_LT if r < 0.3 else BLACK


def paint(px, e, face, rect):
    u1, v1, u2, v2 = rect
    w, h = u2 - u1, v2 - v1
    m = e['mat']

    def put(i, j, c, glow=False):
        if c is None:
            px[u1 + i, v1 + j] = (0, 0, 0, 0)
            return
        px[u1 + i, v1 + j] = clamp(c[:3]) + (c[3] if len(c) == 4 else 255,)
        if glow:
            GLOW.add((u1 + i, v1 + j))

    for j in range(h):
        for i in range(w):
            c, g = (255, 0, 255), False
            if m == 'feathers':
                c = feather()
                if face == 'up' and (i + j * 2) % 5 == 0:
                    c = SHEEN_LT                                    # violet sheen down the back
                if face == 'down':
                    c = BLACK
            elif m == 'chest':
                c = CHEST if (i + j) % 3 else BLACK_LT
            elif m == 'head':
                c, g = head_px(face, i, j, w, h)
            elif m == 'brow':
                c = BLACK if face != 'up' else BLACK_LT
            elif m == 'crest':
                c = feather()
                if j == 0 and i % 2:
                    c = CLEAR
            elif m in ('beak', 'beak_low'):
                c = BEAK_LT if j == 0 and face != 'down' else BEAK
            elif m == 'collar':
                c = IRON_LT if (i % 3 == 0) else IRON                # chain links
            elif m == 'bell':
                c = GOLD_LT if (i == 0 and j == 0) else GOLD
                if face == 'down' and i == w // 2:
                    c = BLACK
            elif m == 'tail':
                c = feather()
                if face in ('up', 'down'):
                    tip = j >= h - 2 if face == 'up' else j <= 1
                    if tip and i % 2:
                        c = CLEAR                                   # ragged ends
                    elif tip:
                        c, g = (EMBER_DK if face == 'up' else BLACK), face == 'up'
            elif m in ('wing', 'wing_tip'):
                c, g = wing_px(e, m, face, i, j, w, h)
            elif m in ('leg', 'foot'):
                c = LEG
            put(i, j, c, g)


def wing_px(e, m, face, i, j, w, h):
    """Up/down faces carry the feathers: bands running front-to-back, the tip panel's ends cut
    into ragged finger feathers that smoulder ember-red."""
    if face not in ('up', 'down'):
        return (BLACK, False) if m == 'wing' else (CLEAR, False)
    right = e['frm'][0] >= 0
    # u: 0 at the body side, 1 at the outer edge (up face: column 0 is -X)
    col = (i + 0.5) / w
    u = col if right else 1 - col
    if e.get('mirror'):
        u = 1 - u
    back = (j + 0.5) / h                       # 0 front edge, 1 trailing edge
    if face == 'down':
        back = 1 - back
    if m == 'wing':
        if back > 0.82 and (i % 2):
            return CLEAR, False                # feather notches along the trailing edge
        c = feather()
        if back < 0.2:
            c = BLACK_LT                       # coverts along the leading edge
        return c, False
    # tip: finger feathers, separated by gaps, longest in the middle
    finger = int(u * 6)
    gap = (i % 2 == 1) and u > 0.35
    length = 0.95 - 0.12 * abs(finger - 3)
    if back > length or (gap and back > 0.45):
        return CLEAR, False
    if back > length - 0.18 or u > 0.92:
        return (EMBER if rng.random() < 0.6 else EMBER_DK), True
    return feather(), False


def head_px(face, i, j, w, h):
    """Head 5 wide x 4.5 tall x 5 deep. Eyes on the sides near the front, glowing red."""
    if face == 'up':
        return feather(), False
    if face == 'down':
        return BLACK, False
    if face in ('east', 'west'):
        front = i if face == 'east' else w - 1 - i     # column nearest the beak
        if front in (0, 1) and j == 1:
            return (EYE_LT if front == 0 else EYE), True
        if front in (0, 1) and j == 2:
            return EYE, True
        return feather(), False
    if face == 'north':
        if j == 1 and i in (0, w - 1):
            return EYE, True                   # eyes just visible from the front
        return BLACK if rng.random() < 0.7 else BLACK_LT, False
    return feather(), False


# ============================================================================ ANIMATIONS
seq, wave, merge, hold, anim = M.seq, M.wave, M.merge, M.hold, M.anim
FOLD = 80           # wings folded back along the body when perched


def wings_flap(L, amp, freq=1, rest=0):
    return {
        'wing_right': wave('rotation', L, 'z', amp, freq=freq, offset=(0, 0, rest)),
        'wing_left': wave('rotation', L, 'z', -amp, freq=freq, offset=(0, 0, -rest)),
        'wing_right_tip': wave('rotation', L, 'z', amp * 0.6, phase=0.6, freq=freq),
        'wing_left_tip': wave('rotation', L, 'z', -amp * 0.6, phase=0.6, freq=freq),
    }


def folded(L):
    return {
        'wing_right': hold('rotation', L, (0, FOLD, -12)),       # swung back along the body
        'wing_left': hold('rotation', L, (0, -FOLD, 12)),
        'wing_right_tip': hold('rotation', L, (0, 8, -4)),       # primaries reach past the tail
        'wing_left_tip': hold('rotation', L, (0, -8, 4)),
    }


anim('idle', 3.0, 'loop', {
    **folded(3.0),
    'head': seq('rotation', [(0, (0, 0, 0)), (0.8, (0, 0, 0)), (1.0, (0, 25, 10)), (1.8, (0, 25, 10)), (2.0, (-10, -20, -8)),
                             (2.7, (-10, -20, -8)), (3.0, (0, 0, 0))]),
    'tail': wave('rotation', 3.0, 'x', 4),
    'body': wave('rotation', 3.0, 'x', 2, phase=0.5),
})

anim('fly', 0.5, 'loop', {
    **wings_flap(0.5, 40),
    'body': merge(hold('rotation', 0.5, (8, 0, 0)), wave('position', 0.5, 'y', 0.6, phase=1.4)),
    'head': hold('rotation', 0.5, (-8, 0, 0)),
    'tail': hold('rotation', 0.5, (-6, 0, 0)),
    'leg_right': hold('rotation', 0.5, (70, 0, 0)),
    'leg_left': hold('rotation', 0.5, (70, 0, 0)),
})

anim('glide', 2.0, 'loop', {
    **wings_flap(2.0, 6, rest=4),
    'body': merge(hold('rotation', 2.0, (5, 0, 0)), wave('rotation', 2.0, 'z', 6)),
    'head': hold('rotation', 2.0, (-5, 0, 0)),
    'tail': wave('rotation', 2.0, 'y', 8, phase=0.5),
    'leg_right': hold('rotation', 2.0, (70, 0, 0)),
    'leg_left': hold('rotation', 2.0, (70, 0, 0)),
})

anim('dive', 0.6, 'loop', {         # swooping at you: wings swept back, talons forward
    'wing_right': hold('rotation', 0.6, (0, 50, 10)),
    'wing_left': hold('rotation', 0.6, (0, -50, -10)),
    'wing_right_tip': hold('rotation', 0.6, (0, 20, 0)),
    'wing_left_tip': hold('rotation', 0.6, (0, -20, 0)),
    'body': hold('rotation', 0.6, (28, 0, 0)),
    'head': hold('rotation', 0.6, (-22, 0, 0)),
    'beak_lower': hold('rotation', 0.6, (22, 0, 0)),
    'leg_right': hold('rotation', 0.6, (-40, 0, 0)),
    'leg_left': hold('rotation', 0.6, (-40, 0, 0)),
})

anim('caw', 0.8, 'once', {
    **folded(0.8),
    'head': seq('rotation', [(0, (0, 0, 0)), (0.15, (-25, 0, 0)), (0.6, (-25, 0, 0)), (0.8, (0, 0, 0))]),
    'beak_lower': seq('rotation', [(0, (0, 0, 0)), (0.15, (35, 0, 0)), (0.3, (15, 0, 0)), (0.45, (35, 0, 0)),
                                   (0.6, (0, 0, 0)), (0.8, (0, 0, 0))]),
    'body': seq('rotation', [(0, (0, 0, 0)), (0.15, (-8, 0, 0)), (0.6, (-8, 0, 0)), (0.8, (0, 0, 0))]),
})

anim('hurt', 0.4, 'once', {
    'body': seq('rotation', [(0, (0, 0, 0)), (0.1, (-15, 0, 12)), (0.4, (0, 0, 0))]),
    'head': seq('rotation', [(0, (0, 0, 0)), (0.1, (10, 0, -15)), (0.4, (0, 0, 0))]),
})


if __name__ == '__main__':
    img = M.build_texture(paint)
    M.write(HERE, img)
    glow = Image.new('RGBA', img.size, (0, 0, 0, 0))
    src, dst = img.load(), glow.load()
    for p in GLOW:
        dst[p] = src[p]
    glow.save(os.path.join(HERE, 'shadow_crow_glowmask.png'))
    print('glowmask pixels:', len(GLOW))
