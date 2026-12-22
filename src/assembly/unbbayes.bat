@echo off
rem Starts UnBBayes (Windows launcher; the POSIX equivalent is unbbayes.sh).
rem It can be started from any folder: %%~dp0 is the folder of this script, where the jar,
rem the plug-ins and config.cfg are (#34, #41). The working directory is not changed,
rem so relative file names given as arguments still refer to the folder the user is in.
rem That config.cfg is only read as defaults; settings are saved to %USERPROFILE%\.unbbayes\config.cfg (#45).
rem Environment variables:
rem   JAVA_HOME  if set, %JAVA_HOME%\bin\java.exe is used instead of java on the PATH.
rem   JAVA_OPTS  extra JVM options, e.g. set JAVA_OPTS=-Xmx4G. They come after the
rem              defaults below, so they can override them.
rem It starts the jar with java -jar, so the manifest's Add-Exports opens
rem java.desktop/com.apple.eawt.event (trackpad pinch zoom on macOS, #80).
rem If you start the main class with -cp instead, add
rem   --add-exports java.desktop/com.apple.eawt.event=ALL-UNNAMED
setlocal
rem Find the jar: unbbayes-<version>.jar (Maven) or unbbayes.jar (releases, see README.txt)
set "UNBBAYES_JAR="
for %%J in ("%~dp0unbbayes-*.jar" "%~dp0unbbayes.jar") do set "UNBBAYES_JAR=%%~fJ"
if not defined UNBBAYES_JAR (
  echo unbbayes.bat: no unbbayes.jar or unbbayes-^<version^>.jar found in %~dp0 1>&2
  exit /b 1
)
set "JAVA_CMD=java"
if defined JAVA_HOME set "JAVA_CMD=%JAVA_HOME%\bin\java.exe"
rem Logging (#1735): log4j2.xml next to this script sets what is logged and where. Delete it, or point
rem -Dlog4j2.configurationFile (in JAVA_OPTS, which comes later) at another file, to change it.
set "LOG_CONFIG="
if exist "%~dp0log4j2.xml" set "LOG_CONFIG=-Dlog4j2.configurationFile=%~dp0log4j2.xml"
rem "%~dp0." avoids a trailing backslash right before the closing quote.
rem JAVA_OPTS is deliberately unquoted so that it can hold several options.
"%JAVA_CMD%" -Xms128M -Xmx1024M -Djavax.xml.transform.TransformerFactory=unbbayes.util.XalanIndentNumberBugFixer "-Dunbbayes.home=%~dp0." %LOG_CONFIG% %JAVA_OPTS% -jar "%UNBBAYES_JAR%" %*

