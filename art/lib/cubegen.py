"""
Shared helpers for Mythica's code-built creatures (Minecraft-style cube models).

A creature script imports this, declares bones and boxes, paints each face with a
`paint(px, elem, face, rect)` callback, adds animations, and calls `write(...)` to get a
Blockbench .bbmodel plus its texture. Then:

    python tools/bbmodel_to_geckolib.py art/<name>/<name>.bbmodel <name>
    "<blender.exe>" -b --python art/lib/preview.py -- art/<name>/<name>.bbmodel <out_dir> [shots]

Conventions: model faces NORTH (-Z), Y up, units are pixels (16 = 1 block).
Animation values are Bedrock style: +X rotation tips the front of a bone DOWN (negative X
lifts it), +Z position moves a bone backwards.
"""
import base64, io, json, math, os, random, uuid
from PIL import Image


class Model:
    def __init__(self, name, size=64, seed=1):
        self.name = name
        self.size = size
        self.rng = random.Random(seed)
        self.bones, self.order, self.elems, self.anims = {}, [], [], []

    # ------------------------------------------------------------------ rig
    def uid(self):
        return str(uuid.UUID(int=self.rng.getrandbits(128)))

    def bone(self, name, parent, pivot):
        self.bones[name] = dict(parent=parent, pivot=list(pivot), uuid=self.uid())
        self.order.append(name)

    def box(self, bn, frm, to, mat, name=None, rot=None, origin=None, inflate=0, mirror=False):
        """rot = (axis, degrees), one axis only (Blockbench style). mirror flips the texture
        left-right, for the second of a symmetrical pair."""
        frm, to = list(frm), list(to)
        for i in range(3):
            if frm[i] > to[i]:
                frm[i], to[i] = to[i], frm[i]
        self.elems.append(dict(bone=bn, frm=frm, to=to, mat=mat, name=name or mat, rot=rot, inflate=inflate,
                               mirror=mirror, origin=origin or [(frm[i] + to[i]) / 2 for i in range(3)]))

    # ------------------------------------------------------------------ texture
    @staticmethod
    def face_dims(e, face):
        (x1, y1, z1), (x2, y2, z2) = e['frm'], e['to']
        w, h, d = x2 - x1, y2 - y1, z2 - z1
        return {'north': (w, h), 'south': (w, h), 'east': (d, h), 'west': (d, h),
                'up': (w, d), 'down': (w, d)}[face]

    def layout(self):
        rects = []
        for i, e in enumerate(self.elems):
            for f in ('north', 'south', 'east', 'west', 'up', 'down'):
                w, h = self.face_dims(e, f)
                rects.append((max(1, math.ceil(w - 1e-6)), max(1, math.ceil(h - 1e-6)), i, f))
        rects.sort(key=lambda r: (-r[1], -r[0]))
        x = y = shelf = 0
        out = {}
        for w, h, i, f in rects:
            if x + w > self.size:
                x, y, shelf = 0, y + shelf, 0
            if y + h > self.size:
                raise SystemExit('texture atlas full')
            out.setdefault(i, {})[f] = [x, y, x + w, y + h]
            x += w
            shelf = max(shelf, h)
        return out

    def build_texture(self, paint):
        rects = self.layout()
        img = Image.new('RGBA', (self.size, self.size), (0, 0, 0, 0))
        px = img.load()
        for i, e in enumerate(self.elems):
            e['uv'] = rects[i]
            for f, r in rects[i].items():
                paint(px, e, f, r)
        return img

    # ------------------------------------------------------------------ animation
    def kf(self, channel, t, x, y, z, interp='catmullrom'):
        return dict(channel=channel, data_points=[dict(x=str(round(x, 3)), y=str(round(y, 3)), z=str(round(z, 3)))],
                    uuid=self.uid(), time=round(t, 4), color=-1, interpolation=interp)

    def seq(self, channel, frames, interp='catmullrom'):
        return [self.kf(channel, t, *v, interp=interp) for t, v in frames]

    def wave(self, channel, length, axis, amp, phase=0.0, steps=8, offset=(0, 0, 0), freq=1):
        """Sine on one axis plus a constant offset on all axes."""
        keys = []
        for k in range(steps + 1):
            t = length * k / steps
            v = list(offset)
            v['xyz'.index(axis)] += amp * math.sin(2 * math.pi * freq * k / steps + phase)
            keys.append(self.kf(channel, t, *v))
        return keys

    def hold(self, channel, length, v):
        return self.seq(channel, [(0, v), (length, v)])

    def merge(self, *lists):
        """Sum keyframe lists per channel, interpolating each at the union of key times."""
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
                out.append(self.kf(ch, t, *v, interp=interp))
        return out

    def anim(self, name, length, loop, tracks):
        """tracks: {bone: keyframe list, or a list of keyframe lists (different channels)}."""
        animators = {}
        for bn, keys in tracks.items():
            if keys and isinstance(keys[0], list):
                keys = [k for part in keys for k in part]
            animators[self.bones[bn]['uuid']] = dict(name=bn, type='bone', keyframes=keys)
        self.anims.append(dict(uuid=self.uid(), name=name, loop=loop, override=False, length=length, snapping=20,
                               selected=False, anim_time_update='', blend_weight='', start_delay='', loop_delay='',
                               animators=animators))

    # ------------------------------------------------------------------ output
    def write(self, out_dir, img):
        img.save(os.path.join(out_dir, f'{self.name}.png'))
        buf = io.BytesIO()
        img.save(buf, 'PNG')
        elements, kids = [], {b: [] for b in self.bones}
        for e in self.elems:
            eu = self.uid()
            rot = [0, 0, 0]
            if e['rot']:
                rot['xyz'.index(e['rot'][0])] = e['rot'][1]
            faces = {}
            for fn, r in e['uv'].items():
                u1, v1, u2, v2 = r
                if e['mirror'] and fn in ('north', 'south', 'up', 'down'):
                    u1, u2 = u2, u1
                faces[fn] = dict(uv=[u1, v1, u2, v2], texture=0)
            el = dict(name=e['name'], box_uv=False, rescale=False, locked=False, render_order='default',
                      allow_mirror_modeling=True, **{'from': e['frm']}, to=e['to'], autouv=0, color=0,
                      origin=e['origin'], rotation=rot, faces=faces, type='cube', uuid=eu)
            if e['inflate']:
                el['inflate'] = e['inflate']
            elements.append(el)
            kids[e['bone']].append(eu)

        def group(name):
            b = self.bones[name]
            children = list(kids[name]) + [group(c) for c in self.order if self.bones[c]['parent'] == name]
            return dict(name=name, origin=b['pivot'], color=0, uuid=b['uuid'], export=True, mirror_uv=False,
                        isOpen=True, locked=False, visibility=True, autouv=0, children=children)

        model = dict(
            meta=dict(format_version='4.5', model_format='free', box_uv=False),
            name=self.name, model_identifier=self.name, visible_box=[1.5, 2, 0],
            resolution=dict(width=self.size, height=self.size), elements=elements,
            outliner=[group(n) for n in self.order if self.bones[n]['parent'] is None],
            textures=[dict(path='', name=f'{self.name}.png', folder='', namespace='', id='0',
                           width=self.size, height=self.size, uv_width=self.size, uv_height=self.size,
                           particle=False, render_mode='default', visible=True, internal=True, saved=True,
                           uuid=self.uid(), relative_path=f'{self.name}.png',
                           source='data:image/png;base64,' + base64.b64encode(buf.getvalue()).decode())],
            animations=self.anims)
        path = os.path.join(out_dir, f'{self.name}.bbmodel')
        with open(path, 'w', encoding='utf8') as f:
            json.dump(model, f)
        print(f'{self.name}: elements={len(elements)} bones={len(self.bones)} '
              f'anims={len(self.anims)}: {", ".join(a["name"] for a in self.anims)}')
        return path


def clamp(c):
    return tuple(max(0, min(255, int(round(v)))) for v in c)


def mul(c, f):
    return clamp([v * f for v in c])


def mix(a, b, t):
    return clamp([a[i] + (b[i] - a[i]) * t for i in range(3)])
