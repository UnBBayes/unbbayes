# Parity corpus — format version 1

A shared set of networks, steps and expected results that every way of running UnBBayes must
agree on (issue #1321). The format is the REST v1 design's (#1329 §6, "CanonicalJson format
version 1"), with the two extensions noted below. The Java engine runs it today in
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
	"source": "engine",
	"checked": "How the recorded numbers were checked.",
	"ops": [
		{"action": "set_evidence", "args": {"evidence": {"Wet": "yes"}}}
	],
	"expect": {
		"action": "query",
		"beliefs": {"Rain": {"yes": 0.6923077, "no": 0.30769235}},
		"probabilityOfEvidence": 0.26
	}
}
```

A runner opens `network`, runs `ops` as **one batch call**, then runs each `expect` entry's action
and compares its result with the entry's recorded numbers.

**`ops` change the session only.** They never write a file or replace the network:
`save_network`, `open_network`, `new_network`, `create_network`, `undo`, `redo` and a nested
`batch` are refused when a case is read, and so is an action the runners do not know yet (both
runners keep the same list of session-only actions). A new action must be classified
first: the Java runner's test fails until it is.

**`set_evidence` merges by node.** A later call keeps the findings on other nodes and replaces the
finding on a node it names again (`asia-evidence-merge-and-replace` pins this). To start over, use
`clear_evidence`.

| Key | Required | Meaning |
|---|---|---|
| `format` | yes | `1`. A runner refuses any other value. |
| `id` | yes | The file name without `.json`. |
| `description` | no | One sentence on what the case covers. |
| `network` | yes | Path of a `.net`, `.dne` or XMLBIF `.xml` file, **relative to the repository root**. |
| `source` | yes | Where the recorded numbers came from: `engine` (recorded by the Java recorder, see below) or `hand` (worked out independently, for example by enumerating the joint). |
| `checked` | no | How the recorded numbers were checked, in words. |
| `ops` | no | The steps before the checks: `[{"action", "args"}…]`, exactly the `actions` of REST v1's batch call (#1329 §3) and of MCP's `batch` tool, so a runner can send it as it is. Any action may appear, for example `set_evidence` (`{"evidence": {node: finding}}`, where a finding is `"yes"`, `{"state": "yes"}`, `{"not": "yes"}` or `{"likelihood": [0.8, 0.2]}`) or an edit before a query. Missing means no steps. |
| `expect` | yes | One entry, or a non-empty **array of entries** for a case that checks more than one action (extension 1). Each entry is described below. |

An `expect` entry:

| Key | Required | Meaning |
|---|---|---|
| `action` | yes | `query` or `expected_utilities` in format 1. |
| `args` | no | The action's arguments, for example `{"targets": ["L"]}` or a what-if `{"evidence": {…}}`. |
| `tolerance` | no | Positive number, default `1e-9`. See "Comparing" below. |
| `beliefs` | for `query` | `{node: {state: probability}}`. An `engine` query without `targets` lists every chance node; a `hand` case may list a few. |
| `probabilityOfEvidence` | no, `query` only | P(evidence), as `query` reports it, beside `beliefs` (extension 2). |
| `expectedUtilities` | for `expected_utilities` | `{decision: {option: expected utility}}`. |

Any other key is an error, so a misspelt key fails rather than being ignored.

**Extensions to the §6 sketch** (Uber TL, PR #1370): `expect` may be an array, and
`probabilityOfEvidence` sits beside `beliefs`. Neither contradicts the sketch: a one-entry case
reads exactly as §6 shows it.

## Comparing

A runner computes the same keys as the entry records and walks the entry's recorded keys: every
key it lists must be present, and every number must satisfy

    |actual - expected| <= tolerance * max(1, |expected|)

which is absolute for probabilities and relative for large utilities. Keys the runner computes but
the entry does not list are not checked.

The engine computes marginals in single precision (`float`). The actions layer reports each one as
the shortest decimal that reads back as that float (so `0.30769235`, not `0.307692307...`).
`engine` cases store those decimals, so any client that receives the engine's numbers, whether
Java, REST or Python, matches them to well within `1e-9`. A `hand` case holds exact values rounded
for publication, so it uses a looser tolerance (`1e-4` for 4 decimals).

The Java runner also checks each `query` entry against the desktop's own propagation (the file
reader, the junction tree, `addFinding`, `addLikeliHood`) to float precision (`1e-6` relative),
when `ops` holds only `set_evidence` steps with findings the desktop path enters.

## Who may change the numbers

- **`engine` numbers are recorded, never typed.** The recorder is the Java runner with
  `-Dparity.regenerate=true` (§6's "recording comes from the core, not REST"; run by hand, never in
  CI). It runs each case through `ActionRegistry.standard()` in process, not through REST, so a
  REST-layer bug can't be recorded as truth. New or changed numbers are reviewed in the PR that
  adds them, under `gate:tl`.
- **`hand` numbers are independent anchors**, worked out outside UnBBayes and cited in `checked`.
  `asia-xray-anchor` holds the ADR-001 Asia posteriors given X = yes, from brute-force enumeration
  (`docs/research/algorithms/junction-tree/asia_enumeration.py`).
- A bug fix that changes numbers adds or updates a case in the same PR.

## Runners and seed set

- **Java:** `src/test/java/unbbayes/parity/ParityCorpusTest.java`, through `ActionRegistry` in process (and the recorder).
- **REST:** `web/server/src/test/java/unbbayes/web/parity/ParityCorpusRestTest.java` (#1467). It imports
  each case's network with `POST /api/v1/networks/import`, sends `ops` as one
  `POST /api/v1/networks/{id}/actions/batch`, and runs each `expect` entry with
  `POST …/actions/{action}`. It reads these files itself, as the Python runner will.
- **Python:** pytest through the client, with python-0.1.0 (#1320).

The seed set covers Asia (the ADR-001 anchor, X-ray and dyspnoea, merged evidence), ALARM, Cardio and the car-buyer
influence diagram, with hard findings, ruled-out states (`not`), likelihood (virtual) findings and, in `asia-jeffrey`, a
Jeffrey-rule finding (`{"soft": [0.7, 0.3]}`, a target marginal; #1680). The Java runner checks that case
against the desktop with its "use soft evidence instead of likelihood evidence" option.

## Finding the corpus

Runners look for the folder in this order: their own setting (Java: the system property
`parity.dir`, which the POM sets), then the environment variable `UNBBAYES_PARITY_DIR` (for
running from an sdist or another checkout), then `testdata/parity` under the repository root.

## Adding a case

1. Add `cases/<id>.json` with `format`, `id`, `network`, `source: "engine"`, a `description`, the
   `ops`, and `expect` entries holding only `action` (and `args` or `tolerance` if needed). If the
   network is new, put it in `networks/`.
2. Record the numbers:
   `mvn test -Dtest=ParityCorpusTest -Dparity.regenerate=true`. The run rewrites every `engine`
   case with sorted keys and tab indentation, then fails on purpose so that a recording is never
   mistaken for a pass. It never rewrites `hand` cases.
3. Review the diff (do the numbers make sense?), then run `mvn test -Dtest='ParityCorpus*'`
   without the flag.

No code changes are needed: the runners pick up every file in `cases/`.

## Versioning

A change that an existing runner would read differently (a new required key, a new action in
`expect`, a change to the comparison) is format `2`. Runners refuse versions they do not know.
Adding cases does not change the version.
