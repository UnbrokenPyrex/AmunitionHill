"""
Ray-cast preview of what the player sees through a gun model: from the iron_view (aim) or idle_view (hip) bone, with
perspective, each face shaded with its average texture colour. Faster to iterate on than a game run.

Usage: python3 ads_preview.py out.png <geo.json:texture.png> [...]   (one tile per gun, aim view on top, hip below)
"""
import json
import os
import sys

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(__file__))
import geo as G  # noqa: E402
import check_sights as C  # noqa: E402

W, H = 256, 144
TAN_V = 0.62            # half vertical field of view (tan), about TaCZ's aim zoom at the default 70 FOV
SKY = np.array([150, 190, 240], float)
GROUND = np.array([120, 120, 120], float)
NORMALS = {'west': (-1, 0, 0), 'east': (1, 0, 0), 'down': (0, -1, 0), 'up': (0, 1, 0), 'north': (0, 0, -1), 'south': (0, 0, 1)}


def face_colours(cube, tex):
    out = {}
    uv = cube.get('uv')
    for f in NORMALS:
        col = np.array([128, 128, 128, 255], float)
        if isinstance(uv, dict) and f in uv:
            u, v = uv[f]['uv']
            du, dv = uv[f]['uv_size']
            x0, x1 = sorted((int(round(u)), int(round(u + du))))
            y0, y1 = sorted((int(round(v)), int(round(v + dv))))
            crop = tex[y0:max(y1, y0 + 1), x0:max(x1, x0 + 1)]
            if crop.size:
                px = crop.reshape(-1, 4)
                px = px[px[:, 3] > 0]
                if len(px):
                    col = px.mean(0)
        out[f] = col
    return out


def _skipped(bones):
    skip = set()
    for b in bones:
        chain = [b['name']] + G.ancestors(bones, b['name'])
        if any(any(k in n.lower() for k in C.SKIP) or n.lower() in C.HANDS for n in chain):
            skip.add(b['name'])
    return skip


def cast(bones, tex, view, window=None):
    """window = (x0, x1, y0, y1) pixel box to trace instead of the whole screen (returns flat arrays then)."""
    v = C.bone_view(bones, view)
    if v is None:
        return None
    eye, rot = v
    skip = _skipped(bones)
    ys, xs = np.mgrid[0:H, 0:W]
    if window:
        x0, x1, y0, y1 = window
        ys, xs = ys[y0:y1, x0:x1], xs[y0:y1, x0:x1]
    dx = -(xs + 0.5 - W / 2) / (H / 2) * TAN_V        # geo +x shows on the left in game
    dy = -(ys + 0.5 - H / 2) / (H / 2) * TAN_V
    dirs = np.stack([dx, dy, -np.ones_like(dx)], -1).reshape(-1, 3)
    dirs = dirs @ rot.T                       # eye frame -> model space
    depth = np.full(len(dirs), np.inf)
    img = np.zeros((len(dirs), 3))
    sight = np.zeros(len(dirs), bool)
    who = np.full(len(dirs), -1)
    cubes = []
    light = np.array([0.4, 0.8, 0.45])
    light /= np.linalg.norm(light)
    for name, cube, pts in G.world_cubes(bones, lambda n: n not in skip):
        cubes.append((name, cube))
        o = pts[0]
        ax = np.stack([pts[1] - o, pts[2] - o, pts[4] - o], 1)    # columns: local x, y, z edges
        try:
            inv = np.linalg.inv(ax)
        except np.linalg.LinAlgError:
            continue
        ro = inv @ (eye - o)
        rd = dirs @ inv.T
        with np.errstate(divide='ignore', invalid='ignore'):
            t0 = (0 - ro) / rd
            t1 = (1 - ro) / rd
        tmin = np.where(np.isnan(t0), -np.inf, np.minimum(t0, t1))
        tmax = np.where(np.isnan(t0), np.inf, np.maximum(t0, t1))
        # rays parallel to a slab: inside or not
        par = rd == 0
        inside = (ro >= 0) & (ro <= 1)
        tmin = np.where(par, np.where(inside, -np.inf, np.inf), tmin)
        tmax = np.where(par, np.where(inside, np.inf, -np.inf), tmax)
        near = tmin.max(1)
        far = tmax.min(1)
        hit = (near <= far) & (near > 0.05) & (near < depth)
        if not hit.any():
            continue
        axis = tmin.argmax(1)
        sign = rd[np.arange(len(rd)), axis] > 0       # entering through the low side of that axis
        if tex is None:
            depth[hit] = near[hit]
            who[hit] = len(cubes) - 1
            sight[hit] = 'sight' in name or any('sight' in x for x in G.ancestors(bones, name))
            continue
        cols = face_colours(cube, tex)
        names = {(0, True): 'west', (0, False): 'east', (1, True): 'down', (1, False): 'up', (2, True): 'north',
                 (2, False): 'south'}
        for (a, s), f in names.items():
            m = hit & (axis == a) & (sign == s)
            if not m.any():
                continue
            nrm = np.array(NORMALS[f], float)
            # face normal in model space follows the cube's edges
            nm = ax @ nrm
            nm /= np.linalg.norm(nm) + 1e-9
            shade = 0.55 + 0.45 * max(0.0, float(nm @ light))
            c = cols[f]
            img[m] = c[:3] * shade
            depth[m] = near[m]
            who[m] = len(cubes) - 1
            sight[m] = 'sight' in name or any('sight' in x for x in G.ancestors(bones, name))
    if window:
        return depth, sight, who, cubes
    bg = np.where(dy.reshape(-1, 1) > -0.04, SKY, GROUND)
    out = np.where(np.isinf(depth)[:, None], bg, img)
    cast.last = (who.reshape(H, W), cubes)
    return out.reshape(H, W, 3).astype(np.uint8), sight.reshape(H, W), depth.reshape(H, W)


