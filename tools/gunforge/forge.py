"""
Gun Forge: original TaCZ gun models for TaCZ Tycoon's custom guns.

Every model is new geometry and new pixel-art texture, built here from parts (receivers, barrels, magazines, stocks,
tanks, coils...). Only the skeleton is taken from the TaCZ gun the custom gun is based on (bone names, parents,
pivots and a few measurements, see extract_skeletons.py), so TaCZ's animations, hand positions, cameras and sounds
for that gun still line up. No TaCZ cubes or textures are used.

Output per gun: <id>_geo.json (Bedrock geometry), uv texture, slot icon (64x64) and HUD silhouette (384x128).
"""
import copy
import json
import math
import os
import random
import zlib

import numpy as np
from PIL import Image

import geo as G
import paint as P

PPU = 4          # texture pixels per model unit
TEX_W = 512      # atlas width (also the model's texture_width, so UVs are pixels)


def hexc(h):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def shade(c, f):
    return tuple(max(0, min(255, int(round(v * f)))) for v in c)


# ------------------------------------------------------------------------------------------------ atlas
class Atlas:
    """Shelf packer in texture pixels."""

    def __init__(self, width=TEX_W):
        self.w = width
        self.x = 1
        self.y = 1
        self.row_h = 0
        self.rects = []

    def alloc(self, w, h):
        w, h = max(1, int(w)), max(1, int(h))
        if w > self.w - 2:
            w = self.w - 2
        if self.x + w + 1 > self.w:
            self.x = 1
            self.y += self.row_h + 1
            self.row_h = 0
        r = (self.x, self.y, w, h)
        self.x += w + 1
        self.row_h = max(self.row_h, h)
        self.rects.append(r)
        return r

    def height(self):
        h = self.y + self.row_h + 2
        p = 64
        while p < h:
            p *= 2
        return p


# ------------------------------------------------------------------------------------------------ materials
class Palette:
    def __init__(self, theme, accent=None, glow=None, metal=None, furniture=None):
        t = [hexc(c) for c in theme]
        self.theme = t
        self.metal = [hexc(c) for c in (metal or ['#22262c', '#353b44', '#4b535e', '#6a7480', '#9aa6b2'])]
        self.accent = t
        self.glow = [hexc(c) for c in (glow or ['#ff6a00', '#ffb347', '#fff2b0'])]
        self.furniture = [hexc(c) for c in (furniture or ['#1a1c20', '#282b31', '#363a41', '#474c55', '#5e6570'])]


def _noise(rng, w, h, amp):
    return (rng.random((h, w)) - 0.5) * amp


