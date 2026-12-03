#!/usr/bin/env python3
"""Generates every data/asset file for TaCZ Tycoon from one definition.

Run from the repository root:  python3 tools/datagen.py

Needs: Pillow. For legendary gun textures/data it reads tools/data/tacz_base/ (files taken from the
GPL-3.0 TaCZ 1.2.0 default gun pack) and tools/data/tacz_120_reference.json.
"""
import copy
import json
import math
import os
import shutil
import sys
from collections import OrderedDict

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import textures as TX  # noqa: E402

MODID = 'tacztycoon'
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
TOOLS = os.path.join(ROOT, 'tools')
RES = os.path.join(ROOT, 'src/main/resources')
ASSETS = os.path.join(RES, 'assets', MODID)
DATA = os.path.join(RES, 'data', MODID)
JAVA_GEN = os.path.join(ROOT, 'src/main/java/com/tacztycoon/registry/GeneratedItems.java')
REF = json.load(open(os.path.join(TOOLS, 'data/tacz_120_reference.json')))
BASE = os.path.join(TOOLS, 'data/tacz_base')

TIERS = ['scrap', 'standard', 'military', 'elite']
TIER_LABEL = {'scrap': 'Scrap', 'standard': 'Standard', 'military': 'Military-Grade', 'elite': 'Elite', 'legendary': 'Legendary'}
TIER_NUM = {'scrap': 1, 'standard': 2, 'military': 3, 'elite': 4, 'legendary': 5}
TIER_RARITY = {'scrap': 'COMMON', 'standard': 'UNCOMMON', 'military': 'RARE', 'elite': 'EPIC'}


def m(path):
    return f'{MODID}:{path}'


def I(item):
    return {'item': item}


def T(tag):
    return {'tag': tag}


def NBT(item, nbt):
    return OrderedDict([('type', 'forge:partial_nbt'), ('item', item), ('nbt', nbt)])


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write('\n')


def vcond(version):
    return [{'type': 'tacztycoon:tacz_version', 'min': version}] if version else []


# =====================================================================
# 1. ITEMS
# =====================================================================
ITEMS = OrderedDict()
LANG = OrderedDict()


def item(iid, name, tier=0, rarity='COMMON', desc=None, tex=None, stack=64):
    ITEMS[iid] = dict(name=name, tier=tier, rarity=rarity, desc=desc, tex=tex, stack=stack)


P = TX.TIER_PALETTES
MP = TX.MATERIAL_PALETTES
MACH = TX.MACHINE_PALETTE

item('gun_steel_ingot', 'Gun Steel Ingot', desc='Carbon-hardened iron. The backbone of every Standard gun.',
     tex=lambda: TX.from_rows(TX.INGOT_ROWS).render(MP['gun_steel']))
item('gun_steel_sheet', 'Gun Steel Sheet', desc='Pressed gun steel for receivers and magazines.',
     tex=lambda: TX.from_rows(TX.SHEET_ROWS).render(MP['gun_steel']))
item('gun_steel_dust', 'Gun Steel Dust', desc='Smelt or blast into Gun Steel. Mekanism can infuse it straight from iron dust.',
     tex=lambda: TX.dust(MP['gun_steel']))
item('polymer_sheet', 'Tactical Polymer', rarity='UNCOMMON', desc='Light, tough furniture material for Military-Grade guns.',
     tex=lambda: TX.from_rows(TX.SHEET_ROWS).render(MP['polymer']))
item('tactical_alloy_ingot', 'Tactical Alloy Ingot', rarity='RARE', desc='Diamond-infused gun steel. Elite tier only.',
     tex=lambda: TX.from_rows(TX.INGOT_ROWS, gem=True).render(MP['tactical_alloy']))
item('tactical_alloy_sheet', 'Tactical Alloy Sheet', rarity='RARE', desc='Pressed tactical alloy.',
     tex=lambda: TX.from_rows(TX.SHEET_ROWS, gem=True).render(MP['tactical_alloy']))
item('smokeless_powder', 'Smokeless Powder', desc='Cleaner, denser propellant. Loads more rounds than gunpowder.',
     tex=lambda: TX.from_rows(TX.POWDER_ROWS, auto_outline=True).render(MP['powder']))
item('nitro_propellant', 'Nitro Propellant', rarity='UNCOMMON', desc='Premium propellant from a Mekanism Pressurized Reaction Chamber. Best ammo yields.',
     tex=lambda: TX.dust(TX.pal('#2a0e06', '#6b2410', '#a8401c', '#d8692e', '#f5a26a')))
item('optic_lens', 'Optic Lens', desc='Ground glass for sights and scopes.',
     tex=lambda: TX.optic_lens().render(TX.pal('#16324a', '#3a7aa8', '#6fb2dd', '#a8dcf5', '#e8f8ff')))
item('recoil_spring', 'Recoil Spring', desc='Used in magazines and attachments.',
     tex=lambda: TX.recoil_spring().render(MP['steel_case']))
item('machine_frame', 'Machine Frame', rarity='UNCOMMON', desc='The chassis of every Tycoon machine.',
     tex=lambda: TX.machine_frame().render(MACH))
item('overclock_chip', 'Overclock Chip', rarity='RARE', desc='Machine upgrade: +50% speed per chip, uses more power.',
     tex=lambda: TX.chip('overclock').render(MACH), stack=4)
item('efficiency_chip', 'Efficiency Chip', rarity='RARE', desc='Machine upgrade: -15% power per chip.',
     tex=lambda: TX.chip('efficiency').render(MACH), stack=4)
item('legendary_core', 'Legendary Core', rarity='EPIC', desc='The heart of a legendary weapon. Built in an Arms Fabricator.',
     tex=lambda: TX.legendary_core().render(TX.pal('#3a1d05', '#8a5a10', '#c48a20', '#f0c040', '#fff2b0',
                                                   a='#6a3a08', A='#c4801a', B='#3a1d05', extra={'x': '#ffffff'})))

for t in TIERS:
    pal_ = P[t]
    for part, fn in [('barrel', TX.barrel), ('receiver', TX.receiver), ('trigger_group', TX.trigger_group), ('stock', TX.stock)]:
        label = {'barrel': 'Barrel', 'receiver': 'Receiver', 'trigger_group': 'Trigger Group', 'stock': 'Stock'}[part]
        item(f'{t}_{part}', f'{TIER_LABEL[t]} {label}', tier=TIER_NUM[t], rarity=TIER_RARITY[t],
             tex=(lambda p=pal_, f=fn: f().render(p)))
for t in ['standard', 'military', 'elite']:
    pal_ = P[t]
    item(f'incomplete_{t}_barrel', f'Incomplete {TIER_LABEL[t]} Barrel', tier=TIER_NUM[t], stack=1,
         tex=(lambda p=pal_: TX.unfinished(TX.barrel()).render(p)))
    item(f'incomplete_{t}_trigger_group', f'Incomplete {TIER_LABEL[t]} Trigger Group', tier=TIER_NUM[t], stack=1,
         tex=(lambda p=pal_: TX.unfinished(TX.trigger_group()).render(p)))

item('pistol_casings', 'Pistol Casings', desc='A batch of short brass cases.', tex=lambda: TX.casings('pistol').render(MP['brass']))
item('rifle_casings', 'Rifle Casings', desc='A batch of bottleneck rifle cases.', tex=lambda: TX.casings('rifle').render(MP['brass']))
item('heavy_casings', 'Heavy Casings', rarity='UNCOMMON', desc='Big-bore cases for anti-materiel rounds.',
     tex=lambda: TX.casings('heavy').render(MP['brass']))
item('shotgun_hulls', 'Shotgun Hulls', desc='Empty shells with brass bases.',
     tex=lambda: TX.shotgun_hulls().render({**MP['shell_red'], 'a': MP['brass']['d'], 'A': MP['brass']['l'], 'B': MP['brass']['h']}))
item('incomplete_cartridge', 'Incomplete Cartridge', stack=1, tex=lambda: TX.incomplete_cartridge().render(MP['brass']))

BAND_COLORS = {'blue': '#2f5fd0', 'silver': '#d7dde5', 'green': '#2e9e44', 'yellow': '#e3c12c', 'orange': '#e07a1e',
               'red': '#c22a2a', 'black': '#141414', 'purple': '#7b3fc4', 'white': '#f4f4f4', 'teal': '#1fa39a'}

# ammo: family, bullet item, sprite, tip, base hand yield, label, tier, min TaCZ
CALIBERS = OrderedDict([
    ('9mm',    dict(family='pistol',  bullet='bullet_9mm',    shape='small',  band=None,     hand=6, label='9mm', tier=1)),
    ('45acp',  dict(family='pistol',  bullet='bullet_45acp',  shape='small',  band=None,     hand=5, label='.45 ACP', tier=1)),
    ('12g',    dict(family='shotgun', bullet='buckshot',      shape=None,     band=None,     hand=4, label='12 Gauge', tier=1)),
    ('22wmr',  dict(family='pistol',  bullet='bullet_22wmr',  shape='small',  band='white',  hand=8, label='.22 WMR', tier=1, min='1.1.8')),
    ('45_70',  dict(family='rifle',   bullet='bullet_45_70',  shape='full',   band='orange', hand=3, label='.45-70 Govt', tier=1, min='1.1.5')),
    ('50ae',   dict(family='pistol',  bullet='bullet_50ae',   shape='magnum', band=None,     hand=3, label='.50 AE', tier=2)),
    ('762x39', dict(family='rifle',   bullet='bullet_762x39', shape='rifle',  band=None,     hand=4, label='7.62x39mm', tier=2)),
    ('556x45', dict(family='rifle',   bullet='bullet_556x45', shape='rifle',  band='green',  hand=4, label='5.56x45mm', tier=2)),
    ('545x39', dict(family='rifle',   bullet='bullet_545x39', shape='rifle',  band='teal',   hand=4, label='5.45x39mm', tier=2, min='1.1.7')),
    ('762x54', dict(family='rifle',   bullet='bullet_762x54', shape='full',   band='silver', hand=3, label='7.62x54mmR', tier=2)),
    ('792x57', dict(family='rifle',   bullet='bullet_792x57', shape='full',   band='yellow', hand=3, label='7.92x57mm Mauser', tier=2, min='1.1.8')),
    ('57x28',  dict(family='pistol',  bullet='bullet_57x28',  shape='small',  band='blue',   hand=6, label='5.7x28mm', tier=3)),
    ('46x30',  dict(family='pistol',  bullet='bullet_46x30',  shape='small',  band='red',    hand=6, label='4.6x30mm', tier=3)),
    ('357mag', dict(family='pistol',  bullet='bullet_357mag', shape='magnum', band='silver', hand=3, label='.357 Magnum', tier=3)),
    ('500mag', dict(family='pistol',  bullet='bullet_500mag', shape='magnum', band='black',   hand=2, label='.500 S&W Magnum', tier=3, min='1.1.8')),
    ('58x42',  dict(family='rifle',   bullet='bullet_58x42',  shape='rifle',  band='yellow', hand=4, label='5.8x42mm', tier=3)),
    ('308',    dict(family='rifle',   bullet='bullet_308',    shape='full',   band='red',    hand=3, label='.308 Winchester', tier=3)),
    ('30_06',  dict(family='rifle',   bullet='bullet_30_06',  shape='full',   band='black',  hand=3, label='.30-06 Springfield', tier=3)),
    ('300blk', dict(family='rifle',   bullet='bullet_300blk', shape='rifle',  band='purple', hand=4, label='.300 Blackout', tier=4, min='1.2.0')),
    ('338',    dict(family='heavy',   bullet='bullet_338',    shape='heavy',  band='purple', hand=2, label='.338 Lapua', tier=4)),
    ('50bmg',  dict(family='heavy',   bullet='bullet_50bmg',  shape='heavy',  band='black',  hand=1, label='.50 BMG', tier=4)),
])
FAMILY_CASING = {'pistol': 'pistol_casings', 'rifle': 'rifle_casings', 'heavy': 'heavy_casings', 'shotgun': 'shotgun_hulls'}
STACK = {a: 60 for a in CALIBERS}
STACK.update({'12g': 36, '308': 48, '30_06': 36, '338': 30, '357mag': 48, '45_70': 48, '500mag': 42, '50ae': 48,
              '50bmg': 30, '792x57': 36, '300blk': 50, '22wmr': 64, 'rpg_rocket': 6, '40mm': 6})

for aid, cal in CALIBERS.items():
    if cal['bullet'] == 'buckshot':
        continue
    bp = dict(MP['copper'])
    band = None
    if cal['band']:
        bp['x'] = TX.hexc(BAND_COLORS[cal['band']])
        band = 'x'
    item(cal['bullet'], f"{cal['label']} Bullet Heads", desc=f"Projectiles for {cal['label']} rounds.",
         tex=(lambda s=cal['shape'], b=band, p=bp: TX.bullets(s, b).render(p)))
item('buckshot', 'Buckshot', desc='Pellets for 12 gauge shells.', tex=lambda: TX.buckshot().render(MP['lead']))

ITEM_ORDER = list(ITEMS.keys())

