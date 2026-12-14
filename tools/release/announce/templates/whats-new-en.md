# What's new in {{core}}

UnBBayes {{core}} (December 2026) follows [{{published}}](https://github.com/UnBBayes/unbbayes/releases/tag/v{{published}}),
published on 12 December 2026. Download {{core}} from the
[{{core}} release page](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}})
and follow [Install and run](../../get-started/install.md). Earlier releases have their own pages, listed in
[What's new](index.md); {{published}}'s is [here]({{published}}.md).

*Em português: [Novidades da versão {{core}}](../../pt/novidades/{{core}}.md).*

{{core}} is the first release numbered by the new rule: plain semantic versions (`major.minor.patch`), described in
[Versioning](../../design/versioning.md). The core's old `major.features.bugs` counts stop at {{published}}; the
fixes of this release are still listed in [`RELEASE.txt`](../../../RELEASE.txt). The Desktop download carries four
releases that each have their own notes: the core, **Learning {{plugin:unbbayes.learning}}**, the **plug-ins' P1 set** and **Assistant
{{core}}-alpha2**.

## Core

### Fixes

- **After you deleted a node while permanent evidence was set, the next propagation gave wrong probabilities** (#1224):
  it started from the tables of before the evidence. The clique and separator tables are now refreshed in that case too.
- **Help > About shows a real Build ID** (#1402): the UTC build time and the git commit, stamped when the build runs,
  instead of `20211106-01` for every build.
- **`Pathfinder.net` is in the download** (#1404): the incremental junction tree tutorials open
  `examples/bn/net/Pathfinder.net`; a test now fails when a tutorial opens a network the download lacks.

### For developers

- **New Maven coordinates** (#1474): the groupId is `org.unbbayes` in every POM (it was `br.unb.cic`, and `edu.gmu.*`
  in some plug-ins), with the description, URL, licence, developers and SCM that Maven Central requires. The core is
  on Maven Central as `org.unbbayes:unbbayes:{{core}}`. If you depend on the core, change the groupId; 4.48.85 and
  older stay under `br.unb.cic`.
- **The Java Plug-in Framework is `org.unbbayes.thirdparty:jpf:1.5.0-unbbayes.1`** (#1475): the same jar, renamed, with its
  sources and the LGPL text, published on Maven Central, so the core depends only on published versions.
- The Noisy-MAX plug-in requires core 4.48.85 or later (#1250).

### Deprecated

- **The early Spring Boot REST server is deprecated.** `modules/unbbayes.server.springframework.boot` (3 of its 19
  endpoints worked) is deprecated in {{core}}. It still ships in this release and is **removed in 4.50.0**. Use the web
  server's **REST API v1** (`/api/networks`, including `/query` and `/export`). The old code stays in the git history.

## Carried releases

Each shipped on its own on 14 December 2026 (UTC), pinned to the core {{core}} on Maven Central, and its notes say what changed:

- **Assistant {{core}}-alpha2**: more tools for the model, "open a new network" opens a new window, a model-thinking
  setting, answers always after the turn's cards, exact undo and redo, and the probability of evidence in influence
  diagrams. [Notes](https://github.com/UnBBayes/unbbayes/releases/tag/assistant-v{{core}}-alpha2).
- **Learning {{plugin:unbbayes.learning}}**: compressed data files, the Virtual Evidence Learning module no longer claims `.net` files (#565; with Learning installed, File > Open still asks which NET reader to use, #1852), algorithm B
  learns the same network on macOS and Linux, values like `2-4` are read as one value, and PC-stable never returns a
  directed cycle. 1.14.11 was published first with unrelated work inside and is superseded: use {{plugin:unbbayes.learning}}. [Notes](https://github.com/UnBBayes/unbbayes/releases/tag/learning-v{{plugin:unbbayes.learning}}).
- **Plug-ins P1**: PRM (RU) {{plugin:unbbayes.prs.prm2}} (**security**: SQL parameters; MySQL 5.7 is no longer supported, use 8.0 or
  later), PR-OWL 2 (Protégé) {{plugin:unbbayes.gui.mebn.ontology.protege}} (stale examples removed).
  SBN 0.2.0 (reproducible Monte Carlo with `setSeed`) is not part of P1: it ships as an experimental ZIP with the core release. [Notes](https://github.com/UnBBayes/unbbayes/releases/tag/plugins-v{{core}}-p1).

## Requirements

- **Java 21.** UnBBayes is built and tested with Java 21.
- The download is `unbbayes-{{core}}.zip`; the program inside is `unbbayes.jar`. Plug-ins are separate ZIPs
  on the same release page.

## Known limits

- The `unbbayes.io.xmlbif.version7` plug-in module has the same XXE pattern as the readers fixed in 4.48.85 and is not
  in this release's ZIPs ([security note](../security-xmlbif-xxe.md)).
- With the Learning plug-in installed, File > Open on a `.net` file still asks which NET reader to use (#1852): the plug-in ships a second reader.
- PRM (RU) no longer supports MySQL 5.7.
- Each carried release lists its own known limits in its notes.

## Reporting problems

Report problems in the [GitHub issues](https://github.com/UnBBayes/unbbayes/issues).
