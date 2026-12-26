<!-- Draft for Rommel. Not sent or posted anywhere. Post only after v{{core}} is published. -->

# Announcement (English)

## Mailing list / long form

**Subject:** UnBBayes {{core}} released: Netica files give the right answers

Hello,

UnBBayes {{core}} is out. UnBBayes is a free, open-source editor and framework for probabilistic networks
(Bayesian networks, influence diagrams, and MEBN/PR-OWL through plug-ins), started at the University of Brasília.
It follows 4.53.0 (December 2026).

What is new:

- UnBBayes enters the evidence that a Netica file (.dne) was saved with, when you compile it the first time.
- A node without a table no longer gets a result that Netica had saved as its table. Some answers change, so please open such
  files again, as Netica saved them.
- More Netica files open. When one can't be read, the message names the node and says why.
- Influence diagrams no longer need an order between decisions that don't depend on each other.

On Maven Central shortly after this release: org.unbbayes:unbbayes:{{core}}.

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

UnBBayes {{core}} is out: Netica files open with the evidence they were saved with, and give the right answers. Download: https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}

## Longer social post (LinkedIn and similar)

UnBBayes, the open-source Bayesian network editor started at the University of Brasília, has a new release:
{{core}}.

[Optional personal line from Rommel.] Netica files now open with the evidence
they were saved with, and give the right answers.

Download: https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}
