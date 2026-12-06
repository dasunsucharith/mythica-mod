"""Render previews of a cube-model .bbmodel in Blender (works headless).

    blender -b --python art/lib/preview.py -- <model.bbmodel> <out_dir> [shot ...]

A shot is  name=anim@time+anim@time[:azimuth]  (later animations win per bone) or
name=rest[:azimuth]. With no shots it renders front/side/back/hero views, a 4-up turnaround
sheet (turnaround.png) and saves <name>_preview.blend in out_dir.
Set PREVIEW_BG="r,g,b" (0-1) for a different backdrop. PREVIEW_FOCUS=<bone> frames just that
bone and its children (e.g. head, for dialogue portraits) in a square PREVIEW_SIZE image
(default 256) with a transparent background. Azimuths: front 90, side 0 (model's right side), back 270, hero 55.
"""
import bpy, json, math, os, sys
from mathutils import Matrix, Vector

argv = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []
MODEL = argv[0]
OUT = argv[1] if len(argv) > 1 else os.path.dirname(MODEL)
SHOTS = argv[2:]
os.makedirs(OUT, exist_ok=True)

data = json.load(open(MODEL, encoding='utf8'))
NAME = data['name']
TW = data['resolution']['width']; TH = data['resolution']['height']

parent_of, pivot_of, elem_bone, uuid_of = {}, {}, {}, {}
def walk(g, parent=None):
    parent_of[g['uuid']] = parent; pivot_of[g['uuid']] = Vector(g['origin']); uuid_of[g['name']] = g['uuid']
    for c in g['children']:
        if isinstance(c, str): elem_bone[c] = g['uuid']
        else: walk(c, g['uuid'])
for g in data['outliner']: walk(g)
anims = {a['name']: a for a in data['animations']}

def sample(keys, ch, t):
    ks = sorted([k for k in keys if k['channel'] == ch], key=lambda k: k['time'])
    if not ks: return None
    val = lambda k: Vector([float(k['data_points'][0][a]) for a in 'xyz'])
    if t <= ks[0]['time']: return val(ks[0])
    for a, b in zip(ks, ks[1:]):
        if a['time'] <= t <= b['time']:
            f = (t - a['time']) / max(1e-6, b['time'] - a['time'])
            return val(a).lerp(val(b), f)
    return val(ks[-1])

S = 1 / 16.0
VBONE = []
def bb2bl(v): return Vector((v[0] * S, -v[2] * S, v[1] * S))

def build_mesh(layers):
    cache = {}
    def local(u):
        rot = pos = scl = None
        for name, t in layers:
            a = anims[name]
            if u in a['animators']:
                ks = a['animators'][u]['keyframes']
                t2 = t % a['length'] if a['loop'] == 'loop' and t > a['length'] else t
                r = sample(ks, 'rotation', t2); p = sample(ks, 'position', t2); s = sample(ks, 'scale', t2)
                rot = r if r is not None else rot
                pos = p if p is not None else pos
                scl = s if s is not None else scl
        rot = rot or Vector((0, 0, 0)); pos = pos or Vector((0, 0, 0)); scl = scl or Vector((1, 1, 1))
        R4 = (Matrix.Rotation(math.radians(rot.z), 4, 'Z') @ Matrix.Rotation(math.radians(-rot.y), 4, 'Y')
              @ Matrix.Rotation(math.radians(-rot.x), 4, 'X'))
        Sc = Matrix.Diagonal((scl.x, scl.y, scl.z, 1))
        pv = pivot_of[u]
        return Matrix.Translation(Vector((-pos.x, pos.y, pos.z))) @ Matrix.Translation(pv) @ R4 @ Sc @ Matrix.Translation(-pv)
    def world(u):
        if u is None: return Matrix.Identity(4)
        if u not in cache: cache[u] = world(parent_of[u]) @ local(u)
        return cache[u]

    verts, faces, uvs = [], [], []
    VBONE.clear()
    for el in data['elements']:
        bu = elem_bone[el['uuid']]
        inf = el.get('inflate', 0)
        (x1, y1, z1), (x2, y2, z2) = [v - inf for v in el['from']], [v + inf for v in el['to']]
        o = Vector(el['origin']); r = el['rotation']
        R = (Matrix.Rotation(math.radians(r[0]), 3, 'X') @ Matrix.Rotation(math.radians(r[1]), 3, 'Y')
             @ Matrix.Rotation(math.radians(r[2]), 3, 'Z'))
        quads = {
            'north': [(x2, y2, z1), (x2, y1, z1), (x1, y1, z1), (x1, y2, z1)],
            'south': [(x1, y2, z2), (x1, y1, z2), (x2, y1, z2), (x2, y2, z2)],
            'east':  [(x2, y2, z2), (x2, y1, z2), (x2, y1, z1), (x2, y2, z1)],
            'west':  [(x1, y2, z1), (x1, y1, z1), (x1, y1, z2), (x1, y2, z2)],
            'up':    [(x1, y2, z1), (x1, y2, z2), (x2, y2, z2), (x2, y2, z1)],
            'down':  [(x1, y1, z2), (x1, y1, z1), (x2, y1, z1), (x2, y1, z2)],
        }
        W = world(bu)
        for fn, q in quads.items():
            if fn not in el['faces']: continue
            u1, v1, u2, v2 = el['faces'][fn]['uv']
            idx = []
            for p in q:
                p = R @ (Vector(p) - o) + o
                verts.append(bb2bl(W @ p)); idx.append(len(verts) - 1); VBONE.append(bu)
            faces.append(idx)
            uvs.append([(u1 / TW, 1 - v1 / TH), (u1 / TW, 1 - v2 / TH), (u2 / TW, 1 - v2 / TH), (u2 / TW, 1 - v1 / TH)])
    me = bpy.data.meshes.new(NAME)
    me.from_pydata([tuple(v) for v in verts], [], faces)
    uvl = me.uv_layers.new(name='UV')
    for poly, uv in zip(me.polygons, uvs):
        for li, c in zip(poly.loop_indices, uv):
            uvl.data[li].uv = c
    me.materials.append(mat)
    return me

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
png = os.path.join(os.path.dirname(MODEL), f'{NAME}.png')
img = bpy.data.images.load(png)
mat = bpy.data.materials.new(NAME); mat.use_nodes = True
nt = mat.node_tree; bsdf = nt.nodes['Principled BSDF']
tex = nt.nodes.new('ShaderNodeTexImage'); tex.image = img; tex.interpolation = 'Closest'
nt.links.new(tex.outputs['Color'], bsdf.inputs['Base Color'])
nt.links.new(tex.outputs['Alpha'], bsdf.inputs['Alpha'])
bsdf.inputs['Roughness'].default_value = 0.85
try:
    mat.surface_render_method = 'DITHERED'
