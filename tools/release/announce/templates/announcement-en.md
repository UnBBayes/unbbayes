<!-- Draft for Rommel. Not sent or posted anywhere. Post only after v{{core}} is published. -->

# Announcement (English)

## Mailing list / long form

**Subject:** UnBBayes {{core}} released: a new editor, undo, and every plug-in rebuilt

Hello,

UnBBayes {{core}} is out. UnBBayes is a free, open-source editor and framework for probabilistic networks
(Bayesian networks, influence diagrams, and MEBN/PR-OWL through plug-ins), started at the University of Brasília.
This is the first release since 4.22.18 in 2020, and the first on GitHub.

What's new:

- A new editor: light, dark and system themes, modern node shapes, a restyled probability table editor.
- An Edit menu with undo and redo for every edit, and cut, copy and paste that keep arcs and tables.
- Zoom and pan, and compiling and evaluating that run in the background and can be cancelled.
- Netica .dne influence diagrams, and fixes across .net, .dne and XMLBIF, with round-trip tests.
- Every plug-in (MEBN/PR-OWL, learning, sampling, OOBN, MSBN and more) rebuilt against the current core, and
  checked to load from its ZIP.
- A preview of the UnBBayes Assistant (Help menu): ask about your network in plain language. It needs a
  language model (local or cloud); UnBBayes computes every number and you approve every change.
- Java 21, Maven, about 850 tests in CI, and a new documentation site with tested tutorials, in English with
  Portuguese pages.

Before and after pictures: https://unbbayes.github.io/news/2026-12-new-editor/
Download (needs Java 21): https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}
Documentation: https://unbbayes.github.io/unbbayes/

Bug reports and ideas are welcome as GitHub issues: https://github.com/UnBBayes/unbbayes/issues

Rommel Carvalho

## Short post (about 280 characters)

UnBBayes {{core}} is out: the first release of the open-source Bayesian network editor since 2020. New look with
dark mode, undo/redo, zoom, background inference, and every plug-in rebuilt. Before/after:
https://unbbayes.github.io/news/2026-12-new-editor/

## Longer social post (LinkedIn and similar)

UnBBayes, the open-source Bayesian network editor started at the University of Brasília, has its first release
since 2020: {{core}}.

[Optional personal line from Rommel.] This release brings a new editor (light and dark themes, modern nodes, undo and redo for
every edit, zoom), inference that runs in the background, many file-format fixes, and every plug-in rebuilt and
checked against the current core. The documentation moved to a new site, where each tutorial is tested: CI
repeats its steps and checks every number on the page.

Before and after pictures: https://unbbayes.github.io/news/2026-12-new-editor/
Download: https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}

Suggested image: `docs/assets/whats-new/after/light/04-evidence.png`, or the before/after pair of
`02-edit.png` side by side (the "before" one is in the home-site repo, `public/news/2026-12-new-editor/before/`).
