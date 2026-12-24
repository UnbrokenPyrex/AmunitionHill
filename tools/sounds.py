"""Synthesizes the Tycoon Edition's own sound effects (machines, turrets, money, hordes, monsters) as mono Ogg Vorbis.

Run: python3 tools/sounds.py   (needs numpy, scipy and ffmpeg with libvorbis). Gun sounds stay TaCZ's.
Every sound is made from oscillators, filtered noise and envelopes with a fixed random seed, so the output is stable.
"""
import os
import subprocess
import tempfile
import wave

import numpy as np
from scipy import signal

SR = 44100
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'src/main/resources/assets/tacztycoon/sounds')


def t(dur):
    return np.arange(int(SR * dur)) / SR


def env(n, attack=0.005, release=0.1, hold=None):
    """Linear attack, flat, exponential-ish release over n samples."""
    e = np.ones(n)
    a = max(1, int(SR * attack))
    r = max(1, int(SR * release))
    e[:a] = np.linspace(0, 1, a)
    if r < n:
        e[-r:] *= np.linspace(1, 0, r) ** 2
    return e


def decay(n, tau):
    return np.exp(-np.arange(n) / (SR * tau))


def noise(n, seed):
    return np.random.default_rng(seed).standard_normal(n)


def bp(x, lo, hi, order=2):
    b, a = signal.butter(order, [lo / (SR / 2), hi / (SR / 2)], btype='band')
    return signal.lfilter(b, a, x)


def lp(x, f, order=2):
    b, a = signal.butter(order, f / (SR / 2), btype='low')
    return signal.lfilter(b, a, x)


def hp(x, f, order=2):
    b, a = signal.butter(order, f / (SR / 2), btype='high')
    return signal.lfilter(b, a, x)


def osc(freq, dur, kind='sine', phase=0.0):
    """freq may be a number or an array (a sweep)."""
    n = int(SR * dur)
    f = np.broadcast_to(np.asarray(freq, dtype=float), (n,))
    ph = 2 * np.pi * np.cumsum(f) / SR + phase
    if kind == 'sine':
        return np.sin(ph)
    if kind == 'saw':
        return 2 * ((ph / (2 * np.pi)) % 1.0) - 1
    if kind == 'square':
        return np.sign(np.sin(ph))
    if kind == 'tri':
        return 2 * np.abs(2 * ((ph / (2 * np.pi)) % 1.0) - 1) - 1
    raise ValueError(kind)


def place(buf, x, at):
    i = int(SR * at)
    end = min(len(buf), i + len(x))
    buf[i:end] += x[:end - i]
    return buf


def click(dur=0.02, freq=3000, seed=1, tau=0.004):
    n = int(SR * dur)
    return bp(noise(n, seed), freq * 0.6, min(freq * 1.6, 20000)) * decay(n, tau)


def clank(dur=0.35, base=420, seed=2, tau=0.08):
    """Struck metal: a few inharmonic partials plus a noise transient."""
    n = int(SR * dur)
    x = np.zeros(n)
    for k, ratio in enumerate([1.0, 2.76, 5.40, 8.93]):
        x += osc(base * ratio, dur) * decay(n, tau / (1 + k * 0.6)) / (1 + k)
    place(x, click(0.03, 2500, seed) * 2, 0.0)
    return x


def bell(freq, dur, tau=0.4):
    n = int(SR * dur)
    x = np.zeros(n)
    for ratio, amp in [(1.0, 1.0), (2.0, 0.6), (2.76, 0.4), (5.4, 0.25), (8.93, 0.1)]:
        x += amp * osc(freq * ratio, dur) * decay(n, tau / ratio ** 0.4)
    return x


def brass(freq, dur):
    n = int(SR * dur)
    vib = 1 + 0.004 * np.sin(2 * np.pi * 5.5 * t(dur))
    x = osc(freq * vib, dur, 'saw') * 0.7 + osc(freq * 2 * vib, dur, 'saw') * 0.25
    x = lp(x, min(freq * 6, 9000))
    return x * env(n, 0.03, min(0.25, dur * 0.5))


