@echo off
setlocal

if not exist java\src mkdir java\src
if not exist java\build mkdir java\build
if not exist java\bin mkdir java\bin

where javac >nul 2>nul
if errorlevel 1 (
  echo ERROR: javac was not found. Install JDK 21 and set JAVA_HOME or PATH.
  exit /b 1
)

javac -encoding UTF-8 -d java\build java\src\JavaCompiler.java
if errorlevel 1 exit /b 1

pushd java\build
jar cfe JavaCompiler.jar JavaCompiler JavaCompiler.class
popd

copy /Y java\build\JavaCompiler.jar java\bin\JavaCompiler.jar >nul
echo Java compiler launcher built successfully.
endlocal
