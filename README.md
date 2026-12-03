# TaCZ Tycoon Edition

A tycoon add-on for **Timeless and Classics Zero (TaCZ)** on **Minecraft 1.20.1 Forge**.
Build gun parts and ammunition on **Create** production lines (with faster **Mekanism** routes),
sell them to an **Arms Dealer** NPC, climb five business ranks, and spend your money at a
**Shopkeeper** NPC on machines, materials, attachments and supplies.

## Requirements

| Mod | Version | Needed? |
|---|---|---|
| Minecraft Forge | 1.20.1, 47.x | Required |
| Timeless and Classics Zero | 1.1.4 or newer | Required |
| Create | 0.5.1 or 6.x for 1.20.1 | Required |
| Mekanism (+ Generators) | 10.4.x | Optional. Unlocks the efficient routes and is used for elite parts |
| JEI | any | Recommended, so you can look up every recipe in game |

## Install

1. Build or download `tacztycoon-1.0.0.jar` (see *Building* below).
2. Put it in your `mods` folder next to TaCZ and Create (and Mekanism if you want it).
3. Start the game. Every player starts with **$250**.

## How the game loop works

1. **Hire an Arms Dealer.** Craft an *Arms Dealer Contract* (2 paper + gold ingot + black dye), then right-click a block to place him.
2. **Make Scrap guns.** Press iron into sheets with a Create Mechanical Press. Craft Scrap barrels, receivers, trigger groups and stocks at a crafting table. Then craft a Glock 17, CZ 75, M1911, UZI or DB-2 shotgun.
3. **Sell.** Right-click the dealer, drop guns, ammo or parts into his grid and press **Sell All**. Every sellable item shows *"Sells for $X"* in its tooltip.
4. **Hire a Shopkeeper** (2 paper + gold ingot + green dye). Spend money on Create machines, raw materials, Mekanism machines, TaCZ attachments and supplies. Better stock unlocks as you rank up.
5. **Climb the tiers.** Each tier needs more machines and better materials, and pays far more:

| Tier | Machines | Key material | Example guns | Sells for |
|---|---|---|---|---|
| Scrap | Crafting table + press | Iron sheets | Glock 17, UZI, DB-2 | $135–$205 |
| Standard | Heated mixer, saw, deployers, press (sequenced assembly), mechanical crafters | Gun Steel | AKM, M16A1, MP5, Deagle, M870 | $285–$485 |
| Military-Grade | All of the above + precision mechanisms, electron tubes | Tactical Polymer | M4A1, HK-416, SCAR-L, AUG, P90, M700 | $1,015–$1,350 |
| Elite | Superheated mixer **or** Mekanism Metallurgic Infuser | Tactical Alloy | SCAR-H, M249, AWM, M107, RPG-7 | $3,055–$4,250 |

6. **Automate.** Place a **Shipping Crate** (rank 1 shop item, or craft it with planks, gold, a chest and an andesite casing). Feed it from hoppers, Create funnels, chutes or belts. Everything sellable is sold automatically at 85% of the price and paid to the crate's owner, even while you're offline.

### Efficiency: refining your process

* **Ammo by hand** (crafting table: casings + bullet heads + gunpowder) gives a few rounds.
  **Ammo on a Create line** (sequenced assembly: deploy bullet heads, deploy powder, press) gives **2–3x more** from the same inputs.
* **Casings and bullet heads** come from a stonecutter. A *filtered Mechanical Saw* automates this. Brass casings yield 2–3x more than copper. Lead bullet heads (from Mekanism or any mod with lead) yield 2x more than copper.
* **Smokeless Powder** is cheaper than gunpowder per round: 3 per mix in a Create mixer, or 2 per gunpowder in a Mekanism infuser.
* **Mekanism shortcuts**: steel + carbon gives 2 gun steel; an HDPE sheet presses into 3 polymer; diamond infusion makes tactical alloy at a fraction of the Create cost, especially with Enriched Diamond.
* Parts upgrade along a chain (Standard barrel, then Military barrel, then Elite barrel), so a well-designed factory feeds itself.

See **[GUIDE.md](GUIDE.md)** for every part, gun and caliber, with material costs, sell prices and profit margins.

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

Grab `tacztycoon-1.0.0.jar` from this repo's **Releases** page (*TaCZ Tycoon Edition (latest build)*), or from the `builds` branch.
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

* Gun recipes cover the 36 guns that ship with TaCZ 1.1.4+ (pistols, SMGs, shotguns, rifles, DMRs, snipers, LMGs, launchers). Newer default guns and gun-pack guns can still be sold at the fallback price, and you can give them real prices and recipes via datapack.
* Money is stored per player in the world save (`data/tacztycoon_bank.dat`) and works for offline players.
