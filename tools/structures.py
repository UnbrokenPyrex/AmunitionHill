"""
World structures for TaCZ Tycoon: abandoned arms-trade sites with loot chests full of blueprints, parts, ammo and cash.

Each structure is built here block by block (like a structure block save) and written as a vanilla structure template
(.nbt), plus the worldgen JSON that places it (a one-piece jigsaw structure, a structure set and a biome tag).
Loot tables are written by datagen.py, which knows the guns.

Templates face north (front at z = 0). The game rotates them randomly when it places them.
"""
import gzip
import io
import json
import os
import random
import struct
from collections import OrderedDict

DATA_VERSION = 3465  # Minecraft 1.20.1
MODID = 'tacztycoon'


# ------------------------------------------------------------------------------------------------- NBT writer
class Byte(int):
    pass


class Short(int):
    pass


class Long(int):
    pass


class IntList(list):
    pass


def _tag_type(v):
    if isinstance(v, Byte):
        return 1
    if isinstance(v, Short):
        return 2
    if isinstance(v, Long):
        return 4
    if isinstance(v, bool):
        return 1
    if isinstance(v, int):
        return 3
    if isinstance(v, float):
        return 6
    if isinstance(v, str):
        return 8
    if isinstance(v, (list, tuple)):
        return 9
    if isinstance(v, dict):
        return 10
    raise TypeError(type(v))


def _write_payload(buf, v):
    t = _tag_type(v)
    if t == 1:
        buf.write(struct.pack('>b', int(v)))
    elif t == 2:
        buf.write(struct.pack('>h', v))
    elif t == 3:
        buf.write(struct.pack('>i', v))
    elif t == 4:
        buf.write(struct.pack('>q', v))
    elif t == 6:
        buf.write(struct.pack('>d', v))
    elif t == 8:
        b = v.encode('utf-8')
        buf.write(struct.pack('>H', len(b)))
        buf.write(b)
    elif t == 9:
        if len(v) == 0:
            buf.write(struct.pack('>bi', 0, 0))
            return
        et = _tag_type(v[0])
        buf.write(struct.pack('>bi', et, len(v)))
        for e in v:
            assert _tag_type(e) == et, (et, e)
            _write_payload(buf, e)
    elif t == 10:
        for k, e in v.items():
            buf.write(struct.pack('>b', _tag_type(e)))
            kb = k.encode('utf-8')
            buf.write(struct.pack('>H', len(kb)))
            buf.write(kb)
            _write_payload(buf, e)
        buf.write(b'\x00')


def nbt_bytes(root):
    buf = io.BytesIO()
    buf.write(b'\x0a\x00\x00')  # unnamed root compound
    _write_payload(buf, root)
    raw = buf.getvalue()
    out = io.BytesIO()
    with gzip.GzipFile(fileobj=out, mode='wb', mtime=0) as gz:
        gz.write(raw)
    return out.getvalue()


# ------------------------------------------------------------------------------------------------- template builder
def parse_state(s):
    if '[' not in s:
        name, props = s, {}
    else:
        name, rest = s.split('[', 1)
        props = OrderedDict(kv.split('=') for kv in rest.rstrip(']').split(','))
    if ':' not in name:
        name = 'minecraft:' + name
    return name, props