# =====================================================================
# 2. COSTS (dollars) - match the shop, so production is always profitable
# =====================================================================
COST = {
    'forge:ingots/iron': 6.0, 'forge:nuggets/iron': 0.7, 'forge:plates/iron': 6.5, 'forge:dusts/iron': 5.0,
    'forge:ingots/copper': 3.0, 'forge:ingots/brass': 8.0, 'forge:ingots/gold': 12.0, 'forge:ingots/zinc': 5.0,
    'forge:gems/diamond': 120.0, 'forge:obsidian': 8.0, 'minecraft:coals': 2.0, 'forge:gunpowder': 4.0,
    'minecraft:planks': 0.75, 'minecraft:logs': 3.0, 'forge:rods/wooden': 0.4, 'forge:slimeballs': 6.0,
    'minecraft:dried_kelp': 0.5, 'minecraft:spyglass': 30.0, 'minecraft:tnt': 25.0, 'forge:glass': 1.0,
    'forge:gems/quartz': 3.0, 'forge:gems/lapis': 2.0, 'forge:gems/amethyst': 4.0, 'forge:rods/blaze': 15.0,
    'forge:ingots/netherite': 2500.0, 'minecraft:paper': 0.5, 'forge:dyes/blue': 1.0, 'forge:dusts/redstone': 3.0,
    'create:andesite_alloy': 4.0, 'create:cogwheel': 3.0, 'create:shaft': 1.0,
    'create:precision_mechanism': 60.0, 'create:electron_tube': 12.0,
    'forge:ingots/lead': 4.0, 'forge:ingots/steel': 12.0, 'forge:circuits/basic': 15.0, 'forge:circuits/advanced': 40.0,
    'minecraft:diamond_block': 1080.0, 'minecraft:gold_block': 108.0,
}


def setcost(key, value):
    COST[key] = round(value, 4)


def c(key):
    return COST[key]


def table_cost(materials):
    total = 0.0
    for mat in materials:
        key = mat['item'].get('tag') or mat['item'].get('item')
        total += COST.get(key, 5.0) * mat.get('count', 1)
    return total


# =====================================================================
# 3. RECIPE HELPERS
# =====================================================================
RECIPES = OrderedDict()
SEQ_FIRST_STEPS = {}
SHAPED_SIGS = {}
MACHINE_SIGS = {}
GUIDE_PARTS = []
GUIDE_MACHINE = OrderedDict()


def ns_of(s):
    return s.split(':', 1)[0] if ':' in s else 'minecraft'


def collect_namespaces(obj, out):
    if isinstance(obj, dict):
        for k, v in obj.items():
            if k in ('item', 'type', 'gas') and isinstance(v, str):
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
    assert len({len(r) for r in pattern}) == 1, (path, pattern)
    if not mechanical:
        assert len(pattern) <= 3 and len(pattern[0]) <= 3, path
    for row in pattern:
        for ch in row:
            assert ch == ' ' or ch in key, (path, ch)
    obj = OrderedDict([('type', 'create:mechanical_crafting' if mechanical else 'minecraft:crafting_shaped')])
    if mechanical:
        obj['acceptMirrored'] = False
    else:
        obj['category'] = 'misc'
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


def cooking(path, kind, ingredient, out, xp=0.2, time=200):
    add_recipe(path, OrderedDict([('type', f'minecraft:{kind}'), ('ingredient', ingredient), ('result', out),
                                  ('experience', xp), ('cookingtime', time)]))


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
    first = (json.dumps(base, sort_keys=True), steps[0][0], json.dumps(steps[0][1], sort_keys=True))
    if first in SEQ_FIRST_STEPS:
        raise SystemExit(f'sequenced clash: {path} vs {SEQ_FIRST_STEPS[first]}')
    SEQ_FIRST_STEPS[first] = path
    add_recipe(path, OrderedDict([
        ('type', 'create:sequenced_assembly'), ('ingredient', base), ('loops', loops), ('results', results),
        ('sequence', [seq_step(k, transitional, e) for k, e in steps]), ('transitionalItem', I(transitional)),
    ]), extra_conditions)


def mek(path, obj):
    add_recipe(path, obj)


def mek_infuse(path, item_in, infuse_tag, amount, out, count=1):
    mek(path, OrderedDict([('type', 'mekanism:metallurgic_infusing'),
                           ('chemicalInput', OrderedDict([('amount', amount), ('tag', infuse_tag)])),
                           ('itemInput', {'ingredient': item_in}), ('output', result(out, count))]))


def machine(path, mtype, inputs, res, time=100, ept=None, extra_conditions=None, guide=None):
    """inputs: list of (ingredient, count[, consume])."""
    norm = [(i[0], i[1], i[2] if len(i) > 2 else True) for i in inputs]
    sig = (mtype, frozenset(json.dumps(i[0], sort_keys=True) for i in norm),
           json.dumps(extra_conditions or [], sort_keys=True))
    # the Rifling Lathe lets the player pick an output, so shared inputs are fine there
    if mtype != 'rifling_lathe' and sig in MACHINE_SIGS:
        raise SystemExit(f'machine input clash: {path} vs {MACHINE_SIGS[sig]}')
    MACHINE_SIGS[sig] = path
    max_inputs = {'arms_foundry': 3, 'rifling_lathe': 2, 'cartridge_loader': 3, 'arms_fabricator': 6}[mtype]
    assert len(norm) <= max_inputs, (path, len(norm))
    obj = OrderedDict([('type', 'tacztycoon:machining'), ('machine', mtype)])
    ins = []
    for ing, n, consume in norm:
        e = OrderedDict([('ingredient', ing)])
        if n != 1:
            e['count'] = n
        if not consume:
            e['consume'] = False
        ins.append(e)
    obj['inputs'] = ins
    obj['result'] = res
    obj['time'] = time
    if ept is not None:
        obj['energy_per_tick'] = ept
    add_recipe(f'machines/{mtype}/{path}', obj, extra_conditions)
    if guide:
        GUIDE_MACHINE.setdefault(mtype, []).append(guide)


POWDERS = [T('forge:gunpowder'), I(m('smokeless_powder')), I(m('nitro_propellant'))]

# =====================================================================
# 4. MATERIALS (Create, Mekanism, Foundry, vanilla)
# =====================================================================
create_proc('materials/gun_steel_ingot_mixing', 'mixing',
            [T('forge:ingots/iron'), T('forge:ingots/iron'), T('minecraft:coals')], [result(m('gun_steel_ingot'))], heat='heated')
mek_infuse('materials/gun_steel_ingot_infusing', T('forge:ingots/steel'), 'mekanism:carbon', 10, m('gun_steel_ingot'), 2)
mek_infuse('materials/gun_steel_dust_infusing', T('forge:dusts/iron'), 'mekanism:carbon', 10, m('gun_steel_dust'), 1)
mek('materials/gun_steel_dust_crushing', OrderedDict([('type', 'mekanism:crushing'),
                                                       ('input', {'ingredient': I(m('gun_steel_ingot'))}),
                                                       ('output', result(m('gun_steel_dust')))]))
create_proc('materials/gun_steel_dust_crushing_create', 'crushing', [I(m('gun_steel_ingot'))],
            [result(m('gun_steel_dust')), OrderedDict([('item', 'minecraft:iron_nugget'), ('chance', 0.25)])], time=200)
cooking('materials/gun_steel_from_dust_smelting', 'smelting', I(m('gun_steel_dust')), m('gun_steel_ingot'))
cooking('materials/gun_steel_from_dust_blasting', 'blasting', I(m('gun_steel_dust')), m('gun_steel_ingot'), time=100)
setcost(m('gun_steel_ingot'), 2 * c('forge:ingots/iron') + c('minecraft:coals'))
setcost(m('gun_steel_dust'), c(m('gun_steel_ingot')))

create_proc('materials/gun_steel_sheet', 'pressing', [I(m('gun_steel_ingot'))], [result(m('gun_steel_sheet'))])
setcost(m('gun_steel_sheet'), c(m('gun_steel_ingot')))

create_proc('materials/polymer_sheet_mixing', 'mixing',
            [I('minecraft:dried_kelp')] * 4 + [T('forge:slimeballs'), T('minecraft:coals')], [result(m('polymer_sheet'), 2)], heat='heated')
create_proc('materials/polymer_sheet_compacting', 'compacting',
            [I('minecraft:dried_kelp')] * 6 + [T('forge:slimeballs')], [result(m('polymer_sheet'), 2)])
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

mek('materials/nitro_propellant_reaction', OrderedDict([
    ('type', 'mekanism:reaction'), ('duration', 100),
    ('fluidInput', OrderedDict([('amount', 100), ('tag', 'minecraft:water')])),
    ('gasInput', OrderedDict([('amount', 50), ('gas', 'mekanism:sulfuric_acid')])),
    ('itemInput', {'ingredient': T('forge:gunpowder')}),
    ('itemOutput', result(m('nitro_propellant'), 3)),
]))
setcost(m('nitro_propellant'), c('forge:gunpowder') / 3 + 0.5)

shaped('materials/optic_lens', [' G ', 'GQG', ' G '], {'G': T('forge:glass'), 'Q': T('forge:gems/quartz')},
       result(m('optic_lens'), 2))
create_proc('materials/optic_lens_pressing', 'pressing', [T('forge:glass_panes')], [result(m('optic_lens'))])
mek('materials/optic_lens_enriching', OrderedDict([('type', 'mekanism:enriching'), ('input', {'ingredient': I('minecraft:glass')}),
                                                   ('output', result(m('optic_lens'), 2))]))
setcost(m('optic_lens'), (4 * c('forge:glass') + c('forge:gems/quartz')) / 2)
shaped('materials/recoil_spring', ['N', 'N', 'N'], {'N': T('forge:nuggets/iron')}, result(m('recoil_spring')))
setcost(m('recoil_spring'), 3 * c('forge:nuggets/iron'))

# Arms Foundry - the most efficient way to make materials
F = 'arms_foundry'
machine('gun_steel_ingot', F, [(T('forge:ingots/iron'), 1), (T('minecraft:coals'), 1)], result(m('gun_steel_ingot')), 120,
        guide=('Gun Steel Ingot', 'Iron Ingot + Coal', '1 (Create needs 2 iron)'))
machine('gun_steel_from_dust', F, [(T('forge:dusts/iron'), 1), (T('minecraft:coals'), 1)], result(m('gun_steel_ingot')), 100,
        guide=('Gun Steel Ingot', 'Iron Dust + Coal', '1'))
machine('gun_steel_dust_ingot', F, [(I(m('gun_steel_dust')), 1)], result(m('gun_steel_ingot')), 60,
        guide=('Gun Steel Ingot', 'Gun Steel Dust', '1'))
machine('polymer_sheet', F, [(I('minecraft:dried_kelp'), 2), (T('forge:slimeballs'), 1)], result(m('polymer_sheet'), 3), 120,
        guide=('Tactical Polymer', '2 Dried Kelp + Slime Ball', '3 (Create gives 2 from 4 kelp)'))
machine('polymer_from_hdpe', F, [(I('mekanism:hdpe_sheet'), 1)], result(m('polymer_sheet'), 4), 80,
        guide=('Tactical Polymer', 'HDPE Sheet (Mekanism)', '4'))
machine('tactical_alloy', F, [(I(m('gun_steel_ingot')), 2), (T('forge:gems/diamond'), 1)], result(m('tactical_alloy_ingot'), 3), 200, 80,
        guide=('Tactical Alloy Ingot', '2 Gun Steel + Diamond', '3 (no obsidian, no blaze cake)'))
machine('tactical_alloy_enriched', F, [(I(m('gun_steel_ingot')), 1), (I('mekanism:enriched_diamond'), 1)],
        result(m('tactical_alloy_ingot'), 2), 160, 80, guide=('Tactical Alloy Ingot', 'Gun Steel + Enriched Diamond', '2'))
machine('smokeless_powder', F, [(T('forge:gunpowder'), 1)], result(m('smokeless_powder'), 2), 60,
        guide=('Smokeless Powder', 'Gunpowder', '2 (Create: 3 from 2 gunpowder + coal)'))
machine('brass_ingot', F, [(T('forge:ingots/copper'), 1), (T('forge:ingots/zinc'), 1)], result('create:brass_ingot', 3), 80,
        guide=('Brass Ingot', 'Copper + Zinc', '3 (Create mixer: 2)'))
machine('optic_lens', F, [(T('forge:glass'), 1), (T('forge:gems/quartz'), 1)], result(m('optic_lens'), 3), 60,
        guide=('Optic Lens', 'Glass + Quartz', '3'))

