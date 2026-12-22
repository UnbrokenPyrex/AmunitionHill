"""UI words for stances, natures, gifts and whispers (merged into dl_assets.LANG and en_us.json)."""
import json
import os

STRINGS = {
    'stance.dusklegion.lurk': 'In your shadow', 'stance.dusklegion.lurk.short': 'Lurk',
    'stance.dusklegion.lurk.desc': 'Your shadows wait sunk in your shadow. The moment a fight starts they rise out of the ground behind each foe; once it is over they sink back.',
    'stance.dusklegion.escort': 'Escort', 'stance.dusklegion.escort.short': 'Escort',
    'stance.dusklegion.escort.desc': 'Your shadows walk with you, each in its own way, and fall on anything that comes within 16 blocks.',
    'stance.dusklegion.hunt': 'Hunt', 'stance.dusklegion.hunt.short': 'Hunt',
    'stance.dusklegion.hunt.desc': 'Your shadows range wide and run down every hostile within 32 blocks of you, stepping through the dark to reach them.',
    'stance.dusklegion.guard': 'Guard', 'stance.dusklegion.guard.short': 'Guard',
    'stance.dusklegion.guard.desc': 'Your shadows hold the spot where you chose this, keep watch outward and defend everything within 20 blocks of it.',
    'stance.dusklegion.stand_down': 'Stand down', 'stance.dusklegion.stand_down.short': 'Hold',
    'stance.dusklegion.stand_down.desc': 'Your shadows walk with you but start no fights: they strike only what strikes you or them, or what you mark.',
    'screen.dusklegion.stance': 'STANCE',
    'screen.dusklegion.legion_line': 'Field %s / %s  ·  legion %s',
    'screen.dusklegion.art': 'Skill', 'screen.dusklegion.gift': 'Gift',
    'screen.dusklegion.rename_hint': 'Click to rename',
    'screen.dusklegion.state_reforming': 're-forming', 'screen.dusklegion.state_arisen': 'arisen',
    'screen.dusklegion.state_shadow': 'in your shadow', 'screen.dusklegion.state_out': 'out', 'screen.dusklegion.state_rest': 'resting',
    'screen.dusklegion.rise': 'Call up', 'screen.dusklegion.use_gift': 'Gift',
    'screen.dusklegion.legion_hint': 'Click a shadow to see its skill and its gift. Touch one of your shadows in the world to use its gift (sneak to touch it the ordinary way). Hold %s and turn the mouse wheel to change stance.',
    'message.dusklegion.stance': 'Your legion: %s',
    'message.dusklegion.into_shadow': '%s shadows wait in your shadow',
    'message.dusklegion.shadow_reborn': '%s bursts into ash and re-forms in your shadow',
    'message.dusklegion.shadow_down': '%s is struck down; it re-forms in your shadow in %ss',
    'message.dusklegion.arise': 'Arise. %s shadows answer',
    'message.dusklegion.totem': 'Your evoker takes the blow meant for you',
    'message.dusklegion.gift_trade': '%s waits beside you: touch it to trade',
    'message.dusklegion.gift_cleansed': '%s cleanses you (%s effects)',
    'message.dusklegion.gift_barter': '%s wants a gold ingot in your hand',
    'message.dusklegion.gift_smelt': 'Hold something to smelt, then touch %s',
    'message.dusklegion.gift_smelt_no': '%s cannot smelt that',
    'message.dusklegion.gift_wait': '%s needs %s s more',
    'message.dusklegion.gift_passive': "%s's gift, %s, works by itself",
    'container.dusklegion.pack': "%s's pack",
    'cast.dusklegion.no_legion': 'Your whole legion is already out or re-forming',
    'ability.dusklegion.arise': 'Arise',
    'ability.dusklegion.arise.desc': 'Every shadow of your legion that is not re-forming rises round you for thirty seconds, past the field limit. Your whole army, at once.',
    'ability.dusklegion.grave_tide': 'Grave Tide',
    'ability.dusklegion.grave_tide.desc': 'Hands of ash break the ground in a line the way you look, 16 blocks out: every hostile they reach is hurt (more with Might) and held fast for a few seconds (longer with Dominion).',
    'ability.dusklegion.eclipse': 'Eclipse',
    'ability.dusklegion.eclipse.desc': 'A dead sun burns over you for twelve seconds: your shadows within 24 blocks fight harder and mend, and every hostile within 16 blocks is weakened and shown through walls.',
    'message.dusklegion.tide': 'Grave Tide: %s held',
    'message.dusklegion.eclipse': 'Eclipse: the dead sun rises',
    'hud.dusklegion.armed': '1-4: use an ability  ·  wheel: stance',
    'whisper.dusklegion.sense': '%1$s senses %2$s × %3$s to the %4$s',
    'whisper.dusklegion.hostiles': 'hostiles',
    'whisper.dusklegion.lookout': '%1$s: %2$s, from the %3$s!',
    'whisper.dusklegion.guard': '%s moves to shield you',
    'whisper.dusklegion.night': '%s: the night is ours.',
    'whisper.dusklegion.present': '%s left something for you at dawn',
    'whisper.dusklegion.found': '%s brings you something it found',
    'whisper.dusklegion.grown': '%s has grown into a frog',
    'dir.dusklegion.north': 'north', 'dir.dusklegion.north_east': 'north-east', 'dir.dusklegion.east': 'east',
    'dir.dusklegion.south_east': 'south-east', 'dir.dusklegion.south': 'south', 'dir.dusklegion.south_west': 'south-west',
    'dir.dusklegion.west': 'west', 'dir.dusklegion.north_west': 'north-west',
    'guide.dusklegion.legion': 'Two shadows can be in the field from the start, one more every three levels and every four points of Dominion; Arise (level 35) calls the whole legion for a while. Shadows never hurt your side and keep their own way of fighting. Press %2$s to call them all or send them back. A shadow struck down re-forms in your shadow after a minute and comes back by itself.',
    'guide.dusklegion.stances.head': 'Stances',
    'guide.dusklegion.stances': 'Hold %1$s and turn the mouse wheel (or use the Legion tab). Lurk: they wait in your shadow and rise behind your foes when a fight starts. Escort: they walk with you. Hunt: they run down everything within 32 blocks. Guard: they hold the spot where you chose it. Hold: they fight only what strikes you or them.',
    'guide.dusklegion.natures.head': 'Skills and gifts',
    'guide.dusklegion.natures': 'Every creature has its own skill, which it uses by itself in a fight (a spider webs, an enderman steps behind its foe, a warden booms), and its own gift: milk from a cow, a pack on a donkey, your ender chest from an enderman, a horse to ride, eggs from a chicken, night vision from a bat. Passive gifts work while the shadow is in the field, even waiting in your shadow. Touch a shadow (or use the Legion tab) for its gift. Shadows step through the dark onto foes out of reach, make no sound, and do not show on your minimap.',
}

if __name__ == '__main__':
    here = os.path.dirname(os.path.abspath(__file__))
    lang = os.path.join(here, '..', 'src', 'main', 'resources', 'assets', 'dusklegion', 'lang', 'en_us.json')
    with open(lang) as f:
        cur = json.load(f)
    cur.update(STRINGS)
    with open(lang, 'w') as f:
        json.dump(dict(sorted(cur.items())), f, indent=2, ensure_ascii=False)
        f.write('\n')
    print('merged', len(STRINGS))
