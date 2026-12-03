<<<<<<< HEAD
# Java examples

This workspace contains the Java contribution only. `JavaCompiler.java` is a
small launcher that delegates compilation and execution to the installed JDK's
`javac` and `java`; it does not implement a Java compiler.

## Requirements

- JDK 21, with `javac`, `java`, and `jar` available on `PATH`, or `JAVA_HOME`
  set to the JDK installation.
- Windows Command Prompt or PowerShell for the supplied `.bat` scripts.

## Build and run

Run these commands from the workspace root:

```bat
java\scripts\build.bat
java\scripts\run.bat java\valid\basic_java.java
```

The build creates the launcher under `java\build` and `java\bin`. The run
script accepts one `.java` source file, compiles it with `javac`, then runs it
with `java`.

## Examples

- `java\valid\` contains valid Java example programs.
- `java\invalid\` contains source files that should be rejected by `javac`.
- `java\src\JavaCompiler.java` contains the JDK-backed launcher.
- `java\README.md` has additional usage details.

In VS Code, use **Terminal → Run Task** to build the launcher or run a Java
source file.
=======
# TriCore-
Mini Programming Language Compiler using Flex and Bison — TriCore Team
>>>>>>> 32e268f9a7c76a286fccbea7257085edd980e394
