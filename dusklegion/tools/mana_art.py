"""Art for the mana crystals and stones, 16x16 in Minecraft's style.

The ranked mana stones, the runes and the elixir come from the Dungeon Crawl Stone Soup item tiles (CC0, as in
trophy_art.py): the gems lose their drop shadow, are recoloured to their rank and brought down to 16 px. The crystal
itself, its cluster, its block and the three crystal blades are drawn here, pixel by pixel, in one crystal palette."""
import colorsys
import os

import numpy as np
from PIL import Image

import trophy_art as T

# rank -> (gem sprite, hue (degrees, absolute; None keeps its own), saturation x, value x)
STONES = {
    'pale_core': ('gem/dungeon_found_whole.png', 205, 0.35, 1.08),       # E: pale, faintly blue
    'amber_core': ('gem/lair_found_whole.png', None, 1.0, 1.05),         # D: amber
    'crimson_core': ('gem/tomb_found_whole.png', None, 1.05, 1.0),       # C: crimson
    'violet_core': ('gem/depths_found_whole.png', None, 1.0, 1.05),      # B: violet
    'black_core': ('gem/depths_found_whole.png', 268, 0.7, 0.48),        # A: near-black, violet glints
    'sovereign_core': ('gem/orc_found_whole.png', 46, 1.0, 1.15),        # S: gold
}
OTHER = {
    'rune_of_insight': ('misc/runes/rune_demonic_3.png', 192, 1.1, 1.1),
    'rune_of_ascension': ('misc/runes/rune_tomb.png', None, 1.0, 1.05),
    'mana_elixir': ('potion/cyan.png', 192, 1.15, 1.1),
}

# the crystal: deep blue to white-cyan
CRYSTAL = {'o': (10, 34, 64), 'k': (22, 70, 120), 'd': (34, 112, 178), 'm': (64, 168, 226), 'l': (130, 220, 250),
           'h': (214, 248, 255), 'w': (255, 255, 255)}


def _rgba(c, a=255):
    return c + (a,)


def unshadow(im):
    """A DCSS gem with its drop shadow (the flat smudge under it) and its loose sparkles taken away: only the largest
    connected piece of the picture is kept."""
    a = np.asarray(im.convert('RGBA')).copy()
    h, w = a.shape[:2]
    seen = np.zeros((h, w), bool)
    best = []
    for sy in range(h):
        for sx in range(w):
            if seen[sy, sx] or a[sy, sx, 3] == 0:
                continue
            part, stack = [], [(sy, sx)]
            seen[sy, sx] = True
            while stack:
                y, x = stack.pop()
                part.append((y, x))
                for dy in (-1, 0, 1):
                    for dx in (-1, 0, 1):
                        ny, nx = y + dy, x + dx
                        if 0 <= ny < h and 0 <= nx < w and not seen[ny, nx] and a[ny, nx, 3] > 0:
                            seen[ny, nx] = True
                            stack.append((ny, nx))
            if len(part) > len(best):
                best = part
    keep = np.zeros((h, w), bool)
    for y, x in best:
        keep[y, x] = True
    a[~keep, 3] = 0
    return Image.fromarray(a, 'RGBA')


def recolour(im, hue, sat, val):
    a = np.asarray(im.convert('RGBA')).astype(np.float32) / 255.0
    out = a.copy()
    for y in range(a.shape[0]):
        for x in range(a.shape[1]):
            r, g, b, al = a[y, x]
            if al <= 0:
                continue
            hh, ss, vv = colorsys.rgb_to_hsv(r, g, b)
            if hue is not None:
                hh = hue / 360.0
            out[y, x, :3] = colorsys.hsv_to_rgb(hh, min(1.0, ss * sat), min(1.0, vv * val))
    return Image.fromarray((out * 255).clip(0, 255).astype(np.uint8), 'RGBA')


def sprite(spec):
    src, hue, sat, val = spec
    im = Image.open(os.path.join(T.DCSS, src)).convert('RGBA')
    im = unshadow(im)
    return T.to16(recolour(im, hue, sat, val))


def draw(rows, pal=CRYSTAL):
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != '.':
                img.putpixel((x, y), _rgba(pal[ch]))
    return img


# three shards of crystal, the tallest in the middle, lit from the top left
CRYSTAL_ITEM = [
    '................',
    '.......o........',
    '......ohw.......',
    '......ohlo......',
    '.....ohlmo......',
    '..o..ohlmdo.....',
    '.ohwoohlmdo.o...',
    '.ohlmohlmdooho..',
    '.ohlmohlmdohlmo.',
    '.ohlmdhlmdohlmo.',
    '..olmdolmdolmdo.',
    '..olmdolmddlmdo.',
    '..okmdokmdkkmdo.',
    '...okdokkdokddo.',
    '....ooooooooo...',
    '................',
]

# a cluster as it grows out of rock (drawn on a cross, like the vanilla clusters): spikes of several heights
CLUSTER = [
    '................',
    '........o.......',
    '.......ohw......',
    '.......ohlo.....',
    '...o...ohlmo....',
    '..ohw..ohlmo..o.',
    '..ohlo.ohlmdooho',
    '..ohlmoohlmdohlo',
    '.o.ohlmohlmdohmo',
    'ohwohlmdhlmdohmo',
    'ohlmohlmdlmdolmo',
    'ohlmdolmdlmddlmo',
    '.olmdolmdkmdkkmo',
    '.okmdokmdkkdokdo',
    '..okdokkdokddokd',
    '...ooooooooooooo',
]

