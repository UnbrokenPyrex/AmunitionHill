"""Commands that build the title screen scene in CI: a walled outpost on a hill at dusk, turrets on the towers, a horde of
armed undead closing in. The client test then takes the six panorama pictures from the middle tower.

    python3 modpack/art/panorama_scene.py   -> .github/scripts/modpack_panorama.txt
"""
import math
import os
import random

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', '..', '.github', 'scripts', 'modpack_panorama.txt')

rnd = random.Random(1944)
cmds = []


def run(c):
    cmds.append('execute as TycoonCI at @s run ' + c)


def fill(x1, y1, z1, x2, y2, z2, block, mode=''):
    run(f'fill ~{x1} ~{y1} ~{z1} ~{x2} ~{y2} ~{z2} {block}{(" " + mode) if mode else ""}')


def setb(x, y, z, block):
    run(f'setblock ~{x} ~{y} ~{z} {block}')


def summon(entity, x, y, z, nbt):
    run(f'summon {entity} ~{x} ~{y} ~{z} {nbt}')


def face_center(x, z):
    """Yaw that looks from (x, z) at the middle of the outpost."""
    return (math.degrees(math.atan2(x, -z)) + 360) % 360


R = 30   # battlefield radius (patches, craters, fires)
CLEAR = 44   # cleared and flattened radius, high enough to remove trees around the outpost
W = 8    # wall "radius"

cmds += ['gamemode spectator TycoonCI', 'time set 12950', 'weather clear', 'kill @e[type=!minecraft:player]']
run('tp @s ~70 ~ ~')
cmds.append('#wait 25')
cmds.append('execute as TycoonCI at @s positioned over motion_blocking_no_leaves run tp @s ~ ~ ~')
cmds.append('#wait 5')
# ground: clear above, grass on top, dirt below; scarred battlefield patches
for z1 in range(-CLEAR, CLEAR + 1, 8):   # fill can change 32768 blocks at most
    fill(-CLEAR, 0, z1, CLEAR, 40, min(z1 + 7, CLEAR), 'minecraft:air')
fill(-CLEAR, -1, -CLEAR, CLEAR, -1, CLEAR, 'minecraft:grass_block')
fill(-CLEAR, -5, -CLEAR, CLEAR, -2, CLEAR, 'minecraft:dirt')
for _ in range(26):
    x, z = rnd.randint(-R + 3, R - 3), rnd.randint(-R + 3, R - 3)
    if max(abs(x), abs(z)) <= W + 1:
        continue
    s = rnd.randint(1, 3)
    fill(x - s, -1, z - s, x + s, -1, z + s, rnd.choice(['minecraft:coarse_dirt', 'minecraft:podzol', 'minecraft:gravel',
                                                          'minecraft:rooted_dirt']), 'replace minecraft:grass_block')
for _ in range(10):   # shell craters
    x, z = rnd.randint(-R + 4, R - 4), rnd.randint(-R + 4, R - 4)
    if max(abs(x), abs(z)) <= W + 2:
        continue
    fill(x - 1, -1, z - 1, x + 1, -1, z + 1, 'minecraft:air')
    setb(x, -2, z, 'minecraft:magma_block')
    setb(x, -1, z, 'minecraft:fire')
# floor of the outpost
fill(-W, -1, -W, W, -1, W, 'minecraft:stone_bricks')
fill(-W + 1, -1, -W + 1, W - 1, -1, W - 1, 'minecraft:packed_mud')
# walls with a gate on the south side, and a parapet
for (x1, z1, x2, z2) in ((-W, -W, W, -W), (-W, W, -2, W), (2, W, W, W), (-W, -W, -W, W), (W, -W, W, W)):
    fill(x1, 0, z1, x2, 3, z2, 'minecraft:stone_bricks')
    fill(x1, 4, z1, x2, 4, z2, 'minecraft:stone_brick_wall')
fill(-W, 1, -W, W, 1, W, 'minecraft:cracked_stone_bricks', 'replace minecraft:stone_bricks')
fill(-W, 2, -W, -W, 2, W, 'minecraft:mossy_stone_bricks', 'replace minecraft:stone_bricks')
fill(-1, 3, W, 1, 3, W, 'minecraft:stone_bricks')   # lintel over the gate
fill(-1, 0, W, 1, 2, W, 'minecraft:air')
fill(-1, 4, W, 1, 4, W, 'minecraft:stone_brick_wall')
# walkway behind the parapet
for (x1, z1, x2, z2) in ((-W + 1, -W + 1, W - 1, -W + 1), (-W + 1, W - 1, W - 1, W - 1),
                         (-W + 1, -W + 1, -W + 1, W - 1), (W - 1, -W + 1, W - 1, W - 1)):
    fill(x1, 3, z1, x2, 3, z2, 'minecraft:spruce_slab[type=bottom]')
