"""
Mesh Forge: TaCZ Tycoon's custom gun models built from free, public-domain (CC0) low-poly gun meshes, by Quaternius
(his "Ultimate Guns" pack) and Kenney (his "Weapon Pack"): see meshes/CREDITS.md.

Each mesh is turned into a TaCZ Bedrock model on the skeleton of the TaCZ gun the custom gun is based on, so TaCZ's
own animations, hands, cameras and sounds for that gun line up with it:

  * it is scaled and placed so that its pistol grip and its magazine sit where the base gun's are (where the animated
    hands hold it and reload it); a pistol by its grip and its muzzle;
  * it is voxelised (a solid, not a shell) at a quarter of a model unit or so and merged back into as few boxes as will
    do, each bone on its own;
  * its magazine is cut out into the base gun's magazine bone (and moved onto the base's magazine well), so a reload
    pulls that magazine; a pistol's slide goes into the slide bone, a break-action's barrels into its barrel bone, a
    feed cover into its cover bone;
  * a charging handle (or a cocking handle, or a pull) is made where the base gun's is, in that bone, so the hand that
    racks it in the animation closes on it;
  * a front post and a rear notch are added on the line of sight, the iron sight bone is set just above the top of the
    gun, and the muzzle, flash and scope mount bones go where this gun's muzzle and top are;
  * every visible face of every box is painted texel by texel from the voxels themselves: the material under it, its
    neighbours (bevelled edges catching the light, seams where two materials meet, shadow in the corners), wood grain,
    brushed metal and stippled polymer that run on from one box to the next, worn edges, and a maker's mark.

Output is the same as forge.Model.build(): a Bedrock geometry dict and a PIL texture; datagen.py writes the files.
Needs trimesh and scipy (pip), and the meshes in meshes/.
"""
import copy
import math
import os
import zlib

import numpy as np
import scipy.ndimage as ndi
import trimesh
from PIL import Image

import forge as F
import geo as G
import paint as P

HERE = os.path.dirname(os.path.abspath(__file__))
MESHES = os.path.join(HERE, 'meshes')
TEX_W = 512
HD = 2

# what each source material is made of (overridable per gun)
MATERIALS = {
    'Black': 'furniture', 'Black2': 'furniture', 'dark': 'furniture', 'Grey': 'furniture:grey', 'grey': 'metal',
    'DarkMetal': 'dark', 'greyDark': 'dark', 'Metal': 'metal', 'LightMetal': 'steel', 'metal': 'metal',
    'Wood': 'wood', 'DarkWood': 'wood:dark', 'wood': 'wood', 'Glass': 'glass', 'Green': 'accent', 'green': 'accent',
    'Main': 'accent', 'MainDark': 'dark', 'MainLight': 'furniture:grey', 'red': 'accent', 'white': 'steel', 'yellow': 'gold',
}


# ------------------------------------------------------------------------------------------------ the source mesh
def load(src):
    """[(material, mesh)] in the gun's own frame: x along it (the muzzle toward +x), y up, z across."""
    path = os.path.join(MESHES, src + '.glb')
    sc = trimesh.load(path)
    out = []
    for g in sc.dump():
        mat = getattr(g.visual.material, 'name', None) if hasattr(g.visual, 'material') else None
        name = g.metadata.get('name') if g.metadata else None
        key = name if name in MATERIALS else (mat if mat in MATERIALS else (name or mat or 'Metal'))
        m = g.copy()
        m.merge_vertices()
        if src.startswith('k-'):
            # Kenney's guns lie along +z with x across: turn them to x along
            v = m.vertices.copy()
            m.vertices = np.stack([v[:, 2], v[:, 1], -v[:, 0]], axis=1)
        out.append((key, m))
    return out


def side_profile(parts, n=240):
    """Side view occupancy (x columns, y rows) of the source, and its frame: (occ, x0, y0, step)."""
    from PIL import ImageDraw
    allv = np.vstack([m.vertices for _, m in parts])
    lo, hi = allv.min(0), allv.max(0)
    step = (hi[0] - lo[0]) / n
    ny = int((hi[1] - lo[1]) / step) + 3
    im = Image.new('L', (n + 3, ny), 0)
    d = ImageDraw.Draw(im)
    for _, m in parts:
        for f in m.faces:
            v = m.vertices[f]
            d.polygon([((p[0] - lo[0]) / step, (p[1] - lo[1]) / step) for p in v], fill=255)
    return np.array(im).T > 0, lo, step


