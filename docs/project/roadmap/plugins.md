<!-- Generated from the strategy files by the PM (2026-12-12). Edit the strategy, not this page. -->


# Plug-ins (MEBN, PR-OWL, sampling, OOBN, ...)

**Owner:** Plug-ins team.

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
    - M1 Tidy: [#355](https://github.com/UnBBayes/unbbayes/issues/355 "MEBN-23: Remove stale plug-in descriptor copies from dependent modules") (closed)
    - M1 Tidy: [#216](https://github.com/UnBBayes/unbbayes/issues/216 "Uneeded lib in folder mvn_lib -unbbayes.gui.mebn.ontology.pr [SF bugs #99]") (closed), [#709](https://github.com/UnBBayes/unbbayes/issues/709 "Protégé plug-in examples: remove leftovers, say which file to open") (closed)
    - M1 Flake: [#887](https://github.com/UnBBayes/unbbayes/issues/887 "Failing test: SSIDGeneratorWindowTest.decisionBoxFitsItsNameAndTheViewShowsIt (medg) in CI") (closed)
    - M1 Speed-up: [#839](https://github.com/UnBBayes/unbbayes/issues/839 "Likelihood weighting: precompute parents instead of looking them up by name per sample (11–55× on one core)") (closed) — not filed yet: Benchmark test: Monte Carlo, likelihood weighting and Gibbs time on the tutorial network, before and after #865, recorded in CI
    - M2 PRM.ru security: [#321](https://github.com/UnBBayes/unbbayes/issues/321 "PLUG-09: PRM.ru: use SQL parameters instead of string-built queries") (closed), [#322](https://github.com/UnBBayes/unbbayes/issues/322 "PLUG-11: PRM.ru: replace old dependencies with known CVEs and empty the default JDBC URL") (closed) — not filed yet: Run PRM.ru tests on an embedded database in CI instead of the MySQL 5.7 service
    - M1 Flake: [#882](https://github.com/UnBBayes/unbbayes/issues/882 "Flaky test: MarkovEngineTest.testGetLinkStrengthComplexityAll compares millisecond timings") (closed), [#1251](https://github.com/UnBBayes/unbbayes/issues/1251 "MarkovEngineTest.testUnderflows flakes on main") (closed)
    - M1 CI time: not filed yet: Move OptimizerUtils tests (13 of the 17 minutes) from the modules job to a nightly run; MarkovEngine's tests stay in modules
    - M1 Honest versions and tidy: not filed yet: Delete the committed .class files in ProbabilisticNodePluginStub; Release test: fail when a plug-in's files changed since its last release tag without a RELEASE.txt row and version bump; Count merged plug-in fixes in RELEASE.txt and bump versions: #776 (PR-OWL 2 text mode, OOBN), #821 (LPE), #646 (SBN), #372 (UMP-ST); add PRM's missing RELEASE.txt; Release Plug-ins P1: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)

Covers: Example plug-ins and shared plug-in sweeps, MEBN (model, SSBN, editor), MEDG (decision graphs on MEBN), MarkovEngine, OptimizerUtils, PR-OWL 2 Protégé editor, PRM.ru, Sampling (Monte Carlo, likelihood weighting, Gibbs).

### `plugins-p2`: Plug-ins @ a later 4.4x: EN/PT and dark-theme UI

- **Slot:** Next
- **Goal:** Every shipped plug-in GUI has complete EN/PT bundles and renders with theme colours in the dark theme
- **What it gives users:** Key-parity and light-colour checks pass for every shipped plug-in; tutorials show regenerated light/dark EN/PT screenshots
- **Comes after (soft):** `plugins-p1`
- **Other prerequisites:** core extension-point parameter for PR #645; Japanese reviewer for #520 (Shou); designer for screenshots
- **Milestones:**
    - M1 Portuguese and dark theme: [#574](https://github.com/UnBBayes/unbbayes/issues/574 "MEBN editor in Portuguese: 'Base de conhecimento carregado', 'Ready' and 'Query' untranslated"), [#234](https://github.com/UnBBayes/unbbayes/issues/234 "Come up with better name to KB [SF bugs #134]"), [#573](https://github.com/UnBBayes/unbbayes/issues/573 "MEBN editor: unreadable text in the dark theme (description box, counts, query labels, options)"), [#667](https://github.com/UnBBayes/unbbayes/issues/667 "MEBN warning dialog: white button bar in the dark theme, Close/Fechar unreadable"), [#666](https://github.com/UnBBayes/unbbayes/issues/666 "MEBN Options: SSBN algorithms in a random order, in one row that cuts their names")
    - Maven Central: plug-ins published (split per plug-in at activation): [#1481](https://github.com/UnBBayes/unbbayes/issues/1481 "Maven Central: publish the plug-ins (tracking; split per plug-in at plugins-p2 activation)"), [#1478](https://github.com/UnBBayes/unbbayes/issues/1478 "Maven Central: datamining third-party jars (licence check, republish or replace)"), [#1479](https://github.com/UnBBayes/unbbayes/issues/1479 "Maven Central: MEBN third-party jars (licence check, republish or replace)"), [#1480](https://github.com/UnBBayes/unbbayes/issues/1480 "Maven Central: MLN Tuffy jars (licence check, republish or replace)")
    - M1 Portuguese: [#602](https://github.com/UnBBayes/unbbayes/issues/602 "PR-OWL 2 text mode: reader, knowledge-base options and tabs not translated (Portuguese)")
    - M1 Portuguese: not filed yet: PR-OWL 2 Protégé plug-in: Portuguese texts for its own dialogs and menus
    - M1 Portuguese and dark theme: [#555](https://github.com/UnBBayes/unbbayes/issues/555 "UMP-ST is in English in every language, with typos (hyphotesis, successfull, a entity)"), [#570](https://github.com/UnBBayes/unbbayes/issues/570 "UMP-ST dark theme: traceability tables white with grey text; entity form titled Goals Details")
    - M1 Portuguese: [#552](https://github.com/UnBBayes/unbbayes/issues/552 "Sampling plug-ins: untranslated names, algorithm order that changes, rough Sampling window")
    - M1 Portuguese: [#534](https://github.com/UnBBayes/unbbayes/issues/534 "LPE plug-in: algorithm names, option panel and status text not translated") (closed)
    - M1 Portuguese: [#554](https://github.com/UnBBayes/unbbayes/issues/554 "Noisy-MAX plug-in: tab names, panel texts and distribution names not translated") (closed) — not filed yet: Core: declare the extension-point parameter PR #645 needs
    - M1 Dark theme: [#540](https://github.com/UnBBayes/unbbayes/issues/540 "Metaphor reports are unreadable in the dark theme: light-yellow text areas with light text")
    - M1 Dark theme: [#538](https://github.com/UnBBayes/unbbayes/issues/538 "OOBN: node names invisible in the dark theme")
    - M1 Missing texts: [#520](https://github.com/UnBBayes/unbbayes/issues/520 "OOBN Japanese resources: four texts missing, shown in English")
    - M1 Portuguese: [#514](https://github.com/UnBBayes/unbbayes/issues/514 "MSBN: Shift Attention? and Compilation error are always in English")
    - M1 Portuguese: [#560](https://github.com/UnBBayes/unbbayes/issues/560 "PRM and PRM - RU windows are in English in every language")
    - M1 Portuguese: [#512](https://github.com/UnBBayes/unbbayes/issues/512 "MLN window: not translated, typos (Evidency) and unclear labels (tree2)")
    - M1 Portuguese: not filed yet: SBN plug-in: move GUI texts to EN/PT resource bundles
    - M1 Texts: [#517](https://github.com/UnBBayes/unbbayes/issues/517 "UnBMiner texts: 'Instances InitializePreprocessors', hard-coded English/Portuguese menu items and titles")
    - M1 Shared checks: not filed yet: Key-parity test: every key of each plug-in's English bundle exists in _pt and _ja; Check that fails on hard-coded light colours in plug-in GUI code; Re-shoot light and dark EN/PT screenshots for every plug-in tutorial the sweep touched; Release Plug-ins P2: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)

Covers: Example plug-ins and shared plug-in sweeps, LPE (MPE, edge strength), MEBN (model, SSBN, editor), MLN, MSBN, Metaphor, Noisy-MAX, OOBN, OOBN Japanese resources, PR-OWL 2 Protégé editor, PR-OWL 2 text mode, PRM, SBN (subjective BNs), Sampling (Monte Carlo, likelihood weighting, Gibbs), UMP-ST (pomcPlugin), UnBMiner.

### `plugins-p3`: MEBN 1.21: editor fixes and entity-named SSBN nodes

- **Slot:** Later
- **Goal:** SSBN node names match entity names (#558) and the filed MEBN editor bugs are fixed, each with a test or scripted scenario
- **What it gives users:** The query API finds SSBN nodes by entity name (#558); editor bugs on the tutorial paths fixed
- **Comes after (soft):** `plugins-p12`
- **Other prerequisites:** P2 on the same screens
- **Milestones:**
    - M1 Editor fixes: [#558](https://github.com/UnBBayes/unbbayes/issues/558 "MEBN: SSBN node names mix the case of entity names (HarmPotential__st3_T0 next to StarshipClass__ST3)"), [#235](https://github.com/UnBBayes/unbbayes/issues/235 "Warn user if the name of a MTheory is too long [SF bugs #135]"), [#295](https://github.com/UnBBayes/unbbayes/issues/295 "Option Save SSBN Generation Log [SF feature-requests #124]"), [#251](https://github.com/UnBBayes/unbbayes/issues/251 "Tree of object entities in GUI should automatically select newly created entity. [SF bugs #181]"), [#286](https://github.com/UnBBayes/unbbayes/issues/286 "Implement zoom to MTheory view [SF feature-requests #100]"), [#259](https://github.com/UnBBayes/unbbayes/issues/259 "MEBN save does not work [SF bugs #194]"), [#210](https://github.com/UnBBayes/unbbayes/issues/210 "Blank error when editing context node formula [SF bugs #86]"), [#199](https://github.com/UnBBayes/unbbayes/issues/199 "Can not edit MTheory name [SF bugs #44]")
    - M2 Ship: not filed yet: Release MEBN 1.21: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts); RELEASE row, re-shot editor screenshots (EN/PT, light/dark)
    - M1 Docs: not filed yet: Update the MEDG tutorial 'Known issues' after #558

Covers: MEBN (model, SSBN, editor), MEDG (decision graphs on MEBN).

### `plugins-p12`: PR-OWL: Protégé 3 retired and PR-OWL modernised (SHACL, Turtle, namespace)

- **Slot:** Later, approved 2026-12-12
- **Goal:** Every shipped PR-OWL 1 example round-trips (golden tests on today's stack first), then loads and saves identically through OWL API 5 with Jena 2.4 moved to 5 where SPARQL still uses it, and the Protégé 3.2 / Jena 2.4 / Xerces 2.8.1 jars are removed (#345); SHACL shapes validate every PR-OWL 2 example, with a stable namespace and Turtle examples in the docs (#1328)
- **What it gives users:** PR-OWL checkable in today's ontology tools; one ontology stack; the 2006 jars gone (one JDK 25 blocker removed)
- **Comes after (soft):** `plugins-p2`
- **Other prerequisites:** golden tests on examples/mebn (M1, run on today's stack before any library swap)
- **Milestones:**
    - M1 PR-OWL 1 golden tests: not filed yet: PR-OWL 1 round-trip test set: load, save and reload every shipped PR-OWL 1 example and compare the MTheory, passing on today's Protégé 3.2 / Jena 2.4 stack as the baseline
    - M2 PR-OWL 1 on OWL API 5; Protégé 3 retired: [#345](https://github.com/UnBBayes/unbbayes/issues/345 "MEBN-13: Replace Protege 3.2 / Jena 2.4 for PR-OWL 1 I/O") — not filed yet: PR-OWL 1 I/O on OWL API 5; Jena 2.4 to 5 where SPARQL still uses it; Release the MEBN and PR-OWL plug-ins with the new I/O (version, changelog, ZIPs; follow the release workflow)
    - M3 PR-OWL 2 vocabulary: SHACL, namespace, Turtle: [#1328](https://github.com/UnBBayes/unbbayes/issues/1328 "PR-OWL 2: SHACL shapes, a stable namespace and Turtle examples")

Covers: MEBN (model, SSBN, editor).

### `plugins-p7`: MEBN 1.x: queries for scripts and agents (UBF / PR-OWL 1)

- **Slot:** Later, approved 2026-12-09
- **Goal:** An MCP client adds findings to a UBF or PR-OWL 1 MEBN model, queries it and gets the desktop's posteriors and SSBN warnings as JSON; a timed quick start measures the path before and after
- **What it gives users:** First-order (MEBN) queries for any MCP client, checked on an evaluation set, without waiting for the PR-OWL 2 reader (P5); MEBNQueryService already runs headless on UBF models
- **Comes after (soft):** `plugins-p6`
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

### `plugins-p5`: PR-OWL 2 text mode 1.1 + Protégé 1.3: one reader

- **Slot:** Later
- **Goal:** One PR-OWL 2 reader that runs headless and round-trips every shipped example
- **What it gives users:** Headless MEBN for MCP and CI; ~5,000 duplicate lines gone
- **Comes after (soft):** `plugins-p4`
- **Other prerequisites:** The Uber TL's design first (file formats; #344 approved as the MEBN family's main project, 2026-12-09); P1 tidy
- **Milestones:**
    - M1 One reader: [#344](https://github.com/UnBBayes/unbbayes/issues/344 "MEBN-12: Merge the two PR-OWL 2 implementations"), [#649](https://github.com/UnBBayes/unbbayes/issues/649 "PR-OWL 2 IO ignores the local pr-owl2.owl: the default file path is null while the super constructor runs"), [#262](https://github.com/UnBBayes/unbbayes/issues/262 "UnBBayes-PR-OWL2 plugin requires direct import of PR-OWL2 schema [SF bugs #199]"), [#252](https://github.com/UnBBayes/unbbayes/issues/252 "Wrong OV argument mapping when saving PR-OWL 2 ontology [SF bugs #183]"), [#250](https://github.com/UnBBayes/unbbayes/issues/250 "PR-OWL 2 plug-in is not properly handling n-ary relationship [SF bugs #180]") — not filed yet: Design note for one PR-OWL 2 reader: supported files, what changes on save, migration (for TL review); Round-trip tests: load, save and reload every shipped PR-OWL 2 example and compare the MTheory; Release PR-OWL 2 text mode 1.1 and Protégé 1.3: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts); with a migration note for the reader change
    - M1 Headless: [#650](https://github.com/UnBBayes/unbbayes/issues/650 "Headless loading of PR-OWL 2 files fails in the OWLAPI fallback (built-in RVs not found)") — not filed yet: Run the Protégé module's tests without xvfb in CI
    - M1 Tests: not filed yet: Turn PR-OWL 2 RL's main-program tests into JUnit tests that CI runs

Covers: PR-OWL 2 Protégé editor, PR-OWL 2 RL, PR-OWL 2 text mode.

### `plugins-p6`: Plug-ins @ 4.5x: fault-isolated MLN, headless Noisy-MAX and MPE

- **Slot:** Later
- **Goal:** An MLN error no longer closes UnBBayes; incremental JT works or is hidden; Noisy-MAX and MPE run headless
- **What it gives users:** MLN errors are contained (test); Noisy-MAX and MPE callable headless, which MCP 1.3.0 needs
- **Comes after (soft):** `plugins-p5`
- **Other prerequisites:** core accessors for #582; TL on #582, #535; the Uber TL chooses the #327 approach; Rommel on MLN
- **Milestones:**
    - M1 Guard: not filed yet: Add a regression test for the MEBN Noisy-MAX SSBN algorithm before #327 lands; Release Plug-ins P6: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)
    - M1 mpe/map/lpe actions: [#1003](https://github.com/UnBBayes/unbbayes/issues/1003 "Action layer: mpe, map and lpe actions from the LPE plug-in, through a core ActionProvider extension point")
    - M1 Headless-safe: [#327](https://github.com/UnBBayes/unbbayes/issues/327 "PLUG-16: NoisyMax ICI factorization: make it safe for non-GUI callers")
    - M1 Revive or hide: [#582](https://github.com/UnBBayes/unbbayes/issues/582 "Incremental junction tree never reuses the junction tree in the editor (IllegalAccessError across the plug-in class loader)") — not filed yet: Core: public accessors the incremental junction tree needs across the plug-in class loader
    - M1 Frame bugs: [#209](https://github.com/UnBBayes/unbbayes/issues/209 "OOBN nodes disappearing [SF bugs #82]"), [#208](https://github.com/UnBBayes/unbbayes/issues/208 "Duplicated nodes inside OOBN instance node [SF bugs #81]"), [#207](https://github.com/UnBBayes/unbbayes/issues/207 "Node popup menu item not working [SF bugs #80]")
    - M1 Defaults: [#535](https://github.com/UnBBayes/unbbayes/issues/535 "PRM: an object whose parents are unknown gets the CPT's first column, and impossible evidence gives all-zero probabilities silently")
    - M1 Out of process: [#654](https://github.com/UnBBayes/unbbayes/issues/654 "MLN: any Tuffy error closes UnBBayes (Tuffy calls System.exit)"), [#663](https://github.com/UnBBayes/unbbayes/issues/663 "MLN: Tuffy's answers on the smoke example are rough: marginals off by up to 0.11, MAP misses Bob in 1 run of 8, no seed") — not filed yet: Run MLN inference tests in CI with a PostgreSQL service container

Covers: Incremental junction tree, LPE (MPE, edge strength), MEBN Noisy-MAX SSBN, MLN, Noisy-MAX, OOBN, PRM.

### `plugins-p4`: Plug-ins @ a later 4.4x: shipped examples, seeded sampling, SBN options, revived plug-ins

- **Slot:** Later
- **Goal:** Every shipped example opens; .net opens without a reader prompt; sampling and SBN repeat from a seed; SBN options panel works; SSMSBN, SciCast, XMLBIF 0.7 and HML build, pass their tests and ship
- **What it gives users:** Examples open (test), no reader prompt on .net (#531), repeatable sampling and SBN runs from a seed; four plug-ins that never shipped (SSMSBN, SciCast, XMLBIF 0.7, HML) build and load
- **Comes after (soft):** `plugins-p3`
- **Other prerequisites:** #865 merged; TL on #531, #562; core for #523, #563; MSBN plug-in (SSMSBN needs it)
- **Milestones:**
    - M2 Revive SSMSBN: [#352](https://github.com/UnBBayes/unbbayes/issues/352 "MEBN-20: SSMSBN: key sections by MFrag instance, not MFrag name") — not filed yet: Fix SSMSBN packaging: dist.xml copies the real plug-in folder so the ZIP has plugin.xml; add it to the release table and the plug-in load check (#916), with a test that runs SSBN through SSMSBN on a shipped MEBN example
    - M3 Revive HML: not filed yet: Make HML build from source: start from pcyoung75/GMU_HMLP (Apache-2.0); audit the two decompiled files (BNStructureLearning, RDB/Bin) and replace or licence-check the Tetrad (GPL) imports in 14 files, then build against the restored PROGNOS plug-ins, add it to the modules aggregator, and test that the plug-in loads and runs on a small sample
    - M5 Revive SciCast: [#353](https://github.com/UnBBayes/unbbayes/issues/353 "MEBN-21: SciCast question generator: guard the combinatorial query expansion") — not filed yet: Make the SciCast generator build against the current PR-OWL 2 Protégé plug-in and run against a local sample question set (files in the module) instead of the defunct Tuuyi server; test that it generates the expected questions from the sample
    - M4 Restore PROGNOS, revive XMLBIF 0.7: [#157](https://github.com/UnBBayes/unbbayes/issues/157 "xmlbif.version7 and hmlp depend on PROGNOS plug-ins that are not in the repository"), [#317](https://github.com/UnBBayes/unbbayes/issues/317 "PLUG-05: Give unbbayes.io.xmlbif.version7 its own plug-in id"), [#278](https://github.com/UnBBayes/unbbayes/issues/278 "Create XMLBIF 0.7 for Conditional Probability Script [SF feature-requests #75]") (closed) — not filed yet: Restore the PROGNOS plug-in sources that XMLBIF 0.7 and HML need (at least CPS/cps2 for prognos.unbbayesplugin.cps, and the continuous plug-in if HML needs it) from svn.code.sf.net/p/prognos/code/trunk (r477) into the repository, after checking their licence; record the SVN revision imported; Add XMLBIF 0.7 to the modules aggregator, build it against the restored CPS plug-in, and test that it reads and writes a CPS-scripted example network
    - M1 Example: [#559](https://github.com/UnBBayes/unbbayes/issues/559 "UMP-ST: no example project opens; the ZIP ships no examples") — not filed yet: Release Plug-ins P4: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)
    - M1 Seed and decisions: [#551](https://github.com/UnBBayes/unbbayes/issues/551 "Sampling plug-ins: a seed option in the GUI, so runs can be repeated"), [#218](https://github.com/UnBBayes/unbbayes/issues/218 "Decision nodes makes sampling to fail [SF bugs #101]") — not filed yet: Update the sampling tutorial (EN/PT) for the seed option and the #865 speeds
    - M1 Reader prompt: [#531](https://github.com/UnBBayes/unbbayes/issues/531 "LPE plug-in: opening any .net file asks which of two readers to use (ValueTree alpha)")
    - M1 Examples: [#541](https://github.com/UnBBayes/unbbayes/issues/541 "Metaphor example networks: Cardio7Final4 names three diagnoses' yes state Estado 0; HumanIdentification_eng shows no findings in AFIN")
    - M1 Instance nodes: [#205](https://github.com/UnBBayes/unbbayes/issues/205 "Problem moving OOBN instance node [SF bugs #78]")
    - M1 Output and edge case: [#515](https://github.com/UnBBayes/unbbayes/issues/515 "MSBN and OOBN print debugging lines on standard output"), [#201](https://github.com/UnBBayes/unbbayes/issues/201 "Error compiling a MSBN with 1 section [SF bugs #61]")
    - M1 Layout and keys: [#536](https://github.com/UnBBayes/unbbayes/issues/536 "PRM: the compiled network places its nodes at random"), [#214](https://github.com/UnBBayes/unbbayes/issues/214 "FKs of PRMs loaded from file are not displayed correctly [SF bugs #97]")
    - M1 Paths: [#509](https://github.com/UnBBayes/unbbayes/issues/509 "MLN: the window can't find parameters.txt unless UnBBayes is started from its own folder")
    - M1 Options and display: [#296](https://github.com/UnBBayes/unbbayes/issues/296 "Develop GUI option panel for IterativeJunctionTreeSBNAlgorithm [SF feature-requests #127]"), [#562](https://github.com/UnBBayes/unbbayes/issues/562 "SBN: after Compile, every node shows 0 % uncertainty until evidence is propagated") — not filed yet: Update the SBN tutorial (EN/PT) for the option panel and seed
    - M1 Dialogs and saving: [#519](https://github.com/UnBBayes/unbbayes/issues/519 "UnBMiner Attribute Type Chooser too narrow: cut labels, 'nomi...' types, last column hidden"), [#523](https://github.com/UnBBayes/unbbayes/issues/523 "UnBMiner Help buttons open the algorithms reference, which has nothing on UnBMiner; point them at the data-mining page"), [#217](https://github.com/UnBBayes/unbbayes/issues/217 "UnBMiner not saving naive bayes [SF bugs #100]"), [#219](https://github.com/UnBBayes/unbbayes/issues/219 "ID3 and C4.5 fails on UnBMiner when using data from samplers [SF bugs #102]")
    - M1 Examples open: not filed yet: Test that every example shipped in a plug-in ZIP opens

Covers: Example plug-ins and shared plug-in sweeps, HML (MEBN learning), LPE (MPE, edge strength), MLN, MSBN, Metaphor, OOBN, PRM, SBN (subjective BNs), SSMSBN, Sampling (Monte Carlo, likelihood weighting, Gibbs), SciCast question generator, UMP-ST (pomcPlugin), UnBMiner, XMLBIF 0.7.

### `plugins-p10`: UMP-ST 1.2: one UMP-ST plug-in with PR-OWL 2 generation (#371)

- **Slot:** Later
- **Goal:** pomcPlugin generates a PR-OWL 2 MTheory from a UMP-ST model (FileBuildPROWL2 and the mapping it belongs to, plus ThirdCriterionOfSelection, ported from generationOfPOPlugin); generationOfPOPlugin removed
- **What it gives users:** UMP-ST goes from requirements to a PR-OWL 2 MTheory that loads and compiles, checked by a test on a shipped example; one UMP-ST module and artifact id instead of two
- **Comes after (soft):** `plugins-p9`
- **Other prerequisites:** P2 (#555, #570: pomcPlugin texts and dark theme; the ported panels join the same bundles); P4 (#559: UMP-ST examples open; the generation test uses one); P5 (#344: one PR-OWL 2 reader; generation saves through it instead of the Protégé-era OWLAPICompatiblePROWL2IO that generationOfPOPlugin's MappingController imports); the Uber TL on the generated PR-OWL 2 output (file format, TL trigger 1)
- **Milestones:**
    - M1 Build check and diff (first task): not filed yet: Check that generationOfPOPlugin builds on main (pinned core 4.22.19-SNAPSHOT, Protégé 1.2.7-SNAPSHOT, MEBN 1.19.15-SNAPSHOT, then the current core) and diff it against pomcPlugin file by file
    - M4 Remove generationOfPOPlugin: not filed yet: Remove modules/unbbayes.pomc/generationOfPOPlugin after the port, leaving one artifact id unbbayes.model.umpst
    - M2 Port PR-OWL 2 generation and the third criterion: [#371](https://github.com/UnBBayes/unbbayes/issues/371 "LEARN-15: Merge the two UMP-ST forks or give them distinct ids")
    - M3 Tests and translated windows: not filed yet: Generation test: map a shipped UMP-ST example to an MTheory, save it as PR-OWL 2, reload it with the same MFrags and nodes and compile an SSBN; Test ThirdCriterionOfSelection: undefined nodes are mapped to resident or input nodes; EN/PT bundle keys and theme colours for the ported windows (ThirdCriterionPanel and the mapping panels)
    - M5 Release: not filed yet: Release UMP-ST 1.2: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts); RELEASE row naming the removed generationOfPOPlugin

Covers: UMP-ST (pomcPlugin), UMP-ST generationOfPOPlugin fork.

### `plugins-p11`: MarkovEngine 1.7: split engine, lossless state export, first published jar

- **Slot:** Later
- **Goal:** MarkovEngineImpl split behind an unchanged interface (#380), state export that keeps dependencies between a node's parents (#842), the brute-force engine agreeing again (#162), and the first MarkovEngine jar published
- **What it gives users:** A readable, tested prediction-market engine: same results before and after the split (golden test); export/import round trip within 0.0005 on random networks; MarkovEngine ships as a versioned jar for the first time
- **Comes after (soft):** `plugins-p10`
- **Other prerequisites:** P1 (#882 flake fixed, OptimizerUtils tests in nightly, modules job blocking); P6 (#582 and its core accessors: MarkovEngine uses the incremental JT API); core #880 and #926 settled (both change MarkovEngine test numbers); TL: #842 changes the export format SciCast states use (TL trigger 1, design note first); TL review of the #380 split
- **Milestones:**
    - M1 Baseline: not filed yet: Golden-output test: record MarkovEngine's probabilities, assets and exported states on the test networks before the #380 split; Contract test: MarkovEngine's calls into the incremental junction tree API, run before and after P6's core accessors (#582)
    - M2 Split MarkovEngineImpl: [#380](https://github.com/UnBBayes/unbbayes/issues/380 "LEARN-24: MarkovEngine: split MarkovEngineImpl")
    - M3 Lossless state export: [#842](https://github.com/UnBBayes/unbbayes/issues/842 "MarkovEngine: exportState loses dependencies between a node's parents") — not filed yet: Design note for #842: export format that keeps dependencies between a node's parents, and what happens to old exported states
    - M4 Engines agree, release: [#162](https://github.com/UnBBayes/unbbayes/issues/162 "MarkovEngine: the non-interactive tests of MarkovEngineBruteForceTest all fail") — not filed yet: Release MarkovEngine 1.7: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts); the first published MarkovEngine jar, with its RELEASE.txt

Covers: MarkovEngine.
