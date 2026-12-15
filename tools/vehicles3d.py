"""
Detailed 3D meshes for TaCZ Tycoon's vehicles, built from code: chamfered boxes, sloped armour prisms, revolved wheels and
barrels, tubes, bolts and grilles. Units are blocks (1.0 = 16 model pixels); +z is forward, +y up, +x to the vehicle's left.

Every face gets its own rectangle in one texture per vehicle (TEXEL px per block) and is painted from its material in world
space, so camouflage, dirt and wear run continuously across faces. Exported as a small binary mesh per part
(big-endian floats: per quad 4 x (x, y, z, u, v) and the normal) plus a JSON description the mod's renderer reads
(parts and pivots, wheels, track paths, seats, muzzles).
"""
import itertools
import json
import math
import os
import struct

import numpy as np
from PIL import Image

TEXEL = 32  # texture pixels per block
_GROUPS = itertools.count()


def new_group():
    """A tag shared by the triangles of one concave polygon, so they share one texture rectangle (no seams)."""
    return ('grp', next(_GROUPS))


# ---------------------------------------------------------------------------------------------------------------------
# vector helpers
# ---------------------------------------------------------------------------------------------------------------------
def v3(x, y, z):
    return np.array([x, y, z], dtype=np.float64)


def norm(a):
    n = np.linalg.norm(a)
    return a / n if n > 1e-12 else a


def rot_matrix(axis, deg):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    if axis == 'x':
        return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])
    if axis == 'y':
        return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


class Face:
    __slots__ = ('pts', 'mat', 'n', 'tag')

    def __init__(self, pts, mat, tag=None):
        self.pts = [np.asarray(p, dtype=np.float64) for p in pts]
        self.mat = mat
        self.tag = tag
        n = np.zeros(3)
        # Newell's method: robust normal for any planar polygon
        for i in range(len(self.pts)):
            a, b = self.pts[i], self.pts[(i + 1) % len(self.pts)]
            n += np.array([(a[1] - b[1]) * (a[2] + b[2]), (a[2] - b[2]) * (a[0] + b[0]), (a[0] - b[0]) * (a[1] + b[1])])
        self.n = norm(n)


class Mesh:
    """A list of planar faces (triangles or quads; polygons are fanned into them on export)."""

    def __init__(self):
        self.faces = []

    def face(self, pts, mat, outward=None, tag=None):
        """Add a polygon. If `outward` (a direction or a point inside the solid, given as ('in', p)) is set, the winding is
        flipped so the normal points out."""
        f = Face(pts, mat, tag)
        if outward is not None:
            if isinstance(outward, tuple) and outward[0] == 'in':
                c = sum(f.pts) / len(f.pts)
                want = c - np.asarray(outward[1])
            else:
                want = np.asarray(outward, dtype=np.float64)
            if np.dot(f.n, want) < 0:
                f = Face(list(reversed(pts)), mat, tag)
        if np.linalg.norm(f.n) < 0.5:
            return  # degenerate
        self.faces.append(f)

    def add(self, other):
        self.faces.extend(other.faces)
        return self

    def transformed(self, rot=None, move=(0, 0, 0), scale=1.0):
        m = Mesh()
        R = np.eye(3) if rot is None else rot
        t = np.asarray(move, dtype=np.float64)
        for f in self.faces:
            m.faces.append(Face([R @ (p * scale) + t for p in f.pts], f.mat, f.tag))
        return m

    def mirrored_x(self):
        m = Mesh()
        for f in self.faces:
            m.faces.append(Face([np.array([-p[0], p[1], p[2]]) for p in reversed(f.pts)], f.mat, f.tag))
        return m

    def quad_count(self):
        return sum(1 if len(f.pts) <= 4 else len(f.pts) - 2 for f in self.faces)


