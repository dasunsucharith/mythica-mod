"""
Pug companion - Minecraft-style model generator for the Mythica mod.

Builds the pug out of cubes (1 texel per model pixel, like vanilla mobs) and writes:
  art/pug/pug.bbmodel                                  Blockbench model (open/edit in Blockbench)
  art/pug/pug.png                                      texture (red collar)
  src/main/resources/assets/mythica/textures/entity/pug/<dye>.png   one texture per collar colour

Then run:   python tools/bbmodel_to_geckolib.py art/pug/pug.bbmodel pug
            "<blender.exe>" -b --python art/pug/preview_pug.py      (renders previews)

Conventions: model faces NORTH (-Z), Y up, units are pixels (16 = 1 block).
Animation values are Bedrock style: +X rotation tips the front of a bone DOWN,
negative X lifts it; +Z position moves a bone backwards.
"""
import base64, io, json, math, os, random, uuid
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
TEX_DIR = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'mythica', 'textures', 'entity', 'pug')
rng = random.Random(2512)


def uid():
    return str(uuid.UUID(int=rng.getrandbits(128)))


# ============================================================================ RIG
BONES, ORDER = {}, []


def bone(name, parent, pivot):
    BONES[name] = dict(parent=parent, pivot=list(pivot), uuid=uid())
    ORDER.append(name)


ELEMS = []


def box(bn, frm, to, mat, name=None, rot=None, origin=None, inflate=0):
    """rot = (axis, degrees); one axis only, Blockbench style."""
    frm, to = list(frm), list(to)
    for i in range(3):
        if frm[i] > to[i]:
            frm[i], to[i] = to[i], frm[i]
    ELEMS.append(dict(bone=bn, frm=frm, to=to, mat=mat, name=name or mat, rot=rot, inflate=inflate,
                      origin=origin or [(frm[i] + to[i]) / 2 for i in range(3)]))


bone('root', None, (0, 0, 0))
bone('body', 'root', (0, 5, 5))            # pivot at the rump so sitting tips the front up
bone('head', 'body', (0, 10, -4))
bone('tongue', 'head', (0, 7.6, -10.2))
bone('eyelids', 'head', (0, 13, -10))
bone('ear_left', 'head', (4.5, 14, -7))
bone('ear_right', 'head', (-4.5, 14, -7))
bone('santa_hat', 'head', (0, 14, -6.5))
bone('bell', 'body', (0, 4.6, -3.4))
bone('tail', 'body', (0, 10, 5.5))
bone('leg_front_left', 'root', (2.5, 4, -2.5))
bone('leg_front_right', 'root', (-2.5, 4, -2.5))
bone('leg_back_left', 'root', (2.5, 4, 3.5))
bone('leg_back_right', 'root', (-2.5, 4, 3.5))

# body + collar
box('body', (-4, 4, -5), (4, 10, 6), 'body')
box('body', (-4, 4, -3), (4, 10, -2), 'collar', inflate=0.4)
box('bell', (-1, 2.6, -4.6), (1, 4.6, -2.6), 'bell')

# head: skull, black muzzle with jowls, nose, brow wrinkle, shiny eyes
box('head', (-4.5, 7, -10), (4.5, 14, -3), 'head')
box('head', (-2.5, 7.5, -12), (2.5, 10.5, -10), 'muzzle')
box('head', (-3.5, 7, -11.5), (-2.5, 9.5, -9.5), 'jowl')
box('head', (2.5, 7, -11.5), (3.5, 9.5, -9.5), 'jowl')
box('head', (-1, 9.5, -12.5), (1, 10.5, -11.5), 'nose')
box('head', (-3.5, 10.5, -10.5), (3.5, 11.5, -10), 'brow')
box('head', (1.5, 11, -10.5), (3.5, 13, -10), 'eye')
box('head', (-3.5, 11, -10.5), (-1.5, 13, -10), 'eye')
box('tongue', (-1, 6.6, -12.2), (1, 7.6, -10.2), 'tongue')
# eyelids sit hidden inside the face; blinking slides them 0.6 px forward
box('eyelids', (1.4, 11, -10.0), (3.6, 13.1, -9.7), 'lid')
box('eyelids', (-3.6, 11, -10.0), (-1.4, 13.1, -9.7), 'lid')
# rose ears folding down the sides
box('ear_left', (4, 11, -8.5), (6, 14, -6.5), 'ear', rot=('z', -22.5), origin=[4.5, 14, -7])
box('ear_right', (-6, 11, -8.5), (-4, 14, -6.5), 'ear', rot=('z', 22.5), origin=[-4.5, 14, -7])

# curly cinnamon-roll tail on the rump
box('tail', (-1, 9.5, 4.5), (1, 12, 6.5), 'tail_base')
box('tail', (-1.5, 12, 2.5), (1.5, 14, 6), 'tail_curl')
box('tail', (0.5, 10.5, 2), (2.5, 12.5, 4), 'tail_tip')

# stubby legs
for name, x, z in (('leg_front_left', 2.5, -2.5), ('leg_front_right', -2.5, -2.5),
                   ('leg_back_left', 2.5, 3.5), ('leg_back_right', -2.5, 3.5)):
    box(name, (x - 1.5, 0, z - 1.5), (x + 1.5, 4, z + 1.5), 'leg')

# Santa hat (only drawn while Christmas Mode is on)
box('santa_hat', (-4, 14, -9.5), (4, 15, -3.5), 'fur_trim', inflate=0.3)
box('santa_hat', (-3, 15, -9), (3, 17, -4), 'hat')
box('santa_hat', (-2, 17, -8), (2, 19, -5), 'hat', rot=('z', 10), origin=[0, 17, -6.5])
box('santa_hat', (0, 18.5, -7.5), (2, 20.5, -5.5), 'hat', rot=('z', -35), origin=[1, 18.5, -6.5])
box('santa_hat', (2.5, 17.5, -7.5), (4.5, 19.5, -5.5), 'pompom')

