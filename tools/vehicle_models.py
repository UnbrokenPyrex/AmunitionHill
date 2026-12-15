"""
The vehicles of TaCZ Tycoon, modelled in code with tools/vehicles3d.py.

Battle Tank (a modern main battle tank: slab-sided turret, 120 mm gun with thermal sleeve and bore evacuator, side skirts,
seven road wheels a side), Utility Truck (an armoured 4x4 with a roof gun ring), Armoured Personnel Carrier (an 8x8 with a
remote cannon turret and slat armour) and the Technical (a battered pickup with a heavy machine gun on a pedestal).
Each also has a rusted, blood-spattered zombie paint job for the horde versions.

Coordinates: blocks, +z forward, +y up, ground at y = 0, the vehicle centred on x = 0, z = 0.
"""
import math

import numpy as np

from vehicles3d import (Mesh, box, cbox, prism, lathe, cylinder, tube, bolt_row, grille, wheel, loft, arch, offset_poly,
                        rot_matrix, norm)


def mirror_x(m):
    return m.mirrored_x()


def both_sides(m):
    out = Mesh()
    out.add(m)
    out.add(m.mirrored_x())
    return out


def at(m, x=0.0, y=0.0, z=0.0, rx=0.0, ry=0.0, rz=0.0):
    """Rotate (z, then x, then y order) and move a mesh."""
    R = np.eye(3)
    if rz:
        R = rot_matrix('z', rz) @ R
    if rx:
        R = rot_matrix('x', rx) @ R
    if ry:
        R = rot_matrix('y', ry) @ R
    return m.transformed(R, (x, y, z))


# ---------------------------------------------------------------------------------------------------------------------
# shared details
# ---------------------------------------------------------------------------------------------------------------------
def periscope(w=0.16, mat='paint'):
    m = Mesh()
    m.add(cbox(-w / 2, 0, -0.06, w / 2, 0.08, 0.06, 'metal', b=0.012))
    m.add(box(-w / 2 + 0.015, 0.012, 0.06, w / 2 - 0.015, 0.065, 0.062, 'glass'))
    m.add(box(-w / 2 - 0.01, 0.08, -0.08, w / 2 + 0.01, 0.095, 0.09, mat))  # rain guard
    return m


def hatch(r=0.3, mat='paint', hinge=True):
    m = Mesh()
    m.add(lathe([(r + 0.04, 0.0), (r + 0.04, 0.03), (r, 0.03)], 'y', (0, 0, 0), mat, segs=20, cap_start=False))
    m.add(lathe([(r - 0.01, 0.03), (r - 0.01, 0.07), (r - 0.06, 0.09), (0.0, 0.1)], 'y', (0, 0, 0), mat, segs=20))
    if hinge:
        m.add(cylinder((-r * 0.5, 0.06, -r - 0.02), 'x', 0.03, r, 'metal', segs=8))
    m.add(tube([(-0.08, 0.1, 0.05), (-0.08, 0.15, 0.05), (0.08, 0.15, 0.05), (0.08, 0.1, 0.05)], 0.012, 'metal', segs=6))
    return m


def headlight(r=0.07, depth=0.08, mat='paint', guard=True):
    """A round headlight in a square bezel facing +z, with an optional wire guard."""
    m = Mesh()
    m.add(cbox(-r - 0.03, -r - 0.03, -depth, r + 0.03, r + 0.03, 0.0, mat, b=0.012))
    m.add(cylinder((0, 0, 0.0), 'z', r, 0.012, 'chrome', segs=14, cap_mat='lens'))
    if guard:
        for dx in (-0.4 * r, 0.0, 0.4 * r):
            m.add(tube([(dx, -r - 0.03, 0.0), (dx, -r * 0.6, 0.09), (dx, r * 0.6, 0.09), (dx, r + 0.03, 0.0)], 0.007, 'metal', segs=5))
    return m


def jerrycan(mat='jerrycan'):
    m = Mesh()
    m.add(cbox(-0.08, 0.0, -0.17, 0.08, 0.42, 0.17, mat, b=0.02))
    m.add(cylinder((0, 0.42, 0.09), 'y', 0.03, 0.04, 'metal', segs=8))
    m.add(tube([(0, 0.42, -0.12), (0, 0.47, -0.1), (0, 0.47, 0.02), (0, 0.42, 0.04)], 0.012, mat, segs=5))
    return m


def ammo_can(mat='metal', w=0.12, h=0.18, l=0.28):
    m = Mesh()
    m.add(cbox(-w / 2, 0, -l / 2, w / 2, h, l / 2, mat, b=0.012))
    m.add(box(-w / 2 - 0.005, h * 0.75, -l / 2 + 0.03, w / 2 + 0.005, h * 0.85, l / 2 - 0.03, 'dark'))
    m.add(tube([(0, h, -0.06), (0, h + 0.03, -0.04), (0, h + 0.03, 0.04), (0, h, 0.06)], 0.008, 'metal', segs=5))
    return m


def smoke_launchers(n=6, mat='paint'):
    """A bank of smoke grenade tubes on a bracket, pointing up and out (+z forward, +x outward)."""
    m = Mesh()
    m.add(cbox(-0.05, -0.05, -0.28, 0.05, 0.05, 0.28, mat, b=0.012))
    for i in range(n):
        z = -0.22 + 0.44 * i / max(1, n - 1)
        tube_m = lathe([(0.045, 0.0), (0.045, 0.22), (0.035, 0.22), (0.035, 0.2)], 'y', (0, 0, 0), 'metal', segs=8,
                       cap_end=False)
        tube_m.add(cylinder((0, 0.2, 0), 'y', 0.034, 0.005, 'dark', segs=8))
        m.add(at(tube_m, x=0.04, y=0.0, z=z, rz=-35, rx=-12))
    return m


def mg_heavy(length=1.25, mat='gun', shield=False):
    """A heavy machine gun facing +z: receiver, perforated barrel jacket, muzzle brake, spade grips and an ammo can.
    The pivot (trunnion) is at the origin."""
    m = Mesh()
    m.add(cbox(-0.08, -0.07, -0.42, 0.08, 0.09, 0.12, mat, b=0.015))
    m.add(box(-0.085, 0.0, -0.3, 0.085, 0.07, -0.1, 'dark'))  # feed cover
    m.add(box(-0.06, 0.09, -0.4, 0.06, 0.11, 0.1, mat))  # top cover
    bar = [(0.04, 0.12), (0.04, 0.22), (0.05, 0.22), (0.05, 0.6), (0.032, 0.6), (0.03, length - 0.12),
           (0.045, length - 0.12), (0.045, length), (0.02, length)]
    m.add(lathe(bar, 'z', (0, 0.02, 0), mat, segs=10))
    for k in range(5):  # cooling holes on the jacket as dark rings
        z = 0.26 + k * 0.07
        m.add(lathe([(0.051, z), (0.051, z + 0.025)], 'z', (0, 0.02, 0), 'vent', segs=10, cap_start=False, cap_end=False))
    m.add(box(-0.02, 0.1, length - 0.3, 0.02, 0.16, length - 0.27, mat))  # front sight
    # spade grips
    for sx in (-1, 1):
        m.add(tube([(sx * 0.05, 0.0, -0.42), (sx * 0.1, 0.0, -0.5), (sx * 0.1, -0.12, -0.5)], 0.016, 'rubber', segs=6))
    m.add(tube([(-0.1, -0.06, -0.5), (0.1, -0.06, -0.5)], 0.012, mat, segs=6))
    can = ammo_can('jerrycan', 0.12, 0.16, 0.26)
    m.add(at(can, x=0.16, y=-0.14, z=-0.15))
    # cradle and pintle
    m.add(cbox(-0.05, -0.16, -0.12, 0.05, -0.06, 0.08, 'metal', b=0.012))
    if shield:
        sh = Mesh()
        sh.add(cbox(-0.38, -0.25, 0.0, 0.38, 0.35, 0.03, 'paint', b=0.01))
        sh.add(box(-0.12, 0.05, -0.002, 0.12, 0.18, 0.032, 'vent'))
        for sx in (-1, 1):
            sh.add(at(cbox(-0.02, -0.25, 0.0, 0.02, 0.3, 0.32, 'paint', b=0.008), x=sx * 0.4, z=0.0, ry=sx * 30))
        m.add(at(sh, z=0.25))
    return m


def stowage_bag(w, h, l, mat='canvas'):
    m = Mesh()
    m.add(cbox(-w / 2, 0, -l / 2, w / 2, h, l / 2, mat, b=min(w, h, l) * 0.25))
    for z in (-l * 0.3, l * 0.3):
        m.add(box(-w / 2 - 0.006, 0, z - 0.02, w / 2 + 0.006, h + 0.006, z + 0.02, 'black'))
    return m


def antenna(h=1.6, mat='black'):
    m = Mesh()
    m.add(cylinder((0, 0, 0), 'y', 0.05, 0.08, 'metal', segs=8))
    m.add(lathe([(0.03, 0.08), (0.03, 0.2), (0.012, 0.2), (0.006, h)], 'y', (0, 0, 0), mat, segs=5))
    return m


# ---------------------------------------------------------------------------------------------------------------------
# track and running gear (tank)
# ---------------------------------------------------------------------------------------------------------------------
def track_link(width=0.62, pitch=0.3, thick=0.07):
    """One track shoe: length along z, the ground pad on -y, guide horns and end connectors on +y."""
    m = Mesh()
    w = width / 2
    m.add(cbox(-w, -thick / 2, -pitch * 0.46, w, thick / 2, pitch * 0.46, 'track', b=0.01))
    for sx in (-1, 1):
        m.add(box(sx * w * 0.12 if sx > 0 else -w * 0.92, -thick / 2 - 0.03, -pitch * 0.32,
                  w * 0.92 if sx > 0 else -w * 0.12, -thick / 2, pitch * 0.32, 'track_pad'))
        m.add(cbox(sx * w - 0.03 if sx > 0 else -w - 0.035, -0.03, -pitch * 0.5, sx * w + 0.035 if sx > 0 else -w + 0.03, 0.03,
                   pitch * 0.5, 'metal', b=0.008))
    # centre guide horns (between the road wheel pairs)
    m.add(prism([(-0.06, 0.0), (0.06, 0.0), (0.03, 0.09), (-0.03, 0.09)], 'x', -0.035, 0.035, 'track').transformed(move=(0, thick / 2, 0)))
    # grousers on the outside of the pad
    m.add(box(-w * 0.95, -thick / 2 - 0.035, -0.015, w * 0.95, -thick / 2 - 0.02, 0.015, 'track'))
    return m


