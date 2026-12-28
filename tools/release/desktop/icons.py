#!/usr/bin/env python3
"""The desktop app's icon files, and the check that a packaged app carries them (issue #2904). Standard library only.

    python3 tools/release/desktop/icons.py make
        writes icons/UnBBayes.ico (Windows) and icons/UnBBayes.png (Linux) from the brand pictures in
        src/main/resources/icons/brand, the ones the program's own window uses. The Mac has pictures of its own (#3903):
        icons/UnBBayes.icns, the app, from icons/mac-app, and icons/mac-window/UnBBayes-volume.icns, the open disk image,
        from icons/mac-disk; mac_pictures.py draws those. Run it and commit the result when the logo changes;
        test_icons.py fails while the files do not match the pictures.

    python3 tools/release/desktop/icons.py check <app folder>
        <app folder> is the folder unbbayes-<version>-<platform>.zip unpacks to. Fails unless the app has UnBBayes'
        icon: without --icon, jpackage gives the app the Java mascot. Run on each platform by
        .github/workflows/desktop-packages.yml.

Both .icns and .ico are containers that hold PNG pictures as they are, so no image library is needed.
"""
import glob
import os
import struct
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(HERE)))
ICONS = os.path.join(HERE, "icons")
BRAND = os.path.join(ROOT, "src", "main", "resources", "icons", "brand")

# the .icns type of each picture, with its size in pixels; ic11 to ic14 and ic10 are the Retina ones (32 is 16@2x)
ICNS_TYPES = ((b"ic11", 32), (b"ic12", 64), (b"ic07", 128), (b"ic13", 256), (b"ic08", 256), (b"ic14", 512),
              (b"ic09", 512), (b"ic10", 1024))
ICO_SIZES = (16, 32, 48, 64, 128, 256)
PNG_SIZE = 512
MAC_APP, MAC_DISK = os.path.join(ICONS, "mac-app"), os.path.join(ICONS, "mac-disk")
# the folder that jpackage gets as --resource-dir for the disk image: it finds the files by the app's name
VOLUME_ICON = "mac-window/UnBBayes-volume.icns"


def read(path):
    with open(path, "rb") as f:
        return f.read()


def brand(size, folder=BRAND):
    return read(os.path.join(folder, "unbbayes-%d.png" % size))


def icns(folder=MAC_APP):
    pictures = [(kind, brand(size, folder)) for kind, size in ICNS_TYPES]
    body = b"".join(kind + struct.pack(">I", len(png) + 8) + png for kind, png in pictures)
    return b"icns" + struct.pack(">I", len(body) + 8) + body


def ico():
    offset = 6 + 16 * len(ICO_SIZES)
    directory, pictures = struct.pack("<HHH", 0, 1, len(ICO_SIZES)), b""
    for size in ICO_SIZES:
        png = brand(size)
        side = size % 256   # one byte: 0 means 256
        directory += struct.pack("<BBBBHHII", side, side, 0, 0, 1, 32, len(png), offset + len(pictures))
        pictures += png
    return directory + pictures


def files():
    """Name and content of each icon file, made from the pictures."""
    return {"UnBBayes.icns": icns(), VOLUME_ICON: icns(MAC_DISK), "UnBBayes.ico": ico(), "UnBBayes.png": brand(PNG_SIZE)}


def ico_pictures(data):
    """The pictures inside an .ico file."""
    count = struct.unpack_from("<HHH", data)[2]
    entries = [struct.unpack_from("<BBBBHHII", data, 6 + 16 * i) for i in range(count)]
    return [data[e[7]:e[7] + e[6]] for e in entries]


def problem(app):
    """Why the app in the folder app does not have UnBBayes' icon, or None when it has it."""
    def find(*path):
        found = glob.glob(os.path.join(glob.escape(app), *path))
        return found[0] if found else None

    mac, windows = find("UnBBayes.app"), find("UnBBayes", "UnBBayes.exe")
    if mac:
        path, want = find("UnBBayes.app", "Contents", "Resources", "UnBBayes.icns"), "UnBBayes.icns"
    elif windows:
        # jpackage copies each picture of the .ico into the launcher's resources
        exe = read(windows)
        missing = [p for p in ico_pictures(read(os.path.join(ICONS, "UnBBayes.ico"))) if p not in exe]
        return "%s lacks %d of the pictures of icons/UnBBayes.ico" % (windows, len(missing)) if missing else None
    elif find("UnBBayes", "bin", "UnBBayes"):
        path, want = find("UnBBayes", "lib", "UnBBayes.png"), "UnBBayes.png"
    else:
        return "no UnBBayes app in %s" % app
    if not path:
        return "no %s in the app" % want
    if read(path) != read(os.path.join(ICONS, want)):
        return "%s is not icons/%s: the app has another icon (jpackage's default is the Java mascot)" % (path, want)
    return None


def main(args):
    if args == ["make"]:
        os.makedirs(ICONS, exist_ok=True)
        for name, data in files().items():
            with open(os.path.join(ICONS, name), "wb") as f:
                f.write(data)
            print("icons.py: wrote icons/%s (%d bytes)" % (name, len(data)))
        return 0
    if len(args) == 2 and args[0] == "check":
        why = problem(args[1])
        print("icons.py: %s" % (why or "OK, %s has UnBBayes' icon" % args[1]), file=sys.stderr if why else sys.stdout)
        return 1 if why else 0
    print("usage: icons.py make | check <app folder>", file=sys.stderr)
    return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
