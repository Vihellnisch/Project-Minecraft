"""Ecstasy, The Dreaming Current's E.G.O weapon: his own head as a hand cannon, as LobCorp draws it (weapon sprite "Shark": the
snout, the crying eye, the open jaws full of teeth, the rainbow tongues hanging, and a dark canister for the back end).

Takes the head, middle jaw and both tongues of his model at rest (tools/blockbench/dreaming_current.bbmodel), turns them so the
snout points straight ahead (-z), caps the neck with the canister (his texture's can_* swatches), scales it into a 16-unit item
box and writes assets/projectminecraft/models/entity/ecstasy_weapon.bin (DreamingMesh's format, one group), plus a preview
sheet run-tour/gifs/ecstasy_weapon_preview.png. Run: python tools/gen_ecstasy_weapon.py (after gen_dreaming_model.py)
"""
import io, json, math, os, struct, sys
import numpy as np
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import preview_dreaming as P

KEEP = ('head', 'mid_jaw', 'tongue_up', 'tongue_low')
SKIP_CUBES = ('neck_fill', 'jaw_fill', 'hip_fill')
TEX = 256


def M(sx, sy):
    return np.array([0.0, (626 - sy) / 16.0, -(sx - 420) / 16.0])


TIP, NECK = M(525, 150), M(292, 415)
AXIS = TIP - NECK
THETA = math.atan2(AXIS[1], AXIS[2])          # rotating about x by -THETA... solved below so the snout ends on -z
# find the turn about x that puts the snout straight ahead
best = None
for th in (math.atan2(AXIS[1], AXIS[2]), math.atan2(AXIS[1], AXIS[2]) - math.pi):
    c, s = math.cos(th), math.sin(th)
    y2, z2 = AXIS[1] * c - AXIS[2] * s, AXIS[1] * s + AXIS[2] * c
    if abs(y2) < 1e-6 and z2 < 0: best = th
R = np.array([[1, 0, 0], [0, math.cos(best), -math.sin(best)], [0, math.sin(best), math.cos(best)]])
SCALE = 0.6


def to_item(p):
    q = R @ (p - NECK)
    return q * SCALE