BLOCK = [
    'kdmmlhhlmdkkdmlh',
    'dmlhwhlmdkokdmlh',
    'mlhhhlmdkoodmlhl',
    'lhhlmmdkoodmlhlm',
    'hhlmdddkodmlhlmd',
    'hlmdkkkodmlhlmdk',
    'lmdkoookdmlhlmdk',
    'mdkoddkdmlhlmdko',
    'dkodmlmmlhhlmdko',
    'kodmlhhhhwhlmdko',
    'odmlhwhhhlmmdkok',
    'dmlhhhlmmmdddkod',
    'mlhlmmmdddkkkodm',
    'lhlmdddkkkoooodm',
    'hlmdkkkooooddmml',
    'lmdkoooddmmmllhh',
]


def blade(kind):
    """A sword on the diagonal (tip top right, as Minecraft's): a crystal blade, a guard and a grip by its grade."""
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    grip = {'crystal_dagger': ((70, 46, 30), (110, 74, 44)), 'hunters_blade': ((40, 34, 52), (78, 66, 96)),
            'sovereign_blade': ((60, 30, 10), (150, 96, 30))}[kind]
    guard = {'crystal_dagger': ((120, 126, 136), (190, 196, 206)), 'hunters_blade': ((90, 70, 160), (176, 140, 255)),
             'sovereign_blade': ((150, 104, 20), (255, 216, 90))}[kind]
    length = {'crystal_dagger': 6, 'hunters_blade': 9, 'sovereign_blade': 10}[kind]
    pal = CRYSTAL if kind != 'sovereign_blade' else {**CRYSTAL, 'm': (110, 200, 255), 'l': (190, 240, 255), 'h': (255, 250, 210)}
    # blade: from (5,10) up to the tip, two pixels wide with a bright edge
    sx, sy = 5, 10
    for i in range(length):
        x, y = sx + i, sy - i
        img.putpixel((x, y), _rgba(pal['l'] if i < length - 1 else pal['h']))
        img.putpixel((x + 1, y), _rgba(pal['m']))
        img.putpixel((x, y - 1), _rgba(pal['h']))
        if kind != 'crystal_dagger' and i < length - 1:
            img.putpixel((x + 1, y + 1), _rgba(pal['d']))
    tx, ty = sx + length, sy - length
    img.putpixel((tx, ty), _rgba(pal['w']))
    # guard across the blade's foot
    for d in range(-2, 3):
        c = guard[1] if d <= 0 else guard[0]
        img.putpixel((4 + d, 11 + d), _rgba(c))
    if kind == 'sovereign_blade':
        img.putpixel((2, 9), _rgba(guard[1]))
        img.putpixel((6, 13), _rgba(guard[0]))
        img.putpixel((4, 11), _rgba((255, 255, 255)))   # the stone set in the guard
    else:
        img.putpixel((4, 11), _rgba(pal['m']))
    # grip and pommel
    for i in range(3):
        img.putpixel((3 - i, 12 + i), _rgba(grip[1] if i % 2 == 0 else grip[0]))
    img.putpixel((0, 15), _rgba(guard[1]))
    # outline round it all
    a = np.asarray(img).copy()
    m = np.pad(a[..., 3] > 0, 1)
    edge = (m[:-2, 1:-1] | m[2:, 1:-1] | m[1:-1, :-2] | m[1:-1, 2:]) & ~m[1:-1, 1:-1]
    a[edge] = (12, 18, 30, 255)
    return Image.fromarray(a, 'RGBA')


def all_art():
    out = {}
    for k, spec in STONES.items():
        out[('item', k)] = sprite(spec)
    for k, spec in OTHER.items():
        out[('item', k)] = sprite(spec)
    out[('item', 'mana_crystal')] = draw(CRYSTAL_ITEM)
    out[('block', 'mana_crystal_cluster')] = draw(CLUSTER)
    out[('block', 'mana_crystal_block')] = draw(BLOCK)
    for k in ('crystal_dagger', 'hunters_blade', 'sovereign_blade'):
        out[('item', k)] = blade(k)
    return out


def write(assets):
    for (kind, name), img in all_art().items():
        path = os.path.join(assets, 'textures', kind, name + '.png')
        os.makedirs(os.path.dirname(path), exist_ok=True)
        img.save(path)


if __name__ == '__main__':
    import sys
    art = all_art()
    sheet = Image.new('RGBA', (len(art) * 72, 76), (139, 139, 139, 255))
    for i, img in enumerate(art.values()):
        t = img.resize((64, 64), Image.NEAREST)
        sheet.paste((198, 198, 198, 255), (i * 72 + 2, 4, i * 72 + 70, 72))
        sheet.paste(t, (i * 72 + 4, 6), t)
    sheet.save(sys.argv[1] if len(sys.argv) > 1 else '/tmp/work/mana_art.png')
