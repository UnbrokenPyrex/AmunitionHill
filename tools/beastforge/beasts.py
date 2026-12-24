"""The gate beasts: which free model each is forged from, how big, in what colours, and which of the model's own
animations become its idle, walk, attack, cast and death. Writes Dusk Legion's GeckoLib assets.

  python3 tools/beastforge/beasts.py [beast ...]

Models (CC0): Kenney's Graveyard Kit and Blocky Characters (kenney.nl), Quaternius's Toon Shooter, Sci-fi Essentials,
Monsters and Easy Enemies (quaternius.com); copies in tools/beastforge/meshes, credits in its CREDITS.md.
"""
import colorsys
import json
import os
import sys

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import beastforge as BF  # noqa: E402

MESHES = os.path.join(HERE, 'meshes')
OUT = os.path.join(HERE, '..', '..', 'dusklegion', 'src', 'main', 'resources', 'assets', 'dusklegion')

KENNEY = {'idle': 'idle', 'walk': 'walk', 'attack': 'attack-melee-right', 'cast': 'holding-right-shoot', 'death': 'die'}
TOON = {'idle': 'Idle', 'walk': 'Run', 'attack': 'Punch', 'cast': 'Weapon', 'death': 'Death', 'hurt': 'HitReact'}


def hexrgb(h):
    h = h.lstrip('#')
    return np.array([int(h[i:i + 2], 16) / 255.0 for i in (0, 2, 4)])


def ramp(*stops):
    """Recolour by brightness along a ramp of colours (dark to light)."""
    cs = [hexrgb(c) for c in stops]

    def f(col):
        lum = col[..., 0] * 0.3 + col[..., 1] * 0.55 + col[..., 2] * 0.15
        t = np.clip(lum, 0, 1) * (len(cs) - 1)
        i = np.clip(np.floor(t).astype(int), 0, len(cs) - 2)
        fr = (t - i)[..., None]
        a = np.stack(cs)[i]
        b = np.stack(cs)[i + 1]
        out = col.copy()
        out[..., :3] = a * (1 - fr) + b * fr
        return out
    return f


def hue(deg, sat=1.0, val=1.0):
    def f(col):
        out = col.copy()
        flat = out[..., :3].reshape(-1, 3)
        res = np.empty_like(flat)
        for i, (r, g, b) in enumerate(flat):
            h, s_, v = colorsys.rgb_to_hsv(r, g, b)
            res[i] = colorsys.hsv_to_rgb((h + deg / 360.0) % 1.0, min(1.0, s_ * sat), min(1.0, v * val))
        out[..., :3] = res.reshape(out[..., :3].shape)
        return out
    return f


def keep_bright(f, above=0.85):
    """Recolour everything but the brightest colours (glowing eyes)."""
    def g(col):
        lum = col[..., 0] * 0.3 + col[..., 1] * 0.55 + col[..., 2] * 0.15
        out = f(col)
        m = lum > above
        out[m] = col[m]
        return out
    return g


# ---------------------------------------------------------------------------------------------------- procedural motion
def wings(span, flap, length, body_bob=0.6, l='wing_l', r='wing_r', body='body', axis=2):
    """A wing-beat loop: both wings up and down about the body, the body bobbing against them."""
    n = 8
    rot_l, rot_r, pos = {}, {}, {}
    for i in range(n + 1):
        t = round(length * i / n, 3)
        a = flap * np.sin(2 * np.pi * i / n)
        e = [0.0, 0.0, 0.0]
        e[axis] = round(float(a), 2)
        rot_l[str(t)] = list(e)
        rot_r[str(t)] = [-v for v in e]
        pos[str(t)] = [0.0, round(float(-body_bob * np.sin(2 * np.pi * i / n)), 3), 0.0]
    return {'loop': True, 'animation_length': length, 'bones': {l: {'rotation': rot_l}, r: {'rotation': rot_r}, body: {'position': pos}}}


def hop(length, height, squash=0.15, body='body', loop=True):
    n = 8
    pos, scale = {}, {}
    for i in range(n + 1):
        t = round(length * i / n, 3)
        ph = i / n
        y = height * max(0.0, np.sin(np.pi * ph))
        s = 1.0 + squash * np.cos(2 * np.pi * ph)
        pos[str(t)] = [0.0, round(float(y), 3), 0.0]
        scale[str(t)] = [round(float(1 / np.sqrt(s)), 3), round(float(s), 3), round(float(1 / np.sqrt(s)), 3)]
    a = {'animation_length': length, 'bones': {body: {'position': pos, 'scale': scale}}}
    if loop:
        a['loop'] = True
    return a


def lunge(length, dist, body='body', pitch=-20.0):
    return {'animation_length': length, 'bones': {body: {
        'position': {'0.0': [0, 0, 0], str(round(length * 0.4, 3)): [0, 1.0, -dist], str(length): [0, 0, 0]},
        'rotation': {'0.0': [0, 0, 0], str(round(length * 0.4, 3)): [pitch, 0, 0], str(length): [0, 0, 0]}}}}