def finish(x, peak=0.89):
    x = np.asarray(x, dtype=float)
    x = x - np.mean(x)
    m = np.max(np.abs(x)) or 1.0
    x = x / m * peak
    fade = min(len(x), int(SR * 0.01))
    x[-fade:] *= np.linspace(1, 0, fade)
    return x


# ------------------------------------------------------------------------------------------------- the sounds
def machine_run():
    d = 1.8
    n = int(SR * d)
    hum = osc(55, d, 'saw') * 0.5 + osc(110, d) * 0.4 + osc(165, d) * 0.15
    hum = lp(hum, 500) * (1 + 0.15 * np.sin(2 * np.pi * 3 * t(d)))
    grind = bp(noise(n, 11), 900, 2500) * 0.12 * (1 + 0.5 * np.sin(2 * np.pi * 6 * t(d)))
    x = (hum + grind) * env(n, 0.15, 0.4)
    for i, at in enumerate([0.25, 0.85, 1.35]):
        place(x, clank(0.3, 300 + 40 * i, seed=20 + i, tau=0.05) * 0.5, at)
    return finish(x, 0.6)


def multiblock_run():
    d = 2.2
    n = int(SR * d)
    hum = osc(41, d, 'saw') * 0.6 + osc(82, d) * 0.5 + osc(123, d, 'saw') * 0.2
    hum = lp(hum, 380) * (1 + 0.2 * np.sin(2 * np.pi * 1.5 * t(d)))
    hiss = hp(noise(n, 12), 3000) * 0.08 * env(n, 0.6, 0.6)
    piston = np.zeros(n)
    for i, at in enumerate([0.3, 1.0, 1.7]):
        place(piston, clank(0.45, 180 + 20 * i, seed=30 + i, tau=0.09) * 0.7, at)
        place(piston, bp(noise(int(SR * 0.3), 40 + i), 1500, 6000) * decay(int(SR * 0.3), 0.08) * 0.3, at + 0.08)
    x = (hum + hiss + piston) * env(n, 0.2, 0.5)
    return finish(x, 0.65)


def multiblock_form():
    d = 2.6
    n = int(SR * d)
    x = np.zeros(n)
    place(x, clank(1.2, 140, seed=50, tau=0.35) * 1.5, 0.0)
    place(x, lp(noise(int(SR * 0.25), 51), 300) * decay(int(SR * 0.25), 0.07) * 2.5, 0.0)
    whine_t = t(1.6)
    whine = osc(180 + 700 * (whine_t / 1.6) ** 1.5, 1.6, 'saw') * 0.25
    whine = lp(whine, 2500) * env(len(whine), 0.3, 0.4)
    place(x, whine, 0.35)
    place(x, clank(0.8, 260, seed=52, tau=0.2), 1.75)
    steam = hp(noise(int(SR * 0.9), 53), 2500) * env(int(SR * 0.9), 0.02, 0.6) * 0.35
    place(x, steam, 1.8)
    return finish(x)


def wrench():
    d = 0.55
    x = np.zeros(int(SR * d))
    for i in range(6):
        place(x, click(0.03, 3500 + 200 * (i % 2), seed=60 + i, tau=0.005), 0.03 + i * 0.075)
        place(x, clank(0.06, 1800, seed=70 + i, tau=0.01) * 0.3, 0.03 + i * 0.075)
    return finish(x, 0.8)


def turret_target():
    d = 0.7
    x = np.zeros(int(SR * d))
    for i, (f, at) in enumerate([(1760, 0.0), (2350, 0.11)]):
        b = osc(f, 0.09, 'square') * 0.3 + osc(f, 0.09) * 0.5
        place(x, lp(b, 6000) * env(len(b), 0.003, 0.02), at)
    servo_t = t(0.42)
    servo = osc(300 + 180 * np.sin(np.pi * servo_t / 0.42), 0.42, 'saw') * 0.3
    servo = bp(servo + noise(len(servo), 80) * 0.15, 200, 3000) * env(len(servo), 0.06, 0.12)
    place(x, servo, 0.24)
    return finish(x, 0.75)


