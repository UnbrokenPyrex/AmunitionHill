"""CI only: films the TaCZ Tycoon showcase. Drives a running server (commands appended to server/cmds.txt) and a
running client on the Xvfb display :99 (xdotool), and records each shot ("take") with ffmpeg (screen + game sound).

While a take is filmed the game runs SLOW times slower (the mod's -Dtacztycoon.timescale.file hook): a software
renderer then draws enough frames per game second, and the edit speeds each take back up by its "scale".
Env: VIDEO_SIZE = 1280x720 | 720x1280, AUDIO = 1 when the PulseAudio sink "vsink" carries the game's sound,
     SLOW = time scale while filming (default 2.5), SCENES = only these scene functions.
Writes takes/<n>_<name>.mkv and takes/index.json (marks: game seconds into each take).
"""
import json
import math
import os
import re
import subprocess
import sys
import time
import traceback

W, H = map(int, os.environ.get('VIDEO_SIZE', '1280x720').split('x'))
AUDIO = os.environ.get('AUDIO') == '1'
SLOW = float(os.environ.get('SLOW', '2.5'))
SCALE_FILE = '/tmp/timescale'
LOG = 'server/logs/latest.log'
CMDS = 'server/cmds.txt'
OUT = 'takes'
os.makedirs(OUT, exist_ok=True)
T0 = time.time()
index = []
cur = {'scale': 1.0}


def say(*a):
    print('[%6.1f]' % (time.time() - T0), *a, flush=True)


def cmd(*lines):
    with open(CMDS, 'a') as f:
        for line in lines:
            f.write(line + '\n')


def log_size():
    try:
        return os.path.getsize(LOG)
    except OSError:
        return 0


def log_from(offset):
    with open(LOG, 'rb') as f:
        f.seek(offset)
        return f.read().decode('utf-8', 'replace')


def wait_log(pattern, offset, timeout=20.0):
    end = time.time() + timeout
    rx = re.compile(pattern)
    while time.time() < end:
        m = None
        for m in rx.finditer(log_from(offset)):
            pass
        if m:
            return m
        time.sleep(0.25)
    return None


def query(command, pattern, timeout=8.0):
    off = log_size()
    cmd(command)
    return wait_log(pattern, off, timeout * cur['scale'])


POS = r'has the following entity data: \[(-?[\d.E-]+)d, (-?[\d.E-]+)d, (-?[\d.E-]+)d\]'


def pos_of(selector, near_player=True):
    """Position of an entity; sort=nearest / distance= are measured from the player, not the world spawn."""
    c = ('execute at TycoonCI run data get entity %s Pos' if near_player else 'data get entity %s Pos') % selector
    m = query(c, POS, 5)
    return tuple(float(v) for v in m.groups()) if m else None


def xdo(*args):
    subprocess.run(['xdotool'] + [str(a) for a in args], check=False)


def key(k):
    xdo('key', k)


# ---- time ---------------------------------------------------------------------------------------------------
def set_scale(s):
    with open(SCALE_FILE, 'w') as f:
        f.write('%.3f\n' % s)
    cur['scale'] = s
    time.sleep(1.2)


def wait(game_seconds):
    """Sleeps for this many GAME seconds (longer in real time while the game runs slow)."""
    time.sleep(game_seconds * cur['scale'])


# ---- camera -------------------------------------------------------------------------------------------------
cam = {'yaw': 0.0, 'pitch': 0.0, 'hud': True}
DEG_PER_PX = 0.15  # default mouse sensitivity (0.5): ((0.5 * 0.6 + 0.2) ** 3) * 8 * 0.15


def hud(on):
    if cam['hud'] != on:
        key('F1')
        cam['hud'] = on
        time.sleep(0.2)


def yaw_pitch(fr, to):
    dx, dy, dz = to[0] - fr[0], to[1] - fr[1], to[2] - fr[2]
    yaw = math.degrees(math.atan2(-dx, dz))
    pitch = -math.degrees(math.atan2(dy, math.hypot(dx, dz)))
    return yaw, pitch


def tp(x, y, z, yaw=None, pitch=None, at=None, who='TycoonCI'):
    """Puts the camera somewhere (feet position). `at` = a point to look at (eyes are 1.62 above the feet)."""
    if at is not None:
        yaw, pitch = yaw_pitch((x, y + 1.62, z), at)
    cmd('tp %s %.2f %.2f %.2f %.1f %.1f' % (who, x, y, z, yaw, pitch))
    cam['yaw'], cam['pitch'] = yaw, pitch


def pan(dyaw, dpitch, game_seconds, keys=()):
    """Turns the camera smoothly by mouse (and holds movement keys meanwhile), over this many game seconds."""
    seconds = game_seconds * cur['scale']
    for k in keys:
        xdo('keydown', k)
    steps = max(1, int(seconds / 0.03))
    px, py = dyaw / DEG_PER_PX, dpitch / DEG_PER_PX
    sx = sy = 0.0
    start = time.time()
    for i in range(1, steps + 1):
        tx, ty = round(px * i / steps), round(py * i / steps)
        mx, my = int(tx - sx), int(ty - sy)
        if mx or my:
            xdo('mousemove_relative', '--', mx, my)
        sx, sy = tx, ty
        delay = start + seconds * i / steps - time.time()
        if delay > 0:
            time.sleep(delay)
    for k in keys:
        xdo('keyup', k)
    cam['yaw'] += dyaw
    cam['pitch'] += dpitch


