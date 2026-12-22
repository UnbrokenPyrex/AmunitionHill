"""
Designs for TaCZ Tycoon's 29 custom guns. Each one is built from parts by an archetype builder (pistol, SMG, rifle,
LMG, shotgun, sniper, launcher) laid out on the TaCZ skeleton of its base gun, then given its own furniture,
barrel, muzzle, stock, magazine, extras and colours.
"""
import math

import numpy as np

from forge import Model, Palette  # noqa: F401
from geo import bone_transforms

ELEMENT_GLOW = {
    'blaze': ['#d83a00', '#ff9a1a', '#fff3a0'],
    'cryo': ['#3a9ae0', '#9ae4ff', '#f4feff'],
    'storm': ['#e0b000', '#fff060', '#ffffff'],
    'soul': ['#109a9a', '#40f0e0', '#d0fff8'],
    'ender': ['#6a20c0', '#c070ff', '#f4d8ff'],
    'gold': ['#e09000', '#ffd040', '#fff8c0'],
    'void': ['#300060', '#a040ff', '#ffffff'],
    'plasma': ['#0060ff', '#40c0ff', '#e0f8ff'],
    'toxic': ['#40a000', '#a0ff40', '#f0ffc0'],
    'red': ['#a00010', '#ff3040', '#ffd0d0'],
}

ARCHETYPE = {
    'm1911': 'pistol', 'deagle': 'pistol',
    'uzi': 'smg', 'ump45': 'smg', 'vector45': 'smg',
    'm16a4': 'rifle', 'hk416d': 'rifle', 'scar_h': 'rifle', 'mk14': 'rifle', 'sks_tactical': 'rifle', 'qbz_95': 'rifle',
    'rpk': 'lmg', 'm249': 'lmg', 'aa12': 'rifle',
    'db_short': 'breakshotgun',
    'm700': 'sniper', 'm95': 'sniper', 'm107': 'sniper',
    'm320': 'grenade', 'rpg7': 'rocket',
}


class Layout:
    """Where things go, from the base gun's skeleton measurements."""

    def __init__(self, sk):
        self.sk = sk
        bb = sk['body_box']
        self.front, self.back = bb[2], bb[5]
        self.bottom, self.top = bb[1], bb[4]
        self.by = sk['muzzle'][1]
        self.zm = sk['muzzle'][2]
        self.sy = (sk['iron_view'] or [0, self.by + 1.5, 0])[1]
        self.ry = sk['scope_pos'][1] if sk.get('scope_pos') else (self.by + self.sy) / 2 + 0.3
        # the line of sight: TaCZ puts the aiming camera on the iron_view bone, looking down its -z (some are offset
        # to the side, canted or pitched, like the RPG-7's side sight or the M320's ladder)
        by_name = {b['name']: b for b in sk['bones']}
        if 'iron_view' in by_name:
            tr = bone_transforms(sk['bones'])['iron_view']
            self.eye = tr.apply(np.array([by_name['iron_view']['pivot']], float))[0]
            self.look = tr.m @ np.array([0.0, 0.0, -1.0])
        else:
            self.eye = np.array([0.0, self.sy, self.back + 4.0])
            self.look = np.array([0.0, 0.0, -1.0])
        self.sx = float(self.eye[0])
        # a scope rail whose top would poke above the iron sight line goes in TaCZ's 'mount' bone, which only shows
        # while a scope is fitted
        self.rail_bone = 'mount' if self.ry > self.sy - 0.5 else None
        self.mag = sk.get('mag_box')
        self.shell = sk.get('shell') or [0, self.by + 0.3, (self.zm + self.back) / 2]
        self.length = self.back - self.zm
        anim = set(sk['animated'])
        names = {b['name'] for b in sk['bones']}
        self.names = names
        self.anim = anim

    def sight_at(self, z):
        """(x, y) of the line of sight at depth z."""
        t = (self.eye[2] - z) / max(1e-6, -self.look[2])
        p = self.eye + t * self.look
        return float(p[0]), float(p[1])

    def find(self, *cands, animated=False):
        for c in cands:
            if c in self.names and (not animated or c in self.anim):
                return c
        return None

    def bolt_bone(self):
        prefer = ('slide', 'slide2', 'bolt', 'bolt2', '416d_bolt', 'm4a1_bolt', 'ump45_bolt', 'vector45_bolt', 'm95_bolt',
                  'striker', 'bullet_and_bolt', 'charge_handle', 'charger', 'pull', 'pull_handle', 'handle', 'bolt_group')
        return self.find(*prefer, animated=True)

    def mag_bones(self):
        """(container that moves on reload, standard mag bone or None, [extended mag bones])"""
        cont = self.sk.get('magazine')
        std = 'mag_standard' if 'mag_standard' in self.names else None
        ext = [n for n in ('mag_extended_1', 'mag_extended_2', 'mag_extended_3') if n in self.names]
        if not std:
            ext = []
        return cont, std, ext


def palette_for(spec):
    return Palette(spec['theme'], glow=ELEMENT_GLOW.get(spec.get('glow', 'blaze')), metal=spec.get('metal'),
                   furniture=spec.get('furniture_colors'))


# ------------------------------------------------------------------------------------------------ shared parts
def muzzle_device(m, L, kind, z_tip, y, r, bone=None):
    """Muzzle devices sit behind the muzzle point (z_tip) so the flash still comes out of their front."""
    bone = bone or (L.find('muzzle_default') or None)
    kw = {'bone': bone} if bone else {}
    if kind == 'brake':
        m.zbar(z_tip, z_tip + 2.2, y, r * 2.8, r * 2.3, 'vent', **kw)
        m.zbar(z_tip - 0.05, z_tip + 0.35, y, r * 3.0, r * 2.5, 'dark', **kw)
        for i in range(3):
            z = z_tip + 0.5 + i * 0.55
            m.box(-r * 1.6, y - r * 0.5, z, r * 1.6, y + r * 0.5, z + 0.25, 'dark', **kw)
    elif kind == 'flash':
        m.tube(z_tip, z_tip + 1.6, y, r * 1.25, 'dark', **kw)
        for a in (0, 90, 180, 270):
            dx, dy = math.cos(math.radians(a)) * r * 0.9, math.sin(math.radians(a)) * r * 0.9
            m.cbox(dx, y + dy, z_tip - 0.25, r * 0.45, r * 0.45, 0.6, 'dark', **kw)
    elif kind == 'can':
        m.tube(z_tip, z_tip + 5.5, y, r * 1.9, 'furniture', **kw)
        m.tube(z_tip - 0.1, z_tip + 0.4, y, r * 2.0, 'dark', **kw)
    elif kind == 'nozzle':
        m.tube(z_tip, z_tip + 1.8, y, r * 1.6, 'brass', **kw)
        m.tube(z_tip - 0.2, z_tip + 0.3, y, r * 1.9, 'dark', **kw)
    elif kind == 'crown':
        m.tube(z_tip, z_tip + 0.9, y, r * 1.3, 'steel', **kw)
        for a in range(0, 360, 60):
            dx, dy = math.cos(math.radians(a)) * r * 1.15, math.sin(math.radians(a)) * r * 1.15
            m.cbox(dx, y + dy, z_tip - 0.3, r * 0.4, r * 0.4, 0.7, 'accent', **kw)
    elif kind == 'bell':
        m.tube(z_tip, z_tip + 0.8, y, r * 2.2, 'accent', **kw)
        m.tube(z_tip + 0.8, z_tip + 2.0, y, r * 1.6, 'accent', **kw)
    elif kind == 'compensator':
        m.zbar(z_tip, z_tip + 1.8, y, r * 2.2, r * 2.2, 'accent', **kw)
        m.box(-r * 0.4, y + r * 1.1, z_tip + 0.3, r * 0.4, y + r * 1.4, z_tip + 1.5, 'dark', **kw)


