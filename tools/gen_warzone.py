"""The Smoke War Front's assets: block textures (2x, 32 px), block states, models, item models, loot tables, lang, the
worldgen files, the sky textures (the ruined skyline, the horizon glow) and the ambience sounds (far-off artillery and
gunfire, synthesized). Drawn after the game's Smoke War battle map (see _ref/freischutz/SMOKE_WAR.md): olive-brown mud
cracked into red-brown slabs, puddles mirroring a blood-red sky, sandbag trenches, concertina wire, shelled towers.

Usage: python tools/gen_warzone.py   (from the project folder)
"""
import collections
import json
import math
import os

import numpy as np
from PIL import Image

RES = 'src/main/resources'
A = RES + '/assets/projectminecraft'
D = RES + '/data/projectminecraft'
NS = 'projectminecraft'
T = A + '/textures/block'
rng = np.random.default_rng(901042)


def w(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf8') as f:
        json.dump(obj, f, indent=2)
        f.write('\n')


def hexc(s):
    s = s.lstrip('#')
    return np.array([int(s[i:i + 2], 16) for i in (0, 2, 4)], np.float32)


def save(name, arr, alpha=None, folder=T):
    os.makedirs(folder, exist_ok=True)
    a = np.clip(arr, 0, 255).astype(np.uint8)
    if alpha is None:
        Image.fromarray(a, 'RGB').save(f'{folder}/{name}.png')
    else:
        Image.fromarray(np.dstack([a, np.clip(alpha, 0, 255).astype(np.uint8)]), 'RGBA').save(f'{folder}/{name}.png')


def blobs(n, size, cell=2, smooth=2):
    """Tileable clumpy noise 0..1 on a grid of `cell` px."""
    g = rng.random((size // cell, size // cell))
    for _ in range(smooth):
        g = (g + np.roll(g, 1, 0) + np.roll(g, -1, 0) + np.roll(g, 1, 1) + np.roll(g, -1, 1)) / 5
    g = (g - g.min()) / (g.max() - g.min())
    return g.repeat(cell, 0).repeat(cell, 1)


def pal(field, colors):
    idx = np.clip((field * len(colors)).astype(int), 0, len(colors) - 1)
    return np.stack(colors)[idx].astype(np.float32)


S = 32
C = {k: hexc(v) for k, v in dict(
    mud0='2a2214', mud1='382d1a', mud2='4a3c22', mud3='5a4a2b', mud4='6b5934', sick='5f5b2c', sick2='706a33',
    slab0='3a1914', slab1='552620', slab2='6c3128', slab3='823c30', crack='1a0d0a',
    bl0='2e0808', bl1='4a0f0e', bl2='6a1816', bl3='8f2a24', shine='c24a3a',
    ash0='141210', ash1='211d19', ash2='2f2a24', ash3='3f3830', ember='5a2a1a',
    sb0='5c5034', sb1='76683f', sb2='8f804f', sb3='a6955e', seam='3a321f',
    cn0='4a4744', cn1='5e5a56', cn2='726d68', cn3='87817a', soot='1e1c1a',
    red='9a1c1c', red2='c22a26',
    wire0='3a3a3c', wire1='6a6a6e', wire2='9a9aa0', rust='6a3a22',
    flag0='5a0c0c', flag1='8a1414', flag2='b52020', flagk='1a0a0a',
    gb0='2e3a1e', gb1='3f4f28', gb2='566a36', gbg='b0a050',
    hel0='2f3322', hel1='434831', hel2='5a6043',
    wo0='3b2414', wo1='553520', wo2='6e4629', me0='1e1f22', me1='2f3236', me2='474b50',
    uni0='2c3a46', uni1='384855', uni2='455664', skin='5a4038', gore='4a0e0c',
).items()}


# ---------------------------------------------------------------- the plain
def mud():
    f = blobs(1, S, 2, 2)
    arr = pal(f, [C['mud0'], C['mud1'], C['mud2'], C['mud2'], C['mud3'], C['mud4']])
    g = blobs(1, S, 4, 1)
    arr[g > 0.82] = C['sick']
    arr[g > 0.92] = C['sick2']
    # wet streaks
    for _ in range(5):
        y, x0, ln = rng.integers(0, S), rng.integers(0, S), rng.integers(4, 12)
        for i in range(ln):
            arr[y, (x0 + i) % S] = C['mud0']
    return arr


def mud_cracked():
    f = blobs(1, S, 2, 2)
    arr = pal(f, [C['slab0'], C['slab1'], C['slab2'], C['slab2'], C['slab3']])
    # dark crack lines in a rough polygon pattern (tileable: wrap)
    pts = [(rng.integers(0, S), rng.integers(0, S)) for _ in range(6)]
    yy, xx = np.mgrid[0:S, 0:S]
    d = []
    for (py, px) in pts:
        dy = np.minimum(np.abs(yy - py), S - np.abs(yy - py))
        dx = np.minimum(np.abs(xx - px), S - np.abs(xx - px))
        d.append(np.sqrt(dy * dy + dx * dx))
    d = np.sort(np.stack(d), 0)
    edge = (d[1] - d[0]) < 1.4
    arr[edge] = C['crack']
    # mud seeping up through the cracks
    near = ((d[1] - d[0]) < 2.6) & ~edge
    arr[near] = arr[near] * 0.75 + C['mud1'] * 0.25
    return arr


def mud_blood():
    f = blobs(1, S, 2, 2)
    arr = pal(f, [C['bl0'], C['bl1'], C['bl1'], C['bl2'], C['bl3']])
    g = blobs(1, S, 2, 1)
    arr[g > 0.88] = C['shine']  # the red sky in it
    return arr


def scorched():
    f = blobs(1, S, 2, 2)
    arr = pal(f, [C['ash0'], C['ash1'], C['ash2'], C['ash2'], C['ash3']])
    fl = rng.random((S, S))
    arr[fl > 0.985] = C['ember']
    arr[fl < 0.02] = C['ash3'] * 1.3
    return arr


# ---------------------------------------------------------------- trenches and wire
def sandbag(top=False):
    arr = np.tile(C['sb1'], (S, S, 1)).astype(np.float32)
    if top:
        f = blobs(1, S, 2, 2)
        arr = pal(f, [C['sb0'], C['sb1'], C['sb2'], C['sb2'], C['sb3']])
        for y in range(0, S, 8):
            arr[y] = C['seam']
        return arr
    for row in range(4):  # four courses of bags, staggered
        y0 = row * 8
        off = 0 if row % 2 == 0 else 8
        for b in range(-1, 3):
            x0 = b * 16 + off
            for y in range(8):
                for x in range(16):
                    xx = (x0 + x) % S
                    # a rounded bag: lighter on top, dark seam round it, a tie mark
                    edge = y == 0 or y == 7 or x == 0 or x == 15
                    t = 1 - abs(y - 3) / 4.0
                    col = C['sb1'] * (0.85 + 0.25 * t)
                    if y <= 1:
                        col = C['sb3']
                    if edge:
                        col = C['seam']
                    if x in (4, 11) and 2 <= y <= 5 and not edge:
                        col = C['sb0']
                    arr[y0 + y, xx] = col
    arr += rng.normal(0, 4, (S, S))[..., None]
    return arr


def razor_wire():
    arr = np.zeros((S, S, 3), np.float32)
    a = np.zeros((S, S), np.float32)
    # overlapping loops of wire seen side on, with barbs
    for k, (cx, r) in enumerate(((8, 7.5), (20, 8.5), (30, 7.0), (-2, 7.0))):
        cy = 16 + (k % 2) * 2
        for t in np.linspace(0, 2 * math.pi, 220):
            x, y = int(round(cx + math.cos(t) * r)), int(round(cy + math.sin(t) * r * 0.9))
            if 0 <= x < S and 0 <= y < S:
                arr[y, x] = C['wire1'] if math.sin(t) < 0 else C['wire0']
                a[y, x] = 255
        for t in np.linspace(0, 2 * math.pi, 9)[:-1]:  # barbs
            x, y = int(round(cx + math.cos(t) * r)), int(round(cy + math.sin(t) * r * 0.9))
            for dx, dy in ((1, -1), (-1, 1)):
                if 0 <= x + dx < S and 0 <= y + dy < S:
                    arr[y + dy, x + dx] = C['wire2']
                    a[y + dy, x + dx] = 255
    rust = (rng.random((S, S)) > 0.8) & (a > 0)
    arr[rust] = C['rust']
    return arr, a


# ---------------------------------------------------------------- the towers
def concrete(kind='plain'):
    f = blobs(1, S, 2, 2)
    arr = pal(f, [C['cn0'], C['cn1'], C['cn2'], C['cn2'], C['cn3']])
    for y in (0, 16):  # panel joints
        arr[y] = C['cn0'] * 0.8
    if kind in ('cracked', 'target', 'burnt'):
        x, y = rng.integers(4, 28), 0
        while y < S:
            arr[y, x % S] = C['soot']
            y += 1
            x += rng.integers(-1, 2)
        # shell pocks
        for _ in range(4 if kind == 'cracked' else 2):
            cy, cx = rng.integers(3, 29), rng.integers(3, 29)
            arr[cy - 1:cy + 2, cx - 1:cx + 2] = C['cn0'] * 0.6
            arr[cy, cx] = C['soot']
    if kind == 'burnt':
        soot = np.linspace(1.0, 0.25, S)[::-1][:, None, None]
        arr = arr * (0.35 + 0.65 * (1 - soot)) + C['soot'] * soot * 0.4
    return arr


def target():
    arr = concrete('target')
    yy, xx = np.mgrid[0:S, 0:S]
    r = np.sqrt((yy - 15.5) ** 2 + (xx - 15.5) ** 2)
    paint = ((r > 11) & (r < 14)) | ((r > 5.5) & (r < 8)) | (r < 2.6)
    drip = np.zeros((S, S), bool)
    for x in (9, 14, 20, 24):  # paint runs
        drip[16 + int(abs(x - 15.5) * 0.4):16 + 8 + (x % 5), x] = True
    paint |= drip & (r > 4)
    # worn paint: holes in it
    paint &= rng.random((S, S)) > 0.12
    arr[paint] = np.where(rng.random((S, S, 1)) > 0.5, C['red'], C['red2'])[paint]
    return arr


# ---------------------------------------------------------------- the field's props
def flag(base, dark, light, emblem=None):
    """Torn cloth, 32x32, cut out: ragged fly edge and holes; a stripe, or an emblem."""
    arr = np.tile(base, (S, S, 1)).astype(np.float32)
    a = np.full((S, S), 255.0)
    f = blobs(1, S, 2, 1)
    arr[f > 0.7] = light
    arr[f < 0.25] = dark
    if emblem is None:
        arr[13:19] = C['flagk']  # a black stripe
    else:
        yy, xx = np.mgrid[0:S, 0:S]
        # a beetle sigil: oval body, a line down it, legs
        body = ((xx - 14) / 5.0) ** 2 + ((yy - 15) / 7.0) ** 2 < 1
        arr[body] = emblem
        arr[8:23, 14] = base
        for y in (11, 15, 19):
            arr[y, 7:10] = emblem
            arr[y, 19:22] = emblem
    # ragged fly edge (right) and bottom, holes
    for y in range(S):
        cut = int(rng.integers(0, 7) + (y % 5 == 0) * 4)
        a[y, S - cut:] = 0
    for x in range(S):
        a[S - int(rng.integers(0, 4)):, x] = 0
    for _ in range(4):
        cy, cx = rng.integers(4, 26), rng.integers(4, 24)
        a[cy:cy + 2, cx:cx + int(rng.integers(1, 3))] = 0
    return arr, a


def flat(c0, c1, c2):
    f = blobs(1, 16, 2, 1)
    return pal(f, [c0, c1, c1, c2])


def uniform_tex():
    f = blobs(1, S, 2, 2)
    arr = pal(f, [C['uni0'], C['uni1'], C['uni1'], C['uni2']])
    g = blobs(1, S, 4, 1)
    arr[g > 0.86] = C['gore']
    return arr


def make_textures():
    save('war_mud', mud())
    save('war_mud_cracked', mud_cracked())
    save('war_mud_blood', mud_blood())
    save('war_scorched_earth', scorched())
    save('war_sandbag', sandbag())
    save('war_sandbag_top', sandbag(top=True))
    wa, wal = razor_wire()
    save('war_razor_wire', wa, wal)
    save('war_concrete', concrete())
    save('war_concrete_cracked', concrete('cracked'))
    save('war_concrete_burnt', concrete('burnt'))
    save('war_target_concrete', target())
    fa, fal = flag(C['flag1'], C['flag0'], C['flag2'])
    save('war_flag_cloth', fa, fal)
    ga, gal = flag(C['gb1'], C['gb0'], C['gb2'], emblem=C['gbg'])
    save('war_gcorp_banner_cloth', ga, gal)
    save('war_pole', flat(C['wo0'], C['wo1'], C['wo2']))
    save('war_helmet', flat(C['hel0'], C['hel1'], C['hel2']))
    save('war_rifle_wood', flat(C['wo0'], C['wo1'], C['wo2']))
    save('war_rifle_metal', flat(C['me0'], C['me1'], C['me2']))
    save('war_body', uniform_tex())
    save('war_wreckage', flat(C['me0'], C['rust'], C['me2']))


# ---------------------------------------------------------------- models
def el(frm, to, tex, rot=None, faces='nsewud', uv=None):
    e = {'from': frm, 'to': to, 'faces': {}}
    names = {'n': 'north', 's': 'south', 'e': 'east', 'w': 'west', 'u': 'up', 'd': 'down'}
    dx, dy, dz = (abs(to[i] - frm[i]) for i in range(3))
    size = {'n': (dx, dy), 's': (dx, dy), 'e': (dz, dy), 'w': (dz, dy), 'u': (dx, dz), 'd': (dx, dz)}
    for k in faces:
        f = {'texture': tex}
        # always an explicit uv inside the texture: parts reaching past the block (the two-block soldier) would
        # otherwise read their neighbours in the atlas
        fw, fh = size[k]
        f['uv'] = uv or [0, 0, min(16, max(0.5, fw)), min(16, max(0.5, fh))]
        e['faces'][names[k]] = f
    if rot:
        e['rotation'] = {'origin': rot[0], 'axis': rot[1], 'angle': rot[2]}
    return e


def model(name, obj):
    w(f'{A}/models/block/{name}.json', obj)


def state_simple(name, mdl=None):
    w(f'{A}/blockstates/{name}.json', {'variants': {'': {'model': mdl or f'{NS}:block/{name}'}}})


def state_facing(name, mdl=None):
    m = mdl or f'{NS}:block/{name}'
    w(f'{A}/blockstates/{name}.json', {'variants': {
        'facing=north': {'model': m}, 'facing=east': {'model': m, 'y': 90},
        'facing=south': {'model': m, 'y': 180}, 'facing=west': {'model': m, 'y': 270}}})


def item(name, parent=None):
    w(f'{A}/models/item/{name}.json', {'parent': parent or f'{NS}:block/{name}'})


def make_models():
    for n in ('war_mud', 'war_mud_cracked', 'war_mud_blood', 'war_scorched_earth', 'war_concrete', 'war_concrete_cracked', 'war_concrete_burnt'):
        model(n, {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'{NS}:block/{n}'}})
        state_simple(n)
        item(n)
    model('war_sandbag', {'parent': 'minecraft:block/cube_bottom_top', 'textures': {
        'side': f'{NS}:block/war_sandbag', 'top': f'{NS}:block/war_sandbag_top', 'bottom': f'{NS}:block/war_sandbag_top'}})
    state_simple('war_sandbag')
    item('war_sandbag')
    for half, par in (('bottom', 'slab'), ('top', 'slab_top')):
        model(f'war_sandbag_slab{"_top" if half == "top" else ""}', {'parent': f'minecraft:block/{par}', 'textures': {
            'side': f'{NS}:block/war_sandbag', 'top': f'{NS}:block/war_sandbag_top', 'bottom': f'{NS}:block/war_sandbag_top'}})
    w(f'{A}/blockstates/war_sandbag_slab.json', {'variants': {
        'type=bottom': {'model': f'{NS}:block/war_sandbag_slab'}, 'type=top': {'model': f'{NS}:block/war_sandbag_slab_top'},
        'type=double': {'model': f'{NS}:block/war_sandbag'}}})
    item('war_sandbag_slab')
    model('war_razor_wire', {'parent': 'minecraft:block/cross', 'render_type': 'minecraft:cutout',
                             'textures': {'cross': f'{NS}:block/war_razor_wire', 'particle': f'{NS}:block/war_razor_wire'}})
    state_simple('war_razor_wire')
    w(f'{A}/models/item/war_razor_wire.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:block/war_razor_wire'}})
    model('war_target_concrete', {'parent': 'minecraft:block/orientable', 'textures': {
        'front': f'{NS}:block/war_target_concrete', 'side': f'{NS}:block/war_concrete', 'top': f'{NS}:block/war_concrete'}})
    state_facing('war_target_concrete')
    item('war_target_concrete')

    # a torn flag: a pole two blocks tall leaning a little, the cloth hanging off its top (the field's flag)
    for name, cloth in (('war_flag', 'war_flag_cloth'), ('war_gcorp_banner', 'war_gcorp_banner_cloth')):
        model(name, {'render_type': 'minecraft:cutout', 'textures': {'pole': f'{NS}:block/war_pole', 'cloth': f'{NS}:block/{cloth}',
                                                                  'particle': f'{NS}:block/{cloth}'},
                     'elements': [
                         el([7.25, 0, 7.25], [8.75, 31.5, 8.75], '#pole', rot=([8, 0, 8], 'z', 22.5)),
                         el([8.5, 17, 7.9], [22.5, 31, 8.1], '#cloth', rot=([8, 0, 8], 'z', 22.5), faces='ns', uv=[0, 0, 16, 16]),
                     ]})
        state_facing(name)
        item(name)
    # a helmet left on the ground, tipped a little
    model('war_helmet', {'textures': {'h': f'{NS}:block/war_helmet', 'particle': f'{NS}:block/war_helmet'}, 'elements': [
        el([4, 0, 4], [12, 1, 12], '#h', rot=([8, 0, 8], 'x', 22.5)),
        el([5, 1, 5], [11, 4, 11], '#h', rot=([8, 0, 8], 'x', 22.5)),
        el([6, 4, 6], [10, 4.75, 10], '#h', rot=([8, 0, 8], 'x', 22.5)),
    ]})
    state_facing('war_helmet')
    item('war_helmet')
    # a rifle driven muzzle-down into the mud, leaning
    model('war_rifle_stake', {'textures': {'wood': f'{NS}:block/war_rifle_wood', 'metal': f'{NS}:block/war_rifle_metal',
                                           'particle': f'{NS}:block/war_rifle_wood'}, 'elements': [
        el([7.5, -2, 7.5], [8.5, 9, 8.5], '#metal', rot=([8, 0, 8], 'x', 22.5)),
        el([7.25, 9, 7.25], [8.75, 16, 8.75], '#wood', rot=([8, 0, 8], 'x', 22.5)),
        el([7, 16, 6.5], [9, 21, 9.5], '#wood', rot=([8, 0, 8], 'x', 22.5)),
        el([7.4, 10, 8.6], [8.6, 11, 10], '#metal', rot=([8, 0, 8], 'x', 22.5)),
    ]})
    state_facing('war_rifle_stake')
    item('war_rifle_stake')
    # one of the dead: an Old G Corp. soldier, two blocks long, drawn by FallenSoldierRenderer (the mesh and skins come
    # from tools/gen_gcorp.py); the block model only gives the breaking particles
    model('war_body', {'textures': {'particle': f'{NS}:block/war_body'}})
    state_simple('war_body')
    w(f'{A}/models/item/war_body.json', {'parent': 'minecraft:builtin/entity', 'textures': {'particle': f'{NS}:block/war_body'},
        'display': {
            'gui': {'rotation': [30, 225, 0], 'translation': [0, 0, 0], 'scale': [0.625, 0.625, 0.625]},
            'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [0.25, 0.25, 0.25]},
            'fixed': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [0.5, 0.5, 0.5]},
            'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.375, 0.375, 0.375]},
            'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 0, 0], 'scale': [0.4, 0.4, 0.4]},
            'firstperson_lefthand': {'rotation': [0, 225, 0], 'translation': [0, 0, 0], 'scale': [0.4, 0.4, 0.4]}}})
    # twisted wreckage: bent beams and a sheet of plate
    model('war_wreckage', {'textures': {'m': f'{NS}:block/war_wreckage', 'particle': f'{NS}:block/war_wreckage'}, 'elements': [
        el([1, 0, 6], [15, 2, 9], '#m', rot=([8, 0, 8], 'y', 22.5)),
        el([3, 1, 3], [5, 10, 5], '#m', rot=([4, 0, 4], 'z', -22.5)),
        el([9, 0, 2], [15, 6, 3], '#m', rot=([12, 0, 2], 'x', -22.5)),
        el([6, 2, 10], [16, 3.5, 12], '#m', rot=([8, 2, 11], 'z', 22.5)),
    ]})
    state_facing('war_wreckage')
    item('war_wreckage')


