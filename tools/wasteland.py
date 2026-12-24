"""
Base defence, world events and the apocalypse world (mod 7.13): block textures, item sprites, the parachute, the story
logs found in ruins, and the text for all of it. tools/datagen.py pulls this in; the 3D models live in models3d.py and the
structures in structures.py.
"""
import math
import random
from collections import OrderedDict

import numpy as np
from PIL import Image, ImageDraw

import textures as TX

R = 16  # block textures are 16x16, as Minecraft's own


def _rgba(h, a=255):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def _noise(seed, w, h, cell):
    rng = np.random.default_rng(seed)
    gw, gh = w // cell + 2, h // cell + 2
    g = Image.fromarray((rng.random((gh, gw)) * 255).astype(np.uint8), 'L').resize((w + cell, h + cell), Image.BICUBIC)
    return np.asarray(g, np.float32)[:h, :w] / 255.0


def _ramp(cols, t):
    c = np.array([_rgba(x)[:3] for x in cols], np.float32)
    t = np.clip(t, 0, 1) * (len(c) - 1)
    i = np.clip(t.astype(int), 0, len(c) - 2)
    f = (t - i)[..., None]
    return c[i] * (1 - f) + c[i + 1] * f


def _img(a):
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGBA')


# ------------------------------------------------------------------------------------------------- block textures
def _px(img, pts, col):
    for (x, y) in pts:
        if 0 <= x < img.width and 0 <= y < img.height:
            img.putpixel((x, y), _rgba(col) if isinstance(col, str) else col)


def sandbags():
    """Two courses of burlap sandbags, offset like bricks: woven sacking, dark seams, tied ends."""
    rng = np.random.default_rng(71)
    a = np.zeros((R, R, 4), np.float32)
    a[..., 3] = 255
    tone = 0.55 + (_noise(72, R, R, 4) - 0.5) * 0.3 + (rng.random((R, R)) - 0.5) * 0.12
    weave = ((np.arange(R)[None, :] + np.arange(R)[:, None]) % 2) * 0.05
    a[..., :3] = _ramp(['#3a301e', '#5e4e32', '#85704a', '#a68f63', '#c4ad80'], tone + weave)
    for row in range(2):
        y0 = row * 8
        off = 0 if row == 0 else 4
        for bx in range(-1, 3):
            x0 = bx * 8 + off
            for y in range(y0, y0 + 8):
                for x in range(max(0, x0), min(R, x0 + 8)):
                    u, v = (x - x0 - 3.5) / 4.0, (y - y0 - 3.0) / 4.0
                    a[y, x, :3] *= 1.12 - 0.45 * min(1.0, u * u * 0.6 + v * v)
            for y in range(y0, y0 + 8):
                if 0 <= x0 < R:
                    a[y, x0, :3] *= 0.5
            tx = x0 + 6
            if 0 <= tx < R:
                a[y0 + 3:y0 + 5, tx, :3] = np.array([150, 126, 84], np.float32)
        a[y0, :, :3] *= 0.55
        a[y0 + 7, :, :3] *= 0.45
    return _img(a)


