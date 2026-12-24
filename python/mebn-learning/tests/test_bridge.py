"""The Java bridge jar: fetch with a checksum, keep in the cache, found by export and query (#2100). No network: releases are file: URLs."""

import hashlib
import tomllib
import zipfile
from pathlib import Path

import pytest

from mebn_learning import bridge, cli, mtheory

VERSION = "9.9.9"


@pytest.fixture
def cache(tmp_path, monkeypatch):
    monkeypatch.setenv(bridge.CACHE_ENV, str(tmp_path / "cache"))
    monkeypatch.delenv(mtheory.CLASSPATH_ENV, raising=False)
    monkeypatch.setattr(bridge, "package_version", lambda: VERSION)
    return tmp_path / "cache"


def make_release(root: Path, version: str = VERSION, digest: str | None = None) -> str:
    """A release folder `mebn-learning-v<version>/` under root with a tiny 'bridge jar' (it has the OWL file); returns the URL base."""
    d = root / f"mebn-learning-v{version}"
    d.mkdir(parents=True)
    jar = d / bridge.jar_name(version)
    with zipfile.ZipFile(jar, "w") as zf:
        zf.writestr(bridge.OWL, "<rdf/>")
        zf.writestr("unbbayes/learning/mebn/Main.class", b"x")
    real = hashlib.sha256(jar.read_bytes()).hexdigest()
    (d / (jar.name + ".sha256")).write_text(f"{digest or real}  {jar.name}\n")
    return root.as_uri()


def test_setup_java_downloads_checks_and_keeps_the_jar(tmp_path, cache):
    base = make_release(tmp_path / "releases")
    jar = bridge.setup_java(url_base=base)
    assert jar == cache / "bridge" / VERSION / bridge.jar_name(VERSION)
    assert jar.is_file()
    assert (jar.with_name(jar.name + ".sha256")).read_text().split()[0] == bridge.sha256_of(jar)
    home = jar.with_name(jar.name + ".home")
    assert (home / bridge.OWL).read_text() == "<rdf/>"
    assert (home / "plugins").is_dir()


def test_a_wrong_checksum_stores_nothing(tmp_path, cache):
    base = make_release(tmp_path / "releases", digest="0" * 64)
    with pytest.raises(bridge.BridgeError, match="sha256"):
        bridge.setup_java(url_base=base)
    assert not (cache / "bridge" / VERSION / bridge.jar_name(VERSION)).exists()


def test_a_release_without_a_jar_says_to_build_it(tmp_path, cache):
    (tmp_path / "releases").mkdir()
    with pytest.raises(bridge.BridgeError):
        bridge.setup_java(url_base=(tmp_path / "releases").as_uri())


def test_a_cached_jar_is_not_fetched_again_unless_forced(tmp_path, cache):
    base = make_release(tmp_path / "releases")
    jar = bridge.setup_java(url_base=base)
    before = jar.stat().st_mtime_ns
    assert bridge.setup_java(url_base="file:///nowhere") == jar  # no network needed
    assert jar.stat().st_mtime_ns == before
    bridge.setup_java(url_base=base, force=True)
    assert jar.stat().st_mtime_ns != before  # fetched and replaced again


def test_a_damaged_cached_jar_is_caught_before_java_runs(tmp_path, cache):
    base = make_release(tmp_path / "releases")
    jar = bridge.setup_java(url_base=base)
    jar.write_bytes(jar.read_bytes()[:-5])  # a truncated copy
    with pytest.raises(bridge.BridgeError, match="setup-java --force"):
        bridge.setup_java(url_base=base)
    with pytest.raises(bridge.BridgeError, match="setup-java --force"):
        bridge.classpath_for(jar)
    assert bridge.setup_java(url_base=base, force=True) == jar  # and --force repairs it
    bridge.classpath_for(jar)


def test_the_home_folder_is_written_without_part_files(tmp_path, cache):
    jar = bridge.setup_java(url_base=make_release(tmp_path / "releases"))
    home = jar.with_name(jar.name + ".home")
    assert [p.name for p in (home / "pr-owl").iterdir()] == ["pr-owl1-base.owl"]


def test_export_and_query_use_the_cached_bridge_jar(tmp_path, cache):
    base = make_release(tmp_path / "releases")
    jar = bridge.setup_java(url_base=base)
    cmd = mtheory.java_command(["export", "a", "b"], java="/usr/bin/java")
    home = jar.with_name(jar.name + ".home")
    assert cmd[:3] == ["/usr/bin/java", "-Djava.awt.headless=true", f"-Dunbbayes.home={home}"]
    assert cmd[cmd.index("-cp") + 1].split(bridge.os.pathsep) == [
        str(home),
        str(jar),
    ]  # the home first: its OWL is a real file


