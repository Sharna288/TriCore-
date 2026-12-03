# Java launcher

`JavaCompiler.java` is a launcher, not a Java compiler implementation. It
passes a Java source file to the installed JDK tools:

- `javac` compiles the source file.
- `java` runs its main class.
- Java standard library and JDK APIs are available.
- The source and class files are handled in a separate working directory.

JDK 21 is required. Set `JAVA_HOME` or add `javac`, `java`, and `jar` to `PATH`.
Run the following commands from the workspace root.

## Build

```bat
java\scripts\build.bat
```

The launcher is written to `java\build\JavaCompiler.jar` and copied to
`java\bin\JavaCompiler.jar`.

## Compile and run

```bat
java\scripts\run.bat java\valid\basic_java.java
```

The run script accepts one `.java` file. The examples in `valid\` should
compile and run; the examples in `invalid\` should fail compilation.
