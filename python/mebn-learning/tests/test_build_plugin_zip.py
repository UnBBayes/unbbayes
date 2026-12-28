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
        core_release="4.53.0",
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
    assert build_plugin_zip.build_bridge.MEBN_PLUGIN_VERSION == "1.26.0"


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
        build_plugin_zip.build(argparse.Namespace(version=version, core_release="4.53.0", out=str(tmp_path / "out")))


bridge = build_plugin_zip.build_bridge


@pytest.fixture(autouse=True)
def no_tag(monkeypatch):
    """This file runs in CI on a tag too; a test that needs the tag sets it."""
    monkeypatch.delenv("GITHUB_REF_TYPE", raising=False)
    monkeypatch.delenv("GITHUB_REF", raising=False)


def args_for(core_release, **given):
    names = ("core_zip", "mebn_zip", "mebn_from_commit", "sums", "mebn_sums", "version")
    return argparse.Namespace(**{**dict.fromkeys(names), "core_release": core_release, **given})


def _mebn(path, core):
    """A MEBN plug-in ZIP made for that core, with the other descriptors that the real one has."""
    named = (
        '<plugin id="unbbayes.prs.mebn"><requires><import plugin-id="unbbayes.util.extension.core" plugin-version="{}"'
        ' match="compatible"/></requires></plugin>'
    )
    with zipfile.ZipFile(path, "w") as zf:
        zf.writestr("unbbayes.io.mebn.UbfIO/plugin.xml", named.format("1.0.0"))
        zf.writestr(
            "unbbayes.prs.mebn-x/plugin.xml", named.format(core) if core else '<plugin id="unbbayes.prs.mebn"/>'
        )
    return path


@pytest.fixture
def released(tmp_path, monkeypatch):
    """Releases to fetch from: MEBN 1.25.0 made for core 4.49.0, 2.0.0 made for 5.0.0, and the cores 4.50.0 and 5.0.0-rc1."""
    files = {
        "mebn-v1.25.0": _mebn(tmp_path / "unbbayes.prs.mebn-1.25.0-dist.zip", "4.49.0"),
        "mebn-v2.0.0": _mebn(tmp_path / "unbbayes.prs.mebn-2.0.0-dist.zip", "5.0.0"),
        "v4.50.0": _zip(tmp_path / "unbbayes-4.50.0.zip", ["a"]),
        "v5.0.0-rc1": _zip(tmp_path / "unbbayes-5.0.0-rc1.zip", ["b"]),
    }

    def fetch(url, dest):
        tag, name = url.split("/releases/download/")[1].split("/")
        if name == "SHA256SUMS.txt":
            dest.write_text(f"{bridge.sha256(files[tag])}  {files[tag].name}\n")
        else:
            assert name == files[tag].name
            dest.write_bytes(files[tag].read_bytes())

    monkeypatch.setattr(bridge, "fetch", fetch)
    work = tmp_path / "work"
    work.mkdir()
    return work


def test_a_snapshot_core_comes_from_this_commit_and_nothing_is_fetched(tmp_path, monkeypatch):
    """#1438: while the pin is a SNAPSHOT, the check takes the ZIPs just built, and its output says so."""
    monkeypatch.setattr(bridge, "fetch", lambda *a: pytest.fail("fetched something"))
    core, mebn = tmp_path / "unbbayes-5.0.0-SNAPSHOT-dist.zip", tmp_path / "unbbayes.prs.mebn-1.27.0-SNAPSHOT-dist.zip"
    pin = "5.0.0-SNAPSHOT"
    assert bridge.which_mebn(args_for(pin), ["1.25.0"], tmp_path)[0] == "commit"
    got = bridge.core_and_mebn(args_for(pin, core_zip=str(core), mebn_from_commit=str(mebn)), "1.25.0", tmp_path)
    assert got[:2] == (core, mebn)
    assert "NOT FOR A RELEASE" in got[2] and core.name in got[2] and mebn.name in got[2]
    for given in ({}, {"core_zip": str(core)}, {"mebn_from_commit": str(mebn)}):
        with pytest.raises(SystemExit, match="is not released: give --core-zip and --mebn-from-commit"):
            bridge.core_and_mebn(args_for(pin, **given), "1.25.0", tmp_path)


def test_a_released_core_is_still_checked_against_its_release(tmp_path):
    """The same ZIPs under a release's number: their SHA-256 has to be the release's."""
    core, mebn = tmp_path / "unbbayes-4.50.0.zip", _mebn(tmp_path / "unbbayes.prs.mebn-1.25.0-dist.zip", "4.49.0")
    core.write_bytes(b"core")
    sums, mebn_sums = tmp_path / "sums", tmp_path / "mebn-sums"
    sums.write_text(f"{bridge.sha256(core)}  {core.name}\n")
    mebn_sums.write_text(f"{bridge.sha256(mebn)}  {mebn.name}\n")
    given = {"core_zip": str(core), "mebn_zip": str(mebn), "sums": str(sums), "mebn_sums": str(mebn_sums)}
    args = args_for("4.50.0", **given)
    assert bridge.core_and_mebn(args, "1.25.0", tmp_path) == (core, mebn, "core 4.50.0, mebn 1.25.0")
    core.write_bytes(b"another core")
    with pytest.raises(SystemExit, match="is not the release's"):
        bridge.core_and_mebn(args, "1.25.0", tmp_path)


