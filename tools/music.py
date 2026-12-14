"""Composes the horde-night music: a dark, driving military loop (D minor, 92 BPM, 32 bars, about 83 seconds) as stereo Ogg.

Run: python3 tools/music.py   (numpy, scipy, ffmpeg with libvorbis). Deterministic (fixed seeds).
Writes src/main/resources/assets/tacztycoon/sounds/music/horde_night.ogg. The loop is seamless: the reverb tail of the last
bar is folded back onto the first, and the last bar's snare roll leads into the first bar's downbeat.

Anyone can replace the track with a resource pack holding assets/tacztycoon/sounds/music/horde_night.ogg.

Form (bars):  1-4 intro (drone, wind, distant drums)   5-12 drums, bass and string ostinato   13-20 brass stabs, snare,
              shaker, ostinato up an octave from 17, a roll into   21-24 breakdown (heartbeat, siren synth)   25-32 everything
              plus the lead melody, a roll back into bar 1.
"""
import os
import subprocess
import tempfile
import wave

import numpy as np
from scipy import signal

SR = 44100
BPM = 92.0
STEP = 60.0 / BPM / 4          # one sixteenth
BAR = STEP * 16
BARS = 32
MASTER = 0.42
N = int(round(BARS * BAR * SR))
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'src/main/resources/assets/tacztycoon/sounds/music')

# Dm | Bb | Gm | A  (voice-led so the ostinato keeps a pedal D)
CHORDS = [
    dict(bass=38, ost=[50, 53, 57, 62], pad=[50, 57, 65], brass=[50, 57, 62, 65]),
    dict(bass=34, ost=[50, 53, 58, 62], pad=[46, 53, 62], brass=[46, 53, 58, 62]),
    dict(bass=31, ost=[50, 55, 58, 62], pad=[43, 50, 58], brass=[43, 50, 55, 62]),
    dict(bass=33, ost=[49, 52, 57, 61], pad=[45, 52, 61], brass=[45, 52, 57, 61]),
]
OST_PATTERN = [0, 1, 2, 1, 0, 1, 2, 3, 0, 1, 2, 1, 0, 2, 3, 2]
# lead melody for bars 25-32: (bar offset, start step, length in steps, midi)
LEAD = [
    (0, 0, 4, 69), (0, 4, 8, 74), (0, 12, 2, 72), (0, 14, 2, 69),
    (1, 0, 8, 70), (1, 8, 4, 69), (1, 12, 4, 65),
    (2, 0, 12, 67), (2, 12, 4, 70),
    (3, 0, 12, 69), (3, 12, 4, 73),
    (4, 0, 4, 74), (4, 4, 6, 77), (4, 10, 2, 76), (4, 12, 4, 74),
    (5, 0, 8, 77), (5, 8, 4, 74), (5, 12, 4, 70),
    (6, 0, 8, 79), (6, 8, 4, 77), (6, 12, 4, 74),
    (7, 0, 8, 76), (7, 8, 8, 73),
]


def hz(m):
    return 440.0 * 2 ** ((m - 69) / 12.0)


def at(bar, step=0.0):
    return int(round((bar * 16 + step) * STEP * SR))


def lp(x, f, order=2):
    b, a = signal.butter(order, min(f, SR * 0.45) / (SR / 2), btype='low')
    return signal.lfilter(b, a, x)


def hp(x, f, order=2):
    b, a = signal.butter(order, f / (SR / 2), btype='high')
    return signal.lfilter(b, a, x)


def bp(x, lo, hi, order=2):
    b, a = signal.butter(order, [lo / (SR / 2), min(hi, SR * 0.45) / (SR / 2)], btype='band')
    return signal.lfilter(b, a, x)


def saw(freq, n, phase=0.0):
    f = np.broadcast_to(np.asarray(freq, dtype=float), (n,))
    ph = (np.cumsum(f) / SR + phase) % 1.0
    return 2.0 * ph - 1.0


def sine(freq, n, phase=0.0):
    f = np.broadcast_to(np.asarray(freq, dtype=float), (n,))
    return np.sin(2 * np.pi * (np.cumsum(f) / SR + phase))


