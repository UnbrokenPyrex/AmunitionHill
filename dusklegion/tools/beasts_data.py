"""The twenty-five kinds of gate and their beasts: names and words (merged into en_us.json), item models, trophy textures,
loot tables, Tycoon market prices, and the masters' colours for each kind of gate (recoloured from their own skins).

Run from dusklegion/tools (dl_assets.py runs it last). The beasts' models, motions and textures are made by
tools/beastforge/beasts.py at the repository root (from CC0 models)."""
import colorsys
import json
import os

import numpy as np
from PIL import Image

import trophy_art

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, '..', 'src', 'main', 'resources')
ASSETS = os.path.join(RES, 'assets', 'dusklegion')
DATA = os.path.join(RES, 'data', 'dusklegion')

# id -> (name, trophy or '', vanilla drops [(item, min, max)])
BEASTS = {
    'grave_wraith': ('Grave Wraith', 'ectoplasm', [('minecraft:phantom_membrane', 0, 1)]),
    'crypt_warden': ('Crypt Warden', 'warden_lantern', [('minecraft:candle', 0, 2), ('minecraft:bone', 0, 2)]),
    'bone_thrall': ('Bone Thrall', '', [('minecraft:bone', 0, 2), ('minecraft:arrow', 0, 1)]),
    'blood_noble': ('Blood Noble', 'blood_vial', [('minecraft:gold_nugget', 1, 3), ('minecraft:fermented_spider_eye', 0, 1)]),
    'rotting_dead': ('Rotting Dead', '', [('minecraft:rotten_flesh', 0, 2)]),
    'gate_knight': ('Gate Knight', 'knight_crest', [('minecraft:iron_nugget', 1, 4)]),
    'hollow_cultist': ('Hollow Cultist', 'hollow_idol', [('minecraft:amethyst_shard', 0, 2)]),
    'marauder': ('Marauder', 'marauder_coin', [('minecraft:arrow', 1, 3), ('minecraft:leather', 0, 1)]),
    'gate_orc': ('Gate Brute', 'orc_tusk', [('minecraft:leather', 0, 2), ('minecraft:cooked_porkchop', 0, 1)]),
    'ember_fiend': ('Ember Fiend', 'ember_heart', [('minecraft:blaze_powder', 0, 2)]),
    'shade_stalker': ('Shade Stalker', 'shadow_silk', [('minecraft:string', 1, 2)]),
    'frost_yeti': ('Frost Yeti', 'frost_core', [('minecraft:snowball', 1, 3), ('minecraft:leather', 0, 2)]),
    'star_spawn': ('Star Spawn', 'void_shard', [('minecraft:ender_pearl', 0, 1)]),
    'gate_ooze': ('Gate Ooze', 'ooze_gel', [('minecraft:slime_ball', 1, 2)]),
    'watcher_drone': ('Seeker Eye', 'drone_lens', [('minecraft:redstone', 0, 2), ('minecraft:iron_nugget', 0, 2)]),
    'iron_strider': ('Iron Strider', 'strider_plating', [('minecraft:iron_ingot', 0, 2)]),
    'deep_crawler': ('Deep Crawler', 'crawler_carapace', [('minecraft:prismarine_shard', 0, 1)]),
    'gate_bat': ('Gloom Bat', '', [('minecraft:leather', 0, 1)]),
    'cinder_drake': ('Cinder Drake', 'drake_scale', [('minecraft:blaze_rod', 0, 1), ('minecraft:gold_nugget', 1, 4)]),
    'hive_wasp': ('Hive Wasp', 'venom_sac', [('minecraft:honeycomb', 0, 1)]),
    'marsh_frog': ('Bog Croaker', '', [('minecraft:slime_ball', 0, 1)]),
    'plague_rat': ('Plague Rat', '', [('minecraft:rotten_flesh', 0, 1)]),
}

