@echo off
chcp 65001 >nul
title SoundCloud Remote
cd /d "%~dp0"
where node >nul 2>nul
if errorlevel 1 (
  echo.
  echo   Не найден Node.js. Скачайте и установите LTS-версию с https://nodejs.org
  echo   После установки снова запустите start.bat
  echo.
  pause
  exit /b 1
)
node server.js %*
pause
