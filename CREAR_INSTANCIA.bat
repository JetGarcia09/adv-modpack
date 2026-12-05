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
echo   A.D.V III - CREAR LA INSTANCIA DE PRISM PARA LOS JUGADORES
echo ==============================================================
echo.
"%J%" herramientas\Publicar.java instancia
if errorlevel 1 (
  pause
  exit /b 1
)
echo.
start "" explorer "%~dp0.."
pause
