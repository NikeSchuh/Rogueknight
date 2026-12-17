"""Rebuild Rogueknight's bitmap fonts with Pillow.

Pass a DejaVu Sans font directory and the destination resource directory.
The font source is not required by the game.
"""
import math
from pathlib import Path
import sys
from PIL import Image, ImageDraw, ImageFont

source, destination = map(Path, sys.argv[1:])
characters = [*range(32, 127), *range(160, 256), 8211, 8212, 8216, 8217, 8220, 8221, 8230]
for name, filename, size in (("hud-small", "DejaVuSans.ttf", 16),
                             ("hud-value", "DejaVuSans-Bold.ttf", 20)):
    font = ImageFont.truetype(str(source / filename), size)
    ascender, descender = font.getmetrics()
    texture = Image.new("RGBA", (512, 512), (255, 255, 255, 0))
    draw = ImageDraw.Draw(texture)
    rows = []
    for index, codepoint in enumerate(characters):
        char = chr(codepoint)
        x, y = (index % 16) * 32 + 2, (index // 16) * 32 + 2
        left, top, right, bottom = font.getbbox(char, anchor="ls")
        width, height = right - left, bottom - top
        assert width <= 28 and height <= 28
        draw.text((x - left, y - top), char, font=font, anchor="ls", fill=(255, 255, 255, 255))
        rows.append(f"char id={codepoint} x={x} y={y} width={width} height={height} "
                    f"xoffset={left} yoffset={ascender + top} xadvance={math.floor(font.getlength(char) + .5)} "
                    "page=0 chnl=15")
    (destination / f"{name}.fnt").write_text(
        f'info face="Rogueknight UI" size={size} bold={int(name.endswith("value"))} italic=0 '
        'charset="" unicode=1 stretchH=100 smooth=1 aa=1 padding=0,0,0,0 spacing=1,1\n'
        f"common lineHeight={ascender + descender + 2} base={ascender} scaleW=512 scaleH=512 pages=1 packed=0\n"
        f'page id=0 file="{name}.png"\nchars count={len(rows)}\n' + "\n".join(rows) + "\n",
        encoding="utf-8")
    texture.save(destination / f"{name}.png", optimize=True)
