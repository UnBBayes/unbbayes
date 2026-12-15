"""Write the round-trip fixtures of the Java module (#1756): ``uv run python tests/make_roundtrip_fixtures.py OUTDIR``.

Five small worlds of G-main (seeds below) and one bigger one, each learned with ``aggregators=("VALUE", "ANY")`` (so that every family can be exported as
an exact table), written as ``OUTDIR/<name>/theory.json`` and ``roundtrip.json`` (see ``mebn_learning.roundtrip``). Needs the
learner of #1997 (``learn --aggregators``).
"""

import json
import sys
from pathlib import Path

from mebn_learning.configs import preset
from mebn_learning.generate import generate_config
from mebn_learning.learn import learn_theory
from mebn_learning.roundtrip import roundtrip_fixture

# the seeds were picked for coverage: gates (both routes), ANY, paths against a relation, several features
# fan-in 2 keeps the number of related instances small enough for UnBBayes to build every table (see CELL_LIMIT_BITS in the exporter)
SEEDS = {"world-a": 2, "world-b": 4, "world-c": 8, "world-d": 12, "world-e": 17}
ROOTS = 8
FAN_IN = 2
# world-big keeps the default fan-in of 3 on purpose: some of its queries need tables UnBBayes cannot build, so that the test lists
# them as skipped (over the exporter's guard, not an engine limit) and tries the chain option on them
BIG = {"world-big": (8, 6, 3)}  # seed, root entities, fan-in


def main(out: Path) -> None:
    worlds = {name: (seed, ROOTS, FAN_IN) for name, seed in SEEDS.items()} | BIG
    for name, (seed, roots, fan_in) in worlds.items():
        cfg = preset("G-main", root_entities=roots, fan_in=fan_in, test_root_entities=2, test_fan_ins=())
        g = generate_config(seed, cfg).train
        order = list(g.theory.order)
        theory = learn_theory(g.schema, order, g.skeleton, g.values, aggregators=("VALUE", "ANY"))
        fx = roundtrip_fixture(g.schema, order, g.skeleton, g.values, theory, queries_per_template=3, seed=seed)
        d = out / name
        d.mkdir(parents=True, exist_ok=True)
        (d / "theory.json").write_text(json.dumps(theory, indent=1) + "\n")
        (d / "roundtrip.json").write_text(json.dumps(fx, indent=1) + "\n")
        n_ent = sum(len(v) for v in fx["entities"].values())
        print(f"{name}: seed {seed}, {n_ent} entities, {len(fx['queries'])} queries")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
