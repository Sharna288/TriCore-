# Java module

The Java folder contains three independent tools:

1. `TriCoreLexer` scans TriCore `.tri` source and emits tokens.
2. `TriCoreCompiler` parses and type-checks TriCore programs, then either
   interprets them or generates JVM `.class` files through the JDK compiler.
   The code generator emits Java source and delegates bytecode generation to
   `javac`; it is not a direct JVM bytecode emitter.
3. `JavaCompiler` delegates `.java` compilation and execution to the installed
   JDK. It is separate from the TriCore compiler.

## Folder layout

```text
java/
|-- src/       Java source for the TriCore compiler, lexer, launcher, and JSON helper
|-- build/     Generated .class files (ignored by Git)
|-- bin/       Packaged JavaCompiler.jar (ignored by Git)
|-- scripts/   Windows build, run, and test scripts
|-- valid/     Valid .tri and .java examples
|-- invalid/   Intentionally invalid .tri and .java examples
`-- tests/     Focused Java lexer and compiler tests
```

### Source files

- `src/TriCoreLexer.java` implements scanning, token classification, source
  locations, and the lexer command line.
- `src/TriCoreParser.java` builds an AST and reports syntax errors.
- `src/TriCoreSemanticAnalyzer.java` checks declarations, scopes, expression
  types, assignments, and boolean conditions before execution.
- `src/TriCoreOptimizer.java` performs a conservative constant-folding pass on
  the checked AST before JVM source generation.
- `src/TriCoreInterpreter.java` evaluates checked programs and bounds execution
  to 100,000 steps, 256 nested function calls, and 64 KB of output.
- `src/TriCoreCodeGenerator.java` translates checked ASTs to Java source for
  the JDK compiler.
- `src/TriCoreCompiler.java` connects the compiler stages and provides the
  compiler command line and JSON result.
- `src/JavaCompiler.java` locates `javac`/`java`, stages one Java source file,
  compiles it, and runs its main class.
- `src/JsonOutput.java` escapes strings for valid JSON output.
- `tests/TriCoreLexerTest.java` checks tokenization, positions, lexical errors,
  and JSON escaping.
- `tests/TriCoreCompilerTest.java` checks parsing, type checking, interpretation,
  runtime limits, and error locations.

The TriCore compiler is separate from the Java launcher: the compiler
processes `.tri` source, while the launcher delegates `.java` source execution
to the JDK.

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

The lexer recognizes the compiler's tokens, including escaped character and
string literals, and reports 1-based line and column positions (a tab counts
as one column). Missing, unreadable, empty, or whitespace-only source files
are input errors.

## Build, run, and test the TriCore compiler

```bat
java\scripts\build-tricore-compiler.bat
java\scripts\run-tricore-compiler.bat java\valid\basic.tri
java\scripts\run-tricore-compiler.bat --json java\valid\basic.tri
java\scripts\run-tricore-compiler.bat --compile java\build\generated java\valid\basic.tri
java -cp java\build\generated TriCoreGenerated
java\scripts\test-tricore-compiler.bat
```

The compiler supports `int`, `float`, `bool`, `char`, and `string` values;
typed function declarations/calls (including recursion and `void` functions);
typed arrays with literals, indexing, assignment, parameters, and return
values; arithmetic, comparison and logical expressions; blocks; `if`/`else`;
`while`; `for`; `print(expression);`; and top-level `return`. Functions must
be declared at top level, and non-void functions must return a value on every
path. Arrays use forms such as `int[] values = [1, 2, 3];`; an uninitialized
array starts empty. Array length properties and dynamic array allocation are
not implemented. `print` writes one value and a newline. Variables without
initializers use their type's default value. `int` values widen to `float`;
other implicit conversions are rejected.

Compilation stops at the first lexical, parse, or semantic error and reports
its source location. By default a valid program is interpreted. Interpreter
division by zero, array bounds violations, recursion deeper than 256 calls,
and programs exceeding the execution-step limit are runtime errors; interpreter
output is capped at 64 KB.

Pass `--compile <output-directory>` before the source path to fold safe literal
expressions, then generate `TriCoreGenerated.java` and
`TriCoreGenerated.class`:

```bat
java\scripts\run-tricore-compiler.bat --compile java\build\generated java\valid\basic.tri
java -cp java\build\generated TriCoreGenerated
java\scripts\run-tricore-compiler.bat --json --compile java\build\generated java\valid\basic.tri
```

In compile mode the JSON result includes an `artifact` path and `output` is
empty. The generated program is not run by the compiler command. The generated
class does not include the interpreter's step, recursion, or output limits.
Choose an output directory where replacing `TriCoreGenerated.java` and
`TriCoreGenerated.class` is acceptable.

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

The compiler command has the same `--json` option and returns `ok`, `source`,
`durationMs`, `tokens`, and `output`. On failure, `error.phase` identifies
`input`, `lexical`, `parse`, `semantic`, `runtime`, or `codegen`; source errors
include `line` and `column`. A compiler failure returns an empty `tokens`
array, empty `output`, and a `null` artifact. Successful compile mode returns
the generated class path in `artifact`.

The compiler's JSON result uses `ok`, `source`, `durationMs`, `tokens`,
`output`, `artifact`, and `error`. Lexer JSON retains its token-result shape.
The browser UI does not invoke these scripts.

## VS Code tasks

Open **Terminal → Run Task** to select:

- `Java: Build launcher` / `Java: Run source file`
- `Java: Build TriCore lexer` / `Java: Run TriCore lexer`
- `Java: Run TriCore lexer (JSON)` / `Java: Test TriCore lexer`
- `Java: Build TriCore compiler` / `Java: Run TriCore compiler`
- `Java: Run TriCore compiler (JSON)` / `Java: Test TriCore compiler`

The Java source task asks for a `.java` path; the lexer tasks ask for a `.tri`
path. Task definitions live in `.vscode/tasks.json`.

## End-to-end examples

To run a TriCore program:

```bat
java\scripts\build-tricore-compiler.bat
java\scripts\run-tricore-compiler.bat java\valid\basic.tri
```

To print tokens and execution output as JSON, pass `--json` before the path.

To compile and run a Java example through the JDK-backed launcher:

```bat
java\scripts\build.bat
java\scripts\run.bat java\valid\basic_java.java
```

The TriCore compiler processes `.tri`; its optional compile mode generates a
JVM class through `javac`. The Java launcher separately compiles and executes
`.java` using the installed JDK.

The repository also has a local Node.js API for running one Java submission.
Send `POST /api/run` a JSON request with `language: "java"`, string `code`, and
optional string `stdin`; submissions must define `Main`. The response contains
`language`, `compile` (`success`, `stdout`, `stderr`, `exitCode`), `run`
(`stdout`, `stderr`, `exitCode`, `signal`, `timedOut`, `durationMs`) or `null`,
and `error` or `null`. The API enforces a 100 KB request limit, 64 KB of
source, 16 KB of stdin, a 10-second compile timeout, a 5-second run timeout,
64 KB per output stream, and a 256 MB Java heap; it allows three concurrent
runs and ten runs per minute. It closes stdin at EOF, returns compiler
diagnostics for compile failures, marks runtime timeouts, and removes its
temporary directory after each run. Run its focused tests with
`node --test backend/tests/java.test.js`. These are development safeguards,
not a secure sandbox; do not expose this API publicly.
