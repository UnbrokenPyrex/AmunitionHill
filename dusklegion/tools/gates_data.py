"""Gates: the dungeon dimension, the spoils of each gate, its advancements, the gate's textures and its words.

Run on its own, or from dl_assets.py (which rebuilds everything).
"""
import json
import math
import os

import cairocffi as cairo
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, '..', 'src', 'main', 'resources')
DATA = os.path.join(RES, 'data', 'dusklegion')
ASSETS = os.path.join(RES, 'assets', 'dusklegion')


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        json.dump(obj, f, indent=2)
        f.write('\n')


def dimension():
    write(os.path.join(DATA, 'dimension_type', 'dungeon.json'), {
        'ultrawarm': False, 'natural': False, 'coordinate_scale': 1.0, 'has_skylight': False, 'has_ceiling': True,
        'ambient_light': 0.08, 'fixed_time': 18000, 'monster_spawn_light_level': 0, 'monster_spawn_block_light_limit': 0,
        'piglin_safe': False, 'bed_works': False, 'respawn_anchor_works': False, 'has_raids': False,
        'logical_height': 256, 'min_y': 0, 'height': 256, 'infiniburn': '#minecraft:infiniburn_overworld',
        'effects': 'minecraft:the_end'})
    write(os.path.join(DATA, 'dimension', 'dungeon.json'), {
        'type': 'dusklegion:dungeon',
        'generator': {'type': 'minecraft:flat', 'settings': {'biome': 'minecraft:the_void', 'features': False, 'lakes': False,
                                                              'layers': [], 'structure_overrides': []}}})


def item(name, weight, lo=1, hi=1, book=0):
    e = {'type': 'minecraft:item', 'name': name, 'weight': weight}
    fns = []
    if hi > 1:
        fns.append({'function': 'minecraft:set_count', 'count': {'min': lo, 'max': hi}})
    if book:
        fns.append({'function': 'minecraft:enchant_with_levels', 'levels': book, 'treasure': book >= 30})
    if fns:
        e['functions'] = fns
    return e


LOOT = {
    'pale': ((4, 6), [item('minecraft:iron_ingot', 20, 2, 6), item('minecraft:gold_ingot', 12, 1, 4), item('minecraft:bread', 10, 3, 6),
                      item('minecraft:arrow', 8, 8, 16), item('minecraft:emerald', 8, 1, 3), item('minecraft:book', 6, book=10),
                      item('dusklegion:umbra_draught', 10, 1, 2), item('minecraft:experience_bottle', 8, 2, 5)]),
    'amber': ((5, 7), [item('minecraft:gold_ingot', 16, 3, 8), item('minecraft:diamond', 8, 1, 2), item('minecraft:emerald', 10, 2, 5),
                       item('minecraft:book', 8, book=20), item('dusklegion:umbra_draught', 12, 1, 3), item('minecraft:golden_carrot', 10, 3, 6),
                       item('minecraft:experience_bottle', 8, 4, 8), item('minecraft:name_tag', 3)]),
    'crimson': ((5, 8), [item('minecraft:diamond', 12, 2, 4), item('minecraft:gold_block', 6), item('minecraft:book', 10, book=30),
                         item('minecraft:golden_apple', 8, 1, 2), item('dusklegion:umbra_draught', 12, 2, 4), item('dusklegion:tome_of_unmaking', 3),
                         item('minecraft:blaze_rod', 6, 2, 6), item('minecraft:experience_bottle', 8, 6, 12), item('minecraft:ancient_debris', 3)]),
    'violet': ((6, 8), [item('minecraft:diamond', 12, 3, 6), item('minecraft:emerald_block', 6, 1, 2), item('minecraft:book', 12, book=30),
                        item('minecraft:golden_apple', 8, 2, 3), item('minecraft:enchanted_golden_apple', 2), item('minecraft:totem_of_undying', 4),
                        item('dusklegion:umbra_draught', 12, 3, 5), item('dusklegion:tome_of_unmaking', 5), item('minecraft:netherite_scrap', 6, 1, 2),
                        item('minecraft:ender_pearl', 6, 4, 8), item('minecraft:shulker_shell', 4, 1, 2)]),
    'black': ((7, 9), [item('minecraft:diamond_block', 8, 1, 2), item('minecraft:netherite_ingot', 5), item('minecraft:netherite_scrap', 8, 2, 4),
                       item('minecraft:enchanted_golden_apple', 5), item('minecraft:totem_of_undying', 6), item('minecraft:book', 12, book=30),
                       item('dusklegion:umbra_draught', 12, 4, 6), item('dusklegion:tome_of_unmaking', 8), item('minecraft:nether_star', 2),
                       item('minecraft:echo_shard', 6, 2, 4), item('minecraft:experience_bottle', 8, 16, 32)]),
}


