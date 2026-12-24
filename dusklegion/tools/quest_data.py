"""The System's daily quests: the pool every day's three are drawn from.

This writes progress/QuestBook.java (the pool, for the mod), the quests' words into en_us.json, and QUESTS.md (the list,
for players). Run from dusklegion/tools (dl_assets.py runs it).

Each quest: an id, a category (a day's three are from three different ones), what counts (the kind, what it counts and
under what conditions), how many (base + per level, up to a cap; the day's harder slots ask for more), the level it
starts at, what it needs (TaCZ Tycoon, the Nether visited...), how often it comes (weight), what makes it likelier right
now (the biome you are in, night, rain, a horde day), and its reward.

Filters (comma-separated, any may match):
  entities: hostile, undead, arthropod, illager, animal, creature, gate, beast, lieutenant, tycoon, #tag, ns:id
  blocks: crop, #tag, ns:id;  items: any, food, #tag, ns:id;  travel: foot, sprint, swim, boat, mount, elytra, vehicle, minecart
Conditions (all must hold): own (your own hand, not your shadows), shadow (your shadows'), night, rain, nether, overworld,
  gate (inside a gate), bow, melee, gun, explosion, far:N, near:N, above:N
"""
import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))
JAVA = os.path.join(HERE, '..', 'src', 'main', 'java', 'com', 'dusklegion', 'progress', 'QuestBook.java')
LANG = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'dusklegion', 'lang', 'en_us.json')
DOC = os.path.join(HERE, '..', 'QUESTS.md')

CATS = {
    'HUNT': 'Hunt', 'LEGION': 'Legion', 'GATE': 'Gates', 'GATHER': 'Gathering', 'EXPLORE': 'Exploration',
    'CRAFT': 'Craft and Life', 'WAR': 'War', 'TRIAL': 'Trial',
}

QUESTS = []


def Q(id, cat, kind, filt, base, per, cap, title, desc, cond='', lvl=2, req='', weight=10, bias='', reward='stone', arg=''):
    assert cat in CATS, cat
    assert all(q['id'] != id for q in QUESTS), id
    QUESTS.append(dict(id=id, cat=cat, kind=kind, filt=filt, cond=cond, base=base, per=per, cap=cap, lvl=lvl, req=req,
                       weight=weight, bias=bias, reward=reward, arg=arg, title=title, desc=desc))


OCEAN = 'biome:#minecraft:is_ocean,biome:#minecraft:is_river,biome:#minecraft:is_beach'
DESERT = 'biome:minecraft:desert,biome:#minecraft:is_badlands'
SNOW = 'biome:#forge:is_snowy'
SWAMP = 'biome:minecraft:swamp,biome:minecraft:mangrove_swamp'
FOREST = 'biome:#minecraft:is_forest,biome:#minecraft:is_taiga,biome:#minecraft:is_jungle'
MOUNTAIN = 'biome:#minecraft:is_mountain,biome:#minecraft:is_hill'
PLAINS = 'biome:minecraft:plains,biome:minecraft:sunflower_plains,biome:#minecraft:is_savanna'

# ---------------------------------------------------------------------------------------------------- hunt
Q('thin_the_herd', 'HUNT', 'KILL', 'hostile', 14, 0.5, 60, 'Thin the Herd', 'Defeat %1$s hostiles.', weight=14, reward='stone')
Q('zombie_cull', 'HUNT', 'KILL', 'minecraft:zombie,minecraft:zombie_villager,minecraft:husk,minecraft:drowned', 8, 0.25, 30,
  'Zombie Cull', 'Defeat %1$s zombies of any kind.', bias='night', reward='supply')
Q('bone_collector', 'HUNT', 'KILL', '#minecraft:skeletons', 7, 0.2, 25, 'Bone Collector', 'Defeat %1$s skeletons of any kind.',
  bias='night', reward='supply')
Q('web_breaker', 'HUNT', 'KILL', 'minecraft:spider,minecraft:cave_spider', 6, 0.15, 20, 'Web Breaker', 'Defeat %1$s spiders.',
  bias='night', reward='crystal')
Q('creeper_control', 'HUNT', 'KILL', 'minecraft:creeper', 4, 0.1, 14, 'Creeper Control', 'Defeat %1$s creepers before they get close.',
  bias='night', reward='stone')
Q('night_watch', 'HUNT', 'KILL', 'hostile', 12, 0.4, 45, 'Night Watch', 'Defeat %1$s hostiles at night.', cond='night',
  bias='night', weight=12, reward='elixir')
Q('storm_hunter', 'HUNT', 'KILL', 'hostile', 8, 0.25, 30, 'Storm Hunter', 'Defeat %1$s hostiles while it rains.', cond='rain',
  bias='rain', weight=4, reward='stone')
Q('desert_sweep', 'HUNT', 'KILL', 'minecraft:husk', 6, 0.15, 20, 'Desert Sweep', 'Defeat %1$s husks.', bias=DESERT, weight=4,
  reward='supply')
Q('against_the_tide', 'HUNT', 'KILL', 'minecraft:drowned', 5, 0.15, 18, 'Against the Tide', 'Defeat %1$s drowned.', bias=OCEAN,
  weight=4, reward='crystal')
