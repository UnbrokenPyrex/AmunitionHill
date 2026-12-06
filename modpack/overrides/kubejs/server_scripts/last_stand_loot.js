// Ammunition Hill - Last Stand: no ready-made tools in chests, on mobs' loot tables or from fishing.
// Every tool is built with Tinkers' Construct.

if (Platform.isLoaded('lootjs')) {
  LootJS.modifiers(event => {
    event
      .addLootTypeModifier([LootType.CHEST, LootType.ENTITY, LootType.FISHING, LootType.GIFT, LootType.PIGLIN_BARTER])
      .removeLoot(ItemFilter.SWORD)
      .removeLoot(ItemFilter.PICKAXE)
      .removeLoot(ItemFilter.AXE)
      .removeLoot(ItemFilter.SHOVEL)
      .removeLoot(ItemFilter.HOE)
    console.info('[Last Stand] tools removed from loot')
  })
}