def road_wheel(r=0.34, width=0.5):
    """A dual road wheel (two rubber-tyred discs with a gap for the guide horns) around the x axis."""
    m = Mesh()
    w = width / 2
    for sgn in (-1, 1):
        x0, x1 = (0.04, w) if sgn > 0 else (-w, -0.04)
        prof = [(r * 0.55, x0), (r * 0.86, x0), (r * 0.9, x0 + 0.01), (r, x0 + 0.02), (r, x1 - 0.02), (r * 0.9, x1 - 0.01),
                (r * 0.86, x1)]
        mats = ['paint', 'rubber', 'rubber', 'rubber', 'rubber', 'rubber']
        m.add(lathe(prof, 'x', (0, 0, 0), 'paint', segs=18, mats=mats, cap_start=False, cap_end=False))
        dish_x = x1 if sgn > 0 else x0
        dish = [(r * 0.86, dish_x), (r * 0.6, dish_x - sgn * 0.03), (r * 0.3, dish_x - sgn * 0.015), (r * 0.22, dish_x + sgn * 0.03),
                (0.0, dish_x + sgn * 0.035)]
        m.add(lathe(dish, 'x', (0, 0, 0), 'paint', segs=18, cap_start=False, cap_end=False, flip=sgn < 0))
        for k in range(6):
            a = 2 * math.pi * k / 6
            m.add(box(dish_x + (0.0 if sgn > 0 else -0.02), r * 0.42 * math.cos(a) - 0.018, r * 0.42 * math.sin(a) - 0.018,
                      dish_x + (0.02 if sgn > 0 else 0.0), r * 0.42 * math.cos(a) + 0.018, r * 0.42 * math.sin(a) + 0.018, 'bolt'))
    m.add(cylinder((-0.05, 0, 0), 'x', r * 0.5, 0.1, 'metal', segs=12))
    return m


def sprocket(r=0.4, width=0.5, teeth=11):
    m = Mesh()
    w = width / 2
    m.add(road_wheel(r * 0.78, width * 0.9))
    for sgn in (-1, 1):
        x0 = 0.05 if sgn > 0 else -w + 0.02
        x1 = w - 0.02 if sgn > 0 else -0.05
        m.add(lathe([(r * 0.62, x0), (r * 0.85, x0), (r * 0.85, x1), (r * 0.62, x1)], 'x', (0, 0, 0), 'metal', segs=teeth * 2))
        for k in range(teeth):
            a = 2 * math.pi * k / teeth
            tooth = prism([(-0.05, 0.0), (0.05, 0.0), (0.025, 0.12), (-0.025, 0.12)], 'x', x0 + 0.01, x1 - 0.01, 'metal')
            m.add(at(tooth.transformed(move=(0, r * 0.82, 0)), rx=-math.degrees(a)))
    return m


def track_path(wheels, sprocket_c, sprocket_r, idler_c, idler_r, rollers, thick=0.07, samples=10):
    """The closed loop a track runs around, in (z, y): the convex hull of all the wheels grown by half a link."""
    pts = []
    circles = [(c, r) for c, r in wheels] + [(sprocket_c, sprocket_r), (idler_c, idler_r)] + [(c, r) for c, r in rollers]
    for (cz, cy), r in circles:
        rr = r + thick / 2
        for k in range(36):
            a = 2 * math.pi * k / 36
            pts.append((cz + rr * math.cos(a), cy + rr * math.sin(a)))
    # convex hull (monotone chain)
    pts = sorted(set((round(p[0], 4), round(p[1], 4)) for p in pts))

    def cross(o, a, b):
        return (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0])
    lower, upper = [], []
    for p in pts:
        while len(lower) >= 2 and cross(lower[-2], lower[-1], p) <= 0:
            lower.pop()
        lower.append(p)
    for p in reversed(pts):
        while len(upper) >= 2 and cross(upper[-2], upper[-1], p) <= 0:
            upper.pop()
        upper.append(p)
    hull = lower[:-1] + upper[:-1]
    return hull  # counter-clockwise in (z, y)


