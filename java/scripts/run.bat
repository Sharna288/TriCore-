@echo off
setlocal

if "%~1"=="" (
  echo Usage: java\scripts\run.bat ^<source-file.java^>
  exit /b 2
)

if not exist java\bin\JavaCompiler.jar call java\scripts\build.bat
if errorlevel 1 exit /b 1

java -jar java\bin\JavaCompiler.jar "%~1"
exit /b %errorlevel%
