@echo off
rem Open the simulator window manually (run.bat must be running first)
cd /d %~dp0
title Parking Simulator
java -cp out parking.simulator.SimulatorApp 5050
pause
