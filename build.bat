@echo off
setlocal
cd /d "%~dp0"
if exist out rmdir /s /q out
mkdir out
javac -encoding UTF-8 -d out -sourcepath src src\com\mindmatrix\surge\Main.java
if errorlevel 1 (
    echo.
    echo Build FAILED. Make sure JDK 17 or newer is on PATH ^(javac -version^).
    exit /b 1
)
echo Build successful. Classes written to out\
