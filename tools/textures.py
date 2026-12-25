"""Procedural pixel-art textures for TaCZ Tycoon.

Every sprite is built on a 16x16 character canvas. Letters are shade slots
(o=outline, d=dark, m=mid, l=light, h=highlight, k=deep interior, a/A/B accent
dark/mid/light, w/W/X stock dark/mid/light, r/R red, g/G green, p/P/q paper).
A palette turns letters into RGBA colours, so one shape can be reused for all
four production tiers.
"""
from PIL import Image

SIZE = 16


def hexc(h, a=255):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


# ---------------------------------------------------------------- palettes
def pal(o, d, m, l, h, k=None, a=None, A=None, B=None, w=None, W=None, X=None, extra=None):
    p = {'o': o, 'd': d, 'm': m, 'l': l, 'h': h, 'k': k or o}
    if a: p.update({'a': a, 'A': A or a, 'B': B or A or a})
    if w: p.update({'w': w, 'W': W or w, 'X': X or W or w})
    if extra:
        p.update(extra)
    return {key: hexc(v) for key, v in p.items()}


TIER_PALETTES = {
    'scrap': pal('#2b1d16', '#5a4031', '#866650', '#ab8a6c', '#cfb091', k='#1a110c',
                 a='#6e2f12', A='#9c4a1f', B='#c2703a',
                 w='#4f3218', W='#77512d', X='#9c7045'),
    'standard': pal('#1b1f25', '#454e59', '#6d7885', '#9aa6b3', '#cdd6df', k='#0f1216',
                    a='#2d333b', A='#4a525c', B='#6c7682',
                    w='#3f2614', W='#664026', X='#8d5d38'),
    'military': pal('#0e0f11', '#26292d', '#3a3e44', '#545961', '#7a8089', k='#060708',
                    a='#5e5236', A='#8f7d5a', B='#b8a57c',
                    w='#5a4f33', W='#857652', X='#ab9c76'),
    'elite': pal('#0b0a10', '#221f2c', '#353046', '#4f4867', '#7a7299', k='#050408',
                 a='#8a6a1e', A='#c49a32', B='#f0cf6a',
                 w='#1b1922', W='#2c2838', X='#46405a'),
}

MATERIAL_PALETTES = {
    'gun_steel': pal('#161b22', '#38424f', '#596877', '#8394a5', '#b8c7d6'),
    'polymer': pal('#29231a', '#5a5037', '#7b6f50', '#9d9071', '#c3b692'),
    'tactical_alloy': pal('#110e19', '#2d2440', '#493c66', '#6e5e97', '#a593cc',
                          a='#8a6a1e', A='#c49a32', B='#f0cf6a'),
    'powder': pal('#1c2219', '#3b4737', '#5a6a53', '#7f9078', '#a8b9a0'),
    'brass': pal('#3a2a0c', '#7a5a18', '#ad8526', '#d4ab45', '#f2d982', k='#21170a'),
    'copper': pal('#3b1d10', '#7c3e1f', '#b0602f', '#d8864b', '#f2b282'),
    'lead': pal('#1b1d22', '#3d424b', '#5d636e', '#868d99', '#b4bbc6'),
    'steel_case': pal('#1d2024', '#3f454c', '#626a73', '#8b939c', '#b9c0c8'),
    'shell_red': pal('#2a0a0a', '#6b1414', '#9c2121', '#c43a32', '#e0705f'),
    'paper': pal('#3d3424', '#a8997a', '#d8cba8', '#efe4c6', '#fbf5e2',
                 extra={'r': '#8f1d1d', 'R': '#c83a2c', 'g': '#1f6b2a', 'G': '#3fa34d',
                        'k': '#4a4035', 'q': '#6e6250'}),
    'wood_crate': pal('#2e1f10', '#5c3d1f', '#7f5631', '#a0703f', '#c08d55',
                      a='#1f1f22', A='#3b3b40', B='#5c5c63', extra={'g': '#2f7d32', 'G': '#56b35a'}),
}


# ---------------------------------------------------------------- canvas
class Canvas:
    def __init__(self, size=None):
        self.size = size or SIZE
        self.px = [['.'] * self.size for _ in range(self.size)]

    def set(self, x, y, c):
        if 0 <= x < self.size and 0 <= y < self.size:
            self.px[y][x] = c

    def get(self, x, y):
        if 0 <= x < self.size and 0 <= y < self.size:
            return self.px[y][x]
        return '.'

    def rect(self, x0, y0, x1, y1, fill='m', bevel=True, hi='h', lo='d'):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                c = fill
                if bevel:
                    if y == y0 or x == x0:
                        c = hi
                    if y == y1 or x == x1:
                        c = lo
                self.set(x, y, c)

    def ascii(self, rows, ox=0, oy=0, transparent='.'):
        for y, row in enumerate(rows):
            for x, c in enumerate(row):
                if c != transparent:
                    self.set(ox + x, oy + y, c)

    def poly(self, pts, fill):
        """Fill a polygon (scanline, pixel centres)."""
        ys = [p[1] for p in pts]
        for y in range(int(min(ys)), int(max(ys)) + 1):
            yc = y + 0.5
            xs = []
            n = len(pts)
            for i in range(n):
                (x1, y1), (x2, y2) = pts[i], pts[(i + 1) % n]
                if (y1 <= yc < y2) or (y2 <= yc < y1):
                    xs.append(x1 + (yc - y1) * (x2 - x1) / (y2 - y1))
            xs.sort()
            for i in range(0, len(xs) - 1, 2):
                for x in range(int(round(xs[i])), int(round(xs[i + 1]))):
                    self.set(x, y, fill(x, y) if callable(fill) else fill)

    def line(self, x0, y0, x1, y1, c):
        n = max(abs(x1 - x0), abs(y1 - y0), 1)
        for i in range(n + 1):
            self.set(int(round(x0 + (x1 - x0) * i / n)), int(round(y0 + (y1 - y0) * i / n)), c)

    def disc(self, cx, cy, r, shades=('h', 'l', 'm', 'd')):
        """A shaded ball/rivet: lit from the top left."""
        for y in range(int(cy - r - 1), int(cy + r + 2)):
            for x in range(int(cx - r - 1), int(cx + r + 2)):
                dx, dy = x + 0.5 - cx, y + 0.5 - cy
                if dx * dx + dy * dy <= r * r:
                    t = (dx + dy) / (2 * r) + 0.5   # 0 top-left .. 1 bottom-right
                    self.set(x, y, shades[min(len(shades) - 1, int(t * len(shades)))])

    def outline(self, c='o', diagonal=False):
        S = self.size
        filled = [[self.px[y][x] != '.' for x in range(S)] for y in range(S)]
        nbrs = [(-1, 0), (1, 0), (0, -1), (0, 1)]
        if diagonal:
            nbrs += [(-1, -1), (1, -1), (-1, 1), (1, 1)]
        for y in range(S):
            for x in range(S):
                if filled[y][x]:
                    continue
                for dx, dy in nbrs:
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < S and 0 <= ny < S and filled[ny][nx]:
                        self.px[y][x] = c
                        break

    def render(self, palette):
        S = self.size
        img = Image.new('RGBA', (S, S), (0, 0, 0, 0))
        for y in range(S):
            for x in range(S):
                c = self.px[y][x]
                if c == '.':
                    continue
                img.putpixel((x, y), palette.get(c, palette['m']))
        return img


# ---------------------------------------------------------------- gun parts
def barrel(long=True):
    """A rifle barrel on the diagonal: the chamber block at the breech, the tube with a front sight post, a vented muzzle
    brake at the end."""
    cv = Canvas()
    lo, hi = (-11, 11) if long else (-8, 8)
    for y in range(SIZE):
        for x in range(SIZE):
            s = x - y          # along the barrel (breech bottom-left, muzzle top-right)
            p = x + y          # across it (13 its top edge, 16 its underside)
            c = None
            if lo <= s <= lo + 5 and 11 <= p <= 18:
                # the chamber block: lit top-left, shadowed underneath, a dark seam where it meets the tube
                c = 'B' if p <= 12 else 'A' if p <= 16 else 'a'
                if s == lo + 5:
                    c = 'k' if 13 <= p <= 16 else 'a'
            elif lo + 6 <= s <= hi - 4 and 13 <= p <= 16:
                c = {13: 'h', 14: 'l', 15: 'm', 16: 'd'}[p]
            elif hi - 3 <= s <= hi and 12 <= p <= 17:
                # the muzzle brake: wider, with vents cut through it
                c = {12: 'h', 13: 'l', 14: 'l', 15: 'm', 16: 'd', 17: 'd'}[p]
                if s in (hi - 2, hi) and p in (12, 17):
                    c = 'k'
            if s == hi - 6 and p in (11, 12):
                c = 'h' if p == 11 else 'l'   # the front sight post
            if c:
                cv.set(x, y, c)
    cv.outline()
    return cv


def receiver():
    cv = Canvas()
    cv.rect(1, 4, 14, 9, fill='m')
    for x in range(2, 14):
        cv.set(x, 3, 'l' if x % 2 == 0 else 'd')       # picatinny rail
    cv.rect(8, 5, 11, 6, fill='k', bevel=False)       # ejection port
    cv.set(12, 6, 'h')                                 # charging handle
    cv.set(13, 6, 'l')
    cv.rect(3, 10, 6, 12, fill='d', hi='m', lo='a')    # magwell
    cv.rect(10, 10, 12, 13, fill='A', hi='B', lo='a')  # grip
    cv.set(11, 14, 'a')
    cv.outline()
    return cv


TRIGGER_ROWS = [
    "................",
    "................",
    "................",
    "...ll...........",
    "..lmd...........",
    "..hhhhhhhhhhhh..",
    "..hlllllllllld..",
    "..hlmmBmmmmBld..",
    "..hmmmmmmmmmmd..",
    "..ddddddAddddd..",
    "........AA......",
    "....d...aA..d...",
    "....d....a..d...",
    "....dddddddddd..",
    "................",
    "................",
]


def trigger_group():
    cv = Canvas()
    cv.ascii(TRIGGER_ROWS)
    cv.outline()
    return cv


STOCK_ROWS = [
    "................",
    "................",
    "................",
    "................",
    "..X.............",
    "..XWW...........",
    "..XWWWW.........",
    "..XWWWWWW.......",
    "..XXWWWWWWWWWWW.",
    "..aWWWWWWWWWWWw.",
    "..aWWWWWWWwwwww.",
    "..aWWWWww.......",
    "..awww..........",
    "................",
    "................",
    "................",
]


def stock():
    cv = Canvas()
    cv.ascii(STOCK_ROWS)
    cv.set(12, 9, 'd'); cv.set(13, 9, 'd'); cv.set(13, 8, 'm')   # metal attachment tang
    cv.outline()
    return cv


# ---------------------------------------------------------------- materials
INGOT_ROWS = [
    "................",
    "................",
    "................",
    "................",
    "......ooooooooo.",
    ".....ohhhhhhhho.",
    "....ohllllllldo.",
    "...ohllllllllddo",
    "..ohmmmmmmmmddo.",
    ".ommmmmmmmmddo..",
    ".oddddddddddo...",
    "..oooooooooo....",
    "................",
    "................",
    "................",
    "................",
]

SHEET_ROWS = [
    "................",
    "................",
    "...oooooooooo...",
    "..ohhhhhhhhhlo..",
    "..ohlllllllldo..",
    "..ohlllllllldo..",
    "..ohllmmmmlldo..",
    "..ohlmmmmmmldo..",
    "..ohlmmmmmmldo..",
    "..ohllmmmmlldo..",
    "..ohlllllllldo..",
    "..ohlllllllldo..",
    "..oldddddddddo..",
    "...oooooooooo...",
    "................",
    "................",
]

POWDER_ROWS = [
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "......hh........",
    ".....hllm.......",
    "....hllmmm......",
    "...hlllmmmd.....",
    "...llmmmmddd....",
    "..hlmmmmmddd.l..",
    "..lmmmmmdddd....",
    "...ddddddd......",
    "................",
    "................",
]


def from_rows(rows, auto_outline=False, gem=False):
    cv = Canvas()
    cv.ascii(rows)
    if auto_outline:
        cv.outline()
    if gem:  # gold glint for tactical alloy
        cv.set(7, 6, 'B'); cv.set(8, 6, 'A'); cv.set(6, 7, 'A')
    return cv


# ---------------------------------------------------------------- ammo bits
def cylinder(cv, x, top, w, h, open_top=False, tip=0, tip_char=None, band=None, base=None):
    """Upright round, shaded left->right. tip = pointed head rows above `top`."""
    shades = ['h', 'l', 'm', 'd'] if w >= 4 else ['h', 'm', 'd'] if w == 3 else ['l', 'd']
    for yy in range(top, top + h):
        for i in range(w):
            c = shades[min(i, len(shades) - 1)]
            if yy == top + h - 1:
                c = 'd' if i else 'm'
            cv.set(x + i, yy, c)
    if open_top:
        for i in range(1, w - 1):
            cv.set(x + i, top, 'k')
    if base is not None:
        for i in range(w):
            cv.set(x + i, top + h - 1, base)
            cv.set(x + i, top + h - 2, base if i else 'B')
    if tip:
        for t in range(tip):
            row = top - 1 - t
            inset = (t + 1) * w // (2 * tip + 1)
            for i in range(inset, w - inset):
                cv.set(x + i, row, tip_char or ('l' if i == inset else 'm'))
            if band and t == tip - 1:
                for i in range(inset, w - inset):
                    cv.set(x + i, row, band)
    return cv


def casings(kind):
    cv = Canvas()
    if kind == 'pistol':
        for (x, top) in [(2, 7), (6, 5), (10, 8)]:
            cylinder(cv, x, top, 3, 5, open_top=True)
    elif kind == 'rifle':
        for (x, top) in [(2, 5), (6, 3), (10, 6)]:
            cylinder(cv, x, top, 3, 8, open_top=True)
    elif kind == 'heavy':
        for (x, top) in [(2, 3), (9, 2)]:
            cylinder(cv, x, top, 4, 11, open_top=True)
    cv.outline()
    return cv


def shotgun_hulls():
    cv = Canvas()
    for (x, top) in [(2, 5), (6, 3), (10, 6)]:
        cylinder(cv, x, top, 3, 8, open_top=True)
        for yy in range(top + 6, top + 8):        # brass base
            for i in range(3):
                cv.set(x + i, yy, 'B' if i == 0 else 'A' if i == 1 else 'a')
    cv.outline()
    return cv


