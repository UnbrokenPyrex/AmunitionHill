"""The Last Stand quest book (Odyssey Quests / Heracles), written as data and turned into Heracles' JSON files.

    python3 modpack/quests.py     (build_pack.py runs it too)

Writes modpack/overrides/config/heracles/quests/<chapter>/<quest>.json and groups.txt. Players open the book with U or
the Quest Book item. Every item, entity and advancement named here is checked against the game in CI.
"""
import json
import os
import re
import shutil

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, 'overrides', 'config', 'heracles')
STEP = 40   # pixels between quests on the map

# Each chapter: (name, [quest, ...]). A quest: id, (column, row), icon, title, subtitle, description lines,
# needs (quest ids), tasks, rewards. Tasks: ('item', id_or_#tag, amount) | ('check',) | ('kill', entity, amount)
# | ('adv', advancement) | ('dim', dimension). Rewards: ('item', id, count) | ('xp', levels) | ('cash', dollars).
CHAPTERS = [
    ('Last Stand', [
        dict(id='welcome', at=(0, 2), icon='heracles:quest_book', title='One Life', subtitle='Read this first',
             text=['Welcome to Ammunition Hill - Last Stand.',
                   '',
                   'This is a hardcore pack: you have one life. When you die, you can only watch.',
                   'The goal: survive long enough to build an Evac Beacon and be flown out (Operation Last Stand).',
                   'The dead walk with rifles, and from night 14 a horde comes for your base every 7th night.',
                   '',
                   'Normal tools cannot be crafted. Every pickaxe, axe, shovel, hoe and sword is built with',
                   "Tinkers' Construct, from parts you choose.",
                   '',
                   'Playing with friends? Open your world, press Esc and use Essential to host it and invite them.',
                   'They need the same pack version. If a friend goes down, you have a minute to revive them.',
                   '',
                   'Press U at any time to open this book. Tick the box to begin.'],
             tasks=[('check',)], rewards=[('item', 'minecraft:bread', 8), ('item', 'minecraft:torch', 16)]),
        dict(id='first_nights', at=(1, 0), icon='minecraft:clock', title='How the Danger Grows', subtitle='Read this too',
             text=['The first two nights bring only ordinary monsters. Use them to dig in.',
                   'From night 3 the armed undead start to appear, and by night 8 they are everywhere. Tougher kinds',
                   'come later: soldiers around day 5, juggernauts around day 12, demolishers around day 22.',
                   '',
                   'Night 14 is the first horde night, then every 7th night (21, 28, 35 ...). Hordes start small and',
                   'grow slowly: 2 waves on nights 14 and 21, 3 on 28 and 35, 4 on 42 and 49, then 5 and 6.',
                   'From night 42 a Warlord leads the last wave, and from night 63 the Overlord does.',
                   'You cannot sleep through a horde night. You get a warning in the morning.'],
             needs=['welcome'], tasks=[('check',)], rewards=[('item', 'minecraft:torch', 16)]),
        dict(id='revival', at=(2, 0), icon='minecraft:totem_of_undying', title='Down, Not Out', subtitle='Playing with friends',
             text=['In multiplayer, a player who loses all their health is knocked out first, not killed. A teammate',
                   'can revive them by holding use on them before the timer runs out. Alone, nobody comes.',
                   'A Totem of Undying still saves you once.'],
             needs=['first_nights'], tasks=[('check',)], rewards=[('item', 'minecraft:golden_carrot', 4)]),
        dict(id='logs', at=(1, 2), icon='minecraft:oak_log', title='Timber', subtitle='Punch a tree. Carefully.',
             text=['Gather logs. Without an axe this is slow, but it is the only way to start.'],
             needs=['welcome'], tasks=[('item', '#minecraft:logs', 16)], rewards=[('item', 'minecraft:apple', 4)]),
        dict(id='crafting_station', at=(2, 1), icon='tconstruct:crafting_station', title='Crafting Station',
             subtitle="Tinkers' workbench",
             text=['A crafting table that keeps its items and reaches into chests next to it.'],
             needs=['logs'], tasks=[('item', 'tconstruct:crafting_station', 1)], rewards=[('xp', 2)]),
        dict(id='patterns', at=(2, 3), icon='tconstruct:pattern', title='Patterns', subtitle='Blank templates',
             text=['Patterns are cut into tool part shapes at the Part Builder.'],
             needs=['logs'], tasks=[('item', 'tconstruct:pattern', 8)], rewards=[('item', 'tconstruct:pattern', 8)]),
        dict(id='part_builder', at=(3, 3), icon='tconstruct:part_builder', title='Part Builder',
             subtitle='Heads, bindings, handles',
             text=['Pick a part, put in a pattern and the material: planks, cobblestone or flint to begin with.',
                   'Flint makes a sharp, cheap pickaxe head.'],
             needs=['patterns'], tasks=[('item', 'tconstruct:part_builder', 1)], rewards=[('item', 'minecraft:flint', 6)]),
        dict(id='tinker_station', at=(3, 1), icon='tconstruct:tinker_station', title='Tinker Station',
             subtitle='Where tools are put together',
             text=['Put the parts together here, repair tools with their material, and add modifiers later.'],
             needs=['crafting_station'], tasks=[('item', 'tconstruct:tinker_station', 1)], rewards=[('xp', 3)]),
        dict(id='first_pickaxe', at=(4, 2), icon='tconstruct:pickaxe', title='Your First Pickaxe', subtitle='Built, not crafted',
             text=['Pick head + tool binding + tool handle at the Tinker Station.',
                   'Read the Materials and You book (Tinkers) to see what each material does.'],
             needs=['part_builder', 'tinker_station'], tasks=[('item', 'tconstruct:pickaxe', 1)],
             rewards=[('item', 'minecraft:cooked_beef', 6), ('xp', 5)]),
        dict(id='shelter', at=(5, 1), icon='minecraft:white_bed', title='Shelter', subtitle='Before the first night',
             text=['Dig in or build walls, light the area and sleep through the night if you can.',
                   'Armed undead shoot through open doors and windows, but not through iron bars or fences:',
                   'use those as firing slots. Your bullets go through them, theirs do not.'],
             needs=['first_pickaxe'], tasks=[('item', 'minecraft:white_bed', 1)], rewards=[('item', 'minecraft:lantern', 4)]),
        dict(id='rations', at=(5, 3), icon='minecraft:cooked_beef', title='Field Rations', subtitle='Heal up',
             text=['Health only comes back when you are well fed. Keep a stack of cooked food on you at all times,',
                   'and eat before a fight, not during it. Cook 8 steaks to start.'],
             needs=['first_pickaxe'], tasks=[('item', 'minecraft:cooked_beef', 8)], rewards=[('item', 'minecraft:golden_apple', 1)]),
        dict(id='cooking', at=(6, 1), icon='farmersdelight:cooking_pot', title="Farmer's Kitchen", subtitle='Eat well',
             text=['Cooked meals fill you up and give you buffs. Hungry soldiers lose fights.'],
             needs=['shelter'], tasks=[('item', 'farmersdelight:cooking_pot', 1)], rewards=[('item', 'minecraft:wheat_seeds', 16)]),
        dict(id='seasons', at=(7, 0), icon='sereneseasons:calendar', title='Winter Is Coming', subtitle='Seasons',
             text=['Crops only grow in their seasons, and almost nothing grows in winter. Store food before the snow,',
                   'or grow it in a greenhouse (glass all around, the crop under it). The calendar shows the season.'],
             needs=['cooking'], tasks=[('item', 'sereneseasons:calendar', 1)], rewards=[('item', 'minecraft:bread', 16)]),
        dict(id='backpack', at=(6, 3), icon='sophisticatedbackpacks:backpack', title='Pack Mule', subtitle='More pockets',
             text=['A backpack carries what your inventory cannot.'],
             needs=['rations'], tasks=[('item', 'sophisticatedbackpacks:backpack', 1)], rewards=[('xp', 3)]),
        dict(id='grout', at=(7, 2), icon='tconstruct:grout', title='Grout', subtitle='Smeltery bricks',
             text=['Mix sand, gravel and clay into grout and fire it into seared bricks.'],
             needs=['first_pickaxe'], tasks=[('item', 'tconstruct:grout', 32)], rewards=[('item', 'minecraft:clay_ball', 16)]),
        dict(id='smeltery', at=(8, 2), icon='tconstruct:smeltery_controller', title='The Smeltery', subtitle='Metal tools',
             text=['Build the smeltery: a ring of seared bricks around a hollow, the controller in the wall, a',
                   'tank and a drain with a faucet over a casting table. Melt ore for double the metal and cast',
                   'tool parts from iron, copper and the alloys you mix.'],
             needs=['grout'], tasks=[('item', 'tconstruct:smeltery_controller', 1), ('item', 'tconstruct:seared_faucet', 1),
                                     ('item', 'tconstruct:seared_table', 1)],
             rewards=[('item', 'minecraft:iron_ingot', 8), ('xp', 8)]),
        dict(id='nether', at=(9, 1), icon='minecraft:obsidian', title='Into the Nether', subtitle='Hot, and armed',
             text=['Cobalt only grows in the Nether. Bring fire resistance and a good bow.'],
             needs=['smeltery'], tasks=[('dim', 'minecraft:the_nether')], rewards=[('item', 'minecraft:golden_carrot', 8)]),
        dict(id='cobalt', at=(10, 1), icon='tconstruct:cobalt_ingot', title='Cobalt', subtitle='Fast and light',
             text=['Cobalt makes fast tools. Your smeltery needs a better heater to melt it.'],
             needs=['nether'], tasks=[('item', 'tconstruct:cobalt_ingot', 8)], rewards=[('xp', 10)]),
        dict(id='manyullyn', at=(11, 2), icon='tconstruct:manyullyn_ingot', title='Manyullyn', subtitle='The good stuff',
             text=['Alloy cobalt with quartz-infused metal in a foundry for the strongest Tinkers tools.'],
             needs=['cobalt'], tasks=[('item', 'tconstruct:manyullyn_ingot', 4)], rewards=[('xp', 20)]),
        dict(id='waystone', at=(9, 3), icon='waystones:waystone', title='Waystones', subtitle='Fast travel',
             text=['Activate waystones you find and craft your own to move between bases.'],
             needs=['smeltery'], tasks=[('item', 'waystones:waystone', 1)], rewards=[('item', 'minecraft:ender_pearl', 4)]),
    ]),
    ('Boot Camp', [
        dict(id='bc_plan', at=(0, 2), icon='minecraft:compass', title='Boot Camp', subtitle='Your first three days',
             text=['A plan for the first three days. Each step here unlocks the next.',
                   '',
                   "Day 1: wood, a Tinkers' pickaxe (see the Last Stand chapter) and a roof over your head.",
                   'Day 2: iron, firing slots and your first gun.',
                   'Day 3: ammunition. Then the Guns and Business chapter: machines and money.',
                   '',
                   'From night 3 the armed undead walk. Be behind iron bars by then.'],
             tasks=[('check',)], rewards=[('item', 'minecraft:bread', 6)]),
        dict(id='bc_iron', at=(1, 2), icon='minecraft:iron_ingot', title='Iron Age', subtitle='16 iron ingots',
             text=['Iron makes firing slots, sheet metal and your first gun parts.',
                   'Smelt raw iron in a furnace, or melt ore in the smeltery later for more metal per ore.'],
             needs=['bc_plan'], tasks=[('item', '#forge:ingots/iron', 16)], rewards=[('xp', 3)]),
        dict(id='bc_bars', at=(2, 1), icon='minecraft:iron_bars', title='Firing Slots', subtitle='See them, shoot them',
             text=['Bullets do not go through solid blocks. Iron bars and fences let your bullets out and keep theirs out.',
                   'Build your windows from iron bars and fight from behind them. Close every open doorway at night.'],
             needs=['bc_iron'], tasks=[('item', 'minecraft:iron_bars', 16)], rewards=[('item', 'minecraft:lantern', 4)]),
        dict(id='bc_hammer', at=(2, 3), icon='immersiveengineering:hammer', title="Engineer's Hammer", subtitle='Sheet metal',
             text=['The hammer and an iron ingot in a crafting grid make an iron sheet. Gun parts are made from sheets.',
                   'Later a Create press or an IE metal press makes them without the work.'],
             needs=['bc_iron'], tasks=[('item', 'immersiveengineering:hammer', 1)], rewards=[('xp', 3)]),
        dict(id='bc_sheets', at=(3, 3), icon='immersiveengineering:plate_iron', title='Sheet Metal', subtitle='8 iron sheets',
             text=['Hammer out 8 iron sheets.'],
             needs=['bc_hammer'], tasks=[('item', '#forge:plates/iron', 8)], rewards=[('item', 'minecraft:iron_nugget', 9)]),
        dict(id='bc_parts', at=(4, 3), icon='tacztycoon:scrap_receiver', title='Scrap Parts', subtitle='Barrel, receiver, trigger',
             text=['At a crafting table: 3 sheets make a Scrap Barrel, 3 sheets and an ingot a Scrap Receiver,',
                   'a sheet and 2 nuggets a Scrap Trigger Group. Press R on an item to see its recipe in JEI.'],
             needs=['bc_sheets'], tasks=[('item', 'tacztycoon:scrap_barrel', 1), ('item', 'tacztycoon:scrap_receiver', 1),
                                        ('item', 'tacztycoon:scrap_trigger_group', 1)], rewards=[('xp', 5)]),
        dict(id='bc_sidearm', at=(5, 2), icon='tacztycoon:scrap_barrel', title='Sidearm', subtitle='Your first gun',
             text=['Barrel, receiver and trigger group in a crafting grid make a Glock 17. A scrap stock and a log',
                   'turn the same parts into a shotgun or a rifle. Press U on the parts in JEI to see everything they make.'],
             needs=['bc_parts'], tasks=[('adv', 'tacztycoon:main/first_gun')], rewards=[('xp', 5)]),
        dict(id='bc_casings', at=(6, 2), icon='tacztycoon:pistol_casings', title='Brass and Copper', subtitle='Casings and bullets',
             text=['A stonecutter turns a copper ingot into 2 pistol casings (brass gives 5), and copper or iron into bullets.'],
             needs=['bc_sidearm'], tasks=[('item', 'tacztycoon:pistol_casings', 16)], rewards=[('item', 'minecraft:copper_ingot', 8)]),
        dict(id='bc_ammo', at=(7, 2), icon='tacztycoon:bullet_9mm', title='Load Up', subtitle='64 rounds',
             text=['A casing, a bullet and gunpowder make a box of rounds. Creepers drop gunpowder; Create and Mekanism',
                   'make it later. Carry at least two magazines of spares, and keep more by your firing slots.'],
             needs=['bc_casings'], tasks=[('item', 'tacz:ammo', 64)], rewards=[('item', 'minecraft:golden_apple', 1)]),
        dict(id='bc_ready', at=(8, 2), icon='tacztycoon:war_horn', title='Ready', subtitle='Boot camp done',
             text=['Walls, firing slots, a gun and ammunition: you are ready for the armed undead.',
                   'Next: Guns and Business (machines and selling) and Hold the Line (armour, turrets and hordes).',
                   'The first horde comes on night 14. The countdown shows at the top of the screen on the day.'],
             needs=['bc_ammo', 'bc_bars'], tasks=[('check',)], rewards=[('cash', 250), ('xp', 5)]),
    ]),
    ('Guns and Business', [
        dict(id='manual', at=(0, 2), icon='tacztycoon:tycoon_manual', title='Field Manual', subtitle='Your new job',
             text=['You started with the Tycoon Field Manual. It explains every machine, the shop and the hordes.',
                   'Guns are not crafted at the vanilla table: you build them, and you sell them.'],
             tasks=[('item', 'tacztycoon:tycoon_manual', 1)], rewards=[('cash', 100)]),
        dict(id='gunsmith', at=(1, 1), icon='tacztycoon:gunsmith_bench', title='Gunsmith Bench', subtitle='Build a gun',
             text=['Receivers, barrels, triggers and stocks go together at the Gunsmith Bench.'],
             needs=['manual'], tasks=[('item', 'tacztycoon:gunsmith_bench', 1)], rewards=[('xp', 5)]),
        dict(id='first_gun', at=(2, 1), icon='tacztycoon:scrap_receiver', title='Locked and Loaded', subtitle='Hold a gun',
             text=['Scrap parts make a rough first gun. Better parts come from machines.'],
             needs=['gunsmith'], tasks=[('adv', 'tacztycoon:main/first_gun')], rewards=[('item', 'tacztycoon:pistol_casings', 32)]),
        dict(id='first_sale', at=(2, 3), icon='tacztycoon:shipping_crate', title='Open for Business', subtitle='Sell something',
             text=['Sell to an Arms Dealer or drop goods into a Shipping Crate. The night collection pays you.'],
             needs=['manual'], tasks=[('adv', 'tacztycoon:main/first_sale')], rewards=[('cash', 200)]),
        dict(id='pocket_money', at=(3, 3), icon='tacztycoon:cash_bundle', title='Pocket Money', subtitle='$1,000 earned',
             text=['Earn $1,000 in total. Your rank rises as you earn, and every rank sells for more.'],
             needs=['first_sale'], tasks=[('adv', 'tacztycoon:main/pocket_money')], rewards=[('cash', 500)]),
        dict(id='machine', at=(3, 1), icon='tacztycoon:arms_foundry', title='Industrial Revolution', subtitle='Your first machine',
             text=['Tycoon machines turn metal into gun parts, casings and ammunition. Power them with FE.'],
             needs=['first_gun'], tasks=[('adv', 'tacztycoon:main/machine')], rewards=[('xp', 8)]),
        dict(id='multiblock', at=(4, 1), icon='tacztycoon:gunsmith_wrench', title='Think Bigger', subtitle='Multiblocks',
             text=['Build an Arms Machinery frame around a machine and hit it with the Gunsmith Wrench.'],
             needs=['machine'], tasks=[('adv', 'tacztycoon:main/multiblock')], rewards=[('cash', 1000)]),
        dict(id='blueprint', at=(4, 2), icon='tacztycoon:blueprint', title='Draftsman', subtitle='Blueprints',
             text=['Blueprints unlock better guns at the bench. The Drafting Table copies them for you.'],
             needs=['machine'], tasks=[('adv', 'tacztycoon:main/blueprint')], rewards=[('item', 'minecraft:paper', 16)]),
        dict(id='license', at=(4, 3), icon='tacztycoon:sales_license_bronze', title='Fully Licensed', subtitle='Paperwork',
             text=['A business license raises what you earn on a kind of goods.'],
             needs=['pocket_money'], tasks=[('adv', 'tacztycoon:main/license')], rewards=[('xp', 10)]),
        dict(id='orders', at=(5, 3), icon='tacztycoon:order_board', title='Special Delivery', subtitle='Contracts',
             text=['The Order Board posts delivery contracts that pay well above shop prices.'],
             needs=['license'], tasks=[('adv', 'tacztycoon:main/first_order')], rewards=[('cash', 1500)]),
        dict(id='metal_parts', at=(5, 2), icon='tacztycoon:copper_gun_barrel', title='Metallurgy', subtitle='Parts with traits',
             text=['Barrels, receivers and triggers made of other metals give a gun traits: copper arcs to the next enemy,',
                   'osmium pins shooters down, brass hits hard every 4th shot, zinc stops bullets, nickel pulls in the loot.',
                   'Arms Fabricator: a Standard Barrel + 2 ingots (receiver + 3, trigger + 1). The Field Manual lists them all.'],
             needs=['machine'], tasks=[('item', 'tacztycoon:copper_gun_barrel', 1)], rewards=[('item', 'mekanism:ingot_osmium', 3)]),
        dict(id='tablet', at=(5, 1), icon='tacztycoon:tycoon_tablet', title='Remote Management', subtitle='The Tycoon Tablet',
             text=['See income, machines, orders and alerts from anywhere.'],
             needs=['multiblock'], tasks=[('adv', 'tacztycoon:main/tablet')], rewards=[('xp', 10)]),
        dict(id='company', at=(6, 2), icon='tacztycoon:trading_post', title='Incorporated', subtitle='Companies and markets',
             text=['Found a company with friends and trade with other players at the Trading Post.'],
             needs=['orders', 'tablet'], tasks=[('adv', 'tacztycoon:main/company')], rewards=[('cash', 2500)]),
        dict(id='black_market', at=(7, 1), icon='tacztycoon:legendary_core', title='Under the Counter', subtitle='No questions',
             text=['The Black Market sells what no license covers. Prices are steep.'],
             needs=['company'], tasks=[('adv', 'tacztycoon:main/black_market')], rewards=[('xp', 15)]),
        dict(id='millionaire', at=(8, 2), icon='tacztycoon:cash_brick', title='Arms Tycoon', subtitle='$1,000,000 in the bank',
             text=['Hold a million dollars at once. Then think about prestige.'],
             needs=['company'], tasks=[('adv', 'tacztycoon:main/millionaire')], rewards=[('xp', 50)]),
    ]),
    ('Hold the Line', [
        dict(id='first_kill', at=(0, 2), icon='tacztycoon:gunner_zombie_spawn_egg', title='Undead Hunter',
             subtitle='They shoot back',
             text=['Armed undead keep their distance and fire, but every burst is announced: they stop, a red laser',
                   'points at you and a whine rises. When their gun flashes, the shot comes 0.4 s later at the spot',
                   'where you stood. Step aside, keep moving or duck behind cover. Standing still gets you shot.',
                   'Shock Troopers ring the ground before their arc strikes, and enemy grenades mark their blast: get out.'],
             tasks=[('adv', 'tacztycoon:main/first_kill')], rewards=[('item', 'minecraft:golden_apple', 1)]),
        dict(id='armor', at=(1, 1), icon='tacztycoon:tactical_vest', title='Body Armor', subtitle='Stop the bullets',
             text=['Tactical armor cuts bullet damage. Heavy armor cuts more but slows you down.'],
             needs=['first_kill'], tasks=[('item', 'tacztycoon:tactical_vest', 1)], rewards=[('xp', 5)]),
        dict(id='grenades', at=(1, 3), icon='tacztycoon:frag_grenade', title='Fire in the Hole', subtitle='Grenades',
             text=['Frag, incendiary, cryo, shock, smoke and flashbangs. Hordes bunch up; grenades love that.'],
             needs=['first_kill'], tasks=[('item', 'tacztycoon:frag_grenade', 8)], rewards=[('item', 'tacztycoon:smoke_grenade', 2)]),
        dict(id='security', at=(2, 3), icon='securitycraft:keypad', title='Lock Down', subtitle='SecurityCraft',
             text=['Reinforced blocks cannot be broken by mobs. Keypads, mines and lasers keep your base yours.'],
             needs=['grenades'], tasks=[('item', 'securitycraft:keypad', 1), ('item', 'securitycraft:mine', 4)],
             rewards=[('xp', 8)]),
        dict(id='kills', at=(2, 1), icon='tacztycoon:soldier_zombie_spawn_egg', title='Thin the Herd', subtitle='25 armed undead',
             text=['Every kill pays a bounty.'],
             needs=['armor'], tasks=[('kill', 'tacztycoon:gunner_zombie', 25)], rewards=[('cash', 1000)]),
        dict(id='turret', at=(3, 2), icon='tacztycoon:sentry_turret', title='Sentry Mode', subtitle='Automated defence',
             text=['Sentry Turrets fire your ammunition at anything hostile in range. Feed them power and rounds.'],
             needs=['kills', 'security'], tasks=[('adv', 'tacztycoon:main/turret')], rewards=[('item', 'tacztycoon:rifle_casings', 64)]),
        dict(id='turret_kill', at=(4, 1), icon='tacztycoon:sentry_turret', title='Automated Defence', subtitle='Let it work',
             text=['Let a turret make a kill on its own.'],
             needs=['turret'], tasks=[('adv', 'tacztycoon:main/turret_kill')], rewards=[('xp', 10)]),
        dict(id='horde', at=(4, 3), icon='tacztycoon:war_horn', title='Hold the Line', subtitle='Survive a horde',
             text=['Horde nights come every few days. Be home before dark, with walls, turrets and ammo.'],
             needs=['turret'], tasks=[('adv', 'tacztycoon:main/horde')], rewards=[('cash', 2500), ('xp', 15)]),
        dict(id='cannon', at=(5, 3), icon='createbigcannons:cannon_mount', title='Big Guns', subtitle='Create Big Cannons',
             text=['A cannon on a mount, powered by Create, turns a horde into a crater.'],
             needs=['horde'], tasks=[('item', 'createbigcannons:cannon_mount', 1)], rewards=[('xp', 15)]),
        dict(id='aircraft', at=(5, 1), icon='immersive_aircraft:biplane', title='Air Support', subtitle='Take to the sky',
             text=['A biplane gets you over the horde, and home again.'],
             needs=['turret_kill'], tasks=[('item', 'immersive_aircraft:biplane', 1)], rewards=[('xp', 15)]),
        dict(id='convoy', at=(5, 4), icon='tacztycoon:technical_kit', title='Wheels', subtitle='Armoured vehicles',
             text=['Buy a vehicle kit from the Shopkeeper (Vehicles tab) or build it cheaper in a Vehicle Bay from engines,',
                   'armour plate, wheels and guns made in the Arms Fabricator. Use the kit on the ground, right-click to get in.',
                   'WASD drives, Space brakes, X switches seats, Shift gets out. The gunner fires with the mouse.',
                   'Feed it Fuel Canisters or diesel buckets, ammo and repair kits with a right-click.',
                   'From horde night 35 the dead bring vehicles of their own. Wreck them for parts.'],
             needs=['horde'], tasks=[('item', 'tacztycoon:technical_kit', 1)],
             rewards=[('item', 'tacztycoon:fuel_canister', 4), ('item', 'tacztycoon:hmg_belt', 4)]),
        dict(id='tank', at=(6, 4), icon='tacztycoon:battle_tank_kit', title='Heavy Armour', subtitle='A battle tank',
             text=['A 120 mm cannon, two machine guns and armour that shrugs off bullets. Bring a gunner and a commander.'],
             needs=['convoy'], tasks=[('item', 'tacztycoon:battle_tank_kit', 1)],
             rewards=[('item', 'tacztycoon:tank_shell', 8), ('xp', 30)]),
        dict(id='warlord', at=(6, 2), icon='tacztycoon:warlord_spawn_egg', title='Warlord Down', subtitle='The horde boss',
             text=['The last wave of a horde night brings a Warlord. Kill it.'],
             needs=['horde'], tasks=[('adv', 'tacztycoon:main/warlord')], rewards=[('cash', 5000), ('xp', 25)]),
        dict(id='overlord', at=(7, 2), icon='tacztycoon:overlord_spawn_egg', title='Last Stand', subtitle='The Overlord',
             text=['From night 63, horde nights end with the Overlord. It carries intel: the way out (Operation Last Stand).'],
             needs=['warlord'], tasks=[('adv', 'tacztycoon:main/overlord')], rewards=[('cash', 25000), ('xp', 50)]),
    ]),
    ('Operation Last Stand', [
        dict(id='ols_intel', at=(0, 2), icon='tacztycoon:intel_dossier', title='Need to Know', subtitle='Intel',
             text=['Warlords, Overlords, some demolishers and juggernauts, and the chests of bunkers, armouries and vaults',
                   'carry Intel Dossiers. Use one to read it. Somebody armed the dead, and somebody is still flying.'],
             tasks=[('adv', 'tacztycoon:main/intel')], rewards=[('xp', 5)]),
        dict(id='ols_story', at=(1, 1), icon='minecraft:writable_book', title='The Whole Story', subtitle='All twelve',
             text=['Read all twelve pieces of intel.'],
             needs=['ols_intel'], tasks=[('adv', 'tacztycoon:main/all_intel')], rewards=[('cash', 5000)]),
        dict(id='ols_codes', at=(1, 3), icon='tacztycoon:evac_codes', title='Evac Codes', subtitle='8 intel + paper',
             text=['Eight Intel Dossiers and a sheet of paper make the Evac Codes: the last helicopter\'s frequency.'],
             needs=['ols_intel'], tasks=[('item', 'tacztycoon:evac_codes', 1)], rewards=[('xp', 10)]),
        dict(id='ols_hardware', at=(2, 2), icon='mekanism:ultimate_control_circuit', title='The Best of Everything',
             subtitle='Every production line',
             text=['The Evac Beacon needs the top of every line: an Ultimate Control Circuit (Mekanism), a 64k storage',
                   'component (AE2), an advanced electronic component (Immersive Engineering), a precision mechanism (Create),',
                   'a reactor controller (Extreme Reactors), a niotic capacitor (Powah), a fire control computer and a beacon.'],
             needs=['ols_codes'], tasks=[('item', 'mekanism:ultimate_control_circuit', 1), ('item', 'ae2:cell_component_64k', 1),
                                         ('item', 'immersiveengineering:component_electronic_adv', 1),
                                         ('item', 'create:precision_mechanism', 1), ('item', 'bigreactors:basic_reactorcontroller', 1),
                                         ('item', 'powah:capacitor_niotic', 1)],
             rewards=[('xp', 20)]),
        dict(id='ols_beacon', at=(3, 2), icon='tacztycoon:evac_beacon', title='Evac Beacon', subtitle='Light it and they come',
             text=['Build the Evac Beacon. Place it under open sky, on flat ground with room around it for the helicopter.',
                   'Calling the evac costs $250,000. Use the beacon twice to confirm.',
                   '',
                   'Night falls at once and ten waves come for the beacon: vehicles, a Warlord halfway, the Overlord last.',
                   'Stay within 64 blocks of it. If nobody holds it for 30 seconds, it burns out. Nobody sleeps.',
                   'Bring walls, turrets, cannons, ammunition, food and friends.'],
             needs=['ols_hardware'], tasks=[('item', 'tacztycoon:evac_beacon', 1)], rewards=[('item', 'minecraft:golden_apple', 4)]),
        dict(id='ols_evac', at=(4, 2), icon='tacztycoon:last_stand_medal', title='Operation Last Stand', subtitle='Ride it out',
             text=['Hold the landing zone until dawn (or clear every wave). The helicopter lands on the beacon: use it, or',
                   'stand by its doors. When it lifts off, you have won Last Stand.'],
             needs=['ols_beacon'], tasks=[('adv', 'tacztycoon:main/evacuated')], rewards=[('cash', 100000), ('xp', 100)]),
        dict(id='ols_endless', at=(5, 2), icon='tacztycoon:war_horn', title='Endless', subtitle='It does not stop',
             text=['The world goes on after the evac. The hordes keep coming, and every horde now pays double.',
                   'Prestige, the million, the Moon: the rest is yours.'],
             needs=['ols_evac'], tasks=[('check',)], rewards=[('item', 'tacztycoon:war_horn', 1)]),
    ]),
    ('Industry', [
        dict(id='andesite', at=(0, 1), icon='create:andesite_alloy', title='Andesite Alloy', subtitle='Create begins',
             text=['Andesite alloy is the base of every Create machine.'],
             tasks=[('item', 'create:andesite_alloy', 16)], rewards=[('xp', 3)]),
        dict(id='water_wheel', at=(1, 1), icon='create:water_wheel', title='Rotational Power', subtitle='Water wheels',
             text=['Water wheels and windmills turn shafts; shafts turn everything else.'],
             needs=['andesite'], tasks=[('item', 'create:water_wheel', 1)], rewards=[('item', 'create:shaft', 16)]),
        dict(id='press', at=(2, 1), icon='create:mechanical_press', title='Mechanical Press', subtitle='Plates and sheets',
             text=['The press makes the metal sheets that gun parts and machines need.'],
             needs=['water_wheel'], tasks=[('item', 'create:mechanical_press', 1)], rewards=[('xp', 5)]),
        dict(id='brass', at=(3, 1), icon='create:brass_ingot', title='Brass', subtitle='Mixer and basin',
             text=['Mix copper and zinc in a heated basin for brass: casings, ammunition and logistics.'],
             needs=['press'], tasks=[('item', 'create:brass_ingot', 16)], rewards=[('xp', 8)]),
        dict(id='infuser', at=(0, 3), icon='mekanism:metallurgic_infuser', title='Metallurgic Infuser', subtitle='Mekanism',
             text=['Infuse iron with carbon for steel, the backbone of Mekanism and military-grade parts.'],
             tasks=[('item', 'mekanism:metallurgic_infuser', 1)], rewards=[('item', 'minecraft:coal', 16)]),
        dict(id='steel', at=(1, 3), icon='mekanism:ingot_steel', title='Steel', subtitle='Gun steel starts here',
             text=['Make a stack of steel.'],
             needs=['infuser'], tasks=[('item', '#forge:ingots/steel', 32)], rewards=[('xp', 8)]),
        dict(id='ore_processing', at=(2, 3), icon='mekanism:enrichment_chamber', title='Ore Doubling', subtitle='More from every ore',
             text=['The Enrichment Chamber doubles ore. Later machines triple and quadruple it.'],
             needs=['steel'], tasks=[('item', 'mekanism:enrichment_chamber', 1)], rewards=[('xp', 8)]),
        dict(id='quarry', at=(4, 2), icon='quarryplus:quarry', title='The Quarry', subtitle='Let the machine dig',
             text=['QuarryPlus quarries dig out a whole area for you. In Last Stand they are built with Mekanism',
                   'steel and Create brass, so they come after your first factories. The Create Ore Excavation drill, the',
                   "Immersive Engineering Excavator and Mekanism's Digital Miner are other ways to dig at scale."],
             needs=['brass', 'ore_processing'], tasks=[('item', 'quarryplus:quarry', 1)], rewards=[('xp', 15)]),
        dict(id='digital_miner', at=(5, 3), icon='mekanism:digital_miner', title='Digital Miner', subtitle='Only the ores',
             text=['Filters for exactly the ores you want and leaves the rest in the ground.'],
             needs=['quarry'], tasks=[('item', 'mekanism:digital_miner', 1)], rewards=[('xp', 20)]),
        dict(id='ae2', at=(5, 1), icon='ae2:controller', title='Digital Storage', subtitle='Applied Energistics 2',
             text=['An ME network stores, sorts and autocrafts everything.'],
             needs=['quarry'], tasks=[('item', 'ae2:controller', 1), ('item', 'ae2:drive', 1)], rewards=[('xp', 20)]),
        dict(id='yellorium', at=(3, 4), icon='bigreactors:yellorium_ingot', title='Yellorium', subtitle='Extreme Reactors',
             text=['Yellorite ore smelts into Yellorium, the fuel of Extreme Reactors.'],
             needs=['ore_processing'], tasks=[('item', 'bigreactors:yellorium_ingot', 16)], rewards=[('xp', 10)]),
        dict(id='reactor', at=(4, 4), icon='bigreactors:basic_reactorcontroller', title='Critical Mass', subtitle='Build a reactor',
             text=['Extreme Reactors are multiblocks you build to any size: casing, a controller, fuel rods and a power tap.',
                   'Bigger and better-cooled reactors make more power from the same fuel. Pair a reactor with a turbine for',
                   'even more. The Extreme Book explains every part.'],
             needs=['yellorium'], tasks=[('item', 'bigreactors:basic_reactorcontroller', 1)], rewards=[('xp', 20)]),
        dict(id='inferium', at=(0, 5), icon='mysticalagriculture:inferium_essence', title='Inferium', subtitle='Mystical Agriculture',
             text=['Inferium essence grows from mob kills and Inferium crops. It is the start of resource farming.'],
             tasks=[('item', 'mysticalagriculture:inferium_essence', 64)], rewards=[('xp', 5)]),
        dict(id='iron_seeds', at=(1, 5), icon='mysticalagriculture:iron_seeds', title='Growing Metal', subtitle='Resource crops',
             text=['Grow iron instead of mining it.'],
             needs=['inferium'], tasks=[('item', 'mysticalagriculture:iron_seeds', 1)], rewards=[('xp', 10)]),
        dict(id='computer', at=(3, 5), icon='computercraft:computer_normal', title='Computers', subtitle='CC: Tweaked',
             text=['Program your base: turret controllers, alarms, auto-crafting, anything Lua can do.'],
             needs=['iron_seeds'], tasks=[('item', 'computercraft:computer_normal', 1)], rewards=[('xp', 10)]),
    ]),
    ('Beyond', [
        dict(id='the_end', at=(0, 1), icon='minecraft:ender_eye', title='The End', subtitle='Dragon country',
             text=['One life, one dragon. Take your best gun.'],
             tasks=[('dim', 'minecraft:the_end')], rewards=[('xp', 20)]),
        dict(id='dragon', at=(1, 1), icon='minecraft:dragon_head', title='Free the End', subtitle='Kill the dragon',
             needs=['the_end'], text=['Kill the Ender Dragon.'],
             tasks=[('kill', 'minecraft:ender_dragon', 1)], rewards=[('cash', 10000), ('xp', 30)]),
        dict(id='rocket', at=(0, 3), icon='ad_astra:tier_1_rocket', title='Escape Velocity', subtitle='Ad Astra',
             text=['Build a Tier 1 rocket and fuel it. The Moon has resources the Overworld does not.'],
             tasks=[('item', 'ad_astra:tier_1_rocket', 1)], rewards=[('xp', 20)]),
        dict(id='moon', at=(1, 3), icon='ad_astra:moon_stone', title='The Moon', subtitle='Small step',
             text=['Land on the Moon. Bring oxygen.'],
             needs=['rocket'], tasks=[('dim', 'ad_astra:moon')], rewards=[('cash', 5000), ('xp', 25)]),
    ]),
]


