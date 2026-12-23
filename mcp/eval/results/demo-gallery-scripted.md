# Demo: a gallery network through the MCP server, scripted

No model in the loop. `python3 mcp/eval/demo_gallery.py` reproduces this page.

**Network:** Insurance (27 nodes), from the gallery, `examples/gallery/bnlearn/insurance.net`; Binder, Koller, Russell and Kanazawa (1997), via the bnlearn repository.

**Question:** A teenage driver has just had a severe accident. How likely is it that the repair bill of their own car is $10,000 or more?

**Tool calls:** `open_network`, `set_evidence`, `query`

| State of `ThisCarCost` | UnBBayes | pgmpy 1.1.2 | Match |
|---|---|---|---|
| Thousand | 7.10% | 7.10% | ok |
| TenThou | 69.47% | 69.47% | ok |
| HundredThou | 23.21% | 23.21% | ok |
| Million | 0.22% | 0.22% | ok |

**Answer:** the repair bill is $10,000 or more with probability **92.90%** (`TenThou` + `HundredThou` + `Million`; pgmpy: 92.90%).

## Checks

All checks passed.
