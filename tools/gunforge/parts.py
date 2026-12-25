"""
Gun parts shared by the custom gun builders (builds.py): grips, triggers, stocks, muzzle devices, sights, magazines,
cartridges. Each takes the Gun (smith.py) and where the part goes; all geometry is made here from plain cubes.
"""
import json
import math
import os

import numpy as np

import geo as G

HERE = os.path.dirname(os.path.abspath(__file__))
BLUE = json.load(open(os.path.join(HERE, '..', 'data', 'tacz_blueprints.json')))


class Base:
    """Measurements of the TaCZ gun a custom gun is laid out on (boxes of its parts, where the hands are)."""

    def __init__(self, base, sk):
        self.name = base
        self.sk = sk
        self.bp = BLUE[base]
        self.boxes = self.bp['boxes']
        self.by = {b['name']: b for b in sk['bones']}
        self.kids = {}
        for b in sk['bones']:
            self.kids.setdefault(b.get('parent'), []).append(b['name'])

    def subtree(self, root):
        out, stack = [], [root]
        while stack:
            n = stack.pop()
            out.append(n)
            stack += self.kids.get(n, [])
        return out

    def box(self, *names, tree=False):
        """Union box [x0, y0, z0, x1, y1, z1] of the named bones' cubes (tree: with everything under them)."""
        lo, hi = None, None
        for n in names:
            for k in (self.subtree(n) if tree else [n]):
                if k in self.boxes:
                    b = self.boxes[k]['box']
                    lo = b[:3] if lo is None else [min(lo[i], b[i]) for i in range(3)]
                    hi = b[3:] if hi is None else [max(hi[i], b[3 + i]) for i in range(3)]
        return None if lo is None else lo + hi

    def hand(self, which):
        """The fist end of an arm while the gun is held still."""
        return self.bp['hands'][which][1]


# ------------------------------------------------------------------------------------------------ cartridges
def cartridge(m, bone, box, kind='rifle', axis_tip=-1):
    """A round lying along the gun in `box`: brass case, copper bullet toward the muzzle."""
    x0, y0, z0, x1, y1, z1 = box
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    r = max(0.1, min(x1 - x0, y1 - y0) / 2)
    ln = z1 - z0
    if kind == 'shell':        # shotgun shell
        m.tube(z0 + ln * 0.25, z1, cy, r, 'red', bone, x=cx)
        m.tube(z0, z0 + ln * 0.28, cy, r * 1.04, 'brass', bone, x=cx)
        return
    split = z0 + ln * (0.36 if kind == 'rifle' else 0.42)
    m.tube(split, z1, cy, r, 'brass', bone, x=cx)
    m.tube(z0 + ln * 0.08, split, cy, r * 0.72, 'copper', bone, x=cx)
    m.tube(z0, z0 + ln * 0.1, cy, r * 0.4, 'copper', bone, x=cx)


def rounds(m, B, kind='rifle', skip=()):
    """Fills the base gun's cartridge bones (the round on top of the magazine, the one in the chamber) with our own rounds,
    so reloads and inspections show them."""
    for name, v in B.boxes.items():
        ln = name.lower()
        chain = [name]
        p = B.by.get(name, {}).get('parent')
        while p:
            chain.append(p)
            p = B.by.get(p, {}).get('parent')
        low = [c.lower() for c in chain]
        near = low[:2]      # the bone itself or its parent is a cartridge bone
        if not any((c.startswith('bullet') and 'bolt' not in c) or c in ('9mm2', '556x5', '556x45', '50bmg', '50bmg2') for c in near):
            continue
        if 'bolt' in low[0] or low[0] in ('rotate', 'striker', 'fix'):
            continue
        if any(s in low for s in skip) or 'chain' in ''.join(low) or 'belt' in ''.join(low):
            continue
        if any(B.by.get(c, {}).get('rotation') for c in chain):
            continue        # measured in gun space; a turned bone would put it somewhere else
        if not m.has(name):
            continue
        box = v['box']
        if box[5] - box[2] < 0.3:
            continue
        if 'head' in ln:
            cx, cy = (box[0] + box[3]) / 2, (box[1] + box[4]) / 2
            r = min(box[3] - box[0], box[4] - box[1]) / 2
            m.tube(box[2] + 0.15 * (box[5] - box[2]), box[5], cy, r * 0.8, 'copper', name, x=cx)
            m.tube(box[2], box[2] + 0.2 * (box[5] - box[2]), cy, r * 0.45, 'copper', name, x=cx)
        elif 'shell' in ln or 'case' in ln:
            cx, cy = (box[0] + box[3]) / 2, (box[1] + box[4]) / 2
            r = min(box[3] - box[0], box[4] - box[1]) / 2
            m.tube(box[2], box[5], cy, r, 'brass', name, x=cx)
        else:
            cartridge(m, name, box, kind)