def loot():
    for tier, ((lo, hi), entries) in LOOT.items():
        write(os.path.join(DATA, 'loot_tables', 'chests', f'gate_{tier}.json'), {
            'type': 'minecraft:chest',
            'pools': [{'rolls': {'min': lo, 'max': hi}, 'entries': entries},
                      {'rolls': 1, 'entries': [item('dusklegion:umbra_draught', 1)]},
                      # the gate's sigil: feed it to a shadow
                      {'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': 'dusklegion:gate_sigil', 'functions': [
                          {'function': 'minecraft:set_nbt', 'tag': '{Tier:%d}' % TIERS.index(tier)}]}]}]})


TIERS = ['pale', 'amber', 'crimson', 'violet', 'black']


def sigil():
    """The Gate Sigil: a dark stone disc in a bronze rim (layer 0) and its rune (layer 1, white: tinted with the gate's colour)."""
    S = 256
    out = os.path.join(ASSETS, 'textures', 'item')
    os.makedirs(out, exist_ok=True)

    def down(surf):
        buf = surf.get_data()
        arr = np.frombuffer(buf, np.uint8).reshape(S, S, 4).copy()
        img = Image.fromarray(arr[:, :, [2, 1, 0, 3]], 'RGBA')
        # unpremultiply
        a = np.asarray(img).astype(np.float32)
        al = a[:, :, 3:4] / 255.0
        a[:, :, :3] = np.where(al > 0, a[:, :, :3] / np.maximum(al, 1e-6), 0)
        img = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGBA')
        return img.resize((16, 16), Image.LANCZOS)

    surf = cairo.ImageSurface(cairo.FORMAT_ARGB32, S, S)
    c = cairo.Context(surf)
    c.translate(128, 128)
    c.arc(0, 0, 118, 0, 2 * math.pi); c.set_source_rgb(0.04, 0.03, 0.05); c.fill()
    g = cairo.LinearGradient(0, -110, 0, 110)
    g.add_color_stop_rgb(0, 0.87, 0.73, 0.51); g.add_color_stop_rgb(0.5, 0.62, 0.45, 0.27); g.add_color_stop_rgb(1, 0.27, 0.2, 0.14)
    c.arc(0, 0, 108, 0, 2 * math.pi); c.set_source(g); c.fill()
    g = cairo.RadialGradient(-20, -30, 10, 0, 0, 100)
    g.add_color_stop_rgb(0, 0.26, 0.24, 0.3); g.add_color_stop_rgb(1, 0.08, 0.07, 0.1)
    c.arc(0, 0, 88, 0, 2 * math.pi); c.set_source(g); c.fill()
    for i in range(8):
        a = i * math.pi / 4
        c.arc(math.cos(a) * 98, math.sin(a) * 98, 7, 0, 2 * math.pi); c.set_source_rgb(1.0, 0.86, 0.6); c.fill()
    down(surf).save(os.path.join(out, 'gate_sigil.png'))

    # the rune, drawn by hand at 16 x 16: a gate (an upright ring) with its seam of light down the middle
    rune = ['................',
            '................',
            '................',
            '.......##.......',
            '......#..#......',
            '.....#.##.#.....',
            '.....#.##.#.....',
            '.....#.##.#.....',
            '.....#.##.#.....',
            '.....#.##.#.....',
            '......#..#......',
            '.......##.......',
            '................',
            '................',
            '................',
            '................']
    arr = np.zeros((16, 16, 4), np.uint8)
    for y, row in enumerate(rune):
        for x, ch in enumerate(row):
            if ch == '#':
                arr[y, x] = (255, 255, 255, 255)
    Image.fromarray(arr, 'RGBA').save(os.path.join(out, 'gate_sigil_rune.png'))
    write(os.path.join(ASSETS, 'models', 'item', 'gate_sigil.json'), {
        'parent': 'minecraft:item/generated',
        'textures': {'layer0': 'dusklegion:item/gate_sigil', 'layer1': 'dusklegion:item/gate_sigil_rune'}})


