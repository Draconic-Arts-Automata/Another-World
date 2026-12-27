"""Writes the data files of the rebuilt Hell (tensura:hell): noises, terrain, biomes, features, structures.

Run from the repository root:  python3 tools/hell/gen_world.py
Hell is mostly wilds: ash, slate ridges, gorges and floating isles. HellMap.java says where the six domains lie in them;
their data here is only their shape, ground, growth and life.
"""
import json, os

ROOT = os.path.join(os.path.dirname(__file__), '..', '..', 'src', 'main', 'resources', 'data')
MOD = 'tensura_anotherworld'


def write(ns, path, obj):
    p = os.path.join(ROOT, ns, path + '.json')
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', newline='\n') as f:
        json.dump(obj, f, indent=2)
        f.write('\n')


def m(name): return f'{MOD}:{name}'
def hell(name): return m('hell/' + name)


# --- the domains, in the order of HellRealm.java, and the two landscapes of the wilds -------------------------------
DOMAINS = {
    #                                 height hills crags rough dunes isles
    'rouge':   ('tensura:underworld_red_sands', 74, 9, 16, 0.4, 9, 0.5),
    'blanc':   (m('hell_blood_meadow'),         84, 9, 0, 0.15, 0, 0.0),
    'jaune':   (m('hell_yellow_wastes'),        82, 10, 34, 1.2, 0, 0.9),
    'violet':  (m('hell_thorn_depths'),         62, 12, 18, 1.5, 0, 0.3),
    'vert':    (m('hell_green_rot'),            66, 9, 0, 0.5, 0, 0.4),
    'bleu':    (m('hell_glacier'),              80, 7, 9, 0.2, 0, 0.5),
}
WILDS = {
    'wilds':   ('tensura:underworld_barrens',   74, 14, 12, 0.5, 0, 0.75),
    'ridges':  ('tensura:underworld_spikes',    84, 20, 58, 1.1, 0, 0.55),
}
DUNES = 'tensura:underworld_sands'  # the outer land of Jaune's domain
ABYSS = m('hell_abyss')


# --- density helpers ---------------------------------------------------------------------------------------------
def add(*a):
    r = a[0]
    for b in a[1:]:
        r = {'type': 'minecraft:add', 'argument1': r, 'argument2': b}
    return r
def mul(a, b): return {'type': 'minecraft:mul', 'argument1': a, 'argument2': b}
def un(t, a): return {'type': 'minecraft:' + t, 'argument': a}
def lo(a, b): return {'type': 'minecraft:min', 'argument1': a, 'argument2': b}
def hi(a, b): return {'type': 'minecraft:max', 'argument1': a, 'argument2': b}
def noise(n, xz, y): return {'type': 'minecraft:noise', 'noise': n, 'xz_scale': xz, 'y_scale': y}
def flat(a): return un('flat_cache', un('cache_2d', a))
def clamp(a, x, y): return {'type': 'minecraft:clamp', 'input': a, 'min': x, 'max': y}
def grad(y0, v0, y1, v1):
    return {'type': 'minecraft:y_clamped_gradient', 'from_y': y0, 'from_value': v0, 'to_y': y1, 'to_value': v1}
def df(name, obj):
    write(MOD, 'worldgen/density_function/hell/' + name, obj)
    return hell(name)


for name, octave, amps in [
    ('shape', -7, [1.0, 0.8, 0.5]), ('fray', -4, [1.0, 1.0, 0.8, 0.6]), ('plates', -7, [1.0, 0.9, 0.6, 0.3]), ('ridges', -9, [1.0, 0.6]),
    ('hills', -7, [1.0, 1.0, 0.5]), ('crags', -7, [1.0, 0.8, 0.5, 0.2]), ('dunes', -6, [1.0, 0.4]),
    ('rough', -5, [1.0, 1.0, 0.6]), ('isles', -6, [1.0, 0.9, 0.7]), ('isle_height', -8, [1.0, 0.5]),
    ('rift', -8, [1.0, 0.5, 0.2]), ('rift_places', -8, [1.0]), ('patches', -5, [1.0, 1.0]),
]:
    write(MOD, 'worldgen/noise/hell/' + name, {'firstOctave': octave, 'amplitudes': amps})

def hell_map(value): return flat({'type': m('hell_map'), 'shape': hell('shape'), 'value': value})
# which domain is nearest, how far inside it a column lies (0 to 1), and how far from its seat and from the way there
realm, inside, away, path = [df(n, hell_map(n)) for n in ('realm', 'inside', 'away', 'path')]
wild_ridges = df('wild_ridges', flat(noise(hell('ridges'), 1.0, 0.0)))


def spline(coordinate, *points):
    return {'type': 'minecraft:spline', 'spline': {'coordinate': coordinate, 'points': [{'location': l, 'value': v, 'derivative': 0.0} for l, v in points]}}
