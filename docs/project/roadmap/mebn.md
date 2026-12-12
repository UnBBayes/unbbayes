<!-- Generated from the strategy files by the PM (2026-12-12). Edit the strategy, not this page. -->


# MEBN and PR-OWL

**Owner:** MEBN team.

The MEBN family's modules ship in shared MEBN releases, so each release below lists the modules it covers.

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
| UMP-ST generationOfPOPlugin fork | paused | Nobody today; its PR-OWL 2 generation and third selection criterion move into pomcPlugin (P10). |
| UMP-ST (pomcPlugin) | maintain | Modellers following the Uncertainty Modeling Process for Semantic Technologies to plan MEBN models. |

## Releases

### `mebn-1.21.0`: MEBN 1.21.0 · Safety net and headless queries

- **Slot:** Next
- **Goal:** Golden tests pin every shipped MEBN, PR-OWL 1 and PR-OWL 2 example (posteriors to an absolute tolerance of 1e-6); a time-boxed Java 21/25 spike says what breaks; #358 answers queries on UBF and PR-OWL 1 models as JSON
- **What it gives users:** Every later library or reader change is checked against stored results; scripts and MCP clients can query MEBN models
- **Comes after (soft):** `plugins-p1`
- **Milestones:**
    - M0 Golden tests: not filed yet: Golden tests on every shipped MEBN, PR-OWL 1 and PR-OWL 2 example: SSBN node count, posteriors (tested to 1e-6), load time, peak heap, offline import resolution, load-save-load diff; PR-OWL 1 round-trip test set: load, save and reload every shipped PR-OWL 1 example and compare the MTheory, passing on today's Protégé 3.2 / Jena 2.4 stack as the baseline
    - M1 Java 21/25 spike: not filed yet: Time-boxed spike: what breaks in the PR-OWL modules on Java 21 and 25, and the module-open flags each library needs; picks the order of #1436 and #344
    - M2 Headless queries (UBF / PR-OWL 1): [#1212](https://github.com/UnBBayes/unbbayes/issues/1212 "MEBN quick start, timed: from a fresh install to a first query"), [#358](https://github.com/UnBBayes/unbbayes/issues/358 "MEBN-26: Headless MEBN query API (CLI / REST / MCP) on top of TextModeRunner"), [#342](https://github.com/UnBBayes/unbbayes/issues/342 "MEBN-10: Escape entity and node names when building SPARQL and PowerLoom queries") — not filed yet: MCP tool: add typed findings for named entities to the MEBN knowledge base before a query; Evaluation set for MEBN agent tasks: Starship (and, in P8, VehicleIdentification) queries with expected answers; Feature guide (EN/PT): query a MEBN model from an MCP client, with steps run as a test
    - M3 Ship: not filed yet: Release MEBN 1.21.0: follow the release workflow (version and changelog, user docs and what's-new EN/PT, tag its own release first, then Core bundles it; news after publishing)

Covers: MEBN (model, SSBN, editor).

### `mebn-1.22.0`: MEBN 1.22.0 · Editor fixes, dark theme and Portuguese

- **Slot:** Later
- **Goal:** The filed Swing editor bugs fixed and the editor readable in the dark theme and complete in Portuguese, each with a test or scripted scenario
- **What it gives users:** The desktop editor stays usable while the shared actions are built
- **Comes after (soft):** `mebn-1.21.0`
- **Milestones:**
    - M1 Editor fixes: [#558](https://github.com/UnBBayes/unbbayes/issues/558 "MEBN: SSBN node names mix the case of entity names (HarmPotential__st3_T0 next to StarshipClass__ST3)"), [#235](https://github.com/UnBBayes/unbbayes/issues/235 "Warn user if the name of a MTheory is too long [SF bugs #135]"), [#295](https://github.com/UnBBayes/unbbayes/issues/295 "Option Save SSBN Generation Log [SF feature-requests #124]"), [#251](https://github.com/UnBBayes/unbbayes/issues/251 "Tree of object entities in GUI should automatically select newly created entity. [SF bugs #181]"), [#286](https://github.com/UnBBayes/unbbayes/issues/286 "Implement zoom to MTheory view [SF feature-requests #100]"), [#259](https://github.com/UnBBayes/unbbayes/issues/259 "MEBN save does not work [SF bugs #194]"), [#210](https://github.com/UnBBayes/unbbayes/issues/210 "Blank error when editing context node formula [SF bugs #86]"), [#199](https://github.com/UnBBayes/unbbayes/issues/199 "Can not edit MTheory name [SF bugs #44]")
    - M2 Theme and language: [#573](https://github.com/UnBBayes/unbbayes/issues/573 "MEBN editor: unreadable text in the dark theme (description box, counts, query labels, options)"), [#574](https://github.com/UnBBayes/unbbayes/issues/574 "MEBN editor in Portuguese: 'Base de conhecimento carregado', 'Ready' and 'Query' untranslated"), [#602](https://github.com/UnBBayes/unbbayes/issues/602 "PR-OWL 2 text mode: reader, knowledge-base options and tabs not translated (Portuguese)"), [#666](https://github.com/UnBBayes/unbbayes/issues/666 "MEBN Options: SSBN algorithms in a random order, in one row that cuts their names"), [#667](https://github.com/UnBBayes/unbbayes/issues/667 "MEBN warning dialog: white button bar in the dark theme, Close/Fechar unreadable"), [#234](https://github.com/UnBBayes/unbbayes/issues/234 "Come up with better name to KB [SF bugs #134]"), [#555](https://github.com/UnBBayes/unbbayes/issues/555 "UMP-ST is in English in every language, with typos (hyphotesis, successfull, a entity)"), [#570](https://github.com/UnBBayes/unbbayes/issues/570 "UMP-ST dark theme: traceability tables white with grey text; entity form titled Goals Details")
    - M3 Ship: not filed yet: Release MEBN 1.22.0: follow the release workflow (version and changelog, user docs and what's-new EN/PT, tag its own release first, then Core bundles it; news after publishing)

Covers: MEBN (model, SSBN, editor).

### `mebn-1.24.0`: MEBN 1.24.0 · Text format and PR-OWL 2 queries

- **Slot:** Later
- **Goal:** Whole MTheories round-trip through a readable text file (#1213, grammar reviewed by the Uber TL); #358 also answers on PR-OWL 2 models
- **What it gives users:** MTheories readable in a diff and writable by an LLM; PR-OWL 2 models headless over MCP
- **Comes after (soft):** `mebn-revived`
- **Milestones:**
    - M1 Text format: [#1213](https://github.com/UnBBayes/unbbayes/issues/1213 "Text format for MTheories that round-trips to PR-OWL 2")
    - M2 PR-OWL 2 queries: [#261](https://github.com/UnBBayes/unbbayes/issues/261 "UnBBayes-MEBN does not support possible values of multiple types (e.g., hierarchy of types). [SF bugs #198]") — not filed yet: #358 step 2: the MEBN query tools load PR-OWL 2 models through the one reader, VehicleIdentification added to the evaluation set; Python client (pip install) that starts the MCP/MEBN server and runs load, findings and query, with a notebook test in CI
    - M3 Ship: not filed yet: Release MEBN 1.24.0: follow the release workflow (version and changelog, user docs and what's-new EN/PT, tag its own release first, then Core bundles it; news after publishing)

Covers: MEBN (model, SSBN, editor).

### `mebn-1.25.0`: MEBN 1.25.0 · Bulk entity creation

- **Slot:** Later
- **Goal:** Batch actions with undo and model-side name validation; a thin Swing entity grid with CSV paste and "generate N" naming patterns; entities and links in the #1213 text
- **What it gives users:** Creating 40 linked entities takes under a minute instead of one at a time
- **Comes after (soft):** `mebn-1.24.0`
- **Milestones:**
    - M1 Batch actions: not filed yet: Batch entity and link actions in the MEBN model, with undo and name validation moved out of the panes
    - M2 Swing grid: not filed yet: Thin Swing entity grid over the batch actions: CSV paste, "generate N" naming patterns; Shared action-script test: the same script gives the same MTheory from Swing, MCP and (later) the web
    - M3 Ship: not filed yet: Release MEBN 1.25.0: follow the release workflow (version and changelog, user docs and what's-new EN/PT, tag its own release first, then Core bundles it; news after publishing)

Covers: MEBN (model, SSBN, editor).

### `mebn-1.27.0`: MEBN 1.27.0 · AI-assisted modelling

- **Slot:** Later
- **Goal:** The Assistant writes #1213 text for requests like "add 10 entities of type X, link through Z"; deterministic actions expand it; the user previews, accepts or undoes; LPD drafts (#357) compile
- **What it gives users:** Large MTheories populated from a sentence, with every number computed by the engine
- **Comes after (soft):** `mebn-1.26.0`
- **Milestones:**
    - M1 Generated batches: [#357](https://github.com/UnBBayes/unbbayes/issues/357 "MEBN-25: LLM-assisted LPD script editor that validates with the existing compiler") — not filed yet: Preview, accept and undo of a generated batch, in Swing (the web view follows); Design spec: LLM drafts entities, random variables and MFrags following UMP-ST steps, checked by the MEBN compiler; Prototype MFrag drafting on Starship and VehicleIdentification and score it against the hand-built models; Score LPD drafts (#357) on the evaluation set: share that compile on first try, node recall and posterior error against the hand-written LPDs
    - M2 Ship: not filed yet: Release MEBN 1.27.0: follow the release workflow (version and changelog, user docs and what's-new EN/PT, tag its own release first, then Core bundles it; news after publishing)

Covers: MEBN (model, SSBN, editor).

### `mebn-1.28.0`: MEBN 1.28.0 · Editor revamp

- **Slot:** Later
- **Goal:** The Swing MFrag canvas, node and LPD editing rebuilt on the shared actions; the unplanned editor bugs fixed or closed as not reproducible
- **What it gives users:** A modern desktop MEBN editor in light and dark themes, EN and PT
- **Comes after (soft):** `mebn-case-study`
- **Milestones:**
    - M1 Revamp: [#197](https://github.com/UnBBayes/unbbayes/issues/197 "Cannot instantiate categorical entities [SF bugs #28]"), [#200](https://github.com/UnBBayes/unbbayes/issues/200 "Error while saving ubf file [SF bugs #57]"), [#213](https://github.com/UnBBayes/unbbayes/issues/213 "Resident node name checker's failure [SF bugs #95]"), [#221](https://github.com/UnBBayes/unbbayes/issues/221 "Variations in Naming Convention [SF bugs #110]"), [#222](https://github.com/UnBBayes/unbbayes/issues/222 "Vehicle Identification example is working but ... [SF bugs #115]"), [#227](https://github.com/UnBBayes/unbbayes/issues/227 "Can't delete states [SF bugs #126]"), [#228](https://github.com/UnBBayes/unbbayes/issues/228 "Problems when deleting RV [SF bugs #127]"), [#231](https://github.com/UnBBayes/unbbayes/issues/231 "Table Saving Message [SF bugs #130]"), [#232](https://github.com/UnBBayes/unbbayes/issues/232 "Table compilation error message [SF bugs #131]"), [#237](https://github.com/UnBBayes/unbbayes/issues/237 "Contents of Input nodes are disappearing [SF bugs #137]"), [#257](https://github.com/UnBBayes/unbbayes/issues/257 "If you fail to define the states for a variable, it won't give you a warning [SF bugs #192]"), [#269](https://github.com/UnBBayes/unbbayes/issues/269 "Make it easier to edit networks at lower display resolutions [SF feature-requests #15]")
    - M2 Ship: not filed yet: Release MEBN 1.28.0: follow the release workflow (version and changelog, user docs and what's-new EN/PT, tag its own release first, then Core bundles it; news after publishing)

Covers: MEBN (model, SSBN, editor).

### `mebn-case-study`: MEBN · Case study and parameter learning

- **Slot:** Later
- **Goal:** One open-data MEBN case study with a benchmark against ProbLog, PSL and Markov logic, on an N3 example ontology; learn_parameters fits an MTheory from relational data
- **What it gives users:** The first published MEBN benchmark
- **Comes after (soft):** `mebn-1.27.0`
- **Milestones:**
    - M1 Parameter learning: not filed yet: learn_parameters(mtheory, data) action and MCP tool over the revived HML code (CSV or SQL), with held-out log-likelihood against hand-written LPDs on one example
    - M2 Case study: [#1214](https://github.com/UnBBayes/unbbayes/issues/1214 "Flagship MEBN case study on open data, with a benchmark against ProbLog, PSL and Markov logic") — not filed yet: Release Plug-ins P8 (MEBN, PR-OWL 2 text mode): follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts)

Covers: MEBN (model, SSBN, editor).

### `mebn-1.23.0`: MEBN 1.23.0 · One PR-OWL reader on Java 21

- **Slot:** Later
- **Goal:** PR-OWL 1 and 2 load and save headless through one module on current libraries, on Java 21 and 25; the golden tests are unchanged
- **What it gives users:** Headless MEBN for MCP and CI; about 5,000 duplicate lines gone; no 2006 libraries; core-5.0 unblocked
- **Comes after (soft):** `mebn-1.22.0`
- **Milestones:**
    - M1 Java 21 and one reader: [#1436](https://github.com/UnBBayes/unbbayes/issues/1436 "Java 21/25: OWL API 3.x and the Protégé 4.1 bundles in the PR-OWL 2 modules"), [#344](https://github.com/UnBBayes/unbbayes/issues/344 "MEBN-12: Merge the two PR-OWL 2 implementations"), [#649](https://github.com/UnBBayes/unbbayes/issues/649 "PR-OWL 2 IO ignores the local pr-owl2.owl: the default file path is null while the super constructor runs"), [#650](https://github.com/UnBBayes/unbbayes/issues/650 "Headless loading of PR-OWL 2 files fails in the OWLAPI fallback (built-in RVs not found)"), [#262](https://github.com/UnBBayes/unbbayes/issues/262 "UnBBayes-PR-OWL2 plugin requires direct import of PR-OWL2 schema [SF bugs #199]"), [#252](https://github.com/UnBBayes/unbbayes/issues/252 "Wrong OV argument mapping when saving PR-OWL 2 ontology [SF bugs #183]"), [#250](https://github.com/UnBBayes/unbbayes/issues/250 "PR-OWL 2 plug-in is not properly handling n-ary relationship [SF bugs #180]"), [#393](https://github.com/UnBBayes/unbbayes/issues/393 "ManualFindingsTest: comment says KIF, and the Turtle output lacks owl:/xsd: prefixes"), [#1498](https://github.com/UnBBayes/unbbayes/issues/1498 "PR-OWL 2: requirements/UnBBayesFeatureRecommendation.ubf takes 3 minutes to open") — not filed yet: Design note for one PR-OWL 2 reader: supported files, what changes on save, migration (for TL review); Round-trip tests: load, save and reload every shipped PR-OWL 2 example and compare the MTheory
    - M2 PR-OWL 1 off Protégé 3: [#345](https://github.com/UnBBayes/unbbayes/issues/345 "MEBN-13: Replace Protege 3.2 / Jena 2.4 for PR-OWL 1 I/O") — not filed yet: PR-OWL 1 I/O on OWL API 5; Jena 2.4 to 5 where SPARQL still uses it
    - M3 PR-OWL 2 vocabulary and Central: [#1328](https://github.com/UnBBayes/unbbayes/issues/1328 "PR-OWL 2: SHACL shapes, a stable namespace and Turtle examples"), [#1479](https://github.com/UnBBayes/unbbayes/issues/1479 "Maven Central: MEBN third-party jars (licence check, republish or replace)")
    - M4 Ship: not filed yet: Release MEBN 1.23.0 (PR-OWL 2 text mode and Protégé modules with it): follow the release workflow (version and changelog, user docs and what's-new EN/PT, tag its own release first, then Core bundles it; news after publishing)

Covers: PR-OWL 2 text mode.

### `mebn-1.26.0`: MEBN 1.26.0 · Ontology and SPARQL import

- **Slot:** Later
- **Goal:** Import OWL individuals and SPARQL results as entities (classes to entity types, properties to relationships), through a new SPARQL knowledge base; per-triple confidence as soft evidence
- **What it gives users:** Real ontologies become MEBN entities in one step; tested on the N3 example ontologies
- **Comes after (soft):** `umpst-1.2.0`
- **Milestones:**
    - M1 Import: [#1215](https://github.com/UnBBayes/unbbayes/issues/1215 "MEBN findings from any SPARQL endpoint, with per-triple confidence as soft evidence") — not filed yet: Import wizard with class and property mapping, in Swing (the web import follows on the same actions); Soft-finding type in the KnowledgeBase interface for per-triple confidence
    - M2 Ship: not filed yet: Release MEBN 1.26.0: follow the release workflow (version and changelog, user docs and what's-new EN/PT, tag its own release first, then Core bundles it; news after publishing)

Covers: PR-OWL 2 text mode.

### `mebn-revived`: MEBN family · Revived plug-ins

- **Slot:** Later
- **Goal:** HML, SSMSBN and SciCast build from source, pass their tests and ship; the PROGNOS audit (#157) is done
- **What it gives users:** HML for MEBN learning research (R6 needs #157); SSMSBN and SciCast usable again
- **Comes after (soft):** `mebn-1.23.0`
- **Milestones:**
    - M1 Revive: [#157](https://github.com/UnBBayes/unbbayes/issues/157 "xmlbif.version7 and hmlp depend on PROGNOS plug-ins that are not in the repository"), [#352](https://github.com/UnBBayes/unbbayes/issues/352 "MEBN-20: SSMSBN: key sections by MFrag instance, not MFrag name"), [#353](https://github.com/UnBBayes/unbbayes/issues/353 "MEBN-21: SciCast question generator: guard the combinatorial query expansion")
    - M2 Ship: not filed yet: Release the revived MEBN-family plug-ins: follow the release workflow (version and changelog, user docs and what's-new EN/PT, tag its own release first, then Core bundles it; news after publishing)

Covers: SSMSBN.

### `umpst-1.2.0`: UMP-ST 1.2.0 · PR-OWL 2 generation

- **Slot:** Later
- **Goal:** One UMP-ST plug-in that maps a UMP-ST model to an MTheory and saves it as PR-OWL 2 through the one reader; examples open
- **What it gives users:** UMP-ST goes from requirements to a PR-OWL 2 MTheory that loads and compiles
- **Comes after (soft):** `mebn-1.25.0`
- **Milestones:**
    - M2 Port PR-OWL 2 generation and the third criterion: [#371](https://github.com/UnBBayes/unbbayes/issues/371 "LEARN-15: Merge the two UMP-ST forks or give them distinct ids")
    - M3 Tests and translated windows: not filed yet: Generation test: map a shipped UMP-ST example to an MTheory, save it as PR-OWL 2, reload it with the same MFrags and nodes and compile an SSBN; Test ThirdCriterionOfSelection: undefined nodes are mapped to resident or input nodes; EN/PT bundle keys and theme colours for the ported windows (ThirdCriterionPanel and the mapping panels)
    - M5 Release: not filed yet: Release UMP-ST 1.2: follow the release workflow (version and changelog, user docs and what's-new EN/PT, news post, tag, build and publish the assets, check each download starts); RELEASE row naming the removed generationOfPOPlugin
    - M9 Examples: [#559](https://github.com/UnBBayes/unbbayes/issues/559 "UMP-ST: no example project opens; the ZIP ships no examples")

Covers: UMP-ST (pomcPlugin).
