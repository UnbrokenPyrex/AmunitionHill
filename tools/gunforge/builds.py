"""
The custom guns themselves: one builder per TaCZ base gun (the skeleton its animations belong to), and a design for each
custom gun on it. Everything is laid out in the base gun's own space, around what its animations hold and move: the grip
and the handguard where the hands are, the magazine in the magazine bones, the bolt and its handle in the bolt bones.

build(gid, base, theme, skeleton) -> (Bedrock geometry dict, texture)
"""
import math

import numpy as np

import geo as G
import parts as P
import smith as S

ELEMENT_GLOW = {
    'blaze': ['#d83a00', '#ff9a1a', '#fff3a0'],
    'cryo': ['#3a9ae0', '#9ae4ff', '#f4feff'],
    'storm': ['#e0b000', '#fff060', '#ffffff'],
    'soul': ['#109a9a', '#40f0e0', '#d0fff8'],
    'ender': ['#6a20c0', '#c070ff', '#f4d8ff'],
    'gold': ['#e09000', '#ffd040', '#fff8c0'],
    'void': ['#300060', '#a040ff', '#ffffff'],
    'plasma': ['#0060ff', '#40c0ff', '#e0f8ff'],
    'red': ['#a00010', '#ff3040', '#ffd0d0'],
}


def setup(m, B, body='ta_gun'):
    """Common bones: the static body, and the functional ones TaCZ shows and hides by name."""
    m.bone(body, m.main)
    m.at(body)
    return body


def fn_bone(m, name, parent=None):
    """A bone TaCZ treats specially by name (sight, sight_folded, mount, stock_default, muzzle_default...)."""
    return m.bone(name, parent or m.main)


def aim(m, y, z=None, x=0.0):
    """Puts the aiming camera on our line of sight."""
    b = m.by.get('iron_view')
    if b:
        p = list(b['pivot'])
        m.move('iron_view', [x, y, p[2] if z is None else z])


def mag_levels(m, fn, tapes=('tape', 'fde', 'red')):
    """Builds the standard magazine and its three extended versions: fn(bone, level)."""
    fn('mag_standard', 0)
    for i in (1, 2, 3):
        b = f'mag_extended_{i}'
        if m.has(b):
            fn(b, i)


# ================================================================================================ AK pattern (rpk)
def build_ak(m, B, d):
    """Stamped-receiver light machine gun on the RPK's skeleton."""
    by = 8.556                      # bore axis
    body = setup(m, B)
    wood = d.get('wood', 'wood')
    groove = 'wood_d' if wood.startswith('wood') else 'steel_d'
    # --- receiver, trunnion, dust cover
    m.bar(-2.2, 9.9, 6.9, 9.05, 1.5, 'steel', c=0, cb=0.16)
    m.bar(-2.7, -0.1, 7.4, 9.6, 1.58, 'steel', ct=0.2)                                  # front trunnion
    m.bar(0.15, 9.75, 9.0, 10.42, 1.5, 'steel', ct=0.46)                                # dust cover
    for z in (2.6, 4.6, 6.6, 8.6):
        m.bar(z, z + 0.3, 9.0, 10.47, 1.56, 'steel', ct=0.48)                           # its pressed ribs
    m.bar(9.4, 9.95, 6.9, 10.2, 1.56, 'steel_d', ct=0.4)                                # rear trunnion
    for s in (-1, 1):
        m.box(s * 0.75, 7.55, 0.25, s * 0.775, 8.35, 2.7, 'steel_d')                    # magazine dimple
    for z, y in ((-1.5, 7.7), (-1.5, 8.7), (4.3, 7.45), (5.9, 7.45), (8.9, 7.6), (8.9, 8.6)):
        m.pin(z, y, 0.15, half=0.75, mat='steel_l')
    P.ejection_port(m, -1.3, 2.3, 9.0, 9.9, -0.75)
    # --- barrel, gas system
    m.tube(-26.6, -2.2, by, d.get('barrel_r', 0.4), 'steel_d')
    m.tube(-4.3, -2.6, by, 0.56, 'steel')                                               # chamber end
    m.tube(-16.4, -4.7, 9.95, 0.3, 'steel')                                             # gas tube
    m.plate(-17.4, -15.9, 8.15, 10.35, 0.86, 'steel', fh=(0.7, 0.9), rl=(0.2, 0.2))     # gas block
    m.pin(-16.6, 8.9, 0.13, half=0.43)
    # --- handguards
    m.bar(-9.5, -2.7, 6.95, 9.0, 1.62, wood, cb=0.5)
    m.bar(-8.7, -3.6, 7.25, 8.5, 1.9, wood, c=0.32)                                     # palm swell
    for s in (-1, 1):
        m.box(s * 0.95, 7.95, -8.2, s * 0.975, 8.15, -4.1, groove)   # finger groove
    m.bar(-9.4, -4.8, 9.25, 10.5, 1.3, wood, ct=0.42)                                   # upper handguard
    m.slots(-8.8, -5.4, 10.0, 0.65, 3, h=0.24, gap=0.5)
    m.bar(-9.95, -9.5, 7.5, 10.5, 1.42, 'steel', c=0.25)                                # handguard cap
    m.bar(-4.8, -2.7, 9.0, 10.15, 1.36, 'steel', ct=0.3)                                # rear sight block
    # --- sights
    sf = m.bone('ta_sight_front', body)
    sr = m.bone('ta_sight_rear', body)
    sy = 10.78
    m.bar(-26.4, -25.0, 8.05, 9.2, 0.98, 'steel', sf, c=0.22)
    P.post_sight(m, -25.7, 9.2, sy, sf, 'ak')
    P.notch_sight(m, -4.6, 10.15, sy, sr, 'leaf')
    aim(m, sy)
    # --- bipod and cleaning rod
    P.bipod(m, -23.6, by - 0.35, body, ln=10.5, spread=0.46)
    # --- furniture and controls
    P.pistol_grip(m, body, 6.7, 6.95, h=4.9, depth=2.3, w=1.3, tilt=16, mat=wood, style='ak')
    P.trigger(m, 3.05, 6.9, guard=3.45, drop=1.6, bone=body, w=0.7)
    m.beam(3.15, 6.9, 3.5, 5.55, 0.18, 0.5, 'steel_d', 'release')                       # magazine catch
    m.box(-0.2, 5.45, 3.3, 0.2, 5.75, 3.75, 'steel_d', bone='release')
    saf = 'safety2'
    m.drum(-0.92, -0.74, 8.35, 6.05, 0.3, 'steel_d', saf)
    m.beam(6.1, 8.35, 2.2, 7.95, 0.5, 0.12, 'steel_d', saf, x=-0.83)
    m.box(-1.2, 7.75, 2.0, -0.78, 8.05, 2.5, 'steel_d', bone=saf)
    # --- bolt carrier and charging handle (right side)
    m.box(-0.8, 9.08, -1.1, -0.15, 9.82, 2.1, 'bare', bone='bolt')
    m.drum(-1.95, -0.7, 9.4, 1.4, 0.24, 'bare', 'bolt')
    m.drum(-2.0, -1.6, 9.4, 1.4, 0.3, 'bare_d', 'bolt')
    # --- stock
    st = fn_bone(m, 'stock_default')
    P.stock_ak(m, 9.95, 9.05, st, wood, ln=11.4, club=True)
    P.sling_loop(m, 17.5, 3.55, 0.0, st)
    P.sling_loop(m, -16.6, 8.1, 0.5, body)
    # --- muzzle
    mz = fn_bone(m, 'muzzle_default')
    end = P.muzzle(m, d.get('muzzle', 'slant'), -26.6, by, 0.4, mz)
    m.move('muzzle_pos', [0, by, -26.6])
    m.move('muzzle_flash', [0, by, end - 1.2])
    # --- scope mount (only shown with a scope fitted): side bracket on the left, rail over the dust cover
    mt = 'mount'
    m.plate(0.6, 7.2, 7.6, 9.1, 0.24, 'steel_d', mt, x=0.87, fl=0.3, rl=0.3)
    m.box(0.75, 9.1, 1.2, 1.05, 10.75, 6.6, 'steel_d', bone=mt)
    m.box(-0.55, 10.6, 0.4, 1.05, 10.88, 7.4, 'steel_d', bone=mt)
    m.rail(-0.9, 7.3, 11.325, 'steel_d', mt)
    m.pin(2.0, 8.3, 0.2, half=0.0, mat='steel_l', bone=mt)
    # --- magazine: a 75-round drum
    def mag(bone, lv):
        r = 3.25 + 0.2 * lv
        P.mag_drum(m, bone, 0.05, 2.95, 8.5, r=r, half=1.2, mat='steel', zc=0.55, yc=2.75 - 0.2 * lv,
                   band=(None, 'tape', 'fde', 'red')[lv])
    mag_levels(m, mag)
    P.rounds(m, B)
    if d.get('storm'):          # a capacitor bank on the barrel and a charge line along the receiver
        g = m.glow_bone(body)
        for z in np.arange(-22.6, -17.6, 1.5):
            m.tube(z, z + 1.0, by, 0.62, 'copper', body)
            m.tube(z - 0.16, z, by, 0.74, 'steel', body)
            for s in (-1, 1):
                m.box(s * 0.62, by - 0.1, z + 0.1, s * 0.645, by + 0.1, z + 0.9, 'glow', bone=g)
        for s in (-1, 1):
            m.box(s * 0.75, 8.6, 3.2, s * 0.775, 8.8, 8.6, 'glow', bone=g)
            m.box(s * 0.81, 7.7, -8.0, s * 0.835, 7.85, -4.2, 'glow_d', bone=g)


# ================================================================================================ AR pattern (hk416d, m16a4)
AR_BASES = {
    # dz: how far the base's receiver sits behind the HK416's; names of its moving parts
    'hk416d': dict(dz=0.0, by=9.625, rail_y=11.373, charge='charge_handle', bolt='416d_bolt', safety='Safety', catch='MagazineCatch',
                   hold='release', dust='dust_cover', sy=12.662),
    'm16a4': dict(dz=1.9, by=9.562, rail_y=11.062, charge='pull2', bolt='bolt', safety=None, catch='mag_release', hold='bolt_release',
                  dust=None, sy=12.65),
}


def build_ar(m, B, d):
    """Direct-impingement style carbine or rifle on an AR skeleton."""
    A = AR_BASES[B.name]
    dz, by, ry = A['dz'], A['by'], A['rail_y']
    body = setup(m, B)
    fur = d.get('fur', 'poly')                  # furniture colour
    rec = d.get('rec', 'steel')
    Z = lambda v: v + dz                        # noqa: E731
    mz = d.get('muzzle_z', -11.4)               # where the barrel ends (not shifted)
    hg0 = d.get('hg_z0', -10.9)                 # front of the handguard (not shifted)
    hg1 = Z(-0.1)
    # --- upper receiver
    m.bar(Z(-0.1), Z(9.4), by - 1.1, ry - 0.42, 1.6, rec, ct=0.42)
    m.rail(Z(-0.1), Z(8.7), ry, 'steel_d')
    P.ejection_port(m, Z(0.7), Z(4.2), by - 0.55, by + 0.5, -0.8)
    m.plate(Z(4.5), Z(5.5), by - 0.2, by + 0.8, 0.4, rec, x=-0.95, fl=(0.6, 0.5), rh=(0.3, 0.3))     # brass deflector
    m.drum(-1.5, -0.8, by + 0.55, Z(6.5), 0.24, 'steel_d')                                       # forward assist
    m.drum(-1.62, -1.5, by + 0.55, Z(6.5), 0.3, 'steel_d')
    # --- lower receiver
    m.bar(Z(-0.1), Z(9.6), 6.95, by - 1.0, 1.5, rec, cb=0.12)
    m.post(5.65, 7.1, Z(0.15), Z(4.05), 1.56, rec, c=0.18)                                       # magazine well
    m.plate(Z(8.5), Z(9.75), by - 1.3, by + 0.85, 1.5, rec, rh=(0.5, 0.5))                       # buffer tower
    for z in (0.35, 8.15):
        m.pin(Z(z), 8.25, 0.2, half=0.75, mat='steel_l')
    m.pin(Z(5.5), 7.45, 0.12, half=0.75, mat='steel_l')
    m.pin(Z(6.6), 7.55, 0.12, half=0.75, mat='steel_l')
    P.trigger(m, Z(4.15), 6.95, guard=2.35, drop=1.25, bone=body, w=0.6, style='square' if d.get('guard') == 'square' else 'round')
    P.pistol_grip(m, body, Z(6.55), 6.95, h=4.95, depth=2.4, w=1.34, tilt=20, mat=fur, style=d.get('grip', 'ergo'))
    # --- controls
    saf = A['safety'] or body
    for s in (-1, 1):
        m.drum(s * 0.75, s * 0.95, 7.9, Z(6.6), 0.26, 'steel_d', saf)
    m.box(0.78, 7.8, Z(5.7), 0.93, 8.0, Z(6.6), 'steel_d', bone=saf)
    m.box(0.75, 7.83, Z(5.55), 0.78, 7.97, Z(5.75), 'red')
    m.box(-0.92, 7.5, Z(3.6), -0.75, 8.0, Z(4.1), 'steel_d', bone=A['catch'])                    # magazine button
    m.box(0.75, 7.5, Z(2.6), 0.9, 7.9, Z(4.3), 'steel_d', bone=A['catch'])
    m.plate(Z(3.9), Z(4.45), 8.1, 9.35, 0.2, 'steel_d', A['hold'], x=0.87, fh=0.15)              # bolt catch
    if A['dust']:
        m.box(-0.92, by - 1.55, Z(0.7), -0.82, by - 0.6, Z(4.15), 'steel_d', bone=A['dust'])     # dust cover, open
    # --- charging handle and bolt carrier
    ch = A['charge']
    m.box(-1.3, ry - 0.76, Z(8.35), 1.3, ry - 0.4, Z(8.95), 'steel_d', bone=ch)
    m.box(-0.32, ry - 0.72, Z(7.0), 0.32, ry - 0.42, Z(8.4), 'steel_d', bone=ch)
    m.box(0.95, ry - 0.8, Z(8.2), 1.4, ry - 0.36, Z(8.6), 'steel', bone=ch)                      # latch
    m.box(-0.85, by - 0.42, Z(0.9), -0.25, by + 0.38, Z(4.0), 'bare_d', bone=A['bolt'])
    for z in (1.5, 2.2, 2.9):
        m.box(-0.87, by - 0.3, Z(z), -0.85, by + 0.26, Z(z + 0.3), 'bare', bone=A['bolt'])
    # --- barrel and gas system
    br = d.get('barrel_r', 0.36)
    m.tube(mz, hg1, by, br, 'steel_d')
    m.tube(hg1 - 0.9, hg1, by, 0.72, 'steel')                                                    # barrel nut
    gz = d.get('gas_z', -9.2)
    m.bar(gz - 0.6, gz + 0.6, by - 0.6, by + 1.15, 0.9, 'steel', c=0.22)
    m.tube(gz, hg1, by + 0.95, 0.16, 'steel')
    # --- handguard
    hg = d.get('hg', 'mlok')
    top = ry - 0.42
    if hg == 'mlok':
        m.bar(hg0, hg1, by - 1.32, top, 2.0, fur, c=0.62)
        m.rail(hg0, hg1, ry, 'steel_d')
        n = max(2, int((hg1 - hg0) / 2.6))
        m.slots(hg0 + 0.8, hg1 - 0.8, by + 0.05, 1.0, n, h=0.34, gap=0.55)
        for s in (-1, 1):
            for i in range(n):
                ln = ((hg1 - hg0 - 1.6) - 0.55 * (n - 1)) / n
                za = hg0 + 0.8 + i * (ln + 0.55)
                m.cbox(s * 0.78, by - 1.02, za + ln / 2, 0.06, 0.3, ln, 'bore', rot=[0, 0, s * 45])   # slots on the lower chamfer
        m.rail(hg0 + 0.6, hg0 + 3.4, by - 1.32 - 0.02, 'steel_d', flip=True)
        m.bar(hg1 - 0.5, hg1, by - 1.36, top + 0.02, 2.06, 'steel_d', c=0.62)                    # the clamp ring
        for z in (hg1 - 0.25,):
            m.pin(z, by - 1.0, 0.14, half=0.8, mat='steel_l')
    elif hg == 'quad':
        m.bar(hg0, hg1, by - 1.25, top, 1.9, fur, c=0.4)
        m.rail(hg0, hg1, ry, 'steel_d')
        m.rail(hg0 + 0.4, hg1 - 0.6, by - 1.25 - 0.4, 'steel_d', flip=True)
        for s in (-1, 1):
            m.side_rail(hg0 + 0.4, hg1 - 0.6, by + 0.05, s * 0.95, s)
        m.slots(hg0 + 1.0, hg1 - 1.0, by + 0.85, 0.95, 4, h=0.22, gap=0.6)
        m.slots(hg0 + 1.0, hg1 - 1.0, by - 0.8, 0.95, 4, h=0.22, gap=0.6)
    elif hg == 'round':         # ribbed two-piece polymer handguard between a delta ring and a cap
        m.oct('z', hg0 + 0.5, hg1 - 1.0, 0, by + 0.1, 1.28, fur, ru=1.18)
        nrib = int((hg1 - hg0 - 2.6) / 0.9)
        for i in range(nrib):
            z = hg0 + 1.1 + i * 0.9
            m.oct('z', z, z + 0.4, 0, by + 0.1, 1.34, fur, ru=1.24)
        for s in (-1, 1):
            m.box(s * 1.18, by, hg0 + 0.6, s * 1.21, by + 0.2, hg1 - 1.1, 'bore')                # the seam
        m.tube(hg1 - 1.0, hg1 - 0.1, by + 0.05, 1.12, 'steel')                                    # delta ring
        m.tube(hg1 - 1.25, hg1 - 1.0, by + 0.05, 1.3, 'steel')
        m.plate(hg0, hg0 + 0.5, by - 1.2, by + 1.35, 2.3, 'steel', fl=(0.2, 0.5), fh=(0.2, 0.5))  # triangular cap
    elif hg == 'race':          # long skeleton handguard with open windows
        m.bar(hg0, hg1, by - 1.2, top, 1.86, fur, c=0.55)
        m.rail(hg0, hg1, ry, 'steel_d')
        n = int((hg1 - hg0 - 1.2) / 2.3)
        for i in range(n):
            za = hg0 + 0.9 + i * 2.3
            for s in (-1, 1):
                m.plate(za, za + 1.7, by - 0.55, by + 0.7, 0.03, 'bore', x=s * 0.935, fl=(0.5, 0.5), rh=(0.5, 0.5))
        m.bar(hg0 - 0.05, hg0 + 0.35, by - 1.24, top + 0.02, 1.92, 'steel_d', c=0.55)
        m.bar(hg1 - 0.45, hg1, by - 1.24, top + 0.02, 1.92, 'steel_d', c=0.55)
    m.move('grip_pos', [0, by - 1.62, min(-3.0, hg0 + 5.8)])
    # --- sights
    sy = A['sy']
    sights = d.get('sights', 'flip')
    sight = fn_bone(m, 'sight', body)
    if sights == 'flip':
        fz = hg0 + 0.9
        P.post_sight(m, fz, ry, sy, sight, 'flip', glow=d.get('dot'))
        P.notch_sight(m, Z(6.6), ry, sy, sight, 'flip')
        fold = fn_bone(m, 'sight_folded', body)
        P.folded(m, fz, ry, fold, toward=1)
        P.folded(m, Z(7.9), ry, fold, toward=-1)
    else:                       # fixed front sight tower on the barrel, flip rear
        fz = d.get('fsb_z', hg0 - 1.6)
        fs = m.bone('ta_sight_front', body)
        m.bar(fz - 0.55, fz - 0.15, by - 0.55, by + 0.55, 0.86, 'steel', fs, c=0.2)
        m.bar(fz + 0.6, fz + 1.0, by - 0.55, by + 0.55, 0.86, 'steel', fs, c=0.2)
        P.post_sight(m, fz, by + 0.4, sy, fs, 'a2')
        m.box(-0.12, by - 1.2, fz - 0.6, 0.12, by - 0.5, fz - 0.3, 'steel', bone=fs)             # bayonet lug
        P.notch_sight(m, Z(6.6), ry, sy, sight, 'flip')
        fold = fn_bone(m, 'sight_folded', body)
        P.folded(m, Z(7.9), ry, fold, toward=-1)
    aim(m, sy)
    m.move('scope_pos', [0, ry, Z(5.0)])
    # --- stock
    st = fn_bone(m, 'stock_default')
    stock = d.get('stock', 'm4')
    ty = by - 0.25
    if stock == 'fixed':
        P.stock_fixed(m, Z(9.75), ty + 0.1, st, fur, ln=11.6, drop=5.3, top=1.0)
    elif stock == 'precision':
        P.stock_precision(m, Z(9.75), ty + 0.35, st, fur, ln=11.4, drop=4.8)
    else:
        P.stock_tube(m, Z(9.75), ty, body, ln=7.2)
        if stock == 'skeleton':
            P.stock_skeleton(m, Z(11.2), ty + 0.9, st, 'steel', ln=7.6, drop=4.6)
            m.bar(Z(10.6), Z(12.0), ty - 0.8, ty + 0.8, 1.4, 'steel_d', st, c=0.3)
        else:
            P.stock_m4(m, Z(11.0), ty, st, fur, ln=7.4)
    m.box(0.75, 8.6, Z(9.1), 0.95, 9.2, Z(9.5), 'steel_d')                                       # sling plate
    # --- muzzle
    mzb = fn_bone(m, 'muzzle_default')
    end = P.muzzle(m, d.get('muzzle', 'birdcage'), mz, by, br + 0.02, mzb)
    m.move('muzzle_pos', [0, by, mz])
    m.move('muzzle_flash', [0, by, end - 1.0])
    # --- magazine
    mm = d.get('mag_mat', 'poly')

    def mag(bone, lv):
        P.mag_curved(m, bone, Z(0.55), Z(3.35), by - 0.3, 7.6 + 1.1 * lv, w=1.0, mat=mm, curve=13 + 3 * lv, segs=3 + (lv > 1),
                     floor='poly_l' if mm == 'poly' else 'steel_d')
        if lv:
            m.box(-0.54, by - 5.2, Z(0.3), 0.54, by - 4.6, Z(3.2), ('tape', 'fde', 'red')[lv - 1], bone=bone)
    mag_levels(m, mag)
    P.rounds(m, B)
    # --- the gun's own touches
    if d.get('cells'):          # glowing capacitor cells in the handguard windows
        g = m.glow_bone(body)
        n = int((hg1 - hg0 - 1.2) / 2.3)
        for i in range(n):
            za = hg0 + 1.15 + i * 2.3
            for s in (-1, 1):
                m.box(s * 0.94, by - 0.2, za, s * 0.965, by + 0.35, za + 1.2, 'glow', bone=g)
        m.box(-0.2, ry - 0.2, Z(0.4), 0.2, ry - 0.16, Z(0.5), 'glow', bone=g)
        for s in (-1, 1):
            m.box(s * 0.8, 8.9, Z(1.0), s * 0.825, 9.05, Z(7.6), 'glow', bone=g)



