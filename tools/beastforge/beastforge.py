"""The beast forge: turns a free (CC0) animated low-poly model (.glb) into a Minecraft-style GeckoLib entity - a Bedrock
geometry of 1-pixel voxels merged into boxes, one texel per pixel painted from the model's own colours, and Bedrock
animations converted from the model's own (walk, attack, death...).

Bones: a rigid model's parts (Kenney's characters: head, torso, arms, legs) or a skinned model's joints (Quaternius's:
the fingers folded into the hands). Each voxel goes to the bone that moves it.

Coordinates: glTF is y up, facing +z; Bedrock (as GeckoLib reads it, mirrored in x) faces -z. A point (x, y, z) of the
model becomes (x, y, -z) here, which GeckoLib's own mirror turns back into the model as drawn.
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image
from scipy import ndimage as ndi
from scipy.spatial.transform import Rotation

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gltf as GL  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
S = np.diag([1.0, 1.0, -1.0])

# GeckoLib's own face layout (derived from its BakedModelFactory / GeoQuad): for each face, the unit-box corners (bits
# x | y << 1 | z << 2, Bedrock space) at the texture's top-left, top-right, bottom-right and bottom-left, and the normal.
FACES = {
    'west': ((3, 7, 5, 1), (1, 0, 0)),
    'east': ((6, 2, 0, 4), (-1, 0, 0)),
    'north': ((2, 3, 1, 0), (0, 0, -1)),
    'south': ((7, 6, 4, 5), (0, 0, 1)),
    'up': ((6, 7, 3, 2), (0, 1, 0)),
    'down': ((0, 1, 5, 4), (0, -1, 0)),
}
DIRS = {'west': (0, 1), 'east': (0, -1), 'up': (1, 1), 'down': (1, -1), 'south': (2, 1), 'north': (2, -1)}


def corner(origin, size, i):
    return np.array([origin[0] + size[0] * (i & 1), origin[1] + size[1] * ((i >> 1) & 1), origin[2] + size[2] * ((i >> 2) & 1)])


# ----------------------------------------------------------------------------------------------------------- loading
class Source:
    """The model in its rest pose: triangles (Bedrock pixels), each with its bone; bones with pivots and parents."""

    def __init__(self, path, height, keep=(), min_verts=12, drop=(), merge=None, yaw=0.0, splits=None, fold_static=True):
        self.g = g = GL.Gltf(path)
        self.rest = g.globals()
        self.skinned = any('skin' in g.nodes[i] for i in g.mesh_nodes())
        tris, bone_of, cols_uv = [], [], []
        vert_bone_counts = {}
        merge = merge or {}
        self.mesh_parts = []
        for mn in g.mesh_nodes():
            if g.names[mn] in drop:
                continue
            node = g.nodes[mn]
            for p in g.primitives(mn):
                pos = p['pos']
                if 'skin' in node:
                    skin = g.j['skins'][node['skin']]
                    joints = skin['joints']
                    ibm = g.acc(skin['inverseBindMatrices']).reshape(-1, 4, 4).transpose(0, 2, 1)
                    w = p['weights']
                    jj = p['joints']
                    world = np.zeros((len(pos), 3))
                    hom = np.c_[pos, np.ones(len(pos))]
                    for k in range(jj.shape[1]):
                        mats = np.stack([self.rest[joints[j]] @ ibm[j] for j in range(len(joints))])
                        m = mats[jj[:, k]]
                        world += w[:, k:k + 1] * np.einsum('nij,nj->ni', m, hom)[:, :3]
                    vb = np.array([joints[j] for j in jj[np.arange(len(jj)), np.argmax(w, axis=1)]])
                else:
                    world = (self.rest[mn] @ np.c_[pos, np.ones(len(pos))].T).T[:, :3]
                    vb = np.full(len(pos), mn)
                col, tex = g.material(p['material'])
                idx = p['idx'].reshape(-1, 3)
                for a, b, c in idx:
                    tris.append(world[[a, b, c]])
                    # the bone a triangle moves with: the one most of its corners follow
                    bs = [vb[a], vb[b], vb[c]]
                    bone_of.append(max(set(bs), key=bs.count))
                    uvs = p['uv'][[a, b, c]] if p['uv'] is not None else None
                    vc = p['col'][[a, b, c]] if p['col'] is not None else None
                    cols_uv.append((col, tex, uvs, vc))
                for v in vb:
                    vert_bone_counts[v] = vert_bone_counts.get(v, 0) + 1
        tris = np.array(tris) @ S.T
        if yaw:
            ry = Rotation.from_euler('y', yaw, degrees=True).as_matrix()
            tris = tris @ ry.T
            self.yaw_m = ry
        else:
            self.yaw_m = np.eye(3)
        lo, hi = tris.reshape(-1, 3).min(0), tris.reshape(-1, 3).max(0)
        self.k = height / (hi[1] - lo[1])
        self.off = np.array([(lo[0] + hi[0]) / 2, lo[1], (lo[2] + hi[2]) / 2])
        self.tris = (tris - self.off) * self.k
        self.cols = cols_uv
        # bones: kept nodes (rigid parts and their ancestors; joints that move enough of the mesh)
        if self.skinned:
            kept = {b for b, n in vert_bone_counts.items() if n >= min_verts} | {i for i, nm in enumerate(g.names) if nm in keep}
        else:
            kept = set(vert_bone_counts)
        for nm, into in merge.items():
            if nm in g.names:
                kept.discard(g.names.index(nm))
        # every ancestor of a kept node that is animated is kept too (a rigid model's "root" bobs the whole body)
        animated = set()
        for a in g.j.get('animations', []):
            for ch in a['channels']:
                if 'node' in ch['target']:
                    animated.add(ch['target']['node'])
        for b in list(kept):
            p = g.parent.get(b)
            while p is not None:
                if p in animated and (not self.skinned or p in kept or g.names[p].lower() in ('root', 'hips', 'pelvis')):
                    kept.add(p)
                p = g.parent.get(p)
        self.kept = kept

        def up(n):
            while n is not None and n not in kept:
                n = g.parent.get(n)
            return n
        self.bone_of = np.array([up(b) if up(b) is not None else -1 for b in bone_of])
        self.synth = {}
        if not self.skinned and fold_static and not g.j.get('animations'):
            # a model with no rig: all its parts are one body (its parts are only its colours)
            body = 100000
            self.synth[body] = ('body', None, np.array([0.0, (self.tris[..., 1].max()) * 0.5, 0.0]))
            self.bone_of[:] = body
        if splits:
            for si, (nm, test, pivot, parent) in enumerate(splits):
                sid = 100001 + si
                self.synth[sid] = (nm, parent, np.array(pivot, float))
                cen = self.tris.mean(1)
                self.bone_of[np.array([test(c) for c in cen])] = sid
        # a bone's pivot: its node's rest position
        self.pivot = {b: self.to_px(self.rest[b][:3, 3]) for b in kept}
        self.parent = {b: up(g.parent.get(b)) for b in kept}
        for sid, (nm, parent, pivot) in self.synth.items():
            self.pivot[sid] = pivot
            self.parent[sid] = next((k for k, v in self.synth.items() if v[0] == parent), None) if parent else None
        if self.synth:
            self.kept = (set(self.kept) if not (not self.skinned and fold_static and not g.j.get('animations')) else set()) | set(self.synth)

    def to_px(self, p):
        return ((self.yaw_m @ (S @ np.asarray(p, float))) - self.off) * self.k

    def color_at(self, ti, bary):
        col, tex, uvs, vc = self.cols[ti]
        c = np.array(col, float)
        if vc is not None:
            v = bary @ vc
            c = c * (v if len(v) == 4 else np.r_[v, 1.0])
        if tex is not None and uvs is not None:
            uv = bary @ uvs
            h, w = tex.shape[:2]
            x = int(np.clip(np.floor((uv[0] % 1.0) * w), 0, w - 1))
            y = int(np.clip(np.floor((uv[1] % 1.0) * h), 0, h - 1))
            c = c * tex[y, x]
        return c


# ----------------------------------------------------------------------------------------------------------- voxels
def voxelise(src, q):
    """Voxel grid (q pixels a voxel): bone index and colour per voxel, solid inside."""
    pts = src.tris.reshape(-1, 3)
    lo = np.floor(pts.min(0) / q) * q - q
    hi = np.ceil(pts.max(0) / q) * q + q
    n = np.ceil((hi - lo) / q).astype(int) + 1
    surf = np.zeros(n, bool)
    sb = np.full(n, -1, int)
    sc = np.zeros(tuple(n) + (4,))
    cnt = np.zeros(n, int)
    step = q * 0.35
    for ti, t in enumerate(src.tris):
        a, b, c = t
        la = max(np.linalg.norm(b - a), np.linalg.norm(c - a), np.linalg.norm(c - b))
        m = max(1, int(math.ceil(la / step)))
        us, vs = np.meshgrid(np.arange(m + 1), np.arange(m + 1))
        keep = us + vs <= m
        u = us[keep] / m
        v = vs[keep] / m
        w = 1 - u - v
        bary = np.stack([w, u, v], 1)
        p = bary @ t
        ijk = np.floor((p - lo) / q).astype(int)
        ijk = np.clip(ijk, 0, n - 1)
        col = src.color_at(ti, np.array([1 / 3, 1 / 3, 1 / 3]))
        # colour per sample (textured models vary across a triangle)
        if src.cols[ti][1] is not None and len(bary) > 1:
            cols = np.array([src.color_at(ti, bb) for bb in bary[:: max(1, len(bary) // 24)]])
            col = cols.mean(0)
            for (i, j, k), bb in zip(ijk, bary):
                c_ = src.color_at(ti, bb)
                surf[i, j, k] = True
                sb[i, j, k] = src.bone_of[ti]
                sc[i, j, k] += c_
                cnt[i, j, k] += 1
            continue
        for i, j, k in ijk:
            surf[i, j, k] = True
            sb[i, j, k] = src.bone_of[ti]
            sc[i, j, k] += col
            cnt[i, j, k] += 1
    sc[cnt > 0] /= cnt[cnt > 0][:, None]
    solid = ndi.binary_fill_holes(surf)
    # every voxel takes the bone and colour of the nearest surface voxel
    _, (ii, jj, kk) = ndi.distance_transform_edt(~surf, return_indices=True)
    bone = np.where(solid, sb[ii, jj, kk], -1)
    col = sc[ii, jj, kk]
    return lo, q, bone, col


def greedy(mask):
    """Boxes (i0, j0, k0, i1, j1, k1) exclusive covering a 3D mask."""
    m = mask.copy()
    boxes = []
    nx, ny, nz = m.shape
    for i in range(nx):
        for j in range(ny):
            for k in range(nz):
                if not m[i, j, k]:
                    continue
                k1 = k
                while k1 + 1 < nz and m[i, j, k1 + 1]:
                    k1 += 1
                j1 = j
                while j1 + 1 < ny and m[i, j1 + 1, k:k1 + 1].all():
                    j1 += 1
                i1 = i
                while i1 + 1 < nx and m[i1 + 1, j:j1 + 1, k:k1 + 1].all():
                    i1 += 1
                m[i:i1 + 1, j:j1 + 1, k:k1 + 1] = False
                boxes.append((i, j, k, i1 + 1, j1 + 1, k1 + 1))
    return boxes


class Atlas:
    def __init__(self):
        self.items = []

    def add(self, w, h, key):
        self.items.append((w, h, key))

    def pack(self, width=None):
        items = sorted(self.items, key=lambda t: (-t[1], -t[0]))
        area = sum(w * h for w, h, _ in items)
        width = width or max(32, 1 << int(math.ceil(math.log2(max(16, math.sqrt(area * 1.25))))))
        width = max(width, max(w for w, _, _ in items))
        x = y = rowh = 0
        out = {}
        for w, h, key in items:
            if x + w > width:
                x, y, rowh = 0, y + rowh, 0
            out[key] = (x, y)
            x += w
            rowh = max(rowh, h)
        height = y + rowh
        hp = 1 << int(math.ceil(math.log2(max(16, height))))
        return out, width, hp


def shade(rgb, face, rnd):
    """A Minecraft-ish texel: the model's colour, a touch of per-texel noise, faces lit a little differently."""
    light = {'up': 1.06, 'down': 0.82, 'north': 0.97, 'south': 0.97, 'east': 0.92, 'west': 0.92}[face]
    c = np.clip(rgb[:3] * light * (0.94 + 0.12 * rnd), 0, 1)
    return (c * 255).astype(np.uint8)


