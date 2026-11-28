"""The Siltcurrent Reef's assets: block textures (2x, 32 px), block states and models, item models, loot tables, tags, lang and
the worldgen files (the structure, its set, the ocean biomes it rises in). After the Siltcurrent's battle background
(_ref/siltcurrent/sprites/948c64_spr_back*.png, floor.png): blue-green abyssal silt, dark wet reef stone veined with teal
light, clusters of fluorescent shards, and cracked fluorescent tubes driven into the ground, glowing.

Usage: python tools/gen_silt_island.py   (from the project folder)
"""
import collections
import json
import math
import os

import numpy as np

import gen_warzone as GW
from gen_warzone import w, save, blobs, pal, hexc, el, model, state_simple, item, loot_self, merge_tag, A, D, RES, NS

rng = np.random.default_rng(210621)
S = 32
C = {k: hexc(v) for k, v in dict(
    s0='#0b2a2e', s1='#10383c', s2='#15474a', s3='#1d5a5b', s4='#2a7470',       # silt, dark to light
    r0='#071417', r1='#0c1f22', r2='#122b2f', r3='#1b3c40', r4='#2a5a5c',       # reef stone
    glow='#3cffee', glow2='#b0fff6', glowd='#17a89c',
    cap='#16181a', capl='#3a3e42',
).items()}


def silt(glimmer=False):
    f = blobs(1, S, 2, 2) * 0.6 + rng.random((S, S)) * 0.4
    img = pal(f, [C['s0'], C['s1'], C['s2'], C['s3'], C['s4']])
    # little ripples left by the current
    yy, xx = np.mgrid[0:S, 0:S]
    rip = np.sin((xx * 0.5 + yy * 0.18) + np.sin(yy * 0.3) * 1.5) > 0.82
    img[rip] = img[rip] * 0.7 + C['s4'] * 0.3
    if glimmer:
        for _ in range(9):
            x, y = rng.integers(0, S, 2)
            img[y, x] = C['glow2']
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                img[(y + dy) % S, (x + dx) % S] = C['glow']
    return img


def reef(veins=False):
    f = blobs(1, S, 4, 3) * 0.7 + rng.random((S, S)) * 0.3
    img = pal(f, [C['r0'], C['r1'], C['r2'], C['r3'], C['r4']])
    # cracks
    yy, xx = np.mgrid[0:S, 0:S]
    crack = np.abs(np.sin(xx * 0.35 + np.sin(yy * 0.22) * 2.2) * np.cos(yy * 0.27 + xx * 0.05)) < 0.06
    img[crack] = C['r0'] * 0.6
    # the wet sheen
    sheen = (blobs(1, S, 4, 2) > 0.78)
    img[sheen] = img[sheen] * 0.6 + C['s4'] * 0.4
    if veins:
        v = np.abs(np.sin(xx * 0.28 + np.sin(yy * 0.19 + 1) * 2.6)) < 0.09
        img[v] = C['glow']
        img[v & (rng.random((S, S)) < 0.3)] = C['glow2']
    return img


def shard():
    """Fluorescent shards: a cluster of cyan glass splinters (cross model, cutout)."""
    img = np.zeros((S, S, 3), np.float32)
    a = np.zeros((S, S), np.float32)
    for k in range(5):
        x0 = 4 + k * 6 + rng.integers(-1, 2)
        h = rng.integers(14, 30)
        lean = rng.uniform(-0.25, 0.25)
        wd = rng.integers(2, 4)
        for y in range(h):
            x = int(round(x0 + lean * y))
            for dx in range(wd):
                if 0 <= x + dx < S:
                    yy = S - 1 - y
                    img[yy, x + dx] = C['glow2'] if dx == 0 else C['glow'] if y < h - 3 else C['glowd']
                    a[yy, x + dx] = 255
    return img, a


def tube_tex():
    """A fluorescent tube's glass and its cap, laid out for the tube model: glass in the left 3/4, the cap and pins at the top."""
    img = np.zeros((S, S, 3), np.float32)
    img[:] = C['glow']
    img[:, 1::4] = C['glow2']
    yy, xx = np.mgrid[0:S, 0:S]
    crack = np.abs((xx - 16) - (yy - 10) * 0.6) < 0.7
    img[crack & (yy > 4)] = C['glow2']
    img[0:6] = C['cap']
    img[5] = C['capl']
    return img


def broken_tex():
    img = tube_tex()
    yy, xx = np.mgrid[0:S, 0:S]
    jag = yy < 10 + (np.sin(xx * 1.7) * 2.5)
    img[jag] = C['glowd']
    return img


