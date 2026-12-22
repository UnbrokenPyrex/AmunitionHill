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

R = 32  # block textures are 32x32 (two texels per model pixel, like the machines)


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
def sandbags():
    """Two courses of burlap sandbags, offset like bricks: woven sacking, dark seams, tied ends."""
    rng = np.random.default_rng(71)
    a = np.zeros((R, R, 4), np.float32)
    a[..., 3] = 255
    tone = 0.5 + (_noise(72, R, R, 6) - 0.5) * 0.35 + (rng.random((R, R)) - 0.5) * 0.12
    weave = ((np.arange(R)[None, :] + np.arange(R)[:, None]) % 2) * 0.06
    a[..., :3] = _ramp(['#3a301e', '#5e4e32', '#85704a', '#a68f63', '#c4ad80'], tone + weave)
    for row in range(2):
        y0 = row * 16
        off = 0 if row == 0 else 8
        # rounded bag: shade toward the edges of each 16x16 bag
        for bx in range(-1, 3):
            x0 = bx * 16 + off
            for y in range(y0, y0 + 16):
                for x in range(max(0, x0), min(R, x0 + 16)):
                    u, v = (x - x0 - 7.5) / 8.0, (y - y0 - 7.5) / 8.0
                    d = u * u * 0.6 + v * v
                    a[y, x, :3] *= 1.08 - 0.42 * min(1.0, d)
            for y in range(y0, y0 + 16):
                for x in (x0, x0 + 15):
                    if 0 <= x < R:
                        a[y, x, :3] *= 0.45
            # the tied end with a bit of string
            tx = x0 + 13
            if 0 <= tx < R - 1:
                a[y0 + 6:y0 + 10, tx:tx + 2, :3] = np.array([150, 126, 84], np.float32)
                a[y0 + 7, tx:tx + 2, :3] = np.array([92, 70, 44], np.float32)
        a[y0, :, :3] *= 0.5
        a[min(R - 1, y0 + 15), :, :3] *= 0.4
    # a few stains and a stencilled stripe
    st = _noise(73, R, R, 4) > 0.78
    a[st, :3] *= 0.8
    return _img(a)


def wooden_barricade():
    """Rough planks nailed side by side with two boards crossed over them and nail heads."""
    a = np.zeros((R, R, 4), np.float32)
    a[..., 3] = 255
    rng = np.random.default_rng(81)
    for p in range(4):
        y0 = p * 8
        tone = 0.45 + (rng.random() - 0.5) * 0.25 + (_noise(82 + p, R, 8, 3) - 0.5) * 0.3
        grain = np.sin(np.arange(R)[None, :] * 0.7 + rng.random() * 6 + np.arange(8)[:, None] * 1.7) * 0.06
        a[y0:y0 + 8, :, :3] = _ramp(['#2a1a0c', '#4a2f17', '#6b4626', '#8a5f36', '#a87a48'], tone + grain)
        a[y0, :, :3] *= 0.55
        a[y0 + 7, :, :3] *= 0.7
    img = _img(a)
    d = ImageDraw.Draw(img)
    for (x0, y0, x1, y1) in ((-2, 3, 34, 27), (-2, 27, 34, 3)):
        d.line((x0, y0, x1, y1), fill=_rgba('#1c1008'), width=7)
        d.line((x0, y0, x1, y1), fill=_rgba('#7a5230'), width=5)
        d.line((x0, y0 - 1, x1, y1 - 1), fill=_rgba('#9a6c40'), width=1)
    for (x, y) in ((4, 5), (27, 5), (4, 25), (27, 25), (15, 15), (12, 1), (20, 30)):
        d.rectangle((x, y, x + 1, y + 1), fill=_rgba('#9aa0a8'))
        d.point((x, y), fill=_rgba('#d8dde2'))
    return img


