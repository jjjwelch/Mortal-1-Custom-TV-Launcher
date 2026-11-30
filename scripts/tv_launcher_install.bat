@echo off
rem Mortal-1 Launcher installer: downloads the latest launcher build (and the Glitch Reflections TV
rem icon pack if missing), verifies SHA-256, installs over ADB and sets the launcher as HOME.
setlocal
cd /d C:\platform-tools
set IP=192.168.0.62:2025
set DL=%CD%\launcher_dl
if not exist "%DL%" mkdir "%DL%"
set REL=https://github.com/jjjwelch/Mortal-1-Custom-TV-Launcher/releases/download/latest
set PACKURL=https://github.com/MYKLHARU/glitch-icons/releases/latest/download/Glitch-Reflections-TV-2.0.3.apk
set PACKSHA=86362d06388dd215f7416e674a44e75c18feb599b477ec693c1c59e5d4d60c3e

adb.exe connect %IP%

echo.
echo === Downloading latest launcher build ===
curl.exe -fL -o "%DL%\Mortal1-Launcher.apk" %REL%/Mortal1-Launcher.apk || goto :fail
curl.exe -fL -o "%DL%\Mortal1-Launcher.apk.sha256" %REL%/Mortal1-Launcher.apk.sha256 || goto :fail
for /f "tokens=1" %%h in (%DL%\Mortal1-Launcher.apk.sha256) do set WANT=%%h
call :verify "%DL%\Mortal1-Launcher.apk" %WANT% || goto :fail

echo.
echo === Icon pack (Glitch Reflections TV) ===
adb.exe -s %IP% shell pm path dev.glitchreflections.tv | findstr /c:"package:" >nul
if errorlevel 1 (
  if not exist "%DL%\Glitch-Reflections-TV-2.0.3.apk" (
    echo Downloading icon pack, 228 MB...
    curl.exe -fL -o "%DL%\Glitch-Reflections-TV-2.0.3.apk" %PACKURL% || goto :fail
  )
  call :verify "%DL%\Glitch-Reflections-TV-2.0.3.apk" %PACKSHA% || goto :fail
  adb.exe -s %IP% install "%DL%\Glitch-Reflections-TV-2.0.3.apk" || goto :fail
) else (
  echo Already installed.
)

echo.
echo === Installing launcher ===
adb.exe -s %IP% install -r "%DL%\Mortal1-Launcher.apk"
if errorlevel 1 (
  echo Signature changed since the last build - reinstalling cleanly...
  adb.exe -s %IP% uninstall dev.mortal1.launcher
  adb.exe -s %IP% install "%DL%\Mortal1-Launcher.apk" || goto :fail
)
adb.exe -s %IP% shell cmd package set-home-activity dev.mortal1.launcher/.LauncherActivity
adb.exe -s %IP% shell input keyevent KEYCODE_HOME
echo.
echo Done. Press HOME on the remote to open the star map.
echo To go back to Android TV Home:  tv_launcher_restore.bat
pause
exit /b 0

:verify
for /f %%h in ('powershell -NoProfile -Command "(Get-FileHash -Algorithm SHA256 '%~1').Hash.ToLower()"') do set GOT=%%h
if /i "%GOT%"=="%~2" ( echo checksum OK: %~nx1 & exit /b 0 )
echo CHECKSUM MISMATCH for %~nx1 - not installing.
exit /b 1

:fail
echo.
echo FAILED - nothing further was changed.
pause
exit /b 1
