"""High-detail art for the armed undead: 128x128 skins (twice the vanilla resolution, same layout) and a 3D gear layer.

    python3 tools/enemy_art.py   # writes the textures, the gear model (Java) and a preview sheet to /tmp/enemy_art.png

The skins keep the 64x64 zombie layout at 2x, so the vanilla zombie model maps them as is. The gear layer is extra
geometry on top of the body: backpacks, pouches, pauldrons, capes, fuel tanks, gas masks, battery packs. It never
covers what the mobs' real tactical armour already draws (helmets, vests), so it stays on top of the armour layer.
Generated: assets/tacztycoon/textures/entity/enemy/<kind>.png, .../enemy/gear/<kind>.png and
src/main/java/com/tacztycoon/client/render/EnemyGear.java.
"""
import math
import os
import random

import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, 'src/main/resources/assets/tacztycoon')
JAVA = os.path.join(ROOT, 'src/main/java/com/tacztycoon/client/render/EnemyGear.java')

S = 2  # scale over the vanilla 64x64 layout
PARTS = {  # vanilla skin boxes: texOffs u, v and size w, h, d
    'head': (0, 0, 8, 8, 8), 'hat': (32, 0, 8, 8, 8), 'body': (16, 16, 8, 12, 4), 'jacket': (16, 32, 8, 12, 4),
    'arm': (40, 16, 4, 12, 4), 'leg': (0, 16, 4, 12, 4), 'arm_l': (32, 48, 4, 12, 4), 'leg_l': (16, 48, 4, 12, 4),
}


def box_faces(u, v, w, h, d):
    return {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h),
            'front': (u + d, v + d, w, h), 'left': (u + d + w, v + d, d, h), 'back': (u + d + w + d, v + d, w, h)}


def hexc(h):
    h = h.lstrip('#')
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], dtype=np.float64)


KINDS = {
    'gunner_zombie': dict(skin='#5f8a4c', dark='#2f4a26', shirt='#8a7a55', shirt2='#6e6045', pants='#3c4f6e', boots='#2a2219',
                          glow=None, cloth='bandana', band='#9a2a22', camo=None),
    'soldier_zombie': dict(skin='#577a4a', dark='#2c4224', shirt='#4d5b38', shirt2='#6b6a44', pants='#4d5b38', boots='#1a1a16',
                           glow='#d8e04a', cloth='helmet', band='#3f4a2c', camo=['#4d5b38', '#6b6a44', '#3a2e1e', '#2e3a22']),
    'juggernaut': dict(skin='#6d7f6a', dark='#3a4a38', shirt='#2a2d33', shirt2='#3a3f47', pants='#2a2d33', boots='#141518',
                       glow='#ff3a2a', cloth='visor', band='#b0302a', camo=None),
    'blaze_trooper': dict(skin='#2a1c18', dark='#120c0a', shirt='#5a1e0e', shirt2='#3a140a', pants='#3a1a12', boots='#160c08',
                          glow='#ffae2a', cloth='mask', band='#ff8a1a', camo=None, lava='#ff7a10'),
    'frost_raider': dict(skin='#8fb4c0', dark='#4f7a8a', shirt='#e4ecef', shirt2='#b8c6cc', pants='#c9d4d8', boots='#4a5258',
                         glow='#7fe6ff', cloth='hood', band='#f4f6f6', camo=['#e4ecef', '#b8c6cc', '#9aa8ae']),
    'warlord': dict(skin='#3f5a3a', dark='#1f2e1a', shirt='#1a1a1e', shirt2='#2a2a30', pants='#1a1a1e', boots='#0c0c0e',
                    glow='#ff2020', cloth='cap', band='#e0b040', camo=None, sash='#8a1a1a'),
    'shock_trooper': dict(skin='#5f7f86', dark='#2c4550', shirt='#1e2a4a', shirt2='#2c3c66', pants='#1e2a4a', boots='#0e121c',
                          glow='#7fe6ff', cloth='helmet', band='#2c3c66', camo=None, stripe='#7fe6ff'),
    'soul_reaper': dict(skin='#2e403c', dark='#121c18', shirt='#0e1a1a', shirt2='#162828', pants='#0e1a1a', boots='#060a0a',
                        glow='#4ae0d0', cloth='hood', band='#142222', camo=None),
    'demolisher': dict(skin='#5a6a4a', dark='#2e3a24', shirt='#3a2a10', shirt2='#5a4218', pants='#3a2a10', boots='#141008',
                       glow='#ff6a1a', cloth='visor', band='#e0a020', camo=None),
    'riot_guard': dict(skin='#58705a', dark='#2a3a2c', shirt='#1c2430', shirt2='#2c3848', pants='#1c2430', boots='#0c0e12',
                       glow='#c8d8ff', cloth='visor', band='#c8d0d8', camo=None),
    'field_medic': dict(skin='#6a8a5a', dark='#34482c', shirt='#d8d4c4', shirt2='#b8b4a4', pants='#6a6a52', boots='#2a2a20',
                        glow=None, cloth='cap', band='#b02020', camo=None),
    'commissar': dict(skin='#4a6042', dark='#243020', shirt='#2a1414', shirt2='#401c1c', pants='#161616', boots='#0a0a0a',
                      glow='#ff4020', cloth='cap', band='#d0a030', camo=None, sash='#8a1414'),
    'overlord': dict(skin='#2c322a', dark='#121610', shirt='#0a0a0c', shirt2='#1a1a20', pants='#0a0a0c', boots='#040406',
                     glow='#ff2020', cloth='cap', band='#b01818', camo=None, sash='#b01818'),
}