def invert(a): return add(1.0, mul(-1.0, a))
def blend(t, a, b): return add(mul(invert(t), a), mul(t, b))
def over_domains(column):
    """A value per landscape, eased from the wilds into the domain."""
    of_domain = spline(realm, *[(float(i), float(d[column])) for i, d in enumerate(DOMAINS.values())])
    of_wilds = spline(wild_ridges, (0.05, float(WILDS['wilds'][column])), (0.45, float(WILDS['ridges'][column])))
    return blend(inside, of_wilds, of_domain)


def ridge(n, xz, sharp):  # 1 on the crest line, 0 away from it
    return clamp(add(1.0, mul(-sharp, un('abs', noise(hell(n), xz, 0.0)))), 0.0, 1.0)

# the ground around the seat and along the way to it is even enough to walk
seat = spline(away, (62.0, 1.0), (105.0, 0.0))
way = mul(spline(path, (5.0, 1.0), (17.0, 0.0)), spline(away, (540.0, 1.0), (630.0, 0.0)))
even = df('even', flat(hi(seat, way)))
height = df('height', flat(add(
    over_domains(1),
    mul(over_domains(2), noise(hell('hills'), 1.0, 0.0)),
    mul(invert(even), add(
        mul(over_domains(3), un('square', ridge('crags', 1.0, 2.6))),
        mul(over_domains(5), ridge('dunes', 0.7, 2.0)),
        mul(mul(34.0, inside), noise(hell('isle_height'), 2.6, 0.0)))))))
# like the overworld: an offset of 0 is a surface at y 128, so vanilla's blending with older chunks works unchanged
offset = df('offset', flat(add(
    mul({'type': 'minecraft:blend_alpha'}, add(mul(1 / 128, height), -1.0)),
    mul(add(1.0, mul(-1.0, {'type': 'minecraft:blend_alpha'})), {'type': 'minecraft:blend_offset'}))))
ground = mul(10.0, add(grad(-64, 1.5, 320, -1.5), offset))
rough = df('rough', noise(hell('rough'), 1.0, 1.0))
ground = add(ground, mul(df('roughness', flat(mul(over_domains(4), add(1.0, mul(-0.7, even))))), rough))

# the gorges down to the Abyss: narrow at the bottom, wide at the top, broken into stretches
rift = add(un('abs', flat(noise(hell('rift'), 1.1, 0.0))),
           clamp(mul(0.6, add(-0.12, flat(noise(hell('rift_places'), 1.0, 0.0)))), 0.0, 1.0), mul(0.35, even),
           grad(-64, -0.055, 90, -0.13), mul(0.012, rough))
ground = lo(ground, mul(24.0, rift))
# inside a domain the land breaks up into islands. 'plate' is above 0 on them and grows towards their middle; in the wilds
# it is large everywhere, and an island hangs the deeper the larger it is, so the solid land there reaches the bottom
plate = df('plate', flat(add(mul(1.5, noise(hell('plates'), 1.35, 0.0)), 0.02, mul(1.6, even),
                             spline(inside, (0.0, 3.2), (0.45, 0.9), (1.0, -0.08)))))
hang = add(6.0, mul(58.0, plate), mul(150.0, hi(0.0, add(plate, -1.75))), mul(9.0, rough))
under = mul(0.10, add(grad(-64, -64.0, 256, 256.0), mul(-1.0, height), hang))
ground = lo(ground, lo(under, mul(7.0, plate)))
ground = hi(ground, grad(-64, 1.0, -56, -1.0))

# floating isles: flat above, ragged below
def isles(scale, middle, thin):
    n = flat(add(mul(75.0, add(noise(hell('isles'), scale, 0.0), -0.24)), mul(-60.0, add(1.0, mul(-1.0, over_domains(6))))))
    top = flat(add(middle, mul(26.0, noise(hell('isle_height'), scale, 0.0)), mul(3.0, noise(hell('hills'), 3.0, 0.0))))
    y = grad(-64, -64.0, 256, 256.0)
    above = add(top, mul(-1.0, y))
    below = add(y, mul(-1.0, top), mul(thin, n), mul(6.0, rough))
    return mul(0.12, lo(above, lo(below, mul(3.0, n))))
sky = hi(isles(1.0, 152.0, 1.0), isles(1.7, 188.0, 0.8))
density = df('density', hi(clamp(ground, -4.0, 4.0), clamp(sky, -4.0, 4.0)))

# --- surface ----------------------------------------------------------------------------------------------------
def block(b, **props):
    s = {'Name': b}
    if props: s['Properties'] = props
    return {'type': 'minecraft:block', 'result_state': s}
def seq(*r): return {'type': 'minecraft:sequence', 'sequence': list(r)}
def when(c, r): return {'type': 'minecraft:condition', 'if_true': c, 'then_run': r}
def biome(*b): return {'type': 'minecraft:biome', 'biome_is': list(b)}
def depth(offset=0, add_surface=False, secondary=0, kind='floor'):
    return {'type': 'minecraft:stone_depth', 'offset': offset, 'add_surface_depth': add_surface,
            'secondary_depth_range': secondary, 'surface_type': kind}
