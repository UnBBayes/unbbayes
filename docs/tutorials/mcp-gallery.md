# Ask a gallery network a question through Claude

The UnBBayes gallery holds real Bayesian networks from the literature. With the
[MCP server](../user-guide/mcp.md) connected, an AI assistant can open one, enter what you know and
quote the probability UnBBayes computes, instead of guessing. This page shows one question on one gallery
network, from the assistant's tool calls to the check of its number. It takes five minutes to repeat once the
server is [installed](mcp.md#1-install).

*Em português: [Pergunte a uma rede da galeria](../pt/tutorial-mcp-galeria.md).*

## The network and the question

**Insurance** is a 27-node network of a car-insurance applicant: age, driving skill, the car, accidents and
what they cost. It is `examples/gallery/bnlearn/insurance.net` (Binder, Koller, Russell and Kanazawa, 1997,
through the bnlearn repository; the gallery's `README.md` has the attribution).

> A teenage driver has just had a severe accident. How likely is it that the repair bill of their own car is
> $10,000 or more?

The evidence is `Age = Adolescent` and `Accident = Severe`. The answer is the sum of the three states of
`ThisCarCost` from $10,000 up: `TenThou`, `HundredThou` and `Million`.

## In Claude Code

Point the server at the gallery folder and ask:

```sh
claude mcp add unbbayes -- ~/Applications/unbbayes-mcp/unbbayes-mcp --read-only --root <your copy of examples/gallery/bnlearn>
```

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

### Check

UnBBayes tools called: yes (open_network, query). The engine's number is 92.90%; the answer quotes it: yes.

## In Claude Desktop

The same question in Claude Desktop, with the UnBBayes extension of 1.2.2 installed from a fresh download and no copy of `insurance.net` in the networks folder: the extension bundles the gallery networks, so Claude opens the network by name and answers about 92.9%, with the same four numbers.

![Claude Desktop answers the Insurance question with UnBBayes: about 92.9%, and the four ThisCarCost probabilities](../assets/mcp-gallery/claude-desktop-insurance.png)

(Version 1.2.1 needed the file copied into the networks folder first.)

## Is the number right?

Two checks, both reproducible:

1. **The engine against an independent one.** `python3 mcp/eval/demo_gallery.py` makes the same three tool calls
   with no model and compares every state with reference marginals that pgmpy 1.1.2 computed on bnlearn's BIF copy
   of the network (exact variable elimination; UnBBayes reads the `.net` copy and uses a junction tree). All four
   states agree to four decimals, and the sum is **92.90%** in both. The report is `mcp/eval/results/demo-gallery-scripted.md`.
2. **The assistant against the engine.** The answer above quotes 92.9%, the engine's number. A model can still
   misquote a result, so look at the tool result under the answer, as shown. `python3 mcp/eval/demo_gallery_claude_code.py`
   repeats the run and fails if the answer does not quote the engine's number.

What the number is not: a prediction about any real driver. It follows from the network's tables, which come from the
literature, and from the one assumption of the network that the question uses (the driver is a teenager with a severe
accident, nothing else known).
