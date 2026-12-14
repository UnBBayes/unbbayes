"""Rewrite golden_digests.json from the current generator: ``uv run python tests/make_golden.py``.

Run it only when a change to the generator's output is intended, and say so in the pull request: the file
is what makes "a seed reproduces identical data on two machines" a test.
"""

import json
import tempfile
from pathlib import Path

from test_generator_configs import CASES, GOLDEN, build, digest

with tempfile.TemporaryDirectory() as d:
    out = {key: digest(build(Path(d), key)) for key in sorted(CASES)}
GOLDEN.write_text(json.dumps(out, indent=2) + "\n")
print(f"wrote {GOLDEN} ({len(out)} cases)")
