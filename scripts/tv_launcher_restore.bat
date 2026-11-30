@echo off
rem Switch HOME back to Android TV Home (the Mortal-1 launcher stays installed).
cd /d C:\platform-tools
set IP=192.168.0.62:2025
adb.exe connect %IP%
adb.exe -s %IP% shell pm enable --user 0 com.google.android.tvlauncher
adb.exe -s %IP% shell cmd role add-role-holder --user 0 android.app.role.HOME com.google.android.tvlauncher
adb.exe -s %IP% shell cmd package set-home-activity --user 0 com.google.android.tvlauncher/.MainActivity
adb.exe -s %IP% shell input keyevent KEYCODE_HOME
echo HOME is Android TV Home again.
pause
