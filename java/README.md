# Java module

The Java folder currently contains two separate tools:

1. `TriCoreLexer` scans TriCore `.tri` source and emits tokens.
2. `JavaCompiler` is a small launcher that delegates `.java` compilation and
   execution to the installed JDK. It is not a compiler for the TriCore
   language.

## Folder layout

```text
java/
|-- src/       Java source for the lexer, launcher, and JSON helper
|-- build/     Generated .class files (ignored by Git)
|-- bin/       Packaged JavaCompiler.jar (ignored by Git)
|-- scripts/   Windows build, run, and test scripts
|-- valid/     Valid .tri and .java examples
|-- invalid/   Intentionally invalid .tri and .java examples
`-- tests/     Focused Java lexer tests
```

### Source files

- `src/TriCoreLexer.java` implements scanning, token classification, source
  locations, and the lexer command line.
- `src/JavaCompiler.java` locates `javac`/`java`, stages one Java source file,
  compiles it, and runs its main class.
- `src/JsonOutput.java` escapes strings for valid JSON output.
- `tests/TriCoreLexerTest.java` checks tokenization, positions, lexical errors,
  and JSON escaping.

The lexer is kept separate from the Java launcher because the first processes
TriCore source, while the second delegates Java source execution to the JDK.
The next compiler stages (parser, semantic checks, and code generation) are
not implemented yet.

## JDK setup

Install JDK 21 or newer. Confirm the tools are available in Command Prompt or
PowerShell:

```powershell
java -version
javac -version
jar --version
```

If a command is not found, add the JDK's `bin` folder to `PATH`, or set
`JAVA_HOME` to the JDK folder (not its `bin` folder), then reopen the terminal.
For example:

```powershell
$env:JAVA_HOME = "C:\Java\jdk-21"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
```

For a permanent setup, edit **Environment Variables** in Windows, add
`JAVA_HOME`, and add `%JAVA_HOME%\bin` to `Path`. If the scripts still cannot
find `javac`, check `where.exe javac` and confirm that `JAVA_HOME` points to a
JDK rather than a JRE.

## Build and run the Java launcher

Run commands from the repository root:

```bat
java\scripts\build.bat
java\scripts\run.bat java\valid\basic_java.java
```

The build compiles `src/JavaCompiler.java`, creates
`build/JavaCompiler.jar`, and copies it to `bin/JavaCompiler.jar`. The run
script accepts one `.java` file, invokes the JDK compiler, then runs the
resulting main class. Files in `valid/` are examples; files in `invalid/`
should produce JDK compilation errors.

## Build, run, and test the TriCore lexer

```bat
java\scripts\build-tricore-lexer.bat
java\scripts\run-tricore-lexer.bat java\valid\basic.tri
java\scripts\test-tricore-lexer.bat
```

The TriCore lexer recognizes the documented keywords, identifiers, integer,
decimal, boolean, and escaped string literals, arithmetic/comparison/logical
operators, punctuation, and line/block comments. It reports token positions
using 1-based line and column numbers (a tab counts as one column). Missing,
unreadable, empty, or whitespace-only source files are input errors. Invalid
characters, string escapes, unterminated strings, and unterminated block
comments are lexical errors. The `.java` examples are for the JDK-backed
launcher; this lexer scans `.tri` language syntax, not Java syntax.

## Structured output for frontend/backend clients

The normal lexer mode prints a readable token table. Pass `--json` for one
machine-readable JSON object on stdout:

```bat
java\scripts\run-tricore-lexer.bat --json java\valid\basic.tri
```

Successful result shape:

```json
{
  "ok": true,
  "source": "java/valid/basic.tri",
  "durationMs": 1.234,
  "tokens": [
    { "type": "KEYWORD", "lexeme": "int", "line": 1, "column": 1 }
  ],
  "error": null
}
```

On failure, `ok` is `false`, `tokens` is empty, and `error` contains a `phase`
and `message`. Lexical errors also include `line` and `column`. The process
uses exit code `0` for success, `1` for lexical errors, and `2` for usage or
input-file errors. `durationMs` measures lexer work from command start to
result generation; it is not a full-project compile-time benchmark.

The common result contract for other language modules should use the same
top-level `ok`, `source`, `durationMs`, `tokens`, and `error` fields. C/C++
output has not been normalized to this contract yet, and the browser UI does
not invoke the scripts. A future backend adapter can expose these results to
the frontend without parsing terminal text.

## VS Code tasks

Open **Terminal → Run Task** to select:

- `Java: Build launcher` / `Java: Run source file`
- `Java: Build TriCore lexer` / `Java: Run TriCore lexer`
- `Java: Run TriCore lexer (JSON)` / `Java: Test TriCore lexer`

The Java source task asks for a `.java` path; the lexer tasks ask for a `.tri`
path. Task definitions live in `.vscode/tasks.json`.

## End-to-end examples

To tokenize TriCore source and see the JSON contract:

```bat
java\scripts\build-tricore-lexer.bat
java\scripts\run-tricore-lexer.bat --json java\valid\basic.tri
```

To compile and run a Java example through the JDK-backed launcher:

```bat
java\scripts\build.bat
java\scripts\run.bat java\valid\basic_java.java
```

These are two independent paths: the first scans `.tri` into tokens; the
second compiles and executes `.java` using the installed JDK.