def adsr(n, a, d, s, r):
    e = np.full(n, s, dtype=float)
    na, nd, nr = max(1, int(a * SR)), max(1, int(d * SR)), max(1, int(r * SR))
    na = min(na, n)
    e[:na] = np.linspace(0, 1, na)
    if na < n:
        k = min(nd, n - na)
        e[na:na + k] = np.linspace(1, s, k)
    if nr < n:
        e[-nr:] *= np.linspace(1, 0, nr) ** 1.5
    return e


class Mix:
    def __init__(self):
        self.dry = np.zeros((2, N + SR * 4))
        self.wet = np.zeros((2, N + SR * 4))

    def put(self, x, start, pan=0.0, gain=1.0, verb=0.25):
        if start >= self.dry.shape[1]:
            return
        x = x[: self.dry.shape[1] - start] * gain
        l, r = np.cos((pan + 1) * np.pi / 4), np.sin((pan + 1) * np.pi / 4)
        end = start + len(x)
        self.dry[0, start:end] += x * l
        self.dry[1, start:end] += x * r
        if verb:
            self.wet[0, start:end] += x * l * verb
            self.wet[1, start:end] += x * r * verb


rng = np.random.default_rng(92)


def taiko(gain=1.0, pitch=1.0):
    n = int(0.9 * SR)
    tt = np.arange(n) / SR
    f = (48 + 70 * np.exp(-tt / 0.03)) * pitch
    body = sine(f, n) * np.exp(-tt / 0.32)
    skin = lp(rng.standard_normal(n), 900) * np.exp(-tt / 0.03) * 0.6
    x = np.tanh((body + skin) * 1.6)
    return x * gain * 0.4


def tom(pitch=1.0):
    n = int(0.45 * SR)
    tt = np.arange(n) / SR
    f = (95 + 80 * np.exp(-tt / 0.02)) * pitch
    x = sine(f, n) * np.exp(-tt / 0.16) + bp(rng.standard_normal(n), 200, 1800) * np.exp(-tt / 0.025) * 0.4
    return np.tanh(x * 1.3)


def snare(gain=1.0):
    n = int(0.3 * SR)
    tt = np.arange(n) / SR
    x = bp(rng.standard_normal(n), 1200, 7000) * np.exp(-tt / 0.07) + sine(190 + 40 * np.exp(-tt / 0.01), n) * np.exp(-tt / 0.05) * 0.6
    return x * gain * 1.6


def shaker():
    n = int(0.06 * SR)
    tt = np.arange(n) / SR
    return hp(rng.standard_normal(n), 6500) * np.exp(-tt / 0.012) * (1 - np.exp(-tt / 0.002))


def crash():
    n = int(3.0 * SR)
    tt = np.arange(n) / SR
    return hp(rng.standard_normal(n), 3500) * np.exp(-tt / 0.9) * 0.5


def bass_note(m, steps, drive=1.8):
    n = int(steps * STEP * SR)
    f = hz(m)
    x = saw(f, n) * 0.7 + sine(f / 2, n) * 0.5
    x = lp(x, 380, 3)
    x = np.tanh(x * drive) * adsr(n, 0.004, 0.08, 0.75, 0.03)
    return x * 0.55


def ost_note(m, bright=2200.0):
    n = int(STEP * SR * 0.95)
    f = hz(m)
    x = saw(f * 0.997, n) + saw(f * 1.003, n, 0.3) + 0.5 * saw(f * 2.0, n, 0.6)
    x = lp(x, bright, 2) * adsr(n, 0.003, 0.05, 0.55, 0.04) * 0.35
    return x


def pad_chord(ms, bars=1.0, cutoff=900.0):
    n = int(bars * BAR * SR)
    tt = np.arange(n) / SR
    x = np.zeros(n)
    for i, m in enumerate(ms):
        f = hz(m)
        for det in (0.995, 1.0, 1.005):
            x += saw(f * det, n, (i * 0.37 + det) % 1)
    lfo = 0.5 + 0.5 * np.sin(2 * np.pi * tt / BAR)
    x = lp(x, cutoff * 0.8, 2) * (1 - lfo) + lp(x, cutoff * 1.3, 2) * lfo
    return x * adsr(n, 0.35, 0.2, 0.9, 0.4) * 0.09


