@echo off
rem Starts the site and opens it in the browser. To stop it, press Ctrl+C or close this window.
rem Options are passed on, for example to let phones on the same Wi-Fi in:
rem     .\run.bat --server.address=0.0.0.0
setlocal
cd /d "%~dp0"

where java >nul 2>nul
if errorlevel 1 (
    echo This needs Java 21 or newer. You can get it from https://adoptium.net
    pause
    exit /b 1
)
if not exist target\sikku.jar call "%~dp0build.bat"
if errorlevel 1 exit /b 1

rem Open the browser once the site answers.
start "" /b cmd /q /c "for /l %%i in (1,1,60) do curl -s -o nul http://localhost:8080/ && start http://localhost:8080/ && exit || ping -n 2 127.0.0.1 >nul"

rem Java makes a small file in this folder when it starts. In some user folders Windows does not let it.
java -Djdk.net.unixdomain.tmpdir="%SystemRoot%\Temp" -jar target\sikku.jar %*
pause
