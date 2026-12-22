#!/bin/sh
# Starts UnBBayes (POSIX shell launcher; the Windows equivalent is unbbayes.bat).
#
# It can be run from any folder, directly or through a symbolic link: it finds the
# UnBBayes jar in its own folder and passes that folder to UnBBayes as unbbayes.home,
# so the plug-ins (e.g. the NET and XMLBIF formats) and config.cfg are found there (#34, #41).
# That config.cfg is only read as defaults; settings are saved to ~/.unbbayes/config.cfg (#45).
# The working directory is not changed, so relative file names given as arguments
# (e.g. "unbbayes.sh -n mynet.net") still refer to the folder the user is in.
#
# Environment variables:
#   JAVA_HOME  if set, $JAVA_HOME/bin/java is used instead of the java on the PATH.
#   JAVA_OPTS  extra JVM options, e.g. JAVA_OPTS="-Xmx4G". They come after the
#              defaults below, so they can override them.
#
# It starts the jar with java -jar, so the manifest's Add-Exports opens
# java.desktop/com.apple.eawt.event, which trackpad pinch zoom needs on macOS (#80).
# If you start the main class with -cp instead, add
#   --add-exports java.desktop/com.apple.eawt.event=ALL-UNNAMED

# Resolve the folder of this script, following symbolic links (readlink without -f is POSIX enough)
script="$0"
while [ -h "$script" ]; do
	link=$(readlink "$script")
	case "$link" in
		/*) script="$link" ;;
		*) script="$(dirname "$script")/$link" ;;
	esac
done
UNBBAYES_HOME=$(cd "$(dirname "$script")" && pwd -P) || exit 1

# Find the application jar: unbbayes.jar (the name used in releases, see README.txt)
# or unbbayes-<version>.jar (the name Maven gives it), ignoring source/javadoc jars
jar=""
for candidate in "$UNBBAYES_HOME"/unbbayes-*.jar "$UNBBAYES_HOME"/unbbayes.jar; do
	case "$candidate" in
		*-sources.jar|*-javadoc.jar|*-tests.jar) continue ;;
	esac
	[ -f "$candidate" ] && jar="$candidate"
done
if [ -z "$jar" ]; then
	echo "unbbayes.sh: no unbbayes.jar or unbbayes-<version>.jar found in $UNBBAYES_HOME" >&2
	exit 1
fi

if [ -n "$JAVA_HOME" ]; then
	java_cmd="$JAVA_HOME/bin/java"
else
	java_cmd="java"
fi

# Logging (#1735): log4j2.xml next to this script sets what is logged and where. Delete it, or point
# -Dlog4j2.configurationFile (in JAVA_OPTS, which comes later) at another file, to change it.
log_config=""
if [ -f "$UNBBAYES_HOME/log4j2.xml" ]; then
	log_config="-Dlog4j2.configurationFile=$UNBBAYES_HOME/log4j2.xml"
fi

# JAVA_OPTS is deliberately unquoted so that it can hold several options
# shellcheck disable=SC2086
exec "$java_cmd" -Xms128M -Xmx1024M \
	-Djavax.xml.transform.TransformerFactory=unbbayes.util.XalanIndentNumberBugFixer \
	"-Dunbbayes.home=$UNBBAYES_HOME" \
	$log_config \
	$JAVA_OPTS \
	-jar "$jar" "$@"
