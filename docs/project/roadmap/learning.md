<!-- Generated from the strategy files by the PM (2026-12-12). Edit the strategy, not this page. -->


# Learning

**Owner:** Learning team (ships inside the desktop build).

**Who it is for.** Desktop users who want a network from a data table without Python or R, LLM agents that build hybrid networks (LLM structure, data for the numbers), and Java developers using the headless API. (Audience only; phases and goals are feature-based since 2026-12-09.)

**Where it stands.** Stable 4.38.64 ships Learning 1.4.10 (K2, B, CBL, TAN/BAN, hill climbing); the alpha 4.46.66-alpha1 ships 1.14.10 with benchmark, constraints, four scores, tabu, PC-stable, GES, MMHC, bootstrap and EM. 196 tests are green on Linux, one golden test fails on macOS only (#779). The dialog still defaults to K2, the benchmark page lacks the new learners, and the MCP has no learning tools yet (#736). Target set 2026-12-09: Learning 2.0.0 = a defined parity set (algorithms, scores, parameters, runtime) against bnlearn, pgmpy, Tetrad and causal-learn, plus a new wizard UI.

**What makes it different.** One free GUI tool from data to reasoning with the expert in the loop (arc review, bootstrap strength, constraints) and the LLM as a prior whose arcs keep their source; from 2.0.0 also a measured parity set of learners and runtimes against bnlearn, pgmpy, Tetrad and causal-learn, behind a modern wizard.

## Releases

### `learning-1.14.14`: Learning 1.14.14: modern structure learning in stable (inside Desktop next)

- **Slot:** Now, approved 2026-12-09
- **Goal:** 
- **What it gives users:** Stable gains seven learners/features over 1.4.10; golden tests are green on macOS and Linux in CI; the benchmark page has a row for every learner, so the default-learner choice has numbers.
- **Other prerequisites:** Desktop next (4.4x numbered per #1000; gate #916); infra #332 / PR #597 (plugin.xml 1.3.2 vs pom 1.14.10)
- **Milestones:**
    - M1 Data reader fixes: [#891](https://github.com/UnBBayes/unbbayes/issues/891 "Learning: data reader splits state values that start with a digit (K2 fails with ArrayIndexOutOfBounds)") (closed), [#390](https://github.com/UnBBayes/unbbayes/issues/390 "Learning: compressed data files with a tot column fail in TextModeConstructionController") (closed)
    - M2 Same result on every platform: [#779](https://github.com/UnBBayes/unbbayes/issues/779 "Learning: LearningAlgorithmsGoldenTest.bWithMdl fails on macOS, passes on Linux CI") (closed), [#1079](https://github.com/UnBBayes/unbbayes/issues/1079 "Run the Learning module tests on macOS in CI") (closed)
    - M3 Plug-in polish: [#565](https://github.com/UnBBayes/unbbayes/issues/565 "With the Learning plug-in, File > Open of a .net file asks which module to use (Virtual Evidence Learning)") (closed)
    - M4 Benchmark coverage and release cut: [#1080](https://github.com/UnBBayes/unbbayes/issues/1080 "Add PC-stable to the benchmark and refresh the results page with every learner and pgmpy rows") (closed), [#1081](https://github.com/UnBBayes/unbbayes/issues/1081 "Write the Learning 1.14.14 release notes and What's new entry (EN/PT)") (closed), [#1444](https://github.com/UnBBayes/unbbayes/issues/1444 "Learning: PC-stable can orient arcs into a directed cycle") (closed), [#1460](https://github.com/UnBBayes/unbbayes/issues/1460 "Learning benchmark: regenerate the results page after the PC-stable cycle fix (#1444)") (closed)

### `learning-1.16.16`: Learning 1.16.16: benchmark-chosen default and CSV import

- **Slot:** Next, approved 2026-12-09
- **Goal:** The dialog defaults to the benchmark's best learner and warns on K2 without an order, loads CSV with a header row, and renders from EN/PT bundles in an owned, sized window.
- **What it gives users:** The default learner no longer scores worse than no arcs on Child, Insurance and Alarm; CSV files load; dialog texts are in EN and PT bundles.
- **Comes after (soft):** `learning-1.14.14`
- **Other prerequisites:** learning-1.14.14 (benchmark numbers); core (#491 dialog lives in the core); designer (needs-design)
- **Milestones:**
    - M1 Dialog design and default learner: [#391](https://github.com/UnBBayes/unbbayes/issues/391 "Learning: CBL-B without a variable order learns a cyclic structure"), [#1082](https://github.com/UnBBayes/unbbayes/issues/1082 "Design the Learning dialog flow: data, variables, learner, options, review"), [#1083](https://github.com/UnBBayes/unbbayes/issues/1083 "Make the benchmark's best learner the dialog default and warn when K2 runs without an order")
    - M2 Dialogs sized and translated: [#491](https://github.com/UnBBayes/unbbayes/issues/491 "Learning: the Net Learning Edition dialog is too small for the learned network and truncates node names"), [#492](https://github.com/UnBBayes/unbbayes/issues/492 "Learning dialogs: hard-coded English (and some Portuguese) text, typos, and no owner window"), [#1084](https://github.com/UnBBayes/unbbayes/issues/1084 "Read comma-separated files with a header row in the Learning plug-in")
    - M3 One hill climber: [#889](https://github.com/UnBBayes/unbbayes/issues/889 "Learning: retire the old HillClimbing class once the benchmark matches HillClimbingSearch"), [#1085](https://github.com/UnBBayes/unbbayes/issues/1085 "Add a test that pins the default learner's CPDAG SHD on Asia and Sachs"), [#1308](https://github.com/UnBBayes/unbbayes/issues/1308 "Learning CSV reader: declared missing-value markers (e.g. -99) and a messy-CSV fixture")
    - M4 Docs: [#826](https://github.com/UnBBayes/unbbayes/issues/826 "Learning tutorial screenshots still show Net Learning Edition (retake from the next core release, 4.48.85)"), [#1086](https://github.com/UnBBayes/unbbayes/issues/1086 "Update the EN and PT learning tutorials for the new default learner and the CBL decision"), [#1087](https://github.com/UnBBayes/unbbayes/issues/1087 "Release Learning 1.16.16: benchmark-chosen default and CSV import: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)"), [#1482](https://github.com/UnBBayes/unbbayes/issues/1482 "Maven Central: publish the Learning plug-ins")

### `learning-1.19.16`: Learning 1.19.16: learning as actions

- **Slot:** Later, approved 2026-12-09
- **Goal:** load_data, learn_network and fit_cpts run in the action layer over the Learning engine, every learner is bounded in time, and results are the same on every platform.
- **What it gives users:** An MCP client builds a hybrid network (LLM structure, data for the numbers) through learn_network and fit_cpts within the 30 s limit; the eval drops STATE_RENAMES.
- **Comes after (soft):** `learning-1.16.16`
- **Other prerequisites:** learning-1.14.14 (#891, #390, #779); core action layer (#486); mcp #736, #739 packaging; Uber TL layering call
- **Milestones:**
    - M1 Engine tidy: [#888](https://github.com/UnBBayes/unbbayes/issues/888 "Learning: build ContingencyTest from DiscreteData so MMHC uses one data table"), [#883](https://github.com/UnBBayes/unbbayes/issues/883 "Learning: use commons-math3 for log-gamma and the chi-squared tail instead of hand-written copies")
    - M2 Actions and data loader: [#1088](https://github.com/UnBBayes/unbbayes/issues/1088 "Add load_data, learn_network and fit_cpts actions to the action layer over the Learning engine"), [#1089](https://github.com/UnBBayes/unbbayes/issues/1089 "Add a data loader for inline rows and files under --root, with typed errors")
    - M3 Bounded time: [#884](https://github.com/UnBBayes/unbbayes/issues/884 "PC-stable: bound the cost on sparse or wide data (default conditioning limit or rows-per-df rule)"), [#1090](https://github.com/UnBBayes/unbbayes/issues/1090 "Give every structure learner a time budget and cancellation that returns the best network so far"), [#1091](https://github.com/UnBBayes/unbbayes/issues/1091 "Add GES's turning phase and operator caching")
    - M4 Evaluation: [#1092](https://github.com/UnBBayes/unbbayes/issues/1092 "Run the MCP eval's hybrid arm through learn_network and fit_cpts and remove STATE_RENAMES"), [#1093](https://github.com/UnBBayes/unbbayes/issues/1093 "Release Learning 1.19.16: learning as actions: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)")

### `learning-1.22`: Learning 1.22.x: arc review, constraints and arc provenance

- **Slot:** Later, approved 2026-12-09
- **Goal:** The dialog shows bootstrap arc strength and edits required/forbidden arcs, structure search takes agent-proposed arcs as a soft prior, and every arc's source is saved.
- **What it gives users:** Arc review with bootstrap strength and constraints in a GUI, and arc-level provenance (data, LLM, expert) that survives save and reload.
- **Comes after (soft):** `learning-1.19.16`
- **Other prerequisites:** learning-1.16.16; learning-1.19.16; mcp provenance (#735, closed: CPTs only); designer
- **Milestones:**
    - M1 Constraints everywhere: [#885](https://github.com/UnBBayes/unbbayes/issues/885 "PC-stable: accept StructureConstraints (background knowledge) and add Meek's rule R4"), [#1094](https://github.com/UnBBayes/unbbayes/issues/1094 "Let structure search take agent-proposed arcs and an order as a soft prior")
    - M2 Arc review in the GUI: [#1095](https://github.com/UnBBayes/unbbayes/issues/1095 "Design the arc review screen: bootstrap strength, accept or reject, required and forbidden arcs"), [#1096](https://github.com/UnBBayes/unbbayes/issues/1096 "Show constraints and bootstrap arc strength in the Learning dialog")
    - M3 Provenance and docs: [#1097](https://github.com/UnBBayes/unbbayes/issues/1097 "Record each arc's source (data, LLM, expert) in the provenance side file"), [#1098](https://github.com/UnBBayes/unbbayes/issues/1098 "Add a save-and-reload test for arc sources and constraints in the provenance side file"), [#1099](https://github.com/UnBBayes/unbbayes/issues/1099 "Write an EN and PT tutorial for expert-in-the-loop learning"), [#1100](https://github.com/UnBBayes/unbbayes/issues/1100 "Release Learning 1.22.x: arc review, constraints and arc provenance: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)")

### `learning-1.25`: Learning 1.25.x: parity scorecard and missing scores

- **Slot:** Later, approved 2026-12-09
- **Goal:** The benchmark runs bnlearn, pgmpy, Tetrad and causal-learn baselines on seven discrete networks and publishes a per-family parity scorecard with runtimes; BDs, eBIC and qNML scores are available.
- **What it gives users:** Every later parity claim has a named baseline and a number; the score set matches bnlearn's main discrete scores.
- **Comes after (soft):** `learning-1.22`
- **Other prerequisites:** learning-1.22; R + bnlearn and Tetrad (Java) installed on the benchmark Mac; docs-infra (a CI or scheduled job for a short benchmark)
- **Milestones:**
    - M1 Baselines and networks: [#1131](https://github.com/UnBBayes/unbbayes/issues/1131 "Add bnlearn, Tetrad and causal-learn baseline runners to the learning benchmark"), [#1132](https://github.com/UnBBayes/unbbayes/issues/1132 "Add Hailfinder and Win95pts to the benchmark networks"), [#1133](https://github.com/UnBBayes/unbbayes/issues/1133 "Record wall time and peak memory per learner and baseline on the same machine")
    - M2 Scorecard: [#1134](https://github.com/UnBBayes/unbbayes/issues/1134 "Publish a per-family parity scorecard on the benchmark page, regenerated by one script"), [#1135](https://github.com/UnBBayes/unbbayes/issues/1135 "Add a short benchmark (Asia, Sachs, Alarm at 1,000 rows) that fails CI when a learner's CPDAG SHD regresses")
    - M3 Scores: [#1136](https://github.com/UnBBayes/unbbayes/issues/1136 "Add BDs, eBIC and qNML scores to the score package"), [#1137](https://github.com/UnBBayes/unbbayes/issues/1137 "Write the parity definition note: the 2.0.0 parity set, baselines, networks and thresholds"), [#1138](https://github.com/UnBBayes/unbbayes/issues/1138 "Release Learning 1.25.x: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)")

### `learning-1.28`: Learning 1.28.x: constraint-based and Markov blanket learners, FCI

- **Slot:** Backlog, approved 2026-12-09
- **Goal:** Inter-IAMB, Fast-IAMB, GS, H2PC and conservative PC run from the API and the benchmark, and FCI learns a PAG that the editor can show.
- **What it gives users:** Closes the constraint-based and hybrid gap with bnlearn and the latent-confounder gap with Tetrad and causal-learn.
- **Comes after (soft):** `learning-1.25`
- **Other prerequisites:** learning-1.25 (scorecard); #885 (Meek R4, constraints in PC-stable); core (circle endpoints for PAG edges); designer
- **Milestones:**
    - M1 Markov blanket learners: [#1139](https://github.com/UnBBayes/unbbayes/issues/1139 "Add H2PC and conservative PC") — not filed yet: Add Grow-Shrink, Inter-IAMB and Fast-IAMB Markov blanket learners
    - M2 FCI and PAGs: [#1140](https://github.com/UnBBayes/unbbayes/issues/1140 "Add FCI with PAG output"), [#1141](https://github.com/UnBBayes/unbbayes/issues/1141 "Show PAG edge marks (circle, arrow, tail) in the network view")
    - M3 Scorecard rows: [#1142](https://github.com/UnBBayes/unbbayes/issues/1142 "Add the new learners to the parity scorecard with their baselines"), [#1143](https://github.com/UnBBayes/unbbayes/issues/1143 "Release Learning 1.28.x: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)")

### `learning-1.31`: Learning 1.31.x: permutation and exact search, structural EM

- **Slot:** Backlog, approved 2026-12-09
- **Goal:** BOSS and GRaSP run from the API, exact search returns the optimal network up to 20 variables, and structural EM learns structure from data with missing values.
- **What it gives users:** Matches Tetrad's and causal-learn's newest score-based searches and bnlearn's structural EM; exact search gives a ground truth for small problems.
- **Comes after (soft):** `learning-1.28`
- **Other prerequisites:** learning-1.25 (scorecard)
- **Milestones:**
    - M1 Searches: [#1144](https://github.com/UnBBayes/unbbayes/issues/1144 "Add BOSS and GRaSP permutation-based searches"), [#1145](https://github.com/UnBBayes/unbbayes/issues/1145 "Add exact search (dynamic programming) up to 20 variables")
    - M2 Missing data: [#1146](https://github.com/UnBBayes/unbbayes/issues/1146 "Add structural EM for structure learning with missing values"), [#1147](https://github.com/UnBBayes/unbbayes/issues/1147 "Add the new searches and structural EM to the parity scorecard, with a missing-data arm"), [#1148](https://github.com/UnBBayes/unbbayes/issues/1148 "Release Learning 1.31.x: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)")

### `learning-1.34`: Learning 1.34.x: fast counts and parallel search

- **Slot:** Backlog, approved 2026-12-09
- **Goal:** Counts come from a shared sufficient-statistics cache, score and CI-test evaluations run on all cores, and hill climbing, tabu and GES on Alarm at 10,000 rows finish within 2x of bnlearn.
- **What it gives users:** Runtime parity on the scorecard;
- **Comes after (soft):** `learning-1.31`
- **Other prerequisites:** learning-1.25 (timing harness); TL call on the Java level for the module (Java 8 today)
- **Milestones:**
    - M1 Counts: [#1149](https://github.com/UnBBayes/unbbayes/issues/1149 "Add a shared sufficient-statistics cache (bitset or AD-tree counts) under scores and CI tests")
    - M2 Parallel: [#1150](https://github.com/UnBBayes/unbbayes/issues/1150 "Evaluate search moves and CI tests in parallel with deterministic results"), [#1151](https://github.com/UnBBayes/unbbayes/issues/1151 "Add runtime regression tests with the 2x-of-bnlearn targets on Alarm and Win95pts"), [#1152](https://github.com/UnBBayes/unbbayes/issues/1152 "Release Learning 1.34.x: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)")

### `learning-2.0.0`: Learning 2.0.0: parity set, wizard UI and a clean API

- **Slot:** Backlog, approved 2026-12-09
- **Goal:** A Learning wizard (data, variables, learner, prior knowledge, run with progress and cancel, arc review, parameters) in light and dark themes and EN/PT replaces the old windows, one public learning API replaces the 4-string paradigm, and the parity scorecard is green.
- **What it gives users:** Learning reaches the defined parity with bnlearn, pgmpy, Tetrad and causal-learn in algorithms and runtime, behind a modern, guided UI; the API breaks once, with a migration guide.
- **Comes after (soft):** `learning-1.34`
- **Other prerequisites:** learning-1.28; learning-1.31; learning-1.34; core theme (light/dark colours); designer; Shou agrees on removing old classes
- **Milestones:**
    - M1 Design: [#1153](https://github.com/UnBBayes/unbbayes/issues/1153 "Design the Learning 2.0.0 wizard: steps, recommended defaults, review and comparison views, light/dark and EN/PT"), [#1154](https://github.com/UnBBayes/unbbayes/issues/1154 "Design the Learning 2.0.0 public API and list every removed class and method")
    - M2 Wizard: [#1155](https://github.com/UnBBayes/unbbayes/issues/1155 "Build the Learning wizard with data preview, variable types, learner choice, prior knowledge and arc review"), [#1156](https://github.com/UnBBayes/unbbayes/issues/1156 "Add a run step with progress, cancel and a side-by-side comparison of two learned networks"), [#1157](https://github.com/UnBBayes/unbbayes/issues/1157 "Add an in-process scenario test and printAll screenshots of the wizard in light/dark and EN/PT"), [#1304](https://github.com/UnBBayes/unbbayes/issues/1304 "Learning wizard: test one messy CSV from missing-value preview through expert arc review")
    - M3 Clean API and gate: [#1158](https://github.com/UnBBayes/unbbayes/issues/1158 "Replace the 4-string AlgorithmController paradigm with the 2.0.0 learning API; remove old HillClimbing, CBL-A/B and the old windows"), [#1159](https://github.com/UnBBayes/unbbayes/issues/1159 "Write the 1.x to 2.0.0 migration guide, EN and PT"), [#1160](https://github.com/UnBBayes/unbbayes/issues/1160 "Release Learning 2.0.0: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)")

## Not planned

- No Python or R inside the product (D6); baselines run outside the product only
- No open-ended race for algorithm count: parity means the defined 2.0.0 set only; continuous optimizers (NOTEARS/DAGMA), LiNGAM-family and time-series discovery stay out
- No continuous, Gaussian or dynamic-BN learning in 2027 H1; 2.0.0 parity is for discrete data unless phase 5 says go
- No learning in Web 1.0 (#974)
- No new learners until Release 1's benchmark page exists
- Moved out 2026-12-09: download counts of unbbayes.learning-*-dist.zip and user-filed learning issues as a metric (adoption, not a capability)
