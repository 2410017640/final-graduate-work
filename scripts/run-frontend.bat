@echo off
setlocal
set SCRIPT_DIR=%~dp0
pushd "%SCRIPT_DIR%..\smart-rent-frontend"
call npm install
call npm run dev
popd
endlocal