def iron_sights(m, L, z_front, z_rear, style='post', base_front=None, base_rear=None):
    """Front post and rear aperture with their tops on the sight line, on towers down to the gun (base_* = y of the gun
    surface under them)."""
    bone = 'sight' if 'sight' in L.names else m.bone('sight')
    fx, fy = L.sight_at(z_front)
    rx, ry = L.sight_at(z_rear)
    bf = base_front if base_front is not None else fy - 1.05
    br = base_rear if base_rear is not None else ry - 1.0
    # front: tower + post (tip on the sight line)
    m.box(fx - 0.3, bf, z_front - 0.3, fx + 0.3, fy - 0.7, z_front + 0.3, 'metal', bone=bone)
    m.box(fx - 0.08, fy - 0.75, z_front - 0.1, fx + 0.08, fy - 0.02, z_front + 0.1, 'dark', bone=bone)
    if style == 'hood' or fy - bf > 1.2:
        m.box(fx - 0.4, fy - 0.75, z_front - 0.28, fx - 0.3, fy + 0.12, z_front + 0.28, 'metal', bone=bone)
        m.box(fx + 0.3, fy - 0.75, z_front - 0.28, fx + 0.4, fy + 0.12, z_front + 0.28, 'metal', bone=bone)
    # rear: block + two ears with the notch on the sight line
    m.box(rx - 0.42, br, z_rear - 0.3, rx + 0.42, ry - 0.7, z_rear + 0.3, 'metal', bone=bone)
    # side-mounted sights (launchers): arms out to the towers
    for x, z, base in ((fx, z_front, bf), (rx, z_rear, br)):
        if abs(x) > 0.45:
            x0 = 0.2 if x > 0 else -0.2
            m.box(min(x0, x), base - 0.35, z - 0.22, max(x0, x), base + 0.05, z + 0.22, 'metal', bone=bone)
    for x in (-0.38, 0.22):
        m.box(rx + x, ry - 0.75, z_rear - 0.2, rx + x + 0.16, ry + 0.1, z_rear + 0.2, 'dark', bone=bone)


def magazine(m, L, kind, z0, z1, y_top, y_bot, w, mat='dark', curve=0.0):
    """Builds the standard magazine (and longer copies for extended-mag attachments) in the reload bones."""
    cont, std, ext = L.mag_bones()
    targets = [(std or cont, 1.0)] + [(e, f) for e, f in zip(ext, (1.25, 1.5, 1.9))]
    for bone, f in targets:
        if bone is None:
            bone = m.sk['main']
        h = (y_top - y_bot) * f
        yb = y_top - h
        if kind == 'box':
            m.box(-w / 2, yb, z0, w / 2, y_top, z1, mat, bone=bone)
            m.box(-w / 2 - 0.08, yb - 0.25, z0 - 0.1, w / 2 + 0.08, yb, z1 + 0.15, 'metal', bone=bone)
        elif kind == 'curved':
            n = 4
            seg = h / n
            depth = max(1.2, (z1 - z0) - curve)
            zb = z1 - depth
            for i in range(n):
                ya = y_top - i * seg
                t = i / n
                shift = curve * t * t * 1.6
                m.box(-w / 2, ya - seg - 0.12, zb - shift, w / 2, ya + 0.02, z1 - shift - curve * 0.15 * t, mat, bone=bone,
                      rot=[-curve * 10 * t, 0, 0], pivot=[0, ya, z1 - shift])
            shift = curve * 1.6
            m.box(-w / 2 - 0.08, y_top - h - 0.2, zb - shift - 0.1, w / 2 + 0.08, y_top - h + 0.15, z1 - shift - 0.05, 'metal',
                  bone=bone, rot=[-curve * 10, 0, 0], pivot=[0, y_top - h, z1 - shift])
        elif kind == 'drum':
            zc = (z0 + z1) / 2
            r = max(1.6, (z1 - z0) * 0.75) * (1 + 0.15 * (f - 1))
            m.box(-w / 2, y_top - 1.2, z0, w / 2, y_top, z1, mat, bone=bone)
            m.xtube(-w * 1.1, w * 1.1, y_top - 1.0 - r, zc, r, mat, bone=bone)
            m.xtube(-w * 1.2, -w * 1.0, y_top - 1.0 - r, zc, r * 0.4, 'metal', bone=bone)
        elif kind == 'tank':
            zc = (z0 + z1) / 2
            m.box(-w / 2, y_top - 1.0, z0, w / 2, y_top, z1, 'metal', bone=bone)
            m.ytube(y_top - 1.0 - h * 0.9, y_top - 1.0, 0, zc, max(0.9, (z1 - z0) * 0.55), mat, bone=bone)
        elif kind == 'beltbox':
            m.box(-w, yb, z0, w * 0.9, y_top, z1, mat, bone=bone)
            m.box(-w - 0.1, y_top - 0.4, z0 - 0.1, w + 0.0, y_top, z1 + 0.1, 'metal', bone=bone)
        elif kind == 'cell':
            m.box(-w / 2, yb, z0, w / 2, y_top, z1, 'metal', bone=bone)
            m.box(-w / 2 - 0.05, yb + h * 0.2, z0 + 0.25, w / 2 + 0.05, yb + h * 0.8, z1 - 0.25, 'glass', bone=bone)
        if std is None:
            break  # no extended-mag bones to fill


