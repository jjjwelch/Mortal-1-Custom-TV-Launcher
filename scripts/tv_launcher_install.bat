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
set TRY=0
:dl_launcher
set /a TRY+=1
curl.exe -fL --retry 4 --retry-delay 3 --retry-all-errors -H "Cache-Control: no-cache" -H "Pragma: no-cache" -o "%DL%\Mortal1-Launcher.apk" %REL%/Mortal1-Launcher.apk?nc=%RANDOM%%RANDOM% || goto :fail
curl.exe -fL --retry 4 --retry-delay 3 --retry-all-errors -H "Cache-Control: no-cache" -H "Pragma: no-cache" -o "%DL%\Mortal1-Launcher.apk.sha256" %REL%/Mortal1-Launcher.apk.sha256?nc=%RANDOM%%RANDOM% || goto :fail
for /f "tokens=1" %%h in (%DL%\Mortal1-Launcher.apk.sha256) do set WANT=%%h
call :verify "%DL%\Mortal1-Launcher.apk" %WANT% && goto :dl_ok
if %TRY% LSS 3 ( echo Stale copy received - downloading again... & timeout /t 5 >nul & goto :dl_launcher )
goto :fail
:dl_ok

echo.
echo === Icon pack (Glitch Reflections TV) ===
adb.exe -s %IP% shell pm path dev.glitchreflections.tv | findstr /c:"package:" >nul
if errorlevel 1 (
  if not exist "%DL%\Glitch-Reflections-TV-2.0.3.apk" (
    echo Downloading icon pack, 228 MB...
    curl.exe -fL --retry 4 --retry-delay 3 --retry-all-errors -H "Cache-Control: no-cache" -H "Pragma: no-cache" -o "%DL%\Glitch-Reflections-TV-2.0.3.apk" %PACKURL% || goto :fail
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
rem Settings keeps the launcher's old resources (its IR remote entry) until it restarts
adb.exe -s %IP% shell am force-stop com.android.tv.settings
echo.
rem lets the launcher show the Bluetooth symbol while a device is connected
adb.exe -s %IP% shell pm grant dev.mortal1.launcher android.permission.BLUETOOTH_CONNECT 2>nul
echo === Making it the HOME screen ===
adb.exe -s %IP% shell cmd role add-role-holder --user 0 android.app.role.HOME dev.mortal1.launcher
adb.exe -s %IP% shell cmd package set-home-activity --user 0 dev.mortal1.launcher/.LauncherActivity
rem the Android TV remote service crash-loops without this permission (stock firmware bug)
adb.exe -s %IP% shell pm grant com.google.android.tv.remote.service android.permission.BLUETOOTH_CONNECT 2>nul
adb.exe -s %IP% shell cmd role get-role-holders --user 0 android.app.role.HOME
adb.exe -s %IP% shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | findstr /c:"dev.mortal1.launcher" >nul
if errorlevel 1 ( echo WARNING: HOME still points somewhere else - send me tv_launcher_check.txt ) else ( echo HOME is now the Mortal-1 launcher. )
rem Android's own focus clicks off; the launcher plays its own sounds, and in Settings its accessibility
rem service (Solaros menu sounds) plays them at the launcher's sound level
adb.exe -s %IP% shell settings put system sound_effects_enabled 0
adb.exe -s %IP% shell pm grant dev.mortal1.launcher android.permission.WRITE_SECURE_SETTINGS
adb.exe -s %IP% shell "s=$(settings get secure enabled_accessibility_services); case x$s in x*SettingsSounds*) ;; x|xnull) settings put secure enabled_accessibility_services dev.mortal1.launcher/.SettingsSounds ;; *) settings put secure enabled_accessibility_services $s:dev.mortal1.launcher/.SettingsSounds ;; esac; settings put secure accessibility_enabled 1"
adb.exe -s %IP% shell input keyevent KEYCODE_HOME
echo.
echo Done. Press HOME on the remote to open the launcher.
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
