"""The L Corp ruins' block states, models, item models, loot tables, tags, lang and worldgen files.

Usage: python tools/gen_lcorp_assets.py   (from the project folder)
"""
import collections
import json
import os

RES = 'src/main/resources'
A = RES + '/assets/projectminecraft'
D = RES + '/data/projectminecraft'
NS = 'projectminecraft'


def w(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf8') as f:
        json.dump(obj, f, indent=2)
        f.write('\n')


def model(name, obj):
    w(f'{A}/models/block/{name}.json', obj)


def state(name, obj):
    w(f'{A}/blockstates/{name}.json', obj)


def item(name, parent=None):
    w(f'{A}/models/item/{name}.json', {'parent': parent or f'{NS}:block/{name}'})


def loot_self(name):
    w(f'{D}/loot_table/blocks/{name}.json', {
        'type': 'minecraft:block',
        'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': f'{NS}:{name}'}],
                   'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})


ROT = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
# the block models face north by default; the facing blocks turn to face the way the state says
FACE_Y = {'north': 0, 'east': 90, 'south': 180, 'west': 270}

NAMES = collections.OrderedDict()
breakable = []

# ---------------------------------------------------------------- plain cubes
cubes = {
    'lc_wall': 'L Corp Wall Panel', 'lc_wall_cracked': 'Cracked L Corp Wall Panel', 'lc_wall_trim': 'L Corp Wall Trim',
    'lc_ceiling': 'L Corp Ceiling Grate', 'lc_floor': 'L Corp Floor Plate', 'lc_hazard': 'Hazard Stripes',
    'lc_monitor': 'L Corp Monitor', 'lc_lamp': 'Facility Lamp', 'lc_lamp_broken': 'Broken Facility Lamp',
    'lc_emergency_lamp': 'Emergency Lamp', 'lc_cell_wall': 'Containment Unit Panel',
    'lc_cell_wall_cracked': 'Cracked Containment Unit Panel', 'lc_cell_floor': 'Containment Unit Floor', 'lc_vent': 'Unit Vent',
}
for n, title in cubes.items():
    model(n, {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'{NS}:block/{n}'}})
    state(n, {'variants': {'': {'model': f'{NS}:block/{n}'}}})
    item(n)
    NAMES[n] = title
    breakable.append(n)

# translucent cubes
for n, title, sealed in [('lc_cylinder', 'Unit Cylinder', False), ('observation_window', 'Observation Window', True)]:
    model(n, {'parent': 'minecraft:block/cube_all', 'render_type': 'minecraft:translucent', 'textures': {'all': f'{NS}:block/{n}'}})
    state(n, {'variants': {'': {'model': f'{NS}:block/{n}'}}})
    item(n)
    NAMES[n] = title
    if not sealed:
        breakable.append(n)

# the tank (sealed)
for n, title in [('enkephalin_tank_base', 'Enkephalin Tank Base'), ('enkephalin_tank_cap', 'Enkephalin Tank Cap')]:
    model(n, {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'{NS}:block/{n}'}})
    state(n, {'variants': {'': {'model': f'{NS}:block/{n}'}}})
    item(n)
    NAMES[n] = title
# the glass: a shell (its faces between panes culled), and inside it the Enkephalin as a real volume: its sides, and its surface
# where it ends (always for a part-filled block; for a full one only if nothing fills the block above, the SURFACE property)
DIRS = ('north', 'south', 'east', 'west', 'up', 'down')
model('enkephalin_tank_glass', {'render_type': 'minecraft:translucent', 'textures': {'glass': f'{NS}:block/enkephalin_tank_glass', 'particle': f'{NS}:block/enkephalin_tank_glass'},
                                'elements': [{'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': {d: {'texture': '#glass', 'cullface': d} for d in DIRS}}]})
