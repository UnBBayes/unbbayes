#!/usr/bin/env bash
# Checks a POM as Central users will get it (#1482): the .pom inside a bundle, not the module's pom.xml.
#
#   tools/release/central/check-published-pom.sh <published.pom> <core-version>     (needs only python3)
#
# A published POM must name no SNAPSHOT anywhere and no test-scope dependency (Central users never run the
# plug-in's tests, and the core's tests jar the page tests use is a SNAPSHOT that is not on Central), and it
# must depend once on the released core org.unbbayes:unbbayes:<core-version>, written as a literal.
# Exit 0 if it passes; otherwise exit 1 with an ::error:: line saying why.
set -euo pipefail
test $# -eq 2 || { echo "usage: $0 <published.pom> <core-version>" >&2; exit 2; }
python3 - "$1" "$2" <<'PY'
import sys
import xml.etree.ElementTree as ET

path, core = sys.argv[1], sys.argv[2]
try:
    text = open(path, encoding='utf-8').read()
    root = ET.fromstring(text)
except (OSError, ET.ParseError) as e:
    sys.exit('::error::cannot read the published POM %s: %s' % (path, e))
if 'SNAPSHOT' in text:
    sys.exit('::error::the published POM %s names a SNAPSHOT' % path)
ns = root.tag[:root.tag.index('}') + 1] if root.tag.startswith('{') else ''

def get(dep, name):
    return (dep.findtext(ns + name) or '').strip()

# only the project's own dependencies: a <dependencyManagement> entry is not a dependency
deps = root.findall('%sdependencies/%sdependency' % (ns, ns))
tests = [get(d, 'artifactId') for d in deps if get(d, 'scope') == 'test']
if tests:
    sys.exit('::error::the published POM %s has test-scope dependencies: %s' % (path, ', '.join(tests)))
cores = [get(d, 'version') for d in deps
         if get(d, 'groupId') == 'org.unbbayes' and get(d, 'artifactId') == 'unbbayes']
if cores != [core]:
    sys.exit('::error::the published POM %s should depend on core %s once, found %r' % (path, core, cores))
PY
