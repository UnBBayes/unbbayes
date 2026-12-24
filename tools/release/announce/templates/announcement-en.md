<!-- Draft for Rommel. Not sent or posted anywhere. Post only after v{{core}} is published. -->

# Announcement (English)

## Mailing list / long form

**Subject:** UnBBayes {{core}} released: right answers from contradicting findings

Hello,

UnBBayes {{core}} is out. UnBBayes is a free, open-source editor and framework for probabilistic networks
(Bayesian networks, influence diagrams, and MEBN/PR-OWL through plug-ins), started at the University of Brasília.
It follows 4.51.0 and fixes wrong probabilities. Nothing else changes.

What is new:

- Findings that contradict each other, or many findings together, get the right answer.
- Findings that can't all be true get a message, instead of 0 for every probability.
- The probability of the evidence is right with many findings.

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

UnBBayes {{core}} is out. It fixes wrong probabilities from many findings, or from findings that contradict each other. Please update. Download: https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}

## Longer social post (LinkedIn and similar)

UnBBayes, the open-source Bayesian network editor started at the University of Brasília, has a new release:
{{core}}.

[Optional personal line from Rommel.] It fixes wrong probabilities: with many findings, or findings that contradict each
other, 4.51.0 and earlier could give a wrong answer with no error. Please update.

Download: https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}
