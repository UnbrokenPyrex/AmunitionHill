# TaCZ Tycoon: Production & Price Guide

_Generated from `tools/datagen.py`. Sell prices are the base price; each rank adds +5% (configurable)._

## Ranks

| Rank | Lifetime earnings | Unlocks in the shop |
|---|---|---|
| 0. Street Hustler | $0 | Basic materials, Create starter machines, NPC contracts |
| 1. Back-Alley Gunsmith | $5,000 | Brass, Mekanism machines, Create mixers/saws/deployers/crafters, Shipping Crate, basic attachments |
| 2. Arms Manufacturer | $40,000 | Precision mechanisms, diamonds, Mekanism PRC & circuits, scopes & suppressors |
| 3. Defense Contractor | $200,000 | Elite circuits, Mekanism upgrades, long-range optics, special ammo mods |
| 4. Arms Tycoon | $1,000,000 | Endgame luxuries: 8x scope, HE rounds, totems, netherite, elytra |

## Production tiers

| Tier | Machines you need | Key material |
|---|---|---|
| Scrap | Crafting Table + Mechanical Press (iron sheets) | Iron |
| Standard | Heated Mixer, Press, Saw, Deployers (sequenced assembly), Mechanical Crafters | Gun Steel |
| Military-Grade | Everything above + Precision Mechanisms, Electron Tubes | Tactical Polymer |
| Elite | Superheated Mixer **or** Mekanism Metallurgic Infuser | Tactical Alloy |

## Materials, and the faster Mekanism routes

| Material | Create route | Mekanism route (more efficient) |
|---|---|---|
| Gun Steel Ingot | Heated Mixing: 2 Iron + Coal -> 1 | Metallurgic Infuser: Steel Ingot + 10 Carbon -> 2 |
| Tactical Polymer | Heated Mixing: 4 Dried Kelp + Slime Ball + Coal -> 2 | Press 1 HDPE Sheet -> 3 |
| Tactical Alloy Ingot | Superheated Mixing: Gun Steel + Diamond + 2 Obsidian -> 2 | Metallurgic Infuser: Gun Steel + 10 Diamond infuse -> 1 (use Enriched Diamond) |
| Smokeless Powder | Mixing: 2 Gunpowder + Coal -> 3 | Metallurgic Infuser: Gunpowder + 10 Carbon -> 2 |
| Casings | Stonecutter / filtered Mechanical Saw: copper ingot (low yield) or brass ingot (high yield) | - |
| Bullet Heads | Stonecutter / filtered Mechanical Saw: copper ingot, or lead ingot for double yield | Mekanism lead |

## Gun parts

| Part | Machine | Inputs | Material cost | Sells for |
|---|---|---|---|---|
| Scrap Barrel | Crafting Table | 3 Iron Sheets | $19.50 | $22.42 |
| Scrap Receiver | Crafting Table | 3 Iron Sheets, Iron Ingot | $25.50 | $29.32 |
| Scrap Trigger Group | Crafting Table | Iron Sheet, 2 Iron Nuggets | $7.90 | $9.08 |
| Scrap Stock | Crafting Table | 3 Planks, Stick | $2.65 | $3.05 |
| Standard Barrel | Sequenced Assembly (Saw > Deployer > Press, x2) | Gun Steel Ingot, 2 Iron Sheets | $27.00 | $31.05 |
| Standard Receiver | Mechanical Crafting | 4 Gun Steel Sheets, Andesite Alloy, Cogwheel | $63.00 | $72.45 |
| Standard Trigger Group | Sequenced Assembly (Deployer x2 > Press) | Gun Steel Sheet, Shaft, Iron Nugget | $15.70 | $18.05 |
| Standard Stock | Mechanical Crafting | 5 Planks, Gun Steel Sheet | $17.75 | $20.41 |
| Military-Grade Barrel | Sequenced Assembly (Deployer > Saw > Press, x2) | Standard Barrel, 2 Gun Steel Sheets | $55.00 | $63.25 |
| Military-Grade Receiver | Mechanical Crafting | Standard Receiver, 5 Gun Steel Sheets, 4 Polymer, Precision Mechanism, Electron Tube | $225 | $259 |
| Military-Grade Trigger Group | Sequenced Assembly (Deployer x2 > Press) | Standard Trigger Group, Precision Mechanism, Gun Steel Sheet | $89.70 | $103 |
| Military-Grade Stock | Mechanical Crafting | 5 Polymer, Gun Steel Sheet | $39.00 | $44.85 |
| Elite Barrel | Sequenced Assembly (Deployer > Saw > Press, x3) | Military Barrel, 3 Tactical Alloy Sheets | $280 | $322 |
| Elite Receiver | Mechanical Crafting | Military Receiver, 5 Tactical Alloy Sheets, 2 Precision Mechanisms, 2 Electron Tubes, Advanced Control Circuit* | $784 | $902 |
| Elite Trigger Group | Sequenced Assembly (Deployer x2 > Press) | Military Trigger Group, Basic Control Circuit*, Tactical Alloy Sheet | $180 | $207 |
| Elite Stock | Mechanical Crafting | 5 Polymer, Tactical Alloy Sheet | $100 | $115 |

