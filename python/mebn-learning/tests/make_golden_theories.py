"""Write the 20 golden theories of the Java module (#1760): ``uv run python tests/make_golden_theories.py OUTDIR``.

Twenty small worlds of G-main on development seeds 1 to 20 (a confirmatory seed is a SHA-256 value, never a small integer), each learned
with ``aggregators=("VALUE", "ANY")`` so that every family exports exactly, with 4 root entities and fan-in 2 so that every table
fits in UnBBayes. Written as ``OUTDIR/golden-NN/theory.json`` and ``findings.json`` (the findings format of ``mebn_learning.roundtrip``,
with the learner's own posteriors in ``queries``). The UnBBayes posteriors the Java test compares against are recorded by that test
(``-Dgolden.regenerate=true``), not here.
"""

import json
import sys
from pathlib import Path

from mebn_learning.configs import preset
from mebn_learning.generate import generate_config
from mebn_learning.learn import learn_theory
from mebn_learning.roundtrip import roundtrip_fixture

SEEDS = range(1, 21)
ROOTS = 4
FAN_IN = 2


def main(out: Path) -> None:
    for seed in SEEDS:
        name = f"golden-{seed:02d}"
        cfg = preset("G-main", root_entities=ROOTS, fan_in=FAN_IN, test_root_entities=2, test_fan_ins=())
        g = generate_config(seed, cfg).train
        order = list(g.theory.order)
        theory = learn_theory(g.schema, order, g.skeleton, g.values, aggregators=("VALUE", "ANY"))
        fx = roundtrip_fixture(g.schema, order, g.skeleton, g.values, theory, queries_per_template=2, seed=seed)
        d = out / name
        d.mkdir(parents=True, exist_ok=True)
        (d / "theory.json").write_text(json.dumps(theory, indent=1) + "\n")
        (d / "findings.json").write_text(json.dumps(fx, indent=1) + "\n")
        print(f"{name}: {sum(len(v) for v in fx['entities'].values())} entities, {len(fx['queries'])} queries")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
