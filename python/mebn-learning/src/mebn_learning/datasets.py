"""The real relational data sets of the evaluation plan (section 2.3): what they are, where they come from, and
whether this package may fetch them.

Nothing here touches the network. Downloading is off: the licences of these data sets were not found stated in the
research lead's lookup of 2026-12-13, and Rommel has not approved a download. Tests and CI use the small synthetic
fixtures in ``tests/fixtures/``, which only imitate the *shape* of each database (tables, keys, foreign keys,
kinds of column), written from public descriptions and not checked against the real files.
"""

from __future__ import annotations

from dataclasses import dataclass


@dataclass(frozen=True)
class DatasetInfo:
    name: str
    tables: tuple[str, ...]
    source: str
    licence_status: str


_SOURCE = (
    "CTU Prague relational data repository, through the mirror stanford-star/redelex (evaluation plan, section 2.3)"
)
_LICENCE = (
    "no licence found stated (research lead's lookup, 2026-12-13; the repository's site did not answer); "
    "re-check before any use"
)

DATASETS: dict[str, DatasetInfo] = {
    "uw-cse": DatasetInfo("uw-cse", ("person", "course", "advisedBy", "taughtBy"), _SOURCE, _LICENCE),
    "mutagenesis": DatasetInfo("mutagenesis", ("molecule", "atom", "bond"), _SOURCE, _LICENCE),
    "hepatitis": DatasetInfo(
        "hepatitis", ("dispat", "Bio", "indis", "inf", "rel11", "rel12", "rel13"), _SOURCE, _LICENCE
    ),
    "financial": DatasetInfo(
        "financial", ("account", "card", "client", "disp", "district", "loan", "order", "trans"), _SOURCE, _LICENCE
    ),
}

NOT_FETCHED = (
    "Nothing was downloaded. Fetching the real data sets is switched off in this release: Rommel has not approved a "
    "download and the licences are not confirmed. To use one, put its tables in a folder with a database.json "
    "(see docs/loaders.md) and run `mebn-learning import`."
)


def describe(name: str | None = None) -> str:
    """Text for the ``datasets`` command: one data set, or all of them."""
    if name is not None and name not in DATASETS:
        raise ValueError(f"unknown data set '{name}'; choose one of {sorted(DATASETS)}")
    infos = [DATASETS[name]] if name else list(DATASETS.values())
    lines = []
    for d in infos:
        lines += [f"{d.name}: tables {', '.join(d.tables)}", f"  source: {d.source}", f"  licence: {d.licence_status}"]
    return "\n".join([*lines, "", NOT_FETCHED])
