"""Every creature's nature as a shadow: a fighting art, a gift for life outside the fight, and a temper (how it carries
itself when there is nothing to fight).

Writes src/main/resources/dusklegion/natures.json (read by the mod on both sides) and merges the names and descriptions
into assets/dusklegion/lang/en_us.json.

Arts and gifts are built from a set of building blocks the Java side implements (nature/Arts.java, nature/Gifts.java);
each creature picks one of each, with its own numbers, name and words. Creatures from mods not listed here get an
archetype nature chosen from what they are (undead, arthropod, flying, aquatic, a beast, a boss...).
"""
import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, '..', 'src', 'main', 'resources')
LANG = os.path.join(RES, 'assets', 'dusklegion', 'lang', 'en_us.json')
OUT = os.path.join(RES, 'dusklegion', 'natures.json')

# ------------------------------------------------------------------------------------------ building-block wording
# Used when a creature has no words of its own (the modded ones). {n}, {r}, {mob} fill from the parameters.
ART_WORDS = {
    'lunge': 'Leaps at its foe and strikes hard.',
    'pounce': 'Pounces on its foe and pins it in place.',
    'charge': 'Charges through its foes, flinging them aside.',
    'stomp': 'Slams the ground, hurling up every foe around it.',
    'toss': 'Flings its foe high into the air.',
    'ram': 'Rams its foe off its feet and far away.',
    'venom': 'A poisoned bite.',
    'wither': 'Strikes with withering ash.',
    'snare': 'Snares its foe so it can barely move.',
    'grasp': 'Ashen hands rise from the ground and hold its foe fast.',
    'volley': 'Looses a volley of {n} bolts.',
    'spit': 'Spits a burst of searing ash.',
    'ember': 'Hurls a spray of embers that set foes alight.',
    'frost': 'A freezing blast that slows its foe to a crawl.',
    'blast': 'A blast of shadow-fire that breaks no blocks.',
    'grenade': 'Lobs a charge that bursts among its foes (no blocks broken).',
    'blink': 'Steps through the dark behind its foe and strikes twice.',
    'howl': 'Rallies you and your shadows: strength and speed for a while.',
    'roar': 'A roar that throws foes back and leaves them dazed.',
    'taunt': 'Draws every foe around onto itself and hardens against them.',
    'ink': 'Bursts into a cloud that blinds every foe close by.',
    'sonic': 'A shockwave that tears through armour and walls.',
    'beam': 'Locks a beam onto its foe, then burns through it.',
    'fangs': 'Calls a row of ashen fangs up from the ground.',
    'levitate': 'A bolt that lifts its foe helplessly into the air.',
    'drain': 'Bites deep and feeds the stolen life to you.',
    'hex': 'Splashes a hex that poisons, weakens and slows.',
    'spores': 'Bursts into choking spores that sap the strength of foes.',
    'mend': 'Mends the wounds of you and your shadows nearby.',
    'shell': 'Wraps you in a guarding shell when you are in danger.',
    'tongue': 'Drags its foe in, and swallows small ones whole.',
    'dive': 'Rises, then dives onto its foe like a falling star.',
    'skulls': 'Fires a storm of withering skulls.',
    'breath': 'Breathes a lingering cloud of dragon fire.',
    'frenzy': 'A frenzy of blows too fast to follow.',
    'quake': 'Splits the earth in a line toward its foes.',
    'puff': 'Bristles into a cloud of poison spines.',
    'kick': 'A kick that sends its foe flying.',
    'peck': 'Quick strikes at the eyes that blind.',
    'scare': 'A terrible cry: foes nearby break and flee.',
    'gore': 'Gores its foe, leaving it bleeding.',
    'trident': 'Hurls an ashen trident.',
    'mirror': 'Vanishes into mirror images, leaving foes blinded.',
    'swarm': 'Calls {n} tiny ash {mobs} to fight for a while.',
    'rebirth': 'Bursts into shadow-fire (no blocks broken) and re-forms moments later.',
    'suppress': 'Rakes the area with fire: foes there are slowed and weakened.',
    'chain': 'Lightning that leaps between up to {n} foes.',
}

GIFT_WORDS = {
    'milk': 'Fill a bucket from it, or touch it to be cleansed of every harmful effect.',
    'stew': 'Hold out a bowl for stew, or touch it to be cleansed of every harmful effect.',
    'shear': 'Touch it for wool of its colour (every 5 minutes).',
    'pack': 'Carries 27 slots of your things, wherever it is. Touch it, or use the Legion screen.',
    'ender': 'Opens your ender chest anywhere. Endermen stop minding your gaze.',
    'trade': 'Still trades as it did in life. Touch it to trade.',
    'barter': 'Touch it holding gold ingots: it barters one for you. Piglins leave you be.',
    'brew': 'Touch it for a helpful potion (every 5 minutes).',
    'smelt': 'Touch it holding something that smelts: the whole stack is done at once.',
    'mount': 'Touch it to ride it.',
    'fetch': 'Brings you every dropped item within {r} blocks.',
    'forage': 'Every few minutes it brings you something it found.',
    'trickle': 'Brings you {item} every {every} seconds (up to {max}).',
    'aura': '{effects} while it is with you, even waiting in your shadow.',
    'immune': '{effects} cannot touch you while it is with you.',
    'sense': 'Hostiles within {r} blocks glow for you every few seconds, and it tells you where they are.',
    'lookout': 'Warns you when hostiles close in, and says where they are.',
    'ward': 'Creepers and phantoms keep away from you; at dawn it brings you a present.',
    'scent': 'While you sneak, the dead take you for one of their own: they will not notice you from beyond 8 blocks.',
    'stealth': 'While you sneak, hostiles only notice you within 6 blocks.',
    'totem': 'Once every 20 minutes it takes a killing blow in your place.',
    'veil': 'Touch it to turn invisible for 30 seconds.',
    'grow': 'Crops around you grow a little every 20 seconds.',
    'insomnia': 'Phantoms never come for you, and you fall gently.',
    'hero': 'Hero of the Village whenever villagers are near: better prices.',
    'fed': 'You hunger far more slowly.',
    'bulwark': 'Resistance while it is close by.',
    'regen': 'When you fall below 40% health, a surge of regeneration (once a minute).',
    'thorns': 'Whatever strikes you up close is poisoned.',
    'steady': 'You are much harder to knock back.',
    'wrath': 'When you are struck, a burst of strength (once every 30 seconds).',
    'feast': 'Every kill you make heals you a little.',
    'scavenge': 'Every {every} seconds it hands you rounds for the gun in your hand.',
    'dread': 'Hostiles near you are slowed and weakened by dread.',
    'withering': 'Hostiles near you wither.',
    'goat': 'Leap higher; fill a bucket from it for milk.',
    'snow': 'Snowballs now and then; fill a bucket with powder snow; cold cannot freeze you.',
    'polar': 'Cold cannot freeze you, and it brings you fish now and then.',
    'deep': 'Darkness and blindness cannot touch you, and hostiles within {r} blocks glow for you.',
    'lazy': 'Stand still near it and your wounds slowly mend.',
    'metamorph': 'After twenty minutes in the field it grows into a frog shadow.',
    'hen': 'You fall gently, and it lays an egg for you now and then.',
    'bouncy': 'Falls cannot hurt you.',
    'sun': 'Regeneration in daylight.',
    'seeds': 'Every ten minutes it sniffs out ancient seeds for you.',
}