def aim_check(bones):
    """(share of the strip just above the crosshair covered by something other than the sight,
        whether the sight shows right under the crosshair) for the aim view; None without an iron_view."""
    cy, cx = H // 2, W // 2
    r = cast(bones, None, 'iron_view', window=(cx - 30, cx + 31, cy - 14, cy - 1))
    if r is None:
        return None
    depth, sight, _, _ = r
    blocked = float((~np.isinf(depth) & ~sight).mean())
    r = cast(bones, None, 'iron_view', window=(cx - 2, cx + 3, cy, cy + 6))
    return blocked, bool(r[1].any())


def centre_blocked(bones, tex):
    """Share of the middle of the aim view (a small box around the crosshair, minus the sight) covered by the gun."""
    r = cast(bones, tex, 'iron_view')
    if r is None:
        return None
    img, sight, depth = r
    cy, cx = H // 2, W // 2
    box = (slice(cy - 14, cy - 1), slice(cx - 30, cx + 31))     # just above the crosshair: only sky should be there
    gun = ~np.isinf(depth[box]) & ~sight[box]
    return float(gun.mean())


def sheet(out, pairs, cols=6):
    tiles = []
    for geo_path, tex_path in pairs:
        g = json.load(open(geo_path))['minecraft:geometry'][0]
        tex = np.array(Image.open(tex_path).convert('RGBA'), float)
        name = os.path.basename(geo_path).replace('_geo.json', '')
        col = Image.new('RGB', (W, H * 2 + 14), (30, 30, 30))
        for i, view in enumerate(('iron_view', 'idle_view')):
            r = cast(g['bones'], tex, view)
            if r is None:
                continue
            im = Image.fromarray(r[0])
            d = ImageDraw.Draw(im)
            d.line([(W // 2 - 3, H // 2), (W // 2 + 3, H // 2)], fill=(255, 0, 0))
            d.line([(W // 2, H // 2 - 3), (W // 2, H // 2 + 3)], fill=(255, 0, 0))
            col.paste(im, (0, 14 + i * H))
        cb = centre_blocked(g['bones'], tex)
        ImageDraw.Draw(col).text((3, 2), f'{name}  blocked={cb:.2f}' if cb is not None else name, fill=(255, 255, 255))
        tiles.append(col)
    rows = (len(tiles) + cols - 1) // cols
    s = Image.new('RGB', (cols * (W + 4), rows * (H * 2 + 18)), (0, 0, 0))
    for i, t in enumerate(tiles):
        s.paste(t, ((i % cols) * (W + 4), (i // cols) * (H * 2 + 18)))
    s.save(out)


def blockers(geo_path, tex_path):
    """Cubes covering the area just above the crosshair in the aim view."""
    g = json.load(open(geo_path))['minecraft:geometry'][0]
    tex = np.array(Image.open(tex_path).convert('RGBA'), float)
    r = cast(g['bones'], tex, 'iron_view')
    who, cubes = cast.last
    cy, cx = H // 2, W // 2
    box = who[cy - 14:cy - 1, cx - 30:cx + 31]
    sight = r[1][cy - 14:cy - 1, cx - 30:cx + 31]
    ids, n = np.unique(box[(box >= 0) & ~sight], return_counts=True)
    return sorted(((int(c), cubes[i][0], cubes[i][1]['origin'], cubes[i][1]['size']) for i, c in zip(ids, n)), key=lambda t: -t[0])


if __name__ == '__main__':
    if sys.argv[1] == '--who':
        for a in sys.argv[2:]:
            print(a.split('/')[-1].split(':')[0])
            for b in blockers(*a.split(':'))[:8]:
                print('   ', b)
    else:
        sheet(sys.argv[1], [a.split(':') for a in sys.argv[2:]])
