#!/usr/bin/env bash
# Is this run a Plug-ins team tag run (plugins-v*)? (#2062)
#
#   tools/release/central/plugins-tag.sh      # exit 0 on a plugins-v* tag run, else 1
#
# dry-run-plugins.sh asks it when a listed plug-in pins a released core it cannot resolve yet (Core 4.50.0's
# Central upload is held to 2027-01-01 UTC, #1038, and Monte Carlo pins 4.50.0 for PluginTexts, #552). Only a
# plugins-v* tag publishes the plug-ins (maven-central-plugins.yml), so only there is an unresolvable core a
# hard error; a push, a pull request or another team's tag skips that plug-in with a ::warning::, as
# learning-core-gate.sh --learning-tag does for Learning (#2647).
# The tag comes from GITHUB_REF (refs/tags/<tag>) or from GITHUB_REF_TYPE=tag with GITHUB_REF_NAME; a branch
# that happens to be named plugins-v... is not a tag.
set -euo pipefail

tag=
if [[ "${GITHUB_REF:-}" == refs/tags/* ]]; then tag=${GITHUB_REF#refs/tags/}
elif [ "${GITHUB_REF_TYPE:-}" = tag ]; then tag=${GITHUB_REF_NAME:-}
fi
[[ "$tag" == plugins-v* ]]
