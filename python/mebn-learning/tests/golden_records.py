"""The family records of small development runs, the same on every commit that does not change a number (#1844).

``collect()`` runs the per-theory workers of the confirmatory measures on development seeds, with the test worlds of
G-shift and G-out cut to ``TEST_ROOTS`` root entities so that main's pair matrices stay small. ``tests/golden/records.json``
was written by main's code before the grounding change (``python tests/golden_records.py FILE`` writes it); the test
compares byte for byte.
"""

from __future__ import annotations

import json
import sys
from pathlib import Path

from mebn_learning import confirm, measure
from mebn_learning.seeds import SeedPlan

DEV = SeedPlan(dev_seed0=8400000)
TEST_ROOTS = 10
SHIFT_SEEDS = range(8)  # several theories: some with an up-then-down slot at fan-in 6 and 12
GOLDEN = Path(__file__).parent / "golden" / "records.json"
# R18: off the reference platform floats are compared by kind of field. The noisy-or fields come from Nelder-Mead fits,
# which can move by more than libm differences; everything else is arithmetic on counts and log-gamma sums.
NOISY_OR_FIELDS = frozenset(
    {"bic_gain", "bic_gain_slots", "gain", "gain_slots", "difference", "excess_no", "excess_with"}
)
RTOL = 1e-9
RTOL_NOISY_OR = 1e-4


def _small_test_worlds(real):
    def preset(name, **kw):
        if name in ("G-shift", "G-out"):
            kw.setdefault("test_root_entities", TEST_ROOTS)
        return real(name, **kw)

    return preset


def collect() -> dict:
    real = confirm.preset, measure.preset
    confirm.preset, measure.preset = _small_test_worlds(confirm.preset), _small_test_worlds(measure.preset)
    try:
        out = {}
        g = DEV.base("G-main/60")
        out["gmain_h1"] = [r for i in range(3) for r in confirm.gmain_theory((g + i, 60, {"h1"}))]
        out["gmain_h2"] = [r for i in range(3) for r in confirm.gmain_theory((g + i, 60, {"h2"}))]
        s = DEV.base("G-shift/60")
        out["gshift_pilot"] = [r for i in SHIFT_SEEDS for r in confirm.gshift_theory((s + i, 60))]
        s = DEV.base("G-shift/200")
        out["gshift_test_size"] = [r for i in SHIFT_SEEDS for r in confirm.gshift_theory((s + i, 200))]
        o = DEV.base("G-out/noisy-or/60")
        out["gout"] = [r for i in range(3) for r in confirm.gout_theory((o + i, 60, 5.0))]
        f = DEV.base("G-shift/60")
        out["gshift_false"] = [r for i in range(3) for r in confirm.gshift_false_theory((f + i, 60, 5.0))]
        return json.loads(json.dumps(out, sort_keys=True, allow_nan=False, default=str))
    finally:
        confirm.preset, measure.preset = real


def dump(collected: dict) -> str:
    return json.dumps(collected, sort_keys=True, indent=1, allow_nan=False) + "\n"


if __name__ == "__main__":
    Path(sys.argv[1]).write_text(dump(collect()))