# trophy -> (name, market price, what it is)
TROPHIES = {
    'ectoplasm': ('Ectoplasm', 18, 'What a Grave Wraith leaves when it comes apart: cold, faintly glowing.'),
    'warden_lantern': ("Warden's Lantern", 30, "A crypt warden's lamp; its flame burns blue."),
    'blood_vial': ('Noble Blood', 60, 'Kept by a Blood Noble. Still warm.'),
    'knight_crest': ("Knight's Crest", 55, "A gate knight's shield-badge."),
    'hollow_idol': ('Hollow Idol', 34, 'The little god a Hollow Cultist prays to.'),
    'marauder_coin': ("Marauder's Coin", 26, 'Loot, twice taken.'),
    'orc_tusk': ('Brute Tusk', 40, 'Pulled from a Gate Brute.'),
    'ember_heart': ('Ember Heart', 70, 'An Ember Fiend\'s heart, still smouldering.'),
    'shadow_silk': ('Shadow Silk', 90, 'The stuff a Shade Stalker wraps itself in; it drinks the light.'),
    'frost_core': ('Frost Core', 110, 'A Frost Yeti\'s heart of ice; it does not melt.'),
    'void_shard': ('Void Shard', 140, 'A splinter of the dark between stars, from a Star Spawn.'),
    'ooze_gel': ('Ooze Gel', 22, 'A lump of a Gate Ooze. It moves, a little.'),
    'drone_lens': ('Seeker Lens', 75, 'The red eye of a Seeker Eye.'),
    'strider_plating': ('Strider Servo', 95, 'The joint of an Iron Strider\'s leg.'),
    'crawler_carapace': ('Crawler Carapace', 45, 'A Deep Crawler\'s shell.'),
    'drake_scale': ('Drake Scale', 160, 'A Cinder Drake\'s scale, hot to hold.'),
    'venom_sac': ('Hive Venom', 20, 'Milked from a Hive Wasp\'s sting.'),
}

