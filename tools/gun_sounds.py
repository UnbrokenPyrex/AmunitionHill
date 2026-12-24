"""Gunshot sounds for the factory's own guns, cut from The Free Firearm Sound Library (CC0, real guns recorded close up
and at a distance; https://github.com/buddingmonkey/FreeFirearmsSFXLibrary, credits in SOUND_CREDITS.md).

Each gun gets a first-person shot (stereo, the near recording) and a third-person shot (mono, so the game can place it
in the world; the mid-distance recording), trimmed to one shot, pitched and weighted to suit it. Reload, draw and
inspect sounds stay the base gun's: they are timed to its animations, frame by frame.

  python3 tools/gun_sounds.py <folder with the library's Prepared SFX .wav files>
  python3 tools/gun_sounds.py --safety <Master Tracks/AK-47/C_5.wav>   (the armed undead's aim warning)
"""
import os
import subprocess
import sys

import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'tacztycoon', 'tacz_sounds', 'guns')
RATE = 44100

# gun: (near recording, mid recording, pitch, length in seconds, low end boost in dB)
GUNS = {
    'judge': ('A_42P', 'A_34P', 0.92, 1.2, 3),        # 1911 .45
    'sunforge': ('V_27P', 'V_22P', 0.90, 1.2, 4),     # S&W 642 .38 revolver
    'soulreaver': ('X_39P', 'X_31P', 0.88, 1.3, 3),   # Walther PPQ 9mm
    'ember': ('F_47P', 'F_41P', 1.00, 1.0, 0),        # Bersa .380
    'marshal': ('A_42P', 'A_34P', 1.00, 1.1, 0),
    'bulldog': ('G_31P', 'G_20P', 0.95, 0.9, 1),      # Carl Gustav M45 9mm
    'hornet': ('P_30P', 'P_16P', 1.05, 0.8, 0),       # PPSh 7.62x25
    'nightfall': ('G_31P', 'G_20P', 1.02, 0.8, 0),
    'stormcaller': ('P_30P', 'P_16P', 1.00, 0.9, 1),
    'wasp': ('R_35P', 'R_30P', 1.00, 0.7, 4),         # Ruger Mark III .22
    'sentinel': ('D_32P', 'D_24P', 1.00, 1.1, 1),     # AR-15 5.56
    'tempest': ('D_32P', 'D_24P', 1.04, 1.0, 1),
    'vanguard': ('D_32P', 'D_24P', 0.97, 1.2, 2),
    'viper': ('D_32P', 'D_24P', 1.06, 1.0, 1),
    'starfall': ('U_14P', 'U_19P', 0.98, 1.3, 2),     # SKS 7.62x39
    'homesteader': ('U_14P', 'U_19P', 1.00, 1.3, 1),
    'avalanche': ('C_28P', 'C_31P', 0.96, 1.3, 2),    # AK-47 7.62x39
    'warden': ('C_28P', 'C_31P', 1.00, 1.2, 1),
    'ironwall': ('C_28P', 'C_31P', 0.92, 1.2, 3),
    'bastion': ('C_28P', 'C_31P', 0.88, 1.3, 4),
    'reaper': ('T_27P', 'T_17P', 0.95, 1.5, 2),       # Savage 10 .300 Blackout
    'breacher': ('O_21P', 'O_17P', 1.00, 1.5, 2),     # Benelli Nova 12 gauge
    'dragonbreath': ('H_21P', 'H_16P', 0.95, 1.6, 3),  # Charles Daly 12 gauge
    'hellhound': ('K_22P', 'K_17P', 0.95, 1.6, 2),    # Winchester Model 12
    'rustbucket': ('N_30P', 'N_26P', 1.00, 1.5, 1),   # Mossberg 190
    'glacier': ('W_29P', 'W_24P', 1.00, 2.0, 2),      # Tikka T3 .30-06
    'longbow': ('E_25P', 'E_18P', 1.00, 2.0, 2),      # Arisaka
    'goliath': ('B_24P', 'B_16P', 0.80, 2.5, 6),      # Springfield 1917 .30-06, pitched down to a .50
    'harbinger': ('M_21P', 'M_26P', 0.80, 2.5, 6),    # Mosin Nagant 7.62x54R, pitched down
    'thunderclap': ('M_21P', 'M_26P', 0.76, 2.6, 7),
    'voidpiercer': ('B_24P', 'B_16P', 0.78, 2.5, 6),
}


