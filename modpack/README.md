# Ammunition Hill (modpack)

A military survival modpack for Minecraft 1.20.1 (Forge), built around **TaCZ Tycoon**. Build your guns on Create and
Mekanism production lines, sell them through orders, companies and the player market, and hold your base against armed
undead hordes with Sentry Turrets, SecurityCraft defences, Create Big Cannons, guards, aircraft and boats.

About 250 mods. The full list with versions is in `MODLIST.md` next to each release.

## What is in it

- **Guns and the business**: Timeless and Classics Zero with TaCZ Tycoon (machines, blueprints, orders, companies,
  market, turrets, hordes, the Tycoon Tablet).
- **Tech**: Create and its addons (Crafts & Additions, Big Cannons, Steam 'n' Rails, Connected, New Age, Slice & Dice,
  Enchantment Industry, Copycats+, Jetpack...), Mekanism with Generators, Tools and Additions, Applied Energistics 2,
  Powah, Pipez, Immersive Engineering, PneumaticCraft, Sophisticated Backpacks and Storage, Functional Storage.
- **More tech**: Mystical Agriculture (with AgrAdditions), Industrial Foregoing, Ender IO, Cyclic, Integrated Dynamics,
  CC: Tweaked computers with Advanced Peripherals, ExtendedAE and Applied Flux, Modular Routers, Tom's Storage, Solar
  Flux, Ad Astra (rockets and other planets), Mekanism Weapons, Hostile Neural Networks, Iron Jetpacks, Iron Furnaces, and
  more Create: Diesel Generators, Vintage Improvements, Dreams & Desires, Sifting, Mechanical Extruder, Bells & Whistles.
- **Digging**: QuarryPlus quarries, Create Ore Excavation drills, the Immersive Engineering Excavator, the Mekanism
  Digital Miner, Just Hammers (3x3 and 5x5 mining tools) and Vein Mining.
- **Military**: Immersive Aircraft, Small Ships, SecurityCraft, Guard Villagers, Villager Recruits, Immersive Armors,
  ParCool, First Aid, Simple Voice Chat.
- **Survival**: Serene Seasons, Corpse, Carry On, Lootr, Farmer's Delight and
  friends, Alex's Mobs, Mowzie's Mobs, Born in Chaos and more monsters.
- **World**: Terralith, Tectonic, Biomes O' Plenty, YUNG's structures, Towns and Towers, When Dungeons Arise, ChoiceTheorem's
  villages, Dungeons and Taverns and more.
- **Building**: Supplementaries, Handcrafted, Macaw's, Rechiseled, FramedBlocks and more.
- **Quality of life**: JEI, Jade, Waystones, Xaero's maps, Open Parties and Claims (claims and chunk loading for teams),
  Inventory Profiles Next, FallingTree, Chunky.
- **Looks and speed**: Embeddium, Oculus (shaders, with Complementary Reimagined included), Entity Culling,
  ImmediatelyFast, ModernFix, FerriteCore, Sound Physics.

## Playing (client)

You need a launcher that installs Modrinth packs: the **Modrinth App**, **Prism Launcher** or **ATLauncher**.

1. Download `Ammunition-Hill-<version>.mrpack` from the release.
2. Modrinth App: *Add instance → From file*. Prism Launcher: *Add Instance → Import → choose the file*.
   ATLauncher: *Instances → Import*.
3. Give the game **8 GB of memory** (6 GB at the very least): in Prism *Edit → Settings → Java*, in the Modrinth App
   *Instance settings → Java and memory*. Java 17 is used for 1.20.1 (the launchers install it for you).
4. Start it. The first start takes a few minutes.

Shaders are off by default. Turn them on in *Options → Video Settings → Shader Packs* and pick Complementary Reimagined.

## Hosting a server

Download `Ammunition-Hill-Server-<version>.zip`, unzip it, then read `README-SERVER.txt` inside. In short:
install Java 17, run `install-server.bat` (Windows) or `./install-server.sh` (Linux/macOS) to install Forge and download
the server mods, then start it with `run.bat` / `./run.sh`. Open port 25565 TCP (game) and 24454 UDP (voice chat).

## How the pack is made

- `mods.txt` is the list: one Modrinth project per line, grouped by section. `build_pack.py` finds each mod's newest
  Forge 1.20.1 build on Modrinth and adds every library the mods need, then writes the `.mrpack`, the server pack and
  `MODLIST.md`. No third-party jar is stored in this repository: the pack only points at Modrinth's downloads, and the
  launcher (or the server install script) downloads and checks them.
- Every change is tested in GitHub Actions: the server pack is installed with its own install script and started, and a
  real game client with every client mod joins it, places blocks from the big mods and takes screenshots
  (on the `modpack-screens` branch).
- Default configs that ship with the pack go in `overrides/config/`.
