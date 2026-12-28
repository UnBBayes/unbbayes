# Demo: "my test came back positive" with the MCP server

A worked example of the [MCP server](mcp-server.md): the classic base-rate question, answered with
numbers from published studies. A model that uses the server builds a small network, enters the
test results and quotes what UnBBayes computes. Nothing is guessed, and every input has a source.

**Informational only, not a diagnosis.** The figures come from published studies and depend on the
assumptions below. Talk to a clinician about your own result. The server runs on your computer and
sends nothing anywhere.

## The question

> A woman's screening mammogram came back positive. About 1% of women screened have breast
> cancer, the mammogram detects 80% of cancers, and 9.6% of women without cancer also test
> positive. How likely is it that she has cancer? And if a second, independent test also came back
> positive?

Most people, and in Eddy's 1982 study most physicians, answer "about 75%". The right answer is
about 8%: out of 1,000 women, 10 have cancer and 8 of them test positive, but of the 990 without
cancer, about 95 also test positive. So 8 of roughly 103 positives have cancer.

## The network

Three nodes: `Disease` (yes, no) with an arrow to `Test1` and one to `Test2` (positive, negative).
The assumption the answer states: **given the disease, the tests are independent.** Two scans of
the same body may not be, which would make the second answer lower. The tools used are
`new_network`, `add_node`, `add_edge`, `set_cpt`, `set_evidence` and `query`.

## What the published inputs give

| Source | Inputs | Published answer | UnBBayes |
|---|---|---|---|
| Eddy (1982), mammography | 1%, 80%, 9.6% | about 7.7% | 7.8% (41.2% after a second positive; 4.0% at a 0.5% base rate, 14.5% at 2%) |
| Gigerenzer et al. (2007) | 1%, 90%, 9% | about 1 in 10 | 9.2% |
| BCSC digital mammography | sensitivity 86.9%, specificity 88.9% | no single published answer | 3.8% at an illustrative 0.5% risk, 7.3% at 1% |
| Cochrane rapid antigen tests (2025) | sensitivity 55.0%, specificity 99.5% | about 60% of positives are false at a 0.5% base rate | 64.4% false |

The published figures are rounded, so the demo checks each one within the source's rounding. The
base rates for BCSC and Cochrane are illustrative: use the rate for your own age group (for
example from NCI/SEER) when you ask. What the demo shows is how much the answer moves with the
base rate, and that a positive result is far from a diagnosis when the condition is rare.

## In Claude Desktop

This is the same question asked in Claude Desktop with the UnBBayes extension, after asking Claude to
use UnBBayes. "Used UnBBayes" is the row to look for. Without that ask, Claude may answer by its own
arithmetic and make no tool call; see the [tutorial](../tutorials/mcp.md#7-make-sure-claude-uses-unbbayes)
for how to make it dependable.

![Claude Desktop answering the two-mammograms question with UnBBayes: 7.76% after one positive test, 41.2% after two](../assets/mcp-tutorial/claude-desktop/mammogram-with-unbbayes.png)

## Run it yourself

You need a JDK 21 or later and the built server (`mvn -q -DskipTests package` in `mcp/`; see
[Get it](mcp-server.md)). From the repository root:

```sh
python3 mcp/eval/demo_medical.py
```

It builds each network through the MCP tools, prints the table above with every input's source,
and checks each answer against Bayes' rule written out by hand and against the published figure.
It exits with an error if any check fails. The report from one run is in
[`demo-medical-scripted.md`](https://github.com/UnBBayes/unbbayes/blob/main/mcp/eval/results/demo-medical-scripted.md),
and the transcript of a model doing the same with and without the server is
[`demo-medical.md`](https://github.com/UnBBayes/unbbayes/blob/main/mcp/eval/results/demo-medical.md).
The unit test `MedicalDemoTest` runs the same cases in the build.

## Limits

- Provenance in the report is written by the script. A tool that stores a source with every table
  entry is planned (design §6.3).
- The tests are assumed independent given the disease; the network can be edited to say otherwise.
- Results from a model's chat are its own words around these numbers: check that it quotes the
  tool's output, shows the sources and advises seeing a clinician.
