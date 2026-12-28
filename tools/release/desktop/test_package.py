#!/usr/bin/env python3
"""Tests of package.sh (issue #1781). Run: python3 tools/release/desktop/test_package.py   (standard library only).

The usage and error tests always run. The build test runs when a JDK with jlink and jpackage is on the PATH
and target/unbbayes-<version>-dist.zip exists (mvn -DskipTests package assembly:single); it builds the app
image for this machine and checks its content, so a CI job that has built the dist runs it."""
import glob
import os
import platform
import shutil
import subprocess
import sys
import tempfile
import unittest
import zipfile

import icons

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", "..", ".."))
SCRIPT = os.path.join(HERE, "package.sh")


def run(*args, env=None):
    e = dict(os.environ)
    e.update(env or {})
    return subprocess.run(["sh", SCRIPT, *args], capture_output=True, text=True, env=e)


class CheckJdkTest(unittest.TestCase):
    """package.sh check-jdk reads Java's version, not the notices Java prints first when JAVA_TOOL_OPTIONS or JDK_JAVA_OPTIONS is set."""

    def check(self, version, **options):
        with tempfile.TemporaryDirectory() as jdk:
            os.makedirs(os.path.join(jdk, "bin"))
            java = '#!/bin/sh\n[ -z "$JDK_JAVA_OPTIONS" ] || echo "NOTE: Picked up JDK_JAVA_OPTIONS: $JDK_JAVA_OPTIONS" >&2\n[ -z "$JAVA_TOOL_OPTIONS" ] || echo "Picked up JAVA_TOOL_OPTIONS: $JAVA_TOOL_OPTIONS" >&2\necho \'openjdk version "%s"\' >&2\n' % version
            for name, text in (("java", java), ("jlink", "#!/bin/sh\n")):
                path = os.path.join(jdk, "bin", name)
                with open(path, "w") as f:
                    f.write(text)
                os.chmod(path, 0o755)
            return run("check-jdk", env={"JAVA_HOME": jdk, **(options or {"JAVA_TOOL_OPTIONS": "-Dapple.awt.UIElement=true"})})

    def test_java_21_passes_with_java_tool_options_set(self):
        r = self.check("21.0.9")
        self.assertEqual(r.returncode, 0, r.stderr)
        self.assertIn('openjdk version "21.0.9"', r.stdout)

    def test_java_21_passes_with_jdk_java_options_set(self):
        """The java launcher words this notice differently: it starts with "NOTE: "."""
        for options in ({"JDK_JAVA_OPTIONS": "-Dx=1"}, {"JDK_JAVA_OPTIONS": "-Dx=1", "JAVA_TOOL_OPTIONS": "-Dy=1"}):
            r = self.check("21.0.9", **options)
            self.assertEqual(r.returncode, 0, r.stderr)
            self.assertIn('openjdk version "21.0.9"', r.stdout)

    def test_another_java_is_refused(self):
        r = self.check("17.0.1")
        self.assertNotEqual(r.returncode, 0)
        self.assertIn("Java 21 needed", r.stderr)


class ArchiveTest(unittest.TestCase):
    """package.sh archive: zip where it exists, 7z where it does not, as on the Windows runners (#1783)."""

    def make_folder(self, d):
        folder = os.path.join(d, "unbbayes-9.9.9-windows-x64")
        os.makedirs(os.path.join(folder, "UnBBayes"))
        with open(os.path.join(folder, "UnBBayes", "README.txt"), "w") as f:
            f.write("hello\n")
        return folder

    def test_archive_with_zip(self):
        if not shutil.which("zip"):
            self.skipTest("no zip on the PATH")
        with tempfile.TemporaryDirectory() as d:
            folder = self.make_folder(d)
            r = run("archive", folder)
            self.assertEqual(r.returncode, 0, r.stderr)
            with zipfile.ZipFile(folder + ".zip") as z:
                self.assertIn("unbbayes-9.9.9-windows-x64/UnBBayes/README.txt", z.namelist())

    def test_archive_falls_back_to_7z_without_zip(self):
        """With no zip on the PATH, package.sh calls 7z a -tzip -bd <name>.zip <name> from the folder's parent."""
        with tempfile.TemporaryDirectory() as d, tempfile.TemporaryDirectory() as bin_dir:
            folder = self.make_folder(d)
            # a PATH with only what the archive step needs, and a 7z stub that zips with Python
            for tool in ("dirname", "basename", "rm"):
                os.symlink(shutil.which(tool), os.path.join(bin_dir, tool))
            stub = os.path.join(bin_dir, "7z")
            with open(stub, "w") as f:
                f.write("#!" + sys.executable + "\n"
                        "import os, sys, zipfile\n"
                        "assert sys.argv[1:4] == ['a', '-tzip', '-bd'], sys.argv\n"
                        "out, top = sys.argv[4], sys.argv[5]\n"
                        "with zipfile.ZipFile(out, 'w') as z:\n"
                        "    for root, _, files in os.walk(top):\n"
                        "        for name in files:\n"
                        "            z.write(os.path.join(root, name))\n")
            os.chmod(stub, 0o755)
            r = subprocess.run([shutil.which("sh"), SCRIPT, "archive", folder], capture_output=True, text=True,
                               env={"PATH": bin_dir})
            self.assertEqual(r.returncode, 0, r.stderr)
            with zipfile.ZipFile(folder + ".zip") as z:
                self.assertIn("unbbayes-9.9.9-windows-x64/UnBBayes/README.txt", z.namelist())

    def test_archive_needs_a_folder(self):
        with tempfile.TemporaryDirectory() as d:
            r = run("archive", os.path.join(d, "none"))
        self.assertNotEqual(r.returncode, 0)
        self.assertIn("archive: no folder", r.stderr)