def patch(x, y, n='patches'): return {'type': 'minecraft:noise_threshold', 'noise': hell(n), 'min_threshold': x, 'max_threshold': y}
def above(y): return {'type': 'minecraft:y_above', 'anchor': {'absolute': y}, 'surface_depth_multiplier': 0, 'add_stone_depth': False}
STEEP = {'type': 'minecraft:steep'}
NOT = lambda c: {'type': 'minecraft:not', 'invert': c}
TOP, SOIL, DEEP = depth(), depth(0, True), depth(0, True, 24)
B = {k: v[0] for k, v in {**DOMAINS, **WILDS}.items()} | {'dunes': DUNES}
ASH, SLATE, GSAND, GROCK = m('demon_ash'), m('demon_slate'), m('gilded_sand'), m('gilded_rock')

# each domain's own ground; the rule 'hell_ground' (HellGround.java) lets it break up towards the borders
grounds = {
    'wilds': seq(
        when(SOIL, seq(when(patch(0.35, 9), block('minecraft:blackstone')), when(patch(-9, -0.55), block('minecraft:bone_block')), block(ASH))),
        block(SLATE)),
    'ridges': seq(
        when(patch(0.62, 9, 'crags'), block('minecraft:amethyst_block')),
        when(TOP, seq(when(NOT(STEEP), when(NOT(above(130)), block(ASH))))),
        when(patch(-0.15, 0.1), block('minecraft:smooth_basalt')), block(SLATE)),
    'dunes': seq(
        when(SOIL, seq(when(depth(0, True, 0, 'ceiling'), block(GROCK)), block(GSAND))), block(GROCK)),
    'jaune': seq(
        when(TOP, when(NOT(STEEP), when(patch(0.1, 9), seq(when(depth(0, False, 0, 'ceiling'), block(GROCK)), block(GSAND))))),
        block(GROCK)),
    'rouge': seq(
        when(SOIL, seq(when(depth(0, True, 0, 'ceiling'), block('minecraft:red_sandstone')),
                       when(patch(0.5, 9), block('minecraft:blackstone')), block('minecraft:red_sand'))),
        when(DEEP, block('minecraft:red_sandstone')), block('minecraft:netherrack')),
    'blanc': seq(
        when(TOP, seq(when(STEEP, block(SLATE)), when(patch(0.75, 9), block('minecraft:moss_block')), block('minecraft:grass_block', snowy='false'))),
        when(SOIL, block('minecraft:dirt')), block(SLATE)),
    'bleu': seq(
        when(TOP, when(NOT(STEEP), when(patch(0.2, 9), block(m('rain_shingle'))))),
        block(m('rainstone'))),
    'vert': seq(
        when(TOP, seq(when(patch(0.35, 9), block('minecraft:mud')), when(patch(-9, -0.5), block('minecraft:podzol', snowy='false')), block('minecraft:moss_block'))),
        when(SOIL, block('minecraft:mud')), block(SLATE)),
    'violet': seq(
        when(TOP, seq(when(NOT(above(38)), block(m('mire_moss'))), when(patch(0.4, 9), block(m('mire_moss'))), block(ASH))),
        when(patch(-0.18, 0.12), block(m('thornroot'), axis='y')), block(SLATE)),
}

# the tones between the wilds' ash and a domain's ground, from the wilds inwards
def tone(b): return seq(when(SOIL, block(b)), block(SLATE))
shades = {
    'jaune': [tone('minecraft:soul_soil'), tone('minecraft:coarse_dirt'), tone('minecraft:packed_mud')],
    'rouge': [tone('minecraft:soul_soil'), tone('minecraft:netherrack'), tone('minecraft:red_terracotta')],
    'blanc': [tone('minecraft:soul_soil'), tone('minecraft:coarse_dirt'), tone('minecraft:rooted_dirt')],
    'vert': [tone('minecraft:mud'), tone('minecraft:gray_terracotta'), tone('minecraft:green_terracotta')],
    'violet': [tone('minecraft:mud')],
    'bleu': [tone('minecraft:deepslate'), tone(m('rain_shingle'))],
}