def turret_reload():
    d = 1.0
    x = np.zeros(int(SR * d))
    place(x, clank(0.2, 900, seed=90, tau=0.03), 0.05)          # mag out
    place(x, bp(noise(int(SR * 0.25), 91), 800, 4000) * decay(int(SR * 0.25), 0.07) * 0.5, 0.15)
    place(x, clank(0.25, 700, seed=92, tau=0.04) * 1.2, 0.5)     # mag in
    place(x, click(0.04, 2800, seed=93, tau=0.008) * 1.5, 0.78)  # charging handle
    place(x, clank(0.15, 1300, seed=94, tau=0.02), 0.84)
    return finish(x, 0.8)


def sale():
    d = 1.1
    x = np.zeros(int(SR * d))
    place(x, clank(0.12, 600, seed=100, tau=0.02) * 0.5, 0.0)      # key
    place(x, bell(2093, 0.9, 0.35) * 0.9, 0.08)                     # cha-
    place(x, bell(2637, 0.9, 0.4), 0.2)                              # -ching
    drawer = lp(noise(int(SR * 0.25), 101), 900) * decay(int(SR * 0.25), 0.06)
    place(x, drawer * 1.2, 0.28)
    coins = np.zeros(int(SR * 0.5))
    for i in range(7):
        place(coins, bell(3500 + 400 * (i % 3), 0.15, 0.04) * 0.25, 0.04 * i + 0.01 * (i % 2))
    place(x, coins, 0.4)
    return finish(x, 0.8)


def rank_up():
    d = 1.6
    x = np.zeros(int(SR * d))
    notes = [(523.25, 0.0, 0.18), (659.25, 0.16, 0.18), (783.99, 0.32, 0.18), (1046.5, 0.48, 1.0)]
    for f, at, dur in notes:
        place(x, brass(f, dur) * (1.0 if dur > 0.5 else 0.8), at)
        place(x, brass(f / 2, dur) * 0.35, at)
    place(x, bell(2093, 1.0, 0.4) * 0.25, 0.48)
    return finish(x, 0.8)


def order_complete():
    d = 1.3
    x = np.zeros(int(SR * d))
    for f, at in [(1318.5, 0.0), (1568.0, 0.12), (2093.0, 0.24)]:
        place(x, bell(f, 1.0, 0.5) * 0.8, at)
    return finish(x, 0.75)


def prestige():
    d = 3.0
    n = int(SR * d)
    x = np.zeros(n)
    chord = [261.63, 329.63, 392.0, 523.25, 659.25, 783.99]
    tt = t(d)
    swell = np.minimum(1, tt / 1.2) * np.exp(-np.maximum(0, tt - 1.8) / 0.6)
    for i, f in enumerate(chord):
        vib = 1 + 0.003 * np.sin(2 * np.pi * (4.5 + i * 0.3) * tt)
        x += (osc(f * vib, d) * 0.6 + osc(f * 2 * vib, d, 'tri') * 0.2) * swell / (1 + i * 0.2)
    rng = np.random.default_rng(110)
    for i in range(18):
        place(x, bell(rng.uniform(2500, 5000), 0.3, 0.06) * 0.15, rng.uniform(0.2, 2.3))
    return finish(x, 0.8)


def horde_siren():
    """An air-raid siren: two long wails, rising and falling, with the rotor's flutter."""
    d = 9.0
    tt = t(d)
    f = np.empty_like(tt)
    for k, (t0, t1) in enumerate([(0.0, 4.6), (4.6, 9.0)]):
        m = (tt >= t0) & (tt < t1)
        u = (tt[m] - t0) / (t1 - t0)
        rise = np.clip(u / 0.45, 0, 1)
        fall = np.clip((u - 0.62) / 0.38, 0, 1)
        f[m] = 220 + 560 * np.sin(np.pi * rise / 2) ** 1.5 - 470 * fall ** 1.3
    x = osc(f, d, 'saw') * 0.55 + osc(f * 1.5, d, 'saw') * 0.25 + osc(f * 2.0, d, 'square') * 0.08
    x = bp(x, 180, 2600)
    x *= env(len(x), 0.5, 1.2) * (1 + 0.12 * np.sin(2 * np.pi * 9 * tt))
    return finish(x, 0.85)


