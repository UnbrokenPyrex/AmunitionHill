// Ammunition Hill - Last Stand: progression gates.
// Quarries dig out whole chunks, so they are a mid-game reward: QuarryPlus machines need Mekanism steel instead of iron
// and Create brass instead of gold.

ServerEvents.recipes(event => {
  const swaps = [
    ['minecraft:iron_ingot', '#forge:ingots/steel'],
    ['#forge:ingots/iron', '#forge:ingots/steel'],
    ['minecraft:gold_ingot', '#forge:ingots/brass'],
    ['#forge:ingots/gold', '#forge:ingots/brass']
  ]
  swaps.forEach(swap => event.replaceInput({ mod: 'quarryplus' }, swap[0], swap[1]))
  console.info('[Last Stand] quarries need steel and brass')
})
