"""The preview plug-in zip of unbbayes.learning.mebn: layout, byte-for-byte reproducibility, and plugin.xml reading (#2714)."""

import argparse
import importlib.util
import zipfile
from pathlib import Path

import pytest

ROOT = Path(__file__).resolve().parents[3]
SCRIPT = Path(__file__).resolve().parents[1] / "bridge" / "build_plugin_zip.py"
spec = importlib.util.spec_from_file_location("build_plugin_zip", SCRIPT)
build_plugin_zip = importlib.util.module_from_spec(spec)
spec.loader.exec_module(build_plugin_zip)

PLUGIN_XML = ROOT / "modules" / "unbbayes.learning.mebn" / "plugins" / "unbbayes.learning.mebn" / "plugin.xml"


def test_the_committed_plugin_xml_names_its_version_and_one_code_library():
    version, library = build_plugin_zip.plugin_descriptor(PLUGIN_XML.read_text(encoding="utf-8"))
    assert version == "0.2.0"
    assert library.startswith("unbbayes.learning.mebn-") and library.endswith(".jar")


@pytest.mark.parametrize(
    "xml",
    [
        '<plugin id="other" version="1.0"><runtime><library id="a" path="a.jar" type="code"/></runtime></plugin>',
        '<plugin id="unbbayes.learning.mebn" version="1.0"><runtime></runtime></plugin>',
        (
            '<plugin id="unbbayes.learning.mebn" version="1.0"><runtime><library id="a" path="a.jar" type="code"/>'
            '<library id="b" path="b.jar" type="code"/></runtime></plugin>'
        ),
    ],
)
def test_a_descriptor_it_cannot_read_stops_the_build(xml):
    with pytest.raises(SystemExit):
        build_plugin_zip.plugin_descriptor(xml)


def test_the_zip_has_the_dist_xml_layout_and_the_same_files_give_the_same_bytes(tmp_path):
    files = {}
    for name, text in {"plugin.xml": "<plugin/>", "README.txt": "r", "RELEASE.txt": "n", "x-0.2.0.jar": "j"}.items():
        (tmp_path / name).write_text(text)
        files[name] = tmp_path / name
    one, two = tmp_path / "one.zip", tmp_path / "two.zip"
    build_plugin_zip.write_plugin_zip(one, "0.2.0", files)
    build_plugin_zip.write_plugin_zip(two, "0.2.0", files)
    assert one.read_bytes() == two.read_bytes()
    with zipfile.ZipFile(one) as zf:
        assert sorted(zf.namelist()) == [
            "unbbayes.learning.mebn-0.2.0/README.txt",
            "unbbayes.learning.mebn-0.2.0/RELEASE.txt",
            "unbbayes.learning.mebn-0.2.0/plugin.xml",
            "unbbayes.learning.mebn-0.2.0/x-0.2.0.jar",
        ]


def test_the_module_jar_is_reproducible_and_carries_its_version(tmp_path):
    classes = tmp_path / "classes"
    (classes / "a").mkdir(parents=True)
    (classes / "a" / "B.class").write_bytes(b"cafe")
    one, two = tmp_path / "one.jar", tmp_path / "two.jar"
    build_plugin_zip.write_module_jar(one, classes, "0.2.0")
    build_plugin_zip.write_module_jar(two, classes, "0.2.0")
    assert one.read_bytes() == two.read_bytes()
    with zipfile.ZipFile(one) as zf:
        assert zf.namelist()[0] == "META-INF/MANIFEST.MF"
        assert b"Implementation-Version: 0.2.0" in zf.read("META-INF/MANIFEST.MF")
        assert zf.read("a/B.class") == b"cafe"


def test_a_version_other_than_plugin_xml_s_stops_the_build_before_anything_is_fetched(tmp_path):
    args = argparse.Namespace(
        version="9.9.9", core_release="4.50.0", out=str(tmp_path), core_zip=None, mebn_zip=None, sums=None
    )
    with pytest.raises(SystemExit, match="not 9.9.9"):
        build_plugin_zip.build(args)
    assert not any(tmp_path.iterdir())