# gate type -> (name, one line about it, skin colour, glow colour) (skins: "" for the original masters)
TYPES = {
    'pale_crypt': ('Pale Crypt', 'Stone halls and the restless dead.', None, None),
    'sunken_cellar': ('Sunken Cellar', 'Flooded cellars; the bog has got in.', 0x4E7A50, 0x9AF070),
    'gnawing_warren': ('Gnawing Warren', 'Burrows full of rats; the roof comes down.', 0x6E6A62, 0xE0F060),
    'bone_chapel': ('Bone Chapel', 'A chapel walled with bones; a choir that will not stop.', 0xD8D0B8, 0xFFF0C0),
    'hollow_mine': ('Hollow Mine', 'A dead mine; bad air in its galleries.', 0x6A6A70, 0xF0E060),
    'sandbound_tomb': ('Sandbound Tomb', 'A tomb under the sand; the roof is not to be trusted.', None, None),
    'droning_hive': ('Droning Hive', 'A hive grown into a cave; the wasps are many.', 0xE0A020, 0xFFE070),
    'bandit_den': ('Bandit Den', 'Timber halls where raiders keep their loot.', 0x8A5A30, 0xF0B060),
    'overgrown_ruin': ('Overgrown Ruin', 'A ruin taken by the green; spores hang in the air.', 0x4A8A30, 0xB0F060),
    'rustworks': ('Rustworks', 'A works of rusted copper; its vents burst into flame.', 0xA05A30, 0xFF9040),
    'ember_forge': ('Ember Forge', 'Islands of a forge over lava; the vents breathe fire.', None, None),
    'blood_manor': ('Blood Manor', 'A manor of red halls; its lights gutter.', 0x901828, 0xFF4050),
    'warcamp': ('Warcamp', 'A camp dug into the rock; shells come down.', 0x6A2418, 0xFF5020),
    'slime_pits': ('Slime Pits', 'Islands in a slime bog; the gas is thick.', 0x60B040, 0xC0FF60),
    'infested_lab': ('Infested Lab', 'A laboratory overrun; its floors run live.', 0x40B0A0, 0x80FFE0),
    'frost_vault': ('Frost Vault', 'Vaults of ice; stand by a fire or freeze.', 0x9AC8F0, 0xC0F0FF),
    'starfallen_spire': ('Starfallen Spire', 'Islands of a spire over nothing; the floor falls away.', None, None),
    'drowned_abyss': ('Drowned Abyss', 'Drowned halls in the deep dark.', 0x2A7A8A, 0x60F0F0),
    'shadow_dojo': ('Shadow Dojo', 'A hall of the blade; the lights go out.', 0x241C1E, 0xFF3040),
    'clockwork_foundry': ('Clockwork Foundry', 'A foundry of brass; its floors run live.', 0xC08A3A, 0xFFD060),
    'cinder_roost': ('Cinder Roost', 'Caverns of a dragon\'s hoard; vents of fire.', 0x8A2A10, 0xFF7020),
    'hellfront': ('Hellfront', 'A trench line under endless shelling.', 0x4A5A2E, 0xFFB030),
    'sculk_deep': ('Sculk Deep', 'The deep dark; something listens.', 0x0E5A60, 0x40F0E0),
    'void_citadel': ('Void Citadel', 'A citadel of islands over nothing.', 0x4A2A80, 0xC080FF),
    'throne_below': ('Throne Below', 'Where Nhaal waits.', None, None),
    'forgotten_library': ('Forgotten Library', 'Shelves to the roof; the readers never left.', 0x7A5A38, 0xFFD890),
    'salt_cistern': ('Salt Cistern', 'A drowned cistern crusted white; the brine gives off bad air.', 0xD0D8D4, 0x90F0E0),
    'ashen_cathedral': ('Ashen Cathedral', 'A burnt cathedral; fire still breathes under its floor.', 0x4A4442, 0xFF8030),
    'glass_garden': ('Glass Garden', 'Islands of a garden grown in crystal; its flowers shed spores.', 0x70C8B0, 0xF0A0FF),
    'iron_necropolis': ('Iron Necropolis', 'A tomb city of iron; its floors run live.', 0x4A5058, 0x60D0FF),
}
SKIN_RIG = {
    'sunken_cellar': 'red_maw', 'gnawing_warren': 'sunscarred', 'bone_chapel': 'hollow_choir', 'hollow_mine': 'nhaal',
    'droning_hive': 'hollow_choir', 'bandit_den': 'pale_knight', 'overgrown_ruin': 'red_maw', 'rustworks': 'nhaal',
    'blood_manor': 'pale_knight', 'warcamp': 'sunscarred', 'slime_pits': 'hollow_choir', 'infested_lab': 'nhaal',
    'frost_vault': 'sunscarred', 'drowned_abyss': 'red_maw', 'shadow_dojo': 'pale_knight', 'clockwork_foundry': 'nhaal',
    'cinder_roost': 'red_maw', 'hellfront': 'sunscarred', 'sculk_deep': 'hollow_choir', 'void_citadel': 'pale_knight',
    'forgotten_library': 'hollow_choir', 'salt_cistern': 'red_maw', 'ashen_cathedral': 'pale_knight', 'glass_garden': 'sunscarred',
    'iron_necropolis': 'nhaal',
}

HAZARDS = {
    'cave_in': 'The roof here is weak: where dust falls, get clear.',
    'spores': 'Spores drift here: keep out of the clouds.',
    'gas': 'Bad air here: keep out of the clouds.',
    'vents': 'Fire vents: where the floor smokes, it is about to burn.',
    'frost': 'Bitter cold: stand by a fire, or wear leather.',
    'darkness': 'The lights here gutter and go out.',
    'void': 'The floor falls away into nothing: do not be knocked off.',
    'artillery': 'Under fire: where the red rings close, a shell lands.',
    'shock': 'Live floors: where sparks run, the floor is about to strike.',
}