def stock(m, L, kind, z0, z1, y_top, y_bot, mat='furniture', y_join=None):
    """Stocks taper from the receiver (bottom at y_join) to the butt (bottom at y_bot); y_top is the comb line."""
    if kind == 'none' or z1 - z0 < 0.5:
        return
    yj = y_join if y_join is not None else y_top - 1.6
    n = 4
    pad = 0.55
    zz = [z0 + (z1 - pad - z0) * i / n for i in range(n + 1)]

    def bottom(z):
        t = (z - z0) / max(1e-3, z1 - pad - z0)
        return yj + (y_bot - yj) * (t ** 0.8)
    if kind in ('solid', 'heavy'):
        w = 0.8 if kind == 'solid' else 1.0
        for i in range(n):
            m.box(-w / 2 - 0.05 * i / n, bottom(zz[i + 1]), zz[i], w / 2 + 0.05 * i / n, y_top, zz[i + 1] + 0.02, mat)
        if kind == 'heavy':
            m.box(-0.55, y_top - 0.05, z0 + (z1 - z0) * 0.35, 0.55, y_top + 0.45, z1 - pad - 0.6, 'rubber')
        m.box(-0.55, y_top - 0.25, z0 + 0.4, 0.55, y_top + 0.05, z0 + 0.9, 'metal')  # sling loop
    elif kind == 'skeleton':
        m.box(-0.42, y_top - 0.85, z0, 0.42, y_top, z1 - pad, mat)
        m.box(-0.3, y_top - 0.95, z0 + 0.6, 0.3, y_top - 0.8, z1 - pad - 0.6, 'dark')
        # lower strut, angled from the receiver to the butt
        ang = math.degrees(math.atan2((yj - y_bot), (z1 - pad - z0)))
        ln = math.hypot(z1 - pad - z0, yj - y_bot)
        m.box(-0.36, yj - 0.7, z0, 0.36, yj, z0 + ln, mat, rot=[-ang, 0, 0], pivot=[0, yj, z0])
        m.box(-0.4, y_bot, z1 - pad - 0.7, 0.4, y_top, z1 - pad, mat)
    elif kind == 'tube':
        m.tube(z0, z1 - pad, y_top - 0.5, 0.42, 'metal')
        m.box(-0.35, y_bot, z1 - pad - 0.6, 0.35, y_top - 0.3, z1 - pad, mat)
        m.box(-0.3, yj - 0.6, z0, 0.3, yj, z0 + 1.0, 'metal')
    elif kind == 'thumbhole':
        m.box(-0.42, y_top - 0.75, z0, 0.42, y_top, z1 - pad, mat)
        mid = z0 + (z1 - pad - z0) * 0.42
        for i in range(n):
            if zz[i] >= mid:
                m.box(-0.42, bottom(zz[i + 1]), zz[i], 0.42, y_top - 0.7, zz[i + 1] + 0.02, mat)
        m.box(-0.42, yj - 0.6, z0, 0.42, yj, mid, mat)
        m.box(-0.42, yj - 0.6, mid - 0.6, 0.42, y_top - 0.7, mid, mat)
    # butt pad
    m.box(-0.62, y_bot - 0.1, z1 - pad, 0.62, y_top + 0.08, z1, 'rubber')


def pistol_grip(m, L, z_top_center, y_top, depth, height, mat='furniture', angle=16):
    """A grip hanging from (y_top, z_top_center), raked back by `angle` degrees, with a beavertail and base cap."""
    piv = [0, y_top, z_top_center]
    r = [angle, 0, 0]  # positive x rotation rakes the bottom back towards the stock
    m.box(-0.55, y_top - height, z_top_center - depth / 2, 0.55, y_top, z_top_center + depth / 2, f'{mat}:grip', rot=r, pivot=piv)
    m.box(-0.45, y_top - height * 0.85, z_top_center - depth / 2 - 0.15, 0.45, y_top - 0.3, z_top_center - depth / 2, mat,
          rot=r, pivot=piv)
    m.box(-0.6, y_top - height - 0.15, z_top_center - depth / 2 - 0.05, 0.6, y_top - height + 0.2, z_top_center + depth / 2 + 0.1,
          'metal', rot=r, pivot=piv)
    m.box(-0.5, y_top - 0.35, z_top_center + depth / 2 - 0.1, 0.5, y_top + 0.05, z_top_center + depth / 2 + 0.45, mat)


def trigger_guard(m, L, z0, z1, y_top, drop):
    m.box(-0.12, y_top - drop, z0, 0.12, y_top - drop + 0.2, z1, 'metal')
    m.box(-0.12, y_top - drop, z0, 0.12, y_top, z0 + 0.2, 'metal')
    bone = L.find('trigger', 'Trigger', 'trigger2') or None
    kw = {'bone': bone} if bone else {}
    m.box(-0.07, y_top - drop * 0.75, z0 + (z1 - z0) * 0.45, 0.07, y_top, z0 + (z1 - z0) * 0.45 + 0.18, 'steel', **kw)


# ------------------------------------------------------------------------------------------------ extras
def glow_bone(m, spec):
    return m.bone(f"{spec.get('glow', 'core')}_core{'_illuminated'}")


