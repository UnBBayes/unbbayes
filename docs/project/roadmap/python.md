<!-- Generated from the strategy files by the PM (2026-12-12). Edit the strategy, not this page. -->


# Python package

**Owner:** MCP team.

**Who it is for.** Python users, notebooks and Colab (audience only). Staffed by the MCP team (Rommel, 2026-12-12).

**Where it stands.** No package; a roadmap line only. Proposed 2026-12-11 by the growth plan.

**What makes it different.** The same engine as desktop, web and MCP, behind one versioned REST contract

## Releases

### `python-0.1.0`: python 0.1.0: thin REST client

- **Slot:** Next, approved 2026-12-12
- **Goal:** Thin client over REST v1; pytest against a CI server; Asia beliefs match the desktop; shared JSON parity corpus runs in JUnit and pytest
- **What it gives users:** Python users reach the engine in weeks, not months
- **Depends on:** web-1.2.0 REST v1 (ADR by the Uber TL)
- **Milestones:**
    - M1 Client: [#1320](https://github.com/UnBBayes/unbbayes/issues/1320 "Python package: python/unbbayes thin client over REST v1, mirroring the MCP tool names"), [#1321](https://github.com/UnBBayes/unbbayes/issues/1321 "Shared JSON parity corpus (CanonicalJson) run by both JUnit and pytest")

### `python-0.2.0`: python 0.2.0: wheels with a runtime and notebooks

- **Slot:** Next, approved 2026-12-12
- **Goal:** Platform wheels with a jlink runtime; pip install unbbayes runs three Colab notebooks in CI (nbmake) with no user-installed JDK
- **What it gives users:** pip install with no JDK, the gate for the launch post
- **Depends on:** python-0.1.0; mcp #739 jlink work; Rommel owns the PyPI project
- **Milestones:**
    - M1 Wheels: [#1322](https://github.com/UnBBayes/unbbayes/issues/1322 "Platform wheels with a jlink runtime and the server jar, published to PyPI")
    - M2 Notebooks: [#1323](https://github.com/UnBBayes/unbbayes/issues/1323 "Three domain notebooks with Open in Colab badges, executed in CI")

## Not planned

- A full Python re-implementation (growth plan, platform options: re-assess after the launch metrics)