# ================================================================================================ SCAR pattern (scar_h)
def build_scar(m, B, d):
    """Battle rifle with a one-piece railed upper, polymer lower and side-folding stock."""
    by, ry = 9.375, 11.412
    body = setup(m, B)
    fur = d.get('fur', 'fde')
    up = d.get('upper', fur)
    mz = d.get('muzzle_z', -14.75)
    # --- upper: one long extrusion
    m.bar(-7.8, 10.8, 8.75, ry - 0.42, 1.62, up, ct=0.36)
    m.rail(-7.8, 10.8, ry, 'steel_d')
    m.bar(-7.8, 0.0, 8.35, 8.8, 1.3, up, cb=0.2)                                             # under the barrel
    m.rail(-7.4, -0.6, 8.32, 'steel_d', flip=True)
    for s in (-1, 1):
        m.side_rail(-7.5, -3.0, 9.45, s * 0.81, s)
    m.slots(-2.4, 0.2, 9.5, 0.81, 2, h=0.4, gap=0.5)
    P.ejection_port(m, 1.6, 5.0, 8.95, 9.85, -0.81)
    m.plate(5.3, 6.3, 9.0, 9.9, 0.3, up, x=-0.95, fl=(0.5, 0.45))                            # case deflector
    for s in (-1, 1):
        m.box(s * 0.81, 10.25, -6.6, s * 0.84, 10.55, 5.6, 'bore')                           # charging handle slot
    for z, y in ((-7.2, 10.5), (-1.0, 8.6), (10.2, 10.4), (10.2, 9.0)):
        m.pin(z, y, 0.15, half=0.81, mat='steel_l')
    # --- lower
    m.bar(0.1, 10.8, 6.95, 8.8, 1.5, 'poly' if fur != 'poly' else 'poly_l', cb=0.14)
    m.post(5.55, 7.1, 0.75, 5.15, 1.6, 'poly' if fur != 'poly' else 'poly_l', c=0.2)
    P.trigger(m, 5.3, 6.95, guard=2.45, drop=1.3, bone=body, w=0.6)
    P.pistol_grip(m, body, 7.7, 6.95, h=4.6, depth=2.4, w=1.3, tilt=19, mat='poly', style=d.get('grip', 'a2'))
    for s in (-1, 1):
        m.drum(s * 0.75, s * 1.0, 8.05, 7.85, 0.26, 'steel_d', 'switch')
    m.box(0.8, 7.95, 7.0, 0.98, 8.15, 7.85, 'steel_d', bone='switch')
    m.box(-0.92, 7.35, 4.75, -0.75, 8.05, 5.35, 'steel_d', bone='magrelease')
    m.box(0.75, 7.45, 3.4, 0.9, 7.95, 5.35, 'steel_d', bone='magrelease')
    m.plate(5.0, 5.5, 8.3, 9.65, 0.2, 'steel_d', 'holdrelease', x=0.72, fh=0.15)
    # --- bolt carrier and its charging handle (left side)
    bb = 'bolt'
    m.box(-0.86, 9.0, 1.7, -0.3, 9.8, 4.9, 'bare_d', bone=bb)
    m.box(0.3, 10.28, -1.4, 0.9, 10.52, -0.5, 'steel_d', bone=bb)
    m.drum(0.85, 1.65, 10.4, -0.95, 0.22, 'steel_d', bb)
    m.drum(1.4, 1.72, 10.4, -0.95, 0.3, 'steel', bb)
    # --- barrel and gas block
    br = d.get('barrel_r', 0.4)
    m.tube(mz, -7.8, by, br, 'steel_d')
    m.plate(-10.0, -7.8, 8.8, 10.75, 0.95, 'steel', fh=(0.9, 0.7), fl=(0.3, 0.3))
    m.tube(-9.4, -7.8, 10.3, 0.26, 'steel_d')
    m.drum(-0.62, 0.62, 10.3, -9.6, 0.2, 'steel_l')                                          # gas regulator
    # --- sights: folding, on the rail and the gas block
    sy = 12.863
    sight = fn_bone(m, 'sight', body)
    P.post_sight(m, -8.6, 10.75, sy, sight, 'flip', glow=d.get('dot'))
    P.notch_sight(m, 9.8, ry, sy, sight, 'flip')
    fold = fn_bone(m, 'sight_folded', body)
    P.folded(m, -8.6, 10.75, fold, toward=1)
    P.folded(m, 10.0, ry, fold, toward=-1)
    aim(m, sy)
    m.move('scope_pos', [0, ry, 6.5])
    # --- stock
    st = fn_bone(m, 'stock_default')
    P.stock_folding(m, 10.8, ry - 0.45, st, 'poly' if fur == 'poly' else fur, ln=10.2, drop=6.2)
    # --- muzzle
    mzb = fn_bone(m, 'muzzle_default')
    end = P.muzzle(m, d.get('muzzle', 'brake'), mz, by, br, mzb)
    m.move('muzzle_pos', [0, by, mz])
    m.move('muzzle_flash', [0, by, end - 1.0])
    # --- magazine: straight 20-round box
    def mag(bone, lv):
        P.mag_box(m, bone, 1.25, 4.75, 9.0, 2.5 - 1.0 * lv, w=1.18, mat=d.get('mag_mat', 'steel'), lean=4, ribs=2 + (lv > 0),
                  name=f'ta_mag_{bone}')
        if lv:
            m.box(-0.63, 3.2, 1.3, 0.63, 3.8, 4.7, ('tape', 'fde', 'red')[lv - 1], bone=bone)
    mag_levels(m, mag)
    P.rounds(m, B)
    # --- the gun's own touches
    g = m.glow_bone(body)
    if d.get('jacket'):         # a finned cooling jacket on the barrel, fed from a canister under it
        z1 = -10.0
        m.tube(mz + 0.4, z1, by, br + 0.22, 'steel', body)
        z = mz + 0.7
        while z < z1 - 0.4:
            m.tube(z, z + 0.2, by, br + 0.5, 'steel_l', body)
            z += 0.55
        m.tube(-7.0, -1.2, 7.55, 0.62, 'accent_l', body)                                     # coolant canister
        m.tube(-7.3, -7.0, 7.55, 0.45, 'steel_d', body)
        m.tube(-1.2, -0.9, 7.55, 0.5, 'steel_d', body)
        m.box(-0.2, 7.35, -6.0, 0.2, 7.75, -2.2, 'glow', bone=g, rot=None)
        for s in (-1, 1):
            m.box(s * 0.625, 7.4, -6.0, s * 0.65, 7.7, -2.2, 'glow', bone=g)
        m.beam(-7.2, 7.6, -10.2, 9.0, 0.16, 0.16, 'steel_l', body, x=0.5)                    # feed line to the jacket
        m.move('grip_pos', [0, 6.9, -4.0])
    if d.get('railgun'):        # two accelerator rails ahead of the gas block, lit between
        z0 = mz - 0.2
        for s in (-1, 1):
            m.box(-0.5, by + s * 0.62 - 0.16, z0, 0.5, by + s * 0.62 + 0.16, -10.0, 'accent_d', bone=body)
        for z in np.arange(z0 + 0.9, -10.2, 1.5):
            m.bar(z, z + 0.3, by - 0.95, by + 0.95, 1.2, 'steel_d', body, c=0.2)
            for s in (-1, 1):
                m.box(s * 0.6, by - 0.3, z + 0.05, s * 0.625, by + 0.3, z + 0.25, 'glow', bone=g)
        for s in (-1, 1):
            m.box(s * 0.81, 9.3, 6.6, s * 0.835, 9.6, 9.6, 'glow', bone=g)
            m.box(s * 0.52, by - 0.12, z0 + 0.2, s * 0.545, by + 0.12, -10.0, 'glow_d', bone=g)


# ================================================================================================ bullpup (qbz_95)
def build_bullpup(m, B, d):
    """Bullpup carbine: the action and magazine behind the grip, an optic bridge over the charging handle."""
    by = 9.594
    body = setup(m, B)
    fur = d.get('fur', 'accent')
    mz = d.get('muzzle_z', -14.25)
    # --- the shell: one polymer body from the handguard to the butt
    m.bar(-8.4, 8.4, 8.0, 10.9, 1.9, fur, c=0.45)
    m.bar(-8.4, -0.4, 8.4, 10.6, 2.4, fur, c=0.5)                                            # the fat forend
    for i in range(6):
        z = -7.6 + i * 1.15
        m.bar(z, z + 0.4, 8.35, 10.65, 2.48, fur, c=0.52)                                    # forend ribs
    m.bar(7.6, 18.8, 6.4, 10.6, 2.1, fur, cb=0.4, ct=0.2)                                    # rear body (magazine housing)
    m.bar(7.6, 18.8, 10.3, 11.85, 1.9, fur, ct=0.5)                                          # cheek rest
    m.plate(18.8, 19.5, 6.35, 11.85, 2.2, 'rubber', rh=0.3, rl=0.3)                          # butt pad
    P.ejection_port(m, 9.0, 12.4, 9.3, 10.2, -1.05)
    m.box(-1.08, 9.2, 12.5, -1.05, 10.3, 13.2, fur)                                          # deflector lip
    for s in (-1, 1):
        m.box(s * 1.05, 7.2, 14.2, s * 1.075, 9.6, 17.6, 'grip')                             # cheek/butt panel
        m.pin(1.4, 8.5, 0.2, half=0.95, mat='steel_l')
        m.pin(17.9, 8.6, 0.2, half=1.05, mat='steel_l')
    # --- grip and its long guard
    P.pistol_grip(m, body, 2.9, 8.05, h=4.6, depth=2.6, w=1.25, tilt=14, mat=fur, style='ergo')
    m.path([(-1.2, 8.0), (-1.0, 4.4), (-0.5, 3.9), (3.2, 3.7)], 0.5, 1.0, fur, body)          # full-hand guard
    P.trigger(m, 0.2, 8.0, guard=0.0, drop=1.5, bone=body, w=0.01, style='square')
    m.box(-1.0, 7.95, 2.1, 0.95, 8.65, 3.3, 'steel_d')                                        # selector
    m.box(0.95, 8.2, 2.5, 0.98, 8.4, 2.7, 'red')
    m.box(-0.5, 6.75, 12.15, 0.5, 8.0, 13.2, 'steel_d', bone='magrelease')                    # paddle behind the magazine
    # --- optic bridge and sights
    ry = 13.75
    m.plate(-8.0, -6.2, 10.6, ry - 0.42, 0.9, fur, fh=(0.8, 1.2), rl=(0.2, 0.2))             # front pillar
    m.plate(6.2, 8.6, 10.6, ry - 0.42, 0.9, fur, rh=(1.2, 1.4), fl=(0.2, 0.2))               # rear pillar
    m.bar(-7.4, 7.6, ry - 1.1, ry - 0.42, 0.9, fur, ct=0.2)
    m.rail(-6.6, 7.0, ry, 'steel_d')
    sy = 14.6
    sight = fn_bone(m, 'sight', body)
    P.post_sight(m, -6.0, ry, sy, sight, 'flip', glow=d.get('dot'))
    P.notch_sight(m, 6.4, ry, sy, sight, 'flip')
    fold = fn_bone(m, 'sight_folded', body)
    P.folded(m, -6.0, ry, fold, toward=1)
    P.folded(m, 6.4, ry, fold, toward=-1)
    aim(m, sy)
    m.move('scope_pos', [0, ry, 1.5])
    # --- bolt carrier and the charging handle under the bridge
    bb = 'bolt'
    m.box(-1.1, 9.35, 9.2, -0.4, 10.15, 12.3, 'bare_d', bone=bb)
    m.box(-0.3, 10.9, -0.3, 0.3, 11.5, 0.9, 'steel_d', bone=bb)
    m.plate(-0.6, 1.0, 11.5, 12.5, 0.7, 'steel_d', bb, fh=(0.5, 0.4), rh=(0.3, 0.3))
    m.box(-0.2, 10.92, -5.5, 0.2, 10.98, 6.0, 'bore')                                         # its slot
    # --- barrel
    m.tube(mz, -8.4, by, 0.36, 'steel_d')
    m.bar(-10.4, -9.6, by - 0.6, by + 0.6, 0.9, 'steel', c=0.2)
    m.tube(-8.8, -8.4, by, 0.75, 'steel')
    hgt = fn_bone(m, 'handguard_tactical')
    m.rail(-7.8, -2.0, 8.02, 'steel_d', hgt, flip=True)
    m.move('grip_pos', [0, 7.56, -4.9])
    mzb = fn_bone(m, 'muzzle_default')
    end = P.muzzle(m, d.get('muzzle', 'birdcage'), mz, by, 0.38, mzb)
    m.move('muzzle_pos', [0, by, mz])
    m.move('muzzle_flash', [0, by, end - 1.0])
    # --- magazine (behind the grip)
    def mag(bone, lv):
        P.mag_curved(m, bone, 7.4, 12.2, 9.1, 8.0 + 1.0 * lv, w=1.1, mat='poly_l', curve=30 + 2 * lv, segs=4, floor='poly',
                     name='ta_mag')
        if lv:
            m.box(-0.6, 4.4, 6.6, 0.6, 5.0, 11.6, ('tape', 'fde', 'red')[lv - 1], bone=bone)
    mag_levels(m, mag)
    P.rounds(m, B)
    if d.get('rift'):           # a seam of light down each side, a ring at the muzzle
        g = m.glow_bone(body)
        for s in (-1, 1):
            m.box(s * 1.2, 9.4, -7.8, s * 1.225, 9.55, -0.8, 'glow', bone=g)
            m.box(s * 1.05, 9.0, 8.4, s * 1.075, 9.12, 13.8, 'glow_d', bone=g)
        m.tube(mz + 0.4, mz + 0.7, by, 0.5, 'glow', g)