except Exception:
    pass

world = bpy.data.worlds.new('w'); scene.world = world; world.use_nodes = True
# PREVIEW_BG="r,g,b" (0-1) picks a different backdrop, e.g. night blue for glowing creatures
BG = tuple(float(v) for v in os.environ.get('PREVIEW_BG', '0.86,0.87,0.9').split(','))
world.node_tree.nodes['Background'].inputs['Color'].default_value = BG + (1,)
for name, energy, rot in (('sun', 3.2, (50, 0, 35)), ('fill', 1.2, (65, 0, 215))):
    l = bpy.data.objects.new(name, bpy.data.lights.new(name, 'SUN'))
    l.data.energy = energy; l.rotation_euler = [math.radians(a) for a in rot]
    scene.collection.objects.link(l)
ground = bpy.data.meshes.new('ground')
ground.from_pydata([(-8, -8, 0), (8, -8, 0), (8, 8, 0), (-8, 8, 0)], [], [(0, 1, 2, 3)])
gm = bpy.data.materials.new('ground'); gm.use_nodes = True
gm.node_tree.nodes['Principled BSDF'].inputs['Base Color'].default_value = tuple(min(1, c * 0.93) for c in BG) + (1,)
ground.materials.append(gm)
scene.collection.objects.link(bpy.data.objects.new('ground', ground))

cam = bpy.data.objects.new('cam', bpy.data.cameras.new('cam'))
cam.data.type = 'ORTHO'
scene.collection.objects.link(cam); scene.camera = cam
scene.render.engine = 'BLENDER_EEVEE'
scene.render.resolution_x = 560; scene.render.resolution_y = 700
scene.view_settings.view_transform = 'Standard'

# frame the rest pose
rest = build_mesh([])
xs = [v.co.x for v in rest.vertices]; ys = [v.co.y for v in rest.vertices]; zs = [v.co.z for v in rest.vertices]
CENTER = Vector(((min(xs) + max(xs)) / 2, (min(ys) + max(ys)) / 2, max(zs) * 0.5))
cam.data.ortho_scale = max(max(zs) * 1.25, (max(xs) - min(xs)) * 1.5, (max(ys) - min(ys)) * 1.1, 1.0)
FOCUS = os.environ.get('PREVIEW_FOCUS')
if FOCUS:
    fu = uuid_of[FOCUS]
    def under(u):
        while u is not None:
            if u == fu: return True
            u = parent_of[u]
        return False
    pts = [v.co for v, b in zip(rest.vertices, VBONE) if under(b)]
    fx = [p.x for p in pts]; fz = [p.z for p in pts]
    CENTER = Vector(((min(fx) + max(fx)) / 2, 0, (min(fz) + max(fz)) / 2))
    cam.data.ortho_scale = max(max(fx) - min(fx), max(fz) - min(fz)) * 1.12
    size = int(os.environ.get('PREVIEW_SIZE', '256'))
    scene.render.resolution_x = scene.render.resolution_y = size
    scene.render.film_transparent = True
    bpy.data.objects['ground'].hide_render = True
bpy.data.meshes.remove(rest)

obj = None
def shoot(name, layers, az):
    global obj
    if obj: bpy.data.objects.remove(obj)
    obj = bpy.data.objects.new(NAME, build_mesh(layers))
    scene.collection.objects.link(obj)
    a = math.radians(az)
    d = Vector((math.cos(a), math.sin(a), 0.0 if FOCUS else 0.22)).normalized()
    cam.location = CENTER + d * 12
    cam.rotation_euler = (CENTER - cam.location).to_track_quat('-Z', 'Y').to_euler()
    path = os.path.join(OUT, f'{name}.png')
    scene.render.filepath = path
    bpy.ops.render.render(write_still=True)
    return path

FRONT, SIDE, BACK, HERO = 90, 0, 270, 55
if not SHOTS:
    paths = [shoot(n, [], az) for n, az in (('front', FRONT), ('hero', HERO), ('side', SIDE), ('back', BACK))]
    bpy.ops.wm.save_as_mainfile(filepath=os.path.join(OUT, f'{NAME}_preview.blend'))
    print('TURNAROUND ' + '|'.join(paths))
else:
    for s in SHOTS:
        name, spec = s.split('=', 1)
        az = HERO
        if ':' in spec: spec, az = spec.rsplit(':', 1); az = float(az)
        layers = []
        if spec != 'rest':
            for part in spec.split('+'):
                n, t = part.split('@'); layers.append((n, float(t)))
        shoot(name, layers, az)
print('DONE')
