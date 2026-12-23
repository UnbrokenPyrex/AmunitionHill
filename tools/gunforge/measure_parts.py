"""
One-off, like extract_skeletons.py: from TaCZ's default gun models, measures (and keeps only) where each base gun's
moving parts sit (the slide, bolt, charging handle, dust cover, hammer, cover, barrels...: the bones its animations move)
and where its pistol grip is, so the mesh-built models (meshforge.py) can put their own parts exactly there and the
animated hands find them. Only bounding boxes and a few points are kept; no cubes or textures.

Usage: python3 measure_parts.py <tacz default gun pack assets/tacz dir> <out json>
"""
import json
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(__file__))
import geo as G  # noqa: E402
from extract_skeletons import subtree, ancestors  # noqa: E402

BASES = 'aa12 db_short deagle hk416d m107 m16a4 m1911 m249 m320 m700 m95 mk14 qbz_95 rpg7 rpk scar_h sks_tactical ump45 uzi vector45'.split()
BULLPUP = {'qbz_95', 'm95'}
NOT_PARTS = ('lefthand', 'righthand', 'hand_pos', 'camera', 'root', 'constraint', 'bullet', 'shell', 'round', 'additional', 'view', 'pos', 'mag', 'release',
             'catch', 'safety', 'trigger', 'flash', 'muzzle', 'chamber', 'magzine', 'ammo', 'belt', 'chain', 'link', 'positioning')


def main(src, out):
    sk = json.load(open(os.path.join(os.path.dirname(__file__), '..', 'data', 'tacz_skeletons.json')))
    res = {}
    for b in BASES:
        g = json.load(open(f'{src}/geo_models/gun/{b}_geo.json'))['minecraft:geometry'][0]
        bones = g['bones']
        by = {x['name']: x for x in bones}
        s = sk[b]
        animated = set(s['animated'])
        mag = s['magazine']
        mag_names = set(subtree(bones, mag)) if mag else set()

        def skipped(name):
            chain = [name] + ancestors(by, name)
            return any(any(k in n.lower() for k in ('view', 'camera', 'positioning', 'muzzle_flash', 'illuminated', 'extended',
                                                     'additional', 'bullet', 'shell', 'ground', 'fixed', 'thirdperson', 'refit'))
                       and not ('bolt' in n.lower() and 'bullet' in n.lower())
                       or n.lower() in ('lefthand', 'righthand', 'l', 'r', 'lefthand_pos', 'righthand_pos') for n in chain)
        # moving parts: animated bones (not hands, mags, cameras, bullets...) with cubes in their own subtree
        parts = {}
        for name in sorted(animated):
            boltish = 'bolt' in name.lower() and 'bullet' in name.lower()  # a bolt that carries the round (bolt actions)
            if name not in by or name in mag_names or (any(k in name.lower() for k in NOT_PARTS) and not boltish) or name == s['main']:
                continue
            names = [n for n in subtree(bones, name) if not skipped(n)]
            if any(n in ('lefthand_pos', 'righthand_pos', 'lefthand', 'righthand') for n in subtree(bones, name)):
                continue  # a container that carries a hand: not a part
            cubes = G.world_cubes(bones, lambda n: n in names)
            if not cubes:
                continue
            pts = np.concatenate([c[2] for c in cubes])
            lo, hi = pts.min(0), pts.max(0)
            vol = float(np.prod(hi - lo))
            parts[name] = {'box': [round(float(v), 3) for v in (*lo, *hi)], 'cubes': len(cubes), 'volume': round(vol, 3)}
        # the pistol grip: the lowest reach of the body below the receiver, behind the magazine (ahead of it in a bullpup)
        body = [x['name'] for x in bones if not skipped(x['name']) and x['name'] not in mag_names]
        cubes = G.world_cubes(bones, lambda n: n in body)
        pts = np.concatenate([c[2] for c in cubes])
        mb = s.get('mag_box')
        zs = np.arange(np.floor(pts[:, 2].min()), np.ceil(pts[:, 2].max()) + 0.25, 0.25)
        bottom = []
        for z in zs:
            ys = []
            for _n, _c, p in cubes:
                if p[:, 2].min() <= z <= p[:, 2].max():
                    ys.append(p[:, 1].min())
            bottom.append(min(ys) if ys else np.nan)
        bottom = np.array(bottom)
        muzzle_y = s['muzzle'][1]
        grip = None
        if b in ('deagle', 'm1911'):
            grip = {'z': round((mb[2] + mb[5]) / 2, 3), 'y': round(mb[1], 3)}
        elif mb:
            # columns on the grip's side of the magazine, from it to the stock, whose bottom is well below the receiver
            recv = np.nanpercentile(bottom, 70)
            side = zs < mb[2] - 0.5 if b in BULLPUP else zs > mb[5] + 0.5
            deep = side & (bottom < recv - 1.5)
            if deep.any():
                # the first run of deep columns next to the magazine
                idx = np.nonzero(deep)[0]
                idx = idx[::-1] if b in BULLPUP else idx
                run = [idx[0]]
                for i in idx[1:]:
                    if abs(i - run[-1]) <= 2:
                        run.append(i)
                    else:
                        break
                zr = zs[run]
                grip = {'z': round(float(zr.mean()), 3), 'y': round(float(np.nanmin(bottom[run])), 3)}
        res[b] = {'parts': parts, 'grip': grip}
        print(b, 'grip', grip, 'parts', {k: v['box'] for k, v in parts.items()})
    json.dump(res, open(out, 'w'), indent=1)


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2])
