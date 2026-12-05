@echo off
rem @PACK@ server: installs Forge and the server mods (see install-server.ps1)
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0install-server.ps1"
pause
