# UnBBayes wiki

These pages are a copy of the [UnBBayes wiki on SourceForge](https://sourceforge.net/p/unbbayes/wiki/browse_pages/),
converted to GitHub Markdown (issue #145). Start with [Home](home.md).

The pages were converted to GitHub Markdown in #145, then updated by hand for GitHub, git, Maven and the code
on `main` in [#150](https://github.com/UnBBayes/unbbayes/issues/150). They are now **frozen**: the files here are
the source of truth and the importer no longer overwrites them (see [Updating the pages](#updating-the-pages)).
What changed is listed in [Changes made here](#changes-made-here); what is still open, in
[Review notes](#review-notes).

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

## Updating the pages

**Edit the pages in `docs/wiki/` directly**, like any other page of the site. They were frozen in
[#150](https://github.com/UnBBayes/unbbayes/issues/150): each file starts with a `<!-- frozen: edited by hand ... -->`
comment, and the importer, [`tools/wiki-import/import_wiki.py`](../../tools/wiki-import/import_wiki.py), never
rewrites a file that has it, nor its attachments.

The importer is kept only to notice edits made on SourceForge while the SourceForge wiki is still open:

```sh
python3 tools/wiki-import/import_wiki.py --dry-run
```

It needs Python 3.8 or later (standard library only) and access to sourceforge.net. For each frozen page, it
compares the SourceForge "last edited" date with the **Last edited on SourceForge** date in the page's header and
warns when SourceForge is newer. Merge such a change by hand, then update that date in the header. Without
`--dry-run` it also refreshes the index above; it would convert only pages that are not frozen (a page added on
SourceForge). [`tools/wiki-import/fixes.json`](../../tools/wiki-import/fixes.json) no longer applies to frozen pages;
its two corrections are in the pages and listed below. Once the maintainers freeze the SourceForge wiki (with a
banner pointing here), the importer and `fixes.json` can be removed.

The file names and the site navigation were kept, so links to these pages keep working. The page
"Building a plug-in with Eclipse" is now about Maven, but keeps its file name, `building-a-plug-in-with-eclipse.md`.

### What the conversion did (#145)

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
  there yet (PR #144), so the importer left those links pointing to SourceForge; #150 replaced them by
  `modules/...` paths (as text). Once #144 is merged, turn those paths into relative links by hand.
- Formatting that Allura accepts but GitHub does not: `#Heading` without a space and
  `##Heading##`; indented code blocks that start with `::java`, `:::prolog` or `::turtle` (now fenced
  blocks with that language); a multi-line `<code>` block (My First Plug-In); `< https://... >`
  autolinks with spaces; `<[url](url)>`; a link reference definition directly under a paragraph; one
  `http://https://` link; `./#footnote1` links. Line endings are now LF.
- Comment threads under pages were not copied. Home has 2 comments and My First Plug-In has 1. Each
  of those pages links to its original.

## Changes made here

### #1122: downloads point to GitHub Releases

Releases are now published on [GitHub Releases](https://github.com/UnBBayes/unbbayes/releases): the core
`unbbayes-<version>.zip` and one `<plug-in>-<version>-dist.zip` per plug-in (checked on 2026-12-12 against the
assets of 4.38.64). "Download it here" links for the core and the plug-ins now point there; the SourceForge
folders stay linked as the place for older versions. Kept on SourceForge, because they have no GitHub copy yet
(mirroring is [#190](https://github.com/UnBBayes/unbbayes/issues/190)): the PDF and DOC tutorials and the
`jpf-1.5.jar` workaround. Kept as history: the **Source** line of each page, the links to the original pages and
their comments, and the commercial-licensing contact on [License](license.md) (see Review notes).

| Page | What changed |
|---|---|
| [Home](home.md) | Releases are on GitHub Releases; SourceForge files kept for versions up to 4.22.18. |
| [Using UnBBayes as API](using-unbbayes-as-api.md) | Core and plug-in ZIPs from GitHub Releases (core shortcut: `unbbayes-<version>.zip` of the latest release; PR-OWL 2 and UnBBayes-MEBN by their zip names); SourceForge folders kept as older versions. |
| [Installation Instruction of UnBBayes-MEBN plug-in](installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md) | Current binaries on GitHub Releases (skip to step 3); PR-OWL 2 builds since #156 and its zip is in the releases; "Older releases" section unchanged. |
| [UnBBayes-Learning](unbbayes-learning.md) | `unbbayes.learning-<version>-dist.zip` on GitHub Releases; SourceForge kept for older versions. |
| [A tutorial on how to create Monte Carlo samples](a-tutorial-on-how-to-create-monte-carlo-samples.md) | Plug-in zip on GitHub Releases; the PDF tutorial stays on SourceForge (#190). |
| [Dynamic recursive models in UnBBayes-MEBN](dynamic-recursive-models-in-unbbayes-mebn.md) | Plug-in link to GitHub Releases; SourceForge kept for older versions. |

### #311: every page checked on current code

Each page was followed or checked on 2026-12-04 with the core 4.22.19-SNAPSHOT (`main`), the plug-ins of
[PR #161](https://github.com/UnBBayes/unbbayes/pull/161) (`build/148-modules-aggregator`), Java 21 and macOS.
Each page now starts with a "Checked on" box that says what was run and what was only checked in code. The
open questions for the MEBN maintainers were answered from the code (Rommel's request in #311).

| Page | What was checked and changed |
|---|---|
| [Home](home.md) | Feature list compared with the core and `modules/`; the core's API list no longer includes learning (only plug-ins learn). Links answer, except the ACM paper (bot check). |
| [License](license.md) | `LICENSE.txt` is LGPL v3; links answer. The commercial-licensing contact needs a SourceForge sign-in. |
| [Using UnBBayes as API](using-unbbayes-as-api.md) | Build commands run on a fresh clone; `SimpleTextMode` and a save/load program compiled and run against the jar; `TextModeRunnerTest` passes. Item 3 now says PR-OWL 2 (its `pom.xml` and `plugin.xml` depend on UnBBayes-MEBN). `DneIO` saves through the API (#89, #90). |
| [Running UnBBayes in debug mode](running-unbbayes-in-debug-mode.md) | Every command run; the launchers pass `-d` and read `JAVA_OPTS`; a working `log4j.properties` example. |
| [Building a plug-in with Eclipse](building-a-plug-in-with-eclipse.md) | Followed end to end. On Maven 3.10.2, `lib/install_repository.sh` must run before `modules/pom.xml`; the page says so. |
| [My First Plug-In](my-first-plug-in.md) | A plug-in built from scratch as the page says; it loads from source and from its zip. Minimal `pom.xml` and `dist.xml` added. |
| [Compatibility issue of OpenJDK and JPF](compatibility-issue-of-openjdk-and-jpf.md) | Resolved: the fix is in the core and in the bundled JPF jar since April 2021; nine plug-ins load on Java 21. Jar name in `lib/` corrected. |
| [Dependency to JUnit in old protege jars](dependency-to-junit-in-old-protege-jars.md) | macOS command run; JUnit 4.12 matches `pom.xml` and Maven Central. |
| [UnBBayes-Learning](unbbayes-learning.md) | Built and run: K2/MDL, B/GHS and CBL-A learn networks from the example files. Menu is Tools &gt; Learning; label "Scoring"; conditional independence; build, zip and install steps. |
| [A tutorial on how to create Monte Carlo samples](a-tutorial-on-how-to-create-monte-carlo-samples.md) | Built and run: 5,000 samples of `asia.net`, which Learning reads back. What Sampling &gt; Logic Sampling does and writes. |
| [Installation Instruction of UnBBayes-MEBN plug-in](installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md) | Rewritten around building from source, which was run (build, install, launch, plug-in loaded). SourceForge downloads kept as "Older releases". |
| [Dynamic recursive models in UnBBayes-MEBN](dynamic-recursive-models-in-unbbayes-mebn.md) | The PR-OWL 1 example rebuilt through the API: a 3-node SSBN with the probabilities the script implies. PR-OWL 2 steps not checked (#156). |
| [Batch insertion of findings in MEBN](batch-insertion-of-findings-in-mebn.md) | Tests run; `owl:` and `xsd:` prefixes declared and the sample loaded; the snippet says Turtle, not KIF. |
| [The "unbbayes.prs.mebn.ontology.prowl2.textmode" plug-in](the-unbbayes-prs-mebn-ontology-prowl2-textmode-plug-in.md) | Built and installed; all its extensions load. I/O option label corrected. |
| [Typed entities in UnBBayes-MEBN](typed-entities-in-unbbayes-mebn.md) | Checked in code; new resident nodes start with Boolean states. |
| [UnBBayes-MEBN LPD script](unbbayes-mebn-lpd-script.md) | Grammar updated to the 1.19.15 parser; every script on the page parsed by a test; parentheses required for chained operators; the `i` after a comma quirk. |

### #150: updated for GitHub, git and Maven

Commands and claims were checked against `main` (the core) and against the modules tree of
[PR #144](https://github.com/UnBBayes/unbbayes/pull/144) / [PR #161](https://github.com/UnBBayes/unbbayes/pull/161)
(branch `build/148-modules-aggregator`). Links into SourceForge SVN were replaced: core files are links into this
repository; plug-in files are `modules/...` paths, given as text until PR #144 is merged. Downloads, tutorials (PDF,
DOC) and the release binaries are still on SourceForge, so those links were kept (they answered on 2026-12-04).

| Page | What changed |
|---|---|
| [Home](home.md) | Feature list: what is in the core (BN, ID) and what comes from plug-ins (`modules/`, PR #144); HBN only as a deprecated core algorithm and third-party plug-ins. SourceForge macros replaced by links to the docs, GitHub and the install page. HML image over https. |
| [License](license.md) | Link to `LICENSE.txt`; contributions through GitHub issues and pull requests (questions in GitHub Discussions; the SourceForge discussion kept as a read-only archive). |
| [Using UnBBayes as API](using-unbbayes-as-api.md) | Building from source with git and Maven (`assembly:single`, `install`) instead of SVN. Release versions labelled as such. Plug-in code as `modules/` paths, test methods by name instead of line anchors. "JUnit4" tests are JUnit 3 style. DneIO links to the file-format reference. Java 11 Javadoc and Eclipse links replaced by an IDE-neutral sentence. Typo "Al". |
| [Running UnBBayes in debug mode](running-unbbayes-in-debug-mode.md) | `unbbayes-<version>.jar` instead of 4.22.18; the launchers' flags; Log4j section (from `README.txt`); help through GitHub issues. |
| [Building a plug-in with Eclipse](building-a-plug-in-with-eclipse.md) | Rewritten for git and Maven: clone, `mvn install` of the core, `lib/repository` instead of `install:install-file` (old commands kept in a collapsed note), `package assembly:single` instead of `assembly:assembly`, running `UnBBayesMainDelegator` with `mvn exec:java`, an IDE-neutral section. Eclipse screenshot removed. |
| [My First Plug-In](my-first-plug-in.md) | Maven and any IDE instead of Eclipse; the example plug-ins in `modules/`; the core's current `plugins/` folder; the example's `plugin.xml`; stub without `AclFormatException` and with `Locale.forLanguageTag`; how to install the zip. |
| [Compatibility issue of OpenJDK and JPF](compatibility-issue-of-openjdk-and-jpf.md) | "Needs review" note; the JPF jar's file name in `lib/` and where a source build takes it from. |
| [Dependency to JUnit in old protege jars](dependency-to-junit-in-old-protege-jars.md) | `unbbayes-<version>.jar`; classpath separator for Linux/macOS and Windows; LGPL v3; direct Maven Central link to JUnit 4.12 (the version in `pom.xml`). |
| [UnBBayes-Learning](unbbayes-learning.md) | Source in `modules/unbbayes.learning` and how to build it; versions labelled; typos. |
| [A tutorial on how to create Monte Carlo samples](a-tutorial-on-how-to-create-monte-carlo-samples.md) | Where the plug-in's binary and source are; link to the algorithms reference. |
| [Installation Instruction of UnBBayes-MEBN plug-in](installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md) | Mechanical: pointer to building from source, https links, the `plugins/` folder of a current build. |
| [Dynamic recursive models in UnBBayes-MEBN](dynamic-recursive-models-in-unbbayes-mebn.md) | Mechanical: UnBBayes link to GitHub, source path. |
| [Batch insertion of findings in MEBN](batch-insertion-of-findings-in-mebn.md) | Mechanical: SVN links to `modules/` paths. "Needs review" note on the Turtle prefixes and the KIF comment. |
| [The "unbbayes.prs.mebn.ontology.prowl2.textmode" plug-in](the-unbbayes-prs-mebn-ontology-prowl2-textmode-plug-in.md) | Mechanical: SVN links to `modules/` paths, build status (#156), typos. |
| [UnBBayes-MEBN LPD script](unbbayes-mebn-lpd-script.md) | "Needs review" note: the page describes 1.14.13; parser differences listed, grammar not changed. |
| [Typed entities in UnBBayes-MEBN](typed-entities-in-unbbayes-mebn.md) | Not changed (nothing outdated found). |

### #145: one-line corrections

Applied by the importer from `tools/wiki-import/fixes.json` before the pages were frozen:

| Page | Was | Now | Why |
|---|---|---|---|
| [Batch insertion of findings in MEBN](batch-insertion-of-findings-in-mebn.md) | "batch-inserts findings as text files in KIF" (PR-OWL 2 section) | "batch-inserts findings as OWL text files (Turtle syntax)" | `ManualFindingsTest` writes Turtle; the sentence was copied from the PR-OWL 1 section |
| [Using UnBBayes as API](using-unbbayes-as-api.md) | `TextModeRunnerTest.java#setup()` | `TextModeRunnerTest.java#setUp()` | the method is `setUp()` (a JUnit 3 `TestCase`); there is no `setup()` |

## Review notes

In #145 each page was read against `main` (the core) and the plug-ins of PR #144 (under `modules/`). These are the
notes from that review, with their status after [#150](https://github.com/UnBBayes/unbbayes/issues/150) and
[#311](https://github.com/UnBBayes/unbbayes/issues/311).
**Done** means fixed on the page; **Open** means it still needs a decision or a check by a maintainer. In #311 the
questions left for the MEBN maintainers were answered from the code.

Common to most pages:

- **Done.** Building from source used Subversion and Eclipse Subversive. The pages now use `git clone` of this
  repository and Maven; the plug-ins are under `modules/` (#144) and build with `modules/pom.xml` (#148, PR #161).
- **Done.** Version numbers. Commands use `<version>` instead of a fixed version; the versions that remain name
  the published releases (core 4.22.18, UnBBayes-MEBN 1.18.14, PR-OWL 2 1.2.7, Learning 1.2.2) or the version a
  page was written for. The sources are now core 4.22.19-SNAPSHOT (`pom.xml`), MEBN 1.19.15-SNAPSHOT, PR-OWL 2
  (Protégé) 1.2.7-SNAPSHOT, textmode 0.0.1-SNAPSHOT and Learning 1.3.2-SNAPSHOT (`modules/*/pom.xml` in #144).
- **Done (#1122).** Release binaries: the core and plug-in downloads now point to
  [GitHub Releases](https://github.com/UnBBayes/unbbayes/releases); SourceForge is linked for older versions.
- **Open.** Tutorials (PDF, DOC) and the `jpf-1.5.jar` workaround are only on SourceForge. Point to their
  GitHub copies once they are mirrored ([#190](https://github.com/UnBBayes/unbbayes/issues/190)).
- **Open.** Links to plug-in source files are `modules/...` paths as text. Turn them into relative links once
  PR #144 is merged (`mkdocs build --strict` fails on a link to a file that does not exist yet).

Per page:

- **[Home](home.md)**
  - **Done.** "It supports BN, ID, MSBN, OOBN, HBN, MEBN/PR-OWL, PRM, ...": the page now says which are in the core
    and which are plug-ins. HBN: the core has only the deprecated `GaussianMixture`; the maintainer's reply in the
    page's comment thread says hybrid networks are handled by third-party plug-ins (the PROGNOS project).
- **[License](license.md)**
  - **Done.** Matches `LICENSE.txt` (LGPL v3); contributions go through GitHub.
  - **Open.** The commercial-licensing contact is still a SourceForge profile link. A maintainer should say
    whether it is still the right contact.
- **[Using UnBBayes as API](using-unbbayes-as-api.md)**
  - **Done.** SVN checkout replaced by git and Maven. `BaseIO#L26/#L34` and `TestProbabilisticNetwork#L71` still
    match on `main`. `TextModeRunnerTest` methods are named instead of line anchors (`setUp` is line 55,
    `testCallLaskeyAlgorithm*` lines 194/226 in #144). "JUnit4" corrected to JUnit 3 style. Javadoc and Eclipse
    links replaced. Typo "Al the jars".
  - **Done (#311).** `DneIO` saves through the API since #89 and #90; the GUI still offers `.dne` only for
    opening (`getSupportedFileExtensions(false)` returns `null`; see [Netica DNE](../reference/file-formats.md#netica-dne)).
  - `LibDAIFactorGraphIO.load` still throws "not implemented", so the page is right about that.
  - **Done (#311).** Item 3 now says UnBBayes-PR-OWL2: `modules/unbbayes.gui.mebn.ontology.protege` depends on
    and imports the UnBBayes-MEBN plug-in.
- **[Running UnBBayes in debug mode](running-unbbayes-in-debug-mode.md)**
  - **Done.** Jar name with `<version>`; the launchers' flags (`src/assembly/unbbayes.sh`/`.bat`); Log4j (from
    `README.txt`). `-d` is still handled in `src/main/java/unbbayes/Main.java`.
- **[Building a plug-in with Eclipse](building-a-plug-in-with-eclipse.md)**
  - **Done.** Rewritten for git and Maven, with an IDE-neutral section. The `mvn_lib` / `install:install-file`
    commands are kept in a collapsed note for older versions; the core and `modules/unbbayes.prs.mebn` declare
    an in-project repository, `lib/repository`. `assembly:assembly` replaced by `assembly:single` (it works with
    the pinned maven-assembly-plugin 2.5.5 and with 3.x). `mvn -DskipTests package assembly:single` and running
    `UnBBayesMainDelegator` with `mvn exec:java` were run on `modules/unbbayes.prs.mebn`.
  - **Open.** The file name still says "eclipse". Renaming it would break links from outside the site; leave it
    or rename it with a redirect when the pages move into their sections.
  - **Open.** `README.txt` of the core and of the plug-ins still say `assembly:assembly` and describe Eclipse and
    a SourceForge site deploy.
- **[My First Plug-In](my-first-plug-in.md)** (2012)
  - **Done.** Maven instead of Eclipse; the example plug-ins (`modules/unbbayes.plugins.examples.helloworld`,
    `modules/unbbayes.sample.helloworld`, both build with PR #161); the core's `plugins/` folder; the example's
    `plugin.xml`; stub without `new Locale("pt")` and `AclFormatException`.
  - **Open.** JPF extension points are only pointed to (the comments in `plugins/unbbayes.core/plugin.xml`).
    A full plug-in guide is planned in #151.
- **[Compatibility issue of OpenJDK and JPF](compatibility-issue-of-openjdk-and-jpf.md)**
  - **Done (#311).** The fix is in the core (a patched `StandardPluginClassLoader`, commit 43f6cdc56) and in the
    bundled JPF jar (2021-04-16); nine plug-ins, including a plug-in of a plug-in, load on Java 21. The page
    says the workaround is only for older releases.
- **[Dependency to JUnit in old protege jars](dependency-to-junit-in-old-protege-jars.md)**
  - **Done.** Jar name, classpath separator, licence (LGPL v3). JUnit 4.12 kept because the core's `pom.xml`
    uses it (4.13.2 is the latest 4.x).
- **[UnBBayes-Learning](unbbayes-learning.md)**
  - **Done.** Source in `modules/unbbayes.learning` (#144, builds). The GUI labels quoted on the page
    ("Ponctuation", "Ordenation") still match the code (`PonctuationToolkit`, `OrdenationInterationController`).
  - **Open.** The screenshots show the old look (re-capture with #166).
- **[A tutorial on how to create Monte Carlo samples](a-tutorial-on-how-to-create-monte-carlo-samples.md)**
  - **Done.** Points to `modules/unbbayes.simulation.montecarlo.sampling` (#144, builds) and the algorithms reference.
- **[Installation Instruction of UnBBayes-MEBN plug-in](installation-instruction-of-unbbayes-mebn-plug-in-and-links-to-tutorials.md)**
  - **Done.** Pointer to building from source. The #145 note said the core also ships `unbbayes.io.LibDAIFactorGraphIO`
    and `ProbabilisticNodePluginStub`: they are in the repository's `plugins/`, but `src/assembly/dist.xml` packages
    only `unbbayes.core`, `NetIO`, `XMLBIFIO`, `DneIO` and `GZIPNetIO`. The page now says that.
  - **Done (#311).** The page now leads with building from source (run: build, install, launch); the SourceForge
    downloads, including PR-OWL 2 from "unofficial_versions" and the 1.14.X tutorial, are under "Older releases".
- **[Dynamic recursive models in UnBBayes-MEBN](dynamic-recursive-models-in-unbbayes-mebn.md)**
  - **Done.** GUI walk-through with 2024 screenshots. The "Is Ordenable" option still exists (`isOrdenable` in
    `EntityEditionPane`, #144). Only links changed.
- **[Batch insertion of findings in MEBN](batch-insertion-of-findings-in-mebn.md)**
  - **Done.** The API calls were checked against #144 and exist: `PowerLoomKB.getNewInstanceKB`,
    `createGenerativeKnowledgeBase`, `insertEntityInstance`, `insertRandomVariableFinding`, `saveFindings`;
    `unbbayes.io.mebn.prowl2.UbfIO2Simple`; `PROWL2KnowledgeBaseBuilder#buildKB`. SVN links replaced.
  - **Done (#311).** The samples declare `owl:` and `xsd:` and were loaded (`PROWL2KnowledgeBase#loadModule`).
    The OWL API also accepts them undeclared, other Turtle parsers may not. The snippet comment says Turtle.
  - **Open.** Fix `ManualFindingsTest.java` the same way (the "KIF" comment on line 105 and the two prefixes).
- **[The "unbbayes.prs.mebn.ontology.prowl2.textmode" plug-in](the-unbbayes-prs-mebn-ontology-prowl2-textmode-plug-in.md)**
  - **Done.** The two plug-ins are `modules/unbbayes.gui.mebn.ontology.protege` and
    `modules/unbbayes.prs.mebn.ontology.prowl2.textmode` (#144). With PR #161 the text-mode plug-in builds; the
    Protégé one does not (#156, which also confirms the Protégé 4.1 beta dependency). Typos fixed.
  - **Open.** The screenshots were not re-checked against the current GUI.
- **[Typed entities in UnBBayes-MEBN](typed-entities-in-unbbayes-mebn.md)**
  - Conceptual; nothing outdated found.
- **[UnBBayes-MEBN LPD script](unbbayes-mebn-lpd-script.md)**
  - **Done (#311).** The grammar now matches the 1.19.15 parser (`Compiler.java`): `UNIFORM()`, `,` or `;`
    between MIN/MAX arguments, `CARDINALITY()` with or without a varset, parent arguments in conditions.
    Quoted strings are only arguments of user-defined functions, and no plug-in provides one. Every script on
    the page was parsed by a test.
  - **Open.** The soft/likelihood evidence guide is a `.doc` on SourceForge files.
