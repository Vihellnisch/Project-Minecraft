"""The Dreaming Current's breach art and data: the Rainbow Sea pool (an animated 32x32 rainbow-water film, 16 frames, its thin
translucent block model and blockstate), the Drugged effect icon, and their English names. Run: python tools/gen_dreaming_breach.py"""
import colorsys, json, math, os
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft')
N, S = 16, 32


def pool_frame(f):
    im = Image.new('RGBA', (S, S))
    px = im.load()
    for y in range(S):
        for x in range(S):
            # diagonal colour bands that slide with the frames, bent by two slow waves (it tiles: whole periods over 32 px)
            u = (x + y) / S + f / N
            w = 0.06 * math.sin(2 * math.pi * (x / S * 2 + f / N)) + 0.05 * math.sin(2 * math.pi * (y / S * 3 - f / N))
            hue = (u + w) % 1.0
            # ripples: brighter crests
            crest = 0.5 + 0.5 * math.sin(2 * math.pi * ((x * 2 - y) / S * 2 + f / N * 2))
            r, g, b = colorsys.hsv_to_rgb(hue, 0.55 - 0.2 * crest, 0.85 + 0.15 * crest)
            a = 0.62 + 0.25 * crest
            px[x, y] = (int(r * 255), int(g * 255), int(b * 255), int(a * 255))
    # a few sparkles
    for k in range(5):
        sx, sy = (k * 11 + f * 3) % S, (k * 7 + f * 5) % S
        px[sx, sy] = (255, 255, 255, 235)
    return im


def main():
    sheet = Image.new('RGBA', (S, S * N))
    for f in range(N):
        sheet.paste(pool_frame(f), (0, f * S))
    os.makedirs(os.path.join(A, 'textures', 'block'), exist_ok=True)
    sheet.save(os.path.join(A, 'textures', 'block', 'dream_pool.png'))
    json.dump({'animation': {'frametime': 3, 'interpolate': True}}, open(os.path.join(A, 'textures', 'block', 'dream_pool.png.mcmeta'), 'w'), indent=2)
    model = {'render_type': 'minecraft:translucent', 'ambientocclusion': False,
             'textures': {'pool': 'projectminecraft:block/dream_pool', 'particle': 'projectminecraft:block/dream_pool'},
             'elements': [{'from': [0, 0, 0], 'to': [16, 1, 16], 'shade': False,
                           'faces': {'up': {'uv': [0, 0, 16, 16], 'texture': '#pool'}, 'down': {'uv': [0, 0, 16, 16], 'texture': '#pool', 'cullface': 'down'},
                                     'north': {'uv': [0, 15, 16, 16], 'texture': '#pool'}, 'south': {'uv': [0, 15, 16, 16], 'texture': '#pool'},
                                     'east': {'uv': [0, 15, 16, 16], 'texture': '#pool'}, 'west': {'uv': [0, 15, 16, 16], 'texture': '#pool'}}}]}
    os.makedirs(os.path.join(A, 'models', 'block'), exist_ok=True)
    json.dump(model, open(os.path.join(A, 'models', 'block', 'dream_pool.json'), 'w'), indent=2)
    os.makedirs(os.path.join(A, 'blockstates'), exist_ok=True)
    json.dump({'variants': {'': {'model': 'projectminecraft:block/dream_pool'}}}, open(os.path.join(A, 'blockstates', 'dream_pool.json'), 'w'), indent=2)
    # the Drugged icon: a rainbow swirl on a dark round (18x18)
    icon = Image.new('RGBA', (18, 18), (0, 0, 0, 0))
    ip = icon.load()
    for y in range(18):
        for x in range(18):
            dx, dy = x - 8.5, y - 8.5
            r = math.hypot(dx, dy)
            if r <= 8.2:
                ang = (math.atan2(dy, dx) / (2 * math.pi) + r / 9) % 1.0
                if r > 7.2:
                    ip[x, y] = (30, 18, 60, 255)
                else:
                    cr, cg, cb = colorsys.hsv_to_rgb(ang, 0.7, 1.0)
                    ip[x, y] = (int(cr * 255), int(cg * 255), int(cb * 255), 255)
    os.makedirs(os.path.join(A, 'textures', 'mob_effect'), exist_ok=True)
    icon.save(os.path.join(A, 'textures', 'mob_effect', 'drugged.png'))
    names = {'block.projectminecraft.dream_pool': 'Rainbow Sea', 'effect.projectminecraft.drugged': 'Drugged'}
    lang = os.path.join(A, 'lang', 'en_us.json')
    s = open(lang, encoding='utf-8').read()
    d = json.loads(s)
    added = [k for k in names if k not in d]
    if added:
        s = s.rstrip().rstrip('}').rstrip() + ',\n' + ',\n'.join('  ' + json.dumps(k) + ': ' + json.dumps(names[k]) for k in added) + '\n}\n'
        open(lang, 'w', encoding='utf-8').write(s)
    print('pool', N, 'frames; icon; lang added', len(added))


main()