def topple(length=0.6, body='body'):
    return {'animation_length': length, 'loop': 'hold_on_last_frame', 'bones': {body: {
        'rotation': {'0.0': [0, 0, 0], str(length): [0, 0, 90]},
        'position': {'0.0': [0, 0, 0], str(length): [0, -2.0, 0]}}}}


def sway(length, bone, amp, axis=1):
    n = 8
    rot = {}
    for i in range(n + 1):
        e = [0.0, 0.0, 0.0]
        e[axis] = round(float(amp * np.sin(2 * np.pi * i / n)), 2)
        rot[str(round(length * i / n, 3))] = e
    return {'loop': True, 'animation_length': length, 'bones': {bone: {'rotation': rot}}}


def merge(*anims, loop=True):
    out = {'animation_length': max(a['animation_length'] for a in anims), 'bones': {}}
    for a in anims:
        for b, tr in a['bones'].items():
            out['bones'].setdefault(b, {}).update(tr)
    if loop:
        out['loop'] = True
    return out


# ---------------------------------------------------------------------------------------------------- the bestiary
# src, height (px), q (px per voxel), anims (role -> source animation) or None, palette, extra Source kwargs, procedural
BEASTS = {
    'grave_wraith': dict(src='k-graveyard-character-ghost.glb', h=26, anims=KENNEY,
                         palette=ramp('#1c2433', '#4f6a86', '#9fb8cf', '#dcebf7', '#ffffff')),
    'crypt_warden': dict(src='k-graveyard-character-keeper.glb', h=30, anims=KENNEY,
                         palette=keep_bright(ramp('#14121c', '#2e2a3e', '#55506c', '#8a86a0', '#c8c4d8'), 0.9)),
    'bone_thrall': dict(src='k-graveyard-character-skeleton.glb', h=30, anims=KENNEY,
                        palette=ramp('#0c0a08', '#5a5244', '#a99e86', '#d9d0b8', '#f4efe0')),
    'blood_noble': dict(src='k-graveyard-character-vampire.glb', h=31, anims=KENNEY),
    'rotting_dead': dict(src='k-graveyard-character-zombie.glb', h=30, anims=KENNEY,
                         palette=hue(-8, 0.75, 0.85)),
    'gate_knight': dict(src='k-blocky-character-g.glb', h=32, anims=KENNEY),
    'hollow_cultist': dict(src='k-blocky-character-r.glb', h=31, anims=KENNEY, palette=hue(70, 1.0, 1.0)),
    'marauder': dict(src='k-blocky-character-m.glb', h=31, anims=KENNEY, palette=hue(-25, 0.85, 0.9)),
    'gate_orc': dict(src='q-toonshooter-b-orc.glb', h=36, anims=TOON),
    'ember_fiend': dict(src='q-toonshooter-b-demon.glb', h=34, anims=TOON),
    'shade_stalker': dict(src='q-toonshooter-b-ninja.glb', h=30, anims=TOON),
    'frost_yeti': dict(src='q-toonshooter-b-yeti.glb', h=42, anims=TOON),
    'star_spawn': dict(src='q-toonshooter-b-alien.glb', h=32, anims=TOON),
    'gate_ooze': dict(src='q-toonshooter-s-pinkblob.glb', h=16,
                      anims={'idle': 'Idle', 'walk': 'Walk', 'attack': 'Bite_Front', 'death': 'Death'}, palette=hue(-200, 0.9, 0.85)),
    'watcher_drone': dict(src='q-scifi-ess-enemy-eyedrone.glb', h=14,
                          anims={'idle': 'Idle', 'walk': 'Idle', 'attack': 'Attack', 'cast': 'Charging', 'death': 'Hit'}),
    'iron_strider': dict(src='q-scifi-ess-enemy-quadshell.glb', h=20,
                         anims={'idle': 'Idle', 'walk': 'Walk', 'attack': 'Attack', 'cast': 'Charge', 'death': 'TurnOff'}),
    'deep_crawler': dict(src='q-scifi-ess-enemy-trilobite.glb', h=12,
                         anims={'idle': 'Idle', 'walk': 'Run', 'attack': 'Attack', 'death': 'TurnOff'},
                         palette=hue(150, 0.8, 0.9)),
    'gate_bat': dict(src='q-monsters-bat.glb', h=10, q=0.5, anims=None, proc='bat'),
    'cinder_drake': dict(src='q-monsters-dragon.glb', h=26, anims=None, proc='drake', palette=hue(0, 1.6, 2.2)),
    'hive_wasp': dict(src='q-easy-enemies-wasp.glb', h=9, q=0.5, anims=None, proc='wasp'),
    'marsh_frog': dict(src='q-easy-enemies-frog.glb', h=8, q=0.5, anims=None, proc='frog'),
    'plague_rat': dict(src='q-easy-enemies-rat.glb', h=7, q=0.5, anims=None, proc='rat', palette=hue(0, 0.9, 1.5)),
}


