# R31 re-check on the counting cases: pruner identity (development data only)

The run that comment 7799948710 on issue #2076 reports, and that entry 49 of the freeze record cites. It compares, just before d-separation pruning, the same network, query and findings under two pruners: the Bayes-ball pruner of `08f75d254c21929e69d1b206a6a07b31fd06728f`, and the route pruner from before #2205, its source pinned at `98c862bb7` (copied in `old-pruner-source/`). For each, it records the removed nodes, the kept nodes and the findings kept, each as a count and a sha256 of the sorted names.

- **Input:** the 261 files of `h9dir-sha256.txt`, the development set that a clean `08f75d254` regenerates (the same list as `../l-run-08f75d254/h9dir-sha256.txt`, and as `resources/h9` on main since #2325). Development seeds only.
- **Code:** the driver class comes from the probe commit `67a946c8c` (`08f75d254` plus one commit, merged for the record by #2347 as `d937efc8f`). The core and plug-in classes come from the clean `08f75d254`. The digests of the four class folders and the classpath order are in `summary.json`. (Its note "not pushed" was true when the run was made.)
- **Runs:** `prune_run.py H9DIR OUT core/heavyrun.py CPFILE` runs one JVM per query and form under heavyrun (20 GB, `-Xmx8g`), with a 120 s bound on the old pruner.
- **Result (`prune-identity.jsonl`, one line per query and form):** 2000 records, 1000 per form, all `identical`, none `different` or `no_record`. The pruner removes at least one node in 125 hub-form queries and 126 direct-form queries. The old pruner's longest time is 0.03 s, so the bound was never reached.

Recount from this folder:

```sh
python3 -c "import json,collections as c;R=[json.loads(l) for l in open('prune-identity.jsonl')];print(c.Counter((r['form'],r['status']) for r in R),c.Counter(r['form'] for r in R if r['new']['removed']>0),max(r['old_seconds'] for r in R))"
```

**One edit to `prune_run.py`:** a local absolute path on line 4 is replaced by the same path under `~` (plus `import os`). The file as run had sha256 `21996811811e76d719222280443e81ed9e23f195fc0490f96f9def6055e8e91f`. Every other file is byte-equal to the run's records. The sha256 of every file in this folder is in `SHA256SUMS`.
