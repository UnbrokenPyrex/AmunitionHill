# TaCZ Tycoon Edition

A tycoon add-on for **Timeless and Classics Zero (TaCZ)** on **Minecraft 1.20.1 Forge**.
Build gun parts and ammunition on **Create** production lines (with faster **Mekanism** routes),
sell them to an **Arms Dealer** NPC, climb five business ranks, and spend your money at a
**Shopkeeper** NPC on machines, materials, attachments and supplies.

## Requirements

| Mod | Version | Needed? |
|---|---|---|
| Minecraft Forge | 1.20.1, 47.x | Required |
| Timeless and Classics Zero | 1.1.4 or newer (1.2.0+ for every gun and the legendaries) | Required |
| Create | 0.5.1 or 6.x for 1.20.1 | Required |
| Mekanism (+ Generators) | 10.4.x | Optional. Unlocks the efficient routes and is used for elite parts |
| JEI | any | Recommended, so you can look up every recipe in game |

## Install

1. Build or download `tacztycoon-1.0.0.jar` (see *Building* below).
2. Put it in your `mods` folder next to TaCZ and Create (and Mekanism if you want it).
3. Start the game. Every player starts with **$250**.

## How the game loop works

1. **Hire an Arms Dealer.** Craft an *Arms Dealer Contract* (2 paper, a gold ingot and black dye), then right-click a block to place him.
2. **Make Scrap guns.** Press iron into sheets with a Create Mechanical Press. Craft Scrap parts at a crafting table, then a Glock, CZ 75, M1911, UZI, TEC-9, DB-2 shotgun and more.
3. **Sell.** Right-click the dealer, drop guns, ammo, parts or attachments into his grid, and press **Sell All**. Tooltips show *"Sells for $X"*.
4. **Hire a Shopkeeper** (same recipe with green dye). Buy machines, blueprints, materials, Mekanism gear, attachments and supplies. More stock unlocks as you rank up.
5. **Climb the tiers.** Each tier needs more machines and better materials, and pays far more:

| Tier | Machines | Key material | Example guns | Sells for |
|---|---|---|---|---|
| Scrap | Crafting table + press | Iron sheets | Glock 17, UZI, TEC-9, M1897 | ~$130–$230 |
| Standard | Create lines or Tycoon machines | Gun Steel | AKM, M16A1, MP5, SVD, Kar98k | ~$280–$560 |
| Military-Grade | + precision mechanisms | Tactical Polymer | M4A1, HK-416, AK-12, P90, RPG-7 | ~$950–$1,500 |
| Elite | Superheated mixer, Mekanism or the Foundry | Tactical Alloy | SCAR-H, M249, AWM, M107, Minigun | ~$3,000–$4,500 |
| **Legendary** | Arms Fabricator + Legendary Core | Everything | Sunforge, Tempest, Thunderclap... | ~$18,000–$22,000 |

6. **Build a factory.** The four **Tycoon machines** are the cheapest way to make everything (see below). Feed finished goods into a **Shipping Crate** with hoppers, funnels or belts and get paid automatically, even while you're offline.

## Tycoon machines

All four run on **Forge Energy**: use the *Combustion Generator* (burns any furnace fuel, 60 FE/t), Mekanism generators and cables, or any FE mod.

| Machine | What it does |
|---|---|
| **Arms Foundry** | Gun steel from 1 iron + coal (Create needs 2), polymer, tactical alloy (no blaze cake or obsidian), smokeless powder, brass (3 per copper + zinc), optic lenses. |
| **Rifling Lathe** | Barrels straight from gun steel, barrel upgrades with fewer sheets, casings, bullet heads (more than the stonecutter), recoil springs. When several outputs fit, pick one in the side panel and it's remembered. |
| **Cartridge Loader** | Casings + bullet heads + powder give **1.3x / 1.6x / 2x** the Create line yield with gunpowder / smokeless powder / nitro propellant. Also rockets and 40 mm grenades. |
| **Arms Fabricator** | Builds any gun from a **blueprint** plus its parts, with no extra materials and fewer barrels. Also attachments (25 scopes, sights, suppressors, grips, mags, ammo mods), cheaper parts, upgrade chips, Legendary Cores and legendary guns. |
| **Combustion Generator** | Burns fuel into FE and pushes it into adjacent machines. |

* **Upgrades:** *Overclock Chip* (+50% speed each) and *Efficiency Chip* (−15% power each), up to 4 per slot in 2 slots.
* **Automation:** insert from any side, pull from the output slot (hoppers, Create funnels, Mekanism transporters).
* **Blueprints** are never used up. Buy them from the Shopkeeper, or reverse-engineer a gun you own: Fabricator + the gun + 8 paper + blue dye (you keep the gun).
* **JEI** shows every machine recipe when it's installed.

### More efficient than the regular way