# ================================================================================================ ranch rifle (sks_tactical)
def build_ranch(m, B, d):
    """Semi-automatic rifle in a one-piece laminated stock with a pistol grip, on the SKS's skeleton."""
    by = 6.5
    body = setup(m, B)
    wood = d.get('wood', 'wood_d')
    mz = d.get('muzzle_z', -23.6)
    # --- receiver and its cover
    m.bar(-0.4, 10.9, 4.5, 6.9, 1.36, 'steel', cb=0.12)
    m.bar(4.2, 10.9, 6.85, 7.75, 1.3, 'steel', ct=0.36)                                      # receiver cover
    m.bar(-0.4, 0.6, 6.2, 7.7, 1.36, 'steel', ct=0.3)                                        # front ring
    m.plate(10.3, 11.1, 4.6, 7.4, 1.4, 'steel_d', rh=(0.5, 0.6))
    m.box(-0.2, 7.74, 9.6, 0.2, 7.9, 10.6, 'steel_d')                                        # cover latch
    for z, y in ((0.3, 5.3), (5.6, 5.2), (10.2, 5.4)):
        m.pin(z, y, 0.14, half=0.68, mat='steel_l')
    # --- bolt carrier (rides open on top) and its handle
    bb = 'bolt'
    m.bar(0.6, 4.3, 6.75, 7.72, 1.1, 'bare', bb, ct=0.3)
    m.box(-0.5, 6.9, 1.0, 0.5, 7.76, 1.6, 'bare_d', bone=bb)
    m.drum(-1.5, -0.5, 7.05, 2.6, 0.22, 'bare', bb)
    m.drum(-1.75, -1.45, 7.05, 2.6, 0.32, 'bare_d', bb)
    # --- barrel, gas system, front sight
    m.tube(mz, -0.4, by, 0.34, 'steel_d')
    m.tube(-4.2, -0.4, by, 0.5, 'steel')
    m.tube(-16.6, -4.0, 7.55, 0.3, 'steel')                                                  # gas tube
    m.plate(-17.6, -16.3, 6.1, 8.0, 0.8, 'steel', fh=(0.6, 0.8))
    m.bar(-10.6, -4.2, 7.0, 7.95, 1.2, wood, ct=0.36)                                        # upper handguard
    m.slots(-9.8, -5.2, 7.45, 0.6, 3, h=0.22, gap=0.5)
    m.bar(-4.3, -0.5, 6.9, 7.7, 1.26, 'steel', ct=0.25)                                      # rear sight base
    sy = 8.234
    sight = fn_bone(m, 'sight', body)
    fs = m.bone('ta_sight_front', body)
    m.bar(mz + 0.5, mz + 1.7, by - 0.5, by + 0.55, 0.9, 'steel', fs, c=0.2)
    P.post_sight(m, mz + 1.1, by + 0.5, sy, fs, 'ak')
    P.notch_sight(m, -3.9, 7.7, sy, sight, 'leaf')
    aim(m, sy)
    # --- the stock: forend, action bed, grip and butt in one piece
    m.bar(-10.8, -0.3, 4.55, 6.5, 1.56, wood, cb=0.5)
    m.bar(-9.6, -2.2, 4.75, 6.0, 1.82, wood, c=0.3)
    m.plate(-11.2, -10.8, 4.8, 6.45, 1.3, 'steel_d', fl=(0.25, 0.4))                         # forend cap
    m.bar(-0.3, 11.2, 4.2, 5.4, 1.56, wood, cb=0.3)
    st = fn_bone(m, 'stock_default')
    P.pistol_grip(m, st, 9.2, 4.4, h=4.7, depth=2.5, w=1.4, tilt=22, mat=wood, style='wood')
    m.plate(11.0, 22.6, 0.9, 6.6, 1.5, wood, st, fl=(8.2, 3.2), fh=(2.6, 1.2), rh=(0.3, 0.2))
    m.plate(12.6, 15.6, 2.2, 4.6, 1.56, 'bore', st, fl=(1.4, 1.4), rh=(0.8, 0.8), rl=(0.5, 0.4), fh=(0.5, 0.5))   # thumbhole
    m.bar(13.6, 21.4, 6.55, 7.1, 1.2, wood, st, ct=0.3)                                      # cheek piece
    m.box(-0.78, 0.85, 22.6, 0.78, 6.65, 22.9, 'rubber', bone=st)
    P.sling_loop(m, 19.0, 1.0, 0.0, st)
    P.sling_loop(m, -9.0, 4.55, 0.0, body)
    m.tube(11.0, 14.2, 5.5, 0.5, 'steel_d', body)                                            # stock stub (under the wood)
    P.trigger(m, 6.4, 4.2, guard=2.9, drop=1.5, bone=body, w=0.6)
    m.box(-0.3, 3.1, 4.7, 0.3, 3.95, 5.15, 'steel_d', bone='magrelease')
    m.box(-0.45, 2.75, 8.9, -0.1, 4.1, 9.4, 'steel_d')                                       # safety lever
    # --- muzzle
    mzb = fn_bone(m, 'muzzle_default')
    end = P.muzzle(m, d.get('muzzle', 'crown'), mz, by, 0.36, mzb)
    m.move('muzzle_pos', [0, by, mz])
    m.move('muzzle_flash', [0, by, end - 1.0])
    # --- scope rail (with a scope fitted): over the receiver cover
    mt = 'mount'
    m.bar(0.6, 10.6, 7.55, 7.85, 1.0, 'steel_d', mt)
    for s in (-1, 1):
        m.box(s * 0.5, 6.6, 4.6, s * 0.72, 7.85, 10.2, 'steel_d', bone=mt)
    m.rail(0.4, 10.8, 8.25, 'steel_d', mt)
    m.move('scope_pos', [0, 8.25, 6.0])
    # --- magazine
    def mag(bone, lv):
        if lv == 0:
            P.mag_box(m, bone, 0.2, 3.5, 6.3, 1.6, w=1.0, mat='steel', lean=8, ribs=2, name=f'ta_mag_{bone}')
        else:
            P.mag_curved(m, bone, 0.2, 3.5, 6.3, 6.2 + 0.9 * lv, w=1.0, mat='steel', curve=30, segs=4, name='ta_mag')
            m.box(-0.54, 2.4, -0.6, 0.54, 3.0, 2.8, ('tape', 'fde', 'red')[lv - 1], bone=bone)
    mag_levels(m, mag)
    P.rounds(m, B)


# ================================================================================================ chassis marksman rifle (mk14)
def build_dmr(m, B, d):
    """Marksman rifle in a railed aluminium chassis with an adjustable stock and a bipod, on the Mk 14's skeleton."""
    by = 7.306
    body = setup(m, B)
    fur = d.get('fur', 'accent')
    mz = d.get('muzzle_z', -19.1)
    # --- receiver
    m.bar(1.4, 11.1, 6.45, 7.9, 1.5, 'steel', ct=0.3)
    m.bar(1.4, 3.0, 6.45, 8.2, 1.56, 'steel', ct=0.3)                                        # receiver ring
    m.plate(8.0, 11.1, 7.6, 8.25, 1.4, 'steel', rh=(1.2, 0.4))                               # rear sight bridge
    P.ejection_port(m, 3.2, 7.4, 7.0, 7.85, -0.75)
    # --- operating rod and bolt (right side)
    m.box(-0.8, 7.05, 3.4, -0.3, 7.8, 7.2, 'bare_d', bone='bolt2')
    ch = 'charger'
    m.box(-0.95, 6.95, -4.0, -0.78, 7.45, 3.4, 'steel_d', bone=ch)
    m.plate(2.4, 3.5, 6.95, 7.75, 0.5, 'steel_d', ch, x=-1.1, fl=(0.4, 0.3))
    m.drum(-2.2, -1.2, 7.4, 3.0, 0.24, 'steel_d', ch)
    # --- chassis: body, railed forend
    m.bar(1.0, 11.3, 4.6, 6.5, 2.0, fur, c=0.3)
    m.post(3.9, 4.8, 2.0, 6.5, 1.5, fur, c=0.2)                                              # magazine well
    m.bar(-12.2, 1.2, 5.5, 7.75, 1.8, fur, c=0.45)
    m.rail(-12.0, 1.3, 8.3, 'steel_d')
    m.rail(-11.8, 1.0, 5.02, 'steel_d', flip=True)
    for s in (-1, 1):
        m.side_rail(-11.8, -7.6, 6.6, s * 0.9, s)
    m.slots(-6.6, 0.4, 6.6, 0.9, 3, h=0.4, gap=0.6)
    for z, y in ((-11.4, 7.3), (0.6, 5.9), (1.8, 5.2), (10.6, 5.2)):
        m.pin(z, y, 0.16, half=1.0 if z > 0 else 0.9, mat='steel_l')
    # --- barrel
    m.tube(mz, 1.4, by, 0.38, 'steel_d')
    m.bar(-14.6, -13.4, by - 0.55, by + 0.6, 0.9, 'steel', c=0.22)                           # gas block
    m.tube(-13.6, -12.2, 6.55, 0.32, 'steel')
    # --- sights
    sy = 8.662
    sight = fn_bone(m, 'sight', body)
    fs = m.bone('ta_sight_front', body)
    m.bar(-18.3, -17.2, by - 0.5, by + 0.5, 0.86, 'steel', fs, c=0.2)
    P.post_sight(m, -17.7, by + 0.45, sy, fs, 'ak')
    P.notch_sight(m, 9.4, 8.25, sy, sight, 'tower', half=0.5)
    for s in (-1, 1):
        m.drum(s * 0.5, s * 0.85, 8.05, 9.4, 0.28, 'steel_d', sight)                         # sight knobs
    aim(m, sy)
    # --- grip, trigger, controls
    P.pistol_grip(m, body, 10.7, 4.65, h=4.6, depth=2.5, w=1.36, tilt=20, mat='poly', style='ergo')
    P.trigger(m, 7.2, 4.6, guard=3.3, drop=1.25, bone=body, w=0.62, style='winter')
    m.box(-0.3, 3.5, 6.35, 0.3, 4.7, 6.9, 'steel_d', bone='magrelease')
    m.box(-1.4, 5.95, 9.0, -1.0, 6.55, 9.5, 'steel_d', bone='selector')
    m.plate(6.1, 6.8, 6.6, 7.1, 0.3, 'steel_d', 'boltrelease', x=0.85)
    # --- stock
    st = fn_bone(m, 'stock_default')
    m.bar(11.3, 13.0, 4.7, 6.4, 1.7, 'steel_d', st, c=0.3)
    m.tube(13.0, 19.4, 5.6, 0.5, 'steel', st)
    m.tube(13.0, 19.0, 4.2, 0.3, 'steel', st)
    m.plate(19.0, 22.6, 1.6, 6.6, 1.5, fur, st, fl=(1.8, 2.0), rh=(0.3, 0.3), rl=(0.3, 0.3))
    m.bar(14.6, 20.6, 6.5, 7.15, 1.3, 'poly', st, ct=0.3)                                    # cheek riser
    for z in (15.6, 19.4):
        m.box(-0.2, 5.9, z, 0.2, 6.5, z + 0.3, 'steel_d', bone=st)
    m.box(-0.78, 1.5, 22.6, 0.78, 6.7, 22.95, 'rubber', bone=st)
    # --- bipod: folded forward along the forend
    for s, bn in ((1, 'l2'), (-1, 'r2')):
        bone = bn if m.has(bn) else body
        m.beam(-9.6, 4.5, -17.4, 4.2, 0.3, 0.3, 'steel_d', bone, x=s * 0.75)
        m.cbox(s * 0.75, 4.15, -17.7, 0.42, 0.5, 0.6, 'rubber', bone=bone)
    m.bar(-10.6, -8.6, 3.9, 5.0, 2.0, 'steel_d', c=0.3)
    # --- muzzle
    mzb = fn_bone(m, 'muzzle_default')
    end = P.muzzle(m, d.get('muzzle', 'can'), mz, by, 0.4, mzb)
    m.move('muzzle_pos', [0, by, mz])
    m.move('muzzle_flash', [0, by, end - 1.0])
    # --- scope rail (with a scope fitted)
    mt = 'mount'
    m.bar(-0.4, 7.8, 8.2, 8.36, 1.0, 'steel_d', mt)
    m.rail(-0.5, 7.8, 8.781, 'steel_d', mt)
    m.move('scope_pos', [0, 8.781, 5.0])
    # --- magazine
    def mag(bone, lv):
        P.mag_box(m, bone, 2.35, 6.1, 6.8, 2.4 - 1.1 * lv, w=1.2, mat='steel', lean=5, ribs=2 + (lv > 0), name=f'ta_mag_{bone}')
        if lv:
            m.box(-0.64, 3.0, 2.3, 0.64, 3.6, 6.0, ('tape', 'fde', 'red')[lv - 1], bone=bone)
    mag_levels(m, mag)
    P.rounds(m, B)
    if d.get('fire'):           # the forend slots glow, the barrel runs hot
        g = m.glow_bone(body)
        for i in range(3):
            ln = (7.0 - 0.6 * 2) / 3
            za = -6.6 + i * (ln + 0.6)
            for s in (-1, 1):
                m.box(s * 0.925, 6.45, za + 0.15, s * 0.95, 6.75, za + ln - 0.15, 'glow', bone=g)
        m.tube(mz + 0.6, -12.4, by, 0.42, 'glow_d', g)



