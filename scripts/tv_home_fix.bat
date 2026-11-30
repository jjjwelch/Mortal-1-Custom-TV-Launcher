@echo off
rem Makes the Mortal-1 launcher the HOME screen and logs every step to tv_home_fix.txt.
rem If Android still prefers Android TV Home, that app is disabled for user 0
rem (tv_launcher_restore.bat turns it back on).
cd /d C:\platform-tools
set IP=192.168.0.62:2025
set R=dev.mortal1.launcher/.LauncherActivity
adb.exe connect %IP%
(
echo === Before ===
adb.exe -s %IP% shell cmd role get-role-holders --user 0 android.app.role.HOME
adb.exe -s %IP% shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
adb.exe -s %IP% shell "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME"
echo.
echo === role add ===
adb.exe -s %IP% shell cmd role add-role-holder --user 0 android.app.role.HOME dev.mortal1.launcher
echo exit %errorlevel%
echo === set-home-activity ===
adb.exe -s %IP% shell cmd package set-home-activity --user 0 %R%
echo exit %errorlevel%
echo.
echo === After step 1 ===
adb.exe -s %IP% shell cmd role get-role-holders --user 0 android.app.role.HOME
adb.exe -s %IP% shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
) > tv_home_fix.txt 2>&1

adb.exe -s %IP% shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | findstr /c:"dev.mortal1.launcher" >nul
if not errorlevel 1 goto :ok

(
echo.
echo === Step 2: disabling Android TV Home for user 0 ===
adb.exe -s %IP% shell pm disable-user --user 0 com.google.android.tvlauncher
adb.exe -s %IP% shell cmd role add-role-holder --user 0 android.app.role.HOME dev.mortal1.launcher
adb.exe -s %IP% shell cmd package set-home-activity --user 0 %R%
echo.
echo === After step 2 ===
adb.exe -s %IP% shell cmd role get-role-holders --user 0 android.app.role.HOME
adb.exe -s %IP% shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
) >> tv_home_fix.txt 2>&1

adb.exe -s %IP% shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | findstr /c:"dev.mortal1.launcher" >nul
if errorlevel 1 (
  type tv_home_fix.txt
  echo.
  echo STILL NOT HOME - tell Claude, the details are in tv_home_fix.txt
  pause
  exit /b 1
)
:ok
adb.exe -s %IP% shell am start -a android.intent.action.MAIN -c android.intent.category.HOME
echo.
echo HOME is now the Mortal-1 launcher.
pause
