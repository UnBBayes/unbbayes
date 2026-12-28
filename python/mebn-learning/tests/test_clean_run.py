"""A confirmation command is clean only when nothing unexpected is on its error stream (#1945)."""

import json
import subprocess
import sys
from pathlib import Path

import pytest

from mebn_learning import clean_run

DIVIDES = "import numpy as np\nprint('a result')\nnp.log(np.zeros(2))\n"
WHERE = "https://github.com/UnBBayes/unbbayes/issues/1779#issuecomment-7722426586"


@pytest.fixture
def repo(tmp_path):
    """A clean checkout with a program that warns, as the first h6c-confirm did."""
    top = tmp_path / "checkout"
    top.mkdir()
    (top / "divides.py").write_text(DIVIDES)
    for args in (["init", "-q"], ["add", "."], ["commit", "-q", "-m", "x"]):
        subprocess.run(
            [
                "git",
                "-C",
                str(top),
                "-c",
                "user.name=t",
                "-c",
                "user.email=t@example.org",
                "-c",
                "commit.gpgsign=false",
                *args,
            ],
            check=True,
        )
    return top


def _run(repo, code, *options, args=()):
    command = [sys.executable, *(["-c", code] if isinstance(code, str) else [str(code)]), *args]
    return clean_run.main([*options, "--facts", str(repo.parent / "out/run-facts.txt"), "--", *command], repo)


def _facts(repo, clean=True):
    good, bad = repo.parent / "out/run-facts.txt", repo.parent / "out/run-facts.not-clean.txt"
    assert good.exists() == clean and bad.exists() != clean
    return (good if clean else bad).read_text(encoding="utf-8")


def _allow(repo, *lines):
    path = repo.parent / "allowance.json"
    path.write_text(json.dumps([{"line": x, "ruled_by": "research lead", "where": WHERE} for x in lines]))
    return "--allow", str(path)


def _warning(repo, capfd):
    """The two lines that the program writes, as the facts have them."""
    assert _run(repo, repo / "divides.py") == clean_run.NOT_CLEAN
    text = _facts(repo, clean=False)
    (repo.parent / "out/run-facts.not-clean.txt").unlink()
    capfd.readouterr()
    return [x[4:] for x in text.split("\n") if x.startswith("  | ")]


def test_a_run_that_says_nothing_is_clean(repo, capfd):
    assert _run(repo, "print('a result')") == 0
    assert capfd.readouterr() == ("a result\n", "")
    text = _facts(repo)
    head = subprocess.run(
        ["git", "-C", str(repo), "rev-parse", "HEAD"], check=True, capture_output=True, text=True
    ).stdout.strip()
    assert text.startswith("clean: yes\n")
    assert text.endswith("error stream: empty\n")
    for fact in ("exit code: 0\n", f"commit: {head}\n", f"platform: {clean_run.platform.platform()} (", "numpy "):
        assert fact in text


def test_a_warning_without_a_ruling_isnt_clean(repo, capfd):
    """Exit 0, but a logarithm of zero: what the first run of h6c-confirm did."""
    assert _run(repo, repo / "divides.py") == clean_run.NOT_CLEAN
    out, err = capfd.readouterr()
    assert out == "a result\n"
    assert "NOT CLEAN: 2 of the 2 lines of its error stream have no ruling" in err
    assert "  | <checkout>/divides.py:3: RuntimeWarning: divide by zero encountered in log" in err
    text = _facts(repo, clean=False)
    assert text.startswith("clean: no, 2 of the 2 lines") and "exit code: 0\n" in text
    assert "  | <checkout>/divides.py:3: RuntimeWarning: divide by zero encountered in log\n" in text
    assert str(repo) not in text


def test_a_warning_with_a_ruling_is_clean(repo, capfd):
    lines = _warning(repo, capfd)
    assert len(lines) == 2
    assert _run(repo, repo / "divides.py", *_allow(repo, *lines, "one that doesn't come")) == 0
    text = _facts(repo)
    assert text.startswith("clean: yes\n")
    for line in lines:
        assert f"  allowed by research lead, {WHERE}: {line}\n" in text and f"  | {line}\n" in text
    assert "one that doesn't come" not in text


@pytest.mark.parametrize(
    "change", [lambda x: x[:1], lambda x: [x[0].replace(":3:", ":4:"), x[1]], lambda x: [x[0][:-1], x[1]]]
)
def test_a_ruling_is_about_exactly_one_text(repo, capfd, change):
    """Not for one of the two lines, another line of the program, or a part of the text."""
    lines = _warning(repo, capfd)
    assert _run(repo, repo / "divides.py", *_allow(repo, *change(lines))) == clean_run.NOT_CLEAN
    assert "1 of the 2 lines of its error stream have no ruling" in _facts(repo, clean=False)


def test_a_command_that_fails_keeps_its_exit_code(repo, capfd):
    assert _run(repo, "import sys; sys.exit(7)") == 7
    assert "NOT CLEAN: the command exited with 7" in capfd.readouterr().err
    assert "exit code: 7\n" in _facts(repo, clean=False)


