"""Synthesizes Juniper the reindeer's sound effects and encodes them to .ogg with ffmpeg:
    python art/reindeer/synth_sounds.py
  jingle1-4   her harness bells shaking as she trots: a bright cluster of little sleigh bells
  leap        a whoosh with a rising sparkle (Space-bar magic leap)
  land        a soft snowy thump with a bell jangle
  heal        a warm magical swell (she is healed and gets back on her feet)
"""
import os, shutil, subprocess, wave
import numpy as np

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), '..', '..', 'src', 'main', 'resources', 'assets', 'mythica', 'sounds', 'reindeer')
FFMPEG = shutil.which('ffmpeg')
# E major pentatonic, high: sounds sweet and never clashes
NOTES = [1318.5, 1480.0, 1661.2, 1975.5, 2217.5, 2637.0, 2960.0, 3322.4]


def t(sec):
    return np.arange(int(SR * sec)) / SR


def place(buf, clip, at):
    i = int(at * SR)
    n = min(len(clip), len(buf) - i)
    if n > 0:
        buf[i:i + n] += clip[:n]


def bandnoise(n, rng, lo, hi):
    x = rng.normal(0, 1, n)
    f = np.fft.rfft(x)
    freqs = np.fft.rfftfreq(n, 1 / SR)
    f[(freqs < lo) | (freqs > hi)] = 0
    return np.fft.irfft(f, n)


def glass(f, dur=1.2, bright=1.0):
    x = t(dur)
    s = (np.sin(2 * np.pi * f * x) + 0.35 * bright * np.sin(2 * np.pi * f * 2.76 * x) * np.exp(-6 * x)
         + 0.15 * bright * np.sin(2 * np.pi * f * 5.4 * x) * np.exp(-12 * x))
    attack = np.clip(x / 0.004, 0, 1)
    return s * attack * np.exp(-4.5 * x)




def sleigh_bell(f, dur=0.35):
    """A small sleigh bell: bright inharmonic ping plus the rattle of the ball inside."""
    x = t(dur)
    s = (np.sin(2 * np.pi * f * x) + 0.6 * np.sin(2 * np.pi * f * 2.41 * x) + 0.4 * np.sin(2 * np.pi * f * 3.93 * x)
         + 0.25 * np.sin(2 * np.pi * f * 5.8 * x))
    return s * np.clip(x / 0.002, 0, 1) * np.exp(-14 * x)


def jingle(seed):
    rng = np.random.default_rng(seed)
    buf = np.zeros(int(SR * 0.7))
    for _ in range(rng.integers(7, 12)):
        f = rng.uniform(2300, 4200)
        place(buf, sleigh_bell(f) * rng.uniform(0.3, 1.0), rng.uniform(0, 0.25))
    rattle = bandnoise(len(buf), rng, 4000, 11000) * np.exp(-10 * t(0.7)) * 0.15
    return buf + rattle


def leap():
    rng = np.random.default_rng(11)
    x = t(1.3)
    sweep = bandnoise(len(x), rng, 300, 2500) * np.sin(np.pi * np.clip(x / 0.6, 0, 1)) * 0.8
    buf = sweep.copy()
    for k, f in enumerate([1318.5, 1661.2, 1975.5, 2637.0, 3322.4]):
        place(buf, glass(f, 0.9) * 0.45, 0.1 + 0.07 * k)
    place(buf, jingle(5) * 0.6, 0)
    return buf


def land():
    rng = np.random.default_rng(13)
    x = t(0.6)
    thump = bandnoise(len(x), rng, 60, 900) * np.clip(x / 0.005, 0, 1) * np.exp(-14 * x)
    buf = thump * 1.2
    place(buf, jingle(21) * 0.45, 0.02)
    return buf


def heal():
    rng = np.random.default_rng(17)
    buf = np.zeros(int(SR * 2.4))
    x = t(2.4)
    for f in (261.6, 329.6, 392.0, 523.3):                    # warm C major pad swelling in
        buf += 0.18 * np.sin(2 * np.pi * f * x) * np.sin(np.pi * np.clip(x / 2.4, 0, 1)) ** 1.5
    for k, f in enumerate([1046.5, 1318.5, 1568.0, 2093.0, 2637.0]):
        place(buf, glass(f, 1.2) * 0.5, 0.35 + 0.12 * k)
    for _ in range(25):
        place(buf, glass(rng.uniform(3000, 6000), 0.3, 0.2) * rng.uniform(0.05, 0.15), rng.uniform(0.6, 2.0))
    return buf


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
for i in range(4): write(f'jingle{i + 1}', jingle(30 + i))
write('leap', leap())
write('land', land())
write('heal', heal())