def extras(m, L, spec, ctx):
    """Themed add-ons: tanks, coils, fins, crystals... ctx has the layout numbers the archetype chose."""
    g = glow_bone(m, spec) if spec.get('glow') else None
    by, zr0, zr1, zh0 = ctx['by'], ctx['zr0'], ctx['zr1'], ctx['zh0']
    top = ctx['top']
    bot = ctx['bot']
    for ex in spec.get('extras', []):
        if ex == 'tank_under':
            # a fuel tank under the handguard with a glowing gauge window
            z0, z1 = zh0 + 0.8, zr0 - 0.4
            if z1 - z0 > 2:
                m.tube(z0, z1, bot - 1.0, 0.95, 'accent')
                m.tube(z0 - 0.3, z0 + 0.2, bot - 1.0, 1.0, 'dark')
                m.tube(z1 - 0.2, z1 + 0.3, bot - 1.0, 1.0, 'dark')
                m.box(-0.98, bot - 1.35, (z0 + z1) / 2 - 1.0, 0.98, bot - 0.65, (z0 + z1) / 2 + 1.0, 'glass', bone=g)
                m.box(-0.15, bot - 0.15, z1 - 0.6, 0.15, by - 0.3, z1 - 0.3, 'copper')
        elif ex == 'tank_back':
            m.ytube(bot - 1.6, top - 0.2, 0, zr1 + 1.0, 1.05, 'accent')
            m.ytube(top - 0.3, top + 0.05, 0, zr1 + 1.0, 0.7, 'dark')
            m.box(-0.2, bot - 0.5, zr1 + 0.2, 0.2, bot + 0.6, zr1 + 1.0, 'copper')
            m.box(-1.07, (bot + top) / 2 - 0.6, zr1 + 0.5, 1.07, (bot + top) / 2 + 0.6, zr1 + 1.5, 'glass', bone=g)
        elif ex == 'pilot':
            # flamethrower pilot light under the muzzle
            m.tube(L.zm + 0.4, L.zm + 2.2, by - 0.95, 0.22, 'brass')
            m.cbox(0, by - 0.95, L.zm + 0.25, 0.3, 0.3, 0.3, 'glow', bone=g)
        elif ex == 'coils':
            n = 5
            z0, z1 = zh0 + 0.6, min(zr0 - 0.6, zh0 + 0.6 + n * 1.1)
            step = (z1 - z0) / n
            for i in range(n):
                z = z0 + i * step
                m.zbar(z, z + step * 0.5, by, 2.3, 2.3, 'copper')
            m.tube(z0 - 0.2, z1, by, 0.55, 'glow', bone=g)
        elif ex == 'fins':
            for i in range(4):
                z = zh0 + 0.8 + i * 0.9
                if z + 0.3 > zr0:
                    break
                m.box(-1.25, by - 0.9, z, 1.25, by + 1.0, z + 0.3, 'steel')
        elif ex == 'crystal':
            z = (zr0 + zr1) / 2
            m.cbox(0.95, by - 0.2, z, 0.5, 1.3, 1.3, 'crystal', bone=g, rot=[45, 0, 0])
            m.cbox(-0.95, by - 0.2, z, 0.5, 1.3, 1.3, 'crystal', bone=g, rot=[45, 0, 0])
        elif ex == 'orb':
            z = zr1 - 1.2
            m.cbox(0, top + 0.6, z, 0.9, 0.9, 0.9, 'crystal', bone=g, rot=[45, 45, 0])
            m.box(-0.5, top - 0.05, z - 0.6, 0.5, top + 0.15, z + 0.6, 'dark')
        elif ex == 'lantern':
            # a caged brazier hanging on a short chain from the barrels
            z = zh0 + 1.6
            hang = by - 1.15
            m.box(-0.08, hang - 0.7, z - 0.08, 0.08, hang, z + 0.08, 'metal')
            m.box(-0.55, hang - 1.9, z - 0.55, 0.55, hang - 0.7, z + 0.55, 'dark')
            m.box(-0.45, hang - 1.8, z - 0.45, 0.45, hang - 0.8, z + 0.45, 'glass', bone=g)
        elif ex == 'spikes':
            for i in range(3):
                z = zh0 + 0.6 + i * 1.2
                if z > zr0:
                    break
                m.cbox(0, bot - 0.35, z, 0.25, 0.7, 0.25, 'steel', rot=[30, 0, 0])
        elif ex == 'blade':
            m.box(-0.08, by - 1.3, L.zm - 2.5, 0.08, by - 0.75, L.zm + 1.5, 'steel')
            m.box(-0.2, by - 1.1, L.zm + 1.5, 0.2, by - 0.55, L.zm + 2.4, 'dark')
        elif ex == 'heatsink':
            for i in range(6):
                z = zh0 + 0.5 + i * 0.55
                if z > zr0 - 0.3:
                    break
                m.box(-1.1, by + 0.55, z, 1.1, by + 1.1, z + 0.25, 'steel')
        elif ex == 'pipes':
            m.box(0.75, by - 0.2, zh0 + 0.5, 1.0, by + 0.05, zr0 + 0.5, 'copper')
            m.box(-1.0, by - 0.2, zh0 + 0.5, -0.75, by + 0.05, zr0 + 0.5, 'copper')
        elif ex == 'armor':
            m.box(-1.15, by - 0.9, zr0 + 0.3, 1.15, top - 0.2, zr1 - 0.3, 'accent:screws', inflate=0.0)
        elif ex == 'cells':
            for i, dz in enumerate((0.0, 1.0)):
                z = zr0 + 0.6 + dz
                m.box(0.85, by - 0.7, z, 1.2, by + 0.3, z + 0.7, 'glass', bone=g)
                m.box(-1.2, by - 0.7, z, -0.85, by + 0.3, z + 0.7, 'glass', bone=g)
        elif ex == 'stripes':
            m.box(-0.82, by - 0.4, zr0 + 0.3, 0.82, by - 0.1, zr1 - 0.3, 'hazard')
        elif ex == 'bipod':
            for x in (-0.5, 0.5):
                m.box(x - 0.1, bot - 0.2, zh0 + 0.6, x + 0.1, bot, zh0 + 4.6, 'metal')
            m.box(-0.6, bot - 0.1, zh0 + 0.3, 0.6, bot + 0.3, zh0 + 0.9, 'dark')
        elif ex == 'frost':
            # ice crystals growing on the barrel shroud
            for i in range(4):
                z = zh0 + 0.5 + i * 1.3
                if z > zr0:
                    break
                m.cbox(0.6 if i % 2 else -0.6, by + 0.9, z, 0.45, 0.9, 0.45, 'ice', rot=[0, 0, 25 if i % 2 else -25])
        elif ex == 'emitter':
            m.tube(L.zm, L.zm + 1.2, by, 0.9, 'dark')
            m.tube(L.zm - 0.15, L.zm + 0.2, by, 0.65, 'glow', bone=g)


