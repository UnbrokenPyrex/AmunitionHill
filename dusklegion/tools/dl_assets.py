"""Generates every Dusk Legion asset: GUI art, icons, particles, item textures, the logo, sounds and the JSON files.

Run from anywhere: python3 dusklegion/tools/dl_assets.py
The look: ash-black and charcoal, bronze edges, ember orange for experience and fire, dusk violet for Umbra.
"""
import json
import math
import os
import sys

import cairocffi as cairo
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
RES = os.path.join(ROOT, 'src/main/resources')
ASSETS = os.path.join(RES, 'assets/dusklegion')
DATA = os.path.join(RES, 'data')
sys.path.insert(0, os.path.join(os.path.dirname(ROOT), 'tools'))

EMBER = (233, 135, 58)
EMBER_HOT = (255, 196, 107)
BRONZE = (176, 138, 90)
BRONZE_DARK = (94, 74, 53)
ASH = (24, 21, 27)
DUSK = (140, 123, 232)


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        json.dump(obj, f, indent=2)
        f.write('\n')


def save(img, rel):
    path = os.path.join(ASSETS, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


# ------------------------------------------------------------------------------------------------ cairo helpers

def canvas(w, h):
    surf = cairo.ImageSurface(cairo.FORMAT_ARGB32, w, h)
    return surf, cairo.Context(surf)


def to_pil(surf):
    w, h = surf.get_width(), surf.get_height()
    buf = np.frombuffer(surf.get_data(), np.uint8).reshape(h, surf.get_stride() // 4, 4)[:, :w, :]
    # cairo: premultiplied BGRA
    b, g, r, a = [buf[:, :, i].astype(np.float32) for i in range(4)]
    with np.errstate(divide='ignore', invalid='ignore'):
        k = np.where(a > 0, 255.0 / a, 0)
    rgba = np.stack([np.clip(r * k, 0, 255), np.clip(g * k, 0, 255), np.clip(b * k, 0, 255), a], -1).astype(np.uint8)
    return Image.fromarray(rgba, 'RGBA')


def rgb(ctx, c, a=1.0):
    ctx.set_source_rgba(c[0] / 255, c[1] / 255, c[2] / 255, a)


def lin(ctx, x0, y0, x1, y1, stops):
    g = cairo.LinearGradient(x0, y0, x1, y1)
    for off, c, a in stops:
        g.add_color_stop_rgba(off, c[0] / 255, c[1] / 255, c[2] / 255, a)
    ctx.set_source(g)


def rad(ctx, cx, cy, r0, r1, stops):
    g = cairo.RadialGradient(cx, cy, r0, cx, cy, r1)
    for off, c, a in stops:
        g.add_color_stop_rgba(off, c[0] / 255, c[1] / 255, c[2] / 255, a)
    ctx.set_source(g)


def down(img, size):
    return img.resize((size, size), Image.LANCZOS)


def outline(img, color=(10, 8, 12, 255), alpha_cut=40):
    """A 1px dark outline round an icon's silhouette, Minecraft style."""
    a = np.array(img)
    mask = a[:, :, 3] > alpha_cut
    out = np.zeros_like(mask)
    for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1)):
        out |= np.roll(np.roll(mask, dy, 0), dx, 1)
    ring = out & ~mask
    a[ring] = color
    return Image.fromarray(a, 'RGBA')


# ------------------------------------------------------------------------------------------------ GUI

def panel():
    """64x64 9-slice: charcoal with a faint grain and vignette, a bronze bevel, ember studs in the corners."""
    s = 64
    rng = np.random.default_rng(7)
    base = np.zeros((s, s, 4), np.float32)
    yy, xx = np.mgrid[0:s, 0:s]
    grain = rng.normal(0, 1, (s, s))
    shade = 1.0 - 0.10 * (yy / s)
    for i, c in enumerate((22, 19, 25)):
        base[:, :, i] = c * shade + grain * 1.6
    base[:, :, 3] = 246
    img = Image.fromarray(np.clip(base, 0, 255).astype(np.uint8), 'RGBA')
    d = ImageDraw.Draw(img)
    # outer dark line, bronze bevel (light top-left, dark bottom-right), inner dark line
    d.rectangle([0, 0, s - 1, s - 1], outline=(8, 6, 9, 255))
    d.line([(1, 1), (s - 2, 1)], fill=(190, 152, 100, 255))
    d.line([(1, 1), (1, s - 2)], fill=(176, 138, 90, 255))
    d.line([(1, s - 2), (s - 2, s - 2)], fill=(80, 62, 44, 255))
    d.line([(s - 2, 1), (s - 2, s - 2)], fill=(94, 74, 53, 255))
    d.line([(2, 2), (s - 3, 2)], fill=(120, 94, 64, 255))
    d.line([(2, 2), (2, s - 3)], fill=(110, 86, 60, 255))
    d.rectangle([3, 3, s - 4, s - 4], outline=(10, 8, 12, 255))
    d.line([(4, 4), (s - 5, 4)], fill=(48, 40, 46, 255))
    # corner studs: a bronze diamond with an ember heart
    for cx, cy in ((7, 7), (s - 8, 7), (7, s - 8), (s - 8, s - 8)):
        d.polygon([(cx, cy - 3), (cx + 3, cy), (cx, cy + 3), (cx - 3, cy)], fill=(176, 138, 90, 255), outline=(60, 46, 32, 255))
        d.point((cx, cy), fill=(255, 196, 107, 255))
        d.point((cx - 1, cy), fill=(233, 135, 58, 255))
    save(img, 'textures/gui/panel.png')


