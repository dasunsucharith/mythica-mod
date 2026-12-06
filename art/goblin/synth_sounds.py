"""Synthesizes the Frost Goblin's sound effects and encodes them to .ogg with ffmpeg:
    python art/goblin/synth_sounds.py
  bell1-3     the dented, rusty "naughty" bell on its belt: dull, detuned, short
  shatter1-2  breaking apart into ice on death
  whoosh1-2   the snatch lunge
  crackle1-3  frost crackling (ambient, footsteps on ice)
"""
import os, shutil, subprocess, wave
import numpy as np

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), '..', '..', 'src', 'main', 'resources', 'assets', 'mythica', 'sounds', 'goblin')
FFMPEG = shutil.which('ffmpeg')


def t(sec):
    return np.arange(int(SR * sec)) / SR


def place(buf, clip, at):
    i = int(at * SR)
    n = min(len(clip), len(buf) - i)
    if n > 0:
        buf[i:i + n] += clip[:n]


def bandnoise(n, rng, lo, hi):
    """White noise band-limited with an FFT mask."""
    x = rng.normal(0, 1, n)
    f = np.fft.rfft(x)
    freqs = np.fft.rfftfreq(n, 1 / SR)
    f[(freqs < lo) | (freqs > hi)] = 0
    return np.fft.irfft(f, n)


def bell(seed):
    """A dented bell: inharmonic, beating partials, choked by rust so it dies quickly."""
    rng = np.random.default_rng(seed)
    x = t(0.55)
    f0 = rng.uniform(520, 640)
    s = np.zeros_like(x)
    for ratio, amp, dec in ((1.0, 1.0, 9), (1.07, 0.7, 10), (2.41, 0.55, 16), (2.58, 0.4, 18), (3.9, 0.25, 26)):
        s += amp * np.sin(2 * np.pi * f0 * ratio * x + rng.uniform(0, 6.28)) * np.exp(-dec * x)
    s += bandnoise(len(x), rng, 1500, 6000) * np.exp(-120 * x) * 0.6      # clank
    return np.tanh(s * 1.6)                                                # a bit of grit


def shatter(seed):
    rng = np.random.default_rng(seed)
    buf = np.zeros(int(SR * 1.1))
    x = t(0.4)
    place(buf, bandnoise(len(x), rng, 2000, 12000) * np.exp(-14 * x) * 1.2, 0)      # the crack
    place(buf, np.sin(2 * np.pi * 90 * x) * np.exp(-25 * x) * 0.8, 0)                # body thump
    for _ in range(26):                                                               # tinkling shards
        y = t(0.18)
        f = rng.uniform(2500, 7500)
        ping = np.sin(2 * np.pi * f * y) * np.exp(-rng.uniform(25, 50) * y)
        place(buf, ping * rng.uniform(0.15, 0.5), rng.uniform(0.02, 0.8) ** 1.6)
    return buf


def whoosh(seed):
    rng = np.random.default_rng(seed)
    x = t(0.4)
    env = np.sin(np.pi * np.clip(x / 0.4, 0, 1)) ** 2
    lo = bandnoise(len(x), rng, 300, 1400)
    hi = bandnoise(len(x), rng, 1400, 5000)
    sweep = np.clip(x / 0.4, 0, 1)
    return (lo * (1 - sweep) + hi * sweep) * env


def crackle(seed):
    rng = np.random.default_rng(seed)
    buf = np.zeros(int(SR * 0.6))
    for _ in range(rng.integers(8, 16)):
        y = t(0.03)
        click = bandnoise(len(y), rng, 2500, 10000) * np.exp(-180 * y)
        place(buf, click * rng.uniform(0.3, 1.0), rng.uniform(0, 0.5))
    return buf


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
for i in range(3): write(f'bell{i + 1}', bell(40 + i))
for i in range(2): write(f'shatter{i + 1}', shatter(50 + i))
for i in range(2): write(f'whoosh{i + 1}', whoosh(60 + i))
for i in range(3): write(f'crackle{i + 1}', crackle(70 + i))
