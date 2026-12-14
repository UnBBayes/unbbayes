UnBBayes {{core}} follows {{published}} (12 December 2026). It fixes wrong probabilities after deleting a node while permanent evidence is set, puts a real Build ID in Help > About, ships `Pathfinder.net`, and moves the project's Maven coordinates to `org.unbbayes` on Maven Central. It is the first release numbered by plain semantic versions, and it carries Learning {{plugin:unbbayes.learning}}, the plug-ins' P1 set and Assistant {{core}}-alpha2, each released on its own. **The early Spring Boot REST server is deprecated and will be removed in 4.50.0.**

- **Read about it:** [What's new in {{core}}](https://unbbayes.org/unbbayes/project/whats-new/{{core}}/) and the announcement on [unbbayes.org/news](https://unbbayes.org/news/).
- **Em português:** [Novidades da versão {{core}}](https://unbbayes.org/unbbayes/pt/novidades/{{core}}/).

## Install

1. Install Java 21 (for example [Eclipse Temurin](https://adoptium.net/)).
2. Download `unbbayes-{{core}}.zip` below and unzip it.
3. Run `unbbayes.sh` (macOS, Linux) or `unbbayes.bat` (Windows), or `java -jar unbbayes.jar` in the unzipped folder.
4. To add a plug-in, unzip its ZIP into the `plugins/` folder of the unzipped download. Some plug-ins need another plug-in too; the table below lists them.

Check a download against `SHA256SUMS.txt`: `shasum -a 256 -c SHA256SUMS.txt` on macOS and Linux. Step-by-step instructions: [Install and run](https://unbbayes.org/unbbayes/get-started/install/).

## For developers

The core is on Maven Central: `org.unbbayes:unbbayes:{{core}}` (the groupId was `br.unb.cic`; 4.48.85 and older stay there). Its Java Plug-in Framework dependency is `org.unbbayes.thirdparty:jpf:1.5.0-unbbayes.1`, also on Central.

## Version numbers

From {{core}} every component uses plain semantic versions, `major.minor.patch` ([Versioning](https://github.com/UnBBayes/unbbayes/blob/v{{core}}/docs/design/versioning.md)). The core's earlier `major.features.bugs` counts end at {{published}}. The fixes of this release are listed in [RELEASE.txt](https://github.com/UnBBayes/unbbayes/blob/v{{core}}/RELEASE.txt).

## What's new

**Core**
- After you deleted a node while permanent evidence was set, the next propagation gave wrong probabilities: it started from the tables of before the evidence (#1224).
- Help > About shows the UTC build time and the git commit, stamped when the build runs, instead of `20211106-01` (#1402).
- `Pathfinder.net` is in the download, and a test fails when a tutorial opens a network the download lacks (#1404).
- Maven coordinates `org.unbbayes` with the metadata Maven Central requires (#1474); the Java Plug-in Framework as `org.unbbayes.thirdparty:jpf:1.5.0-unbbayes.1` (#1475).
- **Deprecated:** the early Spring Boot REST server (`modules/unbbayes.server.springframework.boot`). It ships in this release and is removed in 4.50.0. Use the web server's REST API v1.

**Carried releases, each with its own notes**
- [Assistant {{core}}-alpha2](https://github.com/UnBBayes/unbbayes/releases/tag/assistant-v{{core}}-alpha2): more tools for the model, a new window for "open a new network", a model-thinking setting, exact undo and redo, and the probability of evidence in influence diagrams.
- [Learning {{plugin:unbbayes.learning}}](https://github.com/UnBBayes/unbbayes/releases/tag/learning-v{{plugin:unbbayes.learning}}): compressed data files, the Virtual Evidence Learning module no longer claims `.net` files (#565; with Learning installed, File > Open still asks which NET reader to use, #1852), algorithm B learns the same network on macOS and Linux, values like `2-4` read as one value, and PC-stable never returns a directed cycle. (1.14.11 was published first and is superseded by this one.)
- [Plug-ins P1](https://github.com/UnBBayes/unbbayes/releases/tag/plugins-v{{core}}-p1): PRM (RU) {{plugin:unbbayes.prs.prm2}} (security: SQL parameters; MySQL 5.7 is no longer supported), PR-OWL 2 (Protégé) {{plugin:unbbayes.gui.mebn.ontology.protege}}. SBN 0.2.0 (reproducible Monte Carlo with `setSeed`) is not part of P1: it ships as an experimental ZIP with this release.

## Plug-ins in this release

Each plug-in ZIP below was installed into a fresh copy of this download and checked to load. **Supported** plug-ins have a tested tutorial ([Tutorials](https://unbbayes.org/unbbayes/tutorials/)); **experimental** ones have a short try-it page.

{{plugin_table}}

## Known issues

- **MLN** inference needs a PostgreSQL server, and **PR-OWL 2 RL** queries need a GraphDB server; the tutorials show how to set them up (#511, #606).
- The `unbbayes.io.xmlbif.version7` plug-in module has the same XXE pattern as the readers fixed in 4.48.85 and is not fixed (it does not build today); it is not in this release's ZIPs. See the [security note](https://unbbayes.org/unbbayes/project/security-xmlbif-xxe/).
- With the Learning plug-in installed, **File > Open** on a `.net` file still asks which NET reader to use: the plug-in ships a second reader, `CountCompatibleNetIO` ([#1852](https://github.com/UnBBayes/unbbayes/issues/1852)).
- Module tests are green in CI ([#500](https://github.com/UnBBayes/unbbayes/issues/500)); a few flaky or failing tests are tracked ([#882](https://github.com/UnBBayes/unbbayes/issues/882), [#887](https://github.com/UnBBayes/unbbayes/issues/887)).

Please report problems as [GitHub issues](https://github.com/UnBBayes/unbbayes/issues).

## Thanks

UnBBayes was started at the University of Brasília (UnB). Thanks to everyone who has worked on it over the years.