def boss_roar():
    d = 2.4
    n = int(SR * d)
    tt = t(d)
    f0 = 95 - 35 * (tt / d)
    growl = osc(f0 * (1 + 0.03 * np.sin(2 * np.pi * 23 * tt)), d, 'saw')
    growl += osc(f0 * 0.5, d, 'square') * 0.4
    breath = noise(n, 120)
    x = np.zeros(n)
    for fc, bw, amp in [(450, 160, 1.0), (1100, 300, 0.7), (2400, 600, 0.35)]:
        x += bp(growl * 0.7 + breath * 0.5, fc - bw, fc + bw) * amp
    x += lp(growl, 250) * 0.8
    x *= env(n, 0.12, 0.9) * (0.8 + 0.2 * np.sin(2 * np.pi * 3 * tt))
    x = np.tanh(x * 2.5)
    return finish(x, 0.78)


def shock_zap():
    d = 0.7
    n = int(SR * d)
    buzz = osc(120, d, 'square') * 0.3 + osc(240, d, 'saw') * 0.2
    crackle = hp(noise(n, 130), 2500) * (np.random.default_rng(131).random(n) > 0.985) * 3
    crackle = lp(crackle, 9000)
    arc = bp(noise(n, 132), 3000, 9000) * decay(n, 0.12) * 1.5
    x = (buzz * decay(n, 0.25) + crackle + arc) * env(n, 0.002, 0.2)
    return finish(np.tanh(x * 1.5), 0.72)


def void_blink():
    d = 0.8
    n = int(SR * d)
    tt = t(d)
    sweep = np.zeros(n)
    nz = noise(n, 140)
    # a filter sweep down then up, done in blocks
    blocks = 40
    size = n // blocks
    for i in range(blocks):
        c = 4000 * (1 - i / blocks) ** 2 + 300
        seg = bp(nz[i * size:(i + 1) * size], c * 0.7, min(c * 1.4, 20000))
        sweep[i * size:(i + 1) * size] = seg
    whoosh = sweep * np.sin(np.pi * tt / d) ** 2
    thump = osc(60 - 30 * tt, d) * decay(n, 0.12)
    shimmer = osc(880 * (1 + 0.5 * tt), d) * 0.15 * decay(n, 0.3)
    return finish(whoosh + thump * 0.8 + shimmer, 0.85)


def soul_wail():
    d = 1.6
    n = int(SR * d)
    tt = t(d)
    f = 520 + 180 * np.sin(np.pi * tt / d) - 120 * tt
    vib = 1 + 0.02 * np.sin(2 * np.pi * 6 * tt)
    voice = osc(f * vib, d) + osc(f * 2 * vib, d) * 0.3 + osc(f * 3 * vib, d) * 0.1
    breath = bp(noise(n, 150), 800, 3000) * 0.2
    x = (voice + breath) * env(n, 0.3, 0.7)
    # a faint echo
    echo = np.zeros(n)
    place(echo, x * 0.35, 0.18)
    return finish(x + echo, 0.7)


def drafting():
    d = 0.9
    x = np.zeros(int(SR * d))
    rng = np.random.default_rng(160)
    at = 0.02
    for i in range(5):
        dur = rng.uniform(0.08, 0.16)
        stroke = bp(noise(int(SR * dur), 161 + i), 2500, 7000) * env(int(SR * dur), 0.01, 0.03)
        place(x, stroke * rng.uniform(0.5, 1.0), at)
        at += dur + rng.uniform(0.02, 0.06)
    place(x, lp(noise(int(SR * 0.2), 170), 1200) * decay(int(SR * 0.2), 0.05) * 0.4, at)  # paper
    return finish(x, 0.6)


def enemy_aim():
    """An armed undead raises its gun: a click, then a rising whine (the warning to take cover or move)."""
    d = 0.55
    n = int(SR * d)
    tt = t(d)
    click = bp(noise(int(SR * 0.03), 180), 1500, 6000) * decay(int(SR * 0.03), 0.006)
    f = 420 * (3.2 ** (tt / d))
    whine = osc(f, d) + osc(f * 2, d) * 0.35 + osc(f * 3, d, 'square') * 0.06
    whine *= env(n, 0.06, 0.05) * (0.35 + 0.65 * tt / d)
    x = np.zeros(n)
    place(x, click * 1.2, 0.0)
    x += whine * 0.6
    return finish(x, 0.8)


