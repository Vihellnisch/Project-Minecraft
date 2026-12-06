"""Turns a baked DRMC mesh (models/entity/<name>.bin, as DreamingMesh reads it) into a Blockbench project (Generic Model, one
mesh per group in the same bone tree), with its palette texture and, optionally, its animations, so it can be looked at and
played in Blockbench. Blockbench mirrors x against our model space, so x is flipped (geometry, pivots) and the keys go through
the keys converted to Blockbench's bone sense (see below).

Run: python tools/bin_to_bbmodel.py <mesh name> <texture name> [anim json name] [more mesh names to add as extra groups...]
  -> tools/blockbench/<mesh name>.bbmodel"""
import base64
import json
import os
import struct
import sys
import uuid

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft')


def load(name):
    b = open(os.path.join(A, 'models', 'entity', name + '.bin'), 'rb').read()
    o = 12
    n = struct.unpack('>i', b[8:12])[0]
    groups = []
    for _ in range(n):
        ln = struct.unpack('>H', b[o:o + 2])[0]; o += 2
        nm = b[o:o + ln].decode(); o += ln
        parent, *f = struct.unpack('>i6f', b[o:o + 28]); o += 28
        q = struct.unpack('>i', b[o:o + 4])[0]; o += 4
        quads = []
        for _ in range(q):
            v = struct.unpack('>20f', b[o:o + 80]); o += 80
            quads.append([v[k * 5:k * 5 + 5] for k in range(4)])
        groups.append((nm, parent, f[:3], quads))
    return groups


def uid():
    return str(uuid.uuid4())


def main():
    name, texname = sys.argv[1], sys.argv[2]
    anim = sys.argv[3] if len(sys.argv) > 3 and sys.argv[3] != '-' else None
    extra = sys.argv[4:]
    groups = load(name)
    for e in extra:
        for g in load(e):
            groups.append((e if g[0] == 'main' else g[0], -1, g[2], g[3]))
    texpath = os.path.join(A, 'textures', 'entity', texname + '.png')
    png = open(texpath, 'rb').read()
    TW = struct.unpack('>I', png[16:20])[0]
    elements, nodes, guids = [], [], []
    for gi, (gname, parent, piv, quads) in enumerate(groups):
        verts, faces, vid = {}, {}, {}
        for qi, q in enumerate(quads):
            keys = []
            for (x, y, z, u, v) in q:
                k = (round(-x, 4), round(y, 4), round(z, 4))
                if k not in vid:
                    vid[k] = 'v%x' % len(vid)
                    verts[vid[k]] = list(k)
                keys.append(vid[k])
            uvs = {k: [round(q[i][3] * TW, 3), round(q[i][4] * TW, 3)] for i, k in enumerate(keys)}
            # the x flip turns the winding round: reverse it back
            faces['f%x' % qi] = {'uv': uvs, 'vertices': list(reversed(keys)), 'texture': 0}
        eid = uid()
        elements.append({'name': gname + '_mesh', 'type': 'mesh', 'uuid': eid, 'origin': [0, 0, 0], 'rotation': [0, 0, 0],
                         'vertices': verts, 'faces': faces, 'export': True, 'visibility': True, 'locked': False,
                         'render_order': 'default', 'allow_mirror_modeling': True, 'color': gi % 8})
        gid = uid()
        guids.append(gid)
        nodes.append({'name': gname, 'origin': [-piv[0], piv[1], piv[2]], 'rotation': [0, 0, 0], 'uuid': gid, 'export': True,
                      'isOpen': False, 'visibility': True, 'children': [eid], 'parent': parent})
    outliner = []
    for n in nodes:
        p = n.pop('parent')
        (outliner if p < 0 else nodes[p]['children']).append(n)
    animations = []
    if anim:
        data = json.load(open(os.path.join(A, 'animations', anim + '.json')))
        for an, ad in data.items():
            animators = {}
            for bone, chans in ad['bones'].items():
                gi = next((i for i, g in enumerate(groups) if g[0] == bone), None)
                if gi is None:
                    continue
                kfs = []
                for ch, key in (('rot', 'rotation'), ('pos', 'position')):
                    pts = chans.get(ch)
                    if not pts:
                        continue
                    step = max(1, len(pts) // 40)
                    sel = pts[::step] + ([pts[-1]] if (len(pts) - 1) % step else [])
                    for p in sel:
                        # Blockbench shows bone rotations with x and y negated; our x is mirrored: rot (-x, y, -z), pos (x, y, z)
                        vx, vy, vz = p[1:]
                        vals = [-vx, vy, -vz] if key == 'rotation' else [vx, vy, vz]
                        kfs.append({'channel': key, 'data_points': [{'x': round(vals[0], 3), 'y': round(vals[1], 3), 'z': round(vals[2], 3)}],
                                    'uuid': uid(), 'time': p[0], 'color': -1, 'interpolation': 'linear'})
                animators[guids[gi]] = {'name': bone, 'type': 'bone', 'keyframes': kfs}
            animations.append({'uuid': uid(), 'name': an, 'loop': 'loop' if ad['loop'] else 'once', 'override': False,
                               'length': ad['length'], 'snapping': 30, 'selected': False, 'anim_time_update': '',
                               'blend_weight': '', 'start_delay': '', 'loop_delay': '', 'animators': animators})
    model = {
        'meta': {'format_version': '4.10', 'model_format': 'free', 'box_uv': False},
        'name': name, 'model_identifier': name, 'visible_box': [1, 1, 0], 'variable_placeholders': '',
        'variable_placeholder_buttons': [], 'timeline_setups': [], 'unhandled_root_fields': {},
        'resolution': {'width': TW, 'height': TW},
        'elements': elements, 'outliner': outliner,
        'textures': [{'path': os.path.abspath(texpath), 'name': texname + '.png', 'folder': '', 'namespace': '', 'id': '0',
                      'group': '', 'width': TW, 'height': TW, 'uv_width': TW, 'uv_height': TW, 'particle': False,
                      'use_as_default': True, 'layers_enabled': False, 'sync_to_project': '', 'render_mode': 'default',
                      'render_sides': 'auto', 'pbr_channel': 'color', 'frame_time': 1, 'frame_order_type': 'loop',
                      'frame_order': '', 'frame_interpolate': False, 'visible': True, 'internal': True, 'saved': True,
                      'uuid': uid(), 'source': 'data:image/png;base64,' + base64.b64encode(png).decode()}],
        'animations': animations,
    }
    out = os.path.join(HERE, 'blockbench', name + '.bbmodel')
    os.makedirs(os.path.dirname(out), exist_ok=True)
    json.dump(model, open(out, 'w'), separators=(',', ':'))
    print('wrote', out, sum(len(g[3]) for g in groups), 'quads,', len(animations), 'animations')


if __name__ == '__main__':
    main()
