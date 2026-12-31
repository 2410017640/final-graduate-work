@echo off
setlocal

if "%DB_USER%"=="" set DB_USER=root
if "%DB_PASSWORD%"=="" set DB_PASSWORD=123456
if "%DB_NAME%"=="" set DB_NAME=smart_rent

set SCRIPT_DIR=%~dp0
set SQL_DIR=%SCRIPT_DIR%..\smart-rent-server\sql

echo [init-db] Creating database %DB_NAME% ...
mysql -u%DB_USER% -p%DB_PASSWORD% -e "CREATE DATABASE IF NOT EXISTS %DB_NAME% DEFAULT CHARSET utf8mb4;"

echo [init-db] Running 01_init.sql ...
mysql -u%DB_USER% -p%DB_PASSWORD% %DB_NAME% < "%SQL_DIR%\01_init.sql"
echo [init-db] Running 02_house.sql ...
mysql -u%DB_USER% -p%DB_PASSWORD% %DB_NAME% < "%SQL_DIR%\02_house.sql"
echo [init-db] Running 03_tag.sql ...
mysql -u%DB_USER% -p%DB_PASSWORD% %DB_NAME% < "%SQL_DIR%\03_tag.sql"
echo [init-db] Running 04_knowledge.sql ...
mysql -u%DB_USER% -p%DB_PASSWORD% %DB_NAME% < "%SQL_DIR%\04_knowledge.sql"
echo [init-db] Running 05_question.sql ...
mysql -u%DB_USER% -p%DB_PASSWORD% %DB_NAME% < "%SQL_DIR%\05_question.sql"
echo [init-db] Running 06_appointment.sql ...
mysql -u%DB_USER% -p%DB_PASSWORD% %DB_NAME% < "%SQL_DIR%\06_appointment.sql"

echo [init-db] Done.
endlocal
