@echo off
rem Starts the UnBBayes MCP server on Windows (issue #679); see unbbayes-mcp for the details.
rem Java is looked for in UNBBAYES_JAVA, then runtime\bin\java.exe next to this script (the runtime
rem bundled in the release zips that carry their own Java, issue #739), then JAVA_HOME, then the PATH. It must be 17 or later;
rem an older one stops with "UnsupportedClassVersionError" on stderr.
rem stdout is the MCP protocol stream: this script writes only to stderr.
setlocal
set "DIR=%~dp0"
set "JAR=%DIR%unbbayes-mcp.jar"
set "JAVA="
if defined UNBBAYES_JAVA (
	set "JAVA=%UNBBAYES_JAVA%"
) else if exist "%DIR%runtime\bin\java.exe" (
	set "JAVA=%DIR%runtime\bin\java.exe"
) else if defined JAVA_HOME (
	if exist "%JAVA_HOME%\bin\java.exe" set "JAVA=%JAVA_HOME%\bin\java.exe"
)
if not defined JAVA (
	for /f "delims=" %%J in ('where java 2^>nul') do if not defined JAVA set "JAVA=%%J"
)
if not defined JAVA (
	echo unbbayes-mcp: no Java found. Install Java 17 or later ^(for example Temurin, https://adoptium.net^), or set UNBBAYES_JAVA to the path of java.exe. 1>&2
	exit /b 1
)
if defined JAVA_TOOL_OPTIONS (
	"%JAVA%" -version >nul 2>nul
	if errorlevel 1 (
		echo unbbayes-mcp: Java does not start with JAVA_TOOL_OPTIONS set ^(a Java agent?^). Unset it for this program, or set UNBBAYES_JAVA to a full JDK that accepts it. 1>&2
		exit /b 1
	)
)
set "EXTRA="
if /i "%UNBBAYES_MCP_READ_ONLY%"=="true" set "EXTRA=--read-only"
"%JAVA%" -Djava.awt.headless=true -jar "%JAR%" %* %EXTRA%
exit /b %ERRORLEVEL%
