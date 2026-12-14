"""Sell prices and delivery orders for what the pack's other mods make, so every production line earns money.

    python3 modpack/industry.py     (build_pack.py runs it too)

Writes overrides/kubejs/data/tacztycoon/tycoon_prices/last_stand_industry.json and .../tycoon_orders/last_stand_industry.json.
Prices are per item. Raw materials pay little (guns are the real business); processed and high-tier products pay for the
work in them. Materials are priced by forge tag, so every mod's copy of a metal sells the same. Items from mods that are
not installed are skipped by TaCZ Tycoon.
"""
import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))
DATA = os.path.join(HERE, 'overrides', 'kubejs', 'data', 'tacztycoon')

# material: price of one ingot (or gem). Plates, gears, rods, dusts, nuggets and blocks follow from it.
METALS = {
    'iron': 2.0, 'copper': 1.5, 'gold': 6.0, 'tin': 2.0, 'lead': 2.5, 'zinc': 2.0, 'nickel': 3.0, 'silver': 5.0,
    'aluminum': 2.5, 'osmium': 3.0, 'uranium': 8.0, 'steel': 6.0, 'bronze': 4.0, 'brass': 4.0, 'constantan': 5.0,
    'electrum': 7.0, 'invar': 5.0, 'refined_obsidian': 40.0, 'refined_glowstone': 20.0, 'netherite': 400.0,
    'cobalt': 20.0, 'yellorium': 10.0, 'cyanite': 8.0, 'graphite': 4.0, 'blutonium': 30.0, 'ludicrite': 60.0,
    'desh': 20.0, 'ostrum': 45.0, 'calorite': 90.0, 'energized_steel': 10.0, 'signalum': 20.0, 'lumium': 20.0,
    'enderium': 45.0, 'rose_gold': 8.0, 'slimesteel': 15.0, 'amethyst_bronze': 12.0, 'pig_iron': 10.0,
    'manyullyn': 80.0, 'hepatizon': 60.0, 'queens_slime': 70.0, 'compressed_iron': 5.0,
}
GEMS = {'diamond': 25.0, 'emerald': 15.0, 'lapis': 1.5, 'quartz': 1.5, 'amethyst': 2.0, 'fluorite': 2.5,
        'certus_quartz': 3.0, 'fluix': 6.0, 'ruby': 10.0, 'sapphire': 10.0}
FORMS = [('ingots', 1.0), ('plates', 1.15), ('gears', 4.6), ('rods', 0.6), ('dusts', 0.9), ('nuggets', 1 / 9),
         ('storage_blocks', 9.0), ('wires', 0.6), ('sheets', 1.15)]