EFFECT_NAMES = {
    'night_vision': 'Night vision', 'water_breathing': 'Water breathing', 'fire_resistance': 'Fire resistance',
    'dolphins_grace': "Dolphin's grace", 'conduit_power': 'Conduit power', 'jump_boost': 'Jump boost', 'luck': 'Luck',
    'haste': 'Haste', 'speed': 'Speed', 'strength': 'Strength', 'resistance': 'Resistance', 'slow_falling': 'Slow falling',
    'regeneration': 'Regeneration', 'absorption': 'Absorption', 'poison': 'Poison', 'wither': 'Wither', 'freezing': 'Freezing',
    'darkness': 'Darkness', 'blindness': 'Blindness', 'hunger': 'Hunger', 'slowness': 'Slowness', 'weakness': 'Weakness',
    'mining_fatigue': 'Mining fatigue', 'levitation': 'Levitation', 'nausea': 'Nausea',
}
ROMAN = ['', ' II', ' III', ' IV']


def art(kind, name, words=None, **p):
    return {'id': kind, 'name': name, 'words': words, **p}


def gift(kind, name, words=None, **p):
    return {'id': kind, 'name': name, 'words': words, **p}


# ------------------------------------------------------------------------------------------------------ vanilla
N = {}

N['minecraft:allay'] = ('hover', art('mend', 'Lullaby', 'Sings the wounds of you and your shadows closed.', cd=12),
                        gift('fetch', 'Gatherer', 'Brings you every dropped item within 16 blocks.', r=16))
N['minecraft:axolotl'] = ('heel', art('drain', 'Feeding Frenzy', 'Bites deep and feeds what it takes to you.', cd=7),
                          gift('regen', 'Regrowth', 'When you fall below 40% health your wounds knit (once a minute).'))
N['minecraft:bat'] = ('hover', art('scare', 'Echo Scream', 'A shriek in the dark: foes nearby reel back and flee.', cd=10),
                      gift('aura', 'Echolocation', 'Night vision while it is with you, even waiting in your shadow.',
                           effects=[['night_vision', 0]]))
N['minecraft:bee'] = ('hover', art('swarm', 'Hive Call', 'Calls three ash bees to sting its foes for ten seconds.', cd=16, n=3,
                                   mob='minecraft:bee'),
                      gift('grow', 'Pollinate', 'Crops around you grow a little every 20 seconds.'))
N['minecraft:camel'] = ('graze', art('kick', 'Desert Kick', 'Lashes out with both hind legs, sending a foe flying.', cd=6),
                        gift('mount', 'Caravan', 'Touch it to ride it: tall, steady, and nothing on the ground can reach you.'))
N['minecraft:cat'] = ('heel', art('pounce', 'Night Hunter', 'Pounces from nowhere and pins its prey.', cd=6),
                      gift('ward', 'Ward of Whiskers', 'Creepers and phantoms keep away from you; at dawn it brings you a present.'))
N['minecraft:cave_spider'] = ('stalk', art('venom', 'Venom Fangs', 'A bite with a strong poison.', cd=6, amp=1),
                              gift('immune', 'Antivenom', 'Poison cannot touch you while it is with you.', effects=['poison']))
N['minecraft:chicken'] = ('graze', art('peck', 'Pecking Order', 'A flurry of pecks at the eyes that leaves a foe blind.', cd=6),
                          gift('hen', 'Featherfall Clutch', 'You fall gently, and it lays an egg for you now and then.'))
N['minecraft:cod'] = ('swim', art('swarm', 'Shoal', 'A shoal of four ash cod swirls round its foe, biting.', cd=14, n=4,
                                  mob='minecraft:cod'),
                      gift('aura', 'Gills', 'Water breathing while it is with you.', effects=[['water_breathing', 0]]))
N['minecraft:cow'] = ('graze', art('charge', 'Stampede', 'Charges through its foes, tossing them aside.', cd=8),
                      gift('milk', 'Ashen Milk', 'Fill a bucket from it, or touch it to be cleansed of every harmful effect.'))
N['minecraft:donkey'] = ('graze', art('kick', 'Mule Kick', 'A kick from behind that sends a foe flying.', cd=6),
                         gift('pack', 'Saddlebags', 'Carries 27 slots of your things wherever it is (touch it, or open it from the Legion screen).'))
N['minecraft:dolphin'] = ('swim', art('charge', 'Torpedo', 'Darts through its foes like a spear through water.', cd=6),
                          gift('aura', 'Wake Rider', "Dolphin's grace and water breathing while it is with you.",
                               effects=[['dolphins_grace', 0], ['water_breathing', 0]]))
N['minecraft:drowned'] = ('stalk', art('trident', 'Riptide Throw', 'Hurls an ashen trident that strikes like a storm.', cd=5),
                          gift('aura', 'Abyssal Lungs', 'Water breathing and conduit power while it is with you.',
                               effects=[['water_breathing', 0], ['conduit_power', 0]]))
N['minecraft:elder_guardian'] = ('sentinel', art('beam', 'Elder Gaze', 'A long-held beam that burns and leaves its foe too weak to dig or swing.',
                                                 cd=8, p=3.0, fx='mining_fatigue'),
                                 gift('aura', "Ocean's Favour", 'Conduit power and night vision while it is with you.',
                                      effects=[['conduit_power', 0], ['night_vision', 0]]))
N['minecraft:ender_dragon'] = ('hover', art('breath', "Dragon's Breath", 'A lingering cloud of dragon fire on its foes.', cd=14),
                               gift('dread', "Dragon's Shadow", 'Every hostile near you is slowed and weakened by dread.', r=12))
N['minecraft:enderman'] = ('stalk', art('blink', 'Void Step', 'Steps through the dark behind its foe and strikes twice.', cd=5),
                           gift('ender', 'Pocket of the Void', 'Touch it to open your ender chest anywhere. Endermen stop minding your gaze.'))
N['minecraft:endermite'] = ('scout', art('swarm', 'Mite Swarm', 'Three ash endermites swarm its foe.', cd=14, n=3, mob='minecraft:endermite'),
                            gift('trickle', 'Pearl Lining', 'An ender pearl every ten minutes (up to 4).', item='minecraft:ender_pearl',
                                 every=600, max=4))
N['minecraft:evoker'] = ('sentinel', art('fangs', 'Fang Rows', 'Calls a row of ashen fangs up from the ground beneath its foes.', cd=6),
                         gift('totem', 'Bargain with Death', 'Once every 20 minutes it takes a killing blow in your place.'))
N['minecraft:fox'] = ('scout', art('pounce', 'Snow Pounce', 'Leaps high and lands on its prey.', cd=5),
                      gift('forage', 'Forager', 'Every few minutes it brings you berries or something shiny it found.', table='fox'))
N['minecraft:frog'] = ('heel', art('tongue', 'Devour', 'Drags its foe in with its tongue, and swallows small ones whole.', cd=6),
                       gift('aura', 'Great Leap', 'Jump boost III while it is with you.', effects=[['jump_boost', 2]]))
