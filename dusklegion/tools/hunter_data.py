"""The hunter's kit and the bridge to TaCZ Tycoon: mana cores, the Return Shard, the Hunter's Draught, the Gate Compass
(textures, models, names), the advancements the Tycoon quest book follows, and the data TaCZ Tycoon reads from any mod
(prices, a shop tab, traders' orders, a quest chapter), plus a gate-forged recipe that only loads beside Tycoon.
Run from dusklegion/: python3 tools/hunter_data.py"""
import json, os, math
import numpy as np
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources')
ASSETS = os.path.join(ROOT, 'assets', 'dusklegion')
DATA = os.path.join(ROOT, 'data', 'dusklegion')
TIERS = [('pale', (216, 226, 238)), ('amber', (240, 176, 74)), ('crimson', (224, 68, 58)), ('violet', (176, 112, 255)), ('black', (138, 92, 255))]
TIER_NAMES = {'pale': 'Pale', 'amber': 'Amber', 'crimson': 'Crimson', 'violet': 'Violet', 'black': 'Black'}


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        json.dump(obj, f, indent=2)
        f.write('\n')


def shade(c, k):
    return tuple(int(max(0, min(255, v * k))) for v in c)


def core(rgb, dark=False):
    """A faceted gem: a diamond outline, a light upper-left face, a dark lower-right, a bright glint."""
    img = np.zeros((16, 16, 4), np.uint8)
    cx, cy = 7.5, 7.5
    for y in range(16):
        for x in range(16):
            d = abs(x - cx) / 6.2 + abs(y - cy) / 7.2
            if d > 1.0:
                continue
            edge = d > 0.82
            up = (x - cx) + (y - cy) < 0
            k = 1.25 if up else 0.7
            if abs(x - cx) < 0.6:
                k = 1.0
            if dark:
                base = shade((40, 26, 70), k)
                if (x * 3 + y * 5) % 7 == 0:
                    base = shade(rgb, 0.9)
            else:
                base = shade(rgb, k)
            if edge:
                base = shade(rgb, 0.45) if not dark else (20, 12, 34)
            img[y, x] = base + (255,)
    for (x, y) in [(5, 4), (5, 5), (6, 4)]:
        img[y, x] = (255, 255, 255, 255)
    img[10, 9] = shade(rgb, 1.5) + (255,)
    return img


def shard():
    img = np.zeros((16, 16, 4), np.uint8)
    for t in range(13):
        x, y = 3 + t * 0.75, 14 - t
        w = 2.4 if 2 < t < 10 else 1.4
        for dx in np.arange(-w, w + 0.01, 0.5):
            xx, yy = int(round(x + dx)), int(round(y))
            if 0 <= xx < 16 and 0 <= yy < 16:
                k = 1.3 if dx < 0 else 0.75
                img[yy, xx] = shade((90, 210, 255), k) + (255,)
    for t in range(3, 11):
        xx, yy = int(round(3 + t * 0.75 - 0.5)), 14 - t
        img[yy, xx] = (230, 252, 255, 255)
    img[2, 12] = (255, 255, 255, 255)
    return img


def draught():
    img = np.zeros((16, 16, 4), np.uint8)
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 10.0
            if dx * dx + dy * dy <= 20.0:
                edge = dx * dx + dy * dy > 13.0
                liquid = y >= 8
                c = (200, 40, 50) if liquid else (210, 230, 240)
                if edge:
                    c = (60, 50, 60)
                elif liquid and dx < -1 and dy < 1:
                    c = (255, 110, 110)
                img[y, x] = c + (255,)
    for y in range(3, 6):
        for x in range(6, 10):
            img[y, x] = ((150, 100, 60) if y == 3 else (200, 215, 225)) + (255,)
            if x in (6, 9):
                img[y, x] = (60, 50, 60, 255)
    return img


