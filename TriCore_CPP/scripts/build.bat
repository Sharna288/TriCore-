@echo off
setlocal
cd /d "%~dp0.."
if not exist build mkdir build
if not exist bin mkdir bin
set "CXX=g++"
where g++ >nul 2>nul
if errorlevel 1 (
  if exist "C:\msys64\ucrt64\bin\g++.exe" (
    set "CXX=C:\msys64\ucrt64\bin\g++.exe"
  ) else (
    echo ERROR: g++ was not found. Install the MSYS2 UCRT64 GCC package first.
    exit /b 1
  )
)
set "BISON=bison"
where win_bison >nul 2>nul
if not errorlevel 1 set "BISON=win_bison"
if /I "%BISON%"=="win_bison" if exist "C:\MinGW\msys\1.0\share\bison\bison.m4" set "BISON_PKGDATADIR=C:\MinGW\msys\1.0\share\bison"
set "FLEX=flex"
where win_flex >nul 2>nul
if not errorlevel 1 set "FLEX=win_flex"
where %BISON% >nul 2>nul
if errorlevel 1 goto use_generated
where %FLEX% >nul 2>nul
if errorlevel 1 goto use_generated
%BISON% --defines=build\tricore_parser.tab.h --output=build\tricore_parser.tab.cpp src\tricore_parser.y
if errorlevel 1 exit /b 1
%FLEX% -B -o build\tricore_lexer.cpp lexer\tricore.l
if errorlevel 1 exit /b 1
goto compile

:use_generated
if not exist build\tricore_parser.tab.h (
  echo ERROR: Generated parser files are missing and Bison was not found.
  exit /b 1
)
if not exist build\tricore_parser.tab.cpp (
  echo ERROR: Generated parser files are missing and Bison was not found.
  exit /b 1
)
if not exist build\tricore_lexer.cpp (
  echo ERROR: Generated lexer file is missing and Flex was not found.
  exit /b 1
)
echo Using checked-in Flex/Bison generated files. Install Flex and Bison to regenerate them.

:compile
%CXX% -std=c++17 -O2 -Wall -Wextra -Ibuild src\TriCoreCompiler.cpp build\tricore_parser.tab.cpp build\tricore_lexer.cpp -o bin\TriCoreCompiler.exe
if errorlevel 1 exit /b 1
echo C++ TriCore compiler built successfully.
