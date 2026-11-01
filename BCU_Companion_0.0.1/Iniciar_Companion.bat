@echo off
cd /d "%~dp0"
java -jar BCUCompanion.jar
if errorlevel 1 (
  echo.
  echo Error al iniciar. Version de Java instalada:
  java -version
  pause
)