def hash3(i, j, k, s=0):
    v = (int(i) * 73856093) ^ (int(j) * 19349663) ^ (int(k) * 83492791) ^ (s * 2654435761)
    return ((v & 0xFFFFFFFF) * 2654435761 & 0xFFFFFFFF) / 4294967295.0


# ----------------------------------------------------------------------------------------------------------- build
def build(name, src, q=1.0, palette=None):
    """Geometry (dict), texture (Image), bone names (node -> bone name)."""
    lo, q, bone, col = voxelise(src, q)
    if palette:
        col = palette(col)
    g = src.g
    used = sorted(set(int(b) for b in np.unique(bone) if b >= 0) | set(src.kept))
    names = {}
    for b in used:
        raw = src.synth[b][0] if b in src.synth else g.names[b]
        nm = ''.join(ch if ch.isalnum() else '_' for ch in raw.lower()) or f'b{b}'
        while nm in names.values():
            nm += '_'
        names[b] = nm
    occ = bone >= 0
    atlas = Atlas()
    plan = []
    for b in used:
        for box in greedy(bone == b):
            i0, j0, k0, i1, j1, k1 = box
            origin = lo + np.array([i0, j0, k0]) * q
            size = np.array([i1 - i0, j1 - j0, k1 - k0]) * q
            faces = {}
            for f, (axis, sgn) in DIRS.items():
                # skip a face buried in the same bone (it never shows); faces against another bone stay (it moves)
                sl = [slice(i0, i1), slice(j0, j1), slice(k0, k1)]
                nb = (i1 if axis == 0 else j1 if axis == 1 else k1) if sgn > 0 else (i0 if axis == 0 else j0 if axis == 1 else k0) - 1
                if 0 <= nb < bone.shape[axis]:
                    sl[axis] = slice(nb, nb + 1)
                    if (bone[tuple(sl)] == b).all():
                        continue
                cs = FACES[f][0]
                tl, tr, bl = corner(origin, size, cs[0]), corner(origin, size, cs[1]), corner(origin, size, cs[3])
                w = int(round(np.linalg.norm(tr - tl) / q))
                h = int(round(np.linalg.norm(bl - tl) / q))
                faces[f] = (w, h, tl, tr, bl)
                atlas.add(w, h, (len(plan), f))
            plan.append((b, origin, size, faces))
    pos, tw, th = atlas.pack()
    tex = np.zeros((th, tw, 4), np.uint8)
    bones_json = {}
    for b in used:
        bj = {'name': names[b], 'pivot': [round(float(v), 3) for v in src.pivot.get(b, np.zeros(3))]}
        par = src.parent.get(b)
        if par is not None and par in names:
            bj['parent'] = names[par]
        bj['cubes'] = []
        bones_json[b] = bj
    for pi, (b, origin, size, faces) in enumerate(plan):
        cube = {'origin': [round(float(v), 3) for v in origin], 'size': [round(float(v), 3) for v in size], 'uv': {}}
        for f, (w, h, tl, tr, bl) in faces.items():
            u0, v0 = pos[(pi, f)]
            nrm = np.array(FACES[f][1], float)
            for a in range(w):
                for c in range(h):
                    p = tl + (tr - tl) * (a + 0.5) / w + (bl - tl) * (c + 0.5) / h - nrm * q * 0.5
                    i, j, k = np.floor((p - lo) / q).astype(int)
                    rgb = col[i, j, k]
                    tex[v0 + c, u0 + a, :3] = shade(rgb, f, hash3(i, j, k, 7))
                    tex[v0 + c, u0 + a, 3] = 255
            cube['uv'][f] = {'uv': [u0, v0], 'uv_size': [w, h]}
        bones_json[b]['cubes'].append(cube)
    bl = list(bones_json.values())
    # parents before children
    order, seen = [], set()

    def add(bj):
        if bj['name'] in seen:
            return
        p = bj.get('parent')
        if p:
            add(next(x for x in bl if x['name'] == p))
        seen.add(bj['name'])
        order.append(bj)
    for bj in bl:
        add(bj)
    for bj in order:
        if not bj['cubes']:
            del bj['cubes']
    ext = np.abs(src.tris.reshape(-1, 3)).max(0)
    geo = {'format_version': '1.12.0', 'minecraft:geometry': [{
        'description': {'identifier': f'geometry.dusklegion.{name}', 'texture_width': tw, 'texture_height': th,
                        'visible_bounds_width': round(float(max(ext[0], ext[2]) * 2 / 16 + 1), 2),
                        'visible_bounds_height': round(float(src.tris[..., 1].max() / 16 + 1), 2),
                        'visible_bounds_offset': [0, round(float(src.tris[..., 1].max() / 32), 2), 0]},
        'bones': order}]}
    return geo, Image.fromarray(tex, 'RGBA'), names