def hold(keys, game_seconds):
    for k in keys:
        xdo('keydown', k)
    wait(game_seconds)
    for k in keys:
        xdo('keyup', k)


def aim(point, game_seconds, eye, lo=-14.0, hi=22.0):
    yaw, pitch = yaw_pitch(eye, point)
    pitch = max(lo, min(hi, pitch))
    d = (yaw - cam['yaw'] + 180) % 360 - 180
    pan(d, pitch - cam['pitch'], game_seconds)


ROT = r'has the following entity data: \[(-?[\d.E-]+)f, (-?[\d.E-]+)f\]'


def sync_cam():
    """Recoil moves the view: read where the player really looks."""
    m = query('data get entity TycoonCI Rotation', ROT, 5)
    if m:
        cam['yaw'], cam['pitch'] = float(m.group(1)), float(m.group(2))


def fire(game_seconds, pull=0):
    """Holds the trigger; `pull` px per 50 ms drags the view down against recoil."""
    xdo('mousedown', 1)
    end = time.time() + game_seconds * cur['scale']
    while time.time() < end:
        if pull:
            xdo('mousemove_relative', '--', 0, pull)
        time.sleep(0.05)
    xdo('mouseup', 1)
    time.sleep(0.15 * cur['scale'])
    sync_cam()


def pick(selector):
    """Marks the target to shoot at (nearest match around the player) and returns its position."""
    cmd('tag @e[tag=aimed] remove aimed', 'execute at TycoonCI run tag %s add aimed' % selector)
    time.sleep(0.15 * cur['scale'])
    return pos_of('@e[tag=aimed,limit=1]')


def lock(height=None):
    """Points the view exactly at the marked target (its eyes, or `height` above its feet)."""
    if height is None:
        cmd('execute as TycoonCI at @s anchored eyes run tp @s ~ ~ ~ facing entity @e[tag=aimed,limit=1] eyes')
    else:
        cmd('execute as TycoonCI at @s anchored eyes run tp @s ~ ~ ~ facing entity @e[tag=aimed,limit=1] feet')


def engage(selector, eye, bursts, burst=0.6, gap=0.35, max_turn=70.0, lo=-12.0, hi=14.0, within=None):
    """Shoots `bursts` bursts at the nearest targets: a smooth turn onto each one (mouse), then the view is held
    on it by the server for the whole burst (that also cancels the recoil), so every burst lands."""
    for k in range(bursts):
        p = pick(selector)
        if not p:
            say('  burst', k, 'no target')
            wait(gap)
            continue
        dist = math.hypot(p[0] - eye[0], p[2] - eye[2])
        if within and dist > within:
            say('  burst', k, 'target too far', round(dist, 1))
            wait(gap)
            continue
        sync_cam()
        yaw, pitch = yaw_pitch(eye, (p[0], p[1] + 1.4, p[2]))
        d = (yaw - cam['yaw'] + 180) % 360 - 180
        pitch = max(lo, min(hi, pitch))
        say('  burst', k, 'target', [round(v, 1) for v in p], 'dist', round(dist, 1), 'view', round(cam['yaw'], 1),
            'to', round(yaw, 1), 'turn', round(d, 1))
        if abs(d) > 2 or abs(pitch - cam['pitch']) > 2:
            pan(d, pitch - cam['pitch'], min(1.2, 0.15 + abs(d) / 120.0))
        lock()
        time.sleep(0.1 * cur['scale'])
        xdo('mousedown', 1)
        end = time.time() + burst * cur['scale']
        while time.time() < end:
            lock()
            time.sleep(0.1 * cur['scale'])
        xdo('mouseup', 1)
        time.sleep(0.1 * cur['scale'])
        sync_cam()
        yield k
        wait(gap)


def spectator(speed):
    """Spectator camera; speed in steps of 0.005 fly speed (default flying is 10; 2 = a slow dolly)."""
    cmd('gamemode spectator TycoonCI')
    time.sleep(1.2)
    xdo('click', '--repeat', 45, '--delay', 15, 5)  # scroll down to the slowest (0)
    if speed:
        xdo('click', '--repeat', speed, '--delay', 15, 4)


def survivor(night_vision=False):
    cmd('gamemode survival TycoonCI', 'effect clear TycoonCI', 'effect give TycoonCI minecraft:resistance 100000 4 true',
        'effect give TycoonCI minecraft:saturation 100000 1 true',
        'effect give TycoonCI minecraft:regeneration 100000 2 true')
    if night_vision:
        cmd('effect give TycoonCI minecraft:night_vision 100000 0 true')
    time.sleep(1)


def gun(gid, ammo, mode='AUTO'):
    cmd('item replace entity TycoonCI weapon.mainhand with tacz:modern_kinetic_gun{GunId:"%s",GunFireMode:"%s",'
        'GunCurrentAmmoCount:%d,HasBulletInBarrel:1b}' % (gid, mode, ammo))


