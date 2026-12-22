# Evaluation plan — pre-registered

**Version 1.8.** Version 1.0 was frozen on 13 December 2026 (local date; 14 December UTC); version
1.1 is version 1.0 with amendment 1 (§11), written the same night; version 1.2 adds amendment 2
(§11), written on 14 December 2026 (local date; 15 December UTC); version 1.3 adds amendment 3
(§11), written on 15 December 2026 (UTC); version 1.4 adds amendment 4 (§11, last row), written
on 16 December 2026 (UTC); version 1.5 adds amendment 5 (§11), written on 22 December
2026 (UTC); version 1.6 adds amendment 6 (§11), written the same day; version 1.7 adds amendment 7
(§11), written the same day; version 1.8 adds amendment 8 (§11, last row), written the same day. Written by the
research lead of the MEBN Learning project. Rommel approved the plan on 13 December, and after the
freeze he confirmed the four rows of §11 that had been written after his approval (the rows above
"version 1.0, frozen"): who writes the confirmation domains and at what cost, the loader's rules,
the noisy-or margin, and the seed and licence rules. Amendment 1 came from the review of the
hand-over and replaces the seed rule he had confirmed; it also sharpens the wording of the two
freezes and says where the rehearsal of the authors' brief stands. It is merged only with his
agreement. His answers are recorded on issue #1719 of the repository. Amendment 2 came from his
remark of 14 December that the theories the learner is tested on are small and simplified, and
from his decision of that day on the research lead's note about it (issue #1761). It adds a set
of hand-built MTheories that are learned back as a demonstration (§2.6), three measures of
usefulness (§4), the rules of a second, richer brief for model-written domains (§2.2) and two
threats (§6). It adds no hypothesis and no bar, and it changes nothing that H1 to H10 use. It
is merged only with his agreement to its text. No confirmatory data existed when any of the
first three versions was written.

Amendment 3 came from his approval of benchmark B1 on 15 December 2026 (issue #1982), after a
pilot of B1 on OWL2Bench and a development study of the contexts that the learner named where
none was planted. It adds the benchmark: its data (§2.7), its arms (§3.4), four measures (§4),
hypothesis H11 with three primary tests and their bars (§5), four threats (§6), and its place in
the ablations, the cost, the order of work and the report (§7 to §10). It changes nothing that
H1 to H10 use. It is merged only with his agreement to its text. When it was written, the
confirmation runs of H1, H2 and H6 had been made and the research lead had read their reports;
no confirmatory data of B1 existed, and no seed of B1 exists before its run freeze.

Amendment 4 came from Rommel's decision of 16 December 2026 (issue #2076) to cap the size of
H9's queries. It adds a size cap to H9's case rule and narrows H9's claim to the queries under
the cap (§5, H9). It changes no bar and nothing that the other hypotheses use. When it was
written, development runs of H9 had been seen; no confirmatory data of H9 existed.

Amendment 5 came from Rommel's decision of 21 December 2026 (issue #2409) on who writes the
C-indep domains: "gemini and local". Google's Gemini, called through its API, and four local
models of other makers write the five blocks; nobody writes a block by hand, and the rule for a
larger open-weight model of 70 billion parameters or more is dropped (§2.2, rule 1; §2.4; §3.3;
§6; §8). It changes no bar and no hypothesis. It is merged only with his agreement to its text.
When it was written, no C-indep domain had been written and no elicitor or learner had seen one.

Amendment 6 fixes the real databases of H5 by the licence rule of §2.3, after Rommel's decision
of 21 December 2026 (issue #1984): "apply the licence rule". No licence was found for any of the
classic four, so RelBench's rel-f1, rel-arxiv and rel-stack enter (§2.3, §2.4, §5 H5, §6). It
changes no bar. When it was written, no real database had been downloaded or loaded.

**What this file is.** The claims of this program, written as hypotheses with the result that
would refute each, fixed before the confirmatory runs. Everything in `pilot/` is the **pilot**:
it shaped the method and the thresholds below, so none of its numbers counts as confirmation.

**Status.** Frozen. The SHA-256 of this file is in `evaluation-plan.sha256` beside it. From
version 1.0 on, a change is an **amendment**: a new version number and a dated row in §11 with the
reason and with whether any confirmatory data existed when it was made. Two things are not fixed
yet and are named where they occur: the list of published models of C-pub (§2.2, by a rule), and
the brief for the authors of C-indep (§2.2). (Version 1.4 named two more: the larger open-weight
model of §3.3, which amendment 5 replaced by a named model, and which real databases enter, which
amendment 6 fixed by the licence rule of §2.3; amendment 8 then took rel-arxiv off that list,
because it keeps nothing to predict, and put rel-salt in its place.) Fixing the first
is an amendment made before the data it concerns are seen; the brief is fixed by the run
freeze of the named domains. Since version 1.2 three more are open, each fixed before the data
it concerns exist: the run record of the learn-back demonstration (§2.6: before any learner
runs on its data); the hypothesis that the set C-rich will test, with its bars and the number
of its domains (§2.2: by an amendment made after that demonstration and before the first C-rich
domain is written); and the brief of C-rich (§2.2: by its run freeze). Since version 1.3 two more
are open: the run freeze of B1, which fixes its harness, the generator with its options and the
pool of universities before any confirmation seed of B1 exists (§2.7); and a second ontology,
chosen by an amendment before its data are seen (§2.7).

**Where things are.** `pilot/` is the pilot code beside this file's package (the research notes
call the same folder `poc`). `approach.md`, `problem-formulation.md`, `related-work.md`,
`value-proposition.md`, `roadmap.md`, `pr-owl-extension.md`, `use-cases-and-benchmarks.md`,
`domain-isolation.md`, `realistic-mtheories.md`, `b1-pilot-report.md` and
`b1-invented-contexts-findings.md` are research notes: they give the reasons, and
they are not in the repository yet. No test below depends on them: every test is defined by this
file and the code.

---

## 0. The plan on one page

```mermaid
flowchart LR
    P["Pilot (done)<br/>seven experiments, one re-run by model tier,<br/>generated data, four design domains"] --> F["Freeze<br/>code, seeds, prompts,<br/>thresholds, this file"]
    F --> C1["Confirmation 1<br/>generated theories<br/>H1, H2, H6"]
    F --> C2["Confirmation 2<br/>new domains, real data<br/>H3, H4, H5, H10<br/>by model tier"]
    F --> C3["Engine<br/>export to UnBBayes<br/>H9"]
    C1 --> R["Report<br/>every primary result,<br/>negative ones included"]
    C2 --> R
    C3 --> R
    R --> L["Later, second study<br/>H7 head-to-head<br/>H8 first-order questions"]
```

| # | claim | primary measure | refuted if | pilot |
|---|---|---|---|---|
| **H1** | the relational score recovers parents and aggregators better than a fair flat baseline | slot F1, relational minus one-row baseline, at 100, 200 and 500 root entities | the 95% interval reaches 0 at any of the three sizes | 0.894 against 0.723 at 200; 0.938 against 0.776 at 500 |
| **H2** | context nodes can be learned and pay for themselves | exact recovery of a planted gate; held-out log-likelihood against "no context" and "context as a parent" | recovery below 0.70 at 200 root entities, false gates above 5% from 50 up, no gain over "no context", or worse than "as a parent" by more than 0.005 nats | 0.83 recovery, 0% false gates; −0.5855 against −0.6941 and −0.5918 |
| **H3** | an elicited prior with learned, capped trust is safe and useful **on domains that played no part in the design** | slot F1, recommended arm minus uniform prior | safety: for any elicitor the pooled loss exceeds 0.02 (0.05 on twins). Benefit, **tested for each model tier apart**: pooled gain of the tier's independent elicitors at the two smallest sizes below 0.02 | worst case −0.009. Gain at the two smallest sizes: +0.028 small local models, +0.025 mid-size open weights, +0.169 one frontier model of the author's family (not independent) |
| **H4** | the trust is learned correctly and travels between domains | learned trust against the calibration slope; gain of carried-over trust | learned and oracle trust differ by more than 0.75; carrying trust over adds nothing at small sizes | within 0.75 for all seven models; carried trust adds +0.005 (small local), +0.006 (mid-size) and +0.028 (frontier) at the two smallest sizes |
| **H5** | on real relational databases the learner predicts no worse than flat baselines | held-out log-loss per attribute value | worse than the one-row baseline by more than 0.01 nats on more than one database in four | none |
| **H6** | what is learned at one domain size holds at another | excess log-loss at 1, 6 and 12 related instances after training at 3 | the lead over the flat baseline is lost at any fan-in, or the loss at 6 and 12 exceeds the loss at 3 by more than 0.01 nats | lead +0.06 to +0.11; 0.009 and 0.010 against 0.013 |
| **H7** | an explicit model loses on column prediction and wins on diagnostic and aggregate queries over small databases | AUROC (prediction); log-loss and absolute error (other queries) | a network trained with masking matches it on diagnostic and aggregate queries | none |
| **H8** | a kept model answers sets of related first-order questions more accurately and more coherently than a model drafted per question | share of answers within 0.05 of the exact value; violation of probability identities | the per-question system matches on both | none |
| **H9** | a learned theory runs in UnBBayes and gives the same answers, for queries whose largest clique is at most L cells (since version 1.4) | absolute difference between engine and reference posteriors | any difference above 1e-6 that is not a documented limit of the engine | none; one limit found by reading the source (§5, H9) |
| **H10** | **model tier:** the learned trust follows the measured quality of the language model, a model with nothing to say is ignored, and the cap protects the small local tier | rank correlation of learned trust with statement quality over all elicitors; trust and loss of an elicitor at chance; recommended arm against the same arm without the cap and against a fixed weight, in the small tier | correlation below 0.5; trust above 1 or a loss beyond 0.01 for the elicitor at chance; the cap makes the small tier worse by more than 0.005 | correlation 1.00 over seven models (0.31 with size); the 3B model at chance: trust 0, loss 0.001; small tier: +0.009 against no cap, +0.043 against a fixed weight |
| **H11** (since version 1.3) | **an ontology's defined classes:** on data with incomplete class assertions, recomputing a defined class lets the learner claim a planted context; it claims none where none is planted; and a definition mined from the record serves as well as the axiom | share of replicates in which a context is *claimed* (§4): the planted one, axioms applied minus the record as it is; any, where none is planted; the planted one, mined definition minus axiom | (a) the first difference reaches +0.10; (b) a context is claimed in more than 10% of the replicates where none is planted, at any size; (c) the axiom beats the mined definition by more than 0.05. Each part has its own verdict | development data of B1, a pilot and a study on one generated university (§5) |

**First study:** H1 to H6, H9 and H10. **Second study:** H7 and H8, which need the engine and more
baselines. H7 and H8 turn two of the three absences named in `related-work.md`, §8.11, into
experiments; a full study of an agent using a first-order engine stays open.

**Every result that involves a language model is reported by model and by tier** (small local,
mid-size open weights, frontier lab models; §3.3). No number pools tiers.

**Beside the two studies, since version 1.2:** a track that asks how far the learner is from
the MTheories people build by hand. It has the learn-back demonstration of §2.6 and the
measures of usefulness of §4, and it prepares the richer model-written domains of §2.2
(C-rich). It tests no hypothesis yet, and none of its numbers counts as confirmation.

**Also beside them, since version 1.3:** benchmark B1, which asks what an ontology adds when
class assertions are incomplete (§2.7, H11). It is a study of its own, with its own run freeze,
its own seeds and its own family of primary tests for rule 6. It waits for neither of the two
studies (§9).

---

## 1. Rules

1. **Two freezes.** *The plan freeze* is this file: frozen at version 1.0 and changed since only
   by the amendments of §11, each with its hash. *The run freeze* comes before any confirmatory
   run of a part of the study: one commit on the main branch of the repository holds the code, the
   prompts, the list of language models with their tier, exact versions and settings (§3.3), the
   list of data sets, and the version of this file. It is the commit that the merge of the
   run-freeze pull request creates, and someone other than the author of the frozen code merges
   it. Its SHA goes into the report and gives the seeds (rule 2). For the named domains the run
   freeze also holds the brief, the validator and the runner of §2.2, and *the seal* follows it: a
   later commit, merged before any model is asked about the domains, holds the hash of the sealed
   confirmation domains, which stay private until the report. The confirmatory scripts read no
   file that is not in the run-freeze commit, apart from the sealed domains and cached model
   answers produced after it.
2. **Pilot and confirmation never mix.** The four design domains of Experiment 3 and every seed
   used in `pilot/` or in a development run of the package are pilot data. Confirmation uses new
   domains and **seeds that nobody chose and that do not exist before the run freeze**: the base
   seed of a data set *S* is the integer given by the first eight hexadecimal digits of the
   SHA-256 of the text `<c>:<S>` (UTF-8), where `<c>` is the SHA of the run-freeze commit of the
   part that *S* belongs to (rule 1), as 40 lower-case hexadecimal digits, and *S* is the set's
   name followed by whatever distinguishes the data set inside it, joined by `/` (for example
   `G-main/200` for G-main at 200 root entities, or `C-indep/areas`). Item *i* of the data set,
   counted from 0, uses base + *i*. The run freeze lists every *S* it uses. Nobody picks the SHA
   of a merge, so nobody picks a seed; and because the seeds follow from the commit that freezes
   the code, nobody can generate confirmation data, or run on them, while the code can still
   change. If a part is frozen more than once, every freeze and what was run on it is reported
   (rule 8). Version 1.0 derived the seeds from the hash of this file, so anyone could compute
   them before the run freeze; the review of the hand-over found it (§11).
3. **One primary test per hypothesis part**, named in §5. Everything else is secondary or
   exploratory and is reported as such.
4. **Intervals.** Paired differences on the same datasets. 95% percentile intervals from a
   cluster bootstrap with 10,000 resamples; the cluster is the unit that generalises: the random
   theory for generated data, the domain for named domains, the database for real data. Datasets
   are resampled inside clusters.
5. **Outcomes.** *Supported:* the interval lies on the claimed side of the threshold.
   *Refuted:* the condition in the "refuted if" column holds. *Inconclusive:* neither; reported
   as inconclusive, never as support.
6. **Multiplicity.** The primary tests of one study form one family; Holm's correction at 0.05 is
   reported beside the uncorrected intervals.
7. **Negative results are published.** `approach.md`, §6, says what each failure changes. The
   report carries every primary result.
8. **Deviations** from this file are listed in the report with the reason and whether they were
   made before or after seeing confirmatory data.
9. **Language models by tier.** Each model belongs to one tier, fixed in the freeze by its size
   and hosting and never by its results (§3.3). Every result that involves a language model is
   given per model and per tier. A tier line pools the models of one tier and always stands
   beside their separate lines. No figure, table or sentence pools models of different tiers.

---

## 2. Data

### 2.1 Generated theories (the generator of the package, `docs/generator.md`; first written as `pilot/mebnlearn/core.py`)

| set | what it is | used for |
|---|---|---|
| **G-main** | 4 entity types, 4 or 5 relations, 3 or 4 attributes per type with 2 to 4 states, paths up to length 2, up to 2 parents per template, aggregators `VALUE`, `ANY`, `MODE`; a gating context on 40% of families with parents in half of the theories. Root entities: 10, 20, 50, 100, 200, 500, with three times as many entities at each further level. 200 theories per size | H1, H2 |
| **G-large** | as G-main with up to 3 parents and paths up to length 3, searched greedily; 50 theories at 100 and 500 root entities | scaling, exploratory |
| **G-shift** | G-main without gates, trained at fan-in 3 and tested at fan-in 1, 3, 6 and 12 | H6 |
| **G-out** | mechanisms outside the model class, one at a time: a noisy-or over a count; a hidden attribute of the parent entity; a three-bin discretisation of a latent Gaussian; 5% of relation ends rewired after sampling; 10% of values missing at random and coded as a state | H6 part C; robustness of H1 and H2, exploratory |

The pilot generator had 3 types, 3 relations, 2 or 3 attributes per type and 60 theories per
size. G-main is larger on every axis, so the pilot numbers are a guide to the thresholds and not
a forecast.

**Settings the first version left unstated** (fixed on 13 December 2026, when the implementer of
issue #1716 asked; `docs/generator.md` of the package explains each one):

| setting | registered value | source |
|---|---|---|
| rows of a probability table | each row from a Dirichlet(0.6), plus 0.04 per state, renormalised; the rows of one table at least 0.15 apart in total variation (the best of 200 draws; tables with more than 12 rows are exempt) | the pilot |
| number of parents | weights 0.2, 0.4, 0.4 for none, one and two; G-large adds 0.2 for three and normalises | the pilot |
| relations | a relation is a function from its source entity to one target entity, drawn uniformly. The first three relations form a tree in which a later type points at an earlier one; the others join random pairs the same way. So every relation is to-one forwards and to-many backwards, and no share of to-many relations is set | the pilot |
| fan-in | the ratio of entity counts between consecutive types, 3. A relation that joins types $k$ positions apart has $3^k$ related instances on average (9 or 27). The realised mean per relation is recorded with every data set, and H6 is analysed against the realised numbers | a clarification |
| subclasses and gates | one subclass per type; an entity is a member with probability 0.5; a gate is the subclass in 70% of cases and its negation in 30% | the pilot |
| G-out, sizes | 200 root entities for part (C) of H6; 50 and 200 for the robustness tables; gates as in G-main | new |
| G-out, noisy-or | leak 0.05; activation $q$ uniform between 0.15 and 0.40 | the pilot (Experiment 6) |
| G-out, hidden attribute | binary, with probability 0.4; it drives one attribute of its own type and one of a type that points at it. An arc learned between those two is counted apart, not as an error | new |
| G-out, discretised Gaussian | latent $= \beta z + \varepsilon$, with $z$ the mean state index of the related instances standardised on the training world, $\beta$ uniform between 0.8 and 1.5, and $\varepsilon$ standard normal; cut at the training terciles, which are reused in the test worlds. The parent then explains 39% to 69% of the latent's variance | new. The first implementation added noise of 1.0 to the raw index, which leaves the parent under 10% of the variance when it has two states or many related instances (computed for independent related instances) |
| G-out, rewiring and missing values | 5% of relation ends redrawn uniformly after sampling; 10% of values replaced by a state "missing" | new |

**Two sensitivity settings, secondary** (threat T1: the generator's sharpness is a lever nobody
sees). *Weak tables:* rows from a Dirichlet(1.0) with no minimum distance. *Rare subclass:*
membership 0.2. Each with 50 theories at 50 and 200 root entities, reported apart from H1 and
H2 and never pooled with them. Also secondary for H1: recall of planted parents by how much the
parent's column varies in the training world (the share of groundings outside its most frequent
value: under 5%, 5 to 20%, above 20%). An `ANY` over 27 related instances can be almost
constant, and no learner finds such a parent.

### 2.2 Named domains, for the elicited prior

| set | what it is | used for |
|---|---|---|
| **Design** | the four domains of Experiment 3 and their twins | pilot only |
| **C-indep** (called C-people before 13 December 2026) | 40 new domains (at least 32): eight from each of five authors (at least four), every author a language model of a different maker. A domain has three entity types, two to four relations and 9 to 12 attributes. An author receives one brief and nothing else, and writes a domain in two calls: first the schema with its names; then, for each attribute, which of the listed candidate slots really influence it (at most two). **No person and no Claude model writes a domain.** The files are sealed, and the hash of their manifest is merged into the repository before any elicitor or learner runs on them. They are published with the report | H3, H4, H10 |
| **C-twin** | for each C-indep domain, the twin: same names, every parent set redrawn at random among the slots that are not plausible parents | H3 safety |
| **C-cross** | no longer a set of its own: the cells of C-indep in which elicitor and author are the same model or two models of one maker. They enter no benefit test. Their gain minus the gain of the same elicitor on its other domains is the measured size of threat T3 | H10, secondary |
| **C-pub** | person-written models published before December 2022: ten expert-built networks from bnRep, drawn by seed among those with at most 20 discrete nodes whose record or paper says that experts built the structure; and the relational models of the PRM and MEBN literature that the language can express, transcribed arc by arc, with the page of the source, by an agent outside the research. Original and paraphrased names (§2.4). Before elicitation every elicitor is asked to recall each model from its citation alone. The list is fixed by an amendment before any elicitor sees a model on it | secondary: the one person-written truth in the study. Reported apart and never pooled with C-indep |
| **C-rich** (since version 1.2; not written yet) | model-written domains under a second, richer brief, which asks for what hand-built MTheories have and C-indep lacks (§2.6), as far as the learner can state and search it at the run freeze of C-rich. Written, validated, sealed and scored as C-indep is: no person and no Claude model writes one. Its six rules are below | usefulness on domains closer to hand-built MTheories (§4). The hypothesis, its bars and the number of domains come by a later amendment |

Data are sampled from each structure with random local distributions, 20 datasets per domain,
world and size (10, 20, 50, 100, 200 root entities).

**Who writes, and why no person.** In the pilot the same model family wrote the plausible
structures and gave the best statements, so its score includes agreement of a family with
itself. Rommel's decisions of 13 December 2026: an author independent of the research writes
the confirmation domains, and no person does, he included, because whoever knows the hypotheses
is not blind. A language model that is given one brief through an API or a temporary chat can
read nothing else, so it is blind by construction. Five rules follow.

1. *Authors* (since version 1.5). Block G: Gemini (Google), called by a script through Google's
   API with the evaluation key of the Mac; the model is the first of Gemini Pro, Flash and
   Flash-Lite, in that order, that the key can call on the day of the rehearsal, and its label is
   recorded in the run freeze. Block O: `gpt-oss:20b` (OpenAI). Block N:
   `nemotron-3.5-lightning:30b` (NVIDIA). Block Q: `qwen3.5:9b` (Alibaba). Block M:
   `muse-glimmer-1.5:30b` (Meta; 32.5 billion parameters, digest 48d59e0e5f2d, Apache 2.0). The
   local models are called by a script through Ollama, one at a time. Nobody writes a block by
   hand. The brief and the area names are sent to Google for block G; they hold nothing
   private, and the report says so. Every author gets the same eight areas, drawn by seed (§1, rule 2) from the
   sections of the United Nations' industrial classification (ISIC, revision 4: 21 sections,
   lettered A to U) after two of them are set apart. Those two serve for trying and rehearsing the
   brief before the run freeze and are never test areas: they are the sections whose letters give
   the two smallest SHA-256 values of the text `<h>:C-indep/rehearsal:<letter>`, where `<h>` is
   the SHA-256 of this file at version 1.0 (§11). That makes them J (information and
   communication) and C (manufacturing). The eight test areas are drawn from the other 19, and
   nobody knows them before the run freeze. A validator accepts or rejects an answer by its form
   only; nobody edits an answer; every accepted domain is analysed. An author with fewer than four
   valid domains after 24 schemas is dropped. With fewer than four authors or 32 domains the run
   waits, and the change is an amendment. A script completes each domain: for an influence that
   reaches several entities it draws the aggregator by seed, and it draws the twin.