# ================================================================================================ bolt action (m700)
def build_bolt(m, B, d):
    """Bolt-action rifle: sporter (walnut, cheek piece) or chassis (free-floated tube, skeleton stock)."""
    by = 7.25
    body = setup(m, B)
    style = d.get('style', 'sporter')
    fur = d.get('fur', 'wood_d')
    mz = d.get('muzzle_z', -24.0)
    br = d.get('barrel_r', 0.4)
    # --- action: round receiver, bolt shroud, rail
    m.tube(0.9, 11.0, by, 0.66, 'steel')
    m.tube(0.4, 0.9, by, 0.74, 'steel_d')                                                    # recoil lug ring
    P.ejection_port(m, 4.4, 7.9, by - 0.1, by + 0.5, -0.66)
    m.box(-0.5, by + 0.3, 4.4, 0.2, by + 0.68, 7.9, 'bore')                                  # port, from above
    bb = 'rotate' if m.has('rotate') else 'bolt'
    m.tube(4.5, 10.9, by, 0.42, 'bare', bb)                                                  # bolt body
    m.tube(10.9, 12.0, by, 0.5, 'steel_d', bb)                                               # shroud
    m.xbeam(-0.5, by - 0.1, -1.7, by - 1.25, 0.26, 0.3, 10.2, 'bare_d', bb)                  # handle
    m.can(by - 1.75, by - 1.15, -1.85, 10.2, 0.34, 'steel_d', bb)                            # knob
    m.tube(12.0, 12.5, by, 0.2, 'bare_d', 'striker' if m.has('striker') else bb)
    m.rail(1.0, 9.2, 8.125, 'steel_d')
    m.bar(1.0, 9.2, by + 0.6, 7.72, 0.8, 'steel_d')
    m.move('scope_pos', [0, 8.125, 6.4])
    # --- barrel
    m.tube(-5.5, 0.4, by, br + 0.14, 'steel_d')
    m.tube(mz, -5.5, by, br, 'steel_d')
    if d.get('fluted'):
        for a in (45, 135, 225, 315):
            dx, dy = math.cos(math.radians(a)) * br, math.sin(math.radians(a)) * br
            m.cbox(dx, by + dy, (mz - 5.5) / 2 - 1.0, 0.12, 0.12, abs(mz + 5.5) - 5.0, 'bore')
    # --- sights (fold away under a scope)
    sy = 8.406
    sight = fn_bone(m, 'sight', body)
    m.bar(mz + 1.0, mz + 2.4, by + br - 0.1, by + br + 0.18, 0.5, 'steel', sight)
    P.post_sight(m, mz + 1.7, by + br + 0.15, sy, sight, 'blade')
    m.bar(-5.2, -3.6, by + br, by + br + 0.3, 0.6, 'steel', sight)
    P.notch_sight(m, -4.4, by + br + 0.3, sy, sight, 'block', half=0.36)
    aim(m, sy)
    # --- trigger, magazine floor
    P.trigger(m, 7.9, 4.75, guard=2.9, drop=1.35, bone=body, w=0.56)
    m.box(-0.3, 4.55, 3.9, 0.3, 4.8, 8.0, 'steel_d')
    m.box(-0.5, by - 0.5, 11.2, -0.3, by + 0.1, 11.9, 'steel_d')                             # safety
    st = fn_bone(m, 'stock_default')
    if style == 'sporter':
        m.bar(-11.5, 1.0, 4.95, 6.6, 1.5, fur, cb=0.5)
        m.plate(-12.3, -11.5, 5.2, 6.5, 1.3, 'steel_d' if fur.startswith('wood') else 'poly', fl=(0.5, 0.6))    # forend tip
        m.bar(1.0, 11.6, 4.7, 6.75, 1.6, fur, cb=0.4)
        P.pistol_grip(m, body, 9.9, 5.0, h=3.6, depth=2.5, w=1.45, tilt=32, mat=fur, style='wood')
        m.plate(11.2, 23.0, 1.7, 6.75, 1.5, fur, st, fl=(8.4, 2.9), fh=(2.2, 0.9), rh=(0.3, 0.2))
        m.bar(14.0, 22.0, 6.7, 7.2, 1.25, fur, st, ct=0.3)                                   # cheek piece
        m.box(-0.78, 1.65, 23.0, 0.78, 6.8, 23.35, 'rubber', bone=st)
        P.sling_loop(m, 19.4, 1.75, 0.0, st)
        P.sling_loop(m, -9.6, 4.95, 0.0, body)
        for s in (-1, 1):
            m.box(s * 0.75, 5.3, -9.0, s * 0.775, 6.2, -3.0, 'grip')                         # chequering
    else:                       # chassis
        m.bar(0.6, 11.8, 4.75, 6.7, 1.7, fur, c=0.3)
        m.bar(-11.5, 0.6, 5.1, 6.75, 1.7, fur, c=0.45)
        m.slots(-10.6, -0.4, 5.95, 0.85, 4, h=0.36, gap=0.6)
        m.rail(-11.2, -6.0, 5.08, 'steel_d', flip=True)
        m.bar(-11.5, 0.4, 6.75, 7.0, 0.9, fur)
        P.pistol_grip(m, body, 10.2, 4.8, h=4.4, depth=2.4, w=1.36, tilt=18, mat='poly', style='ergo')
        P.stock_precision(m, 11.8, 6.1, st, fur, ln=11.2, drop=4.4)
        for z, y in ((1.2, 5.6), (11.0, 5.6)):
            m.pin(z, y, 0.16, half=0.85, mat='steel_l')
    # --- muzzle
    mzb = fn_bone(m, 'muzzle_default')
    end = P.muzzle(m, d.get('muzzle', 'crown'), mz, by, br, mzb)
    m.move('muzzle_pos', [0, by, mz])
    m.move('muzzle_flash', [0, by, end - 1.0])
    # --- magazine
    def mag(bone, lv):
        P.mag_box(m, bone, 4.2, 7.7, 7.0, 4.45 - 1.4 * lv, w=1.0, mat='steel', ribs=0 if lv == 0 else 1)
        if lv:
            m.box(-0.54, 4.9 - 1.4 * lv, 4.2, 0.54, 5.3 - 1.4 * lv, 7.7, ('tape', 'fde', 'red')[lv - 1], bone=bone)
    mag_levels(m, mag)
    P.rounds(m, B)
    # --- the gun's own touches
    if d.get('cryo'):           # a chilled sleeve on the barrel with a coolant cell under the forend
        g = m.glow_bone(body)
        m.tube(-17.0, -6.5, by, br + 0.26, 'steel_l', body)
        for z in np.arange(-16.4, -6.9, 1.1):
            m.tube(z, z + 0.3, by, br + 0.42, 'accent_l', body)
        for s in (-1, 1):
            m.box(s * (br + 0.26), by - 0.1, -16.6, s * (br + 0.285), by + 0.1, -6.9, 'glow', bone=g)
        m.tube(-9.6, -5.0, 4.6, 0.5, 'accent_l', body)
        m.tube(-9.9, -9.6, 4.6, 0.36, 'steel_d', body)
        for s in (-1, 1):
            m.box(s * 0.5, 4.48, -9.0, s * 0.525, 4.72, -5.6, 'glow', bone=g)


# ================================================================================================ anti-materiel (m95, m107)
AMR_BASES = {
    # the M95 is a bullpup (magazine behind the grip); the M107 feeds ahead of the grip and is longer behind it
    'm95': dict(by=10.0, grip_z=2.3, mag=(7.9, 16.0, 10.2, 3.2), butt=23.6, rec0=-13.4, bolt='rotate', boltfix='fix', barrel='m95_barrel',
                rail_y=12.113, scope_z=2.6, sy=14.0, fs_z=-11.3, rs_z=5.9, handle=(10.2, -1), trig=0.6, mrel=(16.2, 17.3, 4.4, 6.1), legs=('l2', 'l3')),
    'm107': dict(by=10.156, grip_z=14.3, mag=(3.7, 11.0, 10.2, 1.4), butt=30.9, rec0=-15.6, bolt='bolt', boltfix=None, barrel='gun_barrel',
                 rail_y=12.125, scope_z=10.5, sy=14.0, fs_z=-15.2, rs_z=15.9, handle=(9.0, -1), trig=12.2, mrel=None, legs=('l2', 'l3')),
}


def build_amr(m, B, d):
    """Heavy anti-materiel rifle: a slab-sided receiver, a long free-floating barrel with a big brake, a bipod."""
    A = AMR_BASES[B.name]
    by, ry = A['by'], A['rail_y']
    body = setup(m, B)
    fur = d.get('fur', 'accent')
    rec = d.get('rec', 'steel')
    z0, z1 = A['rec0'], A['butt']
    mz = d.get('muzzle_z', -34.1 if B.name == 'm95' else -25.4)
    br = d.get('barrel_r', 0.62)
    # --- receiver: upper tube over a slab lower
    m.bar(z0, z1 - 0.2, by - 0.3, ry - 0.42, 2.5, rec, ct=0.6)
    m.bar(z0, z1 - 0.2, by - 2.4, by - 0.25, 2.3, rec, cb=0.3)
    m.rail(z0 + 0.8, min(z1 - 6.0, z0 + 30.0), ry, 'steel_d')
    for z in np.arange(z0 + 1.2, z0 + 11.0, 1.6):
        for s in (-1, 1):
            m.box(s * 1.25, by + 0.1, z, s * 1.275, by + 0.8, z + 0.9, 'bore')              # cooling ports
    for z, y in ((z0 + 0.8, by - 1.4), (z1 - 1.4, by - 1.4), (z0 + 12.5, by - 1.6)):
        m.pin(z, y, 0.22, half=1.15, mat='steel_l')
    # --- butt
    m.plate(z1 - 0.2, z1 + 0.9, by - 5.8, ry - 0.45, 2.3, 'rubber', rh=0.4, rl=0.4)
    m.plate(z1 - 5.5, z1 - 0.2, by - 5.6, by - 2.3, 1.8, rec, fl=(4.6, 2.8))                # shoulder brace
    m.bar(z1 - 9.5, z1 - 1.5, ry - 0.45, ry + 0.3, 1.5, 'poly', ct=0.35)                     # cheek pad
    # --- grip and trigger
    gz = A['grip_z']
    m.plate(gz - 3.6, gz + 3.4, by - 3.6, by - 2.3, 1.5, rec, fl=(1.0, 0.8), rl=(0.6, 0.6))  # trigger housing
    P.pistol_grip(m, body, gz, by - 3.5, h=5.2, depth=2.6, w=1.5, tilt=16, mat='poly', style='ergo')
    P.trigger(m, gz - 3.4, by - 3.55, guard=3.3, drop=1.5, bone=body, w=0.66, style='square')
    m.box(-1.0, by - 3.2, gz + 0.3, 1.0, by - 2.7, gz + 0.9, 'steel_d', bone='switch')
    if A['mrel']:
        a, b, c, e = A['mrel']
        m.box(-0.5, c, a, 0.5, e, b, 'steel_d', bone='mag_release')
    # --- bolt
    bb = A['bolt']
    hz, hs = A['handle']
    if B.name == 'm95':
        m.tube(hz - 1.3, hz + 3.4, by + 0.4, 0.55, 'bare', A['boltfix'] or bb)
        P.ejection_port(m, 3.0, 9.0, by + 0.1, by + 1.0, -1.25)
        m.xbeam(-1.0, by + 0.2, -3.0, by - 1.8, 0.34, 0.4, hz, 'bare_d', bb)
        m.can(by - 2.5, by - 1.7, -3.2, hz, 0.44, 'steel_d', bb)
    else:
        P.ejection_port(m, 3.0, 9.6, by + 0.1, by + 1.0, -1.25)
        m.box(-1.3, by + 0.15, 3.2, -0.6, by + 0.95, 9.4, 'bare_d', bone=bb)
        m.drum(-3.9, -1.2, by + 0.6, hz, 0.3, 'steel_d', bb)
        m.drum(-4.2, -3.6, by + 0.6, hz, 0.42, 'steel', bb)
        m.box(-1.28, by + 0.4, 2.8, -1.25, by + 0.8, 15.6, 'bore')                           # its slot
    # --- barrel (recoils on the M107) and brake
    bar = A['barrel'] if m.has(A['barrel']) else body
    m.tube(mz, z0 + 0.2, by, br, 'steel_d', bar)
    m.tube(z0 - 2.4, z0 + 0.2, by, br + 0.28, 'steel', bar)
    if d.get('fluted', True):
        for a in (45, 135, 225, 315):
            dx, dy = math.cos(math.radians(a)) * br, math.sin(math.radians(a)) * br
            m.cbox(dx, by + dy, (mz + z0 - 2.4) / 2, 0.18, 0.18, abs(mz - z0 + 2.4) - 4.0, 'bore', bone=bar)
    mzb = fn_bone(m, 'muzzle_default', bar)
    end = P.muzzle(m, d.get('muzzle', 'tank'), mz, by, br, mzb)
    m.move('muzzle_pos', [0, by, mz])
    m.move('muzzle_flash', [0, by, end - 1.4])
    # --- handguard and bipod
    m.bar(z0 - 0.2, z0 + 11.5, by - 2.6, by - 1.2, 2.5, fur, c=0.4)
    m.slots(z0 + 0.8, z0 + 10.8, by - 1.9, 1.25, 4, h=0.4, gap=0.7)
    m.bar(z0 - 0.4, z0 + 2.6, by - 3.4, by - 2.5, 1.9, 'steel_d', c=0.3)                     # bipod mount
    for s, bn in ((1, A['legs'][0]), (-1, A['legs'][1])):
        bone = body
        m.beam(z0 + 0.6, by - 3.0, z0 + 12.0, by - 3.5, 0.36, 0.36, 'steel_d', bone, x=s * 1.2)
        m.cbox(s * 1.2, by - 3.55, z0 + 12.4, 0.56, 0.6, 0.9, 'rubber', bone=bone)
    # --- sights: tall folding posts
    sy = A['sy']
    sight = fn_bone(m, 'sight', body)
    P.post_sight(m, A['fs_z'], ry, sy, sight, 'flip', glow=d.get('dot'))
    P.notch_sight(m, A['rs_z'], ry, sy, sight, 'flip', half=0.5)
    fold = fn_bone(m, 'sight_folded', body)
    P.folded(m, A['fs_z'], ry, fold, toward=1)
    P.folded(m, A['rs_z'], ry, fold, toward=-1)
    aim(m, sy)
    m.move('scope_pos', [0, ry, A['scope_z']])
    # --- magazine
    a, b, top, bot = A['mag']

    def mag(bone, lv):
        P.mag_box(m, bone, a, b, top, bot - 1.3 * lv, w=1.7, mat='steel', ribs=2 + (lv > 0), c=0.25)
        if lv:
            m.box(-0.9, bot + 0.6, a, 0.9, bot + 1.3, b, ('tape', 'fde', 'red')[lv - 1], bone=bone)
    mag_levels(m, mag)
    P.rounds(m, B)
    # --- the gun's own touches
    g = m.glow_bone(bar)
    if d.get('coils'):          # accelerator coils along the barrel
        for z in np.arange(mz + 3.0, z0 - 3.0, 3.2):
            m.tube(z, z + 1.5, by, br + 0.34, 'copper', bar)
            m.tube(z - 0.2, z, by, br + 0.46, 'steel', bar)
            m.tube(z + 1.5, z + 1.7, by, br + 0.46, 'steel', bar)
            for s in (-1, 1):
                m.box(s * (br + 0.46), by - 0.12, z - 0.1, s * (br + 0.485), by + 0.12, z + 1.6, 'glow', bone=g)
        g2 = m.glow_bone(body)
        for s in (-1, 1):
            m.box(s * 1.25, by - 1.9, z0 + 13.5, s * 1.275, by - 1.5, z0 + 19.5, 'glow', bone=g2)
    if d.get('void'):           # a pearl core in the receiver, void rings along the barrel
        g2 = m.glow_bone(body)
        for s in (-1, 1):
            m.drum(s * 1.25, s * 1.42, by - 0.9, z0 + 15.0, 0.9, 'steel_d', body)
            m.drum(s * 1.42, s * 1.5, by - 0.9, z0 + 15.0, 0.62, 'glow', g2)
            m.drum(s * 1.5, s * 1.53, by - 0.9, z0 + 15.0, 0.26, 'glow_l', g2)
        for z in np.arange(mz + 4.0, z0 - 3.0, 4.6):
            m.tube(z, z + 0.5, by, br + 0.4, 'accent_d', bar)
            m.tube(z + 0.15, z + 0.35, by, br + 0.46, 'glow', g)