# ============================================================================ TEXTURE
SIZE = 64
FAWN = (214, 178, 128)
FAWN_DARK = (176, 138, 92)
CREAM = (238, 218, 180)
MASK = (48, 40, 36)
BLACK = (26, 22, 22)
PINK = (238, 122, 142)
COLLAR_BASE = (176, 46, 38)      # vanilla red dye, replaced per colour below
GOLD = (236, 186, 58)
HAT_RED = (196, 28, 36)
WHITE = (244, 244, 240)

DYES = {  # vanilla DyeColor texture diffuse colours
    'white': 0xF9FFFE, 'orange': 0xF9801D, 'magenta': 0xC74EBD, 'light_blue': 0x3AB3DA,
    'yellow': 0xFED83D, 'lime': 0x80C71F, 'pink': 0xF38BAA, 'gray': 0x474F52,
    'light_gray': 0x9D9D97, 'cyan': 0x169C9C, 'purple': 0x8932B8, 'blue': 0x3C44AA,
    'brown': 0x835432, 'green': 0x5E7C16, 'red': 0xB02E26, 'black': 0x1D1D21,
}

collar_px = {}   # (x, y) -> brightness factor, recoloured per dye


def clamp(c):
    return tuple(max(0, min(255, int(round(v)))) for v in c)


def mul(c, f):
    return clamp([v * f for v in c])


def mix(a, b, t):
    return clamp([a[i] + (b[i] - a[i]) * t for i in range(3)])


def face_dims(e, face):
    (x1, y1, z1), (x2, y2, z2) = e['frm'], e['to']
    w, h, d = x2 - x1, y2 - y1, z2 - z1
    return {'north': (w, h), 'south': (w, h), 'east': (d, h), 'west': (d, h),
            'up': (w, d), 'down': (w, d)}[face]


def layout():
    """Shelf-pack every face; returns {elem index: {face: [u1, v1, u2, v2]}}."""
    rects = []
    for i, e in enumerate(ELEMS):
        for f in ('north', 'south', 'east', 'west', 'up', 'down'):
            w, h = face_dims(e, f)
            rects.append((max(1, math.ceil(w - 1e-6)), max(1, math.ceil(h - 1e-6)), i, f))
    rects.sort(key=lambda r: (-r[1], -r[0]))
    x = y = shelf = 0
    out = {}
    for w, h, i, f in rects:
        if x + w > SIZE:
            x, y, shelf = 0, y + shelf, 0
        if y + h > SIZE:
            raise SystemExit('texture atlas full')
        out.setdefault(i, {})[f] = [x, y, x + w, y + h]
        x += w
        shelf = max(shelf, h)
    return out


