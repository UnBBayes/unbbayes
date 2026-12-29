#!/usr/bin/env bash
# Is this run a Plug-ins team tag run (plugins-v*)? (#2062)
#
#   tools/release/central/plugins-tag.sh      # exit 0 on a plugins-v* tag run, else 1
#   tools/release/central/plugins-tag.sh --pin PLUGIN VERSION    # exit 0 if a release of PLUGIN can build on that core
#
# dry-run-plugins.sh asks it when a listed plug-in pins a released core it cannot resolve yet (Core 4.50.0's
# Central upload is held to 2027-01-01 UTC, #1038, and Monte Carlo pins 4.50.0 for PluginTexts, #552). Only a
# plugins-v* tag publishes the plug-ins (maven-central-plugins.yml), so only there is an unresolvable core a
# hard error; a push, a pull request or another team's tag skips that plug-in with a ::warning::, as
# learning-core-gate.sh --learning-tag does for Learning (#2647).
# The tag comes from GITHUB_REF (refs/tags/<tag>) or from GITHUB_REF_TYPE=tag with GITHUB_REF_NAME; a branch
# that happens to be named plugins-v... is not a tag.
#
# --pin (#1438): a release builds on a released core, but while main is on the way to a new major version the pin is that
# core's SNAPSHOT, since no released core takes the plug-ins then. Exit 0: a released version. Exit 3: a SNAPSHOT, and this
# is no plugins-v* tag; the caller skips the plug-in. Exit 1: a SNAPSHOT on a plugins-v* tag, or no version.
set -euo pipefail

tag=
if [[ "${GITHUB_REF:-}" == refs/tags/* ]]; then tag=${GITHUB_REF#refs/tags/}
elif [ "${GITHUB_REF_TYPE:-}" = tag ]; then tag=${GITHUB_REF_NAME:-}
fi
if [ "${1:-}" = --pin ]; then
  case "${3:-}" in
    '') echo "::error::${2:-} has no unbbayes.core.release"; exit 1;;
    *-SNAPSHOT) ;;
    *) exit 0;;
  esac
  if [[ "$tag" == plugins-v* ]]; then
    echo "::error::${2:-} pins unbbayes.core.release $3; a release builds on a released core"; exit 1
  fi
  echo "::warning::${2:-} dry run skipped: it pins core $3, and a release builds on a released core (#1438)"
  exit 3
fi
[[ "$tag" == plugins-v* ]]
