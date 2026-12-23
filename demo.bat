@echo off
setlocal
cd /d "%~dp0"
if not exist "out\com\mindmatrix\surge\Main.class" call build.bat
if errorlevel 1 exit /b 1
(echo 8& echo 0) | java -cp out com.mindmatrix.surge.Main