class Tpl:
    def __init__(self, sx, sy, sz, seed):
        self.size = (sx, sy, sz)
        self.blocks = {}
        self.rng = random.Random(seed)

    def set(self, x, y, z, state, nbt=None):
        sx, sy, sz = self.size
        assert 0 <= x < sx and 0 <= y < sy and 0 <= z < sz, (x, y, z, state)
        self.blocks[(x, y, z)] = (state, nbt)

    def fill(self, x1, y1, z1, x2, y2, z2, state, hollow=False, only_free=False):
        for x in range(min(x1, x2), max(x1, x2) + 1):
            for y in range(min(y1, y2), max(y1, y2) + 1):
                for z in range(min(z1, z2), max(z1, z2) + 1):
                    edge = x in (x1, x2) or y in (y1, y2) or z in (z1, z2)
                    if hollow and not edge:
                        self.set(x, y, z, 'air')
                        continue
                    if only_free and (x, y, z) in self.blocks and self.blocks[(x, y, z)][0] != 'air':
                        continue
                    self.set(x, y, z, state() if callable(state) else state)

    def mix(self, *weighted):
        """A state picker: mix(('stone_bricks', 6), ('cracked_stone_bricks', 2), ...)."""
        states = [s for s, _w in weighted]
        weights = [w for _s, w in weighted]
        return lambda: self.rng.choices(states, weights)[0]

    def chest(self, x, y, z, facing, loot, kind='chest'):
        state = f'{kind}[facing={facing}]' if kind == 'chest' else f'barrel[facing={facing},open=false]'
        self.set(x, y, z, state, {'id': f'minecraft:{kind}', 'LootTable': f'{MODID}:chests/{loot}'})

    def spawner(self, x, y, z, mob):
        self.set(x, y, z, 'spawner', {'id': 'minecraft:mob_spawner', 'Delay': Short(20),
                                      'SpawnData': {'entity': {'id': f'minecraft:{mob}'}},
                                      'SpawnPotentials': [{'weight': 1, 'data': {'entity': {'id': f'minecraft:{mob}'}}}],
                                      'MinSpawnDelay': Short(200), 'MaxSpawnDelay': Short(700), 'SpawnCount': Short(3),
                                      'MaxNearbyEntities': Short(5), 'RequiredPlayerRange': Short(14), 'SpawnRange': Short(4)})

    def sign(self, x, y, z, facing, lines, wall=True, color='black', glow=False):
        msgs = [json.dumps({'text': t}) for t in (list(lines) + ['', '', '', ''])[:4]]
        text = {'messages': msgs, 'color': color, 'has_glowing_text': Byte(1 if glow else 0)}
        state = f'dark_oak_wall_sign[facing={facing}]' if wall else 'dark_oak_sign[rotation=8]'
        self.set(x, y, z, state, {'id': 'minecraft:sign', 'front_text': text,
                                  'back_text': {'messages': [json.dumps({'text': ''})] * 4, 'color': 'black', 'has_glowing_text': Byte(0)},
                                  'is_waxed': Byte(1)})

    def to_nbt(self):
        palette, index = [], {}
        blocks = []
        for (x, y, z), (state, nbt) in sorted(self.blocks.items(), key=lambda kv: (kv[0][1], kv[0][2], kv[0][0])):
            if state not in index:
                index[state] = len(palette)
                name, props = parse_state(state)
                entry = {'Name': name}
                if props:
                    entry['Properties'] = dict(props)
                palette.append(entry)
            b = {'pos': [x, y, z], 'state': index[state]}
            if nbt:
                b['nbt'] = nbt
            blocks.append(b)
        return nbt_bytes({'DataVersion': DATA_VERSION, 'size': list(self.size), 'palette': palette, 'blocks': blocks,
                          'entities': []})


# ------------------------------------------------------------------------------------------------- designs
def barrel_loot(t, x, y, z, loot, facing='up'):
    t.set(x, y, z, f'barrel[facing={facing},open=false]', {'id': 'minecraft:barrel', 'LootTable': f'{MODID}:chests/{loot}'})


