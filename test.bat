@echo off
setlocal
cd /d "%~dp0"
if exist out-test rmdir /s /q out-test
mkdir out-test
javac -encoding UTF-8 -d out-test -sourcepath "src;test" test\com\mindmatrix\surge\EngineSelfTest.java
if errorlevel 1 (
    echo.
    echo Test build FAILED. Make sure JDK 17 or newer is on PATH ^(javac -version^).
    exit /b 1
)
java -cp out-test com.mindmatrix.surge.EngineSelfTest
