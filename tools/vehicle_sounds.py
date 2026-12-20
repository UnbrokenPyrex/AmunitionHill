"""Vehicle sounds from outside recordings (CC0 / CC BY, listed in tools/sound_sources.json).

    git fetch origin +sound-raw:refs/remotes/origin/sound-raw
    git archive origin/sound-raw raw | tar -x -C /tmp/sraw
    python3 tools/vehicle_sounds.py /tmp/sraw/raw

Cuts seamless loops from the steadiest stretch of each engine recording, splits shots and ricochets at their onsets,
gives the tank gun a heavier low end and a rolling tail, and normalises everything; writes .ogg files under
sounds/vehicle/, the vehicle entries of sounds.json and SOUND_CREDITS.md. Needs numpy, scipy and ffmpeg (libvorbis).
"""
import json
import os
import subprocess
import sys
import tempfile

import numpy as np
from scipy import signal

SR = 44100
HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'tacztycoon')
OUT = os.path.join(ASSETS, 'sounds', 'vehicle')
CREDITS = os.path.join(HERE, '..', 'SOUND_CREDITS.md')
RAW = None
USED = {}      # raw key -> what it became


# ---------------------------------------------------------------- io
def load(key, start=None, end=None, rate=1.0):
    """A recording as mono float at SR; rate > 1 plays it faster and higher."""
    path = key if os.path.isabs(key) else os.path.join(RAW, key if '.' in key else key + '.mp3')
    cmd = ['ffmpeg', '-v', 'error']
    if start is not None:
        cmd += ['-ss', str(start)]
    if end is not None:
        cmd += ['-to', str(end)]
    cmd += ['-i', path, '-ac', '1', '-ar', str(SR), '-f', 'f32le', '-']
    raw = subprocess.run(cmd, capture_output=True, check=True).stdout
    x = np.frombuffer(raw, np.float32).astype(np.float64)
    return pitch(x, rate) if rate != 1.0 else x


def write(name, x, uses):
    x = np.clip(x, -1.0, 1.0)
    os.makedirs(OUT, exist_ok=True)
    with tempfile.NamedTemporaryFile(suffix='.wav', delete=False) as f:
        wav = f.name
    import soundfile as sf
    sf.write(wav, x.astype(np.float32), SR, subtype='PCM_16')
    out = os.path.join(OUT, name + '.ogg')
    subprocess.run(['ffmpeg', '-y', '-v', 'error', '-i', wav, '-ac', '1', '-c:a', 'libvorbis', '-q:a', '5', out], check=True)
    os.unlink(wav)
    for k in uses:
        USED.setdefault(k, []).append(name)
    print(f'  {name:28s} {len(x) / SR:5.2f}s  peak {20 * np.log10(np.abs(x).max() + 1e-9):6.1f} dB')


# ---------------------------------------------------------------- shaping
def env(x, win=0.02):
    n = int(SR * win)
    m = len(x) // n
    return np.sqrt((x[:m * n].reshape(m, n) ** 2).mean(1) + 1e-12)


def peak_norm(x, db=-1.0):
    return x / (np.abs(x).max() + 1e-9) * 10 ** (db / 20)


def rms_norm(x, db=-16.0, ceiling=-1.0):
    y = x / (np.sqrt((x ** 2).mean()) + 1e-9) * 10 ** (db / 20)
    top = np.abs(y).max()
    return y if top <= 10 ** (ceiling / 20) else y / top * 10 ** (ceiling / 20)


def highpass(x, hz, order=2):
    b, a = signal.butter(order, hz / (SR / 2), 'high')
    return signal.filtfilt(b, a, x)


def lowpass(x, hz, order=2):
    b, a = signal.butter(order, hz / (SR / 2), 'low')
    return signal.filtfilt(b, a, x)


def low_shelf(x, hz, gain_db):
    """Boost (or cut) below hz: the low band, added back scaled."""
    low = lowpass(x, hz, 2)
    return x + low * (10 ** (gain_db / 20) - 1.0)


def fade(x, fin=0.004, fout=0.05):
    x = x.copy()
    a, b = int(SR * fin), int(SR * fout)
    if a:
        x[:a] *= np.linspace(0, 1, a)
    if b:
        x[-b:] *= np.linspace(1, 0, b) ** 2
    return x


def trim_onset(x, thresh_db=-30.0, pre=0.006):
    e = 20 * np.log10(env(x, 0.002))
    top = e.max()
    i = int(np.argmax(e > top + thresh_db))
    s = max(0, int(i * 0.002 * SR - pre * SR))
    return x[s:]


def decay_to(x, seconds, tail=0.25):
    """Cut to a length with an exponential fade over the last part (keeps the attack untouched)."""
    n = min(len(x), int(seconds * SR))
    y = x[:n].copy()
    t = int(tail * SR)
    if t < n:
        y[-t:] *= np.exp(-np.linspace(0, 6, t))
    return y


