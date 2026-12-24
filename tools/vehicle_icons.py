"""Item icons for the vehicle items, rendered from small 3D models with the same painter as the vehicles.

Each icon is drawn at 8x size with a transparent background, shrunk to 16x16 (Minecraft's item size), cut to a small
palette and given a thin dark outline, so the parts, ammunition and vehicle kits read as pixel art of the vehicles.

    python3 tools/vehicle_icons.py   # writes previews of every icon to /tmp/vehicle_icons/
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageFilter

sys.path.insert(0, os.path.dirname(__file__))
from vehicles3d import (Mesh, box, cbox, lathe, cylinder, tube, bolt_row, wheel, paint_faces, norm,  # noqa: E402
                        rot_matrix)
import vehicle_models as VM  # noqa: E402

SS = 8  # supersampling


def render_icon(parts, tex, size=16, yaw=-38, pitch=26, fov=22, margin=0.06, light=None):
    """parts: [(faces, uvs, 4x4)]. Returns an RGBA PIL image of size x size."""
    W = size * SS
    texarr = np.asarray(tex.convert('RGB'), dtype=np.float64)
    th, tw = texarr.shape[:2]
    tris = []
    for faces, uvs, M in parts:
        for f, uv in zip(faces, uvs):
            pts = [M[:3, :3] @ p + M[:3, 3] for p in f.pts]
            nrm = norm(M[:3, :3] @ f.n)
            for i in range(1, len(pts) - 1):
                tris.append((pts[0], pts[i], pts[i + 1], uv[0], uv[i], uv[i + 1], nrm))
    allp = np.array([p for t in tris for p in t[:3]])
    center = (allp.min(0) + allp.max(0)) / 2
    yr, pr = math.radians(yaw), math.radians(pitch)
    view = np.array([math.sin(yr) * math.cos(pr), math.sin(pr), math.cos(yr) * math.cos(pr)])
    fwd = -view
    right = norm(np.cross(fwd, [0, 1, 0]))
    upv = np.cross(right, fwd)
    # fit the projected extent into the frame (near-orthographic: a long lens far away)
    rel = allp - center
    ext = max(np.abs(rel @ right).max(), np.abs(rel @ upv).max())
    f = math.radians(fov)
    dist = ext / math.tan(f / 2) * (1 + margin) + np.abs(rel @ fwd).max()
    eye = center + view * dist
    fpx = (W / 2) / math.tan(f / 2)
    # re-centre on the projected bounding box
    P = allp - eye
    z = P @ fwd
    sx = (P @ right) / z * fpx
    sy = -(P @ upv) / z * fpx
    ox = -(sx.min() + sx.max()) / 2
    oy = -(sy.min() + sy.max()) / 2
    scale = (W * (1 - 2 * margin)) / max(sx.max() - sx.min(), sy.max() - sy.min())
    zbuf = np.full((W, W), np.inf)
    img = np.zeros((W, W, 3))
    L1 = norm(np.array(light or [-0.35, 1.0, 0.55]))
    L2 = norm(np.array([0.6, 0.25, -0.5]))
    for a, b, c, ua, ub, uc, nrm in tris:
        if np.dot(nrm, eye - a) <= 0:
            continue
        P = np.array([a, b, c]) - eye
        z = P @ fwd
        if (z < 0.05).any():
            continue
        sx = W / 2 + ((P @ right) / z * fpx + ox) * scale
        sy = W / 2 + (-(P @ upv) / z * fpx + oy) * scale
        x0, x1 = int(max(0, math.floor(sx.min()))), int(min(W - 1, math.ceil(sx.max())))
        y0, y1 = int(max(0, math.floor(sy.min()))), int(min(W - 1, math.ceil(sy.max())))
        if x0 > x1 or y0 > y1:
            continue
        gx, gy = np.meshgrid(np.arange(x0, x1 + 1) + 0.5, np.arange(y0, y1 + 1) + 0.5)
        d = (sy[1] - sy[2]) * (sx[0] - sx[2]) + (sx[2] - sx[1]) * (sy[0] - sy[2])
        if abs(d) < 1e-9:
            continue
        w0 = ((sy[1] - sy[2]) * (gx - sx[2]) + (sx[2] - sx[1]) * (gy - sy[2])) / d
        w1 = ((sy[2] - sy[0]) * (gx - sx[2]) + (sx[0] - sx[2]) * (gy - sy[2])) / d
        w2 = 1 - w0 - w1
        inside = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
        if not inside.any():
            continue
        iz = w0 / z[0] + w1 / z[1] + w2 / z[2]
        depth = 1 / iz
        sub = zbuf[y0:y1 + 1, x0:x1 + 1]
        ok = inside & (depth < sub)
        if not ok.any():
            continue
        u = (w0 * ua[0] / z[0] + w1 * ub[0] / z[1] + w2 * uc[0] / z[2]) * depth
        v = (w0 * ua[1] / z[0] + w1 * ub[1] / z[1] + w2 * uc[1] / z[2]) * depth
        tx = np.clip((u * tw).astype(int), 0, tw - 1)
        ty = np.clip((v * th).astype(int), 0, th - 1)
        col = texarr[ty, tx]
        # a touch brighter than the previews: icons sit on dark slots
        shade = 0.55 + 0.5 * max(0, np.dot(nrm, L1)) + 0.2 * max(0, np.dot(nrm, L2))
        sub[ok] = depth[ok]
        img[y0:y1 + 1, x0:x1 + 1][ok] = col[ok] * shade
    alpha = np.isfinite(zbuf).astype(np.float64)
    # edge darkening: pixels next to empty space or a big depth jump get a slight rim, so shapes read at 32 px
    big = Image.fromarray(np.dstack([np.clip(img, 0, 255), alpha * 255]).astype(np.uint8), 'RGBA')
    small = _downsample(big, size)
    return _outline(_posterize(small))


def _downsample(img, size):
    a = np.asarray(img, dtype=np.float64)
    rgb, al = a[..., :3], a[..., 3:4] / 255.0
    pre = rgb * al
    k = a.shape[0] // size
    pre = pre.reshape(size, k, size, k, 3).mean((1, 3))
    al = al.reshape(size, k, size, k, 1).mean((1, 3))
    rgb = np.where(al > 1e-6, pre / np.maximum(al, 1e-6), 0)
    # crisp edges: mostly-covered pixels become solid, the faint fringe goes
    alpha = np.clip((al - 0.18) / 0.5, 0, 1)
    out = np.dstack([np.clip(rgb, 0, 255), alpha * 255]).astype(np.uint8)
    return Image.fromarray(out, 'RGBA')


def _posterize(img, colors=12):
    """Down to a small palette, as hand-made item art has, so a 16 px render reads as pixel art rather than a blur."""
    a = np.asarray(img).copy()
    solid = a[..., 3] > 96
    if solid.sum() < 4:
        return img
    rgb = Image.fromarray(a[..., :3], 'RGB').quantize(colors=colors, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE).convert('RGB')
    q = np.asarray(rgb)
    out = a.copy()
    out[solid, :3] = q[solid]
    out[..., 3] = np.where(solid, 255, 0)
    return Image.fromarray(out, 'RGBA')


def _outline(img, color=(18, 20, 16)):
    a = np.asarray(img).copy()
    solid = a[..., 3] > 96
    grown = np.zeros_like(solid)
    for dy, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
        grown |= np.roll(np.roll(solid, dy, 0), dx, 1)
    ring = grown & ~solid
    a[ring, :3] = color
    a[ring, 3] = 230
    # slightly sharpen the colour inside
    out = Image.fromarray(a, 'RGBA')
    rgb = out.convert('RGB').filter(ImageFilter.UnsharpMask(radius=0.6, percent=60, threshold=2))
    res = np.asarray(rgb).copy()
    final = np.dstack([res, a[..., 3]])
    final[ring, :3] = color
    return Image.fromarray(final.astype(np.uint8), 'RGBA')


def _one(mesh, scheme='olive', seed=7, **kw):
    faces = mesh.faces
    tex, uvs = paint_faces(faces, scheme, seed=seed)
    return render_icon([(faces, uvs, np.eye(4))], tex, **kw)


# ------------------------------------------------------------------------------------------------- the part models
def armour_plate():
    m = Mesh()
    m.add(cbox(-0.5, 0, -0.34, 0.5, 0.13, 0.34, 'armor', b=0.035))
    for z in (-0.27, 0.27):
        m.add(bolt_row((-0.42, 0.13, z), (0.42, 0.13, z), 6, (0, 1, 0), r=0.024, h=0.02))
    for x in (-0.42, 0.42):
        m.add(bolt_row((x, 0.13, -0.17), (x, 0.13, 0.17), 3, (0, 1, 0), r=0.024, h=0.02))
    # a lifting lug and a stencilled band
    m.add(cbox(-0.06, 0.13, -0.04, 0.06, 0.2, 0.04, 'metal', b=0.012))
    m.add(box(-0.32, 0.131, 0.05, 0.12, 0.133, 0.12, 'decal'))
    return m


def diesel_engine():
    m = Mesh()
    m.add(cbox(-0.24, 0.08, -0.42, 0.24, 0.42, 0.42, 'dark', b=0.03))  # block
    m.add(cbox(-0.3, 0.0, -0.36, 0.3, 0.1, 0.36, 'metal', b=0.02))  # sump
    for i in range(6):  # cylinder heads
        z = -0.34 + i * 0.136
        m.add(cbox(-0.17, 0.42, z, 0.17, 0.53, z + 0.11, 'paint', b=0.015))
        m.add(cylinder((0.0, 0.53, z + 0.055), 'y', 0.025, 0.03, 'bolt', segs=8))
    # exhaust manifold and turbo on the left side
    m.add(tube([(0.25, 0.36, -0.32), (0.3, 0.36, -0.32), (0.3, 0.36, 0.3), (0.3, 0.52, 0.42)], 0.035, 'exhaust'))
    m.add(lathe([(0.0, 0.0), (0.1, 0.0), (0.12, 0.06), (0.1, 0.14), (0.0, 0.14)], 'x', (0.3, 0.55, 0.42), 'metal', segs=14))
    # fan pulley and belt at the front, oil filter, intake on the right
    m.add(lathe([(0.0, 0.0), (0.14, 0.0), (0.14, 0.05), (0.0, 0.05)], 'z', (0.0, 0.25, 0.42), 'metal', segs=18))
    m.add(cylinder((0.0, 0.25, 0.47), 'z', 0.05, 0.04, 'bolt', segs=10))
    m.add(cylinder((-0.27, 0.18, 0.1), 'x', 0.06, -0.12, 'red', segs=12))
    m.add(tube([(-0.2, 0.47, 0.35), (-0.3, 0.5, 0.35), (-0.3, 0.5, -0.2)], 0.045, 'rubber'))
    return m


def track_assembly():
    m = Mesh()
    link = VM.track_link()
    # a flat run of shoes (pads down) wrapping up over the sprocket at the back
    for i in range(6):
        m.add(link.transformed(move=(0, 0.0, -0.75 + i * 0.3)))
    for k, a in enumerate((35, 75, 115)):
        R = rot_matrix('x', a)
        c, s_ = math.cos(math.radians(a)), math.sin(math.radians(a))
        m.add(link.transformed(R, move=(0, 0.38 - 0.38 * c, -0.95 - 0.38 * s_ + 0.08)))
    m.add(VM.sprocket(r=0.34, width=0.5).transformed(move=(0, 0.38, -0.95)))
    return m


def offroad_wheel():
    return wheel(0.46, 0.34, offroad=True)


def turret_ring():
    m = Mesh()
    m.add(lathe([(0.62, 0.0), (0.62, 0.1), (0.54, 0.1), (0.54, 0.0)], 'y', (0, 0, 0), 'metal', segs=36, cap_start=False,
                cap_end=False))
    m.add(lathe([(0.54, 0.0), (0.54, 0.1)], 'y', (0, 0, 0), 'metal', segs=36, flip=True, cap_start=False, cap_end=False))
    m.add(lathe([(0.66, 0.1), (0.66, 0.15), (0.5, 0.15), (0.5, 0.1)], 'y', (0, 0, 0), 'paint', segs=36, cap_start=False,
                cap_end=False))
    m.add(lathe([(0.66, 0.1), (0.5, 0.1)], 'y', (0, 0, 0), 'paint', segs=36, cap_start=False, cap_end=False))
    for k in range(30):  # gear teeth inside the ring
        a = 2 * math.pi * k / 30
        c, s = math.cos(a), math.sin(a)
        R = rot_matrix('y', -math.degrees(a))
        m.add(box(-0.018, 0.0, -0.035, 0.018, 0.08, 0.0, 'gun').transformed(R, move=(c * 0.54, 0.01, s * 0.54)))
    for k in range(12):
        a = 2 * math.pi * (k + 0.5) / 12
        m.add(cylinder((math.cos(a) * 0.58, 0.15, math.sin(a) * 0.58), 'y', 0.02, 0.02, 'bolt', segs=6))
    return m


def tank_cannon():
    m = Mesh()
    m.add(lathe([(0.0, 0.0), (0.1, 0.0), (0.1, 0.5), (0.085, 0.56), (0.085, 0.95), (0.13, 0.97), (0.13, 1.25),
                 (0.085, 1.27), (0.078, 1.75), (0.105, 1.77), (0.105, 1.9), (0.05, 1.9)], 'z', (0, 0, 0), 'barrel', segs=16,
                mats=['barrel', 'barrel', 'barrel', 'barrel', 'barrel', 'paint', 'barrel', 'barrel', 'barrel', 'dark', 'dark']))
    m.add(cbox(-0.2, -0.2, -0.65, 0.2, 0.2, 0.05, 'gun', b=0.03))  # breech
    m.add(cbox(-0.24, -0.08, -0.3, -0.2, 0.08, 0.0, 'metal', b=0.01))
    m.add(cbox(0.2, -0.12, -0.5, 0.27, 0.06, -0.1, 'metal', b=0.01))
    m.add(cylinder((0.0, 0.14, -0.6), 'z', 0.045, 0.6, 'chrome', segs=10))  # recoil cylinders
    m.add(cylinder((0.0, -0.14, -0.6), 'z', 0.045, 0.6, 'chrome', segs=10))
    return m


def autocannon():
    m = Mesh()
    m.add(lathe([(0.0, 0.0), (0.06, 0.0), (0.06, 0.8), (0.08, 0.82), (0.08, 0.98), (0.04, 0.98)], 'z', (0, 0, 0.3),
                'barrel', segs=14))
    m.add(cbox(-0.14, -0.13, -0.45, 0.14, 0.13, 0.32, 'gun', b=0.025))
    m.add(cbox(0.14, -0.06, -0.3, 0.3, 0.1, 0.1, 'metal', b=0.015))  # feed chute
    m.add(VM.ammo_can('paint', w=0.22, h=0.24, l=0.36).transformed(move=(0.42, -0.2, -0.1)))
    m.add(cylinder((0.0, 0.13, -0.2), 'y', 0.03, 0.05, 'bolt', segs=8))
    return m


def heavy_mg():
    return VM.mg_heavy(1.25)


def fire_control_computer():
    m = Mesh()
    m.add(cbox(-0.32, 0, -0.22, 0.32, 0.42, 0.22, 'dark', b=0.03))
    m.add(box(-0.24, 0.12, 0.221, 0.06, 0.34, 0.223, 'lens'))  # screen
    for i in range(3):
        m.add(cylinder((0.14 + i * 0.06, 0.3, 0.222), 'z', 0.018, 0.02, 'redlens' if i == 0 else 'amberlens', segs=8))
    for i in range(4):
        m.add(box(0.1 + i * 0.05, 0.12, 0.222, 0.135 + i * 0.05, 0.16, 0.235, 'metal'))
    m.add(lathe([(0.0, 0.0), (0.09, 0.0), (0.09, 0.14), (0.07, 0.16), (0.0, 0.16)], 'y', (-0.1, 0.42, -0.05), 'gun', segs=14))
    m.add(box(-0.16, 0.5, 0.03, -0.04, 0.56, 0.035, 'optic'))
    for x in (-0.34, 0.34):
        m.add(tube([(x, 0.08, -0.12), (x * 1.12, 0.08, -0.12), (x * 1.12, 0.34, -0.12), (x, 0.34, -0.12)], 0.016, 'metal'))
    return m


def _shell(r, case_len, proj_len, band=True):
    prof = [(0.0, 0.0), (r * 1.08, 0.0), (r * 1.08, 0.03), (r, 0.04), (r, case_len)]
    mats = ['brass', 'brass', 'brass', 'brass']
    if band:
        prof += [(r * 1.02, case_len), (r * 1.02, case_len + r * 0.4)]
        mats += ['red', 'red']
    prof += [(r * 0.98, case_len + r * 0.42), (r * 0.6, case_len + proj_len * 0.75), (0.0, case_len + proj_len)]
    mats += ['gun', 'gun', 'gun']
    return lathe(prof, 'y', (0, 0, 0), 'brass', segs=16, mats=mats[:len(prof) - 1])


def tank_shell():
    return _shell(0.1, 0.6, 0.42)


def autocannon_rounds():
    m = Mesh()
    for i, x in enumerate((-0.16, 0.0, 0.16)):
        m.add(_shell(0.055, 0.32, 0.2).transformed(move=(x, 0, 0.04 * (i - 1))))
    m.add(box(-0.24, 0.12, -0.02, 0.24, 0.16, 0.02, 'metal'))
    return m


def hmg_belt():
    m = Mesh()
    rnd = _shell(0.03, 0.18, 0.12, band=False)
    for i in range(8):
        a = (i - 3.5) * 0.08
        R = rot_matrix('x', 90)
        x = (i - 3.5) * 0.085
        m.add(rnd.transformed(R, move=(x, 0.06 * math.cos(a * 3), 0.0)))
        m.add(box(x - 0.03, 0.03 * math.cos(a * 3) + 0.0, 0.02, x + 0.03, 0.06 * math.cos(a * 3) + 0.02, 0.09, 'metal'))
    return m


def vehicle_repair_kit():
    m = Mesh()
    m.add(cbox(-0.36, 0, -0.18, 0.36, 0.3, 0.18, 'red', b=0.025))
    m.add(box(-0.37, 0.24, -0.185, 0.37, 0.25, 0.185, 'dark'))
    m.add(tube([(-0.14, 0.3, 0), (-0.14, 0.4, 0), (0.14, 0.4, 0), (0.14, 0.3, 0)], 0.022, 'black'))
    for x in (-0.26, 0.26):
        m.add(box(x - 0.03, 0.2, 0.18, x + 0.03, 0.28, 0.2, 'chrome'))
    # a wrench lying on the lid
    m.add(box(-0.3, 0.3, -0.06, 0.18, 0.33, -0.01, 'chrome'))
    m.add(cylinder((0.24, 0.3, -0.035), 'y', 0.07, 0.03, 'chrome', segs=12))
    m.add(box(0.26, 0.3, -0.06, 0.33, 0.335, -0.01, 'red'))
    return m


def fuel_canister():
    return VM.jerrycan('jerrycan')


def _diag(mesh):
    """A long gun laid on the icon's diagonal, breech at the bottom left and muzzle at the top right, as tools are."""
    return mesh.transformed(rot=rot_matrix('x', -40) @ rot_matrix('y', 180))