def advancements():
    adv = os.path.join(DATA, 'advancements', 'main')
    for name, icon, frame, parent in (('gate_cleared', 'minecraft:ender_eye', 'goal', 'awaken'),
                                      ('gate_black', 'minecraft:crying_obsidian', 'challenge', 'gate_cleared')):
        write(os.path.join(adv, name + '.json'), {
            'display': {'icon': {'item': icon}, 'title': {'translate': f'advancements.dusklegion.{name}.title'},
                        'description': {'translate': f'advancements.dusklegion.{name}.description'}, 'frame': frame,
                        'show_toast': True, 'announce_to_chat': True, 'hidden': False},
            'criteria': {'done': {'trigger': 'minecraft:impossible'}}, 'parent': f'dusklegion:main/{parent}'})


def textures():
    """The gate: a swirl (white, tinted in game), a glowing ring, and a soft beam."""
    tex = os.path.join(ASSETS, 'textures', 'entity')
    os.makedirs(tex, exist_ok=True)
    S = 256
    yy, xx = np.mgrid[0:S, 0:S].astype(np.float32)
    dx, dy = (xx - S / 2 + 0.5) / (S / 2), (yy - S / 2 + 0.5) / (S / 2)
    r = np.hypot(dx, dy)
    a = np.arctan2(dy, dx)
    # swirl: five arms winding in, brightest toward the rim, a dark well in the middle
    arms = 0.5 + 0.5 * np.cos(5 * a + 9.0 * np.log(r + 0.05))
    arms = arms ** 2.2
    body = np.clip(1.0 - r, 0, 1) ** 0.4 * (r < 1)
    well = np.clip((r - 0.12) / 0.35, 0, 1)
    lum = np.clip(0.25 + 0.75 * arms, 0, 1) * well
    alpha = np.clip(body * (0.55 + 0.45 * arms), 0, 1)
    img = np.zeros((S, S, 4), np.uint8)
    img[..., 0] = img[..., 1] = img[..., 2] = (lum * 255).astype(np.uint8)
    img[..., 3] = (alpha * 255).astype(np.uint8)
    Image.fromarray(img, 'RGBA').resize((128, 128), Image.LANCZOS).save(os.path.join(tex, 'gate_swirl.png'))
    # ring: a bright band at the rim fading both ways, with flickers
    band = np.exp(-((r - 0.9) / 0.07) ** 2) + 0.35 * np.exp(-((r - 0.9) / 0.2) ** 2)
    flick = 0.92 + 0.08 * np.cos(11 * a) * np.cos(5 * a + 1.3)
    v = np.clip(band * flick, 0, 1)
    ring = np.zeros((S, S, 4), np.uint8)
    ring[..., 0] = ring[..., 1] = ring[..., 2] = (v * 255).astype(np.uint8)
    ring[..., 3] = (v * 255).astype(np.uint8)
    Image.fromarray(ring, 'RGBA').resize((128, 128), Image.LANCZOS).save(os.path.join(tex, 'gate_ring.png'))
    # beam: bright down the middle, fading to the sides and toward the top
    H, W = 128, 16
    by, bx = np.mgrid[0:H, 0:W].astype(np.float32)
    side = np.exp(-((bx - W / 2 + 0.5) / (W * 0.22)) ** 2)
    up = (by / H) ** 1.5
    bv = np.clip(side * up, 0, 1)
    beam = np.zeros((H, W, 4), np.uint8)
    beam[..., 0] = beam[..., 1] = beam[..., 2] = (bv * 255).astype(np.uint8)
    beam[..., 3] = (bv * 255).astype(np.uint8)
    Image.fromarray(beam, 'RGBA').save(os.path.join(tex, 'gate_beam.png'))


