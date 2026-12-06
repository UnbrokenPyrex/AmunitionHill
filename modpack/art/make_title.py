"""Draws the title screen logo ("AMMUNITION HILL" + "LAST STAND") in a blocky, Minecraft-like style.

    python3 modpack/art/make_title.py

Writes into modpack/overrides/kubejs/assets/minecraft/textures/gui/title/ (KubeJS serves that folder as a resource pack):
minecraft.png and minceraft.png (logo; the game draws its top 256x44 of 256x64) and edition.png (the line under it;
the game draws its top 128x14 of 128x16). Both are drawn at 4x for a sharp result on big screens.
"""
import os
import random

from PIL import Image, ImageDraw, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', 'overrides', 'kubejs', 'assets', 'minecraft', 'textures', 'gui', 'title')

GLYPHS = {
    'A': ['.###.', '#...#', '#...#', '#####', '#...#', '#...#', '#...#'],
    'M': ['#...#', '##.##', '#.#.#', '#.#.#', '#...#', '#...#', '#...#'],
    'U': ['#...#', '#...#', '#...#', '#...#', '#...#', '#...#', '.###.'],
    'N': ['#...#', '##..#', '#.#.#', '#.#.#', '#..##', '#...#', '#...#'],
    'I': ['###', '.#.', '.#.', '.#.', '.#.', '.#.', '###'],
    'T': ['#####', '..#..', '..#..', '..#..', '..#..', '..#..', '..#..'],
    'O': ['.###.', '#...#', '#...#', '#...#', '#...#', '#...#', '.###.'],
    'H': ['#...#', '#...#', '#...#', '#####', '#...#', '#...#', '#...#'],
    'L': ['#...', '#...', '#...', '#...', '#...', '#...', '####'],
    'S': ['.####', '#....', '#....', '.###.', '....#', '....#', '####.'],
    'D': ['####.', '#...#', '#...#', '#...#', '#...#', '#...#', '####.'],
    ' ': ['...', '...', '...', '...', '...', '...', '...'],
}


