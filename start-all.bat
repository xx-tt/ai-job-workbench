@echo off
chcp 65001 >nul
title AI Job Workbench - START ALL
cd /d "%~dp0"

echo [1/2] starting backend on 8081 ...
start "AI Workbench BACKEND 8081" cmd /c ""%~dp0start-backend.bat""

echo [wait] waiting for backend to listen on 8081 ...
set "TRIES=0"
:waitbe
netstat -an | findstr ":8081" | findstr "LISTENING" >nul
if not errorlevel 1 goto beup
set /a TRIES+=1
if %TRIES% GEQ 90 goto betimeout
timeout /t 1 >nul
goto waitbe
:betimeout
echo [WARN] backend not listening after 90s, starting frontend anyway.

:beup
echo [2/2] backend ready, starting frontend on 5173 ...
start "AI Workbench FRONTEND 5173" cmd /c ""%~dp0start-frontend.bat""

echo.
echo Both windows are up. Open http://localhost:5173 in your browser.
echo Keep both windows OPEN; closing them stops the service.
echo.
timeout /t 8 >nul