Q('frozen_bones', 'HUNT', 'KILL', 'minecraft:stray', 5, 0.15, 18, 'Frozen Bones', 'Defeat %1$s strays.', bias=SNOW, weight=3,
  reward='supply')
Q('witch_hunt', 'HUNT', 'KILL', 'minecraft:witch', 2, 0.05, 6, 'Witch Hunt', 'Defeat %1$s witches.', lvl=6, bias=SWAMP, weight=4,
  reward='elixir')
Q('dont_look_away', 'HUNT', 'KILL', 'minecraft:enderman', 3, 0.08, 10, "Don't Look Away", 'Defeat %1$s endermen.', lvl=8,
  bias='night', weight=6, reward='crystal')
Q('slime_time', 'HUNT', 'KILL', 'minecraft:slime', 8, 0.2, 24, 'Slime Time', 'Defeat %1$s slimes.', bias=SWAMP, weight=3,
  reward='supply')
Q('raiders_bane', 'HUNT', 'KILL', 'illager', 4, 0.12, 15, "Raider's Bane", 'Defeat %1$s illagers.', lvl=15, weight=4, reward='sigil')
Q('patrol_breaker', 'HUNT', 'KILL', 'minecraft:pillager', 4, 0.1, 12, 'Patrol Breaker', 'Defeat %1$s pillagers.', lvl=10, weight=3,
  reward='cash')
Q('undead_purge', 'HUNT', 'KILL', 'undead', 12, 0.35, 40, 'Undead Purge', 'Defeat %1$s undead.', bias='night', weight=10,
  reward='stone')
Q('crawlers', 'HUNT', 'KILL', 'arthropod', 6, 0.15, 20, 'Crawlers', 'Defeat %1$s creeping things (spiders, silverfish, mites).',
  weight=6, reward='crystal')
Q('archers_duel', 'HUNT', 'KILL', 'hostile', 6, 0.2, 22, "Archer's Duel", 'Defeat %1$s hostiles with a bow or crossbow.',
  cond='own,bow', weight=6, reward='supply')
Q('close_quarters', 'HUNT', 'KILL', 'hostile', 8, 0.25, 30, 'Close Quarters', 'Defeat %1$s hostiles in melee.', cond='own,melee',
  weight=8, reward='stone')
Q('lone_wolf', 'HUNT', 'KILL', 'hostile', 10, 0.3, 35, 'Lone Wolf', 'Defeat %1$s hostiles yourself (your shadows\' kills do not count).',
  cond='own', weight=8, reward='elixir')
Q('infestation', 'HUNT', 'KILL', 'minecraft:silverfish', 6, 0.1, 16, 'Infestation', 'Defeat %1$s silverfish.', lvl=8, weight=2,
  reward='crystal')
Q('into_the_fire', 'HUNT', 'KILL', 'hostile', 10, 0.3, 35, 'Into the Fire', 'Defeat %1$s hostiles in the Nether.', cond='nether',
  req='nether', bias='nether', weight=6, reward='stone')
Q('golden_grudge', 'HUNT', 'KILL', 'minecraft:piglin,minecraft:zombified_piglin,minecraft:piglin_brute', 6, 0.15, 20,
  'Golden Grudge', 'Defeat %1$s piglins or zombified piglins.', req='nether', bias='nether', weight=4, reward='cash')
Q('fire_eaters', 'HUNT', 'KILL', 'minecraft:blaze', 4, 0.08, 12, 'Fire Eaters', 'Defeat %1$s blazes.', lvl=18, req='nether',
  bias='nether', weight=4, reward='elixir')
Q('black_bones', 'HUNT', 'KILL', 'minecraft:wither_skeleton', 3, 0.06, 10, 'Black Bones', 'Defeat %1$s wither skeletons.', lvl=25,
  req='nether', bias='nether', weight=3, reward='sigil')
Q('sky_jellies', 'HUNT', 'KILL', 'minecraft:ghast', 2, 0.04, 6, 'Sky Jellies', 'Defeat %1$s ghasts.', lvl=15, req='nether',
  bias='nether', weight=2, reward='crystal')
Q('magma_hop', 'HUNT', 'KILL', 'minecraft:magma_cube', 6, 0.15, 20, 'Magma Hop', 'Defeat %1$s magma cubes.', req='nether',
  bias='nether', weight=3, reward='supply')
Q('boar_hunt', 'HUNT', 'KILL', 'minecraft:hoglin', 3, 0.08, 10, 'Boar Hunt', 'Defeat %1$s hoglins.', lvl=12, req='nether',
  bias='nether', weight=3, reward='supply')
Q('clear_skies', 'HUNT', 'KILL', 'minecraft:phantom', 3, 0.05, 8, 'Clear Skies', 'Defeat %1$s phantoms.', lvl=10, bias='night',
  weight=2, reward='elixir')
Q('woodland_watch', 'HUNT', 'KILL', 'hostile', 10, 0.3, 30, 'Woodland Watch', 'Defeat %1$s hostiles in the woods.', bias=FOREST,
  cond='overworld', weight=3, reward='supply')