class Canvas:
    def __init__(self, w, h, seed):
        self.a = np.zeros((h, w, 4), dtype=np.float64)
        self.rng = random.Random(seed)
        self.nrng = np.random.default_rng(seed)

    def noise(self, h, w, amt):
        return (self.nrng.random((h, w)) - 0.5) * 2 * amt

    def fill(self, x, y, w, h, col, noise=8, shade=0.0, mask=None):
        """Fill with a colour, per-pixel noise and a top-to-bottom shade (positive: darker at the bottom)."""
        if w <= 0 or h <= 0:
            return
        c = hexc(col) if isinstance(col, str) else np.asarray(col, dtype=np.float64)
        rgb = np.tile(c, (h, w, 1)) + self.noise(h, w, noise)[..., None]
        if shade:
            g = np.linspace(1 + shade * 0.5, 1 - shade * 0.5, h)[:, None, None]
            rgb = rgb * g
        region = self.a[y:y + h, x:x + w]
        if mask is None:
            region[..., :3] = rgb
            region[..., 3] = 255
        else:
            region[mask, :3] = rgb[mask]
            region[mask, 3] = 255

    def px(self, x, y, col, alpha=255):
        c = hexc(col) if isinstance(col, str) else col
        if 0 <= x < self.a.shape[1] and 0 <= y < self.a.shape[0]:
            self.a[y, x, :3] = c
            self.a[y, x, 3] = alpha

    def tint(self, x, y, w, h, col, amount, mask=None):
        c = hexc(col) if isinstance(col, str) else col
        region = self.a[y:y + h, x:x + w, :3]
        m = np.ones(region.shape[:2], bool) if mask is None else mask
        region[m] = region[m] * (1 - amount) + c * amount

    def blobs(self, x, y, w, h, cols, scale=3.0, thresh=0.55):
        """Camouflage: smooth blobs from value noise."""
        yy, xx = np.mgrid[0:h, 0:w]
        for i, col in enumerate(cols[1:]):
            n = self._vnoise(xx + x * 1.0, yy + y * 1.0, scale, i + 1)
            self.tint(x, y, w, h, col, 1.0, n > thresh)

    def _vnoise(self, X, Y, scale, k):
        h = lambda a, b: (np.sin(a * 12.9898 + b * 78.233 + k * 37.7) * 43758.5453) % 1.0  # noqa: E731
        gx, gy = X / scale, Y / scale
        x0, y0 = np.floor(gx), np.floor(gy)
        fx, fy = gx - x0, gy - y0
        fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
        v = (h(x0, y0) * (1 - fx) + h(x0 + 1, y0) * fx) * (1 - fy) + (h(x0, y0 + 1) * (1 - fx) + h(x0 + 1, y0 + 1) * fx) * fy
        return v

    def speckle(self, x, y, w, h, col, n, size=1):
        for _ in range(n):
            px_, py_ = x + self.rng.randrange(max(1, w - size + 1)), y + self.rng.randrange(max(1, h - size + 1))
            for dy in range(size):
                for dx in range(size):
                    self.px(px_ + dx, py_ + dy, col)

    def image(self):
        return Image.fromarray(np.clip(self.a, 0, 255).astype(np.uint8), 'RGBA')


def faces_of(name):
    u, v, w, h, d = PARTS[name]
    return {k: (x * S, y * S, fw * S, fh * S) for k, (x, y, fw, fh) in box_faces(u, v, w, h, d).items()}


def mix(a, b, t):
    return hexc(a) * (1 - t) + hexc(b) * t


