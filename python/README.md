# UnBBayes for Python

A thin Python client for [UnBBayes](https://unbbayes.org), the Bayesian network and influence
diagram toolkit, over the UnBBayes web server's REST API v1.

**Status: alpha (0.1.0).** Not on PyPI yet: install from the repository, as the
[tutorial](https://unbbayes.org/unbbayes/tutorials/python/) shows. `pip install unbbayes` comes with 0.2.0.
Needs Python 3.11 or later: check `python3 --version` before installing (macOS's built-in `python3`
is 3.9). Changes: [CHANGELOG.md](CHANGELOG.md).

## Using it

```python
import unbbayes

net = unbbayes.open("examples/bn/net/asia.net")  # uploads the file to the server
net.observe(X="yes")
beliefs = net.query(["L", "T"])  # {"L": {"yes": 0.4887, ...}, ...}
beliefs.to_frame()  # a pandas DataFrame (pip install "unbbayes[pandas]")

rain = unbbayes.new("Rain")
rain.add_node("Rain", ["yes", "no"]).add_node("Wet", ["yes", "no"]).add_edge("Rain", "Wet")
rain.set_cpt("Rain", [0.2, 0.8]).set_cpt("Wet", [[0.9, 0.1], [0.1, 0.9]])
rain.observe(Wet="yes").query("Rain")
```

- **The server** is `UNBBAYES_URL` (default `http://localhost:8080`), or `unbbayes.Client(url)`. It speaks
  REST v1 (`/api/v1`); a server with `auth.mode=off` needs no token.
- **Starting one:** `with unbbayes.server.start() as server:` uses `UNBBAYES_URL` if it is set, or
  else starts the web server's jar named by `UNBBAYES_JAR` (Java 21 or later) on a free local port,
  and stops it at the end of the block. Pass `server.client()` to `open` or `new`. Version 0.1.0
  bundles no runtime, so one of the two variables must be set.
- **Any action** runs with `net.do("action_name", ...)`; `net.batch([...])` runs several, all or nothing.
- **Errors** are `unbbayes.UnBBayesError`, with REST v1's `code`, `message`, `hint` and `details`.
- **Retries:** a `429` or `503` with `Retry-After`, or a dropped connection, is retried with the same
  `Idempotency-Key`, so an edit is applied at most once. Creating or importing a network carries no
  key, so after a timeout it is not sent again (it may have worked); retry it yourself if you must.
- **What it writes and contacts:** only the server you give it (or the local one `start()` runs), no
  cookies, and one file, the started server's log in the temp folder. The full list is
  [`docs/privacy-inventory.yaml`](docs/privacy-inventory.yaml).
- **Live tests:** start the web server, then `UNBBAYES_LIVE_URL=http://localhost:8080 uv run pytest`.
  They check the Asia anchor and run the whole parity corpus through the client. With
  `UNBBAYES_JAR` set too, a test starts the jar through `unbbayes.server.start()`. CI runs both in
  python.yml's `live` job.

## Developing

The package uses [uv](https://docs.astral.sh/uv/):

```bash
cd python
uv sync                       # creates .venv with the dev tools
uv run pytest                 # tests, including the shared parity corpus checks
uv run ruff check .           # lint
uv run ruff format --check .  # formatting
uv build --sdist              # builds dist/unbbayes-<version>.tar.gz (never uploaded from CI)
```

The tests read the shared parity corpus in `../testdata/parity/` (format in its README). Set
`UNBBAYES_PARITY_DIR` to use another copy, for example when running the tests from an unpacked
sdist.

## License

LGPL-3.0-or-later, like the rest of UnBBayes.
