"""The preview plug-in zip of unbbayes.learning.mebn: layout, byte-for-byte reproducibility, and plugin.xml reading (#2714)."""

import argparse
import importlib.util
import os
import re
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
    assert version == "0.5.0"
    assert library.startswith("unbbayes.learning.mebn-") and library.endswith(".jar")


def test_a_release_page_names_the_files_of_its_own_version():
    """The line for a terminal has the address of the release's wheel, with the version in it twice (#2852)."""
    pages = sorted((ROOT / "python" / "mebn-learning" / "docs").glob("release-*.md"))
    named = {
        p.stem.removeprefix("release-"): re.findall(
            r"releases/download/mebn-learning-v([^/\s]+)/mebn_learning-(.+?)-py3", p.read_text(encoding="utf-8")
        )
        for p in pages
    }
    assert named["0.3.0"]
    for version, files in named.items():
        assert set(files) <= {(version, version)}, version


def _is_release_run(env) -> bool:
    """Whether CI checks a mebn-learning release: a pull request into its release branch, a push to that branch, or its
    tag (#2938). Only the target counts. A merge-back branch is named ``release/...`` too but goes into main, and other
    products' release branches carry this module between its own releases; ``-SNAPSHOT`` is right in both."""
    target = env.get("GITHUB_BASE_REF") or env.get("GITHUB_REF_NAME") or ""
    return target.startswith(("release/mebn-learning-", "mebn-learning-v"))


@pytest.mark.parametrize(
    ("env", "release"),
    [
        ({"GITHUB_BASE_REF": "release/mebn-learning-0.3.0", "GITHUB_REF_NAME": "9/merge"}, True),
        ({"GITHUB_BASE_REF": "", "GITHUB_REF_NAME": "release/mebn-learning-0.3.0"}, True),
        ({"GITHUB_BASE_REF": "", "GITHUB_REF_NAME": "mebn-learning-v0.3.0"}, True),
        ({}, False),  # a local run
        ({"GITHUB_BASE_REF": "", "GITHUB_REF_NAME": "main"}, False),
        ({"GITHUB_BASE_REF": "main", "GITHUB_HEAD_REF": "mebn-learning/2938-snapshot"}, False),
        ({"GITHUB_BASE_REF": "main", "GITHUB_HEAD_REF": "release/mebn-learning-0.3.0-back-merge"}, False),
        ({"GITHUB_BASE_REF": "release/web-1.1.0", "GITHUB_REF_NAME": "9/merge"}, False),
    ],
)
def test_only_a_mebn_learning_release_branch_or_tag_is_a_release_run(env, release):
    assert _is_release_run(env) is release


def _check_no_snapshot(version, env):
    if _is_release_run(env):
        assert "SNAPSHOT" not in version, f"{version}: a release needs tools/release/set_versions.py without --suffix"


def test_a_snapshot_version_fails_on_a_release_run_only():
    _check_no_snapshot("0.3.0-SNAPSHOT", {"GITHUB_BASE_REF": "main"})
    _check_no_snapshot("0.3.0", {"GITHUB_REF_NAME": "mebn-learning-v0.3.0"})
    for env in ({"GITHUB_BASE_REF": "release/mebn-learning-0.3.0"}, {"GITHUB_REF_NAME": "mebn-learning-v0.3.0"}):
        with pytest.raises(AssertionError, match="SNAPSHOT"):
            _check_no_snapshot("0.3.0-SNAPSHOT", env)


def test_the_plugin_adds_one_menu_item():
    """#3024: the window took the place of the dialog of 0.2.0, whose module had a menu item of its own."""
    assert re.findall(r'point-id="Module" id="(\w+)"', PLUGIN_XML.read_text(encoding="utf-8")) == ["MebnLearningWindow"]


def test_the_committed_pom_and_plugin_xml_name_the_same_jar():
    """#1761: the module's version (set by tools/release/set_versions.py) names the code library, with no -SNAPSHOT in a
    release; main carries the next development version, with it (#2938)."""
    pom = (PLUGIN_XML.parents[2] / "pom.xml").read_text(encoding="utf-8")
    version = build_plugin_zip.pom_version(pom)
    plugin_version, library = build_plugin_zip.plugin_descriptor(PLUGIN_XML.read_text(encoding="utf-8"))
    _check_no_snapshot(version, os.environ)
    assert plugin_version == version.removesuffix("-SNAPSHOT")  # as set_versions.py writes it for every plug-in
    assert library == f"unbbayes.learning.mebn-{version}.jar"


