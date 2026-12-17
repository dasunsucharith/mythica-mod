"""Turns Suno downloads into the mod's music:  python tools/add_music.py
Put the files in art/music/suno named after the track: frost.mp3, or with Suno's title "frost - Cozy Winter Wonder.mp3".
Each one is loudness-matched to Minecraft's own music, faded in and out, and saved as
src/main/resources/assets/mythica/sounds/music/<name>.ogg (stereo, Vorbis)."""
import os, shutil, subprocess, sys

ROOT = os.path.join(os.path.dirname(__file__), '..')
SRC = os.path.join(ROOT, 'art', 'music', 'suno')
OUT = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'mythica', 'sounds', 'music')
TRACKS = ['frost', 'hollow', 'peril', 'krampus', 'flight', 'celebration']
ffmpeg = shutil.which('ffmpeg') or sys.exit('ffmpeg not found')
os.makedirs(OUT, exist_ok=True)
for f in sorted(os.listdir(SRC)):
    name = os.path.splitext(f)[0].split(' - ')[0].strip().lower()
    if name not in TRACKS:
        print('skipped (not a track name):', f)
        continue
    src = os.path.join(SRC, f)
    dur = float(subprocess.run(['ffprobe', '-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', src],
                               capture_output=True, text=True).stdout)
    fade = f'afade=t=in:d=1.5,afade=t=out:st={max(dur - 4, 0):.2f}:d=4'
    subprocess.run([ffmpeg, '-loglevel', 'error', '-y', '-i', src, '-ac', '2', '-ar', '44100',
                    '-af', f'loudnorm=I=-15:TP=-1.5:LRA=11,{fade}', '-c:a', 'libvorbis', '-q:a', '4',
                    os.path.join(OUT, name + '.ogg')], check=True)
    print(f'{name}.ogg  ({dur:.0f}s)')