2. *Isolation and order.* The brief has no example from a real area and names no method,
   hypothesis or result. The method is frozen before the first author is called (§1, rule 1). A
   steward session that has not read the research runs the script for every block. The research lead does not open the sealed folder before the confirmation run and
   is told the manifest hash and the counts per author, nothing else. Every raw answer,
   accepted or not, is hashed when it is written. The steward's isolation is a rule, not a
   technical wall (T15). The working protocol, the brief and the validator are the research
   lead's `domain-isolation.md`; their hashes are recorded with the seal, and they are published
   with the report.
3. *Who is scored.* No elicitor is scored for benefit on a domain written by a model of its
   maker. Claude Fable 5.2, the frontier elicitor, is therefore scored on every domain.
   `gpt-oss:20b` is not scored on block O, `gemma4:12b` on G, `nemotron-3.5-lightning:30b` on N,
   the two qwen models on Q, `llama3.2` and `muse-glimmer-1.5:30b` on M. Every elicitor but
   Claude Fable 5.2 is therefore scored on 32 domains.
4. *Habits of form.* An author and an elicitor can agree for reasons that have nothing to do
   with meaning: both may prefer the first candidates listed, short paths, or attributes of the
   same entity. Candidates are therefore listed in an order drawn by seed, apart for the author
   and for every elicitor (§3.3, rule 7), and the *renamed* arm of §2.4 is run on C-indep. What
   an elicitor gains with opaque names is habit of form; the gain with names is reported beside
   it (H3, secondary).
5. *What the result is called.* Benefit on C-indep is *agreement with structures written by
   models of other makers*. Models of different makers have read much of the same text, so this
   can overstate what a prior is worth on real data (T14). The check against the world is the
   real-data arm (§2.3), and H3 needs it for the unqualified claim. C-pub shows, on a small set
   that the models may have read, how far the result moves when people wrote the truth.

**C-rich, the second brief (since version 1.2).** Rommel's remark of 14 December 2026 was that
the theories being built are small and simplified. §2.6 counts what five hand-built MTheories
have beyond them. C-rich is the set that will carry such features into a confirmation, under
the same isolation. Six rules are fixed now.

1. *Same authors, same isolation.* Rules 1 to 5 above hold for C-rich as they do for C-indep,
   apart from the numbers that rule 6 leaves open: the authors and their blocks, the two
   rehearsal areas, the validator that judges form only, the steward, the seal, who is scored,
   the order of the candidates and what the result is called. C-rich has its own run freeze,
   its own seal and its own seeds (§1, rules 1 and 2), with set names that begin with `C-rich`,
   and its areas are drawn anew.
2. *The learner comes first.* The second brief asks for nothing that the learner cannot state
   and search at the run freeze of C-rich. A step of the learner beyond the primary runs is
   registered by an amendment, with a generated set with planted truth and a hypothesis for
   it. Which limits bind is read from the coverage of §2.6. The order is Rommel's decision of
   14 December 2026: first relations between two entities that are given as data, with
   variables of the pair; then time steps, with dependence on the step before.
3. *C-indep stays.* C-rich replaces no domain and no test of C-indep, and no result of C-rich is
   pooled with a result of C-indep.
4. *Decision queries.* With the truth, and before any data are sampled, the author also writes
   at least two decision queries in the form of §4: the attribute to predict, the state that
   matters and the attributes known when the decision is made. They are sealed with the domain.
5. *Trial, and validity by tier.* Before the run freeze of C-rich the brief and its validator
   are tried on the two rehearsal areas (J and C). The share of valid answers is reported for
   each author and each tier. An author is dropped by the rule of C-indep (fewer than four valid
   domains after 24 schemas), and nobody repairs an answer. With fewer than four authors the run
   waits, and the change is an amendment.
6. *What is not fixed yet.* The hypothesis that C-rich tests, its bars and the number of its
   areas and domains: by an amendment made after the learn-back demonstration of §2.6, which is
   the pilot for the measures of §4, and before the first C-rich domain is written. The text of
   the brief: by the run freeze of C-rich.

**Who wrote what is recorded.** Every named domain carries its author: the model, its maker and
its version or digest. The pilot breaks rule 3 for its one frontier model
(`pilot/exp3b_model_tiers/README.md`, finding 7), which is why its +0.21 is never quoted without
that warning.

### 2.3 Real relational databases

| database | size | why | licence |
|---|---|---|---|
| UW-CSE, Mutagenesis, Hepatitis, Financial (CTU repository, from the mirror `stanford-star/redelex`) | 4 to 8 tables; 712 to 1,079,680 rows | the classic statistical relational sets; small enough for scarce-data curves; the bar of the earlier note asks for at least two | not found stated; to be read per database before any download |
| rel-f1 (RelBench) | 9 tables; 97,606 rows | the one RelBench database under a million rows, with published neural results | CC BY-NC-SA 3.0 |
| one database with an ontology, built from notices published after the elicitors' training cut-offs: EU procurement notices as RDF with the eProcurement ontology, joined to GLEIF company records | to be sized | no model can have read a study of these rows; it is the audit use case of `value-proposition.md` | TED's legal notice and GLEIF's terms of use to be read (the repository's ontology note, #1517, records CC0 from GLEIF's open-data page) |

**Which databases enter.** A database enters only if its licence has been read and allows
research use; the licence, the source and the size are recorded with the download. The rule
looks at licences and at nothing else, so it cannot follow results. H5 is tested on those of
the classic four that enter. If fewer than three enter, RelBench databases take the free
places, rel-f1 first and then the next smallest by rows, and the amendment that fixes the list
is made before any of them is loaded.

**The list, since version 1.6 (amendment 6).** The licences were read on 21 December 2026 by a
session that had not read this plan, from the web, with no data downloaded; the record is
published with the report. **None of the classic four enters:** no licence is stated by the CTU
repository, by the original sources or by the repository's paper, and the mirror's label
"research use" is not the owners' licence. So three RelBench databases take the places, by the
rule:

| database | tables; rows (RelBench paper, up to the test cutoff) | licence as read | what it allows, and the duty on files we publish |
|---|---|---|---|
| **rel-f1** | 9; 74,063 | RelBench's sources disagree: CC BY-NC-SA 3.0 (its data card), CC BY 4.0 (a page of its site), not stated (its paper); the upstream licence was not found | research use under every reading. The strictest, CC BY-NC-SA 3.0, is followed: attribution, no commercial use, derived files under the same licence |
| **rel-arxiv** | 6; 2,146,112 | CC BY 4.0 | research use and redistribution, with attribution |
| **rel-stack** | 7; 4,247,264 | CC BY-SA 4.0 (posts before 2018 under CC BY-SA 2.5 or 3.0) | research use and redistribution, with attribution; **every derived file we publish (preprocessed tables, folds, learned theories with their counts) carries CC BY-SA, with the version of the posts it comes from** |

