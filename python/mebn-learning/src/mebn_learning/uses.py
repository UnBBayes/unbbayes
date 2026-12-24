"""How often the rows of a test were used, on this computer (#3014, docs/learn-data.md).

A score is independent only the first time. Whoever sees it, changes a choice and tests again fits the choices to the test rows. So
UnBBayes' settings folder remembers with how many different choices each test was made. A run's own folder can't: it is new each time.

There is a folder for each user's tables, named after the data, with one empty file for each set of choices. What is tested is a choice too:
the test is always the last periods, so any two tests of the same tables share rows, and rows picked at random are from every period.
The names are fingerprints, so nothing about the data can be read from them. The same run again adds nothing, and neither does a run that is
continued, and two runs at the same time can't lose each other's count.
"""

from __future__ import annotations

import hashlib
import json
import os
import re
from pathlib import Path

from .keys import blank
from .relational import RawDatabase

FOLDER_ENV = "UNBBAYES_CONFIG_DIR"  # as UnBBayes' own -Dunbbayes.config.dir
USES_FOLDER = "mebn-learning-test-uses"
_NAME = re.compile("[0-9a-f]{32}")  # of a set of choices; macOS puts a .DS_Store in a folder that somebody opens


def folder() -> Path:
    """Where the uses are kept: in UnBBayes' settings folder, ``~/.unbbayes`` unless ``$UNBBAYES_CONFIG_DIR`` names another."""
    given = os.environ.get(FOLDER_ENV)
    return (Path(given) if given else Path.home() / ".unbbayes") / USES_FOLDER


def fingerprint(value) -> str:
    return hashlib.sha256(json.dumps(value, sort_keys=True).encode()).hexdigest()


def of_data(db: RawDatabase) -> str:
    """The fingerprint of the tables as they were read: their names, columns and rows. Not of the keys, the links or the order of the
    columns, which are choices, nor of how the file is written or of the order of its rows, which a database doesn't fix."""
    h = hashlib.sha256()
    for t in sorted(db.tables):
        columns = sorted(db.tables[t].columns)
        cells = [["" if blank(v) else str(v) for v in db.tables[t].data[c]] for c in columns]
        h.update(json.dumps([t, columns]).encode())
        for row in sorted(hashlib.sha256(json.dumps(row).encode()).digest() for row in zip(*cells, strict=True)):
            h.update(row)
    return h.hexdigest()


def count(data: str, choices) -> int | None:
    """Remember a test of ``data`` with these ``choices``, and say with how many different ones it was tested so far. None when the folder
    can't be written: a run doesn't fail for that."""
    here = folder() / data[:32]
    try:
        here.mkdir(parents=True, exist_ok=True)
        (here / fingerprint(choices)[:32]).touch()
        return sum(bool(_NAME.fullmatch(x.name)) for x in here.iterdir())
    except OSError:
        return None
