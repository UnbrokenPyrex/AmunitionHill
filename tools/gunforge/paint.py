"""Gun Forge texture painter, high-detail version.

Faces are painted at HD times the model's UV resolution (the PNG is HD x the geometry's texture_width; TaCZ maps UVs
by texture_width, so the extra pixels become finer detail). Every material gets a base ramp lit from above, soft
mottling, fine grain, bevelled edges with worn highlights, scuffs, and grime collecting low down. Long panels get
machined seams, receivers get an engraved maker's mark, polymer gets moulded panels and stippling, wood gets flowing
grain, glowing parts get a bright core.
"""
import numpy as np
from PIL import Image

HD = 2  # PNG pixels per UV pixel

FONT = {  # 3x5 pixel font for engravings
    'A': '010101111101101', 'B': '110101110101110', 'C': '011100100100011', 'D': '110101101101110', 'E': '111100110100111',
    'F': '111100110100100', 'G': '011100101101011', 'H': '101101111101101', 'I': '111010010010111', 'J': '001001001101010',
    'K': '101101110101101', 'L': '100100100100111', 'M': '101111111101101', 'N': '110101101101101', 'O': '010101101101010',
    'P': '110101110100100', 'Q': '010101101110011', 'R': '110101110101101', 'S': '011100010001110', 'T': '111010010010010',
    'U': '101101101101111', 'V': '101101101101010', 'W': '101101111111101', 'X': '101101010101101', 'Y': '101101010010010',
    'Z': '111001010100111', '0': '111101101101111', '1': '010110010010111', '2': '110001010100111', '3': '110001010001110',
    '4': '101101111001001', '5': '111100110001110', '6': '011100111101111', '7': '111001010010010', '8': '111101111101111',
    '9': '111101111001110', '.': '000000000000010', '-': '000000111000000', ' ': '000000000000000', '/': '001001010100100',
}


def hexc(h):
    h = h.lstrip('#')
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], np.float32)


