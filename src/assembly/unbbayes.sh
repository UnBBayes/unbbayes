#!/bin/sh
# Start UnBBayes with java -jar: the jar manifest's Add-Exports then opens
# java.desktop/com.apple.eawt.event, which trackpad pinch zoom needs on macOS (#80).
# If you start the main class with -cp instead, add
#   --add-exports java.desktop/com.apple.eawt.event=ALL-UNNAMED
java -jar -Xms128M -Xmx1024M -Djavax.xml.transform.TransformerFactory=unbbayes.util.XalanIndentNumberBugFixer unbbayes-4.22.19-SNAPSHOT.jar

