#!/usr/bin/env python3
"""Tests of check-size.sh (issue #1785). Run: python3 tools/release/desktop/test_check_size.py   (standard library only).

The archives are made here, laid out like the app images package.sh builds (macOS, Linux, Windows), so the
tests need no JDK and no build. The limit test writes a real zip just over 150 MiB (stored, not compressed),
and one just under, to check the limit itself and not only the MAX_BYTES override."""
import os
import shutil
import subprocess
import sys
import tempfile
import unittest
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
SCRIPT = os.path.join(HERE, "check-size.sh")
MIB = 1024 * 1024
LIMIT = 150 * MIB


def run(*args, env=None):
    e = dict(os.environ)
    e.pop("MAX_BYTES", None)
    e.update(env or {})
    # /bin/sh by path: some tests give the script a PATH without the usual tools
    return subprocess.run(["/bin/sh", SCRIPT, *args], capture_output=True, text=True, env=e)


def write_zip(path, files, stored=False):
    """Writes the zip `path` with `files`, a dict of entry name to content (bytes)."""
    method = zipfile.ZIP_STORED if stored else zipfile.ZIP_DEFLATED
    with zipfile.ZipFile(path, "w", method) as z:
        for name, data in files.items():
            z.writestr(name, data)


def padded_zip(path, size):
    """Writes a stored zip of exactly `size` bytes: one entry of zeros, its length fitted to the overhead."""
    write_zip(path, {"unbbayes-x/README.txt": b""}, stored=True)
    overhead = os.path.getsize(path)
    write_zip(path, {"unbbayes-x/README.txt": bytes(size - overhead)}, stored=True)
    assert os.path.getsize(path) == size, (os.path.getsize(path), size)


def app_files(app):
    """The entries of a small app image under `app`, the folder that holds app/ and runtime/.
    Sizes (stored, so compressed = length): runtime 6000, plug-ins 4000 (big 3000, small 1000),
    examples 2000, lib 1500, jar 700."""
    return {
        f"{app}/runtime/lib/modules": bytes(6000),
        f"{app}/app/plugins/big-plugin/big.jar": bytes(3000),
        f"{app}/app/plugins/small-plugin/small.jar": bytes(1000),
        f"{app}/app/examples/asia.net": bytes(2000),
        f"{app}/app/lib/library.jar": bytes(1500),
        f"{app}/app/unbbayes-4.50.0.jar": bytes(700),
    }


class LimitTest(unittest.TestCase):
    def test_a_zip_over_150_mib_fails(self):
        with tempfile.TemporaryDirectory() as d:
            f = os.path.join(d, "unbbayes-4.50.0-macos-aarch64.zip")
            padded_zip(f, LIMIT + 1)
            r = run(f)
        self.assertEqual(r.returncode, 1, r.stdout + r.stderr)
        self.assertIn("150.0 MiB (157286401 bytes), OVER the limit of 150.0 MiB", r.stdout)
        self.assertIn("is over 150.0 MiB (#1785)", r.stderr)

    def test_a_zip_of_exactly_150_mib_passes(self):
        with tempfile.TemporaryDirectory() as d:
            f = os.path.join(d, "unbbayes-4.50.0-linux-x64.zip")
            padded_zip(f, LIMIT)
            r = run(f)
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
        self.assertIn("(157286400 bytes), within the limit of 150.0 MiB", r.stdout)

    def test_a_small_zip_passes(self):
        with tempfile.TemporaryDirectory() as d:
            f = os.path.join(d, "small.zip")
            write_zip(f, app_files("unbbayes-4.50.0-linux-x64/UnBBayes/lib"))
            r = run(f)
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)

    def test_every_archive_is_printed_before_it_fails(self):
        with tempfile.TemporaryDirectory() as d:
            big = os.path.join(d, "a-big.zip")
            small = os.path.join(d, "b-small.zip")
            write_zip(big, {"x/data": bytes(5000)}, stored=True)
            write_zip(small, {"x/data": b"1"}, stored=True)
            r = run(big, small, env={"MAX_BYTES": "1000"})
        self.assertEqual(r.returncode, 1)
        self.assertIn("a-big.zip:", r.stdout)
        self.assertIn("OVER the limit", r.stdout)
        self.assertIn("b-small.zip:", r.stdout)
        self.assertIn("within the limit", r.stdout)