for f in range(1, 5):
    h = f * 4
    faces = {d: {'texture': '#liquid', 'uv': [0, 16 - h, 16, 16], 'cullface': d} for d in ('north', 'south', 'east', 'west')}
    faces['down'] = {'texture': '#liquid', 'cullface': 'down'}
    if f < 4:
        faces['up'] = {'texture': '#top'}
    model(f'enkephalin_liquid_{f}', {'render_type': 'minecraft:translucent',
                                     'textures': {'liquid': f'{NS}:block/enkephalin_liquid', 'top': f'{NS}:block/enkephalin_liquid_top', 'particle': f'{NS}:block/enkephalin_liquid'},
                                     'elements': [{'from': [0.02, 0, 0.02], 'to': [15.98, h - (0.02 if f == 4 else 0), 15.98], 'shade': False, 'faces': faces}]})
model('enkephalin_liquid_surface', {'render_type': 'minecraft:translucent', 'textures': {'top': f'{NS}:block/enkephalin_liquid_top', 'particle': f'{NS}:block/enkephalin_liquid_top'},
                                    'elements': [{'from': [0.02, 15.9, 0.02], 'to': [15.98, 15.9, 15.98], 'shade': False, 'faces': {'up': {'texture': '#top'}}}]})
for n in ('enkephalin_liquid', 'enkephalin_liquid_top'):
    w(f'{A}/textures/block/{n}.png.mcmeta', {'animation': {'frametime': 3, 'interpolate': True}})
w(f'{A}/particles/enkephalin_bubble.json', {'textures': [f'{NS}:enkephalin_bubble_{i}' for i in range(3)]})
w(f'{A}/models/item/enkephalin_tank_glass.json', {'parent': f'{NS}:block/enkephalin_liquid_4'})
# the glass, plus a brass post on each outer corner (no tank glass on either side of that corner): panes side by side join up
model('enkephalin_tank_post', {'render_type': 'minecraft:translucent', 'textures': {'post': f'{NS}:block/enkephalin_tank_post', 'particle': f'{NS}:block/enkephalin_tank_post'},
                               'elements': [{'from': [0, 0, 0], 'to': [1.5, 16, 1.5], 'faces': {
                                   d: {'uv': [0, 0, 1.5, 16] if d in ('north', 'south', 'east', 'west') else [0, 0, 1.5, 1.5], 'texture': '#post'}
                                   for d in ('north', 'south', 'east', 'west', 'up', 'down')}}]})
parts = [{'apply': {'model': f'{NS}:block/enkephalin_tank_glass'}}]
parts += [{'when': {'fill': str(f)}, 'apply': {'model': f'{NS}:block/enkephalin_liquid_{f}'}} for f in range(1, 5)]
parts.append({'when': {'fill': '4', 'surface': 'true'}, 'apply': {'model': f'{NS}:block/enkephalin_liquid_surface'}})
for (a, b), y in [(('north', 'west'), 0), (('north', 'east'), 90), (('south', 'east'), 180), (('south', 'west'), 270)]:
    apply = {'model': f'{NS}:block/enkephalin_tank_post'}
    if y:
        apply['y'] = y
    parts.append({'when': {a: 'false', b: 'false'}, 'apply': apply})
state('enkephalin_tank_glass', {'multipart': parts})
NAMES['enkephalin_tank_glass'] = 'Enkephalin Tank'

# ---------------------------------------------------------------- facing blocks: a front, sides, a top
for n, title in [('work_console', 'Work Console'), ('extraction_terminal', 'Extraction Terminal')]:
    model(n, {'parent': 'minecraft:block/orientable', 'textures': {
        'front': f'{NS}:block/{n}_front', 'side': f'{NS}:block/{n}_side', 'top': f'{NS}:block/{n}_top'}})
    state(n, {'variants': {f'facing={d}': {'model': f'{NS}:block/{n}', **({'y': y} if y else {})} for d, y in FACE_Y.items()}})
    item(n)
    NAMES[n] = title

# unit numbers: the digit on the front, the cell panel elsewhere
for dgt in range(10):
    model(f'lc_unit_number_{dgt}', {'parent': 'minecraft:block/orientable', 'textures': {
        'front': f'{NS}:block/lc_unit_number_{dgt}', 'side': f'{NS}:block/lc_cell_wall', 'top': f'{NS}:block/lc_cell_wall'}})
