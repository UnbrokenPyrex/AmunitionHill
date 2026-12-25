"""
Blockbench-style 3D block models for the Tycoon machines, generated as Java block-model JSON plus one pixel-art
texture atlas per machine (1 texel = 1 model pixel, like the TaCZ gun models).

Each model is a list of boxes. Every face of every box gets its own region of the atlas, painted procedurally from
its material (painted steel panels with rivets, chrome, brass, wood, firebrick, glowing screens, fire...). Parts
marked with `part=` are written as separate models; the mod's block-entity renderer animates them (the lathe chuck
spins, the mill head travels, the loader ram presses, the generator flywheel turns).

Machines face north (front at z = 0); the blockstate rotates them.
"""
import math
import random
import zlib
from collections import OrderedDict

import numpy as np
from PIL import Image

FRAMES = 8
HD = 2  # texture pixels per model pixel: block-model UVs are normalised, so the extra pixels are finer detail


def hexc(s):
    s = s.lstrip('#')
    return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16), 255)


def shades(*cols):
    return [hexc(c) for c in cols]


PAL = {
    'gunmetal': shades('#121417', '#22262b', '#33383f', '#4a5059', '#6b737d'),
    'dark': shades('#08090b', '#121417', '#1c1f23', '#282c31', '#3a3f45'),
    'olive': shades('#161a0e', '#2a311c', '#3e4729', '#56613a', '#727f4d'),
    'tan': shades('#2e2416', '#4e3e26', '#6f5b3a', '#927a52', '#b39b70'),
    'red': shades('#240606', '#470d0d', '#6e1717', '#962626', '#bf3c3c'),
    'brass': shades('#3d2a08', '#6e4e12', '#a8801f', '#d4aa3c', '#f2d67a'),
    'copper': shades('#3a1a0c', '#6e3417', '#a8552a', '#d47a45', '#f0a878'),
    'chrome': shades('#2c3036', '#555c65', '#848c96', '#b4bcc6', '#e8edf2'),
    'wood': shades('#2a1a0c', '#452c15', '#5f3f21', '#7a522d', '#966a3c'),
    'rubber': shades('#060606', '#101010', '#191919', '#222222', '#2e2e2e'),
    'brick': shades('#24100a', '#45190f', '#682616', '#8a3820', '#a8492b'),
    'ceramic': shades('#2a2622', '#45403a', '#625a51', '#7f766b', '#a39889'),
    'green': shades('#0b1f10', '#14381c', '#1f532b', '#2d7038', '#3f8f4a'),
    'flesh': shades('#1a0c1c', '#3a1838', '#5c2a4e', '#7e4262', '#a8687e'),
    'bone': shades('#3a3428', '#5e5644', '#857a62', '#ab9f84', '#d2c7aa'),
}


class Box:
    def __init__(self, frm, to, mat, part=None, faces=None, skip=(), rot=None):
        self.frm, self.to, self.mat, self.part = frm, to, mat, part
        self.faces = faces or {}
        self.skip = set(skip)
        self.rot = rot


DIRS = ['north', 'south', 'east', 'west', 'up', 'down']


def face_size(box, d):
    (x1, y1, z1), (x2, y2, z2) = box.frm, box.to
    w = {'north': x2 - x1, 'south': x2 - x1, 'east': z2 - z1, 'west': z2 - z1, 'up': x2 - x1, 'down': x2 - x1}[d]
    h = {'north': y2 - y1, 'south': y2 - y1, 'east': y2 - y1, 'west': y2 - y1, 'up': z2 - z1, 'down': z2 - z1}[d]
    return w, h


# ------------------------------------------------------------------------------------------------- painters
def _px(img, x, y, c):
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), c)


def _np_rng(rng):
    return np.random.default_rng(rng.randrange(1 << 30))