def anchors(parts, kind, bullpup=False, override=None):
    """Source-frame points: muzzle tip (x), bore height (y), grip centre (x, bottom y), magazine centre (x) and its span."""
    occ, lo, step = side_profile(parts)
    nx = occ.shape[0]
    cols = [np.nonzero(occ[x])[0] for x in range(nx)]
    filled = np.array([len(c) > 0 for c in cols])
    miny = np.array([c.min() if len(c) else 10 ** 6 for c in cols], float)
    maxy = np.array([c.max() if len(c) else -1 for c in cols], float)
    xs = np.nonzero(filled)[0]
    x_tip = xs.max()
    tip = [x for x in range(x_tip - 3, x_tip + 1) if filled[x]]
    bore = float(np.median([(miny[x] + maxy[x]) / 2 for x in tip]))
    length = xs.max() - xs.min()
    # the receiver's underside: well up in the middle stretch
    mid = [x for x in xs if xs.min() + 0.15 * length < x < xs.min() + 0.85 * length]
    recv = float(np.percentile([miny[x] for x in mid], 75))
    deep = [x for x in xs if miny[x] < recv - 0.07 * length and x > xs.min() + 0.04 * length]
    runs = []
    for x in deep:
        if runs and x - runs[-1][-1] <= 1:
            runs[-1].append(x)
        else:
            runs.append([x])
    runs = [r for r in runs if len(r) >= 3]
    info = {'bore': bore, 'recv': recv, 'runs': [(r[0], r[-1], float(recv - min(miny[x] for x in r))) for r in runs]}
    o = override or {}
    to_x = lambda c: lo[0] + c * step  # noqa: E731
    to_y = lambda c: lo[1] + c * step  # noqa: E731
    res = {'tip': to_x(x_tip + 0.5), 'bore': to_y(bore + 0.5), 'recv': to_y(recv), 'length': length * step, 'lo': lo, 'step': step}
    if kind == 'pistol':
        r = max(runs, key=lambda r: len(r) * (recv - min(miny[x] for x in r))) if runs else [xs.min(), xs.min() + 5]
        res['grip'] = to_x((r[0] + r[-1]) / 2 + 0.5)
        res['grip_bottom'] = to_y(min(miny[x] for x in r))
        res['mag'] = res['grip']
        res['mag_span'] = (to_x(r[0]), to_x(r[-1] + 1))
    elif runs:
        # the grip: the narrower drop nearest the back (nearest the front in a bullpup); the magazine: the next drop forward
        # (back, in a bullpup) of it
        order = sorted(runs, key=lambda r: r[0], reverse=bullpup)
        if not bullpup:
            # a drop at the very back is the heel of a stock, not a grip
            order = [r for r in order if r[0] > xs.min() + 0.12 * length] or order
        g = None
        for r in order:
            if (r[-1] - r[0]) * step < 0.22 * length * step:
                g = r
                break
        g = g or order[0]
        rest = [r for r in runs if r is not g and ((r[0] > g[-1]) if not bullpup else (r[-1] < g[0]))]
        m = min(rest, key=lambda r: abs((r[0] + r[-1]) / 2 - (g[0] + g[-1]) / 2)) if rest else None
        res['grip'] = to_x((g[0] + g[-1]) / 2 + 0.5)
        res['grip_bottom'] = to_y(min(miny[x] for x in g))
        if m is not None:
            res['mag'] = to_x((m[0] + m[-1]) / 2 + 0.5)
            res['mag_span'] = (to_x(m[0]), to_x(m[-1] + 1))
    for k, v in o.items():
        # overrides are fractions of the length from the back (x) or of the height from the bottom (y)
        if k in ('grip', 'mag'):
            res[k] = lo[0] + v * length * step
        elif k == 'mag_span':
            res[k] = (lo[0] + v[0] * length * step, lo[0] + v[1] * length * step)
        else:
            res[k] = v
    res['info'] = info
    return res


# ------------------------------------------------------------------------------------------------ voxels
class Vox:
    """A voxel grid in model space: cell (i, j, k) spans x0 + i*q .. +q (and so on)."""

    def __init__(self, lo, hi, q):
        self.q = q
        self.o = np.floor(np.array(lo) / q) * q - q
        n = np.ceil((np.array(hi) - self.o) / q).astype(int) + 2
        self.n = n
        self.mat = np.zeros(n, np.int16)     # 0 empty, else material index
        self.bone = np.zeros(n, np.int16)    # bone index (into Builder.bone_names)

    def idx(self, p):
        return np.floor((np.asarray(p) - self.o) / self.q).astype(int)

    def centre(self, i, j, k):
        return self.o + (np.array([i, j, k]) + 0.5) * self.q


def surface_points(mesh, spacing):
    """Points covering every triangle no further apart than `spacing`."""
    out = []
    tri = mesh.triangles
    for t in tri:
        e = max(np.linalg.norm(t[1] - t[0]), np.linalg.norm(t[2] - t[1]), np.linalg.norm(t[0] - t[2]))
        n = max(1, int(math.ceil(e / spacing)))
        ii, jj = np.meshgrid(np.arange(n + 1), np.arange(n + 1))
        m = ii + jj <= n
        a, b = ii[m] / n, jj[m] / n
        out.append(t[0] + a[:, None] * (t[1] - t[0]) + b[:, None] * (t[2] - t[0]))
    return np.vstack(out) if out else np.zeros((0, 3))


def voxelise(parts, xf, q, mats):
    """Solid voxels in model space. parts: [(material key, mesh)]; xf: source -> model point function."""
    moved = []
    for key, m in parts:
        mm = m.copy()
        mm.vertices = xf(mm.vertices)
        moved.append((key, mm))
    allv = np.vstack([m.vertices for _, m in moved])
    vox = Vox(allv.min(0), allv.max(0), q)
    votes = {}
    shell = np.zeros(vox.n, bool)
    for key, m in moved:
        mi = mats.index(key)
        pts = surface_points(m, q * 0.4)
        ijk = vox.idx(pts)
        ijk = ijk[(ijk >= 0).all(1) & (ijk < vox.n).all(1)]
        shell[ijk[:, 0], ijk[:, 1], ijk[:, 2]] = True
        # material votes: the part with fewer cells wins a shared cell (details over bulk)
        u, c = np.unique(ijk, axis=0, return_counts=True)
        area = len(u)
        for cell in map(tuple, u):
            prev = votes.get(cell)
            if prev is None or area < prev[1]:
                votes[cell] = (mi, area)
    solid = ndi.binary_fill_holes(shell)
    # interior cells take the material of the nearest shell cell
    _d, (ii, jj, kk) = ndi.distance_transform_edt(~shell, return_indices=True)
    mat_shell = np.zeros(vox.n, np.int16)
    for (i, j, k), (mi, _a) in votes.items():
        mat_shell[i, j, k] = mi + 1
    vox.mat = np.where(solid, mat_shell[ii, jj, kk], 0).astype(np.int16)
    return vox


def greedy_boxes(mask):
    """Merge a 3D boolean grid into boxes: [(i0, j0, k0, i1, j1, k1)] (exclusive ends)."""
    m = mask.copy()
    nx, ny, nz = m.shape
    out = []
    for i in range(nx):
        for j in range(ny):
            k = 0
            while k < nz:
                if not m[i, j, k]:
                    k += 1
                    continue
                k1 = k
                while k1 < nz and m[i, j, k1]:
                    k1 += 1
                j1 = j + 1
                while j1 < ny and m[i, j1, k:k1].all():
                    j1 += 1
                i1 = i + 1
                while i1 < nx and m[i1, j:j1, k:k1].all():
                    i1 += 1
                m[i:i1, j:j1, k:k1] = False
                out.append((i, j, k, i1, j1, k1))
                k = k1
    return out


