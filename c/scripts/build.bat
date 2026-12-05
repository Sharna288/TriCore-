@echo off
setlocal
cd /d "%~dp0\..\.."

if not exist c\build mkdir c\build

where flex >nul 2>nul
if errorlevel 1 (
  echo ERROR: flex was not found. Install Flex and add it to PATH.
  exit /b 1
)

where gcc >nul 2>nul
if errorlevel 1 (
  echo ERROR: gcc was not found. Install GCC and add it to PATH.
  exit /b 1
)

flex -o c\build\lex.yy.c c\lexer\tricore.l
if errorlevel 1 exit /b 1

gcc -Wall -Wextra -o c\build\tricore.exe c\build\lex.yy.c
if errorlevel 1 exit /b 1

echo TriCore C lexer built successfully.
endlocal
