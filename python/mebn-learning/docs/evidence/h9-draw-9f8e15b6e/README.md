# The H9 draw at run freeze 9f8e15b6e (not H9's confirmatory draw)

Entry 51 of the freeze record says why this draw is not H9's confirmatory draw: the frozen harness learns each theory at 4 root entities and draws each query world at 4 root entities, while R24 fixes training at `G-main/200` and R25 fixes query worlds at 2 root entities. **No posterior was run on it, and none will be.** It is kept here because every freeze and what was run on it is reported (plan §1, rules 2 and 8).

- **Seeds:** from `9f8e15b6edff677264c057b1878773aafb67aca9` (#2363's merge), *S* = `H9/theories`, base 3822548701, candidates base + *i*.
- **Code:** a clean detached checkout of `1a8f0e533ea72580aaa91bc60870eb91b6fd5793`. Core, MEBN plug-in and learning classes were built from it. The folder digests are in `class-digests.json`, and the engine block is in each `size-cap.json`: commits `1a8f0e533`, no `+dirty`, `citable` true, `allow_old_core` false, pruner bayes-ball.
- **`OUT1/`:** `--seeds` 3822548701 to 3822548720. 19 theories written, 3822548716 skipped (no parent).
- **`OUT2/`:** `--seeds` 3822548701 to 3822548721, by entry 50's rule. 20 theories written, 3822548716 skipped again. 1000 queries sized in 200 cases, 0 redrawn, 0 not drawn.
- **`OUT2/references/`:** each theory's `references.json`, with the relation rows of its training world and of all its worlds. They are byte-equal to the files listed in `OUT2/files-sha256.txt`.
- **The files:** each folder has its `command.txt`, `stdout.txt`, `seeds.json`, `size-cap.json`, `size-cap.md`, and `files-sha256.txt`, the sha256 of every file the run wrote (theories and cases included). The case files are not committed. They regenerate byte for byte from the seeds at `1a8f0e533` (OUT1's files are byte-equal to OUT2's for the 19 shared theories).

Generation and sizing only: no `H9Test`, no `h9_run` memory or compare run. The sha256 of every file in this folder is in `SHA256SUMS`.
