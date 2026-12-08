"""Writes the North Pole dimension's data files (dimension, dimension type, noise settings,
surface rule, biomes, tags). Run from the repo root: python art/world/make_north_pole.py <minecraft jar>"""
import json, os, sys, zipfile

JAR = sys.argv[1]
OUT = 'src/main/resources/data/mythica'
jar = zipfile.ZipFile(JAR)

def vanilla(path):
    return json.loads(jar.read('data/minecraft/' + path))

def write(path, data):
    p = os.path.join(OUT, path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', encoding='utf8') as f:
        json.dump(data, f, indent=2)
        f.write('\n')

# ---------------------------------------------------------------- dimension type
dt = vanilla('dimension_type/overworld.json')
dt['attributes'].update({
    'minecraft:visual/sky_color': '#9cc4ff',
    'minecraft:visual/fog_color': '#e4efff',
    'minecraft:visual/cloud_color': '#f4ffffff',
    'minecraft:audio/background_music': {
        'default': {'max_delay': 18000, 'min_delay': 6000, 'sound': 'minecraft:music.overworld.frozen_peaks'},
        'creative': {'max_delay': 18000, 'min_delay': 6000, 'sound': 'minecraft:music.overworld.snowy_slopes'},
    },
})
dt['attributes'].pop('minecraft:gameplay/nether_portal_spawns_piglin', None)
write('dimension_type/north_pole.json', dt)

# ---------------------------------------------------------------- terrain: the Overworld's shapes, our own ground
ns = vanilla('worldgen/noise_settings/overworld.json')
ns['material_rule'] = 'mythica:north_pole'
write('worldgen/noise_settings/north_pole.json', ns)

def block(b): return {'type': 'minecraft:block', 'result_state': b}
def cond(c, then): return {'type': 'minecraft:condition', 'if_true': c, 'then_run': then}
def noise(name, lo, hi): return {'type': 'minecraft:noise_threshold', 'noise': name, 'min_threshold': lo, 'max_threshold': hi}
def biome(*ids): return {'type': 'minecraft:biome', 'biome_is': list(ids)}

floor_ground = {'type': 'minecraft:sequence', 'sequence': [
    # Ice cliffs on the peaks, rock cliffs elsewhere.
    cond({'type': 'minecraft:steep'}, {'type': 'minecraft:sequence', 'sequence': [
        cond(biome('mythica:glacier_peaks'), block('minecraft:packed_ice')),
        block('minecraft:stone')]}),
    # Glacier patches of packed and blue ice up high.
    cond(biome('mythica:glacier_peaks'), {'type': 'minecraft:sequence', 'sequence': [
        cond(noise('minecraft:packed_ice', 0.0, 0.2), block('minecraft:packed_ice')),
        cond(noise('minecraft:ice', 0.0, 0.03), block('minecraft:blue_ice'))]}),
    cond('minecraft:not_underwater', block('minecraft:snow_block')),
    block('minecraft:gravel')]}
under_ground = {'type': 'minecraft:sequence', 'sequence': [
    cond('minecraft:not_underwater', {'type': 'minecraft:sequence', 'sequence': [
        cond(noise('minecraft:surface', -0.2, 0.2), block('minecraft:packed_ice')),
        block('minecraft:snow_block')]}),
    block('minecraft:gravel')]}
write('worldgen/material_rule/north_pole.json', {'type': 'minecraft:sequence', 'sequence': [
    'minecraft:bedrock_floor',
    'minecraft:overworld/copper_ore_vein',
    'minecraft:overworld/iron_ore_vein',
    cond({'type': 'minecraft:above_preliminary_surface'}, {'type': 'minecraft:sequence', 'sequence': [
        cond('minecraft:on_floor', floor_ground),
        cond('minecraft:under_floor', under_ground)]}),
    'minecraft:overworld/underground']})

# ---------------------------------------------------------------- biomes
snowy = vanilla('worldgen/biome/snowy_plains.json')
ores = snowy['features'][6]

def spawns(creature, ambient=(), water=True):
    by = {'creature': creature}
    if ambient: by['ambient'] = list(ambient)
    if water:
        by['water_creature'] = [{'type': 'minecraft:squid', 'count': {'type': 'minecraft:uniform', 'min_inclusive': 1, 'max_inclusive': 3}, 'weight': 2}]
        by['water_ambient'] = [{'type': 'minecraft:salmon', 'count': {'type': 'minecraft:uniform', 'min_inclusive': 1, 'max_inclusive': 4}, 'weight': 10},
                               {'type': 'minecraft:cod', 'count': {'type': 'minecraft:uniform', 'min_inclusive': 2, 'max_inclusive': 5}, 'weight': 8}]
    return {'argument': {'spawn_costs': {}, 'spawns_by_category': by}, 'modifier': 'overlay'}

def mob(t, w, lo, hi): return {'type': t, 'weight': w, 'count': {'type': 'minecraft:uniform', 'min_inclusive': lo, 'max_inclusive': hi}}
RABBIT, FOX = mob('minecraft:rabbit', 10, 2, 3), mob('minecraft:fox', 6, 1, 2)
# Wild deer (not Juniper: she's the story's one and only reindeer) and vanilla neutral mobs.
DEER, POLAR_BEAR = mob('mythica:deer', 10, 2, 4), mob('minecraft:polar_bear', 2, 1, 2)
WOLF, GOAT = mob('minecraft:wolf', 4, 2, 4), mob('minecraft:goat', 6, 1, 3)
FAIRY = mob('mythica:snow_fairy', 6, 1, 2)
YETI = mob('mythica:yeti', 3, 1, 1)

def make(name, vegetation, creature, sky, extra_raw=(), landmarks=(), villages=(), lakes=False, ambient=(FAIRY,), water='#3d57d6', creature_chance=0.08):
    features = [[], ['minecraft:lake_lava_underground'] if lakes else [], ['minecraft:amethyst_geode'], [], list(landmarks),
                list(extra_raw), ores, [], ['minecraft:spring_water'], vegetation, list(villages) + ['minecraft:freeze_top_layer']]
    write(f'worldgen/biome/{name}.json', {
        'attributes': {
            'minecraft:gameplay/creature_world_gen_spawn_probability': creature_chance,
            'minecraft:gameplay/natural_mob_spawns': spawns(creature, ambient),
            'minecraft:visual/sky_color': sky,
        },
        'carvers': ['minecraft:cave', 'minecraft:cave_extra_underground'],
        'downfall': 0.6,
        'effects': {'water_color': water},
        'features': features,
        'has_precipitation': True,
        'temperature': -0.5,
    })

# ---------------------------------------------------------------- our trees and decor (Java features in
# com.mythica.northpole.worldgen.NorthPoleFeatures), placed like vanilla trees
def trees(count, extra_chance=0, extra=1):
    c = count if not extra_chance else {'type': 'minecraft:weighted_list', 'distribution': [
        {'data': count, 'weight': 100 - extra_chance}, {'data': count + extra, 'weight': extra_chance}]}
    return [{'type': 'minecraft:count', 'count': c}, {'type': 'minecraft:in_square'},
            {'type': 'minecraft:surface_water_depth_filter', 'max_water_depth': 0},
            {'type': 'minecraft:heightmap', 'heightmap': 'OCEAN_FLOOR'}, {'type': 'minecraft:biome'}]

def rare(chance):
    return [{'type': 'minecraft:rarity_filter', 'chance': chance}, {'type': 'minecraft:in_square'},
            {'type': 'minecraft:surface_water_depth_filter', 'max_water_depth': 0},
            {'type': 'minecraft:heightmap', 'heightmap': 'OCEAN_FLOOR'}, {'type': 'minecraft:biome'}]

def placed(name, feature, placement):
    write(f'worldgen/placed_feature/{name}.json', {'feature': 'mythica:' + feature, 'placement': placement})
    return 'mythica:' + name

FOREST_PINES = placed('forest_pines', 'frosted_pine', trees(5, 30, 2))
FIELD_PINES = placed('field_pines', 'frosted_pine', rare(3))
GROVE_TREES = placed('grove_trees', 'candy_cane_tree', trees(4, 40, 2))
GROVE_PINES = placed('grove_pines', 'frosted_pine', rare(4))
PEAK_CRYSTALS = placed('peak_crystals', 'crystal_tree', trees(1, 50, 1))
FIELD_CRYSTALS = placed('field_crystals', 'crystal_tree', rare(9))
DECOR = placed('decor', 'north_pole_decor', trees(1, 50, 1))
DECOR_RICH = placed('decor_rich', 'north_pole_decor', trees(2, 50, 2))
DECOR_SPARSE = placed('decor_sparse', 'north_pole_decor', rare(3))
# Landmarks: rare, and only where the ground is fairly flat (the features check that themselves).
WORKSHOP = placed('elf_workshop', 'elf_workshop', rare(48))
RUINS = placed('gingerbread_ruins', 'gingerbread_ruins', rare(40))
SPIRE = placed('ice_spire', 'ice_spire', rare(30))
# Elf villages go in the last step, after the trees, so their plots are cleared of them.
VILLAGE = placed('elf_village', 'elf_village', rare(36))
VILLAGE_FOREST = placed('elf_village_forest', 'elf_village', rare(48))

make('snowfields', [FIELD_PINES, FIELD_CRYSTALS, DECOR_RICH, 'minecraft:pile_snow'], [RABBIT, FOX, DEER, POLAR_BEAR], '#a3c8ff',
     landmarks=[WORKSHOP], villages=[VILLAGE])
make('frosted_forest', [FOREST_PINES, DECOR, 'minecraft:pile_snow'], [RABBIT, FOX, DEER, WOLF], '#9cc0ff',
     landmarks=[WORKSHOP], villages=[VILLAGE_FOREST], creature_chance=0.1)
make('candy_cane_grove', [GROVE_TREES, GROVE_PINES, DECOR_RICH, 'minecraft:pile_snow'], [RABBIT, DEER], '#b2c4ff',
     landmarks=[RUINS], creature_chance=0.1)
make('glacier_peaks', [PEAK_CRYSTALS, 'minecraft:ice_spike', 'minecraft:ice_patch', 'minecraft:pile_ice', DECOR_SPARSE], [RABBIT, GOAT, POLAR_BEAR, YETI], '#8fb8ff', ambient=(),
     landmarks=[SPIRE])
make('frozen_sea', ['minecraft:iceberg_packed', 'minecraft:iceberg_blue', 'minecraft:blue_ice'], [], '#9cc4ff', ambient=(),
     water='#3938c9')

# ---------------------------------------------------------------- where each biome goes
ANY, UP = [-1.0, 1.0], [-2.0, 2.0]
def point(b, temp=ANY, hum=ANY, cont=UP, ero=ANY, weird=ANY):
    return {'biome': 'mythica:' + b, 'parameters': {'temperature': temp, 'humidity': hum, 'continentalness': cont,
            'erosion': ero, 'weirdness': weird, 'depth': 0.0, 'offset': 0.0}}
biomes = [
    point('frozen_sea', cont=[-1.2, -0.19]),
    point('glacier_peaks', cont=[0.2, 1.0], ero=[-1.0, 0.05]),
    point('frosted_forest', cont=[-0.19, 1.0], hum=[0.1, 1.0], ero=[0.05, 1.0], weird=[-1.0, 0.4]),
    point('candy_cane_grove', cont=[-0.19, 1.0], hum=[0.1, 1.0], ero=[0.05, 1.0], weird=[0.4, 1.0]),
    point('snowfields', cont=[-0.19, 1.0], hum=[-1.0, 0.1], ero=[0.05, 1.0]),
]
write('dimension/north_pole.json', {'type': 'mythica:north_pole', 'generator': {
    'type': 'minecraft:noise', 'settings': 'mythica:north_pole',
    'biome_source': {'type': 'minecraft:multi_noise', 'biomes': biomes}}})

# White rabbits and snow foxes, like any snowy place.
ALL = ['mythica:snowfields', 'mythica:frosted_forest', 'mythica:candy_cane_grove', 'mythica:glacier_peaks', 'mythica:frozen_sea']
for tag in ('spawns_snow_foxes', 'spawns_white_rabbits'):
    p = os.path.join('src/main/resources/data/minecraft/tags/worldgen/biome', tag + '.json')
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', encoding='utf8') as f:
        json.dump({'replace': False, 'values': ALL}, f, indent=2)
        f.write('\n')
# Polar bears spawn on snow and ice here (vanilla wants grass, or ice in frozen oceans).
def add_tag(path, values):
    p = os.path.join('src/main/resources/data/minecraft/tags', path + '.json')
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', encoding='utf8') as f:
        json.dump({'replace': False, 'values': values}, f, indent=2)
        f.write('\n')
add_tag('worldgen/biome/polar_bears_spawn_on_alternate_blocks', ALL)
add_tag('block/polar_bears_spawnable_on_alternate', ['minecraft:snow', 'minecraft:snow_block', 'minecraft:packed_ice'])
print('ok')