def load(path):
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', path, '-ar', str(RATE), '-ac', '2', '-f', 'f32le', '-'],
                         capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32).reshape(-1, 2).copy()


def first_shot(a):
    """The sample where the first shot starts (a hair before its attack)."""
    env = np.abs(a).max(1)
    pk = env.max()
    i = int(np.nonzero(env > 0.3 * pk)[0][0])
    # step back to where it rises out of the floor
    floor = 0.02 * pk
    while i > 0 and env[max(0, i - 64):i].max() > floor:
        i -= 64
    return max(0, i - int(0.004 * RATE))


def next_shot(a, start):
    env = np.abs(a).max(1)
    pk = env[start:start + int(0.05 * RATE)].max()
    after = np.nonzero(env[start + int(0.25 * RATE):] > 0.5 * pk)[0]
    return start + int(0.25 * RATE) + int(after[0]) if len(after) else len(a)


def cut(a, length):
    s = first_shot(a)
    e = min(s + int(length * RATE), next_shot(a, s) - int(0.01 * RATE))
    x = a[s:e].copy()
    n = len(x)
    fade = int(n * 0.45)
    x[n - fade:] *= np.linspace(1.0, 0.0, fade)[:, None] ** 2
    x[:32] *= np.linspace(0.0, 1.0, 32)[:, None]
    return x


def write(x, path, pitch, bass, mono):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    x = x / max(1e-6, np.abs(x).max()) * 0.7
    filt = ['highpass=f=45', f'asetrate={int(RATE * pitch)}', f'aresample={RATE}']
    if bass:
        filt.append(f'bass=g={bass}:f=110:w=0.8')
    filt.append('alimiter=limit=0.8:level=disabled')
    cmd = ['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(RATE), '-ac', '2', '-i', '-', '-af', ','.join(filt),
           '-ac', '1' if mono else '2', '-c:a', 'libvorbis', '-q:a', '4', path]
    subprocess.run(cmd, input=x.astype(np.float32).tobytes(), check=True)


def safety_click(path):
    """The armed undead's aim warning: an AK-47's selector going from safe to fire (C_5 in the library's master tracks),
    trimmed, mono so the game can place it."""
    a = load(path)
    env = np.abs(a).max(1)
    pk = env.max()
    s = max(0, int(np.nonzero(env > 0.08 * pk)[0][0]) - int(0.01 * RATE))
    e = min(len(a), s + int(0.95 * RATE))
    x = a[s:e].copy()
    fade = int(0.12 * RATE)
    x[-fade:] *= np.linspace(1.0, 0.0, fade)[:, None]
    out = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'tacztycoon', 'sounds', 'enemy_aim.ogg')
    x = x / max(1e-6, np.abs(x).max()) * 0.8
    cmd = ['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(RATE), '-ac', '2', '-i', '-', '-af', 'highpass=f=120',
           '-ac', '1', '-c:a', 'libvorbis', '-q:a', '5', out]
    subprocess.run(cmd, input=x.astype(np.float32).tobytes(), check=True)
    print('enemy_aim', f'{len(x) / RATE:.2f}s')


def main(src):
    for gid, (near, mid, pitch, length, bass) in GUNS.items():
        a = cut(load(os.path.join(src, near + '.wav')), length)
        b = cut(load(os.path.join(src, mid + '.wav')), length)
        write(a, os.path.join(OUT, f'{gid}_shoot.ogg'), pitch, bass, False)
        write(b, os.path.join(OUT, f'{gid}_shoot_3p.ogg'), pitch, bass, True)
        print(gid, near, mid, f'{len(a) / RATE:.2f}s')


if __name__ == '__main__':
    if len(sys.argv) > 2 and sys.argv[1] == '--safety':
        safety_click(sys.argv[2])
    else:
        main(sys.argv[1])
