@echo off
cd /d "%~dp0"
py -3.15 -c "" >nul 2>&1
if errorlevel 1 (py -3 coach.py) else (py -3.15 coach.py)
if errorlevel 1 pause
