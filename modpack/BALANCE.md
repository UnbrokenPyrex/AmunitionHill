# Last Stand: progression and balance

How the pack is meant to play, and which setting controls each part, so it can be tuned without guessing.

## The curve

| When | The threat | What you should be building | Gates |
|---|---|---|---|
| Days 0-2 | Ordinary monsters only | Shelter, Tinkers' flint and stone tools, food, a bed | Every tool comes from Tinkers' Construct |
| Days 2-13 | Armed undead arrive: a quarter of the usual numbers on night 3, all of them by night 8. Soldiers from about day 5, juggernauts from about day 12 | Smeltery, iron tools and armour, a scrap gun at the Gunsmith Bench, first sales, then walls with iron-bar firing slots | Guns are built, not crafted at a table |
| Nights 14 and 21 (first hordes) | 2 small waves of gunners and soldiers (shock troopers on night 21), no boss. You cannot sleep it away | Walls with bars or fence windows to shoot through, light, a choke point, spare ammo and food | |
| Nights 28 and 35 | 3 waves; juggernauts and soul reapers in the last wave. Shock troopers about day 15, soul reapers about day 18, demolishers about day 22 in the wild. Mobs now break doors and glass and later steal from chests. Zombie technicals from night 35 | Create (andesite, then brass), Mekanism steel, Tycoon machines, Sentry Turrets, licenses, orders | Turrets need power and ammunition |
| Nights 42 and 49 | 4 waves, a Warlord at the end; blaze and frost troopers, then demolishers. Zombie trucks from 42, APCs from 49 | Quarries, AE2, Mystical Agriculture resource crops, aircraft, Create Big Cannons, SecurityCraft | Quarries need Mekanism steel and Create brass |
| Nights 56 and 63 | 5 waves; the Overlord from night 63, a zombie tank from 56 | Ad Astra, the End | |
| Night 70 on | 6 waves at full size | Prestige, the million | |

## Horde size and toughness

Hordes grow slowly: waves start at 60% size and grow 10% each horde night (full size from the 5th), and a wave is
added every second horde night. Each wave after the first gives the horde +5% health, and each horde night +4%
(at most +60%; bosses get half; +20% per extra player). Outside waves, armed undead get +4% health per horde night
survived (at most +40%). Improved Mobs' stat bonuses are taken off the armed undead so the numbers below hold.

| Big mob | Health | Its own armour | Worn armour | Rifle hits to kill (HK416, all on target) |
|---|---|---|---|---|
| Juggernaut | 70 (was 90) | 4, no toughness (was 14 and 4) | heavy helmet and vest (was the full heavy set) | about 20 (was about 56) |
| Demolisher | 95 (was 140) | 4, no toughness (was 14 and 6) | heavy helmet and vest (was the full set) | about 27 (was about 86) |
| Warlord | 200 (was 320) | 6, toughness 2 (was 16 and 6) | heavy helmet and vest | about 66 (was about 148) |
| Overlord | 360 (was 650) | 8, toughness 2 (was 18 and 8) | heavy helmet and vest | about 135 (was about 301) |

Before this, late waves also added +60% health and Improved Mobs up to +250% on top, so a late juggernaut could
take several hundred rifle hits. Warlords now call one reinforcement at a time (two when badly hurt), mostly gunners;
the Overlord's shield takes off 20% of damage instead of 40%.

## Danger and relief

- **Survival on Hard.** Death is not final: you respawn and your gear waits in your corpse where you fell (Corpse). In
  multiplayer a player is knocked out first and a teammate has 60 seconds to revive them (Hardcore Revival). Alone
  there is no knockout. A Totem of Undying still saves you once. Worlds made while the pack was hardcore-only become
  Survival worlds when they next start (`hardcore.leaveHardcore`).
- **Mobs grow with time** (Improved Mobs): ordinary monsters' stat bonuses are capped (health up to +150%, melee and
  projectiles up to +100%); the armed undead follow the horde curve instead. Block breaking starts at difficulty 8 and
  chest stealing at 15, and sleeping through nights raises difficulty.
- **Dodging is a skill.** Armed undead aim before every burst (a red ! over them and the click of a safety); 0.4 s before the shot
  the aim locks with a flash and a chirp, and the burst goes where you were. Moving at the flash or ducking into cover
  beats it. Shock Trooper arcs and enemy grenades mark the ground they will hit.