N['minecraft:ghast'] = ('hover', art('blast', 'Ghast Fireball', 'A fireball that bursts among its foes (no blocks broken).', cd=6, p=1.6),
                        gift('regen', 'Ghast Tears', 'When you fall below 40% health it weeps your wounds closed (once a minute).'))
N['minecraft:giant'] = ('sentinel', art('stomp', "Titan's Step", 'A step that shakes the ground for eight blocks around.', cd=8, r=8, p=2.0),
                        gift('bulwark', "Giant's Shade", 'Resistance II while it is close by.', amp=1))
N['minecraft:glow_squid'] = ('swim', art('ink', 'Glow Burst', 'A burst of glowing ink: foes are blinded and shine for all to see.', cd=8,
                                         fx='glowing'),
                             gift('trickle', 'Lantern Ink', 'A glow ink sac every 3 minutes (up to 16).', item='minecraft:glow_ink_sac',
                                  every=180, max=16))
N['minecraft:goat'] = ('graze', art('ram', 'Battering Ram', 'A charging headbutt that sends its foe far away.', cd=7),
                       gift('goat', 'Mountain Blood', 'Jump boost while it is with you; fill a bucket from it for milk.'))
N['minecraft:guardian'] = ('sentinel', art('beam', 'Guardian Beam', 'Locks a beam onto its foe, then burns through it.', cd=6, p=2.2),
                           gift('aura', 'Sea Sight', 'Water breathing and night vision while it is with you.',
                                effects=[['water_breathing', 0], ['night_vision', 0]]))
N['minecraft:hoglin'] = ('graze', art('toss', 'Tusk Toss', 'Hooks its foe on its tusks and flings it high.', cd=6),
                         gift('mount', 'Warhog', 'Touch it to ride it into the fight.'))
N['minecraft:horse'] = ('graze', art('kick', 'Hoof Strike', 'Rears and strikes: its foe goes flying.', cd=6),
                        gift('mount', 'Night Mare', 'Touch it to ride: fast, tireless, and it cannot be hurt by a fall.'))
N['minecraft:husk'] = ('stalk', art('grasp', 'Sand Grave', 'Hands of ash rise and hold its foe fast, parching it with hunger.', cd=7,
                                    fx='hunger'),
                       gift('fed', 'Desert Thrift', 'You hunger far more slowly.'))
N['minecraft:illusioner'] = ('sentinel', art('mirror', 'Mirror Image', 'Vanishes into mirror images, leaving its foes blind.', cd=10),
                             gift('stealth', 'Glamour', 'While you sneak, hostiles only notice you within 6 blocks.'))
N['minecraft:iron_golem'] = ('sentinel', art('toss', 'Iron Fling', 'Hurls its foe skyward with a single swing.', cd=5, p=1.6),
                             gift('bulwark', 'Iron Ward', 'Resistance while it is close by.', amp=0))
N['minecraft:llama'] = ('graze', art('spit', 'Spit Volley', 'Spits a volley of searing ash at three foes.', cd=5, n=3),
                        gift('pack', 'Pack Llama', 'Carries 27 slots of your things wherever it is.'))
N['minecraft:magma_cube'] = ('heel', art('stomp', 'Magma Slam', 'Lands with a splash of fire that sets foes around it alight.', cd=6,
                                         fx='fire'),
                             gift('aura', 'Molten Core', 'Fire resistance while it is with you.', effects=[['fire_resistance', 0]]))
N['minecraft:mooshroom'] = ('graze', art('spores', 'Spore Cloud', 'Bursts into choking spores that sap the strength of foes.', cd=8),
                            gift('stew', 'Bowl of Ash', 'Hold out a bowl for stew, or touch it to be cleansed of every harmful effect.'))
N['minecraft:mule'] = ('graze', art('kick', 'Stubborn Kick', 'Plants its feet and kicks a foe away.', cd=6),
                       gift('pack', 'Mule Packs', 'Carries 27 slots of your things wherever it is.'))
N['minecraft:ocelot'] = ('scout', art('lunge', 'Jungle Lunge', 'Springs at its foe from far away.', cd=4),
                         gift('aura', 'Jungle Stride', 'Speed while it is with you.', effects=[['speed', 0]]))
N['minecraft:panda'] = ('graze', art('charge', 'Rolling Thunder', 'Rolls through its foes like a boulder.', cd=7),
                        gift('lazy', 'Lazy Day', 'Stand still near it and your wounds slowly mend.'))
N['minecraft:parrot'] = ('hover', art('scare', 'Mimicry', 'Mimics something terrible: foes nearby break and flee.', cd=10),
                         gift('lookout', 'Lookout', 'Squawks a warning when hostiles close in, and says where they are.'))
N['minecraft:phantom'] = ('hover', art('dive', 'Night Dive', 'Climbs high, then dives onto its foe.', cd=6),
                          gift('insomnia', 'Sleepless Watch', 'Phantoms never come for you, and you fall gently.'))
N['minecraft:pig'] = ('graze', art('charge', 'Hog Rush', 'Barrels through its foes.', cd=7, p=1.2),
                      gift('forage', 'Truffle Snout', 'Every few minutes it roots up carrots, potatoes, and once in a while a golden carrot.',
                           table='pig'))
N['minecraft:piglin'] = ('sentinel', art('volley', 'Bastion Volley', 'A volley of three crossbow bolts.', cd=5, n=3),
                         gift('barter', 'Barter', 'Touch it holding gold ingots: it barters one for you. Piglins leave you be.'))
N['minecraft:piglin_brute'] = ('sentinel', art('frenzy', 'Brute Cleave', 'Four savage axe blows in a heartbeat.', cd=7),
                               gift('aura', 'Bastion Blood', 'Strength while it is with you.', effects=[['strength', 0]]))
N['minecraft:pillager'] = ('sentinel', art('volley', 'Multishot', 'A spread of four crossbow bolts.', cd=5, n=4),
                           gift('trickle', 'Fireworks Crate', 'A firework rocket every 3 minutes (up to 16).',
                                item='minecraft:firework_rocket', every=180, max=16))
N['minecraft:polar_bear'] = ('heel', art('stomp', 'Maul', 'Rears up and crashes down on everything around it.', cd=7, r=4),
                             gift('polar', 'Ice Fisher', 'Cold cannot freeze you, and it brings you fish now and then.'))
N['minecraft:pufferfish'] = ('swim', art('puff', 'Spine Burst', 'Bristles into a cloud of poison spines.', cd=7),
                             gift('thorns', 'Spines', 'Whatever strikes you up close is poisoned.'))
N['minecraft:rabbit'] = ('scout', art('frenzy', 'Killer Bunny', 'A blur of savage bites.', cd=6, p=0.8),
                         gift('aura', "Hare's Feet", 'Speed and jump boost while it is with you.', effects=[['speed', 0], ['jump_boost', 0]]))
N['minecraft:ravager'] = ('sentinel', art('roar', 'Ravager Roar', 'A roar that throws every foe around it back, dazed.', cd=9, r=6),
                          gift('mount', 'War Beast', 'Touch it to ride a ravager into the fight.'))
N['minecraft:salmon'] = ('swim', art('charge', 'Upstream Rush', 'Shoots through its foes against the current.', cd=6, p=1.1),
                         gift('aura', 'Upstream', "Dolphin's grace while it is with you.", effects=[['dolphins_grace', 0]]))