@pytest.mark.parametrize(
    ("core", "versions", "take"),
    [
        ("4.50.0", ["1.25.0"], "release"),
        ("5.0.0-rc1", ["1.25.0"], "commit"),
        ("5.0.0", ["1.25.0"], "commit"),
        ("5.0.0", ["1.25.0", "2.0.0"], "commit"),  # the plug-in's minimum is still the old one
        ("5.0.0", ["2.0.0"], "release"),  # over by itself
        ("5.3.1", ["2.0.0"], "release"),
        ("4.55.0", ["2.0.0"], "commit"),  # another major version, not only an older one
    ],
)
def test_the_check_takes_the_commit_s_mebn_while_the_released_one_is_for_another_major_version(
    released, core, versions, take
):
    answer, why = bridge.which_mebn(args_for(core), versions, released)
    assert answer == take
    assert (core in why and "is made for UnBBayes" in why) if take == "commit" else versions[0] in why


@pytest.mark.parametrize("tag", [{"GITHUB_REF_TYPE": "tag"}, {"GITHUB_REF": "refs/tags/mebn-learning-v0.5.0"}])
def test_on_a_tag_only_a_released_mebn_will_do(released, monkeypatch, tag):
    for name, value in tag.items():
        monkeypatch.setenv(name, value)
    assert bridge.which_mebn(args_for("5.0.0"), ["2.0.0"], released)[0] == "release"
    with pytest.raises(SystemExit, match=r"MEBN 1\.25\.0 is made for UnBBayes 4 .*released MEBN made for UnBBayes 5"):
        bridge.which_mebn(args_for("5.0.0"), ["1.25.0"], released)
    with pytest.raises(SystemExit, match="5.0.0-SNAPSHOT is not released"):
        bridge.which_mebn(args_for("5.0.0-SNAPSHOT"), ["1.25.0"], released)
    for pin in ("5.0.0-rc1", "5.0.0-SNAPSHOT"):
        with pytest.raises(SystemExit, match="built from its own commit"):
            bridge.core_and_mebn(args_for(pin, core_zip="core.zip", mebn_from_commit="mebn.zip"), "1.25.0", released)


def test_a_released_core_with_the_commit_s_mebn(released):
    """The pull request that sets the pins to 5.0.0-rc1: the core is the release's, checked, and only MEBN is this commit's."""
    core, mebn, used = bridge.core_and_mebn(args_for("5.0.0-rc1", mebn_from_commit="new/mebn.zip"), "1.25.0", released)
    assert (core.name, mebn) == ("unbbayes-5.0.0-rc1.zip", Path("new/mebn.zip"))
    assert used == "NOT FOR A RELEASE: core 5.0.0-rc1, mebn mebn.zip of this commit"
    with pytest.raises(
        SystemExit, match="is made for UnBBayes 4 .*--mebn-from-commit"
    ):  # not a load check that fails later
        bridge.core_and_mebn(args_for("5.0.0-rc1"), "1.25.0", released)


def test_a_mebn_that_does_not_name_its_core_stops_the_check(tmp_path):
    with pytest.raises(SystemExit, match="doesn't say which core"):
        bridge.core_that_mebn_is_made_for(_mebn(tmp_path / "m.zip", None))


def test_a_release_is_not_built_with_the_commit_s_mebn(tmp_path, monkeypatch):
    version, _ = build_plugin_zip.plugin_descriptor(PLUGIN_XML.read_text(encoding="utf-8"))
    monkeypatch.setattr(build_plugin_zip, "pom_version", lambda xml: version)
    with pytest.raises(SystemExit, match="not --mebn-from-commit"):
        build_plugin_zip.build(args_for("4.50.0", version=version, mebn_from_commit="b", out=str(tmp_path / "out")))


def test_a_release_is_not_built_on_a_snapshot_core(tmp_path, monkeypatch):
    version, _ = build_plugin_zip.plugin_descriptor(PLUGIN_XML.read_text(encoding="utf-8"))
    monkeypatch.setattr(build_plugin_zip, "pom_version", lambda xml: version)
    with pytest.raises(SystemExit, match="not on 5.0.0-SNAPSHOT"):
        build_plugin_zip.build(
            args_for("5.0.0-SNAPSHOT", version=version, core_zip="a", mebn_from_commit="b", out=str(tmp_path / "out"))
        )