# ---------------------------------------------------------------------------------------------------------------------
# BATTLE TANK
# ---------------------------------------------------------------------------------------------------------------------
def build_tank():
    hull = Mesh()
    P = 'paint'
    # --- lower hull between the tracks: belly and the steep lower front plate
    hull.add(prism([(-3.42, 0.5), (3.15, 0.5), (3.58, 0.98), (-3.5, 0.98)], 'x', -1.02, 1.02, 'paint',
                   side_mats=['under', P, P, P]))
    # --- upper hull with sponsons over the tracks: rear plate, deck, upper glacis, nose
    upper = [(-3.52, 0.94), (3.62, 0.94), (3.66, 1.08), (3.5, 1.28), (2.2, 1.62), (-3.42, 1.64), (-3.56, 1.5)]
    hull.add(prism(upper, 'x', -1.58, 1.58, P, side_mats=['under', P, P, P, P, P, P]))
    # chamfered hull edges along the deck
    for sx in (-1, 1):
        hull.add(prism([(-3.42, 1.58), (2.2, 1.56), (2.2, 1.64), (-3.42, 1.66)], 'x', sx * 1.58, sx * 1.6, P))
    # --- side skirts: seven armoured panels a side, the front two thicker with add-on armour blocks
    for sx in (-1, 1):
        zs = [3.42, 2.55, 1.68, 0.81, -0.06, -0.93, -1.8, -2.67, -3.4]
        for i in range(len(zs) - 1):
            z1, z0 = zs[i], zs[i + 1]
            t = 0.09 if i < 2 else 0.05
            x0, x1 = (1.6, 1.6 + t) if sx > 0 else (-1.6 - t, -1.6)
            bottom = 0.56 if i > 0 else 0.62
            panel = cbox(x0, bottom, z0 + 0.012, x1, 0.96, z1 - 0.012, P, b=0.012)
            hull.add(panel)
            xo = x1 if sx > 0 else x0
            hull.add(bolt_row((xo, 0.9, z0 + 0.1), (xo, 0.9, z1 - 0.1), 4, (sx, 0, 0)))
            if i < 2:
                # explosive reactive armour bricks
                for bz in range(3):
                    for by in range(2):
                        zz = z0 + 0.06 + bz * (z1 - z0 - 0.08) / 3
                        yy = bottom + 0.04 + by * 0.17
                        xa, xb = (xo, xo + 0.06) if sx > 0 else (xo - 0.06, xo)
                        hull.add(cbox(xa, yy, zz, xb, yy + 0.15, zz + (z1 - z0 - 0.08) / 3 - 0.02, P, b=0.01))
        # mud flap at the front of the skirt
        xa, xb = (1.6, 1.66) if sx > 0 else (-1.66, -1.6)
        hull.add(box(xa, 0.42, 3.42, xb, 0.62, 3.47, 'rubber'))
    # --- fenders' front edge and headlights
    for sx in (-1, 1):
        g = headlight(0.06, 0.06, P, guard=True)
        hull.add(at(g, x=sx * 1.3, y=1.25, z=3.52, rx=0))
        hull.add(at(cbox(-0.05, -0.04, -0.05, 0.05, 0.04, 0.05, 'metal', b=0.01), x=sx * 1.12, y=1.24, z=3.5))
        hull.add(at(box(-0.035, -0.02, 0.0, 0.035, 0.02, 0.012, 'amberlens'), x=sx * 1.12, y=1.24, z=3.55))
        # tow hooks on the nose
        hull.add(at(tube([(0, 0, 0), (0, -0.07, 0.07), (0, -0.14, 0.0)], 0.028, 'metal', segs=6), x=sx * 0.7, y=0.92, z=3.6))
        # rear tow hooks and lights
        hull.add(at(tube([(0, 0, 0), (0, -0.07, -0.07), (0, -0.14, 0.0)], 0.028, 'metal', segs=6), x=sx * 0.8, y=1.0, z=-3.5))
        rl = Mesh()
        rl.add(cbox(-0.09, -0.06, -0.06, 0.09, 0.06, 0.0, 'metal', b=0.01))
        rl.add(box(-0.07, -0.04, -0.07, 0.07, 0.04, -0.06, 'redlens'))
        hull.add(at(rl, x=sx * 1.3, y=1.42, z=-3.5))
    # --- driver's position: hatch and three periscopes on the glacis
    # (on the right of the gun, as on most tanks, so the driver's view is not straight down the barrel)
    hull.add(at(hatch(0.26, P), x=-0.52, y=1.63, z=2.55))
    for dx in (-0.74, -0.52, -0.3):
        hull.add(at(periscope(0.16, P), x=dx, y=1.6, z=2.88, rx=-14))
    # driver's vision bump and glacis bolts
    hull.add(bolt_row((-1.3, 1.53, 2.4), (1.3, 1.53, 2.4), 12, (0, 1, 0)))
    # --- engine deck: three grilles and access hatches with hinges and handles
    for gz0, gz1 in ((-3.25, -2.5), (-2.35, -1.6)):
        hull.add(grille(-1.25, -0.2, 1.645, gz0, gz1, 9, along='x'))
        hull.add(grille(0.2, 1.25, 1.645, gz0, gz1, 9, along='x'))
        hull.add(box(-0.18, 1.64, gz0, 0.18, 1.67, gz1, P))
    for hx in (-0.7, 0.7):
        hull.add(cbox(hx - 0.45, 1.64, -1.5, hx + 0.45, 1.68, -0.95, P, b=0.01))
        hull.add(at(tube([(-0.06, 0, 0), (-0.06, 0.04, 0), (0.06, 0.04, 0), (0.06, 0, 0)], 0.01, 'metal', segs=5), x=hx, y=1.68, z=-1.2))
    hull.add(bolt_row((-1.4, 1.665, -3.35), (1.4, 1.665, -3.35), 14, (0, 1, 0)))
    # --- rear: big exhaust grille with soot, plate bolts
    hull.add(box(-1.1, 1.0, -3.57, 1.1, 1.42, -3.52, 'exhaust'))
    for k in range(8):
        y = 1.04 + k * 0.05
        hull.add(box(-1.08, y, -3.6, 1.08, y + 0.022, -3.55, 'grille'))
    hull.add(bolt_row((-1.2, 1.46, -3.55), (1.2, 1.46, -3.55), 10, (0, 0, -1)))
    # --- pioneer tools and tow cable on the sponson tops
    for sx in (-1, 1):
        # tow cable loop along the side of the deck
        xx = sx * 1.45
        cable = [(xx, 1.66, -3.2), (xx, 1.66, -1.0), (xx, 1.66, 0.8), (xx, 1.66, 1.8)]
        hull.add(tube(cable, 0.025, 'black', segs=6))
        hull.add(at(tube([(0, 0, 0), (0, 0.05, 0.06), (0, 0, 0.12)], 0.02, 'metal', segs=5), x=xx, y=1.66, z=1.8))
        # stowage boxes on the rear sponsons
        hull.add(cbox(sx * 1.15 - 0.2, 1.64, -3.3 + 0.0, sx * 1.15 + 0.2, 1.86, -2.6, P, b=0.02))
    # shovel and crowbar on the left sponson
    hull.add(at(tube([(0, 0, 0), (0, 0, 1.0)], 0.02, 'wood', segs=6), x=1.3, y=1.68, z=-0.6))
    hull.add(at(cbox(-0.11, -0.01, 0, 0.11, 0.01, 0.28, 'metal', b=0.006), x=1.3, y=1.68, z=0.4))
    hull.add(at(tube([(0, 0, 0), (0, 0, 1.2)], 0.014, 'metal', segs=6), x=-1.3, y=1.68, z=-0.8))
    # turret ring splash guard
    hull.add(lathe([(1.08, 1.62), (1.08, 1.68), (1.02, 1.7)], 'y', (0, 0, 0.1), P, segs=36, cap_start=False, cap_end=False)
             .transformed(move=(0, 0, 0)))
    hull.add(cylinder((0, 1.6, 0.1), 'y', 1.04, 0.06, 'dark', segs=36))

    # ===================== TURRET (pivot at the ring centre) =====================
    tur = Mesh()
    T0 = 1.68
    top = [(1.42, 1.25), (1.52, 0.85), (1.5, -1.05), (1.38, -1.65), (1.26, -2.55), (-1.26, -2.55), (-1.38, -1.65),
           (-1.5, -1.05), (-1.52, 0.85), (-1.42, 1.25), (-0.42, 1.62), (0.42, 1.62)]
    top = [(x, z) for x, z in top]
    # turret body: sides lean inward toward the roof
    lower_poly = [(x * 1.0, z * 1.0) for x, z in top]
    upper_poly = offset_poly(list(reversed(top)), 0.08)[::-1]
    # offset_poly expects counter-clockwise (x, z) with z as the second axis; our list is clockwise seen from above
    sec = [(0.0, lower_poly), (0.62, lower_poly), (0.74, upper_poly)]
    tur.add(loft([(y, [(p[0], p[1]) for p in poly]) for y, poly in sec], P, axis='y'))
    # roof plate details: armour joint lines and bolts
    tur.add(bolt_row((-1.2, 0.74, 1.2), (1.2, 0.74, 1.2), 10, (0, 1, 0)))
    tur.add(bolt_row((-1.1, 0.74, -2.35), (1.1, 0.74, -2.35), 10, (0, 1, 0)))
    # turret ring skirt
    tur.add(cylinder((0, -0.02, 0.0), 'y', 1.0, 0.06, 'metal', segs=36))
    # gun mantlet opening frame
    tur.add(cbox(-0.38, 0.06, 1.5, 0.38, 0.6, 1.66, P, b=0.03))
    # --- commander's cupola (right side) with vision blocks, hatch and heavy MG ring
    cup = Mesh()
    cup.add(lathe([(0.4, 0.0), (0.4, 0.14), (0.36, 0.18)], 'y', (0, 0, 0), P, segs=24, cap_start=False, cap_end=False))
    for k in range(6):
        a = math.radians(-40 + k * 50)
        vb = Mesh()
        vb.add(cbox(-0.07, 0.0, 0.0, 0.07, 0.08, 0.05, 'metal', b=0.01))
        vb.add(box(-0.055, 0.015, 0.05, 0.055, 0.065, 0.052, 'glass'))
        cup.add(at(vb, x=0.38 * math.sin(a), y=0.04, z=0.38 * math.cos(a), ry=math.degrees(a)))
    cup.add(at(hatch(0.3, P), y=0.18))
    tur.add(at(cup, x=-0.72, y=0.74, z=-0.55))
    # --- loader's hatch and roof periscope (left)
    tur.add(at(hatch(0.28, P), x=0.72, y=0.74, z=-0.55))
    tur.add(at(periscope(0.18, P), x=0.72, y=0.74, z=-0.1))
    # --- gunner's primary sight "doghouse" and the commander's independent viewer
    gps = Mesh()
    gps.add(cbox(-0.24, 0.0, -0.3, 0.24, 0.3, 0.32, P, b=0.04))
    gps.add(box(-0.18, 0.06, 0.32, 0.18, 0.24, 0.325, 'glass'))
    gps.add(box(-0.22, 0.27, 0.28, 0.22, 0.29, 0.42, P))  # rain lip
    tur.add(at(gps, x=-0.82, y=0.74, z=0.75))
    citv = Mesh()
    citv.add(cylinder((0, 0, 0), 'y', 0.12, 0.28, P, segs=14))
    citv.add(cbox(-0.17, 0.28, -0.14, 0.17, 0.48, 0.14, P, b=0.03))
    citv.add(box(-0.1, 0.32, 0.14, 0.1, 0.44, 0.145, 'optic'))
    citv.add(box(-0.1, 0.32, -0.145, 0.1, 0.44, -0.14, 'glass'))
    tur.add(at(citv, x=0.95, y=0.74, z=0.35))
    # --- smoke grenade launchers on both cheeks
    for sx in (-1, 1):
        sl = smoke_launchers(6, P)
        tur.add(at(sl if sx > 0 else sl.mirrored_x(), x=sx * 1.48, y=0.5, z=0.55))
    # --- side stowage boxes and lifting eyes
    for sx in (-1, 1):
        bx = Mesh()
        bx.add(cbox(-0.12, 0.0, -0.75, 0.12, 0.42, 0.75, P, b=0.03))
        for z in (-0.4, 0.4):
            bx.add(box(-0.13, 0.3, z - 0.04, 0.13, 0.36, z + 0.04, 'metal'))
        tur.add(at(bx, x=sx * 1.62, y=0.12, z=-1.1))
        for z in (-1.9, 0.6):
            tur.add(at(tube([(0, 0, -0.06), (0, 0.08, -0.04), (0, 0.08, 0.04), (0, 0, 0.06)], 0.018, 'metal', segs=5),
                       x=sx * 1.25, y=0.74, z=z))
    # --- bustle rack: tube railing around the rear with bags, boxes and a rolled camo net
    rack = Mesh()
    rz0, rz1 = -2.55, -3.25
    for x in (-1.3, -0.65, 0.0, 0.65, 1.3):
        rack.add(tube([(x, 0.1, rz0), (x, 0.1, rz1), (x, 0.62, rz1)], 0.022, 'metal', segs=6))
    rack.add(tube([(-1.3, 0.62, rz1), (1.3, 0.62, rz1)], 0.022, 'metal', segs=6))
    rack.add(tube([(-1.3, 0.38, rz1), (1.3, 0.38, rz1)], 0.018, 'metal', segs=6))
    rack.add(box(-1.32, 0.08, rz1, 1.32, 0.12, rz0, 'mesh'))
    for sx in (-1, 1):
        rack.add(tube([(sx * 1.32, 0.1, rz0 + 0.02), (sx * 1.38, 0.1, -2.0), (sx * 1.38, 0.55, -2.0)], 0.02, 'metal', segs=6))
    rack.add(at(stowage_bag(0.55, 0.32, 0.5), x=-0.8, y=0.12, z=-2.9))
    rack.add(at(stowage_bag(0.45, 0.4, 0.55, 'canvas'), x=-0.2, y=0.12, z=-2.9))
    rack.add(at(ammo_can('metal', 0.3, 0.26, 0.5), x=0.45, y=0.12, z=-2.92))
    rack.add(at(jerrycan(), x=1.05, y=0.12, z=-2.9))
    rack.add(cylinder((-1.2, 0.72, -2.75), 'x', 0.16, 2.4, 'net', segs=12))
    tur.add(rack)
    # --- wind sensor mast and two antennas
    tur.add(at(tube([(0, 0, 0), (0, 0.45, 0)], 0.018, 'metal', segs=6), x=0.0, y=0.74, z=-2.2))
    tur.add(at(box(-0.12, 0.0, -0.015, 0.12, 0.03, 0.015, 'black'), y=1.19, z=-2.2))
    for sx in (-1, 1):
        tur.add(at(antenna(1.7), x=sx * 1.0, y=0.74, z=-2.35))

    # ===================== GUN (pivot at the trunnions) =====================
    gun = Mesh()
    L = 4.6
    # mantlet: armoured block, coax MG port, sight aperture
    gun.add(cbox(-0.32, -0.24, -0.15, 0.32, 0.24, 0.3, P, b=0.05))
    gun.add(box(0.18, -0.06, 0.3, 0.26, 0.02, 0.305, 'vent'))  # coax port
    gun.add(lathe([(0.17, 0.3), (0.17, 0.42), (0.12, 0.48)], 'z', (0, 0, 0), 'canvas', segs=16, cap_start=False, cap_end=False))
    # barrel with thermal sleeve, clamp bands, bore evacuator and muzzle reference sensor
    prof = [(0.12, 0.46), (0.115, 1.2), (0.11, 1.6), (0.15, 1.75), (0.15, 2.25), (0.11, 2.4), (0.105, L - 0.15),
            (0.115, L - 0.1), (0.115, L), (0.06, L), (0.06, L - 0.02)]
    mats = ['barrel'] * (len(prof) - 1)
    mats[-2] = 'dark'
    gun.add(lathe(prof, 'z', (0, 0, 0), 'barrel', segs=16, mats=mats, cap_start=False, cap_end=False))
    for z in (0.8, 1.35, 2.8, 3.4, 4.0):
        r = 0.125 if z < 1.6 else 0.115
        gun.add(lathe([(r, z), (r, z + 0.05)], 'z', (0, 0, 0), 'metal', segs=16, cap_start=False, cap_end=False))
    gun.add(box(-0.04, 0.1, L - 0.42, 0.04, 0.18, L - 0.3, 'metal'))
    gun.add(tube([(0, 0.12, L - 0.32), (0, 0.17, 0.6), (0, 0.13, 0.35)], 0.012, 'black', segs=5))

    # ===================== COMMANDER'S MG (pivot on the cupola) =====================
    cmg = mg_heavy(1.15, 'gun')

    # ===================== running gear =====================
    rw_r = 0.34
    road = [(2.38 - i * 0.79, 0.4) for i in range(7)]
    spro_c, spro_r = (-3.15, 0.66), 0.38
    idl_c, idl_r = (3.12, 0.62), 0.33
    rollers = [((1.6, 0.86), 0.09), ((0.0, 0.87), 0.09), ((-1.6, 0.86), 0.09)]
    path = track_path([(c, rw_r) for c in road], spro_c, spro_r, idl_c, idl_r, rollers, thick=0.07)
    wheels = []
    for sx in (-1, 1):
        x = sx * 1.32
        for c in road:
            wheels.append({'mesh': 'roadwheel', 'x': x, 'y': c[1], 'z': c[0], 'r': rw_r, 'side': sx, 'steer': False})
        wheels.append({'mesh': 'sprocket', 'x': x, 'y': spro_c[1], 'z': spro_c[0], 'r': spro_r, 'side': sx, 'steer': False})
        wheels.append({'mesh': 'idler', 'x': x, 'y': idl_c[1], 'z': idl_c[0], 'r': idl_r, 'side': sx, 'steer': False})
        for c, r in rollers:
            wheels.append({'mesh': 'roller', 'x': x, 'y': c[1], 'z': c[0], 'r': r, 'side': sx, 'steer': False})
    roller = Mesh()
    roller.add(lathe([(0.0, -0.22), (0.09, -0.22), (0.09, 0.22), (0.0, 0.22)], 'x', (0, 0, 0), 'rubber', segs=10))
    return {
        'id': 'battle_tank',
        'scheme': 'woodland',
        'zombie_scheme': 'zombie_olive',
        'parts': [
            ('hull', hull, (0, 0, 0), None),
            ('turret', tur.transformed(move=(0, T0, 0.1)), (0, T0, 0.1), 'hull'),
            ('gun', gun.transformed(move=(0, T0 + 0.36, 0.1 + 1.55)), (0, T0 + 0.36, 0.1 + 1.55), 'turret'),
            ('cmg', at(cmg, y=0.24).transformed(move=(-0.72, T0 + 0.92, 0.1 - 0.55 + 0.05)), (-0.72, T0 + 0.92, 0.1 - 0.5), 'turret'),
        ],
        'wheel_meshes': {'roadwheel': road_wheel(rw_r, 0.5), 'sprocket': sprocket(spro_r, 0.5), 'idler': road_wheel(idl_r, 0.5),
                         'roller': roller},
        'wheels': wheels,
        'track': {'link': track_link(0.62, 0.3), 'pitch': 0.3, 'x': 1.32, 'path': path},
        'seats': [('driver', 'hull', (-0.52, 0.36, 2.45), True), ('gunner', 'turret', (0.72, 1.15, -0.45), True),
                  ('commander', 'turret', (-0.72, 1.33, -0.45), True)],
        'weapons': [('cannon', 'cannon', 'gun', (0.0, T0 + 0.36, 0.1 + 1.55 + 4.6)),
                    ('coax', 'mg', 'gun', (0.22, T0 + 0.34, 0.1 + 1.55 + 0.32)),
                    ('cmg', 'hmg', 'cmg', (-0.72, T0 + 0.92 + 0.26, -0.4 + 1.15))],
    }


