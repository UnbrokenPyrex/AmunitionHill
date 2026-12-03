"""
Bedrock geometry helpers for TaCZ gun models: world-space cube corners (bone and cube rotations applied) and a small
software renderer (z-buffer, textured faces, simple lighting) used for inventory icons, HUD silhouettes and previews.

Coordinates are Bedrock model space: x across the gun, y up, z along it (the muzzle points to -z).
A Bedrock rotation [rx, ry, rz] (degrees) about a pivot is applied as Rz(-rz) * Ry(ry) * Rx(-rx) (Blockbench's convention,
checked by rendering TaCZ's own models against TaCZ's own icons).
"""
import math

import numpy as np
from PIL import Image


def _plain(r):
    if not r:
        return np.eye(3)
    rx, ry, rz = (math.radians(a) for a in r)
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    mx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    my = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    mz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return mz @ my @ mx


def rot_matrix(r):
    """Bedrock bone/cube rotation."""
    if not r:
        return np.eye(3)
    return _plain([-r[0], r[1], -r[2]])


class Transform:
    """p -> M p + t"""

    def __init__(self, m=None, t=None):
        self.m = np.eye(3) if m is None else m
        self.t = np.zeros(3) if t is None else t

    def then(self, other):
        """apply self first, then other"""
        return Transform(other.m @ self.m, other.m @ self.t + other.t)

    def apply(self, pts):
        return pts @ self.m.T + self.t


def about(pivot, rotation):
    if not rotation or not any(rotation):
        return Transform()
    p = np.array(pivot or [0, 0, 0], dtype=float)
    m = rot_matrix(rotation)
    return Transform(m, p - m @ p)


def bone_transforms(bones):
    by = {b['name']: b for b in bones}
    cache = {}

    def get(name):
        if name in cache:
            return cache[name]
        b = by[name]
        t = about(b.get('pivot'), b.get('rotation'))
        if b.get('parent') in by:
            t = t.then(get(b['parent']))
        cache[name] = t
        return t
    for b in bones:
        get(b['name'])
    return cache


# face name -> (corner indices of the unit box in texture order: top-left, top-right, bottom-right, bottom-left), normal
# unit box corner i = (x, y, z) bits: x = i & 1, y = (i >> 1) & 1, z = (i >> 2) & 1
FACES = {
    'north': ((3, 2, 0, 1), (0, 0, -1)),   # seen from -z: +x on the left
    'south': ((6, 7, 5, 4), (0, 0, 1)),    # seen from +z: -x on the left
    'east': ((7, 3, 1, 5), (1, 0, 0)),     # seen from +x: +z on the left
    'west': ((2, 6, 4, 0), (-1, 0, 0)),    # seen from -x: -z on the left
    'up': ((2, 3, 7, 6), (0, 1, 0)),       # seen from above, north at the top
    'down': ((4, 5, 1, 0), (0, -1, 0)),    # seen from below, south at the top
}


def box_corners(origin, size, inflate=0.0):
    o = np.array(origin, dtype=float) - inflate
    s = np.array(size, dtype=float) + 2 * inflate
    return np.array([[o[0] + s[0] * (i & 1), o[1] + s[1] * ((i >> 1) & 1), o[2] + s[2] * ((i >> 2) & 1)] for i in range(8)])


def world_cubes(bones, include=lambda name: True):
    """[(bone name, cube, corners (8x3) in model space)] for every cube of an included bone."""
    tr = bone_transforms(bones)
    out = []
    for b in bones:
        if not include(b['name']):
            continue
        for c in b.get('cubes', []):
            pts = box_corners(c['origin'], c['size'], c.get('inflate', 0.0))
            if c.get('rotation'):
                pts = about(c.get('pivot'), c['rotation']).apply(pts)
            out.append((b['name'], c, tr[b['name']].apply(pts)))
    return out


def ancestors(bones, name):
    by = {b['name']: b for b in bones}
    out = []
    while name in by and by[name].get('parent'):
        name = by[name]['parent']
        out.append(name)
    return out


# ------------------------------------------------------------------------------------------------ rendering
def view_matrix(yaw, pitch, roll=0.0):
    """Rotation that turns model space into view space (x right, y up, z towards the viewer)."""
    return _plain([0, 0, roll]) @ _plain([pitch, 0, 0]) @ _plain([0, yaw, 0])


