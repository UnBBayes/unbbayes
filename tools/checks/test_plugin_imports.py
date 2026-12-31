"""Tests for plugin_imports.py (#3167): which descriptors ship, what the import must say, and a list that only shrinks."""
import unittest
import xml.etree.ElementTree as ElementTree

import common
import plugin_imports as pi


def descriptor(imports, plugin_id="a.plugin"):
    return f'<plugin id="{plugin_id}" version="1.0.0"><requires>{imports}</requires></plugin>'


def core(attributes=""):
    return f'<import plugin-id="{pi.CORE}" {attributes}/>'


GOOD = descriptor(core('plugin-version="4.49.0" match="compatible"'))
BAD = descriptor(core())


def dist(*sets):
    return "<assembly><fileSets>" + "".join(
        f"<fileSet><directory>{folder}</directory><includes>" + "".join(f"<include>{i}</include>" for i in includes)
        + "</includes></fileSet>" for folder, includes in sets) + "</fileSets></assembly>"


class PluginImportsTest(unittest.TestCase):
    def tree(self, **more):
        """A repository with the core and one built module, as {path: XML}; ``more`` adds modules' files."""
        files = {
            "modules/pom.xml": '<project xmlns="http://maven.apache.org/POM/4.0.0"><modules><module>m</module></modules></project>',
            "src/assembly/dist.xml": dist(("plugins", ["core/*.*", "io/*.*"])),
            "plugins/core/plugin.xml": descriptor("", pi.CORE),
            "plugins/io/plugin.xml": GOOD,
            "plugins/stub/plugin.xml": BAD,
            "modules/m/dist.xml": dist(("plugins/m/", ["plugin.xml"]), ("plugins/reader", ["**/*"]), ("plugins/m/icons", ["**/*"])),
            "modules/m/plugins/m/plugin.xml": GOOD,
            "modules/m/plugins/reader/plugin.xml": GOOD,
            "modules/m/plugins/copy/plugin.xml": BAD,
            "modules/old/dist.xml": dist(("plugins/old", ["plugin.xml"])),
            "modules/old/plugins/old/plugin.xml": BAD,
        }
        files.update(more)
        return files

    def check(self, files, allowed=()):
        return pi.check(list(files), list(allowed), lambda path: ElementTree.fromstring(files[path]))

    def fault(self, imports):
        return pi.fault(ElementTree.fromstring(descriptor(imports)))

    def test_only_a_version_with_compatible_is_right(self):
        self.assertIsNone(self.fault(core('plugin-version="4.49.0" match="compatible"')))
        self.assertIn("without a version", self.fault(core()))
        self.assertIn("without a version", self.fault(core('match="compatible"')))
        self.assertIn("without a match", self.fault(core('plugin-version="4.22.19"')))
        self.assertIn("greater-or-equal", self.fault(core('plugin-version="4.38.64" match="greater-or-equal"')))

    def test_importing_only_another_plugin_is_not_enough(self):
        self.assertIn("doesn't import the core", self.fault('<import plugin-id="unbbayes.prs.mebn" plugin-version="1.19.15"/>'))

    def test_an_import_in_a_comment_does_not_count(self):
        self.assertIn("doesn't import", self.fault("<!-- " + core('plugin-version="4.49.0" match="compatible"') + " -->"))

    def test_what_ships_is_what_the_built_modules_put_into_their_zips(self):
        files = self.tree()
        self.assertEqual(pi.shipped(list(files), lambda path: ElementTree.fromstring(files[path])),
                         ["modules/m/plugins/m/plugin.xml", "modules/m/plugins/reader/plugin.xml",
                          "plugins/core/plugin.xml", "plugins/io/plugin.xml"])

    def test_a_plugin_that_breaks_the_rule_fails_unless_it_is_listed(self):
        path = "modules/m/plugins/reader/plugin.xml"
        files = self.tree(**{path: BAD})
        self.assertEqual([(p, line) for p, line, _ in self.check(files)], [(path, 0)])
        self.assertEqual(self.check(files, [path]), [])

    def test_an_entry_that_is_no_longer_needed_fails(self):
        for path in ("modules/m/plugins/m/plugin.xml", "modules/m/plugins/copy/plugin.xml", "modules/gone/plugin.xml"):
            problems = self.check(self.tree(), [path])
            self.assertEqual([p for p, _, _ in problems], ["tools/checks/allowlist.toml"])
            self.assertIn(path, problems[0][2])

    def test_a_listed_module_asks_for_the_core_of_its_releases(self):
        pom = "<project><properties><unbbayes.core.release>{}</unbbayes.core.release></properties></project>".format
        def problems(**more):
            files = self.tree(**more)
            return pi.check_release_core(list(files), ["modules/m"], lambda path: ElementTree.fromstring(files[path]))
        self.assertEqual(problems(**{"modules/m/pom.xml": pom("4.49.0")}), [])
        self.assertEqual(problems(**{"modules/m/pom.xml": pom("4.49.0-SNAPSHOT")}), [], "a descriptor names no -SNAPSHOT")
        found = problems(**{"modules/m/pom.xml": pom("4.50.0")})
        self.assertEqual([p for p, _, _ in found], ["modules/m/plugins/m/plugin.xml", "modules/m/plugins/reader/plugin.xml"])
        self.assertIn("asks for core 4.49.0", found[0][2])
        self.assertEqual([what for _, _, what in problems(**{"modules/m/pom.xml": "<project/>"})], ["has no unbbayes.core.release"])
        copy = "modules/m/plugins/unbbayes.core/plugin.xml"  # version 1.0.0
        self.assertEqual([p for p, _, _ in problems(**{"modules/m/pom.xml": pom("4.49.0"), copy: descriptor("", pi.CORE)})], [copy])

    def test_ant_patterns(self):
        self.assertTrue(pi.pattern("**/*").fullmatch("plugin.xml"))
        self.assertTrue(pi.pattern("**/*").fullmatch("a/b/plugin.xml"))
        self.assertTrue(pi.pattern("a/").fullmatch("a/b/plugin.xml"))
        self.assertTrue(pi.pattern("a/*.*").fullmatch("a/plugin.xml"))
        self.assertFalse(pi.pattern("*.*").fullmatch("a/plugin.xml"))

    def test_the_repository_is_clean_and_its_plugins_are_found(self):
        files = common.tracked_files()
        self.assertEqual(pi.check(files, common.load_allowlist("plugin_imports")["files"]), [])
        self.assertEqual(pi.check_release_core(files, common.load_allowlist("plugin_imports")["same_core_as_release"]), [])
        shipped = pi.shipped(files)
        for path in ("plugins/unbbayes.io.NetIO/plugin.xml", "modules/unbbayes.prs.mebn/plugins/unbbayes.prs.mebn/plugin.xml",
                     "modules/unbbayes.prs.mebn/plugins/unbbayes.io.mebn.UbfIO/plugin.xml",
                     "modules/unbbayes.prs.sbn/plugin/plugins/unbbayes.prs.sbn/plugin.xml"):
            self.assertIn(path, shipped)


if __name__ == "__main__":
    unittest.main()
