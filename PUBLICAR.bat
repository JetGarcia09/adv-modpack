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
echo   A.D.V III - PUBLICAR ACTUALIZACION DEL MODPACK
echo ==============================================================
echo.
"%J%" herramientas\Publicar.java publicar
if errorlevel 1 (
  echo.
  echo *** No se publico nada. Revisa el error de arriba. ***
  pause
  exit /b 1
)
echo.
choice /c SN /m "Subir tambien los mods de A.D.V al servidor de DatHost"
if errorlevel 2 goto fin
"%J%" herramientas\SubirServidor.java
:fin
echo.
pause