state('lc_unit_number', {'variants': {f'digit={dgt},facing={d}': {'model': f'{NS}:block/lc_unit_number_{dgt}', **({'y': y} if y else {})}
                                      for dgt in range(10) for d, y in FACE_Y.items()}})
item('lc_unit_number', f'{NS}:block/lc_unit_number_1')
NAMES['lc_unit_number'] = 'Unit Number'
breakable.append('lc_unit_number')

# the poster: paper on the front, wall panel behind
for p in range(6):
    model(f'lc_sephirot_poster_{p}', {'parent': 'minecraft:block/orientable', 'textures': {
        'front': f'{NS}:block/lc_sephirot_poster_{p}', 'side': f'{NS}:block/lc_wall', 'top': f'{NS}:block/lc_wall'}})
state('lc_sephirot_poster', {'variants': {f'facing={d},part={p}': {'model': f'{NS}:block/lc_sephirot_poster_{p}', **({'y': y} if y else {})}
                                          for p in range(6) for d, y in FACE_Y.items()}})
item('lc_sephirot_poster', f'{NS}:block/lc_sephirot_poster_2')
NAMES['lc_sephirot_poster'] = 'Sephirot Chart'
breakable.append('lc_sephirot_poster')

# ---------------------------------------------------------------- the containment door (vanilla door models)
door = 'containment_door'
for part in ['bottom_left', 'bottom_left_open', 'bottom_right', 'bottom_right_open', 'top_left', 'top_left_open', 'top_right', 'top_right_open']:
    model(f'{door}_{part}', {'parent': f'minecraft:block/door_{part}', 'render_type': 'minecraft:cutout',
                             'textures': {'bottom': f'{NS}:block/{door}_bottom', 'top': f'{NS}:block/{door}_top'}})
variants = {}
base_y = {'east': 0, 'south': 90, 'west': 180, 'north': 270}
for facing, y in base_y.items():
    for half in ['lower', 'upper']:
        for hinge in ['left', 'right']:
            for opened in ['false', 'true']:
                hp = 'bottom' if half == 'lower' else 'top'
                m = f'{NS}:block/{door}_{hp}_{hinge}' + ('_open' if opened == 'true' else '')
                yy = y
                if opened == 'true':
                    yy = (y + (90 if hinge == 'left' else 270)) % 360
                v = {'model': m}
                if yy:
                    v['y'] = yy
                variants[f'facing={facing},half={half},hinge={hinge},open={opened}'] = v
state(door, {'variants': variants})
w(f'{A}/models/item/{door}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{door}'}})
NAMES[door] = 'Containment Door'

# ---------------------------------------------------------------- Der Freischütz: the eggs, his gear and materials
model('freischutz_egg', {'textures': {'particle': f'{NS}:block/freischutz_egg_shadow'}})
w(f'{A}/models/item/freischutz_egg_item.json', {'parent': 'minecraft:builtin/entity', 'textures': {'particle': f'{NS}:block/freischutz_egg_shadow'},
                                               'display': {'gui': {'rotation': [20, 200, 0], 'translation': [0, -1.0, 0], 'scale': [0.85, 0.85, 0.85]},
                                                           'ground': {'translation': [0, 2, 0], 'scale': [0.4, 0.4, 0.4]},
                                                           'fixed': {'rotation': [0, 180, 0], 'scale': [0.6, 0.6, 0.6]},
                                                           'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.35, 0.35, 0.35]},
                                                           'firstperson_righthand': {'rotation': [0, 45, 0], 'scale': [0.4, 0.4, 0.4]},
                                                           'head': {'translation': [0, 14, 0]}}})
for n, title in [('freischutz_egg', 'Der Freischütz (Egg)'), ('freischutz_egg_display', 'Der Freischütz Egg (Display)')]:
    state(n, {'variants': {f'facing={f}': ({'model': f'{NS}:block/freischutz_egg', 'y': yy} if yy else {'model': f'{NS}:block/freischutz_egg'})
                           for f, yy in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}})
    item(n, f'{NS}:item/freischutz_egg_item')
    NAMES[n] = title