STRINGS = {
    'system.dusklegion.gate_master': 'Ruled by %s',
    'message.dusklegion.void_fall': 'The void throws you back',
    'message.dusklegion.frost': 'You are freezing: find a fire',
    'message.dusklegion.lights_gutter': 'The lights gutter...',
    'message.dusklegion.compass_none_tuned': 'No open gate of those kinds is near',
    'item.dusklegion.trophy.from': 'Left by a %s',
    'item.dusklegion.trophy.compass': 'Sells at the market. With a Gate Compass, held in the other hand, it finds:',
    'guide.dusklegion.gate_kinds.head': 'Kinds of Gate',
    'guide.dusklegion.gate_kinds': 'Each rank of gate comes in six kinds, thirty in all, and no two dungeons are laid out alike. '
                                   'A kind is its own place: how it is built (halls of many plans; caverns with rock to hide behind; '
                                   'islands over lava, water or nothing; flooded halls), what fills its air, what lives there, and who '
                                   'rules it: one of the five masters in that gate\'s colours and under its own name. Most kinds have '
                                   'a hazard of their own, shown before it lands: a falling roof, spore and gas clouds, fire vents, '
                                   'bitter cold (stand by the braziers, or wear leather), lights that go out, drops into the void, '
                                   'shelling, live floors. The System names the gate, its master and its hazard as you go in.',
    'guide.dusklegion.beasts.head': 'Gate Beasts',
    'guide.dusklegion.beasts': 'The gates have beasts of their own, twenty-two kinds, each fighting its own way. Casters stop and aim '
                               'before they let go (a thin line shows where: step out of it, or break their sight); a Frost Yeti '
                               'gathers a ring of frost before it roars; a Cinder Drake draws breath before it breathes fire, and '
                               'turns slowly while it does; an Iron Strider winds up and charges in a line, and stands stunned if '
                               'it hits a wall; Blood Nobles and Shade Stalkers slip behind you; Gate Knights take blows from the '
                               'front on their shields. Most leave a trophy: the Tycoon market buys them, and one held in the off '
                               'hand tunes a Gate Compass to the kinds of gate its beast comes from.',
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
    words = dict(STRINGS)
    for bid, (name, _, _) in BEASTS.items():
        words[f'entity.dusklegion.{bid}'] = name
        words[f'item.dusklegion.{bid}_spawn_egg'] = f'{name} Spawn Egg'
    for tid, (name, _, desc) in TROPHIES.items():
        words[f'item.dusklegion.{tid}'] = name
        words[f'item.dusklegion.{tid}.desc'] = desc
    for gid, (name, line, _, _) in TYPES.items():
        words[f'gate_type.dusklegion.{gid}'] = name
        words[f'gate_type.dusklegion.{gid}.desc'] = line
    for hid, text in HAZARDS.items():
        words[f'hazard.dusklegion.{hid}'] = text
    cur.update(words)
    with open(path, 'w') as f:
        json.dump(dict(sorted(cur.items())), f, indent=2, ensure_ascii=False)
        f.write('\n')


def models_and_textures():
    for bid in BEASTS:
        write(os.path.join(ASSETS, 'models', 'item', f'{bid}_spawn_egg.json'), {'parent': 'minecraft:item/template_spawn_egg'})
    tex = os.path.join(ASSETS, 'textures', 'item')
    for tid in TROPHIES:
        write(os.path.join(ASSETS, 'models', 'item', f'{tid}.json'),
              {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'dusklegion:item/{tid}'}})
    if os.path.isdir(trophy_art.DCSS):
        trophy_art.write(tex)
    else:
        print('  (DCSS tiles not found: trophy textures kept as they are)')


