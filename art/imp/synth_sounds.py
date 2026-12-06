"""Synthesizes the Shadow Imp's sound effects and encodes them to .ogg with ffmpeg:
    python art/imp/synth_sounds.py
  poof_out1-2  sucked into the shadows: a reversed breathy whoosh that snaps shut
  poof_in1-2   bursting back out: a dark thump and a hiss of smoke
  sting        jump-scare stinger when it appears behind you: low hit + dissonant screech
  hiss1-2      hissing at the light
  crackle      the broken Christmas lights fizzing (ambient)
"""
import os, shutil, subprocess, wave
import numpy as np

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), '..', '..', 'src', 'main', 'resources', 'assets', 'mythica', 'sounds', 'imp')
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






def poof_out(seed):
    rng = np.random.default_rng(seed)
    x = t(0.45)
    env = np.clip(x / 0.42, 0, 1) ** 2.2                       # swells in (reversed decay)
    s = bandnoise(len(x), rng, 200, 2600) * env
    s += 0.6 * np.sin(2 * np.pi * (300 - 220 * x / 0.45) * x) * env   # falling dark tone
    s[-int(SR * 0.02):] *= np.linspace(1, 0, int(SR * 0.02))
    return s


def poof_in(seed):
    rng = np.random.default_rng(seed)
    x = t(0.6)
    thump = np.sin(2 * np.pi * 70 * x) * np.exp(-18 * x) * 1.2
    hiss = bandnoise(len(x), rng, 1500, 9000) * np.clip(x / 0.01, 0, 1) * np.exp(-7 * x) * 0.6
    swirl = bandnoise(len(x), rng, 300, 1200) * np.exp(-9 * x) * 0.5
    return thump + hiss + swirl


def sting():
    rng = np.random.default_rng(5)
    x = t(1.6)
    hit = (np.sin(2 * np.pi * 55 * x) + 0.5 * np.sin(2 * np.pi * 82 * x)) * np.exp(-3 * x)
    hit += bandnoise(len(x), rng, 40, 400) * np.exp(-6 * x) * 0.8
    scr = np.zeros_like(x)
    for f in (1480, 1568, 2093, 2217):                         # clashing semitones
        vib = 1 + 0.01 * np.sin(2 * np.pi * 6 * x)
        scr += np.sin(2 * np.pi * f * vib * x)
    scr *= np.clip(x / 0.05, 0, 1) * np.exp(-2.2 * x) * 0.22
    return hit + scr


def hiss(seed):
    rng = np.random.default_rng(seed)
    x = t(0.8)
    env = np.clip(x / 0.05, 0, 1) * np.exp(-2.5 * x)
    return bandnoise(len(x), rng, 2500, 10000) * env * (1 + 0.3 * np.sin(2 * np.pi * 23 * x))


def crackle():
    rng = np.random.default_rng(9)
    buf = np.zeros(int(SR * 0.9))
    for _ in range(26):
        n = int(SR * rng.uniform(0.002, 0.012))
        place(buf, bandnoise(n, rng, 2000, 9000) * rng.uniform(0.3, 1.0), rng.uniform(0, 0.85))
    place(buf, np.sin(2 * np.pi * 120 * t(0.9)) * 0.08, 0)     # electrical hum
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
for i in range(2): write(f'poof_out{i + 1}', poof_out(50 + i))
for i in range(2): write(f'poof_in{i + 1}', poof_in(60 + i))
write('sting', sting())
for i in range(2): write(f'hiss{i + 1}', hiss(70 + i))
write('crackle', crackle())
