#!/usr/bin/env bash
# Prints the project version of a pom.xml (default: ./pom.xml) without starting Maven (#1639).
# With a second argument, prints that property of <properties> instead (the MCP module's `unbbayes.version`).
#
# The publish workflow used `mvn -q help:evaluate -Dexpression=project.version -DforceStdout`, which has to
# download the help plugin first. On a runner with an empty Maven cache and Central throttling it hung about
# 8 minutes and failed with no output (-q hid the cause; run 49090159420). The version is a literal in the
# core's pom.xml, so it is read from the XML: the project's own <version>, else the <parent>'s.
# Exit 1 with a message on stderr if the file has neither, or the version is a ${property}.
set -euo pipefail
pom="${1:-pom.xml}"
prop="${2:-}"
python3 - "$pom" "$prop" <<'PY'
import sys
import xml.etree.ElementTree as ET

def local(tag):
    return tag.rsplit('}', 1)[-1]

def child_text(parent, name):
    for child in parent:
        if local(child.tag) == name and child.text and child.text.strip():
            return child.text.strip()
    return None

try:
    root = ET.parse(sys.argv[1]).getroot()
except (OSError, ET.ParseError) as e:
    sys.exit("pom-version: cannot read %s: %s" % (sys.argv[1], e))
if sys.argv[2]:
    version = None
    for child in root:
        if local(child.tag) == 'properties':
            version = child_text(child, sys.argv[2])
    if version is None or '${' in version:
        sys.exit("pom-version: no literal property %s in %s (got %r)" % (sys.argv[2], sys.argv[1], version))
    print(version)
    sys.exit(0)
version = child_text(root, 'version')
if version is None:
    for child in root:
        if local(child.tag) == 'parent':
            version = child_text(child, 'version')
if version is None or '${' in version:
    sys.exit("pom-version: no literal <version> in %s (got %r)" % (sys.argv[1], version))
print(version)
PY