# ------------------------------------------------------------------------------------------------ grips, triggers
def pistol_grip(m, parent, z, ytop, h=5.0, depth=2.3, w=1.3, tilt=17, mat='poly', style='plain', name=None):
    """A rifle's pistol grip hanging from (z, ytop): z is its front edge at the top."""
    f = m.frame(parent, z + depth / 2, ytop, tilt, name=name)
    y0 = ytop - h
    if style == 'ak':       # slim, swelling toward the bottom
        m.post(y0 + 0.4, ytop + 0.3, z + 0.1, z + depth - 0.1, w * 0.92, mat, f, c=0.28)
        m.post(y0, y0 + 1.6, z - 0.1, z + depth + 0.15, w, mat, f, c=0.34)
        m.box(-w / 2 + 0.2, y0 - 0.08, z + 0.1, w / 2 - 0.2, y0, z + depth - 0.1, 'steel_d', bone=f)
    elif style == 'ergo':   # modern: beavertail, finger shelf, texture panels
        m.post(y0, ytop + 0.3, z, z + depth, w, mat, f, c=0.3)
        m.box(-w / 2 + 0.15, ytop - 0.5, z + depth - 0.1, w / 2 - 0.15, ytop + 0.25, z + depth + 0.55, mat, bone=f)  # beavertail
        m.box(-w / 2 - 0.03, y0 + 0.7, z + 0.35, w / 2 + 0.03, ytop - 1.0, z + depth - 0.35, 'grip', bone=f)
        m.box(-w / 2 + 0.1, y0 - 0.12, z - 0.1, w / 2 - 0.1, y0 + 0.12, z + depth + 0.1, 'poly_l' if mat == 'poly' else 'steel_d', bone=f)
    elif style == 'a2':     # finger nub
        m.post(y0, ytop + 0.3, z, z + depth, w, mat, f, c=0.3)
        m.box(-w / 2 + 0.2, ytop - 1.9, z - 0.22, w / 2 - 0.2, ytop - 1.4, z + 0.1, mat, bone=f)
        m.box(-w / 2 - 0.03, y0 + 0.5, z + 0.4, w / 2 + 0.03, ytop - 2.2, z + depth - 0.3, 'grip', bone=f)
    elif style == 'wood':
        m.post(y0, ytop + 0.3, z, z + depth, w, mat, f, c=0.36)
        m.box(-w / 2 - 0.03, y0 + 0.8, z + 0.4, w / 2 + 0.03, ytop - 0.9, z + depth - 0.4, 'wood_d' if mat != 'wood_d' else 'wood', bone=f)
        m.box(-w / 2 + 0.15, y0 - 0.1, z + 0.05, w / 2 - 0.15, y0, z + depth - 0.05, 'steel_d', bone=f)
    else:
        m.post(y0, ytop + 0.3, z, z + depth, w, mat, f, c=0.3)
    return f