\* With Mekanism installed. Without Mekanism, a Precision Mechanism / Electron Tube is used instead.


## Guns

Assemble guns from parts of the same tier. Scrap guns fit in a crafting table; everything else needs Create Mechanical Crafters. Use JEI to see each pattern.

| Gun | Tier | Type | Ammo | Built on | Parts cost | Sells for |
|---|---|---|---|---|---|---|
| Glock 17 (`tacz:glock_17`) | Scrap | Pistol | 9mm | Crafting Table | $52.90 | $135 |
| CZ 75 (`tacz:cz75`) | Scrap | Pistol | 9mm | Crafting Table | $55.90 | $145 |
| M1911 (`tacz:m1911`) | Scrap | Pistol | 45acp | Crafting Table | $58.90 | $150 |
| UZI (`tacz:uzi`) | Scrap | SMG | 9mm | Crafting Table | $84.90 | $205 |
| DB-2 Durin (`tacz:db_short`) | Scrap | Shotgun | 12g | Crafting Table | $75.05 | $185 |
| P320 (`tacz:p320`) | Standard | Pistol | 45acp | Mechanical Crafters | $106 | $285 |
| Deagle 50 (`tacz:deagle`) | Standard | Pistol | 50ae | Mechanical Crafters | $145 | $365 |
| HK-MP5A5 (`tacz:hk_mp5a5`) | Standard | SMG | 9mm | Mechanical Crafters | $183 | $440 |
| UMP45 (`tacz:ump45`) | Standard | SMG | 45acp | Mechanical Crafters | $197 | $470 |
| M870 (`tacz:m870`) | Standard | Shotgun | 12g | Mechanical Crafters | $150 | $375 |
| DB-4 Ursus (`tacz:db_long`) | Standard | Shotgun | 12g | Mechanical Crafters | $204 | $485 |
| SKS Tactical (`tacz:sks_tactical`) | Standard | DMR | 762x39 | Mechanical Crafters | $153 | $380 |
| AKM (`tacz:ak47`) | Standard | Rifle | 762x39 | Mechanical Crafters | $140 | $355 |
| Type 81-1 (`tacz:type_81`) | Standard | Rifle | 762x39 | Mechanical Crafters | $154 | $385 |
| M16A1 (`tacz:m16a1`) | Standard | Rifle | 556x45 | Mechanical Crafters | $151 | $380 |
| Vector (`tacz:vector45`) | Military-Grade | SMG | 45acp | Mechanical Crafters | $600 | $1,340 |
| P90 (`tacz:p90`) | Military-Grade | SMG | 57x28 | Mechanical Crafters | $605 | $1,350 |
| Golden Deagle .357 (`tacz:deagle_golden`) | Military-Grade | Pistol | 357mag | Mechanical Crafters | $449 | $1,055 |
| M4A1 (`tacz:m4a1`) | Military-Grade | Rifle | 556x45 | Mechanical Crafters | $428 | $1,015 |
| HK-416 (`tacz:hk416d`) | Military-Grade | Rifle | 556x45 | Mechanical Crafters | $442 | $1,040 |
| M16A4 (`tacz:m16a4`) | Military-Grade | Rifle | 556x45 | Mechanical Crafters | $478 | $1,110 |
| SCAR-L (`tacz:scar_l`) | Military-Grade | Rifle | 556x45 | Mechanical Crafters | $428 | $1,015 |
| AUG (`tacz:aug`) | Military-Grade | Rifle | 556x45 | Mechanical Crafters | $453 | $1,060 |
| QBZ-95 (`tacz:qbz_95`) | Military-Grade | Rifle | 58x42 | Mechanical Crafters | $428 | $1,015 |
| RPK (`tacz:rpk`) | Military-Grade | LMG | 762x39 | Mechanical Crafters | $492 | $1,135 |
| MK14 EBR (`tacz:mk14`) | Military-Grade | DMR | 308 | Mechanical Crafters | $508 | $1,165 |
| HK G3 (`tacz:hk_g3`) | Military-Grade | Rifle | 308 | Mechanical Crafters | $492 | $1,135 |
| M700 (`tacz:m700`) | Military-Grade | Sniper | 30_06 | Mechanical Crafters | $494 | $1,140 |
| SCAR-H (`tacz:scar_h`) | Elite | Rifle | 308 | Mechanical Crafters | $1,499 | $3,200 |
| AA-12 (`tacz:aa12`) | Elite | Shotgun | 12g | Mechanical Crafters | $1,774 | $3,695 |
| M249 (`tacz:m249`) | Elite | LMG | 556x45 | Mechanical Crafters | $1,924 | $3,965 |
| AI AWM (`tacz:ai_awp`) | Elite | Sniper | 338 | Mechanical Crafters | $1,729 | $3,610 |
| M95 .50 (`tacz:m95`) | Elite | Sniper | 50bmg | Mechanical Crafters | $2,009 | $4,115 |
| M107 .50 (`tacz:m107`) | Elite | Sniper | 50bmg | Mechanical Crafters | $2,084 | $4,250 |
| RPG-7 (`tacz:rpg7`) | Elite | Launcher | rpg_rocket | Mechanical Crafters | $1,879 | $3,880 |
| M320 (`tacz:m320`) | Elite | Launcher | 40mm | Mechanical Crafters | $1,419 | $3,055 |

