::@echo off
set argPath=%1
setlocal enableDelayedExpansion
for /R br\ %%A in (*.pom) do (
  mvn deploy:deploy-file -Durl=%argPath% -DrepositoryId=dice-repo -Dpackaging=jar -DcreateChecksum=true -Dfile="%%~pnA.jar" -DpomFile="%%A"
)