def trigger(m, z, ytop, guard=3.2, drop=1.7, bone=None, tbone=None, w=0.62, mat='steel_d', style='round'):
    """Trigger and guard under the receiver: z = front of the guard, ytop = underside of the receiver."""
    yb = ytop - drop
    t = 0.14
    if style == 'square':
        m.path([(z, ytop), (z, yb), (z + guard, yb), (z + guard, ytop)], t, w, mat, bone)
    elif style == 'winter':     # deep, angled front
        m.path([(z - 0.5, ytop), (z + 0.3, yb - 0.25), (z + guard, yb - 0.1), (z + guard, ytop)], t, w, mat, bone)
    else:
        m.path([(z, ytop), (z + 0.15, yb + 0.35), (z + 0.55, yb), (z + guard - 0.4, yb), (z + guard, yb + 0.4), (z + guard, ytop)],
               t, w, mat, bone)
    tz = z + guard * 0.62
    tb = tbone or bone
    m.beam(tz + 0.1, ytop + 0.1, tz - 0.12, ytop - drop * 0.42, 0.26, 0.26, 'steel_d', tb)
    m.beam(tz - 0.12, ytop - drop * 0.42, tz - 0.3, ytop - drop * 0.74, 0.22, 0.26, 'steel_d', tb)
    return tz


# ------------------------------------------------------------------------------------------------ muzzle devices
def muzzle(m, kind, z, y, r=0.4, bone=None, mat='steel_d'):
    """A muzzle device screwed onto the barrel end at z (it reaches toward -z). Returns its front end."""
    b = bone
    if kind == 'birdcage':
        m.tube(z - 0.25, z, y, r * 1.15, mat, b)
        m.tube(z - 1.9, z - 0.25, y, r * 1.3, mat, b)
        for a in (0, 90, 180, 270, 45, 135):
            dx, dy = math.cos(math.radians(a)) * r * 1.31, math.sin(math.radians(a)) * r * 1.31
            if a in (270,):
                continue
            m.cbox(dx, y + dy, z - 1.05, 0.12 if abs(dx) > 0.2 else 0.2, 0.12 if abs(dy) > 0.2 else 0.2, 1.1, 'bore', bone=b)
        end = z - 1.9
    elif kind == 'brake':           # two-chamber side-port brake
        m.tube(z - 0.3, z, y, r * 1.15, mat, b)
        m.bar(z - 2.3, z - 0.3, y - r * 1.25, y + r * 1.25, r * 3.1, mat, b, c=r * 0.5)
        for zz in (z - 0.95, z - 1.75):
            m.box(-r * 1.56, y - r * 0.62, zz - 0.22, r * 1.56, y + r * 0.62, zz + 0.22, 'bore', bone=b)
        end = z - 2.3
    elif kind == 'tank':            # big anti-materiel arrowhead brake
        m.tube(z - 0.5, z, y, r * 1.2, mat, b)
        m.bar(z - 1.4, z - 0.5, y - r * 1.2, y + r * 1.2, r * 2.6, mat, b, c=r * 0.4)
        m.plate(z - 3.9, z - 1.4, y - r * 1.5, y + r * 1.5, r * 2.2, mat, b)
        for s in (-1, 1):
            m.box(s * r * 1.1, y - r * 1.5, z - 3.9, s * r * 3.0, y + r * 1.5, z - 3.4, mat, bone=b)
            m.box(s * r * 1.1, y - r * 1.5, z - 2.5, s * r * 2.7, y + r * 1.5, z - 2.0, mat, bone=b)
            m.box(s * r * 1.08, y - r * 0.9, z - 3.35, s * r * 1.12, y + r * 0.9, z - 2.55, 'bore', bone=b)
        end = z - 3.9
    elif kind == 'can':             # sound suppressor
        m.tube(z - 0.35, z, y, r * 1.5, mat, b)
        m.tube(z - 6.2, z - 0.35, y, r * 2.0, 'steel', b)
        m.tube(z - 6.5, z - 6.2, y, r * 1.7, mat, b)
        for zz in (z - 1.2, z - 5.4):
            m.tube(zz - 0.12, zz + 0.12, y, r * 2.07, mat, b)
        end = z - 6.5
    elif kind == 'slant':           # slant-cut compensator
        m.tube(z - 1.1, z, y, r * 1.25, mat, b)
        m.beam(z - 1.1, y + r * 1.0, z - 1.55, y - r * 0.9, 0.3, r * 2.3, mat, b)
        end = z - 1.5
    elif kind == 'threeprong':
        m.tube(z - 0.6, z, y, r * 1.25, mat, b)
        for a in (90, 210, 330):
            dx, dy = math.cos(math.radians(a)) * r * 0.85, math.sin(math.radians(a)) * r * 0.85
            m.cbox(dx, y + dy, z - 1.6, r * 0.8, r * 0.8, 2.0, mat, bone=b)
        end = z - 2.6
    elif kind == 'cone':            # flared cone (machine guns)
        m.tube(z - 0.5, z, y, r * 1.2, mat, b)
        m.tube(z - 1.4, z - 0.5, y, r * 1.5, mat, b)
        m.tube(z - 2.4, z - 1.4, y, r * 1.9, mat, b)
        end = z - 2.4
    elif kind == 'comp':            # pistol compensator block
        m.bar(z - 1.7, z, y - r * 1.6, y + r * 1.3, r * 3.0, mat, b, c=r * 0.4)
        for zz in (z - 0.6, z - 1.2):
            m.box(-r * 0.7, y + r * 1.25, zz - 0.16, r * 0.7, y + r * 1.34, zz + 0.16, 'bore', bone=b)
        end = z - 1.7
    else:                            # 'crown': thread protector
        m.tube(z - 0.5, z, y, r * 1.2, mat, b)
        end = z - 0.5
    m.cbox(0, y, end - 0.01, r * 0.9, r * 0.9, 0.02, 'bore', bone=b)   # the bore
    return end


