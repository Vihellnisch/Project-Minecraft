"""Pulls One Sin's animations out of a Blockbench .bbmodel (edited there) into the game: reads every animation's bone keyframes,
undoes Blockbench's x mirror (rotation y/z and position x negate, the reverse of onesin_anims.bb_keys), samples them like
Blockbench (catmull-rom / linear / step, 30 per second) and writes assets/projectminecraft/animations/one_sin.json. Also prints
the keys in onesin_anims.KEYS' format, to paste back so the script and Blockbench agree.
Run: python tools/bb_pull_onesin.py [tools/blockbench/one_sin.bbmodel]"""
import json
import os
import sys

import onesin_anims as A

HERE = os.path.dirname(os.path.abspath(__file__))


def main():
    path = sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, 'blockbench', 'one_sin.bbmodel')
    m = json.load(open(path, encoding='utf8'))
    keys = {}
    for an in m.get('animations', []):
        name = an['name'].replace('animation.', '')
        chans = {}
        for anim in an.get('animators', {}).values():
            bone = anim.get('name')
            for kf in anim.get('keyframes', []):
                ch = kf['channel']
                if ch not in ('rotation', 'position'):
                    continue
                p = kf['data_points'][0]
                v = [float(p.get('x', 0) or 0), float(p.get('y', 0) or 0), float(p.get('z', 0) or 0)]
                v = [v[0], -v[1], -v[2]] if ch == 'rotation' else [-v[0], v[1], v[2]]
                chans.setdefault(f'{bone}.{ch}', []).append((round(float(kf['time']), 4), [round(x, 3) for x in v], kf.get('interpolation', 'linear')))
        for k in chans:
            chans[k].sort(key=lambda e: e[0])
        keys[name] = (float(an.get('length', 1)), an.get('loop') == 'loop', chans)
    A.KEYS.clear()
    A.KEYS.update(keys)
    A.main()
    print('KEYS = ' + json.dumps(keys, indent=1))


if __name__ == '__main__':
    main()
