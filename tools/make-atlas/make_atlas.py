#!/usr/bin/env python3
"""Puts the letters and the icons of the menu in one picture.

    python3 tools/make-atlas/make_atlas.py <RekaClient folder>

Needs Pillow. The result is core/src/main/resources/assets/rekaclient/ui/atlas.bin.
"""
import glob
import os
import struct
import sys
import zlib

from PIL import Image, ImageDraw, ImageFont

SIZES = [11, 14, 18, 24, 32, 44, 62, 90]
WIDTH = 2048
GAP = 2

# Letters of the languages of Europe and of Vietnam, and the signs that the client uses
LETTERS = [c for c in range(0x20, 0x7F)] + [c for c in range(0xA0, 0x180)] + [
    0x2013, 0x2014, 0x2018, 0x2019, 0x201C, 0x201D, 0x2022, 0x2026, 0x20AC, 0x2122, 0x2190, 0x2191, 0x2192, 0x2193, 0x2212, 0x00D7]
NOT_ICONS = ('lewis', 'ping_', 'instant_', 'saturation', 'transparent', 'rgb', 'android', 'chromeos', 'nx', 'ps.', 'win10', 'xbox', 'apple',
             'rekaclient-title', 'dvdlogo-02', 'dvdlogo-03', 'dvdlogo-04', 'dvdlogo-05', 'dvdlogo-06', 'dvdlogo-07', 'dvdlogo-08', 'zeqa', 'hive')


def main():
    data = os.path.join(sys.argv[1], 'src/Assets/Data')
    pieces = []  # (picture, what to write once its place is known)

    fonts = []
    for bold, file in ((0, 'font.ttf'), (1, 'font_bold.ttf')):
        for size in SIZES:
            font = ImageFont.truetype(os.path.join(data, 'Fonts', file), size, layout_engine=ImageFont.Layout.BASIC)
            missing = font.getmask('\uffff').getbbox(), bytes(font.getmask('\uffff'))
            ascent, descent = font.getmetrics()
            glyphs = []
            for code in LETTERS:
                letter = chr(code)
                if size > 32 and code > 0xFF or size > 62 and (not bold or code > 0x7E):
                    continue
                mask = font.getmask(letter)
                if code != 0x20 and code != 0xA0 and (mask.getbbox(), bytes(mask)) == missing:
                    continue
                left, top, right, bottom = font.getbbox(letter)
                picture = Image.new('L', (max(0, right - left), max(0, bottom - top)))
                if picture.width and picture.height:
                    ImageDraw.Draw(picture).text((-left, -top), letter, 255, font)
                glyphs.append((code, left, top, font.getlength(letter), picture))
            fonts.append((bold, size, ascent, descent, glyphs))

    icons = []
    for file in sorted(glob.glob(os.path.join(data, '*.png'))):
        name = os.path.basename(file)
        if name.startswith(NOT_ICONS):
            continue
        picture = Image.open(file).convert('RGBA')
        icons.append((name[:-4].lower(), picture.getchannel('A')))

    # The highest first, in rows
    pictures = [glyph[4] for font in fonts for glyph in font[4]] + [icon[1] for icon in icons]
    places, x, y, row = {}, 4, 0, 4  # The first corner stays white
    for picture in sorted(pictures, key=lambda p: -p.height):
        if x + picture.width + GAP > WIDTH:
            x, y, row = 0, y + row, 0
        places[id(picture)] = (x, y)
        x += picture.width + GAP
        row = max(row, picture.height + GAP)
    height = 1
    while height < y + row:
        height *= 2

    atlas = Image.new('L', (WIDTH, height))
    ImageDraw.Draw(atlas).rectangle((0, 0, 2, 2), 255)
    for picture in pictures:
        atlas.paste(picture, places[id(picture)])

    out = struct.pack('>HHH', WIDTH, height, len(fonts))
    for bold, size, ascent, descent, glyphs in fonts:
        out += struct.pack('>BBBBH', bold, size, ascent, descent, len(glyphs))
        for code, left, top, advance, picture in glyphs:
            out += struct.pack('>HHHBBbbf', code, *places[id(picture)], picture.width, picture.height, left, top, advance)
    out += struct.pack('>H', len(icons))
    for name, picture in icons:
        out += struct.pack('>B', len(name)) + name.encode() + struct.pack('>HHHH', *places[id(picture)], *picture.size)
    out += atlas.tobytes()

    target = os.path.join(os.path.dirname(__file__), '../../core/src/main/resources/assets/rekaclient/ui/atlas.bin')
    with open(target, 'wb') as file:
        file.write(zlib.compress(out, 9))
    print(f'{WIDTH} x {height}, {len(icons)} icons, {os.path.getsize(target)} bytes')
    if len(sys.argv) > 2:
        atlas.save(sys.argv[2])


main()