# ---------------------------------------------------------------------------------------------------- legion
Q('arise', 'LEGION', 'RAISE', 'any', 2, 0.05, 6, 'Arise', 'Raise %1$s shadows from the fallen.', weight=14, reward='crystal')
Q('rise_again', 'LEGION', 'RAISE', 'monster', 2, 0.04, 5, 'Rise Again', 'Raise %1$s monsters as shadows.', weight=8, reward='stone')
Q('beast_friend', 'LEGION', 'RAISE', 'creature', 1, 0.03, 4, 'Beast Friend', 'Raise %1$s creatures that are not monsters (a wolf, a horse, a bear...).',
  weight=4, reward='supply')
Q('gatebound', 'LEGION', 'RAISE', 'gate', 1, 0.03, 4, 'Gatebound', 'Raise %1$s creatures of the gates as shadows.', lvl=8, req='gates',
  weight=6, reward='sigil')
Q('let_them_hunt', 'LEGION', 'KILL', 'hostile', 12, 0.4, 50, 'Let Them Hunt', 'Your shadows defeat %1$s hostiles.', cond='shadow',
  weight=14, reward='stone')
Q('the_night_is_ours', 'LEGION', 'KILL', 'hostile', 10, 0.3, 40, 'The Night Is Ours', 'Your shadows defeat %1$s hostiles at night.',
  cond='shadow,night', bias='night', weight=8, reward='elixir')
Q('feed_the_legion', 'LEGION', 'FEED', 'any', 2, 0.05, 6, 'Feed the Legion', 'Feed %1$s mana stones or Gate Sigils to your shadows.',
  lvl=5, req='gates', weight=6, reward='crystal')
Q('mend_the_ranks', 'LEGION', 'MEND', 'any', 2, 0.04, 6, 'Mend the Ranks', 'Mend %1$s wounded shadows with mana crystals.', lvl=5,
  req='gates', weight=5, reward='stone')
Q('in_concert', 'LEGION', 'BOND', 'any', 1, 0.04, 4, 'In Concert', 'Let your shadows work %1$s Bond Arts together.', lvl=12, weight=5,
  reward='elixir')
Q('arts_of_the_dusk', 'LEGION', 'ABILITY', 'any', 5, 0.12, 15, 'Arts of the Dusk', 'Use your skills %1$s times.', lvl=5, weight=10,
  reward='elixir')
Q('let_it_flow', 'LEGION', 'UMBRA', 'any', 60, 2.0, 300, 'Let It Flow', 'Spend %1$s Umbra.', lvl=5, weight=8, reward='crystal')
Q('shadow_step', 'LEGION', 'DASH', 'any', 10, 0.2, 30, 'Shadow Step', 'Dash %1$s times.', weight=8, reward='supply')
Q('war_party', 'LEGION', 'KILL', 'tycoon', 6, 0.15, 20, 'War Party', "Your shadows defeat %1$s of TaCZ Tycoon's armed dead.",
  cond='shadow', req='tycoon', weight=6, reward='cash')
Q('tooth_and_claw', 'LEGION', 'KILL', 'beast', 2, 0.06, 8, 'Tooth and Claw', 'Your shadows defeat %1$s gate beasts.', cond='shadow',
  lvl=8, req='gates', weight=5, reward='sigil')

# ---------------------------------------------------------------------------------------------------- gates
Q('gate_runner', 'GATE', 'GATE_CLEAR', 'any', 1, 0, 1, 'Gate Runner', 'Clear a gate (its master falls).', lvl=2, req='gates', weight=14,
  reward='sigil', arg='E')
Q('amber_or_deeper', 'GATE', 'GATE_CLEAR', 'min:1', 1, 0, 1, 'Amber or Deeper', 'Clear a gate of rank D or higher.', lvl=12,
  req='gates', weight=8, reward='sigil')
Q('into_the_red', 'GATE', 'GATE_CLEAR', 'min:2', 1, 0, 1, 'Into the Red', 'Clear a gate of rank C or higher.', lvl=22, req='gates',
  weight=7, reward='sigil')
Q('violet_depths', 'GATE', 'GATE_CLEAR', 'min:3', 1, 0, 1, 'Violet Depths', 'Clear a gate of rank B or higher.', lvl=36, req='gates',
  weight=6, reward='sigil')
Q('the_black_gate', 'GATE', 'GATE_CLEAR', 'min:4', 1, 0, 1, 'The Black Gate', 'Clear a gate of rank A.', lvl=52, req='gates',
  weight=5, reward='sigil')
Q('gate_slayer', 'GATE', 'KILL', 'gate', 15, 0.4, 60, 'Gate Slayer', 'Defeat %1$s creatures inside the gates.', cond='gate',
  req='gates', weight=12, reward='stone')
Q('break_the_guard', 'GATE', 'KILL', 'lieutenant', 1, 0.04, 4, 'Break the Guard', 'Defeat %1$s gate lieutenants.', lvl=4,
  req='gates', weight=8, reward='stone')
