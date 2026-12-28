#!/usr/bin/env python3
"""Tests of disk_image.py and of package.sh disk-image (issue #3903). Run: python3 tools/release/desktop/test_disk_image.py
(standard library only). The open disk images are folders made here, so the tests need no Mac; the real ones are checked in
.github/workflows/desktop-packages.yml."""
import os
import struct
import subprocess
import tempfile
import unittest

import disk_image
import icons

SCRIPT = os.path.join(icons.HERE, "package.sh")


def record(name, x, y):
    return struct.pack(">I", len(name)) + name.encode("utf-16-be") + b"Ilocblob" + struct.pack(">III", 16, x, y) + b"\xff" * 8


def good():
    """The files of a disk image as jpackage makes it, by name."""
    return {
        "UnBBayes.app/Contents/MacOS/UnBBayes": b"launcher",
        "Applications": b"book\0\0\0\0mark" + b"\0" * 20 + b"Applications",
        ".background/background.tiff": icons.read(os.path.join(disk_image.WINDOW, "UnBBayes-background.tiff")),
        ".VolumeIcon.icns": icons.read(os.path.join(disk_image.WINDOW, "UnBBayes-volume.icns")),
        ".DS_Store": b"\0\0\0\1Bud1" + b"backgroundImageAlias" + record("Applications", 390, 130) + record("UnBBayes.app", 120, 130),
    }


class ProblemsTest(unittest.TestCase):
    def problems(self, change=None, link=None):
        files = good()
        files.update(change or {})
        with tempfile.TemporaryDirectory() as d:
            for name, data in files.items():
                if data is None:
                    continue
                path = os.path.join(d, *name.split("/"))
                os.makedirs(os.path.dirname(path), exist_ok=True)
                with open(path, "wb") as f:
                    f.write(data)
            if link:
                os.symlink(link, os.path.join(d, "Applications"))
            return disk_image.problems(d)

    def one(self, words, change, link=None):
        found = self.problems(change, link)
        self.assertEqual(len(found), 1, found)
        self.assertIn(words, found[0])

    def test_a_complete_disk_image_passes(self):
        self.assertEqual(self.problems(), [])

    def test_a_symbolic_link_to_applications_passes(self):
        self.assertEqual(self.problems({"Applications": None}, "/Applications"), [])

    def test_what_a_failed_finder_step_leaves_fails(self):
        """The app and the picture's file are there, but no link and no .DS_Store: jpackage says nothing."""
        found = " ".join(self.problems({"Applications": None, ".DS_Store": None}))
        self.assertIn("no link to the Applications folder", found)
        self.assertIn("no .DS_Store", found)

    def test_each_missing_or_wrong_part_fails(self):
        self.one("no UnBBayes.app", {"UnBBayes.app/Contents/MacOS/UnBBayes": None})
        self.one("no link to the Applications", {"Applications": b"a file"})
        self.one("no link to the Applications", {"Applications": None}, "/tmp")
        self.one("README.txt", {"README.txt": b"a third file makes the icons smaller"})
        self.one("no .background", {".background/background.tiff": None})
        self.one("background.tiff is not", {".background/background.tiff": b"jpackage's own"})
        self.one("VolumeIcon.icns is not", {".VolumeIcon.icns": b"the Java mascot"})

    def test_the_places_and_the_picture_come_from_the_ds_store(self):
        self.one("UnBBayes.app is at (10, 20)", {".DS_Store": good()[".DS_Store"].replace(record("UnBBayes.app", 120, 130),
                                                                                         record("UnBBayes.app", 10, 20))})
        self.one("Applications is at None", {".DS_Store": b"backgroundImageAlias" + record("UnBBayes.app", 120, 130)})
        self.one("doesn't use the picture", {".DS_Store": good()[".DS_Store"].replace(b"backgroundImageAlias", b"")})


class PackageTest(unittest.TestCase):
    def run_script(self, *args, actions="false"):
        with tempfile.TemporaryDirectory() as out:
            return subprocess.run(["sh", SCRIPT, "disk-image", *args], capture_output=True, text=True,
                                  env={**os.environ, "OUT": out, "GITHUB_ACTIONS": actions})

    def test_it_is_refused_outside_the_runners(self):
        """jpackage opens Finder windows for it, on the Mac somebody is working on."""
        with tempfile.TemporaryDirectory() as d:
            os.mkdir(os.path.join(d, "UnBBayes.app"))
            r = self.run_script("macos-aarch64", d)
        self.assertNotEqual(r.returncode, 0)
        self.assertIn("would open Finder windows", r.stderr)

    def test_it_needs_a_mac_platform_and_an_app(self):
        with tempfile.TemporaryDirectory() as d:
            self.assertIn("only for macos", self.run_script("linux-x64", d, actions="true").stderr)
            self.assertIn("no UnBBayes.app", self.run_script("macos-x64", d, actions="true").stderr)


if __name__ == "__main__":
    unittest.main()
