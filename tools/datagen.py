#!/usr/bin/env python3
"""Generates every data/asset file for TaCZ Tycoon from one definition.

Run from the repository root:  python3 tools/datagen.py

Outputs
  src/main/resources/assets/tacztycoon/...      models, textures, lang, blockstates
  src/main/resources/data/tacztycoon/...        recipes, prices, shop, loot tables
  src/main/resources/data/minecraft/tags/...    mineable tag
  src/main/java/com/tacztycoon/registry/GeneratedItems.java
  GUIDE.md                                      player-facing production & price guide
"""
import json
import os
import shutil
import sys
from collections import OrderedDict

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import textures as TX  # noqa: E402

MODID = 'tacztycoon'
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
RES = os.path.join(ROOT, 'src/main/resources')
ASSETS = os.path.join(RES, 'assets', MODID)
DATA = os.path.join(RES, 'data', MODID)
JAVA_GEN = os.path.join(ROOT, 'src/main/java/com/tacztycoon/registry/GeneratedItems.java')

TIERS = ['scrap', 'standard', 'military', 'elite']
TIER_LABEL = {'scrap': 'Scrap', 'standard': 'Standard', 'military': 'Military-Grade', 'elite': 'Elite'}
TIER_NUM = {t: i + 1 for i, t in enumerate(TIERS)}
TIER_RARITY = {'scrap': 'COMMON', 'standard': 'UNCOMMON', 'military': 'RARE', 'elite': 'EPIC'}
PART_LABEL = {'barrel': 'Barrel', 'receiver': 'Receiver', 'trigger_group': 'Trigger Group', 'stock': 'Stock'}


def m(path):
    return f'{MODID}:{path}'


def I(item):
    return {'item': item}


def T(tag):
    return {'tag': tag}


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write('\n')


# =====================================================================
# 1. ITEMS
# =====================================================================
ITEMS = OrderedDict()   # id -> dict(name, tier, rarity, desc, texture=callable->Image)
LANG = OrderedDict()


def item(iid, name, tier=0, rarity='COMMON', desc=None, tex=None, stack=64):
    ITEMS[iid] = dict(name=name, tier=tier, rarity=rarity, desc=desc, tex=tex, stack=stack)


P = TX.TIER_PALETTES
MP = TX.MATERIAL_PALETTES

# --- materials
item('gun_steel_ingot', 'Gun Steel Ingot', desc='Carbon-hardened iron. The backbone of every Standard gun.',
     tex=lambda: TX.from_rows(TX.INGOT_ROWS).render(MP['gun_steel']))
item('gun_steel_sheet', 'Gun Steel Sheet', desc='Pressed gun steel for receivers and magazines.',
     tex=lambda: TX.from_rows(TX.SHEET_ROWS).render(MP['gun_steel']))
item('polymer_sheet', 'Tactical Polymer', rarity='UNCOMMON', desc='Light, tough furniture material for Military-Grade guns.',
     tex=lambda: TX.from_rows(TX.SHEET_ROWS).render(MP['polymer']))
item('tactical_alloy_ingot', 'Tactical Alloy Ingot', rarity='RARE', desc='Diamond-infused gun steel. Elite tier only.',
     tex=lambda: TX.from_rows(TX.INGOT_ROWS, gem=True).render(MP['tactical_alloy']))
item('tactical_alloy_sheet', 'Tactical Alloy Sheet', rarity='RARE', desc='Pressed tactical alloy.',
     tex=lambda: TX.from_rows(TX.SHEET_ROWS, gem=True).render(MP['tactical_alloy']))
item('smokeless_powder', 'Smokeless Powder', desc='Cleaner, denser propellant. Works anywhere gunpowder does.',
     tex=lambda: TX.from_rows(TX.POWDER_ROWS, auto_outline=True).render(MP['powder']))

# --- gun parts per tier (+ transitional items for sequenced assembly)
for t in TIERS:
    pal_ = P[t]
    item(f'{t}_barrel', f'{TIER_LABEL[t]} Barrel', tier=TIER_NUM[t], rarity=TIER_RARITY[t],
         tex=(lambda p=pal_: TX.barrel().render(p)))
    item(f'{t}_receiver', f'{TIER_LABEL[t]} Receiver', tier=TIER_NUM[t], rarity=TIER_RARITY[t],
         tex=(lambda p=pal_: TX.receiver().render(p)))
    item(f'{t}_trigger_group', f'{TIER_LABEL[t]} Trigger Group', tier=TIER_NUM[t], rarity=TIER_RARITY[t],
         tex=(lambda p=pal_: TX.trigger_group().render(p)))
    item(f'{t}_stock', f'{TIER_LABEL[t]} Stock', tier=TIER_NUM[t], rarity=TIER_RARITY[t],
         tex=(lambda p=pal_: TX.stock().render(p)))
for t in ['standard', 'military', 'elite']:
    pal_ = P[t]
    item(f'incomplete_{t}_barrel', f'Incomplete {TIER_LABEL[t]} Barrel', tier=TIER_NUM[t], stack=1,
         tex=(lambda p=pal_: TX.unfinished(TX.barrel()).render(p)))
    item(f'incomplete_{t}_trigger_group', f'Incomplete {TIER_LABEL[t]} Trigger Group', tier=TIER_NUM[t], stack=1,
         tex=(lambda p=pal_: TX.unfinished(TX.trigger_group()).render(p)))

# --- ammunition components
item('pistol_casings', 'Pistol Casings', desc='A batch of short brass cases.',
     tex=lambda: TX.casings('pistol').render(MP['brass']))
item('rifle_casings', 'Rifle Casings', desc='A batch of bottleneck rifle cases.',
     tex=lambda: TX.casings('rifle').render(MP['brass']))
item('heavy_casings', 'Heavy Casings', rarity='UNCOMMON', desc='Big-bore cases for anti-materiel rounds.',
     tex=lambda: TX.casings('heavy').render(MP['brass']))
item('shotgun_hulls', 'Shotgun Hulls', desc='Empty shells with brass bases.',
     tex=lambda: TX.shotgun_hulls().render({**MP['shell_red'], 'a': MP['brass']['d'], 'A': MP['brass']['l'], 'B': MP['brass']['h']}))
item('incomplete_cartridge', 'Incomplete Cartridge', stack=1,
     tex=lambda: TX.incomplete_cartridge().render(MP['brass']))

BAND_COLORS = {'blue': '#2f5fd0', 'silver': '#d7dde5', 'green': '#2e9e44', 'yellow': '#e3c12c',
               'red': '#c22a2a', 'black': '#141414', 'purple': '#7b3fc4'}

# ammo_id: family, bullet item, bullet sprite, tip colour, hand yield, create yield, label, tier, guns
CALIBERS = OrderedDict([
    ('9mm',    dict(family='pistol',  bullet='bullet_9mm',    shape='small',  band=None,     hand=6, create=16, label='9mm', tier=1)),
    ('45acp',  dict(family='pistol',  bullet='bullet_45acp',  shape='small',  band=None,     hand=5, create=14, label='.45 ACP', tier=1)),
    ('12g',    dict(family='shotgun', bullet='buckshot',      shape=None,     band=None,     hand=4, create=10, label='12 Gauge', tier=1)),
    ('50ae',   dict(family='pistol',  bullet='bullet_50ae',   shape='magnum', band=None,     hand=3, create=8,  label='.50 AE', tier=2)),
    ('762x39', dict(family='rifle',   bullet='bullet_762x39', shape='rifle',  band=None,     hand=4, create=12, label='7.62x39mm', tier=2)),
    ('556x45', dict(family='rifle',   bullet='bullet_556x45', shape='rifle',  band='green',  hand=4, create=12, label='5.56x45mm', tier=2)),
    ('57x28',  dict(family='pistol',  bullet='bullet_57x28',  shape='small',  band='blue',   hand=6, create=16, label='5.7x28mm', tier=3)),
    ('357mag', dict(family='pistol',  bullet='bullet_357mag', shape='magnum', band='silver', hand=3, create=8,  label='.357 Magnum', tier=3)),
    ('58x42',  dict(family='rifle',   bullet='bullet_58x42',  shape='rifle',  band='yellow', hand=4, create=12, label='5.8x42mm', tier=3)),
    ('308',    dict(family='rifle',   bullet='bullet_308',    shape='full',   band='red',    hand=3, create=9,  label='.308 Winchester', tier=3)),
    ('30_06',  dict(family='rifle',   bullet='bullet_30_06',  shape='full',   band='black',  hand=3, create=8,  label='.30-06 Springfield', tier=3)),
    ('338',    dict(family='heavy',   bullet='bullet_338',    shape='heavy',  band='purple', hand=2, create=5,  label='.338 Lapua', tier=4)),
    ('50bmg',  dict(family='heavy',   bullet='bullet_50bmg',  shape='heavy',  band='black',  hand=1, create=4,  label='.50 BMG', tier=4)),
])
FAMILY_CASING = {'pistol': 'pistol_casings', 'rifle': 'rifle_casings', 'heavy': 'heavy_casings', 'shotgun': 'shotgun_hulls'}

