#!/usr/bin/env bash
# @PACK@ server: installs Forge @FORGE@ and downloads the pack's server mods from Modrinth (checked by SHA-1).
# Needs Java 17 and curl. Run it again after updating the pack: it only downloads what changed.
set -euo pipefail
cd "$(dirname "$0")"
FORGE="@FORGE@"

command -v java >/dev/null || { echo "Java 17 is needed (https://adoptium.net/temurin/releases/?version=17)"; exit 1; }
command -v curl >/dev/null || { echo "curl is needed"; exit 1; }
sha1() { if command -v sha1sum >/dev/null; then sha1sum "$1" | cut -d' ' -f1; else shasum -a 1 "$1" | cut -d' ' -f1; fi; }

if [ ! -f "libraries/net/minecraftforge/forge/$FORGE/unix_args.txt" ]; then
  echo "Installing Forge $FORGE..."
  curl -fL --retry 3 -o forge-installer.jar "https://maven.minecraftforge.net/net/minecraftforge/forge/$FORGE/forge-$FORGE-installer.jar"
  cp user_jvm_args.txt .jvm_args.keep 2>/dev/null || true
  java -jar forge-installer.jar --installServer > forge-install.log 2>&1 || { tail -n 30 forge-install.log; exit 1; }
  [ -f .jvm_args.keep ] && mv .jvm_args.keep user_jvm_args.txt
  rm -f forge-installer.jar forge-installer.jar.log
fi

mkdir -p mods
total=$(grep -c . server-mods.tsv)
n=0
while IFS=$'\t' read -r file hash url; do
  [ -z "$file" ] && continue
  n=$((n + 1))
  if [ -f "mods/$file" ] && [ "$(sha1 "mods/$file")" = "$hash" ]; then continue; fi
  echo "[$n/$total] $file"
  curl -gfsSL --retry 3 -o "mods/$file" "$url"
  [ "$(sha1 "mods/$file")" = "$hash" ] || { echo "Download of $file is damaged, run the script again"; rm -f "mods/$file"; exit 1; }
done < server-mods.tsv

# drop mods left over from an older version of the pack (anything not in the list, except the pack's own TaCZ Tycoon and Dusk Legion)
for f in mods/*.jar; do
  name=$(basename "$f")
  case "$name" in tacztycoon-*|dusklegion-*) continue ;; esac
  # mods that came inside this pack (not on Modrinth) are listed in bundled-mods.txt
  [ -f bundled-mods.txt ] && grep -qxF "$name" bundled-mods.txt && continue
  # awk reads the whole list itself (a cut | grep -q pipe can break early and, with pipefail, drop a good mod)
  awk -F'\t' -v n="$name" '$1 == n { found = 1 } END { exit !found }' server-mods.tsv || { echo "removing old $name"; rm -f "$f"; }
done
ls mods/tacztycoon-*.jar >/dev/null 2>&1 && [ "$(ls mods/tacztycoon-*.jar | wc -l)" -gt 1 ] && echo "Note: more than one tacztycoon jar in mods/, keep only the newest"
ls mods/dusklegion-*.jar >/dev/null 2>&1 && [ "$(ls mods/dusklegion-*.jar | wc -l)" -gt 1 ] && echo "Note: more than one dusklegion jar in mods/, keep only the newest"

if ! grep -q "eula=true" eula.txt 2>/dev/null; then
  if [ "${ACCEPT_EULA:-}" = "yes" ]; then answer=y; else
    read -r -p "Do you accept the Minecraft EULA (https://aka.ms/MinecraftEULA)? [y/N] " answer; fi
  if [ "$answer" = "y" ] || [ "$answer" = "Y" ]; then echo "eula=true" > eula.txt; else echo "eula=false" > eula.txt; fi
fi
echo
echo "Ready: @MODS@ mods. Start the server with ./run.sh (memory: user_jvm_args.txt)."
