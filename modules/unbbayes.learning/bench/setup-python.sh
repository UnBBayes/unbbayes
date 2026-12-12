#!/usr/bin/env bash
# Creates bench/.venv with the pgmpy baseline's packages (issue #828). Needs Python 3.10 or later;
# uses uv if installed, else python3 -m venv and pip.
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd)
if command -v uv >/dev/null; then
  uv venv -p "${PYTHON_VERSION:-3.12}" "$HERE/.venv"
  uv pip install -p "$HERE/.venv/bin/python" -r "$HERE/requirements.txt"
else
  "${PYTHON:-python3}" -m venv "$HERE/.venv"
  "$HERE/.venv/bin/pip" install -r "$HERE/requirements.txt"
fi
"$HERE/.venv/bin/python" -c 'import pgmpy; print("pgmpy", pgmpy.__version__)'
