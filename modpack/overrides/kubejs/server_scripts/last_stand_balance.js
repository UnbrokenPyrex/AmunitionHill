// Ammunition Hill - Last Stand: progression gates.
// Quarries dig out whole chunks, so they are a mid-game reward: QuarryPlus machines need Mekanism steel instead of iron
// and Create brass instead of gold.

ServerEvents.recipes(event => {
  const swaps = [
    ['minecraft:iron_ingot', 'mekanism:ingot_steel'],
    ['#forge:ingots/iron', 'mekanism:ingot_steel'],
    ['minecraft:gold_ingot', 'create:brass_ingot'],
    ['#forge:ingots/gold', 'create:brass_ingot']
  ]
  swaps.forEach(swap => event.replaceInput({ mod: 'quarryplus' }, swap[0], swap[1]))
  console.info('[Last Stand] quarries need steel and brass')
})
