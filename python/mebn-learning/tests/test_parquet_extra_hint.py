"""#2497: without the optional extra ``parquet``, ``test_relbench.py`` fails at collection with a message naming it.

The TL's ruling on #2425 is that the parquet tests are never skipped; this checks that the failure says what to install
instead of a bare ``ModuleNotFoundError``. The module is loaded in a child process in which ``pyarrow`` cannot be
imported, so the test needs no pyarrow itself.
"""

import subprocess
import sys
from pathlib import Path

HIDE_PYARROW_AND_LOAD = """
import importlib.util, sys
sys.modules["pyarrow"] = None  # import pyarrow now raises ImportError, as when the extra is not installed
sys.modules["pyarrow.parquet"] = None
spec = importlib.util.spec_from_file_location("test_relbench", sys.argv[1])
try:
    spec.loader.exec_module(importlib.util.module_from_spec(spec))
except ImportError as e:
    print(e)
    raise SystemExit(3)
"""


def test_relbench_tests_name_the_extra_when_pyarrow_is_missing():
    target = Path(__file__).with_name("test_relbench.py")
    done = subprocess.run(
        [sys.executable, "-c", HIDE_PYARROW_AND_LOAD, str(target)],
        check=False,
        capture_output=True,
        text=True,
        timeout=60,
    )
    assert done.returncode == 3, done.stderr
    assert "optional extra 'parquet'" in done.stdout
    assert "uv run --extra parquet pytest" in done.stdout