# ---------------------------------------------------------------------------------------------------------------------
# shared wheeled-vehicle parts
# ---------------------------------------------------------------------------------------------------------------------
def axle(z, y, half, diff_r=0.16, mat='dark'):
    """A beam axle under the body: differential housing in the middle, shafts out to the hubs."""
    m = Mesh()
    m.add(lathe([(0.0, -0.18), (diff_r * 0.7, -0.18), (diff_r, -0.08), (diff_r, 0.08), (diff_r * 0.7, 0.18), (0.0, 0.18)],
                'x', (0, y, z), mat, segs=12))
    m.add(cylinder((-half, y, z), 'x', 0.06, half * 2, mat, segs=8))
    return m


def wishbones(x_in, x_out, y, z, mat='dark'):
    m = Mesh()
    for dy in (-0.12, 0.1):
        for dz in (-0.18, 0.18):
            m.add(tube([(x_in, y + dy, z + dz), (x_out, y + dy * 0.6, z)], 0.025, mat, segs=6))
    m.add(tube([(x_in * 0.9, y + 0.35, z - 0.05), (x_out * 0.95, y + 0.05, z)], 0.04, 'metal', segs=8))  # shock absorber
    return m


def mirror(side):
    m = Mesh()
    m.add(tube([(0, 0, 0), (side * 0.16, 0.05, 0.02), (side * 0.22, 0.12, 0.02)], 0.012, 'black', segs=5))
    m.add(cbox(side * 0.16 - 0.06, 0.08, -0.01, side * 0.16 + 0.06, 0.26, 0.05, 'black', b=0.01))
    m.add(box(side * 0.16 - 0.05, 0.09, 0.05, side * 0.16 + 0.05, 0.25, 0.052, 'glass'))
    return m


def wheel_set(xs, zs, r, w, steer_front=1, y=None):
    """Wheel instances: xs = half track, zs = axle positions (front first). The first `steer_front` axles steer."""
    out = []
    for i, z in enumerate(zs):
        for sx in (-1, 1):
            out.append({'mesh': 'wheel', 'x': sx * xs, 'y': y if y is not None else r, 'z': z, 'r': r, 'side': sx,
                        'steer': i < steer_front})
    return out


# ---------------------------------------------------------------------------------------------------------------------
# UTILITY TRUCK (armoured 4x4 with a roof gun ring)
# ---------------------------------------------------------------------------------------------------------------------
def build_utility_truck():
    P = 'paint'
    b = Mesh()
    R, W = 0.46, 0.4
    AX = (1.62, -1.58)
    # chassis, axles, suspension
    b.add(box(-0.6, 0.38, -2.15, 0.6, 0.62, 2.2, 'under'))
    for z in AX:
        b.add(axle(z, R, 0.85))
        for sx in (-1, 1):
            b.add(wishbones(sx * 0.55, sx * 0.78, R + 0.05, z) if sx > 0 else wishbones(-0.55, -0.78, R + 0.05, z))
    # hood and fenders (loft along z), sloping down at the nose
    def hood_sec(top, half):
        return [(-half, 0.95), (half, 0.95), (half + 0.02, top - 0.08), (half - 0.05, top), (-half + 0.05, top), (-half - 0.02, top - 0.08)]
    b.add(loft([(0.6, hood_sec(1.3, 1.1)), (1.95, hood_sec(1.28, 1.1)), (2.32, hood_sec(1.12, 1.07))], P, axis='z'))
    # hood louvres and latches
    b.add(grille(-0.42, 0.42, 1.29, 0.95, 1.55, 8, along='x'))
    for sx in (-1, 1):
        b.add(at(cbox(-0.03, -0.1, -0.02, 0.03, 0.02, 0.02, 'rubber', b=0.008), x=sx * 1.11, y=1.2, z=1.85))
    # grille and radiator between the front wheels
    gr = Mesh()
    gr.add(cbox(-0.66, 0.6, 1.98, 0.66, 0.96, 2.28, P, b=0.03))
    for k in range(13):
        x = -0.5 + k * (1.0 / 12)
        gr.add(box(x - 0.02, 0.66, 2.28, x + 0.02, 0.92, 2.29, 'vent'))
    b.add(gr)
    for sx in (-1, 1):
        hl = Mesh()
        hl.add(cbox(-0.12, -0.11, -0.06, 0.12, 0.11, 0.0, P, b=0.02))
        hl.add(cylinder((0, 0, 0.0), 'z', 0.085, 0.012, 'chrome', segs=14, cap_mat='lens'))
        b.add(at(hl, x=sx * 0.52, y=0.8, z=2.3))
        b.add(at(box(-0.05, -0.03, 0, 0.05, 0.03, 0.012, 'amberlens'), x=sx * 0.52, y=0.63, z=2.29))
    # bumper with winch and shackles
    b.add(cbox(-1.12, 0.52, 2.26, 1.12, 0.7, 2.46, P, b=0.02))
    b.add(cylinder((-0.28, 0.61, 2.36), 'x', 0.07, 0.56, 'metal', segs=10))
    b.add(box(-0.3, 0.55, 2.3, 0.3, 0.67, 2.47, 'dark'))
    for sx in (-1, 1):
        b.add(at(tube([(0, 0, 0), (0, -0.06, 0.06), (0, -0.12, 0)], 0.022, 'red', segs=6), x=sx * 0.85, y=0.6, z=2.47))
    # cab and rear body: lower walls, window band, roof; rear slopes down
    def body_sec(top, half_low, half_top):
        return [(-half_low, 0.6), (half_low, 0.6), (half_low, 1.28), (half_top, top), (-half_top, top), (-half_low, 1.28)]
    b.add(loft([(-2.3, body_sec(1.42, 1.08, 1.0)), (-2.05, body_sec(1.86, 1.1, 1.0)), (0.62, body_sec(1.86, 1.1, 1.0))], P, axis='z'))
    # windscreen frame and two panes leaning back
    for sx in (-1, 1):
        x0, x1 = (0.05, 0.95) if sx > 0 else (-0.95, -0.05)
        pane = [(x0, 1.34, 0.645), (x1, 1.34, 0.645), (x1, 1.8, 0.6), (x0, 1.8, 0.6)]
        b.face if False else None
        g = Mesh()
        g.face(pane, 'glass', outward=(0, 0.1, 1))
        b.add(g)
    b.add(box(-0.05, 1.3, 0.6, 0.05, 1.86, 0.66, P))  # centre pillar
    b.add(box(-1.0, 1.8, 0.58, 1.0, 1.86, 0.66, P))
    b.add(box(-1.0, 1.28, 0.6, 1.0, 1.34, 0.67, P))
    for sx in (-1, 1):
        b.add(box(sx * 0.95 - (0.05 if sx > 0 else 0.0) if sx > 0 else -1.0, 1.28, 0.58, sx * 1.0 if sx > 0 else -0.95, 1.86, 0.67, P))
        b.add(at(box(-0.4, 0, -0.008, 0.4, 0.012, 0.008, 'black'), x=sx * 0.5, y=1.36, z=0.66, rz=sx * 8))  # wipers
    # side windows, door seams, handles, hinges, armour bolts
    for sx in (-1, 1):
        xo = sx * 1.1
        for z0, z1 in ((0.02, 0.5), (-0.92, -0.08)):
            g0, g1 = (xo - 0.005, xo + 0.012) if sx > 0 else (xo - 0.012, xo + 0.005)
            b.add(box(g0, 1.36, z0, g1, 1.76, z1, 'glass'))
            # door outline (seams)
            for zz in (z0 - 0.06, z1 + 0.06):
                b.add(box(g0, 0.64, zz - 0.008, g1, 1.82, zz + 0.008, 'vent'))
            b.add(box(g0, 0.66, z0 - 0.06, g1, 0.675, z1 + 0.06, 'vent'))
            # handle and hinges
            b.add(at(cbox(-0.02, -0.02, -0.07, 0.02, 0.02, 0.07, 'black', b=0.005), x=xo + sx * 0.02, y=1.2, z=z0 + 0.06))
            for y in (0.8, 1.55):
                b.add(cylinder((xo + sx * 0.01, y, z1 + 0.05), 'y', 0.025, 0.12, 'metal', segs=6))
            b.add(bolt_row((xo, 0.75, z0), (xo, 0.75, z1), 5, (sx, 0, 0)))
            b.add(bolt_row((xo, 1.25, z0), (xo, 1.25, z1), 5, (sx, 0, 0)))
        b.add(at(mirror(sx), x=sx * 1.1, y=1.38, z=0.55))
    # rear: hatch, lights, bumper, pintle, jerrycans
    b.add(box(-0.9, 0.7, -2.31, 0.9, 1.35, -2.3, 'vent'))
    b.add(cbox(-0.88, 0.72, -2.33, 0.88, 1.34, -2.3, P, b=0.015))
    for sx in (-1, 1):
        rl = Mesh()
        rl.add(cbox(-0.1, -0.12, -0.05, 0.1, 0.12, 0.0, 'black', b=0.01))
        rl.add(box(-0.08, 0.0, -0.06, 0.08, 0.1, -0.05, 'redlens'))
        rl.add(box(-0.08, -0.1, -0.06, 0.08, -0.02, -0.05, 'amberlens'))
        b.add(at(rl, x=sx * 0.95, y=1.0, z=-2.3))
        b.add(at(jerrycan(), x=sx * 1.2, y=0.7, z=-1.9))
        b.add(at(cbox(-0.02, 0, -0.2, 0.06, 0.5, 0.2, 'metal', b=0.01), x=sx * 1.1, y=0.66, z=-1.9))
    b.add(cbox(-1.1, 0.5, -2.48, 1.1, 0.68, -2.28, P, b=0.02))
    b.add(at(tube([(0, 0, 0), (0, 0, -0.12), (0, -0.08, -0.12)], 0.03, 'metal', segs=6), y=0.58, z=-2.48))
    # snorkel up the right A-pillar, exhaust on the left
    b.add(tube([(-1.12, 1.0, 0.85), (-1.18, 1.2, 0.72), (-1.18, 1.95, 0.72)], 0.06, 'black', segs=8))
    b.add(lathe([(0.0, 1.95), (0.09, 1.95), (0.1, 2.05), (0.0, 2.08)], 'y', (-1.18, 0, 0.72), 'black', segs=10))
    b.add(tube([(1.0, 0.55, -1.0), (1.14, 0.55, -1.6), (1.14, 0.62, -2.2)], 0.035, 'exhaust', segs=8))
    # antennas and roof
    b.add(cbox(-1.02, 1.84, -2.07, 1.02, 1.92, 0.62, P, b=0.02))
    for sx in (-1, 1):
        b.add(at(antenna(1.8), x=sx * 0.92, y=1.92, z=-1.9))
    b.add(bolt_row((-0.9, 1.92, 0.5), (0.9, 1.92, 0.5), 9, (0, 1, 0)))
    # wheel wells' mud flaps
    for sx in (-1, 1):
        for z in (AX[0] - 0.52, AX[1] - 0.52):
            b.add(box(sx * 0.9 - 0.2, 0.42, z - 0.01, sx * 0.9 + 0.2, 0.62, z + 0.01, 'rubber'))
    # --- gun ring and shield (turret, yaw) and the heavy MG (pitch)
    T = Mesh()
    T.add(lathe([(0.62, 0.0), (0.62, 0.1), (0.56, 0.12), (0.5, 0.12), (0.5, 0.0)], 'y', (0, 0, 0), 'metal', segs=28,
                cap_start=False, cap_end=False))
    sh = Mesh()
    sh.add(cbox(-0.42, 0.0, -0.03, 0.42, 0.62, 0.03, P, b=0.012))
    sh.add(box(-0.16, 0.38, 0.03, 0.16, 0.55, 0.035, 'glass'))
    sh.add(box(-0.16, 0.38, -0.035, 0.16, 0.55, -0.03, 'glass'))
    T.add(at(sh, y=0.1, z=0.62))
    for sx in (-1, 1):
        side = Mesh()
        side.add(cbox(-0.025, 0.0, -0.3, 0.025, 0.52, 0.3, P, b=0.01))
        side.add(box(-0.03, 0.3, -0.12, 0.03, 0.45, 0.12, 'glass'))
        T.add(at(side, x=sx * 0.62, y=0.1, z=0.35, ry=sx * -35))
    T.add(cylinder((0, 0.0, 0.0), 'y', 0.05, 0.62, 'metal', segs=8))  # pintle post
    gun = mg_heavy(1.25, 'gun')
    piv_t = (0.0, 1.92, -0.25)
    piv_g = (0.0, 1.92 + 0.72, -0.25)
    wm = wheel(R, W, offroad=True)
    wm.add(lathe([(0.0, 0.2), (0.16, 0.2), (0.12, 0.26), (0.0, 0.27)], 'x', (0, 0, 0), 'metal', segs=10))  # geared hub
    return {
        'id': 'utility_truck', 'scheme': 'desert', 'zombie_scheme': 'zombie_tan',
        'parts': [('hull', b, (0, 0, 0), None),
                  ('turret', T.transformed(move=piv_t), piv_t, 'hull'),
                  ('gun', gun.transformed(move=piv_g), piv_g, 'turret')],
        'wheel_meshes': {'wheel': wm},
        'wheels': wheel_set(0.9, AX, R, W),
        'track': None,
        'seats': [('driver', 'hull', (0.45, 0.13, 0.15), True), ('gunner', 'turret', (0.0, 0.85, -0.45), False),
                  ('passenger', 'hull', (-0.45, 0.13, 0.15), True), ('passenger', 'hull', (0.45, 0.13, -0.85), True),
                  ('passenger', 'hull', (-0.45, 0.13, -0.85), True)],
        'weapons': [('hmg', 'hmg', 'gun', (piv_g[0], piv_g[1] + 0.02, piv_g[2] + 1.25))],
    }