def stat_icons():
    """32x32 icons, drawn at 8x and brought down: Might, Vigor, Swiftness, Focus, Dominion."""
    icons = []
    S = 256

    # Might: a broad blade, point up, ember edge
    surf, c = canvas(S, S)
    c.translate(128, 128)
    c.rotate(math.radians(-35))
    lin(c, -24, 0, 24, 0, [(0, (110, 100, 104), 1), (0.5, (225, 218, 210), 1), (1, (120, 108, 112), 1)])
    c.move_to(0, -104); c.line_to(22, -70); c.line_to(18, 40); c.line_to(-18, 40); c.line_to(-22, -70); c.close_path(); c.fill()
    rgb(c, EMBER_HOT, 0.9); c.set_line_width(5); c.move_to(0, -100); c.line_to(0, 34); c.stroke()
    rgb(c, BRONZE); c.rectangle(-46, 40, 92, 16); c.fill()
    rgb(c, (60, 40, 30)); c.rectangle(-10, 56, 20, 40); c.fill()
    rgb(c, BRONZE); c.arc(0, 104, 13, 0, 2 * math.pi); c.fill()
    icons.append(surf)

    # Vigor: a heart with an ember flame inside
    surf, c = canvas(S, S)
    c.translate(128, 136)
    def heart(scale):
        c.move_to(0, 70 * scale)
        c.curve_to(-120 * scale, -10 * scale, -70 * scale, -110 * scale, 0, -50 * scale)
        c.curve_to(70 * scale, -110 * scale, 120 * scale, -10 * scale, 0, 70 * scale)
        c.close_path()
    heart(1.0); rad(c, -20, -40, 10, 130, [(0, (240, 90, 90), 1), (1, (120, 20, 30), 1)]); c.fill()
    heart(1.0); rgb(c, (40, 8, 12)); c.set_line_width(8); c.stroke()
    c.move_to(0, 40); c.curve_to(-38, 10, -10, -20, 4, -50); c.curve_to(10, -20, 38, 0, 0, 40); c.close_path()
    rad(c, 0, 10, 2, 50, [(0, (255, 240, 190), 1), (1, EMBER, 1)]); c.fill()
    icons.append(surf)

    # Swiftness: three chevrons streaking forward
    surf, c = canvas(S, S)
    for i, a in enumerate((0.45, 0.7, 1.0)):
        x = 40 + i * 52
        c.move_to(x, 50); c.line_to(x + 60, 128); c.line_to(x, 206); c.line_to(x + 26, 206); c.line_to(x + 86, 128); c.line_to(x + 26, 50)
        c.close_path()
        lin(c, x, 0, x + 86, 0, [(0, (60, 140, 110), a), (1, (170, 240, 205), a)]); c.fill_preserve()
        rgb(c, (12, 30, 24), a); c.set_line_width(5); c.stroke()
    icons.append(surf)

    # Focus: an eye of dusk light inside a ring
    surf, c = canvas(S, S)
    c.translate(128, 128)
    c.arc(0, 0, 100, 0, 2 * math.pi); rgb(c, (30, 24, 50)); c.fill()
    c.arc(0, 0, 100, 0, 2 * math.pi); rgb(c, DUSK); c.set_line_width(10); c.stroke()
    c.move_to(-80, 0); c.curve_to(-40, -56, 40, -56, 80, 0); c.curve_to(40, 56, -40, 56, -80, 0); c.close_path()
    rgb(c, (220, 214, 250)); c.fill()
    c.arc(0, 0, 32, 0, 2 * math.pi); rad(c, 0, 0, 4, 32, [(0, (255, 255, 255), 1), (0.35, DUSK, 1), (1, (60, 40, 140), 1)]); c.fill()
    c.arc(0, 0, 12, 0, 2 * math.pi); rgb(c, (14, 10, 26)); c.fill()
    icons.append(surf)

    # Dominion: a legion standard (a spear with a swallow-tailed pennant) over three ember sparks
    surf, c = canvas(S, S)
    rgb(c, (70, 54, 40)); c.set_line_width(14); c.move_to(80, 236); c.line_to(80, 40); c.stroke()
    rgb(c, BRONZE); c.move_to(80, 10); c.line_to(96, 44); c.line_to(64, 44); c.close_path(); c.fill()
    c.move_to(88, 50); c.line_to(220, 62); c.line_to(186, 100); c.line_to(220, 138); c.line_to(88, 140); c.close_path()
    lin(c, 88, 0, 220, 0, [(0, (190, 70, 30), 1), (1, (240, 150, 70), 1)]); c.fill_preserve()
    rgb(c, (50, 20, 10)); c.set_line_width(6); c.stroke()
    rgb(c, (255, 220, 150)); c.arc(130, 95, 12, 0, 2 * math.pi); c.fill()
    for x, y, r in ((150, 190, 12), (190, 210, 9), (120, 222, 7)):
        c.arc(x, y, r, 0, 2 * math.pi); rgb(c, EMBER_HOT); c.fill()
    icons.append(surf)

    return [outline(down(to_pil(s), 32)) for s in icons]


