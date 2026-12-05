@echo off
setlocal
cd /d "%~dp0\..\.."

if not exist java\build mkdir java\build

where javac >nul 2>nul
if errorlevel 1 (
  echo ERROR: javac was not found. Install JDK 21 and set JAVA_HOME or PATH.
  exit /b 1
)

javac -encoding UTF-8 -d java\build java\src\JsonOutput.java java\src\TriCoreLexer.java
if errorlevel 1 exit /b 1

echo TriCore Java lexer built successfully.
endlocal