breakable.append('freischutz_egg_display')
for n, title in [('magic_bullet_suit', 'Magic Bullet Suit'), ('darkflame_pipe', 'Darkflame Pipe'), ('magic_bullet_shell', 'Magic Bullet Shell'),
                 ('dark_flame_ember', 'Dark Flame Ember')]:
    w(f'{A}/models/item/{n}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{n}'}})
    NAMES['item:' + n] = title
NAMES['entity:freischutz'] = 'Der Freischütz'

# ---------------------------------------------------------------- loot, tags, lang
for n in breakable:
    loot_self(n)
w(f'{RES}/data/minecraft/tags/block/mineable/pickaxe.json', {'replace': False, 'values': [f'{NS}:{n}' for n in breakable if n not in ('lc_sephirot_poster', 'freischutz_egg_display')]})

lang_p = f'{A}/lang/en_us.json'
lang = json.load(open(lang_p, encoding='utf8'), object_pairs_hook=collections.OrderedDict)
for n, title in NAMES.items():
    kind, _, key = n.rpartition(':')
    lang[f'{kind or "block"}.{NS}.{key}'] = title
open(lang_p, 'w', encoding='utf8').write(json.dumps(lang, indent=2, ensure_ascii=False) + '\n')

# ---------------------------------------------------------------- worldgen
w(f'{D}/worldgen/structure/lcorp_ruins.json', {
    'type': f'{NS}:lcorp_ruins',
    'biomes': f'#{NS}:has_structure/lcorp_ruins',
    'step': 'underground_structures',
    'spawn_overrides': {},
    'terrain_adaptation': 'none'})
w(f'{D}/worldgen/structure_set/lcorp_ruins.json', {
    'structures': [{'structure': f'{NS}:lcorp_ruins', 'weight': 1}],
    'placement': {'type': 'minecraft:random_spread', 'spacing': 40, 'separation': 16, 'salt': 1016913069}})
# land only (the check is at the ruin's floor, so the cave biomes under land count too)
w(f'{D}/tags/worldgen/biome/has_structure/lcorp_ruins.json', {'replace': False, 'values': [
    '#minecraft:is_forest', '#minecraft:is_taiga', '#minecraft:is_jungle', '#minecraft:is_savanna', '#minecraft:is_badlands',
    '#minecraft:is_hill', '#minecraft:is_mountain', 'minecraft:plains', 'minecraft:sunflower_plains', 'minecraft:desert',
    'minecraft:swamp', 'minecraft:snowy_plains', 'minecraft:ice_spikes', 'minecraft:mushroom_fields',
    'minecraft:lush_caves', 'minecraft:dripstone_caves']})
# the records room's chests: what the staff left behind
w(f'{D}/loot_table/chests/lcorp_records.json', {
    'type': 'minecraft:chest',
    'pools': [
        {'rolls': {'type': 'minecraft:uniform', 'min': 3, 'max': 6}, 'entries': [
            {'type': 'minecraft:item', 'name': 'minecraft:paper', 'weight': 20, 'functions': [{'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': 2, 'max': 8}}]},
            {'type': 'minecraft:item', 'name': 'minecraft:book', 'weight': 12, 'functions': [{'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': 1, 'max': 3}}]},
            {'type': 'minecraft:item', 'name': 'minecraft:iron_ingot', 'weight': 10, 'functions': [{'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': 1, 'max': 5}}]},
            {'type': 'minecraft:item', 'name': 'minecraft:copper_ingot', 'weight': 10, 'functions': [{'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': 2, 'max': 7}}]},
            {'type': 'minecraft:item', 'name': 'minecraft:redstone', 'weight': 8, 'functions': [{'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': 2, 'max': 9}}]},
            {'type': 'minecraft:item', 'name': 'minecraft:glass_bottle', 'weight': 6},
            {'type': 'minecraft:item', 'name': 'minecraft:emerald', 'weight': 4, 'functions': [{'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': 1, 'max': 3}}]},
            {'type': 'minecraft:item', 'name': 'minecraft:enchanted_book', 'weight': 2, 'functions': [{'function': 'minecraft:enchant_randomly'}]}]}]})
print('ok', len(NAMES), 'blocks')