def paint(px, e, face, rect):
    u1, v1, u2, v2 = rect
    w, h = u2 - u1, v2 - v1
    m = e['mat']

    def put(i, j, c):
        px[u1 + i, v1 + j] = clamp(c) + (255,)

    for j in range(h):
        for i in range(w):
            n = 0.93 + 0.14 * rng.random()          # pixel-art mottling
            if m in ('body', 'head', 'leg', 'tail_base', 'tail_curl', 'tail_tip', 'lid', 'brow'):
                c = FAWN
                if rng.random() < 0.10:
                    c = FAWN_DARK if rng.random() < 0.6 else CREAM
                if m == 'body':
                    if face == 'down' or face == 'north':
                        c = mix(CREAM, FAWN, 0.15 * rng.random())
                    elif face in ('east', 'west') and j >= h - 2:
                        c = mix(CREAM, FAWN, 0.4)
                    elif face == 'up' and abs(i - (w - 1) / 2) < 1:
                        c = mix(FAWN_DARK, MASK, 0.35)      # the dark "trace" down a pug's back
                    elif face == 'south' and j < 2:
                        c = FAWN_DARK
                if m == 'head':
                    if face == 'north':
                        cx, cy = (w - 1) / 2, j
                        dx = abs(i - cx)
                        # black mask: rings round the eyes and the lower face
                        if (1 <= j <= 3 and 1.5 <= dx <= 4.5) or (j >= 4 and dx <= 3):
                            c = mix(MASK, BLACK, 0.3 * rng.random())
                        elif j == 0 and dx < 1.5:
                            c = FAWN_DARK
                        elif j in (1, 2) and dx < 1:
                            c = FAWN_DARK if j == 1 else FAWN
                    elif face == 'up':
                        # forehead wrinkles near the front edge
                        if j in (0, 2) and 1 <= i <= w - 2:
                            c = FAWN_DARK
                        if j == 1 and 2 <= i <= w - 3:
                            c = mix(FAWN_DARK, MASK, 0.4)
                    elif face == 'down':
                        c = mix(CREAM, FAWN, 0.3)
                    elif face in ('east', 'west'):
                        # mask wraps a little round the cheeks at the front
                        front = i if face == 'west' else w - 1 - i
                        if front == 0 and j >= 2:
                            c = MASK
                    elif face == 'south':
                        c = mix(FAWN, FAWN_DARK, 0.3)
                if m == 'brow':
                    c = FAWN_DARK if face != 'up' else FAWN
                if m == 'lid':
                    c = mix(FAWN, FAWN_DARK, 0.5)
                    if j == h - 1:
                        c = MASK                   # dark lash line
                if m == 'leg':
                    if j >= h - 1:
                        c = (82, 62, 48)           # paws
                        if face in ('north',) and i % 1 == 0 and (i == 0 or i == w - 1):
                            c = (60, 46, 38)
                    elif j >= h - 2 and face == 'north':
                        c = mix(FAWN, CREAM, 0.5)
                    if face == 'down':
                        c = (70, 52, 44)
                if m in ('tail_curl', 'tail_tip', 'tail_base'):
                    c = mix(FAWN, CREAM, 0.35)
                    if m == 'tail_curl' and face == 'up' and (j == 1 or (i == 1 and j >= 1)):
                        c = FAWN_DARK                  # curl line seen from above
                    if m == 'tail_curl' and face in ('east', 'west', 'south') and j == 1 and 0 < i < w - 1:
                        c = FAWN_DARK
                    if m == 'tail_tip' and face in ('east', 'north', 'south', 'up') and (i + j) % 3 == 0:
                        c = FAWN_DARK
                    if m == 'tail_base' and j == 0:
                        c = FAWN_DARK
                put(i, j, mul(c, n))
            elif m in ('muzzle', 'jowl'):
                c = mix(MASK, BLACK, 0.4 * rng.random())
                if m == 'muzzle' and face == 'north' and j == h - 1 and 1 <= i <= w - 2:
                    c = BLACK                      # mouth line
                put(i, j, c)
            elif m == 'nose':
                c = (16, 14, 14)
                if face == 'north' and j == 0:
                    c = (60, 52, 50)               # shiny top
                put(i, j, c)
            elif m == 'eye':
                c = (14, 12, 14)
                if face == 'north' and (i, j) == (0, 0):
                    c = (255, 255, 255)            # sparkle
                elif face == 'north' and (i, j) == (1, 1):
                    c = (40, 34, 44)
                put(i, j, c)
            elif m == 'ear':
                put(i, j, mix(MASK, BLACK, 0.5 * rng.random()))
            elif m == 'tongue':
                c = PINK if face != 'up' else mix(PINK, WHITE, 0.15)
                if face == 'up' and i == (w // 2) and w > 1:
                    c = mul(PINK, 0.85)            # little groove
                put(i, j, mul(c, 0.96 + 0.06 * rng.random()))
            elif m == 'collar':
                f = 1.0 + 0.08 * (rng.random() - 0.5)
                if face in ('east', 'west', 'north', 'south') and (j == 0 or j == h - 1):
                    f *= 0.8
                if face in ('east', 'west') and (j == 0 or j == h - 1):
                    f *= 0.8
                collar_px[(u1 + i, v1 + j)] = f
                put(i, j, mul(COLLAR_BASE, f))
            elif m == 'bell':
                c = mul(GOLD, 0.9 + 0.2 * rng.random())
                if face == 'north' and j == 1 and i in (0, 1):
                    c = (120, 86, 24)              # bell slot
                if face == 'up':
                    c = mul(GOLD, 1.12)
                put(i, j, c)
            elif m == 'hat':
                put(i, j, mul(HAT_RED, 0.9 + 0.18 * rng.random()))
            elif m in ('fur_trim', 'pompom'):
                put(i, j, mul(WHITE, 0.9 + 0.1 * rng.random()))
            else:
                put(i, j, (255, 0, 255))


def build_texture():
    rects = layout()
    img = Image.new('RGBA', (SIZE, SIZE), (0, 0, 0, 0))
    px = img.load()
    for i, e in enumerate(ELEMS):
        e['uv'] = rects[i]
        for f, r in rects[i].items():
            paint(px, e, f, r)
    return img


def tinted(img, rgb):
    out = img.copy()
    px = out.load()
    for (x, y), f in collar_px.items():
        # keep vanilla-ish brightness: dye colour shaded by the stored factor
        px[x, y] = mul(rgb, f * 0.95) + (255,)
    return out


# ============================================================================ ANIMATIONS
def kf(channel, t, x, y, z, interp='catmullrom'):
    return dict(channel=channel, data_points=[dict(x=str(round(x, 3)), y=str(round(y, 3)), z=str(round(z, 3)))],
                uuid=uid(), time=round(t, 4), color=-1, interpolation=interp)


def seq(channel, frames, interp='catmullrom'):
    return [kf(channel, t, *v, interp=interp) for t, v in frames]


def wave(channel, length, axis, amp, phase=0.0, steps=8, offset=(0, 0, 0), freq=1):
    """Sine on one axis plus a constant offset on all axes."""
    keys = []
    for k in range(steps + 1):
        t = length * k / steps
        v = list(offset)
        v['xyz'.index(axis)] += amp * math.sin(2 * math.pi * freq * k / steps + phase)
        keys.append(kf(channel, t, *v))
    return keys


def merge(*lists):
    """Sum several keyframe lists. Each list is interpolated at the union of all key times,
    so a constant pose plus a wave on the same channel keeps the pose between keys."""
    by_ch = {}
    for L in lists:
        if L:
            by_ch.setdefault(L[0]['channel'], []).append(sorted(L, key=lambda k: k['time']))

    def val(k):
        return [float(k['data_points'][0][a]) for a in 'xyz']

    def at(L, t):
        if t <= L[0]['time']:
            return val(L[0])
        for a, b in zip(L, L[1:]):
            if a['time'] <= t <= b['time']:
                f = (t - a['time']) / max(1e-9, b['time'] - a['time'])
                va, vb = val(a), val(b)
                return [va[i] + (vb[i] - va[i]) * f for i in range(3)]
        return val(L[-1])

    out = []
    for ch, Ls in by_ch.items():
        times = sorted({k['time'] for L in Ls for k in L})
        interp = Ls[0][0]['interpolation']
        for t in times:
            v = [sum(at(L, t)[i] for L in Ls) for i in range(3)]
            out.append(kf(ch, t, *v, interp=interp))
    return out


def hold(channel, length, v):
    return seq(channel, [(0, v), (length, v)])


ANIMS = []


def anim(name, length, loop, tracks):
    animators = {}
    for bn, keys in tracks.items():
        animators[BONES[bn]['uuid']] = dict(name=bn, type='bone', keyframes=keys)
    ANIMS.append(dict(uuid=uid(), name=name, loop=loop, override=False, length=length, snapping=20,
                      selected=False, anim_time_update='', blend_weight='', start_delay='', loop_delay='',
                      animators=animators))


LEGS = ('leg_front_left', 'leg_front_right', 'leg_back_left', 'leg_back_right')

# ---------------------------------------------------------------- movement controller
anim('idle', 2.4, 'loop', {
    'body': wave('position', 2.4, 'y', 0.18, phase=math.pi / 2),
    'head': merge(wave('rotation', 2.4, 'x', 1.5, phase=1.0), wave('rotation', 2.4, 'z', 1.2, phase=0.3)),
    'ear_left': wave('rotation', 2.4, 'z', 2.5, phase=0.5),
    'ear_right': wave('rotation', 2.4, 'z', -2.5, phase=0.9),
    'bell': wave('rotation', 2.4, 'z', 4),
})

WL = 0.6   # trotting waddle
anim('walk', WL, 'loop', {
    'leg_front_left': wave('rotation', WL, 'x', 32),
    'leg_back_right': wave('rotation', WL, 'x', 32),
    'leg_front_right': wave('rotation', WL, 'x', -32),
    'leg_back_left': wave('rotation', WL, 'x', -32),
    'body': merge(wave('position', WL, 'y', 0.35, phase=math.pi / 2, freq=2),
                  wave('rotation', WL, 'z', 3.5)),     # pug waddle
    'head': merge(wave('rotation', WL, 'x', 3, phase=1.2, freq=2), wave('rotation', WL, 'z', -3)),
    'ear_left': wave('rotation', WL, 'z', 9, freq=2),
    'ear_right': wave('rotation', WL, 'z', -9, freq=2),
    'bell': wave('rotation', WL, 'z', 18),
})

RL = 0.36  # happy gallop
anim('run', RL, 'loop', {
    'leg_front_left': wave('rotation', RL, 'x', 50),
    'leg_front_right': wave('rotation', RL, 'x', 50, phase=0.4),
    'leg_back_left': wave('rotation', RL, 'x', -50),
    'leg_back_right': wave('rotation', RL, 'x', -50, phase=0.4),
    'body': merge(wave('position', RL, 'y', 0.9, phase=math.pi / 2, offset=(0, 0.6, 0)),
                  wave('rotation', RL, 'x', 7)),
    'head': wave('rotation', RL, 'x', -6),
    'ear_left': wave('rotation', RL, 'z', 22, phase=0.8),
    'ear_right': wave('rotation', RL, 'z', -22, phase=0.8),
    'bell': wave('rotation', RL, 'z', 30),
})

SIT_BODY = (-28, 0, 0)
SIT_POS = (0, -2.4, 0)
SIT_FRONT = [(0, (8, 0, 0)), ]
anim('sit', 3.0, 'loop', {
    'body': merge(hold('rotation', 3.0, SIT_BODY), wave('position', 3.0, 'y', 0.15, offset=SIT_POS, phase=math.pi / 2)),
    'head': merge(wave('rotation', 3.0, 'x', 1.5, offset=(20, 0, 0)), wave('rotation', 3.0, 'z', 2, phase=1)),
    'leg_front_left': merge(hold('rotation', 3.0, (-6, 0, 0)), hold('position', 3.0, (0, 0.9, -0.6)), hold('scale', 3.0, (1, 1.25, 1))),
    'leg_front_right': merge(hold('rotation', 3.0, (-6, 0, 0)), hold('position', 3.0, (0, 0.9, -0.6)), hold('scale', 3.0, (1, 1.25, 1))),
    'leg_back_left': merge(hold('rotation', 3.0, (-90, 0, -8)), hold('position', 3.0, (0.3, -2.4, 0.5))),
    'leg_back_right': merge(hold('rotation', 3.0, (-90, 0, 8)), hold('position', 3.0, (-0.3, -2.4, 0.5))),
    'ear_left': wave('rotation', 3.0, 'z', 2),
    'ear_right': wave('rotation', 3.0, 'z', -2),
})

# the "sploot": belly flat, back legs kicked out behind, chin down - used for sleeping
anim('sleep', 3.2, 'loop', {
    'body': merge(hold('rotation', 3.2, (0, 0, 0)), wave('position', 3.2, 'y', 0.25, offset=(0, -3.4, 0), phase=math.pi / 2)),
    'head': merge(hold('rotation', 3.2, (14, 0, 0)), wave('rotation', 3.2, 'z', 0, offset=(0, 0, 6)), hold('position', 3.2, (0, -0.6, 0))),
    'leg_front_left': merge(hold('rotation', 3.2, (-90, 0, 0)), hold('position', 3.2, (0, -2.4, -0.5))),
    'leg_front_right': merge(hold('rotation', 3.2, (-90, 0, 0)), hold('position', 3.2, (0, -2.4, -0.5))),
    'leg_back_left': merge(hold('rotation', 3.2, (90, 0, 0)), hold('position', 3.2, (0, -2.4, 0.5))),
    'leg_back_right': merge(hold('rotation', 3.2, (90, 0, 0)), hold('position', 3.2, (0, -2.4, 0.5))),
    'ear_left': hold('rotation', 3.2, (0, 0, 12)),
    'ear_right': hold('rotation', 3.2, (0, 0, -12)),
})

# begging: sits up on the hind legs, paddling the front paws
BL = 0.7
anim('beg', BL, 'loop', {
    'body': merge(hold('rotation', BL, (-62, 0, 0)), wave('position', BL, 'y', 0.3, offset=(0, -2.2, 1.5), phase=math.pi / 2)),
    'head': merge(hold('rotation', BL, (52, 0, 0)), wave('rotation', BL, 'z', 6)),
    'leg_front_left': merge(wave('rotation', BL, 'x', 22, offset=(-70, 0, 0)), hold('position', BL, (0, 5.0, 3.8))),
    'leg_front_right': merge(wave('rotation', BL, 'x', -22, offset=(-70, 0, 0)), hold('position', BL, (0, 5.0, 3.8))),
    'leg_back_left': merge(hold('rotation', BL, (-90, 0, -8)), hold('position', BL, (0.3, -2.4, 0.5))),
    'leg_back_right': merge(hold('rotation', BL, (-90, 0, 8)), hold('position', BL, (-0.3, -2.4, 0.5))),
    'ear_left': wave('rotation', BL, 'z', 10),
    'ear_right': wave('rotation', BL, 'z', -10),
    'bell': wave('rotation', BL, 'z', 20),
})

# ---------------------------------------------------------------- tail controller
anim('tail_wag', 0.36, 'loop', {'tail': merge(wave('rotation', 0.36, 'y', 26), wave('rotation', 0.36, 'z', 8, phase=0.5))})
anim('tail_wag_fast', 0.2, 'loop', {'tail': merge(wave('rotation', 0.2, 'y', 36, steps=6), wave('rotation', 0.2, 'z', 12, phase=0.5, steps=6))})
anim('tail_slow', 2.0, 'loop', {'tail': wave('rotation', 2.0, 'y', 7)})
anim('tail_still', 1.0, 'loop', {'tail': hold('rotation', 1.0, (8, 0, 0))})

# ---------------------------------------------------------------- tongue controller
TONGUE_IN = (0, 1.2, 1.8)
anim('pant', 0.4, 'loop', {
    'tongue': merge(wave('position', 0.4, 'y', 0.25, offset=(0, -0.5, -0.6), freq=1),
                    wave('rotation', 0.4, 'x', 7, phase=0.6)),
})
# "blep": the tongue peeks out, wiggles, then slurps back in
anim('blep', 6.0, 'loop', {
    'tongue': merge(seq('position', [(0, TONGUE_IN), (1.8, TONGUE_IN), (2.2, (0, 0, 0)), (2.6, (0, 0.1, -0.2)),
                                     (3.0, (0, 0, 0)), (4.4, (0, 0, 0)), (4.7, (0, -0.3, -0.4)), (5.0, TONGUE_IN), (6.0, TONGUE_IN)]),
                    seq('rotation', [(0, (0, 0, 0)), (2.2, (0, 0, 0)), (2.5, (6, 0, 0)), (2.8, (-4, 0, 0)), (3.1, (0, 0, 0)), (6.0, (0, 0, 0))])),
})
anim('tongue_in', 1.0, 'loop', {'tongue': hold('position', 1.0, TONGUE_IN)})

# ---------------------------------------------------------------- blink controller
anim('blink', 4.0, 'loop', {
    'eyelids': seq('position', [(0, (0, 0, 0)), (3.7, (0, 0, 0)), (3.75, (0, 0, -0.6)), (3.9, (0, 0, -0.6)), (3.95, (0, 0, 0)), (4.0, (0, 0, 0))], interp='linear'),
})
anim('eyes_closed', 1.0, 'loop', {'eyelids': hold('position', 1.0, (0, 0, -0.6))})

# ---------------------------------------------------------------- one-shot actions
anim('head_tilt', 1.6, 'once', {
    'head': seq('rotation', [(0, (0, 0, 0)), (0.25, (-6, 0, 24)), (0.9, (-6, 0, 26)), (1.05, (-6, 0, -20)), (1.35, (-4, 0, -22)), (1.6, (0, 0, 0))]),
    'ear_left': seq('rotation', [(0, (0, 0, 0)), (0.25, (0, 0, 16)), (1.0, (0, 0, -8)), (1.6, (0, 0, 0))]),
    'ear_right': seq('rotation', [(0, (0, 0, 0)), (0.25, (0, 0, 8)), (1.0, (0, 0, -16)), (1.6, (0, 0, 0))]),
})
anim('sneeze', 1.1, 'once', {
    'head': seq('rotation', [(0, (0, 0, 0)), (0.3, (-12, 0, 0)), (0.45, (-18, 0, 0)), (0.52, (26, 0, 0)), (0.7, (8, 0, 0)), (0.85, (12, 0, 0)), (1.1, (0, 0, 0))]),
    'body': seq('position', [(0, (0, 0, 0)), (0.45, (0, 0, 0.4)), (0.55, (0, -0.4, -0.6)), (1.1, (0, 0, 0))]),
    'ear_left': seq('rotation', [(0, (0, 0, 0)), (0.52, (0, 0, 28)), (0.7, (0, 0, -10)), (0.9, (0, 0, 6)), (1.1, (0, 0, 0))]),
    'ear_right': seq('rotation', [(0, (0, 0, 0)), (0.52, (0, 0, -28)), (0.7, (0, 0, 10)), (0.9, (0, 0, -6)), (1.1, (0, 0, 0))]),
    'tongue': seq('position', [(0, (0, 0, 0)), (0.4, TONGUE_IN), (0.9, TONGUE_IN), (1.1, (0, 0, 0))]),
    'eyelids': seq('position', [(0, (0, 0, 0)), (0.4, (0, 0, -0.6)), (0.8, (0, 0, -0.6)), (0.85, (0, 0, 0))], interp='linear'),
})


def spin_legs(length, amp, steps=8):
    return {
        'leg_front_left': wave('rotation', length, 'x', amp, freq=length / 0.3, steps=int(steps * length / 0.3)),
        'leg_back_right': wave('rotation', length, 'x', amp, freq=length / 0.3, steps=int(steps * length / 0.3)),
        'leg_front_right': wave('rotation', length, 'x', -amp, freq=length / 0.3, steps=int(steps * length / 0.3)),
        'leg_back_left': wave('rotation', length, 'x', -amp, freq=length / 0.3, steps=int(steps * length / 0.3)),
    }


ZL = 1.8   # zoomies: two excited spins on the spot
anim('zoomies', ZL, 'once', dict(spin_legs(ZL, 45), **{
    'root': merge(seq('rotation', [(t, (0, 400 * t / ZL * 1.8, 0)) for t in (0, 0.3, 0.6, 0.9, 1.2, 1.5, ZL)], interp='linear'),
                  seq('position', [(0, (0, 0, 0)), (0.15, (0, 1.2, 0)), (0.3, (0, 0, 0)), (0.45, (0, 1.2, 0)), (0.6, (0, 0, 0)),
                                   (0.75, (0, 1.2, 0)), (0.9, (0, 0, 0)), (1.05, (0, 1.2, 0)), (1.2, (0, 0, 0)), (1.35, (0, 1.2, 0)), (1.5, (0, 0, 0)), (ZL, (0, 0, 0))])),
    'body': wave('rotation', ZL, 'z', -10, freq=1),
    'ear_left': wave('rotation', ZL, 'z', 25, freq=6, steps=36),
    'ear_right': wave('rotation', ZL, 'z', -25, freq=6, steps=36),
    'bell': wave('rotation', ZL, 'z', 35, freq=6, steps=36),
}))
# spin keyframes: 0 -> 720 degrees
ANIMS[-1]['animators'][BONES['root']['uuid']]['keyframes'] = merge(
    seq('rotation', [(t, (0, 720 * t / ZL, 0)) for t in (0, 0.3, 0.6, 0.9, 1.2, 1.5, ZL)], interp='linear'),
    [k for k in ANIMS[-1]['animators'][BONES['root']['uuid']]['keyframes'] if k['channel'] == 'position'])

anim('play_bow', 1.8, 'once', {
    'body': seq('rotation', [(0, (0, 0, 0)), (0.3, (22, 0, 0)), (0.6, (18, 0, 0)), (0.8, (22, 0, 0)), (1.0, (18, 0, 0)), (1.4, (22, 0, 0)), (1.8, (0, 0, 0))]),
    'head': seq('rotation', [(0, (0, 0, 0)), (0.3, (-30, 0, 8)), (0.8, (-30, 0, -8)), (1.4, (-30, 0, 8)), (1.8, (0, 0, 0))]),
    'leg_front_left': merge(seq('rotation', [(0, (0, 0, 0)), (0.3, (-62, 0, 0)), (1.4, (-62, 0, 0)), (1.8, (0, 0, 0))]),
                            seq('position', [(0, (0, 0, 0)), (0.3, (0, -2.2, -0.4)), (1.4, (0, -2.2, -0.4)), (1.8, (0, 0, 0))])),
    'leg_front_right': merge(seq('rotation', [(0, (0, 0, 0)), (0.3, (-62, 0, 0)), (1.4, (-62, 0, 0)), (1.8, (0, 0, 0))]),
                             seq('position', [(0, (0, 0, 0)), (0.3, (0, -2.2, -0.4)), (1.4, (0, -2.2, -0.4)), (1.8, (0, 0, 0))])),
    'ear_left': seq('rotation', [(0, (0, 0, 0)), (0.3, (0, 0, -14)), (1.4, (0, 0, -14)), (1.8, (0, 0, 0))]),
    'ear_right': seq('rotation', [(0, (0, 0, 0)), (0.3, (0, 0, 14)), (1.4, (0, 0, 14)), (1.8, (0, 0, 0))]),
    'tail': wave('rotation', 1.8, 'y', 35, freq=9, steps=54),
})

RO = 2.8   # roll over for belly rubs
UP = (0, 0, 172)
anim('roll_over', RO, 'once', {
    'root': merge(seq('rotation', [(0, (0, 0, 0)), (0.35, (0, 0, 90)), (0.6, UP), (2.3, UP), (2.55, (0, 0, 90)), (RO, (0, 0, 0))]),
                  seq('position', [(0, (0, 0, 0)), (0.35, (0, 5.5, 0)), (0.6, (0, 11.2, 0)), (2.3, (0, 11.2, 0)), (2.55, (0, 5.5, 0)), (RO, (0, 0, 0))])),
    'body': seq('rotation', [(0, (0, 0, 0)), (0.6, (0, 0, 0)), (1.0, (0, 0, -8)), (1.4, (0, 0, 8)), (1.8, (0, 0, -8)), (2.2, (0, 0, 0))]),
    'head': seq('rotation', [(0, (0, 0, 0)), (0.6, (28, 0, 0)), (1.2, (28, 0, 14)), (1.8, (28, 0, -14)), (2.3, (28, 0, 0)), (RO, (0, 0, 0))]),
    'leg_front_left': merge(seq('rotation', [(0, (0, 0, 0)), (0.6, (-40, 0, 0)), (RO - 0.3, (-40, 0, 0)), (RO, (0, 0, 0))]),
                            wave('rotation', RO, 'x', 18, freq=7, steps=42)),
    'leg_front_right': merge(seq('rotation', [(0, (0, 0, 0)), (0.6, (-40, 0, 0)), (RO - 0.3, (-40, 0, 0)), (RO, (0, 0, 0))]),
                             wave('rotation', RO, 'x', -18, freq=7, steps=42)),
    'leg_back_left': merge(seq('rotation', [(0, (0, 0, 0)), (0.6, (30, 0, 0)), (RO - 0.3, (30, 0, 0)), (RO, (0, 0, 0))]),
                           wave('rotation', RO, 'x', 14, freq=5, steps=30)),
    'leg_back_right': merge(seq('rotation', [(0, (0, 0, 0)), (0.6, (30, 0, 0)), (RO - 0.3, (30, 0, 0)), (RO, (0, 0, 0))]),
                            wave('rotation', RO, 'x', -14, freq=5, steps=30)),
    'tongue': seq('position', [(0, (0, 0, 0)), (0.6, (0, -0.8, -0.6)), (2.3, (0, -0.8, -0.6)), (RO, (0, 0, 0))]),
    'ear_left': seq('rotation', [(0, (0, 0, 0)), (0.6, (0, 0, -40)), (2.3, (0, 0, -40)), (RO, (0, 0, 0))]),
    'ear_right': seq('rotation', [(0, (0, 0, 0)), (0.6, (0, 0, 40)), (2.3, (0, 0, 40)), (RO, (0, 0, 0))]),
    'tail': wave('rotation', RO, 'y', 30, freq=12, steps=72),
})


def jitter(channel, t0, t1, axis, amp, step=0.06, base=(0, 0, 0)):
    out, t, s = [], t0, 1
    while t <= t1 + 1e-6:
        v = list(base); v['xyz'.index(axis)] += amp * s
        out.append((round(t, 3), tuple(v))); s = -s; t += step
    return out


anim('shake', 1.2, 'once', {
    'body': seq('rotation', [(0, (0, 0, 0))] + jitter('rotation', 0.1, 0.95, 'z', 16) + [(1.2, (0, 0, 0))]),
    'head': seq('rotation', [(0, (0, 0, 0))] + jitter('rotation', 0.1, 0.95, 'z', -22) + [(1.2, (0, 0, 0))]),
    'ear_left': seq('rotation', [(0, (0, 0, 0))] + jitter('rotation', 0.1, 0.95, 'z', 35) + [(1.2, (0, 0, 0))]),
    'ear_right': seq('rotation', [(0, (0, 0, 0))] + jitter('rotation', 0.13, 0.98, 'z', -35) + [(1.2, (0, 0, 0))]),
    'eyelids': seq('position', [(0, (0, 0, 0)), (0.1, (0, 0, -0.6)), (1.0, (0, 0, -0.6)), (1.05, (0, 0, 0))], interp='linear'),
    'bell': seq('rotation', [(0, (0, 0, 0))] + jitter('rotation', 0.1, 0.95, 'z', 40) + [(1.2, (0, 0, 0))]),
})

anim('happy_hop', 1.0, 'once', {
    'root': seq('position', [(0, (0, 0, 0)), (0.15, (0, 3, 0)), (0.3, (0, 0, 0)), (0.45, (0, 2.2, 0)), (0.6, (0, 0, 0)), (0.75, (0, 1.2, 0)), (0.9, (0, 0, 0)), (1.0, (0, 0, 0))]),
    'body': seq('rotation', [(0, (0, 0, 0)), (0.15, (-12, 0, 0)), (0.3, (4, 0, 0)), (0.45, (-10, 0, 0)), (0.6, (3, 0, 0)), (0.75, (-6, 0, 0)), (1.0, (0, 0, 0))]),
    'leg_front_left': seq('rotation', [(0, (0, 0, 0)), (0.15, (-30, 0, 0)), (0.3, (0, 0, 0)), (0.45, (-25, 0, 0)), (0.6, (0, 0, 0)), (0.75, (-20, 0, 0)), (1.0, (0, 0, 0))]),
    'leg_front_right': seq('rotation', [(0, (0, 0, 0)), (0.15, (-30, 0, 0)), (0.3, (0, 0, 0)), (0.45, (-25, 0, 0)), (0.6, (0, 0, 0)), (0.75, (-20, 0, 0)), (1.0, (0, 0, 0))]),
    'ear_left': seq('rotation', [(0, (0, 0, 0)), (0.15, (0, 0, -25)), (0.3, (0, 0, 15)), (0.45, (0, 0, -20)), (0.6, (0, 0, 12)), (0.75, (0, 0, -14)), (1.0, (0, 0, 0))]),
    'ear_right': seq('rotation', [(0, (0, 0, 0)), (0.15, (0, 0, 25)), (0.3, (0, 0, -15)), (0.45, (0, 0, 20)), (0.6, (0, 0, -12)), (0.75, (0, 0, 14)), (1.0, (0, 0, 0))]),
    'bell': seq('rotation', [(0, (0, 0, 0)), (0.15, (0, 0, 30)), (0.3, (0, 0, -30)), (0.45, (0, 0, 25)), (0.6, (0, 0, -25)), (0.75, (0, 0, 15)), (1.0, (0, 0, 0))]),
})

anim('bark', 0.5, 'once', {
    'head': seq('rotation', [(0, (0, 0, 0)), (0.08, (-16, 0, 0)), (0.2, (6, 0, 0)), (0.5, (0, 0, 0))]),
    'body': seq('position', [(0, (0, 0, 0)), (0.08, (0, 0.6, -0.5)), (0.2, (0, 0, 0)), (0.5, (0, 0, 0))]),
    'leg_front_left': seq('rotation', [(0, (0, 0, 0)), (0.08, (-14, 0, 0)), (0.25, (0, 0, 0))]),
    'leg_front_right': seq('rotation', [(0, (0, 0, 0)), (0.08, (-14, 0, 0)), (0.25, (0, 0, 0))]),
    'ear_left': seq('rotation', [(0, (0, 0, 0)), (0.08, (0, 0, -18)), (0.3, (0, 0, 6)), (0.5, (0, 0, 0))]),
    'ear_right': seq('rotation', [(0, (0, 0, 0)), (0.08, (0, 0, 18)), (0.3, (0, 0, -6)), (0.5, (0, 0, 0))]),
    'tongue': seq('position', [(0, (0, 0, 0)), (0.05, TONGUE_IN), (0.3, TONGUE_IN), (0.5, (0, 0, 0))]),
})

anim('lick', 0.9, 'once', {
    'tongue': merge(seq('rotation', [(0, (0, 0, 0)), (0.2, (-20, 0, 0)), (0.35, (-95, 0, 0)), (0.5, (-95, 0, 15)), (0.65, (-60, 0, 0)), (0.9, (0, 0, 0))]),
                    seq('position', [(0, (0, 0, 0)), (0.2, (0, -0.4, -1.4)), (0.35, (0, 1.6, -2.4)), (0.5, (0, 1.6, -2.4)), (0.7, (0, -0.2, -1.2)), (0.9, (0, 0, 0))])),
    'head': seq('rotation', [(0, (0, 0, 0)), (0.35, (-8, 0, 0)), (0.9, (0, 0, 0))]),
    'eyelids': seq('position', [(0, (0, 0, 0)), (0.3, (0, 0, -0.6)), (0.6, (0, 0, -0.6)), (0.65, (0, 0, 0))], interp='linear'),
})

anim('stretch', 2.2, 'once', {
    'body': seq('rotation', [(0, (0, 0, 0)), (0.5, (20, 0, 0)), (1.0, (20, 0, 0)), (1.4, (-10, 0, 0)), (1.8, (-10, 0, 0)), (2.2, (0, 0, 0))]),
    'head': seq('rotation', [(0, (0, 0, 0)), (0.5, (-34, 0, 0)), (1.0, (-40, 0, 0)), (1.4, (10, 0, 0)), (2.2, (0, 0, 0))]),
    'leg_front_left': merge(seq('rotation', [(0, (0, 0, 0)), (0.5, (-70, 0, 0)), (1.0, (-70, 0, 0)), (1.4, (0, 0, 0))]),
                            seq('position', [(0, (0, 0, 0)), (0.5, (0, -2.3, -0.4)), (1.0, (0, -2.3, -0.4)), (1.4, (0, 0, 0))])),
    'leg_front_right': merge(seq('rotation', [(0, (0, 0, 0)), (0.5, (-70, 0, 0)), (1.0, (-70, 0, 0)), (1.4, (0, 0, 0))]),
                             seq('position', [(0, (0, 0, 0)), (0.5, (0, -2.3, -0.4)), (1.0, (0, -2.3, -0.4)), (1.4, (0, 0, 0))])),
    'leg_back_left': seq('rotation', [(0, (0, 0, 0)), (1.2, (0, 0, 0)), (1.5, (40, 0, 0)), (1.8, (40, 0, 0)), (2.2, (0, 0, 0))]),
    'eyelids': seq('position', [(0, (0, 0, 0)), (0.4, (0, 0, -0.6)), (1.1, (0, 0, -0.6)), (1.15, (0, 0, 0))], interp='linear'),
    'tongue': seq('position', [(0, (0, 0, 0)), (0.4, (0, -0.9, -0.7)), (1.0, (0, -0.9, -0.7)), (1.2, (0, 0, 0))]),
})


# ============================================================================ WRITE
def build():
    img = build_texture()
    img.save(os.path.join(HERE, 'pug.png'))
    os.makedirs(TEX_DIR, exist_ok=True)
    for name, hexc in DYES.items():
        rgb = ((hexc >> 16) & 255, (hexc >> 8) & 255, hexc & 255)
        tinted(img, rgb).save(os.path.join(TEX_DIR, f'{name}.png'))
    buf = io.BytesIO(); img.save(buf, 'PNG')

    elements, kids = [], {b: [] for b in BONES}
    for e in ELEMS:
        eu = uid()
        rot = [0, 0, 0]
        if e['rot']:
            rot['xyz'.index(e['rot'][0])] = e['rot'][1]
        el = dict(name=e['name'], box_uv=False, rescale=False, locked=False, render_order='default',
                  allow_mirror_modeling=True, **{'from': e['frm']}, to=e['to'], autouv=0, color=0,
                  origin=e['origin'], rotation=rot,
                  faces={fn: dict(uv=r, texture=0) for fn, r in e['uv'].items()}, type='cube', uuid=eu)
        if e['inflate']:
            el['inflate'] = e['inflate']
        elements.append(el)
        kids[e['bone']].append(eu)

    def group(name):
        b = BONES[name]
        children = list(kids[name]) + [group(c) for c in ORDER if BONES[c]['parent'] == name]
        return dict(name=name, origin=b['pivot'], color=0, uuid=b['uuid'], export=True, mirror_uv=False,
                    isOpen=True, locked=False, visibility=True, autouv=0, children=children)

    model = dict(
        meta=dict(format_version='4.5', model_format='free', box_uv=False),
        name='pug', model_identifier='pug', visible_box=[1.5, 1.5, 0],
        resolution=dict(width=SIZE, height=SIZE), elements=elements,
        outliner=[group(n) for n in ORDER if BONES[n]['parent'] is None],
        textures=[dict(path='', name='pug.png', folder='', namespace='', id='0', width=SIZE, height=SIZE,
                       uv_width=SIZE, uv_height=SIZE, particle=False, render_mode='default', visible=True,
                       internal=True, saved=True, uuid=uid(), relative_path='pug.png',
                       source='data:image/png;base64,' + base64.b64encode(buf.getvalue()).decode())],
        animations=ANIMS)
    with open(os.path.join(HERE, 'pug.bbmodel'), 'w', encoding='utf8') as f:
        json.dump(model, f)
    print(f'elements={len(elements)} bones={len(BONES)} collar_px={len(collar_px)} '
          f'anims={len(ANIMS)}: {", ".join(a["name"] for a in ANIMS)}')


if __name__ == '__main__':
    build()