Q('beast_slayer', 'GATE', 'KILL', 'beast', 3, 0.08, 10, 'Beast Slayer', 'Defeat %1$s gate beasts.', lvl=5, req='gates', weight=8,
  reward='crystal')
Q('crystal_veins', 'GATE', 'MINE', 'dusklegion:mana_crystal_cluster', 6, 0.2, 24, 'Crystal Veins',
  'Mine %1$s mana crystal clusters in the gates.', req='gates', weight=10, reward='stone')
Q('drink_deep', 'GATE', 'ABSORB', 'any', 3, 0.1, 12, 'Drink Deep', 'Draw the mana out of %1$s mana stones.', req='gates', weight=7,
  reward='crystal')
Q('hands_on', 'GATE', 'KILL', 'gate', 10, 0.3, 40, 'Hands On', 'Defeat %1$s gate creatures yourself.', cond='own,gate', req='gates',
  lvl=6, weight=6, reward='elixir')

# ---------------------------------------------------------------------------------------------------- gathering
Q('black_gold', 'GATHER', 'MINE', '#minecraft:coal_ores', 12, 0.2, 40, 'Black Gold', 'Mine %1$s coal ore.', weight=8, reward='supply')
Q('iron_will', 'GATHER', 'MINE', '#minecraft:iron_ores', 10, 0.2, 36, 'Iron Will', 'Mine %1$s iron ore.', weight=10, reward='stone')
Q('copper_rush', 'GATHER', 'MINE', '#minecraft:copper_ores', 12, 0.2, 40, 'Copper Rush', 'Mine %1$s copper ore.', weight=6,
  reward='supply')
Q('gold_fever', 'GATHER', 'MINE', '#minecraft:gold_ores', 5, 0.1, 18, 'Gold Fever', 'Mine %1$s gold ore.', lvl=5, weight=6,
  reward='cash')
Q('red_veins', 'GATHER', 'MINE', '#minecraft:redstone_ores', 6, 0.1, 20, 'Red Veins', 'Mine %1$s redstone ore.', lvl=5, weight=5,
  reward='crystal')
Q('deep_blue', 'GATHER', 'MINE', '#minecraft:lapis_ores', 4, 0.08, 12, 'Deep Blue', 'Mine %1$s lapis ore.', lvl=5, weight=4,
  reward='supply')
Q('diamonds', 'GATHER', 'MINE', '#minecraft:diamond_ores', 2, 0.04, 6, 'Diamonds', 'Mine %1$s diamond ore.', lvl=15, weight=5,
  reward='sigil')
Q('mountain_green', 'GATHER', 'MINE', '#minecraft:emerald_ores', 1, 0.02, 3, 'Mountain Green', 'Mine %1$s emerald ore.', lvl=10,
  bias=MOUNTAIN, weight=2, reward='cash')
Q('prospector', 'GATHER', 'MINE', '#forge:ores', 20, 0.4, 60, 'Prospector', 'Mine %1$s ores of any kind.', weight=10, reward='stone')
Q('timber', 'GATHER', 'MINE', '#minecraft:logs', 24, 0.5, 80, 'Timber', 'Chop %1$s logs.', bias=FOREST, weight=10, reward='supply')
Q('quarry', 'GATHER', 'MINE', '#minecraft:base_stone_overworld', 64, 1.0, 200, 'Quarry', 'Mine %1$s stone, deepslate or the like.',
  weight=8, reward='supply')
Q('sandman', 'GATHER', 'MINE', '#minecraft:sand', 32, 0.5, 96, 'Sandman', 'Dig %1$s sand.', bias=DESERT + ',' + OCEAN, weight=4,
  reward='supply')
Q('harvest_time', 'GATHER', 'HARVEST', 'crop', 24, 0.5, 80, 'Harvest Time', 'Harvest %1$s ripe crops.', bias=PLAINS, weight=8,
  reward='supply')
Q('bread_and_butter', 'GATHER', 'HARVEST', 'minecraft:wheat', 16, 0.3, 48, 'Bread and Butter', 'Harvest %1$s ripe wheat.', weight=4,
  reward='supply')
Q('spud_run', 'GATHER', 'HARVEST', 'minecraft:potatoes,minecraft:carrots,minecraft:beetroots', 16, 0.3, 48, 'Root Cellar',
  'Harvest %1$s ripe potatoes, carrots or beetroots.', weight=4, reward='supply')
Q('melon_patch', 'GATHER', 'HARVEST', 'minecraft:melon,minecraft:pumpkin', 6, 0.1, 20, 'Melon Patch', 'Harvest %1$s melons or pumpkins.',
  weight=3, reward='supply')
Q('gone_fishing', 'GATHER', 'FISH', 'any', 5, 0.1, 15, 'Gone Fishing', 'Catch %1$s things with a fishing rod.', bias=OCEAN, weight=6,
  reward='elixir')
Q('quartz_run', 'GATHER', 'MINE', 'minecraft:nether_quartz_ore', 12, 0.2, 40, 'Quartz Run', 'Mine %1$s nether quartz ore.',
  req='nether', bias='nether', weight=4, reward='supply')