# ------------------------------------------------------------------------------------------------ archetypes
def build_long(m, L, spec, kind):
    """Rifles, SMGs, LMGs, snipers (conventional or bullpup)."""
    by, zm, sy = L.by, L.zm, L.sy
    r = spec.get('barrel_r', 0.36 if kind != 'sniper' else 0.42)
    mag = L.mag
    if mag:
        mz0, mz1 = mag[2], mag[5]
        mtop, mbot = mag[4], mag[1]
        mw = max(0.7, min(1.3, mag[3] - mag[0]))
    else:
        mz0, mz1 = L.shell[2] - 1.5, L.shell[2] + 1.5
        mtop, mbot = by - 1.0, by - 5.0
        mw = 0.9
    # bullpup: magazine far back (measured to the shooter's cheek, since some bases fold their stock away)
    bullpup = mag and (((mz0 + mz1) / 2 - zm) / max(1e-3, max(L.back, L.eye[2] - 1.0) - zm)) > 0.68
    # receiver
    rec_h = spec.get('rec_h', 2.6 if kind != 'smg' else 2.8)
    rb = min(by - 1.2, mtop - 0.4)                    # receiver bottom
    rt = max(by + 0.7, min(L.ry - 0.25, rb + rec_h, sy - 0.55))  # receiver top (under the rail and the sight line)
    if bullpup:
        zr0 = mz0 - 4.0
        zr1 = L.back - 1.0
    else:
        zr0 = mz0 - spec.get('rec_front', 1.6)
        zr1 = max(mz1 + 3.5, L.shell[2] + 2.5)
    rw = spec.get('rec_w', 1.7)
    furn = spec.get('furniture', 'furniture')
    split = rb + (rt - rb) * 0.45
    m.box(-rw / 2, split, zr0, rw / 2, rt - 0.2, zr1, f"{spec.get('rec_mat', 'metal')}:text")
    m.box(-rw / 2 + 0.2, rt - 0.21, zr0, rw / 2 - 0.2, rt, zr1, spec.get('rec_mat', 'metal'))          # chamfered top
    m.box(-rw / 2 + 0.06, rb, zr0 + 0.3, rw / 2 - 0.06, split, zr1 - 0.2, f"{spec.get('lower_mat', 'dark')}:screws")
    m.box(-rw / 2 - 0.03, split - 0.06, zr0, rw / 2 + 0.03, split + 0.06, zr1, 'dark')                 # seam
    m.box(-0.25, rt - 0.4, zr1 - 0.2, 0.25, rt - 0.05, zr1 + 0.5, 'steel', **({'bone': L.bolt_bone()} if L.bolt_bone() else {}))
    m.box(-rw / 2 - 0.05, rb - 0.35, mz0 - 0.4, rw / 2 + 0.05, rb + 0.05, mz1 + 0.4, 'metal')  # magwell
    # ejection port + bolt (in the animated bolt bone)
    bb = L.bolt_bone()
    ez = L.shell[2]
    m.box(rw / 2 - 0.02, by - 0.35, ez - 0.9, rw / 2 + 0.06, by + 0.45, ez + 0.9, 'dark')
    kw = {'bone': bb} if bb else {}
    m.box(rw / 2 - 0.1, by - 0.1, ez - 0.4, rw / 2 + 0.35, by + 0.25, ez + 0.0, 'steel', **kw)
    # rail on top
    if spec.get('rail', True):
        m.rail(zr0 + 0.2, min(zr1 - 0.4, L.eye[2] - 2.0), L.ry, w=min(1.0, rw - 0.3),
               **({'bone': m.bone(L.rail_bone)} if L.rail_bone else {}))
    # handguard
    hg_len = spec.get('hg_len', 0.55)
    zh0 = zr0 - (zr0 - zm) * hg_len
    hg = spec.get('handguard', 'vented')
    hw, hh = spec.get('hg_w', 1.6), spec.get('hg_h', 1.9)
    if hg == 'vented':
        m.zbar(zh0, zr0, by - 0.1, hw, hh, 'vent')
    elif hg == 'slim':
        m.zbar(zh0, zr0, by - 0.25, hw * 0.85, hh * 0.85, furn)
    elif hg == 'wood':
        m.zbar(zh0, zr0, by - 0.25, hw, hh, 'wood')
    elif hg == 'shroud':
        m.tube(zh0, zr0, by, hh * 0.6, 'vent')
    elif hg == 'heavy':
        m.zbar(zh0, zr0, by - 0.3, hw * 1.15, hh * 1.2, f'{furn}:screws')
    if spec.get('hg_rail', True) and hg != 'shroud':
        m.rail(zh0 + 0.3, zr0, by - 0.1 + hh / 2 + 0.25, w=min(0.9, hw - 0.4))
    # barrel and muzzle
    z_tip = zm
    dev = spec.get('muzzle', 'flash')
    dev_len = {'brake': 2.2, 'flash': 1.6, 'can': 5.5, 'nozzle': 1.8, 'crown': 0.9, 'bell': 2.0, 'compensator': 1.8,
               'none': 0.0}.get(dev, 1.5)
    barrel_bone = L.find('barrel', 'gun_barrel', 'm95_barrel') if spec.get('barrel_in_bone') else None
    bkw = {'bone': barrel_bone} if barrel_bone else {}
    m.tube(z_tip + dev_len - 0.05, zh0 + 0.3, by, r, f"{spec.get('barrel_mat', 'dark')}", **bkw)
    if spec.get('fluted'):
        m.zbar(z_tip + dev_len, zh0, by, r * 2.4, r * 0.5, 'steel')
    if dev != 'none':
        muzzle_device(m, L, dev, z_tip, by, r)
    # gas block / front sight base
    m.zbar(zh0 - 0.6, zh0 + 0.2, by + 0.1, 0.9, 1.2, 'metal')
    # magazine
    mkind = spec.get('mag', 'box')
    magazine(m, L, mkind, mz0, mz1, rb + 0.25, mbot, mw, spec.get('mag_mat', 'dark'), curve=spec.get('mag_curve', 0.0))
    # grip + trigger guard
    if bullpup:
        gz = mz0 - 2.0
    else:
        gz = mz1 + spec.get('grip_gap', 1.7)
    gh = spec.get('grip_h', 3.4 if kind != 'smg' else 3.0)
    pistol_grip(m, L, gz, rb + 0.05, 1.25, gh, furn)
    trigger_guard(m, L, gz - 2.0 if not bullpup else gz - 2.2, gz - 0.4, rb, 1.1)
    # small controls: pins, mag and bolt release, selector, forward assist, sling points
    for pz in (zr0 + 0.55, min(zr1 - 0.6, mz1 + 1.4)):
        for sx in (-1, 1):
            m.box(sx * (rw / 2) - 0.12, split - 0.42, pz - 0.14, sx * (rw / 2) + 0.12, split - 0.18, pz + 0.14, 'steel')
    m.box(rw / 2 - 0.02, rb + 0.22, mz1 + 0.05, rw / 2 + 0.14, rb + 0.55, mz1 + 0.5, 'dark')            # mag release
    m.box(-rw / 2 - 0.14, split - 0.38, mz1 + 0.25, -rw / 2 + 0.02, split + 0.08, mz1 + 0.85, 'steel')  # bolt release
    sz = (gz - 0.9) if not bullpup else (gz + 0.6)
    m.box(-rw / 2 - 0.12, rb + 0.3, sz - 0.45, -rw / 2 + 0.02, rb + 0.55, sz + 0.25, 'dark')            # selector
    m.box(-rw / 2 - 0.16, rb + 0.36, sz - 0.12, -rw / 2 - 0.1, rb + 0.49, sz + 0.12, 'steel')
    if kind == 'rifle' and not bullpup:
        m.box(rw / 2 - 0.05, by - 0.05, ez + 1.05, rw / 2 + 0.32, by + 0.3, ez + 1.6, 'steel')         # forward assist
    m.box(-0.15, by - 0.1 - hh / 2 - 0.38, zh0 + 0.55, 0.15, by - 0.1 - hh / 2 + 0.02, zh0 + 0.85, 'metal')  # sling swivel
    # stock
    if not bullpup:
        st = spec.get('stock', 'solid')
        # the butt reaches back to the shooter's cheek (some bases fold their stock away, leaving a gap)
        z_butt = max(L.back, min(L.eye[2] - 1.0, L.back + 6.5))
        stock(m, L, st, zr1, z_butt, min(by + 0.45, sy - 0.9), max(L.bottom + 0.8, by - 3.0), furn, y_join=rb + 0.2)
    else:
        m.box(-0.8, by - 3.0, mz1 + 0.3, 0.8, rb, L.back - 0.8, furn)
        m.box(-0.85, by - 3.1, L.back - 0.8, 0.85, min(rt + 0.1, sy - 0.6), L.back, 'rubber')
    # sights (hidden when a scope is fitted)
    if spec.get('sights', True):
        rail_top = L.ry if spec.get('rail', True) and not L.rail_bone else rt
        hg_top = by - 0.1 + hh / 2 + (0.25 if spec.get('hg_rail', True) and hg != 'shroud' else 0.0)
        iron_sights(m, L, zh0 + 0.4, min(zr1 - 0.6, L.back - 1.0) if not bullpup else zr0 + 1.5, spec.get('sight_style', 'post'),
                    base_front=min(hg_top, by + 0.3), base_rear=rail_top)
    ctx = dict(by=by, zr0=zr0, zr1=zr1, zh0=zh0, top=rt, bot=rb)
    extras(m, L, spec, ctx)
    if spec.get('accent_band'):
        m.box(-rw / 2 - 0.04, rb + 0.3, zr0 + 0.6, rw / 2 + 0.04, rb + 0.65, zr1 - 0.8, 'accent')
    return ctx