surface = seq(
    when({'type': 'minecraft:not', 'invert': above(-55)},
         seq(when(depth(3), block(m('nihility'))), when({'type': 'minecraft:not', 'invert': above(-61)}, block('minecraft:bedrock')), block('minecraft:blackstone'))),
    when(biome(ABYSS), seq(
        when(patch(0.55, 9), block('minecraft:crying_obsidian')),
        when(patch(-0.05, 0.01), block('minecraft:obsidian')), block('minecraft:blackstone'))),
    {'type': m('hell_ground'), 'grounds': grounds, 'shades': shades},
)
# the fray keeps the edge of the biome as ragged as that of its ground
# Blanc's domain only shows under the false mountain that hides it, so this can't be the same all the way up
seen = {'type': m('hell_map'), 'shape': hell('shape'), 'value': 'seen'}
biome_edge = add(seen, mul(mul(0.35, lo(1.0, mul(5.0, seen))), flat(noise(hell('fray'), 1.0, 0.0))))
zero = 0.0
write(MOD, 'worldgen/noise_settings/hell', {
    'sea_level': -64, 'disable_mob_generation': False, 'aquifers_enabled': False, 'ore_veins_enabled': False,
    'legacy_random_source': False, 'default_block': {'Name': SLATE}, 'default_fluid': {'Name': 'minecraft:air'},
    'noise': {'min_y': -64, 'height': 320, 'size_horizontal': 1, 'size_vertical': 2},
    # the biome source reads the map of the domains: their number, wilds or domain, and which of the wilds' two landscapes
    'noise_router': {
        'barrier': zero, 'fluid_level_floodedness': zero, 'fluid_level_spread': zero, 'lava': zero,
        'temperature': mul(0.2, realm), 'vegetation': biome_edge, 'continents': zero, 'erosion': zero,
        'depth': grad(-2, 1.0, 14, 0.0), 'ridges': wild_ridges, 'initial_density_without_jaggedness': zero,
        'final_density': un('squeeze', mul(0.64, un('interpolated', un('blend_density', density)))),
        'vein_toggle': zero, 'vein_ridged': zero, 'vein_gap': zero},
    'spawn_target': [], 'surface_rule': surface})

# --- the dimension: Tensura's own id, so gates, summons and advancements keep working ------------------------------
ANY = [-2.0, 2.0]
def point(t, h, d, w=ANY): return {'temperature': t, 'humidity': h, 'continentalness': 0.0, 'erosion': 0.0, 'weirdness': w, 'depth': d, 'offset': 0.0}
biomes = [{'biome': B['wilds'], 'parameters': point(ANY, [-2.0, 0.32], 0.0, [-2.0, 0.25])},
          {'biome': B['ridges'], 'parameters': point(ANY, [-2.0, 0.32], 0.0, [0.25, 2.0])}]
for i, (name, d) in enumerate(DOMAINS.items()):
    reach = [0.32, 2.0]
    if name == 'jaune':
        biomes.append({'biome': DUNES, 'parameters': point(round(i * 0.2, 2), [0.32, 0.86], 0.0)})
        reach = [0.86, 2.0]
    biomes.append({'biome': d[0], 'parameters': point(round(i * 0.2, 2), reach, 0.0)})
biomes.append({'biome': ABYSS, 'parameters': point(ANY, ANY, 1.0)})
write('tensura', 'dimension/hell', {'type': m('hell'), 'generator': {
    'type': 'minecraft:noise', 'settings': m('hell'), 'biome_source': {'type': 'minecraft:multi_noise', 'biomes': biomes}}})
# Our own dimension type. The height is that of the terrain above. The sky stays at noon, and everything may spawn in its
# light, because the domains' skies carry the mood (HellLook); only close to a strong lamp do no monsters appear.
# Netherrack and magma burn on, as the lava lands should. Compasses and clocks have nothing to go by down here.
write(MOD, 'dimension_type/hell', {
    'min_y': -64, 'height': 320, 'logical_height': 320, 'coordinate_scale': 1.0,
    'effects': m('hell'), 'ambient_light': 0.2, 'has_skylight': True, 'has_ceiling': False, 'fixed_time': 6000,
    'natural': False, 'ultrawarm': False, 'infiniburn': '#minecraft:infiniburn_nether',
    'bed_works': False, 'respawn_anchor_works': True, 'piglin_safe': True, 'has_raids': False,
    'monster_spawn_light_level': 15, 'monster_spawn_block_light_limit': 11})

# --- features ---------------------------------------------------------------------------------------------------
def feature(name, type_, config, placement):
    write(MOD, 'worldgen/configured_feature/hell/' + name, {'type': type_, 'config': config})
    write(MOD, 'worldgen/placed_feature/hell/' + name, {'feature': hell(name), 'placement': placement})
def rare(n): return {'type': 'minecraft:rarity_filter', 'chance': n}
def count(n): return {'type': 'minecraft:count', 'count': n}
SQ, BIO = {'type': 'minecraft:in_square'}, {'type': 'minecraft:biome'}
GROUND = {'type': 'minecraft:heightmap', 'heightmap': 'OCEAN_FLOOR_WG'}
def layers(n): return {'type': 'minecraft:count_on_every_layer', 'count': n}
def st(b, **p): return {'Name': b, 'Properties': p} if p else {'Name': b}