# ---------------------------------------------------------------------------------------------------------------------
# primitives
# ---------------------------------------------------------------------------------------------------------------------
def box(x0, y0, z0, x1, y1, z1, mat, skip=(), mats=None):
    """Axis-aligned box. skip: faces to leave out ('px','nx','py','ny','pz','nz'). mats: per-face material overrides."""
    m = Mesh()
    mats = mats or {}
    c = ('in', ((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2))
    F = {
        'px': [(x1, y0, z0), (x1, y1, z0), (x1, y1, z1), (x1, y0, z1)],
        'nx': [(x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0)],
        'py': [(x0, y1, z0), (x0, y1, z1), (x1, y1, z1), (x1, y1, z0)],
        'ny': [(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)],
        'pz': [(x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)],
        'nz': [(x0, y0, z0), (x0, y1, z0), (x1, y1, z0), (x1, y0, z0)],
    }
    for k, pts in F.items():
        if k not in skip:
            m.face(pts, mats.get(k, mat), outward=c)
    return m


def cbox(x0, y0, z0, x1, y1, z1, mat, b=0.04, skip=(), mats=None):
    """Box with chamfered edges (b = bevel size): the main faces inset, 12 bevel strips and 8 corner triangles."""
    b = min(b, (x1 - x0) / 3, (y1 - y0) / 3, (z1 - z0) / 3)
    if b <= 0.002:
        return box(x0, y0, z0, x1, y1, z1, mat, skip, mats)
    m = Mesh()
    mats = mats or {}
    c = ('in', ((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2))
    X = (x0, x0 + b, x1 - b, x1)
    Y = (y0, y0 + b, y1 - b, y1)
    Z = (z0, z0 + b, z1 - b, z1)
    # main faces
    if 'px' not in skip:
        m.face([(x1, Y[1], Z[1]), (x1, Y[2], Z[1]), (x1, Y[2], Z[2]), (x1, Y[1], Z[2])], mats.get('px', mat), outward=c)
    if 'nx' not in skip:
        m.face([(x0, Y[1], Z[1]), (x0, Y[2], Z[1]), (x0, Y[2], Z[2]), (x0, Y[1], Z[2])], mats.get('nx', mat), outward=c)
    if 'py' not in skip:
        m.face([(X[1], y1, Z[1]), (X[2], y1, Z[1]), (X[2], y1, Z[2]), (X[1], y1, Z[2])], mats.get('py', mat), outward=c)
    if 'ny' not in skip:
        m.face([(X[1], y0, Z[1]), (X[2], y0, Z[1]), (X[2], y0, Z[2]), (X[1], y0, Z[2])], mats.get('ny', mat), outward=c)
    if 'pz' not in skip:
        m.face([(X[1], Y[1], z1), (X[2], Y[1], z1), (X[2], Y[2], z1), (X[1], Y[2], z1)], mats.get('pz', mat), outward=c)
    if 'nz' not in skip:
        m.face([(X[1], Y[1], z0), (X[2], Y[1], z0), (X[2], Y[2], z0), (X[1], Y[2], z0)], mats.get('nz', mat), outward=c)
    em = mats.get('edge', mat)
    # 12 bevel strips
    for xs, xb in ((x0, X[1]), (x1, X[2])):
        for ys, yb in ((y0, Y[1]), (y1, Y[2])):
            m.face([(xs, yb, Z[1]), (xb, ys, Z[1]), (xb, ys, Z[2]), (xs, yb, Z[2])], em, outward=c)
        for zs, zb in ((z0, Z[1]), (z1, Z[2])):
            m.face([(xs, Y[1], zb), (xb, Y[1], zs), (xb, Y[2], zs), (xs, Y[2], zb)], em, outward=c)
    for ys, yb in ((y0, Y[1]), (y1, Y[2])):
        for zs, zb in ((z0, Z[1]), (z1, Z[2])):
            m.face([(X[1], ys, zb), (X[1], yb, zs), (X[2], yb, zs), (X[2], ys, zb)], em, outward=c)
    # 8 corners
    for xs, xb in ((x0, X[1]), (x1, X[2])):
        for ys, yb in ((y0, Y[1]), (y1, Y[2])):
            for zs, zb in ((z0, Z[1]), (z1, Z[2])):
                m.face([(xs, yb, zb), (xb, ys, zb), (xb, yb, zs)], em, outward=c)
    return m


def _poly_area2(pts):
    a = 0.0
    for i in range(len(pts)):
        x1, y1 = pts[i]
        x2, y2 = pts[(i + 1) % len(pts)]
        a += x1 * y2 - x2 * y1
    return a


def _triangulate(poly):
    """Ear clipping for a simple polygon (2D list). Returns index triples."""
    n = len(poly)
    idx = list(range(n))
    if _poly_area2(poly) < 0:
        idx.reverse()
    out = []

    def inside(p, a, b, c):
        def s(p1, p2, p3):
            return (p1[0] - p3[0]) * (p2[1] - p3[1]) - (p2[0] - p3[0]) * (p1[1] - p3[1])
        d1, d2, d3 = s(p, a, b), s(p, b, c), s(p, c, a)
        return not ((d1 < 0 or d2 < 0 or d3 < 0) and (d1 > 0 or d2 > 0 or d3 > 0))

    guard = 0
    while len(idx) > 3 and guard < 10000:
        guard += 1
        for i in range(len(idx)):
            a, b, c = idx[i - 1], idx[i], idx[(i + 1) % len(idx)]
            pa, pb, pc = poly[a], poly[b], poly[c]
            cross = (pb[0] - pa[0]) * (pc[1] - pa[1]) - (pb[1] - pa[1]) * (pc[0] - pa[0])
            if cross <= 1e-12:
                continue
            if any(inside(poly[j], pa, pb, pc) for j in idx if j not in (a, b, c)):
                continue
            out.append((a, b, c))
            idx.pop(i)
            break
        else:
            break
    if len(idx) == 3:
        out.append(tuple(idx))
    return out


def prism(profile, axis, a0, a1, mat, caps=True, cap_mat=None, side_mats=None):
    """Extrude a 2D polygon. axis 'x': profile is (z, y) and extrudes over x from a0 to a1; 'y': profile (x, z) over y;
    'z': profile (x, y) over z. side_mats: per-edge material list (edge i = profile[i] -> profile[i+1])."""
    m = Mesh()
    P = list(profile)
    if _poly_area2(P) < 0:
        n0 = len(P)
        P.reverse()
        if side_mats:
            side_mats = [side_mats[(n0 - 2 - j) % n0] for j in range(n0)]

    def to3(p, a):
        if axis == 'x':
            return (a, p[1], p[0])
        if axis == 'y':
            return (p[0], a, p[1])
        return (p[0], p[1], a)

    cx = sum(p[0] for p in P) / len(P)
    cy = sum(p[1] for p in P) / len(P)
    center = to3((cx, cy), (a0 + a1) / 2)
    for i in range(len(P)):
        p, q = P[i], P[(i + 1) % len(P)]
        sm = side_mats[i] if side_mats else mat
        # outward = perpendicular of the edge in the profile plane (counter-clockwise polygon -> right side is outward)
        ex, ey = q[0] - p[0], q[1] - p[1]
        out2 = (ey, -ex)
        o3 = np.array(to3(out2, 0.0)) - np.array(to3((0, 0), 0.0))
        m.face([to3(p, a0), to3(q, a0), to3(q, a1), to3(p, a1)], sm, outward=o3)
    if caps:
        cm = cap_mat or mat
        tris = _triangulate(P)
        convex = len(P) <= 4 or all(
            ((P[(i + 1) % len(P)][0] - P[i][0]) * (P[(i + 2) % len(P)][1] - P[i][1])
             - (P[(i + 1) % len(P)][1] - P[i][1]) * (P[(i + 2) % len(P)][0] - P[i][0])) >= -1e-9 for i in range(len(P)))
        for a, sign in ((a0, -1), (a1, 1)):
            d = np.array(to3((0, 0), sign * 1.0)) - np.array(to3((0, 0), 0.0))
            if convex:
                m.face([to3(p, a) for p in P], cm, outward=d)
            else:
                g = new_group()
                for t in tris:
                    m.face([to3(P[t[0]], a), to3(P[t[1]], a), to3(P[t[2]], a)], cm, outward=d, tag=g)
    return m


def lathe(profile, axis, center, mat, segs=16, mats=None, phase=0.0, cap_start=True, cap_end=True, flip=False):
    """Revolve [(radius, t), ...] around `axis` through `center` (t runs along the axis). The surface faces away from the
    axis side of the profile as it runs toward +t (normal (dt, -dr) in the radius/axis plane); flip=True turns it round.
    mats: per-segment material list. Ends with radius > 0 are closed with caps."""
    m = Mesh()
    cx, cy, cz = center
    A = {'x': np.array([1.0, 0, 0]), 'y': np.array([0, 1.0, 0]), 'z': np.array([0, 0, 1.0])}[axis]

    def radial(a):
        u, w = math.cos(a), math.sin(a)
        if axis == 'x':
            return np.array([0, u, w])
        if axis == 'y':
            return np.array([u, 0, w])
        return np.array([u, w, 0])

    def pt(r, t, k):
        return np.array([cx, cy, cz]) + radial(2 * math.pi * k / segs + phase) * r + A * t

    fs = -1.0 if flip else 1.0
    for i in range(len(profile) - 1):
        (r1, t1), (r2, t2) = profile[i], profile[i + 1]
        if abs(r1 - r2) < 1e-12 and abs(t1 - t2) < 1e-12:
            continue
        sm = mats[i] if mats else mat
        nr, nt = (t2 - t1) * fs, -(r2 - r1) * fs
        for k in range(segs):
            p = [pt(r1, t1, k), pt(r1, t1, k + 1), pt(r2, t2, k + 1), pt(r2, t2, k)]
            want = radial(2 * math.pi * (k + 0.5) / segs + phase) * nr + A * nt
            if r1 < 1e-9:
                p = [p[0], p[2], p[3]]
            elif r2 < 1e-9:
                p = [p[0], p[1], p[2]]
            m.face(p, sm, outward=want)
    trav = 1.0 if profile[-1][1] >= profile[0][1] else -1.0
    for (r, t), end, keep in ((profile[0], -1, cap_start), (profile[-1], 1, cap_end)):
        if keep and r > 1e-6:
            pts = [pt(r, t, k) for k in range(segs)]
            m.face(pts, (mats[0] if end < 0 else mats[-1]) if mats else mat, outward=A * end * trav * fs)
    return m


def cylinder(center, axis, r, length, mat, segs=12, cap_mat=None):
    """Cylinder whose axis starts at `center` and runs `length` along +axis."""
    m = lathe([(r, 0.0), (r, length)], axis, center, mat, segs=segs)
    if cap_mat:
        for f in m.faces:
            if len(f.pts) == segs:
                f.mat = cap_mat
    return m


def tube(path, r, mat, segs=8):
    """A pipe along a polyline (handrails, exhausts, cables). Mitred joints, open ends capped."""
    m = Mesh()
    path = [np.asarray(p, dtype=np.float64) for p in path]
    rings = []
    for i, p in enumerate(path):
        if i == 0:
            d = norm(path[1] - p)
        elif i == len(path) - 1:
            d = norm(p - path[i - 1])
        else:
            d = norm(norm(p - path[i - 1]) + norm(path[i + 1] - p))
        up = np.array([0, 1, 0]) if abs(d[1]) < 0.9 else np.array([1, 0, 0])
        a = norm(np.cross(d, up))
        b = norm(np.cross(d, a))
        rings.append([p + r * (math.cos(2 * math.pi * k / segs) * a + math.sin(2 * math.pi * k / segs) * b) for k in range(segs)])
    for i in range(len(path) - 1):
        ctr = (path[i] + path[i + 1]) / 2
        for k in range(segs):
            m.face([rings[i][k], rings[i][(k + 1) % segs], rings[i + 1][(k + 1) % segs], rings[i + 1][k]], mat, outward=('in', ctr))
    m.face(rings[0], mat, outward=path[0] - path[1])
    m.face(rings[-1], mat, outward=path[-1] - path[-2])
    return m


def bolt_row(p0, p1, n, normal, mat='bolt', r=0.022, h=0.018):
    """n small hex bolt heads evenly between p0 and p1, standing out along an axis-aligned `normal`."""
    m = Mesh()
    p0, p1, nv = np.asarray(p0, float), np.asarray(p1, float), np.asarray(normal, float)
    ax = int(np.argmax(np.abs(nv)))
    axis = 'xyz'[ax]
    sign = 1 if nv[ax] > 0 else -1
    for i in range(n):
        p = p0 + (p1 - p0) * (i / (n - 1)) if n > 1 else (p0 + p1) / 2
        q = p.copy()
        if sign < 0:
            q[ax] -= h
        m.add(cylinder(tuple(q), axis, r, h, mat, segs=6))
    return m


def grille(x0, x1, y, z0, z1, n, mat='grille', slat=0.03, h=0.03, along='x'):
    """A deck grille: n raised slats across a rectangle on a horizontal surface at height y."""
    m = Mesh()
    m.add(box(x0, y - 0.005, z0, x1, y + 0.002, z1, 'vent'))
    for i in range(n):
        t = (i + 0.5) / n
        if along == 'x':
            z = z0 + (z1 - z0) * t
            m.add(box(x0 + 0.02, y, z - slat / 2, x1 - 0.02, y + h, z + slat / 2, mat))
        else:
            x = x0 + (x1 - x0) * t
            m.add(box(x - slat / 2, y, z0 + 0.02, x + slat / 2, y + h, z1 - 0.02, mat))
    return m


def loft(sections, mat, axis='z', caps=True, cap_mats=(None, None), side_mats=None):
    """Join cross-sections into a solid. axis 'z': sections are (z, [(x, y), ...]) counter-clockwise in (x, y);
    axis 'y': (y, [(x, z), ...]); axis 'x': (x, [(z, y), ...]). All sections need the same number of points.
    side_mats: material per polygon edge index."""
    m = Mesh()

    def to3(p, a):
        if axis == 'z':
            return (p[0], p[1], a)
        if axis == 'y':
            return (p[0], a, p[1])
        return (a, p[1], p[0])

    n = len(sections[0][1])
    # centroid of the whole solid for the outward test of the side faces
    for si in range(len(sections) - 1):
        a0, P0 = sections[si]
        a1, P1 = sections[si + 1]
        c0 = (sum(p[0] for p in P0) / n, sum(p[1] for p in P0) / n)
        c1 = (sum(p[0] for p in P1) / n, sum(p[1] for p in P1) / n)
        for i in range(n):
            j = (i + 1) % n
            quad = [to3(P0[i], a0), to3(P0[j], a0), to3(P1[j], a1), to3(P1[i], a1)]
            # outward: away from the section centroids
            mid = np.mean([np.array(q) for q in quad], axis=0)
            ctr = (np.array(to3(c0, a0)) + np.array(to3(c1, a1))) / 2
            sm = side_mats[i] if side_mats else mat
            m.face(quad, sm, outward=mid - ctr)
    if caps:
        for (a, P), sign, cm in ((sections[0], -1, cap_mats[0]), (sections[-1], 1, cap_mats[1])):
            other = sections[1][0] if sign < 0 else sections[-2][0]
            d = np.array(to3((0, 0), 1.0 if a > other else -1.0)) - np.array(to3((0, 0), 0.0))
            pts = [to3(p, a) for p in P]
            # drop repeated points
            clean = [pts[0]]
            for q in pts[1:]:
                if np.linalg.norm(np.array(q) - np.array(clean[-1])) > 1e-6:
                    clean.append(q)
            if len(clean) > 2 and np.linalg.norm(np.array(clean[0]) - np.array(clean[-1])) < 1e-6:
                clean.pop()
            if len(clean) >= 3:
                poly2 = [(q[0], q[1]) if axis == 'z' else ((q[0], q[2]) if axis == 'y' else (q[2], q[1])) for q in clean]
                convex = all(
                    ((poly2[(i + 1) % len(poly2)][0] - poly2[i][0]) * (poly2[(i + 2) % len(poly2)][1] - poly2[i][1])
                     - (poly2[(i + 1) % len(poly2)][1] - poly2[i][1]) * (poly2[(i + 2) % len(poly2)][0] - poly2[i][0])) >= -1e-9
                    for i in range(len(poly2))) or all(
                    ((poly2[(i + 1) % len(poly2)][0] - poly2[i][0]) * (poly2[(i + 2) % len(poly2)][1] - poly2[i][1])
                     - (poly2[(i + 1) % len(poly2)][1] - poly2[i][1]) * (poly2[(i + 2) % len(poly2)][0] - poly2[i][0])) <= 1e-9
                    for i in range(len(poly2)))
                if convex:
                    m.face(clean, cm or mat, outward=d)
                else:
                    g = new_group()
                    for t in _triangulate(poly2):
                        m.face([clean[t[0]], clean[t[1]], clean[t[2]]], cm or mat, outward=d, tag=g)
    return m


def arch(cz, cy, r0, r1, x0, x1, mat, segs=10, a0=0.0, a1=180.0, inner_mat=None):
    """A wheel arch / fender flare: a ring segment around the x axis through (cz, cy), radii r0..r1, from angle a0 to a1
    (0 = forward along +z, 90 = up), extruded from x0 to x1."""
    m = Mesh()
    angs = [math.radians(a0 + (a1 - a0) * k / segs) for k in range(segs + 1)]
    ctr = ('in', ((x0 + x1) / 2, cy, cz))
    for k in range(segs):
        ca, sa = math.cos(angs[k]), math.sin(angs[k])
        cb, sb = math.cos(angs[k + 1]), math.sin(angs[k + 1])
        o0 = (cz + r1 * ca, cy + r1 * sa)
        o1 = (cz + r1 * cb, cy + r1 * sb)
        i0 = (cz + r0 * ca, cy + r0 * sa)
        i1 = (cz + r0 * cb, cy + r0 * sb)
        mid_a = (angs[k] + angs[k + 1]) / 2
        out_dir = (0, math.sin(mid_a), math.cos(mid_a))
        m.face([(x0, o0[1], o0[0]), (x1, o0[1], o0[0]), (x1, o1[1], o1[0]), (x0, o1[1], o1[0])], mat, outward=out_dir)
        m.face([(x0, i0[1], i0[0]), (x1, i0[1], i0[0]), (x1, i1[1], i1[0]), (x0, i1[1], i1[0])], inner_mat or mat,
               outward=(0, -out_dir[1], -out_dir[2]))
        for x, sgn in ((x0, -1), (x1, 1)):
            m.face([(x, o0[1], o0[0]), (x, o1[1], o1[0]), (x, i1[1], i1[0]), (x, i0[1], i0[0])], mat, outward=(sgn, 0, 0))
    for ang in (angs[0], angs[-1]):
        c, s_ = math.cos(ang), math.sin(ang)
        pts = [(x0, cy + r0 * s_, cz + r0 * c), (x1, cy + r0 * s_, cz + r0 * c), (x1, cy + r1 * s_, cz + r1 * c), (x0, cy + r1 * s_, cz + r1 * c)]
        m.face(pts, mat, outward=ctr)
    return m


def offset_poly(poly, d):
    """Shrink (d > 0) or grow a convex counter-clockwise polygon by moving each edge inward by d."""
    n = len(poly)
    lines = []
    for i in range(n):
        p, q = np.array(poly[i], float), np.array(poly[(i + 1) % n], float)
        e = norm(q - p)
        inward = np.array([-e[1], e[0]])
        lines.append((p + inward * d, e))
    out = []
    for i in range(n):
        p1, e1 = lines[i - 1]
        p2, e2 = lines[i]
        A = np.array([e1, -e2]).T
        try:
            t = np.linalg.solve(A, p2 - p1)
            out.append(tuple(p1 + e1 * t[0]))
        except np.linalg.LinAlgError:
            out.append(tuple(p2))
    return out


def wheel(r, width, mat_tire='tire', mat_rim='rim', tread=True, segs=24, hub_r=None, offroad=True):
    """A tyre around the x axis, centred at the origin: rounded tread profile, sidewalls, a recessed rim with bolts and a
    hub cap; chunky tread blocks for off-road tyres."""
    m = Mesh()
    w = width / 2
    hub_r = hub_r or r * 0.55
    prof = [(hub_r * 0.92, -w * 0.55), (r * 0.80, -w * 0.98), (r * 0.94, -w), (r, -w * 0.82), (r, w * 0.82),
            (r * 0.94, w), (r * 0.80, w * 0.98), (hub_r * 0.92, w * 0.55)]
    mats = ['tire_side', 'tire_side', 'tire', 'tire', 'tire', 'tire_side', 'tire_side']
    m.add(lathe(prof, 'x', (0, 0, 0), 'tire', segs=segs, mats=mats, cap_start=False, cap_end=False))
    for sgn in (-1, 1):
        # rim dish
        rim = [(hub_r * 0.92, sgn * w * 0.55), (hub_r * 0.9, sgn * w * 0.4), (hub_r * 0.35, sgn * w * 0.32),
               (hub_r * 0.3, sgn * w * 0.5), (0.0001, sgn * w * 0.5)]
        m.add(lathe(rim, 'x', (0, 0, 0), mat_rim, segs=segs, cap_start=False, cap_end=False, flip=sgn < 0))
        # lug nuts
        for k in range(8):
            a = 2 * math.pi * k / 8
            y, z = hub_r * 0.55 * math.cos(a), hub_r * 0.55 * math.sin(a)
            x = sgn * w * 0.32
            m.add(box(x - 0.015 if sgn > 0 else x - 0.02, y - 0.02, z - 0.02, x + 0.02 if sgn > 0 else x + 0.015, y + 0.02, z + 0.02, 'bolt'))
    if tread and offroad:
        n = segs
        for k in range(n):
            a = 2 * math.pi * (k + 0.5) / n
            for side in (-1, 1):
                # staggered chevron lugs
                off = 0.18 if (k % 2) == 0 else 0.0
                x0 = side * (w * 0.08 + off * w) if side > 0 else side * (w * 0.78)
                x1 = side * (w * 0.78) if side > 0 else side * (w * 0.08 + off * w)
                if x0 > x1:
                    x0, x1 = x1, x0
                lug = box(x0, r - 0.002, -0.035, x1, r + 0.035, 0.035, 'tire')
                m.add(lug.transformed(rot_matrix('x', -math.degrees(a))))
    return m


# ---------------------------------------------------------------------------------------------------------------------
# texture: pack every face into a rectangle, paint in world space
# ---------------------------------------------------------------------------------------------------------------------
def _face_basis(f):
    p0 = f.pts[0]
    best = None
    for i in range(len(f.pts)):
        e = f.pts[(i + 1) % len(f.pts)] - f.pts[i]
        if best is None or np.linalg.norm(e) > np.linalg.norm(best):
            best = e
    u = norm(best)
    v = norm(np.cross(f.n, u))
    coords = [(np.dot(p - p0, u), np.dot(p - p0, v)) for p in f.pts]
    umin, vmin = min(c[0] for c in coords), min(c[1] for c in coords)
    umax, vmax = max(c[0] for c in coords), max(c[1] for c in coords)
    origin = p0 + u * umin + v * vmin
    return origin, u, v, umax - umin, vmax - vmin, [(c[0] - umin, c[1] - vmin) for c in coords]


def _group_basis(fs):
    """One basis for several coplanar faces: their union's bounding rectangle in the first face's plane."""
    f0 = fs[0]
    o0, u, v, _, _, _ = _face_basis(f0)
    pts = [p for f in fs for p in f.pts]
    cs = [(np.dot(p - o0, u), np.dot(p - o0, v)) for p in pts]
    umin, vmin = min(c[0] for c in cs), min(c[1] for c in cs)
    umax, vmax = max(c[0] for c in cs), max(c[1] for c in cs)
    origin = o0 + u * umin + v * vmin
    return origin, u, v, umax - umin, vmax - vmin


def pack_faces(faces, size, texel):
    """Shelf-pack every face (grouped triangles share a rectangle); returns per-face (x, y, w, h, basis) or None."""
    groups = {}
    for i, f in enumerate(faces):
        key = f.tag if isinstance(f.tag, tuple) and f.tag and f.tag[0] == 'grp' else ('one', i)
        groups.setdefault(key, []).append(i)
    items = []
    for key, idxs in groups.items():
        fs = [faces[i] for i in idxs]
        if key[0] == 'one':
            o, u, v, du, dv, _ = _face_basis(fs[0])
        else:
            o, u, v, du, dv = _group_basis(fs)
        w = max(2, int(math.ceil(du * texel)) + 2)
        h = max(2, int(math.ceil(dv * texel)) + 2)
        items.append((h, w, idxs, (o, u, v, du, dv)))
    items.sort(key=lambda t: (-t[0], -t[1]))
    out = [None] * len(faces)
    x = y = shelf = 0
    for h, w, idxs, (o, u, v, du, dv) in items:
        if w > size:
            return None
        if x + w > size:
            x, y = 0, y + shelf
            shelf = 0
        if y + h > size:
            return None
        for n_, i in enumerate(idxs):
            f = faces[i]
            local = [(np.dot(p - o, u), np.dot(p - o, v)) for p in f.pts]
            out[i] = (x, y, w, h, (o, u, v, du, dv, local), n_ == 0)
        x += w
        shelf = max(shelf, h)
    return out


# value noise in 3D (vectorised)
def _hash3(ix, iy, iz, seed):
    h = (ix * 374761393 + iy * 668265263 + iz * 2147483647 + seed * 144269504) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return (h & 0xFFFF) / 65535.0


def noise3(p, scale, seed=0):
    q = p / scale
    i = np.floor(q).astype(np.int64)
    f = q - i
    f = f * f * (3 - 2 * f)
    out = 0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                w = (f[:, 0] if dx else 1 - f[:, 0]) * (f[:, 1] if dy else 1 - f[:, 1]) * (f[:, 2] if dz else 1 - f[:, 2])
                out = out + w * _hash3(i[:, 0] + dx, i[:, 1] + dy, i[:, 2] + dz, seed)
    return out


def fbm(p, scale, seed=0, octaves=4):
    tot, amp, norm_ = 0, 1.0, 0
    for o in range(octaves):
        tot = tot + amp * noise3(p, scale / (2 ** o), seed + o * 17)
        norm_ += amp
        amp *= 0.5
    return tot / norm_


def hexrgb(s):
    s = s.lstrip('#')
    return np.array([int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16)], dtype=np.float64)


SCHEMES = {
    # name: base camo colours (largest first) and the camo scale
    'woodland': (['#4a5236', '#5e4a32', '#22261c'], 1.6),
    'olive': (['#4b5132', '#565c3a', '#40462b'], 2.2),
    'desert': (['#a8916a', '#b9a37c', '#8e7a57'], 2.0),
    'civilian': (['#c9c4b6', '#b8b2a2', '#d6d2c6'], 3.0),
    'rust': (['#5a3a24', '#6e4428', '#3e2c22'], 0.9),
    'heli': (['#3a3f33', '#43493b', '#30342b'], 2.8),
    'zombie_olive': (['#3e4029', '#4a3a28', '#2a2a20'], 1.4),
    'zombie_tan': (['#7e6a4c', '#6a5034', '#4e3c2a'], 1.2),
    'jet': (['#5f676e', '#687078', '#565d63'], 3.4),
}


def paint_faces(faces, scheme, seed=1, size=None, zombie=False):
    """Pack the faces into a square texture and paint them. Returns (image, per-face UV lists)."""
    for size_try in ([size] if size else [512, 1024, 2048]):
        packed = pack_faces(faces, size_try, TEXEL)
        if packed:
            size = size_try
            break
    else:
        # shrink the texel density until it fits in 2048
        t = TEXEL
        while True:
            t = int(t * 0.8)
            packed = pack_faces(faces, 2048, t)
            if packed:
                size = 2048
                break
    img = np.zeros((size, size, 4), dtype=np.float64)
    cols, cscale = SCHEMES[scheme]
    cols = [hexrgb(c) for c in cols]
    uvs = []
    for f, (x, y, w, h, basis, first) in zip(faces, packed):
        o, u, v, du, dv, local = basis
        tex = (w - 2) / max(du, 1e-6) if du > 0 else TEXEL
        tey = (h - 2) / max(dv, 1e-6) if dv > 0 else TEXEL
        # UVs at the face corners (inset by 1px so bilinear/mip sampling stays inside)
        face_uv = [((x + 1 + lu * tex) / size, (y + 1 + lv * tey) / size) for lu, lv in local]
        uvs.append(face_uv)
        if not first:
            continue  # the rectangle was painted with the group's first face
        # world position of each texel centre
        gx, gy = np.meshgrid(np.arange(w), np.arange(h))
        lu = (gx - 1 + 0.5) / max(tex, 1e-6)
        lv = (gy - 1 + 0.5) / max(tey, 1e-6)
        P = o[None, None, :] + lu[..., None] * u[None, None, :] + lv[..., None] * v[None, None, :]
        P = P.reshape(-1, 3)
        # distance to the face rectangle's border in texels (panel edges)
        edge = np.minimum(np.minimum(gx, w - 1 - gx), np.minimum(gy, h - 1 - gy)).reshape(-1)
        rgb = _material(f, P, edge, cols, cscale, seed, zombie, (w, h), gx.reshape(-1), gy.reshape(-1))
        img[y:y + h, x:x + w, :3] = rgb.reshape(h, w, 3)
        img[y:y + h, x:x + w, 3] = 255
    out = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), 'RGBA')
    return out, uvs


