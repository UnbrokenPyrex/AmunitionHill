// Ammunition Hill - Last Stand
// 1. Only Tinkers' Construct tools: every other pickaxe, axe, shovel, hoe and sword recipe is removed.
// 2. New players get the quest book and a Field Radio (world events).

const LAST_STAND_TOOL_TAGS = ['minecraft:pickaxes', 'minecraft:axes', 'minecraft:shovels', 'minecraft:hoes', 'minecraft:swords']
const LAST_STAND_TOOL_IDS = [
  /^(?!tconstruct:)[\w.-]+:[\w/.-]*_(pickaxe|axe|shovel|hoe|sword|paxel|mattock)$/,
  /^(?!tconstruct:)[\w.-]+:(pickaxe|axe|shovel|hoe|sword|paxel)_[\w.-]+$/
]

ServerEvents.recipes(event => {
  LAST_STAND_TOOL_TAGS.forEach(tag => event.remove({ output: '#' + tag, not: { mod: 'tconstruct' } }))
  LAST_STAND_TOOL_IDS.forEach(pattern => event.remove({ output: pattern, not: { mod: 'tconstruct' } }))
  console.info('[Last Stand] removed the recipes of every tool that is not from Tinkers\' Construct')
})

PlayerEvents.loggedIn(event => {
  const player = event.player
  if (player.persistentData.getBoolean('last_stand_welcome')) return
  player.persistentData.putBoolean('last_stand_welcome', true)
  player.give('tacztycoon:quest_log')
  player.give('tacztycoon:field_radio')
  player.tell(Text.red('Ammunition Hill - Last Stand: the dead are armed and they come in hordes. Press U to open the quest book.'))
  console.info('[Last Stand] gave ' + player.username + ' the quest book')
})