# ------------------------------------------------------------------------------------------------ sights
def post_sight(m, z, ybase, ytop, bone, style='ak', glow=None):
    """A front sight whose post ends exactly at ytop (the line of sight)."""
    if style == 'ak':           # hooded post on a tower
        m.plate(z - 0.55, z + 0.55, ybase, ytop - 0.75, 0.5, 'steel', bone, fh=(0.3, 0.5), rh=(0.3, 0.5))
        for s in (-1, 1):
            m.box(s * 0.26, ytop - 0.85, z - 0.32, s * 0.4, ytop + 0.25, z + 0.32, 'steel', bone=bone)
        m.box(-0.07, ytop - 0.8, z - 0.07, 0.07, ytop, z + 0.07, 'steel_d', bone=bone)
    elif style == 'a2':         # triangular AR gas-block sight
        m.beam(z + 1.3, ybase, z + 0.25, ytop - 0.35, 0.28, 0.5, 'steel', bone)
        m.beam(z - 1.0, ybase, z - 0.25, ytop - 0.35, 0.28, 0.5, 'steel', bone)
        m.box(-0.3, ytop - 0.5, z - 0.4, 0.3, ytop - 0.3, z + 0.4, 'steel', bone=bone)
        for s in (-1, 1):
            m.box(s * 0.24, ytop - 0.45, z - 0.3, s * 0.36, ytop + 0.22, z + 0.3, 'steel', bone=bone)
        m.box(-0.06, ytop - 0.35, z - 0.06, 0.06, ytop, z + 0.06, 'steel_d', bone=bone)
    elif style == 'blade':      # plain ramp and blade
        m.plate(z - 0.7, z + 0.7, ybase, ytop - 0.45, 0.42, 'steel', bone, fh=(0.8, 0.3))
        m.box(-0.07, ytop - 0.5, z - 0.3, 0.07, ytop, z + 0.3, 'steel_d', bone=bone)
    elif style == 'bead':
        m.box(-0.09, ybase, z - 0.12, 0.09, ytop, z + 0.12, 'brass', bone=bone)
    elif style == 'flip':       # folding sight on a rail, wings beside the post
        m.box(-0.42, ybase, z - 0.5, 0.42, ybase + 0.3, z + 0.5, 'steel_d', bone=bone)
        m.box(-0.32, ybase + 0.3, z - 0.18, 0.32, ytop - 0.55, z + 0.18, 'steel', bone=bone)
        for s in (-1, 1):
            m.box(s * 0.22, ytop - 0.6, z - 0.2, s * 0.36, ytop + 0.2, z + 0.2, 'steel', bone=bone)
        m.box(-0.06, ytop - 0.55, z - 0.06, 0.06, ytop, z + 0.06, 'steel_d', bone=bone)
    elif style == 'pistol':
        m.box(-0.11, ybase, z - 0.3, 0.11, ytop, z + 0.25, 'steel_d', bone=bone)
    if glow:
        g = m.bone(bone + '_dot' + G_SUFFIX, bone)
        m.box(-0.045, ytop - 0.22, z + 0.08, 0.045, ytop - 0.04, z + 0.1, glow, bone=g)


