<!-- Generated from the strategy files by the PM (2026-12-12). Edit the strategy, not this page. -->


# Roadmap

This roadmap shows the order in which UnBBayes releases are planned, project by project. The maintainer approved it on 2026-12-12. It has three parts:

- [Release sequence](sequence.md): the order from December 2026 to May 2027, as a chart, with the dependencies that set it.
- [Releases and their issues](releases.md): every release, its slot and its GitHub issues. On GitHub, each issue's milestone names its release.
- One page per project, listed below.

**Slots.** *Now* means being built. *Next* comes after the current release of the same team. *Later* is planned but not yet scheduled. *Backlog* is kept, but not planned yet.

**Goals and measures.** Every release goal is a feature that a test or a demo can check. Growth measures (site traffic, stars, downloads, citations) are reported after a release and never decide whether it ships.

**Dates.** The dates on the sequence chart are initial estimates. A release captain replaces them when the release candidate is cut.

## Projects

| Project | Owner | Releases |
|---|---|---|
| [Web editor](web.md) | Web team | 5 (Now 1, Next 1, Later 3) |
| [MCP server](mcp.md) | MCP team | 4 (Now 1, Next 1, Later 2) |
| [Python package](python.md) | MCP team | 2 (Next 2) |
| [Core library and desktop](core.md) | Core team | 10 (Now 2, Next 2, Later 6) |
| [Assistant](assistant.md) | Core team (ships inside the desktop) | 6 (Now 2, Next 1, Later 3) |
| [Learning](learning.md) | Core team (ships inside the desktop) | 9 (Now 1, Next 1, Later 3, Backlog 4) |
| [Plug-ins (MEBN, PR-OWL, sampling, OOBN, ...)](plugins.md) | Core team | 12 (Now 1, Next 1, Later 10) |
| [Docs, community and infrastructure](docs-infra.md) | Docs and infrastructure (org) | 11 (Now 2, Next 7, Later 2) |
| [Research and papers](research.md) | Research Corner lead | 6 (Now 1, Next 2, Later 3) |

Every release belongs to exactly one project. The plug-ins share their releases (P1, P2, ...), so each plug-in release is owned by the plug-ins project as a whole.
