"""The screenshots of the plug-ins' pages (#4071): what a PNG says about itself, and the limits that UnBBayes has for it.

UnBBayes leaves out a picture beyond these limits, also an UnBBayes that is years old. So they can get smaller, but not larger.
"""

from __future__ import annotations

import hashlib
import re
from pathlib import Path

MOST = 3  # on one page
LARGEST = 1024 * 1024  # bytes
WIDEST = 2400  # pixels, and also the highest
CAPTION = 60  # characters: one line below the picture
LANGUAGES = ("en", "pt")
PATH = re.compile(r"screenshots/[a-z0-9][a-z0-9-]*\.png")

_HEAD = b"\x89PNG\r\n\x1a\n\x00\x00\x00\rIHDR"


class Wrong(Exception):
    """A picture or its caption can't be used."""


def describe(file: Path) -> dict:
    """What the published list says about a picture."""
    data = file.read_bytes()
    if not data.startswith(_HEAD) or len(data) < 24:
        raise Wrong(f"{file.name} isn't a PNG")
    width, height = int.from_bytes(data[16:20], "big"), int.from_bytes(data[20:24], "big")
    if len(data) > LARGEST:
        raise Wrong(f"{file.name} has {len(data)} bytes, more than {LARGEST}")
    if not (1 <= width <= WIDEST and 1 <= height <= WIDEST):
        raise Wrong(f"{file.name} has {width} by {height} pixels, not 1 to {WIDEST}")
    return {"size": len(data), "sha256": hashlib.sha256(data).hexdigest(), "width": width, "height": height}


def read(folder: Path, screenshots: object) -> list[dict]:
    """The field ``screenshots`` of a page.json as the published list has it: each path becomes what the file says."""
    if not isinstance(screenshots, list) or not 1 <= len(screenshots) <= MOST:
        raise Wrong(f"screenshots is not a list of one to {MOST}")
    result = []
    for number, each in enumerate(screenshots, 1):
        where = f"screenshot {number}"
        if not isinstance(each, dict) or set(each) != {"caption", "file"}:
            raise Wrong(f"{where} is not an object with caption and file")
        caption, files = each["caption"], each["file"]
        if not isinstance(caption, dict) or set(caption) != set(LANGUAGES):
            raise Wrong(f"{where}: the caption is not in English and Portuguese")
        for language, line in caption.items():
            if not isinstance(line, str) or not 1 <= len(line.strip()) <= CAPTION or len(line) > CAPTION:
                raise Wrong(f"{where}: the caption.{language} doesn't have 1 to {CAPTION} characters")
        if not isinstance(files, dict) or "en" not in files or not set(files) <= set(LANGUAGES):
            raise Wrong(f"{where}: file has no English picture, or another language")
        for path in files.values():
            if not isinstance(path, str) or not PATH.fullmatch(path) or not (folder / path).is_file():
                raise Wrong(f"{where}: there is no picture {path}; it is named like screenshots/predict.png")
        result.append({"caption": caption, "file": {language: describe(folder / path) for language, path in files.items()}})
    return result