def brass(ms, length=0.55):
    n = int(length * SR)
    tt = np.arange(n) / SR
    x = np.zeros(n)
    for m in ms:
        f = hz(m)
        x += saw(f * 0.998, n) + saw(f * 1.002, n, 0.5)
    # the "blat": the filter opens fast and closes
    cut = 500 + 2600 * np.exp(-tt / 0.12)
    # time-varying lowpass approximated by blending two filtered copies
    lo, hi = lp(x, 700, 2), lp(x, 3200, 2)
    w = (cut - 500) / 2600
    x = lo * (1 - w) + hi * w
    return np.tanh(x * 0.5) * adsr(n, 0.015, 0.15, 0.5, 0.2) * 1.1


def lead(m, steps, next_m=None):
    n = int(steps * STEP * SR)
    tt = np.arange(n) / SR
    vib = 1 + 0.006 * np.sin(2 * np.pi * 5.5 * tt) * np.clip((tt - 0.15) / 0.3, 0, 1)
    f = hz(m) * vib
    x = saw(f, n) * 0.6 + np.sign(sine(f, n)) * 0.25 + saw(f * 2.001, n) * 0.15
    x = bp(x, 350, 3800)
    return np.tanh(x * 1.2) * adsr(n, 0.03, 0.2, 0.8, 0.12) * 0.68


def siren_synth(bars=4):
    n = int(bars * BAR * SR)
    tt = np.arange(n) / SR
    f = 330 + 220 * (0.5 - 0.5 * np.cos(2 * np.pi * tt / (BAR * 2)))
    x = sine(f, n) * 0.6 + sine(f * 2.01, n) * 0.15
    return x * adsr(n, 1.5, 0.1, 1.0, 1.5) * 0.2


def wind(bars):
    n = int(bars * BAR * SR)
    tt = np.arange(n) / SR
    x = bp(rng.standard_normal(n), 250, 1400) * (0.5 + 0.5 * np.sin(2 * np.pi * tt / 5.3 + 1.0))
    return x * adsr(n, 2.0, 0.1, 1.0, 2.0) * 0.32


def drone(bars):
    n = int(bars * BAR * SR)
    tt = np.arange(n) / SR
    x = saw(hz(26) * (1 + 0.002 * np.sin(2 * np.pi * 0.2 * tt)), n) + saw(hz(38) * 1.003, n, 0.4) * 0.7
    return lp(x, 220, 3) * adsr(n, 2.5, 0.1, 1.0, 2.0) * 0.28


