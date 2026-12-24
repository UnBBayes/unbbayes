"""Runs one command of a confirmation run, and calls it clean only when its error stream says nothing unexpected (#1945).

    python -m mebn_learning.clean_run --facts FILE [--allow ALLOWANCE.json] -- COMMAND ...

A command is **clean** when it exits 0, the checkout is still the same unchanged commit, and every line of its error stream is
one that somebody ruled on (an empty stream has none). Only then are the run facts written to ``--facts``, with the error
stream in full. Otherwise the lines are printed again, the facts go to a file with ``not-clean`` in its name, and the exit code
isn't 0: the command's own, or :data:`NOT_CLEAN` when the command itself was content.

This wrapper is outside the frozen code on purpose: ``confirm.py`` doesn't know it, and a run gives the same records with it
and without it. It has to stand right before the command, inside ``heavyrun.py`` and ``uv run``, which write lines of their own.

The allowance is a JSON list. A line is allowed when it is *exactly* one of these texts, never by a pattern: at a frozen
commit the text of a warning, with its file and line number, is fixed::

    [{"line": "<checkout>/python/mebn-learning/src/mebn_learning/x.py:7: RuntimeWarning: divide by zero encountered in log",
      "ruled_by": "research lead", "where": "https://github.com/..."}]

A Python warning often has a second line, with the code; it needs an entry too. In the facts and in the allowance, the path
of the checkout is ``<checkout>`` and the home folder is ``~``, because the facts are published.
"""

from __future__ import annotations

import argparse
import datetime
import hashlib
import json
import os
import platform
import shlex
import subprocess
import sys
from importlib.metadata import version
from pathlib import Path

from .confirm import is_reference_platform
from .seeds import checked_out_commit

#: The command exited 0, but its error stream has a line that nobody ruled on, or the checkout changed.
NOT_CLEAN = 3
#: Nothing was started.
REFUSED = 2

_KEYS = {"line", "ruled_by", "where"}


def read_allowance(path: Path | None) -> tuple[dict[str, dict], str]:
    """The allowed lines with their rulings, and the file's sha256. Raises ``ValueError`` for an entry without a ruling."""
    if path is None:
        return {}, ""
    raw = path.read_bytes()
    entries = json.loads(raw.decode("utf-8"))
    if not isinstance(entries, list):
        raise ValueError("the allowance is a JSON list")  # noqa: TRY004 - the file's content, not a caller's type
    allowed: dict[str, dict] = {}
    for e in entries:
        if not isinstance(e, dict) or set(e) != _KEYS or not all(isinstance(v, str) and v.strip() for v in e.values()):
            raise ValueError(
                f"an entry of the allowance needs exactly line, ruled_by and where, all with a text: {e!r}"
            )
        if e["line"].splitlines() != [e["line"]]:
            raise ValueError(f"an entry of the allowance is one line: {e['line']!r}")
        if e["line"] in allowed:
            raise ValueError(f"the allowance has this line twice: {e['line']!r}")
        allowed[e["line"]] = e
    return allowed, hashlib.sha256(raw).hexdigest()


def without_local_paths(text: str, checkout: str) -> str:
    """The text with the checkout as ``<checkout>`` and the home folder as ``~``: both can name the user."""
    for folder, name in ((checkout, "<checkout>"), (os.path.realpath(checkout), "<checkout>"), (str(Path.home()), "~")):
        if len(folder) > 1:
            text = text.replace(folder, name)
    return text


def _shown(command: list[str], checkout: str) -> str:
    """The command line for the facts, with ``<path>`` for a folder outside the checkout."""

    def one(word: str) -> str:
        option, is_, value = word.partition("=")
        if is_ and option.startswith("--"):
            return f"{option}={one(value)}"
        word = without_local_paths(word, checkout)
        return "<path>" if os.path.isabs(word) or word.startswith("~") else word

    return " ".join(w if w.startswith("<") else shlex.quote(w) for w in map(one, command))