def build_pistol(m, L, spec):
    by, zm, sy = L.by, L.zm, L.sy
    mag = L.mag or [-0.4, -0.3, 0.2, 0.4, 4.9, 3.7]
    mz0, mz1, mtop, mbot = mag[2], mag[5], mag[4], mag[1]
    back = L.back
    slide_bone = L.bolt_bone() or m.sk['main']
    sw = spec.get('slide_w', 1.15)
    slide_bot = by - 0.55
    slide_top = sy - 0.3
    # slide (moves when firing)
    m.box(-sw / 2, slide_bot, zm + 0.05, sw / 2, slide_top, back, f"{spec.get('slide_mat', 'metal')}:text", bone=slide_bone)
    m.box(-sw / 2 + 0.1, slide_top - 0.01, zm + 0.4, sw / 2 - 0.1, slide_top + 0.12, back - 0.4, 'dark', bone=slide_bone)
    # serrations
    for i in range(5):
        z = back - 0.4 - i * 0.35
        m.box(-sw / 2 - 0.03, slide_bot + 0.2, z - 0.12, sw / 2 + 0.03, slide_top - 0.15, z, 'dark', bone=slide_bone)
    if spec.get('slide_cut'):
        m.box(-sw / 2 - 0.02, by - 0.15, zm + 1.2, sw / 2 + 0.02, slide_top - 0.25, zm + (back - zm) * 0.55, 'glass',
              bone=glow_bone(m, spec))
    # sights on the slide
    m.box(-0.07, slide_top, zm + 0.35, 0.07, sy - 0.02, zm + 0.6, 'dark', bone=slide_bone)
    for x in (-0.33, 0.17):
        m.box(x, slide_top, back - 0.55, x + 0.16, sy + 0.05, back - 0.25, 'dark', bone=slide_bone)
    # barrel tip
    m.tube(zm, zm + 0.4, by, 0.28, 'steel')
    # frame
    frame_top = slide_bot
    frame_bot = by - 1.35
    m.box(-0.55, frame_bot, zm + 1.0, 0.55, frame_top, back - 0.3, f"{spec.get('frame_mat', 'furniture')}:screws")
    if spec.get('rail', True):
        m.rail(zm + 1.1, mz0 - 1.3, frame_bot + 0.05 - 0.0, w=0.8)
    # grip with the magazine inside
    gz = (mz0 + mz1) / 2
    gdepth = max(1.5, (mz1 - mz0) * 0.72)
    gh = frame_bot - mbot + 0.1
    pistol_grip(m, L, gz + 0.25, frame_bot + 0.05, gdepth, gh, spec.get('grip_mat', 'furniture'), angle=spec.get('grip_angle', 14))
    cont, std, ext = L.mag_bones()
    mbone = std or cont or m.sk['main']
    piv = [0, frame_bot, gz + 0.25]
    m.box(-0.35, mbot + 0.25, gz - gdepth / 2 + 0.25, 0.35, frame_bot - 0.2, gz + gdepth / 2 - 0.1, 'dark', bone=mbone,
          rot=[spec.get('grip_angle', 14), 0, 0], pivot=piv)
    m.box(-0.62, mbot - 0.05, gz - gdepth / 2 + 0.1, 0.62, mbot + 0.35, gz + gdepth / 2 + 0.1, 'metal', bone=mbone,
          rot=[spec.get('grip_angle', 14), 0, 0], pivot=piv)
    # trigger guard, trigger, hammer
    trigger_guard(m, L, mz0 - 1.9, mz0 - 0.1, frame_bot + 0.05, 1.0)
    # slide stop, takedown lever, mag release, safety, front serrations, ejection port
    m.box(-0.67, frame_top - 0.32, mz0 - 0.7, -0.53, frame_top - 0.06, mz0 + 0.9, 'dark')
    m.box(-0.66, frame_top - 0.5, zm + 1.5, -0.53, frame_top - 0.2, zm + 1.9, 'steel')
    m.box(0.53, frame_bot + 0.12, mz0 - 0.55, 0.67, frame_bot + 0.48, mz0 - 0.15, 'dark')
    m.box(-sw / 2 - 0.12, slide_bot - 0.1, back - 1.0, -sw / 2 + 0.02, slide_bot + 0.22, back - 0.45, 'steel')
    for i in range(3):
        z = zm + 0.75 + i * 0.3
        m.box(-sw / 2 - 0.03, slide_bot + 0.25, z, sw / 2 + 0.03, slide_top - 0.2, z + 0.1, 'dark', bone=slide_bone)
    if not spec.get('slide_cut'):
        m.box(sw / 2 - 0.02, by - 0.15, zm + (back - zm) * 0.38, sw / 2 + 0.03, slide_top - 0.15, zm + (back - zm) * 0.58, 'dark',
              bone=slide_bone)
    hb = L.find('hammer') or None
    m.box(-0.15, slide_top - 0.6, back - 0.1, 0.15, slide_top + 0.05, back + 0.35, 'dark', **({'bone': hb} if hb else {}))
    ctx = dict(by=by, zr0=zm + (back - zm) * 0.3, zr1=back - 0.3, zh0=zm + 0.6, top=slide_top, bot=frame_bot)
    extras(m, L, spec, ctx)
    if spec.get('compensator'):
        m.box(-sw / 2, slide_bot, zm - 1.2, sw / 2, slide_top, zm + 0.05, 'accent:screws', bone=slide_bone)
    return ctx


