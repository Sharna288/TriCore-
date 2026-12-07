# TriCore

TriCore is a team compiler project with separate work areas for Java, C, and
C++, plus an initial static browser UI. The language modules are being
integrated incrementally.

## Project structure

```text
TriCore/
|-- c/               Flex-based TriCore lexer, scripts, and samples
|-- cpp/             C++ team workspace (contribution pending)
|-- java/
|   |-- src/         Java TriCore compiler/lexer and JDK-backed Java launcher
|   |-- scripts/     Build, run, and test scripts
|   |-- valid/       .tri and .java examples
|   |-- invalid/     Expected-error .tri and .java examples
|   `-- tests/       Focused lexer and compiler tests
|-- ui/              Static HTML/CSS preview (not wired to a compiler)
|-- backend/         C/C++/Java compile-and-run API (Node.js built-ins only)
|-- LANGUAGE_SPEC.md Current TriCore lexer subset and planned boundaries
|-- PROJECT_REPORT.md Project status and end-to-end paths
`-- TEAM_DIVISION.md Module responsibilities
```

## Requirements

- C: GCC and Flex available on `PATH`.
- Backend API: Node.js 20+; GCC, G++, and JDK 21 toolchains available on `PATH`, or
  `JAVA_HOME` set for Java.
- Java API: JDK 21, with `javac` and `java` available on `PATH`, or
  `JAVA_HOME` set.
- Java launcher: JDK 21, with `javac`, `java`, and `jar` available on `PATH`, or
  `JAVA_HOME` set.
- C++: compiler and build instructions will be added with the C++ module.

## Build and run the C lexer

Run these commands from the repository root in Command Prompt or PowerShell:

```bat
c\scripts\build.bat
c\scripts\run.bat
```

The run script uses `c\source\test1.tri` by default. To scan another source:

```bat
c\scripts\run.bat c\source\test1.tri
```

## Build and run Java modules

```bat
java\scripts\build.bat
java\scripts\run.bat java\valid\basic_java.java
java\scripts\build-tricore-compiler.bat
java\scripts\run-tricore-compiler.bat java\valid\basic.tri
java\scripts\test-tricore-compiler.bat
```

The TriCore compiler parses and type-checks its supported `.tri` subset, then
interprets it by default. Its optional `--compile` mode generates JVM
bytecode through the installed JDK compiler. The separate Java launcher
delegates `.java` compilation and execution to the JDK. The browser UI is not
connected to either tool yet. See [java/README.md](java/README.md) for
structure, JDK setup, language limits, JSON output, VS Code tasks, and
examples.

## Run code through the API

The Node.js API accepts C, C++, or Java source with a `language`, `code`, and
optional `stdin` field. C is compiled with GCC in C11 mode, C++ with G++ in
C++17 mode, and Java with `javac`. Start the API from the repository root:

```powershell
node backend/server.js
```

It listens on `127.0.0.1:3000` by default. Send `POST /api/run` with JSON such
as `{"language":"c","code":"#include <stdio.h>\\nint main(void){puts(\"Hello\");}"}`.
Run the C runner tests with:

```powershell
node --test backend/tests/c.test.js
```

Run the Java runner tests with:

```powershell
node --test backend/tests/java.test.js
```

The runner uses timeouts, output caps, temporary directories, and a minimal
process environment. The API limits each IP to 10 runs per minute and allows
at most three concurrent runs. On Linux, C and C++ programs are also started
through `prlimit` with CPU, memory, process-count, file-size, and core-dump
limits. Those protections are lightweight and are not a full security sandbox.
**Don't host it publicly on a machine that holds anything important.** Run the
server as a non-root user and use a disposable VM for any hosting.

## UI

Open [ui/index.html](ui/index.html) in a browser to view the static layout.
The run control is intentionally disabled until a backend/API is available.

## Project documents

- [LANGUAGE_SPEC.md](LANGUAGE_SPEC.md) documents the currently recognized
  lexical subset and known limitations.
- [PROJECT_REPORT.md](PROJECT_REPORT.md) summarizes current implementation and
  what remains for end-to-end compilation.
- [TEAM_DIVISION.md](TEAM_DIVISION.md) records module ownership and the shared
  integration contract.
