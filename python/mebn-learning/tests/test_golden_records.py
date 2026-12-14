"""The records of small development runs are byte-identical to those main's pair-matrix grounding wrote (#1844),
and do not depend on the number of jobs."""

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))

import golden_records

from mebn_learning import confirm
from mebn_learning.seeds import SeedPlan


def test_records_equal_the_golden_file_written_before_the_grounding_change():
    got = golden_records.dump(golden_records.collect())
    assert got == golden_records.GOLDEN.read_text()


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
