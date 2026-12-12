---
title: "UnBBayes {{core}}: a security fix and safer saving"
summary: "A fix for XMLBIF files that could read local files, atomic saving, and inference fixes. Please upgrade from 4.38.64 or older."
date: 2026-12-12 # TO BE SET AT PUBLISH: the publishing day (must be the newest post)
image: /news/2026-12-core-stable/02-edit.png
imageAlt: "The asia.net network in the UnBBayes 4.48.85 editor" # Every post has a picture: image and imageAlt are required (the site build fails without them)
draft: true # set to false when the release is published
---

<!-- Draft (UnBBayes/unbbayes#1027). Publish with the release: set draft to false and the date to the publishing
     day in the template, then render with --site. The picture (public/news/2026-12-core-stable/02-edit.png on the site) is from the
     4.48.85 set, docs/assets/whats-new/4.48.85/after/light/02-edit.png. See tools/release/announce/README.md in the main repo. -->

**UnBBayes {{core}} is out**, shortly after [{{published}}](https://unbbayes.org/news/2026-12-new-editor/),
the first release on GitHub. Most of it is bug fixes found while testing {{published}}: {{since_bugs}} fixes
({{since_bug_first}} to {{since_bug_last}}), and the one that matters most is about security.

## Please upgrade: a security fix

UnBBayes {{published}} and every earlier release that reads XMLBIF (`.xml`) files resolve *external XML
entities* (XXE). A crafted file could make the program read a local file or contact a URL, and keep the text in
the network, for example in its name (#752). This affects the desktop application, the MCP server and the web
import. The readers now refuse any `DOCTYPE` declaration, so files written by UnBBayes still open, and a file
that declares an external entity is rejected with an error.

Until you upgrade, open XMLBIF files only from people you trust. If you run the MCP server or a web service on
UnBBayes, upgrade it first, because it accepts files from other people. The
[security note](https://unbbayes.org/unbbayes/project/security-xmlbif-xxe/) has the details and one known limit.

## Saving is atomic

A `.net`, `.dne` or `.xml` file is now written to a temporary file next to the target and renamed over it. If
saving fails in the middle, the old file is still there instead of a half-written one (#1035). Networks that did
not survive a save and open again are fixed too: node names with a space, comma, quote or backslash, a tab in an
XMLBIF name, and a `#` in an explanation text. A truncated `.net` file gives a clear message.

## Inference fixes

New tests found errors that are now fixed: absorbing a message in the junction tree when
tables listed their variables in different orders, temporary tables shared between propagations, a slowdown of up
to 228 times after one huge table, soft evidence applied twice, a wrong joint probability of "not state", and
probabilities of evidence of 0 in influence diagrams.

## Also new

- The new UnBBayes brand mark in the window, the Dock and the About dialog.
- The Learning plug-in has new structure-learning algorithms (scores, tabu search, PC-stable, greedy
  equivalence search, max-min hill climbing, bootstrap arc strength) and a parameter fitter with priors and EM.
- The LPE and Noisy-MAX plug-ins show their names and texts in English and Portuguese.

Every change is in [What's new in {{core}}](https://unbbayes.org/unbbayes/project/whats-new/{{core}}/)
([em português](https://unbbayes.org/unbbayes/pt/novidades/{{core}}/)). [Download UnBBayes {{core}}](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}})
(needs Java 21) and report problems as [GitHub issues](https://github.com/UnBBayes/unbbayes/issues).

<aside class="card next" aria-labelledby="next-title">
  <p class="eyebrow" id="next-title">Where to go next</p>
  <dl>
    <dt><a href="https://unbbayes.org/unbbayes/project/security-xmlbif-xxe/">Security note</a> · <a href="https://unbbayes.org/unbbayes/pt/seguranca-xmlbif/">português</a></dt>
    <dd>The XMLBIF fix (#752): who is affected and what to do.</dd>
    <dt><a href="https://unbbayes.org/unbbayes/tutorials/">Tutorials</a></dt>
    <dd>One task each, start to finish; a test repeats the verified ones on every build.</dd>
    <dt><a href="https://unbbayes.org/unbbayes/user-guide/">User guide</a></dt>
    <dd>Every menu, panel and setting, and the <a href="https://unbbayes.org/unbbayes/user-guide/#known-limits">known limits</a> with what to do about each.</dd>
    <dt><a href="https://unbbayes.org/unbbayes/project/whats-new/{{core}}/">What's new</a> · <a href="https://unbbayes.org/unbbayes/pt/novidades/{{core}}/">português</a></dt>
    <dd>Every change since {{published}}; each release has its own page.</dd>
    <dt><a href="https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}">Release page</a></dt>
    <dd>The download, its SHA-256 checksums, and the full release notes.</dd>
    <dt><a href="https://github.com/UnBBayes/unbbayes/issues">Issues</a></dt>
    <dd>Report a problem or an idea.</dd>
  </dl>
</aside>