def growth(shape, blocks, tip=None, height=(10, 20), width=(2, 4), lean=0.2):
    c = {'shape': shape, 'blocks': [st(*b) if isinstance(b, tuple) else b if isinstance(b, dict) else st(b) for b in blocks],
         'min_height': height[0], 'max_height': height[1], 'min_width': width[0], 'max_width': width[1], 'lean': lean}
    if tip: c['tip'] = st(tip) if isinstance(tip, str) else tip
    return c
AIR = {'type': 'minecraft:matching_blocks', 'blocks': 'minecraft:air'}
def on(*blocks): return {'type': 'minecraft:block_predicate_filter', 'predicate': {'type': 'minecraft:all_of', 'predicates': [
    AIR, {'type': 'minecraft:matching_blocks', 'offset': [0, -1, 0], 'blocks': list(blocks)}]}}
MEADOW = on('minecraft:grass_block', 'minecraft:moss_block')
G = m('hell_growth')
COLUMN = st(m('fluted_column'), axis='y')
feature('columns', G, growth('columns', [COLUMN], height=(7, 17), width=(1, 2), lean=0.45), [rare(3), SQ, GROUND, BIO])
feature('columns_dense', G, growth('columns', [COLUMN], height=(9, 24), width=(1, 2), lean=0.5), [rare(2), SQ, GROUND, BIO])
feature('rubble', G, growth('rubble', [COLUMN, m('palace_stone')], height=(100, 170), width=(1, 3)), [rare(2), SQ, BIO])
feature('crags', G, growth('spire', [GROCK], height=(14, 40), width=(3, 7), lean=0.35), [rare(4), SQ, GROUND, BIO])
feature('slate_spires', G, growth('spire', [SLATE, SLATE, 'minecraft:smooth_basalt'], 'minecraft:amethyst_block', (18, 58), (3, 7), 0.15), [rare(2), SQ, GROUND, BIO])
feature('crimson_spires', G, growth('spire', ['minecraft:blackstone', 'minecraft:obsidian', 'minecraft:magma_block'], 'minecraft:crying_obsidian', (12, 38), (2, 5), 0.3), [rare(5), SQ, GROUND, BIO])
feature('rain_spires', G, growth('spire', [m('rainstone')], None, (8, 40), (2, 5), 0.1), [rare(4), SQ, GROUND, BIO])
feature('still_water', m('hell_still_water'), {}, [])
feature('thorn_towers', G, growth('roots', [st(m('thornroot'), axis='y')], m('thorn'), (30, 80), (3, 6), 0.5), [count(1), SQ, GROUND, BIO])
feature('thorn_arches', G, growth('arch', [st(m('thornroot'), axis='y')], m('thorn'), (9, 22), (1, 3), 0.5), [count(2), SQ, GROUND, BIO])
feature('ribs', G, growth('ribs', [st('minecraft:bone_block', axis='y')], None, (6, 12), (1, 2), 0.3), [rare(14), SQ, GROUND, BIO])
feature('craters', G, growth('crater', ['minecraft:magma_block', 'minecraft:blackstone', ASH], None, (3, 7), (6, 13), 0), [rare(9), SQ, GROUND, BIO])
feature('rot_caps', G, growth('cap', [st(m('thornroot'), axis='y')], m('rot_cap'), (8, 26), (4, 9), 0.25), [count(2), SQ, GROUND, BIO])
feature('lotus', 'minecraft:flower', {'tries': 90, 'xz_spread': 8, 'y_spread': 3, 'feature': {
    'feature': {'type': 'minecraft:simple_block', 'config': {'to_place': {'type': 'minecraft:simple_state_provider', 'state': st(m('blood_lotus'))}}},
    'placement': [MEADOW]}},
    [count(2), SQ, GROUND, BIO])
feature('thorns', 'minecraft:random_patch', {'tries': 40, 'xz_spread': 7, 'y_spread': 3, 'feature': {
    'feature': {'type': 'minecraft:simple_block', 'config': {'to_place': {'type': 'minecraft:simple_state_provider', 'state': st(m('thorn'))}}},
    'placement': [{'type': 'minecraft:block_predicate_filter', 'predicate': {'type': 'minecraft:all_of', 'predicates': [
        {'type': 'minecraft:matching_blocks', 'blocks': 'minecraft:air'},
        {'type': 'minecraft:would_survive', 'state': st(m('thorn'))}]}}]}}, [count(1), SQ, GROUND, BIO])
feature('meadow_grass', 'minecraft:random_patch', {'tries': 48, 'xz_spread': 7, 'y_spread': 3, 'feature': {
    'feature': {'type': 'minecraft:simple_block', 'config': {'to_place': {'type': 'minecraft:simple_state_provider', 'state': st('minecraft:short_grass')}}},
    'placement': [MEADOW]}},
    [count(4), SQ, GROUND, BIO])