def _mix(a, b, t):
    t = np.clip(t, 0, 1)[:, None]
    return a * (1 - t) + b * t


def _material(f, P, edge, cols, cscale, seed, zombie, wh, gx, gy):
    n = len(P)
    mat = f.mat
    grain = (noise3(P, 0.06, seed + 5) - 0.5) * 18 + (noise3(P, 0.02, seed + 9) - 0.5) * 10
    up = f.n[1]
    if mat in ('paint', 'armor', 'panel'):
        # three-tone camouflage in world space, sharp-edged blobs
        c1 = fbm(P, cscale, seed + 1, 3)
        c2 = fbm(P + 31.7, cscale * 0.8, seed + 2, 3)
        rgb = np.tile(cols[0], (n, 1))
        if len(cols) > 1:
            rgb = np.where((c1 > 0.56)[:, None], cols[1], rgb)
        if len(cols) > 2:
            rgb = np.where((c2 > 0.62)[:, None], cols[2], rgb)
        rgb = rgb + grain[:, None]
        # panel edges: a dark seam line, then a slightly lighter worn edge
        rgb = np.where((edge < 1)[:, None], rgb * 0.62, rgb)
        rgb = np.where(((edge >= 1) & (edge < 2))[:, None], rgb * 1.08 + 6, rgb)
        # top faces catch dust, faces looking down are darker
        rgb = rgb * (0.86 + 0.14 * max(up, 0)) * (1 - 0.25 * max(-up, 0))
        # rain streaks on vertical faces
        if abs(up) < 0.4:
            streak = noise3(P * np.array([6, 0.6, 6]), 0.5, seed + 13)
            rgb = rgb * (1 - 0.10 * np.clip((streak - 0.55) * 5, 0, 1))[:, None]
        # dirt and mud low on the vehicle
        dirt = np.clip((0.95 - P[:, 1]) / 0.8, 0, 1) * (0.55 + 0.45 * fbm(P, 0.35, seed + 21, 3))
        rgb = _mix(rgb, hexrgb('#4a3c2c') + grain[:, None] * 0.5, dirt * 0.85)
        # chipped paint on edges
        # chipped paint showing primer and bare steel, only on some edges
        chip = (noise3(P, 0.035, seed + 33) > 0.9) & (edge < 2) & (noise3(P, 0.5, seed + 34) > 0.45)
        rgb = np.where(chip[:, None], _mix(rgb, hexrgb('#6a6a62') + grain[:, None], np.full(n, 0.7)), rgb)
        if zombie:
            rgb = _zombie(rgb, P, edge, seed, up)
        if mat == 'panel':
            rgb = rgb * 0.92
        return rgb
    if mat in ('dark', 'under'):
        base = hexrgb('#24231f') + grain[:, None] * 0.6
        return base * (1 - 0.2 * max(-up, 0))
    if mat in ('metal', 'gun'):
        base = hexrgb('#3b3e40') + grain[:, None] * 0.8
        streak = noise3(P * np.array([8, 8, 0.5]), 0.4, seed + 40)
        base = base + (streak[:, None] - 0.5) * 14
        base = np.where((edge < 1)[:, None], base * 0.7, base)
        base = base * (0.9 + 0.1 * max(up, 0))
        return _zombie(base, P, edge, seed, up) if zombie else base
    if mat == 'barrel':
        base = hexrgb('#4b4f3a') + grain[:, None] * 0.6
        return base
    if mat == 'bolt':
        return np.tile(hexrgb('#2e302c'), (n, 1)) + grain[:, None] * 0.5 + (edge[:, None] < 1) * -8
    if mat in ('tire', 'tire_side'):
        base = hexrgb('#1b1b1c') + grain[:, None] * 0.5
        if mat == 'tire_side':
            ring = np.sin(np.linalg.norm(P[:, 1:], axis=1) * 90)
            base = base + (ring[:, None] > 0.8) * 7
        mud = np.clip(fbm(P, 0.2, seed + 50) - 0.45, 0, 1) * 2.2
        return _mix(base, hexrgb('#4e4030'), mud * 0.7)
    if mat == 'rim':
        cols_r = (cols[0] * 0.8) if not zombie else hexrgb('#4a3224')
        base = np.tile(cols_r, (n, 1)) + grain[:, None]
        return np.where((edge < 1)[:, None], base * 0.65, base)
    if mat == 'track':
        base = hexrgb('#2b2a27') + grain[:, None] * 0.9
        shine = np.clip(noise3(P, 0.03, seed + 60) - 0.6, 0, 1) * 120 * max(up, 0)
        mud = np.clip(fbm(P, 0.25, seed + 61) - 0.5, 0, 1) * 1.6
        base = base + shine[:, None]
        return _mix(base, hexrgb('#4a3b2b'), mud)
    if mat == 'track_pad':
        return hexrgb('#141414') + grain[:, None] * 0.4
    if mat == 'glass':
        # dark tinted glass: a vertical sky gradient and a diagonal highlight streak
        t = np.clip((gy / max(wh[1], 1)), 0, 1)
        base = _mix(np.tile(hexrgb('#9fb4b8'), (n, 1)), np.tile(hexrgb('#1c2a30'), (n, 1)), t * 0.9 + 0.1)
        # one soft diagonal reflection band across the pane
        d = (gx / max(wh[0], 1) + gy / max(wh[1], 1) * 0.5)
        band = np.clip(1 - np.abs(d - 0.45) * 8, 0, 1) * 0.5 + np.clip(1 - np.abs(d - 0.62) * 20, 0, 1) * 0.3
        base = base + band[:, None] * 70
        base = np.where((edge < 1)[:, None], hexrgb('#111111'), base)
        if zombie:
            # grime creeping up from the bottom, and one bullet impact with spider-web cracks per pane
            grime = np.clip((t - 0.45) * 1.6 + (noise3(P, 0.08, seed + 71) - 0.5) * 0.6, 0, 1)
            base = _mix(base, np.tile(hexrgb('#4a3e2c'), (n, 1)), grime * 0.75)
            W, H = max(wh[0], 1), max(wh[1], 1)
            c = f.pts[0] * 7.31 + f.pts[2] * 3.17
            h = math.sin(float(c[0] * 12.9898 + c[1] * 78.233 + c[2] * 37.719 + seed)) * 43758.5453
            r1, r2 = h - math.floor(h), (h * 7.13) - math.floor(h * 7.13)
            if r1 < 0.75 and W > 8 and H > 6:
                ix, iy = W * (0.25 + 0.5 * r1), H * (0.25 + 0.4 * r2)
                dx, dy = gx - ix, gy - iy
                rad = np.sqrt(dx * dx + dy * dy)
                ang = np.arctan2(dy, dx)
                spokes = 7
                k = (ang / (2 * np.pi) * spokes + r2 * 3) % 1.0
                wob = (noise3(P, 0.05, seed + 72) - 0.5) * 0.18
                reach = min(W, H) * (0.45 + 0.4 * r1)
                spoke = (np.abs(k - 0.5 + wob) * rad < 0.55) & (rad < reach)
                ring = (np.abs(rad - reach * 0.35) < 0.5) | (np.abs(rad - reach * 0.7) < 0.5)
                ring &= noise3(P, 0.06, seed + 73) > 0.35
                cracks = (spoke | ring) & (rad > 1.2)
                base = np.where(cracks[:, None], hexrgb('#c8d2d2'), base)
                base = np.where((rad < 1.3)[:, None], hexrgb('#0a0c0c'), base)
        return base
    if mat == 'lens':
        r2 = ((gx - wh[0] / 2) ** 2 + (gy - wh[1] / 2) ** 2) / max(1, (min(wh) / 2) ** 2)
        base = _mix(np.tile(hexrgb('#fff6d8'), (n, 1)), np.tile(hexrgb('#b8b090'), (n, 1)), np.sqrt(r2))
        return base
    if mat == 'redlens':
        return np.tile(hexrgb('#a01010'), (n, 1)) + grain[:, None] * 0.5 + ((gx + gy) % 4 == 0)[:, None] * 30
    if mat == 'amberlens':
        return np.tile(hexrgb('#c87a10'), (n, 1)) + grain[:, None] * 0.5
    if mat == 'vent':
        return np.tile(hexrgb('#0c0c0c'), (n, 1)) + grain[:, None] * 0.3
    if mat == 'grille':
        return hexrgb('#2c2e28') + grain[:, None] * 0.6 + (edge[:, None] < 1) * 10
    if mat == 'mesh':
        hole = ((gx % 4) > 0) & ((gy % 4) > 0)
        base = np.where(hole[:, None], hexrgb('#141414'), hexrgb('#3e3f36'))
        return base + grain[:, None] * 0.3
    if mat == 'canvas':
        weave = ((gx + gy) % 2) * 6 + (gx % 3 == 0) * -4
        base = hexrgb('#7a6a48') + weave[:, None] + grain[:, None] * 0.7
        fold = noise3(P, 0.3, seed + 80)
        return base * (0.85 + 0.25 * fold[:, None])
    if mat == 'net':
        hole = ((gx % 3) == 0) | ((gy % 3) == 0)
        leaf = fbm(P, 0.15, seed + 90) > 0.5
        base = np.where(leaf[:, None], hexrgb('#4a5434'), hexrgb('#5e4c32'))
        return np.where(hole[:, None], base * 0.6, base) + grain[:, None]
    if mat == 'wood':
        g = np.sin(P[:, 0] * 30 + noise3(P, 0.2, seed + 95) * 6) * 8
        return hexrgb('#6e5232') + g[:, None] + grain[:, None]
    if mat == 'jerrycan':
        base = hexrgb('#3e4a2c') + grain[:, None]
        x_pat = (np.abs((gx % 12) - (gy % 12)) < 1) | (np.abs((gx % 12) + (gy % 12) - 11) < 1)
        return np.where(x_pat[:, None], base * 0.8, base)
    if mat == 'chrome':
        t = np.clip(gy / max(wh[1], 1), 0, 1)
        return _mix(np.tile(hexrgb('#d8dde0'), (n, 1)), np.tile(hexrgb('#5a6066'), (n, 1)), t) + grain[:, None] * 0.4
    if mat == 'brass':
        return hexrgb('#b08a3c') + grain[:, None] * 0.6
    if mat == 'rubber':
        return hexrgb('#161616') + grain[:, None] * 0.4
    if mat == 'black':
        return hexrgb('#141414') + grain[:, None] * 0.4
    if mat == 'exhaust':
        soot = fbm(P, 0.15, seed + 100)
        return _mix(np.tile(hexrgb('#3a3632'), (n, 1)), np.tile(hexrgb('#0e0c0c'), (n, 1)), soot)
    if mat == 'white':
        return hexrgb('#d8d4c8') + grain[:, None] * 0.5
    if mat == 'decal':
        return np.tile(hexrgb('#e0dccb'), (n, 1)) + grain[:, None] * 0.4
    if mat == 'red':
        return hexrgb('#7a1c16') + grain[:, None] * 0.6
    if mat == 'bomb':
        return hexrgb('#3f4a2c') + grain[:, None] * 0.5 + (edge[:, None] < 1) * -12
    if mat == 'yellowband':
        return hexrgb('#c8a018') + grain[:, None] * 0.4
    if mat == 'blood':
        return hexrgb('#4a0c0a') + grain[:, None] * 0.6
    if mat == 'optic':
        r2 = ((gx - wh[0] / 2) ** 2 + (gy - wh[1] / 2) ** 2) / max(1, (min(wh) / 2) ** 2)
        base = _mix(np.tile(hexrgb('#5ad0e8'), (n, 1)), np.tile(hexrgb('#0a1418'), (n, 1)), np.clip(np.sqrt(r2) * 1.3, 0, 1))
        return base
    # default
    return np.tile(cols[0], (n, 1)) + grain[:, None]