N['minecraft:sheep'] = ('graze', art('shell', 'Woolwall', 'When you are hurt, wraps you in wool: absorption and resistance.', cd=20),
                        gift('shear', 'Shadow Fleece', 'Touch it for wool of its colour (every 5 minutes).'))
N['minecraft:shulker'] = ('sentinel', art('levitate', 'Shulker Bolt', 'A bolt that lifts its foe helplessly into the air.', cd=5),
                          gift('pack', 'Shell Box', 'Keeps 27 slots of your things inside its shell.'))
N['minecraft:silverfish'] = ('scout', art('swarm', 'Infest', 'Four ash silverfish boil out of the ground around its foe.', cd=14, n=4,
                                          mob='minecraft:silverfish'),
                             gift('aura', 'Tunneller', 'Haste II while it is with you.', effects=[['haste', 1]]))
N['minecraft:skeleton'] = ('sentinel', art('volley', 'Bone Volley', 'Looses three arrows at once.', cd=4, n=3),
                           gift('trickle', 'Quiver', 'An arrow every 30 seconds (up to 64).', item='minecraft:arrow', every=30, max=64))
N['minecraft:skeleton_horse'] = ('graze', art('kick', 'Bone Kick', 'A kick of bare bone that sends a foe flying.', cd=6),
                                 gift('mount', 'Pale Steed', 'Touch it to ride: it gallops under water as on land.'))
N['minecraft:slime'] = ('heel', art('stomp', 'Bounce Slam', 'Bounces high and lands on everything around it.', cd=6, r=3),
                        gift('bouncy', 'Bouncy', 'Falls cannot hurt you while it is with you.'))
N['minecraft:sniffer'] = ('graze', art('quake', 'Earthsplitter', 'Splits the earth in a line toward its foes.', cd=8),
                          gift('seeds', 'Ancient Nose', 'Every ten minutes it sniffs out an ancient seed for you.'))
N['minecraft:snow_golem'] = ('sentinel', art('frost', 'Snow Squall', 'A squall of frost that freezes its foe in place.', cd=6),
                             gift('snow', 'Frostbound', 'Snowballs now and then; fill a bucket with powder snow; cold cannot freeze you.'))
N['minecraft:spider'] = ('stalk', art('snare', 'Web Snare', 'Webs its foe so it can barely move.', cd=7),
                         gift('sense', 'Eight Eyes', 'Night vision, and hostiles within 16 blocks glow for you every few seconds.', r=16,
                              night=True))
N['minecraft:squid'] = ('swim', art('ink', 'Ink Cloud', 'A cloud of ink that blinds every foe close by.', cd=8),
                        gift('veil', 'Ink Veil', 'Touch it to turn invisible for 30 seconds.'))
N['minecraft:stray'] = ('sentinel', art('volley', 'Frost Volley', 'Three arrows of frost that slow whatever they strike.', cd=5, n=3,
                                        fx='slowness'),
                        gift('trickle', 'Winter Quiver', 'An arrow of slowness every minute (up to 32).', item='minecraft:tipped_arrow',
                             potion='minecraft:slowness', every=60, max=32))
N['minecraft:strider'] = ('heel', art('ember', 'Lava Lash', 'Flicks molten droplets that set foes alight.', cd=6),
                          gift('mount', 'Lava Strider', 'Touch it to ride it across lava; you will not burn while you do.'))
N['minecraft:tadpole'] = ('swim', art('peck', 'Nibble', 'Tiny bites at the eyes.', cd=5, p=0.6),
                          gift('metamorph', 'Metamorphosis', 'After twenty minutes in the field it grows into a frog shadow.'))
N['minecraft:trader_llama'] = ('graze', art('spit', 'Caravan Spit', 'Spits searing ash at two foes.', cd=5, n=2),
                               gift('pack', "Trader's Bags", 'Carries 27 slots of your things wherever it is.'))
N['minecraft:tropical_fish'] = ('swim', art('peck', 'Dazzle', 'A flash of colour that blinds its foe.', cd=5, p=0.5),
                                gift('aura', 'Reef Fortune', 'Luck while it is with you: better catches and finds.', effects=[['luck', 0]]))
N['minecraft:turtle'] = ('heel', art('shell', 'Shell Guard', 'When you are in danger it shields you: absorption and resistance.', cd=18),
                         gift('steady', 'Slow and Sure', 'You are much harder to knock back while it is with you.'))
N['minecraft:vex'] = ('hover', art('blink', 'Phase Strike', 'Passes through walls and strikes from behind.', cd=4, p=1.4),
                      gift('sense', 'Spirit Sight', 'Hostiles within 32 blocks glow for you every few seconds, through any wall.', r=32))
N['minecraft:villager'] = ('graze', art('mend', 'Healing Hands', 'Tends the wounds of you and your shadows nearby.', cd=14),
                           gift('trade', 'Old Trades', 'Still trades as it did in life. Touch it to trade.'))
N['minecraft:vindicator'] = ('sentinel', art('frenzy', 'Axe Frenzy', 'Four axe blows in a heartbeat.', cd=6),
                             gift('wrath', 'War Cry', 'When you are struck, a burst of strength (once every 30 seconds).'))
N['minecraft:wandering_trader'] = ('graze', art('mirror', 'Vanish', 'Drinks the dark and vanishes; its foes are left blind.', cd=12),
                                   gift('trade', 'Wandering Wares', 'Still trades as it did in life. Touch it to trade.'))
N['minecraft:warden'] = ('sentinel', art('sonic', 'Sonic Boom', 'A shockwave that tears through armour and walls.', cd=7, p=3.0),
                         gift('deep', 'Deep Sense', 'Darkness and blindness cannot touch you, and hostiles within 24 blocks glow for you.',
                              r=24))
N['minecraft:witch'] = ('sentinel', art('hex', 'Hex Flask', 'Hurls a flask that poisons, weakens and slows.', cd=6),
                        gift('brew', 'Cauldron Gifts', 'Touch it for a helpful potion (every 5 minutes).'))
N['minecraft:wither'] = ('hover', art('skulls', 'Skull Storm', 'A storm of withering skulls.', cd=8, n=4),
                         gift('withering', 'Withering Aura', 'Hostiles near you wither.', r=8))
N['minecraft:wither_skeleton'] = ('stalk', art('wither', 'Withering Cleave', 'A sweeping cleave that withers everything it cuts.', cd=6,
                                               r=2.5),
                                  gift('immune', 'Charred Bones', 'Fire and wither cannot touch you while it is with you.',
                                       effects=['wither'], fire=True))
N['minecraft:wolf'] = ('heel', art('howl', 'Pack Howl', 'Rallies you and your shadows: strength and speed for a while.', cd=20),
                       gift('sense', 'Keen Nose', 'Hostiles within 24 blocks glow for you every few seconds, and it tells you where.', r=24))
N['minecraft:zoglin'] = ('stalk', art('charge', 'Rampage', 'A mindless rampage through its foes.', cd=6, p=1.6),
                         gift('feast', 'Undying Hunger', 'Every kill you make heals you a little.'))
