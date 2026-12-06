@PACK@ - dedicated server
==============================

1. Install Java 17 (https://adoptium.net/temurin/releases/?version=17).
2. Unzip this folder where the server should live.
3. Windows: double-click install-server.bat.   Linux / macOS: ./install-server.sh
   This installs Forge (@FORGE@) and downloads the server's mods from Modrinth (a few minutes the first time),
   and asks you to accept the Minecraft EULA.
4. Start the server: run.bat (Windows) or ./run.sh (Linux / macOS). The first start takes a few minutes.
   Memory is set in user_jvm_args.txt (10 GB by default; 12 GB for a busy server).

Last Stand is hardcore: server.properties comes with hardcore=true and difficulty=hard, so a player who dies can only
spectate. Keep it that way, or the TaCZ Tycoon config (config/tacztycoon-common.toml, hardcore.forceHardcore) still
locks the difficulty to Hard and turns dead players into spectators.

Ports to open on your router for friends outside your network:
  25565 TCP  (Minecraft)
  24454 UDP  (Simple Voice Chat)

Everyone joining needs the same version of the Ammunition Hill pack in their launcher.

Updating: unzip the new server pack over this folder (keep your world, server.properties and configs if you
changed them) and run the install script again: it downloads only what changed and removes old mods.

TaCZ Tycoon admin commands: /tycoon admin ...   Pre-generate the world: /chunky radius 2000 then /chunky start
