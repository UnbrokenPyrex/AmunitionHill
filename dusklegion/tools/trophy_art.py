"""Trophy item textures for the gates' beasts, 16x16 in Minecraft's item style, made from the Dungeon Crawl Stone Soup
item tiles (CC0: the "Dungeon Crawl 32x32 tiles" set): each 32px sprite is cropped, recoloured to its beast, brought down
to 16px by area, its colours cut to a small palette, and given a dark outline and a highlight, as vanilla items have."""
import colorsys
import os

import numpy as np
from PIL import Image

DCSS = os.environ.get('DCSS_ITEMS', '/tmp/ext/dcss/crawl-ref/source/rltiles/item')

# trophy -> (source sprite, hue shift (degrees), saturation x, value x)
TROPHIES = {
    'ectoplasm': ('potion/cyan.png', 15, 0.55, 1.15),
    'warden_lantern': ('misc/misc_lamp.png', 0, 1.0, 1.0),
    'blood_vial': ('potion/ruby.png', -8, 1.1, 0.9),
    'knight_crest': ('armour/shields/kite_shield1.png', 0, 1.0, 1.0),
    'hollow_idol': ('misc/misc_zigfig.png', 230, 0.7, 0.85),
    'marauder_coin': ('gold/02.png', 0, 1.0, 1.0),
    'orc_tusk': ('misc/runes/rune_tartarus.png', 0, 0.7, 1.1),
    'ember_heart': ('misc/runes/rune_gehenna.png', 0, 1.2, 1.45),
    'shadow_silk': ('misc/runes/rune_gloorx_vloq.png', 0, 0.8, 0.9),
    'frost_core': ('misc/runes/rune_cocytus.png', 0, 1.0, 1.0),
    'void_shard': ('gem/depths_found_whole.png', -20, 1.0, 1.0),
    'ooze_gel': ('misc/runes/rune_slime.png', 0, 1.0, 1.0),
    'drone_lens': ('misc/misc_crystal.png', 120, 1.2, 1.0),
    'strider_plating': ('gizmo/gizmo9.png', 0, 0.5, 1.2),
    'crawler_carapace': ('talisman/scarab.png', 160, 0.8, 1.0),
    'drake_scale': ('talisman/dragon.png', 0, 1.0, 1.0),
    'venom_sac': ('potion/emerald.png', 20, 1.0, 1.0),
}


def recolour(im, hue, sat, val):
    a = np.asarray(im.convert('RGBA')).astype(np.float32) / 255.0
    out = a.copy()
    if hue or sat != 1.0 or val != 1.0:
        flat = a.reshape(-1, 4)
        o = out.reshape(-1, 4)
        for i, (r, g, b, al) in enumerate(flat):
            if al <= 0:
                continue
            h, s, v = colorsys.rgb_to_hsv(r, g, b)
            h = (h + hue / 360.0) % 1.0
            s = min(1.0, s * sat)
            v = min(1.0, v * val)
            o[i, :3] = colorsys.hsv_to_rgb(h, s, v)
    return Image.fromarray((out * 255).clip(0, 255).astype(np.uint8), 'RGBA')


def to16(im):
    a = np.asarray(im)
    ys, xs = np.nonzero(a[..., 3] > 24)
    box = (xs.min(), ys.min(), xs.max() + 1, ys.max() + 1)
    im = im.crop(box)
    w, h = im.size
    s = max(w, h)
    sq = Image.new('RGBA', (s, s))
    sq.paste(im, ((s - w) // 2, (s - h) // 2))
    # down by area to 14 (room for the outline), premultiplied so the edges do not darken
    arr = np.asarray(sq).astype(np.float32)
    pre = arr.copy()
    pre[..., :3] *= pre[..., 3:4] / 255.0
    small = Image.fromarray(pre.clip(0, 255).astype(np.uint8), 'RGBA').resize((14, 14), Image.BOX)
    sa = np.asarray(small).astype(np.float32)
    alpha = sa[..., 3:4]
    rgb = np.where(alpha > 0, sa[..., :3] * 255.0 / np.maximum(alpha, 1), 0)
    mask = alpha[..., 0] > 96
    img = np.zeros((16, 16, 4), np.uint8)
    img[1:15, 1:15, :3] = rgb.clip(0, 255).astype(np.uint8)
    img[1:15, 1:15, 3] = np.where(mask, 255, 0)
    # a small palette, as an item's
    q = Image.fromarray(img, 'RGBA')
    rgbq = q.convert('RGB').quantize(colors=10, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE).convert('RGB')
    out = np.dstack([np.asarray(rgbq), img[..., 3]])
    m = out[..., 3] > 0
    # a dark outline round it, of its own darkest colour pushed darker
    cols = out[m][:, :3].astype(np.float32)
    lum = cols @ np.array([0.3, 0.59, 0.11])
    dark = cols[lum.argmin()] * 0.45
    edge = np.zeros_like(m)
    for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        edge |= np.roll(np.roll(m, dy, 0), dx, 1)
    edge &= ~m
    out[edge, :3] = dark.astype(np.uint8)
    out[edge, 3] = 255
    # light from the top left: the first pixel of each row of the shape a shade lighter
    for y in range(16):
        row = np.nonzero(m[y])[0]
        if len(row) > 2:
            x = row[0]
            out[y, x, :3] = np.minimum(255, out[y, x, :3].astype(np.int32) + 28).astype(np.uint8)
    return Image.fromarray(out, 'RGBA')


def make(name):
    src, hue, sat, val = TROPHIES[name]
    im = Image.open(os.path.join(DCSS, src)).convert('RGBA')
    return to16(recolour(im, hue, sat, val))


def write(out_dir):
    os.makedirs(out_dir, exist_ok=True)
    for name in TROPHIES:
        make(name).save(os.path.join(out_dir, name + '.png'))


if __name__ == '__main__':
    import sys
    sheet = Image.new('RGBA', (len(TROPHIES) * 100, 110), (60, 60, 70, 255))
    for i, n in enumerate(TROPHIES):
        t = make(n).resize((96, 96), Image.NEAREST)
        sheet.paste(t, (i * 100 + 2, 2), t)
    sheet.save(sys.argv[1] if len(sys.argv) > 1 else '/tmp/work/trophies.png')