N['minecraft:zombie'] = ('stalk', art('grasp', 'Grave Grasp', 'Hands of ash rise from the ground and hold its foe fast.', cd=7),
                         gift('scent', 'One of Us', 'While you sneak, the dead take you for one of their own: they will not notice you from beyond 8 blocks.'))
N['minecraft:zombie_horse'] = ('graze', art('kick', 'Rotten Kick', 'A kick that sends a foe flying.', cd=6),
                               gift('mount', 'Dead Steed', 'Touch it to ride a horse that cannot die of a fall.'))
N['minecraft:zombie_villager'] = ('stalk', art('drain', 'Gnaw', 'Gnaws its foe and feeds the life to you.', cd=7),
                                  gift('hero', 'Lost Kin', 'Hero of the Village whenever villagers are near: better prices.'))
N['minecraft:zombified_piglin'] = ('stalk', art('howl', 'Horde Fury', 'Its fury spreads: you and your shadows strike harder for a while.',
                                                cd=20),
                                   gift('trickle', 'Gilded Rot', 'A gold nugget every 2 minutes (up to 64).', item='minecraft:gold_nugget',
                                        every=120, max=64))
N['minecraft:creeper'] = ('stalk', art('rebirth', 'Ash Rebirth', 'Bursts into shadow-fire (no blocks broken) and re-forms moments later.'),
                          gift('trickle', 'Powder Keg', 'Gunpowder every 3 minutes (up to 32).', item='minecraft:gunpowder', every=180,
                               max=32))
N['minecraft:blaze'] = ('hover', art('ember', 'Ember Volley', 'Hurls three embers that set its foes alight.', cd=5, n=3),
                        gift('smelt', 'Forge Heart', 'Touch it holding something that smelts: the whole stack is done at once.'))
# --------------------------------------------------------------------------------------- TaCZ Tycoon's armed undead
T = 'tacztycoon:'
N[T + 'gunner_zombie'] = ('sentinel', art('suppress', 'Suppressing Fire', 'Rakes the area round its foe: foes there are slowed and weakened.',
                                          cd=8),
                          gift('scavenge', 'Pocket Rounds', 'Every two minutes it hands you rounds for the gun in your hand.', every=120, n=1))
N[T + 'soldier_zombie'] = ('sentinel', art('grenade', 'Frag Out', 'Lobs a grenade among its foes (no blocks broken).', cd=10, p=1.4),
                           gift('scavenge', 'Ammo Runner', 'Every 90 seconds it hands you rounds for the gun in your hand.', every=90,
                                n=2))
N[T + 'juggernaut'] = ('sentinel', art('taunt', 'Iron Bulk', 'Draws every foe around onto itself and shrugs off their fire.', cd=12),
                       gift('bulwark', 'Walking Wall', 'Resistance II while it is close by.', amp=1))
N[T + 'blaze_trooper'] = ('sentinel', art('ember', 'Napalm Burst', 'A spray of burning fuel over its foes.', cd=6, n=4),
                          gift('aura', 'Fireproof', 'Fire resistance while it is with you.', effects=[['fire_resistance', 0]]))
N[T + 'frost_raider'] = ('sentinel', art('frost', 'Cryo Round', 'A round that freezes its foe in place.', cd=6, p=1.4),
                         gift('immune', 'Winter Gear', 'Cold and slowness cannot touch you while it is with you.',
                              effects=['slowness'], cold=True))
N[T + 'warlord'] = ('sentinel', art('howl', "Warlord's Command", 'Commands the field: you and your shadows fight stronger and faster.',
                                    cd=18, amp=1),
                    gift('dread', 'Iron Rule', 'Every hostile near you is slowed and weakened by dread.', r=12))
N[T + 'shock_trooper'] = ('sentinel', art('chain', 'Chain Shock', 'Lightning that leaps between up to four foes.', cd=7, n=4),
                          gift('aura', 'Adrenaline', 'Speed and haste while it is with you.', effects=[['speed', 0], ['haste', 0]]))
N[T + 'soul_reaper'] = ('sentinel', art('drain', 'Soul Harvest', 'A shot that tears the soul out and gives it to you.', cd=7, p=2.0),
                        gift('sense', "Marksman's Eye", 'Hostiles within 48 blocks glow for you every few seconds.', r=48))
N[T + 'demolisher'] = ('sentinel', art('blast', 'Breaching Charge', 'Plants a charge that blows its foes apart (no blocks broken).',
                                       cd=9, p=2.0),
                       gift('trickle', 'Demo Kit', 'Gunpowder every 2 minutes (up to 32).', item='minecraft:gunpowder', every=120, max=32))
N[T + 'overlord'] = ('sentinel', art('stomp', "Overlord's Wrath", 'Crashes down on everything around it.', cd=8, r=6, p=2.0),
                     gift('totem', 'Last Command', 'Once every 20 minutes it takes a killing blow in your place.'))

# ------------------------------------------------------------------------------------------------ Mowzie's Mobs
M = 'mowziesmobs:'
N[M + 'foliaath'] = ('sentinel', art('snare', 'Snapping Jaws', None, cd=6), gift('grow', 'Verdant'))
N[M + 'baby_foliaath'] = ('heel', art('venom', 'Sapling Bite', None, cd=6), gift('grow', 'Little Sprout'))
N[M + 'ferrous_wroughtnaut'] = ('sentinel', art('stomp', 'Axe Quake', None, cd=8, r=5, p=1.8), gift('bulwark', 'Wrought Iron', amp=1))
N[M + 'wroughtnaut'] = N[M + 'ferrous_wroughtnaut']
for u, a in (('umvuthana', art('frenzy', 'Mask Dance', None, cd=6)), ('umvuthana_raptor', art('howl', "Raptor's Rally", None, cd=18)),
             ('umvuthana_crane', art('mend', "Crane's Blessing", None, cd=12)), ('umvuthi', art('blast', 'Sunstrike', None, cd=8, p=2.0))):
    N[M + u] = ('stalk', a, gift('sun', 'Sun Mask', 'Regeneration in daylight while it is with you.'))
N[M + 'naga'] = ('hover', art('spit', 'Acid Spit', None, cd=5, n=2), gift('aura', 'Sea Wings', effects=[['slow_falling', 0]]))
N[M + 'lantern'] = ('hover', art('mend', 'Burst of Light', None, cd=12), gift('aura', 'Lantern Glow', effects=[['night_vision', 0]]))
N[M + 'grottol'] = ('scout', art('charge', 'Diamond Rush', None, cd=6), gift('aura', 'Mineral Sense', effects=[['haste', 1]]))
N[M + 'frostmaw'] = ('sentinel', art('frost', 'Ice Breath', None, cd=6, p=1.8, r=4),
                     gift('immune', 'Frozen Heart', 'Cold and slowness cannot touch you while it is with you.', effects=['slowness'], cold=True))
N[M + 'sculptor'] = ('sentinel', art('quake', 'Pillar Rise', None, cd=8, p=1.6), gift('bulwark', 'Stone Skin', amp=0))
N[M + 'bluff'] = ('scout', art('peck', 'Sand Sting', None, cd=5), gift('aura', 'Desert Feet', effects=[['speed', 0]]))