def _zip(path, names):
    with zipfile.ZipFile(path, "w") as zf:
        for n in names:
            zf.writestr(n, b"x")
    return path


def test_a_release_zip_with_exactly_its_jar_passes(tmp_path):
    z = _zip(
        tmp_path / "a.zip",
        ["unbbayes.learning.mebn-0.2.0/plugin.xml", "unbbayes.learning.mebn-0.2.0/unbbayes.learning.mebn-0.2.0.jar"],
    )
    build_plugin_zip.check_release_zip(z, "0.2.0")


@pytest.mark.parametrize(
    "jars",
    [
        ["unbbayes.learning.mebn-0.2.0/unbbayes.learning.mebn-0.2.0-SNAPSHOT.jar"],
        [
            "unbbayes.learning.mebn-0.2.0/unbbayes.learning.mebn-0.2.0.jar",
            "unbbayes.learning.mebn-0.2.0/lib/dep-1.0-SNAPSHOT.jar",
        ],
        ["unbbayes.learning.mebn-0.2.0/unbbayes.learning.mebn-0.1.0.jar"],
        [],
        [
            "unbbayes.learning.mebn-0.2.0/unbbayes.learning.mebn-0.2.0.jar",
            "unbbayes.learning.mebn-0.2.0/unbbayes.learning.mebn-0.1.0.jar",
        ],
    ],
)
def test_a_release_zip_refuses_a_snapshot_or_a_jar_not_of_the_pom_version(tmp_path, jars):
    z = _zip(tmp_path / "a.zip", ["unbbayes.learning.mebn-0.2.0/plugin.xml", *jars])
    with pytest.raises(SystemExit):
        build_plugin_zip.check_release_zip(z, "0.2.0")


def test_the_pom_version_is_the_module_s_not_the_parent_s():
    pom = (
        "<project><parent><artifactId>unbbayes.modules</artifactId><version>4.51.0-SNAPSHOT</version></parent>"
        "<artifactId>unbbayes.learning.mebn</artifactId><name>x</name><version>0.2.0</version></project>"
    )
    assert build_plugin_zip.pom_version(pom) == "0.2.0"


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
        version="9.9.9",
        core_release="4.50.0",
        out=str(tmp_path),
        core_zip=None,
        mebn_zip=None,
        sums=None,
        program=None,
        bridge=None,
    )
    with pytest.raises(SystemExit, match="not 9.9.9"):
        build_plugin_zip.build(args)
    assert not any(tmp_path.iterdir())


def test_the_plugin_gets_the_addresses_and_fingerprints_of_the_release_s_files(tmp_path):
    """#3017: LearningWindowTest reads the same lines with ProgramFile."""
    wheel = tmp_path / "mebn_learning-0.3.0-py3-none-any.whl"
    wheel.write_bytes(b"wheel")
    jar = tmp_path / "mebn-learning-bridge-0.3.0.jar"
    jar.write_bytes(b"jar")
    assert build_plugin_zip.program_properties(wheel, jar, "0.3.0") == (
        "version=0.3.0\n"
        "url=https://github.com/UnBBayes/unbbayes/releases/download/mebn-learning-v0.3.0/mebn_learning-0.3.0-py3-none-any.whl\n"
        "sha256=ba59926159d2aa256eb8739b8da7e2b574b960e1202c6d624cbe981cef996c91\n"
        "java.url=https://github.com/UnBBayes/unbbayes/releases/download/mebn-learning-v0.3.0/mebn-learning-bridge-0.3.0.jar\n"
        "java.sha256=0163f1eea7894350060624d315234d40c508ab251ba121714e234503045faadd\n"
    )
    with pytest.raises(SystemExit, match="not the Java part"):
        build_plugin_zip.program_properties(wheel, tmp_path / "mebn-learning-bridge-0.2.0.jar", "0.3.0")
    with pytest.raises(SystemExit, match="not the program of the release 0.4.0"):
        build_plugin_zip.program_properties(wheel, jar, "0.4.0")
    with pytest.raises(SystemExit, match="not a mebn-learning wheel"):
        build_plugin_zip.program_properties(tmp_path / "other-0.3.0-py3-none-any.whl", jar, None)


def test_the_plugin_is_compiled_against_the_oldest_mebn_it_accepts():
    """#2712: the bridge jar bundles a newer MEBN, so the two versions are apart, and plugin.xml's minimum is the one compiled against."""
    minimum = re.search(
        r'plugin-id="unbbayes.prs.mebn" plugin-version="([^"]+)" match="greater-or-equal"',
        PLUGIN_XML.read_text(encoding="utf-8"),
    )
    assert minimum is not None and minimum.group(1) == build_plugin_zip.MEBN_MINIMUM_VERSION
    assert build_plugin_zip.build_bridge.MEBN_PLUGIN_VERSION == "1.25.0"


