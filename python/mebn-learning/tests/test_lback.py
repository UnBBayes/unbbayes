"""The run record of the learn-back demonstration (#2567, plan 2.6): seeds and population rules.

No Java and no learner: these tests check what the record fixes before any learner runs.
"""

from __future__ import annotations

import hashlib
import json
import random
import re
from collections import Counter
from pathlib import Path

import pytest

from mebn_learning import lback

ROOT = Path(__file__).resolve().parents[3]
FREEZE = ROOT / "python" / "mebn-learning" / "docs" / "evaluation-plan-freeze.md"
SAMPLES = ROOT / "modules" / "unbbayes.learning.mebn" / "samples"


def test_the_seed_derivation_is_the_plans_with_the_development_base():
    s = "L-back/vehicle-identification/x1/train"
    expected = int(hashlib.sha256(f"{lback.BASE}:{s}".encode()).hexdigest()[:8], 16)
    assert lback.seed_base(s) == expected
    assert lback.seed("vehicle-identification", 1, "train", 2) == expected + 2
    smoke = lback.seed_base("L-back/vehicle-identification/x1-smoke/train")
    assert lback.seed("vehicle-identification", 1, "train", 0, smoke=True) == smoke != expected
    assert all(
        w["seed"] == lback.seed(w["model"], w["scale"], w["role"], w["item"], not w["counted"]) for w in lback.worlds()
    )


def test_the_base_is_no_commit_and_no_data_set_of_the_freeze_record_is_an_l_back_one():
    """The development base cannot equal a run-freeze commit, and the record's data sets are named apart from every
    data set the freeze record lists, so no seed of this record is a confirmation seed by construction."""
    assert not re.fullmatch(r"[0-9a-f]{40}", lback.BASE)
    text = FREEZE.read_text(encoding="utf-8")
    assert lback.BASE not in text
    assert "L-back/" not in text
    names = {w["data_set"] for w in lback.worlds()}
    assert all(n.startswith("L-back/") for n in names)


def test_every_world_has_its_own_seed():
    seeds = [w["seed"] for w in lback.worlds()]
    per_model = (len(lback.MODELS[0].scales) * lback.ITEMS + lback.SMOKE_ITEMS) * len(lback.ROLES)
    assert len(seeds) == len(set(seeds)) == len(lback.MODELS) * per_model
    smoke = [w for w in lback.worlds() if not w["counted"]]
    assert {w["scale"] for w in smoke} == {1} and all("-smoke/" in w["data_set"] for w in smoke)


@pytest.mark.parametrize("model", lback.MODELS, ids=lambda m: m.id)
def test_scale_one_has_the_entity_counts_of_the_committed_sample_population(model):
    committed = {
        "vehicle-identification": "vehicle-identification.population.json",
        "fraud-v04": "fraud-in-public-procurement-v04.population.json",
    }[model.id]
    sample = json.loads((SAMPLES / committed).read_text())
    pop = lback.population(model, lback.SMOKE_SCALE, 7)
    assert {t: len(v) for t, v in pop["entities"].items()} == {t: len(v) for t, v in sample["entities"].items()}
    assert {r["node"] for r in pop["relations"]} == {r["node"] for r in sample["relations"]}


@pytest.mark.parametrize("model", lback.MODELS, ids=lambda m: m.id)
def test_a_population_is_the_same_for_the_same_seed_and_scales_its_entities(model):
    big = model.scales[1]
    a, b = lback.population(model, big, 99), lback.population(model, big, 99)
    assert lback.canonical(a) == lback.canonical(b)
    one = lback.population(model, 1, 99)
    for t, names in a["entities"].items():
        if t != "TimeStep":
            assert len(names) == big * len(one["entities"][t])


def test_vehicle_identification_reports_name_the_region_of_their_object():
    pop = lback.population(lback.MODELS[0], 10, 5)
    rel = {(r["node"], r["args"][0]): r["value"] for r in pop["relations"]}
    for p in pop["entities"]["Report"]:
        assert rel[("ReportedRegion", p)] == rel[("Location", rel[("ReportedObject", p)])]
    assert pop["entities"]["TimeStep"] == ["T0", "T1"]


