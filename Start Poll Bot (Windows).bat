@echo off
title Twitch Poll Bot
cd /d "%~dp0"
where java >nul 2>nul
if errorlevel 1 (
  echo Java is not installed. Download "JDK 21" from https://adoptium.net and run this again.
  echo Or download the ready-made app from the Releases page - it needs no Java.
  start https://adoptium.net/temurin/releases/?version=21
  pause
  exit /b 1
)
echo Starting Twitch Poll Bot... (the first start downloads some files and can take a few minutes)
call mvnw.cmd -q spring-boot:run
pause