def test_an_explicit_class_path_wins_over_the_cache(tmp_path, cache):
    bridge.setup_java(url_base=make_release(tmp_path / "releases"))
    cmd = mtheory.java_command(["export"], classpath="x.jar", java="/usr/bin/java")
    assert cmd[cmd.index("-cp") + 1] == "x.jar"
    assert not any(a.startswith("-Dunbbayes.home") for a in cmd)


def test_without_any_class_path_the_error_names_setup_java(cache):
    with pytest.raises(mtheory.JavaSideError, match="setup-java"):
        mtheory.java_command(["export"], java="/usr/bin/java")


def test_the_setup_java_command_reports_the_jar(tmp_path, cache, capsys):
    base = make_release(tmp_path / "releases")
    assert cli.main(["setup-java", "--url-base", base]) == 0
    assert "bridge jar ready" in capsys.readouterr().out
    assert cli.main(["setup-java", "--url-base", "file:///nowhere", "--version", "1.2.3"]) == 1


def test_a_given_fingerprint_decides_and_not_the_one_beside_the_jar(tmp_path, cache):
    """#3017: the file beside the jar comes from the same place as the jar, so it can't vouch for it."""
    base = make_release(tmp_path / "releases")
    published = tmp_path / "releases" / f"mebn-learning-v{VERSION}" / bridge.jar_name(VERSION)
    good = bridge.sha256_of(published)
    with pytest.raises(bridge.WrongFileError):
        bridge.setup_java(url_base=base, sha256="0" * 64)
    assert not bridge.cached_jar().exists()
    (published.parent / (published.name + ".sha256")).unlink()
    jar = bridge.setup_java(url_base=base, sha256=good.upper())
    assert bridge.sha256_of(jar) == good
    bridge.classpath_for(jar)


def test_a_given_fingerprint_also_checks_the_cached_jar(tmp_path, cache):
    base = make_release(tmp_path / "releases")
    jar = bridge.setup_java(url_base=base)
    good = bridge.sha256_of(jar)
    assert bridge.setup_java(url_base="file:///nowhere", sha256=good) == jar  # the right one is kept, with no network
    jar.write_bytes(b"another jar")
    jar.with_name(jar.name + ".sha256").write_text(f"{bridge.sha256_of(jar)}  {jar.name}\n")  # it vouches for itself
    assert bridge.setup_java(url_base=base) == jar  # so nobody notices without the fingerprint
    assert jar.read_bytes() == b"another jar"
    with pytest.raises(bridge.FetchError):
        bridge.setup_java(url_base="file:///nowhere", sha256=good)
    assert not jar.exists()  # the wrong one is gone, though the download failed
    jar.write_bytes(b"another jar")
    assert bridge.sha256_of(bridge.setup_java(url_base=base, sha256=good)) == good


def test_the_command_says_what_is_missing_and_how_it_failed(tmp_path, cache, capsys, monkeypatch):
    """The plug-in's window reads this line and these exit codes."""
    base = make_release(tmp_path / "releases")
    assert cli.main(["setup-java", "--check"]) == 1
    assert capsys.readouterr().out == f"missing: {bridge.cached_jar()}\n"
    assert not cache.exists()
    assert cli.main(["setup-java", "--url-base", base, "--sha256", "0" * 64]) == 3
    assert cli.main(["setup-java", "--url-base", "file:///nowhere", "--sha256", "0" * 64]) == 4
    monkeypatch.setenv(bridge.CACHE_ENV, str(tmp_path / "file" / "cache"))
    (tmp_path / "file").touch()
    published = tmp_path / "releases" / f"mebn-learning-v{VERSION}" / bridge.jar_name(VERSION)
    assert (
        cli.main(["setup-java", "--url-base", base, "--sha256", bridge.sha256_of(published)]) == 5
    )  # not a failed download (#3252)
    assert str(tmp_path / "file" / "cache") in capsys.readouterr().err
    monkeypatch.setenv(bridge.CACHE_ENV, str(cache))
    assert cli.main(["setup-java", "--url-base", base]) == 0
    capsys.readouterr()
    assert cli.main(["setup-java", "--check"]) == 0
    assert capsys.readouterr().out.startswith("ready: ")
    bridge.cached_jar().unlink()
    monkeypatch.setenv(mtheory.CLASSPATH_ENV, "classes")
    assert cli.main(["setup-java", "--check"]) == 0


def test_the_program_says_the_version_of_its_package(capsys):
    """#3252: the plug-in's window compares what --version prints with the version of the wheel, which comes from pyproject.toml."""
    package = tomllib.loads((Path(__file__).parents[1] / "pyproject.toml").read_text(encoding="utf-8"))["project"][
        "version"
    ]
    with pytest.raises(SystemExit):
        cli.main(["--version"])
    assert capsys.readouterr().out == f"mebn-learning {package}\n"
