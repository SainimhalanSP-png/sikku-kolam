@echo off
rem Runs all the tests and then builds target\sikku.jar, which run.bat starts.
setlocal
cd /d "%~dp0"

rem A file that is in use can't get a new name, not even its own.
if exist target\sikku.jar ren target\sikku.jar sikku.jar 2>nul || (
    echo target\sikku.jar is in use. If the site is running, close its window first. Then start build.bat again.
    pause
    exit /b 1
)

rem Use Maven from the path, or one that another project has already fetched.
set "MVN="
for /f "delims=" %%m in ('where mvn.cmd 2^>nul') do if not defined MVN set "MVN=%%m"
if not defined MVN for /f "delims=" %%m in ('dir /s /b "%USERPROFILE%\.m2\wrapper\dists\mvn.cmd" 2^>nul') do set "MVN=%%m"
if not defined MVN (
    echo Maven was not found. Install it from https://maven.apache.org, or open this folder in IntelliJ IDEA,
    echo which brings its own, and run "package" there.
    pause
    exit /b 1
)
call "%MVN%" package
if errorlevel 1 (
    pause
    exit /b 1
)
