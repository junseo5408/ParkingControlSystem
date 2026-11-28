@echo off
rem Open the real-time system log window manually (run.bat must be running first)
cd /d %~dp0
title System Log
powershell -NoExit -ExecutionPolicy Bypass -Command "Get-Content -LiteralPath 'logs\system.log' -Wait -Encoding UTF8"
