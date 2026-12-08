"""Renders a block region from a world save as an isometric picture, with real block textures.

    python art/lib/iso.py <region dir> x0 y0 z0 x1 y1 z1 out.png [scale]

Reads the .mca files directly (needs the NBT reader in art/lib/nbt_read.py), so the world must
be saved. Knows the Mythica North Pole blocks and the vanilla blocks they sit among; anything
unknown is drawn as a grey cube. Made for tree and decor previews, not as a general renderer.
"""
import io, math, os, sys, zipfile, glob
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from nbt_read import chunks  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
MOD = os.path.join(HERE, '..', '..', 'src', 'main', 'resources', 'assets', 'mythica', 'textures', 'block')
JAR = glob.glob(os.path.join(HERE, '..', '..', '.gradle', 'loom-cache', 'minecraftMaven', 'net', 'minecraft',
                             'minecraft-clientOnly-*', '26.3', 'minecraft-clientOnly-*-26.3.jar'))[0]
_jar = zipfile.ZipFile(JAR)
_tex = {}
T = 12  # half a block's screen width, in pixels


def tex(name):
    """'mythica:x' or 'x' (vanilla) block texture as RGBA."""
    if name not in _tex:
        if name.startswith('mythica:'):
            img = Image.open(os.path.join(MOD, name[8:] + '.png'))
        else:
            img = Image.open(io.BytesIO(_jar.read(f'assets/minecraft/textures/block/{name}.png')))
        img = img.convert('RGBA')
        if img.height > img.width:
            img = img.crop((0, 0, img.width, img.width))     # animated strip: first frame
        if name in ('grass_block_top',):
            tint = Image.new('RGBA', img.size, (124, 189, 107, 255))
            img = Image.composite(Image.blend(img, tint, 0.0), img, img)
            r, g, b, a = img.split()
            img = Image.merge('RGBA', (r.point(lambda v: v * 124 // 255), g.point(lambda v: v * 189 // 255), b.point(lambda v: v * 107 // 255), a))
        _tex[name] = img
    return _tex[name]


def project(x, y, z):
    return (x - z) * T, (x + z) * T / 2 - y * T


_sprites = {}


def face_sprite(texname, p0, pu, pv, shade, uv=(0, 0, 16, 16)):
    """One textured face, as a sprite placed with its origin at the block's projected (0,0,0)."""
    key = (texname, p0, pu, pv, shade, uv)
    if key in _sprites:
        return _sprites[key]
    src = tex(texname)
    s = src.width / 16
    src = src.crop((int(uv[0] * s), int(uv[1] * s), int(uv[2] * s), int(uv[3] * s)))
    a0, au, av = project(*p0), project(*pu), project(*pv)
    W, H = 2 * T + 2, 2 * T + 2
    ox, oy = T + 1, T + 1                       # sprite pixel of the block's projected origin
    ux, uy = (au[0] - a0[0]) / src.width, (au[1] - a0[1]) / src.width
    vx, vy = (av[0] - a0[0]) / src.height, (av[1] - a0[1]) / src.height
    det = ux * vy - vx * uy
    if abs(det) < 1e-9:
        _sprites[key] = None
        return None
    # output (X,Y) -> input (u,v): solve [ux vx; uy vy] (u,v) = (X - ox - a0x, Y - oy - a0y)
    ia, ib, id_, ie = vy / det, -vx / det, -uy / det, ux / det
    cx, cy = -(ox + a0[0]), -(oy + a0[1])
    data = (ia, ib, ia * cx + ib * cy, id_, ie, id_ * cx + ie * cy)
    img = src.transform((W, H), Image.AFFINE, data, resample=Image.NEAREST)
    if shade != 1:
        r, g, b, a = img.split()
        f = lambda v: int(v * shade)
        img = Image.merge('RGBA', (r.point(f), g.point(f), b.point(f), a))
    _sprites[key] = img
    return img


def box_faces(box, top, sx, sz, top_uv=(0, 0, 16, 16), side_uv=None):
    """Sprites for the three visible faces (+y, +x, +z) of a box in block-local units."""
    x0, y0, z0, x1, y1, z1 = box
    su = side_uv or (0, 16 * (1 - y1), 16, 16 * (1 - y0))
    out = []
    out.append(face_sprite(top, (x0, y1, z0), (x1, y1, z0), (x0, y1, z1), 1.0, top_uv))
    out.append(face_sprite(sx, (x1, y1, z1), (x1, y1, z0), (x1, y0, z1), 0.62, su))
    out.append(face_sprite(sz, (x0, y1, z1), (x1, y1, z1), (x0, y0, z1), 0.8, su))
    return [s for s in out if s is not None]


FULL = (0, 0, 0, 1, 1, 1)


def cube(top, side=None, bottom=None):
    side = side or top
    return lambda props: box_faces(FULL, top, side, side)


def plant(texname):
    def f(props):
        a = face_sprite(texname, (0, 1, 0.5), (1, 1, 0.5), (0, 0, 0.5), 0.95)
        b = face_sprite(texname, (0.5, 1, 1), (0.5, 1, 0), (0.5, 0, 1), 0.85)
        return [s for s in (b, a) if s]
    return f


def ornament(color):
    t = f'mythica:{color}_ornament'
    return lambda props: (box_faces((0.47, 0.6, 0.47, 0.53, 1, 0.53), t, t, t, (8, 0, 9, 6), (8, 0, 9, 6))
                          + box_faces((0.31, 0.19, 0.31, 0.69, 0.56, 0.69), t, t, t, (0, 0, 6, 6), (0, 0, 6, 6)))


def present(props):
    c = ['red', 'green', 'blue', 'gold'][int(props.get('color', '0'))]
    return box_faces((0.09, 0, 0.09, 0.91, 0.75, 0.91), f'mythica:present_{c}_top', f'mythica:present_{c}', f'mythica:present_{c}')


def snow_layer(props):
    h = int(props.get('layers', '1')) * 2 / 16
    return box_faces((0, 0, 0, 1, h, 1), 'snow', 'snow', 'snow')


def pumpkin(props):
    f = props.get('facing', 'south')
    return box_faces(FULL, 'pumpkin_top', 'carved_pumpkin' if f == 'east' else 'pumpkin_side',
                     'carved_pumpkin' if f == 'south' else 'pumpkin_side')


def log(name):
    def f(props):
        if props.get('axis', 'y') == 'y':
            return box_faces(FULL, name + '_top', name, name)
        if props.get('axis') == 'x':
            return box_faces(FULL, name, name + '_top', name)
        return box_faces(FULL, name, name, name + '_top')
    return f


def lights(props):
    return box_faces(FULL, 'mythica:frosted_pine_leaves', 'mythica:frosted_pine_leaves', 'mythica:frosted_pine_leaves') + \
        box_faces(FULL, 'mythica:frosted_pine_lights', 'mythica:frosted_pine_lights', 'mythica:frosted_pine_lights')


def candy_cane(props):
    t = 'mythica:candy_cane_log'
    f = props.get('facing', 'north')
    hook = {'north': (0.44, 0.81, 0.19, 0.56, 0.94, 0.56), 'south': (0.44, 0.81, 0.44, 0.56, 0.94, 0.81),
            'east': (0.44, 0.81, 0.44, 0.81, 0.94, 0.56), 'west': (0.19, 0.81, 0.44, 0.56, 0.94, 0.56)}[f]
    tip = {'north': (0.44, 0.62, 0.19, 0.56, 0.81, 0.31), 'south': (0.44, 0.62, 0.69, 0.56, 0.81, 0.81),
           'east': (0.69, 0.62, 0.44, 0.81, 0.81, 0.56), 'west': (0.19, 0.62, 0.44, 0.31, 0.81, 0.56)}[f]
    return box_faces((0.44, 0, 0.44, 0.56, 0.81, 0.56), t, t, t, (0, 0, 2, 2), (0, 0, 2, 13)) + \
        box_faces(hook, t, t, t, (0, 0, 2, 2), (0, 0, 6, 2)) + box_faces(tip, t, t, t, (0, 0, 2, 2), (0, 0, 2, 3))


BLOCKS = {
    'mythica:frosted_pine_log': log('mythica:frosted_pine_log'),
    'mythica:candy_cane_log': log('mythica:candy_cane_log'),
    'mythica:frosted_pine_leaves': cube('mythica:frosted_pine_leaves'),
    'mythica:frosted_pine_lights': lights,
    'mythica:peppermint_leaves': cube('mythica:peppermint_leaves'),
    'mythica:ice_crystal': cube('mythica:ice_crystal'),
    'mythica:red_ornament': ornament('red'), 'mythica:gold_ornament': ornament('gold'),
    'mythica:blue_ornament': ornament('blue'), 'mythica:silver_ornament': ornament('silver'),
    'mythica:frost_flower': plant('mythica:frost_flower'),
    'mythica:candy_cane': candy_cane,
    'mythica:present': present,
    'minecraft:snow_block': cube('snow'),
    'minecraft:snow': snow_layer,
    'minecraft:blue_ice': cube('blue_ice'),
    'minecraft:packed_ice': cube('packed_ice'),
    'minecraft:grass_block': lambda p: box_faces(FULL, 'grass_block_top', 'grass_block_side', 'grass_block_side'),
    'minecraft:dirt': cube('dirt'),
    'minecraft:stone': cube('stone'),
    'minecraft:spruce_leaves': cube('spruce_leaves'),
    'minecraft:spruce_log': cube('spruce_log'),
    'minecraft:powder_snow': cube('powder_snow'),
    'minecraft:ice': cube('ice'),
    'minecraft:copper_ore': cube('copper_ore'),
    'minecraft:iron_ore': cube('iron_ore'),
    'minecraft:coal_ore': cube('coal_ore'),
    'minecraft:deepslate': cube('deepslate'),
    'minecraft:calcite': cube('calcite'),
    'minecraft:tuff': cube('tuff'),
    'minecraft:granite': cube('granite'),
    'minecraft:diorite': cube('diorite'),
    'minecraft:andesite': cube('andesite'),
    'minecraft:gravel': cube('gravel'),
    'minecraft:spruce_fence': lambda p: box_faces((0.375, 0, 0.375, 0.625, 1, 0.625), 'spruce_planks', 'spruce_planks', 'spruce_planks'),
    'minecraft:lantern': lambda p: box_faces((0.31, 0, 0.31, 0.69, 0.5, 0.69), 'lantern', 'lantern', 'lantern', (0, 9, 6, 15), (0, 2, 6, 9)),
    'minecraft:carved_pumpkin': pumpkin,
}


OPAQUE = {'minecraft:snow_block', 'minecraft:stone', 'minecraft:dirt', 'minecraft:grass_block', 'minecraft:packed_ice',
          'minecraft:blue_ice', 'minecraft:gravel', 'minecraft:andesite', 'minecraft:diorite', 'minecraft:granite', 'minecraft:tuff',
          'mythica:frosted_pine_log', 'mythica:candy_cane_log', 'minecraft:deepslate', 'minecraft:calcite', 'minecraft:coal_ore',
          'minecraft:iron_ore', 'minecraft:copper_ore'}


def pname(p):
    return (p.get('id') or p.get('Name') or p.get('')) if isinstance(p, dict) else p


def load(region, x0, y0, z0, x1, y1, z1):
    out = {}
    for path in glob.glob(os.path.join(region, '*.mca')):
        for _, c in chunks(path):
            cx, cz = c['xPos'], c['zPos']
            if cx * 16 + 15 < x0 or cx * 16 > x1 or cz * 16 + 15 < z0 or cz * 16 > z1:
                continue
            for s in c.get('sections', []):
                sy = s['Y'] * 16
                if sy + 15 < y0 or sy > y1:
                    continue
                bs = s.get('block_states', {})
                pal = bs.get('palette', [])
                names = [(pname(p), (p.get('properties') or p.get('Properties') or {}) if isinstance(p, dict) else {}) for p in pal]
                data = bs.get('data')
                bits = max(4, (len(pal) - 1).bit_length())
                per = 64 // bits
                mask = (1 << bits) - 1
                for i in range(4096):
                    v = 0 if data is None else ((data[i // per] & 0xFFFFFFFFFFFFFFFF) >> ((i % per) * bits)) & mask
                    n, props = names[v]
                    if n == 'minecraft:air':
                        continue
                    y = sy + (i >> 8); z = cz * 16 + ((i >> 4) & 15); x = cx * 16 + (i & 15)
                    if x0 <= x <= x1 and y0 <= y <= y1 and z0 <= z <= z1:
                        out[(x, y, z)] = (n, props)
    return out


def render(blocks, out, scale=2, bg=(150, 182, 220, 255)):
    if not blocks:
        raise SystemExit('nothing to draw')
    pts = [project(x, y, z) for (x, y, z) in blocks]
    minx = min(p[0] for p in pts) - 2 * T; maxx = max(p[0] for p in pts) + 2 * T
    miny = min(p[1] for p in pts) - 2 * T; maxy = max(p[1] for p in pts) + 2 * T
    img = Image.new('RGBA', (int(maxx - minx), int(maxy - miny)), bg)
    unknown = set()
    solid = {k for k, v in blocks.items() if v[0] in OPAQUE}
    for (x, y, z) in sorted(blocks, key=lambda p: (p[0] + p[2], p[1], p[0])):
        n, props = blocks[(x, y, z)]
        if (x, y + 1, z) in solid and (x + 1, y, z) in solid and (x, y, z + 1) in solid:
            continue                                   # can't be seen
        drawer = BLOCKS.get(n)
        if drawer is None:
            unknown.add(n)
            drawer = cube('gray_concrete')
        px, py = project(x, y, z)
        for spr in drawer(props):
            img.alpha_composite(spr, (int(px - minx - T - 1), int(py - miny - T - 1)))
    if unknown:
        print('drawn as grey:', ', '.join(sorted(unknown)))
    img = img.resize((img.width * scale, img.height * scale), Image.NEAREST)
    img.save(out)
    return img


if __name__ == '__main__':
    region = sys.argv[1]
    x0, y0, z0, x1, y1, z1 = map(int, sys.argv[2:8])
    render(load(region, x0, y0, z0, x1, y1, z1), sys.argv[8], int(sys.argv[9]) if len(sys.argv) > 9 else 2)
