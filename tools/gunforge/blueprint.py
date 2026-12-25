"""
One-off, like extract_skeletons.py: measures TaCZ's default gun models so our own models can be laid out to fit TaCZ's
animations, hands and attachments. For every bone that carries cubes it keeps only the bounding box of those cubes (in
gun space) and how many there are, plus which animated bone moves it, and where the two arms are while the gun is held
still. No cubes, shapes or textures are kept.

Usage: python3 blueprint.py <tacz default gun pack assets/tacz dir> <out json>
"""
import json
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(__file__))
import geo as G  # noqa: E402

BASES = 'aa12 db_short deagle hk416d m107 m16a4 m1911 m249 m320 m700 m95 mk14 qbz_95 rpg7 rpk scar_h sks_tactical ump45 uzi vector45'.split()


def _pose(bones, anim_bones):
    """Bone transforms with an animation's first keyframe applied (file-space values add to the rest pose)."""
    by = {b['name']: b for b in bones}
    cache = {}

    def val(v):
        if isinstance(v, dict):
            v = v[sorted(v.keys(), key=float)[0]]
            if isinstance(v, dict):
                v = v.get('post', v.get('pre'))
        if isinstance(v, (int, float)):
            v = [v, v, v]
        return [float(x) if not isinstance(x, str) else 0.0 for x in v]

    def get(n):
        if n in cache:
            return cache[n]
        b, a = by[n], anim_bones.get(n, {})
        rot = np.array(b.get('rotation') or [0, 0, 0], float) + np.array(val(a['rotation']) if 'rotation' in a else [0, 0, 0])
        piv = np.array(b.get('pivot') or [0, 0, 0], float)
        m = G.rot_matrix(list(rot))
        if 'scale' in a:
            m = m @ np.diag(val(a['scale']))
        t = G.Transform(m, piv - m @ piv)
        if 'position' in a:
            t = t.then(G.Transform(None, np.array(val(a['position']))))
        if b.get('parent') in by:
            t = t.then(get(b['parent']))
        cache[n] = t
        return t
    return get


def idle_hands(bones, anim):
    """Where the arms are while the gun is held still: for each hand, the wrist end and the far end of the arm."""
    a = anim.get('static_idle') or {}
    get = _pose(bones, a.get('bones', {}))
    out = {}
    for h in ('lefthand_pos', 'righthand_pos'):
        b = [x for x in bones if x['name'] == h]
        if not b or not b[0].get('cubes'):
            continue
        c = b[0]['cubes'][0]
        o, s = np.array(c['origin'], float), np.array(c['size'], float)
        cx = o + s / 2
        long_ = int(np.argmax(s))
        ends = np.array([cx, cx])
        ends[0][long_] = o[long_]
        ends[1][long_] = o[long_] + s[long_]
        w = get(h).apply(ends)
        out[h[:-4]] = [[round(float(v), 2) for v in p] for p in w]
    return out


def main(src, out):
    res = {}
    for b in BASES:
        g = json.load(open(f'{src}/geo_models/gun/{b}_geo.json'))['minecraft:geometry'][0]
        anim = json.load(open(f'{src}/animations/{b}.animation.json'))['animations']
        moved = {}
        for an, a in anim.items():
            for bn, ch in a.get('bones', {}).items():
                if any(k in ch for k in ('rotation', 'position', 'scale')):
                    moved.setdefault(bn, []).append(an)
        bones = g['bones']
        by = {x['name']: x for x in bones}
        boxes = {}
        for x in bones:
            if not x.get('cubes'):
                continue
            cubes = G.world_cubes(bones, lambda n, nm=x['name']: n == nm)
            pts = np.concatenate([c[2] for c in cubes])
            lo, hi = pts.min(0), pts.max(0)
            chain, n = [], x['name']
            while n in by:
                if n in moved:
                    chain.append(n)
                n = by[n].get('parent')
            boxes[x['name']] = {'box': [round(float(v), 2) for v in (*lo, *hi)], 'n': len(cubes), 'moved_by': chain}
        res[b] = {'boxes': boxes, 'moved': {k: sorted(set(v)) for k, v in moved.items()}, 'hands': idle_hands(bones, anim)}
    json.dump(res, open(out, 'w'), indent=1)


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])
