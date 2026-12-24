#!/usr/bin/env bash
# Decides what a failed build of the MCP server means in its Maven Central dry run (#1008).
#
#   tools/release/central/mcp-core-gate.sh LOG PINNED_CORE DRY_RUN_CORE
#
# LOG is Maven's output, PINNED_CORE the core that mcp/pom.xml names, and DRY_RUN_CORE the released core from Central
# that the dry run builds on instead. A server on main may use code of a core that isn't released yet, so it can't
# compile on an older one: that is no fault of the publication.
#
#   exit 3   it doesn't compile on DRY_RUN_CORE, and that isn't the core it names: skip the bundle, with a warning
#   exit 1   anything else: the dry run fails
set -euo pipefail

log=${1:?usage: mcp-core-gate.sh LOG PINNED_CORE DRY_RUN_CORE}
pinned=${2:?no pinned core}
core=${3:?no dry-run core}

if grep -q 'COMPILATION ERROR' "$log" && [ "$pinned" != "$core" ]; then
  echo "::warning::MCP bundle not built: the server names core $pinned and doesn't compile on core $core, the one this dry run takes from Central. Its Central release waits for a core that has what it uses."
  exit 3
fi
echo "::error::the MCP bundle's build failed on core $core (mcp/pom.xml names core $pinned)"
exit 1
