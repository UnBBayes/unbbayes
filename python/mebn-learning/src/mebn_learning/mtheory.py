"""Export a learned theory as an MTheory and query it, through UnBBayes (#1756, slice 6).

The Java side is the internal module ``modules/unbbayes.learning.mebn`` (class ``unbbayes.learning.mebn.Main``); this file only builds
its command line and runs it, so the learner stays pure Python. The Java class path comes from ``--classpath`` or the environment
variable ``MEBN_LEARNING_CLASSPATH`` (the module's classes and the UnBBayes core with its dependencies); without either, the release's
bridge jar that ``mebn-learning setup-java`` stored in the user cache (bridge.py).
"""

from __future__ import annotations

import json
import os
import re
import shutil
import subprocess
import sys
from pathlib import Path

from mebn_learning import bridge
from mebn_learning.importer import GROUPS_FILE, MERGED_FILE
from mebn_learning.progress import run_program

MAIN_CLASS = "unbbayes.learning.mebn.Main"
CLASSPATH_ENV = "MEBN_LEARNING_CLASSPATH"
JAVA_ANSWERS_WITHIN = 60  # seconds for "java -version", which takes well under one


def identifier(name: str) -> str:
    """The name as the exported MTheory writes it (#2700): the rule of the Java side's ``Identifiers.of``.

    UnBBayes' table compiler reads a node name as ASCII letters, digits and underscores, so each dot becomes two underscores
    (``Object.ObjectType`` -> ``Object__ObjectType``), each other character that is not one of those becomes one underscore, and a name
    that does not start with a letter gets the prefix ``x``. A valid name is kept, and the rule is idempotent, so a name given either way
    gives the same identifier. The export report's ``names`` lists the names it changed.
    """
    out = []
    for c in name:
        if c == ".":
            out.append("__")
        elif c.isascii() and (c.isalnum() or c == "_"):
            out.append(c)
        else:
            out.append("_")
    s = "".join(out)
    if not s or not (s[0].isascii() and s[0].isalpha()):
        s = "x" + s
    return s


class JavaSideError(RuntimeError):
    """Java or the class path is missing, or the Java command failed; the message says what to do."""


SET_UP = (
    "run 'mebn-learning setup-java', and leave out --classpath and $MEBN_LEARNING_CLASSPATH if they name the old one"
)
# a bridge jar older than this package (a --classpath or $MEBN_LEARNING_CLASSPATH that names the last release's, #3015)
OLD_JAVA_SIDE = f"the Java side is older than this mebn-learning and can't do all it needs: {SET_UP}"
# What an older Java side doesn't know, that of 0.2.0 or, for the last one, 0.3.1. Its --help names all its options, so an old one can be told before any work (#3546)
NEW_OPTIONS = ("--labels", "--mapping", "--check", "--mode-as", "--numbers")


class JavaNotFoundError(JavaSideError):
    """There is no Java to run: none on the PATH, or ``--java`` names none, or what it names is not a Java that starts."""


def find_java(java: str | None = None) -> str:
    """The Java program: ``java`` if it names one that can be run, else the one on the PATH. Raises
    :class:`JavaNotFoundError`."""
    exe = shutil.which(java or "java")
    if exe:
        return exe
    if java:
        raise JavaNotFoundError(f"there is no Java at {java}: check --java, or leave it out to use the one on the PATH")
    raise JavaNotFoundError(
        "no 'java' on the PATH: install a JDK (21 builds it; the code targets Java 8) or pass --java"
    )


def check_java(java: str | None = None) -> None:
    """:func:`find_java`, and ask it for its version: macOS has a ``/usr/bin/java`` even with no Java installed, and it
    only fails when it is run."""
    exe = find_java(java)
    try:
        done = run_program(
            [exe, "-version"],
            stdout=subprocess.DEVNULL,
            stderr=subprocess.DEVNULL,
            timeout=JAVA_ANSWERS_WITHIN,
        )
    except subprocess.TimeoutExpired:
        raise JavaNotFoundError(f"{exe} did not answer 'java -version' in {JAVA_ANSWERS_WITHIN} seconds") from None
    except OSError as e:
        raise JavaNotFoundError(f"{exe} does not start: {e.strerror or e}") from None
    if done.returncode != 0:
        raise JavaNotFoundError(f"{exe} is not a working Java ('java -version' failed): install a JDK or pass --java")


def check_java_side(
    classpath: str | None = None, java: str | None = None, options: tuple[str, ...] = NEW_OPTIONS
) -> None:
    """Asks the Java side for its ``--help``, and raises :class:`JavaSideError` when it doesn't start or doesn't know one
    of ``options``."""
    cmd = java_command(["--help"], classpath, java)
    find_java(java)
    try:
        done = run_program(cmd, capture_output=True, text=True, timeout=JAVA_ANSWERS_WITHIN)
    except subprocess.TimeoutExpired:
        raise JavaSideError(f"the Java side did not answer '--help' in {JAVA_ANSWERS_WITHIN} seconds") from None
    if done.returncode != 0:
        lines = [x.strip() for x in done.stderr.splitlines() if x.strip() and not x.startswith("Picked up ")]
        said = next((x for x in lines if x.startswith("Error: ")), lines[0] if lines else f"exit {done.returncode}")
        raise JavaSideError(f"the Java side doesn't start ({said.removeprefix('Error: ')}): {SET_UP}")
    known = set(re.findall(r"--[a-z-]+", done.stdout))
    if not known.issuperset(options):
        raise JavaSideError(OLD_JAVA_SIDE)


