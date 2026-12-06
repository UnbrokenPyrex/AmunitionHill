// Ammunition Hill - Last Stand: hide the tools that cannot be crafted (only Tinkers' Construct tools exist).
JEIEvents.hideItems(event => {
  event.hide(/^(?!tconstruct:)[\w.-]+:[\w/.-]*_(pickaxe|axe|shovel|hoe|sword|paxel|mattock)$/)
  event.hide(/^(?!tconstruct:)[\w.-]+:(pickaxe|axe|shovel|hoe|sword|paxel)_[\w.-]+$/)
})