STRINGS = {
    'entity.dusklegion.gate': 'Gate',
    'gate.dusklegion.pale': 'Pale Gate', 'gate.dusklegion.amber': 'Amber Gate', 'gate.dusklegion.crimson': 'Crimson Gate',
    'gate.dusklegion.violet': 'Violet Gate', 'gate.dusklegion.black': 'Black Gate',
    'banner.dusklegion.gate_open': '%s OPENS',
    'banner.dusklegion.gate_open_sub': '%1$s blocks %2$s  ·  level %3$s+  ·  open %4$s min  ·  nothing comes out',
    'banner.dusklegion.gate_enter': '%s',
    'banner.dusklegion.gate_enter_sub': "%1$s waits past %2$s halls  ·  a hall's bars lift when its dead are gone",
    'banner.dusklegion.gate_clear': 'GATE CLEARED',
    'banner.dusklegion.gate_clear_sub': '%1$s falls  ·  +%2$s experience  ·  spoils in the hall  ·  closes in %3$s min',
    'boss.dusklegion.master': '%1$s, master of the %2$s',
    'message.dusklegion.room_cleared': 'The bars lift',
    'message.dusklegion.gate_closing': 'The gate is closing: it lets you out',
    'hud.dusklegion.gate': '%1$s  ·  %2$s m %3$s  ·  %4$s',
    'hud.dusklegion.gate_inside': '%1$s  ·  halls %2$s / %3$s  ·  closes in %4$s',
    'hud.dusklegion.gate_cleared': '%1$s cleared  ·  closes in %2$s',
    'advancements.dusklegion.gate_cleared.title': 'Through the Gate',
    'advancements.dusklegion.gate_cleared.description': "Defeat a gate's master",
    'advancements.dusklegion.gate_black.title': 'Nothing Waits Below',
    'advancements.dusklegion.gate_black.description': 'Clear a Black Gate',
    'guide.dusklegion.gates.head': 'Gates',
    'guide.dusklegion.gates': 'Now and then a gate opens somewhere near you: a ring of swirling dark with a light above it, its colour its strength (Pale, Amber, Crimson, Violet, Black). The HUD shows the nearest and how long it stays open. Walk in: a dungeon of halls waits, each sealing behind you until its dead are gone, and the master at the end. Beat it for spoils, experience, and its echo. Some halls are different: a named lieutenant guards one, a quiet shrine blesses each of you once (use its altar, or crouch beside it), and a vault opens in another once its dead are gone. A gate may carry omens: Frenzied, Ironclad, Swarming, Dreadful or Gilded. A gate closes when its time is up and nothing ever comes out of it. The way-out gate in the first hall takes you back.',
    'hud.dusklegion.omens': 'Omens:',
    'omen.dusklegion.frenzied': 'Frenzied',
    'omen.dusklegion.ironclad': 'Ironclad',
    'omen.dusklegion.swarming': 'Swarming',
    'omen.dusklegion.dreadful': 'Dreadful',
    'omen.dusklegion.gilded': 'Gilded',
    'omen.dusklegion.frenzied.desc': 'Its dead move faster and hit harder',
    'omen.dusklegion.ironclad.desc': 'Its dead are armoured',
    'omen.dusklegion.swarming.desc': 'More dead in every hall, each a little weaker',
    'omen.dusklegion.dreadful.desc': 'Its master is half as strong again and brings two more',
    'omen.dusklegion.gilded.desc': 'Half as much experience again, and a second chest of spoils',
    'message.dusklegion.lieutenant_falls': 'The lieutenant falls  ·  +%s experience',
    'message.dusklegion.vault_opens': 'A vault opens where the dead fell',
    'message.dusklegion.shrine': 'The shrine grants you %s',
    'message.dusklegion.shrine_spent': 'The shrine has given you all it has',
    'blessing.dusklegion.might': 'Might (strength and haste, 4 minutes)',
    'blessing.dusklegion.warding': 'Warding (resistance and a shield of absorption)',
    'blessing.dusklegion.swiftness': 'Swiftness (speed and a lighter step, 4 minutes)',
    'blessing.dusklegion.mending': 'Mending (healed whole, and more)',
    'blessing.dusklegion.umbra': 'Umbra (your Umbra refilled)',
    'entity.dusklegion.pale_knight': 'The Pale Knight',
    'entity.dusklegion.sunscarred': 'The Sunscarred',
    'entity.dusklegion.hollow_choir': 'The Hollow Choir',
    'entity.dusklegion.choir_orb': 'Choir Orb',
    'entity.dusklegion.red_maw': 'Varkath, the Red Maw',
    'entity.dusklegion.gate_watcher': 'Watcher',
    'message.dusklegion.watchers': 'The statues stir. They move only while no one looks at them.',
    'message.dusklegion.runes': 'The runes in the floor wake. Step off them when they light.',
    'entity.dusklegion.nhaal': 'Nhaal, Who Waits Below',
    'key.dusklegion.dash': 'Dash (no blow lands during it)',
    'message.dusklegion.dash_umbra': 'Not enough Umbra to dash',
    'system.dusklegion.head.level_up': 'LEVEL UP',
    'system.dusklegion.head.notice': 'NOTIFICATION',
    'system.dusklegion.head.rank': 'RANK UP',
    'system.dusklegion.head.quest': 'QUEST INFO',
    'system.dusklegion.head.quest_done': 'QUEST COMPLETE',
    'system.dusklegion.head.warning': 'WARNING',
    'system.dusklegion.head.penalty': 'PENALTY',
    'system.dusklegion.level_up': 'You have leveled up.',
    'system.dusklegion.level': 'Level %s',
    'system.dusklegion.points': '+%s stat points to spend (J)',
    'system.dusklegion.skill': 'You have acquired a new skill:',
    'system.dusklegion.skill_hint': 'Set it on your ability bar in the Legion screen (J).',
    'system.dusklegion.rank': 'Your hunter rank has risen.',
    'system.dusklegion.rank_name': '%s-Rank Hunter',
    'system.dusklegion.quest_new': 'A daily quest has arrived.',
    'system.dusklegion.quest_name': 'Discipline of the Dusk',
    'system.dusklegion.quest_tasks': 'Sprint %s m  \u00B7  Defeat %s hostiles  \u00B7  Crouch %s times  \u00B7  Jump %s times',
    'system.dusklegion.quest_warn': 'Leave it unfinished and the Hunter\'s Fatigue will follow.',
    'system.dusklegion.quest_done': 'The daily quest is complete.',
    'system.dusklegion.reward_xp': '+%s experience',
    'system.dusklegion.reward_points': '+%s stat point(s)',
    'system.dusklegion.streak': '%s days in a row',
    'system.dusklegion.quest_failed': 'The daily quest was not completed in time.',
    'system.dusklegion.penalty_name': "The Hunter's Fatigue",
    'system.dusklegion.penalty': 'Slowed and weakened for five minutes.',
    'system.dusklegion.boss': 'The master of this gate awakens.',
    'system.dusklegion.boss_hint': 'Read the ground. Dash through its blows (Left Alt).',
    'system.dusklegion.rage': '%s rages',
    'system.dusklegion.rage_hint': 'Its moves grow worse. Keep clear while it roars.',
    'system.dusklegion.tracker': 'DAILY QUEST',
    'system.dusklegion.quest_where': 'Follow it in the Legion screen (%s), on the Quests tab.',
    'screen.dusklegion.quest_none': 'The System has no quest for you yet. From level 2 a daily quest arrives every day.',
    'screen.dusklegion.quest_title': 'Daily Quest: %s',
    'screen.dusklegion.quest_streak': 'Streak: %s day(s) in a row',
    'screen.dusklegion.quest_done': 'COMPLETE. The next one comes with the next day.',
    'screen.dusklegion.quest_time': 'Time left %s',
    'screen.dusklegion.quest_reward': 'Reward: +%s XP, +%s point(s)',
    'screen.dusklegion.stack_back': 'All',
    'screen.dusklegion.stack_back_tip': 'Back to the whole legion',
    'screen.dusklegion.stack_out': '%s out',
    'screen.dusklegion.stack_line': '%s out, %s resting',
    'screen.dusklegion.stack_best': 'Strongest: %s (%s)',
    'screen.dusklegion.stack_open': 'Click to open the stack',
    'screen.dusklegion.stack_hint': 'Click one to see it and give it orders.',
    'screen.dusklegion.summon_these': 'Summon these',
    'screen.dusklegion.dismiss_these': 'Dismiss these',
    'system.dusklegion.tracker_done': 'COMPLETE',
    'system.dusklegion.task.sprint': 'Sprint (metres)',
    'system.dusklegion.task.kills': 'Defeat hostiles',
    'system.dusklegion.task.crouch': 'Crouch',
    'system.dusklegion.task.jumps': 'Jump',
    'guide.dusklegion.system.head': 'The System',
    'guide.dusklegion.system': 'The System speaks in blue windows: a level gained, a skill acquired, a rank risen, a warning. Your hunter rank rises with your level: E, then D at 10, C at 20, B at 35, A at 50, S at 70. Every in-game day a daily quest arrives (Discipline of the Dusk): sprint, defeat hostiles, crouch and jump so many times; follow it on the Quests tab of the Legion screen (J). Finish it in time for experience and a stat point (two every seventh day in a row). Let it run out and the Hunter\'s Fatigue follows: five minutes slowed and weakened.',
    'guide.dusklegion.bosses.head': 'Masters',
    'guide.dusklegion.bosses': 'Every gate\'s master is fought like a souls boss: each move shows on the ground before it lands (a circle, a cone, a line, a racing ring to jump, a ring with a safe middle). Step out, or Dash (Left Alt) through the blow: for a moment nothing touches you. After each move it stands open: hit it then to break its poise and it staggers to a knee, taking more damage. Below half its health it rages (it cannot be hurt while it roars) and fights harder; Nhaal, the Black gate\'s master, rages twice.',
    'item.dusklegion.gate_sigil': 'Gate Sigil',
    'item.dusklegion.gate_sigil.tier': '%s Sigil',
    'item.dusklegion.gate_sigil.desc': "Taken from a gate's master. Use it on one of your shadows: it drinks the gate's strength.",
    'item.dusklegion.gate_sigil.worth': 'Worth %s kills toward a shadow\'s next rank',
    'message.dusklegion.sigil_fed': '%1$s drinks the sigil  ·  %2$s kills  ·  %3$s',
    'message.dusklegion.sigil_full': '%s is already a Dread: the sigil has nothing to give it',
}


def lang():
    path = os.path.join(ASSETS, 'lang', 'en_us.json')
    with open(path) as f:
        cur = json.load(f)
    cur.update(STRINGS)
    with open(path, 'w') as f:
        json.dump(dict(sorted(cur.items())), f, indent=2, ensure_ascii=False)
        f.write('\n')


def main():
    dimension()
    loot()
    advancements()
    textures()
    sigil()
    lang()
    print('gates: dimension, loot, advancements, textures, words')


if __name__ == '__main__':
    main()