G_SUFFIX = '_illuminated'


def notch_sight(m, z, ybase, ytop, bone, style='leaf', half=0.42, gap=0.13):
    """A rear sight: two ears with a gap on the line of sight; their tops are a touch above ytop."""
    if style == 'leaf':         # tangent leaf on a block (the leaf runs forward)
        m.beam(z + 3.6, ybase + 0.12, z + 0.2, ytop - 0.5, 0.16, 0.56, 'steel', bone)
        m.box(-0.38, ybase + 0.05, z + 2.0, 0.38, ybase + 0.4, z + 2.5, 'steel_d', bone=bone)   # slider
        m.box(-half, ytop - 0.62, z - 0.1, half, ytop - 0.3, z + 0.12, 'steel', bone=bone)
    elif style == 'flip':
        m.box(-0.42, ybase, z - 0.5, 0.42, ybase + 0.3, z + 0.5, 'steel_d', bone=bone)
        m.box(-half, ybase + 0.3, z - 0.1, half, ytop - 0.3, z + 0.12, 'steel', bone=bone)
        m.box(-half - 0.14, ybase + 0.45, z - 0.2, -half, ybase + 0.85, z + 0.2, 'steel_d', bone=bone)   # windage knob
    elif style == 'block':      # low fixed block (pistols, SMGs)
        m.box(-half, ybase, z - 0.3, half, ytop - 0.3, z + 0.3, 'steel_d', bone=bone)
    elif style == 'tower':
        m.box(-half, ybase, z - 0.35, half, ytop - 0.3, z + 0.35, 'steel', bone=bone)
    for s in (-1, 1):
        m.box(s * gap, ytop - 0.32, z - 0.1, s * half, ytop + 0.1, z + 0.12, 'steel', bone=bone)


def folded(m, z, ybase, bone, toward=1):
    """A flip-up sight lying flat on its rail (shown while a scope is fitted)."""
    m.box(-0.42, ybase, z - 0.5, 0.42, ybase + 0.3, z + 0.5, 'steel_d', bone=bone)
    m.box(-0.32, ybase + 0.3, z - 0.2 if toward > 0 else z - 1.5, 0.32, ybase + 0.52, z + 1.5 if toward > 0 else z + 0.2, 'steel', bone=bone)


# ------------------------------------------------------------------------------------------------ stocks
def stock_tube(m, z, y, bone, ln=6.4, r=0.56, mat='steel'):
    """An AR receiver extension (buffer tube) behind the receiver at z."""
    m.tube(z, z + 0.55, y, r * 1.25, 'steel_d', bone)       # castle nut
    m.tube(z + 0.55, z + ln, y, r, mat, bone)
    m.box(-0.2, y - r - 0.22, z + 0.8, 0.2, y - r + 0.05, z + ln, mat, bone=bone)   # the position rail under it
    return z + ln


def stock_m4(m, z, y, bone, mat='poly', ln=7.0, drop=4.6):
    """A collapsible carbine stock riding on a buffer tube centred at y, from z."""
    z1 = z + ln
    m.bar(z, z1 - 0.7, y - 0.95, y + 0.85, 1.5, mat, bone, c=0.32)
    m.plate(z + 2.2, z1, y - drop, y - 0.6, 1.3, mat, bone, fl=(ln - 3.6, drop - 1.5))
    m.plate(z1 - 0.9, z1, y - drop, y + 1.0, 1.42, mat, bone, rh=(0.3, 0.3), rl=(0.3, 0.3))
    m.box(-0.7, y - drop + 0.2, z1, 0.7, y + 0.8, z1 + 0.16, 'rubber', bone=bone)
    m.box(-0.5, y - 1.5, z + 0.6, 0.5, y - 0.95, z + 2.2, mat, bone=bone)               # latch housing
    m.beam(z + 0.7, y - 1.55, z + 2.1, y - 1.75, 0.16, 0.7, 'steel_d', bone)             # latch lever
    m.box(-0.66, y - 2.4, z + 4.0, 0.66, y - 1.9, z + 4.9, 'bore', bone=bone)            # sling slot
    return z1 + 0.16