Q('ancient_debris', 'GATHER', 'MINE', 'minecraft:ancient_debris', 1, 0.02, 3, 'Ancient Debris', 'Mine %1$s ancient debris.', lvl=30,
  req='nether', bias='nether', weight=2, reward='sigil')
Q('deep_work', 'GATHER', 'MINE', 'minecraft:deepslate,minecraft:cobbled_deepslate,minecraft:tuff', 48, 1.0, 160, 'Deep Work',
  'Mine %1$s deepslate or tuff.', lvl=4, weight=4, reward='supply')

# ---------------------------------------------------------------------------------------------------- exploration
Q('wanderer', 'EXPLORE', 'TRAVEL', 'foot', 600, 12, 2400, 'Wanderer', 'Travel %1$s m on foot.', weight=10, reward='supply')
Q('sprinter', 'EXPLORE', 'TRAVEL', 'sprint', 400, 10, 1600, 'Sprinter', 'Sprint %1$s m.', weight=8, reward='elixir')
Q('deep_water', 'EXPLORE', 'TRAVEL', 'swim', 120, 2, 400, 'Deep Water', 'Swim %1$s m.', bias=OCEAN, weight=5, reward='crystal')
Q('set_sail', 'EXPLORE', 'TRAVEL', 'boat', 400, 8, 1500, 'Set Sail', 'Travel %1$s m by boat.', bias=OCEAN, weight=4, reward='supply')
Q('saddle_up', 'EXPLORE', 'TRAVEL', 'mount', 400, 8, 1500, 'Saddle Up', 'Ride %1$s m on a mount (a horse, a camel, a strider, a mounted shadow...).',
  weight=5, reward='supply')
Q('wings', 'EXPLORE', 'TRAVEL', 'elytra', 800, 16, 3000, 'Wings', 'Glide %1$s m with an elytra.', req='elytra', weight=6, reward='crystal')
Q('road_trip', 'EXPLORE', 'TRAVEL', 'vehicle', 800, 16, 3000, 'Road Trip', 'Travel %1$s m in a TaCZ Tycoon vehicle.', req='tycoon',
  weight=5, reward='cash')
Q('rails', 'EXPLORE', 'TRAVEL', 'minecart', 300, 6, 1000, 'On the Rails', 'Ride %1$s m in a minecart.', weight=2, reward='supply')
Q('cartographer', 'EXPLORE', 'CHUNKS', 'any', 20, 0.4, 60, 'Cartographer', 'Set foot in %1$s chunks you have not walked today.',
  weight=10, reward='stone')
Q('biome_hopper', 'EXPLORE', 'BIOMES', 'any', 3, 0.04, 6, 'Biome Hopper', 'Stand in %1$s different biomes today.', weight=8,
  reward='crystal')
Q('deep_descent', 'EXPLORE', 'DEPTH', 'any', 1, 0, 1, 'Deep Descent', 'Go down to Y %2$s or deeper.', weight=6, reward='stone', arg='-40')
Q('bedrock_bound', 'EXPLORE', 'DEPTH', 'any', 1, 0, 1, 'Bedrock Bound', 'Go down to Y %2$s or deeper.', lvl=10, weight=3,
  reward='crystal', arg='-58')
Q('summit', 'EXPLORE', 'HEIGHT', 'any', 1, 0, 1, 'Summit', 'Stand at Y %2$s or higher.', bias=MOUNTAIN, weight=5, reward='supply',
  arg='150')
Q('through_the_portal', 'EXPLORE', 'DIMENSION', 'minecraft:the_nether', 1, 0, 1, 'Through the Portal', 'Set foot in the Nether.',
  lvl=8, req='nether', weight=3, reward='stone')
Q('night_walk', 'EXPLORE', 'TRAVEL', 'foot', 400, 8, 1500, 'Night Walk', 'Travel %1$s m on foot at night.', cond='night', bias='night',
  weight=5, reward='elixir')
Q('far_horizons', 'EXPLORE', 'CHUNKS', 'any', 40, 0.6, 100, 'Far Horizons', 'Set foot in %1$s chunks you have not walked today.',
  lvl=15, weight=4, reward='sigil')

# ---------------------------------------------------------------------------------------------------- craft and life
Q('craftsman', 'CRAFT', 'CRAFT', 'any', 32, 0.6, 128, 'Craftsman', 'Craft %1$s items.', weight=10, reward='supply')
Q('light_the_way', 'CRAFT', 'CRAFT', 'minecraft:torch,minecraft:soul_torch,minecraft:lantern', 32, 0.5, 96, 'Light the Way',
  'Craft %1$s torches or lanterns.', weight=6, reward='supply')
Q('baker', 'CRAFT', 'CRAFT', 'minecraft:bread,minecraft:cake,minecraft:cookie,minecraft:pumpkin_pie', 8, 0.15, 30, 'Baker',
  'Bake %1$s breads, cakes, cookies or pies.', weight=4, reward='supply')
