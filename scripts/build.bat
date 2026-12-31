@echo off
setlocal
set SCRIPT_DIR=%~dp0
set ROOT=%SCRIPT_DIR%..

echo [build] Building backend ...
pushd "%ROOT%\smart-rent-server"
call mvn -q -DskipTests clean package
if errorlevel 1 goto :error
popd

echo [build] Building frontend ...
pushd "%ROOT%\smart-rent-frontend"
call npm install
call npm run build
if errorlevel 1 goto :error
popd

echo [build] Done.
goto :eof

:error
popd
echo [build] Build failed.
exit /b 1