# ---------------------------------------------------------------------------------------------------------------------
# ARMOURED PERSONNEL CARRIER (8x8, remote cannon turret, slat armour)
# ---------------------------------------------------------------------------------------------------------------------
def build_apc():
    P = 'paint'
    b = Mesh()
    R, W = 0.5, 0.42
    AXLES = (2.45, 1.35, -0.95, -2.05)
    WX = 1.18
    base = [(-0.4, 0.62), (0.4, 0.62), (0.98, 0.92), (0.98, 1.16), (1.46, 1.2), (1.42, 1.92), (1.22, 2.24), (-1.22, 2.24),
            (-1.42, 1.92), (-1.46, 1.2), (-0.98, 1.16), (-0.98, 0.92)]

    def sec(z):
        top = 2.24
        if z > 1.9:
            top = 2.24 - (z - 1.9) / (3.42 - 1.9) * (2.24 - 1.45)
        bottom_rise = 0.0
        if z > 2.8:
            bottom_rise = (z - 2.8) / (3.5 - 2.8) * 0.5
        pts = []
        for x, y in base:
            yy = max(y + (bottom_rise if y < 1.0 else 0.0), 0.62)
            yy = min(yy, top)
            if y >= 1.9 and top < 2.24:
                # keep the roof chamfer shape while the roof drops
                yy = top - (2.24 - y)
            pts.append((x, min(yy, top)))
        return pts
    zs = [-3.42, -3.3] + [round(-3.0 + i * 0.6, 3) for i in range(9)] + [2.2, 2.6, 3.0, 3.3, 3.48]
    sections = [(z, sec(z)) for z in zs]
    # rear plate chamfer
    sections[0] = (-3.48, [(x * 0.96, max(0.66, y * 0.98)) for x, y in sec(-3.42)])
    b.add(loft(sections, P, axis='z', side_mats=['under', 'under', 'under', P, P, P, P, P, P, P, P, 'under']))
    # axles, suspension and wheel-well liners
    for z in AXLES:
        b.add(axle(z, R, WX - 0.1))
        for sx in (-1, 1):
            b.add(arch(z, R, R + 0.08, R + 0.14, sx * 0.98 if sx > 0 else -1.46, 1.46 if sx > 0 else -0.98, 'under', segs=8,
                       a0=0, a1=180))
    # front: driver's hatch and periscopes, headlight clusters, tow eyes, trim vane
    b.add(at(hatch(0.26, P), x=0.62, y=2.06, z=2.05))
    for k in range(3):
        b.add(at(periscope(0.15, P), x=0.42 + k * 0.2, y=1.98, z=2.42, rx=-24))
    for sx in (-1, 1):
        hc = Mesh()
        hc.add(cbox(-0.18, -0.1, -0.08, 0.18, 0.1, 0.0, P, b=0.02))
        for dx in (-0.08, 0.08):
            hc.add(cylinder((dx, 0, 0), 'z', 0.06, 0.012, 'chrome', segs=12, cap_mat='lens'))
        hc.add(tube([(-0.2, -0.1, 0.0), (-0.2, 0.0, 0.1), (0.2, 0.0, 0.1), (0.2, -0.1, 0.0)], 0.01, 'metal', segs=5))
        b.add(at(hc, x=sx * 1.05, y=1.5, z=3.38, rx=-30))
        b.add(at(tube([(0, 0, 0), (0, -0.06, 0.08), (0, -0.12, 0)], 0.03, 'metal', segs=6), x=sx * 0.55, y=1.05, z=3.48))
    b.add(bolt_row((-1.2, 1.6, 3.2), (1.2, 1.6, 3.2), 12, (0, 1, 0)))
    # rear ramp with hinges, a door in it, lights and steps
    rp = Mesh()
    rp.add(cbox(-0.95, 0.72, -3.52, 0.95, 2.0, -3.46, P, b=0.02))
    rp.add(cbox(-0.35, 0.95, -3.55, 0.35, 1.85, -3.5, P, b=0.015))
    rp.add(box(-0.2, 1.55, -3.56, 0.2, 1.75, -3.55, 'glass'))
    rp.add(at(cbox(-0.02, -0.02, -0.08, 0.02, 0.02, 0.0, 'black', b=0.005), x=0.25, y=1.35, z=-3.55))
    for x in (-0.7, 0.7):
        rp.add(cylinder((x - 0.12, 0.74, -3.5), 'x', 0.04, 0.24, 'metal', segs=8))
    b.add(rp)
    for sx in (-1, 1):
        rl = Mesh()
        rl.add(cbox(-0.08, -0.14, -0.06, 0.08, 0.14, 0.0, 'black', b=0.01))
        rl.add(box(-0.06, 0.02, -0.07, 0.06, 0.12, -0.06, 'redlens'))
        rl.add(box(-0.06, -0.12, -0.07, 0.06, -0.02, -0.06, 'amberlens'))
        b.add(at(rl, x=sx * 1.18, y=1.75, z=-3.46))
    # exhaust grille on the right, stowage boxes, jerrycans, roof hatches
    b.add(box(-1.47, 1.45, 1.4, -1.43, 1.8, 2.0, 'exhaust'))
    for k in range(6):
        b.add(box(-1.49, 1.48 + k * 0.05, 1.42, -1.45, 1.5 + k * 0.05, 1.98, 'grille'))
    b.add(at(hatch(0.3, P), x=-0.55, y=2.24, z=0.9))
    b.add(at(hatch(0.32, P), x=0.0, y=2.24, z=-2.3))
    b.add(at(hatch(0.32, P), x=-0.75, y=2.24, z=-2.3))
    for z in (-1.4, -2.9):
        b.add(cbox(0.4, 2.24, z - 0.35, 1.15, 2.5, z + 0.35, P, b=0.03))
    b.add(at(jerrycan(), x=-1.05, y=2.24, z=-1.4))
    b.add(at(jerrycan(), x=-1.05, y=2.24, z=-1.0))
    b.add(bolt_row((-1.2, 2.24, -3.3), (1.2, 2.24, -3.3), 12, (0, 1, 0)))
    for sx in (-1, 1):
        b.add(at(antenna(2.0), x=sx * 1.15, y=2.24, z=-3.2))
    # slat armour cages along both sides and the rear corners
    for sx in (-1, 1):
        xo = sx * 1.66
        z0, z1 = -3.3, 2.75
        for y in (1.02, 1.6, 2.06):
            b.add(box(xo - 0.03, y, z0, xo + 0.03, y + 0.05, z1, 'metal'))
        n = 34
        for k in range(n + 1):
            z = z0 + (z1 - z0) * k / n
            b.add(box(xo - 0.015, 1.02, z - 0.012, xo + 0.015, 2.11, z + 0.012, 'metal'))
        for z in (z0, -1.5, 0.3, z1):
            b.add(tube([(sx * 1.44, 1.6, z), (xo, 1.6, z)], 0.025, 'metal', segs=6))
            b.add(tube([(sx * 1.33, 2.06, z), (xo, 2.06, z)], 0.025, 'metal', segs=6))
    # --- remote weapon turret (yaw) and its cannon (pitch)
    T = Mesh()
    T.add(cylinder((0, 0.0, 0), 'y', 0.75, 0.08, 'metal', segs=30))
    T.add(cbox(-0.55, 0.08, -0.6, 0.55, 0.6, 0.55, P, b=0.06))
    T.add(cbox(-0.3, 0.6, -0.4, 0.3, 0.7, 0.2, P, b=0.03))
    sensor = Mesh()
    sensor.add(cbox(-0.17, 0.0, -0.2, 0.17, 0.3, 0.24, P, b=0.03))
    sensor.add(box(-0.13, 0.05, 0.24, -0.01, 0.16, 0.245, 'optic'))
    sensor.add(box(0.02, 0.05, 0.24, 0.13, 0.16, 0.245, 'glass'))
    sensor.add(box(-0.13, 0.18, 0.24, 0.13, 0.26, 0.245, 'glass'))
    T.add(at(sensor, x=0.6, y=0.5, z=0.1))
    T.add(at(ammo_can('metal', 0.32, 0.36, 0.55), x=-0.75, y=0.12, z=-0.1))
    for sx in (-1, 1):
        sl = smoke_launchers(4, P)
        T.add(at(sl if sx > 0 else sl.mirrored_x(), x=sx * 0.6, y=0.35, z=-0.45))
    G = Mesh()
    G.add(cbox(-0.2, -0.16, -0.35, 0.2, 0.18, 0.35, P, b=0.03))
    prof = [(0.07, 0.35), (0.07, 0.6), (0.055, 0.6), (0.045, 2.15), (0.07, 2.15), (0.07, 2.45), (0.03, 2.45)]
    G.add(lathe(prof, 'z', (0, 0, 0), 'gun', segs=12))
    for k in range(3):
        G.add(box(-0.075, -0.01, 2.2 + k * 0.08, 0.075, 0.01, 2.23 + k * 0.08, 'vent'))
    G.add(lathe([(0.03, 0.35), (0.03, 0.9), (0.02, 0.9)], 'z', (0.24, -0.04, 0), 'gun', segs=8))  # coax MG
    piv_t = (0.0, 2.24, 0.25)
    piv_g = (0.0, 2.24 + 0.36, 0.25 + 0.55)
    wm = wheel(R, W, offroad=True)
    return {
        'id': 'apc', 'scheme': 'olive', 'zombie_scheme': 'zombie_olive',
        'parts': [('hull', b, (0, 0, 0), None),
                  ('turret', T.transformed(move=piv_t), piv_t, 'hull'),
                  ('gun', G.transformed(move=piv_g), piv_g, 'turret')],
        'wheel_meshes': {'wheel': wm},
        'wheels': wheel_set(WX, AXLES, R, W, steer_front=2),
        'track': None,
        'seats': [('driver', 'hull', (0.62, 0.72, 2.0), True), ('gunner', 'hull', (-0.55, 0.85, 0.9), True)]
                 + [('passenger', 'hull', (sx * 0.6, 0.55, z), True) for z in (-1.0, -1.8, -2.6) for sx in (1, -1)],
        'weapons': [('autocannon', 'autocannon', 'gun', (piv_g[0], piv_g[1], piv_g[2] + 2.45)),
                    ('coax', 'mg', 'gun', (piv_g[0] + 0.24, piv_g[1] - 0.04, piv_g[2] + 0.9))],
    }


