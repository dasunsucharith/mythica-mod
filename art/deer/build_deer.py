"""
Wild deer for the North Pole: a shy reindeer-sized deer with a muted wild-brown coat, a pale
belly and throat, a white rump patch and tail, dark hooves and plain antlers (no harness,
bells or magic). Antlers are their own bone so the renderer shows them only on bucks; does
and fawns go without. Fawns use the same model, scaled down, with deer_fawn.png (spotted).

    python art/deer/build_deer.py
    python tools/bbmodel_to_geckolib.py art/deer/deer.bbmodel deer
    "<blender.exe>" -b --python art/lib/preview.py -- <abs path>/art/deer/deer.bbmodel D:/Blender/deer
"""
import math, os, sys
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(HERE), 'lib'))
from cubegen import Model, clamp, mix, mul  # noqa: E402

M = Model('deer', size=128, seed=1903)
bone, box = M.bone, M.box

# ============================================================================ RIG
LEG = 12
BODY_Y1, BODY_Y2 = 11, 19.5
HY = 25
HT = HY + 7
HZ1, HZ2 = -11.5, -5.5
FZ, BZ = -6, 8
bone('root', None, (0, 0, 8))
bone('body', 'root', (0, 15, 0))
bone('neck', 'body', (0, 19, -7.5))
bone('head', 'neck', (0, HY + 1, -8))
bone('antlers', 'head', (0, HT, -7.5))
bone('eyelids', 'head', (0, HY + 4, HZ1))
bone('mouth', 'head', (0, HY + 1, HZ1 - 3))
bone('ear_right', 'head', (3.5, HY + 5.5, -7))
bone('ear_left', 'head', (-3.5, HY + 5.5, -7))
bone('tail', 'body', (0, 18.5, 10))
for side, sx in (('right', 1), ('left', -1)):
    bone(f'leg_front_{side}', 'body', (2.75 * sx, LEG, FZ))
    bone(f'leg_back_{side}', 'body', (2.75 * sx, LEG, BZ))

box('body', (-4.25, BODY_Y1, -8.5), (4.25, BODY_Y2, 10), 'body')
box('body', (-4.5, 12.5, -9.5), (4.5, 18.5, -6), 'chest')
box('neck', (-2.5, 17.5, -9.5), (2.5, 27, -5), 'neck')

box('tail', (-1.5, 15.5, 10), (1.5, 19, 11.75), 'tail')

box('head', (-3.25, HY, HZ1), (3.25, HT, HZ2), 'head')
box('head', (-2, HY, HZ1 - 3.5), (2, HY + 2.75, HZ1), 'muzzle')
box('eyelids', (0.6, HY + 2.5, HZ1 + 0.05), (2.6, HY + 5.6, HZ1 + 0.3), 'lid')
box('eyelids', (-2.6, HY + 2.5, HZ1 + 0.05), (-0.6, HY + 5.6, HZ1 + 0.3), 'lid')
box('mouth', (-1.25, HY + 0.25, HZ1 - 3.45), (1.25, HY + 1.25, HZ1 - 3.2), 'mouth')
for side, sx in (('right', 1), ('left', -1)):
    x1, x2 = sorted((3.25 * sx, 7 * sx))
    box(f'ear_{side}', (x1, HY + 4.75, -7.75), (x2, HY + 6.5, -6.25), 'ear',
        rot=('z', 22 * sx), origin=[3.25 * sx, HY + 5.5, -7])

# plain branching antlers, a little smaller than Juniper's
AZ = (-8.25, -6.75)
for sx in (1, -1):
    def seg(x1, y1, x2, y2, z=AZ):
        a, b = sorted((x1 * sx, x2 * sx))
        box('antlers', (a, y1, z[0]), (b, y2, z[1]), 'antler', rot=('x', 15), origin=[0, HT, -7.5])
    seg(1.25, HT, 2.5, HT + 3.5)
    seg(2.5, HT + 2.25, 5.5, HT + 3.5)
    seg(4.25, HT + 3.5, 5.5, HT + 7)
    seg(5.5, HT + 5.5, 9, HT + 6.75)
    seg(7.75, HT + 6.75, 9, HT + 9.5)
    seg(2.5, HT + 3.5, 3.75, HT + 7)
    seg(1.25, HT + 2, 2.5, HT + 3, z=(-10, -8.25))
    seg(1.25, HT + 3, 2.5, HT + 5, z=(-10, -9))