def test_a_release_is_not_built_from_a_snapshot_pom(tmp_path, monkeypatch):
    """The committed pom may say -SNAPSHOT; a build with the release's version stops before it downloads anything."""
    module = tmp_path / "modules" / build_plugin_zip.PLUGIN_ID
    plugin_dir = module / "plugins" / build_plugin_zip.PLUGIN_ID
    plugin_dir.mkdir(parents=True)
    (plugin_dir / "plugin.xml").write_text(PLUGIN_XML.read_text(encoding="utf-8"), encoding="utf-8")
    version, _ = build_plugin_zip.plugin_descriptor(PLUGIN_XML.read_text(encoding="utf-8"))
    (module / "pom.xml").write_text(
        f"<project><artifactId>{build_plugin_zip.PLUGIN_ID}</artifactId><version>{version}-SNAPSHOT</version></project>",
        encoding="utf-8",
    )
    monkeypatch.setattr(build_plugin_zip, "HERE", tmp_path / "python" / "mebn-learning" / "bridge")
    with pytest.raises(SystemExit, match="set_versions.py"):
        build_plugin_zip.build(argparse.Namespace(version=version, core_release="4.50.0", out=str(tmp_path / "out")))


def snapshot_args(**given):
    names = ("core_zip", "mebn_zip", "sums", "mebn_sums", "version")
    return argparse.Namespace(**{**dict.fromkeys(names), "core_release": "5.0.0-SNAPSHOT", **given})


def test_a_snapshot_core_comes_from_this_commit_and_nothing_is_fetched(tmp_path, monkeypatch):
    """#1438: while the pin is a SNAPSHOT, the check takes the ZIPs just built, and its output says so."""
    bridge = build_plugin_zip.build_bridge
    monkeypatch.setattr(bridge, "fetch", lambda *a: pytest.fail("fetched something"))
    core, mebn = tmp_path / "unbbayes-5.0.0-SNAPSHOT-dist.zip", tmp_path / "unbbayes.prs.mebn-1.27.0-SNAPSHOT-dist.zip"
    got = bridge.core_and_mebn(snapshot_args(core_zip=str(core), mebn_zip=str(mebn)), "1.25.0", tmp_path)
    assert got[:2] == (core, mebn)
    assert "NOT FOR A RELEASE" in got[2] and core.name in got[2] and mebn.name in got[2]
    for given in ({}, {"core_zip": str(core)}, {"mebn_zip": str(mebn)}):
        with pytest.raises(SystemExit, match="is not released: give --core-zip and --mebn-zip"):
            bridge.core_and_mebn(snapshot_args(**given), "1.25.0", tmp_path)


def test_a_released_core_is_still_checked_against_its_release(tmp_path):
    """The same ZIPs under a release's number: their SHA-256 has to be the release's."""
    bridge = build_plugin_zip.build_bridge
    core, mebn = tmp_path / "unbbayes-4.50.0.zip", tmp_path / "unbbayes.prs.mebn-1.25.0-dist.zip"
    core.write_bytes(b"core")
    mebn.write_bytes(b"mebn")
    sums, mebn_sums = tmp_path / "sums", tmp_path / "mebn-sums"
    sums.write_text(f"{bridge.sha256(core)}  {core.name}\n")
    mebn_sums.write_text(f"{bridge.sha256(mebn)}  {mebn.name}\n")
    given = {"core_zip": str(core), "mebn_zip": str(mebn), "sums": str(sums), "mebn_sums": str(mebn_sums)}
    args = snapshot_args(core_release="4.50.0", **given)
    assert bridge.core_and_mebn(args, "1.25.0", tmp_path) == (core, mebn, "core 4.50.0, mebn 1.25.0")
    core.write_bytes(b"another core")
    with pytest.raises(SystemExit, match="is not the release's"):
        bridge.core_and_mebn(args, "1.25.0", tmp_path)


def test_a_release_is_not_built_on_a_snapshot_core(tmp_path, monkeypatch):
    version, _ = build_plugin_zip.plugin_descriptor(PLUGIN_XML.read_text(encoding="utf-8"))
    monkeypatch.setattr(build_plugin_zip, "pom_version", lambda xml: version)
    with pytest.raises(SystemExit, match="not on 5.0.0-SNAPSHOT"):
        build_plugin_zip.build(snapshot_args(version=version, core_zip="a", mebn_zip="b", out=str(tmp_path / "out")))