def gun_shop():
    """A small timber gun store, boarded up and overgrown: porch with a sign, counter, racks and a stash out back."""
    t = Tpl(11, 8, 10, 101)
    wall = t.mix(('spruce_planks', 8), ('stripped_spruce_log[axis=y]', 1), ('mossy_cobblestone', 1))
    # foundation and floor (y = 0 sits in the ground)
    t.fill(0, 0, 1, 10, 0, 9, t.mix(('cobblestone', 5), ('mossy_cobblestone', 2), ('stone_bricks', 3)))
    t.fill(1, 0, 2, 9, 0, 8, t.mix(('spruce_planks', 6), ('dark_oak_planks', 2), ('coarse_dirt', 1)))
    t.fill(1, 1, 2, 9, 4, 8, 'air')
    # walls (building is z = 1..9, porch at z = 0)
    for y in range(1, 5):
        for x in range(0, 11):
            t.set(x, y, 1, wall())
            t.set(x, y, 9, wall())
        for z in range(1, 10):
            t.set(0, y, z, wall())
            t.set(10, y, z, wall())
    for x, z in [(0, 1), (10, 1), (0, 9), (10, 9)]:
        t.fill(x, 1, z, x, 4, z, 'dark_oak_log[axis=y]')
    # porch: slab deck, posts, awning, shop sign
    t.fill(0, 0, 0, 10, 0, 0, 'spruce_slab[type=top]')
    t.fill(0, 1, 0, 10, 3, 0, 'air')
    for x in (0, 10):
        t.fill(x, 1, 0, x, 3, 0, 'spruce_fence[north=true,south=false,east=false,west=false]')
    t.fill(0, 4, 0, 10, 4, 0, 'dark_oak_slab[type=top]')
    t.sign(5, 3, 0, 'north', ['', 'GUN SHOP', '- CLOSED -', ''])
    # door and display windows
    t.set(5, 1, 1, 'spruce_door[facing=north,half=lower,hinge=left,open=false]')
    t.set(5, 2, 1, 'spruce_door[facing=north,half=upper,hinge=left,open=false]')
    for x in (2, 3, 7, 8):
        t.set(x, 2, 1, 'glass_pane[east=true,west=true]' if t.rng.random() < 0.7 else 'air')
    t.set(3, 2, 1, 'spruce_trapdoor[facing=north,half=top,open=true]')  # boarded up
    for z in (4, 6):
        t.set(0, 2, z, 'glass_pane[north=true,south=true]')
        t.set(10, 2, z, 'glass_pane[north=true,south=true]')
    # roof: dark oak gable with a few holes
    for x in range(0, 11):
        t.set(x, 5, 1, 'dark_oak_stairs[facing=south,half=bottom]')
        t.set(x, 5, 9, 'dark_oak_stairs[facing=north,half=bottom]')
        for z in range(2, 9):
            t.set(x, 5, z, 'dark_oak_planks')
        t.set(x, 6, 2, 'dark_oak_stairs[facing=south,half=bottom]')
        t.set(x, 6, 8, 'dark_oak_stairs[facing=north,half=bottom]')
        for z in range(3, 8):
            t.set(x, 6, z, 'dark_oak_slab[type=bottom]')
        if t.rng.random() < 0.15:
            t.set(x, 6, t.rng.randint(3, 7), 'air')
    # counter across the shop with a gap in the middle
    for x in range(1, 10):
        if x != 5:
            t.set(x, 1, 5, 'spruce_planks' if x in (1, 9) else 'spruce_stairs[facing=south,half=top]')
    t.set(5, 1, 5, 'spruce_trapdoor[facing=north,half=bottom,open=true]')
    t.set(2, 2, 5, 'lantern[hanging=false]')
    t.set(7, 2, 5, 'dark_oak_pressure_plate[powered=false]')
    # display racks in front of the counter
    for z in (2, 3):
        t.set(1, 1, z, 'spruce_slab[type=top]')
        t.set(9, 1, z, 'spruce_slab[type=top]')
        t.set(1, 2, z, 'spruce_trapdoor[facing=east,half=bottom,open=true]')
        t.set(9, 2, z, 'spruce_trapdoor[facing=west,half=bottom,open=true]')
    # behind the counter: stash, crates and the old gunsmith's bench
    t.chest(1, 1, 8, 'east', 'gun_shop')
    barrel_loot(t, 2, 1, 8, 'gun_shop_crate')
    barrel_loot(t, 9, 1, 7, 'gun_shop_crate')
    t.set(9, 1, 8, f'{MODID}:gunsmith_bench[facing=west]')
    t.set(5, 1, 8, 'barrel[facing=up,open=false]')
    t.set(5, 2, 8, 'barrel[facing=up,open=false]')
    t.set(4, 1, 8, 'barrel[facing=up,open=false]')
    # cobwebs and a hanging lantern
    for _ in range(6):
        t.set(t.rng.randint(1, 9), 4, t.rng.randint(2, 8), 'cobweb')
    t.set(5, 4, 4, 'lantern[hanging=true]')
    return t


