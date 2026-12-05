"""Build the pug in Blender from pug.bbmodel and render previews.

    blender -b --python art/pug/preview_pug.py -- <out_dir> [shot ...]

A shot is  name=anim@time+anim@time  (later animations win per bone), or "rest".
Prefix the shot with ! to hide the Santa hat. Each shot may end with :azimuth.
With no shots it renders the four reference views and saves pug_preview.blend.
"""
import bpy, json, math, os, sys
from mathutils import Matrix, Vector

HERE = os.path.dirname(os.path.abspath(__file__))
argv = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []
OUT = argv[0] if argv else HERE
SHOTS = argv[1:]
os.makedirs(OUT, exist_ok=True)

data = json.load(open(os.path.join(HERE, 'pug.bbmodel'), encoding='utf8'))
TW = data['resolution']['width']; TH = data['resolution']['height']

parent_of, pivot_of, elem_bone, name_of, uuid_of = {}, {}, {}, {}, {}
def walk(g, parent=None):
    parent_of[g['uuid']] = parent; pivot_of[g['uuid']] = Vector(g['origin'])
    name_of[g['uuid']] = g['name']; uuid_of[g['name']] = g['uuid']
    for c in g['children']:
        if isinstance(c, str): elem_bone[c] = g['uuid']
        else: walk(c, g['uuid'])
for g in data['outliner']: walk(g)
anims = {a['name']: a for a in data['animations']}

def sample(keys, ch, t, default):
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
def bb2bl(v): return Vector((v[0] * S, -v[2] * S, v[1] * S))

def build_mesh(layers, show_hat):
    cache = {}
    def local(u):
        rot = pos = scl = None
        for name, t in layers:
            a = anims[name]
            if u in a['animators']:
                ks = a['animators'][u]['keyframes']
                t2 = t % a['length'] if a['loop'] == 'loop' and t > a['length'] else t
                r = sample(ks, 'rotation', t2, None); p = sample(ks, 'position', t2, None); s = sample(ks, 'scale', t2, None)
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
    hat = uuid_of['santa_hat']
    def under_hat(u):
        while u is not None:
            if u == hat: return True
            u = parent_of[u]
        return False

    verts, faces, uvs = [], [], []
    for el in data['elements']:
        bu = elem_bone[el['uuid']]
        if not show_hat and under_hat(bu): continue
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
            u1, v1, u2, v2 = el['faces'][fn]['uv']
            idx = []
            for p in q:
                p = R @ (Vector(p) - o) + o
                verts.append(bb2bl(W @ p)); idx.append(len(verts) - 1)
            faces.append(idx)
            uvs.append([(u1 / TW, 1 - v1 / TH), (u1 / TW, 1 - v2 / TH), (u2 / TW, 1 - v2 / TH), (u2 / TW, 1 - v1 / TH)])
    me = bpy.data.meshes.new('pug')
    me.from_pydata([tuple(v) for v in verts], [], faces)
    uvl = me.uv_layers.new(name='UV')
    for poly, uv in zip(me.polygons, uvs):
        for li, c in zip(poly.loop_indices, uv):
            uvl.data[li].uv = c
    me.materials.append(mat)
    return me

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
img = bpy.data.images.load(os.path.join(HERE, 'pug.png'))
mat = bpy.data.materials.new('pug'); mat.use_nodes = True
nt = mat.node_tree; bsdf = nt.nodes['Principled BSDF']
tex = nt.nodes.new('ShaderNodeTexImage'); tex.image = img; tex.interpolation = 'Closest'
nt.links.new(tex.outputs['Color'], bsdf.inputs['Base Color'])
bsdf.inputs['Roughness'].default_value = 0.85

world = bpy.data.worlds.new('w'); scene.world = world; world.use_nodes = True
world.node_tree.nodes['Background'].inputs['Color'].default_value = (0.86, 0.87, 0.9, 1)
world.node_tree.nodes['Background'].inputs['Strength'].default_value = 1.0
for name, energy, rot in (('sun', 3.2, (50, 0, 35)), ('fill', 1.2, (65, 0, 215))):
    l = bpy.data.objects.new(name, bpy.data.lights.new(name, 'SUN'))
    l.data.energy = energy; l.rotation_euler = [math.radians(a) for a in rot]
    scene.collection.objects.link(l)
ground = bpy.data.meshes.new('ground')
ground.from_pydata([(-6, -6, 0), (6, -6, 0), (6, 6, 0), (-6, 6, 0)], [], [(0, 1, 2, 3)])
gm = bpy.data.materials.new('ground'); gm.use_nodes = True
gm.node_tree.nodes['Principled BSDF'].inputs['Base Color'].default_value = (0.8, 0.8, 0.82, 1)
ground.materials.append(gm)
scene.collection.objects.link(bpy.data.objects.new('ground', ground))

cam = bpy.data.objects.new('cam', bpy.data.cameras.new('cam'))
cam.data.type = 'ORTHO'; cam.data.ortho_scale = 2.0
scene.collection.objects.link(cam); scene.camera = cam
scene.render.engine = 'BLENDER_EEVEE'
scene.render.resolution_x = 640; scene.render.resolution_y = 560
scene.view_settings.view_transform = 'Standard'

pug = None
def shoot(name, layers, az, show_hat=True):
    global pug
    if pug: bpy.data.objects.remove(pug)
    pug = bpy.data.objects.new('Pug', build_mesh(layers, show_hat))
    scene.collection.objects.link(pug)
    center = Vector((0, 0.1, 0.5))
    a = math.radians(az)
    d = Vector((math.cos(a), math.sin(a), 0.32)).normalized()
    cam.location = center + d * 10
    cam.rotation_euler = (center - cam.location).to_track_quat('-Z', 'Y').to_euler()
    scene.render.filepath = os.path.join(OUT, f'{name}.png')
    bpy.ops.render.render(write_still=True)

# camera azimuth: model front points to Blender -Y (Blockbench -Z -> Blender +Y? no: bb2bl maps z->-y so front is +Y)
FRONT, SIDE, BACK, HERO = 90, 0, 270, 50
if not SHOTS:
    for n, az in (('front', FRONT), ('side', SIDE), ('back', BACK), ('hero', HERO)):
        shoot(n, [], az, show_hat=False)
    shoot('christmas', [], HERO, show_hat=True)
    bpy.ops.wm.save_as_mainfile(filepath=os.path.join(OUT, 'pug_preview.blend'))
else:
    for s in SHOTS:
        name, spec = s.split('=', 1)
        show_hat = not name.startswith('!'); name = name.lstrip('!')
        az = HERO
        if ':' in spec: spec, az = spec.rsplit(':', 1); az = float(az)
        layers = []
        if spec != 'rest':
            for part in spec.split('+'):
                n, t = part.split('@'); layers.append((n, float(t)))
        shoot(name, layers, az, show_hat)
print('DONE')