BULLET_SHAPES = {
    # name: (w, body_h, tip_rows, positions)
    'small': (3, 3, 2, [(2, 9), (6, 7), (10, 10)]),
    'magnum': (4, 3, 2, [(2, 9), (9, 7)]),
    'rifle': (3, 4, 3, [(2, 9), (6, 7), (10, 10)]),
    'full': (3, 5, 3, [(2, 8), (6, 6), (10, 9)]),
    'heavy': (4, 5, 4, [(2, 9), (9, 7)]),
}


def bullets(shape, band=None):
    cv = Canvas()
    w, h, tip, positions = BULLET_SHAPES[shape]
    for (x, top) in positions:
        cylinder(cv, x, top, w, h, tip=tip, band=band)
    cv.outline()
    return cv


def buckshot():
    cv = Canvas()
    balls = [(3, 9), (7, 8), (11, 9), (5, 11), (9, 11), (5, 6), (9, 5)]
    for (x, y) in balls:
        cv.set(x, y, 'h'); cv.set(x + 1, y, 'm')
        cv.set(x, y + 1, 'm'); cv.set(x + 1, y + 1, 'd')
    cv.outline()
    return cv


def incomplete_cartridge():
    cv = Canvas()
    cylinder(cv, 6, 6, 4, 8, open_top=True)
    cv.outline()
    return cv


def unfinished(cv):
    """Turn a finished sprite into an 'incomplete' one: right part is only a wireframe."""
    out = Canvas(cv.size)
    k = cv.size // 16
    for y in range(cv.size):
        for x in range(cv.size):
            c = cv.get(x, y)
            if c == '.':
                continue
            if x - y > k and c not in ('o',):
                c = 'k' if (x + y) % 2 == 0 else '.'
            out.set(x, y, c)
    return out


# ---------------------------------------------------------------- business items
CONTRACT_ROWS = [
    "................",
    "..oooooooooooo..",
    ".ohhhhhhhhhhhmo.",
    ".ohlllllllllldo.",
    "..olkkkkkkqlo...",
    "..ollllllllldo..",
    "..olqkkkkkkldo..",
    "..ollllllllldo..",
    "..olkkkkkqllldo.",
    "..ollllllllldo..",
    "..olqqkk..llldo.",
    "..ollll.SS.lldo.",
    ".ohhhhh.SSS.hmo.",
    ".olllll.SS.lldo.",
    "..oooooooooooo..",
    "................",
]


def contract(seal):
    cv = Canvas()
    rows = [r.replace('S', seal) for r in CONTRACT_ROWS]
    cv.ascii(rows)
    # seal shading
    return cv


