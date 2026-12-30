# Design docs

Short documents that explain what we plan to build in UnBBayes and why. Write one before
any large piece of work, so contributors can challenge the design before code exists.

| Document | What it covers | Status | Issue |
|---|---|---|---|
| [Modernization strategy](strategy.md) | How the desktop app, action layer, MCP server, assistant and web platform fit together | Draft | #444, #525 |
| [Web platform](web-platform.md) | A collaborative, AI-native web version of UnBBayes | In review | #525 |
| [Versioning](versioning.md) | Semver per project, breaking-change triggers, deprecation, core 4.x to 5.0 (ADR) | In review | #1372 |
| [Maven Central](maven-central.md) | Publishing releases to Maven Central under `org.unbbayes` (ADR) | In review | — |
| [REST API v1](rest-v1.md) | The web server's REST API as a public, versioned contract (ADR) | Approved | #1315 |
| [Web login](web-login.md) | Google and GitHub sign-in, guests with limits, sharing and API tokens (ADR) | In review | #1346 |
| [Web sign-in screens](web-sign-in-ux.md) | UX spec: sign-in dialog, guest banner and limits, keeping networks, account, sharing, tokens, where the privacy notice sits | In review | #1347 |
| [The gallery and its models](web-gallery.md) | UX spec: a page with a fixed address for each model, a copy for each learner, credit that stays with the copy, the Gallery tab; light and dark, EN and PT | In review | #1339 |
| [Homework](web-homework.md) | UX spec: one link gives each student a copy, the teacher sees all copies in one list, *I'm done*, showing a copy to the class with its student's yes; what is kept and for how long; light and dark, EN and PT | In review | #3892 |
| [Web editor look and gaps](web-editor-ux.md) | A modern web editor in the desktop's palette, and its feature gap with desktop | Approved | #895 |
| [MCP server](mcp-server.md) | Why the MCP server is useful, when calling it beats the model computing, an evaluation, and the design ([prior work](mcp-server-prior-work.md), [scenario research](mcp-server-scenarios-research.md)) | Approved | #730 |
| [MCP learning tools](mcp-learning.md) | How learning reaches the MCP tools: layering, packaging, time limits, data access | Approved | #1007 |
| [Learning dialog flow](learning-dialog.md) | One five-step Learning dialog (data, variables, learner, options, review) with a benchmark-chosen default | Windows replaced by Learning 2.0 | #1082 |
| [Influence-diagram nodes](influence-diagram-nodes.md) | UX spec: expected utilities on compiled decision and utility nodes, full node names, light and dark, desktop and web | In review | #1039 |
| [Core 5.0 windows](core-5.md) | UX spec: start page, one tool bar with words, files as tabs, Model and Beliefs, the closed list of windows, light and dark, EN and PT | Approved | #1768 |
| [MEBN editor 2.0](mebn-editor-2.md) | UX spec: the new MEBN editor, with the model, one MFrag and the selected node side by side, tools with words, a query panel, answer-first results and a map of the model; mockups in light and dark, EN and PT | Approved | #2206 |
| [PR-OWL 2 in the MEBN editor](prowl2.md) | UX spec for Core 5.0 and MEBN 2.0: open an ontology and ask, properties and nodes, imports, where the facts are, triplestores, and where every function of the three PR-OWL 2 plug-ins goes; mockups in light and dark, EN and PT | Approved; ships with Core 5.0 | #4794 |
| [MEBN Learning 0.3.0](mebn-learning-0.3.md) | UX spec: learn an MTheory from your own tables (data, columns, learn, quality, review, query), or check the learner on a known one; two layouts, mockups in light and dark, EN and PT | Approved | #2852 |
| [Learning 2.0](learning-2.md) | UX spec: learn a Bayesian network from a table in four steps (data, variables, learn, review), with how often each arc came back; update, tables and classifiers in the same place; light and dark, EN and PT | Approved; ships with Core 5.0 | #1153 |
| [Learning 2.0: the API](learning-2-api.md) | One request, one run, one result and a review for every learning method, without windows; a preview in Learning 1.18.0 | In review | #3130 |
| [The Assistant in the window](assistant.md) | UX spec: what the Assistant does is shown on the network, with undo of only its own changes and a mark on the numbers it chose; learning from a data file, with what an online model sees; light and dark, EN and PT | In review | #1768, #1070 |
| [What Java 21 and 25 break](java-21-inventory.md) | Every library and call that Java 21 or 25 breaks, with the migration and the issue for each | Done | #1433 |
| [MEBN on Java 21 and 25](mebn-java-21-25.md) | Spike: the MEBN and PR-OWL modules on Java 21 and 25, latent risks in the old OWL stack, and why #344 goes before #1436 | Decided | #1772 |
| [Interval answers](interval-answers.md) | Lower and upper posteriors from table ranges (strong extension): exact by vertex enumeration, labelled outer bound beyond a size limit | In review | #2586, #1335 |
| [LPD 2 and numeric nodes](lpd2.md) | One language for MEBN distributions, model files (#1213) and numeric nodes: the numeric-node contract for Core, the grammar, the translator, the compile report | Agreed, not built | #2597 |
| [Numeric nodes in the window](numeric-nodes.md) | UX spec for Core 4.53.0 and 5.0: a chance node whose values are a number, its distribution, states that depend on a number, beliefs and evidence, what is refused | In review | #2804 |
| [The plug-in manager](plugin-manager.md) | UX spec for Core 5.0: see, install, update and remove plug-ins, the restart, and what is said when something is wrong | Approved | #1788 |
| [The Mac download: a disk image](mac-disk-image.md) | UX spec: the window with the app, an arrow and Applications, the icons of the app and the disk image, light and dark | In review | #3903 |
| [Template](template.md) | The skeleton for a new design doc | — | — |

## How it works

1. **Start.** Open an issue, copy the [template](template.md) and open a pull request.
2. **Discuss.** Review happens on the pull request. Each disagreement is either resolved
   in the text or added to *Risks and open questions*.
3. **Approve.** Merging the pull request approves the design. Set its status to
   *Approved* in the same pull request.
4. **Change while building.** Later changes go into the doc's decisions, each with its
   date and reason.
5. **Supersede.** A design replaced by a newer one is marked *Superseded*, links to the
   new one, and stays in place.

Diagrams are written in [Mermaid](https://mermaid.js.org/) inside the Markdown. They
render here and on github.com, and they are reviewed as text.
