"""The records of small development runs are byte-identical to those main's pair-matrix grounding wrote (#1844),
and do not depend on the number of jobs."""

import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))

import golden_records
import pytest

from mebn_learning import confirm
from mebn_learning.seeds import SeedPlan


def _equal(a, b, path, problems):
    """Discrete values exactly; floats within an absolute 1e-9 plus a relative tolerance chosen by the kind of field."""
    if isinstance(a, dict) and isinstance(b, dict) and a.keys() == b.keys():
        for k in a:
            _equal(a[k], b[k], f"{path}/{k}", problems)
    elif isinstance(a, list) and isinstance(b, list) and len(a) == len(b):
        for x, y in zip(a, b):
            _equal(x, y, path + "[]", problems)
    elif isinstance(a, float) and isinstance(b, float):
        rtol = (
            golden_records.RTOL_NOISY_OR
            if path.rsplit("/", 1)[-1] in golden_records.NOISY_OR_FIELDS
            else golden_records.RTOL
        )
        if abs(a - b) > 1e-9 + rtol * max(abs(a), abs(b)):
            problems.append(path)
    elif a != b or type(a) is not type(b):
        problems.append(path)


@pytest.mark.timeout(900)  # long on a loaded 2-core runner; the suite's default of 300 s (#2016) is too tight for it
def test_records_equal_the_golden_file_written_before_the_grounding_change():
    """Byte for byte on the named reference platform, where the golden file was written by main's code. Elsewhere (R18) the libm differs in the
    last digits of the log-ML sums (about 1e-11) and of the noisy-or fits (Nelder-Mead; their fields get 1e-4 wherever they occur): the discrete
    fields must still be equal and the floats within a tolerance per kind. That main's code and this change give the
    same bytes on Linux was shown on CI for Python 3.11 and 3.13 (#1845)."""
    text = golden_records.dump(golden_records.collect())  # NaN cannot occur: dump refuses it (allow_nan=False)
    if confirm.is_reference_platform():
        assert text == golden_records.GOLDEN.read_text()
        return
    got = json.loads(text)  # like with like: both sides went through JSON
    golden = json.loads(golden_records.GOLDEN.read_text())
    assert golden.keys() == got.keys()
    problems: list = []
    for name in golden:
        _equal(golden[name], got[name], name, problems)
    assert not problems, sorted(set(problems))[:10]


def _records(jobs):
    plan = SeedPlan(dev_seed0=8400000)
    h1 = confirm.h1(plan, theories=4, sizes=(20, 40), resamples=100, test_sizes=(20, 40), jobs=jobs)
    h2 = confirm.h2(
        plan,
        theories=4,
        sizes=(20, 40),
        resamples=100,
        recovery_size=40,
        gain_sizes=(20, 40),
        false_gate_from=20,
        jobs=jobs,
    )
    return h1.records, h2.records


def test_records_are_the_same_with_one_job_and_with_two_jobs():
    assert _records(1) == _records(2)


def test_h6_records_are_the_same_with_one_job_and_with_two_jobs():
    plan = SeedPlan(dev_seed0=8400000)
    one = confirm.h6(plan, theories=2, size=30, resamples=100, jobs=1)
    two = confirm.h6(plan, theories=2, size=30, resamples=100, jobs=2)
    assert [r.records for r in one] == [r.records for r in two]


def test_the_tolerance_is_set_by_kind_of_field_not_by_data_set():
    problems: list = []
    slight = {"a": [{"gain": 1.0, "other": 1.0}]}
    _equal(slight, {"a": [{"gain": 1.00001, "other": 1.0}]}, "x", problems)  # a noisy-or field, anywhere
    assert not problems
    _equal(slight, {"a": [{"gain": 1.0, "other": 1.00001}]}, "x", problems)  # anything else stays at 1e-9
    assert problems == ["x/a[]/other"]


def test_h6c_confirm_records_are_the_same_with_one_job_and_with_two_jobs():
    plan = SeedPlan(dev_seed0=8400000)
    one = confirm.h6c(plan, theories=2, size=30, resamples=100, jobs=1)
    two = confirm.h6c(plan, theories=2, size=30, resamples=100, jobs=2)
    assert one.records == two.records
