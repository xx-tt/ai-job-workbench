@echo off
chcp 65001 >nul
title AI Job Workbench - BACKEND 8081
cd /d "%~dp0backend"
if errorlevel 1 (
  echo [ERROR] cannot enter backend directory
  pause
  exit /b 1
)
echo [BACKEND] working dir: %CD%
echo [BACKEND] starting Spring Boot on port 8081 ...

set "MVN="
where mvn >nul 2>nul
if not errorlevel 1 set "MVN=mvn"
if not defined MVN if defined MAVEN_HOME set "MVN=%MAVEN_HOME%\bin\mvn.cmd"
if not defined MVN set "MVN=D:\apache-maven-3.9.6-bin\apache-maven-3.9.6\bin\mvn.cmd"
echo [BACKEND] maven: %MVN%

if "%MVN%"=="mvn" (
  call mvn -B spring-boot:run
) else (
  call "%MVN%" -B spring-boot:run
)
echo.
echo [BACKEND] stopped. Press any key to close this window.
pause >nul