PART_ICONS = {
    'armour_plate': (armour_plate, 'olive', dict(pitch=34)),
    'diesel_engine': (diesel_engine, 'olive', {}),
    'track_assembly': (track_assembly, 'olive', dict(yaw=-55, pitch=30)),
    'offroad_wheel': (offroad_wheel, 'olive', dict(yaw=-62, pitch=12)),
    'turret_ring': (turret_ring, 'olive', dict(pitch=40)),
    'tank_cannon': (lambda: _diag(tank_cannon()), 'olive', dict(yaw=-62, pitch=24)),
    'autocannon': (lambda: _diag(autocannon()), 'olive', dict(yaw=-58, pitch=26)),
    'heavy_mg': (lambda: _diag(heavy_mg()), 'olive', dict(yaw=-55, pitch=18)),
    'fire_control_computer': (fire_control_computer, 'olive', dict(yaw=-25)),
    'tank_shell': (tank_shell, 'olive', dict(pitch=14, yaw=-20)),
    'autocannon_rounds': (autocannon_rounds, 'olive', dict(pitch=18, yaw=-20)),
    'hmg_belt': (hmg_belt, 'olive', dict(pitch=30, yaw=-30)),
    'vehicle_repair_kit': (vehicle_repair_kit, 'olive', {}),
    'fuel_canister': (fuel_canister, 'olive', dict(yaw=-50)),
}