def enemy_callout():
    """An armed undead barks to its squad (moving to flank, grenade out): a squelch, a guttural two-part growl, a squelch."""
    d = 0.95
    n = int(SR * d)
    x = np.zeros(n)
    sq = bp(noise(int(SR * 0.05), 911), 1200, 5200) * decay(int(SR * 0.05), 0.012)
    place(x, sq * 0.7, 0.0)
    for at, f0, dur in ((0.07, 96, 0.32), (0.43, 82, 0.4)):
        k = int(SR * dur)
        tt = np.arange(k) / SR
        f = f0 * (1.0 + 0.18 * np.sin(2 * np.pi * 5.5 * tt)) * (1.1 - 0.25 * tt / dur)
        ph = 2 * np.pi * np.cumsum(f) / SR
        voice = np.sign(np.sin(ph)) * 0.5 + np.sin(ph * 2.01) * 0.3 + np.sin(ph * 3.02) * 0.2
        rough = lp(noise(k, 77 + int(at * 100)), 900) * 0.6
        g = bp(voice * (0.7 + rough), 180, 2400) * env(k, 0.02, 0.09)
        place(x, g, at)
    place(x, sq * 0.5, 0.88)
    return finish(np.tanh(x * 2.2), 0.8)


def enemy_lock():
    """The aim locks: a sharp double chirp, right before the shot."""
    d = 0.32
    x = np.zeros(int(SR * d))
    for f, at, dur in [(3100, 0.0, 0.05), (4200, 0.07, 0.09)]:
        k = int(SR * dur)
        beep = (osc(f, dur, 'square') * 0.4 + osc(f, dur) * 0.6) * env(k, 0.002, 0.03)
        place(x, beep, at)
    return finish(lp(x, 9000), 0.85)


# ------------------------------------------------------------------------------------------------- vehicles
def _circular_noise(n, seed, lo, hi):
    """Band-limited noise that loops without a seam (shaped in the frequency domain)."""
    spec = np.fft.rfft(noise(n, seed))
    f = np.fft.rfftfreq(n, 1 / SR)
    spec[(f < lo) | (f > hi)] = 0
    return np.fft.irfft(spec, n)


def _loop(x, peak):
    x = np.asarray(x, dtype=float)
    x = x - np.mean(x)
    return x / (np.max(np.abs(x)) or 1.0) * peak


def _engine(d, fire_hz, seed, rumble_hi, clank=0.0):
    """A looping engine: firing pulses (whole cycles over d so the loop is seamless), rumble and, for tracks, clatter."""
    n = int(SR * d)
    tt = np.arange(n) / SR
    pulses = np.zeros(n)
    k = int(round(fire_hz * d))
    period = n / k
    rng = np.random.default_rng(seed)
    for i in range(k):
        at = int(i * period)
        m = int(SR * 0.035)
        p = osc(rng.uniform(55, 75), 0.035) * decay(m, 0.012) * rng.uniform(0.8, 1.0)
        end = min(n, at + m)
        pulses[at:end] += p[:end - at]
        if end - at < m:
            pulses[:m - (end - at)] += p[end - at:]
    body = osc(fire_hz, d) * 0.4 + osc(fire_hz / 2, d) * 0.5 + osc(fire_hz * 2, d) * 0.15
    rumble = _circular_noise(n, seed + 1, 25, rumble_hi) * 0.8
    hiss = _circular_noise(n, seed + 2, 900, 3000) * 0.06
    x = pulses * 1.4 + body * 0.6 + rumble + hiss
    if clank:
        # track links hitting the sprocket: little metallic knocks, also whole cycles
        kc = int(round(9 * d))
        for i in range(kc):
            at = int(i * n / kc)
            m = int(SR * 0.04)
            c = (bp(noise(m, seed + 10 + i), 1800, 5200) + osc(rng.uniform(900, 1300), 0.04) * 0.4) * decay(m, 0.008)
            end = min(n, at + m)
            x[at:end] += c[:end - at] * clank
    return _loop(x, 0.7)