feature('meadow_bush', 'minecraft:block_column', {'direction': 'up', 'allowed_placement': {'type': 'minecraft:true'}, 'prioritize_tip': True,
    'layers': [{'height': 1, 'provider': {'type': 'minecraft:simple_state_provider', 'state': st('minecraft:azalea_leaves', persistent='true', distance='7', waterlogged='false')}},
               {'height': {'type': 'minecraft:uniform', 'min_inclusive': 0, 'max_inclusive': 1}, 'provider': {'type': 'minecraft:simple_state_provider', 'state': st('minecraft:azalea_leaves', persistent='true', distance='7', waterlogged='false')}}]},
    [rare(2), SQ, GROUND, BIO, MEADOW])
# a lake covers 16 blocks from its corner and asks for the biome a little beyond, which fails on the far side of a chunk
POOL = {'type': 'minecraft:random_offset', 'xz_spread': {'type': 'minecraft:uniform', 'min_inclusive': 0, 'max_inclusive': 9}, 'y_spread': 0}
feature('lava_pools', 'minecraft:lake', {'fluid': {'type': 'minecraft:simple_state_provider', 'state': st('minecraft:lava', level='0')},
    'barrier': {'type': 'minecraft:simple_state_provider', 'state': st('minecraft:blackstone')}}, [rare(3), POOL, {'type': 'minecraft:heightmap', 'heightmap': 'WORLD_SURFACE_WG'}, BIO])
feature('mirror_pools', 'minecraft:lake', {'fluid': {'type': 'minecraft:simple_state_provider', 'state': st('minecraft:water', level='0')},
    'barrier': {'type': 'minecraft:simple_state_provider', 'state': st(m('palace_stone'))}}, [rare(12), POOL, {'type': 'minecraft:heightmap', 'heightmap': 'WORLD_SURFACE_WG'}, BIO])
feature('veil', m('hell_veil'), {}, [])
targets = [{'target': {'predicate_type': 'minecraft:tag_match', 'tag': m('hell_rock')}, 'state': st('tensura:deepslate_magic_ore')}]
feature('magic_ore', 'minecraft:ore', {'size': 6, 'discard_chance_on_air_exposure': 0.0, 'targets': targets},
        [count(9), SQ, {'type': 'minecraft:height_range', 'height': {'type': 'minecraft:trapezoid', 'min_inclusive': {'absolute': -56}, 'max_inclusive': {'absolute': 100}}}, BIO])

# --- biomes -----------------------------------------------------------------------------------------------------
STEPS = ['raw', 'lakes', 'local', 'under_struct', 'surface_struct', 'strong', 'ores', 'under_deco', 'springs', 'vegetal', 'top']
# How much room a monster claims around itself. A new one only appears where the claims of those nearby, each divided by its
# distance, stay below the biome's crowd (Minecraft's spawn costs: budget = room x crowd).
ROOM = {'tensura:lesser_daemon': 3.0, 'tensura:greater_daemon': 7.5, 'tensura:arch_daemon': 13.0, 'tensura:hound_dog': 0.6, 'tensura:megalodon': 3.5,
        'minecraft:wither_skeleton': 1.5, 'minecraft:enderman': 1.2, 'minecraft:husk': 1.0, 'minecraft:magma_cube': 1.0,
        'minecraft:bogged': 1.2, 'minecraft:cave_spider': 1.0}
def monsters(crowd, **who):
    """who: monster = (weight, smallest group, largest group)"""
    ids = {next(i for i in ROOM if i.endswith(':' + n)): v for n, v in who.items()}
    return ([{'type': i, 'weight': w, 'minCount': a, 'maxCount': b} for i, (w, a, b) in ids.items()],
            {i: {'charge': ROOM[i], 'energy_budget': round(ROOM[i] * crowd, 3)} for i in ids})
def sounds(loop, extra, chance, mood, delay, music, wait):
    """loop, now and then an extra sound, a mood sound after a while in the dark, and music with pauses of wait ticks"""
    return {'ambient_sound': f'minecraft:ambient.{loop}.loop',
            'additions_sound': {'sound': 'minecraft:' + extra, 'tick_chance': chance},
            'mood_sound': {'sound': 'minecraft:' + mood, 'tick_delay': delay, 'block_search_extent': 7, 'offset': 2.5},
            'music': {'sound': 'minecraft:music.' + music, 'min_delay': wait[0], 'max_delay': wait[1], 'replace_current_music': False}}
