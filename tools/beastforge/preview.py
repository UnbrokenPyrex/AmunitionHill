"""Previews of a forged beast: its geometry posed by one of its animations, drawn with GeckoLib's face layout."""
import copy
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, '..', 'gunforge'))
sys.path.insert(0, HERE)
import geo as G  # noqa: E402
import beastforge as BF  # noqa: E402


def sample(track, t, length, loop):
    if not track:
        return [0.0, 0.0, 0.0]
    ks = sorted((float(k), v) for k, v in track.items())
    if loop and length > 0:
        t = t % length
    if t <= ks[0][0]:
        return ks[0][1]
    for (t0, v0), (t1, v1) in zip(ks, ks[1:]):
        if t0 <= t <= t1:
            f = (t - t0) / max(1e-9, t1 - t0)
            return [a + (b - a) * f for a, b in zip(v0, v1)]
    return ks[-1][1]


def posed(geo, anim, t):
    bones = copy.deepcopy(geo['minecraft:geometry'][0]['bones'])
    by = {b['name']: b for b in bones}
    kids = {}
    for b in bones:
        kids.setdefault(b.get('parent'), []).append(b['name'])

    def subtree(n):
        out = [n]
        for c in kids.get(n, []):
            out += subtree(c)
        return out
    if anim:
        L = anim.get('animation_length', 1.0)
        loop = anim.get('loop') is True
        for bn, tr in anim['bones'].items():
            if bn not in by:
                continue
            r = sample(tr.get('rotation'), t, L, loop)
            by[bn]['rotation'] = [r[0], r[1], r[2]]
            d = sample(tr.get('position'), t, L, loop)
            if any(abs(v) > 1e-6 for v in d):
                for sn in subtree(bn):
                    sb = by[sn]
                    sb['pivot'] = [sb['pivot'][i] + d[i] for i in range(3)]
                    for c in sb.get('cubes', []):
                        c['origin'] = [c['origin'][i] + d[i] for i in range(3)]
    return bones


def render(geo, tex, anim=None, t=0.0, yaw=150, pitch=12, size=(260, 300)):
    old = G.FACES
    G.FACES = {k: v for k, v in BF.FACES.items()}
    try:
        bones = posed(geo, anim, t)
        return G.render(bones, tex, G.view_matrix(yaw, pitch, 0), size, supersample=2, uv_scale=1.0, ambient=0.7)
    finally:
        G.FACES = old


def strip(geo, tex, anims, out, frames=4, yaw=150):
    tiles = []
    for name, a in anims.items():
        L = a.get('animation_length', 1.0)
        for i in range(frames):
            tiles.append(render(geo, tex, a, L * i / frames, yaw=yaw))
    if not tiles:
        tiles = [render(geo, tex, None, 0, yaw=yaw)]
    w, h = tiles[0].size
    cols = frames
    rows = (len(tiles) + cols - 1) // cols
    s = Image.new('RGBA', (cols * w, rows * h), (150, 165, 180, 255))
    for i, t in enumerate(tiles):
        s.alpha_composite(t, ((i % cols) * w, (i // cols) * h))
    s.save(out)
