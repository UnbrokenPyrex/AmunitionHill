"""Mana crystals and ranked mana stones: words (merged into en_us.json), models, blockstates, loot, tags, recipes (Dusk
Legion's own and, with TaCZ Tycoon, Tycoon's), market prices and orders, and their art (mana_art.py).

Run from dusklegion/tools (dl_assets.py runs it last)."""
import json
import os

import mana_art

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, '..', 'src', 'main', 'resources')
ASSETS = os.path.join(RES, 'assets', 'dusklegion')
DATA = os.path.join(RES, 'data', 'dusklegion')
TYCOON = {'type': 'forge:mod_loaded', 'modid': 'tacztycoon'}

STONES = ['pale_core', 'amber_core', 'crimson_core', 'violet_core', 'black_core', 'sovereign_core']

WORDS = {
    'item.dusklegion.sovereign_core': 'S-Rank Mana Stone',
    'item.dusklegion.sovereign_core.tip': 'Left only by the masters of Black gates (now and then a Violet one).',
    'item.dusklegion.mana_crystal': 'Mana Crystal',
    'item.dusklegion.mana_crystal.desc': 'Mined from the clusters that grow in the gates. Use it for a little Umbra, or on a '
                                         'wounded shadow to mend it; it burns long in a furnace or a Tycoon generator; it goes into '
                                         'runes, elixirs, blades and Tycoon gear.',
    'block.dusklegion.mana_crystal_cluster': 'Mana Crystal Cluster',
    'block.dusklegion.mana_crystal_cluster.desc': 'Grows on a gate\'s walls, floors and roofs: the one thing in a dungeon a '
                                                  'pickaxe can take. More of it the higher the gate\'s rank.',
    'block.dusklegion.mana_crystal_block': 'Block of Mana Crystal',
    'block.dusklegion.mana_crystal_block.desc': 'Nine crystals pressed together. It glows, and burns for a long time.',
    'item.dusklegion.mana_elixir': 'Mana Elixir',
    'item.dusklegion.mana_elixir.desc': 'Fills your Umbra, and mends and steadies you for a few seconds; your shadows within 24 '
                                        'blocks drink with you.',
    'item.dusklegion.rune_of_insight': 'Rune of Insight',
    'item.dusklegion.rune_of_insight.desc': 'Hold use to break it: one free stat point.',
    'item.dusklegion.rune_of_ascension': 'Rune of Ascension',
    'item.dusklegion.rune_of_ascension.desc': 'Hold use to break it: three free stat points, and your Umbra filled.',
    'item.dusklegion.crystal_dagger': 'Crystal Dagger',
    'item.dusklegion.crystal_dagger.desc': 'Quick and light: a shard of mana crystal around an E-rank stone.',
    'item.dusklegion.hunters_blade': "Hunter's Blade",
    'item.dusklegion.hunters_blade.desc': 'Grown from mana crystal around a B-rank stone: as good as diamond, better in a gate.',
    'item.dusklegion.sovereign_blade': 'Sovereign Blade',
    'item.dusklegion.sovereign_blade.desc': 'An S-rank stone set in a blade of crystal: beyond netherite, and it will not burn.',
    'item.dusklegion.mana_blade.bonus': '+%s damage to what comes out of the gates',
    'message.dusklegion.stone_absorbed': 'You draw in the %s-rank stone\'s mana: +%s experience, +%s Umbra',
    'message.dusklegion.rune_used': 'The rune breaks: +%s stat points',
    'item.dusklegion.mana_core.feed': 'Or use it on one of your shadows: +%s kills toward its next rank',
    'message.dusklegion.crystal_mend': '%s drinks in the crystal\'s mana and mends',
    'message.dusklegion.crystal_whole': '%s is unhurt: the crystal has nothing to mend',
    'message.dusklegion.elixir_shared': 'Your legion drinks with you: %s shadows mended',
    'message.dusklegion.tempered': '%s of your shadows come away from the gate tempered: +%s kills each toward their next rank',
    'system.dusklegion.head.record': 'GATE RECORD',
    'system.dusklegion.record': 'A new kind of gate is recorded:',
    'system.dusklegion.record_count': '%s of %s kinds of gate cleared',
    'system.dusklegion.record_bonus': 'First clear: its experience counts twice',
    'system.dusklegion.horde_seal': 'A horde comes at dusk. Every gate seals in %s seconds; whoever is still inside is set down beside it.',
    'guide.dusklegion.war.head': 'One War (with TaCZ Tycoon)',
    'guide.dusklegion.war': 'With TaCZ Tycoon the hunt and the war are one. Gate masters and lieutenants pay bounties into your '
                            'account, and the System\'s daily quest pays too, more at a higher hunter rank. Hand a shadow a '
                            'TaCZ gun and it fights with it (a Gatebane book on that gun works for it as for you). Your '
                            'shadows\' kills of the armed dead pay you, and those dead carry low mana stones. Your own gear '
                            'never turns on your legion: mines, claymores, wire, strikes, spotlights, turrets, grenades and gun '
                            'elements all spare it, and the shadows leave the shopkeepers be. The gates keep to the war: none '
                            'opens on a horde day, during a wave or the final siege, and on a horde day every gate seals at '
                            'dusk (a minute\'s warning) so the horde finds you outside. In a horde the legion holds the line: '
                            'its challenges and war-cries reach half as far again. Mana crystals fuel the generators and go '
                            'into Mana Grenades (which mend your shadows) and gun parts; stones into chips and Legendary Cores.',
    'guide.dusklegion.mana.head': 'Mana Stones and Crystals',
    'guide.dusklegion.mana': 'What falls in a gate leaves a mana stone of its gate\'s rank: E from Pale gates, D Amber, C Crimson, '
                             'B Violet, A Black, and the S-rank stone only from the masters of Black gates (now and then a '
                             'Violet one). Lieutenants and masters leave several; TaCZ Tycoon\'s armed dead carry low stones '
                             'too (killed by you or your shadows). Hold use on a stone to draw its mana in (Umbra and '
                             'experience), use it on one of your shadows to feed it (kills toward its next rank: 2 for an E '
                             'stone up to 150 for an S), or keep it: the market buys them. Mana crystals grow in clusters on '
                             'the gates\' walls, floors and roofs, more the higher the rank, and are the one thing there a '
                             'pickaxe can take; one crushed over a wounded shadow mends it. From stones and crystals: Mana '
                             'Elixirs (your shadows nearby drink with you), Runes of Insight (+1 stat point) and Ascension (+3), '
                             'crystal blades that cut harder into gate creatures, and, with TaCZ Tycoon, Mana Grenades, Gatebane '
                             'books for guns (from the Arms Fabricator), optic lenses, machine chips and legendary cores. '
                             'Crystals also fuel furnaces and Tycoon generators. Every gate cleared tempers the shadows you '
                             'have out (kills toward their rank, more for a higher gate), and the first clear of each of the '
                             'twenty-five kinds is recorded and worth its experience twice.',
}


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write('\n')


