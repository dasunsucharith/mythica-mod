"""
Aurora Wisp - a little glowing spirit of the northern lights (Chapter 4). A bright round core
with a happy face inside a soft see-through glow, a flame tuft on top, two fluttering fins,
and a three-part ribbon tail that fades through the aurora's colours.

Four colours: green, teal, violet and rose (textures/entity/aurora_wisp/<colour>.png). The
renderer draws it translucent and full-bright.

    python art/wisp/build_wisp.py
    python tools/bbmodel_to_geckolib.py art/wisp/aurora_wisp.bbmodel aurora_wisp
"""
import os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(os.path.dirname(HERE), 'lib'))
from cubegen import Model, clamp, mix, mul  # noqa: E402

ASSETS = os.path.join(HERE, '..', '..', 'src/main/resources/assets/mythica/textures/entity/aurora_wisp')
M = Model('aurora_wisp', size=64, seed=1224)
bone, box = M.bone, M.box

# ============================================================================ RIG
C = 6.0                     # centre height of the core
bone('root', None, (0, 0, 0))
bone('body', 'root', (0, C, 0))
bone('eyelids', 'body', (0, C + 1, -3))
bone('tuft', 'body', (0, C + 3, 0))
bone('fin_right', 'body', (3, C + 0.5, 0.5))        # +X is its right (model faces -Z)
bone('fin_left', 'body', (-3, C + 0.5, 0.5))
bone('tail1', 'body', (0, C, 3))
bone('tail2', 'tail1', (0, C, 7))
bone('tail3', 'tail2', (0, C, 10.5))

box('body', (-3, C - 3, -3), (3, C + 3, 3), 'core')
# the glow: a ring round the middle and caps top and bottom, so it reads round, not cubic
box('body', (-4, C - 2.5, -4), (4, C + 2.5, 4), 'shell')
box('body', (-2.5, C - 4, -2.5), (2.5, C + 4, 2.5), 'shell')
box('eyelids', (-2.5, C - 1, -2.95), (2.5, C + 1, -2.8), 'lid')
box('tuft', (-1, C + 3, -1), (1, C + 5.5, 1), 'tuft', rot=('y', 45), origin=[0, C + 3, 0])
box('tuft', (-0.5, C + 5, -0.5), (0.5, C + 6.5, 0.5), 'tuft_tip', rot=('y', 45), origin=[0, C + 3, 0])
for side, sx in (('right', 1), ('left', -1)):
    x1, x2 = sorted((3 * sx, 7.5 * sx))
    box(f'fin_{side}', (x1, C - 1.5, 0.5), (x2, C + 3, 0.5), 'fin')
box('tail1', (-1.75, C - 1.25, 3), (1.75, C + 1.25, 7), 'tail_a')
box('tail2', (-1.25, C - 0.75, 7), (1.25, C + 0.75, 10.5), 'tail_b')
box('tail3', (-0.75, C - 0.5, 10.5), (0.75, C + 0.5, 14.5), 'tail_c')

# ============================================================================ TEXTURE
PALETTES = {      # main colour, the next aurora colour the tail fades into, then the last
    'green': ((120, 255, 170), (90, 230, 230), (170, 130, 255)),
    'teal': ((100, 235, 245), (130, 170, 255), (220, 140, 255)),
    'violet': ((190, 140, 255), (255, 140, 220), (120, 255, 190)),
    'rose': ((255, 150, 200), (200, 140, 255), (120, 220, 255)),
}
WHITE = (255, 255, 255)
CLEAR = None
rng = M.rng