def military_bunker():
    """A sunken concrete bunker: a trench and stairs down to a blast door, bunks, an armoury and a map desk."""
    t = Tpl(13, 7, 14, 202)
    conc = t.mix(('gray_concrete', 6), ('light_gray_concrete', 2), ('cracked_stone_bricks', 1), ('andesite', 1))
    # body: z = 3..13, floor y = 0, interior y = 1..3, roof y = 4, sandbags y = 5 (ground level is y = 3)
    t.fill(0, 0, 3, 12, 4, 13, conc)
    t.fill(1, 1, 4, 11, 3, 12, 'air')
    t.fill(1, 0, 4, 11, 0, 12, t.mix(('polished_andesite', 5), ('gray_concrete', 2)))
    t.fill(0, 4, 3, 12, 4, 13, t.mix(('smooth_stone', 6), ('stone_bricks', 2)))
    for x in range(0, 13):
        for z in range(3, 14):
            if (x in (0, 12) or z in (3, 13)) and t.rng.random() < 0.85:
                t.set(x, 5, z, t.rng.choice(['mud_bricks', 'packed_mud', 'mud_brick_slab[type=bottom]']))
    # trench and stairs down to the door (z = 0..2)
    t.fill(4, 0, 0, 8, 3, 2, t.mix(('stone_bricks', 3), ('mossy_stone_bricks', 1), ('packed_mud', 1)))
    t.fill(5, 0, 0, 7, 6, 2, 'air')
    t.fill(5, 2, 0, 7, 2, 0, 'stone_brick_stairs[facing=north,half=bottom]')
    t.fill(5, 1, 0, 7, 1, 0, 'stone_bricks')
    t.fill(5, 1, 1, 7, 1, 1, 'stone_brick_stairs[facing=north,half=bottom]')
    t.fill(5, 0, 1, 7, 0, 2, 'polished_andesite')
    t.fill(4, 4, 0, 4, 4, 2, 'mud_brick_slab[type=bottom]')
    t.fill(8, 4, 0, 8, 4, 2, 'mud_brick_slab[type=bottom]')
    t.set(6, 1, 3, 'iron_door[facing=north,half=lower,hinge=left,open=true]')
    t.set(6, 2, 3, 'iron_door[facing=north,half=upper,hinge=left,open=true]')
    t.set(6, 3, 3, 'chiseled_stone_bricks')
    # firing slits just above ground level
    for x in (2, 3, 9, 10):
        t.set(x, 3, 3, 'iron_bars[east=true,west=true]')
    for z in (6, 10):
        t.set(0, 3, z, 'iron_bars[north=true,south=true]')
        t.set(12, 3, z, 'iron_bars[north=true,south=true]')
    # bunks on the west wall
    for z in (5, 8):
        t.set(1, 1, z, 'green_bed[facing=north,part=head,occupied=false]')
        t.set(1, 1, z + 1, 'green_bed[facing=north,part=foot,occupied=false]')
    t.set(1, 1, 11, 'barrel[facing=up,open=false]')
    # armoury on the east wall
    t.chest(11, 1, 5, 'west', 'military_bunker')
    t.chest(11, 1, 6, 'west', 'military_armory')
    barrel_loot(t, 11, 1, 8, 'ammo_crate')
    barrel_loot(t, 11, 1, 9, 'ammo_crate', 'west')
    t.set(11, 2, 8, 'barrel[facing=up,open=false]')
    t.set(11, 1, 12, 'stonecutter[facing=west]')
    # map desk at the back
    t.set(5, 1, 12, f'{MODID}:drafting_table[facing=north]')
    t.set(6, 1, 12, 'spruce_slab[type=top]')
    t.set(7, 1, 12, 'spruce_slab[type=top]')
    t.set(6, 2, 12, 'lantern[hanging=false]')
    t.set(7, 2, 12, 'redstone_lamp[lit=false]')
    t.sign(6, 3, 12, 'north', ['RESTRICTED', 'AREA', '', 'Unit 7'], color='red')
    for x, z in [(3, 6), (9, 6), (3, 10), (9, 10)]:
        t.set(x, 3, z, 'lantern[hanging=true]')
    for _ in range(4):
        t.set(t.rng.randint(2, 10), 3, t.rng.randint(4, 12), 'cobweb')
    return t


