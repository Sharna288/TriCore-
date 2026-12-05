@echo off
setlocal
cd /d "%~dp0\..\.."

if not exist c\build\tricore.exe call c\scripts\build.bat
if errorlevel 1 exit /b 1

set "SOURCE=%~1"
if "%SOURCE%"=="" set "SOURCE=c\source\test1.tri"
if not exist "%SOURCE%" (
  echo ERROR: source file not found: %SOURCE%
  exit /b 2
)

type "%SOURCE%" | c\build\tricore.exe
exit /b %errorlevel%