def engine_diesel():
    """Wheeled vehicles: a diesel at a fast idle. Loops; the game raises its pitch with speed."""
    return _engine(2.0, 28.0, 300, 220)


def engine_tank():
    """Tanks: a deep turbine-diesel with track clatter. Loops."""
    return _engine(2.0, 18.0, 320, 160, clank=0.35)


def tank_cannon():
    """The main gun: a huge crack, a low boom and a rolling tail."""
    d = 2.6
    n = int(SR * d)
    tt = t(d)
    crack = hp(noise(int(SR * 0.05), 340), 900) * decay(int(SR * 0.05), 0.012)
    boom = (osc(48 - 18 * tt, d) + osc(32 - 10 * tt, d) * 0.6) * decay(n, 0.35)
    body = lp(noise(n, 341), 600) * decay(n, 0.5) * 1.2
    tail = lp(noise(n, 342), 220) * decay(n, 1.1) * env(n, 0.15, 0.6) * 0.7
    x = boom * 1.1 + body + tail
    place(x, crack * 1.6, 0.0)
    return finish(x, 0.95)


def autocannon():
    """One autocannon round: a hard thump and a short crack."""
    d = 0.55
    n = int(SR * d)
    tt = t(d)
    crack = hp(noise(int(SR * 0.03), 350), 1200) * decay(int(SR * 0.03), 0.008)
    thump = osc(90 - 40 * tt, d) * decay(n, 0.09)
    body = lp(noise(n, 351), 1500) * decay(n, 0.12)
    x = thump * 1.2 + body
    place(x, crack * 1.3, 0.0)
    return finish(x, 0.9)


def vehicle_mg():
    """One heavy machine-gun round (fired every few ticks it becomes the burst)."""
    d = 0.22
    n = int(SR * d)
    tt = t(d)
    crack = hp(noise(int(SR * 0.015), 360), 1500) * decay(int(SR * 0.015), 0.004)
    thump = osc(140 - 60 * tt, d) * decay(n, 0.04)
    body = bp(noise(n, 361), 300, 2600) * decay(n, 0.05)
    x = thump * 0.9 + body
    place(x, crack * 1.4, 0.0)
    return finish(x, 0.85)


def heli_rotor():
    """Two seconds of helicopter (loops): blade slap at about 5 per second, turbine whine, rotor wash."""
    d = 2.0
    n = int(SR * d)
    tt = t(d)
    x = np.zeros(n)
    slap_rate = 5.0  # 10 slaps in 2 s: loops cleanly
    for k in range(int(d * slap_rate)):
        s0 = int(k * SR / slap_rate)
        m = int(SR * 0.09)
        seg = bp(noise(m, 700 + k), 60, 420) * decay(m, 0.025) * 1.4 + osc(70, m / SR) * decay(m, 0.03) * 0.9
        end = min(n, s0 + m)
        x[s0:end] += seg[:end - s0]
    whine = osc(1800 + 6 * np.sin(2 * np.pi * 0.5 * tt), d) * 0.04 + osc(3600, d) * 0.015
    wash = lp(noise(n, 777), 900) * 0.25
    x = x + whine + wash
    return finish(np.tanh(x * 1.3), 0.85)


def radio():
    """A field radio comes alive: a squelch burst, a bed of band-limited static and a two-tone call sign."""
    d = 1.15
    n = int(SR * d)
    x = np.zeros(n)
    sq = bp(noise(int(SR * 0.12), 501), 900, 4200) * env(int(SR * 0.12), 0.004, 0.06)
    place(x, sq * 0.9, 0.0)
    static = bp(noise(n, 502), 700, 3200) * env(n, 0.05, 0.25) * 0.22
    crackle = (noise(n, 503) > 2.6).astype(float) * noise(n, 504) * 0.5
    x += static + bp(crackle, 1500, 6000) * 0.35
    for f, at, dur in [(880, 0.22, 0.16), (1320, 0.42, 0.16), (880, 0.66, 0.22)]:
        k = int(SR * dur)
        tone = (osc(f, dur) * 0.7 + osc(f * 2, dur) * 0.15) * env(k, 0.004, 0.03)
        place(x, tone * 0.55, at)
    sq2 = bp(noise(int(SR * 0.08), 505), 900, 4200) * env(int(SR * 0.08), 0.002, 0.05)
    place(x, sq2 * 0.7, d - 0.1)
    return finish(bp(x, 300, 5000), 0.8)