Q('fletcher', 'CRAFT', 'CRAFT', 'minecraft:arrow', 32, 0.5, 96, 'Fletcher', 'Craft %1$s arrows.', weight=3, reward='supply')
Q('smelter', 'CRAFT', 'SMELT', 'any', 24, 0.5, 96, 'Smelter', 'Take %1$s smelted items out of a furnace.', weight=8, reward='supply')
Q('ingots', 'CRAFT', 'SMELT', '#forge:ingots', 16, 0.3, 64, 'Ingots', 'Smelt %1$s ingots.', weight=6, reward='stone')
Q('camp_cook', 'CRAFT', 'SMELT', 'food', 12, 0.2, 40, 'Camp Cook', 'Cook %1$s pieces of food.', weight=5, reward='elixir')
Q('rancher', 'CRAFT', 'BREED', 'any', 4, 0.1, 12, 'Rancher', 'Breed %1$s animals.', bias=PLAINS, weight=6, reward='supply')
Q('companion', 'CRAFT', 'TAME', 'any', 1, 0, 1, 'Companion', 'Tame an animal.', weight=3, reward='supply')
Q('haggler', 'CRAFT', 'TRADE', 'any', 4, 0.1, 12, 'Haggler', 'Trade with villagers %1$s times.', weight=4, reward='cash')
Q('alchemist', 'CRAFT', 'BREW', 'any', 3, 0.06, 9, 'Alchemist', 'Brew %1$s potions.', lvl=10, req='nether', weight=4, reward='elixir')
Q('at_the_anvil', 'CRAFT', 'ANVIL', 'any', 2, 0.04, 5, 'At the Anvil', 'Use an anvil %1$s times.', lvl=8, weight=3, reward='crystal')
Q('feast', 'CRAFT', 'EAT_DISTINCT', 'food', 4, 0.05, 8, 'Feast', 'Eat %1$s different foods today.', weight=6, reward='elixir')
Q('hearty_meals', 'CRAFT', 'EAT', 'food', 8, 0.1, 20, 'Hearty Meals', 'Eat %1$s meals.', weight=4, reward='supply')
Q('scholar', 'CRAFT', 'XP', 'any', 150, 6, 900, 'Scholar', 'Gather %1$s experience points from orbs.', weight=6, reward='crystal')
Q('builder', 'CRAFT', 'PLACE', 'any', 128, 2, 400, 'Builder', 'Place %1$s blocks.', weight=8, reward='supply')
Q('lamplighter', 'CRAFT', 'PLACE', 'minecraft:torch,minecraft:wall_torch,minecraft:lantern,minecraft:soul_torch,minecraft:soul_wall_torch',
  16, 0.3, 48, 'Lamplighter', 'Place %1$s torches or lanterns to push the dark back.', weight=5, reward='stone')
Q('rest_well', 'CRAFT', 'SLEEP', 'any', 1, 0, 1, 'Rest Well', 'Sleep through a night.', bias='night', weight=5, reward='elixir')
Q('green_thumb', 'CRAFT', 'PLACE', 'minecraft:wheat,minecraft:carrots,minecraft:potatoes,minecraft:beetroots,minecraft:melon_stem,minecraft:pumpkin_stem,#minecraft:saplings',
  16, 0.3, 48, 'Green Thumb', 'Plant %1$s seeds, crops or saplings.', bias=PLAINS, weight=4, reward='supply')

# ---------------------------------------------------------------------------------------------------- war (TaCZ Tycoon)
Q('war_chest', 'WAR', 'EARN', 'any', 500, 40, 6000, 'War Chest', 'Earn $%1$s.', req='tycoon', weight=10, reward='stone')
Q('disarm', 'WAR', 'KILL', 'tycoon', 6, 0.2, 24, 'Disarm', "Defeat %1$s of TaCZ Tycoon's armed dead.", req='tycoon', weight=10,
  reward='cash')
Q('gunslinger', 'WAR', 'KILL', 'hostile', 12, 0.4, 45, 'Gunslinger', 'Defeat %1$s hostiles with a gun.', cond='own,gun', req='tacz',
  weight=12, reward='cash')
Q('hold_the_line', 'WAR', 'KILL', 'hostile', 20, 0.5, 70, 'Hold the Line', 'Defeat %1$s hostiles tonight, you or your shadows.',
  cond='night', req='tycoon', bias='horde', weight=4, reward='sigil')
Q('demolition', 'WAR', 'KILL', 'hostile', 6, 0.2, 24, 'Demolition', 'Defeat %1$s hostiles with explosives.', cond='own,explosion',
  req='tycoon', weight=6, reward='cash')
Q('long_shot', 'WAR', 'KILL', 'hostile', 4, 0.12, 15, 'Long Shot', 'Defeat %1$s hostiles from 30 blocks away or more.',
  cond='own,far:30', req='tacz', lvl=6, weight=7, reward='stone')
Q('armed_and_ready', 'WAR', 'KILL', 'tycoon', 4, 0.12, 15, 'Armed and Ready', "Defeat %1$s of TaCZ Tycoon's armed dead with a gun.",
  cond='own,gun', req='tycoon', weight=6, reward='crystal')
Q('night_patrol', 'WAR', 'KILL', 'tycoon', 6, 0.2, 24, 'Night Patrol', "Defeat %1$s of TaCZ Tycoon's armed dead at night.",
  cond='night', req='tycoon', bias='night,horde', weight=5, reward='elixir')