def smuggler_camp():
    """A jungle stilt platform: a canvas tent, crates of contraband and a lookout campfire."""
    t = Tpl(13, 11, 13, 303)
    for x in (1, 6, 11):
        for z in (1, 6, 11):
            t.fill(x, 0, z, x, 2, z, 'jungle_log[axis=y]')
    t.fill(0, 3, 0, 12, 3, 12, t.mix(('jungle_planks', 8), ('stripped_jungle_log[axis=x]', 1)))
    for x in range(0, 13):
        for z in range(0, 13):
            if (x in (0, 12) or z in (0, 12)) and not (z == 0 and x == 6):
                t.set(x, 4, z, 'jungle_fence[north=false,south=false,east=false,west=false]')
    # scaffolding ladder up the front
    for y in range(0, 4):
        t.set(6, y, 0, 'scaffolding[distance=0,bottom=false,waterlogged=false]')
    # A-frame tent, green and brown canvas
    for z in range(5, 12):
        for x in range(1, 12):
            d = abs(x - 6)
            h = 4 + (5 - d)
            col = 'green_wool' if z % 2 == 0 else 'lime_wool'
            if d == 5:
                t.set(x, 4, z, col)
                continue
            t.set(x, h, z, col)
            for y in range(4, h):
                t.set(x, y, z, 'brown_wool' if z == 11 else 'air')
    # contraband inside the tent
    t.chest(3, 4, 10, 'south', 'smuggler_camp')
    t.chest(9, 4, 10, 'south', 'smuggler_camp')
    barrel_loot(t, 4, 4, 10, 'ammo_crate')
    barrel_loot(t, 8, 4, 10, 'ammo_crate')
    t.set(4, 5, 10, 'barrel[facing=up,open=false]')
    t.set(6, 4, 8, 'lantern[hanging=false]')
    # open deck: crates, a campfire on stone, lantern posts
    t.set(2, 4, 2, 'barrel[facing=up,open=false]')
    t.set(3, 4, 2, 'barrel[facing=up,open=false]')
    t.set(2, 5, 2, 'barrel[facing=up,open=false]')
    t.set(9, 3, 2, 'stone')
    t.set(9, 4, 2, 'campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]')
    t.set(10, 4, 3, 'jungle_slab[type=bottom,waterlogged=false]')
    t.set(8, 4, 3, 'jungle_slab[type=bottom,waterlogged=false]')
    for x, z in [(1, 1), (11, 1)]:
        t.set(x, 5, z, 'jungle_fence[north=false,south=false,east=false,west=false]')
        t.set(x, 6, z, 'lantern[hanging=false]')
    return t


def nether_forge():
    """A ruined blackstone forge: lava channels, a blaze spawner and a stash of fire weapons."""
    t = Tpl(13, 9, 13, 404)
    brick = t.mix(('polished_blackstone_bricks', 6), ('cracked_polished_blackstone_bricks', 3), ('gilded_blackstone', 1))
    t.fill(0, 0, 0, 12, 0, 12, t.mix(('polished_blackstone', 4), ('blackstone', 3), ('magma_block', 1)))
    t.fill(1, 1, 1, 11, 7, 11, 'air')
    for y in range(1, 7):
        for i in range(0, 13):
            for (x, z) in [(i, 0), (i, 12), (0, i), (12, i)]:
                t.set(x, y, z, 'air' if y > 4 and t.rng.random() < 0.35 else brick())
    for x, z in [(0, 0), (12, 0), (0, 12), (12, 12)]:
        t.fill(x, 1, z, x, 7, z, 'nether_bricks')
        t.set(x, 8, z, 'nether_brick_fence[north=false,south=false,east=false,west=false,waterlogged=false]')
    # entrance arch
    t.fill(5, 1, 0, 7, 3, 0, 'air')
    t.set(5, 4, 0, 'polished_blackstone_brick_stairs[facing=east,half=top,shape=straight,waterlogged=false]')
    t.set(7, 4, 0, 'polished_blackstone_brick_stairs[facing=west,half=top,shape=straight,waterlogged=false]')
    t.set(6, 4, 0, 'chiseled_polished_blackstone')
    # lava channels framed in basalt
    for x in range(2, 11):
        for z in (2, 4, 8, 10):
            t.set(x, 0, z, 'polished_basalt[axis=x]')
        # a walkway runs down the middle (x = 5..7) from the door to the hearth
        lava = 'polished_blackstone_bricks' if 5 <= x <= 7 else 'lava[level=0]'
        t.set(x, 0, 3, lava)
        t.set(x, 0, 9, lava)
    # the great hearth at the back, with an Arms Foundry built in
    t.fill(4, 1, 11, 8, 4, 11, 'nether_bricks')
    t.set(6, 1, 11, f'{MODID}:arms_foundry[facing=south,lit=false]')
    t.set(5, 1, 11, 'blast_furnace[facing=south,lit=false]')
    t.set(7, 1, 11, 'blast_furnace[facing=south,lit=false]')
    t.fill(5, 5, 11, 7, 7, 11, 'nether_bricks')
    t.set(6, 8, 11, 'nether_brick_fence[north=false,south=false,east=false,west=false,waterlogged=false]')
    # blaze spawner on a plinth
    t.set(6, 1, 6, 'chiseled_polished_blackstone')
    t.spawner(6, 2, 6, 'blaze')
    # loot
    t.chest(2, 1, 11, 'north', 'nether_forge')
    t.chest(10, 1, 11, 'north', 'nether_forge')
    barrel_loot(t, 1, 1, 1, 'nether_forge_supplies')
    barrel_loot(t, 11, 1, 1, 'nether_forge_supplies')
    t.set(2, 1, 6, 'anvil[facing=north]')
    t.set(10, 1, 6, 'smithing_table')
    # roof beams with soul lanterns on chains
    for x in (3, 9):
        t.fill(x, 7, 1, x, 7, 11, 'nether_bricks')
        for z in (4, 8):
            t.set(x, 6, z, 'chain[axis=y,waterlogged=false]')
            t.set(x, 5, z, 'soul_lantern[hanging=true,waterlogged=false]')
    return t