def _zombie(rgb, P, edge, seed, up):
    rust = fbm(P, 0.5, seed + 200, 4)
    rust_col = hexrgb('#6a3a1c') + (noise3(P, 0.04, seed + 201)[:, None] - 0.5) * 40
    rgb = _mix(rgb, rust_col, np.clip((rust - 0.42) * 3.0, 0, 1) * 0.9)
    rgb = np.where((edge < 2)[:, None] & (noise3(P, 0.08, seed + 202) > 0.5)[:, None], hexrgb('#4e2a14'), rgb)
    # scorch marks
    scorch = fbm(P, 0.8, seed + 210, 3)
    rgb = _mix(rgb, hexrgb('#141110'), np.clip((scorch - 0.62) * 4, 0, 1) * 0.85)
    # blood splatter, more on top surfaces
    blood = fbm(P, 0.18, seed + 220, 3) * (0.8 + 0.3 * max(up, 0))
    rgb = _mix(rgb, hexrgb('#4a0a08'), np.clip((blood - 0.70) * 6, 0, 1) * 0.9)
    # bullet holes
    hole = noise3(P, 0.03, seed + 230) > 0.93
    rgb = np.where(hole[:, None], hexrgb('#0a0a0a'), rgb)
    return rgb


# ---------------------------------------------------------------------------------------------------------------------
# export
# ---------------------------------------------------------------------------------------------------------------------
def _quads(f, uv):
    pts = f.pts
    if len(pts) == 3:
        return [(pts[0], pts[1], pts[2], pts[2]), ], [(uv[0], uv[1], uv[2], uv[2])]
    if len(pts) == 4:
        return [tuple(pts)], [tuple(uv)]
    out, ouv = [], []
    for i in range(1, len(pts) - 1, 2):
        j = min(i + 2, len(pts) - 1)
        if j == i + 1:
            out.append((pts[0], pts[i], pts[i + 1], pts[i + 1]))
            ouv.append((uv[0], uv[i], uv[i + 1], uv[i + 1]))
        else:
            out.append((pts[0], pts[i], pts[i + 1], pts[j]))
            ouv.append((uv[0], uv[i], uv[i + 1], uv[j]))
    return out, ouv