# =====================================================================
# 5. AMMUNITION
# =====================================================================
CASING_YIELD = {
    'pistol_casings': [('forge:ingots/copper', 2), ('forge:ingots/brass', 5)],
    'rifle_casings': [('forge:ingots/copper', 1), ('forge:ingots/brass', 3)],
    'heavy_casings': [('forge:ingots/brass', 1)],
    'shotgun_hulls': [('forge:ingots/copper', 2), ('forge:ingots/brass', 4)],
}
LATHE_CASINGS = {'pistol_casings': (3, 7), 'rifle_casings': (2, 4), 'heavy_casings': (None, 2), 'shotgun_hulls': (3, 6)}
L = 'rifling_lathe'
for cas, srcs in CASING_YIELD.items():
    for tag, n in srcs:
        stonecut(f'ammo/casings/{cas}_from_{tag.split("/")[-1]}', T(tag), m(cas), n)
    setcost(m(cas), c(srcs[0][0]) / srcs[0][1])
    cu, br = LATHE_CASINGS[cas]
    if cu:
        machine(f'{cas}_from_copper', L, [(T('forge:ingots/copper'), 1)], result(m(cas), cu), 40)
    machine(f'{cas}_from_brass', L, [(T('forge:ingots/brass'), 1)], result(m(cas), br), 40)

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
    vc = vcond(cal.get('min'))
    for src, n in BULLET_SOURCES[shape]:
        ing = I(src) if src.startswith(MODID) else T(src)
        cond = ([tag_present(src)] if src == 'forge:ingots/lead' else []) + vc
        short = src.split('/')[-1].split(':')[-1]
        stonecut(f'ammo/bullets/{bullet}_from_{short}', ing, m(bullet), n, cond or None)
        machine(f'{bullet}_from_{short}', L, [(ing, 1)], result(m(bullet), n + max(1, n // 2)), 40, extra_conditions=cond or None)
    basis = [(s, n) for s, n in BULLET_SOURCES[shape] if s != 'forge:ingots/lead'] or BULLET_SOURCES[shape]
    if shape == 'heavy':
        setcost(m(bullet), (c('forge:ingots/lead') / 2 + c(m('gun_steel_ingot')) / 2) / 2)
    else:
        setcost(m(bullet), c(basis[0][0]) / basis[0][1])


def ammo_nbt(aid):
    return '{AmmoId:"tacz:%s"}' % aid


AMMO_PRICE = {}
GUIDE_AMMO = []
LOADER = 'cartridge_loader'
for aid, cal in CALIBERS.items():
    casing = FAMILY_CASING[cal['family']]
    bullet = cal['bullet']
    vc = vcond(cal.get('min'))
    stack = STACK[aid]
    ref = REF['ammo_recipes'].get(aid)
    t_round = table_cost(ref['materials']) / ref['count'] if ref else None
    batch_gp = c(m(casing)) + c(m(bullet)) + c('forge:gunpowder')
    batch_sm = c(m(casing)) + c(m(bullet)) + c(m('smokeless_powder'))
    hand = cal['hand']
    if t_round:
        hand = max(hand, math.ceil(batch_gp / (0.85 * t_round)))
    hand = min(hand, stack)
    create = max(math.ceil(2.5 * hand), math.ceil(batch_sm / (0.45 * t_round)) if t_round else 0)
    create = min(create, stack)
    loads = [min(stack, max(create, math.ceil(create * f))) for f in (1.3, 1.6, 2.0)]
    shapeless(f'ammo/hand/{aid}', [I(m(casing)), I(m(bullet)), POWDERS], result('tacz:ammo', hand, ammo_nbt(aid)), vc or None)
    sequenced(f'ammo/assembly/{aid}', I(m(casing)), m('incomplete_cartridge'),
              [('deploying', I(m(bullet))), ('deploying', POWDERS), ('pressing', None)],
              [result('tacz:ammo', create, ammo_nbt(aid))], extra_conditions=vc or None)
    for powder, n, name in zip(POWDERS, loads, ['gunpowder', 'smokeless', 'nitro']):
        machine(f'{aid}_{name}', LOADER, [(I(m(casing)), 1), (I(m(bullet)), 1), (powder, 1)],
                result('tacz:ammo', n, ammo_nbt(aid)), 40, extra_conditions=vc or None)
    hand_cost = batch_gp / hand
    best_cost = (c(m(casing)) + c(m(bullet)) + c(m('nitro_propellant'))) / loads[2]
    price = max(round((t_round or hand_cost) * 1.3, 2), round(hand_cost * 1.15, 2))
    AMMO_PRICE[aid] = price
    GUIDE_AMMO.append(dict(label=cal['label'], aid=aid, tier=TIERS[cal['tier'] - 1], casing=casing, bullet=bullet,
                           hand=hand, create=create, loads=loads, table=t_round, table_count=ref['count'] if ref else None,
                           hand_cost=hand_cost, best_cost=best_cost, price=price, min=cal.get('min')))

# rockets & grenades
shaped('ammo/rpg_rocket', [' S ', 'STS', ' P '],
       {'S': I(m('gun_steel_sheet')), 'T': I('minecraft:tnt'), 'P': I(m('smokeless_powder'))},
       result('tacz:ammo', 2, ammo_nbt('rpg_rocket')), mechanical=True)
machine('rpg_rocket', LOADER, [(I(m('gun_steel_sheet')), 2), (I('minecraft:tnt'), 1), (I(m('smokeless_powder')), 1)],
        result('tacz:ammo', 4, ammo_nbt('rpg_rocket')), 80)
shaped('ammo/40mm', ['STS', ' P '], {'S': T('forge:plates/iron'), 'T': I('minecraft:tnt'), 'P': I(m('smokeless_powder'))},
       result('tacz:ammo', 6, ammo_nbt('40mm')), mechanical=True)
machine('40mm', LOADER, [(T('forge:plates/iron'), 1), (I('minecraft:tnt'), 1), (I(m('smokeless_powder')), 1)],
        result('tacz:ammo', 6, ammo_nbt('40mm')), 60)
for aid, cost_each in [('rpg_rocket', (4 * c(m('gun_steel_sheet')) + c('minecraft:tnt') + c(m('smokeless_powder'))) / 2),
                       ('40mm', (2 * c('forge:plates/iron') + c('minecraft:tnt') + c(m('smokeless_powder'))) / 6)]:
    ref = REF['ammo_recipes'].get(aid)
    t_round = table_cost(ref['materials']) / ref['count'] if ref else None
    AMMO_PRICE[aid] = round(max(cost_each * 1.25, (t_round or 0) * 1.3), 2)
    GUIDE_AMMO.append(dict(label={'rpg_rocket': 'RPG-7 Rocket', '40mm': '40mm Grenade'}[aid], aid=aid, tier='elite',
                           casing='-', bullet='-', hand=None, create=2 if aid == 'rpg_rocket' else 6,
                           loads=[4 if aid == 'rpg_rocket' else 6] * 3, table=t_round, table_count=ref['count'] if ref else None,
                           hand_cost=cost_each, best_cost=cost_each * (0.5 if aid == 'rpg_rocket' else 0.8), price=AMMO_PRICE[aid], min=None))

# =====================================================================
# 6. GUN PARTS
# =====================================================================
GS = I(m('gun_steel_sheet'))
PS = I(m('polymer_sheet'))
AS = I(m('tactical_alloy_sheet'))
PM = I('create:precision_mechanism')
ET = I('create:electron_tube')
FAB = 'arms_fabricator'


def part_row(itemid, machine_name, inputs, cost):
    setcost(m(itemid), cost)
    GUIDE_PARTS.append((ITEMS[itemid]['name'], machine_name, inputs, cost))


# Scrap
shaped('parts/scrap_barrel', ['SSS'], {'S': T('forge:plates/iron')}, result(m('scrap_barrel')))
part_row('scrap_barrel', 'Crafting Table', '3 Iron Sheets', 3 * c('forge:plates/iron'))
shaped('parts/scrap_receiver', ['SS', 'SI'], {'S': T('forge:plates/iron'), 'I': T('forge:ingots/iron')}, result(m('scrap_receiver')))
part_row('scrap_receiver', 'Crafting Table', '3 Iron Sheets, Iron Ingot', 3 * c('forge:plates/iron') + c('forge:ingots/iron'))
shaped('parts/scrap_trigger_group', ['SN', 'N '], {'S': T('forge:plates/iron'), 'N': T('forge:nuggets/iron')}, result(m('scrap_trigger_group')))
part_row('scrap_trigger_group', 'Crafting Table', 'Iron Sheet, 2 Iron Nuggets', c('forge:plates/iron') + 2 * c('forge:nuggets/iron'))
shaped('parts/scrap_stock', ['PPP', 'S  '], {'P': T('minecraft:planks'), 'S': T('forge:rods/wooden')}, result(m('scrap_stock')))
part_row('scrap_stock', 'Crafting Table', '3 Planks, Stick', 3 * c('minecraft:planks') + c('forge:rods/wooden'))
machine('scrap_barrel', FAB, [(T('forge:plates/iron'), 2)], result(m('scrap_barrel')), 60)
machine('scrap_receiver', FAB, [(T('forge:plates/iron'), 2), (T('forge:ingots/iron'), 1)], result(m('scrap_receiver')), 60)
machine('scrap_trigger_group', FAB, [(T('forge:plates/iron'), 1), (T('forge:nuggets/iron'), 1)], result(m('scrap_trigger_group')), 60)
machine('scrap_stock', FAB, [(T('minecraft:planks'), 2), (T('forge:rods/wooden'), 1)], result(m('scrap_stock'), 2), 40)

# Standard
sequenced('parts/standard_barrel', I(m('gun_steel_ingot')), m('incomplete_standard_barrel'),
          [('cutting', None), ('deploying', T('forge:plates/iron')), ('pressing', None)], [result(m('standard_barrel'))], loops=2)
part_row('standard_barrel', 'Sequenced Assembly (Saw > Deployer > Press, x2)', 'Gun Steel Ingot, 2 Iron Sheets',
         c(m('gun_steel_ingot')) + 2 * c('forge:plates/iron'))
mek('parts/standard_barrel_sawing', OrderedDict([('type', 'mekanism:sawing'), ('input', {'ingredient': I(m('gun_steel_ingot'))}),
                                                ('mainOutput', result(m('standard_barrel'))), ('secondaryChance', 0.25),
                                                ('secondaryOutput', result(m('recoil_spring')))]))
machine('standard_barrel', L, [(I(m('gun_steel_ingot')), 1)], result(m('standard_barrel')), 100,
        guide=('Standard Barrel', 'Gun Steel Ingot', 'no iron sheets needed'))
shaped('parts/standard_receiver', ['SSA', 'SCS'], {'S': GS, 'A': I('create:andesite_alloy'), 'C': I('create:cogwheel')},
       result(m('standard_receiver')), mechanical=True)
part_row('standard_receiver', 'Mechanical Crafting', '4 Gun Steel Sheets, Andesite Alloy, Cogwheel',
         4 * c(m('gun_steel_sheet')) + c('create:andesite_alloy') + c('create:cogwheel'))
mek('parts/standard_receiver_combining', OrderedDict([('type', 'mekanism:combining'),
                                                     ('extraInput', {'ingredient': T('mekanism:alloys/infused')}),
                                                     ('mainInput', OrderedDict([('amount', 3), ('ingredient', GS)])),
                                                     ('output', result(m('standard_receiver')))]))
machine('standard_receiver', FAB, [(GS, 3), (I('create:cogwheel'), 1)], result(m('standard_receiver')), 100)
sequenced('parts/standard_trigger_group', GS, m('incomplete_standard_trigger_group'),
          [('deploying', I('create:shaft')), ('deploying', T('forge:nuggets/iron')), ('pressing', None)], [result(m('standard_trigger_group'))])
part_row('standard_trigger_group', 'Sequenced Assembly (Deployer x2 > Press)', 'Gun Steel Sheet, Shaft, Iron Nugget',
         c(m('gun_steel_sheet')) + c('create:shaft') + c('forge:nuggets/iron'))
machine('standard_trigger_group', FAB, [(GS, 1), (I(m('recoil_spring')), 1)], result(m('standard_trigger_group'), 2), 80)
shaped('parts/standard_stock', ['PPPS', 'PP  '], {'P': T('minecraft:planks'), 'S': GS}, result(m('standard_stock')), mechanical=True)
part_row('standard_stock', 'Mechanical Crafting', '5 Planks, Gun Steel Sheet', 5 * c('minecraft:planks') + c(m('gun_steel_sheet')))
machine('standard_stock', FAB, [(T('minecraft:planks'), 3), (GS, 1)], result(m('standard_stock'), 2), 60)

# Military
sequenced('parts/military_barrel', I(m('standard_barrel')), m('incomplete_military_barrel'),
          [('deploying', GS), ('cutting', None), ('pressing', None)], [result(m('military_barrel'))], loops=2)
part_row('military_barrel', 'Sequenced Assembly (Deployer > Saw > Press, x2)', 'Standard Barrel, 2 Gun Steel Sheets',
         c(m('standard_barrel')) + 2 * c(m('gun_steel_sheet')))
machine('military_barrel', L, [(I(m('standard_barrel')), 1), (GS, 1)], result(m('military_barrel')), 140,
        guide=('Military-Grade Barrel', 'Standard Barrel + Gun Steel Sheet', '1 sheet instead of 2'))
shaped('parts/military_receiver', ['PSSP', 'MRES', 'PSSP'], {'P': PS, 'S': GS, 'M': PM, 'R': I(m('standard_receiver')), 'E': ET},
       result(m('military_receiver')), mechanical=True)
part_row('military_receiver', 'Mechanical Crafting', 'Standard Receiver, 5 Gun Steel Sheets, 4 Polymer, Precision Mechanism, Electron Tube',
         c(m('standard_receiver')) + 5 * c(m('gun_steel_sheet')) + 4 * c(m('polymer_sheet')) + c('create:precision_mechanism') + c('create:electron_tube'))
machine('military_receiver', FAB, [(I(m('standard_receiver')), 1), (GS, 3), (PS, 2), (PM, 1)], result(m('military_receiver')), 160)
sequenced('parts/military_trigger_group', I(m('standard_trigger_group')), m('incomplete_military_trigger_group'),
          [('deploying', PM), ('deploying', GS), ('pressing', None)], [result(m('military_trigger_group'))])
part_row('military_trigger_group', 'Sequenced Assembly (Deployer x2 > Press)', 'Standard Trigger Group, Precision Mechanism, Gun Steel Sheet',
         c(m('standard_trigger_group')) + c('create:precision_mechanism') + c(m('gun_steel_sheet')))
machine('military_trigger_group', FAB, [(I(m('standard_trigger_group')), 1), (PM, 1)], result(m('military_trigger_group')), 120)
shaped('parts/military_stock', ['PPPS', 'PP  '], {'P': PS, 'S': GS}, result(m('military_stock')), mechanical=True)
part_row('military_stock', 'Mechanical Crafting', '5 Polymer, Gun Steel Sheet', 5 * c(m('polymer_sheet')) + c(m('gun_steel_sheet')))
mek('parts/military_stock_combining', OrderedDict([('type', 'mekanism:combining'), ('extraInput', {'ingredient': GS}),
                                                   ('mainInput', OrderedDict([('amount', 4), ('ingredient', PS)])),
                                                   ('output', result(m('military_stock')))]))
machine('military_stock', FAB, [(PS, 3), (GS, 1)], result(m('military_stock')), 80)

# Elite
sequenced('parts/elite_barrel', I(m('military_barrel')), m('incomplete_elite_barrel'),
          [('deploying', AS), ('cutting', None), ('pressing', None)], [result(m('elite_barrel'))], loops=3)
part_row('elite_barrel', 'Sequenced Assembly (Deployer > Saw > Press, x3)', 'Military Barrel, 3 Tactical Alloy Sheets',
         c(m('military_barrel')) + 3 * c(m('tactical_alloy_sheet')))
machine('elite_barrel', L, [(I(m('military_barrel')), 1), (AS, 2)], result(m('elite_barrel')), 200, 50,
        guide=('Elite Barrel', 'Military Barrel + 2 Tactical Alloy Sheets', '2 sheets instead of 3'))
for variant, circuit, cond in [('mekanism', T('forge:circuits/advanced'), HAS_MEKANISM), ('create', PM, NOT_MEKANISM)]:
    shaped(f'parts/elite_receiver_{variant}', [' AAA ', 'AMRMA', ' ECE '],
           {'A': AS, 'M': PM, 'R': I(m('military_receiver')), 'E': ET, 'C': circuit}, result(m('elite_receiver')),
           mechanical=True, extra_conditions=[cond])
part_row('elite_receiver', 'Mechanical Crafting', 'Military Receiver, 5 Tactical Alloy Sheets, 2 Precision Mechanisms, 2 Electron Tubes, Advanced Control Circuit*',
         c(m('military_receiver')) + 5 * c(m('tactical_alloy_sheet')) + 2 * c('create:precision_mechanism') + 2 * c('create:electron_tube') + c('forge:circuits/advanced'))
machine('elite_receiver_mekanism', FAB, [(I(m('military_receiver')), 1), (AS, 3), (T('forge:circuits/advanced'), 1)],
        result(m('elite_receiver')), 240, 80, extra_conditions=[HAS_MEKANISM])
machine('elite_receiver_create', FAB, [(I(m('military_receiver')), 1), (AS, 3), (PM, 1), (ET, 2)],
        result(m('elite_receiver')), 240, 80, extra_conditions=[NOT_MEKANISM])
for variant, circuit, cond in [('mekanism', T('forge:circuits/basic'), HAS_MEKANISM), ('create', ET, NOT_MEKANISM)]:
    sequenced(f'parts/elite_trigger_group_{variant}', I(m('military_trigger_group')), m('incomplete_elite_trigger_group'),
              [('deploying', circuit), ('deploying', AS), ('pressing', None)], [result(m('elite_trigger_group'))], extra_conditions=[cond])
part_row('elite_trigger_group', 'Sequenced Assembly (Deployer x2 > Press)', 'Military Trigger Group, Basic Control Circuit*, Tactical Alloy Sheet',
         c(m('military_trigger_group')) + c('forge:circuits/basic') + c(m('tactical_alloy_sheet')))
machine('elite_trigger_group', FAB, [(I(m('military_trigger_group')), 1), (AS, 1)], result(m('elite_trigger_group')), 160, 80)
shaped('parts/elite_stock', ['PPPA', 'PP  '], {'P': PS, 'A': AS}, result(m('elite_stock')), mechanical=True)
part_row('elite_stock', 'Mechanical Crafting', '5 Polymer, Tactical Alloy Sheet', 5 * c(m('polymer_sheet')) + c(m('tactical_alloy_sheet')))
machine('elite_stock', FAB, [(PS, 3), (AS, 1)], result(m('elite_stock')), 120)

# small parts on the lathe
machine('recoil_spring', L, [(T('forge:ingots/iron'), 1)], result(m('recoil_spring'), 6), 40,
        guide=('Recoil Spring', 'Iron Ingot', '6 (crafting: 1 from 3 nuggets)'))

# Cheapest route for each intermediate, using the Tycoon machines (used for the "factory cost" comparison)
BEST = dict(COST)
BEST[m('gun_steel_ingot')] = c('forge:ingots/iron') + c('minecraft:coals')
BEST[m('gun_steel_sheet')] = BEST[m('gun_steel_ingot')]
BEST[m('polymer_sheet')] = (2 * c('minecraft:dried_kelp') + c('forge:slimeballs')) / 3
BEST[m('tactical_alloy_sheet')] = (2 * BEST[m('gun_steel_ingot')] + c('forge:gems/diamond')) / 3
BEST[m('recoil_spring')] = c('forge:ingots/iron') / 6
_gs, _ps, _as = BEST[m('gun_steel_sheet')], BEST[m('polymer_sheet')], BEST[m('tactical_alloy_sheet')]
BEST.update({
    m('scrap_barrel'): 2 * c('forge:plates/iron'), m('scrap_receiver'): 2 * c('forge:plates/iron') + c('forge:ingots/iron'),
    m('scrap_trigger_group'): c('forge:plates/iron') + c('forge:nuggets/iron'),
    m('scrap_stock'): (2 * c('minecraft:planks') + c('forge:rods/wooden')) / 2,
    m('standard_barrel'): BEST[m('gun_steel_ingot')], m('standard_receiver'): 3 * _gs + c('create:cogwheel'),
    m('standard_trigger_group'): (_gs + BEST[m('recoil_spring')]) / 2, m('standard_stock'): (3 * c('minecraft:planks') + _gs) / 2,
})
BEST.update({
    m('military_barrel'): BEST[m('standard_barrel')] + _gs,
    m('military_receiver'): BEST[m('standard_receiver')] + 3 * _gs + 2 * _ps + c('create:precision_mechanism'),
    m('military_trigger_group'): BEST[m('standard_trigger_group')] + c('create:precision_mechanism'), m('military_stock'): 3 * _ps + _gs,
})
BEST.update({
    m('elite_barrel'): BEST[m('military_barrel')] + 2 * _as,
    m('elite_receiver'): BEST[m('military_receiver')] + 3 * _as + c('forge:circuits/advanced'),
    m('elite_trigger_group'): BEST[m('military_trigger_group')] + _as, m('elite_stock'): 3 * _ps + _as,
})

# =====================================================================
# 7. GUNS
# =====================================================================
EXTRA = {
    'I': ('forge:ingots/iron', T('forge:ingots/iron')), 'C': ('forge:ingots/copper', T('forge:ingots/copper')),
    'G': ('forge:ingots/gold', T('forge:ingots/gold')), 'N': ('forge:plates/iron', T('forge:plates/iron')),
    'L': ('minecraft:logs', T('minecraft:logs')), 'S': (m('gun_steel_sheet'), GS), 'P': (m('polymer_sheet'), PS),
    'A': (m('tactical_alloy_sheet'), AS), 'Y': ('minecraft:spyglass', I('minecraft:spyglass')),
}
PART_LETTER = {'R': 'receiver', 'B': 'barrel', 'T': 'trigger_group', 'K': 'stock'}
GUN_MIN = {}
for v, ids in [('1.1.5', 'b93r g36k minigun spr15hb springfield1873'), ('1.1.6', 'timeless50'),
               ('1.1.7', 'fn_evolys fn_fal m1014 qbz_191 spas_12'),
               ('1.1.8', 'hk_mk23 kar98 lonetrail m9a4 rhino357 taurus500 taurus943'),
               ('1.2.0', 'ak12 ak74m hcar hk_mp7a1 hm50b m1866 m1897 mcx_spear_lt mk18 mrad pkm qr_24 scar_mk20 svd tec_9 urgi')]:
    for g in ids.split():
        GUN_MIN[g] = v

# gun id, tier, pattern (role and ammo come from TaCZ data)
GUNS = [
    ('glock_17', 'scrap', ['RB', 'T ']), ('cz75', 'scrap', ['RB', 'TC']), ('m1911', 'scrap', ['RB', 'TI']),
    ('uzi', 'scrap', ['RRB', 'TN ']), ('db_short', 'scrap', ['KRB', ' TB']), ('tec_9', 'scrap', ['RB', 'TN']),
    ('taurus943', 'scrap', ['RB', 'TL']), ('m1897', 'scrap', ['KRB', 'LT ']), ('springfield1873', 'scrap', ['KRB', 'TBL']),
    ('m1866', 'scrap', ['KRB', 'TBC']),

    ('p320', 'standard', ['RB', 'T ']), ('deagle', 'standard', ['RBB', 'TG ']), ('hk_mp5a5', 'standard', ['RRB', 'TS ']),
    ('ump45', 'standard', ['RRB', 'TSS']), ('m870', 'standard', ['KRBB', ' T  ']), ('db_long', 'standard', ['KRBB', ' TBB']),
    ('sks_tactical', 'standard', ['KRBB', ' TL ']), ('ak47', 'standard', ['KRBL', ' TS ']), ('type_81', 'standard', ['KRBL', ' TSS']),
    ('m16a1', 'standard', ['KRBS', ' TS ']), ('b93r', 'standard', ['RB', 'TS']), ('m9a4', 'standard', ['RB', 'TI']),
    ('hk_mk23', 'standard', ['RB', 'TC']), ('rhino357', 'standard', ['RBB', 'TS ']), ('kar98', 'standard', ['KRBBL', ' T   ']),
    ('spas_12', 'standard', ['KRBB', ' TS ']), ('m1014', 'standard', ['KRBB', ' TSS']), ('ak74m', 'standard', ['KRBL', ' TSL']),
    ('svd', 'standard', ['KRBBY', ' TS  ']), ('g36k', 'standard', ['KRBS', ' TSS']),

    ('vector45', 'military', ['RRB', 'TP ']), ('p90', 'military', ['PRRB', 'PT  ']), ('deagle_golden', 'military', ['RBB', 'TGG']),
    ('m4a1', 'military', ['KRBS', ' TP ']), ('hk416d', 'military', ['KRBS', ' TSP']), ('m16a4', 'military', ['KRBB', ' TS ']),
    ('scar_l', 'military', ['KRBP', ' TS ']), ('aug', 'military', ['KRBY', ' TS ']), ('qbz_95', 'military', ['KRB', 'PTS']),
    ('rpk', 'military', ['KRBB', ' TSS']), ('mk14', 'military', ['KRBBY', ' TS  ']), ('hk_g3', 'military', ['KRBBS', ' TS  ']),
    ('m700', 'military', ['KRBBY', ' T   ']), ('taurus500', 'military', ['RBB', 'TGS']), ('timeless50', 'military', ['RBB', 'TPG']),
    ('hk_mp7a1', 'military', ['RRB', 'TPP']), ('ak12', 'military', ['KRBP', ' TSS']), ('mk18', 'military', ['KRBS', ' TPP']),
    ('urgi', 'military', ['KRBS', ' TPS']), ('qr_24', 'military', ['KRBP', ' TSP']), ('qbz_191', 'military', ['KRBP', ' TPS']),
    ('spr15hb', 'military', ['KRBBY', ' TP  ']), ('fn_fal', 'military', ['KRBBS', ' TP  ']), ('scar_mk20', 'military', ['KRBBY', ' TSP ']),
    ('lonetrail', 'military', ['RBB', 'TYS']), ('pkm', 'military', ['KRBBS', ' TSS ']),
    ('rpg7', 'military', ['PBBRB', '  T  ']), ('m320', 'military', ['PRB', 'TK ']),

    ('scar_h', 'elite', ['KRBA', ' TAP']), ('aa12', 'elite', ['KRBB', ' TAA']), ('m249', 'elite', ['KRBBA', ' TAAA']),
    ('ai_awp', 'elite', ['KRBBY', ' TA  ']), ('m95', 'elite', ['KRBBBY', ' TA   ']), ('m107', 'elite', ['KRBBBY', ' TAA  ']),
    ('minigun', 'elite', ['BBBRB', ' TAA ']),
    ('fn_evolys', 'elite', ['KRBBP', ' TAAA']), ('hcar', 'elite', ['KRBA', ' TAA']), ('mcx_spear_lt', 'elite', ['KRBP', ' TAA']),
    ('mrad', 'elite', ['KRBBY', ' TAA ']), ('hm50b', 'elite', ['KRBBBY', ' TAP  ']),
]
ROLE = {'pistol': 'Pistol', 'smg': 'SMG', 'rifle': 'Rifle', 'shotgun': 'Shotgun', 'sniper': 'Sniper', 'mg': 'LMG',
        'rpg': 'Launcher', 'dmr': 'DMR'}
GUN_MARKUP = {'scrap': (2.2, 20), 'standard': (2.0, 75), 'military': (1.9, 200), 'elite': (1.8, 500)}
BLUEPRINT_PRICE = {'scrap': (150, 0), 'standard': (600, 1), 'military': (2500, 2), 'elite': (8000, 3)}
GUN_PRICE, GUN_COST, GUIDE_GUNS, BLUEPRINTS = {}, {}, [], []
assert len({g[0] for g in GUNS}) == len(GUNS) == len(REF['guns']), (len(GUNS), len(REF['guns']))


def gun_nbt(gid, mode, ns='tacz'):
    return '{GunId:"%s:%s",GunFireMode:"%s",GunCurrentAmmoCount:0,HasBulletInBarrel:0b}' % (ns, gid, mode)


def blueprint_nbt(gun_id, tier):
    return '{Gun:"%s",Tier:%d}' % (gun_id, tier)


for gid, tier, pattern in GUNS:
    info = REF['guns'][gid]
    vc = vcond(GUN_MIN.get(gid))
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
    nbt = gun_nbt(gid, info['fire'])
    shaped(f'guns/{tier}/{gid}', pattern, key, result('tacz:modern_kinetic_gun', 1, nbt), mechanical=tier != 'scrap',
           extra_conditions=vc or None)
    # Arms Fabricator: blueprint + parts only, fewer barrels
    nb = 2 if letters.count('B') >= 3 else 1
    fab = [(NBT(m('blueprint'), {'Gun': f'tacz:{gid}'}), 1, False), (I(m(f'{tier}_receiver')), 1),
           (I(m(f'{tier}_barrel')), nb), (I(m(f'{tier}_trigger_group')), 1)]
    fab_cost = BEST[m(f'{tier}_receiver')] + nb * BEST[m(f'{tier}_barrel')] + BEST[m(f'{tier}_trigger_group')]
    if 'K' in letters:
        fab.append((I(m(f'{tier}_stock')), 1))
        fab_cost += BEST[m(f'{tier}_stock')]
    machine(f'guns/{gid}', FAB, fab, result('tacz:modern_kinetic_gun', 1, nbt), 200, 60, extra_conditions=vc or None)
    # reverse engineer a gun into its blueprint (gun is not consumed)
    machine(f'blueprints/{gid}', FAB, [(NBT('tacz:modern_kinetic_gun', {'GunId': f'tacz:{gid}'}), 1, False),
                                       (I('minecraft:paper'), 8), (T('forge:dyes/blue'), 1)],
            result(m('blueprint'), 1, blueprint_nbt(f'tacz:{gid}', TIER_NUM[tier])), 400, 40, extra_conditions=vc or None)
    mult, flat = GUN_MARKUP[tier]
    t_cost = table_cost(REF['gun_recipes'][gid]) if gid in REF['gun_recipes'] else 0
    # tier ladder first; guns TaCZ itself makes expensive get up to a 40% premium
    premium = min(1.4, max(1.0, (t_cost / cost) ** 0.35)) if t_cost else 1.0
    price = round((cost * mult + flat) * premium / 5) * 5
    GUN_PRICE[gid] = price
    GUN_COST[gid] = cost
    BLUEPRINTS.append((f'tacz:{gid}', TIER_NUM[tier], tier, GUN_MIN.get(gid)))
    GUIDE_GUNS.append(dict(label=info['name'], gid=gid, tier=tier, role=ROLE.get(info['type'], info['type']), ammo=info['ammo'],
                           mech=tier != 'scrap', cost=cost, fab_cost=fab_cost, table=t_cost, price=price, min=GUN_MIN.get(gid)))

# =====================================================================
# 8. ATTACHMENTS (Arms Fabricator)
# =====================================================================
LENS = I(m('optic_lens'))
SPRING = I(m('recoil_spring'))
ATTACHMENTS = [
    # id, inputs, shop price (for sell-price cap)
    ('sight_rmr_dot', [(LENS, 1), (GS, 1), (T('forge:dusts/redstone'), 1)], 120),
    ('sight_t1', [(LENS, 1), (GS, 1), (T('forge:dusts/glowstone'), 1)], 150),
    ('sight_exp3', [(LENS, 2), (PS, 1), (T('forge:dusts/redstone'), 2)], 400),
    ('scope_retro_2x', [(LENS, 2), (GS, 1), (T('forge:ingots/copper'), 2)], 350),
    ('scope_acog_ta31', [(LENS, 2), (GS, 2), (I('minecraft:spyglass'), 1)], 500),
    ('scope_elcan_4x', [(LENS, 3), (PS, 2), (I('minecraft:spyglass'), 1)], 1200),
    ('scope_lpvo_1_6', [(LENS, 3), (AS, 1), (I('minecraft:spyglass'), 1)], 1500),
    ('scope_standard_8x', [(LENS, 4), (AS, 2), (I('minecraft:spyglass'), 1), (T('forge:gems/diamond'), 1)], 3000),
    ('muzzle_brake_pioneer', [(GS, 2), (I('minecraft:flint'), 1)], 90),
    ('muzzle_compensator_trident', [(GS, 2), (PS, 1), (I('minecraft:flint'), 1)], 400),
    ('muzzle_silencer_ursus', [(GS, 3), (T('minecraft:wool'), 2)], 600),
    ('muzzle_silencer_phantom_s1', [(PS, 2), (T('minecraft:wool'), 2)], 600),
    ('muzzle_silencer_vulture', [(AS, 2), (T('minecraft:wool'), 3)], 1500),
    ('grip_vertical_military', [(PS, 2)], 100),
    ('grip_vertical_ranger', [(PS, 2), (I('minecraft:leather'), 1)], 350),
    ('grip_magpul_afg_2', [(PS, 1), (T('forge:string'), 2)], 200),
    ('light_extended_mag_1', [(GS, 2), (SPRING, 1), (T('forge:nuggets/iron'), 2)], 120),
    ('light_extended_mag_2', [(PS, 2), (SPRING, 1)], 450),
    ('extended_mag_1', [(GS, 3), (SPRING, 1), (T('forge:ingots/iron'), 1)], 140),
    ('extended_mag_2', [(PS, 2), (SPRING, 2), (GS, 1)], 500),
    ('extended_mag_3', [(AS, 2), (SPRING, 2)], 1500),
    ('sniper_extended_mag_1', [(GS, 2), (SPRING, 1), (T('forge:ingots/copper'), 1)], 400),
    ('ammo_mod_fmj', [(T('forge:ingots/copper'), 4), (GS, 1)], 400),
    ('ammo_mod_hp', [(T('forge:ingots/lead'), 4), (GS, 1)], 900),
    ('ammo_mod_i', [(I('minecraft:blaze_powder'), 4), (GS, 1)], 1200),
]
ATTACH_COST = {'forge:dusts/glowstone': 3.0, 'minecraft:flint': 1.0, 'minecraft:wool': 2.0, 'minecraft:leather': 4.0,
               'forge:string': 1.0, 'minecraft:blaze_powder': 8.0}
ATTACH_PRICE = {}
GUIDE_ATTACH = []
for aid, ins, shop in ATTACHMENTS:
    cost = 0.0
    names = []
    for ing, n in ins:
        k = ing.get('tag') or ing.get('item')
        cost += n * COST.get(k, ATTACH_COST.get(k, 5.0))
        names.append(f'{n}x {k.split(":")[-1].split("/")[-1].replace("_", " ")}')
    cond = [tag_present('forge:ingots/lead')] if any(i[0] == T('forge:ingots/lead') for i in ins) else None
    machine(f'attachments/{aid}', FAB, ins, result('tacz:attachment', 1, '{AttachmentId:"tacz:%s"}' % aid), 160, 50,
            extra_conditions=cond)
    ATTACH_PRICE[aid] = round(min(shop * 0.6, max(cost * 1.6, cost + 20)), 2)
    GUIDE_ATTACH.append((aid, ', '.join(names), cost, ATTACH_PRICE[aid], shop))

# =====================================================================
# 9. LEGENDARY GUNS (built-in TaCZ gun data, recoloured from the GPL TaCZ default pack)
# =====================================================================
LEGENDARY = [
    dict(id='sunforge', base='deagle', name='Sunforge', theme=['#2a1400', '#7a4a08', '#d4a017', '#ffe58a', '#fffbe6'],
         extra=('minecraft:gold_block', 2), lore='A hand cannon tempered in a dying star. Every round sets its target ablaze.',
         mods=dict(damage=2.4, armor_ignore=0.6, headshot=2.5, ignite=True, rpm=1.15, ammo_amount=9)),
    dict(id='nightfall', base='vector45', name='Nightfall', theme=['#07040d', '#1e0f33', '#4a2380', '#8a5ad0', '#d8c2ff'],
         extra=('minecraft:crying_obsidian', 4), lore='Whisper-quiet and vicious. Rounds punch through several targets.',
         mods=dict(damage=1.7, rpm=1.15, pierce=3, inaccuracy=0.6, recoil=0.5)),
    dict(id='tempest', base='hk416d', name='Tempest', theme=['#03111a', '#0a3550', '#1680a8', '#4fd8f0', '#e6fdff'],
         extra=('minecraft:lightning_rod', 4), lore='Storm-forged rifle. Faster rounds, almost no recoil.',
         mods=dict(damage=1.8, rpm=1.1, recoil=0.5, speed=1.4, armor_ignore=0.5)),
    dict(id='dragonbreath', base='aa12', name='Dragonbreath', theme=['#1a0300', '#5a0d02', '#c4300a', '#ff8a1a', '#ffe9a0'],
         extra=('minecraft:blaze_rod', 8), lore='Full-auto inferno. Each shell sprays burning pellets.',
         mods=dict(damage=1.6, ignite=True, bullet_amount=14, ammo_amount=12)),
    dict(id='thunderclap', base='m95', name='Thunderclap', theme=['#0a0d14', '#1d2a45', '#3a5a8c', '#8fb4e0', '#fff2a0'],
         extra=('minecraft:tnt', 6), lore='Anti-materiel rifle whose rounds burst on impact and tear through cover.',
         mods=dict(damage=1.5, pierce=6, explosion=dict(explode=True, damage=45, radius=2.5, knockback=True, destroy_block=False, delay=0))),
    dict(id='ironwall', base='m249', name='Ironwall', theme=['#140d04', '#3d2a10', '#7a5a26', '#c49a52', '#f2e0b0'],
         extra=('minecraft:netherite_scrap', 2), lore='A bronze-plated fortress of a machine gun with a bottomless box.',
         mods=dict(damage=1.6, ammo_amount=200, recoil=0.6, inaccuracy=0.7)),
    dict(id='starfall', base='scar_h', name='Starfall', theme=['#0b1220', '#2a4466', '#6fa8d8', '#d6f2ff', '#ffffff'],
         extra=('minecraft:glowstone', 8), lore='Its rounds fly dead straight at extreme speed and pierce armour.',
         mods=dict(damage=2.0, speed=2.5, gravity=0.0, pierce=5, armor_ignore=0.8)),
    dict(id='worldbreaker', base='rpg7', name='Worldbreaker', theme=['#0d0204', '#3a0610', '#8c1022', '#e0405a', '#ffd0d6'],
         extra=('minecraft:magma_block', 8), lore='Launcher of last resort. A wider, deadlier blast.',
         mods=dict(speed=1.5, explosion_scale=dict(damage=2.2, radius=1.7))),
]
LEGEND_NS = MODID
LEGEND_MIN = '1.2.0'


def load_base(rel):
    import json5
    with open(os.path.join(BASE, rel), encoding='utf-8') as f:
        return json5.loads(f.read())


def scale_pairs(entries, f):
    for e in entries:
        e['value'] = [round(v * f, 3) for v in e['value']]


def apply_mods(d, mods):
    b = d['bullet']
    if 'damage' in mods:
        b['damage'] = round(b['damage'] * mods['damage'], 2)
        for adj in b.get('extra_damage', {}).get('damage_adjust', []):
            adj['damage'] = round(adj['damage'] * mods['damage'], 2)
    ed = b.setdefault('extra_damage', {})
    if 'armor_ignore' in mods:
        ed['armor_ignore'] = mods['armor_ignore']
    if 'headshot' in mods:
        ed['head_shot_multiplier'] = mods['headshot']
    if mods.get('ignite'):
        b['ignite'] = True
    for k in ('pierce', 'gravity', 'bullet_amount'):
        if k in mods:
            b[k] = mods[k]
    if 'speed' in mods:
        b['speed'] = round(b['speed'] * mods['speed'], 1)
    if 'explosion' in mods:
        b['explosion'] = mods['explosion']
    if 'explosion_scale' in mods and 'explosion' in b:
        for k, f in mods['explosion_scale'].items():
            b['explosion'][k] = round(b['explosion'][k] * f, 2)
    if 'rpm' in mods and 'rpm' in d:
        d['rpm'] = min(1200, int(d['rpm'] * mods['rpm']))
    if 'ammo_amount' in mods:
        f = mods['ammo_amount'] / d['ammo_amount']
        d['ammo_amount'] = mods['ammo_amount']
        if 'extended_mag_ammo_amount' in d:
            d['extended_mag_ammo_amount'] = [int(round(x * f)) for x in d['extended_mag_ammo_amount']]
    if 'recoil' in mods and 'recoil' in d:
        for axis in ('pitch', 'yaw'):
            if axis in d['recoil']:
                scale_pairs(d['recoil'][axis], mods['recoil'])
    if 'inaccuracy' in mods and 'inaccuracy' in d:
        for k in d['inaccuracy']:
            if k != 'aim':
                d['inaccuracy'][k] = round(d['inaccuracy'][k] * mods['inaccuracy'], 3)
    return d


GUIDE_LEGEND = []
LEGEND_FILES = {}       # relative resource path -> json object
LEGEND_TEXTURES = {}    # relative resource path -> (source png, theme)


def build_legendary():
    for i, L_ in enumerate(LEGENDARY):
        lid, base = L_['id'], L_['base']
        idx = load_base(f'data/tacz/index/guns/{base}.json')
        data = apply_mods(copy.deepcopy(load_base(f'data/tacz/data/guns/{base}_data.json')), L_['mods'])
        disp = copy.deepcopy(load_base(f'assets/tacz/display/guns/{base}_display.json'))
        def retex(value, kind):
            # "tacz:gun/uv/hk416a5" -> recoloured copy at "tacztycoon:gun/uv/<legendary id>"
            if not isinstance(value, str) or not value.startswith(f'tacz:gun/{kind}/'):
                return value
            src = f"assets/tacz/textures/{value.split(':', 1)[1]}.png"
            if not os.path.exists(os.path.join(BASE, src)):
                return value
            LEGEND_TEXTURES[f'assets/{LEGEND_NS}/textures/gun/{kind}/{lid}.png'] = (src, L_['theme'])
            return f'{LEGEND_NS}:gun/{kind}/{lid}'

        disp['texture'] = retex(disp.get('texture'), 'uv')
        for kind in ('hud', 'slot'):
            if kind in disp:
                disp[kind] = retex(disp[kind], kind)
        if isinstance(disp.get('lod'), dict):
            disp['lod']['texture'] = retex(disp['lod'].get('texture'), 'lod')
        new_idx = OrderedDict([('name', f'{LEGEND_NS}.gun.{lid}.name'), ('display', f'{LEGEND_NS}:{lid}_display'),
                               ('data', f'{LEGEND_NS}:{lid}_data'), ('tooltip', f'{LEGEND_NS}.gun.{lid}.desc'),
                               ('type', idx.get('type', 'rifle')), ('sort', 900 + i)])
        if 'item_type' in idx:
            new_idx['item_type'] = idx['item_type']
        LEGEND_FILES[f'data/{LEGEND_NS}/index/guns/{lid}.json'] = new_idx
        LEGEND_FILES[f'data/{LEGEND_NS}/data/guns/{lid}_data.json'] = data
        LEGEND_FILES[f'assets/{LEGEND_NS}/display/guns/{lid}_display.json'] = disp
        allow = os.path.join(BASE, f'data/tacz/tacz_tags/attachments/allow_attachments/{base}.json')
        if os.path.exists(allow):
            LEGEND_FILES[f'data/{LEGEND_NS}/tacz_tags/attachments/allow_attachments/{lid}.json'] = load_base(
                f'data/tacz/tacz_tags/attachments/allow_attachments/{base}.json')
        LANG[f'{LEGEND_NS}.gun.{lid}.name'] = f'§6{L_["name"]}'
        LANG[f'{LEGEND_NS}.gun.{lid}.desc'] = L_['lore']

        base_info = REF['guns'][base]
        mode = data['fire_mode'][0].upper()
        gun_id = f'{LEGEND_NS}:{lid}'
        extra_item, extra_n = L_['extra']
        vc = vcond(LEGEND_MIN)
        machine(f'legendary/{lid}', FAB, [
            (NBT(m('blueprint'), {'Gun': gun_id}), 1, False),
            (NBT('tacz:modern_kinetic_gun', {'GunId': f'tacz:{base}'}), 1),
            (I(m('legendary_core')), 1), (I(extra_item), extra_n)],
            result('tacz:modern_kinetic_gun', 1, gun_nbt(lid, mode, LEGEND_NS)), 600, 120, extra_conditions=vc)
        machine(f'legendary_blueprints/{lid}', FAB, [(I(m('legendary_core')), 1), (I('minecraft:paper'), 8), (I(extra_item), extra_n)],
                result(m('blueprint'), 1, blueprint_nbt(gun_id, 5)), 400, 80, extra_conditions=vc)
        extra_cost = {'minecraft:gold_block': 108, 'minecraft:crying_obsidian': 20, 'minecraft:lightning_rod': 20,
                      'minecraft:blaze_rod': 15, 'minecraft:tnt': 25, 'minecraft:netherite_scrap': 600,
                      'minecraft:glowstone': 12, 'minecraft:magma_block': 6}[extra_item] * extra_n
        cost = GUN_COST[base] + c(m('legendary_core')) + extra_cost
        price = int(round((cost * 2 + 10000) / 100) * 100)
        GUN_PRICE[f'{LEGEND_NS}:{lid}'] = price
        BLUEPRINTS.append((gun_id, 5, 'legendary', LEGEND_MIN))
        stats = [f"x{L_['mods'].get('damage', 1)} damage"] if 'damage' in L_['mods'] else []
        for k, label in [('ignite', 'incendiary'), ('pierce', 'pierce {}'), ('explosion', 'explosive rounds'),
                         ('explosion_scale', 'bigger blast'), ('speed', 'x{} velocity'), ('rpm', 'x{} fire rate'),
                         ('ammo_amount', '{}-round mag'), ('recoil', 'x{} recoil'), ('armor_ignore', '{:.0%} armour pierce')]:
            if k in L_['mods']:
                v = L_['mods'][k]
                stats.append(label.format(v) if '{' in label else label)
        GUIDE_LEGEND.append(dict(name=L_['name'], id=gun_id, base=base_info['name'], ammo=base_info['ammo'],
                                 extra=f'{extra_n}x {extra_item.split(":")[1].replace("_", " ")}', stats=', '.join(stats),
                                 lore=L_['lore'], price=price, cost=cost))


# Legendary core: two ways to build it
machine('legendary_core', FAB, [(I(m('tactical_alloy_ingot')), 4), (I('minecraft:diamond_block'), 1),
                                (T('forge:ingots/netherite'), 1), (PM, 2)], result(m('legendary_core')), 800, 200)
machine('legendary_core_atomic', FAB, [(I(m('tactical_alloy_ingot')), 4), (I('minecraft:diamond_block'), 1),
                                       (I('mekanism:alloy_atomic'), 4), (PM, 2)], result(m('legendary_core')), 800, 200)
setcost(m('legendary_core'), 4 * c(m('tactical_alloy_ingot')) + c('minecraft:diamond_block') + c('forge:ingots/netherite')
        + 2 * c('create:precision_mechanism'))
build_legendary()

# upgrade chips
machine('overclock_chip', FAB, [(I('minecraft:redstone_block'), 1), (T('forge:ingots/gold'), 4), (ET, 2)],
        result(m('overclock_chip')), 200)
machine('efficiency_chip', FAB, [(I('minecraft:redstone_block'), 1), (I('minecraft:lapis_block'), 1), (ET, 2)],
        result(m('efficiency_chip')), 200)

# =====================================================================
# 10. MACHINES & BUSINESS ITEMS (crafting)
# =====================================================================
MACHINES = ['arms_foundry', 'rifling_lathe', 'cartridge_loader', 'arms_fabricator', 'combustion_generator']
MACHINE_INFO = {
    'arms_foundry': ('Arms Foundry', 'Smelts gun steel, polymer, tactical alloy, smokeless powder and brass at better ratios than any other route.'),
    'rifling_lathe': ('Rifling Lathe', 'Turns barrels, casings, bullet heads and springs. Pick the output when several fit.'),
    'cartridge_loader': ('Cartridge Loader', 'Loads casings, bullet heads and powder into the most rounds per batch. Nitro Propellant gives the best yield.'),
    'arms_fabricator': ('Arms Fabricator', 'Assembles guns from parts plus a blueprint, crafts attachments, parts, chips, and legendary weapons.'),
    'combustion_generator': ('Combustion Generator', 'Burns furnace fuel into Forge Energy (60 FE/t) and feeds adjacent machines. Mekanism power works too.'),
}
shaped('business/machine_frame', ['SIS', 'I I', 'SIS'], {'S': GS, 'I': T('forge:ingots/iron')}, result(m('machine_frame')))
setcost(m('machine_frame'), 4 * c(m('gun_steel_sheet')) + 4 * c('forge:ingots/iron'))
shaped('business/combustion_generator', ['III', 'IFI', 'IKI'],
       {'I': T('forge:ingots/iron'), 'F': I(m('machine_frame')), 'K': I('minecraft:furnace')}, result(m('combustion_generator')))
shaped('business/arms_foundry', ['BKB', 'BFB', 'BCB'],
       {'B': I('minecraft:bricks'), 'K': I('minecraft:blast_furnace'), 'F': I(m('machine_frame')), 'C': T('forge:storage_blocks/copper')},
       result(m('arms_foundry')))
shaped('business/rifling_lathe', ['SDS', 'CFC', 'SAS'],
       {'S': GS, 'D': T('forge:gems/diamond'), 'C': I('create:cogwheel'), 'F': I(m('machine_frame')), 'A': I('create:andesite_alloy')},
       result(m('rifling_lathe')))
shaped('business/cartridge_loader', ['SPS', 'HFH', 'SRS'],
       {'S': GS, 'P': I('create:mechanical_press'), 'H': I('minecraft:hopper'), 'F': I(m('machine_frame')), 'R': T('forge:dusts/redstone')},
       result(m('cartridge_loader')))
shaped('business/arms_fabricator', ['SMS', 'EFE', 'SCS'],
       {'S': GS, 'M': I('create:mechanical_crafter'), 'E': ET, 'F': I(m('machine_frame')), 'C': I('minecraft:crafting_table')},
       result(m('arms_fabricator')))
shapeless('business/arms_dealer_contract', [I('minecraft:paper'), I('minecraft:paper'), T('forge:ingots/gold'), T('forge:dyes/black')],
          result(m('arms_dealer_contract')))
shapeless('business/shopkeeper_contract', [I('minecraft:paper'), I('minecraft:paper'), T('forge:ingots/gold'), T('forge:dyes/green')],
          result(m('shopkeeper_contract')))
shaped('business/shipping_crate', ['PGP', 'PCP', 'PAP'],
       {'P': T('minecraft:planks'), 'G': T('forge:ingots/gold'), 'C': T('forge:chests/wooden'), 'A': I('create:andesite_casing')},
       result(m('shipping_crate')))

# =====================================================================
# 11. PRICES
# =====================================================================
price_entries = []
for gid, price in GUN_PRICE.items():
    full = gid if ':' in gid else f'tacz:{gid}'
    price_entries.append(OrderedDict([('item', 'tacz:modern_kinetic_gun'), ('nbt', '{GunId:"%s"}' % full), ('price', price)]))
for aid, price in AMMO_PRICE.items():
    price_entries.append(OrderedDict([('item', 'tacz:ammo'), ('nbt', ammo_nbt(aid)), ('price', price)]))
for aid, price in ATTACH_PRICE.items():
    price_entries.append(OrderedDict([('item', 'tacz:attachment'), ('nbt', '{AttachmentId:"tacz:%s"}' % aid), ('price', price)]))
price_entries.append(OrderedDict([('item', 'tacz:modern_kinetic_gun'), ('price', 50)]))
price_entries.append(OrderedDict([('item', 'tacz:ammo'), ('price', 0.25)]))
SELL_MARKUP = {'part': 1.15, 'material': 1.1}
NOT_SOLD = {'overclock_chip', 'efficiency_chip', 'machine_frame'}
for iid in ITEM_ORDER:
    if iid.startswith('incomplete_') or iid in NOT_SOLD or m(iid) not in COST:
        continue
    kind = 'part' if ITEMS[iid]['tier'] else 'material'
    price_entries.append(OrderedDict([('item', m(iid)), ('price', round(c(m(iid)) * SELL_MARKUP[kind], 2))]))

# =====================================================================
# 12. SHOP
# =====================================================================
def offer(itemid, count, price, rank=0, nbt=None, tacz_min=None):
    o = OrderedDict([('item', itemid)])
    if count != 1:
        o['count'] = count
    if nbt:
        o['nbt'] = nbt
    o['price'] = price
    if rank:
        o['rank'] = rank
    if tacz_min:
        o['tacz_min'] = tacz_min
    return o


def attach(aid, price, rank):
    return offer('tacz:attachment', 1, price, rank, '{AttachmentId:"tacz:%s"}' % aid)


SHOP = OrderedDict()
SHOP['00_business'] = ('business', [
    offer(m('arms_dealer_contract'), 1, 150), offer(m('shopkeeper_contract'), 1, 150), offer(m('shipping_crate'), 1, 1500, 1),
])
SHOP['05_machines'] = ('machines', [
    offer(m('machine_frame'), 1, 250, 1), offer(m('combustion_generator'), 1, 450, 1), offer(m('arms_foundry'), 1, 1500, 1),
    offer(m('rifling_lathe'), 1, 1800, 1), offer(m('cartridge_loader'), 1, 1800, 1), offer(m('arms_fabricator'), 1, 4500, 2),
    offer(m('efficiency_chip'), 1, 900, 2), offer(m('overclock_chip'), 1, 1200, 2), offer(m('legendary_core'), 1, 12000, 4),
])
SHOP['06_blueprints'] = ('blueprints', [
    offer(m('blueprint'), 1, BLUEPRINT_PRICE[t][0] if t != 'legendary' else 40000,
          BLUEPRINT_PRICE[t][1] if t != 'legendary' else 4, blueprint_nbt(g, n), tacz_min=v)
    for g, n, t, v in BLUEPRINTS
])
SHOP['10_materials'] = ('materials', [
    offer('minecraft:iron_ingot', 16, 96), offer('minecraft:copper_ingot', 16, 48), offer('minecraft:coal', 16, 32),
    offer('minecraft:gunpowder', 16, 64), offer('minecraft:oak_log', 16, 48), offer('minecraft:string', 8, 8),
    offer('minecraft:redstone', 16, 48), offer('minecraft:gold_ingot', 8, 96), offer('create:zinc_ingot', 16, 80),
    offer('minecraft:dried_kelp', 32, 16), offer('minecraft:slime_ball', 8, 48), offer('minecraft:andesite', 64, 32),
    offer('minecraft:glass', 32, 32), offer('minecraft:quartz', 16, 48),
    offer('create:brass_ingot', 16, 128, 1), offer('minecraft:obsidian', 8, 64, 1), offer('minecraft:blaze_rod', 4, 60, 1),
    offer('mekanism:ingot_lead', 16, 64, 1), offer('mekanism:ingot_osmium', 16, 96, 1), offer('mekanism:ingot_steel', 16, 192, 2),
    offer('minecraft:diamond', 1, 120, 2), offer('minecraft:tnt', 4, 100, 2), offer('minecraft:spyglass', 1, 30, 2),
    offer('minecraft:netherite_scrap', 1, 900, 4),
])
SHOP['20_create'] = ('create', [
    offer('create:andesite_alloy', 16, 64), offer('create:shaft', 16, 16), offer('create:cogwheel', 16, 48),
    offer('create:large_cogwheel', 8, 40), offer('create:water_wheel', 1, 20), offer('create:hand_crank', 1, 5),
    offer('create:mechanical_press', 1, 60), offer('create:depot', 1, 10), offer('create:basin', 1, 12),
    offer('create:belt_connector', 8, 24), offer('create:andesite_funnel', 4, 16), offer('create:andesite_casing', 8, 32),
    offer('create:gearbox', 1, 12), offer('create:encased_fan', 1, 30), offer('create:millstone', 1, 30),
    offer('create:wrench', 1, 10), offer('create:goggles', 1, 15),
    offer('create:mechanical_mixer', 1, 80, 1), offer('create:mechanical_saw', 1, 55, 1), offer('create:deployer', 1, 90, 1),
    offer('create:blaze_burner', 1, 150, 1), offer('create:mechanical_crafter', 4, 160, 1), offer('create:brass_casing', 8, 96, 1),
    offer('create:brass_funnel', 4, 40, 1), offer('create:electron_tube', 4, 48, 1), offer('create:large_water_wheel', 1, 60, 1),
    offer('create:windmill_bearing', 1, 40, 1), offer('create:white_sail', 8, 16, 1), offer('create:crushing_wheel', 2, 120, 1),
    offer('create:spout', 1, 70, 1), offer('create:item_drain', 1, 30, 1), offer('create:fluid_tank', 1, 30, 1),
    offer('create:mechanical_pump', 1, 25, 1), offer('create:fluid_pipe', 16, 32, 1), offer('create:chute', 8, 24, 1),
    offer('create:smart_chute', 1, 40, 1),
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
    offer('mekanism:precision_sawmill', 1, 400, 1), offer('mekanism:combiner', 1, 500, 2),
    offer('mekanism:pressurized_reaction_chamber', 1, 1200, 2), offer('mekanism:chemical_oxidizer', 1, 600, 2),
    offer('mekanismgenerators:wind_generator', 1, 600, 2), offer('mekanism:advanced_control_circuit', 4, 160, 2),
    offer('mekanism:hdpe_sheet', 8, 80, 2), offer('mekanism:alloy_infused', 8, 120, 2), offer('mekanism:enriched_diamond', 4, 220, 3),
    offer('mekanism:elite_control_circuit', 4, 400, 3), offer('mekanism:alloy_reinforced', 8, 400, 3),
    offer('mekanism:alloy_atomic', 4, 1600, 4), offer('mekanism:upgrade_speed', 1, 250, 3), offer('mekanism:upgrade_energy', 1, 250, 3),
])
SHOP['40_gear'] = ('gear', [
    offer('tacz:target', 1, 20),
    attach('sight_rmr_dot', 120, 1), attach('sight_t1', 150, 1), attach('grip_vertical_military', 100, 1),
    attach('muzzle_brake_pioneer', 90, 1), attach('light_extended_mag_1', 120, 1), attach('extended_mag_1', 140, 1),
    attach('oem_stock_light', 80, 1), offer('tacz:ammo_box', 1, 150, 1),
    attach('scope_acog_ta31', 500, 2), attach('scope_retro_2x', 350, 2), attach('sight_exp3', 400, 2),
    attach('muzzle_silencer_ursus', 600, 2), attach('muzzle_compensator_trident', 400, 2), attach('grip_vertical_ranger', 350, 2),
    attach('light_extended_mag_2', 450, 2), attach('extended_mag_2', 500, 2), attach('stock_tactical_ar', 300, 2),
    attach('ammo_mod_fmj', 400, 2),
    attach('scope_elcan_4x', 1200, 3), attach('scope_lpvo_1_6', 1500, 3), attach('muzzle_silencer_vulture', 1500, 3),
    attach('sniper_extended_mag_2', 900, 3), attach('ammo_mod_hp', 900, 3), attach('ammo_mod_i', 1200, 3), attach('extended_mag_3', 1500, 3),
    attach('scope_standard_8x', 3000, 4), attach('ammo_mod_he', 4000, 4), attach('stock_militech_b5', 2000, 4),
])
SHOP['50_supplies'] = ('supplies', [
    offer('minecraft:bread', 16, 16), offer('minecraft:cooked_beef', 16, 40), offer('minecraft:torch', 32, 8),
    offer('minecraft:chest', 4, 8), offer('minecraft:oak_planks', 64, 32), offer('minecraft:cobblestone', 64, 16),
    offer('minecraft:ladder', 16, 8), offer('minecraft:hopper', 1, 40), offer('minecraft:lantern', 8, 24),
    offer('minecraft:white_bed', 1, 20), offer('minecraft:iron_pickaxe', 1, 40), offer('minecraft:coal_block', 8, 150),
    offer('minecraft:ender_pearl', 4, 80, 2), offer('minecraft:golden_apple', 1, 200, 2),
    offer('minecraft:diamond_pickaxe', 1, 500, 3), offer('minecraft:experience_bottle', 16, 400, 3),
    offer('minecraft:totem_of_undying', 1, 5000, 4), offer('minecraft:netherite_ingot', 1, 8000, 4), offer('minecraft:elytra', 1, 25000, 4),
])

# =====================================================================
# 13. LANG
# =====================================================================
LANG['itemGroup.tacztycoon'] = 'TaCZ Tycoon'
LANG['item.tacztycoon.arms_dealer_contract'] = 'Arms Dealer Contract'
LANG['item.tacztycoon.arms_dealer_contract.desc'] = 'Use on a block to hire an Arms Dealer. He buys your guns, ammo and parts.'
LANG['item.tacztycoon.shopkeeper_contract'] = 'Shopkeeper Contract'
LANG['item.tacztycoon.shopkeeper_contract.desc'] = 'Use on a block to hire a Shopkeeper. Spend your earnings on machines, materials and gear.'
LANG['item.tacztycoon.arms_dealer_spawn_egg'] = 'Arms Dealer Spawn Egg'
LANG['item.tacztycoon.shopkeeper_spawn_egg'] = 'Shopkeeper Spawn Egg'
LANG['item.tacztycoon.blueprint'] = 'Blank Blueprint'
LANG['item.tacztycoon.blueprint.named'] = 'Blueprint: %s'
LANG['item.tacztycoon.blueprint.desc'] = 'Place in an Arms Fabricator with the parts. Never used up.'
for tn in ['scrap', 'standard', 'military', 'elite', 'legendary']:
    LANG[f'tooltip.tacztycoon.blueprint_tier.{tn}'] = f'{TIER_LABEL[tn]} blueprint'
LANG['block.tacztycoon.shipping_crate'] = 'Shipping Crate'
LANG['block.tacztycoon.shipping_crate.desc'] = 'Feed it with hoppers, funnels or belts. Everything sellable is shipped to the Arms Dealer and paid to the owner.'
for mid, (name, desc) in MACHINE_INFO.items():
    LANG[f'block.tacztycoon.{mid}'] = name
    LANG[f'block.tacztycoon.{mid}.desc'] = desc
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
RANKS = ['Street Hustler', 'Back-Alley Gunsmith', 'Arms Manufacturer', 'Defense Contractor', 'Arms Tycoon']
RANK_THRESHOLDS = [0, 5000, 40000, 200000, 1000000]   # keep in sync with Ranks.java
for i, r in enumerate(RANKS):
    LANG[f'tacztycoon.rank.{i}'] = r
for cat, label in [('all', 'All'), ('business', 'Business'), ('machines', 'Machines'), ('blueprints', 'Blueprints'),
                   ('materials', 'Materials'), ('create', 'Create'), ('mekanism', 'Mekanism'), ('gear', 'Gear'), ('supplies', 'Supplies')]:
    LANG[f'shop.tacztycoon.category.{cat}'] = label
LANG.update({
    'gui.tacztycoon.sell_all': 'Sell All', 'gui.tacztycoon.offer': 'Offer: %s', 'gui.tacztycoon.balance': 'Balance: %s',
    'gui.tacztycoon.rank': 'Rank: %s', 'gui.tacztycoon.next_rank': 'Next rank at %s earned', 'gui.tacztycoon.max_rank': 'Top rank reached',
    'gui.tacztycoon.shop_hint': 'Click: buy 1  |  Shift-click: buy 10', 'gui.tacztycoon.price': 'Price: %s',
    'gui.tacztycoon.requires_rank': 'Requires rank: %s', 'gui.tacztycoon.locked': 'Locked',
    'gui.tacztycoon.sell_hint': 'Drop guns, ammo and parts here', 'gui.tacztycoon.bonus': 'Rank bonus: +%s%%',
    'gui.tacztycoon.machine.idle': 'Idle', 'gui.tacztycoon.machine.working': 'Working',
    'gui.tacztycoon.machine.working_fe': 'Working (%s FE/t)', 'gui.tacztycoon.machine.select': 'Pick a recipe on the right',
    'gui.tacztycoon.machine.no_power': 'Needs power (FE)', 'gui.tacztycoon.machine.blocked': 'Output full',
    'gui.tacztycoon.machine.pick': 'Output', 'gui.tacztycoon.machine.click_select': 'Click to make this',
    'gui.tacztycoon.machine.upgrade_slot': 'Overclock or Efficiency Chip',
    'gui.tacztycoon.generator.burning': 'Generating %s FE/t', 'gui.tacztycoon.generator.idle': 'Add fuel',
    'jei.tacztycoon.not_consumed': 'Not consumed',
    'message.tacztycoon.welcome': 'Welcome to the arms business! Starting funds: %s. Craft an Arms Dealer Contract to start selling.',
    'message.tacztycoon.sold': 'Sold %s item(s) for %s', 'message.tacztycoon.nothing_to_sell': 'Nothing here the dealer wants.',
    'message.tacztycoon.bought': 'Bought %sx %s for %s', 'message.tacztycoon.not_enough_money': 'Not enough money. You need %s.',
    'message.tacztycoon.rank_locked': 'You need the rank %s to buy that.', 'message.tacztycoon.rank_up': 'Rank up! You are now a %s.',
    'message.tacztycoon.table_locked': 'Tycoon mode: guns and ammo are manufactured in your factory, not at the Gun Smith Table.',
    'message.tacztycoon.no_room': 'Not enough room here.', 'message.tacztycoon.not_owner': 'Only %s can pack up this NPC.',
    'message.tacztycoon.packed_up': '%s packed up their things.',
    'message.tacztycoon.crate_status': 'Shipping Crate | Owner: %s | Paid out: %s | Payout rate: %s%%',
    'message.tacztycoon.crate_not_owner': 'This crate belongs to %s.', 'message.tacztycoon.crate_shipped': 'Shipped for %s',
    'command.tacztycoon.balance': '%s has %s (lifetime earnings %s, rank: %s)', 'command.tacztycoon.paid': 'Sent %s to %s',
    'command.tacztycoon.received': 'You received %s from %s', 'command.tacztycoon.pay_self': 'You cannot pay yourself.',
    'command.tacztycoon.top_header': 'Top earners:', 'command.tacztycoon.top_line': '#%s %s - %s',
    'command.tacztycoon.admin_done': 'Updated %s: balance %s, lifetime %s',
})


# =====================================================================
# 14. WRITE EVERYTHING
# =====================================================================
def clean(path):
    if os.path.isdir(path):
        shutil.rmtree(path)


def main():
    for sub in ['recipes', 'tycoon_prices', 'tycoon_shop', 'loot_tables', 'index', 'data', 'tacz_tags']:
        clean(os.path.join(DATA, sub))
    for sub in ['models', 'textures/item', 'textures/block', 'textures/entity', 'textures/gun', 'display', 'blockstates']:
        clean(os.path.join(ASSETS, sub))

    tex_dir = os.path.join(ASSETS, 'textures/item')
    os.makedirs(tex_dir, exist_ok=True)

    def item_model(iid, parent='minecraft:item/generated'):
        write_json(os.path.join(ASSETS, f'models/item/{iid}.json'), {'parent': parent, 'textures': {'layer0': f'{MODID}:item/{iid}'}})

    for iid, d in ITEMS.items():
        d['tex']().save(os.path.join(tex_dir, f'{iid}.png'))
        item_model(iid)
    TX.contract('r').render(MP['paper']).save(os.path.join(tex_dir, 'arms_dealer_contract.png'))
    TX.contract('g').render(MP['paper']).save(os.path.join(tex_dir, 'shopkeeper_contract.png'))
    TX.blueprint().render(TX.BLUEPRINT_PALETTE).save(os.path.join(tex_dir, 'blueprint.png'))
    for iid in ['arms_dealer_contract', 'shopkeeper_contract', 'blueprint']:
        item_model(iid)
    for egg in ['arms_dealer_spawn_egg', 'shopkeeper_spawn_egg']:
        write_json(os.path.join(ASSETS, f'models/item/{egg}.json'), {'parent': 'minecraft:item/template_spawn_egg'})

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

    def self_drop(name):
        write_json(os.path.join(DATA, f'loot_tables/blocks/{name}.json'), {
            'type': 'minecraft:block',
            'pools': [{'rolls': 1, 'bonus_rolls': 0, 'entries': [{'type': 'minecraft:item', 'name': f'{MODID}:{name}'}],
                       'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})

    self_drop('shipping_crate')
    TX.machine_casing().render(MACH).save(os.path.join(bdir, 'machine_side.png'))
    TX.machine_casing(True).render(MACH).save(os.path.join(bdir, 'machine_top.png'))
    for mid in MACHINES:
        for on in (False, True):
            suffix = '_on' if on else ''
            TX.machine_front(mid, on).render(MACH).save(os.path.join(bdir, f'{mid}_front{suffix}.png'))
            write_json(os.path.join(ASSETS, f'models/block/{mid}{suffix}.json'), {
                'parent': 'minecraft:block/orientable',
                'textures': {'top': f'{MODID}:block/machine_top', 'front': f'{MODID}:block/{mid}_front{suffix}',
                             'side': f'{MODID}:block/machine_side'}})
        variants = OrderedDict()
        for facing, y in [('north', 0), ('east', 90), ('south', 180), ('west', 270)]:
            for lit in ('false', 'true'):
                v = OrderedDict([('model', f'{MODID}:block/{mid}' + ('_on' if lit == 'true' else ''))])
                if y:
                    v['y'] = y
                variants[f'facing={facing},lit={lit}'] = v
        write_json(os.path.join(ASSETS, f'blockstates/{mid}.json'), {'variants': variants})
        write_json(os.path.join(ASSETS, f'models/item/{mid}.json'), {'parent': f'{MODID}:block/{mid}'})
        self_drop(mid)
    write_json(os.path.join(RES, 'data/minecraft/tags/blocks/mineable/axe.json'), {'replace': False, 'values': [f'{MODID}:shipping_crate']})
    write_json(os.path.join(RES, 'data/minecraft/tags/blocks/mineable/pickaxe.json'),
               {'replace': False, 'values': [f'{MODID}:{mid}' for mid in MACHINES]})

    edir = os.path.join(ASSETS, 'textures/entity')
    os.makedirs(edir, exist_ok=True)
    TX.arms_dealer_skin().save(os.path.join(edir, 'arms_dealer.png'))
    TX.shopkeeper_skin().save(os.path.join(edir, 'shopkeeper.png'))

    # legendary guns: TaCZ data/display + recoloured textures
    for rel, obj in LEGEND_FILES.items():
        write_json(os.path.join(RES, rel), obj)
    for rel, (src, theme) in LEGEND_TEXTURES.items():
        out = os.path.join(RES, rel)
        os.makedirs(os.path.dirname(out), exist_ok=True)
        TX.gradient_map(Image.open(os.path.join(BASE, src)), theme).save(out)

    write_json(os.path.join(ASSETS, 'lang/en_us.json'), LANG)
    for path, obj in RECIPES.items():
        write_json(os.path.join(DATA, 'recipes', path + '.json'), obj)
    write_json(os.path.join(DATA, 'tycoon_prices/default.json'), {'entries': price_entries})
    for fname, (cat, offers) in SHOP.items():
        write_json(os.path.join(DATA, f'tycoon_shop/{fname}.json'), {'category': cat, 'offers': offers})

    lines = ['package com.tacztycoon.registry;', '', '// AUTO-GENERATED by tools/datagen.py. Edit the generator, not this file.', '',
             'import com.tacztycoon.item.TycoonItem;', 'import net.minecraft.world.item.Item;', 'import net.minecraft.world.item.Rarity;',
             'import net.minecraftforge.registries.DeferredRegister;', '', 'public final class GeneratedItems {',
             '    /** Gun id and tier for every blueprint shown in the creative tab. */',
             '    public static final String[][] BLUEPRINTS = {']
    for g, n, _t, _v in BLUEPRINTS:
        lines.append(f'            {{"{g}", "{n}"}},')
    lines += ['    };', '', '    private GeneratedItems() {', '    }', '', '    public static void register(DeferredRegister<Item> items) {']
    for iid, d in ITEMS.items():
        props = f'new Item.Properties().rarity(Rarity.{d["rarity"]})'
        if d['stack'] != 64:
            props += f'.stacksTo({d["stack"]})'
        lines.append(f'        items.register("{iid}", () -> new TycoonItem({props}, {d["tier"]}, {str(bool(d["desc"])).lower()}));')
    lines += ['    }', '}', '']
    with open(JAVA_GEN, 'w') as f:
        f.write('\n'.join(lines))

    write_guide()
    n_machine = sum(1 for p in RECIPES if p.startswith('machines/'))
    print(f'items={len(ITEMS)} recipes={len(RECIPES)} (machine {n_machine}) guns={len(GUNS)}+{len(LEGENDARY)} legendary '
          f'prices={len(price_entries)} shop={sum(len(o) for _, o in SHOP.values())} lang={len(LANG)}')


def money(v):
    if v is None:
        return '-'
    return f'${v:,.2f}' if v < 100 else f'${v:,.0f}'


def write_guide():
    out = ['# TaCZ Tycoon: Production & Price Guide\n',
           '_Generated by `tools/datagen.py`. Prices are base prices; each rank adds +5% (configurable)._\n',
           '## Ranks\n', '| Rank | Lifetime earnings | Unlocks in the shop |', '|---|---|---|']
    unlocks = ['Basic materials, Create starter machines, NPC contracts, Scrap blueprints',
               'Machines, brass, Mekanism basics, mixers/saws/deployers/crafters, Shipping Crate, Standard blueprints, basic attachments',
               'Arms Fabricator, upgrade chips, precision mechanisms, diamonds, Mekanism PRC/combiner, Military blueprints, scopes',
               'Elite blueprints, enriched diamond, elite circuits, Mekanism upgrades, long-range optics',
               'Legendary blueprints & cores, atomic alloy, 8x scope, HE rounds, totems, netherite, elytra']
    for i, (r, th) in enumerate(zip(RANKS, RANK_THRESHOLDS)):
        out.append(f'| {i}. {r} | ${th:,} | {unlocks[i]} |')

    out += ['\n## Production routes, from slowest to most efficient\n',
            '1. **Gun Smith Table** (TaCZ default, locked by default in Tycoon mode): the most expensive way. See the comparison tables below.',
            '2. **Crafting table / stonecutter**: Scrap parts, hand-loaded ammo.',
            '3. **Create**: presses, mixers, saws, deployers (sequenced assembly) and mechanical crafters.',
            '4. **Mekanism**: Metallurgic Infuser, Crusher, Enrichment Chamber, Precision Sawmill, Combiner and PRC give cheaper materials and extra routes.',
            '5. **Tycoon machines** (Arms Foundry, Rifling Lathe, Cartridge Loader, Arms Fabricator): the cheapest per unit. They run on Forge Energy (Combustion Generator, Mekanism, or any FE mod) and take Overclock / Efficiency Chips.\n',
            '## Tycoon machines\n',
            '| Machine | What it does |', '|---|---|']
    for mid, (name, desc) in MACHINE_INFO.items():
        out.append(f'| **{name}** | {desc} |')
    out += ['\nUpgrades: each **Overclock Chip** adds +50% speed (+40% power); each **Efficiency Chip** cuts power by 15%. Up to 4 per slot, 2 slots.',
            'Automation: insert from any side (one item type per slot), pull results from the output slot (hoppers, Create funnels, Mekanism pipes). Machines accept FE from any side.',
            'When several recipes fit the inputs (for example a Rifling Lathe with copper ingots), pick the output in the panel on the right. The machine remembers it.\n',
            '### Highlights: why the machines are worth it\n', '| Product | Machine input | Yield / note |', '|---|---|---|']
    for mtype in ['arms_foundry', 'rifling_lathe']:
        for prod, inp, note in GUIDE_MACHINE.get(mtype, []):
            out.append(f'| {prod} ({MACHINE_INFO[mtype][0]}) | {inp} | {note} |')
    out += ['| Guns (Arms Fabricator) | Blueprint + receiver + barrel(s) + trigger group (+ stock) | No extra materials; long guns need fewer barrels |',
            '| Ammo (Cartridge Loader) | Casings + bullet heads + gunpowder / smokeless / nitro | 1.3x / 1.6x / 2x the Create line yield |',
            '| Blueprints (Arms Fabricator) | Any gun + 8 paper + blue dye | Reverse-engineers the gun; the gun is returned |\n']

    out += ['## Materials and Mekanism routes\n', '| Material | Create | Mekanism | Arms Foundry |', '|---|---|---|---|',
            '| Gun Steel Ingot | Heated mix: 2 iron + coal -> 1 | Infuser: steel ingot + 10 carbon -> 2; iron dust + 10 carbon -> 1 gun steel dust | Iron + coal -> 1 |',
            '| Gun Steel Dust | Crushing wheels: gun steel -> dust | Crusher: gun steel -> dust | Dust -> ingot (or smelt/blast) |',
            '| Tactical Polymer | Heated mix 4 kelp + slime + coal -> 2; compact 6 kelp + slime -> 2 | Press HDPE sheet -> 3 | 2 kelp + slime -> 3; HDPE -> 4 |',
            '| Tactical Alloy | Superheated mix: gun steel + diamond + 2 obsidian -> 2 | Infuser: gun steel + 10 diamond -> 1 | 2 gun steel + diamond -> 3; + enriched diamond -> 2 |',
            '| Smokeless Powder | Mix 2 gunpowder + coal -> 3 | Infuser: gunpowder + 10 carbon -> 2 | Gunpowder -> 2 |',
            '| Nitro Propellant | - | PRC: gunpowder + 100 mB water + 50 mB sulfuric acid -> 3 | - |',
            '| Optic Lens | Press glass pane -> 1; crafting 4 glass + quartz -> 2 | Enrich glass -> 2 | Glass + quartz -> 3 |',
            '| Standard Barrel | Sequenced assembly | Precision Sawmill: gun steel -> barrel (+25% spring) | Rifling Lathe: gun steel -> barrel |',
            '| Standard Receiver | Mechanical crafting | Combiner: 3 gun steel sheets + infused alloy | Fabricator: 3 sheets + cogwheel |',
            '| Military Stock | Mechanical crafting | Combiner: 4 polymer + gun steel sheet | Fabricator: 3 polymer + sheet |\n']

    out += ['## Gun parts\n', '| Part | Machine | Inputs | Material cost | Sells for |', '|---|---|---|---|---|']
    for name, mach, inputs, cost in GUIDE_PARTS:
        out.append(f'| {name} | {mach} | {inputs} | {money(cost)} | {money(cost * SELL_MARKUP["part"])} |')
    out.append('\n\\* With Mekanism installed. Without it, a Precision Mechanism / Electron Tube is used instead.\n')

    out += ['## Guns\n',
            'Scrap guns fit in a crafting table; every other tier is built with Create Mechanical Crafters, or in the Arms Fabricator with a blueprint (cheaper). "Needs TaCZ" means the gun only exists in that TaCZ version or newer. Older versions simply skip it.\n',
            '"Factory" is the Arms Fabricator with parts and materials from the other Tycoon machines. "Saving" compares it with the Gun Smith Table.\n',
            '| Gun | Tier | Type | Ammo | Create (mech. crafting) | Factory | Gun Smith Table | Saving | Sells for | Needs TaCZ |',
            '|---|---|---|---|---|---|---|---|---|---|']
    for g in GUIDE_GUNS:
        saving = f"{1 - g['fab_cost'] / g['table']:.0%}" if g['table'] else '-'
        out.append(f"| {g['label']} (`tacz:{g['gid']}`) | {TIER_LABEL[g['tier']]} | {g['role']} | {g['ammo']} | {money(g['cost'])} | "
                   f"{money(g['fab_cost'])} | {money(g['table'])} | {saving} | ${g['price']:,} | {g['min'] or '1.1.4'} |")

    out += ['\n## Legendary guns\n',
            'Original weapons built on top of an existing TaCZ gun, with recoloured skins and boosted stats. Each one needs TaCZ 1.2.0+, a **Legendary Core**, the matching **Legendary Blueprint** and the base gun, assembled in an **Arms Fabricator**.\n',
            '- **Legendary Core**: Arms Fabricator: 4 Tactical Alloy Ingots + Diamond Block + Netherite Ingot (or 4 Mekanism Atomic Alloy) + 2 Precision Mechanisms.',
            '- **Legendary Blueprint**: Shopkeeper (rank 4, $40,000), or Arms Fabricator: Legendary Core + 8 paper + the gun\'s signature item.\n',
            '| Legendary | Built from | Ammo | Signature item | Perks | Sells for |', '|---|---|---|---|---|---|']
    for Lg in GUIDE_LEGEND:
        out.append(f"| **{Lg['name']}** (`{Lg['id']}`) | {Lg['base']} | {Lg['ammo']} | {Lg['extra']} | {Lg['stats']} | ${Lg['price']:,} |")
    out += ['', *[f"- *{Lg['name']}*: {Lg['lore']}" for Lg in GUIDE_LEGEND]]

    out += ['\n## Ammunition\n',
            'Rounds per batch (one casing batch + one bullet-head batch + one powder) by route. "Table" is the TaCZ Gun Smith Table cost per round, for comparison.\n',
            '| Ammo | Tier | By hand | Create line | Loader (gunpowder / smokeless / nitro) | Table cost/round | Hand cost/round | Best cost/round | Sells for | Needs TaCZ |',
            '|---|---|---|---|---|---|---|---|---|---|']
    for a in GUIDE_AMMO:
        loads = ' / '.join(str(x) for x in a['loads'])
        out.append(f"| {a['label']} (`tacz:{a['aid']}`) | {TIER_LABEL[a['tier']]} | {a['hand'] or '-'} | {a['create']} | {loads} | "
                   f"{money(a['table'])} | {money(a['hand_cost'])} | {money(a['best_cost'])} | {money(a['price'])} | {a['min'] or '1.1.4'} |")

    out += ['\n## Attachments (Arms Fabricator)\n', '| Attachment | Inputs | Cost | Sells for | Shop price |', '|---|---|---|---|---|']
    for aid, ins, cost, price, shop in GUIDE_ATTACH:
        out.append(f'| `tacz:{aid}` | {ins} | {money(cost)} | {money(price)} | ${shop:,} |')
    with open(os.path.join(ROOT, 'GUIDE.md'), 'w') as f:
        f.write('\n'.join(out) + '\n')


if __name__ == '__main__':
    main()