def build():
    mix = Mix()
    sec = lambda b: 'intro' if b < 4 else 'a' if b < 12 else 'b' if b < 20 else 'break' if b < 24 else 'c'
    mix.put(drone(4.2), at(0), gain=1.0, verb=0.1)
    mix.put(wind(4.5), at(0), pan=-0.3, verb=0.3)
    mix.put(drone(4.2), at(20), gain=0.9, verb=0.1)
    mix.put(siren_synth(4), at(20), pan=0.25, verb=0.6)
    for b in range(BARS):
        s = sec(b)
        ch = CHORDS[b % 4]
        # pad on every bar but the intro's first two
        if not (s == 'intro' and b < 2):
            mix.put(pad_chord(ch['pad'], 1.05, 600 if s in ('intro', 'break') else 1000), at(b), gain=1.0, verb=0.45)
        # drums
        if s == 'intro':
            for st in (0, 8):
                mix.put(lp(taiko(0.55), 500), at(b, st), verb=0.7)
        elif s == 'break':
            for st in (0, 3):
                mix.put(lp(taiko(0.7 if st == 0 else 0.45), 300), at(b, st), verb=0.3)
        else:
            main = [0, 3, 6, 8, 11, 14] if s == 'a' else [0, 3, 6, 8, 10, 11, 14]
            for st in main:
                mix.put(taiko(1.0 if st in (0, 8) else 0.7), at(b, st), verb=0.35)
            for st in (4, 12):
                mix.put(tom(1.0 if st == 4 else 0.85), at(b, st), pan=0.35 if st == 4 else -0.35, gain=0.55, verb=0.3)
            if s in ('b', 'c'):
                for st in (4, 12):
                    mix.put(snare(0.5), at(b, st), pan=0.05, verb=0.3)
                for st in range(16):
                    mix.put(shaker(), at(b, st), pan=0.5, gain=0.12 if st % 2 else 0.2, verb=0.1)
            if b % 4 == 3 and s == 'a':
                for st in (13, 14, 15):
                    mix.put(tom(1.25 - 0.1 * (st - 13)), at(b, st), pan=-0.2, gain=0.5, verb=0.3)
        # snare rolls into the breakdown and back into the loop
        if b in (19, 31):
            for k in range(16):
                st = 8 + k * 0.5
                mix.put(snare(0.15 + 0.5 * k / 15), at(b, st), pan=0.1, verb=0.35)
        if b in (12, 24):
            mix.put(crash(), at(b), pan=-0.4, verb=0.4)
            mix.put(crash(), at(b), pan=0.4, gain=0.8, verb=0.4)
        # bass
        if s in ('a', 'b', 'c'):
            for st in range(0, 16, 2):
                m = ch['bass'] + (12 if s == 'c' and st % 4 == 2 else 0)
                mix.put(bass_note(m, 1.8), at(b, st), gain=0.55, verb=0.0)
        elif s == 'break':
            mix.put(bass_note(ch['bass'], 15.5, 1.2), at(b), gain=0.4, verb=0.0)
        # ostinato
        if s != 'intro' or b >= 2:
            up = 12 if (s == 'b' and b >= 16) or (s == 'c' and b >= 28) else 0
            bright = 700 if s in ('intro', 'break') else 2400
            g = 0.5 if s == 'intro' else 0.6 if s == 'break' else 1.0
            for st in range(16):
                m = ch['ost'][OST_PATTERN[st]] + up
                acc = 1.0 if st % 4 == 0 else 0.75
                mix.put(ost_note(m, bright), at(b, st), pan=-0.35 if st % 2 else 0.35, gain=g * acc, verb=0.3)
        # brass stabs
        if s in ('b', 'c'):
            mix.put(brass(ch['brass']), at(b, 0), gain=0.9, verb=0.45)
            if b % 2 == 1:
                mix.put(brass(ch['brass'], 0.35), at(b, 6), gain=0.6, verb=0.45)
            mix.put(brass([m - 12 for m in ch['brass'][:2]], 0.8), at(b, 8 if b % 4 == 3 else 0), gain=0.5, verb=0.3)
    # lead melody over the last section
    for (bo, st, ln, m) in LEAD:
        mix.put(lead(m, ln), at(24 + bo, st), pan=0.0, gain=1.0, verb=0.55)
    # reverb: decaying, decorrelated noise in each channel
    ir_n = int(2.4 * SR)
    tt = np.arange(ir_n) / SR
    out = mix.dry.copy()
    for c in range(2):
        ir = np.random.default_rng(500 + c).standard_normal(ir_n) * np.exp(-tt / 0.55)
        ir = lp(ir, 5000) * 0.08
        out[c] += signal.fftconvolve(mix.wet[c], ir)[: out.shape[1]]
    # fold the tail onto the start for a seamless loop
    tail = out[:, N:]
    out = out[:, :N]
    out[:, : tail.shape[1]] += tail
    # master: normalise on near-peaks, a gentle soft clip for the drum peaks, then set the level (about -16 LUFS)
    out = hp(out, 28)
    out /= np.percentile(np.abs(out), 99.95)
    out = np.tanh(out * 1.2) / np.tanh(1.2)
    out *= MASTER
    return out


def write(x):
    os.makedirs(OUT, exist_ok=True)
    pcm = (np.clip(x.T, -1, 1) * 32767).astype(np.int16)
    with tempfile.TemporaryDirectory() as tmp:
        wav_path = os.path.join(tmp, 'horde_night.wav')
        with wave.open(wav_path, 'wb') as w:
            w.setnchannels(2)
            w.setsampwidth(2)
            w.setframerate(SR)
            w.writeframes(pcm.tobytes())
        out = os.path.join(OUT, 'horde_night.ogg')
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', wav_path, '-c:a', 'libvorbis', '-q:a', '4',
                        '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact', out], check=True)
        return out


if __name__ == '__main__':
    path = write(build())
    print('music', path, os.path.getsize(path) // 1024, 'KiB')