def emblem(glow=False):
    """The level emblem, 64x64: a bronze-rimmed hexagon round a coal-dark, ember-lit heart. glow: the warm overlay."""
    S = 512
    surf, c = canvas(S, S)
    c.translate(256, 256)

    def hexagon(r):
        for i in range(6):
            a = math.radians(60 * i - 90)
            (c.move_to if i == 0 else c.line_to)(math.cos(a) * r, math.sin(a) * r)
        c.close_path()

    if glow:
        hexagon(236); rad(c, 0, 0, 40, 250, [(0, EMBER_HOT, 0.0), (0.7, EMBER, 0.5), (1, EMBER, 0.0)]); c.fill()
        hexagon(170); rad(c, 0, 0, 0, 170, [(0, EMBER_HOT, 0.55), (1, EMBER, 0.0)]); c.fill()
    else:
        # dark backing, the bronze rim with a bevel, an inner ash plate lit from below by ember
        hexagon(236); rgb(c, (8, 6, 9)); c.fill()
        hexagon(222); lin(c, 0, -222, 0, 222, [(0, (222, 186, 130), 1), (0.5, BRONZE, 1), (1, (70, 52, 36), 1)]); c.fill()
        hexagon(190); rgb(c, (12, 9, 13)); c.fill()
        hexagon(178); rad(c, 0, 90, 10, 240, [(0, (120, 48, 20), 1), (0.45, (46, 24, 22), 1), (1, (20, 16, 22), 1)]); c.fill()
        # six small studs on the rim
        for i in range(6):
            a = math.radians(60 * i - 90)
            c.arc(math.cos(a) * 206, math.sin(a) * 206, 10, 0, 2 * math.pi); rgb(c, (255, 214, 150)); c.fill()
        # a faint ring of cinders round the number
        for i in range(24):
            a = i * math.pi / 12
            r = 150 + (i % 2) * 6
            c.arc(math.cos(a) * r, math.sin(a) * r, 4, 0, 2 * math.pi); rgb(c, EMBER, 0.55); c.fill()
    img = down(to_pil(surf), 64)
    return img


