<!-- Generated from the strategy files by the PM (2026-12-12). Edit the strategy, not this page. -->


# Plug-ins (sampling, OOBN, PRM, MLN, ...)

**Owner:** Plug-ins team.

The plug-ins share releases (P1, P2, ...), so each release below lists every plug-in it covers.

| Plug-in | State | Who it is for |
|---|---|---|
| XMLBIF 0.7 | maintain | Modellers who write CPTs as Conditional Probability Scripts (CPS) and store them in XMLBIF 0.7. |
| MLN old (mln.old) | paused | Nobody today. |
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

Covers: Example plug-ins and shared plug-in sweeps, MarkovEngine, OptimizerUtils, PRM.ru, Sampling (Monte Carlo, likelihood weighting, Gibbs).

### `plugins-p2`: Plug-ins @ a later 4.4x: EN/PT and dark-theme UI

- **Slot:** Next
- **Goal:** Every shipped plug-in GUI has complete EN/PT bundles and renders with theme colours in the dark theme
- **What it gives users:** Key-parity and light-colour checks pass for every shipped plug-in; tutorials show regenerated light/dark EN/PT screenshots
- **Comes after (soft):** `plugins-p1`
- **Other prerequisites:** core extension-point parameter for PR #645; Japanese reviewer for #520 (Shou); designer for screenshots
- **Milestones:**
    - Maven Central: plug-ins published (split per plug-in at activation): [#1481](https://github.com/UnBBayes/unbbayes/issues/1481 "Maven Central: publish the plug-ins (tracking; split per plug-in at plugins-p2 activation)"), [#1478](https://github.com/UnBBayes/unbbayes/issues/1478 "Maven Central: datamining third-party jars (licence check, republish or replace)"), [#1480](https://github.com/UnBBayes/unbbayes/issues/1480 "Maven Central: MLN Tuffy jars (licence check, republish or replace)")
    - M1 Portuguese: not filed yet: PR-OWL 2 Protégé plug-in: Portuguese texts for its own dialogs and menus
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

Covers: Example plug-ins and shared plug-in sweeps, LPE (MPE, edge strength), MLN, MSBN, Metaphor, Noisy-MAX, OOBN, OOBN Japanese resources, PRM, SBN (subjective BNs), Sampling (Monte Carlo, likelihood weighting, Gibbs), UnBMiner.

### `plugins-p4`: Plug-ins @ a later 4.4x: shipped examples, seeded sampling, SBN options, revived plug-ins

- **Slot:** Later
- **Goal:** Every shipped example opens; .net opens without a reader prompt; sampling and SBN repeat from a seed; SBN options panel works; SSMSBN, SciCast, XMLBIF 0.7 and HML build, pass their tests and ship
- **What it gives users:** Examples open (test), no reader prompt on .net (#531), repeatable sampling and SBN runs from a seed; four plug-ins that never shipped (SSMSBN, SciCast, XMLBIF 0.7, HML) build and load
- **Comes after (soft):** `plugins-p2`
- **Other prerequisites:** #865 merged; TL on #531, #562; core for #523, #563; MSBN plug-in (SSMSBN needs it)
- **Milestones:**
    - M2 Revive SSMSBN: not filed yet: Fix SSMSBN packaging: dist.xml copies the real plug-in folder so the ZIP has plugin.xml; add it to the release table and the plug-in load check (#916), with a test that runs SSBN through SSMSBN on a shipped MEBN example
    - M3 Revive HML: not filed yet: Make HML build from source: start from pcyoung75/GMU_HMLP (Apache-2.0); audit the two decompiled files (BNStructureLearning, RDB/Bin) and replace or licence-check the Tetrad (GPL) imports in 14 files, then build against the restored PROGNOS plug-ins, add it to the modules aggregator, and test that the plug-in loads and runs on a small sample
    - M5 Revive SciCast: not filed yet: Make the SciCast generator build against the current PR-OWL 2 Protégé plug-in and run against a local sample question set (files in the module) instead of the defunct Tuuyi server; test that it generates the expected questions from the sample
    - M1 Example: not filed yet: Release Plug-ins P4: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)
    - M4 Restore PROGNOS, revive XMLBIF 0.7: [#317](https://github.com/UnBBayes/unbbayes/issues/317 "PLUG-05: Give unbbayes.io.xmlbif.version7 its own plug-in id"), [#278](https://github.com/UnBBayes/unbbayes/issues/278 "Create XMLBIF 0.7 for Conditional Probability Script [SF feature-requests #75]") (closed) — not filed yet: Restore the PROGNOS plug-in sources that XMLBIF 0.7 and HML need (at least CPS/cps2 for prognos.unbbayesplugin.cps, and the continuous plug-in if HML needs it) from svn.code.sf.net/p/prognos/code/trunk (r477) into the repository, after checking their licence; record the SVN revision imported; Add XMLBIF 0.7 to the modules aggregator, build it against the restored CPS plug-in, and test that it reads and writes a CPS-scripted example network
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

Covers: Example plug-ins and shared plug-in sweeps, LPE (MPE, edge strength), MLN, MSBN, Metaphor, OOBN, PRM, SBN (subjective BNs), Sampling (Monte Carlo, likelihood weighting, Gibbs), UnBMiner, XMLBIF 0.7.

### `plugins-p6`: Plug-ins @ 4.5x: fault-isolated MLN, headless Noisy-MAX and MPE

- **Slot:** Later
- **Goal:** An MLN error no longer closes UnBBayes; incremental JT works or is hidden; Noisy-MAX and MPE run headless
- **What it gives users:** MLN errors are contained (test); Noisy-MAX and MPE callable headless, which MCP 1.3.0 needs
- **Comes after (soft):** `plugins-p4`
- **Other prerequisites:** core accessors for #582; TL on #582, #535; the Uber TL chooses the #327 approach; Rommel on MLN
- **Milestones:**
    - M1 mpe/map/lpe actions: [#1003](https://github.com/UnBBayes/unbbayes/issues/1003 "Action layer: mpe, map and lpe actions from the LPE plug-in, through a core ActionProvider extension point")
    - M1 Headless-safe: [#327](https://github.com/UnBBayes/unbbayes/issues/327 "PLUG-16: NoisyMax ICI factorization: make it safe for non-GUI callers")
    - M1 Revive or hide: [#582](https://github.com/UnBBayes/unbbayes/issues/582 "Incremental junction tree never reuses the junction tree in the editor (IllegalAccessError across the plug-in class loader)") — not filed yet: Core: public accessors the incremental junction tree needs across the plug-in class loader
    - M1 Frame bugs: [#209](https://github.com/UnBBayes/unbbayes/issues/209 "OOBN nodes disappearing [SF bugs #82]"), [#208](https://github.com/UnBBayes/unbbayes/issues/208 "Duplicated nodes inside OOBN instance node [SF bugs #81]"), [#207](https://github.com/UnBBayes/unbbayes/issues/207 "Node popup menu item not working [SF bugs #80]")
    - M1 Defaults: [#535](https://github.com/UnBBayes/unbbayes/issues/535 "PRM: an object whose parents are unknown gets the CPT's first column, and impossible evidence gives all-zero probabilities silently")
    - M1 Out of process: [#654](https://github.com/UnBBayes/unbbayes/issues/654 "MLN: any Tuffy error closes UnBBayes (Tuffy calls System.exit)"), [#663](https://github.com/UnBBayes/unbbayes/issues/663 "MLN: Tuffy's answers on the smoke example are rough: marginals off by up to 0.11, MAP misses Bob in 1 run of 8, no seed") — not filed yet: Run MLN inference tests in CI with a PostgreSQL service container

Covers: Incremental junction tree, LPE (MPE, edge strength), MLN, Noisy-MAX, OOBN, PRM.

### `plugins-p11`: MarkovEngine 1.7: split engine, lossless state export, first published jar

- **Slot:** Later
- **Goal:** MarkovEngineImpl split behind an unchanged interface (#380), state export that keeps dependencies between a node's parents (#842), the brute-force engine agreeing again (#162), and the first MarkovEngine jar published
- **What it gives users:** A readable, tested prediction-market engine: same results before and after the split (golden test); export/import round trip within 0.0005 on random networks; MarkovEngine ships as a versioned jar for the first time
- **Comes after (soft):** `plugins-p6`
- **Other prerequisites:** P1 (#882 flake fixed, OptimizerUtils tests in nightly, modules job blocking); P6 (#582 and its core accessors: MarkovEngine uses the incremental JT API); core #880 and #926 settled (both change MarkovEngine test numbers); TL: #842 changes the export format SciCast states use (TL trigger 1, design note first); TL review of the #380 split
- **Milestones:**
    - M1 Baseline: not filed yet: Golden-output test: record MarkovEngine's probabilities, assets and exported states on the test networks before the #380 split; Contract test: MarkovEngine's calls into the incremental junction tree API, run before and after P6's core accessors (#582)
    - M2 Split MarkovEngineImpl: [#380](https://github.com/UnBBayes/unbbayes/issues/380 "LEARN-24: MarkovEngine: split MarkovEngineImpl")
    - M3 Lossless state export: [#842](https://github.com/UnBBayes/unbbayes/issues/842 "MarkovEngine: exportState loses dependencies between a node's parents") — not filed yet: Design note for #842: export format that keeps dependencies between a node's parents, and what happens to old exported states
    - M4 Engines agree, release: [#162](https://github.com/UnBBayes/unbbayes/issues/162 "MarkovEngine: the non-interactive tests of MarkovEngineBruteForceTest all fail") — not filed yet: Release MarkovEngine 1.7: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts); the first published MarkovEngine jar, with its RELEASE.txt

Covers: MarkovEngine.
