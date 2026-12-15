"""Export the vehicles (meshes, textures, JSON) into the mod's resources, and render preview images.

    python3 tools/build_vehicles.py            # export all
    python3 tools/build_vehicles.py --preview  # also write previews to /tmp/vehicles/
"""
import json
import math
import os
import sys
import zlib

import numpy as np

sys.path.insert(0, os.path.dirname(__file__))
from vehicles3d import Mesh, paint_faces, write_mesh, render_preview, norm  # noqa: E402
import vehicle_models  # noqa: E402

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'tacztycoon')
VEHICLES = ['battle_tank', 'utility_truck', 'apc', 'technical', 'evac_helicopter', 'strike_jet']


def collect(v):
    """All meshes of a vehicle in local coordinates: [(key, Mesh)]."""
    out = []
    for name, mesh, pivot, parent in v['parts']:
        out.append(('part:' + name, mesh.transformed(move=(-pivot[0], -pivot[1], -pivot[2]))))
    for name, mesh in v['wheel_meshes'].items():
        out.append(('wheel:' + name, mesh))
    if v.get('track'):
        out.append(('link', v['track']['link']))
    return out


def track_links(path, pitch, offset=0.0):
    """Positions and orientations of links along a closed (z, y) loop."""
    P = [np.array(p, float) for p in path]
    seg = [np.linalg.norm(P[(i + 1) % len(P)] - P[i]) for i in range(len(P))]
    total = sum(seg)
    n = max(1, int(round(total / pitch)))
    step = total / n
    cz = sum(p[0] for p in P) / len(P)
    cy = sum(p[1] for p in P) / len(P)
    out = []
    for k in range(n):
        s = (k * step + offset) % total
        i = 0
        while s > seg[i]:
            s -= seg[i]
            i += 1
        a, b = P[i], P[(i + 1) % len(P)]
        t = norm(b - a)
        p = a + t * s
        inward = norm(np.array([cz, cy]) - p)
        nrm = np.array([-t[1], t[0]])
        if np.dot(nrm, inward) < 0:
            nrm = -nrm
        out.append((p, t, nrm))
    return out, step


def export(v, preview=False):
    vid = v['id']
    meshes = collect(v)
    faces = [f for _, m in meshes for f in m.faces]
    tex, uvs = paint_faces(faces, v['scheme'], seed=zlib.crc32(vid.encode()) % 1000)
    ztex, zuvs = paint_faces(faces, v['zombie_scheme'], seed=zlib.crc32(vid.encode()) % 1000, zombie=True)
    assert len(uvs) == len(zuvs)
    tdir = os.path.join(ROOT, 'textures', 'vehicle')
    os.makedirs(tdir, exist_ok=True)
    tex.save(os.path.join(tdir, vid + '.png'))
    ztex.save(os.path.join(tdir, vid + '_zombie.png'))
    mdir = os.path.join(ROOT, 'vehicles', vid)
    k = 0
    counts = {}
    face_uvs = {}
    for key, m in meshes:
        n = len(m.faces)
        name = key.split(':')[-1]
        counts[key] = write_mesh(os.path.join(mdir, name + '.vmesh'), m.faces, uvs[k:k + n])
        face_uvs[key] = uvs[k:k + n]
        k += n
    meta = {
        'texture': f'tacztycoon:textures/vehicle/{vid}.png',
        'zombie_texture': f'tacztycoon:textures/vehicle/{vid}_zombie.png',
        'parts': [{'name': name, 'pivot': list(map(float, pivot)), 'parent': parent} for name, _, pivot, parent in v['parts']],
        'wheels': v['wheels'],
        'track': None,
    }
    if v.get('track'):
        tr = v['track']
        meta['track'] = {'pitch': tr['pitch'], 'x': tr['x'], 'path': [[float(a), float(b)] for a, b in tr['path']]}
    with open(os.path.join(ROOT, 'vehicles', vid + '.json'), 'w') as fh:
        json.dump(meta, fh, indent=1)
    total = sum(counts.values())
    print(f'{vid}: {total} quads, texture {tex.size[0]}px', {k2: c for k2, c in counts.items()})
    if preview:
        os.makedirs('/tmp/vehicles', exist_ok=True)
        for tname, tx in (('', tex), ('_zombie', ztex)):
            parts = assemble(v, face_uvs)
            for yaw, label in ((35, 'a'), (215, 'b'), (90, 'c')):
                img = render_preview(parts, tx, yaw=yaw, pitch=20 if label != 'c' else 8)
                img.save(f'/tmp/vehicles/{vid}{tname}_{label}.png')