def jet_flyby():
    """A ground-attack jet passing low: a distant hiss that swells to a twin-turbofan roar and whine, the pitch dropping
    as it goes past (Doppler), then the rumble rolling away."""
    d = 5.5
    n = int(SR * d)
    tt = t(d)
    pass_t = 2.3
    # closeness envelope: 1 at the pass, falling off before and after
    near = 1.0 / (1.0 + ((tt - pass_t) / 0.55) ** 2)
    # Doppler: the whine falls from about +18% to -15% through the pass
    shift = 1.0 + 0.17 * np.tanh(-(tt - pass_t) / 0.35)
    phase = 2 * np.pi * np.cumsum(2300.0 * shift) / SR
    whine = (np.sin(phase) * 0.06 + np.sin(phase * 1.5) * 0.03) * near ** 1.5
    roar = lp(noise(n, 801), 1800) * (0.15 + 0.85 * near) * 0.9
    hiss = bp(noise(n, 802), 1500, 7000) * near ** 2 * 0.35
    rumble = lp(noise(n, 803), 160) * (0.2 + 0.8 * near) * 1.6
    tail = lp(noise(n, 804), 400) * np.clip((tt - pass_t) / 0.6, 0, 1) * np.exp(-np.maximum(tt - pass_t, 0) / 1.8) * 0.9
    x = roar + hiss + rumble + whine + tail
    x *= env(n, 0.8, 1.2)
    return finish(np.tanh(x * 1.6), 0.9)


def artillery_incoming():
    """An incoming shell: a falling whistle that gets louder and lower until it hits (the blast is separate)."""
    d = 1.35
    n = int(SR * d)
    tt = t(d)
    f = 1650 - 900 * (tt / d) ** 1.4
    phase = 2 * np.pi * np.cumsum(f) / SR
    tone = np.sin(phase) * (0.15 + 0.85 * (tt / d) ** 2)
    air = bp(noise(n, 810), 900, 3500) * (tt / d) ** 2 * 0.45
    x = tone * 0.6 + air
    x *= env(n, 0.3, 0.02)
    return finish(x, 0.8)


def airstrike_blast():
    """A heavy bomb going off: a deep thump, the crack, then a long rumbling tail and falling debris."""
    d = 3.2
    n = int(SR * d)
    tt = t(d)
    thump = np.sin(2 * np.pi * np.cumsum(38 + 90 * np.exp(-tt * 9)) / SR) * np.exp(-tt * 2.6) * 1.4
    crack = hp(noise(n, 820), 900) * np.exp(-tt * 18) * 1.1
    body = lp(noise(n, 821), 700) * np.exp(-tt * 1.6) * 1.3
    rumble = lp(noise(n, 822), 120) * np.exp(-tt * 0.9) * 1.8
    debris = np.zeros(n)
    rng = np.random.default_rng(823)
    for _ in range(40):
        at = 0.4 + rng.random() * 2.2
        k = int(SR * 0.04)
        hit = bp(noise(k, int(rng.integers(1, 1 << 30))), 1200, 5000) * decay(k, 0.008) * (0.15 + rng.random() * 0.2)
        place(debris, hit * np.exp(-(at - 0.4) / 1.5), at)
    x = thump + crack + body + rumble + debris
    return finish(np.tanh(x * 1.2), 0.95)


