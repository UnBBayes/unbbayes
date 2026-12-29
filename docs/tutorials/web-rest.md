# Script your network with the REST API

The web editor has a public, versioned REST API under `/api/v1`: the contract that scripts and the Python client build
on. Anything the editor can do to a network, a script can do too, and an editor that has the network open shows
each change live. This tutorial uses `curl` on the chest clinic example: you import it, ask a question, change it
safely with an ETag and an idempotency key, run any action of the action layer, and export it. The last step uses
an API token on a server where people sign in. It takes about twenty minutes.

*Em português: [Automatize sua rede com a API REST](../pt/tutorial-web-api-rest.md).*

**Before you start**, run the web editor on your computer (see [Start it](../user-guide/web-editor.md#start-it)) and
open <http://localhost:8080/>. The API is on for a server you run yourself. On the public copy at
<https://web.unbbayes.org> it is on only while people can sign in there, and then it needs a token:
[step 7](#7-on-a-server-with-sign-in-use-a-token). Download the chest clinic file into the folder you run `curl` from:

```bash
curl -sLO https://raw.githubusercontent.com/UnBBayes/unbbayes/main/examples/bn/net/asia.net
```

The kit's `rest-v1-walkthrough.sh` runs every command of steps 1 to 6 in order.

## 1. The server and its API

```bash
curl -s http://localhost:8080/api/info
```

The answer names the web version, the core it runs (`coreVersion`), the commit it was built from (`commit`), the API
versions it serves (`"api": {"versions": ["v1"]}`), how many networks it stores (`networkCount`) and the most it keeps
(`networkLimit`, 200 by default). It needs no sign-in, so a monitor can poll it.

`GET /api/v1/actions` lists the actions this server runs, each with its arguments as a JSON schema: the same names
and arguments as the MCP tools. The API's full description is the OpenAPI document at `/api/v1/openapi.json`; open
<http://localhost:8080/swagger-ui.html> to read it in the browser and try calls from there.

![The Swagger UI of REST v1, with the networks calls](../assets/tutorials/web-rest-api/1-swagger.png)

## 2. Import a network

```bash
curl -s -X POST http://localhost:8080/api/v1/networks/import -F file=@asia.net
```

The server answers `201 Created` with the new network: its `id`, `version` 1, the summary
*Imported asia.net: 8 nodes and 8 arcs.*, the nodes, and an `ownerToken`. The `Location` header is the network's v1
URL. Keep the id; the commands below write it as `$ID`:

```bash
ID=<the id from the answer>
```

The token is shown only this once: it is what lets you delete the network later (step 6). `.net`, `.net.gz`, XMLBIF
`.xml` and Netica `.dne` files import the same way.

## 3. Ask a question

A query does not change the network: it returns the beliefs given the evidence you send.

```bash
curl -s -X POST http://localhost:8080/api/v1/networks/$ID/query -H 'Content-Type: application/json' \
  -d '{"targets": ["L", "T"], "evidence": {"X": "yes"}}'
```

The summary reads *P(L | X = yes) = yes 0.488711, no 0.511289; P(T | X = yes) = yes 0.092411, no 0.907589.*, the same
48.9% and 9.2% the editor shows in [Your first network in the browser](web.md), step 3. `probabilityOfEvidence` is
0.110290065.

Make a typo, for example `"targets": ["Lung"]`, and the server answers `400` with an error you can act on:

```json
{"code":"unknown_node","message":"no node named Lung","hint":"The nodes are [X, B, D, A, S, L, T, E].","action":"query"}
```

Every error has a `code` (stable, for programs), a `message` and a `hint` (for people), and in v1 the `action` that
failed and, where it helps, `details`. A `429` or `503` also sends `Retry-After`.

## 4. Change the network, safely

An edit changes the network for everyone who has it open, so v1 gives you two guards.

1. Read the network and note its `ETag` header:

    ```bash
    curl -s -D - -o /dev/null http://localhost:8080/api/v1/networks/$ID
    ```

    It is `"1.70580d7d"`: version 1, then a tag of the engine. Ask again with `-H 'If-None-Match: "1.70580d7d"'`
    and the server answers `304 Not Modified` without sending the network again.

2. Set evidence through the `set_evidence` action, with that ETag in `If-Match` and a new UUID in
   `Idempotency-Key` (`uuidgen` makes one):

    ```bash
    curl -s -X POST http://localhost:8080/api/v1/networks/$ID/actions/set_evidence \
      -H 'Content-Type: application/json' -H 'If-Match: "1.70580d7d"' -H "Idempotency-Key: $(uuidgen)" \
      -d '{"evidence": {"X": "yes"}}'
    ```

    The answer is version 2, *Evidence now: X = yes.*, with the new ETag `"2.70580d7d"`.

3. Open `http://localhost:8080/?network=$ID` in the editor: X is observed, and L is at 48.9%. An editor that already
   had the network open shows the change as it happens.

    ![The editor shows the evidence the REST call set: X observed, L at 48.9%](../assets/tutorials/web-rest-api/4-evidence-from-rest.png)

4. Send the same edit with the old ETag `"1.70580d7d"`. It is refused with `412` and the code `stale_version`:
   *the network is at version 2, not 1*. Someone (here, you) changed it since you read it; read it again and decide.

5. Send step 2 again with the **same** key, as a script would after a lost answer. The server does not apply it twice:
   it answers with the first result, version 2. Send a key whenever you might retry; reusing a key for a different
   call is refused (`422 idempotency_key_reused`).

## 5. Any action, and a batch

`POST /api/v1/networks/{id}/actions/{action}` runs any action in the list of step 1, with the same arguments as the
MCP tool of that name. A read-only action, such as `query`, does not change the version:

```bash
curl -s -X POST http://localhost:8080/api/v1/networks/$ID/actions/query -H 'Content-Type: application/json' \
  -d '{"targets": ["L"]}'
```

It answers *P(L | X = yes) = yes 0.488711, no 0.511289.*, with the evidence already set. `batch` runs several actions as
one step, all or nothing, and the editor's Undo undoes them together:

```bash
curl -s -X POST http://localhost:8080/api/v1/networks/$ID/actions/batch -H 'Content-Type: application/json' \
  -d '{"name": "A smoker with dyspnoea", "actions": [{"action": "clear_evidence"},
       {"action": "set_evidence", "args": {"evidence": {"S": "yes", "D": "yes"}}}]}'
```

The answer is version 3, *Ran 2 actions as one step.* A query for L and B now reads *P(L | S = yes, D = yes) = yes
0.148334* and *P(B | S = yes, D = yes) = yes 0.880164*. A batch runs at most 200 calls.

## 6. Export and delete

```bash
curl -s -o asia-from-server.net "http://localhost:8080/api/v1/networks/$ID/export?format=net"
curl -s -X DELETE -H 'X-Owner-Token: <the ownerToken of step 2>' http://localhost:8080/api/v1/networks/$ID
```

The export is the network as a `.net` file (also `net.gz`, `xml` or `dne`); the delete answers `204`. A deleted network
can be restored for 7 days (`POST /api/v1/networks/{id}/restore`).

## 7. On a server with sign-in, use a token

On your own server, which has no sign-in unless you [turn it on](../developer/web-hosting.md#sign-in-on-your-own-server), the calls above need nothing
more. Where people sign in, a script works as you, with an API token. Without one, importing a network answers `401` with the code `login_required`.

1. Sign in, and choose **API tokens** in the account menu. Type a name such as `Laptop`, tick **write**, and click **Create token**. **read** alone lets a
   script open, query and export your networks, but not change them. The guide has a [picture](../user-guide/web-editor.md#api-tokens).
2. Copy the token now: it is shown only this once. Anyone who has it can work on your networks, so keep it like a password. Put it in an environment
   variable. This asks for it without showing it, and keeps it out of the shell's history:

    ```bash
    read -rs UNBBAYES_TOKEN && export UNBBAYES_TOKEN
    ```

3. Send it with every call:

    ```bash
    curl -s -X POST -H "Authorization: Bearer $UNBBAYES_TOKEN" https://web.unbbayes.org/api/v1/networks/import -F file=@asia.net
    ```

    The network is yours: you find it under **My networks** on the start page, and nobody else can open it. There is no `ownerToken` in the answer,
    because your token is enough to delete it.
4. Click **Revoke** next to the token when you no longer need it. The same call then answers `401`, with the code `unauthenticated`.

A script and your open editors share one limit, 20 edits or queries a second after 50 in a row. Past it the answer is `429`, and its `Retry-After`
header says how many seconds to wait.

## What next

- The [user guide](../user-guide/web-editor.md) describes the editor, its limits and its settings.
- The [REST v1 design](../design/rest-v1.md) explains the contract: versioning, the error codes, the read cache and
  sign-in.
- The [web README](https://github.com/UnBBayes/unbbayes/tree/main/web) lists every setting, including
  `unbbayes.web.api.v1.enabled=false`, which turns v1 off.