for aid, c in CALIBERS.items():
    if c['bullet'] == 'buckshot':
        continue
    bp = dict(MP['copper'])
    band = None
    if c['band']:
        bp['x'] = TX.hexc(BAND_COLORS[c['band']])
        band = 'x'
    item(c['bullet'], f"{c['label']} Bullet Heads", desc=f"Projectiles for {c['label']} rounds.",
         tex=(lambda s=c['shape'], b=band, p=bp: TX.bullets(s, b).render(p)))
item('buckshot', 'Buckshot', desc='Pellets for 12 gauge shells.', tex=lambda: TX.buckshot().render(MP['lead']))

ITEM_ORDER = list(ITEMS.keys())

# =====================================================================
# 2. COSTS (dollars) — mirror the shop prices so production is always profitable
# =====================================================================
COST = {
    'forge:ingots/iron': 6.0, 'forge:nuggets/iron': 0.7, 'forge:plates/iron': 6.5,
    'forge:ingots/copper': 3.0, 'forge:ingots/brass': 8.0, 'forge:ingots/gold': 12.0,
    'forge:gems/diamond': 120.0, 'forge:obsidian': 8.0, 'minecraft:coals': 2.0, 'forge:gunpowder': 4.0,
    'minecraft:planks': 0.75, 'minecraft:logs': 3.0, 'forge:rods/wooden': 0.4, 'forge:slimeballs': 6.0,
    'minecraft:dried_kelp': 0.5, 'minecraft:spyglass': 30.0, 'minecraft:tnt': 25.0,
    'create:andesite_alloy': 4.0, 'create:cogwheel': 3.0, 'create:shaft': 1.0,
    'create:precision_mechanism': 60.0, 'create:electron_tube': 12.0,
    'forge:ingots/lead': 4.0, 'forge:ingots/steel': 12.0, 'forge:circuits/basic': 15.0, 'forge:circuits/advanced': 40.0,
}


def setcost(key, value):
    COST[key] = round(value, 4)


def c(key):
    return COST[key]


# =====================================================================
# 3. RECIPES
# =====================================================================
RECIPES = OrderedDict()           # relative path -> json
SEQ_FIRST_STEPS = {}              # (base, first type, first extra) uniqueness guard
SHAPED_SIGS = {}                  # uniqueness guard for shaped / mechanical patterns
GUIDE_PARTS = []                  # rows for GUIDE.md


def ns_of(s):
    return s.split(':', 1)[0] if ':' in s else 'minecraft'


def collect_namespaces(obj, out):
    if isinstance(obj, dict):
        for k, v in obj.items():
            if k in ('item', 'type') and isinstance(v, str):
                out.add(ns_of(v))
            elif k == 'result' and isinstance(v, str):
                out.add(ns_of(v))
            else:
                collect_namespaces(v, out)
    elif isinstance(obj, list):
        for v in obj:
            collect_namespaces(v, out)


def add_recipe(path, obj, extra_conditions=None):
    nss = set()
    collect_namespaces(obj, nss)
    conds = [{'type': 'forge:mod_loaded', 'modid': ns} for ns in sorted(nss) if ns in ('create', 'mekanism', 'tacz')]
    if extra_conditions:
        conds += extra_conditions
    out = OrderedDict()
    if conds:
        out['conditions'] = conds
    out.update(obj)
    if path in RECIPES:
        raise SystemExit(f'duplicate recipe path {path}')
    RECIPES[path] = out


NOT_MEKANISM = {'type': 'forge:not', 'value': {'type': 'forge:mod_loaded', 'modid': 'mekanism'}}
HAS_MEKANISM = {'type': 'forge:mod_loaded', 'modid': 'mekanism'}


def tag_present(tag):
    return {'type': 'forge:not', 'value': {'type': 'forge:tag_empty', 'tag': tag}}


def result(itemid, count=1, nbt=None):
    r = OrderedDict([('item', itemid)])
    if count != 1:
        r['count'] = count
    if nbt is not None:
        r['nbt'] = nbt
    return r


def shaped(path, pattern, key, res, mechanical=False, extra_conditions=None):
    sig = (mechanical, tuple(pattern), tuple(sorted((k, json.dumps(v, sort_keys=True)) for k, v in key.items())))
    if sig in SHAPED_SIGS:
        raise SystemExit(f'pattern clash: {path} vs {SHAPED_SIGS[sig]}')
    SHAPED_SIGS[sig] = path
    width = {len(r) for r in pattern}
    assert len(width) == 1, (path, pattern)
    if not mechanical:
        assert len(pattern) <= 3 and len(pattern[0]) <= 3, path
    for row in pattern:
        for ch in row:
            assert ch == ' ' or ch in key, (path, ch)
    obj = OrderedDict()
    obj['type'] = 'create:mechanical_crafting' if mechanical else 'minecraft:crafting_shaped'
    if not mechanical:
        obj['category'] = 'misc'
    else:
        obj['acceptMirrored'] = False
    obj['pattern'] = pattern
    obj['key'] = key
    obj['result'] = res
    add_recipe(path, obj, extra_conditions)


def shapeless(path, ingredients, res, extra_conditions=None):
    add_recipe(path, OrderedDict([('type', 'minecraft:crafting_shapeless'), ('category', 'misc'),
                                  ('ingredients', ingredients), ('result', res)]), extra_conditions)


def stonecut(path, ingredient, out, count, extra_conditions=None):
    add_recipe(path, OrderedDict([('type', 'minecraft:stonecutting'), ('ingredient', ingredient),
                                  ('result', out), ('count', count)]), extra_conditions)


def create_proc(path, rtype, ingredients, results, heat=None, time=None, extra_conditions=None):
    obj = OrderedDict([('type', f'create:{rtype}')])
    if heat:
        obj['heatRequirement'] = heat
    obj['ingredients'] = ingredients
    if time:
        obj['processingTime'] = time
    obj['results'] = results
    add_recipe(path, obj, extra_conditions)


def seq_step(kind, transitional, extra=None):
    step = OrderedDict([('type', f'create:{kind}')])
    ings = [I(transitional)]
    if extra is not None:
        ings.append(extra)
    step['ingredients'] = ings
    if kind == 'cutting':
        step['processingTime'] = 50
    step['results'] = [I(transitional)]
    return step


def sequenced(path, base, transitional, steps, results, loops=1, extra_conditions=None):
    """steps: list of (kind, extra_ingredient_or_None)."""
    first = (json.dumps(base, sort_keys=True), steps[0][0], json.dumps(steps[0][1], sort_keys=True))
    if first in SEQ_FIRST_STEPS:
        raise SystemExit(f'sequenced clash: {path} vs {SEQ_FIRST_STEPS[first]}')
    SEQ_FIRST_STEPS[first] = path
    obj = OrderedDict([
        ('type', 'create:sequenced_assembly'),
        ('ingredient', base),
        ('loops', loops),
        ('results', results),
        ('sequence', [seq_step(k, transitional, e) for k, e in steps]),
        ('transitionalItem', I(transitional)),
    ])
    add_recipe(path, obj, extra_conditions)


def mek_infuse(path, item_in, infuse_tag, amount, out, count=1):
    add_recipe(path, OrderedDict([
        ('type', 'mekanism:metallurgic_infusing'),
        ('chemicalInput', OrderedDict([('amount', amount), ('tag', infuse_tag)])),
        ('itemInput', {'ingredient': item_in}),
        ('output', result(out, count)),
    ]))


