# Changelog

The UnBBayes Python package. Versions are tagged `python-v<version>` in this repository.

## 0.1.0

The first client: Python code talks to the UnBBayes web server's REST API v1 (web 1.1.0 or later,
with `auth.mode=off`), and every number comes from the UnBBayes engine.

- **`unbbayes.open`, `unbbayes.new` and `Network`**, with methods named after the MCP tools:
  `add_node`, `add_edge`, `set_cpt`, `describe`, `observe`, `clear`, `query`,
  `expected_utilities`, `delete`; `do` runs any action by name and `batch` runs several, all or
  nothing (#1320).
- **`query` returns `Beliefs`**, a dict `{node: {state: probability}}` with
  `probability_of_evidence`; `to_frame()` gives a pandas table with the optional extra
  `unbbayes[pandas]` (#1320).
- **`unbbayes.server.start()`** uses `UNBBAYES_URL`, or starts the web server's jar
  (`UNBBAYES_JAR`) on a free local port and stops it afterwards. 0.1.0 bundles no server (#1320).
- **Errors** are `UnBBayesError`, with the server's code, message, hint and details (#1320).
- **Retries:** a `429` or `503`, or a dropped connection, is retried with the same
  `Idempotency-Key`; a request that may already have taken effect without a key (creating or
  uploading a network after a timeout) is not sent again (#1320).
- **No socket left open:** the client that `open` and `new` use when given none (one per server,
  shared), and the clients `Server.client()` makes, are closed when the server stops or Python
  exits, so a script shows no `ResourceWarning` even with warnings on (#2102).
- **What it writes and contacts** is listed in `python/docs/privacy-inventory.yaml`: no cookies,
  no browser storage, no outside hosts (only the server you give it, or the local one it starts),
  and one file, the started server's log in the temp folder. The release checks it against a real
  run (#2143).
- **The shared parity corpus** (`testdata/parity/`) runs through the client against a real server
  in CI, next to the Java runners (#1355).

Known limits: not on PyPI (0.2.0, #1322); no bundled server; no login or API keys (they come with
the web server's login).

## 0.1.0.dev0

The package skeleton and its CI (python-groundwork, #1354). No client code.
