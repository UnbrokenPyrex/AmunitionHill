"""
Checks the aim-down-sights view of gun models numerically: from the iron_view eye point, looking down -z, which
cubes reach into the middle of the screen. Only the sight's front post (and the rear notch ears beside it) should.

Usage: python3 check_sights.py <geo.json> [...]          prints each gun's worst obstructions
"""
import json
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(__file__))
import geo as G  # noqa: E402

HANDS = ('lefthand', 'righthand', 'l', 'r', 'lefthand_pos', 'righthand_pos')
SKIP = ('muzzle_flash', 'mount', 'sight_folded', 'view', 'camera', 'positioning', 'thirdperson', 'ground', 'fixed',
        'extended', 'additional', 'bullet', 'shell', 'illuminated_flash')
# window around the line of sight (tangent of the angle): anything in it that isn't the sight blocks the view
WIN_X, WIN_DOWN, WIN_UP = 0.16, -0.075, 0.6
NEAR = 0.6


def bone_view(bones, name):
    """(eye point, rotation) of a view bone in model space: TaCZ puts the camera there, looking down the bone's -z."""
    by = {b['name']: b for b in bones}
    if name not in by:
        return None
    tr = G.bone_transforms(bones)
    b = by[name]
    p = np.array([b['pivot']], float)
    return tr[name].apply(p)[0], tr[name].m


def obstructions(bones, sight_ok=('sight',)):
    v = bone_view(bones, 'iron_view')
    if v is None:
        return None, []
    eye, rot = v
    by = {b['name']: b for b in bones}
    skip = set()
    for b in bones:
        chain = [b['name']] + G.ancestors(bones, b['name'])
        if any(any(k in n.lower() for k in SKIP) or n.lower() in HANDS for n in chain):
            skip.add(b['name'])
    sighty = set()
    for b in bones:
        chain = [b['name']] + G.ancestors(bones, b['name'])
        if any(any(k in n.lower() for k in sight_ok) for n in chain):
            sighty.add(b['name'])
    out = []
    for name, c, pts in G.world_cubes(bones, lambda n: n not in skip and n in by):
        pts = (pts - eye) @ rot + eye     # into the eye's frame (rot is orthonormal: inverse = transpose)
        d = eye[2] - pts[:, 2]           # distance in front of the eye
        if (d < NEAR).all():
            continue
        p = pts[d >= NEAR]
        dd = d[d >= NEAR]
        ax = (p[:, 0] - eye[0]) / dd
        ay = (p[:, 1] - eye[1]) / dd
        # the cube's projection: corners behind the near plane get clamped, so widen with the box's extremes
        lo_x, hi_x, top = ax.min(), ax.max(), ay.max()
        if (d < NEAR).any():
            hi_x = max(hi_x, (pts[:, 0].max() - eye[0]) / NEAR) if pts[:, 0].max() > eye[0] else hi_x
            lo_x = min(lo_x, (pts[:, 0].min() - eye[0]) / NEAR) if pts[:, 0].min() < eye[0] else lo_x
            top = max(top, (pts[:, 1].max() - eye[1]) / NEAR)
        if hi_x < -WIN_X or lo_x > WIN_X or top < WIN_DOWN:
            continue
        if ay.min() > WIN_UP:
            continue
        out.append((round(float(top), 3), name, name in sighty, [round(float(v), 2) for v in c['origin']],
                    [round(float(v), 2) for v in c['size']], round(float(dd.min()), 2)))
    out.sort(key=lambda t: -t[0])
    return eye, out


def report(path, limit=6):
    g = json.load(open(path))['minecraft:geometry'][0]
    eye, obs = obstructions(g['bones'])
    bad = [o for o in obs if not o[2]]
    print(f'{os.path.basename(path):28} eye={None if eye is None else [round(float(v), 2) for v in eye]} '
          f'blocking={len(bad)} sight_parts={len(obs) - len(bad)}')
    for o in bad[:limit]:
        print('     ', o)
    return bad


if __name__ == '__main__':
    for p in sys.argv[1:]:
        report(p)


def has_post(bones):
    """Something (front post, bead, slide sight) has its top right on the crosshair."""
    v = bone_view(bones, 'iron_view')
    if v is None:
        return False
    eye, rot = v
    skip = set()
    for b in bones:
        chain = [b['name']] + G.ancestors(bones, b['name'])
        if any(any(k in n.lower() for k in SKIP) or n.lower() in HANDS for n in chain):
            skip.add(b['name'])
    for _name, _c, pts in G.world_cubes(bones, lambda n: n not in skip):
        p = (pts - eye) @ rot
        d = -p[:, 2]
        if (d < 2.0).any():
            continue
        ax, ay = p[:, 0] / d, p[:, 1] / d
        if ax.min() <= 0.012 and ax.max() >= -0.012 and -0.03 <= ay.max() <= 0.008:
            return True
    return False


def hip_clear(bones, margin=0.35):
    """Is the hip camera (idle_view) outside every cube of the gun, by a margin? (None if the gun has no idle view.)"""
    v = bone_view(bones, 'idle_view')
    if v is None:
        return None
    eye = v[0]
    for name, _c, pts in G.world_cubes(bones):
        if any(k in name.lower() for k in ('hand', 'view', 'camera')):
            continue
        lo, hi = pts.min(0) - margin, pts.max(0) + margin
        if (lo <= eye).all() and (eye <= hi).all():
            return False
    return True


def hip_crowd(bones, dz=4.0, dy=1.2, dx=2.0):
    """How much of the gun (cubic pixels) sits just in front of the hip camera, where it would fill the screen: TaCZ's own
    guns have none. None if the gun has no idle view."""
    v = bone_view(bones, 'idle_view')
    if v is None:
        return None
    eye = v[0]
    lo_b = np.array([eye[0] - dx, eye[1] - dy, eye[2] - dz])
    hi_b = np.array([eye[0] + dx, eye[1] + 3.0, eye[2] + 0.5])
    total = 0.0
    for name, _c, pts in G.world_cubes(bones):
        if any(k in name.lower() for k in ('hand', 'view', 'camera', 'sight')):
            continue
        ov = np.clip(np.minimum(pts.max(0), hi_b) - np.maximum(pts.min(0), lo_b), 0, None)
        total += float(ov.prod())
    return total
