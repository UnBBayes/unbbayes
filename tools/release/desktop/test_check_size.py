#!/usr/bin/env python3
"""Tests of check-size.sh (issue #1785). Run: python3 tools/release/desktop/test_check_size.py   (standard library only).

The archives are made here, laid out like the app images package.sh builds (macOS, Linux, Windows), so the
tests need no JDK and no build. The limit test writes a real zip just over 150 MiB (stored, not compressed),
and one just under, to check the limit itself and not only the MAX_BYTES override."""
import os
import subprocess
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
    return subprocess.run(["sh", SCRIPT, *args], capture_output=True, text=True, env=e)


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


if __name__ == "__main__":
    unittest.main()