Q('payday', 'WAR', 'EARN', 'any', 1500, 80, 15000, 'Payday', 'Earn $%1$s.', lvl=20, req='tycoon', weight=5, reward='sigil')

# ---------------------------------------------------------------------------------------------------- trials
Q('iron_skin', 'TRIAL', 'DAMAGE_TAKEN', 'any', 30, 1.0, 120, 'Iron Skin', 'Take %1$s damage and live to tell of it.', weight=6,
  reward='elixir')
Q('heavy_hitter', 'TRIAL', 'DAMAGE_DEALT', 'any', 200, 8, 1200, 'Heavy Hitter', 'Deal %1$s damage to anything that fights back.',
  weight=8, reward='stone')
Q('point_blank', 'TRIAL', 'KILL', 'hostile', 8, 0.2, 25, 'Point Blank', 'Defeat %1$s hostiles from 3 blocks away or closer.',
  cond='own,near:3', weight=6, reward='stone')
Q('high_ground', 'TRIAL', 'KILL', 'hostile', 5, 0.12, 15, 'High Ground', 'Defeat %1$s hostiles from at least 4 blocks above them.',
  cond='own,above:4', weight=5, reward='crystal')
Q('marksman', 'TRIAL', 'KILL', 'hostile', 4, 0.1, 12, 'Marksman', 'Defeat %1$s hostiles with a bow from 20 blocks away or more.',
  cond='own,bow,far:20', lvl=5, weight=4, reward='sigil')
Q('storm_runner', 'TRIAL', 'TRAVEL', 'sprint', 300, 6, 1000, 'Storm Runner', 'Sprint %1$s m while it rains.', cond='rain', bias='rain',
  weight=3, reward='elixir')
Q('dark_descent', 'TRIAL', 'KILL', 'hostile', 10, 0.3, 30, 'Dark Descent', 'Defeat %1$s hostiles below Y 0.', cond='below:0', weight=5,
  reward='stone')
Q('sky_hunter', 'TRIAL', 'KILL', 'minecraft:phantom,minecraft:ghast,minecraft:blaze,minecraft:vex', 3, 0.06, 8, 'Sky Hunter',
  'Defeat %1$s flying foes (phantoms, ghasts, blazes, vexes).', lvl=12, weight=2, reward='sigil')
Q('one_with_the_night', 'TRIAL', 'KILL', 'hostile', 15, 0.4, 50, 'One with the Night',
  'Defeat %1$s hostiles at night, you and your shadows together.', cond='night', lvl=10, bias='night', weight=5, reward='sigil')
Q('pacifist_road', 'TRIAL', 'CHUNKS', 'any', 16, 0.3, 40, 'The Long Road', 'Set foot in %1$s chunks you have not walked today, on foot.',
  cond='foot', weight=3, reward='elixir')
Q('ember_trial', 'TRIAL', 'KILL', 'hostile', 6, 0.15, 20, 'Trial by Ember', 'Defeat %1$s hostiles while you burn or stand in fire.',
  cond='own,burning', lvl=8, weight=2, reward='sigil')
Q('second_wind', 'TRIAL', 'KILL', 'hostile', 4, 0.1, 12, 'Second Wind', 'Defeat %1$s hostiles while you are at a third of your health or less.',
  cond='own,low', lvl=6, weight=3, reward='elixir')

assert len(QUESTS) >= 100, len(QUESTS)

UI = {
    'system.dusklegion.head.quest': 'QUEST INFO',
    'system.dusklegion.head.quest_done': 'QUEST COMPLETE',
    'system.dusklegion.quest_new': 'Today\'s daily quests have arrived:',
    'system.dusklegion.quest_where': 'Follow them in the Legion screen (%s), on the Quests tab.',
    'system.dusklegion.quest_done': 'A daily quest is complete:',
    'system.dusklegion.quest_all': 'All three of today\'s quests are complete.',
    'system.dusklegion.quest_bonus': 'Every seventh full day: a stat point more',
    'system.dusklegion.days_done': '%s full days of quests so far',
    'system.dusklegion.reward_item': '+%2$s %1$s',
    'system.dusklegion.reward_cash': '+$%s',
    'screen.dusklegion.quest_none': 'The System has no quests for you yet. From level 2, three daily quests arrive every day.',
    'screen.dusklegion.quests_title': 'Daily Quests',
    'screen.dusklegion.quests_time': 'New quests in %s',
    'screen.dusklegion.quests_all': 'All three done: +1 stat point (and one more every seventh full day)',
    'screen.dusklegion.quests_all_done': 'All three done. New quests come with the next day.',
    'screen.dusklegion.quests_days': '%s full days of quests',
    'screen.dusklegion.quests_nopenalty': 'Quests you leave are simply replaced the next day: the System asks, it does not punish.',
    'screen.dusklegion.quest_reward_xp': '+%s XP',
    'screen.dusklegion.quest_done_mark': 'DONE',
    'message.dusklegion.quest_progress': '%s  %s / %s',
    'quest.dusklegion.stars.1': 'Minor',
    'quest.dusklegion.stars.2': 'Standard',
    'quest.dusklegion.stars.3': 'Major',
}
for k, v in CATS.items():
    UI['quest.dusklegion.cat.' + k.lower()] = v