def make_textures():
    T = A + '/textures/block'
    save('silt_sand', silt())
    save('silt_sand_glimmer', silt(True))
    save('reef_stone', reef())
    save('reef_stone_veined', reef(True))
    im, a = shard()
    save('fluorescent_shards', im, a)
    save('fluorescent_tube', tube_tex())
    save('fluorescent_tube_broken', broken_tex())


GLOW = {'neoforge_data': {'block_light': 15, 'sky_light': 15}}


def lit(e):
    e.update(GLOW)
    return e


def make_models():
    for n in ('silt_sand', 'reef_stone'):
        model(n, {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'{NS}:block/{n}'}})
        state_simple(n)
        item(n)
    # the glowing ones: the texture drawn twice, the glowing copy at full brightness over the plain one
    for n, base in (('silt_sand_glimmer', 'silt_sand'), ('reef_stone_veined', 'reef_stone')):
        model(n, {'parent': 'minecraft:block/block', 'textures': {'all': f'{NS}:block/{n}', 'particle': f'{NS}:block/{n}'},
                  'elements': [lit(el([0, 0, 0], [16, 16, 16], '#all', uv=[0, 0, 16, 16]))]})
        state_simple(n)
        item(n)
    model('fluorescent_shards', {'parent': 'minecraft:block/cross', 'render_type': 'minecraft:cutout',
                                 'textures': {'cross': f'{NS}:block/fluorescent_shards', 'particle': f'{NS}:block/fluorescent_shards'}})
    # the shards lit: a cross of two planes at full brightness
    model('fluorescent_shards', {'render_type': 'minecraft:cutout', 'ambientocclusion': False,
                                 'textures': {'cross': f'{NS}:block/fluorescent_shards', 'particle': f'{NS}:block/fluorescent_shards'},
                                 'elements': [
                                     lit({'from': [0.8, 0, 8], 'to': [15.2, 16, 8], 'shade': False, 'rotation': {'origin': [8, 8, 8], 'axis': 'y', 'angle': 45, 'rescale': True},
                                          'faces': {'north': {'uv': [0, 0, 16, 16], 'texture': '#cross'}, 'south': {'uv': [0, 0, 16, 16], 'texture': '#cross'}}}),
                                     lit({'from': [8, 0, 0.8], 'to': [8, 16, 15.2], 'shade': False, 'rotation': {'origin': [8, 8, 8], 'axis': 'y', 'angle': 45, 'rescale': True},
                                          'faces': {'west': {'uv': [0, 0, 16, 16], 'texture': '#cross'}, 'east': {'uv': [0, 0, 16, 16], 'texture': '#cross'}}}),
                                 ]})
    state_simple('fluorescent_shards')
    w(f'{A}/models/item/fluorescent_shards.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:block/fluorescent_shards'}})
    # a tube driven into the ground, leaning: a long glass rod with a black cap and two pins, lit
    for name, tex, top in (('fluorescent_tube', 'fluorescent_tube', 27), ('fluorescent_tube_broken', 'fluorescent_tube_broken', 13)):
        els = [lit(el([7, -2, 7], [9.5, top, 9.5], '#t', rot=([8, 0, 8], 'x', 22.5), uv=[0, 6, 2.5, 16]))]
        if top > 20:
            els.append(el([6.8, top, 6.8], [9.7, top + 3, 9.7], '#t', rot=([8, 0, 8], 'x', 22.5), uv=[0, 0, 3, 3]))
            els.append(el([7.6, top + 3, 7.9], [8.0, top + 4.5, 8.3], '#t', rot=([8, 0, 8], 'x', 22.5), uv=[0, 0, 1, 1]))
            els.append(el([8.5, top + 3, 7.9], [8.9, top + 4.5, 8.3], '#t', rot=([8, 0, 8], 'x', 22.5), uv=[0, 0, 1, 1]))
        model(name, {'render_type': 'minecraft:cutout', 'ambientocclusion': False,
                     'textures': {'t': f'{NS}:block/{tex}', 'particle': f'{NS}:block/{tex}'}, 'elements': els})
        GW.state_facing(name)
        item(name)


NAMES = collections.OrderedDict([
    ('silt_sand', 'Abyssal Silt'), ('silt_sand_glimmer', 'Glimmering Silt'), ('reef_stone', 'Reef Stone'),
    ('reef_stone_veined', 'Veined Reef Stone'), ('fluorescent_shards', 'Fluorescent Shards'), ('fluorescent_tube', 'Fluorescent Tube'),
    ('fluorescent_tube_broken', 'Broken Fluorescent Tube'),
])


