"""
Smith: the modelling kit for TaCZ Tycoon's custom guns, built the way TaCZ's own guns are: plain Blockbench-style cubes,
with chamfered edges, octagonal barrels and sloped parts made of rotated cubes, lots of small separate parts (pins,
levers, rails, sights), and flat, low-resolution colours on every face.

Every model is original geometry. It is laid out on the skeleton of the TaCZ gun the custom gun is based on (bone names,
parents and pivots: see extract_skeletons.py and blueprint.py), so TaCZ's animations, hands, cameras and attachments for
that gun line up: the magazine sits in the magazine bones, the bolt in the bolt bone, the sights in `sight`, the scope
rail under `scope_pos`.

Coordinates are Bedrock model space: x across the gun (the shooter's right is -x), y up, z along it (the muzzle is -z).
"""
import copy
import math
import zlib

import numpy as np
from PIL import Image

import geo as G

PPU = 4                 # texture pixels per model unit
GLOW = '_illuminated'   # TaCZ draws bones with this suffix at full brightness


def hexc(h):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def lum(c):
    return 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]


def tone(c, target):
    """The colour c brought to a given brightness (0..255), keeping its hue."""
    l_ = max(1.0, lum(c))
    f = target / l_
    return tuple(max(0, min(255, int(round(v * f)))) for v in c)


# ------------------------------------------------------------------------------------------------ materials
# name -> (colour, noise, style). TaCZ's guns are near-black steel and polymer, bare steel bolts, red-brown wood.
BASE_MATS = {
    'steel': ((40, 41, 45), 5, 'flat'),          # blued / phosphated gun steel
    'steel_d': ((27, 28, 31), 4, 'flat'),
    'steel_l': ((66, 68, 73), 6, 'flat'),        # worn or parkerised
    'bare': ((148, 151, 156), 9, 'flat'),        # bare steel: bolts, hammers
    'bare_d': ((104, 107, 112), 8, 'flat'),
    'poly': ((31, 31, 34), 3, 'flat'),           # polymer furniture
    'poly_l': ((48, 48, 52), 4, 'flat'),
    'grip': ((27, 27, 30), 3, 'checker'),        # chequered grip panels
    'rubber': ((20, 20, 21), 2, 'ribs'),
    'wood': ((104, 54, 36), 9, 'wood'),          # red laminate
    'wood_d': ((74, 42, 28), 8, 'wood'),         # dark walnut
    'wood_l': ((146, 96, 56), 10, 'wood'),       # light birch
    'ivory': ((214, 204, 180), 6, 'flat'),
    'bone': ((196, 186, 160), 9, 'flat'),
    'fde': ((146, 121, 88), 6, 'flat'),          # flat dark earth
    'od': ((74, 82, 58), 5, 'flat'),             # olive drab
    'brass': ((176, 138, 58), 8, 'flat'),
    'copper': ((160, 86, 48), 8, 'flat'),
    'gold': ((206, 164, 52), 9, 'flat'),
    'bronze': ((132, 98, 52), 8, 'flat'),
    'rust': ((112, 62, 38), 14, 'flat'),
    'tape': ((62, 60, 50), 6, 'flat'),
    'red': ((176, 30, 30), 4, 'flat'),
    'white': ((214, 214, 210), 4, 'flat'),
    'bore': ((9, 9, 10), 1, 'flat'),             # holes, vents, the inside of things
    'glass': ((54, 78, 96), 5, 'flat'),
    'ice': ((150, 200, 232), 9, 'flat'),
    'hazard': ((204, 164, 30), 5, 'hazard'),
}


