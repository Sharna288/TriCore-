# TriCore

TriCore is a team compiler and code-runner project. It includes Java and C
lexer/compiler work, a C++ implementation workspace, C/C++/Java execution
runners, and a browser-based code editor.

## Features

- Java `.tri` lexer, parser, semantic analyzer, interpreter, and JVM output
- Separate Java `.java` launcher backed by the installed JDK
- C lexer built with Flex and GCC
- C++ TriCore compiler workspace with lexer/parser/semantic phases
- Local C, C++, and Java HTTP code runners
- Browser editor with language templates, stdin, compile output, stdout, and stderr
- JSON and VS Code task support for Java tooling

## Repository layout

```text
TriCore/
|-- backend/             Node.js compile-and-run HTTP API
|   |-- routes/          /api/run request handling
|   |-- runners/         C, C++, and Java execution implementations
|   `-- tests/           Runner integration tests
|-- frontend/            Browser code runner
|   |-- index.html
|   |-- app.js
|   |-- style.css
|   `-- templates/       C, C++, and Java starter source
|-- java/                Java TriCore compiler and JDK-backed launcher
|-- c/                   Flex-based C lexer
|-- TriCore_CPP/         C++ TriCore compiler implementation
|-- cpp/                 Reserved C++ workspace
|-- ui/                  Earlier static UI preview
|-- LANGUAGE_SPEC.md     Java TriCore language subset
|-- PROJECT_REPORT.md    Implementation status
`-- TEAM_DIVISION.md     Module responsibilities
```

## Requirements

Install the tools needed for the component you want to use.

- **Node.js:** 20 or newer
- **C:** GCC and Flex
- **C++:** G++ with C++17 support
- **Java:** JDK 21 or newer; `javac`, `java`, and `jar` on `PATH`, or `JAVA_HOME`
- **C++ compiler project:** G++ plus optional Flex/Bison tooling
- **Frontend:** any modern browser

On Windows, `.bat` scripts are provided for Java, C, and C++ components.

## Quick start

### 1. Start the code-runner API

The frontend is configured to use port `3001`. Open a terminal at the
repository root and run:

```powershell
$env:PORT = "3001"
node backend/server.js
```

The API listens on `127.0.0.1:3001`.

### 2. Open the browser frontend

Serve the frontend with a static HTTP server because browser template loading
uses `fetch`:

```powershell
python -m http.server 5500 --directory frontend
```

Then open `http://127.0.0.1:5500/`. Choose C, C++, or Java, edit the source,
optionally provide stdin, and press **Run code**.

The API also accepts direct HTTP requests:

```powershell
$body = @{
  language = "c"
  code = "#include <stdio.h>`nint main(void) { puts(`"Hello`"); return 0; }"
  stdin = ""
} | ConvertTo-Json

Invoke-RestMethod -Method Post -Uri "http://127.0.0.1:3001/api/run" `
  -ContentType "application/json" -Body $body
```

The runner response separates compile data, runtime data, stdout, stderr,
exit codes, and errors.

## API

### `POST /api/run`

Request body:

```json
{
  "language": "c",
  "code": "#include <stdio.h>\nint main(void) { puts(\"Hello\"); }",
  "stdin": ""
}
```

Supported `language` values:

- `c` - GCC in C11 mode
- `cpp` - G++ in C++17 mode
- `java` - a source file with a `public class Main`

Limits and protections:

- 100 KB JSON request body
- 64 KB source code
- 16 KB stdin
- 10 runs per IP per minute
- 3 concurrent runs
- Timeouts and process/output limits
- Temporary-directory cleanup

On Linux, C and C++ runners also use `prlimit` where available. These controls
are lightweight development protections, not a complete security sandbox.

> **Warning:** Do not expose the API publicly on a machine containing sensitive
> data or credentials. Run it locally or on an isolated disposable VM under a
> non-privileged account.

## Build and run the C lexer

From the repository root:

```bat
c\scripts\build.bat
c\scripts\run.bat
c\scripts\run.bat c\source\test1.tri
```

## Build and run the C++ TriCore compiler

The C++ implementation is in `TriCore_CPP`. Open that folder in VS Code or run:

```bat
cd TriCore_CPP
scripts\build.bat
scripts\run.bat valid\basic.tri
```

See [TriCore_CPP/README.md](TriCore_CPP/README.md) for setup, generated files,
compiler phases, and VS Code tasks.

## Build and run Java

### Java launcher

```bat
java\scripts\build.bat
java\scripts\run.bat java\valid\basic_java.java
```

The launcher compiles and executes one `.java` source file with `javac` and
`java`.

### TriCore lexer

```bat
java\scripts\build-tricore-lexer.bat
java\scripts\run-tricore-lexer.bat java\valid\basic.tri
java\scripts\run-tricore-lexer.bat --json java\valid\basic.tri
java\scripts\test-tricore-lexer.bat
```

### TriCore compiler

```bat
java\scripts\build-tricore-compiler.bat
java\scripts\run-tricore-compiler.bat java\valid\basic.tri
java\scripts\run-tricore-compiler.bat --json java\valid\basic.tri
java\scripts\test-tricore-compiler.bat
```

The compiler supports the Java `.tri` subset documented in
[LANGUAGE_SPEC.md](LANGUAGE_SPEC.md). It can interpret a checked program or
generate Java source and a `.class` file:

```bat
java\scripts\run-tricore-compiler.bat --compile java\build\generated java\valid\basic.tri
java -cp java\build\generated TriCoreGenerated
```

For Java setup, JSON output, language limits, and end-to-end examples, see
[java/README.md](java/README.md).

## Tests

Run the runner tests from the repository root:

```powershell
node --test backend/tests/c.test.js
node --test backend/tests/cpp.test.js
node --test backend/tests/java.test.js
```

Run the Java tests:

```bat
java\scripts\test-tricore-lexer.bat
java\scripts\test-tricore-compiler.bat
```

## VS Code

Open **Terminal -> Run Task** to access Java build, run, JSON, and test tasks.
The task definitions are in [.vscode/tasks.json](.vscode/tasks.json).
The C++ implementation has its own tasks in
[TriCore_CPP/.vscode/tasks.json](TriCore_CPP/.vscode/tasks.json).

## Project documents

- [LANGUAGE_SPEC.md](LANGUAGE_SPEC.md) - implemented Java `.tri` syntax and lexer semantics
- [PROJECT_REPORT.md](PROJECT_REPORT.md) - current implementation and integration status
- [TEAM_DIVISION.md](TEAM_DIVISION.md) - module responsibilities and shared integration contract
- [java/README.md](java/README.md) - Java setup and detailed command reference
- [TriCore_CPP/README.md](TriCore_CPP/README.md) - C++ compiler setup and included phases

## GitHub

Repository: <https://github.com/Sharna288/TriCore->
