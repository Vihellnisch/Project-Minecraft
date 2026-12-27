"""Ground line, extents, and coplanar overlapping faces between boxes of one group (z-fighting)."""
import json, math, sys
import numpy as np
m = json.load(open(sys.argv[1])); els = {e['uuid']: e for e in m['elements']}
def R(r):
    x, y, z = [math.radians(v) for v in r]; c, s = math.cos, math.sin
    return np.array([[c(z), -s(z), 0], [s(z), c(z), 0], [0, 0, 1]]) @ np.array([[c(y), 0, s(y)], [0, 1, 0], [-s(y), 0, c(y)]]) @ np.array([[1, 0, 0], [0, c(x), -s(x)], [0, s(x), c(x)]])
lo, hi, low, bad, names = np.full(3, 1e9), np.full(3, -1e9), {}, [], []
def walk(g, rot, tr):
    global lo, hi
    names.append(g['name'])
    o, r = np.array(g['origin'], float), R(g['rotation']); rot2, tr2 = rot @ r, rot @ (o - r @ o) + tr
    cs = [els[c] for c in g['children'] if not isinstance(c, dict)]
    for e in cs:
        a, b = np.array(e['from']) - e['inflate'], np.array(e['to']) + e['inflate']
        P = np.array([rot2 @ np.where([i & 1, i & 2, i & 4], b, a) + tr2 for i in range(8)])
        lo, hi = np.minimum(lo, P.min(0)), np.maximum(hi, P.max(0)); low[e['name']] = min(low.get(e['name'], 99), P[:, 1].min())
    for i in range(len(cs)):
        for j in range(i):
            for ax in range(3):
                ot = [k for k in range(3) if k != ax]
                if all(min(cs[i]['to'][k], cs[j]['to'][k]) - max(cs[i]['from'][k], cs[j]['from'][k]) > .05 for k in ot):
                    for s in ('from', 'to'):
                        if abs(cs[i][s][ax] - cs[j][s][ax]) < .01: bad.append((g['name'], 'xyz'[ax], s))
    for c in g['children']:
        if isinstance(c, dict): walk(c, rot2, tr2)
for g in m['outliner']: walk(g, np.eye(3), np.zeros(3))
print('min', lo.round(2), 'max', hi.round(2)); print('lowest', sorted((round(v, 2), k) for k, v in low.items())[:8])
print('coplanar', bad); print('duplicate names', len(names) - len(set(names)))
