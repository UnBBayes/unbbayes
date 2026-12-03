# Modules imported from SVN

Everything in SourceForge SVN `trunk` except `trunk/UnBBayes` (the core, which is the root of this
repository) was imported here with its full history (issue #140). Each folder keeps its SVN name, and
each imported commit keeps its `git-svn-id` line, so `git log -- modules/<name>` shows that project's
SVN history.

SVN on SourceForge remains the canonical repository until the maintainers decide otherwise. Commits
made in SVN after r4715 are not here yet.

Two database passwords (MLN modules) were replaced by `REDACTED` in every imported revision.

## Build status (r4715)

Checked on macOS with Temurin 21 and Maven, after `mvn -DskipTests install` of the core at the
repository root (version 4.22.19-SNAPSHOT), with `mvn -DskipTests package -f modules/<name>/pom.xml`.

| Module | Builds | Why not |
|---|---|---|
| unbbayes.learning | yes | |
| unbbayes.metaphor.afin | yes | |
| unbbayes.prs.bn.incrementalJT | yes | |
| unbbayes.prs.bn.inference.extension.NoisyMax | yes | |
| unbbayes.prs.mebn | yes | |
| unbbayes.prs.msbn | yes | |
| unbbayes.server.springframework.boot | yes | |
| unbbayes.simulation.montecarlo.sampling | yes | |
| unbbayes.metaphor | no | compilation error |
| unbbayes.prs.prm | no | compilation error |
| unbbayes.sample.helloworld | no | pom.xml does not parse |
| unbbayes.prs.mebn.softprwol | no | a Maven plug-in could not be downloaded |
| UnBBayes Server, UnBBayesServerEJBProject, unbbayes.prs.mln.old | no | no pom.xml (2003 / 2012 projects) |
| all others (24) | no | dependencies not found: older core versions (e.g. 4.21.x, 4.13.5, 4.0.0), sibling modules that must be installed first (e.g. unbbayes.prs.mebn), or third-party artifacts not in Maven Central |

Many of the dependency failures should go away once modules are built in order and point at the
current core; that is the aggregator-build follow-up.

## Follow-ups

- SVN `branches/` (6) and `tags/` (25).
- An aggregator Maven build for the maintained modules, and CI for them.
- Keeping GitHub in sync with SVN while SVN stays canonical.
- The plug-in backlog (PLUG-01…27) can now be fixed here.
