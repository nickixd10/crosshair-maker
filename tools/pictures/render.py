#!/usr/bin/env python3
"""Renders the pictures of the editor with Blender (pip install bpy pillow).

  python render.py             all pictures that do not exist yet
  python render.py plains end  only these

The pictures end up in src/main/resources/assets/crosshairmaker/pictures/<name>.jpg.
"""
import os
import sys
import tempfile
import time

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import kit
from scenes import CARDS, PLACES
from PIL import Image, ImageChops, ImageEnhance, ImageFilter

OUT = os.environ.get('PICTURES') or os.path.join(HERE, '../../src/main/resources/assets/crosshairmaker/pictures')


def finish(source, target):
    """Bright parts shine a little, then it is stored as a small JPEG."""
    im = Image.open(source).convert('RGB')
    k = im.width / 768
    bright = im.point(lambda v: max(0, v - 176) * 2)
    for radius, amount in ((5 * k, .35), (22 * k, .4)):
        im = ImageChops.screen(im, bright.filter(ImageFilter.GaussianBlur(radius)).point(lambda v: round(v * amount)))
    im = ImageEnhance.Color(im).enhance(1.2)
    im.save(target, quality=86, optimize=True, progressive=False, subsampling=0)


def main():
    os.makedirs(OUT, exist_ok=True)
    small = float(os.environ.get('SCALE', 1))
    names = sys.argv[1:] or [n for n in (*PLACES, *CARDS) if not os.path.exists(f'{OUT}/{n}.jpg')]
    for name in names:
        start = time.time()
        kit.reset()
        try:
            wide = name in PLACES
            (PLACES if wide else CARDS)[name]()
            with tempfile.TemporaryDirectory() as tmp:
                w, h = (1600, 900) if wide else (480, 270)
                kit.render(tmp + '/picture.png', round(w * small), round(h * small), 24 if wide and small == 1 else 16)
                finish(tmp + '/picture.png', f'{OUT}/{name}.jpg')
            print(f'## {name} {time.time() - start:.1f} s', flush=True)
        except Exception as e:
            print(f'## {name} FAILED: {type(e).__name__}: {e}', flush=True)


if __name__ == '__main__':
    main()
