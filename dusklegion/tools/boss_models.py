"""Gate bosses: one spec each, from which come both the Java model layers (BossLayers.java) and the painted textures.

A part: (name, parent, pivot (x, y, z), rotation (x, y, z) in degrees, cubes). A cube: (x, y, z, w, h, d, material).
Model space is Minecraft's: y down, the front is -z, the ground at y = 24. The packer lays every cube's box-UV out on the
sheet, the painter fills each face with its material (and the glow sheet with what shines in the dark)."""
import os
import math
import random
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX = os.path.join(ROOT, 'src/main/resources/assets/dusklegion/textures/entity/boss')
JAVA = os.path.join(ROOT, 'src/main/java/com/dusklegion/client/boss/BossLayers.java')


def mirror(cubes):
    return [(-x - w, y, z, w, h, d, m) for (x, y, z, w, h, d, m) in cubes]


# ------------------------------------------------------------------------------------------------ the Pale Knight
KNIGHT_ARM = [(-2, -1, -2, 4, 6, 4, 'chain'), (-2, 5, -2, 4, 5, 4, 'plate'), (-2.5, 9, -2.5, 5, 3, 5, 'plate_dark')]
KNIGHT_LEG = [(-2.5, 0, -2.5, 5, 6, 5, 'plate'), (-2, 5.5, -3, 4, 2, 1, 'plate_light'), (-2, 6, -2, 4, 6, 4, 'plate_dark'),
              (-2.5, 10, -3.5, 5, 2, 6, 'plate')]
KNIGHT = {
    'name': 'pale_knight', 'method': 'paleKnight',
    'palette': {'eye': (120, 220, 255)},
    'parts': [
        ('body_root', None, (0, 24, 0), (0, 0, 0), []),
        ('hips', 'body_root', (0, -13, 0), (0, 0, 0), [(-5, -2, -3, 10, 4, 6, 'leather')]),
        ('tasset_f', 'hips', (0, 2, -3), (-6, 0, 0), [(-4, 0, -1, 8, 6, 1, 'plate')]),
        ('tasset_b', 'hips', (0, 2, 3), (6, 0, 0), [(-4, 0, 0, 8, 6, 1, 'plate')]),
        ('leg_r', 'hips', (-2.6, 1, 0), (0, 0, 0), KNIGHT_LEG),
        ('leg_l', 'hips', (2.6, 1, 0), (0, 0, 0), mirror(KNIGHT_LEG)),
        ('torso', 'hips', (0, -2, 0), (0, 0, 0), [(-5.5, -11, -3.5, 11, 11, 7, 'plate'), (-3.5, -12.5, -3, 7, 2, 6, 'plate_dark'),
                                                  (-0.5, -10, -4.2, 1, 8, 1, 'plate_light')]),
        ('cape', 'torso', (0, -11, 3.6), (6, 0, 0), [(-5, 0, 0, 10, 21, 1, 'cloth')]),
        ('head', 'torso', (0, -12.5, 0), (0, 0, 0), [(-4, -9, -4.5, 8, 9, 9, 'helm'), (-0.5, -12, -4, 1, 4, 9, 'plume')]),
        ('pauldron_r', 'torso', (-6, -10, 0), (0, 0, 12), [(-4, -2.5, -3.5, 6, 5, 7, 'plate_light')]),
        ('pauldron_l', 'torso', (6, -10, 0), (0, 0, -12), [(-2, -2.5, -3.5, 6, 5, 7, 'plate_light')]),
        ('arm_r', 'torso', (-7, -9, 0), (-20, 0, 0), KNIGHT_ARM),
        ('sword', 'arm_r', (0, 10.5, 0), (35, 0, 0), [(-0.5, -0.5, -1.5, 1, 1, 4, 'grip'), (-1, -1, 2.5, 2, 2, 2, 'gold'),
                                                       (-0.5, -4, -2.5, 1, 8, 1, 'gold'), (-0.5, -1.5, -27, 1, 3, 24, 'blade')]),
        ('arm_l', 'torso', (7, -9, 0), (-10, 0, 0), mirror(KNIGHT_ARM)),
    ],
}

