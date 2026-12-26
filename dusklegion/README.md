# Dusk Legion

A Forge 1.20.1 mod: level up from the fight, then bind the echoes of what you kill into a legion of ash-dark shadows
that fight at your side. Built for the *Ammunition Hill - Last Stand* pack (and works on its own, with GeckoLib).

![A legion at dusk](../docs/dusk_legion.jpg)

![The Legion screen](../docs/dusk_legion_screen.jpg)

## The climb

- **Levels 1 to 100.** Every kill earns experience: about a third of its health (animals a quarter of that, bosses three
  times, mobs from spawners a fifth). The next level needs `30 * L^1.55 + 20` (50 for level 2, about 1,100 for level 11,
  13,000 for level 51). Each level gives **3 stat points**.
- **Stats** (J, Status tab): **Might** +1.5% damage dealt (fists, blades, arrows and bullets); **Vigor** +1 max
  health; **Swiftness** +0.5% speed; **Focus** +5 Umbra, quicker binds and Umbra regeneration; **Dominion** +1.5% shadow
  health and damage, one more shadow in the field per 8 points, and stronger echoes answer you.
- **Umbra** is what binding costs. 50 at level 1, +2 per level, +5 per Focus point; regenerates about 1 a second.
- A **Tome of Unmaking** gives every point back to spend again. An **Umbra Draught** restores 60 Umbra.

## Binding

From **level 5**, what you (or your shadows) kill leaves an **echo**: a small, pale sea-green likeness of it (a third of its size, so a field of echoes never hides the fight or passes for your own ash-dark shadows; it swells and flares as you bind it) where it fell, for 9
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
  fought (a cow charges).
- **No friendly fire**: shadows never hurt you, each other, players (configurable), villagers, golems or pets; you
  cannot hurt your own shadows. Hostile mobs fight shadows back. Shadows never break doors or blocks, pick up items,
  raid crops or eat grass, and their explosions break nothing.
- **Made of ash**: water, air, falls, fire, lava, cold, hunger and walls do nothing to a shadow, so a bound squid
  never dries out on land (it swims through the air beside you) and a blaze never drowns. Only enemies can strike it
  down.
- **Silent and off the map**: shadows make no sound of their own (no groans or steps to mistake for an enemy), and
  Xaero's Minimap and World Map leave them off the radar.
- **Names**: every shadow rises with a name of its own (Vorath, Silvek, Nyxis...). Click the name in the Legion tab to
  change it.
- **Ranks**: Wisp, Shade (10 kills), Wraith (40), Revenant (120), Dread (300); each +15% health and damage, and its skill
  comes round a little faster.
- **Field and keep**: two shadows in the field from level 5, +1 every 3 levels, +1 per 4 Dominion (12 at level 35, 22
  at level 65; `maxField`, 30, caps it); keep 8 + level/2 in the legion. A shadow struck down re-forms in your shadow after 60 s and comes back by itself.
  Shadows come and go with you through log-outs, deaths and portals. **O** summons or dismisses them all; the Legion tab
  does it one by one, or releases one (whatever its pack held comes back to you). Shadows of the same kind stack into one
  card (with how many, and how many are out); click the stack to open it, and summon or dismiss that kind together.
- **Stepping through the dark**: a shadow whose foe is out of reach (too far, or no way through) leaves in a puff of ash
  and rises out of the ground behind it; a shooter finds a vantage with a clear line instead.

## Stances

Hold **X** and turn the mouse wheel to change how the legion carries itself (or pick one in the Legion tab); the HUD
shows the stance next to your Umbra.

| Stance | What the legion does |
|---|---|
| **Lurk** (in your shadow, the default) | Your shadows wait sunk in your shadow: no entities, nothing following you about. The moment a fight starts (you are hurt, you strike something, something goes for you or your shadows) they rise out of the ground behind each foe, already on it. A few seconds after the last foe is gone, they sink back. |
| **Escort** | They walk with you, each in its own way, and fall on anything within 16 blocks. |
| **Hunt** | They range wide and run down every hostile within 32 blocks of you. |
| **Guard** | They hold the spot where you chose it, keep watch outward and defend everything within 20 blocks of it. |
| **Hold** (stand down) | They walk with you and start no fights: they strike only what strikes you or them, or what you mark. |

Out of a fight each shadow keeps its **temper**: a wolf stays at heel, a zombie prowls behind you and watches the
flanks, a fox or spider ranges ahead and comes back, a cow ambles about and grazes, a skeleton or golem takes a post and
keeps watch outward, a bat or vex circles overhead. They glance where you look. When you are badly hurt and the dead
are close, one of them says it is moving to shield you.

## The army: callings, hatred and Bond Arts

Your shadows fight as an army, not a pack of summons. Each one has a **calling**: a place in the battle line it keeps and
a way of fighting it is best at. It rises with the calling its kind fits (a ravager or golem a Bulwark, a zombie a
Reaver, a skeleton a Deadeye, a witch or cow a Mender, an evoker an Arcanist, a spider a Stalker, a master's echo a
Herald), and you can give it another in the Legion tab (click the calling chip, or set a whole stack at once). The
calling's letter floats over each of your shadows (the HUD roster counts them: B2 R3 D1...).