for side, sx in (('right', 1), ('left', -1)):
    for end, cz in (('front', FZ), ('back', BZ)):
        bn = f'leg_{end}_{side}'
        x1, x2 = sorted((1.5 * sx, 4 * sx))
        box(bn, (x1, 1.25, cz - 1.25), (x2, LEG + 0.5, cz + 1.25), 'leg')
        x1, x2 = sorted((1.4 * sx, 4.1 * sx))
        box(bn, (x1, 0, cz - 1.35), (x2, 1.25, cz + 1.35), 'hoof')
        if end == 'back':
            x1, x2 = sorted((1.0 * sx, 4.5 * sx))
            box(bn, (x1, 8, cz - 1.75), (x2, LEG + 1.5, cz + 1.75), 'haunch')

# ============================================================================ TEXTURE
COAT = (128, 88, 60); COAT_DK = (100, 66, 44); COAT_LT = (148, 106, 74)
PALE = (214, 192, 160); PALE_LT = (232, 216, 190)
WHITE = (244, 240, 232)
NOSE = (40, 30, 28)
HOOF = (46, 34, 30); HOOF_LT = (70, 52, 44)
ANTLER = (190, 164, 120); ANTLER_DK = (150, 124, 86); ANTLER_LT = (214, 192, 150)
EYE = (40, 26, 18); EYE_DK = (16, 10, 8); LASH = (24, 16, 12)
MOUTH_IN = (90, 34, 36); EAR_IN = (226, 196, 178)
rng = M.rng
FAWN = '--fawn' in sys.argv


def noise(c, a=0.06):
    return None if c is None else mul(c, 1 - a / 2 + a * rng.random())


def fur(base=COAT, dk=COAT_DK, lt=COAT_LT, a=0.05):
    r = rng.random()
    return noise(lt if r < 0.08 else dk if r < 0.2 else base, a)


def front_dist(face, i, w):
    return (w - 1 - i) if face == 'east' else i


def paint(px, e, face, rect):
    u1, v1, u2, v2 = rect
    w, h = u2 - u1, v2 - v1
    m = e['mat']
    for j in range(h):
        for i in range(w):
            c = (255, 0, 255)
            if m == 'body':
                c = body_px(face, i, j, w, h)
            elif m == 'chest':
                c = noise(PALE, 0.04) if face in ('north', 'down') or j >= h - 2 else fur()
            elif m == 'neck':
                c = noise(PALE_LT, 0.04) if face == 'north' else fur()
            elif m == 'head':
                c = head_px(face, i, j, w, h)
            elif m == 'muzzle':
                if face == 'north':
                    c = NOSE if j <= 1 and 1 <= i <= w - 2 else noise(PALE_LT, 0.03)
                elif face == 'up':
                    c = NOSE if j == 0 else noise(COAT_LT, 0.04)
                else:
                    c = noise(PALE if j >= h - 1 else COAT_LT, 0.04)
            elif m == 'lid':
                c = LASH if j == h - 1 else COAT_LT
            elif m == 'mouth':
                c = MOUTH_IN
            elif m == 'ear':
                inner = face == 'north' and 0 < j < h - 1 and 0 < i < w - 1
                c = EAR_IN if inner else fur()
            elif m == 'antler':
                c = ANTLER_LT if (face == 'up' or rng.random() < 0.15) else ANTLER_DK if rng.random() < 0.25 else ANTLER
            elif m == 'tail':
                c = noise(WHITE, 0.03) if face in ('south', 'down') else fur(COAT_DK, COAT_DK, COAT)
            elif m == 'leg':
                c = fur(COAT_DK, COAT_DK, COAT) if face != 'north' or j < h // 2 else noise(PALE, 0.05)
                if face in ('up', 'down'):
                    c = COAT
            elif m == 'haunch':
                c = noise(WHITE, 0.03) if face == 'south' and i in range(1, w - 1) else fur()
            elif m == 'hoof':
                split = face in ('north', 'south') and i == w // 2
                c = (14, 10, 8) if split else (HOOF_LT if j == 0 else HOOF)
            px[u1 + i, v1 + j] = clamp(c[:3]) + (255,)


