# TaCZ Tycoon Edition

A tycoon add-on for **Timeless and Classics Zero (TaCZ)** on **Minecraft 1.20.1 Forge**.
Every gun, round and attachment comes out of **your own factory**: **Create** production lines, faster **Mekanism**,
**Immersive Engineering** and **Tinkers' Construct** routes, and four Tycoon machines. Sell to an **Arms Dealer** NPC,
climb five business ranks, and spend your money at a **Shopkeeper** NPC on machines, materials, blueprints,
gun enchantments and supplies. Kit yourself out with Tinkers'-forged and Chlorophyte gun parts, tactical armour and hand grenades,
and roll out in **armoured vehicles**: a technical, a utility truck, an APC and a battle tank.

## Showcase

[![TaCZ Tycoon in action: the factory, the Blaze Thrower, the battle tank, a horde night, base defence, a door breach and the evac. Click for the full video.](docs/showcase.gif)](docs/showcase.mp4)

**[Watch the full 60-second showcase](docs/showcase.mp4)** (MP4, 720p, 9 MB): the arms factory, the Blaze Thrower, armoured
vehicles, horde nights under the blood moon, base defence, world events, the wasteland and Operation Last Stand's evac.
Everything in it is real gameplay, recorded on a test server.

## Requirements

| Mod | Version | Needed? |
|---|---|---|
| Minecraft Forge | 1.20.1, 47.x | Required |
| Timeless and Classics Zero | 1.1.4 or newer | Required. Every gun your version has is craftable; legendary and Tycoon Arms guns work on all of them |
| Create | 0.5.1 or 6.x for 1.20.1 | Required |
| Mekanism (+ Generators) | 10.4.x | Optional. Cheaper materials, nitro propellant, elite parts |
| Immersive Engineering | 10.x for 1.20.1 | Optional. Metal Press, Arc Furnace, Crusher and Blast Furnace routes |
| Tinkers' Construct (+ Mantle) | 3.x for 1.20.1 | Optional. Melting and casting routes |
| JEI | any | Recommended, so you can look up every recipe in game |

## Install