def atlas():
    img = Image.new('RGBA', (256, 256), (0, 0, 0, 0))
    for i, icon in enumerate(stat_icons()):
        img.alpha_composite(icon, ((i % 8) * 32, (i // 8) * 32))
    img.alpha_composite(emblem(False), (0, 64))
    img.alpha_composite(emblem(True), (64, 64))
    save(img, 'textures/gui/atlas.png')
    return img


# ------------------------------------------------------------------------------------------------ particles, items, logo

def particles():
    s = 8
    yy, xx = np.mgrid[0:s, 0:s]
    d = np.hypot(xx - 3.5, yy - 3.5) / 3.6
    a = np.clip(1.0 - d, 0, 1) ** 1.4
    arr = np.zeros((s, s, 4), np.uint8)
    arr[:, :, 0:3] = 255
    arr[:, :, 3] = (a * 255).astype(np.uint8)
    save(Image.fromarray(arr, 'RGBA'), 'textures/particle/ember.png')
    write_json(os.path.join(ASSETS, 'particles/ember.json'), {'textures': ['dusklegion:ember']})
    write_json(os.path.join(ASSETS, 'particles/ash.json'), {'textures': [f'minecraft:generic_{i}' for i in range(7, -1, -1)]})


def umbra_draught():
    S = 256
    surf, c = canvas(S, S)
    # a round-bellied flask, dark glass, violet-black draught with an ember glint, a cork bound in bronze wire
    c.arc(128, 160, 78, 0, 2 * math.pi); rgb(c, (20, 16, 28)); c.fill()
    c.save(); c.arc(128, 160, 70, 0, 2 * math.pi); c.clip()
    rad(c, 110, 170, 10, 90, [(0, (120, 80, 210), 1), (0.6, (52, 30, 96), 1), (1, (20, 12, 36), 1)])
    c.rectangle(40, 120, 180, 140); c.fill()
    lin(c, 0, 110, 0, 124, [(0, (200, 180, 255), 0.8), (1, (200, 180, 255), 0)]); c.rectangle(40, 112, 180, 12); c.fill()
    c.restore()
    c.arc(100, 138, 18, 0, 2 * math.pi); rgb(c, (255, 255, 255), 0.35); c.fill()
    c.arc(150, 186, 8, 0, 2 * math.pi); rgb(c, EMBER_HOT, 0.9); c.fill()
    rgb(c, (24, 20, 30)); c.rectangle(104, 40, 48, 52); c.fill()
    lin(c, 104, 0, 152, 0, [(0, (60, 54, 70), 1), (0.5, (110, 100, 130), 1), (1, (50, 44, 60), 1)]); c.rectangle(110, 44, 36, 46); c.fill()
    rgb(c, (120, 84, 50)); c.rectangle(100, 20, 56, 26); c.fill()
    rgb(c, BRONZE); c.set_line_width(6); c.move_to(100, 52); c.line_to(156, 52); c.stroke()
    save(outline(down(to_pil(surf), 32)), 'textures/item/umbra_draught.png')


def tome():
    S = 256
    surf, c = canvas(S, S)
    # pages, then a dark leather cover with bronze corners and an ember sigil broken by a line
    rgb(c, (220, 206, 180)); c.rectangle(52, 36, 160, 190); c.fill()
    rgb(c, (150, 130, 110)); c.set_line_width(3)
    for y in range(48, 220, 12):
        c.move_to(196, y); c.line_to(210, y); c.stroke()
    lin(c, 40, 0, 200, 0, [(0, (30, 20, 26), 1), (1, (64, 40, 46), 1)]); c.rectangle(40, 28, 156, 200); c.fill()
    rgb(c, (16, 10, 14)); c.rectangle(40, 28, 18, 200); c.fill()
    for x, y in ((182, 28), (182, 214), (58, 28), (58, 214)):
        rgb(c, BRONZE); c.rectangle(x, y, 14, 14); c.fill()
    c.arc(124, 128, 44, 0, 2 * math.pi); rgb(c, EMBER); c.set_line_width(8); c.stroke()
    c.arc(124, 128, 20, 0, 2 * math.pi); rgb(c, EMBER_HOT); c.fill()
    rgb(c, (20, 12, 16)); c.set_line_width(10); c.move_to(80, 170); c.line_to(168, 86); c.stroke()
    rgb(c, BRONZE); c.rectangle(186, 110, 26, 36); c.fill()
    save(outline(down(to_pil(surf), 32)), 'textures/item/tome_of_unmaking.png')


def logo():
    """The mods-list logo: the emblem beside the name in a bronze-edged ember serif."""
    W, H = 512, 160
    img = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    em = emblem(False).resize((128, 128), Image.LANCZOS)
    glow = emblem(True).resize((128, 128), Image.LANCZOS)
    img.alpha_composite(glow, (12, 16))
    img.alpha_composite(em, (12, 16))
    font = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf', 58)
    small = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf', 20)
    text = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(text)
    d.text((158, 34), 'DUSK', font=font, fill=(255, 196, 107, 255))
    d.text((158, 88), 'LEGION', font=font, fill=(233, 135, 58, 255))
    shadow = text.copy().filter(ImageFilter.GaussianBlur(4))
    sa = np.array(shadow)
    sa[:, :, 0:3] = (20, 8, 4)
    img.alpha_composite(Image.fromarray(sa, 'RGBA'), (3, 4))
    img.alpha_composite(text)
    img.save(os.path.join(RES, 'dusklegion_logo.png'))


# ------------------------------------------------------------------------------------------------ sounds

def sounds():
    import sounds as S
    from sounds import SR, env, decay, noise, bp, lp, hp, osc, place, finish
    out_dir = os.path.join(ASSETS, 'sounds')
    os.makedirs(out_dir, exist_ok=True)

    def write(name, x):
        import subprocess
        import tempfile
        x = np.asarray(x, np.float32)
        with tempfile.NamedTemporaryFile(suffix='.wav', delete=False) as f:
            wav = f.name
        import wave
        with wave.open(wav, 'wb') as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(SR)
            w.writeframes((np.clip(x, -1, 1) * 32767).astype('<i2').tobytes())
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', wav, '-c:a', 'libvorbis', '-q:a', '5',
                        os.path.join(out_dir, name + '.ogg')], check=True)
        os.remove(wav)

    def sweep(f0, f1, dur, kind='sine'):
        n = int(SR * dur)
        f = np.geomspace(f0, f1, n)
        ph = 2 * np.pi * np.cumsum(f) / SR
        return np.sin(ph) if kind == 'sine' else np.sign(np.sin(ph)) * 0.6 + np.sin(ph * 2) * 0.3

    # bind_channel: a low drone that climbs and thickens, breath of ash over it (2.4 s)
    d = 2.4; n = int(SR * d); t = np.arange(n) / SR
    drone = sweep(55, 110, d) * 0.5 + sweep(82.5, 165, d) * 0.3 + sweep(110, 220, d) * 0.2
    breath = bp(noise(n, 11), 300, 1800) * (0.2 + 0.6 * t / d)
    x = (drone * (0.4 + 0.6 * t / d) + breath * 0.5) * env(n, 0.3, 0.3)
    write('bind_channel', finish(np.tanh(x * 1.4), 0.75))

    # bind_success: a deep boom, a rising rush, and a shimmer of embers (2.0 s)
    d = 2.0; n = int(SR * d); x = np.zeros(n)
    k = int(SR * 1.2); tt = np.arange(k) / SR
    boom = np.sin(2 * np.pi * np.cumsum(48 + 60 * np.exp(-tt * 9)) / SR) * decay(k, 0.45)
    place(x, boom * 1.0, 0.0)
    k = int(SR * 0.9)
    rush = hp(noise(k, 21), 600) * np.linspace(0, 1, k) ** 2 * decay(k, 0.6)[::-1]
    place(x, rush * 0.35, 0.0)
    rng = np.random.default_rng(3)
    for i in range(26):
        at = 0.25 + rng.random() * 1.3
        k = int(SR * 0.06)
        f = 2400 + rng.random() * 3200
        place(x, osc(f, 0.06) * decay(k, 0.012) * (0.12 + rng.random() * 0.1), at)
    for f, a in ((220, 0.25), (329.6, 0.2), (440, 0.14)):
        k = int(SR * 1.6)
        place(x, osc(f, 1.6) * env(k, 0.08, 1.2) * a, 0.08)
    write('bind_success', finish(np.tanh(x * 1.3), 0.9))

    # bind_fail: ash scattering, a dull crack, a falling sigh (1.3 s)
    d = 1.3; n = int(SR * d); x = np.zeros(n)
    k = int(SR * 0.08); place(x, bp(noise(k, 31), 800, 4000) * decay(k, 0.02) * 0.9, 0.0)
    k = int(SR * 1.2); place(x, bp(noise(k, 32), 200, 1500) * decay(k, 0.35) * 0.6, 0.02)
    place(x, sweep(260, 90, 1.0) * env(int(SR * 1.0), 0.02, 0.6) * 0.25, 0.05)
    write('bind_fail', finish(np.tanh(x * 1.2), 0.8))

    # level_up: a swell under a rising ember chord (2.2 s)
    d = 2.2; n = int(SR * d); x = np.zeros(n)
    for i, f in enumerate((196.0, 246.9, 293.7, 392.0, 493.9)):
        k = int(SR * (1.9 - i * 0.12))
        tone = osc(f, k / SR) * 0.6 + osc(f * 2, k / SR) * 0.2 + osc(f * 3.01, k / SR) * 0.08
        place(x, tone * env(k, 0.01, 1.2) * decay(k, 0.9) * 0.3, i * 0.09)
    k = int(SR * 1.8); place(x, sweep(65, 98, 1.8) * env(k, 0.4, 0.8) * 0.35, 0.0)
    k = int(SR * 1.5); place(x, hp(noise(k, 41), 3000) * env(k, 0.3, 1.0) * 0.06, 0.2)
    write('level_up', finish(x, 0.85))

    # summon: a whoosh up out of the ground with a crackle (1.1 s); dismiss: the reverse, falling away
    d = 1.1; n = int(SR * d); t = np.arange(n) / SR
    wh = bp(noise(n, 51), 200, 2600) * np.sin(np.pi * t / d) ** 1.5
    low = sweep(60, 140, d) * np.sin(np.pi * t / d) * 0.4
    x = wh * 0.6 + low
    rng = np.random.default_rng(5)
    for i in range(14):
        at = 0.3 + rng.random() * 0.6
        k = int(SR * 0.03)
        place(x, noise(k, 60 + i) * decay(k, 0.006) * 0.4, at)
    write('summon', finish(np.tanh(x * 1.5), 0.8))
    write('dismiss', finish(np.tanh(x[::-1] * 1.5), 0.7))

    # echo: a faint, hollow whisper as an echo lingers (1.4 s)
    d = 1.4; n = int(SR * d); t = np.arange(n) / SR
    w = bp(noise(n, 71), 500, 1400) * (0.5 + 0.5 * np.sin(2 * np.pi * 3.0 * t))
    hum = osc(110, d) * 0.3 + osc(165, d) * 0.15
    x = (w * 0.5 + hum) * env(n, 0.3, 0.6)
    write('echo', finish(x, 0.55))

    # rank_up: two horn-ish notes, a fifth apart, with a cinder crackle (1.4 s)
    d = 1.4; n = int(SR * d); x = np.zeros(n)
    for at, f in ((0.0, 146.8), (0.28, 220.0)):
        k = int(SR * 1.0)
        tt = np.arange(k) / SR
        ph = 2 * np.pi * f * tt
        horn = np.sin(ph) + 0.5 * np.sin(2 * ph) + 0.3 * np.sin(3 * ph) + 0.15 * np.sin(4 * ph)
        place(x, lp(horn, 1800) * env(k, 0.06, 0.5) * 0.35, at)
    write('rank_up', finish(np.tanh(x * 1.2), 0.8))

    # ui_click: a soft, low wooden tick (0.08 s)
    k = int(SR * 0.08)
    x = (lp(noise(k, 81), 1600) * 0.6 + osc(420, 0.08) * 0.4) * decay(k, 0.012)
    write('ui_click', finish(x, 0.6))

    subtitles = {'bind_channel': 'An echo is being bound', 'bind_success': 'A shadow rises', 'bind_fail': 'An echo breaks apart',
                 'level_up': 'Level gained', 'summon': 'A shadow steps out of the dark', 'dismiss': 'A shadow sinks into the dark',
                 'echo': 'An echo lingers', 'rank_up': 'A shadow grows stronger', 'ui_click': 'Click'}
    write_json(os.path.join(ASSETS, 'sounds.json'), {
        k: {'sounds': [f'dusklegion:{k}'], 'subtitle': f'subtitles.dusklegion.{k}'} for k in subtitles})
    return subtitles


# ------------------------------------------------------------------------------------------------ lang, models, recipes, shop

LANG = {
    'itemGroup.dusklegion': 'Dusk Legion',
    'item.dusklegion.umbra_draught': 'Umbra Draught',
    'item.dusklegion.umbra_draught.desc': 'Bitter and smoke-dark. Restores 60 Umbra.',
    'item.dusklegion.tome_of_unmaking': 'Tome of Unmaking',
    'item.dusklegion.tome_of_unmaking.desc': 'Read it to take back every stat point and spend them again.',
    'entity.dusklegion.echo': 'Echo',
    'key.categories.dusklegion': 'Dusk Legion',
    'key.dusklegion.bind': 'Bind an echo (hold)',
    'key.dusklegion.legion': 'Open the Dusk Legion screen',
    'key.dusklegion.toggle': 'Summon or dismiss the whole legion',
    'title.dusklegion.survivor': 'Survivor', 'title.dusklegion.warden': 'Warden', 'title.dusklegion.gravecaller': 'Gravecaller',
    'title.dusklegion.ashlord': 'Ashlord', 'title.dusklegion.sovereign': 'Dusk Sovereign',
    'rank.dusklegion.wisp': 'Wisp', 'rank.dusklegion.shade': 'Shade', 'rank.dusklegion.wraith': 'Wraith',
    'rank.dusklegion.revenant': 'Revenant', 'rank.dusklegion.dread': 'Dread',
    'stat.dusklegion.might': 'Might', 'stat.dusklegion.might.effect': '%s damage dealt',
    'stat.dusklegion.vigor': 'Vigor', 'stat.dusklegion.vigor.effect': '%s max health',
    'stat.dusklegion.swiftness': 'Swiftness', 'stat.dusklegion.swiftness.effect': '%s speed',
    'stat.dusklegion.focus': 'Focus', 'stat.dusklegion.focus.effect': '%s Umbra, quicker binds',
    'stat.dusklegion.dominion': 'Dominion', 'stat.dusklegion.dominion.effect': '%s shadow power, more shadows',
    'screen.dusklegion.title': 'DUSK LEGION',
    'screen.dusklegion.tab.ascension': 'Ascension', 'screen.dusklegion.tab.legion': 'Legion', 'screen.dusklegion.tab.guide': 'Guide',
    'screen.dusklegion.waiting': 'Listening for the dark...',
    'screen.dusklegion.experience': 'Experience', 'screen.dusklegion.umbra': 'Umbra',
    'screen.dusklegion.points': 'Unspent points: %s',
    'screen.dusklegion.legion_line': 'In the field %s / %s  ·  legion %s',
    'screen.dusklegion.power_line': 'Bind power: %s',
    'screen.dusklegion.empty': 'No shadows yet. Kill something, then hold the Bind key on the echo it leaves behind.',
    'screen.dusklegion.empty_locked': 'The dead do not answer you yet. Reach level %s and the echoes of what you kill will.',
    'screen.dusklegion.reforming': 'Re-forming %ss',
    'screen.dusklegion.kills': '%s kills',
    'screen.dusklegion.summon': 'Summon', 'screen.dusklegion.dismiss': 'Dismiss', 'screen.dusklegion.release': 'Release',
    'screen.dusklegion.confirm': 'Release? Click again', 'screen.dusklegion.summon_all': 'Summon all',
    'screen.dusklegion.dismiss_all': 'Dismiss all',
    'guide.dusklegion.climb.head': 'The climb',
    'guide.dusklegion.climb': 'Every kill earns experience (about a third of its health; animals far less, bosses more). Each level gives 3 points to spend on the Ascension tab.',
    'guide.dusklegion.bind.head': 'Binding',
    'guide.dusklegion.bind': 'From level 5, what you (or your shadows) kill leaves an echo for a few seconds. Look at it and hold %1$s: the ring fills, Umbra is spent, and it rises as your shadow or breaks apart. Strong echoes take longer and are harder; some are beyond you until you grow.',
    'guide.dusklegion.legion.head': 'The legion',
    'guide.dusklegion.legion': 'Shadows fight what threatens you and what you fight, keep their own way of fighting (a rifle stays a rifle) and never hurt your side. Press %2$s to call them all or send them back. A shadow struck down re-forms after a minute.',
    'guide.dusklegion.ranks.head': 'Ranks',
    'guide.dusklegion.ranks': 'Shadows rank up with kills: Wisp, Shade (10), Wraith (40), Revenant (120), Dread (300). Each rank: +15% health and damage.',
    'guide.dusklegion.stats.head': 'Stats',
    'guide.dusklegion.stats': 'Might: damage. Vigor: health. Swiftness: speed. Focus: Umbra and quicker binds. Dominion: stronger and more shadows, and stronger echoes answer you.',
    'hud.dusklegion.hold': 'Hold %s to bind · %s%% · %s Umbra',
    'hud.dusklegion.binding': 'Binding... %s%%',
    'hud.dusklegion.bound': '%s rises for you',
    'hud.dusklegion.broken': 'The echo breaks apart',
    'hud.dusklegion.released': 'You let it go',
    'hud.dusklegion.too_strong': 'Too strong for you yet',
    'hud.dusklegion.locked': 'The dead answer you from level %s',
    'hud.dusklegion.denied.locked': 'The dead do not answer you yet',
    'hud.dusklegion.denied.not_yours': 'This echo answers another',
    'hud.dusklegion.denied.too_far': 'Too far away',
    'hud.dusklegion.denied.boss': 'A thing this great will not answer you yet',
    'hud.dusklegion.denied.too_strong': 'Too strong for you yet',
    'hud.dusklegion.denied.legion_full': 'Your legion can hold no more: release one',
    'hud.dusklegion.denied.no_umbra': 'Not enough Umbra',
    'hud.dusklegion.denied.resting': 'Still re-forming: %ss',
    'hud.dusklegion.denied.capacity': 'You cannot hold more shadows in the field',
    'banner.dusklegion.level': 'LEVEL %s',
    'banner.dusklegion.points': '+%s stat points · press %s',
    'banner.dusklegion.unlock': 'THE DEAD ANSWER YOU',
    'banner.dusklegion.unlock_sub': 'Hold %s on the echo of a kill to bind it',
    'banner.dusklegion.rank': '%s · %s',
    'banner.dusklegion.rank_sub': 'A shadow of your legion grows stronger',
    'message.dusklegion.unlocked': 'The echoes of what you kill now answer you. Hold the Bind key on one to make it your shadow.',
    'message.dusklegion.bound_stored': '%s joins your legion (no room in the field: summon it from the Legion screen)',
    'message.dusklegion.shadow_down': '%s is struck down; it re-forms in %ss',
    'message.dusklegion.released': '%s is released into the dark',
    'message.dusklegion.tome_read': 'The tome unmakes your choices: %s points to spend again.',
    'message.dusklegion.tome_nothing': 'You have spent no points to unmake.',
}


def items_and_data():
    for iid in ('umbra_draught', 'tome_of_unmaking'):
        write_json(os.path.join(ASSETS, f'models/item/{iid}.json'),
                   {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'dusklegion:item/{iid}'}})
    write_json(os.path.join(DATA, 'dusklegion/recipes/umbra_draught.json'), {
        'type': 'minecraft:crafting_shapeless',
        'ingredients': [{'item': 'minecraft:glass_bottle'}, {'item': 'minecraft:ink_sac'}, {'item': 'minecraft:blaze_powder'},
                        {'item': 'minecraft:nether_wart'}],
        'result': {'item': 'dusklegion:umbra_draught', 'count': 2}})
    write_json(os.path.join(DATA, 'dusklegion/recipes/tome_of_unmaking.json'), {
        'type': 'minecraft:crafting_shaped', 'pattern': [' A ', 'IBI', ' G '],
        'key': {'A': {'item': 'minecraft:amethyst_shard'}, 'I': {'item': 'minecraft:ink_sac'}, 'B': {'item': 'minecraft:book'},
                'G': {'item': 'minecraft:gold_ingot'}},
        'result': {'item': 'dusklegion:tome_of_unmaking'}})
    # also on sale at the TaCZ Tycoon Shopkeeper, when that mod is there
    write_json(os.path.join(DATA, 'tacztycoon/tycoon_shop/60_dusklegion.json'), {'category': 'gear', 'offers': [
        {'item': 'dusklegion:umbra_draught', 'price': 90, 'rank': 1},
        {'item': 'dusklegion:tome_of_unmaking', 'price': 2500, 'rank': 2}]})