def lang():
    path = os.path.join(ASSETS, 'lang', 'en_us.json')
    with open(path) as f:
        cur = json.load(f)
    cur.update(WORDS)
    with open(path, 'w') as f:
        json.dump(dict(sorted(cur.items())), f, indent=2, ensure_ascii=False)
        f.write('\n')


def models():
    for name in STONES + ['mana_crystal', 'mana_elixir', 'rune_of_insight', 'rune_of_ascension']:
        write(os.path.join(ASSETS, 'models', 'item', name + '.json'),
              {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'dusklegion:item/' + name}})
    for name in ('crystal_dagger', 'hunters_blade', 'sovereign_blade'):
        write(os.path.join(ASSETS, 'models', 'item', name + '.json'),
              {'parent': 'minecraft:item/handheld', 'textures': {'layer0': 'dusklegion:item/' + name}})
    # the cluster: a cross of its sprite, turned to grow out of whatever it is on
    write(os.path.join(ASSETS, 'models', 'block', 'mana_crystal_cluster.json'),
          {'parent': 'minecraft:block/cross', 'render_type': 'minecraft:cutout', 'textures': {'cross': 'dusklegion:block/mana_crystal_cluster'}})
    write(os.path.join(ASSETS, 'models', 'item', 'mana_crystal_cluster.json'),
          {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'dusklegion:block/mana_crystal_cluster'}})
    rot = {'up': {}, 'down': {'x': 180}, 'north': {'x': 90}, 'south': {'x': 90, 'y': 180}, 'west': {'x': 90, 'y': 270},
           'east': {'x': 90, 'y': 90}}
    write(os.path.join(ASSETS, 'blockstates', 'mana_crystal_cluster.json'), {'variants': {
        f'facing={f}': dict({'model': 'dusklegion:block/mana_crystal_cluster'}, **r) for f, r in rot.items()}})
    write(os.path.join(ASSETS, 'models', 'block', 'mana_crystal_block.json'),
          {'parent': 'minecraft:block/cube_all', 'textures': {'all': 'dusklegion:block/mana_crystal_block'}})
    write(os.path.join(ASSETS, 'models', 'item', 'mana_crystal_block.json'), {'parent': 'dusklegion:block/mana_crystal_block'})
    write(os.path.join(ASSETS, 'blockstates', 'mana_crystal_block.json'), {'variants': {'': {'model': 'dusklegion:block/mana_crystal_block'}}})


