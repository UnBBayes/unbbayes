#!/usr/bin/env python3
"""Tests of icons.py (issue #2904). Run: python3 tools/release/desktop/test_icons.py   (standard library only).

The apps are made here, laid out as jpackage lays them out on each system, so the tests need no JDK and no build; the
real apps are checked on every platform in .github/workflows/desktop-packages.yml."""
import os
import subprocess
import sys
import tempfile
import unittest

import icons

LAYOUT = {   # the launcher and the icon file of each system's app image
    "macos": ("UnBBayes.app/Contents/MacOS/UnBBayes", "UnBBayes.app/Contents/Resources/UnBBayes.icns"),
    "linux": ("UnBBayes/bin/UnBBayes", "UnBBayes/lib/UnBBayes.png"),
    "windows": ("UnBBayes/UnBBayes.exe", None),
}
DUKE = b"the picture jpackage uses when it gets no --icon"


class IconFilesTest(unittest.TestCase):
    def test_the_committed_icons_are_made_from_the_current_pictures(self):
        for name, data in icons.files().items():
            self.assertEqual(icons.read(os.path.join(icons.ICONS, name)), data,
                             "%s is out of date: run python3 tools/release/desktop/icons.py make" % name)

    def test_the_mac_has_pictures_of_its_own(self):
        """A rounded square for the app and a drive for the disk image (#3903); the round logo stays elsewhere."""
        app, disk = icons.icns(), icons.icns(icons.MAC_DISK)
        for size in {size for _, size in icons.ICNS_TYPES}:
            self.assertIn(icons.brand(size, icons.MAC_APP), app)
            self.assertIn(icons.brand(size, icons.MAC_DISK), disk)
            self.assertNotIn(icons.brand(size), app)

    def test_the_ico_holds_each_brand_picture(self):
        self.assertEqual(icons.ico_pictures(icons.ico()), [icons.brand(size) for size in icons.ICO_SIZES])


class CheckTest(unittest.TestCase):
    def problem(self, system, icon):
        """What icons.py says about an app of this system with this icon (None: no icon file)."""
        launcher, icon_file = LAYOUT[system]
        with tempfile.TemporaryDirectory() as app:
            content = {launcher: b"launcher"}
            if icon_file is None:
                content[launcher] = b"MZ" + (icon or b"") + b"rest of the program"
            elif icon is not None:
                content[icon_file] = icon
            for name, data in content.items():
                path = os.path.join(app, *name.split("/"))
                os.makedirs(os.path.dirname(path), exist_ok=True)
                with open(path, "wb") as f:
                    f.write(data)
            return icons.problem(app)

    def test_our_icon_passes_on_each_system(self):
        self.assertIsNone(self.problem("macos", icons.icns()))
        self.assertIsNone(self.problem("linux", icons.brand(icons.PNG_SIZE)))
        self.assertIsNone(self.problem("windows", b"--".join(icons.ico_pictures(icons.ico()))))

    def test_another_icon_fails_on_each_system(self):
        for system in LAYOUT:
            self.assertIsNotNone(self.problem(system, DUKE), system)

    def test_no_icon_fails_on_each_system(self):
        for system in LAYOUT:
            self.assertIsNotNone(self.problem(system, None), system)

    def test_a_folder_without_an_app_fails(self):
        with tempfile.TemporaryDirectory() as empty:
            r = subprocess.run([sys.executable, os.path.join(icons.HERE, "icons.py"), "check", empty],
                               capture_output=True, text=True)
        self.assertEqual(r.returncode, 1)
        self.assertIn("no UnBBayes app", r.stderr)


if __name__ == "__main__":
    unittest.main()
