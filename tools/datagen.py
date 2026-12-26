#!/usr/bin/env python3
"""Generates every data/asset file for TaCZ Tycoon from one definition.

Run from the repository root:  python3 tools/datagen.py

Needs: Pillow and json5. For legendary / Tycoon Arms gun textures and data it reads tools/data/tacz_base/
(files taken from the GPL-3.0 TaCZ 1.1.4 default gun pack, whose assets exist in every TaCZ release from 1.1.4
to 1.2.x), tools/data/tacz_portability.json and tools/data/tacz_120_reference.json.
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
import models3d as M3
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), 'gunforge'))
import ads_preview as GFA  # noqa: E402
import check_sights as GFC  # noqa: E402
import builds as GFB  # noqa: E402
import gun_sounds as GUN_SOUNDS  # noqa: E402
import forge as GFF  # noqa: E402
import structures as ST  # noqa: E402
import wasteland as WL  # noqa: E402

MODID = 'tacztycoon'
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
TOOLS = os.path.join(ROOT, 'tools')
RES = os.path.join(ROOT, 'src/main/resources')
ASSETS = os.path.join(RES, 'assets', MODID)
DATA = os.path.join(RES, 'data', MODID)
JAVA_GEN = os.path.join(ROOT, 'src/main/java/com/tacztycoon/registry/GeneratedItems.java')
REF = json.load(open(os.path.join(TOOLS, 'data/tacz_120_reference.json')))
BASE = os.path.join(TOOLS, 'data/tacz_base')
PORT = json.load(open(os.path.join(TOOLS, 'data/tacz_portability.json')))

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
        if '/geo_models/' in path.replace(os.sep, '/'):
            json.dump(obj, f, separators=(',', ':'), ensure_ascii=False)  # big generated models: compact
        else:
            json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write('\n')


def vcond(version):
    # No load-time version gating: the mod prunes recipes for content the installed TaCZ lacks at runtime
    # (RecipePruner), which also covers gun packs and future TaCZ versions.
    return []


# =====================================================================
# 1. ITEMS
# =====================================================================
ITEMS = OrderedDict()
LANG = OrderedDict()


def item(iid, name, tier=0, rarity='COMMON', desc=None, tex=None, stack=64, java=None):
    ITEMS[iid] = dict(name=name, tier=tier, rarity=rarity, desc=desc, tex=tex, stack=stack, java=java)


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
               'red': '#c22a2a', 'black': '#141414', 'purple': '#7b3fc4', 'white': '#f4f4f4', 'teal': '#1fa39a',
               'lime': '#8fd14f'}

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
    ('762x25', dict(family='pistol',  bullet='bullet_762x25', shape='small',  band='orange', hand=6, label='7.62x25mm Tokarev', tier=1, min='1.2.0')),
    ('68x51fury', dict(family='rifle', bullet='bullet_68x51fury', shape='full', band='lime', hand=3, label='6.8x51mm Fury', tier=4, min='1.2.0')),
])
FAMILY_CASING = {'pistol': 'pistol_casings', 'rifle': 'rifle_casings', 'heavy': 'heavy_casings', 'shotgun': 'shotgun_hulls'}
STACK = {a: 60 for a in CALIBERS}
STACK.update({'12g': 36, '308': 48, '30_06': 36, '338': 30, '357mag': 48, '45_70': 48, '500mag': 42, '50ae': 48,
              '50bmg': 30, '792x57': 36, '300blk': 50, '22wmr': 64, 'rpg_rocket': 6, '40mm': 6})
STACK.update({a: v['stack'] for a, v in REF['ammo'].items() if v.get('stack')})
assert set(CALIBERS) | {'rpg_rocket', '40mm'} >= set(REF['ammo']), set(REF['ammo']) - set(CALIBERS)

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
    conds = [{'type': 'forge:mod_loaded', 'modid': ns} for ns in sorted(nss)
             if ns in ('create', 'mekanism', 'tacz', 'immersiveengineering', 'tconstruct', 'dusklegion')]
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


def machine(path, mtype, inputs, res, time=100, ept=None, extra_conditions=None, guide=None, roles=None):
    """inputs: list of (ingredient, count[, consume])."""
    norm = [(i[0], i[1], i[2] if len(i) > 2 else True) for i in inputs]
    sig = (mtype, frozenset(json.dumps(i[0], sort_keys=True) for i in norm),
           json.dumps(extra_conditions or [], sort_keys=True))
    # Machines let the player pick an output when several recipes fit. That is fine on the Rifling Lathe and
    # between attachments (pick which scope to build); anywhere else a clash is a data bug.
    if sig in MACHINE_SIGS:
        other = MACHINE_SIGS[sig]
        pickable = mtype == 'rifling_lathe' or (path.startswith('attachments/') and other.startswith('attachments/'))
        if not pickable:
            raise SystemExit(f'machine input clash: {path} vs {other}')
    else:
        MACHINE_SIGS[sig] = path
    max_inputs = {'arms_foundry': 3, 'rifling_lathe': 2, 'cartridge_loader': 3, 'arms_fabricator': 9, 'vehicle_bay': 9,
                  'arms_recycler': 1, 'ordnance_press': 3}[mtype]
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
    if roles:
        obj['roles'] = roles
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
# without Mekanism: Create heated mixing with blaze powder and water
create_proc('materials/nitro_propellant_mixing', 'mixing',
            [T('forge:gunpowder'), T('forge:gunpowder'), T('forge:gunpowder'), I('minecraft:blaze_powder'),
             OrderedDict([('fluid', 'minecraft:water'), ('amount', 250)])],
            [result(m('nitro_propellant'), 6)], heat='heated')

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
machine('nitro_propellant', F, [(T('forge:gunpowder'), 2), (I('minecraft:blaze_powder'), 1)], result(m('nitro_propellant'), 5), 80,
        guide=('Nitro Propellant', '2 Gunpowder + Blaze Powder', '5 (no Mekanism needed)'))
machine('gun_steel_from_steel', F, [(T('forge:ingots/steel'), 1), (T('minecraft:coals'), 1)], result(m('gun_steel_ingot'), 2), 100,
        guide=('Gun Steel Ingot', 'Steel Ingot (Mekanism / IE) + Coal', '2'))
machine('gun_steel_coke', F, [(T('forge:ingots/iron'), 2), (T('forge:coal_coke'), 1)], result(m('gun_steel_ingot'), 3), 140,
        extra_conditions=[tag_present('forge:coal_coke')], guide=('Gun Steel Ingot', '2 Iron + Coal Coke (IE)', '3'))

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
    price = max(round((t_round or hand_cost) * 1.1, 2), round(hand_cost * 1.05, 2))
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
    AMMO_PRICE[aid] = round(max(cost_each * 1.15, (t_round or 0) * 1.1), 2)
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
# 7.32: scrap parts cost about twice the iron they did, and the receiver and trigger need a spring: the first gun is earned
_IRON, _PLATE, _NUG = T('forge:ingots/iron'), T('forge:plates/iron'), T('forge:nuggets/iron')
shaped('parts/scrap_barrel', ['SSS', 'III'], {'S': _PLATE, 'I': _IRON}, result(m('scrap_barrel')))
part_row('scrap_barrel', 'Crafting Table', '3 Iron Sheets, 3 Iron Ingots', 3 * c('forge:plates/iron') + 3 * c('forge:ingots/iron'))
shaped('parts/scrap_receiver', ['SSS', 'IZI'], {'S': _PLATE, 'I': _IRON, 'Z': I(m('recoil_spring'))}, result(m('scrap_receiver')))
part_row('scrap_receiver', 'Crafting Table', '3 Iron Sheets, 2 Iron Ingots, Recoil Spring',
         3 * c('forge:plates/iron') + 2 * c('forge:ingots/iron') + c(m('recoil_spring')))
shaped('parts/scrap_trigger_group', ['SZ', 'NS'], {'S': _PLATE, 'N': _NUG, 'Z': I(m('recoil_spring'))}, result(m('scrap_trigger_group')))
part_row('scrap_trigger_group', 'Crafting Table', '2 Iron Sheets, Recoil Spring, Iron Nugget',
         2 * c('forge:plates/iron') + c(m('recoil_spring')) + c('forge:nuggets/iron'))
shaped('parts/scrap_stock', ['PPP', 'SL '], {'P': T('minecraft:planks'), 'S': T('forge:rods/wooden'), 'L': T('minecraft:logs')},
       result(m('scrap_stock')))
part_row('scrap_stock', 'Crafting Table', '3 Planks, Stick, Log', 3 * c('minecraft:planks') + c('forge:rods/wooden') + c('minecraft:logs'))
machine('scrap_barrel', FAB, [(_PLATE, 2), (_IRON, 2)], result(m('scrap_barrel')), 60)
machine('scrap_receiver', FAB, [(_PLATE, 2), (_IRON, 2), (I(m('recoil_spring')), 1)], result(m('scrap_receiver')), 60)
machine('scrap_trigger_group', FAB, [(_PLATE, 1), (I(m('recoil_spring')), 1), (_NUG, 1)], result(m('scrap_trigger_group')), 60)
machine('scrap_stock', FAB, [(T('minecraft:planks'), 2), (T('forge:rods/wooden'), 1), (T('minecraft:logs'), 1)], result(m('scrap_stock'), 2), 40)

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
    m('scrap_barrel'): 2 * c('forge:plates/iron') + 2 * c('forge:ingots/iron'),
    m('scrap_receiver'): 2 * c('forge:plates/iron') + 2 * c('forge:ingots/iron') + BEST[m('recoil_spring')],
    m('scrap_trigger_group'): c('forge:plates/iron') + BEST[m('recoil_spring')] + c('forge:nuggets/iron'),
    m('scrap_stock'): (2 * c('minecraft:planks') + c('forge:rods/wooden') + c('minecraft:logs')) / 2,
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
    'Z': (m('recoil_spring'), I(m('recoil_spring'))),
}
# 7.32: a gun is more than a receiver, a barrel and a trigger. Every gun also takes recoil springs and frame sheets of its
# tier's metal: two of each for a handgun, three of each for a gun with a stock (a crafting table has room for fewer).
FRAME_LETTER = {'scrap': 'N', 'standard': 'S', 'military': 'P', 'elite': 'A'}


def harden(pattern, tier):
    """The pattern with its springs and frame sheets worked in, and how many of each went in."""
    letters = ''.join(pattern)
    n = 3 if 'K' in letters else 2
    fl = FRAME_LETTER[tier]
    need = []
    for _ in range(n):
        need += ['Z', fl]
    w = max(3, max(len(r) for r in pattern))
    rows = [list(r.ljust(w)) for r in pattern]
    blanks = lambda: [(y, x) for y in range(len(rows)) for x in range(w) if rows[y][x] == ' ']
    while len(blanks()) < len(need) and not (tier == 'scrap' and len(rows) >= 3):
        rows.append([' '] * w)
    free = blanks()
    need = need[:len(free)]
    for (y, x), ch in zip(reversed(free), reversed(need)):
        rows[y][x] = ch
    return [''.join(r) for r in rows], need.count('Z'), need.count(fl)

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
# sell price = material cost x mult + flat (v5 rebalance: was 2.2/20, 2.0/75, 1.9/200, 1.8/500)
GUN_MARKUP = {'scrap': (1.6, 10), 'standard': (1.55, 35), 'military': (1.5, 100), 'elite': (1.45, 250)}
BLUEPRINT_PRICE = {'scrap': (250, 0), 'standard': (1000, 1), 'military': (4000, 2), 'elite': (12000, 3)}
GUN_PRICE, GUN_COST, GUIDE_GUNS, BLUEPRINTS = {}, {}, [], []
assert len({g[0] for g in GUNS}) == len(GUNS) == len(REF['guns']), (len(GUNS), len(REF['guns']))


def gun_nbt(gid, mode, ns='tacz'):
    return '{GunId:"%s:%s",GunFireMode:"%s",GunCurrentAmmoCount:0,HasBulletInBarrel:0b}' % (ns, gid, mode)


def blueprint_nbt(gun_id, tier=0):
    # one blueprint per gun; only legendary blueprints carry a tier
    return '{Gun:"%s",Tier:%d}' % (gun_id, tier) if tier >= 5 else '{Gun:"%s"}' % gun_id


PART_SLOT_TAG = {s_: f'{MODID}:gun_parts/{s_}' for s_ in ('receiver', 'barrel', 'trigger', 'stock')}


def assembly(path, gun_id, has_stock, nb, extra, out, time=200, ept=60, tier=None, springs=0, frame=0):
    """Arms Fabricator gun assembly: blueprint + any receiver / barrel(s) / trigger (/ stock) + springs and frame sheets
    (+ extra items). The finished gun records the parts used (quality, value, traits)."""
    extra = ([(EXTRA['Z'][1], springs)] if springs else []) + ([(EXTRA[FRAME_LETTER[tier]][1], frame)] if frame else []) + list(extra)
    ins = [(NBT(m('blueprint'), {'Gun': gun_id}), 1, False), (T(PART_SLOT_TAG['receiver']), 1),
           (T(PART_SLOT_TAG['barrel']), nb), (T(PART_SLOT_TAG['trigger']), 1)]
    roles = ['', 'receiver', 'barrel', 'trigger']
    if has_stock:
        ins.append((T(PART_SLOT_TAG['stock']), 1))
        roles.append('stock')
    for item_ing, n in extra:
        ins.append((item_ing, n))
        roles.append('')
    machine(path, FAB, ins, out, time, ept, roles=roles)


def parts_nbt(tier, nb, has_stock):
    p_ = 'receiver:"%s",barrel:"%s",barrels:%d,trigger:"%s"' % (m(f'{tier}_receiver'), m(f'{tier}_barrel'), nb, m(f'{tier}_trigger_group'))
    if has_stock:
        p_ += ',stock:"%s"' % m(f'{tier}_stock')
    return 'TycoonParts:{%s}' % p_


GUN_LAYOUT = {}  # gun id -> (barrels, has stock)
for gid, tier, pattern in GUNS:
    info = REF['guns'][gid]
    vc = vcond(GUN_MIN.get(gid))
    key = OrderedDict()
    cost = 0.0
    nb = 2 if ''.join(pattern).count('B') >= 3 else 1
    pattern, n_spring, n_frame = harden(pattern, tier)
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
    # crafting table / mechanical crafter: a fixed set of parts of the gun's usual tier
    crafted_nbt = nbt[:-1] + ',' + parts_nbt(tier, nb, 'K' in letters) + '}'
    shaped(f'guns/{tier}/{gid}', pattern, key, result('tacz:modern_kinetic_gun', 1, crafted_nbt), mechanical=tier != 'scrap',
           extra_conditions=vc or None)
    # Arms Fabricator: one blueprint, any parts - the parts decide the gun's quality and value
    fab_cost = BEST[m(f'{tier}_receiver')] + nb * BEST[m(f'{tier}_barrel')] + BEST[m(f'{tier}_trigger_group')]
    if 'K' in letters:
        fab_cost += BEST[m(f'{tier}_stock')]
    fab_cost += n_spring * BEST[m('recoil_spring')] + n_frame * BEST.get(EXTRA[FRAME_LETTER[tier]][0], c(EXTRA[FRAME_LETTER[tier]][0]))
    assembly(f'assembly/{gid}', f'tacz:{gid}', 'K' in letters, nb, [], result('tacz:modern_kinetic_gun', 1, nbt),
             tier=tier, springs=n_spring, frame=n_frame)
    GUN_LAYOUT[f'tacz:{gid}'] = (nb, 'K' in letters)
    # reverse engineer a gun into its blueprint (gun is not consumed)
    machine(f'blueprints/{gid}', FAB, [(NBT('tacz:modern_kinetic_gun', {'GunId': f'tacz:{gid}'}), 1, False),
                                       (I('minecraft:paper'), 8), (T('forge:dyes/blue'), 1)],
            result(m('blueprint'), 1, blueprint_nbt(f'tacz:{gid}')), 400, 40, extra_conditions=vc or None)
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
# 8. ATTACHMENTS (Arms Fabricator) - every attachment in TaCZ, so nothing needs the Gun Smith Table
# =====================================================================
LENS = I(m('optic_lens'))
SPRING = I(m('recoil_spring'))
RED, GLOW, GOLD, CU = T('forge:dusts/redstone'), T('forge:dusts/glowstone'), T('forge:ingots/gold'), T('forge:ingots/copper')
WOOL, LEATHER, SPY, FLINT = T('minecraft:wool'), T('forge:leather'), I('minecraft:spyglass'), I('minecraft:flint')
# hand-tuned recipes: id -> (inputs, shop price)
ATTACH_CURATED = OrderedDict([
    ('sight_rmr_dot', ([(LENS, 1), (GS, 1), (RED, 1)], 120)),
    ('sight_t1', ([(LENS, 1), (GS, 1), (GLOW, 1)], 150)),
    ('sight_exp3', ([(LENS, 2), (PS, 1), (RED, 2)], 400)),
    ('scope_retro_2x', ([(LENS, 2), (GS, 1), (CU, 2)], 350)),
    ('scope_acog_ta31', ([(LENS, 2), (GS, 2), (SPY, 1)], 500)),
    ('scope_elcan_4x', ([(LENS, 3), (PS, 2), (SPY, 1)], 1200)),
    ('scope_lpvo_1_6', ([(LENS, 3), (AS, 1), (SPY, 1)], 1500)),
    ('scope_standard_8x', ([(LENS, 4), (AS, 2), (SPY, 1), (T('forge:gems/diamond'), 1)], 3000)),
    ('muzzle_brake_pioneer', ([(GS, 2), (FLINT, 1)], 90)),
    ('muzzle_compensator_trident', ([(GS, 2), (PS, 1), (FLINT, 1)], 400)),
    ('muzzle_silencer_ursus', ([(GS, 3), (WOOL, 2)], 600)),
    ('muzzle_silencer_phantom_s1', ([(PS, 2), (WOOL, 2)], 600)),
    ('muzzle_silencer_vulture', ([(AS, 2), (WOOL, 3)], 1500)),
    ('grip_vertical_military', ([(PS, 2)], 100)),
    ('grip_vertical_ranger', ([(PS, 2), (I('minecraft:leather'), 1)], 350)),
    ('grip_magpul_afg_2', ([(PS, 1), (T('forge:string'), 2)], 200)),
    ('light_extended_mag_1', ([(GS, 2), (SPRING, 1), (T('forge:nuggets/iron'), 2)], 120)),
    ('light_extended_mag_2', ([(PS, 2), (SPRING, 1)], 450)),
    ('extended_mag_1', ([(GS, 3), (SPRING, 1), (T('forge:ingots/iron'), 1)], 140)),
    ('extended_mag_2', ([(PS, 2), (SPRING, 2), (GS, 1)], 500)),
    ('extended_mag_3', ([(AS, 2), (SPRING, 2)], 1500)),
    ('sniper_extended_mag_1', ([(GS, 2), (SPRING, 1), (CU, 1)], 400)),
    ('ammo_mod_fmj', ([(CU, 4), (GS, 1)], 400)),
    ('ammo_mod_hp', ([(T('forge:ingots/lead'), 4), (GS, 1)], 900)),
    ('ammo_mod_i', ([(I('minecraft:blaze_powder'), 2), (GS, 1)], 1200)),
])
# recipe templates by kind and tier (1-4, or magazine level 1-3)
ATTACH_TPL = {
    'sight': {1: [(LENS, 1), (GS, 1), (RED, 1)], 2: [(LENS, 1), (GS, 1), (PS, 1), (GLOW, 2)],
              3: [(LENS, 2), (PS, 2), (PM, 1), (GLOW, 2)]},
    'scope': {1: [(LENS, 2), (GS, 1), (CU, 2)], 2: [(LENS, 2), (GS, 1), (SPY, 1)],
              3: [(LENS, 3), (PS, 2), (SPY, 1), (GOLD, 1)], 4: [(LENS, 4), (AS, 1), (SPY, 1), (GOLD, 2)]},
    'brake': {1: [(GS, 2), (FLINT, 1)], 2: [(GS, 2), (PS, 1), (FLINT, 1)], 3: [(GS, 2), (GOLD, 2)], 4: [(AS, 1), (GOLD, 2)]},
    'silencer': {1: [(GS, 2), (WOOL, 2)], 2: [(GS, 2), (WOOL, 2), (PS, 1)], 3: [(GS, 3), (WOOL, 2), (LEATHER, 2)],
                 4: [(AS, 1), (WOOL, 3), (LEATHER, 2)]},
    'bayonet': {1: [(GS, 1), (T('forge:rods/wooden'), 1), (FLINT, 1)], 2: [(GS, 2), (T('forge:rods/wooden'), 1), (T('forge:ingots/iron'), 1)]},
    'grip': {1: [(PS, 1), (T('forge:string'), 1)], 2: [(PS, 2), (LEATHER, 1)], 3: [(PS, 2), (LEATHER, 1), (GS, 1)],
             4: [(PS, 2), (AS, 1), (LEATHER, 1)]},
    'laser': {1: [(RED, 2), (LENS, 1), (GS, 1)], 2: [(RED, 4), (LENS, 1), (PS, 1), (GS, 1)], 3: [(RED, 4), (LENS, 2), (GLOW, 2), (GOLD, 1)]},
    'stock': {1: [(GS, 1), (LEATHER, 2)], 2: [(PS, 2), (LEATHER, 2), (T('minecraft:planks'), 2)], 3: [(PS, 3), (GOLD, 1), (LEATHER, 2)],
              4: [(AS, 1), (LEATHER, 2), (GOLD, 1)]},
    'barrel_kit': {1: [(GOLD, 6), (GS, 1)]},
    'light_mag': {3: [(PS, 2), (SPRING, 2), (AS, 1)]},
    'mag': {},
    'shotgun_mag': {1: [(GS, 2), (SPRING, 1), (LEATHER, 1)], 2: [(PS, 2), (SPRING, 1), (GOLD, 1)], 3: [(AS, 1), (SPRING, 2), (GOLD, 2)]},
    'sniper_mag': {2: [(PS, 2), (SPRING, 2), (CU, 2)], 3: [(AS, 2), (SPRING, 3), (T('forge:gems/diamond'), 1)]},
    'ammo_mod_slug': {1: [(T('forge:ingots/iron'), 2), (GS, 1), (CU, 1)]},
    'ammo_mod_he': {1: [(I('minecraft:tnt'), 1), (GS, 1), (T('forge:gunpowder'), 2)]},
    'ammo_mod_overpressure_recoil': {1: [(T('forge:gunpowder'), 4), (I('minecraft:blaze_powder'), 1), (GS, 1)]},
}
ATTACH_NO_TABLE_TIER = {'grip_cqr': 2, 'laser_peq15': 3, 'scope_aug_default': 2, 'scope_pso_1': 2, 'stock_psg': 3, 'oem_barrel_cannon': 2}
ATTACH_COST = {'forge:dusts/glowstone': 3.0, 'minecraft:flint': 1.0, 'minecraft:wool': 2.0, 'minecraft:leather': 4.0,
               'forge:leather': 4.0, 'forge:string': 1.0, 'minecraft:blaze_powder': 8.0, 'forge:gems/amethyst': 4.0,
               'minecraft:shroomlight': 6.0, 'minecraft:observer': 15.0, 'minecraft:ender_eye': 25.0,
               'minecraft:crying_obsidian': 20.0, 'minecraft:end_crystal': 150.0, 'minecraft:fire_charge': 5.0,
               'minecraft:gunpowder': 4.0, 'minecraft:copper_block': 27.0, 'minecraft:spyglass': 30.0}


def acost(key):
    return COST.get(key, ATTACH_COST.get(key, 5.0))


def attach_kind(aid, typ):
    if aid.startswith('ammo_mod_'):
        return aid
    if aid == 'deagle_golden_long_barrel':
        return 'barrel_kit'
    if 'bayonet' in aid:
        return 'bayonet'
    if 'silencer' in aid:
        return 'silencer'
    if typ == 'muzzle':
        return 'brake'
    if typ == 'scope':
        return 'scope' if aid.startswith('scope_') else 'sight'
    if typ == 'extended_mag':
        for fam in ('light', 'shotgun', 'sniper'):
            if aid.startswith(fam + '_'):
                return fam + '_mag'
        return 'mag'
    return typ


def pick_template(kind, tier):
    tpl = ATTACH_TPL[kind]
    for t in range(tier, 0, -1):
        if t in tpl:
            return tpl[t]
    return tpl[min(tpl)]


ATTACH_PRICE = {}
GUIDE_ATTACH = []
for aid, info in REF['attachments'].items():
    t_cost = sum(acost(mt['item'].get('tag') or mt['item'].get('item')) * mt.get('count', 1) for mt in info['materials'] or [])
    kind = attach_kind(aid, info['type'])
    if kind.endswith('mag'):
        tier = int(aid.rsplit('_', 1)[1])
    elif not t_cost:
        tier = ATTACH_NO_TABLE_TIER.get(aid, 1)
    else:
        tier = 1 if t_cost < 60 else 2 if t_cost < 130 else 3 if t_cost < 250 else 4
    ins, shop = None, None
    if aid in ATTACH_CURATED:
        ins, shop = ATTACH_CURATED[aid]
        if t_cost and sum(acost(i.get('tag') or i.get('item')) * n for i, n in ins) > 0.9 * t_cost and kind in ATTACH_TPL \
                and ATTACH_TPL[kind]:
            ins = None   # the curated recipe would cost more than the table: use the template
    if ins is None:
        ins = pick_template(kind, tier)
    if shop is None:
        shop = max(100, int(round(t_cost * 2.0 / 10) * 10)) if t_cost else {1: 150, 2: 400, 3: 900, 4: 2000}[tier]
    cost = 0.0
    names = []
    for ing, n in ins:
        k = ing.get('tag') or ing.get('item')
        cost += n * acost(k)
        names.append(f'{n}x {k.split(":")[-1].split("/")[-1].replace("_", " ")}')
    res = result('tacz:attachment', 1, '{AttachmentId:"tacz:%s"}' % aid)
    if any(i[0] == T('forge:ingots/lead') for i in ins):
        machine(f'attachments/{aid}', FAB, ins, res, 160, 50, extra_conditions=[tag_present('forge:ingots/lead')])
        no_lead = [(CU, 2), (T('forge:nuggets/iron'), 4), (GS, 1)]
        machine(f'attachments/{aid}_no_lead', FAB, no_lead, res, 160, 50,
                extra_conditions=[{'type': 'forge:tag_empty', 'tag': 'forge:ingots/lead'}])
    else:
        machine(f'attachments/{aid}', FAB, ins, res, 160, 50)
    ATTACH_PRICE[aid] = round(min(shop * 0.6, max(cost * 1.6, cost + 20)), 2)
    GUIDE_ATTACH.append((aid, info['name'], ', '.join(names), cost, t_cost, ATTACH_PRICE[aid], tier))

# =====================================================================
# 9. CUSTOM GUNS: legendary and Tycoon Arms (built-in TaCZ gun data, recoloured from the GPL TaCZ 1.1.4 default
#    pack; the base files reference only models, animations and textures that exist in TaCZ 1.1.4 to 1.2.x)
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
    dict(id='eclipse', base='m107', name='Eclipse', theme=['#050406', '#18131c', '#3a2c12', '#e0b040', '#fff4c0'],
         extra=('minecraft:nether_star', 1), lore='A black-and-gold cannon. Its round passes through everything in its path and the light goes with it.',
         mods=dict(damage=1.9, pierce=10, speed=1.6, armor_ignore=0.9, headshot=3.0)),
    dict(id='maelstrom', base='rpk', name='Maelstrom', theme=['#04081a', '#10245a', '#1c56b0', '#58c8ff', '#f0fcff'],
         extra=('minecraft:conduit', 1), lore='A storm in a drum. A hundred rounds, a rising roar, and almost no kick at all.',
         mods=dict(damage=1.5, rpm=1.3, ammo_amount=100, recoil=0.45, inaccuracy=0.7, speed=1.3)),
]
# Tycoon Arms: original factory-line guns, one step above their base gun. sig = signature item and count.
TYCOON_ARMS = [
    dict(id='rustbucket', base='db_short', tier='scrap', name='Rustbucket', sig=('minecraft:iron_nugget', 4),
         pattern=['KRB', 'XTB'], theme=['#1a0c05', '#4a2410', '#8a4a1c', '#c47a3a', '#e8b07a'],
         lore='A sawn-off held together with wire and optimism. Hits harder than it looks.',
         mods=dict(damage=1.25, inaccuracy=1.15)),
    dict(id='hornet', base='uzi', tier='scrap', name='Hornet', sig=('minecraft:honeycomb', 2),
         pattern=['RRB', 'TX '], theme=['#0c0a02', '#2a2408', '#6a5a10', '#e0c020', '#fff4a0'],
         lore='Buzzing machine pistol with a longer magazine and a faster sting.',
         mods=dict(rpm=1.25, ammo_amount=40, damage=1.05)),
    dict(id='marshal', base='m1911', tier='standard', name='Marshal', sig=('minecraft:gold_nugget', 4),
         pattern=['RB', 'TX'], theme=['#14110c', '#3a342a', '#8a8070', '#d6ccb8', '#fffaf0'],
         lore='Ivory-gripped duty pistol. Ten rounds, every one of them counts double on a headshot.',
         mods=dict(damage=1.3, headshot=2.2, ammo_amount=10)),
    dict(id='bulldog', base='ump45', tier='standard', name='Bulldog', sig=('minecraft:leather', 2),
         pattern=['RRB', 'TSX'], theme=['#120a04', '#3a2410', '#7a5230', '#b88a5a', '#ead2a8'],
         lore='Slow, heavy and stubborn. Its .45 rounds knock the fight out of anything.',
         mods=dict(damage=1.35, rpm=0.9, recoil=0.85)),
    dict(id='homesteader', base='sks_tactical', tier='standard', name='Homesteader', sig=('minecraft:hay_block', 1),
         pattern=['KRBB', ' TX '], theme=['#0e0a04', '#3a2a12', '#6a4a22', '#a87a3a', '#e6c48a'],
         lore='A ranch rifle with a hot load and a long reach.',
         mods=dict(damage=1.25, speed=1.2)),
    dict(id='vanguard', base='m16a4', tier='military', name='Vanguard', sig=('minecraft:shield', 1),
         pattern=['KRBB', ' TX '], theme=['#05080c', '#142235', '#2a4a70', '#5a86b8', '#cfe2ff'],
         lore='Front-line rifle with a tuned gas system: tighter groups, gentler kick.',
         mods=dict(damage=1.2, recoil=0.7, inaccuracy=0.8)),
    dict(id='viper', base='qbz_95', tier='military', name='Viper', sig=('minecraft:spider_eye', 2),
         pattern=['KRB', 'XTS'], theme=['#030a04', '#0c2a12', '#1a5a26', '#3aa84a', '#c8f5b0'],
         lore='Compact bullpup that strikes fast and often.',
         mods=dict(rpm=1.1, damage=1.15)),
    dict(id='longbow', base='m700', tier='military', name='Longbow', sig=('minecraft:bow', 1),
         pattern=['KRBBY', ' TX  '], theme=['#0a0604', '#2a1a10', '#5a3a22', '#9a6a3a', '#e8c89a'],
         lore='Hunting rifle rebuilt for distance. Rounds fly faster and pass through.',
         mods=dict(damage=1.3, speed=1.4, pierce=2)),
    dict(id='thumper', base='m320', tier='military', name='Thumper', sig=('minecraft:tnt', 2),
         pattern=['PRB', 'TKX'], theme=['#0a0a04', '#2a2a10', '#55551e', '#8f8f3a', '#d8d890'],
         lore='Grenade launcher with a hotter charge and a bigger bang.',
         mods=dict(explosion_scale=dict(damage=1.4, radius=1.3))),
    dict(id='warden', base='rpk', tier='military', name='Warden', sig=('minecraft:chain', 4),
         pattern=['KRBB', ' TXS'], theme=['#06080a', '#1a2026', '#3a4650', '#76848f', '#d0dae2'],
         lore='Squad machine gun with a 75-round drum and a steadier stock.',
         mods=dict(ammo_amount=75, damage=1.15, recoil=0.85)),
    dict(id='reaper', base='mk14', tier='elite', name='Reaper', sig=('minecraft:phantom_membrane', 2),
         pattern=['KRBBY', ' TAX '], theme=['#050307', '#16101e', '#352848', '#6a5a86', '#d6cce8'],
         lore='Marksman rifle whose rounds ignore most armour and keep going.',
         mods=dict(damage=1.35, pierce=2, armor_ignore=0.4)),
    dict(id='goliath', base='m107', tier='elite', name='Goliath', sig=('minecraft:anvil', 1),
         pattern=['KRBBBY', ' TAX  '], theme=['#080604', '#221a12', '#4a3a28', '#8a7454', '#e2d2b4'],
         lore='The heaviest rifle the factory makes. Punches through walls of enemies.',
         mods=dict(damage=1.3, pierce=4, armor_ignore=0.5)),
    # the second factory line
    dict(id='judge', base='deagle', tier='standard', name='Judge', sig=('minecraft:quartz', 4),
         pattern=['RB', 'TX'], theme=['#0e0c0a', '#34302a', '#7a7064', '#c8bca8', '#fff6e6'],
         lore='A hand cannon that hands down one verdict. Nine rounds, and a headshot ends the argument.',
         mods=dict(damage=1.35, headshot=1.8, ammo_amount=9)),
    dict(id='wasp', base='vector45', tier='standard', name='Wasp', sig=('minecraft:feather', 4),
         pattern=['RRB', 'TX '], theme=['#0a0a02', '#2a2a0a', '#5a5a14', '#d8d030', '#fffcb0'],
         lore='A recoil-tamed SMG that empties its long magazine in a heartbeat.',
         mods=dict(rpm=1.2, ammo_amount=33, recoil=0.8)),
    dict(id='breacher', base='aa12', tier='military', name='Breacher', sig=('minecraft:piston', 2),
         pattern=['KRB', 'XTS'], theme=['#0a0604', '#2e1a0e', '#6a3a1a', '#b46a2e', '#f2c08a'],
         lore='Automatic door-opener. A twelve-shell drum and a tighter choke.',
         mods=dict(damage=1.2, ammo_amount=12, inaccuracy=0.85)),
    dict(id='sentinel', base='hk416d', tier='military', name='Sentinel', sig=('minecraft:observer', 1),
         pattern=['KRBB', ' TX '], theme=['#040608', '#10202a', '#24485a', '#4a8aa6', '#c8eaf6'],
         lore='The watchman\'s carbine: steady, quiet, and always on target.',
         mods=dict(damage=1.15, recoil=0.75, inaccuracy=0.85)),
    dict(id='bastion', base='m249', tier='elite', name='Bastion', sig=('minecraft:iron_block', 2),
         pattern=['KRBB', ' TAX'], theme=['#080806', '#24241c', '#4e4e3a', '#8e8e68', '#e2e2c4'],
         lore='Hold-the-line machine gun with a 150-round box. The horde breaks on it.',
         mods=dict(ammo_amount=150, damage=1.15, recoil=0.85)),
    dict(id='harbinger', base='m95', tier='elite', name='Harbinger', sig=('minecraft:obsidian', 4),
         pattern=['KRBBBY', ' TAX  '], theme=['#06040a', '#1c1430', '#3a2c66', '#6e5ab0', '#ded4ff'],
         lore='Anti-materiel rifle. Its round arrives before the sound, through three of them.',
         mods=dict(damage=1.4, pierce=3, armor_ignore=0.6, speed=1.3)),
    # --- second line (2.34)
    dict(id='mongoose', base='qbz_95', tier='standard', name='Mongoose', sig=('minecraft:rabbit_hide', 2),
         pattern=['KRB', 'XTS'], theme=['#1a140a', '#4a3a22', '#8a7048', '#c8aa78', '#f0e0b8'],
         lore='A desert bullpup with a built-in suppressor. Quiet, quick and hard to pin down.',
         mods=dict(damage=1.08, recoil=0.8, inaccuracy=0.85)),
    dict(id='ranger', base='m16a4', tier='military', name='Ranger', sig=('minecraft:spyglass', 1),
         pattern=['KRBB', ' TX '], theme=['#14100a', '#3e3424', '#7a6a4a', '#b8a67a', '#ece0bc'],
         lore='A designated marksman rifle: heavy barrel, precision stock, and rounds that hit like a bigger gun.',
         mods=dict(damage=1.3, speed=1.25, inaccuracy=0.55, rpm=0.85, headshot=2.2)),
    dict(id='anvil', base='m249', tier='military', name='Anvil', sig=('minecraft:iron_bars', 6),
         pattern=['KRBB', ' TAX'], theme=['#0c0c0c', '#262626', '#484848', '#7a7a7a', '#c8c8c8'],
         lore='A cut-down machine gun for clearing rooms: short barrel, folding stock, a hundred rounds on tap.',
         mods=dict(damage=1.1, rpm=1.15, recoil=0.9, inaccuracy=1.15)),
    dict(id='widowmaker', base='m700', tier='elite', name='Widowmaker', sig=('minecraft:phantom_membrane', 2),
         pattern=['KRBBY', ' TX  '], theme=['#060606', '#1a1a1c', '#303034', '#5a5a62', '#b0b0ba'],
         lore='A suppressed sniper rifle. Nobody hears the shot, least of all the one it was meant for.',
         mods=dict(damage=1.55, speed=1.3, pierce=3, armor_ignore=0.5, headshot=3.0)),
]
# Elemental Arms: guns with an element built in (see GunParts.INTRINSIC in Java - keep the two in step).
ELEMENTS = OrderedDict([
    # element: (material name, trait name, trait description, part palette, name colour, catalyst (item, per part unit), extra input)
    ('blaze', ('Blaze', 'Blazing',
               'Sets targets on fire (2 s + 2 s per level). Burning targets take +6% damage per level. At level III every hit '
               'bursts into a ring of fire that ignites mobs nearby.',
               ['#2a0a02', '#8a2a06', '#d4600c', '#ff9a1a', '#ffe070'], '§c', ('minecraft:blaze_rod', 1), None)),
    ('cryo', ('Cryo', 'Deep Freeze',
              'Freezes targets (like powder snow: slower, then frozen solid) and slows them. Frozen-solid targets shatter '
              'for +15% damage per level.',
              ['#0a1a2a', '#2a5a8a', '#4a90c8', '#8ad0f0', '#e0f8ff'], '§b', ('minecraft:packed_ice', 2), ('minecraft:snowball', 4))),
    ('storm', ('Storm', 'Chain Lightning',
               'Each hit arcs to 1 more hostile mob per level nearby (3 + 1.5 blocks per level) for 20% + 10% per level of '
               'the damage. Wet targets take +10% per level.',
               ['#0a0e1e', '#22306a', '#3a5ab0', '#f0d840', '#fffbd0'], '§e', ('minecraft:lightning_rod', 1), ('minecraft:redstone', 2))),
    ('soul', ('Soul', 'Soul Harvest',
              'Hits wither the living and heal you 5% of the damage per level. +8% damage per level to undead. Kills give '
              'absorption hearts that stack up with the level.',
              ['#06141a', '#0e3a40', '#1a6a6e', '#3ac0c0', '#b0fff8'], '§3', ('minecraft:soul_sand', 2), ('minecraft:ghast_tear', 1))),
    ('ender', ('Ender', 'Warp',
               'Each hit has an 8% per level chance to fling the target up to 8 blocks away and mark it (it glows): '
               'marked targets take +10% damage per level for 4 seconds. Bosses are never warped.',
               ['#08060e', '#22163a', '#3e2a6a', '#7a4ab0', '#c890f0'], '§5', ('minecraft:ender_pearl', 1), ('minecraft:chorus_fruit', 1))),
])
ELEMENTAL_ARMS = [
    dict(id='ember', base='m1911', tier='scrap', element=('blaze', 1), name='Ember', sig=('minecraft:blaze_powder', 4),
         pattern=['RB', 'TX'], theme=['#1a0602', '#5a1606', '#a83a0c', '#f07a1a', '#ffd27a'],
         lore='A pocket pistol loaded with phosphorus-tipped rounds. Every hit starts a fire.',
         mods=dict(damage=1.1, ignite=True)),
    dict(id='hellhound', base='db_short', tier='standard', element=('blaze', 2), name='Hellhound', sig=('minecraft:blaze_rod', 2),
         pattern=['KRB', 'XTB'], theme=['#140202', '#4a0a04', '#9a1e0a', '#e8521a', '#ffc070'],
         lore="Sawn-off that spits dragon's breath shells: a cone of burning pellets.",
         mods=dict(damage=1.15, ignite=True, inaccuracy=1.2)),
    dict(id='blaze_thrower', base='m249', tier='elite', element=('blaze', 3), name='Blaze Thrower', sig=('minecraft:magma_cream', 8),
         pattern=['KRBBA', ' TAX '], theme=['#120400', '#4a1404', '#b4400a', '#ff9a1a', '#fff0a0'],
         lore='A flamethrower. Short range, a torrent of fire, and a ring of flame wherever it lands.',
         mods=dict(damage=0.4, bullet_amount=3, speed=0.25, life=0.22, gravity=0.02, ignite=True, inaccuracy=2.2, ammo_amount=150)),
    dict(id='magma_mortar', base='m320', tier='elite', element=('blaze', 3), name='Magma Mortar', sig=('minecraft:magma_block', 4),
         pattern=['PRB', 'TKX'], theme=['#100302', '#3a0a04', '#8a2006', '#e85a10', '#ffd060'],
         lore='Lobs molten shells that burst into fire. Bigger blast, everything nearby burns.',
         mods=dict(ignite=True, explosion_scale=dict(damage=1.25, radius=1.2))),
    dict(id='glacier', base='m700', tier='military', element=('cryo', 2), name='Glacier', sig=('minecraft:blue_ice', 2),
         pattern=['KRBBY', ' TX  '], theme=['#04101c', '#123a5a', '#3a7ab0', '#8ad0f0', '#f0fcff'],
         lore='A bolt-action whose rounds are chilled to -200 degrees. Freezes its targets solid.',
         mods=dict(damage=1.2, speed=1.2)),
    dict(id='avalanche', base='scar_h', tier='elite', element=('cryo', 3), name='Avalanche', sig=('minecraft:blue_ice', 4),
         pattern=['KRBA', ' TAX'], theme=['#040c16', '#1a3e5e', '#4a8ac0', '#a8e0f8', '#ffffff'],
         lore='Battle rifle with a cryo-cooled barrel. Sustained fire freezes anything in front of it.',
         mods=dict(damage=1.15, rpm=1.1, recoil=0.85)),
    dict(id='stormcaller', base='vector45', tier='military', element=('storm', 2), name='Stormcaller', sig=('minecraft:lightning_rod', 2),
         pattern=['RRB', 'TX '], theme=['#05061a', '#1a2260', '#3a52b0', '#f0d840', '#fffbd0'],
         lore='Coil-wrapped SMG. Every hit jumps to the mobs around it as chain lightning.',
         mods=dict(rpm=1.05, damage=1.1)),
    dict(id='soulreaver', base='deagle', tier='military', element=('soul', 2), name='Soulreaver', sig=('minecraft:ghast_tear', 2),
         pattern=['RBB', 'TX '], theme=['#020c0e', '#0a3036', '#167070', '#40d0c8', '#c8fff8'],
         lore='A hand cannon that drinks the life of what it kills.',
         mods=dict(damage=1.25)),
    dict(id='voidpiercer', base='m95', tier='elite', element=('ender', 3), name='Voidpiercer', sig=('minecraft:ender_eye', 4),
         pattern=['KRBBBY', ' TAX  '], theme=['#050308', '#1e1036', '#40207a', '#9a5ad8', '#f0d8ff'],
         lore='Anti-materiel rifle with an ender-pearl core: its rounds tear holes in space and fling targets away.',
         mods=dict(damage=1.2, pierce=3, speed=1.3)),
    # --- second line (2.34)
    dict(id='firebrand', base='mk14', tier='military', element=('blaze', 2), name='Firebrand', sig=('minecraft:blaze_rod', 3),
         pattern=['KRBBY', ' TAX '], theme=['#140400', '#4a1004', '#a02a08', '#f0701a', '#ffd890'],
         lore='A marksman rifle with a white-hot barrel. Its tracers set fire to whatever they pass through.',
         mods=dict(damage=1.2, ignite=True, pierce=2)),
    dict(id='permafrost', base='m249', tier='elite', element=('cryo', 3), name='Permafrost', sig=('minecraft:blue_ice', 6),
         pattern=['KRBBA', ' TAX '], theme=['#030a12', '#143450', '#3c7cb4', '#9cd8f4', '#ffffff'],
         lore='A machine gun fed with supercooled rounds. Lay down fire and the whole street freezes over.',
         mods=dict(damage=1.1, recoil=0.8, ammo_amount=150)),
    dict(id='arclight', base='ump45', tier='military', element=('storm', 2), name='Arclight', sig=('minecraft:lightning_rod', 3),
         pattern=['RRB', 'TSX'], theme=['#04061a', '#141e5a', '#2c48a8', '#f0dc50', '#fffce0'],
         lore='A capacitor-fed SMG. Heavy, slow rounds that crackle from one target to the next.',
         mods=dict(damage=1.2, rpm=0.95, recoil=0.8)),
    dict(id='wraith', base='hk416d', tier='elite', element=('soul', 3), name='Wraith', sig=('minecraft:ghast_tear', 3),
         pattern=['KRBB', ' TX '], theme=['#010a0c', '#082a30', '#126868', '#3cd4c8', '#ccfff8'],
         lore='A bone-white carbine that feeds on the fallen. Every kill mends the one who holds it.',
         mods=dict(damage=1.2, rpm=1.05, recoil=0.8)),
    dict(id='riftcutter', base='qbz_95', tier='military', element=('ender', 2), name='Riftcutter', sig=('minecraft:ender_eye', 2),
         pattern=['KRB', 'XTS'], theme=['#040208', '#1a0e30', '#3c1e72', '#945ad4', '#f0dcff'],
         lore='A bullpup that fires along a fold in space. What it hits is thrown somewhere else.',
         mods=dict(damage=1.15, speed=1.4, pierce=2)),
]
ELEMENT_COLOR = {k: v[4] for k, v in ELEMENTS.items()}
CUSTOM_NS = MODID
LEGEND_NS = CUSTOM_NS
SIG_COST = {'minecraft:blaze_powder': 7.5, 'minecraft:blaze_rod': 15.0, 'minecraft:magma_cream': 6.0,
            'minecraft:magma_block': 6.0, 'minecraft:blue_ice': 20.0, 'minecraft:lightning_rod': 4.5,
            'minecraft:ghast_tear': 25.0, 'minecraft:ender_eye': 12.0,
            'minecraft:iron_nugget': 0.7, 'minecraft:honeycomb': 3.0, 'minecraft:gold_nugget': 1.3, 'minecraft:leather': 4.0,
            'minecraft:hay_block': 9.0, 'minecraft:shield': 8.0, 'minecraft:spider_eye': 2.0, 'minecraft:bow': 4.0,
            'minecraft:tnt': 25.0, 'minecraft:chain': 6.0, 'minecraft:phantom_membrane': 10.0, 'minecraft:anvil': 200.0,
            'minecraft:quartz': 1.5, 'minecraft:feather': 0.8, 'minecraft:piston': 10.0, 'minecraft:observer': 12.0,
            'minecraft:iron_block': 90.0, 'minecraft:obsidian': 6.0,
            'minecraft:rabbit_hide': 3.0, 'minecraft:spyglass': 30.0, 'minecraft:iron_bars': 3.5}
LEGEND_EXTRA_COST = {'minecraft:gold_block': 108, 'minecraft:crying_obsidian': 20, 'minecraft:lightning_rod': 20,
                     'minecraft:blaze_rod': 15, 'minecraft:tnt': 25, 'minecraft:netherite_scrap': 600,
                     'minecraft:glowstone': 12, 'minecraft:magma_block': 6, 'minecraft:nether_star': 900, 'minecraft:conduit': 600}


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
    for k in ('pierce', 'gravity', 'bullet_amount', 'life'):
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


def stat_line(mods):
    stats = [f"x{mods['damage']} damage"] if 'damage' in mods else []
    for k, label in [('ignite', 'incendiary'), ('life', 'short range'), ('bullet_amount', '{} pellets'), ('pierce', 'pierce {}'), ('explosion', 'explosive rounds'),
                     ('explosion_scale', 'bigger blast'), ('speed', 'x{} velocity'), ('rpm', 'x{} fire rate'),
                     ('ammo_amount', '{}-round mag'), ('recoil', 'x{} recoil'), ('armor_ignore', '{:.0%} armour pierce'),
                     ('headshot', 'x{} headshots'), ('inaccuracy', 'x{} spread')]:
        if k in mods:
            stats.append(label.format(mods[k]) if '{' in label else label)
    return ', '.join(stats)


GUIDE_LEGEND = []
GUIDE_ARMS = []
CUSTOM_FILES = {}       # relative resource path -> json object
CUSTOM_IMAGES = {}      # relative resource path -> PIL image
LEGEND_FILES = CUSTOM_FILES
SKELETONS = json.load(open(os.path.join(TOOLS, 'data', 'tacz_skeletons.json')))


def build_custom_gun(gdef, sort):
    """Writes TaCZ index/data/display for one custom gun. Returns (gun id, fire mode)."""
    gid, base = gdef['id'], gdef['base']
    idx = load_base(f'data/tacz/index/guns/{base}.json')
    data = apply_mods(copy.deepcopy(load_base(f'data/tacz/data/guns/{base}_data.json')), gdef['mods'])
    disp = copy.deepcopy(load_base(f'assets/tacz/display/guns/{base}_display.json'))
    port = PORT[base]
    assert not port['missing_other'], (base, port['missing_other'])
    if isinstance(disp.get('sounds'), dict):
        # sounds that some TaCZ versions lack are dropped, so the gun is silent there instead of erroring
        disp['sounds'] = OrderedDict((k, v) for k, v in disp['sounds'].items() if v not in port['drop_sounds'])
    if gid in GUN_SOUNDS.GUNS and isinstance(disp.get('sounds'), dict):
        # its own report, cut from real recordings (tools/gun_sounds.py); reloads keep the base's, timed to its animations
        disp['sounds']['shoot'] = f'{CUSTOM_NS}:guns/{gid}_shoot'
        disp['sounds']['shoot_3p'] = f'{CUSTOM_NS}:guns/{gid}_shoot_3p'

    # an original model and texture (tools/gunforge/builds.py: plain cubes, the way TaCZ's own guns are made), on the base
    # gun's skeleton so TaCZ's animations, hands, cameras and attachments for that gun line up
    sk = dict(SKELETONS[base])
    sk['_base'] = base
    geo, tex = GFB.build(gid, base, gdef['theme'], sk)
    # aiming down the sights must show the sight on the crosshair with nothing above it
    bones = geo['minecraft:geometry'][0]['bones']
    aim = GFA.aim_check(bones)
    if aim is None or aim[0] > 0.02 or not GFC.has_post(bones):
        raise SystemExit(f'{gid}: bad aim view (blocked={aim and round(aim[0], 3)}, post={GFC.has_post(bones)})')
    # from the hip nothing may sit right in front of the camera (it would fill the screen)
    crowd = GFC.hip_crowd(bones)
    if GFC.hip_clear(bones) is False or (crowd or 0.0) > 0.5:
        raise SystemExit(f'{gid}: crowds the hip view ({crowd and round(crowd, 2)})')
    CUSTOM_FILES[f'assets/{CUSTOM_NS}/geo_models/gun/{gid}_geo.json'] = geo
    CUSTOM_IMAGES[f'assets/{CUSTOM_NS}/textures/gun/uv/{gid}.png'] = tex
    CUSTOM_IMAGES[f'assets/{CUSTOM_NS}/textures/gun/slot/{gid}.png'] = GFF.slot_icon(geo, tex)
    CUSTOM_IMAGES[f'assets/{CUSTOM_NS}/textures/gun/hud/{gid}.png'] = GFF.hud_icon(geo, tex)
    model, texture = f'{CUSTOM_NS}:gun/{gid}_geo', f'{CUSTOM_NS}:gun/uv/{gid}'
    disp['model'] = model
    disp['texture'] = texture
    disp['lod'] = OrderedDict([('model', model), ('texture', texture)])
    disp['slot'] = f'{CUSTOM_NS}:gun/slot/{gid}'
    disp['hud'] = f'{CUSTOM_NS}:gun/hud/{gid}'
    new_idx = OrderedDict([('name', f'{CUSTOM_NS}.gun.{gid}.name'), ('display', f'{CUSTOM_NS}:{gid}_display'),
                           ('data', f'{CUSTOM_NS}:{gid}_data'), ('tooltip', f'{CUSTOM_NS}.gun.{gid}.desc'),
                           ('type', idx.get('type', 'rifle')), ('sort', sort)])
    if 'item_type' in idx:
        new_idx['item_type'] = idx['item_type']
    CUSTOM_FILES[f'data/{CUSTOM_NS}/index/guns/{gid}.json'] = new_idx
    CUSTOM_FILES[f'data/{CUSTOM_NS}/data/guns/{gid}_data.json'] = data
    CUSTOM_FILES[f'assets/{CUSTOM_NS}/display/guns/{gid}_display.json'] = disp
    allow = f'data/tacz/tacz_tags/attachments/allow_attachments/{base}.json'
    if os.path.exists(os.path.join(BASE, allow)):
        CUSTOM_FILES[f'data/{CUSTOM_NS}/tacz_tags/attachments/allow_attachments/{gid}.json'] = load_base(allow)
    color = '§6' if gdef in LEGENDARY else ELEMENT_COLOR[gdef['element'][0]] if 'element' in gdef else '§b'
    LANG[f'{CUSTOM_NS}.gun.{gid}.name'] = f'{color}{gdef["name"]}'
    LANG[f'{CUSTOM_NS}.gun.{gid}.desc'] = gdef['lore']
    return f'{CUSTOM_NS}:{gid}', data['fire_mode'][0].upper()


def build_legendary():
    for i, L_ in enumerate(LEGENDARY):
        lid, base = L_['id'], L_['base']
        gun_id, mode = build_custom_gun(L_, 900 + i)
        base_info = REF['guns'][base]
        extra_item, extra_n = L_['extra']
        out = result('tacz:modern_kinetic_gun', 1, gun_nbt(lid, mode, CUSTOM_NS))
        base_gun = NBT('tacz:modern_kinetic_gun', {'GunId': f'tacz:{base}'})
        machine(f'legendary/{lid}', FAB, [
            (NBT(m('blueprint'), {'Gun': gun_id}), 1, False), (base_gun, 1),
            (I(m('legendary_core')), 1), (I(extra_item), extra_n)], out, 600, 120)
        machine(f'legendary_blueprints/{lid}', FAB, [(I(m('legendary_core')), 1), (I('minecraft:paper'), 8), (I(extra_item), extra_n)],
                result(m('blueprint'), 1, blueprint_nbt(gun_id, 5)), 400, 80)
        # second route without the Fabricator: Create Mechanical Crafters, no blueprint, more materials
        shaped(f'guns/legendary/{lid}', ['XAAAX', 'ACGPA', 'XAAAX'],
               {'X': I(extra_item), 'A': AS, 'C': I(m('legendary_core')), 'G': base_gun, 'P': PM}, out, mechanical=True)
        extra_cost = LEGEND_EXTRA_COST[extra_item] * extra_n
        cost = GUN_COST[base] + c(m('legendary_core')) + extra_cost
        price = int(round((cost * 1.6 + 6000) / 100) * 100)
        GUN_PRICE[gun_id] = price
        BLUEPRINTS.append((gun_id, 5, 'legendary', None))
        GUIDE_LEGEND.append(dict(name=L_['name'], id=gun_id, base=base_info['name'], ammo=base_info['ammo'],
                                 extra=f'{extra_n}x {extra_item.split(":")[1].replace("_", " ")}', stats=stat_line(L_['mods']),
                                 lore=L_['lore'], price=price, cost=cost))


GUIDE_ELEMENTAL = []


def build_tycoon_arms():
    for i, A_ in enumerate(TYCOON_ARMS + ELEMENTAL_ARMS):
        aid, base, tier = A_['id'], A_['base'], A_['tier']
        gun_id, mode = build_custom_gun(A_, 800 + i)
        base_info = REF['guns'][base]
        sig_item, sig_n = A_['sig']
        nb = 2 if ''.join(A_['pattern']).count('B') >= 3 else 1
        pattern, n_spring, n_frame = harden(A_['pattern'], tier)
        letters = ''.join(pattern).replace(' ', '')
        assert letters.count('X') == 1, aid
        key = OrderedDict()
        cost = 0.0
        for ch in sorted(set(letters)):
            if ch in PART_LETTER:
                pid = f'{tier}_{PART_LETTER[ch]}'
                key[ch] = I(m(pid))
                cost += letters.count(ch) * c(m(pid))
            elif ch == 'X':
                key[ch] = I(sig_item)
                cost += SIG_COST[sig_item]
            else:
                ck, ing = EXTRA[ch]
                key[ch] = ing
                cost += letters.count(ch) * c(ck)
        out = result('tacz:modern_kinetic_gun', 1, gun_nbt(aid, mode, CUSTOM_NS))
        crafted = result('tacz:modern_kinetic_gun', 1, gun_nbt(aid, mode, CUSTOM_NS)[:-1] + ',' + parts_nbt(tier, nb, 'K' in letters) + '}')
        shaped(f'guns/tycoon_arms/{aid}', pattern, key, crafted, mechanical=tier != 'scrap')
        fab_cost = BEST[m(f'{tier}_receiver')] + nb * BEST[m(f'{tier}_barrel')] + BEST[m(f'{tier}_trigger_group')]
        if 'K' in letters:
            fab_cost += BEST[m(f'{tier}_stock')]
        fab_cost += SIG_COST[sig_item] * sig_n
        fab_cost += n_spring * BEST[m('recoil_spring')] + n_frame * BEST.get(EXTRA[FRAME_LETTER[tier]][0], c(EXTRA[FRAME_LETTER[tier]][0]))
        assembly(f'assembly/{aid}', gun_id, 'K' in letters, nb, [(I(sig_item), sig_n)], out, 220, 60,
                 tier=tier, springs=n_spring, frame=n_frame)
        GUN_LAYOUT[gun_id] = (nb, 'K' in letters)
        machine(f'blueprints/{aid}', FAB, [(NBT('tacz:modern_kinetic_gun', {'GunId': gun_id}), 1, False),
                                           (I('minecraft:paper'), 8), (T('forge:dyes/blue'), 1)],
                result(m('blueprint'), 1, blueprint_nbt(gun_id)), 400, 40)
        mult, flat = GUN_MARKUP[tier]
        price = round((cost * mult + flat) * 1.15 / 5) * 5
        GUN_PRICE[gun_id] = price
        GUN_COST[gun_id] = cost
        BLUEPRINTS.append((gun_id, TIER_NUM[tier], tier, None))
        entry = dict(name=A_['name'], id=gun_id, tier=tier, base=base_info['name'], ammo=base_info['ammo'],
                     sig=f'{sig_n}x {sig_item.split(":")[1].replace("_", " ")}', stats=stat_line(A_['mods']),
                     lore=A_['lore'], price=price, cost=cost, fab_cost=fab_cost)
        if 'element' in A_:
            el, lvl = A_['element']
            entry['element'] = f'{ELEMENTS[el][1]} {"I" * lvl if lvl < 4 else "IV"}'
            GUIDE_ELEMENTAL.append(entry)
        else:
            GUIDE_ARMS.append(entry)


# Legendary core: two ways to build it
machine('legendary_core', FAB, [(I(m('tactical_alloy_ingot')), 4), (I('minecraft:diamond_block'), 1),
                                (T('forge:ingots/netherite'), 1), (PM, 2)], result(m('legendary_core')), 800, 200)
machine('legendary_core_atomic', FAB, [(I(m('tactical_alloy_ingot')), 4), (I('minecraft:diamond_block'), 1),
                                       (I('mekanism:alloy_atomic'), 4), (PM, 2)], result(m('legendary_core')), 800, 200)
shaped('business/legendary_core', [' ADA ', 'APNPA', ' ADA '],
       {'A': I(m('tactical_alloy_ingot')), 'D': I('minecraft:diamond_block'), 'P': PM, 'N': T('forge:ingots/netherite')},
       result(m('legendary_core')), mechanical=True)
setcost(m('legendary_core'), 4 * c(m('tactical_alloy_ingot')) + c('minecraft:diamond_block') + c('forge:ingots/netherite')
        + 2 * c('create:precision_mechanism'))
build_legendary()
build_tycoon_arms()

# upgrade chips
machine('overclock_chip', FAB, [(I('minecraft:redstone_block'), 1), (T('forge:ingots/gold'), 4), (ET, 2)],
        result(m('overclock_chip')), 200)
machine('efficiency_chip', FAB, [(I('minecraft:redstone_block'), 1), (I('minecraft:lapis_block'), 1), (ET, 2)],
        result(m('efficiency_chip')), 200)

# =====================================================================
# 10. MACHINES & BUSINESS ITEMS (crafting)
# =====================================================================
MACHINES = ['arms_foundry', 'rifling_lathe', 'cartridge_loader', 'arms_fabricator', 'combustion_generator', 'vehicle_bay',
            'arms_recycler', 'ordnance_press']
MACHINE_INFO = {
    'arms_foundry': ('Arms Foundry', 'Smelts gun steel, polymer, tactical alloy, smokeless powder and brass at better ratios than any other route.'),
    'rifling_lathe': ('Rifling Lathe', 'Turns barrels, casings, bullet heads and springs. Pick the output when several fit.'),
    'cartridge_loader': ('Cartridge Loader', 'Loads casings, bullet heads and powder into the most rounds per batch. Nitro Propellant gives the best yield.'),
    'arms_fabricator': ('Arms Fabricator', 'Assembles guns from parts plus a blueprint, crafts attachments, parts, chips, and legendary weapons.'),
    'combustion_generator': ('Combustion Generator', 'Burns furnace fuel into Forge Energy (60 FE/t) and feeds adjacent machines. Mekanism power works too.'),
    'arms_recycler': ('Arms Recycler', 'Crushes gun parts, armour, plate and frames you do not need back into gun steel. Feed it the junk a horde leaves behind.'),
    'ordnance_press': ('Ordnance Press', 'Fills grenades, landmines, claymores, tank shells, autocannon rounds and machine-gun belts in big batches, at a better yield than any other way.'),
    'vehicle_bay': ('Vehicle Bay', 'Builds vehicle kits (technicals, utility trucks, APCs and battle tanks) from engines, armour plate, wheels or tracks and weapons. Cheaper than buying them.'),
}
shaped('business/machine_frame', ['SIS', 'I I', 'SIS'], {'S': GS, 'I': T('forge:ingots/iron')}, result(m('machine_frame')))
setcost(m('machine_frame'), 4 * c(m('gun_steel_sheet')) + 4 * c('forge:ingots/iron'))
shaped('business/combustion_generator', ['III', 'IFI', 'IKI'],
       {'I': T('forge:ingots/iron'), 'F': I(m('machine_frame')), 'K': I('minecraft:furnace')}, result(m('combustion_generator')))
shaped('business/arms_foundry', ['BKB', 'BFB', 'BCB'],
       {'B': I('minecraft:bricks'), 'K': I('minecraft:blast_furnace'), 'F': I(m('machine_frame')), 'C': T('forge:storage_blocks/copper')},
       result(m('arms_foundry')))
shaped('business/arms_recycler', ['SPS', 'IFI', 'SGS'],
       {'S': GS, 'P': I('minecraft:piston'), 'I': T('forge:ingots/iron'), 'F': I(m('machine_frame')), 'G': I('minecraft:grindstone')},
       result(m('arms_recycler')))
shaped('business/ordnance_press', ['SPS', 'TFT', 'SHS'],
       {'S': GS, 'P': I('minecraft:piston'), 'T': I('minecraft:tnt'), 'F': I(m('machine_frame')), 'H': I('minecraft:hopper')},
       result(m('ordnance_press')))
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
# 10b. GUN ENCHANTMENTS (books from the Arms Fabricator; apply with an anvil)
# =====================================================================
ENCHANTS = OrderedDict([
    # id: (name, max level, description, fabricator theme inputs, shop price for a level I book, shop rank)
    ('firepower', ('Firepower', 5, '+8% bullet damage per level.', [(T('forge:gunpowder'), 8), (GS, 1)], 400, 1)),
    ('executioner', ('Executioner', 3, '+15% damage per level against targets below 35% health.',
                     [(I('minecraft:bone'), 8), (GS, 1)], 900, 2)),
    ('long_shot', ('Long Shot', 3, 'Up to +15% damage per level the further the target (full bonus at 48+ blocks).',
                   [(SPY, 1), (LENS, 2)], 900, 2)),
    ('point_blank', ('Point Blank', 3, '+12% damage per level within 8 blocks.', [(FLINT, 8), (GS, 1)], 900, 2)),
    ('incendiary', ('Incendiary', 2, 'Sets targets on fire for 3 seconds per level.',
                    [(I('minecraft:blaze_powder'), 4), (I('minecraft:fire_charge'), 2)], 1500, 2)),
    ('frostbite', ('Frostbite', 2, 'Slows targets.', [(I('minecraft:packed_ice'), 4), (I('minecraft:snowball'), 8)], 1500, 2)),
    ('toxic', ('Toxic', 2, 'Poisons targets.', [(I('minecraft:spider_eye'), 4), (I('minecraft:poisonous_potato'), 2)], 1500, 2)),
    ('lifesteal', ('Lifesteal', 3, 'Heals you for 3% of the damage dealt per level.',
                   [(I('minecraft:ghast_tear'), 1), (I('minecraft:glistering_melon_slice'), 2)], 2500, 3)),
    ('scavenger', ('Scavenger', 3, 'Kills have a 25% chance per level to drop rounds of the gun\'s own ammo.',
                   [(I(m('rifle_casings')), 4), (I(m('pistol_casings')), 4)], 1200, 2)),
    ('bounty_hunter', ('Bounty Hunter', 3, 'Hostile kills pay cash ($2 per level, bosses x20).',
                       [(GOLD, 4), (I('minecraft:emerald'), 2)], 3000, 3)),
    ('gatebane', ('Gatebane', 3, '+20% damage per level against what comes out of Dusk Legion\'s gates: their dead, beasts and masters.',
                  [(I('dusklegion:mana_crystal'), 6), (I('dusklegion:crimson_core'), 1)], 2500, 3)),
    ('thunderstrike', ('Thunderstrike', 2, 'Treasure. Each hit has a 6% chance per level to call down lightning.',
                       [(I('minecraft:lightning_rod'), 4), (I('minecraft:heart_of_the_sea'), 1)], 12000, 4)),
])


def book_nbt(eid, level):
    return '{StoredEnchantments:[{id:"%s:%s",lvl:%ds}]}' % (MODID, eid, level)


for eid, (ename, emax, edesc, eins, eprice, erank) in ENCHANTS.items():
    machine(f'enchanted_books/{eid}', FAB, [(I('minecraft:book'), 1)] + eins, result('minecraft:enchanted_book', 1, book_nbt(eid, 1)),
            300, 60)
    LANG[f'enchantment.{MODID}.{eid}'] = ename
    LANG[f'enchantment.{MODID}.{eid}.desc'] = edesc

# =====================================================================
# 10c. IMMERSIVE ENGINEERING (recipes load only when IE is installed)
# =====================================================================
IE = 'immersiveengineering'


def ie_size(ing, n):
    return ing if n == 1 else OrderedDict([('base_ingredient', ing), ('count', n)])


def ie_press(path, ing, n, mold, out, count, energy=2400):
    add_recipe(f'immersiveengineering/metal_press/{path}', OrderedDict([
        ('type', f'{IE}:metal_press'), ('energy', energy), ('input', ie_size(ing, n)), ('mold', f'{IE}:{mold}'),
        ('result', result(out, count))]))


ie_press('pistol_casings', T('forge:ingots/brass'), 1, 'mold_bullet_casing', m('pistol_casings'), 8)
ie_press('rifle_casings', T('forge:plates/brass'), 1, 'mold_bullet_casing', m('rifle_casings'), 5)
ie_press('heavy_casings', T('forge:storage_blocks/brass'), 1, 'mold_bullet_casing', m('heavy_casings'), 20)
ie_press('shotgun_hulls', T('forge:plates/copper'), 1, 'mold_bullet_casing', m('shotgun_hulls'), 6)
ie_press('gun_steel_sheet', I(m('gun_steel_ingot')), 1, 'mold_plate', m('gun_steel_sheet'), 1)
ie_press('tactical_alloy_sheet', I(m('tactical_alloy_ingot')), 1, 'mold_plate', m('tactical_alloy_sheet'), 1)
ie_press('standard_barrel', I(m('gun_steel_ingot')), 1, 'mold_rod', m('standard_barrel'), 1)
ie_press('standard_trigger_group', I(m('gun_steel_sheet')), 2, 'mold_gear', m('standard_trigger_group'), 2)
ie_press('recoil_springs', T('forge:nuggets/iron'), 3, 'mold_wire', m('recoil_spring'), 3)
add_recipe('immersiveengineering/arc_furnace/gun_steel', OrderedDict([
    ('type', f'{IE}:arc_furnace'), ('additives', [T('minecraft:coals')]), ('energy', 102400),
    ('input', ie_size(T('forge:ingots/iron'), 2)),
    ('results', [OrderedDict([('base_ingredient', I(m('gun_steel_ingot'))), ('count', 3)])]),
    ('slag', T('forge:slag')), ('time', 200)]))
add_recipe('immersiveengineering/arc_furnace/tactical_alloy', OrderedDict([
    ('type', f'{IE}:arc_furnace'), ('additives', [T('forge:gems/diamond')]), ('energy', 204800),
    ('input', ie_size(I(m('gun_steel_ingot')), 2)),
    ('results', [OrderedDict([('base_ingredient', I(m('tactical_alloy_ingot'))), ('count', 3)])]),
    ('slag', T('forge:slag')), ('time', 300)]))
add_recipe('immersiveengineering/crusher/gun_steel_dust', OrderedDict([
    ('type', f'{IE}:crusher'), ('energy', 3200), ('input', I(m('gun_steel_ingot'))), ('result', result(m('gun_steel_dust'))),
    ('secondaries', [])]))
add_recipe('immersiveengineering/blast_furnace/gun_steel_from_raw_iron', OrderedDict([
    ('type', f'{IE}:blast_furnace'), ('input', I('minecraft:raw_iron')), ('result', result(m('gun_steel_ingot'))),
    ('slag', T('forge:slag')), ('time', 600)]))
stonecut('immersiveengineering/polymer_from_duroplast', I(f'{IE}:plate_duroplast'), m('polymer_sheet'), 2)
machine('polymer_from_duroplast', F, [(I(f'{IE}:plate_duroplast'), 1)], result(m('polymer_sheet'), 4), 60,
        guide=('Tactical Polymer', 'Duroplast Sheet (IE)', '4'))
shaped('immersiveengineering/scrap_stock_treated', ['PPP', 'S  '], {'P': T('forge:treated_wood'), 'S': T('forge:rods/treated_wood')},
       result(m('scrap_stock'), 2))
shaped('immersiveengineering/standard_stock_treated', ['PPPS', 'PP  '], {'P': T('forge:treated_wood'), 'S': GS},
       result(m('standard_stock'), 2), mechanical=True)
machine('military_receiver_ie', FAB, [(I(m('standard_receiver')), 1), (GS, 3), (PS, 2), (I(f'{IE}:component_steel'), 2)],
        result(m('military_receiver')), 160)

# =====================================================================
# 10d. TINKERS' CONSTRUCT (recipes load only when Tinkers is installed)
# =====================================================================
TIC = 'tconstruct'
GOLD_CAST = TX.pal('#3a2405', '#7a5210', '#c49a20', '#f0d050', '#fff4b0', a='#7a5210', A='#c49a20', B='#fff4b0')
CASTS = [
    # cast item, name, made from, product, molten metal, mB per product
    ('pistol_casing_cast', 'Pistol Casing Cast', m('pistol_casings'), m('pistol_casings'), 'forge:molten_brass', 15,
     lambda: TX.cast_of(TX.casings('pistol')).render(GOLD_CAST)),
    ('rifle_casing_cast', 'Rifle Casing Cast', m('rifle_casings'), m('rifle_casings'), 'forge:molten_brass', 25,
     lambda: TX.cast_of(TX.casings('rifle')).render(GOLD_CAST)),
    ('heavy_casing_cast', 'Heavy Casing Cast', m('heavy_casings'), m('heavy_casings'), 'forge:molten_brass', 45,
     lambda: TX.cast_of(TX.casings('heavy')).render(GOLD_CAST)),
    ('shotgun_hull_cast', 'Shotgun Hull Cast', m('shotgun_hulls'), m('shotgun_hulls'), 'forge:molten_brass', 20,
     lambda: TX.cast_of(TX.shotgun_hulls()).render(GOLD_CAST)),
    ('barrel_cast', 'Barrel Cast', m('scrap_barrel'), m('standard_barrel'), 'forge:molten_steel', 90,
     lambda: TX.cast_of(TX.barrel()).render(GOLD_CAST)),
    ('receiver_cast', 'Receiver Cast', m('scrap_receiver'), m('scrap_receiver'), 'forge:molten_iron', 450,
     lambda: TX.cast_of(TX.receiver()).render(GOLD_CAST)),
    ('trigger_cast', 'Trigger Cast', m('scrap_trigger_group'), m('scrap_trigger_group'), 'forge:molten_iron', 180,
     lambda: TX.cast_of(TX.trigger_group()).render(GOLD_CAST)),
]
for cid, cname, src, prod, fluid, mb, tex in CASTS:
    item(cid, cname, rarity='UNCOMMON', desc="Tinkers' Construct casting-table cast. Never used up.", tex=tex, stack=16)
    add_recipe(f'tconstruct/casts/{cid}', OrderedDict([
        ('type', f'{TIC}:casting_table'), ('cast', I(src)), ('cast_consumed', True), ('cooling_time', 57),
        ('fluid', OrderedDict([('amount', 90), ('tag', 'forge:molten_gold')])), ('result', m(cid)), ('switch_slots', True)]))
    add_recipe(f'tconstruct/casting/{cid.replace("_cast", "")}', OrderedDict([
        ('type', f'{TIC}:casting_table'), ('cast', I(m(cid))), ('cooling_time', max(20, mb // 2)),
        ('fluid', OrderedDict([('amount', mb), ('tag', fluid)])), ('result', prod)]))
# casting molten iron in the barrel cast gives the cheap barrel
add_recipe('tconstruct/casting/scrap_barrel', OrderedDict([
    ('type', f'{TIC}:casting_table'), ('cast', I(m('barrel_cast'))), ('cooling_time', 45),
    ('fluid', OrderedDict([('amount', 360), ('tag', 'forge:molten_iron')])), ('result', m('scrap_barrel'))]))
MELTING = [
    # item, molten tag, amount, temperature
    (m('gun_steel_ingot'), 'forge:molten_steel', 90, 950), (m('gun_steel_sheet'), 'forge:molten_steel', 90, 950),
    (m('gun_steel_dust'), 'forge:molten_steel', 90, 950), (m('standard_barrel'), 'forge:molten_steel', 90, 950),
    (m('scrap_barrel'), 'forge:molten_iron', 270, 800), (m('scrap_receiver'), 'forge:molten_iron', 360, 800),
    (m('scrap_trigger_group'), 'forge:molten_iron', 110, 800), (m('recoil_spring'), 'forge:molten_iron', 30, 800),
    (m('pistol_casings'), 'forge:molten_brass', 15, 605), (m('rifle_casings'), 'forge:molten_brass', 25, 605),
    (m('heavy_casings'), 'forge:molten_brass', 45, 605), (m('shotgun_hulls'), 'forge:molten_brass', 20, 605),
]
for it, fl, amt, temp in MELTING:
    add_recipe(f'tconstruct/melting/{it.split(":")[1]}', OrderedDict([
        ('type', f'{TIC}:melting'), ('ingredient', I(it)), ('result', OrderedDict([('amount', amt), ('tag', fl)])),
        ('temperature', temp), ('time', max(20, amt * 2 // 3))]))

# =====================================================================
# 10e. TINKERS' GUN PARTS: cast from Tinkers metals, fitted to a gun in an anvil, each metal gives a trait
# =====================================================================
TPAL = lambda o, d, mm, l, h: TX.pal(o, d, mm, l, h, a=d, A=mm, B=l, w=d, W=mm, X=l)
TINKER_METALS = OrderedDict([
    # id: (name, trait, trait description, palette, melting temperature, cost per ingot)
    ('cobalt', ('Cobalt', 'Lightweight', '+5% damage per level, and hits give you Speed.',
                TPAL('#06102a', '#1a3a8a', '#2a5ad0', '#4a82f0', '#9ac0ff'), 950, 20)),
    ('manyullyn', ('Manyullyn', 'Insatiable', 'Hitting the same target again and again adds +4% damage per level per hit (up to 5 hits).',
                   TPAL('#14061f', '#4a1a6a', '#7a32a8', '#a35ad0', '#d0a0f0'), 1200, 60)),
    ('hepatizon', ('Hepatizon', 'Withering', 'Hits inflict Wither (stronger at higher levels).',
                   TPAL('#0a0a14', '#2a2440', '#433a66', '#5e5590', '#8c86c0'), 1400, 50)),
    ('queens_slime', ("Queen's Slime", 'Overgrowth', 'Kills heal you 2 HP per level and give Regeneration.',
                      TPAL('#142006', '#3a5a10', '#6a8a20', '#a0c040', '#e0f080'), 1150, 70)),
    ('slimesteel', ('Slimesteel', 'Bouncy', 'Hits knock targets back hard.',
                    TPAL('#042020', '#0e5a5a', '#1a8a8a', '#3ac0c0', '#9af0f0'), 900, 25)),
    ('pig_iron', ('Pig Iron', 'Tasty', 'Kills feed you (2 hunger per level).',
                  TPAL('#2a1212', '#7a3a3a', '#b05a5a', '#d88a88', '#f8c0b8'), 811, 15)),
    ('rose_gold', ('Rose Gold', 'Midas', 'Hostile kills pay $1 per level.',
                   TPAL('#2a1208', '#7a4030', '#c07050', '#e8a080', '#ffd8c0'), 550, 18)),
    ('amethyst_bronze', ('Amethyst Bronze', 'Crystalline', '+8% damage per level against armoured targets.',
                         TPAL('#200a26', '#5a2a5a', '#9a5a8a', '#c88ab0', '#f0c0e0'), 820, 15)),
    ('netherite', ('Netherite', 'Infernal', 'Targets burn for 2 seconds per level, and you get Fire Resistance.',
                   TPAL('#0a0808', '#2a2526', '#433b3c', '#5f5556', '#8a7e80'), 1250, 2500)),
])
PART_SLOTS = OrderedDict([
    # slot: (label, cast, mB (90 = one ingot), standard part for the Fabricator route, sprite)
    ('barrel', ('Barrel', 'barrel_cast', 180, 'standard_barrel', TX.barrel)),
    ('receiver', ('Receiver', 'receiver_cast', 270, 'standard_receiver', TX.receiver)),
    ('trigger', ('Trigger', 'trigger_cast', 90, 'standard_trigger_group', TX.trigger_group)),
])
GUIDE_TRAITS = []
for mat, (mname, trait, tdesc, tpal, temp, icost) in TINKER_METALS.items():
    LANG[f'material.{MODID}.{mat}'] = mname
    LANG[f'trait.{MODID}.{mat}'] = trait
    LANG[f'trait.{MODID}.{mat}.desc'] = tdesc
    GUIDE_TRAITS.append((mname, trait, tdesc))
    for slot, (slabel, cast, mb, std, sprite) in PART_SLOTS.items():
        pid = f'{mat}_gun_{slot}'
        item(pid, f'{mname} Gun {slabel}', rarity='EPIC' if mat == 'netherite' else 'RARE', stack=16,
             tex=(lambda f=sprite, p=tpal: f().render(p)),
             java=f'new TinkeredPartItem(PROPS, "{mat}", "{slot}")')
        add_recipe(f'tconstruct/casting/parts/{pid}', OrderedDict([
            ('type', f'{TIC}:casting_table'), ('cast', I(m(cast))), ('cooling_time', 40 + mb // 3),
            ('fluid', OrderedDict([('amount', mb), ('tag', f'{TIC}:molten_{mat}')])), ('result', m(pid))]))
        add_recipe(f'tconstruct/melting/parts/{pid}', OrderedDict([
            ('type', f'{TIC}:melting'), ('ingredient', I(m(pid))),
            ('result', OrderedDict([('amount', mb), ('tag', f'{TIC}:molten_{mat}')])),
            ('temperature', temp), ('time', 40 + mb // 3)]))
        machine(f'tinkered_parts/{pid}', FAB, [(I(m(std)), 1), (T(f'forge:ingots/{mat}'), mb // 90)], result(m(pid)), 200, 60,
                extra_conditions=[{'type': 'forge:mod_loaded', 'modid': TIC}, tag_present(f'forge:ingots/{mat}')])

# =====================================================================
# 10e2. GUN PARTS FROM OTHER MODS' METALS: Create, Mekanism, Immersive Engineering, Ender IO, Ad Astra (and vanilla copper).
# Each recipe only loads when the metal exists (its forge:ingots tag has items); Tinkers casting only where Tinkers has
# the molten metal. The traits are in GunEnchantEvents; grades in GunParts.
# =====================================================================
COMPAT_METALS = OrderedDict([
    # id: (name, trait, description, palette, smeltery temperature or None (no Tinkers fluid), rarity)
    ('copper', ('Copper', 'Conductive', 'Each hit jumps to the nearest other enemy within 5 blocks for 15% of its damage per level.',
                TPAL('#2a1206', '#7a3a16', '#b8642c', '#e08a48', '#ffc08a'), 500, 'UNCOMMON')),
    ('tin', ('Tin', 'Shrapnel', 'Hits spray shrapnel: 1 damage per level to other enemies within 2 blocks of the target.',
             TPAL('#141a26', '#3e4c66', '#6e82a4', '#a0b4d0', '#dce8fa'), 225, 'UNCOMMON')),
    ('lead', ('Lead', 'Heavy Rounds', '+4% damage per level, and hits slow the target.',
              TPAL('#0e0e18', '#2e2e44', '#4a4a68', '#6a6a8e', '#9a9ac0'), 330, 'UNCOMMON')),
    ('zinc', ('Zinc', 'Galvanized', 'While you hold this gun, bullets and arrows hurt you 6% less per level.',
              TPAL('#14181a', '#3c4a4c', '#6a7e80', '#98aeb0', '#d0e4e4'), 420, 'UNCOMMON')),
    ('nickel', ('Nickel', 'Magnetic', 'Drops and experience from your kills come straight to you.',
                TPAL('#1e1c10', '#5a5638', '#8e8a62', '#bab690', '#eeeac8'), 950, 'UNCOMMON')),
    ('aluminum', ('Aluminum', 'Featherweight', 'While you hold this gun you jump higher (Jump Boost, stronger at higher levels).',
                  TPAL('#1c1e22', '#5a5e66', '#9298a2', '#c4cad2', '#f2f6fa'), 425, 'UNCOMMON')),
    ('bronze', ('Bronze', 'Bulwark', 'Kills give you Resistance for 2 seconds per level.',
                TPAL('#1e1206', '#5e3c14', '#9a6426', '#c89040', '#f4c878'), 700, 'UNCOMMON')),
    ('constantan', ('Constantan', 'Thermocouple', '+8% damage per level against burning or freezing targets.',
                    TPAL('#200a0a', '#6a2a2a', '#a8504a', '#d88078', '#ffc0b8'), 920, 'UNCOMMON')),
    ('silver', ('Silver', 'Blessed', '+10% damage per level against the undead.',
                TPAL('#1a1c20', '#5c6270', '#9ea6b8', '#d2d8e6', '#ffffff'), 790, 'RARE')),
    ('osmium', ('Osmium', 'Suppressing', 'Hits pin down the armed undead: they lose their aim and cannot aim again for 0.5 s per level.',
                TPAL('#0c1618', '#2e4a52', '#557a86', '#80a8b4', '#bce0ea'), 1275, 'RARE')),
    ('uranium', ('Uranium', 'Radioactive', 'Hits build radiation on the target; the 5th hit within 3 seconds bursts for 4 damage per level.',
                 TPAL('#0a1606', '#244a14', '#3e7a22', '#62b034', '#b4f070'), 830, 'RARE')),
    ('brass', ('Brass', 'Clockwork', 'Every 4th hit on the same target deals +25% damage per level.',
               TPAL('#201806', '#6a5014', '#b08a28', '#dcb848', '#fff090'), 605, 'RARE')),
    ('electrum', ('Electrum', 'Overcharge', 'Every 8th hit calls down lightning for 4 extra damage (II: every 7th for 6, III: 6th for 8, IV: 5th for 10).',
                  TPAL('#1a1c06', '#5c6410', '#a0ac28', '#d0dc58', '#f6ffb0'), 760, 'RARE')),
    ('refined_glowstone', ('Refined Glowstone', 'Radiant', 'Hits make the target glow through walls for 5 s per level, and give you Night Vision.',
                           TPAL('#2a1600', '#8a5400', '#e09a00', '#ffd020', '#ffffa0'), 1125, 'RARE')),
    ('dark_steel', ('Dark Steel', 'Nightstalker', '+8% damage per level at night.',
                    TPAL('#08080a', '#1e1e24', '#34343c', '#4e4e58', '#7a7a88'), None, 'RARE')),
    ('energetic_alloy', ('Energetic Alloy', 'Adrenaline', 'Kills give you Speed II and Haste II for 3 seconds per level.',
                         TPAL('#240600', '#7a1e00', '#d04a08', '#ff8020', '#ffd060'), None, 'RARE')),
    ('desh', ('Desh', 'Low Gravity', 'Hits lift the target off the ground (Levitation, 0.5 s per level).',
              TPAL('#1a0604', '#5a1a10', '#94321e', '#c45434', '#f09070'), None, 'RARE')),
    ('refined_obsidian', ('Refined Obsidian', 'Obsidian Will', '+5% damage per level, and while you hold this gun you take 4% less damage per level.',
                          TPAL('#0c0614', '#2e1a44', '#4e3070', '#7a50a0', '#b890e0'), 1775, 'EPIC')),
])
for mat, (mname, trait, tdesc, tpal, temp, rarity) in COMPAT_METALS.items():
    LANG[f'material.{MODID}.{mat}'] = mname
    LANG[f'trait.{MODID}.{mat}'] = trait
    LANG[f'trait.{MODID}.{mat}.desc'] = tdesc
    GUIDE_TRAITS.append((mname, trait, tdesc))
    ingot = f'forge:ingots/{mat}'
    for slot, (slabel, cast, mb, std, sprite) in PART_SLOTS.items():
        pid = f'{mat}_gun_{slot}'
        item(pid, f'{mname} Gun {slabel}', rarity=rarity, stack=16,
             tex=(lambda f=sprite, p=tpal: f().render(p)),
             java=f'new TinkeredPartItem(PROPS, "{mat}", "{slot}")')
        if temp is not None:
            add_recipe(f'tconstruct/casting/parts/{pid}', OrderedDict([
                ('type', f'{TIC}:casting_table'), ('cast', I(m(cast))), ('cooling_time', 40 + mb // 3),
                ('fluid', OrderedDict([('amount', mb), ('tag', f'{TIC}:molten_{mat}')])), ('result', m(pid))]),
                extra_conditions=[tag_present(ingot)])
            add_recipe(f'tconstruct/melting/parts/{pid}', OrderedDict([
                ('type', f'{TIC}:melting'), ('ingredient', I(m(pid))),
                ('result', OrderedDict([('amount', mb), ('tag', f'{TIC}:molten_{mat}')])),
                ('temperature', temp), ('time', 40 + mb // 3)]),
                extra_conditions=[tag_present(ingot)])
        machine(f'tinkered_parts/{pid}', FAB, [(I(m(std)), 1), (T(ingot), mb // 90)], result(m(pid)), 200, 60,
                extra_conditions=[tag_present(ingot)])

# =====================================================================
# 10f. TACTICAL ARMOUR
# =====================================================================
ARMOR_SETS = OrderedDict([
    # set id: (name, material enum, rarity, palette, bullet resistance per piece, blast resistance per piece)
    ('tactical', ('Tactical', 'TACTICAL', 'UNCOMMON',
                  TX.pal('#101410', '#2a3324', '#3f4a35', '#5a6a4a', '#7d8f68', a='#1c1c1c', A='#3a3a3a', B='#7fc8ff'), 0.06, 0.03)),
    ('heavy_tactical', ('Heavy Tactical', 'HEAVY_TACTICAL', 'EPIC',
                        TX.pal('#0b0a10', '#221f2c', '#353046', '#4f4867', '#7a7299', a='#8a6a1e', A='#c49a32', B='#ff5050'), 0.10, 0.06)),
])
ARMOR_PIECES = OrderedDict([
    # piece: (label, ArmorItem.Type, icon)
    ('helmet', ('Helmet', 'HELMET', 'helmet')), ('vest', ('Vest', 'CHESTPLATE', 'vest')),
    ('leggings', ('Leggings', 'LEGGINGS', 'leggings')), ('boots', ('Boots', 'BOOTS', 'boots')),
])
TACTICAL_PATTERNS = {'helmet': ['PSP', 'P P'], 'vest': ['P P', 'PSP', 'PSP'], 'leggings': ['PSP', 'P P', 'P P'], 'boots': ['P P', 'S S']}
HEAVY_SHEETS = {'helmet': 3, 'vest': 5, 'leggings': 4, 'boots': 2}
ARMOR_LAYERS = {}
GUIDE_ARMOR = []
ARMOR_PRICE = {}
for sid, (sname, enum, rarity, apal, bullet, blast) in ARMOR_SETS.items():
    ARMOR_LAYERS[sid] = (apal, sid == 'heavy_tactical')
    for piece, (plabel, ptype, icon) in ARMOR_PIECES.items():
        aid = f'{sid}_{piece}'
        nv = sid == 'heavy_tactical' and piece == 'helmet'
        item(aid, f'{sname} {plabel}', rarity=rarity, tex=(lambda k=icon, p=apal: TX.armor_icon(k).render(p)),
             java=f'new TacticalArmorItem(TycoonArmorMaterials.{enum}, ArmorItem.Type.{ptype}, PROPS, {bullet}F, {blast}F, {str(nv).lower()})')
        if sid == 'tactical':
            pattern = TACTICAL_PATTERNS[piece]
            shaped(f'armor/{aid}', pattern, {'P': PS, 'S': GS}, result(m(aid)))
            letters = ''.join(pattern)
            cost = letters.count('P') * c(m('polymer_sheet')) + letters.count('S') * c(m('gun_steel_sheet'))
        else:
            base = m(f'tactical_{piece}')
            ins = [(I(base), 1), (AS, HEAVY_SHEETS[piece]), (PS, 2)] + ([(LENS, 2)] if nv else [])
            machine(f'armor/{aid}', FAB, ins, result(m(aid)), 300, 80)
            shaped(f'armor/{aid}_mechanical', ['AAA', 'ATA', 'AAA'], {'A': AS, 'T': I(base)}, result(m(aid)), mechanical=True)
            cost = c(base) + HEAVY_SHEETS[piece] * c(m('tactical_alloy_sheet')) + 2 * c(m('polymer_sheet')) + (2 * c(m('optic_lens')) if nv else 0)
        setcost(m(aid), cost)
        ARMOR_PRICE[aid] = round(cost * 1.15, 2)
        GUIDE_ARMOR.append((f'{sname} {plabel}', cost, bullet, blast, nv))

# =====================================================================
# 10g. HAND GRENADES
# =====================================================================
# Dusk Legion's mana crystals and stones (the market's own prices for them are Dusk Legion's data)
setcost('dusklegion:mana_crystal', 8.0)
# Dusk Legion's ranked mana stones, by the names its players see
STONE_NAMES = {'dusklegion:%s_core' % t: '%s-rank mana stone' % r for t, r in zip(('pale', 'amber', 'crimson', 'violet', 'black', 'sovereign'), 'EDCBAS')}
GRENADES = OrderedDict([
    # item id: (name, kind, filler key item, filler ingredient, filler cost, palette, description)
    ('frag_grenade', ('Frag Grenade', 'FRAG', T('forge:gunpowder'), 4.0,
                      TX.pal('#141a0e', '#2f3d1f', '#4b5e32', '#6b8048', '#93a96a', a='#5a5f66', A='#9aa1aa', B='#d0d6dc'),
                      'Bounces, then blows up after 2.5 seconds. Does not break blocks (configurable).')),
    ('incendiary_grenade', ('Incendiary Grenade', 'INCENDIARY', I('minecraft:blaze_powder'), 8.0,
                            TX.pal('#1a0a05', '#4a1a0a', '#7a2a12', '#a8401c', '#d8692e', a='#5a5f66', A='#9aa1aa', B='#d0d6dc', extra={'x': '#ffb020'}),
                            'Bursts into flames: sets everything nearby on fire and leaves fire on the ground.')),
    ('smoke_grenade', ('Smoke Grenade', 'SMOKE', T('minecraft:coals'), 2.0,
                       TX.pal('#151515', '#3a3a3a', '#585858', '#7a7a7a', '#a0a0a0', a='#5a5f66', A='#9aa1aa', B='#d0d6dc', extra={'x': '#d8d8d8'}),
                       'Lays a thick smoke screen for 12 seconds. Mobs inside lose track of you.')),
    ('flashbang', ('Flashbang', 'FLASHBANG', T('forge:dusts/glowstone'), 3.0,
                   TX.pal('#111418', '#2a3038', '#3e4650', '#5a6470', '#808a96', a='#5a5f66', A='#9aa1aa', B='#d0d6dc', extra={'x': '#101010'}),
                   'Blinds and stuns everything that can see the flash.')),
    ('cryo_grenade', ('Cryo Grenade', 'CRYO', I('minecraft:packed_ice'), 5.0,
                      TX.pal('#06121c', '#14365a', '#2a5e8e', '#5a9ac8', '#a8dcf5', a='#5a5f66', A='#9aa1aa', B='#d0d6dc', extra={'x': '#e8fbff'}),
                      'Flash-freezes everything within 5 blocks: frozen solid, slowed and weakened for 6 seconds.')),
    ('mana_grenade', ('Mana Grenade', 'MANA', I('dusklegion:mana_crystal'), 8.0,
                      TX.pal('#06121e', '#123a5a', '#1f6a96', '#3fa6d8', '#9ae6ff', a='#5a5f66', A='#9aa1aa', B='#d0d6dc', extra={'x': '#e6fbff'}),
                      'Dusk Legion\'s mana crystals round a charge: a burst of raw mana tears at everything hostile within 5 blocks '
                      '(gate creatures most), slows and marks it, and mends you a little. Made from mana crystals.')),
    ('shock_grenade', ('Shock Grenade', 'SHOCK', I('minecraft:lightning_rod'), 4.5,
                       TX.pal('#0c0c18', '#22264a', '#3a4270', '#5a64a0', '#8a96d0', a='#5a5f66', A='#9aa1aa', B='#d0d6dc', extra={'x': '#ffe45a'}),
                       'An electric burst: chain lightning to everything within 5 blocks (more if wet) and a 3-second stun.')),
])
GRENADE_PRICE = {}
GUIDE_GRENADES = []
for gid_, (gname, kind, filler, fcost, gpal, gdesc) in GRENADES.items():
    sprite = {'FRAG': 'frag', 'FLASHBANG': 'flashbang'}.get(kind, 'can')
    item(gid_, gname, rarity='UNCOMMON', desc=gdesc, stack=16, tex=(lambda k=sprite, p=gpal: TX.grenade(k).render(p)),
         java=f'new GrenadeItem(PROPS, GrenadeItem.Kind.{kind})')
    shaped(f'grenades/{gid_}', [' N ', 'SXS', ' S '], {'N': T('forge:nuggets/iron'), 'S': GS, 'X': filler}, result(m(gid_), 2))
    machine(f'{gid_}', LOADER, [(GS, 1), (filler, 2), (T('forge:nuggets/iron'), 1)], result(m(gid_), 4), 60)
    cost = (3 * c(m('gun_steel_sheet')) + fcost + c('forge:nuggets/iron')) / 2
    setcost(m(gid_), cost)
    GRENADE_PRICE[gid_] = round(cost * 1.25, 2)
    GUIDE_GRENADES.append((gname, gdesc, cost, (c(m('gun_steel_sheet')) + 2 * fcost + c('forge:nuggets/iron')) / 4))
LANG[f'entity.{MODID}.grenade'] = 'Grenade'
LANG.update({
    'tooltip.tacztycoon.part_slot': 'Gun part: %s', 'tooltip.tacztycoon.slot.barrel': 'Barrel',
    'tooltip.tacztycoon.slot.receiver': 'Receiver', 'tooltip.tacztycoon.slot.trigger': 'Trigger',
    'tooltip.tacztycoon.part_apply': 'Fit it to a TaCZ gun in an anvil. One part per slot; same metal stacks the trait.',
    'tooltip.tacztycoon.tinkered_header': 'Tinkered parts:', 'tooltip.tacztycoon.tinkered_line': '%s: %s',
    'tooltip.tacztycoon.bullet_resistance': 'Bullet resistance: %s%%', 'tooltip.tacztycoon.blast_resistance': 'Blast resistance: %s%%',
    'tooltip.tacztycoon.night_vision': 'Night vision while worn',
    'tooltip.tacztycoon.grenade_throw': 'Right-click to throw, sneak to lob. Fuse: %s s',
})

# =====================================================================
# 10g2. FIRE SUPPORT AND NIGHT OPERATIONS (support/, nightops/): bought from the Shopkeeper
# =====================================================================
SUPPORT_ITEMS = OrderedDict([
    # item id: (name, grenade kind, palette, description, shop price, rank)
    ('airstrike_marker', ('Airstrike Marker', 'AIRSTRIKE',
                          TX.pal('#1a0606', '#4a0e0c', '#7a1a14', '#a8281e', '#d84a3a', a='#5a5f66', A='#9aa1aa', B='#d0d6dc', extra={'x': '#f0e0d0'}),
                          'Throw it where you want the bombs. It pops red smoke, and about five seconds later an attack jet makes one '
                          'bombing run through it, along the line from you to the smoke.', 2800, 3)),
    ('artillery_marker', ('Artillery Marker', 'ARTILLERY',
                          TX.pal('#1c0c02', '#4e2406', '#80400c', '#b0621a', '#e08a30', a='#5a5f66', A='#9aa1aa', B='#d0d6dc', extra={'x': '#1a1a1a'}),
                          'Throw it and an artillery battery drops a dozen shells within 9 blocks of its orange smoke over the next '
                          'ten seconds.', 1500, 2)),
    ('supply_flare', ('Supply Drop Flare', 'SUPPLY',
                      TX.pal('#061406', '#0e3a10', '#1a6a1e', '#2ea036', '#5ad862', a='#5a5f66', A='#9aa1aa', B='#d0d6dc', extra={'x': '#f0f0e0'}),
                      'Throw it and a supply crate parachutes down onto its green smoke: ammunition, food, grenades and a few defences.',
                      900, 1)),
])
for _sid, (_sn, _sk, _sp, _sd, _spr, _srk) in SUPPORT_ITEMS.items():
    item(_sid, _sn, rarity='RARE', desc=_sd, stack=4, tex=(lambda p=_sp: TX.grenade('can').render(p)),
         java=f'new GrenadeItem(PROPS, GrenadeItem.Kind.{_sk})')
item('uav_uplink', 'UAV Uplink', rarity='RARE', stack=4,
     desc='Puts a recon drone over you: every hostile around you glows through walls for half a minute. One use.',
     tex=lambda: WL.uav_uplink(), java='new com.tacztycoon.support.UavUplinkItem(PROPS)')
item('tactical_flashlight', 'Tactical Flashlight', rarity='UNCOMMON', stack=1,
     desc='Right-click to switch it on. It really lights up whatever it points at, up to 32 blocks away, from either hand: '
          'keep it in your off hand and your gun in the other.',
     tex=lambda: WL.tactical_flashlight(False), java='new com.tacztycoon.nightops.FlashlightItem(PROPS)')
shaped('gear/tactical_flashlight', ['GI ', 'IRI', ' IB'], {'G': T('forge:dusts/glowstone'), 'I': T('forge:ingots/iron'),
                                                          'R': T('forge:dusts/redstone'), 'B': I('minecraft:stone_button')},
       result(m('tactical_flashlight')))
LANG.update({
    'entity.tacztycoon.strike_jet': 'Attack Jet', 'entity.tacztycoon.strike_bomb': 'Bomb',
    'support.tacztycoon.callsign': 'Hilltop',
    'support.tacztycoon.airstrike_inbound': 'Red smoke, I see it. Warthog inbound, bombs in about five seconds. Stay clear of the smoke.',
    'support.tacztycoon.airstrike_run': 'Warthog in hot. Bombs away!',
    'support.tacztycoon.artillery_inbound': 'Orange smoke, I see it. Firing for effect: a dozen rounds, splash in five seconds.',
    'support.tacztycoon.supply_inbound': 'Green smoke, I see it. Supply crate coming down on your smoke.',
    'support.tacztycoon.uav_online': 'UAV overhead: %s hostiles marked within %s blocks.',
    'support.tacztycoon.cooldown': 'Fire support is busy. Try again in %s s.',
    'support.tacztycoon.disabled': 'Fire support is switched off on this server.',
    'tooltip.tacztycoon.uav_uplink': 'Marks hostiles within %s blocks for %s s.',
    'tooltip.tacztycoon.flashlight_on': 'On', 'tooltip.tacztycoon.flashlight_off': 'Off',
    'nightops.tacztycoon.fog_start': 'Dead Fog rolling in. Visibility near zero, and they walk in it. Stay inside.',
    'nightops.tacztycoon.fog_end': 'The fog is lifting.',
    'mastery.tacztycoon.rank.0': 'Bronze', 'mastery.tacztycoon.rank.1': 'Silver', 'mastery.tacztycoon.rank.2': 'Gold',
    'mastery.tacztycoon.rank.3': 'Diamond',
    'mastery.tacztycoon.tooltip': 'Mastery: %s (%s kills)', 'mastery.tacztycoon.tooltip_none': 'Kills: %s',
    'mastery.tacztycoon.next': 'Next: %s at %s kills',
    'mastery.tacztycoon.bonus': '+%s%% damage with this gun',
    'mastery.tacztycoon.ranked_up': 'Your %s reached %s mastery: %s kills.',
    'key.tacztycoon.nvg': 'Night vision overlay',
})

# =====================================================================
# 10h. CHLOROPHYTE: a living jungle metal with its own ore, smeltery fluid and gun parts
# =====================================================================
CHLORO = TX.CHLORO_PALETTE
CHLORO_FLUID = 'forge:molten_chlorophyte'
item('raw_chlorophyte', 'Raw Chlorophyte', rarity='RARE',
     desc='Living ore from deep under the jungle. Smelt it, or get 2 ingots per piece in an Arms Foundry.',
     tex=lambda: TX.raw_chunk().render(CHLORO))
item('chlorophyte_ingot', 'Chlorophyte Ingot', rarity='RARE', desc='A bar of living metal. Makes Chlorophyte gun parts.',
     tex=lambda: TX.from_rows(TX.INGOT_ROWS, gem=True).render(CHLORO))
item('chlorophyte_nugget', 'Chlorophyte Nugget', rarity='RARE', tex=lambda: TX.nugget().render(CHLORO))
item('molten_chlorophyte_bucket', 'Molten Chlorophyte Bucket', rarity='RARE', stack=1, tex=lambda: TX.bucket('#0f5a22', '#4fd060'),
     java='new BucketItem(ModFluids.MOLTEN_CHLOROPHYTE, PROPS.craftRemainder(Items.BUCKET))')
LANG['block.tacztycoon.chlorophyte_ore'] = 'Chlorophyte Ore'
LANG['block.tacztycoon.chlorophyte_ore.desc'] = 'Found deep under jungles. Below y=32 it slowly grows into nearby mud and moss blocks.'
LANG['block.tacztycoon.deepslate_chlorophyte_ore'] = 'Deepslate Chlorophyte Ore'
LANG['block.tacztycoon.deepslate_chlorophyte_ore.desc'] = LANG['block.tacztycoon.chlorophyte_ore.desc']
LANG['block.tacztycoon.chlorophyte_block'] = 'Block of Chlorophyte'
LANG['block.tacztycoon.molten_chlorophyte'] = 'Molten Chlorophyte'
LANG['fluid.tacztycoon.molten_chlorophyte'] = 'Molten Chlorophyte'
RAW, INGOT, NUGGET = m('raw_chlorophyte'), m('chlorophyte_ingot'), m('chlorophyte_nugget')
ORES = [m('chlorophyte_ore'), m('deepslate_chlorophyte_ore')]
setcost(RAW, 25.0)
setcost(INGOT, 30.0)
for src in [RAW] + ORES:
    short = src.split(':')[1]
    cooking(f'chlorophyte/{short}_smelting', 'smelting', I(src), INGOT, xp=1.0)
    cooking(f'chlorophyte/{short}_blasting', 'blasting', I(src), INGOT, xp=1.0, time=100)
shapeless('chlorophyte/ingot_from_nuggets', [I(NUGGET)] * 9, result(INGOT))
shapeless('chlorophyte/nuggets_from_ingot', [I(INGOT)], result(NUGGET, 9))
shapeless('chlorophyte/block_from_ingots', [I(INGOT)] * 9, result(m('chlorophyte_block')))
shapeless('chlorophyte/ingots_from_block', [I(m('chlorophyte_block'))], result(INGOT, 9))
machine('chlorophyte_ingot', F, [(I(RAW), 1)], result(INGOT, 2), 120,
        guide=('Chlorophyte Ingot', 'Raw Chlorophyte', '2 (a furnace gives 1)'))
for ore, rock in zip(ORES, ['minecraft:cobblestone', 'minecraft:cobbled_deepslate']):
    short = ore.split(':')[1]
    create_proc(f'chlorophyte/{short}_crushing', 'crushing', [I(ore)],
                [result(RAW), OrderedDict([('item', RAW), ('chance', 0.75)]),
                 OrderedDict([('item', 'create:experience_nugget'), ('chance', 0.75)]), OrderedDict([('item', rock), ('chance', 0.12)])],
                time=250)
    mek(f'chlorophyte/{short}_enriching', OrderedDict([('type', 'mekanism:enriching'), ('input', {'ingredient': I(ore)}),
                                                     ('output', result(RAW, 2))]))
    add_recipe(f'immersiveengineering/crusher/{short}', OrderedDict([
        ('type', f'{IE}:crusher'), ('energy', 6000), ('input', I(ore)), ('result', result(RAW, 2)), ('secondaries', [])]))
    add_recipe(f'tconstruct/melting/{short}', OrderedDict([
        ('type', f'{TIC}:melting'), ('ingredient', I(ore)), ('result', OrderedDict([('amount', 180), ('tag', CHLORO_FLUID)])),
        ('temperature', 1000), ('time', 120)]))
for it, amt in [(RAW, 90), (INGOT, 90), (NUGGET, 10), (m('chlorophyte_block'), 810)]:
    add_recipe(f'tconstruct/melting/{it.split(":")[1]}', OrderedDict([
        ('type', f'{TIC}:melting'), ('ingredient', I(it)), ('result', OrderedDict([('amount', amt), ('tag', CHLORO_FLUID)])),
        ('temperature', 1000), ('time', max(20, amt * 2 // 3))]))
for shape, amt, res in [('ingot', 90, INGOT), ('nugget', 10, NUGGET)]:
    for use in ('multi_use', 'single_use'):
        obj = OrderedDict([('type', f'{TIC}:casting_table'), ('cast', T(f'{TIC}:casts/{use}/{shape}'))])
        if use == 'single_use':
            obj['cast_consumed'] = True
        obj.update([('cooling_time', 60 if shape == 'ingot' else 20), ('fluid', OrderedDict([('amount', amt), ('tag', CHLORO_FLUID)])),
                    ('result', res)])
        add_recipe(f'tconstruct/casting/chlorophyte_{shape}_{use}', obj)
add_recipe('tconstruct/casting/chlorophyte_block', OrderedDict([
    ('type', f'{TIC}:casting_basin'), ('cooling_time', 180), ('fluid', OrderedDict([('amount', 810), ('tag', CHLORO_FLUID)])),
    ('result', m('chlorophyte_block'))]))
# Chlorophyte gun parts: smeltery casting (with Tinkers) or Arms Fabricator (always)
LANG[f'material.{MODID}.chlorophyte'] = 'Chlorophyte'
LANG[f'trait.{MODID}.chlorophyte'] = "Jungle's Wrath"
CHLORO_TRAIT = ('Hits burst into poison spores (up to 2.5 blocks wide) and jungle vines slow the target. +10% damage per level '
                'inside jungle biomes, and holding the gun in open daylight heals you 1 HP every 4 seconds per level (Photosynthesis).')
LANG[f'trait.{MODID}.chlorophyte.desc'] = CHLORO_TRAIT
GUIDE_TRAITS.append(('Chlorophyte', "Jungle's Wrath", CHLORO_TRAIT))
for slot, (slabel, cast, mb, std, sprite) in PART_SLOTS.items():
    pid = f'chlorophyte_gun_{slot}'
    item(pid, f'Chlorophyte Gun {slabel}', rarity='EPIC', stack=16, tex=(lambda f=sprite: f().render(CHLORO)),
         java=f'new TinkeredPartItem(PROPS, "chlorophyte", "{slot}")')
    add_recipe(f'tconstruct/casting/parts/{pid}', OrderedDict([
        ('type', f'{TIC}:casting_table'), ('cast', I(m(cast))), ('cooling_time', 40 + mb // 3),
        ('fluid', OrderedDict([('amount', mb), ('tag', CHLORO_FLUID)])), ('result', m(pid))]))
    add_recipe(f'tconstruct/melting/parts/{pid}', OrderedDict([
        ('type', f'{TIC}:melting'), ('ingredient', I(m(pid))), ('result', OrderedDict([('amount', mb), ('tag', CHLORO_FLUID)])),
        ('temperature', 1000), ('time', 40 + mb // 3)]))
    machine(f'tinkered_parts/{pid}', FAB, [(I(m(std)), 1), (I(INGOT), mb // 90)], result(m(pid)), 200, 60)

# =====================================================================
# 10i. GUNSMITH BENCH: swap the parts of a finished gun
# =====================================================================
shaped('business/gunsmith_bench', ['GTG', 'WWW', 'I I'],
       {'G': GS, 'T': I('minecraft:smithing_table'), 'W': T('minecraft:planks'), 'I': T('forge:ingots/iron')},
       result(m('gunsmith_bench')))
LANG.update({
    'block.tacztycoon.gunsmith_bench': 'Gunsmith Bench',
    'block.tacztycoon.gunsmith_bench.desc': 'Swap the parts of a finished gun: put the gun and a new part in, take the upgraded gun out. The old part comes back to you.',
    'gui.tacztycoon.bench.gun': 'Gun', 'gui.tacztycoon.bench.part': 'Part',
    'gui.tacztycoon.bench.hint': 'Fit a receiver, barrel, trigger or stock',
    'gui.tacztycoon.bench.empty': 'Place a gun to see its parts',
    'gui.tacztycoon.bench.quality': 'Quality: %s (%s dmg)', 'gui.tacztycoon.bench.value': 'Sells for %s',
    'gui.tacztycoon.bench.preview': 'Preview of the upgraded gun',
    'tooltip.tacztycoon.quality': 'Quality: %s (%s damage)',
    'tooltip.tacztycoon.slot.stock': 'Stock',
    'quality.tacztycoon.scrap': 'Scrap', 'quality.tacztycoon.standard': 'Standard',
    'quality.tacztycoon.military': 'Military-Grade', 'quality.tacztycoon.elite': 'Elite',
    'item.tacztycoon.blueprint.desc': 'One blueprint per gun, never used up. In an Arms Fabricator, add any receiver, barrel, '
                                      'trigger group (and stock): the parts decide how good the gun is and what it sells for.',
    'item.tacztycoon.blueprint.legendary_desc': 'Arms Fabricator: this blueprint + the base gun + a Legendary Core + the signature item.',
    'tooltip.tacztycoon.part_apply': 'Build it into a gun in the Arms Fabricator, or fit it to a finished gun at a Gunsmith Bench.',
})

# =====================================================================
# 10j. ELEMENTAL GUN PARTS: blaze, cryo, storm, soul, ender - Arms Fabricator, no other mod needed
# =====================================================================
ELEM_UNITS = {'barrel': 2, 'receiver': 3, 'trigger': 1}
ELEM_PART_PRICE = {}
for el, (ename, trait, tdesc, epal, _col, (cat_item, cat_n), extra) in ELEMENTS.items():
    LANG[f'material.{MODID}.{el}'] = ename
    LANG[f'trait.{MODID}.{el}'] = trait
    LANG[f'trait.{MODID}.{el}.desc'] = tdesc
    GUIDE_TRAITS.append((ename, trait, tdesc))
    ppal = TPAL(*epal)
    for slot, (slabel, cast, mb, std, sprite) in PART_SLOTS.items():
        pid = f'{el}_gun_{slot}'
        units = ELEM_UNITS[slot]
        item(pid, f'{ename} Gun {slabel}', rarity='EPIC', stack=16, tex=(lambda f=sprite, p=ppal: f().render(p)),
             java=f'new TinkeredPartItem(PROPS, "{el}", "{slot}")')
        ins = [(I(m(std)), 1), (I(cat_item), cat_n * units)]
        cost = c(m(std)) + SIG_COST.get(cat_item, 5.0) * cat_n * units
        if extra:
            ins.append((I(extra[0]), extra[1] * units))
            cost += 2.0 * extra[1] * units
        machine(f'elemental_parts/{pid}', FAB, ins, result(m(pid)), 240, 80)
        setcost(m(pid), cost)
        ELEM_PART_PRICE[pid] = round(cost * 1.2, 2)
LANG['tooltip.tacztycoon.built_in'] = 'Built-in element: %s %s'

# =====================================================================
# 10k. CASH: found in structures, right-click to bank it
# =====================================================================
CASH = OrderedDict([('cash_bundle', ('Bundle of Cash', 10000, 'UNCOMMON')), ('cash_brick', ('Brick of Cash', 100000, 'RARE'))])
for cid, (cname, cents, rar) in CASH.items():
    item(cid, cname, rarity=rar, tex=(lambda k=cid: TX.cash(k == 'cash_brick').render(TX.CASH_PALETTE)),
         java=f'new CashItem(PROPS, {cents}L)')
LANG.update({
    'tooltip.tacztycoon.cash_value': 'Worth %s', 'tooltip.tacztycoon.cash_use': 'Right-click to bank it (sneak: the whole stack).',
    'message.tacztycoon.cash_deposited': 'Banked %s',
    'message.tacztycoon.keys_moved': 'Some key bindings shared a key with a key you fight with, so they were moved (Options > Controls to change them):',
    'message.tacztycoon.key_moved': '  %s: %s is now %s (it clashed with %s)',
    'message.tacztycoon.horde_no_sleep': 'You cannot sleep tonight: the horde is coming.',
    'message.tacztycoon.hardcore.dead': 'You died. In Last Stand there is only one life: you can still watch as a spectator.',
    'message.tacztycoon.hardcore.back': 'This world is no longer Hardcore: you are back in Survival at the world spawn.',
    'screen.tacztycoon.hardcore_only': 'Last Stand: Hardcore only - one life',
})

# =====================================================================
# 10l. DRAFTING TABLE: draw any blueprint from paper, blue dye and a few materials (no gun needed)
# =====================================================================
BLUE = T('forge:dyes/blue')
PAPER = I('minecraft:paper')
DRAFT_COST = {
    'scrap': [(PAPER, 4), (BLUE, 1), (T('forge:ingots/iron'), 2)],
    'standard': [(PAPER, 6), (BLUE, 1), (I(m('gun_steel_ingot')), 2)],
    'military': [(PAPER, 8), (BLUE, 2), (PS, 2), (T('forge:ingots/gold'), 1)],
    'elite': [(PAPER, 8), (BLUE, 2), (AS, 2), (T('forge:gems/diamond'), 1)],
}
DRAFT_CATEGORIES = ['scrap', 'standard', 'military', 'elite', 'arms', 'elemental', 'legendary']
DRAFTS = []


def drafting(path, category, sort, inputs, gun_id, tier=0):
    assert 1 <= len(inputs) <= 5, path
    obj = OrderedDict([('type', f'{MODID}:drafting'), ('category', category), ('sort', sort), ('inputs', [])])
    for ing, n in inputs:
        e = OrderedDict([('ingredient', ing)])
        if n != 1:
            e['count'] = n
        obj['inputs'].append(e)
    obj['result'] = result(m('blueprint'), 1, blueprint_nbt(gun_id, tier))
    add_recipe(f'drafting/{path}', obj)
    DRAFTS.append((category, gun_id))


_sort = {k: i * 1000 for i, k in enumerate(DRAFT_CATEGORIES)}
for gid, tier, _pattern in GUNS:
    drafting(f'{tier}/{gid}', tier, _sort[tier] + TIER_NUM[tier] * 0 + len(DRAFTS), DRAFT_COST[tier], f'tacz:{gid}')
for A_ in TYCOON_ARMS + ELEMENTAL_ARMS:
    cat = 'elemental' if 'element' in A_ else 'arms'
    drafting(f'{cat}/{A_["id"]}', cat, _sort[cat] + TIER_NUM[A_['tier']] * 100 + len(DRAFTS),
             DRAFT_COST[A_['tier']] + [(I(A_['sig'][0]), 1)], f'{CUSTOM_NS}:{A_["id"]}')
for L_ in LEGENDARY:
    extra_item, extra_n = L_['extra']
    drafting(f'legendary/{L_["id"]}', 'legendary', _sort['legendary'] + len(DRAFTS),
             [(PAPER, 8), (BLUE, 2), (I(m('legendary_core')), 1), (I(extra_item), extra_n)], f'{CUSTOM_NS}:{L_["id"]}', 5)
shaped('business/drafting_table', ['DPD', 'WCW', 'W W'],
       {'D': BLUE, 'P': PAPER, 'W': T('minecraft:planks'), 'C': I('minecraft:crafting_table')}, result(m('drafting_table')))
LANG.update({
    'block.tacztycoon.drafting_table': 'Drafting Table',
    'block.tacztycoon.drafting_table.desc': 'Draw the blueprint for any gun from paper, blue dye and a few materials - no gun needed. '
                                            'Pick it from the list; the cost comes out of your inventory.',
    'gui.tacztycoon.drafting.search': 'Search...', 'gui.tacztycoon.drafting.none': 'No blueprints match.',
    'gui.tacztycoon.drafting.title': '%s - %s', 'gui.tacztycoon.drafting.results': 'Search: %s found',
    'gui.tacztycoon.drafting.needs': 'Needs (you have):', 'gui.tacztycoon.drafting.click': 'Click to draw this blueprint',
    'gui.tacztycoon.drafting.missing': 'Missing materials',
    'gui.tacztycoon.drafting.category.scrap': 'Scrap guns', 'gui.tacztycoon.drafting.category.standard': 'Standard guns',
    'gui.tacztycoon.drafting.category.military': 'Military-Grade guns', 'gui.tacztycoon.drafting.category.elite': 'Elite guns',
    'gui.tacztycoon.drafting.category.arms': 'Tycoon Arms', 'gui.tacztycoon.drafting.category.elemental': 'Elemental Arms',
    'gui.tacztycoon.drafting.category.legendary': 'Legendary weapons',
    'gui.tacztycoon.bench.parts': 'PARTS', 'gui.tacztycoon.bench.traits': 'TRAITS',
})

# =====================================================================
# 10m. STRUCTURES: abandoned arms-trade sites with loot (templates and worldgen in tools/structures.py)
# =====================================================================
STRUCTURES = ST.STRUCTURES
LOOT_TABLES = OrderedDict()
TIER_GUNS = {t: [f'tacz:{g}' for g, tt, _p in GUNS if tt == t] for t in TIERS}
ARMS_GUNS = {t: [f'{CUSTOM_NS}:{a["id"]}' for a in TYCOON_ARMS if a['tier'] == t] for t in TIERS}
ELEM_GUNS = {el: [f'{CUSTOM_NS}:{a["id"]}' for a in ELEMENTAL_ARMS if a['element'][0] == el] for el in ELEMENTS}
LEGEND_GUNS = [f'{CUSTOM_NS}:{L_["id"]}' for L_ in LEGENDARY]


def _count(n):
    return n if isinstance(n, int) else OrderedDict([('type', 'minecraft:uniform'), ('min', n[0]), ('max', n[1])])


def lt_item(name, weight=1, count=None, nbt=None, fns=None):
    e = OrderedDict([('type', 'minecraft:item'), ('name', name), ('weight', weight)])
    f = []
    if count is not None and count != 1:
        f.append(OrderedDict([('function', 'minecraft:set_count'), ('count', _count(count))]))
    if nbt:
        f.append(OrderedDict([('function', 'minecraft:set_nbt'), ('tag', nbt)]))
    f += fns or []
    if f:
        e['functions'] = f
    return e


def lt_bp(guns, weight=1, legendary=False):
    return lt_item(m('blueprint'), weight, fns=[OrderedDict([('function', f'{MODID}:random_blueprint'), ('guns', guns),
                                                              ('legendary', legendary)])])


def lt_ammo(aid, weight, count):
    return lt_item('tacz:ammo', weight, count, ammo_nbt(aid))


def lt_empty(weight):
    return OrderedDict([('type', 'minecraft:empty'), ('weight', weight)])


def lt_pool(rolls, entries):
    return OrderedDict([('rolls', _count(rolls)), ('bonus_rolls', 0), ('entries', entries)])


def loot(name, *pools):
    LOOT_TABLES[f'chests/{name}'] = OrderedDict([('type', 'minecraft:chest'), ('pools', list(pools))])


def parts(tier, weight=3, count=(1, 2)):
    return [lt_item(m(f'{tier}_{p_}'), weight, count) for p_ in ('receiver', 'barrel', 'trigger_group', 'stock')]


def elem_parts(el, weight=2):
    return [lt_item(m(f'{el}_gun_{s_}'), weight) for s_ in ('barrel', 'receiver', 'trigger')]


VAULT_MAP = lt_item('minecraft:map', 1, fns=[
    OrderedDict([('function', 'minecraft:exploration_map'), ('destination', f'{MODID}:on_vault_maps'), ('decoration', 'red_x'),
                 ('zoom', 1), ('search_radius', 50), ('skip_existing_chunks', False)]),
    OrderedDict([('function', 'minecraft:set_name'), ('name', OrderedDict([('translate', 'item.tacztycoon.vault_map')]))])])
LANG['item.tacztycoon.vault_map'] = 'Vault Map'
CASH_BUNDLE, CASH_BRICK = m('cash_bundle'), m('cash_brick')

loot('gun_shop',
     lt_pool((1, 2), [lt_bp(TIER_GUNS['scrap'], 6), lt_bp(TIER_GUNS['standard'], 4), lt_bp(ARMS_GUNS['scrap'] + ARMS_GUNS['standard'], 1)]),
     lt_pool((2, 4), parts('scrap', 4) + parts('standard', 2) + [lt_item(m('gun_steel_ingot'), 4, (2, 6)), lt_item(m('recoil_spring'), 3, (1, 4)),
                                                                lt_item('minecraft:paper', 2, (3, 8)), lt_item(m('frag_grenade'), 1, (1, 2))]),
     lt_pool((1, 3), [lt_ammo('9mm', 4, (12, 40)), lt_ammo('45acp', 3, (12, 30)), lt_ammo('12g', 2, (6, 18))]),
     lt_pool(1, [lt_item(CASH_BUNDLE, 3, (1, 3)), lt_empty(2)]))
loot('gun_shop_crate',
     lt_pool((2, 4), [lt_ammo('9mm', 3, (8, 24)), lt_ammo('45acp', 2, (8, 20)), lt_item('minecraft:gunpowder', 3, (2, 8)),
                      lt_item(m('pistol_casings'), 2, (8, 24)), lt_item(m('scrap_barrel'), 1), lt_item('minecraft:iron_nugget', 2, (3, 12))]))
loot('military_bunker',
     lt_pool((1, 3), [lt_bp(TIER_GUNS['standard'], 5), lt_bp(TIER_GUNS['military'], 4), lt_bp(ARMS_GUNS['standard'] + ARMS_GUNS['military'], 2)]),
     lt_pool((2, 4), parts('standard', 3) + parts('military', 3) + [lt_item(m('polymer_sheet'), 3, (2, 6)),
                                                                   lt_item(m('optic_lens'), 2, (1, 3))]),
     lt_pool((0, 2), [lt_item(m(f'tactical_{p_}'), 1) for p_ in ('helmet', 'vest', 'leggings', 'boots')] + [lt_empty(3)]),
     lt_pool(1, [VAULT_MAP, lt_empty(2)]),
     lt_pool(1, [lt_item(CASH_BUNDLE, 4, (2, 5)), lt_item(CASH_BRICK, 1), lt_empty(2)]))
loot('military_armory',
     lt_pool((2, 4), [lt_item(m('frag_grenade'), 4, (1, 4)), lt_item(m('smoke_grenade'), 3, (1, 3)), lt_item(m('flashbang'), 2, (1, 2)),
                      lt_item(m('shock_grenade'), 1, (1, 2)), lt_ammo('556x45', 4, (20, 60)), lt_ammo('762x39', 3, (20, 50)),
                      lt_ammo('308', 2, (10, 30))]),
     lt_pool(1, [lt_bp(TIER_GUNS['military'], 2), lt_item(m('overclock_chip'), 1), lt_item(m('efficiency_chip'), 1), lt_empty(4)]))
loot('ammo_crate',
     lt_pool((2, 4), [lt_ammo('9mm', 3, (16, 48)), lt_ammo('45acp', 2, (16, 40)), lt_ammo('12g', 2, (8, 24)),
                      lt_ammo('556x45', 3, (16, 48)), lt_ammo('762x39', 2, (16, 40)), lt_ammo('308', 1, (8, 24)),
                      lt_item('minecraft:gunpowder', 2, (4, 12)), lt_item(m('smokeless_powder'), 1, (4, 12))]))
loot('smuggler_camp',
     lt_pool((1, 3), [lt_bp(TIER_GUNS['military'], 4), lt_bp(ARMS_GUNS['military'] + ARMS_GUNS['standard'], 3),
                      lt_bp(ELEM_GUNS['storm'] + ELEM_GUNS['soul'], 1)]),
     lt_pool((2, 4), parts('military', 3) + [lt_item(m('raw_chlorophyte'), 4, (2, 6)), lt_item(m('chlorophyte_ingot'), 2, (1, 3))]
             + [lt_item(m(f'chlorophyte_gun_{s_}'), 1) for s_ in ('barrel', 'receiver', 'trigger')]),
     lt_pool((1, 2), [lt_ammo('556x45', 3, (16, 40)), lt_ammo('762x39', 3, (16, 40)), lt_item('minecraft:emerald', 1, (2, 6))]),
     lt_pool(1, [lt_item(CASH_BUNDLE, 4, (3, 8)), lt_item(CASH_BRICK, 1), lt_empty(1)]))
loot('nether_forge',
     lt_pool((1, 3), [lt_bp(ELEM_GUNS['blaze'], 6), lt_bp(ELEM_GUNS['soul'], 2), lt_bp(sum(ELEM_GUNS.values(), []), 2)]),
     lt_pool((2, 3), elem_parts('blaze', 4) + elem_parts('soul', 1) + [lt_item(m('incendiary_grenade'), 3, (2, 4)),
                                                                     lt_item(m('nitro_propellant'), 2, (4, 12))]),
     lt_pool(1, [lt_item(m('legendary_core'), 1), lt_item('minecraft:netherite_scrap', 2), lt_item(CASH_BRICK, 2), lt_empty(6)]),
     lt_pool(1, [lt_item(CASH_BUNDLE, 3, (2, 6)), lt_item('minecraft:gold_ingot', 2, (3, 9))]))
loot('nether_forge_supplies',
     lt_pool((2, 4), [lt_item('minecraft:blaze_rod', 3, (1, 4)), lt_item('minecraft:magma_cream', 3, (2, 6)),
                      lt_item('minecraft:blaze_powder', 3, (2, 8)), lt_item('minecraft:gunpowder', 2, (4, 12)),
                      lt_item('minecraft:gold_nugget', 2, (6, 18))]))
loot('frozen_outpost',
     lt_pool((1, 2), [lt_bp(ELEM_GUNS['cryo'], 6), lt_bp(TIER_GUNS['military'], 3), lt_bp(ELEM_GUNS['storm'], 1)]),
     lt_pool((2, 3), elem_parts('cryo', 4) + parts('military', 1) + [lt_item(m('cryo_grenade'), 3, (2, 4)),
                                                                   lt_item('minecraft:blue_ice', 2, (1, 4))]),
     lt_pool(1, [lt_item(CASH_BUNDLE, 3, (2, 5)), lt_empty(1)]))
loot('arms_vault',
     lt_pool(1, [lt_bp(LEGEND_GUNS, 1, True), lt_bp(TIER_GUNS['elite'], 4)]),
     lt_pool((1, 2), [lt_bp(TIER_GUNS['elite'], 3), lt_bp(ARMS_GUNS['elite'], 2), lt_bp(ELEM_GUNS['ender'] + ELEM_GUNS['cryo'], 1)]),
     lt_pool(1, [lt_item(m('legendary_core'), 1), lt_empty(3)]),
     lt_pool((2, 3), [lt_item(CASH_BRICK, 2, (1, 2)), lt_item(CASH_BUNDLE, 3, (3, 8)), lt_item('minecraft:diamond', 2, (2, 5))]))
loot('arms_vault_armory',
     lt_pool((2, 4), parts('elite', 3) + elem_parts('ender', 1) + [lt_item(m('tactical_alloy_sheet'), 3, (2, 6)),
                                                                  lt_item(m('overclock_chip'), 1, (1, 2))]),
     lt_pool((0, 1), [lt_item(m(f'heavy_tactical_{p_}'), 1) for p_ in ('helmet', 'vest', 'leggings', 'boots')] + [lt_empty(2)]),
     lt_pool(1, [lt_item('minecraft:enchanted_book', 1, nbt=book_nbt(e_, 2)) for e_ in ('firepower', 'lifesteal', 'executioner')]
             + [lt_empty(2)]))

# =====================================================================
# 10l. MULTIBLOCKS, THE GUNSMITH WRENCH AND THE FIELD MANUAL (Java: multiblock/, item/GunsmithWrenchItem, client/screen/ManualScreen)
# =====================================================================
MULTIBLOCK_INFO = OrderedDict([
    # id: (name, base machine, parallel, speed, energy share)
    ('industrial_foundry', ('Industrial Arms Foundry', 'arms_foundry', 4, 2.0, 0.8)),
    ('precision_lathe', ('Precision Lathe Array', 'rifling_lathe', 4, 2.0, 0.8)),
    ('ammunition_plant', ('Ammunition Plant', 'cartridge_loader', 8, 2.0, 0.75)),
    ('assembly_line', ('Gun Assembly Line', 'arms_fabricator', 2, 3.0, 0.8)),
])
for _mb, (_n, _base, _par, _spd, _en) in MULTIBLOCK_INFO.items():
    LANG[f'block.tacztycoon.{_mb}'] = _n
    LANG[f'block.tacztycoon.{_mb}.desc'] = (f'Formed multiblock: runs {MACHINE_INFO[_base][0]} recipes {_par} at a time, '
                                           f'{_spd:g}x as fast, {round(_en * 100)}% energy per craft, 2M FE buffer.')
LANG.update({
    'block.tacztycoon.gunmetal_casing': 'Gunmetal Casing',
    'block.tacztycoon.gunmetal_casing.desc': 'Structural block for Tycoon multiblocks (20 per machine).',
    'block.tacztycoon.arms_machinery': 'Arms Machinery',
    'block.tacztycoon.arms_machinery.desc': 'Goes on the four sides of a multiblock\'s middle layer. Once formed these are the item ports.',
    'block.tacztycoon.power_coil': 'Power Coil',
    'block.tacztycoon.power_coil.desc': 'Top and bottom centre of a multiblock. Once formed these take FE.',
    'block.tacztycoon.multiblock_part': 'Multiblock Part',
    'item.tacztycoon.gunsmith_wrench': 'Gunsmith Wrench',
    'item.tacztycoon.gunsmith_wrench.line1': 'Hit the middle Arms Machinery of a finished frame to form a multiblock.',
    'item.tacztycoon.gunsmith_wrench.line2': 'Hit a formed multiblock for its status and which ports are where.',
    'item.tacztycoon.gunsmith_wrench.line3': 'Turns Tycoon machines; sneak-use to pick one up (contents drop).',
    'item.tacztycoon.gunsmith_wrench.line4': 'Crafting tool: ingot + wrench = sheet (wears the wrench a little).',
    'item.tacztycoon.tycoon_tablet': 'Tycoon Tablet',
    'item.tacztycoon.tycoon_tablet.desc': 'Your money, income, machines, turrets and orders, from anywhere. Warns you when something stops.',
    'item.tacztycoon.tycoon_tablet.alerts_on': 'Alerts: on (bell in the tablet)',
    'item.tacztycoon.tycoon_tablet.alerts_off': 'Alerts: off (bell in the tablet)',
    'item.tacztycoon.tycoon_manual': 'Tycoon Field Manual',
    'item.tacztycoon.tycoon_manual.desc': 'Everything about the Tycoon Edition: money, machines, multiblocks, guns, enemies.',
    'gui.tacztycoon.manual.contents': 'Contents',
    'gui.tacztycoon.manual.layer_top': 'Top', 'gui.tacztycoon.manual.layer_middle': 'Middle',
    'gui.tacztycoon.manual.layer_bottom': 'Bottom',
    'gui.tacztycoon.manual.front': 'Wrench any side\'s middle block',
    'gui.tacztycoon.machine.working_batch': 'Working x%s (%s/t)',
    'message.tacztycoon.multiblock.side': 'Hit the side of the middle Arms Machinery block, not its top.',
    'message.tacztycoon.multiblock.no_machine': 'No Tycoon machine behind this block: the middle of the frame must be an Arms '
                                                'Foundry, Rifling Lathe, Cartridge Loader or Arms Fabricator.',
    'message.tacztycoon.multiblock.missing': 'Needs %s at %s %s %s',
    'message.tacztycoon.multiblock.formed': '%s upgraded into a multiblock!',
    'message.tacztycoon.multiblock.info': '%s: %s crafts at a time, %s%% speed, %s%% energy per craft, %s / %s. This block: %s',
    'message.tacztycoon.multiblock.port_items': 'item port (insert ingredients, pull products)',
    'message.tacztycoon.multiblock.port_energy': 'power port (FE in)',
    'message.tacztycoon.multiblock.port_none': 'casing (no port)',
})
GM_ = I(m('gun_steel_ingot'))
GSS_ = I(m('gun_steel_sheet'))
shaped('multiblock/gunmetal_casing', ['GSG', 'S S', 'GSG'], {'G': GM_, 'S': GSS_}, result(m('gunmetal_casing'), 4))
shaped('multiblock/arms_machinery', ['SCS', 'CFC', 'SCS'],
       {'S': GSS_, 'C': I('create:cogwheel'), 'F': I(m('machine_frame'))}, result(m('arms_machinery'), 2))
shaped('multiblock/power_coil', ['CCC', 'CRC', 'SSS'],
       {'C': T('forge:ingots/copper'), 'R': T('forge:storage_blocks/redstone'), 'S': GSS_}, result(m('power_coil')))
shaped('tools/gunsmith_wrench', [' GG', ' IG', 'I  '], {'G': GM_, 'I': T('forge:ingots/iron')}, result(m('gunsmith_wrench')))
shapeless('tools/tycoon_manual', [I('minecraft:book'), T('forge:ingots/iron')], result(m('tycoon_manual')))
shaped('tools/tycoon_tablet', ['SPS', 'SRS', 'SGS'],
       {'S': GSS_, 'P': T('forge:glass_panes'), 'R': T('forge:dusts/redstone'), 'G': T('forge:ingots/gold')}, result(m('tycoon_tablet')))
# the wrench as a hammer: ingot -> sheet by hand
WRENCH_ = I(m('gunsmith_wrench'))
shapeless('tools/wrench_gun_steel_sheet', [WRENCH_, GM_], result(m('gun_steel_sheet')))
shapeless('tools/wrench_tactical_alloy_sheet', [WRENCH_, I(m('tactical_alloy_ingot'))], result(m('tactical_alloy_sheet')))
shapeless('tools/wrench_iron_sheet', [WRENCH_, T('forge:ingots/iron')], result('create:iron_sheet'))
shapeless('tools/wrench_copper_sheet', [WRENCH_, T('forge:ingots/copper')], result('create:copper_sheet'))
shapeless('tools/wrench_brass_sheet', [WRENCH_, T('forge:ingots/brass')], result('create:brass_sheet'))
shapeless('tools/wrench_golden_sheet', [WRENCH_, T('forge:ingots/gold')], result('create:golden_sheet'))

# =====================================================================
# 10m. ARMED UNDEAD AND ZOMBIE WAVES (entities in entity/enemy, waves in wave/WaveManager)
# =====================================================================
ENEMIES = OrderedDict([
    # id: (name, egg colours, what it carries, where it spawns, bounty)
    ('gunner_zombie', ('Gunner Zombie', 'Pistols, SMGs and shotguns (Scrap and Standard)', 'Overworld at night', 15)),
    ('soldier_zombie', ('Zombie Soldier', 'Assault rifles in tactical armour; better aim', 'Overworld at night from day 3', 25)),
    ('juggernaut', ('Juggernaut', 'LMGs and auto shotguns, heavy helmet and vest, 70 health, shrugs off knockback', 'Overworld at night from day 8', 60)),
    ('blaze_trooper', ('Blaze Trooper', 'Blaze Elemental Arms; fireproof, sets you alight', 'The Nether', 35)),
    ('frost_raider', ('Frost Raider', 'Glacier, Avalanche and marksman rifles; chills and slows you', 'Snowy biomes from day 3', 35)),
    ('warlord', ('Warlord', 'Minigun or a Legendary; 200 health, boss bar, calls reinforcements', 'Last wave of a horde', 500)),
    ('shock_trooper', ('Shock Trooper', 'Storm guns; hits stun, and every few seconds it arcs lightning into everyone near its target',
                       'Overworld at night from day 10; hordes from the 2nd horde night', 45)),
    ('soul_reaper', ('Soul Reaper', 'Soulreaver and marksman rifles from long range; hits wither and heal it, fades from sight when hurt',
                     'The Nether, and the Overworld from day 12; hordes from the 3rd horde night', 50)),
    ('demolisher', ('Demolisher', 'Mini-boss: 95 health, auto shotguns and a grenade (frag, shock or cryo) every few seconds',
                    'Overworld at night from day 15; hordes from the 5th horde night', 120)),
    ('riot_guard', ('Riot Guard', 'Advances behind a riot shield with an SMG or shotgun: shots from the front do less than a third. Flank it, or use explosives',
                    'Overworld at night from day 8; hordes from the 2nd horde night', 55)),
    ('field_medic', ('Field Medic', 'A pistol and a medical pack: keeps back and heals the most wounded of the dead near it every few seconds. Shoot it first',
                     'Overworld at night from day 6; hordes from the 2nd horde night', 40)),
    ('commissar', ('Commissar', 'An officer with a hand cannon or rifle: the dead near it move faster and hit harder; when it falls they falter',
                   'Overworld at night from day 12; hordes from the 3rd horde night', 150)),
    ('overlord', ('Overlord', 'Boss: 360 health, minigun or heavy Legendary, grenade barrages, elite reinforcements, a shield when wounded',
                  'Last wave of late horde nights (day 55+) and of 7+ wave hordes', 1500)),
])
for eid, (ename, *_r) in ENEMIES.items():
    LANG[f'entity.tacztycoon.{eid}'] = ename
    LANG[f'item.tacztycoon.{eid}_spawn_egg'] = f'{ename} Spawn Egg'

item('war_horn', 'War Horn', rarity='RARE', stack=16, java='new WarHornItem(PROPS)',
     desc='Blow it to call %s waves of armed undead down on you and anyone nearby. The last wave brings a Warlord. Survive for cash and loot.',
     tex=lambda: TX.war_horn().render(TX.WAR_HORN_PALETTE))
LANG.update({
    'message.tacztycoon.horde_warning': 'Tonight is a horde night. The dead are armed. Dig in.',
    'message.tacztycoon.horde_night': 'Horde night! %s waves of armed undead are coming.',
    'message.tacztycoon.wave_begin': 'The War Horn sounds: %s waves of armed undead are coming.',
    'message.tacztycoon.wave_title': 'Wave %s/%s',
    'message.tacztycoon.wave_bar': 'Horde: wave %s/%s (%s left)',
    'message.tacztycoon.wave_break': 'Wave %s/%s is coming...',
    'message.tacztycoon.wave_cleared': 'Wave %s/%s cleared! +%s',
    'message.tacztycoon.wave_victory': 'Victory! You held off all %s waves.',
    'message.tacztycoon.wave_failed': 'The horde overran you at wave %s/%s.',
    'message.tacztycoon.wave_stopped': 'The horde has been called off.',
    'message.tacztycoon.boss_arrives': '%s has joined the fight!',
    'message.tacztycoon.enemy_bounty': '%s bounty: %s',
    'message.tacztycoon.api_bounty': 'Bounty paid: %s (%s)',
    'message.tacztycoon.legion_bounty': 'Your legion takes a %s: %s',
    'message.tacztycoon.no_sleep_horde': "You can't sleep on a horde night.",
    'message.tacztycoon.war_horn_survival': 'The horde only answers players in Survival or Adventure.',
    'message.tacztycoon.war_horn_busy': "You're already fighting a horde.",
    'command.tacztycoon.wave_started': 'Called a %s-wave horde on %s',
    'command.tacztycoon.wave_busy': '%s is already fighting a horde',
    'command.tacztycoon.wave_stopped': 'Stopped %s horde(s)',
    'command.tacztycoon.wave_status': '%s horde(s) active',
    'command.tacztycoon.wave_status_line': ' - wave %s/%s, %s enemies left',
})


def lt_entity(eid, *pools):
    LOOT_TABLES[f'entities/{eid}'] = OrderedDict([('type', 'minecraft:entity'), ('pools', list(pools))])


def looting(n=(0, 1)):
    return OrderedDict([('function', 'minecraft:looting_enchant'), ('count', _count(n))])


def chance(p, per_looting=0.01):
    return [OrderedDict([('condition', 'minecraft:killed_by_player')]),
            OrderedDict([('condition', 'minecraft:random_chance_with_looting'), ('chance', p), ('looting_multiplier', per_looting)])]


def lt_pool_if(entries, conds, rolls=1):
    p_ = lt_pool(rolls, entries)
    p_['conditions'] = conds
    return p_


FLESH = lt_pool(1, [lt_item('minecraft:rotten_flesh', 3, (0, 2), fns=[looting()]), lt_item('minecraft:gunpowder', 2, (1, 2), fns=[looting()]),
                    lt_item('minecraft:iron_nugget', 1, (1, 4))])
lt_entity('gunner_zombie', FLESH,
          lt_pool_if([lt_item(m('scrap_receiver'), 1), lt_item(m('scrap_barrel'), 1), lt_item(m('recoil_spring'), 2)], chance(0.06)),
          lt_pool_if([lt_bp(TIER_GUNS['scrap'] + TIER_GUNS['standard'], 1)], chance(0.01)))
lt_entity('soldier_zombie', FLESH,
          lt_pool_if(parts('standard', 2, 1) + parts('military', 1, 1) + [lt_item(m('frag_grenade'), 2)], chance(0.08)),
          lt_pool_if([lt_bp(TIER_GUNS['military'] + ARMS_GUNS['military'], 1)], chance(0.02)))
lt_entity('juggernaut', FLESH,
          lt_pool_if(parts('military', 2, 1) + parts('elite', 1, 1) + [lt_item(m('tactical_alloy_ingot'), 2, (1, 2))], chance(0.3)),
          lt_pool_if([lt_bp(TIER_GUNS['elite'] + ARMS_GUNS['elite'], 1)], chance(0.05)),
          lt_pool_if([lt_item(CASH_BUNDLE, 1, (1, 3))], chance(0.5)))
lt_entity('blaze_trooper', FLESH,
          lt_pool(1, [lt_item('minecraft:blaze_powder', 1, (0, 2), fns=[looting()])]),
          lt_pool_if(elem_parts('blaze'), chance(0.06)),
          lt_pool_if([lt_bp(ELEM_GUNS['blaze'], 1)], chance(0.02)))
lt_entity('frost_raider', FLESH,
          lt_pool(1, [lt_item('minecraft:packed_ice', 1, (0, 2), fns=[looting()]), lt_item('minecraft:snowball', 1, (1, 4))]),
          lt_pool_if(elem_parts('cryo'), chance(0.06)),
          lt_pool_if([lt_bp(ELEM_GUNS['cryo'], 1)], chance(0.02)))
lt_entity('shock_trooper', FLESH,
          lt_pool(1, [lt_item('minecraft:redstone', 1, (1, 3), fns=[looting()]), lt_item('minecraft:copper_ingot', 1, (1, 2))]),
          lt_pool_if(elem_parts('storm'), chance(0.08)),
          lt_pool_if([lt_bp(ELEM_GUNS['storm'], 1)], chance(0.03)))
lt_entity('soul_reaper', FLESH,
          lt_pool(1, [lt_item('minecraft:soul_sand', 1, (0, 2), fns=[looting()]), lt_item('minecraft:bone', 1, (1, 3))]),
          lt_pool_if(elem_parts('soul'), chance(0.08)),
          lt_pool_if([lt_bp(ELEM_GUNS['soul'], 1)], chance(0.03)))
lt_entity('riot_guard', FLESH,
          lt_pool(1, [lt_item('minecraft:iron_ingot', 2, (1, 2), fns=[looting()]), lt_item(m('armour_plate'), 1)]),
          lt_pool_if(parts('military', 2, 1), chance(0.2)),
          lt_pool_if([lt_item('minecraft:shield', 1)], chance(0.08)))
lt_entity('field_medic', FLESH,
          lt_pool(1, [lt_item('minecraft:golden_apple', 1), lt_item('minecraft:glistering_melon_slice', 3, (1, 2)),
                      lt_item('minecraft:honey_bottle', 3), lt_item('minecraft:paper', 2, (1, 3))]),
          lt_pool_if([lt_item('minecraft:golden_apple', 1)], chance(0.15)))
lt_entity('commissar', FLESH,
          lt_pool(1, [lt_item(CASH_BUNDLE, 1, (1, 2))]),
          lt_pool_if(parts('military', 2, 1) + [lt_item(m('intel_dossier'), 1)], chance(0.5)),
          lt_pool_if([lt_bp(TIER_GUNS['military'] + ARMS_GUNS['military'], 1)], chance(0.12)))
lt_entity('demolisher', FLESH,
          lt_pool((1, 3), [lt_item(m('frag_grenade'), 3), lt_item(m('shock_grenade'), 2), lt_item(m('cryo_grenade'), 2),
                           lt_item(m('incendiary_grenade'), 2)]),
          lt_pool_if(parts('elite', 2, 1) + [lt_item(m('tactical_alloy_ingot'), 2, (2, 4))], chance(0.5)),
          lt_pool_if([lt_bp(TIER_GUNS['elite'] + ARMS_GUNS['elite'], 1)], chance(0.1)),
          lt_pool(1, [lt_item(CASH_BUNDLE, 1, (1, 3))]))
lt_entity('overlord',
          lt_pool(1, [lt_bp(LEGEND_GUNS, 1, True)]),
          lt_pool((2, 3), [lt_item(m(f'heavy_tactical_{p_}'), 1) for p_ in ('helmet', 'vest', 'leggings', 'boots')]
                  + [lt_item(m('legendary_core'), 2), lt_item(m('overclock_chip'), 2, (2, 4))]),
          lt_pool(1, [lt_item(CASH_BRICK, 1, (3, 6))]),
          lt_pool(1, [lt_item(m('war_horn'), 1, (1, 2))]))
lt_entity('warlord',
          lt_pool(1, [lt_bp(LEGEND_GUNS, 1, True), lt_bp(TIER_GUNS['elite'] + ARMS_GUNS['elite'], 3)]),
          lt_pool((1, 2), [lt_item(m(f'heavy_tactical_{p_}'), 1) for p_ in ('helmet', 'vest', 'leggings', 'boots')]
                  + [lt_item(m('legendary_core'), 1), lt_item(m('overclock_chip'), 2, (1, 2))]),
          lt_pool(1, [lt_item(CASH_BRICK, 1, (1, 3))]))
# what every player gets for seeing a whole horde through (rolled once per two waves)
LOOT_TABLES['gameplay/horde_reward'] = OrderedDict([('type', 'minecraft:gift'), ('pools', [
    lt_pool(1, [lt_bp(TIER_GUNS['military'], 4), lt_bp(TIER_GUNS['elite'], 2), lt_bp(ARMS_GUNS['military'] + ARMS_GUNS['elite'], 2),
                lt_bp(sum(ELEM_GUNS.values(), []), 2), lt_bp(LEGEND_GUNS, 1, True)]),
    lt_pool((1, 2), [lt_ammo('556x45', 3, (30, 60)), lt_ammo('762x39', 2, (30, 60)), lt_ammo('9mm', 2, (30, 60)), lt_ammo('12g', 2, (12, 24)),
                     lt_item(m('frag_grenade'), 2, (2, 4)), lt_item(m('shock_grenade'), 1, (1, 3))]),
    lt_pool(1, [lt_item(CASH_BUNDLE, 4, (2, 5)), lt_item(CASH_BRICK, 1)]),
    lt_pool(1, [lt_item(m('war_horn'), 1), lt_item(m('legendary_core'), 1), lt_empty(8)]),
])])

# =====================================================================
# 10o. OPERATION LAST STAND: intel, the Evac Codes, the Evac Beacon, the final siege and the helicopter out
# (Java: finale/, client/finale/, client/EvacScreen; the helicopter model is in tools/vehicle_models.py)
# =====================================================================
INTEL_STORY = [
    'Field report, day 3. The dead that rose here carry our rifles. Not scavenged ones: new, oiled, with full magazines.',
    'Supply log, Depot 9. Forty crates of rifles signed out at 0300 by a quartermaster who died two weeks earlier.',
    'Radio intercept. The bodies do not wander. They form up. Somebody taught them to march in columns.',
    'Medical note. Every armed corpse we opened had the same steel tag under the skin, stamped with a lot number.',
    'Lot number traced: an arms plant that closed before the outbreak. Its furnaces are still burning.',
    'Satellite pass. Lights at the plant every seventh night. Convoys leave before dawn. That is where the hordes come from.',
    'Interrogation, captured Warlord. It did not speak. Its radio did, in a voice reading coordinates: our own bases.',
    'Command order. No relief force is coming by road. Every road is watched.',
    'Command order. One airframe is left. It flies only to a landing zone marked by an Evac Beacon, and only at first light.',
    'Engineering note. The beacon needs our best hardware. Assume the dead will hear it the moment it is switched on.',
    'Command order. Whoever lights the beacon must hold the landing zone from dusk until dawn. Everything will come.',
    'Last entry. If you are reading all of this, you know enough. Build the beacon. Hold the line. Go home.',
]
for _i, _t in enumerate(INTEL_STORY):
    LANG[f'intel.tacztycoon.{_i}'] = _t
LANG.update({
    'intel.tacztycoon.header': 'Intel %s of %s',
    'item.tacztycoon.intel_dossier': 'Intel Dossier',
    'item.tacztycoon.intel_dossier.desc': 'Papers the armed undead carried. Warlords, Overlords, demolishers and bunkers have them.',
    'item.tacztycoon.intel_dossier.use': 'Use to read it. Eight make the Evac Codes.',
    'item.tacztycoon.evac_codes': 'Evac Codes',
    'item.tacztycoon.evac_codes.desc': 'Pieced together from intel: the frequency of the last helicopter. Goes into an Evac Beacon.',
    'block.tacztycoon.evac_beacon': 'Evac Beacon',
    'block.tacztycoon.evac_beacon.desc': 'Operation Last Stand. Use it (twice, to confirm) under open sky to call the final siege: '
                                         'hold this spot from dusk until dawn and a helicopter flies you out.',
    'item.tacztycoon.last_stand_medal': 'Last Stand Medal',
    'item.tacztycoon.last_stand_medal.desc': 'Awarded for holding the landing zone until dawn. You made it out.',
    'entity.tacztycoon.evac_helicopter': 'Evac Helicopter',
    'message.tacztycoon.finale.disabled': 'Operation Last Stand is switched off on this server.',
    'message.tacztycoon.finale.overworld': 'The helicopter only flies in the Overworld.',
    'message.tacztycoon.finale.running': 'The final siege is already under way.',
    'message.tacztycoon.finale.inbound': 'The helicopter is already on its way.',
    'message.tacztycoon.finale.sky': 'The helicopter needs open sky above the beacon to land.',
    'message.tacztycoon.finale.confirm': 'This calls the final siege: night falls, %2$s waves come for this spot, and the helicopter '
                                         'lands here at dawn. It costs %1$s. Use the beacon again within 10 seconds to begin.',
    'message.tacztycoon.finale.money': 'You need %s to call the helicopter.',
    'message.tacztycoon.finale.title': 'FINAL SIEGE',
    'message.tacztycoon.finale.subtitle': 'Hold the landing zone until dawn',
    'message.tacztycoon.finale.started': '%s lit the Evac Beacon at %s %s %s. Everything is coming. Hold the landing zone until dawn.',
    'message.tacztycoon.finale.waves': 'Operation Last Stand: %s waves. Stay within 64 blocks of the beacon.',
    'message.tacztycoon.finale.takes_over': 'The final siege takes over this horde.',
    'message.tacztycoon.finale.dawn': 'Dawn. The dead pull back from the landing zone.',
    'message.tacztycoon.finale.held': 'The landing zone held. The helicopter is inbound: get to the beacon.',
    'message.tacztycoon.finale.evac_title': 'EVAC INBOUND',
    'message.tacztycoon.finale.evac_subtitle': 'Get to the landing zone',
    'message.tacztycoon.finale.lost': 'The landing zone fell. The beacon burned out and the helicopter turned back.',
    'message.tacztycoon.finale.landed': 'The helicopter is down. Get in: use it, or stand by the doors.',
    'message.tacztycoon.finale.aboard': 'Aboard. Hold on.',
    'message.tacztycoon.finale.takeoff': 'Wheels up.',
    'message.tacztycoon.finale.leaving': 'The helicopter could not wait any longer.',
    'message.tacztycoon.finale.evacuated': '%s was evacuated. Operation Last Stand: complete.',
    'message.tacztycoon.finale.endless': 'Endless mode: the hordes keep coming, and horde bounties now pay %s%% more.',
    'message.tacztycoon.finale.missed': 'The helicopter left empty. Build another beacon to try again.',
    'message.tacztycoon.finale.no_sleep': 'Nobody sleeps through the final siege.',
    'hud.tacztycoon.siege': 'FINAL SIEGE \u2014 HOLD THE LANDING ZONE',
    'hud.tacztycoon.siege_dawn': 'Dawn in %s',
    'hud.tacztycoon.evac': 'EVAC INBOUND',
    'hud.tacztycoon.evac_go': 'Get to the helicopter',
    'hud.tacztycoon.lz': 'LZ %s m %s',
    'credits.tacztycoon.title': 'EVACUATED',
    'credits.tacztycoon.subtitle': 'Operation Last Stand: complete',
    'credits.tacztycoon.days': 'Days survived',
    'credits.tacztycoon.hordes': 'Horde nights survived',
    'credits.tacztycoon.kills': 'Armed undead killed',
    'credits.tacztycoon.bosses': 'Warlords and Overlords killed',
    'credits.tacztycoon.vehicles': 'Zombie vehicles wrecked',
    'credits.tacztycoon.money': 'Money earned',
    'credits.tacztycoon.time': 'Time played',
    'credits.tacztycoon.endless': 'Endless mode: the hordes keep coming, and every horde now pays double.',
    'credits.tacztycoon.built_with': 'Built with',
    'credits.tacztycoon.thanks': 'Thank you for playing.',
    'credits.tacztycoon.back': 'Back to the world',
})
shapeless('finale/evac_codes', [I(m('intel_dossier'))] * 8 + [I('minecraft:paper')], result(m('evac_codes')))
shaped('finale/evac_beacon', ['PLP', 'FEF', 'SBS'],
       {'P': I(m('armour_plate')), 'L': I(m('legendary_core')), 'F': I(m('fire_control_computer')), 'E': I(m('evac_codes')),
        'S': I(m('tactical_alloy_sheet')), 'B': I('minecraft:beacon')},
       result(m('evac_beacon')))
# intel on the bosses and heavy kinds, and in the bunkers, armouries and vaults
LOOT_TABLES['entities/warlord']['pools'].append(lt_pool((1, 2), [lt_item(m('intel_dossier'), 1)]))
LOOT_TABLES['entities/overlord']['pools'].append(lt_pool((3, 4), [lt_item(m('intel_dossier'), 1)]))
LOOT_TABLES['entities/demolisher']['pools'].append(lt_pool_if([lt_item(m('intel_dossier'), 1)], chance(0.15)))
LOOT_TABLES['entities/juggernaut']['pools'].append(lt_pool_if([lt_item(m('intel_dossier'), 1)], chance(0.05)))
for _chest, _p in [('military_bunker', 0.5), ('military_armory', 0.6), ('arms_vault', 0.8), ('arms_vault_armory', 0.5),
                   ('frozen_outpost', 0.4), ('smuggler_camp', 0.3), ('nether_forge', 0.3)]:
    _pool = lt_pool(1, [lt_item(m('intel_dossier'), 1, (1, 2))])
    _pool['conditions'] = [OrderedDict([('condition', 'minecraft:random_chance'), ('chance', _p)])]
    LOOT_TABLES[f'chests/{_chest}']['pools'].append(_pool)

# =====================================================================
# 10n. ARMOURED VEHICLES: technical, utility truck, APC and battle tank (Java: vehicle/, client/vehicle/; models from
# tools/vehicle_models.py, exported by tools/build_vehicles.py; item icons rendered by tools/vehicle_icons.py)
# =====================================================================
import vehicle_icons as VI  # noqa: E402

BAY = 'vehicle_bay'
VEHICLES = OrderedDict([
    # id: (name, rarity, shop price, rank, description)
    ('technical', ('Technical', 'UNCOMMON', 12000, 1,
                   'A pickup with a heavy machine gun bolted in the bed. Fast and cheap, but the crew sit in the open. '
                   'Armour 150. Seats a driver, a gunner and one more.')),
    ('utility_truck', ('Utility Truck', 'RARE', 30000, 2,
                       'An armoured 4x4 with a ring-mounted heavy machine gun. Stops rifle fire; the gunner sticks out of the roof. '
                       'Armour 240. Seats 5.')),
    ('apc', ('APC', 'RARE', 70000, 3,
             'An 8-wheeled armoured personnel carrier with a 30 mm autocannon and a coaxial MG. Swims across rivers. '
             'Armour 480. Seats a driver, a gunner and six in the back.')),
    ('battle_tank', ('Battle Tank', 'EPIC', 150000, 4,
                     'A main battle tank: a 120 mm cannon, a coaxial MG and a commander\'s heavy MG. Bullets barely scratch it. '
                     'Armour 900. Seats a driver, a gunner and a commander.')),
])
VEHICLE_PRICE = {}
for vid_, (vname, vrar, _vp, _vr, vdesc) in VEHICLES.items():
    item(f'{vid_}_kit', f'{vname} Kit', rarity=vrar, stack=1, desc=vdesc, tex=(lambda v=vid_: VI.kit_icon(v)),
         java=f'new com.tacztycoon.vehicle.VehicleKitItem(PROPS, com.tacztycoon.vehicle.VehicleType.{vid_.upper()})')
    LANG[f'entity.tacztycoon.{vid_}'] = vname
LANG[f'entity.tacztycoon.vehicle_shell'] = 'Shell'

VEHICLE_PARTS = OrderedDict([
    ('armour_plate', ('Armour Plate', 'UNCOMMON', 'Bolted-on steel armour for vehicles.')),
    ('diesel_engine', ('Diesel Engine', 'UNCOMMON', 'Six cylinders and a turbo. Every vehicle needs one; the tank needs two.')),
    ('track_assembly', ('Track Assembly', 'RARE', 'A run of track shoes with a drive sprocket. A tank takes two.')),
    ('offroad_wheel', ('Off-Road Wheel', 'COMMON', 'A big knobbly tyre on a steel rim.')),
    ('turret_ring', ('Turret Ring', 'UNCOMMON', 'The geared bearing a turret turns on.')),
    ('tank_cannon', ('Tank Cannon', 'EPIC', 'A 120 mm smoothbore gun with its breech and recoil system.')),
    ('autocannon', ('Autocannon', 'RARE', 'A belt-fed 30 mm cannon for an APC turret.')),
    ('heavy_mg', ('Heavy Machine Gun', 'UNCOMMON', 'A .50 calibre machine gun for vehicle mounts.')),
    ('fire_control_computer', ('Fire Control Computer', 'RARE', 'Rangefinder, sight and ballistic computer for turreted vehicles.')),
])
for pid_, (pname, prar, pdesc) in VEHICLE_PARTS.items():
    item(pid_, pname, rarity=prar, desc=pdesc, stack=16 if pid_ in ('tank_cannon', 'autocannon', 'diesel_engine') else 64,
         tex=(lambda p=pid_: VI.part_icon(p)))
VEHICLE_SUPPLIES = OrderedDict([
    ('tank_shell', ('Tank Shell', 'UNCOMMON', 16, 'Main-gun ammunition: right-click a tank with it to load (sneak: the whole stack). '
                                                'Explodes on impact; does extra damage to vehicles.')),
    ('autocannon_rounds', ('Autocannon Rounds', 'UNCOMMON', 64, '10 rounds of 30 mm for an APC. Right-click the APC to load.')),
    ('hmg_belt', ('Heavy MG Belt', 'COMMON', 64, '50 rounds for any vehicle machine gun. Right-click the vehicle to load.')),
    ('vehicle_repair_kit', ('Vehicle Repair Kit', 'UNCOMMON', 16, 'Right-click a vehicle to repair a quarter of its armour.')),
    ('fuel_canister', ('Fuel Canister', 'COMMON', 16, 'A jerry can of fuel: right-click a vehicle to refuel it (1000). '
                                                    'Diesel, gasoline and biodiesel buckets from other mods work too.')),
])
for sid_, (sname, srar, sstack, sdesc) in VEHICLE_SUPPLIES.items():
    item(sid_, sname, rarity=srar, desc=sdesc, stack=sstack, tex=(lambda p=sid_: VI.part_icon(p)))

# parts: Arms Fabricator (Create and Mekanism give cheaper routes)
IRON_BLOCK = T('forge:storage_blocks/iron')
setcost('minecraft:piston', 10.0)
setcost('forge:storage_blocks/iron', 9 * c('forge:ingots/iron'))
setcost('minecraft:smithing_table', 14.0)
setcost('minecraft:anvil', 190.0)
setcost('minecraft:chain', 8.0)
setcost('minecraft:dried_kelp_block', 4.5)
setcost('forge:dyes/black', 1.0)
setcost('forge:glass_panes', 0.4)
setcost('minecraft:blast_furnace', 40.0)
setcost('minecraft:comparator', 12.0)
setcost('minecraft:observer', 8.0)
setcost('create:fluid_tank', 10.0)
setcost(m('military_barrel'), COST.get(m('military_barrel'), 90.0))
VPART_RECIPES = [
    # (item, count, inputs, time, energy/tick, extra conditions)
    ('armour_plate', 1, [(GS, 4), (T('forge:obsidian'), 1), (T('forge:ingots/iron'), 2)], 160, 80),
    ('armour_plate', 2, [(T('forge:ingots/steel'), 6), (T('forge:obsidian'), 1), (GS, 2)], 160, 80),
    ('diesel_engine', 1, [(IRON_BLOCK, 1), (GS, 4), (I('minecraft:piston'), 2), (T('forge:dusts/redstone'), 4),
                          (I('minecraft:blast_furnace'), 1)], 300, 100),
    ('diesel_engine', 1, [(PM, 1), (GS, 3), (I('create:fluid_tank'), 1), (I('minecraft:piston'), 2)], 240, 80),
    ('track_assembly', 1, [(GS, 3), (I('minecraft:chain'), 6), (T('forge:ingots/iron'), 4), (I('minecraft:dried_kelp_block'), 2)], 240, 80),
    ('offroad_wheel', 2, [(I('minecraft:dried_kelp_block'), 3), (T('forge:ingots/iron'), 2), (T('forge:dyes/black'), 1)], 100, 40),
    ('turret_ring', 1, [(IRON_BLOCK, 1), (GS, 4), (T('forge:dusts/redstone'), 2)], 200, 80),
    ('tank_cannon', 1, [(I(m('military_barrel')), 2), (AS, 4), (IRON_BLOCK, 1)], 400, 140),
    ('autocannon', 1, [(I(m('military_barrel')), 1), (I(m('military_receiver')), 1), (GS, 4)], 300, 120),
    ('heavy_mg', 1, [(I(m('standard_barrel')), 2), (I(m('standard_receiver')), 1), (GS, 3)], 200, 80),
    ('fire_control_computer', 1, [(I(m('optic_lens')), 2), (T('forge:dusts/redstone'), 6), (T('forge:ingots/gold'), 2),
                                  (I('minecraft:comparator'), 1), (I('minecraft:observer'), 1)], 240, 100),
    ('fire_control_computer', 1, [(T('forge:circuits/advanced'), 2), (I(m('optic_lens')), 2), (T('forge:ingots/gold'), 1)], 200, 100),
]
_seen_vp = {}
for vp_, n_, ins_, time_, ept_ in VPART_RECIPES:
    k_ = _seen_vp.get(vp_, 0)
    _seen_vp[vp_] = k_ + 1
    conds_ = [tag_present('forge:ingots/steel')] if any(json.dumps(i[0]) == json.dumps(T('forge:ingots/steel')) for i in ins_) else None
    if any(json.dumps(i[0]) == json.dumps(T('forge:circuits/advanced')) for i in ins_):
        conds_ = [tag_present('forge:circuits/advanced')]
    machine(f'vehicles/{vp_}' + (f'_{k_ + 1}' if k_ else ''), FAB, ins_, result(m(vp_), n_), time_, ept_, conds_)
    if not k_:
        setcost(m(vp_), round(sum(c(i[0]['item'] if 'item' in i[0] else i[0]['tag']) * i[1] for i in ins_) / n_, 2))
# ammunition: Cartridge Loader
for am_, n_, ins_ in [
    ('tank_shell', 2, [(GS, 2), (T('forge:gunpowder'), 6), (T('forge:ingots/brass'), 1)]),
    ('autocannon_rounds', 2, [(T('forge:ingots/iron'), 2), (T('forge:gunpowder'), 3), (T('forge:ingots/brass'), 1)]),
    ('hmg_belt', 1, [(T('forge:nuggets/iron'), 8), (T('forge:gunpowder'), 2), (T('forge:ingots/copper'), 2)]),
]:
    machine(f'vehicles/{am_}', LOADER, ins_, result(m(am_), n_), 80, 30)
    setcost(m(am_), round(sum(c(i[0]['item'] if 'item' in i[0] else i[0]['tag']) * i[1] for i in ins_) / n_, 2))
shaped('vehicles/vehicle_repair_kit', ['SIS', 'IAI', 'SIS'], {'S': GS, 'I': T('forge:ingots/iron'), 'A': I(m('armour_plate'))},
       result(m('vehicle_repair_kit'), 2))
setcost(m('vehicle_repair_kit'), round((4 * c(m('gun_steel_sheet')) + 4 * c('forge:ingots/iron') + c(m('armour_plate'))) / 2, 2))
shaped('vehicles/fuel_canister', [' I ', 'IBI', 'III'], {'I': T('forge:ingots/iron'), 'B': T(f'{MODID}:fuel_buckets')},
       result(m('fuel_canister')))
shaped('vehicles/fuel_canister_from_coal', ['IBI', 'IKI', 'III'],
       {'I': T('forge:ingots/iron'), 'B': I('minecraft:blaze_powder'), 'K': I('minecraft:coal_block')}, result(m('fuel_canister')))
setcost(m('fuel_canister'), 7 * c('forge:ingots/iron') + 7.5 + 18)
shaped('business/vehicle_bay', ['ISI', 'AFA', 'ISI'],
       {'I': IRON_BLOCK, 'S': I('minecraft:smithing_table'), 'A': I('minecraft:anvil'), 'F': I(m('machine_frame'))},
       result(m('vehicle_bay')))
# kits: Vehicle Bay
P_ = lambda k: I(m(k))  # noqa: E731
KIT_RECIPES = OrderedDict([
    ('technical', ([(P_('offroad_wheel'), 4), (P_('diesel_engine'), 1), (P_('heavy_mg'), 1), (GS, 8), (T('forge:glass_panes'), 2),
                    (I('minecraft:chest'), 1)], 1200, 120)),
    ('utility_truck', ([(P_('offroad_wheel'), 4), (P_('diesel_engine'), 1), (P_('heavy_mg'), 1), (P_('armour_plate'), 4),
                        (P_('turret_ring'), 1), (GS, 8), (T('forge:glass_panes'), 4)], 2000, 140)),
    ('apc', ([(P_('offroad_wheel'), 8), (P_('diesel_engine'), 1), (P_('armour_plate'), 10), (P_('turret_ring'), 1),
              (P_('autocannon'), 1), (P_('fire_control_computer'), 1), (P_('heavy_mg'), 1)], 3200, 160)),
    ('battle_tank', ([(P_('track_assembly'), 2), (P_('diesel_engine'), 2), (P_('armour_plate'), 16), (P_('turret_ring'), 1),
                      (P_('tank_cannon'), 1), (P_('fire_control_computer'), 1), (P_('heavy_mg'), 2)], 4800, 200)),
])
setcost('minecraft:chest', 6.0)
GUIDE_VEHICLES = []
for vid_, (ins_, time_, ept_) in KIT_RECIPES.items():
    machine(f'vehicles/{vid_}_kit', BAY, ins_, result(m(f'{vid_}_kit')), time_, ept_)
    cost_ = round(sum(c(i[0]['item'] if 'item' in i[0] else i[0]['tag']) * i[1] for i in ins_), 2)
    setcost(m(f'{vid_}_kit'), cost_)
    VEHICLE_PRICE[f'{vid_}_kit'] = round(cost_ * 1.15, 2)
    GUIDE_VEHICLES.append((VEHICLES[vid_][0], cost_, VEHICLES[vid_][2], VEHICLES[vid_][3]))
for k_ in list(VEHICLE_PARTS) + list(VEHICLE_SUPPLIES):
    VEHICLE_PRICE[k_] = round(c(m(k_)) * 1.1, 2)
VEHICLE_TAGS = {
    'fuel_buckets': [{'id': i_, 'required': False} for i_ in [
        'createdieselgenerators:diesel_bucket', 'createdieselgenerators:gasoline_bucket', 'createdieselgenerators:biodiesel_bucket',
        'createdieselgenerators:ethanol_bucket', 'immersivepetroleum:diesel_bucket', 'immersivepetroleum:diesel_sulfur_bucket',
        'immersivepetroleum:gasoline_bucket', 'immersiveengineering:biodiesel_bucket', 'pneumaticcraft:diesel_bucket',
        'pneumaticcraft:gasoline_bucket', 'pneumaticcraft:biodiesel_bucket', 'pneumaticcraft:kerosene_bucket', 'ad_astra:fuel_bucket']],
    'vehicle_fuel': [f'#{MODID}:fuel_buckets', m('fuel_canister')],
}
LANG.update({
    'message.tacztycoon.vehicle_seat': 'Seat: %s',
    'message.tacztycoon.vehicle_no_ammo': 'Out of ammo: load %s',
    'message.tacztycoon.vehicle_full': 'The fuel tank is full',
    'message.tacztycoon.vehicle_fuel': 'Fuel: %s / %s',
    'message.tacztycoon.vehicle_repaired': 'Armour: %s / %s',
    'message.tacztycoon.vehicle_loaded': '%s: %s rounds',
    'message.tacztycoon.vehicle_no_room': 'No room to deploy it here',
    'vehicle.tacztycoon.seat.driver': 'Driver', 'vehicle.tacztycoon.seat.gunner': 'Gunner',
    'vehicle.tacztycoon.seat.commander': 'Commander', 'vehicle.tacztycoon.seat.passenger': 'Passenger',
    'vehicle.tacztycoon.weapon.cannon': '120 mm Cannon', 'vehicle.tacztycoon.weapon.coax': 'Coaxial MG',
    'vehicle.tacztycoon.weapon.cmg': "Commander's MG", 'vehicle.tacztycoon.weapon.hmg': 'Heavy MG',
    'vehicle.tacztycoon.weapon.autocannon': '30 mm Autocannon',
    'tooltip.tacztycoon.vehicle_state': 'Armour %s / %s, fuel %s / %s',
    'tooltip.tacztycoon.vehicle_deploy': 'Use on the ground to deploy. Sneak-use an empty hand on it to pack it up again.',
    'hud.tacztycoon.vehicle_armour': 'Armour %s / %s', 'hud.tacztycoon.vehicle_fuel': 'Fuel %s / %s',
    'hud.tacztycoon.vehicle_fuel_off': 'No fuel needed', 'hud.tacztycoon.vehicle_speed': '%s km/h',
    'hud.tacztycoon.vehicle_keys': '%s: switch seat   Shift: get out',
    'hud.tacztycoon.vehicle_zoom': 'Scroll: zoom the sight',
    'hud.tacztycoon.vehicle_ready': 'READY',
    'key.tacztycoon.switch_seat': 'Switch vehicle seat', 'key.categories.tacztycoon': 'TaCZ Tycoon',
    'message.tacztycoon.enemy_vehicle': 'A zombie %s joins the horde!',
    'message.tacztycoon.vehicle_bounty': 'Wrecked a zombie %s: +%s',
})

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
for aid_, p_ in [('raw_chlorophyte', 25.0), ('chlorophyte_ingot', 35.0), ('chlorophyte_nugget', 3.5), ('chlorophyte_block', 315.0)]:
    price_entries.append(OrderedDict([('item', m(aid_)), ('price', p_)]))
for aid_, p_ in list(ARMOR_PRICE.items()) + list(GRENADE_PRICE.items()) + list(ELEM_PART_PRICE.items()) + list(VEHICLE_PRICE.items()):
    price_entries.append(OrderedDict([('item', m(aid_)), ('price', p_)]))
price_entries.append(OrderedDict([('item', 'tacz:modern_kinetic_gun'), ('price', 50)]))
price_entries.append(OrderedDict([('item', 'tacz:ammo'), ('price', 0.25)]))
SELL_MARKUP = {'part': 1.1, 'material': 1.05}
NOT_SOLD = {'overclock_chip', 'efficiency_chip', 'machine_frame'}
for iid in ITEM_ORDER:
    if iid.startswith('incomplete_') or iid in NOT_SOLD or m(iid) not in COST:
        continue
    kind = 'part' if ITEMS[iid]['tier'] else 'material'
    price_entries.append(OrderedDict([('item', m(iid)), ('price', round(c(m(iid)) * SELL_MARKUP[kind], 2))]))

# =====================================================================
# 12. SHOP
# =====================================================================
def offer(itemid, count, price, rank=0, nbt=None, tacz_min=None, requires=None):
    o = OrderedDict([('item', itemid)])
    if requires:
        o['requires'] = requires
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
    offer(m('arms_dealer_contract'), 1, 150), offer(m('shopkeeper_contract'), 1, 150), offer(m('shipping_crate'), 1, 3000, 1),
])
SHOP['05_machines'] = ('machines', [
    offer(m('machine_frame'), 1, 350, 1), offer(m('combustion_generator'), 1, 650, 1), offer(m('arms_foundry'), 1, 2200, 1),
    offer(m('rifling_lathe'), 1, 2700, 1), offer(m('cartridge_loader'), 1, 2700, 1), offer(m('arms_fabricator'), 1, 6500, 2),
    offer(m('efficiency_chip'), 1, 1500, 2), offer(m('overclock_chip'), 1, 2000, 2), offer(m('legendary_core'), 1, 20000, 4),
    offer(m('vehicle_bay'), 1, 9000, 2),
])
SHOP['06_blueprints'] = ('blueprints', [
    offer(m('blueprint'), 1, (BLUEPRINT_PRICE[t][0] * (1 if g.startswith('tacz:') else 2)) if t != 'legendary' else 75000,
          BLUEPRINT_PRICE[t][1] if t != 'legendary' else 4, blueprint_nbt(g, n))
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
    offer('minecraft:netherite_scrap', 1, 900, 4), offer(m('raw_chlorophyte'), 4, 360, 3),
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
    offer(m('gunsmith_bench'), 1, 400, 1), offer(m('frag_grenade'), 4, 140, 1), offer(m('smoke_grenade'), 4, 100, 1), offer(m('flashbang'), 4, 140, 2),
    offer(m('incendiary_grenade'), 4, 160, 2), offer(m('cryo_grenade'), 4, 200, 2), offer(m('shock_grenade'), 4, 220, 2),
    offer(m('drafting_table'), 1, 250),
    offer(m('war_horn'), 1, 600, 1),
    offer(m('gunsmith_wrench'), 1, 120), offer(m('tycoon_manual'), 1, 15), offer(m('tycoon_tablet'), 1, 1500),
    offer(m('gunmetal_casing'), 4, 180, 2), offer(m('arms_machinery'), 1, 450, 2), offer(m('power_coil'), 1, 380, 2),
    offer(m('tactical_helmet'), 1, 150, 1), offer(m('tactical_vest'), 1, 250, 1), offer(m('tactical_leggings'), 1, 220, 1),
    offer(m('tactical_boots'), 1, 130, 1),
    offer(m('heavy_tactical_helmet'), 1, 1800, 3), offer(m('heavy_tactical_vest'), 1, 2600, 3),
    offer(m('heavy_tactical_leggings'), 1, 2200, 3), offer(m('heavy_tactical_boots'), 1, 1400, 3),
])
SHOP['35_immersive'] = ('immersive', [offer(f'{IE}:{i}', n, p_, r) for i, n, p_, r in [
    ('hammer', 1, 25, 0), ('coal_coke', 16, 48, 0), ('treated_wood_horizontal', 32, 48, 0), ('stick_treated', 16, 8, 0),
    ('cokebrick', 27, 135, 1), ('blastbrick', 27, 270, 1), ('light_engineering', 8, 240, 1), ('rs_engineering', 4, 160, 1),
    ('steel_scaffolding_standard', 16, 96, 1), ('component_iron', 8, 96, 1), ('wirecoil_copper', 8, 64, 1), ('capacitor_lv', 1, 80, 1),
    ('mold_bullet_casing', 1, 120, 1), ('mold_plate', 1, 120, 1), ('mold_rod', 1, 120, 1), ('mold_gear', 1, 120, 1), ('mold_wire', 1, 120, 1),
    ('heavy_engineering', 8, 480, 2), ('sheetmetal_steel', 8, 160, 2), ('component_steel', 8, 192, 2), ('ingot_steel', 16, 192, 2),
    ('thermoelectric_generator', 1, 200, 2), ('plate_duroplast', 8, 120, 2),
]])
SHOP['36_tinkers'] = ('tinkers', [offer(f'{TIC}:{i}', n, p_, r) for i, n, p_, r in [
    ('grout', 32, 32, 0), ('seared_brick', 64, 96, 0), ('seared_faucet', 2, 60, 0), ('seared_table', 1, 60, 0), ('seared_basin', 1, 60, 0),
    ('seared_melter', 1, 200, 1), ('seared_heater', 1, 120, 1), ('smeltery_controller', 1, 300, 1), ('seared_drain', 1, 100, 1),
    ('seared_fuel_tank', 1, 150, 1), ('seared_ingot_tank', 1, 150, 1), ('ingot_cast', 1, 50, 1),
]] + [offer(m(cid), 1, 250, 1, requires=TIC) for cid, *_ in CASTS])
SHOP['45_enchanting'] = ('enchanting', [offer('minecraft:book', 8, 16)] + [
    offer('minecraft:enchanted_book', 1, ep, er, book_nbt(eid, 1), requires='dusklegion' if eid == 'gatebane' else None)
    for eid, (_n, _mx, _d, _i, ep, er) in ENCHANTS.items()
] + [offer('minecraft:enchanted_book', 1, 12000, 4, book_nbt('firepower', 5)),
     offer('minecraft:enchanted_book', 1, 9000, 4, book_nbt('lifesteal', 3))])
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
# 12b. DEFENCE, AUTOMATION AND BUSINESS (v7): Sentry Turret, Order Board, Trading Post, licenses, black market,
#      delivery orders, advancements and sounds (Java: turret/, orders/, market/, economy/, advancement/)
# =====================================================================
LICENSES = OrderedDict([
    # id: (name, what it does, seal colour, ribbon colour, shop price, rank)
    ('sales_license_bronze', ('Sales License (Bronze)', '+5% on everything you sell, for good.', '#b06a2a', '#7a4418', 25000, 1)),
    ('sales_license_silver', ('Sales License (Silver)', 'Another +5% on everything you sell (needs Bronze).', '#c8ccd4', '#5a6070', 100000, 2)),
    ('sales_license_gold', ('Sales License (Gold)', 'Another +5% on everything you sell (needs Silver).', '#e8b830', '#a87a10', 400000, 3)),
    ('bounty_license', ('Bounty License', 'Armed undead bounties pay 50% more.', '#c03030', '#7a1818', 60000, 2)),
    ('logistics_license', ('Logistics License', 'Your Shipping Crates pay 10 points more of the price (75% becomes 85%).',
                           '#3a6ad0', '#1a3a80', 80000, 2)),
    ('contractor_license', ('Contractor License', 'Two more delivery orders at a time.', '#3a9a4a', '#1a5a2a', 50000, 1)),
    ('defence_license', ('Defence License', 'Your Sentry Turrets earn the full bounty for armed undead instead of half.',
                         '#6a7a3a', '#30381e', 40000, 1)),
])
for _lid, (_ln, _ld, *_r) in LICENSES.items():
    LANG[f'item.tacztycoon.{_lid}'] = _ln
    LANG[f'item.tacztycoon.{_lid}.desc'] = _ld

shaped('defence/sentry_turret', [' O ', 'SFS', 'GCG'],
       {'O': I('minecraft:observer'), 'S': GSS_, 'F': I(m('machine_frame')), 'G': GM_, 'C': I('create:cogwheel')},
       result(m('sentry_turret')))
shaped('business/order_board', ['PPP', 'BBB', 'S S'],
       {'P': I('minecraft:paper'), 'B': T('minecraft:planks'), 'S': T('forge:rods/wooden')}, result(m('order_board')))
shaped('business/trading_post', ['WWW', 'S S', 'BCB'],
       {'W': T('minecraft:wool'), 'S': T('forge:rods/wooden'), 'B': T('minecraft:planks'), 'C': T('forge:chests/wooden')},
       result(m('trading_post')))

SHOP['07_defence'] = ('business', [offer(m('order_board'), 1, 250), offer(m('trading_post'), 1, 400),
                                   offer(m('sentry_turret'), 1, 4500, 1)])
SHOP['09_vehicles'] = ('vehicles', [offer(m(f'{_v}_kit'), 1, _d[2], _d[3]) for _v, _d in VEHICLES.items()] + [
    offer(m('fuel_canister'), 4, 120, 1), offer(m('vehicle_repair_kit'), 1, 400, 1), offer(m('hmg_belt'), 4, 90, 1),
    offer(m('autocannon_rounds'), 8, 240, 3), offer(m('tank_shell'), 4, 320, 4),
])
SHOP['08_licenses'] = ('licenses', [offer(m(_lid), 1, _v[4], _v[5]) for _lid, _v in LICENSES.items()])
# the Black Market pool: the Shopkeeper shows a few of these each day, one of each per player per day
_bm = [
    offer(m('legendary_core'), 1, 15000, 3), offer(m('overclock_chip'), 2, 3000, 1), offer(m('efficiency_chip'), 2, 2200, 1),
    offer(m('raw_chlorophyte'), 8, 600, 1), offer(m('power_coil'), 2, 600, 1), offer(m('arms_machinery'), 4, 1400, 1),
    offer(m('gunmetal_casing'), 20, 700, 1), offer(m('war_horn'), 1, 1500, 1),
    offer('minecraft:totem_of_undying', 1, 3500, 2), offer('minecraft:netherite_ingot', 1, 6000, 2),
    offer('minecraft:enchanted_golden_apple', 1, 4000, 2), offer('minecraft:elytra', 1, 18000, 3),
    offer('minecraft:shulker_box', 1, 2500, 2), offer('minecraft:experience_bottle', 32, 600, 1),
    offer(m('frag_grenade'), 16, round(GRENADE_PRICE['frag_grenade'] * 16 * 0.8), 1),
]
for _part in ('military_receiver', 'military_barrel', 'elite_receiver', 'elite_barrel'):
    if m(_part) in COST:
        _bm.append(offer(m(_part), 2, round(c(m(_part)) * 2 * 0.85), 2 if _part.startswith('military') else 3))
for _gid, _mode in (('m249', 'AUTO'), ('ai_awp', 'SEMI'), ('scar_h', 'AUTO'), ('aa12', 'AUTO')):
    if _gid in GUN_PRICE:
        _bm.append(offer('tacz:modern_kinetic_gun', 1, round(GUN_PRICE[_gid] * 1.25 / 50) * 50, 2, gun_nbt(_gid, _mode)))
for _g, _n, _t, _v in BLUEPRINTS:
    if _t == 'legendary':
        _bm.append(offer(m('blueprint'), 1, 55000, 3, blueprint_nbt(_g, _n)))
SHOP['90_black_market'] = ('black_market', _bm)
SHOP['40_gear'][1].extend([offer(m('tactical_flashlight'), 1, 120, 0), offer(m('uav_uplink'), 1, 400, 1)]
                          + [offer(m(_sid), 1, _v[4], _v[5]) for _sid, _v in SUPPORT_ITEMS.items()])

# delivery orders: what traders ask for (amounts and the rank that unlocks each)
ORDER_POOL = []


def order_t(itemid, lo, hi, rank=0, weight=10, nbt=None, requires=None):
    o = OrderedDict([('item', itemid)])
    if nbt:
        o['nbt'] = nbt
    o['min'], o['max'] = lo, hi
    if rank:
        o['rank'] = rank
    o['weight'] = weight
    if requires:
        o['requires'] = requires
    ORDER_POOL.append(o)


_ammo_amounts = {'scrap': (64, 192), 'standard': (64, 160), 'military': (32, 128), 'elite': (16, 64)}
for _a in GUIDE_AMMO:
    _lo, _hi = _ammo_amounts[_a['tier']]
    if _a['aid'] in ('rpg_rocket', '40mm'):
        _lo, _hi = 4, 16
    order_t('tacz:ammo', _lo, _hi, TIERS.index(_a['tier']), 12, ammo_nbt(_a['aid']))
for _gid, _tier, _pat in GUNS:
    order_t('tacz:modern_kinetic_gun', 1, 3 if _tier in ('scrap', 'standard') else 2, TIERS.index(_tier), 4, '{GunId:"tacz:%s"}' % _gid)
for _iid in ITEM_ORDER:
    _d = ITEMS[_iid]
    if _iid.startswith('incomplete_') or m(_iid) not in COST:
        continue
    if _d['tier'] and _d['tier'] <= 4:
        order_t(m(_iid), 4, 16, _d['tier'] - 1, 5)
for _mat in ('gun_steel_ingot', 'gun_steel_sheet', 'tactical_alloy_ingot', 'smokeless_powder', 'pistol_casings', 'rifle_casings'):
    if m(_mat) in COST:
        order_t(m(_mat), 32, 96, 0 if 'steel' in _mat or 'casings' in _mat else 1, 6)
for _gr in GRENADE_PRICE:
    order_t(m(_gr), 4, 16, 1, 4, requires='dusklegion' if _gr == 'mana_grenade' else None)
for _ar in ARMOR_PRICE:
    order_t(m(_ar), 1, 2, 2, 2)

ORDER_CLIENTS = ['Sergeant Reyes', 'Kowalski Security', 'The Ironclad Militia', 'Doc Halloway', 'Captain Okafor',
                 'The Lighthouse Keepers', 'Frontier Rangers', 'Mayor Vance', 'Old Man Tibbs', 'The Night Watch',
                 'Black Ridge Mining Co.', 'Harbor Patrol']
for _i, _cn in enumerate(ORDER_CLIENTS):
    LANG[f'order.tacztycoon.client.{_i}'] = _cn

# advancements: id -> (parent, icon, title, description, frame, criteria)
def ev(event, mn=None):
    cond = OrderedDict([('event', event)])
    if mn is not None:
        cond['min'] = mn
    return {'trigger': f'{MODID}:event', 'conditions': cond}


def has(*items_):
    return {'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [{'items': list(items_)}]}}


def killed(etype):
    return {'trigger': 'minecraft:player_killed_entity',
            'conditions': {'entity': [{'condition': 'minecraft:entity_properties', 'entity': 'this', 'predicate': {'type': etype}}]}}


ADVANCEMENTS = OrderedDict([
    ('root', (None, m('tycoon_manual'), 'TaCZ Tycoon', 'Make guns, sell guns, survive the guns pointed back at you.', 'task',
              {'join': {'trigger': 'minecraft:tick'}})),
    ('first_sale', ('root', m('cash_bundle'), 'Open for Business', 'Sell something to the Arms Dealer or through a Shipping Crate.',
                    'task', {'sell': ev('sell')})),
    ('pocket_money', ('first_sale', 'minecraft:gold_nugget', 'Pocket Money', 'Earn $1,000 in total.', 'task', {'c': ev('lifetime', 1000)})),
    ('arms_magnate', ('pocket_money', 'minecraft:gold_ingot', 'Arms Magnate', 'Earn $100,000 in total.', 'goal', {'c': ev('lifetime', 100000)})),
    ('millionaire', ('arms_magnate', m('cash_brick'), 'Tycoon', 'Have $1,000,000 in the bank at once.', 'challenge',
                     {'c': ev('balance', 1000000)})),
    ('moving_up', ('first_sale', 'minecraft:iron_ingot', 'Moving Up', 'Reach the second rank.', 'task', {'c': ev('rank', 1)})),
    ('top_rank', ('moving_up', 'minecraft:diamond', 'Top of the Food Chain', 'Reach Arms Tycoon, the top rank.', 'goal', {'c': ev('rank', 4)})),
    ('prestige', ('top_rank', 'minecraft:nether_star', 'Born Again', 'Trade the top rank for your first prestige star.', 'challenge',
                  {'c': ev('prestige', 1)})),
    ('license', ('moving_up', m('sales_license_bronze'), 'Fully Licensed', 'Register a business license.', 'task', {'c': ev('license')})),
    ('black_market', ('moving_up', 'minecraft:ender_eye', 'Under the Counter', 'Buy something on the Black Market.', 'task',
                      {'c': ev('black_market')})),
    ('first_order', ('first_sale', m('order_board'), 'Special Delivery', 'Complete a delivery order.', 'task', {'c': ev('order', 1)})),
    ('many_orders', ('first_order', 'minecraft:chest_minecart', 'Logistics Empire', 'Complete 25 delivery orders.', 'goal',
                     {'c': ev('order', 25)})),
    ('market', ('first_sale', m('trading_post'), 'Free Market', 'Buy or sell something on the player market.', 'task',
                {'buy': ev('market_buy'), 'sell': ev('market_sale')})),
    ('company', ('first_sale', 'minecraft:name_tag', 'Incorporated', 'Found or join a company.', 'task', {'c': ev('company')})),
    ('machine', ('root', m('arms_foundry'), 'Industrial Revolution', 'Get your first Tycoon machine.', 'task',
                 {mid: has(m(mid)) for mid in ['arms_foundry', 'rifling_lathe', 'cartridge_loader', 'arms_fabricator']})),
    ('first_gun', ('machine', 'tacz:modern_kinetic_gun{GunId:"tacz:ak47"}', 'Locked and Loaded', 'Hold a gun.', 'task', {'c': has('tacz:modern_kinetic_gun')})),
    ('blueprint', ('machine', m('blueprint'), 'Draftsman', 'Get a blueprint.', 'task', {'c': has(m('blueprint'))})),
    ('auto_draft', ('blueprint', m('drafting_table'), 'Paper Pusher', 'Give a Drafting Table an automatic job.', 'task',
                    {'c': ev('auto_draft')})),
    ('tablet', ('machine', m('tycoon_tablet'), 'Remote Management', 'Check on your business with a Tycoon Tablet.', 'task',
                {'c': ev('tablet')})),
    ('wrench', ('machine', m('gunsmith_wrench'), 'Wrench Wielder', 'Get a Gunsmith Wrench.', 'task', {'c': has(m('gunsmith_wrench'))})),
    ('multiblock', ('wrench', m('arms_machinery'), 'Think Bigger', 'Form a multiblock with the Gunsmith Wrench.', 'goal',
                    {'c': ev('multiblock')})),
    ('all_multiblocks', ('multiblock', m('power_coil'), 'Heavy Industry', 'Form every kind of multiblock.', 'challenge',
                         {mb: ev(f'multiblock:{mb}') for mb in MULTIBLOCK_INFO})),
    ('chlorophyte', ('machine', m('chlorophyte_ingot'), 'Green Gold', 'Get a Chlorophyte Ingot.', 'task', {'c': has(m('chlorophyte_ingot'))})),
    ('first_kill', ('root', m('gunner_zombie_spawn_egg'), 'Undead Hunter', 'Kill one of the armed undead.', 'task',
                    {'c': killed(f'#{MODID}:armed_undead')})),
    ('horde', ('first_kill', m('war_horn'), 'Hold the Line', 'Survive a whole horde.', 'goal', {'night': ev('horde_night'), 'horn': ev('horde')})),
    ('warlord', ('horde', m('warlord_spawn_egg'), 'Warlord Down', 'Kill a Warlord.', 'goal', {'c': killed(f'{MODID}:warlord')})),
    ('overlord', ('warlord', m('overlord_spawn_egg'), 'Overlord Down', 'Kill the Overlord.', 'challenge', {'c': killed(f'{MODID}:overlord')})),
    ('turret', ('first_kill', m('sentry_turret'), 'Sentry Mode', 'Place a Sentry Turret.', 'task', {'c': ev('turret_placed')})),
    ('turret_kill', ('turret', 'minecraft:skeleton_skull', 'Automated Defence', 'Let a Sentry Turret make a kill.', 'task',
                     {'c': ev('turret_kill', 1)})),
    ('kill_box', ('turret_kill', 'minecraft:wither_skeleton_skull', 'Kill Box', 'One Sentry Turret with 100 kills.', 'challenge',
                  {'c': ev('turret_kill', 100)})),
    ('intel', ('horde', m('intel_dossier'), 'Need to Know', 'Read a piece of intel the armed undead carried.', 'task',
               {'c': ev('intel', 1)})),
    ('all_intel', ('intel', m('evac_codes'), 'The Whole Story', 'Read all twelve pieces of intel.', 'goal', {'c': ev('intel', 12)})),
    ('evacuated', ('intel', m('last_stand_medal'), 'Operation Last Stand', 'Hold the landing zone until dawn and ride the helicopter out.',
                   'challenge', {'c': ev('evacuated')})),
])
ADVANCEMENTS.update(OrderedDict([
    ('world_event', ('first_kill', m('field_radio'), 'Answer the Radio', 'Secure a world event: a supply drop, an outbreak or a '
                     'convoy.', 'task', {'c': ev('world_event', 1)})),
    ('supply_drop', ('world_event', m('supply_crate'), 'Care Package', 'Get to a supply drop before the dead do.', 'task',
                     {'c': ev('supply_drop')})),
    ('crash_site', ('world_event', 'minecraft:campfire', 'Black Box', 'Find an old helicopter crash site (a rare structure) and open its cargo crate.', 'task',
                    {'c': ev('crash_site')})),
    ('outbreak', ('world_event', m('zombie_nest'), 'Burn It Down', 'Destroy a zombie nest.', 'goal', {'c': ev('outbreak')})),
    ('convoy', ('world_event', m('apc_kit'), 'Highway Robbery', 'Take the cargo from a zombie convoy.', 'goal', {'c': ev('convoy')})),
    ('first_responder', ('world_event', m('field_radio'), 'First Responder', 'Secure 25 world events.', 'challenge',
                         {'c': ev('world_event', 25)})),
    ('scavenger', ('first_kill', m('armour_plate'), 'Picked Clean', 'Strip five burnt-out wrecks for parts.', 'task',
                   {'c': ev('scavenge', 5)})),
    ('fortified', ('turret', m('reinforced_concrete'), 'Fortress', 'Get some reinforced concrete: explosions do not touch it.',
                   'task', {'c': has(m('reinforced_concrete'))})),
    ('minefield', ('turret', m('claymore'), 'Front Toward Enemy', 'Get a claymore.', 'task', {'c': has(m('claymore'), m('landmine'))})),
    ('special_delivery', ('world_event', m('supply_flare'), 'Special Delivery', 'Order your own supply drop.', 'task',
                          {'c': ev('support_supply')})),
    ('eye_in_the_sky', ('world_event', m('uav_uplink'), 'Eye in the Sky', 'Put a UAV over your head.', 'task', {'c': ev('support_uav')})),
    ('steel_rain', ('eye_in_the_sky', m('artillery_marker'), 'Steel Rain', 'Call in an artillery barrage.', 'task',
                    {'c': ev('support_artillery')})),
    ('danger_close', ('steel_rain', m('airstrike_marker'), 'Danger Close', 'Call in an airstrike.', 'goal', {'c': ev('support_airstrike')})),
    ('mastery_gold', ('first_kill', 'minecraft:gold_ingot', 'Golden Gun', 'Get a gun to Gold mastery (250 kills).', 'goal',
                      {'c': ev('mastery', 3)})),
    ('mastery_diamond', ('mastery_gold', 'minecraft:diamond', 'Weapon Master', 'Get a gun to Diamond mastery (750 kills).',
                         'challenge', {'c': ev('mastery', 4)})),
    ('dead_fog', ('first_kill', 'minecraft:gray_stained_glass', 'Dead Fog', 'Live through a Dead Fog night.', 'task',
                  {'c': ev('fog_survived')})),
]))
for _aid, (_par, _icon, _title, _desc, _frame, _crit) in ADVANCEMENTS.items():
    LANG[f'advancements.tacztycoon.{_aid}.title'] = _title
    LANG[f'advancements.tacztycoon.{_aid}.description'] = _desc
# horde advancement: either kind of horde counts
_HORDE_ANY = {'horde': [['night', 'horn']], 'market': [['buy', 'sell']],
              'machine': [['arms_foundry', 'rifling_lathe', 'cartridge_loader', 'arms_fabricator']]}

SOUND_SUBTITLES = OrderedDict([
    ('machine_run', 'Machine works'), ('multiblock_run', 'Multiblock works'), ('multiblock_form', 'Multiblock forms'),
    ('wrench', 'Wrench ratchets'), ('turret_target', 'Turret locks on'), ('turret_reload', 'Turret reloads'),
    ('sale', 'Cash register rings'), ('rank_up', 'Rank up'), ('order_complete', 'Order complete'), ('prestige', 'Prestige'),
    ('horde_siren', 'Horde siren wails'), ('boss_roar', 'Boss roars'), ('shock_zap', 'Electricity arcs'),
    ('void_blink', 'Something blinks'), ('soul_wail', 'Soul Reaper wails'), ('drafting', 'Pencil scratches'),
    ('enemy_aim', 'Enemy flicks its safety to fire'), ('enemy_lock', 'Enemy aim locks'), ('enemy_callout', 'Enemy calls to its squad'),
    ('engine_diesel', 'Engine runs'), ('engine_tank', 'Tank engine rumbles'), ('tank_cannon', 'Tank cannon fires'),
    ('autocannon', 'Autocannon fires'), ('vehicle_mg', 'Heavy machine gun fires'), ('heli_rotor', 'Helicopter rotors thump'),
    ('radio', 'Radio crackles'), ('jet_flyby', 'Jet roars past'), ('artillery_incoming', 'Shell whistles in'),
    ('airstrike_blast', 'Bomb explodes'), ('uav_ping', 'UAV pings'), ('flashlight_click', 'Flashlight clicks'),
    ('heartbeat', 'Heart pounds'), ('ping', 'Teammate pings'),
])
for _snd, _sub in SOUND_SUBTITLES.items():
    LANG[f'subtitles.tacztycoon.{_snd}'] = _sub

# loading-screen tips (client/LoadingTips.java shows one on loading, connecting and death screens)
TIPS = [
    'The armed undead aim before they fire: a red ! over one and the click of a safety mean a shot is coming. Break line of sight.',
    'Hear a guttural bark? An armed undead is going round your flank, or a grenade is coming. Check your sides.',
    'The armed undead duck behind cover between bursts and step out to the side to shoot. Aim at the corner and wait.',
    'Out of their sight, the armed undead come to where they last saw you. Move after you break contact.',
    'Bullets do not go through solid blocks. Iron bars and fence windows let you shoot out while you stay covered.',
    'Horde nights come on a fixed schedule. On a horde day, the time left until dusk shows at the top of the screen.',
    'You cannot sleep through a horde night. Spend the day getting ready instead.',
    'Hordes grow slowly: the first ones are small, and each horde night brings bigger waves and tougher kinds.',
    'Juggernauts wear heavy armour. Rifles with armour-piercing rounds and headshots bring them down much faster.',
    'Headshots deal extra damage with almost every gun. Aim high.',
    'The Warlord calls in reinforcements. Kill the escorts that come running, or they pile up.',
    'The Overlord raises a shield when it is wounded. Keep the pressure on when the shield drops.',
    'Demolishers throw grenades. Spread out, and do not stay behind the same cover for long.',
    'Every wave you clear pays out. A whole horde night is worth a lot of money.',
    'Blow a War Horn to call a wave whenever you are ready for one: good money on your own terms.',
    'Hover over any item to see what it sells for.',
    'The Arms Dealer buys guns and parts. A Shipping Crate sells what you put in it.',
    'Delivery orders on the Order Board pay a bonus for set amounts by a deadline.',
    'Sales Licenses raise what everything you sell pays. They pay for themselves quickly.',
    'At the top rank you can prestige: start over with a permanent bonus on every sale.',
    'The Trading Post is the player market: sneak-use it holding an item to put it up for sale.',
    'Swap parts on a gun at the Gunsmith Bench instead of building a new one.',
    'Metal parts from other mods give guns traits. Hover a gun to see them.',
    'The Drafting Table turns paper and ink into blueprints for better parts.',
    'Build an Arms Foundry multiblock to turn iron and coal into gun steel by the stack.',
    'A Sentry Turret fires one of your guns at hostile mobs. Feed it ammo and power with pipes and cables.',
    'Redstone switches a Sentry Turret on and off.',
    'Vehicles need fuel. Fill them up with fuel buckets before a fight, not during one.',
    'Press the Switch Seat key in a vehicle to move to the gunner\'s seat.',
    'Buy vehicle kits from the shop, or build them at a Vehicle Bay.',
    'Zombie vehicles carry a bounty, and their wrecks drop parts.',
    'The Tycoon Tablet shows your money, income, machines and orders from anywhere.',
    'The Tycoon Field Manual explains every machine, gun and enemy.',
    'Light up your base. Fewer dark corners means fewer surprises behind your walls.',
    'A choke point turns a horde into a queue. Make them come to you one way.',
    'Keep spare ammunition near your firing positions, not in a chest across the base.',
    'Soul Reapers hit hard from a distance. Kill them first.',
    'Shock Troopers arc lightning between targets. Do not bunch up.',
    'Frost Raiders try to freeze you in place. Keep moving and stay near cover.',
    'Wrecking enemy vehicles is faster with explosives or heavy machine guns.',
    'Waves come for every player. Fighting together makes hordes bigger, but you share the guns.',
]
TIPS += WL.TIPS
for _i, _tip in enumerate(TIPS):
    LANG[f'tip.tacztycoon.{_i}'] = _tip
LANG['tip.tacztycoon.label'] = 'TIP'
LANG['hud.tacztycoon.horde_tonight'] = 'HORDE NIGHT %s TONIGHT \u2014 %s waves'
LANG['hud.tacztycoon.horde_dusk_in'] = 'Dusk in %s'

LANG.update({
    'block.tacztycoon.sentry_turret': 'Sentry Turret',
    'block.tacztycoon.sentry_turret.desc': 'Holds one of your TaCZ guns and fires it at hostile mobs in range. Feed it ammo and FE '
                                           'with hoppers, pipes and cables. Redstone can switch it.',
    'entity.tacztycoon.sentry_gunner': 'Sentry Gunner',
    'block.tacztycoon.order_board': 'Order Board',
    'block.tacztycoon.order_board.desc': 'Your delivery orders: traders pay a bonus for set amounts by a deadline.',
    'block.tacztycoon.trading_post': 'Trading Post',
    'block.tacztycoon.trading_post.desc': 'The player market. Sneak-use it holding an item to put that item up for sale.',
    'item.tacztycoon.license.use': 'Use to register it on your account.',
    'shop.tacztycoon.category.licenses': 'Licenses', 'shop.tacztycoon.category.black_market': 'Black Market',
    'gui.tacztycoon.black_market_hint': 'Black Market: one per day, new stock every dawn.',
    'message.tacztycoon.black_market_sold_out': 'Sold out for today. New stock at dawn.',
    'message.tacztycoon.license_have': 'You already hold this license.',
    'message.tacztycoon.license_previous': 'You need the previous license first.',
    'message.tacztycoon.license_used': 'Registered %s: %s',
    # redstone and comparators
    'gui.tacztycoon.redstone': 'Redstone: %s', 'gui.tacztycoon.redstone.click': 'Click to change',
    'gui.tacztycoon.redstone.ignored': 'Ignored', 'gui.tacztycoon.redstone.ignored.desc': 'Runs whether or not it gets a signal.',
    'gui.tacztycoon.redstone.high': 'Needs a signal', 'gui.tacztycoon.redstone.high.desc': 'Runs only while it gets a redstone signal.',
    'gui.tacztycoon.redstone.low': 'Stops on a signal', 'gui.tacztycoon.redstone.low.desc': 'Runs only while it gets no redstone signal.',
    'gui.tacztycoon.machine.redstone': 'Stopped by redstone',
    # drafting table job
    'gui.tacztycoon.drafting.auto_in': 'Auto in', 'gui.tacztycoon.drafting.auto_out': 'Auto out',
    'gui.tacztycoon.drafting.job': 'Automatic job: %s',
    'gui.tacztycoon.drafting.job_help': 'Drawn every 2 seconds from the Auto in slots (hoppers and pipes fill them).',
    'gui.tacztycoon.drafting.job_clear': 'Click to clear the job',
    'gui.tacztycoon.drafting.no_job': 'No automatic job',
    'gui.tacztycoon.drafting.job_how': 'Right-click a blueprint in the list to make it the automatic job.',
    'gui.tacztycoon.drafting.is_job': 'This is the automatic job',
    'gui.tacztycoon.drafting.right_click': 'Right-click: make this the automatic job',
    # turret
    'gui.tacztycoon.turret.engaging': 'Engaging a target', 'gui.tacztycoon.turret.scanning': 'Scanning for hostiles',
    'gui.tacztycoon.turret.no_gun': 'Put a gun in', 'gui.tacztycoon.turret.no_ammo': 'Out of ammo',
    'gui.tacztycoon.turret.no_power': 'Needs power (FE)', 'gui.tacztycoon.turret.redstone': 'Stopped by redstone',
    'gui.tacztycoon.turret.reloading': 'Reloading', 'gui.tacztycoon.turret.kills': 'Kills', 'gui.tacztycoon.turret.range': 'Range',
    'gui.tacztycoon.turret.loaded': 'Loaded: %s / %s', 'gui.tacztycoon.turret.gun_slot': 'Gun',
    'gui.tacztycoon.turret.gun_slot.desc': 'Any TaCZ gun. It keeps its parts and attachments.',
    'gui.tacztycoon.turret.ammo_slot': 'Ammo for the gun (rounds or filled ammo boxes)',
    'gui.tacztycoon.turret.status.0': 'scanning', 'gui.tacztycoon.turret.status.1': 'engaging',
    'gui.tacztycoon.turret.status.2': 'no gun', 'gui.tacztycoon.turret.status.3': 'out of ammo',
    'gui.tacztycoon.turret.status.4': 'no power', 'gui.tacztycoon.turret.status.5': 'off (redstone)',
    'gui.tacztycoon.turret.status.6': 'reloading',
    'message.tacztycoon.turret_report': 'Sentry Turret | Owner: %s | Kills: %s | %s | %s FE | Redstone: %s',
    # orders
    'gui.tacztycoon.orders.title': 'Delivery Orders', 'gui.tacztycoon.orders.deliver': 'Deliver %s',
    'gui.tacztycoon.orders.from': 'For: %s', 'gui.tacztycoon.orders.progress': 'Delivered: %s / %s',
    'gui.tacztycoon.orders.reward': 'Bonus when complete: %s', 'gui.tacztycoon.orders.due': 'Due in %s day(s)',
    'gui.tacztycoon.orders.due_today': 'Due today!', 'gui.tacztycoon.orders.hand_in': 'Click: hand in %s from your inventory',
    'gui.tacztycoon.orders.how': 'Sell these to the Arms Dealer or a Shipping Crate, or bring them here.',
    'gui.tacztycoon.orders.info': 'How orders work', 'gui.tacztycoon.orders.done': 'Orders completed: %s',
    'gui.tacztycoon.orders.slots': 'Orders at a time: %s', 'gui.tacztycoon.orders.help1': 'Everything you sell counts: Arms Dealer,',
    'gui.tacztycoon.orders.help2': 'Shipping Crates, or handing in here.',
    'gui.tacztycoon.orders.reroll': 'New orders', 'gui.tacztycoon.orders.reroll_cost': 'Cost: %s',
    'gui.tacztycoon.orders.reroll_desc': 'Replaces the orders you have not started.', 'gui.tacztycoon.close': 'Close',
    'message.tacztycoon.order_expired': 'Order expired: %s', 'message.tacztycoon.order_new': 'New order from %s: %s, bonus %s, due in %s day(s).',
    'message.tacztycoon.order_done': 'Order complete: %s for %s. Bonus paid: %s', 'message.tacztycoon.order_title': '%s x %s',
    'message.tacztycoon.order_nothing': 'You have none of that with you.',
    'command.tacztycoon.orders_header': 'Your delivery orders (%s):',
    'command.tacztycoon.orders_line': '%s. %s - %s/%s delivered, bonus %s, %s day(s) left',
    'command.tacztycoon.no_such_order': 'No order number %s.',
    # market
    'gui.tacztycoon.market.title': 'Player Market', 'gui.tacztycoon.market.price': 'Price: %s', 'gui.tacztycoon.market.seller': 'Seller: %s',
    'gui.tacztycoon.market.yours': 'Yours: click to take it back', 'gui.tacztycoon.market.confirm': 'Click again to buy',
    'gui.tacztycoon.market.buy': 'Click to buy', 'gui.tacztycoon.market.prev': 'Previous page', 'gui.tacztycoon.market.next': 'Next page',
    'gui.tacztycoon.market.show_all': 'Show all listings', 'gui.tacztycoon.market.show_mine': 'Show my listings',
    'gui.tacztycoon.market.listed': 'You have %s / %s listed', 'gui.tacztycoon.market.balance': 'Balance: %s',
    'gui.tacztycoon.market.page': 'Page %s / %s', 'gui.tacztycoon.market.help': 'How to sell',
    'gui.tacztycoon.market.help1': 'Hold an item: /tycoon market sell <price>',
    'gui.tacztycoon.market.help2': '(or sneak-use a Trading Post with it).',
    'gui.tacztycoon.market.help3': 'Sellers get paid even when offline. Fee: %s%%.',
    'message.tacztycoon.market_gone': 'Someone was faster: that listing is gone.',
    'message.tacztycoon.market_cancelled': 'Took back %s.', 'message.tacztycoon.market_bought': 'Bought %s from %s for %s.',
    'message.tacztycoon.market_sold': '%s bought your %s. You got %s.', 'message.tacztycoon.market_hold': 'Hold the item you want to sell.',
    'message.tacztycoon.market_price': 'The price must be more than $0.', 'message.tacztycoon.market_full': 'You already have %s listings.',
    'message.tacztycoon.market_listed': 'Listed %s x %s for %s.',
    'message.tacztycoon.market_suggest': 'Sell %s on the market for %s? Click here to set the price.',
    # companies
    'command.tacztycoon.company_none': 'You are not in a company. /tycoon company create <name> founds one for %s.',
    'command.tacztycoon.company_info': '%s | Account: %s | Payroll share: %s%% | Earned from shares: %s | Members: %s',
    'command.tacztycoon.company_list': 'Companies (%s):', 'command.tacztycoon.company_already': 'You are already in a company.',
    'command.tacztycoon.company_bad_name': 'Company names are 1-%s letters, digits, spaces and - _ & .',
    'command.tacztycoon.company_taken': 'That name is taken.', 'command.tacztycoon.company_created': '%s founded the company %s!',
    'command.tacztycoon.company_not_member': 'You are not in a company.',
    'command.tacztycoon.company_not_owner': 'Only the company owner can do that.',
    'command.tacztycoon.company_invited': 'Invited %s to %s.',
    'command.tacztycoon.company_invite': '%s invites you to join %s. Click here to join.',
    'command.tacztycoon.company_unknown': 'No company called %s.',
    'command.tacztycoon.company_not_invited': 'You need an invitation to join %s.',
    'command.tacztycoon.company_joined': '%s joined %s.', 'command.tacztycoon.company_left': 'You left %s.',
    'command.tacztycoon.company_kicked': 'You were removed from %s.', 'command.tacztycoon.company_deposited': 'Put %s into %s.',
    'command.tacztycoon.company_short': 'The company only has %s.', 'command.tacztycoon.company_withdrew': 'Took %s out of %s.',
    'command.tacztycoon.company_share': '%s now pays %s%% of every member\'s sales into the company account.',
    'command.tacztycoon.company_disbanded': '%s was disbanded.',
    # prestige
    'message.tacztycoon.prestige_rank': 'Prestige needs the top rank (%s).',
    'message.tacztycoon.prestige_money': 'Prestige needs %s in cash.',
    'message.tacztycoon.prestige_confirm': 'Prestige %s: your cash goes and your rank starts over, but you keep a permanent +%s%% '
                                           'on every sale. Needs %s. Click here, or type /tycoon prestige confirm.',
    'message.tacztycoon.prestige_done': '%s reached Prestige %s! %s',
    'message.tacztycoon.prestige_title': 'Prestige %s: +%s%% on every sale',
})

# =====================================================================
# 12c. TYCOON TABLET (7.1): lang for the tablet screen and its alerts (Java: tablet/, client/screen/TabletScreen)
# =====================================================================
TABLET_STATES = ['Working', 'Idle', 'No power', 'Output full', 'Pick a recipe', 'Off (redstone)', 'Not loaded', 'Out of ammo',
                 'No gun', 'Engaging', 'Reloading', 'No fuel', 'Needs materials']
for _i, _st in enumerate(TABLET_STATES):
    LANG[f'gui.tacztycoon.tablet.state.{_i}'] = _st
for _i, _src in enumerate(['Sales', 'Crates', 'Orders', 'Bounties', 'Market', 'Other']):
    LANG[f'gui.tacztycoon.tablet.source.{_i}'] = _src
LANG.update({
    'gui.tacztycoon.tablet.tab.overview': 'Overview', 'gui.tacztycoon.tablet.tab.machines': 'Machines',
    'gui.tacztycoon.tablet.tab.orders': 'Orders', 'gui.tacztycoon.tablet.loading': 'Connecting...',
    'gui.tacztycoon.tablet.clock': 'Day %s  %s', 'gui.tacztycoon.tablet.balance': 'BALANCE',
    'gui.tacztycoon.tablet.to_next': '%s to %s', 'gui.tacztycoon.tablet.top_rank': 'Top rank reached',
    'gui.tacztycoon.tablet.sales': 'Every sale pays x%s', 'gui.tacztycoon.tablet.company': 'COMPANY',
    'gui.tacztycoon.tablet.no_company': 'No company (/tycoon company)', 'gui.tacztycoon.tablet.machines_card': 'MACHINES',
    'gui.tacztycoon.tablet.machines_sum': '%s owned, %s busy', 'gui.tacztycoon.tablet.machines_problems': ', %s need you',
    'gui.tacztycoon.tablet.week': 'LAST 7 DAYS', 'gui.tacztycoon.tablet.today': 'Today',
    'gui.tacztycoon.tablet.hours': 'LAST 24 HOURS', 'gui.tacztycoon.tablet.today_total': 'Earned today: %s',
    'gui.tacztycoon.tablet.filter.all': 'All %s', 'gui.tacztycoon.tablet.filter.problems': 'Problems %s',
    'gui.tacztycoon.tablet.filter.turrets': 'Turrets %s', 'gui.tacztycoon.tablet.busy_count': '%s busy',
    'gui.tacztycoon.tablet.empty_machines': 'No machines yet.', 'gui.tacztycoon.tablet.empty_filter': 'Nothing here.',
    'gui.tacztycoon.tablet.empty_machines2': 'Every machine, multiblock, bench, Drafting Table, turret and Shipping Crate you place shows up '
                                             'here. Open older ones once to add them.',
    'gui.tacztycoon.tablet.batch': 'x%s at once, %s FE/t', 'gui.tacztycoon.tablet.fe_t': '%s FE/t',
    'gui.tacztycoon.tablet.burning': 'burning fuel', 'gui.tacztycoon.tablet.turret': '%s kills, %s rounds left',
    'gui.tacztycoon.tablet.no_job': 'no automatic job', 'gui.tacztycoon.tablet.job': '%s drawn:',
    'gui.tacztycoon.tablet.crate': 'paid %s so far', 'gui.tacztycoon.tablet.unloaded': 'chunk not loaded',
    'gui.tacztycoon.tablet.unloaded_name': 'Tycoon machine', 'gui.tacztycoon.tablet.not_ticking': 'chunk not running',
    'gui.tacztycoon.tablet.coords': '%s, %s, %s', 'gui.tacztycoon.tablet.here': 'here',
    'gui.tacztycoon.tablet.energy_tip': 'Energy: %s%%', 'gui.tacztycoon.tablet.progress_tip': 'Progress: %s%%',
    'gui.tacztycoon.tablet.order_line': '%s x %s', 'gui.tacztycoon.tablet.order_for': 'For %s, bonus %s',
    'gui.tacztycoon.tablet.due': 'Due in %s day(s)', 'gui.tacztycoon.tablet.due_today': 'Due today!',
    'gui.tacztycoon.tablet.no_orders': 'No orders right now.',
    'gui.tacztycoon.tablet.orders_footer': 'Completed: %s   Orders at a time: %s   Sell anywhere or hand in at an Order Board',
    'gui.tacztycoon.tablet.alerts_on': 'Alerts on: carrying this tablet, you hear when a machine stops or a turret runs dry, '
                                       'and about orders due today. Click to turn off.',
    'gui.tacztycoon.tablet.alerts_off': 'Alerts off. Click to turn them on.',
    'message.tacztycoon.tablet_alerts_on': 'Tablet alerts on', 'message.tacztycoon.tablet_alerts_off': 'Tablet alerts off',
    'message.tacztycoon.tablet_alert': '[Tablet] %s at %s, %s, %s: %s',
    'message.tacztycoon.tablet_order_due': '[Tablet] Order due today: %s (%s/%s delivered)',
})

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
                   ('materials', 'Materials'), ('create', 'Create'), ('mekanism', 'Mekanism'), ('gear', 'Gear'), ('vehicles', 'Vehicles'), ('supplies', 'Supplies'),
                   ('immersive', 'Immersive'), ('tinkers', 'Tinkers'), ('enchanting', 'Enchants')]:
    LANG[f'shop.tacztycoon.category.{cat}'] = label
LANG.update({
    'gui.tacztycoon.sell_all': 'Sell All', 'gui.tacztycoon.offer': 'Offer: %s', 'gui.tacztycoon.balance': 'Balance: %s',
    'gui.tacztycoon.rank': 'Rank: %s', 'gui.tacztycoon.next_rank': 'Next rank at %s earned', 'gui.tacztycoon.max_rank': 'Top rank reached',
    'gui.tacztycoon.shop_hint': 'Click: buy 1  |  Shift-click: buy 10', 'gui.tacztycoon.price': 'Price: %s',
    'gui.tacztycoon.requires_rank': 'Requires rank: %s', 'gui.tacztycoon.locked': 'Locked',
    'gui.tacztycoon.sell_hint': 'Drop items above to sell', 'gui.tacztycoon.bonus': 'Rank bonus: +%s%%',
    'gui.tacztycoon.machine.idle': 'Idle', 'gui.tacztycoon.machine.working': 'Working',
    'gui.tacztycoon.machine.working_fe': 'Working (%s FE/t)', 'gui.tacztycoon.machine.select': 'Pick a recipe on the right',
    'gui.tacztycoon.machine.no_power': 'Needs power (FE)', 'gui.tacztycoon.machine.blocked': 'Output full',
    'gui.tacztycoon.machine.pick': 'Output', 'gui.tacztycoon.machine.click_select': 'Click to make this',
    'gui.tacztycoon.machine.upgrade_slot': 'Overclock or Efficiency Chip',
    'gui.tacztycoon.generator.burning': 'Generating %s FE/t', 'gui.tacztycoon.generator.idle': 'Add fuel',
    'jei.tacztycoon.not_consumed': 'Not consumed',
    'message.tacztycoon.bounty': 'Bounty paid: %s',
    'message.tacztycoon.welcome': 'Welcome to the arms business! Starting funds: %s. Craft an Arms Dealer Contract to start selling.',
    'message.tacztycoon.sold': 'Sold %s item(s) for %s', 'message.tacztycoon.nothing_to_sell': 'Nothing here the dealer wants.',
    'message.tacztycoon.bought': 'Bought %sx %s for %s', 'message.tacztycoon.not_enough_money': 'Not enough money. You need %s.',
    'message.tacztycoon.rank_locked': 'You need the rank %s to buy that.', 'message.tacztycoon.rank_up': 'Rank up! You are now a %s.',
    'message.tacztycoon.table_locked': 'Tycoon mode: guns, ammo and attachments are made in your factory (Arms Fabricator, Create, Mekanism...), not at the Gun Smith Table.',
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



def guard_shop_prices():
    """No buying from the Shopkeeper and selling to the Arms Dealer at a profit, even at the top rank (+20%): every shop
    price is at least 1.6x what the dealer pays for the same item."""
    dealer = {}
    for e in price_entries:
        dealer[(e['item'], e.get('nbt'))] = e['price']
    raised = 0
    for _key, (_cat, offers) in SHOP.items():
        for o in offers:
            pay = dealer.get((o['item'], o.get('nbt')))
            if pay is None and o.get('nbt') is None:
                pay = dealer.get((o['item'], None))
            if pay is None:
                continue
            floor = math.ceil(pay * 1.6 * o.get('count', 1) / 5) * 5
            if o['price'] < floor:
                o['price'] = floor
                raised += 1
    return raised


GUARDED = guard_shop_prices()

# =====================================================================
# 10q. BASE DEFENCE, WORLD EVENTS AND THE APOCALYPSE WORLD (Java: defence/, worldevent/, world/, entity/enemy/BreachGoal;
# textures and the story logs in tools/wasteland.py, models in tools/models3d.py, structures in tools/structures.py)
# =====================================================================
LANG.update(WL.LANG)
shaped('defence/barbed_wire', ['N N', ' I ', 'N N'], {'N': T('forge:nuggets/iron'), 'I': T('forge:ingots/iron')},
       result(m('barbed_wire'), 6))
shaped('defence/sandbags', ['S S', 'WSW', 'S S'], {'S': T('forge:sand'), 'W': T('minecraft:wool')}, result(m('sandbags'), 6))
shaped('defence/wooden_barricade', ['PSP', 'SNS', 'PSP'], {'P': T('minecraft:planks'), 'S': T('forge:rods/wooden'),
                                                          'N': T('forge:nuggets/iron')}, result(m('wooden_barricade'), 4))
shaped('defence/reinforced_concrete', ['CCC', 'CBC', 'CCC'], {'C': I('minecraft:gray_concrete'), 'B': I('minecraft:iron_bars')},
       result(m('reinforced_concrete'), 8))
shaped('defence/steel_gate', ['GG', 'GG', 'GG'], {'G': I(m('gun_steel_ingot'))}, result(m('steel_gate'), 2))
shaped('defence/landmine', ['IPI', 'GTG'], {'I': T('forge:ingots/iron'), 'P': I('minecraft:stone_pressure_plate'),
                                            'G': T('forge:gunpowder'), 'T': I('minecraft:tnt')}, result(m('landmine'), 4))
shaped('defence/claymore', ['CGC', 'ITI', 'S S'], {'C': T('forge:dyes/green'), 'G': T('forge:gunpowder'),
                                                  'I': T('forge:ingots/iron'), 'T': I('minecraft:tnt'),
                                                  'S': T('forge:rods/wooden')}, result(m('claymore'), 2))
shaped('defence/spotlight', ['IGI', 'ILI', ' B '], {'I': T('forge:ingots/iron'), 'G': T('forge:glass'),
                                                   'L': I('minecraft:redstone_lamp'), 'B': I('minecraft:iron_bars')},
       result(m('spotlight')))
shaped('defence/tesla_coil', [' L ', 'CRC', 'SBS'], {'L': I('minecraft:lightning_rod'), 'C': T('forge:storage_blocks/copper'),
                                                    'R': T('forge:storage_blocks/redstone'), 'S': GS, 'B': T('forge:storage_blocks/iron')},
       result(m('tesla_coil')))
LANG['block.tacztycoon.tesla_coil'] = 'Tesla Coil'
LANG['block.tacztycoon.tesla_coil.desc'] = ('Needs FE (600 a discharge). Every second it arcs into up to three hostile mobs it can see within '
                                           '9 blocks: 7 damage and a moment of slowness. Never hits players, villagers, pets or bound shadows. '
                                           'Redstone switches it off.')
LANG['tip.tacztycoon.tesla'] = 'A Tesla Coil by the door thins a horde before it reaches you. It drinks power: give it a generator of its own.'
# Arms Recycler: junk back into metal
for _tier, _n in (('scrap', 1), ('standard', 2), ('military', 3), ('elite', 5)):
    for _part in ('barrel', 'receiver', 'stock', 'trigger_group'):
        machine(f'{_tier}_{_part}', 'arms_recycler', [(I(m(f'{_tier}_{_part}')), 1)], result(m('gun_steel_dust'), _n), 60)
for _item, _out, _n in ((m('armour_plate'), m('gun_steel_sheet'), 2), (m('machine_frame'), m('gun_steel_sheet'), 3),
                        (m('tactical_helmet'), m('gun_steel_sheet'), 2), (m('tactical_vest'), m('gun_steel_sheet'), 4),
                        (m('tactical_leggings'), m('gun_steel_sheet'), 3), (m('tactical_boots'), m('gun_steel_sheet'), 2),
                        (m('heavy_tactical_helmet'), m('tactical_alloy_ingot'), 2), (m('heavy_tactical_vest'), m('tactical_alloy_ingot'), 4),
                        (m('heavy_tactical_leggings'), m('tactical_alloy_ingot'), 3), (m('heavy_tactical_boots'), m('tactical_alloy_ingot'), 2),
                        (m('recoil_spring'), m('gun_steel_dust'), 1), (m('steel_gate'), m('gun_steel_ingot'), 2),
                        ('minecraft:shield', 'minecraft:iron_nugget', 6), ('minecraft:chain', 'minecraft:iron_nugget', 9),
                        ('minecraft:iron_bars', 'minecraft:iron_nugget', 3), ('minecraft:anvil', 'minecraft:iron_ingot', 24)):
    machine('scrap/' + _item.split(':')[1], 'arms_recycler', [(I(_item), 1)], result(_out, _n), 60)
# Ordnance Press: big batches
for gid_, (gname, kind, filler, fcost, gpal, gdesc) in GRENADES.items():
    machine(f'{gid_}', 'ordnance_press', [(GS, 2), (filler, 4), (T('forge:nuggets/iron'), 2)], result(m(gid_), 10), 100)
for _out, _n, _ins in (
        ('landmine', 6, [(T('forge:ingots/iron'), 2), (I('minecraft:tnt'), 1), (T('forge:gunpowder'), 2)]),
        ('claymore', 4, [(T('forge:ingots/iron'), 2), (I('minecraft:tnt'), 1), (T('forge:dyes/green'), 1)]),
        ('tank_shell', 5, [(GS, 4), (T('forge:gunpowder'), 12), (T('forge:ingots/brass'), 2)]),
        ('autocannon_rounds', 5, [(T('forge:ingots/iron'), 4), (T('forge:gunpowder'), 6), (T('forge:ingots/brass'), 2)]),
        ('hmg_belt', 3, [(T('forge:nuggets/iron'), 16), (T('forge:gunpowder'), 4), (T('forge:ingots/copper'), 4)])):
    machine(_out, 'ordnance_press', _ins, result(m(_out), _n), 120)
shaped('defence/field_radio', ['  C', 'IRI', 'IQI'], {'C': T('forge:ingots/copper'), 'I': T('forge:ingots/iron'),
                                                     'R': T('forge:dusts/redstone'), 'Q': T('forge:gems/quartz')},
       result(m('field_radio')))
shaped('gear/ammo_pouch', [' S ', 'LNL', 'LLL'], {'S': I('minecraft:string'), 'L': T('forge:leather'),
                                                  'N': T('forge:nuggets/iron')},
       result(m('ammo_pouch')))

SURVIVOR_LOG = [lt_item('minecraft:written_book', 1, nbt=WL.log_nbt(_i)) for _i in range(len(WL.LOGS))]
_FOOD = [lt_item('minecraft:bread', 3, (2, 5)), lt_item('minecraft:cooked_beef', 2, (1, 4)), lt_item('minecraft:apple', 2, (2, 5)),
         lt_item('minecraft:baked_potato', 2, (2, 5)), lt_item('minecraft:golden_apple', 1)]
_SCRAP = [lt_item('minecraft:iron_nugget', 4, (4, 14)), lt_item(m('armour_plate'), 1), lt_item(m('scrap_barrel'), 1),
          lt_item(m('recoil_spring'), 2, (1, 3)), lt_item('minecraft:string', 2, (2, 6)), lt_item('minecraft:leather', 1, (1, 3))]
LOOT_TABLES['gameplay/supply_drop'] = OrderedDict([('type', 'minecraft:chest'), ('pools', [
    lt_pool((2, 3), [lt_ammo('9mm', 3, (24, 48)), lt_ammo('556x45', 3, (20, 40)), lt_ammo('762x39', 2, (20, 40)),
                     lt_ammo('12g', 2, (12, 24)), lt_ammo('45acp', 2, (16, 32))]),
    lt_pool((2, 3), _FOOD + [lt_item(m('frag_grenade'), 2, (1, 3)), lt_item(m('smoke_grenade'), 1, (1, 2))]),
    lt_pool((1, 2), parts('standard', 3) + parts('military', 1) + [lt_item(m('gun_steel_ingot'), 2, (2, 6))]),
    lt_pool(1, [lt_bp(TIER_GUNS['standard'], 3), lt_bp(TIER_GUNS['military'], 1), lt_empty(3)]),
    lt_pool(1, [lt_item(m('landmine'), 2, (2, 4)), lt_item(m('barbed_wire'), 2, (6, 12)), lt_item(m('sandbags'), 2, (8, 16)),
                lt_item(m('field_radio'), 1), lt_empty(3)]),
    lt_pool(1, [lt_item(CASH_BUNDLE, 3, (1, 4)), lt_empty(2)])])])
# a bought Supply Flare: ammunition, food and a few defences; no cash, parts or blueprints (no buy-and-sell loop)
LOOT_TABLES['gameplay/supply_flare'] = OrderedDict([('type', 'minecraft:chest'), ('pools', [
    lt_pool((3, 4), [lt_ammo('9mm', 3, (32, 64)), lt_ammo('556x45', 3, (30, 60)), lt_ammo('762x39', 2, (30, 60)),
                     lt_ammo('12g', 2, (16, 32)), lt_ammo('45acp', 2, (24, 48)), lt_ammo('308', 1, (12, 24))]),
    lt_pool((2, 3), _FOOD + [lt_item('minecraft:golden_carrot', 1, (2, 4))]),
    lt_pool((1, 2), [lt_item(m('frag_grenade'), 3, (2, 4)), lt_item(m('smoke_grenade'), 2, (1, 3)), lt_item(m('landmine'), 1, (2, 4)),
                     lt_item(m('barbed_wire'), 1, (6, 12)), lt_item(m('sandbags'), 1, (8, 16))])])])
LOOT_TABLES['gameplay/crash_cargo'] = OrderedDict([('type', 'minecraft:chest'), ('pools', [
    lt_pool((1, 2), [lt_bp(TIER_GUNS['military'], 4), lt_bp(ARMS_GUNS['military'] + ARMS_GUNS['standard'], 2),
                     lt_bp(TIER_GUNS['elite'], 1)]),
    lt_pool((2, 4), parts('military', 3) + [lt_item(m('optic_lens'), 2, (1, 3)), lt_item(m('polymer_sheet'), 2, (2, 6)),
                                            lt_item(m('fire_control_computer'), 1)]),
    lt_pool((1, 2), [lt_item(m(f'tactical_{p_}'), 1) for p_ in ('helmet', 'vest', 'leggings', 'boots')] + [lt_empty(2)]),
    lt_pool(1, [lt_item(m('intel_dossier'), 2), lt_item(m('claymore'), 2, (1, 3)), lt_item(m('spotlight'), 1), lt_empty(2)]),
    lt_pool((2, 3), [lt_ammo('556x45', 3, (30, 60)), lt_ammo('308', 2, (12, 30)), lt_item(m('frag_grenade'), 2, (2, 4))]),
    lt_pool(1, [lt_item(CASH_BUNDLE, 3, (2, 6)), lt_item(CASH_BRICK, 1)])])])
LOOT_TABLES['gameplay/convoy_cargo'] = OrderedDict([('type', 'minecraft:chest'), ('pools', [
    lt_pool((1, 2), [lt_bp(TIER_GUNS['military'], 3), lt_bp(TIER_GUNS['elite'], 2), lt_bp(ARMS_GUNS['military'] + ARMS_GUNS['elite'], 2)]),
    lt_pool((3, 5), [lt_ammo('556x45', 3, (40, 64)), lt_ammo('762x39', 3, (40, 64)), lt_ammo('308', 2, (20, 40)),
                     lt_item(m('hmg_belt'), 2, (2, 4)), lt_item(m('autocannon_rounds'), 1, (2, 4)), lt_item(m('fuel_canister'), 2, (1, 3))]),
    lt_pool((1, 3), parts('military', 2) + parts('elite', 1) + [lt_item(m('diesel_engine'), 1), lt_item(m('armour_plate'), 2, (2, 4))]),
    lt_pool(1, [lt_item(CASH_BRICK, 2, (1, 2)), lt_item(CASH_BUNDLE, 3, (4, 8))])])])
LOOT_TABLES['gameplay/zombie_nest'] = OrderedDict([('type', 'minecraft:gift'), ('pools', [
    lt_pool(1, [lt_bp(TIER_GUNS['military'], 2), lt_bp(ELEM_GUNS['soul'] + ELEM_GUNS['storm'], 1), lt_item(m('legendary_core'), 1),
                lt_item(m('intel_dossier'), 2)]),
    lt_pool((1, 2), [lt_item(CASH_BUNDLE, 3, (2, 5)), lt_item('minecraft:experience_bottle', 2, (3, 8)),
                     lt_item('minecraft:sculk_catalyst', 1)])])])
_WRECK_EXTRA = {
    'technical': [lt_item(m('offroad_wheel'), 2), lt_item(m('hmg_belt'), 2), lt_item(m('heavy_mg'), 1), lt_ammo('762x39', 2, (12, 30))],
    'utility_truck': [lt_item(m('offroad_wheel'), 2), lt_item(m('fuel_canister'), 2, (1, 2)), lt_item('minecraft:chest', 1),
                      lt_ammo('556x45', 2, (12, 30))],
    'apc': [lt_item(m('autocannon_rounds'), 2, (1, 3)), lt_item(m('autocannon'), 1), lt_item(m('armour_plate'), 3, (1, 3))],
    'battle_tank': [lt_item(m('tank_shell'), 2, (1, 3)), lt_item(m('track_assembly'), 1), lt_item(m('fire_control_computer'), 1),
                    lt_item(m('armour_plate'), 3, (2, 4))],
    'evac_helicopter': [lt_item(m('optic_lens'), 2, (1, 2)), lt_item(m('fire_control_computer'), 1), lt_item(m('intel_dossier'), 2),
                        lt_ammo('556x45', 2, (20, 40))],
}
for _wv, _extra in _WRECK_EXTRA.items():
    LOOT_TABLES[f'gameplay/wreck/{_wv}'] = OrderedDict([('type', 'minecraft:gift'), ('pools', [
        lt_pool((2, 3), _SCRAP), lt_pool((1, 2), _extra), lt_pool(1, [lt_item(m('diesel_engine'), 1), lt_item(m('fuel_canister'), 2),
                                                                      lt_empty(4)]),
        lt_pool(1, SURVIVOR_LOG[:1] + [lt_empty(12)])])])
    LOOT_TABLES[f'gameplay/wreck/{_wv}']['pools'][-1]['entries'] = [lt_item('minecraft:written_book', 1, nbt=WL.log_nbt(_k))
                                                                     for _k in (2, 4, 6)] + [lt_empty(24)]
# the apocalypse structures (tools/structures.py)
loot('ruins',
     lt_pool((2, 4), _FOOD + _SCRAP + [lt_item('minecraft:torch', 2, (3, 8)), lt_item('minecraft:paper', 2, (2, 6))]),
     lt_pool((1, 2), [lt_ammo('9mm', 3, (8, 24)), lt_ammo('12g', 2, (4, 12)), lt_item(m('frag_grenade'), 1)]),
     lt_pool(1, parts('scrap', 2) + [lt_bp(TIER_GUNS['scrap'], 2), lt_empty(4)]),
     lt_pool(1, SURVIVOR_LOG + [lt_empty(10)]),
     lt_pool(1, [lt_item(CASH_BUNDLE, 2), lt_empty(3)]))
loot('gas_station',
     lt_pool((2, 4), _FOOD + [lt_item(m('fuel_canister'), 4, (1, 3)), lt_item('minecraft:coal', 2, (2, 8)),
                              lt_item('minecraft:lava_bucket', 1)]),
     lt_pool((1, 2), [lt_ammo('9mm', 3, (12, 30)), lt_ammo('45acp', 2, (12, 24))] + parts('scrap', 1) + parts('standard', 1)),
     lt_pool(1, [SURVIVOR_LOG[0], SURVIVOR_LOG[6], lt_empty(4)]),
     lt_pool(1, [lt_item(CASH_BUNDLE, 3, (1, 3)), lt_empty(1)]))
loot('roadblock',
     lt_pool((2, 3), [lt_ammo('556x45', 3, (20, 40)), lt_ammo('762x39', 2, (20, 40)), lt_item(m('frag_grenade'), 2, (1, 3)),
                      lt_item(m('smoke_grenade'), 1, (1, 2))]),
     lt_pool((1, 3), [lt_item(m('sandbags'), 3, (4, 12)), lt_item(m('barbed_wire'), 3, (4, 10)), lt_item(m('landmine'), 2, (1, 3)),
                      lt_item(m('claymore'), 1, (1, 2))]),
     lt_pool(1, parts('standard', 2) + parts('military', 1) + [lt_bp(TIER_GUNS['standard'], 2), lt_bp(TIER_GUNS['military'], 1)]),
     lt_pool((0, 1), [lt_item(m(f'tactical_{p_}'), 1) for p_ in ('helmet', 'vest', 'leggings', 'boots')] + [lt_empty(3)]),
     lt_pool(1, [SURVIVOR_LOG[2], SURVIVOR_LOG[3], SURVIVOR_LOG[9], lt_empty(5)]))
loot('quarantine_camp',
     lt_pool((2, 4), _FOOD + [lt_item('minecraft:golden_apple', 2), lt_item('minecraft:honey_bottle', 2, (1, 3)),
                              lt_item('minecraft:potion', 2, nbt='{Potion:"minecraft:healing"}'),
                              lt_item('minecraft:potion', 1, nbt='{Potion:"minecraft:regeneration"}')]),
     lt_pool((1, 2), [lt_ammo('9mm', 2, (12, 30)), lt_ammo('556x45', 2, (12, 30)), lt_item(m('intel_dossier'), 1)]),
     lt_pool(1, [lt_bp(TIER_GUNS['standard'], 2), lt_bp(TIER_GUNS['military'], 1), lt_empty(2)]),
     lt_pool(1, [SURVIVOR_LOG[1], SURVIVOR_LOG[5], SURVIVOR_LOG[7], SURVIVOR_LOG[8], lt_empty(3)]),
     lt_pool(1, [lt_item(CASH_BUNDLE, 3, (2, 4)), lt_empty(1)]))
loot('crash_site',
     lt_pool((1, 2), [lt_bp(TIER_GUNS['military'], 3), lt_bp(ARMS_GUNS['military'], 1)]),
     lt_pool((2, 3), parts('military', 2) + [lt_item(m('optic_lens'), 2, (1, 2)), lt_item(m('fire_control_computer'), 1),
                                            lt_item(m('frag_grenade'), 2, (1, 3))]),
     lt_pool(1, [lt_item(m('intel_dossier'), 2), SURVIVOR_LOG[3], lt_empty(2)]),
     lt_pool(1, [lt_item(CASH_BUNDLE, 3, (2, 5)), lt_item(CASH_BRICK, 1)]))

def write_manual():
    """The in-game Tycoon Field Manual (assets/tacztycoon/manual/en_us.json), read by client/screen/ManualScreen."""
    import re as _re

    def fmt(t):
        return t  # **bold** is kept; ManualScreen.rich() styles it

    def text(t):
        return {'type': 'text', 'text': fmt(t)}

    def head(t):
        return {'type': 'heading', 'text': t}

    def items(*ids):
        return {'type': 'items', 'items': list(ids)}

    def recipe(i):
        return {'type': 'recipe', 'item': i}

    def gun(gid):
        return f'tacz:modern_kinetic_gun{{GunId:"{gid}"}}'

    page = {'type': 'page'}
    chapters = []

    def chapter(cid, title, icon, *blocks):
        chapters.append({'id': cid, 'title': title, 'icon': icon, 'blocks': list(blocks)})

    chapter('start', 'Getting Started', m('tycoon_manual'),
            text('This is a gun business. You make money, spend it on machines and blueprints, turn cheap materials into '
                 'guns and ammo, and sell them for more. Your balance and rank sit in the top-left corner.'),
            head('The loop'),
            text('1. Sell anything of value to the **Arms Dealer** to get going.'),
            text('2. Buy materials, machines and blueprints from the **Shopkeeper**.'),
            text('3. Power your machines, make parts and ammo, assemble guns in the **Arms Fabricator**.'),
            text('4. Sell the guns, rank up, unlock better gear, build **multiblocks** to make it all faster.'),
            head('First purchases'),
            items(m('combustion_generator'), m('arms_foundry'), m('rifling_lathe'), m('cartridge_loader'), m('drafting_table'),
                  m('gunsmith_wrench')),
            text('Hire the two NPCs with contracts (see Traders). Use **/tycoon balance** for your money and **/tycoon top** '
                 'for the leaderboard.'))
    chapter('money', 'Money and Ranks', m('cash_bundle'),
            text('Every player has a bank balance. Selling raises your lifetime earnings, and those decide your rank. '
                 f'Each rank adds a {5}% bonus to everything you sell and unlocks more of the shop.'),
            head('Ranks'),
            *[text(f'**{i}. {r}**: from ${RANK_THRESHOLDS[i]:,} earned') for i, r in enumerate(RANKS)],
            head('Cash'),
            items(m('cash_bundle'), m('cash_brick')),
            text('Cash Bundles ($100) and Cash Bricks ($1,000) drop from enemies and loot chests. Use one to bank it '
                 '(sneak-use banks the whole stack).'),
            head('Shipping Crate'),
            items(m('shipping_crate')),
            text('Feed it with hoppers, funnels or belts. Everything sellable is shipped to the Arms Dealer at 75% of the '
                 'price and paid to whoever placed it: an automatic sales line.'))
    chapter('traders', 'Traders', m('shopkeeper_contract'),
            text('The **Shopkeeper** sells materials, machines, blueprints, attachments and gear, sorted by tab. Locked items '
                 'show the rank they need. The **Arms Dealer** buys guns, ammo, parts and materials; prices show before you sell.'),
            items(m('shopkeeper_contract'), m('arms_dealer_contract')),
            text('A contract places that NPC where you use it. Only the player who hired one can pack it back up (sneak-use with '
                 'an empty hand).'))
    chapter('orders', 'Delivery Orders', m('order_board'),
            items(m('order_board')),
            text('Traders want set amounts of things by a deadline: ammo, parts, guns, grenades, armour. Each order pays a '
                 '**bonus** on top of the normal price when it is complete.'),
            text('Everything you sell counts towards your orders: the Arms Dealer, your Shipping Crates, or clicking an order '
                 'on the **Order Board** to hand in what you carry. New orders come as old ones finish, every dawn they '
                 'refresh, and orders past their day expire.'),
            text('You have 3 orders at a time (5 with a Contractor License). **New orders** on the board swaps the ones you '
                 'have not started, for a fee. **/tycoon orders** opens the board anywhere.'),
            recipe(m('order_board')))
    chapter('business', 'Companies and Market', m('trading_post'),
            head('Player market'),
            items(m('trading_post')),
            text('Hold an item and type **/tycoon market sell <price>** (or sneak-use a Trading Post with it) to put it up '
                 'for sale. Anyone can buy it from the Trading Post or **/tycoon market**: click a listing twice to buy. '
                 'Sellers are paid even when offline, minus a 5% fee. Click your own listing to take it back.'),
            head('Companies'),
            text('**/tycoon company create <name>** founds a company ($5,000) with a shared account. **invite** players, '
                 'they **join**. Everyone can **deposit**; the owner can **withdraw**.'),
            text('**/tycoon company share <percent>** sets the payroll: that share of every member\'s sales goes into the '
                 'company account (still counting towards their own rank). The account shows under your balance.'),
            recipe(m('trading_post')))
    chapter('endgame', 'Licenses and Prestige', m('sales_license_gold'),
            head('Business licenses'),
            items(*[m(l) for l in LICENSES]),
            *[text(f'**{v[0]}**: {v[1]}') for l, v in LICENSES.items()],
            text('Buy them in the Shopkeeper\'s Licenses tab and use them once: the perk stays on your account.'),
            head('Black Market'),
            text('A tab in the Shopkeeper with a few rare offers that change every dawn: Legendary Cores and blueprints, elite '
                 'guns and parts, chips, netherite, totems. One of each per player per day.'),
            head('Prestige'),
            text('At the top rank with $1,000,000 in cash, **/tycoon prestige** trades your cash and rank for a permanent '
                 '**+10%** on every sale and a star next to your rank. Each prestige needs $1M more than the last.'))
    chapter('power', 'Power', m('combustion_generator'),
            text('Tycoon machines run on Forge Energy (FE). The **Combustion Generator** burns any furnace fuel into 60 FE/t and '
                 'pushes it into machines next to it. Any FE source works too: Mekanism, Immersive Engineering, Create addons.'),
            recipe(m('combustion_generator')),
            text('Machines hold 200k FE and take up to 4,000 FE/t. Multiblocks hold 2M FE and take 50,000 FE/t through their '
                 'Power Coils.'))
    chapter('machines', 'Machines', m('arms_fabricator'),
            *[x for mid, (n, d) in MACHINE_INFO.items() if mid != 'combustion_generator'
              for x in (head(n), items(m(mid)), text(d))],
            head('Upgrades'),
            items(m('overclock_chip'), m('efficiency_chip')),
            text('Each **Overclock Chip** adds +50% speed (+40% power); each **Efficiency Chip** cuts power by 15%. '
                 'Up to 4 per slot, 2 slots.'),
            head('Automation'),
            text('Insert from any side (one item type per slot) and pull results from the output slot: hoppers, Create '
                 'funnels and Mekanism pipes all work. FE goes in from any side. When several recipes fit, pick one in the '
                 'panel on the right; the machine remembers it.'),
            head('JEI'),
            text('Click a machine\'s progress arrow to see what it makes. With the machine open, **+** on a recipe moves the '
                 'ingredients in and selects it (shift-click: as many sets as fit).'))
    chapter('wrench', 'The Gunsmith Wrench', m('gunsmith_wrench'),
            items(m('gunsmith_wrench')),
            text('The engineer\'s tool of this mod.'),
            text('- **Form multiblocks**: hit the middle Arms Machinery of any side of a finished frame.'),
            text('- **Status**: hit a formed multiblock for its speed, energy and which block is which port.'),
            text('- **Turn** a Tycoon machine by hitting it; **sneak-hit** to pick it up (contents drop).'),
            text('- **Crafting tool**: an ingot and the wrench in a crafting grid make a sheet (gun steel, tactical alloy, '
                 'iron, copper, brass, gold). Each use wears it a little.'),
            recipe(m('gunsmith_wrench')))
    mb_blocks = [text('Build a 3x3x3 frame around one of the four machines, then hit the middle Arms Machinery of any side '
                      'with the Gunsmith Wrench. The frame turns into one big machine that runs the same recipes several at a '
                      'time and faster, keeps the old machine\'s items, and has its own 2M FE buffer. Chips still work.'),
                 head('Building blocks'),
                 items(m('gunmetal_casing'), m('arms_machinery'), m('power_coil')),
                 text('20 Gunmetal Casings, 4 Arms Machinery and 2 Power Coils per machine.'),
                 head('Ports (automation)'),
                 text('The four **Arms Machinery** blocks become item ports: insert ingredients and pull products there. The two '
                      '**Power Coils** (top and bottom centre) take FE. The rest is casing.'),
                 text('Use any side of the machine like its normal screen. Break any block to turn it all back into blocks '
                      '(nothing is lost).'),
                 recipe(m('gunmetal_casing')), recipe(m('arms_machinery')), recipe(m('power_coil'))]
    for mb, (n, base, par, spd, en) in MULTIBLOCK_INFO.items():
        mb_blocks += [page, head(n), {'type': 'multiblock', 'core': m(base)},
                      text(f'Around a **{MACHINE_INFO[base][0]}**. Runs its recipes **{par} at a time**, **{spd:g}x** as fast, at '
                           f'{round(en * 100)}% of the energy per craft.')]
    chapter('multiblocks', 'Multiblocks', m('arms_machinery'), *mb_blocks)
    chapter('automation', 'Redstone and Automation', 'minecraft:comparator',
            text('Every Tycoon machine, multiblock, Gunsmith Bench, Drafting Table and Sentry Turret has a **redstone button** '
                 'in the top corner of its screen:'),
            text('- **Ignored**: always runs.'),
            text('- **Needs a signal**: runs only while powered by redstone.'),
            text('- **Stops on a signal**: runs only while not powered.'),
            text('A multiblock listens to a signal at any of its 27 blocks.'),
            head('Comparators'),
            text('A comparator next to a machine reads how full it is (inputs and output), next to a bench or Drafting Table '
                 'how full the output is, and next to a turret how much ammo it has. On a multiblock, any of its blocks works.'),
            head('Drafting Table jobs'),
            items(m('drafting_table')),
            text('**Right-click** a blueprint in the Drafting Table list to make it the table\'s automatic job. It draws one every '
                 'two seconds from the **Auto in** slots (hoppers and pipes fill them) into the **Auto out** slots (pull them '
                 'from below). Click the job icon to clear it.'),
            head('Gunsmith Bench'),
            text('Pipe a gun and a part in: the bench fits the part and puts out the gun and the old part.'))
    chapter('tablet', 'Tycoon Tablet', m('tycoon_tablet'),
            items(m('tycoon_tablet')),
            text('Your business in your pocket. Use it anywhere:'),
            text('- **Overview**: balance, rank progress, sales bonus, company account, income for the last 7 days and 24 hours, '
                 'and today\'s money by source (sales, crates, orders, bounties, market).'),
            text('- **Machines**: every machine, multiblock, generator, bench, Drafting Table, turret and Shipping Crate you own, '
                 'with what it is doing, its power, progress, where it is and how far. Problems first; filter for problems or turrets.'),
            text('- **Orders**: your delivery orders, progress and deadlines.'),
            text('Everything you place is yours. Blocks placed before you had a tablet join the list the first time you open them.'),
            text('Carry a tablet and it warns you in chat when a machine runs out of power or fills its output, when a turret runs '
                 'out of ammo, and about orders due today. The **bell** in the corner turns alerts off.'),
            recipe(m('tycoon_tablet')))
    chapter('blueprints', 'Blueprints', m('blueprint'),
            text('Every gun has one blueprint. It goes into the Arms Fabricator with the parts and is never used up.'),
            head('Drafting Table'),
            items(m('drafting_table')),
            text('Draws any blueprint from paper, blue dye and a few materials. Pick a tab or search, click a gun.'),
            text('Scrap: 4 paper, 1 dye, 2 iron. Standard: 6 paper, 1 dye, 2 gun steel. Military: 8 paper, 2 dye, 2 polymer, '
                 '1 gold. Elite: 8 paper, 2 dye, 2 alloy sheets, 1 diamond. Legendary: a Legendary Core and signature items.'),
            text('Other sources: the Shopkeeper, reverse-engineering a gun you own in the Arms Fabricator, and loot chests.'))
    chapter('guns', 'Building Guns', m('military_receiver'),
            text('In the Arms Fabricator: the blueprint plus **any** receiver, barrel (two for long guns), trigger group and '
                 'stock, and then recoil springs and frame sheets of the gun\'s tier (iron, gun steel, polymer or tactical alloy): '
                 'two of each for a handgun, three of each for a gun with a stock. Mix grades freely; the gun remembers its parts.'),
            head('Grades'),
            items(m('scrap_receiver'), m('standard_receiver'), m('military_receiver'), m('elite_receiver')),
            text('Scrap x0.90 damage, Standard x1.00, Military-Grade x1.10, Elite x1.20. Receiver and barrel count most. '
                 'Tinkers metal parts count as Standard to Elite; Chlorophyte as Elite.'),
            head('Selling'),
            text('The Arms Dealer pays 1.5x the parts\' value + $30 + 8% of the gun\'s list price. Better parts, better money.'),
            recipe(m('standard_receiver')))
    chapter('bench', 'Gunsmith Bench and Traits', m('gunsmith_bench'),
            items(m('gunsmith_bench')),
            text('Put a gun in the left slot and a part in the middle: the result swaps that part in (the old one comes back). '
                 'Upgrade a gun without rebuilding it.'),
            head('Material traits'),
            text('Tinkers\' metal parts (cobalt, manyullyn, hepatizon, queen\'s slime...) and elemental parts add traits that '
                 'stack up to level IV: fire, frost, chain lightning, soul drain, void marks and more. Hover a gun to see them.'),
            items(m('blaze_gun_barrel'), m('cryo_gun_barrel'), m('storm_gun_barrel'), m('soul_gun_barrel'), m('ender_gun_barrel')))
    chapter('special', 'Special Guns', gun(f'{CUSTOM_NS}:{LEGENDARY[0]["id"]}'),
            head('Tycoon Arms'),
            text('Original factory-line guns with their own models and tuned stats.'),
            items(*[gun(f'{CUSTOM_NS}:{a["id"]}') for a in TYCOON_ARMS]),
            head('Elemental Arms'),
            text('Built-in elements: blaze, cryo, storm, soul and ender.'),
            items(*[gun(f'{CUSTOM_NS}:{a["id"]}') for a in ELEMENTAL_ARMS]),
            head('Legendary'),
            text('Rank 4 blueprints, a Legendary Core and signature items. Much stronger, with special effects.'),
            items(*[gun(f'{CUSTOM_NS}:{a["id"]}') for a in LEGENDARY]))
    chapter('ammo', 'Ammo and Grenades', m('bullet_556x45'),
            text('Casings (Rifling Lathe) + bullet heads (Rifling Lathe) + powder (Arms Foundry) go into the Cartridge Loader. '
                 'Nitro Propellant gives the most rounds per batch. The Ammunition Plant multiblock loads 8 batches at once.'),
            items(m('pistol_casings'), m('rifle_casings'), m('heavy_casings'), m('shotgun_hulls'), m('smokeless_powder'),
                  m('nitro_propellant')),
            head('Carrying it'),
            items(m('ammo_pouch')),
            text('**Ammo Pouch**: holds 9 ammo boxes. Right-click it to open, or right-click a box onto it in your inventory. '
                 'Anywhere in your inventory it feeds the gun in your hand: when the magazine runs low and your pockets hold no '
                 'rounds that fit, a magazine\'s worth comes out of the pouch (backpacks work the same way, after pouches).'),
            head('Grenades'),
            items(*[m(g) for g in GRENADES]),
            *[text(f'**{v[0]}**: {v[-1]}') for g, v in GRENADES.items()])
    chapter('armor', 'Tactical Armour', m('tactical_vest'),
            items(*[m(f'{st}_{pc}') for st in ARMOR_SETS for pc in ARMOR_PIECES]),
            text('Tactical armour cuts bullet damage by 6% per piece and blast damage by 3%; Heavy Tactical by 10% and 6%. '
                 'A full heavy set shrugs off 40% of every bullet.'))
    chapter('chlorophyte', 'Chlorophyte', m('chlorophyte_ingot'),
            items(m('chlorophyte_ore'), m('raw_chlorophyte'), m('chlorophyte_ingot')),
            text('Found deep under jungles; below y=32 it slowly spreads into mud and moss. Chlorophyte parts count as Elite.'))
    chapter('structures', 'Structures and Loot', m('war_horn'),
            text('Gun shops, military bunkers, smuggler camps, Nether forges, frozen outposts and buried arms vaults hold '
                 'loot chests with blueprints, parts, ammo and cash. Treasure maps in those chests lead to buried arms vaults.'),
            items(m('blueprint'), m('cash_bundle'), m('frag_grenade'), m('war_horn')))
    chapter('enemies', 'Armed Undead', m('soldier_zombie_spawn_egg'),
            text('The dead carry real guns. They keep their distance, strafe, fire in bursts, reload, and club you up close. '
                 'Every kill pays a bounty; they drop rounds, sometimes their gun, parts and blueprints.'),
            head('They fight as a squad'),
            text('After a burst, or when you hit them, the lighter kinds duck behind **cover** you cannot see past, reload there '
                 'and step out to the side to shoot again: watch the corners. In a group of three or more, one in three '
                 '**barks** and goes **round your flank** while the rest keep you busy, so listen for the call and check your '
                 'sides. One that sees you calls the others near it. Duck out of sight and they move up to where they last saw '
                 'you, then search; hide behind a wall for a few seconds and a soldier may lob a **frag grenade** at the corner '
                 'you went round. Juggernauts, Demolishers and bosses never hide: they stand and fight.'),
            *[x for eid, (en, carries, where, bounty) in ENEMIES.items()
              for x in (head(en), items(m(f'{eid}_spawn_egg')), text(f'{carries}. {where}. Bounty ${bounty}.'))])
    chapter('hordes', 'Horde Nights', m('war_horn'),
            text('On horde nights (every 7th night by default; the first can come later), at dusk, waves of armed undead come '
                 'for every player in the Overworld, each bigger than the last. Hordes start small and grow slowly: 2 waves the '
                 'first time, one more every second horde night, and the waves themselves grow each time.'),
            text('Shock Troopers join from the 2nd horde night, Juggernauts and Soul Reapers from the 3rd, Blaze Troopers and '
                 'Frost Raiders from the 4th, Demolishers from the 5th.'),
            text('A horde of 4 or more waves ends with a boss: the **Warlord**, or from day 55 (and in hordes of 7+ waves) the '
                 '**Overlord**, with grenade barrages, elite reinforcements and a shield when wounded. A boss bar counts what is left.'),
            text('Each wave you clear pays $100 x the wave number. Survive the whole horde for a roll on the reward table: '
                 'blueprints up to Legendary, ammo, grenades, cash.'),
            text('You can\'t sleep through a horde night. If everyone dies or runs more than 160 blocks away for 30 seconds, '
                 'the horde wins.'),
            items(m('war_horn')),
            text('A **War Horn** starts a horde on you whenever you like.'))
    chapter('defence', 'Sentry Turrets', m('sentry_turret'),
            items(m('sentry_turret')),
            text('A turret holds one of **your** guns and fires it through TaCZ at hostile mobs within 24 blocks: the gun\'s own '
                 'damage, sound and fire rate, at 75% damage. It never targets players.'),
            text('Put a gun in the big slot and its ammo (loose rounds or filled ammo boxes) in the six slots. It reloads '
                 'itself, needs 40 FE per shot, and turns to face whatever it aims at.'),
            text('Hoppers and pipes can feed it a gun and ammo and take out spent ammo boxes; any FE cable powers it. '
                 'Redstone can switch it on or off, and a comparator reads its ammo.'),
            text('Turret kills of armed undead pay the owner half the bounty (all of it with a Defence License).'),
            recipe(m('sentry_turret')))
    chapter('fortify', 'Fortify the Base', m('reinforced_concrete'),
            text('From the **second horde night**, armed undead that cannot reach you look for a **door** and beat it down: you '
                 'see the cracks spread and hear them hammering. They only break wooden doors, never iron doors, the Steel Gate '
                 'or any other block. Juggernauts, demolishers and bosses break a door twice as fast.'),
            items(m('reinforced_concrete'), m('steel_gate'), m('sandbags'), m('wooden_barricade')),
            text('The **Steel Gate** is a door you open by hand that mobs cannot open and the horde cannot beat down. '
                 '**Reinforced Concrete** is untouched by explosions. **Sandbags** and **Wooden Barricades** are cheap cover that '
                 'grenades barely scratch.'),
            recipe(m('reinforced_concrete')), recipe(m('steel_gate')), recipe(m('sandbags')), recipe(m('wooden_barricade')),
            head('Wire and mines'),
            items(m('barbed_wire'), m('landmine'), m('claymore')),
            text('**Barbed Wire** slows everything that walks into it and cuts hostile mobs every second. Mobs walk round it while '
                 'they can, so it funnels a horde into a kill zone. Vehicles crush it.'),
            text('A **Landmine** goes off when a hostile mob or a zombie vehicle steps on it; players walk over it safely. A '
                 '**Claymore** faces the way you look when you place it and fires a cone of fragments 9 blocks out when a hostile mob '
                 'walks in front of it. Neither damages your blocks.'),
            recipe(m('barbed_wire')), recipe(m('landmine')), recipe(m('claymore')),
            head('Spotlights'),
            items(m('spotlight')),
            text('A **Spotlight** on FE sweeps the dark at night and during waves, locks onto the nearest hostile mob it can see '
                 '(40 blocks), follows it and gives it a glowing outline every player can see, through walls. Redstone turns it off.'),
            recipe(m('spotlight')))
    chapter('events', 'World Events', m('field_radio'),
            text('Between horde nights the radio is busy. Every 14 to 24 minutes something happens 60 to 130 blocks from a player:'),
            text('**Supply Drop**: a crate on a parachute with red smoke. '
                 '**Outbreak** (day 5+): a **Zombie Nest** that keeps sending armed undead until destroyed. **Zombie Convoy** '
                 '(day 10+): zombie-crewed vehicles guarding a cargo crate.'),
            text('Each is announced in chat with its distance and direction, and a compass at the top of the screen points to it. '
                 'Armed undead turn up when you get close. The first player to open the **Supply Crate** (or destroy the nest) '
                 'secures the event and its cash reward. Supply crates only give, and vanish once emptied. Events last 20 minutes and '
                 'never happen on horde nights; when one is over, the world goes back to how it was.'),
            items(m('field_radio'), m('supply_crate'), m('zombie_nest')),
            text('The **Field Radio** lists every event around you on a radar, with its distance, time left and reward. Click one '
                 'and the compass points to it.'),
            recipe(m('field_radio')),
            head('The wasteland'),
            text('Ruined houses, gas stations, military roadblocks, quarantine camps and old crash sites dot the world. Their '
                 'chests hold supplies, and the burnt-out **wrecks** beside them can be stripped once for parts, fuel and ammo '
                 '(use them). Survivors left journals in them: read them for what happened here.'))
    chapter('support', 'Fire Support', m('airstrike_marker'),
            text('Money buys firepower. The Shopkeeper sells **smoke markers**: throw one like a grenade, and when it pops, '
                 'whatever it calls for comes down on its smoke. A strike takes a few seconds to arrive, and you can call one '
                 'every 45 seconds.'),
            items(m('supply_flare'), m('artillery_marker'), m('airstrike_marker'), m('uav_uplink')),
            text('**Supply Drop Flare** (green smoke): a crate of ammunition, food, grenades and a few defences parachutes onto it. '
                 '**Artillery Marker** (orange): a dozen shells land within 9 blocks over ten seconds. **Airstrike Marker** (red): '
                 'an attack jet makes one bombing run through the smoke, along the line from you to it, so throw it ahead of you.'),
            text('Bombs and shells do not break blocks and do not hurt players, villagers, pets, vehicles or the loot on the '
                 'ground (both configurable). The **UAV Uplink** marks every hostile within 96 blocks with a glowing outline, '
                 'through walls, for 30 seconds.'),
            head('Night operations'),
            items(m('tactical_flashlight')),
            text('A **Tactical Flashlight** lights up whatever it points at, up to 32 blocks away, from either hand: keep it in '
                 'your off hand while you shoot. Right-click to switch it on and off.'),
            recipe(m('tactical_flashlight')),
            text('Some nights a **Dead Fog** rolls in: you cannot see 20 blocks, and extra dead walk in it until dawn. Heavy '
                 'tactical helmets with night vision show the dark in green (the overlay can be switched off with a key).'),
            head('Weapon mastery'),
            text('Every gun counts its kills. At 25, 100, 250 and 750 kills it earns **Bronze**, **Silver**, **Gold** and '
                 '**Diamond** mastery, shown on its tooltip. A Silver gun hits 3% harder, Gold 6% and Diamond 10%.'),
            head('Combat awareness'),
            text('Red marks around your crosshair point to whatever just hit you. Below three hearts the screen edges pulse '
                 'red and you hear your heart. Playing with friends? Press **Ping** (mouse button 4; change it in Controls) '
                 'to mark the spot you look at, or an enemy, for everyone near you: enemies are marked red and followed.'))
    chapter('finale', 'Operation Last Stand', m('evac_beacon'),
            items(m('intel_dossier'), m('evac_codes'), m('evac_beacon'), m('last_stand_medal')),
            text('The way out. Warlords, Overlords, some demolishers and juggernauts, and the chests of bunkers, armouries and '
                 'vaults carry **Intel Dossiers**. Read them (use) for the story; eight and a sheet of paper make the **Evac Codes**.'),
            recipe(m('evac_codes')),
            text('The codes go into an **Evac Beacon**, with the best hardware you can build. Place it under open sky with room '
                 'around it, and use it twice to confirm (it costs money: see the server config).'),
            recipe(m('evac_beacon')),
            head('The final siege'),
            text('Night falls at once and ten waves come for the beacon, zombie vehicles from the second, a Warlord halfway and the '
                 'Overlord last. Stay within 64 blocks of the beacon: if nobody holds it for 30 seconds, it burns out. Nobody sleeps.'),
            text('At dawn (or when the last wave dies) the helicopter comes. Its door gunners clear what is left; get in by using it '
                 'or standing by its doors. When it lifts off, the credits roll and you get the **Last Stand Medal**.'),
            text('After the first evacuation the world goes on in endless mode: horde bounties pay double.'))
    chapter('vehicles', 'Armoured Vehicles', m('battle_tank_kit'),
            items(*[m(f'{v}_kit') for v in VEHICLES]),
            text('Buy a kit from the Shopkeeper or build one in a **Vehicle Bay**. Use the kit on the ground to deploy it; '
                 'sneak-use an empty hand on the vehicle to pack it back up (armour, fuel and ammo are kept).'),
            *[text(f'**{v[0]}**: {v[-1]}') for v in VEHICLES.values()],
            head('Driving and fighting'),
            text('Right-click to get in. WASD drives, Space brakes, Shift gets out, and the *Switch vehicle seat* key (X) moves '
                 'you to the next free seat. The gunner aims with the mouse: left click fires the main gun, right click the '
                 'coaxial MG. With no gunner aboard, the driver works the guns. The tank commander mans the roof MG.'),
            text('Crew in armoured seats are safe from bullets and blasts; the vehicle takes the hits. Technical crews and the '
                 'utility truck gunner are exposed. Vehicles run mobs over.'),
            head('Fuel, ammo and repairs'),
            items(m('fuel_canister'), m('tank_shell'), m('autocannon_rounds'), m('hmg_belt'), m('vehicle_repair_kit')),
            text('Right-click a vehicle with fuel (Fuel Canisters, or diesel, gasoline and biodiesel buckets from other mods), '
                 'ammo (sneak to load the stack) or a repair kit. Crew also reload from their own inventory.'),
            head('Building'),
            items(m('vehicle_bay'), *[m(p) for p in VEHICLE_PARTS]),
            text('The Arms Fabricator makes the parts; the Vehicle Bay puts them together.'),
            recipe(m('vehicle_bay')),
            head('Zombie vehicles'),
            text('From horde night 21 zombie crews bring technicals, a week later utility trucks, then APCs, and finally a '
                 'tank on the last wave. Their gunners show the same red alert icon as the armed undead, so you can see each shot '
                 'coming. Kill the gunner of a light vehicle to silence it. Wrecks drop vehicle parts and ammo.'))
    chapter('tips', 'Commands and Tips', 'minecraft:command_block',
            text('**/tycoon balance**, **/tycoon pay <player> <amount>**, **/tycoon top**.'),
            text('**/tycoon orders**, **/tycoon market**, **/tycoon company**, **/tycoon prestige**.'),
            text('Press **L** for the Tycoon advancements: money, machines, hordes, turrets, orders and more.'),
            text('Admins: **/tycoon admin** (give, take, set, reset) and **/tycoon wave start|stop|status**.'),
            text('Everything is in tacztycoon-common.toml: prices, rank bonus, enemy damage, horde nights, natural spawns.'),
            text('Lost this book? Craft one from a book and an iron ingot, or buy it from the Shopkeeper.'),
            recipe(m('tycoon_manual')))
    os.makedirs(os.path.join(ASSETS, 'manual'), exist_ok=True)
    write_json(os.path.join(ASSETS, 'manual/en_us.json'), OrderedDict([
        ('title', 'Field Manual'), ('subtitle', 'TaCZ Tycoon Edition'),
        ('intro', 'Make guns, sell guns, survive the guns pointed back at you. Pick a chapter.'),
        ('chapters', chapters)]))


QUEST_LANG = {
    'quest.tacztycoon.title': 'FIELD OPS // QUEST LOG',
    'quest.tacztycoon.toast': 'QUEST COMPLETE',
    'quest.tacztycoon.empty': 'No quests on this server.',
    'message.tacztycoon.backpack_ammo': '+%s %s from your %s',
    'message.tacztycoon.backpack_full': 'Your %2$s has %1$s, but your pockets are full: free a slot so the gun can reload from it',
    'quest.tacztycoon.search': 'Search quests',
    'quest.tacztycoon.chapters': 'CHAPTERS',
    'quest.tacztycoon.next': 'NEXT OBJECTIVE \u25b6',
    'quest.tacztycoon.next_short': 'NEXT \u25b6',
    'quest.tacztycoon.claim_all_short': 'CLAIM %s',
    'quest.tacztycoon.title_short': 'FIELD OPS',
    'quest.tacztycoon.claim_all': 'CLAIM ALL (%s)',
    'quest.tacztycoon.claim': 'CLAIM REWARDS',
    'quest.tacztycoon.track': 'PIN TO SCREEN',
    'quest.tacztycoon.untrack': 'UNPIN',
    'quest.tacztycoon.tick': 'DONE',
    'quest.tacztycoon.needs': 'Finish these first:',
    'quest.tacztycoon.objectives': 'OBJECTIVES',
    'quest.tacztycoon.rewards': 'REWARDS',
    'quest.tacztycoon.state.locked': 'LOCKED',
    'quest.tacztycoon.state.available': 'READY',
    'quest.tacztycoon.state.progress': 'IN PROGRESS',
    'quest.tacztycoon.state.claimable': 'REWARD WAITING',
    'quest.tacztycoon.state.done': 'COMPLETE',
    'quest.tacztycoon.task.item': 'Have %s \u00d7 %s',
    'quest.tacztycoon.task.any': 'any %s',
    'quest.tacztycoon.task.kill': 'Kill %s \u00d7 %s',
    'quest.tacztycoon.task.advancement': 'Advancement: %s',
    'quest.tacztycoon.task.dimension': 'Travel to %s',
    'quest.tacztycoon.task.check': 'Read this, then tick it',
    'quest.tacztycoon.tracker_done': 'Done! Claim it in the quest book (%s)',
    'quest.tacztycoon.tracker_adv': 'Earn the advancement',
    'quest.tacztycoon.tracker_dim': 'Get there',
    'quest.tacztycoon.tracker_check': 'Read and tick it in the book',
    'key.tacztycoon.quests': 'Open the quest book',
    'item.tacztycoon.quest_log': 'Field Ops Tablet',
    'item.tacztycoon.quest_log.desc': 'Your quest book. Use it, or press U.',
}
LANG.update(QUEST_LANG)


def tycoon_quest_chapter():
    """The mod's own quest chapter (for worlds without a modpack's quests): the advancement tree as quests, a cash reward
    for each (more for goals and challenges). A modpack can replace it with data/tacztycoon/tycoon_quests/tycoon.json."""
    kids = OrderedDict()
    for aid, (par, icon, title, desc, frame, crit) in ADVANCEMENTS.items():
        kids.setdefault(par, []).append(aid)
    pos = {}
    row = [0]

    def place(aid, depth):
        children = kids.get(aid, [])
        if not children:
            pos[aid] = (depth, row[0])
            row[0] += 1
            return pos[aid][1]
        ys = [place(c, depth + 1) for c in children]
        pos[aid] = (depth, (min(ys) + max(ys)) / 2)
        return pos[aid][1]
    for root in kids.get(None, []):
        place(root, 0)
    quests = []
    for aid, (par, icon, title, desc, frame, crit) in ADVANCEMENTS.items():
        if aid not in pos:
            continue
        x, y = pos[aid]
        reward = {'task': 100, 'goal': 500, 'challenge': 2000}.get(frame, 100)
        quests.append(OrderedDict([('id', aid), ('x', x), ('y', y), ('icon', icon), ('title', title), ('subtitle', ''),
                                   ('text', [desc]), ('needs', [par] if par else []),
                                   ('tasks', [{'type': 'advancement', 'id': f'{MODID}:main/{aid}'}]),
                                   ('rewards', [{'type': 'cash', 'count': reward}])]))
    return OrderedDict([('id', 'tycoon'), ('title', 'TaCZ Tycoon'), ('icon', f'{MODID}:tycoon_manual'), ('order', 50), ('quests', quests)])


def write_finale(write_3d, item_model, tex_dir):
    """Operation Last Stand: the item sprites and the Evac Beacon's model."""
    paper = TX.pal('#2e2410', '#8a6c38', '#c9a463', '#e2c48a', '#f6ecd6', k='#3a3a3a',
                   extra={'R': '#b3261e', 'r': '#7a1712', 'q': '#9a9a8a'})
    card = TX.pal('#0d0f12', '#1f242b', '#30373f', '#4a535e', '#c8d0da', a='#8a6a1e', A='#c49a32', B='#f0cf6a',
                  extra={'R': '#c0302a', 'r': '#7c1a15'})
    gold = TX.pal('#2a1a04', '#6a4a10', '#a07020', '#d8a840', '#fff0b0', a='#8a5a10', A='#d8a030', B='#ffe080', w='#f0f0f0',
                  extra={'r': '#a01818', 'R': '#d03030'})
    for iid, img in (('intel_dossier', TX.intel_dossier().render(paper)), ('evac_codes', TX.evac_codes().render(card)),
                     ('last_stand_medal', TX.last_stand_medal().render(gold))):
        img.save(os.path.join(tex_dir, f'{iid}.png'))
        item_model(iid)
    write_3d('evac_beacon', M3.EVAC_BEACON, False)


def write_wasteland(write_3d, item_model, tex_dir, bdir, mdir, self_drop):
    """Base defence and world events: block textures and models, block drops, the parachute, the radio, damage types and tags."""
    def cube(bid, img):
        img.save(os.path.join(bdir, f'{bid}.png'))
        write_json(os.path.join(ASSETS, f'blockstates/{bid}.json'), {'variants': {'': {'model': f'{MODID}:block/{bid}'}}})
        write_json(os.path.join(ASSETS, f'models/block/{bid}.json'), {'parent': 'minecraft:block/cube_all',
                                                                     'textures': {'all': f'{MODID}:block/{bid}'}})
        write_json(os.path.join(ASSETS, f'models/item/{bid}.json'), {'parent': f'{MODID}:block/{bid}'})
        self_drop(bid)

    cube('sandbags', WL.sandbags())
    cube('wooden_barricade', WL.wooden_barricade())
    cube('reinforced_concrete', WL.reinforced_concrete())
    # barbed wire: two crossed planes, cut out
    WL.barbed_wire().save(os.path.join(bdir, 'barbed_wire.png'))
    write_json(os.path.join(ASSETS, 'blockstates/barbed_wire.json'), {'variants': {'': [{'model': f'{MODID}:block/barbed_wire'},
                                                                                         {'model': f'{MODID}:block/barbed_wire', 'y': 90}]}})
    write_json(os.path.join(ASSETS, 'models/block/barbed_wire.json'), {'parent': 'minecraft:block/cross', 'render_type': 'minecraft:cutout',
                                                                        'textures': {'cross': f'{MODID}:block/barbed_wire'}})
    write_json(os.path.join(ASSETS, 'models/item/barbed_wire.json'), {'parent': 'minecraft:item/generated',
                                                                       'textures': {'layer0': f'{MODID}:block/barbed_wire'}})
    self_drop('barbed_wire')
    # the steel gate: a door
    WL.steel_gate(False).save(os.path.join(bdir, 'steel_gate_bottom.png'))
    WL.steel_gate(True).save(os.path.join(bdir, 'steel_gate_top.png'))
    WL.steel_gate_item().save(os.path.join(tex_dir, 'steel_gate.png'))
    item_model('steel_gate')
    for half in ('bottom', 'top'):
        for hinge in ('left', 'right'):
            for opn in ('', '_open'):
                name = f'steel_gate_{half}_{hinge}{opn}'
                write_json(os.path.join(ASSETS, f'models/block/{name}.json'), {
                    'parent': f'minecraft:block/door_{half}_{hinge}{opn}', 'render_type': 'minecraft:cutout',
                    'textures': {'bottom': f'{MODID}:block/steel_gate_bottom', 'top': f'{MODID}:block/steel_gate_top'}})
    variants = OrderedDict()
    rot = {'east': 0, 'south': 90, 'west': 180, 'north': 270}
    for facing in ('east', 'north', 'south', 'west'):
        for half, hh in (('lower', 'bottom'), ('upper', 'top')):
            for hinge in ('left', 'right'):
                for opn in ('false', 'true'):
                    if opn == 'false':
                        model, y = f'steel_gate_{hh}_{hinge}', rot[facing]
                    else:
                        model = f'steel_gate_{hh}_{"right" if hinge == "left" else "left"}_open'
                        y = (rot[facing] + (90 if hinge == 'left' else 270)) % 360
                    v = OrderedDict([('model', f'{MODID}:block/{model}')])
                    if y:
                        v['y'] = y
                    variants[f'facing={facing},half={half},hinge={hinge},open={opn}'] = v
    write_json(os.path.join(ASSETS, 'blockstates/steel_gate.json'), {'variants': variants})
    write_json(os.path.join(DATA, 'loot_tables/blocks/steel_gate.json'), {
        'type': 'minecraft:block',
        'pools': [{'rolls': 1, 'bonus_rolls': 0, 'entries': [{'type': 'minecraft:item', 'name': m('steel_gate'), 'conditions': [
            {'condition': 'minecraft:block_state_property', 'block': m('steel_gate'), 'properties': {'half': 'lower'}}]}],
                   'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
    # 3D: landmine, claymore (faces), spotlight (base + turning yoke + tilting lamp), supply crate, zombie nest
    def simple_3d(mid, boxes, variants_):
        M3.validate(boxes)
        res = M3.build(mid, boxes)
        res['off'].save(os.path.join(mdir, f'{mid}.png'))
        tex = f'{MODID}:block/machines/{mid}'
        tex_on = tex
        if res['on'] is not None:
            res['on'].save(os.path.join(mdir, f'{mid}_on.png'))
            write_json(os.path.join(mdir, f'{mid}_on.png.mcmeta'), {'animation': {'frametime': 3}})
            tex_on = f'{MODID}:block/machines/{mid}_on'
        return res, tex, tex_on

    write_3d('claymore', M3.CLAYMORE, False)
    res, tex, tex_on = simple_3d('landmine', M3.LANDMINE, None)
    write_json(os.path.join(ASSETS, 'models/block/landmine.json'), res['model'](lambda b: True, tex))
    write_json(os.path.join(ASSETS, 'models/item/landmine.json'), res['model'](lambda b: True, tex, parent='minecraft:block/block'))
    write_json(os.path.join(ASSETS, 'blockstates/landmine.json'), {'variants': {'': {'model': f'{MODID}:block/landmine'}}})
    self_drop('landmine')
    res, tex, tex_on = simple_3d('tesla_coil', M3.TESLA_COIL, None)
    write_json(os.path.join(ASSETS, 'models/block/tesla_coil.json'), res['model'](lambda b: True, tex))
    write_json(os.path.join(ASSETS, 'models/block/tesla_coil_on.json'), res['model'](lambda b: True, tex_on, glow=True))
    write_json(os.path.join(ASSETS, 'models/item/tesla_coil.json'), res['model'](lambda b: True, tex, parent='minecraft:block/block'))
    write_json(os.path.join(ASSETS, 'blockstates/tesla_coil.json'), {'variants': {'lit=false': {'model': f'{MODID}:block/tesla_coil'},
                                                                                   'lit=true': {'model': f'{MODID}:block/tesla_coil_on'}}})
    self_drop('tesla_coil')
    res, tex, tex_on = simple_3d('spotlight', M3.SPOTLIGHT, None)
    write_json(os.path.join(ASSETS, 'models/block/spotlight.json'), res['model'](lambda b: not b.part, tex))
    write_json(os.path.join(ASSETS, 'models/block/spotlight_head.json'), res['model'](lambda b: b.part == 'head', tex))
    write_json(os.path.join(ASSETS, 'models/block/spotlight_lamp.json'), res['model'](lambda b: b.part == 'lamp', tex))
    write_json(os.path.join(ASSETS, 'models/block/spotlight_lamp_on.json'), res['model'](lambda b: b.part == 'lamp', tex_on, glow=True))
    write_json(os.path.join(ASSETS, 'models/item/spotlight.json'), res['model'](lambda b: True, tex, parent='minecraft:block/block'))
    write_json(os.path.join(ASSETS, 'blockstates/spotlight.json'), {'variants': {'lit=false': {'model': f'{MODID}:block/spotlight'},
                                                                                  'lit=true': {'model': f'{MODID}:block/spotlight'}}})
    self_drop('spotlight')
    res, tex, tex_on = simple_3d('supply_crate', M3.SUPPLY_CRATE, None)
    write_json(os.path.join(ASSETS, 'models/block/supply_crate.json'), res['model'](lambda b: not b.part, tex))
    signal = res['model'](lambda b: True, tex_on, glow=True)
    write_json(os.path.join(ASSETS, 'models/block/supply_crate_signal.json'), signal)
    write_json(os.path.join(ASSETS, 'models/item/supply_crate.json'), res['model'](lambda b: not b.part, tex, parent='minecraft:block/block'))
    write_json(os.path.join(ASSETS, 'blockstates/supply_crate.json'), {'variants': {
        'signal=false': {'model': f'{MODID}:block/supply_crate'}, 'signal=true': {'model': f'{MODID}:block/supply_crate_signal'}}})
    res, tex, tex_on = simple_3d('zombie_nest', M3.ZOMBIE_NEST, None)
    write_json(os.path.join(ASSETS, 'models/block/zombie_nest.json'), res['model'](lambda b: True, tex_on, glow=True))
    write_json(os.path.join(ASSETS, 'models/item/zombie_nest.json'), res['model'](lambda b: True, tex, parent='minecraft:block/block'))
    write_json(os.path.join(ASSETS, 'blockstates/zombie_nest.json'), {'variants': {'': {'model': f'{MODID}:block/zombie_nest'}}})
    # the radio and the parachute
    WL.field_radio().save(os.path.join(tex_dir, 'field_radio.png'))
    item_model('field_radio')
    WL.ammo_pouch().save(os.path.join(tex_dir, 'ammo_pouch.png'))
    item_model('ammo_pouch')
    # the Tactical Flashlight's light: an invisible block (no item)
    write_json(os.path.join(ASSETS, 'blockstates/flashlight_glow.json'), {'variants': {'': {'model': f'{MODID}:block/flashlight_glow'}}})
    write_json(os.path.join(ASSETS, 'models/block/flashlight_glow.json'), {'textures': {'particle': 'minecraft:block/glass'}})
    LANG['block.tacztycoon.flashlight_glow'] = 'Flashlight Glow'
    LANG['key.tacztycoon.ping'] = 'Ping (mark a spot or an enemy)'
    LANG['ping.tacztycoon.enemy'] = 'ENEMY  %sm'
    LANG['ping.tacztycoon.spot'] = '%s  %sm'
    # night-vision goggles: twin-tube vignette and scanlines over the green tint (client/nightops/NightOpsClient.java)
    gdir = os.path.join(ASSETS, 'textures/gui')
    os.makedirs(gdir, exist_ok=True)
    nvg = Image.new('RGBA', (256, 256), (0, 0, 0, 0))
    px = nvg.load()
    for y in range(256):
        for x in range(256):
            u, v = (x + 0.5) / 128.0 - 1.0, (y + 0.5) / 128.0 - 1.0
            # two overlapping tubes, wider than tall
            d = min(math.hypot((u + 0.33) / 0.86, v / 0.98), math.hypot((u - 0.33) / 0.86, v / 0.98))
            edge = min(1.0, max(0.0, (d - 0.78) / 0.2))
            a = int(255 * edge ** 1.4)
            line = 26 if y % 3 == 0 else 0
            g = int(((x * 73856093) ^ (y * 19349663)) % 9)
            px[x, y] = (0, 10 + g, 0, max(a, line + g))
    nvg.save(os.path.join(gdir, 'nvg.png'))
    # low health: a red vignette, pulsed with the heartbeat (client/combat/CombatHud.java)
    low = Image.new('RGBA', (256, 256), (0, 0, 0, 0))
    lp_ = low.load()
    for y in range(256):
        for x in range(256):
            u, v = (x + 0.5) / 128.0 - 1.0, (y + 0.5) / 128.0 - 1.0
            d = math.hypot(u * 0.92, v * 1.05)
            e = min(1.0, max(0.0, (d - 0.55) / 0.6))
            # veins: a little noise at the edge
            nz = (((x * 92837111) ^ (y * 689287499)) >> 7) % 23 / 23.0
            a = int(235 * (e ** 1.8) * (0.85 + 0.15 * nz))
            lp_[x, y] = (150 + int(60 * e), 4, 6, a)
    low.save(os.path.join(gdir, 'low_health.png'))
    # the Tactical Flashlight shows a lit lens when switched on (item property tacztycoon:on, client/ClientModEvents.java)
    WL.tactical_flashlight(True).save(os.path.join(tex_dir, 'tactical_flashlight_on.png'))
    item_model('tactical_flashlight_on')
    write_json(os.path.join(ASSETS, 'models/item/tactical_flashlight.json'), {
        'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{MODID}:item/tactical_flashlight'},
        'overrides': [{'predicate': {f'{MODID}:on': 1}, 'model': f'{MODID}:item/tactical_flashlight_on'}]})
    edir = os.path.join(ASSETS, 'textures/entity')
    os.makedirs(edir, exist_ok=True)
    WL.parachute().save(os.path.join(edir, 'parachute.png'))
    # damage types, tags
    for dt, scale in (('barbed_wire', 'when_caused_by_living_non_player'), ('claymore', 'when_caused_by_living_non_player')):
        write_json(os.path.join(DATA, f'damage_type/{dt}.json'), {'message_id': f'{MODID}.{dt}', 'scaling': scale, 'exhaustion': 0.1})
    write_json(os.path.join(RES, 'data/minecraft/tags/damage_type/is_explosion.json'), {'replace': False, 'values': [m('claymore')]})
    write_json(os.path.join(RES, 'data/minecraft/tags/damage_type/no_knockback.json'), {'replace': False, 'values': [m('barbed_wire')]})
    write_json(os.path.join(DATA, 'tags/blocks/horde_proof.json'), {'replace': False, 'values': [
        m('reinforced_concrete'), m('steel_gate'), m('evac_beacon'), 'minecraft:iron_door', 'minecraft:iron_trapdoor', 'minecraft:iron_bars',
        'minecraft:obsidian', 'minecraft:crying_obsidian', 'minecraft:reinforced_deepslate', 'minecraft:bedrock']})
    write_json(os.path.join(DATA, 'tags/blocks/horde_tough.json'), {'replace': False, 'values': []})  # doors that take 4x as long
    write_json(os.path.join(RES, 'data/minecraft/tags/blocks/mineable/shovel.json'), {'replace': False, 'values': [m('sandbags')]})
    write_json(os.path.join(RES, 'data/minecraft/tags/blocks/needs_iron_tool.json'), {'replace': False, 'values': [m('reinforced_concrete'),
                                                                                                                 m('steel_gate')]})
    write_json(os.path.join(RES, 'data/minecraft/tags/blocks/doors.json'), {'replace': False, 'values': [m('steel_gate')]})
    write_json(os.path.join(RES, 'data/minecraft/tags/items/doors.json'), {'replace': False, 'values': [m('steel_gate')]})


def write_v7(write_3d, item_model, tex_dir):
    """Sentry Turret, Order Board and Trading Post models, license icons, sounds.json, advancements, the order pool."""
    write_3d('sentry_turret', M3.TURRET, False)
    write_3d('order_board', M3.ORDER_BOARD, False)
    write_3d('trading_post', M3.TRADING_POST, False)
    for lid, (ln, ld, seal, ribbon, price, rank) in LICENSES.items():
        TX.license_paper(seal, ribbon).save(os.path.join(tex_dir, f'{lid}.png'))
        item_model(lid)
    # warning particles (the armed undead's aim laser, danger rings): one soft white dot, tinted in code
    pdir = os.path.join(ASSETS, 'textures/particle')
    os.makedirs(pdir, exist_ok=True)
    dot = Image.new('RGBA', (8, 8), (0, 0, 0, 0))
    for y in range(8):
        for x in range(8):
            d = math.hypot(x - 3.5, y - 3.5) / 3.6
            if d < 1.0:
                dot.putpixel((x, y), (255, 255, 255, int(255 * min(1.0, (1.0 - d) * 1.8))))
    dot.save(os.path.join(pdir, 'warning_dot.png'))
    for ptype in ('danger_ring', 'tracer'):
        write_json(os.path.join(ASSETS, f'particles/{ptype}.json'), {'textures': [f'{MODID}:warning_dot']})
    # the aim alert: a small red warning sign with a white "!" (brighter, white-rimmed once the aim has locked)
    for ptype, rim in (('aim_alert', False), ('aim_alert_lock', True)):
        TX.aim_alert(rim).save(os.path.join(pdir, f'{ptype}.png'))
        write_json(os.path.join(ASSETS, f'particles/{ptype}.json'), {'textures': [f'{MODID}:{ptype}']})
    for old in ('aim_laser', 'aim_lock'):
        if os.path.exists(os.path.join(ASSETS, f'particles/{old}.json')):
            os.remove(os.path.join(ASSETS, f'particles/{old}.json'))
    write_json(os.path.join(ASSETS, 'particles/marker_smoke.json'), {'textures': [f'minecraft:big_smoke_{i}' for i in range(12)]})
    # sounds (the .ogg files come from tools/sounds.py)
    sounds = OrderedDict()
    for snd, sub in SOUND_SUBTITLES.items():
        sounds[snd] = {'subtitle': f'subtitles.{MODID}.{snd}', 'sounds': [{'name': f'{MODID}:{snd}'}]}
    # vehicles: outside recordings, cut by tools/vehicle_sounds.py (they replace the synthesized engines and guns)
    vpath = os.path.join(os.path.dirname(__file__), 'data', 'vehicle_sounds.json')
    if os.path.exists(vpath):
        for ev, spec in json.load(open(vpath)).items():
            sounds[ev] = {'subtitle': f'subtitles.{MODID}.{ev}',
                          'sounds': [dict({'name': f'{MODID}:{f}'}, **({} if spec['loop'] else {'attenuation_distance': 64}))
                                     for f in spec['files']]}
            LANG[f'subtitles.{MODID}.{ev}'] = spec['subtitle']
    sounds['music.horde_night'] = {'sounds': [{'name': f'{MODID}:music/horde_night', 'stream': True}]}
    write_json(os.path.join(ASSETS, 'sounds.json'), sounds)
    if not os.path.exists(os.path.join(ASSETS, 'sounds', 'music', 'horde_night.ogg')):
        raise SystemExit('missing horde-night music (run tools/music.py)')
    # the blood moon of horde nights (client/HordeAtmosphere.java)
    edir = os.path.join(ASSETS, 'textures/environment')
    os.makedirs(edir, exist_ok=True)
    TX.blood_moon().save(os.path.join(edir, 'blood_moon.png'))
    missing = [snd for snd in SOUND_SUBTITLES if not os.path.exists(os.path.join(ASSETS, 'sounds', f'{snd}.ogg'))]
    if missing:
        raise SystemExit(f'missing sounds (run tools/sounds.py): {missing}')
    # the armed undead as an entity tag (advancements)
    write_json(os.path.join(DATA, 'tags/entity_types/armed_undead.json'),
               {'replace': False, 'values': [f'{MODID}:{eid}' for eid in ENEMIES]})
    # delivery order pool
    write_json(os.path.join(DATA, 'tycoon_orders/default.json'), OrderedDict([('orders', ORDER_POOL)]))
    # advancements
    for aid, (parent, icon, title, desc, frame, crit) in ADVANCEMENTS.items():
        adv = OrderedDict()
        if parent:
            adv['parent'] = f'{MODID}:main/{parent}'
        icon_json = {'item': icon.split('{', 1)[0]}
        if '{' in icon:
            icon_json['nbt'] = '{' + icon.split('{', 1)[1]
        display = OrderedDict([('icon', icon_json),
                               ('title', {'translate': f'advancements.{MODID}.{aid}.title'}),
                               ('description', {'translate': f'advancements.{MODID}.{aid}.description'}),
                               ('frame', frame), ('show_toast', parent is not None), ('announce_to_chat', parent is not None),
                               ('hidden', False)])
        if not parent:
            display['background'] = f'{MODID}:textures/block/gunmetal_casing.png'
        adv['display'] = display
        adv['criteria'] = crit
        if aid in _HORDE_ANY:
            adv['requirements'] = _HORDE_ANY[aid]
        if frame == 'challenge':
            adv['rewards'] = {'experience': 100}
        write_json(os.path.join(DATA, f'advancements/main/{aid}.json'), adv)


def main():
    for sub in ['recipes', 'tycoon_prices', 'tycoon_shop', 'loot_tables', 'index', 'data', 'tacz_tags', 'worldgen', 'forge',
                'structures', 'tags/worldgen', 'advancements', 'tycoon_orders', 'tags/entity_types']:
        clean(os.path.join(DATA, sub))
    for sub in ['models', 'textures/item', 'textures/block', 'textures/entity', 'textures/gun', 'textures/models', 'display', 'blockstates',
                'geo_models', 'manual']:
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
    # 3D machine models (Blockbench-style elements + a pixel texture atlas per machine; see tools/models3d.py)
    mdir = os.path.join(bdir, 'machines')
    os.makedirs(mdir, exist_ok=True)

    def write_3d(mid, boxes, lit_variants, core=False):
        M3.validate(boxes)
        res = M3.build(mid, boxes)
        tex_off = f'{MODID}:block/machines/{mid}'
        res['off'].save(os.path.join(mdir, f'{mid}.png'))

        def mdl(*a, **kw):
            j = res['model'](*a, **kw)
            if core:
                j['ambientocclusion'] = False
            return j
        write_json(os.path.join(ASSETS, f'models/block/{mid}.json'), mdl(lambda b: not b.part, tex_off))
        if lit_variants:
            tex_on = tex_off
            if res['on'] is not None:
                tex_on = f'{MODID}:block/machines/{mid}_on'
                res['on'].save(os.path.join(mdir, f'{mid}_on.png'))
                write_json(os.path.join(mdir, f'{mid}_on.png.mcmeta'), {'animation': {'frametime': 3}})
            write_json(os.path.join(ASSETS, f'models/block/{mid}_on.json'), mdl(lambda b: not b.part, tex_on, glow=True))
        for part in res['parts']:
            write_json(os.path.join(ASSETS, f'models/block/{mid}_{part}.json'), res['model'](lambda b, p=part: b.part == p, tex_off))
        if not core:
            write_json(os.path.join(ASSETS, f'models/item/{mid}.json'), res['model'](lambda b: True, tex_off, parent='minecraft:block/block'))
        variants = OrderedDict()
        for facing, y in [('north', 0), ('east', 90), ('south', 180), ('west', 270)]:
            for lit in (('false', 'true') if lit_variants else (None,)):
                v = OrderedDict([('model', f'{MODID}:block/{mid}' + ('_on' if lit == 'true' else ''))])
                if y:
                    v['y'] = y
                variants[f'facing={facing}' + (f',lit={lit}' if lit else '')] = v
        write_json(os.path.join(ASSETS, f'blockstates/{mid}.json'), {'variants': variants})
        if not core:
            self_drop(mid)

    for mid in MACHINES:
        write_3d(mid, M3.MACHINES[mid], True)
    write_3d('gunsmith_bench', M3.BENCH, False)
    write_3d('drafting_table', M3.DRAFTING, False)
    # formed multiblocks (drawn whole by the core block), their building blocks and the invisible parts
    for mb in MULTIBLOCK_INFO:
        write_3d(mb, M3.MULTIBLOCKS[mb], True, core=True)
    TX.gunmetal_casing().save(os.path.join(bdir, 'gunmetal_casing.png'))
    TX.arms_machinery().save(os.path.join(bdir, 'arms_machinery.png'))
    TX.power_coil().save(os.path.join(bdir, 'power_coil_side.png'))
    TX.power_coil(True).save(os.path.join(bdir, 'power_coil_top.png'))
    for b, model in [('gunmetal_casing', {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'{MODID}:block/gunmetal_casing'}}),
                     ('arms_machinery', {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'{MODID}:block/arms_machinery'}}),
                     ('power_coil', {'parent': 'minecraft:block/cube_column',
                                     'textures': {'side': f'{MODID}:block/power_coil_side', 'end': f'{MODID}:block/power_coil_top'}})]:
        write_json(os.path.join(ASSETS, f'models/block/{b}.json'), model)
        write_json(os.path.join(ASSETS, f'blockstates/{b}.json'), {'variants': {'': {'model': f'{MODID}:block/{b}'}}})
        write_json(os.path.join(ASSETS, f'models/item/{b}.json'), {'parent': f'{MODID}:block/{b}'})
        self_drop(b)
    write_json(os.path.join(ASSETS, 'models/block/multiblock_part.json'), {'textures': {'particle': f'{MODID}:block/gunmetal_casing'}})
    write_json(os.path.join(ASSETS, 'blockstates/multiblock_part.json'), {'variants': {'': {'model': f'{MODID}:block/multiblock_part'}}})
    TX.gunsmith_wrench().save(os.path.join(tex_dir, 'gunsmith_wrench.png'))
    write_json(os.path.join(ASSETS, 'models/item/gunsmith_wrench.json'),
               {'parent': 'minecraft:item/handheld', 'textures': {'layer0': f'{MODID}:item/gunsmith_wrench'}})
    TX.tycoon_manual().save(os.path.join(tex_dir, 'tycoon_manual.png'))
    item_model('tycoon_manual')
    TX.tycoon_tablet().save(os.path.join(tex_dir, 'tycoon_tablet.png'))
    item_model('tycoon_tablet')
    write_manual()
    write_v7(write_3d, item_model, tex_dir)
    write_finale(write_3d, item_model, tex_dir)
    write_wasteland(write_3d, item_model, tex_dir, bdir, mdir, self_drop)
    # the quest book: its item and the mod's own chapter
    TX.quest_log().render(TX.pal('#06100a', '#14241b', '#22382b', '#3a5a45', '#5cff8a', a='#1f4d2f', A='#3fae62', B='#8dffb0',
                                 extra={'g': '#2e7a46', 'G': '#5cff8a', 'r': '#ff5050'})).save(os.path.join(tex_dir, 'quest_log.png'))
    item_model('quest_log')
    write_json(os.path.join(DATA, 'tycoon_quests/tycoon.json'), tycoon_quest_chapter())
    write_json(os.path.join(RES, 'data/minecraft/tags/blocks/mineable/axe.json'),
               {'replace': False, 'values': [f'{MODID}:shipping_crate', f'{MODID}:gunsmith_bench', f'{MODID}:drafting_table',
                                             f'{MODID}:order_board', f'{MODID}:trading_post', f'{MODID}:wooden_barricade',
                                             f'{MODID}:supply_crate']})
    write_json(os.path.join(RES, 'data/minecraft/tags/blocks/mineable/pickaxe.json'),
               {'replace': False, 'values': [f'{MODID}:{mid}' for mid in MACHINES] + [f'{MODID}:sentry_turret', f'{MODID}:evac_beacon']
                + [f'{MODID}:chlorophyte_ore', f'{MODID}:deepslate_chlorophyte_ore', f'{MODID}:chlorophyte_block']
                + [f'{MODID}:{b}' for b in ['gunmetal_casing', 'arms_machinery', 'power_coil', 'multiblock_part'] + list(MULTIBLOCK_INFO)]
                + [f'{MODID}:{b}' for b in ['reinforced_concrete', 'steel_gate', 'landmine', 'claymore', 'spotlight', 'tesla_coil', 'barbed_wire',
                                            'zombie_nest']]})

    # chlorophyte blocks, fluid, worldgen and tags
    TX.chlorophyte_ore().save(os.path.join(bdir, 'chlorophyte_ore.png'))
    TX.chlorophyte_ore(True).save(os.path.join(bdir, 'deepslate_chlorophyte_ore.png'))
    TX.chlorophyte_block().save(os.path.join(bdir, 'chlorophyte_block.png'))
    molten = ['#0a3a14', '#127a2a', '#1c9a36', '#30c050', '#7ae890']
    TX.molten_frames(16, 16, molten).save(os.path.join(bdir, 'molten_chlorophyte_still.png'))
    TX.molten_frames(32, 16, molten, seed=9).save(os.path.join(bdir, 'molten_chlorophyte_flow.png'))
    for tex, ft in [('molten_chlorophyte_still', 3), ('molten_chlorophyte_flow', 2)]:
        write_json(os.path.join(bdir, f'{tex}.png.mcmeta'), {'animation': {'frametime': ft, 'interpolate': True}})
    for b in ['chlorophyte_ore', 'deepslate_chlorophyte_ore', 'chlorophyte_block']:
        write_json(os.path.join(ASSETS, f'blockstates/{b}.json'), {'variants': {'': {'model': f'{MODID}:block/{b}'}}})
        write_json(os.path.join(ASSETS, f'models/block/{b}.json'), {'parent': 'minecraft:block/cube_all',
                                                                    'textures': {'all': f'{MODID}:block/{b}'}})
        write_json(os.path.join(ASSETS, f'models/item/{b}.json'), {'parent': f'{MODID}:block/{b}'})
    write_json(os.path.join(ASSETS, 'blockstates/molten_chlorophyte.json'), {'variants': {'': {'model': f'{MODID}:block/molten_chlorophyte'}}})
    write_json(os.path.join(ASSETS, 'models/block/molten_chlorophyte.json'), {'textures': {'particle': f'{MODID}:block/molten_chlorophyte_still'}})
    self_drop('chlorophyte_block')
    for ore in ['chlorophyte_ore', 'deepslate_chlorophyte_ore']:
        write_json(os.path.join(DATA, f'loot_tables/blocks/{ore}.json'), {
            'type': 'minecraft:block',
            'pools': [{'rolls': 1, 'bonus_rolls': 0, 'entries': [{'type': 'minecraft:alternatives', 'children': [
                {'type': 'minecraft:item', 'name': f'{MODID}:{ore}', 'conditions': [{'condition': 'minecraft:match_tool', 'predicate': {
                    'enchantments': [{'enchantment': 'minecraft:silk_touch', 'levels': {'min': 1}}]}}]},
                {'type': 'minecraft:item', 'name': RAW, 'functions': [
                    {'function': 'minecraft:apply_bonus', 'enchantment': 'minecraft:fortune', 'formula': 'minecraft:ore_drops'},
                    {'function': 'minecraft:explosion_decay'}]}]}]}]})
    write_json(os.path.join(DATA, 'worldgen/configured_feature/chlorophyte_ore.json'), {
        'type': 'minecraft:ore', 'config': {'discard_chance_on_air_exposure': 0.0, 'size': 7, 'targets': [
            {'state': {'Name': f'{MODID}:chlorophyte_ore'}, 'target': {'predicate_type': 'minecraft:tag_match', 'tag': 'minecraft:stone_ore_replaceables'}},
            {'state': {'Name': f'{MODID}:deepslate_chlorophyte_ore'},
             'target': {'predicate_type': 'minecraft:tag_match', 'tag': 'minecraft:deepslate_ore_replaceables'}}]}})
    write_json(os.path.join(DATA, 'worldgen/placed_feature/chlorophyte_ore.json'), {
        'feature': f'{MODID}:chlorophyte_ore', 'placement': [
            {'type': 'minecraft:count', 'count': 9}, {'type': 'minecraft:in_square'},
            {'type': 'minecraft:height_range', 'height': {'type': 'minecraft:trapezoid', 'min_inclusive': {'absolute': -64},
                                                          'max_inclusive': {'absolute': 24}}},
            {'type': 'minecraft:biome'}]})
    # armed undead: natural spawns (TycoonEnemy.checkSpawn also checks the config and the in-game day)
    overworld = {'type': 'forge:and', 'values': ['#minecraft:is_overworld', {'type': 'forge:not', 'value': '#forge:is_mushroom'}]}
    spawner = lambda eid, w, lo, hi: OrderedDict([('type', f'{MODID}:{eid}'), ('weight', w), ('minCount', lo), ('maxCount', hi)])  # noqa: E731
    write_json(os.path.join(DATA, 'forge/biome_modifier/armed_undead.json'), {
        'type': 'forge:add_spawns', 'biomes': overworld,
        'spawners': [spawner('gunner_zombie', 28, 1, 3), spawner('soldier_zombie', 12, 1, 3), spawner('juggernaut', 2, 1, 1),
                     spawner('shock_trooper', 5, 1, 2), spawner('soul_reaper', 3, 1, 1),
                     spawner('demolisher', 2, 1, 1), spawner('riot_guard', 4, 1, 2), spawner('field_medic', 4, 1, 1),
                     spawner('commissar', 1, 1, 1)]})
    write_json(os.path.join(DATA, 'forge/biome_modifier/frost_raiders.json'), {
        'type': 'forge:add_spawns', 'biomes': '#forge:is_snowy', 'spawners': [spawner('frost_raider', 18, 1, 3)]})
    write_json(os.path.join(DATA, 'forge/biome_modifier/blaze_troopers.json'), {
        'type': 'forge:add_spawns', 'biomes': '#minecraft:is_nether', 'spawners': [spawner('blaze_trooper', 6, 1, 2),
                                                                                 spawner('soul_reaper', 4, 1, 2)]})
    write_json(os.path.join(RES, 'data/forge/tags/entity_types/bosses.json'), {'replace': False,
                                                                                'values': [f'{MODID}:warlord', f'{MODID}:overlord']})
    for eid in ENEMIES:
        write_json(os.path.join(ASSETS, f'models/item/{eid}_spawn_egg.json'), {'parent': 'minecraft:item/template_spawn_egg'})
    os.makedirs(os.path.join(ASSETS, 'textures/entity/enemy'), exist_ok=True)
    # 128x128 skins, the 3D gear textures and the gear model (tools/enemy_art.py)
    import enemy_art as EA
    assert set(ENEMIES) <= set(EA.KINDS), set(ENEMIES) - set(EA.KINDS)
    EA.write()
    write_json(os.path.join(DATA, 'forge/biome_modifier/chlorophyte_ore.json'), {
        'type': 'forge:add_features', 'biomes': '#minecraft:is_jungle', 'features': f'{MODID}:chlorophyte_ore', 'step': 'underground_ores'})
    tag = lambda rel, values: write_json(os.path.join(RES, 'data', rel + '.json'), {'replace': False, 'values': values})
    ore_ids = [f'{MODID}:chlorophyte_ore', f'{MODID}:deepslate_chlorophyte_ore']
    for kind in ('blocks', 'items'):
        tag(f'forge/tags/{kind}/ores/chlorophyte', ore_ids)
        tag(f'forge/tags/{kind}/ores', [f'#forge:ores/chlorophyte'])
        tag(f'forge/tags/{kind}/storage_blocks/chlorophyte', [f'{MODID}:chlorophyte_block'])
        tag(f'forge/tags/{kind}/storage_blocks', [f'#forge:storage_blocks/chlorophyte'])
    tag('forge/tags/items/ingots/chlorophyte', [INGOT])
    tag('forge/tags/items/ingots', ['#forge:ingots/chlorophyte'])
    tag('forge/tags/items/nuggets/chlorophyte', [NUGGET])
    tag('forge/tags/items/nuggets', ['#forge:nuggets/chlorophyte'])
    tag('forge/tags/items/raw_materials/chlorophyte', [RAW])
    tag('forge/tags/items/raw_materials', ['#forge:raw_materials/chlorophyte'])
    tag('forge/tags/fluids/molten_chlorophyte', [f'{MODID}:molten_chlorophyte', f'{MODID}:flowing_molten_chlorophyte'])
    tag('minecraft/tags/blocks/needs_diamond_tool', ore_ids)
    tag('minecraft/tags/blocks/needs_iron_tool', [f'{MODID}:chlorophyte_block', f'{MODID}:gunmetal_casing', f'{MODID}:arms_machinery',
                                                  f'{MODID}:power_coil'])
    metals = list(TINKER_METALS) + list(COMPAT_METALS) + ['chlorophyte'] + list(ELEMENTS)
    for slot_, suffix in [('receiver', 'receiver'), ('barrel', 'barrel'), ('trigger', 'trigger_group'), ('stock', 'stock')]:
        values = [m(f'{t}_{suffix}') for t in TIERS]
        if slot_ != 'stock':
            values += [m(f'{mt}_gun_{slot_}') for mt in metals]
        write_json(os.path.join(DATA, f'tags/items/gun_parts/{slot_}.json'), {'replace': False, 'values': values})

    adir = os.path.join(ASSETS, 'textures/models/armor')
    os.makedirs(adir, exist_ok=True)
    for sid, (apal, heavy) in ARMOR_LAYERS.items():
        TX.armor_layer(1, apal, heavy).save(os.path.join(adir, f'{sid}_layer_1.png'))
        TX.armor_layer(2, apal, heavy).save(os.path.join(adir, f'{sid}_layer_2.png'))

    edir = os.path.join(ASSETS, 'textures/entity')
    os.makedirs(edir, exist_ok=True)
    TX.arms_dealer_skin().save(os.path.join(edir, 'arms_dealer.png'))
    TX.shopkeeper_skin().save(os.path.join(edir, 'shopkeeper.png'))

    # legendary guns: TaCZ data/display + recoloured textures
    for rel, obj in LEGEND_FILES.items():
        write_json(os.path.join(RES, rel), obj)
    for rel, img in CUSTOM_IMAGES.items():
        out = os.path.join(RES, rel)
        os.makedirs(os.path.dirname(out), exist_ok=True)
        img.save(out, optimize=True)

    # structures: templates + worldgen (tools/structures.py) and their loot tables
    ST.write(RES, write_json)
    for path, obj in LOOT_TABLES.items():
        write_json(os.path.join(DATA, f'loot_tables/{path}.json'), obj)
    for tname, vals in VEHICLE_TAGS.items():
        write_json(os.path.join(DATA, f'tags/items/{tname}.json'), {'replace': False, 'values': vals})

    write_json(os.path.join(ASSETS, 'lang/en_us.json'), LANG)
    for path, obj in RECIPES.items():
        write_json(os.path.join(DATA, 'recipes', path + '.json'), obj)
    write_json(os.path.join(DATA, 'tycoon_prices/default.json'), {'entries': price_entries})
    for fname, (cat, offers) in SHOP.items():
        write_json(os.path.join(DATA, f'tycoon_shop/{fname}.json'), {'category': cat, 'offers': offers})

    lines = ['package com.tacztycoon.registry;', '', '// AUTO-GENERATED by tools/datagen.py. Edit the generator, not this file.', '',
             'import com.tacztycoon.item.CashItem;', 'import com.tacztycoon.item.WarHornItem;', 'import com.tacztycoon.item.GrenadeItem;', 'import com.tacztycoon.item.TacticalArmorItem;',
             'import com.tacztycoon.item.TinkeredPartItem;', 'import com.tacztycoon.item.TycoonArmorMaterials;',
             'import com.tacztycoon.item.TycoonItem;', 'import net.minecraft.world.item.ArmorItem;',
             'import net.minecraft.world.item.BucketItem;', 'import net.minecraft.world.item.Items;',
             'import net.minecraft.world.item.Item;', 'import net.minecraft.world.item.Rarity;',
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
        if d.get('java'):
            lines.append(f'        items.register("{iid}", () -> {d["java"].replace("PROPS", props)});')
        else:
            lines.append(f'        items.register("{iid}", () -> new TycoonItem({props}, {d["tier"]}, {str(bool(d["desc"])).lower()}));')
    lines += ['    }', '}', '']
    with open(JAVA_GEN, 'w') as f:
        f.write('\n'.join(lines))

    write_guide()
    n_machine = sum(1 for p in RECIPES if p.startswith('machines/'))
    print(f'items={len(ITEMS)} recipes={len(RECIPES)} (machine {n_machine}) guns={len(GUNS)}+{len(LEGENDARY)} legendary+{len(TYCOON_ARMS)} arms '
          f'prices={len(price_entries)} shop={sum(len(o) for _, o in SHOP.values())} lang={len(LANG)}')


def money(v):
    if v is None:
        return '-'
    return f'${v:,.2f}' if v < 100 else f'${v:,.0f}'


def write_guide():
    out = ['# TaCZ Tycoon: Production & Price Guide\n',
           '_Generated by `tools/datagen.py`. Prices are base prices; each rank adds +5% (configurable)._\n',
           '## Ranks\n', '| Rank | Lifetime earnings | Unlocks in the shop |', '|---|---|---|']
    unlocks = ['Basic materials, Create starter machines, NPC contracts, Scrap blueprints, IE and Tinkers basics',
               'Machines, brass, Mekanism basics, mixers/saws/deployers/crafters, Shipping Crate, Standard blueprints, IE molds, smeltery parts, first gun enchantments',
               'Arms Fabricator, upgrade chips, precision mechanisms, diamonds, Mekanism PRC/combiner, Military blueprints, scopes, rarer enchantments',
               'Elite blueprints, enriched diamond, elite circuits, Mekanism upgrades, long-range optics, Lifesteal and Bounty Hunter books',
               'Legendary blueprints & cores, atomic alloy, 8x scope, HE rounds, totems, netherite, elytra, Thunderstrike and max-level books']
    for i, (r, th) in enumerate(zip(RANKS, RANK_THRESHOLDS)):
        out.append(f'| {i}. {r} | ${th:,} | {unlocks[i]} |')

    out += ['\n## Where guns, ammo and attachments come from\n',
            'Tycoon mode removes the TaCZ **Gun Smith Table** recipes: every gun, round and attachment is made with Tycoon recipes instead. '
            'Each one has at least one recipe, and the server checks this at startup (`TaCZ Tycoon coverage: ... everything is craftable` in the log). '
            'Table recipes from extra gun packs that Tycoon does not know are turned into Arms Fabricator recipes with the same materials. '
            'Both behaviours can be switched off in `tacztycoon-common.toml` (`removeGunSmithTableRecipes`, `convertOtherTableRecipes`).\n',
            '1. **Crafting table / stonecutter**: Scrap parts and guns, hand-loaded ammo.',
            '2. **Create**: presses, mixers, saws, deployers (sequenced assembly) and mechanical crafters for parts, ammo lines and every non-Scrap gun.',
            '3. **Mekanism** (optional): Metallurgic Infuser, Crusher, Enrichment Chamber, Precision Sawmill, Combiner and PRC give cheaper materials and extra routes.',
            '4. **Immersive Engineering** (optional): Metal Press molds for casings, sheets, barrels, trigger groups and springs; Arc Furnace gun steel and tactical alloy; Crusher; Blast Furnace; duroplast polymer; treated-wood stocks.',
            "5. **Tinkers' Construct** (optional): melt parts and casings back down, and cast casings and barrels from molten brass, steel and iron in gold casts.",
            '6. **Tycoon machines** (Arms Foundry, Rifling Lathe, Cartridge Loader, Arms Fabricator): the cheapest per unit, and the only place for attachments, blueprints, legendary weapons and enchanted books. They run on Forge Energy (Combustion Generator, Mekanism, IE, or any FE mod) and take Overclock / Efficiency Chips.\n',
            '## Tycoon machines\n',
            '| Machine | What it does |', '|---|---|']
    for mid, (name, desc) in MACHINE_INFO.items():
        out.append(f'| **{name}** | {desc} |')
    out += ['\nUpgrades: each **Overclock Chip** adds +50% speed (+40% power); each **Efficiency Chip** cuts power by 15%. Up to 4 per slot, 2 slots.',
            'Automation: insert from any side (one item type per slot), pull results from the output slot (hoppers, Create funnels, Mekanism pipes). Machines accept FE from any side.',
            'When several recipes fit the inputs (a Rifling Lathe with copper ingots, or an Arms Fabricator with the materials for a family of scopes), pick the output in the panel on the right. The machine remembers it.',
            'With JEI: click a machine\'s progress arrow to see its recipes, and press **+** on a recipe to move its ingredients from your '
            'inventory into the open machine and select it (shift-click fills as many sets as fit; a blueprint goes in once).\n',
            '### Multiblocks (Gunsmith Wrench)\n',
            'Build a 3x3x3 frame around a machine: top and bottom layers are Gunmetal Casings with a Power Coil in the centre; the '
            'middle layer has casings in the corners, Arms Machinery on the four sides and the machine in the centre. Hit the middle '
            'Arms Machinery of any side with the Gunsmith Wrench. The Arms Machinery blocks become item ports (insert ingredients, '
            'pull products) and the Power Coils power ports (2M FE buffer, 50k FE/t). Break any block to take it apart again.\n',
            '| Multiblock | Built around | Crafts at once | Speed | Energy per craft |', '|---|---|---|---|---|']
    for mb, (n, base, par, spd, en) in MULTIBLOCK_INFO.items():
        out.append(f'| **{n}** | {MACHINE_INFO[base][0]} | {par} | {spd:g}x | {round(en * 100)}% |')
    out += ['\nGunsmith Wrench: forms multiblocks, reports a formed one\'s status and ports, turns Tycoon machines, sneak-use picks '
            'them up, and in a crafting grid turns an ingot into a sheet (gun steel, tactical alloy, iron, copper, brass, gold).\n',
            '### Highlights: why the machines are worth it\n', '| Product | Machine input | Yield / note |', '|---|---|---|']
    for mtype in ['arms_foundry', 'rifling_lathe']:
        for prod, inp, note in GUIDE_MACHINE.get(mtype, []):
            out.append(f'| {prod} ({MACHINE_INFO[mtype][0]}) | {inp} | {note} |')
    out += ['| Guns (Arms Fabricator) | Blueprint + any receiver + barrel(s) + trigger group (+ stock) + recoil springs + frame sheets | Parts decide quality and value; long guns need fewer barrels |',
            '| Ammo (Cartridge Loader) | Casings + bullet heads + gunpowder / smokeless / nitro | 1.3x / 1.6x / 2x the Create line yield |',
            '| Blueprints (Drafting Table) | Paper + blue dye + a few tier materials, picked from a list | Any gun, no gun needed |',
            '| Blueprints (Arms Fabricator) | Any gun + 8 paper + blue dye | Reverse-engineers the gun; the gun is returned |\n']

    out += ['## Materials\n', '| Material | Create | Mekanism | Immersive Engineering | Arms Foundry |', '|---|---|---|---|---|',
            '| Gun Steel Ingot | Heated mix: 2 iron + coal -> 1 | Infuser: steel ingot + 10 carbon -> 2; iron dust + 10 carbon -> 1 gun steel dust | Arc Furnace: 2 iron + coal -> 3; Blast Furnace: raw iron -> 1 | Iron + coal -> 1; steel + coal -> 2; 2 iron + coke -> 3 |',
            '| Gun Steel Dust | Crushing wheels: gun steel -> dust | Crusher: gun steel -> dust | Crusher: gun steel -> dust | Dust -> ingot (or smelt/blast) |',
            '| Tactical Polymer | Heated mix 4 kelp + slime + coal -> 2; compact 6 kelp + slime -> 2 | Press HDPE sheet -> 3 | Stonecut duroplast -> 2 | 2 kelp + slime -> 3; HDPE -> 4; duroplast -> 4 |',
            '| Tactical Alloy | Superheated mix: gun steel + diamond + 2 obsidian -> 2 | Infuser: gun steel + 10 diamond -> 1 | Arc Furnace: 2 gun steel + diamond -> 3 | 2 gun steel + diamond -> 3; + enriched diamond -> 2 |',
            '| Smokeless Powder | Mix 2 gunpowder + coal -> 3 | Infuser: gunpowder + 10 carbon -> 2 | - | Gunpowder -> 2 |',
            '| Nitro Propellant | Heated mix: 3 gunpowder + blaze powder + 250 mB water -> 6 | PRC: gunpowder + 100 mB water + 50 mB sulfuric acid -> 3 | - | 2 gunpowder + blaze powder -> 5 |',
            '| Optic Lens | Press glass pane -> 1; crafting 4 glass + quartz -> 2 | Enrich glass -> 2 | - | Glass + quartz -> 3 |',
            '| Casings | - | - | Metal Press (bullet casing mold): brass ingot -> 8 pistol, brass sheet -> 5 rifle, brass block -> 20 heavy, copper sheet -> 6 shotgun | Rifling Lathe |',
            '| Standard Barrel | Sequenced assembly | Precision Sawmill: gun steel -> barrel (+25% spring) | Metal Press (rod mold): gun steel -> barrel | Rifling Lathe: gun steel -> barrel |',
            '| Standard Receiver | Mechanical crafting | Combiner: 3 gun steel sheets + infused alloy | - | Fabricator: 3 sheets + cogwheel |',
            '| Military Stock | Mechanical crafting | Combiner: 4 polymer + gun steel sheet | - | Fabricator: 3 polymer + sheet |\n']

    out += ["### Tinkers' Construct\n",
            'Pour 90 mB of molten gold over a part to make its cast (the part is used up); casts are never used up.\n',
            '| Cast | Made from | Pour | Gives |', '|---|---|---|---|']
    for cid, cname, src, prod, fluid, mb, _t in CASTS:
        out.append(f"| {cname} | {ITEMS[src.split(':')[1]]['name']} | {mb} mB {fluid.split('molten_')[1]} | {ITEMS[prod.split(':')[1]]['name']} |")
    out.append('| Barrel Cast | | 360 mB iron | Scrap Barrel |')
    out.append('\nMelting gives the metal back: gun steel items -> molten steel, scrap parts and springs -> molten iron, casings -> molten brass.\n')

    out += ['## Gun parts\n', '| Part | Machine | Inputs | Material cost | Sells for |', '|---|---|---|---|---|']
    for name, mach, inputs, cost in GUIDE_PARTS:
        out.append(f'| {name} | {mach} | {inputs} | {money(cost)} | {money(cost * SELL_MARKUP["part"])} |')
    out.append('\n\\* With Mekanism installed. Without it, a Precision Mechanism / Electron Tube is used instead.\n')

    out += ['## Guns: one blueprint, any parts\n',
            'Every gun has **one blueprint**. In the **Arms Fabricator**, put the blueprint (never used up) next to **any** receiver, barrel '
            '(two matching barrels for long guns), trigger group and, for guns with a stock, any stock. Every gun also takes **recoil springs and frame sheets** of its tier (Iron Sheets for Scrap, Gun Steel Sheets for Standard, Polymer Sheets for Military-Grade, Tactical Alloy Sheets for Elite): two of each for a handgun, three of each for a gun with a stock. Scrap, Standard, Military-Grade, Elite, '
            "Tinkers' metal and Chlorophyte parts all fit, and you can mix them. The gun remembers its parts:\n",
            '- **Quality** = the weighted grade of its parts (receiver and barrel count most): Scrap x0.90 damage, Standard x1.00, '
            'Military-Grade x1.10, Elite x1.20. Tinkers metal parts count as Standard to Elite depending on the metal; Chlorophyte counts as Elite.',
            '- **Value**: the Arms Dealer pays 1.5x the sell value of its parts + $30 + 8% of the gun model\'s list price.',
            '- **Traits**: every Tinkers or Chlorophyte barrel / receiver / trigger adds its metal\'s trait.',
            '- **Gunsmith Bench**: swap a part on a finished gun (gun + new part in, upgraded gun out, old part back to you). '
            'Barrels are swapped in matching pairs on guns built with two.\n',
            'Scrap guns also fit in a crafting table and every other gun on Create Mechanical Crafters; those routes always use the gun\'s usual '
            'tier of parts. "Added in" is the TaCZ version that introduced the gun; on older TaCZ versions it simply does not appear. '
            'The columns below use the usual tier\'s parts: "Factory" is the Arms Fabricator with machine-made parts, "Saving" compares it with the old Gun Smith Table recipe.\n',
            '| Gun | Usual tier | Type | Ammo | Create (mech. crafting) | Factory | Old table cost | Saving | List price | Added in |',
            '|---|---|---|---|---|---|---|---|---|---|']
    for g in GUIDE_GUNS:
        saving = f"{1 - g['fab_cost'] / g['table']:.0%}" if g['table'] else '-'
        out.append(f"| {g['label']} (`tacz:{g['gid']}`) | {TIER_LABEL[g['tier']]} | {g['role']} | {g['ammo']} | {money(g['cost'])} | "
                   f"{money(g['fab_cost'])} | {money(g['table'])} | {saving} | ${g['price']:,} | {g['min'] or '1.1.4'} |")

    out += ['\n## Tycoon Arms\n',
            'Original factory-line guns, each with its own 3D model in TaCZ\'s style and tuned stats (sounds and animations from the base gun). Build them in the Arms Fabricator with their blueprint '
            '(Shopkeeper, or reverse-engineer one you own) plus the tier parts and a signature item, or on Mechanical Crafters (crafting table for Scrap). '
            'They work on every TaCZ version from 1.1.4.\n',
            '| Gun | Tier | Built on | Ammo | Signature | Perks | Factory cost | Sells for |', '|---|---|---|---|---|---|---|---|']
    for a in GUIDE_ARMS:
        out.append(f"| **{a['name']}** (`{a['id']}`) | {TIER_LABEL[a['tier']]} | {a['base']} | {a['ammo']} | {a['sig']} | {a['stats']} | "
                   f"{money(a['fab_cost'])} | ${a['price']:,} |")
    out += ['', *[f"- *{a['name']}*: {a['lore']}" for a in GUIDE_ARMS]]

    out += ['\n## Legendary guns\n',
            'Original weapons built on top of an existing TaCZ gun, with their own 3D models, glowing details and boosted stats. They work on every TaCZ version from 1.1.4. Two ways to build one:\n',
            '- **Arms Fabricator**: the Legendary Blueprint (not used up) + the base gun + a **Legendary Core** + the signature item.',
            '- **Create Mechanical Crafters** (no blueprint): base gun + Legendary Core + Precision Mechanism + 8 Tactical Alloy Sheets + 4 signature items.\n',
            '- **Legendary Core**: Arms Fabricator: 4 Tactical Alloy Ingots + Diamond Block + Netherite Ingot (or 4 Mekanism Atomic Alloy) + 2 Precision Mechanisms; or Mechanical Crafters with the netherite recipe.',
            '- **Legendary Blueprint**: Shopkeeper (rank 4, $40,000), or Arms Fabricator: Legendary Core + 8 paper + the gun\'s signature item.\n',
            '| Legendary | Built from | Ammo | Signature item | Perks | Sells for |', '|---|---|---|---|---|---|']
    for Lg in GUIDE_LEGEND:
        out.append(f"| **{Lg['name']}** (`{Lg['id']}`) | {Lg['base']} | {Lg['ammo']} | {Lg['extra']} | {Lg['stats']} | ${Lg['price']:,} |")
    out += ['', *[f"- *{Lg['name']}*: {Lg['lore']}" for Lg in GUIDE_LEGEND]]

    out += ['\n## Drafting Table: craft any blueprint\n',
            'The **Drafting Table** (crafting table + paper + 2 blue dye + planks, or $250 from the Shopkeeper) draws blueprints without '
            'needing the gun. Open it, pick a tab (Scrap, Standard, Military-Grade, Elite, Tycoon Arms, Elemental Arms, Legendary) or search '
            'by name, and click a gun: the materials come out of your inventory. Red cost icons are the ones you are missing. With JEI '
            'installed, the **+** button on a drafting recipe draws it too (shift-click: as many as you can afford, up to 16).\n',
            '| Blueprint | Cost |', '|---|---|',
            '| Scrap gun | 4 paper, 1 blue dye, 2 iron ingots |',
            '| Standard gun | 6 paper, 1 blue dye, 2 gun steel ingots |',
            '| Military-Grade gun | 8 paper, 2 blue dye, 2 tactical polymer, 1 gold ingot |',
            '| Elite gun | 8 paper, 2 blue dye, 2 tactical alloy sheets, 1 diamond |',
            '| Tycoon Arms / Elemental Arms | the cost of its tier + 1 of its signature item |',
            '| Legendary | 8 paper, 2 blue dye, a Legendary Core + its signature items |',
            '\nOther ways to get blueprints: the Shopkeeper (Blueprints tab), reverse-engineering a gun you own in the Arms Fabricator, '
            'and loot chests in the world (see Structures).\n']

    out += ['\n## Elemental parts\n',
            'Five element sets of barrel, receiver and trigger, made in the Arms Fabricator from a Standard part plus the element\'s materials '
            '(barrel x2, receiver x3, trigger x1). They work like the metal parts: each one adds a level of its trait, and they count as '
            'Military-Grade for quality. Mix them with other parts freely.\n',
            '| Element | Materials per unit | Trait | Effect |', '|---|---|---|---|']
    for el, (ename, trait, tdesc, _p, _c, (ci, cn), extra) in ELEMENTS.items():
        mats = f"{cn}x {ci.split(':')[1].replace('_', ' ')}" + (f", {extra[1]}x {extra[0].split(':')[1].replace('_', ' ')}" if extra else '')
        out.append(f'| {ename} | {mats} | **{trait}** | {tdesc} |')
    out += ['\nArea effects (fire bursts, chain lightning) never hit you, your pets or your allies, and only hit other players if '
            '`elementsHitPlayers` is on in the config.\n']

    out += ['\n## Elemental Arms\n',
            'Guns with an element built in, on top of whatever parts you build them with (so an elemental part of the same element pushes '
            'the trait higher, up to IV). Build them like Tycoon Arms: blueprint + tier parts + the signature item in the Arms Fabricator, '
            'or crafting table / Mechanical Crafters.\n',
            '| Gun | Tier | Built on | Ammo | Element | Signature | Perks | Factory cost | Sells for |', '|---|---|---|---|---|---|---|---|---|']
    for a in GUIDE_ELEMENTAL:
        out.append(f"| **{a['name']}** (`{a['id']}`) | {TIER_LABEL[a['tier']]} | {a['base']} | {a['ammo']} | {a['element']} | {a['sig']} | "
                   f"{a['stats']} | {money(a['fab_cost'])} | ${a['price']:,} |")
    out += ['', *[f"- *{a['name']}*: {a['lore']}" for a in GUIDE_ELEMENTAL]]

    out += ['\n## Structures\n',
            'Abandoned arms-trade sites generate in new chunks. Their chests hold blueprints (random guns of the site\'s tier), gun parts, '
            'ammo, grenades and **cash** (right-click a Bundle or Brick of Cash to bank it). Find them with `/locate structure tacztycoon:<id>`.\n',
            '| Structure | Where | Best loot |', '|---|---|---|']
    for sid, (sname, where, loot, *_rest) in STRUCTURES.items():
        out.append(f'| **{sname}** (`tacztycoon:{sid}`) | {where} | {loot} |')

    out += ['\n## Armed undead and horde nights\n',
            'The dead have found the gun racks. These zombies carry real TaCZ guns (including this mod\'s own) and use them: they keep their '
            'distance, strafe, fire in bursts, reload, and club you if you get close. They wear tactical armour, don\'t burn in daylight and '
            'don\'t shoot each other. Every kill pays a cash bounty, and they drop rounds for their gun, now and then the gun itself, parts '
            'and blueprints.\n',
            '| Enemy | Carries | Spawns | Bounty |', '|---|---|---|---|']
    for eid, (ename, carries, where, bounty) in ENEMIES.items():
        out.append(f'| **{ename}** | {carries} | {where} | ${bounty} |')
    out += ['',
            '**Horde nights.** Every 7th night (config `hordeNightInterval`), at dusk, waves of armed undead come for every player in the '
            'Overworld, each wave bigger and tougher than the last. Hordes ramp up slowly: 2 waves at 60% size the first time, '
            'then 10% bigger each horde night and one more wave every second horde night, up to 5 (configs `hordeStartWaves`, '
            '`hordeWaveEvery`, `hordeStartSize`, `hordeWaves`). Shock Troopers join from the 2nd horde night, Juggernauts and Soul '
            'Reapers from the 3rd, elemental troopers from the 4th, Demolishers from the 5th. A horde of 4+ waves ends with a '
            '**Warlord** boss (the **Overlord** from day 55, config `overlordFromDay`, and in hordes of 7+ waves). Later waves and '
            'later horde nights add a little health (at most +60%). A boss bar counts what is left. Each wave cleared pays $100 x the '
            'wave number to everyone in the fight, and seeing the whole horde through gives each player a roll on the horde reward table '
            '(blueprints up to Legendary, ammo, grenades, cash, sometimes a War Horn). You can\'t sleep through a horde night. If everyone '
            'dies or runs more than 160 blocks away for 30 seconds, the horde wins and the rest of it crumbles to dust.\n',
            '**War Horn** ($600 at the Shopkeeper, rank 1, or from horde rewards): blow it to start a horde on yourself (and anyone within '
            '48 blocks) whenever you like.\n',
            'Admins: `/tycoon wave start [player] [waves]`, `/tycoon wave stop`, `/tycoon wave status`. Enemy bullet damage is scaled by '
            '`gunDamage` (0.4 by default; TaCZ guns are tuned for players); natural spawns can be turned off with `naturalSpawns`.\n']

    out += ['\n## Gun enchantments\n',
            'Gun enchantments go on TaCZ guns with an **anvil** and an enchanted book. Books come from the enchanting table, librarian villagers, the '
            'Shopkeeper (Enchants tab), or the Arms Fabricator (a book plus the theme items, below). Combine two books of the same level in an anvil to level them up.\n',
            '| Enchantment | Max | Effect | Arms Fabricator (book +) | Shop (level I) |', '|---|---|---|---|---|']
    for eid, (ename, emax, edesc, eins, eprice, erank) in ENCHANTS.items():
        ins = ', '.join(f"{n}x {STONE_NAMES.get(i.get('item'), (i.get('tag') or i.get('item')).split(':')[-1].split('/')[-1].replace('_', ' '))}"
                        for i, n in eins)
        out.append(f'| **{ename}** | {emax} | {edesc} | {ins} | ${eprice:,} (rank {erank}) |')
    out.append('\nIncendiary, Frostbite and Toxic exclude each other, as do Long Shot and Point Blank.\n')

    out += ["## Tinkers' gun parts\n",
            "With Tinkers' Construct installed, cast gun parts from Tinkers metals. Build them into a gun in the **Arms Fabricator**, or fit them to a finished gun at a **Gunsmith Bench**. "
            'A gun has three part slots (barrel, receiver, trigger) and each part gives its metal\'s trait. Two or three parts of the same metal '
            'raise the trait to level II or III. Fitting a new part to a slot replaces the old one.\n',
            '- **Casting table**: pour the metal into a gold Barrel Cast (180 mB), Receiver Cast (270 mB) or Trigger Cast (90 mB). '
            'Make the casts by pouring 90 mB of gold over a Scrap Barrel, Scrap Receiver or Scrap Trigger Group.',
            '- **Arms Fabricator**: a Standard Barrel + 2 ingots, Standard Receiver + 3 ingots, or Standard Trigger Group + 1 ingot.',
            '- Parts melt back into their metal in the smeltery.\n',
            '| Metal | Trait | Effect |', '|---|---|---|']
    for mname, trait, tdesc in GUIDE_TRAITS:
        out.append(f'| {mname} | **{trait}** | {tdesc} |')

    out += ['\n## Chlorophyte\n',
            'A living jungle metal. **Chlorophyte Ore** (and its deepslate form) generates below y=24 under jungle biomes and needs a diamond '
            'pickaxe. Below y=32 the ore slowly **grows** into touching mud and moss blocks (up to 6 ore blocks in a cluster), so you can farm it.\n',
            '- **Ore to ingots:** furnace or blast furnace (1 ingot), Arms Foundry (2 ingots per raw piece), Create crushing wheels, '
            'Mekanism Enrichment Chamber or IE Crusher (2 raw per ore), or the Tinkers smeltery.',
            "- **Molten Chlorophyte** is a real fluid with its own bucket. In the Tinkers smeltery it casts into ingots, nuggets, blocks and gun parts.",
            '- **Chlorophyte gun parts** work like the other Tinkers parts but do not need Tinkers: the Arms Fabricator makes them from a Standard '
            'part plus Chlorophyte Ingots (barrel 2, receiver 3, trigger 1). Build them into a gun or fit them at a Gunsmith Bench.',
            f"- **Jungle's Wrath** (the Chlorophyte trait): {CHLORO_TRAIT}",
            '- Raw Chlorophyte is sold by the Shopkeeper at rank 3, and the Arms Dealer buys raw, ingots, nuggets and blocks.\n']

    out += ['\n## Tactical armour\n',
            'Each piece cuts damage from TaCZ bullets (and explosions) by a share, on top of its normal armour value. The total cut is capped at 60%.\n',
            '- **Tactical**: crafting table, Tactical Polymer and Gun Steel Sheets. Between iron and diamond, toughness 1.',
            '- **Heavy Tactical**: Arms Fabricator (Tactical piece + Tactical Alloy Sheets + 2 polymer; the helmet also takes 2 optic lenses) '
            'or Mechanical Crafters (Tactical piece in a ring of 8 alloy sheets). Better than diamond, toughness 2.5, 10% knockback resistance. '
            'The heavy helmet gives night vision.\n',
            '| Piece | Material cost | Bullet resistance | Blast resistance |', '|---|---|---|---|']
    for name, cost, bullet, blast, nv in GUIDE_ARMOR:
        out.append(f"| {name}{' (night vision)' if nv else ''} | {money(cost)} | {bullet:.0%} | {blast:.0%} |")

    out += ['\n## Hand grenades\n',
            'Right-click to throw (sneak to lob it short). Grenades bounce off walls and go off when the fuse runs out. Dispensers throw them too. '
            'Frag grenades do not break blocks unless `grenadesBreakBlocks` is on; incendiaries leave fire unless `incendiaryPlacesFire` is off.\n',
            '| Grenade | Effect | Crafting (2) cost each | Cartridge Loader (4) cost each |', '|---|---|---|---|']
    for gname, gdesc, cost, best in GUIDE_GRENADES:
        out.append(f'| **{gname}** | {gdesc} | {money(cost)} | {money(best)} |')
    out.append('\nRecipe: iron nugget (the pin) on top, gun steel sheets around the filler: gunpowder (frag), blaze powder (incendiary), '
               'coal or charcoal (smoke), glowstone dust (flashbang). The Cartridge Loader takes a sheet, 2 filler and a nugget for 4 grenades.\n')

    out += ['\n## Armoured vehicles\n',
            'Four vehicles: buy a kit from the Shopkeeper (Vehicles tab) or build it far cheaper in a **Vehicle Bay** from parts made in the '
            'Arms Fabricator (armour plate, diesel engines, wheels or tracks, turret rings, guns, fire control). Use a kit on the ground to '
            'deploy it; sneak-use an empty hand on the vehicle to pack it back into its kit (armour, fuel and ammo are kept).\n',
            '- **Drive**: right-click to get in (the first free seat). WASD drives, Space brakes, Shift gets out. '
            'Press the *Switch vehicle seat* key (X by default) to move to the next free seat.',
            '- **Fight**: the gunner (or the driver while the gunner seat is empty) aims with the mouse: left click fires the main gun, '
            'right click the coaxial MG. The tank commander works the roof MG. Crew in armoured seats are safe from bullets and blasts.',
            '- **Fuel**: right-click with a Fuel Canister or a diesel, gasoline or biodiesel bucket from Create Diesel Generators, Immersive '
            'Petroleum, PneumaticCraft or Immersive Engineering. `vehicles.fuelUse = 0` turns fuel off.',
            '- **Ammo and repairs**: right-click with Tank Shells, Autocannon Rounds or Heavy MG Belts to load (sneak: the whole stack); the '
            'crew also reload from their own inventory. A Vehicle Repair Kit restores a quarter of the armour.',
            '- **Zombie vehicles**: from horde night 21 (`vehicles.enemyVehiclesFromNight`) zombie crews bring technicals, then utility trucks, '
            'APCs and on the last wave a tank. They telegraph every shot with the red alert icon like the armed undead. Wreck them for parts.\n',
            '| Vehicle | Build cost (Vehicle Bay) | Shop price | Shop rank |', '|---|---|---|---|']
    for vname, vcost, vprice, vrank in GUIDE_VEHICLES:
        out.append(f'| **{vname}** | {money(vcost)} | {money(vprice)} | {RANKS[vrank]} |')
    out.append('')

    out += ['## Ammunition\n',
            'Rounds per batch (one casing batch + one bullet-head batch + one powder) by route. "Old table" is what the TaCZ Gun Smith Table used to charge per round, for comparison.\n',
            '| Ammo | Tier | By hand | Create line | Loader (gunpowder / smokeless / nitro) | Old table cost/round | Hand cost/round | Best cost/round | Sells for | Added in |',
            '|---|---|---|---|---|---|---|---|---|---|']
    for a in GUIDE_AMMO:
        loads = ' / '.join(str(x) for x in a['loads'])
        out.append(f"| {a['label']} (`tacz:{a['aid']}`) | {TIER_LABEL[a['tier']]} | {a['hand'] or '-'} | {a['create']} | {loads} | "
                   f"{money(a['table'])} | {money(a['hand_cost'])} | {money(a['best_cost'])} | {money(a['price'])} | {a['min'] or '1.1.4'} |")

    out += ['\n## Attachments (Arms Fabricator)\n',
            'Every TaCZ attachment, including the factory (OEM) ones that had no table recipe. Attachments of the same family and tier share materials: '
            'load them and pick which one to build in the panel on the right.\n',
            '| Attachment | Tier | Inputs | Cost | Old table cost | Sells for |', '|---|---|---|---|---|---|']
    for aid, name, ins, cost, t_cost, price, tier in sorted(GUIDE_ATTACH, key=lambda r: (r[0].split('_')[0], r[6], r[0])):
        out.append(f'| {name} (`tacz:{aid}`) | {tier} | {ins} | {money(cost)} | {money(t_cost) if t_cost else "-"} | {money(price)} |')
    with open(os.path.join(ROOT, 'GUIDE.md'), 'w') as f:
        f.write('\n'.join(out) + '\n')


if __name__ == '__main__':
    main()