# ================================================================================================ belt-fed (m249)
def build_lmg(m, B, d):
    """Belt-fed light machine gun: a tall stamped receiver, a feed cover that lifts, an ammunition box under it."""
    by, ry = 8.431, 10.688
    body = setup(m, B)
    fur = d.get('fur', 'poly')
    rec = d.get('rec', 'steel')
    mz = d.get('muzzle_z', -22.2)
    br = d.get('barrel_r', 0.44)
    # --- receiver
    m.bar(-1.2, 13.0, 5.3, 9.05, 1.9, rec, cb=0.25)
    m.bar(-12.0, -1.2, 6.3, 8.9, 1.7, rec, cb=0.3)                                           # front (gas and barrel socket)
    for z in np.arange(0.4, 11.0, 2.1):
        for s in (-1, 1):
            m.box(s * 0.95, 6.2, z, s * 0.975, 7.4, z + 0.3, 'steel_d')                      # pressed ribs
    for z, y in ((-0.6, 6.0), (12.2, 6.0), (12.2, 8.3), (5.6, 5.8)):
        m.pin(z, y, 0.18, half=0.95, mat='steel_l')
    P.ejection_port(m, 1.0, 4.6, 6.0, 7.0, -0.95)
    # --- feed cover (lifts on reload) with the optic rail and the rear sight
    cap = 'cap'
    m.bar(-0.4, 11.8, 9.05, ry - 0.42, 2.0, rec, cap, ct=0.4)
    m.rail(0.3, 8.6, ry, 'steel_d', cap)
    m.box(-0.5, 9.6, 11.8, 0.5, 10.0, 12.3, 'steel_d', bone=cap)                             # cover latch
    m.box(-1.3, 8.4, -0.2, -1.0, 9.2, 3.4, 'steel_l', bone='iron')                           # feed tray edge
    sy = 11.0
    rs = m.bone('ta_sight_rear', cap)
    m.bar(9.0, 11.2, ry - 0.42, ry - 0.1, 1.3, 'steel', rs)
    P.notch_sight(m, 10.2, ry - 0.1, sy, rs, 'block', half=0.5)
    for s in (-1, 1):
        m.drum(s * 0.65, s * 1.0, ry - 0.1, 10.2, 0.26, 'steel_d', rs)
    aim(m, sy)
    m.move('scope_pos', [0, ry, 5.0])
    # --- charging handle (right)
    ph = 'pull_handle'
    m.box(-1.0, 8.2, 0.0, -0.94, 8.7, 3.8, 'steel_d', bone=ph)
    m.drum(-2.6, -0.95, 8.45, 3.4, 0.26, 'steel_d', ph)
    m.box(-3.5, 8.05, 3.0, -2.5, 8.85, 3.8, fur if fur != 'steel' else 'poly', bone=ph)
    # --- barrel, gas tube, front sight, carrying handle
    m.tube(mz, -1.2, by, br, 'steel_d')
    m.tube(-12.6, -11.6, by, br + 0.3, 'steel')
    m.tube(-16.0, -11.8, 6.95, 0.42, 'steel')                                                # gas cylinder
    m.plate(-15.2, -13.8, 6.5, 9.3, 0.9, 'steel', fh=(0.5, 0.6))
    fs = m.bone('ta_sight_front', body)
    P.post_sight(m, -14.5, 9.3, sy, fs, 'ak')
    hd = 'handle' if m.has('handle') else body
    m.path([(-5.8, 9.4), (-5.5, 10.4), (-1.9, 10.4), (-1.6, 9.4)], 0.3, 0.3, 'steel_d', body, x=1.0)   # carrying handle, folded left
    m.tube(-5.2, -2.2, 10.4, 0.36, fur if fur != 'steel' else 'poly', body, x=1.0)
    # --- handguard
    m.bar(-10.4, -1.3, 5.5, 8.6, 2.6, fur, cb=0.7, ct=0.3)
    m.bar(-10.2, -3.2, 8.6, 9.9, 1.8, 'steel', ct=0.5)                                       # heat shield
    m.slots(-9.6, -3.8, 9.2, 0.9, 4, h=0.3, gap=0.5)
    for i in range(5):
        z = -9.6 + i * 1.7
        for s in (-1, 1):
            m.box(s * 1.3, 6.6, z, s * 1.325, 7.9, z + 0.8, 'poly_l' if fur == 'poly' else 'steel_d')
    m.rail(-7.6, -1.6, 5.42, 'steel_d', flip=True)
    m.move('grip_pos', [0, 4.96, -4.4])
    # --- grip, trigger
    P.pistol_grip(m, body, 6.2, 5.35, h=5.3, depth=2.5, w=1.3, tilt=14, mat=fur, style='a2')
    P.trigger(m, 3.7, 5.3, guard=2.6, drop=1.8, bone=body, w=0.6)
    m.box(-1.0, 5.6, 5.9, 1.0, 6.1, 6.4, 'steel_d')                                          # cross-bolt safety
    # --- stock
    st = fn_bone(m, 'stock_default')
    if d.get('stock', 'solid') == 'solid':
        m.plate(13.0, 23.2, 3.0, 9.0, 1.5, fur, st, fl=(7.8, 2.6), rh=(1.0, 0.4))
        m.plate(15.0, 21.0, 4.6, 7.4, 1.56, 'bore', st, fl=(2.6, 1.4), rh=(0.5, 0.5), rl=(0.5, 0.5), fh=(0.5, 0.5))
        m.box(-0.78, 2.9, 23.2, 0.78, 9.1, 23.55, 'steel_d', bone=st)
        m.beam(23.4, 9.05, 21.4, 9.5, 0.2, 1.0, 'steel_d', st)                               # shoulder rest
    else:
        P.stock_skeleton(m, 13.0, 8.9, st, 'steel', ln=9.8, drop=5.6)
    # --- muzzle
    mzb = fn_bone(m, 'muzzle_default')
    end = P.muzzle(m, d.get('muzzle', 'cone'), mz, by, br, mzb)
    m.move('muzzle_pos', [0, by, mz])
    m.move('muzzle_flash', [0, by, end - 1.0])
    # --- ammunition box (the 'magazine') and the belt going into the feed tray
    mg = 'magazine'
    bw = d.get('box_w', 3.4)
    m.bar(-0.2, 3.3, -1.2 - d.get('box_drop', 0.0), 5.3, bw, d.get('box_mat', 'od'), mg, c=0.2, x=-0.1)
    m.bar(-0.35, 3.45, 4.7, 5.4, bw + 0.14, 'steel_d', mg, x=-0.1)
    m.box(-0.9, 5.3, 0.6, 0.7, 5.9, 2.5, 'steel_d', bone=mg)                                 # latch to the receiver
    for s in (-1, 1):
        m.box(-0.1 + s * bw / 2, 0.4, 0.4, -0.1 + s * (bw / 2 + 0.03), 3.6, 2.7, 'steel_d', bone=mg)
    chain = 'bullet_chain' if m.has('bullet_chain') else mg
    for i in range(4):
        m.tube(0.3, 2.8, 5.6 + i * 0.78, 0.26, 'brass', chain, x=1.25)
        m.box(1.05, 5.5 + i * 0.78, 1.3, 1.45, 5.7 + i * 0.78, 1.7, 'steel_d', bone=chain)
    # --- the gun's own touches
    if d.get('armor'):          # bolted-on plates
        for s in (-1, 1):
            m.plate(0.6, 11.4, 5.8, 8.8, 0.22, 'accent', body, x=s * 1.06, fl=0.5, rh=0.5)
            m.plate(-9.8, -2.0, 6.0, 8.3, 0.2, 'accent', body, x=s * 1.4, fl=0.5, fh=0.5)
            for z, y in ((1.2, 6.3), (10.8, 6.3), (1.2, 8.3), (10.8, 8.3)):
                m.pin(z, y, 0.16, half=1.17, mat='steel_d', proud=0.04)
        m.plate(-12.4, -10.6, 5.2, 10.4, 3.4, 'accent', body, fh=(0.6, 1.2), fl=(0.6, 1.0))  # gun shield
        m.box(-0.3, 9.9, -12.45, 0.3, 11.2, -10.55, 'bore', bone=body)
    if d.get('frost'):          # a finned cold sleeve on the barrel, coolant lines along the receiver
        g = m.glow_bone(body)
        m.tube(mz + 0.6, -12.8, by, br + 0.24, 'steel_l', body)
        for z in np.arange(mz + 1.0, -13.2, 0.9):
            m.tube(z, z + 0.28, by, br + 0.46, 'accent_l', body)
        for s in (-1, 1):
            m.box(s * (br + 0.24), by - 0.1, mz + 0.8, s * (br + 0.265), by + 0.1, -13.0, 'glow', bone=g)
            m.box(s * 0.95, 8.0, 0.6, s * 0.975, 8.2, 10.6, 'glow', bone=g)
        gm = m.glow_bone(mg)
        for s in (-1, 1):
            m.box(-0.1 + s * (bw / 2 + 0.03), 1.0, 1.2, -0.1 + s * (bw / 2 + 0.055), 3.0, 1.9, 'glow', bone=gm)
    P.rounds(m, B)


def build_flamer(m, B, d):
    """Flamethrower on the M249's skeleton: a lance with a shrouded nozzle and pilot flame, fuel bottles where the
    ammunition box hangs (the reload swaps them)."""
    by = 8.431
    body = setup(m, B)
    g = m.glow_bone(body)
    # --- body: valve housing between the grips
    m.bar(-1.2, 12.6, 6.0, 9.0, 1.7, 'steel', c=0.4)
    m.bar(-0.4, 11.8, 9.0, 10.2, 1.3, 'accent', 'cap', ct=0.4)                               # valve cover (lifts on reload)
    m.rail(0.3, 8.6, 10.688, 'steel_d', 'cap')
    m.drum(-1.5, -0.85, 7.6, 4.0, 0.7, 'brass', body)                                        # pressure gauge
    m.drum(-1.56, -1.5, 7.6, 4.0, 0.5, 'white', body)
    m.box(-1.58, 7.55, 3.9, -1.56, 7.95, 4.0, 'red', bone=body)
    m.drum(-2.2, -0.9, 8.5, 2.6, 0.24, 'steel_d', 'pull_handle')                             # valve lever
    m.box(-2.9, 8.2, 2.3, -2.1, 8.8, 2.9, 'red', bone='pull_handle')
    for z, y in ((-0.4, 6.6), (11.8, 6.6), (11.8, 8.4)):
        m.pin(z, y, 0.18, half=0.85, mat='steel_l')
    # --- the lance: fuel pipe in a perforated shroud, nozzle, pilot burner
    m.tube(-20.6, -1.2, by, 0.36, 'steel_d')
    m.tube(-17.8, -10.6, by, 0.95, 'steel')                                                  # shroud
    for z in np.arange(-17.2, -11.2, 1.3):
        for a in (0, 90, 180, 270):
            dx, dy = math.cos(math.radians(a)) * 0.96, math.sin(math.radians(a)) * 0.96
            m.cbox(dx, by + dy, z + 0.35, 0.3 if dx == 0 or abs(dx) < 0.1 else 0.03, 0.3 if abs(dy) < 0.1 else 0.03, 0.7, 'bore')
    m.tube(-18.2, -17.8, by, 1.08, 'steel_d')
    m.tube(-10.6, -10.2, by, 1.08, 'steel_d')
    mzb = fn_bone(m, 'muzzle_default')
    m.tube(-22.2, -20.6, by, 0.62, 'brass', mzb)                                             # nozzle
    m.tube(-22.6, -22.2, by, 0.8, 'steel_d', mzb)
    m.cbox(0, by, -22.61, 0.8, 0.8, 0.02, 'bore', bone=mzb)
    m.tube(-22.0, -12.0, 6.9, 0.16, 'copper', body)                                          # pilot line
    m.tube(-22.9, -22.0, 6.9, 0.26, 'steel_d', body)
    m.cbox(0, 6.9, -23.2, 0.3, 0.3, 0.5, 'glow', bone=g)                                     # pilot flame
    m.cbox(0, 6.9, -23.55, 0.16, 0.16, 0.3, 'glow_l', bone=g)
    m.plate(-12.4, -10.2, 6.5, by - 0.9, 0.5, 'steel', body, fl=(0.8, 0.6))
    m.move('muzzle_pos', [0, by, -22.6])
    m.move('muzzle_flash', [0, by, -23.6])
    # --- foregrip and heat guard
    m.bar(-10.2, -1.3, 5.6, 7.6, 2.0, 'accent', cb=0.6)
    for i in range(5):
        z = -9.6 + i * 1.7
        m.bar(z, z + 0.5, 5.55, 7.65, 2.08, 'accent_d', cb=0.62)
    m.rail(-7.6, -1.6, 5.42, 'steel_d', flip=True)
    m.move('grip_pos', [0, 4.96, -4.4])
    # --- sights
    sy = 11.0
    fs = m.bone('ta_sight_front', body)
    m.bar(-15.0, -14.0, by + 0.9, by + 1.2, 0.6, 'steel', fs)
    P.post_sight(m, -14.5, by + 1.2, sy, fs, 'blade')
    rs = m.bone('ta_sight_rear', 'cap')
    P.notch_sight(m, 10.2, 10.2, sy, rs, 'block', half=0.5)
    aim(m, sy)
    m.move('scope_pos', [0, 10.688, 5.0])
    # --- grip, trigger, stock
    P.pistol_grip(m, body, 6.2, 6.05, h=5.6, depth=2.5, w=1.3, tilt=14, mat='poly', style='a2')
    P.trigger(m, 3.7, 6.0, guard=2.6, drop=2.2, bone=body, w=0.6, style='square')
    st = fn_bone(m, 'stock_default')
    P.stock_skeleton(m, 12.6, 8.9, st, 'steel', ln=10.4, drop=5.6)
    m.tube(12.6, 20.0, 7.0, 0.3, 'copper', st)                                               # hose along the stock
    m.beam(20.0, 7.0, 22.6, 4.2, 0.6, 0.6, 'rubber', st)
    # --- fuel: two bottles under the valve housing
    mg = 'magazine'
    for s in (-1, 1):
        m.can(-0.8, 5.6, s * 0.95, 1.55, 0.92, 'accent', mg)
        m.can(-1.1, -0.8, s * 0.95, 1.55, 0.7, 'accent_d', mg)
        m.can(5.6, 6.1, s * 0.95, 1.55, 0.5, 'brass', mg)
        m.can(2.0, 2.5, s * 0.95, 1.55, 0.96, 'hazard', mg)
        m.box(s * 1.86, 0.4, 1.35, s * 1.885, 1.6, 1.75, 'glow', bone=m.glow_bone(mg))       # level window
    m.box(-1.9, 3.6, 0.4, 1.9, 4.1, 2.7, 'steel_d', bone=mg)                                 # the strap


# ================================================================================================ automatic shotgun (aa12)
def build_autoshotgun(m, B, d):
    """Automatic shotgun: a straight tubular receiver in a polymer shell, top charging handle, box or drum feed."""
    by = 10.775
    body = setup(m, B)
    fur = d.get('fur', 'accent')
    mz = d.get('muzzle_z', -22.2)
    # --- shell: receiver, forend, stock in one line
    m.bar(-9.0, 18.2, 9.2, 12.6, 2.0, fur, c=0.5)
    m.bar(-18.6, -9.0, 9.3, 12.2, 2.3, fur, c=0.6)                                           # forend
    for i in range(6):
        z = -17.8 + i * 1.45
        m.bar(z, z + 0.5, 9.25, 12.25, 2.38, fur, c=0.62)
    m.plate(6.6, 18.2, 6.6, 9.3, 1.7, fur, fl=(8.0, 2.4), rl=(0.4, 0.4))                     # stock underside
    m.plate(18.2, 18.9, 6.5, 12.6, 2.1, 'rubber', rh=0.3, rl=0.3)
    P.ejection_port(m, -0.2, 4.2, 10.6, 11.7, -1.0)
    for z, y in ((-8.2, 10.0), (5.6, 10.0), (17.2, 10.0)):
        m.pin(z, y, 0.2, half=1.0, mat='steel_l')
    # --- top: charging handle track, carrying rail
    m.bar(-8.2, 6.0, 12.6, 13.1, 1.2, 'steel', ct=0.2)
    ch = 'charge_handle'
    m.box(-0.7, 13.0, -8.0, 0.7, 13.5, -5.4, 'steel_d', bone=ch)
    for s, bn in ((1, 'charge_l'), (-1, 'charge_r')):
        m.box(s * 0.6, 13.15, -7.8, s * 1.15, 13.65, -5.6, 'steel_d', bone=bn if m.has(bn) else ch)
    m.box(-1.05, 10.7, 0.0, -0.3, 11.6, 4.0, 'bare_d', bone='bolt')
    ry = 14.875
    for z in (-8.6, 5.6):
        m.plate(z, z + 1.4, 13.1, ry - 0.42, 0.9, 'steel', fh=(0.4, 0.4), rh=(0.4, 0.4))
    m.bar(-8.6, 7.0, ry - 0.9, ry - 0.42, 0.9, 'steel')
    m.rail(-8.2, 6.6, ry, 'steel_d')
    sy = 15.2 + 0.5
    sight = fn_bone(m, 'sight', body)
    P.post_sight(m, -7.6, ry, sy, sight, 'flip', glow=d.get('dot'))
    P.notch_sight(m, 6.0, ry, sy, sight, 'flip', half=0.5)
    fold = fn_bone(m, 'sight_folded', body)
    P.folded(m, -7.6, ry, fold, toward=1)
    P.folded(m, 6.0, ry, fold, toward=-1)
    aim(m, sy)
    m.move('scope_pos', [0, ry, 1.0])
    # --- barrel
    m.tube(mz, -18.6, by, 0.6, 'steel_d')
    m.tube(-19.2, -18.6, by, 0.9, 'steel')
    mzb = fn_bone(m, 'muzzle_default')
    end = P.muzzle(m, d.get('muzzle', 'brake'), mz, by, 0.6, mzb)
    m.move('muzzle_pos', [0, by, mz])
    m.move('muzzle_flash', [0, by, end - 1.0])
    hgt = fn_bone(m, 'handguard_tactical')
    m.rail(-17.6, -11.0, 9.28, 'steel_d', hgt, flip=True)
    m.move('grip_pos', [0, 8.8, -12.0])
    # --- grip and trigger
    P.pistol_grip(m, body, 2.9, 9.25, h=5.6, depth=2.7, w=1.4, tilt=15, mat=fur, style='ergo')
    P.trigger(m, -0.6, 9.2, guard=3.3, drop=2.4, bone=body, w=0.7, style='square')
    m.drum(0.95, 1.15, 9.1, 3.3, 0.36, 'steel_d', body)                                      # safety dial
    m.box(1.15, 9.0, 3.0, 1.18, 9.2, 3.3, 'red', bone=body)
    # --- magazine
    def mag(bone, lv):
        if d.get('mag') == 'drum':
            r = 3.0 + 0.25 * lv
            P.mag_drum(m, bone, -4.9, -1.0, 10.5, r=r, half=1.35, mat='steel', zc=-2.95, yc=5.6 - 0.25 * lv,
                       band=(None, 'tape', 'fde', 'red')[lv])
        else:
            P.mag_box(m, bone, -5.0, -0.9, 10.5, 1.0 - 1.4 * lv, w=1.6, mat='steel', ribs=3, c=0.22)
            if lv:
                m.box(-0.84, 2.0, -5.0, 0.84, 2.7, -0.9, ('tape', 'fde', 'red')[lv - 1], bone=bone)
    mag_levels(m, mag)
    P.rounds(m, B, kind='shell')
    # --- the gun's own touches
    if d.get('fire'):           # heat vents glowing along the forend, a dragon's-mouth muzzle
        g = m.glow_bone(body)
        for i in range(5):
            z = -17.1 + i * 1.45
            for s in (-1, 1):
                m.box(s * 1.19, 10.3, z + 0.55, s * 1.215, 11.2, z + 0.9, 'glow', bone=g)
        for s in (-1, 1):
            m.box(s * 1.0, 11.9, -6.0, s * 1.025, 12.1, 4.0, 'glow_d', bone=g)
        gm = m.glow_bone(mzb)
        m.tube(end + 0.05, end + 0.3, by, 0.45, 'glow', gm)


