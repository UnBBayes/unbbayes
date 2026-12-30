#!/bin/sh
# Builds and runs the search for wrong answers (see README.md). Installs nothing, opens no window.
# Usage: tools/wrong-answers/run.sh [--jars core.jar:plugin.jar:...] [options of WrongAnswers]
#   --jars   tests these jars or class folders, for example of a release candidate, in place of this checkout.
#            They need the core and the plug-ins of MODULES below.
# MVN names another Maven command, JAVA_HOME another Java.
set -e
HERE="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$HERE/../.." && pwd)"
OUT="$ROOT/target/wrong-answers"
JAVAC="${JAVA_HOME:+$JAVA_HOME/bin/}javac"
JAVA="${JAVA_HOME:+$JAVA_HOME/bin/}java"
MODULES="unbbayes.simulation.montecarlo.sampling unbbayes.simulation.likelihoodweighting.inference unbbayes.simulation.sampling.GibbsSampling unbbayes.prs.bn.incrementalJT unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm unbbayes.prs.bn.inference.extension.NoisyMax unbbayes.prs.msbn unbbayes.prs.oobn unbbayes.learning unbbayes.prs.mebn unbbayes.prs.mebn.simulation.sampling.GibbsSampling unbbayes.prs.mebn.ssbn.noisymax unbbayes.prs.mebn.ssbn.ssmsbn unbbayes.datamining unbbayes.prs.sbn/plugin unbbayes.prs.prm"

JARS=""
if [ "$1" = "--jars" ]; then
  # also for an empty value: a script that passes an unset variable would test the checkout without noticing
  [ $# -ge 2 ] && [ -n "$2" ] || { echo "--jars needs a value" >&2; exit 2; }
  JARS="$2"
  shift 2
  (IFS=:; for each in $JARS; do [ -e "$each" ] || { echo "--jars: there is no $each" >&2; exit 2; }; done)
fi

mkdir -p "$OUT"
LIBRARIES="$OUT/libraries.txt"
if [ ! -f "$LIBRARIES" ] || [ "$ROOT/pom.xml" -nt "$LIBRARIES" ]; then
  (cd "$ROOT" && ${MVN:-mvn} -q dependency:build-classpath -Dmdep.outputFile="$LIBRARIES" >/dev/null)
fi

# MEBN's own libraries (its pom.xml) UnBMiner's layout library, SBN's two and PRM (RU)'s database ones, from the local Maven repository: the root's list
# doesn't have them
MEBN=""
for each in guess/powerloom/1.0 guess/stella/1.0 guess/iri/2.4 guess/jena/2.4 guess/protege/3.2 guess/protege-owl/3.2 \
    com/ibm/icu/icu4j/3.8 xerces/xercesImpl/2.8.1 com/fifesoft/rsyntaxtextarea/2.6.1 com/fifesoft/autocomplete/2.6.1 com/fifesoft/rstaui/2.6.0 \
    com/miglayout/miglayout-swing/5.3 com/miglayout/miglayout-core/5.3 \
    net/objecthunter/exp4j/0.4.8 org/apache/commons/commons-math3/3.6.1 \
    org/apache/ddlutils/ddlutils/1.0 org/apache/derby/derby/10.14.2.0 commons-collections/commons-collections/3.1 \
    commons-beanutils/commons-beanutils/1.7.0 commons-betwixt/commons-betwixt/0.8 commons-dbcp/commons-dbcp/1.2.1 commons-pool/commons-pool/1.2 \
    commons-lang/commons-lang/2.1 commons-logging/commons-logging/1.0.4 commons-digester/commons-digester/1.7 com/mysql/mysql-connector-j/26.10.0; do
  name=${each%/*}
  MEBN="$MEBN:${MAVEN_REPOSITORY:-$HOME/.m2/repository}/$each/${name##*/}-${each##*/}.jar"
done

# MEDG: only what the SSID generator needs; its file formats need libraries that aren't here, so javac takes these and what they use
MEDG="$ROOT/modules/unbbayes.prs.medg/src/main/java"

# compile <target folder> <class path> <source folder>...: its own folder each time, so that no old class stays
compile() {
  target="$1"; classpath="$2"; shift 2
  rm -rf "$target"
  mkdir -p "$target"
  find "$@" -name '*.java' > "$target.files"
  "$JAVAC" -proc:none -nowarn -encoding UTF-8 -d "$target" -sourcepath "$MEDG" -cp "$classpath" "@$target.files" 2>"$target.log" || { cat "$target.log" >&2; exit 1; }
}

if [ -z "$JARS" ]; then
  compile "$OUT/core" "$(cat "$LIBRARIES")" "$ROOT/src/main/java"
  cp -R "$ROOT/src/main/resources/." "$OUT/core"
  SOURCES=""
  for module in $MODULES; do
    SOURCES="$SOURCES modules/$module/src/main/java"
  done
  for each in prs/medg/MultiEntityDecisionNode prs/medg/MultiEntityUtilityNode prs/medg/ssid/SSIDGeneratorBuilder; do
    SOURCES="$SOURCES modules/unbbayes.prs.medg/src/main/java/unbbayes/$each.java"
  done
  # PRM (RU): what reads the database and compiles; its windows need a library that isn't here
  for each in controller model util view/resources; do
    SOURCES="$SOURCES modules/unbbayes.prs.prm.ru/src/main/java/unbbayes/prm/$each"
  done
  cd "$ROOT"
  # shellcheck disable=SC2086 # the names of the modules have no spaces
  compile "$OUT/plugins" "$OUT/core:$(cat "$LIBRARIES")$MEBN" $SOURCES
  JARS="$OUT/core:$OUT/plugins"
  echo "tested: this checkout, commit $(git -C "$ROOT" rev-parse --short=10 HEAD), $(git -C "$ROOT" status --porcelain -- src modules | wc -l | tr -d ' ') changed files"
else
  echo "tested: $JARS"
fi
compile "$OUT/tool" "$JARS:$(cat "$LIBRARIES")$MEBN" "$HERE"
exec "$JAVA" -Djava.awt.headless=true -Xmx3g -cp "$OUT/tool:$JARS:$(cat "$LIBRARIES")$MEBN" WrongAnswers "$@"