# the old quest's words are gone (the Hunter's Fatigue with them)
RETIRED = ['system.dusklegion.quest_name', 'system.dusklegion.quest_tasks', 'system.dusklegion.quest_warn', 'system.dusklegion.streak',
           'system.dusklegion.quest_failed', 'system.dusklegion.penalty_name', 'system.dusklegion.penalty', 'system.dusklegion.head.penalty',
           'screen.dusklegion.quest_title', 'screen.dusklegion.quest_streak', 'screen.dusklegion.quest_done', 'screen.dusklegion.quest_time',
           'screen.dusklegion.quest_reward', 'system.dusklegion.task.sprint', 'system.dusklegion.task.kills', 'system.dusklegion.task.crouch',
           'system.dusklegion.task.jumps']


def java_str(s):
    return '"' + s.replace('\\', '\\\\').replace('"', '\\"') + '"'


def write_java():
    rows = []
    for q in QUESTS:
        rows.append('            new QuestDef(%s, QuestDef.Cat.%s, QuestDef.Kind.%s, %s, %s, %sF, %sF, %d, %d, %s, %d, %s, %s, %s)' % (
            java_str(q['id']), q['cat'], q['kind'], java_str(q['filt']), java_str(q['cond']), float(q['base']), float(q['per']),
            q['cap'], q['lvl'], java_str(q['req']), q['weight'], java_str(q['bias']), java_str(q['reward']), java_str(q['arg'])))
    src = '''package com.dusklegion.progress;

import java.util.List;

/** The pool the System's daily quests are drawn from. Generated by tools/quest_data.py: edit that, not this. */
public final class QuestBook {
    public static final List<QuestDef> ALL = List.of(
%s);

    private QuestBook() {
    }

    public static QuestDef byId(String id) {
        for (QuestDef q : ALL) {
            if (q.id().equals(id)) {
                return q;
            }
        }
        return null;
    }
}
''' % ',\n'.join(rows)
    with open(JAVA, 'w') as f:
        f.write(src)


def write_lang():
    with open(LANG) as f:
        cur = json.load(f)
    for k in RETIRED:
        cur.pop(k, None)
    cur.update(UI)
    for q in QUESTS:
        cur['quest.dusklegion.' + q['id']] = q['title']
        cur['quest.dusklegion.' + q['id'] + '.desc'] = q['desc']
    with open(LANG, 'w') as f:
        json.dump(dict(sorted(cur.items())), f, indent=2, ensure_ascii=False)
        f.write('\n')


REWARDS = {'stone': 'mana stones of your rank', 'crystal': 'mana crystals', 'elixir': 'Mana Elixirs', 'sigil': 'a Gate Sigil of your rank',
           'cash': 'Tycoon cash (mana stones without Tycoon)', 'supply': 'supplies (ingots, pearls, golden food, arrows...)'}
NEEDS = {'tycoon': 'TaCZ Tycoon', 'tacz': 'TaCZ', 'gates': 'gates on', 'nether': 'the Nether visited', 'elytra': 'an elytra'}


def write_doc():
    lines = ['# Dusk Legion: the daily quests', '',
             'Every in-game day the System hands each hunter of level 2 and up **three quests**, each from a different',
             'category, drawn from the %d below. What is around you weighs in: a desert brings husk hunts, the sea brings' % len(QUESTS),
             'drowned and swimming, a stormy day storm trials, the evening night hunts, the Nether its own, a TaCZ Tycoon horde day',
             '*Hold the Line*. The same quest does not come back for a few days. The three are a Minor, a Standard and a Major one:',
             'the Major asks more and pays more. Counts grow with your level.', '',
             'Every quest pays experience and its reward; all three in a day pay a stat point (one more every seventh full day).',
             'There is no penalty: what you leave is simply replaced the next day.', '',
             '_Generated by `tools/quest_data.py`._', '']
    for cat, name in CATS.items():
        qs = [q for q in QUESTS if q['cat'] == cat]
        lines += ['## %s (%d)' % (name, len(qs)), '', '| Quest | Task | From level | Needs | Reward |', '|---|---|---|---|---|']
        for q in qs:
            if q['cap'] > 1:
                lo = max(1, round(q['base'] + q['per'] * max(2, q['lvl'])))
                n = '%d (up to %d)' % (lo, q['cap']) if q['cap'] > lo else str(lo)
            else:
                n = '1'
            task = q['desc'].replace('%1$s', n).replace('%2$s', q['arg'])
            need = ', '.join(NEEDS[r] for r in q['req'].split(',') if r) or '-'
            lines.append('| %s | %s | %d | %s | %s |' % (q['title'], task, q['lvl'], need, REWARDS[q['reward']]))
        lines.append('')
    with open(DOC, 'w') as f:
        f.write('\n'.join(lines))


def main():
    write_java()
    write_lang()
    write_doc()
    print('daily quests: %d in %d categories' % (len(QUESTS), len(CATS)))


if __name__ == '__main__':
    main()
