# SVN branches and tags in Git

The SourceForge SVN repository (`https://svn.code.sf.net/p/unbbayes/code`) has `trunk`, 6 branches and 25 tags.
Trunk was imported with full history in PR #144 (#140). The branches and tags were imported in #184.
They are on GitHub as:

- **branches:** `svn-branches/<name>`.
  GitHub already has a branch called `svn`, so Git can't create `svn/branches/<name>` (a ref can't be a file and a folder at once).
- **tags:** annotated tags `svn/tags/<name>`. Spaces in names become `_`.
  Each tag's message gives the SVN path and revision, the SVN copy source and the trunk commit it is attached to.

Every commit keeps its `git-svn-id:` line, so you can find the SVN revision of any commit.

## How trunk is laid out in Git

`feat/140-svn-import` has two trunk histories, joined by the merge commit `0984f02fe`:

| SVN path | Git path | Lineage | `git-svn-id` |
|---|---|---|---|
| `/trunk/UnBBayes` (the core) | repository root | `main` (first parent) | `…/trunk/UnBBayes@N`, r7–r4715 |
| everything else in `/trunk` | `modules/<svn-name>/` | second parent of `0984f02fe` (tip `32f01429e`, r4714) | `…/trunk@N`, r1–r4714 |

## How the branches and tags were attached

1. **Fetch.** Each SVN path was fetched on its own with
   `git svn init --no-minimize-url <url>/<kind>/<name>` and `git svn fetch --no-follow-parent -r <first>:HEAD`.
   This used the same `authors.txt` as trunk, so only revisions that touch that path were fetched.
2. **Paths and redaction.** `git filter-repo --replace-text redact.txt` used the same rules as PR #144.
   It ran together with a path mapping that copies the trunk layout:
   - **trunk layout** (the SVN path holds `UnBBayes/` and/or module folders, like `/trunk`): `UnBBayes/x` goes to `x` and any other `y` goes to `modules/y`;
   - **root layout** (the SVN path is a copy of `…/UnBBayes` itself): paths are kept as they are.
3. **Attach.** Each history was re-created commit by commit (`git hash-object -t commit`) in a scratch repository.
   Tree, author, committer, dates and message are byte-for-byte the same; only the `parent` lines change:
   - The first commit gets as parent the latest trunk commit whose SVN revision is at or before the copy revision.
     That is the core commit (`trunk/UnBBayes@N`) if the copy has root content, and/or the modules commit (`trunk@N`) if it has `modules/`.
     A copy of both gets both, which makes a merge commit.
   - Tags copied from `branches/UnBBayesOntologyMaven` get that branch's imported commit at or before the copy revision.
   - Later commits get the previous re-created commit.

   This makes the grafts permanent: the pushed objects really have these parents, and no `git replace` is needed.
4. **Empty first revisions dropped.** Four branches were created as an empty folder in one revision, and the copies were added in the next.
   The empty revision (r3184, r2622, r2375, r4677) has an empty tree, so it was dropped.
   Its message is below in Notes.
5. **Tags.** Every SVN tag is a single revision.
   It became one commit (the SVN copy, with its own tree) whose parent is the trunk or branch commit, plus an annotated tag.
   The tagger is the SVN author of the tag revision.

### Reading the diffs

A Git commit holds the whole tree of the SVN path, so the diff of an imported first commit against its parent can look big:

- Copies of one module (e.g. `svn/tags/unbbayes.prs.mebn-1.18.14`, `svn-branches/Bug171`) contain only `modules/<that module>`.
  Their diff against the modules lineage shows the other modules as deleted.
- SVN copies made from mixed revisions (`R … (from …:later rev)` in `svn log -v`) differ from the parent by those later files.
- Old `/trunk` copies whose other folders were deleted in the tag revision (e.g. `RELEASE_3-0-ALPHA-UnBBayesOntology`) hold only the core.
  They are attached to the core lineage only, with no diff.

## Table

SVN revs is the number of SVN revisions on the path (`svn log --stop-on-copy`). Commits is the number of new Git commits.

### Branches