def build_breakshotgun(m, L, spec):
    by, zm = L.by, max(L.zm, L.front)
    front = L.find('front_part', 'barrel') or m.sk['main']
    rear = L.find('rear_part') or m.sk['main']
    hinge_z = -1.0
    # two barrels side by side (they break open with the front part)
    for x in (-0.48, 0.48):
        m.tube(zm, hinge_z, by, 0.5, 'dark', x=x, bone=front)
        m.tube(zm - 0.05, zm + 0.35, by, 0.55, 'steel', x=x, bone=front)
    m.box(-0.2, by + 0.35, zm + 0.4, 0.2, by + 0.6, hinge_z, 'rail', bone=front)
    m.box(-0.9, by - 1.15, zm + 3.0, 0.9, by - 0.4, hinge_z - 0.2, spec.get('hg_mat', 'wood'), bone=front)
    m.box(-0.04, by + 0.55, zm + 0.3, 0.04, L.sy - 0.05, zm + 0.5, 'brass', bone=front)
    # receiver and grip-stock
    # receiver top sits under the rib so the barrels and bead show when aiming
    m.box(-0.95, by - 1.3, hinge_z, 0.95, by + 0.45, hinge_z + 3.4, f"{spec.get('rec_mat', 'metal')}:screws:text", bone=rear)
    m.box(-0.2, by + 0.4, hinge_z + 2.6, 0.2, min(by + 0.6, L.sy - 0.45), hinge_z + 3.2, 'dark', bone=L.find('lever') or rear)
    gz = hinge_z + 4.6
    piv = [0, by - 0.4, gz]
    m.box(-0.62, by - 4.2, gz - 0.8, 0.62, by - 0.2, gz + 0.9, spec.get('furniture', 'wood'), bone=rear, rot=[28, 0, 0], pivot=piv)
    m.box(-0.66, by - 4.4, gz - 0.85, 0.66, by - 3.9, gz + 0.95, 'metal', bone=rear, rot=[28, 0, 0], pivot=piv)
    m.box(-0.55, by - 0.7, hinge_z + 3.3, 0.55, by + 0.4, gz + 0.3, spec.get('furniture', 'wood'), bone=rear)
    trigger_guard(m, L, hinge_z + 1.0, hinge_z + 3.0, by - 1.3, 0.9)
    ctx = dict(by=by, zr0=hinge_z, zr1=hinge_z + 3.4, zh0=zm + 3.0, top=by + 0.7, bot=by - 1.3)
    extras(m, L, spec, ctx)
    return ctx


def build_grenade(m, L, spec):
    """Single-shot grenade launcher: fat tube that swings open (the 'chamber' bone)."""
    by, zm = L.by, L.zm
    tube_bone = L.sk.get('magazine') or m.sk['main']
    r = spec.get('tube_r', 1.35)
    z_back = zm + 9.0
    m.tube(zm, z_back, by, r, spec.get('tube_mat', 'accent'), bone=tube_bone)
    m.tube(zm - 0.1, zm + 0.6, by, r * 1.08, 'dark', bone=tube_bone)
    for i in range(3):
        z = zm + 2.0 + i * 2.2
        m.zbar(z, z + 0.4, by, r * 2.05, r * 2.05, 'metal', bone=tube_bone)
    # receiver, grip, stock
    m.box(-1.0, by - r - 0.2, z_back - 0.5, 1.0, by + r * 0.8, z_back + 3.5, 'metal:screws:text')
    gz = z_back + 2.0
    pistol_grip(m, L, gz, by - r, 1.3, 3.4, spec.get('furniture', 'furniture'))
    trigger_guard(m, L, gz - 2.0, gz - 0.4, by - r, 1.1)
    stock(m, L, spec.get('stock', 'skeleton'), z_back + 3.5, L.back, by + 0.6, by - 2.8, spec.get('furniture', 'furniture'),
          y_join=by - r + 0.2)
    # ladder sight up on the side, where TaCZ's aiming camera sits
    iron_sights(m, L, zm + 1.3, min(z_back + 2.6, L.eye[2] - 2.5), 'hood', base_front=by + r * 0.6, base_rear=by + r * 0.8)
    m.rail(z_back - 0.3, z_back + 3.2, by + r * 0.8 + 0.5, w=0.9, **({'bone': m.bone(L.rail_bone)} if L.rail_bone else {}))
    ctx = dict(by=by, zr0=z_back - 0.5, zr1=z_back + 3.5, zh0=zm + 1.0, top=by + r, bot=by - r)
    extras(m, L, spec, ctx)
    return ctx


def build_rocket(m, L, spec):
    by, zm = L.by, L.zm
    r = spec.get('tube_r', 1.05)
    z_back = L.back - 0.5
    m.tube(zm + 2.5, z_back, by, r, spec.get('tube_mat', 'accent'))
    m.tube(z_back - 2.2, z_back + 0.5, by, r * 1.35, 'dark')  # blast cone
    m.tube(zm + 2.3, zm + 3.0, by, r * 1.12, 'metal')
    # heat shield / wrap
    m.zbar(zm + 6.5, zm + 11.0, by, r * 2.25, r * 2.25, spec.get('furniture', 'wood'))
    # warhead in the rocket bone (reloaded by hand)
    rb = L.find('rocket') or m.sk['main']
    m.tube(zm - 1.5, zm + 2.5, by, r * 1.25, spec.get('warhead_mat', 'accent'), bone=rb)
    m.tube(zm - 2.8, zm - 1.5, by, r * 0.85, 'dark', bone=rb)
    m.cbox(0, by, zm - 3.0, r * 0.5, r * 0.5, 0.4, 'steel', bone=rb)
    # grips
    for gz in (zm + 8.0, zm + 12.5):
        pistol_grip(m, L, gz, by - r, 1.2, 3.0, spec.get('furniture', 'furniture'))
    trigger_guard(m, L, zm + 10.5, zm + 12.0, by - r, 1.0)
    # optic box on the side, iron sight
    m.box(0.9, by + 0.3, zm + 9.0, 1.6, by + 1.4, zm + 11.0, 'dark')
    iron_sights(m, L, zm + 4.2, L.eye[2] - 6.5, 'hood', base_front=by + r * 0.55, base_rear=by + r * 0.55)
    ctx = dict(by=by, zr0=zm + 6.0, zr1=zm + 13.0, zh0=zm + 3.0, top=by + r, bot=by - r)
    extras(m, L, spec, ctx)
    return ctx