def proc_setup(kind, src):
    """Bones to split off an unrigged model, and its animations."""
    pts = src.tris.reshape(-1, 3)
    lo, hi = pts.min(0), pts.max(0)
    w = hi[0] - lo[0]
    if kind in ('bat', 'drake'):
        cut = w * (0.16 if kind == 'bat' else 0.14)
        ym = lo[1] + (hi[1] - lo[1]) * (0.62 if kind == 'bat' else 0.55)
        return [('wing_l', lambda c, k=cut: c[0] > k, [cut, ym, 0.0], 'body'),
                ('wing_r', lambda c, k=cut: c[0] < -k, [-cut, ym, 0.0], 'body')]
    if kind == 'wasp':
        # its wings are its pale blue parts, high on its back
        return [('wing_l', lambda c: c[1] > lo[1] + (hi[1] - lo[1]) * 0.55 and c[0] > 0.3, [0.4, lo[1] + (hi[1] - lo[1]) * 0.6, 0.0], 'body'),
                ('wing_r', lambda c: c[1] > lo[1] + (hi[1] - lo[1]) * 0.55 and c[0] < -0.3, [-0.4, lo[1] + (hi[1] - lo[1]) * 0.6, 0.0], 'body')]
    if kind == 'rat':
        zl = lo[2] + (hi[2] - lo[2]) * 0.38
        return [('tail', lambda c: c[2] > zl if src.facing > 0 else c[2] < zl, [0.0, lo[1] + 1.5, zl], 'body')]
    return []


def proc_anims(kind):
    if kind == 'bat':
        fly = wings(1, 55.0, 0.35, 0.8)
        return {'idle': fly, 'walk': fly, 'attack': merge(wings(1, 70.0, 0.25, 1.0), lunge(0.5, 4.0), loop=False),
                'death': topple(0.5)}
    if kind == 'drake':
        fly = wings(1, 35.0, 0.9, 1.4)
        return {'idle': fly, 'walk': wings(1, 45.0, 0.7, 1.6), 'attack': merge(wings(1, 60.0, 0.5, 2.0), lunge(0.8, 3.0, pitch=-15.0), loop=False),
                'cast': merge(wings(1, 25.0, 1.0, 0.6), {'animation_length': 1.0, 'bones': {'body': {'rotation': {'0.0': [0, 0, 0], '0.3': [12, 0, 0], '1.0': [12, 0, 0]}}}}, loop=False),
                'death': topple(0.8)}
    if kind == 'wasp':
        fly = wings(0, 40.0, 0.12, 0.3)
        return {'idle': fly, 'walk': fly, 'attack': merge(wings(0, 40.0, 0.12, 0.3), lunge(0.4, 3.0, pitch=30.0), loop=False),
                'death': topple(0.4)}
    if kind == 'frog':
        return {'idle': hop(1.6, 0.0, 0.04), 'walk': hop(0.5, 3.0, 0.18), 'attack': merge(lunge(0.4, 2.5), loop=False), 'death': topple(0.5)}
    if kind == 'rat':
        return {'idle': merge(hop(0.8, 0.0, 0.03), sway(0.8, 'tail', 12.0)), 'walk': merge(hop(0.25, 0.5, 0.05), sway(0.25, 'tail', 20.0)),
                'attack': merge(lunge(0.35, 1.5), loop=False), 'death': topple(0.4)}
    return {}


def forge(bid, spec, out=OUT, preview=None):
    src_path = os.path.join(MESHES, spec['src'])
    kw = {}
    if spec.get('proc'):
        probe = BF.Source(src_path, height=spec['h'])
        pts = probe.tris.reshape(-1, 3)
        probe.facing = 1
        kw['splits'] = proc_setup(spec['proc'], probe)
    src = BF.Source(src_path, height=spec['h'], **kw)
    geo, tex, names = BF.build(bid, src, q=spec.get('q', 1.0), palette=spec.get('palette'))
    if spec.get('anims'):
        anims = {}
        for role, an in spec['anims'].items():
            loop = role in ('idle', 'walk')
            anims[role] = BF.animation(src, names, an, role, loop=loop)
    else:
        anims = proc_anims(spec['proc'])
    for d in ('geo/entity/beast', 'animations/entity/beast', 'textures/entity/beast'):
        os.makedirs(os.path.join(out, d), exist_ok=True)
    json.dump(geo, open(os.path.join(out, 'geo/entity/beast', f'{bid}.geo.json'), 'w'), separators=(',', ':'))
    json.dump({'format_version': '1.8.0', 'animations': anims}, open(os.path.join(out, 'animations/entity/beast', f'{bid}.animation.json'), 'w'),
              separators=(',', ':'))
    tex.save(os.path.join(out, 'textures/entity/beast', f'{bid}.png'))
    bones = geo['minecraft:geometry'][0]['bones']
    print(bid, 'bones', len(bones), 'cubes', sum(len(b.get('cubes', [])) for b in bones), 'tex', tex.size, 'anims', list(anims))
    if preview:
        import preview as PV
        PV.strip(geo, tex, {k: v for k, v in anims.items() if k in ('walk', 'attack', 'death')}, preview, frames=4)
    return geo, tex, anims


if __name__ == '__main__':
    ids = sys.argv[1:] or list(BEASTS)
    for b in ids:
        forge(b, BEASTS[b])