def biome_file(id_, fog, water, climate, sound, mobs, feats, particle=None, grass=None, foliage=None, magicule=2500.0, own_entry=True):
    """water: colour and fog; climate: temperature and downfall"""
    mons, cost = mobs
    fx = {'fog_color': fog, 'sky_color': fog, 'water_color': water[0], 'water_fog_color': water[1], **sound}
    if grass is not None: fx['grass_color'] = grass
    if foliage is not None: fx['foliage_color'] = foliage
    if particle: fx['particle'] = {'options': particle[0] if isinstance(particle[0], dict) else {'type': particle[0]}, 'probability': particle[1]}
    out = [[] for _ in STEPS]
    for step, names in feats.items():
        out[STEPS.index(step)] = [n if ':' in n else hell(n) for n in names]
    out[STEPS.index('ores')].append(hell('magic_ore'))
    out[STEPS.index('top')].append(hell('veil'))
    b = {'has_precipitation': False, 'temperature': climate[0], 'downfall': climate[1], 'effects': fx,
         'carvers': {'air': ['minecraft:cave', 'minecraft:canyon']}, 'features': out, 'spawn_costs': cost,
         'spawners': {k: [] for k in ('ambient', 'axolotls', 'creature', 'misc', 'underground_water_creature', 'water_ambient', 'water_creature')} | {'monster': mons}}
    ns, name = id_.split(':')
    write(ns, 'worldgen/biome/' + name, b)
    if own_entry:
        write('tensura', 'biome_magicule/' + name, {'biome': id_, 'modifiers': [{'mode': 'ADD', 'value': magicule}], 'priority': 1,
                                              'regen_modifiers': [{'mode': 'ADD', 'value': 50.0}]})
def dust(c, s=1.0): return {'type': 'minecraft:dust', 'color': c, 'scale': s}

# Which daemons may appear depends on how close a seat is, see HellDaemons.java: lesser ones mostly in the wilds, greater
# ones from the border zones on, arch daemons only around a seat.
# The ids of the first four are Tensura's, so that its tags, quests and old worlds find them; what is in them is ours.
# the battlefield: packs of hounds among the ribs, and the fallen who still stand
biome_file(B['wilds'], 0x3a1c2c, (0x4a2b36, 0x1c0d14), (0.9, 0.05),
           sounds('soul_sand_valley', 'ambient.nether_wastes.additions', 0.006, 'ambient.cave', 5200, 'nether.basalt_deltas', (9000, 20000)),
           monsters(0.9, hound_dog=(30, 2, 3), lesser_daemon=(46, 1, 1), greater_daemon=(6, 1, 1), wither_skeleton=(8, 1, 2)),
           {'local': ['craters', 'ribs']}, ('minecraft:ash', 0.03), own_entry=False)
# slate and amethyst: the crystals ring, and bigger packs roam further apart
biome_file(B['ridges'], 0x241a4a, (0x5b48b0, 0x18103c), (0.5, 0.1),
           sounds('warped_forest', 'block.amethyst_block.resonate', 0.003, 'ambient.basalt_deltas.mood', 7000, 'overworld.dripstone_caves', (10000, 26000)),
           monsters(0.85, hound_dog=(24, 2, 4), lesser_daemon=(44, 1, 1), greater_daemon=(7, 1, 1), enderman=(6, 1, 1)),
           {'local': ['slate_spires']}, ('minecraft:ash', 0.012), own_entry=False)
# gilded dunes under a purple sky: a dream that is too quiet, with bones in the sand
biome_file(B['dunes'], 0x8a1482, (0xc86ad0, 0x4e0f55), (1.4, 0.0),
           sounds('nether_wastes', 'ambient.warped_forest.additions', 0.004, 'ambient.soul_sand_valley.mood', 6600, 'end', (14000, 30000)),
           monsters(0.85, megalodon=(50, 1, 1), lesser_daemon=(34, 1, 1), greater_daemon=(40, 1, 1), arch_daemon=(14, 1, 1), husk=(10, 1, 2)),
           {'local': ['columns', 'rubble', 'ribs']}, (dust([0.93, 0.62, 0.86], 0.8), 0.002), own_entry=False)
# red dunes between lava pools
biome_file(B['rouge'], 0x8a2410, (0x8c2f14, 0x3a0c04), (1.8, 0.0),
           sounds('crimson_forest', 'ambient.basalt_deltas.additions', 0.009, 'ambient.crimson_forest.mood', 5000, 'nether.crimson_forest', (8000, 21000)),
           monsters(0.85, megalodon=(44, 1, 1), lesser_daemon=(34, 1, 1), greater_daemon=(40, 1, 1), arch_daemon=(14, 1, 1), magma_cube=(9, 1, 2)),
           {'lakes': ['lava_pools'], 'local': ['crimson_spires']}, ('minecraft:crimson_spore', 0.01), own_entry=False)
biome_file(B['jaune'], 0x4a0c48, (0xb08a2e, 0x3c2a08), (1.2, 0.0),
           sounds('soul_sand_valley', 'ambient.soul_sand_valley.additions', 0.008, 'ambient.nether_wastes.mood', 5600, 'overworld.badlands', (11000, 24000)),
           monsters(0.85, hound_dog=(34, 1, 3), lesser_daemon=(34, 1, 1), greater_daemon=(40, 1, 1), arch_daemon=(14, 1, 1)),
           {'local': ['crags', 'columns_dense', 'rubble']})