def write_mesh(path, faces, uvs):
    """Binary mesh: int quad count, then per quad 4 x (x, y, z, u, v) float32 and the normal (3 floats). Big-endian."""
    buf = bytearray()
    count = 0
    body = bytearray()
    for f, uv in zip(faces, uvs):
        qs, quvs = _quads(f, uv)
        for q, quv in zip(qs, quvs):
            for p, (u, v) in zip(q, quv):
                body += struct.pack('>5f', float(p[0]), float(p[1]), float(p[2]), float(u), float(v))
            body += struct.pack('>3f', float(f.n[0]), float(f.n[1]), float(f.n[2]))
            count += 1
    buf += struct.pack('>i', count)
    buf += body
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'wb') as fh:
        fh.write(bytes(buf))
    return count


# ---------------------------------------------------------------------------------------------------------------------
# preview renderer (software, for checking models without the game)
# ---------------------------------------------------------------------------------------------------------------------
def render_preview(parts, tex, width=1280, height=800, yaw=35, pitch=22, dist=None, center=None, bg=(150, 170, 190), cull=True):
    """parts: list of (faces, uvs, 4x4 transform). Simple perspective rasteriser with z-buffer, textures, two lights."""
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
    if center is None:
        center = (allp.min(0) + allp.max(0)) / 2
    ext = np.linalg.norm(allp.max(0) - allp.min(0))
    dist = dist or ext * 1.25
    yr, pr = math.radians(yaw), math.radians(pitch)
    eye = np.array(center) + dist * np.array([math.sin(yr) * math.cos(pr), math.sin(pr), math.cos(yr) * math.cos(pr)])
    fwd = norm(np.array(center) - eye)
    right = norm(np.cross(fwd, [0, 1, 0]))
    upv = np.cross(right, fwd)
    fov = math.radians(40)
    fpx = (height / 2) / math.tan(fov / 2)
    zbuf = np.full((height, width), np.inf)
    img = np.zeros((height, width, 3))
    img[:] = bg
    L1 = norm(np.array([0.4, 1.0, 0.6]))
    L2 = norm(np.array([-0.5, 0.3, -0.4]))
    for a, b, c, ua, ub, uc, nrm in tris:
        if cull and np.dot(nrm, eye - a) <= 0:
            continue
        P = np.array([a, b, c]) - eye
        z = P @ fwd
        if (z < 0.05).any():
            continue
        sx = width / 2 + (P @ right) / z * fpx
        sy = height / 2 - (P @ upv) / z * fpx
        x0, x1 = int(max(0, math.floor(sx.min()))), int(min(width - 1, math.ceil(sx.max())))
        y0, y1 = int(max(0, math.floor(sy.min()))), int(min(height - 1, math.ceil(sy.max())))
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
        # perspective-correct interpolation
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
        shade = 0.45 + 0.45 * max(0, np.dot(nrm, L1)) + 0.18 * max(0, np.dot(nrm, L2))
        sub[ok] = depth[ok]
        img[y0:y1 + 1, x0:x1 + 1][ok] = col[ok] * shade
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8))
