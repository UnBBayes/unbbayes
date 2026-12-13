<!-- Generated from the strategy files by the PM (2026-12-12). Edit the strategy, not this page. -->


# Core library and desktop

**Owner:** Core team.

**Who it is for.** Students, teachers and analysts who build Bayesian networks in a free GUI, plug-in authors, and the web, MCP and Assistant front ends that get their numbers from core. (Audience only; phases and goals are feature-based since 2026-12-09.)

**Where it stands.** 4.38.64 is stable; the XXE fix and ~15 file and inference fixes are merged but unreleased, and 11 approved core PRs wait for merge, rebase or TL verdicts. Main is green with 1,389 tests; debt is Debug.println, log4j 1.2, static buffers and Swing types in the model.

**What makes it different.** Exact inference with 20 years of use in a free desktop GUI, exposing the same validated, undoable actions to the GUI and to LLM agents, and the base of MEBN/PR-OWL.

## Releases

### `core-4.4x-stable-cut`: 4.48.85: XXE-safe stable build with the Desktop next fixes

- **Slot:** Now, approved 2026-12-09
- **Goal:** A stable build that loads XMLBIF with no external entity resolved (#752) and opens every example network, with the ~15 merged file and inference fixes
- **What it gives users:** XXE-safe XMLBIF loading and the merged file and inference fixes in a stable build, checked by a release test over examples/
- **Other prerequisites:** #1000; plug-in re-check (#916 procedure); Rommel's go on the RC (gate:rommel)
- **Milestones:**
    - M1 Numbers and notes: [#1000](https://github.com/UnBBayes/unbbayes/issues/1000 "Count the core fixes since 4.38.64 in the next release number") (closed), [#1026](https://github.com/UnBBayes/unbbayes/issues/1026 "Docs: what influence diagrams show before a decision is entered, EN/PT (interim answer to #627)") (closed)
    - M2 RC, re-check, publish: [#752](https://github.com/UnBBayes/unbbayes/issues/752 "XMLBIF readers resolve external XML entities (XXE)") (closed), [#1027](https://github.com/UnBBayes/unbbayes/issues/1027 "Release: 4.4x stable: RC from main, plug-in re-check, notes and what's new EN/PT, publish") (closed), [#1028](https://github.com/UnBBayes/unbbayes/issues/1028 "Test: load every network in examples/ with the release build, plus an XMLBIF declaring an external entity; no exception, no entity resolved") (closed), [#1029](https://github.com/UnBBayes/unbbayes/issues/1029 "Security note for the XMLBIF XXE fix (#752): affected versions, fixed version, upgrade advice") (closed)

### `core-desktop-next`: Desktop next (the core release after 4.48.85): Assistant alpha 2, Learning 1.14.11 and plug-ins P1

- **Slot:** Now, approved 2026-12-09
- **Goal:** One RC from main carrying Assistant alpha 2, Learning 1.14.11 and plug-ins P1, with every plug-in re-verified (#916). Its own core fixes (exact soft evidence on separators #814, full-precision large cliques #847, concurrent propagation #816, the faster inference #838-#840, undo keeps evidence #810) are merged and ship earlier, in 4.48.85.
- **What it gives users:** Right posteriors with soft evidence on separators (#814), no 0.034 mass loss on large cliques (#847), two propagations at once (#816), faster evaluation and sampling measured by the #807 benchmark (#840, #839), undo keeps evidence (#810)
- **Comes after (soft):** `core-4.4x-stable-cut`
- **Other prerequisites:** TL verdicts on #860, #875, #865; rebase #866; fix CI on #864; #1000 counting rule; gate #916; Assistant alpha 2, Learning 1.14.11, plug-ins P1 ride it; Rommel's go on the RC (gate:rommel)
- **Milestones:**
    - M1 Merge the stack in order (merged; ships in 4.48.85): [#838](https://github.com/UnBBayes/unbbayes/issues/838 "PotentialTable.sum() clears its static buffer over its full length on every call: after one huge table, every later propagation is up to 228× slower") (closed), [#816](https://github.com/UnBBayes/unbbayes/issues/816 "Junction tree propagation uses static temporary tables: two propagations in one JVM can corrupt each other") (closed), [#815](https://github.com/UnBBayes/unbbayes/issues/815 "Junction tree: the isUsingSafeOrdering=false path multiplies and divides tables cell by cell, wrong when variable orders differ") (closed), [#847](https://github.com/UnBBayes/unbbayes/issues/847 "Junction tree loses precision on large cliques: marginals 0.034 off an all-double reference at 100M cells") (closed), [#811](https://github.com/UnBBayes/unbbayes/issues/811 "Action layer: compile error hint names remove_arc, which doesn't exist (it's remove_edge)") (closed), [#1030](https://github.com/UnBBayes/unbbayes/issues/1030 "Run the #807 inference benchmark (tools/bench) before and after the stack and publish the numbers") (closed), [#1031](https://github.com/UnBBayes/unbbayes/issues/1031 "Compile tools/bench in CI (build only)") (closed)
    - M2 TL verdicts and the independent PRs (merged; ships in 4.48.85): [#814](https://github.com/UnBBayes/unbbayes/issues/814 "Junction tree: likelihood evidence entered into a separator is inverted (1/λ) when the virtual-node path fails") (closed), [#840](https://github.com/UnBBayes/unbbayes/issues/840 "Exact evaluation recompiles the network three times per row; second-order BN recompiles every iteration") (closed), [#839](https://github.com/UnBBayes/unbbayes/issues/839 "Likelihood weighting: precompute parents instead of looking them up by name per sample (11–55× on one core)") (closed), [#810](https://github.com/UnBBayes/unbbayes/issues/810 "Action layer: undo and failed batches lose the default-table flag and evidence") (closed), [#861](https://github.com/UnBBayes/unbbayes/issues/861 "Action layer: invariant tests over seeded random action sequences") (closed)
    - M3 RC: plug-in re-check (#916), notes, publish: [#1448](https://github.com/UnBBayes/unbbayes/issues/1448 "After 4.48.85: merge the release branch back and set main to 4.49.0-SNAPSHOT") (closed), [#1033](https://github.com/UnBBayes/unbbayes/issues/1033 "Release notes: why your numbers changed (#847 precision, #814 soft evidence), with before/after examples") (closed), [#916](https://github.com/UnBBayes/unbbayes/issues/916 "Release gate: re-verify every plug-in and module on main before the Desktop next RC (Assistant alpha 2)"), [#1032](https://github.com/UnBBayes/unbbayes/issues/1032 "Release: core 4.49.0 (Desktop next): RC with Assistant alpha 2, Learning 1.14.14 and plug-ins P1; review package")
    - M4 Maven Central: coordinates, JPF, release profile and publish workflow: [#1474](https://github.com/UnBBayes/unbbayes/issues/1474 "Maven Central: groupId org.unbbayes and POM metadata in every POM") (closed), [#1475](https://github.com/UnBBayes/unbbayes/issues/1475 "Maven Central: republish JPF as org.unbbayes.thirdparty:jpf:1.5.0-unbbayes.1 and switch core to it") (closed), [#1476](https://github.com/UnBBayes/unbbayes/issues/1476 "Maven Central: release profile (enforcer requireReleaseDeps, sources, javadoc, gpg, central-publishing) and the publish workflow with a dry run") (closed)

### `core-robust-edges`: a 4.x minor: robust file I/O and influence diagrams

- **Slot:** Next, approved 2026-12-09
- **Goal:** Loaders, savers and decision nodes never hang, crash or drift
- **What it gives users:** Truncated files fail fast with a LoadException, atomic saves, compile stops rewriting CPTs, Pathfinder table edits work through the actions, layout keeps the compiled tree, decision-node crashes gone, EN/PT texts complete
- **Comes after (soft):** `core-desktop-next`
- **Other prerequisites:** Core A merged first (#880 and #926 both change normalization); TL on #863; learning and plug-in tests on #926
- **Milestones:**
    - M1 Files and evidence: [#846](https://github.com/UnBBayes/unbbayes/issues/846 "NET loader hangs on a file cut inside a plain % comment line") (closed), [#292](https://github.com/UnBBayes/unbbayes/issues/292 "Text-mode evidence file: state names with spaces fail, quoted names are dropped silently, unknown states print the usage"), [#260](https://github.com/UnBBayes/unbbayes/issues/260 "Plug-ins may not save a network appropriately while in compilation mode [SF bugs #197]"), [#998](https://github.com/UnBBayes/unbbayes/issues/998 "Compile-log race: deterministic regression test, and the same fix in JunctionTreeLPEAlgorithm"), [#1034](https://github.com/UnBBayes/unbbayes/issues/1034 "Truncated and corrupted file tests for the NET, DNE and XMLBIF loaders: no hang, a LoadException within a time limit") (closed), [#1035](https://github.com/UnBBayes/unbbayes/issues/1035 "Save NET, XMLBIF and DNE atomically (temp file, then rename)") (closed), [#1440](https://github.com/UnBBayes/unbbayes/issues/1440 "Build: one declared --release 8 in the parent POM (step a of #1327, stays in 4.x)")
    - M2 Compile and table stability: [#863](https://github.com/UnBBayes/unbbayes/issues/863 "compile rewrites CPT values in float precision, and each recompile drifts further") (closed), [#844](https://github.com/UnBBayes/unbbayes/issues/844 "set_cpt: accept tiny negative values (float noise) and store them as 0"), [#633](https://github.com/UnBBayes/unbbayes/issues/633 "Layout-only edits should not drop the compiled junction tree")
    - M3 Influence-diagram crashes and texts: [#291](https://github.com/UnBBayes/unbbayes/issues/291 "Evidence tree: right-clicking a decision node state shows a ClassCastException"), [#306](https://github.com/UnBBayes/unbbayes/issues/306 "Evaluation dialog fails with a ClassCastException on influence diagrams"), [#202](https://github.com/UnBBayes/unbbayes/issues/202 "Error messages while compiling a BN with several node types [SF bugs #62]"), [#236](https://github.com/UnBBayes/unbbayes/issues/236 "Tool tip text for BN compilation button [SF bugs #136]"), [#203](https://github.com/UnBBayes/unbbayes/issues/203 "New GUI's popup menu localization/internationalization [SF bugs #69]"), [#1036](https://github.com/UnBBayes/unbbayes/issues/1036 "EN/PT resource-bundle key-parity test, and add the 2 missing PT keys")
    - M4 Plug-in hook and RC: [#1037](https://github.com/UnBBayes/unbbayes/issues/1037 "Core: declare the extension-point parameter Noisy-MAX needs for PR #645"), [#1038](https://github.com/UnBBayes/unbbayes/issues/1038 "Release: 4.4x robust file I/O, RC and notes")

### `core-new-queries`: a 4.x minor: query actions

- **Slot:** Next, approved 2026-12-09
- **Goal:** The action layer answers joint, marginal, VOI, do-intervention and MPE queries, sets Noisy-MAX tables and runs sampling algorithms
- **What it gives users:** Agents, MCP and the web get joint, marginal, VOI, intervention, MPE, sampling and Noisy-MAX in one action each, each tested against hand-computed or desktop results
- **Comes after (soft):** `core-robust-edges`
- **Other prerequisites:** Rommel decided #303: add the joint-probability action (2026-12-09); TL (inference); LPE plug-in or core hosts MPE (open question); #1003 mpe/map/lpe actions (LPE plug-in)
- **Milestones:**
    - M1 Queries as actions: [#303](https://github.com/UnBBayes/unbbayes/issues/303 "calculation of joint probability [SF support-requests #7]"), [#275](https://github.com/UnBBayes/unbbayes/issues/275 "Marginalization [SF feature-requests #56]"), [#1041](https://github.com/UnBBayes/unbbayes/issues/1041 "Action: value of information per observable node (expected entropy reduction on a target)"), [#1042](https://github.com/UnBBayes/unbbayes/issues/1042 "Action: do-intervention query (graph surgery) with tests against hand-computed results"), [#1043](https://github.com/UnBBayes/unbbayes/issues/1043 "Action: set_cpt_noisy_max, tested against the desktop's Noisy-MAX table"), [#1044](https://github.com/UnBBayes/unbbayes/issues/1044 "Action: query with a selectable algorithm (junction tree, likelihood weighting; Gibbs if the sampling plug-in is present) and a time limit, within a stated tolerance of junction tree")
    - M2 Plug-in accessors, docs, RC: [#1045](https://github.com/UnBBayes/unbbayes/issues/1045 "Core: public accessors the Incremental JT plug-in needs (#582)"), [#1046](https://github.com/UnBBayes/unbbayes/issues/1046 "Docs: action reference for the new query actions, EN/PT"), [#1047](https://github.com/UnBBayes/unbbayes/issues/1047 "Release: 4.4x query actions")

### `core-desktop-polish`: a 5.x minor: influence-diagram display

- **Slot:** Later, approved 2026-12-09
- **Goal:** Decision and utility nodes show expected utilities, and names are drawn in full, in desktop and web
- **What it gives users:** Expected utilities drawn on decision and utility nodes (#626) and whole node names (#625), checked by scripted screenshots
- **Comes after (soft):** `core-dbn-1`
- **Other prerequisites:** Designer spec (needs-design #625, #626); Rommel decides #627; web draws the same nodes
- **Milestones:**
    - M1 Design and decision: [#627](https://github.com/UnBBayes/unbbayes/issues/627 "Influence diagrams: before a decision is entered, later decisions ignore its utility and chance nodes average over its options"), [#1039](https://github.com/UnBBayes/unbbayes/issues/1039 "UX spec: expected utilities on decision/utility nodes (#626) and full node names (#625), light/dark")
    - M2 Build and RC: [#625](https://github.com/UnBBayes/unbbayes/issues/625 "Node shapes cut names of six letters or more (Sei..., Pa...); node_size does not widen them"), [#626](https://github.com/UnBBayes/unbbayes/issues/626 "Compiled influence diagram: decision and utility nodes show no expected utilities in the drawing"), [#230](https://github.com/UnBBayes/unbbayes/issues/230 "Save Features [SF bugs #129]"), [#206](https://github.com/UnBBayes/unbbayes/issues/206 "Nodes going to negative positions [SF bugs #79]"), [#1040](https://github.com/UnBBayes/unbbayes/issues/1040 "Release: 4.4x influence-diagram display, with scripted light/dark EN/PT screenshots")

### `core-5.0`: 5.0: Java 21, Swing-free core, stable plug-in API

- **Slot:** Later, approved 2026-12-09
- **Goal:** Core runs on Java 21 and JDK 25 with every broken dependency migrated (Shou's condition); the model runs headless and multi-threaded; the plug-in API is checked in CI
- **What it gives users:** Headless, multi-threaded model, a CI-checked plug-in API and a core library artifact on Maven Central
- **Must ship first (hard):** `mebn-1.23.0` (Java 21 baseline: the PR-OWL modules build and pass on Java 21 and 25 (#1436, Shou's condition in versioning §5 and §7))
- **Comes after (soft):** `core-io-uai`, `mebn-1.23.0`
- **Other prerequisites:** plug-in projects verified; triggers 1, 2, 3 (versioning.md §2); every dependency Java 21 or 25 breaks migrated, one tracked issue each (#1433), and the #916 re-check green on JDK 21 and 25 (#1438); mebn-1.23.0 removes the Protégé 3 jars and ports PR-OWL 2 to Java 21 (#1436); the #1049 deprecations shipped in a 4.x release at least 3 months before 5.0 (versioning.md §3)
- **Milestones:**
    - M0 Java 21 and the dependencies it breaks (versioning.md §5): [#1433](https://github.com/UnBBayes/unbbayes/issues/1433 "Core 5.0 M0: inventory of the libraries and calls Java 21 or 25 breaks"), [#1327](https://github.com/UnBBayes/unbbayes/issues/1327 "Java language level: --release 21 across core and modules, running on JDK 25 (core 5.0 M0)"), [#1434](https://github.com/UnBBayes/unbbayes/issues/1434 "Java 21/25: migrate or confirm the JPF 1.5 plug-in loader"), [#1382](https://github.com/UnBBayes/unbbayes/issues/1382 "Move the core and plug-ins off log4j 1.x"), [#1437](https://github.com/UnBBayes/unbbayes/issues/1437 "Java 21/25: no SecurityManager use anywhere (core, modules, bundled Felix)"), [#1438](https://github.com/UnBBayes/unbbayes/issues/1438 "Core 5.0 release gate: the #916 plug-in re-check green on JDK 21 and 25")
    - M1 Design and guard rails: [#1048](https://github.com/UnBBayes/unbbayes/issues/1048 "CI: API-compatibility check (japicmp or similar) on plug-in-facing core classes") — not filed yet: Design note: Swing-free model, stable node identity and plug-in contract changes, for TL review
    - M2 Refactor: [#54](https://github.com/UnBBayes/unbbayes/issues/54 "Make the core model Swing-free (INode/TreeNode, SingleEntityNetwork JTree)"), [#37](https://github.com/UnBBayes/unbbayes/issues/37 "Do not use mutable names for Node.equals/hashCode"), [#12](https://github.com/UnBBayes/unbbayes/issues/12 "Design and implement undo/redo through model edit operations (ADR-002)"), [#285](https://github.com/UnBBayes/unbbayes/issues/285 "Extension point for CPT functions [SF feature-requests #97]"), [#293](https://github.com/UnBBayes/unbbayes/issues/293 "Logger [SF feature-requests #117]")
    - M3 Migrate and publish: [#1050](https://github.com/UnBBayes/unbbayes/issues/1050 "Docs: plug-in migration guide 4.x to 5.0, EN/PT"), [#1051](https://github.com/UnBBayes/unbbayes/issues/1051 "Publish the core library to Maven Central, checked by a sample project that resolves it and runs one query"), [#1052](https://github.com/UnBBayes/unbbayes/issues/1052 "Release: 5.0 notes and RC")

### `core-dbn-1`: a 5.x minor: dynamic BNs (2TBN, exact filtering, editor)

- **Slot:** Later, approved 2026-12-11
- **Goal:** Build a two-slice DBN, unroll it, run exact online filtering and smoothing, and edit it in the desktop
- **What it gives users:** Native DBNs with exact filter/predict/smooth, checked by the #1305 sensor-forecasting acceptance case
- **Comes after (soft):** `core-causal-1`
- **Other prerequisites:** #289 decision (native DBN support, 2026-12-09); public junction-tree re-init hook for the interface algorithm; #1182 (learning) for the learned-parameter step of #1305
- **Milestones:**
    - M1 Model and unroll: [#1177](https://github.com/UnBBayes/unbbayes/issues/1177 "DBN-1: Two-slice template (2TBN) model and unroll to a BN")
    - M2 Exact online inference: [#1180](https://github.com/UnBBayes/unbbayes/issues/1180 "DBN-4: Exact online inference: interface algorithm with roll-up (filter, predict, smooth)")
    - M3 Editor: [#1179](https://github.com/UnBBayes/unbbayes/issues/1179 "DBN-3: Editor support for DBNs: temporal arcs, unroll, per-slice evidence, beliefs over time")
    - M4 Acceptance case and RC: [#1305](https://github.com/UnBBayes/unbbayes/issues/1305 "DBN: publish a sensor forecasting example with a held-out baseline and sequence scoring")

### `core-causal-1`: a 5.x minor: counterfactuals and interval answers

- **Slot:** Later, approved 2026-12-12
- **Goal:** Counterfactuals by twin network (with stated mechanism assumptions) and interval answers from Provenance.range, as actions
- **What it gives users:** Causal answers beyond do(), checked against textbook results
- **Comes after (soft):** `core-5.0`
- **Other prerequisites:** core-new-queries (do); core Release A
- **Milestones:**
    - M1 Counterfactuals: [#1325](https://github.com/UnBBayes/unbbayes/issues/1325 "Counterfactual queries by twin network, with stated mechanism assumptions")
    - M2 Intervals: not filed yet: Interval answers by vertex enumeration over Provenance.range (capped)

### `core-io-uai`: a 4.x minor: UAI and factor-graph formats

- **Slot:** Later, approved 2026-12-12
- **Goal:** Import and export .uai/.fg with round-trip belief parity on Alarm; MEBN to SSBN to UAI export after #358
- **What it gives users:** Interop with libDAI and Merlin, and inputs for the cross-package benchmark
- **Comes after (soft):** `core-new-queries`
- **Other prerequisites:** #358 for the MEBN export
- **Milestones:**
    - M1 Formats: [#1326](https://github.com/UnBBayes/unbbayes/issues/1326 "UAI and factor-graph formats: .uai/.fg import and export with belief parity") — not filed yet: MEBN to SSBN to UAI export
    - M2 Deprecations before 5.0 (plug-in authors get one release of warning): [#1049](https://github.com/UnBBayes/unbbayes/issues/1049 "Deprecate name-based node lookups and Swing-typed methods in a 4.x release before 5.0 removes them")

## Not planned

- No rewrite of the engine and no replacement of the desktop app
- No features outside the action layer
- No dynamic BNs in this horizon (#289)
- No plug-in auto-download (#279) or XMLBIF 0.3 (#276)
- No third language yet (#294)
- No contract-breaking refactor (#37, #54, #12) before the plug-in projects are verified
- Moved out 2026-12-09: 'Rommel tries the RC' as a goal or milestone (replaced by release tests; his go stays a dependency)
- Moved out 2026-12-09: tutorial for the new queries in release D (outreach material; the action reference stays as release hygiene)
- Moved out 2026-12-09: stable download counts per release (adoption metric, dropped)
- Moved out 2026-12-09: outside bug reports on core (adoption metric, dropped)
