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
|   |-- src/         Java TriCore lexer and JDK-backed Java launcher
|   |-- scripts/     Build, run, and test scripts
|   |-- valid/       .tri and .java examples
|   |-- invalid/     Expected-error .tri and .java examples
|   `-- tests/       Focused lexer tests
|-- ui/              Static HTML/CSS preview (not wired to a compiler)
|-- LANGUAGE_SPEC.md Current TriCore lexer subset and planned boundaries
|-- PROJECT_REPORT.md Project status and end-to-end paths
`-- TEAM_DIVISION.md Module responsibilities
```

## Requirements

- C: GCC and Flex available on `PATH`.
- Java: JDK 21, with `javac`, `java`, and `jar` available on `PATH`, or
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
```

The TriCore lexer scans `.tri` files; the separate Java launcher delegates
`.java` compilation and execution to the installed JDK. The browser UI is not
connected to either script yet. See [java/README.md](java/README.md) for
structure, JDK setup, JSON output, VS Code tasks, and examples.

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