# ----------------------------------------------------------------------------------------------------- Alex's Mobs
# (temper, art kind, art name, art params, gift kind, gift name, gift params)
A = 'alexsmobs:'
ALEX = {
    'grizzly_bear': ('heel', 'stomp', 'Grizzly Maul', {}, 'forage', 'Honey Hunter', {'table': 'honey'}),
    'roadrunner': ('scout', 'peck', 'Meep Meep', {}, 'aura', 'Roadrunner', {'effects': [['speed', 1]]}),
    'bone_serpent': ('stalk', 'charge', 'Serpent Coil', {'p': 1.4}, 'aura', 'Lava Swimmer', {'effects': [['fire_resistance', 0]]}),
    'gazelle': ('graze', 'kick', 'Springbok Kick', {}, 'aura', 'Fleet Foot', {'effects': [['speed', 0], ['jump_boost', 0]]}),
    'crocodile': ('swim', 'pounce', 'Death Roll', {}, 'aura', 'Cold Blood', {'effects': [['water_breathing', 0]]}),
    'fly': ('hover', 'peck', 'Buzzing Pest', {}, 'lookout', 'Compound Eyes', {}),
    'hummingbird': ('hover', 'mend', 'Nectar Gift', {'cd': 14}, 'grow', 'Pollinator', {}),
    'orca': ('swim', 'charge', 'Breach', {'p': 1.8}, 'aura', 'Pod Leader', {'effects': [['dolphins_grace', 0], ['water_breathing', 0]]}),
    'sunbird': ('hover', 'ember', 'Solar Flare', {'n': 4}, 'insomnia', 'Sky Blessing', {}),
    'gorilla': ('sentinel', 'stomp', 'Chest Pound', {'r': 4}, 'aura', 'Silverback', {'effects': [['strength', 0]]}),
    'crimson_mosquito': ('hover', 'drain', 'Bloodsucker', {}, 'feast', 'Blood Pact', {}),
    'rattlesnake': ('stalk', 'venom', 'Rattle Strike', {'amp': 1}, 'immune', 'Snake Oil', {'effects': ['poison']}),
    'endergrade': ('hover', 'levitate', 'Float Away', {}, 'aura', 'Slow Drift', {'effects': [['slow_falling', 0]]}),
    'hammerhead_shark': ('swim', 'gore', 'Hammer Bite', {}, 'aura', 'Shark Sense', {'effects': [['water_breathing', 0], ['night_vision', 0]]}),
    'lobster': ('swim', 'snare', 'Pinch', {}, 'trickle', 'Seafood', {'item': 'minecraft:cooked_cod', 'every': 240, 'max': 16}),
    'komodo_dragon': ('stalk', 'venom', 'Septic Bite', {'amp': 1}, 'feast', 'Scavenger', {}),
    'capuchin_monkey': ('scout', 'volley', 'Dart Toss', {'n': 2}, 'fetch', 'Sticky Fingers', {'r': 12}),
    'warped_toad': ('heel', 'tongue', 'Warped Tongue', {}, 'aura', 'Warped Leap', {'effects': [['jump_boost', 1]]}),
    'moose': ('graze', 'charge', 'Antler Charge', {'p': 1.6}, 'mount', 'Moose Ride', {}),
    'mimicube': ('heel', 'mirror', 'Mimic', {}, 'pack', 'Hollow Cube', {}),
    'raccoon': ('scout', 'lunge', 'Bandit Leap', {}, 'fetch', 'Bandit Paws', {'r': 12}),
    'blobfish': ('swim', 'puff', 'Pressure Burst', {}, 'aura', 'Deep Sea Calm', {'effects': [['water_breathing', 0]]}),
    'seal': ('swim', 'charge', 'Belly Slide', {}, 'polar', 'Fish Bringer', {}),
    'cockroach': ('scout', 'swarm', 'Infestation', {'n': 3, 'mob': 'minecraft:silverfish'}, 'aura', 'Unkillable', {'effects': [['resistance', 0]]}),
    'shoebill': ('stalk', 'peck', 'Shoebill Strike', {'p': 1.4}, 'trickle', 'Fisher Bird', {'item': 'minecraft:cod', 'every': 240, 'max': 16}),
    'elephant': ('graze', 'quake', 'Trumpet Stampede', {'p': 1.6}, 'mount', 'Howdah', {}),
    'soul_vulture': ('hover', 'dive', 'Soul Dive', {}, 'feast', 'Carrion Feast', {}),
    'snow_leopard': ('stalk', 'pounce', 'Ghost Pounce', {}, 'stealth', 'Ghost of the Mountains', {}),
    'spectre': ('hover', 'blink', 'Spectral Pass', {}, 'aura', 'Spectral Wings', {'effects': [['slow_falling', 0]]}),
    'crow': ('hover', 'peck', 'Murder', {}, 'lookout', 'Crow Watch', {}),
    'alligator_snapping_turtle': ('swim', 'snare', 'Jaw Trap', {}, 'steady', 'Ancient Shell', {}),
    'mungus': ('graze', 'spores', 'Mycelium Burst', {}, 'stew', 'Fungal Stew', {}),
    'mantis_shrimp': ('swim', 'frenzy', 'Thousand Punches', {'p': 1.2}, 'aura', 'Shrimp Eyes', {'effects': [['night_vision', 0]]}),
    'guster': ('hover', 'scare', 'Sand Gust', {}, 'aura', 'Tailwind', {'effects': [['speed', 0]]}),
    'warped_mosco': ('stalk', 'frenzy', 'Mosco Fury', {'p': 1.4}, 'feast', 'Warped Thirst', {}),
    'straddler': ('sentinel', 'volley', 'Straddle Darts', {'n': 3}, 'mount', 'Lava Stilts', {}),
    'stradpole': ('swim', 'peck', 'Lava Nibble', {}, 'aura', 'Heat Gills', {'effects': [['fire_resistance', 0]]}),
    'emu': ('graze', 'kick', 'Emu Kick', {}, 'aura', 'Emu Sprint', {'effects': [['speed', 1]]}),
    'platypus': ('swim', 'venom', 'Spur Sting', {}, 'forage', 'Redstone Sense', {'table': 'platypus'}),
    'dropbear': ('stalk', 'dive', 'Drop', {}, 'stealth', 'Treetop Ambush', {}),
    'tasmanian_devil': ('stalk', 'frenzy', 'Devil Spin', {}, 'feast', 'Bone Cruncher', {}),
    'kangaroo': ('heel', 'kick', 'Boxing Kick', {}, 'pack', 'Pouch', {}),
    'cachalot_whale': ('swim', 'sonic', 'Echo Blast', {'p': 2.4}, 'aura', 'Deep Diver', {'effects': [['water_breathing', 0], ['conduit_power', 0]]}),
    'enderiophage': ('hover', 'swarm', 'Replicate', {'n': 3, 'mob': 'minecraft:endermite'}, 'trickle', 'Ender Residue',
                     {'item': 'minecraft:ender_pearl', 'every': 600, 'max': 4}),
    'bald_eagle': ('hover', 'dive', 'Talon Dive', {'p': 1.6}, 'lookout', 'Eagle Eye', {}),
    'tiger': ('stalk', 'pounce', 'Stalking Strike', {'p': 1.5}, 'stealth', 'Stripes in the Grass', {}),
    'tarantula_hawk': ('hover', 'venom', 'Paralysing Sting', {'amp': 1}, 'sense', 'Hunter Wasp', {'r': 20}),
    'void_worm': ('hover', 'blink', 'Void Bite', {'p': 2.0}, 'ender', 'Void Gullet', {}),
    'frilled_shark': ('swim', 'gore', 'Frill Bite', {}, 'aura', 'Abyss Eyes', {'effects': [['night_vision', 0], ['water_breathing', 0]]}),
    'mimic_octopus': ('swim', 'ink', 'Mimic Ink', {}, 'veil', 'Camouflage', {}),
    'seagull': ('hover', 'peck', 'Snatch', {}, 'fetch', 'Thief Gull', {'r': 12}),
    'froststalker': ('stalk', 'frost', 'Frost Pounce', {}, 'immune', 'Snowcloak', {'effects': ['slowness'], 'cold': True}),
    'tusklin': ('graze', 'gore', 'Tusk Gore', {}, 'mount', 'Tusk Ride', {}),
    'laviathan': ('swim', 'stomp', 'Magma Wave', {'fx': 'fire', 'r': 5}, 'mount', 'Lava Ferry', {}),
    'cosmaw': ('hover', 'tongue', 'Cosmic Gulp', {}, 'pack', 'Starry Maw', {}),
    'toucan': ('hover', 'peck', 'Beak Jab', {}, 'forage', 'Fruit Finder', {'table': 'fruit'}),
    'maned_wolf': ('scout', 'lunge', 'Long Leap', {}, 'sense', 'Tall Ears', {'r': 20}),
    'anaconda': ('stalk', 'snare', 'Constrict', {'p': 1.4}, 'steady', 'Coils', {}),
    'anteater': ('graze', 'tongue', 'Ant Tongue', {}, 'aura', 'Thick Claws', {'effects': [['haste', 0]]}),
    'rocky_roller': ('heel', 'charge', 'Rock Roll', {'p': 1.4}, 'bulwark', 'Rocky Hide', {'amp': 0}),
    'flutter': ('hover', 'mend', 'Pollen Dust', {'cd': 14}, 'aura', 'Flutter Glow', {'effects': [['night_vision', 0]]}),
    'gelada_monkey': ('sentinel', 'roar', 'Lip Flip', {}, 'forage', 'Grass Grazer', {'table': 'pig'}),
    'jerboa': ('scout', 'peck', 'Desert Nip', {}, 'aura', 'Jerboa Hop', {'effects': [['jump_boost', 1]]}),
    'terrapin': ('swim', 'shell', 'Terrapin Shell', {'cd': 18}, 'aura', 'River Lungs', {'effects': [['water_breathing', 0]]}),
    'comb_jelly': ('swim', 'chain', 'Rainbow Sting', {'n': 3}, 'aura', 'Shimmer', {'effects': [['night_vision', 0]]}),
    'cosmic_cod': ('hover', 'swarm', 'Star Shoal', {'n': 3, 'mob': 'minecraft:cod'}, 'aura', 'Starlit Fins', {'effects': [['slow_falling', 0]]}),
    'bunfungus': ('heel', 'spores', 'Spore Hop', {}, 'stew', 'Fungus Bun', {}),
    'bison': ('graze', 'charge', 'Bison Charge', {'p': 1.6}, 'polar', 'Thick Coat', {}),
    'giant_squid': ('swim', 'snare', 'Tentacle Grip', {'p': 1.6}, 'aura', 'Deep Lungs', {'effects': [['water_breathing', 0], ['night_vision', 0]]}),
    'devils_hole_pupfish': ('swim', 'peck', 'Pupfish Nip', {}, 'aura', 'Desert Spring', {'effects': [['water_breathing', 0]]}),
    'catfish': ('swim', 'tongue', 'Whole Swallow', {}, 'fetch', 'Bottom Feeder', {'r': 10}),
    'flying_fish': ('swim', 'lunge', 'Wave Leap', {}, 'aura', 'Glide', {'effects': [['slow_falling', 0]]}),
    'skelewag': ('swim', 'frenzy', 'Bone Cutlass', {}, 'aura', 'Sea Legs', {'effects': [['dolphins_grace', 0]]}),
    'rain_frog': ('heel', 'tongue', 'Grumpy Gulp', {}, 'aura', 'Rain Hide', {'effects': [['water_breathing', 0]]}),
    'potoo': ('hover', 'scare', 'Haunting Wail', {}, 'insomnia', 'Night Bird', {}),
    'mudskipper': ('swim', 'lunge', 'Mud Leap', {}, 'aura', 'Amphibious', {'effects': [['water_breathing', 0]]}),
    'rhinoceros': ('graze', 'charge', 'Horn Charge', {'p': 2.0}, 'mount', 'Rhino Ride', {}),
    'sugar_glider': ('hover', 'lunge', 'Glide Strike', {}, 'aura', 'Gliding', {'effects': [['slow_falling', 0]]}),
    'farseer': ('hover', 'sonic', 'Farseer Beam', {'p': 2.6}, 'sense', 'All-Seeing', {'r': 48}),
    'skreecher': ('sentinel', 'scare', 'Skreech', {}, 'deep', 'Echo Sense', {'r': 24}),
    'underminer': ('scout', 'quake', 'Undermine', {}, 'aura', 'Deep Miner', {'effects': [['haste', 1], ['night_vision', 0]]}),
    'murmur': ('stalk', 'grasp', 'Murmur Grip', {}, 'stealth', 'Whisper Walk', {}),
    'skunk': ('scout', 'spores', 'Stink Spray', {}, 'ward', 'Nobody Comes Close', {}),
    'banana_slug': ('heel', 'snare', 'Slime Trail', {}, 'bouncy', 'Slime Cushion', {}),
    'blue_jay': ('hover', 'scare', 'Jay Alarm', {}, 'lookout', 'Sentinel Bird', {}),
    'caiman': ('swim', 'pounce', 'Caiman Snap', {}, 'aura', 'Swamp Lungs', {'effects': [['water_breathing', 0]]}),
    'triops': ('swim', 'peck', 'Triops Nip', {}, 'aura', 'Puddle Breath', {'effects': [['water_breathing', 0]]}),
    'leafcutter_ant': ('scout', 'swarm', 'Colony', {'n': 3, 'mob': 'minecraft:silverfish'}, 'grow', 'Leaf Farmers', {}),
    'centipede_head': ('stalk', 'venom', 'Centipede Bite', {'amp': 1}, 'aura', 'Many Legs', {'effects': [['speed', 0]]}),
}
for k, (temper, ak, an, ap, gk, gn, gp) in ALEX.items():
    N[A + k] = (temper, art(ak, an, None, **ap), gift(gk, gn, None, **gp))

