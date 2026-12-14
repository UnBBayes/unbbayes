# The evaluation plan's freeze

`evaluation-plan.md` is the pre-registered evaluation plan of the MEBN Learning project. This page
is the record of its freeze, the rule for changing it, and the list of deviations and readings.
Issues: #1719 (the confirmation run) and #1721 (the release).

| version | date | SHA-256 of `evaluation-plan.md` | commit on `main` | what |
|---|---|---|---|---|
| 1.0 | 13 December 2026 (14 December UTC) | `871afdbc09f8a63f6ecb9cc6b2850ce5892ddba7445a35fb8f617a04f75a470d` | `7d7fa59acf53e30858cf18bf62e046f33d0bf756` (#1755) | the freeze, after Rommel's approval of that day; he confirmed its four later rows after the freeze (#1719) |
| 1.1 | written 13 December 2026; in force since its merge on 14 December 2026 UTC | `2c4aa8463310fe251006ca25372fdb3d4c0791e28146bd3ec419be91beb4265f` | `e3bf858de6c791c5c6310ffa000032b9e5ddf0fc` (#1791) | amendment 1, after the review of the hand-over (#1755): seeds derived from the run-freeze commit; the run freeze and the seal told apart; the brief rehearsed before the run freeze. Rommel approved it before the merge (#1719) |

The text of a version is the file at its commit. For version 1.0, this prints the hash of the table,
from anywhere in a clone that has the history:

```bash
git cat-file blob 7d7fa59acf53e30858cf18bf62e046f33d0bf756:python/mebn-learning/docs/evaluation-plan.md | shasum -a 256
```

No confirmation data existed at either version.

## Check it

From this folder:

```bash
shasum -a 256 -c evaluation-plan.sha256
```

`tests/test_evaluation_plan_freeze.py` makes the same check in CI. `.gitattributes` in this folder
turns off end-of-line conversion for the two files, so a checkout has the same bytes on every system.

## Two freezes, and a seal

The **plan freeze** (this page) fixes the hypotheses, the data, the systems, the measures, the
thresholds and the analysis. The **run freeze** comes later, before the confirmation run of each
part of the study: one commit holds the code, the prompts, the exact models, the list of data sets
and the version of the plan. It is the commit that the merge of the run-freeze pull request creates
on `main`, and someone other than the author of the frozen code merges it (plan, section 1, rule 1).
For the named domains a **seal** follows the run freeze: a later commit holds the hash of the sealed
confirmation domains, merged before any model is asked about them.

## Changing the plan

A change after version 1.0 is an **amendment**, made in one pull request:

1. edit `evaluation-plan.md`: a new version number at the top, and a dated row in its section 11
   with the reason and with whether any confirmation data existed when the change was made;
2. write the new hash to `evaluation-plan.sha256` (`shasum -a 256 evaluation-plan.md`);
3. add a row to the table above, and the version with its hash to `VERSIONS` in the test. The rows
   of earlier versions stay;
4. the test fails until the plan, the sidecar, this page and `VERSIONS` agree;
5. after the merge, add the merge commit of the new version to the table and to `PINS` in the test. A
   pull request cannot know its own merge commit, so the first pull request after the merge does it,
   and the next amendment at the latest: the test asks for the pin of every version but the newest.

**What the reviewer of such a pull request checks.** The diff only adds: a version, a hash, a pin, a
row of the table, a row of section 11 of the plan. A version, hash, pin or row that exists never
changes. A pull request that changes one is refused, whatever its reason: the way to correct a frozen
text is a new version.

**What the test adds to that check.** In a clone with history it reads the text of each version at its
pinned commit, compares the hash, and requires the commit to be on `main`. So a version cannot be
rewritten in place by changing the text, the sidecar, this page and `VERSIONS` together, and a pin
cannot be moved to a commit of the pull request itself. CI is such a clone: the test job of
`.github/workflows/mebn-learning.yml` checks out the whole commit graph (`fetch-depth: 0` with
`filter: blob:none`, so file contents are fetched only when read). There the test fails when a pinned
commit or the remote's `main` is missing; it is skipped only in a local clone without history.

Three things are named in the plan as not fixed yet, each to be fixed by an amendment before the data
it concerns are seen: which real databases enter (section 2.3), the list of published models of C-pub
(section 2.2), and the larger open-weight model (section 3.3). The brief for the authors of C-indep
(section 2.2) is fixed by the run freeze of the named domains.

## Seeds that do not exist before the run freeze

Plan, section 1, rule 2, since version 1.1: the base seed of a confirmation data set *S* is the first
eight hexadecimal digits, read as an integer, of the SHA-256 of the text `<c>:<S>` in UTF-8, where
`<c>` is the SHA of the run-freeze commit of the part *S* belongs to, as 40 lower-case hexadecimal
digits. Item *i* of the data set, counted from 0, uses base + *i*.

```python
import hashlib


def seed_base(run_freeze_commit: str, data_set: str) -> int:
    return int(hashlib.sha256(f"{run_freeze_commit}:{data_set}".encode()).hexdigest()[:8], 16)
```

Nobody picks the SHA of a merge, so nobody picks a seed. And because the seeds follow from the commit
that freezes the code, nobody can generate confirmation data, or run on them, while the code can
still change. Development runs use seeds of their own (for example `--seed0 8200000`), which are
pilot data.

Examples for checking an implementation, with an invented commit,
`0123456789abcdef0123456789abcdef01234567`. They register nothing:

| *S* | base seed |
|---|---|
| `G-main/200` | 3194605989 |
| `G-shift/200` | 200889611 |
| `C-indep/areas` | 1939927546 |

A base seed can be close to 2^32, so base + *i* can pass it; `numpy.random.default_rng`, which the
package uses, takes such a seed. The run freeze lists every *S* it uses; the report gives the commit
and the base seeds. If a part is frozen more than once, every freeze and what was run on it is
reported.

Version 1.0 derived the seeds from the plan's hash, so anyone could compute them before the code was
frozen. The review of #1755 found it. No seed of that rule was used.

## The two rehearsal areas

Plan, section 2.2, since version 1.1: the authors of the confirmation domains get areas drawn from
the 21 sections of the United Nations' industrial classification (ISIC, revision 4, lettered A to
U). Two sections are set apart for trying and rehearsing the authors' brief before the run freeze,
and they are never test areas. They are the sections whose letters give the two smallest SHA-256
values of the text `<h>:C-indep/rehearsal:<letter>`, where `<h>` is the hash of version 1.0 above:
**J and C**. The eight test areas are drawn from the other 19 after the run freeze, so nobody knows
them before it.

## Deviations and readings

Rule 8 of the plan: deviations are listed in the report with the reason and with whether they were
made before or after seeing confirmatory data. They are recorded here when they are made, together
with the readings of passages where the plan's text leaves two meanings open. None of them changes
the plan's text, so none changes its hash. A reading enters the text with the next amendment of the
part it concerns.

An entry of this section, once merged, never changes; a correction is a new entry that names the one
it corrects. A reviewer refuses a pull request that rewords or removes an entry: the report must list
each deviation as it was made.

1. **Deviation 1 (14 December 2026 UTC; no confirmatory data existed).** Steps 2 and 3 of section 9
   change places: the run of H1, H2 and H6 on generated data comes before the early check of the
   export, H9 on five hand-checked theories.
   - Why: no test, threshold or stopping rule of H1, H2 or H6 uses the outcome of that check. A failed
     export limits the export; a refuted H1 stops the track. The release plan puts the export work in
     release 0.2.0.
   - Condition: until the check is done, no release text says that a learned theory runs in UnBBayes.
   - Recorded first on [#1719](https://github.com/UnBBayes/unbbayes/issues/1719#issuecomment-7684838642).
2. **Reading (14 December 2026 UTC; none existed): resampling seeds.** Section 1, rule 2 speaks of
   the seeds of data sets. The resampling seed of each registered table is derived in the same way,
   from a name that the run freeze lists (for example `bootstrap/H1`), so nobody chooses it either.
   Recorded first on #1719, same comment.
3. **Reading (14 December 2026 UTC; none existed): Holm's correction.** Section 1, rule 6 takes the
   primary tests of one study as one family. So the corrected verdicts come with the report of the
   whole first study. The report of a part gives the uncorrected intervals and says so, and for each
   primary test the code keeps the share of resamples on the wrong side of its threshold. Recorded
   first on #1719, same comment.
4. **Reading (14 December 2026 UTC; none existed): theories for H6.** Section 8 counts 200 theories
   for H6, and section 2.1 gives no count for G-shift and G-out. The run freeze states 200 for both.
   Recorded first on #1719, same comment.
5. **Reading (14 December 2026 UTC; no real database had been loaded): "ties by name".** Section 2.3
   orders the tables of a real database "from referenced to referencing, ties by name".
   - At each step the next table is the first by name among those whose referenced tables are already
     placed. It is not an order level by level.
   - Names are compared by Unicode code point, with no locale.
   - Every declared reference counts, also one that is not used as a relation afterwards. A table's
     reference to itself does not count.
   - When no table is ready, the references that are left form a cycle, and the first remaining table
     by name is placed.
   - The primary analysis of a registered run uses no `"order"` list.
   - Recorded first on [#1776](https://github.com/UnBBayes/unbbayes/pull/1776#issuecomment-7684842948);
     `loaders.md` has the rule as the package applies it.