@pytest.mark.skipif(sys.platform == "win32", reason="signals")
def test_a_command_that_is_killed_isnt_clean(repo):
    assert _run(repo, "import os; os.kill(os.getpid(), 9)") == 137
    assert _facts(repo, clean=False).startswith("clean: no, the command exited with 137")


def test_the_environment_cant_silence_a_warning(repo, monkeypatch):
    monkeypatch.setenv("PYTHONWARNINGS", "ignore")
    assert _run(repo, repo / "divides.py") == clean_run.NOT_CLEAN


def test_the_workers_error_streams_count_too(repo):
    code = "import subprocess, sys; subprocess.run([sys.executable, '-c', 'import sys; print(1, file=sys.stderr)'])"
    assert _run(repo, code) == clean_run.NOT_CLEAN


@pytest.mark.parametrize("said", [b"\n", b"no line end", b"\xff\n", b"a progress\r"])
def test_whatever_is_on_the_stream_counts(repo, said):
    assert _run(repo, f"import sys; sys.stderr.buffer.write({said!r})") == clean_run.NOT_CLEAN
    assert "error stream, in full (1 lines" in _facts(repo, clean=False)


def test_a_checkout_that_changes_during_the_run_isnt_clean(repo):
    assert _run(repo, f"open({str(repo / 'new')!r}, 'w').close()") == clean_run.NOT_CLEAN
    assert "clean: no, after the run, the working tree has changes" in _facts(repo, clean=False)


def test_a_commit_during_the_run_isnt_clean(repo):
    git = ["git", "-C", str(repo), "-c", "user.name=t", "-c", "user.email=t@example.org", "-c", "commit.gpgsign=false"]
    code = f"import subprocess; subprocess.run({[*git, 'commit', '-q', '--allow-empty', '-m', 'y']!r}, check=True)"
    assert _run(repo, code) == clean_run.NOT_CLEAN
    assert "clean: no, the checkout moved to " in _facts(repo, clean=False)


def test_the_error_stream_is_shown_as_it_is(repo, capfdbinary):
    """Also what isn't text; the facts have it as an escape, not left out."""
    assert _run(repo, "import sys; sys.stderr.buffer.write(b'odd \\xff\\n'); sys.exit(4)") == 4
    assert capfdbinary.readouterr().err.startswith(b"odd \xff\n")
    assert "  | odd \\xff\n" in _facts(repo, clean=False)


def test_what_isnt_ready_isnt_started(repo, capfd):
    started = repo.parent / "started"
    code = f"open({str(started)!r}, 'w').close()"
    broken = repo.parent / "broken.json"
    good = {"line": "x", "ruled_by": "a", "where": "b"}
    for entries in (
        {},
        [{"line": "x"}],
        [good | {"where": " "}],
        [good | {"more": "y"}],
        [good | {"line": "x\ny"}],
        [good, good],
    ):
        broken.write_text(json.dumps(entries))
        assert _run(repo, code, "--allow", str(broken)) == clean_run.REFUSED
    broken.write_text("not JSON")
    assert _run(repo, code, "--allow", str(broken)) == clean_run.REFUSED
    assert _run(repo, code, "--allow", str(repo.parent / "none.json")) == clean_run.REFUSED
    assert clean_run.main(["--facts", str(repo.parent / "f.txt"), "--"], repo) == clean_run.REFUSED
    (repo / "new").write_text("x")
    assert _run(repo, code) == clean_run.REFUSED
    assert "the working tree has changes" in capfd.readouterr().err
    (repo / "new").unlink()
    assert not started.exists() and not (repo.parent / "out").exists()
    assert _run(repo, code) == 0
    started.unlink()
    assert _run(repo, code) == clean_run.REFUSED, "the facts of a run are never replaced"
    assert not started.exists()


def test_the_facts_have_no_local_folder(repo):
    code = f"import sys; print({str(Path.home() / 'x')!r}, file=sys.stderr)"
    assert (
        _run(repo, repo / "divides.py", args=("--out", "/some/where else", "--in=/a b", "--n=3")) == clean_run.NOT_CLEAN
    )
    text = _facts(repo, clean=False)
    assert (
        "command: <path> <checkout>/divides.py --out <path> --in=<path> --n=3\n".replace("--in=<path>", "'--in=<path>'")
        in text
    )
    (repo.parent / "out/run-facts.not-clean.txt").unlink()
    assert _run(repo, code) == clean_run.NOT_CLEAN
    text = _facts(repo, clean=False)
    assert "  | ~/x\n" in text or "  | ~\\x\n" in text


def test_a_program_that_isnt_there(repo, capfd):
    assert clean_run.main(["--facts", str(repo.parent / "f.txt"), "--", str(repo / "none")], repo) == clean_run.REFUSED
    assert "the command didn't start" in capfd.readouterr().err


def test_the_document_states_the_rule():
    text = (Path(__file__).resolve().parents[1] / "docs/run-freeze.md").read_text(encoding="utf-8")
    assert "python -m mebn_learning.clean_run --facts" in text and f"exits with {clean_run.NOT_CLEAN}" in text
