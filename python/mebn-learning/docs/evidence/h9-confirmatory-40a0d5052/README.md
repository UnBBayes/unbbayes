# H9's confirmatory draw and run (run freeze `40a0d5052`, run commit `1fcf1f5ee`)

H9 is **supported**: the research lead's reading on #2076, recorded in entry 54 of `evaluation-plan-freeze.md`. The direct form is judged and the hub form is reported beside it (entry 53, R45).

- **Seeds:** `seed_base("40a0d5052bab574aafeb13f11079879c1d589a66", "H9/theories")` = 3851096056, from the #2456 merge alone. The candidates are base + *i*. None was skipped and none falls in 1 to 1000.
- **Code:** a clean detached checkout of the run commit `1fcf1f5eedca7833d2bf4c08458d02cdf31cbffb` (`git status` empty before and after every step). The core, MEBN plug-in and learning classes were built from it. Every engine block reads:
  - core, plug-in and harness commits all `1fcf1f5ee`;
  - `citable` true and `allow_old_core` false;
  - digests core `3da446e6…5b87`, plug-in `6be0104f…0bb9`, learning `d78c54f0…650e` (entry 53);
  - pruner `bayes-ball`.

| folder | what |
|---|---|
| `draw/` | The draw: `command.txt`, `stdout.txt`, `seeds.json`, `size-cap.json`/`.md` (L = 530,000, both forms: 3 redrawn, 0 not drawn), `worlds.json`/`.md` (R25), and each theory's `references.json` (`references/`). `files-sha256.txt` lists the sha256 of the 265 files the draw wrote, 200 of them case files; the list itself hashes to `63739b78…8311`. The case and theory files are not committed: they regenerate byte for byte from the seeds at `1fcf1f5ee`. `attempt0-argparse-failed.*` is the first call: zsh's `seq` gave the seeds as `3.8511e+09`, it exited at argument parsing and wrote nothing. |
| `checks/` | The part-6 checks: the read-back of root entities and fan-in (`readback.txt`); R24's floor (`floor.py`, which rebuilds each case's ground network with the harness's `ve.ground`, matching all 600 recorded hidden counts; `floor-OUT1.json`; `floor-dev.json` is the same counter on the development set); #2192's pattern (`Scan2192.java` over the run commit's `TheoryExporter`, in both forms, on the draw and the development set; `scan2192.py` is a looser path rule kept for the record, not the scan the record uses); and `git diff --stat 1fcf1f5ee 40a0d5052`. |
| `run/` | The confirmatory run on the draw: `h9_run --sizes` (`h9-sizes.*`) and the R27 memory run (`h9-memory.*`). Each query ran in each form in its own JVM under heavyrun `--max-gb 20`, `-Xmx19g`, with the double pass (R43). `h9dir-sha256.txt` is the input list. `scoring.txt` is computed from `h9-memory.json`. |

Results:
- **Direct form:** 1000 of 1000 ok, worst float32 difference 2.99e-07, none above 1e-6; double posterior for all 1000, worst 3.02e-08.
- **Hub form:** 1000 of 1000 ok, worst 7.62e-07.
- No query was not built, and the R43 lists are empty.

Posted on #2076: the part-6 record (comment 7949933362) and the results (comment 7951163811).

Not here: the run logs, the heavyrun logs and `run.sh`, because they hold local paths. The sha256 of every file here is in `SHA256SUMS`.
