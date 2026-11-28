"""The Dreaming Current's item art and data: the six candies (32x32, 2x vanilla), their item models, shapeless recipes (sugar and
a dye make two; rainbow takes red, yellow and blue) and English names. Run: python tools/gen_dreaming_items.py"""
import json, math, os
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, '..', 'src', 'main', 'resources')
A = os.path.join(RES, 'assets', 'projectminecraft')
D = os.path.join(RES, 'data', 'projectminecraft')

FLAVOURS = {  # base colour, light, dark; the dye(s) in the recipe
    'grape': ((0x8a, 0x3f, 0xd0), (0xc4, 0x8c, 0xf2), (0x4a, 0x18, 0x7a), ['purple_dye']),
    'strawberry': ((0xe8, 0x3a, 0x5a), (0xff, 0x9a, 0xae), (0x8a, 0x14, 0x2c), ['red_dye']),
    'lemon': ((0xf2, 0xd2, 0x2a), (0xff, 0xf2, 0x9a), (0x9a, 0x7a, 0x0a), ['yellow_dye']),
    'lime': ((0x6a, 0xd0, 0x3a), (0xb8, 0xf2, 0x8a), (0x2a, 0x7a, 0x14), ['lime_dye']),
    'blueberry': ((0x3a, 0x5a, 0xe0), (0x9a, 0xb0, 0xff), (0x18, 0x26, 0x8a), ['blue_dye']),
    'rainbow': (None, None, None, ['red_dye', 'yellow_dye', 'blue_dye']),
}
RAINBOW = [(0xe8, 0x3a, 0x4a), (0xf2, 0x9a, 0x2a), (0xf2, 0xe2, 0x2a), (0x5a, 0xd0, 0x4a), (0x3a, 0x8a, 0xe8), (0x9a, 0x4a, 0xe0)]
OUT = (0x1a, 0x10, 0x24)


def candy(name):
    base, light, dark, _ = FLAVOURS[name]
    im = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    px = im.load()
    cx, cy = 16, 16

    def body_col(x, y):
        # the round sweet: shaded from the top-left, a white glint, rainbow in diagonal stripes
        dx, dy = (x - cx) / 7.5, (y - cy) / 6.5
        r = dx * dx + dy * dy
        if r > 1:
            return None
        if base is None:
            c = RAINBOW[int((x + y) / 3.2) % len(RAINBOW)]
            lt, dk = tuple(min(255, int(v * 1.3) + 30) for v in c), tuple(int(v * 0.55) for v in c)
        else:
            c, lt, dk = base, light, dark
        shade = -(dx * 0.6 + dy * 0.8)
        col = c
        if shade > 0.35:
            col = lt
        elif shade < -0.45 or r > 0.82:
            col = dk
        if (x - (cx - 3)) ** 2 + (y - (cy - 3)) ** 2 <= 2.2:
            col = (255, 255, 255)
        return col

    for y in range(32):
        for x in range(32):
            c = body_col(x, y)
            if c is not None:
                px[x, y] = c + (255,)
    # the twisted wrapper ends, left and right, fanning out
    for side in (-1, 1):
        for i in range(8):
            x = cx + side * (8 + i)
            half = 1 + i * 0.55
            for y in range(int(cy - half), int(cy + half) + 1):
                if 0 <= x < 32 and 0 <= y < 32:
                    t = abs(y - cy) / max(half, 1)
                    wc = (base or RAINBOW[(i + y) % len(RAINBOW)])
                    col = tuple(min(255, int(v * 0.75 + 70 * (1 - t))) for v in wc)
                    if i in (0, 1) and abs(y - cy) <= 1:
                        col = tuple(int(v * 0.5) for v in wc)  # the pinch of the twist
                    px[x, y] = col + (255,)
    # a dark outline round everything
    a = im.copy().load()
    for y in range(32):
        for x in range(32):
            if a[x, y][3] == 0 and any(0 <= x + dx < 32 and 0 <= y + dy < 32 and a[x + dx, y + dy][3] > 0
                                       for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                px[x, y] = OUT + (255,)
    return im


def main():
    os.makedirs(os.path.join(A, 'textures', 'item'), exist_ok=True)
    os.makedirs(os.path.join(A, 'models', 'item'), exist_ok=True)
    os.makedirs(os.path.join(D, 'recipe'), exist_ok=True)
    names = {}
    for f, (_, _, _, dyes) in FLAVOURS.items():
        iid = f + '_candy'
        candy(f).save(os.path.join(A, 'textures', 'item', iid + '.png'))
        json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': 'projectminecraft:item/' + iid}},
                  open(os.path.join(A, 'models', 'item', iid + '.json'), 'w'), indent=2)
        json.dump({'type': 'minecraft:crafting_shapeless', 'category': 'food',
                   'ingredients': [{'item': 'minecraft:sugar'}] + [{'item': 'minecraft:' + d} for d in dyes],
                   'result': {'id': 'projectminecraft:' + iid, 'count': 2}},
                  open(os.path.join(D, 'recipe', iid + '.json'), 'w'), indent=2)
        names['item.projectminecraft.' + iid] = f.capitalize() + ' Candy'
    lang = os.path.join(A, 'lang', 'en_us.json')
    s = open(lang, encoding='utf-8').read()
    d = json.loads(s)
    added = [k for k in names if k not in d]
    if added:
        # append after the last entry, keeping the file's own layout
        tail = s.rstrip().rstrip('}').rstrip()
        extra = ',\n'.join('  ' + json.dumps(k) + ': ' + json.dumps(names[k], ensure_ascii=False) for k in added)
        s = tail + ',\n' + extra + '\n}\n'
        open(lang, 'w', encoding='utf-8').write(s)
    # a contact sheet to look at
    sheet = Image.new('RGBA', (6 * 72, 72), (60, 60, 70, 255))
    for k, f in enumerate(FLAVOURS):
        sheet.alpha_composite(candy(f).resize((64, 64), Image.NEAREST), (k * 72 + 4, 4))
    sheet.save(os.path.join(HERE, '..', 'run-tour', 'gifs', 'candy_sheet.png'))
    print('candy:', ', '.join(FLAVOURS), '| lang added', len(added))


main()