def assemble(v, face_uvs):
    """Everything placed in vehicle space for the preview."""
    parts = []
    piv = {name: np.array(p, float) for name, _, p, _ in v['parts']}
    for name, mesh, pivot, parent in v['parts']:
        M = np.eye(4)
        M[:3, 3] = pivot
        parts.append(([f for f in collect_one(mesh, pivot).faces], face_uvs['part:' + name], M))
    for w in v['wheels']:
        M = np.eye(4)
        M[:3, 3] = (w['x'], w['y'], w['z'])
        if w['side'] < 0:
            M[0, 0] = -1  # mirror so the outer face is outside
        parts.append((v['wheel_meshes'][w['mesh']].faces, face_uvs['wheel:' + w['mesh']], M))
    if v.get('track'):
        tr = v['track']
        links, _ = track_links(tr['path'], tr['pitch'])
        for sx in (-1, 1):
            for p, t, nrm in links:
                M = np.eye(4)
                # columns: x, y (outward = -inward... link +y faces the loop inside), z = tangent
                M[:3, 0] = (1, 0, 0)
                M[:3, 1] = (0, nrm[1], nrm[0])
                M[:3, 2] = (0, t[1], t[0])
                if np.linalg.det(M[:3, :3]) < 0:
                    M[:3, 2] = -M[:3, 2]
                M[:3, 3] = (sx * tr['x'], p[1], p[0])
                parts.append((tr['link'].faces, face_uvs['link'], M))
    return parts


def collect_one(mesh, pivot):
    return mesh.transformed(move=(-pivot[0], -pivot[1], -pivot[2]))


def write_java(vehicles):
    """VehicleGeometry.java: part pivots, seats and muzzles, so the game logic matches the models."""
    out = ['package com.tacztycoon.vehicle;', '', 'import java.util.List;', 'import java.util.Map;', '',
           '/** Generated by tools/build_vehicles.py from tools/vehicle_models.py. Do not edit. */',
           'public final class VehicleGeometry {',
           '    public record Part(String name, double x, double y, double z, String parent) {', '    }', '',
           '    /** A seat; turret seats turn with the turret. shielded = protected from bullets inside the armour. */',
           '    public record Seat(String role, String part, double x, double y, double z, boolean shielded) {', '    }', '',
           '    /** A weapon muzzle, in the vehicle\'s rest pose; it moves with its part. */',
           '    public record Weapon(String name, String kind, String part, double x, double y, double z) {', '    }', '',
           '    private VehicleGeometry() {', '    }', '']
    def f(x):
        return repr(round(float(x), 4))
    parts, seats, weps = [], [], []
    for v in vehicles:
        vid = v['id']
        parts.append(f'            Map.entry("{vid}", List.of(' + ', '.join(
            f'new Part("{n}", {f(p[0])}, {f(p[1])}, {f(p[2])}, {("\"" + par + "\"") if par else "null"})' for n, _, p, par in v['parts']) + '))')
        seats.append(f'            Map.entry("{vid}", List.of(' + ', '.join(
            f'new Seat("{r}", "{pt}", {f(p[0])}, {f(p[1])}, {f(p[2])}, {str(sh).lower()})' for r, pt, p, sh in v['seats']) + '))')
        weps.append(f'            Map.entry("{vid}", List.of(' + ', '.join(
            f'new Weapon("{n}", "{k}", "{pt}", {f(p[0])}, {f(p[1])}, {f(p[2])})' for n, k, pt, p in v['weapons']) + '))')
    out.append('    public static final Map<String, List<Part>> PARTS = Map.ofEntries(\n' + ',\n'.join(parts) + ');')
    out.append('    public static final Map<String, List<Seat>> SEATS = Map.ofEntries(\n' + ',\n'.join(seats) + ');')
    out.append('    public static final Map<String, List<Weapon>> WEAPONS = Map.ofEntries(\n' + ',\n'.join(weps) + ');')
    out.append('}')
    path = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'java', 'com', 'tacztycoon', 'vehicle', 'VehicleGeometry.java')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as fh:
        fh.write('\n'.join(out) + '\n')


if __name__ == '__main__':
    want = [a for a in sys.argv[1:] if not a.startswith('--')] or VEHICLES
    built = {}
    for vid in VEHICLES:
        built[vid] = getattr(vehicle_models, 'build_' + {'battle_tank': 'tank'}.get(vid, vid))()
    if '--java-only' not in sys.argv:
        for vid in want:
            export(built[vid], preview='--preview' in sys.argv)
    write_java([built[v] for v in VEHICLES])