def _run(command: list[str]) -> tuple[int, str]:
    """Runs the command; its error stream is shown as it comes, and returned in full with the exit code."""
    env = dict(os.environ)
    env.pop("PYTHONWARNINGS", None)  # it could silence the warnings that this is about
    said = bytearray()
    with subprocess.Popen(command, stderr=subprocess.PIPE, env=env) as p:
        try:
            while chunk := p.stderr.read1(65536):
                said += chunk
                sys.stderr.buffer.write(chunk)
                sys.stderr.buffer.flush()
        except BaseException:
            p.terminate()
            raise
    code = p.returncode
    return (128 - code if code < 0 else code), said.decode("utf-8", "backslashreplace")


def _now() -> str:
    return datetime.datetime.now(datetime.UTC).isoformat(timespec="seconds")


def main(argv: list[str] | None = None, repo: str | Path | None = None) -> int:
    """The command line. ``repo`` is the checkout to look at; by default the one with this package."""
    p = argparse.ArgumentParser(prog="python -m mebn_learning.clean_run", description=__doc__.split("\n")[0])
    p.add_argument("--facts", required=True, type=Path, help="where the run facts go; the file must not exist")
    p.add_argument("--allow", type=Path, help="the lines of the error stream that were ruled on, as JSON")
    p.add_argument("command", nargs=argparse.REMAINDER, metavar="-- COMMAND ...")
    args = p.parse_args(argv)
    command = args.command[1:] if args.command[:1] == ["--"] else args.command
    bad = args.facts.with_name(f"{args.facts.stem}.not-clean{args.facts.suffix}")
    where = Path(repo or Path(__file__).resolve().parent)
    try:
        if not command:
            raise ValueError("name the command after --")
        for f in (args.facts, bad):
            if f.exists():
                raise ValueError(f"{f} is there already: the facts of a run are never replaced")
        allowed, sha = read_allowance(args.allow)
        commit = checked_out_commit(where)
        top = subprocess.run(
            ["git", "-C", str(where), "rev-parse", "--show-toplevel"], check=True, capture_output=True, text=True
        ).stdout.strip()
    except (OSError, ValueError, RuntimeError) as e:
        print(f"clean_run: nothing was started: {e}", file=sys.stderr)
        return REFUSED

    started = _now()
    try:
        code, said = _run(command)
    except OSError as e:
        print(f"clean_run: the command didn't start: {e}", file=sys.stderr)
        return REFUSED
    ended = _now()

    said = without_local_paths(said, top)
    lines = said.splitlines()
    problems = []
    if code != 0:
        problems.append(f"the command exited with {code}")
    unlisted = [line for line in lines if line not in allowed]
    if unlisted:
        problems.append(f"{len(unlisted)} of the {len(lines)} lines of its error stream have no ruling")
    try:
        after = checked_out_commit(where)
        if after != commit:
            problems.append(f"the checkout moved to {after} during the run")
    except RuntimeError as e:
        problems.append(f"after the run, {e}")

    used = [allowed[line] for line in dict.fromkeys(lines) if line in allowed]
    facts = [
        "clean: " + ("no, " + "; ".join(problems) if problems else "yes"),
        "command: " + _shown(command, top),
        f"exit code: {code}",
        f"commit: {commit}",
        f"platform: {platform.platform()} (the reference platform: {'yes' if is_reference_platform() else 'no'})",
        f"versions: Python {platform.python_version()}, numpy {version('numpy')}, scipy {version('scipy')}",
        f"started: {started}",
        f"ended: {ended}",
    ]
    if args.allow:
        facts.append(f"allowance: {args.allow.name}, sha256 {sha}")
        facts += [f"  allowed by {e['ruled_by']}, {e['where']}: {e['line']}" for e in used]
    if said:
        facts.append(f"error stream, in full ({len(lines)} lines; <checkout> and ~ stand for local folders):")
        facts += ["  | " + line for line in lines]
    else:
        facts.append("error stream: empty")
    target = bad if problems else args.facts
    target.parent.mkdir(parents=True, exist_ok=True)
    with target.open("x", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(facts) + "\n")
    if not problems:
        return 0
    print(f"clean_run: NOT CLEAN: {'; '.join(problems)}. Facts: {target}", file=sys.stderr)
    for line in unlisted:
        print("  | " + line, file=sys.stderr)
    return code or NOT_CLEAN


if __name__ == "__main__":
    sys.exit(main())