# ------------------------------------------------------------------------------------------------ Gorrask, the Sunscarred
BRUTE_LEG = [(-3, 0, -3, 6, 7, 6, 'hide'), (-2.5, 7, -2.5, 5, 5, 5, 'hide_dark'), (-3, 10, -4.5, 6, 2, 7, 'hide_dark')]
BRUTE_ARM = [(-3.5, -2.5, -3.5, 7, 7, 7, 'hide'), (-3, 4, -3, 6, 9, 6, 'hide_dark'), (-3.5, 6, -3.5, 7, 4, 7, 'stone'),
             (-3, 12, -3, 6, 4, 6, 'hide')]
BRUTE = {
    'name': 'sunscarred', 'method': 'sunscarred',
    'palette': {'eye': (255, 150, 40)},
    'parts': [
        ('body_root', None, (0, 24, 0), (0, 0, 0), []),
        ('hips', 'body_root', (0, -14, 0), (0, 0, 0), [(-7, -2, -4.5, 14, 5, 9, 'leather')]),
        ('leg_r', 'hips', (-4, 2, 0), (0, 0, 0), BRUTE_LEG),
        ('leg_l', 'hips', (4, 2, 0), (0, 0, 0), mirror(BRUTE_LEG)),
        ('belly', 'hips', (0, -2, 0), (0, 0, 0), [(-8, -9, -5.5, 16, 9, 11, 'hide')]),
        ('chest', 'belly', (0, -8, 0), (15, 0, 0), [(-9, -9, -5, 18, 9, 10, 'hide'), (-9.5, -10.5, -2, 5, 3, 6, 'bone'),
                                                    (4.5, -10.5, -2, 5, 3, 6, 'bone'), (-1, -11, 1, 2, 3, 4, 'bone')]),
        ('head', 'chest', (0, -6, -5), (-10, 0, 0), [(-4, -5, -6, 8, 7, 7, 'brute_face'), (-4.5, 0, -6.5, 9, 3, 6, 'hide_dark'),
                                                     (-4, -1, -7.5, 1, 3, 1, 'bone'), (3, -1, -7.5, 1, 3, 1, 'bone')]),
        ('horn_r', 'head', (-4, -5, -2), (0, 0, 25), [(-1, -5, -1, 2, 5, 2, 'bone')]),
        ('horn_l', 'head', (4, -5, -2), (0, 0, -25), [(-1, -5, -1, 2, 5, 2, 'bone')]),
        ('arm_r', 'chest', (-11, -7, 0), (-15, 0, 0), BRUTE_ARM),
        ('maul', 'arm_r', (0, 14, 0), (48, 0, 0), [(-1, -1, -20, 2, 2, 25, 'wood'), (-5, -5, -28, 10, 10, 8, 'stone_hot')]),
        ('arm_l', 'chest', (11, -7, 0), (-15, 0, 0), mirror(BRUTE_ARM)),
        ('rock', 'arm_l', (0, 15, 0), (0, 0, 0), [(-4, -1, -4, 8, 7, 8, 'stone_hot')]),
    ],
}