TUTORIAL = """<h2>Last Stand</h2>
<p>You have one life. When you die in Last Stand you can only watch, so read the quests before you take risks.</p>
<p>The quests are split into chapters: Last Stand (staying alive and Tinkers' tools), Boot Camp (your first three days), Guns and Business, Operation Last Stand (the way out), Hold the Line, Industry and Beyond. Finish a quest to unlock the ones after it, and claim its rewards in the quest window.</p>
<hr/>
<hint color="red" icon="tacztycoon:frag_grenade" title="Remember:">
    <p>Normal tools cannot be crafted. Build every tool with Tinkers' Construct. The dead carry guns, and a horde comes every few nights.</p>
</hint>
<hr/>
<p>Press U to open this book at any time. Good luck, soldier.</p>
"""


def item_icon(item):
    return {'type': 'heracles:item', 'item': item}


def task_json(task, n):
    kind = task[0]
    if kind == 'item':
        return f'item{n}', {'type': 'heracles:item', 'item': task[1], 'amount': task[2]}
    if kind == 'check':
        return 'check', {'type': 'heracles:check'}
    if kind == 'kill':
        return f'kill{n}', {'type': 'heracles:kill_entity', 'entity': {'type': task[1]}, 'amount': task[2]}
    if kind == 'adv':
        return f'advancement{n}', {'type': 'heracles:advancement', 'advancements': [task[1]]}
    if kind == 'dim':
        return f'dimension{n}', {'type': 'heracles:changed_dimension', 'to': task[1]}
    raise ValueError(task)


