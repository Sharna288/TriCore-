@echo off
setlocal
cd /d "%~dp0\..\.."

call java\scripts\build-tricore-lexer.bat
if errorlevel 1 exit /b 1

javac -encoding UTF-8 -cp java\build -d java\build ^
  java\src\TriCoreAst.java ^
  java\src\TriCoreParser.java ^
  java\src\TriCoreSemanticAnalyzer.java ^
  java\src\TriCoreInterpreter.java ^
  java\src\TriCoreOptimizer.java ^
  java\src\TriCoreCodeGenerator.java ^
  java\src\TriCoreCompiler.java
if errorlevel 1 exit /b 1

echo TriCore Java compiler built successfully.
endlocal
