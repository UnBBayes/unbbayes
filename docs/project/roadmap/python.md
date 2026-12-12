<!-- Generated from the strategy files by the PM (2026-12-12). Edit the strategy, not this page. -->


# Python package

**Owner:** Python team.

**Who it is for.** Python users, notebooks and Colab. Owned by the Python team (Rommel, 2026-12-12: "Yes, own team").

**Where it stands.** No package; a roadmap line only. Proposed 2026-12-11 by the growth plan.

**What makes it different.** The same engine as desktop, web and MCP, behind one versioned REST contract

## Releases

### `python-groundwork`: python groundwork: parity corpus and packaging

- **Slot:** Next, approved 2026-12-12
- **Goal:** The shared JSON parity corpus (CanonicalJson) runs in JUnit and pytest; the python/ package skeleton (pyproject, lint, pytest, CI on Linux, macOS and Windows) builds an sdist; nothing here needs REST v1
- **What it gives users:** The Python team starts now, while REST v1 waits for login; the corpus also serves R3 (reuse fidelity)
- **Milestones:**
    - M1 Parity corpus: [#1321](https://github.com/UnBBayes/unbbayes/issues/1321 "Shared JSON parity corpus (CanonicalJson) run by both JUnit and pytest")
    - M2 Packaging groundwork: not filed yet: python/ package skeleton: pyproject, ruff, pytest, CI matrix (Linux, macOS, Windows), sdist build; no PyPI upload (Rommel owns the PyPI project)

### `python-0.1.0`: python 0.1.0: thin REST client

- **Slot:** Next, approved 2026-12-12
- **Goal:** Thin client over REST v1; pytest against a CI server; Asia beliefs match the desktop
- **What it gives users:** Python users reach the engine in weeks, not months
- **Must ship first (hard):** `web-1.2.0` (the client speaks REST v1 with personal tokens and per-user lists, which ship with login in web-1.2.0)
- **Comes after (soft):** `python-groundwork`
- **Other prerequisites:** web-1.2.0 REST v1 (ADR by the Uber TL)
- **Milestones:**
    - M1 Client: [#1320](https://github.com/UnBBayes/unbbayes/issues/1320 "Python package: python/unbbayes thin client over REST v1, mirroring the MCP tool names")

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
