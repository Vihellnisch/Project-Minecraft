"""The Blubbering Toad's cave: block textures (2x, 32 px), block states and models, item models, loot tables, tags, lang and the
worldgen files (the structure, its set, the land biomes it lies under). After the toad's battle map (_ref/toad/sprites/
battle_toad.png, Map_toad__*): near-black blue-green rock cut in hard angular facets, thin dark-blue root veins over it, a flat dark
floor of slate flakes, and glossy blue gloom resin: hanging in strings from the ceiling (some reaching the floor as pillars),
pooled in puddles and over ledges, glowing faintly.

Usage: python tools/gen_toad_cave.py   (from the project folder)
"""
import collections
import json
import math

import numpy as np

import gen_warzone as GW
from gen_warzone import w, save, blobs, pal, hexc, model, state_simple, item, loot_self, merge_tag, A, D, RES, NS

rng = np.random.default_rng(80503)
S = 32
C = {k: hexc(v) for k, v in dict(
    r0='#06090c', r1='#0b1116', r2='#111a20', r3='#18242b', r4='#24343c', rl='#3a4f58',     # rock, dark to the lit facet edges
    f0='#0c0d10', f1='#14161b', f2='#1c1f25', f3='#262a31', f4='#33373f',                    # the floor's slate flakes
    v0='#0e1748', v1='#1a2a8a', v2='#2b3fb0',                                                # root veins
    g0='#0b1236', g1='#121e66', g2='#1a2e8f', g3='#2340c0', g4='#3d63e0', hi='#8fd8f0', wh='#eef6ff',   # gloom resin
).items()}


def facets(scale=5.0, seed=0):
    """Hard angular facets (a Voronoi of jittered cells): a shade per facet, a dark line between them, a lit edge on one side."""
    r = np.random.default_rng(seed)
    n = 3
    pts = []
    for i in range(n):
        for j in range(n):
            pts.append(((i + r.random()) * S / n, (j + r.random()) * S / n))
    pts = np.array(pts)
    yy, xx = np.mgrid[0:S, 0:S].astype(np.float32)
    d = np.full((len(pts) * 9, S, S), 1e9, np.float32)
    k = 0
    shade = []
    for (px, py), sh in zip(pts, r.random(len(pts))):
        for ox in (-S, 0, S):
            for oy in (-S, 0, S):
                d[k] = np.hypot(xx - (px + ox), yy - (py + oy))
                shade.append(sh)
                k += 1
    order = np.argsort(d, axis=0)
    first, second = np.take_along_axis(d, order[:1], 0)[0], np.take_along_axis(d, order[1:2], 0)[0]
    cell = order[0]
    sh = np.array(shade)[cell]
    edge = (second - first) < 1.0
    # the lit edge: where the next facet lies down-right (light from the upper left)
    lit = np.roll(edge, -1, 0) & ~edge
    return sh, edge, lit


def rock(veins=False, seed=1):
    sh, edge, lit = facets(seed=seed)
    f = sh * 0.65 + blobs(1, S, 2, 1) * 0.2 + rng.random((S, S)) * 0.15
    img = pal(f, [C['r0'], C['r1'], C['r2'], C['r3'], C['r4']])
    img[edge] = C['r0']
    img[lit] = img[lit] * 0.4 + C['rl'] * 0.6
    # hatching strokes like the art's ink lines
    yy, xx = np.mgrid[0:S, 0:S]
    hatch = (((xx + yy * 2) % 7) == 0) & (sh < 0.35) & (rng.random((S, S)) < 0.6)
    img[hatch] = C['r0']
    if veins:
        img = vein_net(img, seed)
    return img


def vein_net(img, seed):
    """Thin dark-blue root veins branching over the rock (tileable random walks)."""
    r = np.random.default_rng(seed + 50)
    for k in range(2):
        x, y = r.random() * S, r.random() * S
        a = r.random() * math.tau
        for step in range(44):
            a += r.normal(0, 0.28)
            x, y = (x + math.cos(a)) % S, (y + math.sin(a)) % S
            ix, iy = int(x), int(y)
            img[iy, ix] = C['v1'] if step % 9 else C['v2']
            img[(iy + 1) % S, ix] = img[(iy + 1) % S, ix] * 0.5 + C['v0'] * 0.5
            if r.random() < 0.06:                      # a twig off it
                bx, by, ba = x, y, a + r.choice([-1, 1]) * 1.1
                for _ in range(8):
                    bx, by = (bx + math.cos(ba)) % S, (by + math.sin(ba)) % S
                    img[int(by), int(bx)] = C['v0']
    return img


