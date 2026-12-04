@echo off
setlocal
cd /d "%~dp0.."
if "%~1"=="" (
  echo Usage: run.bat ^<source-file.tri^>
  echo Example: run.bat valid\basic.tri
  exit /b 2
)
if not exist bin\TriCoreCompiler.exe call scripts\build.bat
if errorlevel 1 exit /b 1
bin\TriCoreCompiler.exe "%~1"
exit /b %errorlevel%