# ------------------------------------------------------------------------------------------------ Ilsyne of the Hollow Choir
SLEEVE = [(-1.5, 0, -1.5, 3, 10, 3, 'robe'), (-1, 10, -1, 2, 3, 2, 'skin_pale')]
CHOIR = {
    'name': 'hollow_choir', 'method': 'hollowChoir',
    'palette': {'eye': (190, 110, 255)},
    'parts': [
        ('body_root', None, (0, 24, 0), (0, 0, 0), []),
        ('skirt', 'body_root', (0, -10, 0), (0, 0, 0), [(-7, 4, -7, 14, 6, 14, 'robe_dark'), (-6, -1, -6, 12, 5, 12, 'robe'),
                                                        (-5, -5, -5, 10, 4, 10, 'robe')]),
        ('torso', 'skirt', (0, -5, 0), (0, 0, 0), [(-4, -10, -2.5, 8, 10, 5, 'robe'), (-4.5, -11, -3, 9, 2, 6, 'gold')]),
        ('head', 'torso', (0, -11, 0), (0, 0, 0), [(-3.5, -7, -3.5, 7, 7, 7, 'mask'), (-4, -8, 3, 8, 11, 1, 'veil')]),
        ('halo', 'head', (0, -10, 0), (0, 0, 0), [(-5, -0.5, -5, 10, 1, 1, 'halo'), (-5, -0.5, 4, 10, 1, 1, 'halo'),
                                                  (-5, -0.5, -4, 1, 1, 8, 'halo'), (4, -0.5, -4, 1, 1, 8, 'halo')]),
        ('sleeve_r', 'torso', (-5, -9, 0), (0, 0, 20), SLEEVE),
        ('sleeve_l', 'torso', (5, -9, 0), (0, 0, -20), mirror(SLEEVE)),
        ('bell_1', 'body_root', (10, -22, 0), (0, 0, 0), [(-1.5, -1.5, -1.5, 3, 4, 3, 'bell')]),
        ('bell_2', 'body_root', (-10, -22, 0), (0, 0, 0), [(-1.5, -1.5, -1.5, 3, 4, 3, 'bell')]),
        ('bell_3', 'body_root', (0, -22, 10), (0, 0, 0), [(-1.5, -1.5, -1.5, 3, 4, 3, 'bell')]),
        ('bell_4', 'body_root', (0, -22, -10), (0, 0, 0), [(-1.5, -1.5, -1.5, 3, 4, 3, 'bell')]),
    ],
}

BOSSES = [KNIGHT, BRUTE, CHOIR]


# ------------------------------------------------------------------------------------------------ packing
def box_uv(w, h, d):
    w, h, d = math.ceil(w), math.ceil(h), math.ceil(d)
    return 2 * (w + d), d + h


def pack(boss):
    cubes = []
    for part in boss['parts']:
        for i, c in enumerate(part[4]):
            cubes.append((part[0], i, c))
    order = sorted(cubes, key=lambda c: -box_uv(*c[2][3:6])[1])
    for size in (64, 128, 256):
        uv = {}
        x = y = row = 0
        ok = True
        for name, i, c in order:
            uw, uh = box_uv(*c[3:6])
            if x + uw > size:
                x = 0
                y += row
                row = 0
            if y + uh > size or uw > size:
                ok = False
                break
            uv[(name, i)] = (x, y)
            x += uw
            row = max(row, uh)
        if ok:
            return size, uv
    raise SystemExit('the cubes do not fit on a 256 sheet: ' + boss['name'])


# ------------------------------------------------------------------------------------------------ painting
MAT = {
    'plate': (150, 158, 170), 'plate_dark': (84, 90, 102), 'plate_light': (196, 202, 212), 'helm': (160, 166, 178),
    'chain': (110, 114, 122), 'leather': (92, 64, 44), 'cloth': (44, 48, 62), 'plume': (226, 226, 232), 'grip': (60, 42, 32),
    'gold': (206, 164, 72), 'blade': (190, 198, 210),
    'hide': (132, 78, 56), 'hide_dark': (96, 56, 42), 'stone': (104, 100, 96), 'stone_hot': (96, 88, 84), 'bone': (226, 214, 186),
    'wood': (96, 66, 40), 'brute_face': (132, 78, 56),
    'robe': (70, 42, 108), 'robe_dark': (48, 28, 76), 'mask': (230, 226, 238), 'veil': (196, 188, 214), 'halo': (240, 204, 110),
    'bell': (176, 138, 60), 'skin_pale': (216, 208, 226),
}


def clamp(v):
    return max(0, min(255, int(v)))


def shade(c, f):
    return tuple(clamp(x * f) for x in c)


def faces(u, v, w, h, d):
    w, h, d = math.ceil(w), math.ceil(h), math.ceil(d)
    return {
        'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d),
        'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h), 'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h),
    }


