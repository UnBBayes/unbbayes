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
import tempfile
import unittest
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", "..", ".."))
SCRIPT = os.path.join(HERE, "package.sh")


def run(*args, env=None):
    e = dict(os.environ)
    e.update(env or {})
    return subprocess.run(["sh", SCRIPT, *args], capture_output=True, text=True, env=e)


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
            r = run("app-image", "linux-x64", env={"DIST_ZIP": os.path.join(out, "none.zip"), "OUT": out})
        self.assertNotEqual(r.returncode, 0)
        self.assertIn("build it first with mvn", r.stderr)

    def test_an_unpinned_jdk_is_refused_unless_allowed(self):
        if not shutil.which("jlink") or not shutil.which("jpackage"):
            self.skipTest("no JDK with jlink and jpackage on the PATH")
        with tempfile.TemporaryDirectory() as out, tempfile.TemporaryDirectory() as jdk:
            os.makedirs(os.path.join(jdk, "jmods"))
            open(os.path.join(jdk, "jmods", "java.base.jmod"), "w").close()
            with open(os.path.join(jdk, "release"), "w") as f:
                f.write('JAVA_VERSION="21.0.1"\n')
            r = run("app-image", "linux-x64", jdk, env={"OUT": out, "DIST_ZIP": os.path.join(out, "x.zip")})
        self.assertNotEqual(r.returncode, 0)
        self.assertIn("jdks.txt pins", r.stderr)

    def test_the_script_names_the_pinned_jdk_and_the_no_installer_rule(self):
        with open(SCRIPT) as f:
            text = f.read()
        self.assertIn("--type app-image", text)
        self.assertIn("jdks.txt", text)  # the runtime comes from the pinned Temurin
        self.assertNotIn("--type msi", text)
        self.assertNotIn("--type dmg", text)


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
        r = run("app-image", cls.platform, env={"OUT": cls.out, "DIST_ZIP": cls.dist[-1],
                                                  "UNBBAYES_VERSION": cls.version})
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

    def test_no_classic_launcher_and_no_installer(self):
        names = self.names()
        self.assertFalse([n for n in names if n.endswith(("unbbayes.sh", "unbbayes.bat"))])
        self.assertFalse([n for n in names if n.endswith((".msi", ".pkg", ".dmg", ".deb", ".rpm"))])


if __name__ == "__main__":
    unittest.main()