# corner towers with turrets, banners and lanterns
for cx, cz in ((-W, -W), (W, -W), (-W, W), (W, W)):
    fill(cx - 1, 0, cz - 1, cx + 1, 6, cz + 1, 'minecraft:stone_bricks')
    fill(cx - 1, 7, cz - 1, cx + 1, 7, cz + 1, 'minecraft:stone_brick_wall')
    setb(cx, 7, cz, 'tacztycoon:sentry_turret')
    setb(cx - 1, 8, cz - 1, 'minecraft:lantern')
    setb(cx + 1, 8, cz + 1, 'minecraft:lantern')
    setb(cx + 1, 8, cz - 1, 'minecraft:red_banner')
# middle tower (the camera stands on it)
fill(-1, 0, -1, 1, 7, 1, 'minecraft:polished_andesite')
fill(-1, 8, -1, 1, 8, 1, 'minecraft:iron_bars')
setb(0, 8, 0, 'minecraft:air')
# inside: tents, crates, campfires, a parked plane, the cannon
fill(-6, 0, -6, -4, 1, -3, 'minecraft:white_wool')
fill(-6, 2, -6, -4, 2, -3, 'minecraft:green_carpet')
fill(4, 0, -6, 6, 1, -3, 'minecraft:white_wool')
fill(4, 2, -6, 6, 2, -3, 'minecraft:green_carpet')
for x, z in ((-6, 3), (-5, 3), (-6, 4), (5, 2), (6, 2), (6, 3), (-3, -6), (3, 6)):
    setb(x, 0, z, rnd.choice(['minecraft:barrel[facing=up]', 'minecraft:spruce_planks', 'minecraft:chest']))
setb(-6, 1, 3, 'minecraft:barrel[facing=up]')
for x, z in ((-3, 3), (3, -3), (0, 5)):
    setb(x, 0, z, 'minecraft:campfire[lit=true]')
setb(0, 0, -5, 'createbigcannons:cannon_mount')
for x, z in ((-7, 0), (7, 0), (0, -7), (-4, 7), (4, 7)):
    setb(x, 0, z, 'minecraft:lantern')
summon('immersive_aircraft:biplane', 4, 0, 3, '{Rotation:[200f,0f]}')
# sandbags and barbed wire outside the gate
fill(-4, 0, W + 3, 4, 0, W + 3, 'minecraft:mud_brick_slab[type=bottom]')
fill(-5, 0, W + 2, -5, 0, W + 2, 'minecraft:mud_brick_slab[type=bottom]')
fill(5, 0, W + 2, 5, 0, W + 2, 'minecraft:mud_brick_slab[type=bottom]')
for _ in range(14):
    x, z = rnd.randint(-R + 2, R - 2), rnd.randint(-R + 2, R - 2)
    if max(abs(x), abs(z)) in range(W + 4, W + 7):
        setb(x, 0, z, 'minecraft:cobweb')
# guards on the walls
for x, z in ((-W, -3), (W, 3), (-3, -W), (3, W), (-W, 4), (W, -4)):
    summon('guardvillagers:guard', x, 4, z, '{NoAI:1b,PersistenceRequired:1b,Rotation:[%df,0f]}' % int((face_center(x, z) + 180) % 360))
# the horde: armed undead in a loose ring, facing the walls
kinds = ['tacztycoon:gunner_zombie'] * 6 + ['tacztycoon:soldier_zombie'] * 4 + ['tacztycoon:demolisher', 'tacztycoon:juggernaut',
         'tacztycoon:blaze_trooper', 'tacztycoon:frost_raider', 'tacztycoon:shock_trooper', 'tacztycoon:void_stalker']
for i in range(34):
    a = rnd.uniform(0, 2 * math.pi)
    d = rnd.uniform(13, 27)
    x, z = round(math.sin(a) * d), round(math.cos(a) * d)
    summon(rnd.choice(kinds), x, 0, z, '{NoAI:1b,PersistenceRequired:1b,Rotation:[%df,0f]}' % int(face_center(x, z)))
summon('tacztycoon:warlord', 0, 0, 22, '{NoAI:1b,PersistenceRequired:1b,Rotation:[180f,0f]}')
# fires burning around the field
for _ in range(12):
    x, z = rnd.randint(-R + 2, R - 2), rnd.randint(-R + 2, R - 2)
    if max(abs(x), abs(z)) > W + 3:
        setb(x, -1, z, 'minecraft:netherrack')
        setb(x, 0, z, 'minecraft:fire')
# camera on the middle tower
cmds.append('#wait 10')
run('tp @s ~ ~9 ~ 0 0')

os.makedirs(os.path.dirname(OUT), exist_ok=True)
with open(OUT, 'w') as fh:
    fh.write('\n'.join(cmds) + '\n')
print(f'{len(cmds)} commands -> {os.path.normpath(OUT)}')
