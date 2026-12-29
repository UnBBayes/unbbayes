# /// script
# requires-python = ">=3.10"
# dependencies = ["resvg-py", "pillow"]
# ///
"""Draws the Mac's own pictures from the designer's SVGs (issue #3903, design: docs/design/mac-disk-image.md).

    uv run tools/release/desktop/mac_pictures.py && python3 tools/release/desktop/icons.py make

Run both and commit the result when an SVG in docs/assets/design/mac-disk-image changes. It writes
    icons/mac-app/unbbayes-<size>.png       the app: the logo on a white rounded square
    icons/mac-disk/unbbayes-<size>.png      the disk image: the logo on a drive
    icons/mac-window/UnBBayes-background.tiff   the picture of the disk image's window
The builds only read these files, so only this script needs more than the standard library.

The background holds the picture twice, 520 x 340 at 72 dpi and 1040 x 680 at 144 dpi: Finder takes the second one on a Retina
display. Pillow joins them and not `tiffutil -cathidpicheck`, which marked both as 72 dpi on macOS 27.
"""
import io
import os

import resvg_py
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ICONS = os.path.join(HERE, "icons")
SVG = os.path.join(HERE, "..", "..", "..", "docs", "assets", "design", "mac-disk-image")
SIZES = (32, 64, 128, 256, 512, 1024)


def draw(name, width):
    with open(os.path.join(SVG, name), encoding="utf-8") as f:
        return bytes(resvg_py.svg_to_bytes(svg_string=f.read(), width=width))


def main():
    for svg, folder in (("app-icon.svg", "mac-app"), ("disk-icon.svg", "mac-disk")):
        os.makedirs(os.path.join(ICONS, folder), exist_ok=True)
        for size in SIZES:
            with open(os.path.join(ICONS, folder, "unbbayes-%d.png" % size), "wb") as f:
                f.write(draw(svg, size))
    small, large = (Image.open(io.BytesIO(draw("background.svg", w))).convert("RGB") for w in (520, 1040))
    large.encoderinfo = {"dpi": (144, 144)}
    os.makedirs(os.path.join(ICONS, "mac-window"), exist_ok=True)
    small.save(os.path.join(ICONS, "mac-window", "UnBBayes-background.tiff"), save_all=True, append_images=[large],
               compression="tiff_lzw", dpi=(72, 72))


if __name__ == "__main__":
    main()