The factory route (Fabricator plus machine-made parts) is cheaper than TaCZ's Gun Smith Table for **every one of the 70 guns**: about **67% cheaper on average** and at least 13%. Every ammo type is cheaper too, even loaded by hand. A Cartridge Loader with nitro gets the per-round cost down to about a tenth of the table's. Exact numbers for each gun and caliber are in [GUIDE.md](GUIDE.md).

### Mekanism

Mekanism is optional, but it adds routes and shortcuts:

* **Metallurgic Infuser:** steel → 2 gun steel, iron dust → gun steel dust, gun steel + diamond → tactical alloy, gunpowder → smokeless powder.
* **Pressurized Reaction Chamber:** gunpowder + water + sulfuric acid → **Nitro Propellant**, the best ammo propellant.
* **Precision Sawmill:** gun steel → Standard Barrel (+ spring chance). **Combiner:** receivers and stocks. **Crusher / Enrichment Chamber:** gun steel dust, optic lenses.
* Elite receivers and trigger groups use Mekanism control circuits when Mekanism is installed.
* Mekanism energy powers the Tycoon machines, and the Shopkeeper stocks Mekanism machines, circuits, alloys and generators.

## Legendary guns

Eight **original** legendary weapons, each built on a TaCZ gun with its own recoloured skin, lore and much stronger stats. They need TaCZ 1.2.0+.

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

To build one: a **Legendary Core** (Fabricator: 4 tactical alloy, a diamond block, a netherite ingot or 4 Mekanism atomic alloy, and 2 precision mechanisms), the **Legendary Blueprint** (Shopkeeper at rank 4, or Fabricator: core + 8 paper + the signature item), the base gun, and its signature item.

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

## Gun Smith Table lock

By default the TaCZ Gun Smith Table (and workbenches A/B/C) are **locked** in survival, so guns and ammo have to come from your factory. Attachments are sold by the Shopkeeper instead. Turn this off in `config/tacztycoon-common.toml` (`lockGunSmithTables = false`) if you want both.

## Commands

| Command | What it does |
|---|---|
| `/tycoon` | Your balance, lifetime earnings and rank |
| `/tycoon pay <player> <amount>` | Send money |
| `/tycoon top` | Lifetime-earnings leaderboard |
| `/tycoon admin give\|take\|set\|setlifetime <player> <amount>` | Admin money tools (op) |
| `/tycoon admin reset <player>` | Reset an account (op) |

## Config

`config/tacztycoon-common.toml` (server side):
`startingBalance`, `sellMultiplier`, `rankBonusPerRank`, `shippingCrateRate`, `rankThresholdMultiplier`,
`lockGunSmithTables`, `creativeBypassLock`, `lockedBlocks`, `onlyOwnerCanPackUp`.

`config/tacztycoon-client.toml`: `showBalanceHud`, `hudCorner`, `showPriceTooltips`.

## Customising prices and the shop (datapacks)

Prices and shop stock are plain JSON, so a datapack can change them without touching the jar.

* `data/<any namespace>/tycoon_prices/*.json`
  ```json
  { "entries": [
      { "item": "tacz:modern_kinetic_gun", "nbt": "{GunId:\"tacz:ak12\"}", "price": 900 },
      { "item": "minecraft:diamond", "price": 150 }
  ] }
  ```
  The NBT is a partial match. A later file overrides an earlier one for the same item and NBT. `"price": 0` removes an entry. `"replace": true` wipes everything loaded before that file.
* `data/<any namespace>/tycoon_shop/*.json`
  ```json
  { "category": "gear", "offers": [
      { "item": "tacz:attachment", "nbt": "{AttachmentId:\"tacz:scope_vudu\"}", "price": 2500, "rank": 3 }
  ] }
  ```
  `rank` is 0–4. Offers for mods that aren't installed are skipped automatically. Categories get a tab each.

Run `/reload` to apply changes. Guns from other gun packs sell for a $50 fallback unless you give them a price.

## Download

Grab `tacztycoon-2.0.0.jar` from this repo's **Releases** page (*TaCZ Tycoon Edition (latest build)*), or from the `builds` branch.
Every push to `main` rebuilds it. GitHub Actions compiles the jar, boots a real Forge 1.20.1 server with TaCZ, Create and Mekanism to check that it loads without errors, and only then publishes it.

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

* Recipes cover all **70** guns in TaCZ's default pack (1.2.0) and all their calibers. Guns and ammo added in newer TaCZ versions are switched on automatically, depending on which TaCZ you have installed, so older versions never get broken items. Guns from other gun packs sell at a $50 fallback unless a datapack gives them a price.
* After a server starts, the log has a line *"TaCZ Tycoon content check: … all TaCZ ids present"*. If anything is missing, the line lists it.
* Money is stored per player in the world save (`data/tacztycoon_bank.dat`) and works for offline players.

## License & credits

TaCZ Tycoon is licensed under **GPL-3.0-or-later** (see `LICENSE`).
The legendary guns reuse models, animations and sounds from **Timeless and Classics Zero** by reference. Their stats and recoloured textures are derived from TaCZ's GPL-3.0 default gun pack (source files are in `tools/data/tacz_base/`).
