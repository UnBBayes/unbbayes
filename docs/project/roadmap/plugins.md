<!-- Generated from the strategy files by the PM (2026-12-12). Edit the strategy, not this page. -->


# Plug-ins (MEBN, PR-OWL, sampling, OOBN, ...)

**Owner:** Core team today (team to be decided).

The plug-ins share releases (P1, P2, ...), so each release below lists every plug-in it covers.

| Plug-in | State | Who it is for |
|---|---|---|
| MEBN (model, SSBN, editor) | dependency | Researchers and students of first-order probabilistic modelling, and later agents that query first-order models. |
| PR-OWL 2 text mode | maintain | Modellers who store MEBN models as OWL probabilistic ontologies, and headless callers (CI, MCP). |
| PR-OWL 2 Protégé editor | dependency | Modellers who edit PR-OWL 2 ontologies in an embedded Protégé. |
| PR-OWL 2 RL | maintain | Users who keep MEBN findings in a GraphDB triple store. |
| MEDG (decision graphs on MEBN) | dependency | Researchers who add decisions and utilities to MEBN models. |
| MEBN Gibbs sampling | maintain | MEBN users who need approximate SSBN answers. |
| MEBN Noisy-MAX SSBN | maintain | MEBN users with noisy-MAX resident nodes. |
| SSMSBN | maintain | MEBN users whose SSBNs are compiled as multiply sectioned BNs (MSBN); a student prototype today. |
| HML (MEBN learning) | maintain | MEBN modellers who want to learn MEBN models (MFrag parameters) from data. |
| SciCast question generator | maintain | Researchers who generate forecasting questions from a PR-OWL / MEBN model. |
| XMLBIF 0.7 | maintain | Modellers who write CPTs as Conditional Probability Scripts (CPS) and store them in XMLBIF 0.7. |
| UMP-ST generationOfPOPlugin fork | paused | Nobody today; its PR-OWL 2 generation and third selection criterion move into pomcPlugin (P10). |
| MLN old (mln.old) | paused | Nobody today. |
| UMP-ST (pomcPlugin) | maintain | Modellers following the Uncertainty Modeling Process for Semantic Technologies to plan MEBN models. |
| Sampling (Monte Carlo, likelihood weighting, Gibbs) | dependency | Teachers and analysts who need approximate inference; core evaluation also uses it. |
| LPE (MPE, edge strength) | maintain | Analysts who want the most probable explanation; later MCP 'explain'. |
| Noisy-MAX | maintain | Modellers who fill large tables with one number per parent; later agents drafting CPTs. |
| Incremental junction tree | maintain | Editor users who change tables and recompile; LPE and MarkovEngine use its API (MarkovEngine's P11 waits for P6). |
| Metaphor | maintain | Teachers using a checklist front end for diagnosis exercises. |
| AFIN | maintain | Users of the human-identification checklist built on Metaphor. |
| OOBN | maintain | Modellers who compose networks from classes (a Hugin peer feature). |
| OOBN Japanese resources | maintain | Japanese-speaking OOBN users. |
| MSBN | maintain | Modellers who split one network into sections; OOBN compiles to it. |
| PRM | maintain | Students of probabilistic relational models. |
| PRM.ru | maintain | Nobody known; second PRM with 2005-2012 jars. |
| MLN | maintain | Students of Markov logic networks. |
| SBN (subjective BNs) | maintain | Researchers who model second-order uncertainty. |
| UnBMiner | maintain | Students using a data-mining workbench (classifiers, discretizers). |
| MarkovEngine | maintain | No end users today: the Java back end of the GMU DAGGRE/SciCast combinatorial prediction market, revived as a library (Rommel, 2026-12-09). The #740 study (coherent BNs over prediction markets) touches it; a candidate consumer, not a dependency. |
| OptimizerUtils | maintain | No end users; a research tool (command-line simulators for an external optimizer). |
| REST server | paused | Shou's server; no users. |
| Example plug-ins and shared plug-in sweeps | maintain | Plug-in authors (template), and every plug-in for shared checks and bookkeeping. |

## Releases

### `plugins-p1`: Plug-ins @ Desktop next: faster sampling, versioned ZIPs

- **Slot:** Now
- **Goal:** Sampling 11-55x faster (#865); plug-in versions match content, checked by a release test; modules that do not build yet hidden from the release build; PRM.ru SQL injection and CVE'd jars fixed; flaky plug-in tests fixed
- **What it gives users:** Sampling 11-55x faster on the tutorial network; every shipped ZIP version identifies its content; modules job can become blocking; PRM.ru queries are parameterised and its jars have no known CVEs (tests on an embedded database)
- **Other prerequisites:** Core release A (Desktop next); #1000; TL on #865 and #882; #332 / PR #597
- **Milestones:**
    - M1 Tidy: [#355](https://github.com/UnBBayes/unbbayes/issues/355 "MEBN-23: Remove stale plug-in descriptor copies from dependent modules")

Covers: Example plug-ins and shared plug-in sweeps, MEBN (model, SSBN, editor), MEDG (decision graphs on MEBN), MarkovEngine, OptimizerUtils, PR-OWL 2 Protégé editor, PRM.ru, Sampling (Monte Carlo, likelihood weighting, Gibbs).

### `plugins-p2`: Plug-ins @ a later 4.4x: EN/PT and dark-theme UI

- **Slot:** Next
- **Goal:** Every shipped plug-in GUI has complete EN/PT bundles and renders with theme colours in the dark theme
- **What it gives users:** Key-parity and light-colour checks pass for every shipped plug-in; tutorials show regenerated light/dark EN/PT screenshots
- **Comes after (soft):** `plugins-p1`
- **Other prerequisites:** core extension-point parameter for PR #645; Japanese reviewer for #520 (Shou); designer for screenshots
- **Milestones:**
    - M1 Portuguese and dark theme: [#574](https://github.com/UnBBayes/unbbayes/issues/574 "MEBN editor in Portuguese: 'Base de conhecimento carregado', 'Ready' and 'Query' untranslated"), [#234](https://github.com/UnBBayes/unbbayes/issues/234 "Come up with better name to KB [SF bugs #134]"), [#573](https://github.com/UnBBayes/unbbayes/issues/573 "MEBN editor: unreadable text in the dark theme (description box, counts, query labels, options)"), [#667](https://github.com/UnBBayes/unbbayes/issues/667 "MEBN warning dialog: white button bar in the dark theme, Close/Fechar unreadable"), [#666](https://github.com/UnBBayes/unbbayes/issues/666 "MEBN Options: SSBN algorithms in a random order, in one row that cuts their names")

Covers: Example plug-ins and shared plug-in sweeps, LPE (MPE, edge strength), MEBN (model, SSBN, editor), MLN, MSBN, Metaphor, Noisy-MAX, OOBN, OOBN Japanese resources, PR-OWL 2 Protégé editor, PR-OWL 2 text mode, PRM, SBN (subjective BNs), Sampling (Monte Carlo, likelihood weighting, Gibbs), UMP-ST (pomcPlugin), UnBMiner.

### `plugins-p3`: MEBN 1.21: editor fixes, entity-named SSBN nodes, PR-OWL 1 on current libraries

- **Slot:** Later
- **Goal:** SSBN node names match entity names (#558), the filed MEBN editor bugs are fixed, each with a test or scripted scenario, and PR-OWL 1 files round-trip on current libraries instead of Protégé 3.2 / Jena 2.4 (#345)
- **What it gives users:** The query API finds SSBN nodes by entity name (#558); editor bugs on the tutorial paths fixed; PR-OWL 1 I/O without the 2006 Protégé 3.2 / Jena 2.4 / Xerces 2.8.1 jars, checked by round-trip tests
- **Comes after (soft):** `plugins-p2`
- **Other prerequisites:** P2 on the same screens; #345 after the round-trip test set (M2); the CVE claim in #345 is unverified, so it is planned as debt with security upside
- **Milestones:**
    - M1 Editor fixes: [#558](https://github.com/UnBBayes/unbbayes/issues/558 "MEBN: SSBN node names mix the case of entity names (HarmPotential__st3_T0 next to StarshipClass__ST3)"), [#235](https://github.com/UnBBayes/unbbayes/issues/235 "Warn user if the name of a MTheory is too long [SF bugs #135]"), [#295](https://github.com/UnBBayes/unbbayes/issues/295 "Option Save SSBN Generation Log [SF feature-requests #124]"), [#251](https://github.com/UnBBayes/unbbayes/issues/251 "Tree of object entities in GUI should automatically select newly created entity. [SF bugs #181]"), [#286](https://github.com/UnBBayes/unbbayes/issues/286 "Implement zoom to MTheory view [SF feature-requests #100]"), [#259](https://github.com/UnBBayes/unbbayes/issues/259 "MEBN save does not work [SF bugs #194]"), [#210](https://github.com/UnBBayes/unbbayes/issues/210 "Blank error when editing context node formula [SF bugs #86]"), [#199](https://github.com/UnBBayes/unbbayes/issues/199 "Can not edit MTheory name [SF bugs #44]")
    - M2 PR-OWL 1 round-trip tests: not filed yet: PR-OWL 1 round-trip test set: load, save and reload every shipped PR-OWL 1 example and compare the MTheory, passing on today's Protégé 3.2 / Jena 2.4 stack as the baseline
    - M3 PR-OWL 1 on current libraries: [#345](https://github.com/UnBBayes/unbbayes/issues/345 "MEBN-13: Replace Protege 3.2 / Jena 2.4 for PR-OWL 1 I/O") — not filed yet: Release MEBN 1.21: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts); RELEASE row, re-shot editor screenshots (EN/PT, light/dark)

Covers: MEBN (model, SSBN, editor), MEDG (decision graphs on MEBN).

### `plugins-p7`: MEBN 1.x: queries for scripts and agents (UBF / PR-OWL 1)

- **Slot:** Later, approved 2026-12-09
- **Goal:** An MCP client adds findings to a UBF or PR-OWL 1 MEBN model, queries it and gets the desktop's posteriors and SSBN warnings as JSON; a timed quick start measures the path before and after
- **What it gives users:** First-order (MEBN) queries for any MCP client, checked on an evaluation set, without waiting for the PR-OWL 2 reader (P5); MEBNQueryService already runs headless on UBF models
- **Comes after (soft):** `plugins-p3`
- **Other prerequisites:** P3 (#558: SSBN nodes named by entity, which the query API looks up); MCP 1.0.0 shipped, and the ActionProvider extension point (#1003) for plug-in actions; the Uber TL decides the allowed names (#342) and the API shape (#358; public API, TL trigger 1); Not P5: PR-OWL 2 models follow in P8
- **Milestones:**
    - M0 Baseline: timed quick start: [#1212](https://github.com/UnBBayes/unbbayes/issues/1212 "MEBN quick start, timed: from a fresh install to a first query")
    - M1 MEBN query tool (UBF / PR-OWL 1): [#358](https://github.com/UnBBayes/unbbayes/issues/358 "MEBN-26: Headless MEBN query API (CLI / REST / MCP) on top of TextModeRunner"), [#342](https://github.com/UnBBayes/unbbayes/issues/342 "MEBN-10: Escape entity and node names when building SPARQL and PowerLoom queries"), [#261](https://github.com/UnBBayes/unbbayes/issues/261 "UnBBayes-MEBN does not support possible values of multiple types (e.g., hierarchy of types). [SF bugs #198]") — not filed yet: MCP tool: add typed findings for named entities to the MEBN knowledge base before a query
    - M2 Evaluation, guide and release: not filed yet: Evaluation set for MEBN agent tasks: Starship (and, in P8, VehicleIdentification) queries with expected answers; Feature guide (EN/PT): query a MEBN model from an MCP client, with steps run as a test; Release Plug-ins P7 (MEBN): follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)

Covers: MEBN (model, SSBN, editor).

### `plugins-p8`: MEBN 1.x + PR-OWL 2 text mode: Python client, PR-OWL 2 queries, parameter learning, case study

- **Slot:** Later, approved 2026-12-09
- **Goal:** The MEBN query API serves PR-OWL 2 models (one reader, P5) and Python (pip client); learn_parameters fits an MTheory from relational data; one open-data case study and a benchmark run from a clean checkout
- **What it gives users:** MEBN from a notebook end to end: load, fit, query; PR-OWL 2 models headless over MCP; the first published MEBN benchmark
- **Comes after (soft):** `plugins-p7`
- **Other prerequisites:** P7 (query API on UBF / PR-OWL 1); P5 (#344, one headless PR-OWL 2 reader) for PR-OWL 2 models; P4 HML revive (#157) and its licence audit for learn_parameters; Uber TL on the Python client's packaging (new dependency, TL trigger 4)
- **Milestones:**
    - M1 PR-OWL 2 models and Python: [#358](https://github.com/UnBBayes/unbbayes/issues/358 "MEBN-26: Headless MEBN query API (CLI / REST / MCP) on top of TextModeRunner") — not filed yet: #358 step 2: the MEBN query tools load PR-OWL 2 models through the one reader, VehicleIdentification added to the evaluation set; Python client (pip install) that starts the MCP/MEBN server and runs load, findings and query, with a notebook test in CI
    - M2 Parameter learning: not filed yet: learn_parameters(mtheory, data) action and MCP tool over the revived HML code (CSV or SQL), with held-out log-likelihood against hand-written LPDs on one example
    - M3 Case study and benchmark: [#1214](https://github.com/UnBBayes/unbbayes/issues/1214 "Flagship MEBN case study on open data, with a benchmark against ProbLog, PSL and Markov logic") — not filed yet: Release Plug-ins P8 (MEBN, PR-OWL 2 text mode): follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)

Covers: MEBN (model, SSBN, editor).

### `plugins-p9`: MEBN 1.x: text format for MTheories and LLM-assisted drafting

- **Slot:** Later, approved 2026-12-09
- **Goal:** A readable text format for whole MTheories that round-trips to PR-OWL 2, then LLM drafts of MFrags and LPD scripts in it, each checked by the compiler and shown as a diff
- **What it gives users:** MTheories readable in a diff and a notebook; drafts that compile, scored against the hand-built models
- **Comes after (soft):** `plugins-p8`
- **Other prerequisites:** P5 (round trip to PR-OWL 2 needs the one reader); Uber TL review of the format grammar (file format, TL trigger 1); P7 evaluation set
- **Milestones:**
    - M1 Text format: [#1213](https://github.com/UnBBayes/unbbayes/issues/1213 "Text format for MTheories that round-trips to PR-OWL 2")
    - M2 LLM drafting: [#357](https://github.com/UnBBayes/unbbayes/issues/357 "MEBN-25: LLM-assisted LPD script editor that validates with the existing compiler") — not filed yet: Design spec: LLM drafts entities, random variables and MFrags following UMP-ST steps, checked by the MEBN compiler; Prototype MFrag drafting on Starship and VehicleIdentification and score it against the hand-built models; Score LPD drafts (#357) on the evaluation set: share that compile on first try, node recall and posterior error against the hand-written LPDs; Release Plug-ins P9 (MEBN): follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)

Covers: MEBN (model, SSBN, editor).

### `plugins-p12`: PR-OWL modernisation: SHACL, Turtle, Protégé 3 retired

- **Slot:** Later, approved 2026-12-12
- **Goal:** SHACL shapes validate every PR-OWL 2 example; Turtle examples in the docs; PR-OWL 1 files load identically through OWL API (golden tests), then the Protégé 3.x jars are removed
- **What it gives users:** PR-OWL checkable in today's ontology tools, one ontology stack, one JDK 25 blocker gone
- **Comes after (soft):** `plugins-p7`
- **Other prerequisites:** plugins-p7 (#358 headless MEBN); golden tests on examples/mebn
- **Milestones:**
    - M1 Vocabulary: [#1328](https://github.com/UnBBayes/unbbayes/issues/1328 "PR-OWL 2: SHACL shapes, a stable namespace and Turtle examples")
    - M2 Retire Protégé 3: [#345](https://github.com/UnBBayes/unbbayes/issues/345 "MEBN-13: Replace Protege 3.2 / Jena 2.4 for PR-OWL 1 I/O") — not filed yet: Golden tests for every PR-OWL 1 example; PR-OWL 1 I/O on OWL API 5; Jena 2.4 to 5 where SPARQL still uses it

Covers: MEBN (model, SSBN, editor).

### `plugins-p5`: PR-OWL 2 text mode 1.1 + Protégé 1.3: one reader

- **Slot:** Later
- **Goal:** One PR-OWL 2 reader that runs headless and round-trips every shipped example
- **What it gives users:** Headless MEBN for MCP and CI; ~5,000 duplicate lines gone
- **Comes after (soft):** `plugins-p3`
- **Other prerequisites:** The Uber TL's design first (file formats; #344 approved as the MEBN family's main project, 2026-12-09); P1 tidy
- **Milestones:**
    - M1 One reader: [#344](https://github.com/UnBBayes/unbbayes/issues/344 "MEBN-12: Merge the two PR-OWL 2 implementations"), [#649](https://github.com/UnBBayes/unbbayes/issues/649 "PR-OWL 2 IO ignores the local pr-owl2.owl: the default file path is null while the super constructor runs"), [#262](https://github.com/UnBBayes/unbbayes/issues/262 "UnBBayes-PR-OWL2 plugin requires direct import of PR-OWL2 schema [SF bugs #199]"), [#252](https://github.com/UnBBayes/unbbayes/issues/252 "Wrong OV argument mapping when saving PR-OWL 2 ontology [SF bugs #183]"), [#250](https://github.com/UnBBayes/unbbayes/issues/250 "PR-OWL 2 plug-in is not properly handling n-ary relationship [SF bugs #180]") — not filed yet: Design note for one PR-OWL 2 reader: supported files, what changes on save, migration (for TL review); Round-trip tests: load, save and reload every shipped PR-OWL 2 example and compare the MTheory; Release PR-OWL 2 text mode 1.1 and Protégé 1.3: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts); with a migration note for the reader change

Covers: PR-OWL 2 Protégé editor, PR-OWL 2 RL, PR-OWL 2 text mode.

### `plugins-p6`: Plug-ins @ 4.5x: fault-isolated MLN, headless Noisy-MAX and MPE

- **Slot:** Later
- **Goal:** An MLN error no longer closes UnBBayes; incremental JT works or is hidden; Noisy-MAX and MPE run headless
- **What it gives users:** MLN errors are contained (test); Noisy-MAX and MPE callable headless, which MCP 1.3.0 needs
- **Comes after (soft):** `plugins-p4`
- **Other prerequisites:** core accessors for #582; TL on #582, #535; the Uber TL chooses the #327 approach; Rommel on MLN
- **Milestones:**
    - M1 Guard: not filed yet: Add a regression test for the MEBN Noisy-MAX SSBN algorithm before #327 lands; Release Plug-ins P6: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)

Covers: Incremental junction tree, LPE (MPE, edge strength), MEBN Noisy-MAX SSBN, MLN, Noisy-MAX, OOBN, PRM.

### `plugins-p4`: Plug-ins @ a later 4.4x: shipped examples, seeded sampling, SBN options, revived plug-ins

- **Slot:** Later
- **Goal:** Every shipped example opens; .net opens without a reader prompt; sampling and SBN repeat from a seed; SBN options panel works; SSMSBN, SciCast, XMLBIF 0.7 and HML build, pass their tests and ship
- **What it gives users:** Examples open (test), no reader prompt on .net (#531), repeatable sampling and SBN runs from a seed; four plug-ins that never shipped (SSMSBN, SciCast, XMLBIF 0.7, HML) build and load
- **Comes after (soft):** `plugins-p3`
- **Other prerequisites:** #865 merged; TL on #531, #562; core for #523, #563; MSBN plug-in (SSMSBN needs it)
- **Milestones:**
    - M2 Revive SSMSBN: [#352](https://github.com/UnBBayes/unbbayes/issues/352 "MEBN-20: SSMSBN: key sections by MFrag instance, not MFrag name") — not filed yet: Fix SSMSBN packaging: dist.xml copies the real plug-in folder so the ZIP has plugin.xml; add it to the release table and the plug-in load check (#916), with a test that runs SSBN through SSMSBN on a shipped MEBN example

Covers: Example plug-ins and shared plug-in sweeps, HML (MEBN learning), LPE (MPE, edge strength), MLN, MSBN, Metaphor, OOBN, PRM, SBN (subjective BNs), SSMSBN, Sampling (Monte Carlo, likelihood weighting, Gibbs), SciCast question generator, UMP-ST (pomcPlugin), UnBMiner, XMLBIF 0.7.

### `plugins-p10`: UMP-ST 1.2: one UMP-ST plug-in with PR-OWL 2 generation (#371)

- **Slot:** Later
- **Goal:** pomcPlugin generates a PR-OWL 2 MTheory from a UMP-ST model (FileBuildPROWL2 and the mapping it belongs to, plus ThirdCriterionOfSelection, ported from generationOfPOPlugin); generationOfPOPlugin removed
- **What it gives users:** UMP-ST goes from requirements to a PR-OWL 2 MTheory that loads and compiles, checked by a test on a shipped example; one UMP-ST module and artifact id instead of two
- **Comes after (soft):** `plugins-p5`
- **Other prerequisites:** P2 (#555, #570: pomcPlugin texts and dark theme; the ported panels join the same bundles); P4 (#559: UMP-ST examples open; the generation test uses one); P5 (#344: one PR-OWL 2 reader; generation saves through it instead of the Protégé-era OWLAPICompatiblePROWL2IO that generationOfPOPlugin's MappingController imports); the Uber TL on the generated PR-OWL 2 output (file format, TL trigger 1)
- **Milestones:**
    - M1 Build check and diff (first task): not filed yet: Check that generationOfPOPlugin builds on main (pinned core 4.22.19-SNAPSHOT, Protégé 1.2.7-SNAPSHOT, MEBN 1.19.15-SNAPSHOT, then the current core) and diff it against pomcPlugin file by file
    - M4 Remove generationOfPOPlugin: not filed yet: Remove modules/unbbayes.pomc/generationOfPOPlugin after the port, leaving one artifact id unbbayes.model.umpst

Covers: UMP-ST (pomcPlugin), UMP-ST generationOfPOPlugin fork.

### `plugins-p11`: MarkovEngine 1.7: split engine, lossless state export, first published jar

- **Slot:** Later
- **Goal:** MarkovEngineImpl split behind an unchanged interface (#380), state export that keeps dependencies between a node's parents (#842), the brute-force engine agreeing again (#162), and the first MarkovEngine jar published
- **What it gives users:** A readable, tested prediction-market engine: same results before and after the split (golden test); export/import round trip within 0.0005 on random networks; MarkovEngine ships as a versioned jar for the first time
- **Other prerequisites:** P1 (#882 flake fixed, OptimizerUtils tests in nightly, modules job blocking); P6 (#582 and its core accessors: MarkovEngine uses the incremental JT API); core #880 and #926 settled (both change MarkovEngine test numbers); TL: #842 changes the export format SciCast states use (TL trigger 1, design note first); TL review of the #380 split
- **Milestones:**
    - M1 Baseline: not filed yet: Golden-output test: record MarkovEngine's probabilities, assets and exported states on the test networks before the #380 split; Contract test: MarkovEngine's calls into the incremental junction tree API, run before and after P6's core accessors (#582)
    - M2 Split MarkovEngineImpl: [#380](https://github.com/UnBBayes/unbbayes/issues/380 "LEARN-24: MarkovEngine: split MarkovEngineImpl")
    - M3 Lossless state export: [#842](https://github.com/UnBBayes/unbbayes/issues/842 "MarkovEngine: exportState loses dependencies between a node's parents") — not filed yet: Design note for #842: export format that keeps dependencies between a node's parents, and what happens to old exported states
    - M4 Engines agree, release: [#162](https://github.com/UnBBayes/unbbayes/issues/162 "MarkovEngine: the non-interactive tests of MarkovEngineBruteForceTest all fail") — not filed yet: Release MarkovEngine 1.7: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts); the first published MarkovEngine jar, with its RELEASE.txt

Covers: MarkovEngine.