def build(gid, spec, skeleton):
    L = Layout(skeleton)
    m = Model(skeleton['_base'], skeleton, palette_for(spec), gid)
    m.label = spec.get('label', 'TYCOON ARMS ' + gid.upper().replace('_', ' '))
    kind = ARCHETYPE[skeleton['_base']]
    if kind == 'pistol':
        build_pistol(m, L, spec)
    elif kind == 'breakshotgun':
        build_breakshotgun(m, L, spec)
    elif kind == 'grenade':
        build_grenade(m, L, spec)
    elif kind == 'rocket':
        build_rocket(m, L, spec)
    else:
        build_long(m, L, spec, kind)
    return m.build()


# ------------------------------------------------------------------------------------------------ the guns
# theme colours come from datagen (each gun's 'theme'); these add the shape and material choices
SPECS = {
    # --- Tycoon Arms
    'rustbucket': dict(furniture='wood', hg_mat='wood', rec_mat='metal:worn', extras=['stripes']),
    'hornet': dict(furniture='accent', muzzle='compensator', stock='tube', handguard='slim', hg_len=0.45, extras=['stripes'],
                   mag='box'),
    'marshal': dict(slide_mat='steel', frame_mat='metal', grip_mat='wood', compensator=False),
    'bulldog': dict(furniture='accent', muzzle='brake', stock='skeleton', handguard='heavy', mag='box', rec_w=1.9),
    'homesteader': dict(furniture='wood', handguard='wood', muzzle='crown', stock='solid', mag='box', rail=False, hg_rail=False,
                        sight_style='hood'),
    'vanguard': dict(furniture='accent', muzzle='flash', stock='skeleton', handguard='vented', mag='curved', mag_curve=0.6),
    'viper': dict(furniture='accent', muzzle='compensator', handguard='slim', mag='curved', mag_curve=0.5, extras=['stripes']),
    'longbow': dict(furniture='wood', handguard='slim', muzzle='crown', stock='thumbhole', mag='box', fluted=True, hg_rail=False),
    'thumper': dict(furniture='accent', tube_mat='accent', stock='skeleton'),
    'warden': dict(furniture='wood', handguard='wood', muzzle='brake', stock='solid', mag='drum', extras=['bipod']),
    'reaper': dict(furniture='accent', handguard='heavy', muzzle='can', stock='heavy', mag='box', extras=['armor']),
    'goliath': dict(furniture='accent', handguard='shroud', muzzle='brake', stock='heavy', mag='box', barrel_r=0.6,
                    extras=['bipod', 'stripes']),
    'judge': dict(slide_mat='steel', frame_mat='metal', grip_mat='wood', compensator=True),
    'wasp': dict(furniture='accent', muzzle='compensator', stock='skeleton', handguard='slim', mag='box', extras=['stripes']),
    'breacher': dict(furniture='accent', muzzle='brake', stock='solid', handguard='heavy', mag='drum', barrel_r=0.55),
    'sentinel': dict(furniture='accent', muzzle='flash', stock='skeleton', handguard='vented', mag='curved', mag_curve=0.4),
    'bastion': dict(furniture='accent', muzzle='brake', stock='heavy', handguard='heavy', mag='beltbox', barrel_r=0.5,
                    extras=['bipod', 'armor']),
    'harbinger': dict(furniture='accent', handguard='shroud', muzzle='brake', stock='heavy', mag='box', barrel_r=0.62,
                      extras=['bipod', 'stripes']),
    # --- Legendary
    'sunforge': dict(slide_mat='gold', frame_mat='metal', grip_mat='wood', slide_cut=True, glow='gold', compensator=True),
    'nightfall': dict(furniture='accent', muzzle='can', stock='skeleton', handguard='slim', mag='box', glow='void', extras=['cells']),
    'tempest': dict(furniture='accent', muzzle='crown', stock='skeleton', handguard='shroud', mag='cell', glow='storm',
                    extras=['coils']),
    'dragonbreath': dict(furniture='accent', muzzle='bell', stock='solid', handguard='heavy', mag='drum', glow='blaze',
                         extras=['fins', 'pipes']),
    'thunderclap': dict(furniture='accent', muzzle='brake', handguard='shroud', mag='box', barrel_r=0.62, glow='storm',
                        extras=['coils', 'bipod']),
    'ironwall': dict(furniture='accent', muzzle='brake', stock='heavy', handguard='heavy', mag='beltbox', barrel_r=0.5,
                     extras=['armor', 'heatsink']),
    'starfall': dict(furniture='accent', muzzle='crown', stock='skeleton', handguard='vented', mag='cell', glow='plasma',
                     extras=['orb', 'cells']),
    'worldbreaker': dict(furniture='accent', tube_mat='accent', warhead_mat='gold', glow='red', extras=['stripes']),
    # --- Elemental Arms
    'ember': dict(slide_mat='accent', frame_mat='metal', grip_mat='furniture', slide_cut=True, glow='blaze'),
    'hellhound': dict(furniture='accent', hg_mat='accent', rec_mat='dark', glow='blaze', extras=['lantern']),
    'blaze_thrower': dict(furniture='accent', muzzle='nozzle', stock='heavy', handguard='heavy', mag='tank', mag_mat='accent',
                          barrel_r=0.45, glow='blaze', extras=['tank_under', 'pilot', 'pipes'], sights=True),
    'magma_mortar': dict(furniture='accent', tube_mat='accent', glow='blaze', extras=['fins']),
    'glacier': dict(furniture='accent', handguard='slim', muzzle='crown', stock='thumbhole', mag='cell', glow='cryo',
                    extras=['frost'], hg_rail=False),
    'avalanche': dict(furniture='accent', muzzle='brake', stock='skeleton', handguard='vented', mag='cell', glow='cryo',
                      extras=['frost', 'cells']),
    'stormcaller': dict(furniture='accent', muzzle='crown', stock='skeleton', handguard='shroud', mag='cell', glow='storm',
                        extras=['coils']),
    'soulreaver': dict(slide_mat='bone', frame_mat='dark', grip_mat='accent', slide_cut=True, glow='soul', compensator=True),
    'voidpiercer': dict(furniture='accent', muzzle='crown', handguard='shroud', mag='cell', barrel_r=0.6, glow='ender',
                        extras=['crystal', 'emitter', 'bipod']),
}