def reward_json(reward, n):
    kind = reward[0]
    if kind == 'item':
        return f'item{n}', {'type': 'heracles:item', 'item': {'id': reward[1], 'count': reward[2]}}
    if kind == 'xp':
        return f'xp{n}', {'type': 'heracles:xp', 'amount': reward[1]}
    if kind == 'cash':
        return f'cash{n}', {'type': 'heracles:command', 'icon': item_icon('tacztycoon:cash_bundle'),
                            'command': f'tycoon admin give @s {reward[1]}'}
    raise ValueError(reward)


def folder(name):
    return re.sub(r'[^a-z0-9]', '', name.lower())


def build():
    if os.path.isdir(OUT):
        shutil.rmtree(OUT)
    ids, used = set(), {'items': set(), 'entities': set(), 'advancements': set(), 'dimensions': set()}
    for chapter, quests in CHAPTERS:
        for q in quests:
            qid = f"{folder(chapter)}_{q['id']}"
            assert qid not in ids, qid
            ids.add(qid)
    for chapter, quests in CHAPTERS:
        os.makedirs(os.path.join(OUT, 'quests', folder(chapter)), exist_ok=True)
        for q in quests:
            qid = f"{folder(chapter)}_{q['id']}"
            deps = [f"{folder(chapter)}_{d}" for d in q.get('needs', [])]
            for d in deps:
                assert d in ids, f'{qid} needs unknown quest {d}'
            tasks = dict(task_json(t, i + 1) for i, t in enumerate(q['tasks']))
            rewards = dict(reward_json(r, i + 1) for i, r in enumerate(q.get('rewards', [])))
            data = {
                'display': {
                    'icon': item_icon(q['icon']),
                    'title': q['title'],
                    'subtitle': q.get('subtitle', ''),
                    'description': q.get('text', []),
                    'groups': {chapter: {'position': [q['at'][0] * STEP, q['at'][1] * STEP]}},
                },
                'settings': {'unlockNotification': True},
                'dependencies': deps,
                'tasks': tasks,
                'rewards': rewards,
            }
            with open(os.path.join(OUT, 'quests', folder(chapter), qid + '.json'), 'w', encoding='utf-8') as fh:
                json.dump(data, fh, indent=2)
                fh.write('\n')
            used['items'].add(q['icon'])
            for t in q['tasks']:
                if t[0] == 'item' and not t[1].startswith('#'):
                    used['items'].add(t[1])
                elif t[0] == 'kill':
                    used['entities'].add(t[1])
                elif t[0] == 'adv':
                    used['advancements'].add(t[1])
                elif t[0] == 'dim':
                    used['dimensions'].add(t[1])
            for r in q.get('rewards', []):
                if r[0] == 'item':
                    used['items'].add(r[1])
    with open(os.path.join(OUT, 'tutorial.html'), 'w', encoding='utf-8') as fh:
        fh.write(TUTORIAL)
    with open(os.path.join(OUT, 'groups.txt'), 'w', encoding='utf-8') as fh:
        fh.write('\n'.join(name for name, _ in CHAPTERS) + '\n')
    with open(os.path.join(HERE, 'quest-ids.json'), 'w', encoding='utf-8') as fh:
        json.dump({k: sorted(v) for k, v in used.items()}, fh, indent=1)
    return len(ids)


if __name__ == '__main__':
    print(f'{build()} quests written')