biome_file(B['blanc'], 0x9c1220, (0x5a1020, 0x20040a), (0.7, 0.5),
           sounds('warped_forest', 'ambient.crimson_forest.additions', 0.003, 'ambient.warped_forest.mood', 8000, 'overworld.cherry_grove', (12000, 28000)),
           monsters(0.9, lesser_daemon=(34, 1, 1), greater_daemon=(40, 1, 1), arch_daemon=(14, 1, 1)),
           {'lakes': ['mirror_pools'], 'vegetal': ['lotus', 'meadow_grass', 'meadow_bush']}, ('minecraft:cherry_leaves', 0.0), 0x3f8f5a, 0x3b7d4c, 3000.0)
# dark blue stone and still pools in a rain that never ends (HellRain draws it; to the game it is no weather)
biome_file(B['bleu'], 0x1b2f55, (0x1f4a92, 0x0a1a3c), (0.6, 0.9),
           sounds('soul_sand_valley', 'block.pointed_dripstone.drip_water', 0.008, 'ambient.cave', 6200, 'overworld.lush_caves', (10000, 23000)),
           monsters(0.85, hound_dog=(20, 3, 4), lesser_daemon=(34, 1, 1), greater_daemon=(40, 1, 1), arch_daemon=(14, 1, 1)),
           {'lakes': ['still_water'], 'local': ['rain_spires']})
biome_file(B['vert'], 0x5b7a1e, (0x6d8a24, 0x232c08), (0.8, 0.9),
           sounds('crimson_forest', 'ambient.warped_forest.additions', 0.007, 'ambient.crimson_forest.mood', 5400, 'overworld.swamp', (9000, 22000)),
           monsters(0.85, hound_dog=(28, 2, 3), lesser_daemon=(34, 1, 1), greater_daemon=(40, 1, 1), arch_daemon=(14, 1, 1), bogged=(8, 1, 1)),
           {'local': ['rot_caps']}, ('minecraft:spore_blossom_air', 0.01), 0x7f9a2a, 0x7f9a2a)
biome_file(B['violet'], 0x0c4a46, (0x1c7a70, 0x052421), (0.7, 0.7),
           sounds('basalt_deltas', 'ambient.warped_forest.additions', 0.01, 'ambient.cave', 3600, 'nether.warped_forest', (9000, 19000)),
           monsters(0.85, lesser_daemon=(34, 1, 1), greater_daemon=(40, 1, 1), arch_daemon=(14, 1, 1), cave_spider=(6, 1, 2)),
           {'local': ['thorn_towers', 'thorn_arches'], 'vegetal': ['thorns']}, ('minecraft:warped_spore', 0.02), magicule=3500.0)
biome_file(ABYSS, 0x050208, (0x1a1030, 0x050208), (0.4, 0.0),
           sounds('basalt_deltas', 'ambient.basalt_deltas.additions', 0.005, 'ambient.basalt_deltas.mood', 3000, 'overworld.deep_dark', (6000, 16000)),
           monsters(0.9, lesser_daemon=(34, 1, 1), greater_daemon=(40, 1, 1), arch_daemon=(14, 1, 1)),
           {}, ('minecraft:ash', 0.05), magicule=6000.0)

ours = [d[0] for d in DOMAINS.values() if d[0].startswith(MOD)]
write('tensura', 'tags/worldgen/biome/is_hell', {'values': ours + [ABYSS]})
write('tensura', 'tags/worldgen/biome/is_hell_stone', {'values': ours + [ABYSS]})
# only the murk of the thorn depths and the smoke of the battlefield are thick; the rest of Hell gets its long views back
write('tensura', 'tags/worldgen/biome/is_foggy', {'values': [B['violet'], ABYSS], 'remove': [B['ridges']]})

# --- the lords' places --------------------------------------------------------------------------------------------
PLACES = {'white_palace': 'blanc', 'thorn_shrine': 'violet', 'broken_throne': 'jaune', 'crimson_keep': 'rouge', 'still_spire': 'bleu',
          'hollow_cap': 'vert', 'empty_seat': 'wilds'}
for kind, dom in PLACES.items():
    write(MOD, 'worldgen/structure/hell/' + kind, {'type': m('hell_place'), 'kind': kind, 'biomes': B[dom], 'step': 'surface_structures',
                                                    'spawn_overrides': {}, 'terrain_adaptation': 'none'})
    # one seat in the middle of each domain; the old battlefield's stones belong to nobody and lie about in the wilds
    where = {'type': m('hell_seat'), 'realm': dom} if dom in DOMAINS else {
        'type': 'minecraft:random_spread', 'spacing': 44, 'separation': 16, 'salt': 91100323}
    write(MOD, 'worldgen/structure_set/hell/' + kind, {'structures': [{'structure': hell(kind), 'weight': 1}], 'placement': where})
write(MOD, 'tags/worldgen/structure/hell_places', {'values': [hell(k) for k in PLACES]})
print('ok')
