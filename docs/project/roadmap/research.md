<!-- Generated from the strategy files by the PM (2026-12-12). Edit the strategy, not this page. -->


# Research and papers

**Owner:** Research team (Research Corner lead).

**Who it is for.** Researchers and reviewers who cite or reuse UnBBayes results (audience only). Owner: the Research Corner lead.

**Where it stands.** Research Corner notes exist (junction tree, DBN, inference performance, MEBN adoption). The #744 study and the eval harness live in mcp/eval. Proposed as a project on 2026-12-12 so that every research item has one owner.

**What makes it different.** Evaluations and papers built on the same engine the product ships, with pre-registration and reproduction packages.

!!! note
    This project was added on 2026-12-12 so that every release has one owner.

## Releases

### `research-n1`: N1: LLMs memorize classic BNs (note)

- **Slot:** Now
- **Goal:** Research Corner note from existing mcp/eval Experiment 2 data
- **Milestones:**
    - M1: [#1318](https://github.com/UnBBayes/unbbayes/issues/1318 "Research Corner note: LLMs memorize classic BNs (Asia direct 0.000 vs 0.262 on a perturbed twin)") (closed)

### `research-n2`: N2: MEBN structure learning, go or no-go for 2027 (note)

- **Slot:** Now
- **Goal:** A decision note: the search over MFrag parents, then context nodes and MFrag boundaries; prior work (PRM and MLN structure learning, BoostSRL, SLIPCOVER, current SOTA including LLM-assisted relational structure learning); the data it needs; which methods to build on; a go or no-go
- **What it gives users:** Rommel decides whether UnBBayes builds MEBN structure learning in 2027, and on what
- **Comes after (soft):** `research-n1`
- **Milestones:**
    - M1: [#1217](https://github.com/UnBBayes/unbbayes/issues/1217 "Research: MEBN structure learning, a go or no-go for 2027") (closed)

### `research-r1`: R1: When should an LLM call a BN engine?

- **Slot:** Next
- **Goal:** Pre-registered five-arm study with a treewidth sweep; arXiv preprint in April 2027, then ECSQARU 2027 (May 10) or a UAI 2027 workshop
- **Must ship first (hard):** `mcp-1.0.0` (the study cites a stable, released tool contract)
- **Comes after (soft):** `research-n2`
- **Other prerequisites:** mcp-1.0.0; mcp-1.1.0 (evidence levels)
- **Milestones:**
    - M1: [#744](https://github.com/UnBBayes/unbbayes/issues/744 "Research note / paper: LLMs reasoning and learning with Bayesian networks (knowledge, data, hybrid, tools)"), [#1307](https://github.com/UnBBayes/unbbayes/issues/1307 "MCP evaluation: compare tool-assisted BN answers against the public BNqMark benchmark"), [#1319](https://github.com/UnBBayes/unbbayes/issues/1319 "R1 pre-registration: hypotheses, arms and metrics for When should an LLM call a BN engine?") (closed)

### `research-r2`: R2: JOSS software paper

- **Slot:** Next
- **Goal:** Submitted to JOSS after the launch (or June 2027), with AI-usage disclosure
- **Must ship first (hard):** `web-1.0.0` (JOSS cites released software); `mcp-1.0.0` (JOSS cites released software); `python-0.2.0` (reviewers install with pip)
- **Comes after (soft):** `research-r1`, `launch-2027`
- **Other prerequisites:** web-1.0.0; mcp-1.0.0; python-0.2.0; JOSS public-history gate
- **Milestones:**
    - M1: [#1333](https://github.com/UnBBayes/unbbayes/issues/1333 "Software paper for JOSS: UnBBayes on the desktop, in the browser and for AI agents")

### `research-r3`: R3: BN reuse fidelity

- **Slot:** Later
- **Goal:** Round-trip published BNs across tools and formats, with loss reported per hop
- **Must ship first (hard):** `core-io-uai` (round trips need the .uai format); `python-groundwork` (uses the shared parity corpus)
- **Comes after (soft):** `research-r2`, `docs-gallery-1`
- **Other prerequisites:** docs-gallery-1; core-io-uai; python-0.1.0 parity corpus
- **Milestones:**
    - M1: [#1334](https://github.com/UnBBayes/unbbayes/issues/1334 "R3: BN reuse-fidelity study: round-trip published networks across tools and formats")

### `research-r4`: R4: interval answers for LLM-elicited CPTs

- **Slot:** Later
- **Goal:** Coverage of posterior intervals from elicited CPT ranges
- **Must ship first (hard):** `core-causal-1` (needs interval answers from Provenance.range)
- **Comes after (soft):** `research-r3`
- **Other prerequisites:** core-causal-1 (interval answers); research-r1 harness
- **Milestones:**
    - M1: [#1335](https://github.com/UnBBayes/unbbayes/issues/1335 "R4: interval answers for LLM-elicited CPTs: do the intervals cover the true answer?")

### `research-r5`: R5: teaching study

- **Slot:** Later
- **Goal:** A semester of pre/post and usability data; EAAI-28
- **Must ship first (hard):** `docs-teach-1` (the study uses the teaching kit for a semester)
- **Comes after (soft):** `research-r4`
- **Other prerequisites:** docs-teach-1; UnB ethics approval
- **Milestones:**
    - M1: [#1336](https://github.com/UnBBayes/unbbayes/issues/1336 "R5: teaching study: pre/post and usability data from a semester using the kit")

### `research-r6`: R6: MEBN structure learning, stage L1 (bounded research track)

- **Slot:** Later
- **Goal:** Learn the parents inside a given MFrag on UnBBayes's own LGPL learners (GES, MMHC, BDeu, constraints) with a relational score and aggregates, checked on synthetic MTheories from a generator; it beats the join-flattened baseline on SHD
- **What it gives users:** Shows whether MEBN structure learning is worth a product feature, one bounded stage at a time
- **Comes after (soft):** `research-r5`
- **Other prerequisites:** HMLP audit #157 (prerequisite); note #1500 (#1217)
- **Milestones:**
    - L1 parents inside a given MFrag: not filed yet: Research: synthetic MTheory generator for MEBN structure learning; Research: learn parents inside a given MFrag (relational score, aggregates) and compare with the join-flattened baseline

## Not planned

- Grant applications (closed by Rommel 2026-12-12)
- JMLR MLOSS after JOSS
