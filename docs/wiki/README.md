# UnBBayes wiki

These pages are a copy of the [UnBBayes wiki on SourceForge](https://sourceforge.net/p/unbbayes/wiki/browse_pages/),
converted to GitHub Markdown (issue #145). Start with [Home](home.md).

The text is the SourceForge text. Only links and formatting were converted, plus the corrections
listed in [Changes made here](#changes-made-here). What looks outdated is listed in
[Review notes](#review-notes) and has not been rewritten yet.

<!-- BEGIN GENERATED INDEX (tools/wiki-import/import_wiki.py) -->
16 pages, imported from <https://sourceforge.net/p/unbbayes/wiki/browse_pages/>.

| Page | Last edited on SourceForge | Copied | Attachments |
|---|---|---|---|
| [Home](home.md) | 2022-03-30 | 2026-12-03 |  |
| [A tutorial on how to create Monte Carlo samples](a-tutorial-on-how-to-create-monte-carlo-samples.md) | 2015-12-15 | 2026-12-03 |  |
| [Batch insertion of findings in MEBN](batch-insertion-of-findings-in-mebn.md) | 2025-05-15 | 2026-12-03 |  |
| [Building a plug-in with Eclipse](building-a-plug-in-with-eclipse.md) | 2025-05-27 | 2026-12-03 |  |
| [Compatibility issue of OpenJDK and JPF](compatibility-issue-of-openjdk-and-jpf.md) | 2021-04-09 | 2026-12-03 |  |
| [Dependency to JUnit in old protege jars](dependency-to-junit-in-old-protege-jars.md) | 2021-04-25 | 2026-12-03 |  |
| [Dynamic recursive models in UnBBayes-MEBN](dynamic-recursive-models-in-unbbayes-mebn.md) | 2024-01-22 | 2026-12-03 | 18 |
| [Installation Instruction of UnBBayes-MEBN plug-in and links to tutorials](installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md) | 2025-05-27 | 2026-12-03 |  |
| [License](license.md) | 2021-06-12 | 2026-12-03 |  |
| [My First Plug-In](my-first-plug-in.md) | 2022-10-13 | 2026-12-03 |  |
| [Running UnBBayes in debug mode](running-unbbayes-in-debug-mode.md) | 2021-05-24 | 2026-12-03 |  |
| [The "unbbayes.prs.mebn.ontology.prowl2.textmode" plug-in](the-unbbayes-prs-mebn-ontology-prowl2-textmode-plug-in.md) | 2023-01-27 | 2026-12-03 | 4 |
| [Typed entities in UnBBayes-MEBN](typed-entities-in-unbbayes-mebn.md) | 2025-05-27 | 2026-12-03 |  |
| [UnBBayes-Learning](unbbayes-learning.md) | 2020-11-19 | 2026-12-03 | 5 |
| [UnBBayes-MEBN LPD script](unbbayes-mebn-lpd-script.md) | 2024-12-12 | 2026-12-03 | 2 |
| [Using UnBBayes as API](using-unbbayes-as-api.md) | 2025-05-15 | 2026-12-03 |  |
<!-- END GENERATED INDEX -->

## Licence

The wiki does not state a licence for its own text. Its [License](license.md) page says that
UnBBayes is distributed under the [GNU Lesser General Public License](https://www.gnu.org/licenses/lgpl-3.0.html),
and this repository's [LICENSE.txt](../../LICENSE.txt) is the LGPL v3. The pages and their screenshots
are the project's own documentation, written by its developers on the project wiki. They are
included here under the same licence as the rest of UnBBayes (LGPL v3).

Not copied: images that [Home](home.md) loads from other sites (the HML-UnBBayes and
EM-MEBN-training projects). They are still linked from their original addresses.

## Updating the copy

While the SourceForge wiki is still edited, re-run the importer to pick up changes:

```sh
python3 tools/wiki-import/import_wiki.py            # writes docs/wiki/
python3 tools/wiki-import/import_wiki.py --dry-run  # only reports
```

It needs Python 3.8 or later (standard library only) and access to sourceforge.net. It rewrites every
`docs/wiki/<page>.md` and this file's index between the markers. It keeps the rest of this file. A page
whose SourceForge text and date did not change keeps its "Copied" date. Attachments are downloaded
only when missing or when their size changed. The importer also prints the links that still point to
SourceForge SVN and any anchor or image it could not resolve.

Hand edits to the generated pages are lost on the next run. Put lasting corrections in
[`tools/wiki-import/fixes.json`](../../tools/wiki-import/fixes.json) (page, exact text, replacement,
reason). The importer reports a fix that no longer matches, for example after the page was corrected
on SourceForge. Once the maintainers freeze the SourceForge wiki, these files become the source of
truth. From then on, edit them directly and stop running the importer.

### What the conversion does

- `[TOC]` becomes a generated list of contents with GitHub anchors.
- `[[img src=...]]` becomes a Markdown image of the attachment, copied to `docs/wiki/<page>/`. Other
  attachments are copied as well and listed at the end of their page. The `[[project_screenshots]]`,
  `[[members]]`, `[[project_admins]]` and `[[download_button]]` macros on Home become links to the
  SourceForge project.
- Links to other wiki pages (full URLs or `[Page Name]`) become links to the local `.md` files. The
  Allura anchors are mapped to GitHub's (for example `#the-cardinality-function`). "Browse Pages"
  links to this index.
- Links into SVN trunk point to this repository when the file exists here.
  `trunk/UnBBayes/<path>` becomes `<path>` at the repository root, with the line anchor (`#l71` becomes
  `#L71`). `trunk/<plug-in>/<path>` becomes `modules/<plug-in>/<path>`. On `main` the plug-ins are not
  there yet (PR #144), so those links still point to SourceForge. Re-running the importer after #144
  is merged rewrites them. A test run against the #144 tree resolved all of them. The line
  anchors were checked against `main` and the #144 tree.
- Formatting that Allura accepts but GitHub does not: `#Heading` without a space and
  `##Heading##`; indented code blocks that start with `::java`, `:::prolog` or `::turtle` (now fenced
  blocks with that language); a multi-line `<code>` block (My First Plug-In); `< https://... >`
  autolinks with spaces; `<[url](url)>`; a link reference definition directly under a paragraph; one
  `http://https://` link; `./#footnote1` links. Line endings are now LF.
- Comment threads under pages were not copied. Home has 2 comments and My First Plug-In has 1. Each
  of those pages links to its original.

## Changes made here

Corrections to clearly wrong one-liners, applied by the importer from `tools/wiki-import/fixes.json`:

| Page | Was | Now | Why |
|---|---|---|---|
| [Batch insertion of findings in MEBN](batch-insertion-of-findings-in-mebn.md) | "batch-inserts findings as text files in KIF" (PR-OWL 2 section) | "batch-inserts findings as OWL text files (Turtle syntax)" | `ManualFindingsTest` writes Turtle; the sentence was copied from the PR-OWL 1 section |
| [Using UnBBayes as API](using-unbbayes-as-api.md) | `TextModeRunnerTest.java#setup()` | `TextModeRunnerTest.java#setUp()` | the method is `setUp()` (a JUnit 3 `TestCase`); there is no `setup()` |

## Review notes

Each page was read against `main` (the core, at the repository root) and against the plug-ins in PR #144
(branch `feat/140-svn-import`, under `modules/`). These notes list what looks outdated. The pages
themselves were not rewritten.

Common to most pages:

- Version numbers. The pages describe core 4.22.18, UnBBayes-MEBN 1.18.14 (LPD script: 1.14.13),
  PR-OWL 2 1.2.7 and Learning 1.2.2. The sources are now core 4.22.19-SNAPSHOT (`pom.xml`), MEBN
  1.19.15-SNAPSHOT, PR-OWL 2 (Protégé) 1.2.7-SNAPSHOT, textmode 0.0.1-SNAPSHOT and Learning
  1.3.2-SNAPSHOT (`modules/*/pom.xml` in #144).
- Downloads, tutorials (PDF, DOC) and the discussion forum are on SourceForge. Update those links
  once releases and discussions move to GitHub.
- Building from source is described with Subversion and Eclipse Subversive. It is now `git clone`
  of this repository; the plug-ins are under `modules/` (#144) and build with Maven as described in
  `modules/README.md` (#144).

Per page:

- **[Home](home.md)**
  - "It supports BN, ID, MSBN, OOBN, HBN, MEBN/PR-OWL, PRM, ...": the core covers BN and ID. The
    others are plug-ins (`modules/unbbayes.prs.msbn`, `unbbayes.prs.oobn`, `unbbayes.prs.mebn`,
    `unbbayes.prs.prm`, `unbbayes.learning`, `unbbayes.learning.incrementalLearning` in #144).
  - HBN (hybrid networks) has no module here. The maintainer's reply in the page's comment thread
    says hybrid networks are handled only by third-party plug-ins (the prognos project).
- **[License](license.md)**
  - Matches `LICENSE.txt` (LGPL v3).
  - The commercial-licensing contact and the "discussion page" are SourceForge links.
- **[Using UnBBayes as API](using-unbbayes-as-api.md)**
  - "Building JAR files from the newest source code" describes an SVN checkout. Core links now point
    to this repository: `BaseIO#L26/#L34` and `TestProbabilisticNetwork#L71` still match on `main`.
  - DneIO is described as import-only. `src/main/java/unbbayes/io/DneIO.java` has a `save` method,
    but `getSupportedFileExtensions(false)` returns `null`, so the GUI offers `.dne` for loading
    only. Open PRs #89 and #85 rework `.dne` saving; update this line when they are merged.
  - `LibDAIFactorGraphIO.load` still throws "not implemented", so the page is right about that.
  - `TextModeRunnerTest` is called a "JUnit4 test", but it extends `junit.framework.TestCase` (JUnit 3
    style). The `#l191`/`#l223` anchors land 3 lines above `testCallLaskeyAlgorithm*` (lines 194/226
    in #144).
  - In item 3 of the introduction, "required to access the API functionalities of UnBBayes-MEBN"
    probably means UnBBayes-PR-OWL2. Not changed.
  - The Javadoc link is for Java 11. `main` compiles with source/target 1.8 (`pom.xml`).
  - Typo "Al the jars".
- **[Running UnBBayes in debug mode](running-unbbayes-in-debug-mode.md)**
  - The jar name contains the version (4.22.18).
  - `-d` is still handled in `src/main/java/unbbayes/Main.java`.
  - The command differs from the shipped launchers (`src/assembly/unbbayes.sh`/`.bat`), which also
    set `-Xmx1024M` and a `TransformerFactory` property.
  - Log4j logging (described in `README.txt`) is not mentioned.
- **[Building a plug-in with Eclipse](building-a-plug-in-with-eclipse.md)**
  - The whole page is based on SVN (`svn.code.sf.net` URLs, Subversive). The MEBN plug-in is now
    `modules/unbbayes.prs.mebn` (#144).
  - The `mvn_lib` / `install:install-file` commands are for "older versions" (the page says so).
    Today the core declares an in-project repository, `lib/repository`, in `pom.xml` and ships
    `lib/install_repository.sh`/`.bat`. `modules/unbbayes.prs.mebn/lib/` has the same layout.
  - `mvn assembly:assembly` works only because `pom.xml` pins maven-assembly-plugin 2.5.5. The goal
    was removed in 3.x. `README.txt` gives the same command.
  - `UnBBayesMainDelegator` is still in `src/test/java` of the plug-ins, e.g.
    `modules/unbbayes.prs.mebn/src/test/java/UnBBayesMainDelegator.java`.
  - The screenshot came from a SourceForge discussion attachment and is copied next to the page.
- **[My First Plug-In](my-first-plug-in.md)** (2012)
  - Eclipse-centred. It does not explain `plugin.xml` or JPF extension points.
  - Example plug-ins now exist in `modules/unbbayes.plugins.examples.helloworld` and
    `modules/unbbayes.sample.helloworld` (#144; the latter does not build, see `modules/README.md`).
  - The core's `plugins/` folder has more than `unbbayes.core` and `unbbayes.io.NetIO` today.
  - The stub uses `new Locale("pt")` (deprecated since Java 19) and documents a non-existent
    `AclFormatException`.
- **[Compatibility issue of OpenJDK and JPF](compatibility-issue-of-openjdk-and-jpf.md)**
  - The fix is a patched `jpf-1.5.jar` downloaded from SourceForge. The core depends on
    `net.sf.jpf:jpf:1.5-SNAPSHOT` from `lib/repository/`.
  - Not checked: whether that jar already contains the fix, and whether the problem still occurs on
    current JDKs. If it is fixed, say so on the page or drop the page.
- **[Dependency to JUnit in old protege jars](dependency-to-junit-in-old-protege-jars.md)**
  - The command uses the 4.22.18 jar name and the Windows classpath separator `;` (use `:` on
    Linux/macOS).
  - JUnit 4.12 is old (4.13.2 is current).
  - "UnBBayes is under GPL/LGPL": the project licence is LGPL v3.
- **[UnBBayes-Learning](unbbayes-learning.md)**
  - The source link is SVN; the code is now `modules/unbbayes.learning` (#144, builds).
  - The GUI labels quoted on the page ("Ponctuation", "Ordenation") still match the code
    (`PonctuationToolkit`, `OrdenationInterationController`).
- **[A tutorial on how to create Monte Carlo samples](a-tutorial-on-how-to-create-monte-carlo-samples.md)**
  - Only a link to a PDF on SourceForge files. The code is `modules/unbbayes.simulation.montecarlo.sampling`
    (#144, builds).
- **[Installation Instruction of UnBBayes-MEBN plug-in](installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md)**
  - Download steps follow the SourceForge file tree. PR-OWL 2 comes from "unofficial_versions".
  - The listed contents of `plugins/` are incomplete for the current core, which also ships
    `unbbayes.io.GZIPNetIO`, `unbbayes.io.LibDAIFactorGraphIO` and
    `unbbayes.prs.extension.impl.ProbabilisticNodePluginStub` (`plugins/`, packaged by
    `src/assembly/dist.xml`).
  - The MEBN tutorial PDF is from the 1.14.X folder.
- **[Dynamic recursive models in UnBBayes-MEBN](dynamic-recursive-models-in-unbbayes-mebn.md)**
  - GUI walk-through with 2024 screenshots. The "Is Ordenable" option still exists (`isOrdenable` in
    `EntityEditionPane`, #144). No code references to update.
- **[Batch insertion of findings in MEBN](batch-insertion-of-findings-in-mebn.md)**
  - The API calls were checked against #144 and exist: `PowerLoomKB.getNewInstanceKB`,
    `createGenerativeKnowledgeBase`, `insertEntityInstance`, `insertRandomVariableFinding`,
    `saveFindings`; `unbbayes.io.mebn.prowl2.UbfIO2Simple`; `PROWL2KnowledgeBaseBuilder#buildKB` in
    `modules/unbbayes.prs.mebn.ontology.prowl2.textmode`.
  - The Turtle samples use `owl:` and `xsd:` without declaring those prefixes, as `ManualFindingsTest`
    does. Strict Turtle parsers reject this; whether the OWL API accepts it was not checked.
  - The Java snippet's first comment ("Save the findings as a text file in KIF syntax") is copied from
    `ManualFindingsTest.java` line 105, so fix it there too.
  - The SVN links become `modules/` links once #144 is merged.
- **[The "unbbayes.prs.mebn.ontology.prowl2.textmode" plug-in](the-unbbayes-prs-mebn-ontology-prowl2-textmode-plug-in.md)**
  - The two plug-ins are `modules/unbbayes.gui.mebn.ontology.protege` and
    `modules/unbbayes.prs.mebn.ontology.prowl2.textmode` (#144). Neither builds yet in #144: their
    dependencies are not found.
  - "Protege version 4.1" was not checked.
  - Typos: "pop-as", "Ouput", "scrennshot".
- **[Typed entities in UnBBayes-MEBN](typed-entities-in-unbbayes-mebn.md)**
  - Conceptual; nothing outdated found.
- **[UnBBayes-MEBN LPD script](unbbayes-mebn-lpd-script.md)**
  - Describes version 1.14.13. The parser
    (`modules/unbbayes.prs.mebn/src/main/java/unbbayes/prs/mebn/compiler/Compiler.java`, #144) also
    accepts `UNIFORM()` and user-defined functions contributed by plug-ins (`IUserDefinedFunctionBuilder`).
    Its Javadoc grammar also lists `,` as a MIN/MAX separator, an optional CARDINALITY argument,
    quoted strings and parent arguments in `b_factor` (some marked TODO). The grammar on the page
    should be compared with the parser and updated.
  - The soft/likelihood evidence guide is a `.doc` on SourceForge files.
