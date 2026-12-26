"""The legion as an army: callings, Bond Arts, hatred, armed shadows. Names and words (merged into en_us.json) and the
Bond Arts advancement. Run from dusklegion/: python3 tools/army_data.py (dl_assets.py runs it too)."""
import json, os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources')
ASSETS = os.path.join(ROOT, 'assets', 'dusklegion')
DATA = os.path.join(ROOT, 'data', 'dusklegion')

CALLINGS = {
    'bulwark': ('Bulwark', 'The shield. Walks ahead of you and draws the foes onto itself: a Challenge every few seconds fixes the eyes of '
                'everything near it on it, and whatever strikes you it challenges and steps through the dark to. Takes blows lightly '
                '(a third less). When you are down to a few hearts it stands over you and challenges everything round you.'),
    'reaver': ('Reaver', 'The blade. Rage builds with every blow it gives and takes; full, it goes into a Frenzy: a war-cry that pulls the '
               'foes round it onto it, then eight seconds of quick strokes that hit 60% harder, cleave two more foes and drink part '
               'of each wound.'),
    'deadeye': ('Deadeye', 'The marksman. Keeps to the back, looses a lance of shadow at range (every third one a critical), and marks '
                'the strongest foe in sight: the whole legion hits it a quarter harder. Hand it a TaCZ gun and it fights with it.'),
    'mender': ('Mender', 'The healer. Keeps back, fights only what comes close, and goes to whoever of its side is hurt worst: knits their wounds (yours '
               'too), sends out a mending wave when several are hurt, and once a minute pulls a shadow about to fall back at a '
               'third of its health. Foes take its healing amiss.'),
    'arcanist': ('Arcanist', 'The caster. Strengthens up to three of its side in the fight (strength and speed), hexes the foe it '
                 'watches (slowed, weakened, 15% more hurt) and drops a dark nova on the thickest knot of foes (marked on the '
                 'ground first).'),
    'stalker': ('Stalker', 'The knife. Goes for the foes that go for the soft (shooters, casters, whatever is after your Menders and '
                'Deadeyes) and the hurt, strikes from behind for half again, slips aside from one blow in four and blinks to the '
                'next foe the moment one falls.'),
    'herald': ('Herald', 'The banner (Wraith rank or better). Its side fights 15% harder and takes 10% less within ten blocks of it, '
               'and when the legion is in the thick of it, it calls the Legion Charge.'),
}

BONDS = {
    'anvil_and_hammer': ('Anvil and Hammer', 'The Bulwark slams the foe still; the Reaver comes down on it for three times its blow, '
                         'and the shock throws back everything round it.'),
    'pinning_shot': ('Pinning Shot', 'The Bulwark challenges the foes round it and pins its target; the Deadeye looses a lance '
                     'straight through the line, hitting every foe on it for two and a half times.'),
    'aegis': ('Aegis', 'The Mender raises a dome of ward round the Bulwark for six seconds: foes are thrown out of it, and everyone '
              'of your side inside takes half.'),
    'pincer': ('Pincer', 'The Bulwark holds the foe; the Stalker comes out of the dark behind it for three times its blow, and '
               'finishes it outright if it is under a quarter of its health (not a master).'),
    'blood_pact': ('Blood Pact', 'The Mender pours life into the Reaver: half its health back and straight into a ten-second Frenzy.'),
    'unbound_fury': ('Unbound Fury', 'The Arcanist unbinds the Reaver: four seconds of spinning strokes that drag the foes round '
                     'it into them, drinking twice as deep.'),
    'hexfire_volley': ('Hexfire Volley', 'The Arcanist curses the Deadeye\'s shot: it bursts where it lands, twice its blow on '
                       'everything within four blocks, all of them hexed.'),
    'wellspring': ('Wellspring', 'The Mender and the Arcanist open a spring of healing for six seconds: your side inside heals, and '
                   'you are cleansed of every harm.'),
    'crossfire': ('Crossfire', 'Two Deadeyes fire at one foe from two sides at once: twice their blow each, and it staggers.'),
    'death_mark': ('Death Mark', 'The Deadeye marks the foe for death (the legion hits it half again, the Stalker twice); the Stalker '
                   'comes for it at once.'),
    'shadow_dance': ('Shadow Dance', 'Two Stalkers blink from foe to foe by turns, cutting through up to six of them.'),
    'legion_charge': ('Legion Charge', 'The Herald raises the banner: every shadow near it charges its foe, stronger and quicker for '
                      'five seconds, and so are you.'),
    'hold_the_line': ('Hold the Line', 'The Herald and the Bulwark: your side round them takes far less and gains a shield, and every '
                      'foe within eight blocks is challenged to the Bulwark.'),
    'black_requiem': ('Black Requiem', 'The Herald and the Arcanist: every foe within ten blocks is weakened, slowed and hexed; your '
                      'side is strengthened.'),
}

