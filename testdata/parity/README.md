# Parity corpus — format version 1

A shared set of networks, evidence and expected beliefs that every way of running UnBBayes must
agree on (issue #1321). The Java engine runs it today in
`src/test/java/unbbayes/parity/ParityCorpusTest.java`; the Python package's pytest runner (#1355)
and the REST API's runner read the same files. Nothing in this folder is Java-specific: Maven reads
it in place (`${project.basedir}/testdata/parity`), not as a test resource.

## Layout

```
testdata/parity/
  README.md        this file: the format and its version
  cases/*.json     one case per file; the file name is the case id
  networks/        networks made for the corpus (the others live in examples/)
```

## A case

```json
{
	"format": 1,
	"id": "two-components",
	"description": "What the case covers, in a sentence.",
	"network": "testdata/parity/networks/two-components.net",
	"evidence": {"Wet": "yes"},
	"tolerance": 1e-9,
	"source": "engine",
	"checked": "How the expected numbers were checked.",
	"expected": {
		"beliefs": {"Rain": {"yes": 0.6923077, "no": 0.30769235}},
		"probabilityOfEvidence": 0.26,
		"expectedUtilities": {"D1": {"steering": 22.999998}}
	}
}
```

| Key | Required | Meaning |
|---|---|---|
| `format` | yes | `1`. A runner refuses any other value. |
| `id` | yes | The file name without `.json`. |
| `description` | no | One sentence on what the case covers. |
| `network` | yes | Path of a `.net`, `.dne` or XMLBIF `.xml` file, **relative to the repository root**. |
| `evidence` | no | Findings, exactly the `evidence` argument of the `set_evidence` action (and the MCP tool and REST call of the same name): `"yes"`, `{"state": "yes"}`, `{"not": "yes"}`, `{"likelihood": [0.8, 0.2]}` (one weight per state, in the node's state order). `{"soft": [...]}` (Jeffrey's rule) and `{"conditional": [...]}` will be added in a later version. Missing means no evidence. |
| `tolerance` | no | Positive number, default `1e-9`. See "Comparing" below. |
| `source` | yes | Where `expected` came from: `engine` (made by the engine, see "Adding a case") or `hand` (worked out independently, for example by enumerating the joint). |
| `checked` | no | How the expected numbers were checked, in words. |
| `expected.beliefs` | yes | `{node: {state: probability}}`. An `engine` case lists every chance node; a `hand` case may list a few. |
| `expected.probabilityOfEvidence` | no | P(evidence), as `query` reports it. |
| `expected.expectedUtilities` | no | `{decision: {option: expected utility}}`, for influence diagrams, as `expected_utilities` reports them. |

Any other key is an error, so a misspelt key fails rather than being ignored.

## Comparing

A runner computes the same shape as `expected` and walks `expected`: every key it lists must be
present, and every number must satisfy

    |actual - expected| <= tolerance * max(1, |expected|)

which is absolute for probabilities and relative for large utilities. Keys the runner computes but
`expected` does not list are not checked.

The engine computes marginals in single precision (`float`). The actions layer reports each one as
the shortest decimal that reads back as that float (so `0.30769235`, not `0.307692307...`).
`engine` cases store those decimals, so any client that receives the engine's numbers, whether
Java, REST or Python, matches them to well within `1e-9`. A `hand` case holds exact values rounded
for publication, so it uses a looser tolerance (`1e-4` for 4 decimals).

The Java runner also checks each case against the desktop's own propagation (the file reader, the
junction tree, `addFinding`, `addLikeliHood`) to float precision (`1e-6` relative).

## Who may change the numbers

- **`engine` numbers are recorded, never typed.** They come from the Java recorder
  (`-Dparity.regenerate=true`, which runs each case through `ActionRegistry.standard()` in process,
  not through REST, so a REST-layer bug can't be recorded as truth). New or changed numbers are
  reviewed in the PR that adds them, under `gate:tl`.
- **`hand` numbers are independent anchors**, worked out outside UnBBayes and cited in `checked`.
  `asia-xray-anchor` holds the ADR-001 Asia posteriors given X = yes, from brute-force enumeration
  (`docs/research/algorithms/junction-tree/asia_enumeration.py`).
- A bug fix that changes numbers adds or updates a case in the same PR.

## Finding the corpus

Runners look for the folder in this order: their own setting (Java: the system property
`parity.dir`, which the POM sets), then the environment variable `UNBBAYES_PARITY_DIR` (for
running from an sdist or another checkout), then `testdata/parity` under the repository root.

## Adding a case

1. Add `cases/<id>.json` with `format`, `id`, `network`, `evidence`, `source: "engine"`, a
   `description`, and `"expected": {}`. If the network is new, put it in `networks/`.
2. Fill in `expected` from the engine:
   `mvn test -Dtest=ParityCorpusTest -Dparity.regenerate=true`. The run rewrites every `engine`
   case with sorted keys and tab indentation, then fails on purpose so that a regeneration is never
   mistaken for a pass. It never rewrites `hand` cases.
3. Review the diff (do the numbers make sense?), then run `mvn test -Dtest='ParityCorpus*'`
   without the flag.

No code changes are needed: the runners pick up every file in `cases/`.

## Versioning

A change that an existing runner would read differently (a new required key, a new kind of
evidence, a change to the comparison) is format `2`. Runners refuse versions they do not know.
Adding cases does not change the version.