POWDER = [T('forge:gunpowder'), I(m('smokeless_powder'))]

# ---------------------------------------------------------- materials
create_proc('materials/gun_steel_ingot_mixing', 'mixing',
            [T('forge:ingots/iron'), T('forge:ingots/iron'), T('minecraft:coals')],
            [result(m('gun_steel_ingot'))], heat='heated')
mek_infuse('materials/gun_steel_ingot_infusing', T('forge:ingots/steel'), 'mekanism:carbon', 10, m('gun_steel_ingot'), 2)
setcost(m('gun_steel_ingot'), 2 * c('forge:ingots/iron') + c('minecraft:coals'))

create_proc('materials/gun_steel_sheet', 'pressing', [I(m('gun_steel_ingot'))], [result(m('gun_steel_sheet'))])
setcost(m('gun_steel_sheet'), c(m('gun_steel_ingot')))

create_proc('materials/polymer_sheet_mixing', 'mixing',
            [I('minecraft:dried_kelp')] * 4 + [T('forge:slimeballs'), T('minecraft:coals')],
            [result(m('polymer_sheet'), 2)], heat='heated')
create_proc('materials/polymer_sheet_from_hdpe', 'pressing', [I('mekanism:hdpe_sheet')], [result(m('polymer_sheet'), 3)])
setcost(m('polymer_sheet'), (4 * c('minecraft:dried_kelp') + c('forge:slimeballs') + c('minecraft:coals')) / 2)

create_proc('materials/tactical_alloy_ingot_mixing', 'mixing',
            [I(m('gun_steel_ingot')), T('forge:gems/diamond'), T('forge:obsidian'), T('forge:obsidian')],
            [result(m('tactical_alloy_ingot'), 2)], heat='superheated')
mek_infuse('materials/tactical_alloy_ingot_infusing', I(m('gun_steel_ingot')), 'mekanism:diamond', 10, m('tactical_alloy_ingot'))
setcost(m('tactical_alloy_ingot'), (c(m('gun_steel_ingot')) + c('forge:gems/diamond') + 2 * c('forge:obsidian')) / 2)

create_proc('materials/tactical_alloy_sheet', 'pressing', [I(m('tactical_alloy_ingot'))], [result(m('tactical_alloy_sheet'))])
setcost(m('tactical_alloy_sheet'), c(m('tactical_alloy_ingot')))

create_proc('materials/smokeless_powder_mixing', 'mixing',
            [T('forge:gunpowder'), T('forge:gunpowder'), T('minecraft:coals')], [result(m('smokeless_powder'), 3)])
mek_infuse('materials/smokeless_powder_infusing', T('forge:gunpowder'), 'mekanism:carbon', 10, m('smokeless_powder'), 2)
setcost(m('smokeless_powder'), (2 * c('forge:gunpowder') + c('minecraft:coals')) / 3)

# ---------------------------------------------------------- casings & bullets (stonecutter or filtered Mechanical Saw)
CASING_YIELD = {
    'pistol_casings': [('forge:ingots/copper', 2), ('forge:ingots/brass', 5)],
    'rifle_casings': [('forge:ingots/copper', 1), ('forge:ingots/brass', 3)],
    'heavy_casings': [('forge:ingots/brass', 1)],
    'shotgun_hulls': [('forge:ingots/copper', 2), ('forge:ingots/brass', 4)],
}
for cas, srcs in CASING_YIELD.items():
    for tag, n in srcs:
        stonecut(f'ammo/casings/{cas}_from_{tag.split("/")[-1]}', T(tag), m(cas), n)
    setcost(m(cas), c(srcs[0][0]) / srcs[0][1])

BULLET_SOURCES = {
    'small': [('forge:ingots/copper', 3), ('forge:ingots/lead', 6)],
    'magnum': [('forge:ingots/copper', 2), ('forge:ingots/lead', 4)],
    'rifle': [('forge:ingots/copper', 2), ('forge:ingots/lead', 4)],
    'full': [('forge:ingots/copper', 1), ('forge:ingots/lead', 3)],
    'heavy': [('forge:ingots/lead', 2), (m('gun_steel_ingot'), 2)],
    'buck': [('forge:ingots/iron', 2), ('forge:ingots/lead', 4)],
}
for aid, cal in CALIBERS.items():
    shape = cal['shape'] or 'buck'
    bullet = cal['bullet']
    for src, n in BULLET_SOURCES[shape]:
        ing = I(src) if src.startswith(MODID) else T(src)
        cond = [tag_present(src)] if src == 'forge:ingots/lead' else None
        stonecut(f'ammo/bullets/{bullet}_from_{src.split("/")[-1].split(":")[-1]}', ing, m(bullet), n, cond)
    basis = [(s, n) for s, n in BULLET_SOURCES[shape] if s != 'forge:ingots/lead'] or BULLET_SOURCES[shape]
    if shape == 'heavy':
        setcost(m(bullet), (c('forge:ingots/lead') / 2 + c(m('gun_steel_ingot')) / 2) / 2)
    else:
        setcost(m(bullet), c(basis[0][0]) / basis[0][1])


def ammo_nbt(aid):
    return '{AmmoId:"tacz:%s"}' % aid


AMMO_PRICE = {}
GUIDE_AMMO = []
for aid, cal in CALIBERS.items():
    casing = FAMILY_CASING[cal['family']]
    bullet = cal['bullet']
    shapeless(f'ammo/hand/{aid}', [I(m(casing)), I(m(bullet)), POWDER],
              result('tacz:ammo', cal['hand'], ammo_nbt(aid)))
    sequenced(f'ammo/assembly/{aid}', I(m(casing)), m('incomplete_cartridge'),
              [('deploying', I(m(bullet))), ('deploying', POWDER), ('pressing', None)],
              [result('tacz:ammo', cal['create'], ammo_nbt(aid))])
    hand_cost = (c(m(casing)) + c(m(bullet)) + c('forge:gunpowder')) / cal['hand']
    create_cost = (c(m(casing)) + c(m(bullet)) + c(m('smokeless_powder'))) / cal['create']
    AMMO_PRICE[aid] = round(max(0.05, hand_cost * 1.25), 2)
    GUIDE_AMMO.append((cal['label'], aid, TIER_LABEL[TIERS[cal['tier'] - 1]], casing, bullet,
                       cal['hand'], cal['create'], hand_cost, create_cost, AMMO_PRICE[aid]))

# rockets & grenades (mechanical crafting)
shaped('ammo/rpg_rocket', [' A ', 'ATA', ' S '],
       {'A': I(m('tactical_alloy_sheet')), 'T': I('minecraft:tnt'), 'S': I(m('smokeless_powder'))},
       result('tacz:ammo', 2, ammo_nbt('rpg_rocket')), mechanical=True)
rocket_cost = (4 * c(m('tactical_alloy_sheet')) + c('minecraft:tnt') + c(m('smokeless_powder'))) / 2
AMMO_PRICE['rpg_rocket'] = round(rocket_cost * 1.25, 2)
shaped('ammo/40mm', ['STS', ' P '],
       {'S': I(m('gun_steel_sheet')), 'T': I('minecraft:tnt'), 'P': I(m('smokeless_powder'))},
       result('tacz:ammo', 4, ammo_nbt('40mm')), mechanical=True)
gren_cost = (2 * c(m('gun_steel_sheet')) + c('minecraft:tnt') + c(m('smokeless_powder'))) / 4
AMMO_PRICE['40mm'] = round(gren_cost * 1.25, 2)
GUIDE_AMMO.append(('RPG-7 Rocket', 'rpg_rocket', 'Elite', 'Mechanical Crafting', '-', 2, 2, rocket_cost, rocket_cost, AMMO_PRICE['rpg_rocket']))
GUIDE_AMMO.append(('40mm Grenade', '40mm', 'Elite', 'Mechanical Crafting', '-', 4, 4, gren_cost, gren_cost, AMMO_PRICE['40mm']))

# ---------------------------------------------------------- gun parts
GS = I(m('gun_steel_sheet'))
PS = I(m('polymer_sheet'))
AS = I(m('tactical_alloy_sheet'))
PM = I('create:precision_mechanism')
ET = I('create:electron_tube')


def part_row(itemid, machine, inputs, cost):
    setcost(m(itemid), cost)
    GUIDE_PARTS.append((ITEMS[itemid]['name'], machine, inputs, cost))


