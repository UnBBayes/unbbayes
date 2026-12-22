#!/usr/bin/env python3
"""Check that hand-edited XML files parse (#2351).

`src/changes/changes.xml` is edited by hand and by merge-conflict resolution, and a bare `&` or a stray
tag breaks it without any build noticing. This reads each file with the standard library parser and
reports the first error with its line.

    python3 tools/checks/xml_wellformed.py [FILE ...]      # default: the files in CHECKED

Exit 0 when every file parses, 1 otherwise. Standard library only.
"""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

# Hand-edited XML that nothing else parses in CI.
CHECKED = ["src/changes/changes.xml"]


def check(path):
    """Return None if `path` is well-formed XML, else a one-line error message with the position."""
    try:
        ET.parse(path)
    except ET.ParseError as e:
        line, col = e.position
        return f"{path}:{line}:{col}: {e}"
    except OSError as e:
        return f"{path}: cannot read: {e}"
    return None


def main(argv):
    files = argv or CHECKED
    errors = [m for m in (check(Path(f)) for f in files) if m]
    for m in errors:
        print(f"not well-formed: {m}")
    if not errors:
        print(f"well-formed: {', '.join(files)}")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