## Ammunition

Two ways to load ammo: by hand (shapeless crafting: casings + bullet heads + gunpowder/smokeless powder) or on a Create line (sequenced assembly: deploy bullet heads -> deploy powder -> press). The Create line gives 2-3x more rounds from the same inputs.

| Ammo | Tier | Casings | Bullet | Rounds by hand | Rounds on Create line | Cost/round (hand) | Cost/round (Create + smokeless) | Sells for (each) |
|---|---|---|---|---|---|---|---|---|
| 9mm (`tacz:9mm`) | Scrap | pistol_casings | bullet_9mm | 6 | 16 | $1.08 | $0.36 | $1.35 |
| .45 ACP (`tacz:45acp`) | Scrap | pistol_casings | bullet_45acp | 5 | 14 | $1.30 | $0.42 | $1.62 |
| 12 Gauge (`tacz:12g`) | Scrap | shotgun_hulls | buckshot | 4 | 10 | $2.12 | $0.78 | $2.66 |
| .50 AE (`tacz:50ae`) | Standard | pistol_casings | bullet_50ae | 3 | 8 | $2.33 | $0.79 | $2.92 |
| 7.62x39mm (`tacz:762x39`) | Standard | rifle_casings | bullet_762x39 | 4 | 12 | $2.12 | $0.65 | $2.66 |
| 5.56x45mm (`tacz:556x45`) | Standard | rifle_casings | bullet_556x45 | 4 | 12 | $2.12 | $0.65 | $2.66 |
| 5.7x28mm (`tacz:57x28`) | Military-Grade | pistol_casings | bullet_57x28 | 6 | 16 | $1.08 | $0.36 | $1.35 |
| .357 Magnum (`tacz:357mag`) | Military-Grade | pistol_casings | bullet_357mag | 3 | 8 | $2.33 | $0.79 | $2.92 |
| 5.8x42mm (`tacz:58x42`) | Military-Grade | rifle_casings | bullet_58x42 | 4 | 12 | $2.12 | $0.65 | $2.66 |
| .308 Winchester (`tacz:308`) | Military-Grade | rifle_casings | bullet_308 | 3 | 9 | $3.33 | $1.04 | $4.17 |
| .30-06 Springfield (`tacz:30_06`) | Military-Grade | rifle_casings | bullet_30_06 | 3 | 8 | $3.33 | $1.17 | $4.17 |
| .338 Lapua (`tacz:338`) | Elite | heavy_casings | bullet_338 | 2 | 5 | $8.25 | $3.17 | $10.31 |
| .50 BMG (`tacz:50bmg`) | Elite | heavy_casings | bullet_50bmg | 1 | 4 | $16.50 | $3.96 | $20.62 |
| RPG-7 Rocket (`tacz:rpg_rocket`) | Elite | Mechanical Crafting | - | 2 | 2 | $164 | $164 | $205 |
| 40mm Grenade (`tacz:40mm`) | Elite | Mechanical Crafting | - | 4 | 4 | $14.08 | $14.08 | $17.60 |
