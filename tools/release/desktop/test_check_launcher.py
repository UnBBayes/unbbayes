#!/usr/bin/env python3
"""Tests of check-launcher.sh (issue #2546). Run: python3 tools/release/desktop/test_check_launcher.py   (standard
library only).

The app is made here, laid out like the Linux app image package.sh builds (UnBBayes/bin/UnBBayes and
UnBBayes/lib/app/UnBBayes.cfg), with a shell script as the launcher: it writes the marginals jpackage's launcher
would get from unbbayes.Main in text mode, so the tests need no JDK and no build. Each broken .cfg or launcher must
make the check fail; the real launcher runs on every platform in .github/workflows/desktop-packages.yml."""
import os
import shutil
import stat
import subprocess
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
SCRIPT = os.path.join(HERE, "check-launcher.sh")
JAR = "unbbayes-4.50.1-SNAPSHOT.jar"
MARGINALS = "X=0.11029005,0.88971\nL=0.055,0.945\nE=0.064828,0.935172\n"
CFG = """[Application]
app.classpath=$APPDIR/{jar}
app.mainclass=unbbayes.Main
app.classpath=$APPDIR/lib/log4j-api-2.26.1.jar
app.classpath=$APPDIR/plugins/unbbayes.learning-1.16.0/unbbayes.learning-1.16.0.jar

[JavaOptions]
java-options=-Djpackage.app-version=4.50.1
java-options=-Dunbbayes.home=$APPDIR
java-options=-Dlog4j2.configurationFile=$APPDIR/log4j2.xml
"""
# a launcher that behaves as jpackage's: writes the marginals to the file after -o, and checks it runs headless
LAUNCHER = """#!/bin/sh
case "${{JAVA_TOOL_OPTIONS:-}}" in *-Djava.awt.headless=true*) ;; *) echo "not headless" >&2; exit 3 ;; esac
out=""
while [ $# -gt 0 ]; do [ "$1" = -o ] && out=$2; shift; done
[ -n "$out" ] || exit 2
printf '{marginals}' > "$out"
exit {status}
"""


def run(*args):
    env = dict(os.environ)
    env.pop("JAVA_TOOL_OPTIONS", None)
    return subprocess.run(["/bin/sh", SCRIPT, *args], capture_output=True, text=True, env=env)


class CheckLauncherTest(unittest.TestCase):

    def setUp(self):
        self.tmp = tempfile.mkdtemp()
        self.root = os.path.join(self.tmp, "unbbayes-4.50.1-SNAPSHOT-linux-x64")
        self.appdir = os.path.join(self.root, "UnBBayes", "lib", "app")
        self.net = os.path.join(self.tmp, "asia.net")
        with open(self.net, "w") as f:
            f.write("net { }\n")
        for rel in (JAR, "lib/log4j-api-2.26.1.jar", "plugins/unbbayes.learning-1.16.0/unbbayes.learning-1.16.0.jar"):
            path = os.path.join(self.appdir, rel)
            os.makedirs(os.path.dirname(path), exist_ok=True)
            open(path, "wb").close()
        self.write_cfg(CFG.format(jar=JAR))
        self.write_launcher()

    def tearDown(self):
        shutil.rmtree(self.tmp)

    def write_cfg(self, text):
        with open(os.path.join(self.appdir, "UnBBayes.cfg"), "w", newline="") as f:
            f.write(text)

    def write_launcher(self, marginals=MARGINALS, status=0):
        path = os.path.join(self.root, "UnBBayes", "bin", "UnBBayes")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w") as f:
            f.write(LAUNCHER.format(marginals=marginals.replace("\n", "\\n"), status=status))
        os.chmod(path, os.stat(path).st_mode | stat.S_IXUSR)
        return path

    def check(self):
        return run(self.root, self.net)

    def assertFails(self, result, message):
        self.assertEqual(1, result.returncode, result.stdout + result.stderr)
        self.assertIn(message, result.stderr)

    def test_a_good_app_passes(self):
        r = self.check()
        self.assertEqual(0, r.returncode, r.stdout + r.stderr)
        self.assertIn("3 class path entries, all present", r.stdout)
        self.assertIn("OK (L=0.055,0.945)", r.stdout)

    def test_windows_line_endings_pass(self):
        self.write_cfg(CFG.format(jar=JAR).replace("\n", "\r\n"))
        self.write_launcher(MARGINALS.replace("\n", "\r\n"))
        r = self.check()
        self.assertEqual(0, r.returncode, r.stdout + r.stderr)

    def test_windows_backslashes_pass(self):
        cfg = CFG.format(jar=JAR)
        cfg = "\n".join(l.replace("/", "\\") if l.startswith("app.classpath=") else l for l in cfg.split("\n"))
        self.write_cfg(cfg.replace("\n", "\r\n"))
        r = self.check()
        self.assertEqual(0, r.returncode, r.stdout + r.stderr)
        self.assertIn("3 class path entries, all present", r.stdout)

    def test_a_wrong_main_class_fails(self):
        self.write_cfg(CFG.format(jar=JAR).replace("unbbayes.Main", "unbbayes.Mian"))
        self.assertFails(self.check(), "main class 'unbbayes.Mian', expected unbbayes.Main")

    def test_a_missing_main_class_fails(self):
        self.write_cfg(CFG.format(jar=JAR).replace("app.mainclass=unbbayes.Main\n", ""))
        self.assertFails(self.check(), "main class '', expected unbbayes.Main")

    def test_another_jar_first_fails(self):
        self.write_cfg(CFG.format(jar="unbbayes-4.49.0.jar"))
        self.assertFails(self.check(), "class path starts with '$APPDIR/unbbayes-4.49.0.jar'")

    def test_a_missing_class_path_entry_fails(self):
        os.remove(os.path.join(self.appdir, "lib", "log4j-api-2.26.1.jar"))
        self.assertFails(self.check(), "class path entry missing: $APPDIR/lib/log4j-api-2.26.1.jar")

    def test_an_entry_outside_the_app_fails(self):
        self.write_cfg(CFG.format(jar=JAR).replace("[JavaOptions]", "app.classpath=/opt/java/x.jar\n\n[JavaOptions]"))
        self.assertFails(self.check(), "class path entry outside the app: /opt/java/x.jar")

    def test_no_unbbayes_home_fails(self):
        self.write_cfg(CFG.format(jar=JAR).replace("java-options=-Dunbbayes.home=$APPDIR\n", ""))
        self.assertFails(self.check(), "no java-options=-Dunbbayes.home=$APPDIR")

    def test_no_cfg_fails(self):
        os.remove(os.path.join(self.appdir, "UnBBayes.cfg"))
        self.assertFails(self.check(), "no UnBBayes.cfg")

    def test_no_launcher_fails(self):
        os.remove(os.path.join(self.root, "UnBBayes", "bin", "UnBBayes"))
        self.assertFails(self.check(), "no launcher")

    def test_a_launcher_that_fails_fails(self):
        self.write_launcher(status=1)
        self.assertFails(self.check(), "the launcher exited with 1")

    def test_wrong_marginals_fail(self):
        self.write_launcher(MARGINALS.replace("L=0.055", "L=0.5"))
        self.assertFails(self.check(), "no L=0.055 in the launcher's marginals")

    def test_no_marginals_fail(self):
        self.write_launcher("")
        self.assertFails(self.check(), "wrote no marginals")


if __name__ == "__main__":
    unittest.main()
