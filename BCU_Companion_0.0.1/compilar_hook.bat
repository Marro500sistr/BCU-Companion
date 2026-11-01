@echo off
rem Uso: compilar_hook.bat ..\BCU-0-5-8-8.jar   (jar de BCU contra el que compilar: el MAS ANTIGUO que quieras soportar)
cd /d "%~dp0"
if "%~1"=="" (echo Indica el BCU-*.jar contra el que compilar & exit /b 1)
if exist hookclasses rmdir /s /q hookclasses
mkdir hookclasses
dir /s /b hook\page\battle\*.java > hsrcs.txt
javac -source 8 -target 8 -encoding UTF-8 -cp "%~1" -d hookclasses @hsrcs.txt
if errorlevel 1 (
  echo ERROR de compilacion: BCUHook.jar NO se actualizo
  del hsrcs.txt
  exit /b 1
)
del hsrcs.txt
jar cf BCUHook.jar -C hookclasses .
echo Listo: BCUHook.jar (en esta carpeta, junto a BCUCompanion.jar)