def body_px(face, i, j, w, h):
    if face == 'down':
        return noise(PALE, 0.04)
    if face == 'south':
        # white rump patch around the tail
        return noise(WHITE, 0.03) if 1 <= i <= w - 2 and j <= h - 3 else fur()
    if face == 'up':
        c = fur(COAT_DK, COAT_DK, COAT)
        if FAWN and (i * 7 + j * 5) % 11 == 0 and 1 <= i <= w - 2:
            return noise(WHITE, 0.03)
        return c
    if face in ('east', 'west'):
        if FAWN and j <= h - 4 and (i * 5 + j * 3) % 9 == 0 and 2 <= front_dist(face, i, w) <= w - 3:
            return noise(WHITE, 0.03)          # fawn spots along the back and flanks
        if j >= h - 2:
            return noise(PALE, 0.04)
        if j == h - 3:
            return noise(mix(COAT, PALE, 0.5), 0.04)
        if j <= 1:
            return fur(COAT_DK, COAT_DK, COAT)  # darker saddle along the spine
    return fur()


def head_px(face, i, j, w, h):
    if face == 'up':
        return fur(COAT_DK, COAT_DK, COAT)
    if face == 'down':
        return noise(PALE, 0.04)
    if face == 'south':
        return fur()
    if face in ('east', 'west'):
        fd = front_dist(face, i, w)
        if j >= h - 2:
            return noise(PALE, 0.04)
        return fur(COAT_LT, COAT, COAT_LT) if fd <= 2 else fur()
    # face: dark eyes with a pale ring, pale chin
    if 1 <= j <= 4 and i in (0, 1, 4, 5):
        outer = i in (0, 5)
        if j == 1:
            return noise(PALE_LT, 0.03)
        return EYE_DK if outer or j == 4 else (WHITE if j == 2 and not outer else EYE)
    if j >= h - 2:
        return noise(PALE_LT, 0.03)
    return fur(COAT_LT, COAT, COAT_LT)


# ============================================================================ ANIMATIONS
kf, seq, wave, merge, hold, anim = M.kf, M.seq, M.wave, M.merge, M.hold, M.anim
LIDS_SHUT = (0, 0, -0.5)

anim('idle', 4.0, 'loop', {
    'body': wave('position', 4.0, 'y', 0.12),
    'neck': wave('rotation', 4.0, 'x', 2, phase=0.5),
    'head': merge(wave('rotation', 4.0, 'y', 8, phase=1.0), wave('rotation', 4.0, 'x', -2, phase=0.3)),
    'tail': seq('rotation', [(0, (0, 0, 0)), (2.6, (0, 0, 0)), (2.7, (-30, 0, 0)), (2.85, (0, 0, 0)), (3.0, (-30, 0, 0)),
                             (3.15, (0, 0, 0)), (4.0, (0, 0, 0))]),
    'ear_right': seq('rotation', [(0, (0, 0, 0)), (1.2, (0, 0, 0)), (1.3, (0, 0, 20)), (1.45, (0, 0, 0)), (4.0, (0, 0, 0))]),
    'ear_left': seq('rotation', [(0, (0, 0, 0)), (3.3, (0, 0, 0)), (3.4, (0, 0, -20)), (3.55, (0, 0, 0)), (4.0, (0, 0, 0))]),
})