**Something to predict, since version 1.8 (amendment 8).** A database enters only if §2.3's
registered preprocessing (the main rule set), applied to its declaration file, leaves **at least one
attribute template**. The check is made by a dry load: the tables are read and the templates
counted, with no learning and no score. The declaration file is fixed before the dry load and is not
changed after it. The dry load reads the values only as §2.3's rules need them: to drop a column
with one value, and to treat a numeric column with at most six distinct values as categorical. It
makes no split, fits nothing and computes no score, so no result enters the check. A database that
fails it leaves the list, and its place goes to the next smallest eligible RelBench database by
rows, by the rule above. Rows are counted on one basis, the RelBench paper's, as in the table of
version 1.6: rel-stack 4,247,264, rel-salt 4,257,145, rel-trial 5,434,924 (rel-mimic, at
2,424,751, is not eligible). That database is downloaded only after this check is
fixed, and it is checked the same way. The dry loads of 22 December 2026 (#2425) found 25 templates
in rel-f1, 7 in rel-stack and **none in rel-arxiv**: its only columns besides keys are identifiers,
free text and dates, and a paper's category is a reference, while the learner does not model links.
So rel-arxiv leaves the list and no test uses it. Its place goes to **rel-salt**:

| database | tables; rows (RelBench paper) | licence as read | what it allows, and the duty on files we publish |
|---|---|---|---|
| **rel-salt** (SAP SALT, from RelBench) | 4; 4,257,145 | CC BY-NC-SA 4.0 | research use and redistribution: attribution, no commercial use, derived files under the same licence |

If rel-salt also keeps no template, rel-trial (ClinicalTrials.gov, US government data, attribution)
takes the place by the same rule, with no further amendment; the run freeze records which one
entered. H5 stays at three databases, and its bar is unchanged. Rommel chose this on 22 December
2026 (#1984), verbatim: "A".

The source, the licence page and the size are recorded again with each download. rel-mimic was
not eligible (credentialed access, no redistribution). The row counts differ from the data
cards, which count whole tables; the loader records the counts it reads.

None has a ground-truth structure. They are used in three ways (the tasks for the procurement
database and for a RelBench database with an ontology layer are worked out as benchmarks B2 and
B3 in `use-cases-and-benchmarks.md`, §5; nothing there changes a registered test):

- **held-out prediction** (H5, H7): entities of the root type are split into five folds with
  their dependants; for databases with dates, the last fifth in time is the test set;
- **scarce-data curves** (H3, benefit): the learner sees a random 2%, 5%, 10%, 25% or 100% of the
  root entities with their dependants;
- **silver standard** (H3, benefit): the structure learned with the uniform prior from all the
  data is the reference; statements never saw the data, so recovering that reference from a small
  sample with their help is a gain no author can have planted.

**Preprocessing, fixed here.** Numeric columns: three bins at the terciles of the training fold;
a numeric column with at most six distinct values is treated as categorical, one state per
value. Categorical columns with more than six values: the five most frequent and "other".
Missing values: a state of their own. Free text, identifiers and columns with one value:
dropped. Dates: dropped, except to order a temporal split. Which columns are identifiers, text
or dates is declared per database in a file written from the database's documentation before
any learning run; that file is part of the run freeze. A second rule set (two bins; top three
values; a numeric column with at most four values is categorical) is run as a sensitivity check.

**Relations.** A relation of the language is a function: every row points at exactly one row. A
table that links two entity types therefore stays an entity type with one relation to each,
whether or not it has attributes of its own. (The draft said that a link table without
attributes "becomes a relation"; the language cannot express that.) A dependence across such a
table is a path of two steps, which the primary runs allow. Whether two entities are linked at
all is taken as given: the learner does not model the existence of a link. A reference that is
empty in some rows, or that is made of several columns, is not used as a relation, and the
report lists every reference left out.

**Order on real data.** Real data come with no template order, and the first study learns none
(T10). The order is fixed before any learning: tables from referenced to referencing, ties by
name; inside a table, the columns in the order of the source. A dependence between a row and
the row it points at can then be learned in the forward direction, which loses nothing by
aggregation; an attribute of a referenced row cannot have an aggregate of its referencing rows
as a parent. Every system gets the same order. Secondary: the reverse table order, and 20
orders drawn by seed.

### 2.4 Schemas the models cannot have read (threat T2)

| arm | what changes | what it shows |
|---|---|---|
| **renamed** | every type, relation and attribute name becomes an opaque code; descriptions are removed | what the elicitor gets from structure alone. Expected: nothing; learned trust near 0; results equal to the uniform prior. On C-indep it also measures what author and elicitor share in habits of form (§2.2, rule 4) |
| **paraphrased** | names and descriptions rewritten with synonyms by one language model from a fixed prompt (`muse-glimmer-1.5:30b`, the tier M model added for the confirmation) and checked by script: as many names as before, none kept. That model's own results in this arm are reported apart | whether a gain on a public database or a published model is recall of it. A large drop means recall |
| **corrupted** | 25%, 50% or 100% of the statements permuted among the candidates of the same family | that the learner degrades towards the uniform prior and not below it |
| **unread** | C-indep domains and the post-cut-off database of §2.3 | results that cannot be recall. Of these, only the real database is reported as what a language model's prior is worth in practice; C-indep carries the label of §2.2, rule 5 |

Results on the CTU classics are reported apart from the "unread" arm; since version 1.6 the same holds for the three public databases of H5, which a model may have read. Structures learned on
them appear in papers, so a model may have read an answer that was derived from the very data we
test on. That breaks the assumption that statements are independent of the data
(`problem-formulation.md`, §8).

**By tier.** What a model has memorised depends on the model, so every arm of this table is run
for every elicitor and reported per tier. Published evidence, from a lookup on 13 December 2026
(read in part unless marked): verbatim recall of well-known tables is strong in one large
hosted model and weaker in its smaller sibling (125 against 35 of 136 rows of Iris completed),
and absent for a larger well-known table (Adult, 0 of 250) and for new data (Bordt et al. 2024, arXiv
2404.06209); only a small share of the identifier-to-label pairs of the Gene Ontology, Uberon,
Wikidata and ICD-10 is recalled exactly, more by the largest model tested and more for
concepts that are frequent on the web (Bombieri et al., arXiv 2401.14931, abstract only);
replacing entity and relation names by invented ones lowers link-prediction scores of language
models (arXiv 2311.09109). No controlled published comparison of small local and frontier
models on memorised schemas or ontologies was found. The project's own MCP evaluation is
first-hand evidence at pilot size: two hosted models of one lab gave the eight posteriors of
the Asia network right to three decimals from names and descriptions alone, in six runs of six,
and two open-weight models (20 and 8 billion parameters) showed no recall on any network
(`docs/research/evaluation/llm-memorization.md` in the repository, #1318). The same note warns
that a random twin mixes recall with plausibility, which is why the *unread* arm, and not the
twin, is the baseline here. Registered expectation, secondary: on public schemas
the drop from original to paraphrased names is largest in the frontier tier; on *unread* data
no tier drops. A public ontology used as input (`pr-owl-extension.md`) is treated the same way:
its class and property names are paraphrased in one arm, and results on a public ontology are
not reported as what a model's prior is worth.

### 2.5 First-order questions (H8)

Built from G-main theories with named-domain vocabulary. For each theory: a text that states the
model in English with its numbers; cases with 3, 10 and 30 entities; for each case, a set of 12
related questions (marginals, conditionals in both directions, a joint and its two factors, a
question about an entity added to the case) with exact answers computed from the theory. The
generator of the questions and their answers is part of the freeze.

### 2.6 Hand-built MTheories, learned back (a demonstration; since version 1.2)

| set | what it is | used for |
|---|---|---|
| **L-back** | five relational MTheories that people built by hand, as they are in `examples/mebn` of the repository: Vehicle Identification (`VehicleIdentification/VehicleIdentification.owl`), StarTrek (`StarTrek/StarTrek.owl`), Lahore Bombing (`LahoreBombing/LahoreBombing39.owl`), PROGNOS (`PROGNOS/prognos-v02.owl`) and Fraud in Public Procurement (`CGU/FraudInPublicProcurement-v04.owl`). Data are sampled from each, the learner runs on the data, and what it learns is compared with the hand-built model. The first two are Vehicle Identification and Fraud in Public Procurement (Rommel's decision of 14 December 2026) | a demonstration, and the pilot for the measures of usefulness (§4). **No hypothesis is tested on it** |

What the five have, counted from their files at commit `ec69cd937` on 15 December 2026 (UTC) by
a script of the research notes (`realistic-mtheories.md`):

| MTheory | MFrags | entity types | random variables | of two or more entities, none a time step | of an entity and a time step | that depend on another instance of themselves | most parents | context nodes |
|---|---|---|---|---|---|---|---|---|
| Vehicle Identification | 6 | 4 | 10 | 0 | 2 | 1 | 3 | 6 |
| StarTrek | 8 | 4 | 17 | 0 | 7 | 2 | 4 | 12 |
| Lahore Bombing | 8 | 4 | 18 | 14 | 0 | 0 | 4 | 3 |
| PROGNOS | 9 | 3 | 18 | 5 | 0 | 0 | 2 | 5 |
| Fraud in Public Procurement | 12 | 5 | 24 | 6 | 0 | 0 | 3 | 21 |

A random variable is a resident node. By this count the five are about the size of G-main and
of a C-indep domain (12 to 16 and 9 to 12 attributes). They differ in kind. A table of pairs,
which the language has by the rule of §2.3, can hold a variable of two entities, or of an
entity and a time step, when its pairs are given. What is missing shows in the dependencies: a
variable that depends on its own value at the step before; variables over every pair of two
types; conditions other than a subclass of the child's entity; chains of relations longer than
the paths that are searched; more than two parents; and rules of local distributions that the
aggregators do not reproduce, such as a count. The coverage defined below says how much of each
model each of these leaves out. A sixth model of the folder, Hepar II, has one entity type; it
is an ordinary network and is left out.

**Label and isolation.** Three rules.

1. People wrote these models, they are public, and the builders of the learner may read them.
   Every number obtained from L-back is called *learn-back (demonstration)*. It enters no
   confirmatory test, and it is never pooled with a generated set, C-indep, C-rich, C-pub or a
   real database.
2. A language model may have read them. A prior elicited for an L-back model is run with the
   arms of §2.4 and reported as "may have been read"; no claim of H3, H4 or H10 uses it.
3. A model of L-back enters C-pub only through the amendment that fixes the list of C-pub
   (§2.2), and it is marked there as a model the builders have worked on.

**Data.** A data set is sampled from the whole MTheory, also from the parts that the learner's
language cannot state, with the meaning the UnBBayes engine gives the theory: the engine
samples, or a sampler whose posteriors agree with the engine's within 1e-6 on small cases, as
H9 asks of an export. A *population* gives the number of entities of each type and how each
relation that is given as data (V2 and V3 below) is drawn. The tables are written by the rule
of §2.3. With each training world a test world is sampled, by the same population rule and
with a seed of its own. Populations, sizes (two at least) and seeds are fixed in the *run
record* of the demonstration, a commit made before any learner runs on the data. The seeds are
development seeds.

**Learner.** A0 with the settings of the primary runs: paths of at most two steps and at most
two parents. Every run names the commit of the learner; the first two models are run with the
learner of a run freeze of the generated-data part, unchanged. The template order given to it
is an order of the reference inside the language (below) in which every arc goes from an
earlier variable to a later one: at each step the first variable by name among those whose
parents are placed. Secondary: the settings of G-large, and the order rule for real data
(§2.3).

**Coverage: what the learner's language can state.** Counted on the MTheory alone, before any
learning. The language is that of the primary runs: attributes of one entity, with states;
relations that are functions, given as data; subclasses given as data and used as gates; paths
of at most two relation steps; the aggregators `VALUE`, `ANY` and `MODE`; and tables of pairs
by the rule of §2.3. Two readings are reported: *direct*, without tables of pairs, and *with
link tables*. The second is the language of this plan; the first shows how much of a model
needs no table of pairs.

| what | it is stated if |
|---|---|
| a random variable, direct | (V1) it has one argument and its values are states: an attribute of one entity. Or (V2) it has one argument, its values are the entities of one type, and it has no parents: a relation to one entity, given as data |
| a random variable, with link tables | V1 or V2. Or (V3) it has two arguments, true-or-false values and no parents: a relation between two entities, given as data and kept as the table of its true pairs. Or (V4) it has two arguments and states as values, and its pairs are given: one argument is a time step, or a context node of its own MFrag is a V3 relation of its two arguments. A V4 variable is a column of the table of its pairs and is written for those pairs only |
| an arc: a parent of a random variable in its MFrag, where the resident node behind an input node is the parent | all three hold. (A1) Child and parent are stated variables, and the parent is a V1 or a V4 variable: a relation given as data (V2 or V3) is no parent, since the language has no feature for the entity that a relation names or for whether a pair exists. (A2) The parent is another variable: a dependence of a variable on its own instances, another one or the same one, is not stated. (A3) For every population, the instances of the parent that the context nodes of the MFrag give to one instance of the child are those that one path of at most two relation steps reaches from the child's row, in the tables as §2.3 writes them. Steps are counted so: the same row is no step; a V2 relation is one step, forwards or backwards; a V3 relation is two steps, through its table of pairs; from a row of a table of pairs to one of its two entities, or back, is one step. A time step is an entity like any other, and a path may pass through its row. The arc is *stated loosely* if the path reaches those instances and also others that a context node excludes in one of two ways: by an inequality (the child's own instance, for example), or by a condition on an entity of the path, other than the child's, that filters them out. There is no third way. Where the others are excluded by a relation given as data, the context nodes tie the parent to the child along two chains at once (the same time step and the object of a report, for example); no single path gives those instances, and the arc is not stated on that path. It is also not stated if no relation that is given as data ties the parent's instances to the child (nothing does, or only an inequality does), or if the shortest path has more than two steps |
| a gate | a context node that is a true-or-false variable of the child's own entity, without parents, or the negation of one. For a child that is a V4 variable, a variable of one of the two entities of its pair counts, and the tables carry it as a subclass of the pair |

An arc whose parent the local distribution never names is left out of every count and listed.
For each stated arc the report records how the local distribution uses the parent: by its value
(the path leads to one instance); by whether some related instance is in one given state; by
that test for several states in turn; by whether all related instances are in one state; by a
count; or by a condition on two parents of the same related instance. `VALUE` reproduces the
first and `ANY` the second, and for a parent with two states also the fourth. The others are
approximated, and the arcs that use them are shown apart.

*Coverage* is the share of the random variables and of the arcs that are stated, in each
reading; loosely stated arcs count as stated and are shown apart. Context nodes are counted by
kind: those that tie variables along relations given as data (they make the paths of A3),
gates, inequalities, conditions on a parent's side, conditions on the child that are no gate,
and others; a conjunction is split into its parts. The *reference inside the language* of a
model is what is stated with link tables: its variables, its arcs (a loosely stated arc as the
path that reaches its instances) and its gates. A condition on the child that is no gate is not
part of it. The report lists these conditions: the sampled data can carry the dependence that
such a condition makes, and a learned slot on its variable then counts as an addition. Where a
variable of that reference has more than two parents, the primary runs cannot find them all,
and the report says how many arcs this puts out of reach. A case that these rules do not
decide is listed in the report with the reading that was taken. The coverage of the five
models is computed by code and committed before any learner runs on L-back data; a later
change to it is a deviation (§1, rule 8).

### 2.7 An ontology with planted theories: benchmark B1 (since version 1.3)

| set | what it is | used for |
|---|---|---|
| **B1** | universities generated by OWL2Bench (Singh, Bhatia and Mutharaju, ISWC 2020: a university ontology in four OWL 2 profiles with a generator of instance data, written to test reasoners). Its data have no attribute that could carry a dependence, so two-state attributes are added and a theory is planted over them | H11 |

**Label.** The pilot of B1 and the development study of 15 December 2026 are pilot data (rule
2): one university generated with seed 1, and the base seeds 361229898 and 209451230, which are
never used again. Their reports are research notes and are not in the repository.

**Universities.** A pool of 40 universities is generated once, at the run freeze of B1, by
OWL2Bench's generator in the profile EL, the profile of the pilot, with the options that the
freeze names; the generator's seeds follow rule 2 (data set `B1/pool`). A replicate draws 20
of them by its seed: 16 to train on and 4 to test on. A pool, because one university has about
50 thousand assertions to read. Everything of a university is used as generated, except the
classes named below.

**Sizes.** Five, nested inside a replicate: 50 and 200 students of its first training
university, drawn at random with everything else of that university kept; then 1, 4 and 16
universities. The report gives each size in students, in members of the class and in students
of the rarest value of the attribute that defines the class. The university of the pilot had
989 students, 198 members and 26 students of the rarest value. Held-out loss is measured on the
students of the four test universities.

**Added attributes and planted families.** Six attributes of two states each: `Demanding`
(course), `Supportive` (staff), `HasScholarship`, `HasStipend`, `Engaged` and `OnTime`
(student).

- `Demanding`, `Supportive` and `HasScholarship` have no parents.
- `HasStipend` equals `HasScholarship` for 97% of the students: a rule with exceptions, which
  no axiom states.
- `OnTime` depends on whether some course that the student takes is `Demanding` and on whether
  some advisor of the student is `Supportive`.
- `Engaged` depends on the world, below.

**Classes.**

- *Defined:* `PGStudent`. In the profile EL the ontology defines it as a student who is
  enrolled for a postgraduate programme. The generator records it for no student: it leaves
  the classes of students to a reasoner. The tables hold the kind of a programme
  (undergraduate, postgraduate or doctoral, as the generator asserts it) as the programme's
  attribute `Level`.
- *Independent* (secondary): `Cohort`, added by us, with no definition. Each student is a member
  with the probability that a student of the pool is a `PGStudent`. No axiom can recompute it
  and no rule can mine it, so it shows what is left when the ontology has nothing to say.
- *The recorded stand-in.* OWL2Bench records `TeachingAssistant` for exactly the postgraduate
  and doctoral students. The primary tables leave it out; the tables as published are secondary.

The generated theories of §2.1 draw the members of a class independently of every attribute
(`docs/generator.md`), so the false gates of H2 are measured for such classes only. A class
that an ontology defines follows an attribute's value, and part (b) of H11 measures the
contexts claimed on such a class.

**Worlds,** for the family of `Engaged`.

- *class:* inside the class, `Engaged` depends on a second parent, `HasScholarship` or
  `HasStipend`, drawn for each replicate; outside it has one row.
- *value:* `Engaged` depends on the level of the programme and on the second parent. No context.

**Planted effects in a stated range.** Every row of a planted table gives the first state a
probability drawn uniformly between 0.1 and 0.9. The marginal of `HasScholarship` is drawn
uniformly between 0.25 and 0.75. The marginal of `Demanding` is set so that, among the students
of the pool who take a course, the share with some demanding course equals a target drawn
uniformly between 0.25 and 0.75; the marginal of `Supportive` likewise, for the students who
have an advisor. The table of a family is drawn again until two things hold: (i) two rows that
differ only in the value of one two-state parent differ by at least 0.2; and (ii) in world
*value*, for every two levels of the programme, the absolute difference between their rows,
averaged over the two values of the second parent, is at least 0.2. So in world *value* every
level depends on the second parent by at least 0.2, and a context claimed there always denies a
planted dependence of that size. The sampler is part of the frozen harness.

**Records** of a class: each student's membership is flipped with probability 0.02, and then a
recorded member loses the assertion with probability 0 (S2), 0.3 (**S3**) or 0.6 (**S4**). S1
records every member and nothing wrong.

**Twins.** Ten twin theories over the same schema, drawn once by the seed of data set
`B1/twins`. In each, the families of the student's attributes are drawn at random from the
learner's language: parents, aggregators and, for one family in two, a context on the defined
class. A parent slot is drawn again when its most frequent value covers more than 90% of the
students of the pool. Replicate *i* uses twin *i* mod 10 beside the designed theory. The twins
are secondary.

**Questions.** Six written questions. The learned theory answers each with the test
universities' values as findings, and the answer is compared with the planted theory's own by
the mean absolute error. The questions are secondary.

| question | what is asked | given |
|---|---|---|
| Q1 · a cause, from linked findings | P(`Supportive(a)`) for each staff member `a` who advises three or more students | `OnTime` of every student that `a` advises, `Supportive` of their other advisors, `Demanding` of their courses |
| Q2 · a share over related instances | the expected share of on-time students in each department | `Demanding` of every course, `Supportive` of every advisor |
| Q3 · an entity added afterwards | P(`OnTime`) for a new student with 1, 3 or 6 courses and one advisor, all drawn by seed from the university; 100 students for each number of courses | the values of those courses and of that advisor |
| Q4 · a column (the control) | P(`OnTime(s)`) for each student | every other value |
| Q5 · the attribute with the context | P(`Engaged`) for a student of each level of the programme and each value of the second parent; the six kinds count equally | the level, the two candidates for the second parent, the class as the arm has it |
| Q6 · a share inside the class | the expected share of engaged students among the true members of the class, in each department | every value but `Engaged` |

**Seeds.** Rule 2, with the run-freeze commit of B1: `B1/pool` for the universities,
`B1/twins` for the twins, and `B1/<class>/<world>` for the replicates, where the class is
`defined` or `independent`. Replicate *i* uses base + *i* for everything drawn in it: its
universities, its second parent, its tables, its values and its records.

**A second ontology** is open. Until one is chosen, B1's results hold for one ontology. It will
be an ontology with instance data and a defined class that has instances, chosen by an amendment
before its data are seen.

**Isolation.** The code of B1 goes into modules that `confirm` does not import. Nothing of the
run freezes of the generated-data part changes.

---

## 3. Systems

### 3.1 Ours

| name | what it is |
|---|---|
| **A0** (`UNIF`) | the relational learner with a uniform structure prior: typed candidate slots, aggregators, exact family posterior, gate search, BDeu with equivalent sample size 1, template order given |
| **A** (`EB+T`, cap 0.5) | A0 plus the elicited prior: separate trust for assertions and denials, learned in the domain around the value carried from other domains, capped at half the complexity penalty of each family. **The recommended arm** |
| ablations | `EB` (no carried trust), `TRANSFER` (no revision), `FACE` (trust 1), `HARD` (constraints), cap 0.25, 0.75 and none |

**The cell prior `CELL1`, a secondary form (since version 1.7).** `CELL1` gives every cell of a
family's table one imaginary case (a Dirichlet with 1 per cell, of the K2 kind), in the family
score and in the fitted tables, in place of BDeu with equivalent sample size 1. Nothing else
changes: for an arm X that uses A0's prior (A0, A and its ablations, and the arms of B1 in §3.4),
X-`CELL1` is X with this prior. H3, H4, H5, H10 and H11 report each primary test again with the
`CELL1` form of its arms, as a secondary beside the registered result, on the same data, seeds,
sizes and intervals. Baselines (`ONE`, `FLAT`, the external learners of §3.2 and the baselines of
B1) keep their own registered settings, so H5's secondary is A0-`CELL1` minus the registered
`ONE`. It has no verdict or bar of its own, and it changes no primary test, bar or family of rule
6. H1, H2, H6 and H9 keep A0 as registered and are not rerun, and so do H7 and H8. The registered arms
keep A0's prior whatever the learner's default is, B1's included when the release named in its run
freeze has another default: each run freeze names the prior of every arm it runs.

*Why.* A development study (#2002), on B1 and G-main at development seeds only, compared seven
priors over table cells. Against A0's prior, `CELL1` cut the contexts named where none is planted,
found the planted table more often, raised false parents on templates without a parent by at most
0.02, and did not lower G-main's slot F1. It met the study's four conditions, fixed before the run.
Rommel chose it on 22 December 2026 (#2002), verbatim: "go with your recommendations on all three".

*The product default.* From release 0.5.0 of MEBN Learning, the first product release, `CELL1` is
the learner's default. Its release notes say that the choice rests on development data, and they
point to these secondary results once they exist.

**Carried trust in the confirmation.** The trust carried into a domain is learned from data
alone, with no use of the truth, on three datasets at 200 root entities from every other
confirmation domain that was written by another author and by no model of the elicitor's maker.
The pilot carried it from the other three design domains.

### 3.2 Baselines

| family | system | role | note |
|---|---|---|---|
| flat | `ONE`: one row per entity, one random related instance per to-many slot | **the bar for H1 and H5** | the join-flattened table (`FLAT`) is the bar of the earlier note and is too low: it adds a false parent to almost every family (Experiment 1) |
| flat, external | hill climbing with BDeu in pgmpy and in bnlearn on the same two tables | checks that our own flat baseline is not the weak part | bnlearn is GPL: run as a separate program |
| prior forms inside our score | fixed noisy channel; channel with fitted error rates (Richardson and Domingos 2003); energy prior with integrated strength (Werhli and Husmeier 2007); one learned temperature (the form of Shan and Zhou 2026) | H4 | re-implemented forms, not the original systems |
| published trust systems | HB-NoisyKG (Xu and Corter 2026b) and PRCD-MAP (Shan and Zhou 2026), if their code is available | H4, on ordinary networks only | they learn a graph without a given order; ours needs the order-free variant of §7 for this comparison |
| language model only | structure from the statements alone (`HARD`); and proposals only: the asserted slots are the candidates, scored with a uniform prior, in the spirit of Mathur et al. (2026), where the model proposes and the data refit | H3 | same statements as A |
| first-order learners | SLIPCOVER in cplint for structure; ProbLog `lfi` for parameters of a given structure | H2, descriptive | clause bodies are mapped to parents and contexts by a rule fixed before the run |
| | relational boosting (BoostSRL or srlearn) | H7, prediction | GPL: separate program |
| | FactorBase | H1, if it runs and its authors agree | no licence file |
| prediction | gradient boosting on the one-row table with count and mode features; a relational graph network through `relbench`; a relational foundation model with released weights; a tabular foundation model on the one-row table | H7 | released weights only, no pretraining by us; licences in `related-work.md`, §9.4 |
| question answering | the language model alone; the language model writing a program per question; the language model translating the text once into a kept theory queried through a tool | H8 | the same language model in all three; run once per tier with one model of each tier (§3.3), reported per tier |

Each baseline gets the same schema, the same candidate slots where it can use them, and the same
tuning budget: defaults, plus at most ten settings chosen on a validation fold.

### 3.3 Language models, by tier

The language model is a factor of the design, not a constant. A small model on the user's laptop
and a frontier model of a research lab are different instruments, and a result for one says
little about the other.

```mermaid
flowchart LR
    subgraph S["S · small local"]
        s1["open weights, up to 12B<br/>laptop, private, offline, free"]
    end
    subgraph M["M · mid-size open weights"]
        m1["open weights, 20B and more<br/>workstation, private, free"]
    end
    subgraph F["F · frontier lab models"]
        f1["hosted, paid, can change;<br/>the schema leaves the machine"]
    end
    S --> Q["measured for every model:<br/>statement quality, learned trust,<br/>gain, worst loss, time, cost"]
    M --> Q
    F --> Q
    Q --> R["reported per model and per tier,<br/>never pooled across tiers"]
```

| tier | definition (fixed before the runs) | in the pilot (13 December 2026) | in the confirmation, at least |
|---|---|---|---|
| **S** small local | open weights, up to about 12 billion parameters | `llama3.2` 3.2B, `qwen3:8b` 8.2B, `qwen3.5:9b` 9.7B, `gemma4:12b` 12.4B | the four of the pilot, from three makers |
| **M** mid-size open weights | open weights, 20 billion parameters and more | `gpt-oss:20b` 20.9B, `nemotron-3.5-lightning:30b` 32.9B | the two of the pilot, and `muse-glimmer-1.5:30b` 32.5B (Meta), since version 1.5: three models of three makers, none of 70 billion parameters or more, and the report says so. (Version 1.4 asked for a model of 70 billion parameters or more, chosen by a rule; amendment 5 replaced it.) |
| **F** frontier lab models | hosted by a research lab | Claude Fable 5.2, of the family that wrote the test structures | Claude Fable 5.2, run by script through a subscription as in the pilot, and scored on every C-indep domain because no Claude model writes one (§2.2). Since version 1.5 no second-lab frontier elicitor is planned: Gemini writes block G of C-indep and elicits nothing. With one model, every statement about tier F says "one model" |

Names, digests, quantisation and settings of the pilot models are in
`pilot/exp3b_model_tiers/README.md`.

**Rules.**

1. **A tier is set by size and hosting, never by results.** Quality is measured apart: the
   calibration slope and the ranking quality of the statements against the truth, and the trust
   the learner gives them. In the pilot quality did not follow size among six open-weight models
   (rank correlation 0.31), so H10 is stated on measured quality and the tier is the way results
   are grouped.
2. **Nothing is pooled across tiers** (§1, rule 9).
3. **Recorded for every model and stored with its cached answers:** name; version or digest;
   maker; number of parameters if published; quantisation; context length; thinking mode;
   temperature and seed; the date and the prompt hash; tokens in and out; seconds per prompt; the
   price on that date for a hosted model; whether the schema left the machine.
4. **One prompt for every tier** in the primary runs. Each local model that can reason runs in
   two settings, thinking off (the pilot's setting) and thinking on; the primary result of a
   model is the setting its maker documents as the default, and the other is secondary and runs
   on 8 domains drawn by seed. Local models answer every prompt three times. The hosted model
   answers once on every domain and three times on those 8, where its renamed arm is also run.
   The primary analysis uses the first answer; the mean of three is an arm of §7.
   A prompt adapted to small models is exploratory (§7).
5. **Hosted models change and are withdrawn.** The cached answers are the record. Each hosted
   model is asked again when the report is written, and the share of statements that changed is
   reported; a changed model never replaces cached answers silently.
6. **The author's family.** No elicitor is scored for benefit on structures written by its own
   family (§2.2); a family is a maker. The pilot's frontier number breaks this and is always
   shown with that warning.
7. **Order of candidates.** In every prompt the candidates are listed in an order drawn by seed,
   apart for every elicitor and every repetition (the pilot listed them by path length), so that
   a habit of position cannot pass for knowledge.

### 3.4 The arms of B1 (since version 1.3)

One learner: the release named in B1's run freeze, set to A0 of §3.1 (the uniform structure
prior, gate search, BDeu with equivalent sample size 1, the template order given), whatever that
release's default (since version 1.7; `CELL1` is a secondary form, §3.1).
The arms differ only in how its input tables are built from what is recorded.

| arm | the learner's input | role |
|---|---|---|
| `UNAWARE` | the classes as recorded, where a student without an assertion counts as no member; two relations that the ontology declares equivalent stay two tables | the record as it is |
| `GIVEN` | the ontology's axioms applied before counting: a defined class is recomputed from its definition, and two relations declared equivalent become one | **the ontology arm** |
| `MINED` | no axiom is read. A definition of each recorded class is looked for in the record by the rule below; a class with a declared definition is recomputed from it, and a class without one stays as recorded. Two relations that hold exactly the same pairs in the training tables become one | **the opponent that uses the data alone** |
| `NOCLASS` | the tables of `GIVEN` without any class | what the learner does without classes |
| `ORACLE` | the tables of `GIVEN` with the true memberships; for the defined class it is `GIVEN` | the reference for the independent class |

**The likelihood rule of `MINED`.** The candidates are, for each attribute of the student and
each attribute of an entity one single-valued relation away, every set of its values that is
neither empty nor all of them. Under a candidate, a student whose value is in the set is
recorded as a member with an unknown probability (uniform prior), and any other student with an
error probability (prior Beta(1, 19)). The null model records every student with one unknown
probability (uniform prior). The candidate with the largest marginal likelihood is declared the
definition when that likelihood is at least 100 times the null's and the posterior mean of its
error probability is at most 0.05. An assertion is read as "member", and its absence as nothing.

**Baselines for the loss and the questions.** "No parents"; the planted structure with its
table fitted on the training data, which is the floor; and gradient-boosted trees on the one-row
table: the student's own attributes, the class as the arm has it, the level of the programme,
and for each to-many slot the count, the share and the most frequent value. The trees are tuned
by the rule of §3.2: the library's defaults and nine more settings (a learning rate of 0.03, 0.1
or 0.3 with at most 2, 4 or 8 leaves per tree, and at most 200 trees), chosen by log-loss on a
validation fold of one fifth of the training students, drawn by seed; the chosen setting is then
fitted on all of them. The library and its version are in the run freeze.

---

## 4. Measures

| measure | definition | where |
|---|---|---|
| **slot F1** | a predicted parent is right if its typed path and attribute are right; precision, recall and F1 micro-averaged over families. Structure = the most probable parent set of each family | H1, H2, H3, H4 |
| aggregator accuracy | among recovered true slots, the share with the planted aggregator | H1 |
| gate recovery, false gates | planted gate found exactly; gate added where none was planted | H2 |
| template-level structural Hamming distance | slots and gates added, missed or wrong | H1, to compare with the bar of the earlier note |
| calibration of inclusion probabilities | log-loss and reliability curve of the posterior inclusion probability of each slot against the truth | H3, H4 |
| **held-out log-loss** | minus the mean log probability of each held-out attribute value given its parents as observed; on generated data, the excess over the planted theory | H2, H5, H6 |
| worth of the prior in entities | the number of root entities the uniform prior needs to reach the F1 that the recommended arm reaches at a given size | H3; no published work measures this for a structure prior (`related-work.md`, §6.5) |
| trust | the two learned slopes; the oracle slopes computed from statements and truth alone | H4 |
| query error | absolute difference to the exact posterior; share within 0.05 | H7 on generated data, H8, H9 |
| coherence | mean absolute violation of four identities over a set of related answers: complements sum to one; the law of total probability; the product rule; Bayes' rule in both directions | H8 |
| prediction | AUROC and log-loss; expected calibration error with 10 bins | H7 |
| cost | wall time, peak memory, language-model calls and tokens | all |
| **decision quality** (since version 1.2) | for a *decision query*: an attribute to predict (the target), the state that matters, the attributes known when the decision is made, and a budget of 10% of the target's entities in the test world, rounded up, and at least 5. The entities are ranked by the probability of that state given what is known, and the top of the budget is picked; ties are broken by an order drawn by seed. *Precision at the budget* is the share of the picked entities that are in the state. *Lift recovered* is that precision minus the share of the state among the target's entities in the test world, divided by the same difference for the reference theory with its own parameters (for L-back the hand-built MTheory, with probabilities computed by the UnBBayes engine). A query for which the reference's difference is below 0.05, or for which the engine cannot compute the reference, is listed and gives no lift. The log-loss of the same probabilities is reported beside it. Queries are fixed before learning. *Mechanical queries:* every attribute of the reference inside the language (§2.6) that has a parent or a child there; the state is the rarest that occurs in the largest training world of the model or domain (among several of that size, the one of the first seed listed; ties between states: the first in the schema), and it is the same for every size and seed; the target's column is hidden in the test world and every other column is known (Q1 of H7). *Listed queries:* written for the domain, by its author for C-rich (§2.2) and in the run record for L-back, from what the model's own documentation says it is for; they may leave other attributes unknown. Inference is as in H7. Reported for the learned theory, the reference, `ONE`, and gradient boosting on the one-row table with count and mode features | L-back (demonstration); C-rich |
| repair effort (since version 1.2) | the template-level structural Hamming distance of this table between the learned theory and the reference inside the language (§2.6): the slots and gates to add, remove or correct. A learned slot with the child and the parent attribute of a reference slot but another path is one correction. Slots are paired one to one, by the pairing that gives the smallest distance: equal slots first, then each remaining reference slot with a remaining learned slot of the same child and parent attribute; a gate on the right child with another subclass or sign is one correction; every other difference is one addition or one removal. *Effort saved* is 1 minus that distance over the number of slots and gates of the reference inside the language, which is its distance from a theory without parents; it is negative when the learned theory is further from the reference than that. A reference without slots and gates has no effort saved, and the distance is reported alone. The arcs of the hand-built model that are not stated are counted beside it: no learner in this language saves those repairs | L-back; C-rich |
| coverage (since version 1.2) | the share of a hand-built theory's random variables and arcs that the learner's language can state, by the rules of §2.6, read directly and with link tables | L-back |
| **claimed context** (since version 1.3) | a learned family *names* a context when its most probable parent set has one. The context is *claimed* when, in addition, (i) no candidate family without a context groups the training entities in the same way, and (ii) among the training entities outside the context, the Bayes factor of "one row" against "one row for each joint value of the family's own parents that occurs there", each row with a uniform prior, is at least 3. When fewer than two such joint values occur outside the context, nothing is claimed. A named context that is not claimed is *undetermined*. The planted context is claimed when the claimed context is on the planted class with the planted sign. B1's harness applies the rule to the learner's output; the learner is not changed | H11 |
| kind of a learned family (since version 1.3) | against the planted family, by how the two group the training entities into rows: *equal*; a *merge*, where every learned row is a union of planted rows; *finer*; or *mixed*. `HasStipend` in the place of `HasScholarship`, or the reverse, counts as the same parent. An *extra parent* is a parent on a slot that is not planted | H11, secondary |
| loss per kind of entity (since version 1.3) | the excess held-out log-loss averaged with equal weights over the rows of the planted family that occur among the test entities; it stands beside the loss per random entity, which weighs a row by its entities | H11, secondary |
| definition found (since version 1.3) | the definition that `MINED` declares for a class is the ontology's; for a class without a definition, none is declared | H11, secondary |

---

## 5. Hypotheses

Each block gives the claim, the test, what refutes it, the pilot value, and what a refutation
changes.

### H1 — parents and aggregators (level L1)

- **Claim.** On G-main, the relational score recovers the planted parents better than the
  one-row baseline.
- **Primary test.** Slot F1 of A0 minus `ONE` on the same theories, at 100, 200 and 500 root
  entities.
- **Supported if** the interval lies above +0.05 at each of the three sizes. **Refuted if** it
  reaches 0 at any of them.
- **Secondary.** Against `FLAT`; false parents per 100 families (at most 5 from 50 root entities up);
  aggregator accuracy (at least 0.95 at 500); families with a to-many parent apart from the rest;
  the external flat learners; G-out.
- **Pilot.** 0.756, 0.894 and 0.938 against 0.553, 0.723 and 0.776 at 50, 200 and 500; false
  parents 2.5, 1.0 and 0.8 per 100 families; aggregator accuracy 0.995 at 500.
- **If refuted.** The track stops, as the earlier note decided for a missed stage-A bar.

### H2 — context nodes (level L2)

- **Claim.** A gating context is a structural choice the score can make, and making it improves
  the model.
- **Primary tests.** (a) Exact recovery of the planted gate at 200 root entities; false gates on
  ungated families from 50 root entities up. (b) Held-out log-likelihood on gated families at
  100, 200 and 500: A0 with gate search against A0 without it, at each size; and against the
  context used as an ordinary parent, pooled over the three sizes.
- **Supported if** recovery is at least 0.70 at 200, false gates are at most 5%, the gain over
  "no context" has an interval above 0 at each size, and the pooled difference to "as a parent"
  lies above −0.005 nats. **Refuted if** any of the four fails.
- **Secondary.** Slot F1 with and without gate search; SLIPCOVER on the same data, reported
  without a claim of superiority.
- **Pilot.** Recovery 0.74, 0.83, 0.94 at 100, 200, 500; false gates 2.5% at the smallest size,
  0.8% at 20 and 50, 0% from 100 on. Log-likelihood at 100, 200, 500: −0.5891, −0.5855, −0.5694
  with the gate; −0.7003, −0.6941, −0.6849 without; −0.5967, −0.5918, −0.5725 as a parent. So a
  gate and "as a parent" predict about equally well (0.003 to 0.008 nats apart), and below 50
  root entities "as a parent" predicts better. What the gate adds is the structure: slot F1
  0.923 against 0.866 at 500, and a model that says when a fragment applies. The registered
  claim against "as a parent" is therefore "not worse", not "better".
- **If refuted.** Contexts stay hand-written or read off the schema, as in Park and Laskey
  (2019); the method is published for parents only.

### H3 — the elicited prior, on domains outside the design

- **Claim.** With learned and capped trust, statements from a language model (a) never cost more
  than a small margin, whatever the model and the domain, and (b) help when data are scarce.
- **Primary test, safety.** For each elicitor, slot F1 of A minus A0 pooled over the five sizes,
  on C-indep (the domains its maker did not write) and on C-twin (every domain) apart. Margins:
  −0.02 on C-indep, −0.05 on C-twin.
- **Primary test, benefit, one per tier.** For each tier of §3.3 apart, the same difference pooled
  over the two smallest sizes and over the elicitors of that tier that are run by script, each on
  the C-indep domains that no model of its maker wrote; and against the silver standard on the
  real databases, at the sample fractions where A0 scores between 0.5 and 0.8. The three tests are
  part of the family corrected in §1, rule 6.
- **Supported if** every safety interval lies above its margin, in every tier. Benefit is
  **supported for a tier** if its gain is at least +0.02 with an interval above 0 on C-indep, and
  **refuted for a tier** if its interval includes 0 or its estimate is below +0.02. The report
  says for which tiers the prior pays; the claim "a local model is enough" is the result for tier
  S and nothing else. Because the author of C-indep is a language model (§2.2, T14), support on
  C-indep alone is reported as *supported on model-written domains*. The unqualified statement
  that the prior helps in a tier is made only if the silver-standard test on the real databases
  also shows a gain whose interval lies above 0; otherwise the report gives the two results side
  by side under their own names. **Refuted, safety,** if for any elicitor of any tier the interval
  lies wholly below the margin.
- **Secondary.** Every elicitor, size and world as a cell (no cell wholly below its margin); the
  gain per author block; the gain with names beside the gain in the renamed arm on C-indep (if the
  renamed arm alone shows a gain whose interval lies above 0, every C-indep gain is also reported
  net of it); the same-maker cells; C-pub, with each elicitor's recall of each model beside its
  result; the renamed, paraphrased and corrupted arms of §2.4; held-out log-loss on the real
  databases at the small fractions; the worth of the prior in entities; the share of slots held
  only by the prior that are true; `FACE`, `HARD`, `TRANSFER` and the cap at 0.25, 0.75 and none;
  "proposals only" on held-out log-loss (if it matches A, the language model is repositioned as a
  source of candidates, `approach.md`, §6).
- **Secondary, the cell prior (since version 1.7).** Each primary test run again with the `CELL1`
  form of its arms (§3.1), reported beside the registered result with no verdict of its own.
- **Pilot (design domains, seven models, `pilot/exp3b_model_tiers/`).** Recommended arm against
  the uniform prior, worst cell: −0.009 on plausible worlds (a 33B open-weight model); on twins
  −0.034 (the frontier model, smallest size) and at most −0.011 for the six open-weight models.
  Gain at the two smallest sizes, by tier: **S** +0.028 [+0.018, +0.039] (four models; at 10 root
  entities −0.004, +0.041, +0.040 and +0.052); **M** +0.025 [+0.011, +0.038] (two models; +0.051
  and +0.009); **F** +0.169 [+0.146, +0.192] (one model, +0.205 at 10 root entities, of the
  family that wrote the structures: not an independent elicitor, so not a pilot value of this
  test).
- **If refuted, safety.** Statements become proposals only: shown to the user, kept out of the
  model until confirmed; if safety fails in one tier only, for that tier only. **If refuted,
  benefit, in every tier.** The paper is the learner, the generator and the theory, with the
  prior as a negative result (`approach.md`, §6). **If benefit holds in tier F only,** the
  product says so: the prior is offered with a frontier model as an option the user turns on,
  and local models supply proposals only.

### H4 — where the trust comes from

- **Claims.** (a) The trust learned from data, with no ground truth, equals the calibration slope
  of the elicitor (Proposition 4). (b) Trust carried from other domains adds to trust learned in
  the domain when data are scarce. (c) The form of the prior matters less than the source of the
  trust.
- **Primary tests.** (a) For each elicitor, the assertion slope learned at 200 root entities
  (median over the C-indep domains its maker did not write) against the oracle slope from
  statements and truth. (b) Slot F1
  of `EB+T` minus `EB`, both capped, pooled over the two smallest sizes, for each tier apart.
- **Supported if** (a) the two slopes differ by at most 0.75 for every elicitor and rank the
  elicitors in the same order, and (b) the interval lies above 0 in a tier; (b) is reported per
  tier. **Refuted if** (a) any difference exceeds 0.75 or the rank correlation is below 0.8, or
  (b) the interval includes 0 in every tier.
- **Secondary, (c).** A against each prior form of §3.2 with the same carried trust and cap;
  A against the published systems on ordinary networks from bnRep with renamed variables.
- **Secondary, the cell prior (since version 1.7).** Each primary test run again with the `CELL1`
  form of its arms (§3.1), reported beside the registered result with no verdict of its own.
- **Pilot.** Learned assertion slopes against oracle slopes: tier F 3 against 3.75 (the pilot
  grid stopped at 3); tier M 1.5 and 0.75 against 1.75 and 0.75; tier S 1.5, 1.25, 0.75 and 0
  against 1.75, 1.25, 0.75 and 0. Carried trust added, at the two smallest sizes: S +0.005
  [+0.001, +0.009], M +0.006 [+0.001, +0.012], F +0.028 [+0.016, +0.041]. Prior forms: at most
  0.04 F1 apart (five models).
- **If refuted.** (a) The trust is reported as a tuning number, not as a calibration, and
  Proposition 4 is re-examined. (b) The default becomes `EB` with the cap. (c) If a simpler form
  matches with the same carried trust and cap, the two-slope form leaves the claims.

### H5 — real relational data

- **Claim.** On real databases, where nothing guarantees that the data come from the model class,
  the learned theory predicts held-out attribute values no worse than flat models.
- **Primary test.** Held-out log-loss per attribute value, A0 minus `ONE`, per database (five
  folds, all attributes), on the databases that enter by the rule of §2.3: since version 1.6, rel-f1,
  rel-arxiv and rel-stack (no licence was found for the classic four); since version 1.8, rel-f1, rel-stack
  and rel-salt (rel-arxiv keeps nothing to predict, amendment 8).
- **Supported if** on at least three quarters of them (three of four) the interval lies below
  +0.01 nats and on none wholly above it. **Refuted if** on half of them or more it lies wholly
  above +0.01. With three databases (the list of version 1.8) this reads: supported if all three lie
  below and none wholly above; refuted if two or more lie wholly above. The bar is unchanged.
- **Secondary.** Against `FLAT`, with one prediction per entity made by averaging over its joined
  rows (the comparison the earlier note asked for); the second preprocessing rule set; the share
  of learned parents that use a to-many slot; a list of the learned fragments for a reader.
- **Secondary, the cell prior (since version 1.7).** Each primary test run again with the `CELL1`
  form of its arms (§3.1), reported beside the registered result with no verdict of its own.
- **Pilot.** None. No real database has been loaded.
- **If refuted.** The learner is restricted to schemas whose attributes are discrete by nature,
  and continuous local distributions move up in the roadmap.

### H6 — domain size

- **Claims.** (A) Inside the model class, a theory trained at one fan-in keeps its lead over the
  flat baseline at any other. (B) More related instances than in training cost nothing; fewer
  cost more, and the cost is carried by thinly supported table rows. (C) Outside the class, a
  count-sensitive mechanism is handled only when a parametric combination rule is a candidate.
- **Primary tests.** On G-shift at 200 root entities, families with a to-many parent: (A) excess
  log-loss of `ONE` minus that of A0 at fan-in 1, 6 and 12; (B) excess log-loss of A0 at 6 and at
  12 minus its excess at 3. On G-out, noisy-or: (C) excess log-loss at fan-in 12 of A0 with a
  noisy-or candidate, minus that of A0 without it. The noisy-or replaces the best table of a
  family only if its BIC score (the log-likelihood minus half the number of parameters times the
  log of the number of groundings) exceeds the table's by at least 5 nats: a Bayes factor of about
  150, "very strong" evidence on the scale of Kass and Raftery (1995). The table is the default
  because it is what the engine runs, and it stays right when the mechanism does not depend on the
  count.
- **Supported if** (A) each interval lies above 0; (B) each lies below +0.01 nats; (C) the
  interval lies below −0.10 nats and, on G-shift, the noisy-or candidate is chosen for at most 5%
  of families whose planted mechanism is a table. **Refuted if** any of these fails.
- **Secondary.** The share of the excess at fan-in 1 that falls on rows fitted on fewer than 20
  training groundings; the three checks of Experiment 6 on the training data; part (C) with a
  margin of 0, 2 and 10 nats.
- **Pilot (Experiment 6).** (A) +0.109, +0.064, +0.072. (B) 0.009 and 0.010 against 0.013; at
  fan-in 1, 0.075. (C) the table loses 0.308 at fan-in 12, the fitted noisy-or 0.004; BIC chooses
  the noisy-or in 95% of count-sensitive runs; its false selection rate was not measured. A
  development run of the package (30 theories, seeds from 8200000, PR #1732, as reported by the
  implementer; not a confirmation): with no margin the noisy-or was chosen for 13.8% of table
  families (34 of 247), above the 5% bar, and the gain was −0.248 nats [−0.304, −0.191], chosen
  in 28 of 30 count-sensitive theories; with a margin of 5 nats, 2.0% and −0.244, chosen in 25
  of 30; with 10 nats, 0% and 18 of 30. The margin of 5 was set after this run, on development
  seeds, before any confirmation seed existed.
- **If refuted.** (A) or (B): learned theories are stated to hold for the neighbourhood sizes
  seen in training only, and the tool refuses or warns outside that range. (C): count-sensitive
  domains are out of scope until the engine has a combination rule the learner can score.

### H7 — against relational deep learning (second study)

- **Claims.** (a) On predicting a column with all other columns observed, the best neural
  baseline is at least as good as the learned theory. *We expect to lose or tie.* (b) On
  questions the predictors were not trained for, at small training sizes, the theory is better.
- **Questions.** Q1, prediction with full evidence. Q2, prediction with half of the other values
  hidden at test time. Q3, diagnostic: an attribute of an entity from the attributes of the
  entities that depend on it, everything else hidden. Q4, aggregate: the share of a group of
  entities with a hidden attribute in a given state. Truth comes from the hidden values. On
  G-main and G-out there is a fifth, Q5: the exact posterior of the planted theory.
- **Data.** The databases of H5 at 2%, 10% and 100% of the root entities; G-main and G-out at
  20, 100 and 500 root entities.
- **Primary test, (b).** Macro-average over databases and tasks at the two smaller training
  sizes: log-loss on Q3, absolute error on Q4, theory minus the best neural baseline. Each neural
  baseline is also trained with random masking, so that it is not punished for a setup it was
  never given.
- **Supported if** both intervals lie below 0. **Refuted if** either includes 0 or lies above
  it. For (a), the result is reported whatever it is.
- **Inference.** Exact where the hidden values do not interact; otherwise Gibbs sampling in the
  ground network, checked against enumeration on small cases.
- **If refuted.** The claim of `value-proposition.md`, §3.1, shrinks to "when a readable model is
  required" (its §8).

### H8 — a kept model against a model per question (second study)

- **Claim.** Given the same text and the same language model, translating the text once into a
  theory and querying an engine gives answers that are (a) at least as accurate as drafting a
  program per question and (b) more coherent across a set of related questions.
- **Primary tests.** On the question sets of §2.5 with 10 and 30 entities: (a) share of answers
  within 0.05 of the exact value, kept minus per-question; (b) mean violation of the four
  identities by the per-question system.
- **Supported if** (a) the interval lies above −0.02 and (b) the violation is at least 0.02 with
  an interval above 0. **Refuted if** (a) lies wholly below −0.02, or (b) the per-question
  answers violate the identities by less than 0.02: then coherence is not a selling point.
- **Model tier.** The three arms run with one model of each tier of §3.3, and (a) and (b) are
  tested per tier. Expected, not registered as a claim: the kept model helps a small model most,
  because the arithmetic leaves the model; a frontier model may already be coherent.
- **Secondary.** A fourth arm where the text is incomplete or has wrong numbers and a database
  sampled from the true theory is given: the kept theory is corrected by A once, the per-question
  system may read the data each time. Cost per question after the first; variance over three
  repetitions; the language model alone.
- **If refuted.** `value-proposition.md`, §8: drop coherence, keep review and reuse.

### H9 — the learned theory runs in UnBBayes

- **Claim.** A theory learned by A0 exports to an MTheory that UnBBayes loads, and the posterior
  of its situation-specific network equals the reference computed in Python.
- **Test.** 20 learned theories from G-main, restricted to `VALUE` and `ANY`; for each, 10 cases
  with at most 8 related instances per entity and 5 queries with evidence. The engine is driven
  headless through `TextModeRunner`; the reference is exact enumeration or variable elimination
  on the ground network.
- **Size cap (since version 1.4).** The claim is about queries whose largest clique is at most
  **L cells**. Each drawn query is sized before any query runs, by building its situation-specific
  network and triangulating it with the engine, as frozen, and nothing more: no table is filled,
  no inference is run, and no posterior is seen, from the engine or from the reference. The size
  is the number of cells of the largest clique of the triangulated network: the product of the
  numbers of states of its nodes. A query above L is redrawn by the rule that drew it, in the
  same case and with the same kind of evidence, from seeded attempts. A maximum number of attempts
  is fixed in the code before the run, and a query that reaches it is reported as not drawn. A
  query at or under L that still cannot be built is not redrawn. **L** is fixed in the run freeze
  from the measurement of the frozen harness on development data, each query in its own process
  as for the run: the largest number of cells such that every development query with a largest
  clique at or under it stayed under 20.00 GB of peak physical memory, rounded down to two
  significant figures. The report gives L, the number and share of queries redrawn, by kind of
  evidence, and the largest clique of each. The release text states L as a limit of the claim.
- **Supported if** every posterior agrees within 1e-6, the tolerance of the MEBN golden tests.
  **Refuted if** any differs by more and the cause is not a documented limit of the engine.
- **Secondary.** The largest fan-in at which a query still compiles, with and without the
  engine's chain option for Boolean nodes; `MODE` written with `CARDINALITY`; time and memory;
  since version 1.4, the queries redrawn by the size cap.
- **What is known already (source read on 2026-12-13, commit 62e2a3909, nothing run).** The
  script compiler fills the table of a ground node cell by cell over every combination of parent
  instance states (`Compiler.getCPT`), so a node with n two-state parent instances has 2^n
  columns. A chain option for Boolean nodes exists and is set from code
  (`ResidentNode.setToLimitQuantityOfParentsInstances`); it covers an `any` rule and not a count.
  This is risk R3 of `roadmap.md`.
- **If refuted.** Exported theories are limited to what the engine computes exactly, the limit is
  shown to the user, and the missing piece is written up as an engine proposal.

### H10 — model tier: the trust follows quality, and the safeguards hold for small models

Added on 13 December 2026 after Rommel's remark that small local models and frontier models
should give quite different results. In symbols: an elicitor $e$ has an oracle slope
$\lambda^{*}_{e}$ (from its statements and the truth) and a learned slope $\hat\lambda_{e}$
(from its statements and data, no truth). The claims are about $\hat\lambda_{e}$ as a measure
of the model, and about what stops a weak model from doing harm.

- **Claims.** (a) *Trust follows quality.* Across elicitors of all tiers, $\hat\lambda_{e}$
  rises with $\lambda^{*}_{e}$. (b) *A model with nothing to say is ignored.* An elicitor whose
  statements are at chance gets trust near 0 and changes nothing. (c) *The cap protects the small
  tier.* In tier S the recommended arm is not worse than the same arm without the cap, and is
  better than statements at a fixed weight. (d) *Tiers differ.* The gain at small sizes is larger
  in tier F than in tier S.
- **Primary tests.** (a) Spearman rank correlation, over all elicitors (at least seven), between
  the assertion trust learned at 200 root entities (median over the C-indep domains its maker did
  not write) and the oracle
  assertion slope. (b) For a planted elicitor at chance (the statements of one tier S model
  permuted among the candidates of each family) and for any real model whose statements rank the
  true slots no better than 0.55 (AUROC) on C-indep: the assertion trust learned at 200 root
  entities, and slot F1 of A minus A0 pooled over the five sizes. (c) In tier S on C-indep,
  pooled over the five sizes: slot F1 of A minus the same arm without the cap; and of A minus
  `FACE`. (d) Gain of A over A0 at the two smallest sizes, tier F minus tier S, on cross-maker
  cells only.
- **Supported if** (a) the correlation is at least 0.8; (b) the trust is at most 0.5 and the
  interval of the difference lies above −0.01; (c) the interval of A minus the uncapped arm lies
  above −0.005 and the interval of A minus `FACE` lies above 0; (d) the interval lies above 0.
  **Refuted if** (a) the correlation is below 0.5; (b) the trust exceeds 1, or the interval lies
  wholly below −0.01; (c) the interval of A minus the uncapped arm lies wholly below −0.005;
  (d) the interval includes 0 or lies below it. Each part is reported on its own.
- **Secondary.** The same correlation with the number of parameters; tier M against tier S; median
  trust per tier; the largest loss on C-twin per tier; **the size of the same-family effect** (the
  gain in the same-maker cells of C-indep minus the gain of the same elicitor on its other
  domains; for the same model on both sides and for two models of one maker apart); thinking on
  against thinking off, and one model at two quantisations; a prompt adapted to small models; the
  drop from original to paraphrased names per tier (§2.4); time and cost per tier (§8); the share
  of a hosted model's statements that changed between the run and the report.
- **Secondary, the cell prior (since version 1.7).** Each primary test run again with the `CELL1`
  form of its arms (§3.1), reported beside the registered result with no verdict of its own.
- **Pilot (design domains, `pilot/exp3b_model_tiers/`, 13 December 2026).** (a) 1.00 over seven
  models; 0.31 between trust and number of parameters over the six open-weight models. (b) A 3B
  model whose statements were at chance (AUROC 0.48): trust 0, difference −0.001. (c) Tier S,
  four models: +0.009 [+0.007, +0.010] against the uncapped arm, which loses 0.009 at the largest
  size; +0.043 [+0.036, +0.050] against `FACE`. (d) +0.140 [+0.121, +0.160], with the one tier F
  model of the author's family: **not a pilot value of this test**. Tier M minus tier S: −0.004
  [−0.012, +0.003]. Other observations: on twins the learned trust, not the cap, did the
  protecting (loss 0.003 to 0.009 with or without the cap, against 0.05 to 0.08 for `FACE`); the
  largest loss on twins was in tier F (−0.034 at the smallest size), which carries the most
  trust; `FACE` lost 0.034 and 0.023 in tiers S and M on plausible worlds and gained 0.028 in
  tier F.
- **If refuted.** (a) The trust is a tuning number and is not shown to the user as a measure of
  their model; defaults per tier replace it. (b) or (c) Statements from local models become
  proposals only. (d) The paper says that a local model was as good a source as a frontier one
  on domains neither had read, and that the pilot's difference between tiers was agreement of a
  family with itself. That result is as useful to a user as its opposite.

### H11 — what an ontology adds when class assertions are incomplete (benchmark B1; since version 1.3)

- **Claim.** On data backed by an ontology, a class that the ontology defines has to be
  recomputed before the learner counts. With it the learner claims a planted context, and with
  the record as it is it does not. It claims no context where none is planted. And where the
  definition is one value of a recorded attribute, a definition mined from the record serves as
  well as the axiom.
- **Primary tests.** On B1 (§2.7): the defined class, tables without the recorded stand-in, 500
  replicates, and the share of replicates in which a context is claimed (§4). The cluster of
  rule 4 is the replicate: a draw of universities and of planted tables.
  (a) *Found:* world *class*, record S3, at 1 and at 4 universities: the planted context
  claimed, `GIVEN` minus `UNAWARE`.
  (b) *Not invented:* world *value*, `GIVEN`, at each of the five sizes: any context claimed.
  (c) *Mined against given:* world *class*, records S3 and S4, at 200 students and at 1 and 4
  universities: the planted context claimed, `MINED` minus `GIVEN`.
- **Supported if** (a) the interval lies above +0.30 at both sizes; (b) the interval lies below
  0.10 at every size; and (c) the interval lies above −0.05 in each of the six cells.
  **Refuted if** (a) the interval reaches +0.10 at either size; (b) the share exceeds 0.10 at
  any size; or (c) the interval lies below −0.05 in any cell. Each part has its own verdict.
- **Family for rule 6.** The three parts are the primary tests of B1, a study of its own.
- **Secondary.** The three parts at the other sizes and records, and on the tables as
  published; part (b) for `MINED`. The share of claimed contexts that are planted, the two
  worlds counted equally. Named and undetermined contexts, and the kind of every learned family
  (§4). The excess loss per random entity and per kind of entity, `GIVEN` minus `UNAWARE` and
  `GIVEN` minus `NOCLASS`, in both worlds. The independent class: every arm against `ORACLE`.
  Definition found, by record and size. The arcs of `OnTime` with the two equivalent relations
  as two tables and as one. The six questions, against the trees. The ten twins. And each of
  these with the parameter prior of half a case per cell (§7).
- **Secondary, the cell prior (since version 1.7).** Each primary test run again with the `CELL1`
  form of its arms (§3.1), reported beside the registered result with no verdict of its own.
- **Pilot.** Development data: a pilot and a study on one generated university, 200 replicates
  each (the research notes named at the top); intervals are 95% bootstrap intervals over
  replicates. (a) At one university the planted context was claimed in 157 replicates with
  `GIVEN` and in 17 with `UNAWARE`: +0.70 [+0.63, +0.77]; at 200 students, 69 against 12:
  +0.29 [+0.22, +0.36]. (b) Where none was planted, a context was claimed in 4, 9, 3 and 0
  replicates at 200 students and at 1, 4 and 16 copies of the university; one was named in 75,
  33, 5 and 0. (c) `MINED` and `GIVEN` differed in one replicate at 200 students, in each
  record, and in none at one university. The three bars were set from these, with room for what
  changes between them and B1: new universities, effects in a stated range and more replicates.
  The development data had no stated range of effects, copies of one university in the place of
  new ones, no run at 50 students, and the record as it is at no more than one university: the
  bar of part (a) at 4 universities and that of part (b) at 50 students rest on no development
  run, and the rehearsal of §9 is where they are first met.
- **If refuted.** (a): the ontology arm leaves the method's claims, and contexts on defined
  classes are reported as not robust to missing assertions. (b): contexts on classes that follow
  a parent's value are reported as unreliable below the size at which the share passes under the
  bar, and the claim rule is not adopted. (c): the axiom carries what the record does not show
  at these sizes; the lead of `GIVEN` over `MINED` becomes B1's result.
- **What a support does not show.** One ontology, one defined class, a definition by one value
  of one attribute. Part (c) supported means that on such a class the axiom adds nothing that
  the data do not show. What an ontology adds beyond that lies in definitions that a miner
  cannot state and in classes with few members, and B1 as registered tests neither. H11 takes
  up, on one benchmark, two of the exploratory hypotheses of `pr-owl-extension.md`, §8:
  memberships that the ontology entails (part (a)) and equivalent relations (a secondary). The
  others stay exploratory.

---

## 6. Threats to validity

| # | threat | what we do | what remains |
|---|---|---|---|
| **T1** | the generator produces data from the class the learner searches | G-out; real databases (H5, H7) | real data have no ground-truth structure |
| **T2** | **memorised benchmarks**: a language model recites a public network or schema, or has read a structure that was learned from the test data | generated structures; twins; the renamed, paraphrased and corrupted arms; C-indep and a database of post-cut-off notices; CTU results reported apart (§2.4) | a model trained later may have read anything public; the arms are re-run for each new model |
| **T3** | the author of the structures and the elicitor are the same model family. In the pilot this holds for the one frontier model, whose +0.21 is therefore inflated by an unknown amount | no elicitor is scored on a domain that a model of its maker wrote; no Claude model writes a domain, so the pilot's frontier model is cross-maker on every confirmation domain; the same-maker cells of C-indep measure the effect (H10, secondary); twins; the silver standard on real data | an author of any kind shares common sense with the elicitors (T14); tier F has one elicitor |
| **T4** | the cap and the defaults were chosen after seeing the pilot | the freeze; confirmation on new domains and seeds (H3) | none if H3 holds; if it fails, the pilot result was overfitting and is reported as such |
| **T5** | weak baselines: our own re-implementations, untuned | external flat learners; original systems where they run; equal tuning budget | published trust systems may not be runnable; then only their forms are compared |
| **T6** | answers of one language model are correlated, and models change | temperature 0 where it can be set; three repetitions to measure variation (the hosted model: on 8 domains); exact model versions, settings and cached answers in the repository (§3.3, rule 3); hosted models asked again at report time and the share of changed statements reported | hosted models are withdrawn; cached answers keep the result reproducible, not the elicitation. The hosted model runs through a subscription client, where temperature cannot be set. Open-weight models with a recorded digest can be re-run |
| **T7** | groundings of one database are not independent, so naive intervals are too narrow | the cluster is the theory, domain or database, never the row | few real databases: intervals over three databases (four before version 1.6) are wide |
| **T8** | many comparisons | one primary test per hypothesis part; Holm's correction | secondary results are not corrected and are labelled |
| **T9** | discretisation and other preprocessing decide the result on real data | rules fixed in §2.3; a second rule set as a sensitivity check | information lost by binning counts against us in H7 and is reported |
| **T10** | the template order is given, which hides the hardest part of structure learning | an ablation without the order (§7); orders elicited from the language model, with their errors counted; on real data one fixed order for every system, with the reverse order and 20 random orders as secondary (§2.3) | the first study claims results for a given order only; on real data the fixed order rules out aggregates of referencing rows as parents |
| **T11** | slot F1 of the single best structure hides uncertainty | log-loss of inclusion probabilities; held-out log-loss | — |
| **T12** | evaluation at the training fan-in hides extrapolation errors | H6 | one kind of shift |
| **T13** | **a tier is not a quality.** Between tiers, size, maker, training date, quantisation, thinking mode and fit of the prompt change together, and one to four models stand for a tier | tiers fixed by size and hosting before the runs; three makers in tier S, three in M; every model reported beside its tier; quality measured and used as the explanatory variable (H10 a); thinking, quantisation and prompt as secondary arms | a claim about a tier holds for the models run, on the date run; tier F is one model of one lab; the report says so in every table |
| **T14** | **author and elicitor are both language models.** By Rommel's decision no person writes a confirmation domain, he included: whoever knows the hypotheses is not blind. Models of different makers have read much of the same text, so an elicitor can agree with an author of another maker more than with the world, and the two can share habits of form | authors of five makers crossed with the elicitors; no elicitor scored on its maker's domains; candidates in random order and the renamed arm for habits of form; the silver standard on real data is the check against the world, and the unqualified benefit claim needs it (H3); C-pub is the one person-written truth | no domain is written by a person blind to the study; agreement across makers cannot be told from true plausibility without real data, so a gain on C-indep can overstate the gain on real domains and carries that label; C-pub is small and may have been read |
| **T15** | **the isolation of the domain steward is a rule, not a technical wall:** agent sessions on one machine can read any file | the authors are model calls that receive the brief only, which is a wall; the method is frozen before the first domain exists; every raw answer is hashed when written; the seal is merged before any learner runs | a breach of the rule would show in the steward's transcript; it would not be prevented |
| **T16** | **learn-back is easy by construction, and its models are public** (since version 1.2). Data sampled from a hand-built MTheory come from a model close to the learner's class, the builders of the learner may read the model, and a language model may have read it | L-back tests no hypothesis and its numbers carry the label of §2.6; the data are sampled from the whole MTheory, also from what the language cannot state; an elicited prior on it runs with the arms of §2.4 | it shows where the learner stops on a structure that an expert wrote, not that the method works on real data |
| **T17** | **the measures of usefulness were defined after the remark that asked for them, and a bar could be set to pass** (since version 1.2) | the definitions and the coverage rules are frozen here, before any score exists; the coverage of each model is committed before a learner runs on it; the queries are fixed before learning, by a rule or by the domain's author; the bars come by an amendment made after the demonstration and before the first C-rich domain is written, and the demonstration's numbers are published beside them | a bar chosen with pilot numbers in view is still a choice; the listed queries of L-back are written by people who know the learner, the mechanical ones by a rule |
| **T18** | **B1 is one generated ontology, and its theory is ours** (since version 1.3). OWL2Bench was written to test reasoners; its universities are alike; the attributes and the planted families are added by us | a pool of universities; planted effects in a stated range; ten twins drawn at random from the learner's language; tables with and without the recorded stand-in; a second ontology by a later amendment (§2.7) | until then one ontology, one defined class and a definition by one value of one attribute. The intervals are over replicates, given the pool of 40 universities: there is no interval over ontologies |
| **T19** | **B1's rules were chosen on development data of the same generator** (since version 1.3): the claim rule and its threshold, the constants of the mining rule, the sizes | all are fixed here, before any confirmation seed of B1 exists; new universities and new seeds; the thresholds 1 and 10 and the other constants as listed sensitivity checks (§7); a rehearsal before the run freeze, after which a bar changes only by an amendment (§9) | rules tuned to the shape of OWL2Bench may not carry over to another ontology |
| **T20** | **the opponents of the ontology arm are ours** (since version 1.3). `UNAWARE` reads an open record as a closed one, which a careful user would not do, and `MINED` is a rule we wrote | `MINED` is registered as the opponent that matters, and part (c) of H11 claims no lead over it; the trees are tuned by the rule of §3.2 | published learners for incomplete class assertions were not run; a better miner may exist |
| **T21** | **what a class adds depends on the learner's parameter prior** (since version 1.3). In the development data, fewer contexts were named where none was planted, and the class lowered the loss by less, when every cell of a table got half a case in the place of one case spread over the table | the primary tests use the released prior, named in the run freeze; every result is also given with half a case per cell (§7) | B1's verdicts hold for the prior it ran with; a change of the learner's default prior needs a study of its own |

---

## 7. Ablations and sensitivity (exploratory, listed in advance)

- **Parameter prior.** BDeu with equivalent sample size 0.1, 1 and 10; BDs. The thresholds of
  Proposition 2 move by a factor of about 2,000 between 0.1 and 10 (Experiment 2), so structure
  results at one value do not carry over.
- **Without the template order.** Greedy search over template graphs and order sampling with the
  same family scores; orders proposed by the language model, counting the true parents that a
  wrong order removes. `approach.md`, §6: if a proposed order removes more true parents than the
  prior adds, the default becomes sampled orders.
- **Trust.** Statements centred within a family, or an intercept learned beside the slopes;
  trust per entity type; trust per number of candidates; a saturating link.
- **Cap.** 0.25, 0.5, 0.75, none. 0.5 is primary.
- **Clipping of stated probabilities** at 0.02, 0.1 and 0.2.
- **Inclusion probabilities** at trust 0, learned trust and trust 1, as a display for the user.
- **Trust at its bound** as a warning: how often it fires, and what the F1 is when it does.
- **Number of statements.** One answer per candidate against three answers and their mean.
- **Model settings, per tier.** Thinking on against off for local models that can reason; one
  local model at its default quantisation and at a higher precision; a prompt with one candidate
  per question for tier S; the default temperature of each model against temperature 0.
- **Larger searches.** G-large.
- **B1 (since version 1.3).** The parameter prior: half a case in every cell of a table,
  whatever its size, beside the released one, with the family scores recomputed on the same
  candidates. The claim rule with the thresholds 1 and 10, and with "the probability of some
  context is at least 0.9" in its place. A class that follows its defining attribute only in
  part: the memberships of a quarter, and of half, of the students permuted among them. The
  mining rule with a likelihood factor of 10 and of 1,000, and with an error bound of 0.02 and
  of 0.10. The tables as published, with the recorded stand-in.

---

## 8. Compute and cost

| part | runs | cost |
|---|---|---|
| H1, H2 on G-main | 6 sizes × 200 theories, about 14 families each | minutes on a laptop (the pilot: 6 × 60 theories in about 2 minutes on 18 cores) |
| H6 | 2 sizes × 200 theories × 4 fan-ins | under a minute (the pilot: 10 seconds) |
| H3, H4, H10 elicitation | 40 domains (twins reuse the statements) × about 10 attributes × 8 elicitors run by script. Seven local models: three repetitions and the renamed arm on every domain, about 11,000 prompts of 1 to 2 thousand tokens, and about 500 more for the thinking-on setting on 8 domains. The hosted model: one pass on every domain (about 400 prompts), two more repetitions and the renamed arm on 8 domains (about 240) | per tier, below |
| H3, H4, H10 learning | 40 domains × 2 worlds × 5 sizes × 20 datasets × 8 elicitors × about 12 arms | three to four hours (scaled from the pilot: 4 domains, 12 datasets and 7 elicitors in about 10 minutes for all arms, on a machine that other work was loading) |
| H5 and the real-data part of H3 | 4 to 6 databases × 5 folds × 5 fractions | the largest database has a million rows; counts are sparse matrix products; under an hour expected, not measured |
| H9 | 20 theories × 10 cases × 5 queries through the Java engine | minutes; needs a built UnBBayes, run outside the shared Maven repository |
| H7 | neural baselines on 4 small databases and generated data; released weights only | a laptop with MPS for the graph network; the foundation models are stated to run locally and were not tried |
| H8 | 20 theories × 3 case sizes × 12 questions × 3 arms × 3 repetitions: about 6,500 model calls | hours of a hosted model; ProbLog and the engine run locally |
| H11 on B1 (since version 1.3) | 500 replicates × 2 kinds of class × 2 worlds × 5 sizes × 4 records × 5 arms, with the twins, the questions and the trees; a pool of 40 universities generated once | minutes to an hour expected (the development study: 200 replicates of two worlds and four sizes in 81 seconds with two worker processes); the pool, the trees and the largest size are not measured before the rehearsal (§9) |

Nothing in the first study needs a GPU or a cluster, and nothing is paid per token: the hosted
model runs through the subscription. People's time is the scarce resource: Rommel's review.
Since version 1.5 no block of C-indep is written by hand: four blocks are written by local models
and one by Gemini through Google's API, on the key's free quota where it suffices (§2.2).

**Cost and time per tier.** They are results of the study, because they decide what a user can
run.

| tier | where it runs | pilot, 13 December 2026 | to record in the confirmation |
|---|---|---|---|
| **S** small local | the user's laptop; files of 2 to 8 GB | 37 prompts per model in under about 75 seconds on an Apple M5 Max with thinking off (read from file times, not a benchmark); no money; nothing leaves the machine | seconds per attribute on the M5 Max and on a 16 GB laptop; with thinking on |
| **M** mid-size open weights | a workstation; files of 13 to 19 GB in the pilot | as tier S, under about 75 seconds per model | the same; memory needed |
| **F** frontier lab models | the lab's service | not recorded in the pilot | tokens in and out, seconds per attribute, the list price per domain on the date of the run (the run itself goes through a subscription and pays nothing per token), and the statement that the schema and descriptions were sent to the provider |

A domain of 11 attributes costs 11 prompts. Elicitation is done once per schema, not per
dataset, so its cost does not grow with the data.

---

## 9. Order of work and stopping rules

1. Plan freeze (done: version 1.0). Run freeze for the generated-data part: the package with
   the generator settings of §2.1 and the noisy-or rule of H6.
2. H9 on five hand-checked theories first: a week. If the export does not work, the engine
   limit is known before anything is promised.
3. H1, H2, H6 on generated data. **Stop** if H1 is refuted.
4. The authors' brief and its validator are tried and rehearsed on the two rehearsal areas (§2.2).
   Then the run freeze for the named domains: the elicitation prompt, the models, and the brief,
   validator and runner of the domain protocol. Then the authoring and the seal.
5. H3, H4 and H10 on C-indep and twins, by tier; C-pub; then H5 and the real-data part of H3.
6. Report of the first study, with every primary result.
7. Second study: H7, then H8.

The go and no-go bars of `roadmap.md` are the "supported" conditions of H1, H2, H3 and H9.

**Beside these steps, since version 1.2** (the track of §2.6 and of C-rich):

- the coverage of §2.6, which needs no learner and can be computed at any time;
- after step 2, the learn-back demonstration on the first two models of L-back, with the
  measures of §4;
- only if H1 is supported: the steps of the learner that C-rich needs (§2.2, rule 2), each by
  its own amendment;
- then the amendment with the hypothesis of C-rich and its bars, the trial of the second brief,
  the run freeze of C-rich, the authoring and the seal.

The stop of step 3 holds for this track, and it is wider here: unless H1 is supported, the last
two items are not done.

**Benchmark B1, since version 1.3,** has its own steps beside these, and waits for neither
study:

- the harness of the pilot and of the development study is handed over to the repository, into
  modules that `confirm` does not import, and reviewed;
- a rehearsal runs every step of B1 once, on a pool of 20 universities and 50 replicates. Its
  seeds follow rule 2 from the commit of the harness as it stands then, which is an earlier
  commit than the run freeze; its data are pilot data and are never used again. It measures the
  cost and checks the sampler of §2.7. A bar or a size that the rehearsal shows to be badly set
  changes only by an amendment made before the run freeze;
- the run freeze of B1, with the generator, its options and the pool of universities; then the
  run and its report.

No stop is tied to the verdicts of H1 to H10: when this was written, the confirmation runs of
H1, H2 and H6 had been made, so a stop that named them would have been a promise made after
the fact.

---

## 10. What the report will contain whatever the outcome

- the freeze hash, the seeds, the prompts, the cached answers of every language model with its
  version, and one command per table;
- every primary test with its interval, and the corrected verdict;
- the worth of the prior in entities, per elicitor;
- every language-model result per model and per tier, with the model's version, settings and
  date; no figure pooled across tiers; time and cost per tier;
- the measured size of the same-family effect (the same-maker cells of C-indep), and every
  C-indep gain with names beside the gain with opaque names;
- the seal record of the confirmation domains with its time, the audit log, and the sealed
  folder whole: the brief, every raw answer, the domains and the twins;
- the learned fragments on the real databases, readable, for a domain reader;
- since version 1.2: the coverage of each L-back model, the cases that the coverage rules did
  not decide, and every measure of usefulness that was computed, each under the label of its
  set;
- since version 1.3, for B1: each size in students, in members of the class and in students of
  the rarest value; the three primary tests and every secondary of H11 under both parameter
  priors; named, claimed and undetermined contexts side by side; the kind of every learned
  family; and the sentence that the results hold for one ontology;
- the list of deviations.

---

## 11. Changes to this file

| date | change | reason |
|---|---|---|
| 2026-12-13 | first draft | — |
| 2026-12-13 | H6 rewritten in three parts after Experiment 6; a noisy-or candidate scored by BIC added to the plan for G-out | the pilot showed that the loss inside the class comes with fewer related instances, and that tables cannot detect a count-sensitive mechanism |
| 2026-12-13 | pointer added: the ontology hypotheses HO1 to HO7 are in `pr-owl-extension.md`, §8, as exploratory work; they are not part of the registered set H1 to H9 | Rommel's question on PR-OWL; Experiment 7 |
| 2026-12-13 | **model tier made a factor of the design:** rule 9 (§1); tiers S, M and F and what is recorded per model (§3.3); the benefit test of H3 and part (b) of H4 are now one test per tier and no longer pooled over elicitors; new hypothesis H10; threat T13; T3 and T6 extended; C-model replaced by C-cross, written by frontier models of two labs, to measure the same-family effect; leakage by tier (§2.4); cost and time per tier (§8); elicitors raised from 5 to 8 | Rommel's remark that small local models and frontier models give quite different results; Experiment 3b (`pilot/exp3b_model_tiers/`), which added two small models and reported the pilot by tier |
| 2026-12-13 | pointer added in §2.3 to benchmarks B2 and B3 of `use-cases-and-benchmarks.md`; the licence note for GLEIF corrected to "terms to be read"; the project's own memorisation result (#1318) cited in §2.4 | Rommel's request on use cases and benchmarks; the two lookups differ on GLEIF's licence |
| 2026-12-13 | **C-people renamed C-indep:** the confirmation domains are written by an agent session isolated from the research, of another model family than the elicitors scored on them; isolation rules in §2.2; new threat T14 (author and elicitor are both language models); the unqualified benefit claim of H3 now also needs the real-data test | Rommel's decision of 13 December, as recorded in the project's notes. The rules of §2.2, T14 and the change to H3 are the research lead's proposal and wait for his approval |
| 2026-12-13 | §2.1: the generator settings that were unstated are now written (table rows, parent counts, relations and fan-in, subclasses, the five G-out mechanisms); the discretised Gaussian is given a controlled effect size; two secondary sensitivity settings and one secondary breakdown of H1 added | the implementer of #1716 asked what to use; a registered generator needs its settings written |
| 2026-12-13 | **C-indep redesigned: no person and no Claude model writes a domain.** 40 domains by language models of five makers, in two calls from one brief, crossed with the elicitors (§2.2); C-cross becomes the same-maker cells of C-indep; new secondary set C-pub of published person-written models; candidates in random order (§3.3, rule 7); the renamed arm also measures habits of form; carried trust defined for the confirmation (§3.1); tier F is Claude, cross-maker on every domain, and a second lab is added only by hand (§3.3); the paraphrased arm no longer needs a person (§2.4); T3, T6, T13 and T14 rewritten, T15 added; costs redone (§8) | Rommel's answers of 13 December: no person as author, he included, since he knows the hypotheses too; and little money beyond the subscription. The working protocol is the research lead's `domain-isolation.md` |
| 2026-12-13 | §2.3: the loader's choices are registered (few-valued numbers are categorical; a link table stays an entity type with two relations, which corrects the draft; references that are empty in some rows or made of several columns are not used; identifiers are declared per database; one fixed order on real data). Which databases enter is decided by a licence rule, and the counts of H5 follow it | the implementer of #1715 listed what the draft left open; the licences of the four classic databases were not found stated |
| 2026-12-13 | H6, part (C): the noisy-or replaces a table only with a BIC margin of 5 nats | a development run of the package (PR #1732) chose the noisy-or for 13.8% of table families with no margin, above the 5% bar. Five nats is the conventional threshold for very strong evidence; it was set on development seeds, before any confirmation seed existed |
| 2026-12-13 | §1: the plan freeze and the run freeze are told apart; confirmation seeds are derived from this file's hash; the sealed domains are named by hash in the run freeze and published with the report; the pilot folder (`poc` in the research notes) is called `pilot/` here, as in the repository | the freeze, and the hand-over of the pilot to the repository |
| 2026-12-13 | **version 1.0, frozen** | approved by Rommel ("approve"), as relayed by the Chief of Staff |
| 2026-12-13 | **version 1.1, amendment 1.** §1, rule 2: confirmation seeds are derived from the SHA of the run-freeze commit, no longer from this file's hash. §1, rule 1: the run freeze is the commit made by merging the run-freeze pull request, merged by someone other than the author of the frozen code; for the named domains the seal is a later commit (version 1.0 put the method and the hash of the sealed domains in one commit, which cannot be). §2.2 and §9: the brief is tried and rehearsed before the run freeze, on two sections set apart by a rule known from the start (J and C); the eight test areas are drawn from the other 19 after it. Version 1.0 had SHA-256 `871afdbc09f8a63f6ecb9cc6b2850ce5892ddba7445a35fb8f617a04f75a470d` | the reviewer of the hand-over (pull request #1755) asked what kept builders from running on confirmation seeds before the run freeze: under version 1.0 anyone could compute them from public text. A rule would not have been a wall; a seed that depends on the frozen commit is one. No confirmatory data existed, and no seed of version 1.0 had been used. Rommel had confirmed the seed rule of version 1.0 by name, so this amendment is merged only with his agreement (issue #1719) |
| 2026-12-14 | **version 1.2, amendment 2.** New §2.6: the set L-back of hand-built MTheories, learned back as a demonstration, with its label, its isolation rules, how its data are sampled, the learner's settings and the rules of coverage. §2.2: the set C-rich and the six rules of a second, richer brief. §4: three measures of usefulness (decision quality, repair effort, coverage). §6: threats T16 and T17. The header, the status, §0, §9 and §10: where the track stands in the plan, in the order of work and in the report. No hypothesis and no bar is added, and nothing that H1 to H10 use is changed. Version 1.1 had SHA-256 `2c4aa8463310fe251006ca25372fdb3d4c0791e28146bd3ec419be91beb4265f` | Rommel's remark of 14 December 2026 that the theories being built are small and simplified; the research lead's note `realistic-mtheories.md`, which counts what hand-built MTheories have beyond them; and Rommel's decision of that day ("go on all four", issue #1761). The note and the decision call this "amendment 3"; amendments are numbered in the order in which they enter this file, and it is the second. No confirmatory data existed. It is merged only with Rommel's agreement to its text (issue #1909) |
| 2026-12-15 | **version 1.3, amendment 3.** Benchmark B1: what an ontology adds when class assertions are incomplete. New §2.7: the set B1 (a pool of OWL2Bench universities, the added attributes and planted families, the two worlds, the defined class and an independent one, the records, five sizes, planted effects in a stated range, ten twins, six questions; a second ontology left open). New §3.4: the arms `UNAWARE`, `GIVEN`, `MINED`, `NOCLASS` and `ORACLE`, the likelihood rule of `MINED`, and the tree baseline with its tuning. §4: claimed context, kind of a learned family, loss per kind of entity, definition found. §5: hypothesis H11 with three primary tests and their bars. §6: threats T18 to T21. The header, the status, §0 and §7 to §10: where B1 stands in the plan, in the cost, in the order of work and in the report. It changes nothing that H1 to H10 use | Rommel's approval of B1 on 15 December 2026 (issue #1982), after the pilot on OWL2Bench and the development study of the contexts named where none was planted; the amendment takes up the ten design points of the first and the seven of the second. **Confirmatory data of H1, H2 and H6 existed when it was written, and the research lead had read their reports; no confirmatory data of B1 existed, and no seed of B1 exists before its run freeze.** The pilot and the development study are pilot data. Rommel agreed to its text on 15 December 2026, with the development numbers in H11's "Pilot" field (issue #1982) |
| 2026-12-16 | **version 1.4, amendment 4.** §5, H9: a size cap on the queries. Each drawn query is sized before any query runs (the situation-specific network built and triangulated, no table filled, no inference, no posterior seen); a query whose largest clique has more than L cells is redrawn; L is fixed in the run freeze from the frozen harness's measurement on development data; the number redrawn is reported. H9's claim is narrowed to queries whose largest clique is at most L cells. The header, §0 and H9's secondary output follow. No bar changes. Version 1.3 had SHA-256 `4dce8eb782d98923311adc39cd61decc31fc1eab669f4113717600d0b8c8853c` | in the development runs of H9, one query in 1000 did not fit under the 20 GB rule of the machine. A registered query that cannot be built leaves H9 inconclusive, so a confirmatory set drawn the same way could end inconclusive on size alone. H9 tests whether the export is correct, not how large a network the engine holds; capacity stays a secondary output. Rommel chose to cap the size on 16 December 2026 ("B", issue #2076). **Development runs of H9 had been seen; no confirmatory data of H9 existed.** Confirmatory data of H1, H2 and H6 existed, and this amendment changes nothing that they use |
| 2026-12-22 | **version 1.5, amendment 5.** §2.2, rule 1: the authors of C-indep. Block G is Gemini (Google), by script through Google's API, the first of Pro, Flash and Flash-Lite that the key can call on the day of the rehearsal, its label recorded in the run freeze; block O is `gpt-oss:20b` (OpenAI); block M, which replaces block X, is `muse-glimmer-1.5:30b` (Meta); N and Q are unchanged. Nobody writes a block by hand. Rule 2: the steward runs the script for every block. Rule 3: `llama3.2` and `muse-glimmer-1.5:30b` are not scored on block M, so every elicitor but Claude Fable 5.2 is scored on 32 domains. §2.4: the paraphrasing model is `muse-glimmer-1.5:30b`. §3.3: tier M at the confirmation is `gpt-oss:20b`, `nemotron-3.5-lightning:30b` and `muse-glimmer-1.5:30b`; the rule for a model of 70 billion parameters or more is dropped; no second-lab frontier elicitor. §6 (T3, T13) and §8 follow. The header and the list of open items follow. Version 1.4 had SHA-256 `0e5c641f34653b3d72036bfcaeb33e2ddbf572d04af567e55bbee2d41baed421` | Rommel chose on 21 December 2026, verbatim: "gemini and local" (issue #2409). Gemini and `gemma4:12b` are both Google's, so `gemma4:12b` stops writing and only elicits; the local models of other makers fill the other blocks. **No C-indep domain had been written; no elicitor or learner had seen one.** No other hypothesis uses the authors |
| 2026-12-22 | **version 1.6, amendment 6.** §2.3: the list of real databases fixed by the licence rule. No licence was found for UW-CSE, Mutagenesis, Hepatitis or Financial, so none enters; rel-f1, rel-arxiv and rel-stack (RelBench) take the places, with their licences as read and the duties on derived files (CC BY-NC-SA 3.0 followed for rel-f1, CC BY 4.0, CC BY-SA 4.0). §5, H5: the list, and the bar spelled out for three databases, unchanged. §2.4 and §6 (T7) follow; the header and the list of open items follow. H7's databases are not fixed by this amendment. Version 1.5 had SHA-256 `c0cff724abdb3093e2c3e4dc8dd24987af36b7a20e7cd9f1b88cf81d3eb4926a` | Rommel chose on 21 December 2026, verbatim: "apply the licence rule" (issue #1984). The licences were read by a session that had not read this plan. **No real database had been downloaded or loaded; no H5 data existed.** |
| 2026-12-22 | **version 1.7, amendment 7.** §3.1: the cell prior `CELL1` (one imaginary case per cell of a family's table, in the score and the fitted tables, in place of BDeu with equivalent sample size 1) is a secondary form of the arms that use A0's prior. §5: H3, H4, H5, H10 and H11 report each primary test again with the `CELL1` form of its arms, beside the registered result, with no verdict of its own; no primary test, bar or family changes. Baselines keep their registered settings (H5's secondary is A0-`CELL1` minus the registered `ONE`). H1, H2, H6 and H9 keep A0 and are not rerun, and so do H7 and H8; §3.4 sets B1's learner to A0 whatever the release's default. The registered arms keep A0's prior whatever the learner's default is, and each run freeze names the prior of every arm it runs. `CELL1` becomes the learner's default from release 0.5.0, stated as resting on development data | Rommel's decision of 22 December 2026 on #2002, verbatim: "go with your recommendations on all three" (option A of the research lead's recommendation). A development study (#2002, B1 and G-main at development seeds only) found that `CELL1` cut contexts named where none is planted and met the four conditions fixed before it ran. When version 1.7 was written, H1, H2, H6 and H9 had been run under A0, and no confirmatory data of H3, H4, H5, H10 or H11 existed |
| 2026-12-22 | **version 1.8, amendment 8.** §2.3: a database enters only if the registered preprocessing, applied to its declaration file, leaves at least one attribute template, checked by a dry load: the tables are read through a declaration file fixed before it, §2.3's value rules apply (columns with one value, numeric columns with at most six values), and nothing is split, learned or scored. Rows are counted on the RelBench paper's basis. rel-arxiv keeps none (only identifiers, text and dates besides keys), so it leaves the list. rel-salt (CC BY-NC-SA 4.0), the next smallest eligible RelBench database by rows, takes its place, with rel-trial next by the same rule if rel-salt also keeps none. §5, H5: the databases are rel-f1, rel-stack and rel-salt; three databases and the bar are unchanged | Rommel's decision of 22 December 2026 on #1984, verbatim: "A". The dry loads of #2425 found 25 templates in rel-f1, 7 in rel-stack and none in rel-arxiv; H5's held-out log-loss cannot be computed on a database with nothing to predict. When version 1.8 was written, nothing had been learned or scored on any real database, and rel-salt had not been downloaded |