# ----------------------------------------------------------------------------------------------------------- animation
def deform(src, pose):
    """Rotation (Bedrock space) and moved pivot of every kept bone for a pose."""
    g = src.g
    G = g.globals(pose)
    rot, piv = {}, {}
    for b in src.kept:
        d = G[b] @ np.linalg.inv(src.rest[b])
        r = src.yaw_m @ S @ d[:3, :3] @ S @ src.yaw_m.T
        # orthonormalise (scale in the model's own animation is not carried)
        u, _, vt = np.linalg.svd(r)
        rot[b] = u @ vt
        piv[b] = src.to_px((d @ np.r_[src.rest[b][:3, 3], 1.0])[:3])
    return rot, piv


def euler_bedrock(r):
    """[x, y, z] degrees with Rz(-z) Ry(y) Rx(-x) = r."""
    a, b, c = Rotation.from_matrix(r).as_euler('ZYX', degrees=True)
    return [-c, b, -a]


def animation(src, names, anim, out_name, loop=True, fps=12.0, speed=1.0, length=None, start=0.0):
    g = src.g
    L = length if length is not None else g.anim_length(anim)
    n = max(2, int(round((L - start) * fps)) + 1)
    times = np.linspace(start, L, n)
    tracks = {names[b]: {'rotation': {}, 'position': {}} for b in src.kept if b in names}
    prev = {}
    for t in times:
        rot, piv = deform(src, g.pose(anim, t))
        key = f'{round((t - start) / speed, 3)}'
        for b in src.kept:
            if b not in names:
                continue
            p = src.parent.get(b)
            pr = rot[p] if p is not None and p in rot else np.eye(3)
            loc = pr.T @ rot[b]
            e = euler_bedrock(loc)
            # keep angles continuous from frame to frame
            if b in prev:
                e = [prev[b][i] + ((e[i] - prev[b][i] + 180) % 360 - 180) for i in range(3)]
            prev[b] = e
            tracks[names[b]]['rotation'][key] = [round(v, 2) for v in e]
            if p is None or p not in rot:
                # a root's own movement: where its pivot went, less where it was
                d = piv[b] - src.pivot[b]
                tracks[names[b]]['position'][key] = [round(float(v), 3) for v in d]
            else:
                # a bone that slides relative to its parent (rare): carried by position as well
                expect = piv[p] + pr @ (src.pivot[b] - src.pivot[p])
                d = piv[b] - expect
                if np.abs(d).max() > 0.05:
                    tracks[names[b]]['position'][key] = [round(float(v), 3) for v in (pr.T @ d)]
    bones = {}
    for bn, tr in tracks.items():
        e = {}
        rots = list(tr['rotation'].values())
        if rots and np.abs(np.array(rots)).max() > 0.05:
            e['rotation'] = tr['rotation']
        if tr['position']:
            ps = list(tr['position'].values())
            if np.abs(np.array(ps)).max() > 0.02:
                e['position'] = tr['position']
        if e:
            bones[bn] = e
    a = {'animation_length': round((L - start) / speed, 3), 'bones': bones}
    if loop:
        a['loop'] = True
    else:
        a['loop'] = 'hold_on_last_frame'
    return a