def make_data():
    for n in NAMES:
        loot_self(n)
    merge_tag(f'{RES}/data/minecraft/tags/block/mineable/shovel.json', [f'{NS}:silt_sand', f'{NS}:silt_sand_glimmer'])
    merge_tag(f'{RES}/data/minecraft/tags/block/mineable/pickaxe.json', [f'{NS}:reef_stone', f'{NS}:reef_stone_veined'])
    lang_p = f'{A}/lang/en_us.json'
    lang = json.load(open(lang_p, encoding='utf8'), object_pairs_hook=collections.OrderedDict)
    for n, title in NAMES.items():
        lang[f'block.{NS}.{n}'] = title
    lang[f'structure.{NS}.siltcurrent_reef'] = 'Siltcurrent Reef'
    with open(lang_p, 'w', encoding='utf8') as f:
        json.dump(lang, f, indent=2, ensure_ascii=False)
        f.write('\n')
    w(f'{D}/worldgen/structure/siltcurrent_reef.json', {
        'type': f'{NS}:siltcurrent_reef', 'biomes': f'#{NS}:has_structure/siltcurrent_reef', 'step': 'surface_structures',
        'spawn_overrides': {}, 'terrain_adaptation': 'none'})
    w(f'{D}/worldgen/structure_set/siltcurrent_reef.json', {
        'structures': [{'structure': f'{NS}:siltcurrent_reef', 'weight': 1}],
        'placement': {'type': 'minecraft:random_spread', 'spacing': 64, 'separation': 28, 'salt': 210621066}})
    w(f'{D}/tags/worldgen/biome/has_structure/siltcurrent_reef.json', {'replace': False, 'values': [
        'minecraft:ocean', 'minecraft:deep_ocean', 'minecraft:cold_ocean', 'minecraft:deep_cold_ocean', 'minecraft:lukewarm_ocean',
        'minecraft:deep_lukewarm_ocean']})


def make_fight():
    """The fight's bits: the egg block (drawn by its block entity: the model only gives its particles), the effects' icons."""
    model('siltcurrent_egg', {'textures': {'particle': f'{NS}:block/fluorescent_shards'}})
    GW.state_facing('siltcurrent_egg')
    T = A + '/textures/mob_effect'
    os.makedirs(T, exist_ok=True)
    from PIL import Image
    # Sinking: a dark wave closing over a falling drop
    im = np.zeros((18, 18, 4), np.uint8)
    for y in range(18):
        for x in range(18):
            if abs((y - 4) - 1.6 * math.sin(x * 0.7)) < 1.2:
                im[y, x] = (40, 150, 170, 255)
            if (x - 9) ** 2 / 9 + (y - 12) ** 2 / 16 < 1 and y > 7:
                im[y, x] = (20, 70, 100, 255)
            if (x - 9) ** 2 + (y - 7) ** 2 < 2:
                im[y, x] = (20, 70, 100, 255)
    Image.fromarray(im, 'RGBA').save(T + '/sinking.png')
    # Fluorescence Shard: a cyan glass splinter, lit
    im = np.zeros((18, 18, 4), np.uint8)
    for y in range(18):
        for x in range(18):
            u = (x - 9) * 0.8 + (y - 9) * 0.6
            v = -(x - 9) * 0.6 + (y - 9) * 0.8
            if abs(v) < 2.2 - abs(u) * 0.22 and abs(u) < 8:
                im[y, x] = (60, 255, 238, 255) if abs(v) > 0.8 else (200, 255, 250, 255)
    Image.fromarray(im, 'RGBA').save(T + '/fluorescence.png')
    lang_p = f'{A}/lang/en_us.json'
    lang = json.load(open(lang_p, encoding='utf8'), object_pairs_hook=collections.OrderedDict)
    lang[f'entity.{NS}.siltcurrent'] = 'Dream-Devouring Siltcurrent'
    lang[f'entity.{NS}.siltcurrent_flotsam'] = 'Flotsam'
    lang[f'effect.{NS}.sinking'] = 'Sinking'
    lang[f'effect.{NS}.fluorescence'] = 'Fluorescence Shard'
    lang[f'block.{NS}.siltcurrent_egg'] = "Siltcurrent's Egg"
    with open(lang_p, 'w', encoding='utf8') as f:
        json.dump(lang, f, indent=2, ensure_ascii=False)
        f.write('\n')


if __name__ == '__main__':
    make_textures()
    make_models()
    make_data()
    make_fight()
    print('siltcurrent reef assets written')