def stock_fixed(m, z, y, bone, mat='poly', ln=10.5, drop=5.6, top=1.05):
    """A fixed rifle stock (A2 pattern): straight comb in line with the bore axis y."""
    z1 = z + ln
    m.plate(z, z1, y - drop, y + top, 1.45, mat, bone, fl=(ln - 1.4, drop - 2.0), rh=(0.2, 0.2))
    m.bar(z, z1 - 0.3, y + top - 0.5, y + top + 0.05, 1.1, mat, bone, ct=0.25)
    m.box(-0.74, y - drop - 0.05, z1, 0.74, y + top + 0.05, z1 + 0.22, 'rubber', bone=bone)
    m.box(-0.3, y - drop + 0.3, z1 - 2.4, 0.3, y - drop + 0.52, z1 - 1.6, 'steel_d', bone=bone)   # sling loop
    return z1 + 0.22


def stock_ak(m, z, ytop, bone, mat='wood', ln=11.6, club=False):
    """A wooden AK stock from the receiver's rear trunnion at z; club: the RPK's hooked 'clubfoot'."""
    z1 = z + ln
    m.plate(z, z + 1.0, ytop - 2.35, ytop, 1.36, 'steel', bone)                 # tang
    if club:
        m.plate(z + 0.9, z1, ytop - 3.0, ytop, 1.46, mat, bone, rh=(ln - 1.4, 0.85), fl=(1.6, 0.5))
        m.plate(z + 5.2, z1, ytop - 5.75, ytop - 2.9, 1.46, mat, bone, fl=(1.5, 2.6), rl=(0.4, 0.3))
        m.bar(z + 1.6, z1 - 0.4, ytop - 1.35, ytop - 0.9, 1.6, mat, bone, c=0.2)   # cheek swell
        yb0, yb1 = ytop - 5.8, ytop - 0.82
    else:
        m.plate(z + 0.9, z1, ytop - 4.6, ytop, 1.46, mat, bone, rh=(ln - 1.4, 0.9), fl=(ln - 2.2, 2.3))
        yb0, yb1 = ytop - 4.65, ytop - 0.86
    m.box(-0.75, yb0, z1, 0.75, yb1, z1 + 0.24, 'steel_d', bone=bone)               # butt plate
    m.box(-0.3, yb0 + 0.9, z1 + 0.24, 0.3, yb0 + 1.5, z1 + 0.3, 'bore', bone=bone)  # trap door
    m.path([(z + 3.0, ytop - 2.95), (z + 3.3, ytop - 3.5), (z + 4.0, ytop - 3.5), (z + 4.3, ytop - 2.95)], 0.1, 0.5, 'steel_d', bone)
    return z1 + 0.24


def stock_skeleton(m, z, ytop, bone, mat='steel', ln=9.5, drop=4.2, pad='rubber'):
    """A skeleton/wire stock: two struts to a butt pad."""
    z1 = z + ln
    m.beam(z, ytop - 0.3, z1, ytop - 0.5, 0.42, 0.5, mat, bone)
    m.beam(z + 0.4, ytop - 1.6, z1, ytop - drop + 0.3, 0.36, 0.5, mat, bone)
    m.plate(z1, z1 + 0.5, ytop - drop, ytop, 1.0, mat, bone, rh=0.12, rl=0.12)
    m.box(-0.55, ytop - drop, z1 + 0.5, 0.55, ytop, z1 + 0.68, pad, bone=bone)
    m.bar(z + 3.0, z + 6.0, ytop - 0.15, ytop + 0.18, 0.9, 'poly', bone, ct=0.15)      # cheek pad
    return z1 + 0.68