def reinforced_concrete():
    """Grey poured concrete with form-work seams, exposed rebar ends, a bolted corner plate and hairline cracks."""
    a = np.zeros((R, R, 4), np.float32)
    a[..., 3] = 255
    rng = np.random.default_rng(91)
    tone = 0.5 + (_noise(92, R, R, 5) - 0.5) * 0.25 + (rng.random((R, R)) - 0.5) * 0.14
    a[..., :3] = _ramp(['#3b3d40', '#55585c', '#6e7176', '#888b90', '#a3a6ab'], tone)
    pits = rng.random((R, R)) < 0.05
    a[pits, :3] *= 0.7
    for y in (0, 15, 16, 31):
        a[y, :, :3] *= 0.72
    for x in (0, 31):
        a[:, x, :3] *= 0.75
    img = _img(a)
    d = ImageDraw.Draw(img)
    for (x, y) in ((7, 7), (24, 7), (7, 23), (24, 23)):
        d.ellipse((x - 2, y - 2, x + 1, y + 1), fill=_rgba('#5a3a24'), outline=_rgba('#2e1d12'))
        d.point((x - 1, y - 1), fill=_rgba('#8a5a38'))
    d.line((12, 2, 15, 8, 13, 12), fill=_rgba('#45484c'), width=1)
    d.line((20, 26, 23, 30), fill=_rgba('#45484c'), width=1)
    # a yellow-black hazard edge at the bottom
    for x in range(R):
        if (x // 4) % 2 == 0:
            d.point((x, 30), fill=_rgba('#d8b43a'))
            d.point((x, 29), fill=_rgba('#c4a032'))
    return img


def barbed_wire():
    """Transparent: loose coils of galvanised wire with barbs (drawn on a crossed-planes model)."""
    img = Image.new('RGBA', (R, R), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    for ring, (cy, r, ph) in enumerate(((11, 9, 0.0), (21, 9, 1.4))):
        pts = []
        for i in range(0, 61):
            t = i / 60.0 * math.tau * 2.2 + ph
            x = 2 + i * 28 / 60.0
            y = cy + math.sin(t) * r * 0.55
            pts.append((x, y))
        d.line(pts, fill=_rgba('#3a3f44'), width=2)
        d.line([(x, y - 0.6) for x, y in pts], fill=_rgba('#a9b2ba'), width=1)
        for i in range(4, 60, 9):
            x, y = pts[i]
            d.line((x - 2, y - 2, x + 2, y + 2), fill=_rgba('#c9d1d8'), width=1)
            d.line((x - 2, y + 2, x + 2, y - 2), fill=_rgba('#6e767e'), width=1)
    d.line((1, 30, 31, 30), fill=_rgba('#4a5056'), width=1)
    return img


def steel_gate(top):
    """A riveted steel door half: plate panels, a viewing slit with bars (top) or a hazard kick-plate (bottom)."""
    a = np.zeros((R, R, 4), np.float32)
    a[..., 3] = 255
    tone = 0.5 + (_noise(101 if top else 102, R, R, 5) - 0.5) * 0.2 + (np.random.default_rng(103).random((R, R)) - 0.5) * 0.08
    a[..., :3] = _ramp(['#1d2126', '#30363d', '#454c55', '#5d6670', '#7f8893'], tone)
    a[:, :2, :3] *= 0.6
    a[:, -2:, :3] *= 0.55
    a[:2, :, :3] *= 1.15 if top else 0.8
    a[-2:, :, :3] *= 0.7
    img = _img(a)
    d = ImageDraw.Draw(img)
    for x in (5, 26):
        for y in range(4, 30, 6):
            d.rectangle((x, y, x + 1, y + 1), fill=_rgba('#8d969f'))
            d.point((x, y), fill=_rgba('#c6cdd4'))
    if top:
        d.rectangle((9, 9, 22, 15), fill=(0, 0, 0, 0))
        for x in range(10, 22, 3):
            d.line((x, 9, x, 15), fill=_rgba('#2a2f35'), width=1)
        d.rectangle((8, 8, 23, 16), outline=_rgba('#15181c'))
    else:
        for x in range(2, 30):
            for y in range(24, 30):
                if ((x + y) // 3) % 2 == 0:
                    d.point((x, y), fill=_rgba('#d1ab33'))
                else:
                    d.point((x, y), fill=_rgba('#1a1a1a'))
        d.rectangle((24, 12, 27, 15), fill=_rgba('#15181c'))
        d.rectangle((25, 13, 26, 14), fill=_rgba('#9aa3ac'))
    return img


def steel_gate_item():
    img = Image.new('RGBA', (R, R), (0, 0, 0, 0))
    top, bot = steel_gate(True).resize((14, 14), Image.NEAREST), steel_gate(False).resize((14, 14), Image.NEAREST)
    img.paste(top, (9, 2))
    img.paste(bot, (9, 16))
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
    cv = TX.Canvas(32)
    cv.rect(6, 12, 25, 28, fill='m', hi='l', lo='d')            # case
    cv.rect(8, 14, 23, 19, fill='k', hi='o', lo='o')            # front panel
    for x, c in ((10, 'G'), (14, 'a'), (18, 'r')):
        cv.rect(x, 15, x + 2, 17, fill=c, hi=c, lo=c)           # dials and a lamp
    cv.line(9, 22, 22, 22, 'd')
    cv.line(9, 24, 22, 24, 'd')
    cv.rect(10, 25, 13, 27, fill='h', hi='h', lo='d')            # a switch
    cv.line(22, 11, 26, 2, 'o')                                  # antenna
    cv.line(23, 11, 27, 2, 'l')
    cv.set(27, 2, 'h')
    cv.rect(2, 18, 5, 26, fill='d', hi='m', lo='o')              # handset
    cv.line(5, 22, 7, 22, 'o')
    cv.outline()
    return cv.render(TX.pal('#0c120a', '#25331d', '#3c4f2c', '#56703f', '#7e9a5e', k='#050805', a='#c4a032',
                            extra={'G': '#5cff8a', 'r': '#ff5050'}))



def ammo_pouch():
    """An olive-drab canvas ammo pouch: three rounds tucked in loops on top, a flap with a brass snap, webbing straps."""
    cv = TX.Canvas(32)
    for x in (9, 14, 19):                                        # the rounds, standing in their loops
        cv.ascii(['.CC.', 'CccC', 'AAAa', 'BAAa', 'BAAa', 'BAAa', 'BAAa', 'aaaa'], ox=x, oy=2)
    cv.rect(6, 11, 25, 28, fill='m', hi='l', lo='d')            # pouch body
    cv.rect(5, 8, 26, 17, fill='l', hi='h', lo='d')             # flap over the top
    for x, y in ((5, 17), (26, 17)):
        cv.set(x, y, '.')                                       # rounded flap corners
    cv.line(7, 9, 24, 9, 'h')
    cv.rect(14, 14, 17, 17, fill='A', hi='B', lo='a')           # brass snap
    cv.set(15, 15, 'B')
    for y in (21, 25):                                          # webbing straps with stitching
        cv.rect(6, y, 25, y + 1, fill='w', hi='W', lo='w')
        for x in range(8, 25, 3):
            cv.set(x, y, 'h')
    cv.line(7, 27, 24, 27, 'd')
    cv.outline()
    return cv.render(TX.pal('#11160c', '#2c3620', '#46552f', '#5f7140', '#7e9258', k='#090c06',
                            a='#8a6420', A='#c99a3a', B='#f1d27a', w='#30351f', W='#4b5235',
                            extra={'c': '#a24f2c', 'C': '#d97a4a'}))


def uav_uplink():
    """A rugged handheld uplink: a dark tablet with a green radar sweep, a stub antenna and a grip."""
    cv = TX.Canvas(32)
    cv.rect(5, 8, 26, 27, fill='m', hi='l', lo='d')            # rugged case
    cv.rect(7, 10, 24, 22, fill='k', hi='o', lo='o')           # screen
    for r in (3, 6):
        for a in range(0, 360, 8):
            import math as _m
            x = int(round(15.5 + r * _m.cos(_m.radians(a))))
            y = int(round(16 + r * 0.8 * _m.sin(_m.radians(a))))
            if 8 <= x <= 23 and 11 <= y <= 21:
                cv.set(x, y, 'g')
    for i in range(7):
        cv.set(15 + i, 16 - i // 2, 'G')                         # the sweep
    cv.set(19, 13, 'r')
    cv.set(11, 18, 'r')
    cv.set(21, 19, 'r')                                          # contacts
    cv.rect(9, 24, 12, 25, fill='a', hi='a', lo='a')            # buttons
    cv.rect(19, 24, 22, 25, fill='h', hi='h', lo='d')
    cv.line(23, 7, 26, 2, 'o')                                   # antenna
    cv.line(24, 7, 27, 2, 'l')
    cv.rect(13, 27, 18, 30, fill='d', hi='m', lo='o')            # grip
    cv.outline()
    return cv.render(TX.pal('#0a0c0a', '#22281e', '#363e2e', '#4c5640', '#6e7a5c', k='#040604', a='#c49a32',
                            extra={'g': '#1f6a32', 'G': '#5cff8a', 'r': '#ff4a3a'}))


def tactical_flashlight(on=False):
    """A black weapon light: a knurled body, a wide bezel and a lens (lit when on)."""
    cv = TX.Canvas(32)
    for i in range(16):                                           # the body runs diagonally, bezel up-right
        x, y = 6 + i, 25 - i
        for w in range(-2, 3):
            cv.set(x + w, y + w, 'm' if abs(w) < 2 else 'd')
        if i % 3 == 0:
            cv.set(x, y, 'l')
    for w in range(-4, 5):                                        # bezel
        cv.set(22 + w, 9 + w, 'h' if abs(w) < 4 else 'o')
        cv.set(23 + w, 8 + w, 'L' if abs(w) < 3 else 'h')
    cv.set(24, 7, 'L')
    cv.rect(4, 26, 7, 29, fill='d', hi='m', lo='o')               # tail cap switch
    cv.set(5, 27, 'a')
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
