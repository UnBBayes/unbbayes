# MEBN structure learning: a go or no-go for 2027

**Status:** Decided (2026-12-12) — **Issue:** [#1217](https://github.com/UnBBayes/unbbayes/issues/1217) (research
track of [#1184](https://github.com/UnBBayes/unbbayes/issues/1184), learning strategy question 6) —
**Updated:** 2026-12-12 —
**Code:** the [learning module](../../../modules/unbbayes.learning/src/main/java/unbbayes/learning/)
([`GreedyEquivalenceSearch`](../../../modules/unbbayes.learning/src/main/java/unbbayes/learning/search/GreedyEquivalenceSearch.java),
[`MaxMinHillClimbing`](../../../modules/unbbayes.learning/src/main/java/unbbayes/learning/search/MaxMinHillClimbing.java),
[`StructureConstraints`](../../../modules/unbbayes.learning/src/main/java/unbbayes/learning/StructureConstraints.java),
[`StructureMetrics`](../../../modules/unbbayes.learning/src/main/java/unbbayes/learning/bench/StructureMetrics.java)),
the [MEBN plug-in](../../../modules/unbbayes.prs.mebn/), [`unbbayesplugin.hmlp`](../../../modules/unbbayesplugin.hmlp/lib/README.md)

## Summary

!!! success "Decision (Rommel, 2026-12-12)"
    "mebn structure learning can go with limited track and we can expand later as we go"
    ([#1217](https://github.com/UnBBayes/unbbayes/issues/1217#issuecomment-7659038691), recorded in the Uber TL
    session). This is the note's verdict: a bounded research track (L1, parents inside a given MFrag,
    with the synthetic MTheory generator, after the HMLP audit #157) and no product feature in 2027.
    Each later stage (L2 context nodes and beyond) is decided when the previous one reports against
    its bar in [Stages and bars](#stages-and-bars).

**The question.** Should UnBBayes build structure learning for MEBN in 2027, and on which
state-of-the-art methods? Rommel decides from this note.

**The answer in one line.** **Go for a bounded research track, no-go for a product feature in 2027.**
Learn the parents inside a given MFrag first, on UnBBayes's own LGPL learners with a relational
score; treat context-node learning as the research question, gated on the first stage; do not try to
learn MFrag boundaries at all.

What the evidence says (facts, sources below):

1. **Nobody ships MEBN structure learning, and nobody ships a maintained PRM structure learner
   either.** The only MEBN attempt, in GMU_HMLP, runs Tetrad's FGES on one flat table per MFrag and
   is commented out at its call site. The closest working system, Schulte's FactorBase
   (learn-and-join), has no licence and no push since March 2024. This is a gap, not a race.
2. **The within-MFrag search no longer needs Tetrad.** Since 2026-12-07/08 UnBBayes has its own GES,
   MMHC, PC-stable, hill climbing and tabu search, with BDeu, BIC, AIC and K2 scores and
   required/forbidden arcs (#829, #830, #832, #378, #737). Tetrad is GPL-3.0 and cannot be bundled in
   an LGPL library, so the HMLP learner's licence problem disappears if its search is replaced by
   these.
3. **What is genuinely missing is the relational part**: a score that handles a variable number of
   parent instances (aggregation) and recursion, and a search over context conditions. The
   literature has the pieces (PRM aggregation, Schulte's relational pseudo-likelihood, RCD's
   relational paths, SLIPCOVER's clause search), but no one has put them together for MEBN.
4. **There is no benchmark with ground truth.** RelBench and the CTU repository have real relational
   databases but no true structure. A synthetic MTheory generator has to be built, and is itself a
   contribution.
5. **Learning is not MEBN's first gate.** The #1184 note ranks access (a headless API, a Python
   client) first and parameter learning (reviving HMLP, #157) before structure. This note does not
   change that order.

**What UnBBayes should build on**, in one table (the full comparison is in
[Candidates compared](#candidates-compared)):

| Use | For | Status (checked 2026-12-12) |
|---|---|---|
| **UnBBayes learning module** (GES, MMHC, BDeu, constraints, SHD metrics) | Within-MFrag search and evaluation | LGPL, in this repository |
| **Schulte et al.: learn-and-join and the relational pseudo-likelihood score** | The relational score and search order | Papers; code not reusable (no licence) |
| **PRM aggregation** (Friedman et al., 1999) and **MEBN-RM** (Park and Laskey, 2019) | Candidate parents and context nodes from a schema | Papers; MEBN-RM code Apache-2.0 in GMU_HMLP |
| **SLIPCOVER / cplint** (Bellodi and Riguzzi, 2015) | The search pattern for context conditions; a baseline | Artistic-2.0, Prolog, active |
| **RCD-Light / RpCD** (Lee and Honavar, 2016) | Relational-path semantics; a constraint-based baseline | Apache-2.0, Java/Python, active |
| **LLM-proposed candidates** (Li, Fox and Goodman, 2024) | Seeding parents and contexts, never as the answer | Research; memorization risk (see our [N1 note](../evaluation/llm-memorization.md)) |

!!! info "Facts, sources and recommendations"
    Facts about UnBBayes come from reading `main` at `d7d6f099e` (2026-12-12). Repository licences and
    last-push dates come from the GitHub API, retrieved 2026-12-12; arXiv identifiers, titles and dates
    were checked against the arXiv API on the same day. Claims about papers come from their abstracts
    or project pages unless marked otherwise; **no benchmark number from another paper is quoted**,
    because the result tables were not re-read. Recommendations and opinions are marked as such.
    Anything not checked is marked *(unverified)*.

## The problem

### What "structure" means in MEBN

An MTheory has more structure than a Bayesian network. Learning it can mean any of five things,
from easiest to hardest:

| Level | What is learned | Analogue elsewhere | Exists for MEBN? |
|---|---|---|---|
| **L0** | LPD parameters, structure given | BN parameter learning | Yes: Park and Laskey (2018), HMLP `MEBN_LN` (Apache-2.0, not in the build, #157); EM training (CERTH) |
| **L1** | Parents of each resident node, **inside a given MFrag** with given random variables and context | BN structure learning, plus aggregation | Prototype only: HMLP `BNStructureLearning` (FGES, BDe), disabled |
| **L2** | **Context nodes**: which first-order conditions decide when a fragment applies | PRM slot chains; clause search in ILP and probabilistic logic programming | No |
| **L3** | Which random variables exist (from a schema) | Schema mapping | Partly: MEBN-RM maps a relational schema to entities, random variables and candidate context nodes, by rule (Park and Laskey, 2019) |
| **L4** | **MFrag boundaries**: how resident nodes are grouped into fragments | none | No |

The issue asks for L1, then L2 and L4. L0 is the #1184 note's recommendation 4, and L3 is
MEBN-RM's job; both are inputs here.

### Why L1 is not just BN learning

In an MFrag such as `DangerToSelf(s, t)` with parent `HarmPotential(st, t)`, the grounded network
has **one parent instance per starship** near `s`: zero, one or twenty. A flat table with one row
per (s, t) has no fixed column for "the parent". There are three known ways to handle this:

1. **Aggregate**, as PRMs do (Friedman, Getoor, Koller and Pfeffer, 1999): the parent becomes a
   summary of the instances (count, mode, max, proportion). MEBN's LPD scripts already compute such
   summaries (`CARDINALITY`, influence counts), so an aggregate learned this way maps onto an LPD.
2. **Score the grounding directly**, as Schulte and colleagues do: a relational pseudo-likelihood
   computed from **relational contingency tables**, the counts of how often each value combination
   of first-order terms is instantiated (learn-and-join, Schulte and Khosravi, 2012; FactorBase,
   Schulte and Qian, 2015; consistency of such scores, Schulte and Gholami, 2017).
3. **Flatten by join and ignore the multiplicity.** That is what the HMLP prototype does: one CSV per
   MFrag, built from SQL joins, then FGES on it. Rows from the same entity are then not independent,
   and the score counts some entities many times *(observation from the code; the consequence is the
   standard one for join-flattened data)*.

Two further MEBN features make L1 harder than PRM learning:

- **Recursion** over ordered entities (time steps). Learning the recursive parent is the dynamic-BN
  structure problem (inter-slice arcs), which the
  [DBN note](../algorithms/dynamic-bayesian-networks.md) covers for the propositional case.
- **Ground cycles.** A dependency of `Friend(x, y)` on attributes of `x` and `y` can be acyclic at the
  class level and cyclic in the grounding. Schulte and Gholami (2017) address this for their score;
  the HMLP prototype does not.

### Why L2 is the research question

A context node such as `IsOwnStarship(s)` or `t = Previous(t2)` is a logical condition over the
entities. Learning one means **searching a space of first-order formulas** and scoring each by how
much it improves the fit of the fragment it gates. That is what clause learners do (FOIL, Aleph,
SLIPCOVER), and what PRM learners do when they search over slot chains. Nothing found does it for a
Bayesian fragment with an LPD. MEBN-RM already turns foreign keys into **candidate** context nodes,
so a first version of L2 can be a **selection** among schema-derived candidates rather than free
formula invention *(recommendation)*.

### Why L4 should not be learned

*(Opinion, with the reasoning.)* The joint distribution of an MTheory is fixed by its resident
nodes, their parents, their LPDs and their context conditions. How those resident nodes are grouped
into MFrags changes reuse and readability, not the distribution, as long as each resident node sits
with its own parents and context. Once L1 and L2 are learned, a natural grouping follows: one MFrag
per (context, argument-signature) pair. That is a deterministic layout step, not a search. If a
modeller wants a different grouping, the editor can regroup without relearning.

## Prior work

### Relational structure learners

| Family | Method | Source | Tool, licence, last push | Fits MEBN level |
|---|---|---|---|---|
| PRM | Structure search with aggregates and slot chains | Friedman, Getoor, Koller, Pfeffer (IJCAI 1999) | No maintained implementation found. pyAgrum (LGPL/MIT, active) has PRM inference and the O3PRM language; no PRM learning found *(unverified absence)* | L1, L2 |
| Parametrized BN | Learn-and-join (lattice search over table joins) | Schulte and Khosravi (MLJ 2012); FactorBase system (Schulte and Qian, [arXiv 1508.02428](https://arxiv.org/abs/1508.02428), 2015) | [sfu-cl-lab/FactorBase](https://github.com/sfu-cl-lab/FactorBase): Java, **no licence file**, bundles Tetrad sources (GPL), last push 2024-03-17 | L1 |
| Relational score theory | Locally consistent BN scores for multi-relational data | Schulte and Gholami (IJCAI 2017) | Paper | L1 |
| Relational causal discovery | RCD (sound and complete under its assumptions) | Maier, Marazopoulou, Arbour, Jensen ([arXiv 1309.6843](https://arxiv.org/abs/1309.6843), UAI 2013) | [edgeslab/RCD](https://github.com/edgeslab/RCD): Python, GPL-3.0, last push 2023-11-13 | L1 |
| | RCD-Light; RpCD (path semantics) | Lee and Honavar (AAAI 2016; UAI 2016) | [sanghack81/rcd-light](https://github.com/sanghack81/rcd-light) (Apache-2.0 per its licence file, pushed 2026-09-06); [sanghack81/pyRpCD](https://github.com/sanghack81/pyRpCD) (Apache-2.0 header, pushed 2026-11-27) | L1 |
| | RelFCI (latent confounders) | Negro, Piras, Ahsan et al. ([arXiv 2507.01700](https://arxiv.org/abs/2507.01700), 2025) | Code *(unverified)* | L1 |
| Markov logic | BUSL, LHL, LSM | Mihalkova and Mooney (ICML 2007); Kok and Domingos (ICML 2009, 2010) | Alchemy: "no longer under active development" per its site; Alchemy 2 mirrors last pushed 2017 | L1, L2 (formulas) |
| Boosting | RDN-Boost, MLN-Boost (BoostSRL) | Natarajan et al. (MLJ 2012); Khot et al. (ICDM 2011) | [starling-lab/BoostSRL](https://github.com/starling-lab/BoostSRL): Java, GPL-3.0, last push 2023-09-11; srlearn wrapper last release 2022 | L1 (as dependency networks) |
| Probabilistic logic programs | SLIPCOVER, LIFTCOVER, EMBLEM | Bellodi and Riguzzi (TPLP 2015, [arXiv 1309.2080](https://arxiv.org/abs/1309.2080)) | [friguzzi/cplint](https://github.com/friguzzi/cplint): Prolog, Artistic-2.0, last push 2026-08-30 | L2 (clause search) |
| | LFI-ProbLog (parameters only) | Gutmann, Thon, De Raedt (2011) | ProbLog: Python, Apache-2.0, release 2.3.0 (2026-09) | L0 |
| Relational BNs | RBN parameter learning | Jaeger (ICML 2007) | [Primula3](https://github.com/manfred-jaeger-aalborg/primula3): Java, MIT, last push 2026-12-07; no structure learning found | L0 |

### MEBN-specific work

- **Park and Laskey (2018)**, *Human-aided MEBN learning from relational data*
  ([arXiv 1806.02421](https://arxiv.org/abs/1806.02421)): parameter learning with a human-given
  structure; its evaluation had 6 participants build a model of a heating process and measured
  modelling effort, not structure recovery (read from the PDF by a research agent; not re-read here).
- **Park and Laskey (2019)**, *MEBN-RM* ([Applied Sciences 9(9):1743](https://doi.org/10.3390/app9091743)):
  rules that map a relational schema to MEBN entities, random variables and context nodes.
- **Park (2017)**, PhD dissertation, GMU ([handle](https://hdl.handle.net/1920/11328)); not read
  *(content unverified)*. A paper titled *A study of MEBN learning for relational model* by Park,
  Laskey, Costa and Matsumoto is listed online and is said to propose a basic structure learning
  algorithm *(year and content unverified)*.
- **Bouhamed et al. (2011)**: clustering of variables before MEBN structure learning (WASET); only
  the abstract was found.
- **GMU_HMLP** ([pcyoung75/GMU_HMLP](https://github.com/pcyoung75/GMU_HMLP), Apache-2.0, last push
  2021-11-11): `MEBN_LN/src/mebn_ln/core/BNStructureLearning.java` discretises continuous columns into
  three equal intervals, turns the modeller's required and forbidden arcs into Tetrad knowledge, runs
  FGES with a BDe score (sample prior 1, structure prior 10), converts the pattern to a DAG and
  replaces the MFrag's parents. Its call in `MFrag_Learning.run_operation` is commented out.

No MEBN or PR-OWL structure-learning paper from 2020–2026 was found *(search not exhaustive)*.

### Propositional search the L1 step can use

| Tool | Algorithms | Licence, language | Last activity | Use in UnBBayes |
|---|---|---|---|---|
| **UnBBayes learning** | GES (Chickering 2002), MMHC, PC-stable, hill climbing, tabu; BDeu, BIC, AIC, K2; required/forbidden arcs; SHD and CPDAG metrics | LGPL v3, Java | 2026-12-08 | **Build on this** |
| Tetrad | FGES, GRaSP, BOSS (Andrews et al., [arXiv 2310.17679](https://arxiv.org/abs/2310.17679), NeurIPS 2023), PC, FCI | **GPL-3.0**, Java; v8.0.0 (2026-11-09) | 2026-12-12 | Outside baseline only, run as a separate process; never bundled |
| pgmpy, causal-learn | Hill climbing, PC, GES, MMHC | MIT, Python | 2026-12 | Reference; port ideas with attribution if needed |
| gCastle, NOTEARS, DAGMA | Continuous optimisation | Apache-2.0, Python | 2026 (DAGMA 2024) | Not a fit: designed for continuous data *(opinion)* |

BOSS is the strongest recent combinatorial search by its authors' report, and it lives in GPL
Tetrad. A clean-room implementation from the paper is possible later; GES with BDeu is enough for a
first L1 *(recommendation)*.

### Neural and LLM approaches

- **Neural rule learners** (Neural LP, DRUM, RNNLogic, NCRL, ICLR 2023 ([arXiv 2303.03581](https://arxiv.org/abs/2303.03581)))
  learn chain rules like `r1(x, y) ∧ r2(y, z) → r(x, z)` for link prediction over knowledge graphs.
  The rule shape resembles a context condition, but they learn deterministic rules for predicting
  links, not the conditional distributions a context node gates. They are PyTorch research code,
  some with no stated licence. **Not a fit** *(opinion)*.
- **LLM model discovery.** Li, Fox and Goodman (ICML 2024,
  [PMLR v235](https://proceedings.mlr.press/v235/li24v.html)) have an LLM propose probabilistic programs,
  fit them, criticise and revise. Zhang, Zhang and Kordjamshidi
  ([arXiv 2511.00574](https://arxiv.org/abs/2511.00574), 2025) use LLMs for BN structure discovery.
  No paper was found that has an LLM propose **first-order** probabilistic structure.
- **Memorization.** Our [N1 note](../evaluation/llm-memorization.md) shows Claude models reproduce
  the Asia network exactly and fall to ordinary error on a perturbed twin. The Starship model and the procurement model are published, so an LLM may have seen them:
  any LLM-assisted MEBN learner must be evaluated on synthetic or renamed MTheories.

## Candidates compared

Scores are opinions from the facts above: **fit** to MEBN levels, **licence** compatibility with
LGPL v3 bundling, **upkeep** (maintained and in a language UnBBayes can carry), **evidence** (published
and tested).

| Candidate | Fit | Licence | Upkeep | Evidence | Verdict |
|---|---|---|---|---|---|
| UnBBayes GES/MMHC + a relational score + aggregates | L1 | ✅ own code | ✅ | GES: strong; relational score: Schulte's papers | **Use: core of stage A** |
| Port HMLP's FGES learner as it is | L1 | ❌ needs GPL Tetrad | ⚠️ 2019 code | Prototype, disabled, no evaluation | **Don't**: keep its knowledge-to-constraints idea only |
| Learn-and-join / FactorBase | L1 | ❌ no licence | ⚠️ 2024 | Published, benchmarked by its authors | **Reference**: algorithm and score; outside baseline only with the authors' permission |
| RCD-Light / RpCD | L1 | ✅ Apache-2.0 | ✅ | Sound and complete under assumptions | **Reference and baseline** (constraint-based alternative) |
| SLIPCOVER-style clause search | L2 | (reimplement) | ✅ cplint active | Published; beam search over clauses | **Use the pattern for stage B**; cplint as a baseline |
| MEBN-RM candidates | L2, L3 | ✅ Apache-2.0 | ⚠️ 2021 | Published mapping rules | **Use**: the candidate space for context nodes |
| LLM-proposed parents and contexts | L1, L2 | n/a | n/a | Early; memorization risk | **Use as seeds and soft constraints**, scored by data; ties to #357 |
| Tetrad BOSS / FGES | L1 | ❌ GPL | ✅ | Strong | **Baseline only**, as an external process |
| BoostSRL / RDN-Boost | L1 | ❌ GPL | ❌ 2023 | Published | **Baseline only** |
| MLN structure learners (Alchemy) | L1, L2 | ⚠️ | ❌ dormant | Published | **Skip** |
| Neural rule learners | L2 | ⚠️ | ⚠️ | Link prediction, not CPDs | **Skip** |
| Continuous DAG optimisation (NOTEARS, DAGMA) | L1 | ✅ | ⚠️ | Continuous data | **Skip** for discrete MFrags |

## The data it needs

| Data | What it gives | Ground truth | Licence and status (checked 2026-12-12) |
|---|---|---|---|
| **Synthetic MTheories**, grounded over random entity sets | Structure recovery scores (SHD per MFrag, context precision and recall) | **Yes** | Must be built; nothing found generates MEBN or PRM models with known structure. RCD's and RelFCI's generators (22,000 synthetic relational models in RelFCI) are the closest pattern |
| **CTU Prague Relational Learning Repository** ([about](https://relational.fel.cvut.cz/about); [ctu-relational](https://pypi.org/project/ctu-relational/) package) | Real schemas with foreign keys: UW-CSE, Mutagenesis, Financial (PKDD'99), Hepatitis, MovieLens *(presence of each unverified)* | No | Package code MIT (v0.4.0, 2025-03-28); per-dataset terms *(unverified)*; the site timed out from here |
| **RelBench v2** (Gu et al., [arXiv 2602.12606](https://arxiv.org/abs/2602.12606), 2026) | 11 large databases with predictive tasks; wraps 70+ CTU databases | No | Tooling Apache-2.0 per the project page; each database keeps its upstream licence (rel-stack CC BY-SA 3.0; rel-mimic needs PhysioNet credentials) |
| **Maritime AIS** (NOAA MarineCadastre; Danish Maritime Authority) | A flagship domain matching PROGNOS | No | NOAA: CC0 per data.gov; DMA: free with attribution |
| **Brazilian federal procurement** (Compras.gov.br open data; Portal da Transparência) | The fraud-detection domain of the UnB/CGU work | No | **No data licence found**; needs a legal check before use |
| Park's examples in GMU_HMLP | Regression fixtures for L0/L1 | Partly (hand-built) | Apache-2.0 |

What the data says about the plan *(recommendation)*: **score structure only on synthetic
MTheories**, where the truth is known; use CTU databases for held-out log-likelihood against
baselines; use RelBench only to check that the SQL loader and the search scale to millions of rows;
keep AIS or procurement for the flagship case study of #1184, after a licence check.

How much data L1 needs is not known for MEBN. As a rule of thumb from propositional learning, a BDeu
search over a family of k discrete parents needs enough rows per parent configuration, so the number
of *entities*, not rows of the join, is what limits it *(opinion; measure it on the synthetic
generator)*.

## Recommendation

### Go or no-go

| Part | Decision | Why |
|---|---|---|
| **L1, parents inside a given MFrag** | **Go, as research in 2027**, after the HMLP audit (#157) | The search exists in LGPL; what is new is the relational score and aggregation, which the literature specifies. Bounded and testable on synthetic data |
| **Synthetic MTheory generator and benchmark** | **Go**, built with L1 | Without it no result can be checked; nothing equivalent exists, so it is also publishable |
| **L2, context nodes** | **Conditional go**: start only if L1 meets its bar (below) | The novel, publishable part, and the risky one. Start as selection among MEBN-RM candidates, with SLIPCOVER-style beam search |
| **L4, MFrag boundaries** | **No-go** | A layout step after L1 and L2, not a learning problem |
| **A product "learn an MTheory" feature in 2027** | **No-go** | Access (#358, #344) and parameter learning (#157) come first, per #1184; a user without those never reaches structure learning |
| **Tetrad, BoostSRL, FactorBase as dependencies** | **No-go** | GPL or no licence; use them only as outside baselines |

### Stages and bars

*(Recommendation. Sizes are opinions; they become estimates only in a release proposal.)*

1. **Stage 0, prerequisite.** HMLP audit and parameter learning (#157); the MEBN query API (#358).
   Not part of this track.
2. **Stage A, L1 plus the generator.**
   - A relational data view: for each MFrag, the groundings of its resident nodes with parent
     instances, from a knowledge base or a SQL schema mapped by MEBN-RM.
   - Aggregates as candidate parents (count, proportion, max), matching what LPD scripts can express.
   - A relational score: BDeu on aggregated families first; Schulte's pseudo-likelihood second.
   - Search: the learning module's GES and hill climbing, with modeller knowledge as
     `StructureConstraints` (the useful idea from the HMLP learner).
   - Output: an MFrag whose LPD script is generated, so the result opens in the MEBN editor.
   - A synthetic generator: random MTheory, random entity sets, sampled grounding.
   - **Bar to pass:** on synthetic MTheories, lower SHD than the join-flattened baseline (the HMLP
     approach, rebuilt on GES) at equal data, and held-out log-likelihood on at least two CTU
     databases no worse than a propositional BN learned on the same join.
3. **Stage B, L2.** Beam search over context conditions drawn from MEBN-RM candidates and short
   compositions of them, scored by the stage A score; optional LLM-proposed candidates, scored the
   same way and evaluated on renamed MTheories only. **Bar:** recovers planted context nodes on
   synthetic data well enough to beat "all candidates" and "no context" baselines.
4. **Kill criteria.** Stop the track if stage 0 has not landed by mid-2027, or if stage A misses its
   bar.

### Publishability

*(Research-lead verdict.)* Stage A alone is **not a paper**: it re-implements known relational scores
in a new tool. Stage A plus the generator plus stage B **could be**: the first context-node learner for
MEBN, evaluated with ground truth, against SLIPCOVER, RCD-Light and a flattened BN. Reviewers would
ask why not use PRMs or Markov logic directly, how it scales against FactorBase, and whether the
generator favours MEBN. Candidate venues are PGM, ECSQARU or the StarAI workshop *(2028 deadlines
not checked)*.

### Product work this implies (for the PM, as a release proposal)

Nothing here should be claimed directly. If Rommel says go, the PM can consider one research release
and two engineering pieces:

- `learning`: a relational data view and aggregate parents in the learning module (stage A, part 1);
- `mebn`: write a learned family back as an MFrag with a generated LPD (stage A, part 2);
- `research`: the synthetic MTheory generator and the stage A evaluation (research-r6 or similar).

## What would change this recommendation

- **Someone else ships it.** A maintained PRM or MEBN structure learner with a compatible licence
  would turn stage A into integration work.
- **HMLP does not revive.** If #157 finds the parameter learner unusable, L0 comes first and this
  track slips to 2028.
- **The user is a domain expert without data** (#1184 question 1). Then LLM drafting (#357) beats
  learning, and the track shrinks to stage A.
- **Park's dissertation** already contains a structure learner. It was not read for this note; read
  it before stage A starts.

## Questions for discussion

1. Is a bounded research track the right size, or should 2027 hold only stage 0 and the generator?
2. Should stage A use BDeu on aggregates (simple, fits LPD scripts) or Schulte's pseudo-likelihood
   (principled, more work) as the first score?
3. Is it worth asking Oliver Schulte's group to license FactorBase, so it can be an honest baseline?
4. Should L2 allow invented conditions beyond the MEBN-RM candidates, or is selection enough?

## References

- Andrews, B., Ramsey, J., Sanchez-Romero, R., et al. (2023). Fast scalable and accurate discovery of DAGs using the best order score search and grow-shrink trees. *NeurIPS.* [arXiv 2310.17679](https://arxiv.org/abs/2310.17679)
- Bellodi, E., Riguzzi, F. (2015). Structure learning of probabilistic logic programs by searching the clause space. *Theory and Practice of Logic Programming* 15(2). [arXiv 1309.2080](https://arxiv.org/abs/1309.2080)
- Bouhamed, H., et al. (2011). Data organization before learning multi-entity Bayesian networks structure. *WASET* 78. [Zenodo](https://doi.org/10.5281/zenodo.1333381)
- Cheng, K., Ahmed, N. K., Sun, Y. (2023). Neural compositional rule learning for knowledge graph reasoning. *ICLR.* [arXiv 2303.03581](https://arxiv.org/abs/2303.03581)
- Chickering, D. M. (2002). Optimal structure identification with greedy search. *JMLR* 3.
- Friedman, N., Getoor, L., Koller, D., Pfeffer, A. (1999). Learning probabilistic relational models. *IJCAI.*
- Gu, J., Ranjan, R., Kanatsoulis, C., et al. (2026). RelBench v2: a large-scale benchmark and repository for relational data. [arXiv 2602.12606](https://arxiv.org/abs/2602.12606)
- Gutmann, B., Thon, I., De Raedt, L. (2011). Learning the parameters of probabilistic logic programs from interpretations. *ECML PKDD.*
- Jaeger, M. (2007). Parameter learning for relational Bayesian networks. *ICML.*
- Khot, T., Natarajan, S., Kersting, K., Shavlik, J. (2011). Learning Markov logic networks via functional gradient boosting. *ICDM.*
- Kok, S., Domingos, P. (2010). Learning Markov logic networks using structural motifs. *ICML.*
- Laskey, K. B. (2008). MEBN: a language for first-order Bayesian knowledge bases. *Artificial Intelligence* 172(2–3). [doi](https://doi.org/10.1016/j.artint.2007.09.006)
- Lee, S., Honavar, V. (2016). RCD-Light (*AAAI* 2016) and RpCD, relational causal discovery under path semantics (*UAI* 2016) *(titles not re-checked)*.
- Li, M. Y., Fox, E. B., Goodman, N. D. (2024). Automated statistical model discovery with language models. *ICML.* [PMLR v235](https://proceedings.mlr.press/v235/li24v.html)
- Maier, M., Marazopoulou, K., Arbour, D., Jensen, D. (2013). A sound and complete algorithm for learning causal models from relational data. *UAI.* [arXiv 1309.6843](https://arxiv.org/abs/1309.6843)
- Mihalkova, L., Mooney, R. J. (2007). Bottom-up learning of Markov logic network structure. *ICML.*
- Natarajan, S., Khot, T., Kersting, K., Gutmann, B., Shavlik, J. (2012). Gradient-based boosting for statistical relational learning: the relational dependency network case. *Machine Learning* 86. [doi](https://doi.org/10.1007/s10994-011-5244-9)
- Negro, M., Piras, A., Ahsan, R., et al. (2025). Relational causal discovery with latent confounders. [arXiv 2507.01700](https://arxiv.org/abs/2507.01700)
- Park, C. Y. (2017). *MEBN learning for predictive situation awareness.* PhD dissertation, George Mason University. [handle](https://hdl.handle.net/1920/11328)
- Park, C. Y., Laskey, K. B. (2018). Human-aided MEBN learning from relational data. [arXiv 1806.02421](https://arxiv.org/abs/1806.02421)
- Park, C. Y., Laskey, K. B. (2019). MEBN-RM: a mapping between multi-entity Bayesian network and relational model. *Applied Sciences* 9(9):1743. [doi](https://doi.org/10.3390/app9091743)
- Schulte, O., Gholami, S. (2017). Locally consistent Bayesian network scores for multi-relational data. *IJCAI.*
- Schulte, O., Khosravi, H. (2012). Learning graphical models for relational data via lattice search. *Machine Learning* 88(3). [doi](https://doi.org/10.1007/s10994-012-5289-4)
- Schulte, O., Qian, Z. (2015). FactorBase: SQL for learning a multi-relational graphical model. [arXiv 1508.02428](https://arxiv.org/abs/1508.02428)
- Zhang, Y., Zhang, Y., Kordjamshidi, P. (2025). Bayesian network structure discovery using large language models. [arXiv 2511.00574](https://arxiv.org/abs/2511.00574)
