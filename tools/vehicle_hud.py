"""The gunner's sight overlay for vehicles: python3 tools/vehicle_hud.py -> textures/gui/vehicle_sight.png

A round field of view (soft-edged, dark outside), an amber ranging reticle: a centre chevron, a broken cross with
stadia ticks, and drop marks below the centre.
"""
import os

from PIL import Image, ImageDraw, ImageFilter

S = 1024          # drawn at 2x, saved at 512
OUT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'tacztycoon',
                   'textures', 'gui', 'vehicle_sight.png')


def main():
    c = S // 2
    # dark surround with a soft round window
    mask = Image.new('L', (S, S), 255)
    d = ImageDraw.Draw(mask)
    r = int(S * 0.46)
    d.ellipse((c - r, c - r, c + r, c + r), fill=0)
    mask = mask.filter(ImageFilter.GaussianBlur(S * 0.012))
    img = Image.new('RGBA', (S, S), (6, 7, 6, 0))
    img.putalpha(mask)
    # a faint inner vignette ring
    ring = Image.new('L', (S, S), 0)
    ImageDraw.Draw(ring).ellipse((c - r, c - r, c + r, c + r), outline=90, width=int(S * 0.03))
    ring = ring.filter(ImageFilter.GaussianBlur(S * 0.02))
    vign = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    vign.putalpha(ring)
    img = Image.alpha_composite(img, vign)
    # reticle
    ret = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    g = ImageDraw.Draw(ret)
    col = (232, 177, 58, 235)
    dim = (232, 177, 58, 150)
    w = 3
    gap = int(S * 0.035)
    reach = int(S * 0.36)
    g.line((c - reach, c, c - gap, c), fill=col, width=w)
    g.line((c + gap, c, c + reach, c), fill=col, width=w)
    g.line((c, c + gap, c, c + reach), fill=col, width=w)
    g.line((c, c - reach, c, c - int(S * 0.2)), fill=dim, width=w)
    # stadia ticks along the horizontal line (mils, roughly)
    for k in range(1, 8):
        x = int(gap + k * S * 0.04)
        h = 18 if k % 2 == 0 else 10
        for sx in (-1, 1):
            g.line((c + sx * x, c - h, c + sx * x, c), fill=col, width=w)
    # drop marks below centre with range numbers
    for k, rng in enumerate((4, 8, 12, 16), start=1):
        y = c + int(k * S * 0.055)
        half = int(S * (0.03 - k * 0.004))
        g.line((c - half, y, c + half, y), fill=col, width=w)
        g.text((c + half + 10, y - 10), str(rng), fill=dim)
    # centre chevron
    ch = int(S * 0.022)
    g.line((c - ch, c + ch, c, c), fill=col, width=w + 1)
    g.line((c, c, c + ch, c + ch), fill=col, width=w + 1)
    img = Image.alpha_composite(img, ret)
    img = img.resize((S // 2, S // 2), Image.LANCZOS)
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    img.save(OUT)
    print('wrote', OUT)


if __name__ == '__main__':
    main()