def smooth_noise(rng, w, h, cell):
    """Value noise in [0, 1] with features about `cell` pixels across (a small random grid, upscaled bicubically)."""
    gw, gh = max(2, w // max(1, cell) + 2), max(2, h // max(1, cell) + 2)
    g = (rng.random((gh, gw)) * 255).astype(np.uint8)
    img = Image.fromarray(g, 'L').resize((w + cell, h + cell), Image.BICUBIC)
    a = np.asarray(img, np.float32)[:h, :w] / 255.0
    return a


def ramp_lerp(ramp, t):
    """t in [0, 1] -> colour along a 5-step ramp (dark to light)."""
    r = np.asarray(ramp, np.float32)
    t = np.clip(t, 0, 1) * (len(r) - 1)
    i = np.clip(t.astype(int), 0, len(r) - 2)
    f = (t - i)[..., None]
    return r[i] * (1 - f) + r[i + 1] * f


def engrave(a, text, x, y, color, shadow=None, mirror=False):
    h, w = a.shape[:2]
    cx = x
    glyphs = text[::-1] if mirror else text
    for ch in glyphs:
        bits = FONT.get(ch.upper(), FONT[' '])
        for r in range(5):
            for c in range(3):
                cc = 2 - c if mirror else c
                if bits[r * 3 + cc] == '1':
                    px, py = cx + c, y + r
                    if 0 <= px < w and 0 <= py < h:
                        a[py, px, :3] = color
                        if shadow is not None and py + 1 < h:
                            a[py + 1, px, :3] = np.minimum(a[py + 1, px, :3], shadow)
        cx += 4


def paint_face(img, rect, mat, face, pal, rng, dims, label=''):
    """rect = (x, y, w, h) in PNG pixels; dims = face size in model units (u, v)."""
    x0, y0, w, h = rect
    if w <= 0 or h <= 0:
        return
    kind, *opts = mat.split(':')
    a = np.zeros((h, w, 4), np.float32)
    a[..., 3] = 255
    yy = np.linspace(0, 1, h)[:, None] * np.ones((1, w))
    side = face not in ('up', 'down')
    big = w >= 10 and h >= 10

    # ---- light: up faces bright, down faces dark, sides lit from the top edge down
    if face == 'up':
        lit = 0.78 - 0.08 * yy
    elif face == 'down':
        lit = 0.22 + 0.05 * yy
    else:
        lit = 0.66 - 0.34 * yy
    mott = smooth_noise(rng, w, h, max(4, min(w, h) // 2 + 2)) - 0.5
    grain = rng.random((h, w)).astype(np.float32) - 0.5

    def base(ramp, spread=1.0, mott_amt=0.10, grain_amt=0.05):
        t = lit * spread + (1 - spread) * 0.5 + mott * mott_amt + grain * grain_amt
        a[..., :3] = ramp_lerp(ramp, t)

    def bevel(light=1.28, dark=0.62, width=1):
        """Highlight the top/left edges, darken the bottom/right ones (a chamfer catching the light)."""
        if w > 2 * width and h > 2 * width:
            a[:width, :, :3] *= light
            a[:, :width, :3] *= (light + 1) / 2
            a[-width:, :, :3] *= dark
            a[:, -width:, :3] *= (dark + 1) / 2
            if w > 6 and h > 6:
                a[width:width + 1, width:-width, :3] *= 1.07

    def wear(color, density=0.35, depth=3):
        """Worn edges: specks of the colour underneath (bare metal) along the borders, more at the corners."""
        if w < 4 or h < 4:
            return
        ys, xs = np.mgrid[0:h, 0:w]
        dist = np.minimum(np.minimum(xs, w - 1 - xs), np.minimum(ys, h - 1 - ys)).astype(np.float32)
        corner = np.minimum(np.minimum(xs, w - 1 - xs), 4) + np.minimum(np.minimum(ys, h - 1 - ys), 4)
        p = np.clip(1 - dist / depth, 0, 1) * density * (1.25 - corner / 10.0)
        m = rng.random((h, w)) < p
        m = m | (np.roll(m, 1, 1) & (rng.random((h, w)) < 0.6))  # chips come in little clusters
        a[m, :3] = color * (0.9 + 0.2 * rng.random((m.sum(), 1)))

    def scuffs(color, n):
        for _ in range(n):
            if w < 8 or h < 4:
                return
            sx, sy = int(rng.integers(0, w)), int(rng.integers(0, h))
            ln = int(rng.integers(3, max(4, min(w, 14))))
            dy = rng.choice([-1, 0, 0, 1])
            for k in range(ln):
                px, py = sx + k, sy + (k * dy) // 3
                if 0 <= px < w and 0 <= py < h:
                    a[py, px, :3] = a[py, px, :3] * 0.5 + color * 0.5

    def grime(amount=0.35):
        if not side:
            return
        g = np.clip((yy - 0.55) * 2.2, 0, 1) * (0.6 + 0.8 * (smooth_noise(rng, w, h, 3) - 0.3))
        a[..., :3] *= (1 - np.clip(g, 0, 1)[..., None] * amount)

    def seams(color_dark, n=1):
        """Machined panel lines across long faces."""
        if not side or dims[0] < 6 or h < 6:
            return
        for k in range(n):
            px = int(w * (0.25 + 0.5 * (k + 1) / (n + 1) + (rng.random() - 0.5) * 0.1))
            if 2 < px < w - 3:
                a[1:-1, px, :3] = color_dark
                a[1:-1, px + 1, :3] *= 1.18

    def screws(metal):
        if face not in ('east', 'west') or w < 14 or h < 6:
            return
        for px in (3, w - 5):
            py = h // 2 - 1
            a[py:py + 3, px:px + 3, :3] = metal[3]
            a[py, px:px + 3, :3] = metal[4]
            a[py + 2, px:px + 3, :3] = metal[1]
            a[py + 1, px:px + 3, :3] = metal[0]  # the slot

    metal = np.asarray(pal.metal, np.float32)

    if kind in ('metal', 'dark', 'steel'):
        ramp = np.asarray(pal.metal, np.float32)
        if kind == 'steel':
            ramp = ramp * 0.75 + np.array([200, 210, 220], np.float32) * 0.25
        if kind == 'dark':
            ramp = ramp * 0.68
        base(ramp, 0.9, 0.12, 0.06)
        if w > 8:  # brushed streaks along the length
            for _ in range(max(1, h // 3)):
                r_ = int(rng.integers(0, h))
                a[r_, :, :3] *= 1.0 + (rng.random() - 0.4) * 0.12
        bevel()
        wear(ramp[4] * 1.05, 0.05 if 'worn' not in opts else 0.3, 2 if 'worn' not in opts else 4)
        scuffs(ramp[4], 1 if 'worn' not in opts else 4)
        seams(ramp[0] * 0.8, 1 if dims[0] > 9 else 0)
        grime(0.28)
        if 'worn' in opts:
            rust = smooth_noise(rng, w, h, 3) > 0.72
            a[rust, :3] = a[rust, :3] * 0.4 + hexc('#6a3a1c') * 0.6
    elif kind == 'furniture':
        ramp = np.asarray(pal.furniture, np.float32)
        base(ramp, 0.75, 0.08, 0.10)
        stip = rng.random((h, w)) < 0.16
        a[stip, :3] *= 0.84
        if big and side:  # a moulded recessed panel
            mx, my = max(2, w // 8), max(2, h // 5)
            a[my:-my, mx:-mx, :3] *= 0.9
            a[my, mx:-mx, :3] *= 0.75
            a[-my - 1, mx:-mx, :3] *= 1.15
        bevel(1.22, 0.66)
        wear(ramp[4], 0.04, 2)
        grime(0.25)
    elif kind == 'accent':
        ramp = np.asarray(pal.accent, np.float32)
        base(ramp, 0.85, 0.12, 0.06)
        spk = rng.random((h, w)) < 0.05  # cerakote speckle
        a[spk, :3] *= 1.12
        bevel(1.25, 0.6)
        wear(metal[3], 0.08, 3)  # chips show the steel underneath
        scuffs(metal[4], 2)
        seams(ramp[0] * 0.7, 1 if dims[0] > 9 else 0)
        grime(0.3)
    elif kind == 'wood':
        wood = np.stack([hexc(c) for c in ('#3a1f10', '#5c3218', '#7a4522', '#9a5c30', '#b87842')])
        xs = np.linspace(0, 1, w)[None, :] * np.ones((h, 1))
        warp = smooth_noise(rng, w, h, max(3, h // 2)) * 3.0
        lines = np.sin((yy * h * 0.9 + warp * 4 + xs * 2.0) * 1.7)
        t = lit * 0.7 + 0.18 + lines * 0.08 + grain * 0.04
        a[..., :3] = ramp_lerp(wood, t)
        if w > 12 and h > 6 and rng.random() < 0.6:  # a knot
            kx, ky = int(rng.integers(3, w - 3)), int(rng.integers(2, h - 2))
            ys_, xs_ = np.mgrid[0:h, 0:w]
            d = np.hypot((xs_ - kx) / 2.2, ys_ - ky)
            a[d < 1.6, :3] *= 0.6
            ring = (d > 1.6) & (d < 2.6)
            a[ring, :3] *= 0.82
        # varnish sheen along the top
        if side and h > 4:
            a[1:2, :, :3] *= 1.2
        bevel(1.15, 0.7)
        grime(0.2)
    elif kind in ('brass', 'gold', 'copper'):
        ramps = {'brass': ('#4a3208', '#7a5410', '#b07f1e', '#e0b040', '#fff0a0'),
                 'gold': ('#5a3a00', '#9a6a08', '#d4a020', '#f4d050', '#fff4b0'),
                 'copper': ('#3a1608', '#6a2c10', '#a04a1c', '#d07038', '#f4b080')}
        ramp = np.stack([hexc(c) for c in ramps[kind]])
        base(ramp, 0.8, 0.14, 0.05)
        if side and h > 3:  # specular band
            b_ = max(1, h // 6)
            a[h // 4:h // 4 + b_, :, :3] = a[h // 4:h // 4 + b_, :, :3] * 0.5 + ramp[4] * 0.5
        tarnish = smooth_noise(rng, w, h, 3) > 0.74
        a[tarnish, :3] *= 0.75
        if kind == 'copper' and w > 4:
            for px in range(0, w, 2):
                a[:, px, :3] *= 0.78  # wire windings
        bevel(1.3, 0.62)
    elif kind == 'rubber':
        ramp = np.stack([hexc(c) for c in ('#0c0c0e', '#151518', '#1e1e22', '#28282e', '#34343c')])
        base(ramp, 0.7, 0.06, 0.08)
        for r_ in range(0, h, 3):
            a[r_, :, :3] *= 0.72
        bevel(1.15, 0.7)
    elif kind == 'rail':
        ramp = np.asarray(pal.metal, np.float32) * 0.85
        base(ramp, 0.8, 0.08, 0.06)
        if face == 'up':
            for px in range(0, w, 6):
                a[:, px:px + 2, :3] *= 0.5
        bevel(1.25, 0.55)
        wear(ramp[4], 0.06, 2)
    elif kind == 'vent':
        ramp = np.asarray(pal.metal, np.float32)
        base(ramp, 0.85, 0.08, 0.05)
        if side and w >= 10 and h >= 6:
            # rounded slots with a shadow at the top and a lit lower lip
            for px in range(3, w - 5, 7):
                a[2:-2, px:px + 4, :3] = ramp[0] * 0.55
                a[2:3, px:px + 4, :3] = ramp[0] * 0.35
                a[-3:-2, px:px + 4, :3] = ramp[3]
                a[2, px, :3] = a[2, px + 3, :3] = ramp[1]
        elif face == 'up' and w >= 8:
            for px in range(2, w - 3, 6):
                a[1:-1, px:px + 3, :3] = ramp[0] * 0.55
        bevel()
        wear(ramp[4], 0.04, 2)
        grime(0.25)
    elif kind == 'hazard':
        ys, xs = np.mgrid[0:h, 0:w]
        stripe = ((xs + ys) // max(3, h // 2)) % 2 == 0
        a[..., :3] = np.where(stripe[..., None], hexc('#f0c020'), hexc('#1a1a1a'))
        a[..., :3] *= (0.85 + 0.15 * (1 - yy))[..., None]
        wear(hexc('#6a6a6a'), 0.12, 3)
        bevel(1.15, 0.7)
    elif kind in ('glow', 'glass'):
        g = np.asarray(pal.glow, np.float32)
        ys, xs = np.mgrid[0:h, 0:w]
        cy, cx = (h - 1) / 2, (w - 1) / 2
        d = np.hypot((xs - cx) / max(cx, 1), (ys - cy) / max(cy, 1))
        core = np.clip(1 - d, 0, 1)
        a[..., :3] = g[0] * (1 - core[..., None]) + g[1] * core[..., None]
        flick = smooth_noise(rng, w, h, 2) > 0.7
        a[flick, :3] = a[flick, :3] * 0.4 + g[2] * 0.6
        a[core > 0.75, :3] = g[2]
        if kind == 'glass' and w > 3 and h > 3:
            a[:max(1, h // 8), :, :3] = a[:max(1, h // 8), :, :3] * 0.4 + g[2] * 0.6
            for k in range(min(w, h) // 2):  # a diagonal reflection
                if k < h and k + 2 < w:
                    a[k, k + 2, :3] = 255
            a[0, :, :3] *= 0.6
            a[-1, :, :3] *= 0.6
            a[:, 0, :3] *= 0.6
            a[:, -1, :3] *= 0.6
    elif kind == 'ice':
        ice = np.stack([hexc(c) for c in ('#3a6a9a', '#5a90c0', '#8ac0e8', '#c0e4ff', '#f4fbff')])
        base(ice, 0.6, 0.2, 0.05)
        for _ in range(max(1, (w + h) // 3)):
            px, py = int(rng.integers(0, w)), int(rng.integers(0, h))
            for i in range(int(rng.integers(2, 7))):
                if 0 <= py + i < h and 0 <= px + i < w:
                    a[py + i, px + i, :3] = 255
        bevel(1.1, 0.8)
    elif kind == 'crystal':
        g = np.asarray(pal.glow, np.float32)
        ramp = np.stack([g[0] * 0.4, g[0] * 0.7, g[0], g[1], g[2]])
        base(ramp, 0.7, 0.25, 0.05)
        ys, xs = np.mgrid[0:h, 0:w]
        facet = ((xs + ys) % max(3, w // 2)) == 0
        a[facet, :3] = g[2]
        bevel(1.3, 0.7)
    elif kind == 'bone':
        ramp = np.stack([hexc(c) for c in ('#5a5040', '#8a7c60', '#b8a888', '#d8ccb0', '#f0e8d8')])
        base(ramp, 0.6, 0.15, 0.08)
        cracks = smooth_noise(rng, w, h, 2) > 0.8
        a[cracks, :3] *= 0.7
        bevel(1.1, 0.75)
    else:
        base(np.asarray(pal.metal, np.float32), 0.9)
        bevel()

    # ---- options
    if 'screws' in opts:
        screws(metal)
    if 'stripe' in opts and face in ('east', 'west', 'up') and w >= 6:
        cx = w // 2
        a[:, max(0, cx - 1):cx + 1, :3] = np.asarray(pal.accent[3], np.float32)
    if 'grip' in opts and side and w >= 3 and h >= 6:
        ys, xs = np.mgrid[0:h, 0:w]
        diamond = ((xs + ys) % 4 == 0) | ((xs - ys) % 4 == 0)
        a[1:-1, 1:-1, :3][diamond[1:-1, 1:-1]] *= 0.68
        a[1:-1, 1:-1, :3][((xs + ys) % 4 == 2)[1:-1, 1:-1]] *= 1.1
    if 'text' in opts and face in ('east', 'west') and w >= 30 and h >= 9 and label:
        room = max(1, (w - 8) // 4)
        txt = label if len(label) <= room else label.split(' ', 2)[-1] if len(label.split(' ', 2)[-1]) <= room else label[:room]
        ty = max(2, h // 2 - 3)
        dark = a[ty, 2, :3] * 0.45
        light = np.minimum(a[ty, 2, :3] * 1.5 + 25, 255)
        engrave(a, txt, 4, ty, dark, light)
    img[y0:y0 + h, x0:x0 + w] = a.clip(0, 255).astype(np.uint8)
