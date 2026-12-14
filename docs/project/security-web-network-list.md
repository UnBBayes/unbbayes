# Security note: the web server listed every network (#1332)

*Em português: [Aviso de segurança: a lista de redes do servidor web](../pt/seguranca-lista-redes-web.md).*

**Summary.** The web server of Web **1.0.0-rc1** (and of any earlier build of `main`) lists every network it
holds: `GET /api/networks`, the start page's "Networks on this server" and, for MCP clients with the token,
`resources/list`. The web server has no login, so a network is as private as its id, and the list handed every
id to anyone who could reach the server. On a server that others can reach, such as the public copy at
<https://web.unbbayes.org> before it was updated, anyone could find, open and edit anyone's network. The fix
ships in **Web 1.0.0-rc3**, the first published release with it (rc2 was tagged but never built), with a setting that hosted servers must turn on:
`UNBBAYES_WEB_LIST_NETWORKS=gallery`. **Operators of a server that others can reach: upgrade and set it.**

**Update (Web 1.0.0-rc5, #1882).** On rc3 and rc4, `gallery` still listed every visitor's unedited example
copy, so anyone could open and edit a stranger's copy from the list. In rc5, `gallery` lists only curated
gallery models, and there are none yet. **Upgrade to rc5.**

## Who is affected

| | |
|---|---|
| Affected | A web server **1.0.0-rc1 or older** that people other than you can reach: it runs with `unbbayes.web.allow-remote=true`, or sits behind a reverse proxy or a hosting service. |
| Not affected | A server you run on your own computer and reach only from it (the jar and `docker compose` listen on `127.0.0.1`). The desktop program and the MCP server over stdio. |
| Fixed in | **Web 1.0.0-rc3** (rc2 was tagged but never built). The setting is `unbbayes.web.list-networks` (environment variable `UNBBAYES_WEB_LIST_NETWORKS`). The gallery listing is fixed in **1.0.0-rc5** (#1882). |

## What can happen

Anyone who can reach the server can read the list of networks (id, name, dates) and then open and edit any of
them with the id, or delete one that was made by the same browser (deleting needs the owner token, which only
the browser that made the network holds). Nothing else is exposed: there are no accounts or files on the server.

## What to do

1. **Upgrade** to Web 1.0.0-rc5 or later, from the
   [releases page](https://github.com/UnBBayes/unbbayes/releases).
2. **Set `UNBBAYES_WEB_LIST_NETWORKS=gallery`** on every server that others can reach. The default, `all`,
   is for your own computer. With `gallery` the list shows only curated gallery models (none yet; rc3 and rc4 showed unedited example copies);
   `none` shows nothing. A value the server doesn't know lists nothing, so a typo can't publish everything.
3. **Until you upgrade**, block `GET /api/networks` (the exact path, not `/api/networks/<id>`) at your reverse
   proxy. The start page then shows no list, but networks still open by their links.
4. **Assume the networks that were on a server before the fix were visible.** The fix stops listing; it doesn't
   change ids. If a network held anything private, copy it elsewhere and delete it from the server.

## What changed in the fix

`GET /api/networks`, the start page and MCP's `resources/list` follow `unbbayes.web.list-networks`. The start
page also lists the networks your browser opened, kept in its own storage, so you still find your own work.
A network still opens by its link: this is **not** access control. The test is `ListNetworksModeRestTest`
in `web/server`.

## Known limits

- Anyone who learns a network's id can still open and edit it. Don't share links to networks you want private.
  Real access control needs logins, which the web server doesn't have yet.
- From rc5 the gallery lists only curated models, never a visitor's network. On rc3 and rc4 it listed each
  example copy until someone edited it, and anyone could open and edit those copies from the list.
