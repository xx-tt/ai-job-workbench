@echo off
chcp 65001 >nul
title AI Job Workbench - FRONTEND 5173
cd /d "%~dp0frontend"
if errorlevel 1 (
  echo [ERROR] cannot enter frontend directory
  pause
  exit /b 1
)
echo [FRONTEND] working dir: %CD%
if not exist node_modules (
  echo [FRONTEND] first run, installing dependencies ...
  call npm install
)

echo [FRONTEND] waiting for backend 8081 ...
set "TRIES=0"
:waitbe
netstat -an | findstr ":8081" | findstr "LISTENING" >nul
if not errorlevel 1 goto beup
set /a TRIES+=1
if %TRIES% GEQ 90 goto betimeout
timeout /t 1 >nul
goto waitbe
:betimeout
echo [WARN] backend not listening on 8081 after 90s, starting Vite anyway.

:beup
timeout /t 6 >nul
echo [FRONTEND] backend port ready, starting Vite on 5173 ...
call npm run dev
echo.
echo [FRONTEND] stopped. Press any key to close this window.
pause >nul