# ------------------------------------------------------------------------------------------------- skins
def skin(kind):
    K = KINDS[kind]
    cv = Canvas(64 * S, 64 * S, sum(ord(c) * (i + 3) for i, c in enumerate(kind)))
    rng = cv.rng

    def rot_skin(x, y, w, h):
        """Grey-green rotting skin: mottled, veins, darker blotches and a few open wounds."""
        cv.fill(x, y, w, h, K['skin'], 10, 0.15)
        cv.blobs(x, y, w, h, [K['skin'], K['dark']], 2.5, 0.68)
        cv.speckle(x, y, w, h, mix(K['skin'], '#000000', 0.35), w * h // 30)
        for _ in range(max(1, w * h // 180)):  # veins
            vx, vy = x + rng.randrange(w), y + rng.randrange(h)
            for k in range(rng.randrange(3, 7)):
                cv.px(vx, vy, mix(K['dark'], '#3a2040', 0.4))
                vx += rng.choice((-1, 0, 1))
                vy += 1
                if not (x <= vx < x + w and y <= vy < y + h):
                    break
        if kind not in ('blaze_trooper', 'soul_reaper', 'frost_raider'):
            if w * h >= 120 and rng.random() < 0.3:  # the odd open wound
                wx, wy = x + rng.randrange(max(1, w - 3)), y + rng.randrange(max(1, h - 3))
                cv.fill(wx, wy, 3, 2, '#3a0c0a', 6)
                cv.px(wx + 1, wy, '#6a1a14')
        if kind == 'blaze_trooper':
            cv.speckle(x, y, w, h, K['lava'], w * h // 14)
            cv.speckle(x, y, w, h, '#ffd060', w * h // 60)
        if kind == 'frost_raider':
            cv.speckle(x, y, w, h, '#e8f8ff', w * h // 18)

    def cloth(x, y, w, h, base, alt=None, camo=None, shade=0.25, weave=True):
        cv.fill(x, y, w, h, base, 7, shade)
        if camo:
            cv.blobs(x, y, w, h, camo, 3.2, 0.6)
        if weave:  # fabric weave: alternate pixel rows slightly darker
            yy, xx = np.mgrid[0:h, 0:w]
            cv.tint(x, y, w, h, '#000000', 0.08, ((xx + yy) % 2) == 0)
        # dirt and blood near the bottom
        yy, xx = np.mgrid[0:h, 0:w]
        dirt = cv._vnoise(xx + x, yy + y, 4.0, 9) * (yy / max(h - 1, 1))
        cv.tint(x, y, w, h, '#2a2014', 0.55, dirt > 0.45)
        if kind not in ('frost_raider',):
            blood = cv._vnoise(xx + x * 1.3, yy + y * 1.7, 2.5, 11)
            cv.tint(x, y, w, h, '#4a0a08', 0.85, blood > 0.86)
        if kind == 'frost_raider':
            frost = cv._vnoise(xx + x, yy + y, 2.0, 12)
            cv.tint(x, y, w, h, '#f4fbff', 0.6, frost > 0.8)

    def seam(x, y, w, h, col, vertical=True):
        if vertical:
            for yy in range(y, y + h):
                cv.px(x, yy, col)
        else:
            for xx in range(x, x + w):
                cv.px(xx, y, col)

    # ---- head
    hf = faces_of('head')
    for f, (x, y, w, h) in hf.items():
        rot_skin(x, y, w, h)
        if f == 'top':
            # matted hair or bald patches
            cv.fill(x, y, w, h, mix(K['dark'], '#1a140e', 0.6), 6)
            cv.speckle(x, y, w, h, K['skin'], w * h // 6)
    x, y, w, h = hf['front']
    # sunken eye sockets, glowing pupils, a nose hole, a torn jaw with teeth
    for ex in (x + 2, x + 10):
        cv.fill(ex, y + 6, 4, 3, mix(K['dark'], '#000000', 0.55), 4)
        cv.fill(ex + 1, y + 7, 2, 1, K['glow'] or '#e8e0c0', 0)
        if K['glow']:
            cv.px(ex + 1, y + 6, mix(K['glow'], '#000000', 0.5))
    cv.fill(x + 7, y + 9, 2, 2, mix(K['dark'], '#000000', 0.6), 3)  # nose
    cv.fill(x + 4, y + 12, 8, 3, '#1a0808', 4)  # mouth
    for tx in (x + 5, x + 7, x + 9, x + 10):
        cv.px(tx, y + 12, '#c8bc98')
    cv.px(x + 6, y + 14, '#b0a480')
    cv.px(x + 9, y + 14, '#b0a480')
    seam(x + 13, y + 2, 1, 5, '#2a1a10')  # stitched scar
    for sy in range(y + 2, y + 7, 2):
        cv.px(x + 12, sy, '#3a2a18')
        cv.px(x + 14, sy, '#3a2a18')
    # ears on the sides
    for f in ('left', 'right'):
        fx, fy, fw, fh = hf[f]
        cv.fill(fx + fw // 2 - 1, fy + 7, 3, 4, mix(K['skin'], K['dark'], 0.5), 6)

    # ---- body (shirt / uniform)
    bf = faces_of('body')
    for f, (x, y, w, h) in bf.items():
        if f in ('top', 'bottom'):
            cloth(x, y, w, h, K['shirt'], camo=K['camo'], shade=0)
            continue
        if kind == 'gunner_zombie':
            cloth(x, y, w, h - 6, K['shirt'], shade=0.2)
            cv.fill(x, y + h - 6, w, 6, K['pants'], 6, 0.2)  # jeans waistband
            if f == 'front':
                for _ in range(4):  # torn shirt showing ribs
                    tx, ty = x + rng.randrange(2, w - 6), y + rng.randrange(4, h - 12)
                    rot_skin(tx, ty, 5, 4)
                    for r in range(3):
                        cv.px(tx + 1 + r, ty + 1 + (r % 2), '#d8ccb0')
                seam(x + 7, y + 2, 1, h - 8, mix(K['shirt2'], '#000000', 0.2))
                for by in range(y + 4, y + h - 8, 4):
                    cv.px(x + 8, by, '#d0c8b0')  # buttons
        elif kind in ('warlord', 'overlord'):
            cloth(x, y, w, h, K['shirt'], shade=0.15)
            if f == 'front':
                for i in range(w):  # sash
                    for t in range(3):
                        cv.px(x + i, y + 2 + i + t, K['sash'])
                seam(x + 7, y, 1, h, mix(K['band'], '#000000', 0.2))
                for by in range(y + 2, y + h - 4, 3):
                    cv.px(x + 7, by, K['band'])
                    cv.px(x + 8, by, K['band'])
                for i, mc in enumerate(('#c03030', '#3060c0', '#e0c040', '#30a050')):  # medal row
                    cv.fill(x + 2 + i * 2, y + 4, 1, 2, mc, 0)
                    cv.px(x + 2 + i * 2, y + 6, '#d0b050')
        else:
            cloth(x, y, w, h, K['shirt'], camo=K['camo'], shade=0.25)
            if kind == 'shock_trooper' and f in ('front', 'back'):
                for yy in range(y + 1, y + h - 2):
                    cv.px(x + 7, yy, K['stripe'])
                    cv.px(x + 8, yy, mix(K['stripe'], '#ffffff', 0.4))
            if kind == 'soul_reaper':
                cv.speckle(x, y, w, h, K['glow'], w * h // 20)
                for _ in range(5):  # rips with soul light
                    rx_, ry_ = x + rng.randrange(w - 2), y + rng.randrange(h - 4)
                    for k in range(4):
                        cv.px(rx_ + (k % 2), ry_ + k, mix(K['glow'], '#ffffff', 0.3))
            if kind == 'blaze_trooper':
                cv.speckle(x, y, w, h, K['lava'], w * h // 25, 1)
                cv.speckle(x, y, w, h, '#1a0a06', w * h // 12, 2)  # burnt holes
            if kind == 'frost_raider' and f == 'front':
                cv.fill(x, y, w, 4, '#f4f6f6', 10)  # fur collar
                seam(x + 7, y + 4, 1, h - 6, '#8a989e')
        # belt with buckle and pouches
        if f in ('front', 'back', 'left', 'right'):
            cv.fill(x, y + h - 6, w, 2, mix(K['boots'], '#3c3020', 0.5), 5)
            if f == 'front':
                cv.fill(x + w // 2 - 1, y + h - 6, 3, 2, '#b09040', 6)
        if kind == 'demolisher' and f == 'front':
            for i in range(w):
                cv.px(x + i, y + h - 3, '#e0a020' if (i // 2) % 2 else '#141008')
                cv.px(x + i, y + h - 2, '#e0a020' if (i // 2) % 2 else '#141008')

    # ---- arms: sleeves, then rotten forearms and clawed hands
    for name in ('arm', 'arm_l'):
        af = faces_of(name)
        for f, (x, y, w, h) in af.items():
            if f == 'bottom':
                rot_skin(x, y, w, h)
                cv.speckle(x, y, w, h, '#1a120c', 4)  # nails
                continue
            if f == 'top':
                cloth(x, y, w, h, K['shirt'], camo=K['camo'], shade=0)
                continue
            sleeve = h - 6 if kind != 'gunner_zombie' else 8
            cloth(x, y, w, sleeve, K['shirt'], camo=K['camo'], shade=0.2)
            rot_skin(x, y + sleeve, w, h - sleeve)
            cv.fill(x, y + sleeve - 1, w, 1, mix(K['shirt'], '#000000', 0.35), 3)  # cuff
            cv.fill(x, y + h - 2, w, 2, mix(K['dark'], '#000000', 0.3), 4)  # fingers
            if kind in ('soldier_zombie', 'shock_trooper', 'frost_raider') and f in ('left', 'right'):
                cv.fill(x + 1, y + 4, w - 2, 4, mix(K['shirt'], '#000000', 0.25), 4)  # shoulder patch
                cv.px(x + w // 2, y + 5, K['band'])
            if kind in ('warlord', 'overlord') and f in ('front', 'back', 'left', 'right'):
                cv.fill(x, y, w, 2, K['band'], 4)
            if kind == 'blaze_trooper':
                cv.speckle(x, y, w, h, K['lava'], 5)

    # ---- legs: trousers with knee pads, boots with laces
    for name in ('leg', 'leg_l'):
        lf = faces_of(name)
        for f, (x, y, w, h) in lf.items():
            if f == 'bottom':
                cv.fill(x, y, w, h, '#0c0a08', 4)  # sole
                continue
            if f == 'top':
                cloth(x, y, w, h, K['pants'], shade=0)
                continue
            cloth(x, y, w, h - 8, K['pants'], camo=K['camo'] if kind != 'gunner_zombie' else None, shade=0.2)
            cv.fill(x, y + h - 8, w, 8, K['boots'], 5, 0.3)
            cv.fill(x, y + h - 2, w, 2, '#0c0a08', 3)
            if f == 'front':
                for ly in range(y + h - 7, y + h - 2, 2):
                    cv.px(x + 2, ly, '#3a3428')
                    cv.px(x + w - 3, ly, '#3a3428')
                if kind == 'gunner_zombie':
                    rot_skin(x + 2, y + 8, 4, 3)  # torn knee
                elif kind in ('soldier_zombie', 'juggernaut', 'demolisher', 'shock_trooper'):
                    cv.fill(x + 1, y + 7, w - 2, 4, mix(K['pants'], '#000000', 0.45), 4)  # knee pad
            if f in ('left', 'right') and kind in ('soldier_zombie', 'shock_trooper', 'frost_raider'):
                cv.fill(x + 1, y + 3, w - 2, 5, mix(K['pants'], '#000000', 0.2), 4)  # cargo pocket
                seam(x + 1, y + 3, w - 2, 1, mix(K['pants'], '#000000', 0.45), vertical=False)

    # ---- overlay ("hat") layer: bandana, goggles, hoods and masks; transparent elsewhere
    hat = faces_of('hat')
    c = K['cloth']
    if c == 'bandana':
        for f in ('front', 'left', 'right', 'back'):
            x, y, w, h = hat[f]
            cv.fill(x, y + 11, w, 5, K['band'], 8, 0.2)
            if f == 'front':
                for i in range(0, w, 3):
                    cv.px(x + i, y + 13, '#e8e0d0')  # paisley dots
        x, y, w, h = hat['back']
        cv.fill(x + 6, y + 14, 4, 2, mix(K['band'], '#000000', 0.3), 4)  # knot
    elif c == 'hood':
        col = '#e8eef0' if kind == 'frost_raider' else '#0a1414'
        for f in ('top', 'left', 'right', 'back'):
            x, y, w, h = hat[f]
            cv.fill(x, y, w, h, col, 8, 0.3)
            if kind == 'frost_raider':
                cv.speckle(x, y, w, h, '#c0ccd2', w * h // 10)
        x, y, w, h = hat['front']
        cv.fill(x, y, w, 4, col, 8)  # the hood's brim; the face shows through below
        cv.fill(x, y, 2, h, col, 8)
        cv.fill(x + w - 2, y, 2, h, col, 8)
        if kind == 'soul_reaper':
            for f in ('left', 'right', 'back', 'top'):
                fx, fy, fw, fh = hat[f]
                cv.speckle(fx, fy, fw, fh, K['glow'], 6)
    elif c == 'mask':
        x, y, w, h = hat['front']
        cv.fill(x + 1, y + 4, w - 2, 11, '#1a1410', 5)
        for ex in (x + 2, x + 9):
            cv.fill(ex, y + 6, 5, 4, '#2a2420', 0)
            cv.fill(ex + 1, y + 7, 3, 2, K['glow'], 0)
            cv.px(ex + 1, y + 7, '#fff0c0')
        for f in ('left', 'right', 'back'):
            fx, fy, fw, fh = hat[f]
            cv.fill(fx, fy + 8, fw, 2, '#2a221c', 3)  # strap
    elif c == 'helmet':
        x, y, w, h = hat['front']
        cv.fill(x + 2, y + 5, 12, 3, '#141414', 2)  # goggles on the brow
        cv.fill(x + 3, y + 5, 4, 2, mix(K['band'], '#88aa66', 0.5), 4)
        cv.fill(x + 9, y + 5, 4, 2, mix(K['band'], '#88aa66', 0.5), 4)
    elif c == 'visor':
        x, y, w, h = hat['front']
        cv.fill(x + 3, y + 11, 10, 4, '#20242a', 3)  # breathing grille
        for gx in range(x + 4, x + 12, 2):
            cv.px(gx, y + 12, '#0a0a0a')
            cv.px(gx, y + 13, '#0a0a0a')
    return cv.image()


# ------------------------------------------------------------------------------------------------- 3D gear
# Each gear piece: (name, parent bone, [(u, v, x, y, z, w, h, d)]), in model pixels relative to the bone's pivot,
# like CubeListBuilder.addBox. The tactical armour layer adds ~1 px around head and body, so gear sits outside that.
GEAR = [
    ('backpack', 'body', [(0, 0, -4.0, 1.0, 3.0, 8, 9, 4), (24, 0, -4.5, 0.0, 3.5, 9, 2, 3)]),
    ('pouches', 'body', [(0, 14, -3.5, 6.0, -4.0, 2, 3, 1), (6, 14, -1.0, 6.0, -4.0, 2, 3, 1), (12, 14, 1.5, 6.0, -4.0, 2, 3, 1),
                         (18, 14, 3.4, 8.0, -2.0, 2, 3, 3)]),
    ('pauldrons_r', 'right_arm', [(0, 20, -4.5, -3.0, -3.0, 6, 4, 6), (24, 20, -4.0, 1.0, -2.5, 5, 2, 5)]),
    ('pauldrons_l', 'left_arm', [(0, 30, -1.5, -3.0, -3.0, 6, 4, 6), (24, 30, -1.0, 1.0, -2.5, 5, 2, 5)]),
    ('spikes_r', 'right_arm', [(44, 20, -3.5, -5.0, -0.5, 1, 2, 1), (48, 20, -1.5, -5.0, -0.5, 1, 2, 1)]),
    ('spikes_l', 'left_arm', [(44, 24, 1.5, -5.0, -0.5, 1, 2, 1), (48, 24, 3.5, -5.0, -0.5, 1, 2, 1)]),
    ('cape', 'body', [(0, 40, -5.0, 0.0, 3.2, 10, 14, 1)]),
    ('epaulettes', 'body', [(24, 40, -5.5, -0.5, -2.5, 3, 1, 5), (40, 40, 2.5, -0.5, -2.5, 3, 1, 5)]),
    ('tanks', 'body', [(0, 56, -3.6, 0.0, 3.0, 3, 10, 3), (12, 56, 0.6, 0.0, 3.0, 3, 10, 3), (24, 56, -1.0, 9.0, 3.5, 2, 2, 2),
                       (32, 56, -0.5, -2.0, 4.0, 1, 2, 1)]),
    ('snout', 'head', [(40, 56, -2.0, -4.0, -6.0, 4, 3, 1), (52, 56, -1.0, -3.5, -7.5, 2, 2, 2)]),
    ('battery', 'body', [(0, 66, -3.5, 1.0, 3.0, 7, 7, 3), (20, 66, 2.0, -4.0, 4.0, 1, 6, 1), (24, 66, -3.0, -2.0, 4.0, 1, 4, 1),
                         (28, 66, -2.5, 3.0, 6.0, 5, 3, 1)]),
    ('cloak', 'body', [(0, 76, -4.5, 0.0, 2.6, 9, 15, 1)]),
    ('lantern', 'body', [(20, 76, 3.6, 7.0, -1.0, 2, 3, 2)]),
    ('bandolier', 'body', [(0, 94, -4.0, 1.0, -3.6, 1, 1, 1), (4, 94, -3.0, 2.0, -3.6, 1, 1, 1), (8, 94, -2.0, 3.0, -3.6, 1, 1, 1),
                           (12, 94, -1.0, 4.0, -3.6, 1, 1, 1), (16, 94, 0.0, 5.0, -3.6, 1, 1, 1), (20, 94, 1.0, 6.0, -3.6, 1, 1, 1),
                           (24, 94, 2.0, 7.0, -3.6, 1, 1, 1), (28, 94, 3.0, 8.0, -3.6, 1, 1, 1)]),
    ('charges', 'body', [(32, 94, -4.5, 9.5, -3.0, 3, 2, 2), (44, 94, 1.5, 9.5, -3.0, 3, 2, 2)]),
    ('satchel', 'body', [(0, 100, 3.4, 7.0, -2.5, 2, 4, 5), (16, 100, -4.0, 0.0, -2.4, 1, 1, 1)]),
    ('kneepads', 'right_leg', [(32, 100, -2.5, 3.0, -2.8, 5, 3, 1)]),
    ('kneepads_l', 'left_leg', [(44, 100, -2.5, 3.0, -2.8, 5, 3, 1)]),
    ('collar', 'body', [(0, 108, -4.5, -0.5, -2.5, 9, 2, 5)]),
    ('bedroll', 'body', [(32, 108, -4.5, -1.5, 3.0, 9, 2, 2)]),
]
GEAR_SIZE = (64, 128)  # texture width, height (in model texels)


def _pack_gear():
    """Lay every gear cube's UV box out on the texture (shelf packing), replacing the placeholder offsets."""
    W = GEAR_SIZE[0]
    x = y = shelf = 0
    out = []
    for name, parent, cubes in GEAR:
        packed = []
        for (_u, _v, cx, cy, cz, w, h, d) in cubes:
            bw, bh = 2 * (d + w), d + h
            if x + bw > W:
                x, y, shelf = 0, y + shelf, 0
            packed.append((x, y, cx, cy, cz, w, h, d))
            x += bw
            shelf = max(shelf, bh)
        out.append((name, parent, packed))
    assert y + shelf <= GEAR_SIZE[1], ('gear texture too small', y + shelf)
    return out


GEAR = _pack_gear()
KIT = {
    'gunner_zombie': ['satchel'],
    'soldier_zombie': ['backpack', 'pouches', 'kneepads', 'kneepads_l'],
    'juggernaut': ['pauldrons_r', 'pauldrons_l', 'pouches', 'kneepads', 'kneepads_l', 'backpack'],
    'blaze_trooper': ['tanks', 'snout'],
    'frost_raider': ['backpack', 'bedroll', 'collar'],
    'warlord': ['cape', 'epaulettes', 'pauldrons_r', 'pauldrons_l'],
    'shock_trooper': ['battery', 'pouches'],
    'soul_reaper': ['cloak', 'lantern', 'collar'],
    'riot_guard': ['pauldrons_r', 'pauldrons_l', 'kneepads', 'kneepads_l', 'collar'],
    'field_medic': ['backpack', 'satchel', 'pouches'],
    'commissar': ['cape', 'epaulettes', 'collar'],
    'demolisher': ['bandolier', 'charges', 'backpack', 'pauldrons_r', 'pauldrons_l', 'kneepads', 'kneepads_l'],
    'overlord': ['cape', 'pauldrons_r', 'pauldrons_l', 'spikes_r', 'spikes_l', 'epaulettes', 'pouches'],
}


def gear_texture(kind):
    """Paints every gear cube's faces (at 2x) in the kind's colours."""
    K = KINDS[kind]
    W, H = GEAR_SIZE
    cv = Canvas(W * S, H * S, 900 + sum(map(ord, kind)))
    pal = {
        'backpack': K['shirt2'] if kind != 'frost_raider' else '#c8d2d6',
        'pouches': mix(K['shirt2'], '#000000', 0.15), 'satchel': '#5a4a30',
        'pauldrons_r': K['shirt2'], 'pauldrons_l': K['shirt2'], 'spikes_r': '#9aa0a8', 'spikes_l': '#9aa0a8',
        'cape': K.get('sash', '#3a0a0a'), 'epaulettes': K['band'], 'tanks': '#8a2a10', 'snout': '#1a1410',
        'battery': '#1a2238', 'cloak': '#0a1212', 'lantern': '#2a3a36', 'bandolier': '#4b5e32', 'charges': '#7a6a40',
        'kneepads': mix(K['pants'], '#000000', 0.4), 'kneepads_l': mix(K['pants'], '#000000', 0.4),
        'collar': '#f0f2f2' if kind == 'frost_raider' else '#0e1818', 'bedroll': '#4a5a3a',
    }
    for name, _parent, cubes in GEAR:
        col = pal[name]
        for i, (u, v, x, y, z, w, h, d) in enumerate(cubes):
            for f, (fx, fy, fw, fh) in box_faces(u, v, w, h, d).items():
                X, Y, Wd, Ht = fx * S, fy * S, fw * S, fh * S
                if Wd <= 0 or Ht <= 0:
                    continue
                c = col
                if name == 'tanks' and i >= 2:
                    c = '#9aa0a8'
                if name == 'battery' and i in (1, 2):
                    c = '#c8d0d8'
                if name == 'battery' and i == 3:
                    c = K.get('stripe', '#7fe6ff')
                if name == 'lantern':
                    c = '#2a3a36' if f in ('top', 'bottom') else (K['glow'] or '#e8d890')
                if name == 'satchel' and i == 1:
                    c = '#3a2e1c'
                cv.fill(X, Y, Wd, Ht, c, 7, 0.3 if f not in ('top', 'bottom') else 0)
                # edges darker, a highlight on top edges
                cv.tint(X, Y, Wd, 1, '#000000', 0.35)
                cv.tint(X, Y + Ht - 1, Wd, 1, '#000000', 0.45)
                cv.tint(X, Y, 1, Ht, '#000000', 0.3)
                cv.tint(X + Wd - 1, Y, 1, Ht, '#000000', 0.3)
                if name in ('backpack', 'pouches') and f in ('front', 'back', 'left', 'right') and Ht >= 6:
                    base = hexc(col) if isinstance(col, str) else np.asarray(col)
                    cv.fill(X + 1, Y + 1, Wd - 2, max(1, Ht // 3), base * 0.75, 4)  # flap
                    cv.px(X + Wd // 2, Y + Ht // 3, '#1a1a1a')  # buckle
                if name in ('pauldrons_r', 'pauldrons_l') and f != 'bottom':
                    for rx in range(X + 2, X + Wd - 1, 4):
                        cv.px(rx, Y + 1, '#a8b0b8')  # rivets
                    if kind in ('juggernaut', 'demolisher'):
                        cv.fill(X, Y + Ht - 2, Wd, 1, K['band'], 3)
                if name == 'cape' and f in ('front', 'back'):
                    yy, xx = np.mgrid[0:Ht, 0:Wd]
                    folds = (np.sin(xx * 0.9) * 0.5 + 0.5) * 0.3
                    cv.a[Y:Y + Ht, X:X + Wd, :3] *= (1 - folds[..., None])
                    # ragged hem
                    for hx in range(X, X + Wd):
                        for k in range(cv.rng.randrange(0, 4)):
                            cv.a[Y + Ht - 1 - k, hx, 3] = 0
                    cv.fill(X, Y, Wd, 2, K['band'], 3)
                if name == 'cloak' and f in ('front', 'back'):
                    cv.speckle(X, Y, Wd, Ht, K['glow'] or '#e8d890', 10)
                    for hx in range(X, X + Wd):
                        for k in range(cv.rng.randrange(0, 6)):
                            cv.a[Y + Ht - 1 - k, hx, 3] = 0
                if name == 'tanks' and i < 2 and f in ('front', 'back', 'left', 'right'):
                    cv.fill(X, Y + 3, Wd, 1, '#e0a020', 3)
                    cv.fill(X, Y + Ht - 4, Wd, 1, '#e0a020', 3)
                    cv.speckle(X, Y, Wd, Ht, '#3a1408', 6)
                if name == 'bandolier':
                    cv.fill(X, Y, Wd, Ht, '#4b5e32' if i % 2 == 0 else '#3a4a28', 6)
                    cv.px(X, Y, '#9aa0a8')
                if name == 'charges' and f == 'front':
                    cv.fill(X + 1, Y + 1, Wd - 2, 1, '#c02020', 2)
                if name == 'collar' and kind == 'frost_raider':
                    cv.speckle(X, Y, Wd, Ht, '#c0ccd2', Wd * Ht // 4)
    return cv.image()


def java():
    lines = ['package com.tacztycoon.client.render;', '',
             '// AUTO-GENERATED by tools/enemy_art.py. Edit the generator, not this file.', '',
             'import com.tacztycoon.TaczTycoon;',
             'import net.minecraft.client.model.HumanoidModel;',
             'import net.minecraft.client.model.geom.ModelLayerLocation;',
             'import net.minecraft.client.model.geom.ModelPart;',
             'import net.minecraft.client.model.geom.PartPose;',
             'import net.minecraft.client.model.geom.builders.CubeDeformation;',
             'import net.minecraft.client.model.geom.builders.CubeListBuilder;',
             'import net.minecraft.client.model.geom.builders.LayerDefinition;',
             'import net.minecraft.client.model.geom.builders.MeshDefinition;',
             'import net.minecraft.client.model.geom.builders.PartDefinition;', '',
             'import java.util.List;', 'import java.util.Map;', '',
             '/** The armed undead\'s 3D gear: backpacks, pouches, pauldrons, capes, fuel tanks... (see tools/enemy_art.py). */',
             'public final class EnemyGear {',
             '    public static final ModelLayerLocation LAYER = new ModelLayerLocation(TaczTycoon.id("enemy_gear"), "main");',
             '    /** Gear piece -> the bone it hangs on. */',
             '    public static final Map<String, String> PARENT = Map.ofEntries(']
    lines.append(',\n'.join(f'            Map.entry("{n}", "{p}")' for n, p, _ in GEAR) + ');')
    lines += ['    /** Which gear each kind wears. */', '    public static final Map<String, List<String>> KIT = Map.ofEntries(']
    lines.append(',\n'.join(f'            Map.entry("{k}", List.of({", ".join(chr(34) + g + chr(34) for g in v)}))' for k, v in KIT.items()) + ');')
    lines += ['', '    private EnemyGear() {', '    }', '',
              '    public static LayerDefinition createLayer() {',
              '        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);',
              '        PartDefinition root = mesh.getRoot();',
              '        // the bones carry no cubes of their own: only the gear is drawn',
              '        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));',
              '        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));',
              '        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));',
              '        PartDefinition rightArm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));',
              '        PartDefinition leftArm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));',
              '        PartDefinition rightLeg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));',
              '        PartDefinition leftLeg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));',
              '        Map<String, PartDefinition> bones = Map.of("head", head, "body", body, "right_arm", rightArm, "left_arm", leftArm,',
              '                "right_leg", rightLeg, "left_leg", leftLeg);']
    for name, parent, cubes in GEAR:
        b = 'CubeListBuilder.create()'
        for (u, v, x, y, z, w, h, d) in cubes:
            b += f'\n                .texOffs({u}, {v}).addBox({x}F, {y}F, {z}F, {w}F, {h}F, {d}F)'
        lines.append(f'        bones.get("{parent}").addOrReplaceChild("{name}", {b},\n                PartPose.ZERO);')
    lines += [f'        return LayerDefinition.create(mesh, {GEAR_SIZE[0]}, {GEAR_SIZE[1]});', '    }', '',
              '    /** The gear parts of a baked model, by name. */',
              '    public static Map<String, ModelPart> parts(HumanoidModel<?> model) {',
              '        java.util.HashMap<String, ModelPart> out = new java.util.HashMap<>();',
              '        Map<String, ModelPart> bones = Map.of("head", model.head, "body", model.body, "right_arm", model.rightArm,',
              '                "left_arm", model.leftArm, "right_leg", model.rightLeg, "left_leg", model.leftLeg);',
              '        PARENT.forEach((name, bone) -> out.put(name, bones.get(bone).getChild(name)));',
              '        return out;', '    }', '}', '']
    return '\n'.join(lines)


def write():
    edir = os.path.join(ASSETS, 'textures/entity/enemy')
    os.makedirs(os.path.join(edir, 'gear'), exist_ok=True)
    for kind in KINDS:
        skin(kind).save(os.path.join(edir, f'{kind}.png'))
        gear_texture(kind).save(os.path.join(edir, 'gear', f'{kind}.png'))
    with open(JAVA, 'w') as fh:
        fh.write(java())


if __name__ == '__main__':
    write()
    imgs = [skin(k) for k in KINDS]
    sheet = Image.new('RGBA', (len(imgs) * 260, 520), (70, 70, 70, 255))
    for i, k in enumerate(KINDS):
        sheet.alpha_composite(imgs[i].resize((256, 256), Image.NEAREST), (i * 260, 0))
        sheet.alpha_composite(gear_texture(k).resize((128, 256), Image.NEAREST), (i * 260 + 64, 262))
    sheet.save('/tmp/enemy_art.png')
    print('wrote', len(KINDS), 'skins and gear')