# ---- recording ----------------------------------------------------------------------------------------------
class Take:
    n = 0

    def __init__(self, name, note='', scale=None):
        Take.n += 1
        self.name = '%02d_%s' % (Take.n, name)
        self.note = note
        self.marks = []
        self.scale = SLOW if scale is None else scale

    def __enter__(self):
        set_scale(self.scale)
        args = ['ffmpeg', '-y', '-loglevel', 'error', '-thread_queue_size', '2048', '-f', 'x11grab', '-framerate', '30',
                '-video_size', '%dx%d' % (W, H), '-draw_mouse', '0', '-i', ':99.0']
        if AUDIO:
            args += ['-thread_queue_size', '2048', '-f', 'pulse', '-ac', '2', '-i', 'vsink.monitor']
        args += ['-c:v', 'libx264', '-preset', 'ultrafast', '-crf', '15', '-pix_fmt', 'yuv420p']
        if AUDIO:
            args += ['-c:a', 'pcm_s16le']
        args.append(os.path.join(OUT, self.name + '.mkv'))
        self.proc = subprocess.Popen(args, stdin=subprocess.PIPE)
        self.t = time.time()
        say('rec', self.name, 'x%.2f' % self.scale)
        time.sleep(0.3)
        return self

    def mark(self, label):
        """Marks are in GAME seconds into the take (real time divided by the scale)."""
        self.marks.append((label, round((time.time() - self.t) / self.scale, 2)))

    def __exit__(self, *exc):
        try:
            self.proc.stdin.write(b'q')
            self.proc.stdin.flush()
            self.proc.wait(timeout=30)
        except Exception:  # noqa: BLE001
            self.proc.kill()
        index.append({'take': self.name, 'note': self.note, 'scale': self.scale,
                      'length_game': round((time.time() - self.t) / self.scale, 2), 'marks': self.marks,
                      'error': None if exc[0] is None else repr(exc[1])})
        json.dump(index, open(os.path.join(OUT, 'index.json'), 'w'), indent=1)
        say('stop', self.name)
        set_scale(1.0)
        return False


# ---- the world ----------------------------------------------------------------------------------------------
A = [0, 64, 0]
STAGES = {
    'base': (0, 0), 'field': (75, 0), 'vehicles': (-80, 0), 'defence': (0, -80), 'breach': (75, -80),
    'events': (-85, -85), 'ruins': (0, 90), 'evac': (-85, 90),
}
STAGE_Y = {}
FLAT = set()


def P(stage, dx, dy, dz):
    ox, oz = STAGES[stage]
    return A[0] + ox + dx, STAGE_Y.get(stage, A[1]) + dy, A[2] + oz + dz


def S(stage, dx, dy, dz):
    return '%d %d %d' % tuple(int(math.floor(v)) for v in P(stage, dx, dy, dz))


