"""Seeds of the confirmatory runs (evaluation plan, section 1, rules 1 and 2) and the clean-tree check.

The base seed of a data set *S* is the integer given by the first eight hexadecimal digits of the SHA-256 of the
text ``<c>:<S>`` (UTF-8), where ``<c>`` is the SHA of the run-freeze commit as 40 lower-case hexadecimal digits;
item *i* of the data set uses base + *i*. Nobody picks the SHA of a merge, so nobody picks a seed, and no seed exists
before the commit that freezes the code. A confirmatory command therefore reads the SHA of the checked-out commit
and refuses to start when the working tree has changes (the code that runs must be the code of that commit).

A *development* run (``--dev-seed0``) takes its seeds from a number the caller names instead; its report says so, and
tests use it only. Development seeds are pilot data in the sense of rule 2.
"""

from __future__ import annotations

import hashlib
import re
import subprocess
import zlib
from dataclasses import dataclass
from pathlib import Path

_SHA = re.compile(r"[0-9a-f]{40}")


def base_seed(commit: str, name: str) -> int:
    """Base seed of the data set (or resampling stream) ``name`` for the run-freeze commit ``commit``."""
    if not _SHA.fullmatch(commit):
        raise ValueError("the commit must be a full SHA of 40 lower-case hexadecimal digits")
    return int(hashlib.sha256(f"{commit}:{name}".encode()).hexdigest()[:8], 16)


def checked_out_commit(repo: str | Path | None = None) -> str:
    """The SHA of ``HEAD``; raises ``RuntimeError`` when the working tree has changes (or git cannot answer)."""
    where = str(repo or Path(__file__).resolve().parent)

    def git(*args: str) -> str:
        try:
            out = subprocess.run(["git", "-C", where, *args], check=True, capture_output=True, text=True)
        except (OSError, subprocess.CalledProcessError) as e:
            raise RuntimeError(f"cannot read the checked-out commit: {e}") from e
        return out.stdout.strip()

    if git("status", "--porcelain"):
        raise RuntimeError(
            "the working tree has changes: a confirmatory run needs a clean checkout of the run-freeze commit"
        )
    return git("rev-parse", "HEAD")


@dataclass(frozen=True)
class SeedPlan:
    """Where the seeds of a run come from: a commit (confirmatory) or a development number (development)."""

    commit: str | None = None
    dev_seed0: int | None = None

    def __post_init__(self):
        if (self.commit is None) == (self.dev_seed0 is None):
            raise ValueError("give either a commit or a development seed, not both and not neither")
        if self.commit is not None and not _SHA.fullmatch(self.commit):
            raise ValueError("the commit must be a full SHA of 40 lower-case hexadecimal digits")

    @property
    def development(self) -> bool:
        return self.dev_seed0 is not None

    def base(self, name: str) -> int:
        """Base seed of data set ``name`` (for example ``G-main/200``) or stream (``bootstrap/H1``)."""
        if self.commit is not None:
            return base_seed(self.commit, name)
        # development: spread the sets 100000 apart so that items of two sets never share a seed
        return self.dev_seed0 + 100_000 * (zlib.crc32(name.encode()) % 1000)

    def describe(self, names: list[str]) -> list[str]:
        """Report lines: what the seeds come from and the base seed of every data set used."""
        if self.commit is not None:
            head = [
                (
                    f"Commit `{self.commit}`, given with `--freeze` and equal to the checked-out commit "
                    "(for a confirmation it must be the run-freeze commit; seeds by rule 2 of the plan)."
                )
            ]
        else:
            head = [
                f"**DEVELOPMENT RUN, not a confirmation:** seeds from the number {self.dev_seed0} (these are pilot data).",
            ]
        return [
            *head,
            "",
            "| data set or stream | base seed |",
            "|---|---|",
            *[f"| {n} | {self.base(n)} |" for n in names],
        ]