| Calling | Where it stands | What it does |
|---|---|---|
| **Bulwark** | In front of you | Draws the foes onto itself: what hurts you is taunted and the Bulwark leaps on it; every few seconds it **Challenges** everything round it (they must fight it), stands over you when you are low, and takes a third less harm (more in its own calling). |
| **Reaver** | In the thick of it | Builds **Rage** from every blow it gives and takes. At full rage it goes into a **Frenzy**: a war cry that taunts, half as much damage again, cleaving the foes beside its target and healing from what it deals. |
| **Deadeye** | Well behind | Fires a **soul lance** (a hitscan bolt; every third one a critical) at range, and **marks** the strongest foe so everyone hits it harder. Hand it a TaCZ gun and it shoots that instead, in bursts, keeping its distance and strafing. |
| **Mender** | Behind, then with whoever is hurt | Heals the worst-hurt of your side (you too), sends a mending wave when several are hurt, and once a minute pulls a shadow about to fall back up. Foes hate healers: protect it. It fights only what comes close. |
| **Arcanist** | Behind | **Empowers** three of your shadows (strength and speed), **hexes** foes (slow, weak, and they take more harm) and drops a **dark nova** on clusters. |
| **Stalker** | Round the edges | Goes for shooters, casters and whatever is after your soft shadows; strikes from behind for half as much again, dodges a quarter of blows, and steps through the dark to the next foe when it kills one. |
| **Herald** (Wraith rank and up) | Beside you | A **banner** round it: your side deals 15% more and takes 10% less. Needed for a Legion Charge. |

**Hatred.** Every foe keeps a tally of who hurt it, healed against it or taunted it (a Bulwark counts thrice, a Stalker
half) and turns on whoever it hates most, so a Bulwark can hold them off you and a Mender has to be guarded. Bosses
shrug off taunts sooner. Against a **horde** (a wave of TaCZ Tycoon's undead, a siege, a crowded hall) the legion
steels itself: challenges reach half as far again.

**Bond Arts.** Two callings that fight side by side can strike together. When the moment is right (the right foes, the
right distance, someone hurt) a thread of shadow runs between them and they do it; you hear a chime and see its name.
Each art you discover goes into the Guide tab.

| Bond Art | Who | What |
|---|---|---|
| Anvil and Hammer | Bulwark + Reaver | The Bulwark slams the foe still, the Reaver comes down on it for three times its blow, and the shock throws back everything round it |
| Pinning Shot | Bulwark + Deadeye | The Bulwark challenges and pins; a lance goes straight through the line, two and a half times on every foe it passes |
| Aegis | Bulwark + Mender | A dome of ward round the Bulwark for six seconds: foes thrown out, your side inside takes half |
| Pincer | Bulwark + Stalker | The Bulwark holds the foe, the Stalker comes out of the dark behind it for three times its blow (and finishes it under a quarter of its health, not a master) |
| Blood Pact | Reaver + Mender | Half the Reaver's health back and straight into a ten-second Frenzy |
| Unbound Fury | Reaver + Arcanist | Four seconds of spinning strokes that drag the foes round into them, drinking twice as deep |
| Hexfire Volley | Arcanist + Deadeye | The Deadeye's shot bursts where it lands: twice its blow on everything within four blocks, all of them hexed |
| Wellspring | Mender + Arcanist | A spring of healing for six seconds; you are cleansed of every harm |
| Crossfire | two Deadeyes | One foe shot from two sides at once: twice their blow each, and it staggers |
| Death Mark | Stalker + Deadeye | The foe is marked for death (the legion hits it half again, the Stalker twice) and the Stalker comes for it |
| Shadow Dance | two Stalkers | They blink from foe to foe by turns, cutting through up to six |
| Legion Charge | Herald + any two | Every shadow near the banner charges its foe, stronger and quicker for five seconds, and so are you |
| Hold the Line | Herald + Bulwark | Your side round them takes far less and gains a shield; every foe within eight blocks is challenged to the Bulwark |
| Black Requiem | Herald + Arcanist | Every foe within ten blocks weakened, slowed and hexed; your side strengthened |

Five discovered gives the advancement *One Will*.

**Weapons and armour.** Sneak and use a weapon or a piece of armour on one of your shadows to give it to it (or hold
it and press the Legion tab's **Give it what you hold** button). A sword, an axe or anything else that hits harder than a
fist needs a shadow with hands; armour fits any shadow, seen or not. It gets the item's full attack, armour and
enchantments, and never drops what you gave it. Sneak and use an empty hand on it (or **Take its gear back**) and
every piece comes back to you, and it takes up what it had of its own again; a shadow you release hands its gear back too.

**With TaCZ Tycoon.** Hand a TaCZ gun to one of your shadows that has hands (a zombie, a skeleton, a piglin, an
illager, an armed undead...) by using it on the shadow, or with the Legion tab's **Arm** button; sneak with an empty hand
to take it back. It fires the gun with its real ballistics, and a gun enchantment such as Gatebane works for it as for you. A Tycoon
enemy a shadow kills pays its caller a bounty (`legionBountyRate`, three quarters of the usual) and can leave a mana stone.
**Your own gear never turns on your legion**: sentry turrets, landmines, claymores, barbed wire, airstrikes and artillery,
spotlights, the UAV, the evac helicopter's door gunners, your grenades and your guns' elemental chains all spare your
shadows, and your shadows leave Tycoon's shopkeepers and arms dealers be. In a horde the legion holds the line (its
challenges and war-cries reach half as far again), and the gates keep to the war (see Gates).

**With the other mods.** The creatures of Alex's Mobs, Alex's Caves, Mowzie's Mobs, Friends & Foes and The Graveyard
take callings that fit them (a Ferrous Wroughtnaut or Deep One Knight a Bulwark, a crane-masked Umvuthana a Mender, an
Iceologer or Wildfire an Arcanist, a Vallumraptor a Stalker...), and their bosses become Heralds. Iron golems, Guard
Villagers' guards, Villager Recruits and tamed beasts leave your shadows be unless a shadow struck them first.

## Natures: a skill and a gift for every creature

Every creature has its own **skill**, a move it uses by itself in a fight on its own cooldown, and its own **gift**,
something it does for you outside the fight. All of them, for vanilla, TaCZ Tycoon's armed undead, Mowzie's Mobs and
Alex's Mobs, are in [NATURES.md](NATURES.md); creatures from any other mod get one from what they are (undead,
arthropod, illager, aquatic, flying, a beast, a boss, armed...). A few:

