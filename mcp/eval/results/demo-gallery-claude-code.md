# Claude Code answers a gallery question with UnBBayes

Real run, unedited except that long tool results are cut. Client: Claude Code 2.1.332 (Claude Code), model `sonnet`; UnBBayes MCP server on this computer, `--read-only`, folder `examples/gallery/bnlearn`.

**You:** The gallery has the Insurance network (insurance.net). A teenage driver has just had a severe accident. How likely is it that the repair bill of their own car is $10,000 or more? Give me the probability as a percentage.

**Claude calls** `open_network` `{"path": "insurance.net"}`

> result: `{"summary":"Opened insurance.net: 27 nodes and 52 arcs. Every table is set: query gives exact probabilities.","data":{"evidence":{},"warnings":[],"edges":[{"from":"SocioEcon","to":"GoodStudent"},{"from":"Age","to":"GoodStudent"},{"from":"Age","to":"SocioEcon"},{"from":"Age","to":"RiskAversion"},{"from":"SocioEcon","to":"RiskAversion"},{"from":"SocioEcon","to":"VehicleYear"},{"from":"RiskAversion", ...`

**Claude calls** `query` `{"targets": ["ThisCarCost"], "evidence": {"Age": "Adolescent", "Accident": "Severe"}}`

> result: `{"summary":"P(ThisCarCost | Accident = Severe, Age = Adolescent) = Thousand 0.071042, TenThou 0.694711, HundredThou 0.232076, Million 0.00217.","data":{"compiledNow":true,"notes":[],"evidence":{"Accident":"Severe","Age":"Adolescent"},"probabilityOfEvidence":0.035047654,"defaultTables":[],"posteriors":[{"node":"ThisCarCost","probabilities":[0.07104246,0.69471097,0.23207623,0.0021701853],"states":[" ...`

**Claude:** Given a severe accident by an adolescent driver, the probability that the repair bill for their own car is $10,000 or more is about **92.9%**.

I opened `insurance.net` and set the evidence to Age = Adolescent and Accident = Severe. I then read the posterior of `ThisCarCost`:

| ThisCarCost | Probability |
|---|---|
| Thousand (under $10k) | 7.1% |
| TenThou | 69.5% |
| HundredThou | 23.2% |
| Million | 0.2% |

The 92.9% adds up TenThou, HundredThou and Million, which are the states at $10,000 or more. It is also 100% minus the 7.1% for Thousand.

`ThisCarCost` covers the own-car bill, including theft as well as accident damage. Severe accident damage dominates here, so theft makes little difference.

## Check

UnBBayes tools called: yes (open_network, query). The engine's number is 92.90%; the answer quotes it: yes.
