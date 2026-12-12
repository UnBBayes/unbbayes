<!-- Draft for Rommel. Not sent or posted anywhere. Post only after v{{core}} is published. -->

# Announcement (English)

## Mailing list / long form

**Subject:** UnBBayes {{core}} released: a security fix (XMLBIF files), atomic saving and inference fixes

Hello,

UnBBayes {{core}} is out. UnBBayes is a free, open-source editor and framework for probabilistic networks
(Bayesian networks, influence diagrams, and MEBN/PR-OWL through plug-ins), started at the University of Brasília.
It follows {{published}} (6 December 2026), the first release from GitHub since 4.22.18 in 2020.

**Please upgrade: this release fixes a security problem.** XMLBIF (.xml) files could make older versions read a
local file or contact a URL (external XML entities, XXE, #752). {{published}} and every earlier version are
affected, in the desktop application, the MCP server and the web import. Until you upgrade, open XMLBIF files
only from people you trust. Details: https://unbbayes.org/unbbayes/project/security-xmlbif-xxe/

What else is new since {{published}}:

- Saving a .net, .dne or .xml file is atomic: a failed save no longer leaves a half-written file.
- Files that did not survive a save and open again are fixed (names with a space, comma, quote or backslash),
  and a truncated .net file gives a clear message.
- Junction tree and evidence fixes: wrong message absorption, shared temporary tables, a slowdown after huge
  tables, soft evidence applied twice, and wrong probabilities of evidence in influence diagrams.
- The new UnBBayes brand mark in the window, Dock and About dialog; new structure-learning algorithms in the
  Learning plug-in; translated names and texts in the LPE and Noisy-MAX plug-ins.

Announcement: https://unbbayes.org/news/2026-12-core-stable/
Download (needs Java 21): https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}

Known limits, and what to do about each: https://unbbayes.org/unbbayes/user-guide/#known-limits

Where to go next:

- Tutorials: one task each, start to finish; a test repeats the verified ones on every build.
  https://unbbayes.org/unbbayes/tutorials/
- User guide: every menu, panel and setting, and where to look when something surprises you.
  https://unbbayes.org/unbbayes/user-guide/
- What's new: every feature, fix and plug-in, first since {{published}}, then since {{previous}}.
  https://unbbayes.org/unbbayes/project/whats-new/
- Release page: the download, its SHA-256 checksums, and the full release notes.
  https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}
- Issues: report a problem or an idea. https://github.com/UnBBayes/unbbayes/issues

Rommel Carvalho

## Short post (about 280 characters)

UnBBayes {{core}} is out, with a security fix: XMLBIF files could make older versions read local files (XXE).
Please upgrade. Also atomic saving, inference fixes and a new brand mark. Details: https://unbbayes.org/news/2026-12-core-stable/

## Longer social post (LinkedIn and similar)

UnBBayes, the open-source Bayesian network editor started at the University of Brasília, has a new release:
{{core}}, shortly after {{published}}.

[Optional personal line from Rommel.] It fixes a security problem in the XMLBIF readers (external XML
entities: a crafted file could read a local file), so please upgrade. It also saves files atomically, so a
failed save never leaves a half-written network, and fixes junction tree, soft evidence and influence diagram
errors found by new tests.

Details: https://unbbayes.org/news/2026-12-core-stable/
Download: https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}