ADVANCEMENTS = [
    # id, parent, icon, title, description, frame
    ('root', None, 'dusklegion:umbra_draught', 'Dusk Legion', 'Gain a level: every kill counts', 'task'),
    ('awaken', 'root', 'minecraft:soul_lantern', 'The Dead Answer', 'Reach level 5: the echoes of your kills can now be bound', 'goal'),
    ('first_shadow', 'awaken', 'minecraft:wither_skeleton_skull', 'First of the Legion', 'Bind an echo into your first shadow', 'task'),
    ('armed_shadow', 'first_shadow', 'minecraft:crossbow', 'Old Habits', 'Bind an armed undead: it keeps its gun', 'task'),
    ('legion_five', 'first_shadow', 'minecraft:black_banner', 'A Small Legion', 'Have five shadows in the field at once', 'goal'),
    ('rank_wraith', 'first_shadow', 'minecraft:echo_shard', 'Wraith', 'A shadow of yours reaches the rank of Wraith', 'task'),
    ('rank_dread', 'rank_wraith', 'minecraft:netherite_sword', 'Dread', 'A shadow of yours reaches the rank of Dread', 'challenge'),
    ('boss_bound', 'legion_five', 'minecraft:nether_star', 'Greater Than Death', 'Bind the echo of a boss', 'challenge'),
    ('level_25', 'awaken', 'minecraft:soul_campfire', 'Gravecaller', 'Reach level 25', 'task'),
    ('level_50', 'level_25', 'minecraft:respawn_anchor', 'Ashlord', 'Reach level 50', 'goal'),
    ('level_100', 'level_50', 'minecraft:dragon_head', 'Dusk Sovereign', 'Reach level 100', 'challenge'),
]