def crate_side():
    cv = Canvas()
    for y in range(SIZE):
        for x in range(SIZE):
            plank = (y // 4) % 2
            c = 'l' if plank else 'm'
            if y % 4 == 3:
                c = 'd'
            if (x * 7 + y * 3) % 11 == 0:
                c = 'h' if plank else 'l'
            cv.set(x, y, c)
    # metal frame
    for i in range(SIZE):
        for c_ in [(i, 0), (i, 15), (0, i), (15, i)]:
            cv.set(*c_, 'a')
        cv.set(i, 1, 'A'); cv.set(1, i, 'A')
        cv.set(i, 14, 'a'); cv.set(14, i, 'a')
    for c_ in [(1, 1), (14, 1), (1, 14), (14, 14)]:
        cv.set(*c_, 'B')
    # green "$" stencil
    dollar = [
        "..g..",
        ".GGG.",
        "G.g..",
        ".GGG.",
        "..g.G",
        ".GGG.",
        "..g..",
    ]
    cv.ascii(dollar, ox=5, oy=4)
    return cv


def crate_top():
    cv = Canvas()
    for y in range(SIZE):
        for x in range(SIZE):
            c = 'l' if (x // 4) % 2 else 'm'
            if x % 4 == 3:
                c = 'd'
            cv.set(x, y, c)
    for i in range(SIZE):
        for c_ in [(i, 0), (i, 15), (0, i), (15, i)]:
            cv.set(*c_, 'a')
        cv.set(i, 1, 'A'); cv.set(1, i, 'A')
        cv.set(i, 14, 'a'); cv.set(14, i, 'a')
    cv.rect(4, 4, 11, 11, fill='k', bevel=True, hi='a', lo='B')   # intake slot
    for x in range(5, 11):
        cv.set(x, 7, 'A')
    return cv


def crate_bottom():
    cv = crate_top()
    cv.rect(4, 4, 11, 11, fill='m', bevel=True, hi='l', lo='d')
    return cv


# ---------------------------------------------------------------- NPC skins (64x64)
def skin(colors, features):
    img = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    C = {k: hexc(v) for k, v in colors.items()}

    def fill(x, y, w, h, col):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                img.putpixel((xx, yy), col)

    def shade(col, f):
        return tuple(max(0, min(255, int(v * f))) for v in col[:3]) + (255,)

    # ---- head (base layer)
    for (fx, fy) in [(0, 8), (8, 8), (16, 8), (24, 8)]:          # sides
        fill(fx, fy, 8, 8, C['skin'])
    fill(8, 0, 8, 8, C['hair'])                                   # top
    fill(16, 0, 8, 8, C['skin'])                                  # bottom
    fill(24, 8, 8, 8, C['hair'])                                  # back of head
    fill(0, 8, 8, 3, C['hair']); fill(16, 8, 8, 3, C['hair'])     # side hair
    fill(8, 8, 8, 2, C['hair'])                                   # fringe
    # face (front = 8..15, 8..15)
    fx, fy = 8, 8
    img.putpixel((fx + 1, fy + 2), C['hair']); img.putpixel((fx + 6, fy + 2), C['hair'])
    eyes = features.get('eyes', 'normal')
    if eyes == 'shades':
        fill(fx + 1, fy + 3, 6, 2, C['shades'])
        img.putpixel((fx + 2, fy + 3), shade(C['shades'], 2.4))
        img.putpixel((fx + 5, fy + 3), shade(C['shades'], 2.4))
    else:
        img.putpixel((fx + 2, fy + 4), (255, 255, 255, 255)); img.putpixel((fx + 3, fy + 4), C['eye'])
        img.putpixel((fx + 5, fy + 4), (255, 255, 255, 255)); img.putpixel((fx + 4, fy + 4), C['eye'])
    img.putpixel((fx + 3, fy + 5), shade(C['skin'], 0.82)); img.putpixel((fx + 4, fy + 5), shade(C['skin'], 0.82))
    if features.get('mustache'):
        fill(fx + 2, fy + 6, 4, 1, C['hair'])
        img.putpixel((fx + 1, fy + 7), C['hair']); img.putpixel((fx + 6, fy + 7), C['hair'])
    else:
        fill(fx + 3, fy + 6, 2, 1, shade(C['skin'], 0.7))
    if features.get('stubble'):
        for xx in range(fx + 1, fx + 7):
            if xx % 2:
                img.putpixel((xx, fy + 7), shade(C['skin'], 0.78))

    # ---- body (16,16): top 20,16 8x4 | bottom 28,16 | right 16,20 4x12 | front 20,20 8x12 | left 28,20 | back 32,20 8x12
    fill(20, 16, 8, 4, C['top']); fill(28, 16, 8, 4, C['top'])
    fill(16, 20, 4, 12, C['top']); fill(28, 20, 4, 12, C['top']); fill(32, 20, 8, 12, C['top'])
    fill(20, 20, 8, 12, C['top'])
    body = features.get('body', 'suit')
    if body == 'suit':
        fill(22, 20, 4, 6, C['shirt'])                 # shirt V
        fill(23, 20, 2, 7, C['tie'])                   # tie
        img.putpixel((23, 27), shade(C['tie'], 0.7)); img.putpixel((24, 27), shade(C['tie'], 0.7))
        fill(20, 30, 8, 2, C['belt'])
        img.putpixel((27, 22), C['pocket'])
    elif body == 'apron':
        fill(20, 20, 8, 12, C['shirt'])
        fill(21, 22, 6, 10, C['apron'])
        fill(21, 21, 1, 1, C['apron']); fill(26, 21, 1, 1, C['apron'])
        fill(22, 26, 4, 2, shade(C['apron'], 0.8))      # apron pocket
        fill(32, 28, 8, 1, C['apron'])                  # apron strings on back
        fill(16, 28, 4, 1, C['apron']); fill(28, 28, 4, 1, C['apron'])
    # ---- arms (right 40,16 / left 32,48)
    for (ax, ay) in [(40, 16), (32, 48)]:
        fill(ax + 4, ay, 4, 4, C['sleeve'])          # top
        fill(ax + 8, ay, 4, 4, C['skin'])            # bottom (hand)
        for i in range(4):                           # 4 faces of 4 px
            fill(ax + i * 4, ay + 4, 4, 9, C['sleeve'])
            fill(ax + i * 4, ay + 13, 4, 3, C['skin'])
        if features.get('cuffs'):
            for i in range(4):
                fill(ax + i * 4, ay + 12, 4, 1, C['shirt'])
    # ---- legs (right 0,16 / left 16,48)
    for (lx, ly) in [(0, 16), (16, 48)]:
        fill(lx + 4, ly, 4, 4, C['pants'])
        fill(lx + 8, ly, 4, 4, C['shoes'])
        for i in range(4):
            fill(lx + i * 4, ly + 4, 4, 9, C['pants'])
            fill(lx + i * 4, ly + 13, 4, 3, C['shoes'])
    return img


def arms_dealer_skin():
    return skin({
        'skin': '#c68e64', 'hair': '#1d1a19', 'eye': '#3a2a1a', 'shades': '#121216',
        'top': '#1c1d22', 'shirt': '#e9e6df', 'tie': '#a3201c', 'belt': '#0e0e10', 'pocket': '#c9a640',
        'sleeve': '#1c1d22', 'pants': '#18191d', 'shoes': '#0b0b0c', 'apron': '#000000',
    }, {'eyes': 'shades', 'body': 'suit', 'stubble': True, 'cuffs': True})


def shopkeeper_skin():
    return skin({
        'skin': '#e8b48c', 'hair': '#6b4426', 'eye': '#2f5f8a', 'shades': '#000000',
        'top': '#d9cfb8', 'shirt': '#d9cfb8', 'tie': '#000000', 'belt': '#3c2a1a', 'pocket': '#000000',
        'sleeve': '#d9cfb8', 'pants': '#4a4338', 'shoes': '#2b1d12', 'apron': '#2f7d3a',
    }, {'eyes': 'normal', 'body': 'apron', 'mustache': True})


def preview(sprites, path, scale=6, cols=8):
    from PIL import ImageDraw
    n = len(sprites)
    rows = (n + cols - 1) // cols
    cell = SIZE * scale + 16
    sheet = Image.new('RGBA', (cols * cell, rows * (cell + 12)), (140, 140, 140, 255))
    d = ImageDraw.Draw(sheet)
    for i, (name, img) in enumerate(sprites):
        r, c = divmod(i, cols)
        x, y = c * cell + 8, r * (cell + 12) + 4
        big = img.resize((img.width * scale, img.height * scale), Image.NEAREST) if img.width == SIZE else img.resize((SIZE * scale, SIZE * scale), Image.NEAREST)
        sheet.alpha_composite(big, (x, y))
        d.text((x, y + SIZE * scale + 1), name[:18], fill=(0, 0, 0, 255))
    sheet.save(path)


# ================================================================ expansion sprites
MACHINE_PALETTE = pal('#15171b', '#2b2f36', '#3d434c', '#555d68', '#77808c', k='#0a0b0d',
                      a='#8a6a1e', A='#c49a32', B='#f0cf6a',
                      extra={'r': '#7a1f12', 'R': '#d8541e', 'Y': '#ffd24a', 'c': '#1d4f6b', 'C': '#3fb6e0',
                             'g': '#1f5a2a', 'G': '#55d16a', 'w': '#4a3520', 'W': '#7a5a34', 'x': '#d9dde3'})


def machine_casing(top=False):
    cv = Canvas()
    for y in range(SIZE):
        for x in range(SIZE):
            cv.set(x, y, 'm' if (x + y) % 7 else 'l')
    for i in range(SIZE):
        cv.set(i, 0, 'o'); cv.set(i, 15, 'o'); cv.set(0, i, 'o'); cv.set(15, i, 'o')
        cv.set(i, 1, 'h'); cv.set(1, i, 'h'); cv.set(i, 14, 'd'); cv.set(14, i, 'd')
    for (x, y) in [(2, 2), (13, 2), (2, 13), (13, 13)]:
        cv.set(x, y, 'B')
    if top:
        cv.rect(4, 4, 11, 11, fill='d', hi='o', lo='l')
        for x in range(5, 11, 2):
            cv.set(x, 7, 'k'); cv.set(x, 8, 'k')
    else:
        for x in range(3, 13):              # hazard stripe
            cv.set(x, 12, 'A' if (x // 2) % 2 else 'k')
    return cv


def machine_front(kind, on):
    cv = machine_casing()
    if kind == 'arms_foundry':
        cv.rect(4, 4, 11, 11, fill='k', hi='o', lo='l')
        for y in range(6, 11):
            for x in range(5, 11):
                if on:
                    cv.set(x, y, 'Y' if y >= 9 else 'R' if y >= 7 else 'r')
                elif y >= 9:
                    cv.set(x, y, 'd')
        for x in range(5, 11):
            cv.set(x, 5, 'd')
    elif kind == 'rifling_lathe':
        cv.rect(3, 6, 12, 9, fill='l', hi='h', lo='d')       # bed
        for x in range(4, 12):
            cv.set(x, 7, 'k' if x % 2 else 'x')               # rifled bore
        cv.rect(3, 3, 6, 11, fill='d', hi='l', lo='o')       # chuck
        cv.set(4, 7, 'C' if on else 'c'); cv.set(5, 8, 'C' if on else 'c')
    elif kind == 'cartridge_loader':
        cv.rect(3, 9, 12, 11, fill='d', hi='l', lo='o')      # belt
        for x in range(4, 12, 2):
            cv.set(x, 7, 'B'); cv.set(x, 8, 'A')            # cartridges
            cv.set(x, 6, 'R' if on else 'W')
        cv.rect(3, 3, 12, 4, fill='l', hi='h', lo='d')       # press head
        cv.set(7, 5, 'k'); cv.set(8, 5, 'k')
    elif kind == 'arms_fabricator':
        cv.rect(3, 3, 12, 9, fill='c' if not on else 'C', hi='o', lo='l')   # screen
        for (x, y) in [(5, 5), (6, 5), (7, 6), (9, 5), (10, 7), (6, 7)]:
            cv.set(x, y, 'x' if on else 'k')
        for x in range(4, 12, 2):
            cv.set(x, 10, 'G' if on else 'g')                # status leds
    elif kind == 'combustion_generator':
        cv.rect(4, 4, 11, 11, fill='k', hi='o', lo='l')
        for y in range(5, 11, 2):                           # grille
            for x in range(5, 11):
                cv.set(x, y, 'd')
        if on:
            for x in range(5, 11):
                cv.set(x, 10, 'Y'); cv.set(x, 9, 'R' if x % 2 else 'r'); cv.set(x, 8, 'r' if x % 3 == 0 else 'k')
    return cv


def dust(pal_):
    return from_rows(POWDER_ROWS, auto_outline=True).render(pal_)


def optic_lens():
    cv = Canvas()
    rows = [
        "................",
        "................",
        "................",
        ".....hhhhhh.....",
        "....hllllllm....",
        "...hlhhllllmd...",
        "...hlhlllllmd...",
        "...hllllllmmd...",
        "...hllllllmmd...",
        "...hlllllmmmd...",
        "...mlllllmmmd...",
        "....mmmmmmdd....",
        ".....dddddd.....",
        "................",
        "................",
        "................",
    ]
    cv.ascii(rows)
    cv.outline()
    return cv


def recoil_spring():
    cv = Canvas()
    for i in range(6):
        y = 3 + i * 2
        for x in range(4, 12):
            cv.set(x, y, 'l' if x < 8 else 'm')
        cv.set(3 + (i % 2) * 9, y + 1, 'd')
    cv.outline()
    return cv


def legendary_core():
    cv = Canvas()
    rows = [
        "................",
        "......BBBB......",
        "....BBAhhABB....",
        "...BAhhhhhhAB...",
        "..BAhhhxxhhhAB..",
        "..BhhhxxxxhhhB..",
        ".BAhhxxxxxxhhAB.",
        ".BAhhxxxxxxhhAB.",
        ".BAhhhxxxxhhhAB.",
        ".BAAhhhxxhhhAAB.",
        "..BAAhhhhhhAAB..",
        "..BBAAhhhhAABB..",
        "...BBAAAAAABB...",
        ".....BBBBBB.....",
        "................",
        "................",
    ]
    cv.ascii(rows)
    cv.outline()
    return cv


def chip(symbol):
    cv = Canvas()
    cv.rect(2, 4, 13, 11, fill='g', hi='G', lo='o')
    for x in range(3, 13, 2):
        cv.set(x, 3, 'B'); cv.set(x, 12, 'B')
    cv.rect(5, 6, 10, 9, fill='k', bevel=False)
    if symbol == 'overclock':
        for (x, y) in [(7, 6), (6, 7), (7, 7), (8, 7), (7, 8), (7, 9)]:
            cv.set(x, y, 'R')
    else:
        for (x, y) in [(6, 8), (7, 7), (8, 7), (9, 6), (7, 8)]:
            cv.set(x, y, 'Y')
    cv.outline()
    return cv


def machine_frame():
    cv = Canvas()
    for i in range(2, 14):
        for (x, y) in [(i, 2), (i, 13), (2, i), (13, i), (i, 3), (3, i), (i, 12), (12, i)]:
            cv.set(x, y, 'l')
    for i in range(4, 12):
        cv.set(i, i, 'd'); cv.set(15 - i, i, 'd')
    for (x, y) in [(2, 2), (13, 2), (2, 13), (13, 13)]:
        cv.set(x, y, 'B')
    cv.outline()
    return cv


BLUEPRINT_ROWS = [
    "................",
    ".oooooooooooooo.",
    ".ohhhhhhhhhhhho.",
    ".ohlllllllllldo.",
    ".ohlxxxxxxxlldo.",
    ".ohlllllllllldo.",
    ".ohlxxxlxxxxldo.",
    ".ohlllxlllllldo.",
    ".ohlxxxxxlllldo.",
    ".ohlllllllllldo.",
    ".ohlxlxlxxxxldo.",
    ".ohlllllllllldo.",
    ".ohllllllllxldo.",
    ".odddddddddddoo.",
    ".oooooooooooooo.",
    "................",
]


def blueprint():
    cv = Canvas()
    cv.ascii(BLUEPRINT_ROWS)
    return cv


BLUEPRINT_PALETTE = pal('#0d2240', '#1b4a8a', '#2a64b0', '#3a7bd0', '#5a98e6', extra={'x': '#e8f1ff'})


# ================================================================ legendary recolour
def gradient_map(img, stops, keep=0.18):
    """Recolour by luminance through a list of hex stops, keeping a little of the original colour."""
    import colorsys
    cols = [hexc(s) for s in stops]
    out = img.copy().convert('RGBA')
    px = out.load()
    for y in range(out.height):
        for x in range(out.width):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            lum = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
            t = lum * (len(cols) - 1)
            i = min(int(t), len(cols) - 2)
            f = t - i
            c0, c1 = cols[i], cols[i + 1]
            nr = c0[0] + (c1[0] - c0[0]) * f
            ng = c0[1] + (c1[1] - c0[1]) * f
            nb = c0[2] + (c1[2] - c0[2]) * f
            px[x, y] = (int(nr * (1 - keep) + r * keep), int(ng * (1 - keep) + g * keep),
                        int(nb * (1 - keep) + b * keep), a)
    return out


# ---------------------------------------------------------------- tactical armour & grenades
HELMET_ROWS = [
    '................',
    '................',
    '.....oooooo.....',
    '...oohhllmmoo...',
    '..ohllmmmmmmdo..',
    '..olmmmmmmmmdo..',
    '.olmmmmmmmmmmdo.',
    '.ommaaaaaaaammo.',
    '.omaABBBBBBAamo.',
    '.omdaaaaaaaadmo.',
    '.oddo......oddo.',
    '..oo........oo..',
]
VEST_ROWS = [
    '...ooo....ooo...',
    '...olmo..omdo...',
    '..olmmmoommmdo..',
    '.olmmmmmmmmmmdo.',
    '.olmmmmddmmmmdo.',
    '.olmmmmddmmmmdo.',
    '.olmmmmddmmmmdo.',
    '.oaaaaaaaaaaaao.',
    '.oaAAaaAAaaAAao.',
    '.oaaaaaaaaaaaao.',
    '.oddddddddddddo.',
    '..oooooooooooo..',
]
LEGGINGS_ROWS = [
    '..oooooooooooo..',
    '..oaAAAAAAAAao..',
    '..ohmmmmmmmmdo..',
    '..olmmmoommmdo..',
    '..olmmo..olmdo..',
    '..olmmo..olmdo..',
    '..oaAao..oaAao..',
    '..olmmo..olmdo..',
    '..olmmo..olmdo..',
    '..olmdo..olmdo..',
    '..odddo..odddo..',
    '..ooooo..ooooo..',
]
BOOTS_ROWS = [
    '................',
    '...oooo..oooo...',
    '...olmo..olmo...',
    '...olmo..olmo...',
    '...oaAo..oaAo...',
    '...olmo..olmo...',
    '..olmmo..olmmo..',
    '.olmmmo..olmmmo.',
    '.oddddo..oddddo.',
    '.oooooo..oooooo.',
]


def armor_icon(kind):
    rows = {'helmet': HELMET_ROWS, 'vest': VEST_ROWS, 'leggings': LEGGINGS_ROWS, 'boots': BOOTS_ROWS}[kind]
    cv = Canvas()
    cv.ascii(rows, 0, 2 if kind != 'leggings' else 2)
    return cv


FRAG_ROWS = [
    '.......oo.......',
    '......oAAo......',
    '.....oABao......',
    '.....ooAoo......',
    '....odmlmdo.....',
    '...odhmlmhdo....',
    '..odmlmlmlmdo...',
    '..olmhmlmhmlo...',
    '..odmlmlmlmdo...',
    '..olmhmlmhmlo...',
    '...odmlmlmdo....',
    '....odddddo.....',
    '.....ooooo......',
]
CAN_ROWS = [
    '.......oo.......',
    '......oAAo......',
    '.....oABBo......',
    '....ooooooo.....',
    '....ohllmdo.....',
    '....olmmmdo.....',
    '....oxxxxxo.....',
    '....olmmmdo.....',
    '....olmmmdo.....',
    '....oxxxxxo.....',
    '....olmmmdo.....',
    '....odddddo.....',
    '.....ooooo......',
]
FLASH_ROWS = [
    '.......oo.......',
    '......oAAo......',
    '.....oABBo......',
    '....ooooooo.....',
    '....ohllmdo.....',
    '....oxmxmxo.....',
    '....olmmmdo.....',
    '....oxmxmxo.....',
    '....olmmmdo.....',
    '....oxmxmxo.....',
    '....olmmmdo.....',
    '....odddddo.....',
    '.....ooooo......',
]


def grenade(kind):
    cv = Canvas()
    cv.ascii({'frag': FRAG_ROWS, 'flashbang': FLASH_ROWS}.get(kind, CAN_ROWS), 1, 2)
    return cv


def armor_layer(layer, palette, heavy=False, seed=7):
    """64x32 humanoid armour texture. Layer 1: helmet, vest and arms, boots. Layer 2: leggings."""
    import random
    rnd = random.Random(seed + layer)
    img = Image.new('RGBA', (64, 32), (0, 0, 0, 0))
    c = palette

    def fill(x0, y0, x1, y1, base='m', edge=True, camo=True):
        for y in range(y0, y1):
            for x in range(x0, x1):
                col = c[base]
                if camo:
                    r = rnd.random()
                    col = c['d'] if r < 0.16 else c['l'] if r > 0.88 else col
                if edge and (x in (x0, x1 - 1) or y in (y0, y1 - 1)):
                    col = c['o']
                img.putpixel((x, y), col)

    def band(x0, y, x1, key='a'):
        for x in range(x0, x1):
            img.putpixel((x, y), c[key])

    if layer == 1:
        # head: top, bottom, sides, front, back
        fill(8, 0, 16, 8)
        fill(16, 0, 24, 8, edge=False)
        fill(0, 8, 8, 14)               # right side
        fill(16, 8, 24, 14)             # left side
        fill(24, 8, 32, 15)             # back
        fill(8, 8, 16, 11)              # front: brim only, the face stays open
        for x in range(8, 16):          # goggles / visor
            img.putpixel((x, 11), c['a'])
        for x in (9, 10, 13, 14):
            img.putpixel((x, 11), c['B'] if heavy else c['A'])
        if heavy:                       # heavy helmet: armoured jaw guard
            for y in (13, 14):
                for x in range(8, 16):
                    img.putpixel((x, y), c['d'] if x in (8, 15) or y == 14 else c['m'])
        for x0 in (0, 16, 24):
            band(x0, 11, x0 + 8, 'a')
        # body (vest)
        fill(20, 16, 28, 20)
        fill(28, 16, 36, 20, edge=False)
        for x0, w in ((16, 4), (20, 8), (28, 4), (32, 8)):
            fill(x0, 20, x0 + w, 32)
        for x0, x1 in ((21, 23), (25, 27)):  # pouches
            for y in range(26, 30):
                for x in range(x0, x1):
                    img.putpixel((x, y), c['a'])
        band(20, 24, 28, 'A')
        band(32, 24, 40, 'A')
        # arms: shoulder pads
        fill(44, 16, 48, 20)
        for x0 in (40, 44, 48, 52):
            fill(x0, 20, x0 + 4, 25 if not heavy else 27)
        # boots: lower legs
        for x0 in (0, 4, 8, 12):
            fill(x0, 27, x0 + 4, 32)
            band(x0, 27, x0 + 4, 'a')
        fill(8, 16, 12, 20, edge=False)
    else:
        # leggings: waist (body box) and legs
        for x0, w in ((16, 4), (20, 8), (28, 4), (32, 8)):
            fill(x0, 26, x0 + w, 32)
            band(x0, 26, x0 + w, 'a')
        fill(4, 16, 8, 20)
        for x0 in (0, 4, 8, 12):
            fill(x0, 20, x0 + 4, 31)
            band(x0, 24, x0 + 4, 'A')       # knee pads
            if heavy:
                band(x0, 25, x0 + 4, 'A')
    return img


# ---------------------------------------------------------------- chlorophyte
CHLORO_PALETTE = pal('#05210c', '#0f5a22', '#1f9a3a', '#4fd060', '#b8f5a0', a='#0f5a22', A='#1f9a3a', B='#4fd060',
                     w='#0f5a22', W='#1f9a3a', X='#4fd060')


def _noise_block(seed, stops, streaks=False):
    import random
    rnd = random.Random(seed)
    img = Image.new('RGBA', (16, 16))
    cols = [hexc(c) for c in stops]
    for y in range(16):
        band = (y // 3) % 2 if streaks else 0
        for x in range(16):
            r = rnd.random()
            i = 2 + band if r < 0.55 else (1 if r < 0.75 else (3 if r < 0.93 else 0))
            img.putpixel((x, y), cols[max(0, min(len(cols) - 1, i))])
    return img


def chlorophyte_ore(deepslate=False):
    if deepslate:
        img = _noise_block(41, ['#1c1c20', '#2c2c31', '#3a3a40', '#47474e', '#56565e'], streaks=True)
    else:
        img = _noise_block(17, ['#555555', '#666666', '#777777', '#868686', '#959595'])
    # leafy crystal clusters
    clusters = [(3, 3), (11, 4), (6, 9), (12, 12), (2, 13)]
    shape = [(0, -1, 'l'), (-1, 0, 'm'), (0, 0, 'h'), (1, 0, 'm'), (0, 1, 'd'), (1, 1, 'd'), (-1, -1, 'm')]
    p = CHLORO_PALETTE
    for cx, cy in clusters:
        for dx, dy, k in shape:
            x, y = cx + dx, cy + dy
            if 0 <= x < 16 and 0 <= y < 16:
                img.putpixel((x, y), p[k])
    return img


def chlorophyte_block():
    p = CHLORO_PALETTE
    img = Image.new('RGBA', (16, 16), p['m'])
    for i in range(16):
        img.putpixel((i, 0), p['h'])
        img.putpixel((0, i), p['l'])
        img.putpixel((i, 15), p['o'])
        img.putpixel((15, i), p['d'])
    # leaf vein
    for i in range(2, 14):
        img.putpixel((i, i), p['l'])
    for x, y in [(4, 7), (5, 6), (8, 11), (9, 10), (7, 3), (8, 4), (11, 7), (12, 8)]:
        img.putpixel((x, y), p['h'])
    for x, y in [(3, 12), (12, 3)]:
        img.putpixel((x, y), p['d'])
    return img


RAW_ROWS = [
    '................',
    '................',
    '.....oooo.......',
    '....ohllmoo.....',
    '...ohlmmmmdo....',
    '..ohlmmdmmmdoo..',
    '..olmmmmmlmmddo.',
    '.olmmdmmmhlmmdo.',
    '.olmmmmmmmmmdo..',
    '..odmmmdmmmdo...',
    '...oddmmmddo....',
    '....oodddoo.....',
    '......ooo.......',
]
NUGGET_ROWS = [
    '................',
    '................',
    '................',
    '................',
    '.......oo.......',
    '......ohlo......',
    '.....ohlmdo.....',
    '....ohlmmmdo....',
    '....olmmmddo....',
    '.....oddddo.....',
    '......oooo......',
]
BUCKET_ROWS = [
    '................',
    '....oooooooo....',
    '...ollllllllo...',
    '..olGGgGGgGGlo..',
    '..odGgGGgGgGdo..',
    '..odllllllllddo.',
    '..odmmmmmmmmdo..',
    '...odmmmmmmdo...',
    '...odmmmmmmdo...',
    '....odmmmmdo....',
    '....odmmmmdo....',
    '.....oddddo.....',
    '......oooo......',
]


def raw_chunk():
    cv = Canvas()
    cv.ascii(RAW_ROWS)
    return cv


def nugget():
    cv = Canvas()
    cv.ascii(NUGGET_ROWS, 0, 2)
    return cv


def bucket(fill_dark, fill_light):
    cv = Canvas()
    cv.ascii(BUCKET_ROWS)
    p = pal('#202226', '#4a4f57', '#7a818b', '#a9b0ba', '#d9dee5', extra={'g': fill_dark, 'G': fill_light})
    return cv.render(p)


def molten_frames(size, frames, stops, seed=3):
    """Animated molten-metal texture: a vertical strip of frames of drifting blobby noise."""
    import math
    import random
    rnd = random.Random(seed)
    cols = [hexc(c) for c in stops]
    blobs = [(rnd.random() * size, rnd.random() * size, 2 + rnd.random() * size / 4, rnd.random() * 6.28) for _ in range(9)]
    img = Image.new('RGBA', (size, size * frames))
    for f in range(frames):
        t = f / frames * 2 * math.pi
        for y in range(size):
            for x in range(size):
                v = 0.0
                for bx, by, br, ph in blobs:
                    cx = (bx + size * 0.15 * math.sin(t + ph)) % size
                    cy = (by + f * size / frames) % size
                    dx = min(abs(x - cx), size - abs(x - cx))
                    dy = min(abs(y - cy), size - abs(y - cy))
                    v += math.exp(-(dx * dx + dy * dy) / (br * br))
                i = min(len(cols) - 1, int(v * 1.6))
                img.putpixel((x, y + f * size), cols[i])
    return img


# ================================================================ cash
CASH_PALETTE = pal('#0d2a12', '#1f5a2a', '#3a8a46', '#6ab874', '#bfe8b0',
                   extra={'b': '#e8dcb0', 'B': '#c8a850', 'g': '#d8b440', 'G': '#fff0a0', 'q': '#0a1a0c'})
CASH_BUNDLE_ROWS = [
    "................",
    "................",
    "................",
    "....oooooooooo..",
    "...ohhhhhhhhhho.",
    "..ohlllllllllldo",
    "..ollbbbblllldo.",
    ".ohlllBBBlllldo.",
    ".olllbbbbbllldo.",
    "ohllllllllllddo.",
    "olmmmmmmmmmmdo..",
    "oddddddddddddo..",
    ".oooooooooooo...",
    "................",
    "................",
    "................",
]
CASH_BRICK_ROWS = [
    "................",
    "................",
    "...oooooooooo...",
    "..ohhhhhhhhhho..",
    ".ohlllllllllldo.",
    ".olllbbBBbbllldo",
    "ohhhhhhhhhhhhdo.",
    "olllllllllllldo.",
    "olllbbBBbblllddo",
    "ohhhhhhhhhhhhhdo",
    "ollllllllllllldo",
    "ollllbbBBbbllldo",
    "oddddddddddddddo",
    ".oooooooooooooo.",
    "................",
    "................",
]


def cash(brick=False):
    cv = Canvas()
    cv.ascii(CASH_BRICK_ROWS if brick else CASH_BUNDLE_ROWS)
    return cv


# ------------------------------------------------------------------------------------------------ armed undead skins
def _box_faces(u, v, w, h, d):
    """Texture rectangles of a model cube at texOffs(u, v), size w x h x d: name -> (x, y, width, height)."""
    return {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h),
            'front': (u + d, v + d, w, h), 'left': (u + d + w, v + d, d, h), 'back': (u + d + w + d, v + d, w, h)}


SKIN_PARTS = {
    'head': (0, 0, 8, 8, 8), 'hat': (32, 0, 8, 8, 8), 'body': (16, 16, 8, 12, 4),
    'arm': (40, 16, 4, 12, 4), 'leg': (0, 16, 4, 12, 4), 'arm_l': (32, 48, 4, 12, 4), 'leg_l': (16, 48, 4, 12, 4),
}


def enemy_skin(kind):
    """Original 64x64 zombie-model skins for the armed undead (uniforms, plate, char, frost)."""
    import random as _r
    rng = _r.Random(sum(ord(c) * (i + 1) for i, c in enumerate(kind)))
    img = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    px = img.load()

    def rgb(h):
        return hexc(h)

    def jit(c, amt=10):
        d = rng.randint(-amt, amt)
        return tuple(max(0, min(255, v + d)) for v in c[:3]) + (255,)

    def mix(a, b, t):
        return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3)) + (255,)

    def rect(x, y, w, h, col, noise=8):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                px[xx, yy] = jit(col, noise) if noise else col

    def camo(x, y, w, h, cols, blob=0.45):
        # blotchy pattern from a few seeded blobs
        cells = {}
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                key = (xx // 2, yy // 2)
                if key not in cells:
                    cells[key] = cols[0] if rng.random() > blob else rng.choice(cols[1:])
                px[xx, yy] = jit(cells[key], 6)

    def part(name, fn):
        u, v, w, h, d = SKIN_PARTS[name]
        for face, (x, y, fw, fh) in _box_faces(u, v, w, h, d).items():
            fn(face, x, y, fw, fh)

    S = {
        'gunner_zombie': dict(skin='#5f8a4c', dark='#3f5f32', shirt='#8a7a55', shirt2='#6e6045', pants='#3c4f6e', boots='#2a2219',
                              eye='#1a1a10', glow=None, cloth='bandana', band='#9a2a22'),
        'soldier_zombie': dict(skin='#577a4a', dark='#3a5232', shirt='#4d5b38', shirt2='#6b6a44', pants='#4d5b38', boots='#1a1a16',
                               eye='#12140e', glow='#d8e04a', cloth='helmet', band='#3f4a2c', vest='#2b2f24'),
        'juggernaut': dict(skin='#6d7f6a', dark='#4a5a48', shirt='#2a2d33', shirt2='#3a3f47', pants='#2a2d33', boots='#141518',
                           eye='#000000', glow='#ff3a2a', cloth='visor', band='#b0302a', vest='#3a3f47'),
        'blaze_trooper': dict(skin='#2a1c18', dark='#120c0a', shirt='#5a1e0e', shirt2='#3a140a', pants='#3a1a12', boots='#160c08',
                              eye='#000000', glow='#ffae2a', cloth='mask', band='#ff8a1a', lava='#ff7a10'),
        'frost_raider': dict(skin='#8fb4c0', dark='#5f8a9a', shirt='#e4ecef', shirt2='#b8c6cc', pants='#c9d4d8', boots='#4a5258',
                             eye='#0a1a2a', glow='#7fe6ff', cloth='hood', band='#f4f6f6'),
        'warlord': dict(skin='#3f5a3a', dark='#25361f', shirt='#1a1a1e', shirt2='#2a2a30', pants='#1a1a1e', boots='#0c0c0e',
                        eye='#000000', glow='#ff2020', cloth='cap', band='#e0b040', sash='#8a1a1a'),
        'shock_trooper': dict(skin='#5f7f86', dark='#3c5560', shirt='#1e2a4a', shirt2='#2c3c66', pants='#1e2a4a', boots='#0e121c',
                              eye='#000000', glow='#7fe6ff', cloth='helmet', band='#2c3c66', vest='#141c30', stripe='#7fe6ff'),
        'soul_reaper': dict(skin='#2e403c', dark='#18241f', shirt='#0e1a1a', shirt2='#162828', pants='#0e1a1a', boots='#060a0a',
                            eye='#000000', glow='#4ae0d0', cloth='hood', band='#142222'),
        'void_stalker': dict(skin='#3c2e4c', dark='#21182c', shirt='#140a1e', shirt2='#24143a', pants='#140a1e', boots='#08040c',
                             eye='#000000', glow='#c070ff', cloth='mask', band='#24143a'),
        'riot_guard': dict(skin='#58705a', dark='#3a4c3c', shirt='#1c2430', shirt2='#2c3848', pants='#1c2430', boots='#0c0e12',
                           eye='#000000', glow='#c8d8ff', cloth='visor', band='#c8d0d8', vest='#141a24'),
        'field_medic': dict(skin='#6a8a5a', dark='#465c3a', shirt='#d8d4c4', shirt2='#b8b4a4', pants='#6a6a52', boots='#2a2a20',
                            eye='#12140e', glow=None, cloth='cap', band='#b02020'),
        'commissar': dict(skin='#4a6042', dark='#2e3c28', shirt='#2a1414', shirt2='#401c1c', pants='#161616', boots='#0a0a0a',
                          eye='#000000', glow='#ff4020', cloth='cap', band='#d0a030', sash='#8a1414'),
        'demolisher': dict(skin='#5a6a4a', dark='#3a4630', shirt='#3a2a10', shirt2='#5a4218', pants='#3a2a10', boots='#141008',
                           eye='#000000', glow='#ff6a1a', cloth='visor', band='#e0a020', vest='#2a2a2a'),
        'overlord': dict(skin='#2c322a', dark='#161a14', shirt='#0a0a0c', shirt2='#1a1a20', pants='#0a0a0c', boots='#040406',
                         eye='#000000', glow='#ff2020', cloth='cap', band='#b01818', sash='#b01818'),
    }[kind]
    C = {k: rgb(v) for k, v in S.items() if isinstance(v, str) and v.startswith('#')}

    # ---- head: rotting skin, sunken eyes, torn mouth
    def head(face, x, y, w, h):
        rect(x, y, w, h, C['skin'], 12)
        for _ in range(w * h // 9):
            px[x + rng.randrange(w), y + rng.randrange(h)] = jit(C['dark'], 6)
        if kind == 'blaze_trooper':
            for _ in range(w * h // 6):
                px[x + rng.randrange(w), y + rng.randrange(h)] = jit(C['lava'], 20)
    part('head', head)
    fx, fy = 8, 8
    for ex in (fx + 1, fx + 5):
        rect(ex, fy + 3, 2, 2, C['dark'], 0)
        px[ex + (1 if ex == fx + 1 else 0), fy + 4] = C['glow'] if C.get('glow') else C['eye']
    rect(fx + 2, fy + 6, 4, 1, mix(C['dark'], (0, 0, 0, 255), 0.5), 0)
    px[fx + 3, fy + 7] = mix(C['dark'], (0, 0, 0, 255), 0.3)
    px[fx + 5, fy + 7] = (190, 180, 150, 255)   # a tooth

    # ---- body: uniform
    def body(face, x, y, w, h):
        if kind == 'soldier_zombie':
            camo(x, y, w, h, [C['shirt'], C['shirt2'], rgb('#3a2e1e'), rgb('#2e3a22')])
        elif kind == 'frost_raider':
            camo(x, y, w, h, [C['shirt'], C['shirt2'], rgb('#9aa8ae')], 0.3)
        else:
            rect(x, y, w, h, C['shirt'], 8)
    part('body', body)
    bx, by_ = 20, 20  # body front 8x12
    if kind == 'gunner_zombie':
        rect(bx, by_ + 9, 8, 3, C['pants'], 6)                  # jeans top
        for _ in range(7):                                       # torn shirt shows rotten skin
            px[bx + rng.randrange(8), by_ + rng.randrange(9)] = jit(C['skin'], 10)
        rect(bx + 3, by_ + 1, 2, 7, C['shirt2'], 4)              # button placket
    if kind in ('soldier_zombie', 'juggernaut', 'warlord', 'shock_trooper', 'demolisher', 'overlord', 'riot_guard'):
        vest = C['vest'] if 'vest' in C else C['shirt2']
        rect(bx, by_ + 1, 8, 8, vest, 5)
        for x0 in (bx + 1, bx + 5):                              # mag pouches
            rect(x0, by_ + 5, 2, 3, mix(vest, (255, 255, 255, 255), 0.12), 3)
        rect(32, by_ + 1, 8, 8, vest, 5)                         # back panel
        for xx in (bx + 1, bx + 6):                              # shoulder straps
            rect(xx, by_, 1, 1, vest, 0)
    if kind == 'shock_trooper':
        for yy in range(by_ + 1, by_ + 9):                     # glowing conduit down the vest
            px[bx + 3, yy] = C['stripe']; px[bx + 4, yy] = C['stripe']
    if kind == 'demolisher':
        for x in range(8):                                      # hazard stripes and a grenade belt
            px[bx + x, by_ + 8] = rgb('#e0a020') if (x // 2) % 2 else rgb('#141008')
        for x in (bx + 1, bx + 3, bx + 5):
            px[x, by_ + 6] = rgb('#4b5e32'); px[x, by_ + 7] = rgb('#2f3d1f')
    if kind == 'soul_reaper':
        for _ in range(10):                                     # tattered robe with soul light showing through
            px[bx + rng.randrange(8), by_ + rng.randrange(12)] = jit(C['glow'], 30)
    if kind == 'void_stalker':
        for _ in range(8):
            px[bx + rng.randrange(8), by_ + rng.randrange(12)] = jit(C['glow'], 25)
    if kind in ('juggernaut', 'demolisher'):
        for yy in range(by_ + 1, by_ + 9, 2):                    # plate rivets
            px[bx + 1, yy] = (150, 156, 166, 255); px[bx + 6, yy] = (150, 156, 166, 255)
        rect(bx, by_ + 9, 8, 1, C['band'], 0)                    # red stripe
    if kind in ('warlord', 'overlord'):
        rect(bx, by_, 8, 12, C['shirt'], 4)
        for i in range(8):                                       # red sash, shoulder to hip
            px[bx + i, by_ + 1 + i] = C['sash']; px[bx + i, by_ + 2 + i] = C['sash']
        rect(bx + 1, by_ + 2, 2, 1, C['band'], 0)                # medals
        px[bx + 1, by_ + 3] = rgb('#c03030'); px[bx + 2, by_ + 3] = rgb('#3060c0')
        rect(bx + 3, by_ + 1, 1, 9, C['band'], 0)                # gold buttons line
        for yy in range(by_ + 1, by_ + 10, 2):
            px[bx + 3, yy] = mix(C['band'], (255, 255, 255, 255), 0.3)
    if kind == 'blaze_trooper':
        for _ in range(14):                                      # burns and glowing seams
            px[bx + rng.randrange(8), by_ + rng.randrange(12)] = jit(C['lava'], 25)
        rect(bx, by_ + 10, 8, 1, C['band'], 0)
    if kind == 'frost_raider':
        rect(bx, by_, 8, 2, rgb('#f4f6f6'), 3)                   # fur collar
        for _ in range(8):
            px[bx + rng.randrange(8), by_ + 2 + rng.randrange(10)] = rgb('#d8f4ff')   # frost
    rect(bx, by_ + 9, 8, 1, mix(C['boots'], (60, 50, 30, 255), 0.4), 0)      # belt
    px[bx + 3, by_ + 9] = rgb('#b09040'); px[bx + 4, by_ + 9] = rgb('#b09040')

    # ---- arms: sleeves to the wrist, rotten hands
    def arm(face, x, y, w, h):
        if face == 'bottom':
            rect(x, y, w, h, C['skin'], 10)
            return
        if face == 'top':
            rect(x, y, w, h, C['shirt'] if kind != 'warlord' else C['band'], 6)
            return
        if kind == 'soldier_zombie':
            camo(x, y, w, h - 3, [C['shirt'], C['shirt2'], rgb('#3a2e1e')])
        elif kind == 'frost_raider':
            camo(x, y, w, h - 3, [C['shirt'], C['shirt2']], 0.3)
        elif kind == 'gunner_zombie':
            rect(x, y, w, 4, C['shirt'], 6)
            rect(x, y + 4, w, h - 7, C['skin'], 10)       # short sleeves: rotten forearms
        else:
            rect(x, y, w, h - 3, C['shirt'], 6)
        rect(x, y + h - 3, w, 3, C['skin'], 10)
        if kind in ('juggernaut', 'demolisher', 'overlord'):
            rect(x, y, w, 4, C['shirt2'], 4)              # pauldron
            px[x + 1, y + 1] = (150, 156, 166, 255)
        if kind in ('warlord', 'overlord') and face in ('front', 'right', 'left', 'back'):
            rect(x, y, w, 1, C['band'], 0)                # epaulette fringe
        if kind == 'blaze_trooper':
            for _ in range(3):
                px[x + rng.randrange(w), y + rng.randrange(h)] = jit(C['lava'], 25)
    part('arm', arm)
    part('arm_l', arm)

    # ---- legs
    def leg(face, x, y, w, h):
        if face == 'bottom':
            rect(x, y, w, h, C['boots'], 4)
            return
        if kind == 'soldier_zombie':
            camo(x, y, w, h, [C['pants'], C['shirt2'], rgb('#3a2e1e')])
        elif kind == 'frost_raider':
            camo(x, y, w, h, [C['pants'], C['shirt2']], 0.3)
        else:
            rect(x, y, w, h, C['pants'], 6)
        if face != 'top':
            rect(x, y + h - 4, w, 4, C['boots'], 4)
        if kind == 'gunner_zombie' and face == 'front':
            px[x + 1, y + 3] = jit(C['skin'], 8); px[x + 2, y + 4] = jit(C['skin'], 8)   # torn knee
        if kind in ('juggernaut', 'demolisher') and face == 'front':
            rect(x, y + 2, w, 3, C['shirt2'], 3)          # knee plate
    part('leg', leg)
    part('leg_l', leg)

    # ---- hat layer (helmets, hoods, masks); transparent where nothing is worn
    hx = lambda face: _box_faces(32, 0, 8, 8, 8)[face]   # noqa: E731
    cloth = S['cloth']
    if cloth == 'bandana':
        x, y, w, h = hx('front'); rect(x, y + 6, w, 2, C['band'], 6)            # bandana over the mouth
        for f in ('left', 'right', 'back'):
            x, y, w, h = hx(f); rect(x, y + 6, w, 2, C['band'], 6)
        x, y, w, h = hx('back'); px[x + 3, y + 7] = C['band']
    elif cloth == 'helmet':
        for f in ('top', 'left', 'right', 'back', 'front'):
            x, y, w, h = hx(f)
            rect(x, y, w, h if f == 'top' else 3, C['band'], 6)
        x, y, w, h = hx('front')
        rect(x + 1, y + 3, 6, 1, rgb('#1a1a1a'), 0)                          # goggle strap
        rect(x + 1, y + 2, 2, 1, rgb('#6a7a40'), 0); rect(x + 5, y + 2, 2, 1, rgb('#6a7a40'), 0)
    elif cloth == 'visor':
        for f in ('top', 'left', 'right', 'back', 'front'):
            x, y, w, h = hx(f)
            rect(x, y, w, h, C['shirt2'], 5)
        x, y, w, h = hx('front')
        rect(x + 1, y + 3, 6, 2, rgb('#120a0a'), 0)
        rect(x + 2, y + 3, 4, 1, C['glow'], 0)                                # glowing visor slit
        for yy in range(y + 5, y + 8):
            for xx in range(x + 1, x + 7, 2):
                px[xx, yy] = rgb('#20242a')                                     # breathing grille
    elif cloth == 'mask':
        x, y, w, h = hx('front')
        rect(x + 1, y + 2, 6, 6, rgb('#1a1410'), 3)
        rect(x + 1, y + 3, 2, 2, C['glow'], 0); rect(x + 5, y + 3, 2, 2, C['glow'], 0)   # lenses
        rect(x + 3, y + 6, 2, 2, rgb('#3a2e26'), 0)                                     # filter
        for f in ('left', 'right'):
            x, y, w, h = hx(f); rect(x, y + 3, w, 1, rgb('#1a1410'), 0)
    elif cloth == 'hood':
        for f in ('top', 'left', 'right', 'back'):
            x, y, w, h = hx(f)
            rect(x, y, w, h, C['band'], 8)
        x, y, w, h = hx('front')
        rect(x, y, w, 2, C['band'], 8); rect(x, y, 1, h, C['band'], 8); rect(x + 7, y, 1, h, C['band'], 8)
        rect(x + 1, y + 6, 6, 2, rgb('#dfe6e8'), 4)                            # scarf
    elif cloth == 'cap':
        for f in ('top', 'left', 'right', 'back', 'front'):
            x, y, w, h = hx(f)
            rect(x, y, w, h if f == 'top' else 2, C['shirt'], 3)
        for f in ('left', 'right', 'back', 'front'):
            x, y, w, h = hx(f); rect(x, y + 2, w, 1, C['band'], 0)             # gold band
        x, y, w, h = hx('front')
        rect(x + 3, y, 2, 2, C['band'], 0)                                       # badge
        px[x + 3, y + 1] = rgb('#c03030')
    return img


WAR_HORN_ROWS = [
    "................",
    "................",
    "...........ooo..",
    "..........ohhho.",
    ".........ohlllAo",
    "........ohllBlAo",
    ".......ohlllBldo",
    "......ohlllBlldo",
    "....ooAAllBlldo.",
    "..oohAAAlllldo..",
    ".ohllAAAllddo...",
    "ohllldddddoo....",
    "olldddoooo......",
    "odddoo..........",
    ".ooo............",
    "................",
]
WAR_HORN_PALETTE = {k: hexc(v) for k, v in {
    'o': '#1a120c', 'd': '#6e4a2a', 'm': '#9a7048', 'l': '#c49a6a', 'h': '#e8cfa4',
    'A': '#3a3f47', 'B': '#8a1a1a'}.items()}


def war_horn():
    cv = Canvas()
    cv.ascii(WAR_HORN_ROWS)
    return cv


# ------------------------------------------------------------------------------------------------ v6: wrench, manual, multiblock blocks
def _img16():
    return Image.new('RGBA', (16, 16), (0, 0, 0, 0))


def _put(img, pts, col):
    for x, y in pts:
        if 0 <= x < 16 and 0 <= y < 16:
            img.putpixel((x, y), hexc(col))


def gunsmith_wrench():
    """Open-end wrench on the diagonal: steel head top-right with its jaw, red rubber grip bottom-left."""
    import math as _m
    img = _img16()
    fill = {}
    ax, ay, bx, by = 2.5, 13.5, 10.5, 5.5
    for y in range(16):
        for x in range(16):
            px_, py_ = x + 0.5, y + 0.5
            vx, vy = bx - ax, by - ay
            t = max(0.0, min(1.0, ((px_ - ax) * vx + (py_ - ay) * vy) / (vx * vx + vy * vy)))
            d = _m.hypot(px_ - (ax + t * vx), py_ - (ay + t * vy))
            if d <= 1.15:
                fill[(x, y)] = ('grip' if t < 0.5 else 'steel', (px_ - ax - t * vx) - (py_ - ay - t * vy))
            hd = _m.hypot(px_ - 12.0, py_ - 4.0)
            jaw = (px_ - 12.0) + (4.0 - py_) > 0.8 and abs((px_ - 12.0) - (4.0 - py_)) < 1.6
            if hd <= 3.2 and not jaw:
                fill[(x, y)] = ('steel', (px_ - 12.0) - (py_ - 4.0))
    cols = {'grip': ['#5a0e0a', '#8a1a14', '#c23a2a'], 'steel': ['#3c424a', '#7a838e', '#c8d0da']}
    for (x, y), (kind, side) in fill.items():
        c = cols[kind]
        img.putpixel((x, y), hexc(c[2] if side < -0.6 else c[0] if side > 0.6 else c[1]))
    for y in range(16):
        for x in range(16):
            if (x, y) in fill:
                continue
            if any((x + dx, y + dy) in fill for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                img.putpixel((x, y), hexc('#121417'))
    for x, y in ((6, 9), (7, 8)):          # grip ridges
        if (x, y) in fill:
            img.putpixel((x, y), hexc('#3a0806'))
    return img


def tycoon_manual():
    """Field manual: olive cover, gold crosshair emblem, page edges."""
    img = _img16()
    for y in range(2, 15):
        for x in range(2, 14):
            _put(img, [(x, y)], '#3e4729' if (x + y) % 5 else '#2a311c')
    for x in range(2, 14):
        _put(img, [(x, 1), (x, 15)], '#14160c')
    for y in range(1, 16):
        _put(img, [(1, y), (14, y)], '#14160c')
    for y in range(2, 15):
        _put(img, [(13, y)], '#e8dcc0' if y % 2 else '#cfc2a4')     # page edges
        _put(img, [(2, y)], '#56613a')                                # spine highlight
    for x in range(3, 13):
        _put(img, [(x, 2)], '#727f4d')
    # crosshair emblem
    gold = '#e0b040'
    _put(img, [(6, 6), (7, 6), (8, 6), (5, 7), (9, 7), (5, 8), (9, 8), (5, 9), (9, 9), (6, 10), (7, 10), (8, 10)], gold)
    _put(img, [(7, 4), (7, 5), (7, 11), (7, 12), (3, 8), (4, 8), (10, 8), (11, 8)], gold)
    _put(img, [(7, 8)], '#ff4a3a')
    # title strip
    for x in range(4, 11):
        _put(img, [(x, 13)], '#a8801f')
    return img


def _plate(img, base, rng, rivets=True):
    o, d, m, l, hi = [hexc(c) for c in base]
    for y in range(16):
        for x in range(16):
            r = rng.random()
            img.putpixel((x, y), d if r < 0.08 else l if r > 0.94 else m)
    for i in range(16):
        img.putpixel((i, 0), l); img.putpixel((0, i), l)
        img.putpixel((i, 15), o); img.putpixel((15, i), o)
    if rivets:
        for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
            img.putpixel((x, y), hi)
            img.putpixel((x, y + 1), o)


def gunmetal_casing():
    import random as _r
    img = _img16()
    _plate(img, ['#121417', '#22262b', '#33383f', '#4a5059', '#6b737d'], _r.Random(11))
    for x in range(3, 13):                     # cross brace
        img.putpixel((x, x), hexc('#1c1f23')); img.putpixel((x, 15 - x), hexc('#1c1f23'))
        img.putpixel((x, x - 1 if x > 3 else x), hexc('#4a5059'))
    return img


def arms_machinery():
    import random as _r
    img = _img16()
    _plate(img, ['#161a0e', '#2a311c', '#3e4729', '#56613a', '#727f4d'], _r.Random(12))
    # window onto a gear
    for y in range(4, 12):
        for x in range(4, 12):
            img.putpixel((x, y), hexc('#0c0e10'))
    gear = hexc('#a8801f')
    for x, y in [(7, 5), (8, 5), (6, 6), (9, 6), (5, 7), (10, 7), (5, 8), (10, 8), (6, 9), (9, 9), (7, 10), (8, 10),
                 (7, 4), (8, 4), (4, 7), (4, 8), (11, 7), (11, 8), (7, 11), (8, 11)]:
        if 4 <= x < 12 and 4 <= y < 12:
            img.putpixel((x, y), gear)
    img.putpixel((7, 7), hexc('#f2d67a')); img.putpixel((8, 8), hexc('#6e4e12'))
    for x in range(3, 13):                     # hazard stripe at the bottom
        img.putpixel((x, 13), hexc('#e0b030') if (x // 2) % 2 else hexc('#14160c'))
    return img


def power_coil(top=False):
    import random as _r
    img = _img16()
    if top:
        _plate(img, ['#08090b', '#121417', '#1c1f23', '#282c31', '#3a3f45'], _r.Random(13), rivets=False)
        for y in range(5, 11):
            for x in range(5, 11):
                img.putpixel((x, y), hexc('#a82a18'))
        for x, y in [(8, 5), (7, 6), (7, 7), (8, 7), (9, 7), (8, 8), (7, 9), (7, 10)]:
            img.putpixel((x, y), hexc('#ffe14a'))
        return img
    for y in range(16):
        for x in range(16):
            band = y % 3
            img.putpixel((x, y), hexc('#d47a45') if band == 0 else hexc('#a8552a') if band == 1 else hexc('#6e3417'))
    for x in range(16):
        for y in (0, 1, 14, 15):
            img.putpixel((x, y), hexc('#22262b') if y in (1, 14) else hexc('#121417'))
    for y in range(2, 14):
        img.putpixel((0, y), hexc('#22262b')); img.putpixel((15, y), hexc('#22262b'))
    return img


def license_paper(seal, ribbon, mark='$'):
    """A business license: a cream certificate with a border, lines of text, an emblem and a wax seal with ribbons."""
    img = _img16()
    paper, edge, shade, ink = '#efe6cc', '#6b5a3a', '#d8ccaa', '#8a7a5a'
    for y in range(3, 13):
        for x in range(1, 15):
            _put(img, [(x, y)], paper if (x + y) % 7 else '#e6dcbe')
    for x in range(1, 15):
        _put(img, [(x, 2), (x, 13)], edge)
    for y in range(2, 14):
        _put(img, [(0, y), (15, y)], edge)
    for x in range(2, 14):
        _put(img, [(x, 3)], shade)
        _put(img, [(x, 12)], shade)
    # title bar and text lines
    for x in range(3, 13):
        _put(img, [(x, 5)], ribbon)
    for y, (a, b) in ((7, (3, 11)), (9, (3, 9))):
        for x in range(a, b):
            if x % 3 != 2:
                _put(img, [(x, y)], ink)
    # emblem top-left
    _put(img, [(2, 4)], seal)
    # wax seal bottom right with ribbons
    sc = [(11, 9), (12, 9), (13, 9), (10, 10), (11, 10), (12, 10), (13, 10), (14, 10), (10, 11), (11, 11), (12, 11), (13, 11),
          (14, 11), (11, 12), (12, 12), (13, 12)]
    _put(img, sc, seal)
    _put(img, [(11, 10), (12, 9)], '#ffffff' if seal in ('#c8ccd4', '#e8b830') else '#ffd0b0')
    _put(img, [(11, 13), (11, 14), (13, 13), (13, 14), (10, 15), (14, 15)], ribbon)
    if mark == '$':
        _put(img, [(12, 10), (12, 11)], edge)
    return img


def tycoon_tablet():
    """The Tycoon Tablet: a dark slate with a lit screen showing a rising green graph and a gold coin."""
    img = _img16()
    body, edge, hi = '#2a2f37', '#16191e', '#4a525e'
    for y in range(1, 15):
        for x in range(2, 14):
            _put(img, [(x, y)], body)
    for x in range(3, 13):
        _put(img, [(x, 0)], edge)
        _put(img, [(x, 15)], edge)
    for y in range(1, 15):
        _put(img, [(1, y)], edge)
        _put(img, [(14, y)], edge)
    _put(img, [(2, 1), (13, 1), (2, 14), (13, 14)], edge)
    for x in range(3, 13):
        _put(img, [(x, 1)], hi)
    # screen
    for y in range(3, 12):
        for x in range(3, 13):
            _put(img, [(x, y)], '#0f2a3f' if y < 7 else '#123247')
    # grid line and rising graph
    for x in range(3, 13):
        _put(img, [(x, 9)], '#1c4560')
    graph = [(3, 10), (4, 10), (5, 9), (6, 9), (7, 8), (8, 8), (9, 6), (10, 7), (11, 5), (12, 4)]
    _put(img, graph, '#5bd46a')
    _put(img, [(12, 4), (11, 5)], '#a8f0b0')
    # gold coin top-left of the screen
    _put(img, [(4, 4), (5, 4), (4, 5), (5, 5)], '#e8b830')
    _put(img, [(4, 4)], '#fff0a0')
    # home button
    _put(img, [(7, 13), (8, 13)], '#5a6270')
    return img


# =====================================================================================================================
# 32x32 sprites: the most-used item shapes redrawn at twice the resolution (same shade letters, same palettes)
# =====================================================================================================================
def _bands(p, lo, hi, names):
    """Shade name for position p across a band from lo to hi (inclusive)."""
    t = (p - lo) / max(1, hi - lo)
    return names[min(len(names) - 1, int(t * len(names)))]


def _hd_barrel():
    """A rifle barrel, rear bottom-left to muzzle top-right: breech block, fluted tube, gas block with a sight post,
    and a ported muzzle brake."""
    cv = Canvas(32)
    for y in range(32):
        for x in range(32):
            s, p = x - y, x + y          # along the barrel / across it (smaller p = the upper-left, lit side)
            c = None
            if -21 <= s <= 17 and 27 <= p <= 35:
                c = _bands(p, 27, 35, 'hllmmmdd')
                if 30 <= p <= 31 and -12 <= s <= -1 and s % 2 == 0:
                    c = 'd'              # flutes
            if -25 <= s <= -15 and 25 <= p <= 37:
                c = _bands(p, 25, 37, 'BAAAAaaa')
                if s in (-25, -15):
                    c = 'a'
                if s == -19 and p == 27:
                    c = 'k'              # extractor cut
            if 1 <= s <= 5 and 26 <= p <= 36:
                c = _bands(p, 26, 36, 'hlmmmdd')
                if s == 3 and p == 28:
                    c = 'k'              # cross pin
            if 2 <= s <= 4 and 22 <= p <= 25:
                c = 'l' if p < 24 else 'm'   # front sight post
            if 17 <= s <= 23 and 26 <= p <= 36:
                c = _bands(p, 26, 36, 'hllmmdd')
                if s in (18, 20) and 28 <= p <= 34:
                    c = 'k'              # brake ports
                if s == 23:
                    c = 'h' if p < 31 else 'l'
            if c:
                cv.set(x, y, c)
    cv.outline()
    return cv


def _hd_receiver():
    """An AR-style receiver, muzzle to the right: rail, charging handle, forward assist, ejection port with the bolt,
    magwell, trigger guard and a raked pistol grip."""
    cv = Canvas(32)
    cv.rect(3, 9, 28, 16, fill='m')                         # upper
    for y in range(10, 16):
        cv.set(27, y, 'd')
    for x in range(4, 28):                                  # rail
        cv.set(x, 8, 'l' if (x // 2) % 2 == 0 else 'd')
        cv.set(x, 7, 'h' if (x // 2) % 2 == 0 else '.')
    cv.rect(1, 9, 3, 10, fill='l', hi='h', lo='d')          # charging handle
    cv.rect(16, 11, 22, 14, fill='k', bevel=False)          # ejection port
    cv.rect(18, 12, 20, 13, fill='l', hi='h', lo='d')       # bolt
    cv.disc(12.5, 12.5, 1.6, ('h', 'l', 'd'))               # forward assist
    cv.rect(13, 15, 15, 16, fill='d', bevel=False)          # brass deflector
    for x in range(5, 11, 2):
        cv.set(x, 13, 'd')                                  # roll mark
    cv.rect(5, 17, 25, 20, fill='m', hi='l', lo='d')        # lower
    cv.set(7, 18, 'h'); cv.set(23, 18, 'h')                 # takedown pins
    cv.rect(16, 21, 22, 26, fill='m', hi='l', lo='d')       # magwell
    for x in range(17, 22):
        cv.set(x, 26, 'k')
    cv.rect(23, 18, 24, 19, fill='l', bevel=False)          # mag release
    for x in range(10, 16):                                 # trigger guard
        cv.set(x, 23, 'd')
    cv.set(15, 21, 'd'); cv.set(15, 22, 'd')
    cv.line(12, 21, 12, 22, 'l')                            # trigger
    cv.set(13, 22, 'l')
    cv.poly([(5, 21), (10, 21), (8, 30), (3, 30)], lambda x, y: 'A')   # grip
    for y in range(21, 30):
        xs = [x for x in range(32) if cv.get(x, y) == 'A']
        if xs:
            cv.set(min(xs), y, 'B')
            cv.set(max(xs), y, 'a')
            if y % 2 == 0 and len(xs) > 3:
                cv.set(min(xs) + 2, y, 'a')                 # grip texture
    cv.set(9, 19, 'd'); cv.set(9, 20, 'd')                  # selector
    cv.outline()
    return cv


def _hd_trigger_group():
    """A drop-in trigger pack: housing with pins, hammer, curved trigger blade and a coiled spring."""
    cv = Canvas(32)
    cv.rect(4, 10, 27, 18, fill='m')
    for x in range(5, 27):
        cv.set(x, 11, 'l')
    cv.disc(8.5, 14.5, 1.6, ('k', 'd', 'm'))                # pin holes
    cv.disc(23.5, 14.5, 1.6, ('k', 'd', 'm'))
    cv.poly([(19, 4), (24, 4), (26, 10), (19, 10)], lambda x, y: 'B' if x < 21 else 'A' if x < 24 else 'a')  # hammer
    cv.set(21, 5, 'k')
    for i, y in enumerate(range(4, 10)):                    # spring
        cv.set(10 + (i % 2) * 2, y, 'h'); cv.set(11, y, 'd')
    cv.rect(9, 9, 13, 10, fill='d', bevel=False)
    for y in range(18, 26):                                 # trigger blade, curving back
        x = 15 - (y - 18) // 3
        cv.set(x, y, 'A'); cv.set(x + 1, y, 'a'); cv.set(x - 1, y, 'B')
    cv.rect(5, 18, 8, 21, fill='d', hi='m', lo='k')        # mounting tabs
    cv.rect(23, 18, 26, 21, fill='d', hi='m', lo='k')
    cv.set(14, 15, 'k'); cv.set(16, 15, 'k')                # disconnector
    cv.outline()
    return cv


def _hd_stock():
    """A stock in the tier's furniture: buffer tube and castle nut, cheek riser, adjustment lever, ribbed butt pad,
    sling slot."""
    cv = Canvas(32)
    cv.rect(19, 11, 31, 15, fill='m')                       # buffer tube
    for x in range(20, 31, 3):
        cv.set(x, 15, 'd')
    cv.rect(27, 10, 29, 16, fill='d', hi='l', lo='k')       # castle nut
    body = [(4, 7), (12, 8), (21, 10), (21, 17), (14, 21), (4, 23)]
    cv.poly(body, lambda x, y: 'W')
    for y in range(32):
        xs = [x for x in range(32) if cv.get(x, y) == 'W']
        if xs:
            cv.set(min(xs), y, 'X')
            if y == min(yy for yy in range(32) if any(cv.get(x, yy) == 'W' for x in range(32))):
                for x in xs:
                    cv.set(x, y, 'X')
            cv.set(max(xs), y, 'w')
    for x in range(7, 17):                                  # cheek riser line
        cv.set(x, 10 + (x - 7) // 5, 'X')
    cv.poly([(8, 12), (15, 13), (15, 17), (8, 19)], '.')    # skeleton window
    cv.rect(17, 13, 18, 14, fill='k', bevel=False)          # sling slot
    cv.rect(15, 18, 17, 19, fill='d', hi='m', lo='k')       # adjustment lever
    cv.rect(1, 6, 4, 24, fill='a', hi='A', lo='a')          # butt pad
    for y in range(8, 24, 2):
        cv.set(2, y, 'k'); cv.set(3, y, 'k')
    cv.outline()
    return cv


def ingot32(gem=False):
    """An ingot: lit top face with a stamped mark, front face, shaded end."""
    cv = Canvas(32)
    cv.poly([(9, 10), (28, 10), (23, 16), (4, 16)], lambda x, y: 'l' if y > 10 else 'h')   # top
    cv.poly([(4, 16), (23, 16), (23, 22), (4, 22)], lambda x, y: 'm' if y < 21 else 'd')   # front
    cv.poly([(23, 16), (28, 10), (28, 16), (23, 22)], lambda x, y: 'd')                     # end
    for x in range(5, 23):
        cv.set(x, 16, 'h' if x < 20 else 'l')               # front edge highlight
    cv.rect(13, 12, 18, 14, fill='m', bevel=False)          # stamp
    cv.set(14, 13, 'd'); cv.set(16, 13, 'd'); cv.set(15, 12, 'd')
    for x in (7, 11, 19):
        cv.set(x, 19, 'l')                                  # glints on the front
    if gem:
        cv.set(20, 12, 'B'); cv.set(21, 12, 'A'); cv.set(20, 13, 'A'); cv.set(11, 18, 'B')
    cv.outline()
    return cv


def sheet32(gem=False):
    """A pressed plate: bevelled edge, brushed face, a centre boss and four rivet holes."""
    cv = Canvas(32)
    cv.rect(5, 4, 26, 27, fill='l')
    cv.rect(6, 5, 25, 26, fill='l', hi='h', lo='d')
    for y in range(7, 25, 3):
        for x in range(8, 24):
            if (x + y) % 5 == 0:
                cv.set(x, y, 'h')                           # brushing
    cv.rect(11, 11, 20, 20, fill='m', hi='d', lo='h')       # pressed centre
    cv.rect(13, 13, 18, 18, fill='l', hi='h', lo='m')
    for (x, y) in ((8, 7), (23, 7), (8, 24), (23, 24)):
        cv.set(x, y, 'k'); cv.set(x + 1, y, 'd'); cv.set(x, y + 1, 'd')
    if gem:
        cv.set(15, 15, 'B'); cv.set(16, 15, 'A'); cv.set(15, 16, 'A'); cv.set(9, 11, 'B')
    cv.outline()
    return cv


def powder32():
    """A heap of powder: a dithered mound with loose grains."""
    import random as _r
    rng = _r.Random(7)
    cv = Canvas(32)
    for y in range(10, 28):
        for x in range(3, 30):
            dx, dy = (x - 15.5) / 12.0, (y - 27.5) / 15.0
            if dx * dx + dy * dy <= 1.0 and y <= 27:
                t = (x - 4) * 0.6 + (y - 10) * 0.6 + rng.random() * 6
                cv.set(x, y, 'h' if t < 6 else 'l' if t < 12 else 'm' if t < 19 else 'd')
    for _ in range(14):
        x, y = rng.randrange(4, 28), rng.randrange(12, 27)
        if cv.get(x, y) != '.':
            cv.set(x, y, rng.choice('hd'))
    for (x, y) in ((27, 22), (4, 25), (28, 26), (25, 18)):
        cv.set(x, y, 'l')
    return cv


def cylinder32(cv, x, top, w, h, open_top=False, tip=0, band=None, rim=True):
    """Upright round at 32 px: shaded across, extractor groove and rim at the base, optional pointed head."""
    names = 'hllmmdd' if w >= 6 else 'hlmd' if w >= 4 else 'hmd'
    for yy in range(top, top + h):
        for i in range(w):
            c = names[min(len(names) - 1, i * len(names) // w)]
            if rim and yy == top + h - 3:
                c = 'd' if i else 'm'
            cv.set(x + i, yy, c)
    if open_top:
        for i in range(1, w - 1):
            cv.set(x + i, top, 'k')
            cv.set(x + i, top + 1, 'd' if i > 1 else 'm')
    if tip:
        for t in range(tip):
            row = top - 1 - t
            inset = int(round((t + 1) * w / (2.0 * tip + 2)))
            for i in range(inset, w - inset):
                c = 'h' if i == inset else names[min(len(names) - 1, i * len(names) // w)]
                if band and t == 0:
                    c = band
                cv.set(x + i, row, c)
    return cv


def _hd_casings(kind):
    cv = Canvas(32)
    spots = {'pistol': [(3, 15, 6, 10), (13, 11, 6, 10), (23, 17, 6, 10)],
             'rifle': [(3, 10, 6, 17), (13, 6, 6, 17), (23, 12, 6, 17)],
             'heavy': [(4, 6, 9, 23), (18, 4, 9, 23)]}[kind]
    for (x, top, w, h) in spots:
        cylinder32(cv, x, top, w, h, open_top=True)
        if kind != 'pistol':
            for i in range(1, w - 1):                       # shoulder
                cv.set(x + i, top + 3, 'l' if i < w // 2 else 'm')
    cv.outline()
    return cv


def _hd_shotgun_hulls():
    cv = Canvas(32)
    for (x, top) in [(3, 10), (13, 6), (23, 12)]:
        cylinder32(cv, x, top, 6, 16, open_top=True, rim=False)
        for yy in range(top + 11, top + 16):
            for i in range(6):
                cv.set(x + i, yy, 'B' if i < 2 else 'A' if i < 4 else 'a')
        for i in range(6):
            cv.set(x + i, top + 11, 'h' if i < 3 else 'l')
    cv.outline()
    return cv


BULLET_SHAPES32 = {
    'small': (6, 6, 4, [(3, 18), (13, 14), (23, 20)]),
    'magnum': (8, 6, 5, [(3, 18), (18, 14)]),
    'rifle': (6, 8, 6, [(3, 18), (13, 14), (23, 20)]),
    'full': (6, 10, 6, [(3, 16), (13, 12), (23, 18)]),
    'heavy': (8, 10, 8, [(3, 18), (18, 14)]),
}


def _hd_bullets(shape, band=None):
    cv = Canvas(32)
    w, h, tip, positions = BULLET_SHAPES32[shape]
    for (x, top) in positions:
        cylinder32(cv, x, top, w, h, tip=tip, band=band, rim=False)
        for i in range(w):
            cv.set(x + i, top + 1, 'd' if i else 'm')     # cannelure
    cv.outline()
    return cv


def _hd_buckshot():
    cv = Canvas(32)
    for (x, y) in [(7, 19), (15, 17), (23, 19), (11, 23), (19, 23), (11, 12), (19, 11)]:
        cv.disc(x, y, 3.2)
    cv.outline()
    return cv


def _hd_incomplete_cartridge():
    cv = Canvas(32)
    cylinder32(cv, 12, 11, 8, 17, open_top=True)
    cv.outline()
    return cv


def _hd_nugget():
    cv = Canvas(32)
    for (x, y, r) in [(12, 17, 4.2), (19, 15, 3.6), (16, 21, 3.4), (22, 21, 2.6)]:
        cv.disc(x, y, r)
    cv.outline()
    return cv


def _hd_raw_chunk():
    cv = Canvas(32)
    cv.poly([(8, 9), (19, 6), (26, 12), (27, 22), (18, 27), (7, 24), (4, 15)],
            lambda x, y: 'h' if x + y < 22 else 'l' if x + y < 32 else 'm' if x + y < 42 else 'd')
    for (x, y) in ((12, 13), (18, 18), (21, 11), (10, 20), (16, 23)):
        cv.set(x, y, 'd'); cv.set(x + 1, y, 'h')
    cv.outline()
    return cv


_ROWS_16 = None


def _from_rows_32(rows, auto_outline, gem):
    if rows is INGOT_ROWS:
        return ingot32(gem)
    if rows is SHEET_ROWS:
        return sheet32(gem)
    if rows is POWDER_ROWS:
        cv = powder32()
        if auto_outline:
            cv.outline()
        return cv
    return None


def _fuse(cv, cx, top):
    """Grenade fuse: cap, spoon down the side and the pull ring."""
    cv.rect(cx - 3, top, cx + 2, top + 3, fill='A', hi='B', lo='a')
    cv.rect(cx - 2, top - 2, cx + 1, top - 1, fill='A', hi='B', lo='a')
    for y in range(top + 1, top + 13):                      # spoon
        x = cx + 3 + (1 if y > top + 3 else 0)
        cv.set(x, y, 'B' if y < top + 6 else 'A')
        cv.set(x + 1, y, 'a')
    for (dx, dy) in ((0, -2), (1, -2), (2, -1), (2, 0), (2, 1), (1, 2), (0, 2), (-1, 1), (-1, 0), (-1, -1)):
        cv.set(cx + 6 + dx, top - 2 + dy, 'B' if dy < 0 else 'A')   # ring


def _hd_grenade(kind):
    cv = Canvas(32)
    if kind == 'frag':
        for y in range(10, 31):
            for x in range(5, 27):
                dx, dy = (x + 0.5 - 15.5) / 9.5, (y + 0.5 - 20.0) / 10.0
                if dx * dx + dy * dy <= 1.0:
                    t = (dx + dy) * 0.5 + 0.5
                    c = 'hlmmmdd'[min(6, int(t * 7))]
                    if x % 4 == 0 or y % 4 == 0:
                        c = 'd' if c != 'h' else 'l'           # pineapple segments
                    cv.set(x, y, c)
        _fuse(cv, 15, 6)
    else:
        names = 'hllmmmdd'
        for y in range(10, 30):
            for i in range(14):
                c = names[min(7, i * 8 // 14)]
                if y == 29:
                    c = 'd'
                cv.set(9 + i, y, c)
        if kind == 'flashbang':
            for y in range(13, 28, 3):
                for x in range(11, 21, 3):
                    cv.set(x, y, 'k'); cv.set(x + 1, y, 'd')
        else:
            for y in range(17, 21):
                for i in range(14):
                    cv.set(9 + i, y, 'x')                       # coloured band
                cv.set(9, y, 'h')
            for x in range(12, 20):
                cv.set(x, 23, 'd')                              # stencil line
        for i in range(14):
            cv.set(9 + i, 10, 'l')
        _fuse(cv, 15, 6)
    cv.outline()
    return cv


def _shade_fill(cv, test, x0, y0, x1, y1, names='hlmmmd', tilt=(1.0, 1.0)):
    """Fill pixels where test(x, y) holds, shaded from the top-left (names light to dark)."""
    span = (x1 - x0) * tilt[0] + (y1 - y0) * tilt[1]
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            if test(x, y):
                t = ((x - x0) * tilt[0] + (y - y0) * tilt[1]) / max(1, span)
                cv.set(x, y, names[min(len(names) - 1, int(t * len(names)))])


def _hd_armor_icon(kind):
    cv = Canvas(32)
    if kind == 'helmet':
        # ballistic helmet: dome, rim, side rails, NVG shroud, chin straps
        _shade_fill(cv, lambda x, y: ((x + 0.5 - 16) / 12.5) ** 2 + ((y + 0.5 - 21) / 14) ** 2 <= 1 and y <= 21, 3, 6, 28, 21)
        for x in range(4, 28):
            cv.set(x, 21, 'a'); cv.set(x, 22, 'a' if x in (4, 27) or 9 < x < 22 else '.')
        for x in range(5, 27):
            cv.set(x, 17, 'A' if x < 9 or x > 22 else cv.get(x, 17))   # side rails
            cv.set(x, 18, 'a' if x < 9 or x > 22 else cv.get(x, 18))
        cv.rect(13, 11, 18, 14, fill='a', hi='A', lo='k')               # NVG shroud
        cv.set(15, 12, 'B')
        for y in range(23, 28):                                         # straps
            cv.set(7, y, 'a'); cv.set(24, y, 'a')
        cv.set(8, 27, 'A'); cv.set(23, 27, 'A')
        for (x, y) in ((10, 10), (21, 10), (8, 14), (23, 14)):
            cv.set(x, y, 'd')                                           # hook-and-loop patches
    elif kind == 'vest':
        # plate carrier: shoulder straps, front plate, MOLLE rows, three mag pouches, admin pouch
        body = [(4, 9), (10, 7), (10, 4), (13, 4), (13, 9), (19, 9), (19, 4), (22, 4), (22, 7), (28, 9), (28, 29), (4, 29)]
        cv.poly(body, lambda x, y: 'm')
        _shade_fill(cv, lambda x, y: cv.get(x, y) == 'm', 4, 4, 28, 29, 'llmmmd')
        for y in range(13, 20, 2):
            for x in range(6, 27):
                if x % 3:
                    cv.set(x, y, 'd')                                   # MOLLE webbing
        cv.rect(12, 9, 20, 12, fill='a', hi='A', lo='k')               # admin pouch
        for i, x in enumerate((6, 13, 20)):
            cv.rect(x, 21, x + 6, 28, fill='a', hi='A', lo='k')        # mag pouches
            cv.rect(x + 1, 21, x + 5, 23, fill='A', hi='l', lo='a')    # flaps
            cv.set(x + 3, 23, 'k')
        for y in range(4, 9):
            cv.set(11, y, 'h'); cv.set(20, y, 'h')
    elif kind == 'leggings':
        # combat trousers: belt, cargo pockets, knee pads
        cv.poly([(6, 4), (26, 4), (27, 29), (18, 29), (16, 12), (14, 29), (5, 29)], lambda x, y: 'm')
        _shade_fill(cv, lambda x, y: cv.get(x, y) == 'm', 5, 4, 27, 29, 'lmmmd')
        for x in range(6, 26):
            cv.set(x, 4, 'a'); cv.set(x, 5, 'A')                       # belt
        cv.rect(14, 4, 17, 6, fill='l', hi='h', lo='a')                # buckle
        cv.rect(6, 13, 10, 18, fill='d', hi='l', lo='k')               # cargo pockets
        cv.rect(22, 13, 26, 18, fill='d', hi='l', lo='k')
        cv.rect(6, 20, 13, 24, fill='a', hi='A', lo='k')               # knee pads
        cv.rect(19, 20, 26, 24, fill='a', hi='A', lo='k')
    else:
        # boots: two combat boots with laces, padded collars and lug soles
        for x0 in (3, 17):
            cv.poly([(x0 + 1, 5), (x0 + 8, 5), (x0 + 8, 21), (x0 + 12, 23), (x0 + 12, 27), (x0, 27), (x0, 5)], lambda x, y: 'm')
            _shade_fill(cv, lambda x, y: cv.get(x, y) == 'm', x0, 5, x0 + 12, 27, 'lmmmd')
            for x in range(x0, x0 + 9):
                cv.set(x, 5, 'A'); cv.set(x, 6, 'a')                   # padded collar
            for y in range(8, 20, 2):
                cv.set(x0 + 5, y, 'l'); cv.set(x0 + 6, y, 'a')          # laces
            for x in range(x0, x0 + 13):
                cv.set(x, 27, 'k'); cv.set(x, 26, 'd' if x % 2 else 'k')  # sole and lugs
    cv.outline()
    return cv


def _hd_optic_lens():
    """A ground lens in its ring: glassy gradient, two reflections, a bevelled rim."""
    cv = Canvas(32)
    cv.disc(16, 16, 11.5, ('h', 'l', 'l', 'm', 'd'))
    for y in range(32):
        for x in range(32):
            d = ((x + 0.5 - 16) ** 2 + (y + 0.5 - 16) ** 2) ** 0.5
            if 8.5 <= d <= 11.5:
                cv.set(x, y, 'm' if (x + y) < 32 else 'd')
            elif d < 8.5:
                t = ((x - 8) + (y - 8)) / 16.0
                cv.set(x, y, 'h' if t < 0.2 else 'l' if t < 0.7 else 'm')
    for (x, y) in ((11, 11), (12, 11), (11, 12), (13, 10), (19, 20), (20, 20)):
        cv.set(x, y, 'h')
    cv.outline()
    return cv


def _hd_recoil_spring():
    """A coil spring seen from the side, slanting, each turn shaded front to back."""
    cv = Canvas(32)
    for i in range(9):
        x0 = 6 + i * 2
        for y in range(5, 27):
            t = (y - 5) / 21.0
            x = x0 + int(round(t * 4))
            front = (y // 2 + i) % 2 == 0
            cv.set(x + i, y, 'l' if front else 'd')
        cv.set(x0 + i, 5, 'h')
    cv.outline()
    return cv


def _hd_legendary_core():
    """A glowing core in a gold cage."""
    cv = Canvas(32)
    cv.disc(16, 16, 13, ('B', 'A', 'A', 'B'))
    cv.disc(16, 16, 10.5, ('h', 'h', 'x'))
    cv.disc(16, 16, 5.5, ('x', 'x', 'h'))
    for (x, y) in ((16, 3), (16, 28), (3, 16), (28, 16)):
        cv.rect(x - 1, y - 1, x + 1, y + 1, fill='A', hi='B', lo='B')
    for i in range(-9, 10):
        cv.set(16 + i, 16 - i, 'A' if abs(i) > 6 else cv.get(16 + i, 16 - i))
        cv.set(16 + i, 16 + i, 'A' if abs(i) > 6 else cv.get(16 + i, 16 + i))
    cv.set(12, 11, 'h'); cv.set(13, 11, 'h'); cv.set(12, 12, 'h')
    cv.outline()
    return cv


def _hd_chip(symbol):
    """A circuit board: gold pins, traces, a black die with the symbol."""
    cv = Canvas(32)
    cv.rect(4, 8, 27, 23, fill='g', hi='G', lo='o')
    for x in range(6, 27, 3):
        cv.set(x, 6, 'B'); cv.set(x, 7, 'B'); cv.set(x, 24, 'B'); cv.set(x, 25, 'B')
    for (x0, y0, x1, y1) in ((6, 11, 10, 11), (6, 20, 10, 20), (22, 11, 25, 11), (22, 20, 25, 20), (8, 11, 8, 20)):
        cv.line(x0, y0, x1, y1, 'G')
    cv.rect(10, 10, 21, 21, fill='k', hi='o', lo='o')
    if symbol == 'overclock':
        for (x, y) in [(15, 12), (16, 12), (14, 14), (15, 14), (16, 14), (17, 14), (15, 16), (16, 16), (15, 18), (16, 18), (15, 19), (16, 19)]:
            cv.set(x, y, 'R')
    else:
        for i in range(6):
            cv.set(12 + i, 18 - i, 'Y'); cv.set(13 + i, 18 - i, 'Y')
    cv.outline()
    return cv


def _hd_machine_frame():
    """A welded steel frame: corner gussets with bolts, diagonal braces."""
    cv = Canvas(32)
    for i in range(4, 28):
        for t in range(3):
            cv.set(i, 4 + t, 'l' if t == 0 else 'm'); cv.set(i, 25 + t, 'm' if t < 2 else 'd')
            cv.set(4 + t, i, 'l' if t == 0 else 'm'); cv.set(25 + t, i, 'm' if t < 2 else 'd')
    for i in range(7, 25):
        cv.set(i, i, 'd'); cv.set(i + 1, i, 'm')
        cv.set(31 - i, i, 'd'); cv.set(30 - i, i, 'm')
    for (x, y) in ((4, 4), (25, 4), (4, 25), (25, 25)):
        cv.rect(x, y, x + 2, y + 2, fill='B', hi='B', lo='d')
        cv.set(x + 1, y + 1, 'k')
    cv.outline()
    return cv


def _hd_recoil_spring():
    """A coil spring lying diagonally: the near half of each turn lit, the far half dark."""
    import math as _m
    cv = Canvas(32)
    turns, n = 6, 900
    pts = []
    for i in range(n + 1):
        t = i / n
        ang = 2 * _m.pi * turns * t
        cx, cy = 6 + 20 * t, 25 - 18 * t           # axis from bottom-left to top-right
        r = 5.0
        x = cx + r * _m.cos(ang) * 0.55
        y = cy + r * _m.sin(ang) * 0.9
        pts.append((x, y, _m.cos(ang + 0.6)))
    pts.sort(key=lambda p: p[2])                     # far side first, near side drawn over it
    for x, y, z in pts:
        cv.set(int(x), int(y), 'h' if z > 0.75 else 'l' if z > 0.1 else 'm' if z > -0.5 else 'd')
    cv.outline()
    return cv


def blood_moon():
    """The horde-night moon: a full red moon with darker maria and craters, and a soft glow around it (64x64 RGBA)."""
    import numpy as _np
    S = 64
    yy, xx = _np.mgrid[0:S, 0:S].astype(float)
    cx = cy = (S - 1) / 2
    d = _np.hypot(xx - cx, yy - cy)
    R = 22.0
    rng = _np.random.default_rng(1313)
    # maria: a few big soft dark blotches; craters: small rings
    shade = _np.zeros((S, S))
    for _ in range(7):
        mx, my = rng.uniform(cx - 14, cx + 14), rng.uniform(cy - 14, cy + 14)
        mr = rng.uniform(4, 9)
        shade += 0.28 * _np.exp(-(((xx - mx) ** 2 + (yy - my) ** 2) / (2 * mr * mr)))
    for _ in range(16):
        mx, my = rng.uniform(cx - 18, cx + 18), rng.uniform(cy - 18, cy + 18)
        cr = rng.uniform(1.2, 3.2)
        dd = _np.hypot(xx - mx, yy - my)
        shade += 0.22 * _np.exp(-((dd - cr) ** 2) / 0.6) * (dd < cr + 1.5)
        shade -= 0.12 * _np.exp(-((dd - cr - 0.8) ** 2) / 0.5)
    limb = _np.clip(1 - (d / R) ** 2, 0, 1) ** 0.25          # darker towards the edge
    base = _np.stack([_np.full((S, S), 205.0), _np.full((S, S), 38.0), _np.full((S, S), 28.0)], -1)
    hi = _np.stack([_np.full((S, S), 255.0), _np.full((S, S), 120.0), _np.full((S, S), 80.0)], -1)
    k = _np.clip(0.55 + 0.45 * limb - shade, 0, 1)[..., None]
    col = base * (1 - 0.35 * (1 - k)) * (0.55 + 0.45 * k) + hi * 0.25 * (k ** 3)
    inside = _np.clip(R + 0.5 - d, 0, 1)                      # anti-aliased edge
    glow = _np.clip(1 - (d - R) / 9.0, 0, 1) ** 2 * (d > R)
    alpha = _np.maximum(inside, glow * 0.45)
    rgb = _np.where(inside[..., None] > 0, col, _np.array([200.0, 30.0, 20.0]))
    img = _np.dstack([_np.clip(rgb, 0, 255), alpha * 255]).astype(_np.uint8)
    return Image.fromarray(img, 'RGBA')


def _hd_intel_dossier():
    """A manila folder with papers sticking out, a red CLASSIFIED stamp and a paper clip."""
    cv = Canvas(32)
    # papers behind
    cv.rect(6, 5, 27, 25, fill='h', hi='h', lo='l')
    for y in range(8, 23, 3):
        cv.line(9, y, 24, y, 'q')
    # the folder
    cv.poly([(3, 9), (12, 9), (14, 11), (29, 11), (29, 28), (3, 28)], 'm')
    cv.line(3, 9, 12, 9, 'l'); cv.line(12, 9, 14, 11, 'l'); cv.line(14, 11, 29, 11, 'l')
    cv.line(3, 27, 29, 27, 'd'); cv.line(29, 11, 29, 27, 'd')
    # stamp: a red rectangle with a bar of "text"
    cv.rect(7, 16, 25, 22, fill='m', hi='R', lo='R')
    cv.line(9, 19, 23, 19, 'R'); cv.line(9, 18, 12, 18, 'R'); cv.line(15, 18, 18, 18, 'R'); cv.line(21, 18, 23, 18, 'R')
    # paper clip
    cv.line(23, 4, 23, 13, 'k'); cv.line(25, 6, 25, 13, 'k'); cv.line(23, 4, 25, 4, 'k'); cv.line(23, 13, 25, 13, 'k')
    cv.outline()
    return cv


def _hd_evac_codes():
    """A military keycard: dark card, red stripe, gold contact chip, a code strip."""
    cv = Canvas(32)
    cv.rect(3, 8, 28, 24, fill='m', hi='l', lo='d')
    cv.rect(3, 11, 28, 13, fill='R', hi='R', lo='r')
    cv.rect(6, 15, 12, 21, fill='A', hi='B', lo='a')
    cv.line(8, 15, 8, 21, 'a'); cv.line(10, 15, 10, 21, 'a'); cv.line(6, 18, 12, 18, 'a')
    for x in range(15, 26, 2):
        cv.line(x, 17, x, 21 if x % 4 == 1 else 19, 'h')
    cv.set(26, 9, 'h'); cv.set(25, 9, 'h')
    cv.outline()
    return cv


def _hd_last_stand_medal():
    """A gold star medal hanging from a striped ribbon."""
    import math as _m
    cv = Canvas(32)
    # ribbon: red with a white centre stripe, folded into a V
    cv.poly([(10, 1), (22, 1), (22, 10), (16, 14), (10, 10)], 'r')
    cv.poly([(14, 1), (18, 1), (18, 11), (16, 12.5), (14, 11)], 'w')
    cv.line(10, 1, 22, 1, 'R')
    # ring
    cv.disc(16, 14.5, 2.2, ('B', 'A', 'a'))
    # star
    pts = []
    for i in range(10):
        a = -_m.pi / 2 + i * _m.pi / 5
        r = 11 if i % 2 == 0 else 4.6
        pts.append((16 + _m.cos(a) * r, 22 + _m.sin(a) * r))
    cv.poly(pts, lambda x, y: 'B' if (x - 16) + (y - 22) < -3 else ('A' if (x - 16) + (y - 22) < 4 else 'a'))
    cv.disc(16, 22, 3.2, ('B', 'A', 'A', 'a'))
    cv.set(15, 21, 'h'); cv.set(16, 21, 'h')
    cv.outline()
    return cv


def _hd_quest_log():
    """The Field Ops tablet: a rugged dark case, a green screen with a quest map (nodes and links), a red status light."""
    cv = Canvas(32)
    cv.rect(3, 4, 28, 27, fill='m', hi='l', lo='d')          # case
    cv.rect(5, 6, 26, 23, fill='k', hi='o', lo='o')          # screen bezel
    for y in range(7, 23):
        for x in range(6, 26):
            cv.set(x, y, 'a' if (x + y) % 2 == 0 else 'k')   # screen glow pattern
    # links and nodes of a quest map
    cv.line(9, 18, 14, 12, 'g'); cv.line(14, 12, 21, 15, 'g'); cv.line(14, 12, 18, 8, 'g')
    for (x, y, c) in ((9, 18, 'G'), (14, 12, 'G'), (21, 15, 'B'), (18, 8, 'A')):
        cv.rect(x - 1, y - 1, x + 1, y + 1, fill=c, hi=c, lo=c)
    cv.line(7, 21, 24, 21, 'A')                              # progress bar
    cv.line(7, 21, 16, 21, 'G')
    cv.set(25, 25, 'r'); cv.set(24, 25, 'h')                 # status light, button
    for x in range(7, 12):
        cv.set(x, 25, 'd')
    cv.outline()
    return cv


def aim_alert(locked=False):
    """The red warning sign with a white "!" that hangs over an armed undead while it aims (white-rimmed once locked)."""
    rows = [
        ".......oo.......",
        "......orRo......",
        "......orRo......",
        ".....orRRso.....",
        ".....orwwso.....",
        "....orRwwRso....",
        "....orRwwRso....",
        "...orRRwwRRso...",
        "...orRRwwRRso...",
        "..orRRRwwRRRso..",
        "..orRRRRRRRRso..",
        ".orRRRRwwRRRRso.",
        ".orrrrrwwrrrrso.",
        "oooooooooooooooo",
        "................",
        "................",
    ]
    cols = {'o': '#fff4c8' if locked else '#3a0505', 'r': '#c81414', 'R': '#f03a2c' if not locked else '#ff6a50',
            's': '#8e0c0c', 'w': '#ffffff'}
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in cols:
                img.putpixel((x, y + 1), hexc(cols[ch]))
    return img


# =====================================================================================================================
# 16 px finishing: Tinkers' casts, and sprites first drawn at 32 px brought down to 16 by their shade letters
# =====================================================================================================================
def cast_of(part):
    """A Tinkers' cast: a gold plate with the part's shape pressed into it. The hollow is darker than the plate, its far
    walls lit and its near walls in shadow (the other way round to a raised shape), so it reads as an impression."""
    src = part
    hole = [[src.get(x, y) not in ('.', 'o') for x in range(SIZE)] for y in range(SIZE)]
    cv = Canvas()
    corner = {(1, 1), (14, 1), (1, 14), (14, 14)}
    for y in range(1, 15):
        for x in range(1, 15):
            if (x, y) in corner:
                continue
            c = 'm'
            if x <= 2 or y <= 2:
                c = 'l'
            if x >= 13 or y >= 13:
                c = 'd'
            if (x, y) in ((2, 2), (3, 2), (2, 3)):
                c = 'h'
            cv.set(x, y, c)
    for y in range(1, 15):
        for x in range(1, 15):
            if not hole[y][x]:
                continue
            up = y > 0 and hole[y - 1][x]
            left = x > 0 and hole[y][x - 1]
            down = y < SIZE - 1 and hole[y + 1][x]
            right = x < SIZE - 1 and hole[y][x + 1]
            if not up or not left:
                c = 'k'          # the near wall, in shadow
            elif not down or not right:
                c = 'h'          # the far wall, catching the light
            else:
                c = 'd'          # the floor of the hollow
            cv.set(x, y, c)
    cv.outline()
    return cv


def down16(big):
    """A 32 px canvas at 16: each 2x2 block takes its commonest shade (an outline only where the block is all outline),
    filled where at least two of its four pixels are; then a clean one-pixel outline round the shape."""
    order = 'hlmdkaABwWXrRgGpPq'
    cv = Canvas()
    had_outline = any(c == 'o' for row in big.px for c in row)
    for y in range(SIZE):
        for x in range(SIZE):
            cells = [big.get(2 * x + dx, 2 * y + dy) for dy in (0, 1) for dx in (0, 1)]
            solid = [c for c in cells if c != '.']
            if len(solid) < 2:
                continue
            inner = [c for c in solid if c != 'o']
            if not inner:
                cv.set(x, y, 'o')
                continue
            best = max(set(inner), key=lambda c: (inner.count(c), -order.find(c) if c in order else -99))
            cv.set(x, y, best)
    if had_outline:
        for y in range(SIZE):
            for x in range(SIZE):
                if cv.get(x, y) in ('.', 'o'):
                    continue
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    if cv.get(x + dx, y + dy) == '.':
                        break
                else:
                    continue
                # an edge pixel: keep the shape's own colour, the outline goes round it
        cv.outline()
    return cv


def intel_dossier():
    return down16(_hd_intel_dossier())


def evac_codes():
    return down16(_hd_evac_codes())


def last_stand_medal():
    return down16(_hd_last_stand_medal())


def quest_log():
    return down16(_hd_quest_log())