def texture(colour):
    main, nxt, last = PALETTES[colour]
    light = mix(main, WHITE, 0.7)
    eye = mul(main, 0.35)

    def paint(px, e, face, rect):
        u1, v1, u2, v2 = rect
        w, h = u2 - u1, v2 - v1
        m = e['mat']
        for j in range(h):
            for i in range(w):
                c = (255, 0, 255)
                if m == 'core':
                    c = mix(light, WHITE, 0.4) if rng.random() < 0.25 else light
                    if face == 'north':
                        # eyes at columns 1 and 4, rows 2-3; a little smile at row 4
                        if i in (1, 4) and j in (2, 3):
                            c = eye
                            if j == 2:
                                c = WHITE if i == 1 else mix(eye, WHITE, 0.25)   # sparkle
                        elif j == 4 and i in (2, 3):
                            c = eye
                        elif j == 4 and i in (0, 5):
                            c = mix(main, (255, 150, 190), 0.6)   # cheeks
                elif m == 'lid':
                    c = light
                elif m == 'shell':
                    edge = i in (0, w - 1) or j in (0, h - 1)
                    base = main if not edge else mix(main, WHITE, 0.3)
                    a = 80 if not edge else 120
                    if rng.random() < 0.06:
                        base, a = WHITE, 150                    # glints
                    c = base + (a,)
                elif m in ('tuft', 'tuft_tip'):
                    t = j / max(1, h - 1)
                    c = mix(light, main, 0.3 + t * 0.5) if m == 'tuft' else mix(WHITE, main, 0.35)
                    if face in ('up', 'down') and m == 'tuft':
                        c = light
                elif m == 'fin':
                    if face not in ('north', 'south'):
                        c = CLEAR
                    else:
                        right = e['frm'][0] >= 0
                        outer = (i if (face == 'north') != right else w - 1 - i) / max(1, w - 1)
                        v = j / max(1, h - 1)
                        # a rounded leaf, narrowing outwards
                        half = 0.5 - 0.3 * outer
                        if abs(v - 0.45) > half:
                            c = CLEAR
                        elif abs(v - 0.45) > half - 0.2:
                            c = mix(main, WHITE, 0.5) + (220,)
                        else:
                            c = main + (150,)
                elif m in ('tail_a', 'tail_b', 'tail_c'):
                    seg = {'tail_a': 0, 'tail_b': 1, 'tail_c': 2}[m]
                    along = (seg + (j if face in ('east', 'west', 'up', 'down') else 0) / max(1, h)) / 3
                    base = mix(main, nxt, min(1, along * 2)) if along < 0.5 else mix(nxt, last, (along - 0.5) * 2)
                    a = 230 - 50 * seg
                    if rng.random() < 0.1:
                        base = mix(base, WHITE, 0.5)
                    c = base + (a,)
                if c is None:
                    px[u1 + i, v1 + j] = (0, 0, 0, 0)
                else:
                    px[u1 + i, v1 + j] = clamp(c[:3]) + ((c[3],) if len(c) == 4 else (255,))

    return M.build_texture(paint)


# ============================================================================ ANIMATIONS
seq, wave, merge, hold, anim = M.seq, M.wave, M.merge, M.hold, M.anim
LIDS_SHUT = (0, 0, -0.2)


def tail(L, amp, freq=1, lift=0):
    return {
        'tail1': merge(wave('rotation', L, 'y', amp, freq=freq), wave('rotation', L, 'x', amp * 0.5, phase=0.4, freq=freq,
                                                                       offset=(lift, 0, 0))),
        'tail2': wave('rotation', L, 'y', amp * 1.3, phase=0.8, freq=freq),
        'tail3': wave('rotation', L, 'y', amp * 1.6, phase=1.6, freq=freq),
    }


def fins(L, amp, freq):
    return {
        'fin_right': wave('rotation', L, 'y', amp, freq=freq, offset=(0, 15, 0)),
        'fin_left': wave('rotation', L, 'y', -amp, freq=freq, offset=(0, -15, 0)),
    }


anim('idle', 2.4, 'loop', {
    'root': wave('position', 2.4, 'y', 0.8),
    'body': wave('rotation', 2.4, 'z', 5, phase=0.7),
    'tuft': wave('rotation', 2.4, 'z', 10, phase=1.4),
    **fins(2.4, 25, 2), **tail(2.4, 18),
})

anim('fly', 0.8, 'loop', {
    'root': wave('position', 0.8, 'y', 0.4),
    'tuft': hold('rotation', 0.8, (-30, 0, 0)),
    **fins(0.8, 35, 2), **tail(0.8, 10, freq=1),
})

anim('blink', 3.5, 'loop', {
    'eyelids': seq('position', [(0, (0, 0, 0)), (3.0, (0, 0, 0)), (3.05, LIDS_SHUT), (3.2, LIDS_SHUT), (3.3, (0, 0, 0)),
                                (3.5, (0, 0, 0))], interp='linear'),
})

anim('beckon', 1.6, 'once', {           # "this way!": a loop-the-loop
    'root': merge(seq('rotation', [(0, (0, 0, 0)), (1.2, (-360, 0, 0)), (1.6, (-360, 0, 0))], interp='linear'),
                  seq('position', [(0, (0, 0, 0)), (0.6, (0, 4, -2)), (1.2, (0, 0, 0)), (1.6, (0, 0, 0))])),
    **fins(1.6, 40, 4), **tail(1.6, 20, freq=2),
})

anim('happy', 1.2, 'once', {
    'root': merge(seq('rotation', [(0, (0, 0, 0)), (1.0, (0, 720, 0)), (1.2, (0, 720, 0))]),
                  seq('position', [(0, (0, 0, 0)), (0.5, (0, 3, 0)), (1.0, (0, 0, 0)), (1.2, (0, 0, 0))])),
    'eyelids': hold('position', 1.2, LIDS_SHUT),
    **fins(1.2, 45, 4), **tail(1.2, 25, freq=2),
})


if __name__ == '__main__':
    os.makedirs(ASSETS, exist_ok=True)
    M.write(HERE, texture('green'))
    for colour in PALETTES:
        texture(colour).save(os.path.join(ASSETS, f'{colour}.png'))
    prev = os.path.join(HERE, 'previews')
    os.makedirs(prev, exist_ok=True)
    base = M.name
    for colour in PALETTES:
        M.name = f'wisp_{colour}'
        M.write(prev, texture(colour))
    M.name = base
    print('wisp written')
