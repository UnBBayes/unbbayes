# H5's confirmatory run (run freeze `e47644fc1`, run commit `832241c79`)

H5 is **inconclusive**: the research lead's reading on #2427, recorded in entry 55 of `evaluation-plan-freeze.md`.

- **Freeze:** PR #2619, merged with a merge commit by the Uber TL. That merge is `<c>` = `e47644fc191c6a7597f763b908e53e4c7cdcb47b`, and it carries the annotated tag `research/h5-run-freeze`. `<c>^1..<c>` changes only `data/h5/run-freeze.json` (sha256 `8faa9a94…690f`). The harness commit is `847c9e67e`.
- **Seeds:** `base_seed(<c>, S)`, recomputed independently by the research lead after the run, with these results:

  | S | seed |
  |---|---|
  | `H5/rel-f1` | 578342483 |
  | `H5/rel-stack` | 3058378098 |
  | `H5/rel-salt` | 1263024291 |
  | `H5/bootstrap` | 1189796096 |

  No seed was given on the command line.
- **Code:** a fresh detached worktree at `<c>^2` = `832241c79cd082764ff7e14edcd2ebd53622b1a6`, with `git status` empty before and after the run.
- **Command:** `mebn-learning h5`, with `--relbench` for each of the three databases and its declared root and time column, `--run-freeze data/h5/run-freeze.json --freeze-commit <c>`. It ran under heavyrun with its default cap of 44.8 GB. Every data file was checked against its declaration's sha256 by `load_relbench`.
- **Run facts:**
  - **Time:** started 2026-12-23T07:02:41Z, ended 09:04:55Z; exit 0 and 6,814 s.
  - **Memory:** peak 27.97 GB in total, 27.94 GB in one process.
  - **Output:** stdout was empty. The error stream held only uv's six lines setting up the environment (CPython 3.11.18 and 13 packages), with no warning.

| file | what |
|---|---|
| `run/h5.md` | the harness's report: the primary table, the verdict line, the three secondaries, the losses per template and arm, and the learned fragments |
| `run/h5.json` | the same in full, with `run_freeze` (the freeze file and its sha256, the three commits, and every data-set name and seed) |
| `run/run-facts.txt` | the start and end times and the exit code |

Not here: the heavyrun log and the environment lines, because they hold local paths. The sha256 of every file here is in `SHA256SUMS`.
