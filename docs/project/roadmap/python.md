<!-- Generated from the strategy files by the PM (2026-12-12). Edit the strategy, not this page. -->


# Python package

**Owner:** Python team.

**Who it is for.** Python users, notebooks and Colab. Owned by the Python team (Rommel, 2026-12-12: "Yes, own team").

**Where it stands.** No package; a roadmap line only. Proposed 2026-12-11 by the growth plan.

**What makes it different.** The same engine as desktop, web and MCP, behind one versioned REST contract

## Releases

### `python-groundwork`: python groundwork: parity corpus and packaging

- **Slot:** Next, approved 2026-12-12
- **Goal:** A JSON parity corpus (about 5 seed cases) runs in JUnit on the core engine and compares CanonicalJson to 1e-9; the python/ package tooling (pyproject, lint, pytest, CI matrix, sdist) builds; nothing here needs REST v1
- **What it gives users:** The Python team starts now, while REST v1 waits for login; the corpus also serves R3 (reuse fidelity)
- **Milestones:**
    - M1 Parity corpus and JUnit runner: [#1321](https://github.com/UnBBayes/unbbayes/issues/1321 "Shared parity corpus (JSON) with a JUnit runner on the core engine (no REST needed)") (closed)
    - M2 Packaging groundwork: [#1354](https://github.com/UnBBayes/unbbayes/issues/1354 "Python: package skeleton (pyproject, ruff, pytest, CI matrix, sdist), no PyPI upload") (closed)

### `python-0.1.0`: python 0.1.0: thin REST client

- **Slot:** Next, approved 2026-12-12
- **Goal:** Thin client over REST v1 served with auth.mode=off (a local or CI server, no keys); pytest against a CI server; Asia beliefs match the desktop; the parity corpus runs through the client and agrees with JUnit to 1e-9
- **What it gives users:** Python users reach the engine in weeks, not months
- **Must ship first (hard):** `web-1.1.0` (the client speaks REST v1, which web-1.1.0 serves with auth.mode=off (no keys); keys and login stay in web-1.2.0)
- **Comes after (soft):** `python-groundwork`
- **Other prerequisites:** web-1.1.0 REST v1 with auth.mode=off (ADR #1315)
- **Milestones:**
    - M1 Client: [#1320](https://github.com/UnBBayes/unbbayes/issues/1320 "Python package: python/unbbayes thin client over REST v1, mirroring the MCP tool names")
    - M2 Parity over the client: [#1355](https://github.com/UnBBayes/unbbayes/issues/1355 "Python: pytest runner over the client for the shared parity corpus")

### `python-0.2.0`: python 0.2.0: wheels with a runtime and notebooks

- **Slot:** Next, approved 2026-12-12
- **Goal:** Platform wheels with a jlink runtime; pip install unbbayes runs three Colab notebooks in CI (nbmake) with no user-installed JDK
- **What it gives users:** pip install with no JDK, the gate for the launch post
- **Must ship first (hard):** `mcp-1.0.0` (the wheels bundle the jlink runtime published with MCP 1.0.0); `web-1.3.0` (notebooks run anonymously on gallery models, read-only without login)
- **Comes after (soft):** `python-0.1.0`
- **Other prerequisites:** python-0.1.0; mcp #739 jlink work; Rommel owns the PyPI project
- **Milestones:**
    - M1 Wheels: [#1322](https://github.com/UnBBayes/unbbayes/issues/1322 "Platform wheels with a jlink runtime and the server jar, published to PyPI")
    - M2 Notebooks: [#1323](https://github.com/UnBBayes/unbbayes/issues/1323 "Three domain notebooks with Open in Colab badges, executed in CI")

## Not planned

- A full Python re-implementation (growth plan, platform options: re-assess after the launch metrics)