def loot():
    silk = {'condition': 'minecraft:match_tool', 'predicate': {'enchantments': [{'enchantment': 'minecraft:silk_touch', 'levels': {'min': 1}}]}}
    write(os.path.join(DATA, 'loot_tables', 'blocks', 'mana_crystal_cluster.json'), {'type': 'minecraft:block', 'pools': [{
        'rolls': 1, 'entries': [{'type': 'minecraft:alternatives', 'children': [
            {'type': 'minecraft:item', 'name': 'dusklegion:mana_crystal_cluster', 'conditions': [silk]},
            {'type': 'minecraft:item', 'name': 'dusklegion:mana_crystal', 'functions': [
                {'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': 2, 'max': 4}},
                {'function': 'minecraft:apply_bonus', 'enchantment': 'minecraft:fortune', 'formula': 'minecraft:ore_drops'}]}]}]}]})
    write(os.path.join(DATA, 'loot_tables', 'blocks', 'mana_crystal_block.json'), {'type': 'minecraft:block', 'pools': [{
        'rolls': 1, 'conditions': [{'condition': 'minecraft:survives_explosion'}],
        'entries': [{'type': 'minecraft:item', 'name': 'dusklegion:mana_crystal_block'}]}]})


def tags():
    root = os.path.join(RES, 'data')
    write(os.path.join(root, 'minecraft', 'tags', 'blocks', 'mineable', 'pickaxe.json'),
          {'replace': False, 'values': ['dusklegion:mana_crystal_cluster', 'dusklegion:mana_crystal_block']})
    write(os.path.join(DATA, 'tags', 'blocks', 'gate_minable.json'), {'replace': False, 'values': ['dusklegion:mana_crystal_cluster']})
    write(os.path.join(DATA, 'tags', 'items', 'mana_stones.json'), {'replace': False, 'values': ['dusklegion:' + s for s in STONES]})
    write(os.path.join(root, 'forge', 'tags', 'items', 'gems', 'mana.json'), {'replace': False, 'values': ['dusklegion:mana_crystal']})
    write(os.path.join(root, 'forge', 'tags', 'items', 'gems.json'), {'replace': False, 'values': ['dusklegion:mana_crystal']})
    write(os.path.join(root, 'forge', 'tags', 'items', 'storage_blocks', 'mana.json'), {'replace': False, 'values': ['dusklegion:mana_crystal_block']})


def I(i):
    return {'item': i}


def shaped(name, pattern, key, result, count=1, cond=None):
    obj = {}
    if cond:
        obj['conditions'] = cond
    obj.update({'type': 'minecraft:crafting_shaped', 'pattern': pattern, 'key': {k: I(v) for k, v in key.items()},
                'result': {'item': result, 'count': count}})
    write(os.path.join(DATA, 'recipes', name + '.json'), obj)