# Scrap tier: crafting table + Create iron sheets
shaped('parts/scrap_barrel', ['SSS'], {'S': T('forge:plates/iron')}, result(m('scrap_barrel')))
part_row('scrap_barrel', 'Crafting Table', '3 Iron Sheets', 3 * c('forge:plates/iron'))
shaped('parts/scrap_receiver', ['SS', 'SI'], {'S': T('forge:plates/iron'), 'I': T('forge:ingots/iron')}, result(m('scrap_receiver')))
part_row('scrap_receiver', 'Crafting Table', '3 Iron Sheets, Iron Ingot', 3 * c('forge:plates/iron') + c('forge:ingots/iron'))
shaped('parts/scrap_trigger_group', ['SN', 'N '], {'S': T('forge:plates/iron'), 'N': T('forge:nuggets/iron')}, result(m('scrap_trigger_group')))
part_row('scrap_trigger_group', 'Crafting Table', 'Iron Sheet, 2 Iron Nuggets', c('forge:plates/iron') + 2 * c('forge:nuggets/iron'))
shaped('parts/scrap_stock', ['PPP', 'S  '], {'P': T('minecraft:planks'), 'S': T('forge:rods/wooden')}, result(m('scrap_stock')))
part_row('scrap_stock', 'Crafting Table', '3 Planks, Stick', 3 * c('minecraft:planks') + c('forge:rods/wooden'))

# Standard tier: gun steel, saw + deployer + press lines, mechanical crafters
sequenced('parts/standard_barrel', I(m('gun_steel_ingot')), m('incomplete_standard_barrel'),
          [('cutting', None), ('deploying', T('forge:plates/iron')), ('pressing', None)],
          [result(m('standard_barrel'))], loops=2)
part_row('standard_barrel', 'Sequenced Assembly (Saw > Deployer > Press, x2)', 'Gun Steel Ingot, 2 Iron Sheets',
         c(m('gun_steel_ingot')) + 2 * c('forge:plates/iron'))
shaped('parts/standard_receiver', ['SSA', 'SCS'], {'S': GS, 'A': I('create:andesite_alloy'), 'C': I('create:cogwheel')},
       result(m('standard_receiver')), mechanical=True)
part_row('standard_receiver', 'Mechanical Crafting', '4 Gun Steel Sheets, Andesite Alloy, Cogwheel',
         4 * c(m('gun_steel_sheet')) + c('create:andesite_alloy') + c('create:cogwheel'))
sequenced('parts/standard_trigger_group', GS, m('incomplete_standard_trigger_group'),
          [('deploying', I('create:shaft')), ('deploying', T('forge:nuggets/iron')), ('pressing', None)],
          [result(m('standard_trigger_group'))])
part_row('standard_trigger_group', 'Sequenced Assembly (Deployer x2 > Press)', 'Gun Steel Sheet, Shaft, Iron Nugget',
         c(m('gun_steel_sheet')) + c('create:shaft') + c('forge:nuggets/iron'))
shaped('parts/standard_stock', ['PPPS', 'PP  '], {'P': T('minecraft:planks'), 'S': GS}, result(m('standard_stock')), mechanical=True)
part_row('standard_stock', 'Mechanical Crafting', '5 Planks, Gun Steel Sheet', 5 * c('minecraft:planks') + c(m('gun_steel_sheet')))

# Military tier: upgrades standard parts, needs precision mechanisms + polymer
sequenced('parts/military_barrel', I(m('standard_barrel')), m('incomplete_military_barrel'),
          [('deploying', GS), ('cutting', None), ('pressing', None)],
          [result(m('military_barrel'))], loops=2)
part_row('military_barrel', 'Sequenced Assembly (Deployer > Saw > Press, x2)', 'Standard Barrel, 2 Gun Steel Sheets',
         c(m('standard_barrel')) + 2 * c(m('gun_steel_sheet')))
shaped('parts/military_receiver', ['PSSP', 'MRES', 'PSSP'],
       {'P': PS, 'S': GS, 'M': PM, 'R': I(m('standard_receiver')), 'E': ET}, result(m('military_receiver')), mechanical=True)
part_row('military_receiver', 'Mechanical Crafting', 'Standard Receiver, 5 Gun Steel Sheets, 4 Polymer, Precision Mechanism, Electron Tube',
         c(m('standard_receiver')) + 5 * c(m('gun_steel_sheet')) + 4 * c(m('polymer_sheet')) + c('create:precision_mechanism') + c('create:electron_tube'))
sequenced('parts/military_trigger_group', I(m('standard_trigger_group')), m('incomplete_military_trigger_group'),
          [('deploying', PM), ('deploying', GS), ('pressing', None)],
          [result(m('military_trigger_group'))])
part_row('military_trigger_group', 'Sequenced Assembly (Deployer x2 > Press)', 'Standard Trigger Group, Precision Mechanism, Gun Steel Sheet',
         c(m('standard_trigger_group')) + c('create:precision_mechanism') + c(m('gun_steel_sheet')))
shaped('parts/military_stock', ['PPPS', 'PP  '], {'P': PS, 'S': GS}, result(m('military_stock')), mechanical=True)
part_row('military_stock', 'Mechanical Crafting', '5 Polymer, Gun Steel Sheet', 5 * c(m('polymer_sheet')) + c(m('gun_steel_sheet')))

# Elite tier: tactical alloy; Mekanism circuits when Mekanism is installed
sequenced('parts/elite_barrel', I(m('military_barrel')), m('incomplete_elite_barrel'),
          [('deploying', AS), ('cutting', None), ('pressing', None)],
          [result(m('elite_barrel'))], loops=3)
part_row('elite_barrel', 'Sequenced Assembly (Deployer > Saw > Press, x3)', 'Military Barrel, 3 Tactical Alloy Sheets',
         c(m('military_barrel')) + 3 * c(m('tactical_alloy_sheet')))
for variant, circuit, cond in [('mekanism', T('forge:circuits/advanced'), HAS_MEKANISM), ('create', PM, NOT_MEKANISM)]:
    shaped(f'parts/elite_receiver_{variant}', [' AAA ', 'AMRMA', ' ECE '],
           {'A': AS, 'M': PM, 'R': I(m('military_receiver')), 'E': ET, 'C': circuit},
           result(m('elite_receiver')), mechanical=True, extra_conditions=[cond])
part_row('elite_receiver', 'Mechanical Crafting', 'Military Receiver, 5 Tactical Alloy Sheets, 2 Precision Mechanisms, 2 Electron Tubes, Advanced Control Circuit*',
         c(m('military_receiver')) + 5 * c(m('tactical_alloy_sheet')) + 2 * c('create:precision_mechanism') + 2 * c('create:electron_tube') + c('forge:circuits/advanced'))
for variant, circuit, cond in [('mekanism', T('forge:circuits/basic'), HAS_MEKANISM), ('create', ET, NOT_MEKANISM)]:
    sequenced(f'parts/elite_trigger_group_{variant}', I(m('military_trigger_group')), m('incomplete_elite_trigger_group'),
              [('deploying', circuit), ('deploying', AS), ('pressing', None)],
              [result(m('elite_trigger_group'))], extra_conditions=[cond])
part_row('elite_trigger_group', 'Sequenced Assembly (Deployer x2 > Press)', 'Military Trigger Group, Basic Control Circuit*, Tactical Alloy Sheet',
         c(m('military_trigger_group')) + c('forge:circuits/basic') + c(m('tactical_alloy_sheet')))
shaped('parts/elite_stock', ['PPPA', 'PP  '], {'P': PS, 'A': AS}, result(m('elite_stock')), mechanical=True)
part_row('elite_stock', 'Mechanical Crafting', '5 Polymer, Tactical Alloy Sheet', 5 * c(m('polymer_sheet')) + c(m('tactical_alloy_sheet')))

# ---------------------------------------------------------- guns
EXTRA = {
    'I': ('forge:ingots/iron', T('forge:ingots/iron')), 'C': ('forge:ingots/copper', T('forge:ingots/copper')),
    'G': ('forge:ingots/gold', T('forge:ingots/gold')), 'N': ('forge:plates/iron', T('forge:plates/iron')),
    'L': ('minecraft:logs', T('minecraft:logs')), 'S': (m('gun_steel_sheet'), GS), 'P': (m('polymer_sheet'), PS),
    'A': (m('tactical_alloy_sheet'), AS), 'Y': ('minecraft:spyglass', I('minecraft:spyglass')),
}
PART_LETTER = {'R': 'receiver', 'B': 'barrel', 'T': 'trigger_group', 'K': 'stock'}