ITEMS = {
    # Create
    'create:andesite_alloy': 1.5, 'create:andesite_casing': 4.0, 'create:brass_casing': 10.0, 'create:copper_casing': 6.0,
    'create:precision_mechanism': 60.0, 'create:electron_tube': 6.0, 'create:polished_rose_quartz': 6.0,
    'create:sturdy_sheet': 20.0, 'create:railway_casing': 30.0, 'create:cogwheel': 2.0, 'create:large_cogwheel': 3.0,
    'create:shaft': 0.8, 'create:belt_connector': 3.0, 'create:mechanical_press': 25.0, 'create:mechanical_mixer': 30.0,
    # Mekanism
    'mekanism:basic_control_circuit': 20.0, 'mekanism:advanced_control_circuit': 60.0,
    'mekanism:elite_control_circuit': 150.0, 'mekanism:ultimate_control_circuit': 400.0, 'mekanism:alloy_infused': 10.0,
    'mekanism:alloy_reinforced': 30.0, 'mekanism:alloy_atomic': 90.0, 'mekanism:steel_casing': 40.0,
    'mekanism:hdpe_sheet': 8.0, 'mekanism:energy_tablet': 30.0, 'mekanism:enriched_carbon': 0.8,
    'mekanism:enriched_redstone': 0.8, 'mekanism:enriched_diamond': 3.0, 'mekanism:enriched_refined_obsidian': 5.0,
    'mekanism:pellet_polonium': 150.0, 'mekanism:pellet_plutonium': 120.0, 'mekanism:pellet_antimatter': 5000.0,
    # Mekanism Generators, Extreme Reactors, Powah
    'mekanismgenerators:fission_fuel_assembly': 120.0, 'mekanismgenerators:turbine_blade': 40.0,
    'bigreactors:reactorcasing': 15.0, 'bigreactors:basic_reactorcontroller': 80.0,
    'powah:steel_energized': 10.0, 'powah:crystal_blazing': 30.0, 'powah:crystal_niotic': 60.0,
    'powah:crystal_spirited': 150.0, 'powah:crystal_nitro': 400.0, 'powah:capacitor_basic': 15.0,
    'powah:capacitor_hardened': 40.0, 'powah:capacitor_blazing': 100.0, 'powah:capacitor_niotic': 250.0,
    # Applied Energistics 2
    'ae2:logic_processor': 25.0, 'ae2:calculation_processor': 25.0, 'ae2:engineering_processor': 35.0,
    'ae2:fluix_crystal': 6.0, 'ae2:certus_quartz_crystal': 3.0, 'ae2:charged_certus_quartz_crystal': 4.0,
    'ae2:cell_component_1k': 40.0, 'ae2:cell_component_4k': 120.0, 'ae2:cell_component_16k': 400.0,
    'ae2:cell_component_64k': 1300.0, 'ae2:cell_component_256k': 4500.0, 'ae2:fluix_pearl': 15.0,
    'ae2:quartz_glass': 1.0, 'ae2:formation_core': 30.0, 'ae2:annihilation_core': 30.0,
    # Immersive Engineering, Immersive Petroleum
    'immersiveengineering:component_iron': 8.0, 'immersiveengineering:component_steel': 15.0,
    'immersiveengineering:component_electronic': 25.0, 'immersiveengineering:component_electronic_adv': 70.0,
    'immersiveengineering:coal_coke': 1.5, 'immersiveengineering:wire_copper': 1.0, 'immersiveengineering:wire_steel': 3.5,
    'immersiveengineering:hemp_fiber': 0.3, 'immersiveengineering:hemp_fabric': 2.0, 'immersiveengineering:treated_wood_horizontal': 0.6,
    'immersiveengineering:light_engineering': 30.0, 'immersiveengineering:heavy_engineering': 45.0,
    'immersiveengineering:rs_engineering': 25.0, 'immersiveengineering:slag': 0.2,
    'immersivepetroleum:bitumen': 0.5, 'immersivepetroleum:paraffin_wax': 1.0, 'immersivepetroleum:petcoke': 1.0,
    # Ender IO
    'enderio:conductive_alloy_ingot': 6.0, 'enderio:redstone_alloy_ingot': 4.0, 'enderio:pulsating_alloy_ingot': 10.0,
    'enderio:dark_steel_ingot': 12.0, 'enderio:energetic_alloy_ingot': 15.0, 'enderio:vibrant_alloy_ingot': 35.0,
    'enderio:soularium_ingot': 20.0, 'enderio:end_steel_ingot': 40.0, 'enderio:copper_alloy_ingot': 4.0,
    'enderio:basic_capacitor': 6.0, 'enderio:double_layer_capacitor': 20.0, 'enderio:octadic_capacitor': 60.0,
    'enderio:z_logic_controller': 40.0, 'enderio:infinity_rod': 5.0,
    # PneumaticCraft, Industrial Foregoing
    'pneumaticcraft:ingot_iron_compressed': 5.0, 'pneumaticcraft:plastic': 3.0, 'pneumaticcraft:printed_circuit_board': 40.0,
    'pneumaticcraft:pressure_chamber_wall': 8.0, 'pneumaticcraft:turbine_rotor': 25.0, 'pneumaticcraft:capacitor': 4.0,
    'industrialforegoing:plastic': 3.0, 'industrialforegoing:dryrubber': 2.0, 'industrialforegoing:pink_slime_ingot': 25.0,
    'industrialforegoing:machine_frame_pity': 20.0, 'industrialforegoing:machine_frame_simple': 60.0,
    'industrialforegoing:machine_frame_advanced': 150.0, 'industrialforegoing:machine_frame_supreme': 400.0,
    # Mystical Agriculture
    'mysticalagriculture:inferium_essence': 0.5, 'mysticalagriculture:prudentium_essence': 2.0,
    'mysticalagriculture:tertium_essence': 6.0, 'mysticalagriculture:imperium_essence': 18.0,
    'mysticalagriculture:supremium_essence': 55.0, 'mysticalagradditions:insanium_essence': 160.0,
    'mysticalagriculture:inferium_ingot': 4.0, 'mysticalagriculture:prudentium_ingot': 12.0,
    'mysticalagriculture:tertium_ingot': 35.0, 'mysticalagriculture:imperium_ingot': 100.0,
    'mysticalagriculture:supremium_ingot': 300.0, 'mysticalagriculture:prosperity_shard': 1.5,
    # Hostile Neural Networks
    'hostilenetworks:prediction_matrix': 4.0, 'hostilenetworks:overworld_prediction': 3.0,
    'hostilenetworks:nether_prediction': 6.0, 'hostilenetworks:end_prediction': 12.0,
    # Tinkers' Construct
    'tconstruct:seared_brick': 0.4, 'tconstruct:scorched_brick': 0.6, 'tconstruct:sky_slime_ball': 1.0,
    'tconstruct:ender_slime_ball': 3.0, 'tconstruct:ichor_slime_ball': 2.0, 'tconstruct:necrotic_bone': 6.0,
    # Ad Astra
    'ad_astra:ice_shard': 2.0, 'ad_astra:cheese': 3.0, 'ad_astra:steel_cable': 8.0, 'ad_astra:engine_frame': 40.0,
    'ad_astra:fan': 15.0, 'ad_astra:rocket_nose_cone': 60.0, 'ad_astra:steel_engine': 150.0, 'ad_astra:desh_engine': 450.0,
    'ad_astra:ostrum_engine': 1100.0, 'ad_astra:calorite_engine': 2500.0, 'ad_astra:oxygen_gear': 25.0,
    # Farmer's Delight and food
    'farmersdelight:beef_stew': 6.0, 'farmersdelight:chicken_soup': 6.0, 'farmersdelight:vegetable_soup': 5.0,
    'farmersdelight:fish_stew': 6.0, 'farmersdelight:fried_rice': 5.0, 'farmersdelight:pumpkin_soup': 5.0,
    'farmersdelight:baked_cod_stew': 6.0, 'farmersdelight:noodle_soup': 6.0, 'farmersdelight:bacon_and_eggs': 5.0,
    'farmersdelight:pasta_with_meatballs': 8.0, 'farmersdelight:pasta_with_mutton_chop': 8.0,
    'farmersdelight:mushroom_rice': 5.0, 'farmersdelight:roasted_mutton_chops': 8.0, 'farmersdelight:vegetable_noodles': 6.0,
    'farmersdelight:steak_and_potatoes': 8.0, 'farmersdelight:ratatouille': 7.0, 'farmersdelight:squid_ink_pasta': 8.0,
    'farmersdelight:grilled_salmon': 7.0, 'farmersdelight:roast_chicken_block': 40.0,
    'farmersdelight:stuffed_pumpkin_block': 35.0, 'farmersdelight:honey_glazed_ham_block': 45.0,
    'farmersdelight:shepherds_pie_block': 40.0, 'farmersdelight:hamburger': 7.0, 'farmersdelight:chicken_sandwich': 5.0,
    'farmersdelight:bacon_sandwich': 5.0, 'farmersdelight:mutton_wrap': 6.0, 'farmersdelight:dumplings': 4.0,
    'farmersdelight:stuffed_potato': 4.0, 'farmersdelight:cabbage_rolls': 4.0, 'farmersdelight:apple_pie': 12.0,
    'farmersdelight:sweet_berry_cheesecake': 12.0, 'farmersdelight:chocolate_pie': 12.0,
    'minecraft:bread': 0.5, 'minecraft:cooked_beef': 1.0, 'minecraft:cooked_porkchop': 1.0, 'minecraft:cooked_chicken': 0.8,
    'minecraft:cooked_mutton': 0.8, 'minecraft:golden_carrot': 3.0, 'minecraft:golden_apple': 15.0, 'minecraft:cake': 6.0,
    'minecraft:pumpkin_pie': 2.0,
    # monster drops (hordes leave plenty of these)
    'minecraft:gunpowder': 0.6, 'minecraft:blaze_rod': 4.0, 'minecraft:ender_pearl': 3.0, 'minecraft:ghast_tear': 8.0,
    'minecraft:nether_star': 1500.0, 'minecraft:dragon_breath': 6.0, 'minecraft:shulker_shell': 20.0,
    'minecraft:phantom_membrane': 2.0, 'minecraft:slime_ball': 0.6, 'minecraft:string': 0.1, 'minecraft:bone': 0.1,
    'minecraft:spider_eye': 0.2, 'minecraft:rotten_flesh': 0.02,
    # building and basics
    'minecraft:coal': 0.4, 'minecraft:charcoal': 0.3, 'minecraft:redstone': 0.4, 'minecraft:glowstone_dust': 0.8,
    'minecraft:obsidian': 3.0, 'minecraft:glass': 0.2, 'minecraft:leather': 0.6, 'minecraft:paper': 0.1,
    'minecraft:book': 0.6, 'minecraft:experience_bottle': 3.0,
}