def compass():
    img = np.zeros((16, 16, 4), np.uint8)
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - 7.5, y - 7.5)
            if r <= 7.2:
                c = (40, 34, 46)
                if r > 6.0:
                    c = (160, 120, 60)
                elif r > 5.0:
                    c = (110, 70, 200)
                img[y, x] = c + (255,)
    for t in range(-4, 5):
        x, y = int(round(7.5 + t * 0.6)), int(round(7.5 - t * 0.6))
        img[y, x] = ((255, 90, 70) if t > 0 else (220, 220, 230)) + (255,)
    img[7, 7] = (255, 255, 255, 255)
    return img


def save_item(name, arr):
    out = os.path.join(ASSETS, 'textures', 'item', name + '.png')
    os.makedirs(os.path.dirname(out), exist_ok=True)
    Image.fromarray(arr, 'RGBA').save(out)
    write(os.path.join(ASSETS, 'models', 'item', name + '.json'), {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'dusklegion:item/' + name}})


def main():
    # (the mana stones' own textures are made by mana_data.py, from free gem sprites)
    save_item('return_shard', shard())
    save_item('hunter_draught', draught())
    save_item('gate_compass', compass())

    # ---- TaCZ Tycoon reads these from any mod (ignored without it)
    prices = {'pale': 25, 'amber': 75, 'crimson': 220, 'violet': 600, 'black': 1600}
    write(os.path.join(DATA, 'tycoon_prices', 'mana_cores.json'), {'replace': False, 'entries': [
        {'item': 'dusklegion:%s_core' % t, 'price': prices[t]} for t, _ in TIERS]})
    write(os.path.join(DATA, 'tycoon_shop', 'hunter.json'), {'category': 'hunter', 'offers': [
        {'item': 'dusklegion:hunter_draught', 'price': 90},
        {'item': 'dusklegion:return_shard', 'price': 350},
        {'item': 'dusklegion:gate_compass', 'price': 200},
        {'item': 'dusklegion:umbra_draught', 'price': 150, 'rank': 1}]})
    write(os.path.join(DATA, 'tycoon_orders', 'mana_cores.json'), {'orders': [
        {'item': 'dusklegion:pale_core', 'min': 4, 'max': 12, 'weight': 6},
        {'item': 'dusklegion:amber_core', 'min': 3, 'max': 8, 'rank': 1, 'weight': 5},
        {'item': 'dusklegion:crimson_core', 'min': 2, 'max': 6, 'rank': 2, 'weight': 4},
        {'item': 'dusklegion:violet_core', 'min': 1, 'max': 4, 'rank': 3, 'weight': 3},
        {'item': 'dusklegion:black_core', 'min': 1, 'max': 2, 'rank': 4, 'weight': 2}]})
    # gate-forged: a Legendary Core from the deepest gates' cores (a second way to one, beside the Lost Arms Vault)
    write(os.path.join(DATA, 'recipes', 'compat', 'legendary_core_from_cores.json'), {
        'conditions': [{'type': 'forge:mod_loaded', 'modid': 'tacztycoon'}],
        'type': 'minecraft:crafting_shaped', 'pattern': ['VBV', 'BNB', 'VBV'],
        'key': {'V': {'item': 'dusklegion:violet_core'}, 'B': {'item': 'dusklegion:black_core'}, 'N': {'item': 'minecraft:netherite_scrap'}},
        'result': {'item': 'tacztycoon:legendary_core'}})
    write(os.path.join(DATA, 'recipes', 'compat', 'armour_plate_from_cores.json'), {
        'conditions': [{'type': 'forge:mod_loaded', 'modid': 'tacztycoon'}],
        'type': 'minecraft:crafting_shaped', 'pattern': ['CIC', 'ICI', 'CIC'],
        'key': {'C': {'item': 'dusklegion:amber_core'}, 'I': {'item': 'minecraft:iron_ingot'}},
        'result': {'item': 'tacztycoon:armour_plate', 'count': 2}})
    # crafting the kit by hand too
    write(os.path.join(DATA, 'recipes', 'hunter_draught.json'), {
        'type': 'minecraft:crafting_shapeless',
        'ingredients': [{'item': 'minecraft:glass_bottle'}, {'item': 'dusklegion:pale_core'}, {'item': 'minecraft:glistering_melon_slice'}],
        'result': {'item': 'dusklegion:hunter_draught'}})
    write(os.path.join(DATA, 'recipes', 'return_shard.json'), {
        'type': 'minecraft:crafting_shaped', 'pattern': [' A ', 'ACA', ' A '],
        'key': {'A': {'item': 'minecraft:amethyst_shard'}, 'C': {'item': 'dusklegion:amber_core'}},
        'result': {'item': 'dusklegion:return_shard'}})
    write(os.path.join(DATA, 'recipes', 'gate_compass.json'), {
        'type': 'minecraft:crafting_shaped', 'pattern': [' P ', 'PRP', ' P '],
        'key': {'P': {'item': 'dusklegion:pale_core'}, 'R': {'item': 'minecraft:compass'}},
        'result': {'item': 'dusklegion:gate_compass'}})

    # ---- advancements the quest chapter follows (granted by the mod)
    adv = [('gate_entered', 'awaken', 'minecraft:ender_eye', 'Into the Gate', 'Step through a gate', 'task'),
           ('gate_amber', 'gate_cleared', 'dusklegion:amber_core', 'Amber Gate', 'Clear an Amber gate', 'goal'),
           ('gate_crimson', 'gate_amber', 'dusklegion:crimson_core', 'Crimson Gate', 'Clear a Crimson gate', 'goal'),
           ('gate_violet', 'gate_crimson', 'dusklegion:violet_core', 'Violet Gate', 'Clear a Violet gate', 'goal'),
           ('hunter_d', 'awaken', 'minecraft:iron_sword', 'D-Rank Hunter', 'Reach hunter rank D (level 10)', 'task'),
           ('hunter_c', 'hunter_d', 'minecraft:golden_sword', 'C-Rank Hunter', 'Reach hunter rank C (level 20)', 'task'),
           ('hunter_b', 'hunter_c', 'minecraft:diamond_sword', 'B-Rank Hunter', 'Reach hunter rank B (level 35)', 'goal'),
           ('hunter_a', 'hunter_b', 'minecraft:netherite_sword', 'A-Rank Hunter', 'Reach hunter rank A (level 50)', 'goal'),
           ('hunter_s', 'hunter_a', 'minecraft:nether_star', 'S-Rank Hunter', 'Reach hunter rank S (level 70)', 'challenge'),
           ('gate_record_5', 'gate_cleared', 'minecraft:map', 'Five Kinds of Gate', 'Clear five different kinds of gate', 'task'),
           ('gate_record_10', 'gate_record_5', 'minecraft:filled_map', 'Ten Kinds of Gate', 'Clear ten different kinds of gate', 'goal'),
           ('gate_record_25', 'gate_record_10', 'dusklegion:sovereign_core', 'Every Gate', 'Clear twenty-five kinds of gate', 'challenge')]
    lang = {}
    for aid, parent, icon, title, desc, frame in adv:
        write(os.path.join(DATA, 'advancements', 'main', aid + '.json'), {
            'display': {'icon': {'item': icon}, 'title': {'translate': 'advancements.dusklegion.%s.title' % aid},
                        'description': {'translate': 'advancements.dusklegion.%s.description' % aid}, 'frame': frame,
                        'show_toast': True, 'announce_to_chat': True, 'hidden': False},
            'criteria': {'done': {'trigger': 'minecraft:impossible'}}, 'parent': 'dusklegion:main/' + parent})
        lang['advancements.dusklegion.%s.title' % aid] = title
        lang['advancements.dusklegion.%s.description' % aid] = desc

    # ---- a chapter of TaCZ Tycoon's quest book: the hunter's path, gates to rank to gate-forged arms
    def q(id_, x, y, icon, title, text, needs, tasks, rewards):
        return {'id': id_, 'x': x, 'y': y, 'icon': icon, 'title': title, 'subtitle': '', 'text': text, 'needs': needs, 'tasks': tasks, 'rewards': rewards}
    A = lambda a: {'type': 'advancement', 'id': 'dusklegion:main/' + a}
    quests = [
        q('through_gate', 0, 4, 'minecraft:ender_eye', 'Into the Gate', ['Gates open near hunters who can bind (level 5). Step through one: the System tells you what it is meant for, and gives you a Return Shard (hold it up to leave a gate).'], [], [A('gate_entered')], [{'type': 'item', 'item': 'dusklegion:hunter_draught', 'count': 2}]),
        q('first_cores', 2, 2, 'dusklegion:pale_core', 'Mana Stones', ['The gate\'s dead leave mana stones, ranked E to S by their gate. Bring back five E-rank stones. The market buys them, traders order them, and they go into runes, elixirs, blades and Tycoon gear.'], ['through_gate'], [{'type': 'item', 'item': 'dusklegion:pale_core', 'count': 5}], [{'type': 'cash', 'count': 200}]),
        q('first_clear', 2, 4, 'minecraft:ender_eye', 'A Gate Cleared', ['Fight through the halls and fell the gate\'s master. The bounty is paid into your account.'], ['through_gate'], [A('gate_cleared')], [{'type': 'cash', 'count': 500}]),
        q('rank_d', 2, 6, 'minecraft:iron_sword', 'D-Rank', ['Reach level 10.'], ['through_gate'], [A('hunter_d')], [{'type': 'item', 'item': 'dusklegion:return_shard', 'count': 1}]),
        q('amber', 4, 4, 'dusklegion:amber_core', 'Amber Gate', ['Clear an Amber gate (level 15+).'], ['first_clear'], [A('gate_amber')], [{'type': 'cash', 'count': 1500}]),
        q('rank_c', 4, 6, 'minecraft:golden_sword', 'C-Rank', ['Reach level 20.'], ['rank_d'], [A('hunter_c')], [{'type': 'cash', 'count': 1000}]),
        q('crimson', 6, 4, 'dusklegion:crimson_core', 'Crimson Gate', ['Clear a Crimson gate (level 30+). Five kinds of gate wear the colour, each with its own master.'], ['amber'], [A('gate_crimson')], [{'type': 'cash', 'count': 4000}]),
        q('rank_b', 6, 6, 'minecraft:diamond_sword', 'B-Rank', ['Reach level 35.'], ['rank_c'], [A('hunter_b')], [{'type': 'item', 'item': 'dusklegion:return_shard', 'count': 2}]),
        q('violet', 8, 4, 'dusklegion:violet_core', 'Violet Gate', ['Clear a Violet gate (level 50+).'], ['crimson'], [A('gate_violet')], [{'type': 'cash', 'count': 10000}]),
        q('rank_a', 8, 6, 'minecraft:netherite_sword', 'A-Rank', ['Reach level 50.'], ['rank_b'], [A('hunter_a')], [{'type': 'cash', 'count': 5000}]),
        q('black', 10, 4, 'dusklegion:black_core', 'The Black Gate', ['Clear a Black gate (level 70+) and fell its master: Nhaal, Who Waits Below, or one of the four who rule the other Black gates.'], ['violet'], [A('gate_black')], [{'type': 'cash', 'count': 25000}]),
        q('gate_forged', 12, 4, 'tacztycoon:legendary_core', 'Gate-Forged', ['Four B-rank and four A-rank stones round a scrap of netherite make a Legendary Core (or one S-rank stone makes two): the deepest gates arm you for the Legendary guns.'], ['black'], [{'type': 'item', 'item': 'tacztycoon:legendary_core', 'count': 1}], [{'type': 'cash', 'count': 5000}]),
        q('rank_s', 10, 6, 'minecraft:nether_star', 'S-Rank', ['Reach level 70.'], ['rank_a'], [A('hunter_s')], [{'type': 'cash', 'count': 20000}]),
        q('gate_beasts', 4, 2, 'dusklegion:ectoplasm', 'Gate Beasts', ['The gates have beasts of their own, and most leave a trophy. Bring one back: the market buys them, and one held in your off hand tunes a Gate Compass to the kinds of gate its beast comes from.'], ['first_cores'], [{'type': 'item', 'item': '#dusklegion:trophies', 'count': 1}], [{'type': 'item', 'item': 'dusklegion:gate_compass', 'count': 1}]),
        q('trophy_hunter', 6, 2, 'dusklegion:drake_scale', 'Trophy Hunter', ['Bring back ten trophies of the gates\' beasts: Ectoplasm, Ember Hearts, Frost Cores, Drake Scales...'], ['gate_beasts'], [{'type': 'item', 'item': '#dusklegion:trophies', 'count': 10}], [{'type': 'cash', 'count': 2500}]),
        q('record_5', 6, 0, 'minecraft:map', 'Five Kinds of Gate', ['Every kind of gate has its own halls, hazards, beasts and master. The first time you clear a kind, the System records it and its experience counts twice. Clear five different kinds.'], ['first_clear'], [A('gate_record_5')], [{'type': 'item', 'item': 'dusklegion:gate_sigil', 'count': 1}, {'type': 'cash', 'count': 2000}]),
        q('record_10', 8, 0, 'minecraft:filled_map', 'Ten Kinds of Gate', ['Clear ten different kinds of gate.'], ['record_5'], [A('gate_record_10')], [{'type': 'item', 'item': 'dusklegion:rune_of_insight', 'count': 2}, {'type': 'cash', 'count': 6000}]),
        q('record_25', 10, 0, 'dusklegion:sovereign_core', 'Every Gate', ['Clear twenty-five of the thirty kinds of gate, from the Pale Crypt to the Throne Below.'], ['record_10'], [A('gate_record_25')], [{'type': 'item', 'item': 'dusklegion:rune_of_ascension', 'count': 1}, {'type': 'item', 'item': 'dusklegion:sovereign_core', 'count': 1}, {'type': 'cash', 'count': 50000}]),
        q('crystal_veins', 2, 0, 'dusklegion:mana_crystal', 'Crystal Veins', ['Mana crystal grows out of every gate\'s walls, floors and roofs, the one thing in a dungeon a pickaxe can take. Mine sixteen crystals: they go into Mana Grenades, Gatebane books, optic lenses, elixirs, runes and blades, and fuel your generators.'], ['first_cores'], [{'type': 'item', 'item': 'dusklegion:mana_crystal', 'count': 16}], [{'type': 'item', 'item': 'dusklegion:mana_elixir', 'count': 2}]),
        q('crystal_blade', 4, 0, 'dusklegion:hunters_blade', 'A Blade of Crystal', ['A block of mana crystal on a B-rank stone and a stick make a Hunter\'s Blade: as good as diamond, and it bites harder into what comes out of the gates.'], ['crystal_veins'], [{'type': 'item', 'item': 'dusklegion:hunters_blade', 'count': 1}], [{'type': 'cash', 'count': 3000}]),
        q('s_stone', 12, 2, 'dusklegion:sovereign_core', 'The S-Rank Stone', ['Only a Black gate\'s master leaves one for certain (a Violet master now and then). Draw its mana in for a great deal of experience, sell it, or set it in a Sovereign Blade or a Rune of Ascension.'], ['black'], [{'type': 'item', 'item': 'dusklegion:sovereign_core', 'count': 1}], [{'type': 'item', 'item': 'dusklegion:rune_of_insight', 'count': 2}]),
    ]
    write(os.path.join(DATA, 'tycoon_quests', 'hunter.json'), {'id': 'hunter', 'title': "The Hunter's Path", 'icon': 'dusklegion:black_core', 'order': 60, 'quests': quests})

    lang.update({
        'shop.tacztycoon.category.hunter': 'Hunter Supplies',
        'item.dusklegion.return_shard': 'Return Shard',
        'item.dusklegion.return_shard.tip': 'Hold up inside a gate (2.5 s) to be pulled back out beside it. A blow breaks the pull.',
        'item.dusklegion.hunter_draught': "Hunter's Draught",
        'item.dusklegion.hunter_draught.tip': 'Four hearts back at once, more over a few seconds, and a little shield.',
        'item.dusklegion.gate_compass': 'Gate Compass',
        'item.dusklegion.gate_compass.tip': 'Use it: the nearest open gate, its rank, the level it is meant for, and the way.',
        'item.dusklegion.mana_core.tip': 'Dropped in gates of its rank: the %s',
        'item.dusklegion.mana_core.use': 'Hold use to draw its mana in (Umbra and experience). The market buys them; they go into runes, elixirs, blades and Tycoon gear.',
        'message.dusklegion.shard_nowhere': 'A Return Shard only pulls you out of a gate.',
        'message.dusklegion.shard_used': 'The shard pulls you back out of the gate.',
        'message.dusklegion.shard_broken': "The blow breaks the shard's pull!",
        'message.dusklegion.compass': '%s-rank %s gate (level %s+): %s blocks, %s',
        'message.dusklegion.compass_none': 'No gate is open in this world right now.',
        'direction.dusklegion.north': 'north', 'direction.dusklegion.north_east': 'north-east', 'direction.dusklegion.east': 'east',
        'direction.dusklegion.south_east': 'south-east', 'direction.dusklegion.south': 'south', 'direction.dusklegion.south_west': 'south-west',
        'direction.dusklegion.west': 'west', 'direction.dusklegion.north_west': 'north-west',
        'message.dusklegion.ahead': 'Through this door: %s',
        'hall.dusklegion.hall': "a hall of the gate's dead (they come in waves)",
        'hall.dusklegion.master': "the master's hall",
        'hall.dusklegion.shrine': 'a shrine (crouch by the altar)',
        'hall.dusklegion.vault': 'a vault (its spoils rise when its dead fall)',
        'hall.dusklegion.lieutenant': "a lieutenant's hall",
        'hall.dusklegion.watchers': 'the Watchers (they move only while unwatched)',
        'hall.dusklegion.runes': 'a rune hall (step off lit runes)',
        'hall.dusklegion.sanctuary': 'a sanctuary (rest and heal)',
        'hall.dusklegion.treasure': 'a treasure room',
        'hall.dusklegion.treasure_guarded': 'a treasure room (guarded)',
        'hall.dusklegion.gauntlet': 'the gauntlet (blades: keep to the gaps)',
        'hall.dusklegion.hold': 'a hall to hold (until the bars lift)',
        'hall.dusklegion.balcony': 'archers above (use the cover)',
        'hall.dusklegion.seals': 'the seals (step on them in the order shown)',
        'message.dusklegion.gauntlet': 'The gauntlet: blades sweep the floor in rows. Keep to the rows that are not lit.',
        'message.dusklegion.gauntlet_left': 'Survive the blades: %s',
        'message.dusklegion.hold': 'Hold the hall: the dead come from the edges until the bars lift.',
        'message.dusklegion.hold_left': 'Hold: %s',
        'message.dusklegion.hold_done': 'The bars lift. What is left of them crumbles.',
        'message.dusklegion.balcony': 'Archers on the walkways above. Use the cover, or climb to them.',
        'message.dusklegion.seals': 'Watch the seals light, then step on their stones in that order.',
        'message.dusklegion.seals_wrong': 'Wrong seal! The dead answer. Watch the order again.',
        'message.dusklegion.seals_done': 'The seals break.',
        'message.dusklegion.sanctuary': 'A sanctuary: rest here. Nothing of the gate follows you in.',
        'message.dusklegion.spoils': 'The hall leaves spoils.',
        'system.dusklegion.head.gate': 'GATE',
        'system.dusklegion.gate_name': '%s-Rank: %s',
        'system.dusklegion.gate_info': 'Recommended level %s+  \u00B7  %s halls  \u00B7  %s side rooms',
        'system.dusklegion.gate_hint': 'Sanctuaries heal. A Return Shard gets you out.',
        'system.dusklegion.gate_under': 'You are level %s. This gate is beyond you.',
        'system.dusklegion.gift': 'The System grants you:',
        'system.dusklegion.gift_hint': "Hold it up inside a gate to leave it. And two Hunter's Draughts.",
    })
    for t, _ in TIERS:
        lang['item.dusklegion.%s_core' % t] = '%s-Rank Mana Stone' % 'EDCBA'[[x for x, _ in TIERS].index(t)]
    p = os.path.join(ASSETS, 'lang', 'en_us.json')
    cur = json.load(open(p))
    cur.update(lang)
    with open(p, 'w') as f:
        json.dump(cur, f, indent=2, ensure_ascii=False)
        f.write('\n')


if __name__ == '__main__':
    main()
