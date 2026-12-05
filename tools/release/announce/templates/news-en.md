# UnBBayes {{core}}: a new editor

*December 2026. Em português: [UnBBayes {{core}}: um editor novo](../pt/noticia-2026-12-editor-novo.md).*

UnBBayes is a free, open-source editor and framework for probabilistic networks: Bayesian networks, influence
diagrams and, with plug-ins, Multi-Entity Bayesian Networks (MEBN/PR-OWL), learning and sampling. It was started
at the University of Brasília (UnB), and its last release, 4.22.18, came out in March 2020.

**UnBBayes {{core}} is out**, the first release in almost seven years and the first on GitHub. It has a new
editor, an Edit menu with undo, inference that no longer freezes the window, fixes across file formats,
inference and learning, and every plug-in rebuilt and checked against the current core. This post shows the
editor before and after, on the same example and the same window size. Each picture has two tabs: the editor
now, in the site's theme (switch the site between light and dark to see both editor themes), and the same step
in 4.22.18.

## A new look, in light and dark

The editor uses FlatLaf now, with light, dark and system themes (the sun, moon and screen buttons in the
toolbar). Nodes have softer colours and shapes, arcs are thinner, and the icons are SVG, so they stay sharp on
high-resolution screens. Here is the classic "Asia" chest-clinic network (`examples/bn/net/asia.net`):

=== "Now ({{core}})"

    ![asia.net in the {{core}} editor](../assets/news/2026-12-new-editor/after/light/02-edit.png#only-light)
    ![asia.net in the {{core}} editor](../assets/news/2026-12-new-editor/after/dark/02-edit.png#only-dark)

=== "Before (4.22.18)"

    ![asia.net in the 4.22.18 editor](../assets/news/2026-12-new-editor/before/light/02-edit.png)

## Probability tables that match the canvas

Click a node and its table appears above the drawing. The table editor follows the theme too, and its parent
states read as headers instead of saturated blue and yellow cells.

=== "Now ({{core}})"

    ![The table of node D in {{core}}](../assets/news/2026-12-new-editor/after/light/03-table.png#only-light)
    ![The table of node D in {{core}}](../assets/news/2026-12-new-editor/after/dark/03-table.png#only-dark)

=== "Before (4.22.18)"

    ![The table of node D in 4.22.18](../assets/news/2026-12-new-editor/before/light/03-table.png)

## Evidence and posterior probabilities

Compile the network, then double-click states in the evidence tree. Below, a positive X-ray, dyspnoea and a
visit to Asia are entered: tuberculosis (T) rises to 39%, and it *explains away* the X-ray, so lung cancer (L)
drops. The evidence tree now uses the same style as the canvas, and you can order it by graph position,
alphabetically, evidence first or by file order. Compiling runs in the background and can be cancelled.

=== "Now ({{core}})"

    ![Evidence entered in {{core}}](../assets/news/2026-12-new-editor/after/light/04-evidence.png#only-light)
    ![Evidence entered in {{core}}](../assets/news/2026-12-new-editor/after/dark/04-evidence.png#only-dark)

=== "Before (4.22.18)"

    ![Evidence entered in 4.22.18](../assets/news/2026-12-new-editor/before/light/04-evidence.png)

The numbers are the same in both versions: the [first-network tutorial](../get-started/first-network.md)
walks through them, and a test checks every number on that page on each build.

## An Edit menu, with undo

4.22.18 had no Edit menu. {{core}} has Undo, Redo, Cut, Copy, Paste, Delete and Select All, with ⌘ shortcuts
on macOS and Ctrl elsewhere. Every edit can be undone: adding, deleting, moving and resizing nodes, arcs, names,
states and table cells. Copy and paste keep the arcs between the copied nodes and their tables.

![The Edit menu after a cut, with Undo enabled](../assets/news/2026-12-new-editor/after/light/06-edit-menu.png#only-light)
![The Edit menu after a cut, with Undo enabled](../assets/news/2026-12-new-editor/after/dark/06-edit-menu.png#only-dark)

The canvas also zooms and pans (pinch to zoom on a Mac trackpad), and View → Show Grid draws a grid.

## Help that points to this site

The old built-in help (JavaHelp) was years out of date. **Help → User guide** now opens this
documentation site, in Portuguese when the interface is in Portuguese.

=== "Now ({{core}})"

    ![The Help menu in {{core}}](../assets/news/2026-12-new-editor/after/light/05-help-menu.png#only-light)
    ![The Help menu in {{core}}](../assets/news/2026-12-new-editor/after/dark/05-help-menu.png#only-dark)

=== "Before (4.22.18)"

    ![The Help menu in 4.22.18](../assets/news/2026-12-new-editor/before/light/05-help-menu.png)

## A preview: the UnBBayes Assistant

The Help menu also has a new item, **UnBBayes Assistant...**. It opens a chat panel beside the editor where
you can ask about the open network ("How likely is lung cancer if the X-ray is abnormal?") or about
UnBBayes itself. It is a preview: it needs a language model, on your computer (Ollama) or from a cloud
service, and its answers can be wrong. UnBBayes still computes every number, and the assistant shows what it
ran; a number that no UnBBayes tool produced is flagged in red. It changes the network only when you click
**Apply**, and **Edit → Undo** takes the whole change back. See
[The UnBBayes Assistant](../user-guide/assistant.md), and tell us how it goes.

![A conversation about asia.net with a proposed change](../assets/user-guide/assistant-chat-light.png#only-light)
![A conversation about asia.net with a proposed change](../assets/user-guide/assistant-chat-dark.png#only-dark)

## Under the hood

Most of the work does not show in a screenshot:

- UnBBayes builds with **Java 21 and Maven**, and GitHub Actions runs about 850 tests, headless, on every change.
- **File formats**: Netica `.dne` for influence diagrams, and many `.net`, `.dne` and XMLBIF fixes, with
  round-trip tests for every format. Problems that don't stop a file from loading are listed after opening it,
  with line numbers.
- **Inference**: Monte Carlo and likelihood-weighting evaluations give exact posteriors and real error
  estimates; likelihood evidence is fixed.
- **Plug-ins**: MEBN/PR-OWL, learning, sampling, OOBN, MSBN and more are built from one repository against the
  current core. CI installs each plug-in ZIP into a fresh download and checks that it loads, and each
  supported plug-in has a tested [tutorial](../tutorials/index.md).
- The **documentation** moved from the SourceForge wiki to this site, in English with Portuguese pages.

The full list is in [What's new in {{core}}](../project/whats-new.md).

## Try it

1. Install Java 21.
2. Download `unbbayes-{{core}}.zip` from the
   [release page](https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}), unzip it and run `unbbayes.sh`
   (macOS, Linux) or `unbbayes.bat` (Windows).
3. Follow [Your first Bayesian network](../get-started/first-network.md).

Details are in [Install and run](../get-started/install.md). Found a problem or missing a feature? Open a
[GitHub issue](https://github.com/UnBBayes/unbbayes/issues).

## What's next

More tutorials, refreshed every week or two; work on learning Bayesian networks from data; and a look at how
language models could help build and explain networks. Follow along on
[GitHub](https://github.com/UnBBayes/unbbayes).

??? note "How these pictures were made"
    Every picture on this page was made from the code, not by hand: a small program
    (`tools/docs-screenshots/NewsPostShots.java`) opens `asia.net`, does each step through the editor, and
    paints the window into an image at twice its size. The "before" pictures come from the code as imported
    from SVN (commit `eeaad58b0`, version 4.22.18), built with Java 21 on macOS, so they show the old macOS
    look of that version. See `tools/docs-screenshots/README.md` to make them again.