def paint_face(img, rect, mat, face, pal, rng, dims):
    """Paints one cube face. rect = (x, y, w, h) in texture pixels; dims = face size in model units (along u, v)."""
    x0, y0, w, h = rect
    a = np.zeros((h, w, 4), np.float32)
    a[..., 3] = 255

    def base(ramp, lo=1, hi=3):
        top = np.linspace(0, 1, h)[:, None]
        c0, c1 = np.array(ramp[hi], np.float32), np.array(ramp[lo], np.float32)
        if face == 'up':
            c0, c1 = np.array(ramp[min(4, hi + 1)], np.float32), np.array(ramp[hi], np.float32)
        elif face == 'down':
            c0, c1 = np.array(ramp[lo], np.float32), np.array(ramp[max(0, lo - 1)], np.float32)
        a[..., :3] = c0 * (1 - top[..., None]) + c1 * top[..., None]

    def edges(dark=0.6, light=1.35, width=1):
        if w > 2 and h > 2:
            a[:width, :, :3] *= light
            a[-width:, :, :3] *= dark
            a[:, :width, :3] *= 1.1
            a[:, -width:, :3] *= 0.75
            if w > 6 and h > 6:
                a[1:2, 1:-1, :3] *= 1.08

    def grain(amp):
        a[..., :3] += _noise(rng, w, h, amp)[..., None]

    kind = mat.split(':')[0]
    if kind in ('metal', 'dark', 'steel'):
        ramp = pal.metal if kind != 'steel' else [mix(c, (200, 210, 220), 0.25) for c in pal.metal]
        base(ramp, 1, 3 if kind != 'dark' else 2)
        if kind == 'dark':
            a[..., :3] *= 0.7
        grain(10)
        # brushed streaks along u
        if w > 6:
            for _ in range(max(1, h // 3)):
                yy = rng.integers(0, h)
                a[yy, :, :3] *= 1.06
        edges()
    elif kind == 'furniture':
        base(pal.furniture, 1, 3)
        grain(8)
        # stipple texture
        m = rng.random((h, w)) < 0.12
        a[m, :3] *= 0.85
        edges(0.65, 1.2)
    elif kind == 'accent':
        base(pal.accent, 1, 3)
        grain(10)
        edges(0.6, 1.25)
    elif kind == 'wood':
        wood = [hexc(c) for c in ('#3a1f10', '#5c3218', '#7a4522', '#9a5c30', '#b87842')]
        base(wood, 1, 3)
        # grain lines along u (the long axis)
        for yy in range(h):
            if rng.random() < 0.35:
                a[yy, :, :3] *= 0.86
        for _ in range(max(1, w * h // 60)):
            xx, yy = rng.integers(0, w), rng.integers(0, h)
            a[yy, max(0, xx - 2):xx + 3, :3] *= 0.8
        grain(8)
        edges(0.7, 1.15)
    elif kind == 'brass':
        brass = [hexc(c) for c in ('#4a3208', '#7a5410', '#b07f1e', '#e0b040', '#fff0a0')]
        base(brass, 1, 3)
        grain(10)
        edges(0.65, 1.3)
    elif kind == 'copper':
        cu = [hexc(c) for c in ('#3a1608', '#6a2c10', '#a04a1c', '#d07038', '#f4b080')]
        base(cu, 1, 3)
        for xx in range(0, w, 2):
            a[:, xx, :3] *= 0.75  # wire windings
        edges(0.6, 1.3)
    elif kind == 'rubber':
        r = [hexc(c) for c in ('#0c0c0e', '#151518', '#1e1e22', '#28282e', '#34343c')]
        base(r, 1, 3)
        for yy in range(0, h, 2):
            a[yy, :, :3] *= 0.8
        edges(0.7, 1.15)
    elif kind == 'rail':
        base(pal.metal, 1, 2)
        grain(6)
        if face == 'up':
            for xx in range(0, w, 3):
                a[:, xx, :3] *= 0.55
        edges(0.55, 1.2)
    elif kind == 'vent':
        base(pal.metal, 1, 3)
        grain(8)
        if face in ('east', 'west', 'up') and w >= 6 and h >= 3:
            for xx in range(2, w - 2, 4):
                a[1:-1, xx:xx + 2, :3] = np.array(pal.metal[0], np.float32) * 0.6
        edges()
    elif kind == 'hazard':
        y, b_ = np.array(hexc('#f0c020'), np.float32), np.array(hexc('#1a1a1a'), np.float32)
        for yy in range(h):
            for xx in range(w):
                a[yy, xx, :3] = y if ((xx + yy) // 3) % 2 == 0 else b_
        edges(0.7, 1.1)
    elif kind in ('glow', 'glass'):
        g = pal.glow
        top = np.linspace(0, 1, h)[:, None]
        a[..., :3] = np.array(g[1], np.float32) * (1 - top[..., None]) + np.array(g[0], np.float32) * top[..., None]
        # swirls / bubbles
        for _ in range(max(1, w * h // 12)):
            xx, yy = rng.integers(0, w), rng.integers(0, h)
            a[yy, xx, :3] = g[2]
        if kind == 'glass' and w > 2 and h > 2:
            a[0, :, :3] = shade(g[2], 1.0)
            a[:, 0, :3] = shade(g[2], 0.95)
    elif kind == 'ice':
        ice = [hexc(c) for c in ('#3a6a9a', '#5a90c0', '#8ac0e8', '#c0e4ff', '#f4fbff')]
        base(ice, 2, 4)
        for _ in range(max(1, (w + h) // 4)):
            xx, yy = rng.integers(0, w), rng.integers(0, h)
            for i in range(rng.integers(2, 6)):
                if 0 <= yy + i < h and 0 <= xx + i < w:
                    a[yy + i, xx + i, :3] = hexc('#ffffff')
        edges(0.8, 1.1)
    elif kind == 'crystal':
        g = pal.glow
        base([shade(g[0], 0.4), shade(g[0], 0.7), g[0], g[1], g[2]], 1, 3)
        for _ in range(max(1, w * h // 10)):
            xx, yy = rng.integers(0, w), rng.integers(0, h)
            a[yy, xx, :3] = g[2]
    elif kind == 'bone':
        b2 = [hexc(c) for c in ('#5a5040', '#8a7c60', '#b8a888', '#d8ccb0', '#f0e8d8')]
        base(b2, 2, 3)
        grain(10)
        edges(0.75, 1.1)
    elif kind == 'gold':
        gd = [hexc(c) for c in ('#5a3a00', '#9a6a08', '#d4a020', '#f4d050', '#fff4b0')]
        base(gd, 1, 3)
        grain(12)
        edges(0.6, 1.35)
    else:
        base(pal.metal, 1, 3)
        edges()
    # tiny details by option
    opts = mat.split(':')[1:]
    if 'screws' in opts and face in ('east', 'west') and w >= 8 and h >= 4:
        for xx in (2, w - 3):
            a[h // 2, xx, :3] = shade(pal.metal[4], 1.1)
            a[h // 2 + 1 if h // 2 + 1 < h else h // 2, xx, :3] = shade(pal.metal[0], 0.8)
    if 'stripe' in opts and face in ('east', 'west', 'up') and w >= 6:
        cx = w // 2
        a[:, max(0, cx - 1):cx + 1, :3] = np.array(pal.accent[3], np.float32)
    if 'worn' in opts:
        m = rng.random((h, w)) < 0.06
        a[m, :3] = np.array(pal.metal[4], np.float32)
    if 'grip' in opts and face in ('east', 'west', 'north', 'south') and w >= 3 and h >= 6:
        for yy in range(1, h - 1, 2):
            for xx in range(1 + (yy // 2) % 2, w - 1, 2):
                a[yy, xx, :3] *= 0.75   # checkering
    if 'text' in opts and face in ('east', 'west') and w >= 14 and h >= 4:
        yy = h // 2
        for xx in range(3, min(w - 3, 3 + 12)):
            if rng.random() < 0.6:
                a[yy, xx, :3] = shade(pal.metal[4], 1.2)
    img[y0:y0 + h, x0:x0 + w] = a.clip(0, 255).astype(np.uint8)


# ------------------------------------------------------------------------------------------------ model builder
GLOW_SUFFIX = '_illuminated'


class Model:
    def __init__(self, base_name, skeleton, palette, seed):
        self.base_name = base_name
        self.sk = skeleton
        self.pal = palette
        self.rng = np.random.default_rng(zlib.crc32(seed.encode()))
        self.bones = []
        names = set()
        for b in skeleton['bones']:
            nb = {k: copy.deepcopy(v) for k, v in b.items()}
            nb['cubes'] = []
            self.bones.append(nb)
            names.add(nb['name'])
        self.by = {b['name']: b for b in self.bones}
        self.faces = []  # (bone, cube index, face, mat, dims)

    # -- bones
    def bone(self, name, parent=None, pivot=None):
        """Get or create a bone (new bones hang off `parent`, default the gun body)."""
        if name in self.by:
            return name
        parent = parent or self.sk['main']
        b = {'name': name, 'parent': parent, 'pivot': pivot or list(self.by[parent].get('pivot', [0, 0, 0])), 'cubes': []}
        # insert right after the parent so the file reads naturally
        i = self.bones.index(self.by[parent]) + 1
        self.bones.insert(i, b)
        self.by[name] = b
        return name

    def has(self, name):
        return name in self.by

    # -- cubes
    def box(self, x0, y0, z0, x1, y1, z1, mat='metal', bone=None, rot=None, pivot=None, inflate=0.0):
        bone = bone or self.sk['main']
        if bone not in self.by:
            bone = self.bone(bone)
        lo = [min(x0, x1), min(y0, y1), min(z0, z1)]
        hi = [max(x0, x1), max(y0, y1), max(z0, z1)]
        size = [max(0.01, hi[i] - lo[i]) for i in range(3)]
        cube = {'origin': [round(v, 4) for v in lo], 'size': [round(v, 4) for v in size]}
        if rot:
            cube['rotation'] = [round(v, 4) for v in rot]
            cube['pivot'] = [round(v, 4) for v in (pivot or [(lo[i] + hi[i]) / 2 for i in range(3)])]
        if inflate:
            cube['inflate'] = inflate
        self.by[bone]['cubes'].append(cube)
        self.faces.append((bone, cube, mat))
        return cube

    def cbox(self, cx, cy, cz, sx, sy, sz, mat='metal', **kw):
        """Box by centre and size."""
        return self.box(cx - sx / 2, cy - sy / 2, cz - sz / 2, cx + sx / 2, cy + sy / 2, cz + sz / 2, mat, **kw)

    def zbar(self, z0, z1, yc, w, h, mat='metal', x=0.0, **kw):
        """A bar along the gun (z) centred on x, yc."""
        return self.box(x - w / 2, yc - h / 2, z0, x + w / 2, yc + h / 2, z1, mat, **kw)

    def tube(self, z0, z1, yc, r, mat='metal', x=0.0, octo=True, **kw):
        """A round-ish tube along z: a square plus the same square turned 45 degrees."""
        s = 2 * r * (0.84 if octo else 1.0)
        self.zbar(z0, z1, yc, s, s, mat, x=x, **kw)
        if octo and r > 0.12:
            piv = [x, yc, (z0 + z1) / 2]
            self.box(x - s / 2, yc - s / 2, z0, x + s / 2, yc + s / 2, z1, mat, rot=[0, 0, 45], pivot=piv, **kw)

    def xtube(self, x0, x1, yc, zc, r, mat='metal', **kw):
        """A round-ish tube across the gun (x), e.g. a drum magazine."""
        s = 2 * r * 0.84
        self.box(x0, yc - s / 2, zc - s / 2, x1, yc + s / 2, zc + s / 2, mat, **kw)
        piv = [(x0 + x1) / 2, yc, zc]
        self.box(x0, yc - s / 2, zc - s / 2, x1, yc + s / 2, zc + s / 2, mat, rot=[45, 0, 0], pivot=piv, **kw)

    def ytube(self, y0, y1, xc, zc, r, mat='metal', **kw):
        s = 2 * r * 0.84
        self.box(xc - s / 2, y0, zc - s / 2, xc + s / 2, y1, zc + s / 2, mat, **kw)
        piv = [xc, (y0 + y1) / 2, zc]
        self.box(xc - s / 2, y0, zc - s / 2, xc + s / 2, y1, zc + s / 2, mat, rot=[0, 45, 0], pivot=piv, **kw)

    def rail(self, z0, z1, ytop, w=0.9, mat='rail', **kw):
        """Picatinny rail with teeth on top, ytop = top of the teeth."""
        self.zbar(z0, z1, ytop - 0.45, w, 0.5, mat, **kw)
        z = z0 + 0.15
        while z + 0.3 < z1:
            self.box(-w / 2 - 0.05, ytop - 0.2, z, w / 2 + 0.05, ytop, z + 0.3, mat, **kw)
            z += 0.6

    # -- output
    def build(self):
        atlas = Atlas(TEX_W)
        plan = []
        for bone, cube, mat in self.faces:
            sx, sy, sz = cube['size']
            dims = {'north': (sx, sy), 'south': (sx, sy), 'east': (sz, sy), 'west': (sz, sy), 'up': (sx, sz), 'down': (sx, sz)}
            uv = {}
            for face, (du, dv) in dims.items():
                pw, ph = max(1, round(du * PPU)), max(1, round(dv * PPU))
                r = atlas.alloc(pw, ph)
                uv[face] = {'uv': [r[0], r[1]], 'uv_size': [r[2], r[3]]}
                plan.append((r, mat, face, (du, dv)))
            cube['uv'] = uv
        H = atlas.height()
        # painted at P.HD x the UV resolution: TaCZ maps UVs by texture_width, so the extra pixels are finer detail
        img = np.zeros((H * P.HD, TEX_W * P.HD, 4), np.uint8)
        for r, mat, face, dims in plan:
            hd = tuple(v * P.HD for v in r)
            P.paint_face(img, hd, mat, face, self.pal, self.rng, dims, getattr(self, 'label', ''))
        tex = Image.fromarray(img, 'RGBA')
        geo = {
            'format_version': '1.12.0',
            'minecraft:geometry': [{
                'description': {'identifier': f'geometry.tacztycoon.{self.base_name}', 'texture_width': TEX_W, 'texture_height': H,
                                'visible_bounds_width': 4, 'visible_bounds_height': 2.5, 'visible_bounds_offset': [0, 0.75, 0]},
                'bones': [self._clean(b) for b in self.bones],
            }]}
        return geo, tex

    @staticmethod
    def _clean(b):
        out = {'name': b['name']}
        for k in ('parent', 'pivot', 'rotation', 'mirror'):
            if k in b and b[k] is not None:
                out[k] = b[k]
        if b.get('cubes'):
            out['cubes'] = b['cubes']
        return out


# ------------------------------------------------------------------------------------------------ icons
HIDDEN_IN_ICONS = ('mag_extended', 'mount', 'sight_folded', 'additional')


def icon_include(bones):
    def inc(n):
        chain = [n] + G.ancestors(bones, n)
        return not any(any(k in c for k in HIDDEN_IN_ICONS) for c in chain)
    return inc


def _uv_scale(geo, tex):
    return tex.size[0] / geo['minecraft:geometry'][0]['description']['texture_width']


def slot_icon(geo, tex):
    bones = geo['minecraft:geometry'][0]['bones']
    img = G.render(bones, tex, G.view_matrix(-90, 18, -28), (64, 64), include=icon_include(bones), margin=0.03,
                   ambient=0.7, light=(0.3, 0.9, 0.5), supersample=4, uv_scale=_uv_scale(geo, tex))
    return outline(img)


def hud_icon(geo, tex, size=(384, 128)):
    bones = geo['minecraft:geometry'][0]['bones']
    img = G.render(bones, tex, G.view_matrix(90, 0, 0), size, include=icon_include(bones), margin=0.04, supersample=2,
                   uv_scale=_uv_scale(geo, tex))
    a = np.asarray(img).copy()
    mask = a[..., 3] > 40
    a[..., :3] = 235
    a[..., 3] = np.where(mask, 255, 0)
    return Image.fromarray(a, 'RGBA')


def outline(img):
    """A 1px dark outline around the icon, like item sprites."""
    a = np.asarray(img).astype(np.int32)
    alpha = a[..., 3] > 60
    grown = alpha.copy()
    for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        grown |= np.roll(np.roll(alpha, dy, 0), dx, 1)
    edge = grown & ~alpha
    out = a.copy()
    out[edge] = [14, 14, 18, 230]
    return Image.fromarray(out.clip(0, 255).astype(np.uint8), 'RGBA')