# ---------------------------------------------------------------- loot, tags, lang, worldgen
def loot_self(name, slab=False):
    entry = {'type': 'minecraft:item', 'name': f'{NS}:{name}'}
    if slab:
        entry['functions'] = [{'function': 'minecraft:set_count', 'count': 2, 'add': False, 'conditions': [
            {'condition': 'minecraft:block_state_property', 'block': f'{NS}:{name}', 'properties': {'type': 'double'}}]}]
    w(f'{D}/loot_table/blocks/{name}.json', {'type': 'minecraft:block', 'pools': [
        {'rolls': 1, 'entries': [entry], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})


NAMES = collections.OrderedDict([
    ('war_mud', 'War Mud'), ('war_mud_cracked', 'Cracked War Mud'), ('war_mud_blood', 'Bloodied Mud'),
    ('war_scorched_earth', 'Scorched Earth'), ('war_sandbag', 'Sandbags'), ('war_sandbag_slab', 'Sandbag Slab'),
    ('war_razor_wire', 'Concertina Wire'), ('war_concrete', 'Shelled Concrete'), ('war_concrete_cracked', 'Cracked Shelled Concrete'),
    ('war_concrete_burnt', 'Burnt Shelled Concrete'), ('war_target_concrete', 'Target-Painted Concrete'), ('war_flag', 'Torn Faction Flag'),
    ('war_gcorp_banner', 'Torn G Corp. Banner'), ('war_helmet', 'Fallen Helmet'), ('war_rifle_stake', 'Rifle in the Mud'),
    ('war_body', 'Fallen G Corp. Soldier'), ('war_wreckage', 'Twisted Wreckage'),
])


def merge_tag(path, values):
    """Add to a shared tag (other generators write to it too) without dropping what's there."""
    cur = json.load(open(path))['values'] if os.path.exists(path) else []
    w(path, {'replace': False, 'values': cur + [v for v in values if v not in cur]})


def make_data():
    for n in NAMES:
        loot_self(n, slab=n.endswith('_slab'))
    merge_tag(f'{RES}/data/minecraft/tags/block/mineable/shovel.json',
      [f'{NS}:{n}' for n in ('war_mud', 'war_mud_cracked', 'war_mud_blood', 'war_scorched_earth', 'war_sandbag', 'war_sandbag_slab')])
    merge_tag(f'{RES}/data/minecraft/tags/block/mineable/pickaxe.json',
      [f'{NS}:{n}' for n in ('war_concrete', 'war_concrete_cracked', 'war_concrete_burnt', 'war_target_concrete', 'war_razor_wire', 'war_wreckage')])
    lang_p = f'{A}/lang/en_us.json'
    lang = json.load(open(lang_p, encoding='utf8'), object_pairs_hook=collections.OrderedDict)
    for n, title in NAMES.items():
        lang[f'block.{NS}.{n}'] = title
    lang[f'subtitles.{NS}.ambient.artillery'] = 'Distant artillery'
    lang[f'subtitles.{NS}.ambient.gunfire'] = 'Distant gunfire'
    lang[f'structure.{NS}.smoke_war_front'] = 'Smoke War Front'
    with open(lang_p, 'w', encoding='utf8') as f:
        json.dump(lang, f, indent=2, ensure_ascii=False)
        f.write('\n')
    w(f'{D}/worldgen/structure/smoke_war_front.json', {
        'type': f'{NS}:smoke_war_front', 'biomes': f'#{NS}:has_structure/smoke_war_front', 'step': 'surface_structures',
        'spawn_overrides': {}, 'terrain_adaptation': 'none'})
    w(f'{D}/worldgen/structure_set/smoke_war_front.json', {
        'structures': [{'structure': f'{NS}:smoke_war_front', 'weight': 1}],
        'placement': {'type': 'minecraft:random_spread', 'spacing': 56, 'separation': 24, 'salt': 863001222}})
    w(f'{D}/tags/worldgen/biome/has_structure/smoke_war_front.json', {'replace': False, 'values': [
        'minecraft:plains', 'minecraft:sunflower_plains', 'minecraft:savanna', 'minecraft:desert', 'minecraft:badlands',
        'minecraft:snowy_plains', 'minecraft:meadow']})


# ---------------------------------------------------------------- the sky
def make_sky():
    env = A + '/textures/environment'
    os.makedirs(env, exist_ok=True)
    # the ruined skyline: a wall of shelled towers, 1024x128, tiling round the horizon. Black against the sky, a red rim
    # where the fire lights them from below, a few windows still burning, broken tops
    W, H = 1024, 128
    a = np.zeros((H, W), np.float32)
    col = np.zeros((H, W, 3), np.float32)
    x = 0
    while x < W:
        bw = int(rng.integers(18, 56))
        bh = int(rng.integers(30, 112))
        top = H - bh
        # broken top: a jagged line
        for i in range(bw):
            if x + i >= W:
                break
            jag = int(abs(math.sin(i * 0.9 + x)) * rng.integers(0, 9)) if rng.random() < 0.5 else 0
            t = top + jag
            a[t:, x + i] = 255
            col[t:, x + i] = (14, 6, 6)
        # windows: dark grid, a few lit red-orange
        for wy in range(top + 6, H - 8, 7):
            for wx in range(x + 3, min(x + bw - 3, W - 2), 5):
                if rng.random() < 0.08:
                    col[wy:wy + 3, wx:wx + 2] = (200, 60, 30)
                elif rng.random() < 0.5:
                    col[wy:wy + 3, wx:wx + 2] = (30, 12, 10)
        # some have their middle blown out: a gap
        if rng.random() < 0.25 and bw > 26:
            gy = top + int(bh * rng.uniform(0.2, 0.5))
            gx = x + int(bw * rng.uniform(0.2, 0.5))
            a[gy:gy + int(rng.integers(6, 16)), gx:gx + int(rng.integers(6, 12))] = 0
        x += bw + int(rng.integers(-6, 6))
    # the red rim of firelight rising from below
    glow = np.linspace(0, 1, H)[:, None] ** 3
    col = col + np.array([150, 30, 18])[None, None, :] * glow[..., None] * (a[..., None] / 255)
    Image.fromarray(np.dstack([np.clip(col, 0, 255).astype(np.uint8), a.astype(np.uint8)]), 'RGBA').save(f'{env}/warzone_skyline.png')
    # a second, farther row: paler, lower, hazier
    a2 = np.zeros((64, W), np.float32)
    x = 0
    while x < W:
        bw, bh = int(rng.integers(12, 40)), int(rng.integers(14, 58))
        a2[64 - bh:, x:x + bw] = 200
        x += bw + int(rng.integers(0, 8))
    Image.fromarray(np.dstack([np.full((64, W), 70, np.uint8), np.full((64, W), 18, np.uint8), np.full((64, W), 16, np.uint8),
                               a2.astype(np.uint8)]), 'RGBA').save(f'{env}/warzone_skyline_far.png')
    # the horizon glow: a soft white-hot core in orange-red
    G = 128
    yy, xx = np.mgrid[0:G, 0:G]
    r = np.sqrt(((xx - 63.5) / 63.5) ** 2 + ((yy - 63.5) / 63.5) ** 2)
    i = np.clip(1 - r, 0, 1) ** 2
    rgb = np.dstack([255 * np.ones_like(i), 120 + 135 * i ** 2, 70 + 185 * i ** 3])
    Image.fromarray(np.dstack([rgb.astype(np.uint8), (i * 255).astype(np.uint8)]), 'RGBA').save(f'{env}/warzone_glow.png')


# ---------------------------------------------------------------- the ambience (synthesized, mono, OGG Vorbis)
SR = 44100


def lowpass(x, a):
    y = np.empty_like(x)
    acc = 0.0
    for i in range(len(x)):
        acc += a * (x[i] - acc)
        y[i] = acc
    return y


def verb(x, taps=((0.09, 0.45), (0.21, 0.3), (0.37, 0.22), (0.6, 0.14), (0.9, 0.08))):
    out = np.copy(x)
    for d, g in taps:
        n = int(d * SR)
        out[n:] += x[:-n] * g
    return out


def artillery(seed):
    r = np.random.default_rng(seed)
    dur = 4.5
    n = int(dur * SR)
    t = np.arange(n) / SR
    noise = r.normal(0, 1, n)
    # the far boom: a deep thump (low sine sweep + lowpassed noise), then the long rolling rumble
    thump = np.sin(2 * np.pi * (48 - 18 * t) * t) * np.exp(-t * 5)
    body = lowpass(noise, 0.02) * np.exp(-t * 1.6) * 6
    rumble = lowpass(noise, 0.006) * np.exp(-t * 0.7) * 10 * (0.6 + 0.4 * np.sin(2 * np.pi * 0.7 * t + seed))
    x = thump * 0.8 + body + rumble
    x = verb(x)
    x *= np.minimum(1, t * 60)  # soft attack: it's far away
    return x / np.max(np.abs(x)) * 0.85


def gunfire(seed):
    r = np.random.default_rng(seed)
    dur = 4.0
    n = int(dur * SR)
    x = np.zeros(n)
    # bursts of distant rifle and machine-gun cracks, each a short lowpassed snap with a tail
    tt = 0.1
    while tt < dur - 0.6:
        burst = r.random() < 0.55
        k = int(r.integers(4, 10)) if burst else 1
        gap = r.uniform(0.07, 0.11)
        for j in range(k):
            s = int((tt + j * gap) * SR)
            m = int(0.25 * SR)
            if s + m >= n:
                break
            tl = np.arange(m) / SR
            snap = lowpass(r.normal(0, 1, m), r.uniform(0.08, 0.16)) * np.exp(-tl * r.uniform(25, 40))
            x[s:s + m] += snap * r.uniform(0.5, 1.0)
        tt += k * gap + r.uniform(0.25, 0.9)
    x = verb(x, ((0.12, 0.5), (0.3, 0.35), (0.55, 0.2), (0.85, 0.1)))
    x = lowpass(x, 0.35)
    return x / np.max(np.abs(x)) * 0.8


def make_sounds():
    import soundfile as sf
    out = A + '/sounds/ambient'
    os.makedirs(out, exist_ok=True)
    for i in range(3):
        sf.write(f'{out}/artillery{i + 1}.ogg', artillery(100 + i).astype(np.float32), SR, format='OGG', subtype='VORBIS')
        sf.write(f'{out}/gunfire{i + 1}.ogg', gunfire(200 + i).astype(np.float32), SR, format='OGG', subtype='VORBIS')
    sp = A + '/sounds.json'
    sounds = json.load(open(sp, encoding='utf8'), object_pairs_hook=collections.OrderedDict)
    for k in ('artillery', 'gunfire'):
        sounds[f'ambient.{k}'] = {'subtitle': f'subtitles.{NS}.ambient.{k}',
                                  'sounds': [{'name': f'{NS}:ambient/{k}{i + 1}', 'attenuation_distance': 64} for i in range(3)]}
    with open(sp, 'w', encoding='utf8') as f:
        json.dump(sounds, f, indent=2)
        f.write('\n')


if __name__ == '__main__':
    make_textures()
    make_models()
    make_data()
    make_sky()
    make_sounds()
    print('ok')
