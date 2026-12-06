"""Synthesizes the runaway sleigh's sounds and encodes them to .ogg with ffmpeg:
    python art/sleigh/synth_sounds.py
  flyby       6 s: a stream of sleigh bells and rushing wind, with the magic sputtering out
  sputter1-2  the sleigh's flying magic fizzling: crackle and a sad falling sparkle
  crash_far   the crash heard from far away: a deep boom, a rumble and a faint clatter of bells
  smolder     crackling embers and fizzing magic at the crash site
"""
import os, shutil, subprocess, sys, wave
import numpy as np

sys.path.insert(0, os.path.join(os.path.dirname(__file__), '..', 'reindeer'))
SR = 44100
OUT = os.path.join(os.path.dirname(__file__), '..', '..', 'src', 'main', 'resources', 'assets', 'mythica', 'sounds', 'sleigh')
FFMPEG = shutil.which('ffmpeg')


def t(sec):
    return np.arange(int(SR * sec)) / SR


def place(buf, clip, at):
    i = int(at * SR)
    n = min(len(clip), len(buf) - i)
    if n > 0:
        buf[i:i + n] += clip[:n]


def bandnoise(n, rng, lo, hi):
    f = np.fft.rfft(rng.normal(0, 1, n))
    freqs = np.fft.rfftfreq(n, 1 / SR)
    f[(freqs < lo) | (freqs > hi)] = 0
    return np.fft.irfft(f, n)


def glass(f, dur=1.0, bright=1.0):
    x = t(dur)
    s = np.sin(2 * np.pi * f * x) + 0.3 * bright * np.sin(2 * np.pi * f * 2.76 * x) * np.exp(-6 * x)
    return s * np.clip(x / 0.004, 0, 1) * np.exp(-4.5 * x)


def bell(f, dur=0.35):
    x = t(dur)
    s = (np.sin(2 * np.pi * f * x) + 0.6 * np.sin(2 * np.pi * f * 2.41 * x) + 0.4 * np.sin(2 * np.pi * f * 3.93 * x))
    return s * np.clip(x / 0.002, 0, 1) * np.exp(-14 * x)


def crackle(n, rng, rate=60, amp=1.0):
    buf = np.zeros(n)
    for _ in range(int(rate * n / SR)):
        i = rng.integers(0, n - 400)
        L = rng.integers(40, 300)
        buf[i:i + L] += rng.normal(0, 1, L) * np.exp(-np.arange(L) / (L / 4)) * rng.uniform(0.2, 1) * amp
    return buf


def flyby():
    rng = np.random.default_rng(1)
    D = 6.0
    x = t(D)
    env = np.exp(-((x - 2.6) / 1.4) ** 2)                      # loudest as it passes overhead
    wind = bandnoise(len(x), rng, 200, 1800) * env * 0.9
    buf = wind.copy()
    k = 0.0
    while k < D - 0.4:                                      # a stream of bells, doppler-ish pitch drop
        shift = 1.15 if k < 2.6 else 0.88
        place(buf, bell(rng.uniform(2300, 4000) * shift) * rng.uniform(0.2, 0.8) * (0.25 + env[int(k * SR)]), k)
        k += rng.uniform(0.03, 0.09)
    for j, f in enumerate([2637.0, 2217.5, 1975.5, 1661.2, 1318.5, 1108.7]):   # the magic giving out
        place(buf, glass(f, 1.0) * 0.35, 3.0 + 0.22 * j)
    buf += crackle(len(x), rng, 50, 0.25) * np.clip((x - 2.8) / 1.0, 0, 1)
    return buf


def sputter(seed):
    rng = np.random.default_rng(seed)
    x = t(1.4)
    buf = crackle(len(x), rng, 90, 0.6) * np.exp(-2.5 * x)
    f0 = rng.uniform(1800, 2400)
    sweep = np.sin(2 * np.pi * np.cumsum(f0 * np.exp(-1.6 * x)) / SR) * np.exp(-2.2 * x) * 0.5
    return buf + sweep


def crash_far():
    rng = np.random.default_rng(3)
    D = 5.0
    x = t(D)
    boom = bandnoise(len(x), rng, 25, 220) * np.clip(x / 0.02, 0, 1) * np.exp(-1.3 * x) * 2.2
    thud = np.sin(2 * np.pi * 48 * x) * np.exp(-3 * x) * 0.9
    rumble = bandnoise(len(x), rng, 40, 400) * np.exp(-0.7 * x) * 0.5
    buf = boom + thud + rumble
    for _ in range(14):                                      # faint bells and bits tumbling
        place(buf, bell(rng.uniform(1800, 3200)) * rng.uniform(0.03, 0.08), rng.uniform(0.3, 1.8))
    return buf


def smolder():
    rng = np.random.default_rng(9)
    x = t(3.0)
    buf = crackle(len(x), rng, 70, 0.5) + bandnoise(len(x), rng, 100, 700) * 0.12
    for _ in range(6):
        place(buf, glass(rng.uniform(1500, 3000), 0.5, 0.3) * 0.08, rng.uniform(0, 2.5))
    ramp = np.minimum(np.clip(x / 0.2, 0, 1), np.clip((3.0 - x) / 0.2, 0, 1))
    return buf * ramp


def write(name, sig):
    sig = sig / (np.max(np.abs(sig)) + 1e-9) * 0.85
    fade = min(len(sig), int(SR * 0.03))
    sig[-fade:] *= np.linspace(1, 0, fade)
    wav = os.path.join(OUT, name + '.wav')
    with wave.open(wav, 'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes((sig * 32767).astype('<i2').tobytes())
    subprocess.run([FFMPEG, '-y', '-loglevel', 'error', '-i', wav, '-c:a', 'libvorbis', '-q:a', '5',
                    os.path.join(OUT, name + '.ogg')], check=True)
    os.remove(wav)
    print('wrote', name)


os.makedirs(OUT, exist_ok=True)
write('flyby', flyby())
write('sputter1', sputter(4))
write('sputter2', sputter(5))
write('crash_far', crash_far())
write('smolder', smolder())
