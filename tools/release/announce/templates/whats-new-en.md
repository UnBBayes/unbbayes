# What's new in {{core}}

UnBBayes {{core}} (December 2026) follows 4.49.0 (13 December 2026). Download it from the
[{{core}} release page](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}) and follow
[Install and run](../../get-started/install.md). Earlier releases have their own pages, listed in
[What's new](index.md).

![File > Open from Gallery... in the {{core}} desktop application: the gallery's models with their credit, source and licence](../../assets/whats-new/{{core}}/after/light/open-from-gallery.png#only-light)
![File > Open from Gallery... in the {{core}} desktop application: the gallery's models with their credit, source and licence](../../assets/whats-new/{{core}}/after/dark/open-from-gallery.png#only-dark)

*Em português: [Novidades da versão {{core}}](../../pt/novidades/{{core}}.md).*

## What changed

{{core}} is about robust files and honest numbers: bad files fail with a clear message, the numbers are tighter,
and the desktop is easier to use with a screen reader. It adds learning from data to the action layer, a gallery
of networks, and faster compiling of large MEBN ground networks.

### New

- **A gallery of networks** (#1894, #1801). Five bnlearn networks (Sachs, CHILD, Insurance, Hailfinder and
  Win95pts) are in the repository's `examples/gallery/bnlearn/`, with per-table provenance, and their beliefs
  match pgmpy within 1e-5. **File > Open from Gallery...** lists each model with its credit, source and licence,
  downloads it from its source, checks it against a pinned SHA-256 and opens it. The networks are in the
  repository, not in the desktop ZIP.
- **Learning from data in the action layer** (#1088, #1089). `load_data` keeps a data set in the session (a CSV
  file with a header row, or the learning text format), `learn_network` learns a network from it, and `fit_cpts`
  learns the tables of the open network. They appear when a learner is installed: the Learning plug-in 1.16.0,
  which follows this release.
- **Larger MEBN ground networks compile** (#2109, #2069). The junction tree is triangulated with the min-fill
  rule and seeded restarts; on one MEBN study's ground network the largest clique falls from 143,327,232 to
  8,388,608 cells. Posteriors do not change.
- **A demonstration MEBN**, `examples/mebn/ProcurementRedFlags` (#1983): public-procurement red flags with hidden
  variables and noisy-or tables. It is in the repository; every probability is illustrative. See
  [A PR-OWL 2 ontology in the MEBN editor](../../tutorials/prowl2.md#a-second-example-public-procurement-red-flags).
- **Plug-ins can translate their menus** (#552): a resource bundle `<plugin id>.PluginResources` names the menu
  entries and tool tips in each language.
- **Documentation** (#151): five new pages, in English and Portuguese: Evaluating a network, Using UnBBayes as a
  library, Architecture, Plug-ins: overview, and History.

### Fixed

- **log4j 1.2 is removed** (#1735): it reached end of life in 2015 and has open CVEs. Logging goes through SLF4J
  with Log4j 2, and `log4j2.xml` next to the launchers sets the levels. A `log4j.properties` file is no longer
  read.
- **Normalisation is tighter** (#2091): a posterior could sum to 0.9999646; the tolerance is now 1e-6.
- **Corrupted files**: an empty or garbage `.dne` file is refused with an error, not loaded as an empty network
  (#1200); a clique of more than 2^31 cells gives a clear error, not `NegativeArraySizeException` (#2194).
- **Decisions and influence diagrams**: Evaluate on an influence diagram says it works on Bayesian networks only
  (#306), and right-clicking a decision node's state in the evidence tree no longer shows an error (#291).
- **Text-mode evidence files** (`-i FILE`) accept state names with spaces, and an unknown node or state is
  reported with its line number (#292).
- **MEBN queries finish** when a hub's children are all parents of one node (#2069).
- **Accessibility and themes**: the network window's toolbar buttons have names (#1853); Help > About is readable
  in the dark theme, with contrast of at least 4.5:1 (#1854).
- A plug-in whose prerequisite plug-in is missing now gets a console warning instead of vanishing (#2367); the
  Portuguese I/O conflict dialog reads correctly (#2368); the bundled bnlearn networks open laid out, not piled
  at one point (#2467); the Edit the Learned Network dialog opens sized to the network (#491); the compile log no
  longer races with the build (#998); the ALARM example has no overlapping nodes (#1777).
- **UnBBayes Assistant (alpha)** fixes: see the Assistant's own release notes.

### For developers

- **The early Spring Boot REST server is removed in 4.50.0** (#1564): the module `modules/unbbayes.server.springframework.boot`
  and its `/api/networks` endpoints, deprecated in 4.49.0 (#1329). Use the web server's REST API v1.
- `GlobalOptionsDialog`'s algorithm map now has `JRadioButton` keys (#552): a plug-in that overrides it must
  change the key type and be rebuilt. New public types `DataLearner`, `DataTable` and `LearningActions`; the rest
  are additions. The core compiles with one Java level, `--release 8` (#1440).

## Known limits

- **{{core}} is not on Maven Central yet.** The upload waits for Central's monthly cap on new artifact versions,
  until 2027-01-01 (UTC). Until then, use the download.
- **Learning from data needs the Learning plug-in 1.16.0**, which needs core {{core}} and follows this release.
- Compiling a network with a clique above 2^20 cells can take seconds longer (up to 150 extra triangulations).
  Shipped networks are unaffected.
- A URL typed into **File > Open from Gallery...** opens without the SHA-256 check, and the dialog says so.
- With the sampling plug-ins installed (Gibbs Sampling, Logic Sampling, Likelihood Weighting Sampling), opening a network asks which module should handle it. Pick **Probabilistic Network** to open it in the editor with exact inference (junction tree), as the tutorials do ([#2620](https://github.com/UnBBayes/unbbayes/issues/2620)).
- With the PR-OWL 2 RL plug-in installed, opening a `.ubf` file asks for the file format. Pick **UnBBayes File with PR-OWL 2.0** for PR-OWL 2 models ([#2620](https://github.com/UnBBayes/unbbayes/issues/2620)).
- The Assistant is alpha.

## Version numbers

Every component of UnBBayes is numbered `major.features.bugs`, counting features and bug fixes since its first
release. From 4.22.18 to {{core}} the core gained **{{features}} features** (numbers {{feature_first}} to {{feature_last}}) (the patch number restarts at each new feature, so bug fixes are not counted here). The full list, with the GitHub issue of each item, is in [`RELEASE.txt`](../../../RELEASE.txt). Each
plug-in has its own number and `RELEASE.txt` in its module. "Names and versions" in
[CONTRIBUTING.md](../../../CONTRIBUTING.md) explains the scheme.

## Requirements

- **Java 21.** UnBBayes is built and tested with Java 21.
- The download is `unbbayes-{{core}}.zip`; the program inside is `unbbayes.jar`. Plug-ins are separate ZIPs
  on the same release page.

## Reporting problems

Report problems in the [GitHub issues](https://github.com/UnBBayes/unbbayes/issues).
