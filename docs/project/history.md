# History

How UnBBayes came to be, and how it moved from SourceForge to GitHub. Every fact on this page comes from
the repository: the commit history, [`paper.md`](../../paper.md), the
[wiki home page](../wiki/home.md) and the issues and pull requests linked.

## Origins

UnBBayes was started at the **University of Brasília (UnB)**, which gives it its name. Its authors, as
listed in [`paper.md`](../../paper.md) (2016), are researchers from UnB and from **George Mason University
(GMU)**: Marcelo Ladeira, Rommel Carvalho, Shou Matsumoto, Laecio Santos, Michael Onishi, Paulo Costa,
Danilo Silva, Emerson Machado, Diego Marques and Guilherme Torres.

What the commit history shows:

- **2002.** The repository starts on 25 February 2002 ("New repository initialized by cvs2svn": it was a
  CVS repository first, converted to SVN later). The first files of the core are from March and April 2002.
  The SourceForge project page is cited from 2002 in `paper.md`. The first SVN tags are from 2002
  (`V10` in March, `Version_BN_ID_L` in August, `Version08` in September).
- **2006–2009.** The core's busiest year is 2007. Much of the work of these years is on the SVN branch
  `UnBBayesOntologyMaven` (567 revisions, last change September 2009). The MEBN tags
  `UnBBayes_MEBN_PrePseudocodeOptimization` and `UnBBayesMEBNBeforeNewGUI` and the release tags
  `Release-3-3-29-20080520-01` and `Release-3-52-7-20090911-01` were copied from it. The papers of
  2008–2010 in `paper.md` describe MEBN and probabilistic ontologies in UnBBayes.
- **From 2010.** The plug-ins appear in SVN `trunk` next to the core, each one its own project: the
  histories of `unbbayes.prs.mebn`, `unbbayes.prs.oobn`, `unbbayes.prs.msbn` and `unbbayes.learning`
  start in February 2010. Most commits of the 2010s are in the plug-ins. The last release of the core
  on SourceForge is 4.22.18 (March 2020, see [Install and run](../get-started/install.md)).
- **2022–2025.** Fewer commits each year. The last SVN commit, r4715, is from 25 November 2025.

The commit history lists the developers by their SVN user names or full names; `git shortlog -sn` shows
them.

## Papers

The references in [`paper.md`](../../paper.md):

- Ladeira, M., Carvalho, R., Santos, L., Matsumoto, S. (2002). UnBBayes Web Site (SourceForge.net).
  <https://sourceforge.net/projects/unbbayes/>
- Costa, P. C., Ladeira, M., Carvalho, R. N., Laskey, K. B., Santos, L. L., & Matsumoto, S. (2008). A
  first-order Bayesian tool for probabilistic ontologies. In *Proceedings of the Twenty-First International
  Florida Artificial Intelligence Research Society Conference* (pp. 631–636).
- Carvalho, R. N., Ladeira, M., Santos, L. L., Matsumoto, S., & Costa, P. C. G. (2009). A GUI tool for
  plausible reasoning in the semantic web using MEBN. In *Innovative Applications in Data Mining*
  (pp. 17–45). Springer Berlin Heidelberg.
- Carvalho, R., Laskey, K., Santos, L., Ladeira, M., Costa, P., & Matsumoto, S. (2010). *UnBBayes: modeling
  uncertainty for plausible reasoning in the semantic web*. INTECH Open Access Publisher.
- Matsumoto, S., Carvalho, R. N., Ladeira, M., Costa, P. C. G., Santos, L. L., Silva, D., Onishi, M.,
  Machado, E. (2011). UnBBayes: a java framework for probabilistic models in AI. *Java in Academia and
  Research*.

The [wiki home page](../wiki/home.md) lists related projects that publish UnBBayes plug-ins.

## From SourceForge to GitHub

The project grew up on [SourceForge](https://sourceforge.net/projects/unbbayes/): code in SVN, a wiki,
ticket trackers, forums and the release files. The GitHub repository was created in December 2026 as a
mirror of SVN ([issue #1](https://github.com/UnBBayes/unbbayes/issues/1)), and the move of everything
else is tracked in [issue #187](https://github.com/UnBBayes/unbbayes/issues/187). Issue #1 records that
SVN stays the official repository until the maintainers decide otherwise; SVN commits after r4715, if
any, are not in the imports below.

| What | Where it went | Issue / PR |
|---|---|---|
| The core (SVN `trunk/UnBBayes`, r7–r4715) | the root of this repository, branch `main`, created in December 2026 as a `git svn` mirror with the full history. Each commit keeps its `git-svn-id:` line with the SVN revision. | [#1](https://github.com/UnBBayes/unbbayes/issues/1) |
| The rest of `trunk`: 38 projects (plug-ins, modules, servers) | `modules/<svn-name>/`, with their history (2,368 commits), joined to `main` by a merge commit | [#140](https://github.com/UnBBayes/unbbayes/issues/140), [PR #144](https://github.com/UnBBayes/unbbayes/pull/144) (open) |
| 6 SVN branches and 25 tags | branches `svn-branches/<name>` and tags `svn/tags/<name>`, each attached to the trunk commit it was copied from | [#184](https://github.com/UnBBayes/unbbayes/issues/184), [PR #185](https://github.com/UnBBayes/unbbayes/pull/185) (open) |
| The wiki (16 pages) | `docs/wiki/`, updated for git and Maven, now part of this site | [#145](https://github.com/UnBBayes/unbbayes/issues/145), [#150](https://github.com/UnBBayes/unbbayes/issues/150) |
| Tickets, forums, news, release files | planned: open tickets as GitHub issues, archives in this site, files in GitHub Releases | [#187](https://github.com/UnBBayes/unbbayes/issues/187), [#188](https://github.com/UnBBayes/unbbayes/issues/188), [#189](https://github.com/UnBBayes/unbbayes/issues/189), [#190](https://github.com/UnBBayes/unbbayes/issues/190) |

### The SVN branches and tags

[PR #185](https://github.com/UnBBayes/unbbayes/pull/185) imports every SVN branch and tag and documents
the method in `docs/project/svn-history.md` (on that pull request's branch). In short:

- **Branches** are `svn-branches/<name>`, not `svn/branches/<name>`, because a branch called `svn` already
  exists (it points at the last core SVN commit), and Git cannot have both. They are
  `UnBBayesOntologyMaven` (567 commits), `UnBBayes_Improvements_July2012` (23), `UnBBayesPagedGUICPT`
  (10), `Bug171` (5), `loopyBP` (2) and `UnBBayesDAGGRE` (1).
- **Tags** are annotated tags `svn/tags/<name>`, with spaces replaced by `_`. Each tag's message gives
  the SVN path and revision it came from. The oldest is `svn/tags/V10` (March 2002), the newest
  `svn/tags/UnBBayes_PROWL2_StructuralReasoner_190912` (September 2019).
- Each branch and tag starts from the trunk commit at or before the revision it was copied from, so
  `git log` shows where it forked. A copy of a single module contains only that module, so its first
  commit can look like it deletes the others.
- Two database passwords in the MLN modules were replaced by `REDACTED` in every imported revision, of
  trunk and of the branches and tags.

To find the SVN revision of a commit, read its `git-svn-id:` line:

```sh
git log -1 --format=%B <commit> | grep git-svn-id
```
