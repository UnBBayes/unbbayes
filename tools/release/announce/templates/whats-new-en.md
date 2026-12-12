# What's new in {{core}}

UnBBayes {{core}} (December 2026) follows [{{published}}](https://github.com/UnBBayes/unbbayes/releases/tag/v{{published}}),
published on 6 December 2026 as the first release from GitHub since 4.22.18 (March 2020). Download {{core}} from the
[{{core}} release page](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}})
and follow [Install and run](../../get-started/install.md). The announcement is on the home site:
[UnBBayes {{core}}: security and reliability fixes](https://unbbayes.org/news/2026-12-core-stable/); the one for {{published}}, with before and after pictures, is
[UnBBayes {{published}}: a new editor](https://unbbayes.org/news/2026-12-new-editor/). This page lists what is new since {{published}}; earlier releases have their own pages, listed in
[What's new](index.md), and {{published}}'s is [here]({{published}}.md).

![asia.net in the {{core}} editor](../../assets/whats-new/{{core}}/after/light/02-edit.png#only-light)
![asia.net in the {{core}} editor](../../assets/whats-new/{{core}}/after/dark/02-edit.png#only-dark)

*Em português: [Novidades da versão {{core}}](../../pt/novidades/{{core}}.md).*

## What changed

{{published}} was published on 6 December 2026. {{core}} adds {{since_bugs}} bug fixes (numbers {{since_bug_first}} to {{since_bug_last}} in
[`RELEASE.txt`](../../../RELEASE.txt)), two small user-visible features and a new version of three plug-ins.

### Security

- **XMLBIF files can no longer read your files.** The XMLBIF (`.xml`) readers resolved *external XML entities*
  (XXE): a crafted file could make UnBBayes read a local file or contact a URL (#752). They now refuse any
  `DOCTYPE` declaration. UnBBayes {{published}} and older are affected, in the desktop application, the MCP server
  and the web import. The [security note](../security-xmlbif-xxe.md) says what to do; until you upgrade, open
  XMLBIF files only from people you trust.

### Files

- **Saving is atomic** (#1035): a `.net`, `.dne` or `.xml` file is written to a temporary file next to the
  target and then renamed over it, so a failure in the middle leaves the old file intact instead of a
  half-written one.
- Round trips that lost data are fixed: a `.net` node name with a space, comma, quote, backslash or open
  parenthesis (#775, #879) and a `#` in an explanation text; a tab or line feed in an XMLBIF node or state name
  (#777). A truncated `.net` file now reports that it does not conform instead of throwing a
  `NullPointerException` (#776), and networks whose stored tables carry tiny float noise, such as
  `Pathfinder.net`, compile instead of being refused as "not a distribution" (#714).

### Inference

- Junction tree: absorbing a message was wrong when the tables listed their variables in different orders
  (#815); propagations in one session shared temporary tables and could corrupt each other (#816); after one
  huge table every later propagation was up to 228 times slower (#838); marginals lost precision on very large
  cliques (#847); inference no longer depends on object identity hash codes (#760).
- Evidence: the joint probability of "not state" on a node with three or more states was wrong (#920);
  entering a new soft-evidence likelihood without a reset applied the old and the new one (#921); conditional
  soft evidence on nodes with no common clique gives a clear error instead of a `NullPointerException` (#922).
  Influence diagrams: the probability of evidence was 0 after any finding and chance marginals were not
  normalised (#193). `getAllDSeparatedNodes` missed nodes when given every node of the network (#192).

### The editor

- The window, Dock, About dialog and launcher icons show the **new UnBBayes brand mark**, the same as the
  website's (#1271).
- Resizing or moving a node while its arcs were being added or removed could throw a
  `ConcurrentModificationException` (#1289).
- The learning dialog's English title is "Edit the Learned Network" (#245), and menus that plug-ins add never
  come after **Help**, which is always the last menu (#242).

### Plug-ins

- **Learning** ({{plugin:unbbayes.learning}}): new structure-learning algorithms (BDeu, BIC, AIC and K2 scores; tabu search and hill
  climbing with restarts; PC-stable; greedy equivalence search; max-min hill climbing; bootstrap arc strength),
  required and forbidden arcs, and a parameter fitter with priors and EM. Tools > Learning fills in missing
  values with one EM over the whole network.
- **LPE junction tree** ({{plugin:unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm}}) and **Noisy-MAX** ({{plugin:unbbayes.prs.bn.inference.extension.NoisyMax}}): algorithm names, option panels, tab names and
  status texts follow the interface language (#534, #554).

### For developers

- A plug-in can name a **resource bundle** for the names and descriptions of the probability-function panels it
  adds (the optional parameter `resourceBundle` of the `ProbabilityFunctionPanel` extension point), so their tab
  names follow the user's language (#554).
- In the [action layer](../../developer/action-layer.md), `remove_node` no longer fails after `set_states` on a
  compiled network (#789).

## Version numbers

Every component of UnBBayes is numbered `major.features.bugs`, counting features and bug fixes since its first
release. From 4.22.18 to {{core}} the core gained **{{features}} features** (numbers {{feature_first}} to {{feature_last}}) and **{{bugs}} bug fixes**
({{bug_first}} to {{bug_last}}). The full list, with the GitHub issue of each item, is in [`RELEASE.txt`](../../../RELEASE.txt). Each
plug-in has its own number and `RELEASE.txt` in its module. "Names and versions" in
[CONTRIBUTING.md](../../../CONTRIBUTING.md) explains the scheme.

## Requirements

- **Java 21.** UnBBayes is built and tested with Java 21.
- The download is `unbbayes-{{core}}.zip`; the program inside is `unbbayes.jar`. Plug-ins are separate ZIPs
  on the same release page.

## Reporting problems

Report problems in the [GitHub issues](https://github.com/UnBBayes/unbbayes/issues).