# ================================================================================================ break-action (db_short)
def build_sawnoff(m, B, d):
    """Sawn-off side-by-side shotgun. The barrels and forend hinge down on `front_part`; the top lever is `lever`."""
    by = 9.3
    body = setup(m, B, 'ta_gun')
    fp = 'front_part'
    wood = d.get('wood', 'wood_d')
    steel = d.get('steel', 'steel')
    mz = d.get('muzzle_z', -11.4)
    # --- action body
    m.bar(0.4, 8.0, 6.4, 9.75, 2.4, steel, c=0.35)
    m.plate(6.6, 8.6, 6.9, 9.9, 2.0, steel, rh=(1.6, 1.2), rl=(0.5, 0.5))                    # the tang
    for s in (-1, 1):
        m.drum(s * 1.2, s * 1.34, 8.2, 2.4, 0.5, 'steel_d', body)                            # side lock plates
        m.pin(5.2, 7.6, 0.16, half=1.2, mat='steel_l')
    lv = 'lever'
    m.beam(3.7, 9.9, 6.3, 9.95, 0.2, 0.36, 'steel_d', lv)
    m.box(-0.3, 9.75, 5.9, 0.3, 10.1, 6.5, 'steel_d', bone=lv)
    # --- barrels and forend (the part that breaks open)
    r = 0.62
    for s in (-1, 1):
        m.tube(mz, 3.0, by, r, d.get('barrel', 'steel_d'), fp, x=s * 0.6)
        m.cbox(s * 0.6, by, mz - 0.01, 0.8, 0.8, 0.02, 'bore', bone=fp)
    m.box(-0.14, by + r - 0.1, mz + 0.2, 0.14, by + r + 0.12, 2.6, 'steel', bone=fp)         # top rib
    m.box(-0.14, by - r - 0.12, mz + 0.4, 0.14, by - r + 0.1, 0.0, 'steel', bone=fp)
    m.bar(-0.2, 3.0, 7.3, 8.6, 1.9, steel, fp, cb=0.3)                                       # the lump
    m.bar(-9.6, -0.2, 7.3, 8.75, 1.9, wood, fp, cb=0.55)                                     # forend
    m.bar(-8.6, -1.4, 7.2, 7.9, 1.5, wood, fp, cb=0.3)
    m.box(-0.5, 7.15, -5.6, 0.5, 7.3, -4.6, 'steel_d', bone=fp)                              # forend latch
    m.box(-0.6, 8.55, 2.9, 0.6, 9.1, 3.08, 'bare_d', bone='ejector')
    m.box(-0.1, by + r + 0.1, mz + 0.5, 0.1, 10.32, mz + 0.9, 'brass', bone=m.bone('ta_sight_bead', fp))   # bead
    aim(m, 10.32)
    m.move('muzzle_pos', [0, 9.125, mz])
    m.move('muzzle_flash', [0, 9.125, mz - 1.6])
    # --- triggers and guard
    m.path([(3.7, 6.4), (3.9, 5.2), (4.5, 4.9), (6.4, 4.9), (6.9, 5.4), (6.9, 6.4)], 0.14, 0.6, 'steel_d', body)
    for z in (4.7, 5.6):
        m.beam(z + 0.2, 6.4, z - 0.1, 5.5, 0.2, 0.2, 'steel_d', body, x=0.12 if z < 5 else -0.12)
    # --- grip: the stock cut down to a pistol grip
    st = fn_bone(m, 'stock_default')
    f = m.frame(st, 8.3, 8.3, 38, name='ta_grip')
    m.post(3.0, 9.2, 7.0, 9.5, 1.7, wood, f, c=0.5)
    m.post(2.7, 3.2, 6.9, 9.6, 1.6, d.get('cap', 'steel_d'), f, c=0.45)
    if d.get('tape'):
        for y in (4.2, 5.2, 6.2):
            m.post(y, y + 0.7, 6.95, 9.55, 1.78, 'tape', f, c=0.5)
    else:
        for s in (-1, 1):
            m.box(s * 0.85, 4.2, 7.5, s * 0.875, 7.4, 9.0, 'grip', bone=f)
    # --- shells in the chambers
    for s, bn in ((1, 'bullet_1'), (-1, 'bullet_2')):
        if m.has(bn):
            P.cartridge(m, bn, [s * 0.6 - 0.45, by - 0.45, 0.5, s * 0.6 + 0.45, by + 0.45, 3.1], kind='shell')
    # --- the gun's own touches
    if d.get('wire'):           # wire and a hose clamp holding it together
        for z in (-7.4, -3.0):
            m.bar(z, z + 0.3, 7.25, by + r + 0.06, 2.56, 'steel_l', fp, c=0.6)
        m.bar(-5.4, -5.0, 7.25, by + r + 0.06, 2.56, 'tape', fp, c=0.6)
    if d.get('fire'):           # a heat shield over the barrels, glowing through its slots
        m.bar(-9.4, 1.6, by + 0.2, by + r + 0.2, 2.6, 'accent_d', fp, ct=0.5)
        g = m.glow_bone(fp)
        for z in np.arange(-8.8, 0.8, 1.5):
            m.box(-0.8, by + r + 0.2, z, 0.8, by + r + 0.225, z + 0.8, 'glow', bone=g)
            for s in (-1, 1):
                m.box(s * 1.3, by + 0.3, z, s * 1.325, by + 0.6, z + 0.8, 'glow_d', bone=g)
        for s in (-1, 1):
            m.cbox(s * 0.6, by, mz - 0.03, 0.5, 0.5, 0.03, 'glow', bone=g)



# ================================================================================================ pistols (deagle, m1911)
PISTOL_BASES = {
    # slide: z0, z1, y0, y1; frame front; grip: front z at top, top y, bottom y; magazine z0, z1, top, bottom
    'deagle': dict(by=5.875, slide=(-1.5, 9.0, 4.65, 6.55), fixed=(-3.0, 3.0), frame0=-3.0, grip=(5.6, 4.5, -0.3), mag=(5.3, 8.4, 5.3, -0.5),
                   trig=4.9, slide_bone='slide2', hammer=(9.3, 4.9), sy=6.812, w=1.6, stop='release', scope=(6.425, 1.0)),
    'm1911': dict(by=5.5, slide=(-6.1, 3.2, 4.4, 5.98), fixed=None, frame0=-3.9, grip=(0.5, 4.4, -0.1), mag=(0.3, 3.6, 4.9, -0.3),
                  trig=0.1, slide_bone='slide', hammer=(3.4, 4.9), sy=6.175, w=1.2, stop='hold_release', scope=None),
}


def build_pistol(m, B, d):
    """Self-loading pistol. The slide (and everything on it) rides in the base's slide bone."""
    A = PISTOL_BASES[B.name]
    by, w = A['by'], A['w']
    body = setup(m, B)
    sl = A['slide_bone']
    smat = d.get('slide', 'steel')
    fmat = d.get('frame', 'steel_d')
    gmat = d.get('grip', 'grip')
    z0, z1, y0, y1 = A['slide']
    gz, gy, gb = A['grip']
    sy = A['sy']
    # --- frame: dust cover, trigger area, grip
    m.bar(A['frame0'], z1 - 0.2, gy - 0.5, y0, w * 0.86, fmat, cb=0.2)
    f = m.frame(body, gz + 1.8, gy, 14, name='ta_grip')
    depth = 3.5 if B.name == 'deagle' else 3.3
    m.post(gb, gy + 0.2, gz, gz + depth, w * 0.8, fmat, f, c=0.3)
    for s in (-1, 1):
        m.box(s * w * 0.4, gb + 0.5, gz + 0.45, s * (w * 0.4 + 0.12), gy - 0.4, gz + depth - 0.4, gmat, bone=f)   # grip panels
        m.drum(s * (w * 0.4 + 0.1), s * (w * 0.4 + 0.15), gy - 1.0, gz + depth / 2, 0.14, 'steel_l', f)
        m.drum(s * (w * 0.4 + 0.1), s * (w * 0.4 + 0.15), gb + 1.1, gz + depth / 2, 0.14, 'steel_l', f)
    m.plate(z1 - 1.0, z1 + 0.5, gy - 0.6, y0 + 0.3, w * 0.5, fmat, rl=(1.0, 0.7), rh=(0.3, 0.2))    # beavertail
    P.trigger(m, A['trig'] - 1.9, gy - 0.45, guard=2.9, drop=1.55, bone=body, w=w * 0.42, style='round' if not d.get('square') else 'square')
    m.box(w * 0.43, gy - 0.25, A['trig'] + 0.2, w * 0.43 + 0.12, gy + 0.2, A['trig'] + 1.8, 'steel_d', bone=A['stop'])   # slide stop
    m.drum(-w * 0.43 - 0.1, w * 0.43 + 0.1, gy - 1.15, A['trig'] + 0.75, 0.2, 'steel_d', body)       # magazine button
    hz, hy = A['hammer']
    m.plate(hz - 0.5, hz + 0.6, hy - 0.5, hy + 0.75, 0.36, 'steel_d', 'hammer', rh=(0.5, 0.5), fh=(0.2, 0.3))
    # --- barrel and slide
    br = 0.36
    if A['fixed']:              # the barrel block stays put ahead of the slide
        a, b = A['fixed']
        m.bar(a, b, y0, y1, w, smat, c=0.0, ct=0.36)
        m.bar(a, b, y0 - 0.5, y0, w * 0.75, fmat)
        m.rail(a + 1.0, b + 0.2, y0 - 0.5 - 0.0, 'steel_d', flip=True, w=0.9)
        m.cbox(0, by, a - 0.01, 0.56, 0.56, 0.02, 'bore')
        m.box(-0.3, y1 - 0.02, a + 0.6, 0.3, y1 + 0.1, b - 0.3, 'steel_d')                   # sight rib
        m.bar(b, z1, y0, y1, w, smat, sl, ct=0.36)
        for i in range(5):
            for s in (-1, 1):
                m.box(s * w / 2, y0 + 0.3, z1 - 2.4 + i * 0.42, s * (w / 2 + 0.03), y1 - 0.5, z1 - 2.2 + i * 0.42, 'steel_d', bone=sl)
        P.ejection_port(m, b + 0.5, b + 2.3, by - 0.1, y1 - 0.2, -w / 2, bone=sl)
        fs = m.bone('ta_sight_front', body)
        P.post_sight(m, a + 0.5, y1, sy, fs, 'pistol', glow=d.get('dot'))
    else:
        m.bar(z0, z1, y0, y1, w, smat, sl, ct=0.34)
        m.tube(z0 - 0.15, z0 + 0.5, by - 0.15, br, 'bare_d', body)                           # muzzle end of the barrel
        m.cbox(0, by - 0.15, z0 - 0.16, 0.4, 0.4, 0.02, 'bore')
        m.tube(z0 - 0.05, z0 + 0.4, y0 + 0.25, 0.22, 'steel_d', sl)                          # recoil spring plug
        for i in range(5):
            for s in (-1, 1):
                m.box(s * w / 2, y0 + 0.25, z1 - 2.4 + i * 0.42, s * (w / 2 + 0.03), y1 - 0.45, z1 - 2.2 + i * 0.42, 'steel_d', bone=sl)
        P.ejection_port(m, z1 - 5.0, z1 - 3.3, by - 0.2, y1 - 0.25, -w / 2, bone=sl)
        fs = m.bone('ta_sight_front', sl)
        P.post_sight(m, z0 + 0.6, y1, sy, fs, 'pistol', glow=d.get('dot'))
        m.box(-w * 0.43 - 0.1, gy - 0.3, z1 - 0.9, -w * 0.43, gy + 0.3, z1 - 0.1, 'steel_d')   # thumb safety (right)
        m.box(w * 0.43, gy - 0.3, z1 - 0.9, w * 0.43 + 0.1, gy + 0.3, z1 - 0.1, 'steel_d')
    rs = m.bone('ta_sight_rear', sl)
    P.notch_sight(m, z1 - 0.7, y1, sy, rs, 'block', half=w * 0.36, gap=0.11)
    aim(m, sy)
    if A['scope']:
        m.move('scope_pos', [0, A['scope'][0] + 0.25, A['scope'][1]])
        mt = fn_bone(m, 'mount')
        m.rail(A['fixed'][0] + 0.6, A['fixed'][1] - 0.2, A['scope'][0] + 0.25, 'steel_d', mt, w=0.9)
    # --- muzzle
    mz = z0 if not A['fixed'] else A['fixed'][0]
    m.move('muzzle_pos', [0, by, mz])
    end = mz
    if d.get('comp'):
        mzb = fn_bone(m, 'muzzle_default')
        end = P.muzzle(m, 'comp', mz, by - 0.1, 0.42, mzb, mat=d.get('comp_mat', smat))
    m.move('muzzle_flash', [0, by, end - 1.0])
    # --- magazine
    a, b, top, bot = A['mag']

    def mag(bone, lv):
        fr = m.frame(bone, (a + b) / 2, top, 14, name=f'ta_mag_{bone}')
        m.post(bot - 1.1 * lv, top, a + 0.1, b - 0.1, w * 0.55, 'steel_l', fr, c=0.12)
        m.box(-w * 0.34, bot - 1.1 * lv - 0.3, a - 0.15, w * 0.34, bot - 1.1 * lv + 0.05, b + 0.2,
              ('steel_d', 'tape', 'fde', 'red')[lv], bone=fr)
    mag_levels(m, mag)
    P.rounds(m, B, kind='pistol')
    # --- the gun's own touches
    g = m.glow_bone(sl)
    if d.get('ports'):          # lightening cuts in the slide showing the barrel
        a2 = (A['fixed'][1] + 2.8) if A['fixed'] else z0 + 1.2
        for i in range(3):
            for s in (-1, 1):
                m.box(s * w / 2, by - 0.05, a2 + i * 0.9, s * (w / 2 + 0.03), by + 0.4, a2 + 0.55 + i * 0.9, d.get('port_mat', 'bore'),
                      bone=g if d.get('port_mat', 'bore').startswith('glow') else sl)
    if d.get('inlay'):          # a line of inlay along the slide
        for s in (-1, 1):
            m.box(s * w / 2, y0 + 0.12, (A['fixed'][1] if A['fixed'] else z0) + 0.4, s * (w / 2 + 0.03), y0 + 0.24, z1 - 2.8, d['inlay'],
                  bone=g if d['inlay'].startswith('glow') else sl)
    if d.get('sun'):            # a sunburst medallion in each grip panel
        gg = m.glow_bone(f)
        for s in (-1, 1):
            m.drum(s * (w * 0.4 + 0.12), s * (w * 0.4 + 0.17), (gy + gb) / 2, gz + depth / 2, 0.5, 'gold', f)
            m.drum(s * (w * 0.4 + 0.17), s * (w * 0.4 + 0.2), (gy + gb) / 2, gz + depth / 2, 0.24, 'glow', gg)


