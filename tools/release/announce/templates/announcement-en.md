<!-- Draft for Rommel. Not sent or posted anywhere. Post only after v{{core}} is published. -->

# Announcement (English)

## Mailing list / long form

**Subject:** UnBBayes {{core}} released: a node can be a number

Hello,

UnBBayes {{core}} is out. UnBBayes is a free, open-source editor and framework for probabilistic networks
(Bayesian networks, influence diagrams, and MEBN/PR-OWL through plug-ins), started at the University of Brasília.
It follows 4.52.2 (December 2026).

What is new:

- A node can be a number, such as a temperature. You give it an average and a standard deviation, and a formula can use the
  numbers above it. UnBBayes shows the curve, and you enter what you measured.
- File > Open Example has a network with numbers, and a tutorial builds it step by step.
- Influence diagrams with several decisions give right numbers while a decision is still open. Some answers change, so
  please look at yours again.
- New probabilities on several nodes end on the numbers you typed.

Not on Maven Central yet: the upload waits for Central's monthly cap, until 2027-01-01 (UTC).

Download (needs Java 21): https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}

Known limits, and what to do about each: https://unbbayes.org/unbbayes/user-guide/#known-limits

Where to go next:

- Tutorials: one task each, start to finish; a test repeats the verified ones on every build.
  https://unbbayes.org/unbbayes/tutorials/
- User guide: every menu, panel and setting, and where to look when something surprises you.
  https://unbbayes.org/unbbayes/user-guide/
- What's new: what is new in this release; each release has its own page.
  https://unbbayes.org/unbbayes/project/whats-new/{{core}}/
- Release page: the download, its SHA-256 checksums, and the full release notes.
  https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}
- Issues: report a problem or an idea. https://github.com/UnBBayes/unbbayes/issues

Rommel Carvalho

## Short post (about 280 characters)

UnBBayes {{core}} is out: a node can now be a number, such as a temperature, with a curve instead of states you cut by hand. Download: https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}

## Longer social post (LinkedIn and similar)

UnBBayes, the open-source Bayesian network editor started at the University of Brasília, has a new release:
{{core}}.

[Optional personal line from Rommel.] A node can now be a number, such as a
temperature: you describe it with an average and a spread, enter what you measured, and see the curve.

Download: https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}
