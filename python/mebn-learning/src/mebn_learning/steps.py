"""The steps of a run that can go on after a stop (#3153): which are finished, and what has to be the same.

A run folder holds ``state.json``. It is written when the folder is made, with the *record*: what determines the run
(seed, settings, versions, and the sha256 of each input and of the Java side). After each step, that step is added with the sha256 of
each file it wrote. A step is in the list only when it has ended, and the file is replaced in one move, so a step that
was stopped half-way is never in it, however the program ended.

Continuing keeps the finished steps up to the first one that isn't, and removes what the others had written. It never
writes over a file somebody changed: then, or when the record differs, it refuses and nothing in the folder changes.

The Java side may differ (#3546), since a new one is what mends a run that stopped at an old one. The finished steps that don't
use it are kept. One that used it is done again if no other step reads what it wrote (``alone``); otherwise the run is refused,
because the results would come from two Java sides.

``state.json`` holds no path and no time, so the same run gives the same bytes, continued or not. A command uses it
through :class:`Steps`::

    steps = Steps(progress, OUTPUTS)
    with steps.first("check"):
        ...
        steps.open(out, record, go_on)
    if not steps.kept("copy"):
        with steps.step("copy"):
            ...
"""

from __future__ import annotations

import hashlib
import json
import os
import shutil
from collections.abc import Iterator, Mapping, Sequence
from contextlib import contextmanager
from pathlib import Path

from .progress import Progress

SCHEMA = "mebn-learning/run-state/1"
STATE_FILE = "state.json"
JAVA_SIDE = "java_side"  # its place in the record
_PART = STATE_FILE + ".part"  # only a run killed while it wrote STATE_FILE leaves this


class CannotContinueError(ValueError):
    """The folder can't be continued with these inputs; the message says why. Nothing in it was changed."""


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as fh:
        for block in iter(lambda: fh.read(1 << 20), b""):
            h.update(block)
    return h.hexdigest()


def is_new(folder: Path) -> bool:
    """Whether a run can begin in ``folder``: it doesn't exist, or is an empty folder, also when a run was killed in it before it
    began."""
    return not folder.exists() or (folder.is_dir() and all(p.name == _PART for p in folder.iterdir()))


class Steps:
    """The steps of one run, in order, with the files each one writes.

    ``outputs`` gives for each step the glob patterns of its files and folders, relative to the run folder. Only what
    they match is ever removed. ``java`` names the steps that use the Java side, and ``alone`` those of them whose files no
    other step reads. ``again`` then has the finished steps that are done again because the Java side changed.
    """

    def __init__(
        self,
        progress: Progress,
        outputs: Mapping[str, Sequence[str]],
        java: Sequence[str] = (),
        alone: Sequence[str] = (),
    ):
        self.progress = progress
        self.continued = False
        self.again: list[str] = []
        self._outputs, self._java, self._alone = outputs, java, alone
        self._folder: Path | None = None
        self._state: dict = {}
        self._kept: dict[str, dict] = {}

    def open(self, folder: Path, record: Mapping, go_on: bool = False) -> None:
        """Begin the run in ``folder``, or with ``go_on`` continue the one that is there, if any. From now on the events are
        saved there. Raises :class:`CannotContinueError` or ``OSError``."""
        if go_on and not is_new(folder):
            state = _read_state(folder)
            new_java = _check_record(state, record)
            if new_java:
                self.again = self._to_do_again(state)
            _check_files(folder, state)
            if new_java:
                state["record"][JAVA_SIDE] = record[JAVA_SIDE]
                state["finished"] = [s for s in state["finished"] if s["step"] not in self.again]
            self._folder, self._state = folder, state
            self._keep_finished()
            self.continued = True
        else:
            folder.mkdir(parents=True, exist_ok=True)
            self._folder = folder
            self._state = {"schema": SCHEMA, "record": json.loads(json.dumps(record)), "finished": []}
            self._save()
        self.progress.save_in(folder, continued=self.continued)

    def finished(self, name: str) -> bool:
        """Whether :meth:`kept` will say yes, to know beforehand how much is left."""
        return name in self._kept

    def kept(self, name: str) -> bool:
        """Whether the step was finished before the run was continued; if so, its event says so and it must not run."""
        if name not in self._kept:
            return False
        self.progress.kept(name, self._kept[name]["detail"])
        return True

    @contextmanager
    def first(self, name: str) -> Iterator[dict]:
        """The step that calls :meth:`open`. It checks, writes nothing and always runs."""
        with self.progress.step(name) as detail:
            yield detail

    @contextmanager
    def step(self, name: str) -> Iterator[dict]:
        """A step that writes the files of ``outputs[name]``. It is finished when the block ends without an error."""
        assert name in self._outputs, name
        with self.progress.step(name) as detail:
            yield detail
            files = {f.relative_to(self._folder).as_posix(): sha256_file(f) for f in self._files(name)}
            self._state["finished"].append({"step": name, "detail": dict(detail), "files": files})
            order = list(self._outputs)  # a step done again alone comes before others that were kept
            self._state["finished"].sort(key=lambda s: order.index(s["step"]))
            self._save()

    # --- inside

    def _to_do_again(self, state: Mapping) -> list[str]:
        """The finished steps that used the Java side of before."""
        used = [s["step"] for s in state["finished"] if s["step"] in self._java]
        others = [name for name in used if name not in self._alone]
        if others:
            raise CannotContinueError(
                f"cannot continue: the Java side has changed since the step '{others[0]}' finished, and the steps after it "
                "use what it wrote. Start a run in another folder"
            )
        return used

    def _keep_finished(self) -> None:
        """Keep the finished steps up to the first gap, and remove what the steps after it wrote. A step that no other reads
        makes no gap."""
        finished = {s["step"]: s for s in self._state["finished"]}
        for name in self._outputs:
            if name not in finished or not all((self._folder / f).is_file() for f in finished[name]["files"]):
                if name in self._alone:
                    continue
                break
            self._kept[name] = finished[name]
        self._state["finished"] = list(self._kept.values())
        self._save()  # first: a stop while the files are being removed must not leave them listed
        for name in self._outputs:
            if name not in self._kept:
                for path in self._matches(name):
                    if path.is_dir() and not path.is_symlink():
                        shutil.rmtree(path)
                    else:
                        path.unlink()

    def _matches(self, name: str) -> list[Path]:
        return sorted(p for pattern in self._outputs[name] for p in self._folder.glob(pattern))

    def _files(self, name: str) -> list[Path]:
        found: set[Path] = set()
        for path in self._matches(name):
            found.update(p for p in path.rglob("*") if p.is_file()) if path.is_dir() else found.add(path)
        return sorted(found)

    def _save(self) -> None:
        part = self._folder / _PART
        with open(part, "w", encoding="utf-8") as fh:
            fh.write(json.dumps(self._state, indent=1) + "\n")
            fh.flush()
            os.fsync(fh.fileno())
        os.replace(part, self._folder / STATE_FILE)


