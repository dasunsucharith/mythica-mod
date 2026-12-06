"""Synthesizes Pip's custom sound effects (no samples, so no licensing worries) and encodes
them to .ogg with ffmpeg:  python art/pip/synth_sounds.py
  jingle1-4   sleigh-bell shake for Pip's boot and hat bells
  tink1-3     tiny hammer on a tiny anvil (tinker)
  sparkle1-2  rising magic twinkle (cheer, Christmas Star moments)
  pop         soft cork pop (appear / poof)
"""
import math, os, random, struct, subprocess, wave, shutil
import numpy as np

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), '..', '..', 'src', 'main', 'resources', 'assets', 'mythica', 'sounds', 'pip')
FFMPEG = shutil.which('ffmpeg')


def t(sec):
    return np.arange(int(SR * sec)) / SR


def bell_hit(f0, dur, rng, bright=1.0):
    """Small metal bell: inharmonic partials with fast-decaying highs."""
    x = t(dur)
    out = np.zeros_like(x)
    for ratio, amp, dec in ((1.0, 1.0, 9), (2.32, 0.6, 14), (4.25, 0.35 * bright, 22), (6.63, 0.2 * bright, 30)):
        f = f0 * ratio * (1 + rng.uniform(-0.01, 0.01))
        out += amp * np.sin(2 * np.pi * f * x + rng.uniform(0, 6.28)) * np.exp(-dec * x)
    click = rng.normal(0, 1, len(x)) * np.exp(-400 * x) * 0.4
    return out + click


def place(buf, clip, at):
    i = int(at * SR)
    n = min(len(clip), len(buf) - i)
    buf[i:i + n] += clip[:n]


def jingle(seed):
    rng = np.random.default_rng(seed)
    buf = np.zeros(int(SR * 0.6))
    hits = rng.integers(5, 9)
    for k in range(hits):
        at = 0.012 * k + rng.uniform(0, 0.03) + (0.12 if k > hits // 2 else 0)
        place(buf, bell_hit(rng.uniform(2300, 3400), 0.4, rng) * rng.uniform(0.4, 1.0), at)
    return buf


def tink(seed):
    rng = np.random.default_rng(seed)
    x = t(0.45)
    f0 = rng.uniform(1500, 1900)
    s = np.zeros_like(x)
    for ratio, amp, dec in ((1, 1, 12), (2.76, 0.5, 18), (5.40, 0.3, 30), (8.93, 0.15, 45)):
        s += amp * np.sin(2 * np.pi * f0 * ratio * x) * np.exp(-dec * x)
    s += rng.normal(0, 1, len(x)) * np.exp(-250 * x) * 0.8           # the hammer's knock
    thud = np.sin(2 * np.pi * 180 * x) * np.exp(-60 * x) * 0.5          # wooden handle / bench
    return s + thud


def sparkle(seed):
    rng = np.random.default_rng(seed)
    buf = np.zeros(int(SR * 1.1))
    notes = [1046.5, 1318.5, 1568.0, 2093.0, 2637.0, 3136.0]
    for k, f in enumerate(notes):
        x = t(0.7)
        ping = (np.sin(2 * np.pi * f * x) + 0.3 * np.sin(2 * np.pi * f * 2.01 * x)) * np.exp(-7 * x)
        place(buf, ping * (0.5 + 0.1 * k), 0.07 * k + rng.uniform(0, 0.015))
    for _ in range(14):                                                 # glittery tail
        x = t(0.25)
        f = rng.uniform(3500, 6500)
        place(buf, np.sin(2 * np.pi * f * x) * np.exp(-18 * x) * rng.uniform(0.1, 0.3), rng.uniform(0.2, 0.8))
    return buf


def pop():
    x = t(0.25)
    f = 900 * np.exp(-14 * x) + 180
    ph = 2 * np.pi * np.cumsum(f) / SR
    return np.sin(ph) * np.exp(-22 * x) + np.random.default_rng(3).normal(0, 1, len(x)) * np.exp(-300 * x) * 0.3


def write(name, sig):
    sig = sig / (np.max(np.abs(sig)) + 1e-9) * 0.85
    fade = min(len(sig), int(SR * 0.02))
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
for i in range(4): write(f'jingle{i + 1}', jingle(10 + i))
for i in range(3): write(f'tink{i + 1}', tink(20 + i))
for i in range(2): write(f'sparkle{i + 1}', sparkle(30 + i))
write('pop', pop())
