# The evaluation plan's freeze

`evaluation-plan.md` is the pre-registered evaluation plan of the MEBN Learning project. This page
is the record of its freeze, the rule for changing it, and the list of deviations and readings.
Issues: #1719 (the confirmation run) and #1721 (the release).

| version | date | SHA-256 of `evaluation-plan.md` | commit on `main` | what |
|---|---|---|---|---|
| 1.0 | 13 December 2026 (14 December UTC) | `871afdbc09f8a63f6ecb9cc6b2850ce5892ddba7445a35fb8f617a04f75a470d` | `7d7fa59acf53e30858cf18bf62e046f33d0bf756` (#1755) | the freeze, after Rommel's approval of that day; he confirmed its four later rows after the freeze (#1719) |
| 1.1 | written 13 December 2026; in force since its merge on 14 December 2026 UTC | `2c4aa8463310fe251006ca25372fdb3d4c0791e28146bd3ec419be91beb4265f` | `e3bf858de6c791c5c6310ffa000032b9e5ddf0fc` (#1791) | amendment 1, after the review of the hand-over (#1755): seeds derived from the run-freeze commit; the run freeze and the seal told apart; the brief rehearsed before the run freeze. Rommel approved it before the merge (#1719) |
| 1.2 | written 14 December 2026 (15 December UTC); in force since its merge | `c4d113f117bc714c4354cf6957ba05e5d05ff140b10f250bf13da4886efbb547` | `7ea3f64ac4eeb82ea55c8e2d408223cf2b3771bb` (#1920) | amendment 2, after Rommel's remark that the theories being built are small and simplified and his decision of 14 December 2026 (#1761): the learn-back set (section 2.6), three measures of usefulness (section 4), the rules of a second brief (C-rich, section 2.2), threats T16 and T17. It adds no hypothesis and no bar and changes nothing that H1 to H10 use. Merged only with Rommel's agreement to its text (#1909) |
| 1.3 | written 15 December 2026 (UTC); in force since its merge | `4dce8eb782d98923311adc39cd61decc31fc1eab669f4113717600d0b8c8853c` | `8f29d3945155903a76e8dc36d7edb34274a7fdf0` (#2013) | amendment 3, after Rommel's approval of benchmark B1 on 15 December 2026 (#1982), its pilot on OWL2Bench and a development study of the contexts named where none was planted: the set B1 (section 2.7), its arms (section 3.4), four measures (section 4), hypothesis H11 with three primary tests and their bars (section 5), threats T18 to T21. It changes nothing that H1 to H10 use. Rommel agreed to its text on 15 December 2026, with the development numbers in H11's "Pilot" field (#1982) |
| 1.4 | written 16 December 2026 (UTC); in force since its merge | `0e5c641f34653b3d72036bfcaeb33e2ddbf572d04af567e55bbee2d41baed421` | `763ddcb18da9a90c23792fcb0f43f989ea0c022c` (#2136) | amendment 4, the size cap of H9 that reading R27 (entry 34) asked for: each drawn query is sized before any query runs, by build and triangulation only, with no table, no inference and no posterior seen; the size is the largest clique of the triangulated network, in cells; a query above L is redrawn, and the redraws are counted and reported; H9's claim narrows to queries whose largest clique is at most L cells; L is fixed in the run freeze from the frozen harness's measurement (#2127). No bar changes. Rommel's decision, verbatim, recorded by the Chief of Staff on issue #2076 (https://github.com/UnBBayes/unbbayes/issues/2076#issuecomment-7759636881): "B", on 16 December 2026 at 04:50 UTC, answering the Uber TL's question of 03:51 UTC (https://github.com/UnBBayes/unbbayes/issues/2076#issuecomment-7758547533), whose option (b) is this cap |
| 1.5 | written 22 December 2026 (UTC); in force since its merge | `c0cff724abdb3093e2c3e4dc8dd24987af36b7a20e7cd9f1b88cf81d3eb4926a` | `2bc6ead26401dac1d6e6263e21bba90e6f026036` (#2411) | amendment 5, the authors of C-indep after Rommel's decision of 21 December 2026 (#2409), verbatim: "gemini and local". Block G is Gemini (Google) through Google's API, block O `gpt-oss:20b` (OpenAI), block M `muse-glimmer-1.5:30b` (Meta) in place of block X, N and Q unchanged; nobody writes a block by hand; `llama3.2` and `muse-glimmer-1.5:30b` are not scored on block M; tier M is three models of three makers and the rule for a model of 70 billion parameters or more is dropped; no second-lab frontier elicitor (sections 2.2, 2.4, 3.3, 6, 8). No bar and no hypothesis changes. Merged only with Rommel's agreement to its text (#2409) |
| 1.6 | written 22 December 2026 (UTC); in force since its merge | `ce865ca1cc3ce07d930ae2600760be8171738e0d4614cf29e34678228c29b29b` | `d529cfba4f350e84f49b2ea0bcc924a721221837` (#2417) | amendment 6, H5's real databases fixed by the licence rule of section 2.3 after Rommel's decision of 21 December 2026 (#1984), verbatim: "apply the licence rule". No licence was found for the classic four, so rel-f1, rel-arxiv and rel-stack enter, with the duties on derived files (rel-stack's share-alike). H5's bar is spelled out for three databases and is unchanged. No real database had been downloaded or loaded |
| 1.7 | written 22 December 2026 (UTC); in force since its merge | `141e046b9c15ed753faa97821bba40b289c5226f6ab7050fdfd2cb86c4e1e36a` | `d58ba540637ce0255052d7ce84ef31d427a5eb57` (#2462) | amendment 7, the cell prior `CELL1` as a secondary form for H3, H4, H5, H10 and H11, after Rommel's decision of 22 December 2026 (#2002), verbatim: "go with your recommendations on all three". No primary test or bar changes; baselines keep their settings; H1, H2, H6, H7, H8 and H9 keep A0, and B1's learner is set to A0. `CELL1` is the learner's default from release 0.5.0, stated as resting on development data |
| 1.8 | written 22 December 2026 (UTC); in force since its merge | `4f434952dcba34fd5259beaf8eaaf1f3fee58e4de1586cf87c5557a7192b3451` | to be added by the first pull request after its merge (step 5 of "Changing the plan") | amendment 8, H5's databases need at least one attribute template after the registered preprocessing, after Rommel's decision of 22 December 2026 (#1984), verbatim: "A". rel-arxiv keeps none and leaves the list; rel-salt takes its place, with rel-trial next by the same rule. H5 stays at three databases and its bar is unchanged |

The text of a version is the file at its commit. For version 1.0, this prints the hash of the table,
from anywhere in a clone that has the history:

```bash
git cat-file blob 7d7fa59acf53e30858cf18bf62e046f33d0bf756:python/mebn-learning/docs/evaluation-plan.md | shasum -a 256
```

No confirmation data existed at either version.

None existed when version 1.2 was written.

When version 1.3 was written, the confirmation runs of H1, H2 and H6 had been made (#1719) and the research lead had
read their reports. No confirmation data of benchmark B1 existed, and no seed of B1 exists before its run freeze. The
amendment concerns B1 only and changes nothing that H1 to H10 use.

When version 1.4 was written, development runs of H9 had been seen (#2053, #2068, #2076) and no confirmatory data
of H9 existed. Confirmatory data of H1, H2 and H6 existed; the amendment concerns H9 only. On the development run of
`G-main/200`, 1 query of 1000 did not fit (h9-12 case-00 q3, largest clique 1,162,261,467 cells), and a query of
387,420,489 cells peaked at 19.33 GB of resident memory, one process per query [these two figures are unverified
and not relied on: they don't come from the committed development cases, and their generation can't be identified;
entry 48]. These are development figures, not
L: L is the largest number of cells such that every development query at or under it stayed under 20.00 GB of peak
physical footprint (reading R27) in the frozen harness's measurement, rounded down to two significant figures, and
it is written in the run freeze.

When version 1.5 was written, no C-indep domain had been written and no elicitor or learner had seen one; the
brief had not been rehearsed. The amendment changes who writes the domains and which elicitor is scored on which
block, and nothing that the other sets or hypotheses use.

When version 1.6 was written, no real database had been downloaded or loaded, and no H5 data existed. The
amendment fixes the list of section 2.3 by its licence rule and changes no bar.

When version 1.7 was written, H1, H2, H6 and H9 had been run under A0, and no confirmatory data of H3, H4,
H5, H10 or H11 existed. The amendment adds a secondary form of the arms and changes no primary test or bar.

When version 1.8 was written, the three databases of version 1.6 had been downloaded and dry-loaded (#2425),
with no learning and no score, and rel-salt had not been downloaded. The amendment adds an eligibility check: a
dry load that reads the tables through a declaration file fixed before it, applies §2.3's value rules (columns with
one value, numeric columns with at most six values) and splits, learns and scores nothing. It changes no bar.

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

Since version 1.2 three more are open, each to be fixed before the data it concerns exist: the run record of
the learn-back demonstration (section 2.6, before any learner runs on its data); the hypothesis that the set
C-rich will test, with its bars and the number of its domains (section 2.2, by an amendment made after that
demonstration and before the first C-rich domain is written); and the brief of C-rich (section 2.2, by its
run freeze).

Since version 1.3 two more are open: the run freeze of benchmark B1, which fixes its harness, the generator with its
options and the pool of universities before any confirmation seed of B1 exists (section 2.7); and a second ontology,
chosen by an amendment before its data are seen (section 2.7).

Since version 1.4 one more is open: L, the size cap of H9's queries, fixed in the run freeze from the frozen
harness's measurement on development data (section 5, H9).

Since version 1.5 one is closed: the larger open-weight model of section 3.3 is `muse-glimmer-1.5:30b`, named by
amendment 5 in place of a rule. The Gemini model of block G is fixed by a rule and recorded in the run freeze of
C-indep (section 2.2, rule 1).

Since version 1.6 another is closed: which real databases enter (section 2.3), fixed by amendment 6.

Since version 1.7 another is closed: the learner's prior over table cells. The registered arms keep A0's prior,
and `CELL1` is reported beside them as a secondary (section 3.1), fixed by amendment 7.

Since version 1.8 another is closed: a database enters H5 only if it keeps at least one attribute template
(section 2.3), fixed by amendment 8.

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

Entries 6 to 23 are the rulings made on #1719 for the measures of H1, H2 and H6 on generated
data. Issues, pull requests and code cite them by their tags: item 6a, item 6b, and R1 to R16. All
were made on 14 December 2026 UTC, before the run freeze of that part, so before any of its
confirmation seeds existed. The research lead, who made them, had seen no result of the confirmatory
measures on any seed, and for part C of H6 knew only the development run that the plan quotes. Items
6a and 6b and R1 to R11 were recorded first in
[this comment](https://github.com/UnBBayes/unbbayes/issues/1719#issuecomment-7685348798) (02:15 UTC),
R12 to R14 in
[this one](https://github.com/UnBBayes/unbbayes/issues/1719#issuecomment-7685770125) (02:40 UTC),
and R15 and R16 in
[this one](https://github.com/UnBBayes/unbbayes/issues/1719#issuecomment-7686361570) (03:15 UTC).

6. **Item 6a (reading): "as a parent" in H2.** The comparison arm "the context as a parent" is the
   parents A0 chooses without gate search, plus the subclass indicator of the child's type as one
   more parent. It can have three parents: the cap of two is a cap on the search. It is the arm of
   the pilot whose numbers set the bar of −0.005 nats, and the harder arm to match.
7. **Item 6b (reading): the size of H6's test worlds.** "G-shift at 200 root entities" is the
   training size, as every size in section 2.1 is. Each test world has 150 root entities, as in the
   pilot and in the development run of part C. By the same reading the test world of part C, on
   G-out at fan-in 12, has 150 root entities; that last sentence is recorded first here.
8. **R1 (reading): "refuted if any of these fails" (H2, H6).** A condition fails when it is not met.
   So H2 and each part of H6 end as supported or refuted, never as inconclusive. H1 has its own
   rule and can be inconclusive. Reason: the plan writes "wholly" where it means an interval wholly
   on the other side (H5, H8, H10), and it says so where an interval that includes 0 refutes (H3,
   H4, H7). H2 and H6 say "fails" with neither.
9. **R2 (reading): "at least 0.70" and "at most 5%" (H2 (a), H6 (C)).** Gate recovery, false gates
   and the false selection of the noisy-or are decided on the 95% interval of the pooled rate, as
   rule 5 decides every primary test. Recovery is supported if the lower end is at least 0.70. False
   gates and false selection are supported if the upper end is at most 0.05. The estimate is printed
   beside the interval. The sentences alone would also allow the estimate. This is the stricter
   reading, and it makes H2 harder to support. Another reading would be an amendment, made before
   the run freeze.
10. **R3 (reading): which average.** Slot F1 and the rates are pooled over the families of the
    resampled theories. Differences of log-likelihood and of excess log-loss are the mean per theory
    over the families the test names, then the mean over theories (rule 4: paired differences on the
    same data sets). "Pooled over the three sizes" is the mean of the three sizes' means, with
    theories resampled inside each size.
11. **R4 (reading): "ungated families" (H2 (a)).** Families with at least one planted parent and no
    planted gate, in every theory. False gates are tested at each of 50, 100, 200 and 500 root
    entities.
12. **R5 (reading): candidate slots.** Every typed path of length up to 2 to a template earlier in
    the order, the same for A0, `ONE` and `FLAT`. This is harder than the pilot, where a family had
    its planted slots and four others.
13. **R6 (reading): held-out worlds of H1 and H2.** A fresh world of the same theory with the same
    number of root entities, at fan-in 3.
14. **R7 (reading): H6, parts A and B.** The families are those whose planted table has a to-many
    parent. A0 searches gates here too, as section 3.1 defines it. `ONE` sees one random related
    instance in the test world as well. There is one test per test world.
15. **R8 (reading): a theory that gives no records.** It is dropped, counted and listed with its
    reason, and no other seed takes its place. For `G-out/noisy-or/200` the items are 0 to 199, and
    a theory that cannot take the mechanism is dropped in the same way.
16. **R9 (reading): random draws inside one item.** They use a stream derived from that item's seed.
    This concerns the related instances that `ONE` draws.
17. **R10 (reading): the p-value for Holm's correction (rule 6).** For a primary test it is
    min(1, 2(k + 1)/(B + 1)), where k is the number of resamples that are not on the claimed side of
    the test's threshold and B is 10,000. It is doubled because the uncorrected rule is a two-sided
    95% interval. A resample that lands on the threshold is on the claimed side where the test
    supports at the threshold ("at least", "at most") and is not where it does not ("above",
    "below"); that sentence was recorded first with R12 to R14.
18. **R11 (reading): H1 with gate search on one side.** H1 stays as registered: A0 searches gates,
    and `ONE` has no subclass column. The report also gives, as secondary outputs, H1 apart for
    theories with and without a planted gate, and A0 without gate search against `ONE`.
19. **R12 (ruling): in part C of H6, A0 is the registered arm.** Section 3.1 gives A0 gate search.
    So in part C A0 is learned as in the other tests, with at most two parents and gate search, and
    its held-out log-likelihood uses its gate. The development measure that existed when this was
    ruled learned it without gate search.
20. **R13 (reading): "the best table of a family" (H6 (C)).** The noisy-or is compared, by BIC, with
    the best of these tables: A0's own table for the family, with its parents and its gate; the
    table with no parent; and every table with one to-many parent, in each of its aggregations. That
    is the rule of the learner (`learn_theory` with the noisy-or candidate and a margin of 5 nats).
    For every family it counts, the confirmatory measure makes the learner's choice.
    - The families counted are the noisy-or child on G-out and, on G-shift, the families with a
      planted to-many parent for which a noisy-or candidate exists.
    - The development measure that existed when this was ruled left A0's own table out of the
      comparison. The development numbers in the plan's H6 paragraph come from that narrower
      comparison, and they stay what they are: a development run.
    - The margin of 5 nats does not change.
21. **R14 (ruling): what the frozen code writes.** Every record that a registered output needs is
    written by the code of the run freeze, so that no later code has to run on confirmation seeds.
    - For every data set, per theory and world: the realised mean number of related instances of
      each relation (section 2.1).
    - For H6, per family and fan-in: the part of A0's excess log-loss that falls on test groundings
      whose table row was fitted on fewer than 20 training groundings, and the share of test
      groundings on such rows. The default row of a gated table counts as a row.
    - For H6, the three training-data checks of Experiment 6, for each G-shift family with a planted
      to-many parent and for the noisy-or child on G-out: (1) the log marginal likelihood of the
      table over the count binned as 0, 1, 2, 3 or more, minus that of A0's table; (2) the log Bayes
      factor for adding "more related instances than the median" as a parent next to A0's parents;
      (3) the noisy-or's BIC gain over the best of the table with no parent and the tables with one
      to-many parent.
    - Check (3) and the two items before the checks are not optional. If porting checks (1) and (2)
      would hold the run freeze for long, the TL can leave these two out of the frozen run. The
      report then says that they were computed after the run freeze by later code, as a listed
      deviation. They carry no bar.
22. **R15 (ruling; it corrects the comparison of check (1) in R14): what the three checks of
    Experiment 6 compare.** The plan names the checks by the experiment, so each is computed as the
    pilot's code computes it (`pilot/exp6_fanin_shift/run.py`): in the form of its Part B for the
    noisy-or child on G-out, and in the form of its Part A for a G-shift family with a planted
    to-many parent. Where Part A did not compute a check, the form of Part B is applied to the
    planted to-many parent. The pilot's learner had no gate.
    - Check (1), the count table: the log marginal likelihood of the table over the count binned as
      0, 1, 2, 3 or more, minus the largest log marginal likelihood of a table with one parent on
      the same slot, over that slot's aggregations. Neither table has a gate. On G-out the count is
      that of the planted state over the planted slot. On G-shift the check is computed for each
      planted to-many parent whose aggregation is `ANY(v)`, with the count of state `v`, and the
      largest value is taken. It is null for a family whose planted to-many parents are all `MODE`.
    - What this corrects: R14 described check (1) as the count table "minus that of A0's table".
      The pilot does not compare with A0's table. Where A0's table has a second parent or a gate,
      the count table loses against it whatever the count does, and the check fires less often. The
      comparison with A0's own table, parents and gate, stays in the records under its own name,
      with the same count table, and the report gives it as an extra.
    - Check (2), the number of related instances: the log Bayes factor for adding "more related
      instances over the slot than the median" as one more parent of A0's own table. Both sides
      carry A0's parents and A0's gate (R12). The median is taken over all groundings of the
      child's type. On G-out the slot is the planted one. On G-shift it is each to-many slot among
      the parents A0 chose, and the largest value is taken; the check is null if A0 chose none.
    - Check (3) is as R14 says.
    - The report gives, for each of the two data sets, the share of families where a check is above
      0, which is the pilot's threshold, and for check (3) also above the registered margin of 5
      nats. A family where a check is null is left out of that check's share, and the report gives
      the number left out.
    - The allowance of R14 for checks (1) and (2) stands.
23. **R16 (ruling): what an H6 record says about its planted to-many parents.** Section 2.1 has H6
    analysed against the realised numbers of related instances, and a relation that joins types
    further apart reaches many more of them. So every family record of H6 names its planted to-many
    parents: the slot and the aggregation, and for the noisy-or child the slot and the counted
    state. For each of them it gives the mean number of related instances the slot reaches, in the
    training world and in each test world of the record.
    - The records meant are those of the G-shift families of parts A and B, the false-selection
      records of part C, and the record of the noisy-or child.
    - Without this, later code would have to generate the theories again from confirmation seeds
      to tell which relation a family's result belongs to.
24. **R17 (ruling): memory and time never change a setting or leave a theory out.** Ruled on 14
    December 2026 at 05:22 UTC on issue #1779, after the rehearsal of the run failed on memory
    (https://github.com/UnBBayes/unbbayes/issues/1779#issuecomment-7688536812). The research lead
    had seen no result of the confirmatory measures.
    - Every theory of every data set runs at the plan's sizes. No theory is skipped, cut short or
      dropped for memory or time, and no size, fan-in or path length is lowered.
    - Three ways out were offered and refused. Fewer root entities in the test worlds at fan-in 6
      and 12, and a cap on the path length for the G-shift test worlds: both change what H6
      measures, and the cap changes a registered setting. One job with peaks above 20 GB: it
      changes nothing in the measures, but it breaks the project's rule on memory.
    - The remedy is a change of the grounding code that keeps every number: the counts of a
      two-step path that goes forward and then back are computed without the matrix of pairs.
      Its conditions are a test that the new counts equal the old ones, and records that are the
      same byte for byte before and after, wherever the old code can run.
    - A command stopped for memory after the run freeze may be started again as it is, with the
      same commit and the same seeds, and with fewer jobs if needed. Nothing of the stopped run
      is read. A code change is a second run freeze.
    - The records do not depend on the number of jobs.
    - If a command cannot finish at the plan's sizes, the run stops. The remedy is then an
      amendment, never a quiet change.
    - Paths of three steps, which the G-large set has, are not covered by this ruling. They need
      their own look before G-large runs.
25. **R18 (ruling): one run on one named platform is the confirmation.** Ruled on 14 December
    2026 at 07:53 UTC on issue #1719, after a test gave last-digit differences between macOS and
    Linux (https://github.com/UnBBayes/unbbayes/issues/1719#issuecomment-7691537615). The research
    lead had seen no result of the confirmatory measures.
    - `run-freeze.md` names the reference platform before the run: the machine's architecture,
      the operating system with its version, and Python. The other packages come from the lock
      file of the frozen commit. `run.json` records what each command used, and a difference from
      `run-freeze.md` is a deviation that the report lists.
    - The records of that run are the registered results. No output of another platform replaces
      them.
    - On the reference platform the records are a function of the commit and the seeds: the same
      byte for byte with any number of jobs and at every start. A difference there is a failure,
      and the run stops.
    - A run on another platform is a reproduction, which the plan does not require. Every discrete
      field must be equal, and every real-valued field equal within a tolerance that
      `run-freeze.md` states before the run. The tolerance has an absolute and a relative part. It
      may differ by kind of field, because the noisy-or is fitted by an optimiser. It is set from
      development runs on the two platforms, and it stays small against the last digit the
      report prints. The report names the other platform and gives the number of fields compared
      and every difference.
    - A flip is a discrete field or a test decision that differs although the real-valued inputs
      agree within the tolerance. It is a reported difference, and the reference platform decides.
      It is not a failure, and it gives no ground for another run. The report lists each flip:
      data set, theory seed, family and field. If a flip changes the outcome of a registered
      test, the report says so wherever it states that outcome. Nothing is changed in the code
      after the run to make a flip go away.
26. **R19 (reading): what the first run on generated data holds, and "on the same data".** Ruled
    on 15 December 2026 at 02:12 UTC on issue #1779, while the data-set list of the run freeze was
    checked (https://github.com/UnBBayes/unbbayes/issues/1779#issuecomment-7720824460). No run
    freeze of that part existed, and the research lead had seen no result of the confirmatory
    measures.
    - Rule 1 puts a run freeze "before any confirmatory run of a part of the study". The work of
      step 3 of section 9, H1, H2 and H6 on generated data, has two parts.
    - The first part is the run freeze of #1779. It holds the primary tests of H1, H2 and H6, and
      every secondary output of the three hypotheses that their own data sets give. Its data sets
      are `G-main/10`, `G-main/20`, `G-main/50`, `G-main/100`, `G-main/200`, `G-main/500`,
      `G-shift/200` and `G-out/noisy-or/200`, with 200 theories each.
    - The second part holds the registered outputs that need other data sets or other systems:
      the two sensitivity settings of section 2.1, weak tables and rare subclass; the robustness
      tables of H1 and H2 on G-out, which are the five mechanisms at 50 and 200 root entities
      (exploratory); and the outside learners that section 3.2 gives to H1 and H2, which are hill
      climbing in pgmpy and in bnlearn, FactorBase if it runs and its authors agree, and SLIPCOVER
      with ProbLog `lfi`.
    - The second part gets a run freeze of its own before it runs, and its seeds come from that
      commit (rule 2).
    - "On the same data" (H2, secondary) and "on the same two tables" (section 3.2) mean the data
      sets of the second part. For the outside learners these are G-main as in the first part: the
      same six sizes, with 200 theories each. The package's learner and its flat baselines run on
      them again, and each outside learner is compared with them on the same data sets.
    - Reason: rule 2 wants that nobody can run a system on confirmation data while its code can
      still change. The data sets of the first part exist from its run freeze on, and the code
      that runs the outside learners is not in that freeze.
    - If an outside learner cannot run on all of them, the second run freeze says so before the
      run and takes the first items of each data set, in order. It never chooses among them.
    - The learner of the second part is the code of the first run freeze. If it has changed by
      then, the second run freeze lists every change, and the report gives each as a deviation.
    - The tests of H1, H2 and H6 and their verdicts are those of the first part alone. No number
      of the second part replaces a number of the first. Where the second part measures the same
      thing again on its own data sets, the report gives both and says which is which.
    - No verdict waits for the second part. If H1 is refuted, section 9 stops the track. The
      second part is then not run, and the report says so.
    - The split was written first on #1719 on 14 December 2026
      (https://github.com/UnBBayes/unbbayes/issues/1719#issuecomment-7685348798, end of its
      section 4). New in this ruling: the reading of "on the same data", the rule on the learner's
      code, and the full list.
27. **R20 (reading): the template-level structural Hamming distance (section 4).** Ruled with
    R19, in the same comment and under the same conditions. Section 4 defines the distance as
    "slots and gates added, missed or wrong" and gives it to H1 "to compare with the bar of the
    earlier note". That bar was a lower distance than the join-flattened baseline at equal data.
    - The distance between a learned family and the planted one is the smallest number of steps
      that turn one into the other. A step adds a slot or a gate, removes one, or corrects one.
    - A slot is its typed path and its attribute. Slots are paired one to one. Equal slots come
      first and cost nothing. Then each remaining planted slot is paired with a remaining learned
      slot of the same attribute over another path, which is one correction: this is the "wrong"
      slot. Every slot left over is one addition or one removal.
    - A gate on another subclass, or with the other sign, is one correction. A gate added or
      missed is one step.
    - The aggregation is not part of the distance. Aggregator accuracy reports it.
    - A0 is counted with slots and gates. `ONE` and `FLAT` state no gate: their distance counts
      slots only, and a planted gate is not counted against them. The report also gives A0's
      distance over slots alone.
    - The distance of a theory is the sum over its families. The report gives the mean over
      theories at each of the six sizes.
    - The comparison with the earlier bar is A0's distance, with gates, against `FLAT`'s at each
      size. This is the form least favourable to A0. It is a secondary output and carries no
      verdict.
    - What this asks of the records (R14): each family record of G-main names the slots that each
      arm chose, which are A0 with gate search, A0 without it, `ONE` and `FLAT`, and for A0 the
      aggregation of each. When this was ruled, a record held the three counts of each arm and
      the recovered slots. It did not say which slot was added, so a slot over another path could
      not be told from any other false parent.
    - The fields are written in a fixed order, so that the records stay the same byte for byte
      between runs (R18).
    - The allowance of R14 holds here too. If the new fields would hold the run freeze for long,
      the TL can leave them out. The distance is then computed after the run by later code, and
      the report lists that as a deviation. It carries no bar.
28. **R21 (deviation): a second run freeze of `h6c-confirm`, whose measure took the log of a
    probability that rounding had set to zero.** Ruled on 15 December 2026 at 03:33 UTC on issue
    #1779 (https://github.com/UnBBayes/unbbayes/issues/1779#issuecomment-7722420876; the count is
    in https://github.com/UnBBayes/unbbayes/issues/1779#issuecomment-7722426586). Confirmatory
    data existed: the five commands had run at the first run-freeze commit,
    `c34e46425635ed5321d8b09e946bdc58cc632d2a`. The research lead had opened no report, test file
    or record of any of them. He had read the hashes, each `run.json`, the script and the two log
    files of each command.
    - What the log showed. The error stream of `h6c-confirm` had two warnings: a division by zero
      in a logarithm, at the held-out log-loss of the fitted noisy-or, and an invalid value in a
      subtraction. The other four commands printed none.
    - The cause, from the code. The noisy-or gave the child's *on* state the probability
      `1 - (1 - leak) * (1 - q) ** c`, where `c` is the count of related instances. `leak` and `q`
      are kept inside 0.001 to 0.999. For a large count the product is below the rounding step of
      1.0, for example with `q` = 0.999 and `c` = 6, or with `q` = 0.95 and `c` = 13. The *on*
      state then got exactly 1 and every other state exactly 0, and a test entity in another state
      got a log probability of minus infinity. The exact value is finite, about -41 nats in the
      first example. Training is at fan-in 3 and the test world at fan-in 12, so it showed in the
      test and not in the fit.
    - Point 1. The registered measure is the exact log probability. The plan defines held-out
      log-loss as minus the mean log probability of the held-out values, and the learned model
      gives every state a positive probability. A record with a non-finite `excess_no`,
      `excess_with` or `difference` holds a value that the frozen code failed to compute. It is
      not a result.
    - Point 2. No theory is dropped for it (R8, R17). No value is clipped, replaced or left out of
      a mean.
    - Points 3 and 4. If no record of `G-out/noisy-or/200` had a non-finite `difference`, the
      primary tests of the first run would stand, and only secondary numbers would be computed
      again by later code. If one or more had, the benefit test of H6 (C) of that run has no valid
      interval, what the code printed for it is not the registered verdict, and the verdict comes
      from a second run freeze of `h6c-confirm`.
    - The count, made with the ruling by a script that prints how many values are missing and no
      value. Of the 200 records of `G-out/noisy-or/200`, 2 have a non-finite `excess_no`, and 1 has
      a non-finite `difference` and `excess_with`. In `tests.json` the benefit test lacks its
      estimate and the upper end of its interval. The false-selection test lacks nothing. So
      point 4 applies.
    - Point 5: the code change of the second freeze, and nothing else. In the held-out log-loss of
      a noisy-or the log probability is computed without the subtraction from 1: for another state
      `log1p(-leak) + c * log1p(-q) + log(weight)`, and for the *on* state the log of
      `-expm1(log1p(-leak) + c * log1p(-q))`. A non-finite value in the input of a primary test
      stops the command with an error instead of printing a verdict. Nothing changes in the fit,
      in the choice by BIC, in the margin, in the data sets, in the tests or in their thresholds.
      One test with a worked value is added.
    - Point 6. The second freeze covers `h6c-confirm` only. `h1`, `h2`, `h6a` and `h6b` printed no
      warning and stand on the first freeze. Both tests of part (C), benefit and false selection,
      are taken from the second run, since they are one command and one part. Its seeds are new:
      they come from the second run-freeze commit, and nobody picks them.
    - Point 7. The study's report prints both runs: the first as the frozen code wrote it, and the
      second. A reader who takes an infinite loss at face value reads the first run as a failure
      of part (C), and the report says so.
    - What was not known when it was ruled: how many theories were affected, in which direction
      the test would fall with exact values, and any number of any report. An exact loss of some
      40 nats for each affected entity is large, so the ruling could cost part (C) as easily as
      save it.
    - Rommel's decision, relayed by the Chief of Staff on 15 December 2026 at 03:42 UTC: "yes, fix
      and rerun H6 part C"
      (https://github.com/UnBBayes/unbbayes/issues/1779#issuecomment-7722587414).
    - What was done. The change is pull request #1948. The research lead checked its diff at head
      `38f52c9598165f707b707de969240aff1d56b168` and ruled two things to be inside point 5
      (https://github.com/UnBBayes/unbbayes/issues/1779#issuecomment-7723639823). The planted
      noisy-or's held-out log-loss is computed in the same exact form as the fitted one's: both
      are the held-out log-loss of a noisy-or, and the planted term cancels in `difference`. And
      the check for a non-finite input stands before the benefit test, the one primary test of
      the command that has such an input. The tech lead merged the pull request on 15 December
      2026 at 04:41 UTC as `984461d54d12d060a78669f0fff0063cb4c926d6`, the **second run-freeze
      commit**. The plan at that commit is version 1.1, as at the first.
    - When this entry was written, the second run had finished with an empty error stream
      (https://github.com/UnBBayes/unbbayes/issues/1779#issuecomment-7723801041). The research
      lead had opened no report, test file or record of either run of `h6c-confirm`.
29. **R22 (reading): a registered bar of a secondary output is read on the 95% interval.** Ruled on
    15 December 2026 at 03:39 UTC on pull request #1946
    (https://github.com/UnBBayes/unbbayes/pull/1946#issuecomment-7722529843), whose code computes
    the secondary outputs of H1 and H2 from the run records. The research lead had read the
    primary reports of `h1` and `h2`, which hold neither false parents nor aggregator accuracy.
    He had not opened the family records, and nobody had run that code on the confirmation
    records. So the reading was made after the primary results and before any of these secondary
    numbers.
    - "At most 5 false parents per 100 families from 50 root entities up" and "aggregator accuracy
      at least 0.95 at 500" (H1, secondary) are read like the rates of R2. The bar is met when the
      whole interval is on its side, and the end itself counts: the upper end is at most 5, or the
      lower end is at least 0.95. It is not met when the whole interval is on the other side.
      Otherwise the interval crosses the bar. The estimate is printed beside it.
    - Reason: R2 already reads "at least" and "at most" on the interval for the primary rates, and
      one plan should not read the same words in two ways. It is the stricter reading for the
      learner.
    - "Met" is a label on a secondary output (rule 3 of the plan). It changes nothing in the
      verdict of H1 or H2, and Holm's correction does not cover it (threat T8).
    - The other secondary tables have no bar and get no label: families with a to-many parent,
      recall by variation, the distance of R20, and the slot F1 of H2.
30. **R23 (reading): an H9 query that UnBBayes can't build.** Ruled on 15 December 2026 at 08:38
    UTC on issue #1756 (https://github.com/UnBBayes/unbbayes/issues/1756#issuecomment-7728820508).
    No H9 data existed.
    - H9's bound limits related instances per entity, not per node. A node with three to-many slots
      of 8 two-state instances still has 2^24 columns. H9's harness checks, before the run, that
      every registered query builds. If some don't, an amendment changes the case rule before any
      H9 data exist. Skipping them afterwards isn't allowed.
    - A registered query that still can't be built has no posterior, so it doesn't "differ". Under
      rule 5, H9 can't then be supported, because not every posterior agrees, and that query can't
      refute it either. The outcome is inconclusive unless another query refutes H9. The query is
      listed with its size in H9's secondary output, the largest fan-in that still compiles.
31. **R24 (reading): H9's registered cases, queries and theories.** Ruled on 15 December 2026 on
    pull request #2053 (https://github.com/UnBBayes/unbbayes/pull/2053#issuecomment-7740871865,
    15:51 UTC) and pull request #2068
    (https://github.com/UnBBayes/unbbayes/pull/2068#issuecomment-7747935178, 19:56 UTC). Development
    runs on development seeds had been seen (#2053, #2068). No confirmatory H9 data existed. The
    harness change is issue #2076.
    - **Queries.** Section 5, H9 says the claim is about "the posterior of its situation-specific
      network", against "exact enumeration or variable elimination on the ground network". A query
      with every cause observed and no descendant observed only reads a table row. Of each case's 5
      queries:
      - at most 1 has every cause observed;
      - at least 3 have at least one cause hidden. Each cause instance is hidden independently with
        probability 1/2, at least one is hidden, and for a to-many slot behind `ANY`, c ≥ 2 with
        one related instance hidden;
      - at least 1 has evidence on a descendant.

      The reference is exact elimination in Python on the ground network of the learner's own
      theory, built with nothing from the exporter. The bar is unchanged: 1e-6.
    - **Gates are observed.** A gate is subclass membership given as data, like the relations. The
      learned theory has no distribution for it, so its ground network has nothing to sum a gate
      out of. A hidden-cause query hides a parent instance, never a gate, and the floor's gated
      families are checked with the gate observed. How the engine handles an unknown context node
      is outside H9; `GatedFamilyPosteriorTest` checks it as a unit test. Ruled on pull request
      #2068, after the review that found no query hides a gate.
    - **Theories.** "20 learned theories from G-main" means G-main at one of its sizes (section 2.1).
      The confirmatory run learns them on `G-main/200`, from the run freeze's seeds. The cases keep
      at most 8 related instances per entity. Table size depends on the query worlds, not on the
      training world.
    - **Structural floor, checked before the run.** Across the 20 theories, at least 5 families of
      each of these kinds are checked on a hidden-cause query:
      - two parents;
      - a gate;
      - `ANY` over a to-many slot (c ≥ 2, an instance hidden);
      - a hidden ancestor two steps above the queried node.

      A shortfall is fixed by an amendment before the run (for example, more theories), never by
      dropping or swapping seeds. A theory with no family that has a parent is passed over by the
      rule of #2068, which the run freeze states with its own seeds.
    - **Reported every time:** the families with a parent out of all families, each family's check
      (a family over a to-many slot at c ≥ 2 with an instance hidden), and the four counts of the
      floor.
    - Reason: at 4 root entities, a size G-main doesn't have, the development run's theories had a
      parent in 40 of 280 families. That checks too little inference to stand for theories as A0
      learns them. The split 1/3/1, the probability 1/2 and the floor of 5 are the research lead's
      judgement, not a calculation. They enter the plan's text with the next amendment of H9.
32. **R25 (reading): how H9's query worlds are drawn.** Ruled on 16 December 2026 at 00:02 UTC on
    issue #2076 (https://github.com/UnBBayes/unbbayes/issues/2076#issuecomment-7754043547). Only
    development runs had been seen. No confirmatory H9 data existed.
    - H9 and R24 fix two things for a case: it is a fresh world of the planted theory, and it has at
      most 8 related instances per entity. They don't fix the root entities of a query world. With
      4 root entities, no development world met the cap.
    - A query world has **2 root entities** and is drawn by rejection until every entity has at most
      8 related instances. Attempts are seeded `[seed, case, attempt]`. A maximum number of attempts
      is fixed in the code before the run. A case that reaches it is reported as not drawn and is
      treated like R23, never skipped quietly.
    - Not allowed: cutting relations to fit the cap, raising the cap, or dropping cases for time.
      Rejection keeps the generator's distribution, conditioned on the cap.
    - The floor of R24 is counted on the hidden-cause queries that run, not on the theories'
      families. The report gives the share of worlds accepted and the attempts per world (mean and
      maximum).
    - Training stays at `G-main/200` (R24).
33. **R26 (reading): what H9 covers when the export works around an engine bug.** Ruled on 16
    December 2026 at 00:13 UTC on pull request #2087
    (https://github.com/UnBBayes/unbbayes/pull/2087#issuecomment-7754276977). Only development
    runs had been seen (#2076). No confirmatory H9 data existed.
    - **The bug.** UnBBayes's CPT compiler builds a node's table wrongly when two inputs of one
      resident bind to the same node of the situation-specific network (#2086, MEBN team). The
      exporter works around it: a second feature on an attribute that an earlier feature reads goes
      through a deterministic copy node (#2087).
    - **The claim.** H9 is about the export and the engine together, and the plan doesn't fix how
      the export encodes a family. So the copy node is an encoding, like the `ANY` helper, and the
      plan's text doesn't change. Families with two features that reach one parent instance stay in
      H9. A supported H9 means the **default** export, with its encodings, gives the learner's
      posteriors in UnBBayes. It doesn't mean the engine compiles any valid MTheory correctly.
    - H9 runs the export as shipped. A non-default option, such as the plain export kept to
      reproduce #2086, never enters H9's registered run.
    - The report gives the queries of such families as their own row (their number and worst
      difference). It names #2086 and the workaround, as does the release text. H9's secondary
      output (time, memory, the largest fan-in that compiles) is measured with the copy nodes. A
      registered query that they make unbuildable is treated by R23.
    - If the engine fix lands before the run freeze, the copy node may go by a reading made before
      the run, never after.
34. **R27 (reading): how H9's queries are run, and what memory is measured.** Ruled on 16
    December 2026 at 03:35 UTC on issue #2076
    (https://github.com/UnBBayes/unbbayes/issues/2076#issuecomment-7758264281). Only development
    runs had been seen. No confirmatory H9 data existed.
    - R17's 20 GB is the peak **physical footprint** of a process, as the org's `heavyrun.py`
      measures it (it counts compressed and swapped pages, which RSS leaves out). The Java heap
      setting is not the measure. The 20.57 GB of the development run was the heap growing across
      13 queries in one JVM. One of those queries alone peaked at 6.0 GB.
    - Every H9 query runs in its own JVM, one at a time, under `heavyrun.py` with `--max-gb 20`.
      One `-Xmx19g` is set in the code for all queries before the run, and it isn't tuned
      afterwards. This is a harness setting and changes no number.
    - Per query the report gives the largest clique (cells), the junction tree's total cells, the
      peak footprint, the peak RSS and the time. The rule is judged on the footprint.
    - A query that doesn't fit, or that `heavyrun` stops at 20 GB, is treated by R23. In the
      development run on `G-main/200` that was one query of 1000 (h9-12 case-00 q3, largest clique
      1,162,261,467 cells) [unverified and not relied on: not from the committed development cases, where that
      query has 6 cells; entry 48].
    - R23 makes H9 inconclusive if one registered query can't be built. So a size guard on the
      drawing of queries (a largest clique of at most a fixed number of cells, set from development
      measurements) is to be proposed as an amendment of H9's case rule. That needs Rommel's
      agreement, before the run. Until it's agreed, this reading doesn't narrow H9.
35. **R28 (reading): H9's `ANY` aggregations exported as counts.** Ruled on 16 December 2026 at 07:08 UTC on
    issue #2076 (https://github.com/UnBBayes/unbbayes/issues/2076#issuecomment-7762340388). Only development
    runs had been seen. No confirmatory H9 data existed.
    - **The construct.** A learned `ANY` feature is a deterministic OR over related instances (over the
      *other* ones when the slot excludes the entity itself). The count form adds, for each parent entity,
      aggregated attribute and state, one count of the related instances in that state, capped. Each
      entity's feature is a deterministic function of that count and, where the slot excludes it, of its
      own value. In exact arithmetic the distribution is the same, so this is an encoding, as the copy node
      of R26 is. The plan's text doesn't change.
    - **In the export, not after it.** The counts are written in the exported MTheory, and UnBBayes builds
      the situation-specific network from it. A rewrite of the network after UnBBayes has built it never
      enters H9's registered run. It may be reported as exploratory.
    - **Chosen from the model, and the default.** The rule that picks the families reads the learned
      theory and is fixed in code before the run freeze. It never depends on query sizes, cliques or
      results. One form (a count node per parent entity, or a chain of capped counters) is the export as
      shipped for every qualifying family in every query.
    - **Exact.** The cap is above every threshold that a feature asks (2 for "any" and "any other"). A
      family that would need more isn't exported with the construct, and isn't approximated.
    - **Accepted before the run freeze** when its posteriors equal the direct form within 1e-6 on every
      development query where the direct form fits, and the learner's exact reference within 1e-6 on all
      development queries. A test makes the same comparison on a small fixture.
    - **Reported** per query: whether the construct was used, and in how many families. If any query uses
      it, those queries are their own row (count and worst difference), and the release text says the
      export aggregates by counts.
    - **The size cap of version 1.4 stays.** L is measured at the run freeze with this construct and the
      core that has the seeded restarts of #2151 (`7dd6f3c78`). If the construct isn't in the exporter by
      then, the cap and R23 apply as they stand.
36. **R29 (reading): the exporter's state-order bug (#2182) and H9.** Ruled on 16 December 2026 at 07:34 UTC on
    issue #2076 (https://github.com/UnBBayes/unbbayes/issues/2076#issuecomment-7762911962). Only development
    runs had been seen. No confirmatory H9 data existed.
    - **The bug.** UnBBayes sorts a node's states by name, and the exporter picks states by list position.
      From 11 states up, the exported MTheory silently uses the wrong state (#2182).
    - **H9 is outside it.** Section 2.1 gives G-main 2 to 4 states per attribute. The generator draws them
      in that range, and H9's harness keeps the G-main range. The nodes the exporter adds (the `ANY`
      helpers, the copy nodes of R26, the counts of R28) have 2 or 3 states.
    - **Checked, not asserted.** Before the run, H9's harness reads the state count of every attribute of
      every training and query world and learned theory, and of every node of every exported MTheory.
      It writes the largest in the run report, and it refuses to start if any attribute has more than
      10 states. A world with 11 or more states is never dropped or skipped: the run waits until #2182
      merges. Under section 2.1 that can't happen, so the check narrows nothing.
37. **R30 (reading): no old core in a registered H9 run.** Ruled on 16 December 2026 at 07:47 UTC on issue
    #2076 (https://github.com/UnBBayes/unbbayes/issues/2076#issuecomment-7763178475). Only development
    runs had been seen. No confirmatory H9 data existed.
    - **The flag.** H9's harness refuses a core without the restarts of #2151. `--allow-old-core` (#2127)
      waives that refusal for a comparison with an old core, and records it in the report: `allow_old_core`
      in the engine block and an "OLD CORE ALLOWED" line. The harness doesn't stop a freeze run from
      using it.
    - **The check.** The report of the confirmatory H9 run, and that of the development measurement that
      sets L (amendment 4), must have no `allow_old_core`, no "OLD CORE ALLOWED" line, and
      `core_has_2151_restarts` true, with the core's triangulation constants as merged in `7dd6f3c78`.
      The run-freeze pull request quotes those fields from the report of the run it records, and its
      reviewer checks them.
    - **A report that fails** belongs to a run that isn't the registered run and can't set L. The run is
      made again on the right core. It is never kept with a note, and its numbers aren't mixed into the
      record. A comparison run made with the flag may be reported as exploratory, under its own label.
38. **R31 (reading): the Bayes-ball pruner in a registered H9 run.** Ruled on 16 December 2026 at 13:32 UTC on
    issue #2069 (https://github.com/UnBBayes/unbbayes/issues/2069#issuecomment-7772433843), with a follow-up at
    14:28 UTC (https://github.com/UnBBayes/unbbayes/issues/2069#issuecomment-7774163550). Only development runs
    had been seen. No confirmatory H9 data existed.
    - **Why it needs an entry.** R30 pins the restarts of #2151 and the triangulation constants of `7dd6f3c78`.
      A core that keeps both and only changes how d-separated nodes are found passes R30's check. But the pruner
      decides which nodes reach triangulation, and so the cliques, L and which queries are drawn. The change of
      #2069 (Bayes-ball in place of the route enumeration) is a reading, not an amendment, when this evidence holds:
    - **The core.** The commit H9 runs on contains `7dd6f3c78`. Its diff against `7dd6f3c78` touches nothing
      outside `unbbayes/util/dseparation` and its tests, so the triangulation code and constants are unchanged.
    - **The same pruned network, not only the same answers.** After `DSeparationPruner.prune`, the node set and
      the evidence kept are equal, as sets, under the old and the new pruner, on every case where the old one
      finishes: the existing `MSeparationUtility*Test` cases, the small networks and the hub network of the new
      test, and the H9 development queries where the old pruner finishes within a fixed time bound, in both
      export forms. The counts are reported, with the queries skipped because the old pruner didn't finish. Equal
      posteriors alone aren't enough: two pruned sets can give the same answer and different cliques.
    - **Where the old pruner never finishes**, the new pruner's posteriors equal those with pruning off within
      1e-6, query by query. Where the network without pruning also doesn't fit in memory, agreement with the
      learner's exact reference within 1e-6 takes its place. That reference is computed apart from UnBBayes, and
      it is as strong as pruning off, because both compare answers. Neither proves the removed set right: a
      dropped node with a very small effect could pass either check. These queries are their own row: their IDs,
      which check each had (pruning off, the learner, or both), the heap size at which the network without
      pruning failed, and the old pruner's time bound. A check of every removed node against the moralized
      ancestral graph (Lauritzen's criterion) is welcome and is recorded when made; a node that fails it comes
      back to the research lead.
    - **The report.** The engine block of H9's report has a `pruner` field (`bayes-ball`, `routes` or `off`). The
      run-freeze pull request quotes it next to R30's fields.
    - **If a development query has a different pruned set**, this reading no longer covers the change, and it
      comes back to the research lead before the run freeze.
39. **R32 (reading): pruning off in H9.** Ruled on 16 December 2026 at 13:32 UTC on issue #2069
    (https://github.com/UnBBayes/unbbayes/issues/2069#issuecomment-7772433843) and narrowed at 13:36 UTC
    (https://github.com/UnBBayes/unbbayes/issues/2069#issuecomment-7772540581), after development sizes with
    pruning off. Only development runs had been seen. No confirmatory H9 data existed.
    - **Exactness isn't at stake.** Pruning drops only nodes that are d-separated from the query given the
      findings, or barren, so exact posteriors are the same either way. Size is: without pruning, more nodes
      reach triangulation. In the development sizes, an L measured with pruning off would be far larger, and
      impractical as a cap.
    - **Development runs** may use pruning off, with `pruner: off` in the report and the engine line.
    - **The measurement that sets L (amendment 4) and the confirmatory H9 run** use the Bayes-ball pruner of
      #2069, with R31's evidence. They wait for it, as R29's run waits for #2182, and they don't fall back to
      pruning off.
    - **One setting.** The measurement that sets L and the confirmatory run use the same `pruner` setting. The
      run-freeze pull request quotes both reports' field, and its reviewer checks that they match. An L measured
      with one setting never caps a run made with another. A mismatch is handled like a failed R30 check: the
      run is made again, never kept with a note. One setting holds for every query of a run: never pruning on
      where it finishes and off where it hangs.
    - **Another route** comes back to the research lead before the run freeze, as an amendment if the floors of
      R24 or the cap move.
40. **R33 (reading): what "on all 1000" means in R28's acceptance (its condition 5).** Ruled by the Org research lead
    on 17 December 2026 at 02:19 UTC on issue #2076
    (https://github.com/UnBBayes/unbbayes/issues/2076#issuecomment-7792688023). Only development runs had been
    seen. No confirmatory H9 data existed.
    - **The queries covered.** R28's acceptance asks the count form to equal the learner's exact reference
      within 1e-6 on all development queries. That means every development query that fits the 20.00 GB budget,
      on the frozen harness, in at least one of the two forms (count or direct).
    - **Fits in neither form.** Such a query has no posterior to compare. It is listed by name and size as
      unchecked, and it doesn't count as a pass. Under amendment 4 it is above L, so it is outside the claim.
    - **Fits in only one form.** If it fits the direct form but not the count form, the acceptance fails: the
      count form may not lose a query the direct form can answer. If it fits the count form but not the direct
      form, it is compared with the learner only, and listed as unchecked against the direct form, with both
      sizes.
    - **Choice of form.** This reading changes no rule on choosing the form: one form for every query, chosen
      from the model and never from sizes (R28 conditions 2 and 3; R35, entry 42).
    - **Measurement.** Sizes, posteriors and footprints for the acceptance come from one commit, at the pruner
      setting of the confirmatory run.
41. **R34 (reading): an H9 query whose build throws.** Ruled by the Org research lead on 17 December 2026 at
    02:19 UTC on issue #2192 (https://github.com/UnBBayes/unbbayes/issues/2192#issuecomment-7792688367), the
    "Ordinary Variable fault" of two same-type ordinary variables bound by separate context nodes. Only
    development runs had been seen. No confirmatory H9 data existed.
    - **Not built.** A registered H9 query whose situation-specific network can't be built, because UnBBayes
      throws (that fault or any other), is a query that can't be built, and R23 treats it: it has no posterior,
      so it neither agrees nor refutes; H9 is then inconclusive, unless another query refutes it; it is listed in
      H9's secondary output with its size, when known, and its error, naming #2192 when that fault is the cause.
    - **No redraw.** Under amendment 4 only a query above L is redrawn, so a query that throws stays registered.
    - **Not dropped.** It is never skipped quietly. A rejected world stays under R25.
    - **Development theories.** A structural scan, not a run: by the exporter's path rules (helper and copy MFrags
      included), no MFrag of the 20 development theories committed under
      `modules/unbbayes.learning.mebn/src/test/resources/h9` has the pattern. The exporter can still write it (two
      features of one family whose paths reach the same type through different steps, or one path that passes a
      type twice), so the run-freeze entry reports the same scan on the frozen theories.
    - **#2192 doesn't hold H9.**
42. **R35 (reading): one export form for every H9 query.** Ruled on 16 December 2026 at 20:49 UTC on issue
    #2076 (https://github.com/UnBBayes/unbbayes/issues/2076#issuecomment-7785342002), after development sizes on
    the Bayes-ball core in which the count form of R28 left far fewer queries over the size guard than the direct
    form, but had a much larger largest clique than the direct form on a few queries of one development case.
    Only development runs had been seen. No confirmatory H9 data existed.
    - **No choice by size.** A choice of the smaller form per query or per family reads clique sizes, which R28
      excludes ("never depends on query sizes, cliques or results"; one form "for every qualifying family in
      every query"). It would also make the shipped exporter depend on the triangulation heuristic. It is outside
      R28, and no amendment for it is proposed.
    - **A rule from the model may refine the families** before the run freeze, when it reads only the learned
      theory (paths, feature kinds, thresholds, state counts, how many keys share a parent entity) and never a
      query, findings, a ground network or a clique; stays exact under R28's acceptance; and is fixed in code,
      with a test and a reading, before the run freeze. Development sizes may guide it.
    - **Otherwise one form holds for the whole run.** A query whose largest clique is above L is not drawn, under
      amendment 4 and the reading of #2138: redrawn in the same case, counted and reported, outside H9's claim.
      R28 doesn't require every refused query, that is every query above L, to run. A query whose build
      throws is not such a query: R34 (entry 41) treats it.
    - **Reported either way.** The run record gives each query's largest clique in both forms. The queries the
      count form leaves out and the direct form would keep are their own row, with their count. L is measured,
      never chosen to avoid such a query.
43. **R36 (reading): the exporter's helper nodes as two-state nodes, and its size guard.** Ruled on 16 December
    2026 at 20:51 UTC on issue #2076 (https://github.com/UnBBayes/unbbayes/issues/2076#issuecomment-7785406730),
    after a development diagnosis: the largest clique on those queries was mostly the per-child indicators of
    one parent entity, written as Boolean resident nodes, to which UnBBayes gives a third state, `absurd`. Only
    development runs had been seen. No confirmatory H9 data existed. The change is #2258 (pull request #2267).
    - **The encoding.** The exporter writes its helper nodes (the indicators, own-in nodes and features of the
      count form, and the `ANY` helpers of the direct form) as two-state categorical nodes, not Boolean. Like
      R26's copy node and R28's counts, this is an encoding: it reads only the learned theory, the same in every
      query. It applies to both forms, so the comparison between them stays like for like.
    - **Only where `absurd` can carry no probability.** A helper with a context that can fail in a ground network
      (for example the nullable keys of #2105) stays Boolean, unless a test shows that `absurd` has zero
      probability there.
    - **Exact** under R28's acceptance test and a fixture test, and fixed in code before the run freeze.
    - **The counts keep three states.** A two-state count, {zero, at least one}, has a cap of 1. R28 fixes the
      cap "above every threshold that a feature asks (2 for "any" and "any other")", so it is outside R28, and no
      amendment for it is proposed.
    - **The size guard counts real states.** The exporter's cell guard computes each table from the actual state
      counts of each node's parents, whatever the encoding. It had assumed two-state parents. Issue #2259 states it
      as the state counts of the node and its parents; pull request #2275 makes the change.
    - **After the change**, the sizes of all development queries in both forms, and the queries the count form
      leaves out by L, are measured again on the Bayes-ball core (R31), and R28's acceptance is made again on that
      build. Sizes, posteriors and footprints come from one build, whose commits and sha256 are in the report.
    - **Larger in the count form.** Any query whose largest clique is still larger in the count form than in the
      direct form is reported in its own row, with both sizes, whether or not it is under L. L is measured, never
      chosen to avoid such a query.
44. **R37 (reading): which build ran, in the reports that set L and that register H9.** Ruled by the Org research
    lead on 17 December 2026 at 02:22 UTC on issue #2076
    (https://github.com/UnBBayes/unbbayes/issues/2076#issuecomment-7792741485). It adds to R30 (entry 37). Only
    development runs had been seen. No confirmatory H9 data existed. The harness change is #2296 (pull request #2298).
    - **Two fields per source.** For each of the three code sources (the core, the MEBN plug-in and the learning
      harness), the engine block of the report that sets L and of the confirmatory H9 run carries, both written by
      the harness:
      - the commit of a clean checkout. A source reported as `+dirty`, or with no commit, makes the run not
        citable;
      - a content hash of the exact classes that ran: sha256 over the sorted list of each `.class` file's
        relative path and sha256 (a jar is hashed as a file).
    - **A citable run refuses to start** (`--require-citable`) if either field is missing for any source, or if any
      source is `+dirty`. A development run may record `+dirty` and go on. It can't set L or count for H9.
    - **Nothing by hand.** A commit or hash written into a freeze entry by hand doesn't count. Packing classes into
      jars to get a hash is not enough, because the commit is lost.
    - **The other fields stay.** R30's field (no `--allow-old-core`) and the pruner field (R31, R32) stay in the same
      engine block.
    - **Development evidence.** A development run from a clean checkout, with all three commits but no hash, can be
      cited as development evidence. It can't set L.
45. **H9 run freeze, part 1: the frozen harness.** Recorded by the Org research lead on 17 December 2026, before the
    run that sets L and before any confirmatory H9 data. Plan version 1.4, pinned to `763ddcb18` (row 1.4 above).
    Part 2, a later entry, records L and its run. Part 3 records the confirmatory cases.
    - **The frozen commit.** Main at `08f75d254c21929e69d1b206a6a07b31fd06728f`. The core, the MEBN plug-in, the
      exporter and the learning harness (Java and Python) are all built from a clean checkout of this commit. It
      contains:
      - #2151's seeded restarts (core `7dd6f3c78`), R30;
      - #2093;
      - R28's count form as the default (#2175, pull request #2195; R35, entry 42), with R36's two-state helpers and
        guard (pull requests #2267 and #2275);
      - R29's state check, R30's refusals and the `allow_old_core` field in the engine block (#2127, `ab2eda16a`);
      - the size cap and its redraw (#2138, `f58d7a6e1`);
      - R37's commit, hash and `--require-citable` (#2296, `186bccb55`);
      - the comparison of the two forms (#2297, `08f75d254`).
    - **One change allowed after this.** Between this commit and the confirmatory run, the code may change only in
      `SIZE_CAP_CELLS` in `python/mebn-learning/src/mebn_learning/h9.py`, set to L by part 2. The freeze record and
      the docs may change too. Part 3 shows this with the diff of the code between the two commits. Any other code
      change means a new part 1, and L is measured again.
    - **The run that sets L.** On the 20 development theories and cases committed under
      `modules/unbbayes.learning.mebn/src/test/resources/h9` (R24's development seeds), with the frozen commit:
      - **memory:** `python -m mebn_learning.h9_run ... --require-citable` with `heavyrun` at 20 GB. It runs all 1000
        queries, each in its own JVM, in the count form, and gives each query's largest clique and peak physical
        footprint (R27);
      - **both forms:** `--compare-direct --require-citable` gives the count form against the direct form and
        against the learner, for every query that fits in at least one form (R28 condition 5, R33);
      - **the pruner** is the default, Bayes-ball. `pruner_forced` is null and no `-Dh9.pruner` is set (R31,
        R32). The confirmatory run uses the same setting;
      - **never** `--allow-old-core` or `--heavy`.
    - **What part 2 quotes from the reports** of both runs:
      - the three commits, equal to the frozen commit and not `+dirty`, and the three hashes;
      - `allow_old_core` false and no "OLD CORE ALLOWED" line;
      - `core_has_2151_restarts` true, and the triangulation constants;
      - `pruner` `bayes-ball` with `pruner_forced` null;
      - the largest state count, at most 10 (R29).
      A report that fails any of these sets nothing (R30). The run is made again.
    - **L and R28's acceptance** come from these two runs only:
      - L by amendment 4's rule: the largest number of cells such that every development query at or under it
        stayed under 20.00 GB of peak physical footprint, rounded down to two significant figures. It isn't set
        past the largest measured query;
      - R28's acceptance by its condition 5 and R33: a query the count form loses, by size or by an exception, out
        of memory or the safety net, while the direct form answers, fails it (ruling of 17 December on pull request
        #2307, https://github.com/UnBBayes/unbbayes/pull/2307#issuecomment-7794083197).
      Earlier development runs are evidence only, and their figures aren't carried into the record.
    - **Before the confirmatory run (part 3):**
      - the confirmatory cases are drawn with the cap at L (#2138). Redraws, and queries not drawn (`max_attempts` or
        `no_candidates`), are counted by kind (R25);
      - R24's floor is checked on the queries actually drawn. A shortfall needs an amendment, which needs Rommel's
        agreement, before any run;
      - the frozen theories are scanned for #2192's pattern (R34), and the result is stated.
46. **R38 (reading): which development cases set L.** Ruled by the Org research lead on 17 December 2026 at 05:51
    UTC on issue #2076 (https://github.com/UnBBayes/unbbayes/issues/2076#issuecomment-7796641581), and applied at
    05:55 UTC (https://github.com/UnBBayes/unbbayes/issues/2076#issuecomment-7796712159). No confirmatory H9 data
    existed.
    - **What had been seen.** Every earlier development size measurement of H9 had used uncommitted
      work-in-progress cases from another worktree, with the same theory names and query keys as the committed
      cases but different content. Run (1) of entry 45 on the committed cases had finished and been reported.
      The rule doesn't depend on either result.
    - **The rule.** Amendment 4's "frozen harness's development measurement" is made on the cases that the generator
      at the frozen commit draws from R24's development seeds, without a cap, from a clean checkout:
      - uncommitted cases never set L;
      - committed cases count only if they are identical to that draw.
    - **Applied.** At a clean `08f75d254`, the regenerated cases differed from the committed ones only in each case's
      `selection` bookkeeping. The 20 theories were byte-equal and all 1000 queries were equal. Because the files
      weren't byte-identical, the strict branch applied:
      - the runs of entry 45 on the committed cases are superseded, kept as diagnostic evidence, never cited;
      - both runs were made again at the frozen code on the regenerated cases;
      - those cases replaced `resources/h9` as data only (#2325, pull request #2328).
47. **R39 (reading): a finite L when every development query fits the budget.** Ruled by the Org research lead on
    17 December 2026 at 07:35 UTC on issue #2076 (https://github.com/UnBBayes/unbbayes/issues/2076#issuecomment-7798773501).
    No confirmatory H9 data existed. The development measurement of entry 45, as repeated under R38, had been seen.
    - **The wording.** Amendment 4 defines L as "the largest number of cells such that every development query with
      a largest clique at or under it stayed under 20.00 GB of peak physical memory, rounded down to two significant
      figures".
    - **The problem.** When every development query stays under 20.00 GB, the condition holds for every number of
      cells. Read literally, the rule then gives no finite L.
    - **The reading.** The largest number is taken over the sizes the measurement covers. L is the largest measured
      largest clique, rounded down to two significant figures as the plan says.
    - **Why it is the only defensible reading.**
      - **It extrapolates nothing.** No query of a larger size was measured, so none "stayed under" the budget.
      - **The alternatives can't be used:**
        - no finite L leaves the cap undefined;
        - a value from memory headroom would be a model the plan doesn't contain, chosen after the measurement was
          seen;
        - any other choice is an amendment, which needs Rommel's agreement.
      - **Its cost is stated.** Larger confirmatory queries are redrawn and counted (#2138, R25).
    - **Timing.** This is a choice made before part 3 and before any confirmatory draw. Part 2 (entry 48) applies it.
48. **H9 run freeze, part 2: L and R28's acceptance.** Recorded by the Org research lead on 17 December 2026. No
    confirmatory H9 data exist, and no confirmation seed exists. The evidence is committed under
    `python/mebn-learning/docs/evidence/l-run-08f75d254/` (pull request #2342, merged as `d3175a811`), with `SHA256SUMS`.
    - **Input.** The cases that a clean `08f75d254` regenerates from R24's development seeds (1 to 21 without 7).
      The sha256 of all 261 files is in `h9dir-sha256.txt`. They equal `resources/h9` on main since pull request
      #2328, file by file (checked by the research lead).
    - **The runs**, both from a clean checkout of `08f75d254` with `--require-citable`, one JVM per query, under
      `heavyrun` at 20 GB:
      - run 1 (`run1-memory/`): the memory run on all 1000 queries in the count form;
      - run 2 (`run2-compare/`): `--compare-direct`, both forms.
    - **Fields quoted from both engine blocks** (entry 45; R30, R31, R32, R37):
      - `core_commit`, `plugin_commit` and `harness_commit` are all `08f75d254c21929e69d1b206a6a07b31fd06728f`, none
        `+dirty`;
      - the digests are `core_digest` `7470ce6908f8a8a56c3d875477024b9dabbbbb138296600d3efe1038e4257b25`,
        `plugin_digest` `e9ba35801f62ca2bb2660bcd8185c98e979f1e11d228e06283580bdb50d4461c` and `harness_digest`
        `2c0cca569c66b25ba7e740f5a6a4e479e9467125a3d2c3d72e534cb89af36c73`;
      - `citable` true, `not_citable` empty, `allow_old_core` false;
      - `core_has_2151_restarts` true;
      - `pruner` `bayes-ball`, `pruner_forced` null;
      - `largest_states` 4 (R29's limit is 10).
    - **Run 1.** All 1000 queries ok, with no safety net fired:
      - largest clique 131,072 cells (two queries);
      - largest peak physical footprint 1.28 GB;
      - worst difference from the learner 4.17e-7.
    - **L = 130,000 cells, by the frozen rule, with two development queries above it by design.**
      - **The rule** (plan 1.4, §5, H9, "Size cap"): "L is fixed in the run freeze from the measurement of the
        frozen harness on development data, each query in its own process as for the run: the largest number of
        cells such that every development query with a largest clique at or under it stayed under 20.00 GB of peak
        physical memory, rounded down to two significant figures."
      - **The arithmetic:**
        - **Every query stayed under the budget.** In run 1 every one of the 1000 development queries stayed under
          20.00 GB, the highest at 1.28 GB.
        - **So the rule's maximum is the largest measured clique.** Read literally, the condition then holds for any
          number of cells, and the rule gives no finite L. By R39 (entry 47) the largest number is taken over the
          measured sizes. That makes it the largest measured clique, 131,072 (2^17).
        - **Rounded down.** Rounding 131,072 down to two significant figures gives 130,000.
        - **No extrapolation.** Memory headroom isn't used to go further.
      - **Above L by design.** The rounding down is the plan's own, a conservative step. So two development queries
        in the count form, the form of the run (R35), have a largest clique above L: h9-10:case-00:2 and
        h9-20:case-03:1, both with a hidden cause and evidence, at 131,072 cells. In the direct form, which isn't
        run, seven are (those two and five of h9-10 that the count form brings down to 768 cells).
      - **What the cap does with them.** Nothing, in the development set: development queries aren't registered,
        drawn with the cap or redrawn. The cap acts only when the confirmatory cases are drawn (#2138). A confirmatory
        query above 130,000 cells is redrawn by the rule that drew it, and counted by kind (R25). If it reaches the
        maximum of attempts it is reported as not drawn, and R24's floor is checked on the queries actually drawn
        (part 3). The sizing pass below found no query above L on 20 fresh development seeds.
      - **Not 131,072.** Setting L at 131,072, or anywhere above 130,000, would set aside the plan's rounding, and
        that needs an amendment with Rommel's agreement. None is proposed: the rounding costs the claim only cliques
        between 130,000 and 131,072 cells, and the sizing pass shows no such query on fresh seeds.
    - **R28's acceptance is met** (conditions 5 and 6, R33, and the ruling on #2307). Run 2 compared all 1000
      queries:
      - **Over the bar:** none.
      - **Unchecked, direct-only, not built, or mismatched with the learner:** none. The count form never threw,
        ran out of memory or hit the safety net.
      - **Worst differences:** count against direct 3.58e-7, count against the learner 4.17e-7, direct against
        the learner 1.88e-7.
      - **Largest clique:** 131,072 cells in both forms. The largest footprint is 1.26 GB for the count form and
        1.29 GB for the direct form.
      The count form stays R28's default (R35, entry 42), even though no committed development query needs it to fit.
      - **The two queries above L still count for the acceptance.** R28's acceptance tests whether the encoding is
        exact. It isn't a test of the claim's range. R33 (entry 40) makes it cover every development query that fits
        the 20.00 GB budget, which includes queries above L. Both queries above L agree:
        - h9-10:case-00:2: count against the learner 5.0e-8, count against direct 0;
        - h9-20:case-03:1: count against the learner 2.6e-8, count against direct 0.
        Leaving them out would only remove two passing comparisons. The acceptance holds with or without them.
    - **Own row (R36, entry 43).** The count form's largest clique is larger than the direct form's in 124 queries
      and smaller in 138. The per-query sizes of both forms are in `run2-compare/h9-compare.json`.
    - **R24's floor, checked by sizes only, before the run freeze.** The plan was posted beforehand on #2076
      (comment 7796712159):
      - **What was sized.** At a clean `08f75d254`, the next 20 development seeds that qualify under R24's rule
        were drawn from 22 up. Seeds 22 to 41 were kept and none skipped (`sizing-seeds-22-41/seeds.json`). Each
        query was sized by build and triangulation only.
      - **Result.** The largest clique is 13,122 cells. None of the 1000 queries is above L, so the cap would cause
        no redraw and no query "not drawn".
      - **No change is proposed.** The check could only have led to an amendment proposal to Rommel.
    - **Seeds.** Seeds 1 to 50 have been used in development: the development set, the sizing pass, and a trial
      of the seed rule up to 50. None of them is used for confirmation. Confirmation seeds derive from the SHA of
      the run-freeze commit (plan §1, rule 2).
    - **Earlier figures and the readings they informed.** Several figures quoted while the harness was being
      prepared came from the work-in-progress cases of entry 46, or from a generation that can't be identified:
      - **The two figures** in this record's 1.4 note and in entry 34 (1,162,261,467 cells; 387,420,489 cells at
        19.33 GB) are marked there as unverified and not relied on. On the committed cases the h9-12 query in
        question has 6 cells in both forms, and every h9-12 query has at most 24 cells in the direct form.
        Amendment 4's rule doesn't depend on them.
      - **The observations behind R35 (entry 42) and R36 (entry 43)** came from the work-in-progress cases. Neither
        rule depends on sizes:
        - R35 follows from R28's text;
        - R36 is an encoding, accepted here by run 2.
        On the counting cases, no query is above 2^20 cells in either form, and the count form is larger in 124
        queries and smaller in 138.
      - **R28's sizing context** (the count of development queries the direct form fitted, discussed when R28 was
        ruled) is superseded by run 2: the direct form fits all 1000.
      - **R31's identity evidence** for the Bayes-ball pruner is being re-checked on the counting cases by the
        MEBN Learning research lead. Part 3 cites that re-check before the confirmatory run. If R31 fails, the
        pruner changes, and L is measured again.
    - **Next (part 3).** After this entry merges:
      - `SIZE_CAP_CELLS` in `python/mebn-learning/src/mebn_learning/h9.py` is set to 130,000 in its own pull request,
        the only code change entry 45 allows;
      - part 3 records that diff;
      - part 3 records the confirmatory draw with the cap, with redraws and queries not drawn counted by kind (R25);
      - part 3 records R24's floor on the queries drawn and the #2192 scan of the confirmatory theories (R34).
49. **H9 run freeze, part 3: the run commit.** Recorded by the Org research lead on 17 December 2026. No confirmatory
    H9 data exist, and no confirmation seed exists. Entry 48's "part 3" is split in two: this entry freezes the run,
    and part 4, a later entry, records the confirmatory draw before any posterior is run.
    - **The run commit.** `1a8f0e533ea72580aaa91bc60870eb91b6fd5793`, on branch `h9/run-08f75d254-cap` of the
      repository. It is one commit cut from `08f75d254`. The branch is never rebased, force-pushed or deleted.
      `git diff --stat 08f75d254 1a8f0e533` gives `python/mebn-learning/src/mebn_learning/h9.py | 2 +-`, one file
      with one insertion and one deletion. The diff in full:
      ```
      -SIZE_CAP_CELLS: int | None = None
      +SIZE_CAP_CELLS: int | None = 130000
      ```
      This is the only code change entry 45 allows, and it sets L = 130,000 from entry 48. Main may get the same
      line in its own pull request, but the H9 run uses the branch commit, not main.
    - **The run** checks out exactly `1a8f0e533`, builds the core, the MEBN plug-in and the learning classes from
      that clean tree, and runs with `--require-citable`. Its engine block must show `1a8f0e533` for all three
      commits, not `+dirty`, with the fields entry 45 lists. The cap is applied by `--cap` without a value, which
      reads `SIZE_CAP_CELLS` and refuses `--allow-old-core`.
    - **R31 re-checked on the counting cases.** The MEBN Learning research lead posted it on 17 December 2026 on
      issue #2076 (https://github.com/UnBBayes/unbbayes/issues/2076#issuecomment-7799948710):
      - **Result.** The pruned networks are identical (removed nodes, kept nodes and findings, by count and sha256)
        on every development query in both forms, with no timeouts. The pruner removes nodes in a minority of
        queries in each form, so the comparison isn't vacuous. Bayes-ball stays, and L stands.
      - **The records.** `python/mebn-learning/docs/evidence/r31-identity-08f75d254/` (sha256 of every file in its
        `SHA256SUMS`; its README gives a recount command). `prune-identity.jsonl` has 2000 records, 1000 per form,
        all `identical`. Nodes are removed in 125 hub-form and 126 direct-form queries. The old pruner's longest
        time is 0.03 s against its 120 s bound. The input list `h9dir-sha256.txt` is the same 261 files as entry
        48's. `summary.json` holds the digests of the four class folders (core `7470ce69…`, plug-in `e9ba3580…`,
        learning `5ba9fe8a…`, old pruner `b5f6c4cb…`).
      - **What ran it.** A diagnostic probe, commit `67a946c8c` (branch `mebn-learning/r31-pruner-identity-run`;
        pull request #2347, merged as `d937efc8f`, whose main sources are byte-equal to `67a946c8c`). It ran with
        the core and plug-in classes of a clean `08f75d254`, recorded by digest.
        `git diff --stat 08f75d254 67a946c8c` gives `H9Query.java | 62 +`, `PrunerIdentity.java | 103 +` (new) and
        `RoundTrip.java | 21 +-`: 3 files, 185 insertions, 1 deletion, all in the learning module, none in the core
        or the plug-in.
      - **The one changed line.** One existing line of `RoundTrip.query` changes: the generator is chosen by
        `pruneProbe` first. With `pruneProbe` null, the default, the same generator is built as before. The probe is
        in no build that sets L or runs H9.
    - **How this entry merges.** This pull request is the run-freeze pull request of plan §1, rule 1. It is merged by
      the Uber TL, who is not the author of the frozen code, with a merge commit (`--match-head-commit`), not a
      squash or rebase. That merge commit is the run freeze.
    - **Seeds.** By plan §1, rule 2, the confirmation seeds of H9 are derived from the SHA of that merge commit.
      Nobody derives seeds or draws cases from any other SHA, including this pull request's head. Part 4 opens with
      "seeds from <merge SHA>" and the command that derives them. The development seeds 1 to 50 are never used
      (entry 48).
    - **Part 4, before any posterior:**
      - the confirmatory cases are drawn at `1a8f0e533` with the cap;
      - redraws and queries not drawn (`max_attempts`, `no_candidates`) are counted by kind (R25);
      - R24's floor is checked on the queries drawn. A shortfall needs an amendment, which needs Rommel's
        agreement;
      - the frozen theories are scanned for #2192's pattern (R34);
      - the sha256 of the drawn case files is recorded.
50. **H9 run freeze, part 3b: H9's data set and its seeds.** Recorded by the Org research lead on 17 December 2026. No
    confirmatory H9 data exist, and no confirmation seed has been derived from any commit.
    - **The gap in part 3.** Plan §1, rule 1, says the run freeze lists every *S* it uses, and rule 2 derives the
      seeds from the SHA of the run-freeze commit and *S*. Part 3 (entry 49, pull request #2349, merged as
      `a801469b55768be4f8d8f1e8f3204df7994f6073`) named the run commit but no *S* for H9, and no entry before it
      did. It also did not say how base + *i* becomes H9's 20 theories. Naming *S* after that merge would choose it
      when the SHA that seeds it is already known, which rule 2 is there to prevent. So no seed is derived from
      `a801469b5`, and nothing is drawn or run on it. Per rule 2, the report gives it as a run freeze that was
      superseded before use, for this reason.
    - **H9's data set.** *S* = `H9/theories`. It is the only *S* of H9: the cases and queries of each theory come
      from that theory's seed through the generator's own streams at `1a8f0e533` (case worlds from
      `numpy.random.default_rng([seed, case, attempt])`, queries from `seed * 100 + case`).
    - **From base + *i* to 20 theories.** The candidates are base + *i* for *i* = 0, 1, 2, ... in that order. A
      candidate whose learned theory has no parent is skipped, by the generator's rule for development seeds. A
      candidate from 1 to 1000 is also skipped, so that no development seed is used. The first 20 candidates that
      are not skipped are H9's 20 theories. Part 4 lists every candidate it skipped and why.
    - **How the draw is made.** Generation is deterministic per seed. Part 4 runs, from a clean checkout of
      `1a8f0e533`, `python -m mebn_learning.h9 OUT --cap --seeds <base> <base + 1> ... <base + 19>` (`--cap` without
      a value reads `SIZE_CAP_CELLS` and checks the engine as citable). Candidates from 1 to 1000 are left out of
      `--seeds`: the generator doesn't skip them, so part 4 lists them itself. If `seeds.json` lists *s*
      skipped candidates, it runs again into a new folder with the next *s* candidates added, until 20 theories
      are written. Every folder is kept and reported, and the last one is the draw.
    - **The run freeze.** This pull request is now the run-freeze pull request of plan §1, rule 1. It is merged by
      the Uber TL, who is not the author of the frozen code, with a merge commit (`--match-head-commit`), not a
      squash or rebase. That merge commit is the run freeze of H9, and its SHA is `<c>` in
      `seed_base(<c>, "H9/theories")`. Everything else in entry 49 stands: the run commit `1a8f0e533`, the cap, the
      R31 evidence, and the list for part 4. Nobody derives seeds from any other SHA, including `a801469b5` and
      this pull request's head.
51. **R40 (reading): the draw at run freeze `9f8e15b6e` is not H9's confirmatory draw, because the frozen harness
    does not build R24's and R25's worlds.** Ruled by the Org research lead on 17 December 2026, after the draw and
    before any posterior. No posterior has been run on any confirmation seed.
    - **Seeds from `9f8e15b6edff677264c057b1878773aafb67aca9`** (pull request #2363, a merge commit whose second
      parent is the approved head `13b0a6612`). *S* = `H9/theories` gives base 3822548701 by the record's
      `seed_base`, which reproduces the record's three examples. No candidate falls in 1 to 1000.
    - **The draw, made by MEBN Learning implementer 1 and checked by me.** Evidence:
      `python/mebn-learning/docs/evidence/h9-draw-9f8e15b6e/`, with sha256 in its `SHA256SUMS`.
      - **Code:** a clean detached checkout of `1a8f0e533` (`git status` empty), with the core, plug-in and learning
        classes built from it. The engine block shows `1a8f0e533` for all three, no `+dirty`, `citable` true,
        `allow_old_core` false, pruner `bayes-ball`. The class digests are core `7470ce69…`, plug-in `e9ba3580…`
        and learning `2c0cca56…`, the same as at `08f75d254`, as the diff is `h9.py` only.
      - **`OUT1`:** `--cap --seeds` 3822548701 to 3822548720. 19 theories, with 3822548716 skipped (its learned
        theory has no parent).
      - **`OUT2`:** by entry 50's rule, the same command with 3822548721 added. 20 theories: 3822548701 to
        3822548715 and 3822548717 to 3822548721. 3822548716 was skipped for the same reason, and no candidate
        for any other reason. 1000 queries were sized in 200 cases at L = 130,000, with 0 redrawn and 0 not drawn,
        and every theory reports 0 references left out.
      - **No choice was made:** the files of `OUT1` are byte-equal to those of `OUT2` for the 19 shared theories, so
        the second folder differs from the first only by the candidate the rule added. No other run was made.
        `OUT2/files-sha256.txt` (263 files, sha256 `8f78f4cc…`) records every case file. No `H9Test`, `h9_run`
        memory or compare run, or reference posterior was run.
    - **The finding.** The frozen generator learns each theory on a G-main world of **4 root entities**
      (`ROOTS = 4`, `preset("G-main", root_entities=ROOTS, ...)` in `h9.py`), and draws each query world with
      **4 root entities** (`_world(rng, ..., ROOTS, FAN_IN, 0.5)` in `draw_case`). R24 fixes training at
      `G-main/200`, and gives as its reason that at 4 root entities, "a size G-main doesn't have", too few
      families have a parent. R25 fixes query worlds at **2 root entities**. `ROOTS = 4` has not changed since
      the harness merged (#2053), and the freeze (entries 44 to 50) didn't check it. The drawn training world of
      `h9-3822548701` has 120 relation rows, a world of 4 root entities. The 20 training worlds have 64 to 120
      relation rows each (`OUT2/references/` in the evidence). Implementer 1, who wrote `ROOTS = 4` in
      #2053, says it was chosen to keep case worlds under the exporter's 2^20-cell guard, before R24, and was
      never checked against R24 or R25. Merged code never trained at 200 root entities, so "G-main/200" in
      comments on #2076 doesn't describe merged code. Plan 1.4's figures came from an uncommitted generation whose
      settings weren't recorded, and stay unverified (entry 48).
    - **Ruling.** H9's registered worlds are R24's and R25's. A draw from other worlds is not H9's confirmatory
      draw. This draw is kept and reported with its freeze (plan §1, rules 2 and 8), and no posterior is run on
      it, now or later. R24's floor and the #2192 scan are not checked on it, since its theories are not H9's.
      R24 and R25 stand, and the plan doesn't change.
    - **What else rests on the 4-root worlds.** Entry 48's L of 130,000 and its floor sizing, R28's acceptance
      run, and R31's identity re-check were all made by the same harness on development worlds of 4 root
      entities. They stay as records of what was run, but they don't set L or decide R28 and R31 for R24's and
      R25's worlds.
    - **The way on, in order, each step a pull request reviewed as before:**
      1. the harness builds R24's training worlds and R25's query worlds, with a test that reads the root
         entities and fan-in back from a drawn world. `G-main/200` is `preset("G-main", root_entities=200)` with
         nothing else overridden. G-main's fan-in is 3 (plan §2.1: three times as many entities at each further
         level, the preset's default), so the frozen `FAN_IN = 2` departs from G-main too. Query worlds have 2 root
         entities at G-main's fan-in, drawn by rejection to at most 8 related instances, with attempts seeded
         `[seed, case, attempt]`. Any other fan-in for them needs a ruling first;
      2. the L run, the floor sizing, R28's comparison and R31's identity check are made again on development
         seeds at that commit, with the rules of entries 44 to 48;
      3. a new run commit (that commit plus `SIZE_CAP_CELLS`) and a new run-freeze entry, which also states the
         root entities and checks them in the draw;
      4. seeds from that merge alone, with *S* = `H9/theories` and entry 50's rule.
      Run freezes `a801469b5` (superseded unused) and `9f8e15b6e` (this draw, not used) are reported with the
      final one.
52. **R46 (reading): H5 has three places, not four.** Ruled by the Org research lead on 22 December 2026, before any
    real database was downloaded or loaded; no H5 data exist. Posted on
    [#1984](https://github.com/UnBBayes/unbbayes/issues/1984#issuecomment-7941177391).
    - **The two meanings.** Plan §2.3: "If fewer than three enter, RelBench databases take the free places." The free
      places can be the places below three, the number of the rule's own condition, or the four places of the classic
      four.
    - **Ruling: three.** The condition fixes three as the number below which the list is completed, and the free places
      are the ones it leaves empty. Reading four would leave the condition's "three" with no work to do: three classics
      entering would also need a fourth database, which the rule does not say. H5's bar is written in fractions and
      holds for any number of databases; amendment 6 spells it out for three, and Rommel approved that text
      ("approve amendment 6", #1984).
    - **What four would have added:** rel-salt, the next smallest by rows (CC BY-NC-SA 4.0; 4,257,145 rows in the
      RelBench paper). It does not enter.
    - **The row counts.** The licence record lists all eleven RelBench databases of v1 and v2, each with its licence and
      two counts: the paper's (Table 1, rows up to the test cutoff) and the Hugging Face cards' (whole tables). In §2.3,
      rel-f1's 97,606 in the older table is the card's count and 74,063 in amendment 6 is the paper's. "Next smallest by
      rows" uses the paper's counts; the order is the same under both.
    - **One gap, checked before any download.** The record does not say whether RelBench's `contrib` collection holds more
      databases. If it holds one with fewer rows than rel-arxiv whose licence allows research use, that is reported as a
      deviation before anything is loaded.

53. **H9 run freeze, part 5: the run commit and the frozen settings after R40 to R44.** Recorded by the Org research lead on 22 December 2026. No confirmatory H9 data exist. No confirmation seed has been derived from any commit except `a801469b5` (none drawn) and `9f8e15b6e` (drawn, not used; entry 51).
    - **Run commit.** the head of this pull request: `7f3fba424` (#2418, the R45 harness of #2410, after #2391's merge `fbc59bb18` and its double pass of R43) plus one line in `h9.py`, `SIZE_CAP_CELLS: int | None = None` becoming `SIZE_CAP_CELLS: int | None = 530000`. In the package's code the diff between the two is that line alone. The tests change only to fit the frozen value: `test_the_cap_constant_fails_while_it_is_unset` now sets the constant to `None` itself, and `test_the_cap_constant_is_the_frozen_l` checks 530,000. The rest of this pull request is this entry and the evidence.
    - **The form under test (Rommel, 21 December 2026, verbatim: "B for H9"; R45).** H9's primary comparison is the **direct form** (`h9.hubcounts=false`) against the Python reference, within 1e-6. The hub (count) form runs for every query and is reported beside it as secondary. A hub difference above 1e-6, or a hub form that doesn't fit, is a secondary finding, and R33 becomes a secondary report. The reason is development precision data only, decided before any confirmatory data existed. On the 1000 development queries at `7996f19cc`, float32 rounding reached 7.68e-07 in the hub form and 2.65e-07 in the direct form. Extending the tails to 1e-6 gave a 30–80% chance (hub) against about 1% (direct) that a 1000-query draw has a query above 1e-6 from float32 alone (#2076, comments 7940487144 and 7940563181). The plan's text names no form, so the plan's text and hash don't change. The report lists this as a change made before any confirmatory data.
    - **Worlds (R24, R41).** Training: `preset("G-main", root_entities=200)`, at G-main's fan-in of 3 (`TRAIN_ROOTS = 200`, `training_config()`). Query worlds: 2 root entities at fan-in 2 (`QUERY_ROOTS = 2`, `QUERY_FAN_IN = 2`), subclass probability from G-main (`P_SUBCLASS`), at most 8 related instances (`MAX_RELATED = 8`). They are drawn by rejection with attempts seeded `[seed, case, attempt]`, up to `WORLD_ATTEMPTS = 1000`; beyond that the case is not drawn, with reason `max_world_attempts`. Evidence is drawn per query `EVIDENCE_DRAWS = 2` times. The test that reads the root entities and fan-in back from a drawn world is `test_h9_builds_the_registered_worlds`.
    - **Size cap (amendment 4, R39).** L = **530,000** cells. Each query is sized in **both** forms and is redrawn if **either** form's largest clique exceeds L (R45). L comes from R44's memory run at the R45 merge, which measures both forms, each in its own JVM. All 1000 development queries stayed under the 20.00 GB budget in both forms (largest footprint 1.11 GB, `h9-20:case-02:3`, direct form, with the double pass in the same JVM). So by R39 L is the largest clique measured over both forms, 531,441 cells (`h9-12:case-04:2`, direct form; its hub form is 768 cells), rounded down to two significant figures as the plan says: 530,000. (#2076's rerun post quotes 531,441, the figure before rounding; the cap is 530,000.) At this L one development query, `h9-12:case-04:2`, is above the cap; in the floor sizing (h9-22 to h9-41) five are, all in the direct form and two also in the hub form. A query above L is redrawn up to `MAX_ATTEMPTS = 20` times per kind, then reported as not drawn. The exporter's guard stays `MAX_CELLS = 2^20`.
    - **R44: what was rerun at the R45 merge, and what carries over from `7996f19cc`.** Implementer 1 ran sizes and memory in both forms, R28's compare and the floor sizing (seeds h9-22 to h9-41) from a clean checkout with `--require-citable`, on the development set regenerated in #2393 (#2076, comment 7948741132; evidence `python/mebn-learning/docs/evidence/l-run-7f3fba424/`, with its SHA256SUMS).
      - Equality: the set regenerated at `7f3fba424` (263 files) hash-equals the committed `resources/h9` and the `7996f19cc` set, and the 1000 query keys are the same at both commits. For every one of them the largest clique, the total cliques and the float32 posterior difference of each form, and every comparison figure and status, are identical to `l-run-7996f19cc` (`diff-vs-7996f19cc.txt`).
      - Outcome: R31's pruner identity check and R43's isolation carry over from `7996f19cc` as recorded there; they were not redone.
      - R28: 1000 compared; worst hub vs direct 8.94e-07, hub vs learner 7.68e-07, direct vs learner 2.65e-07, all within 1e-6; no query unchecked, mismatched, direct-only or not built.
      - Floor sizing (h9-22 to h9-41): 1000 sized in both forms; largest clique 8,388,608 (direct) and 4,194,304 (hub), none above 10,000,000; 5 above L.
      - Memory: 1000/1000 ok in each form; peak 1.11 GB, with the double pass in the measures. Double precision: 1000 of 1000 with a double posterior in each form, worst double vs learner 3.48e-08; no query with a float32 difference above 1e-6 in either form.
    - **The engine since `08f75d254` (R31, R42).** Core and MEBN main code changed only in: the Javadoc note in `JunctionTreeAlgorithm` and the `PotentialTable` `checkedTableSize` guard (#2244), both before `7996f19cc`. Between `7996f19cc` and `7f3fba424` the changed core classes are GUI, assistant and I/O classes only (`ChatClient`, `AboutPane`, `NetworkWindow`, `PNEditionPane`, `GuiResources` and `_pt`, `AccessibleNames`, `PluginAwareFileExtensionIODelegator`, `UnBBayesPluginContextHolder`), more than R42 named because main moved on, none on the inference path. In the MEBN plug-in: `DoublePosterior` (R43), `HeadlessMebn` and `HeadlessMebnCli` (#358, unused by H9), and `EntityTree` (#2192, on the SSBN path; the identical cliques and posteriors show it changes no H9 network); in the learning module `DoublePass`, `H9Query` and `RoundTrip`. The triangulation code and its constants are unchanged, which is R42's reading of R31's condition. Class digests at the run commit: core `3da446e6…5b87`, plug-in `6be0104f…0bb9`, learning `d78c54f0…650e` (full values in `memory/h9-memory.md`). The probe `d937efc8f` is on main, which replaces entry 49's sentence that the probe "is in no build".
    - **Precision (R43).** The junction tree propagates in float32. For each query the run records a double-precision posterior on the engine's own junction tree (`DoublePass`). A confirmatory query whose float32 direct-form posterior is more than 1e-6 from the reference counts as the documented limit only if its double posterior is within 1e-6. H9 is then "not supported" for that query, not refuted. Any other difference above 1e-6, a null double included, is a refutation.
    - **Data set and seeds.** *S* = `H9/theories` (entry 50), with entry 50's rule from base + *i* to 20 theories. This pull request is the run-freeze pull request of plan §1, rule 1. It is merged by the Uber TL, who is not the author of the frozen code, with a merge commit (`--match-head-commit`). That merge commit's SHA is `<c>` in `seed_base(<c>, "H9/theories")`, and nobody derives seeds from any other SHA.
    - **Part 6, before any posterior** (the TL's list and entry 49's):
      - the draw from a clean checkout of the run commit;
      - every candidate skipped, with its reason;
      - every rerun folder;
      - a read-back of root entities and fan-in;
      - redraws and not-drawn counts by kind (R25);
      - R24's floor on the queries drawn (a shortfall needs an amendment Rommel agrees to);
      - the #2192 scan (R34);
      - the sha256 of the case files.
    - **Freezes reported.** `a801469b5` (superseded, unused), `9f8e15b6e` (drawn, not used, entry 51) and this one.

54. **H9 results: supported.** Read by the Org research lead on 22 December 2026 on #2076
    (https://github.com/UnBBayes/unbbayes/issues/2076), from the confirmatory draw and run made by MEBN Learning
    implementer 1. Evidence: `python/mebn-learning/docs/evidence/h9-confirmatory-40a0d5052/`, with its `SHA256SUMS`.
    - **Seeds.** From the run freeze `40a0d5052bab574aafeb13f11079879c1d589a66` (#2456's merge) alone, with *S* =
      `H9/theories`: `seed_base` = 3851096056 (entry 50). The candidates were base + 0 to base + 19. None was skipped
      (no learned theory without a parent), and none falls in 1 to 1000. So the 20 theories are `h9-3851096056` to
      `h9-3851096075`.
    - **Code.** Every step ran from a clean detached checkout of the run commit `1fcf1f5ee` (entry 53), with
      `git status` empty before and after. The core, plug-in and learning classes were built from it. Every engine
      block reads `1fcf1f5ee` for all three commits, `citable` true, `allow_old_core` false, pruner `bayes-ball`,
      and entry 53's class digests. `git diff --stat 1fcf1f5ee 40a0d5052` lists 27 files (workflows, docs,
      `mcp/eval`, the `unbbayes.learning` module, the core's `actions` classes and assistant evaluation), none on
      the MEBN or H9 path.
    - **Part 6, the draw, recorded before any posterior** (#2076, comment 7949933362, accepted by the research lead
      and checked by the Uber TL):
      - **One draw folder.** The first call, `python -m mebn_learning.h9 OUT1 --cap --seeds ...`, exited at
        argument parsing and wrote nothing: zsh's `seq` had printed the seeds as `3.8511e+09`. Its command and
        output are kept. The same command was then run once with the seeds written out. It is the draw; there
        were no rerun folders.
      - **Worlds (R24, R25, R41).** 200 cases were drawn and 0 not drawn. 16.47% of 1214 query worlds were
        accepted, with a mean of 6.07 attempts per case and a maximum of 186. Every theory had 0 references left
        out. The read-back gave 200 root entities and 600 at the next level (fan-in 3) in all 20 training worlds,
        and 2 root entities and 4 at the next level (fan-in 2) in all 200 query worlds. The largest related count
        of any query was 8.
      - **Size cap (amendment 4, R39, R45).** L = 530,000 cells, in both forms: 1003 queries sized, 1000 kept,
        **3 redrawn**, **0 not drawn**. All 3 were over L in the direct form only: one descendant query and two
        evidence draws of one hidden-cause query, all in `h9-3851096065`.
      - **R24's floor**, counted on the 600 hidden-cause queries drawn, in distinct families checked:
        - two parents: **55**;
        - a gate: **42**;
        - `ANY` over a to-many slot with c ≥ 2 and an instance hidden: **107**;
        - a hidden ancestor two steps above the queried node: **79**.

        Each is at least 5, so the floor is met. The counter rebuilds each case's ground network from the case file
        with the harness's `ve.ground`, and it reproduces the recorded hidden count of all 600 queries. The
        research lead accepted its four definitions as R24's reading.
      - **#2192's pattern (R34).** The run commit's exporter writes 6 MFrags of the drawn theories with two
        ordinary variables of one type, each bound by its own context node, the same in both forms. 18 drawn
        queries are on those families.
      - **The sha256 of the files the draw wrote** (265 files, 200 of them case files) is in
        `draw/files-sha256.txt`. The list hashes to `63739b78eeb031f2f4e6b2bd17d4b82a072d5b251669533bbd2acc9ee0228311`.
    - **The run** (#2076, comment 7951163811) was made on exactly that draw, after both GOs. It ran `h9_run --sizes`
      and the R27 memory run: each of the 1000 queries in the direct form and then the hub form, each in its own
      JVM under heavyrun (`--max-gb 20`, `-Xmx19g`), with the double pass (R43) in the same JVM. Both exited 0.
      - **Direct form (primary, entry 53):** 1000 of 1000 ok. **0 posteriors are more than 1e-6 from the Python
        reference**; the worst is 2.99e-07 (`h9-3851096059:case-03:4`). A double posterior exists for all 1000,
        the worst 3.02e-08 from the reference. By kind, the worst float32 differences are:
        - all causes: 8.48e-08 (200 queries);
        - hidden cause with other evidence: 2.68e-07 (381);
        - hidden cause with no other evidence: 1.62e-07 (219);
        - descendant: 2.99e-07 (200).
      - **Hub form (secondary):** 1000 of 1000 ok, 0 above 1e-6, worst 7.62e-07.
      - **Not built (R34, R23):** none in either form. The 18 queries on #2192's pattern all built and agree, with
        the worst direct-form difference 6.22e-08.
      - **Sizes:** the largest clique built is 524,288 cells (direct form) and 262,144 (hub form), under L. The
        sizes pass predicted each form's clique for 1000 of 1000 queries. The peak footprint was 1.15 GB.
    - **Reading: H9 is supported**, for the registered worlds and query kinds and for queries whose largest clique
      is at most L = 530,000 cells. The claim is no wider. Every one of the 1000 registered queries ran in UnBBayes
      in the direct form, and each posterior is within 1e-6 of the Python reference.
    - **R43 was never needed.** Both of R43's lists are empty in both forms, so no float32 difference had to be
      attributed to the documented limit. The precision of float32 propagation was not tested by this run.
    - **R45 was a change made before any confirmatory data.** Rommel's "B for H9" (21 December 2026) made the
      direct form primary and the hub form secondary. It was decided on development precision data alone, before
      any confirmation seed existed (entry 53). The plan's text names no form, so its text and hash don't change.
    - **R34's development-set note.** R34 said that no development MFrag has #2192's pattern. That described the
      development set before #2393. The current set (`resources/h9`, regenerated at G-main/200) has 9 such MFrags,
      and all 2000 of its (query, form) rows built at `7f3fba424`, which has #2192's fix (d57444b41). R34's rule
      doesn't change.
    - **Freezes reported.** `a801469b5` (superseded, unused), `9f8e15b6e` (drawn, not used; entry 51) and
      `40a0d5052` (this draw and run).

55. **H5 results: inconclusive.** Read by the Org research lead on 23 December 2026 on #2427, from the confirmatory
    run made by the research lead at the Uber TL's go. Evidence: `python/mebn-learning/docs/evidence/h5-confirmatory-e47644fc1/`,
    with its `SHA256SUMS`.
    - **Freeze and seeds.** The run-freeze commit is `e47644fc1` (#2619's merge, tag `research/h5-run-freeze`), and the
      run commit is its second parent, `832241c79` (harness `847c9e67e`). The seeds come from `e47644fc1` alone:
      H5/rel-f1 578342483, H5/rel-stack 3058378098, H5/rel-salt 1263024291 and H5/bootstrap 1189796096. The research
      lead recomputed them after the run, and they equal `h5.json`'s `run_freeze`.
    - **The run.** One run from a clean detached checkout of `832241c79`, under heavyrun: exit 0, 6,814 s, peak 28.0 GB,
      and no warning. It wasn't stopped or repeated. No arm, option or rule changed after any result was seen.
    - **Primary (A0 − `ONE`, held-out log-loss per attribute value, 95% cluster intervals, 10,000 resamples), each
      database on its time split (R46, #2427):**
      - **rel-f1:** +0.0187 [+0.0158, +0.0216], wholly above +0.01;
      - **rel-stack:** −0.0003 [−0.0013, +0.0008], below;
      - **rel-salt:** −0.0000 [−0.0001, −0.0000], below.

      Pooled over the databases: +0.0061 [−0.0003, +0.0187].
    - **Reading.** With three databases, H5 is supported if all three lie below and none wholly above, and refuted if
      two or more lie wholly above (plan, H5, version 1.8). Two lie below and one wholly above, so **H5 is neither
      supported nor refuted: inconclusive**, as the harness's verdict line says. The plan's "If refuted" branch
      doesn't apply.
    - **Secondaries, as registered:**
      - **Against `FLAT`:** A0 is better on all three databases, with every interval below 0: rel-f1 −0.652, rel-stack
        −0.267 and rel-salt −1.308.
      - **The second rule set** (A0 − `ONE`, no verdict): rel-f1 −0.0131 [−0.0163, −0.0099], rel-stack +0.0081
        [+0.0072, +0.0090] and rel-salt −0.0000. Every database lies below +0.01.
      - **The cell prior** (A0-CELL1 − `ONE`, no verdict): rel-f1 +0.0232 (above), rel-stack −0.0003 and rel-salt
        −0.0005.
      - **The share of learned parents that use a to-many slot:** 16 of 68 (0.235). The learned fragments are listed
        in `h5.md`.
    - **Exploratory notes** (read after the results; they carry no weight in the verdict, and no claim rests on them):
      - **rel-f1:** most of its excess comes from one template, `races.year`: A0 1.319 against `ONE` 0.724. A time
        split puts later years in the test set, and A0's learned parents for `year` (a `MODE` and an `ANY` over
        to-many slots) don't carry over to them.
      - **rel-stack:** only `badges` is scored, because posts, comments, votes, post history and post links reach no
        root user through the declared relations. Its result is about a narrow slice of the database.
      - **rel-salt:** A0 and `ONE` learn nearly the same parents (mostly `VALUE` slots), so its difference is close to
        0 by construction.
      - **Preprocessing:** the verdict on rel-f1 depends on the rule set. Under the second rule set every database
        lies below the bar.
    - **What may follow** (each is a new study with its own registration, not a rerun of H5):
      - a declaration review of rel-stack's relations, under #2425's rules and before any new data is used;
      - a look at how A0 handles a time-ordered attribute such as `races.year`;
      - and any change to the learner as a new hypothesis.
56. **Deviation: StarTrek has 24 arcs in the coverage of L-back, not 25.** Found by the Org research lead while ruling on
    #2584, and recorded on 24 December 2026 (#3040), after the demonstration's run record. No confirmatory data are
    concerned: L-back is a demonstration. Nothing had been learned from StarTrek data yet, and the coverage of the two
    models that had been run, Vehicle Identification and Fraud in Public Procurement, doesn't change. So no result changes.
    - **Why.** `StarTrek.owl` lists `ZoneMD` as its own direct parent, beside the real one, `ZoneMD` at the step before.
      UnBBayes skips such an entry (`createParents` in `BuilderStructureImpl`), so it is no arc of the model. The
      coverage tool counted it as an arc on the variable's own instances (A2).
    - **What changes.** StarTrek: 24 arcs counted, not 25, and 4 not stated, not 5. The five models together: 48 arcs not
      stated, not 49, and 3 of them on own instances, not 4.
    - **What doesn't.** No stated arc, no gate and no variable changes, so the reference inside the language is the same
      (20 slots and 7 gates for StarTrek). The model file isn't changed.
57. **Exploratory analysis, made after the results: plain guessing beside H5's losses.** Recorded on 24 December 2026
    (#2861, part C), after H5 had run and was read (entry 55). It isn't registered and isn't an amendment. Rommel
    approved it on these terms ([decision](https://github.com/UnBBayes/unbbayes/issues/2861#issuecomment-8007270678)).
    - **What it adds.** For each database and column, the held-out loss of the column's own frequencies in the training
      rows, on H5's splits, beside the published losses of the arms. Evidence:
      `python/mebn-learning/docs/evidence/h5-plain-guessing-exploratory/`.
    - **What doesn't change.** No arm ran again. H5's verdict, its evidence folder and every published number stay as they
      are, and no claim rests on this comparison.
    - **Why.** H5 compares A0 with `ONE`, which also learns, so H5 alone doesn't say whether either predicts better than
      guessing.
