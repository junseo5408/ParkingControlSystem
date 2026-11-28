@echo off
rem Smart Parking System - build and run (JDK 17+)
cd /d %~dp0
if exist out rmdir /s /q out
mkdir out
dir /s /b src\*.java > sources.txt
javac -encoding UTF-8 -d out @sources.txt
if errorlevel 1 (
  echo Build failed.
  pause
  exit /b 1
)
del sources.txt
rem Opens 3 windows: admin (this window), simulator, system log
java -cp out parking.app.ParkingSystemApp --in-window