- **Gun parts with traits** come from copper and the other mods' metals as well as Tinkers': Standard Barrel + 2 ingots
  in the Arms Fabricator. Copper, tin, lead, zinc, nickel, aluminum, bronze and constantan are Standard grade; silver,
  osmium, uranium, brass, electrum, refined glowstone, dark steel, energetic alloy and desh Military; refined obsidian
  Elite.
- **Cover works both ways.** Armed undead only fire with a clear shot: solid walls, glass, iron bars, fences and leaves
  all stop them. TaCZ bullets fly through iron bars, fences, fence gates and leaves, so those make firing slots that
  only the defenders can use.
- **Health comes from food.** There are no bandages: regeneration needs a full hunger bar, so carry cooked food.
- **Vein Mining** works on any tool: hold ` while breaking an ore or a log (up to 64 blocks, costing durability and
  hunger for each one).
- **Seasons** (Serene Seasons): almost nothing grows in winter, so store food or build greenhouses.
- **Fast travel costs XP** (Waystones), so escaping a bad night has a price.
- **No ready-made tools**: chests, mob drops, fishing, piglins, villagers and wandering traders never give pickaxes,
  axes, shovels, hoes or swords.

## Between the hordes, and against them

| What | When | Setting (`[worldEvents]` / `[defence]`) |
|---|---|---|
| World events | from day 2, every 14-24 minutes, at most 2 at once, never on horde nights | `firstDay`, `minMinutes`, `maxMinutes`, `maxActive` |
| Supply drops | day 2+; 2 gunners, plus one per week, up to 7 (soldiers from day 3) | |
| Crash sites | not an event: a rare structure (about one per 48x48 chunks) | |
| Outbreaks | day 7+; the nest keeps 3 armed undead out (+1 per 10 days, up to 8), one every 8-13 s | `outbreakFromDay` |
| Convoys | day 25+; a technical, a utility truck from day 35, an APC from day 50 | `convoyFromDay` |
| Rewards | $200 / $600 / $1,000 (supply drop, outbreak, convoy), doubled in endless mode | `rewardMultiplier` |
| The horde breaks doors | from horde night 21; wooden doors only (never other blocks, iron doors or steel gates); 9 s per door, half for heavies | `breachFromHorde`, `breachMaxHardness`, `breachTicksPerHardness` |

## Where the settings live

| What | File |
|---|---|
| When armed undead come, horde nights (waves, size, bosses, zombie vehicles), world events, horde door-breaking, Hardcore or Survival, no ready-made tools | `overrides/config/tacztycoon-common.toml` |
| Mob difficulty growth | `overrides/config/improvedmobs/common.toml` |
| Revives | `overrides/config/hardcorerevival-common.toml` |
| Waystone XP costs | `overrides/config/waystones-common.toml` |
| Vein mining (any tool, 64 blocks, the ` key) | `overrides/config/veinmining-server.toml` (also in `overrides/defaultconfigs/`), `overrides/config/veinmining-client.toml` |
| Tool recipes, JEI hiding, quarry gate, welcome gift | `overrides/kubejs/server_scripts/`, `overrides/kubejs/client_scripts/` |
| Tools removed from loot | `overrides/kubejs/server_scripts/last_stand_loot.js` |
| Quest book | `quests.py` (writes `overrides/kubejs/data/laststand/tycoon_quests/`) |
| Default key bindings | `overrides/config/defaultoptions/keybindings.txt` |

## Operation Last Stand (the end goal)

| Step | What it takes |
|---|---|
| Intel | Warlords drop 1-2 Intel Dossiers, Overlords 3-4; demolishers 15%, juggernauts 5%; bunkers, armouries, vaults, outposts and smuggler camps 30-80% per chest |
| Evac Codes | 8 intel + paper |
| Evac Beacon | Evac Codes, an Ultimate Control Circuit, a 64k storage component, an advanced electronic component, a precision mechanism, a reactor controller, a niotic capacitor, a fire control computer and a beacon |
| The final siege | $250,000 to light the beacon; night falls; 10 waves at horde level 9 with zombie vehicles from wave 2, a Warlord at wave 5 and the Overlord at wave 10; double wave bounties |
| The evac | Hold within 64 blocks of the beacon until dawn (or clear every wave): the helicopter lands, the credits roll, a medal |
| Endless mode | Horde bounties x2 for the rest of the world |

Tuning: `[finale]` in `overrides/config/tacztycoon-common.toml` (`evacCost`, `siegeWaves`, `endlessRewardMultiplier`).
