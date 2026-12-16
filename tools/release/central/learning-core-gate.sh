#!/usr/bin/env bash
# Is the core that Learning pins able to build Learning? (#1088, Uber TL ruling on #2196)
#
#   tools/release/central/learning-core-gate.sh CORE_JAR
#
# Learning 1.16.0's engine implements unbbayes.actions.DataLearner, which is in main's core (#2152) but in no
# released core before 4.50.0. Learning builds on main's core, and its release build (-P release) on the
# pinned unbbayes.core.release, so until the pin moves to a core with DataLearner a release build cannot compile.
# This looks for the class in the pinned core's jar, not at a version number, so it stops skipping by itself
# once the pin moves.
#
# Exit 0: the jar has the class; build as usual.
# Exit 3: the jar lacks it and this is not a tag run (push or pull request): prints a ::warning:: and the
#         caller skips the Learning dry run, so main and PRs are not red for a known, recorded release block.
# Exit 1: the jar lacks it on a tag run (GITHUB_REF_TYPE=tag or GITHUB_REF=refs/tags/...), or the jar is
#         unreadable: a release must fail hard.
set -euo pipefail
jar=${1:?usage: learning-core-gate.sh CORE_JAR}
class=unbbayes/actions/DataLearner.class
test -f "$jar" || { echo "::error::no core jar at $jar"; exit 1; }
if ! names=$(python3 -I -c 'import sys, zipfile; print("\n".join(zipfile.ZipFile(sys.argv[1]).namelist()))' "$jar" 2>/dev/null); then
  echo "::error::$jar is not a readable jar"; exit 1
fi
if grep -qxF "$class" <<<"$names"; then
  echo "the pinned core has unbbayes.actions.DataLearner"; exit 0
fi
if [ "${GITHUB_REF_TYPE:-}" = tag ] || [[ "${GITHUB_REF:-}" == refs/tags/* ]]; then
  echo "::error::the pinned core ($(basename "$jar")) has no unbbayes.actions.DataLearner: Learning cannot be released on it (#1088, learning-1.16.0 needs Core 4.50.0)"
  exit 1
fi
echo "::warning::Learning release blocked on a Core release with DataLearner (4.50.0); see #1088 / learning-1.16.0"
exit 3
