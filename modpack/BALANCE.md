# Last Stand: progression and balance

How the pack is meant to play, and which setting controls each part, so it can be tuned without guessing.

## The curve

| When | The threat | What you should be building | Gates |
|---|---|---|---|
| Days 0-2 | Ordinary monsters only | Shelter, Tinkers' flint and stone tools, food, a bed | Every tool comes from Tinkers' Construct |
| Days 2-13 | Armed undead arrive: a quarter of the usual numbers on night 3, all of them by night 8. Soldiers from about day 5, juggernauts from about day 12 | Smeltery, iron tools and armour, a scrap gun at the Gunsmith Bench, first sales, then walls with iron-bar firing slots | Guns are built, not crafted at a table |
| Night 14 (first horde) | 3 waves, no boss. You cannot sleep it away | Walls with bars or fence windows to shoot through, light, a choke point, spare ammo and food | |
| Nights 21 and 28 | Hordes of 4 then 5 waves with a Warlord at the end. Shock troopers about day 15, soul reapers about day 18, demolishers about day 22. Mobs now break doors and glass and later steal from chests | Create (andesite, then brass), Mekanism steel, Tycoon machines, Sentry Turrets, licenses, orders | Turrets need power and ammunition |
| Night 35 | 6-wave hordes from now on | Quarries, AE2, Mystical Agriculture resource crops, aircraft, Create Big Cannons, SecurityCraft | Quarries need Mekanism steel and Create brass |
| Night 42 on | Horde nights end with the Overlord | Ad Astra, the End, prestige, the million | |

## Danger and relief

- **Hardcore.** One life. In multiplayer a player is knocked out first and a teammate has 60 seconds to revive them
  (Hardcore Revival). Alone there is no knockout. A Totem of Undying still saves you once.
- **Mobs grow with time** (Improved Mobs): stat bonuses are capped (health up to +250%, melee +150%, projectiles +150%),
  block breaking starts at difficulty 8 and chest stealing at 15, and sleeping through nights raises difficulty.
- **Dodging is a skill.** Armed undead aim before every burst (a red laser and a rising whine); 0.4 s before the shot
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

## Where the settings live

| What | File |
|---|---|
| When armed undead come, horde nights, hardcore, no ready-made tools | `overrides/config/tacztycoon-common.toml` |
| Mob difficulty growth | `overrides/config/improvedmobs/common.toml` |
| Revives | `overrides/config/hardcorerevival-common.toml` |
| Waystone XP costs | `overrides/config/waystones-common.toml` |
| Vein mining (any tool, 64 blocks, the ` key) | `overrides/config/veinmining-server.toml` (also in `overrides/defaultconfigs/`), `overrides/config/veinmining-client.toml` |
| Tool recipes, JEI hiding, quarry gate, welcome gift | `overrides/kubejs/server_scripts/`, `overrides/kubejs/client_scripts/` |
| Tools removed from loot | `overrides/kubejs/server_scripts/last_stand_loot.js` |
| Quest book | `quests.py` (writes `overrides/config/heracles/`) |
| Default key bindings | `overrides/config/defaultoptions/keybindings.txt` |