def _read_state(folder: Path) -> dict:
    path = folder / STATE_FILE
    if not path.is_file():
        raise CannotContinueError(
            f"{folder}: cannot continue: there is no {STATE_FILE}, so this isn't the folder of a run, or an older mebn-learning made it"
        )
    try:
        state = json.loads(path.read_text(encoding="utf-8"))
        known = state["schema"] == SCHEMA and isinstance(state["record"], dict)
        known = known and all({"step", "detail", "files"} <= set(s) for s in state["finished"])
    except (ValueError, KeyError, TypeError):
        known = False
    if not known:
        raise CannotContinueError(
            f"{folder}: cannot continue: its {STATE_FILE} is damaged, or of another mebn-learning"
        )
    return state


def _check_record(state: Mapping, record: Mapping) -> bool:
    """Refuses another run. Whether the Java side differs, which alone doesn't make it another run."""
    then, now = _flat(state["record"]), _flat(json.loads(json.dumps(record)))
    differ = [
        f"{key} was {_short(then.get(key))}, now {_short(now.get(key))}"
        for key in [*then, *(k for k in now if k not in then)]
        if then.get(key) != now.get(key) and key != JAVA_SIDE
    ]
    if differ:
        raise CannotContinueError("cannot continue: this isn't the same run: " + "; ".join(differ))
    return then.get(JAVA_SIDE) != now.get(JAVA_SIDE)


def _check_files(folder: Path, state: Mapping) -> None:
    changed = [
        name
        for step in state["finished"]
        for name, sha in step["files"].items()
        if (folder / name).is_file() and sha256_file(folder / name) != sha
    ]
    if changed:
        raise CannotContinueError(
            f"{folder}: cannot continue: changed since the run wrote it: {', '.join(changed)}. Start a run in another folder"
        )


def _flat(record: Mapping, prefix: str = "") -> dict:
    flat: dict = {}
    for key, value in record.items():
        if isinstance(value, Mapping):
            flat.update(_flat(value, f"{prefix}{key}."))
        else:
            flat[prefix + key] = value
    return flat


def _short(value) -> str:
    """A sha256 by its first characters; it only has to show that two differ."""
    return value[:12] + "…" if isinstance(value, str) and len(value) == 64 else json.dumps(value)