def frozen_outpost():
    """A snowed-in research hut with a radio mast and a cryo lab."""
    t = Tpl(11, 11, 9, 505)
    t.fill(0, 0, 0, 10, 0, 8, t.mix(('stone_bricks', 4), ('packed_ice', 2), ('snow_block', 1)))
    wall = t.mix(('spruce_planks', 6), ('stripped_spruce_log[axis=y]', 1), ('packed_ice', 1))
    t.fill(0, 1, 0, 10, 4, 8, wall)
    t.fill(1, 1, 1, 9, 3, 7, 'air')
    t.fill(1, 0, 1, 9, 0, 7, t.mix(('spruce_planks', 4), ('white_wool', 1)))
    for x, z in [(0, 0), (10, 0), (0, 8), (10, 8)]:
        t.fill(x, 1, z, x, 4, z, 'spruce_log[axis=y]')
    t.set(5, 1, 0, 'spruce_door[facing=north,half=lower,hinge=left,open=false]')
    t.set(5, 2, 0, 'spruce_door[facing=north,half=upper,hinge=left,open=false]')
    for x in (2, 8):
        t.set(x, 2, 0, 'light_blue_stained_glass_pane[east=true,west=true]')
    for z in (3, 5):
        t.set(0, 2, z, 'light_blue_stained_glass_pane[north=true,south=true]')
        t.set(10, 2, z, 'light_blue_stained_glass_pane[north=true,south=true]')
    t.fill(0, 4, 0, 10, 4, 8, 'spruce_slab[type=top]')
    for x in range(0, 11):
        for z in range(0, 9):
            t.set(x, 5, z, f'snow[layers={t.rng.choice([1, 2, 2, 3])}]')
    # radio mast
    t.fill(9, 5, 7, 9, 9, 7, 'iron_bars[north=false,south=false,east=false,west=false,waterlogged=false]')
    t.set(9, 10, 7, 'lightning_rod[facing=up,powered=false,waterlogged=false]')
    # cryo lab
    t.chest(1, 1, 7, 'east', 'frozen_outpost')
    t.chest(9, 1, 7, 'west', 'frozen_outpost')
    barrel_loot(t, 1, 1, 1, 'ammo_crate')
    t.fill(3, 1, 7, 7, 1, 7, 'blue_ice')
    t.set(5, 2, 7, 'brewing_stand[has_bottle_0=false,has_bottle_1=false,has_bottle_2=false]')
    t.set(4, 2, 7, 'lantern[hanging=false]')
    t.set(9, 1, 1, f'{MODID}:drafting_table[facing=west]')
    t.set(5, 3, 4, 'lantern[hanging=true]')
    t.sign(5, 3, 1, 'south', ['CRYO LAB', '', 'Keep frozen', ''], color='blue')
    return t