def shapeless(name, items, result, count=1, cond=None):
    obj = {}
    if cond:
        obj['conditions'] = cond
    obj.update({'type': 'minecraft:crafting_shapeless', 'ingredients': [I(i) for i in items], 'result': {'item': result, 'count': count}})
    write(os.path.join(DATA, 'recipes', name + '.json'), obj)


def recipes():
    C, B = 'dusklegion:mana_crystal', 'dusklegion:mana_crystal_block'
    shaped('mana_crystal_block', ['CCC', 'CCC', 'CCC'], {'C': C}, B)
    shapeless('mana_crystal_from_block', [B], C, 9)
    shapeless('mana_elixir', ['minecraft:glass_bottle', C, C, C, 'dusklegion:amber_core'], 'dusklegion:mana_elixir')
    shaped('rune_of_insight', ['XCX', 'CSC', 'XCX'], {'X': 'dusklegion:crimson_core', 'C': C, 'S': 'minecraft:smooth_stone'},
           'dusklegion:rune_of_insight')
    shaped('rune_of_ascension', ['BAB', 'AZA', 'BAB'], {'B': B, 'A': 'dusklegion:black_core', 'Z': 'dusklegion:sovereign_core'},
           'dusklegion:rune_of_ascension')
    shaped('crystal_dagger', ['C', 'E', 'S'], {'C': C, 'E': 'dusklegion:pale_core', 'S': 'minecraft:stick'}, 'dusklegion:crystal_dagger')
    shaped('hunters_blade', ['K', 'X', 'S'], {'K': B, 'X': 'dusklegion:violet_core', 'S': 'minecraft:stick'}, 'dusklegion:hunters_blade')
    shaped('sovereign_blade', [' K ', 'KZK', ' R '], {'K': B, 'Z': 'dusklegion:sovereign_core', 'R': 'minecraft:blaze_rod'},
           'dusklegion:sovereign_blade')
    # with TaCZ Tycoon: its gear from the gates' crystals and stones (the Mana Grenade and Gatebane books are Tycoon's own)
    shaped('compat/optic_lens_from_crystal', [' G ', 'GCG', ' G '], {'G': 'minecraft:glass', 'C': C}, 'tacztycoon:optic_lens', 3, [TYCOON])
    shaped('compat/overclock_chip_from_stones', ['RCR', 'CXC', 'RCR'], {'R': 'minecraft:redstone', 'C': C, 'X': 'dusklegion:violet_core'},
           'tacztycoon:overclock_chip', 1, [TYCOON])
    shaped('compat/efficiency_chip_from_stones', ['GCG', 'CXC', 'GCG'], {'G': 'minecraft:gold_nugget', 'C': C, 'X': 'dusklegion:amber_core'},
           'tacztycoon:efficiency_chip', 1, [TYCOON])
    shapeless('compat/legendary_cores_from_s_stone', ['dusklegion:sovereign_core'], 'tacztycoon:legendary_core', 2, [TYCOON])


def market():
    write(os.path.join(DATA, 'tycoon_prices', 'mana_crystals.json'), {'replace': False, 'entries': [
        {'item': 'dusklegion:mana_crystal', 'price': 12}, {'item': 'dusklegion:mana_crystal_block', 'price': 108},
        {'item': 'dusklegion:mana_crystal_cluster', 'price': 30}, {'item': 'dusklegion:sovereign_core', 'price': 6000}]})
    write(os.path.join(DATA, 'tycoon_orders', 'mana_crystals.json'), {'orders': [
        {'item': 'dusklegion:mana_crystal', 'min': 8, 'max': 32, 'weight': 5},
        {'item': 'dusklegion:mana_crystal_block', 'min': 1, 'max': 4, 'rank': 2, 'weight': 2}]})


def main():
    lang()
    models()
    loot()
    tags()
    recipes()
    market()
    mana_art.write(ASSETS)
    print('mana crystals and stones: words, models, blockstates, loot, tags, recipes, market, art')


if __name__ == '__main__':
    main()
