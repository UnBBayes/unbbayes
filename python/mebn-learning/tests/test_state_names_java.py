"""#3013 end to end: ``export --data`` names the states after the values in the tables, and ``query --mapping`` on the file it wrote gives
the learner's own posterior, with the values' own words.

It skips without ``$MEBN_LEARNING_CLASSPATH``, so it runs in the bridge jar's job, as test_imported_query_java.py. The naming itself is
tested in Java (StateNamesTest)."""

from __future__ import annotations

import json
import os
from pathlib import Path

import pytest

from mebn_learning import cli

pytestmark = pytest.mark.skipif(
    not os.environ.get("MEBN_LEARNING_CLASSPATH"), reason="needs the Java side ($MEBN_LEARNING_CLASSPATH)"
)

IMPORTED = Path(__file__).resolve().parents[3] / "modules/unbbayes.learning.mebn/src/test/resources/imported"


def test_the_exported_file_answers_in_the_words_of_the_data(tmp_path):
    theory = json.loads((IMPORTED / "theory.json").read_text())
    odd = ["Unknown", "São Paulo", "inactive", "sao paulo", "3", "if", "a = 1 ] else", "other"]
    labels = {
        a["name"]: [odd[(i + k) % len(odd)] for k in range(a["r"])] for i, a in enumerate(theory["schema"]["attrs"])
    }
    # "inactive" comes second: MEBN 1.23.1, which the bridge jar of 0.3 has, reads a small i there as an "if"
    labels["Region.Weather"] = ["São Paulo", "inactive"]
    # it is observed below, and PowerLoom, which holds the findings, has a class of that name
    labels["Region.TerrainType"][:2] = ["Unknown", "Assert"]
    (tmp_path / "labels.json").write_text(json.dumps(labels), encoding="utf-8")
    ubf, mapping, out = tmp_path / "m.ubf", tmp_path / "mapping.json", tmp_path / "answer.json"
    argv = ["export", str(IMPORTED / "theory.json"), str(ubf), "--data", str(tmp_path), "--mapping", str(mapping)]
    assert cli.main(argv) == 0

    q = next(
        q for q in json.loads((IMPORTED / "findings.json").read_text())["queries"] if q["attr"] == "Region.Weather"
    )
    ask = ["query", str(ubf), str(IMPORTED / "findings.json"), "--node", q["attr"], "--entity", q["entity"]]
    ask += ["--observe", "Region.TerrainType", "--out", str(out)]
    assert cli.main(ask) == 1  # which state is number 1? the file alone doesn't say
    assert not out.exists()
    assert cli.main([*ask, "--mapping", str(mapping)]) == 0
    got = json.loads(out.read_text(encoding="utf-8"))["queries"][0]
    assert got["probabilities"] == pytest.approx(q["expected"], abs=1e-6)
    assert got["values"] == labels["Region.Weather"]
    assert got["states"] == ["Sao_Paulo", "Inactive"]
    states = json.loads(mapping.read_text(encoding="utf-8"))["attributes"]["Region.Weather"]["states"]
    assert [(s["written"], s["value"]) for s in states] == list(zip(got["states"], got["values"], strict=True))


def test_the_mapping_names_the_values_that_became_other(tmp_path):
    """From the user's own tables: check-data, learn, export."""
    src, run = tmp_path / "mine", tmp_path / "run"
    src.mkdir()
    dest = ["São Paulo"] * 9 + ["other"] * 8 + [*"aaaaaaabbbbbbccccc", "東京", "東京", "Zürich"]
    rows = [f"{i},{d},{'yes' if i % 3 else 'no'}" for i, d in enumerate(dest)]
    (src / "Flight.csv").write_text("\n".join(["id,dest,late", *rows]) + "\n", encoding="utf-8")
    (src / "database.json").write_text(json.dumps({"tables": {"Flight": {"primary_key": ["id"]}}}))
    assert cli.main(["check-data", str(src), str(run)]) == 0
    assert cli.main(["learn", str(run / "data"), "--out", str(run)]) == 0
    mapping = run / "mapping.json"
    argv = ["export", str(run / "theory.json"), str(run / "m.ubf"), "--data", str(run / "data")]
    assert cli.main([*argv, "--mapping", str(mapping)]) == 0
    states = json.loads(mapping.read_text(encoding="utf-8"))["attributes"]["Flight.dest"]["states"]
    assert [(s["value"], s["written"], s.get("merged")) for s in states] == [
        ("São Paulo", "Sao_Paulo", None),
        ("a", "a", None),
        ("b", "b", None),
        ("c", "c", None),
        ("other", "value_other", None),
        ("other", "other", {"different": 2, "rows": 3, "values": ["東京", "Zürich"]}),
    ]
