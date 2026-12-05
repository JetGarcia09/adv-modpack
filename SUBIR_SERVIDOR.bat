@echo off
setlocal
cd /d "%~dp0"
set "J=java"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "J=%JAVA_HOME%\bin\java.exe"
"%J%" -version >nul 2>&1
if errorlevel 1 (
  echo *** No encuentro Java. Instala Java 21 ^(adoptium.net^) o abre esto desde la misma PC donde compilas los mods. ***
  pause
  exit /b 1
)
echo ==============================================================
echo   A.D.V III - SUBIR LOS MODS DE A.D.V AL SERVIDOR (DATHOST)
echo   Solo los adv*.jar. No toca config, mundo ni otros mods.
echo ==============================================================
echo.
"%J%" herramientas\SubirServidor.java
echo.
pause
