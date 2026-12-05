# TriCore project report

## Purpose

TriCore is a team project for building a small compiler toolchain and a browser
workspace. The repository currently separates work into Java, C, C++, and UI
areas so contributions can be developed and verified independently.

## Current implementation

- **Java TriCore lexer:** scans the supported lexical subset in
  [LANGUAGE_SPEC.md](LANGUAGE_SPEC.md), reports token positions, and supports
  readable table output or structured JSON output.
- **Java launcher:** invokes the installed JDK's `javac` and `java` to compile
  and execute Java examples. It does not compile TriCore programs.
- **C lexer:** Flex/GCC scripts build and run a basic lexer on `.tri` samples.
- **C++ module:** reserved for the team contribution; implementation/build
  instructions are not yet present.
- **UI:** static HTML/CSS preview only. It is not connected to a compiler
  service or API, and its Run control remains disabled.

## Java setup and verification

From the repository root:

```bat
java\scripts\build.bat
java\scripts\run.bat java\valid\basic_java.java
java\scripts\build-tricore-lexer.bat
java\scripts\run-tricore-lexer.bat --json java\valid\basic.tri
java\scripts\test-tricore-lexer.bat
```

The scripts require JDK 21 or newer available through `JAVA_HOME` or `PATH`.
Build outputs are generated under `java/build` and `java/bin` and are excluded
from version control.

## Integration gaps and next steps

1. Agree on and implement the shared JSON contract in C and C++ as well as
   Java; currently only Java lexer JSON output follows it.
2. Complete a TriCore parser and semantic/runtime stage, then add focused
   valid/invalid tests for each stage.
3. Add a backend/API that invokes language tools safely and returns their
   structured results to the browser.
4. Wire the UI editor and Run action to that API and show tokens, diagnostics,
   output, and duration.
5. Add cross-language test fixtures to verify the same input produces
   compatible tokens and diagnostics.

No end-to-end compiler or frontend integration is claimed until these steps are
implemented and tested.
