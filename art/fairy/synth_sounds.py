"""Synthesizes the Snow Fairy's sound effects and encodes them to .ogg with ffmpeg:
    python art/fairy/synth_sounds.py
  chime1-4    a single soft, glassy chime (ambient twinkle, sparkle trail)
  flutter1-3  a quick whirr of tiny wings
  found       a rising magical arpeggio with shimmer (she shows you a hidden present)
  poof        a soft snowy puff (appear / vanish)
"""
import os, shutil, subprocess, wave
import numpy as np

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), '..', '..', 'src', 'main', 'resources', 'assets', 'mythica', 'sounds', 'fairy')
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


def chime(seed):
    rng = np.random.default_rng(seed)
    buf = np.zeros(int(SR * 1.3))
    f = NOTES[rng.integers(2, len(NOTES))]
    place(buf, glass(f), 0)
    place(buf, glass(f * 1.5, 0.9, 0.5) * 0.35, rng.uniform(0.05, 0.12))   # a soft fifth answers
    return buf


def flutter(seed):
    rng = np.random.default_rng(seed)
    x = t(0.35)
    rate = rng.uniform(34, 46)                       # wing beats per second
    am = 0.5 + 0.5 * np.sin(2 * np.pi * rate * x) ** 2
    env = np.sin(np.pi * np.clip(x / 0.35, 0, 1))
    return bandnoise(len(x), rng, 900, 5000) * am * env


def found():
    rng = np.random.default_rng(7)
    buf = np.zeros(int(SR * 2.0))
    for k, f in enumerate([NOTES[0], NOTES[2], NOTES[3], NOTES[5], NOTES[7]]):
        place(buf, glass(f, 1.3) * (0.7 + 0.06 * k), 0.09 * k)
    for _ in range(30):                              # shimmering dust
        place(buf, glass(rng.uniform(3500, 7000), 0.3, 0.2) * rng.uniform(0.05, 0.18), rng.uniform(0.3, 1.5))
    return buf


def poof():
    rng = np.random.default_rng(3)
    x = t(0.5)
    env = np.clip(x / 0.02, 0, 1) * np.exp(-9 * x)
    return bandnoise(len(x), rng, 400, 3500) * env + glass(NOTES[5], 0.5, 0.3) * 0.25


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
for i in range(4): write(f'chime{i + 1}', chime(80 + i))
for i in range(3): write(f'flutter{i + 1}', flutter(90 + i))
write('found', found())
write('poof', poof())