# delivery orders for industry products: item, min, max, weight, rank
ORDERS = [
    ('create:precision_mechanism', 4, 16, 6, 1), ('create:brass_ingot', 64, 192, 8, 0), ('create:andesite_alloy', 64, 256, 8, 0),
    ('create:electron_tube', 16, 64, 6, 0), ('create:sturdy_sheet', 4, 16, 4, 2),
    ('immersiveengineering:ingot_steel', 32, 128, 8, 1), ('mekanism:basic_control_circuit', 8, 32, 6, 1),
    ('mekanism:advanced_control_circuit', 4, 16, 4, 2), ('mekanism:alloy_infused', 16, 64, 6, 1),
    ('mekanism:alloy_reinforced', 8, 32, 4, 2), ('mekanism:steel_casing', 2, 8, 4, 2),
    ('ae2:logic_processor', 8, 32, 5, 2), ('ae2:calculation_processor', 8, 32, 5, 2), ('ae2:engineering_processor', 8, 32, 5, 2),
    ('ae2:fluix_crystal', 32, 96, 5, 1), ('ae2:cell_component_4k', 2, 8, 3, 3),
    ('immersiveengineering:component_iron', 8, 32, 6, 0), ('immersiveengineering:component_steel', 8, 32, 5, 1),
    ('immersiveengineering:component_electronic', 4, 16, 4, 2), ('immersiveengineering:coal_coke', 64, 256, 6, 0),
    ('bigreactors:yellorium_ingot', 16, 64, 4, 2), ('bigreactors:cyanite_ingot', 16, 64, 3, 2),
    ('powah:steel_energized', 16, 64, 4, 1), ('powah:crystal_blazing', 8, 32, 3, 2), ('powah:crystal_niotic', 4, 16, 2, 3),
    ('enderio:dark_steel_ingot', 16, 64, 4, 1), ('enderio:energetic_alloy_ingot', 8, 32, 3, 2),
    ('enderio:vibrant_alloy_ingot', 4, 16, 2, 3), ('pneumaticcraft:plastic', 32, 128, 4, 1),
    ('pneumaticcraft:printed_circuit_board', 4, 16, 3, 2), ('industrialforegoing:plastic', 32, 128, 3, 1),
    ('mysticalagriculture:prudentium_essence', 32, 128, 4, 1), ('mysticalagriculture:tertium_essence', 16, 64, 3, 2),
    ('mysticalagriculture:imperium_essence', 8, 32, 2, 3), ('tconstruct:cobalt_ingot', 8, 32, 4, 2),
    ('tconstruct:manyullyn_ingot', 2, 8, 2, 3), ('ad_astra:desh_ingot', 8, 32, 2, 3),
    ('farmersdelight:beef_stew', 8, 32, 6, 0), ('farmersdelight:vegetable_soup', 8, 32, 6, 0),
    ('farmersdelight:pasta_with_meatballs', 8, 24, 5, 0), ('farmersdelight:steak_and_potatoes', 8, 24, 5, 0),
    ('farmersdelight:hamburger', 8, 32, 5, 0), ('farmersdelight:roast_chicken_block', 1, 4, 4, 1),
    ('farmersdelight:honey_glazed_ham_block', 1, 4, 3, 1), ('minecraft:golden_carrot', 16, 64, 5, 0),
    ('minecraft:gunpowder', 64, 256, 6, 0), ('minecraft:blaze_rod', 8, 32, 4, 1), ('minecraft:ender_pearl', 8, 32, 4, 1),
]