def floor():
    f = blobs(1, S, 4, 2) * 0.55 + rng.random((S, S)) * 0.2
    img = pal(f, [C['f0'], C['f1'], C['f2'], C['f3']])
    # flat lighter flakes, outlined dark
    for _ in range(9):
        cx, cy = rng.integers(0, S, 2)
        rx, ry = rng.integers(2, 5), rng.integers(2, 4)
        yy, xx = np.mgrid[0:S, 0:S]
        dx = (xx - cx + S // 2) % S - S // 2
        dy = (yy - cy + S // 2) % S - S // 2
        m = (dx / rx) ** 2 + (dy / ry) ** 2 < 1
        ring = ((dx / (rx + 1)) ** 2 + (dy / (ry + 1)) ** 2 < 1) & ~m
        img[ring] = C['f0']
        img[m] = C['f3'] if rng.random() < 0.6 else C['f4']
    return img


def resin():
    """Glossy gloom resin: deep blue, lighter swirls, a few pale highlights and white glints."""
    yy, xx = np.mgrid[0:S, 0:S]
    f = blobs(1, S, 4, 3) * 0.6 + (np.sin(xx * 0.3 + np.sin(yy * 0.25) * 2.4) * 0.5 + 0.5) * 0.4
    img = pal(f, [C['g1'], C['g2'], C['g3'], C['g4']])
    streak = (np.abs(np.sin(xx * 0.3 + np.sin(yy * 0.25) * 2.4 - 1.2)) < 0.07) & (blobs(1, S, 4, 1) > 0.5)
    img[streak] = C['hi']
    for _ in range(4):
        x, y = rng.integers(0, S, 2)
        img[y, x] = C['wh']
    return img


def strand(drip=False):
    """A resin string (cross model, cutout): a wobbling glossy rope down the middle; the drip ends in a hanging drop."""
    img = np.zeros((S, S, 3), np.float32)
    a = np.zeros((S, S), np.float32)
    end = S - 8 if drip else S
    for y in range(end):
        x = S / 2 + 1.2 * math.sin(y * 0.18) + 0.5 * math.sin(y * 0.41 + 1)
        wd = 6.0 + 1.6 * math.sin(y * 0.15 + 2)
        for xx in range(S):
            dx = xx - x
            if abs(dx) < wd / 2:
                img[y, xx] = C['hi'] if -wd * 0.3 < dx < -wd * 0.12 else C['g4'] if dx < 0 else C['g3'] if dx < wd / 4 else C['g1']
                a[y, xx] = 255
    if drip:
        cx, cy, rr = S / 2 + 1.2 * math.sin(end * 0.18), S - 5, 4.5
        for y in range(end - 2, S):
            for xx in range(S):
                dx, dy = xx - cx, y - cy
                if (dx / rr) ** 2 + (dy / (rr * (1.2 if dy < 0 else 1))) ** 2 < 1:
                    img[y, xx] = C['hi'] if dx < -1 and dy < -0.5 else C['g3'] if dx < 1.5 else C['g1']
                    a[y, xx] = 255
        img[S - 7, int(cx) - 2] = C['wh']
    return img, a


def puddle():
    """A puddle's top: glossy resin over the whole face (neighbouring puddles run together), ripple lines, glints."""
    img = resin() * 0.85
    yy, xx = np.mgrid[0:S, 0:S]
    rip = np.abs(np.sin(np.hypot(xx - 11, yy - 19) * 0.7)) < 0.12
    img[rip] = img[rip] * 0.5 + C['g4'] * 0.5
    return img


def make_textures():
    save('gloom_rock', rock(False, 1))
    save('gloom_rock_veined', rock(True, 2))
    save('gloom_floor', floor())
    save('gloom_resin_block', resin())
    im, a = strand(False)
    save('gloom_resin_strand', im, a)
    im, a = strand(True)
    save('gloom_resin_drip', im, a)
    save('gloom_resin_puddle', puddle())


GLOW = {'neoforge_data': {'block_light': 15, 'sky_light': 15}}


def lit(e):
    e.update(GLOW)
    return e


def cross(tex):
    return [lit({'from': [0.8, 0, 8], 'to': [15.2, 16, 8], 'shade': False, 'rotation': {'origin': [8, 8, 8], 'axis': 'y', 'angle': 45, 'rescale': True},
                 'faces': {'north': {'uv': [0, 0, 16, 16], 'texture': tex}, 'south': {'uv': [0, 0, 16, 16], 'texture': tex}}}),
            lit({'from': [8, 0, 0.8], 'to': [8, 16, 15.2], 'shade': False, 'rotation': {'origin': [8, 8, 8], 'axis': 'y', 'angle': 45, 'rescale': True},
                 'faces': {'west': {'uv': [0, 0, 16, 16], 'texture': tex}, 'east': {'uv': [0, 0, 16, 16], 'texture': tex}}})]


def make_models():
    for n in ('gloom_rock', 'gloom_rock_veined', 'gloom_floor'):
        model(n, {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'{NS}:block/{n}'}})
        state_simple(n)
        item(n)
    # the resin glows: drawn at full brightness
    model('gloom_resin_block', {'parent': 'minecraft:block/block', 'textures': {'all': f'{NS}:block/gloom_resin_block', 'particle': f'{NS}:block/gloom_resin_block'},
                                'elements': [lit(GW.el([0, 0, 0], [16, 16, 16], '#all', uv=[0, 0, 16, 16]))]})
    state_simple('gloom_resin_block')
    item('gloom_resin_block')
    for n in ('gloom_resin_strand', 'gloom_resin_drip'):
        model(n, {'render_type': 'minecraft:cutout', 'ambientocclusion': False,
                  'textures': {'cross': f'{NS}:block/{n}', 'particle': f'{NS}:block/{n}'}, 'elements': cross('#cross')})
        state_simple(n)
        w(f'{A}/models/item/{n}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:block/{n}'}})
    # the puddle: a carpet-thin layer, lit
    model('gloom_resin_puddle', {'parent': 'minecraft:block/block', 'ambientocclusion': False,
                                 'textures': {'all': f'{NS}:block/gloom_resin_puddle', 'particle': f'{NS}:block/gloom_resin_puddle'},
                                 'elements': [lit(GW.el([0, 0, 0], [16, 1, 16], '#all', faces='nsewu', uv=None))]})
    state_simple('gloom_resin_puddle')
    item('gloom_resin_puddle')


