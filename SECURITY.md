# Security policy

## Reporting a vulnerability

**Please don't report security problems in a public issue or discussion.** Report them privately
on GitHub instead:

1. Open the repository's [Security tab](https://github.com/UnBBayes/unbbayes/security).
2. Choose **Report a vulnerability**. Only the maintainers can read the report.

Please include:

- which part is affected: the desktop application or library (Core), a plug-in, the web editor
  (UnBBayes Web), or the MCP server;
- the version, or the commit, you tested;
- how to reproduce the problem: the steps, and a small network or input file if one is needed;
- what an attacker could do with it, as far as you know.

You don't need a fix or a full proof of concept to report.

## What happens next

UnBBayes is maintained by volunteers, so these are aims rather than promises:

- we acknowledge a report within about a week;
- we confirm whether it's a vulnerability and agree with you on a plan, and a date to publish it;
- we fix it in a new release and publish a security note in the documentation, crediting you
  unless you prefer not to be named.

## Supported versions

Fixes go into the next release of each component. Use the latest release:

| Component | Supported |
|---|---|
| Core (desktop application and library) | the latest release, 4.49.0 or later |
| UnBBayes Web | the latest release |
| MCP server | the latest release |
| Plug-ins and carried modules (Learning, Assistant) | the latest release; the Core release that carries them includes the fix too |

Older releases, including the old SourceForge downloads, get no security fixes.

## Past security notes

- [XMLBIF files and external entities](https://unbbayes.org/unbbayes/project/security-xmlbif-xxe/) (#752)
- [The web server listed every network](https://unbbayes.org/unbbayes/project/security-web-network-list/) (#1332)

Each note is also in Portuguese.