# ---------------------------------------------------------------------------------------------------------------------
# TECHNICAL (battered pickup with a heavy MG on a pedestal)
# ---------------------------------------------------------------------------------------------------------------------
def build_technical():
    P = 'paint'
    b = Mesh()
    R, W = 0.38, 0.3
    AX = (1.5, -1.5)
    b.add(box(-0.55, 0.36, -2.3, 0.55, 0.55, 2.3, 'under'))
    for z in AX:
        b.add(axle(z, R, 0.72))
    # body sides and hood (loft): front fenders, cab, bed
    def lower(top, half):
        return [(-half, 0.55), (half, 0.55), (half + 0.03, top - 0.12), (half - 0.03, top), (-half + 0.03, top), (-half - 0.03, top - 0.12)]
    b.add(loft([(0.75, lower(1.12, 0.96)), (2.2, lower(1.06, 0.94)), (2.42, lower(0.98, 0.9))], P, axis='z'))
    # wheel arches cut visually by black liners and flares
    for z in AX:
        for sx in (-1, 1):
            b.add(arch(z, R, R + 0.04, R + 0.1, sx * 0.88 if sx > 0 else -1.02, 1.02 if sx > 0 else -0.88, P, segs=10))
    # cab
    cab = [(-0.97, 0.55), (0.97, 0.55), (0.98, 1.15), (0.86, 1.72), (-0.86, 1.72), (-0.98, 1.15)]
    b.add(loft([(-0.55, cab), (0.62, cab), (0.75, [(x * 0.99, min(y, 1.15) if y > 1.2 else y) for x, y in cab])], P, axis='z'))
    # windscreen: sloped glass between the cab roof and the hood
    g = Mesh()
    g.face([(-0.82, 1.18, 1.02), (0.82, 1.18, 1.02), (0.8, 1.7, 0.62), (-0.8, 1.7, 0.62)], 'glass', outward=(0, 0.6, 1))
    b.add(g)
    b.add(prism([(0.62, 1.15), (1.05, 1.15), (0.62, 1.72)], 'x', -0.86, -0.8, P))
    b.add(prism([(0.62, 1.15), (1.05, 1.15), (0.62, 1.72)], 'x', 0.8, 0.86, P))
    for sx in (-1, 1):
        xo = sx * 0.94
        g0, g1 = (xo - 0.005, xo + 0.01) if sx > 0 else (xo - 0.01, xo + 0.005)
        b.add(box(g0 if sx > 0 else g0, 1.2, -0.45, g1, 1.62, 0.55, 'glass'))
        b.add(box(g0, 1.18, 0.05, g1, 1.66, 0.09, P))  # B pillar
        b.add(box(g0, 0.6, 0.6, g1, 1.15, 0.615, 'vent'))  # door seam
        b.add(at(cbox(-0.02, -0.02, -0.06, 0.02, 0.02, 0.06, 'chrome', b=0.005), x=xo + sx * 0.03, y=1.05, z=0.3))
        b.add(at(mirror(sx), x=sx * 0.96, y=1.2, z=0.6))
    b.add(box(-0.7, 1.24, -0.56, 0.7, 1.6, -0.555, 'glass'))  # rear window
    # front: grille, chrome bars, headlights, bull bar
    b.add(cbox(-0.72, 0.6, 2.4, 0.72, 0.95, 2.47, 'chrome', b=0.015))
    for k in range(5):
        y = 0.64 + k * 0.065
        b.add(box(-0.62, y, 2.47, 0.62, y + 0.03, 2.48, 'black'))
    for sx in (-1, 1):
        hl = Mesh()
        hl.add(cbox(-0.14, -0.07, -0.04, 0.14, 0.07, 0.0, 'chrome', b=0.01))
        hl.add(box(-0.12, -0.05, 0.0, 0.12, 0.05, 0.005, 'lens'))
        b.add(at(hl, x=sx * 0.76, y=0.85, z=2.45))
        b.add(at(box(-0.06, -0.025, 0, 0.06, 0.025, 0.006, 'amberlens'), x=sx * 0.78, y=0.7, z=2.44))
    b.add(cbox(-0.98, 0.45, 2.42, 0.98, 0.6, 2.56, 'chrome', b=0.02))
    bull = [(-0.75, 0.55, 2.58), (-0.75, 1.15, 2.6), (0.75, 1.15, 2.6), (0.75, 0.55, 2.58)]
    b.add(tube(bull, 0.04, 'black', segs=8))
    b.add(tube([(-0.75, 0.85, 2.6), (0.75, 0.85, 2.6)], 0.035, 'black', segs=8))
    for sx in (-1, 1):
        b.add(tube([(sx * 0.75, 1.15, 2.6), (sx * 0.9, 1.05, 2.3)], 0.035, 'black', segs=8))
    # bed: floor, sides with rails, wheel humps, tailgate, lights
    b.add(box(-0.92, 0.55, -2.4, 0.92, 0.68, -0.6, P))
    for sx in (-1, 1):
        x0, x1 = (0.86, 0.96) if sx > 0 else (-0.96, -0.86)
        b.add(cbox(x0, 0.55, -2.4, x1, 1.16, -0.6, P, b=0.015))
        b.add(tube([(sx * 0.91, 1.17, -2.35), (sx * 0.91, 1.17, -0.65)], 0.025, 'chrome', segs=6))
        b.add(cbox(sx * 0.62 - 0.22 if sx > 0 else -0.86, 0.68, AX[1] - 0.45, sx * 0.86 if sx > 0 else -0.62 + 0.22, 0.95, AX[1] + 0.45, P, b=0.04))
        rl = Mesh()
        rl.add(cbox(-0.07, -0.16, -0.04, 0.07, 0.16, 0.0, 'black', b=0.01))
        rl.add(box(-0.05, 0.0, -0.045, 0.05, 0.14, -0.04, 'redlens'))
        rl.add(box(-0.05, -0.14, -0.045, 0.05, -0.02, -0.04, 'amberlens'))
        b.add(at(rl, x=sx * 0.88, y=0.95, z=-2.4))
    b.add(cbox(-0.86, 0.6, -2.42, 0.86, 1.1, -2.36, P, b=0.012))
    b.add(cbox(-0.9, 0.5, -2.55, 0.9, 0.62, -2.4, 'chrome', b=0.02))
    b.add(cbox(-0.86, 0.6, -0.65, 0.86, 1.16, -0.56, P, b=0.012))
    # roll bar with spot lights, cargo
    rb = [(-0.85, 1.16, -0.7), (-0.8, 1.9, -0.72), (0.8, 1.9, -0.72), (0.85, 1.16, -0.7)]
    b.add(tube(rb, 0.04, 'black', segs=8))
    for sx in (-1, 1):
        sp = Mesh()
        sp.add(lathe([(0.0, -0.1), (0.08, -0.08), (0.1, 0.0), (0.0, 0.0)], 'z', (0, 0, 0), 'chrome', segs=12))
        sp.add(cylinder((0, 0, 0), 'z', 0.095, 0.01, 'chrome', segs=12, cap_mat='lens'))
        b.add(at(sp, x=sx * 0.5, y=1.98, z=-0.7))
    tire = wheel(R, W, offroad=True)
    b.add(at(tire, x=-0.35, y=0.68 + W / 2, z=-1.95, rz=90))
    b.add(at(jerrycan(), x=0.65, y=0.68, z=-2.15))
    b.add(at(jerrycan('red'), x=0.45, y=0.68, z=-2.15))
    for k in range(4):
        b.add(at(stowage_bag(0.36, 0.16, 0.24, 'canvas'), x=-0.62 + k * 0.4 if k < 2 else 0.62, y=0.68 + (0.0 if k < 3 else 0.16), z=-0.9 - (0.3 if k == 2 else 0)))
    b.add(at(antenna(1.6), x=0.85, y=1.16, z=-2.3))
    # roof
    b.add(cbox(-0.88, 1.7, -0.57, 0.88, 1.76, 0.64, P, b=0.02))
    # --- pedestal mount (yaw) and the heavy MG with a shield (pitch)
    T = Mesh()
    T.add(lathe([(0.2, 0.0), (0.16, 0.05), (0.06, 0.1), (0.06, 0.9), (0.09, 0.95), (0.0, 0.96)], 'y', (0, 0, 0), 'metal', segs=10,
                cap_start=False))
    for k in range(3):
        a = 2 * math.pi * k / 3
        T.add(tube([(0.0, 0.5, 0.0), (0.38 * math.cos(a), 0.0, 0.38 * math.sin(a))], 0.025, 'metal', segs=6))
    gun = mg_heavy(1.45, 'gun', shield=True)
    piv_t = (0.0, 0.68, -1.55)
    piv_g = (0.0, 0.68 + 1.08, -1.55)
    return {
        'id': 'technical', 'scheme': 'civilian', 'zombie_scheme': 'rust',
        'parts': [('hull', b, (0, 0, 0), None),
                  ('turret', T.transformed(move=piv_t), piv_t, 'hull'),
                  ('gun', gun.transformed(move=piv_g), piv_g, 'turret')],
        'wheel_meshes': {'wheel': wheel(R, W, offroad=True)},
        'wheels': wheel_set(0.82, AX, R, W),
        'track': None,
        'seats': [('driver', 'hull', (0.42, 0.13, 0.2), False), ('gunner', 'turret', (0.0, 0.33, -2.2), False),
                  ('passenger', 'hull', (-0.42, 0.13, 0.2), False)],
        'weapons': [('hmg', 'hmg', 'gun', (piv_g[0], piv_g[1] + 0.02, piv_g[2] + 1.45))],
    }