def price_entries():
    entries = []
    for metal, ingot in METALS.items():
        for form, factor in FORMS:
            entries.append({'tag': f'forge:{form}/{metal}', 'price': round(ingot * factor, 2)})
    for gem, price in GEMS.items():
        entries.append({'tag': f'forge:gems/{gem}', 'price': price})
        entries.append({'tag': f'forge:dusts/{gem}', 'price': round(price * 0.9, 2)})
        entries.append({'tag': f'forge:storage_blocks/{gem}', 'price': round(price * 9, 2)})
    # raw ore pays a bit less than the metal it smelts into
    for metal, ingot in METALS.items():
        entries.append({'tag': f'forge:raw_materials/{metal}', 'price': round(ingot * 0.7, 2)})
    for item, price in ITEMS.items():
        entries.append({'item': item, 'price': price})
    return entries


def write(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as fh:
        json.dump(data, fh, indent=1)
        fh.write('\n')


def build():
    prices = price_entries()
    write(os.path.join(DATA, 'tycoon_prices', 'last_stand_industry.json'), {'replace': False, 'entries': prices})
    orders = [{'item': i, 'min': a, 'max': b, 'weight': w, 'rank': r} for i, a, b, w, r in ORDERS]
    write(os.path.join(DATA, 'tycoon_orders', 'last_stand_industry.json'), {'replace': False, 'orders': orders})
    return len(prices), len(orders)


if __name__ == '__main__':
    p, o = build()
    print(f'{p} price entries, {o} delivery orders')