def java_command(
    args: list[str],
    classpath: str | None = None,
    java: str | None = None,
    main_class: str = MAIN_CLASS,
    jvm_options: tuple[str, ...] = (),
) -> list[str]:
    """``java -Djava.awt.headless=true [JVM_OPTIONS] -cp CLASSPATH unbbayes.learning.mebn.Main ARGS...``.

    The class path is ``--classpath``, else ``$MEBN_LEARNING_CLASSPATH``, else the release's bridge jar in the cache (``mebn-learning
    setup-java`` puts it there, #2100). A bridge jar given as the class path (or found in the cache) also gets its "home" folder.
    """
    cp = classpath or os.environ.get(CLASSPATH_ENV)
    jvm: list[str] = []
    if cp and cp.endswith(".jar") and Path(cp).name.startswith("mebn-learning-bridge-") and Path(cp).is_file():
        cp, jvm = bridge.classpath_for(Path(cp))
    if not cp:
        try:
            jar = bridge.cached_jar()
        except bridge.BridgeError:
            jar = None
        if jar is not None and jar.is_file():
            cp, jvm = bridge.classpath_for(jar)
    if not cp:
        raise JavaSideError(
            "the Java side is not set up: run 'mebn-learning setup-java' (downloads the release's bridge jar once, no Maven), "
            f"or pass --classpath / set {CLASSPATH_ENV} to the classes of modules/unbbayes.learning.mebn and the UnBBayes core "
            "with its dependencies (the developer route, see docs/export-mtheory.md)"
        )
    exe = java or shutil.which("java")
    if not exe:
        raise JavaNotFoundError(
            "no 'java' on the PATH: install a JDK (21 builds it; the code targets Java 8) or pass --java"
        )
    return [exe, "-Djava.awt.headless=true", *jvm_options, *jvm, "-cp", cp, main_class, *args]


def run_java(args: list[str], classpath: str | None = None, java: str | None = None) -> int:
    """Runs the Java command; its stdout and stderr pass through; returns its exit code (0 done, 1 failed, 2 usage)."""
    cmd = java_command(args, classpath, java)
    find_java(java)
    new = tuple(x for x in NEW_OPTIONS if x in args)
    if new:  # else an old one can do it too
        check_java_side(classpath, java, new)
    done = run_program(cmd, stdout=sys.stdout, stderr=sys.stderr)
    return done.returncode


def export_args(
    theory: Path,
    out: Path,
    name: str | None,
    report: Path | None,
    gate_as: str | None,
    data: Path | None = None,
    mapping: Path | None = None,
    mode_as: str | None = None,
) -> list[str]:
    """``data`` and ``mapping`` go together (#3013): the states get the names of the values in the data folder, and the
    mapping file gets the original of each one. The columns of numbers are written as numbers when the folder has their cuts (#3398)."""
    if (data is None) != (mapping is None):
        raise ValueError("--data and --mapping go together")
    args = ["export", str(theory), str(out)]
    if name:
        args += ["--name", name]
    if report:
        args += ["--report", str(report)]
    if gate_as:
        args += ["--gate-as", gate_as]
    if mode_as:
        args += ["--mode-as", mode_as]
    if data is not None:
        labels = data / "labels.json"
        if not labels.is_file():
            raise ValueError(f"{data} has no labels.json, which says what each state is called: 'import' writes it")
        args += ["--labels", str(labels), "--mapping", str(mapping)]
        if (data / GROUPS_FILE).is_file():  # check-data writes it, import doesn't (#3398)
            args += ["--numbers", str(data / GROUPS_FILE)]
    return args


def name_merged(data: Path, mapping: Path) -> None:
    """Adds to the mapping that ``export`` wrote which values are in each "other" state, when the data folder says so
    (``check-data`` writes ``merged.json``; ``import`` doesn't)."""
    source = data / MERGED_FILE
    if not source.is_file():
        return
    merged = json.loads(source.read_text(encoding="utf-8"))
    out = json.loads(mapping.read_text(encoding="utf-8"))
    for name, other in merged.items():
        # by its place: the tables can have a value called "other" too
        if name in out["attributes"]:
            out["attributes"][name]["states"][other.pop("state")]["merged"] = other
    mapping.write_text(json.dumps(out, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def query_args(
    model: Path,
    findings: Path,
    nodes: list[str],
    entities: list[str],
    out: Path,
    observe: list[str] | None,
    mapping: Path | None = None,
    mode_as: str | None = None,
) -> list[str]:
    if not nodes or len(nodes) != len(entities):
        raise ValueError("give one --entity for every --node (at least one pair)")
    args = ["query", str(model), str(findings)]
    for node, entity in zip(nodes, entities, strict=True):
        args += ["--node", node, "--entity", entity]
    if observe:
        args += ["--observe", ",".join(observe)]
    if mapping is not None:
        args += ["--mapping", str(mapping)]
    if mode_as:
        args += ["--mode-as", mode_as]
    return [*args, "--out", str(out)]
