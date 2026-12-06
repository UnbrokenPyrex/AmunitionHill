# Last Stand: progression and balance

How the pack is meant to play, and which setting controls each part, so it can be tuned without guessing.

## The curve

| When | The threat | What you should be building | Gates |
|---|---|---|---|
| Days 0-2 | Ordinary monsters only | Shelter, Tinkers' flint and stone tools, food, a bed | Every tool comes from Tinkers' Construct |
| Days 2-7 | Armed undead arrive: a quarter of the usual numbers on night 3, all of them by night 8. Soldiers from about day 5 | Smeltery, iron tools and armour, a scrap gun at the Gunsmith Bench, first sales | Guns are built, not crafted at a table |
| Day 7 (first horde) | 3 waves, no boss. You cannot sleep it away | Walls, light, a choke point, spare ammo, bandages | |
| Weeks 2-3 | Hordes of 4 then 5 waves with a Warlord at the end. Mobs now break doors and glass and later steal from chests | Create (andesite, then brass), Mekanism steel, Tycoon machines, Sentry Turrets, licenses, orders | Turrets need power and ammunition |
| Weeks 3-5 | 6-wave hordes. Juggernauts from about day 12, shock troopers about day 15, soul reapers about day 18, void stalkers and demolishers about day 21-22 | Quarries, AE2, Mystical Agriculture resource crops, aircraft, Create Big Cannons, SecurityCraft | Quarries need Mekanism steel and Create brass |
| Day 35 on | Horde nights end with the Overlord | Ad Astra, the End, prestige, the million | |

## Danger and relief

- **Hardcore.** One life. In multiplayer a player is knocked out first and a teammate has 60 seconds to revive them
  (Hardcore Revival). Alone there is no knockout. A Totem of Undying still saves you once.
- **Mobs grow with time** (Improved Mobs): stat bonuses are capped (health up to +250%, melee +150%, projectiles +150%),
  block breaking starts at difficulty 8 and chest stealing at 15, and sleeping through nights raises difficulty.
- **Body parts** (First Aid): head 6 and body 8 health (the default is 4 and 6), wounds heal slowly on their own at
  half speed, and random damage avoids finishing you through one body part when it can. Headshots still hurt: keep
  bandages and plasters on you.
- **Seasons** (Serene Seasons): almost nothing grows in winter, so store food or build greenhouses.
- **Fast travel costs XP** (Waystones), so escaping a bad night has a price.
- **No ready-made tools**: chests, mob drops, fishing, piglins, villagers and wandering traders never give pickaxes,
  axes, shovels, hoes or swords.

## Where the settings live

| What | File |
|---|---|
| When armed undead come, horde nights, hardcore, no ready-made tools | `overrides/config/tacztycoon-common.toml` |
| Mob difficulty growth | `overrides/config/improvedmobs/common.toml` |
| Revives | `overrides/config/hardcorerevival-common.toml` |
| Waystone XP costs | `overrides/config/waystones-common.toml` |
| Body-part health and healing (copied into each new world) | `overrides/defaultconfigs/firstaid-server.toml` |
| Tool recipes, JEI hiding, quarry gate, welcome gift | `overrides/kubejs/server_scripts/`, `overrides/kubejs/client_scripts/` |
| Tools removed from loot | `overrides/kubejs/server_scripts/last_stand_loot.js` |
| Quest book | `quests.py` (writes `overrides/config/heracles/`) |
| Default key bindings | `overrides/config/defaultoptions/keybindings.txt` |
