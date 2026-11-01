@echo off
cd /d "%~dp0"
if exist classes rmdir /s /q classes
mkdir classes
dir /s /b src\*.java > srcs.txt
javac -source 8 -target 8 -encoding UTF-8 -d classes @srcs.txt
if errorlevel 1 (
  echo ERROR de compilacion: no se genero BCUCompanion.jar
  del srcs.txt
  exit /b 1
)
copy /y src\companion\unitbuy.csv classes\companion\unitbuy.csv >nul
echo Main-Class: companion.Main> manifest.txt
jar cfm BCUCompanion.jar manifest.txt -C classes .
del srcs.txt manifest.txt
echo Listo: BCUCompanion.jar