def test_fraud_v04_relations_follow_the_rule():
    pop = lback.population(lback.MODELS[1], 5, 11)
    ent = pop["entities"]
    by = {}
    for r in pop["relations"]:
        by.setdefault(r["node"], {})[tuple(r["args"])] = r["value"]
    for c in ent["Procurement"]:
        parts = {e for e in ent["Enterprise"] if by["isParticipantIn"][(e, c)] == "true"}
        assert len(parts) == lback.FRAUD_PARTICIPANTS
        assert by["hasWinnerOfProcurement"][(c,)] in parts
        assert sum(by["isMemberOfCommittee"][(p, c)] == "true" for p in ent["Person"]) == lback.FRAUD_COMMITTEE
        assert by["isProcurementFinished"][(c,)] in ("true", "false")
    responsible = Counter(e for (p, e), v in by["isResponsibleFor"].items() if v == "true")
    assert set(responsible) == set(ent["Enterprise"]) and set(responsible.values()) == {1}
    same = by["livesAtSameAddress"]
    assert len(same) == len(ent["Person"]) ** 2  # every pair given, false pairs included
    for (a, b), v in same.items():
        assert v == same[(b, a)]
        assert not (a == b and v == "true")
    partners = Counter(a for (a, b), v in same.items() if v == "true")
    assert set(partners.values()) <= {1}  # pairs of housemates, no more


def test_write_populations_lists_each_file_with_its_sha256(tmp_path):
    rec = lback.write_populations(tmp_path)
    assert rec["base"] == lback.BASE and len(rec["worlds"]) == len(lback.worlds())
    for w in rec["worlds"]:
        data = (tmp_path / w["file"]).read_bytes()
        assert hashlib.sha256(data).hexdigest() == w["sha256"]
    assert json.loads((tmp_path / "populations.json").read_text()) == rec


def test_the_rule_uses_only_its_own_generator():
    """A population depends on its seed alone, not on the global random state."""
    random.seed(1)
    a = lback.canonical(lback.population(lback.MODELS[1], 2, 3))
    random.seed(2)
    assert lback.canonical(lback.population(lback.MODELS[1], 2, 3)) == a


EXAMPLES = ROOT / "examples" / "mebn"


def test_the_vehicle_identification_template_order_is_the_plans_rule():
    """Worked by hand from the six stated arcs: MTI, TerrainType and Weather have no stated parent; MTI is first by name,
    then TerrainType, which frees GISReport and ObjectType; ObjectType frees Speed; Weather then frees ImageTypeReport."""
    assert lback.template_order(lback.MODELS[0], EXAMPLES) == [
        "MTI", "TerrainType", "GISReport", "ObjectType", "Speed", "Weather", "ImageTypeReport",
    ]  # fmt: skip


@pytest.mark.parametrize("model", lback.MODELS, ids=lambda m: m.id)
def test_every_stated_arc_goes_forward_in_the_template_order(model):
    from mebn_learning.coverage import analyse_file

    order = lback.template_order(model, EXAMPLES)
    position = {v: i for i, v in enumerate(order)}
    cov = analyse_file((EXAMPLES / model.mtheory).with_suffix(".owl"))
    given = {r["node"] for r in lback.population(model, 1, 0)["relations"]}
    assert not set(order) & given  # relations given as data are no templates
    for arc in cov.stated_arcs:
        child, parent = (side.strip().split("(")[0] for side in arc.label.split("<-"))
        if child in position and parent in position:
            assert position[parent] < position[child], arc.label


def test_the_mechanical_targets_are_the_variables_with_a_stated_arc():
    vi = lback.mechanical_targets(lback.MODELS[0], EXAMPLES)
    assert vi == ["TerrainType", "GISReport", "ObjectType", "Speed", "Weather", "ImageTypeReport"]  # MTI has none
    fraud = lback.mechanical_targets(lback.MODELS[1], EXAMPLES)
    # hasToChangeCommittee's only arc names a parent the distribution never uses, so coverage leaves it out
    assert "hasToChangeCommittee" not in fraud and len(fraud) == 14


def test_startrek_meets_the_exactness_condition_of_the_two_pass_sampler():
    """The research lead's condition for option (a) (#2567): no context of StarTrek reads a descendant of ItExists, and
    the MFrags of ItExists and its ancestors read only relations given as data in their contexts."""
    check = lback.context_check(EXAMPLES / "StarTrek" / "StarTrek.owl", "ItExists")
    assert check["descendants"] == ["SRClass", "SRDistance"]
    assert check["ancestors"] == ["ZoneEShips", "ZoneFShips", "ZoneNature"]
    assert len(check["contexts"]) == 12 and check["reads_descendant"] == []
    by_name = {r["context"]: r for r in check["contexts"]}
    for node, contexts in check["ancestor_mfrag_contexts"].items():
        for c in contexts:
            assert set(by_name[c]["reads"]) <= {"StarshipZone"}, (node, c)  # a relation given as data
    read = set().union(*(r["reads"] for r in check["contexts"]))
    assert read == {"IsOwnStarship", "ItExists", "StarshipZone", "Subject"}