# ------------------------------------------------------------------------------------------------ painting
WOOD = [F.hexc(c) for c in ('#3a1f10', '#5c3218', '#7a4522', '#9a5c30', '#b87842')]
WOOD_DARK = [F.hexc(c) for c in ('#24130a', '#3a2010', '#522c16', '#6a3a1e', '#84502c')]
GOLD = [F.hexc(c) for c in ('#5a3a00', '#9a6a08', '#d4a020', '#f4d050', '#fff4b0')]
BONE = [F.hexc(c) for c in ('#5a5040', '#8a7c60', '#b8a888', '#d8ccb0', '#f0e8d8')]
RUBBER = [F.hexc(c) for c in ('#0c0c0e', '#151518', '#1e1e22', '#28282e', '#34343c')]
ICE = [F.hexc(c) for c in ('#3a6a9a', '#5a90c0', '#8ac0e8', '#c0e4ff', '#f4fbff')]


def ramp(kind, pal):
    base, _, opt = kind.partition(':')
    if base == 'metal':
        return pal.metal
    if base == 'dark':
        return [F.shade(c, 0.72) for c in pal.metal]
    if base == 'steel':
        return [F.mix(c, (205, 212, 222), 0.3) for c in pal.metal]
    if base == 'furniture':
        return [F.mix(c, (120, 124, 128), 0.35) for c in pal.furniture] if opt == 'grey' else pal.furniture
    if base == 'accent':
        return pal.accent
    if base == 'wood':
        return WOOD_DARK if opt == 'dark' else WOOD
    if base == 'gold':
        return GOLD
    if base == 'bone':
        return BONE
    if base == 'ice':
        return ICE
    if base == 'rubber':
        return RUBBER
    if base in ('glow', 'glass'):
        g = pal.glow
        return [F.shade(g[0], 0.5), g[0], g[1], g[2], g[2]]
    return pal.metal


def h3(i, j, k, s=0):
    """A stable hash of a cell (0..1)."""
    v = (int(i) * 73856093) ^ (int(j) * 19349663) ^ (int(k) * 83492791) ^ (int(s) * 2654435761)
    return (((v & 0xFFFFFFFF) * 2654435761) & 0xFFFFFFFF) / 4294967295.0


# face -> (u axis, v axis, normal) as cell steps; u runs left to right, v top to bottom of the face's texture
FACE_AXES = {}
for _f, (_corners, _n) in G.FACES.items():
    c = G.box_corners([0, 0, 0], [1, 1, 1])
    tl, tr, bl = c[_corners[0]], c[_corners[1]], c[_corners[3]]
    FACE_AXES[_f] = (np.round(tr - tl).astype(int), np.round(bl - tl).astype(int), np.array(_n))


def paint_face(img, rect, face, box, vox, bone_id, kinds, pal, label_cells):
    """Paint one face of a box, texel by texel from the voxels it covers. rect is in UV texels."""
    i0, j0, k0, i1, j1, k1 = box
    u, v, n = FACE_AXES[face]
    # the face's top-left cell, in cell coordinates
    c = G.box_corners([i0, j0, k0], [i1 - i0, j1 - j0, k1 - k0])
    tl = c[G.FACES[face][0][0]]
    w, h = rect[2], rect[3]
    x0, y0 = rect[0] * HD, rect[1] * HD
    lit = {'up': 1.12, 'down': 0.68, 'east': 0.98, 'west': 0.98, 'north': 0.9, 'south': 0.86}[face]
    nx, ny, nz = vox.n
    occ = vox.mat > 0
    same = (vox.bone == bone_id) & occ

    def filled(p, own=False):
        a, b, cc = p
        if a < 0 or b < 0 or cc < 0 or a >= nx or b >= ny or cc >= nz:
            return False
        return bool(same[a, b, cc] if own else occ[a, b, cc])

    block = np.zeros((h * HD, w * HD, 3), np.float32)
    for ty in range(h):
        for tx in range(w):
            # the cell under this texel: from the face's corner, tx along u and ty along v, one step inside the face
            corner = tl + u * tx + v * ty
            cell = np.floor(corner + (u + v) * 0.5 - n * 0.5).astype(int)
            a, b, cc = cell
            mi = vox.mat[a, b, cc] if 0 <= a < nx and 0 <= b < ny and 0 <= cc < nz else 0
            kind = kinds[mi - 1] if mi > 0 else 'metal'
            rp = ramp(kind, pal)
            base = np.array(rp[3 if face == 'up' else 1 if face == 'down' else 2], np.float32)
            out = cell + n
            # shadow where other cells crowd the space in front of this face (inside corners)
            crowd = sum(filled(out + d) for d in (u, -u, v, -v))
            ao = 1.0 - 0.1 * crowd
            # mottling, and the grain of the material, in world space so it runs on across boxes
            r = h3(a, b, cc)
            col = base * lit * ao * (0.95 + 0.1 * r)
            kb = kind.split(':')[0]
            if kb == 'wood':
                g = math.sin(b * 1.9 + math.sin(cc * 0.35 + a * 0.7) * 2.2 + r * 0.6)
                col *= 0.9 + 0.1 * g
            elif kb in ('metal', 'dark', 'steel'):
                col *= 0.97 + 0.06 * h3(a, b, 0, 7)  # brushed along the gun
            elif kb in ('furniture', 'accent'):
                col *= 0.96 + 0.05 * h3(a, b, cc, 3)
            elif kb == 'glow':
                # the element's colour, with brighter sparks running through it
                col = np.array(rp[4] if h3(a, b, cc, 13) < 0.14 else rp[2], np.float32) * (0.92 + 0.16 * r)
            elif kb == 'glass':
                col = np.array(rp[1], np.float32) * (0.9 + 0.2 * r)
            # this texel's own 2x2 (HD) pixels: bevels on open edges, seams where the material changes
            px = np.repeat(np.repeat(col[None, None, :], HD, 0), HD, 1)
            for d, rows, gain in ((-v, (slice(0, 1), slice(None)), 1.22), (v, (slice(HD - 1, HD), slice(None)), 0.72),
                                  (-u, (slice(None), slice(0, 1)), 1.1), (u, (slice(None), slice(HD - 1, HD)), 0.82)):
                nb = cell + d
                if not filled(nb):
                    # an open edge: bevel (worn bright on metal now and then)
                    if gain > 1.0 and kb in ('metal', 'dark', 'steel', 'accent') and h3(a, b, cc, 11) < 0.35:
                        px[rows] = np.array(rp[4], np.float32)
                    else:
                        px[rows] *= gain
                elif filled(nb + n):
                    px[rows] *= 0.85  # it steps up here: a crease
                else:
                    nm = vox.mat[nb[0], nb[1], nb[2]]
                    if nm != mi:
                        px[rows] *= 0.62  # a seam between two materials
            if kb in ('furniture', 'accent') and HD >= 2 and h3(a, b, cc, 5) < 0.3:
                px[int(h3(a, b, cc, 6) * HD), int(h3(a, b, cc, 8) * HD)] *= 0.86  # stipple
            if (a, b, cc, face) in label_cells:
                px *= 0.74  # an engraved letter
            block[ty * HD:(ty + 1) * HD, tx * HD:(tx + 1) * HD] = px
    img[y0:y0 + h * HD, x0:x0 + w * HD, :3] = block.clip(0, 255).astype(np.uint8)
    img[y0:y0 + h * HD, x0:x0 + w * HD, 3] = 255


