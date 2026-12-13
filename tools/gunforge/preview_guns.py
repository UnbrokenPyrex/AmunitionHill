"""Side and three-quarter renders of built custom guns, for checking the art: python3 preview_guns.py out.png gid..."""
import json
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
import geo as G  # noqa: E402

RES = os.path.join(os.path.dirname(__file__), '..', '..', 'src', 'main', 'resources', 'assets', 'tacztycoon')


def views(gid, w=900, h=330):
    geo = json.load(open(os.path.join(RES, 'geo_models', 'gun', f'{gid}_geo.json')))
    tex = Image.open(os.path.join(RES, 'textures', 'gun', 'uv', f'{gid}.png')).convert('RGBA')
    desc = geo['minecraft:geometry'][0]['description']
    scale = tex.size[0] / desc['texture_width']
    bones = geo['minecraft:geometry'][0]['bones']
    inc = lambda n: not any(k in n for k in ('mag_extended', 'mount', 'sight_folded', 'additional', 'muzzle_flash'))  # noqa
    a = G.render(bones, tex, G.view_matrix(90, 0, 0), (w, h), include=inc, supersample=2, uv_scale=scale, ambient=0.6)
    b = G.render(bones, tex, G.view_matrix(-125, 22, 0), (w, h), include=inc, supersample=2, uv_scale=scale, ambient=0.6)
    return a, b


if __name__ == '__main__':
    out, gids = sys.argv[1], sys.argv[2:]
    sheet = Image.new('RGBA', (1800, 330 * len(gids)), (150, 165, 180, 255))
    for i, g in enumerate(gids):
        a, b = views(g)
        sheet.alpha_composite(a, (0, i * 330))
        sheet.alpha_composite(b, (900, i * 330))
    sheet.save(out)
