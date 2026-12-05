@echo off
setlocal
cd /d "%~dp0\..\.."

if "%~1"=="" (
  echo Usage: java\scripts\run-tricore-lexer.bat [--json] ^<source-file.tri^>
  exit /b 2
)

if /I "%~1"=="--json" (
  if "%~2"=="" (
    echo Usage: java\scripts\run-tricore-lexer.bat --json ^<source-file.tri^>
    exit /b 2
  )
  if not "%~3"=="" (
    echo Usage: java\scripts\run-tricore-lexer.bat --json ^<source-file.tri^>
    exit /b 2
  )
  if not exist java\build\TriCoreLexer.class call java\scripts\build-tricore-lexer.bat
  if errorlevel 1 exit /b 1
  java -cp java\build TriCoreLexer --json "%~2"
  if errorlevel 2 exit /b 2
  if errorlevel 1 exit /b 1
  exit /b 0
)

if not "%~2"=="" (
  echo Usage: java\scripts\run-tricore-lexer.bat [--json] ^<source-file.tri^>
  exit /b 2
)

if not exist java\build\TriCoreLexer.class call java\scripts\build-tricore-lexer.bat
if errorlevel 1 exit /b 1

java -cp java\build TriCoreLexer "%~1"
exit /b %errorlevel%
