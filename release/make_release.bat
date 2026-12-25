@echo off
powershell.exe -NoProfile -File "%~dp0package.ps1" %*
exit /b %errorlevel%
