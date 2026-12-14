// Ammunition Hill - Last Stand: making the mods work together (no mod removed).
// Almost Unified merges the metals of every mod into one item each (config/almostunified/unify.json); this script fixes what
// that leaves: recipes that became shortcuts once the metals were merged, and the Evac Beacon of Operation Last Stand,
// which is built from the best of every production line.

ServerEvents.recipes(event => {
  // Alex's Caves' uranium recipes take the same inputs as Immersive Engineering's once the metals are merged, and would turn
  // nine raw uranium straight into a block of ingots (skipping the smelting). IE's versions stay.
  ;['alexscaves:block_of_uranium', 'alexscaves:uranium_from_block', 'alexscaves:uranium_from_shard'].forEach(id => event.remove({ id: id }))

  // Operation Last Stand: the Evac Beacon needs the top of every line, not just the TaCZ Tycoon parts
  event.remove({ output: 'tacztycoon:evac_beacon' })
  event.shaped('tacztycoon:evac_beacon', ['MAI', 'PER', 'WFX'], {
    M: 'mekanism:ultimate_control_circuit',
    A: 'ae2:cell_component_64k',
    I: 'immersiveengineering:component_electronic_adv',
    P: 'create:precision_mechanism',
    E: 'tacztycoon:evac_codes',
    R: 'bigreactors:basic_reactorcontroller',
    W: 'powah:capacitor_niotic',
    F: 'tacztycoon:fire_control_computer',
    X: 'minecraft:beacon'
  }).id('last_stand:evac_beacon')
  console.info('[Last Stand] mods fitted together: merged-metal shortcuts removed, Evac Beacon from every production line')
})
