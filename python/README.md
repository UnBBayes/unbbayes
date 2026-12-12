# UnBBayes for Python

A thin Python client for [UnBBayes](https://unbbayes.org), the Bayesian network and influence
diagram toolkit, over the UnBBayes web server's REST API v1.

**Status: pre-alpha skeleton.** This folder holds the package's tooling (issue #1354). The client
arrives with python-0.1.0 (#1320). Nothing is published on PyPI yet.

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

Scratch notes are in /Users/alice/notes.md.
See [the missing page](no-such-page.md).
