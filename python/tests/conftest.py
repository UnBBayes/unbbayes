"""Makes the tests' helper modules (``parity``) importable without packaging the tests."""

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