def advancements():
    for aid, parent, icon, title, desc, frame in ADVANCEMENTS:
        LANG[f'advancements.dusklegion.{aid}.title'] = title
        LANG[f'advancements.dusklegion.{aid}.description'] = desc
        adv = {'display': {'icon': {'item': icon}, 'title': {'translate': f'advancements.dusklegion.{aid}.title'},
                           'description': {'translate': f'advancements.dusklegion.{aid}.description'}, 'frame': frame,
                           'show_toast': True, 'announce_to_chat': aid != 'root', 'hidden': False},
               'criteria': {'done': {'trigger': 'minecraft:impossible'}}}
        if parent is None:
            adv['display']['background'] = 'minecraft:textures/block/blackstone.png'
        else:
            adv['parent'] = f'dusklegion:main/{parent}'
        write_json(os.path.join(DATA, f'dusklegion/advancements/main/{aid}.json'), adv)


def main():
    panel()
    atlas()
    particles()
    umbra_draught()
    tome()
    logo()
    subs = sounds()
    lang = dict(LANG)
    for k, v in subs.items():
        lang[f'subtitles.dusklegion.{k}'] = v
    write_json(os.path.join(ASSETS, 'lang/en_us.json'), dict(sorted(lang.items())))
    items_and_data()
    advancements()
    write_json(os.path.join(ASSETS, 'lang/en_us.json'), dict(sorted({**LANG, **{f'subtitles.dusklegion.{k}': v for k, v in subs.items()}}.items())))
    print('Dusk Legion assets written')


if __name__ == '__main__':
    main()