class PartsTest(unittest.TestCase):
    """The per-part sizes come out right for each platform's layout, largest first."""

    LAYOUTS = {
        "macos-aarch64": "unbbayes-4.50.0-macos-aarch64/UnBBayes.app/Contents",
        "linux-x64": "unbbayes-4.50.0-linux-x64/UnBBayes/lib",
        "windows-x64": "unbbayes-4.50.0-windows-x64/UnBBayes",
    }

    def parts(self, app):
        with tempfile.TemporaryDirectory() as d:
            f = os.path.join(d, "app.zip")
            files = app_files(app)
            top = app.split("/")[0]
            files[f"{top}/LICENSE.txt"] = bytes(300)
            write_zip(f, files, stored=True)
            r = run(f, env={"MAX_BYTES": str(10 ** 9)})
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
        return r.stdout

    def test_each_layout(self):
        for platform, app in self.LAYOUTS.items():
            with self.subTest(platform=platform):
                out = self.parts(app)
                lines = [l.strip() for l in out.splitlines()]
                start = lines.index("parts, compressed, largest first:")
                got = [l.split("MiB  ", 1)[1] for l in lines[start + 1:start + 7]]
                self.assertEqual(got, ["Java runtime", "plug-ins", "examples", "libraries (lib/)",
                                       "UnBBayes jar", "other (launcher, README, LICENSE)"])
                plugins = lines[lines.index("largest plug-ins:") + 1:]
                self.assertEqual([l.split("MiB  ", 1)[1] for l in plugins], ["big-plugin", "small-plugin"])

    def test_sizes_are_in_mib(self):
        with tempfile.TemporaryDirectory() as d:
            f = os.path.join(d, "app.zip")
            write_zip(f, {"t/UnBBayes/runtime/lib/modules": bytes(3 * MIB // 2)}, stored=True)
            r = run(f)
        self.assertIn("1.5 MiB  Java runtime", r.stdout)

    def test_a_plugin_folder_named_runtime_stays_a_plugin(self):
        with tempfile.TemporaryDirectory() as d:
            f = os.path.join(d, "app.zip")
            write_zip(f, {"t/UnBBayes/app/plugins/p/runtime/x.jar": bytes(MIB)}, stored=True)
            r = run(f)
        self.assertIn("1.0 MiB  plug-ins", r.stdout)
        self.assertNotIn("Java runtime", r.stdout)

    def test_a_name_with_spaces_is_counted(self):
        with tempfile.TemporaryDirectory() as d:
            f = os.path.join(d, "app.zip")
            write_zip(f, {"t/UnBBayes/app/examples/my net file.net": bytes(MIB)}, stored=True)
            r = run(f)
        self.assertIn("1.0 MiB  examples", r.stdout)


# A stand-in for 7z on a runner without unzip (the Windows images, #1279): `7z l -slt <zip>` prints the
# archive's own block, a "----------" line, then a "Key = value" block per entry, with Windows paths
# (backslashes) and CRLF line ends, as 7-Zip on Windows prints them.
FAKE_7Z = """#!{python}
import sys, zipfile
assert sys.argv[1:3] == ["l", "-slt"], sys.argv
out = sys.stdout
out.write("\\r\\n7-Zip 23.01\\r\\n\\r\\n--\\r\\nPath = " + sys.argv[3] + "\\r\\nType = zip\\r\\n\\r\\n----------\\r\\n")
for i in zipfile.ZipFile(sys.argv[3]).infolist():
    packed = "" if i.is_dir() else str(i.compress_size)
    out.write("Path = " + i.filename.rstrip("/").replace("/", "\\\\") + "\\r\\n")
    out.write("Folder = " + ("+" if i.is_dir() else "-") + "\\r\\n")
    out.write("Size = " + str(i.file_size) + "\\r\\nPacked Size = " + packed + "\\r\\n\\r\\n")
"""


def bare_path(d, with_7z):
    """A PATH folder with only the tools check-size.sh needs besides a zip lister, plus a fake 7z if asked."""
    for tool in ("sh", "wc", "tr", "awk", "sort", "head", "basename"):
        os.symlink(shutil.which(tool), os.path.join(d, tool))
    if with_7z:
        f = os.path.join(d, "7z")
        with open(f, "w") as out:
            out.write(FAKE_7Z.format(python=sys.executable))
        os.chmod(f, 0o755)
    return d


class NoUnzipTest(unittest.TestCase):
    """On the Windows images there is no unzip (#1279): 7z lists the zip, and with neither the size still counts."""

    def app_zip(self, d):
        f = os.path.join(d, "app.zip")
        write_zip(f, app_files("unbbayes-4.50.0-windows-x64/UnBBayes"), stored=True)
        return f

    def test_7z_gives_the_same_parts_as_unzip(self):
        if not shutil.which("unzip"):
            self.skipTest("no unzip to compare with")
        with tempfile.TemporaryDirectory() as d, tempfile.TemporaryDirectory() as bin_:
            f = self.app_zip(d)
            with_unzip = run(f)
            with_7z = run(f, env={"PATH": bare_path(bin_, with_7z=True)})
        self.assertEqual(with_7z.returncode, 0, with_7z.stdout + with_7z.stderr)
        self.assertEqual(with_7z.stdout, with_unzip.stdout)
        self.assertIn("plug-ins", with_7z.stdout)
        self.assertIn("big-plugin", with_7z.stdout)

    def test_with_neither_the_size_check_still_fails_an_archive_over_the_limit(self):
        with tempfile.TemporaryDirectory() as d, tempfile.TemporaryDirectory() as bin_:
            f = self.app_zip(d)
            r = run(f, env={"PATH": bare_path(bin_, with_7z=False), "MAX_BYTES": "1000"})
        self.assertEqual(r.returncode, 1, r.stdout + r.stderr)
        self.assertIn("OVER the limit", r.stdout)
        self.assertIn("parts: not shown (neither unzip nor 7z found)", r.stdout)

    def test_with_neither_an_archive_within_the_limit_passes(self):
        with tempfile.TemporaryDirectory() as d, tempfile.TemporaryDirectory() as bin_:
            f = self.app_zip(d)
            r = run(f, env={"PATH": bare_path(bin_, with_7z=False)})
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)


class UsageTest(unittest.TestCase):
    def test_no_argument_prints_usage(self):
        r = run()
        self.assertEqual(r.returncode, 2)
        self.assertIn("usage: check-size.sh <archive>", r.stderr)

    def test_a_missing_archive_is_an_error_not_a_pass(self):
        r = run("/nonexistent/unbbayes.zip")
        self.assertEqual(r.returncode, 2)
        self.assertIn("no archive /nonexistent/unbbayes.zip", r.stderr)

    def test_a_tar_gz_gets_its_size_checked_without_parts(self):
        with tempfile.TemporaryDirectory() as d:
            f = os.path.join(d, "unbbayes-4.50.0-linux-x64.tar.gz")
            with open(f, "wb") as out:
                out.write(bytes(2000))
            r = run(f, env={"MAX_BYTES": "1000"})
        self.assertEqual(r.returncode, 1)
        self.assertIn("OVER the limit", r.stdout)
        self.assertNotIn("parts", r.stdout)

    def test_a_disk_image_has_the_same_limit(self):
        """The Mac's download (#3903)."""
        with tempfile.TemporaryDirectory() as d:
            f = os.path.join(d, "unbbayes-4.55.0-macos-aarch64.dmg")
            for size, code in ((LIMIT, 0), (LIMIT + 1, 1)):
                with open(f, "wb") as out:
                    out.truncate(size)
                r = run(f)
                self.assertEqual(r.returncode, code, r.stdout + r.stderr)
        self.assertIn("OVER the limit", r.stdout)
        self.assertNotIn("parts", r.stdout)


if __name__ == "__main__":
    unittest.main()