def label_cells(vox, kinds, text, side='west'):
    """Cells of the largest flat metal stretch on the receiver's side where the maker's mark is engraved."""
    if not text:
        return set()
    occ = vox.mat > 0
    nx, ny, nz = vox.n
    best = None
    # the outer surface on the chosen side: for each (b, c) the first filled cell from that side
    first = np.full((ny, nz), -1)
    rng = range(nx) if side == 'west' else range(nx - 1, -1, -1)
    for a in rng:
        m = occ[a] & (first == -1)
        first[m] = a
    metalish = {i + 1 for i, k in enumerate(kinds) if k.split(':')[0] in ('metal', 'dark', 'steel', 'accent')}
    # a 5-row band of the same depth, as long as possible
    for b in range(ny - 5):
        run = 0
        for cc in range(nz):
            ok = True
            for bb in range(b, b + 5):
                a = first[bb, cc]
                a0 = first[b, cc]
                if a < 0 or a != a0 or vox.mat[a, bb, cc] not in metalish or vox.mat[a, bb, cc] != vox.mat[a0, b, cc] \
                        or (run and vox.mat[a, bb, cc] != run_mat):
                    ok = False
                    break
            run = run + 1 if ok else 0
            if run == 1:
                run_mat = vox.mat[first[b, cc], b, cc]
            if run >= 4 * len(text) + 2 and (best is None or run > best[3]):
                best = (b, cc - run + 1, first[b, cc], run)
    if best is None:
        return set()
    b, c0, a, run = best
    cells = set()
    width = 4 * len(text) - 1
    start = c0 + (run - width) // 2
    face = 'west' if side == 'west' else 'east'
    for t, ch in enumerate(text.upper()):
        pat = P.FONT.get(ch, P.FONT[' '])
        for r in range(5):
            for col in range(3):
                if pat[r * 3 + col] == '1':
                    # west face: text read from the left side, the muzzle (-z) on the left... runs along -z
                    cz = start + t * 4 + col if side == 'west' else start + width - 1 - (t * 4 + col)
                    cells.add((a, b + 4 - r, cz, face))
    return cells


# ------------------------------------------------------------------------------------------------ the builder
HANDLE_WORDS = ('pull', 'charge', 'charger', 'handle', 'fix', 'lever', 'bolt_cover')
MOVE_WORDS = ('slide', 'cap', 'cover', 'barrel', 'front_part', 'hammer')


def build(gid, spec, skeleton, parts_measure, theme, label=''):
    """Build the gun; a gun so busy its texture would pass 1024 pixels tall is built again with coarser voxels."""
    spec = dict(spec)
    q = spec.get('q', 0.25)
    for _ in range(4):
        spec['q'] = q
        geo, tex, stats = _build(gid, spec, skeleton, parts_measure, theme, label)
        if tex.size[1] <= 1024:
            break
        q = round(q * 1.25, 4)
    stats['q'] = q
    return geo, tex, stats