| Creature | Skill | Gift |
|---|---|---|
| Zombie | **Grave Grasp**: ash hands rise and hold its foe | **One of Us**: while you sneak, the dead do not notice you beyond 8 blocks |
| Cow | **Stampede**: charges through its foes | **Ashen Milk**: milk from a bucket, or touch it to be cleansed of harmful effects |
| Spider | **Web Snare**: its foe can barely move | **Eight Eyes**: night vision; hostiles within 16 blocks glow for you |
| Enderman | **Void Step**: behind its foe, two blows | **Pocket of the Void**: your ender chest anywhere; endermen stop minding your gaze |
| Donkey, mule, llama, shulker | kicks, spit, bolts | **A pack**: 27 slots it carries for you |
| Horse, camel, hoglin, ravager, strider | kicks, tosses, a roar | **A mount**: touch it to ride |
| Chicken | **Pecking Order**: blinds | **Featherfall Clutch**: you fall gently; eggs now and then |
| Evoker | **Fang Rows** | **Bargain with Death**: takes a killing blow for you once every 20 minutes |
| Blaze | **Ember Volley** | **Forge Heart**: touch it holding ore or food, the whole stack is smelted |
| Warden | **Sonic Boom** | **Deep Sense**: darkness and blindness cannot touch you; hostiles within 24 glow |
| Soldier zombie | **Frag Out**: a grenade (no blocks broken) | **Ammo Runner**: rounds for the gun in your hand every 90 s |
| Creeper | **Ash Rebirth**: bursts and re-forms in your shadow in seconds | **Powder Keg**: gunpowder every 3 minutes |