def onsets(x, min_gap=0.25, rise_db=10.0, floor_db=-28.0):
    e = 20 * np.log10(env(x, 0.005))
    top = e.max()
    out = []
    for i in range(2, len(e)):
        if e[i] - e[i - 2] > rise_db and e[i] > top + floor_db:
            if not out or (i - out[-1]) * 0.005 > min_gap:
                out.append(i)
    return [i * 0.005 for i in out]


def at_peak(x, t, search=0.45, pre=0.008):
    """Start index just before the loudest moment within `search` seconds after t (the actual impact)."""
    a, b = int(t * SR), int((t + search) * SR)
    e = env(x[a:b], 0.003)
    if len(e) == 0:
        return a
    return max(0, a + int(np.argmax(e) * 0.003 * SR) - int(pre * SR))


def best_window(x, seconds, hop=0.1):
    """Start of the steadiest stretch (least level wobble) of a length."""
    e = 20 * np.log10(env(x, 0.05))
    n = int(seconds / 0.05)
    best, at = 1e9, 0
    for s in range(0, max(1, len(e) - n), max(1, int(hop / 0.05))):
        w = e[s:s + n]
        score = w.std() + max(0, (e.max() - 12) - w.mean()) * 0.1
        if score < best:
            best, at = score, s
    return at * 0.05


def make_loop(x, seconds, xfade=0.4):
    """A seamless loop: the stretch, with its continuation crossfaded into its start."""
    st = best_window(x, seconds + xfade)
    s0 = int(st * SR)
    n, k = int(seconds * SR), int(xfade * SR)
    seg = x[s0:s0 + n + k]
    loop = seg[:n].copy()
    t = np.linspace(0, np.pi / 2, k)
    loop[:k] = seg[:k] * np.sin(t) + seg[n:n + k] * np.cos(t)
    return loop


def reverb_tail(x, seconds=2.2, mix=0.35, seed=1, lp=2500):
    """A rolling tail: the dry sound convolved with decaying, low-passed noise (an open valley's echo)."""
    rng = np.random.default_rng(seed)
    n = int(seconds * SR)
    ir = rng.standard_normal(n) * np.exp(-np.linspace(0, 7.5, n))
    ir = lowpass(ir, lp, 2)
    ir[:int(0.03 * SR)] *= np.linspace(0, 1, int(0.03 * SR))    # a short gap before the reflections
    wet = signal.fftconvolve(x, ir)
    wet = wet / (np.abs(wet).max() + 1e-9) * np.abs(x).max()
    y = np.zeros(len(wet))
    y[:len(x)] = x
    return y + wet * mix


def pitch(x, rate):
    """Faster and higher (rate > 1) by resampling."""
    return signal.resample(x, int(len(x) / rate))


# ---------------------------------------------------------------- the sounds
def engines():
    print('engines')
    write('engine_tank_idle', rms_norm(make_loop(load('fs_161897'), 5.0)), ['fs_161897'])
    write('engine_tank_drive', rms_norm(make_loop(load('fs_161895'), 5.0)), ['fs_161895'])
    write('tracks', rms_norm(make_loop(highpass(load('fs_161894', 4.8, 14.8), 120), 5.0), -15), ['fs_161894'])
    write('engine_diesel_idle', rms_norm(make_loop(load('fs_161896'), 5.0)), ['fs_161896'])
    write('engine_diesel_drive', rms_norm(make_loop(load('fs_161893', rate=1.18), 4.5)), ['fs_161893'])
    write('engine_truck', rms_norm(make_loop(load('fs_345336', 2.0, 14.5), 4.0)), ['fs_345336'])
    servo = load('fs_485355', rate=0.72)
    write('turret_servo', rms_norm(make_loop(lowpass(highpass(servo, 150), 3500), 3.0, 0.3), -18), ['fs_485355'])


def cannon():
    print('tank gun')
    for i, k in enumerate(['fs_161341', 'fs_161342', 'fs_161343'], start=1):
        x = trim_onset(load(k))
        x = low_shelf(x, 160, 6.0)
        x = reverb_tail(peak_norm(x), 2.4, 0.4, seed=i)
        write(f'tank_cannon_{i}', fade(peak_norm(decay_to(x, 3.2, 1.2))), [k])
    print('autocannon')
    for i, k in enumerate(['fs_161341', 'fs_161342', 'fs_161343'], start=1):
        x = trim_onset(load(k))
        x = pitch(x, 1.45)
        x = decay_to(x, 0.55, 0.3)
        x = reverb_tail(peak_norm(x), 0.9, 0.25, seed=10 + i, lp=3500)
        write(f'autocannon_{i}', fade(peak_norm(decay_to(x, 1.2, 0.5))), [k])