# gun id, tier, ammo, fire mode (first in TaCZ data), pattern, display name, role
GUNS = [
    ('glock_17', 'scrap', '9mm', 'SEMI', ['RB', 'T '], 'Glock 17', 'Pistol'),
    ('cz75', 'scrap', '9mm', 'AUTO', ['RB', 'TC'], 'CZ 75', 'Pistol'),
    ('m1911', 'scrap', '45acp', 'SEMI', ['RB', 'TI'], 'M1911', 'Pistol'),
    ('uzi', 'scrap', '9mm', 'AUTO', ['RRB', 'TN '], 'UZI', 'SMG'),
    ('db_short', 'scrap', '12g', 'BURST', ['KRB', ' TB'], 'DB-2 Durin', 'Shotgun'),

    ('p320', 'standard', '45acp', 'SEMI', ['RB', 'T '], 'P320', 'Pistol'),
    ('deagle', 'standard', '50ae', 'SEMI', ['RBB', 'TG '], 'Deagle 50', 'Pistol'),
    ('hk_mp5a5', 'standard', '9mm', 'AUTO', ['RRB', 'TS '], 'HK-MP5A5', 'SMG'),
    ('ump45', 'standard', '45acp', 'AUTO', ['RRB', 'TSS'], 'UMP45', 'SMG'),
    ('m870', 'standard', '12g', 'SEMI', ['KRBB', ' T  '], 'M870', 'Shotgun'),
    ('db_long', 'standard', '12g', 'SEMI', ['KRBB', ' TBB'], 'DB-4 Ursus', 'Shotgun'),
    ('sks_tactical', 'standard', '762x39', 'SEMI', ['KRBB', ' TL '], 'SKS Tactical', 'DMR'),
    ('ak47', 'standard', '762x39', 'AUTO', ['KRBL', ' TS '], 'AKM', 'Rifle'),
    ('type_81', 'standard', '762x39', 'AUTO', ['KRBL', ' TSS'], 'Type 81-1', 'Rifle'),
    ('m16a1', 'standard', '556x45', 'AUTO', ['KRBS', ' TS '], 'M16A1', 'Rifle'),

    ('vector45', 'military', '45acp', 'AUTO', ['RRB', 'TP '], 'Vector', 'SMG'),
    ('p90', 'military', '57x28', 'AUTO', ['PRRB', 'PT  '], 'P90', 'SMG'),
    ('deagle_golden', 'military', '357mag', 'SEMI', ['RBB', 'TGG'], 'Golden Deagle .357', 'Pistol'),
    ('m4a1', 'military', '556x45', 'AUTO', ['KRBS', ' TP '], 'M4A1', 'Rifle'),
    ('hk416d', 'military', '556x45', 'AUTO', ['KRBS', ' TSP'], 'HK-416', 'Rifle'),
    ('m16a4', 'military', '556x45', 'BURST', ['KRBB', ' TS '], 'M16A4', 'Rifle'),
    ('scar_l', 'military', '556x45', 'AUTO', ['KRBP', ' TS '], 'SCAR-L', 'Rifle'),
    ('aug', 'military', '556x45', 'AUTO', ['KRBY', ' TS '], 'AUG', 'Rifle'),
    ('qbz_95', 'military', '58x42', 'AUTO', ['KRB', 'PTS'], 'QBZ-95', 'Rifle'),
    ('rpk', 'military', '762x39', 'AUTO', ['KRBB', ' TSS'], 'RPK', 'LMG'),
    ('mk14', 'military', '308', 'SEMI', ['KRBBY', ' TS  '], 'MK14 EBR', 'DMR'),
    ('hk_g3', 'military', '308', 'SEMI', ['KRBBS', ' TS  '], 'HK G3', 'Rifle'),
    ('m700', 'military', '30_06', 'SEMI', ['KRBBY', ' T   '], 'M700', 'Sniper'),

    ('scar_h', 'elite', '308', 'SEMI', ['KRBA', ' TAP'], 'SCAR-H', 'Rifle'),
    ('aa12', 'elite', '12g', 'SEMI', ['KRBB', ' TAA'], 'AA-12', 'Shotgun'),
    ('m249', 'elite', '556x45', 'AUTO', ['KRBBA', ' TAAA'], 'M249', 'LMG'),
    ('ai_awp', 'elite', '338', 'SEMI', ['KRBBY', ' TA  '], 'AI AWM', 'Sniper'),
    ('m95', 'elite', '50bmg', 'SEMI', ['KRBBBY', ' TA   '], 'M95 .50', 'Sniper'),
    ('m107', 'elite', '50bmg', 'SEMI', ['KRBBBY', ' TAA  '], 'M107 .50', 'Sniper'),
    ('rpg7', 'elite', 'rpg_rocket', 'SEMI', ['ABBRB', '  T  '], 'RPG-7', 'Launcher'),
    ('m320', 'elite', '40mm', 'SEMI', ['ARB', 'TK '], 'M320', 'Launcher'),
]
GUN_MARKUP = {'scrap': (2.2, 20), 'standard': (2.0, 75), 'military': (1.9, 200), 'elite': (1.8, 500)}
GUN_PRICE = {}
GUIDE_GUNS = []


def gun_nbt(gid, mode):
    return '{GunId:"tacz:%s",GunFireMode:"%s",GunCurrentAmmoCount:0,HasBulletInBarrel:0b}' % (gid, mode)


for gid, tier, ammo, mode, pattern, label, role in GUNS:
    key = OrderedDict()
    cost = 0.0
    letters = ''.join(pattern).replace(' ', '')
    for ch in sorted(set(letters)):
        if ch in PART_LETTER:
            pid = f'{tier}_{PART_LETTER[ch]}'
            key[ch] = I(m(pid))
            cost += letters.count(ch) * c(m(pid))
        else:
            ck, ing = EXTRA[ch]
            key[ch] = ing
            cost += letters.count(ch) * c(ck)
    mech = tier != 'scrap'
    shaped(f'guns/{tier}/{gid}', pattern, key, result('tacz:modern_kinetic_gun', 1, gun_nbt(gid, mode)), mechanical=mech)
    mult, flat = GUN_MARKUP[tier]
    price = round((cost * mult + flat) / 5) * 5
    GUN_PRICE[gid] = price
    GUIDE_GUNS.append((label, gid, TIER_LABEL[tier], role, ammo, 'Mechanical Crafters' if mech else 'Crafting Table', cost, price))

# ---------------------------------------------------------- business items
shapeless('business/arms_dealer_contract',
          [I('minecraft:paper'), I('minecraft:paper'), T('forge:ingots/gold'), T('forge:dyes/black')],
          result(m('arms_dealer_contract')))
shapeless('business/shopkeeper_contract',
          [I('minecraft:paper'), I('minecraft:paper'), T('forge:ingots/gold'), T('forge:dyes/green')],
          result(m('shopkeeper_contract')))
shaped('business/shipping_crate', ['PGP', 'PCP', 'PAP'],
       {'P': T('minecraft:planks'), 'G': T('forge:ingots/gold'), 'C': T('forge:chests/wooden'), 'A': I('create:andesite_casing')},
       result(m('shipping_crate')))

# =====================================================================
# 4. PRICES (what the Arms Dealer and the Shipping Crate pay)
# =====================================================================
price_entries = []
for gid, price in GUN_PRICE.items():
    price_entries.append(OrderedDict([('item', 'tacz:modern_kinetic_gun'), ('nbt', '{GunId:"tacz:%s"}' % gid), ('price', price)]))
for aid, price in AMMO_PRICE.items():
    price_entries.append(OrderedDict([('item', 'tacz:ammo'), ('nbt', '{AmmoId:"tacz:%s"}' % aid), ('price', price)]))
# fallbacks so guns/ammo from other gun packs can still be sold
price_entries.append(OrderedDict([('item', 'tacz:modern_kinetic_gun'), ('price', 50)]))
price_entries.append(OrderedDict([('item', 'tacz:ammo'), ('price', 0.25)]))