# ------------------------------------------------------------------------------------- archetypes (any other mod)
ARCH = {
    'archetype:revenant': ('stalk', art('grasp', 'Grave Grasp', None, cd=7), gift('scent', 'Kin of the Dead')),
    'archetype:crawler': ('stalk', art('venom', 'Venom Bite', None, cd=6), gift('aura', 'Many Eyes', None, effects=[['night_vision', 0]])),
    'archetype:raider': ('sentinel', art('frenzy', 'Raider Fury', None, cd=6), gift('wrath', 'War Cry')),
    'archetype:tide': ('swim', art('ink', 'Undertow', None, cd=8), gift('aura', 'Tide Lungs', None, effects=[['water_breathing', 0]])),
    'archetype:wing': ('hover', art('dive', 'Stoop', None, cd=6), gift('aura', 'Featherlight', None, effects=[['slow_falling', 0]])),
    'archetype:fiend': ('stalk', art('lunge', 'Shadow Lunge', None, cd=5), gift('sense', 'Hunter Sense', None, r=20)),
    'archetype:beast': ('graze', art('charge', 'Trample', None, cd=7), gift('mount', 'Beast of Burden')),
    'archetype:critter': ('scout', art('peck', 'Nip', None, cd=5), gift('forage', 'Little Finds', None, table='critter')),
    'archetype:kin': ('graze', art('mend', 'Kind Hands', None, cd=14), gift('trade', 'Old Trades')),
    'archetype:gunner': ('sentinel', art('suppress', 'Covering Fire', None, cd=8), gift('scavenge', 'Spare Rounds', None, every=120, n=1)),
    'archetype:tyrant': ('sentinel', art('stomp', 'Tyrant Quake', None, cd=8, r=6, p=2.0), gift('dread', 'Dread Presence', None, r=12)),
    'archetype:blazing': ('hover', art('ember', 'Fire Spray', None, cd=6), gift('aura', 'Heatproof', None, effects=[['fire_resistance', 0]])),
}
N.update(ARCH)