def render(bones, tex, view, size, include=lambda n: True, light=(0.4, 0.8, 0.6), margin=0.06, ambient=0.55,
           illuminated=lambda n: n.endswith('_illuminated'), fit=None, supersample=3, uv_scale=1.0):
    """Renders the model with the given view rotation into an RGBA image of `size` (w, h).
    `tex` is a PIL RGBA image; UVs are in texture_width units scaled to the image."""
    W, H = size[0] * supersample, size[1] * supersample
    cubes = world_cubes(bones, include)
    if not cubes:
        return Image.new('RGBA', size, (0, 0, 0, 0))
    texa = np.asarray(tex.convert('RGBA')).astype(np.float32)
    th, tw = texa.shape[:2]
    uscale = uv_scale
    allpts = np.concatenate([c[2] for c in cubes]) @ view.T
    lo, hi = allpts.min(0), allpts.max(0)
    if fit is not None:
        lo, hi = fit
    span = max((hi[0] - lo[0]) / (1 - 2 * margin), (hi[1] - lo[1]) / (1 - 2 * margin) * W / H) or 1.0
    scale = W / span
    cx, cy = (lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2
    color = np.zeros((H, W, 4), np.float32)
    depth = np.full((H, W), -1e9, np.float32)
    L = np.array(light, dtype=float)
    L /= np.linalg.norm(L)
    for bone, cube, pts in cubes:
        uv = cube.get('uv')
        if not isinstance(uv, dict):
            continue
        vp = pts @ view.T
        sx = (vp[:, 0] - cx) * scale + W / 2
        sy = H / 2 - (vp[:, 1] - cy) * scale
        sz = vp[:, 2]
        glow = illuminated(bone)
        for face, (idx, _n) in FACES.items():
            f = uv.get(face)
            if not f:
                continue
            p = [np.array([sx[i], sy[i], sz[i]]) for i in idx]
            e1, e2 = p[1] - p[0], p[3] - p[0]
            # world normal for lighting
            w = [pts[i] for i in idx]
            nrm = np.cross(w[1] - w[0], w[3] - w[0])
            nl = np.linalg.norm(nrm)
            shade = 1.0 if glow else (ambient + (1 - ambient) * max(0.0, float(-(nrm / nl) @ L)) if nl > 1e-9 else ambient)
            x0, x1 = int(max(0, math.floor(min(q[0] for q in p)))), int(min(W - 1, math.ceil(max(q[0] for q in p))))
            y0, y1 = int(max(0, math.floor(min(q[1] for q in p)))), int(min(H - 1, math.ceil(max(q[1] for q in p))))
            if x1 < x0 or y1 < y0:
                continue
            det = e1[0] * e2[1] - e1[1] * e2[0]
            if abs(det) < 1e-9:
                continue
            ys, xs = np.mgrid[y0:y1 + 1, x0:x1 + 1]
            dx, dy = xs + 0.5 - p[0][0], ys + 0.5 - p[0][1]
            a = (dx * e2[1] - dy * e2[0]) / det
            bb = (e1[0] * dy - e1[1] * dx) / det
            inside = (a >= 0) & (a <= 1) & (bb >= 0) & (bb <= 1)
            if not inside.any():
                continue
            z = p[0][2] + a * e1[2] + bb * e2[2]
            u0, v0 = f['uv']
            us, vs = f.get('uv_size', [0, 0])
            tu = ((u0 + a * us) * uscale).astype(int).clip(0, tw - 1)
            tv = ((v0 + bb * vs) * uscale).astype(int).clip(0, th - 1)
            texel = texa[tv, tu]
            ok = inside & (texel[..., 3] > 8) & (z > depth[y0:y1 + 1, x0:x1 + 1])
            if not ok.any():
                continue
            rgb = texel[..., :3] * shade
            region = color[y0:y1 + 1, x0:x1 + 1]
            region[ok, :3] = rgb[ok]
            region[ok, 3] = 255
            depth[y0:y1 + 1, x0:x1 + 1][ok] = z[ok]
    img = Image.fromarray(color.clip(0, 255).astype(np.uint8), 'RGBA')
    return img.resize(size, Image.LANCZOS) if supersample > 1 else img