SELL_MARKUP = {'part': 1.15, 'material': 1.1}
for iid in ITEM_ORDER:
    if iid.startswith('incomplete_'):
        continue
    if m(iid) not in COST:
        continue
    kind = 'part' if ITEMS[iid]['tier'] else 'material'
    price_entries.append(OrderedDict([('item', m(iid)), ('price', round(c(m(iid)) * SELL_MARKUP[kind], 2))]))

# =====================================================================
# 5. SHOP (what the Shopkeeper sells). rank: 0 Street Hustler .. 4 Arms Tycoon
# =====================================================================
def offer(itemid, count, price, rank=0, nbt=None):
    o = OrderedDict([('item', itemid)])
    if count != 1:
        o['count'] = count
    if nbt:
        o['nbt'] = nbt
    o['price'] = price
    if rank:
        o['rank'] = rank
    return o


def attach(aid, price, rank):
    return offer('tacz:attachment', 1, price, rank, '{AttachmentId:"tacz:%s"}' % aid)


SHOP = OrderedDict()
SHOP['00_business'] = ('business', [
    offer(m('arms_dealer_contract'), 1, 150),
    offer(m('shopkeeper_contract'), 1, 150),
    offer(m('shipping_crate'), 1, 1500, 1),
])
SHOP['10_materials'] = ('materials', [
    offer('minecraft:iron_ingot', 16, 96), offer('minecraft:copper_ingot', 16, 48),
    offer('minecraft:coal', 16, 32), offer('minecraft:gunpowder', 16, 64),
    offer('minecraft:oak_log', 16, 48), offer('minecraft:string', 8, 8),
    offer('minecraft:redstone', 16, 48), offer('minecraft:gold_ingot', 8, 96),
    offer('create:zinc_ingot', 16, 80), offer('minecraft:dried_kelp', 32, 16),
    offer('minecraft:slime_ball', 8, 48), offer('minecraft:andesite', 64, 32),
    offer('create:brass_ingot', 16, 128, 1), offer('minecraft:obsidian', 8, 64, 1),
    offer('minecraft:blaze_rod', 4, 60, 1), offer('mekanism:ingot_lead', 16, 64, 1),
    offer('mekanism:ingot_osmium', 16, 96, 1), offer('mekanism:ingot_steel', 16, 192, 2),
    offer('minecraft:diamond', 1, 120, 2), offer('minecraft:tnt', 4, 100, 2),
    offer('minecraft:spyglass', 1, 30, 2), offer('minecraft:netherite_scrap', 1, 900, 4),
])
SHOP['20_create'] = ('create', [
    offer('create:andesite_alloy', 16, 64), offer('create:shaft', 16, 16), offer('create:cogwheel', 16, 48),
    offer('create:large_cogwheel', 8, 40), offer('create:water_wheel', 1, 20), offer('create:hand_crank', 1, 5),
    offer('create:mechanical_press', 1, 60), offer('create:depot', 1, 10), offer('create:basin', 1, 12),
    offer('create:belt_connector', 8, 24), offer('create:andesite_funnel', 4, 16), offer('create:andesite_casing', 8, 32),
    offer('create:gearbox', 1, 12), offer('create:encased_fan', 1, 30), offer('create:millstone', 1, 30),
    offer('create:wrench', 1, 10), offer('create:goggles', 1, 15),
    offer('create:mechanical_mixer', 1, 80, 1), offer('create:mechanical_saw', 1, 55, 1),
    offer('create:deployer', 1, 90, 1), offer('create:blaze_burner', 1, 150, 1),
    offer('create:mechanical_crafter', 4, 160, 1), offer('create:brass_casing', 8, 96, 1),
    offer('create:brass_funnel', 4, 40, 1), offer('create:electron_tube', 4, 48, 1),
    offer('create:large_water_wheel', 1, 60, 1), offer('create:windmill_bearing', 1, 40, 1),
    offer('create:white_sail', 8, 16, 1), offer('create:crushing_wheel', 2, 120, 1),
    offer('create:spout', 1, 70, 1), offer('create:item_drain', 1, 30, 1), offer('create:fluid_tank', 1, 30, 1),
    offer('create:mechanical_pump', 1, 25, 1), offer('create:fluid_pipe', 16, 32, 1),
    offer('create:chute', 8, 24, 1), offer('create:smart_chute', 1, 40, 1),
    offer('create:precision_mechanism', 1, 60, 2), offer('create:mechanical_arm', 1, 150, 2),
    offer('create:rotation_speed_controller', 1, 120, 2), offer('create:blaze_cake', 4, 80, 2),
    offer('create:item_vault', 4, 80, 2), offer('create:steam_engine', 1, 120, 2),
])
SHOP['30_mekanism'] = ('mekanism', [
    offer('mekanism:metallurgic_infuser', 1, 250, 1), offer('mekanism:enrichment_chamber', 1, 250, 1),
    offer('mekanism:crusher', 1, 250, 1), offer('mekanism:energized_smelter', 1, 250, 1),
    offer('mekanism:steel_casing', 1, 150, 1), offer('mekanism:basic_universal_cable', 16, 64, 1),
    offer('mekanism:basic_energy_cube', 1, 200, 1), offer('mekanismgenerators:heat_generator', 1, 200, 1),
    offer('mekanismgenerators:solar_generator', 1, 300, 1), offer('mekanism:configurator', 1, 50, 1),
    offer('mekanism:basic_control_circuit', 4, 60, 1), offer('mekanism:enriched_carbon', 16, 40, 1),
    offer('mekanism:pressurized_reaction_chamber', 1, 1200, 2), offer('mekanism:combiner', 1, 500, 2),
    offer('mekanismgenerators:wind_generator', 1, 600, 2), offer('mekanism:advanced_control_circuit', 4, 160, 2),
    offer('mekanism:hdpe_sheet', 8, 80, 2), offer('mekanism:alloy_infused', 8, 120, 2),
    offer('mekanism:elite_control_circuit', 4, 400, 3), offer('mekanism:alloy_reinforced', 8, 400, 3),
    offer('mekanism:upgrade_speed', 1, 250, 3), offer('mekanism:upgrade_energy', 1, 250, 3),
])
SHOP['40_gear'] = ('gear', [
    offer('tacz:target', 1, 20),
    attach('sight_rmr_dot', 120, 1), attach('sight_t1', 150, 1), attach('grip_vertical_military', 100, 1),
    attach('muzzle_brake_pioneer', 90, 1), attach('light_extended_mag_1', 120, 1), attach('extended_mag_1', 140, 1),
    attach('oem_stock_light', 80, 1), offer('tacz:ammo_box', 1, 150, 1),
    attach('scope_acog_ta31', 500, 2), attach('scope_retro_2x', 350, 2), attach('sight_exp3', 400, 2),
    attach('muzzle_silencer_ursus', 600, 2), attach('muzzle_compensator_trident', 400, 2),
    attach('grip_vertical_ranger', 350, 2), attach('light_extended_mag_2', 450, 2), attach('extended_mag_2', 500, 2),
    attach('stock_tactical_ar', 300, 2), attach('ammo_mod_fmj', 400, 2),
    attach('scope_elcan_4x', 1200, 3), attach('scope_lpvo_1_6', 1500, 3), attach('muzzle_silencer_vulture', 1500, 3),
    attach('sniper_extended_mag_2', 900, 3), attach('ammo_mod_hp', 900, 3), attach('ammo_mod_i', 1200, 3),
    attach('extended_mag_3', 1500, 3),
    attach('scope_standard_8x', 3000, 4), attach('ammo_mod_he', 4000, 4), attach('stock_militech_b5', 2000, 4),
])
SHOP['50_supplies'] = ('supplies', [
    offer('minecraft:bread', 16, 16), offer('minecraft:cooked_beef', 16, 40), offer('minecraft:torch', 32, 8),
    offer('minecraft:chest', 4, 8), offer('minecraft:oak_planks', 64, 32), offer('minecraft:cobblestone', 64, 16),
    offer('minecraft:glass', 32, 32), offer('minecraft:ladder', 16, 8), offer('minecraft:hopper', 1, 40),
    offer('minecraft:lantern', 8, 24), offer('minecraft:white_bed', 1, 20), offer('minecraft:iron_pickaxe', 1, 40),
    offer('minecraft:ender_pearl', 4, 80, 2), offer('minecraft:golden_apple', 1, 200, 2),
    offer('minecraft:diamond_pickaxe', 1, 500, 3), offer('minecraft:experience_bottle', 16, 400, 3),
    offer('minecraft:totem_of_undying', 1, 5000, 4), offer('minecraft:netherite_ingot', 1, 8000, 4),
    offer('minecraft:elytra', 1, 25000, 4),
])

