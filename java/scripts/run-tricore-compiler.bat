@echo off
setlocal
cd /d "%~dp0\..\.."

if not exist java\build\TriCoreCompiler.class call java\scripts\build-tricore-compiler.bat
if errorlevel 1 exit /b 1

if /I "%~1"=="--json" (
  if "%~2"=="" (
    echo Usage: java\scripts\run-tricore-compiler.bat [--json] ^<source-file.tri^>
    exit /b 2
  )
  if not "%~3"=="" (
    echo Usage: java\scripts\run-tricore-compiler.bat [--json] ^<source-file.tri^>
    exit /b 2
  )
  java -cp java\build TriCoreCompiler --json "%~2"
  exit /b %errorlevel%
)

if "%~1"=="" (
  echo Usage: java\scripts\run-tricore-compiler.bat [--json] ^<source-file.tri^>
  exit /b 2
)
if not "%~2"=="" (
  echo Usage: java\scripts\run-tricore-compiler.bat [--json] ^<source-file.tri^>
  exit /b 2
)

java -cp java\build TriCoreCompiler "%~1"
exit /b %errorlevel%