def explosions():
    print('explosions')
    for i, k in enumerate(['fs_855798', 'fs_855893', 'fs_855898'], start=1):
        x = low_shelf(trim_onset(load(k)), 140, 4.0)
        write(f'shell_explode_{i}', fade(peak_norm(decay_to(x, 2.2, 0.6))), [k])
    big = low_shelf(trim_onset(load('fs_855896')), 120, 5.0)
    second = trim_onset(load('fs_855798'))
    s = int(0.95 * SR)
    y = np.zeros(max(len(big), s + len(second)))
    y[:len(big)] += peak_norm(big)
    y[s:s + len(second)] += peak_norm(highpass(second, 250)) * 0.3     # ammunition cooking off a moment later
    write('vehicle_explode', fade(peak_norm(decay_to(y, 3.6, 1.0))), ['fs_855896', 'fs_855798'])


def hits():
    print('ricochets and armour hits')
    x = load('fs_675955')
    n = 0
    for t in onsets(x, 0.6):
        s = at_peak(x, max(0, t - 0.02), 0.25, 0.01)
        seg = x[s:s + int(1.3 * SR)]
        if len(seg) < 0.5 * SR or np.abs(seg).max() < 0.02:
            continue
        n += 1
        write(f'ricochet_{n}', fade(peak_norm(decay_to(highpass(seg, 300), 1.2, 0.5), -3)), ['fs_675955'])
        if n == 6:
            break
    x = load('fs_675951')
    n = 0
    for t in onsets(x, 0.8):
        s = at_peak(x, max(0, t - 0.02), 0.5, 0.004)
        seg = x[s:s + int(0.7 * SR)]
        if len(seg) < 0.3 * SR or np.abs(seg).max() < 0.02:
            continue
        n += 1
        write(f'armor_hit_{n}', fade(peak_norm(decay_to(highpass(seg, 200), 0.65, 0.35), -2)), ['fs_675951'])
        if n == 6:
            break
    # the breech: a heavy metal latch, then the round seating
    a = trim_onset(load(os.path.join(RAW, 'oga_metal_interactions', 'metal_interactions', 'metal_interaction2.wav')))
    b = trim_onset(load(os.path.join(RAW, 'oga_metal_interactions', 'metal_interactions', 'metal_button_press2.wav')))
    a, b = peak_norm(pitch(a, 0.8)), peak_norm(pitch(b, 0.75)) * 0.9
    s = int(0.28 * SR)
    y = np.zeros(max(len(a), s + len(b)))
    y[:len(a)] += a
    y[s:s + len(b)] += b
    write('cannon_reload', fade(peak_norm(low_shelf(y, 300, 3.0), -2)), ['oga_metal_interactions'])


def shot_peaks(x, min_gap=0.07, below=18.0):
    """Times of the individual shots in a burst: local peaks of a fine envelope, min_gap apart."""
    e = 20 * np.log10(env(x, 0.003))
    top = e.max()
    out = []
    i = 1
    while i < len(e) - 1:
        if e[i] > top - below and e[i] >= e[i - 1] and e[i] >= e[i + 1]:
            j = i + int(min_gap / 0.003)
            k = i + int(np.argmax(e[i:j])) if j > i else i
            if not out or (k - out[-1]) * 0.003 >= min_gap:
                out.append(k)
            i = j
        else:
            i += 1
    return [k * 0.003 for k in out]


def guns(raw_has):
    """Machine guns, one shot per sound (the game fires them in quick succession, so bursts build themselves):
    shots cut out of a clean recorded burst for the light MGs, a .50 BMG single shot for the heavy ones."""
    print('machine guns')
    if raw_has('fs_482122'):
        x = load('fs_482122')
        times = shot_peaks(x)
        n = 0
        for t, nxt in zip(times, times[1:] + [times[-1] + 0.12]):
            s0 = max(0, int((t - 0.004) * SR))
            span = min(nxt - t, 0.12)
            seg = fade(x[s0:s0 + int(span * SR)], 0.002, 0.02)
            if len(seg) < 0.05 * SR:
                continue
            y = reverb_tail(peak_norm(low_shelf(seg, 180, 2.0)), 0.45, 0.3, seed=20 + n, lp=4000)
            n += 1
            write(f'mg_{n}', fade(peak_norm(decay_to(y, 0.5, 0.3), -2)), ['fs_482122'])
            if n == 6:
                break
    if raw_has('fs_668071'):
        x = trim_onset(load('fs_668071'))
        x = low_shelf(decay_to(x, 0.3, 0.18), 140, 4.0)
        for i, r in enumerate([1.0, 0.94, 1.06], start=1):
            y = reverb_tail(peak_norm(pitch(x, r)), 0.4, 0.16, seed=30 + i, lp=3000)
            write(f'hmg_{i}', fade(peak_norm(decay_to(y, 0.5, 0.3), -1)), ['fs_668071'])