# make sure shop prices for raw materials match the cost model
assert COST['forge:ingots/iron'] * 16 == 96

# =====================================================================
# 6. LANG
# =====================================================================
LANG['itemGroup.tacztycoon'] = 'TaCZ Tycoon'
LANG['item.tacztycoon.arms_dealer_contract'] = 'Arms Dealer Contract'
LANG['item.tacztycoon.arms_dealer_contract.desc'] = 'Use on a block to hire an Arms Dealer. He buys your guns, ammo and parts.'
LANG['item.tacztycoon.shopkeeper_contract'] = 'Shopkeeper Contract'
LANG['item.tacztycoon.shopkeeper_contract.desc'] = 'Use on a block to hire a Shopkeeper. Spend your earnings on machines, materials and gear.'
LANG['item.tacztycoon.arms_dealer_spawn_egg'] = 'Arms Dealer Spawn Egg'
LANG['item.tacztycoon.shopkeeper_spawn_egg'] = 'Shopkeeper Spawn Egg'
LANG['block.tacztycoon.shipping_crate'] = 'Shipping Crate'
LANG['block.tacztycoon.shipping_crate.desc'] = 'Feed it with hoppers, funnels or belts. Everything sellable is shipped to the Arms Dealer and paid to the owner.'
LANG['entity.tacztycoon.arms_dealer'] = 'Arms Dealer'
LANG['entity.tacztycoon.shopkeeper'] = 'Shopkeeper'
for iid, d in ITEMS.items():
    LANG[f'item.tacztycoon.{iid}'] = d['name']
    if d['desc']:
        LANG[f'item.tacztycoon.{iid}.desc'] = d['desc']
for t in TIERS:
    LANG[f'tooltip.tacztycoon.tier.{TIER_NUM[t]}'] = f'{TIER_LABEL[t]} tier'
LANG['tooltip.tacztycoon.sell_value'] = 'Sells for %s'
LANG['tooltip.tacztycoon.sell_value_stack'] = 'Sells for %s (stack: %s)'
LANG['tooltip.tacztycoon.npc_owner'] = 'Owner: %s'
RANKS = ['Street Hustler', 'Back-Alley Gunsmith', 'Arms Manufacturer', 'Defense Contractor', 'Arms Tycoon']
RANK_THRESHOLDS = [0, 5000, 40000, 200000, 1000000]   # keep in sync with Ranks.java
for i, r in enumerate(RANKS):
    LANG[f'tacztycoon.rank.{i}'] = r
for cat, label in [('all', 'All'), ('business', 'Business'), ('materials', 'Materials'), ('create', 'Create'),
                   ('mekanism', 'Mekanism'), ('gear', 'Gear'), ('supplies', 'Supplies')]:
    LANG[f'shop.tacztycoon.category.{cat}'] = label
LANG.update({
    'gui.tacztycoon.sell_all': 'Sell All',
    'gui.tacztycoon.offer': 'Offer: %s',
    'gui.tacztycoon.balance': 'Balance: %s',
    'gui.tacztycoon.rank': 'Rank: %s',
    'gui.tacztycoon.next_rank': 'Next rank at %s earned',
    'gui.tacztycoon.max_rank': 'Top rank reached',
    'gui.tacztycoon.shop_hint': 'Click: buy 1  |  Shift-click: buy 10',
    'gui.tacztycoon.price': 'Price: %s',
    'gui.tacztycoon.requires_rank': 'Requires rank: %s',
    'gui.tacztycoon.locked': 'Locked',
    'gui.tacztycoon.sell_hint': 'Drop guns, ammo and parts here',
    'gui.tacztycoon.bonus': 'Rank bonus: +%s%%',
    'message.tacztycoon.welcome': 'Welcome to the arms business! Starting funds: %s. Craft an Arms Dealer Contract to start selling.',
    'message.tacztycoon.sold': 'Sold %s item(s) for %s',
    'message.tacztycoon.nothing_to_sell': 'Nothing here the dealer wants.',
    'message.tacztycoon.bought': 'Bought %sx %s for %s',
    'message.tacztycoon.not_enough_money': 'Not enough money. You need %s.',
    'message.tacztycoon.rank_locked': 'You need the rank %s to buy that.',
    'message.tacztycoon.rank_up': 'Rank up! You are now a %s.',
    'message.tacztycoon.table_locked': 'Tycoon mode: guns and ammo are manufactured in your factory, not at the Gun Smith Table.',
    'message.tacztycoon.no_room': 'Not enough room here.',
    'message.tacztycoon.not_owner': 'Only %s can pack up this NPC.',
    'message.tacztycoon.packed_up': '%s packed up their things.',
    'message.tacztycoon.crate_status': 'Shipping Crate | Owner: %s | Paid out: %s | Payout rate: %s%%',
    'message.tacztycoon.crate_not_owner': 'This crate belongs to %s.',
    'message.tacztycoon.crate_shipped': 'Shipped for %s',
    'command.tacztycoon.balance': '%s has %s (lifetime earnings %s, rank: %s)',
    'command.tacztycoon.paid': 'Sent %s to %s',
    'command.tacztycoon.received': 'You received %s from %s',
    'command.tacztycoon.pay_self': 'You cannot pay yourself.',
    'command.tacztycoon.top_header': 'Top earners:',
    'command.tacztycoon.top_line': '#%s %s - %s',
    'command.tacztycoon.admin_done': 'Updated %s: balance %s, lifetime %s',
})

# =====================================================================
# 7. WRITE EVERYTHING
# =====================================================================
def clean(path):
    if os.path.isdir(path):
        shutil.rmtree(path)