def stock_precision(m, z, y, bone, mat='poly', ln=11.0, drop=5.4):
    """A precision rifle stock: adjustable cheek riser, butt hook, monopod stub. y = bore axis."""
    z1 = z + ln
    m.plate(z, z1, y - drop, y + 0.6, 1.5, mat, bone, fl=(ln * 0.45, drop - 2.4), rh=(0.25, 0.25))
    m.plate(z + 3.2, z1 - 2.4, y - drop + 1.1, y - 1.5, 1.56, 'bore', bone, fl=(1.4, 1.6), rl=(0.4, 0.4))   # the cut-out
    m.bar(z + 2.2, z1 - 2.0, y + 0.6, y + 1.25, 1.2, mat, bone, ct=0.3)            # cheek riser
    for zz in (z + 3.2, z1 - 3.2):
        m.pin(zz, y + 0.2, 0.2, half=0.75)
    m.box(-0.78, y - drop - 0.05, z1, 0.78, y + 0.65, z1 + 0.3, 'rubber', bone=bone)
    m.box(-0.3, y - drop - 0.7, z1 - 2.2, 0.3, y - drop, z1 - 1.5, 'steel_d', bone=bone)   # monopod
    return z1 + 0.3


def stock_folding(m, z, y, bone, mat='poly', ln=9.5, drop=5.2):
    """A side-folding polymer stock with a hinge block (SCAR/ACR pattern). y = top line."""
    z1 = z + ln
    m.plate(z, z + 1.3, y - 3.4, y, 1.7, 'steel_d', bone, c=0)                     # hinge
    m.pin(z + 0.65, y - 0.7, 0.24, half=0.86)
    m.pin(z + 0.65, y - 2.7, 0.24, half=0.86)
    m.plate(z + 1.3, z1, y - drop, y, 1.4, mat, bone, fl=(ln - 4.0, drop - 2.6), rh=(0.4, 0.3))
    m.plate(z + 3.4, z1 - 2.2, y - 2.6, y - 1.1, 1.46, 'bore', bone, fl=(0.8, 0.6), rl=(0.5, 0.5))
    m.bar(z + 2.4, z1 - 1.4, y, y + 0.55, 1.15, mat, bone, ct=0.25)                # cheek piece
    m.box(-0.72, y - drop - 0.05, z1, 0.72, y + 0.05, z1 + 0.26, 'rubber', bone=bone)
    return z1 + 0.26


# ------------------------------------------------------------------------------------------------ magazines
def mag_box(m, bone, z0, z1, ytop, ybot, w=1.1, mat='steel', lean=0.0, floor='steel_d', ribs=2, c=0.18, name=None):
    """A straight box magazine: top (feed lips) at ytop between z0 and z1, hanging to ybot; lean (degrees) rakes the
    bottom toward the muzzle."""
    f = m.frame(bone, (z0 + z1) / 2, ytop, -lean, name=name) if lean else bone
    m.post(ybot, ytop, z0, z1, w, mat, f, c=c)
    m.box(-w / 2 - 0.06, ybot - 0.18, z0 - 0.1, w / 2 + 0.06, ybot + 0.14, z1 + 0.1, floor, bone=f)
    for i in range(ribs):
        yy = ybot + (ytop - ybot) * (0.28 + 0.26 * i)
        m.box(-w / 2 - 0.03, yy, z0 + 0.25, w / 2 + 0.03, yy + 0.14, z1 - 0.25, floor, bone=f)
    return f


def mag_curved(m, bone, z0, z1, ytop, length, w=1.1, mat='steel', curve=28.0, segs=4, floor='steel_d', ribbed=True, name='ta_mag'):
    """A curved rifle magazine: `segs` straight pieces, each raked further toward the muzzle; total rake `curve` degrees."""
    seg = length / segs
    parent = bone
    y = ytop
    zc = (z0 + z1) / 2
    depth = z1 - z0
    zoff = 0.0
    for i in range(segs):
        ang = curve * (i + 0.5) / segs
        f = m.frame(bone, zc + zoff, y, -ang, name=f'{name}_{bone}_{i}')
        m.post(y - seg - 0.12, y + (0.0 if i else 0.0), zc + zoff - depth / 2, zc + zoff + depth / 2, w, mat, f, c=0.16)
        if ribbed:
            m.box(-w / 2 - 0.03, y - seg * 0.8, zc + zoff - depth / 2 + 0.3, w / 2 + 0.03, y - seg * 0.2, zc + zoff - depth / 2 + 0.5, floor, bone=f)
            m.box(-w / 2 - 0.03, y - seg * 0.8, zc + zoff + depth / 2 - 0.5, w / 2 + 0.03, y - seg * 0.2, zc + zoff + depth / 2 - 0.3, floor, bone=f)
        if i == segs - 1:
            m.box(-w / 2 - 0.06, y - seg - 0.3, zc + zoff - depth / 2 - 0.1, w / 2 + 0.06, y - seg - 0.05, zc + zoff + depth / 2 + 0.1, floor, bone=f)
        a = math.radians(ang)
        y -= seg * math.cos(a)
        zoff -= seg * math.sin(a)
    return (zc + zoff, y)


