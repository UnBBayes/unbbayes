# Coverage map (test selection stage 0, UnBBayes#2819)

Every night the Build records which production source files each test class runs, and publishes the
result as `coverage-map.json`. It is the first step of running, on a pull request, only the test classes
its change can affect (UnBBayes#2799). **Nothing is skipped because of it yet.**

```mermaid
flowchart LR
    A[Nightly Build: every test job] -->|this agent: one list per test class| B[coverage_map.py part<br/>one file per job]
    B --> C[coverage_map.py merge<br/>job coverage-map]
    C --> D[artifact coverage-map<br/>kept 30 days]
```

## Get the newest map

```bash
run=$(gh run list -R UnBBayes/unbbayes --workflow build.yml --event schedule --limit 1 --json databaseId --jq '.[0].databaseId')
gh run download "$run" -R UnBBayes/unbbayes -n coverage-map
```

The run's summary page has the main numbers and the test classes that always run.

## Read it

| Key | Meaning |
|---|---|
| `commit`, `built_at`, `run_url` | what was measured, when (UTC) and where |
| `missing_parts` | test jobs that left no data; their test classes are not in the map |
| `test_step_seconds` | per job, the seconds of its test step with the agent on |
| `tests` | every test class that ran: module, class, seconds. Other keys name a test class by its position here |
| `always_run` | positions of the test classes that must always run |
| `sources` | every production source file of the core (`.`) and of `modules/`: its module, and the positions of the test classes that ran code in it. An empty list means that no code of it was seen running, not that no test needs it |

To find the tests for a change, join the lists of the changed files, and add `always_run` and every
test class that is not in the map. The map has no answer for these changed files, so run what today's per-module rule runs:

- a file that is not in `sources` (web, build files, data files, a new class);
- a file whose list is empty, such as an interface.

**How old it may be: 48 hours.** Older than that, or with no map at all, ignore it and use the
per-module rule. A map with `missing_parts` can be used, because a test class it doesn't name always runs.

## What always runs, and why

- A test class with no list, or whose list names no production file. It may read files or check the
  build, and no change could select it.
- A test class that started another program. That is often UnBBayes in a second Java, whose code the
  agent cannot see.

## What the map cannot see

Stage 1 (UnBBayes#2820) only reports, and counts how often these matter before any test is skipped.

- **Files a test reads instead of running:** networks, `plugin.xml`, or Java sources and class files an
  architecture test scans. So `select_tests.py` also selects every test class that names the changed file's folder, and a
  change outside Java sources goes to the per-module rule.
- **Interfaces and annotations.** They usually have no code of their own, so their list is empty although many
  classes depend on them (`INode.java`, for example). That is why an empty list goes to the per-module rule.
- **Code that ends in an exception thrown further down.** JaCoCo notes that code ran only when it reaches the next of its
  marks, and an exception from a called method skips it. A test of an error path can be missing from a file's list.
- **Constants.** The compiler copies a `static final` number or text into the classes that use it, so
  using one runs no code of the class that declares it.
- **A test class that changed on main after the map was built.** The map has its old list until the next night.
- **Code that runs once per JVM,** such as a static initialiser. It counts for the first test class that needs it, not for later ones.
- **Work left on another thread** when a test class ends counts for the next one.

## The report on each pull request (stage 1, UnBBayes#2820)

`tools/ci/select_tests.py` reads the newest map at the end of the Build's `headless` job. On the run's summary page it
lists the test classes the change would select, the ones that always run, and the files for which today's
per-module rule decided, with the reason. **Every test still runs.** The rules for each kind of file are at the top of the script. The
artifact `test-selection-a<attempt>` (kept 30 days) holds the same as JSON, to count the misses: test classes that failed and were not selected.

Try it on your last commit, with the map from above:

```bash
python3 tools/ci/select_tests.py report --map coverage-map.json --base HEAD^1
```

## How the agent works

`CoverageAgent` starts only in a Surefire test JVM, through `JAVA_TOOL_OPTIONS`, so no pom changes.
It starts JaCoCo (Java Code Coverage) there and adds a call to Surefire's own "this test class is done" method. At each
call it writes the classes that ran since the last one to `target/coverage-map/<test class>.txt`.

If anything fails, it prints a `[coverage-map]` warning and the tests run without a map. That includes the mark for
started programs: without it, the JVM writes no lists at all, so its test classes always run. If the agent cannot
be built, the nightly's tests run as on any other day.

On the core suite, without a display (a Mac, 2026-12-23), the same 2107 tests passed with and without the agent. Maven took 72 s with it and 57 s without.
On GitHub's runners the same day, the test steps of the core and the seven module shards took 24 min with the agent and
the nightly's slow tests, against 18 min in an ordinary full run without either.

## Try it

```bash
export JAVA_TOOL_OPTIONS="$(tools/ci/coverage-map-agent/build.sh)"
mvn -B test -Dtest=NetIORoundTripTest
python3 tools/ci/coverage_map.py part . --name build -o /tmp/part-build.json
python3 tools/ci/coverage_map.py merge /tmp --commit "$(git rev-parse HEAD)" -o /tmp/coverage-map.json
```

Tests: `mvn -q -f tools/ci/coverage-map-agent/pom.xml package` (the agent) and
`python3 tools/ci/test_coverage_map.py` (the map and its wiring in the Build).