# ================================================================================================ SMG: Vector pattern (vector45)
def build_vector(m, B, d):
    """Compact SMG whose bolt drops into a housing ahead of the trigger: a deep lower body, a flat railed top."""
    by, ry = 11.25, 13.812
    body = setup(m, B)
    fur = d.get('fur', 'poly')
    mz = d.get('muzzle_z', -11.5)
    # --- upper and the deep lower
    m.bar(-10.3, 4.8, 11.5, ry - 0.42, 1.44, 'steel', ct=0.3)
    m.rail(-10.2, 4.8, ry, 'steel_d')
    m.plate(-10.5, 0.9, 5.9, 11.6, 1.6, fur, fl=(3.4, 4.2), rl=(0.6, 0.6))                   # the recoil housing
    m.plate(-10.5, -5.6, 9.9, 11.6, 1.66, fur, fl=(0.5, 0.5))
    m.rail(-10.3, -5.8, 9.88, 'steel_d', flip=True, w=1.0)
    m.move('grip_pos', [0, 9.4, -8.0])
    for z, y in ((-7.3, 12.8), (-0.55, 12.75), (-1.1, 6.5), (1.4, 6.5), (-7.3, 11.0), (-9.5, 11.0)):
        m.pin(z, y, 0.2, half=0.8 if y < 12 else 0.72, mat='steel_l')
    P.ejection_port(m, -5.6, -3.2, 11.6, 12.5, -0.72)
    for s in (-1, 1):
        m.box(s * 0.8, 7.0, -4.6, s * 0.825, 9.4, -2.0, 'poly_l' if fur == 'poly' else 'steel_d')    # housing panel
    # --- grip (part of the lower), trigger
    f = m.frame(body, 2.9, 11.4, 18, name='ta_grip')
    m.post(6.2, 11.6, 1.5, 4.5, 1.3, fur, f, c=0.3)
    for s in (-1, 1):
        m.box(s * 0.65, 6.9, 1.9, s * 0.68, 10.2, 4.1, 'grip', bone=f)
    m.plate(3.6, 5.6, 11.2, 12.6, 1.3, fur, rh=(1.4, 0.9))                                   # web to the stock hinge
    P.trigger(m, -1.9, 11.3, guard=3.2, drop=1.6, bone=body, w=0.6)
    for s in (-1, 1):
        m.drum(s * 0.72, s * 1.0, 12.65, 2.35, 0.3, 'steel_d', body)                         # safety
        m.box(s * 0.74, 12.8, -3.0, s * 0.98, 13.1, -1.2, 'steel_d', bone='selector')
    m.box(0.8, 11.0, -5.4, 1.2, 11.45, -3.7, 'steel_d', bone='release')                      # bolt release
    # --- charging handle (left, folds flat)
    m.box(0.72, 11.85, -8.6, 0.95, 12.15, -6.3, 'steel_d', bone='fix')
    m.box(0.72, 11.6, -6.4, 1.5, 12.1, -5.9, 'steel_d', bone='fix')
    m.box(-0.74, 11.7, -5.5, -0.5, 12.4, -3.3, 'bare_d', bone='bolt_cover')
    # --- barrel
    m.tube(mz, -10.3, by, 0.36, 'steel_d')
    m.bar(-10.6, -10.2, 10.7, 13.4, 1.5, 'steel_d', c=0.3)
    mzb = fn_bone(m, 'muzzle_default')
    end = P.muzzle(m, d.get('muzzle', 'crown'), mz, by, 0.38, mzb)
    m.move('muzzle_pos', [0, by, mz])
    m.move('muzzle_flash', [0, by, end - 1.0])
    # --- sights
    sy = 15.0
    sight = fn_bone(m, 'sight', body)
    P.post_sight(m, -9.2, ry, sy, sight, 'flip', glow=d.get('dot'))
    P.notch_sight(m, 3.6, ry, sy, sight, 'flip')
    fold = fn_bone(m, 'sight_folded', body)
    P.folded(m, -9.2, ry, fold, toward=1)
    P.folded(m, 3.6, ry, fold, toward=-1)
    aim(m, sy)
    m.move('scope_pos', [0, ry, -2.0])
    # --- stock
    st = fn_bone(m, 'stock_default')
    m.plate(4.8, 6.4, 11.0, 13.3, 1.5, 'steel_d', st)
    if d.get('stock', 'fold') == 'fold':
        m.plate(6.4, 15.4, 8.4, 13.2, 1.2, fur, st, fl=(6.4, 2.8), rh=(0.4, 0.3))
        m.plate(8.4, 13.6, 10.2, 12.2, 1.26, 'bore', st, fl=(1.6, 1.0), rh=(0.5, 0.5), rl=(0.5, 0.5), fh=(0.5, 0.5))
        m.box(-0.62, 8.3, 15.4, 0.62, 13.25, 15.7, 'rubber', bone=st)
    else:
        P.stock_skeleton(m, 6.4, 13.2, st, 'steel', ln=8.6, drop=4.8)
    # --- magazine
    def mag(bone, lv):
        P.mag_box(m, bone, -5.35, -1.8, 11.3, (5.6, 2.6, 1.2, 0.2)[lv] - d.get('mag_long', 0.0) * (lv == 0), w=1.16, mat='steel',
                  ribs=1 + lv // 2, c=0.2)
        if lv:
            m.box(-0.62, 6.4, -5.35, 0.62, 7.0, -1.8, ('tape', 'fde', 'red')[lv - 1], bone=bone)
    mag_levels(m, mag)
    P.rounds(m, B, kind='pistol')
    # --- the gun's own touches
    g = m.glow_bone(body)
    if d.get('coils'):          # induction coils round the barrel shroud, a capacitor in the housing
        m.tube(mz + 0.3, -10.6, by, 0.6, 'steel', body)
        for z in np.arange(mz + 0.5, -10.9, 0.7):
            m.tube(z, z + 0.4, by, 0.72, 'copper', body)
        for s in (-1, 1):
            m.box(s * 0.825, 7.3, -4.3, s * 0.85, 9.1, -2.3, 'glow', bone=g)
            m.box(s * 0.72, 12.2, -9.6, s * 0.745, 12.4, -6.2, 'glow_d', bone=g)
    if d.get('void'):           # violet sight line and housing window
        for s in (-1, 1):
            m.box(s * 0.825, 7.6, -4.2, s * 0.85, 8.8, -2.4, 'glow', bone=g)
            m.box(s * 0.72, 12.9, -9.8, s * 0.745, 13.0, 4.2, 'glow_d', bone=g)


# ================================================================================================ SMG: telescoping bolt (uzi)
def build_uzi(m, B, d):
    """Machine pistol with the magazine in the grip, a stamped box receiver and a top cocking knob."""
    by = 8.375
    body = setup(m, B)
    fur = d.get('fur', 'poly')
    mz = d.get('muzzle_z', -10.25)
    m.bar(-6.9, 10.3, 7.1, 9.3, 1.6, 'steel', cb=0.15)                                       # receiver
    m.bar(-5.1, 7.6, 9.3, 9.85, 1.5, 'steel', ct=0.2)                                        # top cover
    for z in (-3.0, 0.2, 3.4):
        for s in (-1, 1):
            m.box(s * 0.8, 7.7, z, s * 0.825, 8.7, z + 2.4, 'steel_d')                       # stiffening pressings
    P.ejection_port(m, 0.8, 3.6, 8.3, 9.2, -0.8)
    m.box(-0.85, 8.38, 1.0, -0.3, 9.12, 3.4, 'bare_d', bone='bolt')
    m.box(-0.14, 9.84, -3.8, 0.14, 9.9, -0.4, 'bore')
    m.bar(-2.6, -1.2, 9.85, 10.5, 1.0, 'steel_d', 'pull', ct=0.2)                            # cocking knob
    m.box(-0.14, 10.2, -2.6, 0.14, 10.52, -1.2, 'bore', bone='pull')                         # sight channel through it
    for z, y in ((-5.6, 7.5), (1.4, 7.5), (4.2, 7.5), (9.4, 8.2)):
        m.pin(z, y, 0.18, half=0.8, mat='steel_l')
    # --- barrel and its nut
    m.tube(mz, -6.9, by, 0.34, 'steel_d')
    m.tube(-8.2, -6.9, by, 0.66, 'steel')
    for z in (-8.0, -7.6, -7.2):
        m.tube(z, z + 0.16, by, 0.72, 'steel_d')
    mzb = fn_bone(m, 'muzzle_default')
    end = P.muzzle(m, d.get('muzzle', 'crown'), mz, by, 0.36, mzb)
    m.move('muzzle_pos', [0, by, mz])
    m.move('muzzle_flash', [0, by, end - 1.0])
    # --- forend
    m.bar(-6.5, -0.9, 6.9, 8.9, 2.1, fur, c=0.4)
    for i in range(4):
        m.bar(-6.0 + i * 1.3, -5.4 + i * 1.3, 6.85, 8.95, 2.18, fur, c=0.42)
    # --- grip (magazine well), trigger, grip safety
    m.post(2.5, 7.2, 1.6, 4.7, 1.56, 'steel', c=0.2)
    for s in (-1, 1):
        m.box(s * 0.78, 2.9, 1.9, s * 0.9, 6.6, 4.4, fur if fur != 'poly' else 'grip')
    m.box(-0.3, 3.4, 4.7, 0.3, 6.6, 5.0, 'steel_d')                                          # grip safety
    P.trigger(m, -0.9, 7.1, guard=2.6, drop=1.9, bone=body, w=0.6, style='square')
    m.box(0.78, 6.9, 1.7, 0.95, 7.2, 2.9, 'steel_d')                                         # selector
    m.box(0.7, 2.5, 2.5, 0.86, 3.4, 3.2, 'steel_d', bone='mag_release')
    # --- sights: guarded front post, guarded rear
    sy = 10.606
    fs = m.bone('ta_sight_front', body)
    for s in (-1, 1):
        m.plate(-6.5, -5.1, 9.3, sy + 0.25, 0.14, 'steel', fs, x=s * 0.45, fh=(0.5, 0.5), rh=(0.5, 0.5))
    m.box(-0.07, 9.3, -5.9, 0.07, sy, -5.75, 'steel_d', bone=fs)
    rs = m.bone('ta_sight_rear', body)
    for s in (-1, 1):
        m.plate(7.6, 9.4, 9.3, sy + 0.3, 0.14, 'steel', rs, x=s * 0.6, fh=(0.5, 0.5), rh=(0.5, 0.5))
    P.notch_sight(m, 8.5, 9.3, sy, rs, 'block', half=0.4)
    aim(m, sy)
    mt = 'mount'
    m.rail(2.2, 7.4, 10.312, 'steel_d', mt)
    m.move('scope_pos', [0, 10.312, 5.0])
    # --- stock: folding steel
    st = fn_bone(m, 'stock_default')
    m.plate(9.8, 10.6, 7.0, 8.6, 1.3, 'steel_d', st)
    for s in (-1, 1):
        m.beam(10.4, 8.0, 18.2, 7.4, 0.3, 0.26, 'steel', st, x=s * 0.55)
        m.beam(10.4, 7.3, 18.2, 4.6, 0.3, 0.26, 'steel', st, x=s * 0.55)
    m.plate(18.2, 18.7, 4.2, 8.0, 1.5, 'steel_d', st, rh=0.15, rl=0.15)
    # --- magazine
    def mag(bone, lv):
        P.mag_box(m, bone, 1.9, 4.4, 8.3, (-0.6, -2.0, -3.0, -4.0)[lv] - d.get('mag_long', 0.0), w=1.1, mat='steel', ribs=0, c=0.15)
        if lv:
            m.box(-0.58, 0.0, 1.9, 0.58, 0.6, 4.4, ('tape', 'fde', 'red')[lv - 1], bone=bone)
    mag_levels(m, mag)
    P.rounds(m, B, kind='pistol')
    if d.get('stripes'):
        for z in (-5.3, -4.0):
            m.bar(z, z + 0.5, 6.84, 8.96, 2.2, 'hazard' if d['stripes'] == 'hazard' else d['stripes'], c=0.43)


# ================================================================================================ SMG: polymer carbine (ump45)
def build_ump(m, B, d):
    """Polymer-bodied .45 SMG: boxy upper with integral sights, straight magazine, side-folding stock."""
    by, ry = 10.5, 13.119
    body = setup(m, B)
    fur = d.get('fur', 'poly')
    mz = d.get('muzzle_z', -10.56)
    m.bar(-9.4, 11.2, 9.3, 12.7, 1.9, fur, ct=0.5, cb=0.2)                                   # upper
    m.bar(-9.4, -3.6, 8.7, 9.4, 1.5, fur, cb=0.2)
    m.rail(-0.9, 7.0, ry, 'steel_d')
    m.rail(-8.9, -3.8, 8.68, 'steel_d', flip=True)
    for s in (-1, 1):
        m.side_rail(-9.2, -4.2, 10.3, s * 0.95, s)
    m.move('grip_pos', [0, 8.22, -6.3])
    P.ejection_port(m, -1.6, 1.8, 10.3, 11.4, -0.95)
    m.box(-1.0, 10.4, -1.4, -0.4, 11.3, 1.6, 'bare_d', bone='ump45_bolt')
    m.box(0.95, 11.85, -8.4, 0.98, 12.25, -2.0, 'bore')                                      # charging handle slot (left)
    ch = 'ump45_charge_handle'
    m.drum(0.9, 1.9, 12.05, -7.6, 0.24, 'steel_d', ch)
    m.drum(1.6, 2.0, 12.05, -7.6, 0.34, 'poly_l', ch)
    for z, y in ((-8.6, 9.9), (2.6, 9.7), (9.8, 9.9), (9.8, 11.9)):
        m.pin(z, y, 0.2, half=0.95, mat='steel_l')
    # --- lower: magazine well, grip, trigger
    m.bar(-2.0, 10.0, 8.2, 9.4, 1.7, fur, cb=0.15)
    m.post(6.3, 8.4, -2.4, 1.2, 1.76, fur, c=0.2)
    P.pistol_grip(m, body, 5.9, 8.3, h=5.2, depth=2.6, w=1.4, tilt=14, mat=fur, style='ergo')
    P.trigger(m, 2.4, 8.25, guard=3.3, drop=1.6, bone=body, w=0.64)
    for s in (-1, 1):
        m.drum(s * 0.85, s * 1.1, 8.8, 6.3, 0.3, 'steel_d', 'ump45_safety')
    m.box(0.88, 8.7, 5.4, 1.06, 8.9, 6.3, 'steel_d', bone='ump45_safety')
    m.box(-0.6, 6.3, 1.2, 0.6, 7.6, 1.55, 'steel_d', bone='mag_release')
    m.plate(1.2, 1.85, 8.5, 10.4, 0.2, 'steel_d', 'bolt_release', x=1.0)
    # --- barrel
    m.tube(mz, -9.4, by, 0.4, 'steel_d')
    m.tube(-9.8, -9.4, by, 0.62, 'steel')
    mzb = fn_bone(m, 'muzzle_default')
    end = P.muzzle(m, d.get('muzzle', 'crown'), mz, by, 0.42, mzb)
    m.move('muzzle_pos', [0, by, mz])
    m.move('muzzle_flash', [0, by, end - 1.0])
    # --- sights: built into the upper
    sy = 13.65 + 0.25
    fs = m.bone('ta_sight_front', body)
    for s in (-1, 1):
        m.plate(-9.2, -7.8, 12.7, sy + 0.25, 0.16, fur, fs, x=s * 0.45, fh=(0.6, 0.6), rh=(0.4, 0.4))
    m.box(-0.07, 12.7, -8.6, 0.07, sy, -8.45, 'steel_d', bone=fs)
    sight = fn_bone(m, 'sight', body)
    P.notch_sight(m, 8.6, 12.7, sy, sight, 'tower', half=0.5)
    aim(m, sy)
    m.move('scope_pos', [0, ry, 3.6])
    # --- stock
    st = fn_bone(m, 'stock_default')
    P.stock_folding(m, 11.2, 12.6, st, fur, ln=10.6, drop=6.2)
    # --- magazine: long and straight
    def mag(bone, lv):
        P.mag_box(m, bone, -2.3, 1.1, 10.2, 1.0 - 1.4 * lv, w=1.3, mat='steel', ribs=2, c=0.2)
        for s in (-1, 1):
            m.box(s * 0.65, 2.0 - 1.4 * lv, -1.0, s * 0.675, 6.0, -0.2, 'bore', bone=bone)   # witness slot
        if lv:
            m.box(-0.7, 2.2, -2.3, 0.7, 2.8, 1.1, ('tape', 'fde', 'red')[lv - 1], bone=bone)
    mag_levels(m, mag)
    P.rounds(m, B, kind='pistol')
    if d.get('coils'):          # a capacitor pack on the left, windings on the barrel
        g = m.glow_bone(body)
        for z in np.arange(mz + 0.4, -9.9, 0.7):
            m.tube(z, z + 0.4, by, 0.7, 'copper', body)
        m.bar(2.6, 8.6, 10.0, 11.8, 0.5, 'steel_d', body, x=1.2, c=0.15)
        for z in (3.2, 5.0, 6.8):
            m.box(1.45, 10.3, z, 1.475, 11.5, z + 1.2, 'glow', bone=g)
        m.box(-0.975, 12.0, -8.6, -0.95, 12.15, 9.6, 'glow_d', bone=g)


# ================================================================================================ grenade launcher (m320)
def build_launcher(m, B, d):
    """Single-shot 40 mm launcher: the barrel (in `chamber`) swings out to the side to load; a telescoping stock."""
    by = 9.95
    body = setup(m, B)
    fur = d.get('fur', 'poly')
    ch = 'chamber'
    r = d.get('r', 1.15)
    mz = d.get('muzzle_z', -8.6)
    # --- frame over and behind the barrel
    m.bar(-7.8, 4.8, 11.1, 11.9, 2.2, 'steel', ct=0.3)
    m.rail(-7.2, 3.6, 12.3, 'steel_d')
    m.bar(2.4, 4.8, 8.4, 11.2, 2.4, 'steel', c=0.4)                                          # breech face
    m.bar(-1.6, 3.8, 7.6, 8.7, 1.5, 'steel', cb=0.2)
    for z, y in ((3.6, 9.2), (3.6, 10.6), (-7.0, 11.5)):
        m.pin(z, y, 0.2, half=1.2 if z > 0 else 1.1, mat='steel_l')
    # --- barrel
    m.tube(mz, 2.4, by, r, d.get('tube', 'steel_d'), ch)
    for z in (mz, -4.0, 0.6):
        m.tube(z, z + 0.5, by, r + 0.1, 'steel', ch)
    m.cbox(0, by, mz - 0.01, r * 1.5, r * 1.5, 0.02, 'bore', bone=ch)
    for i in range(5):
        z = -3.2 + i * 0.7
        m.tube(z, z + 0.3, by, r + 0.06, 'steel', ch)                                        # grip ribs
    m.move('muzzle_pos', [0, by, mz])
    m.move('muzzle_flash', [0, by, mz - 1.5])
    # --- the round
    if m.has('head'):
        m.tube(-3.0, -1.0, by, 0.86, d.get('shell', 'gold'), 'head')
        m.tube(-3.4, -3.0, by, 0.6, d.get('shell', 'gold'), 'head')
    if m.has('case'):
        m.tube(-1.0, 2.0, by, 0.9, 'od', 'case')
        m.tube(1.7, 2.0, by, 0.96, 'brass', 'case')
    # --- foregrip
    m.bar(-8.0, -3.0, 7.3, 8.3, 1.0, 'steel', c=0.2)
    f = m.frame(body, -6.1, 7.4, -6, name='ta_foregrip')
    m.post(3.7, 7.4, -6.9, -5.3, 1.1, fur, f, c=0.3)
    for y in (4.4, 5.2, 6.0):
        m.post(y, y + 0.3, -6.95, -5.25, 1.18, fur, f, c=0.32)
    # --- grip and trigger
    P.pistol_grip(m, body, 0.4, 7.7, h=4.2, depth=2.6, w=1.4, tilt=14, mat=fur, style='ergo')
    P.trigger(m, -2.6, 7.65, guard=3.0, drop=1.9, bone=body, w=0.7, style='square')
    m.box(-0.9, 8.5, 2.7, 0.9, 9.5, 3.3, 'steel_d', bone='safety')
    m.box(-0.3, 7.5, -1.8, 0.3, 8.1, -1.0, 'steel_d', bone='mag_release')                     # barrel latch
    # --- stock (slides in and out)
    st = 'stock'
    for s in (-1, 1):
        m.tube(3.0, 11.4, 10.4, 0.26, 'steel', st, x=s * 0.6)
    m.plate(11.4, 12.4, 6.6, 12.2, 1.8, fur, st, rh=0.3, rl=0.3)
    m.box(-0.8, 6.5, 12.4, 0.8, 12.3, 12.6, 'rubber', bone=st)
    # --- leaf sight on the left
    lx = 2.0
    sgt = m.bone('ta_sight', body)
    m.box(1.1, 11.2, -5.4, lx + 0.4, 11.6, -4.2, 'steel_d', bone=sgt)
    m.box(lx - 0.42, 11.6, -5.0, lx - 0.3, 17.0, -4.6, 'steel', bone=sgt)
    m.box(lx + 0.3, 11.6, -5.0, lx + 0.42, 17.0, -4.6, 'steel', bone=sgt)
    for y in (12.6, 13.6, 14.6, 15.6):
        m.box(lx - 0.42, y, -4.95, lx - 0.12, y + 0.12, -4.65, 'steel_d', bone=sgt)
        m.box(lx + 0.12, y, -4.95, lx + 0.42, y + 0.12, -4.65, 'steel_d', bone=sgt)
    m.box(lx - 0.42, 16.9, -5.0, lx + 0.42, 17.1, -4.6, 'steel', bone=sgt)
    # --- the gun's own touches
    if d.get('magma'):          # a ceramic-lined mortar tube, glowing at its vents and mouth
        g = m.glow_bone(ch)
        for z in (-7.4, -6.2, -5.0):
            for a in (0, 180):
                dx = math.cos(math.radians(a)) * (r + 0.02)
                m.cbox(dx, by, z, 0.04, 0.7, 0.6, 'glow', bone=g)
            m.cbox(0, by + r + 0.02, z, 0.7, 0.04, 0.6, 'glow', bone=g)
        m.cbox(0, by, mz - 0.03, r * 1.1, r * 1.1, 0.03, 'glow_d', bone=g)
        m.tube(mz - 0.5, mz, by, r + 0.26, 'accent', ch)


# ================================================================================================ rocket launcher (rpg7)
def build_rocket(m, B, d):
    """Shoulder-fired rocket launcher: tube, wooden heat guard, blast cone, two grips, an optic bracket on the left."""
    ay = 5.45                                     # tube axis
    m.main = 'RPG' if m.has('RPG') else m.main
    body = setup(m, B)
    tube = d.get('tube', 'steel')
    wood = d.get('wood', 'wood')
    r = 1.2
    m.tube(-9.1, 5.0, ay, r, tube)
    m.tube(-9.4, -8.6, ay, r + 0.14, 'steel_d')
    m.tube(5.0, 17.4, ay, r + 0.18, wood)                                                    # heat guard
    for z in (5.0, 11.0, 17.0):
        m.tube(z, z + 0.4, ay, r + 0.26, 'steel_d')
    m.tube(17.4, 20.6, ay, r, tube)
    m.tube(20.6, 22.4, ay, r + 0.3, tube)
    m.tube(22.4, 24.2, ay, r + 0.7, tube)                                                    # blast cone
    m.cbox(0, ay, 24.21, 2.4, 2.4, 0.02, 'bore')
    m.cbox(0, ay, -9.41, 1.7, 1.7, 0.02, 'bore')
    # --- grips and trigger group
    f1 = m.frame(body, -1.7, 4.3, 10, name='ta_grip_front')
    m.post(0.0, 4.3, -2.6, -0.9, 1.0, wood, f1, c=0.28)
    m.plate(-4.6, -0.3, 3.9, 4.5, 1.1, 'steel')
    P.trigger(m, -4.4, 3.95, guard=3.0, drop=1.5, bone=body, w=0.6)
    m.plate(-3.6, -2.8, 4.3, 5.1, 0.5, 'steel_d', x=-0.9, fh=0.2)                             # hammer
    f2 = m.frame(body, 3.4, 4.3, 12, name='ta_grip_rear')
    m.post(0.5, 4.3, 2.5, 4.4, 1.0, wood, f2, c=0.28)
    # --- sights: on the left, a folding front post and rear leaf (the eye sits beside the tube)
    sx, sy = 0.875, 8.4125
    sgt = m.bone('ta_sight', body)
    m.box(0.2, 6.3, -8.0, 1.3, 6.8, -6.8, 'steel_d', bone=sgt)
    m.box(sx - 0.07, 6.8, -7.5, sx + 0.07, sy, -7.36, 'steel', bone=sgt)
    m.box(0.2, 6.3, 1.2, 1.4, 6.8, 2.8, 'steel_d', bone=sgt)
    for s in (-1, 1):
        m.box(sx + s * 0.13 - (0.2 if s < 0 else 0), 6.8, 1.9, sx + s * 0.13 + (0.2 if s > 0 else 0), sy + 0.1, 2.1, 'steel', bone=sgt)
    m.box(sx - 0.33, 6.8, 1.9, sx + 0.33, sy - 0.32, 2.1, 'steel', bone=sgt)
    m.box(1.2, 5.0, -3.2, 1.5, 6.4, 2.4, 'steel_d')                                          # optic bracket
    P.sling_loop(m, -6.4, 4.2, 0.0, body)
    P.sling_loop(m, 15.6, 4.1, 0.0, body)
    # --- the rocket
    rk = 'rocket'
    head = d.get('head', 'od')
    m.tube(-10.0, 4.0, ay, 0.5, 'steel_d', rk)                                               # booster
    hb = 'rocket_head' if m.has('rocket_head') else rk
    m.tube(-12.0, -9.5, ay, 0.8, 'steel', hb)
    m.tube(-17.5, -12.0, ay, 1.45, head, hb)
    m.tube(-19.0, -17.5, ay, 1.1, head, hb)
    m.tube(-20.6, -19.0, ay, 0.7, head, hb)
    m.tube(-22.3, -20.6, ay, 0.34, 'steel_l', hb)
    m.tube(-12.6, -12.0, ay, 1.2, 'steel_d', hb)
    if d.get('glow'):
        g = m.glow_bone(hb)
        m.tube(-15.2, -14.6, ay, 1.48, 'glow', g)
        m.tube(-22.5, -22.3, ay, 0.36, 'glow', g)
        g2 = m.glow_bone(body)
        for z in (-7.6, 3.6):
            m.tube(z, z + 0.3, ay, r + 0.03, 'glow_d', g2)
    if d.get('stripes'):
        m.tube(18.0, 19.2, ay, r + 0.03, 'hazard')
    m.move('muzzle_pos', [0, ay, -9.4])
    m.move('muzzle_flash', [0, ay, -11.0])


# ================================================================================================ registry
DESIGNS = {
    'warden': dict(fn=build_ak, wood='wood'),
    'sentinel': dict(fn=build_ar, hg='mlok', muzzle='can', stock='m4', fur='accent', accent_tone=58, hg_z0=-10.9, muzzle_z=-11.4),
    'tempest': dict(fn=build_ar, hg='race', muzzle='brake', stock='skeleton', fur='accent', rec='accent_d', hg_z0=-12.6, muzzle_z=-13.2,
                    cells=True, dot='glow', guard='square', mag_mat='steel', accent_tone=70),
    'starfall': dict(fn=build_scar, fur='accent', upper='accent', muzzle='crown', muzzle_z=-17.6, railgun=True, dot='glow',
                     mats={'accent': ((208, 214, 222), 6, 'flat'), 'accent_d': ((120, 128, 140), 6, 'flat')}, mag_mat='steel_l'),
    'avalanche': dict(fn=build_scar, fur='accent', upper='accent', muzzle='brake', muzzle_z=-15.6, jacket=True, accent_tone=112),
    'viper': dict(fn=build_bullpup, fur='accent', accent_tone=62),
    'homesteader': dict(fn=build_ranch, wood='wood_d'),
    'reaper': dict(fn=build_dmr, fur='accent', muzzle='can', accent_tone=56),
    'longbow': dict(fn=build_bolt, style='sporter', fur='wood_d', muzzle='brake', fluted=True, barrel_r=0.42),
    'glacier': dict(fn=build_bolt, style='chassis', fur='accent', muzzle='crown', cryo=True, accent_tone=150, muzzle_z=-22.5),
    'harbinger': dict(fn=build_amr, fur='accent', accent_tone=58),
    'thunderclap': dict(fn=build_amr, fur='accent', coils=True, fluted=False, dot='glow', accent_tone=84),
    'voidpiercer': dict(fn=build_amr, fur='accent_d', rec='accent', void=True, fluted=False, muzzle='crown', accent_tone=50),
    'goliath': dict(fn=build_amr, fur='accent', accent_tone=70, barrel_r=0.7),
    'bastion': dict(fn=build_lmg, fur='accent', accent_tone=70, box_mat='od'),
    'ironwall': dict(fn=build_lmg, fur='poly', rec='steel', armor=True, box_w=4.4, box_drop=1.2, box_mat='accent', muzzle='brake',
                     barrel_r=0.5, mats={'accent': 'bronze'}),
    'blaze_thrower': dict(fn=build_flamer, accent_tone=92),
    'breacher': dict(fn=build_autoshotgun, fur='accent', mag='drum', muzzle='brake', accent_tone=72),
    'dragonbreath': dict(fn=build_autoshotgun, fur='accent', mag='box', muzzle='threeprong', fire=True, dot='glow', accent_tone=84),
    'rustbucket': dict(fn=build_sawnoff, steel='rust', barrel='steel_l', wood='wood_d', tape=True, wire=True),
    'hellhound': dict(fn=build_sawnoff, steel='steel_d', wood='accent', fire=True, accent_tone=70),
    'judge': dict(fn=build_pistol, slide='steel_l', frame='steel', grip='grip', comp=False, ports=True),
    'sunforge': dict(fn=build_pistol, slide='gold', frame='steel_d', grip='wood_d', comp=True, comp_mat='gold', inlay='glow', sun=True, dot='glow'),
    'soulreaver': dict(fn=build_pistol, slide='bone', frame='steel_d', grip='accent', ports=True, port_mat='glow', inlay='glow_d', dot='glow',
                       accent_tone=70),
    'marshal': dict(fn=build_pistol, slide='steel_l', frame='steel_l', grip='ivory'),
    'ember': dict(fn=build_pistol, slide='accent_d', frame='steel_d', grip='grip', ports=True, port_mat='glow', dot='glow', accent_tone=80),
    'wasp': dict(fn=build_vector, fur='accent', muzzle='comp', stock='wire', mag_long=3.0, accent_tone=84),
    'nightfall': dict(fn=build_vector, fur='accent_d', muzzle='can', void=True, dot='glow', accent_tone=60),
    'stormcaller': dict(fn=build_vector, fur='accent', coils=True, muzzle_z=-14.5, stock='wire', dot='glow', accent_tone=80),
    'hornet': dict(fn=build_uzi, fur='poly', stripes='hazard', mag_long=1.6, muzzle='comp'),
    'bulldog': dict(fn=build_ump, fur='accent', muzzle='brake', accent_tone=78),
    'thumper': dict(fn=build_launcher, fur='accent', accent_tone=74),
    'magma_mortar': dict(fn=build_launcher, fur='poly', tube='accent_d', magma=True, r=1.3, muzzle_z=-10.4, shell='glow', accent_tone=80),
    'worldbreaker': dict(fn=build_rocket, tube='accent_d', wood='wood_d', head='accent', glow=True, stripes=True, accent_tone=84),
    # --- second line
    'mongoose': dict(fn=build_bullpup, fur='fde', muzzle='can', muzzle_z=-13.2),
    'ranger': dict(fn=build_ar, hg='mlok', muzzle='brake', stock='precision', fur='fde', hg_z0=-13.6, muzzle_z=-19.6, gas_z=-11.6,
                   barrel_r=0.42, mag_mat='steel'),
    'anvil': dict(fn=build_lmg, fur='poly', stock='skeleton', muzzle='birdcage', muzzle_z=-17.4, box_mat='steel_l', box_w=3.0),
    'widowmaker': dict(fn=build_bolt, style='chassis', fur='poly_l', muzzle='can', fluted=True, muzzle_z=-20.5, barrel_r=0.42),
    'firebrand': dict(fn=build_dmr, fur='accent', muzzle='brake', fire=True, accent_tone=78),
    'permafrost': dict(fn=build_lmg, fur='accent', frost=True, muzzle='brake', box_mat='accent_l', accent_tone=130),
    'arclight': dict(fn=build_ump, fur='accent', coils=True, muzzle_z=-12.6, accent_tone=70),
    'wraith': dict(fn=build_ar, hg='race', muzzle='threeprong', stock='skeleton', fur='bone', rec='steel_d', hg_z0=-12.0, muzzle_z=-12.8,
                   cells=True, dot='glow', mag_mat='steel'),
    'riftcutter': dict(fn=build_bullpup, fur='accent', rift=True, dot='glow', accent_tone=58),
    'eclipse': dict(fn=build_amr, fur='gold', rec='steel_d', void=True, fluted=False, muzzle='tank', dot='glow', barrel_r=0.7),
    'maelstrom': dict(fn=build_ak, wood='accent', storm=True, muzzle='brake', accent_tone=74),
    'vanguard': dict(fn=build_ar, hg='round', muzzle='birdcage', stock='fixed', fur='accent', accent_tone=52, hg_z0=-11.4, muzzle_z=-21.7,
                     sights='a2', fsb_z=-13.4, gas_z=-12.6, grip='a2', mag_mat='steel'),
}

GLOWS = {
    'sunforge': 'gold', 'nightfall': 'void', 'tempest': 'storm', 'dragonbreath': 'blaze', 'thunderclap': 'storm', 'starfall': 'plasma',
    'worldbreaker': 'red', 'eclipse': 'gold', 'maelstrom': 'plasma', 'firebrand': 'blaze', 'permafrost': 'cryo', 'arclight': 'storm',
    'wraith': 'soul', 'riftcutter': 'ender', 'ember': 'blaze', 'hellhound': 'blaze', 'blaze_thrower': 'blaze', 'magma_mortar': 'blaze', 'glacier': 'cryo',
    'avalanche': 'cryo', 'stormcaller': 'storm', 'soulreaver': 'soul', 'voidpiercer': 'ender',
}


def build(gid, base, theme, skeleton):
    d = DESIGNS[gid]
    pal = S.Palette(theme, glow=ELEMENT_GLOW.get(GLOWS.get(gid, 'blaze')), overrides=d.get('mats'), accent_tone=d.get('accent_tone'))
    m = S.Gun(gid, skeleton, pal)
    B = P.Base(base, skeleton)
    d['fn'](m, B, d)
    return m.build()
