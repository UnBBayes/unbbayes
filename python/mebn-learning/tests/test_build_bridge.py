"""The merged bridge jar keeps every library's licence and notice files, and UnBBayes' own licence (#2100)."""

import importlib.util
import zipfile
from pathlib import Path

import pytest

SCRIPT = Path(__file__).resolve().parents[1] / "bridge" / "build_bridge.py"
spec = importlib.util.spec_from_file_location("build_bridge", SCRIPT)
build_bridge = importlib.util.module_from_spec(spec)
spec.loader.exec_module(build_bridge)


def dep(path: Path, files: dict) -> Path:
    with zipfile.ZipFile(path, "w") as zf:
        for name, text in files.items():
            zf.writestr(name, text)
    return path


def test_every_jars_licence_and_notice_survive_a_name_clash(tmp_path):
    classes = tmp_path / "classes"
    classes.mkdir()
    (classes / "A.class").write_bytes(b"x")
    lic = tmp_path / "LICENSE.txt"
    lic.write_text("UnBBayes licence")
    one = dep(tmp_path / "one-1.0.jar", {"META-INF/LICENSE": "one", "META-INF/NOTICE": "nOne", "a/X": "1"})
    two = dep(tmp_path / "two-2.0.jar", {"META-INF/LICENSE": "two", "META-INF/NOTICE": "nTwo", "a/Y": "2"})
    jar = tmp_path / "out.jar"
    build_bridge.write_jar(jar, classes, [one, two], {"LICENSE.txt": lic})
    with zipfile.ZipFile(jar) as zf:
        names = set(zf.namelist())
        assert zf.read("LICENSE.txt") == b"UnBBayes licence"
        assert zf.read("META-INF/licenses/one-1.0/LICENSE") == b"one"
        assert zf.read("META-INF/licenses/two-2.0/LICENSE") == b"two"
        assert zf.read("META-INF/licenses/two-2.0/NOTICE") == b"nTwo"
        readme = zf.read("META-INF/licenses/README.txt").decode()
    for listed in ("LICENSE.txt", "one-1.0/LICENSE", "one-1.0/NOTICE", "two-2.0/LICENSE", "two-2.0/NOTICE"):
        assert listed in readme
    assert {"a/X", "a/Y"} <= names
    assert build_bridge.missing_licences(jar, [one, two]) == []


def test_the_check_names_a_missing_licence(tmp_path):
    classes = tmp_path / "classes"
    classes.mkdir()
    one = dep(tmp_path / "one-1.0.jar", {"META-INF/LICENSE": "one"})
    jar = tmp_path / "out.jar"
    build_bridge.write_jar(jar, classes, [one])  # no UnBBayes licence given
    assert build_bridge.missing_licences(jar, [one]) == ["LICENSE.txt"]


@pytest.mark.parametrize(
    "entry", ["META-INF/LICENSE", "META-INF/LICENSE.txt", "META-INF/NOTICE.md", "META-INF/notice.txt"]
)
def test_what_counts_as_a_notice(entry):
    assert build_bridge.is_notice(entry)


@pytest.mark.parametrize(
    "entry", ["META-INF/MANIFEST.MF", "META-INF/licenses/x/LICENSE", "a/LICENSE", "META-INF/services/X"]
)
def test_what_does_not(entry):
    assert not build_bridge.is_notice(entry)
