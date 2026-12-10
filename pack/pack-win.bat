@echo off
REM Windows .exe installer via jpackage. WiX 3 only (candle.exe + light.exe).
REM For WiX 4/5 (JDK 24+), use pack-win-wix5.bat or pack-win-choose.bat 5
REM Usage: pack\pack-win.bat
REM Output: dist\*.exe
setlocal EnableExtensions EnableDelayedExpansion

call "%~dp0common.bat" || exit /b 1

if /i not "%OS%"=="Windows_NT" (
  echo pack-win.bat only works on Windows
  exit /b 1
)

where jpackage >nul 2>&1
if errorlevel 1 (
  echo Missing jpackage. Add JDK 17+ to PATH.
  exit /b 1
)

call :find_wix
if errorlevel 1 exit /b 1

REM JDK 24+ prefers wix.exe over candle.exe. Inline (not call :label):
REM cmd misses a second call-label when this file has Unix LF endings.
set "NEWPATH="
for %%A in ("%PATH:;=";"%") do (
  set "DIR=%%~A"
  if not "!DIR!"=="" (
    if exist "!DIR!\wix.exe" (
      echo Note: hiding !DIR!\wix.exe so jpackage stays on WiX 3
    ) else if defined NEWPATH (
      set "NEWPATH=!NEWPATH!;!DIR!"
    ) else (
      set "NEWPATH=!DIR!"
    )
  )
)
if defined NEWPATH set "PATH=!NEWPATH!"

if "%SKIP_JAR%"=="1" (
  if not exist "%FAT_JAR%" call "%~dp0pack-jar.bat" || exit /b 1
) else (
  call "%~dp0pack-jar.bat" || exit /b 1
)

if exist "%JPACKAGE_INPUT%" rmdir /s /q "%JPACKAGE_INPUT%"
mkdir "%JPACKAGE_INPUT%"
copy /Y "%FAT_JAR%" "%JPACKAGE_INPUT%\TextSend.jar" >nul

echo ==^> jpackage exe (WiX 3)
del /f /q "%DIST%\*.exe" 2>nul

set "JP_MODULES=java.base,java.desktop,java.datatransfer,java.sql,java.xml,jdk.charsets,jdk.httpserver,jdk.crypto.ec"
if not exist "%PACK_DIR%\win-console.properties" (
  echo Missing %PACK_DIR%\win-console.properties
  exit /b 1
)
if exist "%ICON_ICO%" (
  jpackage --type exe --name TextSend --app-version %APP_VERSION% --vendor TextSend --description TextSend --dest "%DIST%" --input "%JPACKAGE_INPUT%" --main-jar TextSend.jar --main-class %MAIN_CLASS% --add-modules "%JP_MODULES%" --add-launcher "TextSend-console=%JP_CONSOLE_PROPS%" --win-shortcut --win-menu --icon "%ICON_ICO%" --java-options "-Dfile.encoding=UTF-8" --java-options "-Dtextsend.home=$ROOTDIR"
) else (
  echo Warning: missing %ICON_ICO%, using default Java icon
  jpackage --type exe --name TextSend --app-version %APP_VERSION% --vendor TextSend --description TextSend --dest "%DIST%" --input "%JPACKAGE_INPUT%" --main-jar TextSend.jar --main-class %MAIN_CLASS% --add-modules "%JP_MODULES%" --add-launcher "TextSend-console=%JP_CONSOLE_PROPS%" --win-shortcut --win-menu --java-options "-Dfile.encoding=UTF-8" --java-options "-Dtextsend.home=$ROOTDIR"
)
if errorlevel 1 (
  echo jpackage exe failed
  exit /b 1
)

set "INSTALLER=%DIST%\TextSend-%VERSION%-windows-installer.exe"
for %%F in ("%DIST%\*.exe") do (
  if /I not "%%~fF"=="%INSTALLER%" move /Y "%%F" "%INSTALLER%" >nul
)
if not exist "%INSTALLER%" (
  echo jpackage did not produce an installer exe
  exit /b 1
)
echo OK %INSTALLER%
exit /b 0

:find_wix
where candle >nul 2>&1
if not errorlevel 1 exit /b 0
if defined WIX if exist "%WIX%\bin\candle.exe" (
  set "PATH=%WIX%\bin;%PATH%"
  echo Using WiX from %%WIX%%\bin
  exit /b 0
)
if exist "%USERPROFILE%\Program\wix311-binaries\candle.exe" (
  set "PATH=%USERPROFILE%\Program\wix311-binaries;%PATH%"
  echo Using WiX: %USERPROFILE%\Program\wix311-binaries
  exit /b 0
)
if exist "%ProgramFiles(x86)%\WiX Toolset v3.14\bin\candle.exe" (
  set "PATH=%ProgramFiles(x86)%\WiX Toolset v3.14\bin;%PATH%"
  echo Using WiX Toolset v3.14
  exit /b 0
)
if exist "%ProgramFiles(x86)%\WiX Toolset v3.11\bin\candle.exe" (
  set "PATH=%ProgramFiles(x86)%\WiX Toolset v3.11\bin;%PATH%"
  echo Using WiX Toolset v3.11
  exit /b 0
)
echo Missing WiX 3. jpackage --type exe on this script needs candle.exe and light.exe.
echo You already have binaries if this folder exists:
echo   %USERPROFILE%\Program\wix311-binaries
echo Add that folder to user PATH, or install WiX 3 from https://wixtoolset.org
echo For WiX 4/5 (JDK 24+): pack\pack-win-wix5.bat
echo JAR and portable zip do not need WiX; they are already in dist\
exit /b 1