| SVN path | Copy source | SVN revs | Git ref | Commits | Attached to | Notes |
|---|---|---|---|---|---|---|
| `branches/UnBBayesOntologyMaven` | `/trunk:1079` (r1082) | 567 | `svn-branches/UnBBayesOntologyMaven` | 567 | `23b65ef5b` trunk/UnBBayes@1079 | The other trunk folders were deleted on copy, so it has the core only. Last change 2009-09-13. |
| `branches/UnBBayesPagedGUICPT` | `/trunk/UnBBayes:3916` (r4260) | 10 | `svn-branches/UnBBayesPagedGUICPT` | 10 | `9ec6354b3` trunk/UnBBayes@3907 | Root layout. `.classpath` and `.settings` replaced from :3952. Last change 2020-10-06. |
| `branches/UnBBayes_Improvements_July2012` | `/trunk/UnBBayes:2375` (r2376) | 24 | `svn-branches/UnBBayes_Improvements_July2012` | 23 | `5f09fe3a0` trunk/UnBBayes@2373 | Empty r2375 dropped (no message). |
| `branches/loopyBP` | `/trunk/UnBBayes:4613` (r4678) | 3 | `svn-branches/loopyBP` | 2 | `32638571b` trunk/UnBBayes@4602 | Parts replaced from :4646–4675. Empty r4677 dropped ("Starting a simple implementation of loopy Belief propagation", same message as r4678). |
| `branches/Bug171` | `/trunk/unbbayes.prs.mebn:3167` (r3185) | 6 | `svn-branches/Bug171` | 5 | `a8cf39c6f` trunk@3167 | Only `modules/unbbayes.prs.mebn`. Parts replaced from :3181–3183. Empty r3184 dropped ("Bug 171 - Trying to solve"). |
| `branches/UnBBayesDAGGRE` | `/trunk/unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm:2492` (r2623) | 2 | `svn-branches/UnBBayesDAGGRE` | 1 | `fd578e58d` trunk@2492 | Only that module. Many files replaced from :2494–2618. Empty r2622 dropped ("Branched because a bug in Long and long comparison in a working old version"). |

### Tags