# ---------------------------------------------------------------------------------------------------------------------
# EVAC HELICOPTER (a twin-engine utility helicopter: the ride out at the end of Operation Last Stand)
# ---------------------------------------------------------------------------------------------------------------------
def _heli_section(hw, y0, y1, ch=0.28):
    """A fuselage cross-section: a box with chamfered corners, counter-clockwise in (x, y)."""
    c = min(ch, hw * 0.45, (y1 - y0) * 0.3)
    return [(-hw + c, y0), (hw - c, y0), (hw, y0 + c), (hw, y1 - c), (hw - c, y1), (-hw + c, y1), (-hw, y1 - c), (-hw, y0 + c)]


def build_evac_helicopter():
    P = 'paint'
    b = Mesh()
    # cabin and cockpit: one loft from the tail join to the nose; glazing on the cockpit's upper faces
    cabin = [(-2.0, _heli_section(1.0, 0.75, 2.55)), (1.6, _heli_section(1.1, 0.7, 2.6))]
    b.add(loft(cabin, P, axis='z', caps=False))
    nose = [(1.6, _heli_section(1.1, 0.7, 2.6)), (2.5, _heli_section(1.05, 0.72, 2.5)),
            (3.15, _heli_section(0.9, 0.82, 2.15, 0.3)), (3.55, _heli_section(0.62, 0.95, 1.75, 0.22)),
            (3.8, _heli_section(0.3, 1.12, 1.45, 0.1))]
    glass = [P, P, P, 'glass', 'glass', 'glass', P, P]
    b.add(loft(nose[:3], P, axis='z', caps=False, side_mats=glass))
    b.add(loft(nose[2:], P, axis='z', caps=True, cap_mats=(None, P)))
    # tail boom, swept fin, stabilator
    boom = [(-2.0, _heli_section(0.62, 1.55, 2.5, 0.2)), (-4.5, _heli_section(0.38, 1.9, 2.45, 0.14)),
            (-7.1, _heli_section(0.2, 2.1, 2.4, 0.07))]
    b.add(loft([(-2.0, _heli_section(1.0, 0.75, 2.55))] + [(-2.4, _heli_section(0.75, 1.3, 2.52, 0.24))], P, axis='z', caps=False))
    b.add(loft([(-2.4, _heli_section(0.75, 1.3, 2.52, 0.24))] + boom[1:], P, axis='z', caps=True))
    b.add(prism([(-6.55, 2.35), (-7.25, 2.35), (-7.75, 4.0), (-7.35, 4.05)], 'x', -0.07, 0.07, P))
    b.add(cbox(-1.7, 2.22, -7.05, 1.7, 2.3, -6.55, P, b=0.02))
    b.add(at(cbox(-0.06, -0.3, -0.04, 0.06, 0.0, 0.04, 'metal', b=0.01), y=2.12, z=-6.9))  # tail wheel strut
    b.add(cylinder((-0.07, 1.82, -6.9), 'x', 0.16, 0.14, 'tire', segs=12, cap_mat='rim'))
    # engine housings, intakes and exhausts on the roof, the rotor mast
    for sx in (-1, 1):
        e = Mesh()
        e.add(cbox(-0.32, 0.0, -1.3, 0.32, 0.48, 0.9, P, b=0.08))
        e.add(lathe([(0.2, 0.9), (0.24, 1.0), (0.18, 1.02)], 'z', (0, 0.24, 0), 'dark', segs=12))
        e.add(lathe([(0.17, -1.3), (0.2, -1.6), (0.16, -1.62)], 'z', (0, 0.24, 0), 'exhaust', segs=12))
        e.add(grille(-0.3, 0.3, 0.485, -0.9, 0.4, 6, 'grille'))
        b.add(at(e, x=sx * 0.48, y=2.55))
    b.add(cbox(-0.36, 2.55, -0.4, 0.36, 3.2, 0.8, P, b=0.07))   # gearbox fairing
    b.add(cylinder((0, 3.2, 0.2), 'y', 0.14, 0.38, 'metal', segs=14))
    # landing gear: two main wheels on struts under the cockpit
    for sx in (-1, 1):
        b.add(tube([(sx * 0.95, 0.85, 2.2), (sx * 1.25, 0.35, 2.4)], 0.06, 'metal', segs=8))
        b.add(tube([(sx * 0.95, 0.9, 1.6), (sx * 1.25, 0.35, 2.4)], 0.05, 'metal', segs=8))
        b.add(cylinder((sx * 1.25 - (0.18 if sx > 0 else -0.18) * 0 - 0.09, 0.3, 2.4), 'x', 0.3, 0.18, 'tire', segs=16, cap_mat='rim'))
    # cabin interior (faces looking in): floor, ceiling, walls with the door openings left open, benches; seen from inside
    # the hull's own faces are culled, so the doorways show the world outside
    cab = Mesh()
    cab.face([(-1.0, 0.8, -1.95), (1.0, 0.8, -1.95), (1.0, 0.8, 1.55), (-1.0, 0.8, 1.55)], 'under', outward=(0, 1, 0))
    cab.face([(-1.0, 2.45, -1.95), (1.0, 2.45, -1.95), (1.0, 2.45, 1.55), (-1.0, 2.45, 1.55)], 'dark', outward=(0, -1, 0))
    cab.face([(-1.04, 0.8, -1.95), (1.04, 0.8, -1.95), (1.04, 2.45, -1.95), (-1.04, 2.45, -1.95)], 'dark', outward=(0, 0, 1))
    cab.face([(-1.04, 0.8, 1.55), (1.04, 0.8, 1.55), (1.04, 2.45, 1.55), (-1.04, 2.45, 1.55)], 'dark', outward=(0, 0, -1))
    for sx in (-1, 1):
        xw = sx * 1.04
        for (z0, z1, y0, y1) in ((-1.95, -0.5, 0.8, 2.45), (1.05, 1.55, 0.8, 2.45), (-0.5, 1.05, 2.25, 2.45), (-0.5, 1.05, 0.8, 0.9)):
            cab.face([(xw, y0, z0), (xw, y1, z0), (xw, y1, z1), (xw, y0, z1)], 'dark', outward=(-sx, 0, 0))
    cab.add(cbox(-0.95, 0.8, -1.9, 0.95, 1.22, -1.45, 'canvas', b=0.03))   # rear bench
    cab.add(cbox(-0.95, 1.22, -1.94, 0.95, 1.95, -1.84, 'canvas', b=0.02))  # backrest
    for sx in (-1, 1):
        cab.add(cbox(sx * 0.35 - 0.3, 0.8, 1.15, sx * 0.35 + 0.3, 1.2, 1.5, 'canvas', b=0.02))  # jump seats
    b.add(cab)
    # cabin sides: open sliding doors (dark from outside), the door slid back, windows, a minigun on a pintle
    for sx in (-1, 1):
        xo = sx * 1.1
        x0, x1 = (xo - 0.02, xo + 0.005) if sx > 0 else (xo - 0.005, xo + 0.02)
        door = Mesh()
        door.face([(xo + sx * 0.006, 0.9, -0.5), (xo + sx * 0.006, 2.25, -0.5), (xo + sx * 0.006, 2.25, 1.05), (xo + sx * 0.006, 0.9, 1.05)],
                  'black', outward=(sx, 0, 0))
        b.add(door)
        d0, d1 = (xo + 0.005, xo + 0.06) if sx > 0 else (xo - 0.06, xo - 0.005)
        b.add(cbox(d0, 0.88, -1.95, d1, 2.28, -0.4, P, b=0.012))
        b.add(box(d0 - 0.003 * sx, 1.7, -1.6, d1 + 0.003 * sx, 2.05, -0.9, 'glass'))
        b.add(box(d0, 2.28, -1.95, d1, 2.33, 1.1, 'metal'))   # door rail
        b.add(box(x0, 1.65, 1.25, x1 + 0.004 * sx, 2.15, 1.55, 'glass'))   # gunner's window
        b.add(box(x0, 1.45, 1.85, x1 + 0.004 * sx, 2.3, 2.35, 'glass'))    # cockpit door window
        mg = mg_heavy(1.1, 'gun')
        mg = mg.transformed(rot=rot_matrix('y', 90 * sx))
        b.add(at(mg, x=sx * 1.05, y=1.55, z=0.95))
        b.add(tube([(sx * 0.95, 1.38, 0.95), (sx * 0.95, 0.75, 0.95)], 0.03, 'metal', segs=6))
        # stub wing with an external fuel tank
        b.add(cbox(sx * 1.0 - (0 if sx > 0 else 1.3), 2.35, -0.6, sx * 1.0 + (1.3 if sx > 0 else 0), 2.45, 0.1, P, b=0.02))
        b.add(lathe([(0.0, -1.2), (0.18, -0.95), (0.24, -0.5), (0.24, 0.6), (0.16, 1.0), (0.0, 1.15)], 'z',
                    (sx * 2.0, 2.06, -0.25), P, segs=14))
        b.add(box(sx * 2.0 - 0.03, 2.28, -0.5, sx * 2.0 + 0.03, 2.36, 0.0, 'metal'))
        # navigation lights
        b.add(box(sx * 2.24 - 0.04, 2.38, -0.3, sx * 2.24 + 0.04, 2.44, -0.22, 'redlens' if sx < 0 else 'lens'))
    # nose details: pitot tubes, a sensor ball, wipers, antennas, a searchlight
    for sx in (-1, 1):
        b.add(tube([(sx * 0.35, 1.3, 3.7), (sx * 0.35, 1.3, 4.25)], 0.015, 'metal', segs=5))
    b.add(lathe([(0.0, -0.22), (0.2, -0.1), (0.22, 0.05), (0.15, 0.2), (0.0, 0.22)], 'y', (0, 0.72, 2.9), 'dark', segs=14))
    b.add(box(-0.08, 0.62, 3.08, 0.08, 0.72, 3.12, 'optic'))
    b.add(cylinder((0.5, 0.68, 2.2), 'y', 0.12, -0.0 + 0.04, 'metal', segs=10))
    b.add(lathe([(0.12, 0.0), (0.14, 0.1), (0.0, 0.11)], 'y', (0.5, 0.56, 2.2), 'lens', segs=10, flip=True))
    b.add(at(antenna(0.9), x=0.0, y=0.72, z=-1.2, rx=180))
    b.add(at(antenna(0.7), x=0.3, y=2.5, z=-3.0))
    b.add(bolt_row((-0.9, 2.56, 1.4), (0.9, 2.56, 1.4), 9, (0, 1, 0)))
    for z in (-1.9, -0.45, 1.1):
        for sx in (-1, 1):
            b.add(box(sx * 1.1 - 0.006, 0.78, z, sx * 1.1 + 0.006, 2.5, z + 0.025, 'vent'))
    # --- main rotor: hub, swashplate, four blades (pivot at the top of the mast)
    piv_r = (0.0, 3.62, 0.2)
    R = Mesh()
    R.add(cylinder((0, -0.06, 0), 'y', 0.3, 0.16, 'metal', segs=16))
    R.add(cylinder((0, -0.18, 0), 'y', 0.22, 0.08, 'dark', segs=16))
    R.add(lathe([(0.12, 0.1), (0.08, 0.3), (0.0, 0.32)], 'y', (0, 0, 0), 'metal', segs=10))
    for k in range(4):
        blade = Mesh()
        blade.add(cbox(0.3, -0.03, -0.24, 6.2, 0.03, 0.24, 'black', b=0.012))
        blade.add(box(6.0, -0.031, -0.24, 6.2, 0.031, 0.24, 'amberlens'))  # painted tips
        blade.add(cbox(0.22, -0.05, -0.12, 0.9, 0.05, 0.12, 'metal', b=0.01))
        R.add(blade.transformed(rot=rot_matrix('y', 90 * k)))
    # --- tail rotor (spins about x), on the right of the fin
    piv_t = (0.2, 3.55, -7.45)
    T = Mesh()
    T.add(cylinder((-0.05, 0, 0), 'x', 0.1, 0.14, 'metal', segs=10))
    for k in range(4):
        blade = Mesh()
        blade.add(cbox(0.02, 0.08, -0.08, 0.06, 1.15, 0.08, 'black', b=0.006))
        blade.add(box(0.019, 1.0, -0.08, 0.061, 1.15, 0.08, 'amberlens'))
        T.add(blade.transformed(rot=rot_matrix('x', 90 * k)))
    return {
        'id': 'evac_helicopter', 'scheme': 'heli', 'zombie_scheme': 'zombie_olive',
        'parts': [('hull', b, (0, 0, 0), None),
                  ('rotor', R.transformed(move=piv_r), piv_r, 'hull'),
                  ('tail_rotor', T.transformed(move=piv_t), piv_t, 'hull')],
        'wheel_meshes': {},
        'wheels': [],
        'track': None,
        'seats': [],
        'weapons': [],
    }


