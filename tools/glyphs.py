#!/usr/bin/env python3
"""Packs the letters and icons of the screens into glyphs.bin (read by glass/Type.java).

  pip install pillow fonttools uharfbuzz brotli resvg-py
  npm pack @fontsource/figtree lucide-static   (and unpack both)
  python glyphs.py <figtree folder> <lucide folder> <output file>

Letters: Figtree (SIL Open Font License 1.1). Icons: Lucide (ISC License).
"""
import gzip
import io
import struct
import sys
import tempfile

import resvg_py
import uharfbuzz as hb
from fontTools.ttLib import TTFont
from PIL import Image, ImageFont

EM = 96
ASCII = ''.join(map(chr, range(32, 127)))
MORE = ''.join(map(chr, range(0xA1, 0x180))) + '–—‘’“”•…€'
ICONS = '''play square plus check x search sliders-horizontal settings folder-open rotate-ccw undo-2 redo-2 copy clipboard-paste
trash-2 save dices power eye volume-2 volume-x music heart star swords sword shield layers shuffle minus flip-horizontal-2 rotate-cw
arrow-up arrow-down arrow-left arrow-right contrast eraser brush palette crosshair target circle circle-dot sparkles library shapes
puzzle refresh-cw info zap move grid-2x2 chevron-right chevron-left bookmark mouse-pointer-2 image wand-sparkles dot
activity timer hash scan audio-lines wind footprints heart-crack mouse-pointer-click circle-slash chevrons-down chevrons-right flame gavel ghost
user download layout-grid maximize ruler pipette grip pencil'''.split()

# simple lines that Lucide does not have
OWN = {
    'slash-up': 'M5 19L19 5', 'slash-down': 'M5 5L19 19', 'bar-vertical': 'M12 4v16',
}


def letters(out, folder, weight):
    glyphs, fonts = {}, []
    for part in ('latin', 'latin-ext'):
        f = TTFont(f'{folder}/files/figtree-{part}-{weight}-normal.woff2')
        f.flavor = None
        with tempfile.NamedTemporaryFile(suffix='.ttf', delete=False) as t:
            f.save(t.name)
        fonts.append((t.name, set(f.getBestCmap())))
    for ch in ASCII + MORE:
        path = next((p for p, has in fonts if ord(ch) in has), None)
        if not path:
            continue
        font = ImageFont.truetype(path, EM)
        left, top, right, bottom = font.getbbox(ch, anchor='ls')
        w, h = max(0, right - left), max(0, bottom - top)
        data = b''
        if w and h:
            im = Image.new('L', (w, h))
            from PIL import ImageDraw
            ImageDraw.Draw(im).text((-left, -top), ch, 255, font, anchor='ls')
            data = im.tobytes()
        glyphs[ch] = (font.getlength(ch), left, -top, w, h, data)
    out.write(struct.pack('>i', len(glyphs)))
    for ch, (adv, left, top, w, h, data) in glyphs.items():
        out.write(struct.pack('>HhhhHH', ord(ch), round(adv * 64), left, top, w, h) + data)
    # kerning between the plain letters
    face = hb.Face(hb.Blob.from_file_path(fonts[0][0]))
    font = hb.Font(face)
    pairs = []

    def width(text):
        b = hb.Buffer()
        b.add_str(text)
        b.guess_segment_properties()
        hb.shape(font, b, {'kern': True, 'liga': False})
        return [p.x_advance for p in b.glyph_positions]
    single = {c: width(c)[0] for c in ASCII}
    for a in ASCII:
        for b in ASCII:
            k = sum(width(a + b)) - single[a] - single[b]
            if abs(k) * EM / face.upem > 0.4:
                pairs.append((ord(a), ord(b), round(k * EM * 64 / face.upem)))
    out.write(struct.pack('>i', len(pairs)))
    for p in pairs:
        out.write(struct.pack('>HHh', *p))
    print(weight, len(glyphs), 'letters', len(pairs), 'pairs')


def main():
    figtree, lucide, target = sys.argv[1:4]
    out = io.BytesIO()
    out.write(struct.pack('>ii', EM, 2))
    for weight in (500, 700):
        letters(out, figtree, weight)
    out.write(struct.pack('>i', len(ICONS) + len(OWN)))
    for name in (*ICONS, *OWN):
        if name in OWN:
            svg = f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="none" stroke="#ffffff" stroke-width="2" stroke-linecap="round"><path d="{OWN[name]}"/></svg>'
        else:
            svg = open(f'{lucide}/icons/{name}.svg').read().replace('currentColor', '#ffffff')
        png = bytes(resvg_py.svg_to_bytes(svg_string=svg, width=EM, height=EM))
        data = Image.open(io.BytesIO(png)).convert('RGBA').getchannel('A').tobytes()
        out.write(struct.pack('>H', len(name)) + name.encode() + data)
    with open(target, 'wb') as f:
        f.write(gzip.compress(out.getvalue(), 9, mtime=0))
    print(len(ICONS), 'icons,', len(gzip.compress(out.getvalue(), 9)), 'bytes')


main()