def wooden_barricade():
    """Rough planks with two boards crossed over them, nailed."""
    a = np.zeros((R, R, 4), np.float32)
    a[..., 3] = 255
    rng = np.random.default_rng(81)
    for p in range(4):
        y0 = p * 4
        tone = 0.45 + (rng.random() - 0.5) * 0.25 + (_noise(82 + p, R, 4, 2) - 0.5) * 0.25
        grain = np.sin(np.arange(R)[None, :] * 0.9 + rng.random() * 6 + np.arange(4)[:, None] * 1.7) * 0.06
        a[y0:y0 + 4, :, :3] = _ramp(['#2a1a0c', '#4a2f17', '#6b4626', '#8a5f36', '#a87a48'], tone + grain)
        a[y0, :, :3] *= 0.6
        a[y0 + 3, :, :3] *= 0.75
    img = _img(a)
    for i in range(16):
        for (x, y) in ((i, 2 + i * 12 // 15), (i, 13 - i * 12 // 15)):
            _px(img, [(x, y - 1)], '#1c1008')
            _px(img, [(x, y)], '#7a5230')
            _px(img, [(x, y + 1)], '#5a3a20')
    _px(img, [(1, 2), (14, 2), (1, 13), (14, 13), (7, 7), (8, 8)], '#a0a6ae')
    _px(img, [(7, 8), (8, 7)], '#d8dde2')
    return img


def reinforced_concrete():
    """Grey poured concrete with a form-work seam, exposed rebar ends and a hazard edge at the foot."""
    a = np.zeros((R, R, 4), np.float32)
    a[..., 3] = 255
    rng = np.random.default_rng(91)
    tone = 0.5 + (_noise(92, R, R, 4) - 0.5) * 0.25 + (rng.random((R, R)) - 0.5) * 0.14
    a[..., :3] = _ramp(['#3b3d40', '#55585c', '#6e7176', '#888b90', '#a3a6ab'], tone)
    pits = rng.random((R, R)) < 0.06
    a[pits, :3] *= 0.72
    a[0, :, :3] *= 1.12
    a[7, :, :3] *= 0.72
    a[:, 0, :3] *= 1.08
    a[:, 15, :3] *= 0.75
    img = _img(a)
    for (x, y) in ((3, 3), (12, 3), (3, 11), (12, 11)):
        _px(img, [(x, y)], '#8a5a38')
        _px(img, [(x + 1, y), (x, y + 1)], '#5a3a24')
    _px(img, [(7, 2), (8, 3), (8, 4)], '#45484c')
    for x in range(R):
        _px(img, [(x, 14)], '#d8b43a' if (x // 2) % 2 == 0 else '#202020')
    return img


def barbed_wire():
    """Transparent: loose coils of galvanised wire with barbs (drawn on a crossed-planes model)."""
    img = Image.new('RGBA', (R, R), (0, 0, 0, 0))
    for cy, ph in ((5, 0.0), (11, 1.6)):
        prev = None
        for x in range(1, 15):
            y = int(round(cy + math.sin(x * 0.9 + ph) * 2.2))
            _px(img, [(x, y)], '#a9b2ba')
            _px(img, [(x, y + 1)], '#3a3f44')
            if prev is not None and abs(prev - y) > 1:
                _px(img, [(x, (prev + y) // 2)], '#8a939b')
            prev = y
        for x in (3, 8, 13):
            y = int(round(cy + math.sin(x * 0.9 + ph) * 2.2))
            _px(img, [(x - 1, y - 1), (x + 1, y + 1)], '#c9d1d8')
            _px(img, [(x - 1, y + 1), (x + 1, y - 1)], '#6e767e')
    for x in range(1, 15):
        _px(img, [(x, 15)], '#4a5056')
    return img


def steel_gate(top):
    """A riveted steel door half: a plate with rivets, a viewing slit with bars (top) or a hazard kick-plate (bottom)."""
    a = np.zeros((R, R, 4), np.float32)
    a[..., 3] = 255
    tone = 0.5 + (_noise(101 if top else 102, R, R, 4) - 0.5) * 0.2 + (np.random.default_rng(103).random((R, R)) - 0.5) * 0.08
    a[..., :3] = _ramp(['#1d2126', '#30363d', '#454c55', '#5d6670', '#7f8893'], tone)
    a[:, 0, :3] *= 0.6
    a[:, 15, :3] *= 0.55
    a[0, :, :3] *= 1.15 if top else 0.8
    a[15, :, :3] *= 0.7
    img = _img(a)
    for x in (2, 13):
        for y in range(2, 15, 4):
            _px(img, [(x, y)], '#c6cdd4')
    if top:
        for x in range(4, 12):
            for y in range(4, 8):
                img.putpixel((x, y), (0, 0, 0, 0))
        for x in (5, 7, 9, 11):
            for y in range(4, 8):
                _px(img, [(x, y)], '#2a2f35')
        for x in range(3, 13):
            _px(img, [(x, 3), (x, 8)], '#15181c')
        for y in range(3, 9):
            _px(img, [(3, y), (12, y)], '#15181c')
    else:
        for x in range(1, 15):
            for y in range(11, 14):
                _px(img, [(x, y)], '#d1ab33' if ((x + y) // 2) % 2 == 0 else '#1a1a1a')
        _px(img, [(11, 6), (12, 6), (11, 7), (12, 7)], '#15181c')
        _px(img, [(12, 6)], '#9aa3ac')
    return img


def steel_gate_item():
    img = Image.new('RGBA', (R, R), (0, 0, 0, 0))
    top, bot = steel_gate(True).resize((7, 7), Image.NEAREST), steel_gate(False).resize((7, 7), Image.NEAREST)
    img.paste(top, (5, 1))
    img.paste(bot, (5, 8))
    for y in range(1, 15):
        _px(img, [(4, y)], '#15181c')
        _px(img, [(12, y)], '#15181c')
    return img


def barbed_wire_item():
    return barbed_wire()


def parachute():
    """Canopy stripes (left half orange, right half off-white, over the top 3/4) and cord colour (bottom)."""
    img = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rectangle((0, 0, 15, 23), fill=_rgba('#d8642a'))
    d.rectangle((16, 0, 31, 23), fill=_rgba('#e6dfcc'))
    for y in range(0, 24, 6):
        d.line((0, y, 31, y), fill=_rgba('#00000000', 0), width=0)
        d.line((0, y, 15, y), fill=_rgba('#b8501e'))
        d.line((16, y, 31, y), fill=_rgba('#c8c0ac'))
    d.rectangle((0, 24, 31, 31), fill=_rgba('#3e3a2c'))
    return img


def field_radio():
    """A green military field radio: chunky case, dials, a handset on its cord and a whip antenna."""
    cv = TX.Canvas()
    cv.rect(3, 6, 12, 14, fill='m', hi='l', lo='d')             # case
    cv.rect(4, 7, 11, 9, fill='k', hi='o', lo='o')              # front panel
    cv.set(5, 8, 'G')
    cv.set(7, 8, 'a')
    cv.set(9, 8, 'r')                                            # dials and a lamp
    cv.line(4, 11, 11, 11, 'd')
    cv.set(5, 13, 'h')
    cv.set(6, 13, 'h')                                           # a switch
    cv.line(11, 5, 13, 1, 'l')                                   # antenna
    cv.set(13, 1, 'h')
    cv.rect(1, 9, 2, 13, fill='d', hi='m', lo='o')               # handset
    cv.outline()
    return cv.render(TX.pal('#0c120a', '#25331d', '#3c4f2c', '#56703f', '#7e9a5e', k='#050805', a='#c4a032',
                            extra={'G': '#5cff8a', 'r': '#ff5050'}))


def ammo_pouch():
    """An olive-drab canvas ammo pouch: three rounds tucked in loops on top, a flap with a brass snap, webbing straps."""
    cv = TX.Canvas()
    for x in (4, 7, 10):                                         # the rounds, standing in their loops
        cv.ascii(['C.', 'cC', 'AB', 'Aa'], ox=x, oy=1)
    cv.rect(3, 6, 12, 14, fill='m', hi='l', lo='d')             # pouch body
    cv.rect(2, 4, 13, 8, fill='l', hi='h', lo='d')              # flap over the top
    cv.set(2, 8, '.')
    cv.set(13, 8, '.')                                           # rounded flap corners
    cv.set(7, 7, 'A')
    cv.set(8, 7, 'B')                                            # brass snap
    cv.line(3, 11, 12, 11, 'w')                                  # a webbing strap with stitching
    for x in range(4, 12, 2):
        cv.set(x, 11, 'W')
    cv.line(4, 13, 11, 13, 'd')
    cv.outline()
    return cv.render(TX.pal('#11160c', '#2c3620', '#46552f', '#5f7140', '#7e9258', k='#090c06',
                            a='#8a6420', A='#c99a3a', B='#f1d27a', w='#30351f', W='#4b5235',
                            extra={'c': '#a24f2c', 'C': '#d97a4a'}))


def uav_uplink():
    """A rugged handheld uplink: a dark tablet with a green radar sweep, a stub antenna and a grip."""
    cv = TX.Canvas()
    cv.rect(2, 4, 13, 13, fill='m', hi='l', lo='d')             # rugged case
    cv.rect(3, 5, 12, 10, fill='k', hi='o', lo='o')             # screen
    for (x, y) in ((5, 6), (6, 6), (9, 6), (10, 6), (4, 7), (11, 7), (4, 8), (11, 8), (5, 9), (10, 9), (6, 9), (9, 9)):
        cv.set(x, y, 'g')                                         # the radar ring
    for (x, y) in ((8, 8), (9, 7), (10, 7)):
        cv.set(x, y, 'G')                                         # the sweep
    cv.set(7, 8, 'G')
    cv.set(6, 7, 'r')
    cv.set(10, 8, 'r')                                            # contacts
    cv.set(4, 12, 'a')
    cv.set(5, 12, 'a')
    cv.set(10, 12, 'h')
    cv.set(11, 12, 'h')                                           # buttons
    cv.line(12, 3, 14, 0, 'l')                                    # antenna
    cv.set(12, 4, 'o')
    cv.rect(6, 14, 9, 15, fill='d', hi='m', lo='o')               # grip
    cv.outline()
    return cv.render(TX.pal('#0a0c0a', '#22281e', '#363e2e', '#4c5640', '#6e7a5c', k='#040604', a='#c49a32',
                            extra={'g': '#1f6a32', 'G': '#5cff8a', 'r': '#ff4a3a'}))


def tactical_flashlight(on=False):
    """A black weapon light: a knurled body, a wide bezel and a lens (lit when on)."""
    cv = TX.Canvas()
    for i in range(9):                                            # the body runs diagonally, bezel up-right
        x, y = 3 + i, 12 - i
        cv.set(x, y, 'm')
        cv.set(x - 1, y, 'l' if i % 2 == 0 else 'm')
        cv.set(x, y + 1, 'd')
        cv.set(x + 1, y + 1, 'd')
    for w in range(-2, 3):                                        # bezel
        cv.set(12 + w, 4 + w, 'h' if abs(w) < 2 else 'm')
        cv.set(13 + w, 3 + w, 'L' if abs(w) < 2 else 'h')
    cv.set(14, 2, 'L')
    cv.rect(1, 13, 3, 14, fill='d', hi='m', lo='o')               # tail cap switch
    cv.set(2, 13, 'a')
    cv.outline()
    lens = '#fff6b0' if on else '#9aa6b0'
    return cv.render(TX.pal('#050505', '#1a1a1c', '#2c2c30', '#45454a', '#6a6a70', k='#020202', a='#c42020',
                            extra={'L': lens}))


# ------------------------------------------------------------------------------------------------- story logs
# Survivors' journals found in ruins, gas stations, roadblocks and quarantine camps. They tell the civilian side of the
# story the intel dossiers tell from the army's, and explain the world events.
LOGS = [
    ('Gas Station Ledger', 'R. Delgado',
     ['Day 1. Pumps dry by noon. Everyone heading for the hills says the army has a camp at the bridge.',
      'Day 2. The ones that came back from the bridge were not people any more. One still had the receipt for its fuel in its pocket.',
      'Day 4. They do not come for the food. They come for the rifle rack behind the counter. I have nailed it shut.']),
    ('Quarantine Camp, Medical Log', 'Dr. A. Mensah',
     ['Patient 41 arrived with a bite and a steel tag under the skin of the forearm. Patient 41 had never been bitten before Tuesday.',
      'The tag is warm. It hums at night, louder every seventh night, then it stops.',
      'We fenced the camp. The fence keeps nothing out. It only tells us which way they came in.']),
    ('Roadblock Watch Log', 'Cpl. J. Brandt',
     ['Orders: stop every vehicle. Turn everyone back. By the third day there was nobody left to turn back.',
      'Something drove the technical through the barricade at 0200. The driver was dead. The driver was steering.',
      'Sandbags stop rounds. Wire slows them down. Nothing slows them down on the seventh night.']),
    ('Pilot\'s Kneeboard', 'Lt. S. Okonkwo, Lifeline 6',
     ['Lifeline flights drop supply crates to anyone who pops a flare. Red smoke on landing so you can find them.',
      'The dead hear the parachute open. They go for the smoke. Get to the crate fast or not at all.',
      'Two birds went down this week. If you find the wreck, the cargo is yours. So are the passengers.']),
    ('Convoy Manifest', 'Unsigned',
     ['Convoy 12, six trucks, ammunition for the northern depots. Convoy 12 arrived at the northern depots on schedule.',
      'Nobody was alive in convoy 12. The cargo was all there. The guns on the technicals were warm.',
      'They drive our trucks now, with our cargo, on our roads. Take the trucks out and the cargo is still good.']),
    ('Child\'s Notebook', 'Mila, age 9',
     ['Dad says the hill with the big guns is the safest place in the world. He calls it Ammunition Hill.',
      'There is a bad place in the woods where the ground is purple and it breathes. Dad burned it with the rifle and it stopped.',
      'Dad says when we find the beacon we can go home. I asked where home is. He did not answer.']),
    ('Scavenger\'s Rules', 'Old Man Tibbs',
     ['1. Never loot a wreck that is still burning. 2. Never loot a crate with red smoke on it unless you can hold it.',
      '3. Strip every burnt-out truck you pass: plates, wheels, fuel, sometimes a working gun.',
      '4. On the seventh night they beat down wooden doors. Hang a steel one.']),
    ('Radio Operator\'s Notes', 'Unknown, Depot 9',
     ['Band is busy again. Crashes, drops, a nest out past the river. Same voice reading coordinates at the end of every hour.',
      'The voice is ours. It is the depot\'s own broadcast. Nobody in the depot is reading it.',
      'If you hear the radio crackle, write down where. Everything worth having is where the dead are going.']),
    ('Church Bulletin Board', 'Pastor E. Hale',
     ['Shelter in the crypt. Bring water. Bring a hammer for the doors.',
      'They broke the oak doors on the seventh night. The iron gate held. We are behind the iron gate.',
      'Whoever reads this: lights at night help. They do not like being seen.']),
    ('Final Entry', 'Sgt. M. Reyes',
     ['The last airframe still flies. Command says it will land where an Evac Beacon is lit, and only at first light.',
      'Everything on the map will come for the beacon the night you light it. Build the walls first. Then build them again.',
      'Hold the landing zone until dawn. That is the whole plan. That has always been the whole plan.']),
]


def log_nbt(i):
    title, author, pages = LOGS[i]
    import json
    esc = [json.dumps(json.dumps({'text': p})) for p in pages]
    return ('{title:' + json.dumps(title) + ',author:' + json.dumps(author) + ',generation:2,resolved:1b,pages:['
            + ','.join(esc) + ']}')


# ------------------------------------------------------------------------------------------------- text
LANG = OrderedDict({
    # defence blocks
    'block.tacztycoon.barbed_wire': 'Barbed Wire',
    'block.tacztycoon.barbed_wire.desc': 'Slows everything that walks into it and cuts hostile mobs. Mobs go round it while they can, '
                                         'so lay it to funnel a horde. Vehicles crush it.',
    'block.tacztycoon.sandbags': 'Sandbags',
    'block.tacztycoon.sandbags.desc': 'Cheap cover: stops bullets and shrugs off grenades.',
    'block.tacztycoon.wooden_barricade': 'Wooden Barricade',
    'block.tacztycoon.wooden_barricade.desc': 'Boards nailed over boards: a cheap wall that grenades barely scratch.',
    'block.tacztycoon.reinforced_concrete': 'Reinforced Concrete',
    'block.tacztycoon.reinforced_concrete.desc': 'Steel-reinforced concrete: explosions do not touch it.',
    'block.tacztycoon.steel_gate': 'Steel Gate',
    'block.tacztycoon.steel_gate.desc': 'A steel door you open by hand. Mobs cannot open it, and the horde cannot beat it down like a '
                                        'wooden door.',
    'block.tacztycoon.landmine': 'Landmine',
    'block.tacztycoon.landmine.desc': 'Goes off when a hostile mob or a zombie vehicle steps on it. Does not hurt your blocks. '
                                      'Players walk over it safely.',
    'block.tacztycoon.claymore': 'Claymore',
    'block.tacztycoon.claymore.desc': 'Faces the way you look when you place it. When a hostile mob walks into its 60-degree cone '
                                      '(6 blocks), it sprays fragments 9 blocks out that way. Anyone in front gets hit.',
    'block.tacztycoon.spotlight': 'Spotlight',
    'block.tacztycoon.spotlight.desc': 'Needs FE. At night and during waves it sweeps the dark, locks onto the nearest hostile mob '
                                       'it can see (40 blocks) and outlines it for everyone. Redstone switches it off.',
    # world events
    'block.tacztycoon.supply_crate': 'Supply Crate',
    'block.tacztycoon.supply_crate.desc': 'Event cargo. The first player to open it secures the event and its cash reward.',
    'block.tacztycoon.zombie_nest': 'Zombie Nest',
    'block.tacztycoon.zombie_nest.desc': 'Keeps sending armed undead while players are near. Destroy it.',
    'item.tacztycoon.ammo_pouch': 'Ammo Pouch',
    'item.tacztycoon.ammo_pouch.desc': 'Carries 9 ammo boxes. Keep it anywhere in your inventory: the gun in your hand reloads '
                                       'straight from it.',
    'item.tacztycoon.ammo_pouch.boxes': '%s / %s ammo boxes',
    'item.tacztycoon.ammo_pouch.line': '  %s: %s',
    'item.tacztycoon.ammo_pouch.unlimited': 'unlimited',
    'item.tacztycoon.ammo_pouch.any': 'Any ammo',
    'item.tacztycoon.ammo_pouch.hint': 'Right-click to open it, or right-click an ammo box onto it in your inventory.',
    'container.tacztycoon.ammo_pouch.boxes': 'Boxes',
    'container.tacztycoon.ammo_pouch.empty': 'Empty',
    'item.tacztycoon.field_radio': 'Field Radio',
    'item.tacztycoon.field_radio.desc': 'Lists the world events around you: where they are, how long they last and what they pay. '
                                        'Pick one for the HUD to point to.',
    'entity.tacztycoon.parachute_crate': 'Supply Drop',
    'entity.tacztycoon.wreck': 'Wreck',
    'event.tacztycoon.supply_drop': 'Supply Drop',
    'event.tacztycoon.crash_site': 'Crash Site',
    'event.tacztycoon.outbreak': 'Outbreak',
    'event.tacztycoon.convoy': 'Zombie Convoy',
    'message.tacztycoon.event.radio': '[Radio]',
    'message.tacztycoon.event.supply_drop': 'Lifeline 6, cargo away. Supply drop coming down %s m %s of you (%s, %s). '
                                            'Red smoke marks it, and the dead can see it too.',
    'message.tacztycoon.event.crash_site': 'Mayday, mayday: a helicopter is down %s m %s of you (%s, %s). '
                                           'The cargo survived the crash. Something is already heading there.',
    'message.tacztycoon.event.outbreak': 'Outbreak reported %s m %s of you (%s, %s). A nest is spawning armed undead. Destroy it.',
    'message.tacztycoon.event.convoy': 'Zombie convoy halted %s m %s of you (%s, %s). Armed vehicles guarding cargo. Take them out.',
    'message.tacztycoon.event.secured': '%s secured the %s (+%s).',
    'message.tacztycoon.event.expired': 'Lost contact with the %s.',
    'message.tacztycoon.event.nest_gone': 'The outbreak burned itself out.',
    'gui.tacztycoon.demand': 'IN DEMAND TODAY',
    'gui.tacztycoon.demand_sub': 'The dealer pays +%s%% for these',
    'tooltip.tacztycoon.in_demand': 'In demand today: +%s%%',
    'event.tacztycoon.bounty': 'Bounty Target',
    'event.tacztycoon.relay': 'Radio Relay',
    'message.tacztycoon.event.bounty': 'Priority target %s m %s of you (%s, %s): an armed-undead commander has made camp there with his guard. There is a price on his head.',
    'message.tacztycoon.event.relay': 'A radio relay came down %s m %s of you (%s, %s). Stand by it while it uplinks; its signal will draw the dead. Hold it and the net pays.',
    'bar.tacztycoon.bounty': 'Bounty: %s',
    'bar.tacztycoon.relay': 'Relay uplink %s%%',
    'bar.tacztycoon.relay_paused': 'Relay uplink %s%%: stand by the relay to carry on',
    'message.tacztycoon.wreck.scavenged': 'Stripped the wreck: %s items.',
    'message.tacztycoon.wreck.empty': 'Already picked clean.',
    'message.tacztycoon.wreck.burning': 'Still burning. Come back later.',
    'direction.tacztycoon.n': 'north', 'direction.tacztycoon.ne': 'north-east', 'direction.tacztycoon.e': 'east',
    'direction.tacztycoon.se': 'south-east', 'direction.tacztycoon.s': 'south', 'direction.tacztycoon.sw': 'south-west',
    'direction.tacztycoon.w': 'west', 'direction.tacztycoon.nw': 'north-west',
    'radio.tacztycoon.title': 'FIELD RADIO',
    'radio.tacztycoon.band': 'LIFELINE NET  41.25 MHz',
    'radio.tacztycoon.quiet': 'Nothing on the band. Supply drops, outbreaks and convoys come every quarter of an hour or so '
                              'between horde nights; you will hear it here first.',
    'radio.tacztycoon.track': 'Click to point the HUD here',
    'radio.tacztycoon.tracking': 'The HUD points here (click to stop)',
    'radio.tacztycoon.footer': 'The compass at the top of the screen points to the tracked event, or the nearest one.',
    'death.attack.tacztycoon.barbed_wire': '%1$s was caught on barbed wire',
    'death.attack.tacztycoon.barbed_wire.player': '%1$s was caught on barbed wire fighting %2$s',
    'death.attack.tacztycoon.claymore': '%1$s was in front of a claymore',
    'death.attack.tacztycoon.claymore.player': '%1$s was in front of a claymore fighting %2$s',
})

TIPS = [
    'From the second horde night the dead beat down wooden doors to get at you. Iron doors and Steel Gates hold.',
    'Sandbags and wooden barricades shrug off grenades; reinforced concrete does not even notice explosions.',
    'Barbed wire funnels a horde: mobs walk round it while they can. Put landmines and claymores where they come through.',
    'A spotlight on FE outlines every hostile mob it sees at night, for every player, through walls.',
    'Red smoke on the horizon is a supply drop. The dead go for it too: get there first.',
    'The Field Radio lists every world event around you. Click one and the compass at the top of the screen points to it.',
    'Burnt-out vehicles in ruins and roadblocks can be stripped once for parts, fuel and ammo. Use them.',
    'Destroy an outbreak\'s nest and the armed undead stop coming. It drops something worth the trouble.',
    'Survivors left journals in ruined houses, gas stations, roadblocks and quarantine camps. They know things.',
]
