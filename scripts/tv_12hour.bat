@echo off
rem Switches the box to 12-hour time (system-wide; the launcher clock follows it).
cd /d C:\platform-tools
set IP=192.168.0.62:2025
adb.exe connect %IP%
adb.exe -s %IP% shell settings put system time_12_24 12
echo Time format is now:
adb.exe -s %IP% shell settings get system time_12_24
pause