def _build(gid, spec, skeleton, parts_measure, theme, label=''):
    """spec: {'src', 'kind' (pistol, long, launcher), 'mats': {key: kind}, 'q', 'bullpup', 'anchors': {...},
    'drop_above': y fraction (scopes off), 'glow': element}; skeleton: tacz_skeletons.json entry (+ '_base');
    parts_measure: tacz_parts.json entry; theme: the gun's palette colours."""
    base = skeleton['_base']
    kind = spec.get('kind', 'long')
    pal = F.Palette(theme, glow=__import__('designs').ELEMENT_GLOW.get(spec.get('glow', 'blaze')), metal=spec.get('metal'),
                    furniture=spec.get('furniture_colors'))
    parts = load(spec['src'])
    # scopes and their mounts off (TaCZ fits its own): anything wholly above the given height
    if spec.get('drop_above') is not None:
        allv = np.vstack([m.vertices for _, m in parts])
        cut = allv[:, 1].min() + spec['drop_above'] * (allv[:, 1].max() - allv[:, 1].min())
        kept = []
        for key, m in parts:
            for c in m.split(only_watertight=False):
                if c.vertices[:, 1].min() < cut:
                    kept.append((key, c))
        parts = kept
    if spec.get('drop'):
        parts = [(k, m) for k, m in parts if k not in spec['drop']]
    if spec.get('drop_boxes'):
        # pieces (bipods and the like) inside boxes given as fractions of the source's length (x) and height (y)
        allv = np.vstack([m.vertices for _, m in parts])
        lo3, hi3 = allv.min(0), allv.max(0)
        kept = []
        for key, m in parts:
            for c in m.split(only_watertight=False):
                cx, cy = (c.vertices[:, 0].mean() - lo3[0]) / (hi3[0] - lo3[0]), (c.vertices[:, 1].mean() - lo3[1]) / (hi3[1] - lo3[1])
                if not any(b[0] <= cx <= b[1] and b[2] <= cy <= b[3] for b in spec['drop_boxes']):
                    kept.append((key, c))
        parts = kept
    A = anchors(parts, kind, spec.get('bullpup', False), spec.get('anchors'))
    sk = skeleton
    muzzle = np.array(sk['muzzle'], float)
    mb = sk.get('mag_box')
    grip_b = (parts_measure.get('grip') or {})
    # the fit: z(x) = c0 - s * x (the muzzle toward -z), y = y0 + s * (y - bore), x = s * (z - zc)
    # by the grip and the muzzle (far apart, so a steady fit; the magazine is cut free and set in the base's well
    # anyway), or by the grip and the magazine where a spec asks for it
    if kind == 'pistol' or not mb or 'mag' not in A or not grip_b or spec.get('fit', 'muzzle') == 'muzzle':
        zg = grip_b.get('z') if grip_b else None
        if zg is None:
            zg = (mb[2] + mb[5]) / 2 if mb else sk['body_box'][5] * 0.6
        s = (zg - muzzle[2]) / max(1e-6, A['tip'] - A['grip'])
        c0 = zg + s * A['grip']
    else:
        zg, zm = grip_b['z'], (mb[2] + mb[5]) / 2
        s = (zg - zm) / max(1e-6, A['mag'] - A['grip'])
        c0 = zg + s * A['grip']
        # a fit that would make the gun absurdly long or short falls back to grip and muzzle
        span = s * A['length']
        body = sk['body_box'][5] - sk['body_box'][2]
        if not 0.55 < span / body < 1.7:
            s = (zg - muzzle[2]) / max(1e-6, A['tip'] - A['grip'])
            c0 = zg + s * A['grip']
    allv = np.vstack([m.vertices for _, m in parts])
    zc = (allv[:, 2].min() + allv[:, 2].max()) / 2
    y_bore = muzzle[1] + spec.get('lift', 0.0)
    # no taller over the bore than the hip camera allows: a boxy gun that would rise into the view from the hip is made
    # smaller about its grip (where the hand holds it, so the hand still does)
    idle = sk.get('idle_view')
    if idle and kind != 'pistol':
        room = idle[1] - 0.6 - y_bore
        # the bulk behind the hand (stock, receiver), not thin sights or handles
        back = allv[allv[:, 0] < A['grip'] + 0.05 * A['length']]
        rise = s * (float(np.percentile(back[:, 1], 97)) - A['bore']) if len(back) > 20 else 0.0
        if rise > room > 0:
            s *= max(0.72, room / rise)
            print(f'meshforge: {gid} made {max(0.72, room / rise):.2f} the size to keep out of the hip view')
    s *= spec.get('scale', 1.0)
    c0 = zg + s * A['grip']

    # no fatter than the base gun's hip camera allows (it sits off to one side) nor than a real gun: low-poly guns run
    # thick, so a wide one is slimmed across (its side view is kept)
    hw = float(np.percentile(np.abs(allv[:, 2] - zc), 99)) or 1.0
    idle_x = abs((sk.get('idle_view') or [2.5])[0])
    cap = spec.get('half_width', max(0.9, min(idle_x - 0.55, 1.6)))
    sx = min(s, cap / hw)

    def xf(p):
        p = np.asarray(p, float)
        return np.stack([sx * (p[:, 2] - zc), y_bore + s * (p[:, 1] - A['bore']), c0 - s * p[:, 0]], axis=1)

    q = spec.get('q', 0.25)
    keys = sorted({k for k, _ in parts})
    vox = voxelise(parts, xf, q, keys)
    # parts cut away by hand (a carry handle over the sight line, a stock that reaches back past the cheek): boxes in
    # fractions of the source's length (x, from the back) and height (y, from the bottom)
    if spec.get('cut_boxes'):
        lo3, hi3 = allv.min(0), allv.max(0)
        ci = np.arange(vox.n[1]) * q + vox.o[1] + q / 2
        ck = np.arange(vox.n[2]) * q + vox.o[2] + q / 2
        fy = ((ci - y_bore) / s + A['bore'] - lo3[1]) / (hi3[1] - lo3[1])
        fx = ((c0 - ck) / s - lo3[0]) / (hi3[0] - lo3[0])
        for bx in spec['cut_boxes']:
            # a box on the source's edge reaches past it (voxels overhang the mesh a little)
            e = lambda v, lo: v - 0.1 if lo and v <= 0.0 else (v + 0.1 if not lo and v >= 1.0 else v)  # noqa: E731
            my = (fy >= e(bx[2], True)) & (fy <= e(bx[3], False))
            mx = (fx >= e(bx[0], True)) & (fx <= e(bx[1], False))
            vox.mat[:, my[:, None] & mx[None, :]] = 0
    # stray bits left floating (the foot of a scope mount, a sling loop cut free): gone
    lab, nlab = ndi.label(vox.mat > 0)
    if nlab > 1:
        sizes = ndi.sum(np.ones_like(lab), lab, range(1, nlab + 1))
        for i, sz in enumerate(sizes):
            if sz < 0.02 * sizes.max():
                vox.mat[lab == i + 1] = 0
    mats = spec.get('mats', {})
    kinds = [mats.get(k, MATERIALS.get(k, 'metal')) for k in keys]

    # ---- the barrel: whatever lies close round the bore in the front third is barrel steel, whatever the mesh called it
    if spec.get('barrel', True) and kind != 'launcher':
        if 'barrel' not in kinds:
            keys.append('_barrel')
            kinds.append(spec.get('barrel_kind', 'dark'))
        bi_ = kinds.index(spec.get('barrel_kind', 'dark')) + 1 if spec.get('barrel_kind', 'dark') in kinds else len(kinds)
        occ0 = vox.mat > 0
        kk = np.nonzero(occ0.any((0, 1)))[0]
        zf = vox.o[2] + kk.min() * q
        zb = vox.o[2] + (kk.max() + 1) * q
        ci = np.arange(vox.n[0]) * q + vox.o[0] + q / 2
        cj = np.arange(vox.n[1]) * q + vox.o[1] + q / 2
        ck = np.arange(vox.n[2]) * q + vox.o[2] + q / 2
        X, Y, Z = np.meshgrid(ci, cj, ck, indexing='ij')
        near = (X ** 2 + (Y - y_bore) ** 2 < spec.get('barrel_r', 0.55) ** 2) & (Z < zf + (zb - zf) * spec.get('barrel_len', 0.3))
        # only where the gun is slim there (the barrel itself, not a handguard round it)
        slim = np.zeros(vox.n[2], bool)
        for k in range(vox.n[2]):
            slim[k] = occ0[:, :, k].sum() * q * q < spec.get('barrel_area', 1.6)
        vox.mat[near & occ0 & slim[None, None, :]] = bi_

    # ---- bones: the base skeleton, cubes emptied
    bones = []
    for b in sk['bones']:
        nb = {kk: copy.deepcopy(vv) for kk, vv in b.items()}
        nb['cubes'] = []
        bones.append(nb)
    by = {b['name']: b for b in bones}
    tr = G.bone_transforms(bones)

    def plain(name):
        return name in tr and np.allclose(tr[name].m, np.eye(3), atol=1e-6)
    main = sk['main']
    names = [main]
    vox.bone[:] = 0

    def assign(name, mask):
        if name not in names:
            names.append(name)
        vox.bone[mask & (vox.mat > 0)] = names.index(name)

    def cells_in(box, grow=0.0):
        lo = vox.idx(np.array(box[:3]) - grow)
        hi = vox.idx(np.array(box[3:]) + grow) + 1
        lo = np.clip(lo, 0, vox.n)
        hi = np.clip(hi, 0, vox.n)
        m = np.zeros(vox.n, bool)
        m[lo[0]:hi[0], lo[1]:hi[1], lo[2]:hi[2]] = True
        return m

    def add_box(box, kind_name):
        """Solid cells of a new material over a model-space box (a generated part)."""
        if kind_name not in kinds:
            keys.append('_' + kind_name)
            kinds.append(kind_name)
        mi = kinds.index(kind_name) + 1
        m = cells_in(box)
        vox.mat[m] = mi
        return m

    # ---- the magazine: cut out under the receiver and moved onto the base's magazine well
    cont = sk.get('magazine')
    std = 'mag_standard' if 'mag_standard' in by else cont
    if mb and std and plain(std):
        mzs = vox.idx([0, 0, mb[2]])[2], vox.idx([0, 0, mb[5]])[2]
        if kind == 'pistol':
            # inside the grip: a magazine just inside it, its base plate a hair below
            mag_box = [mb[0] + 0.12, mb[1] - 0.1, mb[2] + 0.15, mb[3] - 0.12, mb[4] - 0.3, mb[5] - 0.15]
            m = add_box(mag_box, 'dark')
            assign(std, m)
        else:
            src_span = A.get('mag_span')
            if 'mag' not in A:
                src_span = None
            if 'mag' not in A and spec.get('make_mag', True):
                # this gun has no magazine of its own but the base reloads one: a box magazine with a base plate
                mk = spec.get('mag_kind', 'dark')
                x0, y0, z0, x1, y1, z1 = mb
                # no wider, taller or longer than this gun is there: it sits up inside a stock, its floor plate showing
                there = cells_in([-20, -50, z0, 20, 50, z1]) & (vox.mat > 0)
                if there.any():
                    ii, jj, kk = np.nonzero(there)
                    gx0, gx1 = vox.o[0] + ii.min() * q, vox.o[0] + (ii.max() + 1) * q
                    gtop = vox.o[1] + (jj.max() + 1) * q
                    gz0, gz1 = vox.o[2] + kk.min() * q, vox.o[2] + (kk.max() + 1) * q
                    if gx1 - gx0 > 0.8:
                        x0, x1 = max(x0, gx0 + 0.12), min(x1, gx1 - 0.12)
                    y1 = min(y1, gtop - 0.3)
                    z0, z1 = max(z0, gz0 + 0.3), min(z1, gz1 - 0.3)
                m = add_box([x0 + 0.1, y0 + 0.25, z0 + 0.1, x1 - 0.1, y1, z1 - 0.1], mk)
                m |= add_box([x0, y0, z0, x1, y0 + 0.25, z1], 'metal')
                assign(std, m)
            else:
                if src_span:
                    z0 = c0 - s * src_span[1]
                    z1 = c0 - s * src_span[0]
                else:
                    z0, z1 = mb[2], mb[5]
                top = mb[4]
                # cut just under this gun's own receiver, then set on the base's magazine well
                cut_top = min(y_bore + s * (A['recv'] - A['bore']) - q * 0.5, top + 1.0)
                m = cells_in([-20, -50, z0 - q, 20, cut_top, z1 + q])
                m &= vox.mat > 0
                if m.sum() > 8:
                    # move it so its top middle sits on the base's magazine well
                    ii, jj, kk = np.nonzero(m)
                    cz = (kk.min() + kk.max() + 1) / 2 * q + vox.o[2]
                    ty = (jj.max() + 1) * q + vox.o[1]
                    dz = int(round(((mb[2] + mb[5]) / 2 - cz) / q))
                    dy = int(round((top - ty) / q))
                    mat_cut = np.where(m, vox.mat, 0)
                    vox.mat[m] = 0
                    shifted = np.roll(np.roll(mat_cut, dz, 2), dy, 1)
                    put = shifted > 0
                    vox.mat[put] = shifted[put]
                    assign(std, put)
                elif spec.get('make_mag', True):
                    m = add_box([mb[0], mb[1], mb[2], mb[3], mb[4], mb[5]], spec.get('mag_kind', 'dark'))
                    assign(std, m)
    # ---- moving parts: slides, covers, barrels go where the base's are; handles are made where the base's are
    for pname, pm in (parts_measure.get('parts') or {}).items():
        if pname not in by or not plain(pname):
            continue
        low = pname.lower()
        box = pm['box']
        if any(w in low for w in HANDLE_WORDS) and box[4] > muzzle[1] - 0.2:
            # a handle (above the bore: a charging handle, not a handguard): a small grip at the back/outer end of its reach
            x0, y0, z0, x1, y1, z1 = box
            hb = [x0, y0 + (y1 - y0) * 0.35, z1 - min(1.0, (z1 - z0) * 0.4), x1, y1, z1]
            # set it down on this gun's own receiver when the base's handle would float above it
            under = cells_in([min(x0, -0.3), -50, hb[2], max(x1, 0.3), 50, hb[5]]) & (vox.mat > 0) & (vox.bone == 0)
            if under.any():
                top_here = (np.nonzero(under)[1].max() + 1) * q + vox.o[1]
                if hb[1] > top_here + 0.2:
                    hh = hb[4] - hb[1]
                    hb[1], hb[4] = top_here - 0.1, top_here - 0.1 + min(hh, 0.6)
            m = add_box(hb, 'dark')
            # a rod forward from it to wherever this gun's body is at that height, so it is fixed to something
            ym = (hb[1] + y1) / 2
            xm = 0.0 if x0 < 0 < x1 else (x0 + x1) / 2
            ci, cj, ck = vox.idx([xm, ym, hb[2]])
            ci, cj, ck = (min(max(int(v), 0), n - 1) for v, n in zip((ci, cj, ck), vox.n))
            k_end = ck
            while k_end > 0 and k_end > vox.idx([0, 0, z0])[2] and not (vox.mat[ci, cj, k_end - 1] > 0 and vox.bone[ci, cj, k_end - 1] == 0):
                k_end -= 1
            if k_end < ck and (ck - k_end) * q < 3.0:
                rz0 = vox.o[2] + k_end * q
                m |= add_box([xm - 0.25, ym - 0.2, rz0, xm + 0.25, ym + 0.2, hb[2] + q], 'dark')
            assign(pname, m)
        elif 'bolt' in low:
            # an inner bolt: nothing to see, unless its handle sticks out past the side of this gun
            occ_x = np.nonzero((vox.mat > 0).any((1, 2)))[0]
            gx0, gx1 = vox.o[0] + occ_x.min() * q, vox.o[0] + (occ_x.max() + 1) * q
            x0, y0, z0, x1, y1, z1 = box
            ym = (y0 + y1) / 2
            if x0 < gx0 - 0.6:
                assign(pname, add_box([x0, ym - 0.35, z1 - 1.0, gx0 + q, ym + 0.35, z1 - 0.2], 'dark'))
            if x1 > gx1 + 0.6:
                assign(pname, add_box([gx1 - q, ym - 0.35, z1 - 1.0, x1, ym + 0.35, z1 - 0.2], 'dark'))
        elif any(w in low for w in MOVE_WORDS):
            m = cells_in(box, 0.05) & (vox.bone == 0)
            if pname == 'hammer' and (m & (vox.mat > 0)).sum() < 2:
                m = add_box([box[0], box[1], box[2] + (box[5] - box[2]) * 0.5, box[3], box[4], box[5]], 'dark')
            assign(pname, m)

    # ---- the sights: a rear notch and a front post on the line of sight, just above the top of the gun
    occ = vox.mat > 0
    ii, jj, kk = np.nonzero(occ)
    top_y = (jj.max() + 1) * q + vox.o[1]
    z_front = kk.min() * q + vox.o[2]
    z_back = (kk.max() + 1) * q + vox.o[2]
    # the sight line stands well clear of the receiver, as on a real gun: the eye looks along the top, not into it
    line_y = top_y + (0.45 if kind == 'pistol' else 0.9)
    # the column heights along the gun on the centre line
    centre = vox.idx([0, 0, 0])[0]
    heights = {}
    for k in range(vox.n[2]):
        col = np.nonzero(occ[max(0, centre - 1):centre + 2, :, k].any(0))[0]
        if len(col):
            heights[k] = (col.max() + 1) * q + vox.o[1]
    if sk.get('iron_view') and 'iron_view' in by and not plain('iron_view'):
        # this base's eye cannot be moved: the gun moves under it instead
        dy = sk['iron_view'][1] - line_y
        vox.o[1] += dy
        top_y += dy
        line_y += dy
        heights = {k: h + dy for k, h in heights.items()}
        y_bore += dy
    sight_parent = main
    for pname in (parts_measure.get('parts') or {}):
        if 'slide' in pname.lower() and pname in names:
            sight_parent = pname
    # the front post on the highest point near the muzzle end (a front sight tower, if it has one); the rear notch on the
    # highest point over the back of the receiver (a rear sight or a carry handle)
    span = z_back - z_front
    fr = [k for k in heights if z_front + span * 0.04 <= k * q + vox.o[2] <= z_front + span * (0.25 if kind == 'pistol' else 0.4)]
    front_k = max(fr, key=lambda k: (round(heights[k], 3), -k)) if fr else None
    if kind == 'pistol':
        rr = [k for k in heights if z_back - span * 0.3 <= k * q + vox.o[2] <= z_back - span * 0.02]
        rear_k = max(rr, key=lambda k: (round(heights[k], 3), k)) if rr else None
    else:
        # over the grip, at the back of the receiver (never out on the stock): the highest point there, the one
        # nearest a little ahead of the grip on a tie
        gz = c0 - s * A['grip']
        rr = [k for k in heights if gz - span * 0.2 <= k * q + vox.o[2] <= gz + span * 0.02]
        want = gz - span * 0.06
        rear_k = max(rr, key=lambda k: (round(heights[k], 2), -abs(k * q + vox.o[2] - want))) if rr else None
    if rear_k is None:
        rear_k = vox.idx([0, 0, z_back - span * 0.4])[2]
    sight_cubes = []
    if front_k is not None:
        zf = front_k * q + vox.o[2]
        hf = heights.get(front_k, top_y)
        sight_cubes.append(('sight_front', [-0.12, hf - 0.1, zf, 0.12, line_y - 0.02, zf + 0.35]))
    hr = heights.get(rear_k, top_y)
    zr = rear_k * q + vox.o[2]
    for sx in (-1, 1):
        sight_cubes.append(('sight_rear', [sx * 0.28 - 0.1, hr - 0.1, zr, sx * 0.28 + 0.1, line_y + 0.04, zr + 0.3]))
    sight_cubes.append(('sight_rear', [-0.38, hr - 0.1, zr, 0.38, line_y - 0.3, zr + 0.3]))

    # ---- static helper bones moved onto this gun
    def set_pivot(name, p):
        if name in by and plain(name):
            by[name]['pivot'] = [round(float(v), 4) for v in p]
    eye_z = sk['iron_view'][2] if sk.get('iron_view') else z_back + 6
    if 'iron_view' in by:
        if plain('iron_view'):
            set_pivot('iron_view', [0.0, line_y, eye_z])
    muzzle_tip = [0.0, y_bore, z_front]
    for nm in ('muzzle_pos', 'muzzle_flash'):
        set_pivot(nm, muzzle_tip)

    # ---- boxes, bone by bone, and the atlas
    atlas = F.Atlas(TEX_W)
    plan = []
    hidden_rect = atlas.alloc(1, 1)
    pending = []
    labels = label_cells(vox, kinds, label) if spec.get('mark', True) else set()
    for bi, name in enumerate(names):
        mask = (vox.bone == bi) & (vox.mat > 0)
        if not mask.any():
            continue
        for box in greedy_boxes(mask):
            i0, j0, k0, i1, j1, k1 = box
            origin = vox.o + np.array([i0, j0, k0]) * q
            size = np.array([i1 - i0, j1 - j0, k1 - k0]) * q
            cube = {'origin': [round(float(v), 4) for v in origin], 'size': [round(float(v), 4) for v in size], 'uv': {}}
            dims = {'north': (i1 - i0, j1 - j0), 'south': (i1 - i0, j1 - j0), 'east': (k1 - k0, j1 - j0), 'west': (k1 - k0, j1 - j0),
                    'up': (i1 - i0, k1 - k0), 'down': (i1 - i0, k1 - k0)}
            for face, (du, dv) in dims.items():
                # a face wholly against more of its own bone never shows: it shares one hidden texel
                u, v, n = FACE_AXES[face]
                if face_hidden(box, face, mask):
                    cube['uv'][face] = {'uv': [hidden_rect[0], hidden_rect[1]], 'uv_size': [1, 1]}
                    continue
                cube['uv'][face] = None
                pending.append((cube, face, du, dv, box, bi))
            by[name]['cubes'].append(cube)
    # pack the faces tallest first (a shelf packer wastes little that way)
    pending.sort(key=lambda t: (-t[3], -t[2]))
    for cube, face, du, dv, box, bi in pending:
        r = atlas.alloc(du, dv)
        cube['uv'][face] = {'uv': [r[0], r[1]], 'uv_size': [r[2], r[3]]}
        plan.append((r, face, box, bi))
    # sights in their own bones (the aim check knows them by name), on the slide for a pistol
    sight_bones = {}
    for sname, box in sight_cubes:
        if sname not in sight_bones:
            sight_bones[sname] = {'name': sname, 'parent': sight_parent, 'pivot': [0, 0, 0], 'cubes': []}
        lo = np.array(box[:3])
        size = np.array(box[3:]) - lo
        cube = {'origin': [round(float(v), 4) for v in lo], 'size': [round(float(v), 4) for v in np.maximum(size, 0.02)], 'uv': {}}
        r = atlas.alloc(2, 2)
        for face in G.FACES:
            cube['uv'][face] = {'uv': [r[0], r[1]], 'uv_size': [2, 2]}
        plan.append((r, '_sight', None, None))
        sight_bones[sname]['cubes'].append(cube)
    i = bones.index(by[sight_parent]) + 1
    for sb in sight_bones.values():
        bones.insert(i, sb)
    H = atlas.height()
    img = np.zeros((H * HD, TEX_W * HD, 4), np.uint8)
    hx, hy = hidden_rect[0] * HD, hidden_rect[1] * HD
    img[hy:hy + HD, hx:hx + HD] = (20, 20, 24, 255)
    for r, face, box, bi in plan:
        if face == '_sight':
            col = np.array(F.shade(pal.metal[1], 0.8), np.uint8)
            img[r[1] * HD:(r[1] + r[3]) * HD, r[0] * HD:(r[0] + r[2]) * HD, :3] = col
            img[r[1] * HD:(r[1] + r[3]) * HD, r[0] * HD:(r[0] + r[2]) * HD, 3] = 255
            img[r[1] * HD, r[0] * HD:(r[0] + r[2]) * HD, :3] = (235, 235, 210)  # a white dot on the post's top edge
            continue
        paint_face(img, r, face, box, vox, bi, kinds, pal, labels)
    # glowing parts get a lit (illuminated) copy of their faces: not needed for TaCZ's default renderer
    tex = Image.fromarray(img, 'RGBA')
    geo = {
        'format_version': '1.12.0',
        'minecraft:geometry': [{
            'description': {'identifier': f'geometry.tacztycoon.{base}', 'texture_width': TEX_W, 'texture_height': H,
                            'visible_bounds_width': 4, 'visible_bounds_height': 2.5, 'visible_bounds_offset': [0, 0.75, 0]},
            'bones': [F.Model._clean(b) for b in bones],
        }]}
    stats = {'boxes': sum(len(b.get('cubes', [])) for b in bones), 'scale': round(s, 3), 'atlas': H,
             'bones': {nm: int(((vox.bone == i) & (vox.mat > 0)).sum()) for i, nm in enumerate(names)}}
    return geo, tex, stats


def face_hidden(box, face, mask):
    """Is every cell just outside this face of the box filled with the same bone?"""
    i0, j0, k0, i1, j1, k1 = box
    nx, ny, nz = mask.shape
    if face == 'east':
        return i1 < nx and mask[i1, j0:j1, k0:k1].all()
    if face == 'west':
        return i0 > 0 and mask[i0 - 1, j0:j1, k0:k1].all()
    if face == 'up':
        return j1 < ny and mask[i0:i1, j1, k0:k1].all()
    if face == 'down':
        return j0 > 0 and mask[i0:i1, j0 - 1, k0:k1].all()
    if face == 'south':
        return k1 < nz and mask[i0:i1, j0:j1, k1].all()
    return k0 > 0 and mask[i0:i1, j0:j1, k0 - 1].all()
