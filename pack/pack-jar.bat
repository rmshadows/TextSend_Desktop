@echo off
REM fat JAR - target machine needs Java 17+
REM Usage: pack\pack-jar.bat
REM Output: dist\Textsend_<version>.jar
setlocal EnableExtensions

call "%~dp0common.bat" || exit /b 1

where mvn >nul 2>&1
if errorlevel 1 (
  echo Missing mvn. Add Maven to PATH.
  exit /b 1
)

if not exist "%DIST%" mkdir "%DIST%"

if "%SKIP_JAR%"=="1" if exist "%FAT_JAR%" (
  echo Skip Maven, jar exists: %FAT_JAR%
  exit /b 0
)

echo ==^> Maven shade
REM Four platform jobs hit Maven Central together and often get HTTP 429.
if not defined GITHUB_ACTIONS goto mvn_start
set /a JITTER=%RANDOM% %% 25
if %JITTER%==0 goto mvn_start
echo CI wait %JITTER%s so the jobs do not download together
timeout /t %JITTER% /nobreak >nul
:mvn_start
set MVN_ATTEMPT=1
set MVN_MAX=6
set MVN_WAIT=20
:mvn_retry
call mvn -q -DskipTests -f "%ROOT%\pom.xml" package
if not errorlevel 1 goto mvn_ok
if %MVN_ATTEMPT% GEQ %MVN_MAX% (
  echo Maven failed %MVN_MAX% times. HTTP 429 means Maven Central rate-limited this runner.
  exit /b 1
)
echo Maven failed attempt %MVN_ATTEMPT%/%MVN_MAX%, retry in %MVN_WAIT%s...
timeout /t %MVN_WAIT% /nobreak >nul
set /a MVN_ATTEMPT+=1
set /a MVN_WAIT*=2
if %MVN_WAIT% GTR 120 set MVN_WAIT=120
goto mvn_retry
:mvn_ok

if not exist "%ROOT%\target\TextSend.jar" (
  echo Missing target\TextSend.jar after Maven build
  exit /b 1
)

copy /Y "%ROOT%\target\TextSend.jar" "%FAT_JAR%" >nul
if exist "%DIST%\TextSend.jar" del /f /q "%DIST%\TextSend.jar"

echo OK %FAT_JAR%
echo Run: java -jar "%FAT_JAR%"

endlocal