def paint_face(img, glow, rect, face, mat, rnd, eye):
    fx, fy, fw, fh = rect
    base = MAT[mat]
    px = img.load()
    gx = glow.load()
    for j in range(fh):
        for i in range(fw):
            n = rnd.uniform(0.9, 1.08)
            f = 1.0
            # light from above: tops bright, bottoms dark, a gentle gradient down the sides
            if face == 'top':
                f = 1.12
            elif face == 'bottom':
                f = 0.62
            else:
                f = 1.06 - 0.22 * (j / max(1, fh - 1))
            c = shade(base, f * n)
            edge = i == 0 or j == 0 or i == fw - 1 or j == fh - 1
            if mat.startswith('plate') or mat == 'helm':
                if edge:
                    c = shade(base, 0.62 if (i == fw - 1 or j == fh - 1) else 1.25)
                elif fw >= 5 and fh >= 5 and (i, j) in ((1, 1), (fw - 2, 1), (1, fh - 2), (fw - 2, fh - 2)):
                    c = shade(base, 1.35)  # rivets
                elif (j % 4 == 3) and face != 'top':
                    c = shade(c, 0.88)  # plate seams
            elif mat == 'chain':
                c = shade(base, 1.2 if (i + j) % 2 == 0 else 0.7)
            elif mat == 'cloth':
                c = shade(base, (1.1 if i % 3 == 0 else 0.92) * n)
                # a ragged hem: the bottom rows of the front and back are torn
                if face in ('front', 'back') and j >= fh - 3 and rnd.random() < 0.35 + 0.2 * (j - (fh - 3)):
                    c = None
            elif mat == 'plume':
                c = shade(base, 1.0 if (i + j // 2) % 3 else 0.82)
            elif mat == 'grip':
                c = shade(base, 1.25 if (i + j) % 3 == 0 else 0.9)
            elif mat == 'blade':
                c = shade(base, 1.3 if (j == 0 or j == fh - 1) and face in ('right', 'left') else 1.0 * n)
                if face in ('right', 'left') and j == fh // 2 and i % 3 != 0:
                    c = shade(base, 0.8)
                    gx[fx + i, fy + j] = (120, 220, 255, 150)  # the runes down the blade
            elif mat in ('hide', 'hide_dark', 'brute_face'):
                if rnd.random() < 0.06:
                    c = shade(base, 0.7)  # scars
                if rnd.random() < 0.025 and face != 'bottom':
                    c = (255, 140, 40)
                    gx[fx + i, fy + j] = (255, 140, 40, 200)  # embers under the skin
            elif mat in ('stone', 'stone_hot'):
                c = shade(base, rnd.uniform(0.8, 1.15))
                if mat == 'stone_hot' and rnd.random() < 0.14:
                    c = (255, 120, 30)
                    gx[fx + i, fy + j] = (255, 130, 40, 230)  # the maul's burning cracks
            elif mat == 'bone':
                c = shade(base, 1.0 - 0.15 * (j / max(1, fh)))
            elif mat in ('robe', 'robe_dark'):
                c = shade(base, (1.08 if i % 4 == 0 else 0.95) * n)
                if j == fh - 1 and face not in ('top', 'bottom'):
                    c = MAT['gold']  # a gold hem
            elif mat == 'halo':
                c = MAT['halo']
                gx[fx + i, fy + j] = (255, 214, 120, 255)
            elif mat == 'bell':
                c = shade(base, 1.2 if j == 0 else 0.95)
                if face == 'bottom':
                    c = (40, 20, 60)
                    gx[fx + i, fy + j] = (190, 110, 255, 200)
            elif mat == 'gold':
                c = shade(base, 1.25 if (i + j) % 4 == 0 else 1.0)
            if c is None:
                px[fx + i, fy + j] = (0, 0, 0, 0)
            else:
                px[fx + i, fy + j] = c + (255,)
    # faces: a visor with eyes, a brute's glare, a mask's slits
    if face == 'front' and mat == 'helm':
        vy = fy + fh // 2
        for i in range(1, fw - 1):
            px[fx + i, vy] = (16, 18, 24, 255)
            px[fx + i, vy + 1] = (24, 26, 32, 255)
        for ex in (fx + fw // 2 - 2, fx + fw // 2 + 1):
            px[ex, vy] = eye + (255,)
            gx[ex, vy] = eye + (255,)
        for j in range(vy + 2, fy + fh - 1, 2):
            for i in range(fw // 2 - 1, fw // 2 + 1):
                px[fx + i, j] = (30, 32, 40, 255)  # breaths
    if face == 'front' and mat == 'brute_face':
        ey = fy + 2
        for ex in (fx + 1, fx + 2, fx + fw - 3, fx + fw - 2):
            px[ex, ey] = eye + (255,)
            gx[ex, ey] = eye + (255,)
        for i in range(1, fw - 1):
            px[fx + i, ey - 1] = shade(MAT['hide_dark'], 0.7) + (255,)  # a heavy brow
    if face == 'front' and mat == 'mask':
        ey = fy + fh // 2 - 1
        for ex in range(fx + 1, fx + fw - 1):
            if ex not in (fx + fw // 2,):
                px[ex, ey] = (40, 20, 60, 255)
        for ex in (fx + 2, fx + fw - 3):
            px[ex, ey] = eye + (255,)
            gx[ex, ey] = eye + (255,)
        for j in range(ey + 2, fy + fh - 1):
            px[fx + fw // 2, j] = (150, 140, 170, 255)  # a crack down the mask


def paint(boss, size, uv):
    img = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    glow = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    rnd = random.Random(boss['name'])
    eye = boss['palette']['eye']
    for part in boss['parts']:
        for i, c in enumerate(part[4]):
            u, v = uv[(part[0], i)]
            for face, rect in faces(u, v, *c[3:6]).items():
                paint_face(img, glow, rect, face, c[6], rnd, eye)
    img.save(os.path.join(TEX, boss['name'] + '.png'))
    glow.save(os.path.join(TEX, boss['name'] + '_glow.png'))


# ------------------------------------------------------------------------------------------------ java
def f(v):
    s = ('%.4f' % v).rstrip('0').rstrip('.')
    if s in ('-0', ''):
        s = '0'
    return s + 'F'


def java_layer(boss, size, uv):
    out = ['    public static LayerDefinition %s() {' % boss['method'],
           '        MeshDefinition mesh = new MeshDefinition();',
           '        PartDefinition root = mesh.getRoot();']
    for name, parent, pivot, rot, cubes in boss['parts']:
        b = 'CubeListBuilder.create()'
        for i, c in enumerate(cubes):
            u, v = uv[(name, i)]
            b += '.texOffs(%d, %d).addBox(%s, %s, %s, %s, %s, %s)' % (u, v, *(f(x) for x in c[:6]))
        pose = 'PartPose.offsetAndRotation(%s, %s, %s, %s, %s, %s)' % (f(pivot[0]), f(pivot[1]), f(pivot[2]), f(math.radians(rot[0])),
                                                                      f(math.radians(rot[1])), f(math.radians(rot[2])))
        par = 'root' if parent is None else 'p_' + parent
        out.append('        PartDefinition p_%s = %s.addOrReplaceChild("%s", %s, %s);' % (name, par, name, b, pose))
    out.append('        return LayerDefinition.create(mesh, %d, %d);' % (size, size))
    out.append('    }')
    return '\n'.join(out)


def main():
    os.makedirs(TEX, exist_ok=True)
    methods = []
    for boss in BOSSES:
        size, uv = pack(boss)
        paint(boss, size, uv)
        methods.append(java_layer(boss, size, uv))
        print(boss['name'], size)
    src = '''package com.dusklegion.client.boss;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** The gate bosses' shapes. Generated by tools/boss_models.py (with their textures): edit the spec there, not this file. */
@SuppressWarnings("unused")
public final class BossLayers {
    private BossLayers() {
    }

%s
}
''' % '\n\n'.join(methods)
    with open(JAVA, 'w') as fh:
        fh.write(src)


if __name__ == '__main__':
    main()
