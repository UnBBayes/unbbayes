<!-- Draft for Rommel. Not sent or posted anywhere. Post only after v{{core}} is published. -->

# Announcement (English)

## Mailing list / long form

**Subject:** UnBBayes {{core}} released: robust files, a gallery of networks and learning from data in the action layer

Hello,

UnBBayes {{core}} is out. UnBBayes is a free, open-source editor and framework for probabilistic networks
(Bayesian networks, influence diagrams, and MEBN/PR-OWL through plug-ins), started at the University of Brasília.
It follows 4.49.0 (13 December 2026).

What is new:

- File > Open from Gallery... lists five bnlearn networks (Sachs, CHILD, Insurance, Hailfinder, Win95pts) with
  their credit, source and licence, checks each download against a pinned SHA-256 and opens it.
- `load_data`, `learn_network` and `fit_cpts` bring learning from data to the action layer (the Learning
  plug-in 1.16.0 follows this release).
- Large MEBN ground networks compile: the largest clique of one study falls from 143 million to 8 million cells.
- log4j 1.2 is removed. Posteriors are normalised to 1e-6. Empty or garbage .dne files are refused with an error.
  The network window's toolbar has names for screen readers.
- The early Spring Boot REST server module is removed; its replacement, the web server's REST API v1, comes with Web 1.1.0, the next release.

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

UnBBayes {{core}} is out: a gallery of bnlearn networks (File > Open from Gallery...), learning from data in the action layer, faster MEBN compiling, log4j 1.2 removed. Download: https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}

## Longer social post (LinkedIn and similar)

UnBBayes, the open-source Bayesian network editor started at the University of Brasília, has a new release:
{{core}}.

[Optional personal line from Rommel.] It adds a gallery of five bnlearn networks with credit, source and licence,
learning from data in the action layer, and faster compiling of large MEBN ground networks. It removes log4j 1.2,
tightens the numbers and gives the network window's toolbar names for screen readers.

Download: https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}