def mag_drum(m, bone, z0, z1, ytop, r=3.3, half=1.25, mat='steel', zc=None, yc=None, band=None):
    """A drum magazine: a feed tower up to ytop between z0 and z1, and the drum lying across the gun under it."""
    zc = (z0 + z1) / 2 - 0.6 if zc is None else zc
    yc = ytop - r - 1.9 if yc is None else yc
    m.post(yc + r * 0.6, ytop, z0, z1, 1.1, mat, bone, c=0.16)
    m.drum(-half, half, yc, zc, r, mat, bone)
    m.drum(-half - 0.14, half + 0.14, yc, zc, r * 0.82, 'steel_d', bone)
    m.drum(-half - 0.26, half + 0.26, yc, zc, r * 0.26, 'steel_l', bone)
    for a in (40, 160, 280):
        dz, dy = math.cos(math.radians(a)) * r * 0.97, math.sin(math.radians(a)) * r * 0.97
        m.cbox(0, yc + dy, zc + dz, half * 2 + 0.12, 0.5, 0.5, 'steel_l', bone=bone)
    m.box(-half - 0.3, yc - 0.12, zc - r * 0.5, -half - 0.26, yc + 0.12, zc + r * 0.5, 'steel_l', bone=bone)   # winding key
    if band:
        m.drum(-half - 0.05, half + 0.05, yc, zc, r * 1.02, band, bone, rz=r * 0.2)
    return zc, yc


# ------------------------------------------------------------------------------------------------ small things
def ejection_port(m, z0, z1, y0, y1, xface, bone=None, side=-1):
    """A dark opening on the right side of a receiver whose side face is at x = xface."""
    m.box(xface, y0, z0, xface + side * 0.03, y1, z1, 'bore', bone=bone)


def selector(m, z, y, xface, bone=None, side=1, ln=0.9, mat='steel_d'):
    """A fire selector lever on a receiver side."""
    m.oct('x', min(xface, xface + side * 0.2), max(xface, xface + side * 0.2), z, y, 0.2, mat, bone)
    m.box(xface + side * 0.02, y - 0.1, z - ln, xface + side * 0.16, y + 0.1, z, mat, bone=bone)
    m.box(xface, y - 0.06, z - ln - 0.02, xface + side * 0.03, y + 0.06, z - ln + 0.12, 'red', bone=bone)


def sling_loop(m, z, y, x, bone=None, r=0.32):
    m.path([(z - r, y), (z - r, y - r * 1.6), (z + r, y - r * 1.6), (z + r, y)], 0.09, 0.09, 'steel_d', bone, x=x)


def bipod(m, z, y, bone, ln=9.0, spread=0.5, back=True, mat='steel_d'):
    """A bipod folded along the barrel from its collar at z; legs run toward the receiver (back) or the muzzle."""
    m.bar(z - 0.5, z + 0.5, y - 0.75, y + 0.2, 1.1, mat, bone, c=0.2)
    d = 1 if back else -1
    for s in (-1, 1):
        m.beam(z, y - 0.6, z + d * ln, y - 0.85, 0.26, 0.26, mat, bone, x=s * spread)
        m.cbox(s * spread, y - 0.88, z + d * (ln + 0.25), 0.36, 0.42, 0.6, 'rubber', bone=bone)
    m.box(-spread, y - 0.95, z + d * ln * 0.55, spread, y - 0.78, z + d * ln * 0.55 + 0.3, mat, bone=bone)
