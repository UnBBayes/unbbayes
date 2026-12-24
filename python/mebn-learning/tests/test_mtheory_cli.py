"""``mebn-learning export`` and ``query``: the command line they build for the Java side (#1756, slice 6)."""

import os
import stat
from pathlib import Path

import pytest

from mebn_learning import cli, mtheory


@pytest.fixture
def fake_java(tmp_path):
    """A 'java' that writes its arguments to a file and exits with the code in $FAKE_JAVA_EXIT."""
    log = tmp_path / "args.txt"
    script = tmp_path / "java"
    knows = " ".join(mtheory.NEW_OPTIONS)
    help_ = f'for a; do :; done\n[ "$a" = --help ] && echo "{knows}" && exit 0\n'
    script.write_text(f'#!/bin/sh\n{help_}printf "%s\\n" "$@" > "{log}"\nexit "${{FAKE_JAVA_EXIT:-0}}"\n')
    script.chmod(script.stat().st_mode | stat.S_IEXEC)
    return script, log


def test_the_java_command_is_headless_with_the_class_path_and_main_class():
    cmd = mtheory.java_command(["export", "a", "b"], classpath="x.jar:y.jar", java="/usr/bin/java")
    assert cmd == [
        "/usr/bin/java",
        "-Djava.awt.headless=true",
        "-cp",
        "x.jar:y.jar",
        mtheory.MAIN_CLASS,
        "export",
        "a",
        "b",
    ]


def test_a_missing_class_path_says_how_to_set_it(monkeypatch):
    monkeypatch.delenv(mtheory.CLASSPATH_ENV, raising=False)
    with pytest.raises(mtheory.JavaSideError, match="MEBN_LEARNING_CLASSPATH"):
        mtheory.java_command(["export"], java="/usr/bin/java")


def test_a_missing_java_says_so(monkeypatch):
    monkeypatch.setattr(mtheory.shutil, "which", lambda _: None)
    with pytest.raises(mtheory.JavaSideError, match="no 'java'"):
        mtheory.java_command(["export"], classpath="x.jar")


def test_export_passes_its_options_to_the_java_side(fake_java):
    java, log = fake_java
    code = cli.main(
        [
            "export",
            "t.json",
            "o.ubf",
            "--name",
            "N",
            "--report",
            "r.json",
            "--gate-as",
            "input_node",
            "--classpath",
            "cp",
            "--java",
            str(java),
        ]
    )
    assert code == 0
    got = log.read_text().split("\n")
    assert got[:6] == ["-Djava.awt.headless=true", "-cp", "cp", mtheory.MAIN_CLASS, "export", "t.json"]
    assert got[6:] == ["o.ubf", "--name", "N", "--report", "r.json", "--gate-as", "input_node", ""]


def test_query_repeats_node_and_entity_and_observe(fake_java):
    java, log = fake_java
    code = cli.main(
        [
            "query",
            "m.ubf",
            "f.json",
            "--node",
            "A0",
            "--entity",
            "e1",
            "--node",
            "A1",
            "--entity",
            "e2",
            "--observe",
            "A2,A3",
            "--out",
            "p.json",
            "--classpath",
            "cp",
            "--java",
            str(java),
        ]
    )
    assert code == 0
    got = log.read_text().split("\n")[4:]
    assert got == [
        "query",
        "m.ubf",
        "f.json",
        "--node",
        "A0",
        "--entity",
        "e1",
        "--node",
        "A1",
        "--entity",
        "e2",
        "--observe",
        "A2,A3",
        "--out",
        "p.json",
        "",
    ]


def test_the_java_exit_code_passes_through(fake_java, monkeypatch):
    java, _ = fake_java
    monkeypatch.setenv("FAKE_JAVA_EXIT", "2")
    assert cli.main(["export", "t.json", "o.ubf", "--classpath", "cp", "--java", str(java)]) == 2


def test_a_missing_class_path_is_exit_one_with_a_message_on_stderr(monkeypatch, capsys):
    monkeypatch.delenv(mtheory.CLASSPATH_ENV, raising=False)
    assert cli.main(["export", "t.json", "o.ubf", "--java", "/bin/true"]) == 1
    assert "MEBN_LEARNING_CLASSPATH" in capsys.readouterr().err


def test_query_needs_one_entity_for_every_node():
    with pytest.raises(ValueError, match="one --entity"):
        mtheory.query_args(Path("m"), Path("f"), ["A0", "A1"], ["e1"], Path("o"), None)


@pytest.mark.skipif(
    not os.environ.get(mtheory.CLASSPATH_ENV), reason="needs the Java class path (MEBN_LEARNING_CLASSPATH)"
)
def test_with_the_real_java_side_a_theory_is_exported(tmp_path):  # pragma: no cover - runs where the Java side is built
    theory = (
        Path(__file__).resolve().parents[3]
        / "modules/unbbayes.learning.mebn/src/test/resources/roundtrip/world-e/theory.json"
    )
    out = tmp_path / "e.ubf"
    assert cli.main(["export", str(theory), str(out), "--report", str(tmp_path / "r.json")]) == 0
    assert out.stat().st_size > 0


def test_export_with_the_data_folder_passes_its_labels_and_the_mapping(fake_java, tmp_path):
    java, log = fake_java
    (tmp_path / "labels.json").write_text("{}")
    argv = ["export", "t.json", "o.ubf", "--data", str(tmp_path), "--mapping", "m.json", "--classpath", "cp"]
    assert cli.main([*argv, "--java", str(java)]) == 0
    got = log.read_text().split("\n")
    assert got[6:] == ["o.ubf", "--labels", str(tmp_path / "labels.json"), "--mapping", "m.json", ""]


@pytest.mark.parametrize("option", [["--data", "d"], ["--mapping", "m.json"]])
def test_export_needs_the_data_folder_and_the_mapping_together(fake_java, capsys, option):
    java, log = fake_java
    assert cli.main(["export", "t.json", "o.ubf", *option, "--classpath", "cp", "--java", str(java)]) == 1
    assert "--data and --mapping go together" in capsys.readouterr().err
    assert not log.exists()


def test_export_says_when_the_data_folder_has_no_labels(fake_java, tmp_path, capsys):
    java, log = fake_java
    argv = ["export", "t.json", "o.ubf", "--data", str(tmp_path), "--mapping", "m.json", "--classpath", "cp"]
    assert cli.main([*argv, "--java", str(java)]) == 1
    assert "labels.json" in capsys.readouterr().err
    assert not log.exists()


def test_query_passes_the_mapping(fake_java):
    java, log = fake_java
    argv = ["query", "m.ubf", "f.json", "--node", "A", "--entity", "e", "--mapping", "m.json", "--out", "o.json"]
    assert cli.main([*argv, "--classpath", "cp", "--java", str(java)]) == 0
    assert log.read_text().split("\n")[-5:] == ["--mapping", "m.json", "--out", "o.json", ""]
