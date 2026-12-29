# Site analytics

The project counts visits to its website so it can tell whether its pages, tutorials and announcements reach
people. This page says what is measured and with which tools (issue
[#1309](https://github.com/UnBBayes/unbbayes/issues/1309)).

## What is measured

| Tool | Where | What it collects | What it doesn't |
|---|---|---|---|
| [GoatCounter](https://www.goatcounter.com/) | [unbbayes.org](https://unbbayes.org) and these docs (`unbbayes.org/unbbayes/`) | Page views per page, the referring site, and coarse browser, screen-size and country counts, all as totals | No cookies, no tracking across sites, no personal data, nothing stored in your browser. No consent banner is needed |
| [Google Search Console](https://search.google.com/search-console/about) | Google's side only; nothing is added to the pages | Which Google searches showed the site, and how often people clicked through | Anything about visitors who didn't come from Google Search |

The [web editor](https://web.unbbayes.org) is counted separately in GoatCounter, from its own release on.

The desktop editor and the plug-ins have no analytics: they don't count use or send telemetry. They go online only
when you ask them to:

- the [Assistant](../user-guide/assistant.md) sends your messages and the open network to the model provider you
  choose;
- the learning benchmarks download two networks, Asia and Alarm, from the
  [bnlearn repository](https://www.bnlearn.com/bnrepository/), and only with `--download true`, which their script
  `run.sh` sets;
- PR-OWL 2 RL connects to the triplestore you set up;
- **Help** opens these docs in your browser, where the counting above applies.

## How the numbers are used

The totals feed the project's growth measures: which pages people read, where they come from (a news post, a search,
a paper), and whether a change, such as a new tutorial, brings more readers. Only the maintainers see the GoatCounter
and Search Console dashboards. The project shares totals, never anything about a single visit.

To block the counting, use any content blocker that blocks `gc.zgo.at`: the pages work the same without it.
