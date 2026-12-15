"""CI only: films the TaCZ Tycoon showcase. Drives a running server (commands appended to server/cmds.txt) and a
running client on the Xvfb display :99 (xdotool), and records each shot ("take") with ffmpeg (screen + game sound).

Env: VIDEO_SIZE = 1280x720 | 720x1280, AUDIO = 1 when a PulseAudio sink "vsink" is recording the game.
Writes takes/<n>_<name>.mkv and takes/index.json (marks: seconds into each take where something happens).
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
LOG = 'server/logs/latest.log'
CMDS = 'server/cmds.txt'
OUT = 'takes'
os.makedirs(OUT, exist_ok=True)
T0 = time.time()
index = []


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
    return wait_log(pattern, off, timeout)


POS = r'has the following entity data: \[(-?[\d.E-]+)d, (-?[\d.E-]+)d, (-?[\d.E-]+)d\]'


def pos_of(selector):
    m = query('data get entity %s Pos' % selector, POS, 5)
    return tuple(float(v) for v in m.groups()) if m else None


def xdo(*args):
    subprocess.run(['xdotool'] + [str(a) for a in args], check=False)


def key(k):
    xdo('key', k)


# ---- camera -------------------------------------------------------------------------------------------------
cam = {'yaw': 0.0, 'pitch': 0.0, 'hud': True}
DEG_PER_PX = 0.15  # default mouse sensitivity (0.5): ((0.5 * 0.6 + 0.2) ** 3) * 8 * 0.15


def hud(on):
    if cam['hud'] != on:
        key('F1')
        cam['hud'] = on
        time.sleep(0.2)


def look(yaw, pitch):
    cam['yaw'], cam['pitch'] = yaw, pitch


def yaw_pitch(fr, to):
    dx, dy, dz = to[0] - fr[0], to[1] - fr[1], to[2] - fr[2]
    yaw = math.degrees(math.atan2(-dx, dz))
    pitch = -math.degrees(math.atan2(dy, math.hypot(dx, dz)))
    return yaw, pitch


def tp(x, y, z, yaw=None, pitch=None, at=None, who='TycoonCI'):
    """Puts the camera somewhere. `at` = a point to look at (eye height is 1.62 above the feet)."""
    if at is not None:
        yaw, pitch = yaw_pitch((x, y + 1.62, z), at)
    cmd('tp %s %.2f %.2f %.2f %.1f %.1f' % (who, x, y, z, yaw, pitch))
    look(yaw, pitch)


def pan(dyaw, dpitch, seconds, keys=()):
    """Turns the camera smoothly by mouse (and holds movement keys meanwhile)."""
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


def hold(keys, seconds):
    for k in keys:
        xdo('keydown', k)
    time.sleep(seconds)
    for k in keys:
        xdo('keyup', k)


def aim(point, seconds, eye):
    yaw, pitch = yaw_pitch(eye, point)
    d = (yaw - cam['yaw'] + 180) % 360 - 180
    pan(d, pitch - cam['pitch'], seconds)


def spectator(speed):
    """Spectator camera; speed in steps of 0.005 fly speed (default flying is 10; 2 = a slow dolly)."""
    cmd('gamemode spectator TycoonCI')
    time.sleep(1.2)
    xdo('click', '--repeat', 45, '--delay', 15, 5)  # scroll down to the slowest (0)
    if speed:
        xdo('click', '--repeat', speed, '--delay', 15, 4)


def survivor():
    cmd('gamemode survival TycoonCI', 'effect give TycoonCI minecraft:resistance 1000 4 true',
        'effect give TycoonCI minecraft:saturation 1000 1 true', 'effect give TycoonCI minecraft:regeneration 1000 2 true',
        'effect give TycoonCI minecraft:night_vision 1000 0 true')
    time.sleep(1)


def gun(gid, ammo, mode='AUTO'):
    cmd('item replace entity TycoonCI weapon.mainhand with tacz:modern_kinetic_gun{GunId:"%s",GunFireMode:"%s",'
        'GunCurrentAmmoCount:%d,HasBulletInBarrel:1b}' % (gid, mode, ammo))


# ---- recording ----------------------------------------------------------------------------------------------
class Take:
    n = 0

    def __init__(self, name, note=''):
        Take.n += 1
        self.name = '%02d_%s' % (Take.n, name)
        self.note = note
        self.marks = []

    def __enter__(self):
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
        say('rec', self.name)
        time.sleep(0.3)
        return self

    def mark(self, label):
        self.marks.append((label, round(time.time() - self.t, 2)))

    def __exit__(self, *exc):
        try:
            self.proc.stdin.write(b'q')
            self.proc.stdin.flush()
            self.proc.wait(timeout=30)
        except Exception:  # noqa: BLE001
            self.proc.kill()
        index.append({'take': self.name, 'note': self.note, 'length': round(time.time() - self.t, 2),
                      'marks': self.marks, 'error': None if exc[0] is None else repr(exc[1])})
        json.dump(index, open(os.path.join(OUT, 'index.json'), 'w'), indent=1)
        say('stop', self.name)
        return False


# ---- the world ----------------------------------------------------------------------------------------------
A = [0, 64, 0]


def P(stage, dx, dy, dz):
    ox, oz = STAGES[stage]
    return A[0] + ox + dx, A[1] + dy, A[2] + oz + dz


def S(stage, dx, dy, dz):
    return '%d %d %d' % P(stage, dx, dy, dz)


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
    x0, y, z0 = P(stage, dx0, 0, dz0)
    x1, _, z1 = P(stage, dx1, 0, dz1)
    fill_box(x0, y, z0, x1, y + 28, z1, 'minecraft:air')
    fill_box(x0, y - 5, z0, x1, y - 2, z1, 'minecraft:dirt')
    fill_box(x0, y - 1, z0, x1, y - 1, z1, top)


def go(stage, dx=0, dy=12, dz=0, wait=6):
    """Fly the (spectator) camera over a stage so its chunks load, before building there."""
    spectator(0)
    x, y, z = P(stage, dx, dy, dz)
    tp(x + 0.5, y, z + 0.5, 0, 60)
    time.sleep(wait)


STAGES = {
    'base': (0, 0), 'field': (75, 0), 'vehicles': (-80, 0), 'defence': (0, -80), 'breach': (75, -80),
    'events': (-85, -85), 'ruins': (0, 90), 'evac': (-85, 90),
}


def find_anchor():
    m = query('locate biome minecraft:plains', r'The nearest minecraft:plains is at \[(-?\d+), (?:~|-?\d+), (-?\d+)\]', 60)
    x, z = (int(m.group(1)), int(m.group(2))) if m else (0, 0)
    say('plains at', x, z)
    cmd('gamemode creative TycoonCI', 'spreadplayers %d %d 0 1 false TycoonCI' % (x, z))
    time.sleep(8)
    p = pos_of('TycoonCI')
    if p:
        A[:] = [int(math.floor(p[0])), int(math.floor(p[1])), int(math.floor(p[2]))]
    say('anchor', A)


# ---- scenes -------------------------------------------------------------------------------------------------
def build_base():
    go('base')
    flatten('base', -24, -12, 24, 36)
    b = lambda dx, dy, dz: S('base', dx, dy, dz)  # noqa: E731
    x0, y0, z0 = P('base', -12, -1, -6)
    x1, _, z1 = P('base', 14, -1, 12)
    fill_box(x0, y0, z0, x1, y0, z1, 'minecraft:polished_andesite')
    fill_box(x0, y0 + 1, z0, x1, y0 + 5, z0, 'minecraft:gray_concrete')
    machines = ['combustion_generator', 'arms_foundry', 'rifling_lathe', 'arms_fabricator', 'cartridge_loader',
                'gunsmith_bench', 'drafting_table']
    for i, m in enumerate(machines):
        cmd('setblock %s tacztycoon:%s[facing=south]' % (b(-8 + 2 * i, 0, 0), m))
    cmd('setblock %s tacztycoon:shipping_crate' % b(6, 0, 0))
    cmd('data merge block %s {Items:{Items:[{Slot:0,id:"tacz:modern_kinetic_gun",Count:1b,tag:{GunId:"tacz:ak47",'
        'GunFireMode:"AUTO",GunCurrentAmmoCount:30,HasBulletInBarrel:1b,TycoonParts:{receiver:"tacztycoon:elite_receiver",'
        'barrel:"tacztycoon:chlorophyte_gun_barrel",barrels:1,trigger:"tacztycoon:cobalt_gun_trigger",'
        'stock:"tacztycoon:military_stock"}}}]}}' % b(2, 0, 0))
    # lamps and Create machinery along the back wall
    for dx in (-11, -5, 1, 7, 13):
        cmd('setblock %s minecraft:lantern' % b(dx, 0, -5))
    cmd('setblock %s create:water_wheel[axis=x]' % b(-11, 1, -4), 'setblock %s create:shaft[axis=x]' % b(-10, 1, -4),
        'setblock %s create:large_cogwheel[axis=x]' % b(-9, 1, -4))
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
    cmd('time set 3000')
    run_base()
    spectator(2)
    hud(False)
    x, y, z = P('base', -13, 2, 7)
    tp(x + 0.5, y + 0.4, z + 0.5, 180, 16)
    time.sleep(2.5)
    with Take('base_dolly', 'machines running; camera slides past the production line') as t:
        time.sleep(0.6)
        t.mark('move')
        pan(-6, 0, 8.0, keys=('d',))
        time.sleep(0.5)


def scene_turret():
    b = lambda dx, dy, dz: S('base', dx, dy, dz)  # noqa: E731
    cmd('setblock %s tacztycoon:sentry_turret[facing=south]' % b(0, 0, 18),
        'data merge block %s {Energy:50000,Items:{Items:[{Slot:0,id:"tacz:modern_kinetic_gun",Count:1b,tag:{GunId:'
        '"tacz:ak47",GunFireMode:"AUTO",GunCurrentAmmoCount:0,HasBulletInBarrel:0b}},{Slot:1,id:"tacz:ammo",Count:64b,'
        'tag:{AmmoId:"tacz:762x39"}},{Slot:2,id:"tacz:ammo",Count:64b,tag:{AmmoId:"tacz:762x39"}}]}}' % b(0, 0, 18))
    hud(False)
    x, y, z = P('base', -3, 0, 13)
    tp(x + 0.5, y + 0.2, z + 0.5, at=P('base', 0, 1, 27))
    time.sleep(1.5)
    with Take('turret', 'sentry turret shoots down zombies') as t:
        for i, (dx, dz) in enumerate([(-3, 26), (3, 28), (6, 25), (-6, 29), (1, 31)]):
            kind = 'minecraft:husk' if i % 2 == 0 else 'tacztycoon:gunner_zombie'
            cmd('summon %s %s {NoAI:1b,PersistenceRequired:1b,Tags:["vid"],Health:30f,Attributes:[{Name:'
                '"generic.max_health",Base:30d}],Rotation:[180f,0f]}' % (kind, b(dx, 0, dz)))
        t.mark('targets')
        pan(8, 0, 9.0)
    cmd('kill @e[tag=vid]', 'kill @e[type=item]')


def scene_aerial():
    cmd('time set 23300')
    spectator(6)
    hud(False)
    x, y, z = P('base', -82, 26, 6)
    tp(x + 0.5, y, z + 0.5, at=P('base', 0, 0, 6))
    time.sleep(4)
    with Take('aerial', 'sunrise drone flight over the plains to the base'):
        time.sleep(0.5)
        pan(0, 18, 11.0, keys=('w',))
        time.sleep(0.4)


def scene_fps():
    go('field')
    flatten('field', -24, -24, 24, 34)
    cmd('time set 6000', 'kill @e[type=item]')
    survivor()
    x, y, z = P('field', 0, 0, 0)
    tp(x + 0.5, y, z + 0.5, 0, 3)
    gun('tacztycoon:blaze_thrower', 150)
    hud(True)
    time.sleep(3)
    eye = (x + 0.5, y + 1.62, z + 0.5)
    with Take('fps_blaze_thrower', 'first person: the Blaze Thrower against a pack of husks') as t:
        for dx, dz in [(-5, 17), (-1, 19), (3, 16), (6, 20), (0, 23), (-8, 21)]:
            cmd('summon minecraft:husk %s {PersistenceRequired:1b,Tags:["vid"]}' % S('field', dx, 0, dz))
        time.sleep(3.5)
        t.mark('fire')
        for k in range(4):
            p = pos_of('@e[tag=vid,sort=nearest,limit=1]')
            if p:
                aim((p[0], p[1] + 1.2, p[2]), 0.4, eye)
            xdo('mousedown', 1)
            time.sleep(1.3)
            xdo('mouseup', 1)
            time.sleep(0.3)
        time.sleep(1.0)
    cmd('kill @e[tag=vid]', 'kill @e[type=item]')


def scene_vehicles():
    go('vehicles')
    flatten('vehicles', -26, -34, 26, 30)
    cmd('time set 7000', 'kill @e[type=item]')
    lineup = [('technical', -11), ('utility_truck', -3.5), ('apc', 4.5), ('battle_tank', 14)]
    for v, dx in lineup:
        x, y, z = P('vehicles', 0, 0, 14)
        cmd('summon tacztycoon:%s %.1f %d %.1f {Tags:["vshow"],Rotation:[155f,0f]}' % (v, x + dx, y, z + 0.5))
    spectator(4)
    hud(False)
    x, y, z = P('vehicles', -18, 3, 2)
    tp(x + 0.5, y, z + 0.5, 0, 12)
    time.sleep(3)
    with Take('vehicles_lineup', 'technical, utility truck, APC, battle tank'):
        time.sleep(0.4)
        pan(0, 0, 8.5, keys=('a',))
        time.sleep(0.4)
    # drive the tank (third person) and fire the cannon
    cmd('gamemode creative TycoonCI')
    time.sleep(1)
    x, y, z = P('vehicles', 14, 0, 9)
    tp(x, y, z + 0.5, 180, 0)
    time.sleep(1)
    cmd('ride TycoonCI mount @e[type=tacztycoon:battle_tank,limit=1,sort=nearest]')
    time.sleep(2)
    key('F5')
    time.sleep(1.5)
    with Take('tank_drive', 'third person: driving the battle tank and firing the 120 mm cannon') as t:
        time.sleep(0.5)
        hold(('w',), 3.0)
        pan(-25, 4, 1.2, keys=('w', 'a'))
        time.sleep(0.8)
        t.mark('fire1')
        xdo('mousedown', 1)
        time.sleep(0.25)
        xdo('mouseup', 1)
        time.sleep(2.6)
        pan(20, 0, 1.0)
        t.mark('fire2')
        xdo('mousedown', 1)
        time.sleep(0.25)
        xdo('mouseup', 1)
        time.sleep(2.5)
    key('F5')
    time.sleep(0.3)
    key('F5')
    time.sleep(0.3)
    cmd('ride TycoonCI dismount')
    time.sleep(1)
    cmd('kill @e[tag=vshow]', 'kill @e[type=item]')


def scene_technical():
    cmd('kill @e[type=tacztycoon:technical]')
    survivor()
    x, y, z = P('vehicles', 0, 0, -22)
    tp(x + 0.5, y, z + 0.5, 0, 2)
    gun('tacztycoon:warden', 75)
    hud(True)
    time.sleep(2.5)
    eye = (x + 0.5, y + 1.62, z + 0.5)
    tx, ty, tz = P('vehicles', 6, 0, 26)
    with Take('zombie_technical', 'a zombie-crewed technical charges; the Warden LMG answers') as t:
        cmd('tycoon wave vehicle %d %d %d technical' % (tx, ty, tz))
        time.sleep(2.5)
        for k in range(4):
            p = pos_of('@e[type=tacztycoon:technical,limit=1]')
            if p:
                aim((p[0], p[1] + 1.4, p[2]), 0.4, eye)
            t.mark('fire%d' % k)
            xdo('mousedown', 1)
            time.sleep(1.1)
            xdo('mouseup', 1)
            time.sleep(0.2)
        t.mark('wreck')
        cmd('damage @e[type=tacztycoon:technical,limit=1] 2000 minecraft:explosion by TycoonCI')
        time.sleep(3.5)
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
    spectator(8)
    hud(False)
    x, y, z = P('ruins', -62, 13, -16)
    tp(x + 0.5, y, z + 0.5, 0, 28)
    time.sleep(3)
    with Take('ruins', 'the wasteland: ruined house, gas station, roadblock, quarantine camp, crash site'):
        time.sleep(0.3)
        pan(0, 0, 13.0, keys=('a',))
        time.sleep(0.3)


def scene_events():
    go('events')
    flatten('events', -45, -25, 50, 55)
    cmd('time set 9500', 'kill @e[type=item]')
    spectator(0)
    hud(False)
    cx, cy, cz = P('events', 0, 0, 0)
    x, y, z = P('events', -7, 0, -11)
    tp(x + 0.5, y + 0.5, z + 0.5, at=(cx + 0.5, cy + 60, cz + 0.5))
    time.sleep(2)
    with Take('supply_drop', 'a supply drop parachutes in with a red flare') as t:
        cmd('tycoon admin event at supply_drop %d %d %d' % (cx, cy, cz))
        time.sleep(1.0)
        start = cam['pitch']
        target = yaw_pitch((x + 0.5, y + 2.1, z + 0.5), (cx + 0.5, cy + 1, cz + 0.5))[1]
        pan(0, target - start, 15.0)
        t.mark('landed?')
        time.sleep(4.0)
    sx, sy, sz = P('events', 28, 0, 30)
    cmd('tycoon admin event at crash_site %d %d %d' % (sx, sy, sz))
    spectator(3)
    x, y, z = P('events', 10, 9, 10)
    tp(x + 0.5, y, z + 0.5, at=(sx, sy + 1, sz))
    time.sleep(4)
    with Take('crash_site', 'a helicopter crash site, guarded'):
        pan(-14, 2, 7.5, keys=('d',))
    vx, vy, vz = P('events', -28, 0, 32)
    cmd('tycoon admin event at convoy %d %d %d' % (vx, vy, vz))
    x, y, z = P('events', -12, 7, 14)
    tp(x + 0.5, y, z + 0.5, at=(vx, vy + 1, vz))
    time.sleep(4)
    with Take('convoy', 'a wrecked convoy to scavenge'):
        pan(14, 2, 7.5, keys=('a',))
    cmd('tycoon admin event clear', 'kill @e[type=#tacztycoon:armed_undead]', 'kill @e[type=item]')


def scene_breach():
    go('breach')
    flatten('breach', -16, -16, 16, 20)
    cmd('time set 11000', 'kill @e[type=item]')
    x0, y0, z0 = P('breach', -3, -1, -3)
    x1, y1, z1 = P('breach', 3, 4, 3)
    cmd('fill %d %d %d %d %d %d minecraft:oak_planks hollow' % (x0, y0, z0, x1, y1, z1))
    cmd('fill %s %s minecraft:oak_log' % (S('breach', -3, 0, -3), S('breach', -3, 3, -3)),
        'fill %s %s minecraft:oak_log' % (S('breach', 3, 0, -3), S('breach', 3, 3, -3)),
        'fill %s %s minecraft:oak_log' % (S('breach', -3, 0, 3), S('breach', -3, 3, 3)),
        'fill %s %s minecraft:oak_log' % (S('breach', 3, 0, 3), S('breach', 3, 3, 3)))
    cmd('setblock %s minecraft:oak_door[facing=south,half=lower,hinge=left,open=false]' % S('breach', 0, 0, 3),
        'setblock %s minecraft:oak_door[facing=south,half=upper,hinge=left,open=false]' % S('breach', 0, 1, 3),
        'setblock %s minecraft:glass_pane' % S('breach', -2, 1, 3), 'setblock %s minecraft:glass_pane' % S('breach', 2, 1, 3),
        'setblock %s minecraft:lantern' % S('breach', 1, 2, 4))
    spectator(0)
    hud(False)
    x, y, z = P('breach', 5, 1, 9)
    tp(x + 0.5, y + 0.3, z + 0.5, at=P('breach', 0, 1, 3))
    time.sleep(3)
    with Take('breach', 'a horde juggernaut breaks the door down (doors only, never walls)') as t:
        off = log_size()
        cmd('tycoon admin breach %s' % S('breach', 0, -1, 0))
        m = wait_log(r'goes for minecraft:oak_door', off, 30)
        t.mark('goes_for' if m else 'no_goes_for')
        m = wait_log(r'broke through minecraft:oak_door', off, 50)
        t.mark('broke' if m else 'not_broken')
        time.sleep(4)
    cmd('kill @e[type=#tacztycoon:armed_undead]', 'kill @e[type=minecraft:villager]', 'kill @e[type=item]')


def scene_horde():
    go('field')
    cmd('time set 12400', 'kill @e[type=item]')
    survivor()
    x, y, z = P('field', 0, 0, 4)
    tp(x + 0.5, y, z + 0.5, 0, 2)
    gun('tacztycoon:warden', 75)
    hud(True)
    time.sleep(2)
    eye = (x + 0.5, y + 1.62, z + 0.5)
    cmd('tycoon wave start TycoonCI 3')
    # wait until the first armed zombies are close
    for _ in range(30):
        p = pos_of('@e[type=#tacztycoon:armed_undead,sort=nearest,limit=1]')
        if p and math.hypot(p[0] - eye[0], p[2] - eye[2]) < 24:
            break
        time.sleep(1)
    with Take('horde_fight', 'horde wave: armed zombies close in at sunset, shots telegraphed by red lasers') as t:
        for k in range(7):
            p = pos_of('@e[type=#tacztycoon:armed_undead,sort=nearest,limit=1]')
            if p:
                aim((p[0], p[1] + 1.3, p[2]), 0.5, eye)
            t.mark('burst%d' % k)
            xdo('mousedown', 1)
            time.sleep(0.8)
            xdo('mouseup', 1)
            time.sleep(0.6)
        time.sleep(1)
    cmd('tycoon wave stop', 'kill @e[type=#tacztycoon:armed_undead]', 'kill @e[type=item]')


def scene_blood_moon():
    cmd('time set 162000')
    spectator(0)
    hud(False)
    x, y, z = P('field', 0, 1, -10)
    tp(x + 0.5, y, z + 0.5, 0, -2)
    time.sleep(4)
    with Take('blood_moon', 'horde night: the sky turns red under a blood moon'):
        time.sleep(0.5)
        pan(10, -80, 8.0)
        time.sleep(0.5)
    cmd('tycoon wave stop', 'kill @e[type=#tacztycoon:armed_undead]')


def scene_defence():
    go('defence')
    flatten('defence', -24, -16, 24, 40)
    cmd('time set 18000', 'kill @e[type=item]')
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
        'fill %s %s minecraft:air' % (d(-1, 0, 5), d(1, 0, 5)),
        'setblock %s tacztycoon:landmine' % d(-5, 0, 8), 'setblock %s tacztycoon:landmine' % d(5, 0, 8),
        'setblock %s tacztycoon:landmine' % d(0, 0, 9), 'setblock %s tacztycoon:landmine' % d(-9, 0, 10),
        'setblock %s tacztycoon:landmine' % d(9, 0, 10),
        'setblock %s tacztycoon:claymore[facing=south]' % d(-8, 0, 7),
        'setblock %s tacztycoon:claymore[facing=south]' % d(8, 0, 7),
        'fill %s %s tacztycoon:wooden_barricade' % (d(-12, 0, -3), d(-10, 1, -3)),
        'setblock %s tacztycoon:spotlight' % d(-7, 3, 0), 'data merge block %s {Energy:20000}' % d(-7, 3, 0),
        'setblock %s tacztycoon:spotlight' % d(7, 3, 0), 'data merge block %s {Energy:20000}' % d(7, 3, 0))
    for v, dx, dz, yaw, roll in [('apc', -18, 22, 30, 4), ('technical', 18, 20, -70, -6), ('battle_tank', -4, 34, 10, 3)]:
        x, y, z = P('defence', dx, 0, dz)
        cmd('summon tacztycoon:wreck %d.5 %d %d.5 {Variant:"%s",Rotation:[%.1ff,0.0f],Roll:%.1ff}' % (x, y, z, v, yaw, roll))
    survivor()
    hud(False)
    x, y, z = P('defence', 0, 3, 0)  # on top of the wall, above the gate
    tp(x + 0.5, y, z + 0.5, 0, 14)
    time.sleep(4)
    with Take('defence_night', 'night attack on a fortified wall: spotlights, barbed wire, landmines, claymores') as t:
        for dx, dz in [(-9, 26), (-4, 29), (0, 25), (4, 30), (8, 27), (-12, 32), (12, 31), (2, 34)]:
            cmd('summon minecraft:husk %s {PersistenceRequired:1b,Tags:["vid"]}' % d(dx, 0, dz))
        t.mark('husks')
        time.sleep(4)
        pan(-12, 4, 6.0)
        pan(20, 0, 8.0)
        time.sleep(4)
    cmd('kill @e[tag=vid]', 'kill @e[type=item]')


def scene_evac():
    go('evac')
    flatten('evac', -30, -30, 30, 30)
    cmd('time set 20000', 'kill @e[type=item]')
    bx, by, bz = P('evac', 0, 0, 0)
    cmd('setblock %d %d %d tacztycoon:evac_beacon[facing=north]' % (bx, by, bz))
    survivor()
    x, y, z = P('evac', 0, 0, -9)
    tp(x + 0.5, y, z + 0.5, 0, 0)
    gun('tacztycoon:warden', 75)
    cmd('tycoon admin finale start TycoonCI %d %d %d' % (bx, by, bz))
    time.sleep(8)
    cmd('tycoon admin finale dawn')
    time.sleep(1)
    hud(False)
    x, y, z = P('evac', -15, 0, -15)
    tp(x + 0.5, y, z + 0.5, at=(bx + 0.5, by + 5, bz + 0.5))
    with Take('evac_landing', 'dawn: the evac helicopter comes in and lands at the beacon') as t:
        time.sleep(7)
        pan(4, 4, 8.0)
        t.mark('landed?')
        time.sleep(3)
    with Take('evac_takeoff', 'aboard: the helicopter lifts off') as t:
        cmd('tycoon admin finale board')
        t.mark('board')
        time.sleep(11)
    key('Escape')
    time.sleep(1)
    cmd('tycoon admin finale status')


SCENES = [build_base, scene_base, scene_turret, scene_aerial, scene_fps, scene_vehicles, scene_technical,
          scene_ruins, scene_events, scene_breach, scene_horde, scene_blood_moon, scene_defence, scene_evac]


def main():
    cmd('gamerule sendCommandFeedback false', 'gamerule announceAdvancements false', 'gamerule doDaylightCycle false',
        'gamerule doWeatherCycle false', 'gamerule doMobSpawning false', 'gamerule doFireTick false',
        'gamerule doImmediateRespawn true', 'gamerule keepInventory true', 'gamerule mobGriefing true',
        'difficulty normal', 'weather clear', 'time set 3000')
    find_anchor()
    only = os.environ.get('SCENES')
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
    say('done')


if __name__ == '__main__':
    sys.exit(main())
