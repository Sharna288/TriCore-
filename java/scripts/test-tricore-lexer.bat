@echo off
setlocal
cd /d "%~dp0\..\.."

call java\scripts\build-tricore-lexer.bat
if errorlevel 1 exit /b 1

javac -encoding UTF-8 -cp java\build -d java\build java\tests\TriCoreLexerTest.java
if errorlevel 1 exit /b 1

java -ea -cp java\build TriCoreLexerTest
exit /b %errorlevel%