class UsageTest(unittest.TestCase):
    def test_no_command_prints_usage(self):
        r = run()
        self.assertNotEqual(r.returncode, 0)
        self.assertIn("usage: package.sh app-image", r.stderr)

    def test_app_image_needs_a_platform(self):
        r = run("app-image")
        self.assertNotEqual(r.returncode, 0)
        self.assertIn("usage: package.sh app-image <platform>", r.stderr)

    def test_missing_dist_zip_says_how_to_build_it(self):
        if not shutil.which("jlink") or not shutil.which("jpackage"):
            self.skipTest("no JDK with jlink and jpackage on the PATH")
        with tempfile.TemporaryDirectory() as out:
            r = run("app-image", "linux-x64", env={"DIST_ZIP": os.path.join(out, "none.zip"), "OUT": out,
                                                  "ALLOW_UNPINNED_JDK": "1"})
        self.assertNotEqual(r.returncode, 0)
        self.assertIn("build it first with mvn", r.stderr)

    def test_a_target_jdk_argument_is_refused_in_a_release_build(self):
        with tempfile.TemporaryDirectory() as out:
            r = run("app-image", "linux-x64", out, env={"OUT": out, "ALLOW_UNPINNED_JDK": "0"})
        self.assertNotEqual(r.returncode, 0)
        self.assertIn("only for local tries", r.stderr)

    def test_an_unpinned_jdk_version_is_refused_even_for_a_local_try(self):
        with tempfile.TemporaryDirectory() as out, tempfile.TemporaryDirectory() as jdk:
            os.makedirs(os.path.join(jdk, "jmods"))
            open(os.path.join(jdk, "jmods", "java.base.jmod"), "w").close()
            with open(os.path.join(jdk, "release"), "w") as f:
                f.write('JAVA_VERSION="21.0.1"\n')
            r = run("app-image", "linux-x64", jdk, env={"OUT": out, "ALLOW_UNPINNED_JDK": "1"})
        self.assertNotEqual(r.returncode, 0)
        self.assertIn("jdks.txt pins", r.stderr)

    def test_a_pinned_archive_with_the_wrong_sha256_is_refused(self):
        """The release path downloads the pinned archive and checks its SHA-256: a tampered one stops the build."""
        with tempfile.TemporaryDirectory() as d:
            # a tiny "JDK" archive that has a jmods/java.base.jmod, served from a file:// URL
            home = os.path.join(d, "src", "jdk-21.0.13.1+2")
            os.makedirs(os.path.join(home, "jmods"))
            open(os.path.join(home, "jmods", "java.base.jmod"), "w").close()
            archive = os.path.join(d, "jdk.tar.gz")
            subprocess.run(["tar", "-czf", archive, "-C", os.path.join(d, "src"), "jdk-21.0.13.1+2"], check=True)
            table = os.path.join(d, "jdks.txt")
            with open(table, "w") as f:
                f.write("linux x64 %s file://%s/jdk-21.0.13.1%%2B2/jdk.tar.gz\n" % ("0" * 64, d))
            os.makedirs(os.path.join(d, "jdk-21.0.13.1+2"))
            shutil.copy(archive, os.path.join(d, "jdk-21.0.13.1+2", "jdk.tar.gz"))
            r = run("app-image", "linux-x64", env={"OUT": os.path.join(d, "out"), "JDKS_FILE": table,
                                                  "ALLOW_UNPINNED_JDK": "0"})
        self.assertNotEqual(r.returncode, 0)
        self.assertIn("SHA-256", r.stderr)
        self.assertIn("expected " + "0" * 64, r.stderr)

    def test_the_script_names_the_pinned_jdk_and_the_no_installer_rule(self):
        with open(SCRIPT) as f:
            text = f.read()
        self.assertIn("--type app-image", text)
        self.assertIn("jdks.txt", text)  # the runtime comes from the pinned Temurin
        self.assertNotIn("--type msi", text)
        # the Mac's disk image is no installer: it holds the same app, and never comes from a local try (#3903)
        self.assertEqual(text.count("--type dmg"), 1)
        self.assertIn('[ "${GITHUB_ACTIONS:-}" = true ]', text)


