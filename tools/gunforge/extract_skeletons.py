"""
One-off: reads TaCZ's default gun models and keeps only what our original models need to line up with TaCZ's
animations, hands and cameras: the bone hierarchy (names, parents, pivots, rotations) and a few measurements
(where the muzzle, sight line, grip, magazine and stock are). No cubes or textures are kept.

Usage: python3 extract_skeletons.py <tacz default gun pack assets/tacz dir> <out json>
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
import geo as G  # noqa: E402
import numpy as np  # noqa: E402

BASES = 'aa12 db_short deagle hk416d m107 m16a4 m1911 m249 m320 m700 m95 mk14 qbz_95 rpg7 rpk scar_h sks_tactical ump45 uzi vector45'.split()
SKIP = ('view', 'camera', 'positioning', 'constraint', 'extended', 'extd', 'additional',
        'muzzle_flash', 'illuminated', 'oem_stock', 'adapter', 'tactical', 'fold', 'belt', 'chain')
HANDS = ('lefthand', 'righthand', 'l', 'r')


def subtree(bones, root):
    kids = {}
    for b in bones:
        kids.setdefault(b.get('parent'), []).append(b['name'])
    out, stack = [], [root]
    while stack:
        n = stack.pop()
        out.append(n)
        stack += kids.get(n, [])
    return out


def ancestors(by, name):
    out = []
    while name in by and by[name].get('parent'):
        name = by[name]['parent']
        out.append(name)
    return out


def bbox(pts):
    if pts is None or len(pts) == 0:
        return None
    lo, hi = pts.min(0), pts.max(0)
    return [round(float(v), 3) for v in (lo[0], lo[1], lo[2], hi[0], hi[1], hi[2])]


def world_pts(bones, names):
    names = set(names)
    cubes = G.world_cubes(bones, lambda n: n in names)
    return np.concatenate([c[2] for c in cubes]) if cubes else None


def main(src, out):
    res = {}
    for b in BASES:
        g = json.load(open(f'{src}/geo_models/gun/{b}_geo.json'))['minecraft:geometry'][0]
        anim = json.load(open(f'{src}/animations/{b}.animation.json'))
        animated = set()
        for an in anim['animations'].values():
            animated |= set(an.get('bones', {}).keys())
        bones = g['bones']
        by = {x['name']: x for x in bones}

        def skipped(name):
            chain = [name] + ancestors(by, name)
            return any(any(k in n.lower() for k in SKIP) or n.lower() in HANDS or n.lower().endswith('_pos')
                       or n.lower().startswith('bullet') or n.lower() in ('shell', '9mm2', '556x5', '556x45', '556x6')
                       or n in ('ground', 'fixed', 'thirdperson_hand') for n in chain)

        # the magazine: the animated container that holds the standard mag (reload moves it)
        mag_cont = None
        for n in animated:
            ln = n.lower()
            if ('mag' in ln or ln in ('rocket', 'round', 'head', 'chamber')) and 'additional' not in ln and 'release' not in ln \
                    and 'catch' not in ln and n in by:
                names = [m for m in subtree(bones, n) if not skipped(m)]
                count = sum(len(by[m].get('cubes', [])) for m in names)
                if count and (mag_cont is None or count > mag_cont[1]):
                    mag_cont = (n, count, bbox(world_pts(bones, names)))
        mag_names = set(subtree(bones, mag_cont[0])) if mag_cont else set()
        body_names = [x['name'] for x in bones if not skipped(x['name']) and x['name'] not in mag_names]
        body_pts = world_pts(bones, body_names)
        # ignore stray far-away cubes (scope covers flipped out, bipod legs): keep the central 99% in each axis
        lo = np.percentile(body_pts, 0.5, axis=0)
        hi = np.percentile(body_pts, 99.5, axis=0)
        # the gun body bone: biggest cube count, not holding the hands or the magazine
        best = None
        for x in bones:
            st = subtree(bones, x['name'])
            if any(n in st for n in ('lefthand_pos', 'righthand_pos')) or x['name'] in mag_names:
                continue
            n = sum(len(by[m].get('cubes', [])) for m in st if not skipped(m) and m not in mag_names)
            if n and (best is None or n > best[1] or (n == best[1] and len(st) > best[2])):
                best = (x['name'], n, len(st))
        if best is None:
            # hands live inside the gun bone (e.g. break-action guns): take the bone with the most cubes of its own
            for x in bones:
                n = len(x.get('cubes', [])) if not skipped(x['name']) and x['name'] not in mag_names else 0
                if n and (best is None or n > best[1]):
                    best = (x['name'], n, 0)
            print(f'  {b}: hands inside the gun bone, main = {best[0]}')
        tr = G.bone_transforms(bones)

        def pv(name):
            if name not in by or by[name].get('pivot') is None:
                return None
            return [round(float(v), 3) for v in tr[by[name]['parent']].apply(np.array([by[name]['pivot']], float))[0]] \
                if by[name].get('parent') in tr else by[name]['pivot']
        bb = [round(float(v), 3) for v in (lo[0], lo[1], lo[2], hi[0], hi[1], hi[2])]
        res[b] = {
            'texture_width': g['description']['texture_width'],
            'bones': [{k: x[k] for k in ('name', 'parent', 'pivot', 'rotation', 'mirror') if k in x} for x in bones],
            'animated': sorted(animated),
            'main': best[0],
            'magazine': mag_cont[0] if mag_cont else None,
            'mag_box': mag_cont[2] if mag_cont else None,
            'body_box': bb,
            'muzzle': pv('muzzle_pos') or pv('muzzle_flash') or [0, round((bb[1] + bb[4]) / 2, 3), bb[2]],
            'iron_view': pv('iron_view'), 'idle_view': pv('idle_view'),
            'scope_pos': pv('scope_pos'), 'grip_pos': pv('grip_pos'), 'stock_pos': pv('stock_pos'), 'laser_pos': pv('laser_pos'),
            'shell': pv('shell'), 'righthand': pv('righthand_pos'), 'lefthand': pv('lefthand_pos'),
        }
    json.dump(res, open(out, 'w'), indent=1)
    for b, r in res.items():
        print(f"{b:13} main={r['main']:16} mag={str(r['magazine']):22} body={r['body_box']} muzzle={r['muzzle']} iron={r['iron_view']}")


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])
