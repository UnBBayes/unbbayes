<!-- Draft for Rommel. Not sent or posted anywhere. Post only after v{{core}} is published. -->

# Announcement (English)

## Mailing list / long form

**Subject:** UnBBayes {{core}} released: Maven Central, a real Build ID, and a permanent-evidence fix

Hello,

UnBBayes {{core}} is out. UnBBayes is a free, open-source editor and framework for probabilistic networks
(Bayesian networks, influence diagrams, and MEBN/PR-OWL through plug-ins), started at the University of Brasília.
It follows {{published}} (12 December 2026).

What is new:

- The core is on Maven Central as `org.unbbayes:unbbayes:{{core}}`, with its Java Plug-in Framework dependency.
- Deleting a node while permanent evidence was set no longer leaves wrong probabilities after the next propagation.
- Help > About shows a real Build ID; `Pathfinder.net` is in the download.
- Carried with it, each released on its own: Learning {{plugin:unbbayes.learning}}, the plug-ins' P1 set (PRM (RU) {{plugin:unbbayes.prs.prm2}} fixes a SQL-parameter security problem), and Assistant {{core}}-alpha2.
- The early Spring Boot REST server is deprecated and will be removed in 4.50.0; use the web server's REST API v1.

Announcement: https://unbbayes.org/news/
Download (needs Java 21): https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}

Known limits, and what to do about each: https://unbbayes.org/unbbayes/user-guide/#known-limits

Where to go next:

- Tutorials: one task each, start to finish; a test repeats the verified ones on every build.
  https://unbbayes.org/unbbayes/tutorials/
- User guide: every menu, panel and setting, and where to look when something surprises you.
  https://unbbayes.org/unbbayes/user-guide/
- What's new: every change since {{published}}; each release has its own page.
  https://unbbayes.org/unbbayes/project/whats-new/{{core}}/
- Release page: the download, its SHA-256 checksums, and the full release notes.
  https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}
- Issues: report a problem or an idea. https://github.com/UnBBayes/unbbayes/issues

Rommel Carvalho

## Short post (about 280 characters)

UnBBayes {{core}} is out: on Maven Central as org.unbbayes:unbbayes, a fix for wrong probabilities after deleting a node with permanent evidence, and a real Build ID. Notes: https://unbbayes.org/unbbayes/project/whats-new/{{core}}/

## Longer social post (LinkedIn and similar)

UnBBayes, the open-source Bayesian network editor started at the University of Brasília, has a new release:
{{core}}, shortly after {{published}}.

[Optional personal line from Rommel.] The core is now on Maven Central under `org.unbbayes`, so a Java project can depend on it
with one line. It also fixes wrong probabilities after deleting a node while permanent evidence was set, and comes with
Learning {{plugin:unbbayes.learning}}, the plug-ins' P1 set and the Assistant's second alpha.

Details: https://unbbayes.org/unbbayes/project/whats-new/{{core}}/
Download: https://github.com/UnBBayes/unbbayes/releases/tag/v{{core}}