1. Download `tacztycoon-7.19.0.jar` (see *Download* below).
2. Put it in your `mods` folder next to TaCZ and Create (plus any of Mekanism, Immersive Engineering and Tinkers' Construct).
3. Start the game. Every player starts with **$250**.

## How the game loop works

1. **Hire an Arms Dealer.** Craft an *Arms Dealer Contract* (2 paper, a gold ingot and black dye), then right-click a block to place him.
2. **Make Scrap guns.** Press iron into sheets with a Create Mechanical Press. Craft Scrap parts at a crafting table, then a Glock, CZ 75, M1911, UZI, TEC-9, DB-2 shotgun and more.
3. **Sell.** Right-click the dealer, drop guns, ammo, parts or attachments into his grid, and press **Sell All**. Tooltips show *"Sells for $X"*.
4. **Hire a Shopkeeper** (same recipe with green dye). Buy machines, blueprints, materials, Mekanism gear, attachments and supplies. More stock unlocks as you rank up.
5. **Climb the tiers.** Parts come in four tiers, and each needs more machines and better materials. A gun is as good as the parts you build it from (see *Guns: one blueprint, any parts*). The table shows each gun's usual tier and list price, which the crafting-table and Mechanical Crafter recipes use:

| Tier | Machines | Key material | Example guns | List price |
|---|---|---|---|---|
| Scrap | Crafting table + press | Iron sheets | Glock 17, UZI, TEC-9, M1897 | $145–$275 |
| Standard | Create lines or Tycoon machines | Gun Steel | AKM, M16A1, MP5, SVD, Kar98k | $300–$650 |
| Military-Grade | + precision mechanisms | Tactical Polymer | M4A1, HK-416, AK-12, P90, RPG-7 | $1,015–$1,875 |
| Elite | Superheated mixer, Mekanism or the Foundry | Tactical Alloy | SCAR-H, M249, AWM, M107, Minigun | $3,200–$6,330 |
| **Legendary** | Arms Fabricator or Mechanical Crafters + Legendary Core | Everything | Sunforge, Ironwall, Thunderclap... | $18,700–$24,200 |

6. **Build a factory.** The four **Tycoon machines** are the cheapest way to make everything (see below). Feed finished goods into a **Shipping Crate** with hoppers, funnels or belts and get paid automatically, even while you're offline.

![Generator, foundry, rifling lathe, arms fabricator, cartridge loader, gunsmith bench and shipping crate, in game](https://raw.githubusercontent.com/UnbrokenPyrex/AmunitionHill/screens/03_closeup_left.png)

*Screenshot taken automatically by CI on every build: a real client joins a real server and photographs every machine running.*

## Guns: one blueprint, any parts

Every gun has **one blueprint**, and the parts you build it from decide how good it is.

* **Build:** in the **Arms Fabricator**, put the blueprint (never used up) next to **any** receiver, barrel, trigger group and, if the gun has one, stock. Every gun also takes **recoil springs and frame sheets** of its tier (Iron Sheets for Scrap, Gun Steel Sheets for Standard, Polymer Sheets for Military-Grade, Tactical Alloy Sheets for Elite): two of each for a handgun, three of each for a gun with a stock. Mix and match: Scrap, Standard, Military-Grade, Elite, Tinkers' metal or Chlorophyte parts. Long guns take two matching barrels.
* **Quality:** the gun's quality comes from its parts (receiver and barrel count most). Scrap x0.90 damage, Standard x1.00, Military-Grade x1.10, Elite x1.20.
* **Value:** the Arms Dealer pays for what went into it: 1.5x the parts' value + $30 + a bit for the gun model. An AK built from elite parts sells for far more than one built from scrap.
* **Traits:** every Tinkers' metal or Chlorophyte barrel, receiver or trigger adds its metal's trait to the gun.
* **Upgrade later at the Gunsmith Bench:** put the gun and a new part in, take the upgraded gun out, and the old part comes back to you. The bench shows the gun lying on it, plus its parts, quality, value and traits.
* The gun's tooltip lists its quality, parts and traits.

**Ammo in a backpack still counts.** A reload takes the rounds in your pockets first, then the rest straight out of the ammo and ammo boxes in a backpack you carry (Sophisticated Backpacks, or any carried item with an inventory), whether it sits in your inventory, on your back in the Curios slot or in the chest-armour slot. Nothing is moved into your inventory: with 3 rounds in your pockets and a box in the backpack, an empty 17-round Glock takes the 3 and then 14 from the box. You can start a reload with empty pockets. The boxes stay in the backpack and just get lighter, and the reserve number on the gun HUD counts what the backpacks and pouches hold as well as your pockets (`tacz.backpackAmmo`). (Tycoon shows TaCZ one more inventory slot, after your own, holding a box with every round in your backpacks; what TaCZ takes from it comes out of the backpacks the same tick.)

**Ammo Pouch.** Five leather, a string and an iron nugget make a pouch that carries 9 TaCZ ammo boxes (right-click it
to open the 3x3 grid, or right-click a box onto it in your inventory, like a bundle). Kept anywhere in your inventory it
feeds the gun in your hand the same way a backpack does, straight from the pouch, and it is used first; kept inside a
backpack it still works (pouches in a backpack come next, then the backpack's own ammo). Its tooltip and screen show the
rounds it carries, by type.

## Drafting Table: craft any blueprint

The **Drafting Table** (crafting table + paper + 2 blue dye + planks, or $250 from the Shopkeeper) draws blueprints without needing the gun. Open it, pick a tab (Scrap, Standard, Military-Grade, Elite, Tycoon Arms, Elemental Arms, Legendary) or type in the search box, and click a gun. The cost comes out of your inventory; red icons are the materials you are missing.

| Blueprint | Cost |
|---|---|
| Scrap gun | 4 paper, 1 blue dye, 2 iron ingots |
| Standard gun | 6 paper, 1 blue dye, 2 gun steel ingots |
| Military-Grade gun | 8 paper, 2 blue dye, 2 tactical polymer, 1 gold ingot |
| Elite gun | 8 paper, 2 blue dye, 2 tactical alloy sheets, 1 diamond |
| Tycoon Arms / Elemental Arms | its tier's cost + 1 of its signature item |
| Legendary | 8 paper, 2 blue dye, a Legendary Core + its signature items |

JEI shows every drafting recipe; with the Drafting Table open, its **+** button draws the blueprint (shift-click: as many as you can afford, up to 16).

## Elemental weapons and parts

Five elements, each with its own **trait**. You get them two ways, and they stack (up to level IV):

* **Elemental parts**: a barrel, receiver and trigger for each element, made in the Arms Fabricator from a Standard part plus the element's materials (barrel 2 units, receiver 3, trigger 1). They count as Military-Grade for quality and mix with any other parts.
* **Elemental Arms**: guns with the element built in.

| Element | Materials per unit | Trait | What it does |
|---|---|---|---|
| Blaze | 1 blaze rod | **Blazing** | Sets targets on fire, +6% damage per level to burning targets. At III every hit bursts into a ring of fire. |
| Cryo | 2 packed ice + 4 snowballs | **Deep Freeze** | Freezes targets like powder snow (slower, then frozen solid); frozen-solid targets shatter for +15% per level. |
| Storm | 1 lightning rod + 2 redstone | **Chain Lightning** | Each hit arcs to more hostile mobs nearby; wet targets take extra damage. |
| Soul | 2 soul sand + 1 ghast tear | **Soul Harvest** | Withers targets and heals you; kills give stacking absorption hearts; extra damage to undead. |
| Ender | 1 ender pearl + 1 chorus fruit | **Warp** | A chance to fling the target away and mark it (it glows); marked targets take extra damage. |

| Elemental Arms | Tier | Element | Built on |
|---|---|---|---|
| **Ember** | Scrap | Blaze I | M1911 pistol |
| **Hellhound** | Standard | Blaze II | sawn-off shotgun (dragon's breath) |
| **Blaze Thrower** | Elite | Blaze III | a flamethrower: short range, a spray of fire |
| **Magma Mortar** | Elite | Blaze III | grenade launcher with fire shells |
| **Glacier** | Military-Grade | Cryo II | bolt-action rifle |
| **Avalanche** | Elite | Cryo III | battle rifle |
| **Stormcaller** | Military-Grade | Storm II | SMG |
| **Soulreaver** | Military-Grade | Soul II | hand cannon |
| **Voidpiercer** | Elite | Ender III | anti-materiel rifle |

New grenades: **Cryo Grenade** (freezes everything within 5 blocks) and **Shock Grenade** (chain lightning to everything within 5 blocks and a short stun). Area effects never hit you, your pets or allies, and only hit other players if `elementsHitPlayers` is on.

## Structures

Abandoned arms-trade sites generate in new chunks, with loot chests full of **blueprints** (random guns of the site's tier), parts, ammo, grenades and **cash** (right-click a *Bundle of Cash* ($100) or a *Brick of Cash* ($1,000) to bank it).

| Structure | Where | Best loot |
|---|---|---|
| **Abandoned Gun Shop** | Plains, forests, savanna, taiga, meadows | Scrap and Standard blueprints, parts, ammo, cash |
| **Military Bunker** | Deserts, badlands, savanna, plains, snowy plains, taiga | Military blueprints, tactical armour, grenades, **Vault Maps** |
| **Smuggler Camp** | Jungles | Military and Tycoon Arms blueprints, Chlorophyte, cash |
| **Blaze Forge** | The Nether | Elemental Arms blueprints, Blaze parts, an Arms Foundry (guarded by blazes) |
| **Frozen Outpost** | Snowy biomes | Cryo parts, Glacier and Avalanche blueprints, cryo grenades |
| **Lost Arms Vault** | Deep underground (follow a Vault Map) | Elite and **Legendary** blueprints, Legendary Cores, bricks of cash (guarded) |
| **Forward Firebase** | Plains, savanna, deserts, taiga, badlands | Ammo by the crate, a military armoury, grenades; a watchtower with a spotlight, a truck wreck |
| **Radio Tower** | Hills, meadows, plains, taiga, snowy plains | Intel and military parts, ammo, a crash-site cache under a red-lit mast |
| **Ammunition Depot** | Plains, deserts, savanna, snowy plains, badlands | Racks of ammo crates, a military armoury, a sentry turret; a truck at the dock |
| **Power Substation** | Plains, forests, taiga, savanna, snowy plains | A Combustion Generator and a Tesla Coil to carry off, a military armoury, ammo; a truck wreck |
| **Scrapyard** | Plains, deserts, savanna, badlands, taiga | An Arms Recycler to carry off, heaps of iron and copper, a military armoury, two wrecks to strip |

Find one with `/locate structure tacztycoon:gun_shop` (and so on).

![Every structure, placed side by side by the CI test](https://raw.githubusercontent.com/UnbrokenPyrex/AmunitionHill/screens/21_structure_300.png)

## Multiblocks and the Gunsmith Wrench

Build a 3x3x3 frame around any of the four machines and hit it with the **Gunsmith Wrench** to turn it into a super machine:

| Multiblock | Built around | Runs at once | Speed | Energy per craft |
|---|---|---|---|---|
| **Industrial Arms Foundry** | Arms Foundry | 4 | 2x | 80% |
| **Precision Lathe Array** | Rifling Lathe | 4 | 2x | 80% |
| **Ammunition Plant** | Cartridge Loader | 8 | 2x | 75% |
| **Gun Assembly Line** | Arms Fabricator | 2 | 3x | 80% |

The frame: top and bottom layers are **Gunmetal Casings** with a **Power Coil** in the middle; the middle layer has casings in the corners, **Arms Machinery** on the four sides and the machine in the centre. Hit the middle Arms Machinery of any side with the wrench. The four Arms Machinery blocks become **item ports** (insert ingredients, pull products: hoppers, pipes, funnels) and the two Power Coils become **power ports** (2M FE buffer, 50k FE/t). The machine keeps its items and chips; break any block to turn it back into blocks. JEI's **+** works in multiblocks too.

The **Gunsmith Wrench** is this mod's engineer's hammer: it forms multiblocks, reports their status and ports, turns Tycoon machines, picks them up (sneak), and works as a crafting tool (ingot + wrench = sheet).

**Automation everywhere:** machines and multiblocks take items and FE from pipes; the Combustion Generator takes fuel; the Shipping Crate sells whatever is piped in; and the **Gunsmith Bench** now fits parts by itself when guns and parts arrive by hopper or pipe (finished guns and the old parts come out the bottom).

## Sentry Turrets

The **Sentry Turret** holds one of **your** TaCZ guns and fires it through TaCZ at hostile mobs within 24 blocks: the gun's own bullets, sound and fire rate (at 75% damage), with a head that turns and tilts to aim. It never targets players. Give it a gun, ammo (loose rounds or filled ammo boxes) and FE (40 per shot); it reloads itself. Hoppers and pipes can feed it a gun and ammo and pull out spent ammo boxes, any FE cable powers it, redstone can switch it and a comparator reads its ammo. Turret kills of armed undead pay the owner half the bounty (all of it with a Defence License). The Gunsmith Wrench reports its owner, kills and status.

## Redstone and automation

Every Tycoon machine, multiblock, the Gunsmith Bench, the Drafting Table and the Sentry Turret has a **redstone button** in its screen: *Ignored*, *Needs a signal* or *Stops on a signal* (a multiblock listens on any of its 27 blocks). **Comparators** read how full a machine is (on a multiblock, from any of its blocks), the output of a bench or Drafting Table, and a turret's ammo.

The **Drafting Table** now runs jobs: right-click a blueprint in its list to make it the automatic job. It draws one every two seconds from its **Auto in** slots (hoppers and pipes fill them) into its **Auto out** slots (pull them from below).

## Delivery orders, companies and the player market

* **Market demand.** Each day the Arms Dealer wants three guns more than the rest and pays **+50%** for them, at his counter and through Shipping Crates (`economy.demandGuns`, `economy.demandBonus`). The day's picks come from the world seed, so everyone on a server sees the same list; it changes at dawn. They show in a panel beside the Arms Dealer's screen, with their prices, and in a gun's tooltip.
* **Delivery orders.** Traders ask for a set amount of something (ammo, parts, guns, grenades, armour) by a deadline and pay a **bonus** on top of the normal price when it is complete. Everything you sell counts (Arms Dealer, Shipping Crates), or hand items in at the **Order Board**. 3 orders at a time (5 with a Contractor License); they refresh every dawn. `/tycoon orders` opens the board anywhere.
* **Companies.** `/tycoon company create <name>` ($5,000) founds a company with a shared account; invite players, deposit, withdraw (owner), and set a **payroll share** (0-50% of every member's sales goes to the company and still counts towards their own rank). The company account shows under your balance.
* **Player market.** Hold an item and `/tycoon market sell <price>` (or sneak-use a **Trading Post** with it). Anyone can buy it at a Trading Post or with `/tycoon market` (click twice to buy); sellers are paid even when offline, minus a 5% fee.

## Endgame: licenses, the Black Market and prestige

* **Business licenses** (Shopkeeper, Licenses tab; use once, permanent): Sales License Bronze/Silver/Gold (+5% on every sale each), Bounty License (+50% bounties), Logistics License (Shipping Crates pay 85% instead of 75%), Contractor License (+2 delivery orders), Defence License (turrets earn the full bounty).
* **Black Market**: a Shopkeeper tab with six rare offers that change every in-game day (Legendary Cores and blueprints, elite guns and parts, chips, netherite, totems), one of each per player per day.
* **Prestige**: at Arms Tycoon with $1,000,000 in cash, `/tycoon prestige` trades your cash and rank for a permanent **+10%** on every sale and a star next to your rank. Each prestige needs $1M more.

## The look

Every item and block texture is drawn at Minecraft's own 16x16. Tinkers' casts are gold plates with the part's shape pressed into them (the hollow shaded the other way to a raised part), not the part itself in gold. Every Tycoon screen (Shopkeeper, Arms Dealer, the machines, Drafting Table, Gunsmith Bench, generator, sentry turret, Ammo Pouch) shares one look: gunmetal panels with brass trim and rivets, dark recessed slots and lists, olive tabs, brass scrollbars. The Shopkeeper shows a bar of your progress to the next rank. The money counter rolls to a new balance, every change floats off it (green **+$45** for a bounty, red **-$300** for a purchase; quick changes in a row add up), and a thin brass line under your rank fills toward the next one.

## Tycoon Tablet

The **Tycoon Tablet** (craft it from gun steel sheets, glass, redstone and gold, or buy it for $1,500) is your business in your pocket:

* **Overview**: balance, rank progress, sales bonus, company account, income for the last 7 days and the last 24 in-game hours, and today's money by source (sales, Shipping Crates, orders, bounties, market).
* **Machines**: every machine, multiblock, generator, Gunsmith Bench, Drafting Table, Sentry Turret and Shipping Crate you own, with what it is doing (working, idle, no power, output full, out of ammo...), its power and progress, its coordinates and how far away it is. Problems are listed first; filter for problems or turrets.
* **Orders**: your delivery orders with progress and deadlines.

Everything you place is yours; blocks placed before 7.1 join your list the first time you open them (`/tycoon admin claim <player> <from> <to>` hands a whole area to a player). Carrying a tablet warns you in chat when one of your machines runs out of power or fills its output, when a turret runs out of ammo or power, and about orders due today; the bell in the tablet turns the alerts off.

## Advancements and sounds

A **Tycoon advancement tree** (press L): your first sale, money milestones, ranks, prestige, machines, guns, multiblocks (all four for *Heavy Industry*), the Drafting Table job, Chlorophyte, the armed undead, hordes, the Warlord and the Overlord, turrets (and a turret with 100 kills), delivery orders, the market, companies, licenses and the Black Market.

The mod has its own **sounds**: machines and multiblocks running, multiblocks forming, the wrench ratchet, turrets locking on and reloading, the cash register on every sale, rank-up and prestige fanfares, order chimes, the horde-night siren, the boss roar, and the new mobs' zaps, blinks and wails. Guns keep TaCZ's sounds.

## Tycoon Field Manual

Every player gets the **Tycoon Field Manual** on their first join (or craft one: book + iron ingot). It covers everything, from money, orders, companies and licenses to machines, redstone, multiblock layouts (layer by layer), building guns, special guns, turrets and every enemy, with live recipes and item tooltips.

## Armed undead and horde nights

The dead have found the gun racks. **Gunner Zombies**, **Zombie Soldiers**, **Juggernauts**, **Blaze Troopers**, **Frost Raiders**, **Shock Troopers** (lightning arcs), **Soul Reapers** (long-range, lifesteal, fade out) and **Demolishers** (grenade-throwing mini-bosses) carry real TaCZ guns (this mod's custom ones too) and use them properly: they keep their distance, strafe, fire in bursts, reload, and club you up close. They wear tactical armour, don't burn in daylight and don't shoot each other. Every burst is **telegraphed**: the shooter stops, a small **red alert sign** appears over its head and you hear its safety click to fire; 0.4 s before the shot the aim locks (the sign grows and flashes, a glint at the muzzle and a chirp), and the burst goes where you were at the lock (then follows you only slowly). Step aside at the flash, keep moving, or break line of sight while it aims, and it misses; stand still and it doesn't. Shock Troopers charge their arc for a second and mark where it will strike with a ring of sparks, and enemy grenades mark their blast area on the ground. `enemies.aimTimeScale` makes the aim longer or shorter. They only fire when they have a clear shot: solid walls, glass, iron bars, fences and leaves all stop them, so a wall with **iron bars or fence windows** makes a firing slot that your bullets pass through but theirs don't. Kills pay a cash bounty ($15 to $60) and drop rounds for their gun, sometimes the gun itself, parts and blueprints.

**Three specialists** join them from the second wave of a horde and in the wild: **Riot Guards** walk in front behind a shield (what hits the shield from the front does 30%; blasts, fire and anything from the side or behind go through), **Field Medics** hang back and mend the worst-hurt undead within 10 blocks every 2.5 seconds, and **Commissars** give the undead within 12 blocks Speed and Strength while they stand; kill one and its squad is slowed, weakened and pinned for a few seconds.

**They fight as a squad** (`enemies.tactics`):
- **Cover and peeking.** After a burst, or when you hit them, the lighter kinds look for a spot within 8 blocks that you cannot see (behind a solid block), run there, reload if their magazine is low, then step out to the side to shoot again (`enemies.coverChance`; horde waves hide less, wounded ones more). Juggernauts, Demolishers and bosses never hide.
- **Flanking.** In a group of three or more going for the same target, about one in three (gunners, soldiers, blaze and shock troopers) barks a call-out and circles round to about 80 degrees from the rest, without stopping to shoot, while the others keep you busy (`enemies.flanking`).
- **Calling allies.** One that sees you calls the armed undead within 20 blocks onto you.
- **Last known position.** When you break line of sight they move up to where they last saw you, not straight to you; lose them for long enough and they search there before giving up. Horde waves still know where you are.
- **Flush grenades.** Hide from soldiers for a few seconds and one may lob a frag at the corner you went round (one per target every 10 s; `enemies.flushGrenades`).

**Horde nights:** every 7th night by default (`hordeFirstNight` can make the first one later), at dusk, waves come for every player in the Overworld. They ramp up slowly: 2 small waves the first time, bigger waves each horde night and one more wave every second one (up to 5), with heavier kinds unlocking horde by horde (juggernauts from the 3rd, demolishers from the 5th). A horde of 4+ waves ends with a **Warlord** boss (200 health, a minigun or a Legendary, and reinforcements); from day 55 the final boss is the **Overlord**: 360 health, grenade barrages, elite reinforcements and a shield when wounded. Other mods' time-based stat bonuses (Improved Mobs and the like) are taken off the armed undead so they follow this curve (`resetOtherModScaling`). Clearing waves pays everyone in the fight, and surviving the whole horde rolls the reward table (blueprints up to Legendary, ammo, grenades, cash). Want one now? Blow a **War Horn** ($600 at the Shopkeeper).

Enemy bullets do 40% of player damage by default (`gunDamage`); natural spawns, horde frequency, wave count and size are all in the config. Full table in [GUIDE.md](GUIDE.md#armed-undead-and-horde-nights).

**Horde nights look and sound different.** On a horde day the time left until dusk shows at the top of the screen. At dusk an air-raid siren sounds for every player, the sky and fog turn blood red, a blood moon rises and the horde-night music (made for the mod, in `tools/music.py`) replaces the normal music; all of it fades out at dawn. A resource pack can replace `assets/tacztycoon/sounds/music/horde_night.ogg` with any track. Client config: `hordeNight.hordeMusic`, `hordeNight.hordeSky`, `hud.hordeCountdown`. Loading, connecting and death screens show a tip (`tip.tacztycoon.N` lang keys; a modpack can add `tip.tacztycoon.extra.N`).

## Quest book (Field Ops tablet)

Press **U** (or use the Field Ops Tablet) to open the quest book: a military field tablet with the chapters down the left (each with its progress and a badge when rewards are waiting) and every chapter a map of quests that you drag to pan and scroll to zoom. Lines light up and pulse as quests unlock, ready quests pulse, finished ones get a tick, and rewards waiting glow amber. Click a quest for its details: objectives with live progress bars, rewards, and buttons to claim them, tick a box, or **pin** the quest to the side of your screen. **Next objective** (N or Space) jumps to what to do next, Tab changes chapter, and the search box finds any quest. Finishing a quest pops a toast.

Quests are datapack JSON (`data/<namespace>/tycoon_quests/<chapter>.json`): tasks `item` (id or #tag, count; checked in your inventory, not taken), `check`, `kill` (entity or #tag), `advancement` and `dimension`; rewards `item`, `xp` (levels) and `cash`. The mod ships one chapter built from its advancements; a modpack can switch it off with `{"disabled": true}` in `data/tacztycoon/tycoon_quests/tycoon.json`. The server checks every item, entity and advancement a quest names when it starts. Admins: `/tycoon admin quests check|reset <player>|complete <player> <chapter/quest>`.

## Operation Last Stand (the end goal)

Somebody armed the dead. **Intel Dossiers** (dropped by Warlords and Overlords, sometimes by demolishers and juggernauts, and found in bunkers, armouries and vaults) tell the story when you use them; eight and a sheet of paper make the **Evac Codes**, and the codes go into an **Evac Beacon** with the best hardware you can build. Place the beacon under open sky and use it twice to confirm (it costs `finale.evacCost`, $250,000 by default): night falls at once and the **final siege** begins, ten waves (`finale.siegeWaves`) with zombie vehicles, a Warlord halfway and the Overlord last. Stay within 64 blocks of the beacon; if nobody holds it for 30 seconds it burns out. Nobody can sleep.

At dawn, or when the last wave dies, an **evac helicopter** flies in, its door gunners clear what is left and it lands on the beacon. Get in (use it, or stand by its doors); when it lifts off the **credits** roll (your days, hordes, kills, bosses, vehicles wrecked, money and time, then every mod in the game), you get the **Last Stand Medal** and the advancement *Operation Last Stand*, and the world carries on in **endless mode**: horde bounties are multiplied by `finale.endlessRewardMultiplier` (2x). The HUD shows the siege's time to dawn and where the landing zone is. Admins: `/tycoon admin finale start|heli|dawn|board|status`.

## Base defence

From the **second horde night** (`defence.breachFromHorde`), armed undead in a horde that cannot reach you look for a **door** and beat it down: cracks spread across it and you hear them hammering. They only break doors up to hardness 3 (`defence.breachMaxHardness`: wooden doors), never iron doors, the Steel Gate or anything in `#tacztycoon:horde_proof`, and **never any other block**. Juggernauts, demolishers and bosses break a door twice as fast; doors in `#tacztycoon:horde_tough` take four times as long. They respect the `mobGriefing` game rule and claim mods.

| Block | What it does |
|---|---|
| **Reinforced Concrete** | Blast-proof (gray concrete around iron bars, 8 at a time) |
| **Steel Gate** | A door you open by hand; mobs cannot open it and the horde cannot beat it down (gun steel) |
| **Sandbags** | Cheap cover: stops bullets, shrugs off grenades |
| **Wooden Barricade** | Boards over boards: a cheap wall that grenades barely scratch |
| **Barbed Wire** | Slows everything in it and cuts hostile mobs every second (`defence.barbedWireDamage`); mobs walk round it while they can, so it funnels a horde; vehicles crush it |
| **Landmine** | Goes off under a hostile mob or a zombie vehicle; players walk over it (`defence.minesTriggeredByPlayers`); never damages blocks |
| **Claymore** | Faces the way you look when you place it; a hostile mob in its 60-degree cone (6 blocks) sets it off and fragments fly 9 blocks that way |
| **Spotlight** | On FE (`defence.spotlightEnergyPerTick`), at night and during waves it sweeps, locks onto the nearest hostile mob it can see within 40 blocks and gives it (and anything near the beam) a glowing outline for every player; redstone switches it off |
| **Tesla Coil** | On FE (600 a discharge, any cable), every second it arcs into up to three hostile mobs it can see within 9 blocks: 7 damage and a moment of slowness. Never hits players, villagers, pets or bound shadows. A redstone signal switches it off. |

## World events

Between horde nights the radio is busy: every 14 to 24 minutes (`worldEvents.minMinutes`/`maxMinutes`, at most `maxActive` at once, never on horde nights or during a wave or the final siege) something happens 60 to 130 blocks from a player.

| Event | From | What happens | Pays |
|---|---|---|---|
| **Supply Drop** | day 1 | A crate comes down on a parachute trailing red smoke; armed undead come for it when you get close | $200 + ammo, food, parts, defences |
| **Outbreak** | day 5 | A **Zombie Nest** on diseased ground keeps sending armed undead while anyone is near, until it is broken | $600 + a rare drop |
| **Zombie Convoy** | day 10 | Zombie-crewed technicals (trucks and APCs later) guarding a cargo crate | $1,000 + elite parts, blueprints, lots of ammo |
| **Radio Relay** | day 3 | A relay post (an antenna in a ring of sandbags) comes down. Stand within 7 blocks of it for 90 seconds (`relayHoldSeconds`) while it uplinks; its signal draws waves of armed undead every 25 seconds. A green bar shows the uplink (yellow and paused while nobody is by it) | $800 + a supply drop's loot |
| **Bounty Target** | day 7 | A named commander of the armed undead (*Captain Vane*, *The Butcher of Hill 9*...) camps by a fire under his colours with his guard. He has 2.5x his kind's health (a soldier at first, a juggernaut from day 15, a demolisher from day 30) and a red boss bar with his name. Kill him by any means: the bounty goes to the killer, or the nearest player | $1,500 + a convoy's cargo |

Each event is announced in chat with its distance and direction, and a **compass strip** at the top of the screen points to it. The **Field Radio** shows every event on a sweeping radar with its distance, time left and reward; click one to make the compass point there. The first player to open the **Supply Crate** (or break the nest) secures the event and its cash (`worldEvents.rewardMultiplier`). Supply crates only give: nothing can be put in (by hand, hopper or pipe), and an emptied crate vanishes. Events last 20 minutes (`lifetimeMinutes`). When an event is over, the world is put back the way it was: the crate, the nest, scorched or diseased ground and cobwebs go once nobody is standing there (a secured crate stays until you empty it, or 10 more minutes). If Jade's info box covers the compass, the compass slides down below it. Helicopter crashes are not an event: the **old crash site** is a rare structure (see the wasteland below). Admins: `/tycoon admin event list|clear|next|start <type> <player>|at <type> <pos>`.

## Fire support

![An airstrike on red smoke, the UAV marking husks through a wall, the Tactical Flashlight, NVG goggles, a hit from the left at low health, an enemy ping and a Bronze-mastery AKM](docs/fire_support.jpg)

Bought from the Shopkeeper (Gear tab). Throw a marker and the call goes out to *Hilltop*:

| Item | Price / rank | What comes |
|---|---|---|
| **Airstrike Marker** (red smoke) | $2,800, rank 3 | An A-10-style attack jet comes in over your shoulder and drops a line of 6 bombs across the marker |
| **Artillery Marker** (orange smoke) | $1,500, rank 2 | 12 shells land within 9 blocks of the marker over about 6 seconds |
| **Supply Flare** (green smoke) | $900, rank 1 | A supply crate parachutes onto the flare |
| **UAV Uplink** | $400, rank 1 | Every hostile within 96 blocks glows through walls for 30 seconds |

Bombs and shells never hurt players, villagers, the Tycoon NPCs, tame pets, vehicles or loot on the ground, and never break blocks (`fireSupport.hitsPlayers`, `fireSupport.breaksBlocks`). After an airstrike or artillery call you wait 45 seconds (`fireSupport.cooldownSeconds`). Admins: `/tycoon admin support <airstrike|artillery|supply> <pos>`, `/tycoon admin uav <player>`.

## Night ops and weapon mastery

- **Tactical Flashlight**: use it to switch it on. It lights the spot you point at (up to 32 blocks) and the air a few blocks in front of you, with real block light that follows your aim (`nightOps.flashlightLights`). Crafted from glowstone dust, iron, redstone and a button, or $120 from the Shopkeeper.
- **Night-vision goggles**: the Heavy Tactical Helmet's night vision now shows a green twin-tube NVG view when it is dark (toggle with a key in Controls, unbound by default).
- **Dead Fog nights**: from day 3, about one night in eight (never a horde night) a fog rolls in at dusk: 20 blocks of sight, and extra zombies walk in it until dawn (`nightOps.fogChance`, `fogFromDay`, `fogWalkers`). Admins: `/tycoon admin fog on|off|auto`.
- **Combat HUD**: red marks around the crosshair point to whatever just hit you; below three hearts the screen edges pulse red with your heartbeat; and the **Ping** key (mouse button 4 by default) marks the spot you look at, or an enemy, for everyone near you (teammates only if you are in a team). Enemy pings are red and follow the enemy. Each can be switched off in the client config (`combat`).
- **Weapon mastery**: every gun counts the kills made with it: **Bronze** at 25, **Silver** at 100, **Gold** at 250 and **Diamond** at 750. The gun's name takes the rank's colour, its tooltip shows the count and the next rank, its icon carries a chevron in the rank's colour (one for Bronze up to three and a spark for Diamond), and a mastered gun hits harder: +3% at Silver, +6% at Gold, +10% at Diamond (`mastery.enabled`).

## Dusk Legion (companion mod)

The Ammunition Hill pack ships a second mod from this repo, **Dusk Legion** (`dusklegion/`, its own jar; it needs GeckoLib):
levelling for the player, and a legion of the risen dead.

![A Dusk Legion at dusk: a spider, a wolf, a skeleton, armed undead and a juggernaut risen as shadows](docs/dusk_legion.jpg)

- **Ascension**: every kill gives XP (bosses more, spawner mobs and passive animals less). The curve is steep: level 10 is a few
  nights, level 50 is a long campaign. Each level gives 3 points for **Might**, **Vigor**, **Swiftness**, **Focus** and **Dominion**.
- **Binding**: from level 5, a creature you kill leaves an **echo** for 9 seconds. Hold **X** on it to bind it. The chance
  depends on its strength against your bind power: a zombie is easy, a Juggernaut needs levels, and bosses need level 40.
  Binding costs **Umbra**, which refills over time (or drink an Umbra Draught).
- **Any creature, the way it fought in life**: zombies, skeletons, spiders, creepers, golems, animals, modded mobs, and the
  armed undead, which keep their guns and shoot your enemies. Shadows rank up with kills (Wisp to Dread), follow you
  between dimensions, rest for a minute when they fall, and never hurt you, villagers or your pets. Your own gear never
  hurts them either: turrets, mines, claymores, barbed wire, fire support, spotlights, grenades and elemental chains all
  spare your shadows. Hand one a gun and it fights with it (its enchantments included).
- **Abilities** from level 10: Shadow Step, Rallying Mark, Ashen Veil, Exchange, Dread Cry, Arise, Umbral Surge, Grave Tide and Eclipse. Hold **X** and
  press **1-4** to use the four on your ability bar (shown next to the level emblem, with cooldowns).
- **Gates and their masters**: dungeons of sealed halls behind a ring of dark. The masters are fought like souls bosses:
  every blow shows on the ground before it lands, **Dash** (Left Alt) steps through a swing untouched, hitting a master
  while it recovers breaks its poise and staggers it, and below half its health it rages into a second phase.
- **The System**: blue windows for every level, skill, rank and warning; hunter ranks from E to S; three daily quests a
  day from 131, picked for where you are and what is going on (with no penalty for the ones you leave).
- **Dungeons**: round master arenas, dressed halls, galleries of stone Watchers that move only while no one looks at
  them, and rune halls whose floors burn.
- **The Legion screen** (**J**, tabs on keys 1-5): spend points (Status), set your ability bar (Skills), follow the daily
  quest (Quests), and summon, dismiss or release each shadow (Legion, where shadows of one kind stack into one card). **O** (mouse button 5 in the Ammunition Hill pack, where O is TaCZ's interact key) calls or sends back the whole legion.
- **Twenty-five kinds of gate**, five to a rank, laid out fresh each time: halls of many plans, caverns, islands over lava,
  water or nothing, flooded halls; each kind with its own air, its own hazard (cave-ins, gas, fire vents, bitter cold,
  failing lights, void rifts, shelling, live floors, all shown before they land) and its own master in its colours.
- **Twenty-two gate beasts** made from free models and animated (GeckoLib): casters that aim along a line you can see, a
  charging Iron Strider, a fire-breathing Cinder Drake, Blood Nobles that slip behind you. Their trophies sell at the
  Tycoon market and tune a Gate Compass.
- **Bigger gates** (6 to 12 halls) with trial halls that are not a brawl (the gauntlet's blades, a hall to hold, archers
  on walkways above cover, four seals to step on in order), waves that are marked on the floor before they rise,
  sanctuaries to rest in (always one before the master), side treasure rooms, spoils in every cleared hall, and a
  **Return Shard** to get out.
- **One economy with TaCZ Tycoon**: gate masters and lieutenants pay bounties into your Tycoon account; the gate's dead
  drop **mana stones** ranked E to S (the market buys them, traders order them, the crafting grid turns them into
  Legendary Cores, armour plates and machine chips); **mana crystals** mined in the gates make **Mana Grenades**,
  **Gatebane** books (+20% gun damage a level against gate creatures) and optic lenses, and fuel the generators;
  Tycoon's armed dead carry low stones too; a **Hunter Supplies** shop tab; Tycoon cash, grenades, plates and ammunition in gate spoils; the
  System's daily quests pay cash (and count Tycoon kills, gun kills, vehicle miles and money earned); and a quest-book chapter, *The Hunter's Path*, from the first gate to the Black gate and S-rank.
- **Gates keep to the war**: none opens on a horde day, during a wave or the final siege, and on a horde day every open
  gate seals at dusk after a minute's warning, so nobody sits a horde out in a dungeon.
- A **Dusk Legion** quest chapter, 26 advancements and Shopkeeper items (Umbra Draught, Tome of Unmaking for a respec, the hunter's kit).

Full details: [dusklegion/README.md](dusklegion/README.md).

## The wasteland

Five more structures dot the Overworld: **ruined houses**, **gas stations**, **military roadblocks** (sandbags, wire and mines included), **quarantine camps** (with a spotlight on the watchtower) and **old crash sites**. Their chests hold food, ammo, scrap and parts, and the burnt-out **wrecks** beside them (technicals, trucks, APCs, tanks, helicopters; solid cover) can be stripped once for scrap, plates, wheels, fuel and sometimes a working gun: use one. Ten **survivor journals** are hidden in them, telling what happened from the ground.

## Armoured vehicles

Four detailed vehicles, each a full 3D model with its own painted camouflage (and a rusted, bloodied zombie version):
the **Technical** (a pickup with a heavy MG in the bed), the **Utility Truck** (an armoured 4x4 with a ring-mounted
heavy MG), the **APC** (8 wheels, a 30 mm autocannon and a coaxial MG, carries 8, swims) and the **Battle Tank** (a
120 mm cannon, a coaxial MG and a commander's roof MG). Wheels roll and steer, tracks run round their wheels, turrets
turn to where the gunner looks and the guns elevate.

- **Get one**: buy a kit from the Shopkeeper's Vehicles tab, or build it much cheaper in the **Vehicle Bay** (a 3x3
  machine) from parts made in the Arms Fabricator: armour plate, diesel engines, off-road wheels or track assemblies,
  turret rings, a tank cannon, autocannon or heavy MG, and a fire control computer. Use the kit on the ground to deploy
  it; sneak-use an empty hand on the vehicle to pack it up again (armour, fuel and ammo are kept).
- **Drive and fight**: right-click to get in. WASD drives (tanks turn on the spot), Space brakes, Shift gets out and the
  *Switch vehicle seat* key (X) moves you between seats. The gunner (or the driver when nobody else is aboard) fires
  the main gun with the left mouse button and the coaxial MG with the right; the tank commander works the roof MG.
  Shells explode on impact (no block damage unless `vehicles.shellsBreakBlocks`); machine guns leave tracers.
  Crew in armoured seats are safe from bullets and blasts; vehicles run mobs over.
- **How they drive**: the engine pulls hard from a standstill and runs out of breath near top speed; pressing the other
  way brakes before it reverses; letting go coasts; hills slow you going up. Turning builds up and settles. Wheels only
  steer while rolling and understeer when fast; tracks pivot on the spot. The hull leans with the ground, squats when
  it pulls away and dips when it brakes, and one-block steps become short ramps instead of jolts.
- **Crew views**: in first person each seat looks out of the right place. The driver looks through a periscope slit
  over the glacis, the gunner through a ranging sight beside the gun (scroll to zoom 1x, 2.5x, 5x), the tank commander
  from the cupola behind his machine gun, truck crews from inside the cab or standing at the pintle gun, and APC
  passengers out of the roof hatches. Taking the wheel turns you to face down the hull. A marker shows where the barrel really points while the turret catches up with
  your view, with the tank gun's reload under it, and a small plan view shows which way the hull and the turret face.
  Gunners and commanders keep their aim on the world while the hull turns under them.
- **Sound and fury**: real recordings: a Leopard 2 diesel for the tank (idle and working, crossfaded by the throttle),
  heavy diesels and a truck engine for the others, clattering tracks, the turret motor, howitzer blasts for the tank gun
  with a rolling tail, machine guns shot by shot (a recorded MG for the light guns, a .50 BMG for the heavy ones), shell
  explosions, bullets ringing off armour and ricocheting, and the breech closing on the next round (credits:
  [SOUND_CREDITS.md](SOUND_CREDITS.md)). The tank gun throws a flash, a cone of smoke, side jets from the muzzle brake
  and a ring of dust off the ground; the barrel recoils, the hull rocks, everyone close feels it, and the gunner's sight
  whites out for a moment. Diesels smoke black when they pull away, and tracks and wheels throw up the ground behind
  them.
- **Keep it running**: right-click with Fuel Canisters or diesel, gasoline and biodiesel buckets from other mods
  (`vehicles.fuelUse` sets the burn rate, 0 turns fuel off), with Tank Shells, Autocannon Rounds or Heavy MG Belts
  to load (the crew also reload from their own inventory) and with Vehicle Repair Kits. A HUD shows armour, fuel,
  speed and ammo.
- **Zombie vehicles**: from night 21 (`vehicles.enemyVehiclesFromNight`) the dead bring technicals to horde nights, then
  utility trucks, APCs and finally a tank on the last wave. Their gunners show the same red alert sign as the armed undead, so
  every shot can be dodged. Killing the gunner of a light vehicle silences it; wrecks pay a bounty and drop parts.

## Tycoon machines

Every machine is a proper 3D model in TaCZ's pixel style, and their parts move while they work: the **Rifling Lathe**'s chuck spins the barrel blank, the **Arms Fabricator** (a CNC mill) slides its head and spins its cutter, the **Cartridge Loader**'s press ram stamps and its shell plate indexes round, the **Arms Foundry**'s fire and crucible glow, the **Combustion Generator**'s flywheel turns, and the **Vehicle Bay**'s hoist runs along its gantry. Screens and warning lamps light up when a machine is running.

All four run on **Forge Energy**: use the *Combustion Generator* (burns any furnace fuel, 60 FE/t), Mekanism generators and cables, or any FE mod.

| Machine | What it does |
|---|---|
| **Arms Foundry** | Gun steel from 1 iron + coal (Create needs 2), polymer, tactical alloy (no blaze cake or obsidian), smokeless powder, brass (3 per copper + zinc), optic lenses. |
| **Rifling Lathe** | Barrels straight from gun steel, barrel upgrades with fewer sheets, casings, bullet heads (more than the stonecutter), recoil springs. When several outputs fit, pick one in the side panel and it's remembered. |
| **Cartridge Loader** | Casings + bullet heads + powder give **1.3x / 1.6x / 2x** the Create line yield with gunpowder / smokeless powder / nitro propellant. Also rockets and 40 mm grenades. |
| **Arms Fabricator** | Builds any gun from its **blueprint** plus any receiver, barrel(s), trigger group and stock, with recoil springs and frame sheets (nine input slots): the parts set its quality and value. Also **every TaCZ attachment** (all 128: scopes, sights, suppressors, brakes, grips, lasers, stocks, mags, ammo mods, bayonets), cheaper parts, upgrade chips, Legendary Cores, legendary and Tycoon Arms guns, and gun enchantment books. |
| **Combustion Generator** | Burns fuel into FE and pushes it into adjacent machines. |

* **Upgrades:** *Overclock Chip* (+50% speed each) and *Efficiency Chip* (−15% power each), up to 4 per slot in 2 slots.
* **Automation:** insert from any side, pull from the output slot (hoppers, Create funnels, Mekanism transporters).
* **Blueprints** are never used up. Draw any of them at the **Drafting Table** (below), buy them from the Shopkeeper, find them in structures, or reverse-engineer a gun you own: Fabricator + the gun + 8 paper + blue dye (you keep the gun).
* **Picking an output:** attachments of the same family and tier share materials. Load them and click the one you want in the panel on the right; the machine remembers it.
* **JEI** shows every machine recipe when it's installed. With a machine open, a recipe's **+** button moves the ingredients from your inventory into the machine and selects that recipe (shift-click: as many sets as fit). Clicking a machine's progress arrow opens its recipes. JEI only needs to be installed on the client.

### More efficient than the regular way

The factory route (Fabricator plus machine-made parts) is cheaper than TaCZ's old Gun Smith Table recipe for **every one of the 70 guns**: about **67% cheaper on average** and at least 13%. Every ammo type and every attachment is cheaper too. A Cartridge Loader with nitro gets the per-round cost down to about a tenth of the table's. Exact numbers for each gun, caliber and attachment are in [GUIDE.md](GUIDE.md).

### Mekanism

Mekanism is optional, but it adds routes and shortcuts:

* **Metallurgic Infuser:** steel → 2 gun steel, iron dust → gun steel dust, gun steel + diamond → tactical alloy, gunpowder → smokeless powder.
* **Pressurized Reaction Chamber:** gunpowder + water + sulfuric acid → **Nitro Propellant**, the best ammo propellant.
* **Precision Sawmill:** gun steel → Standard Barrel (+ spring chance). **Combiner:** receivers and stocks. **Crusher / Enrichment Chamber:** gun steel dust, optic lenses.
* Elite receivers and trigger groups use Mekanism control circuits when Mekanism is installed.
* Mekanism energy powers the Tycoon machines, and the Shopkeeper stocks Mekanism machines, circuits, alloys and generators.
* No Mekanism? Nitro Propellant also comes from a Create heated mixer (3 gunpowder + blaze powder + water) or the Arms Foundry (2 gunpowder + blaze powder).

### Immersive Engineering

* **Metal Press**: the bullet-casing mold makes casings (brass ingot → 8 pistol, brass sheet → 5 rifle, brass block → 20 heavy, copper sheet → 6 shotgun hulls); the plate mold makes gun steel and tactical alloy sheets; the rod mold turns gun steel into Standard Barrels; the gear mold makes trigger groups; the wire mold makes recoil springs.
* **Arc Furnace**: 2 iron + coal → 3 gun steel (with slag); 2 gun steel + diamond → 3 tactical alloy. **Crusher**: gun steel dust. **Blast Furnace**: raw iron → gun steel.
* Duroplast sheets become Tactical Polymer, treated wood makes stocks, steel components can replace the precision mechanism in Military receivers, IE steel feeds the Arms Foundry, and coal coke gives 3 gun steel per 2 iron.
* IE power runs the Tycoon machines. The Shopkeeper has an *Immersive* tab (molds, coke bricks, engineering blocks, components, wire).

### Tinkers' Construct

* Pour molten gold over a part to make a **cast** (pistol, rifle, heavy and shotgun casing casts, and a barrel cast). Then cast casings from molten brass, Standard Barrels from molten steel and Scrap Barrels from molten iron.
* Melt gun steel, scrap parts, springs and casings back down in the smeltery or melter.
* The Shopkeeper has a *Tinkers* tab with smeltery parts and the casts.

## Gun Smith Table recipes are gone

In Tycoon mode every TaCZ **Gun Smith Table recipe is removed**: guns, ammo and attachments are only made with this mod's recipes (crafting, Create, Mekanism, Immersive Engineering, Tinkers' Construct and the Tycoon machines). Every gun, every caliber and every attachment your TaCZ version has can be made, and the server checks this when it starts (`TaCZ Tycoon coverage: ... everything is craftable` in the log).

Gun packs you add yourself are covered too: their table recipes are turned into Arms Fabricator recipes with the same materials. Anything that can't be converted (more than 6 materials) stays on the table, and then the table stays usable. Recipes for guns your TaCZ version doesn't have are switched off, and their blueprints are hidden from the shop and the creative tab.

Turn this off with `removeGunSmithTableRecipes = false` (and `lockGunSmithTables = false`) in `config/tacztycoon-common.toml` if you want both.

## Tycoon Arms

Eighteen **original** factory-line guns, each with its own 3D model and texture in TaCZ's style and tuned stats (they keep the base gun's sounds and animations). They work on every TaCZ version from 1.1.4. Build them in the Arms Fabricator with their blueprint, any parts and a signature item, or on Mechanical Crafters (a crafting table for Scrap ones). Blueprints are in the Shopkeeper's *Blueprints* tab.

| Gun | Tier | Built on | Signature | Perks |
|---|---|---|---|---|
| **Rustbucket** | Scrap | DB-2 Durin | 4x iron nugget | x1.25 damage, x1.15 spread |
| **Hornet** | Scrap | UZI | 2x honeycomb | x1.05 damage, x1.25 fire rate, 40-round mag |
| **Marshal** | Standard | M1911 | 4x gold nugget | x1.3 damage, 10-round mag, x2.2 headshots |
| **Bulldog** | Standard | UMP45 SMG | 2x leather | x1.35 damage, x0.9 fire rate, x0.85 recoil |
| **Homesteader** | Standard | Sks Tactical Rifle | 1x hay block | x1.25 damage, x1.2 velocity |
| **Vanguard** | Military-Grade | M16A4 Service Rifle | 1x shield | x1.2 damage, x0.7 recoil, x0.8 spread |
| **Viper** | Military-Grade | QBZ-95 "Longbow" | 2x spider eye | x1.15 damage, x1.1 fire rate |
| **Longbow** | Military-Grade | M700 Sniper Rifle | 1x bow | x1.3 damage, pierce 2, x1.4 velocity |
| **Thumper** | Military-Grade | M320 Grenade Launcher | 2x tnt | bigger blast |
| **Warden** | Military-Grade | RPK | 4x chain | x1.15 damage, 75-round mag, x0.85 recoil |
| **Reaper** | Elite | MK14 EBR | 2x phantom membrane | x1.35 damage, pierce 2, 40% armour pierce |
| **Goliath** | Elite | M107 Sniper Rifle | 1x anvil | x1.3 damage, pierce 4, 50% armour pierce |
| **Judge** | Standard | Desert Eagle | 4x quartz | x1.35 damage, 9-round mag, x1.8 headshots |
| **Wasp** | Standard | Vector .45 | 4x feather | x1.2 fire rate, 33-round mag, x0.8 recoil |
| **Breacher** | Military-Grade | AA-12 | 2x piston | x1.2 damage, 12-shell drum, x0.85 spread |
| **Sentinel** | Military-Grade | HK416D | 1x observer | x1.15 damage, x0.75 recoil, x0.85 spread |
| **Bastion** | Elite | M249 | 2x iron block | x1.15 damage, 150-round box, x0.85 recoil |
| **Harbinger** | Elite | M95 | 4x obsidian | x1.4 damage, pierce 3, 60% armour pierce, x1.3 velocity |

## Legendary guns

Eight **original** legendary weapons, each with its own 3D model and glowing details, lore and much stronger stats (sounds and animations come from the TaCZ gun they are built on). They work on every TaCZ version from 1.1.4.

| Legendary | Based on | Perks |
|---|---|---|
| **Sunforge** | Desert Eagle (.50 AE) | 2.4x damage, incendiary, armour-piercing, big headshots |
| **Nightfall** | Vector (.45) | 1.7x damage, rounds pierce 3 targets, half recoil |
| **Tempest** | HK-416 (5.56) | 1.8x damage, faster bullets, half recoil |
| **Dragonbreath** | AA-12 (12 ga) | Incendiary, 14 pellets per shell, 12-round drum |
| **Thunderclap** | M95 (.50 BMG) | Explosive rounds (no block damage), pierce 6 |
| **Ironwall** | M249 (5.56) | 1.6x damage, 200-round box, less recoil |
| **Starfall** | SCAR-H (.308) | 2x damage, 2.5x bullet speed, no bullet drop, pierce 5 |
| **Worldbreaker** | RPG-7 | 2.2x blast damage, 1.7x blast radius |

Two ways to build one:

* **Arms Fabricator:** the **Legendary Blueprint** (Shopkeeper at rank 4, or Fabricator: core + 8 paper + the signature item), the base gun, a **Legendary Core**, and the signature item.
* **Create Mechanical Crafters** (no blueprint): the base gun, a Legendary Core, a precision mechanism, 8 tactical alloy sheets and 4 signature items.

The **Legendary Core** comes from the Fabricator (4 tactical alloy, a diamond block, a netherite ingot or 4 Mekanism atomic alloy, and 2 precision mechanisms) or from Mechanical Crafters (the netherite version).

## Gun enchantments

Eleven enchantments for TaCZ guns. Put the book on a gun with an **anvil**; combine two books of the same level to level up. Books come from the enchanting table, librarian villagers, the Shopkeeper's *Enchants* tab, or the Arms Fabricator (a book plus theme items).

| Enchantment | Max | Effect |
|---|---|---|
| **Firepower** | 5 | +8% bullet damage per level. |
| **Executioner** | 3 | +15% damage per level against targets below 35% health. |
| **Long Shot** | 3 | Up to +15% damage per level the further the target (full bonus at 48+ blocks). |
| **Point Blank** | 3 | +12% damage per level within 8 blocks. |
| **Incendiary** | 2 | Sets targets on fire for 3 seconds per level. |
| **Frostbite** | 2 | Slows targets. |
| **Toxic** | 2 | Poisons targets. |
| **Lifesteal** | 3 | Heals you for 3% of the damage dealt per level. |
| **Scavenger** | 3 | Kills have a 25% chance per level to drop rounds of the gun's own ammo. |
| **Bounty Hunter** | 3 | Hostile kills pay cash ($2 per level, bosses x20). |
| **Thunderstrike** | 2 | Treasure. Each hit has a 6% chance per level to call down lightning. |

Incendiary, Frostbite and Toxic exclude each other, and so do Long Shot and Point Blank.

## Tinkers' gun parts

With **Tinkers' Construct** installed, forge gun parts from Tinkers metals and fit them to any TaCZ gun, the same way Tinkers' tools get traits from their materials. Every gun has three part slots (**barrel, receiver, trigger**). Each part gives its metal's trait; two or three parts of the same metal raise the trait to level II or III, or mix three metals for three traits.

* **Cast them:** pour 90 mB of molten gold over a Scrap Barrel, Scrap Receiver or Scrap Trigger Group to make a cast, then pour the metal in (barrel 180 mB, receiver 270 mB, trigger 90 mB).
* **Or fabricate them:** Arms Fabricator with a Standard Barrel + 2 ingots, Standard Receiver + 3 ingots, or Standard Trigger Group + 1 ingot.
* **Use them:** build them straight into a gun in the Arms Fabricator, or fit them to a finished gun at the **Gunsmith Bench** (the old part comes back to you). The gun's tooltip lists its parts and traits.

| Metal | Trait | Effect |
|---|---|---|
| Cobalt | **Lightweight** | +5% damage per level, and hits give you Speed. |
| Manyullyn | **Insatiable** | Hitting the same target again and again adds +4% damage per level per hit (up to 5 hits). |
| Hepatizon | **Withering** | Hits inflict Wither (stronger at higher levels). |
| Queen's Slime | **Overgrowth** | Kills heal you 2 HP per level and give Regeneration. |
| Slimesteel | **Bouncy** | Hits knock targets back hard. |
| Pig Iron | **Tasty** | Kills feed you (2 hunger per level). |
| Rose Gold | **Midas** | Hostile kills pay $1 per level. |
| Amethyst Bronze | **Crystalline** | +8% damage per level against armoured targets. |
| Netherite | **Infernal** | Targets burn for 2 seconds per level, and you get Fire Resistance. |

## Gun parts from other mods' metals

Copper, and the metals of Create, Mekanism, Immersive Engineering, Ender IO and Ad Astra, make gun parts too, with traits of their own. Build them in the **Arms Fabricator** (Standard Barrel + 2 ingots, Standard Receiver + 3, Standard Trigger Group + 1), or cast them in the Tinkers smeltery where Tinkers has the molten metal. A metal's recipes only show up when some installed mod makes that metal. Common metals are Standard grade, the rarer ones Military, Refined Obsidian Elite.

| Metal | Trait | Effect |
|---|---|---|
| Copper | **Conductive** | Each hit jumps to the nearest other enemy within 5 blocks for 15% of its damage per level. |
| Tin | **Shrapnel** | Hits spray shrapnel: 1 damage per level to other enemies within 2 blocks of the target. |
| Lead | **Heavy Rounds** | +4% damage per level, and hits slow the target. |
| Zinc | **Galvanized** | While you hold this gun, bullets and arrows hurt you 6% less per level. |
| Nickel | **Magnetic** | Drops and experience from your kills come straight to you. |
| Aluminum | **Featherweight** | While you hold this gun you jump higher (Jump Boost, stronger at higher levels). |
| Bronze | **Bulwark** | Kills give you Resistance for 2 seconds per level. |
| Constantan | **Thermocouple** | +8% damage per level against burning or freezing targets. |
| Silver | **Blessed** | +10% damage per level against the undead. |
| Osmium | **Suppressing** | Hits pin down the armed undead: they lose their aim and cannot aim again for 0.5 s per level. |
| Uranium | **Radioactive** | Hits build radiation on the target; the 5th hit within 3 seconds bursts for 4 damage per level. |
| Brass | **Clockwork** | Every 4th hit on the same target deals +25% damage per level. |
| Electrum | **Overcharge** | Every 8th hit calls down lightning for 4 extra damage (II: every 7th for 6, III: 6th for 8, IV: 5th for 10). |
| Refined Glowstone | **Radiant** | Hits make the target glow through walls for 5 s per level, and give you Night Vision. |
| Dark Steel | **Nightstalker** | +8% damage per level at night. |
| Energetic Alloy | **Adrenaline** | Kills give you Speed II and Haste II for 3 seconds per level. |
| Desh | **Low Gravity** | Hits lift the target off the ground (Levitation, 0.5 s per level). |
| Refined Obsidian | **Obsidian Will** | +5% damage per level, and while you hold this gun you take 4% less damage per level. |

## Chlorophyte

A living green metal from deep under the jungle, with gun parts of its own.

* **Finding it:** Chlorophyte Ore generates below y=24 under jungle biomes (diamond pickaxe needed). Below y=32 it slowly **grows** into touching mud and moss blocks, up to 6 ore blocks per cluster, so you can build a farm.
* **Processing:** smelt it (1 ingot), use the Arms Foundry (2 ingots per raw piece), or double the ore with Create crushing wheels, Mekanism's Enrichment Chamber or the IE Crusher. With Tinkers it melts into **Molten Chlorophyte**, a real fluid with its own bucket, and casts into ingots, blocks and gun parts.
* **Gun parts:** Chlorophyte Gun Barrel, Receiver and Trigger. The Arms Fabricator makes them from a Standard part plus Chlorophyte Ingots (barrel 2, receiver 3, trigger 1), so you don't need Tinkers for these. Build them into a gun in the Arms Fabricator or fit them at the Gunsmith Bench, like the other parts.
* **Jungle's Wrath:** hits burst into poison spores and jungle vines slow the target. Each level adds +10% damage inside jungle biomes, and **Photosynthesis** heals you 1 HP every 4 seconds per level while you hold the gun in open daylight.
* The Shopkeeper sells Raw Chlorophyte at rank 3, and the Arms Dealer buys raw, ingots, nuggets and blocks.

## Tactical armour

Two armour sets with **ballistic inserts**: each piece cuts damage from TaCZ bullets (and explosions) on top of its normal armour, up to 60% in total.

| Set | How to make it | Armour | Bullet resistance (full set) | Blast resistance (full set) | Extra |
|---|---|---|---|---|---|
| **Tactical** | Crafting table: Tactical Polymer + Gun Steel Sheets | Between iron and diamond, toughness 1 | 24% | 12% | Light and cheap |
| **Heavy Tactical** | Arms Fabricator: Tactical piece + Tactical Alloy Sheets + polymer (or Mechanical Crafters) | Better than diamond, toughness 2.5, knockback resistance | 40% | 24% | Helmet gives night vision |

Both sets are also sold by the Shopkeeper (Gear tab) and can be sold to the Arms Dealer.

## Hand grenades

Right-click to throw, sneak to lob it short. Grenades bounce off walls and go off when the fuse runs out, and dispensers can throw them.

| Grenade | What it does |
|---|---|
| **Frag Grenade** | Explodes after 2.5 s. Hurts everything nearby but doesn't break blocks (turn `grenadesBreakBlocks` on if you want it to). |
| **Incendiary Grenade** | Bursts into flames, sets everything nearby on fire and leaves fire on the ground. |
| **Smoke Grenade** | 12 seconds of thick smoke. Anything inside is blinded and mobs lose track of you. |
| **Flashbang** | Blinds and stuns everything that can see the flash; mobs forget their target. |

Craft 2 at a crafting table (iron nugget on top, gun steel sheets around gunpowder, blaze powder, coal or glowstone dust), or 4 at a time in the **Cartridge Loader**. The Shopkeeper sells them too.

## Ranks

Ranks are based on **lifetime earnings** from selling. Each rank adds +5% to all sell prices and unlocks more shop stock.

| Rank | Lifetime earnings |
|---|---|
| Street Hustler | $0 |
| Back-Alley Gunsmith | $5,000 |
| Arms Manufacturer | $40,000 |
| Defense Contractor | $200,000 |
| Arms Tycoon | $1,000,000 |

## NPCs

* Right-click to trade.
* **Sneak + right-click with an empty hand** to pack the NPC back into its contract (owner or creative players only).
* NPCs never despawn, can't be pushed, and can't be hurt by survival players. They stand still and watch customers.
* Rename them with a name tag, or rename the contract in an anvil before placing it.
* Spawn eggs are in the creative tab for admins.

## Commands

| Command | What it does |
|---|---|
| `/tycoon` | Your balance, lifetime earnings and rank |
| `/tycoon pay <player> <amount>` | Send money |
| `/tycoon top` | Lifetime-earnings leaderboard |
| `/tycoon orders` / `orders list` / `orders handin <n>` | Delivery orders: the board, a chat list, hand in from your inventory |
| `/tycoon market` / `market sell <price>` | The player market / list the item in your hand |
| `/tycoon company [create\|invite\|join\|leave\|kick\|deposit\|withdraw\|share\|disband\|list]` | Companies and their shared account |
| `/tycoon prestige [confirm]` | Trade the top rank and $1M+ for a permanent sales bonus |
| `/tycoon admin claim <player> <from> <to>` | (op) Give a player every Tycoon block in an area, for their Tycoon Tablet |
| `/tycoon admin give\|take\|set\|setlifetime <player> <amount>` | Admin money tools (op) |
| `/tycoon admin reset <player>` | Reset an account (op) |
| `/tycoon wave start [player] [waves]` | Call a horde of armed undead on a player (op) |
| `/tycoon wave stop` / `status` | End every horde / list them (op) |
| `/tycoon admin audit` | (op) Log how the installed mods fit together: shared materials, recipe conflicts, sellable items per mod |
| `/tycoon admin finale start <player> <pos>\|heli <pos>\|dawn\|board\|status` | (op) Operation Last Stand, for testing |

## Config

`config/tacztycoon-common.toml` (server side):
`startingBalance`, `sellMultiplier`, `rankBonusPerRank`, `shippingCrateRate`, `rankThresholdMultiplier`,
`removeGunSmithTableRecipes`, `convertOtherTableRecipes`, `lockGunSmithTables`, `creativeBypassLock`, `lockedBlocks`,
`bountyPerKill`, `grenadesBreakBlocks`, `incendiaryPlacesFire`, `onlyOwnerCanPackUp`,
`enemies.naturalSpawns`, `enemies.gunDamage`, `enemies.gunDropChance`, `enemies.bountyMultiplier`, `enemies.hordeNightInterval`,
`enemies.hordeWaves`, `enemies.waveSizeMultiplier`, `enemies.waveRewardCash`, `enemies.overlordFromDay`, `giveManualOnJoin`,
`economy.prestigeBonus`, `economy.prestigeCost`, `economy.blackMarketOffers`, `orders.ordersPerPlayer`, `orders.rewardMultiplier`,
`orders.rerollCost`, `business.companyCost`, `business.membersCanWithdraw`, `business.marketFee`, `business.marketMaxListings`,
`turrets.range`, `turrets.energyPerShot`, `turrets.damage`, `turrets.bountyRate`, `hardcore.forceHardcore`,
`enemies.armedUndeadFromDay`, `enemies.armedUndeadRampDays`, `enemies.enemyDayScale`, `enemies.hordeStartWaves`,
`enemies.noSleepOnHordeNights`, `enemies.hordeFirstNight`, `enemies.aimTimeScale`, `enemies.hordeWaveEvery`, `enemies.hordeStartSize`,
`enemies.resetOtherModScaling`, `hardcore.noReadyMadeTools`.

The difficulty curve is adjustable: `armedUndeadFromDay` keeps the first nights free of armed undead,
`armedUndeadRampDays` brings them in gradually, `enemyDayScale` pushes the tougher kinds later, and `hordeStartWaves`
makes horde nights grow (first one small, one more wave every `hordeWaveEvery` horde nights, up to `hordeWaves`; a horde
night needs 4 waves for its Warlord), and `hordeStartSize` sets how big the first horde's waves are (they grow 10% a horde night). `hordeFirstNight` delays the first horde (for example 14: hordes on nights 14, 21, 28 ...). Nobody can sleep through a horde night (`noSleepOnHordeNights`, on by default).

`hardcore.forceHardcore` (off by default) is for hardcore modpacks: the Create New World screen stays on Hardcore, and
any world that is not Hardcore plays by its rules anyway (difficulty locked to Hard, a player who dies becomes a
spectator). `hardcore.leaveHardcore` (off by default) is for packs that were hardcore once: a world made in Hardcore
becomes an ordinary Survival world when it next starts, and a player a Hardcore death left a spectator comes back in
Survival at the world spawn (once). `hardcore.newWorldsOnHard` (off by default) starts the Create New World screen on
Survival with the difficulty on Hard. The Ammunition Hill - Last Stand modpack turns those two on.
`hardcore.noReadyMadeTools` (off by default) stops villagers and wandering traders selling pickaxes, axes, shovels,
hoes and swords and stops mobs dropping them, for packs where every tool is built (Tinkers' Construct tools are never
affected).

`config/tacztycoon-client.toml`: `showBalanceHud`, `hudCorner`, `showPriceTooltips`. `fixKeyConflicts` (on start, key
bindings that are on all the time, such as Essential's emote wheel, are moved off any key they share with a vanilla,
TaCZ, Tycoon or Dusk Legion key, to the first free key, once; you are told in chat) and `movableKeys` (which ones).

## Customising prices and the shop (datapacks)

Prices and shop stock are plain JSON, so a datapack can change them without touching the jar.

* `data/<any namespace>/tycoon_prices/*.json`
  ```json
  { "entries": [
      { "item": "tacz:modern_kinetic_gun", "nbt": "{GunId:\"tacz:ak12\"}", "price": 900 },
      { "item": "minecraft:diamond", "price": 150 }
  ] }
  ```
  The NBT is a partial match. A later file overrides an earlier one for the same item and NBT. `"price": 0` removes an entry. `"replace": true` wipes everything loaded before that file. An entry can name an item tag instead of an item (`{ "tag": "forge:ingots/steel", "price": 6 }`): every item in it gets that price unless the item has its own entry.
* `data/<any namespace>/tycoon_shop/*.json`
  ```json
  { "category": "gear", "offers": [
      { "item": "tacz:attachment", "nbt": "{AttachmentId:\"tacz:scope_vudu\"}", "price": 2500, "rank": 3 }
  ] }
  ```
  `rank` is 0–4. Offers for mods that aren't installed are skipped automatically. Categories get a tab each.

* `data/<any namespace>/tycoon_orders/*.json`: what traders order.
  ```json
  { "orders": [ { "item": "tacz:ammo", "nbt": "{AmmoId:\"tacz:9mm\"}", "min": 64, "max": 192, "rank": 0, "weight": 12 } ] }
  ```
  Shop offers in the category `black_market` form the Black Market's pool.

Run `/reload` to apply changes. Guns from other gun packs sell for a $50 fallback unless you give them a price.

## Download

Grab `tacztycoon-7.19.0.jar` (and, if you want it, `dusklegion-1.4.0.jar`) from this repo's **Releases** page (*TaCZ Tycoon Edition and Dusk Legion (latest build)*), or from the `builds` branch.
Every push to `main` rebuilds it. GitHub Actions compiles the jar, then boots real Forge 1.20.1 servers with TaCZ (the newest release and the oldest supported one), Create, Mekanism, Immersive Engineering and Tinkers' Construct. It checks that everything loads without errors, that every gun, round and attachment can be crafted, and that the machines actually build guns, legendaries, attachments, enchanted books, heavy armour and Tinkers' gun parts, and that a thrown frag grenade goes off. Only then is the jar published.

## Ammunition Hill - Last Stand modpack

Want everything set up for you? **Ammunition Hill - Last Stand** is a hard military survival modpack of about
250 mods built around TaCZ Tycoon (Survival on Hard, Tinkers-only tools, a quest book): Create, Mekanism, Applied Energistics, Immersive Engineering, SecurityCraft, Immersive Aircraft, Create Big
Cannons, Mystical Agriculture, Industrial Foregoing, quarries and excavators, Serene Seasons, new terrain and structures, and the usual quality-of-life and performance mods.
Download `Ammunition-Hill-Last-Stand-<version>.mrpack` (Modrinth App, Prism Launcher, ATLauncher) and the ready-to-run server pack
from the **Releases** page or the `modpack-builds` branch. Details are in [`modpack/README.md`](modpack/README.md).

## Building from source

The jar has to be compiled with Gradle, which downloads Minecraft and Forge.

**Easiest (no setup):** push to GitHub. The included workflow (`.github/workflows/build.yml`) builds, tests and releases the jar automatically.

**On your PC:** install Java 17 (Temurin), then in this folder run:
```
gradlew build        (Windows: gradlew.bat build)
```
The jar appears in `build/libs/`.

All recipes, prices, shop stock, item textures and `GUIDE.md` are generated by `python3 tools/datagen.py`. Edit that script, run it, then rebuild.

## Notes

* Recipes cover all **70** guns, **25** calibers and **128** attachments in TaCZ's default pack (1.2.0), plus the 8 legendary and 12 Tycoon Arms guns. On older TaCZ versions, recipes for content that version doesn't have are switched off automatically. Guns from other gun packs sell at a $50 fallback unless a datapack gives them a price.
* After a server starts, the log has two lines: *"TaCZ Tycoon recipes: removed … Gun Smith Table recipes …"* and *"TaCZ Tycoon coverage: guns …, ammo …, attachments … craftable"*. If anything can't be made, the second line lists it.
* Money is stored per player in the world save (`data/tacztycoon_bank.dat`) and works for offline players.

## License & credits

TaCZ Tycoon is licensed under **GPL-3.0-or-later** (see `LICENSE`).
The legendary, Tycoon Arms and Elemental Arms guns have their own models and textures made by `tools/gunforge` (TaCZ's own gun art is CC BY-NC-ND, so none of it is copied). They are modelled the way TaCZ's own guns are: plain cubes with chamfered edges, octagonal barrels, sloped parts made of turned cubes, lots of small separate parts (pins, levers, rails, sights) and flat, low-resolution colours (`smith.py` is the kit, `parts.py` the shared parts, `builds.py` one builder per base gun and a design per custom gun). Each is laid out on the skeleton of its TaCZ base gun, around what that gun's animations hold and move: the grip and handguard where the hands are, the magazine in the magazine bones (so a reload pulls it), the bolt, slide or charging handle in theirs, iron sights in `sight` (they fold under a scope), and the scope rail exactly under `scope_pos` (`blueprint.py` measures only boxes and hand positions from the base models). They reuse TaCZ's animations by reference, so the hands grab the real magazine and charging handle. Each fires with its own report cut from real recordings in The Free Firearm Sound Library (CC0; `tools/gun_sounds.py`, credits in SOUND_CREDITS.md); reloads keep the base gun's sounds, timed to its animations. Their stats derive from TaCZ's GPL-3.0 default gun pack (source files are in `tools/data/tacz_base/`).
