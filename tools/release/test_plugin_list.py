"""Tests of plugin_list.py (#4065): the list says what the published ZIPs say. No network."""
import hashlib
import io
import json
import sys
import tempfile
import unittest
import zipfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import plugin_list  # noqa: E402

CORE5 = '<import plugin-id="unbbayes.util.extension.core" plugin-version="5.0.0"/>'
CORE4 = '<import plugin-id="unbbayes.util.extension.core" plugin-version="4.50.0" match="greater-or-equal"/>'
DTD = '<?xml version="1.0"?>\n<!DOCTYPE plugin PUBLIC "-//JPF//Java Plug-in Manifest 1.0" "http://jpf.sourceforge.net/plugin_1_0.dtd">\n'


def dist(*plugins):
    """A plug-in's ZIP: (id, version, imports) for each folder in it."""
    data = io.BytesIO()
    with zipfile.ZipFile(data, "w") as file:
        for plugin, version, imports in plugins:
            file.writestr(f"{plugin}/plugin.xml",
                          f'{DTD}<plugin id="{plugin}" version="{version}"><requires>{imports}</requires></plugin>')
            file.writestr(f"{plugin}/lib/plugin.xml", "not this one")
    return data.getvalue()


class PluginListTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = Path(folder.name)
        self.files, self.found = {}, {}
        self.write("release-notes/names.tsv", "# names\na.zip\tA\nb.zip\tB\n")
        for name in ("a.zip", "b.zip"):
            self.write(f"plugin-pages/{name}/page.json", json.dumps({"format": 1, "name": {"en": name, "pt": name}}))

    def write(self, path, text):
        (self.root / path).parent.mkdir(parents=True, exist_ok=True)
        (self.root / path).write_text(text, encoding="utf-8")

    def publish(self, name, version, data, tag="t1"):
        self.files[plugin_list.render.zip_url(name, version, tag)] = data
        self.found.setdefault(name, {}).setdefault(version, {})[tag] = hashlib.sha256(data).hexdigest()

    def make(self):
        return plugin_list.make(self.root, self.found, get=self.files.__getitem__, core_plugins={"unbbayes.io.NetIO"})

    def assertStops(self, part):
        with self.assertRaises(plugin_list.Problem) as stopped:
            self.make()
        self.assertIn(part, str(stopped.exception))

    def test_what_the_list_says(self):
        data = dist(("b.id", "2.0.0", CORE5 + '<import plugin-id="b.part"/><import plugin-id="unbbayes.io.NetIO"/>'),
                    ("b.part", "0.1", CORE5 + '<import plugin-id="a.id" plugin-version="1.9.0" match="greater-or-equal"/>'))
        self.publish("b.zip", "2.0.0", data)
        self.publish("a.zip", "1.10.0", dist(("a.id", "1.10.0", CORE5)))
        self.write("plugin-pages/b.zip/whats-new/2.0.0.json", '{"en": ["New."], "pt": ["Novo."]}')
        made = self.make()
        self.assertEqual(made["format"], 1)
        self.assertEqual(made["plugins"]["b.zip"], {"format": 1, "name": {"en": "b.zip", "pt": "b.zip"}, "versions": [{
            "version": "2.0.0", "unbbayes": {"from": "5.0.0", "sameMajor": True},
            "contains": {"b.id": "2.0.0", "b.part": "0.1"},
            "needs": {"a.id": {"from": "1.9.0", "sameMajor": False}, "b.part": {}, "unbbayes.io.NetIO": {}},
            "file": "https://github.com/UnBBayes/unbbayes/releases/download/t1/b.zip-2.0.0-dist.zip",
            "size": len(data), "sha256": hashlib.sha256(data).hexdigest(), "whatsNew": {"en": ["New."], "pt": ["Novo."]}}]})

    def test_every_version_for_5_newest_first_and_none_for_4(self):
        for version in ("2.9.0", "2.10.0", "2.0.0"):
            self.publish("a.zip", version, dist(("a.id", version, CORE5)))
        self.publish("a.zip", "1.9.0", dist(("a.id", "1.9.0", CORE4)))
        self.publish("b.zip", "1.0.0", dist(("b.id", "1.0.0", CORE4)))
        self.publish("b.zip", "1.1.0", dist(("b.id", "1.1.0", '<import plugin-id="unbbayes.util.extension.core"/>')))
        plugins = self.make()["plugins"]
        self.assertEqual([v["version"] for v in plugins["a.zip"]["versions"]], ["2.10.0", "2.9.0", "2.0.0"])
        self.assertEqual(plugins["b.zip"]["versions"], [])

    def test_two_folders_that_need_the_same_plug_in(self):
        self.publish("a.zip", "1.10.0", dist(("a.id", "1.10.0", CORE5)))
        self.publish("b.zip", "2.0.0", dist(
            ("b.id", "2.0.0", CORE5 + '<import plugin-id="a.id" plugin-version="1.9.0"/>'),
            ("b.part", "1", CORE5 + '<import plugin-id="a.id" plugin-version="1.10.0" match="greater-or-equal"/>')))
        self.assertEqual(self.make()["plugins"]["b.zip"]["versions"][0]["needs"],
                         {"a.id": {"from": "1.10.0", "sameMajor": True}})

    def test_a_need_that_is_met_inside_the_zip(self):
        """Another ZIP brings a newer a.id, and that one is loaded. Only with this need does UnBBayes know that b.id would stop."""
        self.publish("a.zip", "4.0.0", dist(("a.id", "4.0.0", CORE5)))
        self.publish("b.zip", "3.0.0", dist(("b.id", "3.0.0", CORE5 + '<import plugin-id="a.id" plugin-version="3.0.0"/>'),
                                            ("a.id", "3.0.0", CORE5)))
        self.assertEqual(self.make()["plugins"]["b.zip"]["versions"][0]["needs"], {"a.id": {"from": "3.0.0", "sameMajor": True}})

    def test_a_zip_whose_own_plug_ins_do_not_fit(self):
        """The version that fits is in another ZIP. That doesn't help: whoever installs only this one has a plug-in that can't start."""
        for least, has in (("3.0.0", "4.0.0"), ("3.1.0", "3.0.0")):
            with self.subTest(has):
                self.files, self.found = {}, {}
                self.publish("a.zip", "3.2.0", dist(("a.id", "3.2.0", CORE5)))
                self.publish("b.zip", "3.0.0", dist(("b.id", "3.0.0", CORE5 + f'<import plugin-id="a.id" plugin-version="{least}"/>'),
                                                    ("a.id", has, CORE5)))
                self.assertStops(f"b.zip 3.0.0: a plug-in in the ZIP needs a.id {least} or newer with the same first number, "
                                 f"but the ZIP itself has {has}")

    def test_plug_ins_of_one_zip_for_different_unbbayes_versions(self):
        none = '<import plugin-id="unbbayes.util.extension.core"/>'
        for other, named in ((CORE4, "4"), (none, "none"), ("", "none"), (CORE5.replace("5.0.0", "6.0.0"), "6")):
            with self.subTest(other):
                self.found.clear()
                self.publish("a.zip", "2.0.0", dist(("a.id", "2.0.0", CORE5), ("a.part", "1.0", other)))
                self.assertStops(f"a.zip 2.0.0: its plug-ins are for different UnBBayes versions: a.id names 5, a.part names {named}")
        self.found.clear()
        self.publish("a.zip", "2.0.0", dist(("a.id", "2.0.0", CORE5), ("a.part", "1.0", CORE5.replace("5.0.0", "5.1.0"))))
        self.assertEqual(self.make()["plugins"]["a.zip"]["versions"][0]["unbbayes"], {"from": "5.1.0", "sameMajor": True})
        self.found.clear()
        self.publish("a.zip", "1.0.0", dist(("a.id", "1.0.0", CORE4), ("a.part", "1.0", none)))
        self.assertEqual(self.make()["plugins"]["a.zip"]["versions"], [])  # all for UnBBayes 4: as before

    def test_a_screenshot_is_named_by_what_the_file_is(self):
        data = b"\x89PNG\r\n\x1a\n\x00\x00\x00\rIHDR" + (8).to_bytes(4, "big") + (5).to_bytes(4, "big")
        path = self.root / "plugin-pages/a.zip/screenshots/one.png"
        path.parent.mkdir()
        path.write_bytes(data)
        page = {"format": 1, "screenshots": [{"caption": {"en": "One", "pt": "Um"}, "file": {"en": "screenshots/one.png"}}]}
        self.write("plugin-pages/a.zip/page.json", json.dumps(page))
        self.assertEqual(self.make()["plugins"]["a.zip"]["screenshots"], [{"caption": {"en": "One", "pt": "Um"}, "file": {"en": {
            "size": len(data), "sha256": hashlib.sha256(data).hexdigest(), "width": 8, "height": 5}}}])
        page["screenshots"][0]["caption"]["pt"] = "x" * 61
        self.write("plugin-pages/a.zip/page.json", json.dumps(page))
        self.assertStops("caption.pt")

    def test_the_texts_keep_their_own_format(self):
        self.write("plugin-pages/a.zip/page.json", '{"format": 2, "name": {"en": "A", "pt": "A"}}')
        made = self.make()
        self.assertEqual((made["format"], made["plugins"]["a.zip"]["format"], made["plugins"]["b.zip"]["format"]), (1, 2, 1))

    def test_a_needed_version_that_is_not_published(self):
        for version in ("2.0.0", "3.1.0"):
            self.publish("a.zip", version, dist(("a.id", version, CORE5)))
        for least, match, there in (("2.0.0", "", True), ("3.0.0", "", True), ("2.5.0", ' match="greater-or-equal"', True),
                                    ("2.5.0", "", False), ("1.0.0", "", False), ("4.0.0", ' match="greater-or-equal"', False)):
            with self.subTest(least + match):
                self.found.pop("b.zip", None)
                self.publish("b.zip", "2.0.0", dist(
                    ("b.id", "2.0.0", CORE5 + f'<import plugin-id="a.id" plugin-version="{least}"{match}/>')))
                if there:
                    self.make()
                else:
                    self.assertStops("but the list has only 2.0.0, 3.1.0")

    def test_a_file_that_is_not_the_published_one(self):
        self.publish("a.zip", "2.0.0", dist(("a.id", "2.0.0", CORE5)))
        self.files = {url: data + b"x" for url, data in self.files.items()}
        self.assertStops("isn't the one that GitHub names")

    def test_one_version_with_two_contents(self):
        self.publish("a.zip", "2.0.0", dist(("a.id", "2.0.0", CORE5)))
        self.publish("a.zip", "2.0.0", dist(("a.id", "2.0.0", CORE5), ("a.more", "1", CORE5)), tag="t2")
        self.assertStops("different contents")

    def test_old_versions_with_two_contents_do_not_matter(self):
        self.publish("a.zip", "1.0.0", dist(("a.id", "1.0.0", CORE4)))
        self.publish("a.zip", "1.0.0", dist(("a.id", "1.0.0", "")), tag="t2")
        self.assertEqual(self.make()["plugins"]["a.zip"]["versions"], [])

    def test_releases_from_before_unbbayes_5_are_not_read(self):
        old, new, draft = ({"published_at": at} for at in ("2026-12-26T21:40:28Z", "2027-01-15T10:00:00Z", None))
        self.assertEqual(plugin_list.recent([old, new, draft]), [new])

    def test_what_a_zip_must_say(self):
        for part, plugin in (("no plug-in in the ZIP has this version", ("a.id", "1.0.0", CORE5)),
                             ("match='exact'", ("a.id", "2.0.0", CORE5 + '<import plugin-id="x" plugin-version="1" match="exact"/>')),
                             ("x is optional", ("a.id", "2.0.0", CORE5 + '<import plugin-id="x" optional="true"/>')),
                             ("neither in the list nor in UnBBayes", ("a.id", "2.0.0", CORE5 + '<import plugin-id="x"/>'))):
            with self.subTest(part):
                self.files, self.found = {}, {}
                self.publish("a.zip", "2.0.0", dist(plugin))
                self.assertStops(part)

    def test_a_plug_in_without_texts(self):
        (self.root / "plugin-pages/b.zip/page.json").unlink()
        self.assertStops("needs its texts first")

    def test_the_repository_s_own_parts(self):
        self.assertIn("unbbayes.io.NetIO", plugin_list.own_plugins(plugin_list.ROOT))


if __name__ == "__main__":
    unittest.main()
