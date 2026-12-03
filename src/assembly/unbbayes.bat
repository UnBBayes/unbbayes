@rem Start UnBBayes with java -jar: the jar manifest's Add-Exports then opens
@rem java.desktop/com.apple.eawt.event (trackpad pinch zoom on macOS, #80).
@rem If you start the main class with -cp instead, add
@rem   --add-exports java.desktop/com.apple.eawt.event=ALL-UNNAMED
java -jar -Xms128M -Xmx1024M -Djavax.xml.transform.TransformerFactory=unbbayes.util.XalanIndentNumberBugFixer unbbayes-4.22.19-SNAPSHOT.jar