WL = 0.9
anim('walk', WL, 'loop', {
    'leg_front_right': wave('rotation', WL, 'x', 24),
    'leg_back_left': wave('rotation', WL, 'x', 24),
    'leg_front_left': wave('rotation', WL, 'x', -24),
    'leg_back_right': wave('rotation', WL, 'x', -24),
    'body': wave('position', WL, 'y', 0.35, freq=2),
    'neck': wave('rotation', WL, 'x', 3, freq=2, phase=0.6),
    'head': wave('rotation', WL, 'x', -2, freq=2, phase=0.6),
    'tail': wave('rotation', WL, 'x', -6, freq=2),
})

BL = 0.5     # bounding run: front legs together, back legs together, tail flagged up
anim('run', BL, 'loop', {
    'leg_front_right': wave('rotation', BL, 'x', 50, phase=0),
    'leg_front_left': wave('rotation', BL, 'x', 50, phase=0.3),
    'leg_back_right': wave('rotation', BL, 'x', 48, phase=math.pi),
    'leg_back_left': wave('rotation', BL, 'x', 48, phase=math.pi + 0.3),
    'body': merge(wave('rotation', BL, 'x', 7, phase=math.pi / 2), wave('position', BL, 'y', 1.6, phase=math.pi / 2)),
    'neck': merge(hold('rotation', BL, (-10, 0, 0)), wave('rotation', BL, 'x', -6, phase=math.pi / 2)),
    'ear_right': hold('rotation', BL, (25, 0, -10)),
    'ear_left': hold('rotation', BL, (25, 0, 10)),
    'tail': hold('rotation', BL, (-70, 0, 0)),
})

anim('blink', 4.2, 'loop', {
    'eyelids': seq('position', [(0, (0, 0, 0)), (3.6, (0, 0, 0)), (3.65, LIDS_SHUT), (3.8, LIDS_SHUT),
                                (3.9, (0, 0, 0)), (4.2, (0, 0, 0))], interp='linear'),
})

anim('graze', 3.0, 'once', {
    'neck': seq('rotation', [(0, (0, 0, 0)), (0.5, (62, 0, 0)), (2.5, (62, 0, 0)), (3.0, (0, 0, 0))]),
    'head': seq('rotation', [(0, (0, 0, 0)), (0.5, (22, 0, 0)), (2.5, (22, 0, 0)), (3.0, (0, 0, 0))]),
    'mouth': seq('position', [(0, (0, 0, 0)), (0.7, (0, 0, 0)), (0.8, (0, 0, -0.4)), (1.0, (0, 0, 0)), (1.2, (0, 0, -0.4)),
                              (1.4, (0, 0, 0)), (1.6, (0, 0, -0.4)), (1.8, (0, 0, 0)), (3.0, (0, 0, 0))], interp='linear'),
    'tail': seq('rotation', [(0, (0, 0, 0)), (1.2, (0, 0, 0)), (1.3, (-30, 0, 0)), (1.45, (0, 0, 0)), (3.0, (0, 0, 0))]),
})

anim('alert', 2.0, 'once', {    # head snaps up, ears forward, frozen still
    'neck': seq('rotation', [(0, (0, 0, 0)), (0.2, (-16, 0, 0)), (1.7, (-16, 0, 0)), (2.0, (0, 0, 0))]),
    'head': seq('rotation', [(0, (0, 0, 0)), (0.2, (8, 0, 0)), (1.7, (8, 0, 0)), (2.0, (0, 0, 0))]),
    'ear_right': seq('rotation', [(0, (0, 0, 0)), (0.2, (-25, 0, -10)), (1.7, (-25, 0, -10)), (2.0, (0, 0, 0))]),
    'ear_left': seq('rotation', [(0, (0, 0, 0)), (0.2, (-25, 0, 10)), (1.7, (-25, 0, 10)), (2.0, (0, 0, 0))]),
    'tail': seq('rotation', [(0, (0, 0, 0)), (0.2, (-50, 0, 0)), (1.7, (-50, 0, 0)), (2.0, (0, 0, 0))]),
})


if __name__ == '__main__':
    img = M.build_texture(paint)
    if FAWN:
        img.save(os.path.join(HERE, 'deer_fawn.png'))
    else:
        M.write(HERE, img)
    print('ok', 'fawn' if FAWN else 'deer')