class ReadmeTest(unittest.TestCase):
    """README.txt, which every zip carries: macOS 15 dropped right-click, Open for unsigned apps (#2911)."""

    def test_the_first_open_steps_are_there_for_each_macos(self):
        with open(os.path.join(HERE, "README.txt")) as f:
            text = f.read()
        self.assertIn('see "First open" below', text)
        self.assertIn("\nFirst open\n----------\n", text)
        new, old = text.index("macOS 15 and later:"), text.index("macOS 14 and earlier:")
        self.assertLess(new, old)
        self.assertIn("Privacy & Security", text[new:old])
        self.assertIn("Open Anyway", text[new:old])
        self.assertNotIn("right-click", text[:old])


class BuildTest(unittest.TestCase):
    """Builds the app image of this machine from the dist zip, when there is one."""

    @classmethod
    def setUpClass(cls):
        cls.dist = sorted(glob.glob(os.path.join(ROOT, "target", "unbbayes-*-dist.zip")))
        if not (cls.dist and shutil.which("jlink") and shutil.which("jpackage")):
            raise unittest.SkipTest("needs a JDK 21 (jlink, jpackage) and target/unbbayes-*-dist.zip")
        system = platform.system()
        cls.platform = {"Darwin": "macos-aarch64" if platform.machine() == "arm64" else "macos-x64",
                        "Linux": "linux-x64", "Windows": "windows-x64"}[system]
        cls.out = tempfile.mkdtemp()
        cls.version = os.path.basename(cls.dist[-1])[len("unbbayes-"):-len("-dist.zip")]
        cls.plugins = os.path.join(ROOT, "target", "desktop-plugins")
        if not os.path.isdir(cls.plugins):
            raise unittest.SkipTest("run tools/release/desktop/build-plugins.sh first")
        # a local try: this JDK (its version is still checked against the pin); the release path is the fetch
        r = run("app-image", cls.platform, env={"OUT": cls.out, "DIST_ZIP": cls.dist[-1], "PLUGINS_DIR": cls.plugins,
                                                  "UNBBAYES_VERSION": cls.version, "ALLOW_UNPINNED_JDK": "1"})
        if r.returncode != 0:
            raise AssertionError(r.stderr)
        cls.zip = os.path.join(cls.out, "unbbayes-%s-%s.zip" % (cls.version, cls.platform))

    @classmethod
    def tearDownClass(cls):
        shutil.rmtree(getattr(cls, "out", ""), ignore_errors=True)

    def names(self):
        with zipfile.ZipFile(self.zip) as z:
            return z.namelist()

    def test_the_zip_holds_a_runtime_the_core_jar_and_the_examples(self):
        names = "\n".join(self.names())
        self.assertIn("/runtime/", names)
        self.assertIn("unbbayes-%s.jar" % self.version, names)
        self.assertIn("/examples/", names)
        self.assertIn("/plugins/unbbayes.core/", names)
        self.assertIn("LICENSE.txt", names)
        self.assertIn("README.txt", names)

    def test_every_supported_plugin_is_in_plugins(self):
        """The verified list of #916 is the supported tier of plugins.tsv; the app holds all of it."""
        with open(os.path.join(ROOT, "tools", "release", "announce", "plugins.tsv")) as f:
            supported = [l.split("\t")[0] for l in f if l.strip() and not l.startswith("#") and l.split("\t")[1] == "supported"]
        self.assertGreaterEqual(len(supported), 16)
        names = self.names()
        for plugin in supported:
            self.assertTrue([n for n in names if "/plugins/%s" % plugin in n and n.endswith("/plugin.xml")], plugin)

    def test_the_runtime_has_tls_elliptic_curves(self):
        # without jdk.crypto.ec every HTTPS handshake fails (gallery fetch, Assistant)
        with tempfile.TemporaryDirectory() as d:
            with zipfile.ZipFile(self.zip) as z:
                z.extractall(d)
            java = glob.glob(os.path.join(d, "*", "**", "runtime", "**", "bin", "java"), recursive=True) or \
                glob.glob(os.path.join(d, "**", "runtime", "bin", "java"), recursive=True)
            self.assertTrue(java, "no bundled java found")
            os.chmod(java[0], 0o755)
            r = subprocess.run([java[0], "--list-modules"], capture_output=True, text=True)
        self.assertIn("jdk.crypto.ec", r.stdout)

    def test_the_app_has_the_unbbayes_icon(self):
        with tempfile.TemporaryDirectory() as d:
            with zipfile.ZipFile(self.zip) as z:
                z.extractall(d)
            self.assertIsNone(icons.problem(os.path.join(d, "unbbayes-%s-%s" % (self.version, self.platform))))

    def test_no_classic_launcher_and_no_installer(self):
        names = self.names()
        self.assertFalse([n for n in names if n.endswith(("unbbayes.sh", "unbbayes.bat"))])
        self.assertFalse([n for n in names if n.endswith((".msi", ".pkg", ".dmg", ".deb", ".rpm"))])


if __name__ == "__main__":
    unittest.main()
