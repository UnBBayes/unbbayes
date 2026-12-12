#!/usr/bin/env bash
# Checks install-pinned.sh's decision (checkout or tag) for the cases that matter, without building anything.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/../../.."
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
pom() { # <file> <own version> <core pin> <mcp pin>
  cat > "$1" <<EOF
<project xmlns="http://maven.apache.org/POM/4.0.0"><modelVersion>4.0.0</modelVersion>
<artifactId>x</artifactId><version>$2</version>
<!-- <unbbayes.version>9.9.9</unbbayes.version> -->
<properties><unbbayes.version>$3</unbbayes.version><unbbayes.mcp.version>$4</unbbayes.mcp.version></properties>
<dependencies><dependency><artifactId>d</artifactId><version>7.7.7</version></dependency></dependencies></project>
EOF
}
fail=0
check() { # <name> <web core pin> <web mcp pin> <own core> <own mcp> <expected output> [the core mcp/pom.xml pins]
  pom "$tmp/web.xml" 1.0.0-rc2 "$2" "$3"; pom "$tmp/core.xml" "$4" x x; pom "$tmp/mcp.xml" "$5" "${7:-$2}" x
  got=$(WEB_POM="$tmp/web.xml" OWN_CORE_POM="$tmp/core.xml" OWN_MCP_POM="$tmp/mcp.xml" INSTALL_PINNED_DRY_RUN=1 tools/release/web/install-pinned.sh)
  if [ "$got" = "$6" ]; then echo "ok   $1"; else echo "FAIL $1: got '$got', want '$6'"; fail=1; fi
}
check "main: snapshots build from the checkout"      4.49.0-SNAPSHOT 0.2.0-SNAPSHOT 4.49.0-SNAPSHOT 0.2.0-SNAPSHOT "core 4.49.0-SNAPSHOT: from the checkout; MCP 0.2.0-SNAPSHOT: from the checkout"
check "web release branch: both from their tags"     4.48.85 1.0.0 4.49.0-SNAPSHOT 0.2.0-SNAPSHOT "core 4.48.85: from the tag; MCP 1.0.0: from the tag"
check "mcp release branch: mcp is its own version"   4.48.85 1.0.0 4.49.0-SNAPSHOT 1.0.0 "core 4.48.85: from the tag; MCP 1.0.0: from the checkout"
check "core release branch: core is its own version" 4.48.85 1.0.0 4.48.85 0.2.0-SNAPSHOT "core 4.48.85: from the checkout; MCP 1.0.0: from the tag"
check "mcp release branch: mcp pins an older core than main" 4.49.0-SNAPSHOT 1.0.0 4.49.0-SNAPSHOT 1.0.0 "$(printf 'core 4.49.0-SNAPSHOT: from the checkout; MCP 1.0.0: from the checkout\nMCP'"'"'s own core 4.48.85: from the tag')" 4.48.85
check "mcp pins the same core as web: nothing extra" 4.48.85 1.0.0 4.49.0-SNAPSHOT 1.0.0 "core 4.48.85: from the tag; MCP 1.0.0: from the checkout" 4.48.85
exit $fail
