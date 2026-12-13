#!/usr/bin/env bash
# Installs the core and the MCP module that web/server is built against, into the local Maven repository.
#
# The versions are the ones web/server/pom.xml names (unbbayes.version, unbbayes.mcp.version):
#   - a -SNAPSHOT (main), or the version this checkout itself is (a core or MCP release branch before its
#     tag exists): built from this checkout;
#   - any other release (a web release branch, versioning.md section 8): built from its release tag,
#     v<core> and mcp-v<mcp>, because those releases are on GitHub, not on Maven Central.
# If web/pins.env exists (release branches), it pins each tag to its commit (CORE_SHA, MCP_SHA), because a
# tag can move; the build fails if a tag points elsewhere. web/Dockerfile carries the same values and
# this script fails if they differ.
# Set INSTALL_PINNED_DRY_RUN=1 to print where each comes from and stop (tools/release/web/test-install-pinned.sh).
# Usage: tools/release/web/install-pinned.sh
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/../../.."
pom=${WEB_POM:-web/server/pom.xml}

# xml <file> <what>: "prop:<name>" reads <properties>/<name>; "version" the project's own <version>
# (only those elements: not a dependency's version, not a comment's text)
xml() {
  python3 - "$1" "$2" <<'PYEOF'
import sys, xml.etree.ElementTree as ET
root = ET.parse(sys.argv[1]).getroot()
ns = root.tag[:root.tag.index('}') + 1] if root.tag.startswith('{') else ''
what = sys.argv[2]
if what == 'version':
    e = root.find(ns + 'version')
else:
    props = root.find(ns + 'properties')
    e = props.find(ns + what.split(':', 1)[1]) if props is not None else None
print(e.text.strip() if e is not None and e.text else '')
PYEOF
}

core=$(xml "$pom" prop:unbbayes.version); mcp=$(xml "$pom" prop:unbbayes.mcp.version)
[ -n "$core" ] && [ -n "$mcp" ] || { echo "::error::no unbbayes.version / unbbayes.mcp.version in $pom" >&2; exit 1; }
own_core=$(xml "${OWN_CORE_POM:-pom.xml}" version); own_mcp=$(xml "${OWN_MCP_POM:-mcp/pom.xml}" version)
[ -f web/pins.env ] && . web/pins.env

# the same pins in the Dockerfile as in pins.env
if [ -f web/pins.env ]; then
  for k in CORE_SHA MCP_SHA; do
    d=$(sed -n "s/^ARG $k=//p" web/Dockerfile | head -n 1)
    [ "$d" = "${!k}" ] || { echo "::error::web/Dockerfile $k ($d) differs from web/pins.env (${!k})" >&2; exit 1; }
  done
fi

# decide <pinned> <this checkout's own version>: build from the checkout when it IS the pinned version
# (or a -SNAPSHOT), otherwise from the release tag
decide() { if [ "$1" = "$2" ] || [[ "$1" == *-SNAPSHOT ]]; then echo checkout; else echo tag; fi; }
core_from=$(decide "$core" "$own_core"); mcp_from=$(decide "$mcp" "$own_mcp")
echo "core $core: from the $core_from; MCP $mcp: from the $mcp_from"
# The MCP module built from this checkout pins its own core (mcp/pom.xml): that one must be installed too
# (release/mcp-1.0.0 pins 4.48.85 while main is 4.49.0-SNAPSHOT). A module built from its tag brings its pin
# in its own pom, installed below after the fetch.
mcp_core=""; mcp_core_from=""
if [ "$mcp_from" = checkout ]; then
  mcp_core=$(xml "${OWN_MCP_POM:-mcp/pom.xml}" prop:unbbayes.version)
  if [ -n "$mcp_core" ] && [ "$mcp_core" != "$core" ]; then
    mcp_core_from=$(decide "$mcp_core" "$own_core")
    echo "MCP's own core $mcp_core: from the $mcp_core_from"
  fi
fi
[ "${INSTALL_PINNED_DRY_RUN:-}" = 1 ] && exit 0

# fetch <tag> <sha-or-empty> <dir>: a checkout of the tag, verified against its pinned commit
fetch() {
  local tag=$1 sha=$2 dir=$3
  rm -rf "$dir"; mkdir -p "$(dirname "$dir")"
  git clone --quiet --depth 1 --branch "$tag" https://github.com/UnBBayes/unbbayes.git "$dir"
  local got; got=$(git -C "$dir" rev-parse HEAD)
  if [ -n "$sha" ] && [ "$got" != "$sha" ]; then
    echo "::error::$tag is $got but web/pins.env pins $sha" >&2; exit 1
  fi
  echo "$tag at $got"
}

install_core() { # <version> <expected sha or empty> <from>
  if [ "$3" = checkout ]; then mvn -B -q -DskipTests install
  else fetch "v$1" "$2" ".pinned/core-$1"; mvn -B -q -DskipTests install -f ".pinned/core-$1/pom.xml"; fi
}
install_core "$core" "${CORE_SHA:-}" "$core_from"
[ -z "$mcp_core_from" ] || install_core "$mcp_core" "" "$mcp_core_from"
if [ "$mcp_from" = checkout ]; then
  mvn -B -q -DskipTests install -f mcp/pom.xml
else
  fetch "mcp-v$mcp" "${MCP_SHA:-}" .pinned/mcp
  # the released module names the core it was built on: that one must be installed too
  tag_core=$(xml .pinned/mcp/mcp/pom.xml prop:unbbayes.version)
  if [ -n "$tag_core" ] && [ "$tag_core" != "$core" ]; then
    echo "mcp-v$mcp pins core $tag_core, web pins $core: installing $tag_core too"
    install_core "$tag_core" "" "$(decide "$tag_core" "$own_core")"
  fi
  mvn -B -q -DskipTests install -f .pinned/mcp/mcp/pom.xml
fi