def _smooth(nr, w, h, cell):
    gw, gh = max(2, w // max(1, cell) + 2), max(2, h // max(1, cell) + 2)
    g = Image.fromarray((nr.random((gh, gw)) * 255).astype(np.uint8), 'L').resize((w + cell, h + cell), Image.BICUBIC)
    return np.asarray(g, np.float32)[:h, :w] / 255.0


def _ramp(pal, t):
    r = np.array([c[:3] for c in pal], np.float32)
    t = np.clip(t, 0, 1) * (len(r) - 1)
    i = np.clip(t.astype(int), 0, len(r) - 2)
    f = (t - i)[..., None]
    return r[i] * (1 - f) + r[i + 1] * f


def _put(img, x0, y0, a):
    img.paste(Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGBA'), (x0, y0))


def paint_panel(img, x0, y0, w, h, pal, rng, rivets=True, seams=False, side=True):
    """Painted steel plate: mottled paint lit from above, a bevelled edge, rivets, panel seams, chipped edges showing
    bare metal, grime and rain streaks low down, and now and then a stencilled label."""
    if w < 2 or h < 2:
        return paint_panel_px(img, x0, y0, w, h, pal, rng, rivets, seams, side)
    nr = _np_rng(rng)
    yy = np.linspace(0, 1, h)[:, None] * np.ones((1, w), np.float32)
    lit = (0.62 - 0.22 * yy) if side else np.full((h, w), 0.6, np.float32)
    t = lit + (_smooth(nr, w, h, max(3, min(w, h) // 2)) - 0.5) * 0.16 + (nr.random((h, w)) - 0.5) * 0.08
    a = np.zeros((h, w, 4), np.float32)
    a[..., 3] = 255
    a[..., :3] = _ramp(pal, t)
    o, d, m, l, hi = (np.array(c[:3], np.float32) for c in pal)
    e = HD
    if w > 2 * e and h > 2 * e:
        a[:e, :, :3] = l if side else m
        a[:, :e, :3] = l * 0.9 + m * 0.1
        a[-e:, :, :3] = d
        a[:, -e:, :3] = d
        a[:e, :e, :3] = hi
    if seams and w >= 12 * HD:
        for sx in range(8 * HD, w - 2 * HD, 8 * HD):
            a[e:-e, sx, :3] = d
            a[e:-e, sx + 1, :3] = l
    if rivets and w >= 6 * HD and h >= 6 * HD:
        for rx, ry in ((2 * e, 2 * e), (w - 2 * e - 2, 2 * e), (2 * e, h - 2 * e - 2), (w - 2 * e - 2, h - 2 * e - 2)):
            a[ry:ry + 2, rx:rx + 2, :3] = l
            a[ry, rx, :3] = hi
            a[ry + 1, rx + 1, :3] = o
            if ry + 2 < h:
                a[ry + 2, rx:rx + 2, :3] *= 0.7
    # chipped edges
    ys, xs = np.mgrid[0:h, 0:w]
    dist = np.minimum(np.minimum(xs, w - 1 - xs), np.minimum(ys, h - 1 - ys)).astype(np.float32)
    chip = (nr.random((h, w)) < np.clip(1 - dist / (2.0 * HD), 0, 1) * 0.045) & (dist >= e)
    a[chip, :3] = l * 0.55 + np.array(PAL['chrome'][2][:3], np.float32) * 0.45
    if side:
        # grime low down and rain streaks
        g = np.clip((yy - 0.5) * 2.0, 0, 1) * (0.5 + _smooth(nr, w, h, 3 * HD))
        a[..., :3] *= (1 - np.clip(g, 0, 1) * 0.35)[..., None]
        if h >= 6 * HD and w > 2 * e + 1:
            for _ in range(max(1, w // (6 * HD))):
                sx = int(nr.integers(e, w - e))
                ln = int(nr.integers(h // 4, h))
                a[e:min(h - e, e + ln), sx, :3] *= 0.82
        # a stencilled label on big plates
        if w >= 12 * HD and h >= 8 * HD and nr.random() < 0.35:
            lw, lh = min(w // 2, 7 * HD), 3 * HD
            lx, ly = int(nr.integers(2 * e, w - lw - 2 * e)), int(nr.integers(2 * e, h - lh - 2 * e))
            col = np.array([220, 200, 120] if nr.random() < 0.5 else [215, 215, 205], np.float32)
            a[ly:ly + lh, lx:lx + lw, :3] = a[ly:ly + lh, lx:lx + lw, :3] * 0.25 + col * 0.75
            for k in range(lx + 1, lx + lw - 1, 2):
                if nr.random() < 0.7:
                    a[ly + 1:ly + lh - 1, k, :3] *= 0.45
    _put(img, x0, y0, a)


def paint_panel_px(img, x0, y0, w, h, pal, rng, rivets=True, seams=False, side=True):
    o, d, m, l, hi = pal
    for y in range(h):
        for x in range(w):
            r = rng.random()
            c = d if r < 0.07 else l if r > 0.95 else m
            _px(img, x0 + x, y0 + y, c)
    if w >= 3 and h >= 3:
        for x in range(w):
            _px(img, x0 + x, y0, l if side else m)
            _px(img, x0 + x, y0 + h - 1, d)
        for y in range(h):
            _px(img, x0, y0 + y, l if y < h - 1 else d)
            _px(img, x0 + w - 1, y0 + y, d)
        _px(img, x0, y0, hi)
    if seams and w >= 12:
        for sx in range(8, w - 2, 8):
            for y in range(1, h - 1):
                _px(img, x0 + sx, y0 + y, d)
                _px(img, x0 + sx + 1, y0 + y, l)
    if rivets and w >= 6 and h >= 6:
        for rx, ry in ((1, 1), (w - 3, 1), (1, h - 3), (w - 3, h - 3)):
            _px(img, x0 + rx + 1, y0 + ry + 1, hi)
            _px(img, x0 + rx + 1, y0 + ry + 2, o)


def paint_metal(img, x0, y0, w, h, pal, rng, horizontal=True):
    """Polished round stock: a bright specular band along the long axis, soft falloff, faint tarnish."""
    if w < 2 or h < 2:
        return paint_metal_px(img, x0, y0, w, h, pal, rng, horizontal)
    nr = _np_rng(rng)
    across = h if horizontal else w
    t = (np.arange(across) / max(1, across - 1)).astype(np.float32)
    band = np.abs(t - 0.32)
    prof = np.clip(1.0 - band * 1.9, 0, 1) ** 1.6 * 0.85 + 0.12
    prof = prof + np.exp(-((t - 0.32) / 0.07) ** 2) * 0.25
    v = prof[:, None] * np.ones((1, w)) if horizontal else prof[None, :] * np.ones((h, 1))
    v = v + (nr.random((h, w)) - 0.5) * 0.05 - (_smooth(nr, w, h, 3 * HD) > 0.75) * 0.12
    a = np.zeros((h, w, 4), np.float32)
    a[..., 3] = 255
    a[..., :3] = _ramp(pal, v)
    _put(img, x0, y0, a)


def paint_metal_px(img, x0, y0, w, h, pal, rng, horizontal=True):
    """Polished round stock: a bright stripe along the long axis."""
    o, d, m, l, hi = pal
    across = h if horizontal else w
    for y in range(h):
        for x in range(w):
            t = (y if horizontal else x) / max(1, across - 1)
            band = abs(t - 0.35)
            c = hi if band < 0.12 else l if band < 0.3 else m if band < 0.55 else d
            if rng.random() < 0.04:
                c = l
            _px(img, x0 + x, y0 + y, c)


def paint_wood(img, x0, y0, w, h, pal, rng):
    o, d, m, l, hi = pal
    for y in range(h):
        offset = rng.randint(0, 5)
        for x in range(w):
            c = m
            if (x + offset) % 7 == 0:
                c = d
            elif rng.random() < 0.12:
                c = l
            if y % 4 == 3:
                c = o if x % 9 else d
            _px(img, x0 + x, y0 + y, c)


def paint_brick(img, x0, y0, w, h, pal, rng):
    o, d, m, l, hi = pal
    mortar = hexc('#3a3530')
    for y in range(h):
        for x in range(w):
            row = y // 3
            if y % 3 == 2 or (x + (2 if row % 2 else 0)) % 6 == 5:
                c = mortar
            else:
                r = rng.random()
                c = d if r < 0.2 else l if r > 0.85 else m
            _px(img, x0 + x, y0 + y, c)


def paint_noise(img, x0, y0, w, h, pal, rng):
    if w < 1 or h < 1:
        return
    nr = _np_rng(rng)
    t = 0.5 + (_smooth(nr, w, h, 2 * HD) - 0.5) * 0.3 + (nr.random((h, w)) - 0.5) * 0.35
    a = np.zeros((h, w, 4), np.float32)
    a[..., 3] = 255
    a[..., :3] = _ramp(pal, t)
    _put(img, x0, y0, a)


def paint_hazard_band(img, x0, y0, w, h, rng, base='olive'):
    paint_panel(img, x0, y0, w, h, PAL[base], rng, rivets=False, seams=True)
    yellow, black = hexc('#e0b020'), hexc('#161616')
    for y in range(max(0, h - 2 * HD), h):
        for x in range(w):
            _px(img, x0 + x, y0 + y, yellow if ((x + y) // (2 * HD)) % 2 == 0 else black)


def paint_vent(img, x0, y0, w, h, rng):
    paint_panel(img, x0, y0, w, h, PAL['gunmetal'], rng, rivets=False)
    if w >= 3 and h >= 3:
        for y in range(HD, h - HD):
            for x in range(HD, w - HD):
                k = y % (2 * HD)
                _px(img, x0 + x, y0 + y, PAL['dark'][0] if k >= HD else PAL['gunmetal'][3] if k == 0 else PAL['gunmetal'][2])


def paint_screen(img, x0, y0, w, h, rng, lit, frame):
    frame_c = PAL['dark'][1]
    for y in range(h):
        for x in range(w):
            _px(img, x0 + x, y0 + y, frame_c)
    if w < 3 or h < 3:
        return
    bg = hexc('#0b3036') if lit else hexc('#0a1216')
    for y in range(1, h - 1):
        for x in range(1, w - 1):
            _px(img, x0 + x, y0 + y, bg)
    if not lit:
        _px(img, x0 + 1, y0 + 1, hexc('#1c2a30'))
        return
    glow, bright = hexc('#36d8f0'), hexc('#bff8ff')
    lrng = random.Random(w * 31 + h)
    lines = [lrng.randint(1, max(1, w - 3)) for _ in range(32)]
    for y in range(1, h - 1):
        n = lines[(y + frame) % len(lines)]
        for x in range(1, min(w - 1, 1 + n)):
            _px(img, x0 + x, y0 + y, glow if (y + frame) % 3 else bright)
    _px(img, x0 + w - 2, y0 + 1, bright if frame % 2 else glow)


def _fire_color(v):
    stops = [hexc('#2a0802'), hexc('#7a1a04'), hexc('#d24a0a'), hexc('#ff9a1e'), hexc('#ffe27a'), hexc('#fff8d8')]
    return stops[max(0, min(len(stops) - 1, int(v * (len(stops) - 1) + 0.5)))]


def paint_fire(img, x0, y0, w, h, rng, lit, frame, molten=False):
    if not lit:
        for y in range(h):
            for x in range(w):
                r = rng.random()
                c = hexc('#1a1410') if r > 0.1 else hexc('#3a1408')
                if molten and r < 0.05:
                    c = hexc('#6a1c08')
                _px(img, x0 + x, y0 + y, c)
        return
    t = frame / FRAMES * 2 * math.pi
    for y in range(h):
        for x in range(w):
            if molten:
                v = 0.55 + 0.25 * math.sin(x * 1.3 + t) * math.cos(y * 1.1 - t) + 0.15 * math.sin((x + y) * 0.7 + 2 * t)
            else:
                v = (y + 1) / h * 0.9 + 0.25 * math.sin(x * 1.7 + t * 2) * math.sin(y * 0.9 - t) - 0.1
            _px(img, x0 + x, y0 + y, _fire_color(v))


def paint_fire_door(img, x0, y0, w, h, rng, lit, frame):
    paint_panel(img, x0, y0, w, h, PAL['gunmetal'], rng, rivets=True)
    if w >= 6 and h >= 5:
        paint_fire(img, x0 + 2, y0 + 2, w - 4, h - 4, rng, lit, frame)
        for x in range(2, w - 2):
            _px(img, x0 + x, y0 + 1, PAL['dark'][0])
        # grille bars
        for x in range(3, w - 2, 2):
            for y in range(2, h - 2):
                _px(img, x0 + x, y0 + y, PAL['dark'][1])


def paint_gauge(img, x0, y0, w, h, rng, lit, frame):
    paint_panel(img, x0, y0, w, h, PAL['dark'], rng, rivets=False)
    cx, cy = (w - 1) / 2, (h - 1) / 2
    r = min(w, h) / 2 - 0.6
    for y in range(h):
        for x in range(w):
            if (x - cx) ** 2 + (y - cy) ** 2 <= r * r:
                _px(img, x0 + x, y0 + y, hexc('#e8e2cf'))
    angle = (-0.8 + 1.6 * ((frame % FRAMES) / FRAMES)) if lit else -0.8
    for i in range(int(r) + 1):
        _px(img, x0 + int(round(cx + math.sin(angle) * i)), y0 + int(round(cy - math.cos(angle) * i)), hexc('#c02020'))


def paint_lamp(img, x0, y0, w, h, color, lit, frame):
    base = hexc(color)
    dim = tuple(int(c * 0.35) for c in base[:3]) + (255,)
    on = lit and frame % 4 != 3
    for y in range(h):
        for x in range(w):
            _px(img, x0 + x, y0 + y, base if on else dim)
    if on and w * h >= 4:
        _px(img, x0 + w // 2, y0 + h // 2, hexc('#ffffff'))


def paint_stripes(img, x0, y0, w, h, pal, step=2):
    o, d, m, l, hi = pal
    for y in range(h):
        for x in range(w):
            _px(img, x0 + x, y0 + y, l if (y // step) % 2 == 0 else d)


def paint_tslot(img, x0, y0, w, h, rng):
    paint_panel(img, x0, y0, w, h, PAL['gunmetal'], rng, rivets=False)
    for y in range(2, h - 1, 3):
        for x in range(1, w - 1):
            _px(img, x0 + x, y0 + y, PAL['dark'][0])


def paint_brass_pile(img, x0, y0, w, h, rng):
    paint_noise(img, x0, y0, w, h, PAL['dark'], rng)
    for y in range(0, h - 1, 2):
        for x in range((y // 2) % 2, w - 1, 2):
            _px(img, x0 + x, y0 + y, PAL['brass'][3])
            _px(img, x0 + x + 1, y0 + y, PAL['brass'][2])
            _px(img, x0 + x, y0 + y + 1, PAL['brass'][1])


def paint_mat(img, x0, y0, w, h, rng):
    paint_noise(img, x0, y0, w, h, PAL['green'], rng)
    for y in range(h):
        for x in range(w):
            if x % 4 == 0 or y % 4 == 0:
                _px(img, x0 + x, y0 + y, PAL['green'][3])


def paint_pegboard(img, x0, y0, w, h, rng):
    paint_noise(img, x0, y0, w, h, PAL['tan'], rng)
    for y in range(1, h, 2):
        for x in range(1, w, 2):
            _px(img, x0 + x, y0 + y, PAL['tan'][0])


def paint_flywheel(img, x0, y0, w, h, rng):
    paint_noise(img, x0, y0, w, h, PAL['dark'], rng)
    cx, cy = (w - 1) / 2, (h - 1) / 2
    for y in range(h):
        for x in range(w):
            dx, dy = x - cx, y - cy
            rr = math.hypot(dx, dy)
            if rr > min(w, h) / 2 - 1.2:
                _px(img, x0 + x, y0 + y, PAL['gunmetal'][3])
            elif abs(dx) < 0.8 or abs(dy) < 0.8:
                _px(img, x0 + x, y0 + y, PAL['chrome'][2])
            elif rr < 1.6:
                _px(img, x0 + x, y0 + y, PAL['chrome'][4])


def paint_glass_powder(img, x0, y0, w, h, rng):
    for y in range(h):
        for x in range(w):
            c = hexc('#5a6b78') if y < h * 0.4 else (hexc('#3b3f44') if rng.random() < 0.5 else hexc('#2c2f33'))
            if x == 0:
                c = hexc('#a8c4d4')
            _px(img, x0 + x, y0 + y, c)


def paint_blueprint(img, x0, y0, w, h, rng):
    base, line, hi = hexc('#1d4f8f'), hexc('#cfe3ff'), hexc('#7fb2ee')
    for y in range(h):
        for x in range(w):
            grid = (x % 4 == 0 or y % 4 == 0)
            _px(img, x0 + x, y0 + y, hexc('#2a5ea4') if grid else base)
    # a gun drawn on it: receiver, barrel, grip
    if w >= 10 and h >= 6:
        cy = y0 + h // 2 - 1
        for x in range(x0 + 2, x0 + w - 2):
            _px(img, x, cy, line)
        for x in range(x0 + 3, x0 + w // 2 + 1):
            _px(img, x, cy + 1, line)
            _px(img, x, cy - 1, hi)
        for y in range(cy + 1, min(y0 + h - 1, cy + 4)):
            _px(img, x0 + w // 2 - 2, y, line)
        _px(img, x0 + 2, cy + 1, line)
        _px(img, x0 + 2, cy + 2, line)
    for x in range(w):
        _px(img, x0 + x, y0, hexc('#f2f2e8'))
        _px(img, x0 + x, y0 + h - 1, hexc('#f2f2e8'))


def paint_blueprint_roll(img, x0, y0, w, h, rng):
    for y in range(h):
        for x in range(w):
            c = hexc('#2a64b0') if (x + y) % 3 else hexc('#1b4a8a')
            if y == 0:
                c = hexc('#5a98e6')
            _px(img, x0 + x, y0 + y, c)
    for x in range(0, w, 3):
        _px(img, x0 + x, y0 + h // 2, hexc('#e8f1ff'))


def paint_port(img, x0, y0, w, h, rng, kind):
    """Item port (blue, in/out chevrons) or power port (red, lightning bolt) plates on the multiblocks."""
    base = shades('#0e2a4a', '#174676', '#2265a8', '#3a86cf', '#8cc4f2') if kind == 'item' else \
        shades('#3a0e08', '#6e1a10', '#a82a18', '#d8482a', '#ffb070')
    o, d, m, l, hi = base
    for y in range(h):
        for x in range(w):
            _px(img, x0 + x, y0 + y, d if rng.random() < 0.08 else m)
    for x in range(w):
        _px(img, x0 + x, y0, (0, 0, 0, 255)); _px(img, x0 + x, y0 + h - 1, (0, 0, 0, 255))
        _px(img, x0 + x, y0 + 1, l); _px(img, x0 + x, y0 + h - 2, o)
    for y in range(h):
        _px(img, x0, y0 + y, (0, 0, 0, 255)); _px(img, x0 + w - 1, y0 + y, (0, 0, 0, 255))
        _px(img, x0 + 1, y0 + y, l); _px(img, x0 + w - 2, y0 + y, o)
    cx, cy = x0 + w // 2, y0 + h // 2
    sym = hexc('#f2f6fa') if kind == 'item' else hexc('#ffe14a')
    if kind == 'item':
        # two chevrons: in (left, pointing in) and out (right, pointing out)
        for i in range(-3, 4):
            _px(img, cx - 4 + abs(i), cy + i, sym)
            _px(img, cx + 2 + 3 - abs(i), cy + i, sym)
    else:
        for i, (dx, dy) in enumerate([(2, -5), (1, -4), (1, -3), (0, -2), (-1, -1), (0, -1), (1, -1), (2, -1), (1, 0),
                                      (0, 1), (0, 2), (-1, 3), (-2, 4), (-1, 2)]):
            _px(img, cx + dx, cy + dy, sym)
    for rx, ry in ((2, 2), (w - 3, 2), (2, h - 3), (w - 3, h - 3)):
        if w > 6 and h > 6:
            _px(img, x0 + rx, y0 + ry, hi)


def paint_grate(img, x0, y0, w, h, rng):
    pal = PAL['dark']
    for y in range(h):
        for x in range(w):
            _px(img, x0 + x, y0 + y, pal[3] if (x % 3 == 0 or y % 3 == 0) else pal[0])


def paint_notices(img, x0, y0, w, h, rng):
    """Cork board with pinned order slips."""
    cork = [hexc(c) for c in ('#7a5530', '#8f6a3c', '#a47c48', '#b8915a')]
    for y in range(h):
        for x in range(w):
            _px(img, x0 + x, y0 + y, cork[rng.randrange(len(cork))])
    papers = [hexc('#f2ecd8'), hexc('#e8dfb8'), hexc('#f6f6f0'), hexc('#d9e6f2')]
    ink = hexc('#5a5248')
    pins = [hexc('#d23a2a'), hexc('#2a6ad2'), hexc('#e0b030')]
    tries = 0
    placed = 0
    taken = set()
    while placed < max(2, (w * h) // 24) and tries < 60:
        tries += 1
        pw, ph = rng.randint(3, 5), rng.randint(4, 6)
        if pw >= w - 1 or ph >= h - 1:
            break
        px, py = rng.randint(1, w - pw - 1), rng.randint(1, h - ph - 1)
        cells = {(px + i, py + j) for i in range(pw) for j in range(ph)}
        if cells & taken:
            continue
        taken |= cells
        paper = papers[rng.randrange(len(papers))]
        for (cx, cy) in cells:
            _px(img, x0 + cx, y0 + cy, paper)
        for j in range(py + 2, py + ph - 1, 1):
            for i in range(px + 1, px + pw - 1):
                if rng.random() < 0.7:
                    _px(img, x0 + i, y0 + j, ink)
        _px(img, x0 + px + pw // 2, y0 + py, pins[rng.randrange(len(pins))])
        placed += 1


def paint_awning(img, x0, y0, w, h, rng):
    red, white = hexc('#b8302a'), hexc('#efe8dc')
    shade_r, shade_w = hexc('#8c2420'), hexc('#d6cfc2')
    for y in range(h):
        for x in range(w):
            stripe = (x // 2) % 2 == 0
            c = red if stripe else white
            if y == h - 1:
                c = shade_r if stripe else shade_w
            _px(img, x0 + x, y0 + y, c)


def paint_sensor(img, x0, y0, w, h, rng, lit):
    paint_panel(img, x0, y0, w, h, PAL['dark'], rng, rivets=False)
    cx, cy = x0 + w // 2, y0 + h // 2
    lens = hexc('#ff3a2a') if lit else hexc('#c02a20')
    for dx in (-1, 0):
        for dy in (-1, 0):
            _px(img, cx + dx, cy + dy, lens)
    _px(img, cx - 1, cy - 1, hexc('#ffb0a0'))


def paint_camo(img, x0, y0, w, h, rng):
    """Woodland camouflage over olive paint: blotches of dark green, brown and black."""
    paint_panel(img, x0, y0, w, h, PAL['olive'], rng, rivets=False)
    nr = _np_rng(rng)
    base = np.asarray(img.crop((x0, y0, x0 + w, y0 + h)), np.float32).copy()
    for col, thr in (([38, 58, 30], 0.62), ([74, 56, 34], 0.66), ([20, 22, 16], 0.72)):
        blob = _smooth(nr, w, h, max(3, min(w, h) // 3))
        base[blob > thr, :3] = base[blob > thr, :3] * 0.3 + np.array(col, np.float32) * 0.7
    _put(img, x0, y0, base)


def paint_stencil(img, x0, y0, w, h, rng):
    """An olive crate panel with yellow stencilled markings (a band and a block of 'letters')."""
    paint_panel(img, x0, y0, w, h, PAL['olive'], rng, rivets=w >= 8 * HD)
    if w < 6 * HD or h < 5 * HD:
        return
    a = np.asarray(img.crop((x0, y0, x0 + w, y0 + h)), np.float32).copy()
    yel = np.array([214, 186, 72], np.float32)
    bx0, bx1 = w // 5, w - w // 5
    by = h // 3
    lh = max(2, 2 * HD)
    for k in range(bx0, bx1):
        if (k - bx0) % (2 * HD + 1) < 2 * HD and rng.random() < 0.92:
            a[by:by + lh, k, :3] = a[by:by + lh, k, :3] * 0.2 + yel * 0.8
    for k in range(bx0, bx1):
        if (k - bx0) % (3 * HD) < 2 * HD and rng.random() < 0.8:
            a[by + lh + HD:by + lh + HD + max(1, HD), k, :3] = a[by + lh + HD:by + lh + HD + max(1, HD), k, :3] * 0.3 + yel * 0.7
    _put(img, x0, y0, a)


def paint_flesh(img, x0, y0, w, h, rng, lit, frame):
    """A diseased, pulsing mass: mottled purple tissue with dark veins and sickly green spots."""
    nr = _np_rng(rng)
    t = 0.45 + (_smooth(nr, w, h, max(2, min(w, h) // 3)) - 0.5) * 0.6 + (nr.random((h, w)) - 0.5) * 0.12
    a = np.zeros((h, w, 4), np.float32)
    a[..., 3] = 255
    a[..., :3] = _ramp(PAL['flesh'], t)
    veins = _smooth(nr, w, h, max(2, min(w, h) // 4))
    v = np.abs(veins - 0.5) < 0.035
    a[v, :3] = a[v, :3] * 0.35
    spots = _smooth(nr, w, h, max(2, min(w, h) // 5)) > 0.72
    pulse = 0.75 + 0.25 * math.sin(frame / FRAMES * math.tau) if lit else 0.6
    a[spots, :3] = a[spots, :3] * 0.3 + np.array([120, 210, 70], np.float32) * 0.7 * pulse
    _put(img, x0, y0, a)


def paint_lens(img, x0, y0, w, h, rng, lit):
    """A searchlight lens: concentric rings of ribbed glass, blazing white when lit."""
    a = np.zeros((h, w, 4), np.float32)
    a[..., 3] = 255
    ys, xs = np.mgrid[0:h, 0:w]
    cx, cy = (w - 1) / 2.0, (h - 1) / 2.0
    d = np.sqrt(((xs - cx) / max(1.0, w / 2.0)) ** 2 + ((ys - cy) / max(1.0, h / 2.0)) ** 2)
    ring = (np.floor(d * 5) % 2).astype(np.float32)
    if lit:
        base = np.array([255, 246, 220], np.float32)
        a[..., :3] = base * (1.0 - 0.12 * ring)[..., None] * np.clip(1.15 - d * 0.35, 0.7, 1.0)[..., None]
    else:
        base = np.array([120, 132, 140], np.float32)
        a[..., :3] = base * (0.75 + 0.25 * ring)[..., None] * np.clip(1.1 - d * 0.4, 0.5, 1.0)[..., None]
        hl = (xs < cx) & (ys < cy) & (d > 0.45) & (d < 0.6)
        a[hl, :3] = [215, 225, 235]
    _put(img, x0, y0, a)


def paint(img, mat, rect, face, rng, lit, frame):
    x0, y0, w, h = rect
    side = face not in ('up', 'down')
    if mat in ('gunmetal', 'olive', 'tan', 'red', 'dark'):
        paint_panel(img, x0, y0, w, h, PAL[mat], rng, rivets=mat != 'dark', seams=mat == 'olive', side=side)
    elif mat in ('chrome', 'brass', 'copper'):
        paint_metal(img, x0, y0, w, h, PAL[mat], rng, horizontal=w >= h)
    elif mat == 'wood':
        paint_wood(img, x0, y0, w, h, PAL['wood'], rng)
    elif mat == 'brick':
        paint_brick(img, x0, y0, w, h, PAL['brick'], rng)
    elif mat in ('rubber', 'ceramic'):
        paint_noise(img, x0, y0, w, h, PAL[mat], rng)
    elif mat == 'hazard_band':
        paint_hazard_band(img, x0, y0, w, h, rng)
    elif mat == 'vent':
        paint_vent(img, x0, y0, w, h, rng)
    elif mat == 'screen':
        paint_screen(img, x0, y0, w, h, rng, lit, frame)
    elif mat == 'fire_door':
        paint_fire_door(img, x0, y0, w, h, rng, lit, frame)
    elif mat == 'molten':
        paint_fire(img, x0, y0, w, h, rng, lit, frame, molten=True)
    elif mat == 'gauge':
        paint_gauge(img, x0, y0, w, h, rng, lit, frame)
    elif mat.startswith('lamp_'):
        paint_lamp(img, x0, y0, w, h, {'lamp_red': '#ff3a2a', 'lamp_green': '#52ff6a', 'lamp_amber': '#ffb020'}[mat], lit, frame)
    elif mat == 'coil':
        paint_stripes(img, x0, y0, w, h, PAL['copper'])
    elif mat == 'tslot':
        paint_tslot(img, x0, y0, w, h, rng)
    elif mat == 'brass_pile':
        paint_brass_pile(img, x0, y0, w, h, rng)
    elif mat == 'mat':
        paint_mat(img, x0, y0, w, h, rng)
    elif mat == 'pegboard':
        paint_pegboard(img, x0, y0, w, h, rng)
    elif mat == 'flywheel':
        paint_flywheel(img, x0, y0, w, h, rng)
    elif mat == 'glass_powder':
        paint_glass_powder(img, x0, y0, w, h, rng)
    elif mat == 'blueprint':
        paint_blueprint(img, x0, y0, w, h, rng)
    elif mat == 'blueprint_roll':
        paint_blueprint_roll(img, x0, y0, w, h, rng)
    elif mat in ('port_item', 'port_energy'):
        paint_port(img, x0, y0, w, h, rng, mat[5:])
    elif mat == 'grate':
        paint_grate(img, x0, y0, w, h, rng)
    elif mat == 'notices':
        paint_notices(img, x0, y0, w, h, rng)
    elif mat == 'awning':
        paint_awning(img, x0, y0, w, h, rng)
    elif mat == 'sensor':
        paint_sensor(img, x0, y0, w, h, rng, lit)
    elif mat == 'camo':
        paint_camo(img, x0, y0, w, h, rng)
    elif mat == 'stencil':
        paint_stencil(img, x0, y0, w, h, rng)
    elif mat == 'flesh':
        paint_flesh(img, x0, y0, w, h, rng, lit, frame)
    elif mat == 'bone':
        paint_noise(img, x0, y0, w, h, PAL['bone'], rng)
    elif mat == 'lens':
        paint_lens(img, x0, y0, w, h, rng, lit)
    else:
        raise ValueError(mat)


GLOWING = {'screen', 'fire_door', 'molten', 'lamp_red', 'lamp_green', 'lamp_amber', 'gauge', 'lens', 'flesh'}


# ------------------------------------------------------------------------------------------------- building
def _face_mat(box, d):
    return box.faces.get(d, box.mat)


def pack(boxes):
    faces = []
    for bi, b in enumerate(boxes):
        for d in DIRS:
            if d in b.skip:
                continue
            w, h = face_size(b, d)
            if w <= 0 or h <= 0:
                continue
            faces.append((bi, d, max(1, math.ceil(w - 1e-6)), max(1, math.ceil(h - 1e-6))))
    for size in (64, 128, 256, 512):
        rects = {}
        x = y = row_h = 0
        ok = True
        for bi, d, w, h in sorted(faces, key=lambda f: (-f[3], -f[2])):
            if x + w > size:
                x, y, row_h = 0, y + row_h, 0
            if y + h > size:
                ok = False
                break
            rects[(bi, d)] = (x, y, w, h)
            x += w
            row_h = max(row_h, h)
        if ok:
            return size, rects
    raise ValueError('model too big for a 512 atlas')


def build(name, boxes, animated_glow=True):
    """Returns dict with textures {'off': Image, 'on': Image (strip) or None} and models {key: json}."""
    size, rects = pack(boxes)
    has_glow = any(_face_mat(b, d) in GLOWING for b in boxes for d in DIRS)

    def texture(lit, frame):
        img = Image.new('RGBA', (size * HD, size * HD), (0, 0, 0, 0))
        for (bi, d), rect in rects.items():
            rng = random.Random(zlib.crc32(f'{name}/{bi}/{d}'.encode()))
            paint(img, _face_mat(boxes[bi], d), tuple(v * HD for v in rect), d, rng, lit, frame)
        return img

    off = texture(False, 0)
    on = None
    if has_glow:
        strip = Image.new('RGBA', (size * HD, size * HD * FRAMES))
        for f in range(FRAMES):
            strip.paste(texture(True, f), (0, f * size * HD))
        on = strip

    def element(bi, tex_key, glow):
        b = boxes[bi]
        el = OrderedDict([('from', [round(v, 3) for v in b.frm]), ('to', [round(v, 3) for v in b.to])])
        if b.rot:
            el['rotation'] = OrderedDict([('angle', b.rot[0]), ('axis', b.rot[1]), ('origin', b.rot[2])])
        faces = OrderedDict()
        for d in DIRS:
            if (bi, d) not in rects:
                continue
            x, y, w, h = rects[(bi, d)]
            fw, fh = face_size(b, d)
            k = 16.0 / size
            uv = [round(x * k, 4), round(y * k, 4), round((x + fw) * k, 4), round((y + fh) * k, 4)]
            face = OrderedDict([('uv', uv), ('texture', '#' + tex_key)])
            if glow and _face_mat(b, d) in GLOWING:
                face['forge_data'] = OrderedDict([('block_light', 15), ('sky_light', 15), ('ambient_occlusion', False)])
            faces[d] = face
        el['faces'] = faces
        return el

    def model(part_filter, tex, glow=False, parent=None):
        els = [element(i, 't', glow) for i, b in enumerate(boxes) if part_filter(b)]
        m = OrderedDict()
        if parent:
            m['parent'] = parent
        m['textures'] = OrderedDict([('t', tex), ('particle', tex)])
        m['elements'] = els
        return m

    return dict(size=size, off=off, on=on, has_glow=has_glow, model=model,
                parts=sorted({b.part for b in boxes if b.part}))


# ------------------------------------------------------------------------------------------------- the machines
def B(frm, to, mat, **kw):
    return Box(frm, to, mat, **kw)


def legs(x1, x2, z1, z2, top, mat='dark', t=2):
    return [B((x, 0, z), (x + t, top, z + t), mat) for x in (x1, x2 - t) for z in (z1, z2 - t)]


MACHINES = OrderedDict()

MACHINES['rifling_lathe'] = legs(1, 15, 3, 13, 5) + [
    B((0, 5, 3), (16, 8, 13), 'olive', faces={'north': 'hazard_band'}),
    B((5, 8, 4), (16, 9, 6), 'chrome'), B((5, 8, 10), (16, 9, 12), 'chrome'),
    B((0, 8, 3), (5, 15, 13), 'olive'),
    B((0.5, 15, 4), (4.5, 16, 12), 'gunmetal'),
    B((1, 10, 2), (4, 13, 3), 'dark', faces={'north': 'screen'}),
    B((1, 8.5, 2.5), (2, 9.5, 3), 'lamp_green'), B((3, 8.5, 2.5), (4, 9.5, 3), 'lamp_red'),
    B((0, 9, 13), (4, 14, 16), 'dark', faces={'east': 'vent', 'west': 'vent', 'south': 'vent'}),
    # spinning chuck and the barrel blank being rifled
    B((5, 9, 5.5), (7, 14, 10.5), 'chrome', part='spindle'),
    B((7, 13.2, 7.5), (8, 14, 8.5), 'dark', part='spindle'), B((7, 9, 7.5), (8, 9.8, 8.5), 'dark', part='spindle'),
    B((7, 11, 5.5), (8, 12, 6.3), 'dark', part='spindle'), B((7, 11, 9.7), (8, 12, 10.5), 'dark', part='spindle'),
    B((8, 11, 7.5), (13, 12, 8.5), 'gunmetal', part='spindle'),
    # carriage, cross slide, tool post
    B((8, 9, 3.5), (11, 10, 12.5), 'gunmetal'),
    B((8.5, 10, 3.5), (10.5, 10.8, 7), 'gunmetal'),
    B((9, 10.8, 4), (10, 12.6, 6.5), 'dark'),
    B((9.2, 11.2, 6.5), (9.8, 11.8, 7.5), 'chrome'),
    # tailstock
    B((13, 9, 5), (16, 13, 11), 'olive'),
    B((12, 11, 7.5), (13, 12, 8.5), 'chrome'),
    B((14, 13, 7.5), (15, 14.5, 8.5), 'chrome'),
    # apron and handwheel
    B((6, 5.5, 2), (12, 8, 3), 'gunmetal'),
    B((7, 6, 1), (9, 8, 2), 'dark'), B((7.6, 6.6, 0.5), (8.4, 7.4, 1), 'chrome'),
]

MACHINES['arms_fabricator'] = [
    B((1, 1, 1), (15, 4, 15), 'olive', faces={'north': 'hazard_band'}),
    B((0, 0, 0), (2, 1, 2), 'dark'), B((14, 0, 0), (16, 1, 2), 'dark'), B((0, 0, 14), (2, 1, 16), 'dark'), B((14, 0, 14), (16, 1, 16), 'dark'),
    B((2, 0, 2), (14, 1, 14), 'dark'),
    B((4, 4, 11), (12, 16, 15), 'olive'),
    B((5, 5, 10.5), (6, 15, 11), 'chrome'), B((10, 5, 10.5), (11, 15, 11), 'chrome'),
    B((2, 4, 2), (14, 6, 11), 'gunmetal', faces={'up': 'tslot'}),
    B((5, 6, 4), (11, 7, 8), 'dark'),
    B((6.5, 7, 5), (9.5, 8, 7.5), 'chrome'),
    # travelling head (slides left and right while machining)
    B((5, 12, 4), (11, 15, 11), 'olive', part='head'),
    B((6, 9, 5), (10, 12, 9), 'gunmetal', part='head'),
    B((6, 15, 5), (10, 16, 9), 'dark', part='head', faces={'east': 'vent', 'west': 'vent', 'north': 'vent'}),
    B((10, 9.5, 6), (11, 10.5, 8), 'copper', part='head'),
    B((7.5, 7.2, 6.5), (8.5, 9, 7.5), 'chrome', part='bit'),
    # control screen on an arm
    B((13.5, 4, 1.5), (14.5, 8, 2.5), 'dark'),
    B((12, 8, 1), (16, 13, 2.5), 'dark', faces={'north': 'screen'}),
    B((13.5, 13, 1.5), (14.5, 14, 2.5), 'lamp_green'),
]

MACHINES['cartridge_loader'] = [
    B((1, 0, 1), (15, 2, 15), 'dark'),
    B((2, 2, 1.5), (8, 5, 6.5), 'gunmetal', faces={'up': 'brass_pile'}),
    B((9, 2, 10), (13, 12, 14), 'tan'),
    B((7, 12, 6), (13, 14, 14), 'tan'),
    B((8, 14, 7), (11, 16, 10), 'glass_powder', faces={'up': 'dark'}),
    B((11.5, 12, 11.5), (12.5, 16, 12.5), 'brass'),
    B((9.5, 11.5, 7.5), (10.5, 12, 8.5), 'chrome'),
    # shell plate (indexes round) with cases on it
    B((7, 7, 5), (13, 8, 11), 'brass', part='plate'),
    B((7.5, 8, 7.5), (8.5, 9.5, 8.5), 'brass', part='plate'), B((11.5, 8, 7.5), (12.5, 9.5, 8.5), 'brass', part='plate'),
    B((9.5, 8, 5.5), (10.5, 9.5, 6.5), 'brass', part='plate'), B((9.5, 8, 9.5), (10.5, 9.5, 10.5), 'brass', part='plate'),
    B((9.5, 2, 7.5), (10.5, 7, 8.5), 'chrome'),
    # toolhead / ram (presses down)
    B((8, 9.6, 5.5), (12, 11.5, 10.5), 'gunmetal', part='ram'),
    B((8.6, 9.2, 7.6), (9.4, 9.6, 8.4), 'dark', part='ram'), B((10.6, 9.2, 5.9), (11.4, 9.6, 6.7), 'dark', part='ram'),
    # operating handle
    B((13, 11, 7.5), (15, 12, 8.5), 'dark'),
    B((14, 5, 7.5), (15, 12, 8.5), 'dark'),
    B((13.5, 3.8, 7), (15.5, 5.2, 9), 'rubber'),
    B((13, 1, 0.5), (14, 2, 1), 'lamp_green'),
]

MACHINES['arms_foundry'] = [
    B((1, 0, 2), (15, 11, 15), 'brick'),
    B((2, 0.5, 1), (14, 10, 2), 'gunmetal', faces={'north': 'fire_door'}),
    B((1.5, 11, 2.5), (14.5, 12, 14.5), 'gunmetal'),
    B((5, 12, 6), (11, 14, 7), 'ceramic'), B((5, 12, 11), (11, 14, 12), 'ceramic'),
    B((5, 12, 7), (6, 14, 11), 'ceramic'), B((10, 12, 7), (11, 14, 11), 'ceramic'),
    B((6, 12, 7), (10, 13.4, 11), 'ceramic', faces={'up': 'molten'}),
    B((11, 12, 12), (14, 16, 15), 'dark', faces={'up': 'vent'}),
    B((12, 7, 0.5), (14, 9, 1), 'gauge'),
    B((0, 3, 8), (1, 11, 10), 'copper'), B((0, 10.6, 8), (2, 11.6, 10), 'copper'),
    B((2.5, 8.5, 0.5), (3.5, 9.5, 1), 'lamp_amber'),
]

MACHINES['combustion_generator'] = [
    B((0, 0, 2), (16, 2, 14), 'dark'),
    B((2, 2, 3), (11, 10, 13), 'olive', faces={'west': 'vent', 'south': 'vent'}),
    B((3, 10, 4), (6, 13, 12), 'gunmetal', faces={'east': 'vent', 'west': 'vent'}),
    B((7, 10, 4), (10, 13, 12), 'gunmetal', faces={'east': 'vent', 'west': 'vent'}),
    B((4, 13, 9), (6, 16, 11), 'dark', faces={'up': 'vent'}),
    B((4, 3, 2), (9, 8, 3), 'gunmetal', faces={'north': 'fire_door'}),
    B((11.5, 2.5, 3), (12.5, 11.5, 13), 'dark', part='flywheel', faces={'east': 'flywheel', 'west': 'flywheel'}),
    B((12.5, 6, 7), (13, 8, 9), 'chrome', part='flywheel'),
    B((11, 6.5, 7.5), (11.5, 7.5, 8.5), 'chrome'),
    B((13, 2, 5), (16, 9, 11), 'copper', faces={'north': 'coil', 'south': 'coil', 'east': 'coil'}),
    B((14, 9, 6), (15, 10, 7), 'brass'), B((14, 9, 9), (15, 10, 10), 'brass'),
    B((12, 2, 0.5), (16, 6, 2.5), 'gunmetal', faces={'north': 'gauge'}),
    B((13, 6, 1), (14, 7, 2), 'lamp_red'),
]

MACHINES['vehicle_bay'] = [
    # floor plate with hazard edge and wheel chocks
    B((0, 0, 0), (16, 1, 16), 'dark'),
    B((1, 1, 1), (15, 1.5, 15), 'gunmetal', faces={'up': 'tslot', 'north': 'hazard_band', 'south': 'hazard_band'}),
    # gantry: two posts and a beam across the top
    B((0, 1, 6.5), (2, 15, 9.5), 'olive'), B((14, 1, 6.5), (16, 15, 9.5), 'olive'),
    B((0, 14, 6), (16, 16, 10), 'olive', faces={'north': 'hazard_band', 'south': 'hazard_band'}),
    B((0.5, 1, 9.5), (1.5, 4, 10.5), 'lamp_amber'),
    # a small tank hull on the stand being built
    B((3, 1.5, 3), (13, 2.5, 13), 'dark'),
    B((3.5, 2.5, 2.5), (12.5, 6, 13.5), 'olive'),
    B((2.5, 2.5, 3), (3.5, 4.5, 13), 'rubber'), B((12.5, 2.5, 3), (13.5, 4.5, 13), 'rubber'),
    B((4.5, 6, 3.5), (11.5, 7, 9), 'olive'),
    B((5.5, 6, 6), (10.5, 8.5, 11), 'olive'),
    B((7.5, 7, 0.5), (8.5, 8, 6), 'gunmetal'),
    # hoist (rides along the beam) with its chain and hook
    B((6, 12.5, 6.5), (10, 14, 9.5), 'gunmetal', part='hoist'),
    B((7.7, 10.5, 7.7), (8.3, 12.5, 8.3), 'chrome', part='hoist'),
    B((7, 9.8, 7.4), (9, 10.5, 8.6), 'dark', part='hoist'),
    # welding arm and its control box
    B((13, 1.5, 12), (15, 5, 15), 'dark', faces={'north': 'screen'}),
    B((13.5, 5, 12.5), (14.5, 9, 13.5), 'gunmetal'),
    B((11, 8.5, 12.5), (14.5, 9.5, 13.5), 'gunmetal'),
    B((10.5, 7.2, 12.6), (11.5, 9.5, 13.4), 'copper'),
    B((13.5, 9, 12.5), (14.5, 10, 13.5), 'lamp_green'),
]

# ---- extra detail: pipes, cables, bands, bolts and plates on top of the base shapes
MACHINES['arms_foundry'] += [
    B((0.7, 2.6, 1.7), (15.3, 3.4, 15.3), 'gunmetal', skip=('down',)),          # steel bands round the brickwork
    B((0.7, 7.6, 1.7), (15.3, 8.4, 15.3), 'gunmetal', skip=('down',)),
    B((7.2, 13.2, 5.3), (8.8, 13.8, 6.0), 'ceramic'),                           # crucible pour spout
    B((11.5, 16, 12.5), (13.5, 16.4, 14.5), 'dark'),                            # stack cap
    B((1.5, 10.2, 0.5), (3.0, 11.0, 1.0), 'brass'),                             # nameplate
    B((14.2, 1.0, 3.0), (15.6, 2.0, 7.0), 'copper', rot=(22.5, 'x', (14.9, 1.5, 5.0))),  # gas feed
]
MACHINES['rifling_lathe'] += [
    B((12.6, 9.0, 11.3), (13.1, 13.5, 11.8), 'copper'),                         # coolant line and nozzle
    B((11.0, 13.0, 11.3), (13.1, 13.5, 11.8), 'copper'),
    B((10.8, 11.8, 11.0), (11.3, 13.5, 11.8), 'brass'),
    B((5.5, 8.0, 3.2), (15.5, 8.3, 3.6), 'chrome'),                             # lead screw
    B((0.2, 5.2, 2.8), (1.0, 6.0, 13.2), 'rubber'),                             # cable along the bed
    B((1.2, 9.2, 13.2), (3.0, 13.0, 13.6), 'notices'),                          # spec sheet on the motor housing
]
MACHINES['arms_fabricator'] += [
    B((14.1, 4.0, 2.6), (14.6, 8.0, 3.1), 'rubber'),                            # cable up the screen arm
    B((2.5, 4.0, 15.0), (13.5, 4.6, 15.6), 'rubber'),                           # cable tray at the back
    B((11.0, 4.0, 11.5), (12.0, 12.0, 12.5), 'chrome'),                         # guide rail and coolant pipe
    B((4.5, 13.0, 10.2), (5.0, 15.5, 10.7), 'copper'),
    B((1.2, 1.5, 0.6), (4.0, 3.5, 0.9), 'brass'),                               # nameplate
    B((12.0, 1.5, 0.6), (14.5, 3.5, 0.9), 'hazard_band'),
]
MACHINES['cartridge_loader'] += [
    B((12.6, 12.0, 6.4), (13.2, 16.0, 7.0), 'brass'),                           # primer feed tube
    B((12.4, 15.6, 6.2), (13.4, 16.2, 7.2), 'chrome'),
    B((2.5, 5.0, 2.0), (7.5, 5.4, 6.0), 'chrome'),                              # case tray rim
    B((9.0, 2.0, 14.0), (13.0, 3.0, 15.0), 'dark'),
    B((1.5, 1.2, 0.6), (4.5, 1.8, 0.9), 'brass'),                               # nameplate
]
MACHINES['combustion_generator'] += [
    B((4.2, 16.0, 9.2), (5.8, 16.6, 10.8), 'dark'),                             # exhaust cap
    B((9.5, 4.0, 13.0), (10.2, 9.5, 13.7), 'copper'),                           # fuel line
    B((10.2, 9.0, 13.0), (13.0, 9.7, 13.7), 'copper'),
    B((2.5, 8.5, 2.6), (5.5, 9.5, 2.9), 'brass'),                               # nameplate
    B((14.0, 9.0, 9.0), (14.5, 11.0, 9.5), 'rubber'),                           # output cable
    B((14.0, 11.0, 9.0), (16.0, 11.5, 9.5), 'rubber'),
]
MACHINES['vehicle_bay'] += [
    B((0.3, 14.3, 7.4), (0.7, 15.7, 8.6), 'chrome'),                            # gantry pulleys and cable
    B((15.3, 14.3, 7.4), (15.7, 15.7, 8.6), 'chrome'),
    B((1.0, 15.0, 7.8), (15.0, 15.2, 8.2), 'dark'),
    B((3.0, 1.5, 0.3), (6.0, 3.0, 0.6), 'hazard_band'),                         # floor warning plates
    B((10.0, 1.5, 0.3), (13.0, 3.0, 0.6), 'hazard_band'),
    B((13.8, 5.0, 14.2), (14.2, 10.0, 14.6), 'rubber'),                         # welder hose
]

# Arms Recycler: a hopper over two crusher drums, a chute and a gauge on the front.
MACHINES['arms_recycler'] = [
    B((0, 0, 1), (16, 2, 15), 'dark'),
    B((1, 2, 2), (15, 9, 14), 'olive', faces={'east': 'vent', 'west': 'vent'}),
    B((2, 9, 3), (14, 10, 13), 'gunmetal'),
    B((2, 10, 3), (14, 14, 4), 'gunmetal'), B((2, 10, 12), (14, 14, 13), 'gunmetal'),
    B((2, 10, 4), (3, 14, 12), 'gunmetal'), B((13, 10, 4), (14, 14, 12), 'gunmetal'),
    B((3, 10, 4.6), (13, 12.4, 7.6), 'chrome'), B((3, 10, 8.4), (13, 12.4, 11.4), 'chrome'),
    B((1.5, 13.6, 2.5), (14.5, 14.4, 3.2), 'hazard_band'),
    B((3, 3.5, 1), (8, 8, 2), 'gunmetal', faces={'north': 'gauge'}),
    B((10, 6.5, 1.4), (11, 7.5, 2), 'lamp_red'),
    B((9.5, 2, 0.4), (14, 5, 2), 'dark', faces={'north': 'vent'}),
    B((3, 2.4, 1.6), (6, 3.0, 1.9), 'brass'),
    B((15, 3, 6), (16, 7, 10), 'copper'),
]

# Ordnance Press: a hydraulic ram between two columns over a tray of shells, powder hopper at the back.
MACHINES['ordnance_press'] = [
    B((0, 0, 1), (16, 2, 15), 'dark', faces={'north': 'hazard_band'}),
    B((1, 2, 2), (15, 5, 14), 'gunmetal', faces={'up': 'tslot'}),
    B((1.5, 5, 3), (3.5, 14, 5), 'chrome'), B((12.5, 5, 3), (14.5, 14, 5), 'chrome'),
    B((1.5, 5, 11), (3.5, 14, 13), 'chrome'), B((12.5, 5, 11), (14.5, 14, 13), 'chrome'),
    B((1, 14, 2), (15, 16, 14), 'olive', faces={'north': 'gauge'}),
    B((6, 9, 6), (10, 14, 10), 'dark'),
    B((5, 7.5, 5), (11, 9, 11), 'gunmetal'),
    B((4.5, 5, 6.5), (6, 7, 8), 'brass'), B((7.2, 5, 6.5), (8.8, 7, 8), 'brass'), B((10, 5, 6.5), (11.5, 7, 8), 'brass'),
    B((4.5, 5, 9), (6, 7, 10.5), 'brass'), B((10, 5, 9), (11.5, 7, 10.5), 'brass'),
    B((5.5, 16, 10), (10.5, 16.6, 13.5), 'red'),
    B((2.5, 9, 1.4), (3.5, 10, 2), 'lamp_amber'),
    B((12, 2.4, 1.6), (14.5, 3.0, 1.9), 'brass'),
]

# Tesla Coil: a copper winding on a ceramic post with a chrome discharge ball.
TESLA_COIL = [
    B((3, 0, 3), (13, 2, 13), 'gunmetal', faces={d: 'hazard_band' for d in ('north', 'south', 'east', 'west')}),
    B((5, 2, 5), (11, 4, 11), 'dark', faces={'south': 'port_energy'}),
    B((7, 4, 7), (9, 13, 9), 'ceramic'),
    B((5.5, 4.6, 5.5), (10.5, 11, 10.5), 'copper', faces={d: 'coil' for d in ('north', 'south', 'east', 'west')}),
    B((6, 11, 6), (10, 12, 10), 'dark'),
    B((6, 13, 6), (10, 16, 10), 'chrome'),
    B((5, 14, 7), (11, 15, 9), 'chrome'), B((7, 14, 5), (9, 15, 11), 'chrome'),
    B((11.2, 2.4, 6), (11.8, 3.4, 7), 'lamp_amber'),
]

BENCH = legs(1, 15, 1, 15, 10, 'gunmetal') + [
    B((1, 3, 2), (15, 4, 14), 'wood'),
    B((3, 4, 4), (8, 7, 9), 'red'), B((5, 7, 6), (6, 7.6, 7), 'dark'),
    B((0, 10, 0), (16, 12, 16), 'wood'),
    B((2, 12, 2), (14, 12.3, 12), 'mat'),
    B((0.5, 12, 1), (4, 14, 4), 'dark'), B((1, 12.5, 0.5), (3.5, 14.5, 1), 'chrome'),
    B((1, 12, 14.5), (15, 16, 15.5), 'pegboard'),
    B((3, 12.5, 14), (4, 15.5, 14.5), 'chrome'),
    B((11, 12.5, 14), (11.8, 15, 14.5), 'wood'), B((10, 15, 13.8), (13, 15.8, 14.5), 'dark'),
    B((6, 12.5, 14), (7, 13.5, 14.5), 'red'), B((6.3, 13.5, 14.1), (6.7, 15.5, 14.4), 'chrome'),
    B((12, 12, 10), (15, 13.5, 13), 'gunmetal', faces={'up': 'brass_pile'}),
]


# Drafting Table: a tilted drawing board on a wooden stand, with a blueprint pinned on it, a desk lamp and rulers.
DRAFTING = legs(1, 15, 2, 14, 8, 'wood') + [
    B((1, 3, 3), (15, 4, 13), 'wood'),
    B((0, 8, 1), (16, 9.5, 15), 'wood'),
    # the board, tilted towards the user (front at z = 0)
    B((1, 9.5, 2), (15, 10.5, 14), 'wood', faces={'up': 'blueprint'}, rot=(22.5, 'x', (8, 9.5, 8))),
    B((1, 9.2, 1), (15, 10.2, 2), 'chrome', rot=(22.5, 'x', (8, 9.5, 8))),
    # rolled blueprints in a rack under the board
    B((3, 4, 9), (13, 6, 11), 'blueprint_roll'),
    B((4, 6, 9.5), (12, 7.5, 10.5), 'blueprint_roll'),
    # desk lamp on the back corner
    B((12.5, 10.5, 12.5), (14.5, 11, 14.5), 'dark'),
    B((13.3, 11, 13.3), (13.7, 15, 13.7), 'chrome'),
    B((11.5, 14.5, 12.5), (14, 15.5, 14), 'dark'),
    B((12, 13.8, 12.8), (13.5, 14.5, 13.7), 'lamp_amber'),
    # T-square and pencil
    B((2, 10.6, 3), (3, 11, 12), 'brass', rot=(22.5, 'x', (8, 9.5, 8))),
    B((9, 10.6, 5), (13, 10.9, 5.5), 'red', rot=(22.5, 'x', (8, 9.5, 8))),
]


# Sentry Turret: a braced tripod and turntable (the block model), a yoke that turns ("head") and a tilting gun cradle
# with a sensor ("cradle"); the gun itself is drawn by the block entity renderer. Front (the way it aims) is north.
TURRET = [
    B((1, 0, 1), (15, 1.5, 15), 'gunmetal', faces={d: 'hazard_band' for d in ('north', 'south', 'east', 'west')}),
    B((0, 0, 6), (2, 2.5, 10), 'dark'), B((14, 0, 6), (16, 2.5, 10), 'dark'),
    B((6, 0, 0), (10, 2.5, 2), 'dark'), B((6, 0, 14), (10, 2.5, 16), 'dark'),
    B((4.5, 1.5, 4.5), (11.5, 8.5, 11.5), 'olive', faces={'south': 'port_energy'}),
    B((5, 8.5, 5), (11, 9.5, 11), 'gunmetal', faces={'up': 'vent'}),
    B((4, 9.5, 4), (12, 11, 12), 'dark'),
    # head: turns with the target
    B((4.5, 11, 4.5), (11.5, 12, 11.5), 'gunmetal', part='head'),
    B((3, 11.5, 6), (4.5, 15.5, 10), 'olive', part='head'), B((11.5, 11.5, 6), (13, 15.5, 10), 'olive', part='head'),
    B((12.5, 11.5, 9), (15.5, 14.5, 13), 'olive', faces={'east': 'hazard_band'}, part='head'),
    B((13, 14.5, 10), (15, 15, 12), 'brass', part='head'),
    # cradle: tilts with the gun
    B((5, 12, 5.5), (11, 13, 10.5), 'dark', part='cradle'),
    B((4.5, 12.5, 7), (11.5, 14.5, 9), 'gunmetal', part='cradle'),
    B((6.5, 14.5, 3.5), (9.5, 16.5, 6.5), 'dark', faces={'north': 'sensor'}, part='cradle'),
    B((7.5, 16.5, 5), (8.5, 18, 6), 'chrome', part='cradle'),
]

# Order Board: a cork notice board with pinned order slips, on two posts under a small roof.
ORDER_BOARD = [
    B((1, 0, 7), (3, 17, 9), 'wood'), B((13, 0, 7), (15, 17, 9), 'wood'),
    B((2.5, 4, 7.5), (13.5, 15, 8.5), 'wood', faces={'north': 'notices', 'south': 'notices'}),
    B((2, 15, 7), (14, 16, 9), 'wood'),
    B((0.5, 16.5, 5.5), (15.5, 17.5, 10.5), 'red'),
    B((3, 2, 6.5), (13, 3, 9.5), 'wood'),
    B((4, 11, 6.8), (7, 14, 7.5), 'blueprint'),
]

# Trading Post: a market stall - counter with goods and a cash box, striped awning on posts.
TRADING_POST = [
    B((0, 0, 3), (16, 9, 14), 'wood'),
    B((-0.5, 9, 2.5), (16.5, 10, 14.5), 'wood'),
    B((1, 10, 4), (5, 13, 8), 'wood'), B((1.5, 13, 4.5), (4.5, 13.5, 7.5), 'tan'),
    B((6, 10, 4), (10, 11.5, 7), 'gunmetal', faces={'up': 'brass_pile'}),
    B((11, 10, 4.5), (15, 12.5, 8), 'red', faces={'north': 'screen'}),
    B((2, 10, 9), (14, 11, 13), 'mat'),
    B((0, 10, 12.5), (1.5, 21, 14), 'wood'), B((14.5, 10, 12.5), (16, 21, 14), 'wood'),
    B((0, 10, 2.5), (1.5, 16, 4), 'wood'), B((14.5, 10, 2.5), (16, 16, 4), 'wood'),
    B((-1, 20.5, 1), (17, 21.5, 15), 'awning', rot=(-22.5, 'x', (8, 21, 14))),
    B((-1, 19, 0.5), (17, 21, 1.5), 'awning', rot=(-22.5, 'x', (8, 21, 14))),
]

# Evac Beacon (Operation Last Stand): a rugged field transmitter on a base plate - control panel with a screen, handles, a
# folding dish, and a tall antenna mast with a red strobe on top.
EVAC_BEACON = [
    B((1, 0, 1), (15, 2, 15), 'gunmetal', faces={d: 'hazard_band' for d in ('north', 'south', 'east', 'west')}),
    B((3, 2, 3), (13, 9, 13), 'olive', faces={'north': 'screen'}),
    B((2.5, 8.5, 2.5), (13.5, 9.5, 13.5), 'dark'),
    B((2, 4, 6), (3, 7, 10), 'dark'), B((13, 4, 6), (14, 7, 10), 'dark'),
    B((4, 9.5, 4), (12, 10.5, 12), 'gunmetal', faces={'up': 'vent'}),
    B((7.25, 10.5, 7.25), (8.75, 21, 8.75), 'gunmetal'),
    B((6.75, 14, 6.75), (9.25, 14.5, 9.25), 'dark'), B((6.75, 18, 6.75), (9.25, 18.5, 9.25), 'dark'),
    B((6.5, 21, 6.5), (9.5, 23.5, 9.5), 'red'),
    B((10, 10.5, 9.5), (13.5, 13.5, 10.5), 'chrome', rot=(22.5, 'x', (11.75, 10.5, 10))),
    B((11.5, 10.5, 10), (12, 12, 10.5), 'dark'),
    B((4, 9.5, 11), (6, 12, 12), 'brass'),
]


# ------------------------------------------------------------------------------------------------- base defence
# Landmine: a flat camouflaged disc (two crossed slabs) with a steel pressure plate and fuse on top.
LANDMINE = [
    B((5, 0, 3.5), (11, 1.1, 12.5), 'camo'), B((3.5, 0, 5), (12.5, 1.1, 11), 'camo'),
    B((4.25, 0, 4.25), (11.75, 1.2, 11.75), 'camo'),
    B((5.5, 1.1, 5.5), (10.5, 1.7, 10.5), 'olive'),
    B((7, 1.7, 7), (9, 2.3, 9), 'chrome'),
    B((10.5, 0.5, 7.5), (13, 1.0, 8.5), 'dark'),
]

# Claymore: a curved camouflaged box on folding legs, the stencilled front facing north (the way it fires), a detonator
# on top with its wire trailing back.
CLAYMORE = [
    B((4.5, 2.5, 7), (11.5, 8, 9.5), 'camo', faces={'north': 'stencil'}),
    B((2.6, 2.5, 7.6), (4.8, 8, 10), 'camo', rot=(22.5, 'y', (4.8, 5, 8.8))),
    B((11.2, 2.5, 7.6), (13.4, 8, 10), 'camo', rot=(-22.5, 'y', (11.2, 5, 8.8))),
    B((4, 0, 8.5), (4.6, 2.8, 9.1), 'dark', rot=(22.5, 'x', (4.3, 2.6, 8.8))),
    B((11.4, 0, 8.5), (12, 2.8, 9.1), 'dark', rot=(22.5, 'x', (11.7, 2.6, 8.8))),
    B((4, 0, 10.2), (4.6, 2.8, 10.8), 'dark', rot=(-22.5, 'x', (4.3, 2.6, 10.5))),
    B((11.4, 0, 10.2), (12, 2.8, 10.8), 'dark', rot=(-22.5, 'x', (11.7, 2.6, 10.5))),
    B((7.4, 8, 8), (8.6, 9.4, 9), 'brass'),
    B((7.75, 8.6, 9), (8.25, 9.0, 13), 'dark'),
    B((7.5, 0, 12.5), (8.5, 0.6, 15), 'dark'),
]

# Spotlight: a base plate and pedestal (static), a yoke that turns (head), and the lamp drum that tilts on its axle at
# y = 11 (lamp), its lens facing north.
SPOTLIGHT = [
    B((3, 0, 3), (13, 2, 13), 'gunmetal', faces={d: 'hazard_band' for d in ('north', 'south', 'east', 'west')}),
    B((6, 2, 6), (10, 6, 10), 'dark', faces={'south': 'port_energy'}),
    B((5, 6, 5), (11, 7, 11), 'gunmetal'),
    B((4, 7, 6.5), (12, 8, 9.5), 'olive', part='head'),
    B((3, 7, 7), (4.5, 13, 9), 'olive', part='head'), B((11.5, 7, 7), (13, 13, 9), 'olive', part='head'),
    B((4.5, 8.5, 3.5), (11.5, 13.5, 12), 'olive', faces={'up': 'vent'}, part='lamp'),
    B((5.25, 9.25, 3), (10.75, 12.75, 3.5), 'lens', part='lamp'),
    B((4.5, 13, 2.5), (11.5, 13.5, 3.5), 'gunmetal', part='lamp'), B((4.5, 8.5, 2.5), (11.5, 9.25, 3.5), 'gunmetal', part='lamp'),
    B((4.5, 9.25, 2.5), (5.25, 13, 3.5), 'gunmetal', part='lamp'), B((10.75, 9.25, 2.5), (11.5, 13, 3.5), 'gunmetal', part='lamp'),
    B((5.5, 9.5, 12), (10.5, 12.5, 13.5), 'vent', part='lamp'),
    B((3.5, 10.5, 7.5), (4.5, 11.5, 8.5), 'chrome', part='lamp'), B((11.5, 10.5, 7.5), (12.5, 11.5, 8.5), 'chrome', part='lamp'),
    B((7.25, 13.5, 6), (8.75, 14.5, 10), 'dark', part='lamp'),
]

# Supply crate: a stencilled olive crate with dark corner posts, straps over the lid and rope handles; the signal version
# carries a burning red flare stick on the lid.
SUPPLY_CRATE = [
    B((1.5, 0, 1.5), (14.5, 12.5, 14.5), 'olive', faces={'north': 'stencil', 'south': 'stencil'}),
    B((1, 12.5, 1), (15, 13.5, 15), 'olive', faces={'up': 'wood'}),
    B((1, 0, 1), (2.5, 13, 2.5), 'dark'), B((13.5, 0, 1), (15, 13, 2.5), 'dark'),
    B((1, 0, 13.5), (2.5, 13, 15), 'dark'), B((13.5, 0, 13.5), (15, 13, 15), 'dark'),
    B((4, 13.5, 1), (5.5, 14, 15), 'dark'), B((10.5, 13.5, 1), (12, 14, 15), 'dark'),
    B((0.5, 7, 6), (1, 8, 10), 'tan'), B((15, 7, 6), (15.5, 8, 10), 'tan'),
    B((7.25, 14, 7.25), (8.75, 17.5, 8.75), 'lamp_red', part='flare'),
    B((7, 13.9, 7), (9, 14.6, 9), 'dark', part='flare'),
]

# Zombie nest: a heaving mound of diseased flesh round a ribcage, with glowing pustules.
ZOMBIE_NEST = [
    B((1.5, 0, 1.5), (14.5, 5.5, 14.5), 'flesh'),
    B((3, 5, 3), (13, 9.5, 13), 'flesh', rot=(22.5, 'y', (8, 7, 8))),
    B((5, 9, 5), (11, 12.5, 11), 'flesh'),
    B((2, 2, 7), (14, 3.2, 8.2), 'bone'), B((2.5, 5, 7.2), (13.5, 6, 8.2), 'bone', rot=(-22.5, 'z', (8, 5.5, 7.7))),
    B((4, 7, 7.3), (12, 7.8, 8.1), 'bone', rot=(22.5, 'z', (8, 7.4, 7.7))),
    B((1, 0, 11), (4, 3, 14), 'flesh'), B((12, 0, 1.5), (15, 2.5, 4.5), 'flesh'),
    B((7, 12, 7), (9, 13, 9), 'bone'),
]


# ------------------------------------------------------------------------------------------------- multiblocks
# 3x3x3 machines drawn by the core block in the middle: model space runs -16..32 on every axis (the vanilla limit).
# Ports sit where the formed structure has them: item ports in the middle of each side (the Arms Machinery spots),
# power ports on the top and bottom centre (the Power Coils).
def multiblock_frame(wall='olive', trim='gunmetal'):
    side_faces = {d: 'hazard_band' for d in ('north', 'south', 'east', 'west')}
    boxes = [
        # base: plinth with a hazard band, underside with the bottom power port
        B((-15.5, -15, -15.5), (31.5, -12, 31.5), trim, faces=side_faces),
        B((-15.5, -16, -15.5), (31.5, -15, 0), 'dark'), B((-15.5, -16, 16), (31.5, -15, 31.5), 'dark'),
        B((-15.5, -16, 0), (0, -15, 16), 'dark'), B((16, -16, 0), (31.5, -15, 16), 'dark'),
        B((0, -16, 0), (16, -15, 16), 'dark', faces={'down': 'port_energy'}),
        # roof deck (machinery sits on it) with the top power port in the middle
        B((-15.5, 24, -15.5), (31.5, 27, 31.5), trim),
        B((-12, 27, -12), (28, 28, 0), 'grate'), B((-12, 27, 16), (28, 28, 28), 'grate'),
        B((-12, 27, 0), (0, 28, 16), 'grate'), B((16, 27, 0), (28, 28, 16), 'grate'),
        B((0, 27, 0), (16, 28, 16), 'dark', faces={'up': 'port_energy'}),
    ]
    # corner towers and railings
    for x0 in (-16, 28):
        for z0 in (-16, 28):
            boxes.append(B((x0, -12, z0), (x0 + 4, 32, z0 + 4), trim, faces={'up': 'vent'}))
    boxes += [B((-12, 30, -15), (28, 31, -14), 'chrome'), B((-12, 30, 30), (28, 31, 31), 'chrome'),
              B((-15, 30, -12), (-14, 31, 28), 'chrome'), B((30, 30, -12), (31, 31, 28), 'chrome')]
    # walls (inset) with an item port plate in the middle of each side
    boxes += [
        B((-12, -12, -15), (28, 24, -12), wall),
        B((-12, -12, 28), (28, 24, 31), wall),
        B((-15, -12, -12), (-12, 24, 28), wall),
        B((28, -12, -12), (31, 24, 28), wall),
        B((1, 1, -16), (15, 15, -15), 'port_item', skip=('south',)),
        B((1, 1, 31), (15, 15, 32), 'port_item', skip=('north',)),
        B((-16, 1, 1), (-15, 15, 15), 'port_item', skip=('east',)),
        B((31, 1, 1), (32, 15, 15), 'port_item', skip=('west',)),
    ]
    return boxes


def front(x1, y1, x2, y2, mat, **kw):
    """A plate on the front wall (z = -16)."""
    return B((x1, y1, -16), (x2, y2, -15), mat, skip=('south',), **kw)


MULTIBLOCKS = OrderedDict()

MULTIBLOCKS['industrial_foundry'] = multiblock_frame('brick', 'gunmetal') + [
    # furnace doors, gauges and a status screen on the front; chimney and crucible on the roof; copper feed pipes
    front(-10, -10, -1, 0, 'gunmetal', faces={'north': 'fire_door'}), front(17, -10, 26, 0, 'gunmetal', faces={'north': 'fire_door'}),
    front(-10, 17, -4, 23, 'gauge'), front(20, 17, 26, 23, 'gauge'),
    front(2, 17, 14, 23, 'dark', faces={'north': 'screen'}),
    front(-6, 3, -3, 5, 'lamp_amber'), front(19, 3, 22, 5, 'lamp_amber'),
    B((-11, 28, 17), (-3, 32, 25), 'brick', faces={'up': 'vent'}),
    B((18, 28, -10), (26, 31, -2), 'ceramic', faces={'up': 'molten'}),
    B((-16, 18, -8), (-15, 20, 24), 'copper', skip=('east',)), B((31, 18, -8), (32, 20, 24), 'copper', skip=('west',)),
]

MULTIBLOCKS['precision_lathe'] = multiblock_frame('olive', 'gunmetal') + [
    # long bed window, vents, status lamps; gantry rails and a coil housing on the roof
    front(-11, 17, 27, 23, 'dark', faces={'north': 'screen'}),
    front(-11, -8, -2, -1, 'gunmetal', faces={'north': 'vent'}), front(18, -8, 27, -1, 'gunmetal', faces={'north': 'vent'}),
    front(-8, 3, -5, 5, 'lamp_green'), front(21, 3, 24, 5, 'lamp_red'),
    B((-11, 28, -9), (27, 30, -7), 'chrome'), B((-11, 28, 23), (27, 30, 25), 'chrome'),
    B((17, 28, -7), (23, 31, 23), 'gunmetal', faces={'up': 'tslot'}),
    B((-11, 28, 3), (-4, 32, 13), 'copper', faces={'north': 'coil', 'south': 'coil', 'east': 'coil', 'west': 'coil'}),
]

MULTIBLOCKS['ammunition_plant'] = multiblock_frame('tan', 'gunmetal') + [
    # roof hoppers of brass and powder, a belt window, ammo crates, brass feed lines
    B((-11, 28, -11), (-2, 32, -2), 'gunmetal', faces={'up': 'brass_pile'}),
    B((18, 28, -11), (27, 32, -2), 'gunmetal', faces={'up': 'glass_powder'}),
    B((18, 28, 18), (27, 32, 27), 'gunmetal', faces={'up': 'brass_pile'}),
    front(-11, 17, 27, 23, 'dark', faces={'north': 'screen'}),
    front(-11, -9, -1, -1, 'brass'), front(17, -9, 27, -1, 'brass'),
    front(-8, 3, -5, 5, 'lamp_green'), front(21, 3, 24, 5, 'lamp_amber'),
    B((-16, -12, 20), (-15, 22, 24), 'brass', skip=('east',)), B((31, -12, 20), (32, 22, 24), 'brass', skip=('west',)),
]

MULTIBLOCKS['assembly_line'] = multiblock_frame('olive', 'dark') + [
    # twin control screens and a hazard rail on the front; a robot arm and parts racks on the roof
    front(-11, 17, -1, 23, 'dark', faces={'north': 'screen'}), front(17, 17, 27, 23, 'dark', faces={'north': 'screen'}),
    front(-11, -9, 27, -6, 'gunmetal', faces={'north': 'hazard_band'}),
    front(-8, 3, -5, 5, 'lamp_green'), front(21, 3, 24, 5, 'lamp_green'),
    B((18, 28, 18), (26, 30, 26), 'gunmetal'), B((21, 30, 21), (23, 32, 23), 'chrome'),
    B((-11, 28, -10), (13, 30, -6), 'chrome'),
    B((-11, 28, 19), (11, 31, 26), 'red'),
    B((-11, 28, 3), (-4, 32, 13), 'gunmetal', faces={'up': 'vent'}),
]


def validate(boxes):
    for b in boxes:
        for v in list(b.frm) + list(b.to):
            assert -16 <= v <= 32, (b.frm, b.to)
        for i in range(3):
            assert b.to[i] >= b.frm[i], (b.frm, b.to)
