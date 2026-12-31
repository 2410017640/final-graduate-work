@echo off
setlocal
if "%SERVER_PORT%"=="" set SERVER_PORT=8081
set SCRIPT_DIR=%~dp0
set JAR=%SCRIPT_DIR%..\smart-rent-server\target\smart-rent-server-1.0.0.jar

if not exist "%JAR%" (
  echo [run-server] JAR not found. Run build.bat first.
  exit /b 1
)

java -Dserver.port=%SERVER_PORT% -jar "%JAR%"
endlocal