NAMES = collections.OrderedDict([
    ('gloom_rock', 'Gloom Cave Rock'), ('gloom_rock_veined', 'Veined Gloom Cave Rock'), ('gloom_floor', 'Gloom Cave Floor'),
    ('gloom_resin_block', 'Block of Gloom Resin'), ('gloom_resin_strand', 'Gloom Resin Strand'), ('gloom_resin_drip', 'Gloom Resin Drip'),
    ('gloom_resin_puddle', 'Gloom Resin Puddle'),
])

BIOMES = ['minecraft:plains', 'minecraft:sunflower_plains', 'minecraft:forest', 'minecraft:flower_forest', 'minecraft:birch_forest',
          'minecraft:old_growth_birch_forest', 'minecraft:dark_forest', 'minecraft:taiga', 'minecraft:old_growth_pine_taiga',
          'minecraft:old_growth_spruce_taiga', 'minecraft:snowy_plains', 'minecraft:snowy_taiga', 'minecraft:swamp', 'minecraft:meadow',
          'minecraft:savanna', 'minecraft:savanna_plateau', 'minecraft:windswept_hills', 'minecraft:windswept_forest', 'minecraft:jungle',
          'minecraft:sparse_jungle', 'minecraft:cherry_grove', 'minecraft:grove', 'minecraft:desert', 'minecraft:badlands']


def make_data():
    for n in NAMES:
        loot_self(n)
    merge_tag(f'{RES}/data/minecraft/tags/block/mineable/pickaxe.json', [f'{NS}:gloom_rock', f'{NS}:gloom_rock_veined', f'{NS}:gloom_floor'])
    lang_p = f'{A}/lang/en_us.json'
    lang = json.load(open(lang_p, encoding='utf8'), object_pairs_hook=collections.OrderedDict)
    for n, title in NAMES.items():
        lang[f'block.{NS}.{n}'] = title
    lang[f'structure.{NS}.toad_cave'] = "Blubbering Toad's Cave"
    with open(lang_p, 'w', encoding='utf8') as f:
        json.dump(lang, f, indent=2, ensure_ascii=False)
        f.write('\n')
    w(f'{D}/worldgen/structure/toad_cave.json', {
        'type': f'{NS}:toad_cave', 'biomes': f'#{NS}:has_structure/toad_cave', 'step': 'underground_structures',
        'spawn_overrides': {}, 'terrain_adaptation': 'none'})
    w(f'{D}/worldgen/structure_set/toad_cave.json', {
        'structures': [{'structure': f'{NS}:toad_cave', 'weight': 1}],
        'placement': {'type': 'minecraft:random_spread', 'spacing': 48, 'separation': 20, 'salt': 80503231}})
    w(f'{D}/tags/worldgen/biome/has_structure/toad_cave.json', {'replace': False, 'values': BIOMES})


if __name__ == '__main__':
    make_textures()
    make_models()
    make_data()
    print('toad cave assets written')