# ------------------------------------------------------------------------------------------------------ writing
def effects_text(effects):
    parts = []
    for e in effects:
        if isinstance(e, list):
            parts.append(EFFECT_NAMES.get(e[0], e[0]) + ROMAN[e[1]])
        else:
            parts.append(EFFECT_NAMES.get(e, e))
    if len(parts) == 1:
        return parts[0]
    return ', '.join(parts[:-1]) + ' and ' + parts[-1].lower()


def item_text(gp):
    item = gp.get('item', '')
    names = {'minecraft:arrow': 'an arrow', 'minecraft:gunpowder': 'gunpowder', 'minecraft:ender_pearl': 'an ender pearl',
             'minecraft:gold_nugget': 'a gold nugget', 'minecraft:cooked_cod': 'cooked fish', 'minecraft:cod': 'a fish',
             'minecraft:glow_ink_sac': 'a glow ink sac', 'minecraft:firework_rocket': 'a firework rocket'}
    return names.get(item, item.split(':')[-1].replace('_', ' '))


def words_for(part, table, kind_words):
    if part.get('words'):
        return part['words']
    t = kind_words[part['id']]
    mob = part.get('mob', 'minecraft:bee').split(':')[-1].replace('_', ' ')
    mobs = mob + ('' if mob.endswith('fish') or mob.endswith('cod') else 's')
    if part['id'] == 'aura':
        return effects_text(part['effects']) + ' while it is with you, even waiting in your shadow.'
    if part['id'] == 'immune':
        e = list(part.get('effects', []))
        if part.get('cold'):
            e = ['freezing'] + e
        if part.get('fire'):
            e = ['fire'] + e
        return effects_text(e) + ' cannot touch you while it is with you.'
    return t.format(n=part.get('n', 3), r=part.get('r', 16), mob=mob, mobs=mobs, item=item_text(part),
                    every=part.get('every', 60), max=part.get('max', 64))


TEMPER_WORDS = {'heel': 'at heel', 'stalk': 'prowls behind', 'scout': 'ranges ahead', 'graze': 'grazes near', 'sentinel': 'keeps watch',
                'hover': 'circles above', 'swim': 'swims through the air'}


def write_doc(out, lang):
    """NATURES.md: every creature's skill and gift, by mod."""
    groups = [('Minecraft', 'minecraft:'), ('TaCZ Tycoon (the armed undead)', 'tacztycoon:'), ("Mowzie's Mobs", 'mowziesmobs:'),
              ("Alex's Mobs", 'alexsmobs:'), ('Any other mod (chosen from what the creature is)', 'archetype:')]
    lines = ['# Shadow natures', '',
             'Every creature bound into the legion keeps its own way of fighting and gains a **skill** (a move it uses by itself in a '
             'fight, on its own cooldown) and a **gift** (something it does for its caller outside the fight). Passive gifts work while '
             'the shadow is in the field, even sunk in your shadow; each kind counts once, however many shadows carry it. Touch your '
             'shadow (right-click), or use the Legion screen, for gifts you use by hand. Written by `tools/natures.py`.', '']
    for title, prefix in groups:
        keys = sorted(k for k in out if k.startswith(prefix))
        if not keys:
            continue
        lines += ['## ' + title, '', '| Creature | Skill | Gift | Temper |', '|---|---|---|---|']
        for k in keys:
            lk = 'nature.dusklegion.' + k.replace(':', '.')
            name = k.split(':')[1].replace('_', ' ')
            name = name[0].upper() + name[1:]
            art_txt = '**' + lang[lk + '.art'] + '**: ' + lang[lk + '.art.desc']
            gift_txt = '**' + lang[lk + '.gift'] + '**: ' + lang[lk + '.gift.desc']
            lines.append(f"| {name} | {art_txt} | {gift_txt} | {TEMPER_WORDS[out[k]['temper']]} |")
        lines.append('')
    with open(os.path.join(HERE, '..', 'NATURES.md'), 'w') as f:
        f.write('\n'.join(lines))


def main():
    out = {}
    lang = {}
    for key, (temper, a, g) in sorted(N.items()):
        lk = 'nature.dusklegion.' + key.replace(':', '.')
        out[key] = {'temper': temper,
                    'art': {k: v for k, v in a.items() if k not in ('name', 'words')},
                    'gift': {k: v for k, v in g.items() if k not in ('name', 'words')}}
        lang[lk + '.art'] = a['name']
        lang[lk + '.art.desc'] = words_for(a, N, ART_WORDS)
        lang[lk + '.gift'] = g['name']
        lang[lk + '.gift.desc'] = words_for(g, N, GIFT_WORDS)
    for t, w in {'heel': 'Keeps at your side.', 'stalk': 'Prowls a few steps behind you and watches your back.',
                 'scout': 'Ranges ahead of you, nose to the ground, and reports what it finds.',
                 'graze': 'Ambles about near you, at peace until the fight comes.',
                 'sentinel': 'Takes up a post near you and keeps watch outward.',
                 'hover': 'Circles above you.', 'swim': 'Swims through the air beside you.'}.items():
        lang['temper.dusklegion.' + t] = w
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, 'w') as f:
        json.dump(out, f, indent=1, sort_keys=True)
    with open(LANG) as f:
        cur = json.load(f)
    cur = {k: v for k, v in cur.items() if not k.startswith('nature.dusklegion.') and not k.startswith('temper.dusklegion.')}
    cur.update(lang)
    with open(LANG, 'w') as f:
        json.dump(dict(sorted(cur.items())), f, indent=2, ensure_ascii=False)
        f.write('\n')
    write_doc(out, lang)
    arts = sorted({v['art']['id'] for v in out.values()})
    gifts = sorted({v['gift']['id'] for v in out.values()})
    print(len(out), 'natures;', len(arts), 'arts:', ' '.join(arts))
    print(len(gifts), 'gifts:', ' '.join(gifts))


if __name__ == '__main__':
    main()
