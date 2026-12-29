"""scikit-learn is an optional extra only (#2567, Rommel's decision of 2026-12-23).

Rommel allowed scikit-learn "for now", for the gradient-boosting baseline of the learn-back demonstration, worried about
its size. So the extra ``boosting`` installs it and nothing else does:

- the default install (``dependencies`` and everything they pull in, as ``uv.lock`` resolves them) has none of the
  packages the extra adds;
- the package imports without them;
- the preview plug-in zip (``bridge/build_plugin_zip.py``) carries the plug-in's own Java files only, no Python package.

The extra's installed size is on #2567; the version is fixed by amendment 3 of the run record
(``docs/l-back/run-record.md``).
"""

import ast
import sys
import tomllib
from pathlib import Path

HERE = Path(__file__).resolve().parents[1]
#: scikit-learn and what only it pulls in (uv.lock, 2026-12-23)
EXTRA_ONLY = {"scikit-learn", "joblib", "threadpoolctl", "narwhals", "cloudpickle"}
VERSION = "1.9.1"


def _lock() -> dict[str, dict]:
    return {p["name"]: p for p in tomllib.loads((HERE / "uv.lock").read_text(encoding="utf-8"))["package"]}


def test_scikit_learn_is_in_the_boosting_extra_only_at_the_records_version():
    project = tomllib.loads((HERE / "pyproject.toml").read_text(encoding="utf-8"))["project"]
    assert not [d for d in project["dependencies"] if d.lower().startswith(("scikit-learn", "sklearn"))]
    assert project["optional-dependencies"]["boosting"] == [f"scikit-learn=={VERSION}"]
    others = [d for k, v in project["optional-dependencies"].items() if k != "boosting" for d in v]
    assert not [d for d in others if d.lower().startswith("scikit-learn")]
    assert _lock()["scikit-learn"]["version"] == VERSION


def test_the_default_install_resolves_to_none_of_the_extras_packages():
    lock = _lock()
    seen, todo = set(), [d["name"] for d in lock["mebn-learning"]["dependencies"]]
    while todo:
        name = todo.pop()
        if name not in seen:
            seen.add(name)
            todo += [d["name"] for d in lock[name].get("dependencies", [])]
    assert seen == {"numpy", "scipy"}  # the core install, as before the extra
    assert not seen & EXTRA_ONLY
    assert [d["name"] for d in lock["mebn-learning"]["optional-dependencies"]["boosting"]] == ["scikit-learn"]


#: imports every module of the package with the extra's packages blocked; run in its own interpreter (-I), so the test
#: process keeps its own modules (re-importing them in place left duplicates for later tests, the reviewer of #2795)
_IMPORT_ALL = """
import importlib, pkgutil, sys
for name in ("sklearn", "joblib", "threadpoolctl", "narwhals", "cloudpickle"):
    sys.modules[name] = None  # an import of it now raises ImportError
import mebn_learning
for mod in pkgutil.walk_packages(mebn_learning.__path__, "mebn_learning."):
    importlib.import_module(mod.name)
print("imported", len(list(pkgutil.walk_packages(mebn_learning.__path__))))
"""


def test_every_module_imports_without_scikit_learn():
    """A module that needs scikit-learn must import it where the baseline runs, not at the top."""
    import subprocess

    p = subprocess.run([sys.executable, "-I", "-c", _IMPORT_ALL], capture_output=True, text=True, check=False)
    assert p.returncode == 0, p.stderr[-2000:]
    assert p.stdout.startswith("imported ")


def test_the_plugin_zip_carries_the_plugins_java_files_only():
    source = (HERE / "bridge" / "build_plugin_zip.py").read_text(encoding="utf-8")
    assert "sklearn" not in source and "scikit" not in source
    calls = [
        n
        for n in ast.walk(ast.parse(source))
        if isinstance(n, ast.Call) and getattr(n.func, "id", None) == "write_plugin_zip"
    ]
    (call,) = calls
    files = call.args[2]
    assert isinstance(files, ast.Dict)
    keys = [k.value if isinstance(k, ast.Constant) else ast.unparse(k) for k in files.keys]
    assert keys == ["plugin.xml", "README.txt", "RELEASE.txt", "library"]  # library: the module's jar