def arms_vault():
    """A reinforced underground vault: armoury cells around a sealed strongroom. Zombie guards."""
    t = Tpl(15, 7, 15, 606)
    shell = t.mix(('deepslate_tiles', 5), ('cracked_deepslate_tiles', 2), ('polished_deepslate', 2))
    t.fill(0, 0, 0, 14, 6, 14, shell)
    t.fill(1, 1, 1, 13, 5, 13, 'air')
    t.fill(1, 0, 1, 13, 0, 13, t.mix(('polished_deepslate', 4), ('deepslate_bricks', 2)))
    # strongroom
    t.fill(5, 1, 5, 9, 4, 9, 'polished_deepslate')
    t.fill(6, 1, 6, 8, 3, 8, 'air')
    t.set(7, 1, 5, 'iron_door[facing=north,half=lower,hinge=left,open=false,powered=false]')
    t.set(7, 2, 5, 'iron_door[facing=north,half=upper,hinge=left,open=false,powered=false]')
    t.set(6, 2, 4, 'stone_button[face=wall,facing=north,powered=false]')
    t.set(7, 3, 5, 'chiseled_deepslate')
    t.chest(7, 1, 8, 'north', 'arms_vault')
    t.chest(6, 1, 8, 'north', 'arms_vault_armory')
    t.chest(8, 1, 8, 'north', 'arms_vault_armory')
    t.set(7, 3, 7, 'lantern[hanging=true]')
    t.sign(7, 3, 4, 'north', ['PROPERTY OF', 'TYCOON ARMS', 'Authorised', 'personnel only'], color='white', glow=True)
    # four armoury cells with iron-bar fronts, an ammo crate in each
    for (x1, x2) in [(1, 3), (11, 13)]:
        for (z1, z2) in [(1, 3), (11, 13)]:
            front = z2 + 1 if z1 == 1 else z1 - 1
            for y in range(1, 4):
                for x in range(x1, x2 + 1):
                    t.set(x, y, front, 'iron_bars[east=true,west=true,north=false,south=false,waterlogged=false]')
            barrel_loot(t, (x1 + x2) // 2, 1, (z1 + z2) // 2, 'ammo_crate')
    t.spawner(3, 1, 7, 'zombie')
    t.spawner(11, 1, 7, 'zombie')
    for x, z in [(4, 4), (10, 4), (4, 10), (10, 10)]:
        t.set(x, 5, z, 'lantern[hanging=true,waterlogged=false]')
    return t


# id: (name, where (guide), best loot (guide), builder, biomes, step, start height, terrain, heightmap?, spacing, separation, salt)
STRUCTURES = OrderedDict([
    ('gun_shop', ('Abandoned Gun Shop', 'Plains, forests, savanna, taiga, meadows',
                  'Scrap and Standard blueprints, parts, ammo, cash', gun_shop,
                  ['minecraft:plains', 'minecraft:sunflower_plains', 'minecraft:meadow', 'minecraft:forest', 'minecraft:birch_forest',
                   'minecraft:flower_forest', 'minecraft:savanna', 'minecraft:taiga', 'minecraft:cherry_grove'],
                  'surface_structures', {'absolute': -1}, 'beard_thin', True, 30, 10, 87120351)),
    ('military_bunker', ('Military Bunker', 'Deserts, badlands, savanna, plains, snowy plains, taiga, windswept hills',
                         'Standard and Military-Grade blueprints, military parts, tactical armour, grenades, Vault Maps',
                         military_bunker,
                         ['minecraft:desert', 'minecraft:badlands', 'minecraft:wooded_badlands', 'minecraft:eroded_badlands',
                          'minecraft:savanna', 'minecraft:savanna_plateau', 'minecraft:plains', 'minecraft:snowy_plains',
                          'minecraft:taiga', 'minecraft:windswept_hills'],
                                'surface_structures', {'absolute': -3}, 'none', True, 34, 12, 87120352)),
    ('smuggler_camp', ('Smuggler Camp', 'Jungles', 'Military-Grade and Tycoon Arms blueprints, Chlorophyte, cash', smuggler_camp,
                       ['#minecraft:is_jungle'], 'surface_structures', {'absolute': 0}, 'beard_thin', True, 28, 9, 87120353)),
    ('nether_forge', ('Blaze Forge', 'The Nether', 'Elemental Arms blueprints, Blaze parts, incendiary grenades, an Arms Foundry',
                      nether_forge,
                      ['minecraft:nether_wastes', 'minecraft:basalt_deltas', 'minecraft:soul_sand_valley', 'minecraft:crimson_forest',
                       'minecraft:warped_forest'],
                      'surface_structures', {'type': 'minecraft:uniform', 'min_inclusive': {'absolute': 34},
                                             'max_inclusive': {'absolute': 76}}, 'beard_box', False, 24, 8, 87120354)),
    ('frozen_outpost', ('Frozen Outpost', 'Snowy plains, snowy taiga, ice spikes, groves, snowy slopes',
                        'Cryo parts, Glacier and Avalanche blueprints, cryo grenades', frozen_outpost,
                        ['minecraft:snowy_plains', 'minecraft:snowy_taiga', 'minecraft:ice_spikes', 'minecraft:grove',
                         'minecraft:snowy_slopes'],
                        'surface_structures', {'absolute': -1}, 'beard_thin', True, 32, 11, 87120355)),
    ('arms_vault', ('Lost Arms Vault', 'Underground, anywhere in the Overworld (follow a Vault Map from a bunker)',
                    'Elite and Legendary blueprints, Legendary Cores, elite parts, heavy tactical armour, bricks of cash', arms_vault,
                    ['#minecraft:is_overworld'],
                    'underground_structures', {'type': 'minecraft:uniform', 'min_inclusive': {'absolute': -24},
                                               'max_inclusive': {'absolute': 16}}, 'beard_box', False, 44, 16, 87120356)),
])


def write(res_dir, write_json):
    data = os.path.join(res_dir, 'data', MODID)
    sdir = os.path.join(data, 'structures')
    os.makedirs(sdir, exist_ok=True)
    for sid, (_name, _where, _loot, builder, biomes, step, height, terrain, project, spacing, sep, salt) in STRUCTURES.items():
        tpl = builder()
        with open(os.path.join(sdir, f'{sid}.nbt'), 'wb') as f:
            f.write(tpl.to_nbt())
        s = OrderedDict([('type', 'minecraft:jigsaw'), ('biomes', f'#{MODID}:has_structure/{sid}'), ('step', step),
                         ('spawn_overrides', {}), ('terrain_adaptation', terrain), ('start_pool', f'{MODID}:{sid}/start'),
                         ('size', 1), ('start_height', height)])
        if project:
            s['project_start_to_heightmap'] = 'WORLD_SURFACE_WG'
        s['max_distance_from_center'] = 80
        s['use_expansion_hack'] = False
        write_json(os.path.join(data, f'worldgen/structure/{sid}.json'), s)
        write_json(os.path.join(data, f'worldgen/template_pool/{sid}/start.json'), OrderedDict([
            ('fallback', 'minecraft:empty'),
            ('elements', [OrderedDict([('weight', 1), ('element', OrderedDict([
                ('element_type', 'minecraft:single_pool_element'), ('location', f'{MODID}:{sid}'),
                ('processors', 'minecraft:empty'), ('projection', 'rigid')]))])])]))
        write_json(os.path.join(data, f'worldgen/structure_set/{sid}.json'), OrderedDict([
            ('structures', [OrderedDict([('structure', f'{MODID}:{sid}'), ('weight', 1)])]),
            ('placement', OrderedDict([('type', 'minecraft:random_spread'), ('salt', salt), ('spacing', spacing), ('separation', sep)]))]))
        write_json(os.path.join(data, f'tags/worldgen/biome/has_structure/{sid}.json'), {'replace': False, 'values': biomes})
    write_json(os.path.join(data, 'tags/worldgen/structure/on_vault_maps.json'), {'replace': False, 'values': [f'{MODID}:arms_vault']})
