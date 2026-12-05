---
title: "UnBBayes {{core}}: a new editor"
summary: "The first release since 2020, and the first on GitHub: light and dark themes, an Edit menu with undo, inference that no longer freezes the window, and every plug-in rebuilt."
date: 2026-12-11
issue: 1
image: /news/2026-12-new-editor/after/light/02-edit.png
imageAlt: "The asia.net network in the UnBBayes {{core}} editor"
draft: true
---

<!-- Draft (UnBBayes/unbbayes#406). Publish with the release, after every plug-in and module is verified
     (#408): set draft to false and the date to the publishing day in the template, then render. The pictures in public/news/2026-12-new-editor
     are copies; see tools/release/announce/README.md in the main repo. -->

UnBBayes is a free, open-source editor and framework for probabilistic networks: Bayesian networks, influence
diagrams and, with plug-ins, Multi-Entity Bayesian Networks (MEBN/PR-OWL), learning and sampling. It was
started at the University of Brasília (UnB), and its last release, 4.22.18, came out on SourceForge in March 2020.

**UnBBayes {{core}} is out**, the first release in almost seven years and the first on GitHub. It has a new
editor, an Edit menu with undo, inference that no longer freezes the window, fixes across file formats,
inference and learning, and every plug-in rebuilt and checked against the current core. Below, the same
example in the same window: 4.22.18 on the left, {{core}} on the right in this site's theme (switch the site
between light and dark to see both editor themes).

## A new look, in light and dark

The editor uses FlatLaf now, with light, dark and system themes (the sun, moon and screen buttons in the
toolbar). Nodes have softer colours and shapes, arcs are thinner, and the icons are SVG, so they stay sharp on
high-resolution screens. Here is the classic "Asia" chest-clinic network (`examples/bn/net/asia.net`):

<div class="pair">
  <figure>
    <img src="/news/2026-12-new-editor/before/light/02-edit.png" alt="asia.net in the editor in 4.22.18" />
    <figcaption>Before: 4.22.18, the last release (2020)</figcaption>
  </figure>
  <figure>
    <img class="only-light" src="/news/2026-12-new-editor/after/light/02-edit.png" alt="asia.net in the editor in {{core}}" />
    <img class="only-dark" src="/news/2026-12-new-editor/after/dark/02-edit.png" alt="asia.net in the editor in {{core}}, dark theme" />
    <figcaption>Now: {{core}}</figcaption>
  </figure>
</div>

## Probability tables that match the canvas

Click a node and its table appears above the drawing. The table editor follows the theme too, and its parent
states read as headers instead of saturated blue and yellow cells.

<div class="pair">
  <figure>
    <img src="/news/2026-12-new-editor/before/light/03-table.png" alt="The table of node D in 4.22.18" />
    <figcaption>Before: 4.22.18, the last release (2020)</figcaption>
  </figure>
  <figure>
    <img class="only-light" src="/news/2026-12-new-editor/after/light/03-table.png" alt="The table of node D in {{core}}" />
    <img class="only-dark" src="/news/2026-12-new-editor/after/dark/03-table.png" alt="The table of node D in {{core}}, dark theme" />
    <figcaption>Now: {{core}}</figcaption>
  </figure>
</div>

## Evidence and posterior probabilities

Compile the network, then double-click states in the evidence tree. Below, a positive X-ray, dyspnoea and a
visit to Asia are entered: tuberculosis (T) rises to 39%, and it *explains away* the X-ray, so lung cancer (L)
drops. The numbers are the same in both versions. The evidence tree now uses the same style as the canvas,
and compiling runs in the background and can be cancelled.

<div class="pair">
  <figure>
    <img src="/news/2026-12-new-editor/before/light/04-evidence.png" alt="Evidence entered in 4.22.18" />
    <figcaption>Before: 4.22.18, the last release (2020)</figcaption>
  </figure>
  <figure>
    <img class="only-light" src="/news/2026-12-new-editor/after/light/04-evidence.png" alt="Evidence entered in {{core}}" />
    <img class="only-dark" src="/news/2026-12-new-editor/after/dark/04-evidence.png" alt="Evidence entered in {{core}}, dark theme" />
    <figcaption>Now: {{core}}</figcaption>
  </figure>
</div>

The [first-network tutorial](https://unbbayes.github.io/unbbayes/get-started/first-network/) walks through these numbers, and a test checks
every number on that page on each build.

## An Edit menu, with undo

4.22.18 had no Edit menu. {{core}} has Undo, Redo, Cut, Copy, Paste, Delete and Select All, with ⌘ shortcuts
on macOS and Ctrl elsewhere. Every edit can be undone: adding, deleting, moving and resizing nodes, arcs,
names, states and table cells. Copy and paste keep the arcs between the copied nodes and their tables. The
canvas also zooms and pans (pinch to zoom on a Mac trackpad).

<figure>
  <img class="only-light" src="/news/2026-12-new-editor/after/light/06-edit-menu.png" alt="The Edit menu after a cut, with Undo enabled" />
  <img class="only-dark" src="/news/2026-12-new-editor/after/dark/06-edit-menu.png" alt="The Edit menu after a cut, with Undo enabled, dark theme" />
</figure>

## Help that points to the documentation

The old built-in help was years out of date. **Help → User guide** now opens the
[documentation site](https://unbbayes.github.io/unbbayes/), in Portuguese when the interface is in Portuguese. Its tutorials are tested:
CI repeats their steps and checks the numbers on each page.

<div class="pair">
  <figure>
    <img src="/news/2026-12-new-editor/before/light/05-help-menu.png" alt="The Help menu in 4.22.18" />
    <figcaption>Before: 4.22.18, the last release (2020)</figcaption>
  </figure>
  <figure>
    <img class="only-light" src="/news/2026-12-new-editor/after/light/05-help-menu.png" alt="The Help menu in {{core}}" />
    <img class="only-dark" src="/news/2026-12-new-editor/after/dark/05-help-menu.png" alt="The Help menu in {{core}}, dark theme" />
    <figcaption>Now: {{core}}</figcaption>
  </figure>
</div>

## A preview: the UnBBayes Assistant

The Help menu also has a new item, **UnBBayes Assistant...**. It opens a chat panel beside the editor where
you can ask about the open network ("How likely is lung cancer if the X-ray is abnormal?") or about UnBBayes
itself. It is a preview: it needs a language model, on your computer (Ollama) or from a cloud service, and its
answers can be wrong. UnBBayes still computes every number, and the assistant shows what it ran; a number that
no UnBBayes tool produced is flagged in red. It changes the network only when you click **Apply**, and
**Edit → Undo** takes the whole change back. See [The UnBBayes Assistant](https://unbbayes.github.io/unbbayes/user-guide/assistant/), and
tell us how it goes.

## Under the hood

- UnBBayes builds with **Java 21 and Maven**, and GitHub Actions runs its tests, headless, on every change.
- **File formats**: Netica `.dne` for influence diagrams, and many `.net`, `.dne` and XMLBIF fixes, with
  round-trip tests for every format.
- **Plug-ins**: MEBN/PR-OWL, learning, sampling, OOBN, MSBN and more are built from one repository against the
  current core. CI installs each plug-in ZIP into a fresh download and checks that it loads.
- **{{features}} new features and {{bugs}} bug fixes** since 4.22.18. Every one is listed in
  [What's new in {{core}}](https://unbbayes.github.io/unbbayes/project/whats-new/)
  ([em português](https://unbbayes.github.io/unbbayes/pt/novidades/)).

## Try it

[Download UnBBayes {{core}}](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}) (needs Java 21),
unzip it and run `./unbbayes.sh` (`unbbayes.bat` on Windows), then follow
[Your first Bayesian network](https://unbbayes.github.io/unbbayes/get-started/first-network/). Bug reports and ideas are welcome as
[GitHub issues](https://github.com/UnBBayes/unbbayes/issues).

## What's next

More tutorials, refreshed every week or two; work on learning Bayesian networks from data; and a look at how
language models could help build and explain networks. Follow along on
[GitHub](https://github.com/UnBBayes/unbbayes).

*Every picture here was made from the code, not by hand: a small program opens `asia.net`, does each step
through the editor and paints the window at twice its size. The "before" pictures come from the code as
imported from SourceForge (version 4.22.18), built and run with Java 21 on macOS.*