def main():
    groups, _ = P.load()
    tex = np.asarray(Image.open(os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft', 'textures', 'entity', 'ecstasy_weapon.png')).convert('RGBA'), np.float32)
    world = P.pose(groups, None, 0)
    sw = json.load(open(os.path.join(HERE, 'blockbench', 'dreaming_swatches.json')))
    quads = []
    for (name, o, r, parent, elems), Mw in zip(groups, world):
        if not name.startswith(KEEP):
            continue
        for e in elems:
            if e['name'] in SKIP_CUBES:
                continue
            f, t = np.array(e['from']), np.array(e['to'])
            for fn, fd in e['faces'].items():
                u1, v1, u2, v2 = fd['uv']
                uvs = [(u1, v1), (u2, v1), (u2, v2), (u1, v2)]
                q = []
                for (cx, cy, cz), (u, v) in zip(P.FACES[fn], uvs):
                    pw = (Mw @ np.r_[[t[0] if cx else f[0], t[1] if cy else f[1], t[2] if cz else f[2]], 1])[:3]
                    q.append((to_item(pw), (u, v)))
                quads.append(q)

    # the canister over the neck, along the gun (item space: before the final shift), and its ring and back cap
    def box(x0, y0, z0, x1, y1, z1, name):
        u1, v1, u2, v2 = sw[name]
        f, t = (x0, y0, z0), (x1, y1, z1)
        for fn in P.FACES:
            q = []
            for (cx, cy, cz), (u, v) in zip(P.FACES[fn], [(u1, v1), (u2, v1), (u2, v2), (u1, v2)]):
                q.append((np.array([t[0] if cx else f[0], t[1] if cy else f[1], t[2] if cz else f[2]]), (u, v)))
            quads.append(q)

    k = SCALE
    # a rounded cylinder from three crossed boxes (z: -0.6 .. 3.2 model px behind the neck), the lip, the ring, the cap, a screw
    for w, h in ((5.4, 3.8), (3.8, 5.4), (4.7, 4.7)):
        box(-w * k, -h * k, -0.6 * k, w * k, h * k, 3.0 * k, 'can_body')
    for w, h in ((5.8, 4.1), (4.1, 5.8), (5.1, 5.1)):
        box(-w * k, -h * k, -1.2 * k, w * k, h * k, -0.6 * k, 'can_lip')
    # the back is the socket the wearer's hand goes into: the ring and the dark cuff are as wide as a forearm (corners too),
    # so the arm sinks into the dark face cleanly (ecstasy_socket.json tells gen_dreaming_gear.py where it is)
    for w, h in ((5.4, 4.0), (4.0, 5.4), (4.8, 4.8)):
        box(-w * k, -h * k, 3.0 * k, w * k, h * k, 3.5 * k, 'can_ring')
    for w, h in ((5.2, 3.9), (3.9, 5.2), (4.7, 4.7)):
        box(-w * k, -h * k, 3.5 * k, w * k, h * k, 4.6 * k, 'can_dark')
    box(5.4 * k, -0.6 * k, 0.6 * k, 5.9 * k, 0.6 * k, 1.8 * k, 'can_screw')
    box(-5.9 * k, -0.6 * k, 0.6 * k, -5.4 * k, 0.6 * k, 1.8 * k, 'can_screw')

    # into the 16-unit item box, centred
    pts = np.array([p for q in quads for p, _ in q])
    lo, hi = pts.min(0), pts.max(0)
    shift = np.array([8, 8, 8]) - (lo + hi) / 2
    json.dump({'axis': [float(shift[0]), float(shift[1])], 'rear': float(4.6 * k + shift[2]), 'front': float(-1.2 * k + shift[2])},
              open(os.path.join(HERE, 'blockbench', 'ecstasy_socket.json'), 'w'), indent=1)
    out = io.BytesIO()
    out.write(struct.pack('>iii', 0x44524D43, 1, 1))
    name = b'gun'
    out.write(struct.pack('>H', len(name)) + name)
    out.write(struct.pack('>i6f', -1, 0, 0, 0, 0, 0, 0))
    out.write(struct.pack('>i', len(quads)))
    for q in quads:
        flat = []
        for p, (u, v) in q:
            pp = p + shift
            flat += [pp[0], pp[1], pp[2], u / TEX, v / TEX]
        out.write(struct.pack('>20f', *flat))
    dst = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'projectminecraft', 'models', 'entity', 'ecstasy_weapon.bin')
    open(dst, 'wb').write(out.getvalue())
    print('quads', len(quads), 'size', np.round(hi - lo, 2), 'item units')

    # a preview: side, three-quarter, front
    def render(yaw, pitch, scale=16):
        W = H = 320
        cam = P.rot([pitch, 0, 0]) @ P.rot([0, yaw, 0])
        img = np.zeros((H, W, 3), np.float32) + 235
        zb = np.full((H, W), 1e9, np.float32)
        TH, TW = tex.shape[:2]
        for q in quads:
            Pc = np.array([cam @ (p + shift - 8) for p, _ in q])
            n = np.cross(Pc[1] - Pc[0], Pc[3] - Pc[0])
            if n[2] >= 0:
                continue
            S = np.c_[W / 2 + Pc[:, 0] * scale, H / 2 - Pc[:, 1] * scale]
            UV = np.array([uv for _, uv in q])
            for tri in ((0, 1, 2), (0, 2, 3)):
                Pt, Ut, Zt = S[list(tri)], UV[list(tri)], Pc[list(tri), 2]
                x0, y0 = np.floor(Pt.min(0)).astype(int)
                x1, y1 = np.ceil(Pt.max(0)).astype(int)
                x0, y0, x1, y1 = max(x0, 0), max(y0, 0), min(x1, W - 1), min(y1, H - 1)
                if x1 < x0 or y1 < y0:
                    continue
                T = np.array([[Pt[0, 0], Pt[1, 0], Pt[2, 0]], [Pt[0, 1], Pt[1, 1], Pt[2, 1]], [1, 1, 1]])
                if abs(np.linalg.det(T)) < 1e-9:
                    continue
                ys, xs = np.mgrid[y0:y1 + 1, x0:x1 + 1]
                B = np.linalg.inv(T) @ np.stack([xs.ravel() + 0.5, ys.ravel() + 0.5, np.ones(xs.size)])
                ins = (B >= -1e-3).all(0)
                if not ins.any():
                    continue
                B = B[:, ins]
                X, Y = xs.ravel()[ins], ys.ravel()[ins]
                z = -(Zt @ B)
                uv = Ut.T @ B
                col = tex[np.clip(uv[1].astype(int), 0, TH - 1), np.clip(uv[0].astype(int), 0, TW - 1)]
                ok = (z < zb[Y, X]) & (col[:, 3] > 10)
                zb[Y[ok], X[ok]] = z[ok]
                img[Y[ok], X[ok]] = col[ok, :3]
        render.mask = zb < 1e9
        return Image.fromarray(img.astype(np.uint8))

    views = [render(90, 0), render(130, 18), render(180, 8), render(250, 18)]
    ref = Image.open(os.path.join(HERE, '..', '_ref', 'dreaming', 'lobcorp', 'ego', 'Sprite_Shark_13137.png')).convert('RGBA')
    refb = Image.new('RGBA', ref.size, (235, 235, 235, 255))
    refb.alpha_composite(ref)
    refb = refb.convert('RGB').resize((320, int(320 * ref.height / ref.width)))
    sheet = Image.new('RGB', (5 * 320, 340), (255, 255, 255))
    d = ImageDraw.Draw(sheet)
    sheet.paste(refb, (0, 20))
    d.text((6, 4), 'LobCorp weapon sprite (reference)', fill=(0, 0, 0))
    for k2, (v, l) in enumerate(zip(views, ['side', 'three-quarter', 'front', 'other side'])):
        sheet.paste(v, ((k2 + 1) * 320, 20))
        d.text(((k2 + 1) * 320 + 6, 4), l, fill=(0, 0, 0))
    sheet.save(os.path.join(HERE, '..', 'run-tour', 'gifs', 'ecstasy_weapon_preview.png'))
    # the inventory icon's source (gen_dreaming_gear.py shrinks it): the side view on clear, tilted muzzle-up
    side = render(90, 0).convert('RGBA')
    side.putalpha(Image.fromarray((render.mask * 255).astype(np.uint8)))
    side.rotate(-35 if True else 0, resample=Image.BICUBIC, expand=True).save(os.path.join(HERE, '..', 'run-tour', 'gifs', 'ecstasy_weapon_icon_src.png'))


main()
