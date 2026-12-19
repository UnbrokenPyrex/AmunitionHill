#!/usr/bin/env bash
# Puts a deliberately broken Mekanism recipe into a world's datapacks: its ingredient is an empty tag, which
# clients cannot read back ("ItemStackIngredients cannot be created using the empty ingredient"). Without the
# recipe sync guard every joining player gets "Connection Lost"; with it the recipe is left out and named in the log.
set -euo pipefail
d="$1/datapacks/ci_broken_recipe"
mkdir -p "$d/data/tacztycoon_ci/tags/items" "$d/data/tacztycoon_ci/recipes"
printf '{"pack":{"pack_format":15,"description":"CI: one unreadable recipe"}}\n' > "$d/pack.mcmeta"
printf '{"values":[]}\n' > "$d/data/tacztycoon_ci/tags/items/nothing.json"
printf '{"conditions":[{"type":"forge:mod_loaded","modid":"mekanism"}],"type":"mekanism:crushing","input":{"ingredient":{"tag":"tacztycoon_ci:nothing"}},"output":{"item":"minecraft:stone"}}\n' \
  > "$d/data/tacztycoon_ci/recipes/empty_tag_crushing.json"
echo "broken test recipe placed in $d"