def loot():
    for bid, (_, trophy, drops) in BEASTS.items():
        pools = []
        for item, lo, hi in drops:
            pools.append({'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': item, 'functions': [
                {'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': lo, 'max': hi}},
                {'function': 'minecraft:looting_enchant', 'count': {'type': 'minecraft:uniform', 'min': 0, 'max': 1}}]}]})
        if trophy:
            pools.append({'rolls': 1, 'conditions': [{'condition': 'minecraft:killed_by_player'},
                                                     {'condition': 'minecraft:random_chance_with_looting', 'chance': 0.4,
                                                      'looting_multiplier': 0.1}],
                          'entries': [{'type': 'minecraft:item', 'name': f'dusklegion:{trophy}'}]})
        write(os.path.join(DATA, 'loot_tables', 'entities', f'{bid}.json'), {'type': 'minecraft:entity', 'pools': pools})
    write(os.path.join(DATA, 'tags', 'items', 'trophies.json'), {'replace': False, 'values': [f'dusklegion:{t}' for t in TROPHIES]})
    write(os.path.join(DATA, 'tycoon_prices', 'trophies.json'), {'replace': False, 'entries': [
        {'item': f'dusklegion:{tid}', 'price': price} for tid, (_, price, _) in TROPHIES.items()]})


def _hsv(rgb):
    return colorsys.rgb_to_hsv(*(c / 255.0 for c in rgb))


def tint(img, target, keep=0.35):
    """Recolour a skin toward a colour: every coloured pixel takes its hue, its shading kept; greys lean a little toward it."""
    th, ts, tv = _hsv(((target >> 16) & 255, (target >> 8) & 255, target & 255))
    a = np.asarray(img.convert('RGBA')).astype(np.float32) / 255.0
    out = a.copy()
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            r, g, b, al = a[y, x]
            if al <= 0:
                continue
            hh, ss, vv = colorsys.rgb_to_hsv(r, g, b)
            if ss > 0.1:
                ns = min(1.0, ss * keep + ts * (1.0 - keep))
                nv = min(1.0, vv * (0.45 + 0.8 * tv))
                out[y, x, :3] = colorsys.hsv_to_rgb(th, ns, nv)
            else:
                tr, tg, tb = colorsys.hsv_to_rgb(th, ts, vv)
                out[y, x, :3] = (r * 0.8 + tr * 0.2, g * 0.8 + tg * 0.2, b * 0.8 + tb * 0.2)
    return Image.fromarray((out * 255).clip(0, 255).astype(np.uint8), 'RGBA')


def glow(img, colour):
    th, ts, _ = _hsv(((colour >> 16) & 255, (colour >> 8) & 255, colour & 255))
    a = np.asarray(img.convert('RGBA')).astype(np.float32) / 255.0
    out = a.copy()
    for y in range(a.shape[0]):
        for x in range(a.shape[1]):
            r, g, b, al = a[y, x]
            if al <= 0 and r + g + b <= 0:
                continue
            _, ss, vv = colorsys.rgb_to_hsv(r, g, b)
            out[y, x, :3] = colorsys.hsv_to_rgb(th, max(ts * 0.9, ss * 0.5), vv)
    return Image.fromarray((out * 255).clip(0, 255).astype(np.uint8), 'RGBA')


def skins():
    src = os.path.join(ASSETS, 'textures', 'entity', 'boss')
    dst = os.path.join(src, 'skin')
    os.makedirs(dst, exist_ok=True)
    for gid, rig in SKIN_RIG.items():
        _, _, col, glo = TYPES[gid]
        tint(Image.open(os.path.join(src, f'{rig}.png')), col).save(os.path.join(dst, f'{gid}.png'))
        glow(Image.open(os.path.join(src, f'{rig}_glow.png')), glo).save(os.path.join(dst, f'{gid}_glow.png'))


def main():
    lang()
    models_and_textures()
    loot()
    skins()
    print('beasts and gate kinds: words, models, trophies, loot, prices, masters\' colours')


if __name__ == '__main__':
    main()
