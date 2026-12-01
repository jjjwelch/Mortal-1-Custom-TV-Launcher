@echo off
rem Installs the Mortal-1 Settings theme (a resource overlay for TV Settings) and switches it on.
rem Logs to tv_settings_theme.txt. Undo: adb shell cmd overlay disable dev.mortal1.settingsoverlay
setlocal
cd /d C:\platform-tools
set IP=192.168.0.62:2025
set DL=%CD%\launcher_dl
set REL=https://github.com/jjjwelch/Mortal-1-Custom-TV-Launcher/releases/download/latest
if not exist "%DL%" mkdir "%DL%"
adb.exe connect %IP%
curl.exe -fL --retry 4 --retry-delay 3 --retry-all-errors -H "Cache-Control: no-cache" -H "Pragma: no-cache" -o "%DL%\Mortal1-SettingsTheme.apk" %REL%/Mortal1-SettingsTheme.apk?nc=%RANDOM%%RANDOM% || goto :fail
curl.exe -fL --retry 4 --retry-delay 3 --retry-all-errors -H "Cache-Control: no-cache" -H "Pragma: no-cache" -o "%DL%\Mortal1-SettingsTheme.apk.sha256" %REL%/Mortal1-SettingsTheme.apk.sha256?nc=%RANDOM%%RANDOM% || goto :fail
for /f "tokens=1" %%h in (%DL%\Mortal1-SettingsTheme.apk.sha256) do set WANT=%%h
for /f %%h in ('powershell -NoProfile -Command "(Get-FileHash -Algorithm SHA256 '%DL%\Mortal1-SettingsTheme.apk').Hash.ToLower()"') do set GOT=%%h
if /i not "%GOT%"=="%WANT%" ( echo CHECKSUM MISMATCH - not installing. & goto :fail )
(
echo === install ===
adb.exe -s %IP% install -r "%DL%\Mortal1-SettingsTheme.apk"
echo === enable ===
adb.exe -s %IP% shell cmd overlay enable --user 0 dev.mortal1.settingsoverlay
echo === overlay state ===
adb.exe -s %IP% shell cmd overlay list com.android.tv.settings
adb.exe -s %IP% shell "cmd overlay dump dev.mortal1.settingsoverlay | grep -iE 'state|enabled|isMutable|path'"
adb.exe -s %IP% shell am force-stop com.android.tv.settings
) > tv_settings_theme.txt 2>&1
type tv_settings_theme.txt
echo.
echo Open Settings on the box to see the theme ([x] above means it's on).
pause
exit /b 0
:fail
echo FAILED - nothing was changed.
pause
exit /b 1
