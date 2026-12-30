#!/usr/bin/env python3
"""Tests of plugins.py (issues #2964, #2974). Run: python3 tools/release/desktop/test_plugins.py   (standard library only).

They use two small made-up plug-ins, one of which brings a second plug-in in its ZIP, and never the network. The real
published ZIPs are tried by .github/workflows/desktop-packages.yml."""
import contextlib
import io
import os
import re
import shutil
import subprocess
import tempfile
import unittest
import zipfile
from unittest import mock

import plugins


def plugin_xml(plugin, version):
    return '<?xml version="1.0"?>\n<!-- <plugin id="old" version="0"> -->\n<plugin id="%s"\n version="%s"/>' % (plugin, version)


def make_zip(path, folders, extra=None):
    """A plug-in ZIP; folders: folder name -> (plug-in id, version)."""
    with zipfile.ZipFile(path, "w") as z:
        for folder, (plugin, version) in folders.items():
            z.writestr(folder + "/plugin.xml", plugin_xml(plugin, version))
        for name, text in (extra or {}).items():
            z.writestr(name, text)


class PluginsTest(unittest.TestCase):
    MEBN = {"mebn-1.2.0": ("mebn", "1.2.0"), "UbfIO": ("UbfIO", "0.9")}
    LEARNING = {"learning-3.0.0": ("learning", "3.0.0")}

    def setUp(self):
        self.dir = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.dir)
        for name in ("announce", "releases", "zips"):
            os.makedirs(self.path(name))
        patcher = mock.patch.multiple(plugins, ANNOUNCE=self.path("announce"), download=self.download)
        patcher.start()
        self.addCleanup(patcher.stop)
        silence = contextlib.redirect_stdout(io.StringIO())
        silence.__enter__()
        self.addCleanup(silence.__exit__, None, None, None)
        self.write("announce/plugins.tsv", "# a comment\nmebn\tsupported\t-\nlearning\tsupported\t-\nold\texperimental\t-\n")
        self.publish(self.MEBN, self.LEARNING)

    def path(self, name):
        return os.path.join(self.dir, *name.split("/"))

    def write(self, name, text):
        with open(self.path(name), "w", encoding="utf-8") as f:
            f.write(text)

    def download(self, url, path):
        """In place of the network: the ZIPs publish made."""
        self.assertTrue(url.startswith("https://github.com/UnBBayes/unbbayes/releases/download/"), url)
        shutil.copy(self.path("releases/" + url.rsplit("/", 1)[1]), path)

    def publish(self, mebn, learning, mebn_extra=None, learning_extra=None, versions=("1.2.0", "3.0.0")):
        """Makes the two ZIPs and the list that names them with their SHA-256."""
        lines = []
        for plugin, version, folders, extra in (("mebn", versions[0], mebn, mebn_extra),
                                                ("learning", versions[1], learning, learning_extra)):
            path = self.path("releases/%s-%s-dist.zip" % (plugin, version))
            make_zip(path, folders, extra)
            lines.append("\t".join((plugin, version, "v1", plugins.sha256(path))))
        self.write("announce/published.tsv", "\n".join(lines) + "\n")

    def assemble(self):
        plugins.fetch(self.path("zips"))
        plugins.assemble(self.path("zips"), self.path("plugins"), published=True)

    def refused(self, text, call=None):
        with self.assertRaises(plugins.Problem) as e:
            (call or self.assemble)()
        self.assertIn(text, str(e.exception))

    # the published ZIPs (#2964)

    def test_every_folder_of_the_published_zips_is_unpacked(self):
        self.assemble()
        self.assertEqual(plugins.in_folder(self.path("plugins")),
                         {"mebn-1.2.0": "mebn", "UbfIO": "UbfIO", "learning-3.0.0": "learning"})

    def test_a_zip_with_another_sha256_is_refused(self):
        make_zip(self.path("releases/mebn-1.2.0-dist.zip"), self.MEBN, {"mebn-1.2.0/changed.txt": "x"})
        self.refused("has the SHA-256")
        self.assertFalse(os.path.exists(self.path("plugins")))

    def test_a_zip_changed_after_the_download_is_refused(self):
        plugins.fetch(self.path("zips"))
        make_zip(self.path("zips/mebn-1.2.0-dist.zip"), self.MEBN, {"mebn-1.2.0/changed.txt": "x"})
        self.refused("not the published file",
                     lambda: plugins.assemble(self.path("zips"), self.path("plugins"), published=True))

    def test_a_supported_plugin_without_a_published_zip_is_refused(self):
        self.write("announce/plugins.tsv", "mebn\tsupported\t-\nlearning\tsupported\t-\noobn\tsupported\t-\n")
        self.refused("oobn is a supported plug-in, but published.tsv has no published ZIP for it")

    def test_a_snapshot_in_the_list_is_refused(self):
        self.publish({"mebn-1.2.1-SNAPSHOT": ("mebn", "1.2.1-SNAPSHOT")}, self.LEARNING, versions=("1.2.1-SNAPSHOT", "3.0.0"))
        self.refused("mebn 1.2.1-SNAPSHOT is not a published version")

    def test_a_snapshot_inside_a_zip_is_refused(self):
        self.publish(dict(self.MEBN, UbfIO=("UbfIO", "1.0-SNAPSHOT")), self.LEARNING)
        self.refused("UbfIO 1.0-SNAPSHOT, which is not a published version")

    def test_a_version_that_differs_from_the_list_is_refused(self):
        self.publish({"mebn-1.1.0": ("mebn", "1.1.0")}, self.LEARNING)
        self.refused("holds version 1.1.0, published.tsv says 1.2.0")

    def test_a_plugin_listed_twice_is_refused(self):
        with open(self.path("announce/published.tsv")) as f:
            text = f.read()
        self.write("announce/published.tsv", text + text)
        self.refused("names mebn twice")

    # ZIPs built from the checkout

    def test_built_zips_may_be_snapshots(self):
        make_zip(self.path("zips/mebn-1.3.0-SNAPSHOT-dist.zip"), {"mebn-1.3.0-SNAPSHOT": ("mebn", "1.3.0-SNAPSHOT")})
        make_zip(self.path("zips/learning-3.0.0-dist.zip"), self.LEARNING)
        plugins.assemble(self.path("zips"), self.path("plugins"))
        self.assertEqual(sorted(plugins.assembled(self.path("plugins")).values()), ["learning", "mebn"])

    def test_two_zips_of_one_plugin_are_refused(self):
        for version in ("1.2.0", "1.3.0-SNAPSHOT"):
            make_zip(self.path("zips/mebn-%s-dist.zip" % version), {"mebn": ("mebn", version)})
        self.refused("2 ZIPs of mebn", lambda: plugins.assemble(self.path("zips"), self.path("plugins")))

    # folders that come twice (#2974)

    def test_one_folder_with_different_files_in_two_zips_is_refused(self):
        self.publish(self.MEBN, dict(self.LEARNING, UbfIO=("UbfIO", "0.9")), learning_extra={"UbfIO/x.txt": "other"})
        self.refused("mebn-1.2.0-dist.zip and learning-3.0.0-dist.zip both hold the folder UbfIO, with different files")

    def test_the_same_folder_in_two_zips_is_fine(self):
        self.publish(self.MEBN, dict(self.LEARNING, UbfIO=("UbfIO", "0.9")))
        self.assemble()
        self.assertEqual(len(plugins.assembled(self.path("plugins"))), 3)

    def test_one_plugin_in_two_folders_is_refused(self):
        self.publish(self.MEBN, dict(self.LEARNING, Ubf2=("UbfIO", "0.9")))
        self.refused("both hold the plug-in UbfIO")

    def test_unsafe_and_loose_files_are_refused(self):
        self.publish(self.MEBN, self.LEARNING, {"mebn-1.2.0/../../x": "x"})
        self.refused("unsafe file name")
        self.publish(self.MEBN, self.LEARNING, {"readme.txt": "x"})
        self.refused("is not in a plug-in's folder")
        self.publish(self.MEBN, self.LEARNING, {"docs/readme.txt": "x"})
        self.refused("the folder docs has no plugin.xml")

    # the app

    def make_app(self, core=None):
        """An app with only the Core's plug-in, the Core's dist zip, and the plug-ins to add."""
        self.assemble()
        core = core or {"core": ("core", "4.51.0")}
        make_zip(self.path("dist.zip"), {"unbbayes-4.51/plugins/" + folder: value for folder, value in core.items()})
        for folder, value in core.items():
            os.makedirs(self.path("app/UnBBayes/app/plugins/" + folder))
            self.write("app/UnBBayes/app/plugins/%s/plugin.xml" % folder, plugin_xml(*value))

    def install(self):
        plugins.install(self.path("plugins"), self.path("app/UnBBayes/app/plugins"))

    def check(self):
        plugins.check(self.path("app"), self.path("dist.zip"), self.path("plugins"))

    def test_an_installed_app_passes(self):
        self.make_app()
        self.install()
        self.check()

    def test_a_missing_companion_plugin_fails(self):
        self.make_app()
        self.install()
        shutil.rmtree(self.path("app/UnBBayes/app/plugins/UbfIO"))
        self.refused("missing from the app: UbfIO", self.check)

    def test_a_plugin_from_nowhere_fails(self):
        self.make_app()
        self.install()
        os.makedirs(self.path("app/UnBBayes/app/plugins/extra"))
        self.write("app/UnBBayes/app/plugins/extra/plugin.xml", plugin_xml("extra", "1"))
        self.refused("neither the Core's nor from a supported ZIP: extra", self.check)

    def test_a_plugin_of_the_core_is_never_replaced(self):
        for core in ({"UbfIO": ("something", "1")}, {"another-folder": ("UbfIO", "1")}):
            with self.subTest(core):
                shutil.rmtree(self.path("app"), ignore_errors=True)
                self.make_app(core)
                self.refused("already one of the Core's own", self.install)

    def test_plugins_that_were_not_assembled_are_refused(self):
        os.makedirs(self.path("plugins"))
        self.refused("run tools/release/desktop/build-plugins.sh first", self.install)

    # the new MEBN editor in a ZIP built from the checkout (#2967)

    def built(self, folders, version="2.0.0-SNAPSHOT"):
        self.write("announce/plugins.tsv", "unbbayes.prs.mebn\tsupported\t-\n")
        os.makedirs(self.path("zips"), exist_ok=True)
        make_zip(self.path("zips/unbbayes.prs.mebn-2.0.0-SNAPSHOT-dist.zip"),
                 {"unbbayes.prs.mebn-" + version: ("unbbayes.prs.mebn", version)},
                 {"%s/%s" % (folder, name): text for folder, files in folders.items() for name, text in files.items()})
        plugins.assemble(self.path("zips"), self.path("plugins"))

    EDITOR = "unbbayes.prs.mebn.editor"
    DESCRIPTOR = plugin_xml("unbbayes.prs.mebn.editor", "2.0.0-SNAPSHOT")
    JAR = "unbbayes.prs.mebn.editor-2.0.0-SNAPSHOT.jar"

    def test_the_editors_jar_may_say_snapshot_where_the_descriptor_does_not(self):
        self.built({self.EDITOR: {"plugin.xml": plugin_xml(self.EDITOR, "2.0.0"), self.JAR: "jar"}}, version="2.0.0")
        self.assertIn(self.EDITOR, plugins.in_folder(self.path("plugins")))

    def test_a_built_mebn_zip_with_the_editor_is_taken(self):
        self.built({self.EDITOR: {"plugin.xml": self.DESCRIPTOR, self.JAR: "jar"}})
        self.assertIn(self.EDITOR, plugins.in_folder(self.path("plugins")))

    def test_a_built_mebn_zip_without_the_editor_is_refused(self):
        self.refused("lacks the new MEBN editor", lambda: self.built({}))

    def test_a_built_mebn_zip_without_the_editors_jar_is_refused(self):
        self.refused("its jar", lambda: self.built({self.EDITOR: {"plugin.xml": self.DESCRIPTOR}}))

    def test_the_published_mebn_needs_no_editor(self):
        self.write("announce/plugins.tsv", "unbbayes.prs.mebn\tsupported\t-\n")
        path = self.path("releases/unbbayes.prs.mebn-1.26.0-dist.zip")
        make_zip(path, {"unbbayes.prs.mebn-1.26.0": ("unbbayes.prs.mebn", "1.26.0")})
        self.write("announce/published.tsv", "unbbayes.prs.mebn\t1.26.0\tv1\t%s\n" % plugins.sha256(path))
        self.assemble()