def text_cells(text):
    """Cells (x, y, letter index) of the text, and its size in cells."""
    cells, x = [], 0
    for i, ch in enumerate(text):
        g = GLYPHS[ch]
        for y, row in enumerate(g):
            for cx, c in enumerate(row):
                if c == '#':
                    cells.append((x + cx, y, i))
        x += len(g[0]) + 1
    return cells, x - 1, 7


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def draw_text(img, text, left, top, cell, palette, extrude, rnd, cell_h=None):
    """palette(i) -> (top colour, bottom colour, side colour) for letter i."""
    cells, w, h = text_cells(text)
    ch = cell_h or cell
    d = ImageDraw.Draw(img)
    filled = {(x, y) for x, y, _ in cells}
    # black outline: every cell grown by a border, including the extrusion
    border = max(2, cell // 4)
    for x, y, _ in cells:
        px, py = left + x * cell, top + y * ch
        d.rectangle([px - border, py - border, px + cell + extrude + border - 1, py + ch + extrude + border - 1], fill=(12, 12, 14, 255))
    # extrusion (the block sides), stepped down-right
    for k in range(extrude, 0, -1):
        for x, y, i in cells:
            side = palette(i)[2]
            shade = lerp(side, (0, 0, 0), 0.25 * (k / extrude))
            px, py = left + x * cell + k, top + y * ch + k
            d.rectangle([px, py, px + cell - 1, py + ch - 1], fill=shade + (255,))
    # faces: a vertical gradient over the letter height, a pixel texture, and a bevel on each block
    for x, y, i in cells:
        top_c, bottom_c, _ = palette(i)
        px, py = left + x * cell, top + y * ch
        for sy in range(ch):
            t = (y * ch + sy) / (h * ch)
            base = lerp(top_c, bottom_c, t)
            for sx in range(cell):
                n = rnd.randint(-10, 10)
                c = tuple(max(0, min(255, v + n)) for v in base)
                img.putpixel((px + sx, py + sy), c + (255,))
        bevel = max(1, cell // 6)
        hi = lerp(top_c, (255, 255, 255), 0.45)
        lo = lerp(bottom_c, (0, 0, 0), 0.35)
        if (x, y - 1) not in filled:
            d.rectangle([px, py, px + cell - 1, py + bevel - 1], fill=hi + (255,))
        if (x - 1, y) not in filled:
            d.rectangle([px, py, px + bevel - 1, py + ch - 1], fill=hi + (255,))
        if (x, y + 1) not in filled:
            d.rectangle([px, py + ch - bevel, px + cell - 1, py + ch - 1], fill=lo + (255,))
        if (x + 1, y) not in filled:
            d.rectangle([px + cell - bevel, py, px + cell - 1, py + ch - 1], fill=lo + (255,))
    return w * cell, h * ch


def logo():
    rnd = random.Random(7)
    img = Image.new('RGBA', (1024, 256), (0, 0, 0, 0))
    text = 'AMMUNITION HILL'
    _, w, h = text_cells(text)
    cell, cell_h = 12, 17          # tall blocks: the letters fill the logo's height like the original's
    extrude = 9
    left = (1024 - w * cell - extrude) // 2
    top = 12
    steel = ((214, 219, 224), (104, 111, 120), (52, 56, 62))
    brass = ((246, 206, 108), (176, 112, 30), (84, 52, 14))
    split = text.index(' ')
    draw_text(img, text, left, top, cell, lambda i: brass if i > split else steel, extrude, rnd, cell_h)
    # a soft dark glow so the logo reads over a bright sky
    glow = Image.new('RGBA', img.size, (0, 0, 0, 0))
    alpha = img.split()[3].filter(ImageFilter.MaxFilter(9)).filter(ImageFilter.GaussianBlur(8))
    glow.putalpha(alpha.point(lambda a: int(a * 0.55)))
    out = Image.alpha_composite(glow, img)
    out = out.crop((0, 0, 1024, 256))
    # keep everything inside the part the game draws (top 176 of 256 rows)
    out.paste((0, 0, 0, 0), (0, 176, 1024, 256))
    return out


def edition():
    rnd = random.Random(11)
    img = Image.new('RGBA', (512, 64), (0, 0, 0, 0))
    text = 'LAST STAND'
    _, w, h = text_cells(text)
    cell = 6
    extrude = 3
    tw = w * cell + extrude
    left = (512 - tw) // 2
    top = (56 - h * cell - extrude) // 2
    red = ((255, 92, 64), (168, 20, 16), (70, 6, 6))
    # hazard stripes either side
    d = ImageDraw.Draw(img)
    bar_h = 22
    by = top + (h * cell - bar_h) // 2
    for x0, x1 in ((left - 112, left - 16), (left + tw + 16, left + tw + 112)):
        d.rectangle([x0 - 3, by - 3, x1 + 3, by + bar_h + 2], fill=(12, 12, 14, 255))
        stripes = Image.new('RGBA', (x1 - x0, bar_h), (240, 190, 40, 255))
        sd = ImageDraw.Draw(stripes)
        for sx in range(-bar_h, x1 - x0 + bar_h, 16):
            sd.polygon([(sx, bar_h), (sx + 8, bar_h), (sx + 8 + bar_h, 0), (sx + bar_h, 0)], fill=(24, 24, 26, 255))
        img.paste(stripes, (x0, by))
    draw_text(img, text, left, top, cell, lambda i: red, extrude, rnd)
    img.paste((0, 0, 0, 0), (0, 56, 512, 64))
    return img


def main():
    os.makedirs(OUT, exist_ok=True)
    l = logo()
    l.save(os.path.join(OUT, 'minecraft.png'), optimize=True)
    l.save(os.path.join(OUT, 'minceraft.png'), optimize=True)
    edition().save(os.path.join(OUT, 'edition.png'), optimize=True)
    print('title art written to', os.path.normpath(OUT))


if __name__ == '__main__':
    main()