def uav_ping():
    """The UAV uplink: a rising sweep and two sonar pings."""
    d = 1.3
    n = int(SR * d)
    x = np.zeros(n)
    sweep_d = 0.4
    k = int(SR * sweep_d)
    ft = 600 + 1800 * (np.arange(k) / k)
    place(x, np.sin(2 * np.pi * np.cumsum(ft) / SR) * env(k, 0.01, 0.1) * 0.35, 0.0)
    for at in (0.45, 0.85):
        k = int(SR * 0.45)
        ping = osc(1760, 0.45) * decay(k, 0.12) * 0.6 + osc(3520, 0.45) * decay(k, 0.05) * 0.15
        place(x, ping, at)
    return finish(x, 0.8)


def flashlight_click():
    """A tactical light's tail-cap switch."""
    d = 0.12
    n = int(SR * d)
    x = np.zeros(n)
    place(x, click(0.015, 2600, 830, 0.003) * 0.9, 0.0)
    place(x, click(0.02, 1400, 831, 0.006) * 0.6, 0.035)
    return finish(x, 0.6)


def heartbeat():
    """Low health: one lub-dub, felt more than heard."""
    d = 0.7
    n = int(SR * d)
    x = np.zeros(n)
    for at, f0, amp in ((0.0, 62, 1.0), (0.2, 54, 0.75)):
        k = int(SR * 0.22)
        tt = np.arange(k) / SR
        beat = np.sin(2 * np.pi * np.cumsum(f0 + 40 * np.exp(-tt * 30)) / SR) * env(k, 0.006, 0.16) * amp
        beat += lp(noise(k, 840 + int(at * 10)), 180) * decay(k, 0.03) * 0.5 * amp
        place(x, beat, at)
    return finish(np.tanh(x * 1.6), 0.9)


def ping():
    """A teammate's ping: two bright, short marimba-like notes."""
    d = 0.5
    n = int(SR * d)
    x = np.zeros(n)
    for at, f in ((0.0, 1318.5), (0.09, 1975.5)):
        k = int(SR * 0.35)
        note = osc(f, 0.35) * decay(k, 0.07) * 0.6 + osc(f * 2, 0.35) * decay(k, 0.025) * 0.2 + osc(f * 3.01, 0.35) * decay(k, 0.012) * 0.1
        place(x, note * env(k, 0.002, 0.05), at)
    return finish(x, 0.7)


SOUNDS = {
    'radio': radio,
    'machine_run': machine_run, 'multiblock_run': multiblock_run, 'multiblock_form': multiblock_form,
    'wrench': wrench, 'turret_target': turret_target, 'turret_reload': turret_reload, 'sale': sale, 'rank_up': rank_up,
    'order_complete': order_complete, 'prestige': prestige, 'horde_siren': horde_siren, 'boss_roar': boss_roar,
    'shock_zap': shock_zap, 'void_blink': void_blink, 'soul_wail': soul_wail, 'drafting': drafting,
    'enemy_lock': enemy_lock,  # enemy_aim: a real safety-to-fire click (tools/gun_sounds.py)
    'enemy_callout': enemy_callout,
    'engine_diesel': engine_diesel, 'engine_tank': engine_tank, 'tank_cannon': tank_cannon, 'autocannon': autocannon,
    'vehicle_mg': vehicle_mg, 'heli_rotor': heli_rotor,
    'jet_flyby': jet_flyby, 'artillery_incoming': artillery_incoming, 'airstrike_blast': airstrike_blast,
    'uav_ping': uav_ping, 'flashlight_click': flashlight_click, 'heartbeat': heartbeat, 'ping': ping,
}


def write_ogg(name, x):
    os.makedirs(OUT, exist_ok=True)
    pcm = (np.clip(x, -1, 1) * 32767).astype(np.int16)
    with tempfile.TemporaryDirectory() as tmp:
        wav_path = os.path.join(tmp, name + '.wav')
        with wave.open(wav_path, 'wb') as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(SR)
            w.writeframes(pcm.tobytes())
        out = os.path.join(OUT, name + '.ogg')
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', wav_path, '-ac', '1', '-c:a', 'libvorbis', '-q:a', '4',
                        '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact', out], check=True)


def main():
    for name, fn in SOUNDS.items():
        write_ogg(name, fn())
        print('sound', name)


if __name__ == '__main__':
    main()
