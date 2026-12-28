#!/usr/bin/env bash
# Is the core that Learning pins able to build Learning? (#1088, Uber TL ruling on #2196)
#
#   tools/release/central/learning-core-gate.sh CORE_JAR
#   tools/release/central/learning-core-gate.sh --learning-tag      # exit 0 on a learning-v* tag run, else 1
#   tools/release/central/learning-core-gate.sh --pin VERSION       # exit 0 if a release can build on that core
#
# Learning 1.16.0's engine implements unbbayes.actions.DataLearner, which is in main's core (#2152) but in no
# released core before 4.50.0. Learning builds on main's core, and its release build (-P release) on the
# pinned unbbayes.core.release, so until the pin moves to a core with DataLearner a release build cannot compile.
# This looks for the class in the pinned core's jar, not at a version number, so it stops skipping by itself
# once the pin moves.
#
# Exit 0: the jar has the class; build as usual.
# Exit 3: the jar lacks it and this run does not ship Learning: a push, a pull request, or a tag of anything
#         but Learning (v*, web-v*, mcp-v*, research/*, ...; #2647). Prints a ::warning:: and the caller skips
#         the Learning dry run, so those runs are not red for a known, recorded release block.
# Exit 1: the jar lacks it on a Learning tag run (refs/tags/learning-v*), or the jar is unreadable: a Learning
#         release must fail hard. Only learning-v* tags publish Learning to Central (maven-central-learning.yml);
#         a core v* tag does not (maven-central.yml has no Learning bundle).
#
# --learning-tag answers only "is this a Learning tag run?" (exit 0 yes, 1 no), so dry-run-learning.sh applies
# the same rule to a pinned core it cannot resolve.
#
# --pin asks about the pinned version itself (#1438): a release builds on a released core. While main is on the way to a
# new major version, the pin is that core's SNAPSHOT, since no released core takes the plug-ins then. Exit 0: a released
# version. Exit 3: a SNAPSHOT, and this run doesn't ship Learning; the caller skips. Exit 1: a SNAPSHOT on a Learning tag,
# or no version. The pin alone decides, so the dry run is back as soon as it names a released core.
set -euo pipefail

# a tag run (GITHUB_REF=refs/tags/..., or GITHUB_REF_TYPE=tag with GITHUB_REF_NAME) whose tag is learning-v*
learning_tag() {
  local tag=
  if [[ "${GITHUB_REF:-}" == refs/tags/* ]]; then tag=${GITHUB_REF#refs/tags/}
  elif [ "${GITHUB_REF_TYPE:-}" = tag ]; then tag=${GITHUB_REF_NAME:-}
  fi
  [[ "$tag" == learning-v* ]]
}

if [ "${1:-}" = --learning-tag ]; then
  learning_tag
  exit
fi
if [ "${1:-}" = --pin ]; then
  case "${2:-}" in
    '') echo "::error::no unbbayes.core.release"; exit 1;;
    *-SNAPSHOT) ;;
    *) exit 0;;
  esac
  if learning_tag; then
    echo "::error::unbbayes.core.release is $2; a release builds on a released core"; exit 1
  fi
  echo "::warning::Learning dry run skipped: it pins core $2, and a release builds on a released core (#1438)"
  exit 3
fi
jar=${1:?usage: learning-core-gate.sh CORE_JAR | --learning-tag | --pin VERSION}
class=unbbayes/actions/DataLearner.class
test -f "$jar" || { echo "::error::no core jar at $jar"; exit 1; }
if ! names=$(python3 -I -c 'import sys, zipfile; print("\n".join(zipfile.ZipFile(sys.argv[1]).namelist()))' "$jar" 2>/dev/null); then
  echo "::error::$jar is not a readable jar"; exit 1
fi
if grep -qxF "$class" <<<"$names"; then
  echo "the pinned core has unbbayes.actions.DataLearner"; exit 0
fi
if learning_tag; then
  echo "::error::the pinned core ($(basename "$jar")) has no unbbayes.actions.DataLearner: Learning cannot be released on it (#1088, learning-1.16.0 needs Core 4.50.0)"
  exit 1
fi
echo "::warning::Learning release blocked on a Core release with DataLearner (4.50.0); see #1088 / learning-1.16.0"
exit 3
