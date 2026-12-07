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
%CXX% -std=c++11 -O2 -Wall -Wextra -Isrc src\TriCoreCompiler.cpp -o bin\TriCoreCompiler.exe
if errorlevel 1 exit /b 1
echo C++ TriCore compiler built successfully.