class Palette:
    """A gun's own colours on top of the common ones: `accent` (its paint), `glow` (its element), plus overrides."""

    def __init__(self, theme, glow=None, overrides=None, accent_tone=None):
        t = [hexc(c) for c in theme]
        self.mats = dict(BASE_MATS)
        mid = t[2]
        if accent_tone:
            mid = tone(mid, accent_tone)
        self.mats['accent'] = (mid, 6, 'flat')
        self.mats['accent_d'] = (mix(mid, (0, 0, 0), 0.38), 5, 'flat')
        self.mats['accent_l'] = (mix(mid, t[3], 0.6), 7, 'flat')
        g = [hexc(c) for c in (glow or ['#ff6a00', '#ffb347', '#fff2b0'])]
        self.mats['glow'] = (g[1], 10, 'glow')
        self.mats['glow_d'] = (g[0], 10, 'glow')
        self.mats['glow_l'] = (g[2], 6, 'glow')
        for k, v in (overrides or {}).items():
            self.mats[k] = self.mats[v] if isinstance(v, str) else v


def paint(mat_def, w, h, face, rng):
    """One face, w x h texels: a flat colour with soft blocky variation, the way TaCZ's textures are."""
    col, amp, style = mat_def
    a = np.zeros((h, w, 3), np.float32)
    a[:] = np.array(col, np.float32)
    # blocky variation (2x2 texel blocks), then a little per-texel grit
    bh, bw = (h + 1) // 2, (w + 1) // 2
    blocks = (rng.random((bh, bw)) - 0.5) * 2 * amp
    a += np.kron(blocks, np.ones((2, 2)))[:h, :w, None]
    a += ((rng.random((h, w)) - 0.5) * amp * 0.6)[..., None]
    if style == 'wood':
        # grain runs along the longer side of the face
        along_u = w >= h
        n = h if along_u else w
        for i in range(n):
            r = rng.random()
            f = 0.86 if r < 0.22 else (1.08 if r > 0.86 else 1.0)
            if along_u:
                a[i, :, :] *= f
            else:
                a[:, i, :] *= f
    elif style == 'checker':
        if w >= 3 and h >= 3:
            yy, xx = np.mgrid[0:h, 0:w]
            m = ((xx + yy) % 2 == 0)
            a[m] *= 0.72
            a[~m] *= 1.12
    elif style == 'ribs':
        if h >= 3:
            a[::2, :, :] *= 0.75
    elif style == 'hazard':
        yy, xx = np.mgrid[0:h, 0:w]
        m = ((xx + yy) // 2) % 2 == 0
        a[m] = np.array((24, 24, 24), np.float32)
    elif style == 'glow':
        m = rng.random((h, w)) < 0.18
        a[m] *= 1.18
    return a.clip(0, 255).astype(np.uint8)


# ------------------------------------------------------------------------------------------------ the model
def _axis_rot(axis, deg):
    r = [0.0, 0.0, 0.0]
    r['xyz'.index(axis)] = deg
    return r


def _pick_rot(axis, deg, local, want):
    """The Bedrock rotation about `axis` (deg or -deg) that turns the local unit vector onto +-want."""
    best, best_d = None, -1
    for s in (deg, -deg):
        r = _axis_rot(axis, s)
        d = abs(float(np.dot(G.rot_matrix(r) @ np.array(local, float), np.array(want, float))))
        if d > best_d:
            best, best_d = r, d
    return best


class Gun:
    def __init__(self, gid, skeleton, palette):
        self.gid = gid
        self.sk = skeleton
        self.pal = palette
        self.rng = np.random.default_rng(zlib.crc32(gid.encode()))
        self.bones = []
        for b in skeleton['bones']:
            nb = {k: copy.deepcopy(v) for k, v in b.items()}
            nb['cubes'] = []
            self.bones.append(nb)
        self.by = {b['name']: b for b in self.bones}
        self.main = skeleton['main']
        self.cubes = []     # (cube dict, material)
        self._n = 0
        self.cur = self.main
        self.missing = set()

    # ---- bones
    def has(self, name):
        return name in self.by

    def bone(self, name, parent=None, pivot=None, rot=None):
        """Get or make a bone. New bones hang off `parent` (default: the gun's body)."""
        if name in self.by:
            return name
        parent = parent or self.main
        assert parent in self.by, (self.gid, parent)
        b = {'name': name, 'parent': parent, 'pivot': [round(float(v), 4) for v in (pivot or self.by[parent].get('pivot') or [0, 0, 0])],
             'cubes': []}
        if rot and any(rot):
            b['rotation'] = [round(float(v), 4) for v in rot]
        self.bones.insert(self.bones.index(self.by[parent]) + 1, b)
        self.by[name] = b
        return name

    def frame(self, parent, z, y, tilt, name=None, x=0.0):
        """A tilted sub-bone, pivoting at (z, y) in the side view. Parts built in it are laid out upright/level and come out
        tilted by `tilt` degrees: positive leans the top toward the muzzle (a raked pistol grip is positive)."""
        self._n += 1
        name = name or f'ta_{self._n}'
        r = _pick_rot('x', abs(tilt), (0, 1, 0), (0, math.cos(math.radians(tilt)), -math.sin(math.radians(tilt)))) if tilt else None
        if tilt:
            # pick the sign that sends +y toward -z (the muzzle) for a positive tilt
            for s in (tilt, -tilt):
                v = G.rot_matrix([s, 0, 0]) @ np.array([0.0, 1.0, 0.0])
                if (v[2] < 0) == (tilt > 0):
                    r = [s, 0, 0]
                    break
        return self.bone(name, parent, [x, y, z], r)

    def glow_bone(self, parent=None):
        parent = parent or self.main
        return self.bone(f'{parent}{GLOW}' if not parent.endswith(GLOW) else parent, parent)

    def move(self, name, pivot):
        """Moves a positioning bone (muzzle_pos, scope_pos, iron_view...) to where this gun has that point."""
        if name in self.by:
            self.by[name]['pivot'] = [round(float(v), 4) for v in pivot]

    def at(self, bone):
        self.cur = bone or self.main
        return self

    # ---- cubes
    def box(self, x0, y0, z0, x1, y1, z1, mat='steel', bone=None, rot=None, pivot=None):
        bone = bone or self.cur
        if bone not in self.by:
            # a moving part this base gun does not have: the part stays on the body
            self.missing.add(bone)
            bone = self.cur
        lo = [min(x0, x1), min(y0, y1), min(z0, z1)]
        hi = [max(x0, x1), max(y0, y1), max(z0, z1)]
        size = [max(0.02, hi[i] - lo[i]) for i in range(3)]
        cube = {'origin': [round(v, 4) for v in lo], 'size': [round(v, 4) for v in size]}
        if rot is not None and any(abs(v) > 1e-6 for v in rot):
            cube['rotation'] = [round(v, 4) for v in rot]
            cube['pivot'] = [round(v, 4) for v in (pivot or [(lo[i] + hi[i]) / 2 for i in range(3)])]
        self.by[bone]['cubes'].append(cube)
        self.cubes.append((cube, mat))
        return cube

    def cbox(self, x, y, z, sx, sy, sz, mat='steel', **kw):
        return self.box(x - sx / 2, y - sy / 2, z - sz / 2, x + sx / 2, y + sy / 2, z + sz / 2, mat, **kw)

    def _uv_box(self, axis, a0, a1, u0, u1, v0, v1, mat, bone, rot=None, pivot_uv=None):
        """A box given along `axis` and in its cross-section (u, v): x -> (z, y), y -> (x, z), z -> (x, y)."""
        if axis == 'x':
            lo, hi = (a0, v0, u0), (a1, v1, u1)
            piv = None if pivot_uv is None else [(a0 + a1) / 2, pivot_uv[1], pivot_uv[0]]
        elif axis == 'y':
            lo, hi = (u0, a0, v0), (u1, a1, v1)
            piv = None if pivot_uv is None else [pivot_uv[0], (a0 + a1) / 2, pivot_uv[1]]
        else:
            lo, hi = (u0, v0, a0), (u1, v1, a1)
            piv = None if pivot_uv is None else [pivot_uv[0], pivot_uv[1], (a0 + a1) / 2]
        return self.box(*lo, *hi, mat, bone=bone, rot=rot, pivot=piv)

    def prism(self, axis, a0, a1, u0, u1, v0, v1, mat='steel', bone=None, c=0.0, cuts=None):
        """A bar along `axis` with cut corners. Cross-section (u, v): for axis x it is (z, y) (the side view), for y it is
        (x, z), for z it is (x, y). `c` chamfers all four corners; `cuts` gives single corners as (du, dv):
        keys 'll' (low u, low v), 'lh' (low u, high v), 'hl', 'hh'."""
        a0, a1 = min(a0, a1), max(a0, a1)
        u0, u1 = min(u0, u1), max(u0, u1)
        v0, v1 = min(v0, v1), max(v0, v1)
        cut = {k: (c, c) for k in ('ll', 'lh', 'hl', 'hh')} if c else {}
        for k, v in (cuts or {}).items():
            cut[k] = (v, v) if isinstance(v, (int, float)) else tuple(v)
        cut = {k: v for k, v in cut.items() if v[0] > 1e-6 and v[1] > 1e-6}
        if not cut:
            return self._uv_box(axis, a0, a1, u0, u1, v0, v1, mat, bone)
        g = lambda k: cut.get(k, (0.0, 0.0))  # noqa: E731
        ml, mh = max(g('ll')[0], g('lh')[0]), max(g('hl')[0], g('hh')[0])      # u cut on the low-u and high-u sides
        mb, mt = max(g('ll')[1], g('hl')[1]), max(g('lh')[1], g('hh')[1])      # v cut at the bottom and the top
        # the core, then a slab on each side that has cuts
        if u1 - mh > u0 + ml and v1 - mt > v0 + mb:
            self._uv_box(axis, a0, a1, u0 + ml, u1 - mh, v0 + mb, v1 - mt, mat, bone)
        if ml:
            self._uv_box(axis, a0, a1, u0, u0 + ml, v0 + g('ll')[1], v1 - g('lh')[1], mat, bone)
        if mh:
            self._uv_box(axis, a0, a1, u1 - mh, u1, v0 + g('hl')[1], v1 - g('hh')[1], mat, bone)
        if mb:
            self._uv_box(axis, a0, a1, u0 + g('ll')[0], u1 - g('hl')[0], v0, v0 + mb, mat, bone)
        if mt:
            self._uv_box(axis, a0, a1, u0 + g('lh')[0], u1 - g('hh')[0], v1 - mt, v1, mat, bone)
        # the slopes: a cube lying on each cut, turned about the axis
        local_u = {'x': (0, 0, 1), 'y': (1, 0, 0), 'z': (1, 0, 0)}[axis]

        def world(du, dv):
            return {'x': (0, dv, du), 'y': (du, 0, dv), 'z': (du, dv, 0)}[axis]
        for k, (du, dv) in cut.items():
            su = -1 if k[0] == 'l' else 1
            sv = -1 if k[1] == 'l' else 1
            cu, cv = (u0 if su < 0 else u1), (v0 if sv < 0 else v1)
            # the cut runs from (cu - su*du, cv) to (cu, cv - sv*dv)
            p0 = np.array([cu - su * du, cv])
            p1 = np.array([cu, cv - sv * dv])
            ln = float(np.hypot(du, dv))
            depth = du * dv / ln
            mid = (p0 + p1) / 2
            n_in = np.array([-su * dv, -sv * du]) / ln
            ctr = mid + n_in * depth / 2
            d = (p1 - p0) / ln
            ang = math.degrees(math.atan2(abs(d[1]), abs(d[0])))
            rot = _pick_rot(axis, ang, local_u, world(d[0], d[1]))
            self._uv_box(axis, a0, a1, ctr[0] - ln / 2, ctr[0] + ln / 2, ctr[1] - depth / 2, ctr[1] + depth / 2, mat, bone,
                         rot=rot, pivot_uv=(ctr[0], ctr[1]))

    def bar(self, z0, z1, y0, y1, w, mat='steel', bone=None, c=0.0, ct=None, cb=None, x=0.0):
        """A bar along the gun, centred on x, with chamfered long edges (ct = top two, cb = bottom two)."""
        ct = c if ct is None else ct
        cb = c if cb is None else cb
        cuts = {}
        if ct:
            cuts['lh'] = cuts['hh'] = ct
        if cb:
            cuts['ll'] = cuts['hl'] = cb
        self.prism('z', z0, z1, x - w / 2, x + w / 2, y0, y1, mat, bone, cuts=cuts)

    def plate(self, z0, z1, y0, y1, w, mat='steel', bone=None, x=0.0, **cuts):
        """A slab seen from the side (z, y), w thick, with cut corners: fl/fh = front (muzzle side) low/high, rl/rh = rear."""
        m = {'fl': 'll', 'fh': 'lh', 'rl': 'hl', 'rh': 'hh'}
        self.prism('x', x - w / 2, x + w / 2, min(z0, z1), max(z0, z1), y0, y1, mat, bone, cuts={m[k]: v for k, v in cuts.items() if v})

    def post(self, y0, y1, z0, z1, w, mat='steel', bone=None, c=0.0, x=0.0, cf=None, cr=None):
        """An upright bar (a grip, a magazine) with chamfered vertical edges (cf = front two, cr = rear two)."""
        cf = c if cf is None else cf
        cr = c if cr is None else cr
        cuts = {}
        if cf:
            cuts['ll'] = cuts['hl'] = cf
        if cr:
            cuts['lh'] = cuts['hh'] = cr
        self.prism('y', y0, y1, x - w / 2, x + w / 2, min(z0, z1), max(z0, z1), mat, bone, cuts=cuts)

    def oct(self, axis, a0, a1, cu, cv, r, mat='steel', bone=None, ru=None):
        """An octagonal rod along `axis`, centred at (cu, cv) in its cross-section; r = half the distance across flats
        (ru: a different half-width along u, for an oval)."""
        a0, a1 = min(a0, a1), max(a0, a1)
        ru = r if ru is None else ru
        local_u = {'x': (0, 0, 1), 'y': (1, 0, 0), 'z': (1, 0, 0)}[axis]
        t = 0.4142
        if max(r, ru) < 0.14:
            self._uv_box(axis, a0, a1, cu - ru, cu + ru, cv - r, cv + r, mat, bone)
            return
        self._uv_box(axis, a0, a1, cu - ru, cu + ru, cv - r * t, cv + r * t, mat, bone)
        self._uv_box(axis, a0, a1, cu - ru * t, cu + ru * t, cv - r, cv + r, mat, bone)
        if abs(r - ru) < 1e-6:
            rot = _axis_rot(axis, 45)
            self._uv_box(axis, a0, a1, cu - r, cu + r, cv - r * t, cv + r * t, mat, bone, rot=rot, pivot_uv=(cu, cv))
            self._uv_box(axis, a0, a1, cu - r * t, cu + r * t, cv - r, cv + r, mat, bone, rot=rot, pivot_uv=(cu, cv))
        else:
            # an oval: its four corner slopes
            du, dv = ru * (1 - t), r * (1 - t)
            for su in (-1, 1):
                for sv in (-1, 1):
                    p0 = np.array([cu + su * ru * t, cv + sv * r])
                    p1 = np.array([cu + su * ru, cv + sv * r * t])
                    ln = float(np.hypot(du, dv))
                    depth = min(du, dv) * 0.9
                    mid = (p0 + p1) / 2
                    n_in = -np.array([su * dv, sv * du]) / ln
                    ctr = mid + n_in * depth / 2
                    d = (p1 - p0) / ln
                    w = {'x': (0, d[1], d[0]), 'y': (d[0], 0, d[1]), 'z': (d[0], d[1], 0)}[axis]
                    rot = _pick_rot(axis, math.degrees(math.atan2(abs(d[1]), abs(d[0]))), local_u, w)
                    self._uv_box(axis, a0, a1, ctr[0] - ln / 2, ctr[0] + ln / 2, ctr[1] - depth / 2, ctr[1] + depth / 2, mat, bone,
                                 rot=rot, pivot_uv=(ctr[0], ctr[1]))

    def tube(self, z0, z1, y, r, mat='steel', bone=None, x=0.0):
        """A round barrel or tube along the gun."""
        self.oct('z', z0, z1, x, y, r, mat, bone)

    def drum(self, x0, x1, y, z, r, mat='steel', bone=None, rz=None):
        """A cylinder lying across the gun (a drum magazine, a pin, a knob)."""
        self.oct('x', x0, x1, z, y, r, mat, bone, ru=rz)

    def can(self, y0, y1, x, z, r, mat='steel', bone=None):
        """An upright cylinder."""
        self.oct('y', y0, y1, x, z, r, mat, bone)

    def beam(self, za, ya, zb, yb, t, w, mat='steel', bone=None, x=0.0):
        """A straight bar in the side view from (za, ya) to (zb, yb): t thick (in the side view), w wide (across)."""
        bone = bone or self.cur
        ln = float(np.hypot(zb - za, yb - ya))
        if ln < 1e-6:
            return
        cz, cy = (za + zb) / 2, (ya + yb) / 2
        d = np.array([0.0, (yb - ya) / ln, (zb - za) / ln])
        ang = math.degrees(math.atan2(abs(d[1]), abs(d[2])))
        rot = _pick_rot('x', ang, (0, 0, 1), d) if ang > 1e-4 else None
        self.box(x - w / 2, cy - t / 2, cz - ln / 2, x + w / 2, cy + t / 2, cz + ln / 2, mat, bone=bone, rot=rot, pivot=[x, cy, cz])

    def xbeam(self, xa, ya, xb, yb, t, w, z, mat='steel', bone=None):
        """A straight bar seen from the front, from (xa, ya) to (xb, yb): t thick, w long along the gun, centred on z
        (bolt handles, bipod legs spread sideways)."""
        ln = float(np.hypot(xb - xa, yb - ya))
        if ln < 1e-6:
            return
        cx, cy = (xa + xb) / 2, (ya + yb) / 2
        d = np.array([(xb - xa) / ln, (yb - ya) / ln, 0.0])
        ang = math.degrees(math.atan2(abs(d[1]), abs(d[0])))
        rot = _pick_rot('z', ang, (1, 0, 0), d) if ang > 1e-4 else None
        self.box(cx - ln / 2, cy - t / 2, z - w / 2, cx + ln / 2, cy + t / 2, z + w / 2, mat, bone=bone, rot=rot, pivot=[cx, cy, z])

    def path(self, pts, t, w, mat='steel', bone=None, x=0.0, close=False):
        """Beams joined end to end through side-view points [(z, y), ...]: trigger guards, wire stocks, slings."""
        pts = list(pts) + ([pts[0]] if close else [])
        for (za, ya), (zb, yb) in zip(pts, pts[1:]):
            self.beam(za, ya, zb, yb, t, w, mat, bone, x)

    def pin(self, z, y, r=0.16, w=None, mat='steel_d', bone=None, half=None, proud=0.06):
        """A cross pin showing on both sides of a part that is `w` wide (or `half` from the centre)."""
        half = half if half is not None else (w or 1.5) / 2
        self.oct('x', -half - proud, half + proud, z, y, r, mat, bone)

    def rail(self, z0, z1, ytop, mat='steel_d', bone=None, w=1.0, x=0.0, pitch=0.62, flip=False):
        """A Picatinny rail: its teeth end at ytop (flip: hanging under, teeth end at ytop going down)."""
        z0, z1 = min(z0, z1), max(z0, z1)
        s = -1 if flip else 1
        self.box(x - w * 0.36, ytop - s * 0.46, z0, x + w * 0.36, ytop - s * 0.2, z1, mat, bone=bone)
        n = max(1, int((z1 - z0 + pitch * 0.45) / pitch))
        start = z0 + ((z1 - z0) - (n * pitch - pitch * 0.45)) / 2
        for i in range(n):
            za = start + i * pitch
            self.box(x - w / 2, ytop - s * 0.24, za, x + w / 2, ytop, za + pitch * 0.55, mat, bone=bone)

    def side_rail(self, z0, z1, y, xface, side, mat='steel_d', bone=None, pitch=0.62, h=0.9):
        """A Picatinny rail on the side of a handguard: xface = the surface it sits on, side = +1 (left) or -1."""
        z0, z1 = min(z0, z1), max(z0, z1)
        self.box(xface, y - h * 0.36, z0, xface + side * 0.22, y + h * 0.36, z1, mat, bone=bone)
        n = max(1, int((z1 - z0 + pitch * 0.45) / pitch))
        start = z0 + ((z1 - z0) - (n * pitch - pitch * 0.45)) / 2
        for i in range(n):
            za = start + i * pitch
            self.box(xface + side * 0.2, y - h / 2, za, xface + side * 0.42, y + h / 2, za + pitch * 0.55, mat, bone=bone)

    def slots(self, z0, z1, y, half, n, mat='bore', bone=None, h=0.34, gap=0.5, proud=0.025):
        """Lightening slots along both sides of a handguard that is `half` wide from the centre: dark plates set just proud."""
        z0, z1 = min(z0, z1), max(z0, z1)
        ln = ((z1 - z0) - gap * (n - 1)) / n
        for i in range(n):
            za = z0 + i * (ln + gap)
            for s in (-1, 1):
                self.box(s * half, y - h / 2, za, s * (half + proud), y + h / 2, za + ln, mat, bone=bone)

    # ---- output
    def build(self):
        """(Bedrock geometry dict, texture). Faces of the same material and size share a few texture patches."""
        rects, order = {}, []
        plan = []
        for cube, mat in self.cubes:
            sx, sy, sz = cube['size']
            dims = {'north': (sx, sy), 'south': (sx, sy), 'east': (sz, sy), 'west': (sz, sy), 'up': (sx, sz), 'down': (sx, sz)}
            uv = {}
            for face, (du, dv) in dims.items():
                pw, ph = max(1, min(240, int(round(du * PPU)))), max(1, min(240, int(round(dv * PPU))))
                if mat not in self.pal.mats:
                    raise KeyError(f'{self.gid}: no material {mat}')
                style = self.pal.mats[mat][2]
                horiz = face in ('up', 'down')
                variant = int(self.rng.integers(0, 3 if pw * ph < 400 else 2))
                key = (mat, pw, ph, variant, horiz if style == 'wood' else False)
                if key not in rects:
                    rects[key] = None
                    order.append(key)
                uv[face] = key
            plan.append((cube, uv))
        # pack: tallest first, on shelves
        width = 256
        area = sum((k[1] + 1) * (k[2] + 1) for k in order)
        if area > 256 * 230:
            width = 512
        order.sort(key=lambda k: (-k[2], -k[1]))
        x = y = 1
        row_h = 0
        for k in order:
            w, h = k[1], k[2]
            if x + w + 1 > width:
                x = 1
                y += row_h + 1
                row_h = 0
            rects[k] = (x, y)
            x += w + 1
            row_h = max(row_h, h)
        need = y + row_h + 1
        height = 64
        while height < need:
            height *= 2
        img = np.zeros((height, width, 4), np.uint8)
        for k in order:
            mat, w, h = k[0], k[1], k[2]
            x0, y0 = rects[k]
            img[y0:y0 + h, x0:x0 + w, :3] = paint(self.pal.mats[mat], w, h, 'side', self.rng)
            img[y0:y0 + h, x0:x0 + w, 3] = 255
        for cube, uv in plan:
            cube['uv'] = {f: {'uv': [rects[k][0], rects[k][1]], 'uv_size': [k[1], k[2]]} for f, k in uv.items()}
        geo = {
            'format_version': '1.12.0',
            'minecraft:geometry': [{
                'description': {'identifier': f'geometry.tacztycoon.{self.gid}', 'texture_width': width, 'texture_height': height,
                                'visible_bounds_width': 4, 'visible_bounds_height': 2.5, 'visible_bounds_offset': [0, 0.75, 0]},
                'bones': [self._clean(b) for b in self.bones],
            }]}
        return geo, Image.fromarray(img, 'RGBA')

    @staticmethod
    def _clean(b):
        out = {'name': b['name']}
        for k in ('parent', 'pivot', 'rotation', 'mirror'):
            if k in b and b[k] is not None:
                out[k] = b[k]
        if b.get('cubes'):
            out['cubes'] = b['cubes']
        return out
