"""Builds the dialogue-box portraits in textures/gui/portrait/ (64x64).

Most come from head close-ups rendered by art/lib/preview.py with PREVIEW_FOCUS=head into
D:/Blender/portraits; Krampus is drawn here as a shadow with burning eyes and horns, so the
player never gets a clear look at him before the boss fight.
"""
import os
from PIL import Image, ImageDraw, ImageFilter

SRC = 'D:/Blender/portraits'
OUT = os.path.join(os.path.dirname(__file__), '..', '..', 'src/main/resources/assets/mythica/textures/gui/portrait')
RENDERS = {'pip': 'pip', 'chico': 'pug', 'juniper': 'reindeer', 'goblin': 'frost_goblin',
           'imp': 'shadow_imp', 'fairy': 'snow_fairy', 'yeti': 'yeti', 'chief': 'goblin_chief'}

for speaker, render in RENDERS.items():
    im = Image.open(os.path.join(SRC, render + '.png')).convert('RGBA')
    im.resize((64, 64), Image.LANCZOS).save(os.path.join(OUT, speaker + '.png'))

# Krampus: drawn at 32x32, scaled up with hard pixels.
k = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
d = ImageDraw.Draw(k)
shadow = (14, 8, 12, 255)
d.polygon([(4, 31), (7, 18), (10, 12), (16, 10), (22, 12), (25, 18), (28, 31)], fill=shadow)  # head + shoulders
d.polygon([(10, 13), (6, 8), (3, 2), (6, 4), (9, 8), (12, 11)], fill=shadow)                 # left horn
d.polygon([(22, 13), (26, 8), (29, 2), (26, 4), (23, 8), (20, 11)], fill=shadow)            # right horn
d.polygon([(4, 31), (1, 24), (6, 22)], fill=shadow)                                         # fur tufts
d.polygon([(28, 31), (31, 24), (26, 22)], fill=shadow)
glow = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
g = ImageDraw.Draw(glow)
for x in (11, 19):
    g.rectangle([x, 16, x + 2, 17], fill=(255, 60, 20, 255))
glow_blur = glow.filter(ImageFilter.GaussianBlur(1.2))
k.alpha_composite(glow_blur)
k.alpha_composite(glow)
d = ImageDraw.Draw(k)
for x in (11, 19):
    d.point((x + 1, 16), fill=(255, 230, 140, 255))   # hot centre
d.line([(12, 22), (20, 22)], fill=(60, 10, 10, 255))   # a grin you can just about see
for x in (13, 16, 19):
    d.point((x, 23), fill=(200, 190, 170, 255))      # teeth
k.resize((64, 64), Image.NEAREST).save(os.path.join(OUT, 'krampus.png'))
print('portraits written to', os.path.abspath(OUT))
