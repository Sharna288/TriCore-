# TriCore project report

## Purpose

TriCore is a team project for building a small compiler toolchain and a browser
workspace. The repository currently separates work into Java, C, C++, and UI
areas so contributions can be developed and verified independently.

## Current implementation

- **Java TriCore compiler:** lexes and parses the documented subset, builds an
  AST, checks scopes/types, and interprets valid programs. It reports token
  positions and supports readable or structured JSON output.
- **Java launcher:** invokes the installed JDK's `javac` and `java` to compile
  and execute Java examples. It does not compile TriCore programs.
- **Java run API:** a local Node.js endpoint compiles and runs `public class
  Main` Java submissions, with stdin, compile diagnostics, runtime status,
  timeouts, output caps, and focused runner tests. It currently supports only
  the Java API route; C and C++ runner integration is not included.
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
java\scripts\build-tricore-compiler.bat
java\scripts\run-tricore-compiler.bat java\valid\basic.tri
java\scripts\test-tricore-compiler.bat
```

The scripts require JDK 21 or newer available through `JAVA_HOME` or `PATH`.
Build outputs are generated under `java/build` and `java/bin` and are excluded
from version control.

## Integration gaps and next steps

1. Agree on and implement the shared JSON contract in C and C++ as well as
   Java; currently only Java lexer JSON output follows it.
2. Expand the Java compiler beyond the current single-file subset if the
   language requirements call for functions, arrays, or code generation.
3. Wire the UI editor and Run action to the Java API and show diagnostics,
   output, and duration.
4. Add cross-language test fixtures to verify the same input produces
   compatible tokens and diagnostics.

The Java API is intended for local development only and is not a full sandbox
for untrusted code.

No end-to-end compiler or frontend integration is claimed until these steps are
implemented and tested.