SOUND_EVENTS = {
    'engine_tank': ['engine_tank_idle'],
    'engine_tank_drive': ['engine_tank_drive'],
    'tracks': ['tracks'],
    'engine_diesel': ['engine_diesel_idle'],
    'engine_diesel_drive': ['engine_diesel_drive'],
    'engine_truck': ['engine_truck'],
    'turret_servo': ['turret_servo'],
    'tank_cannon': ['tank_cannon_1', 'tank_cannon_2', 'tank_cannon_3'],
    'autocannon': ['autocannon_1', 'autocannon_2', 'autocannon_3'],
    'shell_explode': ['shell_explode_1', 'shell_explode_2', 'shell_explode_3'],
    'vehicle_explode': ['vehicle_explode'],
    'ricochet': ['ricochet_%d'],
    'armor_hit': ['armor_hit_%d'],
    'cannon_reload': ['cannon_reload'],
    'vehicle_mg': ['mg_%d'],
    'vehicle_hmg': ['hmg_%d'],
}
SUBTITLES = {
    'engine_tank': 'Tank engine', 'engine_tank_drive': 'Tank engine', 'tracks': 'Tank tracks clatter',
    'engine_diesel': 'Diesel engine', 'engine_diesel_drive': 'Diesel engine', 'engine_truck': 'Truck engine',
    'turret_servo': 'Turret traverses', 'tank_cannon': 'Tank gun fires', 'autocannon': 'Autocannon fires',
    'shell_explode': 'Shell explodes', 'vehicle_explode': 'Vehicle explodes', 'ricochet': 'Ricochet',
    'armor_hit': 'Bullet hits armour', 'cannon_reload': 'Gun breech closes', 'vehicle_mg': 'Machine gun fires',
    'vehicle_hmg': 'Heavy machine gun fires',
}


def sounds_json():
    """tools/data/vehicle_sounds.json: event -> files and subtitle; tools/datagen.py merges it into sounds.json."""
    have = {f[:-4] for f in os.listdir(OUT)}
    loops = {'engine_tank', 'engine_tank_drive', 'tracks', 'engine_diesel', 'engine_diesel_drive', 'engine_truck', 'turret_servo'}
    out = {}
    for ev, files in SOUND_EVENTS.items():
        names = []
        for f in files:
            if '%d' in f:
                stem = f.split('%')[0]
                names += sorted((h for h in have if h.startswith(stem) and h[len(stem):].isdigit()), key=lambda h: int(h[len(stem):]))
            elif f in have:
                names.append(f)
        if names:
            out[ev] = {'subtitle': SUBTITLES[ev], 'files': ['vehicle/' + n for n in names], 'loop': True}
        elif ev == 'vehicle_hmg':
            out[ev] = {'subtitle': SUBTITLES[ev], 'files': ['vehicle_mg'], 'loop': True}  # until a recording is in
    json.dump(out, open(os.path.join(HERE, 'data', 'vehicle_sounds.json'), 'w'), indent=1)


def credits():
    meta = json.load(open(os.path.join(RAW, 'meta.json')))
    lines = ['# Sound credits', '',
             'Vehicle sounds in TaCZ Tycoon are cut, looped and mixed from these recordings (made with',
             '`tools/vehicle_sounds.py`). Thank you to everyone who shares their recordings.', '',
             '| Recording | Author | Licence | Used for |', '|---|---|---|---|']
    for k in sorted(USED):
        m = meta.get(k, {})
        title = (m.get('title') or k).replace('&quot;', '"').replace(' by ' + m.get('author', ''), '')
        page = m.get('page', '')
        lic = m.get('licence') or m.get('license') or '?'
        lines.append(f"| [{title}]({page}) | {m.get('author', '?')} | {lic} | {', '.join(sorted(set(USED[k])))} |")
    lines += ['', 'CC BY recordings are used under their licence with the credit above (and were modified: trimmed, looped,',
              'pitched, filtered and mixed). CC0 recordings need no credit, but get one anyway.', '']
    open(CREDITS, 'w').write('\n'.join(lines))
    print('wrote', CREDITS)


def main(raw):
    global RAW
    RAW = raw
    meta = json.load(open(os.path.join(raw, 'meta.json')))

    def has(k):
        return bool(meta.get(k, {}).get('file'))
    for f in os.listdir(OUT) if os.path.isdir(OUT) else []:
        os.unlink(os.path.join(OUT, f))
    engines()
    cannon()
    explosions()
    hits()
    guns(has)
    sounds_json()
    credits()


if __name__ == '__main__':
    main(sys.argv[1])
