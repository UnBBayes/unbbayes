<!-- Draft for Rommel. Not sent or posted anywhere. Post only after v{{core}} is published. -->

# Announcement (English)

## Mailing list / long form

**Subject:** UnBBayes {{core}} released: probabilities as ranges, not only as single numbers

Hello,

UnBBayes {{core}} is out. UnBBayes is a free, open-source editor and framework for probabilistic networks
(Bayesian networks, influence diagrams, and MEBN/PR-OWL through plug-ins), started at the University of Brasília.
It follows 4.50.0 (23 December 2026).

What is new:

- Interval answers: when the numbers of a table are known only as ranges, UnBBayes gives the lowest and highest
  probability they allow, in the desktop, in the action layer and in the MCP server.
- Plug-ins also load from a folder of your own, ~/.unbbayes/plugins.
- A notice at start-up names a plug-in whose prerequisite is not installed.
- Large networks compile and propagate faster, with the same results.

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

UnBBayes {{core}} is out: when the numbers in your model are only known as ranges, it gives the lowest and highest probability they allow. In the desktop editor and the MCP server. Download: https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}

## Longer social post (LinkedIn and similar)

UnBBayes, the open-source Bayesian network editor started at the University of Brasília, has a new release:
{{core}}.

[Optional personal line from Rommel.] Published numbers often come as ranges: "sensitivity between 0.85 and 0.95".
{{core}} keeps the range with the table's source and answers with the lowest and highest probability it allows, and
says whether that interval is exact.

Download: https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}
