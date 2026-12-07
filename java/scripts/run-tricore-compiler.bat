@echo off
setlocal
cd /d "%~dp0\..\.."

if not exist java\build\TriCoreCompiler.class call java\scripts\build-tricore-compiler.bat
if not exist java\build\TriCoreCodeGenerator.class call java\scripts\build-tricore-compiler.bat
if not exist java\build\TriCoreOptimizer.class call java\scripts\build-tricore-compiler.bat
if errorlevel 1 exit /b 1

java -cp java\build TriCoreCompiler %*
exit /b %errorlevel%
