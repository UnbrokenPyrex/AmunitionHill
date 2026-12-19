# Dusk Legion

A Forge 1.20.1 mod: level up from the fight, then bind the echoes of what you kill into a legion of ash-dark shadows
that fight at your side. Built for the *Ammunition Hill - Last Stand* pack (and works on its own).

![A legion at dusk](../docs/dusk_legion.jpg)

![The Legion screen](../docs/dusk_legion_screen.jpg)

## The climb

- **Levels 1 to 100.** Every kill earns experience: about a third of its health (animals a quarter of that, bosses three
  times, mobs from spawners a fifth). The next level needs `30 * L^1.55 + 20` (50 for level 2, about 1,100 for level 11,
  13,000 for level 51). Each level gives **3 stat points**.
- **Stats** (J, Ascension tab): **Might** +1.5% damage dealt (fists, blades, arrows and bullets); **Vigor** +1 max
  health; **Swiftness** +0.5% speed; **Focus** +5 Umbra, quicker binds and Umbra regeneration; **Dominion** +1.5% shadow
  health and damage, one more shadow in the field per 8 points, and stronger echoes answer you.
- **Umbra** is what binding costs. 50 at level 1, +2 per level, +5 per Focus point; regenerates about 1 a second.
- A **Tome of Unmaking** gives every point back to spend again. An **Umbra Draught** restores 60 Umbra.

## Binding

From **level 5**, what you (or your shadows) kill leaves an **echo**: a dark likeness of it where it fell, for 9
seconds. Look at it and **hold X**: the ring fills (1.5 s for a zombie, longer for stronger things; Focus shortens it),
Umbra is spent, and it either rises as your shadow or breaks apart.

- **Power** of an echo: its max health + 1.5 x armour + 2 x attack damage (+15 if it carries a gun).
- **Bind power** of a caller: 18 + 4 x level + 3 x Dominion. Chance is 95% up to half your bind power, falling to 15% at
  1.25 times it; beyond that the echo will not answer at all. Bosses also need level 40.
- **Any mob** can be bound (every mob type, modded ones included; not players or armour stands; a config list can
  exclude more).

## The legion

- A shadow keeps **its own way of fighting** (a zombie bites, a skeleton shoots, a creeper blows up without breaking
  blocks, a piglin swings, an armed undead keeps its rifle and squad tactics) and gets a plain strike if it never
  fought (a cow charges). It fights what hurts you, what you hit, and hostiles going for you or near you.
- **No friendly fire**: shadows never hurt you, each other, players (configurable), villagers, golems or pets; you
  cannot hurt your own shadows. Hostile mobs fight shadows back. Shadows never break doors or blocks, pick up items or
  raid crops, and their explosions break nothing.
- **Made of ash**: water, air, falls, fire, lava, cold, hunger and walls do nothing to a shadow, so a bound squid
  never dries out on land and a blaze never drowns. Only enemies can strike it down.
- **Ranks**: Wisp, Shade (10 kills), Wraith (40), Revenant (120), Dread (300); each +15% health and damage.
- **Field and keep**: one shadow in the field at level 5, +1 every 6 levels, +1 per 8 Dominion; keep 8 + level/2 in
  the legion. A shadow struck down re-forms after 60 s. Shadows come and go with you through log-outs, deaths and
  portals. **O** summons or dismisses them all; the Legion tab does it one by one, or releases one.

## Abilities

From level 10 the legion's arts open up, one every few levels. Each costs Umbra and has a cooldown (Focus shortens it by up
to 40%). Four sit on the **ability bar** next to the level emblem: **hold the bind key (X) and press 1-4** to use one (the
number keys do not switch the hotbar while X is held), or bind the four *Use ability* keys in Controls. Set the bar in the
Legion screen's **Abilities** tab: pick an art, click a slot.

| Ability | Level | Umbra | Cooldown | What it does |
|---|---|---|---|---|
| **Shadow Step** | 10 | 20 | 6 s | Blink up to 12 blocks the way you look, short of walls; no fall damage for 3 s after |
| **Rallying Mark** | 15 | 10 | 4 s | Every shadow you have out turns on the creature in your sights (48 blocks); it glows |
| **Ashen Veil** | 20 | 30 | 30 s | 6 s unseen and faster (longer with Focus); the dead lose you; your first strike from it deals +50% |
| **Exchange** | 25 | 15 | 8 s | Change places with your shadow nearest the crosshair (40 blocks) |
| **Dread Cry** | 30 | 35 | 20 s | Hostiles within 10 blocks are thrown back, slowed and weakened for 6 s (more with Dominion) |
| **Umbral Surge** | 40 | 45 | 45 s | Your shadows within 48 blocks heal half their health and get strength, speed and resistance for 10 s |

A new art is announced with a banner and goes into the first empty slot. The bar shows each art's cooldown, dims the ones
you lack the Umbra for, and says why a press did nothing.

## Commands

`/dusk stats`; admins: `/dusk admin level|xp <player> <n>`, `/dusk admin echo <mob> <player>`,
`/dusk admin raise <mob> <owner uuid>`, `/dusk admin umbra <player>`.

## Settings

`config/dusklegion-common.toml` (server): `xpRate`, `levelCap`, `pointsPerLevel`, `bindUnlockLevel`, `echoSeconds`,
`bindChanceScale`, `restSeconds`, `shadowsHurtPlayers`, `shadowExplosionsBreakBlocks`, `unbindable` (mob ids) and
`bossMinLevel`.

`config/dusklegion-client.toml`: `hud` (the level and Umbra bars), `hudCorner`, `hudX` and `hudY` (move the bars clear of
another mod's display), and `shadowEyes` (ember eyes and ash, off for slow machines with a big legion).

Shadows are drawn with their own shader. With an Oculus/Iris shader pack switched on they fall back to a dark tint.
