"""Tests for log4j1.py (#1382): each way log4j 1.x comes in is found, exclusions and comments are not, exceptions expire."""
import unittest

import common
import log4j1


def dependency(group, artifact, version, more=""):
    return (f"<dependency>\n<groupId>{group}</groupId>\n<artifactId>{artifact}</artifactId>\n"
            f"<version>{version}</version>{more}</dependency>\n")


class Log4j1Test(unittest.TestCase):
    def found(self, text):
        return [what for _, what in log4j1.scan(text)]

    def test_log4j_and_its_bindings(self):
        self.assertEqual(log4j1.scan("<project>\n" + dependency("log4j", "log4j", "1.2.16")),
                         [(2, "depends on log4j:log4j")])
        for name in ("slf4j-log4j12", "slf4j-reload4j"):
            self.assertEqual(self.found(dependency("org.slf4j", name, "1.7.5")), [f"depends on org.slf4j:{name}"])

    def test_log4j_2_and_its_bridge_are_fine(self):
        for name in ("log4j-core", "log4j-1.2-api", "log4j-slf4j2-impl"):
            self.assertEqual(self.found(dependency("org.apache.logging.log4j", name, "2.26.1")), [])

    def test_only_commons_logging_1_1_brings_it(self):
        self.assertEqual(len(self.found(dependency("commons-logging", "commons-logging", "1.1"))), 1)
        for version in ("1.0.4", "1.1.1", "1.1.3"):
            self.assertEqual(self.found(dependency("commons-logging", "commons-logging", version)), [])

    def test_an_old_core(self):
        self.assertEqual(len(self.found("<unbbayes.core.release>4.49.0</unbbayes.core.release>")), 1)
        self.assertEqual(len(self.found(dependency("org.unbbayes", "unbbayes", "4.22.19-SNAPSHOT"))), 1)
        for version in ("4.50.0", "4.53.0", "4.55.0-SNAPSHOT", "5.0.0", "${unbbayes.core.release}"):
            self.assertEqual(self.found(dependency("org.unbbayes", "unbbayes", version)), [], version)
        self.assertEqual(self.found("<unbbayes.core.release>4.53.0</unbbayes.core.release>"), [])

    def test_comments_and_exclusions_do_not_count(self):
        self.assertEqual(self.found("<!-- " + dependency("log4j", "log4j", "1.2.17") + " -->"), [])
        leaves_out = "<exclusions><exclusion><groupId>log4j</groupId><artifactId>log4j</artifactId></exclusion></exclusions>"
        self.assertEqual(self.found(dependency("a", "b", "1", leaves_out)), [])
        # a group and an artifact named only after the exclusions are still the dependency's own
        self.assertEqual(self.found("<dependency>" + leaves_out + "<groupId>log4j</groupId><artifactId>log4j</artifactId>"
                                    "<version>1.2.17</version></dependency>"), ["depends on log4j:log4j"])

    def test_which_files_and_the_exceptions(self):
        bad = dependency("log4j", "log4j", "1.2.17")
        files = ["modules/a/pom.xml", "modules/b/pom.xml", "modules/a/mvn_lib/old/pom.xml", "docs/pom.md"]
        self.assertEqual([p[0] for p in log4j1.check(files, ["modules/b/pom.xml"], lambda path: bad)],
                         ["modules/a/pom.xml"])
        gone = log4j1.check(["modules/a/pom.xml"], ["modules/a/pom.xml"], lambda path: "<project/>")
        self.assertIn("no longer needed", gone[0][2])

    def test_the_repository_is_clean(self):
        allowed = common.load_allowlist("log4j1").get("files", [])
        self.assertEqual(log4j1.check(common.tracked_files(), allowed), [])


if __name__ == "__main__":
    unittest.main()
