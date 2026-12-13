# Spring Boot server deprecation note for the 4.49.0 step-3 kit (#1563, part 1 of #1561)

Rommel decided to retire the early Spring Boot REST server (#1561). Core 4.49.0 **deprecates** it, still ships it, and
**4.50.0 removes it** (#1564). The replacement is the web server's REST API v1 (#1329).

**Why this is a file and not an edit of `templates/`.** The templates render the pages of the *last published* release
(4.48.85 today, `released-versions.txt`), and `render.py --check` fails CI if a rendered page is out of date. A line added
to them now would appear in the published 4.48.85 pages and release notes, which must not claim this. The step-3 kit
(when `released-versions.txt`, `PUBLISHED` and the 4.49.0 templates move to 4.49.0) copies the three blocks below into
the new templates, at the places named. Nothing here goes in the core jar, its POM or the step-1 tag (#1559).

`StepThreeNoteTest` (next to this file) checks that each block names the same facts, so the three stay in step.
The same test also guards the templates by the published version: while `released-versions.txt` names a core before 4.49.0 no
template may mention the server; from 4.49.0 on each of the three templates must carry its block, so the test fails if the
kit forgets to paste them.

## What's new, English (`templates/whats-new-en.md`): a `### Deprecated` section before `### For developers`

```markdown
### Deprecated

- **The early Spring Boot REST server is deprecated.** `modules/unbbayes.server.springframework.boot` (3 of its 19
  endpoints worked) is deprecated in {{core}}. It still ships in this release and is **removed in 4.50.0**
  (#1564). Use the web server's **REST API v1** instead (`/api/networks`, including `/query` and `/export`, #1329).
  The old code stays in the git history.
```

## Novidades, português (`templates/whats-new-pt.md`): a `### Descontinuado` section before `### Para desenvolvedores`

```markdown
### Descontinuado

- **O servidor REST inicial com Spring Boot está descontinuado.** `modules/unbbayes.server.springframework.boot`
  (3 de seus 19 endpoints funcionavam) está descontinuado na {{core}}. Ele ainda faz parte desta versão e será
  **removido na 4.50.0** (#1564). Use no lugar a **API REST v1** do servidor web (`/api/networks`, incluindo
  `/query` e `/export`, #1329). O código antigo continua no histórico do git.
```

## Release notes (`templates/release-notes.md`): a `**Deprecated**` block before `## Plug-ins in this release`

```markdown
**Deprecated**
- The early Spring Boot REST server (`modules/unbbayes.server.springframework.boot`, 3 of its 19 endpoints worked) is deprecated in {{core}}, still ships here and is removed in 4.50.0 (#1564). Use the web server's REST API v1 (`/api/networks`, including `/query` and `/export`, #1329) instead.
```