def part_icon(name):
    fn, scheme, kw = PART_ICONS[name]
    return _one(fn(), scheme, **kw)


_KIT_CACHE = {}


def kit_icon(vid):
    """The whole vehicle, for its kit item."""
    if vid in _KIT_CACHE:
        return _KIT_CACHE[vid]
    import build_vehicles as BV
    v = getattr(VM, 'build_' + ('tank' if vid == 'battle_tank' else vid))()
    faces_by = BV.collect(v)
    allf = [f for _, mesh in faces_by for f in mesh.faces]
    import zlib
    tex, uvs = paint_faces(allf, v['scheme'], seed=zlib.crc32(vid.encode()) % 1000)
    face_uvs = {}
    i = 0
    for key, mesh in faces_by:
        face_uvs[key] = uvs[i:i + len(mesh.faces)]
        i += len(mesh.faces)
    parts = BV.assemble(v, face_uvs)
    img = render_icon(parts, tex, yaw=-40, pitch=24, margin=0.03)
    _KIT_CACHE[vid] = img
    return img


if __name__ == '__main__':
    out = '/tmp/vehicle_icons'
    os.makedirs(out, exist_ok=True)
    names = list(PART_ICONS) + ['kit:' + v for v in ('technical', 'utility_truck', 'apc', 'battle_tank')]
    sheet = Image.new('RGBA', (len(names) * 34 * 4, 34 * 4), (60, 60, 60, 255))
    for i, n in enumerate(names):
        img = kit_icon(n[4:]) if n.startswith('kit:') else part_icon(n)
        img.save(os.path.join(out, n.replace(':', '_') + '.png'))
        sheet.alpha_composite(img.resize((128, 128), Image.NEAREST), (i * 136 + 4, 4))
    sheet.save(os.path.join(out, 'sheet.png'))
    print('wrote', len(names))