LANG = {
    'message.dusklegion.bond': '\u25c6 %s: %s',
    'message.dusklegion.last_rites': '%s pulls %s back from the dark',
    'message.dusklegion.calling_set': '%s takes up the calling of %s',
    'message.dusklegion.calling_rank': '%s is not yet ready to be a %s (it must be a %s)',
    'message.dusklegion.armed': '%s takes the %s',
    'message.dusklegion.disarmed': '%s hands back the %s',
    'message.dusklegion.no_hands': '%s has no hands for that',
    'message.dusklegion.armed_gun': '%s takes the gun',
    'message.dusklegion.disarmed_gun': '%s hands back the gun',
    'message.dusklegion.gear_back': '%s hands back %s pieces of gear',
    'system.dusklegion.head.bond': 'BOND ART',
    'system.dusklegion.bond_found': 'Your legion has found a Bond Art:',
    'system.dusklegion.bond_pair': '%s + %s',
    'system.dusklegion.bond_pair_any': '%s + any two fighting',
    'system.dusklegion.horde': 'A horde comes for you.',
    'system.dusklegion.horde_big': 'THE LEGION HOLDS THE LINE',
    'system.dusklegion.horde_hint': 'Challenges and war-cries reach half as far again until it is over.',
    'screen.dusklegion.calling_all': 'Calling (all of them):',
    'screen.dusklegion.calling_own': '(its own calling: a fifth better)',
    'screen.dusklegion.calling_click': 'Click to change.',
    'guide.dusklegion.callings.head': 'Callings',
    'guide.dusklegion.callings': 'Every shadow has a calling: its place in the battle line. Each creature takes to one (a golem '
                                 'or a ravager a Bulwark, a zombie a Reaver, a skeleton a Deadeye, a witch a Mender, an evoker an '
                                 'Arcanist, a spider a Stalker) and is a fifth better in it; click the calling on a shadow in the '
                                 'Legion tab to give it another (or on a stack, to give it to all of them). The letter over each '
                                 'of your shadows is its calling. The foes keep a tally of who hurts them and go for whoever they '
                                 'hate most, so a Bulwark can hold them off you and a Mender has to be protected.',
    'guide.dusklegion.bonds.head': 'Bond Arts',
    'guide.dusklegion.bonds': 'Two shadows of the right callings fighting near each other act as one now and then: a thread of dark '
                              'between them, then the blow. The System tells you the first time your legion finds each one. Sneak '
                              'and use a weapon or a piece of armour on one of your shadows to give it to it: a gun, a sword or an '
                              'axe needs a shadow with hands, armour fits any of them, and it gets the full worth of both '
                              '(enchantments too) and never drops them. Sneak and use an empty hand on it to take everything '
                              'back; a shadow you release hands its gear back as well.',
    'screen.dusklegion.arm': 'Give it what you hold',
    'screen.dusklegion.disarm': 'Take its gear back',
    'role.dusklegion.shield': 'Shieldbearer',
    'role.dusklegion.priest': 'Gate Priest',
    'role.dusklegion.bomber': 'Ashbound',
    'role.dusklegion.lurker': 'Lurker',
    'role.dusklegion.reflection': 'Reflection of a %s',
    'hall.dusklegion.pyre': 'the pyre (keep the dead off the fire)',
    'hall.dusklegion.mirror': 'the mirror hall (your own legion, turned)',
    'hall.dusklegion.lightless': 'the lightless hall (kindle the braziers)',
    'message.dusklegion.pyre': 'The pyre: the dead come for the fire. Keep them off it until the bars lift.',
    'message.dusklegion.pyre_left': 'Keep the pyre lit: %s \u00b7 %s%%',
    'message.dusklegion.pyre_out': 'The pyre goes out! Its spoils are lost, and more of them come.',
    'message.dusklegion.pyre_held': 'The pyre holds. The dead crumble.',
    'message.dusklegion.mirror': 'The mirror hall: the gate turns your own legion against you.',
    'message.dusklegion.lightless': 'The lightless hall: stand by the cold braziers to kindle them. Something moves in the dark.',
    'message.dusklegion.lightless_done': 'The light returns.',
    'advancements.dusklegion.bonds_five.title': 'One Will',
    'advancements.dusklegion.bonds_five.description': 'Find five Bond Arts',
}


def main():
    lang = dict(LANG)
    for k, (name, desc) in CALLINGS.items():
        lang['calling.dusklegion.' + k] = name
        lang['calling.dusklegion.' + k + '.desc'] = desc
    for k, (name, desc) in BONDS.items():
        lang['bond.dusklegion.' + k] = name
        lang['bond.dusklegion.' + k + '.desc'] = desc
    p = os.path.join(ASSETS, 'lang', 'en_us.json')
    cur = json.load(open(p))
    cur.update(lang)
    with open(p, 'w') as f:
        json.dump(dict(sorted(cur.items())), f, indent=2, ensure_ascii=False)
        f.write('\n')
    adv = os.path.join(DATA, 'advancements', 'main', 'bonds_five.json')
    with open(adv, 'w') as f:
        json.dump({'display': {'icon': {'item': 'minecraft:chain'}, 'title': {'translate': 'advancements.dusklegion.bonds_five.title'},
                               'description': {'translate': 'advancements.dusklegion.bonds_five.description'}, 'frame': 'goal',
                               'show_toast': True, 'announce_to_chat': True, 'hidden': False},
                   'criteria': {'done': {'trigger': 'minecraft:impossible'}}, 'parent': 'dusklegion:main/legion_five'}, f, indent=2)
        f.write('\n')


if __name__ == '__main__':
    main()
