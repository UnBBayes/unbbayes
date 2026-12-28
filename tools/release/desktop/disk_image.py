#!/usr/bin/env python3
"""The check on the Mac's finished disk image (issue #3903, design: docs/design/mac-disk-image.md). Standard library only.

    python3 tools/release/desktop/disk_image.py check <file.dmg>
        opens the disk image, without a Finder window, and fails unless its window will show what it should: the app, the link
        to Applications, nothing else, the picture, and both icons in their places; and unless the drive has our icon and the
        app's signature is whole. jpackage lets a Finder script arrange all that. When the script fails, jpackage says so only
        in its verbose log and still succeeds, and the user would get a window with nowhere to drag the app to.

    python3 tools/release/desktop/disk_image.py check-folder <folder>
        the same for a disk image that is open at <folder>, without the signature.

macOS only, because of hdiutil and codesign; test_disk_image.py tests the rules anywhere.
"""
import os
import struct
import subprocess
import sys
import tempfile

import icons

APP, LINK = "UnBBayes.app", "Applications"
# where jpackage puts the two icons (DMGsetup.scpt); the arrow in the picture is drawn between them
PLACES = {APP: (120, 130), LINK: (390, 130)}
WINDOW = os.path.join(icons.ICONS, "mac-window")


def leads_to_applications(path):
    """Whether path is a link to /Applications: a symbolic link, or an alias file as the Finder makes it."""
    if os.path.islink(path):
        return os.readlink(path).rstrip("/") == "/Applications"
    if not os.path.isfile(path):
        return False
    data = icons.read(path)
    return data[:4] == b"book" and b"Applications" in data


def place(ds_store, name):
    """The position of the icon called name in the Finder's .DS_Store, or None. A record is the name, 'Iloc', 'blob', a
    length of 16, then x and y; numbers and the name's UTF-16 are big-endian."""
    key = struct.pack(">I", len(name)) + name.encode("utf-16-be") + b"Ilocblob" + struct.pack(">I", 16)
    at = ds_store.find(key)
    return struct.unpack_from(">II", ds_store, at + len(key)) if at >= 0 else None


def problems(folder):
    """What is wrong with the disk image that is open at folder: a list of sentences, empty when all is well."""
    found = []
    visible = sorted(n for n in os.listdir(folder) if not n.startswith("."))
    if not os.path.isfile(os.path.join(folder, APP, "Contents", "MacOS", "UnBBayes")):
        found.append("no %s with a launcher" % APP)
    if not leads_to_applications(os.path.join(folder, LINK)):
        found.append("no link to the Applications folder: the Finder step of jpackage failed")
    others = [n for n in visible if n not in PLACES]
    if others:
        found.append("the window shows more than the app and Applications: %s" % ", ".join(others))
    for name, want in ((os.path.join(".background", "background.tiff"), "UnBBayes-background.tiff"),
                       (".VolumeIcon.icns", "UnBBayes-volume.icns")):
        path = os.path.join(folder, name)
        if not os.path.isfile(path):
            found.append("no %s" % name)
        elif icons.read(path) != icons.read(os.path.join(WINDOW, want)):
            found.append("%s is not icons/mac-window/%s" % (name, want))
    ds_store = os.path.join(folder, ".DS_Store")
    if not os.path.isfile(ds_store):
        found.append("no .DS_Store, so the window has no picture and no places")
    else:
        data = icons.read(ds_store)
        for name, want in PLACES.items():
            if place(data, name) != want:
                found.append("%s is at %s in the window, not at %s" % (name, place(data, name), want))
        if b"backgroundImageAlias" not in data:
            found.append("the window doesn't use the picture")
    return found


def check(dmg):
    """The problems of the disk image file dmg."""
    with tempfile.TemporaryDirectory() as at:
        # -nobrowse: it doesn't show in the Finder, and no window opens
        subprocess.run(["hdiutil", "attach", dmg, "-readonly", "-nobrowse", "-noautoopen", "-mountpoint", at],
                       check=True, stdout=subprocess.DEVNULL)
        try:
            found = problems(at)
            signature = subprocess.run(["codesign", "--verify", "--deep", "--strict", os.path.join(at, APP)],
                                       capture_output=True, text=True)
            if signature.returncode:
                found.append("the app's signature is broken: %s" % signature.stderr.strip())
        finally:
            subprocess.run(["hdiutil", "detach", at, "-force"], check=True, stdout=subprocess.DEVNULL)
    return found


def main(args):
    if len(args) != 2 or args[0] not in ("check", "check-folder"):
        print("usage: disk_image.py check <file.dmg> | check-folder <folder>", file=sys.stderr)
        return 2
    found = check(args[1]) if args[0] == "check" else problems(args[1])
    for problem in found:
        print("disk_image.py: %s: %s" % (args[1], problem), file=sys.stderr)
    if not found:
        print("disk_image.py: OK, %s has the app, the link to Applications, the picture and both places" % args[1])
    return 1 if found else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