**Passive gifts** (auras, things brought to you, the dead's kinship) work while the shadow is in the field and with
you, even waiting in your shadow; each kind counts once however many shadows carry it. **Gifts you use** (milk, a pack,
an ender chest, trades, a mount, a potion, smelting) by touching (right-clicking) your shadow, or the **Gift** button in
the Legion tab, which calls a sunk shadow up beside you when it needs to be there (to ride, to trade). Sneak to touch a
shadow the ordinary way. Other players cannot use your shadows.

Some skills call up **little shadows** for ten seconds (a bee's swarm, a silverfish's infestation, a shoal of cod);
whispers from your shadows (what they sense and where, a present at dawn, a find) show for a moment above the
ability bar (`whispers` in the client config turns them off).

## Gates

Now and then a **gate** opens somewhere near a player who can bind (every five minutes, a one in four chance, at most
three open within 1000 blocks): a tall ring of swirling dark with a light climbing from it, seen from far off. A banner
says which way and how far; the HUD keeps the nearest gate's distance, direction and time left; `/dusk gates` lists them.
Its colour is its strength, and your level sets which colours you tend to meet:

| Gate | For level | Halls | Its master | Spoils |
|---|---|---|---|---|
| **Pale** | 5+ | 6 | Ser Hollowmere, the Pale Knight | Iron, gold, emeralds, an enchanted book, Umbra Draughts |
| **Amber** | 15+ | 7 | Gorrask the Sunscarred, a giant with a stone maul | Gold, diamonds, emeralds, enchanted books, Umbra Draughts |
| **Crimson** | 30+ | 9 | Varkath, the Red Maw, a crimson hound the size of a cart | Diamonds, golden apples, enchanted books, ancient debris, a Tome of Unmaking |
| **Violet** | 50+ | 10 | Ilsyne of the Hollow Choir, a floating wraith of bells | Diamonds, netherite scrap, totems, enchanted books, now and then an enchanted golden apple |
| **Black** | 70+ | 12 | Nhaal, Who Waits Below, a crowned sovereign of the dark | Netherite, diamond blocks, totems, enchanted golden apples, now and then a nether star |

### Thirty kinds of gate

Each rank comes in **six kinds**, and no two dungeons are laid out alike: the halls are drawn fresh for every gate (their
plan, the trials among them, the rooms off the way), and a kind decides how they are built, what drifts in their air (dust,
drips, embers, ash, spores, snow, stars, petals, souls, in a fog of the gate's colour), what lives in them and who rules
them. Every kind has its own master: one of the five, in that gate's colours and under its own name, fighting at the
gate's rank whatever body it wears. Plain fight halls take the kind's shape:

- **Halls of many plans**: a cross, an octagon, an oval, a nave between two rows of columns, a raised dais, or the plain box.
- **Caverns**: walls that bulge in, a floor that rises in knolls, rock hanging from the roof and columns of it to hide behind.
- **Islands over a drop**: an island in the middle, more about it, bridges from every doorway and between them, and below,
  lava, water or nothing at all. Fall into nothing and the void throws you back onto the floor, hurt.
- **Flooded halls**: pools of standing water over much of the floor.

Most kinds have a **hazard**, shown on the spot before it lands: the roof comes down where dust falls, spore and gas clouds
drift, fire vents smoke before they burst, the cold creeps in (stand within four blocks of a fire, or wear leather), the
lights gutter and go out, rifts open, shells come down where red rings close, live floors spark before they strike. The
System names the gate, its master and its hazard as you go in; the HUD and the Gate Compass name its kind.

| Gate | Rank | Built as | Hazard | Its beasts | Its master (body) |
|---|---|---|---|---|---|
| **Pale Crypt** | Pale | halls of many plans | — | Bone Thrall, Grave Wraith, Rotting Dead | Ser Hollowmere (Pale Knight) |
| **Sunken Cellar** | Pale | flooded halls | — | Bog Croaker, Plague Rat, Rotting Dead | The Bog Hound (Red Maw) |
| **Gnawing Warren** | Pale | caverns | cave-ins | Plague Rat, Gloom Bat | Gnawbone, the Rat King (Sunscarred) |
| **Bone Chapel** | Pale | halls of many plans | — | Bone Thrall, Gloom Bat, Hollow Cultist | The Ossuary Choir (Hollow Choir) |
| **Hollow Mine** | Pale | caverns | gas clouds | Rotting Dead, Deep Crawler, Gloom Bat | The Foreman Below (Nhaal) |
| **Sandbound Tomb** | Amber | halls of many plans | cave-ins | Bone Thrall, Crypt Warden, Plague Rat | Gorrask the Sunscarred (Sunscarred) |
| **Droning Hive** | Amber | caverns | — | Hive Wasp, Gate Ooze | The Hive Queen (Hollow Choir) |
| **Bandit Den** | Amber | halls of many plans | — | Marauder, Gate Knight | Krask the Bandit Lord (Pale Knight) |
| **Overgrown Ruin** | Amber | caverns | spore clouds | Bog Croaker, Hive Wasp, Gate Ooze | The Thornback (Red Maw) |
| **Rustworks** | Amber | halls of many plans | fire vents | Iron Strider, Seeker Eye, Marauder | The Rust Tyrant (Nhaal) |
| **Ember Forge** | Crimson | islands over lava | fire vents | Ember Fiend, Cinder Drake | Varkath the Red Maw (Red Maw) |
| **Blood Manor** | Crimson | halls of many plans | lights go out | Blood Noble, Gloom Bat, Hollow Cultist | Lady Sanguine (Pale Knight) |
| **Warcamp** | Crimson | caverns | shelling | Gate Brute, Marauder | Ulgrath the Warlord (Sunscarred) |
| **Slime Pits** | Crimson | islands over water | gas clouds | Gate Ooze, Bog Croaker | The Bubbling Chorus (Hollow Choir) |
| **Infested Lab** | Crimson | halls of many plans | live floors | Seeker Eye, Deep Crawler, Iron Strider | Specimen Zero (Nhaal) |
| **Frost Vault** | Violet | halls of many plans | bitter cold | Frost Yeti, Grave Wraith | Hrimgar the Frostborn (Sunscarred) |
| **Starfallen Spire** | Violet | islands over nothing | void rifts | Star Spawn, Seeker Eye | Ilsyne of the Hollow Choir (Hollow Choir) |
| **Drowned Abyss** | Violet | flooded halls | lights go out | Deep Crawler, Gate Ooze, Grave Wraith | The Abyssal Maw (Red Maw) |
| **Shadow Dojo** | Violet | halls of many plans | lights go out | Shade Stalker, Hollow Cultist | Master Kuroha (Pale Knight) |
| **Clockwork Foundry** | Violet | halls of many plans | live floors | Iron Strider, Seeker Eye | The Brass Sovereign (Nhaal) |
| **Cinder Roost** | Black | caverns | fire vents | Cinder Drake, Ember Fiend | Ashwing, the Hoard Wyrm (Red Maw) |
| **Hellfront** | Black | caverns | shelling | Iron Strider, Gate Brute, Marauder | General Rot (Sunscarred) |
| **Sculk Deep** | Black | caverns | lights go out | Deep Crawler, Grave Wraith, Shade Stalker | The Listener Below (Hollow Choir) |
| **Void Citadel** | Black | islands over nothing | void rifts | Star Spawn, Hollow Cultist, Gate Knight | The Unmade Knight (Pale Knight) |
| **Throne Below** | Black | halls of many plans | — | Blood Noble, Gate Knight, Shade Stalker | Nhaal, Who Waits Below (Nhaal) |
| **Forgotten Library** | Pale | halls of many plans | — | Hollow Cultist, Grave Wraith, Gloom Bat | The Last Librarian (Hollow Choir) |
| **Salt Cistern** | Amber | flooded halls | gas clouds | Bog Croaker, Deep Crawler, Gate Ooze | The Brine Mother (Red Maw) |
| **Ashen Cathedral** | Crimson | halls of many plans | fire vents | Hollow Cultist, Ember Fiend, Gate Knight | The Burnt Saint (Pale Knight) |
| **Glass Garden** | Violet | islands over a drop | spore clouds | Hive Wasp, Star Spawn, Shade Stalker | The Gardener of Glass (Sunscarred) |
| **Iron Necropolis** | Black | halls of many plans | live floors | Iron Strider, Seeker Eye, Gate Knight | The Engine That Mourns (Nhaal) |

`/dusk admin gate <player> <kind>` opens one of a given kind (`pale_crypt`, `frost_vault`...).

### Gate beasts

The gates have **beasts of their own**, twenty-two kinds made from free (CC0) models by Kenney and Quaternius, rigged and
animated (they walk, strike, cast and die in their own way; GeckoLib draws them). Each fights its own way, and every trick
shows before it lands:

- **Casters** stop and aim before they let go, along a thin line you can see: the Crypt Warden's grave bolt (wither), the
  Hollow Cultist's curse (weakness, slowness), the Ember Fiend's fire bolt, the Star Spawn's void beam (it lifts you), the
  Seeker Eye's laser (it marks you). Step out of the line or break their sight. Marauders loose a volley of three arrows.
- **Brutes**: the Gate Brute leaps and slams the ground where it lands; the Iron Strider winds up and **charges** in a line,
  and stands stunned if it hits a wall (the time to punish it); the Frost Yeti gathers a ring of frost and **roars**; the
  Cinder Drake draws breath and **breathes fire** in a cone, turning slowly while it does: run round it.
- **Hunters**: Blood Nobles and Shade Stalkers **slip behind you** and strike; Grave Wraiths, Gloom Bats and Blood Nobles
  drink what they take; Gate Knights catch blows from the front on their shields (go round them).
- **Swarms**: Hive Wasps and Plague Rats sting and sicken, Bog Croakers and Deep Crawlers pounce, the Crypt Warden calls up
  its thralls when it is half gone, and a Gate Ooze leaves a poison cloud where it bursts.

Most leave a **trophy** (Ectoplasm, a Warden's Lantern, Noble Blood, a Knight's Crest, an Ember Heart, a Frost Core, a Void
Shard, a Drake Scale...). The TaCZ Tycoon market buys them, and one held in the off hand **tunes a Gate Compass** to the
kinds of gate its beast comes from. Beasts can be bound like any creature, and take a calling by what they are.

Walk into a gate and you are in its **dungeon**: a run of big halls in the gate's own stone, linked by corridors, built
the first time anyone steps through. The System tells you on the way in what the gate is (its rank, the level it is
meant for, how many halls and side rooms), and warns you in red if you are under that level. Your legion comes with you.
Step into a hall and it wakes: its doorways close with bars and its dead come up **in waves** from the far side of the
hall, each place marked on the floor a breath before (TaCZ Tycoon's armed undead among them in the stronger gates). The
bars lift when the last wave is gone. The last hall holds the **master**, with a boss bar; beat it and a chest of spoils
appears, with experience for everyone inside, the master's echo to bind, a **bounty** paid into your TaCZ Tycoon account
(when Tycoon is there), and a way-out gate beside it. The first hall has a way-out gate too.

**Hard, but fair.** Stand in a doorway and the System tells you what is through it (*the gauntlet*, *a sanctuary*,
*archers above*...). The hall before the master's is always a **sanctuary**, and more lie off the way: a campfire, light,
nothing of the gate follows you in, and you heal while you rest. Cleared halls leave a barrel of **spoils**, and some
corridors keep a cache in a niche. A **Return Shard** takes you out of a gate (hold it up for two and a half seconds; a
blow breaks the pull), and the System gives you one, with two Hunter's Draughts, the first time you go through a gate.

**Not every hall is a plain fight.**

- **The lieutenant's hall** (every Crimson, Violet and Black gate, most of the others; never the first hall): a named
  lieutenant (*the Gatewarden*, *the Marrow Knight*...) leads the hall's dead, with three times the health and its own bar.
  It drops a fifth of the gate's experience for everyone in the hall.
- **The shrine** (always in Crimson and up, often in the others): a quiet hall with no fight, a black altar, a soul
  lantern and candles. Use the altar (or crouch beside it, to kneel) for a blessing, once each: **Might** (strength and haste), **Warding** (resistance and
  absorption), **Swiftness**, **Mending** (healed whole) or **Umbra** (refilled).
- **The vault** (half the gates): an ordinary fight, but when its dead are gone a chest of the gate's spoils rises where
  they fell.
- **The Watchers' gallery** (often): stone knights on plinths down both long walls. When the hall wakes they step down,
  and they move only while no one is looking at them, fast and hard-hitting; a look holds one still as a statue (and a
  statue does not strike). Keep your back to a wall and them in front of you, and let the legion break them.
- **The rune hall** (often): runes are set into its floor, and while its fight is on they light under you (and elsewhere)
  every few seconds and burn a moment later. Step off a lit rune. The gate's own dead are not touched by them.
- **The gauntlet**: no dead at all, only blades. Rows two wide sweep across the hall by turns (the dark rows, then the bare
  ones), each lit a second before it strikes. Keep to the unlit rows until the timer runs out (20 s, longer in deeper gates).
- **A hall to hold**: a lodestone in the middle and a ring of sandbags. The dead come in from the edges every seven
  seconds until the bars lift (40 s and up); what is left then crumbles.
- **Archers above**: walkways along both long walls with ladders up, archers and gunners on them, and low walls on the
  floor for cover. Use the cover, or climb up to them.
- **The seals**: four pillars with lamps. Watch them light in an order, then step on the glowing stones in front of them
  in that order. A wrong step puts them out, calls up some of the gate's dead, and shows the order again. Breaking the
  seals leaves a chest, not a barrel.
- **The pyre**: a black hearth with a fire in the middle. Wave after wave the dead make for the fire, and every one that
  reaches it burns it lower. Keep it alight until the timer runs out (longer in higher gates) and a chest is yours; let
  it go out and the spoils are lost and one more wave comes.
- **The mirror hall**: a floor of crying obsidian and tinted glass. The gate makes **reflections of your own legion**:
  copies of the kinds of shadow you have out, glowing, fighting for the gate.
- **The lightless hall**: pitch dark, and its dead are unseen until they are close. Four braziers stand in it; stand at
  one for two seconds to kindle it. Light all four and the dark lifts.

**The gate's dead are not all alike.** Now and then (more often in higher gates) one rises with a role: a
**Shieldbearer** (a shield in front: strike it from the side or behind), a **Gate Priest** (keeps back, heals and
strengthens the others: kill it first), an **Ashbound** (runs at you and bursts) or a **Lurker** (unseen until it is close).

**Side rooms.** Short corridors off the way lead to **treasure rooms** (two or three chests; one in three is guarded and
wakes like a hall) and more sanctuaries: two more side rooms in a Pale gate, six in a Black.

**Mana stones.** The gate's dead often drop a **mana stone** of the gate's rank: **E** from Pale gates, **D** Amber,
**C** Crimson, **B** Violet, **A** Black (a lieutenant leaves two or three, the master three and up). The **S-rank stone**
comes only from the masters of Black gates (and one Violet master in five). Hold use on a stone to draw its mana in:
Umbra and experience, from 12 for an E stone to 3,000 for an S. With TaCZ Tycoon they are worth money too: the market
buys them ($25 for an E up to $1,600 for an A, $6,000 for an S), traders put in orders for them, and Tycoon's armed dead
outside the gates now and then carry an E, D or C stone (more often the big ones). Four B and four A stones round a scrap
of netherite make a **Legendary Core**. D stones and iron make armour plates. By hand: an E stone, a glass bottle and a
glistering melon make a **Hunter's Draught** (four hearts back at once, more over a few seconds, a little shield);
amethyst round a D stone makes a **Return Shard**; E stones round a compass make a **Gate Compass**, which shows the
nearest open gate, its rank, its level and the way.

**Mana crystals.** Clusters of mana crystal grow out of every gate's walls, floors (along the walls, never on a trial
hall's floor) and roofs: a few in a Pale gate, many in a Black one, more in the master's hall; the Lightless hall has none. They are the one thing in a dungeon a pickaxe can take (two to four crystals,
more with Fortune; Silk Touch takes the cluster whole). The gate's dead drop a crystal now and then, a lieutenant two to
four, a master many. A crystal used in the hand gives a little Umbra; it burns for 12 items' worth in a furnace or a Tycoon
generator, and nine make a glowing **Block of Mana Crystal**.

| Made from stones and crystals | |
|---|---|
| **Mana Elixir** | A glass bottle, three crystals and a D stone: fills your Umbra, Regeneration II and Resistance for a few seconds; your shadows within 24 blocks drink with you |
| **Rune of Insight** | Four C stones and four crystals round smooth stone: hold use to break it for a free stat point |
| **Rune of Ascension** | An S stone, four A stones and four crystal blocks: three free stat points, and your Umbra filled |
| **Crystal Dagger** | A crystal on an E stone on a stick: quick (iron-grade), +3 damage to what comes out of the gates |
| **Hunter's Blade** | A crystal block on a B stone: diamond-grade, +5 against gate creatures |
| **Sovereign Blade** | An S stone in three crystal blocks on a blaze rod: beyond netherite, +8 against gate creatures, will not burn |
| With TaCZ Tycoon | **Mana Grenades** (Tycoon's grenade recipe and Cartridge Loader, with a crystal; the burst mends your shadows), **Gatebane** books for guns (+20% a level against gate creatures, from the Arms Fabricator), optic lenses from crystals and glass, Overclock and Efficiency chips from B and D stones, two Legendary Cores from an S stone |

**With TaCZ Tycoon** the two mods are one economy:

| | |
|---|---|
| Gate bounties | Every master pays $250 (Pale), $700, $2,000, $5,000 or $12,000 (Black) into your account; a lieutenant a fifth of that. Gilded gates pay half again; the Bounty License adds its 50% |
| Mana stones and crystals | Sell at the market, fill traders' orders, craft Legendary Cores, armour plates, chips, lenses, Mana Grenades and Gatebane books; crystals fuel the generators |
| The shop | A **Hunter Supplies** tab: Hunter's Draughts, Return Shards, Gate Compasses, Umbra Draughts |
| Spoils | Gate chests and barrels hold Tycoon cash bundles and bricks, grenades, armour plates, receivers, Legendary Cores in the deepest gates, and Tycoon ammunition |
| The quest book | A chapter, *The Hunter's Path*: awakening, the first gate, cores, every gate colour, every hunter rank, a gate-forged Legendary Core, each with a cash or kit reward |
| The gates' dead | Tycoon's armed undead come up in the stronger gates, and archers' walkways take its gunners |

Fight halls are dressed now: pilasters and beams, a border to the floor, and a grid of pillars, heaps of fallen stone or a
pair of braziers. The master waits in a **round arena** with a ring of pillars, braziers by the wall and a throne across
from the door.

**Omens.** Most gates carry none or one, some two; they show on the opening banner, on the HUD (a coloured diamond each)
and in `/dusk gates`:

| Omen | What it means |
|---|---|
| **Frenzied** | Its dead move a quarter faster and hit a fifth harder |
| **Ironclad** | Its dead wear the gate's stone: +8 armour, +3 toughness |
| **Swarming** | Half as many again in every hall, each a quarter weaker |
| **Dreadful** | Its master is half as strong again and brings two more |
| **Gilded** | Half as much experience again, and a second chest of spoils by the master's |

**Gate Sigils.** Every master's chest (and every vault) holds a **Gate Sigil** in the gate's colour. Use it on one of your
shadows and it drinks the gate's strength: kills toward its next rank, 15 for a Pale sigil, 40 Amber, 100 Crimson, 200
Violet, 400 Black (a Dread has nothing left to gain). Mana stones feed a shadow the same way (2 kills for an E stone, 5 D,
12 C, 25 B, 50 A, 150 S), and a mana crystal crushed over a wounded shadow mends a third of its health.

**The legion is tempered in the gates.** When a gate's master falls, every shadow you have out comes away with kills
toward its next rank: 2 for a Pale gate, 4 Amber, 6 Crimson, 8 Violet, 10 Black.

**The gate record.** The first time you clear each of the thirty kinds of gate, the System records it ("7 of 30
kinds of gate cleared") and the clear's experience counts twice. Five, ten and twenty-five kinds are advancements,
with rewards in the quest book (a sigil, Runes, an S-rank stone and cash).

**Gates and the horde (with TaCZ Tycoon).** No gate opens on its own on a horde day, during a wave or during the final
siege (the same rule Tycoon's world events keep). On a horde day every open gate seals at dusk: a minute before, the
System warns everyone, and when it seals, whoever is still inside is set down beside it, so the horde finds every hunter
outside (`sealForHorde`). On a horde day the gate HUD counts down to the seal.

**A gate never breaks.** Nothing in a dungeon ever comes out: not through the gate, not any other way. When a gate's time is
up (30 minutes, or 3 minutes after its master falls) it closes quietly; anyone still inside is set down beside where it
stood. A dungeon's walls cannot be broken, built on, flooded or blown open. Leave a dungeon empty for 30 seconds and the
half-fought halls settle and wait to be tried again.

## Masters: fights to learn

Every gate's master is one of Dusk Legion's own creatures, with its own model and animations, and is fought like the boss
of a souls game rather than shot down:

- **Every blow shows on the ground first**: a circle, a cone, a line, a ring racing outward (jump it) or a ring with a safe
  middle. The mark fills as the blow winds up and flashes white when it lands. Step out of it in time.
- **Dash** (**Left Alt**, 8 Umbra): a quick step the way you are moving (back, if you are not), and for a moment no blow
  lands on you. Dash *through* a swing rather than away from it.
- **Poise**: after each move the master stands open for a moment. Hit it then and its poise breaks: it staggers to a knee
  and takes a third more damage.
- **Phase two**: below half its health a master rages (it cannot be hurt while it roars, and the roar throws you back),
  then fights with new moves.

| Master | Its moves | In phase two |
|---|---|---|
| **The Pale Knight** | Cleave (a cone in front), Slam (a circle around it), Lunge (a line from far off), **Riposte** (it raises its guard: strike it then and it counters hard; wait it out) | Leap (a circle where you stand), Soul Ring (two rings to jump), a three-strike combo, **Cross** (four lines of soul fire, then the diagonals); soul fire, and faster |
| **The Sunscarred** | Smash, Sweep (a wide arc), Hurl (a boulder where you stand), Quake (three racing rings), **Seize** (it grabs whoever is close and flings them) | Fissures (lines of fire across the floor), Charge (a long line), **Meteors** (falling stones on you and all about) |
| **The Hollow Choir** | Bolts (a fan of slow orbs you can shoot down), Beams (three lines), Blink (it moves), Hymn (circles under you and all over), **Canon** (two beams that sweep round it) | Silence (everything but its feet), two wraiths, **Dirge** (a circle follows each of you, then bursts) |
| **The Red Maw** | Bite (a cone), Pounce (a line and where it lands), Tail (a circle all round it), Charge (a long line), **Feint** (it starts a pounce, stops, and its tail sweeps) | Howl (geysers of blood under you and all over), Frenzy (three pounces, each aimed afresh), **Zigzag** (three dashes, each turned) |
| **Nhaal** (three phases) | Sweep (a wide cone), Impale (black spikes up a long line, one after another), Grasp (a circle where you stand: it drags you in) | At two thirds: Blink (behind you, then a cut), his knights, Starfall, **Decree** (it pulls everyone in, then blasts). At one third: Eclipse (only close about him is safe), Nova (three rings to jump), **Thorns** (the floor is a checkerboard of spikes in three waves) |

A master's echo can still be bound; as your shadow it keeps its moves (without the marks).

## The System

A blue window of the **System** tells you what happens to you: a level gained, a skill acquired, a rank risen, a quest, a
warning. Your **hunter rank** rises with your level: **E**, then **D** at 10, **C** at 20, **B** at 35, **A** at 50 and **S**
at 70; it shows beside your title on the HUD. Gates carry ranks too (Pale E, Amber D, Crimson C, Violet B, Black A).

From level 2 the System hands you **three daily quests** every in-game day, drawn from **131** (all listed in
[QUESTS.md](QUESTS.md)): a *Minor*, a *Standard* and a *Major* one, each from a different kind of work: the hunt, the
legion, the gates, gathering, exploration, craft and life, the war (with TaCZ Tycoon) and trials. They are picked for
the moment: a desert brings husk hunts, the sea the drowned and swimming, a storm the rain trials, the evening night
hunts, the Nether its own, a Tycoon horde day *Hold the Line*; newly reached quests come up more; the same quest does not
come back for a few days; and only quests you can do are offered (the Nether visited, an elytra owned, Tycoon or TaCZ
there). Counts grow with your level and the Major asks the most. They count anything from kills (with conditions: at
night, in the rain, with a bow, a gun or explosives, from far away or point blank, from the high ground, below Y 0, on
fire, at low health, by your own hand or by your shadows), raised shadows, Bond Arts, skills, dashes and Umbra spent, to
gates cleared, crystals mined, stones drunk, ores, logs and crops, fish, crafting, smelting, breeding, trading, brewing,
eating, building and sleeping, metres on foot, by boat, mount, elytra or Tycoon vehicle, new chunks, biomes, depths and
heights, and Tycoon cash earned. Follow them on the **Quests** tab of the Legion screen (J); progress shows on the action
bar as it counts. Each pays experience and a reward (mana stones of your rank, crystals, Mana Elixirs, a Gate Sigil,
supplies, or Tycoon cash: $100 a Standard quest at rank E, more at higher ranks, `questCash`); all three in a day pay a
stat point, and every seventh full day one more. **There is no penalty**: quests you leave are simply replaced the next
day.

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
| **Arise** | 35 | 60 | 180 s | Every shadow of your legion that is not re-forming rises round you for 30 s, past the field limit |
| **Umbral Surge** | 40 | 45 | 45 s | Your shadows within 48 blocks heal half their health and get strength, speed and resistance for 10 s |
| **Grave Tide** | 45 | 50 | 30 s | Hands of ash break the ground in a line 16 blocks the way you look: every hostile they reach takes 6 damage (+0.25 per Might) and is held fast for 3 s (longer with Dominion) |
| **Eclipse** | 55 | 70 | 120 s | A dead sun over you for 12 s: your shadows within 24 blocks get strength and regeneration; hostiles within 16 blocks are weakened and glow through walls |

A new art is announced with a banner and goes into the first empty slot. The bar shows each art's cooldown, dims the ones
you lack the Umbra for, and says why a press did nothing.

## Commands

`/dusk stats`, `/dusk gates`, `/dusk stance <lurk|escort|hunt|guard|stand_down>`; admins: `/dusk admin stance <player> <stance>`,
`/dusk admin gate <player> <pale|amber|crimson|violet|black>` (opens one in front of them), `/dusk admin closegate <id>`,
`/dusk admin gate <player> <colour> <omens>` (omens as a number: 1 Frenzied, 2 Ironclad, 4 Swarming, 8 Dreadful, 16 Gilded, added up),
`/dusk admin hall <player> <n|master|lieutenant|shrine|vault|watchers|runes|sanctuary|treasure|gauntlet|hold|balcony|seals>` (to a hall of the dungeon they are in),
`/dusk admin boss <player> <pale_knight|sunscarred|hollow_choir|red_maw|nhaal>` (one stands up in front of them),
`/dusk admin legion <player> <summon|dismiss>`,
`/dusk admin bossmove <player> <move>` (the nearest boss uses that move; 60 staggers it), `/dusk admin quest <player> <finish|expire>`,
`/dusk admin arise <player>`, `/dusk admin level|xp <player> <n>`, `/dusk admin echo <mob> <player>`,
`/dusk admin raise <mob> <owner uuid>`, `/dusk admin umbra <player>`.

## Settings

`config/dusklegion-common.toml` (server): `xpRate`, `levelCap`, `pointsPerLevel`, `bindUnlockLevel`, `echoSeconds`,
`bindChanceScale`, `restSeconds`, `shadowsHurtPlayers`, `shadowExplosionsBreakBlocks`, `unbindable` (mob ids),
`bossMinLevel`, `maxField` and `undeadScent` (the zombie's gift: off makes the dead notice you from 16 blocks); under
`[system]`: `dailyQuest` and `questCash`; under `[gates]`: `gates` (off: only the admin command opens them), `gateChance`, `gateMinutes` and `maxGates`.

`config/dusklegion-client.toml`: `hud` (the level and Umbra bars), `hudCorner`, `hudX` and `hudY` (move the bars clear of
another mod's display), `shadowEyes` (ember eyes and ash, off for slow machines with a big legion) and `whispers`.

Shadows are drawn with their own shader. With an Oculus/Iris shader pack switched on they fall back to a dark tint.