| SVN path | Copy source | SVN rev | Git ref | Commit | Attached to | Notes |
|---|---|---|---|---|---|---|
| `tags/Version_BN_ID_L` | `/trunk:259` | r260 | `svn/tags/Version_BN_ID_L` | `2f1846bb9` | `00851a75f` trunk/UnBBayes@259 | Core only |
| `tags/Version08` | `/trunk:264` | r265 | `svn/tags/Version08` | `461cb40a9` | `3b7318d48` trunk/UnBBayes@264 | Only `src/` |
| `tags/UnBBayes09` | `/trunk:296` | r297 | `svn/tags/UnBBayes09` | `249dd72df` | `2b369f409` trunk/UnBBayes@296 | Core only |
| `tags/UNBBAYES_V_01_05` | `/trunk:609` | r610 | `svn/tags/UNBBAYES_V_01_05` | `7f6a42b23` | `1e9a0e3ad` trunk/UnBBayes@609 | Core only |
| `tags/RELEASE_3-0-ALPHA-UnBBayesOntology` | `/trunk:1079` | r1080 | `svn/tags/RELEASE_3-0-ALPHA-UnBBayesOntology` | `dd4028c85` | `23b65ef5b` trunk/UnBBayes@1079 | Other folders deleted in r1080 |
| `tags/Root_UnBBayesOntologyMaven` | `/trunk:1079` | r1081 | `svn/tags/Root_UnBBayesOntologyMaven` | `8a8ce37c3` | `23b65ef5b` trunk/UnBBayes@1079 | Core only |
| `tags/Root_TentativasEmerson` | `/trunk:1161` | r1162 | `svn/tags/Root_TentativasEmerson` | `1b1c17e61` | `72561a77a` trunk/UnBBayes@1161 | Core only |
| `tags/UnBBayes_MEBN_PrePseudocodeOptimization` | `/branches/UnBBayesOntologyMaven:1200` | r1201 | `svn/tags/UnBBayes_MEBN_PrePseudocodeOptimization` | `cf683d6c9` | `25a44731e` branches/UnBBayesOntologyMaven@1200 | Parts replaced from /trunk/UnBBayes:1200 |
| `tags/Release-3-3-29-20080520-01` | `/branches/UnBBayesOntologyMaven:1217` | r1218 | `svn/tags/Release-3-3-29-20080520-01` | `26154a3ef` | `64baa04c3` branches/UnBBayesOntologyMaven@1217 | Parts replaced from /trunk/UnBBayes:1217 |
| `tags/UNBBAYES_3_5_1-BETA` | `/branches/UnBBayesOntologyMaven:1266` | r1267 | `svn/tags/UNBBAYES_3_5_1-BETA` | `8552e53b4` | `b6be20298` branches/UnBBayesOntologyMaven@1266 | Parts replaced from /trunk/UnBBayes:1266 |
| `tags/UnBBayesMEBNBeforeNewGUI` | `/branches/UnBBayesOntologyMaven/UnBBayes:1528` | r1602 | `svn/tags/UnBBayesMEBNBeforeNewGUI` | `1bb036395` | `09cc0579c` branches/UnBBayesOntologyMaven@1528 | Root layout. Parts replaced from :1536–1564 |
| `tags/Release-3-52-7-20090911-01` | `/branches/UnBBayesOntologyMaven/UnBBayes:1666` | r1667 | `svn/tags/Release-3-52-7-20090911-01` | `d56fee2f2` | `a1b01bdf0` branches/UnBBayesOntologyMaven@1665 | Root layout |
| `tags/unbbayes.prs.prm-20120809` | `/trunk/unbbayes.prs.prm:2451` | r2452 | `svn/tags/unbbayes.prs.prm-20120809` | `ce1fc1ddc` | `f04e3e65d` trunk@2451 | One module |
| `tags/UnBBayes.core 20121125` | `/trunk/UnBBayes:2579` | r2580 | `svn/tags/UnBBayes.core_20121125` | `d70955329` | `20f4b7089` trunk/UnBBayes@2567 | Name sanitised |
| `tags/unbbayes.prs.mebn-1.18.14` | `/trunk/unbbayes.prs.mebn:3625` | r3734 | `svn/tags/unbbayes.prs.mebn-1.18.14` | `1fa67c1ac` | `ee300eb5a` trunk@3625 | One module |
| `tags/4.22.19-SNAPSHOT-2ND_ORDER_BN` | `/trunk/UnBBayes:3788` | r3789 | `svn/tags/4.22.19-SNAPSHOT-2ND_ORDER_BN` | `2868e96c1` | `773444d65` trunk/UnBBayes@3788 | |
| `tags/unbbayes.learning-1.2.2-SNAPSHOT-2ND_ORDER_BN` | `/trunk/unbbayes.learning:3789` | r3790 | `svn/tags/unbbayes.learning-1.2.2-SNAPSHOT-2ND_ORDER_BN` | `ac4164977` | `bacdf720e` trunk@3787 | One module |
| `tags/4.22.19-SNAPSHOT-2ND_ORDER_BN-commons.math` | `/trunk/UnBBayes:3791` | r3792 | `svn/tags/4.22.19-SNAPSHOT-2ND_ORDER_BN-commons.math` | `cfbe219cd` | `cc3663abd` trunk/UnBBayes@3791 | |
| `tags/unbbayes.learning-1.3.2-SNAPSHOT-2ND_ORDER_BN` | `/trunk/unbbayes.learning:3798` | r3799 | `svn/tags/unbbayes.learning-1.3.2-SNAPSHOT-2ND_ORDER_BN` | `ab20a97d6` | `d99c8d17e` trunk@3798 | One module |
| `tags/4.22.19-SNAPSHOT-2ND_ORDER_BN-commons.math-evidences` | `/trunk/UnBBayes:3801` | r3802 | `svn/tags/4.22.19-SNAPSHOT-2ND_ORDER_BN-commons.math-evidences` | `6ced7cc96` | `e04f72dd8` trunk/UnBBayes@3801 | |
| `tags/MEBN_1.19.15-SNAPSHOT_ReduceTrace` | `/trunk/unbbayes.prs.mebn:3877` | r3878 | `svn/tags/MEBN_1.19.15-SNAPSHOT_ReduceTrace` | `553cf46b3` | `aff30f473` trunk@3877 | One module |
| `tags/UnBBayes-Learning-ProbNodeConditionedCounts` | `/trunk/UnBBayes` + `/trunk/unbbayes.learning` :3890 | r3891 | `svn/tags/UnBBayes-Learning-ProbNodeConditionedCounts` | `60d64aaf6` | `0c3a5e5c9` trunk/UnBBayes@3889 + `80341ea99` trunk@3890 | Merge of both lineages |
| `tags/4.22.19-SNAPSHOT-190618-0338` | `/trunk/UnBBayes:3892` | r3893 | `svn/tags/4.22.19-SNAPSHOT-190618-0338` | `c938a11fe` | `83b568403` trunk/UnBBayes@3892 | |
| `tags/UnBBayes_PROWL2_StructuralReasoner_190912` | `/trunk/UnBBayes`, `unbbayes.gui.mebn.ontology.protege`, `unbbayes.learning` :3960 | r3961 | `svn/tags/UnBBayes_PROWL2_StructuralReasoner_190912` | `f055407f5` | `dc2a36f23` trunk/UnBBayes@3959 + `67f4a5505` trunk@3955 | Merge of both lineages |
| `tags/V10` | `/branches/Michael:5` | r6 | `svn/tags/V10` | `f91a14ff7` | `76da66f1b` trunk@3 | `branches/Michael` (copied from /trunk:3 in r4, deleted later) is not imported. Tag attached to trunk@3 (`modules/icones`) |

Totals: 6 branches with 608 commits, and 25 tags with one commit each, so 633 new commits.

## Redaction check

The redaction rules are the same as in PR #144 (`--replace-text`, password lines in config files become `REDACTED`).

The check went like this:
- It took the secret values that the rules match in the **unredacted** sources: every revision of the fetched branches and tags, plus the trunk MLN config files. That gave 3 distinct values.
- It counted them in every blob, commit message and tag message that is new in this import (633 commits, 3356 blobs).

Result: each secret 0 times, rule matches with a value other than `REDACTED` 0, secrets in messages 0. Only counts were printed.

## Reproducing

The scripts are in the maintainer's `svn-full/` working folder, next to the trunk import:
- `explore.sh`: `svn log` / `svn ls`, read-only.
- `paths.txt` and `fetch-one.sh`/`fetch.sh`: `git svn` per path.
- `graft.txt`: copy sources and candidate parents.
- `filter.sh`: path mapping and redaction.
- `rebuild.py`: attach, branches and tags.
- `check.py`: redaction counts.
- `push.sh`.

SVN had no commit after r4715 when this was done.
