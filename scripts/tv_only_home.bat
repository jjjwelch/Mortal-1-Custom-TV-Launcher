@echo off
rem Makes the Mortal-1 launcher the only home screen: removes Android TV Home (com.google.android.tvlauncher)
rem and the vendor "Apps" drawer (com.liajt.setkey) for user 0. Logs to tv_only_home.txt.
cd /d C:\platform-tools
set IP=192.168.0.62:2025
adb.exe connect %IP%
adb.exe -s %IP% shell pm path dev.mortal1.launcher | findstr /c:"package:" >nul
if errorlevel 1 (
  echo The Mortal-1 launcher isn't installed - run tv_launcher_install.bat first. Nothing was removed.
  pause
  exit /b 1
)
(
echo === Remove ===
adb.exe -s %IP% shell pm enable --user 0 com.google.android.tvlauncher
adb.exe -s %IP% shell pm uninstall --user 0 com.google.android.tvlauncher
adb.exe -s %IP% shell pm uninstall --user 0 com.liajt.setkey
echo.
echo === Set HOME ===
adb.exe -s %IP% shell cmd role add-role-holder --user 0 android.app.role.HOME dev.mortal1.launcher
adb.exe -s %IP% shell cmd package set-home-activity --user 0 dev.mortal1.launcher/.LauncherActivity
echo.
echo === Result ===
adb.exe -s %IP% shell cmd role get-role-holders --user 0 android.app.role.HOME
adb.exe -s %IP% shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME
adb.exe -s %IP% shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
) > tv_only_home.txt 2>&1
type tv_only_home.txt
adb.exe -s %IP% shell input keyevent KEYCODE_HOME
echo.
echo Done. Press HOME on the remote. To undo:
echo   adb shell cmd package install-existing com.google.android.tvlauncher
pause