class PublishedListTest(unittest.TestCase):
    """The real list, tools/release/announce/published.tsv."""

    def test_every_supported_plugin_has_a_published_zip(self):
        self.assertEqual(sorted(plugins.pins()), sorted(plugins.supported()))

    def test_every_plugin_is_there_with_a_version_and_a_release_tag(self):
        listed = plugins.rows("published.tsv")
        self.assertEqual(sorted(row[0] for row in listed), sorted(row[0] for row in plugins.rows("plugins.tsv")))
        for row in listed:
            self.assertRegex(row[1], re.compile(r"\d+(\.\d+)+"))
            self.assertRegex(row[2], re.compile(r"([a-z-]+-)?v\d"))


@unittest.skipUnless(os.name == "posix", "build-plugins.sh runs under a Unix shell here")
class BuildPluginsTest(unittest.TestCase):
    def test_the_editor_is_packaged_before_mebns_zip_is_made(self):
        """MEBN's ZIP takes the editor from its module's target, and Maven builds that module after MEBN's (#2967)."""
        with tempfile.TemporaryDirectory() as folder:
            calls, maven = os.path.join(folder, "calls"), os.path.join(folder, "mvn")
            with open(maven, "w") as f:
                # the run that makes the ZIPs stops the script, so nothing of this checkout is copied
                f.write('#!/bin/sh\necho "$@" >> "%s"\ncase "$*" in *assembly:single*) exit 1 ;; esac\n' % calls)
            os.chmod(maven, 0o755)
            script = os.path.join(os.path.dirname(os.path.abspath(__file__)), "build-plugins.sh")
            subprocess.run(["sh", script], env=dict(os.environ, MVN=maven, OUT=folder + "/out", ZIPS=folder + "/zips"),
                           capture_output=True)
            with open(calls) as f:
                runs = f.read().splitlines()
        self.assertEqual(2, len(runs), runs)
        self.assertIn("-pl unbbayes.prs.mebn.editor -am package", runs[0])
        self.assertNotIn("assembly:single", runs[0])
        self.assertIn("assembly:single", runs[1])


if __name__ == "__main__":
    unittest.main()
