"""The Blubbering Toad's animations, both ways between tools/toad_anims.py and tools/blockbench/blubbering_toad.bbmodel.
  python tools/bb_toad.py          push: writes every animation in toad_anims.KEYS into the .bbmodel (replacing its animations),
                                   as Blockbench shows them (x mirrored: rotation y/z and position x negated)
  python tools/bb_toad.py --pull   pull: reads the .bbmodel's animations (edited in Blockbench), undoes the mirror, writes
                                   assets/projectminecraft/animations/blubbering_toad.json and tools/blockbench/toad_keys.json
                                   (the keys, so toad_anims can be brought in line)
The .bbmodel itself comes from Blockbench (tools/blockbench/blubbering_toad.geo.json imported, texture added, saved)."""
import json
import os
import sys
import uuid

import toad_anims as A

HERE = os.path.dirname(os.path.abspath(__file__))
BB = os.path.join(HERE, 'blockbench', 'blubbering_toad.bbmodel')


def groups(m):
    """Bone name -> uuid (Blockbench 5 keeps groups in m['groups']; older files inline them in the outliner)."""
    out = {g['name']: g['uuid'] for g in m.get('groups', []) if isinstance(g, dict) and 'name' in g}

    def walk(n):
        if isinstance(n, dict):
            if 'name' in n:
                out[n['name']] = n['uuid']
            for c in n.get('children', []):
                walk(c)
    for n in m['outliner']:
        walk(n)
    return out


def push():
    m = json.load(open(BB, encoding='utf8'))
    g = groups(m)
    anims = []
    for name, (length, loop, chans) in A.KEYS.items():
        animators = {}
        for key, ks in chans.items():
            bone, ch = key.split('.')
            if bone not in g:
                print('no bone', bone)
                continue
            an = animators.setdefault(g[bone], {'name': bone, 'type': 'bone', 'keyframes': []})
            for t, v, ip in sorted(ks, key=lambda k: k[0]):
                v = [v[0], -v[1], -v[2]] if ch == 'rotation' else [-v[0], v[1], v[2]]
                an['keyframes'].append({'channel': ch, 'data_points': [{'x': round(v[0], 3), 'y': round(v[1], 3), 'z': round(v[2], 3)}],
                                        'uuid': str(uuid.uuid4()), 'time': round(t, 4), 'color': -1, 'interpolation': ip})
        anims.append({'uuid': str(uuid.uuid4()), 'name': 'animation.' + name, 'loop': 'loop' if loop else 'hold', 'override': False,
                      'length': length, 'snapping': 20, 'selected': False, 'anim_time_update': '', 'blend_weight': '',
                      'start_delay': '', 'loop_delay': '', 'animators': animators})
    m['animations'] = anims
    json.dump(m, open(BB, 'w', encoding='utf8'))
    print('pushed', len(anims), 'animations into', BB)


def pull():
    m = json.load(open(BB, encoding='utf8'))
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
    json.dump(keys, open(os.path.join(HERE, 'blockbench', 'toad_keys.json'), 'w'), indent=1)


if __name__ == '__main__':
    pull() if '--pull' in sys.argv[1:] else push()