def _wing(span0, span1, z_le0, z_te0, z_le1, z_te1, y, t0, t1, mat='paint'):
    """A tapered wing panel along x (x = span0 at the root to span1 at the tip), a thin airfoil in (z, y)."""
    def section(z_le, z_te, t):
        c = z_le - z_te
        return [(z_te, y), (z_te + c * 0.55, y - t * 0.35), (z_le - c * 0.08, y - t * 0.25), (z_le, y + t * 0.1),
                (z_le - c * 0.1, y + t * 0.6), (z_te + c * 0.55, y + t * 0.65)]
    secs = [(span0, section(z_le0, z_te0, t0)), (span1, section(z_le1, z_te1, t1))]
    if span1 < span0:
        secs.reverse()
    return loft(secs, mat, axis='x', caps=True)


def build_bomb(length=1.7, r=0.19):
    """A 500 lb low-drag bomb: nose to +z, four tail fins."""
    m = Mesh()
    m.add(lathe([(0.0, length * 0.5), (r * 0.55, length * 0.42), (r, length * 0.2), (r, -length * 0.22), (r * 0.55, -length * 0.42),
                 (r * 0.4, -length * 0.5), (0.0, -length * 0.5)], 'z', (0, 0, 0), 'bomb', segs=14))
    m.add(cylinder((0, 0, length * 0.05), 'z', r * 1.02, 0.06, 'yellowband', segs=14))
    for k in range(4):
        fin = Mesh()
        fin.add(box(-0.012, r * 0.3, -length * 0.5 - 0.02, 0.012, r * 1.7, -length * 0.28, 'bomb'))
        m.add(fin.transformed(rot=rot_matrix('z', 45 + 90 * k)))
    return m


def build_strike_jet():
    """Close air support: a straight-winged, twin-engined ground-attack jet (nose to +z), and its bomb."""
    P = 'paint'
    b = Mesh()
    sec = _heli_section
    body = [(-7.4, sec(0.22, 1.35, 1.75, 0.08)), (-5.5, sec(0.45, 1.05, 2.0, 0.16)), (-2.5, sec(0.7, 0.8, 2.15, 0.24)),
            (1.0, sec(0.78, 0.7, 2.2, 0.26)), (3.4, sec(0.74, 0.72, 2.18, 0.26))]
    b.add(loft(body, P, axis='z', caps=True))
    nose = [(3.4, sec(0.74, 0.72, 2.18, 0.26)), (5.6, sec(0.6, 0.85, 2.0, 0.22)), (7.0, sec(0.36, 1.05, 1.72, 0.12)),
            (7.6, sec(0.16, 1.22, 1.52, 0.05))]
    b.add(loft(nose, P, axis='z', caps=True))
    # bubble canopy over the cockpit
    can = [(3.3, sec(0.42, 2.12, 2.2, 0.04)), (4.0, sec(0.5, 2.15, 2.72, 0.18)), (5.0, sec(0.46, 2.12, 2.66, 0.18)),
           (5.8, sec(0.26, 2.0, 2.28, 0.08))]
    b.add(loft(can, 'glass', axis='z', caps=True, cap_mats=('dark', 'glass')))
    # the rotary cannon poking out of the nose
    b.add(cylinder((0, 1.18, 7.55), 'z', 0.11, 0.85, 'gun', segs=10, cap_mat='dark'))
    for k in range(5):
        a = k * 2 * math.pi / 5
        b.add(cylinder((math.cos(a) * 0.05, 1.18 + math.sin(a) * 0.05, 8.35), 'z', 0.025, 0.2, 'dark', segs=6))
    # straight wings, low on the fuselage, with drooped tips
    for sx in (-1, 1):
        w = _wing(0.65, 7.6, 1.6, -0.9, 1.05, -0.45, 0.95, 0.34, 0.2)
        if sx < 0:
            w = w.mirrored_x()
        b.add(w)
        tip = Mesh()
        tip.add(cbox(7.55, 0.82, -0.5, 8.1, 0.95, 1.1, P, b=0.03))
        b.add(tip if sx > 0 else tip.mirrored_x())
        # hardpoints with bombs, and the landing-gear pods
        for px, kind in ((2.4, 'bomb'), (4.2, 'bomb'), (5.8, 'pod')):
            pylon = Mesh()
            pylon.add(cbox(px - 0.06, 0.55, -0.35, px + 0.06, 0.85, 0.75, 'dark', b=0.02))
            if kind == 'bomb':
                pylon.add(at(build_bomb(1.5, 0.17), x=px, y=0.35, z=0.25))
            else:
                pylon.add(lathe([(0.0, 1.0), (0.12, 0.85), (0.14, -0.6), (0.08, -0.8), (0.0, -0.85)], 'z', (px, 0.38, 0.2), 'metal', segs=10))
            b.add(pylon if sx > 0 else pylon.mirrored_x())
        gear = Mesh()
        gear.add(lathe([(0.0, 1.4), (0.3, 1.0), (0.34, -0.8), (0.18, -1.3), (0.0, -1.35)], 'z', (1.25, 0.72, 0.6), P, segs=12))
        b.add(gear if sx > 0 else gear.mirrored_x())
        # engines high on the rear fuselage, on stub pylons
        e = Mesh()
        e.add(lathe([(0.42, 0.0), (0.58, -0.25), (0.62, -1.2), (0.58, -2.3), (0.44, -2.75), (0.36, -2.95)], 'z', (0, 0, 0), P, segs=18))
        e.add(lathe([(0.0, -0.08), (0.36, -0.05), (0.43, 0.0)], 'z', (0, 0, 0), 'dark', segs=18))
        e.add(lathe([(0.36, -2.95), (0.3, -2.97), (0.0, -2.9)], 'z', (0, 0, 0), 'exhaust', segs=18))
        e.add(cbox(-0.08, -0.62, -2.0, 0.08, -0.35, -0.6, P, b=0.02))
        b.add(at(e, x=sx * 1.12, y=2.62, z=-1.9))
    # twin tails on a straight tailplane
    for sx in (-1, 1):
        t = _wing(0.2, 2.7, -5.85, -7.3, -6.15, -7.25, 1.55, 0.2, 0.14)
        b.add(t if sx > 0 else t.mirrored_x())
        fin = prism([(-6.0, 1.45), (-7.45, 1.45), (-7.55, 3.55), (-6.75, 3.6), (-6.3, 2.6)], 'x', sx * 2.7 - 0.06, sx * 2.7 + 0.06, P)
        b.add(fin)
        b.add(box(sx * 2.7 - 0.065, 3.3, -7.5, sx * 2.7 + 0.065, 3.5, -6.85, 'redlens' if sx < 0 else 'lens'))
    # markings: a dark anti-glare panel ahead of the canopy and a refuelling slot
    b.add(box(-0.32, 2.17, 5.75, 0.32, 2.19, 6.9, 'dark'))
    return {
        'id': 'strike_jet', 'scheme': 'jet', 'zombie_scheme': 'zombie_olive',
        'parts': [('hull', b, (0, 0, 0), None), ('bomb', build_bomb(), (0, 0, 0), None)],
        'wheel_meshes': {},
        'wheels': [],
        'track': None,
        'seats': [],
        'weapons': [],
    }