def main():
    for sub in ['recipes', 'tycoon_prices', 'tycoon_shop', 'loot_tables']:
        clean(os.path.join(DATA, sub))
    clean(os.path.join(ASSETS, 'models'))
    clean(os.path.join(ASSETS, 'textures/item'))
    clean(os.path.join(ASSETS, 'textures/block'))
    clean(os.path.join(ASSETS, 'textures/entity'))

    # textures + item models
    tex_dir = os.path.join(ASSETS, 'textures/item')
    os.makedirs(tex_dir, exist_ok=True)
    for iid, d in ITEMS.items():
        d['tex']().save(os.path.join(tex_dir, f'{iid}.png'))
        write_json(os.path.join(ASSETS, f'models/item/{iid}.json'),
                   {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{MODID}:item/{iid}'}})
    TX.contract('r').render({**MP['paper'], 'r': MP['paper']['r']}).save(os.path.join(tex_dir, 'arms_dealer_contract.png'))
    TX.contract('g').render(MP['paper']).save(os.path.join(tex_dir, 'shopkeeper_contract.png'))
    for iid in ['arms_dealer_contract', 'shopkeeper_contract']:
        write_json(os.path.join(ASSETS, f'models/item/{iid}.json'),
                   {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{MODID}:item/{iid}'}})
    for egg in ['arms_dealer_spawn_egg', 'shopkeeper_spawn_egg']:
        write_json(os.path.join(ASSETS, f'models/item/{egg}.json'), {'parent': 'minecraft:item/template_spawn_egg'})

    # shipping crate block
    bdir = os.path.join(ASSETS, 'textures/block')
    os.makedirs(bdir, exist_ok=True)
    TX.crate_side().render(MP['wood_crate']).save(os.path.join(bdir, 'shipping_crate_side.png'))
    TX.crate_top().render(MP['wood_crate']).save(os.path.join(bdir, 'shipping_crate_top.png'))
    TX.crate_bottom().render(MP['wood_crate']).save(os.path.join(bdir, 'shipping_crate_bottom.png'))
    write_json(os.path.join(ASSETS, 'blockstates/shipping_crate.json'), {'variants': {'': {'model': f'{MODID}:block/shipping_crate'}}})
    write_json(os.path.join(ASSETS, 'models/block/shipping_crate.json'), {
        'parent': 'minecraft:block/cube_bottom_top',
        'textures': {'side': f'{MODID}:block/shipping_crate_side', 'top': f'{MODID}:block/shipping_crate_top',
                     'bottom': f'{MODID}:block/shipping_crate_bottom'}})
    write_json(os.path.join(ASSETS, 'models/item/shipping_crate.json'), {'parent': f'{MODID}:block/shipping_crate'})
    write_json(os.path.join(DATA, 'loot_tables/blocks/shipping_crate.json'), {
        'type': 'minecraft:block',
        'pools': [{'rolls': 1, 'bonus_rolls': 0, 'entries': [{'type': 'minecraft:item', 'name': f'{MODID}:shipping_crate'}],
                   'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
    write_json(os.path.join(RES, 'data/minecraft/tags/blocks/mineable/axe.json'),
               {'replace': False, 'values': [f'{MODID}:shipping_crate']})

    # NPC skins
    edir = os.path.join(ASSETS, 'textures/entity')
    os.makedirs(edir, exist_ok=True)
    TX.arms_dealer_skin().save(os.path.join(edir, 'arms_dealer.png'))
    TX.shopkeeper_skin().save(os.path.join(edir, 'shopkeeper.png'))

    # lang
    write_json(os.path.join(ASSETS, 'lang/en_us.json'), LANG)

    # recipes
    for path, obj in RECIPES.items():
        write_json(os.path.join(DATA, 'recipes', path + '.json'), obj)

    # prices & shop
    write_json(os.path.join(DATA, 'tycoon_prices/default.json'), {'entries': price_entries})
    for fname, (cat, offers) in SHOP.items():
        write_json(os.path.join(DATA, f'tycoon_shop/{fname}.json'), {'category': cat, 'offers': offers})

    # Java item registrations
    lines = [
        'package com.tacztycoon.registry;',
        '',
        '// AUTO-GENERATED by tools/datagen.py. Edit the generator, not this file.',
        '',
        'import com.tacztycoon.item.TycoonItem;',
        'import net.minecraft.world.item.Item;',
        'import net.minecraft.world.item.Rarity;',
        'import net.minecraftforge.registries.DeferredRegister;',
        '',
        'public final class GeneratedItems {',
        '    private GeneratedItems() {',
        '    }',
        '',
        '    public static void register(DeferredRegister<Item> items) {',
    ]
    for iid, d in ITEMS.items():
        props = f'new Item.Properties().rarity(Rarity.{d["rarity"]})'
        if d['stack'] != 64:
            props += f'.stacksTo({d["stack"]})'
        lines.append(f'        items.register("{iid}", () -> new TycoonItem({props}, {d["tier"]}, {str(bool(d["desc"])).lower()}));')
    lines += ['    }', '}', '']
    os.makedirs(os.path.dirname(JAVA_GEN), exist_ok=True)
    with open(JAVA_GEN, 'w') as f:
        f.write('\n'.join(lines))

    write_guide()
    print(f'items={len(ITEMS)} recipes={len(RECIPES)} prices={len(price_entries)} '
          f'shop_offers={sum(len(o) for _, o in SHOP.values())} lang={len(LANG)}')


def money(v):
    return f'${v:,.2f}' if v < 100 else f'${v:,.0f}'


def write_guide():
    out = []
    out.append('# TaCZ Tycoon: Production & Price Guide\n')
    out.append('_Generated from `tools/datagen.py`. Sell prices are the base price; each rank adds +5% (configurable)._\n')
    out.append('## Ranks\n')
    out.append('| Rank | Lifetime earnings | Unlocks in the shop |')
    out.append('|---|---|---|')
    unlocks = ['Basic materials, Create starter machines, NPC contracts',
               'Brass, Mekanism machines, Create mixers/saws/deployers/crafters, Shipping Crate, basic attachments',
               'Precision mechanisms, diamonds, Mekanism PRC & circuits, scopes & suppressors',
               'Elite circuits, Mekanism upgrades, long-range optics, special ammo mods',
               'Endgame luxuries: 8x scope, HE rounds, totems, netherite, elytra']
    for i, (r, th) in enumerate(zip(RANKS, RANK_THRESHOLDS)):
        out.append(f'| {i}. {r} | ${th:,} | {unlocks[i]} |')
    out.append('\n## Production tiers\n')
    out.append('| Tier | Machines you need | Key material |')
    out.append('|---|---|---|')
    out.append('| Scrap | Crafting Table + Mechanical Press (iron sheets) | Iron |')
    out.append('| Standard | Heated Mixer, Press, Saw, Deployers (sequenced assembly), Mechanical Crafters | Gun Steel |')
    out.append('| Military-Grade | Everything above + Precision Mechanisms, Electron Tubes | Tactical Polymer |')
    out.append('| Elite | Superheated Mixer **or** Mekanism Metallurgic Infuser | Tactical Alloy |')
    out.append('\n## Materials, and the faster Mekanism routes\n')
    out.append('| Material | Create route | Mekanism route (more efficient) |')
    out.append('|---|---|---|')
    out.append('| Gun Steel Ingot | Heated Mixing: 2 Iron + Coal -> 1 | Metallurgic Infuser: Steel Ingot + 10 Carbon -> 2 |')
    out.append('| Tactical Polymer | Heated Mixing: 4 Dried Kelp + Slime Ball + Coal -> 2 | Press 1 HDPE Sheet -> 3 |')
    out.append('| Tactical Alloy Ingot | Superheated Mixing: Gun Steel + Diamond + 2 Obsidian -> 2 | Metallurgic Infuser: Gun Steel + 10 Diamond infuse -> 1 (use Enriched Diamond) |')
    out.append('| Smokeless Powder | Mixing: 2 Gunpowder + Coal -> 3 | Metallurgic Infuser: Gunpowder + 10 Carbon -> 2 |')
    out.append('| Casings | Stonecutter / filtered Mechanical Saw: copper ingot (low yield) or brass ingot (high yield) | - |')
    out.append('| Bullet Heads | Stonecutter / filtered Mechanical Saw: copper ingot, or lead ingot for double yield | Mekanism lead |')
    out.append('\n## Gun parts\n')
    out.append('| Part | Machine | Inputs | Material cost | Sells for |')
    out.append('|---|---|---|---|---|')
    for name, machine, inputs, cost in GUIDE_PARTS:
        out.append(f'| {name} | {machine} | {inputs} | {money(cost)} | {money(cost * SELL_MARKUP["part"])} |')
    out.append('\n\\* With Mekanism installed. Without Mekanism, a Precision Mechanism / Electron Tube is used instead.\n')
    out.append('\n## Guns\n')
    out.append('Assemble guns from parts of the same tier. Scrap guns fit in a crafting table; everything else needs Create Mechanical Crafters. Use JEI to see each pattern.\n')
    out.append('| Gun | Tier | Type | Ammo | Built on | Parts cost | Sells for |')
    out.append('|---|---|---|---|---|---|---|')
    for label, gid, tier, role, ammo, where, cost, price in GUIDE_GUNS:
        out.append(f'| {label} (`tacz:{gid}`) | {tier} | {role} | {ammo} | {where} | {money(cost)} | ${price:,} |')
    out.append('\n## Ammunition\n')
    out.append('Two ways to load ammo: by hand (shapeless crafting: casings + bullet heads + gunpowder/smokeless powder) or on a Create line (sequenced assembly: deploy bullet heads -> deploy powder -> press). The Create line gives 2-3x more rounds from the same inputs.\n')
    out.append('| Ammo | Tier | Casings | Bullet | Rounds by hand | Rounds on Create line | Cost/round (hand) | Cost/round (Create + smokeless) | Sells for (each) |')
    out.append('|---|---|---|---|---|---|---|---|---|')
    for label, aid, tier, casing, bullet, hand, create, hc, cc, price in GUIDE_AMMO:
        out.append(f'| {label} (`tacz:{aid}`) | {tier} | {casing} | {bullet} | {hand} | {create} | {money(hc)} | {money(cc)} | {money(price)} |')
    with open(os.path.join(ROOT, 'GUIDE.md'), 'w') as f:
        f.write('\n'.join(out) + '\n')


if __name__ == '__main__':
    main()