def fill_box(x0, y0, z0, x1, y1, z1, block):
    x0, x1 = sorted((x0, x1))
    y0, y1 = sorted((y0, y1))
    z0, z1 = sorted((z0, z1))
    per_x = (y1 - y0 + 1) * (z1 - z0 + 1)
    step = max(1, 32000 // per_x)
    x = x0
    while x <= x1:
        xe = min(x1, x + step - 1)
        cmd('fill %d %d %d %d %d %d %s' % (x, y0, z0, xe, y1, z1, block))
        x = xe + 1


def flatten(stage, dx0, dz0, dx1, dz1, top='minecraft:grass_block'):
    FLAT.add(stage)
    x0, y, z0 = P(stage, dx0, 0, dz0)
    x1, _, z1 = P(stage, dx1, 0, dz1)
    fill_box(x0, y, z0, x1, y + 28, z1, 'minecraft:air')
    fill_box(x0, y - 7, z0, x1, y - 2, z1, 'minecraft:dirt')
    fill_box(x0, y - 1, z0, x1, y - 1, z1, top)
    time.sleep(1.5)
    cmd('kill @e[type=item]')


def ground(x, z, tries=3):
    """Ground height near x z (lowest of a few spreadplayers drops, so a tree top does not count)."""
    ys = []
    for _ in range(tries):
        cmd('spreadplayers %d %d 0 6 false TycoonCI' % (x, z))
        time.sleep(1.5)
        p = pos_of('TycoonCI', near_player=False)
        if p and p[1] < 140 and abs(p[0] - x) < 12 and abs(p[2] - z) < 12:
            ys.append(int(math.floor(p[1])))
    return min(ys) if ys else None


NUDGE = [(0, 0), (30, 0), (-30, 0), (0, 30), (0, -30), (40, 40), (-40, 40), (40, -40), (-40, -40), (60, 0), (-60, 0),
         (0, 60), (0, -60)]


def go(stage, wait_s=5):
    """Takes the camera over a stage so its chunks load. The first time, finds dry ground near the stage's spot
    (within 6 blocks of the anchor's height, away from the other stages) and remembers its height."""
    spectator(0)
    ox, oz = STAGES[stage]
    if stage in STAGE_Y:
        tp(A[0] + ox + 0.5, STAGE_Y[stage] + 20, A[2] + oz + 0.5, 0, 60)
        time.sleep(wait_s)
        return
    for dx, dz in NUDGE:
        cx, cz = ox + dx, oz + dz
        if any(math.hypot(cx - sx, cz - sz) < 50 for k, (sx, sz) in STAGES.items() if k in STAGE_Y):
            continue
        x, z = A[0] + cx, A[2] + cz
        tp(x + 0.5, 150, z + 0.5, 0, 60)
        time.sleep(wait_s)
        y = ground(x, z)
        if y is not None and abs(y - A[1]) <= 6:
            STAGES[stage] = (cx, cz)
            STAGE_Y[stage] = y
            break
    else:
        STAGE_Y[stage] = A[1]
    say('stage', stage, 'at', STAGES[stage], 'ground', STAGE_Y[stage])
    spectator(0)


def find_anchor():
    m = query('locate biome minecraft:plains', r'The nearest minecraft:plains is at \[(-?\d+), (?:~|-?\d+), (-?\d+)\]', 60)
    x, z = (int(m.group(1)), int(m.group(2))) if m else (0, 0)
    say('plains at', x, z)
    cmd('gamemode spectator TycoonCI')
    tp(x + 0.5, 160, z + 0.5, 0, 60)
    time.sleep(10)
    y = ground(x, z)
    A[:] = [x, y if y is not None else 64, z]
    say('anchor', A)


# ---- scenes -------------------------------------------------------------------------------------------------
def build_base():
    go('base')
    flatten('base', -24, -12, 24, 36)
    b = lambda dx, dy, dz: S('base', dx, dy, dz)  # noqa: E731
    x0, y0, z0 = P('base', -12, -1, -6)
    x1, _, z1 = P('base', 14, -1, 10)
    fill_box(x0, y0, z0, x1, y0, z1, 'minecraft:polished_andesite')
    # a workshop: dark oak back wall with spruce posts, lanterns and an awning
    fill_box(x0, y0 + 1, z0, x1, y0 + 5, z0, 'minecraft:dark_oak_planks')
    for dx in range(-12, 15, 4):
        cmd('fill %s %s minecraft:stripped_spruce_log' % (b(dx, 0, -6), b(dx, 4, -6)))
        cmd('setblock %s minecraft:spruce_trapdoor[half=top,facing=south,open=false]' % b(dx, 4, -5))
        cmd('setblock %s minecraft:lantern[hanging=true]' % b(dx, 3, -5))
    machines = ['combustion_generator', 'arms_foundry', 'rifling_lathe', 'arms_fabricator', 'cartridge_loader',
                'gunsmith_bench', 'drafting_table']
    for i, m in enumerate(machines):
        cmd('setblock %s tacztycoon:%s[facing=south]' % (b(-8 + 2 * i, 0, 0), m))
    cmd('setblock %s tacztycoon:shipping_crate' % b(6, 0, 0))
    cmd('data merge block %s {Items:{Items:[{Slot:0,id:"tacz:modern_kinetic_gun",Count:1b,tag:{GunId:"tacz:ak47",'
        'GunFireMode:"AUTO",GunCurrentAmmoCount:30,HasBulletInBarrel:1b,TycoonParts:{receiver:"tacztycoon:elite_receiver",'
        'barrel:"tacztycoon:chlorophyte_gun_barrel",barrels:1,trigger:"tacztycoon:cobalt_gun_trigger",'
        'stock:"tacztycoon:military_stock"}}}]}}' % b(2, 0, 0))
    for dx, item in ((9, 'minecraft:barrel'), (10, 'minecraft:barrel'), (11, 'tacztycoon:shipping_crate'),
                     (-11, 'minecraft:smithing_table'), (-10, 'minecraft:anvil')):
        cmd('setblock %s %s' % (b(dx, 0, -4), item))
    run_base()


def run_base():
    b = lambda dx, dy, dz: S('base', dx, dy, dz)  # noqa: E731
    cmd('data merge block %s {Items:{Items:[{Slot:0,id:"minecraft:coal_block",Count:64b}]}}' % b(-8, 0, 0),
        'data merge block %s {Energy:200000,Items:{Items:[{Slot:0,id:"minecraft:iron_ingot",Count:64b},'
        '{Slot:1,id:"minecraft:coal",Count:64b}]}}' % b(-6, 0, 0),
        'data merge block %s {Energy:200000,Selected:"tacztycoon:machines/rifling_lathe/standard_barrel",'
        'Items:{Items:[{Slot:0,id:"tacztycoon:gun_steel_ingot",Count:64b}]}}' % b(-4, 0, 0),
        'data merge block %s {Energy:200000,Items:{Items:[{Slot:0,id:"tacztycoon:gun_steel_sheet",Count:63b},'
        '{Slot:1,id:"create:cogwheel",Count:21b}]}}' % b(-2, 0, 0),
        'data merge block %s {Energy:200000,Items:{Items:[{Slot:0,id:"tacztycoon:pistol_casings",Count:64b},'
        '{Slot:1,id:"tacztycoon:bullet_9mm",Count:64b},{Slot:2,id:"minecraft:gunpowder",Count:64b}]}}' % b(0, 0, 0),
        'data merge block %s {Job:"tacztycoon:drafting/scrap/glock_17",Inputs:{Items:[{Slot:0,id:"minecraft:paper",'
        'Count:30b},{Slot:1,id:"minecraft:blue_dye",Count:6b},{Slot:2,id:"minecraft:iron_ingot",Count:14b}]}}' % b(4, 0, 0))


def scene_base():
    cmd('time set 2500')
    run_base()
    spectator(2)
    hud(False)
    x, y, z = P('base', -11, 0, 4)
    tp(x + 0.5, y + 0.4, z + 0.5, 205, 18)
    time.sleep(3)
    with Take('base_dolly', 'machines running; camera slides past the production line') as t:
        wait(0.4)
        t.mark('move')
        pan(-45, 2, 8.0, keys=('d',))
        wait(0.4)


def scene_turret():
    b = lambda dx, dy, dz: S('base', dx, dy, dz)  # noqa: E731
    cmd('time set 4000')
    cmd('setblock %s tacztycoon:sentry_turret[facing=south]' % b(0, 0, 18),
        'data merge block %s {Energy:50000,Items:{Items:[{Slot:0,id:"tacz:modern_kinetic_gun",Count:1b,tag:{GunId:'
        '"tacz:ak47",GunFireMode:"AUTO",GunCurrentAmmoCount:0,HasBulletInBarrel:0b}},{Slot:1,id:"tacz:ammo",Count:64b,'
        'tag:{AmmoId:"tacz:762x39"}},{Slot:2,id:"tacz:ammo",Count:64b,tag:{AmmoId:"tacz:762x39"}}]}}' % b(0, 0, 18))
    spectator(0)
    hud(False)
    x, y, z = P('base', -2, 0, 15)
    tp(x + 0.2, y - 0.2, z + 0.5, at=P('base', 0.5, 1.0, 26))
    time.sleep(2)
    with Take('turret', 'sentry turret shoots down zombies') as t:
        for i, (dx, dz) in enumerate([(-2, 24), (2, 26), (4, 23), (-4, 27), (0, 29)]):
            kind = 'minecraft:husk' if i % 2 == 0 else 'tacztycoon:gunner_zombie'
            cmd('summon %s %s {NoAI:1b,PersistenceRequired:1b,Tags:["vid"],Health:24f,Attributes:[{Name:'
                '"generic.max_health",Base:24d}],Rotation:[180f,0f]}' % (kind, b(dx, 0, dz)))
        t.mark('targets')
        pan(6, 0, 8.0)
    cmd('kill @e[tag=vid]', 'kill @e[type=item]')


def scene_aerial():
    cmd('time set 23300')
    spectator(6)
    hud(False)
    x, y, z = P('base', -84, 24, 4)
    tp(x + 0.5, y, z + 0.5, at=P('base', 0, 0, 4))
    time.sleep(5)
    with Take('aerial', 'sunrise drone flight over the plains to the base'):
        wait(0.3)
        pan(0, 16, 11.0, keys=('w',))
        wait(0.3)


def scene_fps():
    go('field')
    flatten('field', -24, -24, 24, 34)
    cmd('time set 6000')
    survivor()
    x, y, z = P('field', 0, 0, 0)
    tp(x + 0.5, y, z + 0.5, 0, 3)
    gun('tacztycoon:blaze_thrower', 150)
    hud(True)
    time.sleep(4)
    eye = (x + 0.5, y + 1.62, z + 0.5)
    with Take('fps_blaze_thrower', 'first person: the Blaze Thrower against a pack of husks') as t:
        for dx, dz in [(-5, 20), (-1, 22), (3, 19), (6, 23), (0, 26), (-8, 24)]:
            cmd('summon minecraft:husk %s {PersistenceRequired:1b,Tags:["vid"]}' % S('field', dx, 0, dz))
        for _ in range(20):
            p = pos_of('@e[tag=vid,sort=nearest,limit=1]')
            if p and math.hypot(p[0] - eye[0], p[2] - eye[2]) < 10:
                break
            wait(0.4)
        t.mark('fire')
        for k in engage('@e[tag=vid,sort=nearest,limit=1]', eye, 6, burst=0.8, gap=0.2, within=11):
            t.mark('burst%d' % k)
        wait(1.0)
    cmd('kill @e[tag=vid]', 'kill @e[type=item]')


def scene_vehicles():
    go('vehicles')
    flatten('vehicles', -28, -40, 28, 30)
    cmd('time set 7000')
    lineup = [('technical', -11), ('utility_truck', -3.5), ('apc', 4.5), ('battle_tank', 14)]
    for v, dx in lineup:
        x, y, z = P('vehicles', 0, 0, 14)
        cmd('summon tacztycoon:%s %.1f %d %.1f {Tags:["vshow"],Rotation:[160f,0f]}' % (v, x + dx, y, z + 0.5))
    spectator(2)
    hud(False)
    x, y, z = P('vehicles', -16, 1, 5)
    tp(x + 0.5, y, z + 0.5, 15, 10)
    time.sleep(3)
    with Take('vehicles_lineup', 'technical, utility truck, APC, battle tank'):
        wait(0.3)
        pan(-12, 0, 9.0, keys=('a',))
        wait(0.3)
    # a target for the tank: a shed and a wreck straight ahead of it
    cmd('kill @e[tag=vshow,type=!tacztycoon:battle_tank]')
    tx, ty, tz = P('vehicles', 14, 0, -20)
    cmd('fill %d %d %d %d %d %d minecraft:spruce_planks hollow' % (tx - 3, ty, tz - 3, tx + 3, ty + 4, tz + 3))
    cmd('summon tacztycoon:wreck %d.5 %d %d.5 {Variant:"technical",Rotation:[40.0f,0.0f],Roll:5.0f}' % (tx - 7, ty, tz + 4))
    cmd('data merge entity @e[type=tacztycoon:battle_tank,limit=1] {Rotation:[180f,0f]}')
    cmd('gamemode creative TycoonCI')
    time.sleep(1)
    x, y, z = P('vehicles', 14, 0, 10)
    tp(x, y, z + 0.5, 180, 0)
    time.sleep(1)
    cmd('ride TycoonCI mount @e[type=tacztycoon:battle_tank,limit=1,sort=nearest]')
    time.sleep(2)
    key('F5')
    time.sleep(1.5)
    with Take('tank_drive', 'third person: driving the battle tank and firing the 120 mm cannon') as t:
        wait(0.3)
        hold(('w',), 2.2)
        wait(0.6)
        pan(0, 9, 0.8)
        t.mark('fire1')
        fire(0.15)
        wait(2.8)
        t.mark('fire2')
        fire(0.15)
        wait(2.6)
    key('F5')
    time.sleep(0.3)
    key('F5')
    time.sleep(0.3)
    cmd('ride TycoonCI dismount')
    time.sleep(1)
    cmd('kill @e[tag=vshow]', 'kill @e[type=tacztycoon:wreck]', 'kill @e[type=item]')


def scene_technical():
    go('vehicles')
    if 'vehicles' not in FLAT:
        flatten('vehicles', -28, -40, 28, 30)
    cmd('time set 7000', 'kill @e[type=tacztycoon:technical]')
    survivor()
    x, y, z = P('vehicles', 0, 0, -10)
    tp(x + 0.5, y, z + 0.5, 0, 2)
    gun('tacztycoon:warden', 75)
    hud(True)
    time.sleep(3)
    eye = (x + 0.5, y + 1.62, z + 0.5)
    tx, ty, tz = P('vehicles', 2, 0, 20)
    with Take('zombie_technical', 'a zombie-crewed technical charges; the Warden LMG answers') as t:
        cmd('tycoon wave vehicle %d %d %d technical' % (tx, ty, tz))
        wait(1.5)
        for k in engage('@e[type=tacztycoon:technical,sort=nearest,limit=1]', eye, 4, burst=0.7, gap=0.25,
                        max_turn=120):
            t.mark('fire%d' % k)
        t.mark('wreck')
        cmd('execute at TycoonCI run damage @e[type=tacztycoon:technical,sort=nearest,limit=1] 2000 '
            'minecraft:explosion by TycoonCI')
        wait(3.0)
    cmd('kill @e[type=#tacztycoon:armed_undead]', 'kill @e[type=tacztycoon:technical]', 'kill @e[type=item]')


def scene_ruins():
    go('ruins')
    flatten('ruins', -64, -30, 80, 28)
    cmd('time set 8500')
    for name, dx in [('ruined_house', -55), ('gas_station', -30), ('roadblock', -2), ('quarantine_camp', 25),
                     ('crash_site', 54)]:
        cmd('place template tacztycoon:%s %s' % (name, S('ruins', dx, -1, 0)))
    time.sleep(4)
    cmd('kill @e[type=item]')
    spectator(5)
    hud(False)
    x, y, z = P('ruins', -60, 10, -12)
    tp(x + 0.5, y, z + 0.5, 0, 30)
    time.sleep(3)
    with Take('ruins', 'the wasteland: ruined house, gas station, roadblock, quarantine camp, crash site'):
        wait(0.3)
        pan(0, 0, 14.0, keys=('a',))
        wait(0.3)


def near_wreck(x, y, z):
    m = query('execute positioned %d %d %d run data get entity @e[type=tacztycoon:wreck,sort=nearest,limit=1,distance=..60] Pos'
              % (x, y, z), POS, 5)
    if m:
        p = tuple(float(v) for v in m.groups())
        say('wreck near', (x, y, z), 'at', p)
        return p
    return None


def scene_events():
    go('events')
    flatten('events', -45, -25, 50, 55)
    cmd('time set 9500')
    spectator(0)
    hud(False)
    cx, cy, cz = P('events', 0, 0, 0)
    x, y, z = P('events', -2, 0, -3)
    tp(x + 0.5, y + 0.2, z + 0.5, at=(cx + 0.5, cy + 40, cz + 0.5))
    time.sleep(2)
    with Take('supply_drop', 'a supply drop parachutes in with a red flare') as t:
        cmd('tycoon admin event at supply_drop %d %d %d' % (cx, cy, cz))
        wait(1.0)
        target = yaw_pitch((x + 0.5, y + 1.82, z + 0.5), (cx + 0.5, cy + 1, cz + 0.5))[1]
        pan(0, target - cam['pitch'], 15.0)
        t.mark('landed?')
        wait(4.0)
    sx, sy, sz = P('events', 28, 0, 30)
    cmd('tycoon admin event at crash_site %d %d %d' % (sx, sy, sz))
    time.sleep(3)
    w = near_wreck(sx, sy, sz)
    if w:
        sx, sy, sz = w
    spectator(2)
    tp(sx - 9.5, sy + 3, sz - 9.5, at=(sx, sy + 1, sz))
    time.sleep(4)
    with Take('crash_site', 'a helicopter crash site, guarded'):
        pan(-16, 2, 8.0, keys=('d',))
    vx, vy, vz = P('events', -28, 0, 32)
    cmd('tycoon admin event at convoy %d %d %d' % (vx, vy, vz))
    time.sleep(3)
    w = near_wreck(vx, vy, vz)
    if w:
        vx, vy, vz = w
    tp(vx + 7.5, vy + 2.5, vz - 8.5, at=(vx, vy + 1, vz))
    time.sleep(4)
    with Take('convoy', 'a wrecked convoy to scavenge'):
        pan(16, 2, 8.0, keys=('a',))
    cmd('tycoon admin event clear', 'kill @e[type=#tacztycoon:armed_undead]', 'kill @e[type=item]')


def scene_breach():
    go('breach')
    flatten('breach', -16, -16, 16, 20)
    cmd('time set 11000')
    x0, y0, z0 = P('breach', -4, -1, -4)
    x1, y1, z1 = P('breach', 4, 4, 3)
    cmd('fill %d %d %d %d %d %d minecraft:oak_planks hollow' % (x0, y0, z0, x1, y1, z1))
    for cx, cz in ((-4, -4), (4, -4), (-4, 3), (4, 3)):
        cmd('fill %s %s minecraft:oak_log' % (S('breach', cx, 0, cz), S('breach', cx, 3, cz)))
    cmd('setblock %s minecraft:oak_door[facing=south,half=lower,hinge=left,open=false]' % S('breach', 0, 0, 3),
        'setblock %s minecraft:oak_door[facing=south,half=upper,hinge=left,open=false]' % S('breach', 0, 1, 3),
        'setblock %s minecraft:glass_pane' % S('breach', -2, 1, 3), 'setblock %s minecraft:glass_pane' % S('breach', 2, 1, 3),
        'setblock %s minecraft:glass_pane' % S('breach', -4, 1, -1), 'setblock %s minecraft:glass_pane' % S('breach', 4, 1, -1),
        'setblock %s minecraft:lantern[hanging=true]' % S('breach', -2, 3, 0),
        'setblock %s minecraft:lantern[hanging=true]' % S('breach', 2, 3, 0),
        'setblock %s minecraft:red_bed[facing=north,part=foot]' % S('breach', -3, 0, -2),
        'setblock %s minecraft:red_bed[facing=north,part=head]' % S('breach', -3, 0, -3),
        'setblock %s minecraft:crafting_table' % S('breach', 3, 0, -3), 'setblock %s minecraft:barrel[facing=up]' % S('breach', 3, 0, 2),
        'setblock %s minecraft:lantern' % S('breach', 1, 2, 4))
    spectator(0)
    hud(False)
    # inside the house, looking at the door: it cracks, breaks, and the zombie comes through the doorway
    x, y, z = P('breach', 2, 0, -3)
    tp(x + 0.3, y + 0.2, z + 0.4, at=P('breach', 0.4, 1.0, 3.2))
    time.sleep(3)
    with Take('breach', 'a horde juggernaut breaks the door down (doors only, never walls)') as t:
        off = log_size()
        cmd('tycoon admin breach %s soldier_zombie' % S('breach', -2, -1, -1))
        m = wait_log(r'goes for minecraft:oak_door', off, 30 * cur['scale'])
        t.mark('goes_for' if m else 'no_goes_for')
        m = wait_log(r'broke through minecraft:oak_door', off, 50 * cur['scale'])
        t.mark('broke' if m else 'not_broken')
        wait(5)  # it walks in
    cmd('kill @e[type=#tacztycoon:armed_undead]', 'kill @e[type=minecraft:villager]', 'kill @e[type=item]')


def scene_horde():
    go('vehicles')  # inland, away from the sea
    if 'vehicles' not in FLAT:
        flatten('vehicles', -28, -40, 28, 30)
    cmd('time set 12400')
    survivor()
    x, y, z = P('vehicles', 0, 0, -5)
    tp(x + 0.5, y, z + 0.5, 0, 2)
    gun('tacztycoon:warden', 75)
    hud(True)
    time.sleep(3)
    eye = (x + 0.5, y + 1.62, z + 0.5)
    cmd('tycoon wave start TycoonCI 3')
    for _ in range(40):
        p = pos_of('@e[type=#tacztycoon:armed_undead,sort=nearest,limit=1]')
        if p and math.hypot(p[0] - eye[0], p[2] - eye[2]) < 24:
            sync_cam()
            aim((p[0], p[1] + 1.4, p[2]), 0.8, eye, -10, 10)
            break
        time.sleep(1)
    with Take('horde_fight', 'horde wave: armed zombies close in at sunset, shots telegraphed by red lasers') as t:
        for k in engage('@e[type=#tacztycoon:armed_undead,sort=nearest,limit=1,distance=..34]', eye, 9, burst=0.6,
                        gap=0.3, max_turn=75):
            t.mark('burst%d' % k)
        wait(0.8)
    cmd('tycoon wave stop', 'kill @e[type=#tacztycoon:armed_undead]', 'kill @e[type=item]')


def scene_blood_moon():
    spectator(0)
    hud(False)
    cmd('gamerule doDaylightCycle true', 'time set 150000')
    time.sleep(6)
    cmd('time set 162000')
    x, y, z = P('field', 0, 1, -10)
    tp(x + 0.5, y, z + 0.5, 0, -2)
    time.sleep(8)
    with Take('blood_moon', 'horde night: the sky turns red under a blood moon'):
        wait(0.4)
        pan(8, -82, 8.0)
        wait(0.6)
    cmd('gamerule doDaylightCycle false', 'tycoon wave stop', 'kill @e[type=#tacztycoon:armed_undead]')


def scene_defence():
    go('defence')
    flatten('defence', -24, -16, 24, 40)
    cmd('time set 18000')
    d = lambda dx, dy, dz: S('defence', dx, dy, dz)  # noqa: E731
    cmd('fill %s %s tacztycoon:reinforced_concrete' % (d(-14, 0, 0), d(14, 2, 0)),
        'fill %s %s tacztycoon:reinforced_concrete' % (d(-14, 0, -4), d(-14, 2, -1)),
        'fill %s %s tacztycoon:reinforced_concrete' % (d(14, 0, -4), d(14, 2, -1)),
        'setblock %s tacztycoon:steel_gate[facing=south,half=lower,hinge=left,open=false]' % d(0, 0, 0),
        'setblock %s tacztycoon:steel_gate[facing=south,half=upper,hinge=left,open=false]' % d(0, 1, 0),
        'fill %s %s tacztycoon:sandbags' % (d(-12, 0, 2), d(-2, 0, 2)),
        'fill %s %s tacztycoon:sandbags' % (d(2, 0, 2), d(12, 0, 2)),
        'fill %s %s tacztycoon:sandbags' % (d(-12, 1, 2), d(-10, 1, 2)),
        'fill %s %s tacztycoon:sandbags' % (d(10, 1, 2), d(12, 1, 2)),
        'fill %s %s tacztycoon:barbed_wire' % (d(-13, 0, 5), d(13, 0, 5)),
        'fill %s %s tacztycoon:barbed_wire' % (d(-13, 0, 6), d(13, 0, 6)),
        'setblock %s tacztycoon:landmine' % d(-5, 0, 9), 'setblock %s tacztycoon:landmine' % d(5, 0, 9),
        'setblock %s tacztycoon:landmine' % d(0, 0, 10), 'setblock %s tacztycoon:landmine' % d(-2, 0, 12),
        'setblock %s tacztycoon:landmine' % d(3, 0, 13), 'setblock %s tacztycoon:landmine' % d(-7, 0, 11),
        'setblock %s tacztycoon:landmine' % d(8, 0, 11),
        'setblock %s tacztycoon:claymore[facing=south]' % d(-9, 0, 8),
        'setblock %s tacztycoon:claymore[facing=south]' % d(9, 0, 8),
        'fill %s %s tacztycoon:wooden_barricade' % (d(-12, 0, -3), d(-10, 1, -3)),
        'setblock %s tacztycoon:spotlight' % d(-6, 3, 0), 'data merge block %s {Energy:20000}' % d(-6, 3, 0),
        'setblock %s tacztycoon:spotlight' % d(6, 3, 0), 'data merge block %s {Energy:20000}' % d(6, 3, 0))
    for v, dx, dz, yaw, roll in [('apc', -16, 22, 30, 4), ('technical', 16, 20, -70, -6), ('battle_tank', -3, 32, 10, 3)]:
        x, y, z = P('defence', dx, 0, dz)
        cmd('summon tacztycoon:wreck %d.5 %d %d.5 {Variant:"%s",Rotation:[%.1ff,0.0f],Roll:%.1ff}' % (x, y, z, v, yaw, roll))
    survivor()
    hud(False)
    x, y, z = P('defence', 0, 3, 0)  # on top of the wall, above the gate
    tp(x + 0.5, y, z + 0.5, 0, 16)
    time.sleep(5)
    with Take('defence_night', 'night attack on a fortified wall: spotlights, barbed wire, landmines, claymores') as t:
        for dx, dz in [(-6, 20), (-2, 23), (1, 19), (4, 24), (7, 21), (-9, 25), (9, 26), (0, 28), (-4, 30), (5, 30)]:
            cmd('summon minecraft:husk %s {PersistenceRequired:1b,Tags:["vid"]}' % d(dx, 0, dz))
        t.mark('husks')
        wait(3)
        pan(-10, 4, 5.0)
        pan(18, 0, 7.0)
        wait(3)
    cmd('kill @e[tag=vid]', 'kill @e[type=item]')


def scene_evac():
    go('evac')
    flatten('evac', -30, -30, 30, 30)
    cmd('time set 20000')
    bx, by, bz = P('evac', 0, 0, 0)
    cmd('setblock %d %d %d tacztycoon:evac_beacon[facing=north]' % (bx, by, bz))
    survivor()
    x, y, z = P('evac', 0, 0, -9)
    tp(x + 0.5, y, z + 0.5, 0, 0)
    cmd('tycoon admin finale start TycoonCI %d %d %d' % (bx, by, bz))
    time.sleep(8)
    cmd('tycoon admin finale dawn')
    time.sleep(1)
    hud(False)
    x, y, z = P('evac', -15, 0, -15)
    tp(x + 0.5, y, z + 0.5, at=(bx + 0.5, by + 5, bz + 0.5))
    with Take('evac_landing', 'dawn: the evac helicopter comes in and lands at the beacon') as t:
        wait(7)
        pan(4, 4, 8.0)
        t.mark('landed?')
        wait(3)
    cmd('tycoon admin finale status')


SCENES = [build_base, scene_base, scene_turret, scene_aerial, scene_fps, scene_vehicles, scene_technical,
          scene_ruins, scene_events, scene_breach, scene_horde, scene_blood_moon, scene_defence, scene_evac]


def main():
    set_scale(1.0)
    cmd('gamerule sendCommandFeedback false', 'gamerule announceAdvancements false', 'gamerule doDaylightCycle false',
        'gamerule doWeatherCycle false', 'gamerule doMobSpawning false', 'gamerule doFireTick false',
        'gamerule doImmediateRespawn true', 'gamerule keepInventory true', 'gamerule mobGriefing true',
        'difficulty normal', 'weather clear', 'time set 3000')
    find_anchor()
    only = os.environ.get('SCENES')
    if not only and os.path.exists('.github/scripts/video_scenes.txt'):
        only = open('.github/scripts/video_scenes.txt').read().strip()
        say('only these scenes:', only)
    for s in SCENES:
        if only and s.__name__ not in only.split(','):
            continue
        say('scene', s.__name__)
        try:
            s()
        except Exception:  # noqa: BLE001
            traceback.print_exc()
            for k in ('w', 'a', 's', 'd'):
                xdo('keyup', k)
            xdo('mouseup', 1)
            set_scale(1.0)
    set_scale(1.0)
    say('done')


if __name__ == '__main__':
    sys.exit(main())
